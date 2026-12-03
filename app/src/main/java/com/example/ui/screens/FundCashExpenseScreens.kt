package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CashEntryEntity
import com.example.data.ExpenseEntity
import com.example.data.FundContributionEntity
import com.example.data.MemberEntity
import com.example.data.OfficialReceiptData
import com.example.data.PhoneDownloadManager
import com.example.data.SecurityUtils
import com.example.ui.components.Rsg3DButton
import com.example.ui.components.Rsg3DCard
import com.example.ui.components.RsgAvatar
import com.example.ui.theme.LocalRsgTheme
import com.example.ui.theme.RsgBorderSubtle
import com.example.ui.theme.RsgCoralGlow
import com.example.ui.theme.RsgCyanGlow
import com.example.ui.theme.RsgEmeraldGlow
import com.example.ui.theme.RsgGoldPrimary
import com.example.ui.theme.RsgGoldSoft
import com.example.ui.theme.RsgRoseGlow
import com.example.ui.theme.RsgSurfaceCard
import com.example.ui.theme.RsgSurfaceElevated
import com.example.ui.theme.RsgTextMuted
import com.example.ui.theme.RsgTextPrimary
import com.example.ui.theme.RsgTextSecondary
import com.example.viewmodel.RsgUiState

val ExpenseCategories = listOf(
    "Office & Operations",
    "Event & Meeting",
    "Investment & Project",
    "Marketing & Media",
    "Welfare & Support",
    "Utilities & Tech",
    "Miscellaneous"
)

// =========================================================================
// 5. GROUP FUND MANAGEMENT SCREEN
// =========================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FundManagementScreen(
    uiState: RsgUiState,
    onAddContribution: (MemberEntity, Double, String, String) -> Unit,
    onUpdateContribution: (FundContributionEntity, MemberEntity, Double, String, String) -> Unit,
    onDeleteContribution: (FundContributionEntity) -> Unit,
    onOpenReceiptForContribution: (FundContributionEntity) -> Unit = {},
    onFeedback: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val user = uiState.currentUser ?: return
    val canEdit = uiState.canManageFinance
    val currency = uiState.settings.currencySymbol

    var selectedTab by rememberSaveable { mutableStateOf("HISTORY") } // "HISTORY" or "MEMBER_WISE"
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedMemberFilter by rememberSaveable { mutableStateOf("ALL") }

    var showDialog by remember { mutableStateOf(false) }
    var editingFund by remember { mutableStateOf<FundContributionEntity?>(null) }

    val filteredContributions = remember(uiState.fundContributions, searchQuery, selectedMemberFilter) {
        uiState.fundContributions.filter { c ->
            val matchesMember = selectedMemberFilter == "ALL" || c.memberId.equals(selectedMemberFilter, ignoreCase = true)
            val matchesSearch = searchQuery.isBlank() ||
                    c.memberName.contains(searchQuery, ignoreCase = true) ||
                    c.memberId.contains(searchQuery, ignoreCase = true) ||
                    c.description.contains(searchQuery, ignoreCase = true) ||
                    c.date.contains(searchQuery, ignoreCase = true)
            matchesMember && matchesSearch
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("fund_management_list")
    ) {
        // Hero Total Fund Card
        item {
            Rsg3DCard(
                glowColor = RsgGoldPrimary,
                cornerRadius = 22.dp,
                depthHeight = 4.dp,
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "TOTAL GROUP FUND",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = RsgGoldPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = SecurityUtils.formatCurrency(uiState.totalFund, currency),
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = RsgTextPrimary
                            )
                            Text(
                                text = "Member Fund: ${SecurityUtils.formatCurrency(uiState.totalMemberFund, currency)} • Cash In (+): +${SecurityUtils.formatCurrency(uiState.totalDirectCashIn, currency)}",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = RsgEmeraldGlow
                            )
                            Text(
                                text = "${uiState.fundContributions.size} member deposits + ${uiState.cashEntries.count { it.isCashIn }} treasury cash-in records",
                                style = MaterialTheme.typography.labelSmall,
                                color = RsgGoldSoft
                            )
                        }

                        if (canEdit) {
                            Rsg3DButton(
                                text = "Add Fund",
                                icon = Icons.Default.Add,
                                accentColor = RsgGoldPrimary,
                                testTag = "add_fund_button",
                                onClick = {
                                    editingFund = null
                                    showDialog = true
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Sub-tabs: Contribution History vs Member-Wise Contribution
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            color = if (selectedTab == "HISTORY") RsgGoldPrimary else RsgSurfaceElevated,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("fund_tab_history")
                                .clickable { selectedTab = "HISTORY" }
                        ) {
                            Text(
                                text = "Contribution History",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (selectedTab == "HISTORY") {
                                    if (LocalRsgTheme.current.isLogoWallpaper) Color.White else Color.Black
                                } else RsgTextSecondary,
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 12.dp)
                            )
                        }

                        Surface(
                            color = if (selectedTab == "MEMBER_WISE") RsgGoldPrimary else RsgSurfaceElevated,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("fund_tab_member_wise")
                                .clickable { selectedTab = "MEMBER_WISE" }
                        ) {
                            Text(
                                text = "Member-Wise Share",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (selectedTab == "MEMBER_WISE") {
                                    if (LocalRsgTheme.current.isLogoWallpaper) Color.White else Color.Black
                                } else RsgTextSecondary,
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 12.dp)
                            )
                        }
                    }
                }
            }
        }

        if (selectedTab == "HISTORY") {
            // Search & Member Filter Row
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search member, ID, description, or date...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search Fund",
                                tint = RsgGoldPrimary
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = RsgGoldPrimary,
                            unfocusedBorderColor = RsgBorderSubtle,
                            focusedContainerColor = RsgSurfaceElevated.copy(alpha = 0.6f),
                            unfocusedContainerColor = RsgSurfaceElevated.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("fund_search_input")
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        FilterChip(
                            selected = selectedMemberFilter == "ALL",
                            onClick = { selectedMemberFilter = "ALL" },
                            label = { Text("All Members") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RsgGoldPrimary.copy(alpha = 0.25f),
                                selectedLabelColor = RsgGoldPrimary
                            )
                        )
                        uiState.members.forEach { m ->
                            FilterChip(
                                selected = selectedMemberFilter == m.memberId,
                                onClick = { selectedMemberFilter = m.memberId },
                                label = { Text("${m.name} (${m.memberId})") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = RsgGoldPrimary.copy(alpha = 0.25f),
                                    selectedLabelColor = RsgGoldPrimary
                                )
                            )
                        }
                    }
                }
            }

            items(filteredContributions, key = { it.id }) { item ->
                Rsg3DCard(
                    glowColor = RsgGoldPrimary,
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
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(RsgGoldPrimary.copy(alpha = 0.18f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Savings,
                                contentDescription = "Fund Contribution",
                                tint = RsgGoldPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${item.memberName} (${item.memberId})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = RsgTextPrimary
                            )
                            Text(
                                text = item.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = RsgTextSecondary
                            )
                            Text(
                                text = "${item.date} • Recorded by ${item.addedBy}",
                                style = MaterialTheme.typography.labelSmall,
                                color = RsgTextMuted
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "+${SecurityUtils.formatCurrency(item.amount, currency)}",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = RsgEmeraldGlow
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onOpenReceiptForContribution(item) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PictureAsPdf,
                                        contentDescription = "Receipt PDF",
                                        tint = RsgCyanGlow,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val memberObj = uiState.members.find { it.memberId.equals(item.memberId, ignoreCase = true) }
                                        val receipt = OfficialReceiptData(
                                            receiptNumber = "RSG-FND-${item.date.replace("-", "")}-${100L + kotlin.math.abs(item.id % 100000L)}",
                                            date = item.date,
                                            recipientName = item.memberName,
                                            memberId = item.memberId,
                                            recipientEmail = memberObj?.email ?: "",
                                            mobile = memberObj?.mobile ?: "",
                                            receiptCategory = "Group Fund Deposit (জমা রিসিট)",
                                            paymentMethod = "Bank / Mobile Treasury Transfer",
                                            amount = item.amount,
                                            projectOrReference = "RSG Group Fund Pool",
                                            description = item.description,
                                            issuedBy = item.addedBy,
                                            status = "VERIFIED DEPOSIT",
                                            isIncomeFlow = true
                                        )
                                        val sent = PhoneDownloadManager.sendReceiptToMemberEmail(
                                            context = context,
                                            receipt = receipt,
                                            currencySymbol = currency,
                                            uiState = uiState
                                        )
                                        onFeedback(
                                            if (sent) "Receipt PDF attached & ready in Gmail for ${receipt.recipientEmail.ifBlank { item.memberName }}!"
                                            else "Could not launch Email app for receipt."
                                        )
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Email,
                                        contentDescription = "Email Receipt to Member",
                                        tint = RsgEmeraldGlow,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                if (canEdit) {
                                    IconButton(
                                        onClick = {
                                            editingFund = item
                                            showDialog = true
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Edit Fund",
                                            tint = RsgGoldPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteContribution(item) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Delete Fund",
                                            tint = RsgRoseGlow,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Also show Direct Cash In (+) records when viewing All Members so items match Total Fund
            val cashInRecords = if (selectedMemberFilter == "ALL") {
                uiState.cashEntries.filter { c ->
                    c.isCashIn && (searchQuery.isBlank() ||
                            c.description.contains(searchQuery, ignoreCase = true) ||
                            c.addedBy.contains(searchQuery, ignoreCase = true) ||
                            c.date.contains(searchQuery, ignoreCase = true))
                }
            } else emptyList()

            items(cashInRecords, key = { "fund_cash_in_${it.id}" }) { cashIn ->
                Rsg3DCard(
                    glowColor = RsgEmeraldGlow,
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
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(RsgEmeraldGlow.copy(alpha = 0.18f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowDownward,
                                contentDescription = "Cash In to Fund",
                                tint = RsgEmeraldGlow,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Treasury Cash In (+)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = RsgEmeraldGlow
                            )
                            Text(
                                text = cashIn.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = RsgTextPrimary
                            )
                            Text(
                                text = "${cashIn.date} • Added by ${cashIn.addedBy} (Cash Module)",
                                style = MaterialTheme.typography.labelSmall,
                                color = RsgTextMuted
                            )
                        }
                        Text(
                            text = "+${SecurityUtils.formatCurrency(cashIn.amount, currency)}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = RsgEmeraldGlow
                        )
                    }
                }
            }
        } else {
            // Member-Wise Contribution Summary
            items(uiState.memberContributions, key = { it.member.id }) { summary ->
                Rsg3DCard(
                    glowColor = RsgCyanGlow,
                    cornerRadius = 18.dp,
                    depthHeight = 3.dp,
                    contentPadding = PaddingValues(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            RsgAvatar(
                                name = summary.member.name,
                                avatarColorHex = summary.member.avatarColorHex,
                                photoPath = summary.member.photoPath,
                                size = 44.dp,
                                borderColor = summary.member.userRole.badgeColor
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = summary.member.name,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = RsgTextPrimary
                                )
                                Text(
                                    text = "${summary.member.memberId} • ${summary.contributionCount} contributions • Last: ${summary.lastContributionDate}",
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
                                    text = "${"%.1f".format(summary.sharePercentage * 100f)}% of Fund",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RsgCyanGlow
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { summary.sharePercentage },
                            color = RsgGoldPrimary,
                            trackColor = RsgSurfaceElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(CircleShape)
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(20.dp)) }
    }

    if (showDialog && uiState.members.isNotEmpty()) {
        val currentEditingFund = editingFund
        val initialMember = currentEditingFund?.let { ef ->
            uiState.members.find { it.memberId.equals(ef.memberId, ignoreCase = true) }
        } ?: uiState.members.first()

        var selectedMember by remember(currentEditingFund?.id) { mutableStateOf(initialMember) }
        var amountText by rememberSaveable(currentEditingFund?.id) { mutableStateOf(currentEditingFund?.amount?.toString() ?: "") }
        var dateText by rememberSaveable(currentEditingFund?.id) { mutableStateOf(currentEditingFund?.date ?: SecurityUtils.currentDateString()) }
        var descText by rememberSaveable(currentEditingFund?.id) { mutableStateOf(currentEditingFund?.description ?: "Monthly Group Contribution") }

        AlertDialog(
            onDismissRequest = { showDialog = false },
            containerColor = RsgSurfaceCard,
            titleContentColor = RsgTextPrimary,
            title = {
                Text(
                    text = if (editingFund == null) "Add Fund Contribution" else "Edit Fund Contribution",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "Select Contributing Member:",
                        style = MaterialTheme.typography.labelMedium,
                        color = RsgTextSecondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        uiState.members.forEach { m ->
                            FilterChip(
                                selected = selectedMember.memberId == m.memberId,
                                onClick = { selectedMember = m },
                                label = { Text("${m.name} (${m.memberId})") }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Contribution Amount ($currency) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("fund_amount_input")
                    )

                    OutlinedTextField(
                        value = dateText,
                        onValueChange = { dateText = it },
                        label = { Text("Date (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("fund_date_input")
                    )

                    OutlinedTextField(
                        value = descText,
                        onValueChange = { descText = it },
                        label = { Text("Description / Notes") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("fund_description_input")
                    )

                    if (editingFund == null) {
                        Surface(
                            color = RsgEmeraldGlow.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, RsgEmeraldGlow.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Email,
                                    contentDescription = "Auto Email Receipt",
                                    tint = RsgEmeraldGlow,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Auto-Email Receipt: Official PDF receipt will automatically go to ${selectedMember.name}'s Gmail (${selectedMember.email.ifBlank { "No email set" }})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RsgEmeraldGlow
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Rsg3DButton(
                    text = "Save Fund",
                    icon = Icons.Default.Add,
                    accentColor = RsgGoldPrimary,
                    testTag = "save_fund_button",
                    enabled = (amountText.toDoubleOrNull() ?: 0.0) > 0.0,
                    onClick = {
                        val amt = amountText.toDoubleOrNull() ?: return@Rsg3DButton
                        if (currentEditingFund == null) {
                            onAddContribution(selectedMember, amt, dateText, descText)
                        } else {
                            onUpdateContribution(currentEditingFund, selectedMember, amt, dateText, descText)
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
// 6. CASH MANAGEMENT SCREEN
// =========================================================================
@Composable
fun CashManagementScreen(
    uiState: RsgUiState,
    onAddCash: (String, Double, String, String) -> Unit,
    onUpdateCash: (CashEntryEntity, String, Double, String, String) -> Unit,
    onDeleteCash: (CashEntryEntity) -> Unit
) {
    val user = uiState.currentUser ?: return
    val canEdit = uiState.canManageFinance || uiState.canEditInvestmentAndReceipt
    val currency = uiState.settings.currencySymbol

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var typeFilter by rememberSaveable { mutableStateOf("ALL") } // "ALL", "CASH_IN", "CASH_OUT"

    var showDialog by remember { mutableStateOf(false) }
    var dialogInitialType by remember { mutableStateOf("CASH_IN") }
    var editingCash by remember { mutableStateOf<CashEntryEntity?>(null) }

    val filteredEntries = remember(uiState.cashEntries, searchQuery, typeFilter) {
        uiState.cashEntries.filter { c ->
            val matchesType = typeFilter == "ALL" || c.type == typeFilter
            val matchesSearch = searchQuery.isBlank() ||
                    c.description.contains(searchQuery, ignoreCase = true) ||
                    c.addedBy.contains(searchQuery, ignoreCase = true) ||
                    c.date.contains(searchQuery, ignoreCase = true)
            matchesType && matchesSearch
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("cash_management_list")
    ) {
        item {
            Rsg3DCard(
                glowColor = RsgEmeraldGlow,
                cornerRadius = 22.dp,
                depthHeight = 4.dp,
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "CURRENT TREASURY CASH BALANCE",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = RsgEmeraldGlow
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = SecurityUtils.formatCurrency(uiState.cashBalance, currency),
                        style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = RsgTextPrimary
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    // Breakdown chips showing live Total Fund & Total Expense updated by Cash In / Cash Out
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Text("Total Fund (মোট ফান্ড)", style = MaterialTheme.typography.labelSmall, color = RsgGoldSoft)
                            Text(
                                SecurityUtils.formatCurrency(uiState.totalFund, currency),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = RsgGoldPrimary
                            )
                            Text(
                                "Cash In: +${SecurityUtils.formatCurrency(uiState.totalDirectCashIn, currency)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = RsgEmeraldGlow
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Total Expense (মোট খরচ)", style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
                            Text(
                                SecurityUtils.formatCurrency(uiState.totalExpense, currency),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = RsgRoseGlow
                            )
                            Text(
                                "Cash Out: -${SecurityUtils.formatCurrency(uiState.totalDirectCashOut, currency)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = RsgCoralGlow
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Net Balance (ক্যাশ)", style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
                            Text(
                                SecurityUtils.formatCurrency(uiState.cashBalance, currency),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = RsgEmeraldGlow
                            )
                            Text(
                                "Fund - Expense",
                                style = MaterialTheme.typography.labelSmall,
                                color = RsgTextSecondary
                            )
                        }
                    }

                    if (canEdit) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Rsg3DButton(
                                text = "Cash In (+)",
                                icon = Icons.Default.ArrowDownward,
                                accentColor = RsgEmeraldGlow,
                                testTag = "cash_in_button",
                                onClick = {
                                    editingCash = null
                                    dialogInitialType = "CASH_IN"
                                    showDialog = true
                                },
                                modifier = Modifier.weight(1f)
                            )
                            Rsg3DButton(
                                text = "Cash Out (-)",
                                icon = Icons.Default.ArrowUpward,
                                accentColor = RsgCoralGlow,
                                testTag = "cash_out_button",
                                onClick = {
                                    editingCash = null
                                    dialogInitialType = "CASH_OUT"
                                    showDialog = true
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Search and Filter
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search cash description, date, or added by...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search Cash",
                            tint = RsgEmeraldGlow
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RsgEmeraldGlow,
                        unfocusedBorderColor = RsgBorderSubtle,
                        focusedContainerColor = RsgSurfaceElevated.copy(alpha = 0.6f),
                        unfocusedContainerColor = RsgSurfaceElevated.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cash_search_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ALL" to "All Cash Records", "CASH_IN" to "Cash In (+)", "CASH_OUT" to "Cash Out (-)").forEach { (key, label) ->
                        FilterChip(
                            selected = typeFilter == key,
                            onClick = { typeFilter = key },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }

        items(filteredEntries, key = { it.id }) { entry ->
            val color = if (entry.isCashIn) RsgEmeraldGlow else RsgCoralGlow
            Rsg3DCard(
                glowColor = color,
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
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(color.copy(alpha = 0.18f))
                    ) {
                        Icon(
                            imageVector = if (entry.isCashIn) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                            contentDescription = entry.type,
                            tint = color,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.description,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = RsgTextPrimary
                        )
                        Text(
                            text = "${if (entry.isCashIn) "Cash In" else "Cash Out"} • ${entry.date}",
                            style = MaterialTheme.typography.bodySmall,
                            color = color
                        )
                        Text(
                            text = "Added by ${entry.addedBy}",
                            style = MaterialTheme.typography.labelSmall,
                            color = RsgTextMuted
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${if (entry.isCashIn) "+" else "-"}${SecurityUtils.formatCurrency(entry.amount, currency)}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = color
                        )
                        if (canEdit) {
                            Row {
                                IconButton(
                                    onClick = {
                                        editingCash = entry
                                        dialogInitialType = entry.type
                                        showDialog = true
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Edit Cash",
                                        tint = RsgGoldPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteCash(entry) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete Cash",
                                        tint = RsgRoseGlow,
                                        modifier = Modifier.size(18.dp)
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

    if (showDialog) {
        val currentEditingCash = editingCash
        var cashType by rememberSaveable(currentEditingCash?.id, dialogInitialType) { mutableStateOf(currentEditingCash?.type ?: dialogInitialType) }
        var amountText by rememberSaveable(currentEditingCash?.id, dialogInitialType) { mutableStateOf(currentEditingCash?.amount?.toString() ?: "") }
        var dateText by rememberSaveable(currentEditingCash?.id, dialogInitialType) { mutableStateOf(currentEditingCash?.date ?: SecurityUtils.currentDateString()) }
        var descText by rememberSaveable(currentEditingCash?.id, dialogInitialType) { mutableStateOf(currentEditingCash?.description ?: "") }

        AlertDialog(
            onDismissRequest = { showDialog = false },
            containerColor = RsgSurfaceCard,
            titleContentColor = RsgTextPrimary,
            title = {
                Text(
                    text = if (editingCash == null) "Record Treasury Cash Entry" else "Edit Cash Entry",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = cashType == "CASH_IN",
                            onClick = { cashType = "CASH_IN" },
                            label = { Text("Cash In (+)") }
                        )
                        FilterChip(
                            selected = cashType == "CASH_OUT",
                            onClick = { cashType = "CASH_OUT" },
                            label = { Text("Cash Out (-)") }
                        )
                    }

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Amount ($currency) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cash_amount_input")
                    )

                    OutlinedTextField(
                        value = dateText,
                        onValueChange = { dateText = it },
                        label = { Text("Date (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cash_date_input")
                    )

                    OutlinedTextField(
                        value = descText,
                        onValueChange = { descText = it },
                        label = { Text("Description / Source") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cash_description_input")
                    )

                    Surface(
                        color = (if (cashType == "CASH_IN") RsgEmeraldGlow else RsgCoralGlow).copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.dp,
                            (if (cashType == "CASH_IN") RsgEmeraldGlow else RsgCoralGlow).copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (cashType == "CASH_IN") {
                                "★ Cash In (+) করলে টাকাটি সাথে সাথে Total Fund এবং Cash Balance-এ যোগ হয়ে যাবে।"
                            } else {
                                "★ Cash Out (-) করলে টাকাটি সাথে সাথে Total Expense-এ যোগ হবে এবং Cash Balance থেকে কমে যাবে।"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (cashType == "CASH_IN") RsgEmeraldGlow else RsgCoralGlow,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Rsg3DButton(
                    text = "Save Entry",
                    accentColor = if (cashType == "CASH_IN") RsgEmeraldGlow else RsgCoralGlow,
                    testTag = "save_cash_button",
                    enabled = (amountText.toDoubleOrNull() ?: 0.0) > 0.0,
                    onClick = {
                        val amt = amountText.toDoubleOrNull() ?: return@Rsg3DButton
                        if (currentEditingCash == null) {
                            onAddCash(cashType, amt, dateText, descText)
                        } else {
                            onUpdateCash(currentEditingCash, cashType, amt, dateText, descText)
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
// 7. EXPENSE MANAGEMENT SCREEN
// =========================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExpenseManagementScreen(
    uiState: RsgUiState,
    onAddExpense: (String, Double, String, String) -> Unit,
    onUpdateExpense: (ExpenseEntity, String, Double, String, String) -> Unit,
    onDeleteExpense: (ExpenseEntity) -> Unit,
    onOpenReceiptForExpense: (ExpenseEntity) -> Unit = {}
) {
    val user = uiState.currentUser ?: return
    val canEdit = uiState.canManageFinance || uiState.canEditInvestmentAndReceipt
    val currency = uiState.settings.currencySymbol

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var categoryFilter by rememberSaveable { mutableStateOf("ALL") }

    var showDialog by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<ExpenseEntity?>(null) }

    val filteredExpenses = remember(uiState.expenses, searchQuery, categoryFilter) {
        uiState.expenses.filter { e ->
            val matchesCat = categoryFilter == "ALL" || e.category == categoryFilter
            val matchesSearch = searchQuery.isBlank() ||
                    e.description.contains(searchQuery, ignoreCase = true) ||
                    e.category.contains(searchQuery, ignoreCase = true) ||
                    e.addedBy.contains(searchQuery, ignoreCase = true) ||
                    e.date.contains(searchQuery, ignoreCase = true)
            matchesCat && matchesSearch
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("expense_management_list")
    ) {
        item {
            Rsg3DCard(
                glowColor = RsgRoseGlow,
                cornerRadius = 22.dp,
                depthHeight = 4.dp,
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "TOTAL ORGANIZATIONAL EXPENSES",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = RsgRoseGlow
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = SecurityUtils.formatCurrency(uiState.totalExpense, currency),
                            style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = RsgTextPrimary
                        )
                        Text(
                            text = "Vouchers: ${SecurityUtils.formatCurrency(uiState.totalVoucherExpense, currency)} • Cash Out (-): -${SecurityUtils.formatCurrency(uiState.totalDirectCashOut, currency)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = RsgCoralGlow
                        )
                        Text(
                            text = "${uiState.expenses.size} expense vouchers + ${uiState.cashEntries.count { !it.isCashIn }} treasury cash-out records",
                            style = MaterialTheme.typography.labelSmall,
                            color = RsgTextSecondary
                        )
                    }

                    if (canEdit) {
                        Rsg3DButton(
                            text = "Add Expense",
                            icon = Icons.Default.Add,
                            accentColor = RsgRoseGlow,
                            textColor = Color.White,
                            testTag = "add_expense_button",
                            onClick = {
                                editingExpense = null
                                showDialog = true
                            }
                        )
                    }
                }
            }
        }

        // Search and Category Filter
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search expenses by category, description, date...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search Expense",
                            tint = RsgRoseGlow
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RsgRoseGlow,
                        unfocusedBorderColor = RsgBorderSubtle,
                        focusedContainerColor = RsgSurfaceElevated.copy(alpha = 0.6f),
                        unfocusedContainerColor = RsgSurfaceElevated.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_search_input")
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(
                        selected = categoryFilter == "ALL",
                        onClick = { categoryFilter = "ALL" },
                        label = { Text("All Categories") }
                    )
                    ExpenseCategories.forEach { cat ->
                        FilterChip(
                            selected = categoryFilter == cat,
                            onClick = { categoryFilter = cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }
        }

        items(filteredExpenses, key = { it.id }) { expense ->
            Rsg3DCard(
                glowColor = RsgRoseGlow,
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
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(RsgRoseGlow.copy(alpha = 0.18f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.ReceiptLong,
                            contentDescription = expense.category,
                            tint = RsgRoseGlow,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = expense.description,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = RsgTextPrimary
                        )
                        Text(
                            text = "${expense.category} • ${expense.date}",
                            style = MaterialTheme.typography.bodySmall,
                            color = RsgGoldPrimary
                        )
                        Text(
                            text = "Added by ${expense.addedBy}",
                            style = MaterialTheme.typography.labelSmall,
                            color = RsgTextMuted
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "-${SecurityUtils.formatCurrency(expense.amount, currency)}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = RsgRoseGlow
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onOpenReceiptForExpense(expense) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PictureAsPdf,
                                    contentDescription = "Expense Receipt PDF",
                                    tint = RsgCyanGlow,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            if (canEdit) {
                                IconButton(
                                    onClick = {
                                        editingExpense = expense
                                        showDialog = true
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Edit Expense",
                                        tint = RsgGoldPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteExpense(expense) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete Expense",
                                        tint = RsgRoseGlow,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Also show Direct Cash Out (-) records when viewing All Categories so items match Total Expense
        val cashOutRecords = if (categoryFilter == "ALL") {
            uiState.cashEntries.filter { c ->
                !c.isCashIn && (searchQuery.isBlank() ||
                        c.description.contains(searchQuery, ignoreCase = true) ||
                        c.addedBy.contains(searchQuery, ignoreCase = true) ||
                        c.date.contains(searchQuery, ignoreCase = true))
            }
        } else emptyList()

        items(cashOutRecords, key = { "expense_cash_out_${it.id}" }) { cashOut ->
            Rsg3DCard(
                glowColor = RsgCoralGlow,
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
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(RsgCoralGlow.copy(alpha = 0.18f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowUpward,
                            contentDescription = "Cash Out Expense",
                            tint = RsgCoralGlow,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = cashOut.description,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = RsgTextPrimary
                        )
                        Text(
                            text = "Treasury Cash Out (-) • ${cashOut.date}",
                            style = MaterialTheme.typography.bodySmall,
                            color = RsgCoralGlow
                        )
                        Text(
                            text = "Added by ${cashOut.addedBy} (Cash Module)",
                            style = MaterialTheme.typography.labelSmall,
                            color = RsgTextMuted
                        )
                    }

                    Text(
                        text = "-${SecurityUtils.formatCurrency(cashOut.amount, currency)}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = RsgCoralGlow
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(20.dp)) }
    }

    if (showDialog) {
        val currentEditingExpense = editingExpense
        var selectedCategory by rememberSaveable(currentEditingExpense?.id) { mutableStateOf(currentEditingExpense?.category ?: ExpenseCategories.first()) }
        var amountText by rememberSaveable(currentEditingExpense?.id) { mutableStateOf(currentEditingExpense?.amount?.toString() ?: "") }
        var dateText by rememberSaveable(currentEditingExpense?.id) { mutableStateOf(currentEditingExpense?.date ?: SecurityUtils.currentDateString()) }
        var descText by rememberSaveable(currentEditingExpense?.id) { mutableStateOf(currentEditingExpense?.description ?: "") }

        AlertDialog(
            onDismissRequest = { showDialog = false },
            containerColor = RsgSurfaceCard,
            titleContentColor = RsgTextPrimary,
            title = {
                Text(
                    text = if (editingExpense == null) "Add Expense Voucher" else "Edit Expense Voucher",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "Expense Category:",
                        style = MaterialTheme.typography.labelMedium,
                        color = RsgTextSecondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ExpenseCategories.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Expense Amount ($currency) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expense_amount_input")
                    )

                    OutlinedTextField(
                        value = dateText,
                        onValueChange = { dateText = it },
                        label = { Text("Date (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expense_date_input")
                    )

                    OutlinedTextField(
                        value = descText,
                        onValueChange = { descText = it },
                        label = { Text("Expense Description *") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expense_description_input")
                    )
                }
            },
            confirmButton = {
                Rsg3DButton(
                    text = "Save Expense",
                    accentColor = RsgRoseGlow,
                    textColor = Color.White,
                    testTag = "save_expense_button",
                    enabled = (amountText.toDoubleOrNull() ?: 0.0) > 0.0,
                    onClick = {
                        val amt = amountText.toDoubleOrNull() ?: return@Rsg3DButton
                        if (currentEditingExpense == null) {
                            onAddExpense(selectedCategory, amt, dateText, descText)
                        } else {
                            onUpdateExpense(currentEditingExpense, selectedCategory, amt, dateText, descText)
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
