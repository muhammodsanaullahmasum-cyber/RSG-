package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.PhoneDownloadManager
import com.example.data.SecurityUtils
import com.example.ui.theme.RsgBorderSubtle
import com.example.ui.theme.RsgCyanGlow
import com.example.ui.theme.RsgEmeraldGlow
import com.example.ui.theme.RsgGoldPrimary
import com.example.ui.theme.RsgGoldSoft
import com.example.ui.theme.RsgSkyGlow
import com.example.ui.theme.RsgSurfaceCard
import com.example.ui.theme.RsgSurfaceElevated
import com.example.ui.theme.RsgTextMuted
import com.example.ui.theme.RsgTextPrimary
import com.example.ui.theme.RsgTextSecondary
import com.example.ui.theme.RsgVioletGlow
import com.example.viewmodel.RsgUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhoneDownloadCenterCard(
    uiState: RsgUiState,
    onFeedback: (String) -> Unit,
    onImportBackupJson: ((String) -> Unit)? = null,
    onSyncCloudNow: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showPhoneInstallGuide by remember { mutableStateOf(false) }

    val csvReportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            val csv = PhoneDownloadManager.buildFullFinancialReportCsv(uiState)
            val ok = PhoneDownloadManager.writeTextToUri(context, uri, csv)
            if (ok) {
                onFeedback("Financial Report CSV downloaded to your Android phone!")
            }
        }
    }

    val membersCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            val csv = PhoneDownloadManager.buildMembersAndFundCsv(uiState)
            val ok = PhoneDownloadManager.writeTextToUri(context, uri, csv)
            if (ok) {
                onFeedback("Members & Contributions CSV saved to your phone!")
            }
        }
    }

    val backupJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val json = PhoneDownloadManager.buildFullBackupJson(uiState)
            val ok = PhoneDownloadManager.writeTextToUri(context, uri, json)
            if (ok) {
                onFeedback("Full RSG System Backup (.json) downloaded to your phone!")
            }
        }
    }

    val restoreJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && onImportBackupJson != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull()
            if (!text.isNullOrBlank()) {
                onImportBackupJson(text)
            } else {
                onFeedback("Could not read backup file.")
            }
        }
    }

    Rsg3DCard(
        glowColor = RsgEmeraldGlow,
        cornerRadius = 22.dp,
        depthHeight = 4.dp,
        contentPadding = PaddingValues(16.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                            .background(RsgEmeraldGlow.copy(alpha = 0.2f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhoneAndroid,
                            contentDescription = "Android Phone Download System",
                            tint = RsgEmeraldGlow,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Android Phone Download & Sync Center",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = RsgTextPrimary
                        )
                        Text(
                            text = "Live Cloud Sync • Save PDF, Excel CSV, Backup & APK",
                            style = MaterialTheme.typography.labelSmall,
                            color = RsgEmeraldGlow
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                maxItemsInEachRow = 2,
                modifier = Modifier.fillMaxWidth()
            ) {
                Rsg3DButton(
                    text = "Save PDF Report",
                    icon = Icons.Default.PictureAsPdf,
                    accentColor = RsgGoldPrimary,
                    testTag = "download_pdf_report_button",
                    onClick = {
                        val res = PhoneDownloadManager.printOrSavePdfReport(context, uiState)
                        onFeedback(
                            if (res.success) "Saved ${res.fileName} to ${res.displayLocation}"
                            else res.errorMessage ?: "Could not export PDF report."
                        )
                    },
                    modifier = Modifier.weight(1f)
                )

                Rsg3DButton(
                    text = "Download CSV",
                    icon = Icons.Default.TableChart,
                    accentColor = RsgEmeraldGlow,
                    testTag = "download_csv_report_button",
                    onClick = {
                        csvReportLauncher.launch("RSG_Financial_Report_${SecurityUtils.currentDateString()}.csv")
                    },
                    modifier = Modifier.weight(1f)
                )

                Rsg3DButton(
                    text = "Members CSV",
                    icon = Icons.Default.Description,
                    accentColor = RsgCyanGlow,
                    testTag = "download_members_csv_button",
                    onClick = {
                        membersCsvLauncher.launch("RSG_Members_Contributions_${SecurityUtils.currentDateString()}.csv")
                    },
                    modifier = Modifier.weight(1f)
                )

                Rsg3DButton(
                    text = "Export Backup",
                    icon = Icons.Default.CloudDownload,
                    accentColor = RsgVioletGlow,
                    textColor = Color.White,
                    testTag = "download_system_backup_button",
                    onClick = {
                        backupJsonLauncher.launch("RSG_System_Backup_${SecurityUtils.currentDateString()}.json")
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            if (onImportBackupJson != null || onSyncCloudNow != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (onSyncCloudNow != null) {
                        Rsg3DButton(
                            text = if (uiState.isSyncingCloud) "Syncing..." else "Live Cloud Sync",
                            icon = Icons.Default.CloudSync,
                            accentColor = RsgCyanGlow,
                            testTag = "phone_center_cloud_sync_button",
                            onClick = onSyncCloudNow,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (onImportBackupJson != null) {
                        Rsg3DButton(
                            text = "Import Backup",
                            icon = Icons.Default.CloudUpload,
                            accentColor = RsgGoldPrimary,
                            testTag = "import_system_backup_button",
                            onClick = {
                                restoreJsonLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Rsg3DButton(
                    text = "Install APK on Android Phone Guide",
                    icon = Icons.Default.Download,
                    accentColor = RsgSkyGlow,
                    textColor = Color.White,
                    testTag = "open_apk_guide_button",
                    onClick = { showPhoneInstallGuide = true },
                    modifier = Modifier.weight(1.4f)
                )

                Rsg3DButton(
                    text = "Share",
                    icon = Icons.Default.Share,
                    accentColor = RsgGoldPrimary,
                    testTag = "share_report_button",
                    onClick = { PhoneDownloadManager.shareReportSummary(context, uiState) },
                    modifier = Modifier.weight(0.7f)
                )
            }
        }
    }

    if (showPhoneInstallGuide) {
        AndroidPhoneInstallGuideDialog(
            onDismiss = { showPhoneInstallGuide = false },
            onFeedback = onFeedback
        )
    }
}

@Composable
fun AndroidPhoneInstallGuideDialog(
    onDismiss: () -> Unit,
    onFeedback: (String) -> Unit = {}
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = RsgSurfaceCard,
        titleContentColor = RsgTextPrimary,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.PhoneAndroid,
                    contentDescription = "Android Phone",
                    tint = RsgGoldPrimary,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Download & Install on Android Phone",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                )
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Surface(
                    color = RsgSurfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, RsgGoldPrimary.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Text(
                            text = "1. Save or Share RSG-Business-Manager.apk",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = RsgGoldPrimary
                        )
                        Text(
                            text = "• Save this app's APK directly to your phone's Downloads folder or share it via WhatsApp / Telegram / Nearby Share with other members.\n" +
                                    "• Members log in directly using their RSG Member ID and Password (no Google Sign-Up required!).",
                            style = MaterialTheme.typography.bodySmall,
                            color = RsgTextSecondary
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Rsg3DButton(
                                text = "Save APK",
                                icon = Icons.Default.Download,
                                accentColor = RsgGoldPrimary,
                                testTag = "save_apk_downloads_button",
                                onClick = {
                                    val res = PhoneDownloadManager.exportApkToDownloads(context)
                                    onFeedback(
                                        if (res.success) "Saved ${res.fileName} to ${res.displayLocation}"
                                        else res.errorMessage ?: "Could not save APK file."
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                            Rsg3DButton(
                                text = "Share APK",
                                icon = Icons.Default.Share,
                                accentColor = RsgEmeraldGlow,
                                testTag = "share_apk_button",
                                onClick = {
                                    val ok = PhoneDownloadManager.shareAppApk(context)
                                    if (!ok) {
                                        onFeedback("Could not open APK share chooser.")
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Surface(
                    color = RsgSurfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, RsgCyanGlow.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Text(
                            text = "2. Shared Live Cloud Data Across All Phones",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = RsgCyanGlow
                        )
                        Text(
                            text = "• Inside Settings > Multi-Phone Cloud Sync, Super Admin can set a Shared Firebase RTDB Sync URL (no Google login needed on member phones) or optionally link Google Cloud Sync.\n" +
                                    "• Whenever an Admin updates members, permissions, funds, investments, cash, expenses, or notices, all phones automatically receive the update!",
                            style = MaterialTheme.typography.bodySmall,
                            color = RsgTextSecondary
                        )
                    }
                }

                HorizontalDivider(color = RsgBorderSubtle)

                Text(
                    text = "Default Role Login Accounts:",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = RsgGoldSoft
                )
                Text(
                    text = "• Super Admin (Tap Logo 5x): RSG-000 / super123\n" +
                            "• Member Admin: RSG-001 / admin123\n" +
                            "• Finance Admin: RSG-002 / finance123\n" +
                            "• Member: RSG-003 / member123",
                    style = MaterialTheme.typography.labelSmall,
                    color = RsgTextMuted
                )
            }
        },
        confirmButton = {
            Rsg3DButton(
                text = "Got It",
                accentColor = RsgGoldPrimary,
                onClick = onDismiss
            )
        }
    )
}
