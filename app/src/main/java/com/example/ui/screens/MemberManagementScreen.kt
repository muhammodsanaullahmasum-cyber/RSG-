package com.example.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppModule
import com.example.data.MemberEntity
import com.example.data.SecurityUtils
import com.example.data.UserRole
import com.example.ui.components.RoleBadgePill
import com.example.ui.components.Rsg3DButton
import com.example.ui.components.Rsg3DCard
import com.example.ui.components.RsgAvatar
import com.example.ui.components.parseHexColor
import com.example.ui.theme.RsgBorderSubtle
import com.example.ui.theme.RsgCyanGlow
import com.example.ui.theme.RsgEmeraldGlow
import com.example.ui.theme.RsgGoldPrimary
import com.example.ui.theme.RsgRoseGlow
import com.example.ui.theme.RsgSurfaceCard
import com.example.ui.theme.RsgSurfaceElevated
import com.example.ui.theme.RsgTextMuted
import com.example.ui.theme.RsgTextPrimary
import com.example.ui.theme.RsgTextSecondary
import androidx.compose.runtime.rememberCoroutineScope
import com.example.data.RsgAvatarCodec
import com.example.viewmodel.RsgUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

val AvatarPalette = listOf(
    "#FFD54F",
    "#00E5FF",
    "#00E676",
    "#FF7043",
    "#B388FF",
    "#FF5252",
    "#26C6DA",
    "#7C4DFF"
)

fun copyUriToInternalStorage(context: Context, uri: Uri): String? {
    return RsgAvatarCodec.encodeUriToAvatarDataUri(context, uri)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MemberManagementScreen(
    uiState: RsgUiState,
    onAddMember: (
        memberId: String,
        name: String,
        username: String,
        mobile: String,
        email: String,
        role: UserRole,
        status: String,
        plainPassword: String,
        avatarColorHex: String,
        photoPath: String?,
        customModulesCsv: String,
        canManageMembersOverride: Boolean?,
        canManageFinanceOverride: Boolean?,
        canManageNoticesOverride: Boolean?
    ) -> Unit,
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
    onToggleStatus: (MemberEntity) -> Unit,
    onDeleteMember: (MemberEntity) -> Unit
) {
    val currentUser = uiState.currentUser ?: return
    val canManage = uiState.canManageMembers
    val currency = uiState.settings.currencySymbol

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var roleFilter by rememberSaveable { mutableStateOf("ALL") }
    var statusFilter by rememberSaveable { mutableStateOf("ALL") }

    var showAddOrEditDialog by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<MemberEntity?>(null) }
    var viewingMember by remember { mutableStateOf<MemberEntity?>(null) }
    var deletingMember by remember { mutableStateOf<MemberEntity?>(null) }

    val filteredMembers = remember(uiState.members, searchQuery, roleFilter, statusFilter) {
        uiState.members.filter { m ->
            val matchesRole = roleFilter == "ALL" || m.role == roleFilter
            val matchesStatus = statusFilter == "ALL" || m.status.equals(statusFilter, ignoreCase = true)
            val matchesQuery = searchQuery.isBlank() ||
                    m.name.contains(searchQuery, ignoreCase = true) ||
                    m.memberId.contains(searchQuery, ignoreCase = true) ||
                    m.mobile.contains(searchQuery, ignoreCase = true) ||
                    m.email.contains(searchQuery, ignoreCase = true) ||
                    m.username.contains(searchQuery, ignoreCase = true)
            matchesRole && matchesStatus && matchesQuery
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("member_management_list")
    ) {
        // Header Summary & Action Bar
        item {
            Rsg3DCard(
                glowColor = RsgCyanGlow,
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
                                    .background(RsgCyanGlow.copy(alpha = 0.2f))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Groups,
                                    contentDescription = "Members",
                                    tint = RsgCyanGlow,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = if (canManage) "Member & Permission Management" else "Group Member Directory",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = RsgTextPrimary
                                )
                                Text(
                                    text = "${uiState.members.size} Total • ${uiState.activeMemberCount} Active • ${uiState.members.size - uiState.activeMemberCount} Disabled",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = RsgCyanGlow
                                )
                            }
                        }

                        if (canManage) {
                            Rsg3DButton(
                                text = "Add Member",
                                icon = Icons.Default.PersonAdd,
                                accentColor = RsgGoldPrimary,
                                testTag = "add_member_button",
                                onClick = {
                                    editingMember = null
                                    showAddOrEditDialog = true
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Search Field
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search by Name, Member ID, Mobile, Email...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search Members",
                                tint = RsgCyanGlow
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = RsgCyanGlow,
                            unfocusedBorderColor = RsgBorderSubtle,
                            focusedContainerColor = RsgSurfaceElevated.copy(alpha = 0.6f),
                            unfocusedContainerColor = RsgSurfaceElevated.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("member_search_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Filter Chips
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        val roles = listOf(
                            "ALL" to "All Roles",
                            UserRole.SUPER_ADMIN.name to "Super Admin",
                            UserRole.MEMBER_ADMIN.name to "Member Admin",
                            UserRole.FINANCE_ADMIN.name to "Finance Admin",
                            UserRole.MEMBER.name to "Member"
                        )
                        roles.forEach { (key, label) ->
                            FilterChip(
                                selected = roleFilter == key,
                                onClick = { roleFilter = key },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = RsgCyanGlow.copy(alpha = 0.25f),
                                    selectedLabelColor = RsgCyanGlow
                                )
                            )
                        }
                        FilterChip(
                            selected = statusFilter == "ACTIVE",
                            onClick = { statusFilter = if (statusFilter == "ACTIVE") "ALL" else "ACTIVE" },
                            label = { Text("Active Only") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RsgEmeraldGlow.copy(alpha = 0.25f),
                                selectedLabelColor = RsgEmeraldGlow
                            )
                        )
                        FilterChip(
                            selected = statusFilter == "DISABLED",
                            onClick = { statusFilter = if (statusFilter == "DISABLED") "ALL" else "DISABLED" },
                            label = { Text("Disabled") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RsgRoseGlow.copy(alpha = 0.25f),
                                selectedLabelColor = RsgRoseGlow
                            )
                        )
                    }
                }
            }
        }

        // Member Cards List
        items(filteredMembers, key = { it.id }) { member ->
            val memberContribution = remember(uiState.memberContributions, member.memberId) {
                uiState.memberContributions.find { it.member.memberId == member.memberId }?.totalAmount ?: 0.0
            }
            val effectiveModules = remember(member, uiState.settings) {
                member.effectiveAllowedModules(uiState.settings)
            }
            val hasCustomOverrides = member.customModulesCsv.isNotBlank() ||
                    member.canManageMembersOverride != null ||
                    member.canManageFinanceOverride != null ||
                    member.canManageNoticesOverride != null

            Rsg3DCard(
                glowColor = if (member.isActive) member.userRole.badgeColor else RsgRoseGlow,
                cornerRadius = 18.dp,
                depthHeight = 3.5.dp,
                contentPadding = PaddingValues(14.dp),
                onClick = { viewingMember = member },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("member_card_${member.memberId}")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        RsgAvatar(
                            name = member.name,
                            avatarColorHex = member.avatarColorHex,
                            photoPath = member.photoPath,
                            size = 52.dp,
                            borderColor = if (member.isActive) member.userRole.badgeColor else RsgRoseGlow
                        )

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = member.name,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = RsgTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Surface(
                                    color = if (member.isActive) RsgEmeraldGlow.copy(alpha = 0.16f) else RsgRoseGlow.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = member.status,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (member.isActive) RsgEmeraldGlow else RsgRoseGlow,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(2.dp))

                            Text(
                                text = "ID: ${member.memberId}  •  User: @${member.username}",
                                style = MaterialTheme.typography.labelMedium,
                                color = RsgGoldPrimary
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RoleBadgePill(
                                    roleName = member.userRole.displayName,
                                    color = member.userRole.badgeColor
                                )
                                Text(
                                    text = "${effectiveModules.size} Modules",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = RsgCyanGlow
                                )
                                if (hasCustomOverrides) {
                                    Surface(
                                        color = RsgGoldPrimary.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.dp, RsgGoldPrimary.copy(alpha = 0.5f))
                                    ) {
                                        Text(
                                            text = "Custom Perms",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = RsgGoldPrimary,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = RsgBorderSubtle)
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Phone,
                                    contentDescription = "Mobile",
                                    tint = RsgCyanGlow,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${member.mobile}  •  Fund: ${SecurityUtils.formatCurrency(memberContribution, currency)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = RsgTextSecondary
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Email,
                                    contentDescription = "Email",
                                    tint = RsgGoldPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = member.email,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = RsgTextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (canManage) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(
                                    onClick = { viewingMember = member },
                                    modifier = Modifier.testTag("view_member_${member.memberId}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Visibility,
                                        contentDescription = "View Member",
                                        tint = RsgCyanGlow
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        editingMember = member
                                        showAddOrEditDialog = true
                                    },
                                    modifier = Modifier.testTag("edit_member_${member.memberId}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Edit Member & Permissions",
                                        tint = RsgGoldPrimary
                                    )
                                }
                                IconButton(
                                    onClick = { onToggleStatus(member) },
                                    enabled = member.userRole != UserRole.SUPER_ADMIN,
                                    modifier = Modifier.testTag("toggle_member_${member.memberId}")
                                ) {
                                    Icon(
                                        imageVector = if (member.isActive) Icons.Default.Block else Icons.Default.CheckCircle,
                                        contentDescription = if (member.isActive) "Disable Member" else "Enable Member",
                                        tint = if (member.isActive) RsgRoseGlow else RsgEmeraldGlow
                                    )
                                }
                                if (currentUser.userRole == UserRole.SUPER_ADMIN || member.userRole == UserRole.MEMBER) {
                                    IconButton(
                                        onClick = { deletingMember = member },
                                        enabled = member.userRole != UserRole.SUPER_ADMIN,
                                        modifier = Modifier.testTag("delete_member_${member.memberId}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Delete Member",
                                            tint = RsgRoseGlow
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(20.dp)) }
    }

    // View Member Detail Modal
    viewingMember?.let { member ->
        val latestMember = uiState.members.find { it.id == member.id } ?: member
        val memberContribution = uiState.memberContributions.find { it.member.memberId == latestMember.memberId }
        val effectiveModules = latestMember.effectiveAllowedModules(uiState.settings)
        val effManageMembers = latestMember.effectiveCanManageMembers(uiState.settings)
        val effManageFinance = latestMember.effectiveCanManageFinance(uiState.settings)
        val effManageNotices = latestMember.effectiveCanManageNotices(uiState.settings)

        AlertDialog(
            onDismissRequest = { viewingMember = null },
            containerColor = RsgSurfaceCard,
            titleContentColor = RsgTextPrimary,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RsgAvatar(
                        name = latestMember.name,
                        avatarColorHex = latestMember.avatarColorHex,
                        photoPath = latestMember.photoPath,
                        size = 46.dp,
                        borderColor = latestMember.userRole.badgeColor
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = latestMember.name,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold)
                        )
                        RoleBadgePill(
                            roleName = latestMember.userRole.displayName,
                            color = latestMember.userRole.badgeColor
                        )
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DetailItem("Member ID", latestMember.memberId)
                    DetailItem("Username", "@${latestMember.username}")
                    if (canManage && latestMember.assignedPasswordPlain.isNotBlank()) {
                        DetailItem("Assigned Login Password", latestMember.assignedPasswordPlain)
                    }
                    if (currentUser.userRole == UserRole.SUPER_ADMIN) {
                        DetailItem(
                            "App Entry Lock Password",
                            latestMember.appEntryPassword.ifBlank { "Not Set" }
                        )
                    }
                    DetailItem("Account Status", latestMember.status)
                    DetailItem("Mobile Number", latestMember.mobile)
                    DetailItem("Email Address", latestMember.email)
                    DetailItem("Joined Date", latestMember.joinDate)
                    DetailItem(
                        "Total Fund Contribution",
                        "${SecurityUtils.formatCurrency(memberContribution?.totalAmount ?: 0.0, currency)} (${memberContribution?.contributionCount ?: 0} payments)"
                    )
                    DetailItem(
                        "Permitted Modules (${effectiveModules.size})",
                        effectiveModules.joinToString(", ") { it.title }
                    )
                    val writePerms = buildList {
                        if (effManageMembers) add("Manage Members")
                        if (effManageFinance) add("Manage Fund/Cash/Expense")
                        if (effManageNotices) add("Manage Notices")
                    }
                    DetailItem(
                        "Action Permissions",
                        if (writePerms.isEmpty()) "View Only" else writePerms.joinToString(" • ")
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (canManage) {
                        TextButton(
                            onClick = {
                                val target = latestMember
                                viewingMember = null
                                editingMember = target
                                showAddOrEditDialog = true
                            }
                        ) {
                            Text("Edit & Permissions", color = RsgCyanGlow, fontWeight = FontWeight.Bold)
                        }
                    }
                    TextButton(onClick = { viewingMember = null }) {
                        Text("Close", color = RsgGoldPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        )
    }

    // Delete Member Confirmation Modal
    deletingMember?.let { member ->
        AlertDialog(
            onDismissRequest = { deletingMember = null },
            containerColor = RsgSurfaceCard,
            titleContentColor = RsgTextPrimary,
            title = { Text("Delete Member Account?") },
            text = {
                Text(
                    "Are you sure you want to permanently remove ${member.name} (${member.memberId})? Their historical financial transactions will remain preserved for audit integrity.",
                    color = RsgTextSecondary
                )
            },
            confirmButton = {
                Rsg3DButton(
                    text = "Confirm Delete",
                    accentColor = RsgRoseGlow,
                    textColor = Color.White,
                    testTag = "confirm_delete_member_button",
                    onClick = {
                        onDeleteMember(member)
                        deletingMember = null
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { deletingMember = null }) {
                    Text("Cancel", color = RsgTextSecondary)
                }
            }
        )
    }

    // Add / Edit Member Modal (with Role & Per-Member Permission Customization)
    if (showAddOrEditDialog) {
        val nextAutoId = remember(uiState.members) {
            val maxNum = uiState.members.mapNotNull { m ->
                m.memberId.removePrefix("RSG-").toIntOrNull()
            }.maxOrNull() ?: 0
            "RSG-%03d".format((maxNum + 1).coerceAtLeast(1))
        }
        MemberFormDialog(
            existing = editingMember,
            suggestedMemberId = nextAutoId,
            canAssignAdminRoles = currentUser.userRole == UserRole.SUPER_ADMIN || uiState.canManageMembers,
            uiState = uiState,
            onDismiss = { showAddOrEditDialog = false },
            onSaveNew = { id, name, username, mobile, email, role, status, pwd, hex, photo, customMods, ovMem, ovFin, ovNot ->
                onAddMember(id, name, username, mobile, email, role, status, pwd, hex, photo, customMods, ovMem, ovFin, ovNot)
                showAddOrEditDialog = false
            },
            onSaveUpdate = { existing, name, username, mobile, email, role, status, newPwd, hex, photo, customMods, ovMem, ovFin, ovNot ->
                onUpdateMember(existing, name, username, mobile, email, role, status, newPwd, hex, photo, customMods, ovMem, ovFin, ovNot)
                showAddOrEditDialog = false
            }
        )
    }
}

@Composable
private fun DetailItem(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = RsgTextPrimary
        )
        HorizontalDivider(
            color = RsgBorderSubtle.copy(alpha = 0.5f),
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MemberFormDialog(
    existing: MemberEntity?,
    suggestedMemberId: String,
    canAssignAdminRoles: Boolean,
    uiState: RsgUiState,
    onDismiss: () -> Unit,
    onSaveNew: (
        memberId: String,
        name: String,
        username: String,
        mobile: String,
        email: String,
        role: UserRole,
        status: String,
        plainPassword: String,
        avatarColorHex: String,
        photoPath: String?,
        customModulesCsv: String,
        canManageMembersOverride: Boolean?,
        canManageFinanceOverride: Boolean?,
        canManageNoticesOverride: Boolean?
    ) -> Unit,
    onSaveUpdate: (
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
    ) -> Unit
) {
    val context = LocalContext.current
    val formKey = existing?.memberId
    var memberId by rememberSaveable(formKey) { mutableStateOf(existing?.memberId ?: suggestedMemberId) }
    var name by rememberSaveable(formKey) { mutableStateOf(existing?.name ?: "") }
    var username by rememberSaveable(formKey) { mutableStateOf(existing?.username ?: "") }
    var mobile by rememberSaveable(formKey) { mutableStateOf(existing?.mobile ?: "") }
    var email by rememberSaveable(formKey) { mutableStateOf(existing?.email ?: "") }
    var selectedRole by rememberSaveable(formKey) {
        mutableStateOf(existing?.userRole ?: UserRole.MEMBER)
    }
    var status by rememberSaveable(formKey) { mutableStateOf(existing?.status ?: "ACTIVE") }
    var password by rememberSaveable(formKey) { mutableStateOf("") }
    var showPassword by rememberSaveable(formKey) { mutableStateOf(false) }
    var avatarColorHex by rememberSaveable(formKey) {
        mutableStateOf(existing?.avatarColorHex ?: AvatarPalette.first())
    }
    var photoPath by rememberSaveable(formKey) { mutableStateOf(existing?.photoPath) }

    // Custom per-member permissions state
    var useCustomPermissions by rememberSaveable(formKey) {
        mutableStateOf(
            existing != null && (
                existing.customModulesCsv.isNotBlank() ||
                    existing.canManageMembersOverride != null ||
                    existing.canManageFinanceOverride != null ||
                    existing.canManageNoticesOverride != null
                )
        )
    }
    val roleDefaultModules = remember(selectedRole, uiState.settings) {
        uiState.settings.roleModules(selectedRole)
    }
    var selectedCustomModules by remember(formKey) {
        val initialSet = if (existing != null && existing.customModulesCsv.isNotBlank()) {
            existing.customModulesCsv.split(",")
                .mapNotNull { token -> AppModule.entries.find { it.name == token.trim() } }
                .toSet()
        } else {
            roleDefaultModules
        }
        mutableStateOf(initialSet)
    }
    var manageMembersAllowed by rememberSaveable(formKey) {
        mutableStateOf(
            existing?.effectiveCanManageMembers(uiState.settings)
                ?: uiState.settings.roleCanManageMembers(selectedRole)
        )
    }
    var manageFinanceAllowed by rememberSaveable(formKey) {
        mutableStateOf(
            existing?.effectiveCanManageFinance(uiState.settings)
                ?: uiState.settings.roleCanManageFinance(selectedRole)
        )
    }
    var manageNoticesAllowed by rememberSaveable(formKey) {
        mutableStateOf(
            existing?.effectiveCanManageNotices(uiState.settings)
                ?: uiState.settings.roleCanManageNotices(selectedRole)
        )
    }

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
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = RsgSurfaceCard,
        titleContentColor = RsgTextPrimary,
        title = {
            Text(
                text = if (existing == null) "Add New RSG Member" else "Edit Member & Permissions",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold)
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Profile Photo & Avatar Color Picker
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    RsgAvatar(
                        name = if (name.isBlank()) "RSG" else name,
                        avatarColorHex = avatarColorHex,
                        photoPath = photoPath,
                        size = 58.dp,
                        borderColor = parseHexColor(avatarColorHex)
                    )

                    Column(modifier = Modifier.weight(1f)) {
                        TextButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhotoCamera,
                                contentDescription = "Pick Photo",
                                tint = RsgCyanGlow,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Choose Profile Photo", color = RsgCyanGlow)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AvatarPalette.forEach { hex ->
                                val c = parseHexColor(hex)
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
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
                    }
                }

                OutlinedTextField(
                    value = memberId,
                    onValueChange = { if (existing == null) memberId = it },
                    enabled = existing == null,
                    label = { Text("Member ID (e.g., RSG-008)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("member_form_id_input")
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (existing == null && username.isBlank()) {
                            username = it.lowercase().replace(" ", "")
                        }
                    },
                    label = { Text("Full Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("member_form_name_input")
                )

                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Login Username *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("member_form_username_input")
                )

                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it },
                    label = { Text("Mobile Number *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("member_form_mobile_input")
                )

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email Address") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("member_form_email_input")
                )

                // Role Selector
                Text(
                    text = "Assign Role:",
                    style = MaterialTheme.typography.labelMedium,
                    color = RsgGoldPrimary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val availableRoles = if (canAssignAdminRoles) {
                        listOf(UserRole.MEMBER, UserRole.MEMBER_ADMIN, UserRole.FINANCE_ADMIN, UserRole.SUPER_ADMIN)
                    } else {
                        listOf(UserRole.MEMBER)
                    }
                    availableRoles.forEach { r ->
                        FilterChip(
                            selected = selectedRole == r,
                            onClick = {
                                selectedRole = r
                                if (!useCustomPermissions) {
                                    selectedCustomModules = uiState.settings.roleModules(r)
                                    manageMembersAllowed = uiState.settings.roleCanManageMembers(r)
                                    manageFinanceAllowed = uiState.settings.roleCanManageFinance(r)
                                    manageNoticesAllowed = uiState.settings.roleCanManageNotices(r)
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

                // Custom Permission Override Section
                Surface(
                    color = RsgSurfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, RsgGoldPrimary.copy(alpha = 0.45f)),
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
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    imageVector = Icons.Default.AdminPanelSettings,
                                    contentDescription = "Custom Permissions",
                                    tint = RsgGoldPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column {
                                    Text(
                                        text = "Custom Permission Overrides",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = RsgTextPrimary
                                    )
                                    Text(
                                        text = if (useCustomPermissions) "Custom modules & actions active" else "Following ${selectedRole.displayName} role permissions",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = RsgCyanGlow
                                    )
                                }
                            }
                            Switch(
                                checked = useCustomPermissions,
                                onCheckedChange = { enabled ->
                                    useCustomPermissions = enabled
                                    if (enabled && selectedCustomModules.isEmpty()) {
                                        selectedCustomModules = uiState.settings.roleModules(selectedRole)
                                    }
                                }
                            )
                        }

                        if (useCustomPermissions) {
                            HorizontalDivider(color = RsgBorderSubtle)
                            Text(
                                text = "Permitted Sidebar & Dashboard Modules:",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = RsgGoldPrimary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                AppModule.entries.forEach { mod ->
                                    val isMandatory = mod == AppModule.HOME || mod == AppModule.PROFILE
                                    val isSelected = isMandatory || mod in selectedCustomModules
                                    FilterChip(
                                        selected = isSelected,
                                        enabled = !isMandatory,
                                        onClick = {
                                            selectedCustomModules = if (isSelected) {
                                                selectedCustomModules - mod
                                            } else {
                                                selectedCustomModules + mod
                                            }
                                        },
                                        label = { Text(mod.title) }
                                    )
                                }
                            }

                            Text(
                                text = "Write / Edit Authority:",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = RsgGoldPrimary
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = manageMembersAllowed,
                                    onCheckedChange = { manageMembersAllowed = it }
                                )
                                Text("Can Add/Edit Members", style = MaterialTheme.typography.bodySmall, color = RsgTextPrimary)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = manageFinanceAllowed,
                                    onCheckedChange = { manageFinanceAllowed = it }
                                )
                                Text("Can Add/Edit Fund, Cash & Expenses", style = MaterialTheme.typography.bodySmall, color = RsgTextPrimary)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = manageNoticesAllowed,
                                    onCheckedChange = { manageNoticesAllowed = it }
                                )
                                Text("Can Publish/Edit Notices", style = MaterialTheme.typography.bodySmall, color = RsgTextPrimary)
                            }
                        }
                    }
                }

                // Account Status
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Status:",
                        style = MaterialTheme.typography.labelMedium,
                        color = RsgGoldPrimary
                    )
                    FilterChip(
                        selected = status == "ACTIVE",
                        onClick = { status = "ACTIVE" },
                        label = { Text("ACTIVE") }
                    )
                    FilterChip(
                        selected = status == "DISABLED",
                        onClick = { status = "DISABLED" },
                        label = { Text("DISABLED") }
                    )
                }

                // Login Credentials Password
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = {
                        Text(
                            if (existing == null) "Login Password * (default: rsg123)"
                            else "New Password (leave blank to keep ${existing.assignedPasswordPlain.ifBlank { "current" }})"
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = "Password",
                            tint = RsgGoldPrimary
                        )
                    },
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Show/Hide Password"
                            )
                        }
                    },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("member_form_password_input")
                )
            }
        },
        confirmButton = {
            Rsg3DButton(
                text = if (existing == null) "Create Member" else "Save Changes",
                accentColor = RsgGoldPrimary,
                testTag = "member_form_save_button",
                enabled = name.isNotBlank() && username.isNotBlank(),
                onClick = {
                    val customModsCsv = if (useCustomPermissions) {
                        (selectedCustomModules + AppModule.HOME + AppModule.PROFILE)
                            .joinToString(",") { it.name }
                    } else ""
                    val ovMem: Boolean? = if (useCustomPermissions) manageMembersAllowed else null
                    val ovFin: Boolean? = if (useCustomPermissions) manageFinanceAllowed else null
                    val ovNot: Boolean? = if (useCustomPermissions) manageNoticesAllowed else null

                    if (existing == null) {
                        onSaveNew(
                            memberId,
                            name,
                            username,
                            mobile,
                            email,
                            selectedRole,
                            status,
                            password.ifBlank { "rsg123" },
                            avatarColorHex,
                            photoPath,
                            customModsCsv,
                            ovMem,
                            ovFin,
                            ovNot
                        )
                    } else {
                        onSaveUpdate(
                            existing,
                            name,
                            username,
                            mobile,
                            email,
                            selectedRole,
                            status,
                            password.takeIf { it.isNotBlank() },
                            avatarColorHex,
                            photoPath,
                            customModsCsv,
                            ovMem,
                            ovFin,
                            ovNot
                        )
                    }
                }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = RsgTextSecondary)
            }
        }
    )
}
