package com.example.ui.screens

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import com.example.data.CaretakerFinancialSummary
import com.example.data.LivestockAgreementEntity
import com.example.data.LivestockAnimalEntity
import com.example.data.LivestockCaretakerEntity
import com.example.data.LivestockConstants
import com.example.data.LivestockHealthRecordEntity
import com.example.data.LivestockReportManager
import com.example.data.SecurityUtils
import com.example.ui.components.Rsg3DButton
import com.example.ui.components.Rsg3DCard
import com.example.ui.theme.RsgBorderSubtle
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
import java.io.File
import java.io.FileOutputStream

private data class PickedAgreementPdf(
    val fileName: String,
    val localPath: String,
    val pdfBase64: String
)

private fun copyAgreementPdfToStorage(context: Context, uri: Uri): PickedAgreementPdf? {
    return try {
        val resolver = context.contentResolver
        var displayName = "RSG_Livestock_Agreement_${System.currentTimeMillis()}.pdf"
        resolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && idx >= 0) {
                cursor.getString(idx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
            }
        }
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        val dir = File(context.filesDir, "group_docs")
        if (!dir.exists()) dir.mkdirs()
        val dest = File(dir, "${System.currentTimeMillis()}_${displayName.replace("[^A-Za-z0-9_.-]".toRegex(), "_")}")
        FileOutputStream(dest).use { it.write(bytes) }
        val b64 = if (bytes.size <= 112_640) Base64.encodeToString(bytes, Base64.NO_WRAP) else ""
        PickedAgreementPdf(displayName, dest.absolutePath, b64)
    } catch (_: Exception) {
        null
    }
}

// =========================================================================
// MODULE 4: CARETAKER MANAGEMENT (MULTI-ANIMAL, SHARE %, PAYMENT HISTORY)
// =========================================================================
fun LazyListScope.livestockCaretakersSection(
    uiState: RsgUiState,
    viewModel: RsgViewModel
) {
    item {
        CaretakersSectionContent(uiState = uiState, viewModel = viewModel)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CaretakersSectionContent(
    uiState: RsgUiState,
    viewModel: RsgViewModel
) {
    val currency = uiState.settings.currencySymbol
    var showAddDialog by remember { mutableStateOf(false) }
    var viewingSummary by remember { mutableStateOf<CaretakerFinancialSummary?>(null) }
    var editingCaretaker by remember { mutableStateOf<LivestockCaretakerEntity?>(null) }
    var deletingCaretaker by remember { mutableStateOf<LivestockCaretakerEntity?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Rsg3DCard(glowColor = RsgCyanGlow, cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Caretaker Management (${uiState.lvCaretakers.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = RsgTextPrimary
                    )
                    Text(
                        text = "Custodians only — RSG retains sole legal ownership",
                        style = MaterialTheme.typography.labelSmall,
                        color = RsgTextSecondary
                    )
                }
                if (uiState.canManageLivestockOperations) {
                    Rsg3DButton(
                        text = "Add Caretaker",
                        icon = Icons.Default.Add,
                        accentColor = RsgCyanGlow,
                        textColor = Color.White,
                        testTag = "lv_add_caretaker_button",
                        onClick = { showAddDialog = true }
                    )
                }
            }
        }

        if (uiState.caretakerFinancialSummaries.isEmpty()) {
            Rsg3DCard(glowColor = RsgBorderSubtle, contentPadding = PaddingValues(16.dp)) {
                Text("No caretakers registered yet.", color = RsgTextMuted)
            }
        } else {
            uiState.caretakerFinancialSummaries.forEach { summary ->
                val ct = summary.caretaker
                Rsg3DCard(glowColor = RsgCyanGlow, cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${ct.name} (${ct.caretakerCode})",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = RsgTextPrimary
                                )
                                Text(
                                    text = "Phone: ${ct.phone.ifBlank { "N/A" }} • ${ct.address.ifBlank { "N/A" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = RsgTextSecondary
                                )
                            }
                            ApprovalBadgePill("${ct.defaultProfitSharePercent.toInt()}% Share")
                        }

                        Text(
                            text = "Assigned Animals (${summary.assignedAnimals.size}): ${summary.assignedAnimals.joinToString(", ") { it.animalCode }.ifBlank { "None" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = RsgSkyGlow
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            LivestockKpiMiniCard("Earned Share", SecurityUtils.formatCurrency(summary.totalCaretakerShareEarned, currency), "Agreement ${ct.agreementDate}", RsgSkyGlow, Modifier.weight(1f))
                            LivestockKpiMiniCard("Paid / Unpaid", SecurityUtils.formatCurrency(summary.totalPaidToCaretaker, currency), "Due: ${SecurityUtils.formatCurrency(summary.totalUnpaidToCaretaker, currency)}", RsgEmeraldGlow, Modifier.weight(1f))
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { viewingSummary = summary }) {
                                Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("View")
                            }
                            if (uiState.canManageLivestockOperations) {
                                OutlinedButton(onClick = { editingCaretaker = ct }) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Edit")
                                }
                                OutlinedButton(onClick = { deletingCaretaker = ct }) {
                                    Icon(Icons.Default.Delete, contentDescription = null, tint = RsgRoseGlow, modifier = Modifier.size(16.dp))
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

    if (showAddDialog) {
        CaretakerFormDialog(
            title = "Add Caretaker (${viewModel.generateNextCaretakerCode()})",
            initial = null,
            onDismiss = { showAddDialog = false },
            onSave = { name, phone, addr, date, resp, pct, notes ->
                viewModel.addLivestockCaretaker(name, phone, addr, date, resp, pct, notes)
                showAddDialog = false
            }
        )
    }

    editingCaretaker?.let { ct ->
        CaretakerFormDialog(
            title = "Edit Caretaker (${ct.caretakerCode})",
            initial = ct,
            onDismiss = { editingCaretaker = null },
            onSave = { name, phone, addr, date, resp, pct, notes ->
                viewModel.updateLivestockCaretaker(
                    ct.copy(
                        name = name,
                        phone = phone,
                        address = addr,
                        agreementDate = date,
                        responsibilities = resp,
                        defaultProfitSharePercent = pct,
                        notes = notes
                    )
                )
                editingCaretaker = null
            }
        )
    }

    viewingSummary?.let { sum ->
        AlertDialog(
            onDismissRequest = { viewingSummary = null },
            title = { Text("${sum.caretaker.name} (${sum.caretaker.caretakerCode})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text("Phone: ${sum.caretaker.phone}")
                    Text("Address: ${sum.caretaker.address}")
                    Text("Agreement Date: ${sum.caretaker.agreementDate}")
                    Text("Profit Share Default: ${sum.caretaker.defaultProfitSharePercent}%")
                    Text("Responsibilities: ${sum.caretaker.responsibilities}")
                    HorizontalDivider()
                    Text("Assigned Animals (${sum.assignedAnimals.size}):", fontWeight = FontWeight.Bold)
                    sum.assignedAnimals.forEach { a ->
                        Text("• ${a.animalCode} (${a.category}) — ${a.status}")
                    }
                    HorizontalDivider()
                    Text("Payout History (${sum.distributions.size}):", fontWeight = FontWeight.Bold)
                    sum.distributions.forEach { d ->
                        Text("• ${d.distributionCode} (${d.animalCode}): Share ${SecurityUtils.formatCurrency(d.caretakerProfitShare, currency)} — ${d.paymentStatus} ${if (d.paidDate.isNotBlank()) "on ${d.paidDate}" else ""}")
                    }
                }
            },
            confirmButton = { TextButton(onClick = { viewingSummary = null }) { Text("Close") } }
        )
    }

    deletingCaretaker?.let { ct ->
        AlertDialog(
            onDismissRequest = { deletingCaretaker = null },
            title = { Text("Archive Caretaker ${ct.caretakerCode}?") },
            text = { Text("Caretaker ${ct.name} will be soft-deleted while preserving all past agreements and payout records.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.softDeleteLivestockCaretaker(ct)
                    deletingCaretaker = null
                }) { Text("Confirm Delete", color = RsgRoseGlow) }
            },
            dismissButton = { TextButton(onClick = { deletingCaretaker = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun CaretakerFormDialog(
    title: String,
    initial: LivestockCaretakerEntity?,
    onDismiss: () -> Unit,
    onSave: (name: String, phone: String, address: String, date: String, resp: String, sharePct: Double, notes: String) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var address by remember { mutableStateOf(initial?.address ?: "") }
    var date by remember { mutableStateOf(initial?.agreementDate ?: SecurityUtils.currentDateString()) }
    var responsibilities by remember { mutableStateOf(initial?.responsibilities ?: "Daily feeding, clean shelter, veterinary coordination & RSG inspection") }
    var sharePct by remember { mutableStateOf((initial?.defaultProfitSharePercent ?: 50.0).toString()) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Caretaker Name *") }, singleLine = true)
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number") }, singleLine = true)
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address / Village") }, singleLine = true)
                OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Agreement Date") }, singleLine = true)
                OutlinedTextField(
                    value = sharePct,
                    onValueChange = { sharePct = it },
                    label = { Text("Caretaker Profit Share % (sample 50)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                OutlinedTextField(value = responsibilities, onValueChange = { responsibilities = it }, label = { Text("Responsibilities") })
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") })
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(name, phone, address, date, responsibilities, sharePct.toDoubleOrNull() ?: 50.0, notes)
            }) { Text("Save Caretaker") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// =========================================================================
// MODULE 8: AGREEMENTS & DOCUMENTS
// =========================================================================
fun LazyListScope.livestockAgreementsSection(
    uiState: RsgUiState,
    viewModel: RsgViewModel
) {
    item {
        AgreementsSectionContent(uiState = uiState, viewModel = viewModel)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AgreementsSectionContent(
    uiState: RsgUiState,
    viewModel: RsgViewModel
) {
    val context = LocalContext.current
    var showAddDialog by remember { mutableStateOf(false) }
    var viewingAgreement by remember { mutableStateOf<LivestockAgreementEntity?>(null) }
    var editingAgreement by remember { mutableStateOf<LivestockAgreementEntity?>(null) }
    var deletingAgreement by remember { mutableStateOf<LivestockAgreementEntity?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Rsg3DCard(glowColor = RsgSkyGlow, cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Agreements & Documents (${uiState.lvAgreements.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = RsgTextPrimary
                    )
                    Text(
                        text = "RSG Ownership retention & configurable Caretaker share %",
                        style = MaterialTheme.typography.labelSmall,
                        color = RsgTextSecondary
                    )
                }
                if (uiState.canManageLivestockOperations) {
                    Rsg3DButton(
                        text = "New Agreement",
                        icon = Icons.Default.Add,
                        accentColor = RsgSkyGlow,
                        textColor = Color.White,
                        testTag = "lv_add_agreement_button",
                        onClick = { showAddDialog = true }
                    )
                }
            }
        }

        if (uiState.lvAgreements.isEmpty()) {
            Rsg3DCard(glowColor = RsgBorderSubtle, contentPadding = PaddingValues(16.dp)) {
                Text("No livestock custody agreements created yet.", color = RsgTextMuted)
            }
        } else {
            uiState.lvAgreements.forEach { agr ->
                Rsg3DCard(glowColor = RsgSkyGlow, cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "${agr.agreementCode} • ${agr.caretakerName}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = RsgTextPrimary
                            )
                            ApprovalBadgePill("${agr.rsgSharePercent.toInt()}/${agr.caretakerSharePercent.toInt()}%")
                        }
                        Text(
                            text = "Animals: ${agr.animalCodesCsv.ifBlank { "None assigned" }} • Date: ${agr.agreementDate}",
                            style = MaterialTheme.typography.bodySmall,
                            color = RsgSkyGlow
                        )
                        Text(
                            text = agr.ownershipClause,
                            style = MaterialTheme.typography.labelSmall,
                            color = RsgTextSecondary,
                            maxLines = 2
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { viewingAgreement = agr }) {
                                Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("View")
                            }
                            OutlinedButton(onClick = {
                                val res = LivestockReportManager.exportAgreementPdfToDownloads(context, agr, uiState)
                                viewModel.showFeedback(
                                    if (res.success) "Agreement PDF saved: ${res.displayLocation}" else (res.errorMessage ?: "Export failed"),
                                    isError = !res.success
                                )
                            }) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("PDF (RSG Logo)")
                            }
                            if (uiState.canManageLivestockOperations) {
                                OutlinedButton(onClick = { editingAgreement = agr }) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Edit")
                                }
                                OutlinedButton(onClick = { deletingAgreement = agr }) {
                                    Icon(Icons.Default.Delete, contentDescription = null, tint = RsgRoseGlow, modifier = Modifier.size(16.dp))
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

    if (showAddDialog) {
        if (uiState.lvCaretakers.isEmpty()) {
            AlertDialog(
                onDismissRequest = { showAddDialog = false },
                title = { Text("Caretaker Required") },
                text = { Text("Please register a Caretaker in Tab 4 before creating a custody agreement.") },
                confirmButton = { TextButton(onClick = { showAddDialog = false }) { Text("OK") } }
            )
        } else {
            AgreementFormDialog(
                title = "Create Agreement (${viewModel.generateNextAgreementCode()})",
                caretakers = uiState.lvCaretakers,
                animals = uiState.lvAnimals,
                initial = null,
                onDismiss = { showAddDialog = false },
                onSave = { ct, animalCodes, date, endDate, resp, rsgPct, ctPct, clause, docTitle, fName, locPath, b64 ->
                    viewModel.addLivestockAgreement(ct, animalCodes, date, endDate, resp, rsgPct, ctPct, clause, docTitle, fName, locPath, b64)
                    showAddDialog = false
                }
            )
        }
    }

    editingAgreement?.let { agr ->
        AgreementFormDialog(
            title = "Edit Agreement (${agr.agreementCode})",
            caretakers = uiState.lvCaretakers,
            animals = uiState.lvAnimals,
            initial = agr,
            onDismiss = { editingAgreement = null },
            onSave = { ct, animalCodes, date, endDate, resp, rsgPct, ctPct, clause, docTitle, fName, locPath, b64 ->
                viewModel.updateLivestockAgreement(
                    agr.copy(
                        caretakerCode = ct.caretakerCode,
                        caretakerName = ct.name,
                        animalCodesCsv = animalCodes.joinToString(","),
                        agreementDate = date,
                        endDate = endDate,
                        responsibilities = resp,
                        rsgSharePercent = rsgPct,
                        caretakerSharePercent = ctPct,
                        ownershipClause = clause,
                        documentTitle = docTitle,
                        fileName = fName.ifBlank { agr.fileName },
                        localPdfPath = locPath.ifBlank { agr.localPdfPath },
                        pdfBase64 = b64.ifBlank { agr.pdfBase64 }
                    )
                )
                editingAgreement = null
            }
        )
    }

    viewingAgreement?.let { agr ->
        AlertDialog(
            onDismissRequest = { viewingAgreement = null },
            title = { Text("${agr.agreementCode} — ${agr.documentTitle}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text("Caretaker: ${agr.caretakerName} (${agr.caretakerCode})")
                    Text("Assigned Animals: ${agr.animalCodesCsv.ifBlank { "None" }}")
                    Text("Agreement Date: ${agr.agreementDate}")
                    Text("Profit Split: RSG ${agr.rsgSharePercent}% / Caretaker ${agr.caretakerSharePercent}%", fontWeight = FontWeight.Bold, color = RsgEmeraldGlow)
                    Text("RSG Ownership Clause: ${agr.ownershipClause}")
                    Text("Responsibilities: ${agr.responsibilities}")
                    if (agr.fileName.isNotBlank()) Text("Attached PDF: ${agr.fileName}")
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val res = LivestockReportManager.exportAgreementPdfToDownloads(context, agr, uiState)
                    viewModel.showFeedback(if (res.success) "Saved: ${res.displayLocation}" else (res.errorMessage ?: "Failed"), isError = !res.success)
                    viewingAgreement = null
                }) { Text("Download Official PDF") }
            },
            dismissButton = { TextButton(onClick = { viewingAgreement = null }) { Text("Close") } }
        )
    }

    deletingAgreement?.let { agr ->
        AlertDialog(
            onDismissRequest = { deletingAgreement = null },
            title = { Text("Archive Agreement ${agr.agreementCode}?") },
            text = { Text("Agreement document record will be soft-deleted while preserving audit history.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.softDeleteLivestockAgreement(agr)
                    deletingAgreement = null
                }) { Text("Confirm Delete", color = RsgRoseGlow) }
            },
            dismissButton = { TextButton(onClick = { deletingAgreement = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun AgreementFormDialog(
    title: String,
    caretakers: List<LivestockCaretakerEntity>,
    animals: List<LivestockAnimalEntity>,
    initial: LivestockAgreementEntity?,
    onDismiss: () -> Unit,
    onSave: (
        caretaker: LivestockCaretakerEntity,
        selectedAnimals: List<String>,
        date: String,
        endDate: String,
        responsibilities: String,
        rsgSharePercent: Double,
        caretakerSharePercent: Double,
        ownershipClause: String,
        documentTitle: String,
        fileName: String,
        localPdfPath: String,
        pdfBase64: String
    ) -> Unit
) {
    val context = LocalContext.current
    var selectedCaretaker by remember {
        mutableStateOf(
            caretakers.find { it.caretakerCode == initial?.caretakerCode } ?: caretakers.first()
        )
    }
    val selectedAnimals = remember {
        mutableStateListOf<String>().apply {
            if (initial != null) addAll(initial.assignedAnimalCodes())
        }
    }
    var agreementDate by remember { mutableStateOf(initial?.agreementDate ?: SecurityUtils.currentDateString()) }
    var endDate by remember { mutableStateOf(initial?.endDate ?: "") }
    var responsibilities by remember { mutableStateOf(initial?.responsibilities ?: selectedCaretaker.responsibilities) }
    var rsgPctStr by remember { mutableStateOf((initial?.rsgSharePercent ?: 50.0).toString()) }
    var ctPctStr by remember { mutableStateOf((initial?.caretakerSharePercent ?: selectedCaretaker.defaultProfitSharePercent).toString()) }
    var ownershipClause by remember {
        mutableStateOf(initial?.ownershipClause ?: LivestockAgreementEntity(agreementCode = "", caretakerCode = "").ownershipClause)
    }
    var docTitle by remember { mutableStateOf(initial?.documentTitle ?: "") }
    var pickedPdf by remember { mutableStateOf<PickedAgreementPdf?>(null) }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pickedPdf = copyAgreementPdfToStorage(context, uri)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text("Select Caretaker", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    caretakers.forEach { ct ->
                        FilterChip(
                            selected = selectedCaretaker.caretakerCode == ct.caretakerCode,
                            onClick = {
                                selectedCaretaker = ct
                                if (initial == null) {
                                    ctPctStr = ct.defaultProfitSharePercent.toString()
                                    rsgPctStr = (100.0 - ct.defaultProfitSharePercent).coerceIn(0.0, 100.0).toString()
                                }
                            },
                            label = { Text(ct.name) }
                        )
                    }
                }
                Text("Assign Animals (Multiple Allowed)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                animals.forEach { a ->
                    val checked = a.animalCode in selectedAnimals
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = checked, onCheckedChange = {
                            if (it) selectedAnimals.add(a.animalCode) else selectedAnimals.remove(a.animalCode)
                        })
                        Text("${a.animalCode} • ${a.category} (${a.breed})", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rsgPctStr,
                        onValueChange = {
                            rsgPctStr = it
                            it.toDoubleOrNull()?.let { v -> ctPctStr = (100.0 - v).coerceIn(0.0, 100.0).toString() }
                        },
                        label = { Text("RSG Share %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = ctPctStr,
                        onValueChange = {
                            ctPctStr = it
                            it.toDoubleOrNull()?.let { v -> rsgPctStr = (100.0 - v).coerceIn(0.0, 100.0).toString() }
                        },
                        label = { Text("Caretaker %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = agreementDate, onValueChange = { agreementDate = it }, label = { Text("Date") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = endDate, onValueChange = { endDate = it }, label = { Text("End Date") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = docTitle, onValueChange = { docTitle = it }, label = { Text("Document Title") }, singleLine = true)
                OutlinedTextField(value = responsibilities, onValueChange = { responsibilities = it }, label = { Text("Responsibilities") })
                OutlinedTextField(value = ownershipClause, onValueChange = { ownershipClause = it }, label = { Text("RSG Ownership Clause") })
                OutlinedButton(onClick = { pdfLauncher.launch(arrayOf("application/pdf")) }) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(pickedPdf?.fileName ?: initial?.fileName?.ifBlank { "Attach Agreement PDF (Optional)" } ?: "Attach Agreement PDF (Optional)")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    selectedCaretaker,
                    selectedAnimals.toList(),
                    agreementDate,
                    endDate,
                    responsibilities,
                    rsgPctStr.toDoubleOrNull() ?: 50.0,
                    ctPctStr.toDoubleOrNull() ?: 50.0,
                    ownershipClause,
                    docTitle,
                    pickedPdf?.fileName ?: "",
                    pickedPdf?.localPath ?: "",
                    pickedPdf?.pdfBase64 ?: ""
                )
            }) { Text("Save Agreement") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// =========================================================================
// MODULE 10: ANIMAL HISTORY & HEALTH / VACCINATION LOGS
// =========================================================================
fun LazyListScope.livestockHistoryAndHealthSection(
    uiState: RsgUiState,
    viewModel: RsgViewModel,
    selectedAnimalCode: String,
    onSelectAnimalCode: (String) -> Unit
) {
    item {
        HistoryAndHealthContent(
            uiState = uiState,
            viewModel = viewModel,
            selectedAnimalCode = selectedAnimalCode,
            onSelectAnimalCode = onSelectAnimalCode
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryAndHealthContent(
    uiState: RsgUiState,
    viewModel: RsgViewModel,
    selectedAnimalCode: String,
    onSelectAnimalCode: (String) -> Unit
) {
    val currency = uiState.settings.currencySymbol
    var showAddHealthDialog by remember { mutableStateOf(false) }
    var editingHealth by remember { mutableStateOf<LivestockHealthRecordEntity?>(null) }
    var deletingHealth by remember { mutableStateOf<LivestockHealthRecordEntity?>(null) }

    val filteredHealth = remember(uiState.lvHealthRecords, selectedAnimalCode) {
        if (selectedAnimalCode.isBlank()) uiState.lvHealthRecords
        else uiState.lvHealthRecords.filter { it.animalCode.equals(selectedAnimalCode, ignoreCase = true) }
    }
    val filteredHistory = remember(uiState.lvHistoryLogs, selectedAnimalCode) {
        if (selectedAnimalCode.isBlank()) uiState.lvHistoryLogs
        else uiState.lvHistoryLogs.filter { it.animalCode.equals(selectedAnimalCode, ignoreCase = true) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Rsg3DCard(glowColor = RsgVioletGlow, cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Animal History & Health (${filteredHistory.size})", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = RsgTextPrimary)
                        Text("Health, Vaccination, Treatments & Financial Audit Timeline", style = MaterialTheme.typography.labelSmall, color = RsgTextSecondary)
                    }
                    if (uiState.canManageLivestockOperations) {
                        Rsg3DButton(
                            text = "Log Health",
                            icon = Icons.Default.MedicalServices,
                            accentColor = RsgVioletGlow,
                            textColor = Color.White,
                            testTag = "lv_add_health_button",
                            onClick = { showAddHealthDialog = true }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    FilterChip(selected = selectedAnimalCode.isBlank(), onClick = { onSelectAnimalCode("") }, label = { Text("All Animals") })
                    uiState.lvAnimals.forEach { a ->
                        FilterChip(selected = selectedAnimalCode == a.animalCode, onClick = { onSelectAnimalCode(a.animalCode) }, label = { Text(a.animalCode) })
                    }
                }
            }
        }

        // Health & Vaccination Records Section
        Rsg3DCard(glowColor = RsgEmeraldGlow, cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Health, Vaccination & Treatment Records (${filteredHealth.size})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = RsgEmeraldGlow)
                if (filteredHealth.isEmpty()) {
                    Text("No health records for selection.", style = MaterialTheme.typography.bodySmall, color = RsgTextMuted)
                } else {
                    filteredHealth.forEach { h ->
                        Surface(
                            color = RsgEmeraldGlow.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, RsgEmeraldGlow.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text("${h.animalCode} • ${h.title}", fontWeight = FontWeight.Bold, color = RsgTextPrimary)
                                    ApprovalBadgePill(h.recordType)
                                }
                                Text("Date: ${h.date} • Vet: ${h.vetOrClinic.ifBlank { "N/A" }} • Next Due: ${h.nextDueDate.ifBlank { "N/A" }}", style = MaterialTheme.typography.labelSmall, color = RsgTextSecondary)
                                if (h.notes.isNotBlank()) Text(h.notes, style = MaterialTheme.typography.bodySmall, color = RsgTextMuted)
                                if (uiState.canManageLivestockOperations) {
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedButton(onClick = { editingHealth = h }) { Text("Edit") }
                                        OutlinedButton(onClick = { deletingHealth = h }) { Text("Delete", color = RsgRoseGlow) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Complete Audit Timeline
        Rsg3DCard(glowColor = RsgGoldPrimary, cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Complete Financial & Activity Audit Timeline", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = RsgGoldPrimary)
                if (filteredHistory.isEmpty()) {
                    Text("No activity logged yet.", color = RsgTextMuted)
                } else {
                    filteredHistory.forEachIndexed { idx, log ->
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${log.animalCode} • ${log.title}", fontWeight = FontWeight.Bold, color = RsgTextPrimary)
                                    Text(log.details, style = MaterialTheme.typography.bodySmall, color = RsgTextSecondary)
                                    Text("${log.date} ${log.time} • By ${log.actorName}", style = MaterialTheme.typography.labelSmall, color = RsgTextMuted)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    ApprovalBadgePill(log.eventType)
                                    if (log.amountEffect != 0.0) {
                                        Text(
                                            text = "${if (log.amountEffect > 0) "+" else ""}${SecurityUtils.formatCurrency(log.amountEffect, currency)}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (log.amountEffect > 0) RsgEmeraldGlow else RsgRoseGlow
                                        )
                                    }
                                }
                            }
                            if (idx < filteredHistory.lastIndex) HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = RsgBorderSubtle)
                        }
                    }
                }
            }
        }
    }

    if (showAddHealthDialog) {
        if (uiState.lvAnimals.isEmpty()) {
            AlertDialog(
                onDismissRequest = { showAddHealthDialog = false },
                title = { Text("Animal Required") },
                text = { Text("Add a livestock animal first before logging health/vaccination records.") },
                confirmButton = { TextButton(onClick = { showAddHealthDialog = false }) { Text("OK") } }
            )
        } else {
            HealthRecordFormDialog(
                title = "Add Health / Vaccination (${viewModel.generateNextHealthCode()})",
                animals = uiState.lvAnimals,
                initialAnimalCode = selectedAnimalCode.ifBlank { uiState.lvAnimals.first().animalCode },
                initial = null,
                onDismiss = { showAddHealthDialog = false },
                onSave = { animalCode, type, date, titleStr, vet, cost, nextDue, notes ->
                    viewModel.addLivestockHealthRecord(animalCode, type, date, titleStr, vet, cost, nextDue, notes)
                    showAddHealthDialog = false
                }
            )
        }
    }

    editingHealth?.let { h ->
        HealthRecordFormDialog(
            title = "Edit Health Log (${h.recordCode})",
            animals = uiState.lvAnimals,
            initialAnimalCode = h.animalCode,
            initial = h,
            onDismiss = { editingHealth = null },
            onSave = { animalCode, type, date, titleStr, vet, cost, nextDue, notes ->
                viewModel.updateLivestockHealthRecord(
                    h.copy(
                        animalCode = animalCode,
                        recordType = type,
                        date = date,
                        title = titleStr,
                        vetOrClinic = vet,
                        costHint = cost,
                        nextDueDate = nextDue,
                        notes = notes
                    )
                )
                editingHealth = null
            }
        )
    }

    deletingHealth?.let { h ->
        AlertDialog(
            onDismissRequest = { deletingHealth = null },
            title = { Text("Remove Health Record ${h.recordCode}?") },
            text = { Text("Record '${h.title}' will be archived while preserving history logs.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.softDeleteLivestockHealthRecord(h)
                    deletingHealth = null
                }) { Text("Confirm Delete", color = RsgRoseGlow) }
            },
            dismissButton = { TextButton(onClick = { deletingHealth = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun HealthRecordFormDialog(
    title: String,
    animals: List<LivestockAnimalEntity>,
    initialAnimalCode: String,
    initial: LivestockHealthRecordEntity?,
    onDismiss: () -> Unit,
    onSave: (animalCode: String, type: String, date: String, title: String, vet: String, costHint: Double, nextDue: String, notes: String) -> Unit
) {
    var animalCode by remember { mutableStateOf(initialAnimalCode) }
    var recType by remember { mutableStateOf(initial?.recordType ?: "VACCINATION") }
    var date by remember { mutableStateOf(initial?.date ?: SecurityUtils.currentDateString()) }
    var logTitle by remember { mutableStateOf(initial?.title ?: "") }
    var vet by remember { mutableStateOf(initial?.vetOrClinic ?: "") }
    var costHint by remember { mutableStateOf((initial?.costHint ?: 0.0).toString()) }
    var nextDue by remember { mutableStateOf(initial?.nextDueDate ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text("Select Animal", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    animals.forEach { a ->
                        FilterChip(selected = animalCode == a.animalCode, onClick = { animalCode = a.animalCode }, label = { Text(a.animalCode) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    LivestockConstants.HEALTH_RECORD_TYPES.forEach { t ->
                        FilterChip(selected = recType == t, onClick = { recType = t }, label = { Text(t) })
                    }
                }
                OutlinedTextField(value = logTitle, onValueChange = { logTitle = it }, label = { Text("Vaccine / Treatment Name *") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Date") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = nextDue, onValueChange = { nextDue = it }, label = { Text("Next Due") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = vet, onValueChange = { vet = it }, label = { Text("Veterinarian / Clinic") }, singleLine = true)
                OutlinedTextField(value = costHint, onValueChange = { costHint = it }, label = { Text("Fee Ref (log financial cost in Expenses)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") })
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(animalCode, recType, date, logTitle, vet, costHint.toDoubleOrNull() ?: 0.0, nextDue, notes)
            }) { Text("Save Health Log") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
