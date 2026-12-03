package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.UserRole
import com.example.ui.components.AndroidPhoneInstallGuideDialog
import com.example.ui.components.Rsg3DBubbleBackground
import com.example.ui.components.Rsg3DButton
import com.example.ui.components.Rsg3DCard
import com.example.ui.components.RsgLogoEmblem
import com.example.ui.theme.RsgBorderSubtle
import com.example.ui.theme.RsgCyanGlow
import com.example.ui.theme.RsgEmeraldGlow
import com.example.ui.theme.RsgGoldPrimary
import com.example.ui.theme.RsgGoldSoft
import com.example.ui.theme.RsgGoldWarm
import com.example.ui.theme.RsgRoseGlow
import com.example.ui.theme.RsgSurfaceElevated
import com.example.ui.theme.RsgTextMuted
import com.example.ui.theme.RsgTextPrimary
import com.example.ui.theme.RsgTextSecondary
import com.example.ui.theme.RsgVioletGlow
import com.example.ui.components.RsgThemeSelectorDialog
import com.example.ui.theme.LocalRsgTheme
import com.example.ui.theme.RsgAppTheme
import com.example.viewmodel.RsgUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LoginScreen(
    uiState: RsgUiState,
    onLogin: (String, String) -> Unit,
    onUnlockSuperAdmin: () -> Unit,
    onResetLockout: () -> Unit,
    onDismissFeedback: () -> Unit,
    onSyncCloudNow: () -> Unit = {},
    onSelectTheme: (RsgAppTheme) -> Unit = {},
    onFeedback: (String) -> Unit = {},
    isGoogleSignedIn: Boolean = false,
    onConnectGoogleCloud: () -> Unit = {}
) {
    var usernameInput by rememberSaveable { mutableStateOf("") }
    var passwordInput by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var logoTapCount by remember { mutableIntStateOf(0) }
    var showApkGuide by remember { mutableStateOf(false) }
    var showThemeDialog by rememberSaveable { mutableStateOf(false) }

    val activeSuperAdmins = remember(uiState.members) {
        uiState.members.filter { it.isActive && it.userRole == UserRole.SUPER_ADMIN }
    }
    val activePortalMembers = remember(uiState.members) {
        uiState.members
            .filter { it.isActive && it.userRole != UserRole.SUPER_ADMIN }
            .sortedBy { it.userRole.ordinal }
    }

    Rsg3DBubbleBackground(highIntensity = true) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            // Top Bar with Theme Selector & Cloud Sync
            Row(
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Surface(
                    color = RsgSurfaceElevated.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, LocalRsgTheme.current.primary.copy(alpha = 0.5f)),
                    modifier = Modifier.clickable { showThemeDialog = true }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = "Themes",
                            tint = LocalRsgTheme.current.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = uiState.selectedTheme.nameBn,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = LocalRsgTheme.current.primary
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.widthIn(max = 460.dp)
                ) {
                // RSG Logo with hidden 5-tap or long-press Super Admin Vault unlock
                RsgLogoEmblem(
                    size = 94.dp,
                    onClick = {
                        logoTapCount += 1
                        if (logoTapCount >= 5) {
                            logoTapCount = 0
                            onUnlockSuperAdmin()
                        }
                    },
                    onLongClick = {
                        logoTapCount = 0
                        onUnlockSuperAdmin()
                    },
                    modifier = Modifier.testTag("rsg_login_logo")
                )

                if (logoTapCount in 2..4 && !uiState.superAdminVaultUnlocked) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${5 - logoTapCount} more taps for Executive Vault...",
                        style = MaterialTheme.typography.labelSmall,
                        color = RsgGoldPrimary.copy(alpha = 0.8f)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Organization Badge + Live Cloud Sync Status Pill
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = RsgGoldPrimary.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, RsgGoldPrimary.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = stringResource(R.string.org_name).uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.4.sp
                            ),
                            color = RsgGoldPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }

                    val loginHasCustomUrl = uiState.settings.cloudSyncEnabled &&
                        com.example.data.RsgCloudSyncManager.isEndpointConfigured(uiState.settings.cloudSyncEndpoint)
                    val loginNeedsFirestore = !isGoogleSignedIn && !uiState.cloudSyncStatus.isConnected && !loginHasCustomUrl
                    Surface(
                        color = RsgEmeraldGlow.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, RsgEmeraldGlow.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .testTag("login_cloud_sync_button")
                            .clickable {
                                if (loginNeedsFirestore) onConnectGoogleCloud() else onSyncCloudNow()
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudSync,
                                contentDescription = "Live Cloud Sync",
                                tint = RsgEmeraldGlow,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = when {
                                    uiState.isSyncingCloud -> "Syncing..."
                                    uiState.cloudSyncStatus.isConnected -> "Firestore Live"
                                    loginHasCustomUrl -> "Sync Cloud"
                                    else -> "Activate Live"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = RsgEmeraldGlow
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = stringResource(R.string.login_title),
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = RsgTextPrimary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = stringResource(R.string.tagline),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Medium
                    ),
                    color = RsgGoldSoft.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Feedback / Error Banner
                AnimatedVisibility(
                    visible = uiState.feedbackMessage != null,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    val isErr = uiState.isErrorFeedback
                    val bannerColor = if (isErr) RsgRoseGlow else RsgEmeraldGlow
                    Surface(
                        color = bannerColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, bannerColor.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp)
                            .clickable { onDismissFeedback() }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = if (isErr) Icons.Default.Lock else Icons.Default.Shield,
                                contentDescription = "Alert",
                                tint = bannerColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = uiState.feedbackMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = RsgTextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // 3D Raised Login Card
                Rsg3DCard(
                    glowColor = if (uiState.superAdminVaultUnlocked) RsgGoldPrimary else RsgCyanGlow,
                    cornerRadius = 24.dp,
                    depthHeight = 5.dp,
                    contentPadding = PaddingValues(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Shield,
                                    contentDescription = "Secure Portal",
                                    tint = RsgGoldPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Secure Role Authentication",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = RsgTextPrimary
                                )
                            }

                            if (uiState.settings.loginProtectionEnabled && uiState.failedLoginAttempts > 0) {
                                Text(
                                    text = "${uiState.failedLoginAttempts}/${uiState.settings.maxLoginAttempts} tries",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RsgRoseGlow
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Username / Member ID Field
                        OutlinedTextField(
                            value = usernameInput,
                            onValueChange = { usernameInput = it },
                            label = { Text(stringResource(R.string.login_username_label)) },
                            placeholder = { Text("e.g. RSG-001 or memberadmin") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Badge,
                                    contentDescription = "Member ID",
                                    tint = RsgGoldPrimary
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Next
                            ),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = RsgGoldPrimary,
                                unfocusedBorderColor = RsgBorderSubtle,
                                focusedLabelColor = RsgGoldPrimary,
                                unfocusedLabelColor = RsgTextMuted,
                                focusedContainerColor = RsgSurfaceElevated.copy(alpha = 0.65f),
                                unfocusedContainerColor = RsgSurfaceElevated.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("login_username_input")
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Password Field with Show/Hide toggle
                        OutlinedTextField(
                            value = passwordInput,
                            onValueChange = { passwordInput = it },
                            label = { Text(stringResource(R.string.login_password_label)) },
                            placeholder = { Text("Enter account password") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Key,
                                    contentDescription = "Password",
                                    tint = RsgGoldPrimary
                                )
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = { passwordVisible = !passwordVisible },
                                    modifier = Modifier.testTag("toggle_password_visibility")
                                ) {
                                    Icon(
                                        imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = if (passwordVisible) "Hide Password" else "Show Password",
                                        tint = RsgTextSecondary
                                    )
                                }
                            },
                            visualTransformation = if (passwordVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = RsgGoldPrimary,
                                unfocusedBorderColor = RsgBorderSubtle,
                                focusedLabelColor = RsgGoldPrimary,
                                unfocusedLabelColor = RsgTextMuted,
                                focusedContainerColor = RsgSurfaceElevated.copy(alpha = 0.65f),
                                unfocusedContainerColor = RsgSurfaceElevated.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("login_password_input")
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        Rsg3DButton(
                            text = stringResource(R.string.login_button),
                            icon = Icons.Default.Login,
                            accentColor = RsgGoldPrimary,
                            textColor = Color(0xFF0A0B0E),
                            testTag = "login_submit_button",
                            onClick = { onLogin(usernameInput, passwordInput) },
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (uiState.settings.loginProtectionEnabled &&
                            uiState.failedLoginAttempts >= uiState.settings.maxLoginAttempts
                        ) {
                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(
                                onClick = onResetLockout,
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .testTag("reset_lockout_button")
                            ) {
                                Text(
                                    text = "Reset Security Lockout Counter",
                                    color = RsgGoldPrimary,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }

                        // Hidden Super Admin Vault section (only visible when unlocked)
                        AnimatedVisibility(
                            visible = uiState.superAdminVaultUnlocked,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            val primarySuper = activeSuperAdmins.firstOrNull()
                            val superId = primarySuper?.memberId ?: "RSG-000"
                            val superPass = primarySuper?.assignedPasswordPlain?.ifBlank { "super123" } ?: "super123"
                            val superName = primarySuper?.name ?: "RSG Super Admin"

                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 18.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(
                                                RsgGoldPrimary.copy(alpha = 0.22f),
                                                RsgGoldWarm.copy(alpha = 0.12f)
                                            )
                                        )
                                    )
                                    .padding(14.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Icon(
                                            imageVector = Icons.Default.AdminPanelSettings,
                                            contentDescription = "Super Admin Vault",
                                            tint = RsgGoldPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = "HIDDEN SUPER ADMIN VAULT",
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = FontWeight.ExtraBold
                                                ),
                                                color = RsgGoldPrimary
                                            )
                                            Text(
                                                text = "$superName • ID: $superId",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = RsgTextSecondary
                                            )
                                        }
                                    }

                                    Surface(
                                        color = RsgGoldPrimary,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .testTag("quick_login_super_admin")
                                            .clickable {
                                                usernameInput = superId
                                                passwordInput = superPass
                                                onLogin(superId, superPass)
                                            }
                                    ) {
                                        Text(
                                            text = "Enter Vault",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.ExtraBold
                                            ),
                                            color = if (LocalRsgTheme.current.isLogoWallpaper) Color.White else Color(0xFF0A0B0E),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Role Accounts Quick Fill (Live synced from database!)
                Rsg3DCard(
                    glowColor = RsgVioletGlow,
                    cornerRadius = 20.dp,
                    depthHeight = 3.dp,
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Role Portal Quick Access (${activePortalMembers.size} Active Accounts)",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = RsgTextPrimary
                        )
                        Text(
                            text = "Live synced accounts — tap any role card to fill credentials:",
                            style = MaterialTheme.typography.bodySmall,
                            color = RsgTextMuted
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        if (activePortalMembers.isEmpty()) {
                            // Fallback chips before initial DB emission
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                QuickRoleChip(
                                    roleLabel = "Member Admin",
                                    subLabel = "RSG-001",
                                    color = RsgCyanGlow,
                                    testTag = "quick_role_member_admin",
                                    onClick = {
                                        usernameInput = "RSG-001"
                                        passwordInput = "admin123"
                                    }
                                )
                                QuickRoleChip(
                                    roleLabel = "Finance Admin",
                                    subLabel = "RSG-002",
                                    color = RsgEmeraldGlow,
                                    testTag = "quick_role_finance_admin",
                                    onClick = {
                                        usernameInput = "RSG-002"
                                        passwordInput = "finance123"
                                    }
                                )
                                QuickRoleChip(
                                    roleLabel = "Member",
                                    subLabel = "RSG-003",
                                    color = RsgVioletGlow,
                                    testTag = "quick_role_member",
                                    onClick = {
                                        usernameInput = "RSG-003"
                                        passwordInput = "member123"
                                    }
                                )
                            }
                        } else {
                            var usedMemberAdminTag = false
                            var usedFinanceAdminTag = false
                            var usedMemberTag = false

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                activePortalMembers.forEach { m ->
                                    val tag = when {
                                        m.userRole == UserRole.MEMBER_ADMIN && !usedMemberAdminTag -> {
                                            usedMemberAdminTag = true
                                            "quick_role_member_admin"
                                        }
                                        m.userRole == UserRole.FINANCE_ADMIN && !usedFinanceAdminTag -> {
                                            usedFinanceAdminTag = true
                                            "quick_role_finance_admin"
                                        }
                                        m.userRole == UserRole.MEMBER && !usedMemberTag -> {
                                            usedMemberTag = true
                                            "quick_role_member"
                                        }
                                        else -> "quick_role_${m.memberId.lowercase()}"
                                    }
                                    val passToFill = m.assignedPasswordPlain.ifBlank {
                                        when (m.userRole) {
                                            UserRole.SUPER_ADMIN -> "super123"
                                            UserRole.MEMBER_ADMIN -> "admin123"
                                            UserRole.FINANCE_ADMIN -> "finance123"
                                            UserRole.MEMBER -> "member123"
                                        }
                                    }
                                    QuickRoleChip(
                                        roleLabel = m.userRole.displayName,
                                        subLabel = "${m.name} (${m.memberId})",
                                        color = m.userRole.badgeColor,
                                        testTag = tag,
                                        onClick = {
                                            usernameInput = m.memberId
                                            passwordInput = passToFill
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Download System on Android Phone Button
                Surface(
                    color = RsgEmeraldGlow.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, RsgEmeraldGlow.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("login_phone_download_guide_button")
                        .clickable { showApkGuide = true }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhoneAndroid,
                            contentDescription = "Download on Android Phone",
                            tint = RsgEmeraldGlow,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Download & Install RSG App on Android Phone",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = RsgTextPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Subtle security footer with hidden Super Admin trigger
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onUnlockSuperAdmin() }
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .testTag("hidden_super_admin_trigger")
                ) {
                    Icon(
                        imageVector = Icons.Default.VpnKey,
                        contentDescription = "Executive Vault Key",
                        tint = if (uiState.superAdminVaultUnlocked) RsgGoldPrimary else RsgTextMuted.copy(alpha = 0.55f),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (uiState.superAdminVaultUnlocked) {
                            "Rising Star Group • Super Admin Vault Active"
                        } else {
                            "Rising Star Group • Tap Logo 5x or Key for Executive Vault"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (uiState.superAdminVaultUnlocked) RsgGoldPrimary else RsgTextMuted.copy(alpha = 0.65f)
                    )
                }
            }
        }
    }
}

    if (showThemeDialog) {
        RsgThemeSelectorDialog(
            currentTheme = uiState.selectedTheme,
            onSelectTheme = onSelectTheme,
            onDismiss = { showThemeDialog = false }
        )
    }

    if (showApkGuide) {
        AndroidPhoneInstallGuideDialog(
            onDismiss = { showApkGuide = false },
            onFeedback = onFeedback
        )
    }
}

@Composable
private fun QuickRoleChip(
    roleLabel: String,
    subLabel: String,
    color: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.6f)),
        modifier = Modifier
            .testTag(testTag)
            .clickable { onClick() }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = roleLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = RsgTextPrimary
                )
                Text(
                    text = subLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = color
                )
            }
        }
    }
}
