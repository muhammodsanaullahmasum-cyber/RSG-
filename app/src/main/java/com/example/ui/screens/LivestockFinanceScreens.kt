package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.LivestockAnimalEntity
import com.example.data.LivestockConstants
import com.example.data.LivestockExpenseEntity
import com.example.data.LivestockProfitDistributionEntity
import com.example.data.LivestockReportManager
import com.example.data.LivestockReportType
import com.example.data.LivestockSaleEntity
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
import com.example.ui.theme.RsgTextMuted
import com.example.ui.theme.RsgTextPrimary
import com.example.ui.theme.RsgTextSecondary
import com.example.ui.theme.RsgVioletGlow
import com.example.viewmodel.RsgUiState
import com.example.viewmodel.RsgViewModel

// =========================================================================
// MODULE 2: LIVESTOCK PURCHASES (SELLER DETAILS, VERIFY & SUPER ADMIN CASH OUT)
// =========================================================================
fun LazyListScope.livestockPurchasesSection(uiState: RsgUiState, viewModel: RsgViewModel) {
    item { PurchasesSectionContent(uiState = uiState, viewModel = viewModel) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PurchasesSectionContent(uiState: RsgUiState, viewModel: RsgViewModel) {
    val currency = uiState.settings.currencySymbol
    var showAddDialog by remember { mutableStateOf(false) }
    var viewingAnimal by remember { mutableStateOf<LivestockAnimalEntity?>(null) }
    var approvingAnimal by remember { mutableStateOf<LivestockAnimalEntity?>(null) }
    var deletingAnimal by remember { mutableStateOf<LivestockAnimalEntity?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Rsg3DCard(glowColor = RsgCyanGlow, cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Livestock Purchases (${uiState.lvAnimals.size})", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = RsgTextPrimary)
                    Text("Deducted from Cash Balance ONLY after Super Admin Approval", style = MaterialTheme.typography.labelSmall, color = RsgTextSecondary)
                }
                if (uiState.canSubmitLivestockFinancial) {
                    Rsg3DButton(
                        text = "New Purchase",
                        icon = Icons.Default.Add,
                        accentColor = RsgCyanGlow,
                        textColor = Color.White,
                        testTag = "lv_new_purchase_button",
                        onClick = { showAddDialog = true }
                    )
                }
            }
        }

        uiState.lvAnimals.forEach { a ->
            Rsg3DCard(glowColor = RsgCyanGlow, cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("${a.animalCode} • ${a.category} (${a.breed.ifBlank { "Standard" }})", fontWeight = FontWeight.ExtraBold, color = RsgTextPrimary)
                        ApprovalBadgePill(a.purchaseApprovalStatus)
                    }
                    Text("Seller: ${a.sellerName.ifBlank { "N/A" }} (${a.sellerPhone}) • Date: ${a.purchaseDate}", style = MaterialTheme.typography.bodySmall, color = RsgTextSecondary)
                    Text("Purchase Amount: ${SecurityUtils.formatCurrency(a.purchasePrice, currency)} • Caretaker: ${a.currentCaretakerName.ifBlank { "Unassigned" }}", fontWeight = FontWeight.Bold, color = RsgCyanGlow)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { viewingAnimal = a }) { Text("View") }
                        if (uiState.canVerifyLivestockFinance && a.purchaseApprovalStatus == LivestockConstants.APPROVAL_PENDING) {
                            OutlinedButton(onClick = { viewModel.verifyAnimalPurchase(a) }) { Text("Verify") }
                        }
                        if (uiState.canApproveLivestockFinance && !a.isPurchaseApproved && a.purchaseApprovalStatus != LivestockConstants.APPROVAL_REJECTED) {
                            OutlinedButton(onClick = { approvingAnimal = a }) { Text("Approve / Reject", color = RsgEmeraldGlow) }
                        }
                        if (uiState.canSoftDeleteLivestockFinancial) {
                            OutlinedButton(onClick = { deletingAnimal = a }) { Text("Delete", color = RsgRoseGlow) }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AnimalPurchaseFormDialog(
            title = "Record Livestock Purchase (${viewModel.generateNextLivestockAnimalCode()})",
            caretakers = uiState.lvCaretakers,
            isSuperAdmin = uiState.canApproveLivestockFinance,
            onDismiss = { showAddDialog = false },
            onSubmit = { cat, breed, age, gender, marks, photo, date, price, sName, sPhone, sAddr, ctCode, loc, notes, approveNow ->
                viewModel.addLivestockPurchaseAnimal(cat, breed, age, gender, marks, photo, date, price, sName, sPhone, sAddr, ctCode, loc, notes, approveNow)
                showAddDialog = false
            }
        )
    }

    viewingAnimal?.let { a ->
        AlertDialog(
            onDismissRequest = { viewingAnimal = null },
            title = { Text("Purchase Details • ${a.animalCode}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Animal: ${a.category} (${a.breed})")
                    Text("Purchase Date: ${a.purchaseDate}")
                    Text("Price: ${SecurityUtils.formatCurrency(a.purchasePrice, currency)}")
                    Text("Seller: ${a.sellerName} • ${a.sellerPhone}")
                    Text("Seller Address: ${a.sellerAddress}")
                    Text("Approval: ${a.purchaseApprovalStatus}")
                    if (a.purchaseVerifiedBy.isNotBlank()) Text("Verified By: ${a.purchaseVerifiedBy}")
                    if (a.purchaseApprovedBy.isNotBlank()) Text("Approved By: ${a.purchaseApprovedBy}")
                    if (a.purchasePostedKey.isNotBlank()) Text("Cash Posting Key: ${a.purchasePostedKey}")
                }
            },
            confirmButton = { TextButton(onClick = { viewingAnimal = null }) { Text("Close") } }
        )
    }

    approvingAnimal?.let { a ->
        AlertDialog(
            onDismissRequest = { approvingAnimal = null },
            title = { Text("Approve Purchase ${a.animalCode}?") },
            text = { Text("Approving deducts ${SecurityUtils.formatCurrency(a.purchasePrice, currency)} from Cash Balance.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.approveOrRejectAnimalPurchase(a, true)
                    approvingAnimal = null
                }) { Text("Approve & Cash Out", color = RsgEmeraldGlow) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        viewModel.approveOrRejectAnimalPurchase(a, false)
                        approvingAnimal = null
                    }) { Text("Reject", color = RsgRoseGlow) }
                    TextButton(onClick = { approvingAnimal = null }) { Text("Cancel") }
                }
            }
        )
    }

    deletingAnimal?.let { a ->
        AlertDialog(
            onDismissRequest = { deletingAnimal = null },
            title = { Text("Soft-Delete Purchase ${a.animalCode}?") },
            text = { Text("Audit trail will remain preserved.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.softDeleteLivestockAnimal(a)
                    deletingAnimal = null
                }) { Text("Confirm Delete", color = RsgRoseGlow) }
            },
            dismissButton = { TextButton(onClick = { deletingAnimal = null }) { Text("Cancel") } }
        )
    }
}

// =========================================================================
// MODULE 3: LIVESTOCK SALES (DUPLICATE PREVENTION + APPROVAL -> CASH IN)
// =========================================================================
fun LazyListScope.livestockSalesSection(uiState: RsgUiState, viewModel: RsgViewModel) {
    item { SalesSectionContent(uiState = uiState, viewModel = viewModel) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SalesSectionContent(uiState: RsgUiState, viewModel: RsgViewModel) {
    val currency = uiState.settings.currencySymbol
    var showAddDialog by remember { mutableStateOf(false) }
    var viewingSale by remember { mutableStateOf<LivestockSaleEntity?>(null) }
    var approvingSale by remember { mutableStateOf<LivestockSaleEntity?>(null) }
    var deletingSale by remember { mutableStateOf<LivestockSaleEntity?>(null) }

    val existingSoldOrPendingCodes = remember(uiState.lvSales) {
        uiState.lvSales
            .filter { !it.approvalStatus.equals(LivestockConstants.APPROVAL_REJECTED, ignoreCase = true) }
            .map { it.animalCode.uppercase() }
            .toSet()
    }
    val eligibleAnimals = remember(uiState.lvAnimals, existingSoldOrPendingCodes) {
        uiState.lvAnimals.filter {
            it.status.equals("ACTIVE", ignoreCase = true) &&
                it.isPurchaseApproved &&
                it.animalCode.uppercase() !in existingSoldOrPendingCodes
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Rsg3DCard(glowColor = RsgEmeraldGlow, cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Livestock Sales (${uiState.lvSales.size})", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = RsgTextPrimary)
                    Text("Duplicate sales blocked • Cash In added ONLY after approval", style = MaterialTheme.typography.labelSmall, color = RsgTextSecondary)
                }
                if (uiState.canSubmitLivestockFinancial) {
                    Rsg3DButton(
                        text = "Record Sale",
                        icon = Icons.Default.Add,
                        accentColor = RsgEmeraldGlow,
                        textColor = Color.White,
                        testTag = "lv_record_sale_button",
                        onClick = { showAddDialog = true }
                    )
                }
            }
        }

        if (uiState.lvSales.isEmpty()) {
            Rsg3DCard(glowColor = RsgBorderSubtle, contentPadding = PaddingValues(16.dp)) {
                Text("No livestock sales recorded yet.", color = RsgTextMuted)
            }
        } else {
            uiState.lvSales.forEach { s ->
                Rsg3DCard(glowColor = RsgEmeraldGlow, cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("${s.saleCode} • ${s.animalCode}", fontWeight = FontWeight.ExtraBold, color = RsgTextPrimary)
                            ApprovalBadgePill(s.approvalStatus)
                        }
                        Text("Buyer: ${s.buyerName} (${s.buyerPhone.ifBlank { "No phone" }}) • Date: ${s.saleDate}", style = MaterialTheme.typography.bodySmall, color = RsgTextSecondary)
                        Text("Sale Price: ${SecurityUtils.formatCurrency(s.salePrice, currency)}", fontWeight = FontWeight.Bold, color = RsgEmeraldGlow)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { viewingSale = s }) { Text("View") }
                            if (uiState.canVerifyLivestockFinance && s.approvalStatus == LivestockConstants.APPROVAL_PENDING) {
                                OutlinedButton(onClick = { viewModel.verifyLivestockSale(s) }) { Text("Verify") }
                            }
                            if (uiState.canApproveLivestockFinance && !s.isApproved && s.approvalStatus != LivestockConstants.APPROVAL_REJECTED) {
                                OutlinedButton(onClick = { approvingSale = s }) { Text("Approve Cash In", color = RsgEmeraldGlow) }
                            }
                            if (uiState.canSoftDeleteLivestockFinancial) {
                                OutlinedButton(onClick = { deletingSale = s }) { Text("Delete", color = RsgRoseGlow) }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        if (eligibleAnimals.isEmpty()) {
            AlertDialog(
                onDismissRequest = { showAddDialog = false },
                title = { Text("No Eligible Animals") },
                text = { Text("Only ACTIVE animals with APPROVED purchase and no existing pending/approved sale can be sold.") },
                confirmButton = { TextButton(onClick = { showAddDialog = false }) { Text("OK") } }
            )
        } else {
            var animalCode by remember { mutableStateOf(eligibleAnimals.first().animalCode) }
            var saleDate by remember { mutableStateOf(SecurityUtils.currentDateString()) }
            var buyerName by remember { mutableStateOf("") }
            var buyerPhone by remember { mutableStateOf("") }
            var buyerAddress by remember { mutableStateOf("") }
            var salePrice by remember { mutableStateOf("") }
            var notes by remember { mutableStateOf("") }
            var approveNow by remember { mutableStateOf(false) }

            AlertDialog(
                onDismissRequest = { showAddDialog = false },
                title = { Text("Record Livestock Sale (${viewModel.generateNextLivestockSaleCode()})") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                        Text("Select Active Animal", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            eligibleAnimals.forEach { a ->
                                FilterChip(selected = animalCode == a.animalCode, onClick = { animalCode = a.animalCode }, label = { Text("${a.animalCode} (${a.category})") })
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = saleDate, onValueChange = { saleDate = it }, label = { Text("Sale Date") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = salePrice, onValueChange = { salePrice = it }, label = { Text("Sale Price *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                        }
                        OutlinedTextField(value = buyerName, onValueChange = { buyerName = it }, label = { Text("Buyer Name *") }, singleLine = true)
                        OutlinedTextField(value = buyerPhone, onValueChange = { buyerPhone = it }, label = { Text("Buyer Phone") }, singleLine = true)
                        OutlinedTextField(value = buyerAddress, onValueChange = { buyerAddress = it }, label = { Text("Buyer Address") }, singleLine = true)
                        OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") })
                        if (uiState.canApproveLivestockFinance) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                androidx.compose.material3.Checkbox(checked = approveNow, onCheckedChange = { approveNow = it })
                                Text("Approve sale & post Cash In immediately", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        viewModel.submitLivestockSale(animalCode, saleDate, buyerName, buyerPhone, buyerAddress, salePrice.toDoubleOrNull() ?: 0.0, notes, approveNow)
                        showAddDialog = false
                    }) { Text("Submit Sale") }
                },
                dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
            )
        }
    }

    viewingSale?.let { s ->
        AlertDialog(
            onDismissRequest = { viewingSale = null },
            title = { Text("${s.saleCode} • ${s.animalCode}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Sale Date: ${s.saleDate}")
                    Text("Sale Price: ${SecurityUtils.formatCurrency(s.salePrice, currency)}")
                    Text("Buyer: ${s.buyerName} (${s.buyerPhone})")
                    Text("Address: ${s.buyerAddress}")
                    Text("Approval: ${s.approvalStatus}")
                    if (s.postedTransactionKey.isNotBlank()) Text("Cash Posting Key: ${s.postedTransactionKey}")
                }
            },
            confirmButton = { TextButton(onClick = { viewingSale = null }) { Text("Close") } }
        )
    }

    approvingSale?.let { s ->
        AlertDialog(
            onDismissRequest = { approvingSale = null },
            title = { Text("Approve Sale ${s.saleCode}?") },
            text = { Text("Approving adds ${SecurityUtils.formatCurrency(s.salePrice, currency)} to Cash Balance, marks ${s.animalCode} SOLD, and calculates realized P/L & profit distribution.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.approveOrRejectLivestockSale(s, true)
                    approvingSale = null
                }) { Text("Approve & Cash In", color = RsgEmeraldGlow) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        viewModel.approveOrRejectLivestockSale(s, false)
                        approvingSale = null
                    }) { Text("Reject", color = RsgRoseGlow) }
                    TextButton(onClick = { approvingSale = null }) { Text("Cancel") }
                }
            }
        )
    }

    deletingSale?.let { s ->
        AlertDialog(
            onDismissRequest = { deletingSale = null },
            title = { Text("Soft-Delete Sale ${s.saleCode}?") },
            text = { Text("This archives the sale record cleanly and restores animal status if needed.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.softDeleteLivestockSale(s)
                    deletingSale = null
                }) { Text("Confirm Delete", color = RsgRoseGlow) }
            },
            dismissButton = { TextButton(onClick = { deletingSale = null }) { Text("Cancel") } }
        )
    }
}

// =========================================================================
// MODULE 5: LIVESTOCK EXPENSES (ANIMAL-LINKED + RECEIPT PHOTO + APPROVAL)
// =========================================================================
fun LazyListScope.livestockExpensesSection(uiState: RsgUiState, viewModel: RsgViewModel) {
    item { ExpensesSectionContent(uiState = uiState, viewModel = viewModel) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpensesSectionContent(uiState: RsgUiState, viewModel: RsgViewModel) {
    val context = LocalContext.current
    val currency = uiState.settings.currencySymbol
    var showAddDialog by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<LivestockExpenseEntity?>(null) }
    var viewingExpense by remember { mutableStateOf<LivestockExpenseEntity?>(null) }
    var approvingExpense by remember { mutableStateOf<LivestockExpenseEntity?>(null) }
    var deletingExpense by remember { mutableStateOf<LivestockExpenseEntity?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Rsg3DCard(glowColor = RsgCoralGlow, cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Livestock Expenses (${uiState.lvExpenses.size})", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = RsgTextPrimary)
                    Text("Food, Medicine, Vet, Transport • Deducted upon approval", style = MaterialTheme.typography.labelSmall, color = RsgTextSecondary)
                }
                if (uiState.canSubmitLivestockFinancial) {
                    Rsg3DButton(
                        text = "Add Expense",
                        icon = Icons.Default.Add,
                        accentColor = RsgCoralGlow,
                        textColor = Color.White,
                        testTag = "lv_add_expense_button",
                        onClick = { showAddDialog = true }
                    )
                }
            }
        }

        if (uiState.lvExpenses.isEmpty()) {
            Rsg3DCard(glowColor = RsgBorderSubtle, contentPadding = PaddingValues(16.dp)) {
                Text("No livestock expenses logged yet.", color = RsgTextMuted)
            }
        } else {
            uiState.lvExpenses.forEach { e ->
                Rsg3DCard(glowColor = RsgCoralGlow, cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("${e.expenseCode} • ${e.animalCode} (${e.category})", fontWeight = FontWeight.ExtraBold, color = RsgTextPrimary)
                            ApprovalBadgePill(e.approvalStatus)
                        }
                        Text("${e.expenseDate} • ${e.description}", style = MaterialTheme.typography.bodySmall, color = RsgTextSecondary)
                        Text("Amount: ${SecurityUtils.formatCurrency(e.amount, currency)} • Created by ${e.createdBy}", fontWeight = FontWeight.Bold, color = RsgCoralGlow)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { viewingExpense = e }) { Text("View Receipt") }
                            if (uiState.canSubmitLivestockFinancial && !e.isApproved) {
                                OutlinedButton(onClick = { editingExpense = e }) { Text("Edit") }
                            }
                            if (uiState.canVerifyLivestockFinance && e.approvalStatus == LivestockConstants.APPROVAL_PENDING) {
                                OutlinedButton(onClick = { viewModel.verifyLivestockExpense(e) }) { Text("Verify") }
                            }
                            if (uiState.canApproveLivestockFinance && !e.isApproved && e.approvalStatus != LivestockConstants.APPROVAL_REJECTED) {
                                OutlinedButton(onClick = { approvingExpense = e }) { Text("Approve Cash Out", color = RsgEmeraldGlow) }
                            }
                            if (uiState.canSoftDeleteLivestockFinancial) {
                                OutlinedButton(onClick = { deletingExpense = e }) { Text("Delete", color = RsgRoseGlow) }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        if (uiState.lvAnimals.isEmpty()) {
            AlertDialog(
                onDismissRequest = { showAddDialog = false },
                title = { Text("Animal Required") },
                text = { Text("Register an animal first before adding livestock expenses.") },
                confirmButton = { TextButton(onClick = { showAddDialog = false }) { Text("OK") } }
            )
        } else {
            ExpenseFormDialog(
                title = "Add Livestock Expense (${viewModel.generateNextLivestockExpenseCode()})",
                animals = uiState.lvAnimals,
                isSuperAdmin = uiState.canApproveLivestockFinance,
                initial = null,
                onDismiss = { showAddDialog = false },
                onSave = { animalCode, date, cat, amt, desc, photo, approveNow ->
                    viewModel.addLivestockExpense(animalCode, date, cat, amt, desc, photo, approveNow)
                    showAddDialog = false
                }
            )
        }
    }

    editingExpense?.let { e ->
        ExpenseFormDialog(
            title = "Edit Expense (${e.expenseCode})",
            animals = uiState.lvAnimals,
            isSuperAdmin = false,
            initial = e,
            onDismiss = { editingExpense = null },
            onSave = { animalCode, date, cat, amt, desc, photo, _ ->
                viewModel.updateLivestockExpense(
                    e.copy(animalCode = animalCode, expenseDate = date, category = cat, amount = amt, description = desc, receiptPhotoDataUri = photo)
                )
                editingExpense = null
            }
        )
    }

    viewingExpense?.let { e ->
        AlertDialog(
            onDismissRequest = { viewingExpense = null },
            title = { Text("${e.expenseCode} • ${e.category}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!e.receiptPhotoDataUri.isNullOrBlank()) {
                        LivestockThumbnail(e.receiptPhotoDataUri, sizeDp = 110)
                    }
                    Text("Animal: ${e.animalCode}")
                    Text("Date: ${e.expenseDate}")
                    Text("Amount: ${SecurityUtils.formatCurrency(e.amount, currency)}")
                    Text("Description: ${e.description}")
                    Text("Created By: ${e.createdBy}")
                    Text("Status: ${e.approvalStatus}")
                }
            },
            confirmButton = { TextButton(onClick = { viewingExpense = null }) { Text("Close") } }
        )
    }

    approvingExpense?.let { e ->
        AlertDialog(
            onDismissRequest = { approvingExpense = null },
            title = { Text("Approve Expense ${e.expenseCode}?") },
            text = { Text("Approving deducts ${SecurityUtils.formatCurrency(e.amount, currency)} from Cash Balance.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.approveOrRejectLivestockExpense(e, true)
                    approvingExpense = null
                }) { Text("Approve & Cash Out", color = RsgEmeraldGlow) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        viewModel.approveOrRejectLivestockExpense(e, false)
                        approvingExpense = null
                    }) { Text("Reject", color = RsgRoseGlow) }
                    TextButton(onClick = { approvingExpense = null }) { Text("Cancel") }
                }
            }
        )
    }

    deletingExpense?.let { e ->
        AlertDialog(
            onDismissRequest = { deletingExpense = null },
            title = { Text("Soft-Delete Expense ${e.expenseCode}?") },
            text = { Text("Expense record will be soft-deleted with audit trail preserved.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.softDeleteLivestockExpense(e)
                    deletingExpense = null
                }) { Text("Confirm Delete", color = RsgRoseGlow) }
            },
            dismissButton = { TextButton(onClick = { deletingExpense = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ExpenseFormDialog(
    title: String,
    animals: List<LivestockAnimalEntity>,
    isSuperAdmin: Boolean,
    initial: LivestockExpenseEntity?,
    onDismiss: () -> Unit,
    onSave: (animalCode: String, date: String, category: String, amount: Double, desc: String, photoUri: String?, approveNow: Boolean) -> Unit
) {
    val context = LocalContext.current
    var animalCode by remember { mutableStateOf(initial?.animalCode ?: animals.first().animalCode) }
    var date by remember { mutableStateOf(initial?.expenseDate ?: SecurityUtils.currentDateString()) }
    var category by remember { mutableStateOf(initial?.category ?: "Food") }
    var amount by remember { mutableStateOf(initial?.amount?.toString() ?: "") }
    var desc by remember { mutableStateOf(initial?.description ?: "") }
    var photoUri by remember { mutableStateOf(initial?.receiptPhotoDataUri) }
    var approveNow by remember { mutableStateOf(false) }

    val receiptPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) photoUri = copyUriToInternalStorage(context, uri)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text("Animal ID", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    animals.forEach { a ->
                        FilterChip(selected = animalCode == a.animalCode, onClick = { animalCode = a.animalCode }, label = { Text(a.animalCode) })
                    }
                }
                Text("Category", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    LivestockConstants.EXPENSE_CATEGORIES.forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Date") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (!photoUri.isNullOrBlank()) LivestockThumbnail(photoUri, sizeDp = 42)
                    OutlinedButton(onClick = {
                        receiptPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (photoUri == null) "Attach Receipt Photo" else "Change Receipt")
                    }
                }
                if (isSuperAdmin) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Checkbox(checked = approveNow, onCheckedChange = { approveNow = it })
                        Text("Approve & deduct from Cash Balance immediately", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(animalCode, date, category, amount.toDoubleOrNull() ?: 0.0, desc, photoUri, approveNow) }) { Text("Save Expense") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// =========================================================================
// MODULE 6: PROFIT & LOSS (REALIZED CALCULATION, CAPITAL RETURN & HONEST LOSS)
// =========================================================================
fun LazyListScope.livestockProfitLossSection(uiState: RsgUiState, viewModel: RsgViewModel) {
    item { ProfitLossSectionContent(uiState = uiState, viewModel = viewModel) }
}

@Composable
private fun ProfitLossSectionContent(uiState: RsgUiState, viewModel: RsgViewModel) {
    val currency = uiState.settings.currencySymbol
    var editingShareDist by remember { mutableStateOf<LivestockProfitDistributionEntity?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Rsg3DCard(glowColor = if (uiState.livestockDashboard.realizedNetProfitOrLoss >= 0) RsgEmeraldGlow else RsgRoseGlow, cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
            val d = uiState.livestockDashboard
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Realized Livestock Profit & Loss", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = RsgTextPrimary)
                Text("Formula: Net P/L = Sale Price - Purchase Cost - Approved Expenses", style = MaterialTheme.typography.labelSmall, color = RsgSkyGlow)
                Text("RSG Capital Returned Separately: ${SecurityUtils.formatCurrency(d.totalRsgCapitalReturned, currency)}", fontWeight = FontWeight.Bold, color = RsgTextPrimary)
                Text(
                    text = if (d.realizedNetProfitOrLoss >= 0) "Realized Net Profit: +${SecurityUtils.formatCurrency(d.realizedNetProfitOrLoss, currency)}"
                    else "Realized Actual Loss: ${SecurityUtils.formatCurrency(d.realizedNetProfitOrLoss, currency)}",
                    fontWeight = FontWeight.ExtraBold,
                    color = if (d.realizedNetProfitOrLoss >= 0) RsgEmeraldGlow else RsgRoseGlow
                )
            }
        }

        if (uiState.lvDistributions.isEmpty()) {
            Rsg3DCard(glowColor = RsgBorderSubtle, contentPadding = PaddingValues(16.dp)) {
                Text("Approve a livestock sale to calculate realized Profit & Loss and RSG capital recovery.", color = RsgTextMuted)
            }
        } else {
            uiState.lvDistributions.forEach { dist ->
                Rsg3DCard(glowColor = if (dist.netProfitOrLoss >= 0) RsgEmeraldGlow else RsgRoseGlow, cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("${dist.animalCode} • Sale ${dist.saleCode}", fontWeight = FontWeight.ExtraBold, color = RsgTextPrimary)
                            ApprovalBadgePill(if (dist.netProfitOrLoss >= 0) "PROFIT" else "ACTUAL LOSS")
                        }
                        Text("Sale: ${SecurityUtils.formatCurrency(dist.salePrice, currency)}  −  Purchase: ${SecurityUtils.formatCurrency(dist.purchaseCost, currency)}  −  Expenses: ${SecurityUtils.formatCurrency(dist.approvedExpensesTotal, currency)}", style = MaterialTheme.typography.bodySmall, color = RsgTextSecondary)
                        Text("RSG Original Capital Returned: ${SecurityUtils.formatCurrency(dist.rsgCapitalReturned, currency)}", fontWeight = FontWeight.Bold, color = RsgCyanGlow)
                        Text(
                            text = "Net Profit/Loss: ${if (dist.netProfitOrLoss >= 0) "+" else ""}${SecurityUtils.formatCurrency(dist.netProfitOrLoss, currency)}",
                            fontWeight = FontWeight.ExtraBold,
                            color = if (dist.netProfitOrLoss >= 0) RsgEmeraldGlow else RsgRoseGlow
                        )
                        Text("Agreement Split: RSG ${dist.rsgSharePercent}% (${SecurityUtils.formatCurrency(dist.rsgProfitShare, currency)}) • Caretaker ${dist.caretakerSharePercent}% (${SecurityUtils.formatCurrency(dist.caretakerProfitShare, currency)})", style = MaterialTheme.typography.labelSmall, color = RsgTextPrimary)
                        if (!dist.isPaid && (uiState.canVerifyLivestockFinance || uiState.canApproveLivestockFinance)) {
                            OutlinedButton(onClick = { editingShareDist = dist }) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Adjust Share %")
                            }
                        }
                    }
                }
            }
        }
    }

    editingShareDist?.let { dist ->
        var rsgStr by remember { mutableStateOf(dist.rsgSharePercent.toString()) }
        var ctStr by remember { mutableStateOf(dist.caretakerSharePercent.toString()) }
        var notes by remember { mutableStateOf(dist.notes) }
        AlertDialog(
            onDismissRequest = { editingShareDist = null },
            title = { Text("Adjust Profit Share (${dist.distributionCode})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = rsgStr,
                            onValueChange = {
                                rsgStr = it
                                it.toDoubleOrNull()?.let { v -> ctStr = (100.0 - v).coerceIn(0.0, 100.0).toString() }
                            },
                            label = { Text("RSG %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = ctStr,
                            onValueChange = {
                                ctStr = it
                                it.toDoubleOrNull()?.let { v -> rsgStr = (100.0 - v).coerceIn(0.0, 100.0).toString() }
                            },
                            label = { Text("Caretaker %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updateProfitDistributionShares(dist, rsgStr.toDoubleOrNull() ?: 50.0, ctStr.toDoubleOrNull() ?: 50.0, notes)
                    editingShareDist = null
                }) { Text("Recalculate Split") }
            },
            dismissButton = { TextButton(onClick = { editingShareDist = null }) { Text("Cancel") } }
        )
    }
}

// =========================================================================
// MODULE 7: PROFIT DISTRIBUTION (CARETAKER PAYOUTS, APPROVAL & RECEIPT)
// =========================================================================
fun LazyListScope.livestockDistributionSection(uiState: RsgUiState, viewModel: RsgViewModel) {
    item { ProfitDistributionSectionContent(uiState = uiState, viewModel = viewModel) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfitDistributionSectionContent(uiState: RsgUiState, viewModel: RsgViewModel) {
    val currency = uiState.settings.currencySymbol
    var approvingDist by remember { mutableStateOf<LivestockProfitDistributionEntity?>(null) }
    var payingDist by remember { mutableStateOf<LivestockProfitDistributionEntity?>(null) }
    var viewingDist by remember { mutableStateOf<LivestockProfitDistributionEntity?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Rsg3DCard(glowColor = RsgVioletGlow, cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
            val d = uiState.livestockDashboard
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Profit Distribution & Caretaker Payouts", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = RsgTextPrimary)
                Text("Paid Caretaker Share: ${SecurityUtils.formatCurrency(d.paidCaretakerPayments, currency)} • Unpaid Balance: ${SecurityUtils.formatCurrency(d.outstandingCaretakerPayments, currency)}", style = MaterialTheme.typography.labelSmall, color = RsgVioletGlow)
            }
        }

        uiState.lvDistributions.forEach { dist ->
            Rsg3DCard(glowColor = RsgVioletGlow, cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("${dist.distributionCode} • ${dist.caretakerName.ifBlank { "No Caretaker" }}", fontWeight = FontWeight.ExtraBold, color = RsgTextPrimary)
                        ApprovalBadgePill(dist.paymentStatus)
                    }
                    Text("Animal: ${dist.animalCode} • RSG Share: ${SecurityUtils.formatCurrency(dist.rsgProfitShare, currency)} • Caretaker Share: ${SecurityUtils.formatCurrency(dist.caretakerProfitShare, currency)}", style = MaterialTheme.typography.bodySmall, color = RsgTextSecondary)
                    Text("Paid: ${SecurityUtils.formatCurrency(dist.paidToCaretakerAmount, currency)} | Unpaid: ${SecurityUtils.formatCurrency(dist.unpaidToCaretakerAmount, currency)} | Approval: ${dist.approvalStatus}", fontWeight = FontWeight.Bold, color = RsgVioletGlow)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { viewingDist = dist }) { Text("View") }
                        if (uiState.canApproveLivestockFinance && !dist.isPaid && dist.approvalStatus != LivestockConstants.APPROVAL_APPROVED && dist.caretakerProfitShare > 0.0) {
                            OutlinedButton(onClick = { approvingDist = dist }) { Text("Authorize Payout", color = RsgGoldPrimary) }
                        }
                        if (uiState.canVerifyLivestockFinance && !dist.isPaid && dist.approvalStatus == LivestockConstants.APPROVAL_APPROVED && dist.caretakerProfitShare > 0.0) {
                            OutlinedButton(onClick = { payingDist = dist }) { Text("Pay Caretaker Share", color = RsgEmeraldGlow) }
                        }
                        if (dist.isPaid) {
                            OutlinedButton(onClick = { viewModel.openReceiptForLivestockPayout(dist) }) {
                                Icon(Icons.Default.Receipt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Official Receipt")
                            }
                        }
                    }
                }
            }
        }
    }

    viewingDist?.let { d ->
        AlertDialog(
            onDismissRequest = { viewingDist = null },
            title = { Text("${d.distributionCode} • ${d.animalCode}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Sale Price: ${SecurityUtils.formatCurrency(d.salePrice, currency)}")
                    Text("RSG Capital Returned: ${SecurityUtils.formatCurrency(d.rsgCapitalReturned, currency)}")
                    Text("Net Profit/Loss: ${SecurityUtils.formatCurrency(d.netProfitOrLoss, currency)}")
                    Text("RSG Profit Share (${d.rsgSharePercent}%): ${SecurityUtils.formatCurrency(d.rsgProfitShare, currency)}")
                    Text("Caretaker Share (${d.caretakerSharePercent}%): ${SecurityUtils.formatCurrency(d.caretakerProfitShare, currency)}")
                    Text("Approval: ${d.approvalStatus} ${if (d.approvedBy.isNotBlank()) "by ${d.approvedBy}" else ""}")
                    Text("Payment Status: ${d.paymentStatus}")
                    if (d.isPaid) {
                        Text("Paid Date: ${d.paidDate} via ${d.paymentMethod}")
                        Text("Transaction ID: ${d.transactionId}")
                        Text("Receipt No: ${d.receiptNumber}")
                    }
                }
            },
            confirmButton = { TextButton(onClick = { viewingDist = null }) { Text("Close") } }
        )
    }

    approvingDist?.let { d ->
        AlertDialog(
            onDismissRequest = { approvingDist = null },
            title = { Text("Authorize Payout ${d.distributionCode}?") },
            text = { Text("Super Admin Authorization: Unlock caretaker profit payout of ${SecurityUtils.formatCurrency(d.caretakerProfitShare, currency)} to ${d.caretakerName}?") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.approveProfitDistribution(d, true)
                    approvingDist = null
                }) { Text("Authorize", color = RsgEmeraldGlow) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        viewModel.approveProfitDistribution(d, false)
                        approvingDist = null
                    }) { Text("Reject", color = RsgRoseGlow) }
                    TextButton(onClick = { approvingDist = null }) { Text("Cancel") }
                }
            }
        )
    }

    payingDist?.let { d ->
        var paidDate by remember { mutableStateOf(SecurityUtils.currentDateString()) }
        var method by remember { mutableStateOf("Cash") }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { payingDist = null },
            title = { Text("Confirm Caretaker Payout?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Paying ${SecurityUtils.formatCurrency(d.caretakerProfitShare, currency)} to ${d.caretakerName} deducts from RSG Cash Balance once and generates a unique receipt. Duplicate payouts are blocked.")
                    OutlinedTextField(value = paidDate, onValueChange = { paidDate = it }, label = { Text("Payment Date") }, singleLine = true)
                    OutlinedTextField(value = method, onValueChange = { method = it }, label = { Text("Payment Method (Cash / Bank / bKash)") }, singleLine = true)
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Reference Notes") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.payCaretakerProfitDistribution(d, paidDate, method, notes)
                    payingDist = null
                }) { Text("Confirm & Cash Out", color = RsgEmeraldGlow) }
            },
            dismissButton = { TextButton(onClick = { payingDist = null }) { Text("Cancel") } }
        )
    }
}

// =========================================================================
// MODULE 9: LIVESTOCK REPORTS (7 DOWNLOADABLE PDF WITH RSG LOGO + EXCEL/CSV)
// =========================================================================
fun LazyListScope.livestockReportsSection(
    uiState: RsgUiState,
    selectedAnimalForHistory: String,
    onFeedback: (String, Boolean) -> Unit
) {
    item {
        val context = LocalContext.current
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Rsg3DCard(glowColor = RsgSkyGlow, cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Livestock Reports & Documents", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = RsgTextPrimary)
                    Text("Official PDFs (with RSG Logo) & Excel (.xls / .csv) saved to Downloads/RSG_Reports", style = MaterialTheme.typography.labelSmall, color = RsgSkyGlow)
                }
            }

            LivestockReportType.entries.forEach { reportType ->
                Rsg3DCard(glowColor = RsgGoldPrimary, cornerRadius = 16.dp, contentPadding = PaddingValues(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(reportType.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = RsgTextPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = {
                                    val animalFilter = if (reportType == LivestockReportType.ANIMAL_HISTORY) selectedAnimalForHistory.ifBlank { null } else null
                                    val res = LivestockReportManager.exportReportPdfToDownloads(context, reportType, uiState, animalFilter)
                                    onFeedback(if (res.success) "PDF Saved: ${res.displayLocation}" else (res.errorMessage ?: "Export error"), !res.success)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("PDF")
                            }
                            OutlinedButton(
                                onClick = {
                                    val animalFilter = if (reportType == LivestockReportType.ANIMAL_HISTORY) selectedAnimalForHistory.ifBlank { null } else null
                                    val res = LivestockReportManager.exportReportExcelToDownloads(context, reportType, uiState, animalFilter)
                                    onFeedback(if (res.success) "Excel Saved: ${res.displayLocation}" else (res.errorMessage ?: "Export error"), !res.success)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Excel (.xls)")
                            }
                            OutlinedButton(
                                onClick = {
                                    val animalFilter = if (reportType == LivestockReportType.ANIMAL_HISTORY) selectedAnimalForHistory.ifBlank { null } else null
                                    val res = LivestockReportManager.exportReportCsvToDownloads(context, reportType, uiState, animalFilter)
                                    onFeedback(if (res.success) "CSV Saved: ${res.displayLocation}" else (res.errorMessage ?: "Export error"), !res.success)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("CSV")
                            }
                        }
                    }
                }
            }
        }
    }
}
