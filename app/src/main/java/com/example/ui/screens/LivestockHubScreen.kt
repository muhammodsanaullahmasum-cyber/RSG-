package com.example.ui.screens

import android.content.Context
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AnimalFinancialSummary
import com.example.data.LivestockAgreementEntity
import com.example.data.LivestockAnimalEntity
import com.example.data.LivestockCaretakerEntity
import com.example.data.LivestockConstants
import com.example.data.LivestockExpenseEntity
import com.example.data.LivestockHealthRecordEntity
import com.example.data.LivestockProfitDistributionEntity
import com.example.data.LivestockSaleEntity
import com.example.data.RsgAvatarCodec
import com.example.data.SecurityUtils
import com.example.ui.components.Rsg3DButton
import com.example.ui.components.Rsg3DCard
import com.example.ui.components.copyUriToInternalStorage
import com.example.ui.theme.RsgBorderSubtle
import com.example.ui.theme.RsgCoralGlow
import com.example.ui.theme.RsgCyanGlow
import com.example.ui.theme.RsgEmeraldGlow
import com.example.ui.theme.RsgGoldPrimary
import com.example.ui.theme.RsgRoseGlow
import com.example.ui.theme.RsgSkyGlow
import com.example.ui.theme.RsgSurfaceElevated
import com.example.ui.theme.RsgTealGlow
import com.example.ui.theme.RsgTextMuted
import com.example.ui.theme.RsgTextPrimary
import com.example.ui.theme.RsgTextSecondary
import com.example.ui.theme.RsgVioletGlow
import com.example.viewmodel.RsgUiState
import com.example.viewmodel.RsgViewModel

enum class LivestockTab(val label: String, val icon: ImageVector) {
    ANIMALS("1. Livestock", Icons.Default.Pets),
    PURCHASES("2. Purchase", Icons.Default.ShoppingCart),
    SALES("3. Sales", Icons.Default.Sell),
    CARETAKERS("4. Caretakers", Icons.Default.People),
    EXPENSES("5. Expenses", Icons.Default.ReceiptLong),
    PROFIT_LOSS("6. Profit & Loss", Icons.Default.TrendingUp),
    DISTRIBUTION("7. Distribution", Icons.Default.Payments),
    AGREEMENTS("8. Agreements", Icons.Default.Description),
    REPORTS("9. Reports", Icons.Default.Assessment),
    HISTORY("10. History", Icons.Default.History)
}

@Composable
fun LivestockHubScreen(
    uiState: RsgUiState,
    viewModel: RsgViewModel
) {
    var activeTabName by rememberSaveable { mutableStateOf(LivestockTab.ANIMALS.name) }
    val activeTab = remember(activeTabName) {
        LivestockTab.entries.find { it.name == activeTabName } ?: LivestockTab.ANIMALS
    }
    var historyAnimalFilter by rememberSaveable { mutableStateOf("") }

    BackHandler(enabled = activeTab != LivestockTab.ANIMALS) {
        activeTabName = LivestockTab.ANIMALS.name
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("livestock_hub_list")
    ) {
        // Executive Livestock Investment Dashboard Header (7 Required KPIs)
        item {
            LivestockExecutiveDashboardCard(
                uiState = uiState,
                activeTab = activeTab,
                onSelectTab = { activeTabName = it.name }
            )
        }

        when (activeTab) {
            LivestockTab.ANIMALS -> {
                livestockAnimalsSection(
                    uiState = uiState,
                    viewModel = viewModel,
                    onOpenHistoryForAnimal = { code ->
                        historyAnimalFilter = code
                        activeTabName = LivestockTab.HISTORY.name
                    }
                )
            }
            LivestockTab.PURCHASES -> {
                livestockPurchasesSection(uiState = uiState, viewModel = viewModel)
            }
            LivestockTab.SALES -> {
                livestockSalesSection(uiState = uiState, viewModel = viewModel)
            }
            LivestockTab.CARETAKERS -> {
                livestockCaretakersSection(uiState = uiState, viewModel = viewModel)
            }
            LivestockTab.EXPENSES -> {
                livestockExpensesSection(uiState = uiState, viewModel = viewModel)
            }
            LivestockTab.PROFIT_LOSS -> {
                livestockProfitLossSection(uiState = uiState, viewModel = viewModel)
            }
            LivestockTab.DISTRIBUTION -> {
                livestockDistributionSection(uiState = uiState, viewModel = viewModel)
            }
            LivestockTab.AGREEMENTS -> {
                livestockAgreementsSection(uiState = uiState, viewModel = viewModel)
            }
            LivestockTab.REPORTS -> {
                livestockReportsSection(
                    uiState = uiState,
                    selectedAnimalForHistory = historyAnimalFilter,
                    onFeedback = { msg, err -> viewModel.showFeedback(msg, isError = err) }
                )
            }
            LivestockTab.HISTORY -> {
                livestockHistoryAndHealthSection(
                    uiState = uiState,
                    viewModel = viewModel,
                    selectedAnimalCode = historyAnimalFilter,
                    onSelectAnimalCode = { historyAnimalFilter = it }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LivestockExecutiveDashboardCard(
    uiState: RsgUiState,
    activeTab: LivestockTab,
    onSelectTab: (LivestockTab) -> Unit
) {
    val dash = uiState.livestockDashboard
    val currency = uiState.settings.currencySymbol

    Rsg3DCard(
        glowColor = RsgSkyGlow,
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
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(RsgSkyGlow.copy(alpha = 0.2f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Pets,
                            contentDescription = "RSG Livestock Investment",
                            tint = RsgSkyGlow,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Livestock Investment Module",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = RsgTextPrimary
                        )
                        Text(
                            text = "RSG Sole Ownership • Cash Balance: ${SecurityUtils.formatCurrency(uiState.cashBalance, currency)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = RsgSkyGlow,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 7 Required Dashboard KPI Metrics in responsive 2-column FlowRow
            FlowRow(
                maxItemsInEachRow = 2,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                LivestockKpiMiniCard(
                    title = "Active Animals",
                    value = "${dash.totalActiveAnimals} / ${dash.totalAnimalCount}",
                    subtitle = "${dash.animalsAssignedToCaretakers} with Caretakers",
                    accent = RsgSkyGlow,
                    modifier = Modifier.weight(1f)
                )
                LivestockKpiMiniCard(
                    title = "Purchase Investment",
                    value = SecurityUtils.formatCurrency(dash.totalPurchaseInvestmentApproved, currency),
                    subtitle = if (dash.totalPurchaseInvestmentPending > 0) "Pending: ${SecurityUtils.formatCurrency(dash.totalPurchaseInvestmentPending, currency)}" else "Approved Capital",
                    accent = RsgCyanGlow,
                    modifier = Modifier.weight(1f)
                )
                LivestockKpiMiniCard(
                    title = "Livestock Expenses",
                    value = SecurityUtils.formatCurrency(dash.totalApprovedLivestockExpenses, currency),
                    subtitle = if (dash.totalPendingLivestockExpenses > 0) "Pending: ${SecurityUtils.formatCurrency(dash.totalPendingLivestockExpenses, currency)}" else "Approved Costs",
                    accent = RsgCoralGlow,
                    modifier = Modifier.weight(1f)
                )
                LivestockKpiMiniCard(
                    title = "Total Sales",
                    value = SecurityUtils.formatCurrency(dash.totalApprovedSales, currency),
                    subtitle = "Cap Returned: ${SecurityUtils.formatCurrency(dash.totalRsgCapitalReturned, currency)}",
                    accent = RsgEmeraldGlow,
                    modifier = Modifier.weight(1f)
                )
                LivestockKpiMiniCard(
                    title = "Realized Net P/L",
                    value = "${if (dash.realizedNetProfitOrLoss >= 0) "+" else ""}${SecurityUtils.formatCurrency(dash.realizedNetProfitOrLoss, currency)}",
                    subtitle = "RSG Share: ${SecurityUtils.formatCurrency(dash.totalRsgProfitShare, currency)}",
                    accent = if (dash.realizedNetProfitOrLoss >= 0) RsgEmeraldGlow else RsgRoseGlow,
                    modifier = Modifier.weight(1f)
                )
                LivestockKpiMiniCard(
                    title = "Caretaker Payable",
                    value = SecurityUtils.formatCurrency(dash.outstandingCaretakerPayments, currency),
                    subtitle = "Paid: ${SecurityUtils.formatCurrency(dash.paidCaretakerPayments, currency)}",
                    accent = RsgVioletGlow,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 10 Sub-Module Navigation Bar
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                LivestockTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectTab(tab) },
                        leadingIcon = {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                                )
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = RsgSkyGlow.copy(alpha = 0.25f),
                            selectedLabelColor = RsgSkyGlow,
                            selectedLeadingIconColor = RsgSkyGlow
                        ),
                        modifier = Modifier.testTag("livestock_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }
    }
}

@Composable
internal fun LivestockKpiMiniCard(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = accent.copy(alpha = 0.12f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = RsgTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = RsgTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun ApprovalBadgePill(status: String) {
    val color = when (status.uppercase()) {
        LivestockConstants.APPROVAL_APPROVED, LivestockConstants.PAYOUT_PAID, "ACTIVE" -> RsgEmeraldGlow
        LivestockConstants.APPROVAL_VERIFIED, "SOLD" -> RsgSkyGlow
        LivestockConstants.APPROVAL_PENDING, LivestockConstants.PAYOUT_UNPAID -> RsgGoldPrimary
        LivestockConstants.APPROVAL_REJECTED, "MISSING", "DECEASED" -> RsgRoseGlow
        else -> RsgVioletGlow
    }
    Surface(
        color = color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, color.copy(alpha = 0.55f))
    ) {
        Text(
            text = status.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@Composable
internal fun LivestockThumbnail(
    photoDataUri: String?,
    sizeDp: Int = 52
) {
    val bmp = remember(photoDataUri) {
        RsgAvatarCodec.decodeAvatarBitmap(photoDataUri)?.asImageBitmap()
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(RsgSurfaceElevated)
            .border(1.dp, RsgSkyGlow.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = "Livestock Photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Default.Pets,
                contentDescription = "No Photo",
                tint = RsgSkyGlow,
                modifier = Modifier.size((sizeDp / 2).dp)
            )
        }
    }
}

// =========================================================================
// MODULE 1: LIVESTOCK MANAGEMENT (ANIMAL REGISTRY, OWNERSHIP, STATUS, CRUD)
// =========================================================================
private fun androidx.compose.foundation.lazy.LazyListScope.livestockAnimalsSection(
    uiState: RsgUiState,
    viewModel: RsgViewModel,
    onOpenHistoryForAnimal: (String) -> Unit
) {
    item {
        LivestockAnimalsHeaderAndModals(
            uiState = uiState,
            viewModel = viewModel,
            onOpenHistoryForAnimal = onOpenHistoryForAnimal
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LivestockAnimalsHeaderAndModals(
    uiState: RsgUiState,
    viewModel: RsgViewModel,
    onOpenHistoryForAnimal: (String) -> Unit
) {
    val currency = uiState.settings.currencySymbol
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var statusFilter by rememberSaveable { mutableStateOf("ALL") }

    var showAddAnimalDialog by remember { mutableStateOf(false) }
    var viewingSummary by remember { mutableStateOf<AnimalFinancialSummary?>(null) }
    var editingAnimal by remember { mutableStateOf<LivestockAnimalEntity?>(null) }
    var approvingAnimal by remember { mutableStateOf<LivestockAnimalEntity?>(null) }
    var transferringAnimal by remember { mutableStateOf<LivestockAnimalEntity?>(null) }
    var deletingAnimal by remember { mutableStateOf<LivestockAnimalEntity?>(null) }

    val filtered = remember(uiState.animalFinancialSummaries, searchQuery, statusFilter) {
        uiState.animalFinancialSummaries.filter { s ->
            val a = s.animal
            val matchesStatus = statusFilter == "ALL" || a.status.equals(statusFilter, ignoreCase = true)
            val q = searchQuery.trim()
            val matchesSearch = q.isBlank() ||
                a.animalCode.contains(q, ignoreCase = true) ||
                a.category.contains(q, ignoreCase = true) ||
                a.breed.contains(q, ignoreCase = true) ||
                a.currentCaretakerName.contains(q, ignoreCase = true) ||
                a.identifyingMarks.contains(q, ignoreCase = true)
            matchesStatus && matchesSearch
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Rsg3DCard(
            glowColor = RsgTealGlow,
            cornerRadius = 18.dp,
            contentPadding = PaddingValues(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Animal Registry (${filtered.size})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = RsgTextPrimary
                        )
                        Text(
                            text = "All animals remain RSG property unless transferred by Super Admin",
                            style = MaterialTheme.typography.labelSmall,
                            color = RsgTextSecondary
                        )
                    }
                    if (uiState.canSubmitLivestockFinancial) {
                        Rsg3DButton(
                            text = "Add Animal",
                            icon = Icons.Default.Add,
                            accentColor = RsgSkyGlow,
                            textColor = Color.White,
                            testTag = "lv_add_animal_button",
                            onClick = { showAddAnimalDialog = true }
                        )
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search ID, breed, caretaker or marks") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    (listOf("ALL") + LivestockConstants.ANIMAL_STATUSES).forEach { st ->
                        FilterChip(
                            selected = statusFilter == st,
                            onClick = { statusFilter = st },
                            label = { Text(st) }
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            Rsg3DCard(glowColor = RsgBorderSubtle, contentPadding = PaddingValues(16.dp), modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "No livestock records match this filter. Use '+ Add Animal' or the Purchase tab to record a new livestock purchase.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = RsgTextMuted
                )
            }
        } else {
            filtered.forEach { summary ->
                val animal = summary.animal
                Rsg3DCard(
                    glowColor = if (animal.status == "ACTIVE") RsgSkyGlow else RsgGoldPrimary,
                    cornerRadius = 18.dp,
                    contentPadding = PaddingValues(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lv_animal_card_${animal.animalCode}")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            LivestockThumbnail(animal.photoDataUri, sizeDp = 56)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "${animal.animalCode} • ${animal.category}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = RsgTextPrimary
                                    )
                                    ApprovalBadgePill(animal.status)
                                }
                                Text(
                                    text = "${animal.breed.ifBlank { "Standard Breed" }} • ${animal.gender} • Age: ${animal.ageLabel.ifBlank { "N/A" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = RsgTextSecondary
                                )
                                Text(
                                    text = "Owner: ${animal.ownershipOwner}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = RsgEmeraldGlow
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            LivestockKpiMiniCard(
                                title = "Purchase (${animal.purchaseApprovalStatus})",
                                value = SecurityUtils.formatCurrency(animal.purchasePrice, currency),
                                subtitle = animal.purchaseDate,
                                accent = RsgCyanGlow,
                                modifier = Modifier.weight(1f)
                            )
                            LivestockKpiMiniCard(
                                title = "Approved Exp.",
                                value = SecurityUtils.formatCurrency(summary.approvedExpenses, currency),
                                subtitle = "Health Logs: ${summary.healthCount}",
                                accent = RsgCoralGlow,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Text(
                            text = "Caretaker: ${animal.currentCaretakerName.ifBlank { "Unassigned" }} • Location: ${animal.location.ifBlank { "RSG Custody" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = RsgTextSecondary
                        )

                        // Action Bar (View, Edit, Verify/Approve, Transfer, Soft Delete)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(onClick = { viewingSummary = summary }) {
                                Icon(Icons.Default.Visibility, contentDescription = "View Animal", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("View")
                            }
                            if (uiState.canManageLivestockOperations || uiState.canVerifyLivestockFinance) {
                                OutlinedButton(onClick = { editingAnimal = animal }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit Animal", modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Edit")
                                }
                            }
                            if (uiState.canVerifyLivestockFinance && animal.purchaseApprovalStatus == LivestockConstants.APPROVAL_PENDING) {
                                OutlinedButton(onClick = { viewModel.verifyAnimalPurchase(animal) }) {
                                    Icon(Icons.Default.VerifiedUser, contentDescription = "Verify Purchase", modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Verify")
                                }
                            }
                            if (uiState.canApproveLivestockFinance && !animal.isPurchaseApproved && animal.purchaseApprovalStatus != LivestockConstants.APPROVAL_REJECTED) {
                                OutlinedButton(onClick = { approvingAnimal = animal }) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = "Approve Purchase", modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Approve")
                                }
                            }
                            if (uiState.canTransferLivestockOwnership && animal.status == "ACTIVE") {
                                OutlinedButton(onClick = { transferringAnimal = animal }) {
                                    Icon(Icons.Default.SwapHoriz, contentDescription = "Transfer Ownership", modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Transfer")
                                }
                            }
                            if (uiState.canSoftDeleteLivestockFinancial) {
                                OutlinedButton(onClick = { deletingAnimal = animal }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Soft Delete", tint = RsgRoseGlow, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Delete", color = RsgRoseGlow)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddAnimalDialog) {
        AnimalPurchaseFormDialog(
            title = "Add / Purchase Livestock (${viewModel.generateNextLivestockAnimalCode()})",
            caretakers = uiState.lvCaretakers,
            isSuperAdmin = uiState.canApproveLivestockFinance,
            onDismiss = { showAddAnimalDialog = false },
            onSubmit = { cat, breed, age, gender, marks, photo, date, price, sName, sPhone, sAddr, ctCode, loc, notes, approveNow ->
                viewModel.addLivestockPurchaseAnimal(
                    category = cat,
                    breed = breed,
                    ageLabel = age,
                    gender = gender,
                    identifyingMarks = marks,
                    photoDataUri = photo,
                    purchaseDate = date,
                    purchasePrice = price,
                    sellerName = sName,
                    sellerPhone = sPhone,
                    sellerAddress = sAddr,
                    caretakerCode = ctCode,
                    location = loc,
                    notes = notes,
                    approveImmediately = approveNow
                )
                showAddAnimalDialog = false
            }
        )
    }

    editingAnimal?.let { animal ->
        AnimalEditDialog(
            animal = animal,
            caretakers = uiState.lvCaretakers,
            onDismiss = { editingAnimal = null },
            onSave = { updated ->
                viewModel.updateLivestockAnimal(updated)
                editingAnimal = null
            }
        )
    }

    viewingSummary?.let { summary ->
        val a = summary.animal
        val healthLogs = uiState.lvHealthRecords.filter { it.animalCode.equals(a.animalCode, ignoreCase = true) }
        AlertDialog(
            onDismissRequest = { viewingSummary = null },
            title = { Text("${a.animalCode} — ${a.category} (${a.breed.ifBlank { "Livestock" }})") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    LivestockThumbnail(a.photoDataUri, sizeDp = 96)
                    Text("Legal Owner: ${a.ownershipOwner}", fontWeight = FontWeight.Bold, color = RsgEmeraldGlow)
                    Text("Status: ${a.status} | Purchase Approval: ${a.purchaseApprovalStatus}")
                    Text("Age / Gender: ${a.ageLabel.ifBlank { "N/A" }} • ${a.gender}")
                    Text("Identifying Marks: ${a.identifyingMarks.ifBlank { "None recorded" }}")
                    Text("Purchase Date & Price: ${a.purchaseDate} • ${SecurityUtils.formatCurrency(a.purchasePrice, currency)}")
                    Text("Seller: ${a.sellerName.ifBlank { "N/A" }} (${a.sellerPhone})")
                    Text("Caretaker: ${a.currentCaretakerName.ifBlank { "Unassigned" }} (${a.currentCaretakerCode})")
                    Text("Location: ${a.location.ifBlank { "RSG Facility" }}")
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("Approved Expenses: ${SecurityUtils.formatCurrency(summary.approvedExpenses, currency)}")
                    summary.realizedNetProfitOrLoss?.let { pl ->
                        Text(
                            text = "Realized Net P/L: ${if (pl >= 0) "+" else ""}${SecurityUtils.formatCurrency(pl, currency)}",
                            fontWeight = FontWeight.Bold,
                            color = if (pl >= 0) RsgEmeraldGlow else RsgRoseGlow
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("Health & Vaccinations (${healthLogs.size}):", fontWeight = FontWeight.Bold)
                    if (healthLogs.isEmpty()) {
                        Text("No health records logged yet.", style = MaterialTheme.typography.bodySmall, color = RsgTextMuted)
                    } else {
                        healthLogs.take(5).forEach { h ->
                            Text("• ${h.date} [${h.recordType}] ${h.title} (${h.vetOrClinic})", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val code = a.animalCode
                    viewingSummary = null
                    onOpenHistoryForAnimal(code)
                }) {
                    Text("Open Complete History")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewingSummary = null }) { Text("Close") }
            }
        )
    }

    approvingAnimal?.let { animal ->
        AlertDialog(
            onDismissRequest = { approvingAnimal = null },
            title = { Text("Authorize Purchase ${animal.animalCode}?") },
            text = {
                Text("Approving this purchase deducts ${SecurityUtils.formatCurrency(animal.purchasePrice, currency)} from RSG Cash Balance as a permanent purchase transaction. Proceed?")
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.approveOrRejectAnimalPurchase(animal, approve = true)
                    approvingAnimal = null
                }) { Text("Approve & Cash Out", color = RsgEmeraldGlow) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        viewModel.approveOrRejectAnimalPurchase(animal, approve = false)
                        approvingAnimal = null
                    }) { Text("Reject", color = RsgRoseGlow) }
                    TextButton(onClick = { approvingAnimal = null }) { Text("Cancel") }
                }
            }
        )
    }

    transferringAnimal?.let { animal ->
        var newOwner by remember { mutableStateOf("") }
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { transferringAnimal = null },
            title = { Text("Authorized Ownership Transfer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Super Admin Authorization Required: Transfer legal ownership of ${animal.animalCode} from '${animal.ownershipOwner}'.")
                    OutlinedTextField(value = newOwner, onValueChange = { newOwner = it }, label = { Text("New Authorized Owner") }, singleLine = true)
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Transfer Reason / Deed Ref") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.transferAnimalOwnership(animal, newOwner, reason)
                    transferringAnimal = null
                }) { Text("Confirm Transfer", color = RsgGoldPrimary) }
            },
            dismissButton = {
                TextButton(onClick = { transferringAnimal = null }) { Text("Cancel") }
            }
        )
    }

    deletingAnimal?.let { animal ->
        AlertDialog(
            onDismissRequest = { deletingAnimal = null },
            title = { Text("Soft-Delete ${animal.animalCode}?") },
            text = {
                Text("This performs an authorized soft-delete (audit log & database ID remain preserved, active cash/KPI totals exclude it). Continue?")
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.softDeleteLivestockAnimal(animal)
                    deletingAnimal = null
                }) { Text("Confirm Soft-Delete", color = RsgRoseGlow) }
            },
            dismissButton = {
                TextButton(onClick = { deletingAnimal = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
internal fun AnimalPurchaseFormDialog(
    title: String,
    caretakers: List<LivestockCaretakerEntity>,
    isSuperAdmin: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        category: String,
        breed: String,
        age: String,
        gender: String,
        marks: String,
        photoUri: String?,
        purchaseDate: String,
        purchasePrice: Double,
        sellerName: String,
        sellerPhone: String,
        sellerAddress: String,
        caretakerCode: String,
        location: String,
        notes: String,
        approveImmediately: Boolean
    ) -> Unit
) {
    val context = LocalContext.current
    var category by remember { mutableStateOf("Cow") }
    var breed by remember { mutableStateOf("") }
    var age by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf("Male") }
    var marks by remember { mutableStateOf("") }
    var photoUri by remember { mutableStateOf<String?>(null) }
    var purchaseDate by remember { mutableStateOf(SecurityUtils.currentDateString()) }
    var purchasePrice by remember { mutableStateOf("") }
    var sellerName by remember { mutableStateOf("") }
    var sellerPhone by remember { mutableStateOf("") }
    var sellerAddress by remember { mutableStateOf("") }
    var caretakerCode by remember { mutableStateOf(caretakers.firstOrNull()?.caretakerCode ?: "") }
    var location by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var approveNow by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            photoUri = copyUriToInternalStorage(context, uri)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text("Category", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LivestockConstants.ANIMAL_CATEGORIES.forEach { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    LivestockThumbnail(photoUri, sizeDp = 52)
                    OutlinedButton(onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (photoUri == null) "Pick Animal Photo" else "Change Photo")
                    }
                }
                OutlinedTextField(value = breed, onValueChange = { breed = it }, label = { Text("Breed (e.g., Friesian, Black Bengal)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = age, onValueChange = { age = it }, label = { Text("Age") }, singleLine = true, modifier = Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                        LivestockConstants.ANIMAL_GENDERS.forEach { g ->
                            FilterChip(selected = gender == g, onClick = { gender = g }, label = { Text(g) })
                        }
                    }
                }
                OutlinedTextField(value = marks, onValueChange = { marks = it }, label = { Text("Identifying Marks / Tag") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = purchaseDate, onValueChange = { purchaseDate = it }, label = { Text("Purchase Date") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(
                        value = purchasePrice,
                        onValueChange = { purchasePrice = it },
                        label = { Text("Purchase Price *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(value = sellerName, onValueChange = { sellerName = it }, label = { Text("Seller Name") }, singleLine = true)
                OutlinedTextField(value = sellerPhone, onValueChange = { sellerPhone = it }, label = { Text("Seller Phone") }, singleLine = true)
                OutlinedTextField(value = sellerAddress, onValueChange = { sellerAddress = it }, label = { Text("Seller Address / Market") }, singleLine = true)
                if (caretakers.isNotEmpty()) {
                    Text("Assign Caretaker (RSG keeps ownership)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        FilterChip(selected = caretakerCode.isBlank(), onClick = { caretakerCode = "" }, label = { Text("Unassigned") })
                        caretakers.forEach { ct ->
                            FilterChip(
                                selected = caretakerCode == ct.caretakerCode,
                                onClick = { caretakerCode = ct.caretakerCode },
                                label = { Text("${ct.name} (${ct.caretakerCode})") }
                            )
                        }
                    }
                }
                OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Location / Farm") }, singleLine = true)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") })
                if (isSuperAdmin) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = approveNow, onCheckedChange = { approveNow = it })
                        Text("Approve & deduct from Cash Balance immediately", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val priceVal = purchasePrice.toDoubleOrNull() ?: 0.0
                onSubmit(category, breed, age, gender, marks, photoUri, purchaseDate, priceVal, sellerName, sellerPhone, sellerAddress, caretakerCode, location, notes, approveNow)
            }) { Text("Save Purchase") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AnimalEditDialog(
    animal: LivestockAnimalEntity,
    caretakers: List<LivestockCaretakerEntity>,
    onDismiss: () -> Unit,
    onSave: (LivestockAnimalEntity) -> Unit
) {
    val context = LocalContext.current
    var breed by remember { mutableStateOf(animal.breed) }
    var age by remember { mutableStateOf(animal.ageLabel) }
    var marks by remember { mutableStateOf(animal.identifyingMarks) }
    var photoUri by remember { mutableStateOf(animal.photoDataUri) }
    var caretakerCode by remember { mutableStateOf(animal.currentCaretakerCode) }
    var location by remember { mutableStateOf(animal.location) }
    var status by remember { mutableStateOf(animal.status) }
    var notes by remember { mutableStateOf(animal.notes) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) photoUri = copyUriToInternalStorage(context, uri)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit ${animal.animalCode}") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    LivestockThumbnail(photoUri, sizeDp = 48)
                    OutlinedButton(onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) { Text("Update Photo") }
                }
                OutlinedTextField(value = breed, onValueChange = { breed = it }, label = { Text("Breed") }, singleLine = true)
                OutlinedTextField(value = age, onValueChange = { age = it }, label = { Text("Age") }, singleLine = true)
                OutlinedTextField(value = marks, onValueChange = { marks = it }, label = { Text("Identifying Marks") }, singleLine = true)
                OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Location") }, singleLine = true)
                Text("Caretaker", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    FilterChip(selected = caretakerCode.isBlank(), onClick = { caretakerCode = "" }, label = { Text("Unassigned") })
                    caretakers.forEach { ct ->
                        FilterChip(selected = caretakerCode == ct.caretakerCode, onClick = { caretakerCode = ct.caretakerCode }, label = { Text(ct.name) })
                    }
                }
                Text("Status (SOLD is set automatically via approved Sale)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("ACTIVE", "MISSING", "DECEASED").forEach { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st) })
                    }
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") })
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    animal.copy(
                        breed = breed.trim(),
                        ageLabel = age.trim(),
                        identifyingMarks = marks.trim(),
                        photoDataUri = photoUri,
                        currentCaretakerCode = caretakerCode,
                        location = location.trim(),
                        status = status,
                        notes = notes.trim()
                    )
                )
            }) { Text("Save Changes") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
