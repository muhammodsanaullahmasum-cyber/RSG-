package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.theme.*
import com.example.viewmodel.RsgUiState

@Composable
internal fun GroupFundTabContent(
    uiState: RsgUiState,
    isSuperAdmin: Boolean,
    isSuperOrFinanceAdmin: Boolean,
    onOpenTransaction: () -> Unit,
    onApproveOrRejectSpend: (txCode: String, approve: Boolean) -> Unit,
    onExportReport: (ProfitDistributionReportType, String) -> Unit
) {
    val entries = uiState.pdGroupLedger.filter { !it.isDeleted }
    val summary = uiState.pdSummary
    val currency = uiState.settings.currencySymbol

    Column(modifier = Modifier.fillMaxSize()) {
        Card(
            colors = CardDefaults.cardColors(containerColor = RsgSurfaceElevated),
            border = BorderStroke(1.dp, RsgEmeraldGlow.copy(alpha = 0.45f)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("card_pd_group_fund_summary")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("RSG Group Fund Reserve (38%)", fontWeight = FontWeight.Bold, color = RsgEmeraldGlow)
                        Text("Accumulates unused 38% allocations; never auto-distributed.", style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = { onExportReport(ProfitDistributionReportType.GROUP_LEDGER, "PDF") },
                            modifier = Modifier.testTag("btn_export_group_pdf")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = "Group Fund PDF", tint = RsgGoldPrimary)
                        }
                        IconButton(
                            onClick = { onExportReport(ProfitDistributionReportType.GROUP_LEDGER, "EXCEL") },
                            modifier = Modifier.testTag("btn_export_group_excel")
                        ) {
                            Icon(Icons.Default.TableChart, contentDescription = "Group Fund Excel", tint = RsgEmeraldGlow)
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StmtMetric("Opening Bal.", SecurityUtils.formatCurrency(summary.groupOpeningBalance, currency))
                    StmtMetric("38% Received", SecurityUtils.formatCurrency(summary.groupTotalMoneyReceived, currency), RsgEmeraldGlow)
                    StmtMetric("Used/Spent", SecurityUtils.formatCurrency(summary.totalGroupSpent, currency), RsgRoseGlow)
                }
                HorizontalDivider(color = RsgBorderSubtle)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Available Group Fund Balance", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = RsgTextPrimary)
                    Text(
                        SecurityUtils.formatCurrency(summary.groupLedgerBalance, currency),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = RsgGoldPrimary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (isSuperOrFinanceAdmin) {
            Button(
                onClick = onOpenTransaction,
                colors = ButtonDefaults.buttonColors(containerColor = RsgEmeraldGlow),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("btn_record_group_tx")
            ) {
                Icon(Icons.Default.AddBusiness, contentDescription = null, tint = Color(0xFF0A0B0E))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Record Group Fund Transaction", fontWeight = FontWeight.Bold, color = Color(0xFF0A0B0E))
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        FundLedgerEntryList(
            entries = entries,
            currency = currency,
            isSuperAdmin = isSuperAdmin,
            emptyText = "No Group Fund (38%) ledger entries recorded yet.",
            onApproveOrReject = onApproveOrRejectSpend
        )
    }
}

@Composable
internal fun WelfareFundTabContent(
    uiState: RsgUiState,
    isSuperAdmin: Boolean,
    isSuperOrFinanceAdmin: Boolean,
    onOpenTransaction: () -> Unit,
    onApproveOrRejectSpend: (txCode: String, approve: Boolean) -> Unit,
    onExportReport: (ProfitDistributionReportType, String) -> Unit
) {
    val entries = uiState.pdWelfareLedger.filter { !it.isDeleted }
    val summary = uiState.pdSummary
    val currency = uiState.settings.currencySymbol

    Column(modifier = Modifier.fillMaxSize()) {
        Card(
            colors = CardDefaults.cardColors(containerColor = RsgSurfaceElevated),
            border = BorderStroke(1.dp, RsgRoseGlow.copy(alpha = 0.45f)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("card_pd_welfare_fund_summary")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("RSG Human Welfare Fund (2%)", fontWeight = FontWeight.Bold, color = RsgRoseGlow)
                        Text("Donations, humanitarian aid, medical & emergency relief only.", style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = { onExportReport(ProfitDistributionReportType.WELFARE_FUND, "PDF") },
                            modifier = Modifier.testTag("btn_export_welfare_pdf")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = "Welfare Fund PDF", tint = RsgGoldPrimary)
                        }
                        IconButton(
                            onClick = { onExportReport(ProfitDistributionReportType.WELFARE_FUND, "EXCEL") },
                            modifier = Modifier.testTag("btn_export_welfare_excel")
                        ) {
                            Icon(Icons.Default.TableChart, contentDescription = "Welfare Fund Excel", tint = RsgRoseGlow)
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StmtMetric("Opening Bal.", SecurityUtils.formatCurrency(summary.welfareOpeningBalance, currency))
                    StmtMetric("2% Received", SecurityUtils.formatCurrency(summary.totalWelfareReceived, currency), RsgEmeraldGlow)
                    StmtMetric("Aid Disbursed", SecurityUtils.formatCurrency(summary.totalWelfareSpent, currency), RsgRoseGlow)
                }
                HorizontalDivider(color = RsgBorderSubtle)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Available Human Welfare Balance", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = RsgTextPrimary)
                    Text(
                        SecurityUtils.formatCurrency(summary.welfareLedgerBalance, currency),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = RsgGoldPrimary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (isSuperOrFinanceAdmin) {
            Button(
                onClick = onOpenTransaction,
                colors = ButtonDefaults.buttonColors(containerColor = RsgRoseGlow),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("btn_record_welfare_tx")
            ) {
                Icon(Icons.Default.VolunteerActivism, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Record Welfare / Humanitarian Aid", fontWeight = FontWeight.Bold, color = Color.White)
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        FundLedgerEntryList(
            entries = entries,
            currency = currency,
            isSuperAdmin = isSuperAdmin,
            emptyText = "No Human Welfare Fund (2%) entries recorded yet.",
            onApproveOrReject = onApproveOrRejectSpend
        )
    }
}

@Composable
private fun FundLedgerEntryList(
    entries: List<LedgerEntryItem>,
    currency: String,
    isSuperAdmin: Boolean,
    emptyText: String,
    onApproveOrReject: (txCode: String, approve: Boolean) -> Unit
) {
    if (entries.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(emptyText, color = RsgTextMuted)
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(entries, key = { it.txCode }) { entry ->
                val isInflow = entry.type.equals("ALLOCATION", ignoreCase = true) ||
                    entry.type.equals("ADDITION", ignoreCase = true) ||
                    (entry.type.equals("ADJUSTMENT", ignoreCase = true) && entry.amount >= 0.0)
                val isPending = entry.approvalStatus.equals(ProfitDistributionConstants.STATUS_PENDING, ignoreCase = true)

                Card(
                    colors = CardDefaults.cardColors(containerColor = RsgSurfaceCard),
                    border = BorderStroke(1.dp, RsgBorderSubtle),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_ledger_${entry.txCode}")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(entry.txCode, fontWeight = FontWeight.Bold, color = if (isInflow) RsgEmeraldGlow else RsgRoseGlow)
                                StatusBadgeChip(entry.approvalStatus)
                                if (entry.syncStatus != ProfitDistributionConstants.SYNC_SYNCED) {
                                    SyncBadgeChip(entry.syncStatus)
                                }
                            }
                            Text(
                                text = "${if (isInflow) "+" else "-"}${SecurityUtils.formatCurrency(kotlin.math.abs(entry.amount), currency)}",
                                fontWeight = FontWeight.Bold,
                                color = if (isInflow) RsgEmeraldGlow else RsgRoseGlow,
                                fontSize = 15.sp
                            )
                        }
                        Text(
                            text = "Category: ${entry.category.replace("_", " ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = RsgCyanGlow,
                            fontWeight = FontWeight.Medium
                        )
                        Text(entry.description, style = MaterialTheme.typography.bodyMedium, color = RsgTextPrimary)
                        if (entry.recipientOrTarget.isNotBlank() || entry.documentRef.isNotBlank()) {
                            Text(
                                text = "Recipient/Target: ${entry.recipientOrTarget.ifBlank { "N/A" }} • Ref: ${entry.documentRef.ifBlank { "N/A" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = RsgGoldPrimary
                            )
                        }
                        Text(
                            text = "Date: ${entry.date} • By: ${entry.addedBy}${if (entry.approvedBy.isNotBlank()) " • Approved: ${entry.approvedBy}" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = RsgTextMuted
                        )

                        if (isPending && isSuperAdmin) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onApproveOrReject(entry.txCode, true) },
                                    colors = ButtonDefaults.buttonColors(containerColor = RsgEmeraldGlow),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("btn_approve_ledger_${entry.txCode}")
                                ) {
                                    Text("Approve", color = Color(0xFF0A0B0E), fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { onApproveOrReject(entry.txCode, false) },
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Reject", color = RsgRoseGlow, fontWeight = FontWeight.Bold)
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
internal fun PaymentsTabContent(
    uiState: RsgUiState,
    currentUser: MemberEntity?,
    isSuperAdmin: Boolean,
    isSuperOrFinanceAdmin: Boolean,
    onOpenPayment: () -> Unit,
    onApproveOrRejectPayment: (String, Boolean) -> Unit,
    onOpenReceipt: (ProfitPaymentEntity) -> Unit,
    onOpenReverse: (ProfitPaymentEntity) -> Unit
) {
    var filterStatus by rememberSaveable { mutableStateOf("ALL") }
    val isGeneralMember = currentUser?.userRole == UserRole.MEMBER
    val currency = uiState.settings.currencySymbol

    val payments = uiState.pdPayments.filter { p ->
        val matchesUser = if (isGeneralMember) p.memberId.equals(currentUser?.memberId, ignoreCase = true) else true
        val matchesFilter = when (filterStatus) {
            "APPROVED" -> p.isApproved && !p.isAdjustment
            "PENDING" -> p.isPending
            "REVERSED" -> p.isAdjustment
            else -> true
        }
        !p.isDeleted && matchesUser && matchesFilter
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (isSuperOrFinanceAdmin) {
            Button(
                onClick = onOpenPayment,
                colors = ButtonDefaults.buttonColors(containerColor = RsgGoldPrimary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("btn_record_profit_payment")
            ) {
                Icon(Icons.Default.Payment, contentDescription = null, tint = Color(0xFF0A0B0E))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Record Profit Payout (Cash Out)", fontWeight = FontWeight.Bold, color = Color(0xFF0A0B0E))
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("ALL", "APPROVED", "PENDING", "REVERSED").forEach { status ->
                FilterChip(
                    selected = filterStatus == status,
                    onClick = { filterStatus = status },
                    label = { Text(status, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("chip_pay_filter_${status.lowercase()}")
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        if (payments.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No profit payout payments match the filter.", color = RsgTextMuted)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(payments, key = { it.paymentCode }) { p ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = RsgSurfaceCard),
                        border = BorderStroke(1.dp, RsgBorderSubtle),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("card_pd_payment_${p.paymentCode}")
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
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(p.paymentCode, fontWeight = FontWeight.Bold, color = RsgGoldPrimary)
                                    StatusBadgeChip(if (p.isAdjustment) "ADJUSTMENT" else p.approvalStatus)
                                    if (p.syncStatus != ProfitDistributionConstants.SYNC_SYNCED) {
                                        SyncBadgeChip(p.syncStatus)
                                    }
                                }
                                Text(
                                    text = SecurityUtils.formatCurrency(p.amountPaid, currency),
                                    fontWeight = FontWeight.Bold,
                                    color = if (p.amountPaid < 0.0) RsgRoseGlow else RsgEmeraldGlow,
                                    fontSize = 16.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Recipient: ${p.memberName} (${p.memberId}) • ${p.runCode}", style = MaterialTheme.typography.bodyMedium, color = RsgTextPrimary, fontWeight = FontWeight.Medium)
                            Text("Date: ${p.paymentDate} • Method: ${p.paymentMethod}", style = MaterialTheme.typography.bodySmall, color = RsgTextMuted)
                            if (p.receiptNumber.isNotBlank() || p.transactionId.isNotBlank()) {
                                Text(
                                    "Receipt #: ${p.receiptNumber.ifBlank { "N/A" }} • Tx Ref: ${p.transactionId.ifBlank { "N/A" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = RsgCyanGlow
                                )
                            }
                            if (p.notes.isNotBlank()) {
                                Text("Notes: ${p.notes}", style = MaterialTheme.typography.bodySmall, color = RsgTextMuted)
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (p.isPending && isSuperAdmin) {
                                    Button(
                                        onClick = { onApproveOrRejectPayment(p.paymentCode, true) },
                                        colors = ButtonDefaults.buttonColors(containerColor = RsgEmeraldGlow),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("btn_approve_payment_${p.paymentCode}")
                                    ) {
                                        Text("Approve", color = Color(0xFF0A0B0E), fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = { onApproveOrRejectPayment(p.paymentCode, false) },
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("btn_reject_payment_${p.paymentCode}")
                                    ) {
                                        Text("Reject", color = RsgRoseGlow, fontWeight = FontWeight.Bold)
                                    }
                                }
                                if (p.isApproved && !p.isAdjustment) {
                                    OutlinedButton(
                                        onClick = { onOpenReceipt(p) },
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("btn_open_receipt_${p.paymentCode}")
                                    ) {
                                        Icon(Icons.Default.Receipt, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Receipt")
                                    }
                                    if (isSuperAdmin && p.amountPaid > 0.0) {
                                        OutlinedButton(
                                            onClick = { onOpenReverse(p) },
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.testTag("btn_reverse_payment_${p.paymentCode}")
                                        ) {
                                            Text("Reverse", color = RsgRoseGlow)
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
internal fun LedgerTabContent(uiState: RsgUiState) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var typeFilter by rememberSaveable { mutableStateOf("ALL") }
    var fromDate by rememberSaveable { mutableStateOf("") }
    var toDate by rememberSaveable { mutableStateOf("") }
    val currency = uiState.settings.currencySymbol

    val filtered = remember(uiState.pdLedger, searchQuery, typeFilter, fromDate, toDate) {
        uiState.pdLedger.filter { entry ->
            val q = searchQuery.trim()
            val matchesQ = q.isBlank() ||
                entry.txId.contains(q, ignoreCase = true) ||
                entry.runCode.contains(q, ignoreCase = true) ||
                entry.memberId.contains(q, ignoreCase = true) ||
                entry.description.contains(q, ignoreCase = true) ||
                entry.userName.contains(q, ignoreCase = true)
            val matchesType = when (typeFilter) {
                "ALLOCATION" -> entry.transactionType.contains("ALLOCATION", ignoreCase = true)
                "PAYOUT" -> entry.transactionType.contains("PAYMENT", ignoreCase = true)
                "GROUP" -> entry.transactionType.contains("GROUP", ignoreCase = true)
                "WELFARE" -> entry.transactionType.contains("WELFARE", ignoreCase = true)
                "ADJUST" -> entry.transactionType.contains("ADJUST", ignoreCase = true) || entry.transactionType.contains("REVERSAL", ignoreCase = true)
                else -> true
            }
            val matchesFrom = fromDate.isBlank() || entry.date >= fromDate.trim()
            val matchesTo = toDate.isBlank() || entry.date <= toDate.trim()
            !entry.isDeleted && matchesQ && matchesType && matchesFrom && matchesTo
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search immutable ledger by Tx ID, Run, Member, User...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = RsgGoldPrimary) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_pd_ledger_search")
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = fromDate,
                onValueChange = { fromDate = it },
                label = { Text("From (YYYY-MM-DD)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = toDate,
                onValueChange = { toDate = it },
                label = { Text("To (YYYY-MM-DD)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("ALL", "ALLOCATION", "PAYOUT", "GROUP", "WELFARE", "ADJUST").forEach { t ->
                FilterChip(
                    selected = typeFilter == t,
                    onClick = { typeFilter = t },
                    label = { Text(t.take(5), style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Immutable Audit Ledger (${filtered.size} entries)",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = RsgGoldPrimary
        )
        Spacer(modifier = Modifier.height(6.dp))

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No immutable profit ledger records match your filters.", color = RsgTextMuted)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.txId }) { item ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = RsgSurfaceCard),
                        border = BorderStroke(1.dp, RsgBorderSubtle),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("card_pd_immutable_${item.txId}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(item.txId, fontWeight = FontWeight.Bold, color = RsgCyanGlow)
                                    StatusBadgeChip(item.approvalStatus)
                                    if (item.syncStatus != ProfitDistributionConstants.SYNC_SYNCED) {
                                        SyncBadgeChip(item.syncStatus)
                                    }
                                }
                                Text(
                                    SecurityUtils.formatCurrency(item.amount, currency),
                                    fontWeight = FontWeight.Bold,
                                    color = RsgGoldPrimary
                                )
                            }
                            Text(
                                text = "${item.transactionType.replace("_", " ")}${if (item.runCode.isNotBlank()) " • ${item.runCode}" else ""}${if (item.memberId.isNotBlank()) " • ${item.memberId}" else ""}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = RsgTextPrimary
                            )
                            Text(item.description, style = MaterialTheme.typography.bodySmall, color = RsgTextSecondary)
                            Text(
                                text = "By: ${item.userName} (${item.userId}) • ${item.dateTime}",
                                style = MaterialTheme.typography.labelSmall,
                                color = RsgTextMuted
                            )
                            if (item.auditHistory.isNotBlank()) {
                                Text(
                                    text = "Audit: ${item.auditHistory}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RsgEmeraldGlow
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ReportsTabContent(
    uiState: RsgUiState,
    currentUser: MemberEntity?,
    onFeedback: (String, Boolean) -> Unit
) {
    val context = LocalContext.current
    val isGeneralMember = currentUser?.userRole == UserRole.MEMBER
    val memberOptions = remember(uiState.pdStatements) {
        uiState.pdStatements
            .filter { !it.isDeleted }
            .distinctBy { it.memberId.uppercase() }
            .sortedBy { it.memberName }
    }
    var selectedMemberFilter by rememberSaveable { mutableStateOf("") }
    var memberDropdownExpanded by remember { mutableStateOf(false) }

    val effectiveMemberScope = if (isGeneralMember) {
        currentUser?.memberId
    } else {
        selectedMemberFilter.takeIf { it.isNotBlank() }
    }

    val visibleReportTypes = if (isGeneralMember) {
        listOf(
            ProfitDistributionReportType.INDIVIDUAL_STATEMENT,
            ProfitDistributionReportType.PAYMENT_HISTORY
        )
    } else {
        ProfitDistributionReportType.entries
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (!isGeneralMember && memberOptions.isNotEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = RsgSurfaceCard),
                border = BorderStroke(1.dp, RsgBorderSubtle),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Shareholder Scope Filter",
                            style = MaterialTheme.typography.labelMedium,
                            color = RsgGoldPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (selectedMemberFilter.isBlank()) {
                                "All Shareholders Combined"
                            } else {
                                val name = memberOptions.find { it.memberId == selectedMemberFilter }?.memberName ?: ""
                                "$name ($selectedMemberFilter)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = RsgTextPrimary
                        )
                    }
                    Box {
                        OutlinedButton(
                            onClick = { memberDropdownExpanded = true },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("btn_report_member_filter")
                        ) {
                            Icon(Icons.Default.FilterList, contentDescription = "Filter Shareholder", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Select")
                        }
                        DropdownMenu(
                            expanded = memberDropdownExpanded,
                            onDismissRequest = { memberDropdownExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("All Shareholders") },
                                onClick = {
                                    selectedMemberFilter = ""
                                    memberDropdownExpanded = false
                                }
                            )
                            memberOptions.forEach { s ->
                                DropdownMenuItem(
                                    text = { Text("${s.memberName} (${s.memberId})") },
                                    onClick = {
                                        selectedMemberFilter = s.memberId
                                        memberDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(visibleReportTypes) { type ->
                val scopedId = when (type) {
                    ProfitDistributionReportType.GROUP_LEDGER,
                    ProfitDistributionReportType.WELFARE_FUND,
                    ProfitDistributionReportType.COMPLETE_DISTRIBUTION,
                    ProfitDistributionReportType.FINANCIAL_PERIOD_SUMMARY -> if (isGeneralMember) currentUser?.memberId else null
                    else -> effectiveMemberScope
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = RsgSurfaceCard),
                    border = BorderStroke(1.dp, RsgBorderSubtle),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_pd_report_${type.name.lowercase()}")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Description,
                                contentDescription = type.title,
                                tint = RsgGoldPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = type.title,
                                    fontWeight = FontWeight.Bold,
                                    color = RsgTextPrimary,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = if (!scopedId.isNullOrBlank()) {
                                        "Scoped to Shareholder ID: $scopedId • Official RSG Logo"
                                    } else {
                                        "Full RSG Ledger Export • Official RSG Logo"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = RsgTextMuted
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    val res = ProfitDistributionReportManager.exportReportPdfToDownloads(
                                        context = context,
                                        reportType = type,
                                        uiState = uiState,
                                        selectedMemberId = scopedId
                                    )
                                    onFeedback(
                                        if (res.success) "Saved PDF: ${res.displayLocation}" else (res.errorMessage ?: "PDF export failed"),
                                        !res.success
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("btn_pd_pdf_${type.name.lowercase()}"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = "Export PDF", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("PDF", style = MaterialTheme.typography.labelMedium)
                            }

                            FilledTonalButton(
                                onClick = {
                                    val res = ProfitDistributionReportManager.exportReportExcelToDownloads(
                                        context = context,
                                        reportType = type,
                                        uiState = uiState,
                                        selectedMemberId = scopedId
                                    )
                                    onFeedback(
                                        if (res.success) "Saved Excel: ${res.displayLocation}" else (res.errorMessage ?: "Excel export failed"),
                                        !res.success
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("btn_pd_excel_${type.name.lowercase()}"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.TableChart, contentDescription = "Export Excel", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Excel", style = MaterialTheme.typography.labelMedium)
                            }

                            FilledTonalButton(
                                onClick = {
                                    val res = ProfitDistributionReportManager.exportReportCsvToDownloads(
                                        context = context,
                                        reportType = type,
                                        uiState = uiState,
                                        selectedMemberId = scopedId
                                    )
                                    onFeedback(
                                        if (res.success) "Saved CSV: ${res.displayLocation}" else (res.errorMessage ?: "CSV export failed"),
                                        !res.success
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("btn_pd_csv_${type.name.lowercase()}"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("CSV", style = MaterialTheme.typography.labelMedium)
                            }

                            OutlinedButton(
                                onClick = {
                                    val ok = ProfitDistributionReportManager.shareReport(
                                        context = context,
                                        reportType = type,
                                        asPdf = true,
                                        uiState = uiState,
                                        selectedMemberId = scopedId
                                    )
                                    if (!ok) {
                                        onFeedback("Unable to launch share sheet on this device.", true)
                                    }
                                },
                                modifier = Modifier.testTag("btn_pd_share_${type.name.lowercase()}"),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = "Share Report", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SettingsTabContent(
    uiState: RsgUiState,
    isSuperAdmin: Boolean,
    isSuperOrFinanceAdmin: Boolean,
    onSetEligibleBasis: (String) -> Unit,
    onOpenCreatePeriod: () -> Unit,
    onSyncNow: () -> Unit
) {
    val currency = uiState.settings.currencySymbol
    val periods = uiState.pdPeriods.filter { !it.isDeleted }
    val summary = uiState.pdSummary

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = RsgSurfaceElevated),
                border = BorderStroke(1.dp, RsgGoldPrimary.copy(alpha = 0.4f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = RsgGoldPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("RSG Locked Profit Policy (100%)", fontWeight = FontWeight.Bold, color = RsgTextPrimary)
                    }
                    Text("• Shareholders Allocation: 60.0% (Pro-Rata by Eligible Investment)", style = MaterialTheme.typography.bodySmall, color = RsgCyanGlow)
                    Text("• Group Fund Reserve: 38.0% (Accumulates for authorized RSG activities)", style = MaterialTheme.typography.bodySmall, color = RsgEmeraldGlow)
                    Text("• Human Welfare Fund: 2.0% (Dedicated humanitarian & relief fund)", style = MaterialTheme.typography.bodySmall, color = RsgRoseGlow)
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = RsgSurfaceCard),
                border = BorderStroke(1.dp, RsgBorderSubtle),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Default Eligible Investment Basis", fontWeight = FontWeight.Bold, color = RsgGoldPrimary)
                    Text(
                        text = "Excludes withdrawn, reversed, and rejected contributions automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = RsgTextMuted
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = uiState.pdEligibleInvestmentBasis == ProfitDistributionConstants.BASIS_VERIFIED_DEPOSITED,
                            onClick = { if (isSuperOrFinanceAdmin) onSetEligibleBasis(ProfitDistributionConstants.BASIS_VERIFIED_DEPOSITED) },
                            label = { Text("Verified Deposited", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.weight(1f).testTag("btn_setting_basis_verified")
                        )
                        FilterChip(
                            selected = uiState.pdEligibleInvestmentBasis == ProfitDistributionConstants.BASIS_ALL_DEPOSITED,
                            onClick = { if (isSuperOrFinanceAdmin) onSetEligibleBasis(ProfitDistributionConstants.BASIS_ALL_DEPOSITED) },
                            label = { Text("All Non-Withdrawn", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.weight(1f).testTag("btn_setting_basis_all")
                        )
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = RsgSurfaceCard),
                border = BorderStroke(1.dp, RsgBorderSubtle),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Offline Queue & Cloud Sync", fontWeight = FontWeight.Bold, color = RsgCyanGlow)
                            Text(
                                text = "Pending Sync: ${summary.pendingSyncCount} • Conflicts: ${summary.conflictSyncCount}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (summary.conflictSyncCount > 0) RsgRoseGlow else RsgTextMuted
                            )
                        }
                        Button(
                            onClick = onSyncNow,
                            colors = ButtonDefaults.buttonColors(containerColor = RsgCyanGlow),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("btn_pd_sync_now")
                        ) {
                            Icon(Icons.Default.Sync, contentDescription = "Sync Now", tint = Color(0xFF0A0B0E), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sync Now", color = Color(0xFF0A0B0E), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Accounting Periods (${periods.size})", fontWeight = FontWeight.Bold, color = RsgTextPrimary, style = MaterialTheme.typography.titleMedium)
                if (isSuperOrFinanceAdmin) {
                    Button(
                        onClick = onOpenCreatePeriod,
                        colors = ButtonDefaults.buttonColors(containerColor = RsgGoldPrimary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("btn_open_create_period")
                    ) {
                        Icon(Icons.Default.DateRange, contentDescription = null, tint = Color(0xFF0A0B0E), modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New Period", color = Color(0xFF0A0B0E), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (periods.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = RsgSurfaceCard),
                    border = BorderStroke(1.dp, RsgBorderSubtle),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No formal accounting periods configured yet. You can still run ad-hoc distributions or add a period above.",
                        style = MaterialTheme.typography.bodySmall,
                        color = RsgTextMuted,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(periods, key = { it.periodCode }) { period ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = RsgSurfaceCard),
                    border = BorderStroke(1.dp, RsgBorderSubtle),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${period.periodCode}: ${period.title}", fontWeight = FontWeight.Bold, color = RsgTextPrimary)
                            StatusBadgeChip(period.status)
                        }
                        Text(
                            "Dates: ${period.startDate} → ${period.endDate} • Source: ${period.profitSource}",
                            style = MaterialTheme.typography.bodySmall,
                            color = RsgTextMuted
                        )
                        Text(
                            "Verified Net Profit: ${SecurityUtils.formatCurrency(period.verifiedNetProfit, currency)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = RsgGoldPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun StatusBadgeChip(status: String) {
    val bgColor = when (status.uppercase()) {
        "APPROVED", "PAID", "DISTRIBUTED", "SYNCED", "READY" -> RsgEmeraldGlow
        "FINANCIAL_VERIFIED", "OPEN" -> RsgCyanGlow
        "PENDING", "PENDING_APPROVAL", "PARTIAL", "DRAFT" -> RsgGoldPrimary
        "ADJUSTMENT" -> RsgSkyGlow
        else -> RsgRoseGlow
    }
    Badge(containerColor = bgColor) {
        Text(
            text = status.replace("_", " ").uppercase(),
            color = Color(0xFF0A0B0E),
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        )
    }
}

@Composable
internal fun SyncBadgeChip(syncStatus: String) {
    val bg = if (syncStatus == ProfitDistributionConstants.SYNC_CONFLICT) RsgRoseGlow else RsgGoldWarm
    Badge(containerColor = bg) {
        Text(
            text = if (syncStatus == ProfitDistributionConstants.SYNC_CONFLICT) "CONFLICT" else "PENDING SYNC",
            color = Color(0xFF0A0B0E),
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
        )
    }
}

@Composable
internal fun MetricItem(label: String, value: String, color: Color = RsgTextPrimary) {
    Column {
        Text(label, style = MaterialTheme.typography.bodySmall, color = RsgTextMuted)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
internal fun StmtMetric(label: String, value: String, color: Color = RsgTextPrimary) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = color)
    }
}
