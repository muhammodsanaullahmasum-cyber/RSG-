package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

data class CallSignalingDoc(
    val callId: String = "",
    val callerMemberId: String = "",
    val callerUid: String = "",
    val callerName: String = "",
    val receiverMemberId: String = "",
    val receiverUid: String = "",
    val receiverName: String = "",
    val participantUids: List<String> = emptyList(),
    val participantMemberIds: List<String> = emptyList(),
    val callType: String = CommunicationConstants.CALL_AUDIO,
    val state: String = CommunicationConstants.CALL_CALLING,
    val sdpOffer: String = "",
    val sdpAnswer: String = "",
    val startedAtMillis: Long = 0L,
    val connectedAtMillis: Long = 0L,
    val endedAtMillis: Long = 0L,
    val durationSeconds: Long = 0L
)

data class RemoteIceCandidateData(
    val candidateId: String,
    val candidate: String,
    val sdpMid: String,
    val sdpMLineIndex: Int,
    val senderUid: String
)

data class MeetingSignalDoc(
    val signalId: String = "",
    val fromUid: String = "",
    val fromMemberId: String = "",
    val toUid: String = "",
    val toMemberId: String = "",
    val signalType: String = "",
    val sdpOrCandidate: String = "",
    val sdpMid: String = "",
    val sdpMLineIndex: Int = 0
)

class FirestoreCommunicationRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val _liveCalls = MutableStateFlow<Map<String, CallSignalingDoc>>(emptyMap())
    val liveCalls: StateFlow<Map<String, CallSignalingDoc>> = _liveCalls.asStateFlow()

    private val _presenceByMemberId = MutableStateFlow<Map<String, MemberPresenceEntity>>(emptyMap())
    val presenceByMemberId: StateFlow<Map<String, MemberPresenceEntity>> = _presenceByMemberId.asStateFlow()

    private val listenerJobs = mutableListOf<Job>()
    private val messageListenerJobs = ConcurrentHashMap<String, Job>()
    private val callCandidateJobs = ConcurrentHashMap<String, Job>()
    private val meetingJobs = mutableListOf<Job>()
    private val seenNotifIds = ConcurrentHashMap.newKeySet<String>()
    private val seenMessageNotifIds = ConcurrentHashMap.newKeySet<String>()

    @Volatile private var activeUid: String? = null
    @Volatile private var activeMemberId: String? = null
    @Volatile var onIncomingMessageNotification: ((MessageEntity) -> Unit)? = null
    @Volatile var onIncomingCallSignal: ((CallSignalingDoc) -> Unit)? = null
    @Volatile var onRemoteCallStateUpdated: ((CallSignalingDoc) -> Unit)? = null
    @Volatile var onIncomingCommNotification: ((NotificationRecordEntity) -> Unit)? = null
    @Volatile var onCommError: ((String) -> Unit)? = null

    private fun groupRef() = db.collection("groups").document(RsgSyncConstants.GROUP_ID)
    private fun presenceCol() = groupRef().collection("presence")
    private fun conversationsCol() = groupRef().collection("conversations")
    private fun messagesCol(convId: String) = conversationsCol().document(convId).collection("messages")
    private fun callsCol() = groupRef().collection("calls")
    private fun meetingsCol() = groupRef().collection("meetings")
    private fun notificationsCol() = groupRef().collection("notifications")

    fun currentUid(): String? = auth.currentUser?.uid?.takeIf { it.isNotBlank() }

    fun resolvePeerUid(
        targetMemberId: String,
        targetEmail: String,
        memberships: List<GroupMembershipDoc>
    ): String? {
        val cleanId = CommIdHelper.cleanMemberId(targetMemberId)
        val fromPresence = _presenceByMemberId.value[cleanId]?.firebaseUid?.takeIf { it.isNotBlank() }
        if (fromPresence != null) return fromPresence
        val fromLinked = memberships.firstOrNull {
            CommIdHelper.cleanMemberId(it.linkedMemberId) == cleanId && it.userId.isNotBlank()
        }?.userId
        if (fromLinked != null) return fromLinked
        if (targetEmail.isNotBlank()) {
            val fromEmail = memberships.firstOrNull {
                it.email.trim().equals(targetEmail.trim(), ignoreCase = true) && it.userId.isNotBlank()
            }?.userId
            if (fromEmail != null) return fromEmail
        }
        return null
    }

    suspend fun lookupPeerUidRemote(targetMemberId: String): String? = withContext(Dispatchers.IO) {
        val cleanId = CommIdHelper.cleanMemberId(targetMemberId)
        val serverUid = runCatching {
            val snap = presenceCol().document(cleanId).get(Source.SERVER).await()
            snap.getString("firebaseUid")?.takeIf { it.isNotBlank() }
        }.getOrNull()
        if (serverUid != null) return@withContext serverUid
        runCatching {
            val snap = presenceCol().document(cleanId).get().await()
            snap.getString("firebaseUid")?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    fun startListeners(
        member: MemberEntity,
        commDao: CommunicationDao,
        allMembers: List<MemberEntity>,
        scope: CoroutineScope
    ) {
        val uid = currentUid() ?: return
        val cleanMemberId = CommIdHelper.cleanMemberId(member.memberId)
        if (activeUid == uid && activeMemberId == cleanMemberId && listenerJobs.any { it.isActive }) {
            return
        }
        stopListeners()
        activeUid = uid
        activeMemberId = cleanMemberId

        // 1. Presence directory
        listenerJobs += scope.launch(Dispatchers.IO) {
            presenceCol().snapshots()
                .catch { Log.w("CommRepo", "Presence listener error: ${it.message}") }
                .collect { qs ->
                    val list = qs.documents.mapNotNull { doc ->
                        val mId = doc.getString("memberId") ?: return@mapNotNull null
                        MemberPresenceEntity(
                            memberId = mId,
                            firebaseUid = doc.getString("firebaseUid").orEmpty(),
                            memberName = doc.getString("memberName").orEmpty(),
                            role = doc.getString("role") ?: "MEMBER",
                            isOnline = doc.getBoolean("isOnline") ?: false,
                            lastSeenMillis = doc.getLong("lastSeenMillis") ?: 0L,
                            typingInConversationId = doc.getString("typingInConversationId").orEmpty(),
                            activeCallId = doc.getString("activeCallId").orEmpty()
                        )
                    }
                    _presenceByMemberId.value = list.associateBy { CommIdHelper.cleanMemberId(it.memberId) }
                    commDao.upsertPresenceList(list)
                }
        }

        // 2. Conversations listener (where participantUids contains uid OR participantMemberIds contains cleanMemberId) + DM backfill discovery
        listenerJobs += scope.launch(Dispatchers.IO) {
            conversationsCol()
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .catch { Log.w("CommRepo", "Conversations listener error: ${it.message}") }
                .collect { qs ->
                    val parsed = qs.documents.mapNotNull { parseConversationDoc(it.data) }
                    if (parsed.isNotEmpty()) {
                        commDao.insertConversations(parsed)
                    }
                    parsed.filter { !it.isDeleted }.forEach { conv ->
                        ensureMessageListener(conv.conversationId, uid, cleanMemberId, commDao, scope)
                    }
                }
        }
        listenerJobs += scope.launch(Dispatchers.IO) {
            conversationsCol()
                .whereArrayContains("participantMemberIds", cleanMemberId)
                .snapshots()
                .catch { Log.w("CommRepo", "Conversations memberId listener info: ${it.message}") }
                .collect { qs ->
                    val parsed = qs.documents.mapNotNull { parseConversationDoc(it.data) }
                    if (parsed.isNotEmpty()) {
                        commDao.insertConversations(parsed)
                    }
                    parsed.filter { !it.isDeleted }.forEach { conv ->
                        if (uid !in conv.participantUidsList()) {
                            runCatching {
                                val updatedUids = (conv.participantUidsList() + uid).distinct().take(50)
                                conversationsCol().document(conv.conversationId).update(
                                    mapOf(
                                        "participantUids" to updatedUids,
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                ).await()
                            }
                        }
                        ensureMessageListener(conv.conversationId, uid, cleanMemberId, commDao, scope)
                    }
                }
        }

        // Also discover DM conversations sent to cleanMemberId while this user was offline
        scope.launch(Dispatchers.IO) {
            discoverMissingDmConversations(cleanMemberId, uid, allMembers, commDao, scope)
        }

        // 3. Calls listeners (dual: participantUids + participantMemberIds for resilient cross-device delivery)
        val callInitialUidDone = java.util.concurrent.atomic.AtomicBoolean(false)
        val callInitialMemDone = java.util.concurrent.atomic.AtomicBoolean(false)
        val callsById = ConcurrentHashMap<String, CallSignalingDoc>()
        suspend fun processCallsSnapshot(qs: QuerySnapshot, initialDone: java.util.concurrent.atomic.AtomicBoolean) {
            val parsedCalls = qs.documents.mapNotNull { parseCallDoc(it.data) }
            parsedCalls.forEach { callsById[it.callId] = it }
            _liveCalls.value = callsById.toMap()

            val entities = parsedCalls.map { c ->
                val dir = if (c.callerMemberId.equals(cleanMemberId, ignoreCase = true) ||
                    (c.callerUid == uid && !c.receiverMemberId.equals(cleanMemberId, ignoreCase = true))
                ) {
                    "OUTGOING"
                } else {
                    "INCOMING"
                }
                CallRecordEntity(
                    callId = c.callId,
                    callerId = c.callerMemberId,
                    callerName = c.callerName,
                    receiverId = c.receiverMemberId,
                    receiverName = c.receiverName,
                    callType = c.callType,
                    status = c.state,
                    durationSeconds = c.durationSeconds,
                    startTime = c.startedAtMillis,
                    syncStatus = CommunicationConstants.SYNC_SYNCED,
                    callerUid = c.callerUid,
                    receiverUid = c.receiverUid,
                    endTime = c.endedAtMillis,
                    direction = dir
                )
            }
            if (entities.isNotEmpty()) {
                commDao.insertCalls(entities)
            }

            val now = System.currentTimeMillis()
            qs.documentChanges.forEach { change ->
                val doc = parseCallDoc(change.document.data) ?: return@forEach
                val isIncoming = (doc.receiverMemberId.equals(cleanMemberId, ignoreCase = true) ||
                    (doc.receiverUid == uid && doc.callerUid != uid)) &&
                    !doc.callerMemberId.equals(cleanMemberId, ignoreCase = true)
                val isFresh = kotlin.math.abs(now - doc.startedAtMillis) <= 300_000L
                if (isIncoming && isFresh && (doc.state == CommunicationConstants.CALL_CALLING || doc.state == CommunicationConstants.CALL_RINGING)) {
                    onIncomingCallSignal?.invoke(doc)
                } else if (initialDone.get() || change.type == DocumentChange.Type.MODIFIED) {
                    onRemoteCallStateUpdated?.invoke(doc)
                }
            }
            initialDone.set(true)
        }
        listenerJobs += scope.launch(Dispatchers.IO) {
            callsCol()
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .catch { Log.w("CommRepo", "Calls uid listener error: ${it.message}") }
                .collect { qs -> processCallsSnapshot(qs, callInitialUidDone) }
        }
        listenerJobs += scope.launch(Dispatchers.IO) {
            callsCol()
                .whereArrayContains("participantMemberIds", cleanMemberId)
                .snapshots()
                .catch { Log.w("CommRepo", "Calls memberId listener error: ${it.message}") }
                .collect { qs -> processCallsSnapshot(qs, callInitialMemDone) }
        }

        // 4. Meetings listener
        listenerJobs += scope.launch(Dispatchers.IO) {
            meetingsCol().snapshots()
                .catch { Log.w("CommRepo", "Meetings listener error: ${it.message}") }
                .collect { qs ->
                    val list = qs.documents.mapNotNull { parseMeetingDoc(it.data) }
                    if (list.isNotEmpty()) {
                        commDao.insertMeetings(list)
                    }
                }
        }

        // 5. Notifications listeners (dual: recipientUid + recipientMemberId)
        suspend fun processNotificationsSnapshot(qs: QuerySnapshot) {
            val list = qs.documents.mapNotNull { parseNotificationDoc(it.data) }
            if (list.isNotEmpty()) {
                commDao.insertNotifications(list)
            }
            qs.documentChanges.forEach { change ->
                if (change.type == DocumentChange.Type.ADDED) {
                    val notif = parseNotificationDoc(change.document.data) ?: return@forEach
                    if (!notif.isRead && seenNotifIds.add(notif.notificationId)) {
                        if (kotlin.math.abs(System.currentTimeMillis() - notif.timestamp) <= 120_000L) {
                            onIncomingCommNotification?.invoke(notif)
                        }
                    }
                }
            }
        }
        listenerJobs += scope.launch(Dispatchers.IO) {
            notificationsCol()
                .whereEqualTo("recipientUid", uid)
                .snapshots()
                .catch { Log.w("CommRepo", "Notifications listener error: ${it.message}") }
                .collect { qs -> processNotificationsSnapshot(qs) }
        }
        listenerJobs += scope.launch(Dispatchers.IO) {
            notificationsCol()
                .whereEqualTo("recipientMemberId", cleanMemberId)
                .snapshots()
                .catch { Log.w("CommRepo", "Notifications memberId listener error: ${it.message}") }
                .collect { qs -> processNotificationsSnapshot(qs) }
        }

        // 6. Flush offline SYNC_PENDING items & attach message listeners for already-known local conversations
        scope.launch(Dispatchers.IO) {
            commDao.getAllConversationsOnce().filter { !it.isDeleted }.forEach { conv ->
                ensureMessageListener(conv.conversationId, uid, cleanMemberId, commDao, scope)
            }
            flushPendingQueue(member, commDao)
        }
    }

    fun refreshDmDiscoveryForMembers(
        member: MemberEntity,
        allMembers: List<MemberEntity>,
        commDao: CommunicationDao,
        scope: CoroutineScope
    ) {
        val uid = currentUid() ?: return
        val cleanMemberId = CommIdHelper.cleanMemberId(member.memberId)
        scope.launch(Dispatchers.IO) {
            discoverMissingDmConversations(cleanMemberId, uid, allMembers, commDao, scope)
        }
    }

    private suspend fun discoverMissingDmConversations(
        cleanMemberId: String,
        uid: String,
        allMembers: List<MemberEntity>,
        commDao: CommunicationDao,
        scope: CoroutineScope
    ) {
        allMembers.forEach { peer ->
            val peerClean = CommIdHelper.cleanMemberId(peer.memberId)
            if (peerClean.isBlank() || peerClean == cleanMemberId) return@forEach
            val convId = CommIdHelper.directConversationId(cleanMemberId, peerClean)
            runCatching {
                val snap = conversationsCol().document(convId).get().await()
                if (snap.exists()) {
                    val conv = parseConversationDoc(snap.data)
                    if (conv != null) {
                        commDao.insertConversation(conv)
                        val remoteUids = conv.participantUidsList()
                        if (uid !in remoteUids) {
                            val updatedUids = (remoteUids + uid).distinct()
                            conversationsCol().document(convId).update(
                                mapOf(
                                    "participantUids" to updatedUids,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        }
                        ensureMessageListener(convId, uid, cleanMemberId, commDao, scope)
                    }
                }
            }
        }
    }

    private fun ensureMessageListener(
        conversationId: String,
        uid: String,
        cleanMemberId: String,
        commDao: CommunicationDao,
        scope: CoroutineScope
    ) {
        val safeConvId = CommIdHelper.sanitizeId(conversationId)
        if (messageListenerJobs[safeConvId]?.isActive == true) return
        val job = scope.launch(Dispatchers.IO) {
            val initialUidProcessed = java.util.concurrent.atomic.AtomicBoolean(false)
            val initialMemProcessed = java.util.concurrent.atomic.AtomicBoolean(false)
            suspend fun processMessagesSnapshot(
                qs: QuerySnapshot,
                initialDone: java.util.concurrent.atomic.AtomicBoolean
            ) {
                val parsed = qs.documents.mapNotNull { parseMessageDoc(it.data, cleanMemberId) }
                if (parsed.isNotEmpty()) {
                    commDao.insertMessages(parsed)
                }
                parsed.forEach { msg ->
                    val isFromOther = !msg.senderId.equals(cleanMemberId, ignoreCase = true)
                    if (isFromOther && cleanMemberId !in msg.deliveredToList()) {
                        markMessageDelivered(safeConvId, msg, cleanMemberId, commDao)
                    }
                }
                if (initialDone.get()) {
                    qs.documentChanges.forEach { change ->
                        if (change.type == DocumentChange.Type.ADDED) {
                            val msg = parseMessageDoc(change.document.data, cleanMemberId) ?: return@forEach
                            val isFromOther = !msg.senderId.equals(cleanMemberId, ignoreCase = true)
                            if (isFromOther && !msg.isDeleted && seenMessageNotifIds.add(msg.messageId)) {
                                if (kotlin.math.abs(System.currentTimeMillis() - msg.timestamp) <= 120_000L) {
                                    onIncomingMessageNotification?.invoke(msg)
                                }
                            }
                        }
                    }
                }
                initialDone.set(true)
            }

            // Dual real-time listeners: participantUids AND participantMemberIds
            launch {
                messagesCol(safeConvId)
                    .whereArrayContains("participantUids", uid)
                    .snapshots()
                    .catch { Log.w("CommRepo", "Messages uid listener ($safeConvId) error: ${it.message}") }
                    .collect { qs -> processMessagesSnapshot(qs, initialUidProcessed) }
            }
            launch {
                messagesCol(safeConvId)
                    .whereArrayContains("participantMemberIds", cleanMemberId)
                    .snapshots()
                    .catch { Log.w("CommRepo", "Messages memberId listener ($safeConvId) error: ${it.message}") }
                    .collect { qs -> processMessagesSnapshot(qs, initialMemProcessed) }
            }
        }
        messageListenerJobs[safeConvId] = job
    }

    fun stopListeners() {
        activeUid = null
        activeMemberId = null
        listenerJobs.forEach { it.cancel() }
        listenerJobs.clear()
        messageListenerJobs.values.forEach { it.cancel() }
        messageListenerJobs.clear()
        callCandidateJobs.values.forEach { it.cancel() }
        callCandidateJobs.clear()
        stopMeetingRoomListeners()
    }

    suspend fun publishPresence(
        member: MemberEntity,
        isOnline: Boolean,
        typingInConversationId: String = "",
        activeCallId: String = "",
        commDao: CommunicationDao? = null
    ) = withContext(Dispatchers.IO) {
        val uid = currentUid() ?: return@withContext
        val cleanId = CommIdHelper.cleanMemberId(member.memberId)
        val now = System.currentTimeMillis()
        commDao?.upsertPresence(
            MemberPresenceEntity(
                memberId = cleanId,
                firebaseUid = uid,
                memberName = member.name,
                role = member.role,
                isOnline = isOnline,
                lastSeenMillis = now,
                typingInConversationId = typingInConversationId,
                activeCallId = activeCallId
            )
        )
        runCatching {
            val docRef = presenceCol().document(cleanId)
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "firebaseUid" to uid,
                        "memberName" to member.name.ifBlank { cleanId }.take(100),
                        "role" to member.role.take(32),
                        "isOnline" to isOnline,
                        "lastSeenMillis" to now,
                        "typingInConversationId" to typingInConversationId.take(128),
                        "activeCallId" to activeCallId.take(128),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "memberId" to cleanId,
                        "firebaseUid" to uid,
                        "memberName" to member.name.ifBlank { cleanId }.take(100),
                        "role" to member.role.take(32),
                        "isOnline" to isOnline,
                        "lastSeenMillis" to now,
                        "typingInConversationId" to typingInConversationId.take(128),
                        "activeCallId" to activeCallId.take(128),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }.onFailure {
            Log.w("CommRepo", "Presence update skipped/failed: ${it.message}")
        }
    }

    suspend fun ensureConversation(
        conversationId: String,
        title: String,
        isGroup: Boolean,
        participantMemberIds: List<String>,
        actor: MemberEntity,
        memberships: List<GroupMembershipDoc>,
        allMembers: List<MemberEntity>,
        commDao: CommunicationDao,
        scope: CoroutineScope
    ): ConversationEntity = withContext(Dispatchers.IO) {
        val uid = currentUid().orEmpty()
        val cleanConvId = CommIdHelper.sanitizeId(conversationId)
        val cleanMemberIds = (participantMemberIds.map { CommIdHelper.cleanMemberId(it) } + CommIdHelper.cleanMemberId(actor.memberId))
            .filter { it.isNotBlank() }
            .distinct()
            .take(50)

        val resolvedUids = mutableSetOf<String>()
        if (uid.isNotBlank()) resolvedUids.add(uid)
        cleanMemberIds.forEach { mId ->
            val m = allMembers.firstOrNull { CommIdHelper.cleanMemberId(it.memberId) == mId }
            val resolved = resolvePeerUid(mId, m?.email.orEmpty(), memberships)
                ?: if (uid.isNotBlank()) lookupPeerUidRemote(mId) else null
            if (!resolved.isNullOrBlank()) resolvedUids.add(resolved)
        }

        val existingLocal = commDao.getConversationById(cleanConvId)
        val now = System.currentTimeMillis()
        val entity = (existingLocal ?: ConversationEntity(
            conversationId = cleanConvId,
            title = title.ifBlank { "RSG Chat" }.take(120),
            isGroup = isGroup,
            adminMemberId = CommIdHelper.cleanMemberId(actor.memberId),
            createdAt = now,
            lastMessageText = "",
            lastMessageTime = now,
            syncStatus = CommunicationConstants.SYNC_PENDING
        )).copy(
            title = title.ifBlank { existingLocal?.title ?: "RSG Chat" }.take(120),
            participantIdsCsv = cleanMemberIds.joinToString(","),
            participantUidsCsv = resolvedUids.joinToString(",")
        )
        commDao.insertConversation(entity)

        if (uid.isNotBlank()) {
            ensureMessageListener(cleanConvId, uid, CommIdHelper.cleanMemberId(actor.memberId), commDao, scope)
            runCatching {
                val docRef = conversationsCol().document(cleanConvId)
                val snap = docRef.get().await()
                if (snap.exists()) {
                    val existingUids = (snap.get("participantUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                    val mergedUids = (existingUids + resolvedUids).distinct().take(50)
                    val existingMemIds = (snap.get("participantMemberIds") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                    val mergedMemIds = (existingMemIds + cleanMemberIds).distinct().take(50)
                    docRef.update(
                        mapOf(
                            "title" to entity.title,
                            "participantMemberIds" to mergedMemIds,
                            "participantUids" to mergedUids,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    docRef.set(
                        mapOf(
                            "conversationId" to cleanConvId,
                            "title" to entity.title,
                            "isGroup" to entity.isGroup,
                            "participantMemberIds" to cleanMemberIds,
                            "participantUids" to resolvedUids.toList().take(50),
                            "adminMemberId" to CommIdHelper.cleanMemberId(actor.memberId),
                            "createdByUid" to uid,
                            "lastMessageText" to entity.lastMessageText.take(1000),
                            "lastMessageTime" to entity.lastMessageTime,
                            "isDeleted" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                commDao.insertConversation(entity.copy(syncStatus = CommunicationConstants.SYNC_SYNCED))
            }.onFailure { err ->
                Log.w("CommRepo", "ensureConversation failed ($cleanConvId): ${err.message}", err)
            }
        }
        entity
    }

    suspend fun sendMessage(
        conversationId: String,
        conversationTitle: String,
        isGroup: Boolean,
        participantMemberIds: List<String>,
        actor: MemberEntity,
        text: String,
        attachmentType: String = CommunicationConstants.ATTACH_NONE,
        attachmentName: String = "",
        attachmentUri: String = "",
        localFilePath: String = "",
        replyToMessageId: String = "",
        replyToText: String = "",
        forwardedFrom: String = "",
        memberships: List<GroupMembershipDoc>,
        allMembers: List<MemberEntity>,
        commDao: CommunicationDao,
        scope: CoroutineScope,
        messageIdOverride: String? = null
    ): Result<MessageEntity> = withContext(Dispatchers.IO) {
        val cleanConvId = CommIdHelper.sanitizeId(conversationId)
        val conv = ensureConversation(
            conversationId = cleanConvId,
            title = conversationTitle,
            isGroup = isGroup,
            participantMemberIds = participantMemberIds,
            actor = actor,
            memberships = memberships,
            allMembers = allMembers,
            commDao = commDao,
            scope = scope
        )
        val uid = currentUid().orEmpty()
        val now = System.currentTimeMillis()
        val msgId = CommIdHelper.sanitizeId(messageIdOverride ?: "MSG_${now}_${(100..999).random()}")
        val cleanSenderId = CommIdHelper.cleanMemberId(actor.memberId)

        val entity = MessageEntity(
            messageId = msgId,
            conversationId = cleanConvId,
            senderId = cleanSenderId,
            senderName = actor.name.ifBlank { cleanSenderId },
            text = text.take(4000),
            attachmentType = attachmentType,
            attachmentUri = attachmentUri.take(750_000),
            replyToMessageId = replyToMessageId.take(128),
            isEdited = false,
            isDeleted = false,
            deliveryStatus = CommunicationConstants.STATUS_SENT,
            timestamp = now,
            syncStatus = CommunicationConstants.SYNC_PENDING,
            senderUid = uid,
            attachmentName = attachmentName.take(200),
            replyToText = replyToText.take(300),
            forwardedFrom = forwardedFrom.take(120),
            deliveredToCsv = cleanSenderId,
            seenByCsv = cleanSenderId,
            localFilePath = localFilePath
        )
        commDao.insertMessage(entity)

        val preview = when {
            text.isNotBlank() -> text.take(120)
            attachmentType == CommunicationConstants.ATTACH_IMAGE -> "[Photo] ${attachmentName.ifBlank { "Image" }}"
            attachmentType == CommunicationConstants.ATTACH_PDF -> "[PDF] ${attachmentName.ifBlank { "Document" }}"
            attachmentType == CommunicationConstants.ATTACH_VOICE -> "[Voice Note]"
            else -> "Message"
        }
        commDao.insertConversation(
            conv.copy(
                lastMessageText = preview,
                lastMessageTime = now
            )
        )

        if (uid.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Sign in with Google to send cloud messages."))
        }

        val partMemIds = conv.participantMemberIdsList().ifEmpty { listOf(cleanSenderId) }
        val partUids = (conv.participantUidsList() + uid).distinct().take(50)

        return@withContext runCatching {
            val payload = mapOf(
                "messageId" to msgId,
                "conversationId" to cleanConvId,
                "participantUids" to partUids,
                "participantMemberIds" to partMemIds,
                "senderId" to cleanSenderId,
                "senderUid" to uid,
                "senderName" to entity.senderName.ifBlank { cleanSenderId }.take(100),
                "text" to entity.text,
                "attachmentType" to entity.attachmentType,
                "attachmentName" to entity.attachmentName,
                "attachmentUri" to entity.attachmentUri,
                "replyToMessageId" to entity.replyToMessageId,
                "replyToText" to entity.replyToText,
                "forwardedFrom" to entity.forwardedFrom,
                "deliveredToMemberIds" to listOf(cleanSenderId),
                "seenByMemberIds" to listOf(cleanSenderId),
                "isEdited" to false,
                "isDeleted" to false,
                "clientTimestamp" to now,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            messagesCol(cleanConvId).document(msgId).set(payload).await()
            val convRef = conversationsCol().document(cleanConvId)
            try {
                convRef.update(
                    mapOf(
                        "lastMessageText" to preview.take(1000),
                        "lastMessageTime" to now,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                    convRef.set(
                        mapOf(
                            "conversationId" to cleanConvId,
                            "title" to conv.title.ifBlank { "RSG Chat" }.take(120),
                            "isGroup" to conv.isGroup,
                            "participantMemberIds" to partMemIds,
                            "participantUids" to partUids,
                            "adminMemberId" to conv.adminMemberId.ifBlank { cleanSenderId },
                            "createdByUid" to uid,
                            "lastMessageText" to preview.take(1000),
                            "lastMessageTime" to now,
                            "isDeleted" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    throw e
                }
            }

            // Create notification records for remote recipients
            partMemIds.filter { it != cleanSenderId }.forEach { peerMemId ->
                val peerMember = allMembers.firstOrNull { CommIdHelper.cleanMemberId(it.memberId) == peerMemId }
                val peerUid = resolvePeerUid(peerMemId, peerMember?.email.orEmpty(), memberships).orEmpty()
                if (peerUid != uid || peerMemId != cleanSenderId) {
                    pushCommNotification(
                        recipientMemberId = peerMemId,
                        recipientUid = peerUid,
                        senderMemberId = cleanSenderId,
                        senderUid = uid,
                        title = "${actor.name} • ${conv.title}".take(150),
                        message = preview.take(1000),
                        type = CommunicationConstants.NOTIF_MESSAGE,
                        referenceId = cleanConvId
                    )
                }
            }

            val synced = entity.copy(syncStatus = CommunicationConstants.SYNC_SYNCED)
            commDao.insertMessage(synced)
            commDao.insertConversation(conv.copy(lastMessageText = preview, lastMessageTime = now, syncStatus = CommunicationConstants.SYNC_SYNCED))
            synced
        }.onFailure { err ->
            Log.e("CommRepo", "sendMessage failed ($cleanConvId/$msgId): ${err.message}", err)
        }
    }

    suspend fun editMessage(
        message: MessageEntity,
        newText: String,
        commDao: CommunicationDao
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val updated = message.copy(
            text = newText.trim().take(4000),
            isEdited = true,
            syncStatus = CommunicationConstants.SYNC_PENDING
        )
        commDao.insertMessage(updated)
        val uid = currentUid() ?: return@withContext Result.success(Unit)
        runCatching {
            messagesCol(message.conversationId).document(message.messageId).update(
                mapOf(
                    "text" to updated.text,
                    "isEdited" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            commDao.insertMessage(updated.copy(syncStatus = CommunicationConstants.SYNC_SYNCED))
        }
    }

    suspend fun deleteMessage(
        message: MessageEntity,
        commDao: CommunicationDao
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val updated = message.copy(
            isDeleted = true,
            text = "This message was deleted",
            syncStatus = CommunicationConstants.SYNC_PENDING
        )
        commDao.insertMessage(updated)
        val uid = currentUid() ?: return@withContext Result.success(Unit)
        runCatching {
            messagesCol(message.conversationId).document(message.messageId).update(
                mapOf(
                    "isDeleted" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            commDao.insertMessage(updated.copy(syncStatus = CommunicationConstants.SYNC_SYNCED))
        }
    }

    suspend fun markMessageDelivered(
        conversationId: String,
        message: MessageEntity,
        myMemberId: String,
        commDao: CommunicationDao
    ) {
        val cleanId = CommIdHelper.cleanMemberId(myMemberId)
        if (cleanId in message.deliveredToList()) return
        val newDelivered = (message.deliveredToList() + cleanId).distinct().take(50)
        val newStatus = if (message.deliveryStatus == CommunicationConstants.STATUS_SEEN) {
            CommunicationConstants.STATUS_SEEN
        } else {
            CommunicationConstants.STATUS_DELIVERED
        }
        commDao.insertMessage(
            message.copy(
                deliveredToCsv = newDelivered.joinToString(","),
                deliveryStatus = newStatus
            )
        )
        if (currentUid() == null) return
        runCatching {
            messagesCol(conversationId).document(message.messageId).update(
                mapOf(
                    "deliveredToMemberIds" to FieldValue.arrayUnion(cleanId),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun markConversationSeen(
        conversationId: String,
        myMemberId: String,
        commDao: CommunicationDao
    ) = withContext(Dispatchers.IO) {
        val cleanId = CommIdHelper.cleanMemberId(myMemberId)
        val messages = commDao.getMessagesOnce(conversationId)
        messages.filter { !it.senderId.equals(cleanId, ignoreCase = true) && !it.isDeleted }
            .forEach { msg ->
                if (cleanId !in msg.seenByList()) {
                    val newSeen = (msg.seenByList() + cleanId).distinct().take(50)
                    val newDelivered = (msg.deliveredToList() + cleanId).distinct().take(50)
                    commDao.insertMessage(
                        msg.copy(
                            deliveredToCsv = newDelivered.joinToString(","),
                            seenByCsv = newSeen.joinToString(","),
                            deliveryStatus = CommunicationConstants.STATUS_SEEN
                        )
                    )
                    if (currentUid() != null) {
                        runCatching {
                            messagesCol(conversationId).document(msg.messageId).update(
                                mapOf(
                                    "deliveredToMemberIds" to FieldValue.arrayUnion(cleanId),
                                    "seenByMemberIds" to FieldValue.arrayUnion(cleanId),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        }
                    }
                }
            }
    }

    // ==================== 1-ON-1 WEBRTC CALL SIGNALING ====================

    suspend fun createOutgoingCall(
        callId: String,
        caller: MemberEntity,
        receiverId: String,
        receiverUid: String,
        receiverName: String,
        callType: String,
        sdpOffer: String,
        commDao: CommunicationDao
    ): Result<CallSignalingDoc> = withContext(Dispatchers.IO) {
        val uid = currentUid() ?: return@withContext Result.failure(IllegalStateException("Google Sign-In required to place calls."))
        val cleanCallId = CommIdHelper.sanitizeId(callId)
        val cleanCallerId = CommIdHelper.cleanMemberId(caller.memberId)
        val cleanReceiverId = CommIdHelper.cleanMemberId(receiverId)
        val now = System.currentTimeMillis()
        val participants = listOf(uid, receiverUid)
        val participantMemIds = listOf(cleanCallerId, cleanReceiverId)

        val doc = CallSignalingDoc(
            callId = cleanCallId,
            callerMemberId = cleanCallerId,
            callerUid = uid,
            callerName = caller.name.ifBlank { cleanCallerId },
            receiverMemberId = cleanReceiverId,
            receiverUid = receiverUid,
            receiverName = receiverName.ifBlank { cleanReceiverId },
            participantUids = participants,
            participantMemberIds = participantMemIds,
            callType = callType,
            state = CommunicationConstants.CALL_CALLING,
            sdpOffer = sdpOffer.take(40_000),
            sdpAnswer = "",
            startedAtMillis = now
        )
        commDao.insertCall(
            CallRecordEntity(
                callId = cleanCallId,
                callerId = cleanCallerId,
                callerName = doc.callerName,
                receiverId = cleanReceiverId,
                receiverName = doc.receiverName,
                callType = callType,
                status = CommunicationConstants.CALL_CALLING,
                startTime = now,
                callerUid = uid,
                receiverUid = receiverUid,
                direction = "OUTGOING",
                syncStatus = CommunicationConstants.SYNC_PENDING
            )
        )
        return@withContext runCatching {
            callsCol().document(cleanCallId).set(
                mapOf(
                    "callId" to cleanCallId,
                    "callerMemberId" to cleanCallerId,
                    "callerUid" to uid,
                    "callerName" to doc.callerName.take(100),
                    "receiverMemberId" to cleanReceiverId,
                    "receiverUid" to receiverUid,
                    "receiverName" to doc.receiverName.take(100),
                    "participantUids" to participants,
                    "participantMemberIds" to participantMemIds,
                    "callType" to callType,
                    "state" to CommunicationConstants.CALL_CALLING,
                    "sdpOffer" to doc.sdpOffer,
                    "sdpAnswer" to "",
                    "startedAtMillis" to now,
                    "connectedAtMillis" to 0L,
                    "endedAtMillis" to 0L,
                    "durationSeconds" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            pushCommNotification(
                recipientMemberId = cleanReceiverId,
                recipientUid = receiverUid,
                senderMemberId = cleanCallerId,
                senderUid = uid,
                title = "Incoming $callType Call",
                message = "${doc.callerName} is calling you.",
                type = CommunicationConstants.NOTIF_CALL,
                referenceId = cleanCallId
            )
            commDao.getCallById(cleanCallId)?.let {
                commDao.insertCall(it.copy(syncStatus = CommunicationConstants.SYNC_SYNCED))
            }
            doc
        }
    }

    suspend fun updateCallState(
        callId: String,
        newState: String,
        sdpAnswer: String? = null,
        connectedAtMillis: Long? = null,
        endedAtMillis: Long? = null,
        durationSeconds: Long? = null,
        commDao: CommunicationDao
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanCallId = CommIdHelper.sanitizeId(callId)
        commDao.getCallById(cleanCallId)?.let { existing ->
            commDao.insertCall(
                existing.copy(
                    status = newState,
                    durationSeconds = durationSeconds ?: existing.durationSeconds,
                    endTime = endedAtMillis ?: existing.endTime
                )
            )
        }
        val uid = currentUid() ?: return@withContext Result.success(Unit)
        runCatching {
            val updates = mutableMapOf<String, Any>(
                "state" to newState,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (sdpAnswer != null) updates["sdpAnswer"] = sdpAnswer.take(40_000)
            if (connectedAtMillis != null) updates["connectedAtMillis"] = connectedAtMillis
            if (endedAtMillis != null) updates["endedAtMillis"] = endedAtMillis
            if (durationSeconds != null) updates["durationSeconds"] = durationSeconds.coerceAtLeast(0L)
            callsCol().document(cleanCallId).update(updates).await()
            commDao.getCallById(cleanCallId)?.let {
                commDao.insertCall(it.copy(syncStatus = CommunicationConstants.SYNC_SYNCED))
            }
            Unit
        }
    }

    suspend fun addCallIceCandidate(
        callId: String,
        isCallerSide: Boolean,
        participantUids: List<String>,
        sdpMid: String,
        sdpMLineIndex: Int,
        candidate: String
    ) = withContext(Dispatchers.IO) {
        val uid = currentUid() ?: return@withContext
        val cleanCallId = CommIdHelper.sanitizeId(callId)
        val subCol = if (isCallerSide) "offerCandidates" else "answerCandidates"
        val candId = "CAND_${System.currentTimeMillis()}_${(1000..9999).random()}"
        runCatching {
            callsCol().document(cleanCallId).collection(subCol).document(candId).set(
                mapOf(
                    "candidate" to candidate.take(2048),
                    "sdpMid" to sdpMid.take(64),
                    "sdpMLineIndex" to sdpMLineIndex.coerceAtLeast(0),
                    "senderUid" to uid,
                    "participantUids" to participantUids.take(2),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }.onFailure {
            Log.w("CommRepo", "ICE candidate write failed: ${it.message}")
        }
    }

    fun observeRemoteIceCandidates(
        callId: String,
        listenToCallerSide: Boolean,
        scope: CoroutineScope,
        onCandidate: (RemoteIceCandidateData) -> Unit
    ) {
        val uid = currentUid() ?: return
        val cleanCallId = CommIdHelper.sanitizeId(callId)
        val subCol = if (listenToCallerSide) "offerCandidates" else "answerCandidates"
        val key = "${cleanCallId}_$subCol"
        callCandidateJobs[key]?.cancel()
        val seenIds = ConcurrentHashMap.newKeySet<String>()
        callCandidateJobs[key] = scope.launch(Dispatchers.IO) {
            callsCol().document(cleanCallId).collection(subCol)
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .catch { Log.w("CommRepo", "ICE listener ($subCol) error: ${it.message}") }
                .collect { qs ->
                    qs.documentChanges.forEach { change ->
                        if (change.type == DocumentChange.Type.ADDED) {
                            val d = change.document
                            if (seenIds.add(d.id)) {
                                val sender = d.getString("senderUid").orEmpty()
                                val sdp = d.getString("candidate").orEmpty()
                                val mid = d.getString("sdpMid").orEmpty()
                                val idx = (d.getLong("sdpMLineIndex") ?: 0L).toInt()
                                if (sdp.isNotBlank()) {
                                    onCandidate(RemoteIceCandidateData(d.id, sdp, mid, idx, sender))
                                }
                            }
                        }
                    }
                }
        }
    }

    fun stopCallCandidateListeners(callId: String) {
        val clean = CommIdHelper.sanitizeId(callId)
        callCandidateJobs.remove("${clean}_offerCandidates")?.cancel()
        callCandidateJobs.remove("${clean}_answerCandidates")?.cancel()
    }

    // ==================== GROUP MEETINGS & MULTI-PEER MESH ====================

    suspend fun createMeeting(
        meeting: MeetingRecordEntity,
        allMembers: List<MemberEntity>,
        memberships: List<GroupMembershipDoc>,
        commDao: CommunicationDao
    ): Result<MeetingRecordEntity> = withContext(Dispatchers.IO) {
        val uid = currentUid().orEmpty()
        val cleanId = CommIdHelper.sanitizeId(meeting.meetingId)
        val updated = meeting.copy(
            meetingId = cleanId,
            organizerUid = uid,
            syncStatus = CommunicationConstants.SYNC_PENDING
        )
        commDao.insertMeeting(updated)
        if (uid.isBlank()) return@withContext Result.success(updated)

        runCatching {
            meetingsCol().document(cleanId).set(
                mapOf(
                    "meetingId" to cleanId,
                    "title" to updated.title.take(150),
                    "agenda" to updated.agenda.take(1000),
                    "organizerId" to CommIdHelper.cleanMemberId(updated.organizerId),
                    "organizerUid" to uid,
                    "organizerName" to updated.organizerName.take(100),
                    "password" to updated.password.take(64),
                    "isInstant" to updated.isInstant,
                    "scheduledStartTime" to updated.scheduledStartTime,
                    "durationMinutes" to updated.durationMinutes.coerceIn(1, 720),
                    "status" to updated.status,
                    "coHostMemberIds" to updated.coHostMemberIdsList(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            allMembers.filter {
                it.isActive && !it.memberId.equals(updated.organizerId, ignoreCase = true)
            }.forEach { m ->
                val targetUid = resolvePeerUid(m.memberId, m.email, memberships).orEmpty()
                if (targetUid.isNotBlank() && targetUid != uid) {
                    pushCommNotification(
                        recipientMemberId = CommIdHelper.cleanMemberId(m.memberId),
                        recipientUid = targetUid,
                        senderMemberId = CommIdHelper.cleanMemberId(updated.organizerId),
                        senderUid = uid,
                        title = if (updated.isInstant) "Instant Meeting Started" else "Meeting Scheduled: ${updated.title}",
                        message = "ID: $cleanId${if (updated.password.isNotBlank()) " • Pass: ${updated.password}" else ""} • Host: ${updated.organizerName}",
                        type = CommunicationConstants.NOTIF_MEETING_INVITE,
                        referenceId = cleanId
                    )
                }
            }

            val synced = updated.copy(syncStatus = CommunicationConstants.SYNC_SYNCED)
            commDao.insertMeeting(synced)
            synced
        }
    }

    suspend fun updateMeetingStatus(
        meeting: MeetingRecordEntity,
        newStatus: String,
        allMembers: List<MemberEntity>,
        memberships: List<GroupMembershipDoc>,
        commDao: CommunicationDao
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val updated = meeting.copy(status = newStatus, syncStatus = CommunicationConstants.SYNC_PENDING)
        commDao.insertMeeting(updated)
        val uid = currentUid() ?: return@withContext Result.success(Unit)
        runCatching {
            meetingsCol().document(meeting.meetingId).update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (newStatus == CommunicationConstants.MEETING_CANCELLED) {
                allMembers.filter { !it.memberId.equals(meeting.organizerId, ignoreCase = true) }
                    .forEach { m ->
                        val targetUid = resolvePeerUid(m.memberId, m.email, memberships).orEmpty()
                        if (targetUid.isNotBlank() && targetUid != uid) {
                            pushCommNotification(
                                recipientMemberId = CommIdHelper.cleanMemberId(m.memberId),
                                recipientUid = targetUid,
                                senderMemberId = CommIdHelper.cleanMemberId(meeting.organizerId),
                                senderUid = uid,
                                title = "Meeting Cancelled: ${meeting.title}",
                                message = "${meeting.organizerName} cancelled meeting ${meeting.meetingId}.",
                                type = CommunicationConstants.NOTIF_MEETING_CANCEL,
                                referenceId = meeting.meetingId
                            )
                        }
                    }
            }
            commDao.insertMeeting(updated.copy(syncStatus = CommunicationConstants.SYNC_SYNCED))
        }
    }

    suspend fun joinMeetingRoom(
        meeting: MeetingRecordEntity,
        member: MemberEntity,
        audioMuted: Boolean,
        videoEnabled: Boolean,
        commDao: CommunicationDao
    ): Result<MeetingAttendanceEntity> = withContext(Dispatchers.IO) {
        val uid = currentUid().orEmpty()
        val cleanMeetingId = CommIdHelper.sanitizeId(meeting.meetingId)
        val cleanMemberId = CommIdHelper.cleanMemberId(member.memberId)
        val now = System.currentTimeMillis()
        val role = when {
            meeting.organizerId.equals(cleanMemberId, ignoreCase = true) || meeting.organizerUid == uid -> "HOST"
            cleanMemberId in meeting.coHostMemberIdsList() -> "CO_HOST"
            else -> "PARTICIPANT"
        }

        val participant = MeetingParticipantEntity(
            meetingId = cleanMeetingId,
            memberId = cleanMemberId,
            memberName = member.name.ifBlank { cleanMemberId },
            role = role,
            isAudioMuted = audioMuted,
            isVideoEnabled = videoEnabled,
            joinedTime = now,
            syncStatus = CommunicationConstants.SYNC_PENDING,
            uid = uid,
            mutedByHost = false,
            cameraDisabledByHost = false,
            isActiveInRoom = true
        )
        commDao.insertMeetingParticipant(participant)

        val attendance = MeetingAttendanceEntity(
            meetingId = cleanMeetingId,
            memberId = cleanMemberId,
            memberName = participant.memberName,
            joinedAt = now,
            leftAt = 0L,
            attendedDurationSeconds = 0L,
            syncStatus = CommunicationConstants.SYNC_PENDING
        )
        commDao.insertAttendance(attendance)

        if (uid.isNotBlank()) {
            runCatching {
                val pRef = meetingsCol().document(cleanMeetingId).collection("participants").document(cleanMemberId)
                val existing = pRef.get().await()
                if (existing.exists()) {
                    pRef.update(
                        mapOf(
                            "uid" to uid,
                            "memberName" to participant.memberName.take(100),
                            "role" to role,
                            "audioMuted" to audioMuted,
                            "videoEnabled" to videoEnabled,
                            "isActiveInRoom" to true,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    pRef.set(
                        mapOf(
                            "memberId" to cleanMemberId,
                            "uid" to uid,
                            "memberName" to participant.memberName.take(100),
                            "role" to role,
                            "audioMuted" to audioMuted,
                            "videoEnabled" to videoEnabled,
                            "mutedByHost" to false,
                            "cameraDisabledByHost" to false,
                            "isActiveInRoom" to true,
                            "joinedAtMillis" to now,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                val attId = "${cleanMemberId}_$now"
                meetingsCol().document(cleanMeetingId).collection("attendance").document(attId).set(
                    mapOf(
                        "memberId" to cleanMemberId,
                        "uid" to uid,
                        "memberName" to participant.memberName.take(100),
                        "joinedAtMillis" to now,
                        "leftAtMillis" to 0L,
                        "attendedDurationSeconds" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                if (meeting.status == CommunicationConstants.MEETING_UPCOMING && (role == "HOST" || role == "CO_HOST")) {
                    meetingsCol().document(cleanMeetingId).update(
                        mapOf(
                            "status" to CommunicationConstants.MEETING_ONGOING,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
        }
        Result.success(attendance)
    }

    suspend fun updateOwnMeetingMediaState(
        meetingId: String,
        memberId: String,
        audioMuted: Boolean,
        videoEnabled: Boolean,
        isActiveInRoom: Boolean = true,
        commDao: CommunicationDao
    ) = withContext(Dispatchers.IO) {
        val cleanMeetingId = CommIdHelper.sanitizeId(meetingId)
        val cleanMemberId = CommIdHelper.cleanMemberId(memberId)
        val existing = commDao.getMeetingParticipantsOnce(cleanMeetingId)
            .firstOrNull { it.memberId.equals(cleanMemberId, ignoreCase = true) }
        if (existing != null) {
            commDao.insertMeetingParticipant(
                existing.copy(
                    isAudioMuted = audioMuted,
                    isVideoEnabled = videoEnabled,
                    isActiveInRoom = isActiveInRoom
                )
            )
        }
        if (currentUid() == null) return@withContext
        runCatching {
            meetingsCol().document(cleanMeetingId).collection("participants").document(cleanMemberId).update(
                mapOf(
                    "audioMuted" to audioMuted,
                    "videoEnabled" to videoEnabled,
                    "isActiveInRoom" to isActiveInRoom,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun moderateMeetingParticipant(
        meetingId: String,
        target: MeetingParticipantEntity,
        muteAudio: Boolean? = null,
        disableCamera: Boolean? = null,
        promoteCoHost: Boolean? = null,
        removeFromRoom: Boolean = false,
        commDao: CommunicationDao
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanMeetingId = CommIdHelper.sanitizeId(meetingId)
        val cleanTargetId = CommIdHelper.cleanMemberId(target.memberId)
        val newRole = when (promoteCoHost) {
            true -> "CO_HOST"
            false -> "PARTICIPANT"
            null -> target.role
        }
        val mutedByHost = muteAudio ?: target.mutedByHost
        val camDisabledByHost = disableCamera ?: target.cameraDisabledByHost
        val audioMuted = if (muteAudio == true) true else target.isAudioMuted
        val videoEnabled = if (disableCamera == true) false else target.isVideoEnabled
        val activeInRoom = if (removeFromRoom) false else target.isActiveInRoom

        commDao.insertMeetingParticipant(
            target.copy(
                role = newRole,
                isAudioMuted = audioMuted,
                isVideoEnabled = videoEnabled,
                mutedByHost = mutedByHost,
                cameraDisabledByHost = camDisabledByHost,
                isActiveInRoom = activeInRoom
            )
        )
        if (currentUid() == null) return@withContext Result.success(Unit)
        runCatching {
            meetingsCol().document(cleanMeetingId).collection("participants").document(cleanTargetId).update(
                mapOf(
                    "role" to newRole,
                    "audioMuted" to audioMuted,
                    "videoEnabled" to videoEnabled,
                    "mutedByHost" to mutedByHost,
                    "cameraDisabledByHost" to camDisabledByHost,
                    "isActiveInRoom" to activeInRoom,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (promoteCoHost != null) {
                val op = if (promoteCoHost) FieldValue.arrayUnion(cleanTargetId) else FieldValue.arrayRemove(cleanTargetId)
                meetingsCol().document(cleanMeetingId).update(
                    mapOf(
                        "coHostMemberIds" to op,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Unit
        }
    }

    suspend fun leaveMeetingRoom(
        meetingId: String,
        memberId: String,
        joinedAtMillis: Long,
        commDao: CommunicationDao
    ) = withContext(Dispatchers.IO) {
        val cleanMeetingId = CommIdHelper.sanitizeId(meetingId)
        val cleanMemberId = CommIdHelper.cleanMemberId(memberId)
        val now = System.currentTimeMillis()
        val durationSec = ((now - joinedAtMillis) / 1000L).coerceAtLeast(0L)
        updateOwnMeetingMediaState(
            meetingId = cleanMeetingId,
            memberId = cleanMemberId,
            audioMuted = true,
            videoEnabled = false,
            isActiveInRoom = false,
            commDao = commDao
        )
        commDao.getMeetingAttendance(cleanMeetingId)
            .firstOrNull { it.memberId.equals(cleanMemberId, ignoreCase = true) && it.joinedAt == joinedAtMillis }
            ?.let { att ->
                commDao.updateAttendance(
                    att.copy(
                        leftAt = now,
                        attendedDurationSeconds = durationSec,
                        syncStatus = CommunicationConstants.SYNC_SYNCED
                    )
                )
            }
        if (currentUid() != null) {
            runCatching {
                val attId = "${cleanMemberId}_$joinedAtMillis"
                meetingsCol().document(cleanMeetingId).collection("attendance").document(attId).update(
                    mapOf(
                        "leftAtMillis" to now,
                        "attendedDurationSeconds" to durationSec,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    fun startMeetingRoomListeners(
        meetingId: String,
        myMemberId: String,
        commDao: CommunicationDao,
        scope: CoroutineScope,
        onParticipantsChanged: (List<MeetingParticipantEntity>) -> Unit,
        onSignalReceived: (MeetingSignalDoc) -> Unit
    ) {
        stopMeetingRoomListeners()
        val uid = currentUid() ?: return
        val cleanMeetingId = CommIdHelper.sanitizeId(meetingId)
        val cleanMyId = CommIdHelper.cleanMemberId(myMemberId)

        meetingJobs += scope.launch(Dispatchers.IO) {
            meetingsCol().document(cleanMeetingId).collection("participants").snapshots()
                .catch { Log.w("CommRepo", "Meeting participants listener error: ${it.message}") }
                .collect { qs ->
                    val list = qs.documents.mapNotNull { d ->
                        val mId = d.getString("memberId") ?: return@mapNotNull null
                        MeetingParticipantEntity(
                            meetingId = cleanMeetingId,
                            memberId = mId,
                            memberName = d.getString("memberName").orEmpty(),
                            role = d.getString("role") ?: "PARTICIPANT",
                            isAudioMuted = d.getBoolean("audioMuted") ?: false,
                            isVideoEnabled = d.getBoolean("videoEnabled") ?: true,
                            joinedTime = d.getLong("joinedAtMillis") ?: System.currentTimeMillis(),
                            syncStatus = CommunicationConstants.SYNC_SYNCED,
                            uid = d.getString("uid").orEmpty(),
                            mutedByHost = d.getBoolean("mutedByHost") ?: false,
                            cameraDisabledByHost = d.getBoolean("cameraDisabledByHost") ?: false,
                            isActiveInRoom = d.getBoolean("isActiveInRoom") ?: true
                        )
                    }
                    commDao.deleteMeetingParticipants(cleanMeetingId)
                    if (list.isNotEmpty()) {
                        commDao.insertMeetingParticipants(list)
                    }
                    onParticipantsChanged(list)
                }
        }

        val seenSignals = ConcurrentHashMap.newKeySet<String>()
        suspend fun processSignalsSnapshot(qs: QuerySnapshot) {
            qs.documentChanges.forEach { change ->
                if (change.type == DocumentChange.Type.ADDED) {
                    val d = change.document
                    if (seenSignals.add(d.id)) {
                        val signal = MeetingSignalDoc(
                            signalId = d.id,
                            fromUid = d.getString("fromUid").orEmpty(),
                            fromMemberId = d.getString("fromMemberId").orEmpty(),
                            toUid = d.getString("toUid").orEmpty(),
                            toMemberId = d.getString("toMemberId").orEmpty(),
                            signalType = d.getString("signalType").orEmpty(),
                            sdpOrCandidate = d.getString("sdpOrCandidate").orEmpty(),
                            sdpMid = d.getString("sdpMid").orEmpty(),
                            sdpMLineIndex = (d.getLong("sdpMLineIndex") ?: 0L).toInt()
                        )
                        val isFromPeer = !signal.fromMemberId.equals(cleanMyId, ignoreCase = true) ||
                            (signal.fromUid.isNotBlank() && signal.fromUid != uid)
                        if (isFromPeer && signal.sdpOrCandidate.isNotBlank()) {
                            onSignalReceived(signal)
                            runCatching { d.reference.delete().await() }
                        }
                    }
                }
            }
        }
        meetingJobs += scope.launch(Dispatchers.IO) {
            meetingsCol().document(cleanMeetingId).collection("signals")
                .whereEqualTo("toUid", uid)
                .snapshots()
                .catch { Log.w("CommRepo", "Meeting signals listener error: ${it.message}") }
                .collect { qs -> processSignalsSnapshot(qs) }
        }
        meetingJobs += scope.launch(Dispatchers.IO) {
            meetingsCol().document(cleanMeetingId).collection("signals")
                .whereEqualTo("toMemberId", cleanMyId)
                .snapshots()
                .catch { Log.w("CommRepo", "Meeting memberId signals listener error: ${it.message}") }
                .collect { qs -> processSignalsSnapshot(qs) }
        }
    }

    suspend fun sendMeetingSignal(
        meetingId: String,
        fromMemberId: String,
        toUid: String,
        toMemberId: String,
        signalType: String,
        sdpOrCandidate: String,
        sdpMid: String = "",
        sdpMLineIndex: Int = 0
    ) = withContext(Dispatchers.IO) {
        val uid = currentUid() ?: return@withContext
        val cleanMeetingId = CommIdHelper.sanitizeId(meetingId)
        val signalId = "SIG_${System.currentTimeMillis()}_${(1000..9999).random()}"
        runCatching {
            meetingsCol().document(cleanMeetingId).collection("signals").document(signalId).set(
                mapOf(
                    "fromUid" to uid,
                    "fromMemberId" to CommIdHelper.cleanMemberId(fromMemberId),
                    "toUid" to toUid,
                    "toMemberId" to CommIdHelper.cleanMemberId(toMemberId).ifBlank { "PEER" },
                    "signalType" to signalType,
                    "sdpOrCandidate" to sdpOrCandidate.take(40_000),
                    "sdpMid" to sdpMid.take(64),
                    "sdpMLineIndex" to sdpMLineIndex,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }.onFailure {
            Log.w("CommRepo", "Meeting signal write failed: ${it.message}")
        }
    }

    fun stopMeetingRoomListeners() {
        meetingJobs.forEach { it.cancel() }
        meetingJobs.clear()
    }

    suspend fun markNotificationRead(
        notification: NotificationRecordEntity,
        commDao: CommunicationDao
    ) = withContext(Dispatchers.IO) {
        val updated = notification.copy(isRead = true)
        commDao.insertNotification(updated)
        if (currentUid() == null) return@withContext
        runCatching {
            notificationsCol().document(notification.notificationId).update(
                mapOf("isRead" to true, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        }
    }

    suspend fun markAllNotificationsRead(
        memberId: String,
        commDao: CommunicationDao
    ) = withContext(Dispatchers.IO) {
        val cleanId = CommIdHelper.cleanMemberId(memberId)
        val unread = commDao.getNotificationsOnce(cleanId).filter { !it.isRead }
        commDao.markAllNotificationsRead(cleanId)
        if (currentUid() == null) return@withContext
        unread.forEach { n ->
            runCatching {
                notificationsCol().document(n.notificationId).update(
                    mapOf("isRead" to true, "updatedAt" to FieldValue.serverTimestamp())
                ).await()
            }
        }
    }

    suspend fun pushCommNotification(
        recipientMemberId: String,
        recipientUid: String,
        senderMemberId: String,
        senderUid: String,
        title: String,
        message: String,
        type: String,
        referenceId: String
    ) {
        val notifId = CommIdHelper.sanitizeId("NTF_${System.currentTimeMillis()}_${(100..999).random()}")
        val now = System.currentTimeMillis()
        runCatching {
            notificationsCol().document(notifId).set(
                mapOf(
                    "notificationId" to notifId,
                    "recipientMemberId" to CommIdHelper.cleanMemberId(recipientMemberId),
                    "recipientUid" to recipientUid,
                    "senderMemberId" to CommIdHelper.cleanMemberId(senderMemberId),
                    "senderUid" to senderUid,
                    "title" to title.ifBlank { "RSG Notification" }.take(150),
                    "message" to message.ifBlank { "Update" }.take(1000),
                    "type" to type.take(40),
                    "referenceId" to referenceId.take(128),
                    "isRead" to false,
                    "clientTimestamp" to now,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun flushPendingQueue(
        actor: MemberEntity,
        commDao: CommunicationDao
    ) = withContext(Dispatchers.IO) {
        val uid = currentUid() ?: return@withContext
        val cleanActorId = CommIdHelper.cleanMemberId(actor.memberId)

        commDao.getPendingConversationsOnce().forEach { conv ->
            val memIds = conv.participantMemberIdsList().ifEmpty { listOf(cleanActorId) }
            val uids = (conv.participantUidsList() + uid).distinct().take(50)
            runCatching {
                val docRef = conversationsCol().document(conv.conversationId)
                val snap = docRef.get().await()
                if (snap.exists()) {
                    docRef.update(
                        mapOf(
                            "title" to conv.title.ifBlank { "RSG Chat" }.take(120),
                            "participantMemberIds" to memIds,
                            "participantUids" to uids,
                            "lastMessageText" to conv.lastMessageText.take(1000),
                            "lastMessageTime" to conv.lastMessageTime,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    docRef.set(
                        mapOf(
                            "conversationId" to conv.conversationId,
                            "title" to conv.title.ifBlank { "RSG Chat" }.take(120),
                            "isGroup" to conv.isGroup,
                            "participantMemberIds" to memIds,
                            "participantUids" to uids,
                            "adminMemberId" to conv.adminMemberId.ifBlank { cleanActorId },
                            "createdByUid" to uid,
                            "lastMessageText" to conv.lastMessageText.take(1000),
                            "lastMessageTime" to conv.lastMessageTime,
                            "isDeleted" to conv.isDeleted,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                commDao.insertConversation(conv.copy(syncStatus = CommunicationConstants.SYNC_SYNCED))
            }
        }

        commDao.getPendingMessagesOnce().forEach { msg ->
            val conv = commDao.getConversationById(msg.conversationId)
            val memIds = conv?.participantMemberIdsList()?.ifEmpty { listOf(cleanActorId) } ?: listOf(cleanActorId)
            val uids = ((conv?.participantUidsList() ?: emptyList()) + uid).distinct().take(50)
            runCatching {
                val msgRef = messagesCol(msg.conversationId).document(msg.messageId)
                val snap = msgRef.get().await()
                if (snap.exists()) {
                    msgRef.update(
                        mapOf(
                            "text" to msg.text.take(4000),
                            "isEdited" to msg.isEdited,
                            "isDeleted" to msg.isDeleted,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    msgRef.set(
                        mapOf(
                            "messageId" to msg.messageId,
                            "conversationId" to msg.conversationId,
                            "participantUids" to uids,
                            "participantMemberIds" to memIds,
                            "senderId" to msg.senderId.ifBlank { cleanActorId },
                            "senderUid" to uid,
                            "senderName" to msg.senderName.ifBlank { actor.name }.take(100),
                            "text" to msg.text.take(4000),
                            "attachmentType" to msg.attachmentType,
                            "attachmentName" to msg.attachmentName.take(200),
                            "attachmentUri" to msg.attachmentUri.take(750_000),
                            "replyToMessageId" to msg.replyToMessageId.take(128),
                            "replyToText" to msg.replyToText.take(300),
                            "forwardedFrom" to msg.forwardedFrom.take(120),
                            "deliveredToMemberIds" to msg.deliveredToList().ifEmpty { listOf(cleanActorId) },
                            "seenByMemberIds" to msg.seenByList().ifEmpty { listOf(cleanActorId) },
                            "isEdited" to msg.isEdited,
                            "isDeleted" to msg.isDeleted,
                            "clientTimestamp" to msg.timestamp,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                commDao.insertMessage(msg.copy(syncStatus = CommunicationConstants.SYNC_SYNCED))
            }
        }

        commDao.getPendingMeetingsOnce().forEach { mtg ->
            runCatching {
                val mRef = meetingsCol().document(mtg.meetingId)
                val snap = mRef.get().await()
                if (snap.exists()) {
                    mRef.update(
                        mapOf(
                            "title" to mtg.title.take(150),
                            "agenda" to mtg.agenda.take(1000),
                            "password" to mtg.password.take(64),
                            "scheduledStartTime" to mtg.scheduledStartTime,
                            "durationMinutes" to mtg.durationMinutes.coerceIn(1, 720),
                            "status" to mtg.status,
                            "coHostMemberIds" to mtg.coHostMemberIdsList(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    mRef.set(
                        mapOf(
                            "meetingId" to mtg.meetingId,
                            "title" to mtg.title.take(150),
                            "agenda" to mtg.agenda.take(1000),
                            "organizerId" to mtg.organizerId,
                            "organizerUid" to uid,
                            "organizerName" to mtg.organizerName.take(100),
                            "password" to mtg.password.take(64),
                            "isInstant" to mtg.isInstant,
                            "scheduledStartTime" to mtg.scheduledStartTime,
                            "durationMinutes" to mtg.durationMinutes.coerceIn(1, 720),
                            "status" to mtg.status,
                            "coHostMemberIds" to mtg.coHostMemberIdsList(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                commDao.insertMeeting(mtg.copy(syncStatus = CommunicationConstants.SYNC_SYNCED))
            }
        }
    }

    private fun parseConversationDoc(data: Map<String, Any>?): ConversationEntity? {
        if (data == null) return null
        val id = (data["conversationId"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val partIds = (data["participantMemberIds"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        val partUids = (data["participantUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        return ConversationEntity(
            conversationId = id,
            title = (data["title"] as? String) ?: "RSG Chat",
            isGroup = (data["isGroup"] as? Boolean) ?: false,
            adminMemberId = (data["adminMemberId"] as? String) ?: "RSG-000",
            createdAt = (data["lastMessageTime"] as? Number)?.toLong() ?: System.currentTimeMillis(),
            lastMessageText = (data["lastMessageText"] as? String).orEmpty(),
            lastMessageTime = (data["lastMessageTime"] as? Number)?.toLong() ?: System.currentTimeMillis(),
            syncStatus = CommunicationConstants.SYNC_SYNCED,
            isDeleted = (data["isDeleted"] as? Boolean) ?: false,
            participantIdsCsv = partIds.joinToString(","),
            participantUidsCsv = partUids.joinToString(",")
        )
    }

    private fun parseMessageDoc(data: Map<String, Any>?, localMemberId: String): MessageEntity? {
        if (data == null) return null
        val msgId = (data["messageId"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val convId = (data["conversationId"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val senderId = (data["senderId"] as? String).orEmpty()
        val delivered = (data["deliveredToMemberIds"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        val seen = (data["seenByMemberIds"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        val status = when {
            seen.any { !it.equals(senderId, ignoreCase = true) } -> CommunicationConstants.STATUS_SEEN
            delivered.any { !it.equals(senderId, ignoreCase = true) } -> CommunicationConstants.STATUS_DELIVERED
            else -> CommunicationConstants.STATUS_SENT
        }
        return MessageEntity(
            messageId = msgId,
            conversationId = convId,
            senderId = senderId,
            senderName = (data["senderName"] as? String).orEmpty(),
            text = (data["text"] as? String).orEmpty(),
            attachmentType = (data["attachmentType"] as? String) ?: CommunicationConstants.ATTACH_NONE,
            attachmentUri = (data["attachmentUri"] as? String).orEmpty(),
            replyToMessageId = (data["replyToMessageId"] as? String).orEmpty(),
            isEdited = (data["isEdited"] as? Boolean) ?: false,
            isDeleted = (data["isDeleted"] as? Boolean) ?: false,
            deliveryStatus = status,
            timestamp = (data["clientTimestamp"] as? Number)?.toLong() ?: System.currentTimeMillis(),
            syncStatus = CommunicationConstants.SYNC_SYNCED,
            senderUid = (data["senderUid"] as? String).orEmpty(),
            attachmentName = (data["attachmentName"] as? String).orEmpty(),
            replyToText = (data["replyToText"] as? String).orEmpty(),
            forwardedFrom = (data["forwardedFrom"] as? String).orEmpty(),
            deliveredToCsv = delivered.joinToString(","),
            seenByCsv = seen.joinToString(",")
        )
    }

    private fun parseCallDoc(data: Map<String, Any>?): CallSignalingDoc? {
        if (data == null) return null
        val callId = (data["callId"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val partUids = (data["participantUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        val callerMemId = (data["callerMemberId"] as? String).orEmpty()
        val receiverMemId = (data["receiverMemberId"] as? String).orEmpty()
        val partMemIds = (data["participantMemberIds"] as? List<*>)?.mapNotNull { it as? String }
            ?: listOf(callerMemId, receiverMemId).filter { it.isNotBlank() }
        return CallSignalingDoc(
            callId = callId,
            callerMemberId = callerMemId,
            callerUid = (data["callerUid"] as? String).orEmpty(),
            callerName = (data["callerName"] as? String).orEmpty(),
            receiverMemberId = receiverMemId,
            receiverUid = (data["receiverUid"] as? String).orEmpty(),
            receiverName = (data["receiverName"] as? String).orEmpty(),
            participantUids = partUids,
            participantMemberIds = partMemIds,
            callType = (data["callType"] as? String) ?: CommunicationConstants.CALL_AUDIO,
            state = (data["state"] as? String) ?: CommunicationConstants.CALL_ENDED,
            sdpOffer = (data["sdpOffer"] as? String).orEmpty(),
            sdpAnswer = (data["sdpAnswer"] as? String).orEmpty(),
            startedAtMillis = (data["startedAtMillis"] as? Number)?.toLong() ?: 0L,
            connectedAtMillis = (data["connectedAtMillis"] as? Number)?.toLong() ?: 0L,
            endedAtMillis = (data["endedAtMillis"] as? Number)?.toLong() ?: 0L,
            durationSeconds = (data["durationSeconds"] as? Number)?.toLong() ?: 0L
        )
    }

    private fun parseMeetingDoc(data: Map<String, Any>?): MeetingRecordEntity? {
        if (data == null) return null
        val id = (data["meetingId"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val coHosts = (data["coHostMemberIds"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        return MeetingRecordEntity(
            meetingId = id,
            title = (data["title"] as? String) ?: "RSG Meeting",
            agenda = (data["agenda"] as? String).orEmpty(),
            organizerId = (data["organizerId"] as? String).orEmpty(),
            organizerName = (data["organizerName"] as? String).orEmpty(),
            password = (data["password"] as? String).orEmpty(),
            scheduledStartTime = (data["scheduledStartTime"] as? Number)?.toLong() ?: System.currentTimeMillis(),
            durationMinutes = (data["durationMinutes"] as? Number)?.toInt() ?: 45,
            status = (data["status"] as? String) ?: CommunicationConstants.MEETING_UPCOMING,
            syncStatus = CommunicationConstants.SYNC_SYNCED,
            organizerUid = (data["organizerUid"] as? String).orEmpty(),
            isInstant = (data["isInstant"] as? Boolean) ?: false,
            coHostMemberIdsCsv = coHosts.joinToString(",")
        )
    }

    private fun parseNotificationDoc(data: Map<String, Any>?): NotificationRecordEntity? {
        if (data == null) return null
        val id = (data["notificationId"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        return NotificationRecordEntity(
            notificationId = id,
            recipientMemberId = (data["recipientMemberId"] as? String).orEmpty(),
            title = (data["title"] as? String) ?: "RSG Notification",
            message = (data["message"] as? String).orEmpty(),
            type = (data["type"] as? String) ?: CommunicationConstants.NOTIF_MESSAGE,
            referenceId = (data["referenceId"] as? String).orEmpty(),
            isRead = (data["isRead"] as? Boolean) ?: false,
            timestamp = (data["clientTimestamp"] as? Number)?.toLong() ?: System.currentTimeMillis(),
            syncStatus = CommunicationConstants.SYNC_SYNCED
        )
    }
}
