package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

data class CloudSyncStatusSnapshot(
    val isConnected: Boolean = false,
    val isCloudAdmin: Boolean = false,
    val userEmail: String = "",
    val lastSyncedAtMillis: Long = 0L,
    val lastError: String? = null,
    val memberships: List<GroupMembershipDoc> = emptyList()
)

class FirestoreSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val roomApplyMutex = Mutex()
    private val bootstrapMutex = Mutex()
    private val lastPushedTsByDomain = ConcurrentHashMap<String, Long>()
    private val lastAppliedTsByDomain = ConcurrentHashMap<String, Long>()

    private val _cloudStatus = MutableStateFlow(CloudSyncStatusSnapshot())
    val cloudStatus: StateFlow<CloudSyncStatusSnapshot> = _cloudStatus.asStateFlow()

    private var listenerJobs: MutableList<Job> = mutableListOf()
    private var membershipsListenerJob: Job? = null
    @Volatile private var activeListenersUid: String? = null
    @Volatile private var isGroupOwnerCached: Boolean = false
    @Volatile private var membershipRoleCached: String = "MEMBER"
    @Volatile private var lastDaoRef: RsgDao? = null
    @Volatile private var lastLivestockDaoRef: LivestockDao? = null
    @Volatile private var lastPdDaoRef: ProfitDistributionDao? = null
    @Volatile private var lastScopeRef: CoroutineScope? = null
    @Volatile private var pendingLinkedMemberId: String? = null
    @Volatile var onRemoteNoticesArrived: ((List<NoticeEntity>) -> Unit)? = null

    fun isSignedIn(): Boolean = auth.currentUser != null

    fun hasActiveListeners(): Boolean {
        val uid = auth.currentUser?.uid ?: return false
        return activeListenersUid == uid && listenerJobs.any { it.isActive }
    }

    private fun nextMonotonicSyncTs(domainId: String): Long {
        val now = System.currentTimeMillis()
        val lastPushed = lastPushedTsByDomain[domainId] ?: 0L
        val lastApplied = lastAppliedTsByDomain[domainId] ?: 0L
        return maxOf(now, lastPushed + 1L, lastApplied + 1L)
    }

    private suspend fun isEmailMatchedRsgAdmin(dao: RsgDao, linkedIdOverride: String? = null): Boolean {
        val user = auth.currentUser ?: return false
        val email = user.email?.trim().orEmpty()
        if (!user.isEmailVerified || email.isBlank()) return false
        val targetMemberId = linkedIdOverride?.takeIf { it.isNotBlank() }
            ?: dao.getAppSettingsOnce()?.currentLoggedInMemberId?.takeIf { it.isNotBlank() }
            ?: return false
        val member = dao.getMemberByMemberId(targetMemberId) ?: return false
        return member.isActive &&
            member.userRole != UserRole.MEMBER &&
            member.email.trim().equals(email, ignoreCase = true)
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Google Sign-In required before accessing RSG Cloud.")
    }

    private fun normalizeLinkedMemberId(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isBlank()) return ""
        return RsgSyncConstants.sanitizeId(trimmed.uppercase()).take(32)
    }

    private fun isBootstrappedAdminUser(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified &&
                user.email?.equals(RsgSyncConstants.BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true) == true
    }

    private fun groupDocRef() = db.collection("groups").document(RsgSyncConstants.GROUP_ID)

    private fun membershipDocRef(uid: String) =
        groupDocRef().collection("memberships").document(uid)

    private fun domainDocRef(domainId: String) =
        groupDocRef().collection("sync_state").document(domainId)

    private fun docFileRef(docCode: String) =
        groupDocRef().collection("doc_files").document(RsgSyncConstants.sanitizeId(docCode))

    private fun userDocRef(uid: String) = db.collection("users").document(uid)

    suspend fun bootstrapAndStartListeners(
        dao: RsgDao,
        scope: CoroutineScope,
        livestockDao: LivestockDao? = lastLivestockDaoRef,
        pdDao: ProfitDistributionDao? = lastPdDaoRef
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        bootstrapMutex.withLock {
            val uid = auth.currentUser?.uid
            if (uid.isNullOrBlank()) {
                return@withContext Result.failure(IllegalStateException("Not signed in with Google."))
            }
            lastDaoRef = dao
            if (livestockDao != null) lastLivestockDaoRef = livestockDao
            if (pdDao != null) lastPdDaoRef = pdDao
            lastScopeRef = scope
            if (activeListenersUid == uid && listenerJobs.any { it.isActive }) {
                return@withContext Result.success(true)
            }
            val user = auth.currentUser!!
            val email = user.email.orEmpty()
            val displayName = user.displayName?.ifBlank { null }
                ?: email.substringBefore("@").ifBlank { "RSG Member" }

            try {
                // 1. Upsert user profile doc (/users/{uid})
                val existingProfile = userDocRef(uid).get().await()
                val localSettings = dao.getAppSettingsOnce() ?: AppSettingsEntity()
                val initialLinkedId = normalizeLinkedMemberId(
                    pendingLinkedMemberId?.takeIf { it.isNotBlank() }
                        ?: localSettings.currentLoggedInMemberId
                )
                val profilePayload = RsgFirestoreMapper.userProfilePayload(
                    uid = uid,
                    displayName = displayName,
                    email = email,
                    linkedMemberId = initialLinkedId.ifBlank { null },
                    includeCreatedAt = !existingProfile.exists()
                )
                if (existingProfile.exists()) {
                    val updates = profilePayload.filterKeys { it != "userId" && it != "createdAt" }
                    userDocRef(uid).update(updates).await()
                } else {
                    userDocRef(uid).set(profilePayload).await()
                }

                // 2. Ensure membership exists FIRST so /groups/rsg_rising_star allow-get passes for all non-owner devices
                var isExplicitCloudAdmin = isBootstrappedAdminUser()
                isGroupOwnerCached = false
                membershipRoleCached = if (isExplicitCloudAdmin) "ADMIN" else "MEMBER"

                val existingMembership = membershipDocRef(uid).get().await()
                if (!existingMembership.exists()) {
                    val initialRole = if (isExplicitCloudAdmin) "ADMIN" else "MEMBER"
                    val joinPayload = buildMembershipPayload(
                        uid = uid,
                        role = initialRole,
                        displayName = displayName,
                        email = email,
                        linkedMemberId = initialLinkedId.ifBlank { null },
                        includeCreatedAt = true
                    )
                    val joinedExisting = try {
                        membershipDocRef(uid).set(joinPayload).await()
                        true
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        false
                    }

                    if (joinedExisting) {
                        val groupSnap = groupDocRef().get().await()
                        val workspace = groupSnap.toObject(
                            GroupWorkspaceDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                        isGroupOwnerCached = workspace?.ownerId == uid
                        pullAllDomainsIntoDaoLocked(
                            dao = dao,
                            workspace = workspace,
                            preferServer = true,
                            clearMissingNonMemberDomains = true
                        )
                        val latestPending = normalizeLinkedMemberId(pendingLinkedMemberId)
                        if (latestPending.isNotBlank() && latestPending != initialLinkedId) {
                            runCatching {
                                userDocRef(uid).update(
                                    mapOf("linkedMemberId" to latestPending, "updatedAt" to FieldValue.serverTimestamp())
                                ).await()
                                membershipDocRef(uid).update(
                                    mapOf("linkedMemberId" to latestPending, "updatedAt" to FieldValue.serverTimestamp())
                                ).await()
                            }
                        }
                    } else {
                        // Group document does not exist yet — create workspace and seed initial records
                        val now = System.currentTimeMillis()
                        val workspacePayload = mapOf(
                            "ownerId" to uid,
                            "groupName" to RsgSyncConstants.DEFAULT_GROUP_NAME,
                            "joinCode" to RsgSyncConstants.DEFAULT_JOIN_CODE,
                            "syncTimestamp" to now,
                            "updatedByUid" to uid,
                            "sharedSettings" to RsgFirestoreMapper.sharedSettingsToMap(localSettings),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        val createdWorkspace = try {
                            groupDocRef().set(workspacePayload).await()
                            true
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            false
                        }
                        if (createdWorkspace) {
                            isExplicitCloudAdmin = true
                            isGroupOwnerCached = true
                            membershipRoleCached = "ADMIN"
                            val ownerMemberPayload = buildMembershipPayload(
                                uid = uid,
                                role = "ADMIN",
                                displayName = displayName,
                                email = email,
                                linkedMemberId = initialLinkedId,
                                includeCreatedAt = true
                            )
                            membershipDocRef(uid).set(ownerMemberPayload).await()
                            pushAllDomainsFromDao(dao, now).getOrThrow()
                        } else {
                            // Another device raced to create the workspace; retry joining it
                            membershipDocRef(uid).set(joinPayload).await()
                            val groupSnap = groupDocRef().get().await()
                            val workspace = groupSnap.toObject(
                                GroupWorkspaceDoc::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                            isGroupOwnerCached = workspace?.ownerId == uid
                            pullAllDomainsIntoDaoLocked(
                                dao = dao,
                                workspace = workspace,
                                preferServer = true,
                                clearMissingNonMemberDomains = true
                            )
                        }
                    }
                } else {
                    val currentMem = existingMembership.toObject(
                        GroupMembershipDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    val remoteRole = currentMem?.role ?: "MEMBER"
                    membershipRoleCached = remoteRole
                    if (remoteRole == "ADMIN") isExplicitCloudAdmin = true

                    val groupSnap = groupDocRef().get().await()
                    if (!groupSnap.exists()) {
                        val now = System.currentTimeMillis()
                        val workspacePayload = mapOf(
                            "ownerId" to uid,
                            "groupName" to RsgSyncConstants.DEFAULT_GROUP_NAME,
                            "joinCode" to RsgSyncConstants.DEFAULT_JOIN_CODE,
                            "syncTimestamp" to now,
                            "updatedByUid" to uid,
                            "sharedSettings" to RsgFirestoreMapper.sharedSettingsToMap(localSettings),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        groupDocRef().set(workspacePayload).await()
                        isExplicitCloudAdmin = true
                        isGroupOwnerCached = true
                        membershipRoleCached = "ADMIN"
                        pushAllDomainsFromDao(dao, now).getOrThrow()
                    } else {
                        val workspace = groupSnap.toObject(
                            GroupWorkspaceDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                        val isOwner = workspace?.ownerId == uid
                        isGroupOwnerCached = isOwner
                        if (isOwner) isExplicitCloudAdmin = true

                        var effectiveLinkedId = initialLinkedId
                        if (effectiveLinkedId.isBlank()) {
                            effectiveLinkedId = normalizeLinkedMemberId(currentMem?.linkedMemberId)
                        }

                        val updates = mutableMapOf<String, Any>(
                            "displayName" to displayName.take(100),
                            "email" to email.take(200),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        if (initialLinkedId.isNotBlank()) {
                            updates["linkedMemberId"] = initialLinkedId
                        }
                        if (isExplicitCloudAdmin && remoteRole != "ADMIN") {
                            updates["role"] = "ADMIN"
                            membershipRoleCached = "ADMIN"
                        }
                        membershipDocRef(uid).update(updates).await()

                        pullAllDomainsIntoDaoLocked(
                            dao = dao,
                            workspace = workspace,
                            preferServer = true,
                            clearMissingNonMemberDomains = true
                        )
                        val latestPending = normalizeLinkedMemberId(pendingLinkedMemberId)
                        if (latestPending.isNotBlank() && latestPending != effectiveLinkedId) {
                            runCatching {
                                userDocRef(uid).update(
                                    mapOf("linkedMemberId" to latestPending, "updatedAt" to FieldValue.serverTimestamp())
                                ).await()
                                membershipDocRef(uid).update(
                                    mapOf("linkedMemberId" to latestPending, "updatedAt" to FieldValue.serverTimestamp())
                                ).await()
                            }
                        }
                    }
                }

                val isEffectiveCloudAdmin = isExplicitCloudAdmin ||
                    isEmailMatchedRsgAdmin(dao, initialLinkedId.ifBlank { normalizeLinkedMemberId(pendingLinkedMemberId) })
                _cloudStatus.value = _cloudStatus.value.copy(
                    isConnected = true,
                    isCloudAdmin = isEffectiveCloudAdmin,
                    userEmail = email,
                    lastSyncedAtMillis = System.currentTimeMillis(),
                    lastError = null
                )

                startRealtimeListeners(dao, scope, uid, isEffectiveCloudAdmin)
                Result.success(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val json = handleFirestoreError(e, OperationType.WRITE, groupDocRef().path)
                _cloudStatus.value = _cloudStatus.value.copy(
                    isConnected = false,
                    userEmail = email,
                    lastError = formatFriendlyFirestoreError(e, json)
                )
                Result.failure(e)
            }
        }
    }

    private fun buildMembershipPayload(
        uid: String,
        role: String,
        displayName: String,
        email: String,
        linkedMemberId: String?,
        includeCreatedAt: Boolean
    ): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "userId" to uid,
            "groupId" to RsgSyncConstants.GROUP_ID,
            "joinCode" to RsgSyncConstants.DEFAULT_JOIN_CODE,
            "role" to role,
            "displayName" to displayName.ifBlank { "RSG Member" }.take(100),
            "email" to email.take(200),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!linkedMemberId.isNullOrBlank()) {
            map["linkedMemberId"] = normalizeLinkedMemberId(linkedMemberId)
        }
        if (includeCreatedAt) {
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        return map
    }

    private fun startRealtimeListeners(
        dao: RsgDao,
        scope: CoroutineScope,
        uid: String,
        isInitialCloudAdmin: Boolean
    ) {
        stopListeners()
        activeListenersUid = uid

        // 1. Workspace settings listener
        listenerJobs += scope.launch(Dispatchers.IO) {
            observeWorkspaceDocument(uid)
                .catch { error ->
                    val fsErr = extractFirestoreException(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        val root = fsErr ?: error
                        handleFirestoreError(root, OperationType.GET, groupDocRef().path)
                        _cloudStatus.value = _cloudStatus.value.copy(lastError = root.message)
                    }
                }
                .collect { snap ->
                    if (!snap.exists() || snap.metadata.hasPendingWrites()) return@collect
                    val workspace = snap.toObject(
                        GroupWorkspaceDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: return@collect
                    applyWorkspaceSettingsToRoom(dao, workspace)
                }
        }

        // 2. Domain-partitioned real-time listeners (all 8 domains)
        RsgSyncConstants.ALL_DOMAINS.forEach { domainId ->
            listenerJobs += scope.launch(Dispatchers.IO) {
                observeDomainDocument(uid, domainId)
                    .catch { error ->
                        val fsErr = extractFirestoreException(error)
                        if (fsErr == null && error is CancellationException) throw error
                        if (auth.currentUser?.uid == uid) {
                            val root = fsErr ?: error
                            handleFirestoreError(root, OperationType.GET, domainDocRef(domainId).path)
                            _cloudStatus.value = _cloudStatus.value.copy(lastError = root.message)
                        }
                    }
                    .collect { snap ->
                        if (!snap.exists() || snap.metadata.hasPendingWrites()) return@collect
                        val domainDoc = snap.toObject(
                            SyncDomainDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: return@collect

                        val lastPushed = lastPushedTsByDomain[domainId] ?: 0L
                        val lastApplied = lastAppliedTsByDomain[domainId] ?: 0L
                        if (domainDoc.updatedByUid == uid && domainDoc.syncTimestamp <= lastPushed) {
                            return@collect
                        }
                        // Guard against stale replay only for our own UID; never drop other admins' updates due to device clock skew
                        if (domainDoc.updatedByUid == uid && domainDoc.syncTimestamp > 0L && domainDoc.syncTimestamp < lastApplied) {
                            return@collect
                        }

                        applyDomainSnapshotToRoom(dao, domainId, domainDoc, notifyOnNewNotices = true)
                        lastAppliedTsByDomain[domainId] = maxOf(lastApplied, domainDoc.syncTimestamp)
                        if (domainId == RsgSyncConstants.DOMAIN_MEMBERS) {
                            val effectiveAdmin = isBootstrappedAdminUser() ||
                                isGroupOwnerCached ||
                                membershipRoleCached == "ADMIN" ||
                                isEmailMatchedRsgAdmin(dao)
                            _cloudStatus.value = _cloudStatus.value.copy(
                                isCloudAdmin = effectiveAdmin,
                                lastError = null
                            )
                            if (effectiveAdmin) {
                                startMembershipsAdminListenerIfNeeded(scope, uid)
                            }
                        }
                        _cloudStatus.value = _cloudStatus.value.copy(
                            isConnected = true,
                            lastSyncedAtMillis = System.currentTimeMillis(),
                            lastError = null
                        )
                    }
            }
        }

        // 3. Self membership listener so instant ADMIN promotion or linkedMemberId change updates local capability live
        listenerJobs += scope.launch(Dispatchers.IO) {
            observeSelfMembership(uid)
                .catch { error ->
                    val fsErr = extractFirestoreException(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, membershipDocRef(uid).path)
                    }
                }
                .collect { snap ->
                    val membership = snap.toObject(
                        GroupMembershipDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: return@collect
                    membershipRoleCached = membership.role
                    val effectiveAdmin = isBootstrappedAdminUser() ||
                        isGroupOwnerCached ||
                        membership.role == "ADMIN" ||
                        isEmailMatchedRsgAdmin(dao, membership.linkedMemberId)
                    _cloudStatus.value = _cloudStatus.value.copy(
                        isCloudAdmin = effectiveAdmin,
                        lastError = null
                    )
                    if (effectiveAdmin) {
                        startMembershipsAdminListenerIfNeeded(scope, uid)
                    }
                }
        }

        // 4. Cloud Admin device-list listener for promoting/managing secondary Admin devices
        if (isInitialCloudAdmin) {
            startMembershipsAdminListenerIfNeeded(scope, uid)
        }
    }

    private fun startMembershipsAdminListenerIfNeeded(scope: CoroutineScope, uid: String) {
        if (membershipsListenerJob?.isActive == true) return
        val job = scope.launch(Dispatchers.IO) {
            observeAllMembershipsForCloudAdmin(uid)
                .catch { error ->
                    val fsErr = extractFirestoreException(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(
                            fsErr ?: error,
                            OperationType.LIST,
                            groupDocRef().collection("memberships").path
                        )
                    }
                }
                .collect { list ->
                    _cloudStatus.value = _cloudStatus.value.copy(memberships = list)
                }
        }
        membershipsListenerJob = job
        listenerJobs += job
    }

    private fun observeWorkspaceDocument(uid: String): Flow<DocumentSnapshot> {
        if (auth.currentUser?.uid != uid || uid.isBlank()) {
            return flow { }
        }
        return groupDocRef().snapshots()
    }

    private fun observeDomainDocument(uid: String, domainId: String): Flow<DocumentSnapshot> {
        if (auth.currentUser?.uid != uid || uid.isBlank()) {
            return flow { }
        }
        return domainDocRef(domainId).snapshots()
    }

    private fun observeSelfMembership(uid: String): Flow<DocumentSnapshot> {
        if (auth.currentUser?.uid != uid || uid.isBlank()) {
            return flow { }
        }
        return membershipDocRef(uid).snapshots()
    }

    private fun observeAllMembershipsForCloudAdmin(uid: String): Flow<List<GroupMembershipDoc>> {
        if (auth.currentUser?.uid != uid || uid.isBlank()) {
            return flow { }
        }
        return groupDocRef().collection("memberships")
            .snapshots()
            .let { upstream ->
                flow {
                    upstream.collect { qs ->
                        emit(
                            qs.toObjects(
                                GroupMembershipDoc::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        )
                    }
                }
            }
    }

    fun stopListeners(resetStatus: Boolean = false) {
        activeListenersUid = null
        membershipsListenerJob?.cancel()
        membershipsListenerJob = null
        listenerJobs.forEach { it.cancel() }
        listenerJobs.clear()
        if (resetStatus) {
            isGroupOwnerCached = false
            membershipRoleCached = "MEMBER"
            _cloudStatus.value = CloudSyncStatusSnapshot()
        }
    }

    private suspend fun applyWorkspaceSettingsToRoom(
        dao: RsgDao,
        workspace: GroupWorkspaceDoc
    ) = roomApplyMutex.withLock {
        val local = dao.getAppSettingsOnce() ?: AppSettingsEntity()
        val merged = RsgFirestoreMapper.mergeSharedSettings(
            local = local,
            map = workspace.sharedSettings,
            remoteTimestamp = workspace.syncTimestamp
        )
        if (merged != local) {
            dao.saveAppSettings(merged)
        }
    }

    private val pdDomainsSet = setOf(
        RsgSyncConstants.DOMAIN_PD_RUNS,
        RsgSyncConstants.DOMAIN_PD_STATEMENTS,
        RsgSyncConstants.DOMAIN_PD_PAYMENTS,
        RsgSyncConstants.DOMAIN_PD_GROUP_LEDGER,
        RsgSyncConstants.DOMAIN_PD_WELFARE_LEDGER,
        RsgSyncConstants.DOMAIN_PD_PERIODS,
        RsgSyncConstants.DOMAIN_PD_LEDGER,
        RsgSyncConstants.DOMAIN_PD_APPROVALS
    )

    private suspend fun clearMissingDomainFromRoom(dao: RsgDao, domainId: String) {
        if (domainId in pdDomainsSet) {
            // Financial Profit Distribution records are never deleted when a cloud domain doc does not yet exist.
            return
        }
        roomApplyMutex.withLock {
            when (domainId) {
                RsgSyncConstants.DOMAIN_FUNDS -> dao.replaceFundsSynced(emptyList())
                RsgSyncConstants.DOMAIN_INVESTMENTS -> dao.replaceInvestmentsSynced(emptyList())
                RsgSyncConstants.DOMAIN_CASH -> dao.replaceCashEntriesSynced(emptyList())
                RsgSyncConstants.DOMAIN_EXPENSES -> dao.replaceExpensesSynced(emptyList())
                RsgSyncConstants.DOMAIN_NOTICES -> dao.replaceNoticesSynced(emptyList())
                RsgSyncConstants.DOMAIN_DOCUMENTS -> dao.replaceGroupDocumentsSynced(emptyList())
                RsgSyncConstants.DOMAIN_AUDIT_LOGS -> dao.replaceAuditLogsSynced(emptyList())
                RsgSyncConstants.DOMAIN_LV_CARETAKERS -> lastLivestockDaoRef?.replaceCaretakersSynced(emptyList())
                RsgSyncConstants.DOMAIN_LV_ANIMALS -> lastLivestockDaoRef?.replaceAnimalsSynced(emptyList())
                RsgSyncConstants.DOMAIN_LV_AGREEMENTS -> lastLivestockDaoRef?.replaceAgreementsSynced(emptyList())
                RsgSyncConstants.DOMAIN_LV_HEALTH -> lastLivestockDaoRef?.replaceHealthRecordsSynced(emptyList())
                RsgSyncConstants.DOMAIN_LV_EXPENSES -> lastLivestockDaoRef?.replaceLivestockExpensesSynced(emptyList())
                RsgSyncConstants.DOMAIN_LV_SALES -> lastLivestockDaoRef?.replaceLivestockSalesSynced(emptyList())
                RsgSyncConstants.DOMAIN_LV_DISTRIBUTIONS -> lastLivestockDaoRef?.replaceProfitDistributionsSynced(emptyList())
                RsgSyncConstants.DOMAIN_LV_HISTORY -> lastLivestockDaoRef?.replaceLivestockHistoryLogsSynced(emptyList())
            }
        }
    }

    internal suspend fun pushPdDomainFromDao(
        domainId: String,
        pDao: ProfitDistributionDao
    ): Boolean {
        val recordsMap: Map<String, Map<String, Any>> = when (domainId) {
            RsgSyncConstants.DOMAIN_PD_RUNS -> pDao.getAllDistributionRunsOnce().associate {
                RsgFirestoreMapper.pdRunKey(it) to RsgFirestoreMapper.pdRunToMap(it)
            }
            RsgSyncConstants.DOMAIN_PD_STATEMENTS -> pDao.getAllShareholderStatementsOnce().associate {
                RsgFirestoreMapper.pdStatementKey(it) to RsgFirestoreMapper.pdStatementToMap(it)
            }
            RsgSyncConstants.DOMAIN_PD_PAYMENTS -> pDao.getAllProfitPaymentsOnce().associate {
                RsgFirestoreMapper.pdPaymentKey(it) to RsgFirestoreMapper.pdPaymentToMap(it)
            }
            RsgSyncConstants.DOMAIN_PD_GROUP_LEDGER -> pDao.getAllGroupLedgerEntriesOnce().associate {
                RsgFirestoreMapper.pdGroupLedgerKey(it) to RsgFirestoreMapper.pdGroupLedgerToMap(it)
            }
            RsgSyncConstants.DOMAIN_PD_WELFARE_LEDGER -> pDao.getAllWelfareLedgerEntriesOnce().associate {
                RsgFirestoreMapper.pdWelfareLedgerKey(it) to RsgFirestoreMapper.pdWelfareLedgerToMap(it)
            }
            RsgSyncConstants.DOMAIN_PD_PERIODS -> pDao.getAllPeriodsOnce().associate {
                RsgFirestoreMapper.pdPeriodKey(it) to RsgFirestoreMapper.pdPeriodToMap(it)
            }
            RsgSyncConstants.DOMAIN_PD_LEDGER -> pDao.getAllProfitLedgerEntriesOnce().take(500).associate {
                RsgFirestoreMapper.pdLedgerKey(it) to RsgFirestoreMapper.pdLedgerToMap(it)
            }
            RsgSyncConstants.DOMAIN_PD_APPROVALS -> pDao.getAllDistributionApprovalsOnce().take(400).associate {
                RsgFirestoreMapper.pdApprovalKey(it) to RsgFirestoreMapper.pdApprovalToMap(it)
            }
            else -> emptyMap()
        }
        if (recordsMap.isEmpty()) return true
        val res = setFullDomain(domainId, recordsMap)
        return res.isSuccess
    }

    private suspend fun hasPendingPdRecordsInDomain(domainId: String, pDao: ProfitDistributionDao): Boolean {
        return when (domainId) {
            RsgSyncConstants.DOMAIN_PD_RUNS -> pDao.getAllDistributionRunsOnce().any { it.syncStatus == ProfitDistributionConstants.SYNC_PENDING }
            RsgSyncConstants.DOMAIN_PD_STATEMENTS -> pDao.getAllShareholderStatementsOnce().any { it.syncStatus == ProfitDistributionConstants.SYNC_PENDING }
            RsgSyncConstants.DOMAIN_PD_PAYMENTS -> pDao.getAllProfitPaymentsOnce().any { it.syncStatus == ProfitDistributionConstants.SYNC_PENDING }
            RsgSyncConstants.DOMAIN_PD_GROUP_LEDGER -> pDao.getAllGroupLedgerEntriesOnce().any { it.syncStatus == ProfitDistributionConstants.SYNC_PENDING }
            RsgSyncConstants.DOMAIN_PD_WELFARE_LEDGER -> pDao.getAllWelfareLedgerEntriesOnce().any { it.syncStatus == ProfitDistributionConstants.SYNC_PENDING }
            RsgSyncConstants.DOMAIN_PD_PERIODS -> pDao.getAllPeriodsOnce().any { it.syncStatus == ProfitDistributionConstants.SYNC_PENDING }
            RsgSyncConstants.DOMAIN_PD_LEDGER -> pDao.getAllProfitLedgerEntriesOnce().any { it.syncStatus == ProfitDistributionConstants.SYNC_PENDING }
            RsgSyncConstants.DOMAIN_PD_APPROVALS -> pDao.getAllDistributionApprovalsOnce().any { it.syncStatus == ProfitDistributionConstants.SYNC_PENDING }
            else -> false
        }
    }

    suspend fun pushPendingPdDomainsToCloud(pDao: ProfitDistributionDao? = lastPdDaoRef): Boolean = withContext(Dispatchers.IO) {
        val targetDao = pDao ?: return@withContext false
        if (!isSignedIn()) return@withContext false
        var allOk = true
        var pushedAny = false
        for (domainId in pdDomainsSet) {
            if (hasPendingPdRecordsInDomain(domainId, targetDao)) {
                pushedAny = true
                if (!pushPdDomainFromDao(domainId, targetDao)) {
                    allOk = false
                }
            }
        }
        if (pushedAny && allOk) {
            targetDao.markAllPendingAsSyncedAtomically(System.currentTimeMillis())
        }
        allOk
    }

    private suspend fun pullAllDomainsIntoDaoLocked(
        dao: RsgDao,
        workspace: GroupWorkspaceDoc?,
        preferServer: Boolean = false,
        clearMissingNonMemberDomains: Boolean = false
    ) {
        if (workspace != null) {
            applyWorkspaceSettingsToRoom(dao, workspace)
        }
        for (domainId in RsgSyncConstants.ALL_DOMAINS) {
            val snap = if (preferServer) {
                runCatching { domainDocRef(domainId).get(Source.SERVER).await() }
                    .getOrElse { domainDocRef(domainId).get().await() }
            } else {
                domainDocRef(domainId).get().await()
            }
            if (snap.exists()) {
                val doc = snap.toObject(
                    SyncDomainDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (doc != null) {
                    applyDomainSnapshotToRoom(dao, domainId, doc)
                    lastAppliedTsByDomain[domainId] = maxOf(lastAppliedTsByDomain[domainId] ?: 0L, doc.syncTimestamp)
                }
            } else if (domainId in pdDomainsSet) {
                // Missing remote PD doc: NEVER wipe local Room; push local PD data up to cloud if any exists.
                lastPdDaoRef?.let { pDao ->
                    runCatching { pushPdDomainFromDao(domainId, pDao) }
                }
            } else if (clearMissingNonMemberDomains && domainId != RsgSyncConstants.DOMAIN_MEMBERS) {
                clearMissingDomainFromRoom(dao, domainId)
            }
        }
        lastPdDaoRef?.let { pDao ->
            runCatching { pushPendingPdDomainsToCloud(pDao) }
        }
    }

    suspend fun pullNow(
        dao: RsgDao,
        livestockDao: LivestockDao? = lastLivestockDaoRef,
        pdDao: ProfitDistributionDao? = lastPdDaoRef
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        if (livestockDao != null) lastLivestockDaoRef = livestockDao
        if (pdDao != null) lastPdDaoRef = pdDao
        try {
            requireUserId()
            val groupSnap = runCatching { groupDocRef().get(Source.SERVER).await() }
                .getOrElse { groupDocRef().get().await() }
            if (!groupSnap.exists()) {
                return@withContext Result.success(false)
            }
            val workspace = groupSnap.toObject(
                GroupWorkspaceDoc::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            pullAllDomainsIntoDaoLocked(
                dao = dao,
                workspace = workspace,
                preferServer = true,
                clearMissingNonMemberDomains = true
            )
            val effectiveAdmin = isBootstrappedAdminUser() ||
                isGroupOwnerCached ||
                membershipRoleCached == "ADMIN" ||
                isEmailMatchedRsgAdmin(dao)
            _cloudStatus.value = _cloudStatus.value.copy(
                isConnected = true,
                isCloudAdmin = effectiveAdmin,
                lastSyncedAtMillis = System.currentTimeMillis(),
                lastError = null
            )
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, groupDocRef().path)
            _cloudStatus.value = _cloudStatus.value.copy(lastError = e.localizedMessage)
            Result.failure(e)
        }
    }

    private suspend fun applyDomainSnapshotToRoom(
        dao: RsgDao,
        domainId: String,
        domainDoc: SyncDomainDoc,
        notifyOnNewNotices: Boolean = false
    ) {
        var arrivedNotices: List<NoticeEntity> = emptyList()
        roomApplyMutex.withLock {
            val records = domainDoc.records
            when (domainId) {
                RsgSyncConstants.DOMAIN_MEMBERS -> {
                    val existingById = dao.getAllMembersOnce().associateBy { it.memberId.trim().uppercase() }
                    val parsed = records.values.mapNotNull { value ->
                        @Suppress("UNCHECKED_CAST")
                        val map = value as? Map<String, Any> ?: return@mapNotNull null
                        val mId = (map["memberId"] as? String)?.trim().orEmpty()
                        RsgFirestoreMapper.memberFromMap(map, existingById[mId.uppercase()])
                    }.sortedBy { it.id }
                    val normalized = RsgSyncNormalizer.normalizeMembers(parsed)
                    if (normalized.isNotEmpty()) {
                        dao.replaceMembersSynced(normalized)
                    }
                }

                RsgSyncConstants.DOMAIN_FUNDS -> {
                    val parsed = records.values.mapNotNull { value ->
                        @Suppress("UNCHECKED_CAST")
                        val map = value as? Map<String, Any> ?: return@mapNotNull null
                        RsgFirestoreMapper.fundFromMap(map)
                    }
                    dao.replaceFundsSynced(RsgSyncNormalizer.normalizeFunds(parsed))
                }

                RsgSyncConstants.DOMAIN_INVESTMENTS -> {
                    val parsed = records.values.mapNotNull { value ->
                        @Suppress("UNCHECKED_CAST")
                        val map = value as? Map<String, Any> ?: return@mapNotNull null
                        RsgFirestoreMapper.investmentFromMap(map)
                    }
                    dao.replaceInvestmentsSynced(RsgSyncNormalizer.normalizeInvestments(parsed))
                }

                RsgSyncConstants.DOMAIN_CASH -> {
                    val parsed = records.values.mapNotNull { value ->
                        @Suppress("UNCHECKED_CAST")
                        val map = value as? Map<String, Any> ?: return@mapNotNull null
                        RsgFirestoreMapper.cashFromMap(map)
                    }
                    dao.replaceCashEntriesSynced(RsgSyncNormalizer.normalizeCashEntries(parsed))
                }

                RsgSyncConstants.DOMAIN_EXPENSES -> {
                    val parsed = records.values.mapNotNull { value ->
                        @Suppress("UNCHECKED_CAST")
                        val map = value as? Map<String, Any> ?: return@mapNotNull null
                        RsgFirestoreMapper.expenseFromMap(map)
                    }
                    dao.replaceExpensesSynced(RsgSyncNormalizer.normalizeExpenses(parsed))
                }

                RsgSyncConstants.DOMAIN_NOTICES -> {
                    val previousById = if (notifyOnNewNotices) {
                        dao.getAllNoticesOnce().associateBy { it.id }
                    } else {
                        emptyMap()
                    }
                    val parsed = records.values.mapNotNull { value ->
                        @Suppress("UNCHECKED_CAST")
                        val map = value as? Map<String, Any> ?: return@mapNotNull null
                        RsgFirestoreMapper.noticeFromMap(map)
                    }
                    val normalized = RsgSyncNormalizer.normalizeNotices(parsed)
                    dao.replaceNoticesSynced(normalized)
                    val uid = auth.currentUser?.uid
                    if (notifyOnNewNotices && domainDoc.updatedByUid.isNotBlank() && domainDoc.updatedByUid != uid) {
                        arrivedNotices = normalized.filter { incoming ->
                            val prev = previousById[incoming.id]
                            prev == null ||
                                incoming.timestamp > prev.timestamp ||
                                incoming.title != prev.title ||
                                incoming.message != prev.message
                        }
                    }
                }

                RsgSyncConstants.DOMAIN_DOCUMENTS -> {
                    val existingByCode = dao.getAllGroupDocumentsOnce().associateBy { it.documentCode.trim().uppercase() }
                    val parsed = mutableListOf<GroupDocumentEntity>()
                    for (value in records.values) {
                        @Suppress("UNCHECKED_CAST")
                        val map = value as? Map<String, Any> ?: continue
                        val code = (map["documentCode"] as? String)?.trim().orEmpty()
                        val existingLocal = existingByCode[code.uppercase()]
                        var doc = RsgFirestoreMapper.documentFromMap(map, existingLocal) ?: continue
                        val hasPdfFile = (map["hasPdfFile"] as? Boolean) ?: false
                        val shouldDownloadPdf = hasPdfFile && (
                            doc.pdfBase64.isBlank() ||
                                (existingLocal != null && doc.timestamp > existingLocal.timestamp)
                        )
                        if (shouldDownloadPdf) {
                            val fetchedPdf = fetchDocFileBase64(doc.documentCode).getOrNull().orEmpty()
                            if (fetchedPdf.isNotBlank()) {
                                doc = doc.copy(pdfBase64 = fetchedPdf)
                            }
                        }
                        parsed.add(doc)
                    }
                    dao.replaceGroupDocumentsSynced(RsgSyncNormalizer.normalizeDocuments(parsed))
                }

                RsgSyncConstants.DOMAIN_AUDIT_LOGS -> {
                    val parsed = records.values.mapNotNull { value ->
                        @Suppress("UNCHECKED_CAST")
                        val map = value as? Map<String, Any> ?: return@mapNotNull null
                        RsgFirestoreMapper.auditLogFromMap(map)
                    }
                    dao.replaceAuditLogsSynced(RsgSyncNormalizer.normalizeAuditLogs(parsed))
                }

                RsgSyncConstants.DOMAIN_LV_CARETAKERS -> {
                    val lvDao = lastLivestockDaoRef
                    if (lvDao != null) {
                        val parsed = records.values.mapNotNull { value ->
                            @Suppress("UNCHECKED_CAST")
                            val map = value as? Map<String, Any> ?: return@mapNotNull null
                            RsgFirestoreMapper.caretakerFromMap(map)
                        }
                        lvDao.replaceCaretakersSynced(RsgSyncNormalizer.normalizeCaretakers(parsed))
                    }
                }

                RsgSyncConstants.DOMAIN_LV_ANIMALS -> {
                    val lvDao = lastLivestockDaoRef
                    if (lvDao != null) {
                        val existingByCode = lvDao.getAllAnimalsOnce().associateBy { it.animalCode.trim().uppercase() }
                        val parsed = records.values.mapNotNull { value ->
                            @Suppress("UNCHECKED_CAST")
                            val map = value as? Map<String, Any> ?: return@mapNotNull null
                            val code = (map["animalCode"] as? String)?.trim().orEmpty()
                            RsgFirestoreMapper.animalFromMap(map, existingByCode[code.uppercase()])
                        }
                        lvDao.replaceAnimalsSynced(RsgSyncNormalizer.normalizeAnimals(parsed))
                    }
                }

                RsgSyncConstants.DOMAIN_LV_AGREEMENTS -> {
                    val lvDao = lastLivestockDaoRef
                    if (lvDao != null) {
                        val existingByCode = lvDao.getAllAgreementsOnce().associateBy { it.agreementCode.trim().uppercase() }
                        val parsed = mutableListOf<LivestockAgreementEntity>()
                        for (value in records.values) {
                            @Suppress("UNCHECKED_CAST")
                            val map = value as? Map<String, Any> ?: continue
                            val code = (map["agreementCode"] as? String)?.trim().orEmpty()
                            val existingLocal = existingByCode[code.uppercase()]
                            var agr = RsgFirestoreMapper.agreementFromMap(map, existingLocal) ?: continue
                            val hasPdfFile = (map["hasPdfFile"] as? Boolean) ?: false
                            val shouldDownloadPdf = hasPdfFile && (
                                agr.pdfBase64.isBlank() ||
                                    (existingLocal != null && agr.timestamp > existingLocal.timestamp)
                            )
                            if (shouldDownloadPdf) {
                                val fetchedPdf = fetchDocFileBase64(RsgFirestoreMapper.agreementDocFileKey(agr.agreementCode))
                                    .getOrNull()
                                    .orEmpty()
                                if (fetchedPdf.isNotBlank()) {
                                    agr = agr.copy(pdfBase64 = fetchedPdf)
                                }
                            }
                            parsed.add(agr)
                        }
                        lvDao.replaceAgreementsSynced(RsgSyncNormalizer.normalizeAgreements(parsed))
                    }
                }

                RsgSyncConstants.DOMAIN_LV_HEALTH -> {
                    val lvDao = lastLivestockDaoRef
                    if (lvDao != null) {
                        val parsed = records.values.mapNotNull { value ->
                            @Suppress("UNCHECKED_CAST")
                            val map = value as? Map<String, Any> ?: return@mapNotNull null
                            RsgFirestoreMapper.healthRecordFromMap(map)
                        }
                        lvDao.replaceHealthRecordsSynced(RsgSyncNormalizer.normalizeHealthRecords(parsed))
                    }
                }

                RsgSyncConstants.DOMAIN_LV_EXPENSES -> {
                    val lvDao = lastLivestockDaoRef
                    if (lvDao != null) {
                        val existingByCode = lvDao.getAllLivestockExpensesOnce().associateBy { it.expenseCode.trim().uppercase() }
                        val parsed = records.values.mapNotNull { value ->
                            @Suppress("UNCHECKED_CAST")
                            val map = value as? Map<String, Any> ?: return@mapNotNull null
                            val code = (map["expenseCode"] as? String)?.trim().orEmpty()
                            RsgFirestoreMapper.livestockExpenseFromMap(map, existingByCode[code.uppercase()])
                        }
                        lvDao.replaceLivestockExpensesSynced(RsgSyncNormalizer.normalizeLivestockExpenses(parsed))
                    }
                }

                RsgSyncConstants.DOMAIN_LV_SALES -> {
                    val lvDao = lastLivestockDaoRef
                    if (lvDao != null) {
                        val parsed = records.values.mapNotNull { value ->
                            @Suppress("UNCHECKED_CAST")
                            val map = value as? Map<String, Any> ?: return@mapNotNull null
                            RsgFirestoreMapper.livestockSaleFromMap(map)
                        }
                        lvDao.replaceLivestockSalesSynced(RsgSyncNormalizer.normalizeLivestockSales(parsed))
                    }
                }

                RsgSyncConstants.DOMAIN_LV_DISTRIBUTIONS -> {
                    val lvDao = lastLivestockDaoRef
                    if (lvDao != null) {
                        val parsed = records.values.mapNotNull { value ->
                            @Suppress("UNCHECKED_CAST")
                            val map = value as? Map<String, Any> ?: return@mapNotNull null
                            RsgFirestoreMapper.profitDistributionFromMap(map)
                        }
                        lvDao.replaceProfitDistributionsSynced(RsgSyncNormalizer.normalizeProfitDistributions(parsed))
                    }
                }

                RsgSyncConstants.DOMAIN_LV_HISTORY -> {
                    val lvDao = lastLivestockDaoRef
                    if (lvDao != null) {
                        val parsed = records.values.mapNotNull { value ->
                            @Suppress("UNCHECKED_CAST")
                            val map = value as? Map<String, Any> ?: return@mapNotNull null
                            RsgFirestoreMapper.livestockHistoryFromMap(map)
                        }
                        lvDao.replaceLivestockHistoryLogsSynced(RsgSyncNormalizer.normalizeLivestockHistory(parsed))
                    }
                }

                in pdDomainsSet -> {
                    val pDao = lastPdDaoRef
                    if (pDao != null) {
                        mergeRemotePdRecordsIntoDaoLocked(pDao, domainId, records)
                    }
                }
            }
        }
        if (arrivedNotices.isNotEmpty()) {
            onRemoteNoticesArrived?.invoke(arrivedNotices)
        }
    }

    internal suspend fun applyRemotePdSnapshotForTest(
        pDao: ProfitDistributionDao,
        domainId: String,
        records: Map<String, Any>
    ) = roomApplyMutex.withLock {
        mergeRemotePdRecordsIntoDaoLocked(pDao, domainId, records)
    }

    private suspend fun mergeRemotePdRecordsIntoDaoLocked(
        pDao: ProfitDistributionDao,
        domainId: String,
        records: Map<String, Any>
    ) {
        mergeRemotePdRecordsIntoDao(pDao, domainId, records)
    }

    private suspend fun fetchDocFileBase64(docCode: String): Result<String> {
        val path = docFileRef(docCode).path
        return try {
            requireUserId()
            val snap = docFileRef(docCode).get().await()
            val parsed = snap.toObject(
                GroupDocFileDoc::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(parsed?.pdfBase64.orEmpty())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun pushAllDomainsFromDao(
        dao: RsgDao,
        syncTs: Long = System.currentTimeMillis(),
        livestockDao: LivestockDao? = lastLivestockDaoRef,
        pdDao: ProfitDistributionDao? = lastPdDaoRef
    ): Result<Boolean> =
        withContext(Dispatchers.IO) {
            if (livestockDao != null) lastLivestockDaoRef = livestockDao
            if (pdDao != null) lastPdDaoRef = pdDao
            try {
                val uid = requireUserId()
                val settings = dao.getAppSettingsOnce() ?: AppSettingsEntity()
                pushSharedSettings(settings, syncTs).getOrThrow()

                val membersMap = dao.getAllMembersOnce().associate {
                    RsgFirestoreMapper.memberKey(it) to RsgFirestoreMapper.memberToMap(it)
                }
                setFullDomain(RsgSyncConstants.DOMAIN_MEMBERS, membersMap, syncTs, uid).getOrThrow()

                val fundsMap = dao.getAllFundContributionsOnce().associate {
                    RsgFirestoreMapper.recordKey("fnd", it.id) to RsgFirestoreMapper.fundToMap(it)
                }
                setFullDomain(RsgSyncConstants.DOMAIN_FUNDS, fundsMap, syncTs, uid).getOrThrow()

                val invMap = dao.getAllInvestmentsOnce().associate {
                    RsgFirestoreMapper.investmentKey(it) to RsgFirestoreMapper.investmentToMap(it)
                }
                setFullDomain(RsgSyncConstants.DOMAIN_INVESTMENTS, invMap, syncTs, uid).getOrThrow()

                val cashMap = dao.getAllCashEntriesOnce().associate {
                    RsgFirestoreMapper.recordKey("csh", it.id) to RsgFirestoreMapper.cashToMap(it)
                }
                setFullDomain(RsgSyncConstants.DOMAIN_CASH, cashMap, syncTs, uid).getOrThrow()

                val expMap = dao.getAllExpensesOnce().associate {
                    RsgFirestoreMapper.recordKey("exp", it.id) to RsgFirestoreMapper.expenseToMap(it)
                }
                setFullDomain(RsgSyncConstants.DOMAIN_EXPENSES, expMap, syncTs, uid).getOrThrow()

                val noticeMap = dao.getAllNoticesOnce().associate {
                    RsgFirestoreMapper.recordKey("ntc", it.id) to RsgFirestoreMapper.noticeToMap(it)
                }
                setFullDomain(RsgSyncConstants.DOMAIN_NOTICES, noticeMap, syncTs, uid).getOrThrow()

                val docs = dao.getAllGroupDocumentsOnce()
                val docsMap = docs.associate {
                    RsgFirestoreMapper.documentKey(it) to RsgFirestoreMapper.documentToMap(it)
                }
                setFullDomain(RsgSyncConstants.DOMAIN_DOCUMENTS, docsMap, syncTs, uid).getOrThrow()
                docs.filter { it.pdfBase64.isNotBlank() }.forEach { doc ->
                    pushDocFileBase64(doc.documentCode, doc.pdfBase64)
                }

                val logsMap = dao.getAllAuditLogsOnce().take(120).associate {
                    RsgFirestoreMapper.recordKey("log", it.id) to RsgFirestoreMapper.auditLogToMap(it)
                }
                setFullDomain(RsgSyncConstants.DOMAIN_AUDIT_LOGS, logsMap, syncTs, uid).getOrThrow()

                val lvDao = livestockDao ?: lastLivestockDaoRef
                if (lvDao != null) {
                    val caretakersMap = lvDao.getAllCaretakersOnce().associate {
                        RsgFirestoreMapper.caretakerKey(it) to RsgFirestoreMapper.caretakerToMap(it)
                    }
                    setFullDomain(RsgSyncConstants.DOMAIN_LV_CARETAKERS, caretakersMap, syncTs, uid).getOrThrow()

                    val animalsMap = lvDao.getAllAnimalsOnce().associate {
                        RsgFirestoreMapper.animalKey(it) to RsgFirestoreMapper.animalToMap(it)
                    }
                    setFullDomain(RsgSyncConstants.DOMAIN_LV_ANIMALS, animalsMap, syncTs, uid).getOrThrow()

                    val agreements = lvDao.getAllAgreementsOnce()
                    val agrMap = agreements.associate {
                        RsgFirestoreMapper.agreementKey(it) to RsgFirestoreMapper.agreementToMap(it)
                    }
                    setFullDomain(RsgSyncConstants.DOMAIN_LV_AGREEMENTS, agrMap, syncTs, uid).getOrThrow()
                    agreements.filter { it.pdfBase64.isNotBlank() }.forEach { agr ->
                        pushDocFileBase64(RsgFirestoreMapper.agreementDocFileKey(agr.agreementCode), agr.pdfBase64)
                    }

                    val healthMap = lvDao.getAllHealthRecordsOnce().associate {
                        RsgFirestoreMapper.healthRecordKey(it) to RsgFirestoreMapper.healthRecordToMap(it)
                    }
                    setFullDomain(RsgSyncConstants.DOMAIN_LV_HEALTH, healthMap, syncTs, uid).getOrThrow()

                    val lvExpMap = lvDao.getAllLivestockExpensesOnce().associate {
                        RsgFirestoreMapper.livestockExpenseKey(it) to RsgFirestoreMapper.livestockExpenseToMap(it)
                    }
                    setFullDomain(RsgSyncConstants.DOMAIN_LV_EXPENSES, lvExpMap, syncTs, uid).getOrThrow()

                    val lvSaleMap = lvDao.getAllLivestockSalesOnce().associate {
                        RsgFirestoreMapper.livestockSaleKey(it) to RsgFirestoreMapper.livestockSaleToMap(it)
                    }
                    setFullDomain(RsgSyncConstants.DOMAIN_LV_SALES, lvSaleMap, syncTs, uid).getOrThrow()

                    val distMap = lvDao.getAllProfitDistributionsOnce().associate {
                        RsgFirestoreMapper.profitDistributionKey(it) to RsgFirestoreMapper.profitDistributionToMap(it)
                    }
                    setFullDomain(RsgSyncConstants.DOMAIN_LV_DISTRIBUTIONS, distMap, syncTs, uid).getOrThrow()

                    val histMap = lvDao.getAllLivestockHistoryLogsOnce().take(300).associate {
                        RsgFirestoreMapper.livestockHistoryKey(it) to RsgFirestoreMapper.livestockHistoryToMap(it)
                    }
                    setFullDomain(RsgSyncConstants.DOMAIN_LV_HISTORY, histMap, syncTs, uid).getOrThrow()
                }

                val pDao = pdDao ?: lastPdDaoRef
                if (pDao != null) {
                    val runsMap = pDao.getAllDistributionRunsOnce().associate {
                        RsgFirestoreMapper.pdRunKey(it) to RsgFirestoreMapper.pdRunToMap(it)
                    }
                    setFullDomain(RsgSyncConstants.DOMAIN_PD_RUNS, runsMap, syncTs, uid).getOrThrow()

                    val stmtsMap = pDao.getAllShareholderStatementsOnce().associate {
                        RsgFirestoreMapper.pdStatementKey(it) to RsgFirestoreMapper.pdStatementToMap(it)
                    }
                    setFullDomain(RsgSyncConstants.DOMAIN_PD_STATEMENTS, stmtsMap, syncTs, uid).getOrThrow()

                    val payMap = pDao.getAllProfitPaymentsOnce().associate {
                        RsgFirestoreMapper.pdPaymentKey(it) to RsgFirestoreMapper.pdPaymentToMap(it)
                    }
                    setFullDomain(RsgSyncConstants.DOMAIN_PD_PAYMENTS, payMap, syncTs, uid).getOrThrow()

                    val grpMap = pDao.getAllGroupLedgerEntriesOnce().associate {
                        RsgFirestoreMapper.pdGroupLedgerKey(it) to RsgFirestoreMapper.pdGroupLedgerToMap(it)
                    }
                    setFullDomain(RsgSyncConstants.DOMAIN_PD_GROUP_LEDGER, grpMap, syncTs, uid).getOrThrow()

                    val wlfMap = pDao.getAllWelfareLedgerEntriesOnce().associate {
                        RsgFirestoreMapper.pdWelfareLedgerKey(it) to RsgFirestoreMapper.pdWelfareLedgerToMap(it)
                    }
                    setFullDomain(RsgSyncConstants.DOMAIN_PD_WELFARE_LEDGER, wlfMap, syncTs, uid).getOrThrow()

                    val periodsMap = pDao.getAllPeriodsOnce().associate {
                        RsgFirestoreMapper.pdPeriodKey(it) to RsgFirestoreMapper.pdPeriodToMap(it)
                    }
                    setFullDomain(RsgSyncConstants.DOMAIN_PD_PERIODS, periodsMap, syncTs, uid).getOrThrow()

                    val ledgerMap = pDao.getAllProfitLedgerEntriesOnce().take(500).associate {
                        RsgFirestoreMapper.pdLedgerKey(it) to RsgFirestoreMapper.pdLedgerToMap(it)
                    }
                    setFullDomain(RsgSyncConstants.DOMAIN_PD_LEDGER, ledgerMap, syncTs, uid).getOrThrow()

                    val approvalsMap = pDao.getAllDistributionApprovalsOnce().take(400).associate {
                        RsgFirestoreMapper.pdApprovalKey(it) to RsgFirestoreMapper.pdApprovalToMap(it)
                    }
                    setFullDomain(RsgSyncConstants.DOMAIN_PD_APPROVALS, approvalsMap, syncTs, uid).getOrThrow()
                }

                _cloudStatus.value = _cloudStatus.value.copy(
                    isConnected = true,
                    lastSyncedAtMillis = syncTs,
                    lastError = null
                )
                Result.success(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, groupDocRef().path)
                _cloudStatus.value = _cloudStatus.value.copy(lastError = e.localizedMessage)
                Result.failure(e)
            }
        }

    suspend fun pushSharedSettings(
        settings: AppSettingsEntity,
        syncTs: Long = System.currentTimeMillis()
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val path = groupDocRef().path
        try {
            val uid = requireUserId()
            val snap = groupDocRef().get().await()
            if (snap.exists()) {
                groupDocRef().update(
                    mapOf(
                        "sharedSettings" to RsgFirestoreMapper.sharedSettingsToMap(settings),
                        "syncTimestamp" to syncTs,
                        "updatedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                groupDocRef().set(
                    mapOf(
                        "ownerId" to uid,
                        "groupName" to RsgSyncConstants.DEFAULT_GROUP_NAME,
                        "joinCode" to RsgSyncConstants.DEFAULT_JOIN_CODE,
                        "syncTimestamp" to syncTs,
                        "updatedByUid" to uid,
                        "sharedSettings" to RsgFirestoreMapper.sharedSettingsToMap(settings),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            _cloudStatus.value = _cloudStatus.value.copy(lastError = e.localizedMessage)
            Result.failure(e)
        }
    }

    suspend fun upsertDomainRecord(
        domainId: String,
        recordKey: String,
        recordMap: Map<String, Any>,
        allDomainRecordsFallback: suspend () -> Map<String, Map<String, Any>>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanKey = RsgSyncConstants.sanitizeId(recordKey)
        val docRef = domainDocRef(domainId)
        try {
            val uid = requireUserId()
            val now = nextMonotonicSyncTs(domainId)
            lastPushedTsByDomain[domainId] = now
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "records.$cleanKey" to recordMap,
                        "syncTimestamp" to now,
                        "updatedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val initial = allDomainRecordsFallback().toMutableMap()
                initial[cleanKey] = recordMap
                docRef.set(
                    mapOf(
                        "groupId" to RsgSyncConstants.GROUP_ID,
                        "domainType" to domainId,
                        "records" to initial.entries.take(500).associate { it.key to it.value },
                        "syncTimestamp" to now,
                        "updatedByUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            _cloudStatus.value = _cloudStatus.value.copy(
                isConnected = true,
                lastSyncedAtMillis = now,
                lastError = null
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val json = handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            _cloudStatus.value = _cloudStatus.value.copy(lastError = formatFriendlyFirestoreError(e, json))
            Result.failure(e)
        }
    }

    suspend fun deleteDomainRecord(
        domainId: String,
        recordKey: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanKey = RsgSyncConstants.sanitizeId(recordKey)
        val docRef = domainDocRef(domainId)
        try {
            val uid = requireUserId()
            val now = nextMonotonicSyncTs(domainId)
            lastPushedTsByDomain[domainId] = now
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "records.$cleanKey" to FieldValue.delete(),
                        "syncTimestamp" to now,
                        "updatedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            _cloudStatus.value = _cloudStatus.value.copy(
                isConnected = true,
                lastSyncedAtMillis = now,
                lastError = null
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val json = handleFirestoreError(e, OperationType.DELETE, docRef.path)
            _cloudStatus.value = _cloudStatus.value.copy(lastError = formatFriendlyFirestoreError(e, json))
            Result.failure(e)
        }
    }

    suspend fun setFullDomain(
        domainId: String,
        records: Map<String, Map<String, Any>>,
        syncTs: Long = System.currentTimeMillis(),
        uidOverride: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val docRef = domainDocRef(domainId)
        try {
            val uid = uidOverride ?: requireUserId()
            lastPushedTsByDomain[domainId] = syncTs
            val bounded = records.entries.take(500).associate { it.key to it.value }
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "records" to bounded,
                        "syncTimestamp" to syncTs,
                        "updatedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "groupId" to RsgSyncConstants.GROUP_ID,
                        "domainType" to domainId,
                        "records" to bounded,
                        "syncTimestamp" to syncTs,
                        "updatedByUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val json = handleFirestoreError(e, OperationType.WRITE, docRef.path)
            _cloudStatus.value = _cloudStatus.value.copy(lastError = formatFriendlyFirestoreError(e, json))
            Result.failure(e)
        }
    }

    suspend fun pushDocFileBase64(docCode: String, pdfBase64: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (pdfBase64.isBlank()) return@withContext Result.success(Unit)
            val safeCode = RsgSyncConstants.sanitizeId(docCode)
            val ref = docFileRef(safeCode)
            try {
                val uid = requireUserId()
                // Enforce 900,000 char ceiling matching firestore.rules
                val bounded = if (pdfBase64.length > 900_000) {
                    Log.w("FirestoreSync", "PDF base64 exceeds Firestore limit (${pdfBase64.length}); skipping binary upload.")
                    return@withContext Result.failure(IllegalArgumentException("PDF exceeds 900KB cloud upload limit"))
                } else {
                    pdfBase64
                }
                val snap = ref.get().await()
                if (snap.exists()) {
                    ref.update(
                        mapOf(
                            "pdfBase64" to bounded,
                            "updatedByUid" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    ref.set(
                        mapOf(
                            "groupId" to RsgSyncConstants.GROUP_ID,
                            "documentCode" to safeCode,
                            "pdfBase64" to bounded,
                            "updatedByUid" to uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, ref.path)
                Result.failure(e)
            }
        }

    suspend fun deleteDocFile(docCode: String): Result<Unit> = withContext(Dispatchers.IO) {
        val ref = docFileRef(docCode)
        try {
            requireUserId()
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun refreshCloudAdminStatus(dao: RsgDao, linkedIdOverride: String? = null) {
        val uid = auth.currentUser?.uid ?: return
        val effectiveAdmin = isBootstrappedAdminUser() ||
            isGroupOwnerCached ||
            membershipRoleCached == "ADMIN" ||
            isEmailMatchedRsgAdmin(dao, linkedIdOverride)
        _cloudStatus.value = _cloudStatus.value.copy(
            isCloudAdmin = effectiveAdmin,
            lastError = null
        )
        val scope = lastScopeRef
        if (scope != null && effectiveAdmin) {
            startMembershipsAdminListenerIfNeeded(scope, uid)
        }
    }

    suspend fun updateLinkedMemberId(memberId: String?): Result<Unit> = withContext(Dispatchers.IO) {
        val clean = normalizeLinkedMemberId(memberId)
        pendingLinkedMemberId = clean.ifBlank { null }
        val uid = auth.currentUser?.uid ?: return@withContext Result.success(Unit)
        bootstrapMutex.withLock {
            try {
                val userSnap = userDocRef(uid).get().await()
                if (userSnap.exists()) {
                    userDocRef(uid).update(
                        mapOf(
                            "linkedMemberId" to clean,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                val memSnap = membershipDocRef(uid).get().await()
                if (memSnap.exists()) {
                    membershipDocRef(uid).update(
                        mapOf(
                            "linkedMemberId" to clean,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                val dao = lastDaoRef
                if (dao != null) {
                    refreshCloudAdminStatus(dao, clean)
                }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, membershipDocRef(uid).path)
                Result.failure(e)
            }
        }
    }

    suspend fun setMembershipCloudAdmin(targetUid: String, makeAdmin: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            val ref = membershipDocRef(targetUid)
            try {
                requireUserId()
                val newRole = if (makeAdmin) "ADMIN" else "MEMBER"
                ref.update(
                    mapOf(
                        "role" to newRole,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, ref.path)
                Result.failure(e)
            }
        }

    private fun formatFriendlyFirestoreError(e: Exception, fallbackJson: String): String {
        val fsErr = extractFirestoreException(e)
        return if (fsErr?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
            "Cloud Admin অনুমতি প্রয়োজন: আপনার Gmail-টি এই মেম্বার প্রোফাইলে যুক্ত করুন অথবা Super Admin-কে Settings > Connected Google Devices থেকে Admin অন করতে বলুন।"
        } else {
            e.localizedMessage ?: "Cloud sync error ($fallbackJson)"
        }
    }

    private fun extractFirestoreException(error: Throwable): FirebaseFirestoreException? {
        return generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
    }

    companion object {
        internal suspend fun mergeRemotePdRecordsIntoDao(
            pDao: ProfitDistributionDao,
            domainId: String,
            records: Map<String, Any>
        ) {
            when (domainId) {
                RsgSyncConstants.DOMAIN_PD_RUNS -> {
                    val parsed = records.values.mapNotNull { value ->
                        @Suppress("UNCHECKED_CAST")
                        val map = value as? Map<String, Any> ?: return@mapNotNull null
                        RsgFirestoreMapper.pdRunFromMap(map)
                    }
                    val merged = RsgPdSyncMergeHelper.mergeRuns(pDao.getAllDistributionRunsOnce(), parsed)
                    pDao.replaceDistributionRunsSynced(merged)
                }

                RsgSyncConstants.DOMAIN_PD_STATEMENTS -> {
                    val parsed = records.values.mapNotNull { value ->
                        @Suppress("UNCHECKED_CAST")
                        val map = value as? Map<String, Any> ?: return@mapNotNull null
                        RsgFirestoreMapper.pdStatementFromMap(map)
                    }
                    val merged = RsgPdSyncMergeHelper.mergeStatements(pDao.getAllShareholderStatementsOnce(), parsed)
                    pDao.replaceShareholderStatementsSynced(merged)
                }

                RsgSyncConstants.DOMAIN_PD_PAYMENTS -> {
                    val parsed = records.values.mapNotNull { value ->
                        @Suppress("UNCHECKED_CAST")
                        val map = value as? Map<String, Any> ?: return@mapNotNull null
                        RsgFirestoreMapper.pdPaymentFromMap(map)
                    }
                    val merged = RsgPdSyncMergeHelper.mergePayments(pDao.getAllProfitPaymentsOnce(), parsed)
                    pDao.replaceProfitPaymentsSynced(merged)
                }

                RsgSyncConstants.DOMAIN_PD_GROUP_LEDGER -> {
                    val parsed = records.values.mapNotNull { value ->
                        @Suppress("UNCHECKED_CAST")
                        val map = value as? Map<String, Any> ?: return@mapNotNull null
                        RsgFirestoreMapper.pdGroupLedgerFromMap(map)
                    }
                    val merged = RsgPdSyncMergeHelper.mergeGroupLedger(pDao.getAllGroupLedgerEntriesOnce(), parsed)
                    pDao.replaceGroupLedgerSynced(merged)
                }

                RsgSyncConstants.DOMAIN_PD_WELFARE_LEDGER -> {
                    val parsed = records.values.mapNotNull { value ->
                        @Suppress("UNCHECKED_CAST")
                        val map = value as? Map<String, Any> ?: return@mapNotNull null
                        RsgFirestoreMapper.pdWelfareLedgerFromMap(map)
                    }
                    val merged = RsgPdSyncMergeHelper.mergeWelfareLedger(pDao.getAllWelfareLedgerEntriesOnce(), parsed)
                    pDao.replaceWelfareLedgerSynced(merged)
                }

                RsgSyncConstants.DOMAIN_PD_PERIODS -> {
                    val parsed = records.values.mapNotNull { value ->
                        @Suppress("UNCHECKED_CAST")
                        val map = value as? Map<String, Any> ?: return@mapNotNull null
                        RsgFirestoreMapper.pdPeriodFromMap(map)
                    }
                    val merged = RsgPdSyncMergeHelper.mergePeriods(pDao.getAllPeriodsOnce(), parsed)
                    pDao.replacePeriodsSynced(merged)
                }

                RsgSyncConstants.DOMAIN_PD_LEDGER -> {
                    val parsed = records.values.mapNotNull { value ->
                        @Suppress("UNCHECKED_CAST")
                        val map = value as? Map<String, Any> ?: return@mapNotNull null
                        RsgFirestoreMapper.pdLedgerFromMap(map)
                    }
                    val merged = RsgPdSyncMergeHelper.mergeLedger(pDao.getAllProfitLedgerEntriesOnce(), parsed)
                    pDao.replaceProfitLedgerSynced(merged)
                }

                RsgSyncConstants.DOMAIN_PD_APPROVALS -> {
                    val parsed = records.values.mapNotNull { value ->
                        @Suppress("UNCHECKED_CAST")
                        val map = value as? Map<String, Any> ?: return@mapNotNull null
                        RsgFirestoreMapper.pdApprovalFromMap(map)
                    }
                    val merged = RsgPdSyncMergeHelper.mergeApprovals(pDao.getAllDistributionApprovalsOnce(), parsed)
                    pDao.replaceDistributionApprovalsSynced(merged)
                }
            }
        }
    }
}
