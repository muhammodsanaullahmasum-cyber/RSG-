package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MotionPhotosOn
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AppModule
import com.example.data.SecurityUtils
import com.example.data.UnifiedTransaction
import com.example.ui.components.PhoneDownloadCenterCard
import com.example.ui.components.RoleBadgePill
import com.example.ui.components.Rsg3DCard
import com.example.ui.components.RsgAvatar
import com.example.ui.components.RsgLogoEmblem
import com.example.ui.components.moduleIcon
import com.example.ui.theme.LocalRsgTheme
import com.example.ui.theme.RsgBorderSubtle
import com.example.ui.theme.RsgCoralGlow
import com.example.ui.theme.RsgCyanGlow
import com.example.ui.theme.RsgEmeraldGlow
import com.example.ui.theme.RsgGoldPrimary
import com.example.ui.theme.RsgGoldSoft
import com.example.ui.theme.RsgRoseGlow
import com.example.ui.theme.RsgSkyGlow
import com.example.ui.theme.RsgSurfaceElevated
import com.example.ui.theme.RsgTealGlow
import com.example.ui.theme.RsgTextMuted
import com.example.ui.theme.RsgTextPrimary
import com.example.ui.theme.RsgTextSecondary
import com.example.ui.theme.RsgVioletGlow
import com.example.viewmodel.RsgUiState

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun HomeDashboardScreen(
    uiState: RsgUiState,
    onNavigate: (AppModule) -> Unit,
    onToggleMarquee: (Boolean) -> Unit,
    onFeedback: (String) -> Unit = {},
    onSyncCloudNow: () -> Unit = {},
    onImportBackupJson: (String) -> Unit = {},
    isGoogleSignedIn: Boolean = false,
    onConnectGoogleCloud: () -> Unit = {}
) {
    val user = uiState.currentUser ?: return
    val currency = uiState.settings.currencySymbol
    var showAuditTab by remember { mutableStateOf(false) }
    val isLogoTheme = LocalRsgTheme.current.isLogoWallpaper

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_dashboard_list")
    ) {
        // 1. Compact & Elegant Welcome Card with RSG Logo & User Profile Area + Live Sync Status
        item {
            Rsg3DCard(
                glowColor = if (isLogoTheme) Color(0xFF15803D) else RsgGoldPrimary,
                cornerRadius = 22.dp,
                depthHeight = 4.dp,
                contentPadding = PaddingValues(16.dp),
                onClick = { onNavigate(AppModule.PROFILE) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        RsgLogoEmblem(size = 54.dp)

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = stringResource(R.string.welcome_prefix),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isLogoTheme) Color(0xFF15803D) else RsgGoldSoft
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "• ${user.memberId}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (isLogoTheme) Color(0xFF066830) else RsgGoldPrimary
                                )
                            }

                            Text(
                                text = user.name,
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = RsgTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RoleBadgePill(
                                    roleName = user.userRole.displayName,
                                    color = if (isLogoTheme && user.userRole.badgeColor == RsgGoldPrimary) Color(0xFF066830) else user.userRole.badgeColor
                                )
                                Text(
                                    text = "${uiState.allowedModules.size} Modules Permitted",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (isLogoTheme) Color(0xFF0F3D22) else RsgCyanGlow,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        RsgAvatar(
                            name = user.name,
                            avatarColorHex = user.avatarColorHex,
                            photoPath = user.photoPath,
                            size = 50.dp,
                            borderColor = user.userRole.badgeColor
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = RsgBorderSubtle.copy(alpha = 0.6f))
                    Spacer(modifier = Modifier.height(8.dp))

                    // Live Cloud Sync & Active Permission Strip
                    val hasCustomUrl = uiState.settings.cloudSyncEnabled &&
                        com.example.data.RsgCloudSyncManager.isEndpointConfigured(uiState.settings.cloudSyncEndpoint)
                    val needsFirestoreActivation = !isGoogleSignedIn && !uiState.cloudSyncStatus.isConnected && !hasCustomUrl
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = if (uiState.isSyncingCloud) Icons.Default.CloudSync else Icons.Default.CloudDone,
                                contentDescription = "Cloud Sync Status",
                                tint = if (uiState.isSyncingCloud) RsgCyanGlow else RsgEmeraldGlow,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = uiState.cloudSyncStatusText,
                                style = MaterialTheme.typography.labelSmall,
                                color = RsgTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Surface(
                            color = if (isLogoTheme) Color(0xFFE6F4EB) else RsgCyanGlow.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(
                                1.dp,
                                if (isLogoTheme) Color(0xFF066830) else RsgCyanGlow.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .testTag("dashboard_sync_now_chip")
                                .clickable {
                                    if (needsFirestoreActivation) onConnectGoogleCloud() else onSyncCloudNow()
                                }
                        ) {
                            Text(
                                text = when {
                                    uiState.isSyncingCloud -> "Syncing..."
                                    needsFirestoreActivation -> "Activate Live"
                                    else -> "Sync Now"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isLogoTheme) Color(0xFF066830) else RsgCyanGlow,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }

                    if (uiState.cloudSyncStatus.isConnected &&
                        !uiState.cloudSyncStatus.isCloudAdmin &&
                        user.userRole != com.example.data.UserRole.MEMBER
                    ) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "View-Only Cloud Member: লাইভ আপডেট পাঠাতে Super Admin-কে Settings > Connected Google Devices থেকে Admin অন করতে বলুন (অথবা Profile Email-এ আপনার এই Gmail যুক্ত করুন)।",
                            style = MaterialTheme.typography.labelSmall,
                            color = RsgCoralGlow
                        )
                    }
                }
            }
        }

        // 2. Latest Notice Section with Smooth Scrolling / Moving Text Effect
        item {
            val latestNotice = uiState.latestNotice
            Rsg3DCard(
                glowColor = if (isLogoTheme) Color(0xFF066830) else RsgCoralGlow,
                cornerRadius = 20.dp,
                depthHeight = 4.dp,
                contentPadding = PaddingValues(14.dp),
                onClick = if (AppModule.NOTICE in uiState.allowedModules) {
                    { onNavigate(AppModule.NOTICE) }
                } else null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (isLogoTheme) {
                                    Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(Color(0xFF055E29), Color(0xFF0A7B37))
                                            )
                                        )
                                        .padding(horizontal = 10.dp, vertical = 7.dp)
                                } else {
                                    Modifier
                                }
                            )
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (isLogoTheme) Color(0xFF03441E) else RsgCoralGlow.copy(alpha = 0.2f)
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Campaign,
                                    contentDescription = "Latest Notice",
                                    tint = if (isLogoTheme) Color(0xFFFACC15) else RsgCoralGlow,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.latest_notice_title).uppercase(),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.8.sp
                                ),
                                color = if (isLogoTheme) Color.White else RsgCoralGlow
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // Smooth Marquee Scroll Toggle
                            Surface(
                                color = if (isLogoTheme) Color(0xFF03441E) else RsgSurfaceElevated,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(
                                    1.dp,
                                    if (isLogoTheme) Color(0xFF4ADE80).copy(alpha = 0.65f)
                                    else if (uiState.settings.noticeMarqueeEnabled) RsgGoldPrimary.copy(alpha = 0.6f)
                                    else RsgBorderSubtle
                                ),
                                modifier = Modifier
                                    .testTag("toggle_notice_marquee_button")
                                    .clickable {
                                        onToggleMarquee(!uiState.settings.noticeMarqueeEnabled)
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (uiState.settings.noticeMarqueeEnabled) {
                                            Icons.Default.MotionPhotosOn
                                        } else {
                                            Icons.Default.PauseCircle
                                        },
                                        contentDescription = "Toggle Smooth Scroll",
                                        tint = if (isLogoTheme) Color(0xFFFACC15) else if (uiState.settings.noticeMarqueeEnabled) RsgGoldPrimary else RsgTextMuted,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (uiState.settings.noticeMarqueeEnabled) "Ticker ON" else "Static",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isLogoTheme) Color.White else if (uiState.settings.noticeMarqueeEnabled) RsgGoldPrimary else RsgTextMuted
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (latestNotice != null) {
                        Text(
                            text = latestNotice.title,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = if (isLogoTheme) RsgTextPrimary else RsgGoldSoft
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        // Smooth scrolling marquee ticker or static readable notice text
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(RsgSurfaceElevated.copy(alpha = 0.8f))
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            if (uiState.settings.noticeMarqueeEnabled) {
                                Text(
                                    text = "★ ${latestNotice.message}   •   Published by ${latestNotice.author} (${latestNotice.date})   ★",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = RsgTextPrimary,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .basicMarquee(iterations = Int.MAX_VALUE)
                                )
                            } else {
                                Text(
                                    text = latestNotice.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = RsgTextSecondary,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "By ${latestNotice.author} (${latestNotice.authorRole})",
                                style = MaterialTheme.typography.labelSmall,
                                color = RsgTextMuted
                            )
                            Text(
                                text = latestNotice.date,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isLogoTheme) Color(0xFF066830) else RsgCoralGlow
                            )
                        }
                    } else {
                        Text(
                            text = "No official notices published yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = RsgTextMuted
                        )
                    }
                }
            }
        }

        // 3. Financial & Group Summary 3D Glowing Cards (2x2 Adaptive Grid)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "LIVE FINANCIAL & GROUP METRICS",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.1.sp
                    ),
                    color = if (isLogoTheme) Color(0xFF065E2B) else RsgGoldPrimary
                )

                val canNavigateFund = AppModule.FUND in uiState.allowedModules
                val canNavigateCash = AppModule.CASH in uiState.allowedModules
                val canNavigateExpense = AppModule.EXPENSE in uiState.allowedModules
                val canNavigateGroup = AppModule.GROUP in uiState.allowedModules

                val cashInCount = uiState.cashEntries.count { it.isCashIn }
                val cashOutCount = uiState.cashEntries.count { !it.isCashIn }
                val totalFundSubtitle = if (cashInCount > 0) {
                    "${uiState.fundContributions.size} Fund + $cashInCount Cash In"
                } else {
                    "${uiState.fundContributions.size} Contributions"
                }
                val totalExpenseSubtitle = if (cashOutCount > 0) {
                    "${uiState.expenses.size} Vouchers + $cashOutCount Cash Out"
                } else {
                    "${uiState.expenses.size} Vouchers"
                }

                val cashBalanceSubtitle = if (uiState.totalInvested > 0.0 || uiState.totalInvestmentReturn > 0.0) {
                    "বাকি+লাভ: ${SecurityUtils.formatCurrency(uiState.totalRemainingWithProfit, currency)} • মোট: ${SecurityUtils.formatCurrency(uiState.cashBalance + uiState.totalRemainingWithProfit, currency)}"
                } else {
                    "In: +${SecurityUtils.formatCurrency(uiState.totalDirectCashIn, currency)}"
                }

                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val isWide = maxWidth > 540.dp
                    if (isWide) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FinancialMetric3DCard(
                                title = "Total Fund",
                                value = SecurityUtils.formatCurrency(uiState.totalFund, currency),
                                subtitle = totalFundSubtitle,
                                icon = Icons.Default.Savings,
                                glowColor = RsgEmeraldGlow,
                                onClick = if (canNavigateFund) ({ onNavigate(AppModule.FUND) }) else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("metric_card_total_fund")
                            )
                            FinancialMetric3DCard(
                                title = "Cash Balance",
                                value = SecurityUtils.formatCurrency(uiState.cashBalance, currency),
                                subtitle = cashBalanceSubtitle,
                                icon = Icons.Default.AccountBalanceWallet,
                                glowColor = RsgSkyGlow,
                                onClick = if (canNavigateCash) ({ onNavigate(AppModule.CASH) }) else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("metric_card_cash_balance")
                            )
                            FinancialMetric3DCard(
                                title = "Total Expense",
                                value = SecurityUtils.formatCurrency(uiState.totalExpense, currency),
                                subtitle = totalExpenseSubtitle,
                                icon = Icons.Default.ReceiptLong,
                                glowColor = RsgRoseGlow,
                                onClick = if (canNavigateExpense) ({ onNavigate(AppModule.EXPENSE) }) else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("metric_card_total_expense")
                            )
                            FinancialMetric3DCard(
                                title = "Total Members",
                                value = "${uiState.members.size}",
                                subtitle = "${uiState.activeMemberCount} Active Members",
                                icon = Icons.Default.Groups,
                                glowColor = RsgCyanGlow,
                                onClick = if (canNavigateGroup) ({ onNavigate(AppModule.GROUP) }) else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("metric_card_total_members")
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                FinancialMetric3DCard(
                                    title = "Total Fund",
                                    value = SecurityUtils.formatCurrency(uiState.totalFund, currency),
                                    subtitle = totalFundSubtitle,
                                    icon = Icons.Default.Savings,
                                    glowColor = RsgEmeraldGlow,
                                    onClick = if (canNavigateFund) ({ onNavigate(AppModule.FUND) }) else null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("metric_card_total_fund")
                                )
                                FinancialMetric3DCard(
                                    title = "Cash Balance",
                                    value = SecurityUtils.formatCurrency(uiState.cashBalance, currency),
                                    subtitle = cashBalanceSubtitle,
                                    icon = Icons.Default.AccountBalanceWallet,
                                    glowColor = RsgSkyGlow,
                                    onClick = if (canNavigateCash) ({ onNavigate(AppModule.CASH) }) else null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("metric_card_cash_balance")
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                FinancialMetric3DCard(
                                    title = "Total Expense",
                                    value = SecurityUtils.formatCurrency(uiState.totalExpense, currency),
                                    subtitle = totalExpenseSubtitle,
                                    icon = Icons.Default.ReceiptLong,
                                    glowColor = RsgRoseGlow,
                                    onClick = if (canNavigateExpense) ({ onNavigate(AppModule.EXPENSE) }) else null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("metric_card_total_expense")
                                )
                                FinancialMetric3DCard(
                                    title = "Total Members",
                                    value = "${uiState.members.size}",
                                    subtitle = "${uiState.activeMemberCount} Active Members",
                                    icon = Icons.Default.Groups,
                                    glowColor = RsgCyanGlow,
                                    onClick = if (canNavigateGroup) ({ onNavigate(AppModule.GROUP) }) else null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("metric_card_total_members")
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Role-Filtered 3D Quick Access Section (Dynamically Driven by Active Permissions)
        item {
            val allowedQuickModules = remember(uiState.allowedModules) {
                uiState.allowedModules.filter { it != AppModule.HOME }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.quick_access_title).uppercase(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.1.sp
                        ),
                        color = if (isLogoTheme) Color(0xFF065E2B) else RsgGoldPrimary
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = "Role Verified",
                            tint = user.userRole.badgeColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${allowedQuickModules.size} Modules Unlocked",
                            style = MaterialTheme.typography.labelSmall,
                            color = RsgTextSecondary
                        )
                    }
                }

                // Featured Quick Access Spotlight: Investment List & Form + Official Receipt PDF
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Rsg3DCard(
                        glowColor = RsgGoldPrimary,
                        cornerRadius = 18.dp,
                        depthHeight = 4.5.dp,
                        contentPadding = PaddingValues(12.dp),
                        onClick = { onNavigate(AppModule.INVESTMENT) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("featured_quick_investment")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(RsgGoldPrimary.copy(alpha = 0.2f))
                                    .border(1.dp, RsgGoldPrimary.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                            ) {
                                Icon(
                                    imageVector = moduleIcon(AppModule.INVESTMENT),
                                    contentDescription = "Investment List",
                                    tint = RsgGoldPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Investment List",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = RsgTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "বাকি: ${SecurityUtils.formatCurrency(uiState.activeInvestedCapital, currency)} • লাভসহ: ${SecurityUtils.formatCurrency(uiState.totalRemainingWithProfit, currency)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isLogoTheme) Color(0xFF066830) else RsgGoldPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Rsg3DCard(
                        glowColor = RsgEmeraldGlow,
                        cornerRadius = 18.dp,
                        depthHeight = 4.5.dp,
                        contentPadding = PaddingValues(12.dp),
                        onClick = { onNavigate(AppModule.RECEIPT) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("featured_quick_receipt")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(RsgEmeraldGlow.copy(alpha = 0.2f))
                                    .border(1.dp, RsgEmeraldGlow.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                            ) {
                                Icon(
                                    imageVector = moduleIcon(AppModule.RECEIPT),
                                    contentDescription = "Official Receipt PDF",
                                    tint = RsgEmeraldGlow,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Receipt PDF",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = RsgTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "রিসিট পিডিএফ ডাউনলোড",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RsgEmeraldGlow,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Featured Document & PDF Vault Card in Quick Access
                Rsg3DCard(
                    glowColor = RsgSkyGlow,
                    cornerRadius = 18.dp,
                    depthHeight = 4.5.dp,
                    contentPadding = PaddingValues(12.dp),
                    onClick = { onNavigate(AppModule.DOCUMENT) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("featured_quick_document")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(RsgSkyGlow.copy(alpha = 0.2f))
                                    .border(1.dp, RsgSkyGlow.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                            ) {
                                Icon(
                                    imageVector = moduleIcon(AppModule.DOCUMENT),
                                    contentDescription = "Document & PDF Vault",
                                    tint = RsgSkyGlow,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Document (গ্রুপ ডকুমেন্টস ও PDF ফাইল)",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = RsgTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (uiState.canManageDocuments) {
                                        "৩ এডমিন: PDF অ্যাড, এডিট ও ডিলিট • মোট ${uiState.groupDocuments.size} টি ফাইল"
                                    } else {
                                        "মেম্বার ভিউ: সব গ্রুপ ডকুমেন্ট ও PDF দেখুন ও ডাউনলোড করুন (${uiState.groupDocuments.size})"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RsgSkyGlow,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                if (AppModule.LIVESTOCK in uiState.allowedModules) {
                    val lvDash = uiState.livestockDashboard
                    Rsg3DCard(
                        glowColor = RsgTealGlow,
                        cornerRadius = 18.dp,
                        depthHeight = 4.5.dp,
                        contentPadding = PaddingValues(12.dp),
                        onClick = { onNavigate(AppModule.LIVESTOCK) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("featured_quick_livestock")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(RsgTealGlow.copy(alpha = 0.2f))
                                        .border(1.dp, RsgTealGlow.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                                ) {
                                    Icon(
                                        imageVector = moduleIcon(AppModule.LIVESTOCK),
                                        contentDescription = "Livestock Investment",
                                        tint = RsgTealGlow,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "RSG Livestock Investment Module",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = RsgTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Active: ${lvDash.totalActiveAnimals} • Inv: ${SecurityUtils.formatCurrency(lvDash.totalPurchaseInvestmentApproved, currency)} • Net P/L: ${SecurityUtils.formatCurrency(lvDash.realizedNetProfitOrLoss, currency)} • Due: ${SecurityUtils.formatCurrency(lvDash.outstandingCaretakerPayments, currency)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = RsgTealGlow,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                if (AppModule.PROFIT_DISTRIBUTION in uiState.allowedModules) {
                    val pdSummary = uiState.pdSummary
                    val currency = uiState.settings.currencySymbol
                    val showPdPending = pdSummary.approvedRunsCount == 0 && pdSummary.pendingNetProfit > 0.0
                    val homeNetProfit = if (showPdPending) pdSummary.pendingNetProfit else pdSummary.totalNetProfit
                    val homeShareholder = if (showPdPending) pdSummary.pendingShareholderAllocation else pdSummary.totalShareholderAllocation
                    val homeGroup = if (showPdPending) pdSummary.pendingGroupAllocation else pdSummary.totalGroupAllocation
                    val homeWelfare = if (showPdPending) pdSummary.pendingWelfareAllocation else pdSummary.totalWelfareAllocation
                    val homeBadgeText = when {
                        pdSummary.totalNetProfit > 0 -> "Active"
                        pdSummary.pendingNetProfit > 0 -> if (pdSummary.draftRunsCount > 0 && pdSummary.pendingRunsCount == pdSummary.draftRunsCount) "Draft" else "Pending"
                        else -> "Ready"
                    }
                    Rsg3DCard(
                        glowColor = RsgGoldPrimary,
                        cornerRadius = 18.dp,
                        depthHeight = 4.5.dp,
                        contentPadding = PaddingValues(14.dp),
                        onClick = { onNavigate(AppModule.PROFIT_DISTRIBUTION) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("featured_quick_profit_distribution")
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(RsgGoldPrimary.copy(alpha = 0.2f))
                                            .border(1.dp, RsgGoldPrimary.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                                    ) {
                                        Icon(
                                            imageVector = moduleIcon(AppModule.PROFIT_DISTRIBUTION),
                                            contentDescription = "Profit Distribution",
                                            tint = RsgGoldPrimary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Profit Distribution (38% / 60% / 2%)",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                            color = RsgTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Group: 38% • Shareholders: 60% • Welfare: 2%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = RsgGoldPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(RsgGoldPrimary.copy(alpha = 0.15f))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = homeBadgeText,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = RsgGoldPrimary
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = RsgBorderSubtle.copy(alpha = 0.5f))
                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(if (showPdPending) "Net Profit ($homeBadgeText)" else "Net Profit", style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
                                    Text(
                                        SecurityUtils.formatCurrency(homeNetProfit, currency),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = RsgGoldPrimary
                                    )
                                }
                                Column {
                                    Text("Shareholders (60%)", style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
                                    Text(
                                        SecurityUtils.formatCurrency(homeShareholder, currency),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = RsgCyanGlow
                                    )
                                }
                                Column {
                                    Text("Group (38%)", style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
                                    Text(
                                        SecurityUtils.formatCurrency(homeGroup, currency),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = RsgEmeraldGlow
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "Paid: ${SecurityUtils.formatCurrency(pdSummary.totalPaidProfit, currency)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RsgEmeraldGlow
                                )
                                Text(
                                    "Due: ${SecurityUtils.formatCurrency(pdSummary.remainingPayableProfit, currency)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RsgCoralGlow
                                )
                                Text(
                                    "Welfare (2%): ${SecurityUtils.formatCurrency(homeWelfare, currency)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RsgRoseGlow
                                )
                            }
                        }
                    }
                }

                // Featured App Theme Personalization Card in Quick Access
                Rsg3DCard(
                    glowColor = LocalRsgTheme.current.primary,
                    cornerRadius = 18.dp,
                    depthHeight = 4.5.dp,
                    contentPadding = PaddingValues(12.dp),
                    onClick = { onNavigate(AppModule.PROFILE) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("featured_quick_theme")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(LocalRsgTheme.current.primary.copy(alpha = 0.2f))
                                    .border(1.dp, LocalRsgTheme.current.primary.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Palette,
                                    contentDescription = "App Themes",
                                    tint = LocalRsgTheme.current.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "App Theme: ${uiState.selectedTheme.nameBn}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = RsgTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "৫টি থিম: লাল, নীল, বেগুনি, সাদা ও আর এস জি স্পেশাল লোগো থিম",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LocalRsgTheme.current.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                FlowRow(
                    maxItemsInEachRow = 4,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    allowedQuickModules.forEach { module ->
                        QuickAccess3DTile(
                            module = module,
                            onClick = { onNavigate(module) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_access_${module.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // 5. Recent Activity & Transaction Summary Section
        item {
            Rsg3DCard(
                glowColor = RsgVioletGlow,
                cornerRadius = 20.dp,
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
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = "Recent Activity",
                                tint = RsgVioletGlow,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.recent_activity_title),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = RsgTextPrimary
                            )
                        }

                        if (uiState.canViewAuditLog) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = if (!showAuditTab) RsgGoldPrimary else RsgSurfaceElevated,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .testTag("home_tab_transactions")
                                        .clickable { showAuditTab = false }
                                ) {
                                    Text(
                                        text = "Transactions",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (!showAuditTab) {
                                            if (isLogoTheme) Color.White else Color.Black
                                        } else RsgTextSecondary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Surface(
                                    color = if (showAuditTab) RsgGoldPrimary else RsgSurfaceElevated,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .testTag("home_tab_audit")
                                        .clickable { showAuditTab = true }
                                ) {
                                    Text(
                                        text = "Audit Log",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (showAuditTab) {
                                            if (isLogoTheme) Color.White else Color.Black
                                        } else RsgTextSecondary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        } else if (AppModule.TRANSACTION in uiState.allowedModules) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clickable { onNavigate(AppModule.TRANSACTION) }
                                    .padding(4.dp)
                            ) {
                                Text(
                                    text = "View All",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isLogoTheme) Color(0xFF066830) else RsgGoldPrimary
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "View All Transactions",
                                    tint = if (isLogoTheme) Color(0xFF066830) else RsgGoldPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (showAuditTab && uiState.canViewAuditLog) {
                        val recentLogs = uiState.auditLogs.take(5)
                        if (recentLogs.isEmpty()) {
                            Text(
                                text = "No recent audit log entries.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = RsgTextMuted
                            )
                        } else {
                            recentLogs.forEachIndexed { index, log ->
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = log.action,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                                color = RsgTextPrimary
                                            )
                                            Text(
                                                text = log.details,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = RsgTextSecondary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(horizontalAlignment = Alignment.End) {
                                            Surface(
                                                color = RsgVioletGlow.copy(alpha = 0.18f),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = log.module,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = RsgVioletGlow,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = "${log.date} • ${log.time}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = RsgTextMuted
                                            )
                                        }
                                    }
                                    if (index < recentLogs.lastIndex) {
                                        HorizontalDivider(
                                            color = RsgBorderSubtle,
                                            modifier = Modifier.padding(vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        val recentTx = uiState.unifiedTransactions.take(5)
                        if (recentTx.isEmpty()) {
                            Text(
                                text = "No transactions recorded yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = RsgTextMuted
                            )
                        } else {
                            recentTx.forEachIndexed { index, tx ->
                                DashboardTransactionRow(
                                    tx = tx,
                                    currency = currency
                                )
                                if (index < recentTx.lastIndex) {
                                    HorizontalDivider(
                                        color = RsgBorderSubtle,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. Phone Download & Live Multi-Phone Sync Center Card
        item {
            PhoneDownloadCenterCard(
                uiState = uiState,
                onFeedback = onFeedback,
                onImportBackupJson = onImportBackupJson,
                onSyncCloudNow = onSyncCloudNow
            )
        }

        item {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun FinancialMetric3DCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    glowColor: Color,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Rsg3DCard(
        glowColor = glowColor,
        cornerRadius = 18.dp,
        depthHeight = 4.5.dp,
        contentPadding = PaddingValues(14.dp),
        onClick = onClick,
        modifier = modifier
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    glowColor.copy(alpha = 0.28f),
                                    glowColor.copy(alpha = 0.08f)
                                )
                            )
                        )
                        .border(1.dp, glowColor.copy(alpha = 0.6f), RoundedCornerShape(11.dp))
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = glowColor,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(glowColor)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = RsgTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.ExtraBold
                ),
                color = RsgTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = glowColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickAccess3DTile(
    module: AppModule,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rawGlow = module.glowColor
    val glow = if (LocalRsgTheme.current.isLogoWallpaper && rawGlow.luminance() > 0.35f) {
        Color(
            red = rawGlow.red * 0.48f,
            green = rawGlow.green * 0.48f,
            blue = rawGlow.blue * 0.48f,
            alpha = 1f
        )
    } else {
        rawGlow
    }
    Rsg3DCard(
        glowColor = glow,
        cornerRadius = 16.dp,
        depthHeight = 3.5.dp,
        contentPadding = PaddingValues(vertical = 12.dp, horizontal = 8.dp),
        onClick = onClick,
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(glow.copy(alpha = 0.2f))
                    .border(1.dp, glow.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
            ) {
                Icon(
                    imageVector = moduleIcon(module),
                    contentDescription = module.title,
                    tint = glow,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = module.title,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = RsgTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun DashboardTransactionRow(
    tx: UnifiedTransaction,
    currency: String
) {
    val isIncome = tx.type.isIncome
    val amountColor = if (isIncome) RsgEmeraldGlow else RsgRoseGlow
    val prefix = if (isIncome) "+" else "-"

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(amountColor.copy(alpha = 0.16f))
                    .border(1.dp, amountColor.copy(alpha = 0.5f), CircleShape)
            ) {
                Icon(
                    imageVector = if (isIncome) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                    contentDescription = tx.type.label,
                    tint = amountColor,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.description,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = RsgTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${tx.type.label} • ${tx.memberName} • ${tx.date}",
                    style = MaterialTheme.typography.labelSmall,
                    color = RsgTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "$prefix${SecurityUtils.formatCurrency(tx.amount, currency)}",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = amountColor
            )
            Text(
                text = tx.status,
                style = MaterialTheme.typography.labelSmall,
                color = RsgGoldPrimary
            )
        }
    }
}
