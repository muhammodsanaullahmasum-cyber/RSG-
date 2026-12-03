package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.data.*
import com.example.ui.components.RsgAvatar
import com.example.ui.theme.*
import com.example.viewmodel.RsgUiState
import com.example.viewmodel.RsgViewModel
import org.webrtc.EglBase
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun formatCommTime(millis: Long): String {
    if (millis <= 0L) return ""
    return SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(millis))
}

private fun formatCommDateTime(millis: Long): String {
    if (millis <= 0L) return ""
    return SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(millis))
}

private fun formatDurationMmSs(seconds: Long): String {
    val s = seconds.coerceAtLeast(0L)
    val mins = s / 60L
    val rem = s % 60L
    return String.format(Locale.US, "%02d:%02d", mins, rem)
}

@Composable
fun rememberMediaPermissionRunner(
    onPermissionsGranted: () -> Unit,
    onDenied: (String) -> Unit
): (Boolean) -> Unit {
    val context = LocalContext.current
    var pendingCallback by remember { mutableStateOf<(() -> Unit)?>(null) }
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val allGranted = results.values.all { it }
        if (allGranted) {
            pendingCallback?.invoke()
            onPermissionsGranted()
        } else {
            onDenied("Microphone and/or Camera permission is required for calls and voice features.")
        }
        pendingCallback = null
    }
    return { requireCamera: Boolean ->
        val perms = if (requireCamera) {
            arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
        } else {
            arrayOf(Manifest.permission.RECORD_AUDIO)
        }
        val missing = perms.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            onPermissionsGranted()
        } else {
            pendingCallback = null
            launcher.launch(missing.toTypedArray())
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunicationHubScreen(
    uiState: RsgUiState,
    viewModel: RsgViewModel
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var showNewChatDialog by remember { mutableStateOf(false) }
    var showScheduleMeetingDialog by remember { mutableStateOf(false) }
    var showJoinMeetingDialog by remember { mutableStateOf(false) }
    var showInstantMeetingDialog by remember { mutableStateOf(false) }
    var joinPasswordTarget by remember { mutableStateOf<MeetingRecordEntity?>(null) }
    var attendanceTargetMeeting by remember { mutableStateOf<MeetingRecordEntity?>(null) }

    var pendingCallTarget by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    var pendingInstantMeeting by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    var pendingJoinMeeting by remember { mutableStateOf<Pair<String, String>?>(null) }

    val callPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val ok = results.values.all { it }
        if (ok) {
            pendingCallTarget?.let { (id, name, type) ->
                viewModel.startOneToOneCall(id, name, type)
            }
            pendingInstantMeeting?.let { (title, agenda, pwd) ->
                viewModel.createInstantMeeting(title, agenda, pwd)
            }
            pendingJoinMeeting?.let { (mId, pwd) ->
                viewModel.joinMeeting(mId, pwd)
            }
        } else {
            viewModel.showFeedback("Camera/Microphone permission is required for calling & meetings.", isError = true)
        }
        pendingCallTarget = null
        pendingInstantMeeting = null
        pendingJoinMeeting = null
    }

    fun launchWithAvPermissions(requireCamera: Boolean, action: () -> Unit, storePending: () -> Unit) {
        val perms = if (requireCamera) {
            arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
        } else {
            arrayOf(Manifest.permission.RECORD_AUDIO)
        }
        val missing = perms.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            action()
        } else {
            storePending()
            callPermLauncher.launch(missing.toTypedArray())
        }
    }

    fun requestCall(peerId: String, peerName: String, callType: String) {
        val isVideo = callType == CommunicationConstants.CALL_VIDEO
        launchWithAvPermissions(
            requireCamera = isVideo,
            action = { viewModel.startOneToOneCall(peerId, peerName, callType) },
            storePending = { pendingCallTarget = Triple(peerId, peerName, callType) }
        )
    }

    fun requestJoinMeeting(meetingId: String, password: String) {
        launchWithAvPermissions(
            requireCamera = true,
            action = { viewModel.joinMeeting(meetingId, password) },
            storePending = { pendingJoinMeeting = meetingId to password }
        )
    }

    val activeConvId = uiState.activeConversationId
    if (activeConvId != null) {
        ChatConversationScreen(
            conversationId = activeConvId,
            uiState = uiState,
            viewModel = viewModel,
            onBack = { viewModel.closeConversation() },
            onStartCall = { peerId, peerName, type -> requestCall(peerId, peerName, type) }
        )
        return
    }

    val unreadNotifs = uiState.unreadNotificationCount
    val tabs = listOf(
        "Chats",
        "Calls",
        "Meetings",
        if (unreadNotifs > 0) "Alerts ($unreadNotifs)" else "Alerts"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RsgBgDeep)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Header Card
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "RSG Communication Center",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = RsgGoldPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Real-time Chat, WebRTC Audio/Video Calls & Group Meetings",
                    style = MaterialTheme.typography.bodySmall,
                    color = RsgTextMuted
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (selectedTab == 0) {
                Button(
                    onClick = { showNewChatDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = RsgCyanGlow),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("comm_new_chat_btn")
                ) {
                    Icon(Icons.Default.AddComment, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New Chat")
                }
            } else if (selectedTab == 2) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilledTonalButton(
                        onClick = { showInstantMeetingDialog = true },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("comm_instant_meeting_btn")
                    ) {
                        Icon(Icons.Default.VideoCall, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Start Now")
                    }
                    Button(
                        onClick = { showScheduleMeetingDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = RsgGoldPrimary, contentColor = Color.Black),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("comm_schedule_meeting_btn")
                    ) {
                        Icon(Icons.Default.Event, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Schedule")
                    }
                }
            } else if (selectedTab == 3 && unreadNotifs > 0) {
                OutlinedButton(
                    onClick = { viewModel.markAllNotificationsRead() },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("comm_mark_all_read_btn")
                ) {
                    Text("Mark All Read")
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        SecondaryTabRow(
            selectedTabIndex = selectedTab,
            containerColor = RsgSurfaceCard,
            contentColor = RsgGoldPrimary
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    modifier = Modifier.testTag("comm_tab_$index"),
                    text = {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Medium
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = if (selectedTab == index) RsgGoldPrimary else RsgTextMuted
                        )
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (selectedTab) {
                0 -> ChatsTabContent(
                    uiState = uiState,
                    onOpenMemberDm = { peer -> viewModel.openOrCreateDirectConversation(peer) },
                    onOpenConversation = { convId -> viewModel.openConversation(convId) },
                    onStartDirectCall = { peerId, peerName, type -> requestCall(peerId, peerName, type) }
                )
                1 -> CallsTabContent(
                    uiState = uiState,
                    onStartCall = { peerId, peerName, type -> requestCall(peerId, peerName, type) }
                )
                2 -> MeetingsTabContent(
                    uiState = uiState,
                    onOpenJoinById = { showJoinMeetingDialog = true },
                    onJoinMeeting = { meeting ->
                        if (meeting.password.isBlank()) {
                            requestJoinMeeting(meeting.meetingId, "")
                        } else {
                            joinPasswordTarget = meeting
                        }
                    },
                    onShareInvite = { meeting -> shareMeetingInvite(context, meeting) },
                    onCancelMeeting = { meeting -> viewModel.cancelScheduledMeeting(meeting) },
                    onEndMeeting = { meeting -> viewModel.endMeetingForAll(meeting) },
                    onViewAttendance = { meeting -> attendanceTargetMeeting = meeting }
                )
                3 -> NotificationsTabContent(
                    uiState = uiState,
                    onTapNotification = { notif -> viewModel.handleNotificationTap(notif) }
                )
            }
        }
    }

    if (showNewChatDialog) {
        NewChatDialog(
            members = uiState.members,
            currentMember = uiState.currentUser,
            onDismiss = { showNewChatDialog = false },
            onStartDirect = { peer ->
                viewModel.openOrCreateDirectConversation(peer)
                showNewChatDialog = false
            },
            onCreateGroup = { title, selectedIds ->
                viewModel.createGroupConversation(title, selectedIds)
                showNewChatDialog = false
            }
        )
    }

    if (showInstantMeetingDialog) {
        InstantMeetingDialog(
            onDismiss = { showInstantMeetingDialog = false },
            onStart = { title, agenda, pwd ->
                showInstantMeetingDialog = false
                launchWithAvPermissions(
                    requireCamera = true,
                    action = { viewModel.createInstantMeeting(title, agenda, pwd) },
                    storePending = { pendingInstantMeeting = Triple(title, agenda, pwd) }
                )
            }
        )
    }

    if (showScheduleMeetingDialog) {
        ScheduleMeetingDialog(
            onDismiss = { showScheduleMeetingDialog = false },
            onSchedule = { title, agenda, pwd, offsetMinutes, duration ->
                val startMillis = System.currentTimeMillis() + (offsetMinutes * 60_000L)
                viewModel.scheduleCommunicationMeeting(title, agenda, pwd, startMillis, duration)
                showScheduleMeetingDialog = false
            }
        )
    }

    if (showJoinMeetingDialog) {
        JoinMeetingDialog(
            onDismiss = { showJoinMeetingDialog = false },
            onJoin = { meetingId, password ->
                showJoinMeetingDialog = false
                requestJoinMeeting(meetingId, password)
            }
        )
    }

    joinPasswordTarget?.let { mtg ->
        var pwd by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { joinPasswordTarget = null },
            title = { Text("Enter Meeting Password", color = RsgGoldPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${mtg.title} (${mtg.meetingId})", color = RsgTextPrimary)
                    OutlinedTextField(
                        value = pwd,
                        onValueChange = { pwd = it },
                        label = { Text("Password") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("join_pwd_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        joinPasswordTarget = null
                        requestJoinMeeting(mtg.meetingId, pwd)
                    },
                    modifier = Modifier.testTag("join_pwd_confirm")
                ) {
                    Text("Join Room")
                }
            },
            dismissButton = {
                TextButton(onClick = { joinPasswordTarget = null }) { Text("Cancel") }
            }
        )
    }

    attendanceTargetMeeting?.let { mtg ->
        val logs = uiState.commAttendance.filter { it.meetingId.equals(mtg.meetingId, ignoreCase = true) }
        AlertDialog(
            onDismissRequest = { attendanceTargetMeeting = null },
            title = { Text("Attendance • ${mtg.title}", color = RsgGoldPrimary) },
            text = {
                if (logs.isEmpty()) {
                    Text("No attendance records yet for ${mtg.meetingId}.", color = RsgTextMuted)
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(logs) { att ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(att.memberName, fontWeight = FontWeight.SemiBold, color = RsgTextPrimary)
                                    Text(
                                        "Joined: ${formatCommDateTime(att.joinedAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = RsgTextMuted
                                    )
                                }
                                Text(
                                    text = if (att.leftAt > 0L) formatDurationMmSs(att.attendedDurationSeconds) else "In Room",
                                    color = if (att.leftAt > 0L) RsgCyanGlow else RsgEmeraldGlow,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            HorizontalDivider(color = RsgBorderSubtle)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { attendanceTargetMeeting = null }) { Text("Close") }
            }
        )
    }
}

@Composable
fun ChatsTabContent(
    uiState: RsgUiState,
    onOpenMemberDm: (MemberEntity) -> Unit,
    onOpenConversation: (String) -> Unit,
    onStartDirectCall: (String, String, String) -> Unit
) {
    val currentUser = uiState.currentUser ?: return
    val myCleanId = CommIdHelper.cleanMemberId(currentUser.memberId)
    val otherMembers = uiState.members.filter {
        it.isActive && !it.memberId.equals(currentUser.memberId, ignoreCase = true)
    }
    var searchQuery by remember { mutableStateOf("") }

    val matchingMessages = remember(searchQuery, uiState.commMessages) {
        if (searchQuery.trim().length < 2) emptyList()
        else uiState.commMessages.filter {
            !it.isDeleted && it.text.contains(searchQuery.trim(), ignoreCase = true)
        }.take(12)
    }

    val filteredConversations = remember(searchQuery, uiState.commConversations, uiState.members) {
        val q = searchQuery.trim()
        if (q.isBlank()) uiState.commConversations
        else uiState.commConversations.filter { conv ->
            conv.title.contains(q, ignoreCase = true) ||
                conv.lastMessageText.contains(q, ignoreCase = true) ||
                conv.participantMemberIdsList().any { it.contains(q, ignoreCase = true) }
        }
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search chats or messages...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("comm_search_input")
            )
        }

        if (matchingMessages.isNotEmpty()) {
            item {
                Text(
                    text = "MATCHING MESSAGES",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = RsgCyanGlow
                )
            }
            items(matchingMessages, key = { "search_${it.messageId}" }) { msg ->
                Surface(
                    color = RsgSurfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, RsgBorderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenConversation(msg.conversationId) }
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text(msg.senderName, fontWeight = FontWeight.Bold, color = RsgGoldPrimary, fontSize = 13.sp)
                            Text(formatCommDateTime(msg.timestamp), style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
                        }
                        Text(msg.text, maxLines = 2, overflow = TextOverflow.Ellipsis, color = RsgTextPrimary, fontSize = 13.sp)
                    }
                }
            }
        }

        item {
            Text(
                text = "RSG MEMBERS • LIVE STATUS",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = RsgGoldPrimary
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(otherMembers, key = { it.memberId }) { member ->
                    val presence = uiState.commPresenceMap[CommIdHelper.cleanMemberId(member.memberId)]
                    val isOnline = presence?.isEffectivelyOnline() == true
                    Surface(
                        color = RsgSurfaceCard,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, if (isOnline) RsgEmeraldGlow.copy(alpha = 0.6f) else RsgBorderSubtle),
                        modifier = Modifier
                            .width(126.dp)
                            .clickable { onOpenMemberDm(member) }
                            .testTag("member_quick_dm_${member.memberId}")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(10.dp)
                        ) {
                            Box {
                                RsgAvatar(name = member.name, avatarColorHex = member.avatarColorHex, photoPath = member.photoPath, size = 44.dp)
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .align(Alignment.BottomEnd)
                                        .clip(CircleShape)
                                        .background(if (isOnline) RsgEmeraldGlow else RsgTextMuted)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = member.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.SemiBold,
                                color = RsgTextPrimary,
                                fontSize = 12.sp
                            )
                            Text(
                                text = if (isOnline) "Online" else "Offline",
                                color = if (isOnline) RsgEmeraldGlow else RsgTextMuted,
                                fontSize = 11.sp
                            )
                            Row {
                                IconButton(
                                    onClick = { onStartDirectCall(member.memberId, member.name, CommunicationConstants.CALL_AUDIO) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Default.Call, contentDescription = "Audio call ${member.name}", tint = RsgCyanGlow, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { onStartDirectCall(member.memberId, member.name, CommunicationConstants.CALL_VIDEO) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Default.Videocam, contentDescription = "Video call ${member.name}", tint = RsgGoldPrimary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "CONVERSATIONS",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = RsgGoldPrimary
            )
        }

        if (filteredConversations.isEmpty()) {
            item {
                Surface(
                    color = RsgSurfaceCard,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, RsgBorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(Icons.Outlined.Forum, contentDescription = null, tint = RsgTextMuted, modifier = Modifier.size(36.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("No conversations yet", color = RsgTextPrimary, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Tap any member above or click 'New Chat' to start a private or group discussion.",
                            color = RsgTextMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        } else {
            items(filteredConversations, key = { it.conversationId }) { conv ->
                val unreadCount = uiState.commMessages.count { msg ->
                    msg.conversationId == conv.conversationId &&
                        !msg.isDeleted &&
                        !msg.senderId.equals(myCleanId, ignoreCase = true) &&
                        myCleanId !in msg.seenByList()
                }
                val peerId = conv.participantMemberIdsList().firstOrNull { !it.equals(myCleanId, ignoreCase = true) }
                val peerMember = peerId?.let { id ->
                    uiState.members.firstOrNull { CommIdHelper.cleanMemberId(it.memberId) == CommIdHelper.cleanMemberId(id) }
                }
                val peerOnline = peerId?.let { uiState.commPresenceMap[CommIdHelper.cleanMemberId(it)]?.isEffectivelyOnline() } == true
                val displayTitle = if (!conv.isGroup && peerMember != null) peerMember.name else conv.title

                Surface(
                    color = RsgSurfaceCard,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, if (unreadCount > 0) RsgCyanGlow.copy(alpha = 0.6f) else RsgBorderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenConversation(conv.conversationId) }
                        .testTag("conv_card_${conv.conversationId}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Box {
                            RsgAvatar(
                                name = displayTitle,
                                avatarColorHex = peerMember?.avatarColorHex ?: "#06B6D4",
                                photoPath = if (conv.isGroup) null else peerMember?.photoPath,
                                size = 46.dp
                            )
                            if (!conv.isGroup) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .align(Alignment.BottomEnd)
                                        .clip(CircleShape)
                                        .background(if (peerOnline) RsgEmeraldGlow else RsgTextMuted)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = displayTitle,
                                    fontWeight = FontWeight.Bold,
                                    color = RsgTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = formatCommTime(conv.lastMessageTime),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RsgTextMuted
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = conv.lastMessageText.ifBlank { if (conv.isGroup) "Group chat created" else "Tap to start chatting" },
                                    color = RsgTextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                if (unreadCount > 0) {
                                    Surface(
                                        color = RsgCyanGlow,
                                        shape = CircleShape
                                    ) {
                                        Text(
                                            text = unreadCount.toString(),
                                            color = Color.Black,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatConversationScreen(
    conversationId: String,
    uiState: RsgUiState,
    viewModel: RsgViewModel,
    onBack: () -> Unit,
    onStartCall: (String, String, String) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val currentUser = uiState.currentUser ?: return
    val myCleanId = CommIdHelper.cleanMemberId(currentUser.memberId)
    val conv = uiState.commConversations.firstOrNull { it.conversationId == conversationId }
    val messages = remember(uiState.commMessages, conversationId) {
        uiState.commMessages.filter { it.conversationId == conversationId }
    }

    val peerId = conv?.participantMemberIdsList()?.firstOrNull { !it.equals(myCleanId, ignoreCase = true) }
    val peerMember = peerId?.let { id ->
        uiState.members.firstOrNull { CommIdHelper.cleanMemberId(it.memberId) == CommIdHelper.cleanMemberId(id) }
    }
    val peerPresence = peerId?.let { uiState.commPresenceMap[CommIdHelper.cleanMemberId(it)] }
    val typingPeers = remember(uiState.commPresenceMap, conversationId, myCleanId) {
        uiState.commPresenceMap.values.filter {
            it.memberId != myCleanId &&
                it.isEffectivelyOnline() &&
                it.typingInConversationId == conversationId
        }
    }
    val headerTitle = when {
        conv != null && !conv.isGroup && peerMember != null -> peerMember.name
        conv != null -> conv.title
        else -> "RSG Chat"
    }
    val headerSubtitle = when {
        typingPeers.isNotEmpty() -> "${typingPeers.joinToString { it.memberName.substringBefore(' ') }} typing..."
        conv?.isGroup == true -> "${conv.participantMemberIdsList().size} participants"
        peerPresence?.isEffectivelyOnline() == true -> "Online"
        peerPresence != null && peerPresence.lastSeenMillis > 0L -> "Last seen ${formatCommDateTime(peerPresence.lastSeenMillis)}"
        else -> "Offline"
    }

    var messageText by remember { mutableStateOf("") }
    var searchOpen by remember { mutableStateOf(false) }
    var chatSearchQuery by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<MessageEntity?>(null) }
    var editingTarget by remember { mutableStateOf<MessageEntity?>(null) }
    var actionTarget by remember { mutableStateOf<MessageEntity?>(null) }
    var forwardTarget by remember { mutableStateOf<MessageEntity?>(null) }
    var previewImageMsg by remember { mutableStateOf<MessageEntity?>(null) }

    val displayedMessages = remember(messages, chatSearchQuery, searchOpen) {
        if (!searchOpen || chatSearchQuery.isBlank()) messages
        else messages.filter { it.text.contains(chatSearchQuery.trim(), ignoreCase = true) || it.attachmentName.contains(chatSearchQuery.trim(), ignoreCase = true) }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(displayedMessages.size) {
        if (displayedMessages.isNotEmpty()) {
            listState.animateScrollToItem(displayedMessages.lastIndex)
        }
    }

    LaunchedEffect(messages.size, conversationId) {
        viewModel.openConversation(conversationId)
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.sendPhotoAttachment(conversationId, uri)
        }
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.sendPdfAttachment(conversationId, uri)
        }
    }

    val audioRecordPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startVoiceRecording()
        } else {
            viewModel.showFeedback("Microphone permission is needed to record voice notes.", isError = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RsgBgDeep)
    ) {
        // Chat Header
        Surface(color = RsgSurfaceCard, tonalElevation = 2.dp) {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize().testTag("chat_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = RsgGoldPrimary)
                    }
                    RsgAvatar(
                        name = headerTitle,
                        avatarColorHex = peerMember?.avatarColorHex ?: "#06B6D4",
                        photoPath = if (conv?.isGroup == true) null else peerMember?.photoPath,
                        size = 40.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = headerTitle,
                            fontWeight = FontWeight.Bold,
                            color = RsgTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = headerSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (typingPeers.isNotEmpty() || peerPresence?.isEffectivelyOnline() == true) RsgEmeraldGlow else RsgTextMuted
                        )
                    }
                    IconButton(onClick = { searchOpen = !searchOpen }, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Default.Search, contentDescription = "Search in chat", tint = RsgTextPrimary)
                    }
                    if (peerMember != null) {
                        IconButton(
                            onClick = { onStartCall(peerMember.memberId, peerMember.name, CommunicationConstants.CALL_AUDIO) },
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("chat_audio_call_btn")
                        ) {
                            Icon(Icons.Default.Call, contentDescription = "Voice Call", tint = RsgCyanGlow)
                        }
                        IconButton(
                            onClick = { onStartCall(peerMember.memberId, peerMember.name, CommunicationConstants.CALL_VIDEO) },
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("chat_video_call_btn")
                        ) {
                            Icon(Icons.Default.Videocam, contentDescription = "Video Call", tint = RsgGoldPrimary)
                        }
                    }
                }
                AnimatedVisibility(visible = searchOpen) {
                    OutlinedTextField(
                        value = chatSearchQuery,
                        onValueChange = { chatSearchQuery = it },
                        placeholder = { Text("Filter messages in this chat...") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Messages List
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            items(displayedMessages, key = { it.messageId }) { msg ->
                val isMine = msg.senderId.equals(myCleanId, ignoreCase = true)
                val voiceState = uiState.voiceUiState
                val isPlayingThisVoice = voiceState.playingMessageId == msg.messageId && voiceState.isPlaying

                Row(
                    horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        color = if (isMine) RsgCyanGlow.copy(alpha = 0.22f) else RsgSurfaceElevated,
                        shape = RoundedCornerShape(
                            topStart = 14.dp,
                            topEnd = 14.dp,
                            bottomStart = if (isMine) 14.dp else 4.dp,
                            bottomEnd = if (isMine) 4.dp else 14.dp
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (isMine) RsgCyanGlow.copy(alpha = 0.5f) else RsgBorderSubtle
                        ),
                        modifier = Modifier
                            .widthIn(max = 300.dp)
                            .combinedClickable(
                                onClick = {
                                    if (!msg.isDeleted) {
                                        when (msg.attachmentType) {
                                            CommunicationConstants.ATTACH_IMAGE -> previewImageMsg = msg
                                            CommunicationConstants.ATTACH_PDF -> {
                                                val ok = RsgAttachmentCodec.openAttachmentWithSystemViewer(context, msg)
                                                if (!ok) viewModel.showFeedback("Could not open PDF document.", isError = true)
                                            }
                                            CommunicationConstants.ATTACH_VOICE -> viewModel.togglePlayVoiceNote(msg)
                                            else -> actionTarget = msg
                                        }
                                    }
                                },
                                onLongClick = { if (!msg.isDeleted) actionTarget = msg }
                            )
                            .testTag("msg_bubble_${msg.messageId}")
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            if (!isMine && conv?.isGroup == true) {
                                Text(
                                    text = msg.senderName,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = RsgGoldPrimary
                                )
                            }
                            if (msg.forwardedFrom.isNotBlank() && !msg.isDeleted) {
                                Text(
                                    text = "Forwarded from ${msg.forwardedFrom}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic),
                                    color = RsgCyanGlow
                                )
                            }
                            if (msg.replyToText.isNotBlank() && !msg.isDeleted) {
                                Surface(
                                    color = RsgBgDeep.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                                ) {
                                    Text(
                                        text = msg.replyToText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = RsgTextMuted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(6.dp)
                                    )
                                }
                            }

                            if (msg.isDeleted) {
                                Text(
                                    text = "This message was deleted",
                                    fontStyle = FontStyle.Italic,
                                    color = RsgTextMuted
                                )
                            } else {
                                when (msg.attachmentType) {
                                    CommunicationConstants.ATTACH_IMAGE -> {
                                        val bmp = remember(msg.attachmentUri, msg.localFilePath) {
                                            RsgAttachmentCodec.decodeImageBitmap(
                                                msg.localFilePath.ifBlank { msg.attachmentUri }
                                            )
                                        }
                                        if (bmp != null) {
                                            Image(
                                                bitmap = bmp.asImageBitmap(),
                                                contentDescription = msg.attachmentName.ifBlank { "Shared Photo" },
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(170.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                        } else {
                                            Text("[Image: ${msg.attachmentName}]", color = RsgGoldPrimary, fontWeight = FontWeight.Medium)
                                        }
                                    }
                                    CommunicationConstants.ATTACH_PDF -> {
                                        Surface(
                                            color = RsgBgDeep.copy(alpha = 0.6f),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(10.dp)
                                            ) {
                                                Icon(Icons.Default.PictureAsPdf, contentDescription = "PDF Document", tint = RsgRoseGlow)
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = msg.attachmentName.ifBlank { "Document.pdf" },
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = RsgTextPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text("Tap to open PDF", style = MaterialTheme.typography.labelSmall, color = RsgCyanGlow)
                                                }
                                            }
                                        }
                                    }
                                    CommunicationConstants.ATTACH_VOICE -> {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            IconButton(
                                                onClick = { viewModel.togglePlayVoiceNote(msg) },
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Icon(
                                                    imageVector = if (isPlayingThisVoice) Icons.Default.PauseCircle else Icons.Default.PlayCircle,
                                                    contentDescription = if (isPlayingThisVoice) "Pause voice note" else "Play voice note",
                                                    tint = RsgGoldPrimary,
                                                    modifier = Modifier.size(32.dp)
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("Voice Message", fontWeight = FontWeight.SemiBold, color = RsgTextPrimary, fontSize = 13.sp)
                                                if (isPlayingThisVoice && voiceState.playbackDurationMs > 0) {
                                                    LinearProgressIndicator(
                                                        progress = { (voiceState.playbackPositionMs.toFloat() / voiceState.playbackDurationMs.toFloat()).coerceIn(0f, 1f) },
                                                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                                        color = RsgGoldPrimary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                if (msg.text.isNotBlank() && msg.attachmentType != CommunicationConstants.ATTACH_VOICE) {
                                    Text(
                                        text = msg.text,
                                        color = RsgTextPrimary,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.End,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (msg.isEdited && !msg.isDeleted) {
                                    Text("Edited • ", style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
                                }
                                Text(
                                    text = formatCommTime(msg.timestamp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RsgTextMuted
                                )
                                if (isMine) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    val receiptText = when {
                                        msg.deliveryStatus == CommunicationConstants.STATUS_SEEN -> "✓✓ Seen"
                                        msg.deliveryStatus == CommunicationConstants.STATUS_DELIVERED -> "✓✓"
                                        else -> "✓"
                                    }
                                    Text(
                                        text = receiptText,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (msg.deliveryStatus == CommunicationConstants.STATUS_SEEN) RsgCyanGlow else RsgTextMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Reply / Edit Banner
        AnimatedVisibility(visible = replyTarget != null || editingTarget != null) {
            Surface(color = RsgSurfaceElevated, modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = if (editingTarget != null) Icons.Default.Edit else Icons.AutoMirrored.Filled.Reply,
                        contentDescription = null,
                        tint = RsgGoldPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = editingTarget?.let { "Editing: ${it.text}" }
                            ?: "Replying to ${replyTarget?.senderName}: ${replyTarget?.text.orEmpty()}",
                        color = RsgTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        replyTarget = null
                        editingTarget = null
                        messageText = ""
                    }) {
                        Icon(Icons.Default.Close, contentDescription = "Cancel", tint = RsgTextMuted)
                    }
                }
            }
        }

        // Bottom Input / Voice Recording Bar
        Surface(color = RsgSurfaceCard, tonalElevation = 4.dp) {
            val isRecording = uiState.voiceUiState.isRecording
            if (isRecording) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Mic, contentDescription = "Recording", tint = RsgRoseGlow)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Recording ${formatDurationMmSs(uiState.voiceUiState.recordingElapsedMs / 1000L)}",
                            color = RsgRoseGlow,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { viewModel.cancelVoiceRecording() },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = { viewModel.stopAndSendVoiceRecording(conversationId) },
                            colors = ButtonDefaults.buttonColors(containerColor = RsgEmeraldGlow),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("voice_send_btn")
                        ) {
                            Text("Send Voice", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                ) {
                    IconButton(
                        onClick = {
                            imagePickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("chat_attach_photo_btn")
                    ) {
                        Icon(Icons.Default.Image, contentDescription = "Attach Photo", tint = RsgCyanGlow)
                    }
                    IconButton(
                        onClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("chat_attach_pdf_btn")
                    ) {
                        Icon(Icons.Default.AttachFile, contentDescription = "Attach PDF", tint = RsgGoldPrimary)
                    }
                    IconButton(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) viewModel.startVoiceRecording()
                            else audioRecordPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("chat_voice_record_btn")
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = "Record Voice", tint = RsgRoseGlow)
                    }
                    OutlinedTextField(
                        value = messageText,
                        onValueChange = {
                            messageText = it
                            viewModel.setTypingInConversation(if (it.isNotBlank()) conversationId else null)
                        },
                        placeholder = { Text("Type message...") },
                        maxLines = 3,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input")
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    FilledIconButton(
                        onClick = {
                            val edit = editingTarget
                            if (edit != null) {
                                viewModel.editCommunicationMessage(edit, messageText)
                                editingTarget = null
                                messageText = ""
                            } else if (messageText.isNotBlank()) {
                                viewModel.sendCommunicationMessage(
                                    conversationId = conversationId,
                                    text = messageText,
                                    replyToMessage = replyTarget
                                )
                                replyTarget = null
                                messageText = ""
                            }
                        },
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = RsgGoldPrimary),
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("chat_send_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = Color.Black)
                    }
                }
            }
        }
    }

    actionTarget?.let { msg ->
        val isMine = msg.senderId.equals(myCleanId, ignoreCase = true)
        val canAdminDelete = currentUser.userRole == UserRole.SUPER_ADMIN || currentUser.userRole == UserRole.MEMBER_ADMIN
        AlertDialog(
            onDismissRequest = { actionTarget = null },
            title = { Text("Message Options", color = RsgGoldPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            replyTarget = msg
                            editingTarget = null
                            actionTarget = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Reply") }
                    TextButton(
                        onClick = {
                            forwardTarget = msg
                            actionTarget = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Forward to Member") }
                    if (isMine && msg.attachmentType == CommunicationConstants.ATTACH_NONE) {
                        TextButton(
                            onClick = {
                                editingTarget = msg
                                replyTarget = null
                                messageText = msg.text
                                actionTarget = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Edit Message") }
                    }
                    if (isMine || canAdminDelete) {
                        TextButton(
                            onClick = {
                                viewModel.deleteCommunicationMessage(msg)
                                actionTarget = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Delete Message", color = RsgRoseGlow) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { actionTarget = null }) { Text("Close") }
            }
        )
    }

    forwardTarget?.let { srcMsg ->
        val candidates = uiState.members.filter {
            it.isActive && !it.memberId.equals(currentUser.memberId, ignoreCase = true)
        }
        AlertDialog(
            onDismissRequest = { forwardTarget = null },
            title = { Text("Forward To...", color = RsgGoldPrimary) },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                    items(candidates) { member ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.forwardCommunicationMessage(srcMsg, member)
                                    forwardTarget = null
                                }
                                .padding(vertical = 10.dp)
                        ) {
                            RsgAvatar(name = member.name, avatarColorHex = member.avatarColorHex, photoPath = member.photoPath, size = 34.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(member.name, color = RsgTextPrimary, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { forwardTarget = null }) { Text("Cancel") }
            }
        )
    }

    previewImageMsg?.let { imgMsg ->
        val bmp = remember(imgMsg.attachmentUri, imgMsg.localFilePath) {
            RsgAttachmentCodec.decodeImageBitmap(imgMsg.localFilePath.ifBlank { imgMsg.attachmentUri })
        }
        AlertDialog(
            onDismissRequest = { previewImageMsg = null },
            title = { Text(imgMsg.attachmentName.ifBlank { "Shared Photo" }, color = RsgGoldPrimary, maxLines = 1) },
            text = {
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = imgMsg.attachmentName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp)
                    )
                } else {
                    Text("Unable to decode image preview.", color = RsgTextMuted)
                }
            },
            confirmButton = {
                TextButton(onClick = { previewImageMsg = null }) { Text("Close") }
            }
        )
    }
}

@Composable
fun CallsTabContent(
    uiState: RsgUiState,
    onStartCall: (String, String, String) -> Unit
) {
    val currentUser = uiState.currentUser ?: return
    val otherMembers = uiState.members.filter {
        it.isActive && !it.memberId.equals(currentUser.memberId, ignoreCase = true)
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text(
                text = "QUICK CALL DIRECTORY",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = RsgGoldPrimary
            )
        }
        items(otherMembers, key = { "dial_${it.memberId}" }) { member ->
            val online = uiState.commPresenceMap[CommIdHelper.cleanMemberId(member.memberId)]?.isEffectivelyOnline() == true
            Surface(
                color = RsgSurfaceCard,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, RsgBorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(12.dp)
                ) {
                    RsgAvatar(name = member.name, avatarColorHex = member.avatarColorHex, photoPath = member.photoPath, size = 42.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(member.name, fontWeight = FontWeight.Bold, color = RsgTextPrimary)
                        Text(
                            text = if (online) "Online • ${member.userRole.displayName}" else "Offline • ${member.userRole.displayName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (online) RsgEmeraldGlow else RsgTextMuted
                        )
                    }
                    IconButton(
                        onClick = { onStartCall(member.memberId, member.name, CommunicationConstants.CALL_AUDIO) },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("dial_audio_${member.memberId}")
                    ) {
                        Icon(Icons.Default.Call, contentDescription = "Audio Call ${member.name}", tint = RsgCyanGlow)
                    }
                    IconButton(
                        onClick = { onStartCall(member.memberId, member.name, CommunicationConstants.CALL_VIDEO) },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("dial_video_${member.memberId}")
                    ) {
                        Icon(Icons.Default.Videocam, contentDescription = "Video Call ${member.name}", tint = RsgGoldPrimary)
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "CALL HISTORY",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = RsgGoldPrimary
            )
        }

        if (uiState.commCalls.isEmpty()) {
            item {
                Text("No calls recorded yet.", color = RsgTextMuted, modifier = Modifier.padding(8.dp))
            }
        } else {
            items(uiState.commCalls, key = { it.callId }) { call ->
                val isIncoming = call.direction.equals("INCOMING", ignoreCase = true) ||
                    call.receiverId.equals(currentUser.memberId, ignoreCase = true)
                val peerName = if (isIncoming) call.callerName else call.receiverName
                val peerId = if (isIncoming) call.callerId else call.receiverId
                val statusColor = when (call.status) {
                    CommunicationConstants.CALL_MISSED,
                    CommunicationConstants.CALL_REJECTED,
                    CommunicationConstants.CALL_FAILED -> RsgRoseGlow
                    CommunicationConstants.CALL_ACCEPTED,
                    CommunicationConstants.CALL_ENDED -> RsgEmeraldGlow
                    else -> RsgGoldPrimary
                }
                Surface(
                    color = RsgSurfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, RsgBorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Icon(
                            imageVector = if (isIncoming) Icons.Default.CallReceived else Icons.Default.CallMade,
                            contentDescription = call.direction,
                            tint = statusColor
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(peerName, fontWeight = FontWeight.Bold, color = RsgTextPrimary)
                            Text(
                                text = "${call.callType} • ${call.status} • ${formatDurationMmSs(call.durationSeconds)} • ${formatCommDateTime(call.startTime)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = RsgTextMuted
                            )
                        }
                        IconButton(
                            onClick = { onStartCall(peerId, peerName, call.callType) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = if (call.callType == CommunicationConstants.CALL_VIDEO) Icons.Default.Videocam else Icons.Default.Call,
                                contentDescription = "Call again",
                                tint = RsgCyanGlow
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MeetingsTabContent(
    uiState: RsgUiState,
    onOpenJoinById: () -> Unit,
    onJoinMeeting: (MeetingRecordEntity) -> Unit,
    onShareInvite: (MeetingRecordEntity) -> Unit,
    onCancelMeeting: (MeetingRecordEntity) -> Unit,
    onEndMeeting: (MeetingRecordEntity) -> Unit,
    onViewAttendance: (MeetingRecordEntity) -> Unit
) {
    val currentUser = uiState.currentUser ?: return
    val myCleanId = CommIdHelper.cleanMemberId(currentUser.memberId)

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            OutlinedButton(
                onClick = onOpenJoinById,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("meeting_join_by_id_btn")
            ) {
                Icon(Icons.Default.MeetingRoom, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Join Meeting by ID & Password")
            }
        }

        if (uiState.commMeetings.isEmpty()) {
            item {
                Surface(
                    color = RsgSurfaceCard,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, RsgBorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(Icons.Outlined.VideoCall, contentDescription = null, tint = RsgTextMuted, modifier = Modifier.size(36.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("No meetings scheduled", color = RsgTextPrimary, fontWeight = FontWeight.SemiBold)
                        Text("Use 'Start Now' or 'Schedule' above to launch an RSG video meeting.", color = RsgTextMuted, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        } else {
            items(uiState.commMeetings, key = { it.meetingId }) { mtg ->
                val isHostOrAdmin = mtg.organizerId.equals(myCleanId, ignoreCase = true) ||
                    currentUser.userRole == UserRole.SUPER_ADMIN ||
                    currentUser.userRole == UserRole.MEMBER_ADMIN ||
                    myCleanId in mtg.coHostMemberIdsList()
                val isJoinable = mtg.status == CommunicationConstants.MEETING_UPCOMING ||
                    mtg.status == CommunicationConstants.MEETING_ONGOING

                Surface(
                    color = RsgSurfaceCard,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, if (mtg.status == CommunicationConstants.MEETING_ONGOING) RsgEmeraldGlow else RsgBorderSubtle),
                    modifier = Modifier.fillMaxWidth().testTag("meeting_card_${mtg.meetingId}")
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(mtg.title, fontWeight = FontWeight.Bold, color = RsgTextPrimary, modifier = Modifier.weight(1f))
                            Surface(
                                color = when (mtg.status) {
                                    CommunicationConstants.MEETING_ONGOING -> RsgEmeraldGlow.copy(alpha = 0.2f)
                                    CommunicationConstants.MEETING_UPCOMING -> RsgCyanGlow.copy(alpha = 0.2f)
                                    else -> RsgRoseGlow.copy(alpha = 0.2f)
                                },
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = mtg.status,
                                    color = when (mtg.status) {
                                        CommunicationConstants.MEETING_ONGOING -> RsgEmeraldGlow
                                        CommunicationConstants.MEETING_UPCOMING -> RsgCyanGlow
                                        else -> RsgRoseGlow
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        if (mtg.agenda.isNotBlank()) {
                            Text(mtg.agenda, color = RsgTextMuted, style = MaterialTheme.typography.bodySmall)
                        }

                        Text(
                            text = "ID: ${mtg.meetingId} • Host: ${mtg.organizerName} • ${formatCommDateTime(mtg.scheduledStartTime)} (${mtg.durationMinutes}m)",
                            style = MaterialTheme.typography.labelSmall,
                            color = RsgGoldPrimary
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (isJoinable) {
                                Button(
                                    onClick = { onJoinMeeting(mtg) },
                                    colors = ButtonDefaults.buttonColors(containerColor = RsgEmeraldGlow),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Join", color = Color.Black, fontWeight = FontWeight.Bold)
                                }
                            }
                            OutlinedButton(
                                onClick = { onShareInvite(mtg) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = "Share Invite", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Invite")
                            }
                            OutlinedButton(
                                onClick = { onViewAttendance(mtg) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Log")
                            }
                            if (isHostOrAdmin && isJoinable) {
                                IconButton(
                                    onClick = {
                                        if (mtg.status == CommunicationConstants.MEETING_ONGOING) onEndMeeting(mtg)
                                        else onCancelMeeting(mtg)
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Default.Cancel, contentDescription = "Cancel/End Meeting", tint = RsgRoseGlow)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationsTabContent(
    uiState: RsgUiState,
    onTapNotification: (NotificationRecordEntity) -> Unit
) {
    val myCleanId = uiState.currentUser?.memberId?.let { CommIdHelper.cleanMemberId(it) }.orEmpty()
    val myNotifs = remember(uiState.commNotifications, myCleanId) {
        uiState.commNotifications.filter { CommIdHelper.cleanMemberId(it.recipientMemberId) == myCleanId }
    }

    if (myNotifs.isEmpty()) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Text("No notifications yet.", color = RsgTextMuted)
        }
        return
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(myNotifs, key = { it.notificationId }) { notif ->
            Surface(
                color = if (notif.isRead) RsgSurfaceCard else RsgSurfaceElevated,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, if (notif.isRead) RsgBorderSubtle else RsgCyanGlow),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onTapNotification(notif) }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(12.dp)
                ) {
                    val icon = when (notif.type) {
                        CommunicationConstants.NOTIF_CALL,
                        CommunicationConstants.NOTIF_MISSED_CALL -> Icons.Default.Call
                        CommunicationConstants.NOTIF_MEETING_INVITE,
                        CommunicationConstants.NOTIF_MEETING_CANCEL -> Icons.Default.Videocam
                        else -> Icons.Default.Forum
                    }
                    Icon(icon, contentDescription = notif.type, tint = if (notif.isRead) RsgTextMuted else RsgGoldPrimary)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(notif.title, fontWeight = FontWeight.Bold, color = RsgTextPrimary)
                        Text(notif.message, style = MaterialTheme.typography.bodySmall, color = RsgTextMuted)
                        Text(formatCommDateTime(notif.timestamp), style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
                    }
                }
            }
        }
    }
}

// ==================== GLOBAL INCOMING CALL, ACTIVE CALL & MEETING OVERLAYS ====================

@Composable
fun IncomingCallOverlayDialog(
    call: CallSignalingDoc,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    val context = LocalContext.current
    val isVideo = call.callType == CommunicationConstants.CALL_VIDEO
    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            onAccept()
        }
    }

    Surface(
        color = RsgBgDeep.copy(alpha = 0.96f),
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("incoming_call_overlay")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxSize().padding(28.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 36.dp)) {
                Text(
                    text = if (isVideo) "INCOMING VIDEO CALL" else "INCOMING AUDIO CALL",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = RsgCyanGlow
                )
                Spacer(modifier = Modifier.height(24.dp))
                RsgAvatar(name = call.callerName, avatarColorHex = "#FFD700", photoPath = null, size = 104.dp)
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = call.callerName,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = RsgTextPrimary
                )
                Text(
                    text = "${call.callerMemberId} • RSG Secure WebRTC",
                    color = RsgTextMuted
                )
            }

            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    FilledIconButton(
                        onClick = onReject,
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = RsgRoseGlow),
                        modifier = Modifier.size(68.dp).testTag("incoming_call_reject_btn")
                    ) {
                        Icon(Icons.Default.CallEnd, contentDescription = "Decline Call", tint = Color.White, modifier = Modifier.size(32.dp))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Decline", color = RsgRoseGlow, fontWeight = FontWeight.Bold)
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    FilledIconButton(
                        onClick = {
                            val reqPerms = if (isVideo) {
                                arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
                            } else {
                                arrayOf(Manifest.permission.RECORD_AUDIO)
                            }
                            val missing = reqPerms.filter {
                                ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
                            }
                            if (missing.isEmpty()) onAccept() else permLauncher.launch(missing.toTypedArray())
                        },
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = RsgEmeraldGlow),
                        modifier = Modifier.size(68.dp).testTag("incoming_call_accept_btn")
                    ) {
                        Icon(
                            imageVector = if (isVideo) Icons.Default.Videocam else Icons.Default.Call,
                            contentDescription = "Accept Call",
                            tint = Color.Black,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Accept", color = RsgEmeraldGlow, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun ActiveCallScreen(
    call: CallSignalingDoc,
    currentMemberId: String,
    connectionState: String,
    durationSeconds: Long,
    isMicMuted: Boolean,
    isSpeakerOn: Boolean,
    isCameraEnabled: Boolean,
    webRtcManager: RsgWebRtcManager,
    onToggleMic: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleCamera: () -> Unit,
    onSwitchCamera: () -> Unit,
    onEndCall: () -> Unit
) {
    BackHandler { onEndCall() }

    val isVideo = call.callType == CommunicationConstants.CALL_VIDEO
    val isCaller = call.callerMemberId.equals(CommIdHelper.cleanMemberId(currentMemberId), ignoreCase = true)
    val peerName = if (isCaller) call.receiverName else call.callerName

    val localTrack by webRtcManager.localVideoTrackFlow.collectAsState()
    val remoteTrack by webRtcManager.remoteVideoTrackFlow.collectAsState()
    val eglCtx = remember { webRtcManager.eglContext() }

    val statusLabel = when {
        call.state == CommunicationConstants.CALL_ACCEPTED && connectionState == "CONNECTED" ->
            formatDurationMmSs(durationSeconds)
        call.state == CommunicationConstants.CALL_ACCEPTED ->
            "Connecting • ${formatDurationMmSs(durationSeconds)}"
        call.state == CommunicationConstants.CALL_RINGING -> "Ringing..."
        call.state == CommunicationConstants.CALL_CALLING -> "Calling..."
        else -> call.state
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF070B14))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("active_call_screen")
    ) {
        if (isVideo && remoteTrack != null && eglCtx != null) {
            WebRtcVideoSurface(
                videoTrack = remoteTrack,
                eglContext = eglCtx,
                mirror = false,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                RsgAvatar(name = peerName, avatarColorHex = "#06B6D4", photoPath = null, size = 96.dp)
                Spacer(modifier = Modifier.height(16.dp))
                Text(peerName, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
                Spacer(modifier = Modifier.height(6.dp))
                Text(statusLabel, color = RsgCyanGlow, style = MaterialTheme.typography.titleMedium)
            }
        }

        // Top Call Banner
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(16.dp).align(Alignment.TopCenter)
        ) {
            Surface(color = Color.Black.copy(alpha = 0.55f), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Text(peerName, color = Color.White, fontWeight = FontWeight.Bold)
                    Text("$statusLabel • $connectionState", color = RsgCyanGlow, style = MaterialTheme.typography.labelSmall)
                }
            }

            if (isVideo && localTrack != null && eglCtx != null && isCameraEnabled) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.5.dp, RsgGoldPrimary),
                    modifier = Modifier.size(width = 108.dp, height = 148.dp)
                ) {
                    WebRtcVideoSurface(
                        videoTrack = localTrack,
                        eglContext = eglCtx,
                        mirror = true,
                        zOrderMediaOverlay = true,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // Bottom Controls
        Surface(
            color = Color(0xFF0F172A).copy(alpha = 0.92f),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .align(Alignment.BottomCenter)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
            ) {
                IconButton(onClick = onToggleMic, modifier = Modifier.minimumInteractiveComponentSize().testTag("call_mute_btn")) {
                    Icon(
                        imageVector = if (isMicMuted) Icons.Default.MicOff else Icons.Default.Mic,
                        contentDescription = if (isMicMuted) "Unmute" else "Mute",
                        tint = if (isMicMuted) RsgRoseGlow else Color.White
                    )
                }
                IconButton(onClick = onToggleSpeaker, modifier = Modifier.minimumInteractiveComponentSize().testTag("call_speaker_btn")) {
                    Icon(
                        imageVector = if (isSpeakerOn) Icons.Default.VolumeUp else Icons.Default.VolumeDown,
                        contentDescription = "Speaker",
                        tint = if (isSpeakerOn) RsgGoldPrimary else Color.White
                    )
                }
                if (isVideo) {
                    IconButton(onClick = onToggleCamera, modifier = Modifier.minimumInteractiveComponentSize().testTag("call_cam_btn")) {
                        Icon(
                            imageVector = if (isCameraEnabled) Icons.Default.Videocam else Icons.Default.VideocamOff,
                            contentDescription = "Camera",
                            tint = if (isCameraEnabled) Color.White else RsgRoseGlow
                        )
                    }
                    IconButton(onClick = onSwitchCamera, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Default.Cameraswitch, contentDescription = "Switch Camera", tint = Color.White)
                    }
                }
                FilledIconButton(
                    onClick = onEndCall,
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = RsgRoseGlow),
                    modifier = Modifier.size(56.dp).testTag("call_end_btn")
                ) {
                    Icon(Icons.Default.CallEnd, contentDescription = "End Call", tint = Color.White)
                }
            }
        }
    }
}

@Composable
fun GroupVideoMeetingRoomScreen(
    meeting: MeetingRecordEntity,
    uiState: RsgUiState,
    viewModel: RsgViewModel
) {
    BackHandler { viewModel.leaveActiveMeeting() }

    val context = LocalContext.current
    val currentUser = uiState.currentUser ?: return
    val myCleanId = CommIdHelper.cleanMemberId(currentUser.memberId)
    val participants = remember(uiState.activeMeetingParticipants) {
        uiState.activeMeetingParticipants.filter { it.isActiveInRoom }
    }
    val myParticipant = participants.firstOrNull { CommIdHelper.cleanMemberId(it.memberId) == myCleanId }
    val amIModerator = myParticipant?.role == "HOST" ||
        myParticipant?.role == "CO_HOST" ||
        meeting.organizerId.equals(myCleanId, ignoreCase = true) ||
        currentUser.userRole == UserRole.SUPER_ADMIN

    val localTrack by viewModel.webRtcManager.localVideoTrackFlow.collectAsState()
    val remoteTracks by viewModel.webRtcManager.meetingRemoteTracksFlow.collectAsState()
    val eglCtx = remember { viewModel.webRtcManager.eglContext() }
    var showModerationSheet by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF070B14))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(12.dp)
            .testTag("meeting_room_screen")
    ) {
        // Top Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(meeting.title, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = "ID: ${meeting.meetingId} • ${participants.size} active",
                    color = RsgCyanGlow,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            IconButton(
                onClick = { shareMeetingInvite(context, meeting) },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Default.Share, contentDescription = "Share Invite", tint = RsgGoldPrimary)
            }
            IconButton(
                onClick = { showModerationSheet = true },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("meeting_participants_btn")
            ) {
                Icon(Icons.Default.People, contentDescription = "Participants", tint = Color.White)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Video Mesh Tiles
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 155.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            if (participants.isEmpty()) {
                item {
                    MeetingVideoTile(
                        name = "${currentUser.name} (You)",
                        role = if (amIModerator) "HOST" else "PARTICIPANT",
                        isMuted = uiState.isCommMicMuted,
                        isVideoEnabled = uiState.isCommCameraEnabled,
                        videoTrack = localTrack,
                        eglContext = eglCtx,
                        mirror = true
                    )
                }
            } else {
                items(participants, key = { it.memberId }) { part ->
                    val isMe = CommIdHelper.cleanMemberId(part.memberId) == myCleanId
                    val track = if (isMe) localTrack else remoteTracks[part.uid]
                    MeetingVideoTile(
                        name = if (isMe) "${part.memberName} (You)" else part.memberName,
                        role = part.role,
                        isMuted = part.isAudioMuted,
                        isVideoEnabled = part.isVideoEnabled,
                        videoTrack = track,
                        eglContext = eglCtx,
                        mirror = isMe
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Bottom Controls
        Surface(
            color = Color(0xFF0F172A),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
            ) {
                IconButton(
                    onClick = { viewModel.toggleMeetingMicMute() },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("meeting_mic_btn")
                ) {
                    Icon(
                        imageVector = if (uiState.isCommMicMuted) Icons.Default.MicOff else Icons.Default.Mic,
                        contentDescription = "Toggle Mic",
                        tint = if (uiState.isCommMicMuted) RsgRoseGlow else Color.White
                    )
                }
                IconButton(
                    onClick = { viewModel.toggleMeetingCamera() },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("meeting_cam_btn")
                ) {
                    Icon(
                        imageVector = if (uiState.isCommCameraEnabled) Icons.Default.Videocam else Icons.Default.VideocamOff,
                        contentDescription = "Toggle Camera",
                        tint = if (uiState.isCommCameraEnabled) Color.White else RsgRoseGlow
                    )
                }
                IconButton(
                    onClick = { viewModel.switchCallCamera() },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Default.Cameraswitch, contentDescription = "Switch Camera", tint = Color.White)
                }
                Button(
                    onClick = { viewModel.leaveActiveMeeting() },
                    colors = ButtonDefaults.buttonColors(containerColor = RsgRoseGlow),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("meeting_leave_btn")
                ) {
                    Text("Leave", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showModerationSheet) {
        AlertDialog(
            onDismissRequest = { showModerationSheet = false },
            title = { Text("Participants (${participants.size})", color = RsgGoldPrimary) },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 340.dp)) {
                    items(participants, key = { "mod_${it.memberId}" }) { p ->
                        val isMe = CommIdHelper.cleanMemberId(p.memberId) == myCleanId
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.memberName, fontWeight = FontWeight.SemiBold, color = RsgTextPrimary)
                                Text(
                                    "${p.role} • ${if (p.isAudioMuted) "Muted" else "Mic On"} • ${if (p.isVideoEnabled) "Cam On" else "Cam Off"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RsgTextMuted
                                )
                            }
                            if (amIModerator && !isMe) {
                                IconButton(
                                    onClick = { viewModel.moderateMeetingParticipant(p, muteAudio = !p.mutedByHost) }
                                ) {
                                    Icon(
                                        imageVector = if (p.mutedByHost) Icons.Default.MicOff else Icons.Default.Mic,
                                        contentDescription = "Toggle host mute",
                                        tint = if (p.mutedByHost) RsgRoseGlow else RsgCyanGlow
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.moderateMeetingParticipant(p, disableCamera = !p.cameraDisabledByHost) }
                                ) {
                                    Icon(
                                        imageVector = if (p.cameraDisabledByHost) Icons.Default.VideocamOff else Icons.Default.Videocam,
                                        contentDescription = "Toggle camera lock",
                                        tint = if (p.cameraDisabledByHost) RsgRoseGlow else RsgGoldPrimary
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.moderateMeetingParticipant(p, removeFromRoom = true) }
                                ) {
                                    Icon(Icons.Default.PersonRemove, contentDescription = "Remove participant", tint = RsgRoseGlow)
                                }
                            }
                        }
                        HorizontalDivider(color = RsgBorderSubtle)
                    }
                }
            },
            confirmButton = {
                if (amIModerator) {
                    Button(
                        onClick = {
                            showModerationSheet = false
                            viewModel.endMeetingForAll(meeting)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = RsgRoseGlow)
                    ) {
                        Text("End Meeting for All", color = Color.White)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showModerationSheet = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun MeetingVideoTile(
    name: String,
    role: String,
    isMuted: Boolean,
    isVideoEnabled: Boolean,
    videoTrack: VideoTrack?,
    eglContext: EglBase.Context?,
    mirror: Boolean
) {
    Surface(
        color = Color(0xFF1E293B),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (role == "HOST") RsgGoldPrimary else RsgBorderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .height(190.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (isVideoEnabled && videoTrack != null && eglContext != null) {
                WebRtcVideoSurface(
                    videoTrack = videoTrack,
                    eglContext = eglContext,
                    mirror = mirror,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    RsgAvatar(name = name, avatarColorHex = "#06B6D4", photoPath = null, size = 56.dp)
                }
            }
            Surface(
                color = Color.Black.copy(alpha = 0.6f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = name,
                        color = Color.White,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 110.dp)
                    )
                    if (isMuted) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(Icons.Default.MicOff, contentDescription = "Muted", tint = RsgRoseGlow, modifier = Modifier.size(13.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun WebRtcVideoSurface(
    videoTrack: VideoTrack?,
    eglContext: EglBase.Context?,
    mirror: Boolean,
    modifier: Modifier = Modifier,
    zOrderMediaOverlay: Boolean = false
) {
    if (videoTrack == null || eglContext == null) return
    var viewRef by remember { mutableStateOf<SurfaceViewRenderer?>(null) }
    DisposableEffect(viewRef, videoTrack, eglContext) {
        val renderer = viewRef
        if (renderer != null) {
            runCatching { videoTrack.addSink(renderer) }
        }
        onDispose {
            if (renderer != null) {
                runCatching { videoTrack.removeSink(renderer) }
            }
        }
    }
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            SurfaceViewRenderer(ctx).apply {
                init(eglContext, null)
                setZOrderMediaOverlay(zOrderMediaOverlay)
                setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                setEnableHardwareScaler(true)
                setMirror(mirror)
                viewRef = this
            }
        },
        update = { view ->
            view.setMirror(mirror)
        },
        onRelease = { view ->
            runCatching { videoTrack.removeSink(view) }
            runCatching { view.release() }
            if (viewRef == view) viewRef = null
        }
    )
}

private fun shareMeetingInvite(context: android.content.Context, meeting: MeetingRecordEntity) {
    val body = buildString {
        appendLine("RSG Manager Video Meeting Invite")
        appendLine("Topic: ${meeting.title}")
        if (meeting.agenda.isNotBlank()) appendLine("Agenda: ${meeting.agenda}")
        appendLine("Meeting ID: ${meeting.meetingId}")
        if (meeting.password.isNotBlank()) appendLine("Password: ${meeting.password}")
        appendLine("Host: ${meeting.organizerName}")
        appendLine("When: ${formatCommDateTime(meeting.scheduledStartTime)}")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "RSG Meeting Invite: ${meeting.title}")
        putExtra(Intent.EXTRA_TEXT, body)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(Intent.createChooser(intent, "Share Meeting Invite")) }
}

// ==================== DIALOGS ====================

@Composable
fun NewChatDialog(
    members: List<MemberEntity>,
    currentMember: MemberEntity?,
    onDismiss: () -> Unit,
    onStartDirect: (MemberEntity) -> Unit,
    onCreateGroup: (String, List<String>) -> Unit
) {
    val others = members.filter { it.isActive && !it.memberId.equals(currentMember?.memberId, ignoreCase = true) }
    var isGroup by remember { mutableStateOf(false) }
    var groupTitle by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Start Conversation", color = RsgGoldPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !isGroup,
                        onClick = { isGroup = false },
                        label = { Text("1-on-1 Direct") }
                    )
                    FilterChip(
                        selected = isGroup,
                        onClick = { isGroup = true },
                        label = { Text("Group Chat") }
                    )
                }
                if (isGroup) {
                    OutlinedTextField(
                        value = groupTitle,
                        onValueChange = { groupTitle = it },
                        label = { Text("Group Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("new_group_title_input")
                    )
                }
                LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
                    items(others) { m ->
                        val checked = m.memberId in selectedIds
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (!isGroup) {
                                        onStartDirect(m)
                                    } else {
                                        selectedIds = if (checked) selectedIds - m.memberId else selectedIds + m.memberId
                                    }
                                }
                                .padding(vertical = 8.dp)
                        ) {
                            RsgAvatar(name = m.name, avatarColorHex = m.avatarColorHex, photoPath = m.photoPath, size = 36.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(m.name, color = RsgTextPrimary, fontWeight = FontWeight.Medium)
                                Text(m.userRole.displayName, style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
                            }
                            if (isGroup) {
                                Checkbox(checked = checked, onCheckedChange = { c ->
                                    selectedIds = if (c) selectedIds + m.memberId else selectedIds - m.memberId
                                })
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (isGroup) {
                Button(
                    onClick = {
                        if (selectedIds.isNotEmpty()) onCreateGroup(groupTitle, selectedIds.toList())
                    },
                    enabled = selectedIds.isNotEmpty(),
                    modifier = Modifier.testTag("create_group_confirm_btn")
                ) {
                    Text("Create Group")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun InstantMeetingDialog(
    onDismiss: () -> Unit,
    onStart: (String, String, String) -> Unit
) {
    var title by remember { mutableStateOf("RSG Live Executive Sync") }
    var agenda by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Start Instant Meeting", color = RsgGoldPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Topic") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = agenda, onValueChange = { agenda = it }, label = { Text("Agenda (optional)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Passcode (optional)") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = { onStart(title, agenda, password) }, modifier = Modifier.testTag("start_instant_confirm_btn")) {
                Text("Launch Room")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ScheduleMeetingDialog(
    onDismiss: () -> Unit,
    onSchedule: (String, String, String, Int, Int) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var agenda by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var startsInMinutes by remember { mutableStateOf("30") }
    var durationMinutes by remember { mutableStateOf("45") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Schedule RSG Meeting", color = RsgGoldPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Meeting Title") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = agenda, onValueChange = { agenda = it }, label = { Text("Agenda") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Passcode (optional)") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startsInMinutes,
                        onValueChange = { startsInMinutes = it.filter(Char::isDigit) },
                        label = { Text("Starts in (min)") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = durationMinutes,
                        onValueChange = { durationMinutes = it.filter(Char::isDigit) },
                        label = { Text("Duration (min)") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val offset = (startsInMinutes.toIntOrNull() ?: 30).coerceAtLeast(1)
                    val dur = (durationMinutes.toIntOrNull() ?: 45).coerceIn(5, 720)
                    onSchedule(title.ifBlank { "RSG Meeting" }, agenda, password, offset, dur)
                },
                modifier = Modifier.testTag("schedule_meeting_confirm_btn")
            ) {
                Text("Schedule")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun JoinMeetingDialog(
    onDismiss: () -> Unit,
    onJoin: (String, String) -> Unit
) {
    var meetingId by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Join Meeting by ID", color = RsgGoldPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = meetingId,
                    onValueChange = { meetingId = it },
                    label = { Text("Meeting ID (e.g. RSG-MTG-123456)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("join_meeting_id_input")
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password (if required)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("join_meeting_pwd_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (meetingId.isNotBlank()) onJoin(meetingId.trim(), password) },
                modifier = Modifier.testTag("join_meeting_confirm_btn")
            ) {
                Text("Join Now")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
