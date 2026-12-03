package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.theme.*
import com.example.viewmodel.RsgUiState
import java.util.Locale

@Composable
internal fun CreateDistributionRunDialog(
    uiState: RsgUiState,
    isSuperAdmin: Boolean,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onCreate: (
        title: String,
        netProfit: Double,
        basis: String,
        approveNow: Boolean,
        periodCode: String,
        profitSource: String,
        saveAsDraft: Boolean,
        submitForApproval: Boolean
    ) -> Unit
) {
    val activePeriods = remember(uiState.pdPeriods) {
        uiState.pdPeriods.filter { !it.isDeleted }
    }
    var step by rememberSaveable { mutableStateOf(1) }
    var selectedPeriodCode by rememberSaveable {
        mutableStateOf(activePeriods.firstOrNull { it.status == "OPEN" }?.periodCode ?: activePeriods.firstOrNull()?.periodCode ?: "")
    }
    var selectedSource by rememberSaveable { mutableStateOf("CONSOLIDATED") }
    var title by rememberSaveable {
        mutableStateOf(
            activePeriods.firstOrNull { it.periodCode == selectedPeriodCode }?.let { "${it.title} Distribution" }
                ?: "Authorized Net Profit Distribution"
        )
    }
    val autoSuggestedProfit = remember(uiState.verifiedAvailableNetProfit, selectedPeriodCode, selectedSource, activePeriods) {
        val periodMatched = activePeriods.find { it.periodCode == selectedPeriodCode }
        when {
            periodMatched != null && periodMatched.verifiedNetProfit > 0.0 -> periodMatched.verifiedNetProfit
            else -> uiState.verifiedAvailableNetProfit
        }
    }
    var netProfitStr by rememberSaveable {
        mutableStateOf(
            if (autoSuggestedProfit > 0.0) String.format(Locale.US, "%.2f", autoSuggestedProfit) else ""
        )
    }
    var selectedBasis by rememberSaveable { mutableStateOf(uiState.pdEligibleInvestmentBasis) }
    var executionMode by rememberSaveable {
        mutableStateOf(if (isSuperAdmin) "APPROVE" else "SUBMIT")
    }
    var periodMenuExpanded by remember { mutableStateOf(false) }

    val parsedProfit = netProfitStr.toDoubleOrNull() ?: 0.0
    val preview = remember(parsedProfit) { ProfitDistributionCalculator.calculateBreakdown(parsedProfit) }

    val (eligibleContribs, excludedContribs) = remember(uiState.fundContributions, selectedBasis) {
        ProfitDistributionCalculator.filterEligibleContributions(uiState.fundContributions, selectedBasis)
    }
    val memberInvestments = remember(uiState.members, eligibleContribs) {
        uiState.members.filter { it.isActive }.map { m ->
            val sum = eligibleContribs
                .filter { it.memberId.equals(m.memberId, ignoreCase = true) }
                .sumOf { it.amount }
            m.memberId to sum
        }
    }
    val totalEligibleInvestment = memberInvestments.sumOf { it.second }
    val excludedTotal = excludedContribs.sumOf { it.amount }
    val previewAllocations = remember(preview.shareholderAllocation, memberInvestments) {
        ProfitDistributionCalculator.calculateShareholderAllocations(
            shareholderAllocation = preview.shareholderAllocation,
            eligibleInvestments = memberInvestments
        ).filter { it.eligibleInvestment > 0.0 }
    }
    val duplicateExists = remember(uiState.pdRuns, selectedPeriodCode, selectedSource) {
        selectedPeriodCode.isNotBlank() && uiState.pdRuns.any {
            !it.isDeleted &&
                !it.isRejected &&
                it.periodCode.equals(selectedPeriodCode, ignoreCase = true) &&
                it.profitSource.equals(selectedSource, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = if (step == 1) "Step 1: Period & Profit Source" else "Step 2: 60/38/2% & Shareholder Preview",
                    color = RsgTextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Step $step of 2 • Strict 100% Accounting Formula",
                    style = MaterialTheme.typography.labelSmall,
                    color = RsgGoldPrimary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (step == 1) {
                    if (activePeriods.isNotEmpty()) {
                        Box {
                            OutlinedButton(
                                onClick = { periodMenuExpanded = true },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("btn_select_pd_period")
                            ) {
                                val pLabel = activePeriods.find { it.periodCode == selectedPeriodCode }?.let {
                                    "${it.periodCode}: ${it.title}"
                                } ?: "Unlinked / Ad-hoc Run"
                                Text(pLabel, modifier = Modifier.weight(1f), color = RsgTextPrimary)
                                Icon(Icons.Default.ArrowDropDown, contentDescription = "Select Period")
                            }
                            DropdownMenu(expanded = periodMenuExpanded, onDismissRequest = { periodMenuExpanded = false }) {
                                DropdownMenuItem(
                                    text = { Text("No Specific Period (Ad-hoc)") },
                                    onClick = {
                                        selectedPeriodCode = ""
                                        periodMenuExpanded = false
                                    }
                                )
                                activePeriods.forEach { p ->
                                    DropdownMenuItem(
                                        text = { Text("${p.periodCode} • ${p.title} (${p.status})") },
                                        onClick = {
                                            selectedPeriodCode = p.periodCode
                                            title = "${p.title} Distribution"
                                            if (p.verifiedNetProfit > 0.0) {
                                                netProfitStr = String.format(Locale.US, "%.2f", p.verifiedNetProfit)
                                            }
                                            selectedSource = p.profitSource
                                            periodMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "Profit Verification Source",
                        style = MaterialTheme.typography.labelMedium,
                        color = RsgGoldPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("CONSOLIDATED", "INVESTMENTS", "LIVESTOCK").forEach { src ->
                            FilterChip(
                                selected = selectedSource == src,
                                onClick = { selectedSource = src },
                                label = { Text(src.take(6), style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (duplicateExists) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = RsgRoseGlow.copy(alpha = 0.14f)),
                            border = BorderStroke(1.dp, RsgRoseGlow),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Duplicate Blocked: A run already exists for $selectedPeriodCode ($selectedSource). Switch period or source.",
                                style = MaterialTheme.typography.labelSmall,
                                color = RsgRoseGlow,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Distribution Run Title") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_pd_run_title")
                    )

                    OutlinedTextField(
                        value = netProfitStr,
                        onValueChange = { netProfitStr = it },
                        label = { Text("Authorized Net Distributable Profit ($currencySymbol)") },
                        supportingText = {
                            Text(
                                "Available verified net profit: ${SecurityUtils.formatCurrency(uiState.verifiedAvailableNetProfit, currencySymbol)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = RsgCyanGlow
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_pd_net_profit")
                    )

                    Text(
                        text = "Eligible Investment Basis",
                        style = MaterialTheme.typography.labelMedium,
                        color = RsgGoldPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = selectedBasis == ProfitDistributionConstants.BASIS_VERIFIED_DEPOSITED,
                            onClick = { selectedBasis = ProfitDistributionConstants.BASIS_VERIFIED_DEPOSITED },
                            label = { Text("Verified Deposits", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chip_basis_verified")
                        )
                        FilterChip(
                            selected = selectedBasis == ProfitDistributionConstants.BASIS_ALL_DEPOSITED,
                            onClick = { selectedBasis = ProfitDistributionConstants.BASIS_ALL_DEPOSITED },
                            label = { Text("All Non-Withdrawn", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chip_basis_all")
                        )
                    }

                    Text(
                        text = "Eligible Capital Pool: ${SecurityUtils.formatCurrency(totalEligibleInvestment, currencySymbol)} (${previewAllocations.size} investors)" +
                            if (excludedTotal > 0.0) " • Excluded/Withdrawn: ${SecurityUtils.formatCurrency(excludedTotal, currencySymbol)}" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = RsgTextMuted
                    )
                } else {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = RsgSurfaceElevated),
                        border = BorderStroke(1.dp, RsgGoldPrimary.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("Verified 100% Allocation Split", fontWeight = FontWeight.Bold, color = RsgGoldPrimary, style = MaterialTheme.typography.labelMedium)
                            Text("Total Net Distributable: ${SecurityUtils.formatCurrency(preview.netProfit, currencySymbol)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = RsgTextPrimary)
                            Text("• Shareholders Pool (60%): ${SecurityUtils.formatCurrency(preview.shareholderAllocation, currencySymbol)}", style = MaterialTheme.typography.bodySmall, color = RsgCyanGlow)
                            Text("• Group Fund (38%): ${SecurityUtils.formatCurrency(preview.groupAllocation, currencySymbol)}", style = MaterialTheme.typography.bodySmall, color = RsgEmeraldGlow)
                            Text("• Human Welfare Fund (2%): ${SecurityUtils.formatCurrency(preview.welfareAllocation, currencySymbol)}", style = MaterialTheme.typography.bodySmall, color = RsgRoseGlow)
                        }
                    }

                    Text(
                        text = "Pro-Rata Shareholder Allocation Preview (${previewAllocations.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = RsgGoldPrimary,
                        fontWeight = FontWeight.Bold
                    )

                    if (previewAllocations.isEmpty()) {
                        Text(
                            text = "No eligible deposited investments found for the selected basis.",
                            style = MaterialTheme.typography.bodySmall,
                            color = RsgRoseGlow
                        )
                    } else {
                        previewAllocations.take(6).forEach { alloc ->
                            val mName = uiState.members.find { it.memberId == alloc.memberId }?.name ?: alloc.memberId
                            Card(
                                colors = CardDefaults.cardColors(containerColor = RsgSurfaceCard),
                                border = BorderStroke(1.dp, RsgBorderSubtle),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("$mName (${alloc.memberId})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = RsgTextPrimary)
                                        Text(
                                            "Inv: ${SecurityUtils.formatCurrency(alloc.eligibleInvestment, currencySymbol)} • ${String.format(Locale.US, "%.2f", alloc.investmentPercentage)}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = RsgTextMuted
                                        )
                                    }
                                    Text(
                                        SecurityUtils.formatCurrency(alloc.profitEntitlement, currencySymbol),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = RsgGoldPrimary
                                    )
                                }
                            }
                        }
                        if (previewAllocations.size > 6) {
                            Text(
                                "+ ${previewAllocations.size - 6} additional shareholders included in run statements.",
                                style = MaterialTheme.typography.labelSmall,
                                color = RsgTextMuted
                            )
                        }
                    }

                    Text(
                        text = "Workflow Submission Mode",
                        style = MaterialTheme.typography.labelMedium,
                        color = RsgGoldPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = executionMode == "DRAFT",
                            onClick = { executionMode = "DRAFT" },
                            label = { Text("Save as Draft (No Lock Yet)") },
                            modifier = Modifier.fillMaxWidth().testTag("chip_pd_mode_draft")
                        )
                        FilterChip(
                            selected = executionMode == "SUBMIT",
                            onClick = { executionMode = "SUBMIT" },
                            label = { Text("Submit for Super Admin Approval") },
                            modifier = Modifier.fillMaxWidth().testTag("chip_pd_mode_submit")
                        )
                        if (isSuperAdmin) {
                            FilterChip(
                                selected = executionMode == "APPROVE",
                                onClick = { executionMode = "APPROVE" },
                                label = { Text("Approve & Lock Run Immediately") },
                                modifier = Modifier.fillMaxWidth().testTag("chip_pd_mode_approve")
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (step == 1) {
                Button(
                    onClick = { step = 2 },
                    enabled = title.isNotBlank() && parsedProfit > 0.0 && totalEligibleInvestment > 0.0 && !duplicateExists,
                    colors = ButtonDefaults.buttonColors(containerColor = RsgGoldPrimary),
                    modifier = Modifier.testTag("btn_pd_wizard_next")
                ) {
                    Text("Preview Split", color = Color(0xFF0A0B0E), fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = {
                        if (title.isNotBlank() && parsedProfit > 0.0 && !duplicateExists) {
                            onCreate(
                                title.trim(),
                                parsedProfit,
                                selectedBasis,
                                isSuperAdmin && executionMode == "APPROVE",
                                selectedPeriodCode,
                                selectedSource,
                                executionMode == "DRAFT",
                                executionMode == "SUBMIT"
                            )
                        }
                    },
                    enabled = title.isNotBlank() && parsedProfit > 0.0 && previewAllocations.isNotEmpty() && !duplicateExists,
                    colors = ButtonDefaults.buttonColors(containerColor = RsgGoldPrimary),
                    modifier = Modifier.testTag("btn_confirm_create_pd_run")
                ) {
                    Text(
                        when (executionMode) {
                            "DRAFT" -> "Save Draft"
                            "APPROVE" -> "Approve & Lock"
                            else -> "Submit Run"
                        },
                        color = Color(0xFF0A0B0E),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        dismissButton = {
            if (step == 2) {
                TextButton(onClick = { step = 1 }) {
                    Text("Back", color = RsgTextPrimary)
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = RsgTextMuted)
                }
            }
        }
    )
}

@Composable
internal fun RecordProfitPaymentDialog(
    uiState: RsgUiState,
    isSuperAdmin: Boolean,
    initialRunCode: String,
    initialMemberId: String,
    onDismiss: () -> Unit,
    onRecord: (runCode: String, memberId: String, amount: Double, method: String, receipt: String, txId: String, notes: String, approveNow: Boolean) -> Unit
) {
    val approvedRuns = remember(uiState.pdRuns) {
        uiState.pdRuns.filter { !it.isDeleted && it.isApproved }
    }
    var selectedRunCode by rememberSaveable(initialRunCode) {
        mutableStateOf(initialRunCode.ifBlank { approvedRuns.firstOrNull()?.runCode ?: "" })
    }
    val payableStatements = remember(uiState.pdStatements, selectedRunCode) {
        uiState.pdStatements.filter {
            !it.isDeleted &&
                it.runCode.equals(selectedRunCode, ignoreCase = true) &&
                it.remainingPayable > 0.001
        }
    }
    var selectedMemberId by rememberSaveable(initialMemberId) {
        mutableStateOf(initialMemberId.ifBlank { payableStatements.firstOrNull()?.memberId ?: "" })
    }
    val selectedStmt = payableStatements.find { it.memberId.equals(selectedMemberId, ignoreCase = true) }
        ?: uiState.pdStatements.find {
            !it.isDeleted &&
                it.runCode.equals(selectedRunCode, ignoreCase = true) &&
                it.memberId.equals(selectedMemberId, ignoreCase = true)
        }

    var amountStr by rememberSaveable(initialRunCode, initialMemberId) {
        mutableStateOf(
            selectedStmt?.remainingPayable?.takeIf { it > 0.001 }?.let {
                String.format(Locale.US, "%.2f", it)
            } ?: ""
        )
    }
    var paymentMethod by rememberSaveable { mutableStateOf("Bank Transfer") }
    var receiptNum by rememberSaveable { mutableStateOf("RCP-${System.currentTimeMillis().toString().takeLast(6)}") }
    var txId by rememberSaveable { mutableStateOf("TX-${System.currentTimeMillis().toString().takeLast(6)}") }
    var notes by rememberSaveable { mutableStateOf("Shareholder Profit Payout") }
    var approveImmediately by rememberSaveable { mutableStateOf(isSuperAdmin) }

    var runMenuExpanded by remember { mutableStateOf(false) }
    var memberMenuExpanded by remember { mutableStateOf(false) }
    var methodMenuExpanded by remember { mutableStateOf(false) }

    val parsedAmount = amountStr.toDoubleOrNull() ?: 0.0
    val currency = uiState.settings.currencySymbol
    val exceedsPayable = selectedStmt != null && parsedAmount > selectedStmt.remainingPayable + 0.001

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Profit Payout", color = RsgTextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (approvedRuns.isEmpty()) {
                    Text(
                        text = "No Super Admin approved runs are available for payout yet.",
                        color = RsgRoseGlow,
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    Box {
                        OutlinedButton(
                            onClick = { runMenuExpanded = true },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("btn_select_pd_run_dropdown")
                        ) {
                            Text(
                                text = "Run: ${selectedRunCode.ifBlank { "Choose Run" }}",
                                modifier = Modifier.weight(1f),
                                color = RsgTextPrimary
                            )
                            Icon(Icons.Default.ArrowDropDown, contentDescription = "Select Run")
                        }
                        DropdownMenu(expanded = runMenuExpanded, onDismissRequest = { runMenuExpanded = false }) {
                            approvedRuns.forEach { r ->
                                DropdownMenuItem(
                                    text = { Text("${r.runCode} • ${r.title}") },
                                    onClick = {
                                        selectedRunCode = r.runCode
                                        val firstPayable = uiState.pdStatements.firstOrNull {
                                            !it.isDeleted && it.runCode == r.runCode && it.remainingPayable > 0.001
                                        }
                                        selectedMemberId = firstPayable?.memberId ?: ""
                                        amountStr = firstPayable?.remainingPayable?.let { String.format(Locale.US, "%.2f", it) } ?: ""
                                        runMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Box {
                        OutlinedButton(
                            onClick = { memberMenuExpanded = true },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("btn_select_pd_member_dropdown")
                        ) {
                            val label = selectedStmt?.let {
                                "${it.memberName} (${it.memberId}) • Due ${SecurityUtils.formatCurrency(it.remainingPayable, currency)}"
                            } ?: "Select Unpaid/Partial Shareholder"
                            Text(label, modifier = Modifier.weight(1f), color = RsgTextPrimary)
                            Icon(Icons.Default.ArrowDropDown, contentDescription = "Select Shareholder")
                        }
                        DropdownMenu(expanded = memberMenuExpanded, onDismissRequest = { memberMenuExpanded = false }) {
                            if (payableStatements.isEmpty()) {
                                DropdownMenuItem(text = { Text("All shareholders fully paid for this run") }, onClick = { memberMenuExpanded = false })
                            } else {
                                payableStatements.forEach { s ->
                                    DropdownMenuItem(
                                        text = { Text("${s.memberName} (${s.memberId}) — Due: ${SecurityUtils.formatCurrency(s.remainingPayable, currency)}") },
                                        onClick = {
                                            selectedMemberId = s.memberId
                                            amountStr = String.format(Locale.US, "%.2f", s.remainingPayable)
                                            memberMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("Amount Paid ($currency)") },
                    supportingText = selectedStmt?.let {
                        {
                            Text(
                                text = if (exceedsPayable) {
                                    "Exceeds remaining payable (${SecurityUtils.formatCurrency(it.remainingPayable, currency)})!"
                                } else {
                                    "Max remaining payable: ${SecurityUtils.formatCurrency(it.remainingPayable, currency)}"
                                },
                                color = if (exceedsPayable) RsgRoseGlow else RsgTextMuted
                            )
                        }
                    },
                    isError = exceedsPayable,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_pd_payment_amount")
                )

                Box {
                    OutlinedButton(
                        onClick = { methodMenuExpanded = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Method: $paymentMethod", modifier = Modifier.weight(1f), color = RsgTextPrimary)
                        Icon(Icons.Default.ArrowDropDown, contentDescription = "Select Payment Method")
                    }
                    DropdownMenu(expanded = methodMenuExpanded, onDismissRequest = { methodMenuExpanded = false }) {
                        listOf("Bank Transfer", "Cash", "bKash", "Nagad", "Rocket", "Cheque").forEach { m ->
                            DropdownMenuItem(
                                text = { Text(m) },
                                onClick = {
                                    paymentMethod = m
                                    methodMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = receiptNum,
                    onValueChange = { receiptNum = it },
                    label = { Text("Unique Receipt Number") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_pd_receipt_no")
                )
                OutlinedTextField(
                    value = txId,
                    onValueChange = { txId = it },
                    label = { Text("Unique Transaction / Reference ID") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_pd_tx_id")
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Remarks / Notes") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (isSuperAdmin) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Approve & Deduct Cash Now", style = MaterialTheme.typography.bodyMedium, color = RsgTextPrimary, fontWeight = FontWeight.Medium)
                            Text("Cash Balance reduces only upon approval.", style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
                        }
                        Switch(checked = approveImmediately, onCheckedChange = { approveImmediately = it })
                    }
                } else {
                    Text(
                        text = "Payout will be queued as PENDING until Super Admin approves the Cash Out.",
                        style = MaterialTheme.typography.labelSmall,
                        color = RsgGoldPrimary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (selectedRunCode.isNotBlank() && selectedMemberId.isNotBlank() && parsedAmount > 0.0 && !exceedsPayable) {
                        onRecord(
                            selectedRunCode,
                            selectedMemberId,
                            parsedAmount,
                            paymentMethod,
                            receiptNum.trim(),
                            txId.trim(),
                            notes.trim(),
                            isSuperAdmin && approveImmediately
                        )
                    }
                },
                enabled = approvedRuns.isNotEmpty() && selectedMemberId.isNotBlank() && parsedAmount > 0.0 && !exceedsPayable,
                colors = ButtonDefaults.buttonColors(containerColor = RsgGoldPrimary),
                modifier = Modifier.testTag("btn_confirm_pd_payment")
            ) {
                Text("Confirm Payout", color = Color(0xFF0A0B0E), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = RsgTextMuted)
            }
        }
    )
}

@Composable
internal fun RecordLedgerTransactionDialog(
    ledgerType: String, // "GROUP" or "WELFARE"
    availableBalance: Double,
    currencySymbol: String,
    isSuperAdmin: Boolean,
    onDismiss: () -> Unit,
    onSave: (txType: String, category: String, amount: Double, description: String, recipientOrTarget: String, docRef: String) -> Unit
) {
    val isGroup = ledgerType == "GROUP"
    var txType by rememberSaveable { mutableStateOf("SPEND") } // SPEND or ADDITION/ADJUSTMENT
    val categories = remember(isGroup, txType) {
        if (isGroup) {
            if (txType == "SPEND") {
                listOf(
                    ProfitDistributionConstants.GROUP_CAT_INVESTMENT,
                    ProfitDistributionConstants.GROUP_CAT_EXPENSE,
                    ProfitDistributionConstants.GROUP_CAT_TRANSFER
                )
            } else {
                listOf(ProfitDistributionConstants.GROUP_CAT_ADJUSTMENT)
            }
        } else {
            if (txType == "SPEND") {
                listOf(
                    ProfitDistributionConstants.WELFARE_CAT_DONATION,
                    ProfitDistributionConstants.WELFARE_CAT_HUMANITARIAN,
                    ProfitDistributionConstants.WELFARE_CAT_MEDICAL,
                    ProfitDistributionConstants.WELFARE_CAT_EMERGENCY,
                    ProfitDistributionConstants.WELFARE_CAT_OTHER
                )
            } else {
                listOf(ProfitDistributionConstants.WELFARE_CAT_ADJUSTMENT)
            }
        }
    }
    var selectedCategory by rememberSaveable(txType, ledgerType) { mutableStateOf(categories.first()) }
    var amountStr by rememberSaveable { mutableStateOf("") }
    var desc by rememberSaveable { mutableStateOf("") }
    var recipientOrTarget by rememberSaveable { mutableStateOf("") }
    var docRef by rememberSaveable { mutableStateOf("") }

    val amt = amountStr.toDoubleOrNull() ?: 0.0
    val exceeds = txType == "SPEND" && amt > availableBalance + 0.001

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isGroup) "Group Fund Transaction (38%)" else "Human Welfare Transaction (2%)",
                color = RsgTextPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Available Ledger Balance: ${SecurityUtils.formatCurrency(availableBalance, currencySymbol)}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = RsgEmeraldGlow
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = txType == "SPEND",
                        onClick = { txType = "SPEND" },
                        label = { Text(if (isGroup) "Expense / Invest" else "Assistance Spend") },
                        modifier = Modifier.weight(1f).testTag("chip_ledger_tx_spend")
                    )
                    if (isSuperAdmin) {
                        FilterChip(
                            selected = txType == "ADJUSTMENT",
                            onClick = { txType = "ADJUSTMENT" },
                            label = { Text("Positive Adjust") },
                            modifier = Modifier.weight(1f).testTag("chip_ledger_tx_adjust")
                        )
                    }
                }

                Text(
                    text = "Category",
                    style = MaterialTheme.typography.labelMedium,
                    color = RsgGoldPrimary,
                    fontWeight = FontWeight.Bold
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    categories.chunked(2).forEach { rowCats ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            rowCats.forEach { cat ->
                                FilterChip(
                                    selected = selectedCategory == cat,
                                    onClick = { selectedCategory = cat },
                                    label = {
                                        Text(
                                            cat.replace("_", " "),
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("Amount ($currencySymbol)") },
                    isError = exceeds,
                    supportingText = if (exceeds) {
                        { Text("Amount exceeds available balance!", color = RsgRoseGlow) }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_pd_ledger_spend_amount")
                )

                OutlinedTextField(
                    value = recipientOrTarget,
                    onValueChange = { recipientOrTarget = it },
                    label = { Text(if (isGroup) "Project / Vendor / Target" else "Beneficiary / Recipient Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_pd_ledger_recipient")
                )

                OutlinedTextField(
                    value = docRef,
                    onValueChange = { docRef = it },
                    label = { Text("Voucher / Approval Ref (Optional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_pd_ledger_docref")
                )

                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Description / Purpose") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_pd_ledger_spend_desc")
                )

                if (!isSuperAdmin) {
                    Text(
                        text = "Finance Admin entries remain PENDING until approved by Super Admin.",
                        style = MaterialTheme.typography.labelSmall,
                        color = RsgGoldPrimary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (amt > 0.0 && desc.isNotBlank() && !exceeds) {
                        onSave(txType, selectedCategory, amt, desc.trim(), recipientOrTarget.trim(), docRef.trim())
                    }
                },
                enabled = amt > 0.0 && desc.isNotBlank() && !exceeds,
                colors = ButtonDefaults.buttonColors(containerColor = if (txType == "SPEND") RsgRoseGlow else RsgEmeraldGlow),
                modifier = Modifier.testTag("btn_confirm_pd_ledger_spend")
            ) {
                Text(
                    text = if (isSuperAdmin) "Authorize & Save" else "Submit for Approval",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = RsgTextMuted)
            }
        }
    )
}

@Composable
internal fun CreateProfitPeriodDialog(
    currencySymbol: String,
    suggestedNetProfit: Double,
    onDismiss: () -> Unit,
    onSave: (title: String, startDate: String, endDate: String, source: String, verifiedProfit: Double) -> Unit
) {
    val today = remember { SecurityUtils.currentDateString() }
    var title by rememberSaveable { mutableStateOf("FY2026 Distribution Period") }
    var startDate by rememberSaveable { mutableStateOf(today) }
    var endDate by rememberSaveable { mutableStateOf(today) }
    var source by rememberSaveable { mutableStateOf("CONSOLIDATED") }
    var profitStr by rememberSaveable {
        mutableStateOf(if (suggestedNetProfit > 0.0) String.format(Locale.US, "%.2f", suggestedNetProfit) else "")
    }
    val parsedProfit = profitStr.toDoubleOrNull() ?: 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Financial Accounting Period", color = RsgTextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Period Title (e.g., Q4 2026)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_pd_period_title")
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startDate,
                        onValueChange = { startDate = it },
                        label = { Text("Start Date") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endDate,
                        onValueChange = { endDate = it },
                        label = { Text("End Date") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text("Profit Source", style = MaterialTheme.typography.labelMedium, color = RsgGoldPrimary, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("CONSOLIDATED", "INVESTMENTS", "LIVESTOCK").forEach { src ->
                        FilterChip(
                            selected = source == src,
                            onClick = { source = src },
                            label = { Text(src.take(6), style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                OutlinedTextField(
                    value = profitStr,
                    onValueChange = { profitStr = it },
                    label = { Text("Verified Net Profit ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_pd_period_profit")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(title.trim(), startDate.trim(), endDate.trim(), source, parsedProfit.coerceAtLeast(0.0))
                    }
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = RsgGoldPrimary),
                modifier = Modifier.testTag("btn_confirm_pd_period")
            ) {
                Text("Save Period", color = Color(0xFF0A0B0E), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = RsgTextMuted) }
        }
    )
}

@Composable
internal fun AdjustStatementDialog(
    statement: ShareholderStatementEntity,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirm: (deltaAmount: Double, reason: String) -> Unit
) {
    var deltaStr by rememberSaveable { mutableStateOf("") }
    var reason by rememberSaveable { mutableStateOf("") }
    val delta = deltaStr.toDoubleOrNull()
    val validDelta = delta != null && delta != 0.0 && (statement.profitEntitlement + statement.adjustmentAmount + delta) >= statement.totalPaid - 0.001

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adjust Profit Entitlement", color = RsgTextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${statement.memberName} (${statement.memberId}) • ${statement.runCode}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = RsgGoldPrimary
                )
                Text(
                    text = "Base: ${SecurityUtils.formatCurrency(statement.profitEntitlement, currencySymbol)} | Paid: ${SecurityUtils.formatCurrency(statement.totalPaid, currencySymbol)} | Effective: ${SecurityUtils.formatCurrency(statement.effectiveEntitlement, currencySymbol)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = RsgTextMuted
                )
                OutlinedTextField(
                    value = deltaStr,
                    onValueChange = { deltaStr = it },
                    label = { Text("Adjustment (+/- $currencySymbol)") },
                    placeholder = { Text("e.g., 500 or -250") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_pd_adjust_delta")
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Mandatory Authorization Reason") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_pd_adjust_reason")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (validDelta && reason.isNotBlank()) {
                        onConfirm(delta!!, reason.trim())
                    }
                },
                enabled = validDelta && reason.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = RsgGoldPrimary),
                modifier = Modifier.testTag("btn_confirm_pd_adjust")
            ) {
                Text("Authorize Adjustment", color = Color(0xFF0A0B0E), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = RsgTextMuted)
            }
        }
    )
}

@Composable
internal fun ReversePaymentDialog(
    payment: ProfitPaymentEntity,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirm: (reason: String) -> Unit
) {
    var reason by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reverse Profit Payout", color = RsgRoseGlow, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Payment ${payment.paymentCode} • ${payment.memberName} (${SecurityUtils.formatCurrency(payment.amountPaid, currencySymbol)})",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = RsgTextPrimary
                )
                Text(
                    text = "Financial history is never deleted. This will post a compensating reversal adjustment and restore Cash Balance.",
                    style = MaterialTheme.typography.labelSmall,
                    color = RsgTextMuted
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Mandatory Reversal Reason") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_pd_reverse_reason")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (reason.isNotBlank()) {
                        onConfirm(reason.trim())
                    }
                },
                enabled = reason.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = RsgRoseGlow),
                modifier = Modifier.testTag("btn_confirm_pd_reverse")
            ) {
                Text("Post Reversal", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = RsgTextMuted)
            }
        }
    )
}
