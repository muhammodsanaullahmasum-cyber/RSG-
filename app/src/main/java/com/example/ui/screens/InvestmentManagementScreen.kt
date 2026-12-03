package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.InvestmentEntity
import com.example.data.OfficialReceiptData
import com.example.data.PhoneDownloadManager
import com.example.data.SecurityUtils
import com.example.ui.components.Rsg3DButton
import com.example.ui.components.Rsg3DCard
import com.example.ui.theme.LocalRsgTheme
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
import com.example.ui.theme.RsgVioletGlow
import com.example.viewmodel.RsgUiState
import kotlin.math.abs

private val INVESTMENT_CATEGORIES = listOf(
    "Real Estate",
    "Agro & Fisheries",
    "E-Commerce & IT",
    "Gold & Bullion",
    "SME Business",
    "Stock & Bond",
    "Transport & Logistics"
)

private val INVESTMENT_STATUSES = listOf(
    "ACTIVE",
    "PROFIT_SHARED",
    "COMPLETED",
    "PLANNED"
)

private enum class InvestmentCardTab {
    ADD_INVESTMENT,
    INVESTMENT_LIST,
    PROFIT_LOSS,
    WITHDRAWAL
}

@Composable
fun InvestmentListScreen(
    uiState: RsgUiState,
    suggestedProjectCode: String,
    onAddInvestment: (
        projectCode: String,
        title: String,
        category: String,
        investedAmount: Double,
        expectedReturnRate: Double,
        returnedAmount: Double,
        startDate: String,
        maturityDate: String,
        managedBy: String,
        status: String,
        description: String
    ) -> Unit,
    onUpdateInvestment: (
        existing: InvestmentEntity,
        projectCode: String,
        title: String,
        category: String,
        investedAmount: Double,
        expectedReturnRate: Double,
        returnedAmount: Double,
        startDate: String,
        maturityDate: String,
        managedBy: String,
        status: String,
        description: String
    ) -> Unit,
    onRecordProfitLoss: (
        investment: InvestmentEntity,
        isProfit: Boolean,
        amount: Double,
        date: String,
        note: String
    ) -> Unit,
    onWithdrawInvestment: (
        investment: InvestmentEntity,
        amount: Double,
        markCompleted: Boolean,
        date: String,
        note: String
    ) -> Unit,
    onDeleteInvestment: (InvestmentEntity) -> Unit,
    onOpenReceiptForInvestment: (InvestmentEntity) -> Unit,
    onFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currency = uiState.settings.currencySymbol
    val currentUser = uiState.currentUser
    val canEdit = uiState.canEditInvestmentAndReceipt
    val isLogoTheme = LocalRsgTheme.current.isLogoWallpaper

    var activeTab by rememberSaveable { mutableStateOf(InvestmentCardTab.INVESTMENT_LIST) }
    var editingInvestment by remember { mutableStateOf<InvestmentEntity?>(null) }

    // 1) Add / Edit Investment Form State
    var projectCode by rememberSaveable { mutableStateOf(suggestedProjectCode) }
    LaunchedEffect(suggestedProjectCode, editingInvestment) {
        if (editingInvestment == null && projectCode.isBlank()) {
            projectCode = suggestedProjectCode
        }
    }
    var title by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(INVESTMENT_CATEGORIES.first()) }
    var investedAmountText by rememberSaveable { mutableStateOf("") }
    var expectedRoiText by rememberSaveable { mutableStateOf("18.0") }
    var returnedAmountText by rememberSaveable { mutableStateOf("0") }
    var startDate by rememberSaveable { mutableStateOf(SecurityUtils.currentDateString()) }
    var maturityDate by rememberSaveable { mutableStateOf("2027-06-30") }
    var managedBy by rememberSaveable { mutableStateOf(currentUser?.name ?: "RSG Investment Committee") }
    var status by rememberSaveable { mutableStateOf("ACTIVE") }
    var description by rememberSaveable { mutableStateOf("") }

    // 2) Investment List Search/Filter State
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategoryFilter by rememberSaveable { mutableStateOf("ALL") }

    // 3) Profit/Loss Form State
    var selectedPlInvestmentId by rememberSaveable { mutableStateOf<Long?>(null) }
    var isProfitSelection by rememberSaveable { mutableStateOf(true) }
    var plAmountText by rememberSaveable { mutableStateOf("") }
    var plDate by rememberSaveable { mutableStateOf(SecurityUtils.currentDateString()) }
    var plNote by rememberSaveable { mutableStateOf("") }

    // 4) Withdrawal Form State
    var selectedWithdrawInvestmentId by rememberSaveable { mutableStateOf<Long?>(null) }
    var withdrawAmountText by rememberSaveable { mutableStateOf("") }
    var withdrawDate by rememberSaveable { mutableStateOf(SecurityUtils.currentDateString()) }
    var withdrawNote by rememberSaveable { mutableStateOf("") }
    var withdrawMarkCompleted by rememberSaveable { mutableStateOf(false) }

    // Populate form when editing an investment from list
    LaunchedEffect(editingInvestment) {
        val inv = editingInvestment
        if (inv != null) {
            activeTab = InvestmentCardTab.ADD_INVESTMENT
            projectCode = inv.projectCode
            title = inv.title
            category = inv.category
            investedAmountText = SecurityUtils.formatPlainNumber(inv.investedAmount)
            expectedRoiText = SecurityUtils.formatPlainNumber(inv.expectedReturnRate)
            returnedAmountText = SecurityUtils.formatPlainNumber(inv.returnedAmount)
            startDate = inv.startDate
            maturityDate = inv.maturityDate
            managedBy = inv.managedBy
            status = inv.status
            description = inv.description
        }
    }

    // Ensure valid default selected investments for Profit/Loss & Withdrawal
    val selectedPlInvestment = remember(uiState.investments, selectedPlInvestmentId) {
        uiState.investments.find { it.id == selectedPlInvestmentId } ?: uiState.investments.firstOrNull()
    }
    val selectedWithdrawInvestment = remember(uiState.investments, selectedWithdrawInvestmentId) {
        uiState.investments.find { it.id == selectedWithdrawInvestmentId }
            ?: uiState.investments.firstOrNull { it.remainingPrincipal > 0.0 }
            ?: uiState.investments.firstOrNull()
    }

    // PDF Saver Launchers
    var pendingPortfolioPdfBytes by remember { mutableStateOf<ByteArray?>(null) }
    val savePortfolioPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val bytes = pendingPortfolioPdfBytes
        if (uri != null && bytes != null) {
            val ok = PhoneDownloadManager.writeBytesToUri(context, uri, bytes)
            onFeedback(if (ok) "Investment List PDF saved directly to your phone!" else "Could not write PDF file.")
        }
        pendingPortfolioPdfBytes = null
    }

    var pendingSingleReceiptPdfBytes by remember { mutableStateOf<ByteArray?>(null) }
    val saveSingleReceiptPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val bytes = pendingSingleReceiptPdfBytes
        if (uri != null && bytes != null) {
            val ok = PhoneDownloadManager.writeBytesToUri(context, uri, bytes)
            onFeedback(if (ok) "Official Investment Receipt PDF downloaded to your phone!" else "Could not write Receipt PDF file.")
        }
        pendingSingleReceiptPdfBytes = null
    }

    val filteredInvestments = remember(uiState.investments, searchQuery, selectedCategoryFilter) {
        uiState.investments.filter { inv ->
            val matchesCat = selectedCategoryFilter == "ALL" || inv.category.equals(selectedCategoryFilter, ignoreCase = true)
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                inv.title.lowercase().contains(q) ||
                inv.projectCode.lowercase().contains(q) ||
                inv.category.lowercase().contains(q) ||
                inv.managedBy.lowercase().contains(q) ||
                inv.description.lowercase().contains(q)
            matchesCat && matchesQuery
        }
    }

    fun resetAddForm() {
        editingInvestment = null
        projectCode = suggestedProjectCode
        title = ""
        category = INVESTMENT_CATEGORIES.first()
        investedAmountText = ""
        expectedRoiText = "18.0"
        returnedAmountText = "0"
        startDate = SecurityUtils.currentDateString()
        maturityDate = "2027-06-30"
        managedBy = currentUser?.name ?: "RSG Investment Committee"
        status = "ACTIVE"
        description = ""
    }

    val netPl = uiState.netInvestmentProfitLoss
    val netPlSign = if (netPl >= 0) "+" else "-"
    val netPlColor = if (netPl >= 0) RsgEmeraldGlow else RsgRoseGlow

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .testTag("investment_list_screen")
    ) {
        // Header with Live Cash Balance & List PDF
        item {
            InvestmentScreenHeader(
                title = "বিনিয়োগ (Investment)",
                subtitle = "Cash Balance: ${SecurityUtils.formatCurrency(uiState.cashBalance, currency)} • ${uiState.investments.size} টি প্রজেক্ট",
                actionContent = {
                    Rsg3DButton(
                        text = "List PDF",
                        icon = Icons.Default.PictureAsPdf,
                        accentColor = RsgGoldPrimary,
                        onClick = {
                            val pdfBytes = PhoneDownloadManager.buildInvestmentPortfolioPdfBytes(context, uiState)
                            pendingPortfolioPdfBytes = pdfBytes
                            savePortfolioPdfLauncher.launch("RSG_Investment_List_${SecurityUtils.currentDateString()}.pdf")
                        },
                        modifier = Modifier.testTag("download_investment_list_pdf_btn")
                    )
                }
            )
        }

        // The 4 Interactive Investment Cards (2x2 Grid)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    InvestmentMenu3DCard(
                        numberLabel = "১",
                        title = "Add Investment",
                        bengaliTitle = "বিনিয়োগ যোগ",
                        summaryText = "Cash: ${SecurityUtils.formatCurrency(uiState.cashBalance, currency)}",
                        icon = Icons.Default.AddCircle,
                        accentColor = RsgGoldPrimary,
                        isSelected = activeTab == InvestmentCardTab.ADD_INVESTMENT,
                        onClick = { activeTab = InvestmentCardTab.ADD_INVESTMENT },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("inv_card_add")
                    )
                    InvestmentMenu3DCard(
                        numberLabel = "২",
                        title = "Investment List",
                        bengaliTitle = "বিনিয়োগের তালিকা",
                        summaryText = "বাকি+লাভ: ${SecurityUtils.formatCurrency(uiState.totalRemainingWithProfit, currency)}",
                        icon = Icons.Default.BusinessCenter,
                        accentColor = RsgCyanGlow,
                        isSelected = activeTab == InvestmentCardTab.INVESTMENT_LIST,
                        onClick = { activeTab = InvestmentCardTab.INVESTMENT_LIST },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("inv_card_list")
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    InvestmentMenu3DCard(
                        numberLabel = "৩",
                        title = "Profit / Loss",
                        bengaliTitle = "লাভ-ক্ষতি",
                        summaryText = "Net: $netPlSign${SecurityUtils.formatCurrency(abs(netPl), currency)}",
                        icon = Icons.AutoMirrored.Filled.TrendingUp,
                        accentColor = netPlColor,
                        isSelected = activeTab == InvestmentCardTab.PROFIT_LOSS,
                        onClick = { activeTab = InvestmentCardTab.PROFIT_LOSS },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("inv_card_profit_loss")
                    )
                    InvestmentMenu3DCard(
                        numberLabel = "৪",
                        title = "Withdrawal",
                        bengaliTitle = "ফেরত",
                        summaryText = "ফেরত: ${SecurityUtils.formatCurrency(uiState.totalInvestmentWithdrawn, currency)}",
                        icon = Icons.Default.AccountBalanceWallet,
                        accentColor = RsgVioletGlow,
                        isSelected = activeTab == InvestmentCardTab.WITHDRAWAL,
                        onClick = { activeTab = InvestmentCardTab.WITHDRAWAL },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("inv_card_withdrawal")
                    )
                }
            }
        }

        // Workspace based on the selected Card
        when (activeTab) {
            InvestmentCardTab.ADD_INVESTMENT -> {
                item {
                    if (!canEdit) {
                        AdminOnlyNoticeCard(
                            title = "Admin Access Only (বিনিয়োগ যোগ)",
                            message = "শুধুমাত্র ৩ জন অ্যাডমিন (Super Admin, Member Admin, Finance Admin) নতুন বিনিয়োগ যোগ করতে পারবেন।"
                        )
                    } else {
                        val enteredAmount = investedAmountText.toDoubleOrNull() ?: 0.0
                        val projectedCash = uiState.cashBalance - enteredAmount

                        Rsg3DCard(
                            glowColor = if (editingInvestment != null) RsgCyanGlow else RsgGoldPrimary,
                            cornerRadius = 22.dp,
                            depthHeight = 5.dp,
                            contentPadding = PaddingValues(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("investment_entry_form_card")
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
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
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(RsgGoldPrimary.copy(alpha = 0.18f))
                                    ) {
                                        Icon(
                                            imageVector = if (editingInvestment != null) Icons.Default.Edit else Icons.Default.AddCircle,
                                            contentDescription = "Add Investment",
                                            tint = RsgGoldPrimary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = if (editingInvestment != null) {
                                                "Update Investment (${editingInvestment?.projectCode})"
                                            } else {
                                                "১) Add Investment / বিনিয়োগ যোগ"
                                            },
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                            color = RsgTextPrimary
                                        )
                                        Text(
                                            text = "বিনিয়োগ করলে ড্যাশবোর্ড ক্যাশ ব্যালেন্স থেকে টাকা কেটে নেওয়া হবে",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = RsgGoldPrimary
                                        )
                                    }
                                }

                                // Live Cash Balance Deduction Preview
                                Surface(
                                    color = RsgSurfaceElevated.copy(alpha = 0.9f),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, RsgBorderSubtle),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp)
                                    ) {
                                        Column {
                                            Text("বর্তমান ক্যাশ ব্যালেন্স", style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
                                            Text(
                                                SecurityUtils.formatCurrency(uiState.cashBalance, currency),
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                                color = RsgEmeraldGlow
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("বিনিয়োগের পর ক্যাশ", style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
                                            Text(
                                                SecurityUtils.formatCurrency(projectedCash, currency),
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                                color = if (projectedCash >= 0.0) RsgCyanGlow else RsgRoseGlow
                                            )
                                        }
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedTextField(
                                        value = projectCode,
                                        onValueChange = { projectCode = it },
                                        label = { Text("Project Code") },
                                        singleLine = true,
                                        colors = rsgTextFieldColors(),
                                        modifier = Modifier
                                            .weight(0.38f)
                                            .testTag("inv_code_input")
                                    )
                                    OutlinedTextField(
                                        value = title,
                                        onValueChange = { title = it },
                                        label = { Text("প্রজেক্টের নাম *") },
                                        placeholder = { Text("যেমন: এগ্রো ফার্ম শেয়ার") },
                                        singleLine = true,
                                        colors = rsgTextFieldColors(),
                                        modifier = Modifier
                                            .weight(0.62f)
                                            .testTag("inv_title_input")
                                    )
                                }

                                Text(
                                    text = "Sector / খাত:",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = RsgGoldPrimary
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                ) {
                                    INVESTMENT_CATEGORIES.forEach { cat ->
                                        val selected = category.equals(cat, ignoreCase = true)
                                        Surface(
                                            color = if (selected) RsgGoldPrimary else RsgSurfaceElevated,
                                            shape = RoundedCornerShape(50),
                                            border = BorderStroke(1.dp, if (selected) RsgGoldPrimary else RsgBorderSubtle),
                                            modifier = Modifier.clickable { category = cat }
                                        ) {
                                            Text(
                                                text = cat,
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = if (selected) {
                                                    if (isLogoTheme) Color.White else Color.Black
                                                } else RsgTextSecondary,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                            )
                                        }
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedTextField(
                                        value = investedAmountText,
                                        onValueChange = { investedAmountText = it },
                                        label = { Text("বিনিয়োগ পরিমাণ ($currency) *") },
                                        placeholder = { Text("50000") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        colors = rsgTextFieldColors(),
                                        modifier = Modifier
                                            .weight(1.2f)
                                            .testTag("inv_amount_input")
                                    )
                                    OutlinedTextField(
                                        value = expectedRoiText,
                                        onValueChange = { expectedRoiText = it },
                                        label = { Text("সম্ভাব্য ROI %") },
                                        placeholder = { Text("18.0") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        colors = rsgTextFieldColors(),
                                        modifier = Modifier
                                            .weight(0.8f)
                                            .testTag("inv_roi_input")
                                    )
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedTextField(
                                        value = startDate,
                                        onValueChange = { startDate = it },
                                        label = { Text("বিনিয়োগের তারিখ") },
                                        singleLine = true,
                                        colors = rsgTextFieldColors(),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = maturityDate,
                                        onValueChange = { maturityDate = it },
                                        label = { Text("মেয়াদ শেষ তারিখ") },
                                        singleLine = true,
                                        colors = rsgTextFieldColors(),
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                OutlinedTextField(
                                    value = managedBy,
                                    onValueChange = { managedBy = it },
                                    label = { Text("দায়িত্বপ্রাপ্ত ব্যক্তি (Managed By)") },
                                    singleLine = true,
                                    colors = rsgTextFieldColors(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("inv_manager_input")
                                )

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                ) {
                                    uiState.members.filter { it.isActive }.forEach { member ->
                                        val label = "${member.name} (${member.memberId})"
                                        val isChosen = managedBy == label || managedBy == member.name
                                        Surface(
                                            color = if (isChosen) RsgCyanGlow.copy(alpha = 0.22f) else RsgSurfaceElevated,
                                            shape = RoundedCornerShape(50),
                                            border = BorderStroke(1.dp, if (isChosen) RsgCyanGlow else RsgBorderSubtle),
                                            modifier = Modifier.clickable { managedBy = label }
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isChosen) RsgCyanGlow else RsgTextSecondary,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }

                                if (editingInvestment != null) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                    ) {
                                        Text(
                                            text = "Status:",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = RsgTextSecondary
                                        )
                                        INVESTMENT_STATUSES.forEach { st ->
                                            val selected = status == st
                                            Surface(
                                                color = if (selected) RsgEmeraldGlow else RsgSurfaceElevated,
                                                shape = RoundedCornerShape(50),
                                                modifier = Modifier.clickable { status = st }
                                            ) {
                                                Text(
                                                    text = st.replace("_", " "),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = if (selected) {
                                                        if (isLogoTheme) Color.White else Color.Black
                                                    } else RsgTextSecondary,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = description,
                                    onValueChange = { description = it },
                                    label = { Text("বিস্তারিত বিবরণ / শর্তাবলি") },
                                    placeholder = { Text("প্রজেক্টের বিবরণ বা নোট লিখুন...") },
                                    minLines = 2,
                                    maxLines = 3,
                                    colors = rsgTextFieldColors(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("inv_desc_input")
                                )

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (editingInvestment != null) {
                                        Rsg3DButton(
                                            text = "Cancel Edit",
                                            accentColor = RsgRoseGlow,
                                            textColor = Color.White,
                                            onClick = { resetAddForm() },
                                            modifier = Modifier.weight(0.42f)
                                        )
                                    }

                                    Rsg3DButton(
                                        text = if (editingInvestment != null) "Update Investment" else "বিনিয়োগ যোগ করুন",
                                        icon = Icons.Default.CheckCircle,
                                        accentColor = RsgGoldPrimary,
                                        onClick = {
                                            val amt = investedAmountText.toDoubleOrNull()
                                            if (title.isBlank() || amt == null || amt <= 0.0) {
                                                onFeedback("অনুগ্রহ করে প্রজেক্টের নাম এবং সঠিক বিনিয়োগ পরিমাণ লিখুন।")
                                                return@Rsg3DButton
                                            }
                                            val roi = expectedRoiText.toDoubleOrNull() ?: 15.0
                                            val retAmt = returnedAmountText.toDoubleOrNull() ?: 0.0
                                            val existing = editingInvestment
                                            if (existing != null) {
                                                onUpdateInvestment(
                                                    existing, projectCode, title, category, amt, roi,
                                                    retAmt, startDate, maturityDate, managedBy, status, description
                                                )
                                            } else {
                                                onAddInvestment(
                                                    projectCode, title, category, amt, roi,
                                                    0.0, startDate, maturityDate, managedBy, "ACTIVE", description
                                                )
                                            }
                                            resetAddForm()
                                            activeTab = InvestmentCardTab.INVESTMENT_LIST
                                        },
                                        modifier = Modifier
                                            .weight(0.58f)
                                            .testTag("save_investment_btn")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            InvestmentCardTab.INVESTMENT_LIST -> {
                item {
                    Rsg3DCard(
                        glowColor = RsgCyanGlow,
                        cornerRadius = 20.dp,
                        depthHeight = 4.5.dp,
                        contentPadding = PaddingValues(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("investment_list_cash_summary_card")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "বিনিয়োগ ও ক্যাশ ব্যালেন্স হিসাব",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = RsgGoldPrimary
                            )
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column {
                                    Text("বাকি মূলধন", style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
                                    Text(
                                        SecurityUtils.formatCurrency(uiState.activeInvestedCapital, currency),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = RsgCyanGlow
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("প্রফিট সহ বাকি", style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
                                    Text(
                                        SecurityUtils.formatCurrency(uiState.totalRemainingWithProfit, currency),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = RsgEmeraldGlow
                                    )
                                }
                            }
                            HorizontalDivider(color = RsgBorderSubtle.copy(alpha = 0.6f))
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column {
                                    Text("ক্যাশ ব্যালেন্স", style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
                                    Text(
                                        SecurityUtils.formatCurrency(uiState.cashBalance, currency),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = RsgGoldPrimary
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("ক্যাশ + প্রফিট সহ বাকি", style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
                                    Text(
                                        SecurityUtils.formatCurrency(uiState.cashBalance + uiState.totalRemainingWithProfit, currency),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = RsgVioletGlow
                                    )
                                }
                            }
                            Text(
                                text = "ক্যাশ + বাকি মূলধন: ${SecurityUtils.formatCurrency(uiState.cashBalance + uiState.activeInvestedCapital, currency)} • মোট বিনিয়োগ: ${SecurityUtils.formatCurrency(uiState.totalInvested, currency)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = RsgTextSecondary
                            )
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Search Investments",
                                    tint = RsgGoldPrimary
                                )
                            },
                            placeholder = { Text("প্রজেক্ট নাম, কোড বা খাত দিয়ে খুঁজুন...") },
                            singleLine = true,
                            colors = rsgTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("investment_search_input")
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            val allCats = listOf("ALL") + INVESTMENT_CATEGORIES
                            allCats.forEach { cat ->
                                val selected = selectedCategoryFilter == cat
                                Surface(
                                    color = if (selected) RsgCyanGlow else RsgSurfaceCard,
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, if (selected) RsgCyanGlow else RsgBorderSubtle),
                                    modifier = Modifier.clickable { selectedCategoryFilter = cat }
                                ) {
                                    Text(
                                        text = cat,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (selected) {
                                            if (isLogoTheme) Color.White else Color.Black
                                        } else RsgTextSecondary,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (filteredInvestments.isEmpty()) {
                    item {
                        Rsg3DCard(
                            glowColor = RsgBorderSubtle,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                                    contentDescription = null,
                                    tint = RsgTextMuted,
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "কোনো বিনিয়োগের তথ্য পাওয়া যায়নি।",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = RsgTextSecondary
                                )
                            }
                        }
                    }
                } else {
                    items(filteredInvestments, key = { it.id }) { inv ->
                        val statusColor = when (inv.status) {
                            "ACTIVE" -> RsgEmeraldGlow
                            "PROFIT_SHARED" -> RsgGoldPrimary
                            "COMPLETED" -> RsgCyanGlow
                            else -> RsgVioletGlow
                        }
                        val recoveryProgress = if (inv.investedAmount > 0.0) {
                            ((inv.withdrawnAmount + inv.lossAmount) / inv.investedAmount).toFloat().coerceIn(0f, 1f)
                        } else 0f

                        Rsg3DCard(
                            glowColor = statusColor,
                            cornerRadius = 20.dp,
                            depthHeight = 5.dp,
                            contentPadding = PaddingValues(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("investment_card_${inv.projectCode}")
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Surface(
                                            color = RsgGoldPrimary.copy(alpha = 0.18f),
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, RsgGoldPrimary.copy(alpha = 0.5f))
                                        ) {
                                            Text(
                                                text = inv.projectCode,
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                                color = RsgGoldPrimary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            color = RsgCyanGlow.copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = inv.category,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = RsgCyanGlow,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }

                                    Surface(
                                        color = statusColor.copy(alpha = 0.18f),
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f))
                                    ) {
                                        Text(
                                            text = inv.status.replace("_", " "),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                            color = statusColor,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                Text(
                                    text = inv.title,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                    color = RsgTextPrimary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = inv.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = RsgTextSecondary
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                // Detailed Financial Breakdown Box (Invested / Profit / Loss / Withdrawn / Remaining)
                                Surface(
                                    color = RsgSurfaceElevated.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, RsgBorderSubtle),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp)
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column {
                                                Text("বিনিয়োগ (INVESTED)", style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
                                                Text(
                                                    SecurityUtils.formatCurrency(inv.investedAmount, currency),
                                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                                    color = RsgGoldPrimary
                                                )
                                            }
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text("লাভ (PROFIT)", style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
                                                Text(
                                                    "+${SecurityUtils.formatCurrency(inv.effectiveProfitAmount, currency)}",
                                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                                    color = RsgEmeraldGlow
                                                )
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text("ক্ষতি (LOSS)", style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
                                                Text(
                                                    "-${SecurityUtils.formatCurrency(inv.lossAmount, currency)}",
                                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                                    color = RsgRoseGlow
                                                )
                                            }
                                        }
                                        HorizontalDivider(color = RsgBorderSubtle.copy(alpha = 0.6f))
                                        Row(
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "ফেরত (Withdrawn): ${SecurityUtils.formatCurrency(inv.withdrawnAmount, currency)}",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = RsgVioletGlow
                                            )
                                            Text(
                                                text = "বাকি মূলধন: ${SecurityUtils.formatCurrency(inv.remainingPrincipal, currency)}",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = RsgCyanGlow
                                            )
                                        }
                                        Row(
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "প্রফিট সহ বাকি: ${SecurityUtils.formatCurrency(inv.remainingWithProfit, currency)}",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                                color = RsgEmeraldGlow
                                            )
                                            Text(
                                                text = "ক্যাশ সহ: ${SecurityUtils.formatCurrency(uiState.cashBalance + inv.remainingWithProfit, currency)}",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = RsgGoldPrimary
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Lead: ${inv.managedBy}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = RsgTextSecondary
                                    )
                                    Text(
                                        text = "${inv.startDate}" + if (inv.maturityDate.isNotBlank()) " → ${inv.maturityDate}" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = RsgTextMuted
                                    )
                                }

                                Spacer(modifier = Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { recoveryProgress },
                                    color = RsgVioletGlow,
                                    trackColor = RsgBorderSubtle,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50))
                                )

                                Spacer(modifier = Modifier.height(12.dp))
                                HorizontalDivider(color = RsgBorderSubtle)
                                Spacer(modifier = Modifier.height(10.dp))

                                // Quick P&L + Withdrawal Shortcuts for Admins
                                if (canEdit) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Surface(
                                            color = RsgEmeraldGlow.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, RsgEmeraldGlow.copy(alpha = 0.55f)),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable {
                                                    selectedPlInvestmentId = inv.id
                                                    activeTab = InvestmentCardTab.PROFIT_LOSS
                                                }
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center,
                                                modifier = Modifier.padding(vertical = 8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.SwapVert,
                                                    contentDescription = "Profit/Loss",
                                                    tint = RsgEmeraldGlow,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "লাভ-ক্ষতি",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = RsgEmeraldGlow
                                                )
                                            }
                                        }

                                        Surface(
                                            color = RsgVioletGlow.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, RsgVioletGlow.copy(alpha = 0.55f)),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable {
                                                    selectedWithdrawInvestmentId = inv.id
                                                    activeTab = InvestmentCardTab.WITHDRAWAL
                                                }
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center,
                                                modifier = Modifier.padding(vertical = 8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.ArrowDownward,
                                                    contentDescription = "Withdrawal",
                                                    tint = RsgVioletGlow,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "ফেরত (Withdraw)",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = RsgVioletGlow
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                }

                                // Receipt PDF, View Receipt, Edit & Delete
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Rsg3DButton(
                                        text = "Receipt PDF",
                                        icon = Icons.Default.PictureAsPdf,
                                        accentColor = RsgEmeraldGlow,
                                        onClick = {
                                            val receiptData = OfficialReceiptData(
                                                receiptNumber = "RSG-RCPT-${inv.projectCode}-${100 + inv.id}",
                                                date = inv.startDate,
                                                recipientName = inv.managedBy,
                                                memberId = inv.projectCode,
                                                recipientEmail = currentUser?.email ?: "",
                                                mobile = currentUser?.mobile ?: "",
                                                receiptCategory = "Investment Allocation",
                                                paymentMethod = "RSG Treasury Transfer",
                                                amount = inv.investedAmount,
                                                projectOrReference = "${inv.projectCode} • ${inv.title} (${inv.category})",
                                                description = "${inv.description} | Expected ROI: ${inv.expectedReturnRate}% | Profit: ${SecurityUtils.formatCurrency(inv.effectiveProfitAmount, currency)} | Loss: ${SecurityUtils.formatCurrency(inv.lossAmount, currency)} | Withdrawn: ${SecurityUtils.formatCurrency(inv.withdrawnAmount, currency)}",
                                                issuedBy = inv.addedBy,
                                                status = inv.status,
                                                isIncomeFlow = false
                                            )
                                            val bytes = PhoneDownloadManager.buildOfficialReceiptPdfBytes(
                                                context = context,
                                                receipt = receiptData,
                                                currencySymbol = currency,
                                                uiState = uiState
                                            )
                                            pendingSingleReceiptPdfBytes = bytes
                                            saveSingleReceiptPdfLauncher.launch("RSG_Receipt_${inv.projectCode}_${inv.startDate}.pdf")
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("inv_direct_pdf_${inv.projectCode}")
                                    )

                                    Rsg3DButton(
                                        text = "View Receipt",
                                        icon = Icons.Default.Receipt,
                                        accentColor = RsgGoldPrimary,
                                        onClick = { onOpenReceiptForInvestment(inv) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("inv_open_receipt_${inv.projectCode}")
                                    )

                                    if (canEdit) {
                                        IconButton(
                                            onClick = { editingInvestment = inv },
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(RsgCyanGlow.copy(alpha = 0.15f))
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = "Edit Investment",
                                                tint = RsgCyanGlow,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }

                                        IconButton(
                                            onClick = { onDeleteInvestment(inv) },
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(RsgRoseGlow.copy(alpha = 0.15f))
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Delete Investment",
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
            }

            InvestmentCardTab.PROFIT_LOSS -> {
                item {
                    Rsg3DCard(
                        glowColor = netPlColor,
                        cornerRadius = 20.dp,
                        depthHeight = 4.5.dp,
                        contentPadding = PaddingValues(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "৩) Profit / Loss (লাভ-ক্ষতি)",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = RsgTextPrimary
                            )
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column {
                                    Text("মোট লাভ (Profit)", style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
                                    Text(
                                        "+${SecurityUtils.formatCurrency(uiState.totalInvestmentProfit, currency)}",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = RsgEmeraldGlow
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("মোট ক্ষতি (Loss)", style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
                                    Text(
                                        "-${SecurityUtils.formatCurrency(uiState.totalInvestmentLoss, currency)}",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = RsgRoseGlow
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("নিট লাভ/ক্ষতি", style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
                                    Text(
                                        "$netPlSign${SecurityUtils.formatCurrency(abs(netPl), currency)}",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = netPlColor
                                    )
                                }
                            }
                            Text(
                                text = "বিঃদ্রঃ লাভ যোগ করলে তা শুধু 'প্রফিট সহ বাকি' হিসাবে যোগ হবে, সরাসরি ক্যাশ ব্যালেন্সে যোগ হবে না। ফেরত (Withdrawal) দিলে ক্যাশ ব্যালেন্সে এড হবে।",
                                style = MaterialTheme.typography.labelSmall,
                                color = RsgTextSecondary
                            )
                        }
                    }
                }

                item {
                    if (!canEdit) {
                        AdminOnlyNoticeCard(
                            title = "Admin Access Only (লাভ-ক্ষতি এন্ট্রি)",
                            message = "শুধুমাত্র ৩ জন অ্যাডমিন (Super Admin, Member Admin, Finance Admin) লাভ বা ক্ষতি এন্ট্রি করতে পারবেন।"
                        )
                    } else if (selectedPlInvestment == null) {
                        AdminOnlyNoticeCard(
                            title = "কোনো বিনিয়োগ পাওয়া যায়নি",
                            message = "লাভ বা ক্ষতি যোগ করার আগে প্রথমে '১) Add Investment' থেকে একটি বিনিয়োগ যোগ করুন।"
                        )
                    } else {
                        Rsg3DCard(
                            glowColor = if (isProfitSelection) RsgEmeraldGlow else RsgRoseGlow,
                            cornerRadius = 20.dp,
                            depthHeight = 5.dp,
                            contentPadding = PaddingValues(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profit_loss_form_card")
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "বিনিয়োগ প্রজেক্ট নির্বাচন করুন:",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = RsgGoldPrimary
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                ) {
                                    uiState.investments.forEach { inv ->
                                        val isChosen = inv.id == selectedPlInvestment.id
                                        Surface(
                                            color = if (isChosen) RsgGoldPrimary.copy(alpha = 0.22f) else RsgSurfaceElevated,
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.5.dp, if (isChosen) RsgGoldPrimary else RsgBorderSubtle),
                                            modifier = Modifier.clickable { selectedPlInvestmentId = inv.id }
                                        ) {
                                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                                Text(
                                                    text = "${inv.projectCode} • ${inv.title}",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                                    color = if (isChosen) RsgGoldPrimary else RsgTextPrimary
                                                )
                                                Text(
                                                    text = "বিনিয়োগ: ${SecurityUtils.formatCurrency(inv.investedAmount, currency)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = RsgTextSecondary
                                                )
                                            }
                                        }
                                    }
                                }

                                // Profit / Loss Type Toggle
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Surface(
                                        color = if (isProfitSelection) RsgEmeraldGlow else RsgSurfaceElevated,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.5.dp, if (isProfitSelection) RsgEmeraldGlow else RsgBorderSubtle),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("pl_type_profit")
                                            .clickable { isProfitSelection = true }
                                    ) {
                                        Text(
                                            text = "লাভ (+ Profit)",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                            color = if (isProfitSelection) {
                                                if (isLogoTheme) Color.White else Color.Black
                                            } else RsgEmeraldGlow,
                                            modifier = Modifier.padding(vertical = 12.dp, horizontal = 12.dp)
                                        )
                                    }
                                    Surface(
                                        color = if (!isProfitSelection) RsgRoseGlow else RsgSurfaceElevated,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.5.dp, if (!isProfitSelection) RsgRoseGlow else RsgBorderSubtle),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("pl_type_loss")
                                            .clickable { isProfitSelection = false }
                                    ) {
                                        Text(
                                            text = "ক্ষতি (- Loss)",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                            color = if (!isProfitSelection) Color.White else RsgRoseGlow,
                                            modifier = Modifier.padding(vertical = 12.dp, horizontal = 12.dp)
                                        )
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedTextField(
                                        value = plAmountText,
                                        onValueChange = { plAmountText = it },
                                        label = { Text(if (isProfitSelection) "লাভের পরিমাণ ($currency) *" else "ক্ষতির পরিমাণ ($currency) *") },
                                        placeholder = { Text("5000") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        colors = rsgTextFieldColors(),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("pl_amount_input")
                                    )
                                    OutlinedTextField(
                                        value = plDate,
                                        onValueChange = { plDate = it },
                                        label = { Text("তারিখ") },
                                        singleLine = true,
                                        colors = rsgTextFieldColors(),
                                        modifier = Modifier.weight(0.8f)
                                    )
                                }

                                OutlinedTextField(
                                    value = plNote,
                                    onValueChange = { plNote = it },
                                    label = { Text("লাভ-ক্ষতির বিবরণ / নোট") },
                                    placeholder = { Text("যেমন: মার্চ মাসের লভ্যাংশ") },
                                    singleLine = true,
                                    colors = rsgTextFieldColors(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("pl_note_input")
                                )

                                Rsg3DButton(
                                    text = if (isProfitSelection) "লাভ সংরক্ষণ করুন (+ Profit)" else "ক্ষতি সংরক্ষণ করুন (- Loss)",
                                    icon = Icons.Default.CheckCircle,
                                    accentColor = if (isProfitSelection) RsgEmeraldGlow else RsgRoseGlow,
                                    textColor = if (!isProfitSelection) Color.White else Color(0xFF080A10),
                                    onClick = {
                                        val amt = plAmountText.toDoubleOrNull()
                                        if (amt == null || amt <= 0.0) {
                                            onFeedback("সঠিক লাভ বা ক্ষতির পরিমাণ লিখুন।")
                                            return@Rsg3DButton
                                        }
                                        onRecordProfitLoss(selectedPlInvestment, isProfitSelection, amt, plDate, plNote)
                                        plAmountText = ""
                                        plNote = ""
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("save_profit_loss_btn")
                                )
                            }
                        }
                    }
                }

                // Per-Project Profit / Loss Breakdown List
                items(uiState.investments, key = { "pl_${it.id}" }) { inv ->
                    val net = inv.netProfitOrLoss
                    val color = if (net >= 0) RsgEmeraldGlow else RsgRoseGlow
                    Rsg3DCard(
                        glowColor = color,
                        cornerRadius = 16.dp,
                        depthHeight = 3.5.dp,
                        contentPadding = PaddingValues(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${inv.projectCode} • ${inv.title}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = RsgTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "লাভ: +${SecurityUtils.formatCurrency(inv.effectiveProfitAmount, currency)} | ক্ষতি: -${SecurityUtils.formatCurrency(inv.lossAmount, currency)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RsgTextSecondary
                                )
                            }
                            Text(
                                text = "${if (net >= 0) "+" else "-"}${SecurityUtils.formatCurrency(abs(net), currency)}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = color
                            )
                        }
                    }
                }
            }

            InvestmentCardTab.WITHDRAWAL -> {
                item {
                    Rsg3DCard(
                        glowColor = RsgVioletGlow,
                        cornerRadius = 20.dp,
                        depthHeight = 4.5.dp,
                        contentPadding = PaddingValues(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "৪) Withdrawal / ফেরত",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = RsgTextPrimary
                            )
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column {
                                    Text("মোট বিনিয়োগ", style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
                                    Text(
                                        SecurityUtils.formatCurrency(uiState.totalInvested, currency),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = RsgGoldPrimary
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("মোট ফেরত (Withdrawn)", style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
                                    Text(
                                        SecurityUtils.formatCurrency(uiState.totalInvestmentWithdrawn, currency),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = RsgVioletGlow
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("বাকি মূলধন", style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
                                    Text(
                                        SecurityUtils.formatCurrency(uiState.activeInvestedCapital, currency),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = RsgCyanGlow
                                    )
                                }
                            }
                            HorizontalDivider(color = RsgBorderSubtle.copy(alpha = 0.5f))
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "প্রফিট সহ বাকি: ${SecurityUtils.formatCurrency(uiState.totalRemainingWithProfit, currency)}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = RsgEmeraldGlow
                                )
                                Text(
                                    text = "ক্যাশ+বাকি: ${SecurityUtils.formatCurrency(uiState.cashBalance + uiState.totalRemainingWithProfit, currency)}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = RsgGoldPrimary
                                )
                            }
                            Text(
                                text = "বিঃদ্রঃ বিনিয়োগের টাকা ফেরত (Withdraw) দিলে তা সরাসরি ড্যাশবোর্ডের ক্যাশ ব্যালেন্সে এড হবে।",
                                style = MaterialTheme.typography.labelSmall,
                                color = RsgTextSecondary
                            )
                        }
                    }
                }

                item {
                    if (!canEdit) {
                        AdminOnlyNoticeCard(
                            title = "Admin Access Only (বিনিয়োগ ফেরত)",
                            message = "শুধুমাত্র ৩ জন অ্যাডমিন (Super Admin, Member Admin, Finance Admin) বিনিয়োগের টাকা ফেরত বা উত্তোলন রেকর্ড করতে পারবেন।"
                        )
                    } else if (selectedWithdrawInvestment == null) {
                        AdminOnlyNoticeCard(
                            title = "কোনো বিনিয়োগ পাওয়া যায়নি",
                            message = "টাকা ফেরত নেওয়ার আগে প্রথমে '১) Add Investment' থেকে বিনিয়োগ যোগ করুন।"
                        )
                    } else {
                        val wAmt = withdrawAmountText.toDoubleOrNull() ?: 0.0
                        val projectedCash = uiState.cashBalance + wAmt

                        Rsg3DCard(
                            glowColor = RsgVioletGlow,
                            cornerRadius = 20.dp,
                            depthHeight = 5.dp,
                            contentPadding = PaddingValues(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("withdrawal_form_card")
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "কোন বিনিয়োগ থেকে টাকা ফেরত নেবেন?",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = RsgVioletGlow
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                ) {
                                    uiState.investments.forEach { inv ->
                                        val isChosen = inv.id == selectedWithdrawInvestment.id
                                        Surface(
                                            color = if (isChosen) RsgVioletGlow.copy(alpha = 0.22f) else RsgSurfaceElevated,
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.5.dp, if (isChosen) RsgVioletGlow else RsgBorderSubtle),
                                            modifier = Modifier.clickable { selectedWithdrawInvestmentId = inv.id }
                                        ) {
                                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                                Text(
                                                    text = "${inv.projectCode} • ${inv.title}",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                                    color = if (isChosen) RsgVioletGlow else RsgTextPrimary
                                                )
                                                Text(
                                                    text = "বাকি: ${SecurityUtils.formatCurrency(inv.remainingPrincipal, currency)} | লাভসহ: ${SecurityUtils.formatCurrency(inv.remainingWithProfit, currency)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = RsgTextSecondary
                                                )
                                            }
                                        }
                                    }
                                }

                                Surface(
                                    color = RsgSurfaceElevated.copy(alpha = 0.9f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, RsgBorderSubtle),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp)
                                    ) {
                                        Column {
                                            Text(
                                                text = "বাকি মূলধন: ${SecurityUtils.formatCurrency(selectedWithdrawInvestment.remainingPrincipal, currency)}",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = RsgCyanGlow
                                            )
                                            Text(
                                                text = "প্রফিট সহ বাকি: ${SecurityUtils.formatCurrency(selectedWithdrawInvestment.remainingWithProfit, currency)}",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                                color = RsgEmeraldGlow
                                            )
                                            Text(
                                                text = "ইতোমধ্যে ফেরত: ${SecurityUtils.formatCurrency(selectedWithdrawInvestment.withdrawnAmount, currency)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = RsgTextSecondary
                                            )
                                        }
                                        if (selectedWithdrawInvestment.remainingPrincipal > 0.0) {
                                            Surface(
                                                color = RsgVioletGlow.copy(alpha = 0.22f),
                                                shape = RoundedCornerShape(50),
                                                border = BorderStroke(1.dp, RsgVioletGlow),
                                                modifier = Modifier
                                                    .testTag("withdraw_fill_all_btn")
                                                    .clickable {
                                                        withdrawAmountText = SecurityUtils.formatPlainNumber(selectedWithdrawInvestment.remainingPrincipal)
                                                        withdrawMarkCompleted = true
                                                    }
                                            ) {
                                                Text(
                                                    text = "সম্পূর্ণ ফেরত",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = RsgVioletGlow,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedTextField(
                                        value = withdrawAmountText,
                                        onValueChange = { withdrawAmountText = it },
                                        label = { Text("ফেরতের পরিমাণ ($currency) *") },
                                        placeholder = { Text("25000") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        colors = rsgTextFieldColors(),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("withdraw_amount_input")
                                    )
                                    OutlinedTextField(
                                        value = withdrawDate,
                                        onValueChange = { withdrawDate = it },
                                        label = { Text("তারিখ") },
                                        singleLine = true,
                                        colors = rsgTextFieldColors(),
                                        modifier = Modifier.weight(0.8f)
                                    )
                                }

                                OutlinedTextField(
                                    value = withdrawNote,
                                    onValueChange = { withdrawNote = it },
                                    label = { Text("ফেরত নোট / বিবরণ") },
                                    placeholder = { Text("যেমন: মূলধন ফেরত ক্যাশে জমা") },
                                    singleLine = true,
                                    colors = rsgTextFieldColors(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("withdraw_note_input")
                                )

                                Surface(
                                    color = if (withdrawMarkCompleted) RsgEmeraldGlow.copy(alpha = 0.2f) else RsgSurfaceElevated,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, if (withdrawMarkCompleted) RsgEmeraldGlow else RsgBorderSubtle),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("withdraw_mark_completed_chip")
                                        .clickable { withdrawMarkCompleted = !withdrawMarkCompleted }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Mark Completed",
                                            tint = if (withdrawMarkCompleted) RsgEmeraldGlow else RsgTextMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "প্রজেক্ট সম্পন্ন (COMPLETED) হিসেবে চিহ্নিত করুন",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = if (withdrawMarkCompleted) RsgEmeraldGlow else RsgTextSecondary
                                        )
                                    }
                                }

                                if (wAmt > 0.0) {
                                    Text(
                                        text = "ক্যাশ ব্যালেন্স আপডেট: ${SecurityUtils.formatCurrency(uiState.cashBalance, currency)} → ${SecurityUtils.formatCurrency(projectedCash, currency)}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = RsgEmeraldGlow
                                    )
                                }

                                Rsg3DButton(
                                    text = "ফেরত ক্যাশ ব্যালেন্সে যোগ করুন",
                                    icon = Icons.Default.ArrowDownward,
                                    accentColor = RsgVioletGlow,
                                    textColor = Color.White,
                                    onClick = {
                                        val amt = withdrawAmountText.toDoubleOrNull()
                                        if (amt == null || amt <= 0.0) {
                                            onFeedback("সঠিক ফেরতের পরিমাণ লিখুন।")
                                            return@Rsg3DButton
                                        }
                                        onWithdrawInvestment(
                                            selectedWithdrawInvestment,
                                            amt,
                                            withdrawMarkCompleted,
                                            withdrawDate,
                                            withdrawNote
                                        )
                                        withdrawAmountText = ""
                                        withdrawNote = ""
                                        withdrawMarkCompleted = false
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("save_withdrawal_btn")
                                )
                            }
                        }
                    }
                }

                // Per-Project Withdrawal Status List
                items(uiState.investments, key = { "wd_${it.id}" }) { inv ->
                    Rsg3DCard(
                        glowColor = RsgVioletGlow,
                        cornerRadius = 16.dp,
                        depthHeight = 3.5.dp,
                        contentPadding = PaddingValues(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${inv.projectCode} • ${inv.title}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = RsgTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "মূলধন বাকি: ${SecurityUtils.formatCurrency(inv.remainingPrincipal, currency)} | প্রফিট সহ: ${SecurityUtils.formatCurrency(inv.remainingWithProfit, currency)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RsgTextSecondary
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = SecurityUtils.formatCurrency(inv.withdrawnAmount, currency),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = RsgVioletGlow
                                )
                                Text(
                                    text = inv.status,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RsgCyanGlow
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
private fun InvestmentMenu3DCard(
    numberLabel: String,
    title: String,
    bengaliTitle: String,
    summaryText: String,
    icon: ImageVector,
    accentColor: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLogoTheme = LocalRsgTheme.current.isLogoWallpaper
    Rsg3DCard(
        glowColor = accentColor,
        cornerRadius = 18.dp,
        depthHeight = if (isSelected) 6.dp else 3.5.dp,
        contentPadding = PaddingValues(12.dp),
        onClick = onClick,
        modifier = modifier.then(
            if (isSelected) {
                Modifier.border(
                    width = 2.dp,
                    color = accentColor,
                    shape = RoundedCornerShape(18.dp)
                )
            } else {
                Modifier
            }
        )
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
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = 0.22f))
                        .border(1.dp, accentColor.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Surface(
                    color = if (isSelected) accentColor else accentColor.copy(alpha = 0.16f),
                    shape = CircleShape
                ) {
                    Text(
                        text = numberLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = if (isSelected) {
                            if (isLogoTheme || accentColor == RsgRoseGlow || accentColor == RsgVioletGlow) Color.White else Color.Black
                        } else accentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = RsgTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = bengaliTitle,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = summaryText,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = RsgTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AdminOnlyNoticeCard(
    title: String,
    message: String
) {
    Rsg3DCard(
        glowColor = RsgVioletGlow,
        cornerRadius = 18.dp,
        depthHeight = 4.dp,
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = "Member View-Only",
                tint = RsgGoldPrimary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = RsgGoldPrimary
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.labelSmall,
                    color = RsgTextSecondary
                )
            }
        }
    }
}
