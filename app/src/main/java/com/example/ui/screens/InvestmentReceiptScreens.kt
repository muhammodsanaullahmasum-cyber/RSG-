package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.InvestmentEntity
import com.example.data.OfficialReceiptData
import com.example.data.PhoneDownloadManager
import com.example.data.SecurityUtils
import com.example.ui.components.Rsg3DButton
import com.example.ui.components.Rsg3DCard
import com.example.ui.components.RsgLogoEmblem
import com.example.ui.theme.LocalRsgTheme
import com.example.ui.theme.RsgBorderSubtle
import com.example.ui.theme.RsgCoralGlow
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



@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OfficialReceiptScreen(
    uiState: RsgUiState,
    onUpdateReceiptDraft: (OfficialReceiptData) -> Unit,
    onFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currency = uiState.settings.currencySymbol
    val currentUser = uiState.currentUser
    // 3 Admins (Super Admin, Member Admin, Finance Admin) can Edit/Add; regular Members can only View & Download PDF
    val canEdit = uiState.canEditInvestmentAndReceipt

    // Initial receipt state from activeReceiptDraft or latest Fund Deposit
    val initialDraft = remember(uiState.activeReceiptDraft) {
        uiState.activeReceiptDraft ?: run {
            val firstFund = uiState.fundContributions.firstOrNull()
            val firstExp = uiState.expenses.firstOrNull()
            when {
                firstFund != null -> {
                    val m = uiState.members.find { it.memberId == firstFund.memberId }
                    OfficialReceiptData(
                        receiptNumber = "RSG-RCPT-FND-${1000 + firstFund.id}",
                        date = firstFund.date,
                        recipientName = firstFund.memberName,
                        memberId = firstFund.memberId,
                        recipientEmail = m?.email ?: "",
                        mobile = m?.mobile ?: "",
                        receiptCategory = "Group Fund Deposit (টাকা জমা)",
                        paymentMethod = "Cash / bKash Verified",
                        amount = firstFund.amount,
                        projectOrReference = "Monthly Group Capital Fund (${firstFund.memberId})",
                        description = firstFund.description,
                        issuedBy = firstFund.addedBy,
                        status = firstFund.status,
                        isIncomeFlow = true
                    )
                }
                firstExp != null -> OfficialReceiptData(
                    receiptNumber = "RSG-RCPT-EXP-${2000 + firstExp.id}",
                    date = firstExp.date,
                    recipientName = firstExp.category,
                    memberId = "EXP-${firstExp.id}",
                    recipientEmail = currentUser?.email ?: "",
                    mobile = currentUser?.mobile ?: "",
                    receiptCategory = "Expense Voucher (খরচ ভাউচার)",
                    paymentMethod = "Treasury Cash Out",
                    amount = firstExp.amount,
                    projectOrReference = "${firstExp.category} Expense",
                    description = firstExp.description,
                    issuedBy = firstExp.addedBy,
                    status = "APPROVED",
                    isIncomeFlow = false
                )
                else -> OfficialReceiptData(
                    receiptNumber = "RSG-RCPT-${System.currentTimeMillis() % 100000}",
                    date = SecurityUtils.currentDateString(),
                    recipientName = currentUser?.name ?: "RSG Executive Member",
                    memberId = currentUser?.memberId ?: "RSG-001",
                    recipientEmail = currentUser?.email ?: "",
                    mobile = currentUser?.mobile ?: "+8801700-000000",
                    receiptCategory = "Group Fund Deposit (টাকা জমা)",
                    paymentMethod = "Cash / Bank Deposit",
                    amount = 25000.0,
                    projectOrReference = "RSG Capital & Investment Deposit",
                    description = "Verified deposit received into Rising Star Group official treasury account.",
                    issuedBy = "${currentUser?.name ?: "Super Admin"} (${currentUser?.userRole?.displayName ?: "Admin"})",
                    status = "VERIFIED",
                    isIncomeFlow = true
                )
            }
        }
    }

    var receiptNumber by rememberSaveable(initialDraft.receiptNumber) { mutableStateOf(initialDraft.receiptNumber) }
    var date by rememberSaveable(initialDraft.receiptNumber) { mutableStateOf(initialDraft.date) }
    var recipientName by rememberSaveable(initialDraft.receiptNumber) { mutableStateOf(initialDraft.recipientName) }
    var memberId by rememberSaveable(initialDraft.receiptNumber) { mutableStateOf(initialDraft.memberId) }
    var recipientEmail by rememberSaveable(initialDraft.receiptNumber) { mutableStateOf(initialDraft.recipientEmail) }
    var mobile by rememberSaveable(initialDraft.receiptNumber) { mutableStateOf(initialDraft.mobile) }
    var receiptCategory by rememberSaveable(initialDraft.receiptNumber) { mutableStateOf(initialDraft.receiptCategory) }
    var paymentMethod by rememberSaveable(initialDraft.receiptNumber) { mutableStateOf(initialDraft.paymentMethod) }
    var amountText by rememberSaveable(initialDraft.receiptNumber) { mutableStateOf(SecurityUtils.formatPlainNumber(initialDraft.amount)) }
    var projectOrReference by rememberSaveable(initialDraft.receiptNumber) { mutableStateOf(initialDraft.projectOrReference) }
    var description by rememberSaveable(initialDraft.receiptNumber) { mutableStateOf(initialDraft.description) }
    var issuedBy by rememberSaveable(initialDraft.receiptNumber) { mutableStateOf(initialDraft.issuedBy) }
    var status by rememberSaveable(initialDraft.receiptNumber) { mutableStateOf(initialDraft.status) }
    var isIncomeFlow by rememberSaveable(initialDraft.receiptNumber) { mutableStateOf(initialDraft.isIncomeFlow) }

    var showCustomizeForm by rememberSaveable { mutableStateOf(true) }
    var selectedSourceTab by rememberSaveable { mutableStateOf("DEPOSITS") }

    val liveReceipt = remember(
        receiptNumber, date, recipientName, memberId, recipientEmail, mobile,
        receiptCategory, paymentMethod, amountText, projectOrReference,
        description, issuedBy, status, isIncomeFlow
    ) {
        OfficialReceiptData(
            receiptNumber = receiptNumber.ifBlank { "RSG-RCPT-001" },
            date = date.ifBlank { SecurityUtils.currentDateString() },
            recipientName = recipientName.ifBlank { "RSG Member" },
            memberId = memberId.ifBlank { "RSG-001" },
            recipientEmail = recipientEmail.trim(),
            mobile = mobile,
            receiptCategory = receiptCategory.ifBlank { "Official Money Receipt" },
            paymentMethod = paymentMethod.ifBlank { "Cash / Bank" },
            amount = amountText.toDoubleOrNull() ?: 0.0,
            projectOrReference = projectOrReference.ifBlank { "RSG Financial Voucher" },
            description = description.ifBlank { "Official verified financial transaction." },
            issuedBy = issuedBy.ifBlank { "RSG Finance Admin" },
            status = status.ifBlank { "VERIFIED" },
            isIncomeFlow = isIncomeFlow
        )
    }

    // Reliable PDF file download helper + SAF fallback with persistent cache backup
    var pendingPdfBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingPdfCachePath by rememberSaveable { mutableStateOf<String?>(null) }
    val saveReceiptPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val bytes = pendingPdfBytes ?: pendingPdfCachePath?.let { path ->
            runCatching { java.io.File(path).takeIf { it.exists() }?.readBytes() }.getOrNull()
        }
        if (uri != null && bytes != null && bytes.isNotEmpty()) {
            val ok = PhoneDownloadManager.writeBytesToUri(context, uri, bytes)
            if (ok) {
                onFeedback("Official Receipt PDF saved directly to your phone!")
            } else {
                onFeedback("Failed to save Receipt PDF.")
            }
        } else if (uri != null) {
            onFeedback("PDF ডেটা পাওয়া যায়নি, অনুগ্রহ করে আবার চেষ্টা করুন।")
        }
        pendingPdfBytes = null
        pendingPdfCachePath = null
    }

    fun downloadReceiptPdf(rawFileName: String, generateBytes: () -> ByteArray) {
        val safeName = PhoneDownloadManager.sanitizePdfFileName(rawFileName)
        val pdfBytes = runCatching { generateBytes() }.getOrElse { err ->
            onFeedback("Receipt PDF তৈরি করতে সমস্যা হয়েছে: ${err.message ?: "Unknown error"}")
            return
        }
        if (pdfBytes.isEmpty()) {
            onFeedback("Receipt PDF তৈরি করা যায়নি।")
            return
        }
        val directResult = PhoneDownloadManager.savePdfToDownloads(
            context = context,
            rawFileName = safeName,
            pdfBytes = pdfBytes
        )
        if (directResult.success) {
            onFeedback("Receipt PDF ডাউনলোড হয়েছে: ${directResult.displayLocation}")
            return
        }
        val backupFile = runCatching {
            val dir = java.io.File(context.cacheDir, "receipts")
            if (!dir.exists()) dir.mkdirs()
            java.io.File(dir, "pending_download.pdf").also { f ->
                java.io.FileOutputStream(f).use { out ->
                    out.write(pdfBytes)
                    out.flush()
                }
            }
        }.getOrNull()
        pendingPdfBytes = pdfBytes
        pendingPdfCachePath = backupFile?.absolutePath
        try {
            saveReceiptPdfLauncher.launch(safeName)
        } catch (_: Exception) {
            onFeedback("ডিভাইসে PDF ফাইল সেভ করা যায়নি।")
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .testTag("official_receipt_screen")
    ) {
        // 1. Header with Direct PDF Download Button
        item {
            InvestmentScreenHeader(
                title = "Receipt PDF (জমা ও খরচের রিসিট)",
                subtitle = if (canEdit) {
                    "Admin Mode: জমা ও খরচের রিসিট — Edit, Email & PDF"
                } else {
                    "Member View: জমা ও খরচের রিসিট — View & Download PDF"
                },
                actionContent = {
                    Rsg3DButton(
                        text = "Download PDF",
                        icon = Icons.Default.Download,
                        accentColor = RsgEmeraldGlow,
                        onClick = {
                            onUpdateReceiptDraft(liveReceipt)
                            downloadReceiptPdf("${liveReceipt.receiptNumber}.pdf") {
                                PhoneDownloadManager.buildOfficialReceiptPdfBytes(
                                    context = context,
                                    receipt = liveReceipt,
                                    currencySymbol = currency,
                                    uiState = uiState
                                )
                            }
                        },
                        modifier = Modifier.testTag("receipt_top_download_pdf_btn")
                    )
                }
            )
        }

        // 2. Deposit vs Expense Master Summary Card (কে কত টাকা জমা দিল এবং কত টাকা খরচ হইলো)
        item {
            Rsg3DCard(
                glowColor = RsgGoldPrimary,
                cornerRadius = 20.dp,
                depthHeight = 5.dp,
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "কে কত টাকা জমা দিল ও কত টাকা খরচ হইলো",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = RsgGoldPrimary
                            )
                            Text(
                                text = "Complete Member Deposit & Organizational Expense Receipt Ledger",
                                style = MaterialTheme.typography.labelSmall,
                                color = RsgTextSecondary
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // Total Deposit Box
                        Surface(
                            color = RsgEmeraldGlow.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, RsgEmeraldGlow.copy(alpha = 0.5f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "মোট জমা (TOTAL DEPOSIT)",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = RsgEmeraldGlow
                                )
                                Text(
                                    text = "+${SecurityUtils.formatCurrency(uiState.totalFund, currency)}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = RsgTextPrimary
                                )
                                Text(
                                    text = "${uiState.fundContributions.size} Fund + ${uiState.cashEntries.count { it.isCashIn }} Cash In",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RsgTextSecondary
                                )
                            }
                        }

                        // Total Expense Box
                        Surface(
                            color = RsgRoseGlow.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, RsgRoseGlow.copy(alpha = 0.5f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "মোট খরচ (TOTAL EXPENSE)",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = RsgRoseGlow
                                )
                                Text(
                                    text = "-${SecurityUtils.formatCurrency(uiState.totalExpense, currency)}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = RsgTextPrimary
                                )
                                Text(
                                    text = "${uiState.expenses.size} Expense + ${uiState.cashEntries.count { !it.isCashIn }} Cash Out",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RsgTextSecondary
                                )
                            }
                        }
                    }

                    Rsg3DButton(
                        text = "Download Full Deposit & Expense Receipt PDF (জমা ও খরচের পূর্ণাঙ্গ পিডিএফ)",
                        icon = Icons.Default.PictureAsPdf,
                        accentColor = RsgGoldPrimary,
                        onClick = {
                            downloadReceiptPdf("RSG_Deposit_And_Expense_Receipt_${SecurityUtils.currentDateString()}.pdf") {
                                PhoneDownloadManager.buildDepositAndExpenseStatementPdfBytes(context, uiState)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("download_full_deposit_expense_pdf_btn")
                    )
                }
            }
        }

        // 3. Interactive Deposit ("কে কত টাকা জমা দিল") & Expense ("কত টাকা খরচ হইলো") Selector List
        item {
            Rsg3DCard(
                glowColor = RsgCyanGlow,
                cornerRadius = 20.dp,
                depthHeight = 5.dp,
                contentPadding = PaddingValues(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf(
                            "DEPOSITS" to "কে কত জমা দিল (${uiState.fundContributions.size + uiState.cashEntries.count { it.isCashIn }})",
                            "EXPENSES" to "কত খরচ হইলো (${uiState.expenses.size + uiState.cashEntries.count { !it.isCashIn }})",
                            "MEMBER_TOTALS" to "মেম্বার মোট জমা (${uiState.memberContributions.size})",
                            "INVESTMENTS" to "ইনভেস্টমেন্ট (${uiState.investments.size})"
                        ).forEach { (key, label) ->
                            val selected = selectedSourceTab == key
                            Surface(
                                color = if (selected) RsgGoldPrimary else RsgSurfaceElevated,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { selectedSourceTab = key }
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) {
                                        if (LocalRsgTheme.current.isLogoWallpaper) Color.White else Color.Black
                                    } else RsgTextSecondary,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                                )
                            }
                        }
                    }

                    when (selectedSourceTab) {
                        "DEPOSITS" -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                uiState.fundContributions.take(12).forEach { f ->
                                    val memberObj = uiState.members.find { it.memberId == f.memberId }
                                    Surface(
                                        color = RsgSurfaceElevated,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, RsgEmeraldGlow.copy(alpha = 0.45f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(10.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(CircleShape)
                                                        .background(RsgEmeraldGlow.copy(alpha = 0.18f))
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.ArrowDownward,
                                                        contentDescription = "Deposit",
                                                        tint = RsgEmeraldGlow,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "${f.memberName} (${f.memberId})",
                                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                        color = RsgTextPrimary
                                                    )
                                                    Text(
                                                        text = "${f.description} • ${f.date}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = RsgTextSecondary
                                                    )
                                                    if (!memberObj?.email.isNullOrBlank()) {
                                                        Text(
                                                            text = "Gmail: ${memberObj?.email}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = RsgCyanGlow
                                                        )
                                                    }
                                                }
                                            }

                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = "+${SecurityUtils.formatCurrency(f.amount, currency)}",
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                                    color = RsgEmeraldGlow
                                                )
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Surface(
                                                        color = RsgGoldPrimary,
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier.clickable {
                                                            receiptNumber = "RSG-RCPT-FND-${1000 + f.id}"
                                                            date = f.date
                                                            recipientName = f.memberName
                                                            memberId = f.memberId
                                                            recipientEmail = memberObj?.email ?: ""
                                                            mobile = memberObj?.mobile ?: ""
                                                            receiptCategory = "Group Fund Deposit (টাকা জমা)"
                                                            paymentMethod = "Verified Fund Deposit"
                                                            amountText = SecurityUtils.formatPlainNumber(f.amount)
                                                            projectOrReference = "Monthly Group Capital Fund (${f.memberId})"
                                                            description = f.description
                                                            issuedBy = f.addedBy
                                                            status = f.status
                                                            isIncomeFlow = true
                                                            onFeedback("Loaded Deposit Receipt for ${f.memberName}")
                                                        }
                                                    ) {
                                                        Text(
                                                            text = "View",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                            color = if (LocalRsgTheme.current.isLogoWallpaper) Color.White else Color.Black,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                        )
                                                    }

                                                    Surface(
                                                        color = RsgEmeraldGlow,
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier.clickable {
                                                            val r = OfficialReceiptData(
                                                                receiptNumber = "RSG-RCPT-FND-${1000 + f.id}",
                                                                date = f.date,
                                                                recipientName = f.memberName,
                                                                memberId = f.memberId,
                                                                recipientEmail = memberObj?.email ?: "",
                                                                mobile = memberObj?.mobile ?: "",
                                                                receiptCategory = "Group Fund Deposit (টাকা জমা)",
                                                                paymentMethod = "Verified Fund Deposit",
                                                                amount = f.amount,
                                                                projectOrReference = "Monthly Group Capital Fund (${f.memberId})",
                                                                description = f.description,
                                                                issuedBy = f.addedBy,
                                                                status = f.status,
                                                                isIncomeFlow = true
                                                            )
                                                            downloadReceiptPdf("${r.receiptNumber}.pdf") {
                                                                PhoneDownloadManager.buildOfficialReceiptPdfBytes(
                                                                    context = context,
                                                                    receipt = r,
                                                                    currencySymbol = currency,
                                                                    uiState = uiState
                                                                )
                                                            }
                                                        }
                                                    ) {
                                                        Text(
                                                            text = "PDF",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                            color = if (LocalRsgTheme.current.isLogoWallpaper) Color.White else Color.Black,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                        )
                                                    }

                                                    Surface(
                                                        color = RsgCyanGlow,
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier.clickable {
                                                            val r = OfficialReceiptData(
                                                                receiptNumber = "RSG-RCPT-FND-${1000 + f.id}",
                                                                date = f.date,
                                                                recipientName = f.memberName,
                                                                memberId = f.memberId,
                                                                recipientEmail = memberObj?.email ?: "",
                                                                mobile = memberObj?.mobile ?: "",
                                                                receiptCategory = "Group Fund Deposit (টাকা জমা)",
                                                                paymentMethod = "Verified Fund Deposit",
                                                                amount = f.amount,
                                                                projectOrReference = "Monthly Group Capital Fund (${f.memberId})",
                                                                description = f.description,
                                                                issuedBy = f.addedBy,
                                                                status = f.status,
                                                                isIncomeFlow = true
                                                            )
                                                            PhoneDownloadManager.sendReceiptToMemberEmail(
                                                                context = context,
                                                                receipt = r,
                                                                currencySymbol = currency,
                                                                uiState = uiState
                                                            )
                                                        }
                                                    ) {
                                                        Text(
                                                            text = "Gmail",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                            color = if (LocalRsgTheme.current.isLogoWallpaper) Color.White else Color.Black,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // Also include Treasury Cash In (+) entries under Deposits
                                uiState.cashEntries.filter { it.isCashIn }.take(10).forEach { cashIn ->
                                    Surface(
                                        color = RsgSurfaceElevated,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, RsgEmeraldGlow.copy(alpha = 0.45f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(10.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(CircleShape)
                                                        .background(RsgEmeraldGlow.copy(alpha = 0.18f))
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.ArrowDownward,
                                                        contentDescription = "Cash In",
                                                        tint = RsgEmeraldGlow,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "Treasury Cash In (+)",
                                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                        color = RsgEmeraldGlow
                                                    )
                                                    Text(
                                                        text = "${cashIn.description} • ${cashIn.date}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = RsgTextSecondary
                                                    )
                                                    Text(
                                                        text = "Added by: ${cashIn.addedBy}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = RsgTextMuted
                                                    )
                                                }
                                            }

                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = "+${SecurityUtils.formatCurrency(cashIn.amount, currency)}",
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                                    color = RsgEmeraldGlow
                                                )
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Surface(
                                                        color = RsgGoldPrimary,
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier.clickable {
                                                            receiptNumber = "RSG-RCPT-CIN-${3000 + cashIn.id}"
                                                            date = cashIn.date
                                                            recipientName = "RSG Treasury (Cash In)"
                                                            memberId = "RSG-CASH-IN"
                                                            recipientEmail = currentUser?.email ?: ""
                                                            mobile = ""
                                                            receiptCategory = "Treasury Cash In (ক্যাশ জমা)"
                                                            paymentMethod = "Direct Treasury Cash In"
                                                            amountText = SecurityUtils.formatPlainNumber(cashIn.amount)
                                                            projectOrReference = "Group Fund & Treasury Cash In"
                                                            description = cashIn.description
                                                            issuedBy = cashIn.addedBy
                                                            status = "VERIFIED"
                                                            isIncomeFlow = true
                                                            onFeedback("Loaded Cash In Receipt")
                                                        }
                                                    ) {
                                                        Text(
                                                            text = "View",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                            color = if (LocalRsgTheme.current.isLogoWallpaper) Color.White else Color.Black,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                        )
                                                    }

                                                    Surface(
                                                        color = RsgEmeraldGlow,
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier.clickable {
                                                            val r = OfficialReceiptData(
                                                                receiptNumber = "RSG-RCPT-CIN-${3000 + cashIn.id}",
                                                                date = cashIn.date,
                                                                recipientName = "RSG Treasury (Cash In)",
                                                                memberId = "RSG-CASH-IN",
                                                                recipientEmail = currentUser?.email ?: "",
                                                                mobile = "",
                                                                receiptCategory = "Treasury Cash In (ক্যাশ জমা)",
                                                                paymentMethod = "Direct Treasury Cash In",
                                                                amount = cashIn.amount,
                                                                projectOrReference = "Group Fund & Treasury Cash In",
                                                                description = cashIn.description,
                                                                issuedBy = cashIn.addedBy,
                                                                status = "VERIFIED",
                                                                isIncomeFlow = true
                                                            )
                                                            downloadReceiptPdf("${r.receiptNumber}.pdf") {
                                                                PhoneDownloadManager.buildOfficialReceiptPdfBytes(
                                                                    context = context,
                                                                    receipt = r,
                                                                    currencySymbol = currency,
                                                                    uiState = uiState
                                                                )
                                                            }
                                                        }
                                                    ) {
                                                        Text(
                                                            text = "PDF",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                            color = if (LocalRsgTheme.current.isLogoWallpaper) Color.White else Color.Black,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        "EXPENSES" -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                uiState.expenses.take(12).forEach { exp ->
                                    Surface(
                                        color = RsgSurfaceElevated,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, RsgRoseGlow.copy(alpha = 0.45f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(10.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(CircleShape)
                                                        .background(RsgRoseGlow.copy(alpha = 0.18f))
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.ArrowUpward,
                                                        contentDescription = "Expense",
                                                        tint = RsgRoseGlow,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = exp.category,
                                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                        color = RsgTextPrimary
                                                    )
                                                    Text(
                                                        text = "${exp.description} • ${exp.date}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = RsgTextSecondary
                                                    )
                                                    Text(
                                                        text = "Approved by: ${exp.addedBy}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = RsgTextMuted
                                                    )
                                                }
                                            }

                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = "-${SecurityUtils.formatCurrency(exp.amount, currency)}",
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                                    color = RsgRoseGlow
                                                )
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Surface(
                                                        color = RsgGoldPrimary,
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier.clickable {
                                                            receiptNumber = "RSG-RCPT-EXP-${2000 + exp.id}"
                                                            date = exp.date
                                                            recipientName = exp.category
                                                            memberId = "EXP-${exp.id}"
                                                            recipientEmail = currentUser?.email ?: ""
                                                            mobile = ""
                                                            receiptCategory = "Expense Voucher (খরচ ভাউচার)"
                                                            paymentMethod = "Treasury Expense Voucher"
                                                            amountText = SecurityUtils.formatPlainNumber(exp.amount)
                                                            projectOrReference = "${exp.category} Expense"
                                                            description = exp.description
                                                            issuedBy = exp.addedBy
                                                            status = "APPROVED"
                                                            isIncomeFlow = false
                                                            onFeedback("Loaded Expense Receipt for ${exp.category}")
                                                        }
                                                    ) {
                                                        Text(
                                                            text = "View",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                            color = if (LocalRsgTheme.current.isLogoWallpaper) Color.White else Color.Black,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                        )
                                                    }

                                                    Surface(
                                                        color = RsgRoseGlow,
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier.clickable {
                                                            val r = OfficialReceiptData(
                                                                receiptNumber = "RSG-RCPT-EXP-${2000 + exp.id}",
                                                                date = exp.date,
                                                                recipientName = exp.category,
                                                                memberId = "EXP-${exp.id}",
                                                                recipientEmail = currentUser?.email ?: "",
                                                                mobile = "",
                                                                receiptCategory = "Expense Voucher (খরচ ভাউচার)",
                                                                paymentMethod = "Treasury Expense Voucher",
                                                                amount = exp.amount,
                                                                projectOrReference = "${exp.category} Expense",
                                                                description = exp.description,
                                                                issuedBy = exp.addedBy,
                                                                status = "APPROVED",
                                                                isIncomeFlow = false
                                                            )
                                                            downloadReceiptPdf("${r.receiptNumber}.pdf") {
                                                                PhoneDownloadManager.buildOfficialReceiptPdfBytes(
                                                                    context = context,
                                                                    receipt = r,
                                                                    currencySymbol = currency,
                                                                    uiState = uiState
                                                                )
                                                            }
                                                        }
                                                    ) {
                                                        Text(
                                                            text = "PDF",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                            color = Color.White,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // Also include Treasury Cash Out (-) entries under Expenses
                                uiState.cashEntries.filter { !it.isCashIn }.take(10).forEach { cashOut ->
                                    Surface(
                                        color = RsgSurfaceElevated,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, RsgCoralGlow.copy(alpha = 0.45f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(10.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(CircleShape)
                                                        .background(RsgCoralGlow.copy(alpha = 0.18f))
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.ArrowUpward,
                                                        contentDescription = "Cash Out",
                                                        tint = RsgCoralGlow,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "Treasury Cash Out (-)",
                                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                        color = RsgCoralGlow
                                                    )
                                                    Text(
                                                        text = "${cashOut.description} • ${cashOut.date}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = RsgTextSecondary
                                                    )
                                                    Text(
                                                        text = "Added by: ${cashOut.addedBy}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = RsgTextMuted
                                                    )
                                                }
                                            }

                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = "-${SecurityUtils.formatCurrency(cashOut.amount, currency)}",
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                                    color = RsgCoralGlow
                                                )
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Surface(
                                                        color = RsgGoldPrimary,
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier.clickable {
                                                            receiptNumber = "RSG-RCPT-COUT-${4000 + cashOut.id}"
                                                            date = cashOut.date
                                                            recipientName = "RSG Treasury (Cash Out)"
                                                            memberId = "RSG-CASH-OUT"
                                                            recipientEmail = currentUser?.email ?: ""
                                                            mobile = ""
                                                            receiptCategory = "Treasury Cash Out (ক্যাশ খরচ)"
                                                            paymentMethod = "Direct Treasury Cash Out"
                                                            amountText = SecurityUtils.formatPlainNumber(cashOut.amount)
                                                            projectOrReference = "Organizational Cash Out / Expense"
                                                            description = cashOut.description
                                                            issuedBy = cashOut.addedBy
                                                            status = "APPROVED"
                                                            isIncomeFlow = false
                                                            onFeedback("Loaded Cash Out Receipt")
                                                        }
                                                    ) {
                                                        Text(
                                                            text = "View",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                            color = if (LocalRsgTheme.current.isLogoWallpaper) Color.White else Color.Black,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                        )
                                                    }

                                                    Surface(
                                                        color = RsgCoralGlow,
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier.clickable {
                                                            val r = OfficialReceiptData(
                                                                receiptNumber = "RSG-RCPT-COUT-${4000 + cashOut.id}",
                                                                date = cashOut.date,
                                                                recipientName = "RSG Treasury (Cash Out)",
                                                                memberId = "RSG-CASH-OUT",
                                                                recipientEmail = currentUser?.email ?: "",
                                                                mobile = "",
                                                                receiptCategory = "Treasury Cash Out (ক্যাশ খরচ)",
                                                                paymentMethod = "Direct Treasury Cash Out",
                                                                amount = cashOut.amount,
                                                                projectOrReference = "Organizational Cash Out / Expense",
                                                                description = cashOut.description,
                                                                issuedBy = cashOut.addedBy,
                                                                status = "APPROVED",
                                                                isIncomeFlow = false
                                                            )
                                                            downloadReceiptPdf("${r.receiptNumber}.pdf") {
                                                                PhoneDownloadManager.buildOfficialReceiptPdfBytes(
                                                                    context = context,
                                                                    receipt = r,
                                                                    currencySymbol = currency,
                                                                    uiState = uiState
                                                                )
                                                            }
                                                        }
                                                    ) {
                                                        Text(
                                                            text = "PDF",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                            color = Color.White,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        "MEMBER_TOTALS" -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                uiState.memberContributions.forEach { summary ->
                                    val m = summary.member
                                    Surface(
                                        color = RsgSurfaceElevated,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, RsgGoldPrimary.copy(alpha = 0.45f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(10.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${m.name} (${m.memberId})",
                                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                    color = RsgTextPrimary
                                                )
                                                Text(
                                                    text = "${summary.contributionCount} Deposits • Share: ${"%.1f".format(summary.sharePercentage * 100f)}%",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = RsgTextSecondary
                                                )
                                                Text(
                                                    text = "Gmail: ${m.email}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = RsgCyanGlow
                                                )
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = SecurityUtils.formatCurrency(summary.totalAmount, currency),
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                                    color = RsgGoldPrimary
                                                )
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Surface(
                                                        color = RsgEmeraldGlow,
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier.clickable {
                                                            receiptNumber = "RSG-RCPT-MEM-${m.memberId}"
                                                            date = summary.lastContributionDate
                                                            recipientName = m.name
                                                            memberId = m.memberId
                                                            recipientEmail = m.email
                                                            mobile = m.mobile
                                                            receiptCategory = "Cumulative Member Deposit Receipt"
                                                            paymentMethod = "Verified Group Fund"
                                                            amountText = SecurityUtils.formatPlainNumber(summary.totalAmount)
                                                            projectOrReference = "Total Member Fund Share (${"%.1f".format(summary.sharePercentage * 100f)}%)"
                                                            description = "Total ${summary.contributionCount} verified deposits by ${m.name} (${m.memberId})."
                                                            issuedBy = "${currentUser?.name ?: "Admin"}"
                                                            status = "VERIFIED"
                                                            isIncomeFlow = true
                                                            onFeedback("Loaded Cumulative Deposit Receipt for ${m.name}")
                                                        }
                                                    ) {
                                                        Text(
                                                            text = "Receipt",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                            color = if (LocalRsgTheme.current.isLogoWallpaper) Color.White else Color.Black,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                        )
                                                    }

                                                    Surface(
                                                        color = RsgCyanGlow,
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier.clickable {
                                                            val r = OfficialReceiptData(
                                                                receiptNumber = "RSG-RCPT-MEM-${m.memberId}",
                                                                date = summary.lastContributionDate,
                                                                recipientName = m.name,
                                                                memberId = m.memberId,
                                                                recipientEmail = m.email,
                                                                mobile = m.mobile,
                                                                receiptCategory = "Cumulative Member Deposit Receipt",
                                                                paymentMethod = "Verified Group Fund",
                                                                amount = summary.totalAmount,
                                                                projectOrReference = "Total Member Fund Share (${"%.1f".format(summary.sharePercentage * 100f)}%)",
                                                                description = "Total ${summary.contributionCount} verified deposits by ${m.name} (${m.memberId}).",
                                                                issuedBy = "${currentUser?.name ?: "Admin"}",
                                                                status = "VERIFIED",
                                                                isIncomeFlow = true
                                                            )
                                                            PhoneDownloadManager.sendReceiptToMemberEmail(
                                                                context = context,
                                                                receipt = r,
                                                                currencySymbol = currency,
                                                                uiState = uiState
                                                            )
                                                        }
                                                    ) {
                                                        Text(
                                                            text = "Gmail",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                            color = if (LocalRsgTheme.current.isLogoWallpaper) Color.White else Color.Black,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        else -> {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                uiState.investments.forEach { inv ->
                                    Surface(
                                        color = RsgSurfaceElevated,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, RsgGoldPrimary.copy(alpha = 0.45f)),
                                        modifier = Modifier.clickable {
                                            receiptNumber = "RSG-RCPT-${inv.projectCode}-${100 + inv.id}"
                                            date = inv.startDate
                                            recipientName = inv.managedBy
                                            memberId = inv.projectCode
                                            recipientEmail = currentUser?.email ?: ""
                                            receiptCategory = "Investment Allocation"
                                            paymentMethod = "Treasury / Bank Transfer"
                                            amountText = SecurityUtils.formatPlainNumber(inv.investedAmount)
                                            projectOrReference = "${inv.projectCode} • ${inv.title} (${inv.category})"
                                            description = "${inv.description} | Expected ROI: ${inv.expectedReturnRate}%"
                                            issuedBy = inv.addedBy
                                            status = inv.status
                                            isIncomeFlow = false
                                            onFeedback("Loaded receipt for ${inv.title}")
                                        }
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                            Text(
                                                text = "${inv.projectCode} • ${inv.title}",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = RsgTextPrimary
                                            )
                                            Text(
                                                text = "${SecurityUtils.formatCurrency(inv.investedAmount, currency)} • ${inv.category}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = RsgGoldPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Live Visual Official Money Receipt Preview Card (ঠিক পিডিএফ রিসিটের মতো প্রিভিউ + জমা ও খরচের হিসাব)
        item {
            Rsg3DCard(
                glowColor = if (liveReceipt.isIncomeFlow) RsgEmeraldGlow else RsgRoseGlow,
                cornerRadius = 22.dp,
                depthHeight = 7.dp,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("live_receipt_preview_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFF8FAFC))
                        .border(2.5.dp, RsgGoldPrimary, RoundedCornerShape(22.dp))
                        .padding(16.dp)
                ) {
                    // Dark & Gold Receipt Header Banner
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xFF0B0F19), Color(0xFF1E293B))
                                )
                            )
                            .border(1.5.dp, RsgGoldPrimary, RoundedCornerShape(14.dp))
                            .padding(14.dp)
                    ) {
                        RsgLogoEmblem(size = 54.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "RISING STAR GROUP (RSG)",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.6.sp
                                ),
                                color = RsgGoldPrimary
                            )
                            Text(
                                text = if (liveReceipt.isIncomeFlow) {
                                    "OFFICIAL DEPOSIT MONEY RECEIPT"
                                } else {
                                    "OFFICIAL EXPENSE / OUTFLOW VOUCHER"
                                },
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            Text(
                                text = "Smart Management | Stronger Together • Deposit & Expense Statement",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Receipt Number, Date & Status Strip
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFFEF9C3))
                            .border(1.dp, Color(0xFFEAB308), RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Column {
                            Text(
                                text = "RECEIPT NO: ${liveReceipt.receiptNumber}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color(0xFF0F172A)
                            )
                            Text(
                                text = "DATE: ${liveReceipt.date}  •  METHOD: ${liveReceipt.paymentMethod}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color(0xFF713F12)
                            )
                        }
                        Surface(
                            color = if (liveReceipt.isIncomeFlow) Color(0xFF059669) else Color(0xFFE11D48),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = if (liveReceipt.isIncomeFlow) "★ DEPOSIT: ${liveReceipt.status}" else "★ EXPENSE: ${liveReceipt.status}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Recipient / Member Details Box
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White)
                            .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(10.dp))
                            .padding(12.dp)
                    ) {
                        ReceiptPreviewRow(
                            if (liveReceipt.isIncomeFlow) "Deposited By / Member:" else "Expense / Paid To:",
                            "${liveReceipt.recipientName} (${liveReceipt.memberId})"
                        )
                        if (liveReceipt.recipientEmail.isNotBlank()) {
                            ReceiptPreviewRow("Auto-Receipt Gmail:", liveReceipt.recipientEmail)
                        }
                        if (liveReceipt.mobile.isNotBlank()) {
                            ReceiptPreviewRow("Mobile / Contact:", liveReceipt.mobile)
                        }
                        ReceiptPreviewRow("Category:", liveReceipt.receiptCategory)
                        ReceiptPreviewRow("Project / Reference:", liveReceipt.projectOrReference)
                        ReceiptPreviewRow("Particulars / Details:", liveReceipt.description)
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Total Amount & In Words Highlight Box
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (liveReceipt.isIncomeFlow) Color(0xFFECFDF5) else Color(0xFFFFF1F2))
                            .border(
                                1.5.dp,
                                if (liveReceipt.isIncomeFlow) Color(0xFF10B981) else Color(0xFFF43F5E),
                                RoundedCornerShape(12.dp)
                            )
                            .padding(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (liveReceipt.isIncomeFlow) "VOUCHER DEPOSIT AMOUNT" else "VOUCHER EXPENSE AMOUNT",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = if (liveReceipt.isIncomeFlow) Color(0xFF065F46) else Color(0xFF9F1239)
                            )
                            val prefix = if (liveReceipt.isIncomeFlow) "+" else "-"
                            Text(
                                text = "$prefix${SecurityUtils.formatCurrency(liveReceipt.amount, currency)}",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Black),
                                color = if (liveReceipt.isIncomeFlow) Color(0xFF047857) else Color(0xFFBE123C)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "In Words: ${PhoneDownloadManager.numberToWords(liveReceipt.amount)}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontStyle = FontStyle.Italic,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = Color(0xFF0F172A)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Embedded Deposit & Expense Breakdown inside the Receipt Preview (কে কত টাকা জমা দিল ও কত টাকা খরচ হলো)
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFF1F5F9))
                            .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(10.dp))
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "📊 কে কত টাকা জমা দিল ও কত টাকা খরচ হইলো (PDF Ledger Summary)",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color(0xFF0F172A)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            // Left Column: Member Deposits
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White)
                                    .padding(8.dp)
                            ) {
                                Text(
                                    text = "কে কত জমা দিল (Deposits)",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = Color(0xFF047857)
                                )
                                HorizontalDivider(color = Color(0xFFE2E8F0))
                                uiState.memberContributions.take(5).forEach { s ->
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = s.member.name.take(12),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF0F172A),
                                            maxLines = 1
                                        )
                                        Text(
                                            text = "+${SecurityUtils.formatCurrency(s.totalAmount, currency)}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = Color(0xFF059669)
                                        )
                                    }
                                }
                            }

                            // Right Column: Expenses
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White)
                                    .padding(8.dp)
                            ) {
                                Text(
                                    text = "কত খরচ হইলো (Expenses)",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = Color(0xFFBE123C)
                                )
                                HorizontalDivider(color = Color(0xFFE2E8F0))
                                uiState.expenses.take(5).forEach { e ->
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = e.category.take(12),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF0F172A),
                                            maxLines = 1
                                        )
                                        Text(
                                            text = "-${SecurityUtils.formatCurrency(e.amount, currency)}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = Color(0xFFE11D48)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Signatures & Official Seal Row
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f)
                        ) {
                            HorizontalDivider(color = Color(0xFF475569), thickness = 1.dp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Depositor / Member",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFF0F172A)
                            )
                            Text(
                                text = liveReceipt.recipientName,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF64748B),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .padding(horizontal = 8.dp)
                                .size(62.dp)
                                .border(2.dp, Color(0xFF059669), CircleShape)
                                .padding(4.dp)
                        ) {
                            Text(
                                text = "RSG\nVERIFIED\nSEAL",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 8.sp,
                                    lineHeight = 10.sp
                                ),
                                color = Color(0xFF059669),
                                textAlign = TextAlign.Center
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f)
                        ) {
                            HorizontalDivider(color = Color(0xFF475569), thickness = 1.dp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Authorized Signature",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFF0F172A)
                            )
                            Text(
                                text = liveReceipt.issuedBy,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF64748B),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 5. Primary PDF Download, Gmail Auto-Send, Print & Share Action Bar
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Rsg3DButton(
                    text = "Download Official Receipt PDF (.pdf)",
                    icon = Icons.Default.PictureAsPdf,
                    accentColor = RsgEmeraldGlow,
                    onClick = {
                        onUpdateReceiptDraft(liveReceipt)
                        downloadReceiptPdf("${liveReceipt.receiptNumber}.pdf") {
                            PhoneDownloadManager.buildOfficialReceiptPdfBytes(
                                context = context,
                                receipt = liveReceipt,
                                currencySymbol = currency,
                                uiState = uiState
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("download_receipt_pdf_main_btn")
                )

                Rsg3DButton(
                    text = if (liveReceipt.recipientEmail.isNotBlank()) {
                        "Send PDF Receipt to Gmail (${liveReceipt.recipientEmail})"
                    } else {
                        "Send PDF Receipt to Member Gmail / Email"
                    },
                    icon = Icons.Default.Email,
                    accentColor = RsgCyanGlow,
                    onClick = {
                        onUpdateReceiptDraft(liveReceipt)
                        val ok = PhoneDownloadManager.sendReceiptToMemberEmail(
                            context = context,
                            receipt = liveReceipt,
                            currencySymbol = currency,
                            uiState = uiState
                        )
                        if (ok) {
                            onFeedback("Opening Gmail with PDF Receipt attached for ${liveReceipt.recipientEmail.ifBlank { liveReceipt.recipientName }}!")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("send_receipt_gmail_btn")
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Rsg3DButton(
                        text = "Print / Save A4 PDF",
                        icon = Icons.Default.Print,
                        accentColor = RsgGoldPrimary,
                        onClick = {
                            onUpdateReceiptDraft(liveReceipt)
                            val saved = PhoneDownloadManager.printOrSaveReceiptPdf(
                                context = context,
                                receipt = liveReceipt,
                                currencySymbol = currency,
                                uiState = uiState
                            )
                            if (saved.success) {
                                onFeedback("Receipt PDF সেভ হয়েছে: ${saved.displayLocation}")
                            } else {
                                onFeedback(saved.errorMessage ?: "Receipt PDF তৈরি বা সেভ করা যায়নি।")
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("print_receipt_pdf_btn")
                    )

                    Rsg3DButton(
                        text = "Share Receipt",
                        icon = Icons.Default.Share,
                        accentColor = RsgVioletGlow,
                        textColor = Color.White,
                        onClick = {
                            onUpdateReceiptDraft(liveReceipt)
                            PhoneDownloadManager.shareOfficialReceiptText(
                                context = context,
                                receipt = liveReceipt,
                                currencySymbol = currency
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("share_receipt_btn")
                    )
                }
            }
        }

        // 6. Receipt Form Editor (রিসিট কাস্টমাইজেশন ফর্ম — Restricted to the 3 Admins)
        item {
            if (canEdit) {
                Rsg3DCard(
                    glowColor = RsgCyanGlow,
                    cornerRadius = 20.dp,
                    depthHeight = 5.dp,
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showCustomizeForm = !showCustomizeForm }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Customize Receipt",
                                    tint = RsgCyanGlow
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Admin Receipt Form (রিসিট অ্যাড ও এডিট ফর্ম)",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = RsgTextPrimary
                                    )
                                    Text(
                                        text = "Authorized for Super Admin, Member Admin & Finance Admin",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = RsgGoldPrimary
                                    )
                                }
                            }
                            IconButton(onClick = { showCustomizeForm = !showCustomizeForm }) {
                                Icon(
                                    imageVector = if (showCustomizeForm) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = "Toggle Receipt Form",
                                    tint = RsgCyanGlow
                                )
                            }
                        }

                        AnimatedVisibility(visible = showCustomizeForm) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 14.dp)
                            ) {
                                // Receipt Flow Type Toggle: Deposit vs Expense
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Surface(
                                        color = if (isIncomeFlow) RsgEmeraldGlow else RsgSurfaceElevated,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                isIncomeFlow = true
                                                receiptCategory = "Group Fund Deposit (টাকা জমা)"
                                            }
                                    ) {
                                        Text(
                                            text = "Deposit Receipt (জমা রিসিট)",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = if (isIncomeFlow) {
                                                if (LocalRsgTheme.current.isLogoWallpaper) Color.White else Color.Black
                                            } else RsgTextSecondary,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(vertical = 10.dp)
                                        )
                                    }

                                    Surface(
                                        color = if (!isIncomeFlow) RsgRoseGlow else RsgSurfaceElevated,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                isIncomeFlow = false
                                                receiptCategory = "Expense Voucher (খরচ ভাউচার)"
                                            }
                                    ) {
                                        Text(
                                            text = "Expense Receipt (খরচ রিসিট)",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = if (!isIncomeFlow) Color.White else RsgTextSecondary,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(vertical = 10.dp)
                                        )
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedTextField(
                                        value = receiptNumber,
                                        onValueChange = { receiptNumber = it },
                                        label = { Text("Receipt No") },
                                        singleLine = true,
                                        colors = rsgTextFieldColors(),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = date,
                                        onValueChange = { date = it },
                                        label = { Text("Date") },
                                        singleLine = true,
                                        colors = rsgTextFieldColors(),
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                // Quick Member Selector for Recipient (Automatically fills Name, ID, Gmail & Mobile!)
                                Text(
                                    text = "Quick Select Member (Auto-fills Name, ID & Gmail):",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = RsgGoldPrimary
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                ) {
                                    uiState.members.forEach { m ->
                                        Surface(
                                            color = if (memberId == m.memberId) RsgGoldPrimary else RsgSurfaceElevated,
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier.clickable {
                                                recipientName = m.name
                                                memberId = m.memberId
                                                recipientEmail = m.email
                                                mobile = m.mobile
                                            }
                                        ) {
                                            Text(
                                                text = "${m.name} (${m.memberId})",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = if (memberId == m.memberId) {
                                                    if (LocalRsgTheme.current.isLogoWallpaper) Color.White else Color.Black
                                                } else RsgTextSecondary,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedTextField(
                                        value = recipientName,
                                        onValueChange = { recipientName = it },
                                        label = { Text("Member / Recipient Name") },
                                        singleLine = true,
                                        colors = rsgTextFieldColors(),
                                        modifier = Modifier
                                            .weight(0.6f)
                                            .testTag("receipt_recipient_input")
                                    )
                                    OutlinedTextField(
                                        value = memberId,
                                        onValueChange = { memberId = it },
                                        label = { Text("Member / Code") },
                                        singleLine = true,
                                        colors = rsgTextFieldColors(),
                                        modifier = Modifier.weight(0.4f)
                                    )
                                }

                                OutlinedTextField(
                                    value = recipientEmail,
                                    onValueChange = { recipientEmail = it },
                                    label = { Text("Member Gmail / Email (রিসিট ইমেইলে পাঠানোর ঠিকানা)") },
                                    placeholder = { Text("member@gmail.com") },
                                    singleLine = true,
                                    colors = rsgTextFieldColors(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("receipt_email_input")
                                )

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedTextField(
                                        value = amountText,
                                        onValueChange = { amountText = it },
                                        label = { Text("Amount ($currency)") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        colors = rsgTextFieldColors(),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("receipt_amount_input")
                                    )
                                    OutlinedTextField(
                                        value = mobile,
                                        onValueChange = { mobile = it },
                                        label = { Text("Mobile Number") },
                                        singleLine = true,
                                        colors = rsgTextFieldColors(),
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                // Payment Method Chips
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                ) {
                                    listOf(
                                        "Cash",
                                        "bKash",
                                        "Nagad",
                                        "Bank Transfer",
                                        "Cheque",
                                        "Treasury Transfer"
                                    ).forEach { method ->
                                        val selected = paymentMethod.equals(method, ignoreCase = true)
                                        Surface(
                                            color = if (selected) RsgEmeraldGlow else RsgSurfaceElevated,
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier.clickable { paymentMethod = method }
                                        ) {
                                            Text(
                                                text = method,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = if (selected) {
                                                    if (LocalRsgTheme.current.isLogoWallpaper) Color.White else Color.Black
                                                } else RsgTextSecondary,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = receiptCategory,
                                    onValueChange = { receiptCategory = it },
                                    label = { Text("Receipt Category") },
                                    singleLine = true,
                                    colors = rsgTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                OutlinedTextField(
                                    value = projectOrReference,
                                    onValueChange = { projectOrReference = it },
                                    label = { Text("Project / Reference Title") },
                                    singleLine = true,
                                    colors = rsgTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                OutlinedTextField(
                                    value = description,
                                    onValueChange = { description = it },
                                    label = { Text("Particulars / Detailed Description") },
                                    minLines = 2,
                                    maxLines = 3,
                                    colors = rsgTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedTextField(
                                        value = issuedBy,
                                        onValueChange = { issuedBy = it },
                                        label = { Text("Issued By (Admin)") },
                                        singleLine = true,
                                        colors = rsgTextFieldColors(),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = status,
                                        onValueChange = { status = it },
                                        label = { Text("Status Stamp") },
                                        singleLine = true,
                                        colors = rsgTextFieldColors(),
                                        modifier = Modifier.weight(0.6f)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Member View-Only Notice Banner on Receipt Screen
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
                                text = "Member View & Download Mode (মেম্বার ভিউ মোড)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = RsgGoldPrimary
                            )
                            Text(
                                text = "মেম্বাররা কে কত টাকা জমা দিল এবং কত টাকা খরচ হলো তার সকল রিসিট দেখতে ও পিডিএফ ডাউনলোড করতে পারবেন। শুধুমাত্র ৩ জন অ্যাডমিন (Super Admin, Member Admin, Finance Admin) রিসিট এডিট বা অ্যাড করতে পারবেন।",
                                style = MaterialTheme.typography.labelSmall,
                                color = RsgTextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun InvestmentScreenHeader(
    title: String,
    subtitle: String,
    actionContent: @Composable () -> Unit
) {
    Rsg3DCard(
        glowColor = RsgGoldPrimary,
        cornerRadius = 18.dp,
        depthHeight = 3.5.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = RsgTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = RsgTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            actionContent()
        }
    }
}



@Composable
private fun ReceiptPreviewRow(label: String, value: String) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = Color(0xFF64748B),
            modifier = Modifier.weight(0.38f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = Color(0xFF0F172A),
            modifier = Modifier.weight(0.62f)
        )
    }
}

@Composable
internal fun rsgTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = RsgGoldPrimary,
    unfocusedBorderColor = RsgBorderSubtle,
    focusedLabelColor = RsgGoldPrimary,
    unfocusedLabelColor = RsgTextSecondary,
    cursorColor = RsgGoldPrimary,
    focusedTextColor = RsgTextPrimary,
    unfocusedTextColor = RsgTextPrimary
)
