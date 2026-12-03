package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.components.Rsg3DBubbleBackground
import com.example.ui.components.RsgAvatar
import com.example.ui.theme.*
import com.example.viewmodel.RsgUiState
import java.util.Locale

private enum class PdHubTab(val label: String) {
    DASHBOARD("Dashboard"),
    SHAREHOLDERS("Shareholders"),
    DISTRIBUTION("Profit Distribution"),
    GROUP_FUND("Group Fund"),
    WELFARE_FUND("Human Welfare Fund"),
    PAYMENTS("Payments"),
    LEDGER("Ledger"),
    REPORTS("Reports"),
    SETTINGS("Settings")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfitDistributionHubScreen(
    uiState: RsgUiState,
    onCreateRun: (
        title: String,
        netProfit: Double,
        basis: String,
        approveNow: Boolean,
        periodCode: String,
        profitSource: String,
        saveAsDraft: Boolean,
        submitForApproval: Boolean
    ) -> Unit,
    onAdvanceWorkflow: (runCode: String, targetStage: String, remarks: String) -> Unit,
    onApproveOrRejectRun: (runCode: String, approve: Boolean) -> Unit,
    onRecordPayment: (runCode: String, memberId: String, amount: Double, method: String, receipt: String, txId: String, notes: String, approveNow: Boolean) -> Unit,
    onApproveOrRejectPayment: (paymentCode: String, approve: Boolean) -> Unit,
    onAdjustStatement: (runCode: String, memberId: String, deltaAmount: Double, reason: String) -> Unit,
    onReversePayment: (paymentCode: String, reason: String) -> Unit,
    onAddGroupTransaction: (txType: String, category: String, amount: Double, description: String, recipientOrTarget: String, docRef: String) -> Unit,
    onAddWelfareTransaction: (txType: String, category: String, amount: Double, description: String, recipientName: String, docRef: String) -> Unit,
    onApproveOrRejectLedgerSpend: (isGroupLedger: Boolean, txCode: String, approve: Boolean) -> Unit,
    onSetEligibleBasis: (String) -> Unit,
    onCreatePeriod: (title: String, startDate: String, endDate: String, source: String, verifiedProfit: Double) -> Unit,
    onSyncNow: () -> Unit,
    onExportReport: (ProfitDistributionReportType, String, String?) -> Unit,
    onOpenReceipt: (ProfitPaymentEntity) -> Unit,
    onFeedback: (String, Boolean) -> Unit
) {
    val currentUser = uiState.currentUser
    val isSuperAdmin = currentUser?.userRole == UserRole.SUPER_ADMIN
    val isFinanceAdmin = currentUser?.userRole == UserRole.FINANCE_ADMIN
    val isGeneralMember = currentUser?.userRole == UserRole.MEMBER
    val isSuperOrFinanceAdmin = isSuperAdmin || isFinanceAdmin

    val visibleTabs = remember(isGeneralMember) {
        if (isGeneralMember) {
            listOf(PdHubTab.SHAREHOLDERS, PdHubTab.PAYMENTS, PdHubTab.REPORTS)
        } else {
            PdHubTab.entries
        }
    }

    var selectedTabIdx by rememberSaveable(isGeneralMember) { mutableStateOf(0) }
    val safeTab = visibleTabs.getOrElse(selectedTabIdx) { visibleTabs.first() }

    var showCreateRunDialog by rememberSaveable { mutableStateOf(false) }
    var showPaymentDialog by rememberSaveable { mutableStateOf(false) }
    var prefillRunCode by rememberSaveable { mutableStateOf("") }
    var prefillMemberId by rememberSaveable { mutableStateOf("") }
    var showLedgerTxDialog by rememberSaveable { mutableStateOf<String?>(null) }
    var showCreatePeriodDialog by rememberSaveable { mutableStateOf(false) }
    var adjustTargetStmt by remember { mutableStateOf<ShareholderStatementEntity?>(null) }
    var reverseTargetPayment by remember { mutableStateOf<ProfitPaymentEntity?>(null) }
    var inspectedMemberId by rememberSaveable { mutableStateOf<String?>(null) }

    val currency = uiState.settings.currencySymbol

    Rsg3DBubbleBackground(
        modifier = Modifier
            .fillMaxSize()
            .background(RsgBgDeep)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(RsgGoldPrimary.copy(alpha = 0.2f))
                            .border(1.dp, RsgGoldPrimary.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Assessment,
                            contentDescription = "Profit Distribution Hub",
                            tint = RsgGoldPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (isGeneralMember) "My Profit Share" else "Profit Distribution Hub",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = RsgTextPrimary
                        )
                        Text(
                            text = "60% Shareholders • 38% Group • 2% Welfare",
                            style = MaterialTheme.typography.bodySmall,
                            color = RsgGoldPrimary
                        )
                    }
                }

                if (isSuperOrFinanceAdmin) {
                    Button(
                        onClick = { showCreateRunDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = RsgGoldPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_create_distribution_run")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color(0xFF0A0B0E))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New Run", fontWeight = FontWeight.Bold, color = Color(0xFF0A0B0E))
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            ScrollableTabRow(
                selectedTabIndex = visibleTabs.indexOf(safeTab).coerceAtLeast(0),
                containerColor = RsgSurfaceCard,
                contentColor = RsgGoldPrimary,
                edgePadding = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, RsgBorderSubtle, RoundedCornerShape(12.dp))
            ) {
                visibleTabs.forEachIndexed { index, tab ->
                    Tab(
                        selected = safeTab == tab,
                        onClick = {
                            inspectedMemberId = null
                            selectedTabIdx = index
                        },
                        modifier = Modifier.testTag("tab_pd_${tab.name.lowercase()}"),
                        text = {
                            Text(
                                text = tab.label,
                                fontWeight = if (safeTab == tab) FontWeight.Bold else FontWeight.Normal,
                                color = if (safeTab == tab) RsgGoldPrimary else RsgTextMuted
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val inspectedAggregate = inspectedMemberId?.let { targetId ->
                    uiState.memberProfitAggregates.find {
                        it.member.memberId.equals(targetId, ignoreCase = true)
                    }
                }

                if (inspectedAggregate != null) {
                    MemberProfitDetailView(
                        aggregate = inspectedAggregate,
                        uiState = uiState,
                        isSuperAdmin = isSuperAdmin,
                        isSuperOrFinanceAdmin = isSuperOrFinanceAdmin,
                        onBack = { inspectedMemberId = null },
                        onQuickPay = { stmt ->
                            prefillRunCode = stmt.runCode
                            prefillMemberId = stmt.memberId
                            showPaymentDialog = true
                        },
                        onOpenAdjust = { stmt -> adjustTargetStmt = stmt },
                        onOpenReceipt = onOpenReceipt,
                        onExportReport = { type, fmt -> onExportReport(type, fmt, inspectedAggregate.member.memberId) }
                    )
                } else {
                    when (safeTab) {
                        PdHubTab.DASHBOARD -> DashboardTabContent(
                            uiState = uiState,
                            isSuperAdmin = isSuperAdmin,
                            isSuperOrFinanceAdmin = isSuperOrFinanceAdmin,
                            onOpenCreateRun = { showCreateRunDialog = true },
                            onApproveOrRejectRun = onApproveOrRejectRun,
                            onSyncNow = onSyncNow,
                            onFeedback = onFeedback
                        )
                        PdHubTab.SHAREHOLDERS -> ShareholdersTabContent(
                            uiState = uiState,
                            currentUser = currentUser,
                            isSuperAdmin = isSuperAdmin,
                            isSuperOrFinanceAdmin = isSuperOrFinanceAdmin,
                            onSelectMember = { memberId -> inspectedMemberId = memberId },
                            onQuickPay = { stmt ->
                                prefillRunCode = stmt.runCode
                                prefillMemberId = stmt.memberId
                                showPaymentDialog = true
                            },
                            onOpenAdjust = { stmt -> adjustTargetStmt = stmt }
                        )
                        PdHubTab.DISTRIBUTION -> DistributionWorkflowTabContent(
                            uiState = uiState,
                            isSuperAdmin = isSuperAdmin,
                            isSuperOrFinanceAdmin = isSuperOrFinanceAdmin,
                            onOpenCreateRun = { showCreateRunDialog = true },
                            onAdvanceWorkflow = onAdvanceWorkflow,
                            onApproveOrRejectRun = onApproveOrRejectRun
                        )
                        PdHubTab.GROUP_FUND -> GroupFundTabContent(
                            uiState = uiState,
                            isSuperAdmin = isSuperAdmin,
                            isSuperOrFinanceAdmin = isSuperOrFinanceAdmin,
                            onOpenTransaction = { showLedgerTxDialog = "GROUP" },
                            onApproveOrRejectSpend = { txCode, approve -> onApproveOrRejectLedgerSpend(true, txCode, approve) },
                            onExportReport = { type, fmt -> onExportReport(type, fmt, null) }
                        )
                        PdHubTab.WELFARE_FUND -> WelfareFundTabContent(
                            uiState = uiState,
                            isSuperAdmin = isSuperAdmin,
                            isSuperOrFinanceAdmin = isSuperOrFinanceAdmin,
                            onOpenTransaction = { showLedgerTxDialog = "WELFARE" },
                            onApproveOrRejectSpend = { txCode, approve -> onApproveOrRejectLedgerSpend(false, txCode, approve) },
                            onExportReport = { type, fmt -> onExportReport(type, fmt, null) }
                        )
                        PdHubTab.PAYMENTS -> PaymentsTabContent(
                            uiState = uiState,
                            currentUser = currentUser,
                            isSuperAdmin = isSuperAdmin,
                            isSuperOrFinanceAdmin = isSuperOrFinanceAdmin,
                            onOpenPayment = {
                                prefillRunCode = ""
                                prefillMemberId = ""
                                showPaymentDialog = true
                            },
                            onApproveOrRejectPayment = onApproveOrRejectPayment,
                            onOpenReceipt = onOpenReceipt,
                            onOpenReverse = { p -> reverseTargetPayment = p }
                        )
                        PdHubTab.LEDGER -> LedgerTabContent(uiState = uiState)
                        PdHubTab.REPORTS -> ReportsTabContent(
                            uiState = uiState,
                            currentUser = currentUser,
                            onFeedback = onFeedback
                        )
                        PdHubTab.SETTINGS -> SettingsTabContent(
                            uiState = uiState,
                            isSuperAdmin = isSuperAdmin,
                            isSuperOrFinanceAdmin = isSuperOrFinanceAdmin,
                            onSetEligibleBasis = onSetEligibleBasis,
                            onOpenCreatePeriod = { showCreatePeriodDialog = true },
                            onSyncNow = onSyncNow
                        )
                    }
                }
            }
        }
    }

    if (showCreateRunDialog) {
        CreateDistributionRunDialog(
            uiState = uiState,
            isSuperAdmin = isSuperAdmin,
            currencySymbol = currency,
            onDismiss = { showCreateRunDialog = false },
            onCreate = { title, netProfit, basis, approveNow, periodCode, profitSource, saveAsDraft, submitForApproval ->
                onCreateRun(title, netProfit, basis, approveNow, periodCode, profitSource, saveAsDraft, submitForApproval)
                showCreateRunDialog = false
            }
        )
    }

    if (showPaymentDialog) {
        RecordProfitPaymentDialog(
            uiState = uiState,
            isSuperAdmin = isSuperAdmin,
            initialRunCode = prefillRunCode,
            initialMemberId = prefillMemberId,
            onDismiss = { showPaymentDialog = false },
            onRecord = { runCode, memberId, amount, method, receipt, txId, notes, approveNow ->
                onRecordPayment(runCode, memberId, amount, method, receipt, txId, notes, approveNow)
                showPaymentDialog = false
            }
        )
    }

    if (showLedgerTxDialog != null) {
        val ledgerType = showLedgerTxDialog!!
        val availableBalance = if (ledgerType == "GROUP") {
            uiState.pdSummary.groupLedgerBalance
        } else {
            uiState.pdSummary.welfareLedgerBalance
        }
        RecordLedgerTransactionDialog(
            ledgerType = ledgerType,
            availableBalance = availableBalance,
            currencySymbol = currency,
            isSuperAdmin = isSuperAdmin,
            onDismiss = { showLedgerTxDialog = null },
            onSave = { txType, category, amt, desc, recipient, docRef ->
                if (ledgerType == "GROUP") {
                    onAddGroupTransaction(txType, category, amt, desc, recipient, docRef)
                } else {
                    onAddWelfareTransaction(txType, category, amt, desc, recipient, docRef)
                }
                showLedgerTxDialog = null
            }
        )
    }

    if (showCreatePeriodDialog) {
        CreateProfitPeriodDialog(
            currencySymbol = currency,
            suggestedNetProfit = uiState.verifiedAvailableNetProfit,
            onDismiss = { showCreatePeriodDialog = false },
            onSave = { title, startDate, endDate, source, verifiedProfit ->
                onCreatePeriod(title, startDate, endDate, source, verifiedProfit)
                showCreatePeriodDialog = false
            }
        )
    }

    adjustTargetStmt?.let { target ->
        AdjustStatementDialog(
            statement = target,
            currencySymbol = currency,
            onDismiss = { adjustTargetStmt = null },
            onConfirm = { delta, reason ->
                onAdjustStatement(target.runCode, target.memberId, delta, reason)
                adjustTargetStmt = null
            }
        )
    }

    reverseTargetPayment?.let { target ->
        ReversePaymentDialog(
            payment = target,
            currencySymbol = currency,
            onDismiss = { reverseTargetPayment = null },
            onConfirm = { reason ->
                onReversePayment(target.paymentCode, reason)
                reverseTargetPayment = null
            }
        )
    }
}

@Composable
private fun DashboardTabContent(
    uiState: RsgUiState,
    isSuperAdmin: Boolean,
    isSuperOrFinanceAdmin: Boolean,
    onOpenCreateRun: () -> Unit,
    onApproveOrRejectRun: (String, Boolean) -> Unit,
    onSyncNow: () -> Unit,
    onFeedback: (String, Boolean) -> Unit
) {
    val context = LocalContext.current
    val summary = uiState.pdSummary
    val runs = uiState.pdRuns.filter { !it.isDeleted }
    val currency = uiState.settings.currencySymbol

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = RsgSurfaceElevated),
                border = BorderStroke(1.dp, RsgGoldPrimary.copy(alpha = 0.4f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_pd_dashboard_overview")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = summary.currentPeriodTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = RsgTextPrimary
                            )
                            Text(
                                text = "Latest Date: ${summary.latestDistributionDate.ifBlank { "No runs yet" }} • Approved: ${summary.approvedRunsCount} • Pending: ${summary.pendingRunsCount}",
                                style = MaterialTheme.typography.bodySmall,
                                color = RsgTextMuted
                            )
                        }
                        StatusBadgeChip(summary.latestDistributionStatus)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                imageVector = if (summary.conflictSyncCount > 0) Icons.Default.Warning else Icons.Default.CloudDone,
                                contentDescription = "Sync Status",
                                tint = when {
                                    summary.conflictSyncCount > 0 -> RsgRoseGlow
                                    summary.pendingSyncCount > 0 -> RsgGoldWarm
                                    else -> RsgEmeraldGlow
                                },
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = when {
                                    summary.conflictSyncCount > 0 -> "Sync Conflict (${summary.conflictSyncCount})"
                                    summary.pendingSyncCount > 0 -> "Offline Queue (${summary.pendingSyncCount} pending)"
                                    else -> "Cloud Synced"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = RsgTextSecondary
                            )
                        }
                        if (summary.pendingSyncCount > 0 || summary.conflictSyncCount > 0) {
                            TextButton(onClick = onSyncNow, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                                Text("Sync Now", color = RsgCyanGlow, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // 8 Mandatory Summary Metric Cards (2x4 responsive grid)
        item {
            val showPendingTotals = summary.approvedRunsCount == 0 && summary.pendingNetProfit > 0.0
            val displayNetProfit = if (showPendingTotals) summary.pendingNetProfit else summary.totalNetProfit
            val displayShareholderAlloc = if (showPendingTotals) summary.pendingShareholderAllocation else summary.totalShareholderAllocation
            val displayGroupAlloc = if (showPendingTotals) summary.pendingGroupAllocation else summary.totalGroupAllocation
            val displayWelfareAlloc = if (showPendingTotals) summary.pendingWelfareAllocation else summary.totalWelfareAllocation
            val stageTag = if (showPendingTotals) {
                if (summary.draftRunsCount > 0 && summary.pendingRunsCount == summary.draftRunsCount) " (Draft)" else " (Pending)"
            } else ""

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DashboardSummaryTile("Total Net Profit$stageTag", SecurityUtils.formatCurrency(displayNetProfit, currency), RsgGoldPrimary, Modifier.weight(1f))
                    DashboardSummaryTile("Shareholders (60%)$stageTag", SecurityUtils.formatCurrency(displayShareholderAlloc, currency), RsgCyanGlow, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DashboardSummaryTile("Group Fund (38%)$stageTag", SecurityUtils.formatCurrency(displayGroupAlloc, currency), RsgEmeraldGlow, Modifier.weight(1f))
                    DashboardSummaryTile("Welfare Fund (2%)$stageTag", SecurityUtils.formatCurrency(displayWelfareAlloc, currency), RsgRoseGlow, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DashboardSummaryTile("Shareholders Paid", SecurityUtils.formatCurrency(summary.totalPaidProfit, currency), RsgEmeraldGlow, Modifier.weight(1f))
                    DashboardSummaryTile("Remaining Payable", SecurityUtils.formatCurrency(summary.remainingPayableProfit, currency), RsgCoralGlow, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DashboardSummaryTile("Group Fund Balance", SecurityUtils.formatCurrency(summary.groupLedgerBalance, currency), RsgEmeraldGlow, Modifier.weight(1f))
                    DashboardSummaryTile("Welfare Fund Balance", SecurityUtils.formatCurrency(summary.welfareLedgerBalance, currency), RsgRoseGlow, Modifier.weight(1f))
                }
            }
        }

        if (summary.pendingRunsCount > 0 || summary.draftRunsCount > 0) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = RsgCyanGlow.copy(alpha = 0.12f)),
                    border = BorderStroke(1.dp, RsgCyanGlow.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_pd_pending_runs_banner")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Saved Draft / Pending Runs (${summary.pendingRunsCount}) — Awaiting Super Admin Approval",
                            style = MaterialTheme.typography.labelMedium,
                            color = RsgCyanGlow,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Net: ${SecurityUtils.formatCurrency(summary.pendingNetProfit, currency)} • Shareholders (60%): ${SecurityUtils.formatCurrency(summary.pendingShareholderAllocation, currency)} • Group (38%): ${SecurityUtils.formatCurrency(summary.pendingGroupAllocation, currency)} • Welfare (2%): ${SecurityUtils.formatCurrency(summary.pendingWelfareAllocation, currency)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = RsgTextPrimary
                        )
                    }
                }
            }
        }

        if (summary.pendingPaymentsCount > 0) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = RsgGoldPrimary.copy(alpha = 0.14f)),
                    border = BorderStroke(1.dp, RsgGoldPrimary.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Pending Shareholder Payout Approvals: ${summary.pendingPaymentsCount} (${SecurityUtils.formatCurrency(summary.totalPendingPaymentAmount, currency)})",
                        style = MaterialTheme.typography.labelMedium,
                        color = RsgGoldPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Previous Distribution History (${runs.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = RsgTextPrimary
                )
                if (runs.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            val res = ProfitDistributionReportManager.exportReportPdfToDownloads(
                                context = context,
                                reportType = ProfitDistributionReportType.COMPLETE_DISTRIBUTION,
                                uiState = uiState
                            )
                            onFeedback(
                                if (res.success) "Saved Official PDF: ${res.displayLocation}" else (res.errorMessage ?: "Export failed"),
                                !res.success
                            )
                        },
                        modifier = Modifier.testTag("btn_quick_export_pd_pdf")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = "Export Complete Distribution PDF", tint = RsgGoldPrimary)
                    }
                }
            }
        }

        if (runs.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = RsgSurfaceCard),
                    border = BorderStroke(1.dp, RsgBorderSubtle),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, tint = RsgTextMuted, modifier = Modifier.size(48.dp))
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("No Profit Distribution Runs Recorded", fontWeight = FontWeight.Bold, color = RsgTextPrimary)
                        Text("Start by entering your authorized distributable net profit.", color = RsgTextMuted, style = MaterialTheme.typography.bodySmall)
                        if (isSuperOrFinanceAdmin) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = onOpenCreateRun,
                                colors = ButtonDefaults.buttonColors(containerColor = RsgGoldPrimary),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Create First Distribution Run", color = Color(0xFF0A0B0E), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        } else {
            items(runs, key = { it.runCode }) { run ->
                DistributionRunSummaryCard(
                    run = run,
                    currency = currency,
                    isSuperAdmin = isSuperAdmin,
                    isSuperOrFinanceAdmin = isSuperOrFinanceAdmin,
                    approvals = uiState.pdApprovals.filter { it.runCode.equals(run.runCode, ignoreCase = true) },
                    onAdvanceWorkflow = null,
                    onApproveOrRejectRun = onApproveOrRejectRun
                )
            }
        }
    }
}

@Composable
private fun DashboardSummaryTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = RsgSurfaceCard),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = RsgTextMuted, maxLines = 1)
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
        }
    }
}

@Composable
private fun DistributionWorkflowTabContent(
    uiState: RsgUiState,
    isSuperAdmin: Boolean,
    isSuperOrFinanceAdmin: Boolean,
    onOpenCreateRun: () -> Unit,
    onAdvanceWorkflow: (runCode: String, targetStage: String, remarks: String) -> Unit,
    onApproveOrRejectRun: (runCode: String, approve: Boolean) -> Unit
) {
    var stageFilter by rememberSaveable { mutableStateOf("ALL") }
    val currency = uiState.settings.currencySymbol

    val filteredRuns = remember(uiState.pdRuns, stageFilter) {
        uiState.pdRuns.filter { r ->
            val matchesStage = when (stageFilter) {
                "DRAFT" -> r.isDraft
                "VERIFIED" -> r.isFinanciallyVerified
                "PENDING" -> r.workflowStage == ProfitDistributionConstants.STAGE_PENDING_APPROVAL ||
                    (r.approvalStatus == ProfitDistributionConstants.STATUS_PENDING && !r.isDraft && !r.isFinanciallyVerified)
                "APPROVED" -> r.isApproved
                "REJECTED" -> r.isRejected
                else -> true
            }
            !r.isDeleted && matchesStage
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Card(
            colors = CardDefaults.cardColors(containerColor = RsgSurfaceElevated),
            border = BorderStroke(1.dp, RsgSkyGlow.copy(alpha = 0.4f)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Available Verified Net Profit", style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
                    Text(
                        SecurityUtils.formatCurrency(uiState.verifiedAvailableNetProfit, currency),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = RsgGoldPrimary
                    )
                    Text(
                        "Workflow: Draft -> Verified -> Pending Approval -> Locked Approved",
                        style = MaterialTheme.typography.labelSmall,
                        color = RsgCyanGlow
                    )
                }
                if (isSuperOrFinanceAdmin) {
                    Button(
                        onClick = onOpenCreateRun,
                        colors = ButtonDefaults.buttonColors(containerColor = RsgGoldPrimary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("btn_pd_workflow_new_run")
                    ) {
                        Text("Create Run", color = Color(0xFF0A0B0E), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("ALL", "DRAFT", "VERIFIED", "PENDING", "APPROVED").forEach { st ->
                FilterChip(
                    selected = stageFilter == st,
                    onClick = { stageFilter = st },
                    label = { Text(st.take(4), style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (filteredRuns.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No distribution runs in this workflow stage.", color = RsgTextMuted)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredRuns, key = { it.runCode }) { run ->
                    DistributionRunSummaryCard(
                        run = run,
                        currency = currency,
                        isSuperAdmin = isSuperAdmin,
                        isSuperOrFinanceAdmin = isSuperOrFinanceAdmin,
                        approvals = uiState.pdApprovals.filter { it.runCode.equals(run.runCode, ignoreCase = true) },
                        onAdvanceWorkflow = onAdvanceWorkflow,
                        onApproveOrRejectRun = onApproveOrRejectRun
                    )
                }
            }
        }
    }
}

@Composable
private fun DistributionRunSummaryCard(
    run: ProfitDistributionRunEntity,
    currency: String,
    isSuperAdmin: Boolean,
    isSuperOrFinanceAdmin: Boolean,
    approvals: List<DistributionApprovalEntity>,
    onAdvanceWorkflow: ((runCode: String, targetStage: String, remarks: String) -> Unit)?,
    onApproveOrRejectRun: (String, Boolean) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = RsgSurfaceCard),
        border = BorderStroke(1.dp, if (run.isApproved) RsgEmeraldGlow.copy(alpha = 0.4f) else RsgBorderSubtle),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_pd_run_${run.runCode}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${run.runCode}: ${run.title}", fontWeight = FontWeight.Bold, color = RsgTextPrimary)
                        if (run.isApproved) {
                            Icon(Icons.Default.Lock, contentDescription = "Locked", tint = RsgEmeraldGlow, modifier = Modifier.size(14.dp))
                        }
                    }
                    Text(
                        text = "Date: ${run.date} • Source: ${run.profitSource}${if (run.periodCode.isNotBlank()) " • ${run.periodCode}" else ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = RsgTextMuted
                    )
                    Text(
                        text = "Basis: ${if (run.eligibleInvestmentBasis == ProfitDistributionConstants.BASIS_ALL_DEPOSITED) "All Deposits" else "Verified Deposits"} • Stage: ${run.workflowStage}",
                        style = MaterialTheme.typography.labelSmall,
                        color = RsgTextMuted
                    )
                    if (run.approvedBy.isNotBlank()) {
                        Text("Authorized by: ${run.approvedBy}", style = MaterialTheme.typography.labelSmall, color = RsgEmeraldGlow)
                    } else if (run.verifiedBy.isNotBlank()) {
                        Text("Verified by: ${run.verifiedBy}", style = MaterialTheme.typography.labelSmall, color = RsgCyanGlow)
                    }
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StatusBadgeChip(run.approvalStatus)
                    if (run.syncStatus != ProfitDistributionConstants.SYNC_SYNCED) {
                        SyncBadgeChip(run.syncStatus)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = RsgBorderSubtle)
            Spacer(modifier = Modifier.height(10.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Net Profit: ${SecurityUtils.formatCurrency(run.netDistributableProfit, currency)}", fontWeight = FontWeight.Bold, color = RsgGoldPrimary)
                Text("Group (38%): ${SecurityUtils.formatCurrency(run.groupAllocation, currency)}", style = MaterialTheme.typography.bodySmall, color = RsgEmeraldGlow)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Shareholders (60%): ${SecurityUtils.formatCurrency(run.shareholderAllocation, currency)}", style = MaterialTheme.typography.bodySmall, color = RsgCyanGlow)
                Text("Welfare (2%): ${SecurityUtils.formatCurrency(run.welfareAllocation, currency)}", style = MaterialTheme.typography.bodySmall, color = RsgRoseGlow)
            }

            if (run.adjustmentNote.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text("Adjustments: ${run.adjustmentNote}", style = MaterialTheme.typography.labelSmall, color = RsgCoralGlow)
            }

            if (approvals.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Audit Trail: " + approvals.take(2).joinToString(" | ") { "${it.decision} by ${it.actorName} (${it.dateTime})" },
                    style = MaterialTheme.typography.labelSmall,
                    color = RsgTextMuted
                )
            }

            if (onAdvanceWorkflow != null && isSuperOrFinanceAdmin && run.isDraft) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onAdvanceWorkflow(run.runCode, ProfitDistributionConstants.STAGE_FINANCIAL_VERIFIED, "Financially verified") },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f).testTag("btn_verify_run_${run.runCode}")
                    ) {
                        Text("Verify Finance", color = RsgCyanGlow, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { onAdvanceWorkflow(run.runCode, ProfitDistributionConstants.STAGE_PENDING_APPROVAL, "Submitted for Super Admin approval") },
                        colors = ButtonDefaults.buttonColors(containerColor = RsgGoldPrimary),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f).testTag("btn_submit_run_${run.runCode}")
                    ) {
                        Text("Submit Approval", color = Color(0xFF0A0B0E), fontWeight = FontWeight.Bold)
                    }
                }
            } else if (onAdvanceWorkflow != null && isSuperOrFinanceAdmin && run.isFinanciallyVerified) {
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { onAdvanceWorkflow(run.runCode, ProfitDistributionConstants.STAGE_PENDING_APPROVAL, "Submitted for Super Admin approval") },
                    colors = ButtonDefaults.buttonColors(containerColor = RsgGoldPrimary),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().testTag("btn_submit_run_${run.runCode}")
                ) {
                    Text("Submit for Super Admin Approval", color = Color(0xFF0A0B0E), fontWeight = FontWeight.Bold)
                }
            }

            if (run.isPending && isSuperAdmin) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onApproveOrRejectRun(run.runCode, true) },
                        colors = ButtonDefaults.buttonColors(containerColor = RsgEmeraldGlow),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_approve_run_${run.runCode}")
                    ) {
                        Text("Approve & Lock", color = Color(0xFF0A0B0E), fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { onApproveOrRejectRun(run.runCode, false) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_reject_run_${run.runCode}")
                    ) {
                        Text("Reject", color = RsgRoseGlow, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ShareholdersTabContent(
    uiState: RsgUiState,
    currentUser: MemberEntity?,
    isSuperAdmin: Boolean,
    isSuperOrFinanceAdmin: Boolean,
    onSelectMember: (String) -> Unit,
    onQuickPay: (ShareholderStatementEntity) -> Unit,
    onOpenAdjust: (ShareholderStatementEntity) -> Unit
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var filterStatus by rememberSaveable { mutableStateOf("ALL") }
    var viewMode by rememberSaveable { mutableStateOf("MEMBERS") } // MEMBERS vs STATEMENTS

    val isGeneralMember = currentUser?.userRole == UserRole.MEMBER
    val approvedRunCodes = remember(uiState.pdRuns) {
        uiState.pdRuns.filter { !it.isDeleted && it.isApproved }.map { it.runCode.uppercase() }.toSet()
    }
    val currency = uiState.settings.currencySymbol

    val aggregates = remember(uiState.memberProfitAggregates, currentUser, searchQuery, filterStatus) {
        uiState.memberProfitAggregates.filter { row ->
            val matchesUser = if (isGeneralMember) row.member.memberId.equals(currentUser?.memberId, ignoreCase = true) else true
            val matchesSearch = searchQuery.isBlank() ||
                row.member.name.contains(searchQuery, ignoreCase = true) ||
                row.member.memberId.contains(searchQuery, ignoreCase = true)
            val statusStr = when {
                row.totalProfitEarned <= 0.0 -> "NONE"
                row.remainingProfitPayable <= 0.001 -> "PAID"
                row.totalProfitPaid > 0.001 -> "PARTIAL"
                else -> "UNPAID"
            }
            val matchesStatus = when (filterStatus) {
                "PAID" -> statusStr == "PAID"
                "UNPAID" -> statusStr == "UNPAID"
                "PARTIAL" -> statusStr == "PARTIAL"
                else -> true
            }
            matchesUser && matchesSearch && matchesStatus
        }
    }

    val statements = uiState.pdStatements.filter { stmt ->
        val runApproved = if (isGeneralMember) stmt.runCode.uppercase() in approvedRunCodes else true
        val matchesUser = if (isGeneralMember) stmt.memberId.equals(currentUser?.memberId, ignoreCase = true) else true
        val matchesSearch = stmt.memberName.contains(searchQuery, ignoreCase = true) ||
            stmt.memberId.contains(searchQuery, ignoreCase = true) ||
            stmt.runCode.contains(searchQuery, ignoreCase = true)
        val matchesStatus = when (filterStatus) {
            "PAID" -> stmt.paymentStatus.equals("PAID", ignoreCase = true)
            "UNPAID" -> stmt.paymentStatus.equals("UNPAID", ignoreCase = true)
            "PARTIAL" -> stmt.paymentStatus.equals("PARTIAL", ignoreCase = true)
            else -> true
        }
        !stmt.isDeleted && runApproved && matchesUser && matchesSearch && matchesStatus
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (!isGeneralMember) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search shareholder by name, Member ID, or Run...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = RsgGoldPrimary) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = RsgGoldPrimary,
                    unfocusedBorderColor = RsgBorderSubtle
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_search_pd_shareholder")
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = viewMode == "MEMBERS",
                    onClick = { viewMode = "MEMBERS" },
                    label = { Text("All Shareholders (${aggregates.size})") },
                    modifier = Modifier.weight(1f).testTag("chip_view_member_aggregates")
                )
                FilterChip(
                    selected = viewMode == "STATEMENTS",
                    onClick = { viewMode = "STATEMENTS" },
                    label = { Text("Run Statements (${statements.size})") },
                    modifier = Modifier.weight(1f).testTag("chip_view_run_statements")
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ALL", "UNPAID", "PARTIAL", "PAID").forEach { status ->
                    FilterChip(
                        selected = filterStatus == status,
                        onClick = { filterStatus = status },
                        label = { Text(status, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("chip_stmt_filter_${status.lowercase()}")
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (viewMode == "MEMBERS") {
            if (aggregates.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No shareholders match your filter.", color = RsgTextMuted)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(aggregates, key = { it.member.memberId }) { row ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = RsgSurfaceCard),
                            border = BorderStroke(1.dp, RsgBorderSubtle),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectMember(row.member.memberId) }
                                .testTag("card_pd_member_agg_${row.member.memberId}")
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        RsgAvatar(name = row.member.name, avatarColorHex = row.member.avatarColorHex, photoPath = null, size = 38.dp)
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(row.member.name, fontWeight = FontWeight.Bold, color = RsgTextPrimary)
                                            Text("${row.member.memberId} • ${row.member.userRole.displayName}", style = MaterialTheme.typography.bodySmall, color = RsgTextMuted)
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("${String.format(Locale.US, "%.2f", row.investmentPercentage)}%", fontWeight = FontWeight.Bold, color = RsgCyanGlow)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(Icons.Default.ChevronRight, contentDescription = "Open Member Profit Details", tint = RsgGoldPrimary)
                                    }
                                }

                                HorizontalDivider(color = RsgBorderSubtle)

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    StmtMetric("Investment", SecurityUtils.formatCurrency(row.totalInvestmentAmount, currency))
                                    StmtMetric("Earned", SecurityUtils.formatCurrency(row.totalProfitEarned, currency), RsgGoldPrimary)
                                    StmtMetric("Paid", SecurityUtils.formatCurrency(row.totalProfitPaid, currency), RsgEmeraldGlow)
                                    StmtMetric("Due", SecurityUtils.formatCurrency(row.remainingProfitPayable, currency), RsgCoralGlow)
                                }
                                Text(
                                    text = "Latest Distribution Date: ${row.latestDistributionDate.ifBlank { "No payouts yet" }} • Tap for full ledger & statement",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RsgTextMuted
                                )
                            }
                        }
                    }
                }
            }
        } else {
            if (statements.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (isGeneralMember) "You have no approved profit distribution statement yet." else "No shareholder profit statements match the filter.",
                        color = RsgTextMuted
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(statements, key = { "${it.runCode}_${it.memberId}" }) { stmt ->
                        val runIsApproved = stmt.runCode.uppercase() in approvedRunCodes
                        Card(
                            colors = CardDefaults.cardColors(containerColor = RsgSurfaceCard),
                            border = BorderStroke(1.dp, RsgBorderSubtle),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectMember(stmt.memberId) }
                                .testTag("card_pd_stmt_${stmt.memberId}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        RsgAvatar(name = stmt.memberName, avatarColorHex = "#06B6D4", photoPath = null, size = 38.dp)
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(stmt.memberName, fontWeight = FontWeight.Bold, color = RsgTextPrimary)
                                            Text("${stmt.memberId} • ${stmt.runCode}", style = MaterialTheme.typography.bodySmall, color = RsgTextMuted)
                                        }
                                    }
                                    StatusBadgeChip(stmt.paymentStatus)
                                }

                                Spacer(modifier = Modifier.height(12.dp))
                                HorizontalDivider(color = RsgBorderSubtle)
                                Spacer(modifier = Modifier.height(10.dp))

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    StmtMetric("Deposited Inv.", SecurityUtils.formatCurrency(stmt.eligibleInvestment, currency))
                                    StmtMetric("Share %", "${String.format(Locale.US, "%.2f", stmt.investmentPercentage)}%")
                                    StmtMetric("Entitled", SecurityUtils.formatCurrency(stmt.effectiveEntitlement, currency), RsgGoldPrimary)
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    StmtMetric("Total Paid", SecurityUtils.formatCurrency(stmt.totalPaid, currency), RsgEmeraldGlow)
                                    StmtMetric("Remaining Due", SecurityUtils.formatCurrency(stmt.remainingPayable, currency), RsgCoralGlow)
                                    StmtMetric("Last Paid", stmt.lastPaymentDate.ifBlank { "None" })
                                }

                                if (stmt.adjustmentAmount != 0.0) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Adjustment: ${if (stmt.adjustmentAmount > 0) "+" else ""}${SecurityUtils.formatCurrency(stmt.adjustmentAmount, currency)} (${stmt.adjustmentReason})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = RsgCyanGlow
                                    )
                                }

                                if (isSuperOrFinanceAdmin && (stmt.remainingPayable > 0.001 || isSuperAdmin)) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (runIsApproved && stmt.remainingPayable > 0.001) {
                                            Button(
                                                onClick = { onQuickPay(stmt) },
                                                colors = ButtonDefaults.buttonColors(containerColor = RsgGoldPrimary),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("btn_quick_pay_${stmt.memberId}")
                                            ) {
                                                Icon(Icons.Default.Payments, contentDescription = null, tint = Color(0xFF0A0B0E), modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Pay Profit", color = Color(0xFF0A0B0E), fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        if (isSuperAdmin) {
                                            OutlinedButton(
                                                onClick = { onOpenAdjust(stmt) },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("btn_adjust_stmt_${stmt.memberId}")
                                            ) {
                                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Adjust", fontWeight = FontWeight.Bold)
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
    }
}

@Composable
private fun MemberProfitDetailView(
    aggregate: MemberProfitAggregateRow,
    uiState: RsgUiState,
    isSuperAdmin: Boolean,
    isSuperOrFinanceAdmin: Boolean,
    onBack: () -> Unit,
    onQuickPay: (ShareholderStatementEntity) -> Unit,
    onOpenAdjust: (ShareholderStatementEntity) -> Unit,
    onOpenReceipt: (ProfitPaymentEntity) -> Unit,
    onExportReport: (ProfitDistributionReportType, String) -> Unit
) {
    BackHandler { onBack() }

    val member = aggregate.member
    val currency = uiState.settings.currencySymbol
    val approvedRunCodes = remember(uiState.pdRuns) {
        uiState.pdRuns.filter { !it.isDeleted && it.isApproved }.map { it.runCode.uppercase() }.toSet()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onBack, modifier = Modifier.testTag("btn_pd_member_detail_back")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = RsgGoldPrimary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Back to Shareholders", color = RsgGoldPrimary, fontWeight = FontWeight.Bold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilledTonalButton(
                        onClick = { onExportReport(ProfitDistributionReportType.INDIVIDUAL_STATEMENT, "PDF") },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("btn_member_detail_pdf")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = "Download PDF", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("PDF", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = { onExportReport(ProfitDistributionReportType.INDIVIDUAL_STATEMENT, "SHARE") },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("btn_member_detail_share")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Share Statement", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Member Profile & Financial Summary Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = RsgSurfaceElevated),
                border = BorderStroke(1.dp, RsgGoldPrimary.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("card_pd_member_detail_${member.memberId}")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RsgAvatar(name = member.name, avatarColorHex = member.avatarColorHex, photoPath = null, size = 48.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(member.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = RsgTextPrimary)
                            Text("${member.memberId} • ${member.userRole.displayName} • ${member.status}", style = MaterialTheme.typography.bodySmall, color = RsgGoldPrimary)
                            Text("Mobile: ${member.mobile} • Joined: ${member.joinDate}", style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
                        }
                    }

                    HorizontalDivider(color = RsgBorderSubtle)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        MetricItem("Eligible Investment", SecurityUtils.formatCurrency(aggregate.totalInvestmentAmount, currency), RsgCyanGlow)
                        MetricItem("Live Share %", "${String.format(Locale.US, "%.2f", aggregate.investmentPercentage)}%", RsgGoldPrimary)
                    }
                    if (aggregate.excludedInvestmentAmount > 0.0) {
                        Text(
                            text = "Excluded/Withdrawn Contributions: ${SecurityUtils.formatCurrency(aggregate.excludedInvestmentAmount, currency)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = RsgTextMuted
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        StmtMetric("Accumulated Profit", SecurityUtils.formatCurrency(aggregate.totalProfitEarned, currency), RsgGoldPrimary)
                        StmtMetric("Total Paid", SecurityUtils.formatCurrency(aggregate.totalProfitPaid, currency), RsgEmeraldGlow)
                        StmtMetric("Remaining", SecurityUtils.formatCurrency(aggregate.remainingProfitPayable, currency), RsgCoralGlow)
                    }
                }
            }
        }

        // Previous Distributions History
        item {
            Text(
                text = "Distribution Statements (${aggregate.statements.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = RsgTextPrimary
            )
        }
        if (aggregate.statements.isEmpty()) {
            item { Text("No approved profit distributions recorded yet.", color = RsgTextMuted, style = MaterialTheme.typography.bodySmall) }
        } else {
            items(aggregate.statements, key = { "${it.runCode}_${it.memberId}" }) { stmt ->
                val runApproved = stmt.runCode.uppercase() in approvedRunCodes
                Card(
                    colors = CardDefaults.cardColors(containerColor = RsgSurfaceCard),
                    border = BorderStroke(1.dp, RsgBorderSubtle),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${stmt.runCode} • Share ${String.format(Locale.US, "%.2f", stmt.investmentPercentage)}%", fontWeight = FontWeight.Bold, color = RsgTextPrimary)
                            StatusBadgeChip(stmt.paymentStatus)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            StmtMetric("Snapshot Inv.", SecurityUtils.formatCurrency(stmt.eligibleInvestment, currency))
                            StmtMetric("Entitled", SecurityUtils.formatCurrency(stmt.effectiveEntitlement, currency), RsgGoldPrimary)
                            StmtMetric("Paid", SecurityUtils.formatCurrency(stmt.totalPaid, currency), RsgEmeraldGlow)
                            StmtMetric("Due", SecurityUtils.formatCurrency(stmt.remainingPayable, currency), RsgCoralGlow)
                        }
                        if (isSuperOrFinanceAdmin && (stmt.remainingPayable > 0.001 || isSuperAdmin)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (runApproved && stmt.remainingPayable > 0.001) {
                                    Button(
                                        onClick = { onQuickPay(stmt) },
                                        colors = ButtonDefaults.buttonColors(containerColor = RsgGoldPrimary),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Pay Profit", color = Color(0xFF0A0B0E), fontWeight = FontWeight.Bold) }
                                }
                                if (isSuperAdmin) {
                                    OutlinedButton(
                                        onClick = { onOpenAdjust(stmt) },
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Adjust") }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Investment History
        item {
            Text(
                text = "Deposited Investment History (${aggregate.investmentsHistory.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = RsgTextPrimary
            )
        }
        items(aggregate.investmentsHistory.take(15), key = { it.id }) { contrib ->
            Card(
                colors = CardDefaults.cardColors(containerColor = RsgSurfaceCard),
                border = BorderStroke(1.dp, RsgBorderSubtle),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(contrib.description.ifBlank { "Capital Deposit" }, fontWeight = FontWeight.Medium, color = RsgTextPrimary)
                        Text("${contrib.date} • Status: ${contrib.status}", style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
                    }
                    Text(SecurityUtils.formatCurrency(contrib.amount, currency), fontWeight = FontWeight.Bold, color = RsgCyanGlow)
                }
            }
        }

        // Payment History
        item {
            Text(
                text = "Profit Payment History (${aggregate.paymentHistory.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = RsgTextPrimary
            )
        }
        if (aggregate.paymentHistory.isEmpty()) {
            item { Text("No payouts recorded for this shareholder yet.", color = RsgTextMuted, style = MaterialTheme.typography.bodySmall) }
        } else {
            items(aggregate.paymentHistory, key = { it.paymentCode }) { pay ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = RsgSurfaceCard),
                    border = BorderStroke(1.dp, RsgBorderSubtle),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${pay.paymentCode} • ${pay.runCode} • ${pay.paymentMethod}", fontWeight = FontWeight.Bold, color = RsgTextPrimary)
                            Text("Date: ${pay.paymentDate} • Receipt: ${pay.receiptNumber.ifBlank { "N/A" }}", style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(SecurityUtils.formatCurrency(pay.amountPaid, currency), fontWeight = FontWeight.Bold, color = RsgEmeraldGlow)
                            if (pay.isApproved && !pay.isAdjustment) {
                                TextButton(onClick = { onOpenReceipt(pay) }, contentPadding = PaddingValues(0.dp)) {
                                    Text("Receipt", color = RsgGoldPrimary, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
