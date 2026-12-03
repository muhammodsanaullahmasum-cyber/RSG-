package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.AppModule
import com.example.data.MemberEntity
import com.example.data.NoticeEntity
import com.example.data.RsgBiometricManager
import com.example.data.RsgBiometricStatus
import com.example.data.UserRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.ui.components.PhoneDownloadCenterCard
import com.example.ui.components.RsgThemeSelectionCard
import com.example.ui.theme.LocalRsgTheme
import com.example.ui.theme.RsgAppTheme
import com.example.ui.components.RoleBadgePill
import com.example.ui.components.Rsg3DButton
import com.example.ui.components.Rsg3DCard
import com.example.ui.components.RsgAvatar
import com.example.ui.components.parseHexColor
import com.example.ui.theme.RsgBorderSubtle
import com.example.ui.theme.RsgCoralGlow
import com.example.ui.theme.RsgCyanGlow
import com.example.ui.theme.RsgEmeraldGlow
import com.example.ui.theme.RsgGoldPrimary
import com.example.ui.theme.RsgGoldSoft
import com.example.ui.theme.RsgIndigoGlow
import com.example.ui.theme.RsgRoseGlow
import com.example.ui.theme.RsgSurfaceCard
import com.example.ui.theme.RsgSurfaceElevated
import com.example.ui.theme.RsgTealGlow
import com.example.ui.theme.RsgTextMuted
import com.example.ui.theme.RsgTextPrimary
import com.example.ui.theme.RsgTextSecondary
import com.example.ui.theme.RsgVioletGlow
import com.example.viewmodel.RsgUiState

val ProfilePalette = listOf(
    "#FFD54F",
    "#00E5FF",
    "#00E676",
    "#FF7043",
    "#B388FF",
    "#FF5252",
    "#26C6DA",
    "#7C4DFF"
)

// =========================================================================
// 10. NOTICE SYSTEM SCREEN
// =========================================================================
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoticeScreen(
    uiState: RsgUiState,
    onAddNotice: (String, String, Boolean) -> Unit,
    onUpdateNotice: (NoticeEntity, String, String, Boolean) -> Unit,
    onDeleteNotice: (NoticeEntity) -> Unit,
    onToggleMarquee: (Boolean) -> Unit
) {
    val canManageNotices = uiState.canManageNotices

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showDialog by remember { mutableStateOf(false) }
    var editingNotice by remember { mutableStateOf<NoticeEntity?>(null) }

    val filteredNotices = remember(uiState.notices, searchQuery) {
        uiState.notices.filter { n ->
            searchQuery.isBlank() ||
                    n.title.contains(searchQuery, ignoreCase = true) ||
                    n.message.contains(searchQuery, ignoreCase = true) ||
                    n.author.contains(searchQuery, ignoreCase = true)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("notice_screen_list")
    ) {
        // Notice Header & Live Ticker Banner
        item {
            Rsg3DCard(
                glowColor = RsgCoralGlow,
                cornerRadius = 22.dp,
                depthHeight = 4.dp,
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(RsgCoralGlow.copy(alpha = 0.2f))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Campaign,
                                    contentDescription = "Notices",
                                    tint = RsgCoralGlow,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "RSG Official Notice Board",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                    color = RsgTextPrimary
                                )
                                Text(
                                    text = if (canManageNotices) "Admin Mode: Create, Edit & Delete Notices"
                                    else "Member View: Read-Only Announcements",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = RsgCoralGlow
                                )
                            }
                        }

                        if (canManageNotices) {
                            Rsg3DButton(
                                text = "Post Notice",
                                icon = Icons.Default.Add,
                                accentColor = RsgCoralGlow,
                                testTag = "add_notice_button",
                                onClick = {
                                    editingNotice = null
                                    showDialog = true
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Smooth Scrolling Effect Toggle
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(RsgSurfaceElevated)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Dashboard Smooth Scrolling Ticker",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = RsgTextPrimary
                            )
                            Text(
                                text = "Animate the latest notice across the dashboard",
                                style = MaterialTheme.typography.labelSmall,
                                color = RsgTextMuted
                            )
                        }
                        Switch(
                            checked = uiState.settings.noticeMarqueeEnabled,
                            onCheckedChange = onToggleMarquee,
                            modifier = Modifier.testTag("notice_marquee_switch")
                        )
                    }

                    // Live Ticker Preview
                    uiState.latestNotice?.let { latest ->
                        Spacer(modifier = Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(RsgCoralGlow.copy(alpha = 0.14f))
                                .border(1.dp, RsgCoralGlow.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            if (uiState.settings.noticeMarqueeEnabled) {
                                Text(
                                    text = "LIVE TICKER: ${latest.title} — ${latest.message} (By ${latest.author}, ${latest.date})",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = RsgGoldSoft,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .basicMarquee(iterations = Int.MAX_VALUE)
                                )
                            } else {
                                Text(
                                    text = "LATEST: ${latest.title} — ${latest.message}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = RsgGoldSoft,
                                    maxLines = 2
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search notices by title, message, or author...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search Notices",
                                tint = RsgCoralGlow
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = RsgCoralGlow,
                            unfocusedBorderColor = RsgBorderSubtle
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("notice_search_input")
                    )
                }
            }
        }

        items(filteredNotices, key = { "notice_${it.id}" }) { notice ->
            Rsg3DCard(
                glowColor = if (notice.isPinned) RsgGoldPrimary else RsgCoralGlow,
                cornerRadius = 18.dp,
                depthHeight = 3.5.dp,
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("notice_card_${notice.id}")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (notice.isPinned) {
                                Icon(
                                    imageVector = Icons.Default.PushPin,
                                    contentDescription = "Pinned Notice",
                                    tint = RsgGoldPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(
                                text = notice.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = RsgTextPrimary
                            )
                        }

                        if (canManageNotices) {
                            Row {
                                IconButton(
                                    onClick = {
                                        editingNotice = notice
                                        showDialog = true
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Edit Notice",
                                        tint = RsgGoldPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteNotice(notice) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete Notice",
                                        tint = RsgRoseGlow,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = notice.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = RsgTextSecondary
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = RsgBorderSubtle)
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Author: ${notice.author} (${notice.authorRole})",
                            style = MaterialTheme.typography.labelSmall,
                            color = RsgGoldPrimary
                        )
                        Text(
                            text = notice.date,
                            style = MaterialTheme.typography.labelSmall,
                            color = RsgTextMuted
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(20.dp)) }
    }

    if (showDialog) {
        val currentEditingNotice = editingNotice
        var titleText by rememberSaveable(currentEditingNotice?.id) { mutableStateOf(currentEditingNotice?.title ?: "") }
        var messageText by rememberSaveable(currentEditingNotice?.id) { mutableStateOf(currentEditingNotice?.message ?: "") }
        var isPinned by rememberSaveable(currentEditingNotice?.id) { mutableStateOf(currentEditingNotice?.isPinned ?: true) }

        AlertDialog(
            onDismissRequest = { showDialog = false },
            containerColor = RsgSurfaceCard,
            titleContentColor = RsgTextPrimary,
            title = {
                Text(
                    text = if (editingNotice == null) "Publish Official Notice" else "Edit Notice",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = titleText,
                        onValueChange = { titleText = it },
                        label = { Text("Notice Title *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("notice_title_input")
                    )
                    OutlinedTextField(
                        value = messageText,
                        onValueChange = { messageText = it },
                        label = { Text("Notice Message *") },
                        minLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("notice_message_input")
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = isPinned,
                            onCheckedChange = { isPinned = it }
                        )
                        Text("Pin as Latest Highlight Notice", color = RsgTextSecondary)
                    }
                }
            },
            confirmButton = {
                Rsg3DButton(
                    text = if (editingNotice == null) "Publish" else "Update",
                    accentColor = RsgCoralGlow,
                    testTag = "save_notice_button",
                    enabled = titleText.isNotBlank() && messageText.isNotBlank(),
                    onClick = {
                        if (currentEditingNotice == null) {
                            onAddNotice(titleText, messageText, isPinned)
                        } else {
                            onUpdateNotice(currentEditingNotice, titleText, messageText, isPinned)
                        }
                        showDialog = false
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("Cancel", color = RsgTextSecondary)
                }
            }
        )
    }
}

// =========================================================================
// 11. PROFILE SYSTEM SCREEN
// =========================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    uiState: RsgUiState,
    onSaveProfile: (String, String, String, String, String?) -> Unit,
    onChangePassword: (String, String, String) -> Unit,
    onSelectTheme: (RsgAppTheme) -> Unit = {},
    onSetAppEntryPassword: (String, String) -> Unit = { _, _ -> },
    onClearAppEntryPassword: () -> Unit = {},
    onToggleFingerprintLock: (Boolean) -> Unit = {},
    onFeedback: (String, Boolean) -> Unit = { _, _ -> },
    isGoogleSignedIn: Boolean = false,
    onConnectGoogleCloud: () -> Unit = {},
    onSignOutGoogle: () -> Unit = {},
    onSyncCloudNow: () -> Unit = {}
) {
    val user = uiState.currentUser ?: return
    val context = LocalContext.current

    // Keyed by all user fields so if an Admin edits the user or Cloud Sync updates them, the UI immediately updates!
    var name by rememberSaveable(user.id, user.name) { mutableStateOf(user.name) }
    var mobile by rememberSaveable(user.id, user.mobile) { mutableStateOf(user.mobile) }
    var email by rememberSaveable(user.id, user.email) { mutableStateOf(user.email) }
    var avatarColorHex by rememberSaveable(user.id, user.avatarColorHex) { mutableStateOf(user.avatarColorHex) }
    var photoPath by rememberSaveable(user.id, user.photoPath) { mutableStateOf(user.photoPath) }

    var currentPwd by rememberSaveable { mutableStateOf("") }
    var newPwd by rememberSaveable { mutableStateOf("") }
    var confirmPwd by rememberSaveable { mutableStateOf("") }
    var showPwd by rememberSaveable { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val savedPath = withContext(Dispatchers.IO) {
                    copyUriToInternalStorage(context, uri)
                }
                if (savedPath != null) {
                    photoPath = savedPath
                    onSaveProfile(
                        name.ifBlank { user.name },
                        mobile,
                        email,
                        avatarColorHex,
                        savedPath
                    )
                } else {
                    onFeedback("প্রোফাইল ছবি প্রসেস করা যায়নি। অন্য ছবি চেষ্টা করুন।", true)
                }
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("profile_screen_list")
    ) {
        // Digital Member Identity Card
        item {
            Rsg3DCard(
                glowColor = user.userRole.badgeColor,
                cornerRadius = 24.dp,
                depthHeight = 4.5.dp,
                contentPadding = PaddingValues(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    RsgAvatar(
                        name = name,
                        avatarColorHex = avatarColorHex,
                        photoPath = photoPath,
                        size = 86.dp,
                        borderColor = user.userRole.badgeColor
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    TextButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.testTag("profile_pick_photo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoCamera,
                            contentDescription = "Change Profile Photo",
                            tint = RsgGoldPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Change Profile Photo", color = RsgGoldPrimary)
                    }

                    // 3D Avatar Ring Color Selector
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(vertical = 4.dp)
                    ) {
                        ProfilePalette.forEach { hex ->
                            val c = parseHexColor(hex)
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .border(
                                        width = if (avatarColorHex.equals(hex, ignoreCase = true)) 2.dp else 0.dp,
                                        color = Color.White,
                                        shape = CircleShape
                                    )
                                    .clickable { avatarColorHex = hex }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = name,
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = RsgTextPrimary
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RoleBadgePill(
                            roleName = user.userRole.displayName,
                            color = user.userRole.badgeColor
                        )
                        Surface(
                            color = RsgGoldPrimary.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, RsgGoldPrimary.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = "Member ID: ${user.memberId}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = RsgGoldPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = RsgBorderSubtle)
                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Active Permitted Modules (${uiState.allowedModules.size}):",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = RsgCyanGlow
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        uiState.allowedModules.forEach { mod ->
                            Surface(
                                color = mod.glowColor.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, mod.glowColor.copy(alpha = 0.5f))
                            ) {
                                Text(
                                    text = mod.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RsgTextPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // RSG Firestore Live Cloud Activation & Status Card (Accessible to all Admins & Members)
        item {
            val cloudStatus = uiState.cloudSyncStatus
            Rsg3DCard(
                glowColor = if (isGoogleSignedIn && cloudStatus.isConnected) RsgEmeraldGlow else RsgCyanGlow,
                cornerRadius = 20.dp,
                depthHeight = 4.dp,
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = if (isGoogleSignedIn && cloudStatus.isConnected) Icons.Default.CloudDone else Icons.Default.CloudSync,
                                contentDescription = "RSG Firestore Live",
                                tint = if (isGoogleSignedIn && cloudStatus.isConnected) RsgEmeraldGlow else RsgCyanGlow
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "RSG Firestore Live Cloud",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = RsgTextPrimary
                                )
                                Text(
                                    text = if (isGoogleSignedIn) {
                                        cloudStatus.userEmail.ifBlank { "Google Account Connected" }
                                    } else {
                                        "রিয়েল-টাইম সিঙ্ক চালু করতে Connect করুন"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isGoogleSignedIn) RsgEmeraldGlow else RsgTextSecondary
                                )
                            }
                        }
                        if (isGoogleSignedIn) {
                            RoleBadgePill(
                                roleName = if (cloudStatus.isCloudAdmin) "Cloud Admin" else "Cloud Member",
                                color = if (cloudStatus.isCloudAdmin) RsgGoldPrimary else RsgCyanGlow
                            )
                        }
                    }

                    if (isGoogleSignedIn && !cloudStatus.isCloudAdmin && user.userRole != UserRole.MEMBER) {
                        Text(
                            text = "আপনি ${user.userRole.displayName}। অন্য সবার ফোনে আপনার পরিবর্তন লাইভ পাঠাতে নিচের Personal Profile Email-এ আপনার এই Gmail (${cloudStatus.userEmail}) সেভ করুন অথবা Super Admin-কে Settings > Connected Google Devices থেকে Admin অন করতে বলুন।",
                            style = MaterialTheme.typography.labelSmall,
                            color = RsgCoralGlow
                        )
                    }

                    if (isGoogleSignedIn && !cloudStatus.lastError.isNullOrBlank()) {
                        Text(
                            text = "Cloud Notice: ${cloudStatus.lastError}",
                            style = MaterialTheme.typography.labelSmall,
                            color = RsgCoralGlow
                        )
                    }

                    if (isGoogleSignedIn) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Rsg3DButton(
                                text = if (uiState.isSyncingCloud) "Syncing..." else "Sync Now",
                                icon = Icons.Default.CloudSync,
                                accentColor = RsgEmeraldGlow,
                                testTag = "profile_firestore_sync_now_button",
                                onClick = onSyncCloudNow,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = onSignOutGoogle,
                                border = BorderStroke(1.dp, RsgRoseGlow.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("profile_sign_out_google_button")
                            ) {
                                Text("Switch Account", color = RsgRoseGlow, maxLines = 1)
                            }
                        }
                    } else {
                        Rsg3DButton(
                            text = "Activate RSG Firestore Live",
                            icon = Icons.Default.CloudSync,
                            accentColor = RsgCyanGlow,
                            testTag = "profile_connect_google_cloud_button",
                            onClick = onConnectGoogleCloud,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // App Theme Personalization Card
        item {
            RsgThemeSelectionCard(
                currentTheme = uiState.selectedTheme,
                onSelectTheme = onSelectTheme
            )
        }

        // Editable Profile Fields Card
        item {
            Rsg3DCard(
                glowColor = RsgIndigoGlow,
                cornerRadius = 20.dp,
                depthHeight = 4.dp,
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Personal Profile Information",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = RsgTextPrimary
                    )

                    OutlinedTextField(
                        value = user.memberId,
                        onValueChange = {},
                        enabled = false,
                        label = { Text("Member ID (Assigned)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = user.userRole.displayName,
                        onValueChange = {},
                        enabled = false,
                        label = { Text("Authorized Role") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Full Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_name_input")
                    )

                    OutlinedTextField(
                        value = mobile,
                        onValueChange = { mobile = it },
                        label = { Text("Mobile Number") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_mobile_input")
                    )

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email Address") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_email_input")
                    )

                    Rsg3DButton(
                        text = "Save Profile & Sync Across App",
                        icon = Icons.Default.Save,
                        accentColor = RsgGoldPrimary,
                        testTag = "save_profile_button",
                        enabled = name.isNotBlank(),
                        onClick = {
                            onSaveProfile(name, mobile, email, avatarColorHex, photoPath)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Change Own Password Section
        item {
            PasswordChangeCard(
                currentPwd = currentPwd,
                onCurrentPwdChange = { currentPwd = it },
                newPwd = newPwd,
                onNewPwdChange = { newPwd = it },
                confirmPwd = confirmPwd,
                onConfirmPwdChange = { confirmPwd = it },
                showPwd = showPwd,
                onToggleShowPwd = { showPwd = !showPwd },
                onSubmit = {
                    onChangePassword(currentPwd, newPwd, confirmPwd)
                    currentPwd = ""
                    newPwd = ""
                    confirmPwd = ""
                }
            )
        }

        // App Entry Lock Password Section (Pre-Entry Security Lock + Fingerprint)
        item {
            AppEntryPasswordCard(
                currentEntryPassword = user.appEntryPassword,
                isFingerprintEnabled = uiState.isFingerprintLockEnabled,
                onSaveEntryPassword = onSetAppEntryPassword,
                onClearEntryPassword = onClearAppEntryPassword,
                onToggleFingerprintLock = onToggleFingerprintLock,
                onFeedback = onFeedback
            )
        }

        item { Spacer(modifier = Modifier.height(20.dp)) }
    }
}

@Composable
private fun PasswordChangeCard(
    currentPwd: String,
    onCurrentPwdChange: (String) -> Unit,
    newPwd: String,
    onNewPwdChange: (String) -> Unit,
    confirmPwd: String,
    onConfirmPwdChange: (String) -> Unit,
    showPwd: Boolean,
    onToggleShowPwd: () -> Unit,
    onSubmit: () -> Unit
) {
    Rsg3DCard(
        glowColor = RsgRoseGlow,
        cornerRadius = 20.dp,
        depthHeight = 4.dp,
        contentPadding = PaddingValues(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Key,
                        contentDescription = "Change Password",
                        tint = RsgGoldPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Change Account Password",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = RsgTextPrimary
                    )
                }

                IconButton(onClick = onToggleShowPwd) {
                    Icon(
                        imageVector = if (showPwd) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = "Toggle Password Visibility",
                        tint = RsgTextSecondary
                    )
                }
            }

            val transformation = if (showPwd) VisualTransformation.None else PasswordVisualTransformation()

            OutlinedTextField(
                value = currentPwd,
                onValueChange = onCurrentPwdChange,
                label = { Text("Current Password") },
                visualTransformation = transformation,
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("change_pwd_current_input")
            )

            OutlinedTextField(
                value = newPwd,
                onValueChange = onNewPwdChange,
                label = { Text("New Password") },
                visualTransformation = transformation,
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("change_pwd_new_input")
            )

            OutlinedTextField(
                value = confirmPwd,
                onValueChange = onConfirmPwdChange,
                label = { Text("Confirm New Password") },
                visualTransformation = transformation,
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("change_pwd_confirm_input")
            )

            Rsg3DButton(
                text = "Update Password Securely",
                icon = Icons.Default.Lock,
                accentColor = RsgRoseGlow,
                textColor = Color.White,
                testTag = "submit_password_change_button",
                enabled = currentPwd.isNotBlank() && newPwd.isNotBlank() && confirmPwd.isNotBlank(),
                onClick = onSubmit,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun AppEntryPasswordCard(
    currentEntryPassword: String,
    isFingerprintEnabled: Boolean = false,
    onSaveEntryPassword: (String, String) -> Unit,
    onClearEntryPassword: () -> Unit,
    onToggleFingerprintLock: (Boolean) -> Unit = {},
    onFeedback: (String, Boolean) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var biometricStatus by remember {
        mutableStateOf(RsgBiometricManager.checkBiometricAvailability(context))
    }
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                biometricStatus = RsgBiometricManager.checkBiometricAvailability(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var newEntryPwd by rememberSaveable { mutableStateOf("") }
    var confirmEntryPwd by rememberSaveable { mutableStateOf("") }
    var showEntryPwd by rememberSaveable { mutableStateOf(false) }
    val isConfigured = currentEntryPassword.isNotBlank()

    Rsg3DCard(
        glowColor = RsgGoldPrimary,
        cornerRadius = 20.dp,
        depthHeight = 4.dp,
        contentPadding = PaddingValues(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = "App Entry Password",
                        tint = RsgGoldPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "App Entry Lock Password",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = RsgTextPrimary
                        )
                        Text(
                            text = "অ্যাপসে ঢোকার আগে অতিরিক্ত পাসওয়ার্ড সেট করুন",
                            style = MaterialTheme.typography.labelSmall,
                            color = RsgGoldPrimary
                        )
                    }
                }

                Surface(
                    color = if (isConfigured) RsgEmeraldGlow.copy(alpha = 0.16f) else RsgSurfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isConfigured) RsgEmeraldGlow.copy(alpha = 0.6f) else RsgBorderSubtle
                    )
                ) {
                    Text(
                        text = if (isConfigured) "সক্রিয়" else "সেট নেই",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isConfigured) RsgEmeraldGlow else RsgTextMuted,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = "লগইন পাসওয়ার্ডের পাশাপাশি অ্যাপ ওপেন করার আগে নিজের মন মতো পাসওয়ার্ড/পিন দিন (কমপক্ষে ৪ অক্ষর)।",
                style = MaterialTheme.typography.bodySmall,
                color = RsgTextSecondary
            )

            if (isConfigured) {
                Surface(
                    color = RsgSurfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, RsgGoldPrimary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = if (showEntryPwd) "বর্তমান এন্ট্রি পাসওয়ার্ড: $currentEntryPassword" else "বর্তমান এন্ট্রি পাসওয়ার্ড: ••••••",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = RsgGoldPrimary
                        )
                        IconButton(
                            onClick = { showEntryPwd = !showEntryPwd },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = if (showEntryPwd) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Toggle App Entry Password",
                                tint = RsgTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            val transformation = if (showEntryPwd) VisualTransformation.None else PasswordVisualTransformation()

            OutlinedTextField(
                value = newEntryPwd,
                onValueChange = { newEntryPwd = it },
                label = { Text("নতুন অ্যাপ এন্ট্রি পাসওয়ার্ড (Min 4 chars)") },
                visualTransformation = transformation,
                trailingIcon = {
                    IconButton(onClick = { showEntryPwd = !showEntryPwd }) {
                        Icon(
                            imageVector = if (showEntryPwd) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = "Toggle Visibility",
                            tint = RsgTextSecondary
                        )
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app_entry_set_new_input")
            )

            OutlinedTextField(
                value = confirmEntryPwd,
                onValueChange = { confirmEntryPwd = it },
                label = { Text("অ্যাপ এন্ট্রি পাসওয়ার্ড নিশ্চিত করুন") },
                visualTransformation = transformation,
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app_entry_set_confirm_input")
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Rsg3DButton(
                    text = if (isConfigured) "আপডেট করুন" else "পাসওয়ার্ড সেট করুন",
                    icon = Icons.Default.Lock,
                    accentColor = RsgGoldPrimary,
                    textColor = Color(0xFF0A0B0E),
                    testTag = "save_app_entry_password_button",
                    enabled = newEntryPwd.isNotBlank() && confirmEntryPwd.isNotBlank(),
                    onClick = {
                        onSaveEntryPassword(newEntryPwd, confirmEntryPwd)
                        newEntryPwd = ""
                        confirmEntryPwd = ""
                    },
                    modifier = Modifier.weight(1f)
                )

                if (isConfigured) {
                    TextButton(
                        onClick = {
                            onClearEntryPassword()
                            newEntryPwd = ""
                            confirmEntryPwd = ""
                        },
                        modifier = Modifier.testTag("disable_app_entry_password_button")
                    ) {
                        Text("বন্ধ করুন", color = RsgRoseGlow, fontWeight = FontWeight.Bold)
                    }
                }
            }

            HorizontalDivider(color = RsgBorderSubtle)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.Fingerprint,
                    contentDescription = "Fingerprint Lock Setup",
                    tint = if (isFingerprintEnabled) RsgCyanGlow else RsgGoldPrimary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ফিঙ্গারপ্রিন্ট লক সেটআপ (Fingerprint Lock)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = RsgTextPrimary
                    )
                    Text(
                        text = "নিজস্ব ফিঙ্গারপ্রিন্ট দিয়ে অ্যাপ আনলক করুন। ফিঙ্গারপ্রিন্ট কাজ না করলে App Entry Password দিয়ে ঢুকতে পারবেন।",
                        style = MaterialTheme.typography.labelSmall,
                        color = RsgTextSecondary
                    )
                }
            }

            when (biometricStatus) {
                RsgBiometricStatus.AVAILABLE -> {
                    Surface(
                        color = RsgSurfaceElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isFingerprintEnabled) RsgCyanGlow.copy(alpha = 0.6f) else RsgBorderSubtle
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isFingerprintEnabled) "ফিঙ্গারপ্রিন্ট লক সক্রিয়" else "ফিঙ্গারপ্রিন্ট লক চালু করুন",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (isFingerprintEnabled) RsgCyanGlow else RsgTextPrimary
                                )
                                Text(
                                    text = if (!isConfigured) {
                                        "প্রথমে উপরে একটি App Entry Lock Password সেট করুন"
                                    } else if (isFingerprintEnabled) {
                                        "ফিঙ্গারপ্রিন্ট বা পাসওয়ার্ড যেকোনোটি ব্যবহার করতে পারবেন"
                                    } else {
                                        "সুইচ অন করে আপনার ফিঙ্গারপ্রিন্ট ভেরিফাই করুন"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (!isConfigured) RsgGoldPrimary else RsgTextMuted
                                )
                            }
                            Switch(
                                checked = isFingerprintEnabled,
                                onCheckedChange = { wantEnable ->
                                    if (wantEnable) {
                                        if (!isConfigured) {
                                            onFeedback(
                                                "ফিঙ্গারপ্রিন্ট সেটআপ করার আগে উপরে একটি App Entry Lock Password সেট করুন।",
                                                true
                                            )
                                        } else {
                                            RsgBiometricManager.showFingerprintPrompt(
                                                context = context,
                                                title = "আপনার ফিঙ্গারপ্রিন্ট সেটআপ করুন",
                                                subtitle = "ফিঙ্গারপ্রিন্ট লক চালু করতে সেন্সরে আঙুল দিন",
                                                negativeButtonText = "বাতিল",
                                                onSucceeded = { onToggleFingerprintLock(true) },
                                                onErrorOrCancelled = { err ->
                                                    if (!err.isNullOrBlank()) {
                                                        onFeedback("ফিঙ্গারপ্রিন্ট যাচাই ব্যর্থ হয়েছে: $err", true)
                                                    }
                                                }
                                            )
                                        }
                                    } else {
                                        onToggleFingerprintLock(false)
                                    }
                                },
                                modifier = Modifier.testTag("app_entry_fingerprint_switch")
                            )
                        }
                    }
                }

                RsgBiometricStatus.NONE_ENROLLED -> {
                    Surface(
                        color = RsgSurfaceElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, RsgGoldPrimary.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Text(
                                text = "আপনার ফোনে এখনো কোনো ফিঙ্গারপ্রিন্ট সেট করা নেই। আগে ফোনের সেটিংস থেকে আপনার ফিঙ্গারপ্রিন্ট যোগ করুন।",
                                style = MaterialTheme.typography.bodySmall,
                                color = RsgTextSecondary
                            )
                            OutlinedButton(
                                onClick = { RsgBiometricManager.openDeviceBiometricEnrollSettings(context) },
                                border = BorderStroke(1.dp, RsgGoldPrimary.copy(alpha = 0.7f)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("enroll_device_fingerprint_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Fingerprint,
                                    contentDescription = "Enroll Fingerprint in Settings",
                                    tint = RsgGoldPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "ফোনে ফিঙ্গারপ্রিন্ট যোগ করুন",
                                    color = RsgGoldPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                RsgBiometricStatus.UNAVAILABLE -> {
                    Text(
                        text = "এই ডিভাইসে ফিঙ্গারপ্রিন্ট সেন্সর পাওয়া যায়নি (শুধুমাত্র App Entry Password চালু থাকবে)।",
                        style = MaterialTheme.typography.bodySmall,
                        color = RsgTextMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun SuperAdminAllPasswordsCard(
    members: List<MemberEntity>,
    onAdminUpdateUserPasswords: (MemberEntity, String?, String?) -> Unit
) {
    var editingMember by remember { mutableStateOf<MemberEntity?>(null) }
    var newLoginPwd by rememberSaveable { mutableStateOf("") }
    var newEntryPwd by rememberSaveable { mutableStateOf("") }
    var clearEntryPwd by rememberSaveable { mutableStateOf(false) }

    Rsg3DCard(
        glowColor = RsgGoldPrimary,
        cornerRadius = 22.dp,
        depthHeight = 4.dp,
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.VerifiedUser,
                    contentDescription = "Super Admin Password Vault",
                    tint = RsgGoldPrimary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Super Admin Password Vault (সকল পাসওয়ার্ড)",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = RsgTextPrimary
                    )
                    Text(
                        text = "সকল ইউজারের লগইন ও অ্যাপ-এন্ট্রি পাসওয়ার্ড দেখুন এবং পরিবর্তন করুন",
                        style = MaterialTheme.typography.labelSmall,
                        color = RsgGoldPrimary
                    )
                }
            }

            members.forEach { member ->
                Surface(
                    color = RsgSurfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, member.userRole.badgeColor.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${member.name} (${member.memberId})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = RsgTextPrimary
                            )
                            Text(
                                text = "${member.userRole.displayName} • @${member.username}",
                                style = MaterialTheme.typography.labelSmall,
                                color = member.userRole.badgeColor
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Login Password: ${member.assignedPasswordPlain.ifBlank { "Custom" }}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = RsgCyanGlow
                            )
                            Text(
                                text = "App Entry Password: ${member.appEntryPassword.ifBlank { "সেট করা নেই (Not Set)" }}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (member.appEntryPassword.isNotBlank()) RsgGoldPrimary else RsgTextMuted
                            )
                        }

                        TextButton(
                            onClick = {
                                editingMember = member
                                newLoginPwd = ""
                                newEntryPwd = member.appEntryPassword
                                clearEntryPwd = false
                            },
                            modifier = Modifier.testTag("super_admin_edit_pwd_${member.memberId}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit Passwords",
                                tint = RsgGoldPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("পরিবর্তন", color = RsgGoldPrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    editingMember?.let { target ->
        AlertDialog(
            onDismissRequest = { editingMember = null },
            containerColor = RsgSurfaceCard,
            titleContentColor = RsgTextPrimary,
            title = { Text("${target.name}-এর পাসওয়ার্ড পরিবর্তন") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${target.memberId} (@${target.username}) • বর্তমান Login: ${target.assignedPasswordPlain.ifBlank { "Custom" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = RsgGoldPrimary
                    )
                    OutlinedTextField(
                        value = newLoginPwd,
                        onValueChange = { newLoginPwd = it },
                        label = { Text("নতুন Login Password (অপরিবর্তিত রাখতে ফাঁকা রাখুন)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newEntryPwd,
                        onValueChange = {
                            newEntryPwd = it
                            if (it.isNotBlank()) clearEntryPwd = false
                        },
                        enabled = !clearEntryPwd,
                        label = { Text("App Entry Password (অ্যাপে ঢোকার পাসওয়ার্ড)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = clearEntryPwd,
                            onCheckedChange = {
                                clearEntryPwd = it
                                if (it) newEntryPwd = ""
                            }
                        )
                        Text(
                            text = "App Entry Password বন্ধ করুন (Remove)",
                            style = MaterialTheme.typography.bodySmall,
                            color = RsgRoseGlow
                        )
                    }
                }
            },
            confirmButton = {
                Rsg3DButton(
                    text = "সেভ করুন",
                    accentColor = RsgGoldPrimary,
                    textColor = Color(0xFF0A0B0E),
                    onClick = {
                        val finalLogin = newLoginPwd.trim().takeIf { it.isNotBlank() }
                        val finalEntry = if (clearEntryPwd) "" else newEntryPwd.trim().takeIf { it.isNotBlank() }
                        onAdminUpdateUserPasswords(target, finalLogin, finalEntry)
                        editingMember = null
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { editingMember = null }) {
                    Text("বাতিল", color = RsgTextSecondary)
                }
            }
        )
    }
}

// =========================================================================
// 12 & 13. SECURITY & ACTIVITY / AUDIT LOG SCREEN
// =========================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SecurityScreen(
    uiState: RsgUiState,
    onChangePassword: (String, String, String) -> Unit,
    onUpdateSecuritySettings: (Boolean, Int, Boolean, Boolean) -> Unit,
    onUpdateRolePermissions: (
        role: UserRole,
        allowedModules: Set<AppModule>,
        canManageMembers: Boolean,
        canManageFinance: Boolean,
        canManageNotices: Boolean
    ) -> Unit = { _, _, _, _, _ -> },
    onResetRolePermissions: () -> Unit = {},
    onToggleMemberStatus: (MemberEntity) -> Unit,
    onClearAuditLogs: () -> Unit,
    onSyncCloudNow: () -> Unit = {},
    onPushMasterStateToCloud: () -> Unit = {},
    onSetAppEntryPassword: (String, String) -> Unit = { _, _ -> },
    onClearAppEntryPassword: () -> Unit = {},
    onAdminUpdateUserPasswords: (MemberEntity, String?, String?) -> Unit = { _, _, _ -> },
    onToggleFingerprintLock: (Boolean) -> Unit = {},
    onFeedback: (String, Boolean) -> Unit = { _, _ -> }
) {
    var activeTab by rememberSaveable { mutableStateOf("CONTROLS") } // "CONTROLS" or "AUDIT_LOG"
    var auditSearch by rememberSaveable { mutableStateOf("") }
    var moduleFilter by rememberSaveable { mutableStateOf("ALL") }

    var currentPwd by rememberSaveable { mutableStateOf("") }
    var newPwd by rememberSaveable { mutableStateOf("") }
    var confirmPwd by rememberSaveable { mutableStateOf("") }
    var showPwd by rememberSaveable { mutableStateOf(false) }

    val settings = uiState.settings

    val filteredLogs = remember(uiState.auditLogs, auditSearch, moduleFilter) {
        uiState.auditLogs.filter { log ->
            val matchesMod = moduleFilter == "ALL" || log.module.equals(moduleFilter, ignoreCase = true)
            val matchesSearch = auditSearch.isBlank() ||
                    log.action.contains(auditSearch, ignoreCase = true) ||
                    log.details.contains(auditSearch, ignoreCase = true) ||
                    log.user.contains(auditSearch, ignoreCase = true)
            matchesMod && matchesSearch
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("security_screen_list")
    ) {
        item {
            Rsg3DCard(
                glowColor = RsgRoseGlow,
                cornerRadius = 22.dp,
                depthHeight = 4.dp,
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(RsgRoseGlow.copy(alpha = 0.2f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = "Security Center",
                                tint = RsgRoseGlow,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "RSG Security, Permissions & Audit",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = RsgTextPrimary
                            )
                            Text(
                                text = "Dynamic Role Permissions • Multi-Phone Cloud Sync",
                                style = MaterialTheme.typography.bodySmall,
                                color = RsgGoldPrimary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            color = if (activeTab == "CONTROLS") RsgGoldPrimary else RsgSurfaceElevated,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("security_tab_controls")
                                .clickable { activeTab = "CONTROLS" }
                        ) {
                            Text(
                                text = "Permissions & Controls",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (activeTab == "CONTROLS") {
                                    if (LocalRsgTheme.current.isLogoWallpaper) Color.White else Color.Black
                                } else RsgTextSecondary,
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 12.dp)
                            )
                        }

                        Surface(
                            color = if (activeTab == "AUDIT_LOG") RsgGoldPrimary else RsgSurfaceElevated,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("security_tab_audit_log")
                                .clickable { activeTab = "AUDIT_LOG" }
                        ) {
                            Text(
                                text = "Audit Log (${uiState.auditLogs.size})",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (activeTab == "AUDIT_LOG") {
                                    if (LocalRsgTheme.current.isLogoWallpaper) Color.White else Color.Black
                                } else RsgTextSecondary,
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 12.dp)
                            )
                        }
                    }
                }
            }
        }

        if (activeTab == "CONTROLS") {
            // 1. Live Interactive Role-Based Permission Configurator
            item {
                RolePermissionEditorCard(
                    uiState = uiState,
                    onUpdateRolePermissions = onUpdateRolePermissions,
                    onResetRolePermissions = onResetRolePermissions,
                    onSyncCloudNow = onSyncCloudNow,
                    onPushMasterStateToCloud = onPushMasterStateToCloud
                )
            }

            // 2. Super Admin Password Vault (Visible to Super Admin Only)
            if (uiState.currentUser?.userRole == UserRole.SUPER_ADMIN) {
                item {
                    SuperAdminAllPasswordsCard(
                        members = uiState.members,
                        onAdminUpdateUserPasswords = onAdminUpdateUserPasswords
                    )
                }
            }

            // 3. Change Password Card
            item {
                PasswordChangeCard(
                    currentPwd = currentPwd,
                    onCurrentPwdChange = { currentPwd = it },
                    newPwd = newPwd,
                    onNewPwdChange = { newPwd = it },
                    confirmPwd = confirmPwd,
                    onConfirmPwdChange = { confirmPwd = it },
                    showPwd = showPwd,
                    onToggleShowPwd = { showPwd = !showPwd },
                    onSubmit = {
                        onChangePassword(currentPwd, newPwd, confirmPwd)
                        currentPwd = ""
                        newPwd = ""
                        confirmPwd = ""
                    }
                )
            }

            // 4. App Entry Lock Password & Fingerprint Card for Current User
            uiState.currentUser?.let { current ->
                item {
                    AppEntryPasswordCard(
                        currentEntryPassword = current.appEntryPassword,
                        isFingerprintEnabled = uiState.isFingerprintLockEnabled,
                        onSaveEntryPassword = onSetAppEntryPassword,
                        onClearEntryPassword = onClearAppEntryPassword,
                        onToggleFingerprintLock = onToggleFingerprintLock,
                        onFeedback = onFeedback
                    )
                }
            }

            // 3. Login Protection & Security Controls
            item {
                Rsg3DCard(
                    glowColor = RsgGoldPrimary,
                    cornerRadius = 20.dp,
                    depthHeight = 4.dp,
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Login Protection & Session Controls",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = RsgTextPrimary
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Brute-Force Login Lockout", style = MaterialTheme.typography.titleSmall, color = RsgTextPrimary)
                                Text(
                                    "Automatically lock login after ${settings.maxLoginAttempts} failed attempts",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RsgTextMuted
                                )
                            }
                            Switch(
                                checked = settings.loginProtectionEnabled,
                                onCheckedChange = {
                                    onUpdateSecuritySettings(
                                        it,
                                        settings.maxLoginAttempts,
                                        settings.sessionLockEnabled,
                                        settings.highGlowMode
                                    )
                                }
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Max Login Attempts:", style = MaterialTheme.typography.bodySmall, color = RsgTextSecondary)
                            listOf(3, 5, 10).forEach { limit ->
                                FilterChip(
                                    selected = settings.maxLoginAttempts == limit,
                                    onClick = {
                                        onUpdateSecuritySettings(
                                            settings.loginProtectionEnabled,
                                            limit,
                                            settings.sessionLockEnabled,
                                            settings.highGlowMode
                                        )
                                    },
                                    label = { Text("$limit Tries") }
                                )
                            }
                        }

                        HorizontalDivider(color = RsgBorderSubtle)

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Role-Based Authorization Guard", style = MaterialTheme.typography.titleSmall, color = RsgTextPrimary)
                                Text(
                                    "Strict enforcement blocking unauthorized module access across all screens",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RsgEmeraldGlow
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Active",
                                tint = RsgEmeraldGlow
                            )
                        }
                    }
                }
            }
        } else {
            // ACTIVITY / AUDIT LOG TAB
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = auditSearch,
                            onValueChange = { auditSearch = it },
                            placeholder = { Text("Search audit actions, users, or details...") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Search Audit Log",
                                    tint = RsgGoldPrimary
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = RsgGoldPrimary,
                                unfocusedBorderColor = RsgBorderSubtle
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("audit_log_search_input")
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        TextButton(onClick = onClearAuditLogs) {
                            Text("Clear", color = RsgRoseGlow)
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        listOf("ALL", "GROUP", "FUND", "CASH", "EXPENSE", "NOTICE", "SECURITY").forEach { mod ->
                            FilterChip(
                                selected = moduleFilter == mod,
                                onClick = { moduleFilter = mod },
                                label = { Text(mod) }
                            )
                        }
                    }
                }
            }

            items(filteredLogs, key = { "audit_${it.id}" }) { log ->
                Rsg3DCard(
                    glowColor = RsgVioletGlow,
                    cornerRadius = 16.dp,
                    depthHeight = 3.dp,
                    contentPadding = PaddingValues(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(RsgVioletGlow.copy(alpha = 0.2f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = log.module,
                                tint = RsgVioletGlow,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = log.action,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = RsgTextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    color = RsgGoldPrimary.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = log.module,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = RsgGoldPrimary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = log.details,
                                style = MaterialTheme.typography.bodySmall,
                                color = RsgTextSecondary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Actor: ${log.user} (${log.userRole}) • ${log.date} at ${log.time}",
                                style = MaterialTheme.typography.labelSmall,
                                color = RsgTextMuted
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(20.dp)) }
    }
}

// =========================================================================
// INTERACTIVE ROLE-BASED PERMISSION MATRIX EDITOR CARD
// =========================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RolePermissionEditorCard(
    uiState: RsgUiState,
    onUpdateRolePermissions: (
        role: UserRole,
        allowedModules: Set<AppModule>,
        canManageMembers: Boolean,
        canManageFinance: Boolean,
        canManageNotices: Boolean
    ) -> Unit,
    onResetRolePermissions: () -> Unit,
    onSyncCloudNow: () -> Unit,
    onPushMasterStateToCloud: () -> Unit
) {
    val settings = uiState.settings
    val canEditPermissions = uiState.canManageSecurity
    var selectedRoleTab by rememberSaveable { mutableStateOf(UserRole.MEMBER_ADMIN) }

    val currentRoleModules = remember(selectedRoleTab, settings) {
        settings.roleModules(selectedRoleTab)
    }
    val currentCanManageMembers = remember(selectedRoleTab, settings) {
        settings.roleCanManageMembers(selectedRoleTab)
    }
    val currentCanManageFinance = remember(selectedRoleTab, settings) {
        settings.roleCanManageFinance(selectedRoleTab)
    }
    val currentCanManageNotices = remember(selectedRoleTab, settings) {
        settings.roleCanManageNotices(selectedRoleTab)
    }

    Rsg3DCard(
        glowColor = RsgCyanGlow,
        cornerRadius = 22.dp,
        depthHeight = 4.dp,
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.AdminPanelSettings,
                        contentDescription = "Role Permissions",
                        tint = RsgCyanGlow
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Live Role & Permission Control Matrix",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = RsgTextPrimary
                        )
                        Text(
                            text = "Updates Sidebar, Dashboard & Actions across all phones immediately",
                            style = MaterialTheme.typography.labelSmall,
                            color = RsgGoldPrimary
                        )
                    }
                }

                if (canEditPermissions) {
                    TextButton(onClick = onResetRolePermissions) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = "Reset Defaults",
                            tint = RsgCoralGlow,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset", color = RsgCoralGlow)
                    }
                }
            }

            // Role Selector Tabs
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                listOf(
                    UserRole.MEMBER_ADMIN,
                    UserRole.FINANCE_ADMIN,
                    UserRole.MEMBER,
                    UserRole.SUPER_ADMIN
                ).forEach { r ->
                    val count = settings.roleModules(r).size
                    FilterChip(
                        selected = selectedRoleTab == r,
                        onClick = { selectedRoleTab = r },
                        label = { Text("${r.displayName} ($count)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = r.badgeColor.copy(alpha = 0.25f),
                            selectedLabelColor = r.badgeColor
                        )
                    )
                }
            }

            Surface(
                color = RsgSurfaceElevated,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, selectedRoleTab.badgeColor.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        RoleBadgePill(
                            roleName = selectedRoleTab.displayName,
                            color = selectedRoleTab.badgeColor
                        )
                        Text(
                            text = if (selectedRoleTab == UserRole.SUPER_ADMIN) "Full Unrestricted Access (Locked)"
                            else "Tap chips to grant/revoke modules",
                            style = MaterialTheme.typography.labelSmall,
                            color = RsgTextSecondary
                        )
                    }

                    Text(
                        text = "Permitted App Modules (${currentRoleModules.size}):",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = RsgGoldPrimary
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AppModule.entries.forEach { mod ->
                            val isSuper = selectedRoleTab == UserRole.SUPER_ADMIN
                            val isMandatory = mod == AppModule.HOME || mod == AppModule.PROFILE
                            val isSelected = isSuper || isMandatory || (mod in currentRoleModules)
                            FilterChip(
                                selected = isSelected,
                                enabled = canEditPermissions && !isSuper && !isMandatory,
                                onClick = {
                                    val updatedSet = if (isSelected) {
                                        currentRoleModules - mod
                                    } else {
                                        currentRoleModules + mod
                                    }
                                    onUpdateRolePermissions(
                                        selectedRoleTab,
                                        updatedSet,
                                        currentCanManageMembers,
                                        currentCanManageFinance,
                                        currentCanManageNotices
                                    )
                                },
                                label = { Text(mod.title) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = mod.glowColor.copy(alpha = 0.25f),
                                    selectedLabelColor = RsgTextPrimary
                                )
                            )
                        }
                    }

                    if (selectedRoleTab != UserRole.SUPER_ADMIN) {
                        HorizontalDivider(color = RsgBorderSubtle)
                        Text(
                            text = "Write / Edit Action Permissions for ${selectedRoleTab.displayName}:",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = RsgGoldPrimary
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Add / Edit / Disable Members",
                                style = MaterialTheme.typography.bodySmall,
                                color = RsgTextPrimary
                            )
                            Switch(
                                checked = currentCanManageMembers,
                                enabled = canEditPermissions,
                                onCheckedChange = { enabled ->
                                    val updatedMods = if (enabled) currentRoleModules + AppModule.GROUP else currentRoleModules
                                    onUpdateRolePermissions(
                                        selectedRoleTab,
                                        updatedMods,
                                        enabled,
                                        currentCanManageFinance,
                                        currentCanManageNotices
                                    )
                                }
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Add / Edit Fund, Cash & Expenses",
                                style = MaterialTheme.typography.bodySmall,
                                color = RsgTextPrimary
                            )
                            Switch(
                                checked = currentCanManageFinance,
                                enabled = canEditPermissions,
                                onCheckedChange = { enabled ->
                                    val updatedMods = if (enabled) {
                                        currentRoleModules + AppModule.FUND + AppModule.CASH + AppModule.EXPENSE + AppModule.TRANSACTION + AppModule.REPORTS
                                    } else currentRoleModules
                                    onUpdateRolePermissions(
                                        selectedRoleTab,
                                        updatedMods,
                                        currentCanManageMembers,
                                        enabled,
                                        currentCanManageNotices
                                    )
                                }
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Create / Edit / Delete Official Notices",
                                style = MaterialTheme.typography.bodySmall,
                                color = RsgTextPrimary
                            )
                            Switch(
                                checked = currentCanManageNotices,
                                enabled = canEditPermissions,
                                onCheckedChange = { enabled ->
                                    val updatedMods = if (enabled) currentRoleModules + AppModule.NOTICE else currentRoleModules
                                    onUpdateRolePermissions(
                                        selectedRoleTab,
                                        updatedMods,
                                        currentCanManageMembers,
                                        currentCanManageFinance,
                                        enabled
                                    )
                                }
                            )
                        }
                    }
                }
            }

            // Quick Cloud Broadcast Row
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Rsg3DButton(
                    text = if (uiState.isSyncingCloud) "Syncing..." else "Sync Cloud Now",
                    icon = Icons.Default.CloudSync,
                    accentColor = RsgCyanGlow,
                    testTag = "role_matrix_sync_button",
                    onClick = onSyncCloudNow,
                    modifier = Modifier.weight(1f)
                )
                if (canEditPermissions) {
                    Rsg3DButton(
                        text = "Broadcast to All Phones",
                        icon = Icons.Default.CloudUpload,
                        accentColor = RsgGoldPrimary,
                        testTag = "role_matrix_push_button",
                        onClick = onPushMasterStateToCloud,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

// =========================================================================
// SETTINGS & USER / ACCOUNT MANAGEMENT SCREEN (SUPER ADMIN)
// =========================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: RsgUiState,
    onUpdateCurrency: (String) -> Unit,
    onToggleMarquee: (Boolean) -> Unit,
    onUpdateSecuritySettings: (Boolean, Int, Boolean, Boolean) -> Unit,
    onUpdateRolePermissions: (
        role: UserRole,
        allowedModules: Set<AppModule>,
        canManageMembers: Boolean,
        canManageFinance: Boolean,
        canManageNotices: Boolean
    ) -> Unit = { _, _, _, _, _ -> },
    onResetRolePermissions: () -> Unit = {},
    onUpdateCloudSyncConfig: (Boolean, String) -> Unit = { _, _ -> },
    onSyncCloudNow: () -> Unit = {},
    onPushMasterStateToCloud: () -> Unit = {},
    onImportBackupJson: (String) -> Unit = {},
    onUpdateMember: (
        existing: MemberEntity,
        name: String,
        username: String,
        mobile: String,
        email: String,
        role: UserRole,
        status: String,
        newPlainPassword: String?,
        avatarColorHex: String,
        photoPath: String?,
        customModulesCsv: String,
        canManageMembersOverride: Boolean?,
        canManageFinanceOverride: Boolean?,
        canManageNoticesOverride: Boolean?
    ) -> Unit,
    onToggleMemberStatus: (MemberEntity) -> Unit,
    onFeedback: (String) -> Unit = {},
    onSelectTheme: (RsgAppTheme) -> Unit = {},
    onAdminUpdateUserPasswords: (MemberEntity, String?, String?) -> Unit = { _, _, _ -> },
    isGoogleSignedIn: Boolean = false,
    onConnectGoogleCloud: () -> Unit = {},
    onSignOutGoogle: () -> Unit = {},
    onSetMembershipCloudAdmin: (String, Boolean) -> Unit = { _, _ -> }
) {
    val settings = uiState.settings
    var resetTargetMember by remember { mutableStateOf<MemberEntity?>(null) }
    var newResetPassword by rememberSaveable { mutableStateOf("") }
    var newResetEntryPassword by rememberSaveable { mutableStateOf("") }
    var clearResetEntryPassword by rememberSaveable { mutableStateOf(false) }

    var cloudEnabled by rememberSaveable(settings.cloudSyncEnabled) { mutableStateOf(settings.cloudSyncEnabled) }
    var cloudUrl by rememberSaveable(settings.cloudSyncEndpoint) { mutableStateOf(settings.cloudSyncEndpoint) }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_screen_list")
    ) {
        // 1. Live Multi-Device Cloud Sync Engine Configuration Card
        item {
            Rsg3DCard(
                glowColor = RsgEmeraldGlow,
                cornerRadius = 22.dp,
                depthHeight = 4.5.dp,
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = if (uiState.isSyncingCloud) Icons.Default.CloudSync else Icons.Default.CloudDone,
                                contentDescription = "Cloud Sync",
                                tint = RsgEmeraldGlow
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Multi-Phone Live Cloud Sync",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                    color = RsgTextPrimary
                                )
                                Text(
                                    text = uiState.cloudSyncStatusText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RsgEmeraldGlow
                                )
                            }
                        }

                        Switch(
                            checked = cloudEnabled,
                            onCheckedChange = {
                                cloudEnabled = it
                                onUpdateCloudSyncConfig(it, cloudUrl)
                            }
                        )
                    }

                    Text(
                        text = "Option 1 (No Google Needed): যেকোনো মেম্বার ফোনে কোনো Google Sign-Up ছাড়াই রিয়েল-টাইম সিঙ্ক করতে Shared Firebase RTDB / REST URL দিয়ে Sync চালু করুন। এডমিনরা পরিবর্তন করলেই সবার ফোনে আপডেট হবে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = RsgTextSecondary
                    )

                    OutlinedTextField(
                        value = cloudUrl,
                        onValueChange = { cloudUrl = it },
                        label = { Text("Shared Firebase RTDB / REST Endpoint URL") },
                        placeholder = { Text("https://your-project-default-rtdb.firebaseio.com/rsg_state.json") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_cloud_url_input")
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Rsg3DButton(
                            text = "Save Sync Config",
                            icon = Icons.Default.Save,
                            accentColor = RsgEmeraldGlow,
                            testTag = "save_cloud_config_button",
                            onClick = {
                                onUpdateCloudSyncConfig(cloudEnabled, cloudUrl)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        Rsg3DButton(
                            text = "Broadcast Master Data",
                            icon = Icons.Default.CloudUpload,
                            accentColor = RsgGoldPrimary,
                            testTag = "broadcast_master_cloud_button",
                            onClick = onPushMasterStateToCloud,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    HorizontalDivider(color = RsgBorderSubtle)

                    // Option 2: Optional Google Cloud Sync (Firestore)
                    val cloudStatus = uiState.cloudSyncStatus
                    Surface(
                        color = RsgSurfaceElevated.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isGoogleSignedIn && cloudStatus.isConnected) RsgEmeraldGlow.copy(alpha = 0.5f) else RsgBorderSubtle
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Option 2: Optional Google Cloud Sync (Firestore)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = RsgTextMuted
                                    )
                                    Text(
                                        text = if (isGoogleSignedIn) {
                                            cloudStatus.userEmail.ifBlank { "Google Account Connected" }
                                        } else {
                                            "Not Connected (Member ID Login Only)"
                                        },
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                        color = RsgTextPrimary
                                    )
                                }
                                if (isGoogleSignedIn) {
                                    RoleBadgePill(
                                        roleName = if (cloudStatus.isCloudAdmin) "Cloud Admin" else "Cloud Member",
                                        color = if (cloudStatus.isCloudAdmin) RsgGoldPrimary else RsgCyanGlow
                                    )
                                }
                            }

                            if (isGoogleSignedIn && !cloudStatus.lastError.isNullOrBlank()) {
                                Text(
                                    text = "Cloud Notice: ${cloudStatus.lastError}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RsgCoralGlow
                                )
                            }

                            if (isGoogleSignedIn) {
                                OutlinedButton(
                                    onClick = onSignOutGoogle,
                                    border = BorderStroke(1.dp, RsgRoseGlow.copy(alpha = 0.6f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("sign_out_google_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Logout,
                                        contentDescription = "Sign Out Google",
                                        tint = RsgRoseGlow,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Switch / Sign Out Google Account",
                                        color = RsgRoseGlow
                                    )
                                }
                            } else {
                                Rsg3DButton(
                                    text = "Connect Google Cloud Sync (Optional)",
                                    icon = Icons.Default.CloudSync,
                                    accentColor = RsgCyanGlow,
                                    testTag = "connect_google_cloud_button",
                                    onClick = onConnectGoogleCloud,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    // Connected Google Devices / Cloud Admin Access Control (Super Admin only)
                    if (cloudStatus.memberships.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Connected Google Devices (${cloudStatus.memberships.size})",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = RsgGoldPrimary
                            )
                            Text(
                                text = "অন্যান্য এডমিনদের ফোনে Cloud Admin অনুমতি দিলে তাদের পরিবর্তনও সব মেম্বারের ফোনে সাথে সাথে সিঙ্ক হবে।",
                                style = MaterialTheme.typography.labelSmall,
                                color = RsgTextSecondary
                            )
                            cloudStatus.memberships.forEach { deviceMem ->
                                val linkedMember = uiState.members.firstOrNull {
                                    it.memberId.equals(deviceMem.linkedMemberId, ignoreCase = true)
                                }
                                val isAdminRole = deviceMem.role == "ADMIN"
                                val isSelfBootstrapped = deviceMem.email.equals(cloudStatus.userEmail, ignoreCase = true)
                                Surface(
                                    color = RsgSurfaceCard.copy(alpha = 0.8f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, RsgBorderSubtle),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = deviceMem.displayName.ifBlank { deviceMem.email.ifBlank { "Member Device" } },
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                                color = RsgTextPrimary
                                            )
                                            Text(
                                                text = buildString {
                                                    if (deviceMem.email.isNotBlank()) append(deviceMem.email)
                                                    if (deviceMem.linkedMemberId.isNotBlank()) {
                                                        if (isNotEmpty()) append(" • ")
                                                        append(deviceMem.linkedMemberId)
                                                        if (linkedMember != null) {
                                                            append(" (${linkedMember.userRole.displayName})")
                                                        }
                                                    }
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = RsgTextMuted
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = if (isAdminRole) "Admin" else "Member",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isAdminRole) RsgGoldPrimary else RsgTextMuted
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Switch(
                                                checked = isAdminRole,
                                                enabled = !isSelfBootstrapped && deviceMem.userId.isNotBlank(),
                                                onCheckedChange = { makeAdmin ->
                                                    onSetMembershipCloudAdmin(deviceMem.userId, makeAdmin)
                                                }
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

        // 2. Live Role-Based Permission Matrix Editor
        item {
            RolePermissionEditorCard(
                uiState = uiState,
                onUpdateRolePermissions = onUpdateRolePermissions,
                onResetRolePermissions = onResetRolePermissions,
                onSyncCloudNow = onSyncCloudNow,
                onPushMasterStateToCloud = onPushMasterStateToCloud
            )
        }

        // 3. System & Display Preferences Card
        item {
            Rsg3DCard(
                glowColor = RsgTealGlow,
                cornerRadius = 22.dp,
                depthHeight = 4.dp,
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "System Settings",
                            tint = RsgTealGlow
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "RSG System & Display Configuration",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = RsgTextPrimary
                        )
                    }

                    Text(
                        text = "Primary Currency Symbol:",
                        style = MaterialTheme.typography.labelMedium,
                        color = RsgTextSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("৳", "$", "€", "₹", "£").forEach { sym ->
                            FilterChip(
                                selected = settings.currencySymbol == sym,
                                onClick = { onUpdateCurrency(sym) },
                                label = { Text(sym, fontWeight = FontWeight.Bold) }
                            )
                        }
                    }

                    HorizontalDivider(color = RsgBorderSubtle)

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Latest Notice Smooth Marquee", style = MaterialTheme.typography.titleSmall, color = RsgTextPrimary)
                            Text("Scroll latest notice text across dashboard", style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
                        }
                        Switch(
                            checked = settings.noticeMarqueeEnabled,
                            onCheckedChange = onToggleMarquee
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("3D Neon High-Glow Mode", style = MaterialTheme.typography.titleSmall, color = RsgTextPrimary)
                            Text("Enhanced 3D borders and gold highlights", style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
                        }
                        Switch(
                            checked = settings.highGlowMode,
                            onCheckedChange = {
                                onUpdateSecuritySettings(
                                    settings.loginProtectionEnabled,
                                    settings.maxLoginAttempts,
                                    settings.sessionLockEnabled,
                                    it
                                )
                            }
                        )
                    }
                }
            }
        }

        // App Theme Personalization Section in Settings
        item {
            RsgThemeSelectionCard(
                currentTheme = uiState.selectedTheme,
                onSelectTheme = onSelectTheme
            )
        }

        // 4. Super Admin User & Account Role Management Section
        item {
            Rsg3DCard(
                glowColor = RsgGoldPrimary,
                cornerRadius = 22.dp,
                depthHeight = 4.dp,
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = "User Account Control",
                            tint = RsgGoldPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "User & Account Role Management",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = RsgTextPrimary
                            )
                            Text(
                                text = "Assign Roles, Reset Credentials & Control Account Access",
                                style = MaterialTheme.typography.bodySmall,
                                color = RsgGoldPrimary
                            )
                        }
                    }
                }
            }
        }

        items(uiState.members, key = { "acct_${it.id}" }) { member ->
            Rsg3DCard(
                glowColor = member.userRole.badgeColor,
                cornerRadius = 18.dp,
                depthHeight = 3.5.dp,
                contentPadding = PaddingValues(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            RsgAvatar(
                                name = member.name,
                                avatarColorHex = member.avatarColorHex,
                                photoPath = member.photoPath,
                                size = 44.dp,
                                borderColor = member.userRole.badgeColor
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = member.name,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = RsgTextPrimary
                                )
                                Text(
                                    text = "${member.memberId} • @${member.username} • Login Pwd: ${member.assignedPasswordPlain.ifBlank { "Custom" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RsgGoldPrimary
                                )
                                Text(
                                    text = "App Entry Pwd: ${member.appEntryPassword.ifBlank { "Not Set" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (member.appEntryPassword.isNotBlank()) RsgCyanGlow else RsgTextMuted
                                )
                            }
                        }

                        RoleBadgePill(
                            roleName = member.userRole.displayName,
                            color = member.userRole.badgeColor
                        )
                    }

                    // Role Assignment Chips
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        UserRole.entries.forEach { r ->
                            FilterChip(
                                selected = member.userRole == r,
                                onClick = {
                                    if (member.userRole != r) {
                                        onUpdateMember(
                                            member,
                                            member.name,
                                            member.username,
                                            member.mobile,
                                            member.email,
                                            r,
                                            member.status,
                                            null,
                                            member.avatarColorHex,
                                            member.photoPath,
                                            member.customModulesCsv,
                                            member.canManageMembersOverride,
                                            member.canManageFinanceOverride,
                                            member.canManageNoticesOverride
                                        )
                                    }
                                },
                                label = { Text(r.displayName) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = r.badgeColor.copy(alpha = 0.25f),
                                    selectedLabelColor = r.badgeColor
                                )
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        TextButton(
                            onClick = {
                                resetTargetMember = member
                                newResetPassword = ""
                                newResetEntryPassword = member.appEntryPassword
                                clearResetEntryPassword = false
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Key,
                                contentDescription = "Manage Passwords",
                                tint = RsgCyanGlow,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Manage Passwords", color = RsgCyanGlow)
                        }

                        if (member.userRole != UserRole.SUPER_ADMIN) {
                            TextButton(onClick = { onToggleMemberStatus(member) }) {
                                Icon(
                                    imageVector = if (member.isActive) Icons.Default.Block else Icons.Default.CheckCircle,
                                    contentDescription = "Toggle Status",
                                    tint = if (member.isActive) RsgRoseGlow else RsgEmeraldGlow,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (member.isActive) "Disable Login" else "Enable Login",
                                    color = if (member.isActive) RsgRoseGlow else RsgEmeraldGlow
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Phone Download & APK Installer System Card inside Settings
        item {
            PhoneDownloadCenterCard(
                uiState = uiState,
                onFeedback = onFeedback,
                onImportBackupJson = onImportBackupJson,
                onSyncCloudNow = onSyncCloudNow
            )
        }

        item { Spacer(modifier = Modifier.height(20.dp)) }
    }

    resetTargetMember?.let { target ->
        AlertDialog(
            onDismissRequest = { resetTargetMember = null },
            containerColor = RsgSurfaceCard,
            titleContentColor = RsgTextPrimary,
            title = { Text("Manage Passwords for ${target.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "${target.memberId} (@${target.username}) • Login: ${target.assignedPasswordPlain.ifBlank { "Custom" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = RsgTextSecondary
                    )
                    OutlinedTextField(
                        value = newResetPassword,
                        onValueChange = { newResetPassword = it },
                        label = { Text("New Login Password (blank = keep current)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newResetEntryPassword,
                        onValueChange = {
                            newResetEntryPassword = it
                            if (it.isNotBlank()) clearResetEntryPassword = false
                        },
                        enabled = !clearResetEntryPassword,
                        label = { Text("App Entry Password (অ্যাপে ঢোকার পাসওয়ার্ড)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = clearResetEntryPassword,
                            onCheckedChange = {
                                clearResetEntryPassword = it
                                if (it) newResetEntryPassword = ""
                            }
                        )
                        Text(
                            text = "Remove App Entry Password",
                            style = MaterialTheme.typography.bodySmall,
                            color = RsgRoseGlow
                        )
                    }
                }
            },
            confirmButton = {
                Rsg3DButton(
                    text = "Save Passwords",
                    accentColor = RsgGoldPrimary,
                    enabled = newResetPassword.isNotBlank() || newResetEntryPassword.isNotBlank() || clearResetEntryPassword,
                    onClick = {
                        val loginPwd = newResetPassword.trim().takeIf { it.isNotBlank() }
                        val entryPwd = if (clearResetEntryPassword) "" else newResetEntryPassword.trim().takeIf { it.isNotBlank() }
                        onAdminUpdateUserPasswords(target, loginPwd, entryPwd)
                        resetTargetMember = null
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { resetTargetMember = null }) {
                    Text("Cancel", color = RsgTextSecondary)
                }
            }
        )
    }
}
