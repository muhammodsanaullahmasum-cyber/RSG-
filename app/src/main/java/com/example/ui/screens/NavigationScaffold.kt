package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppModule
import com.example.data.RsgCloudSyncManager
import com.example.ui.components.RoleBadgePill
import androidx.compose.material.icons.filled.Palette
import com.example.ui.components.Rsg3DBubbleBackground
import com.example.ui.components.RsgAvatar
import com.example.ui.components.RsgLogoEmblem
import com.example.ui.components.RsgSidebar3DButton
import com.example.ui.components.RsgThemeSelectorDialog
import com.example.ui.components.moduleIcon
import com.example.ui.theme.LocalRsgTheme
import com.example.ui.theme.RsgAppTheme
import com.example.ui.theme.RsgBgDeep
import com.example.ui.theme.RsgBgPrimary
import com.example.ui.theme.RsgBorderSubtle
import com.example.ui.theme.RsgCoralGlow
import com.example.ui.theme.RsgCyanGlow
import com.example.ui.theme.RsgEmeraldGlow
import com.example.ui.theme.RsgGoldPrimary
import com.example.ui.theme.RsgRoseGlow
import com.example.ui.theme.RsgSurfaceCard
import com.example.ui.theme.RsgSurfaceElevated
import com.example.ui.theme.RsgTextMuted
import com.example.ui.theme.RsgTextPrimary
import com.example.viewmodel.RsgUiState
import kotlinx.coroutines.launch

@Composable
fun NavigationScaffold(
    uiState: RsgUiState,
    onSelectModule: (AppModule) -> Unit,
    onLogout: () -> Unit,
    onDismissFeedback: () -> Unit,
    onSyncCloudNow: () -> Unit = {},
    onSelectTheme: (RsgAppTheme) -> Unit = {},
    isGoogleSignedIn: Boolean = false,
    onConnectGoogleCloud: () -> Unit = {},
    content: @Composable () -> Unit
) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var showThemeDialog by rememberSaveable { mutableStateOf(false) }

    // Handle system Back press: return to Home Dashboard if on a secondary module
    BackHandler(enabled = uiState.currentModule != AppModule.HOME) {
        onSelectModule(AppModule.HOME)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideTablet = maxWidth >= 840.dp

        if (isWideTablet) {
            // Permanent 3D Sidebar on Expanded screens (Tablets / Foldables)
            Row(modifier = Modifier.fillMaxSize()) {
                Surface(
                    color = RsgBgDeep,
                    border = BorderStroke(1.dp, RsgBorderSubtle),
                    modifier = Modifier
                        .width(300.dp)
                        .fillMaxHeight()
                ) {
                    RsgSidebarContent(
                        uiState = uiState,
                        isTabletPermanent = true,
                        onSelectModule = onSelectModule,
                        onCloseDrawer = {},
                        onLogout = onLogout,
                        onOpenThemeDialog = { showThemeDialog = true }
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    MainScaffoldBody(
                        uiState = uiState,
                        showMenuButton = false,
                        onOpenDrawer = {},
                        onSelectModule = onSelectModule,
                        onDismissFeedback = onDismissFeedback,
                        onSyncCloudNow = onSyncCloudNow,
                        onOpenThemeDialog = { showThemeDialog = true },
                        isGoogleSignedIn = isGoogleSignedIn,
                        onConnectGoogleCloud = onConnectGoogleCloud,
                        content = content
                    )
                }
            }
        } else {
            // Modal 3D Raised Sidebar Drawer on Mobile / Compact & Medium screens
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = RsgBgDeep,
                        drawerContentColor = RsgTextPrimary,
                        modifier = Modifier.width(305.dp)
                    ) {
                        RsgSidebarContent(
                            uiState = uiState,
                            isTabletPermanent = false,
                            onSelectModule = { module ->
                                onSelectModule(module)
                                scope.launch { drawerState.close() }
                            },
                            onCloseDrawer = {
                                scope.launch { drawerState.close() }
                            },
                            onLogout = {
                                scope.launch { drawerState.close() }
                                onLogout()
                            },
                            onOpenThemeDialog = {
                                scope.launch { drawerState.close() }
                                showThemeDialog = true
                            }
                        )
                    }
                }
            ) {
                MainScaffoldBody(
                    uiState = uiState,
                    showMenuButton = true,
                    onOpenDrawer = { scope.launch { drawerState.open() } },
                    onSelectModule = onSelectModule,
                    onDismissFeedback = onDismissFeedback,
                    onSyncCloudNow = onSyncCloudNow,
                    onOpenThemeDialog = { showThemeDialog = true },
                    isGoogleSignedIn = isGoogleSignedIn,
                    onConnectGoogleCloud = onConnectGoogleCloud,
                    content = content
                )
            }
        }

        if (showThemeDialog) {
            RsgThemeSelectorDialog(
                currentTheme = uiState.selectedTheme,
                onSelectTheme = onSelectTheme,
                onDismiss = { showThemeDialog = false }
            )
        }
    }
}

@Composable
private fun MainScaffoldBody(
    uiState: RsgUiState,
    showMenuButton: Boolean,
    onOpenDrawer: () -> Unit,
    onSelectModule: (AppModule) -> Unit,
    onDismissFeedback: () -> Unit,
    onSyncCloudNow: () -> Unit,
    onOpenThemeDialog: () -> Unit,
    isGoogleSignedIn: Boolean = false,
    onConnectGoogleCloud: () -> Unit = {},
    content: @Composable () -> Unit
) {
    val user = uiState.currentUser ?: return
    val isLogoTheme = LocalRsgTheme.current.isLogoWallpaper

    Rsg3DBubbleBackground(highIntensity = uiState.settings.highGlowMode) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            // Top 3D App Header Bar
            Surface(
                color = if (isLogoTheme) Color(0xFF055E29) else RsgSurfaceCard.copy(alpha = 0.92f),
                shape = if (isLogoTheme) RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp) else RoundedCornerShape(0.dp),
                border = BorderStroke(
                    1.dp,
                    if (isLogoTheme) Color(0xFF16A34A).copy(alpha = 0.5f) else RsgBorderSubtle
                ),
                shadowElevation = 10.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    if (showMenuButton) {
                        // Raised 3D Menu Trigger
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .shadow(6.dp, RoundedCornerShape(13.dp), ambientColor = if (isLogoTheme) Color(0xFF033B1A) else RsgGoldPrimary)
                                .clip(RoundedCornerShape(13.dp))
                                .background(
                                    Brush.verticalGradient(
                                        colors = if (isLogoTheme) {
                                            listOf(Color(0xFF097938), Color(0xFF04471E))
                                        } else {
                                            listOf(RsgSurfaceElevated, RsgBgPrimary)
                                        }
                                    )
                                )
                                .clickable { onOpenDrawer() }
                                .testTag("open_sidebar_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = "Open 3D Sidebar",
                                tint = if (isLogoTheme) Color.White else RsgGoldPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                    }

                    RsgLogoEmblem(
                        size = 40.dp,
                        onClick = { onSelectModule(AppModule.HOME) }
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = uiState.currentModule.title,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = if (isLogoTheme) Color.White else RsgGoldPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val hasCustomUrl = uiState.settings.cloudSyncEnabled &&
                            RsgCloudSyncManager.isEndpointConfigured(uiState.settings.cloudSyncEndpoint)
                        val canDirectActivateFirestore = !isGoogleSignedIn && !uiState.cloudSyncStatus.isConnected && !hasCustomUrl
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable {
                                if (canDirectActivateFirestore) onConnectGoogleCloud() else onSyncCloudNow()
                            }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isLogoTheme) Color(0xFF4ADE80)
                                        else if (uiState.cloudSyncStatus.isConnected || hasCustomUrl) RsgEmeraldGlow
                                        else RsgGoldPrimary
                                    )
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = when {
                                    uiState.isSyncingCloud -> "Syncing Cloud..."
                                    uiState.cloudSyncStatus.isConnected -> "RSG Firestore Live"
                                    hasCustomUrl -> "RSG Cloud URL Live"
                                    else -> "Tap for RSG Firestore Live"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isLogoTheme) Color(0xFFD1FAE5) else RsgTextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Quick Theme Picker button in Top Bar
                    IconButton(
                        onClick = onOpenThemeDialog,
                        modifier = Modifier.testTag("topbar_theme_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Palette,
                                contentDescription = "Change App Theme",
                                tint = if (isLogoTheme) Color.White else LocalRsgTheme.current.primary
                            )
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .align(Alignment.BottomEnd)
                                    .clip(CircleShape)
                                    .background(if (isLogoTheme) Color(0xFFFACC15) else LocalRsgTheme.current.primary)
                                    .border(0.5.dp, Color.White, CircleShape)
                            )
                        }
                    }

                    // Live Cloud Sync button in Top Bar (activates RSG Firestore Live if disconnected)
                    val topBarHasCustomUrl = uiState.settings.cloudSyncEnabled &&
                        RsgCloudSyncManager.isEndpointConfigured(uiState.settings.cloudSyncEndpoint)
                    IconButton(
                        onClick = {
                            if (!isGoogleSignedIn && !uiState.cloudSyncStatus.isConnected && !topBarHasCustomUrl) {
                                onConnectGoogleCloud()
                            } else {
                                onSyncCloudNow()
                            }
                        },
                        modifier = Modifier.testTag("topbar_cloud_sync_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudSync,
                            contentDescription = "Activate or Sync RSG Firestore Live",
                            tint = if (isLogoTheme) {
                                if (uiState.isSyncingCloud) Color(0xFFFACC15) else Color(0xFFE2FBE9)
                            } else {
                                if (uiState.isSyncingCloud) RsgGoldPrimary
                                else if (uiState.cloudSyncStatus.isConnected || topBarHasCustomUrl) RsgEmeraldGlow
                                else RsgCyanGlow
                            }
                        )
                    }

                    // Notice bell shortcut if allowed by live permissions
                    if (AppModule.NOTICE in uiState.allowedModules) {
                        IconButton(
                            onClick = { onSelectModule(AppModule.NOTICE) },
                            modifier = Modifier.testTag("topbar_notice_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = "Notices",
                                tint = if (isLogoTheme) Color(0xFFFACC15) else RsgCoralGlow
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    // User Profile Avatar shortcut
                    RsgAvatar(
                        name = user.name,
                        avatarColorHex = user.avatarColorHex,
                        photoPath = user.photoPath,
                        size = 40.dp,
                        borderColor = user.userRole.badgeColor,
                        modifier = Modifier
                            .testTag("topbar_profile_avatar")
                            .clickable { onSelectModule(AppModule.PROFILE) }
                    )
                }
            }

            // Toast / Action Feedback Pill
            AnimatedVisibility(
                visible = uiState.feedbackMessage != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                val color = if (uiState.isErrorFeedback) RsgRoseGlow else RsgEmeraldGlow
                Surface(
                    color = color.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, color.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .clickable { onDismissFeedback() }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = uiState.feedbackMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = RsgTextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss",
                            tint = color,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Active Module Screen Content
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                content()
            }
        }
    }
}

@Composable
private fun RsgSidebarContent(
    uiState: RsgUiState,
    isTabletPermanent: Boolean,
    onSelectModule: (AppModule) -> Unit,
    onCloseDrawer: () -> Unit,
    onLogout: () -> Unit,
    onOpenThemeDialog: () -> Unit = {}
) {
    val user = uiState.currentUser ?: return
    val allowedModules = uiState.allowedModules

    val activePermsText = buildList {
        if (uiState.canManageMembers) add("Members")
        if (uiState.canManageFinance) add("Finance")
        if (uiState.canManageNotices) add("Notice")
        if (uiState.canViewAuditLog) add("Security")
    }.joinToString(" • ").ifBlank { "View Access" }

    val isLogoTheme = LocalRsgTheme.current.isLogoWallpaper
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        RsgBgDeep,
                        RsgBgPrimary,
                        if (isLogoTheme) LocalRsgTheme.current.bgGradientEnd else Color(0xFF070A12)
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        // Sidebar Header with RSG Brand & User Identity
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            RsgLogoEmblem(size = 52.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "RSG Business",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = RsgGoldPrimary
                )
                Text(
                    text = "Rising Star Group",
                    style = MaterialTheme.typography.labelSmall,
                    color = RsgTextMuted
                )
            }
            if (!isTabletPermanent) {
                IconButton(onClick = onCloseDrawer) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Sidebar",
                        tint = RsgTextMuted
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Active User Summary Card in Sidebar
        Surface(
            color = RsgSurfaceElevated.copy(alpha = 0.75f),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, user.userRole.badgeColor.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RsgAvatar(
                        name = user.name,
                        avatarColorHex = user.avatarColorHex,
                        photoPath = user.photoPath,
                        size = 44.dp,
                        borderColor = user.userRole.badgeColor
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = user.name,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = RsgTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${user.memberId} • @${user.username}",
                            style = MaterialTheme.typography.labelSmall,
                            color = RsgGoldPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        RoleBadgePill(
                            roleName = user.userRole.displayName,
                            color = user.userRole.badgeColor
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Permissions: $activePermsText",
                    style = MaterialTheme.typography.labelSmall,
                    color = RsgEmeraldGlow
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = RsgBorderSubtle)
        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "AUTHORIZED MODULES (${allowedModules.size})",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold
            ),
            color = RsgTextMuted,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
        )

        // Scrollable 3D Raised Module Buttons (Filtered strictly by live Role & User Permissions!)
        Column(
            verticalArrangement = Arrangement.spacedBy(9.dp),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            allowedModules.forEach { module ->
                RsgSidebar3DButton(
                    title = module.title,
                    subtitle = module.subtitle,
                    icon = moduleIcon(module),
                    glowColor = module.glowColor,
                    isSelected = uiState.currentModule == module,
                    testTag = "sidebar_${module.name.lowercase()}",
                    onClick = { onSelectModule(module) }
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // 3D Raised Theme Selector Button in Sidebar
            RsgSidebar3DButton(
                title = "App Theme / থিম",
                subtitle = uiState.selectedTheme.nameBn,
                icon = Icons.Default.Palette,
                glowColor = LocalRsgTheme.current.primary,
                isSelected = false,
                testTag = "sidebar_theme_button",
                onClick = onOpenThemeDialog
            )

            Spacer(modifier = Modifier.height(4.dp))

            // 3D Raised Logout Button
            RsgSidebar3DButton(
                title = "Logout",
                subtitle = "End Secure Session",
                icon = Icons.AutoMirrored.Filled.Logout,
                glowColor = RsgRoseGlow,
                isSelected = false,
                testTag = "sidebar_logout",
                onClick = onLogout
            )
        }
    }
}
