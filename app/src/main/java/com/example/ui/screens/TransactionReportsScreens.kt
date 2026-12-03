package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.SecurityUtils
import com.example.data.UnifiedTxType
import com.example.ui.components.PhoneDownloadCenterCard
import com.example.ui.components.Rsg3DCard
import com.example.ui.components.RsgAvatar
import com.example.ui.theme.LocalRsgTheme
import com.example.ui.theme.RsgBorderSubtle
import com.example.ui.theme.RsgCoralGlow
import com.example.ui.theme.RsgCyanGlow
import com.example.ui.theme.RsgEmeraldGlow
import com.example.ui.theme.RsgGoldPrimary
import com.example.ui.theme.RsgRoseGlow
import com.example.ui.theme.RsgSkyGlow
import com.example.ui.theme.RsgSurfaceElevated
import com.example.ui.theme.RsgTextMuted
import com.example.ui.theme.RsgTextPrimary
import com.example.ui.theme.RsgTextSecondary
import com.example.ui.theme.RsgVioletGlow
import com.example.viewmodel.RsgUiState

// =========================================================================
// 8. UNIFIED TRANSACTION MANAGEMENT SCREEN
// =========================================================================
@Composable
fun TransactionManagementScreen(
    uiState: RsgUiState
) {
    val currency = uiState.settings.currencySymbol

    var typeFilter by rememberSaveable { mutableStateOf("ALL") } // ALL, INCOME, EXPENSE_ALL, FUND, CASH_IN, CASH_OUT, EXPENSE
    var dateFilter by rememberSaveable { mutableStateOf("") }
    var memberFilter by rememberSaveable { mutableStateOf("ALL") }
    var minAmountFilter by rememberSaveable { mutableStateOf("") }
    var maxAmountFilter by rememberSaveable { mutableStateOf("") }

    val filteredTransactions = remember(
        uiState.unifiedTransactions,
        typeFilter,
        dateFilter,
        memberFilter,
        minAmountFilter,
        maxAmountFilter
    ) {
        val minVal = minAmountFilter.toDoubleOrNull()
        val maxVal = maxAmountFilter.toDoubleOrNull()

        uiState.unifiedTransactions.filter { tx ->
            val matchesType = when (typeFilter) {
                "ALL" -> true
                "INCOME" -> tx.type.isIncome
                "OUTFLOW" -> !tx.type.isIncome
                "FUND" -> tx.type == UnifiedTxType.FUND
                "INVESTMENT" -> tx.type == UnifiedTxType.INVESTMENT
                "LIVESTOCK" -> tx.type in listOf(
                    UnifiedTxType.LIVESTOCK_PURCHASE,
                    UnifiedTxType.LIVESTOCK_EXPENSE,
                    UnifiedTxType.LIVESTOCK_SALE,
                    UnifiedTxType.LIVESTOCK_PAYOUT
                )
                "CASH_IN" -> tx.type == UnifiedTxType.CASH_IN
                "CASH_OUT" -> tx.type == UnifiedTxType.CASH_OUT
                "EXPENSE" -> tx.type == UnifiedTxType.EXPENSE
                else -> true
            }
            val matchesDate = dateFilter.isBlank() ||
                    tx.date.contains(dateFilter.trim(), ignoreCase = true) ||
                    tx.description.contains(dateFilter.trim(), ignoreCase = true)
            val matchesMember = memberFilter == "ALL" || tx.memberId == memberFilter
            val matchesMin = minVal == null || tx.amount >= minVal
            val matchesMax = maxVal == null || tx.amount <= maxVal
            matchesType && matchesDate && matchesMember && matchesMin && matchesMax
        }
    }

    val filteredIncome = remember(filteredTransactions) {
        filteredTransactions.filter { it.type.isIncome }.sumOf { it.amount }
    }
    val filteredOutflow = remember(filteredTransactions) {
        filteredTransactions.filter { !it.type.isIncome }.sumOf { it.amount }
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("transaction_management_list")
    ) {
        // Unified Ledger Hero Card
        item {
            Rsg3DCard(
                glowColor = RsgVioletGlow,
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
                                    .background(RsgVioletGlow.copy(alpha = 0.2f))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SwapHoriz,
                                    contentDescription = "Unified Transactions",
                                    tint = RsgVioletGlow,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Unified Transaction Ledger",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                    color = RsgTextPrimary
                                )
                                Text(
                                    text = "Showing ${filteredTransactions.size} of ${uiState.unifiedTransactions.size} records",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = RsgVioletGlow
                                )
                            }
                        }

                        if (typeFilter != "ALL" || dateFilter.isNotBlank() || memberFilter != "ALL" || minAmountFilter.isNotBlank() || maxAmountFilter.isNotBlank()) {
                            TextButton(
                                onClick = {
                                    typeFilter = "ALL"
                                    dateFilter = ""
                                    memberFilter = "ALL"
                                    minAmountFilter = ""
                                    maxAmountFilter = ""
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Reset Filters",
                                    tint = RsgGoldPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Reset", color = RsgGoldPrimary)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Filtered Income vs Expense summary row
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            color = RsgEmeraldGlow.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Filtered Income (+)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RsgEmeraldGlow
                                )
                                Text(
                                    text = "+${SecurityUtils.formatCurrency(filteredIncome, currency)}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = RsgEmeraldGlow
                                )
                            }
                        }

                        Surface(
                            color = RsgRoseGlow.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Filtered Outflow (-)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RsgRoseGlow
                                )
                                Text(
                                    text = "-${SecurityUtils.formatCurrency(filteredOutflow, currency)}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = RsgRoseGlow
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Filter Controls: Date/Text + Min/Max Amount
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = dateFilter,
                            onValueChange = { dateFilter = it },
                            label = { Text("Date / Keyword") },
                            placeholder = { Text("2026-10") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = RsgVioletGlow,
                                unfocusedBorderColor = RsgBorderSubtle
                            ),
                            modifier = Modifier
                                .weight(1.3f)
                                .testTag("tx_date_filter_input")
                        )

                        OutlinedTextField(
                            value = minAmountFilter,
                            onValueChange = { minAmountFilter = it },
                            label = { Text("Min $currency") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = RsgVioletGlow,
                                unfocusedBorderColor = RsgBorderSubtle
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tx_min_amount_input")
                        )

                        OutlinedTextField(
                            value = maxAmountFilter,
                            onValueChange = { maxAmountFilter = it },
                            label = { Text("Max $currency") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = RsgVioletGlow,
                                unfocusedBorderColor = RsgBorderSubtle
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tx_max_amount_input")
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Transaction Type Filter Chips
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        val types = listOf(
                            "ALL" to "All Types",
                            "INCOME" to "Income (+)",
                            "OUTFLOW" to "Expense/Out (-)",
                            "FUND" to "Fund",
                            "INVESTMENT" to "Investments",
                            "LIVESTOCK" to "Livestock",
                            "CASH_IN" to "Cash In",
                            "CASH_OUT" to "Cash Out",
                            "EXPENSE" to "Expenses"
                        )
                        types.forEach { (key, label) ->
                            FilterChip(
                                selected = typeFilter == key,
                                onClick = { typeFilter = key },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = RsgVioletGlow.copy(alpha = 0.25f),
                                    selectedLabelColor = RsgGoldPrimary
                                )
                            )
                        }
                    }

                    // Member Filter Chips
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        FilterChip(
                            selected = memberFilter == "ALL",
                            onClick = { memberFilter = "ALL" },
                            label = { Text("All Members / Entities") }
                        )
                        uiState.members.forEach { m ->
                            FilterChip(
                                selected = memberFilter == m.memberId,
                                onClick = { memberFilter = m.memberId },
                                label = { Text("${m.name} (${m.memberId})") }
                            )
                        }
                    }
                }
            }
        }

        items(filteredTransactions, key = { it.uniqueKey }) { tx ->
            DashboardTransactionRow(
                tx = tx,
                currency = currency
            )
        }

        item { Spacer(modifier = Modifier.height(20.dp)) }
    }
}

// =========================================================================
// 9. REPORTS SECTION SCREEN
// =========================================================================
@Composable
fun ReportsScreen(
    uiState: RsgUiState,
    onFeedback: (String) -> Unit = {},
    onImportBackupJson: ((String) -> Unit)? = null,
    onSyncCloudNow: (() -> Unit)? = null
) {
    val currency = uiState.settings.currencySymbol
    var activeReportTab by rememberSaveable { mutableStateOf("OVERVIEW") } // OVERVIEW, DATE_RANGE, MEMBER_REPORT, EXPENSE_TX

    var startDate by rememberSaveable { mutableStateOf("2026-09-01") }
    var endDate by rememberSaveable { mutableStateOf("2026-12-31") }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("reports_screen_list")
    ) {
        // Executive Financial Overview Header
        item {
            Rsg3DCard(
                glowColor = RsgSkyGlow,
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
                                .background(RsgSkyGlow.copy(alpha = 0.2f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Assessment,
                                contentDescription = "Reports",
                                tint = RsgSkyGlow,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "RSG Executive Reports",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = RsgTextPrimary
                            )
                            Text(
                                text = "Real-time audited financial & member analytics",
                                style = MaterialTheme.typography.bodySmall,
                                color = RsgSkyGlow
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Report Navigation Tabs
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        val tabs = listOf(
                            "OVERVIEW" to "Overview & Monthly",
                            "DATE_RANGE" to "Date-Range Summary",
                            "MEMBER_REPORT" to "Member Contributions",
                            "EXPENSE_TX" to "Expense & Tx Breakdown"
                        )
                        tabs.forEach { (key, label) ->
                            Surface(
                                color = if (activeReportTab == key) RsgGoldPrimary else RsgSurfaceElevated,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .testTag("report_tab_${key.lowercase()}")
                                    .clickable { activeReportTab = key }
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (activeReportTab == key) {
                                        if (LocalRsgTheme.current.isLogoWallpaper) Color.White else Color.Black
                                    } else RsgTextSecondary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Download Reports & System Backup to Android Phone
        item {
            PhoneDownloadCenterCard(
                uiState = uiState,
                onFeedback = onFeedback,
                onImportBackupJson = onImportBackupJson,
                onSyncCloudNow = onSyncCloudNow
            )
        }

        // Top KPI Grid Always Visible for Context
        item {
            Rsg3DCard(
                glowColor = RsgGoldPrimary,
                cornerRadius = 20.dp,
                depthHeight = 3.5.dp,
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "MASTER PORTFOLIO METRICS",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = RsgGoldPrimary
                    )

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ReportMetricColumn("Total Fund", SecurityUtils.formatCurrency(uiState.totalFund, currency), RsgGoldPrimary)
                        ReportMetricColumn("Total Income", SecurityUtils.formatCurrency(uiState.totalIncome, currency), RsgEmeraldGlow)
                        ReportMetricColumn("Total Expense", SecurityUtils.formatCurrency(uiState.totalExpense, currency), RsgRoseGlow)
                    }

                    HorizontalDivider(color = RsgBorderSubtle)

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ReportMetricColumn("Net Cash Balance", SecurityUtils.formatCurrency(uiState.cashBalance, currency), RsgCyanGlow)
                        ReportMetricColumn("Active Members", "${uiState.activeMemberCount} / ${uiState.members.size}", RsgSkyGlow)
                        ReportMetricColumn("Total Records", "${uiState.unifiedTransactions.size} Tx", RsgVioletGlow)
                    }
                }
            }
        }

        when (activeReportTab) {
            "OVERVIEW" -> {
                item {
                    Text(
                        text = "Monthly Financial Summary",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = RsgTextPrimary
                    )
                }
                items(uiState.monthlyReports, key = { it.yearMonth }) { row ->
                    Rsg3DCard(
                        glowColor = if (row.netFlow >= 0) RsgEmeraldGlow else RsgRoseGlow,
                        cornerRadius = 18.dp,
                        depthHeight = 3.dp,
                        contentPadding = PaddingValues(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.CalendarMonth,
                                        contentDescription = row.yearMonth,
                                        tint = RsgGoldPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Period: ${row.yearMonth}",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = RsgTextPrimary
                                    )
                                }
                                Text(
                                    text = "Net: ${SecurityUtils.formatCurrency(row.netFlow, currency)}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = if (row.netFlow >= 0) RsgEmeraldGlow else RsgRoseGlow
                                )
                            }
                            HorizontalDivider(color = RsgBorderSubtle)
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                ReportMetricColumn("Fund", SecurityUtils.formatCurrency(row.fundTotal, currency), RsgGoldPrimary)
                                ReportMetricColumn("Cash In", SecurityUtils.formatCurrency(row.cashInTotal, currency), RsgEmeraldGlow)
                                ReportMetricColumn("Expense", SecurityUtils.formatCurrency(row.expenseTotal, currency), RsgRoseGlow)
                                ReportMetricColumn("Cash Out", SecurityUtils.formatCurrency(row.cashOutTotal, currency), RsgCoralGlow)
                            }
                            if (row.investedTotal > 0.0) {
                                Text(
                                    text = "Invested Outflow: ${SecurityUtils.formatCurrency(row.investedTotal, currency)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = RsgVioletGlow
                                )
                            }
                        }
                    }
                }
            }

            "DATE_RANGE" -> {
                val rangeFunds = uiState.fundContributions.filter { it.date >= startDate && it.date <= endDate }
                val rangeCashIn = uiState.cashEntries.filter { it.isCashIn && it.date >= startDate && it.date <= endDate }
                val rangeCashOut = uiState.cashEntries.filter { !it.isCashIn && it.date >= startDate && it.date <= endDate }
                val rangeExpenses = uiState.expenses.filter { it.date >= startDate && it.date <= endDate }
                val rangeInvestments = uiState.investments.filter { it.startDate >= startDate && it.startDate <= endDate }

                val sumFund = rangeFunds.sumOf { it.amount }
                val sumCashIn = rangeCashIn.sumOf { it.amount }
                val sumCashOut = rangeCashOut.sumOf { it.amount }
                val sumExpense = rangeExpenses.sumOf { it.amount }
                val sumInvested = rangeInvestments.sumOf { it.investedAmount }
                val netRange = (sumFund + sumCashIn) - (sumExpense + sumCashOut + sumInvested)

                item {
                    Rsg3DCard(
                        glowColor = RsgCyanGlow,
                        cornerRadius = 20.dp,
                        depthHeight = 3.5.dp,
                        contentPadding = PaddingValues(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Date-Range Summary Generator",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = RsgTextPrimary
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                FilterChip(
                                    selected = startDate == "2026-10-01" && endDate == "2026-10-31",
                                    onClick = {
                                        startDate = "2026-10-01"
                                        endDate = "2026-10-31"
                                    },
                                    label = { Text("Oct 2026") }
                                )
                                FilterChip(
                                    selected = startDate == "2026-09-01" && endDate == "2026-09-30",
                                    onClick = {
                                        startDate = "2026-09-01"
                                        endDate = "2026-09-30"
                                    },
                                    label = { Text("Sep 2026") }
                                )
                                FilterChip(
                                    selected = startDate == "2026-01-01" && endDate == "2026-12-31",
                                    onClick = {
                                        startDate = "2026-01-01"
                                        endDate = "2026-12-31"
                                    },
                                    label = { Text("Full Year 2026") }
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = startDate,
                                    onValueChange = { startDate = it },
                                    label = { Text("Start Date (YYYY-MM-DD)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = endDate,
                                    onValueChange = { endDate = it },
                                    label = { Text("End Date (YYYY-MM-DD)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            HorizontalDivider(color = RsgBorderSubtle)

                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                ReportMetricColumn("Period Fund", SecurityUtils.formatCurrency(sumFund, currency), RsgGoldPrimary)
                                ReportMetricColumn("Period Cash In", SecurityUtils.formatCurrency(sumCashIn, currency), RsgEmeraldGlow)
                                ReportMetricColumn("Period Expense", SecurityUtils.formatCurrency(sumExpense, currency), RsgRoseGlow)
                            }

                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                ReportMetricColumn("Period Cash Out", SecurityUtils.formatCurrency(sumCashOut, currency), RsgCoralGlow)
                                ReportMetricColumn("Period Invested", SecurityUtils.formatCurrency(sumInvested, currency), RsgVioletGlow)
                                ReportMetricColumn(
                                    "Net Period Balance",
                                    SecurityUtils.formatCurrency(netRange, currency),
                                    if (netRange >= 0) RsgEmeraldGlow else RsgRoseGlow
                                )
                            }
                        }
                    }
                }
            }

            "MEMBER_REPORT" -> {
                item {
                    Text(
                        text = "Member-Wise Contribution Report",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = RsgTextPrimary
                    )
                }
                items(uiState.memberContributions, key = { "rep_mem_${it.member.id}" }) { summary ->
                    Rsg3DCard(
                        glowColor = summary.member.userRole.badgeColor,
                        cornerRadius = 18.dp,
                        depthHeight = 3.dp,
                        contentPadding = PaddingValues(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                RsgAvatar(
                                    name = summary.member.name,
                                    avatarColorHex = summary.member.avatarColorHex,
                                    photoPath = summary.member.photoPath,
                                    size = 42.dp,
                                    borderColor = summary.member.userRole.badgeColor
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${summary.member.name} (${summary.member.memberId})",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = RsgTextPrimary
                                    )
                                    Text(
                                        text = "${summary.member.userRole.displayName} • ${summary.contributionCount} deposits • Last: ${summary.lastContributionDate}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = RsgTextMuted
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = SecurityUtils.formatCurrency(summary.totalAmount, currency),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = RsgGoldPrimary
                                    )
                                    Text(
                                        text = "${"%.1f".format(summary.sharePercentage * 100f)}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = RsgEmeraldGlow
                                    )
                                }
                            }
                            LinearProgressIndicator(
                                progress = { summary.sharePercentage },
                                color = RsgGoldPrimary,
                                trackColor = RsgSurfaceElevated,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape)
                            )
                        }
                    }
                }
            }

            "EXPENSE_TX" -> {
                item {
                    Rsg3DCard(
                        glowColor = RsgRoseGlow,
                        cornerRadius = 20.dp,
                        depthHeight = 3.5.dp,
                        contentPadding = PaddingValues(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Expense Breakdown by Category",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = RsgTextPrimary
                            )
                            ExpenseCategories.forEach { cat ->
                                val catSum = uiState.expenses.filter { it.category == cat }.sumOf { it.amount }
                                val pct = if (uiState.totalExpense > 0) (catSum / uiState.totalExpense).toFloat().coerceIn(0f, 1f) else 0f
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(cat, style = MaterialTheme.typography.bodySmall, color = RsgTextSecondary)
                                        Text(
                                            "${SecurityUtils.formatCurrency(catSum, currency)} (${"%.0f".format(pct * 100)}%)",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = RsgRoseGlow
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { pct },
                                        color = RsgRoseGlow,
                                        trackColor = RsgSurfaceElevated,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(CircleShape)
                                    )
                                }
                            }
                            if (uiState.totalDirectCashOut > 0) {
                                val cashOutPct = if (uiState.totalExpense > 0) (uiState.totalDirectCashOut / uiState.totalExpense).toFloat().coerceIn(0f, 1f) else 0f
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Treasury Cash Out (-)", style = MaterialTheme.typography.bodySmall, color = RsgTextSecondary)
                                        Text(
                                            "${SecurityUtils.formatCurrency(uiState.totalDirectCashOut, currency)} (${"%.0f".format(cashOutPct * 100)}%)",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = RsgCoralGlow
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { cashOutPct },
                                        color = RsgCoralGlow,
                                        trackColor = RsgSurfaceElevated,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(CircleShape)
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Rsg3DCard(
                        glowColor = RsgVioletGlow,
                        cornerRadius = 20.dp,
                        depthHeight = 3.5.dp,
                        contentPadding = PaddingValues(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Transaction Report Summary",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = RsgTextPrimary
                            )
                            UnifiedTxType.entries.forEach { t ->
                                val itemsOfType = uiState.unifiedTransactions.filter { it.type == t }
                                val sum = itemsOfType.sumOf { it.amount }
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "${t.label} (${itemsOfType.size} records)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = RsgTextSecondary
                                    )
                                    Text(
                                        text = "${if (t.isIncome) "+" else "-"}${SecurityUtils.formatCurrency(sum, currency)}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = t.color
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(20.dp)) }
    }
}

@Composable
private fun ReportMetricColumn(
    label: String,
    value: String,
    color: Color
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = RsgTextMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = color
        )
    }
}
