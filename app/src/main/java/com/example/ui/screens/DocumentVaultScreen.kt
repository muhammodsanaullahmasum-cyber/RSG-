package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.GroupDocumentEntity
import com.example.data.PhoneDownloadManager
import com.example.data.SecurityUtils
import com.example.ui.components.Rsg3DButton
import com.example.ui.components.Rsg3DCard
import com.example.ui.theme.RsgBgDeep
import com.example.ui.theme.RsgBorderSubtle
import com.example.ui.theme.RsgCoralGlow
import com.example.ui.theme.RsgCyanGlow
import com.example.ui.theme.RsgEmeraldGlow
import com.example.ui.theme.RsgGoldPrimary
import com.example.ui.theme.RsgRoseGlow
import com.example.ui.theme.RsgSkyGlow
import com.example.ui.theme.RsgSurfaceCard
import com.example.ui.theme.RsgSurfaceElevated
import com.example.ui.theme.RsgTextMuted
import com.example.ui.theme.RsgTextPrimary
import com.example.ui.theme.RsgTextSecondary
import com.example.ui.theme.RsgVioletGlow
import com.example.viewmodel.RsgUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

val DocumentCategories = listOf(
    "Constitution & Policy",
    "Deed & Agreement",
    "Project Proposal",
    "Meeting Resolution",
    "Tax & Legal",
    "Financial Statement",
    "General Document"
)

private data class PickedPdfFileResult(
    val fileName: String,
    val fileSizeLabel: String,
    val localPath: String,
    val base64Content: String
)

private fun copyPickedPdfToAppStorage(context: Context, uri: Uri): PickedPdfFileResult? {
    return try {
        val resolver = context.contentResolver
        var displayName = "RSG_Document_${System.currentTimeMillis()}.pdf"
        var sizeBytes = 0L

        resolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (cursor.moveToFirst()) {
                if (nameIdx >= 0) {
                    val rawName = cursor.getString(nameIdx)
                    if (!rawName.isNullOrBlank()) displayName = rawName
                }
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                    sizeBytes = cursor.getLong(sizeIdx)
                }
            }
        }

        if (!displayName.endsWith(".pdf", ignoreCase = true)) {
            displayName = "$displayName.pdf"
        }

        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        if (sizeBytes <= 0L) sizeBytes = bytes.size.toLong()

        val docsDir = File(context.filesDir, "group_docs")
        if (!docsDir.exists()) docsDir.mkdirs()
        val safeName = "${System.currentTimeMillis()}_${displayName.replace("[^A-Za-z0-9_.-]".toRegex(), "_")}"
        val destFile = File(docsDir, safeName)
        FileOutputStream(destFile).use { it.write(bytes) }

        val kb = (sizeBytes / 1024L).coerceAtLeast(1L)
        val sizeLabel = if (kb >= 1024L) {
            "%.1f MB • Uploaded PDF".format(kb / 1024.0)
        } else {
            "$kb KB • Uploaded PDF"
        }

        // Encode Base64 for portable cloud sync when PDF file is <= 110 KB
        val b64 = if (bytes.size <= 112_640) {
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } else {
            ""
        }

        PickedPdfFileResult(
            fileName = displayName,
            fileSizeLabel = sizeLabel,
            localPath = destFile.absolutePath,
            base64Content = b64
        )
    } catch (_: Exception) {
        null
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DocumentVaultScreen(
    uiState: RsgUiState,
    suggestedDocumentCode: String,
    onAddDocument: (
        documentCode: String,
        title: String,
        category: String,
        fileName: String,
        fileSizeLabel: String,
        description: String,
        localPdfPath: String,
        pdfBase64: String,
        uploadDate: String,
        isImportant: Boolean
    ) -> Unit,
    onUpdateDocument: (
        existing: GroupDocumentEntity,
        documentCode: String,
        title: String,
        category: String,
        fileName: String,
        fileSizeLabel: String,
        description: String,
        localPdfPath: String,
        pdfBase64: String,
        uploadDate: String,
        isImportant: Boolean
    ) -> Unit,
    onDeleteDocument: (GroupDocumentEntity) -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val canManage = uiState.canManageDocuments // True for Super Admin, Member Admin & Finance Admin; False for Member

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategoryFilter by rememberSaveable { mutableStateOf("ALL") }

    // Form state (Strictly visible & usable by the 3 Admins)
    var showForm by rememberSaveable { mutableStateOf(false) }
    var editingDocument by remember { mutableStateOf<GroupDocumentEntity?>(null) }

    var docCodeInput by rememberSaveable { mutableStateOf(suggestedDocumentCode) }
    var titleInput by rememberSaveable { mutableStateOf("") }
    var categoryInput by rememberSaveable { mutableStateOf(DocumentCategories.first()) }
    var fileNameInput by rememberSaveable { mutableStateOf("") }
    var fileSizeLabelInput by rememberSaveable { mutableStateOf("Official A4 PDF") }
    var descriptionInput by rememberSaveable { mutableStateOf("") }
    var localPdfPathInput by rememberSaveable { mutableStateOf("") }
    var pdfBase64Input by rememberSaveable { mutableStateOf("") }
    var uploadDateInput by rememberSaveable { mutableStateOf(SecurityUtils.currentDateString()) }
    var isImportantInput by rememberSaveable { mutableStateOf(false) }

    // Viewing / Reading PDF in-app modal state
    var viewingDocument by remember { mutableStateOf<GroupDocumentEntity?>(null) }
    // Delete confirmation state
    var deletingDocument by remember { mutableStateOf<GroupDocumentEntity?>(null) }
    // Pending document for CreateDocument PDF download
    var pendingDownloadDoc by remember { mutableStateOf<GroupDocumentEntity?>(null) }

    fun resetFormForNew() {
        editingDocument = null
        docCodeInput = suggestedDocumentCode
        titleInput = ""
        categoryInput = DocumentCategories.first()
        fileNameInput = ""
        fileSizeLabelInput = "Official A4 PDF"
        descriptionInput = ""
        localPdfPathInput = ""
        pdfBase64Input = ""
        uploadDateInput = SecurityUtils.currentDateString()
        isImportantInput = false
    }

    fun loadDocumentForEdit(doc: GroupDocumentEntity) {
        editingDocument = doc
        docCodeInput = doc.documentCode
        titleInput = doc.title
        categoryInput = doc.category
        fileNameInput = doc.fileName
        fileSizeLabelInput = doc.fileSizeLabel
        descriptionInput = doc.description
        localPdfPathInput = doc.localPdfPath
        pdfBase64Input = doc.pdfBase64
        uploadDateInput = doc.uploadDate
        isImportantInput = doc.isImportant
        showForm = true
    }

    // Launcher to pick a real .pdf file from Android phone
    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val picked = copyPickedPdfToAppStorage(context, uri)
            if (picked != null) {
                fileNameInput = picked.fileName
                fileSizeLabelInput = picked.fileSizeLabel
                localPdfPathInput = picked.localPath
                pdfBase64Input = picked.base64Content
                if (titleInput.isBlank()) {
                    titleInput = picked.fileName
                        .removeSuffix(".pdf")
                        .removeSuffix(".PDF")
                        .replace("_", " ")
                        .replace("-", " ")
                }
                if (descriptionInput.isBlank()) {
                    descriptionInput = "Attached official PDF file (${picked.fileName}, ${picked.fileSizeLabel}) uploaded to Rising Star Group Document Vault."
                }
                onFeedback("PDF file '${picked.fileName}' attached successfully!")
            } else {
                onFeedback("Could not read the selected PDF file.")
            }
        }
    }

    // Launcher to download any Group Document as a .pdf file to Android phone
    val pdfDownloadLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val doc = pendingDownloadDoc
        if (uri != null && doc != null) {
            val bytes = PhoneDownloadManager.buildGroupDocumentPdfBytes(context, doc)
            val ok = PhoneDownloadManager.writeBytesToUri(context, uri, bytes)
            if (ok) {
                onFeedback("Downloaded '${doc.fileName}' to your phone!")
            } else {
                onFeedback("Failed to save PDF file.")
            }
        }
        pendingDownloadDoc = null
    }

    val filteredDocuments = remember(uiState.groupDocuments, searchQuery, selectedCategoryFilter) {
        uiState.groupDocuments.filter { doc ->
            val matchesCat = when (selectedCategoryFilter) {
                "ALL" -> true
                "IMPORTANT" -> doc.isImportant
                else -> doc.category.equals(selectedCategoryFilter, ignoreCase = true)
            }
            val matchesSearch = searchQuery.isBlank() ||
                    doc.title.contains(searchQuery, ignoreCase = true) ||
                    doc.documentCode.contains(searchQuery, ignoreCase = true) ||
                    doc.fileName.contains(searchQuery, ignoreCase = true) ||
                    doc.category.contains(searchQuery, ignoreCase = true) ||
                    doc.description.contains(searchQuery, ignoreCase = true) ||
                    doc.uploadedBy.contains(searchQuery, ignoreCase = true)
            matchesCat && matchesSearch
        }
    }

    val importantCount = remember(uiState.groupDocuments) {
        uiState.groupDocuments.count { it.isImportant }
    }
    val categoryCount = remember(uiState.groupDocuments) {
        uiState.groupDocuments.map { it.category }.distinct().size
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("document_vault_list")
    ) {
        // 1. Executive Document Vault Header & Summary Cards
        item {
            Rsg3DCard(
                glowColor = RsgSkyGlow,
                cornerRadius = 20.dp,
                depthHeight = 4.dp,
                contentPadding = PaddingValues(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(RsgSkyGlow.copy(alpha = 0.2f))
                                    .border(1.dp, RsgSkyGlow.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FolderSpecial,
                                    contentDescription = "Group Document Vault",
                                    tint = RsgSkyGlow,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "RSG DOCUMENT & PDF VAULT",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.6.sp
                                    ),
                                    color = RsgSkyGlow,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "গ্রুপ ডকুমেন্ট ও PDF সংরক্ষণাগার",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = RsgTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (canManage) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Rsg3DButton(
                                text = if (showForm && editingDocument == null) "Close" else "+ Add PDF",
                                icon = if (showForm && editingDocument == null) Icons.Default.Close else Icons.Default.Add,
                                accentColor = RsgSkyGlow,
                                textColor = Color.White,
                                testTag = "toggle_document_form_button",
                                onClick = {
                                    if (showForm && editingDocument == null) {
                                        showForm = false
                                    } else {
                                        resetFormForNew()
                                        showForm = true
                                    }
                                }
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Rsg3DCard(
                            glowColor = RsgSkyGlow,
                            cornerRadius = 16.dp,
                            depthHeight = 3.dp,
                            contentPadding = PaddingValues(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.PictureAsPdf,
                                    contentDescription = "Total PDF Docs",
                                    tint = RsgSkyGlow,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Total PDF Docs",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = RsgTextSecondary
                                    )
                                    Text(
                                        text = "${uiState.groupDocuments.size} Files",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = RsgTextPrimary
                                    )
                                }
                            }
                        }

                        Rsg3DCard(
                            glowColor = RsgGoldPrimary,
                            cornerRadius = 16.dp,
                            depthHeight = 3.dp,
                            contentPadding = PaddingValues(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = "Important Docs",
                                    tint = RsgGoldPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Important ★",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = RsgTextSecondary
                                    )
                                    Text(
                                        text = "$importantCount Pinned ($categoryCount Cats)",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = RsgGoldPrimary
                                    )
                                }
                            }
                        }
                    }

                    // Role-based Access Status Banner (3 Admins Edit/Add/Delete vs Member View-Only)
                    Surface(
                        color = if (canManage) RsgEmeraldGlow.copy(alpha = 0.14f) else RsgVioletGlow.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (canManage) RsgEmeraldGlow.copy(alpha = 0.45f) else RsgVioletGlow.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = if (canManage) Icons.Default.VerifiedUser else Icons.Default.Lock,
                                contentDescription = "Permission Status",
                                tint = if (canManage) RsgEmeraldGlow else RsgVioletGlow,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (canManage) {
                                    "৩ এডমিন কন্ট্রোল (Super Admin • Member Admin • Finance Admin): আপনি নতুন ডকুমেন্ট ও PDF ফাইল অ্যাড, এডিট এবং ডিলিট করতে পারবেন।"
                                } else {
                                    "মেম্বার ভিউ মোড (View & Download Only): মেম্বাররা শুধু ডকুমেন্ট ও PDF ফাইল দেখতে এবং ডাউনলোড করতে পারবেন। ৩ জন এডমিন এটি অ্যাড, এডিট ও ডিলিট করতে পারবেন।"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (canManage) RsgEmeraldGlow else RsgTextPrimary
                            )
                        }
                    }
                }
            }
        }

        // 2. Collapsible Add / Edit Document & PDF Upload Form (Strictly for the 3 Admins)
        if (canManage && showForm) {
            item {
                Rsg3DCard(
                    glowColor = if (editingDocument == null) RsgSkyGlow else RsgGoldPrimary,
                    cornerRadius = 20.dp,
                    depthHeight = 4.dp,
                    contentPadding = PaddingValues(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("document_entry_form_card")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (editingDocument == null) {
                                        "ADD NEW GROUP DOCUMENT / UPLOAD PDF"
                                    } else {
                                        "EDIT GROUP DOCUMENT (${editingDocument?.documentCode})"
                                    },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = if (editingDocument == null) RsgSkyGlow else RsgGoldPrimary
                                )
                                Text(
                                    text = "ফোন থেকে সরাসরি PDF ফাইল আপলোড করুন অথবা ডকুমেন্টের তথ্য লিখে সেভ করুন",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RsgTextSecondary
                                )
                            }

                            IconButton(
                                onClick = {
                                    showForm = false
                                    editingDocument = null
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close Form",
                                    tint = RsgTextSecondary
                                )
                            }
                        }

                        // PDF File Upload Box
                        Surface(
                            color = RsgSurfaceElevated.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.2.dp,
                                if (localPdfPathInput.isNotBlank() || pdfBase64Input.isNotBlank()) RsgEmeraldGlow else RsgSkyGlow.copy(alpha = 0.6f)
                            ),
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
                                    Icon(
                                        imageVector = if (localPdfPathInput.isNotBlank() || pdfBase64Input.isNotBlank()) {
                                            Icons.Default.CheckCircle
                                        } else {
                                            Icons.Default.UploadFile
                                        },
                                        contentDescription = "Attach PDF",
                                        tint = if (localPdfPathInput.isNotBlank() || pdfBase64Input.isNotBlank()) RsgEmeraldGlow else RsgSkyGlow,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (fileNameInput.isNotBlank()) {
                                                "Selected PDF: $fileNameInput"
                                            } else {
                                                "Attach PDF File from Android Phone"
                                            },
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                            color = RsgTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (localPdfPathInput.isNotBlank() || pdfBase64Input.isNotBlank()) {
                                                "$fileSizeLabelInput • Ready to Save"
                                            } else {
                                                "ফোন থেকে .pdf ফাইল সিলেক্ট করুন"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = RsgTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Rsg3DButton(
                                    text = "Choose PDF",
                                    icon = Icons.Default.PictureAsPdf,
                                    accentColor = RsgSkyGlow,
                                    textColor = Color.White,
                                    testTag = "pick_pdf_file_button",
                                    onClick = {
                                        pdfPickerLauncher.launch(arrayOf("application/pdf"))
                                    }
                                )
                            }
                        }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = docCodeInput,
                                    onValueChange = { docCodeInput = it },
                                    label = { Text("Doc Code") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(0.9f)
                                        .testTag("doc_code_input")
                                )
                                OutlinedTextField(
                                    value = uploadDateInput,
                                    onValueChange = { uploadDateInput = it },
                                    label = { Text("Date (YYYY-MM-DD)") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1.1f)
                                        .testTag("doc_date_input")
                                )
                            }

                            OutlinedTextField(
                                value = titleInput,
                                onValueChange = {
                                    titleInput = it
                                    if (fileNameInput.isBlank() && it.isNotBlank()) {
                                        fileNameInput = "${it.trim().replace("[^A-Za-z0-9_-]".toRegex(), "_").take(26)}.pdf"
                                    }
                                },
                                label = { Text("Document Title / ডকুমেন্টের নাম *") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("doc_title_input")
                            )

                            Text(
                                text = "Select Document Category (ডকুমেন্টের ধরন):",
                                style = MaterialTheme.typography.labelMedium,
                                color = RsgTextSecondary
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                DocumentCategories.forEach { cat ->
                                    FilterChip(
                                        selected = categoryInput == cat,
                                        onClick = { categoryInput = cat },
                                        label = { Text(cat) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = RsgSkyGlow.copy(alpha = 0.25f),
                                            selectedLabelColor = RsgSkyGlow
                                        )
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = fileNameInput,
                                onValueChange = { fileNameInput = it },
                                label = { Text("PDF File Name (e.g. RSG_Agreement_2026.pdf)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("doc_filename_input")
                            )

                            OutlinedTextField(
                                value = descriptionInput,
                                onValueChange = { descriptionInput = it },
                                label = { Text("Document Details / Clauses / Summary (বিস্তারিত বিবরণ ও শর্তাবলী) *") },
                                minLines = 3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("doc_description_input")
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { isImportantInput = !isImportantInput }
                                    .padding(vertical = 4.dp)
                            ) {
                                Checkbox(
                                    checked = isImportantInput,
                                    onCheckedChange = { isImportantInput = it },
                                    colors = CheckboxDefaults.colors(checkedColor = RsgGoldPrimary)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "★ Mark as Important / Pinned Group Document (গুরুত্বপূর্ণ ডকুমেন্ট)",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                    color = RsgGoldPrimary
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Rsg3DButton(
                                    text = if (editingDocument == null) "Save Document & PDF" else "Update Document & PDF",
                                    icon = Icons.Default.CheckCircle,
                                    accentColor = if (editingDocument == null) RsgEmeraldGlow else RsgGoldPrimary,
                                    testTag = "save_document_button",
                                    enabled = titleInput.isNotBlank(),
                                    onClick = {
                                        val currentEditing = editingDocument
                                        if (currentEditing == null) {
                                            onAddDocument(
                                                docCodeInput,
                                                titleInput,
                                                categoryInput,
                                                fileNameInput,
                                                fileSizeLabelInput,
                                                descriptionInput,
                                                localPdfPathInput,
                                                pdfBase64Input,
                                                uploadDateInput,
                                                isImportantInput
                                            )
                                        } else {
                                            onUpdateDocument(
                                                currentEditing,
                                                docCodeInput,
                                                titleInput,
                                                categoryInput,
                                                fileNameInput,
                                                fileSizeLabelInput,
                                                descriptionInput,
                                                localPdfPathInput,
                                                pdfBase64Input,
                                                uploadDateInput,
                                                isImportantInput
                                            )
                                        }
                                        resetFormForNew()
                                        showForm = false
                                    },
                                    modifier = Modifier.weight(1.4f)
                                )

                                Rsg3DButton(
                                    text = "Cancel",
                                    icon = Icons.Default.Close,
                                    accentColor = RsgRoseGlow,
                                    textColor = Color.White,
                                    testTag = "cancel_document_form_button",
                                    onClick = {
                                        resetFormForNew()
                                        showForm = false
                                    },
                                    modifier = Modifier.weight(0.8f)
                                )
                            }
                        }
                    }
                }
            }

        // 3. Search Bar & Category Filter Chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search documents by title, code, PDF filename, category...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search Documents",
                            tint = RsgSkyGlow
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RsgSkyGlow,
                        unfocusedBorderColor = RsgBorderSubtle,
                        focusedContainerColor = RsgSurfaceElevated.copy(alpha = 0.6f),
                        unfocusedContainerColor = RsgSurfaceElevated.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("document_search_input")
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(
                        selected = selectedCategoryFilter == "ALL",
                        onClick = { selectedCategoryFilter = "ALL" },
                        label = { Text("All Docs (${uiState.groupDocuments.size})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = RsgSkyGlow.copy(alpha = 0.25f),
                            selectedLabelColor = RsgSkyGlow
                        )
                    )
                    FilterChip(
                        selected = selectedCategoryFilter == "IMPORTANT",
                        onClick = { selectedCategoryFilter = "IMPORTANT" },
                        label = { Text("★ Important ($importantCount)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = RsgGoldPrimary.copy(alpha = 0.25f),
                            selectedLabelColor = RsgGoldPrimary
                        )
                    )
                    DocumentCategories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategoryFilter == cat,
                            onClick = { selectedCategoryFilter = cat },
                            label = { Text(cat) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RsgSkyGlow.copy(alpha = 0.25f),
                                selectedLabelColor = RsgSkyGlow
                            )
                        )
                    }
                }
            }
        }

        // 4. Document Vault Cards
        if (filteredDocuments.isEmpty()) {
            item {
                Rsg3DCard(
                    glowColor = RsgSkyGlow,
                    cornerRadius = 18.dp,
                    depthHeight = 3.dp,
                    contentPadding = PaddingValues(24.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = "No Documents",
                            tint = RsgSkyGlow,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No matching group documents found",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = RsgTextPrimary
                        )
                        Text(
                            text = if (canManage) {
                                "Tap '+ Add PDF / Doc' above to upload a PDF file or add a new group document."
                            } else {
                                "Group documents uploaded by Admins will appear here."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = RsgTextSecondary
                        )
                    }
                }
            }
        } else {
            items(filteredDocuments, key = { it.id }) { doc ->
                val accent = if (doc.isImportant) RsgGoldPrimary else RsgSkyGlow
                Rsg3DCard(
                    glowColor = accent,
                    cornerRadius = 18.dp,
                    depthHeight = 3.5.dp,
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("document_card_${doc.documentCode}")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        // Top Row: PDF Icon + Code & Category Badges + Admin Edit/Delete Controls
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(13.dp))
                                        .background(RsgRoseGlow.copy(alpha = 0.18f))
                                        .border(1.dp, RsgRoseGlow.copy(alpha = 0.5f), RoundedCornerShape(13.dp))
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PictureAsPdf,
                                        contentDescription = "PDF Document",
                                        tint = RsgRoseGlow,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            color = RsgSkyGlow.copy(alpha = 0.18f),
                                            shape = RoundedCornerShape(6.dp),
                                            border = BorderStroke(1.dp, RsgSkyGlow.copy(alpha = 0.5f))
                                        ) {
                                            Text(
                                                text = doc.documentCode,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                                color = RsgSkyGlow,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }

                                        Surface(
                                            color = RsgSurfaceElevated,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = doc.category,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = RsgCyanGlow,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }

                                        if (doc.isImportant) {
                                            Surface(
                                                color = RsgGoldPrimary.copy(alpha = 0.2f),
                                                shape = RoundedCornerShape(6.dp),
                                                border = BorderStroke(1.dp, RsgGoldPrimary)
                                            ) {
                                                Text(
                                                    text = "★ IMPORTANT",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                                    color = RsgGoldPrimary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))

                                    Text(
                                        text = doc.title,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = RsgTextPrimary
                                    )
                                }
                            }

                            // Strictly 3 Admins can Edit & Delete; Members cannot see or trigger these
                            if (canManage) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { loadDocumentForEdit(doc) },
                                        modifier = Modifier
                                            .size(36.dp)
                                            .testTag("edit_document_${doc.documentCode}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Edit Document",
                                            tint = RsgGoldPrimary,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { deletingDocument = doc },
                                        modifier = Modifier
                                            .size(36.dp)
                                            .testTag("delete_document_${doc.documentCode}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Delete Document",
                                            tint = RsgRoseGlow,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // File Name & Size Strip
                        Surface(
                            color = RsgSurfaceElevated.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, RsgBorderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Description,
                                        contentDescription = "File Name",
                                        tint = RsgSkyGlow,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = doc.fileName,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = RsgTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = doc.fileSizeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RsgEmeraldGlow
                                )
                            }
                        }

                        // Document Description / Clauses
                        Text(
                            text = doc.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = RsgTextSecondary,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )

                        // Upload Date & Author Metadata
                        Text(
                            text = "Uploaded: ${doc.uploadDate} • Added by ${doc.uploadedBy}",
                            style = MaterialTheme.typography.labelSmall,
                            color = RsgTextMuted
                        )

                        HorizontalDivider(color = RsgBorderSubtle.copy(alpha = 0.6f))

                        // Action Buttons (Available to ALL Members & Admins: View PDF, Download PDF, Share PDF)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Rsg3DButton(
                                text = "View PDF",
                                icon = Icons.Default.Visibility,
                                accentColor = RsgSkyGlow,
                                textColor = Color.White,
                                testTag = "view_pdf_${doc.documentCode}",
                                onClick = { viewingDocument = doc },
                                modifier = Modifier.weight(1.1f)
                            )

                            Rsg3DButton(
                                text = "Download PDF",
                                icon = Icons.Default.Download,
                                accentColor = RsgEmeraldGlow,
                                testTag = "download_pdf_${doc.documentCode}",
                                onClick = {
                                    pendingDownloadDoc = doc
                                    val cleanName = doc.fileName.let {
                                        if (it.endsWith(".pdf", ignoreCase = true)) it else "$it.pdf"
                                    }
                                    pdfDownloadLauncher.launch(cleanName)
                                },
                                modifier = Modifier.weight(1.2f)
                            )

                            IconButton(
                                onClick = {
                                    PhoneDownloadManager.openOrShareGroupDocumentPdf(context, doc)
                                },
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(RsgSurfaceElevated)
                                    .border(1.dp, RsgGoldPrimary.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = "Share PDF",
                                    tint = RsgGoldPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    // 5. In-App Live PDF Page Preview & Document Reader Dialog (For both Members & Admins)
    val activeViewDoc = viewingDocument
    if (activeViewDoc != null) {
        GroupDocumentPdfViewerDialog(
            doc = activeViewDoc,
            canEdit = canManage,
            onDismiss = { viewingDocument = null },
            onDownloadPdf = {
                pendingDownloadDoc = activeViewDoc
                val cleanName = activeViewDoc.fileName.let {
                    if (it.endsWith(".pdf", ignoreCase = true)) it else "$it.pdf"
                }
                pdfDownloadLauncher.launch(cleanName)
            },
            onSharePdf = {
                PhoneDownloadManager.openOrShareGroupDocumentPdf(context, activeViewDoc)
            },
            onEditDoc = {
                viewingDocument = null
                loadDocumentForEdit(activeViewDoc)
            }
        )
    }

    // 6. Delete Confirmation Dialog (Strictly for the 3 Admins)
    val docToDelete = deletingDocument
    if (docToDelete != null && canManage) {
        AlertDialog(
            onDismissRequest = { deletingDocument = null },
            containerColor = RsgSurfaceCard,
            titleContentColor = RsgTextPrimary,
            title = {
                Text(
                    text = "Delete Group Document?",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to delete '${docToDelete.title}' (${docToDelete.fileName}) from the Group Document Vault? This will update across all synced devices.",
                    style = MaterialTheme.typography.bodySmall,
                    color = RsgTextSecondary
                )
            },
            confirmButton = {
                Rsg3DButton(
                    text = "Delete Document",
                    icon = Icons.Default.Delete,
                    accentColor = RsgRoseGlow,
                    textColor = Color.White,
                    testTag = "confirm_delete_document_button",
                    onClick = {
                        onDeleteDocument(docToDelete)
                        deletingDocument = null
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { deletingDocument = null }) {
                    Text("Cancel", color = RsgTextSecondary)
                }
            }
        )
    }
}

@Composable
private fun GroupDocumentPdfViewerDialog(
    doc: GroupDocumentEntity,
    canEdit: Boolean,
    onDismiss: () -> Unit,
    onDownloadPdf: () -> Unit,
    onSharePdf: () -> Unit,
    onEditDoc: () -> Unit
) {
    val context = LocalContext.current
    var renderedPages by remember(doc.id, doc.timestamp) { mutableStateOf<List<Bitmap>>(emptyList()) }
    var selectedPageIndex by remember { mutableIntStateOf(0) }
    var isRendering by remember { mutableStateOf(true) }

    LaunchedEffect(doc.id, doc.timestamp, doc.localPdfPath, doc.pdfBase64, doc.description) {
        isRendering = true
        val pages = withContext(Dispatchers.IO) {
            runCatching {
                val pdfBytes = PhoneDownloadManager.buildGroupDocumentPdfBytes(context, doc)
                val tempFile = File(context.cacheDir, "preview_${doc.id}.pdf")
                FileOutputStream(tempFile).use { it.write(pdfBytes) }

                val pfd = ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = PdfRenderer(pfd)
                val bitmaps = mutableListOf<Bitmap>()
                val count = renderer.pageCount.coerceAtMost(5)
                for (i in 0 until count) {
                    val page = renderer.openPage(i)
                    val bmp = Bitmap.createBitmap(
                        (page.width * 1.6f).toInt().coerceAtLeast(595),
                        (page.height * 1.6f).toInt().coerceAtLeast(842),
                        Bitmap.Config.ARGB_8888
                    )
                    bmp.eraseColor(android.graphics.Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    page.close()
                    bitmaps.add(bmp)
                }
                renderer.close()
                pfd.close()
                bitmaps
            }.getOrDefault(emptyList())
        }
        renderedPages = pages
        selectedPageIndex = 0
        isRendering = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = RsgBgDeep,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.5.dp, RsgSkyGlow.copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 18.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                // Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(RsgRoseGlow.copy(alpha = 0.2f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.PictureAsPdf,
                                contentDescription = "PDF Reader",
                                tint = RsgRoseGlow,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "${doc.documentCode} • ${doc.title}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = RsgTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${doc.fileName} (${doc.fileSizeLabel})",
                                style = MaterialTheme.typography.labelSmall,
                                color = RsgSkyGlow
                            )
                        }
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close PDF Reader",
                            tint = RsgTextPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Scrollable PDF Page Preview + Full Text Clauses
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    // Rendered PDF Page Preview
                    if (isRendering) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(360.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(RsgSurfaceCard)
                        ) {
                            Text(
                                text = "Rendering Official PDF Page Preview...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = RsgSkyGlow
                            )
                        }
                    } else if (renderedPages.isNotEmpty()) {
                        val currentBmp = renderedPages.getOrNull(selectedPageIndex) ?: renderedPages.first()
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(2.dp, RsgGoldPrimary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Image(
                                bitmap = currentBmp.asImageBitmap(),
                                contentDescription = "Rendered PDF Page ${selectedPageIndex + 1}",
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(4.dp)
                            )
                        }

                        if (renderedPages.size > 1) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                renderedPages.indices.forEach { idx ->
                                    FilterChip(
                                        selected = selectedPageIndex == idx,
                                        onClick = { selectedPageIndex = idx },
                                        label = { Text("Page ${idx + 1}") },
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Structured Document Clauses & Metadata Card
                    Rsg3DCard(
                        glowColor = RsgSkyGlow,
                        cornerRadius = 16.dp,
                        depthHeight = 3.dp,
                        contentPadding = PaddingValues(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "DOCUMENT SUMMARY & CLAUSES",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = RsgGoldPrimary
                            )
                            Text(
                                text = doc.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = RsgTextPrimary
                            )
                            HorizontalDivider(
                                color = RsgBorderSubtle,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                            Text(
                                text = "Category: ${doc.category} • Uploaded: ${doc.uploadDate} • By: ${doc.uploadedBy}",
                                style = MaterialTheme.typography.labelSmall,
                                color = RsgTextSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Bottom Action Bar
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Rsg3DButton(
                        text = "Download PDF",
                        icon = Icons.Default.Download,
                        accentColor = RsgEmeraldGlow,
                        testTag = "modal_download_pdf_button",
                        onClick = onDownloadPdf,
                        modifier = Modifier.weight(1.2f)
                    )

                    Rsg3DButton(
                        text = "Share / Open",
                        icon = Icons.Default.Share,
                        accentColor = RsgSkyGlow,
                        textColor = Color.White,
                        testTag = "modal_share_pdf_button",
                        onClick = onSharePdf,
                        modifier = Modifier.weight(1f)
                    )

                    if (canEdit) {
                        Rsg3DButton(
                            text = "Edit",
                            icon = Icons.Default.Edit,
                            accentColor = RsgGoldPrimary,
                            testTag = "modal_edit_doc_button",
                            onClick = onEditDoc,
                            modifier = Modifier.weight(0.8f)
                        )
                    }
                }
            }
        }
    }
}
