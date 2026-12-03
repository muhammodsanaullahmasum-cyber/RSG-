package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AppModule
import com.example.data.FirestoreCommunicationRepository
import com.example.data.FirestoreSyncRepository
import com.example.data.PhoneDownloadManager
import com.example.ui.screens.ActiveCallScreen
import com.example.ui.screens.AppEntryLockScreen
import com.example.ui.screens.CashManagementScreen
import com.example.ui.screens.CommunicationHubScreen
import com.example.ui.screens.DocumentVaultScreen
import com.example.ui.screens.ExpenseManagementScreen
import com.example.ui.screens.FundManagementScreen
import com.example.ui.screens.GoogleAuthGateScreen
import com.example.ui.screens.GroupVideoMeetingRoomScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.IncomingCallOverlayDialog
import com.example.ui.screens.InvestmentListScreen
import com.example.ui.screens.LivestockHubScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MemberManagementScreen
import com.example.ui.screens.NavigationScaffold
import com.example.ui.screens.NoticeScreen
import com.example.ui.screens.OfficialReceiptScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ProfitDistributionHubScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SecurityScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TransactionManagementScreen
import com.example.ui.screens.authStateFlow
import com.example.ui.screens.onGoogleSignInClicked
import com.example.ui.screens.signOutGoogleAccount
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.RsgBgDeep
import com.example.viewmodel.RsgViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : FragmentActivity() {
    private var suppressNextBackgroundLock = false
    private var rsgViewModel: RsgViewModel? = null

    override fun startActivity(intent: Intent?, options: Bundle?) {
        suppressNextBackgroundLock = true
        super.startActivity(intent, options)
    }

    @Suppress("DEPRECATION")
    override fun startActivityForResult(intent: Intent, requestCode: Int, options: Bundle?) {
        suppressNextBackgroundLock = true
        super.startActivityForResult(intent, requestCode, options)
    }

    override fun onStart() {
        super.onStart()
        suppressNextBackgroundLock = false
        rsgViewModel?.setAppForegroundState(true)
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            rsgViewModel?.setAppForegroundState(false)
            if (!suppressNextBackgroundLock) {
                rsgViewModel?.lockAppEntryIfConfigured()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        rsgViewModel?.handleCommunicationIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val firebaseUser by Firebase.auth.authStateFlow()
                .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

            val viewModel: RsgViewModel = viewModel(
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val firestore = runCatching {
                            val databaseId = app.getString(R.string.firestore_database_id)
                            FirebaseFirestore.getInstance(databaseId)
                        }.getOrNull()
                        RsgViewModel(
                            application = app,
                            firestoreSync = firestore?.let { FirestoreSyncRepository(it) },
                            commFirestore = firestore?.let { FirestoreCommunicationRepository(it) }
                        )
                    }
                }
            )
            rsgViewModel = viewModel

            LaunchedEffect(Unit) {
                viewModel.handleCommunicationIntent(intent)
            }

            LaunchedEffect(firebaseUser?.uid) {
                viewModel.onGoogleAuthSessionChanged(firebaseUser != null)
            }

            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val credentialManager = remember(context) { CredentialManager.create(context) }

            MyApplicationTheme(theme = uiState.selectedTheme) {
                Surface(
                    color = RsgBgDeep,
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (firebaseUser == null) {
                        GoogleAuthGateScreen(
                            onAuthSuccess = {
                                viewModel.onGoogleAuthSessionChanged(true, notifyOnConnect = true)
                            }
                        )
                    } else {
                        RsgBusinessManagerApp(
                            viewModel = viewModel,
                            isGoogleSignedIn = true,
                            onConnectGoogleCloud = {
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        viewModel.onGoogleAuthSessionChanged(true, notifyOnConnect = true)
                                    },
                                    onAuthError = { err ->
                                        viewModel.showFeedback("Google Cloud Sync সংযোগ ব্যর্থ: $err", isError = true)
                                    },
                                    scope = scope,
                                    onAuthCancelled = {
                                        viewModel.showFeedback("Google Cloud Sync বাতিল করা হয়েছে।", isError = false)
                                    }
                                )
                            },
                            onSignOutGoogle = {
                                signOutGoogleAccount(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onBeforeSignOut = { viewModel.prepareForGoogleSignOut() }
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RsgBusinessManagerApp(
    viewModel: RsgViewModel = viewModel(),
    isGoogleSignedIn: Boolean = false,
    onConnectGoogleCloud: () -> Unit = {},
    onSignOutGoogle: () -> Unit = {}
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(uiState.pendingAutoEmailReceipt) {
        val pendingReceipt = uiState.pendingAutoEmailReceipt
        if (pendingReceipt != null) {
            PhoneDownloadManager.sendReceiptToMemberEmail(
                context = context,
                receipt = pendingReceipt,
                currencySymbol = uiState.settings.currencySymbol,
                uiState = uiState
            )
            viewModel.clearPendingAutoEmailReceipt()
        }
    }

    if (uiState.currentUser == null) {
        LoginScreen(
            uiState = uiState,
            onLogin = { id, pwd -> viewModel.login(id, pwd) },
            onUnlockSuperAdmin = { viewModel.unlockSuperAdminVault() },
            onResetLockout = { viewModel.resetLoginLockout() },
            onDismissFeedback = { viewModel.clearFeedback() },
            onSyncCloudNow = { viewModel.syncCloudNow(forcePull = true) },
            onSelectTheme = { viewModel.selectTheme(it) },
            onFeedback = { viewModel.showFeedback(it) },
            isGoogleSignedIn = isGoogleSignedIn,
            onConnectGoogleCloud = onConnectGoogleCloud
        )
    } else if (uiState.requiresAppEntryUnlock) {
        AppEntryLockScreen(
            uiState = uiState,
            onUnlock = { viewModel.unlockAppEntry(it) },
            onUnlockWithFingerprint = { viewModel.unlockAppEntryWithFingerprint() },
            onFingerprintError = { viewModel.setAppEntryError(it) },
            onSwitchAccount = { viewModel.logout() }
        )
    } else {
        Box(modifier = Modifier.fillMaxSize()) {
            NavigationScaffold(
                uiState = uiState,
                onSelectModule = { module -> viewModel.navigateTo(module) },
                onLogout = { viewModel.logout() },
                onDismissFeedback = { viewModel.clearFeedback() },
                onSyncCloudNow = { viewModel.syncCloudNow(forcePull = true) },
                onSelectTheme = { viewModel.selectTheme(it) },
                isGoogleSignedIn = isGoogleSignedIn,
                onConnectGoogleCloud = onConnectGoogleCloud
            ) {
                Crossfade(
                    targetState = uiState.currentModule,
                    animationSpec = tween(durationMillis = 240),
                    label = "module_transition"
                ) { module ->
                when (module) {
                    AppModule.HOME -> HomeDashboardScreen(
                        uiState = uiState,
                        onNavigate = { viewModel.navigateTo(it) },
                        onToggleMarquee = { viewModel.toggleNoticeMarquee(it) },
                        onFeedback = { viewModel.showFeedback(it) },
                        onSyncCloudNow = { viewModel.syncCloudNow(forcePull = true) },
                        onImportBackupJson = { viewModel.importBackupJson(it) },
                        isGoogleSignedIn = isGoogleSignedIn,
                        onConnectGoogleCloud = onConnectGoogleCloud
                    )

                    AppModule.GROUP -> MemberManagementScreen(
                        uiState = uiState,
                        onAddMember = { memberId, name, username, mobile, email, role, status, pwd, hex, photo, customMods, ovMem, ovFin, ovNot ->
                            viewModel.addMember(
                                memberId = memberId,
                                username = username,
                                name = name,
                                mobile = mobile,
                                email = email,
                                role = role,
                                status = status,
                                plainPassword = pwd,
                                avatarColorHex = hex,
                                photoPath = photo,
                                customModulesCsv = customMods,
                                canManageMembersOverride = ovMem,
                                canManageFinanceOverride = ovFin,
                                canManageNoticesOverride = ovNot
                            )
                        },
                        onUpdateMember = { existing, name, username, mobile, email, role, status, pwd, hex, photo, customMods, ovMem, ovFin, ovNot ->
                            viewModel.updateMember(
                                existing = existing,
                                name = name,
                                username = username,
                                mobile = mobile,
                                email = email,
                                role = role,
                                status = status,
                                newPlainPassword = pwd,
                                avatarColorHex = hex,
                                photoPath = photo,
                                customModulesCsv = customMods,
                                canManageMembersOverride = ovMem,
                                canManageFinanceOverride = ovFin,
                                canManageNoticesOverride = ovNot
                            )
                        },
                        onToggleStatus = { viewModel.toggleMemberStatus(it) },
                        onDeleteMember = { viewModel.deleteMember(it) }
                    )

                    AppModule.FUND -> FundManagementScreen(
                        uiState = uiState,
                        onAddContribution = { member, amt, date, desc ->
                            viewModel.addFundContribution(member, amt, date, desc)
                        },
                        onUpdateContribution = { existing, member, amt, date, desc ->
                            viewModel.updateFundContribution(existing, member, amt, date, desc)
                        },
                        onDeleteContribution = { viewModel.deleteFundContribution(it) },
                        onOpenReceiptForContribution = { viewModel.openReceiptForFund(it) },
                        onFeedback = { viewModel.showFeedback(it) }
                    )

                    AppModule.INVESTMENT -> InvestmentListScreen(
                        uiState = uiState,
                        suggestedProjectCode = viewModel.generateNextInvestmentCode(),
                        onAddInvestment = { code, title, cat, amt, roi, retAmt, start, mat, mgr, st, desc ->
                            viewModel.addInvestment(
                                projectCode = code,
                                title = title,
                                category = cat,
                                investedAmount = amt,
                                expectedReturnRate = roi,
                                returnedAmount = retAmt,
                                startDate = start,
                                maturityDate = mat,
                                managedBy = mgr,
                                status = st,
                                description = desc
                            )
                        },
                        onUpdateInvestment = { existing, code, title, cat, amt, roi, retAmt, start, mat, mgr, st, desc ->
                            viewModel.updateInvestment(
                                existing = existing,
                                projectCode = code,
                                title = title,
                                category = cat,
                                investedAmount = amt,
                                expectedReturnRate = roi,
                                returnedAmount = retAmt,
                                startDate = start,
                                maturityDate = mat,
                                managedBy = mgr,
                                status = st,
                                description = desc
                            )
                        },
                        onRecordProfitLoss = { inv, isProfit, amt, date, note ->
                            viewModel.recordInvestmentProfitLoss(
                                investment = inv,
                                isProfit = isProfit,
                                amount = amt,
                                date = date,
                                note = note
                            )
                        },
                        onWithdrawInvestment = { inv, amt, markCompleted, date, note ->
                            viewModel.withdrawInvestment(
                                investment = inv,
                                amount = amt,
                                markCompleted = markCompleted,
                                date = date,
                                note = note
                            )
                        },
                        onDeleteInvestment = { viewModel.deleteInvestment(it) },
                        onOpenReceiptForInvestment = { viewModel.openReceiptForInvestment(it) },
                        onFeedback = { viewModel.showFeedback(it) }
                    )

                    AppModule.LIVESTOCK -> LivestockHubScreen(
                        uiState = uiState,
                        viewModel = viewModel
                    )

                    AppModule.RECEIPT -> OfficialReceiptScreen(
                        uiState = uiState,
                        onUpdateReceiptDraft = { viewModel.updateActiveReceiptDraft(it) },
                        onFeedback = { viewModel.showFeedback(it) }
                    )

                    AppModule.DOCUMENT -> DocumentVaultScreen(
                        uiState = uiState,
                        suggestedDocumentCode = viewModel.generateNextDocumentCode(),
                        onAddDocument = { code, title, cat, fileName, sizeLabel, desc, localPath, b64, date, imp ->
                            viewModel.addGroupDocument(
                                documentCode = code,
                                title = title,
                                category = cat,
                                fileName = fileName,
                                fileSizeLabel = sizeLabel,
                                description = desc,
                                localPdfPath = localPath,
                                pdfBase64 = b64,
                                uploadDate = date,
                                isImportant = imp
                            )
                        },
                        onUpdateDocument = { existing, code, title, cat, fileName, sizeLabel, desc, localPath, b64, date, imp ->
                            viewModel.updateGroupDocument(
                                existing = existing,
                                documentCode = code,
                                title = title,
                                category = cat,
                                fileName = fileName,
                                fileSizeLabel = sizeLabel,
                                description = desc,
                                localPdfPath = localPath,
                                pdfBase64 = b64,
                                uploadDate = date,
                                isImportant = imp
                            )
                        },
                        onDeleteDocument = { viewModel.deleteGroupDocument(it) },
                        onFeedback = { viewModel.showFeedback(it) }
                    )

                    AppModule.CASH -> CashManagementScreen(
                        uiState = uiState,
                        onAddCash = { type, amt, date, desc ->
                            viewModel.addCashEntry(type, amt, date, desc)
                        },
                        onUpdateCash = { existing, type, amt, date, desc ->
                            viewModel.updateCashEntry(existing, type, amt, date, desc)
                        },
                        onDeleteCash = { viewModel.deleteCashEntry(it) }
                    )

                    AppModule.EXPENSE -> ExpenseManagementScreen(
                        uiState = uiState,
                        onAddExpense = { cat, amt, date, desc ->
                            viewModel.addExpense(cat, amt, date, desc)
                        },
                        onUpdateExpense = { existing, cat, amt, date, desc ->
                            viewModel.updateExpense(existing, cat, amt, date, desc)
                        },
                        onDeleteExpense = { viewModel.deleteExpense(it) },
                        onOpenReceiptForExpense = { viewModel.openReceiptForExpense(it) }
                    )

                    AppModule.TRANSACTION -> TransactionManagementScreen(
                        uiState = uiState
                    )

                    AppModule.REPORTS -> ReportsScreen(
                        uiState = uiState,
                        onFeedback = { viewModel.showFeedback(it) },
                        onImportBackupJson = { viewModel.importBackupJson(it) },
                        onSyncCloudNow = { viewModel.syncCloudNow(forcePull = true) }
                    )

                    AppModule.PROFIT_DISTRIBUTION -> ProfitDistributionHubScreen(
                        uiState = uiState,
                        onCreateRun = { title, netProfit, basis, approveNow, periodCode, profitSource, saveAsDraft, submitForApproval ->
                            viewModel.calculateAndCreateProfitDistributionRun(
                                title = title,
                                netProfit = netProfit,
                                eligibleBasis = basis,
                                approveImmediately = approveNow,
                                periodCode = periodCode,
                                profitSource = profitSource,
                                saveAsDraft = saveAsDraft,
                                submitForApproval = submitForApproval
                            )
                        },
                        onAdvanceWorkflow = { runCode, targetStage, remarks ->
                            viewModel.advanceDistributionWorkflow(runCode, targetStage, remarks)
                        },
                        onApproveOrRejectRun = { runCode, approve ->
                            viewModel.approveOrRejectDistributionRun(runCode, approve)
                        },
                        onRecordPayment = { runCode, memberId, amount, method, receipt, txId, notes, approveNow ->
                            viewModel.recordProfitPayment(
                                runCode = runCode,
                                memberId = memberId,
                                amount = amount,
                                method = method,
                                receipt = receipt,
                                txId = txId,
                                notes = notes,
                                approveImmediately = approveNow
                            )
                        },
                        onApproveOrRejectPayment = { paymentCode, approve ->
                            viewModel.approveOrRejectProfitPayment(paymentCode, approve)
                        },
                        onAdjustStatement = { runCode, memberId, delta, reason ->
                            viewModel.adjustShareholderStatement(runCode, memberId, delta, reason)
                        },
                        onReversePayment = { paymentCode, reason ->
                            viewModel.reverseProfitPayment(paymentCode, reason)
                        },
                        onAddGroupTransaction = { txType, category, amount, desc, recipient, docRef ->
                            viewModel.addGroupLedgerTransaction(
                                transactionType = txType,
                                category = category,
                                amount = amount,
                                description = desc,
                                recipientOrTarget = recipient,
                                documentRef = docRef
                            )
                        },
                        onAddWelfareTransaction = { txType, category, amount, desc, recipientName, docRef ->
                            viewModel.addWelfareLedgerTransaction(
                                transactionType = txType,
                                category = category,
                                amount = amount,
                                description = desc,
                                recipientName = recipientName,
                                documentRef = docRef
                            )
                        },
                        onApproveOrRejectLedgerSpend = { isGroup, txCode, approve ->
                            viewModel.approveOrRejectLedgerSpend(isGroup, txCode, approve)
                        },
                        onSetEligibleBasis = { basis ->
                            viewModel.setPdEligibleInvestmentBasis(basis)
                        },
                        onCreatePeriod = { title, startDate, endDate, source, verifiedProfit ->
                            viewModel.createOrUpdateProfitPeriod(
                                title = title,
                                startDate = startDate,
                                endDate = endDate,
                                profitSource = source,
                                verifiedNetProfit = verifiedProfit
                            )
                        },
                        onSyncNow = {
                            viewModel.syncCloudNow(forcePull = true)
                        },
                        onExportReport = { reportType, format, memberId ->
                            viewModel.exportPdReport(reportType, format, memberId)
                        },
                        onOpenReceipt = { payment ->
                            viewModel.openReceiptForProfitPayment(payment)
                        },
                        onFeedback = { msg, isErr ->
                            viewModel.showFeedback(msg, isErr)
                        }
                    )

                    AppModule.COMMUNICATION -> CommunicationHubScreen(
                        uiState = uiState,
                        viewModel = viewModel
                    )

                    AppModule.NOTICE -> NoticeScreen(
                        uiState = uiState,
                        onAddNotice = { title, msg, pinned ->
                            viewModel.addNotice(title, msg, pinned)
                        },
                        onUpdateNotice = { existing, title, msg, pinned ->
                            viewModel.updateNotice(existing, title, msg, pinned)
                        },
                        onDeleteNotice = { viewModel.deleteNotice(it) },
                        onToggleMarquee = { viewModel.toggleNoticeMarquee(it) }
                    )

                    AppModule.SECURITY -> SecurityScreen(
                        uiState = uiState,
                        onChangePassword = { cur, newP, conf ->
                            viewModel.changePassword(cur, newP, conf)
                        },
                        onUpdateSecuritySettings = { loginProt, maxAtt, sessLock, glow ->
                            viewModel.updateSecuritySettings(loginProt, maxAtt, sessLock, glow)
                        },
                        onUpdateRolePermissions = { role, mods, canMem, canFin, canNot ->
                            viewModel.updateRolePermissions(role, mods, canMem, canFin, canNot)
                        },
                        onResetRolePermissions = { viewModel.resetRolePermissionsToDefaults() },
                        onToggleMemberStatus = { viewModel.toggleMemberStatus(it) },
                        onClearAuditLogs = { viewModel.clearAuditLogs() },
                        onSyncCloudNow = { viewModel.syncCloudNow(forcePull = true) },
                        onPushMasterStateToCloud = { viewModel.pushToCloudNow() },
                        onSetAppEntryPassword = { newP, conf ->
                            viewModel.updateOwnAppEntryPassword(newP, conf)
                        },
                        onClearAppEntryPassword = { viewModel.clearOwnAppEntryPassword() },
                        onAdminUpdateUserPasswords = { target, loginP, entryP ->
                            viewModel.adminUpdateUserPasswords(target, loginP, entryP)
                        },
                        onToggleFingerprintLock = { viewModel.setFingerprintLockEnabled(it) },
                        onFeedback = { msg, err -> viewModel.showFeedback(msg, isError = err) }
                    )

                    AppModule.SETTINGS -> SettingsScreen(
                        uiState = uiState,
                        onUpdateCurrency = { viewModel.updateCurrencySymbol(it) },
                        onToggleMarquee = { viewModel.toggleNoticeMarquee(it) },
                        onUpdateSecuritySettings = { loginProt, maxAtt, sessLock, glow ->
                            viewModel.updateSecuritySettings(loginProt, maxAtt, sessLock, glow)
                        },
                        onUpdateRolePermissions = { role, mods, canMem, canFin, canNot ->
                            viewModel.updateRolePermissions(role, mods, canMem, canFin, canNot)
                        },
                        onResetRolePermissions = { viewModel.resetRolePermissionsToDefaults() },
                        onUpdateCloudSyncConfig = { enabled, endpoint ->
                            viewModel.updateCloudSyncConfig(enabled, endpoint)
                        },
                        onSyncCloudNow = { viewModel.syncCloudNow(forcePull = true) },
                        onPushMasterStateToCloud = { viewModel.pushToCloudNow() },
                        onImportBackupJson = { viewModel.importBackupJson(it) },
                        onUpdateMember = { existing, name, username, mobile, email, role, status, pwd, hex, photo, customMods, ovMem, ovFin, ovNot ->
                            viewModel.updateMember(
                                existing = existing,
                                name = name,
                                username = username,
                                mobile = mobile,
                                email = email,
                                role = role,
                                status = status,
                                newPlainPassword = pwd,
                                avatarColorHex = hex,
                                photoPath = photo,
                                customModulesCsv = customMods,
                                canManageMembersOverride = ovMem,
                                canManageFinanceOverride = ovFin,
                                canManageNoticesOverride = ovNot
                            )
                        },
                        onToggleMemberStatus = { viewModel.toggleMemberStatus(it) },
                        onFeedback = { viewModel.showFeedback(it) },
                        onSelectTheme = { viewModel.selectTheme(it) },
                        onAdminUpdateUserPasswords = { target, loginP, entryP ->
                            viewModel.adminUpdateUserPasswords(target, loginP, entryP)
                        },
                        isGoogleSignedIn = isGoogleSignedIn,
                        onConnectGoogleCloud = onConnectGoogleCloud,
                        onSignOutGoogle = onSignOutGoogle,
                        onSetMembershipCloudAdmin = { uid, makeAdmin ->
                            viewModel.setMembershipCloudAdmin(uid, makeAdmin)
                        }
                    )

                    AppModule.PROFILE -> ProfileScreen(
                        uiState = uiState,
                        onSaveProfile = { name, mobile, email, hex, photo ->
                            viewModel.updateOwnProfile(name, mobile, email, hex, photo)
                        },
                        onChangePassword = { cur, newP, conf ->
                            viewModel.changePassword(cur, newP, conf)
                        },
                        onSelectTheme = { viewModel.selectTheme(it) },
                        onSetAppEntryPassword = { newP, conf ->
                            viewModel.updateOwnAppEntryPassword(newP, conf)
                        },
                        onClearAppEntryPassword = { viewModel.clearOwnAppEntryPassword() },
                        onToggleFingerprintLock = { viewModel.setFingerprintLockEnabled(it) },
                        onFeedback = { msg, err -> viewModel.showFeedback(msg, isError = err) },
                        isGoogleSignedIn = isGoogleSignedIn,
                        onConnectGoogleCloud = onConnectGoogleCloud,
                        onSignOutGoogle = onSignOutGoogle,
                        onSyncCloudNow = { viewModel.syncCloudNow(forcePull = true) }
                    )
                }
            }
            }

            uiState.activeMeetingSession?.let { meeting ->
                GroupVideoMeetingRoomScreen(
                    meeting = meeting,
                    uiState = uiState,
                    viewModel = viewModel
                )
            }

            uiState.activeCallSession?.let { call ->
                ActiveCallScreen(
                    call = call,
                    currentMemberId = uiState.currentUser?.memberId.orEmpty(),
                    connectionState = uiState.callConnectionState,
                    durationSeconds = uiState.callDurationSeconds,
                    isMicMuted = uiState.isCommMicMuted,
                    isSpeakerOn = uiState.isCommSpeakerOn,
                    isCameraEnabled = uiState.isCommCameraEnabled,
                    webRtcManager = viewModel.webRtcManager,
                    onToggleMic = { viewModel.toggleCallMicMute() },
                    onToggleSpeaker = { viewModel.toggleCallSpeaker() },
                    onToggleCamera = { viewModel.toggleCallCamera() },
                    onSwitchCamera = { viewModel.switchCallCamera() },
                    onEndCall = { viewModel.endActiveCall() }
                )
            }

            if (uiState.activeCallSession == null) {
                uiState.incomingCallSession?.let { incoming ->
                    IncomingCallOverlayDialog(
                        call = incoming,
                        onAccept = { viewModel.acceptIncomingCall(incoming.callId) },
                        onReject = { viewModel.rejectIncomingCall(incoming.callId) }
                    )
                }
            }
        }
    }
}
