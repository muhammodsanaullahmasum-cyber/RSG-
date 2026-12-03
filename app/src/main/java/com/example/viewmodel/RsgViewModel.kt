package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AnimalFinancialSummary
import com.example.data.AppModule
import com.example.data.AppSettingsEntity
import com.example.data.AuditLogEntity
import com.example.data.CaretakerFinancialSummary
import com.example.data.CashEntryEntity
import com.example.data.CloudSyncStatusSnapshot
import com.example.data.CloudWriteOutcome
import com.example.data.ExpenseEntity
import com.example.data.FirestoreSyncRepository
import com.example.data.FundContributionEntity
import com.example.data.GroupDocumentEntity
import com.example.data.InvestmentEntity
import com.example.data.LivestockAgreementEntity
import com.example.data.LivestockAnimalEntity
import com.example.data.LivestockCaretakerEntity
import com.example.data.LivestockConstants
import com.example.data.LivestockDashboardSummary
import com.example.data.LivestockExpenseEntity
import com.example.data.LivestockFinanceCalculator
import com.example.data.LivestockHealthRecordEntity
import com.example.data.LivestockHistoryLogEntity
import com.example.data.LivestockProfitDistributionEntity
import com.example.data.LivestockSaleEntity
import com.example.data.MemberContributionSummary
import com.example.data.MemberEntity
import com.example.data.MonthlyReportRow
import com.example.data.NoticeEntity
import com.example.data.OfficialReceiptData
import com.example.data.DistributionApprovalEntity
import com.example.data.MemberProfitAggregateRow
import com.example.data.ProfitDistributionRunEntity
import com.example.data.ShareholderStatementEntity
import com.example.data.ProfitPaymentEntity
import com.example.data.ProfitPeriodEntity
import com.example.data.ProfitLedgerEntryEntity
import com.example.data.GroupLedgerEntity
import com.example.data.WelfareLedgerEntity
import com.example.data.ProfitDistributionSummary
import com.example.data.ProfitDistributionCalculator
import com.example.data.ProfitDistributionConstants
import com.example.data.ProfitDistributionReportManager
import com.example.data.ProfitDistributionReportType
import com.example.data.RsgCloudSyncManager
import com.example.data.PhoneDownloadManager
import com.example.data.RsgDatabase
import com.example.data.RsgRepository
import com.example.data.SecurityUtils
import com.example.data.UnifiedTransaction
import com.example.data.UnifiedTxType
import com.example.data.UserRole
import com.example.data.RsgBiometricManager
import com.example.data.RsgThemePreferences
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.content.ContextCompat
import com.example.data.CallRecordEntity
import com.example.data.CallSignalingDoc
import com.example.data.CommIdHelper
import com.example.data.ConversationEntity
import com.example.data.FirestoreCommunicationRepository
import com.example.data.MeetingAttendanceEntity
import com.example.data.MeetingParticipantEntity
import com.example.data.MemberPresenceEntity
import com.example.data.MessageEntity
import com.example.data.MeetingRecordEntity
import com.example.data.CommunicationConstants
import com.example.data.NotificationRecordEntity
import com.example.data.RsgAttachmentCodec
import com.example.data.RsgAudioVoiceManager
import com.example.data.RsgCommunicationNotificationManager
import com.example.data.RsgWebRtcManager
import com.example.data.VoiceUiState
import com.example.ui.theme.RsgAppTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs

data class RsgUiState(
    val isInitialized: Boolean = false,
    val isSyncingCloud: Boolean = false,
    val cloudSyncStatus: CloudSyncStatusSnapshot = CloudSyncStatusSnapshot(),
    val currentUser: MemberEntity? = null,
    val currentModule: AppModule = AppModule.HOME,
    val members: List<MemberEntity> = emptyList(),
    val fundContributions: List<FundContributionEntity> = emptyList(),
    val investments: List<InvestmentEntity> = emptyList(),
    val cashEntries: List<CashEntryEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val notices: List<NoticeEntity> = emptyList(),
    val groupDocuments: List<GroupDocumentEntity> = emptyList(),
    val auditLogs: List<AuditLogEntity> = emptyList(),
    val settings: AppSettingsEntity = AppSettingsEntity(),
    val unifiedTransactions: List<UnifiedTransaction> = emptyList(),
    val memberContributions: List<MemberContributionSummary> = emptyList(),
    val monthlyReports: List<MonthlyReportRow> = emptyList(),
    val totalFund: Double = 0.0,
    val totalMemberFund: Double = 0.0,
    val totalInvested: Double = 0.0,
    val totalInvestmentReturn: Double = 0.0,
    val totalInvestmentProfit: Double = 0.0,
    val totalInvestmentLoss: Double = 0.0,
    val totalInvestmentWithdrawn: Double = 0.0,
    val netInvestmentProfitLoss: Double = 0.0,
    val activeInvestedCapital: Double = 0.0,
    val totalRemainingWithProfit: Double = 0.0,
    val totalDirectCashIn: Double = 0.0,
    val totalDirectCashOut: Double = 0.0,
    val totalExpense: Double = 0.0,
    val totalVoucherExpense: Double = 0.0,
    val totalIncome: Double = 0.0,
    val cashBalance: Double = 0.0,
    val activeReceiptDraft: OfficialReceiptData? = null,
    val pendingAutoEmailReceipt: OfficialReceiptData? = null,
    val superAdminVaultUnlocked: Boolean = false,
    val failedLoginAttempts: Int = 0,
    val feedbackMessage: String? = null,
    val isErrorFeedback: Boolean = false,
    val selectedTheme: RsgAppTheme = RsgAppTheme.BLACK_VOID,
    val isAppEntryUnlocked: Boolean = false,
    val appEntryError: String? = null,
    val isFingerprintLockEnabled: Boolean = false,
    // Livestock Investment Module State (soft-deleted records excluded for finance/UI)
    val lvCaretakers: List<LivestockCaretakerEntity> = emptyList(),
    val lvAnimals: List<LivestockAnimalEntity> = emptyList(),
    val lvAgreements: List<LivestockAgreementEntity> = emptyList(),
    val lvHealthRecords: List<LivestockHealthRecordEntity> = emptyList(),
    val lvExpenses: List<LivestockExpenseEntity> = emptyList(),
    val lvSales: List<LivestockSaleEntity> = emptyList(),
    val lvDistributions: List<LivestockProfitDistributionEntity> = emptyList(),
    val lvHistoryLogs: List<LivestockHistoryLogEntity> = emptyList(),
    val livestockDashboard: LivestockDashboardSummary = LivestockDashboardSummary(),
    val animalFinancialSummaries: List<AnimalFinancialSummary> = emptyList(),
    val caretakerFinancialSummaries: List<CaretakerFinancialSummary> = emptyList(),
    val pdRuns: List<ProfitDistributionRunEntity> = emptyList(),
    val pdStatements: List<ShareholderStatementEntity> = emptyList(),
    val pdPayments: List<ProfitPaymentEntity> = emptyList(),
    val pdGroupLedger: List<GroupLedgerEntity> = emptyList(),
    val pdWelfareLedger: List<WelfareLedgerEntity> = emptyList(),
    val pdPeriods: List<ProfitPeriodEntity> = emptyList(),
    val pdLedger: List<ProfitLedgerEntryEntity> = emptyList(),
    val pdApprovals: List<DistributionApprovalEntity> = emptyList(),
    val memberProfitAggregates: List<MemberProfitAggregateRow> = emptyList(),
    val pdEligibleInvestmentBasis: String = ProfitDistributionConstants.BASIS_VERIFIED_DEPOSITED,
    val verifiedAvailableNetProfit: Double = 0.0,
    val pdSummary: ProfitDistributionSummary = ProfitDistributionSummary(),
    // Communication & Meeting Center State
    val commPresenceMap: Map<String, MemberPresenceEntity> = emptyMap(),
    val commConversations: List<ConversationEntity> = emptyList(),
    val commMessages: List<MessageEntity> = emptyList(),
    val commCalls: List<CallRecordEntity> = emptyList(),
    val commMeetings: List<MeetingRecordEntity> = emptyList(),
    val commAttendance: List<MeetingAttendanceEntity> = emptyList(),
    val commNotifications: List<NotificationRecordEntity> = emptyList(),
    val activeConversationId: String? = null,
    val activeCallSession: CallSignalingDoc? = null,
    val incomingCallSession: CallSignalingDoc? = null,
    val callConnectionState: String = "IDLE",
    val callDurationSeconds: Long = 0L,
    val activeMeetingSession: MeetingRecordEntity? = null,
    val activeMeetingJoinedAt: Long = 0L,
    val activeMeetingParticipants: List<MeetingParticipantEntity> = emptyList(),
    val isCommMicMuted: Boolean = false,
    val isCommSpeakerOn: Boolean = false,
    val isCommCameraEnabled: Boolean = true,
    val voiceUiState: VoiceUiState = VoiceUiState()
) {
    val unreadNotificationCount: Int
        get() {
            val myId = currentUser?.memberId ?: return 0
            return commNotifications.count {
                !it.isRead && it.recipientMemberId.equals(myId, ignoreCase = true)
            }
        }

    val activeMemberCount: Int
        get() = members.count { it.isActive }

    val latestNotice: NoticeEntity?
        get() = notices.firstOrNull()

    val allowedModules: List<AppModule>
        get() {
            val user = currentUser ?: return emptyList()
            val effectiveSet = user.effectiveAllowedModules(settings)
            return AppModule.entries.filter { it in effectiveSet }
        }

    val canManageMembers: Boolean
        get() = currentUser?.effectiveCanManageMembers(settings) == true

    val canManageFinance: Boolean
        get() = currentUser?.effectiveCanManageFinance(settings) == true

    val canManageNotices: Boolean
        get() = currentUser?.effectiveCanManageNotices(settings) == true

    val canViewAuditLog: Boolean
        get() = currentUser?.effectiveCanViewAuditLog(settings) == true

    val canEditInvestmentAndReceipt: Boolean
        get() = currentUser?.effectiveCanEditInvestmentAndReceipt(settings) == true

    val canManageDocuments: Boolean
        get() = currentUser?.effectiveCanManageDocuments(settings) == true

    val canManageLivestockOperations: Boolean
        get() = currentUser?.userRole == UserRole.SUPER_ADMIN ||
                currentUser?.userRole == UserRole.MEMBER_ADMIN ||
                canManageMembers

    val canSubmitLivestockFinancial: Boolean
        get() = currentUser?.userRole in listOf(
            UserRole.SUPER_ADMIN,
            UserRole.FINANCE_ADMIN,
            UserRole.MEMBER_ADMIN
        ) || canManageFinance || canManageMembers

    val canVerifyLivestockFinance: Boolean
        get() = currentUser?.userRole == UserRole.SUPER_ADMIN ||
                currentUser?.userRole == UserRole.FINANCE_ADMIN ||
                canManageFinance

    val canApproveLivestockFinance: Boolean
        get() = currentUser?.userRole == UserRole.SUPER_ADMIN

    val canSoftDeleteLivestockFinancial: Boolean
        get() = currentUser?.userRole == UserRole.SUPER_ADMIN

    val canTransferLivestockOwnership: Boolean
        get() = currentUser?.userRole == UserRole.SUPER_ADMIN

    val canManageSecurity: Boolean
        get() = currentUser?.userRole == UserRole.SUPER_ADMIN ||
                AppModule.SECURITY in allowedModules ||
                AppModule.SETTINGS in allowedModules

    val requiresAppEntryUnlock: Boolean
        get() = currentUser != null &&
                currentUser.appEntryPassword.isNotBlank() &&
                !isAppEntryUnlocked

    val cloudSyncStatusText: String
        get() = when {
            isSyncingCloud -> "Syncing live with RSG Cloud..."
            cloudSyncStatus.isConnected -> "Live Cloud Active • ${cloudSyncStatus.userEmail.ifBlank { "Auto-Synced" }}"
            settings.cloudSyncEnabled && RsgCloudSyncManager.isEndpointConfigured(settings.cloudSyncEndpoint) ->
                "Live Multi-Phone Cloud Active • Auto-Synced"
            else -> "Connecting RSG Cloud Firestore..."
        }
}

private data class CoreDataBundle(
    val members: List<MemberEntity>,
    val funds: List<FundContributionEntity>,
    val investments: List<InvestmentEntity>,
    val cash: List<CashEntryEntity>,
    val expenses: List<ExpenseEntity>,
    val notices: List<NoticeEntity>,
    val documents: List<GroupDocumentEntity>
)

private data class LivestockDataBundle(
    val caretakers: List<LivestockCaretakerEntity>,
    val animals: List<LivestockAnimalEntity>,
    val agreements: List<LivestockAgreementEntity>,
    val healthRecords: List<LivestockHealthRecordEntity>,
    val expenses: List<LivestockExpenseEntity>,
    val sales: List<LivestockSaleEntity>,
    val distributions: List<LivestockProfitDistributionEntity>,
    val historyLogs: List<LivestockHistoryLogEntity>
)

private data class ProfitDistributionBundle(
    val runs: List<ProfitDistributionRunEntity>,
    val statements: List<ShareholderStatementEntity>,
    val payments: List<ProfitPaymentEntity>,
    val groupLedger: List<GroupLedgerEntity>,
    val welfareLedger: List<WelfareLedgerEntity>,
    val periods: List<ProfitPeriodEntity> = emptyList(),
    val ledger: List<ProfitLedgerEntryEntity> = emptyList(),
    val approvals: List<DistributionApprovalEntity> = emptyList()
)

private data class LocalSessionState(
    val currentModule: AppModule = AppModule.HOME,
    val activeReceiptDraft: OfficialReceiptData? = null,
    val pendingAutoEmailReceipt: OfficialReceiptData? = null,
    val superAdminVaultUnlocked: Boolean = false,
    val failedLoginAttempts: Int = 0,
    val feedbackMessage: String? = null,
    val isErrorFeedback: Boolean = false,
    val isInitialized: Boolean = false,
    val isSyncingCloud: Boolean = false,
    val selectedTheme: RsgAppTheme = RsgAppTheme.BLACK_VOID,
    val isAppEntryUnlocked: Boolean = false,
    val appEntryError: String? = null,
    val isFingerprintLockEnabled: Boolean = false,
    val pdEligibleBasis: String = ProfitDistributionConstants.BASIS_VERIFIED_DEPOSITED
)

private data class CommunicationDataBundle(
    val presences: List<MemberPresenceEntity> = emptyList(),
    val conversations: List<ConversationEntity> = emptyList(),
    val messages: List<MessageEntity> = emptyList(),
    val calls: List<CallRecordEntity> = emptyList(),
    val meetings: List<MeetingRecordEntity> = emptyList(),
    val attendance: List<MeetingAttendanceEntity> = emptyList(),
    val notifications: List<NotificationRecordEntity> = emptyList()
)

private data class CommLiveSessionState(
    val activeConversationId: String? = null,
    val activeCallSession: CallSignalingDoc? = null,
    val incomingCallSession: CallSignalingDoc? = null,
    val callConnectionState: String = "IDLE",
    val callDurationSeconds: Long = 0L,
    val activeMeetingSession: MeetingRecordEntity? = null,
    val activeMeetingJoinedAt: Long = 0L,
    val activeMeetingParticipants: List<MeetingParticipantEntity> = emptyList(),
    val isCommMicMuted: Boolean = false,
    val isCommSpeakerOn: Boolean = false,
    val isCommCameraEnabled: Boolean = true,
    val voiceUiState: VoiceUiState = VoiceUiState()
)

class RsgViewModel(
    application: Application,
    private val firestoreSync: FirestoreSyncRepository? = null,
    private val commFirestore: FirestoreCommunicationRepository? = null
) : AndroidViewModel(application) {
    private val repository: RsgRepository
    private val commDao: com.example.data.CommunicationDao

    val webRtcManager = RsgWebRtcManager(application)
    val voiceManager = RsgAudioVoiceManager(application, viewModelScope)

    private val localState = MutableStateFlow(
        LocalSessionState(
            selectedTheme = RsgThemePreferences.getSelectedTheme(application),
            pdEligibleBasis = RsgThemePreferences.getPdEligibleBasis(application)
        )
    )
    private val commLiveState = MutableStateFlow(CommLiveSessionState())

    private var initSeedJob: Job? = null
    private var firestoreListenersStartedForSession = false
    private var presenceHeartbeatJob: Job? = null
    private var callRingTimeoutJob: Job? = null
    private var callDurationTickerJob: Job? = null
    private var typingClearJob: Job? = null
    private var incomingRingtone: Ringtone? = null
    private var lastAppliedAnswerCallId: String? = null
    private var pendingCommIntent: Intent? = null

    val uiState: StateFlow<RsgUiState>

    init {
        val db = RsgDatabase.getInstance(application)
        commDao = db.communicationDao()
        repository = RsgRepository(
            dao = db.rsgDao(),
            firestoreSync = firestoreSync,
            livestockDao = db.livestockDao(),
            profitDistributionDao = db.profitDistributionDao(),
            communicationDao = commDao
        )

        RsgCommunicationNotificationManager.ensureChannels(application)

        viewModelScope.launch {
            webRtcManager.connectionStateFlow.collect { st ->
                commLiveState.value = commLiveState.value.copy(callConnectionState = st)
            }
        }
        viewModelScope.launch {
            webRtcManager.isMicMutedFlow.collect { muted ->
                commLiveState.value = commLiveState.value.copy(isCommMicMuted = muted)
            }
        }
        viewModelScope.launch {
            webRtcManager.isSpeakerOnFlow.collect { spk ->
                commLiveState.value = commLiveState.value.copy(isCommSpeakerOn = spk)
            }
        }
        viewModelScope.launch {
            webRtcManager.isCameraEnabledFlow.collect { cam ->
                commLiveState.value = commLiveState.value.copy(isCommCameraEnabled = cam)
            }
        }
        viewModelScope.launch {
            voiceManager.voiceState.collect { vst ->
                commLiveState.value = commLiveState.value.copy(voiceUiState = vst)
            }
        }
        viewModelScope.launch {
            repository.commMeetingsFlow.collect { meetings ->
                val active = commLiveState.value.activeMeetingSession ?: return@collect
                val updated = meetings.firstOrNull { it.meetingId == active.meetingId } ?: return@collect
                commLiveState.value = commLiveState.value.copy(activeMeetingSession = updated)
                if (updated.status == CommunicationConstants.MEETING_CANCELLED ||
                    updated.status == CommunicationConstants.MEETING_COMPLETED
                ) {
                    leaveActiveMeeting()
                    showFeedback("Meeting ended: ${updated.title}")
                }
            }
        }

        setupCommunicationCallbacks()

        firestoreSync?.onRemoteNoticesArrived = { newNotices ->
            newNotices.forEach { notice ->
                PhoneDownloadManager.showNoticeNotification(
                    context = getApplication(),
                    title = notice.title,
                    message = notice.message
                )
            }
        }

        initSeedJob = viewModelScope.launch {
            repository.ensureLocalDatabaseSeeded()
            val currentSettings = repository.getSettingsOnce()
            val initialTheme = RsgThemePreferences.getSelectedTheme(application, currentSettings.currentLoggedInMemberId)
            val initialFpEnabled = RsgBiometricManager.isFingerprintEnabledForMember(application, currentSettings.currentLoggedInMemberId)
            localState.value = localState.value.copy(
                isInitialized = true,
                selectedTheme = initialTheme,
                isFingerprintLockEnabled = initialFpEnabled
            )
        }

        viewModelScope.launch {
            initSeedJob?.join()
            if (repository.isFirestoreSignedIn() && !repository.hasActiveFirestoreListeners()) {
                firestoreListenersStartedForSession = repository.startFirestoreSync(viewModelScope)
            }
            val latestInitial = repository.getSettingsOnce()
            if (latestInitial.cloudSyncEnabled && RsgCloudSyncManager.isEndpointConfigured(latestInitial.cloudSyncEndpoint)) {
                repository.syncWithCloudNow(forcePull = false)
            }
            // Background live cloud sync loop when a shared cloud endpoint URL is configured
            while (isActive) {
                delay(5000L)
                val latest = repository.getSettingsOnce()
                if (latest.cloudSyncEnabled && RsgCloudSyncManager.isEndpointConfigured(latest.cloudSyncEndpoint)) {
                    repository.syncWithCloudNow(forcePull = false)
                }
            }
        }

        // Surface any Firestore Cloud Sync permission/network errors cleanly instead of failing silently
        firestoreSync?.cloudStatus
            ?.map { it.lastError }
            ?.distinctUntilChanged()
            ?.let { errorFlow ->
                viewModelScope.launch {
                    errorFlow.collect { cloudErr ->
                        if (!cloudErr.isNullOrBlank()) {
                            showFeedback(cloudErr, isError = true)
                        }
                    }
                }
            }

        // Refresh DM conversation discovery whenever directory members update while signed in
        viewModelScope.launch {
            repository.membersFlow
                .distinctUntilChanged { old, new ->
                    old.map { CommIdHelper.cleanMemberId(it.memberId) } ==
                        new.map { CommIdHelper.cleanMemberId(it.memberId) }
                }
                .collect { members ->
                    val user = uiState.value.currentUser ?: return@collect
                    if (members.isNotEmpty()) {
                        commFirestore?.refreshDmDiscoveryForMembers(user, members, commDao, viewModelScope)
                    }
                }
        }

        val finFlow = combine(
            repository.membersFlow,
            repository.fundContributionsFlow,
            repository.investmentsFlow
        ) { members, funds, investments ->
            Triple(members, funds, investments)
        }

        val opsFlow = combine(
            repository.cashEntriesFlow,
            repository.expensesFlow,
            repository.noticesFlow
        ) { cash, expenses, notices ->
            Triple(cash, expenses, notices)
        }

        val coreDataFlow = combine(
            finFlow,
            opsFlow,
            repository.groupDocumentsFlow
        ) { (members, funds, investments), (cash, expenses, notices), documents ->
            CoreDataBundle(members, funds, investments, cash, expenses, notices, documents)
        }

        val lvPart1Flow = combine(
            repository.lvCaretakersFlow,
            repository.lvAnimalsFlow,
            repository.lvAgreementsFlow
        ) { caretakers, animals, agreements ->
            Triple(caretakers, animals, agreements)
        }

        val lvPart2Flow = combine(
            repository.lvHealthRecordsFlow,
            repository.lvExpensesFlow,
            repository.lvSalesFlow
        ) { health, expenses, sales ->
            Triple(health, expenses, sales)
        }

        val livestockFlow = combine(
            lvPart1Flow,
            lvPart2Flow,
            repository.lvDistributionsFlow,
            repository.lvHistoryLogsFlow
        ) { (caretakers, animals, agreements), (health, expenses, sales), dists, logs ->
            LivestockDataBundle(
                caretakers = caretakers,
                animals = animals,
                agreements = agreements,
                healthRecords = health,
                expenses = expenses,
                sales = sales,
                distributions = dists,
                historyLogs = logs
            )
        }

        val fullCoreFlow = combine(coreDataFlow, livestockFlow) { core, lv ->
            core to lv
        }

        val pdCoreFlow = combine(
            repository.pdRunsFlow,
            repository.pdStatementsFlow,
            repository.pdPaymentsFlow,
            repository.pdGroupLedgerFlow,
            repository.pdWelfareLedgerFlow
        ) { runs, statements, payments, groupLedger, welfareLedger ->
            ProfitDistributionBundle(runs, statements, payments, groupLedger, welfareLedger)
        }

        val pdMetaFlow = combine(
            repository.pdPeriodsFlow,
            repository.pdLedgerFlow,
            repository.pdApprovalsFlow
        ) { periods, ledger, approvals ->
            Triple(periods, ledger, approvals)
        }

        val pdFlow = combine(pdCoreFlow, pdMetaFlow) { base, meta ->
            base.copy(
                periods = meta.first,
                ledger = meta.second,
                approvals = meta.third
            )
        }

        val fullDataFlow = combine(fullCoreFlow, pdFlow) { coreLv, pd ->
            Triple(coreLv.first, coreLv.second, pd)
        }

        val commPart1Flow = combine(
            repository.commPresenceFlow,
            repository.commConversationsFlow,
            repository.commMessagesFlow,
            repository.commCallsFlow
        ) { presences, convs, msgs, calls ->
            CommunicationDataBundle(
                presences = presences,
                conversations = convs,
                messages = msgs,
                calls = calls
            )
        }

        val commPart2Flow = combine(
            repository.commMeetingsFlow,
            repository.commAttendanceFlow,
            repository.commNotificationsFlow
        ) { meetings, attendance, notifs ->
            Triple(meetings, attendance, notifs)
        }

        val commBundleFlow = combine(commPart1Flow, commPart2Flow, commLiveState) { part1, part2, live ->
            part1.copy(
                meetings = part2.first,
                attendance = part2.second,
                notifications = part2.third
            ) to live
        }

        val metaBundleFlow = combine(
            repository.auditLogsFlow,
            repository.appSettingsFlow,
            commBundleFlow
        ) { logs, settingsNullable, commPair ->
            Triple(logs, settingsNullable, commPair)
        }

        val cloudStatusFlow: StateFlow<CloudSyncStatusSnapshot> =
            repository.cloudStatusFlow ?: MutableStateFlow(CloudSyncStatusSnapshot())

        uiState = combine(
            fullDataFlow,
            metaBundleFlow,
            localState,
            cloudStatusFlow
        ) { (core, lv, pd), (logs, settingsNullable, commPair), session, cloudStatus ->
            val commData = commPair.first
            val commLive = commPair.second
            val settings = settingsNullable ?: AppSettingsEntity()
            val loggedInUser = settings.currentLoggedInMemberId?.let { id ->
                core.members.find { it.memberId.equals(id, ignoreCase = true) && it.isActive }
            }

            val memberMap = core.members.associateBy { it.memberId.uppercase() }
            val syncedFunds = core.funds.map { f ->
                val liveName = memberMap[f.memberId.uppercase()]?.name ?: f.memberName
                if (liveName != f.memberName) f.copy(memberName = liveName) else f
            }

            // Active (non-soft-deleted) Livestock records
            val activeLvCaretakers = lv.caretakers.filter { !it.isDeleted }
            val activeLvAnimals = lv.animals.filter { !it.isDeleted }
            val activeLvAgreements = lv.agreements.filter { !it.isDeleted }
            val activeLvHealth = lv.healthRecords.filter { !it.isDeleted }
            val activeLvExpenses = lv.expenses.filter { !it.isDeleted }
            val activeLvSales = lv.sales.filter { !it.isDeleted }
            val activeLvDists = lv.distributions.filter { !it.isDeleted }
            val activeLvLogs = lv.historyLogs

            val totalMemberFund = syncedFunds.sumOf { it.amount }
            val totalInvested = core.investments.sumOf { it.investedAmount }
            val totalInvestmentProfit = core.investments.sumOf { it.effectiveProfitAmount }
            val totalInvestmentLoss = core.investments.sumOf { it.lossAmount }
            val totalInvestmentWithdrawn = core.investments.sumOf { it.withdrawnAmount }
            val netInvestmentProfitLoss = totalInvestmentProfit - totalInvestmentLoss
            val activeInvestedCapital = core.investments.sumOf { it.remainingPrincipal }
            val totalRemainingWithProfit = core.investments.sumOf { it.remainingWithProfit }
            val totalInvestmentReturn = core.investments.sumOf { it.totalCashAddedBack }
            val totalCashIn = core.cash.filter { it.isCashIn }.sumOf { it.amount }
            val totalCashOut = core.cash.filter { !it.isCashIn }.sumOf { it.amount }
            val totalVoucherExpense = core.expenses.sumOf { it.amount }
            val totalFund = totalMemberFund + totalCashIn
            val totalExpense = totalVoucherExpense + totalCashOut
            val totalIncome = totalFund

            // Approved Livestock financial cash flows
            val lvApprovedPurchasesOut = activeLvAnimals.filter { it.isPurchaseApproved }.sumOf { it.purchasePrice }
            val lvPendingPurchases = activeLvAnimals.filter {
                it.purchaseApprovalStatus.equals(LivestockConstants.APPROVAL_PENDING, ignoreCase = true) ||
                    it.purchaseApprovalStatus.equals(LivestockConstants.APPROVAL_VERIFIED, ignoreCase = true)
            }.sumOf { it.purchasePrice }
            val lvApprovedExpensesOut = activeLvExpenses.filter { it.isApproved }.sumOf { it.amount }
            val lvPendingExpenses = activeLvExpenses.filter {
                it.approvalStatus.equals(LivestockConstants.APPROVAL_PENDING, ignoreCase = true) ||
                    it.approvalStatus.equals(LivestockConstants.APPROVAL_VERIFIED, ignoreCase = true)
            }.sumOf { it.amount }
            val lvApprovedSalesIn = activeLvSales.filter { it.isApproved }.sumOf { it.salePrice }
            val lvPendingSales = activeLvSales.filter {
                it.approvalStatus.equals(LivestockConstants.APPROVAL_PENDING, ignoreCase = true) ||
                    it.approvalStatus.equals(LivestockConstants.APPROVAL_VERIFIED, ignoreCase = true)
            }.sumOf { it.salePrice }
            val lvPaidCaretakerPayoutsOut = activeLvDists.filter { it.isPaid }.sumOf { it.paidToCaretakerAmount }

            // Cash Balance integrates base cash + approved livestock purchases/expenses/sales/payouts
            val cashBalance = (totalFund - totalExpense - totalInvested + totalInvestmentReturn) +
                lvApprovedSalesIn - lvApprovedPurchasesOut - lvApprovedExpensesOut - lvPaidCaretakerPayoutsOut

            // Build Animal Financial Summaries & Caretaker Financial Summaries
            val caretakerMap = activeLvCaretakers.associateBy { it.caretakerCode.uppercase() }
            val approvedDistList = activeLvDists.filter {
                !it.approvalStatus.equals(LivestockConstants.APPROVAL_REJECTED, ignoreCase = true)
            }
            val animalSummaries = activeLvAnimals.map { animal ->
                val animalExpenses = activeLvExpenses.filter { it.animalCode.equals(animal.animalCode, ignoreCase = true) }
                val approvedExp = animalExpenses.filter { it.isApproved }.sumOf { it.amount }
                val pendingExp = animalExpenses.filter {
                    it.approvalStatus.equals(LivestockConstants.APPROVAL_PENDING, ignoreCase = true) ||
                        it.approvalStatus.equals(LivestockConstants.APPROVAL_VERIFIED, ignoreCase = true)
                }.sumOf { it.amount }
                val sale = activeLvSales.firstOrNull {
                    it.animalCode.equals(animal.animalCode, ignoreCase = true) &&
                        !it.approvalStatus.equals(LivestockConstants.APPROVAL_REJECTED, ignoreCase = true)
                }
                val dist = sale?.let { s ->
                    approvedDistList.firstOrNull { it.saleCode.equals(s.saleCode, ignoreCase = true) }
                }
                val agreement = activeLvAgreements.firstOrNull { ag ->
                    ag.assignedAnimalCodes().any { it.equals(animal.animalCode, ignoreCase = true) }
                }
                val caretaker = caretakerMap[animal.currentCaretakerCode.uppercase()]
                val healthCnt = activeLvHealth.count { it.animalCode.equals(animal.animalCode, ignoreCase = true) }
                val realizedPl = if (sale != null && sale.isApproved) {
                    sale.salePrice - (if (animal.isPurchaseApproved) animal.purchasePrice else 0.0) - approvedExp
                } else null
                val capRet = dist?.rsgCapitalReturned ?: 0.0

                AnimalFinancialSummary(
                    animal = animal,
                    caretaker = caretaker,
                    agreement = agreement,
                    approvedExpenses = approvedExp,
                    pendingExpenses = pendingExp,
                    sale = sale,
                    distribution = dist,
                    healthCount = healthCnt,
                    realizedNetProfitOrLoss = realizedPl,
                    rsgCapitalReturned = capRet
                )
            }

            val caretakerSummaries = activeLvCaretakers.map { caretaker ->
                val assigned = activeLvAnimals.filter {
                    it.currentCaretakerCode.equals(caretaker.caretakerCode, ignoreCase = true)
                }
                val agreements = activeLvAgreements.filter {
                    it.caretakerCode.equals(caretaker.caretakerCode, ignoreCase = true)
                }
                val dists = approvedDistList.filter {
                    it.caretakerCode.equals(caretaker.caretakerCode, ignoreCase = true)
                }
                val totalEarned = dists.sumOf { it.caretakerProfitShare }
                val totalPaid = dists.filter { it.isPaid }.sumOf { it.paidToCaretakerAmount }
                val totalUnpaid = dists.filter { !it.isPaid }.sumOf { it.unpaidToCaretakerAmount }
                CaretakerFinancialSummary(
                    caretaker = caretaker,
                    assignedAnimals = assigned,
                    activeAnimalCount = assigned.count { it.status.equals("ACTIVE", ignoreCase = true) },
                    agreements = agreements,
                    distributions = dists,
                    totalCaretakerShareEarned = totalEarned,
                    totalPaidToCaretaker = totalPaid,
                    totalUnpaidToCaretaker = totalUnpaid
                )
            }

            val lvDashSummary = LivestockDashboardSummary(
                totalActiveAnimals = activeLvAnimals.count { it.status.equals("ACTIVE", ignoreCase = true) },
                totalAnimalCount = activeLvAnimals.size,
                animalsAssignedToCaretakers = activeLvAnimals.count {
                    it.status.equals("ACTIVE", ignoreCase = true) && it.currentCaretakerCode.isNotBlank()
                },
                totalPurchaseInvestmentApproved = lvApprovedPurchasesOut,
                totalPurchaseInvestmentPending = lvPendingPurchases,
                totalApprovedLivestockExpenses = lvApprovedExpensesOut,
                totalPendingLivestockExpenses = lvPendingExpenses,
                totalApprovedSales = lvApprovedSalesIn,
                totalPendingSales = lvPendingSales,
                totalRsgCapitalReturned = approvedDistList.sumOf { it.rsgCapitalReturned },
                realizedNetProfitOrLoss = approvedDistList.sumOf { it.netProfitOrLoss },
                totalRsgProfitShare = approvedDistList.sumOf { it.rsgProfitShare },
                totalCaretakerProfitShare = approvedDistList.sumOf { it.caretakerProfitShare },
                paidCaretakerPayments = lvPaidCaretakerPayoutsOut,
                outstandingCaretakerPayments = approvedDistList.filter { !it.isPaid }.sumOf { it.unpaidToCaretakerAmount }
            )

            // Build Unified Transactions with live member names, investments, and approved livestock tx
            val unified = buildList {
                syncedFunds.forEach { f ->
                    add(
                        UnifiedTransaction(
                            uniqueKey = "FUND_${f.id}",
                            sourceId = f.id,
                            type = UnifiedTxType.FUND,
                            amount = f.amount,
                            date = f.date,
                            description = f.description,
                            categoryOrSub = "Group Fund",
                            memberId = f.memberId,
                            memberName = f.memberName,
                            addedBy = f.addedBy,
                            status = f.status,
                            timestamp = f.timestamp
                        )
                    )
                }
                core.investments.forEach { inv ->
                    add(
                        UnifiedTransaction(
                            uniqueKey = "INV_${inv.id}",
                            sourceId = inv.id,
                            type = UnifiedTxType.INVESTMENT,
                            amount = inv.investedAmount,
                            date = inv.startDate,
                            description = "${inv.title} — ${inv.description}",
                            categoryOrSub = "${inv.category} (${inv.projectCode})",
                            memberId = inv.projectCode,
                            memberName = inv.managedBy,
                            addedBy = inv.addedBy,
                            status = inv.status,
                            timestamp = inv.timestamp
                        )
                    )
                }
                core.cash.forEach { c ->
                    val pdCategory = when {
                        c.description.contains("[PD_PAY_") -> "Profit Distribution Payout"
                        c.description.contains("[PD_ADJ_") -> "Profit Reversal Adjustment"
                        c.description.contains("[PD_GRP_") -> "Group Profit Spend (38%)"
                        c.description.contains("[PD_WLF_") -> "Welfare Fund Spend (2%)"
                        c.isCashIn -> "Treasury Cash In"
                        else -> "Treasury Cash Out"
                    }
                    add(
                        UnifiedTransaction(
                            uniqueKey = "CASH_${c.id}",
                            sourceId = c.id,
                            type = if (c.isCashIn) UnifiedTxType.CASH_IN else UnifiedTxType.CASH_OUT,
                            amount = c.amount,
                            date = c.date,
                            description = c.description,
                            categoryOrSub = pdCategory,
                            memberId = "RSG-TREASURY",
                            memberName = "RSG Treasury",
                            addedBy = c.addedBy,
                            status = "VERIFIED",
                            timestamp = c.timestamp
                        )
                    )
                }
                core.expenses.forEach { e ->
                    add(
                        UnifiedTransaction(
                            uniqueKey = "EXP_${e.id}",
                            sourceId = e.id,
                            type = UnifiedTxType.EXPENSE,
                            amount = e.amount,
                            date = e.date,
                            description = e.description,
                            categoryOrSub = e.category,
                            memberId = "RSG-EXPENSE",
                            memberName = e.category,
                            addedBy = e.addedBy,
                            status = "APPROVED",
                            timestamp = e.timestamp
                        )
                    )
                }
                // Approved Livestock Purchases (Cash Out)
                activeLvAnimals.filter { it.isPurchaseApproved && it.purchasePrice > 0.0 }.forEach { a ->
                    add(
                        UnifiedTransaction(
                            uniqueKey = "LVPUR_${a.purchasePostedKey.ifBlank { a.animalCode }}",
                            sourceId = a.id,
                            type = UnifiedTxType.LIVESTOCK_PURCHASE,
                            amount = a.purchasePrice,
                            date = a.purchaseDate,
                            description = "Purchase ${a.category} (${a.breed.ifBlank { "Livestock" }}) from ${a.sellerName.ifBlank { "Seller" }}",
                            categoryOrSub = "Livestock Purchase • ${a.animalCode}",
                            memberId = a.animalCode,
                            memberName = a.sellerName.ifBlank { "Seller" },
                            addedBy = a.purchaseApprovedBy.ifBlank { a.createdBy },
                            status = "APPROVED",
                            timestamp = a.timestamp
                        )
                    )
                }
                // Approved Livestock Expenses (Cash Out)
                activeLvExpenses.filter { it.isApproved }.forEach { e ->
                    add(
                        UnifiedTransaction(
                            uniqueKey = "LVEXP_${e.postedTransactionKey.ifBlank { e.expenseCode }}",
                            sourceId = e.id,
                            type = UnifiedTxType.LIVESTOCK_EXPENSE,
                            amount = e.amount,
                            date = e.expenseDate,
                            description = "${e.animalCode} — ${e.description}",
                            categoryOrSub = "Livestock ${e.category} (${e.expenseCode})",
                            memberId = e.animalCode,
                            memberName = e.category,
                            addedBy = e.approvedBy.ifBlank { e.createdBy },
                            status = "APPROVED",
                            timestamp = e.timestamp
                        )
                    )
                }
                // Approved Livestock Sales (Cash In)
                activeLvSales.filter { it.isApproved }.forEach { s ->
                    add(
                        UnifiedTransaction(
                            uniqueKey = "LVSALE_${s.postedTransactionKey.ifBlank { s.saleCode }}",
                            sourceId = s.id,
                            type = UnifiedTxType.LIVESTOCK_SALE,
                            amount = s.salePrice,
                            date = s.saleDate,
                            description = "Sold ${s.animalCode} to ${s.buyerName} (${s.saleCode})",
                            categoryOrSub = "Livestock Sale Proceeds",
                            memberId = s.animalCode,
                            memberName = s.buyerName,
                            addedBy = s.approvedBy.ifBlank { s.createdBy },
                            status = "APPROVED",
                            timestamp = s.timestamp
                        )
                    )
                }
                // Paid Caretaker Profit Distributions (Cash Out)
                activeLvDists.filter { it.isPaid && it.paidToCaretakerAmount > 0.0 }.forEach { d ->
                    add(
                        UnifiedTransaction(
                            uniqueKey = "LVPAY_${d.postedTransactionKey.ifBlank { d.distributionCode }}",
                            sourceId = d.id,
                            type = UnifiedTxType.LIVESTOCK_PAYOUT,
                            amount = d.paidToCaretakerAmount,
                            date = d.paidDate.ifBlank { SecurityUtils.currentDateString() },
                            description = "Caretaker profit share (${d.caretakerSharePercent}%) for ${d.animalCode} • Receipt ${d.receiptNumber}",
                            categoryOrSub = "Caretaker Payout (${d.distributionCode})",
                            memberId = d.caretakerCode.ifBlank { d.animalCode },
                            memberName = d.caretakerName.ifBlank { "Caretaker" },
                            addedBy = d.paidBy,
                            status = "PAID",
                            timestamp = d.timestamp
                        )
                    )
                }
            }.sortedWith(compareByDescending<UnifiedTransaction> { it.date }.thenByDescending { it.timestamp })

            // Member-wise Contribution Summary
            val memberSummaries = core.members.map { member ->
                val memberFunds = syncedFunds.filter { it.memberId.equals(member.memberId, ignoreCase = true) }
                val sum = memberFunds.sumOf { it.amount }
                val pct = if (totalMemberFund > 0) (sum / totalMemberFund).toFloat().coerceIn(0f, 1f) else 0f
                val lastDate = memberFunds.maxByOrNull { it.date }?.date ?: "No records"
                MemberContributionSummary(
                    member = member,
                    totalAmount = sum,
                    contributionCount = memberFunds.size,
                    lastContributionDate = lastDate,
                    sharePercentage = pct
                )
            }.sortedByDescending { it.totalAmount }

            // Monthly Summary Rows (including Investment Outflow & Livestock)
            val allMonths = (syncedFunds.map { it.date.take(7) } +
                    core.investments.map { it.startDate.take(7) } +
                    core.cash.map { it.date.take(7) } +
                    core.expenses.map { it.date.take(7) } +
                    activeLvAnimals.filter { it.isPurchaseApproved }.map { it.purchaseDate.take(7) } +
                    activeLvExpenses.filter { it.isApproved }.map { it.expenseDate.take(7) } +
                    activeLvSales.filter { it.isApproved }.map { it.saleDate.take(7) })
                .filter { it.length == 7 }
                .distinct()
                .sortedDescending()

            val monthlyRows = allMonths.map { ym ->
                MonthlyReportRow(
                    yearMonth = ym,
                    fundTotal = syncedFunds.filter { it.date.startsWith(ym) }.sumOf { it.amount },
                    cashInTotal = core.cash.filter { it.isCashIn && it.date.startsWith(ym) }.sumOf { it.amount } +
                            activeLvSales.filter { it.isApproved && it.saleDate.startsWith(ym) }.sumOf { it.salePrice },
                    expenseTotal = core.expenses.filter { it.date.startsWith(ym) }.sumOf { it.amount } +
                            activeLvExpenses.filter { it.isApproved && it.expenseDate.startsWith(ym) }.sumOf { it.amount },
                    cashOutTotal = core.cash.filter { !it.isCashIn && it.date.startsWith(ym) }.sumOf { it.amount } +
                            activeLvDists.filter { it.isPaid && it.paidDate.startsWith(ym) }.sumOf { it.paidToCaretakerAmount },
                    investedTotal = core.investments.filter { it.startDate.startsWith(ym) }.sumOf { it.investedAmount } +
                            activeLvAnimals.filter { it.isPurchaseApproved && it.purchaseDate.startsWith(ym) }.sumOf { it.purchasePrice }
                )
            }

            // Ensure currentModule is permitted for loggedInUser's live effective permissions
            val effectiveAllowed = loggedInUser?.effectiveAllowedModules(settings) ?: emptySet()
            val safeModule = if (loggedInUser != null && session.currentModule in effectiveAllowed) {
                session.currentModule
            } else {
                AppModule.HOME
            }

            val activePdRuns = pd.runs.filter { !it.isDeleted }
            val activePdStatements = pd.statements.filter { !it.isDeleted }
            val activePdPayments = pd.payments.filter { !it.isDeleted }
            val activePdGroupLedger = pd.groupLedger.filter { !it.isDeleted }
            val activePdWelfareLedger = pd.welfareLedger.filter { !it.isDeleted }
            val activePdPeriods = pd.periods.filter { !it.isDeleted }
            val activePdLedger = pd.ledger.filter { !it.isDeleted }
            val activePdApprovals = pd.approvals

            val approvedPdRuns = activePdRuns.filter { it.isApproved }
            val pendingPdRuns = activePdRuns.filter { it.isPending || it.isDraft || it.isFinanciallyVerified }
            val draftPdRuns = activePdRuns.filter { it.isDraft }
            val verifiedPdRuns = activePdRuns.filter { it.isFinanciallyVerified }
            val approvedRunCodes = approvedPdRuns.map { it.runCode.uppercase() }.toSet()
            val runDateByCode = activePdRuns.associate { it.runCode.uppercase() to it.date }
            val approvedPdStatements = activePdStatements.filter { it.runCode.uppercase() in approvedRunCodes }
            val approvedPdPayments = activePdPayments.filter { it.isApproved }
            val pendingPdPayments = activePdPayments.filter { it.isPending && !it.isAdjustment }

            val totalNetProfit = approvedPdRuns.sumOf { it.netDistributableProfit }
            val totalGroupAlloc = approvedPdRuns.sumOf { it.groupAllocation }
            val totalShareholderAlloc = approvedPdRuns.sumOf { it.shareholderAllocation }
            val totalWelfareAlloc = approvedPdRuns.sumOf { it.welfareAllocation }
            val totalAllocatedProfit = approvedPdStatements.sumOf { it.effectiveEntitlement }
                .let { if (it > 0.0) it else totalShareholderAlloc }
            val totalPaidProfit = approvedPdPayments.sumOf { it.amountPaid }
            val remainingPayableProfit = approvedPdStatements.sumOf { it.remainingPayable }

            val approvedGroupLedger = activePdGroupLedger.filter {
                it.approvalStatus.equals(ProfitDistributionConstants.STATUS_APPROVED, ignoreCase = true)
            }
            val groupSpent = approvedGroupLedger.filter { it.type.equals("SPEND", ignoreCase = true) }.sumOf { it.amount }
            val groupReceivedTotal = approvedGroupLedger.filter {
                it.type.equals("ALLOCATION", ignoreCase = true) || it.type.equals("ADDITION", ignoreCase = true)
            }.sumOf { it.amount }
            val groupBalance = groupReceivedTotal - groupSpent

            val approvedWelfareLedger = activePdWelfareLedger.filter {
                it.approvalStatus.equals(ProfitDistributionConstants.STATUS_APPROVED, ignoreCase = true)
            }
            val welfareSpent = approvedWelfareLedger.filter { it.type.equals("SPEND", ignoreCase = true) }.sumOf { it.amount }
            val welfareReceivedTotal = approvedWelfareLedger.filter {
                it.type.equals("ALLOCATION", ignoreCase = true) || it.type.equals("ADDITION", ignoreCase = true)
            }.sumOf { it.amount }
            val welfareBalance = welfareReceivedTotal - welfareSpent

            val liveInvestments = ProfitDistributionCalculator.calculateLiveMemberInvestments(
                members = core.members,
                contributions = syncedFunds,
                eligibleInvestmentBasis = session.pdEligibleBasis
            ).associateBy { it.memberId.uppercase() }

            val memberProfitAggregates = core.members
                .filter { it.isActive }
                .map { member ->
                    val key = member.memberId.uppercase()
                    val live = liveInvestments[key]
                    val memberStmts = approvedPdStatements.filter { it.memberId.equals(member.memberId, ignoreCase = true) }
                    val memberPays = activePdPayments.filter { it.memberId.equals(member.memberId, ignoreCase = true) }
                    val memberContribs = syncedFunds.filter { it.memberId.equals(member.memberId, ignoreCase = true) }
                    val earned = memberStmts.sumOf { it.effectiveEntitlement }
                    val paid = memberStmts.sumOf { it.totalPaid }
                    val remaining = memberStmts.sumOf { it.remainingPayable }
                    val latestDate = memberStmts
                        .mapNotNull { runDateByCode[it.runCode.uppercase()]?.takeIf { d -> d.isNotBlank() } }
                        .maxOrNull()
                        ?: memberStmts.maxByOrNull { it.timestamp }?.lastPaymentDate.orEmpty()
                    MemberProfitAggregateRow(
                        member = member,
                        totalInvestmentAmount = live?.eligibleAmount ?: 0.0,
                        excludedInvestmentAmount = live?.excludedWithdrawnAmount ?: 0.0,
                        investmentPercentage = live?.investmentPercentage ?: 0.0,
                        totalProfitEarned = earned,
                        totalProfitPaid = paid,
                        remainingProfitPayable = remaining,
                        latestDistributionDate = latestDate,
                        statements = memberStmts,
                        investmentsHistory = memberContribs,
                        paymentHistory = memberPays
                    )
                }
                .sortedByDescending { it.totalInvestmentAmount }

            val currentPeriod = activePdPeriods.firstOrNull { it.status.equals("OPEN", ignoreCase = true) }
                ?: activePdPeriods.firstOrNull()
            val latestRun = activePdRuns.firstOrNull()
            val allSyncStatuses = activePdRuns.map { it.syncStatus } +
                activePdPeriods.map { it.syncStatus } +
                activePdPayments.map { it.syncStatus } +
                activePdGroupLedger.map { it.syncStatus } +
                activePdWelfareLedger.map { it.syncStatus } +
                activePdLedger.map { it.syncStatus }

            val verifiedAvailableNetProfit = (
                (netInvestmentProfitLoss + lvDashSummary.totalRsgProfitShare -
                    activePdRuns.filter { !it.isRejected }.sumOf { it.netDistributableProfit })
                ).coerceAtLeast(0.0)

            val pdSummary = ProfitDistributionSummary(
                totalNetProfit = totalNetProfit,
                totalGroupAllocation = totalGroupAlloc,
                totalShareholderAllocation = totalShareholderAlloc,
                totalWelfareAllocation = totalWelfareAlloc,
                totalAllocatedProfit = totalAllocatedProfit,
                totalPaidProfit = totalPaidProfit,
                remainingPayableProfit = remainingPayableProfit,
                totalGroupSpent = groupSpent,
                groupLedgerBalance = groupBalance,
                totalWelfareReceived = welfareReceivedTotal,
                totalWelfareSpent = welfareSpent,
                welfareLedgerBalance = welfareBalance,
                approvedRunsCount = approvedPdRuns.size,
                pendingRunsCount = pendingPdRuns.size,
                draftRunsCount = draftPdRuns.size,
                verifiedRunsCount = verifiedPdRuns.size,
                pendingPaymentsCount = pendingPdPayments.size,
                totalPendingPaymentAmount = pendingPdPayments.sumOf { it.amountPaid },
                currentPeriodCode = currentPeriod?.periodCode.orEmpty(),
                currentPeriodTitle = currentPeriod?.title ?: latestRun?.title ?: "Active Accounting Period",
                latestDistributionDate = approvedPdRuns.firstOrNull()?.date ?: latestRun?.date.orEmpty(),
                latestDistributionStatus = latestRun?.workflowStage ?: latestRun?.approvalStatus ?: "READY",
                groupOpeningBalance = 0.0,
                groupTotalMoneyReceived = groupReceivedTotal,
                welfareOpeningBalance = 0.0,
                pendingSyncCount = allSyncStatuses.count { it == ProfitDistributionConstants.SYNC_PENDING },
                conflictSyncCount = allSyncStatuses.count { it == ProfitDistributionConstants.SYNC_CONFLICT },
                pendingNetProfit = pendingPdRuns.sumOf { it.netDistributableProfit },
                pendingGroupAllocation = pendingPdRuns.sumOf { it.groupAllocation },
                pendingShareholderAllocation = pendingPdRuns.sumOf { it.shareholderAllocation },
                pendingWelfareAllocation = pendingPdRuns.sumOf { it.welfareAllocation }
            )

            RsgUiState(
                isInitialized = session.isInitialized,
                isSyncingCloud = session.isSyncingCloud,
                cloudSyncStatus = cloudStatus,
                currentUser = loggedInUser,
                currentModule = safeModule,
                members = core.members,
                fundContributions = syncedFunds,
                investments = core.investments,
                cashEntries = core.cash,
                expenses = core.expenses,
                notices = core.notices,
                groupDocuments = core.documents,
                auditLogs = logs,
                settings = settings,
                unifiedTransactions = unified,
                memberContributions = memberSummaries,
                monthlyReports = monthlyRows,
                totalFund = totalFund,
                totalMemberFund = totalMemberFund,
                totalInvested = totalInvested,
                totalInvestmentReturn = totalInvestmentReturn,
                totalInvestmentProfit = totalInvestmentProfit,
                totalInvestmentLoss = totalInvestmentLoss,
                totalInvestmentWithdrawn = totalInvestmentWithdrawn,
                netInvestmentProfitLoss = netInvestmentProfitLoss,
                activeInvestedCapital = activeInvestedCapital,
                totalRemainingWithProfit = totalRemainingWithProfit,
                totalDirectCashIn = totalCashIn,
                totalDirectCashOut = totalCashOut,
                totalExpense = totalExpense,
                totalVoucherExpense = totalVoucherExpense,
                totalIncome = totalIncome,
                cashBalance = cashBalance,
                activeReceiptDraft = session.activeReceiptDraft,
                pendingAutoEmailReceipt = session.pendingAutoEmailReceipt,
                superAdminVaultUnlocked = session.superAdminVaultUnlocked,
                failedLoginAttempts = session.failedLoginAttempts,
                feedbackMessage = session.feedbackMessage,
                isErrorFeedback = session.isErrorFeedback,
                selectedTheme = session.selectedTheme,
                isAppEntryUnlocked = session.isAppEntryUnlocked,
                appEntryError = session.appEntryError,
                isFingerprintLockEnabled = session.isFingerprintLockEnabled,
                lvCaretakers = activeLvCaretakers,
                lvAnimals = activeLvAnimals,
                lvAgreements = activeLvAgreements,
                lvHealthRecords = activeLvHealth,
                lvExpenses = activeLvExpenses,
                lvSales = activeLvSales,
                lvDistributions = activeLvDists,
                lvHistoryLogs = activeLvLogs,
                livestockDashboard = lvDashSummary,
                animalFinancialSummaries = animalSummaries,
                caretakerFinancialSummaries = caretakerSummaries,
                pdRuns = activePdRuns,
                pdStatements = activePdStatements,
                pdPayments = activePdPayments,
                pdGroupLedger = activePdGroupLedger,
                pdWelfareLedger = activePdWelfareLedger,
                pdPeriods = activePdPeriods,
                pdLedger = activePdLedger,
                pdApprovals = activePdApprovals,
                memberProfitAggregates = memberProfitAggregates,
                pdEligibleInvestmentBasis = session.pdEligibleBasis,
                verifiedAvailableNetProfit = verifiedAvailableNetProfit,
                pdSummary = pdSummary,
                commPresenceMap = commData.presences.associateBy { CommIdHelper.cleanMemberId(it.memberId) },
                commConversations = commData.conversations,
                commMessages = commData.messages,
                commCalls = commData.calls,
                commMeetings = commData.meetings,
                commAttendance = commData.attendance,
                commNotifications = commData.notifications,
                activeConversationId = commLive.activeConversationId,
                activeCallSession = commLive.activeCallSession,
                incomingCallSession = commLive.incomingCallSession,
                callConnectionState = commLive.callConnectionState,
                callDurationSeconds = commLive.callDurationSeconds,
                activeMeetingSession = commLive.activeMeetingSession,
                activeMeetingJoinedAt = commLive.activeMeetingJoinedAt,
                activeMeetingParticipants = commLive.activeMeetingParticipants,
                isCommMicMuted = commLive.isCommMicMuted,
                isCommSpeakerOn = commLive.isCommSpeakerOn,
                isCommCameraEnabled = commLive.isCommCameraEnabled,
                voiceUiState = commLive.voiceUiState
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = RsgUiState()
        )
    }

    fun showFeedback(message: String, isError: Boolean = false) {
        localState.value = localState.value.copy(
            feedbackMessage = message,
            isErrorFeedback = isError
        )
    }

    private fun feedbackForOutcome(
        outcome: CloudWriteOutcome,
        syncedMsg: String,
        localOnlyMsg: String
    ) {
        when {
            outcome.cloudSynced -> showFeedback(syncedMsg, isError = false)
            !outcome.cloudErrorMessage.isNullOrBlank() -> showFeedback(
                "ফোনে সেভ হয়েছে, কিন্তু Cloud Sync হয়নি: ${outcome.cloudErrorMessage}",
                isError = true
            )
            else -> showFeedback(localOnlyMsg, isError = false)
        }
    }

    fun selectTheme(theme: RsgAppTheme) {
        val currentMemberId = uiState.value.currentUser?.memberId
        RsgThemePreferences.setSelectedTheme(getApplication(), theme, currentMemberId)
        localState.value = localState.value.copy(selectedTheme = theme)
        showFeedback("থিম পরিবর্তন করা হয়েছে: ${theme.nameBn}")
    }

    fun clearFeedback() {
        localState.value = localState.value.copy(feedbackMessage = null)
    }

    fun syncCloudNow(forcePull: Boolean = true) {
        viewModelScope.launch {
            val latest = repository.getSettingsOnce()
            val hasFirestore = repository.isFirestoreSignedIn()
            val hasCustomUrl = latest.cloudSyncEnabled && RsgCloudSyncManager.isEndpointConfigured(latest.cloudSyncEndpoint)
            if (!hasFirestore && !hasCustomUrl) {
                showFeedback(
                    "RSG Firestore Live চালু করতে উপরের Cloud আইকন বা Profile > RSG Firestore Live বাটনে ট্যাপ করুন।",
                    isError = false
                )
                return@launch
            }
            localState.value = localState.value.copy(isSyncingCloud = true)
            if (hasFirestore && !repository.hasActiveFirestoreListeners()) {
                firestoreListenersStartedForSession = repository.startFirestoreSync(viewModelScope)
            }
            val ok = repository.syncWithCloudNow(forcePull = forcePull)
            localState.value = localState.value.copy(isSyncingCloud = false)
            val err = uiState.value.cloudSyncStatus.lastError
            if (ok) {
                showFeedback("RSG Firestore Live সিঙ্ক সম্পন্ন হয়েছে! সকল মেম্বারের ফোনে ডেটা আপডেট হয়েছে।")
            } else if (!err.isNullOrBlank()) {
                showFeedback(err, isError = true)
            } else {
                showFeedback("লোকাল স্টোরেজে সংরক্ষিত আছে (ইন্টারনেট সংযোগ পরীক্ষা করুন)।", isError = false)
            }
        }
    }

    fun pushToCloudNow() {
        viewModelScope.launch {
            val latest = repository.getSettingsOnce()
            val hasFirestore = repository.isFirestoreSignedIn()
            val hasCustomUrl = latest.cloudSyncEnabled && RsgCloudSyncManager.isEndpointConfigured(latest.cloudSyncEndpoint)
            if (!hasFirestore && !hasCustomUrl) {
                showFeedback(
                    "RSG Firestore Live চালু করতে উপরের Cloud আইকন বা Profile > RSG Firestore Live বাটনে ট্যাপ করুন।",
                    isError = false
                )
                return@launch
            }
            localState.value = localState.value.copy(isSyncingCloud = true)
            if (hasFirestore && !repository.hasActiveFirestoreListeners()) {
                firestoreListenersStartedForSession = repository.startFirestoreSync(viewModelScope)
            }
            val ok = repository.pushToCloudNow()
            localState.value = localState.value.copy(isSyncingCloud = false)
            val err = uiState.value.cloudSyncStatus.lastError
            if (ok) {
                showFeedback("সকল ডেটা ও পারমিশন ক্লাউডে প্রকাশ করা হয়েছে! সব মেম্বারের ফোনে সাথে সাথে দেখাবে।")
            } else if (!err.isNullOrBlank()) {
                showFeedback(err, isError = true)
            } else {
                showFeedback("ফোনে সেভ হয়েছে। অনলাইন হলেই ক্লাউডে সিঙ্ক হবে।", isError = false)
            }
        }
    }

    fun onGoogleAuthSessionChanged(signedIn: Boolean, notifyOnConnect: Boolean = false) {
        viewModelScope.launch {
            initSeedJob?.join()
            if (signedIn) {
                val ok = if (!repository.hasActiveFirestoreListeners()) {
                    repository.startFirestoreSync(viewModelScope).also {
                        firestoreListenersStartedForSession = it
                    }
                } else {
                    firestoreListenersStartedForSession = true
                    true
                }
                val settings = repository.getSettingsOnce()
                val loggedInId = settings.currentLoggedInMemberId
                if (!loggedInId.isNullOrBlank()) {
                    val member = repository.findMemberForLogin(loggedInId)
                    if (member != null && member.isActive) {
                        repository.updateLinkedMemberId(member.memberId)
                        startCommunicationForMember(member)
                    }
                }
                if (notifyOnConnect) {
                    val err = uiState.value.cloudSyncStatus.lastError
                    if (ok && err.isNullOrBlank()) {
                        showFeedback("RSG Firestore Live সংযুক্ত হয়েছে! এখন সব ডিভাইসে রিয়েল-টাইম সিঙ্ক হবে।")
                    } else {
                        showFeedback(
                            err ?: "Google Sign-In হয়েছে, কিন্তু RSG Firestore Live চালু করা যায়নি।",
                            isError = true
                        )
                    }
                }
            } else {
                firestoreListenersStartedForSession = false
                stopCommunicationForSession(markOffline = false)
                repository.stopLiveCloudListeners(resetStatus = true)
            }
        }
    }

    fun setMembershipCloudAdmin(targetUid: String, makeAdmin: Boolean) {
        viewModelScope.launch {
            val res = repository.setMembershipCloudAdmin(targetUid, makeAdmin)
            if (res.isSuccess) {
                showFeedback(
                    if (makeAdmin) "Cloud Admin অ্যাক্সেস দেওয়া হয়েছে! এই ফোনের পরিবর্তন সবার ফোনে যাবে।"
                    else "Cloud Admin অ্যাক্সেস বাতিল করা হয়েছে (View-only Member)।"
                )
            } else {
                showFeedback(
                    "Cloud Admin আপডেট ব্যর্থ হয়েছে: ${res.exceptionOrNull()?.localizedMessage ?: "Permission denied"}",
                    isError = true
                )
            }
        }
    }

    fun prepareForGoogleSignOut() {
        firestoreListenersStartedForSession = false
        stopCommunicationForSession(markOffline = true)
        repository.stopLiveCloudListeners(resetStatus = true)
    }

    override fun onCleared() {
        firestoreListenersStartedForSession = false
        stopCommunicationForSession(markOffline = true)
        webRtcManager.releaseEngine()
        voiceManager.releaseAll()
        repository.stopLiveCloudListeners()
        super.onCleared()
    }

    fun importBackupJson(jsonString: String) {
        viewModelScope.launch {
            val ok = repository.importFullBackupJson(jsonString)
            if (ok) {
                showFeedback("System database restored & synced across all devices!")
            } else {
                showFeedback("Invalid backup JSON file.", isError = true)
            }
        }
    }

    fun unlockSuperAdminVault() {
        val current = localState.value.superAdminVaultUnlocked
        localState.value = localState.value.copy(
            superAdminVaultUnlocked = !current,
            feedbackMessage = if (!current) "Super Admin Vault Access Unlocked" else "Super Admin Vault Hidden",
            isErrorFeedback = false
        )
    }

    fun resetLoginLockout() {
        localState.value = localState.value.copy(
            failedLoginAttempts = 0,
            feedbackMessage = "Security lockout counter reset.",
            isErrorFeedback = false
        )
    }

    fun login(identifier: String, plainPassword: String) {
        viewModelScope.launch {
            initSeedJob?.join()
            val initialSettings = repository.getSettingsOnce()
            val hasCustomUrl = initialSettings.cloudSyncEnabled && RsgCloudSyncManager.isEndpointConfigured(initialSettings.cloudSyncEndpoint)
            val hasCloud = repository.isFirestoreSignedIn() || hasCustomUrl
            if (repository.isFirestoreSignedIn()) {
                withTimeoutOrNull(4000L) {
                    if (!repository.hasActiveFirestoreListeners()) {
                        firestoreListenersStartedForSession = repository.startFirestoreSync(viewModelScope)
                    } else {
                        repository.syncWithCloudNow(forcePull = true)
                    }
                }
            } else if (hasCustomUrl) {
                withTimeoutOrNull(2500L) {
                    repository.syncWithCloudNow(forcePull = true)
                }
            }

            val settings = repository.getSettingsOnce()
            if (settings.loginProtectionEnabled && localState.value.failedLoginAttempts >= settings.maxLoginAttempts) {
                showFeedback(
                    "Login temporarily locked after ${settings.maxLoginAttempts} failed attempts. Tap 'Reset Lock' below to verify.",
                    isError = true
                )
                return@launch
            }

            if (identifier.isBlank() || plainPassword.isBlank()) {
                showFeedback("Please enter both Member ID / Username and Password.", isError = true)
                return@launch
            }

            val member = repository.findMemberForLogin(identifier.trim())
            if (member == null) {
                localState.value = localState.value.copy(
                    failedLoginAttempts = localState.value.failedLoginAttempts + 1
                )
                showFeedback("Account not found for '$identifier'. Check your Member ID or Username.", isError = true)
                return@launch
            }

            if (!member.isActive) {
                showFeedback("Account ${member.memberId} is currently disabled. Contact Super Admin or Member Admin.", isError = true)
                return@launch
            }

            val passwordValid = SecurityUtils.verifyPassword(plainPassword, member.passwordHash) ||
                (member.assignedPasswordPlain.isNotBlank() && plainPassword.trim() == member.assignedPasswordPlain) ||
                (member.passwordHash.isBlank() && (
                    (member.userRole == UserRole.SUPER_ADMIN && plainPassword.trim() == "super123") ||
                    (member.userRole == UserRole.MEMBER_ADMIN && plainPassword.trim() == "admin123") ||
                    (member.userRole == UserRole.FINANCE_ADMIN && plainPassword.trim() == "finance123") ||
                    (member.userRole == UserRole.MEMBER && plainPassword.trim() == "member123")
                ))

            if (!passwordValid) {
                val attempts = localState.value.failedLoginAttempts + 1
                localState.value = localState.value.copy(failedLoginAttempts = attempts)
                showFeedback("Invalid password. Please verify your credentials.", isError = true)
                return@launch
            }

            repository.saveSettings(settings.copy(currentLoggedInMemberId = member.memberId), syncToCloud = false)
            repository.updateLinkedMemberId(member.memberId)
            startCommunicationForMember(member)
            if (hasCloud) {
                viewModelScope.launch {
                    repository.syncWithCloudNow(forcePull = false)
                }
            }
            repository.logAction(
                actor = member,
                action = "${member.userRole.displayName} signed in.",
                module = "SECURITY",
                details = "${member.name} (${member.memberId}) authenticated into RSG Business Manager"
            )
            val userTheme = RsgThemePreferences.getSelectedTheme(getApplication(), member.memberId)
            val userFpEnabled = RsgBiometricManager.isFingerprintEnabledForMember(getApplication(), member.memberId)
            localState.value = localState.value.copy(
                currentModule = AppModule.HOME,
                failedLoginAttempts = 0,
                selectedTheme = userTheme,
                isAppEntryUnlocked = member.appEntryPassword.isBlank(),
                appEntryError = null,
                isFingerprintLockEnabled = userFpEnabled,
                feedbackMessage = "Welcome, ${member.name} (${member.userRole.displayName})",
                isErrorFeedback = false
            )
            consumePendingCommIntentIfReady(member)
        }
    }

    fun logout() {
        viewModelScope.launch {
            val actor = uiState.value.currentUser
            stopCommunicationForSession(markOffline = true, actorOverride = actor)
            val settings = repository.getSettingsOnce()
            repository.saveSettings(settings.copy(currentLoggedInMemberId = null), syncToCloud = false)
            repository.updateLinkedMemberId(null)
            if (actor != null) {
                repository.logAction(
                    actor = actor,
                    action = "${actor.userRole.displayName} signed out.",
                    module = "SECURITY",
                    details = "${actor.name} (${actor.memberId}) ended session"
                )
            }
            val defaultTheme = RsgThemePreferences.getSelectedTheme(getApplication(), null)
            localState.value = localState.value.copy(
                currentModule = AppModule.HOME,
                superAdminVaultUnlocked = false,
                selectedTheme = defaultTheme,
                isAppEntryUnlocked = false,
                appEntryError = null,
                isFingerprintLockEnabled = false,
                feedbackMessage = "Signed out safely.",
                isErrorFeedback = false
            )
        }
    }

    fun unlockAppEntry(enteredPassword: String) {
        val current = uiState.value.currentUser ?: return
        val expected = current.appEntryPassword
        if (expected.isBlank() || enteredPassword.trim() == expected) {
            localState.value = localState.value.copy(
                isAppEntryUnlocked = true,
                appEntryError = null
            )
            consumePendingCommIntentIfReady(current, unlockedOverride = true)
        } else {
            localState.value = localState.value.copy(
                appEntryError = "ভুল অ্যাপ এন্ট্রি পাসওয়ার্ড! অনুগ্রহ করে সঠিক পাসওয়ার্ড দিন।"
            )
        }
    }

    fun unlockAppEntryWithFingerprint() {
        val current = uiState.value.currentUser ?: return
        if (current.memberId.isNotBlank()) {
            localState.value = localState.value.copy(
                isAppEntryUnlocked = true,
                appEntryError = null
            )
            consumePendingCommIntentIfReady(current, unlockedOverride = true)
        }
    }

    fun setAppEntryError(message: String) {
        localState.value = localState.value.copy(appEntryError = message)
    }

    fun lockAppEntryIfConfigured() {
        val current = uiState.value.currentUser ?: return
        if (current.appEntryPassword.isNotBlank()) {
            localState.value = localState.value.copy(
                isAppEntryUnlocked = false,
                appEntryError = null
            )
        }
    }

    fun navigateTo(module: AppModule) {
        val state = uiState.value
        val user = state.currentUser ?: return
        val effectiveModules = user.effectiveAllowedModules(state.settings)
        if (module !in effectiveModules) {
            showFeedback("Access denied: ${user.userRole.displayName} does not have permission for ${module.title}.", isError = true)
            return
        }
        localState.value = localState.value.copy(currentModule = module)
    }

    // Member CRUD
    fun generateNextMemberId(): String {
        val maxNum = uiState.value.members.mapNotNull { m ->
            m.memberId.removePrefix("RSG-").toIntOrNull()
        }.maxOrNull() ?: 6
        return "RSG-%03d".format(maxNum + 1)
    }

    fun addMember(
        memberId: String,
        username: String,
        name: String,
        mobile: String,
        email: String,
        role: UserRole,
        status: String,
        plainPassword: String,
        avatarColorHex: String,
        photoPath: String?,
        customModulesCsv: String = "",
        canManageMembersOverride: Boolean? = null,
        canManageFinanceOverride: Boolean? = null,
        canManageNoticesOverride: Boolean? = null
    ) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canManageMembers) {
            showFeedback("Unauthorized to add members.", isError = true)
            return
        }
        val cleanMemberId = memberId.trim().uppercase()
        val cleanName = name.trim()
        if (cleanMemberId.isBlank() || cleanName.isBlank()) {
            showFeedback("সঠিক Member ID এবং মেম্বারের নাম লিখুন।", isError = true)
            return
        }
        viewModelScope.launch {
            val existingById = repository.getMemberByMemberId(cleanMemberId)
            if (existingById != null) {
                showFeedback("Member ID '$cleanMemberId' already exists.", isError = true)
                return@launch
            }
            val cleanUsername = username.trim().removePrefix("@").trim().ifBlank { cleanMemberId.lowercase() }
            val existingByUsername = repository.getMemberByUsername(cleanUsername)
            if (existingByUsername != null) {
                showFeedback("Username '@$cleanUsername' is already used by ${existingByUsername.memberId}.", isError = true)
                return@launch
            }
            val safeRole = if (actor.userRole != UserRole.SUPER_ADMIN && role == UserRole.SUPER_ADMIN) {
                UserRole.MEMBER
            } else {
                role
            }
            val finalPlainPassword = plainPassword.trim().ifBlank {
                when (safeRole) {
                    UserRole.SUPER_ADMIN -> "super123"
                    UserRole.MEMBER_ADMIN -> "admin123"
                    UserRole.FINANCE_ADMIN -> "finance123"
                    UserRole.MEMBER -> "member123"
                }
            }
            val newMember = MemberEntity(
                memberId = cleanMemberId,
                username = cleanUsername,
                name = cleanName,
                mobile = mobile.trim(),
                email = email.trim(),
                role = safeRole.name,
                status = status,
                passwordHash = SecurityUtils.hashPassword(finalPlainPassword),
                assignedPasswordPlain = finalPlainPassword,
                avatarColorHex = avatarColorHex,
                photoPath = photoPath,
                joinDate = SecurityUtils.currentDateString(),
                customModulesCsv = customModulesCsv,
                canManageMembersOverride = canManageMembersOverride,
                canManageFinanceOverride = canManageFinanceOverride,
                canManageNoticesOverride = canManageNoticesOverride
            )
            val outcome = repository.addMember(newMember, actor)
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "Member ${newMember.name} (${newMember.memberId}) added & synced across all devices!",
                localOnlyMsg = "Member ${newMember.name} (${newMember.memberId}) ফোনে যোগ হয়েছে (Cloud চালু হলে সিঙ্ক হবে)।"
            )
        }
    }

    fun updateMember(
        existing: MemberEntity,
        name: String,
        username: String,
        mobile: String,
        email: String,
        role: UserRole,
        status: String,
        newPlainPassword: String?,
        avatarColorHex: String,
        photoPath: String?,
        customModulesCsv: String = existing.customModulesCsv,
        canManageMembersOverride: Boolean? = existing.canManageMembersOverride,
        canManageFinanceOverride: Boolean? = existing.canManageFinanceOverride,
        canManageNoticesOverride: Boolean? = existing.canManageNoticesOverride,
        canViewAuditLogOverride: Boolean? = existing.canViewAuditLogOverride
    ) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canManageMembers && !actor.memberId.equals(existing.memberId, ignoreCase = true)) {
            showFeedback("Unauthorized to edit this member.", isError = true)
            return
        }
        if (name.isBlank()) {
            showFeedback("মেম্বারের নাম খালি রাখা যাবে না।", isError = true)
            return
        }
        viewModelScope.launch {
            val cleanNewPass = newPlainPassword?.trim()
            val updatedPasswordHash = if (!cleanNewPass.isNullOrBlank()) {
                SecurityUtils.hashPassword(cleanNewPass)
            } else {
                existing.passwordHash
            }
            val updatedPasswordPlain = if (!cleanNewPass.isNullOrBlank()) {
                cleanNewPass
            } else {
                existing.assignedPasswordPlain
            }
            val safeRole = if (actor.userRole == UserRole.SUPER_ADMIN) {
                role.name
            } else if (state.canManageMembers && existing.userRole != UserRole.SUPER_ADMIN && role != UserRole.SUPER_ADMIN) {
                role.name
            } else {
                existing.role
            }
            val roleChanged = !safeRole.equals(existing.role, ignoreCase = true)
            val finalCustomCsv = if (roleChanged && customModulesCsv == existing.customModulesCsv) "" else customModulesCsv
            val finalManageMembers = if (roleChanged && canManageMembersOverride == existing.canManageMembersOverride) null else canManageMembersOverride
            val finalManageFinance = if (roleChanged && canManageFinanceOverride == existing.canManageFinanceOverride) null else canManageFinanceOverride
            val finalManageNotices = if (roleChanged && canManageNoticesOverride == existing.canManageNoticesOverride) null else canManageNoticesOverride

            val updated = existing.copy(
                name = name.trim(),
                username = username.trim().removePrefix("@").trim().ifBlank { existing.username },
                mobile = mobile.trim(),
                email = email.trim(),
                role = safeRole,
                status = status,
                passwordHash = updatedPasswordHash,
                assignedPasswordPlain = updatedPasswordPlain,
                avatarColorHex = avatarColorHex,
                photoPath = photoPath,
                customModulesCsv = finalCustomCsv,
                canManageMembersOverride = finalManageMembers,
                canManageFinanceOverride = finalManageFinance,
                canManageNoticesOverride = finalManageNotices,
                canViewAuditLogOverride = canViewAuditLogOverride
            )
            val outcome = repository.updateMember(
                member = updated,
                oldName = existing.name,
                actor = actor,
                actionSummary = "${actor.userRole.displayName} updated ${updated.name} (${updated.userRole.displayName})."
            )
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "Updated ${updated.name} (${updated.memberId}) across the entire app & cloud!",
                localOnlyMsg = "${updated.name} (${updated.memberId}) ফোনে আপডেট হয়েছে।"
            )
        }
    }

    fun updateRolePermissions(
        targetRole: UserRole,
        modules: Set<AppModule>,
        canManageMembers: Boolean,
        canManageFinance: Boolean,
        canManageNotices: Boolean
    ) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (actor.userRole != UserRole.SUPER_ADMIN && AppModule.SETTINGS !in state.allowedModules) {
            showFeedback("Only Super Admin can change role-wide permissions.", isError = true)
            return
        }
        viewModelScope.launch {
            val s = repository.getSettingsOnce()
            val syncedModules = modules.toMutableSet().apply {
                add(AppModule.HOME)
                add(AppModule.INVESTMENT)
                add(AppModule.LIVESTOCK)
                add(AppModule.RECEIPT)
                add(AppModule.DOCUMENT)
                add(AppModule.PROFILE)
                if (canManageMembers) add(AppModule.GROUP)
                if (canManageFinance) {
                    add(AppModule.FUND)
                    add(AppModule.INVESTMENT)
                    add(AppModule.LIVESTOCK)
                    add(AppModule.RECEIPT)
                    add(AppModule.DOCUMENT)
                    add(AppModule.CASH)
                    add(AppModule.EXPENSE)
                    add(AppModule.TRANSACTION)
                    add(AppModule.REPORTS)
                }
                if (canManageNotices) add(AppModule.NOTICE)
            }
            val csv = AppModule.toCsv(syncedModules)
            val updated = when (targetRole) {
                UserRole.MEMBER_ADMIN -> s.copy(
                    memberAdminModulesCsv = csv,
                    memberAdminCanManageMembers = canManageMembers,
                    memberAdminCanManageFinance = canManageFinance,
                    memberAdminCanManageNotices = canManageNotices
                )
                UserRole.FINANCE_ADMIN -> s.copy(
                    financeAdminModulesCsv = csv,
                    financeAdminCanManageMembers = canManageMembers,
                    financeAdminCanManageFinance = canManageFinance,
                    financeAdminCanManageNotices = canManageNotices
                )
                UserRole.MEMBER -> s.copy(
                    memberModulesCsv = csv,
                    memberCanManageMembers = canManageMembers,
                    memberCanManageFinance = canManageFinance,
                    memberCanManageNotices = canManageNotices
                )
                UserRole.SUPER_ADMIN -> s
            }
            val outcome = repository.saveSettings(updated, syncToCloud = true)
            repository.logAction(
                actor = actor,
                action = "${actor.userRole.displayName} updated permissions for ${targetRole.displayName}.",
                module = "SECURITY",
                details = "Modules: $csv | Members:$canManageMembers, Finance:$canManageFinance, Notice:$canManageNotices"
            )
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "Updated ${targetRole.displayName} permissions across the entire app & cloud!",
                localOnlyMsg = "${targetRole.displayName} পারমিশন ফোনে সেভ হয়েছে।"
            )
        }
    }

    fun resetRolePermissionsToDefaults() {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canManageSecurity) {
            showFeedback("Unauthorized to reset role permissions.", isError = true)
            return
        }
        viewModelScope.launch {
            val s = repository.getSettingsOnce()
            val defaults = AppSettingsEntity()
            val updated = s.copy(
                memberAdminModulesCsv = defaults.memberAdminModulesCsv,
                financeAdminModulesCsv = defaults.financeAdminModulesCsv,
                memberModulesCsv = defaults.memberModulesCsv,
                memberAdminCanManageMembers = defaults.memberAdminCanManageMembers,
                memberAdminCanManageFinance = defaults.memberAdminCanManageFinance,
                memberAdminCanManageNotices = defaults.memberAdminCanManageNotices,
                financeAdminCanManageMembers = defaults.financeAdminCanManageMembers,
                financeAdminCanManageFinance = defaults.financeAdminCanManageFinance,
                financeAdminCanManageNotices = defaults.financeAdminCanManageNotices,
                memberCanManageMembers = defaults.memberCanManageMembers,
                memberCanManageFinance = defaults.memberCanManageFinance,
                memberCanManageNotices = defaults.memberCanManageNotices
            )
            val outcome = repository.saveSettings(updated, syncToCloud = true)
            repository.logAction(
                actor = actor,
                action = "${actor.userRole.displayName} reset role permissions to defaults.",
                module = "SECURITY",
                details = "All role permissions restored to standard RSG configuration"
            )
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "Role permissions reset to defaults & synced across all phones!",
                localOnlyMsg = "Role permissions ফোনে রিসেট হয়েছে।"
            )
        }
    }

    fun toggleMemberStatus(member: MemberEntity) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canManageMembers) {
            showFeedback("Unauthorized action.", isError = true)
            return
        }
        if (member.memberId.equals(actor.memberId, ignoreCase = true)) {
            showFeedback("You cannot disable your own active session account.", isError = true)
            return
        }
        if (member.userRole == UserRole.SUPER_ADMIN && actor.userRole != UserRole.SUPER_ADMIN) {
            showFeedback("Only Super Admin can modify a Super Admin account.", isError = true)
            return
        }
        viewModelScope.launch {
            val newStatus = if (member.isActive) "DISABLED" else "ACTIVE"
            val updated = member.copy(status = newStatus)
            val outcome = repository.updateMember(
                member = updated,
                oldName = member.name,
                actor = actor,
                actionSummary = "${actor.userRole.displayName} ${if (newStatus == "ACTIVE") "enabled" else "disabled"} member ${member.name}."
            )
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "${member.name} is now $newStatus (synced to cloud).",
                localOnlyMsg = "${member.name} এখন $newStatus (ফোনে সংরক্ষিত)।"
            )
        }
    }

    fun deleteMember(member: MemberEntity) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canManageMembers) {
            showFeedback("Unauthorized to delete members.", isError = true)
            return
        }
        if (member.memberId.equals(actor.memberId, ignoreCase = true)) {
            showFeedback("You cannot delete your own active account.", isError = true)
            return
        }
        if (member.userRole == UserRole.SUPER_ADMIN && actor.userRole != UserRole.SUPER_ADMIN) {
            showFeedback("Admin cannot delete a Super Admin.", isError = true)
            return
        }
        viewModelScope.launch {
            val outcome = repository.deleteMember(member, actor)
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "Deleted member ${member.name} (${member.memberId}) & synced to cloud.",
                localOnlyMsg = "Deleted member ${member.name} (${member.memberId}) locally."
            )
        }
    }

    // Fund Contributions CRUD (with Automatic Receipt & Gmail/Email Dispatch)
    fun addFundContribution(
        member: MemberEntity,
        amount: Double,
        date: String,
        description: String
    ) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canManageFinance && !state.canEditInvestmentAndReceipt) {
            showFeedback("You do not have permission to add fund contributions.", isError = true)
            return
        }
        if (amount <= 0.0) {
            showFeedback("সঠিক জমার পরিমাণ (> 0) লিখুন।", isError = true)
            return
        }
        viewModelScope.launch {
            val cleanDate = date.ifBlank { SecurityUtils.currentDateString() }
            val cleanDesc = description.trim().ifBlank { "Group Fund Contribution" }
            val issuedByStr = "${actor.name} (${actor.userRole.displayName})"
            val entry = FundContributionEntity(
                memberId = member.memberId,
                memberName = member.name,
                amount = amount,
                date = cleanDate,
                description = cleanDesc,
                addedBy = issuedByStr
            )
            val outcome = repository.addFundContribution(entry, actor)

            val autoReceipt = OfficialReceiptData(
                receiptNumber = "RSG-RCPT-FND-${System.currentTimeMillis() % 100000}",
                date = cleanDate,
                recipientName = member.name,
                memberId = member.memberId,
                recipientEmail = member.email,
                mobile = member.mobile,
                receiptCategory = "Group Fund Deposit (টাকা জমা)",
                paymentMethod = "Verified Fund Deposit",
                amount = amount,
                projectOrReference = "Monthly / Capital Group Fund (${member.memberId})",
                description = cleanDesc,
                issuedBy = issuedByStr,
                status = "VERIFIED",
                isIncomeFlow = true
            )

            repository.logAction(
                actor = actor,
                action = "Auto-Receipt generated & dispatched to ${member.email.ifBlank { member.name }}",
                module = "RECEIPT",
                details = "Receipt ${autoReceipt.receiptNumber} for ${member.name} (${member.memberId}) • Amount: ${state.settings.currencySymbol}$amount"
            )

            val fbMsg = when {
                !outcome.cloudErrorMessage.isNullOrBlank() ->
                    "জমা ফোনে সেভ হয়েছে, কিন্তু Cloud Sync হয়নি: ${outcome.cloudErrorMessage}"
                outcome.cloudSynced ->
                    "Deposit saved & synced! Auto-Receipt PDF prepared & sending to ${member.email.ifBlank { member.name }}'s Gmail..."
                else ->
                    "Deposit saved locally & Auto-Receipt PDF prepared (Cloud চালু করতে Google Connect করুন)।"
            }

            localState.value = localState.value.copy(
                activeReceiptDraft = autoReceipt,
                pendingAutoEmailReceipt = autoReceipt,
                feedbackMessage = fbMsg,
                isErrorFeedback = !outcome.cloudErrorMessage.isNullOrBlank()
            )

            // Dispatch cloud auto-receipt notification asynchronously without blocking local save
            viewModelScope.launch {
                com.example.data.PhoneDownloadManager.dispatchAutoReceiptCloudNotification(
                    receipt = autoReceipt,
                    currencySymbol = state.settings.currencySymbol
                )
            }
        }
    }

    fun clearPendingAutoEmailReceipt() {
        localState.value = localState.value.copy(pendingAutoEmailReceipt = null)
    }

    fun updateFundContribution(
        existing: FundContributionEntity,
        member: MemberEntity,
        amount: Double,
        date: String,
        description: String
    ) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canManageFinance && !state.canEditInvestmentAndReceipt) return
        if (amount <= 0.0) {
            showFeedback("সঠিক জমার পরিমাণ (> 0) লিখুন।", isError = true)
            return
        }
        viewModelScope.launch {
            val updated = existing.copy(
                memberId = member.memberId,
                memberName = member.name,
                amount = amount,
                date = date.ifBlank { existing.date },
                description = description.trim()
            )
            val outcome = repository.updateFundContribution(updated, actor)
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "Fund contribution updated & synced!",
                localOnlyMsg = "Fund contribution ফোনে আপডেট হয়েছে।"
            )
        }
    }

    fun deleteFundContribution(contribution: FundContributionEntity) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canManageFinance && !state.canEditInvestmentAndReceipt) return
        viewModelScope.launch {
            val outcome = repository.deleteFundContribution(contribution, actor)
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "Fund contribution deleted & synced.",
                localOnlyMsg = "Fund contribution ফোনে মুছে ফেলা হয়েছে।"
            )
        }
    }

    // Investment Portfolio CRUD (Restricted to the 3 Admins: Super Admin, Member Admin, Finance Admin)
    fun generateNextInvestmentCode(): String {
        val maxNum = uiState.value.investments.mapNotNull { inv ->
            inv.projectCode.removePrefix("RSG-INV-").removePrefix("INV-").toIntOrNull()
        }.maxOrNull() ?: 3
        return "RSG-INV-%03d".format(maxNum + 1)
    }

    fun addInvestment(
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
    ) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canEditInvestmentAndReceipt) {
            showFeedback("Only Super Admin, Member Admin & Finance Admin can add investments. Members have view-only access.", isError = true)
            return
        }
        if (title.isBlank() || investedAmount <= 0.0) {
            showFeedback("অনুগ্রহ করে প্রজেক্টের নাম ও সঠিক বিনিয়োগ পরিমাণ (> 0) লিখুন।", isError = true)
            return
        }
        viewModelScope.launch {
            val finalCode = projectCode.trim().uppercase().ifBlank { generateNextInvestmentCode() }
            val currency = state.settings.currencySymbol
            val cleanProfit = returnedAmount.coerceAtLeast(0.0)
            val inv = InvestmentEntity(
                projectCode = finalCode,
                title = title.trim(),
                category = category.trim().ifBlank { "Business Project" },
                investedAmount = investedAmount,
                expectedReturnRate = expectedReturnRate,
                returnedAmount = cleanProfit,
                profitAmount = cleanProfit,
                lossAmount = 0.0,
                withdrawnAmount = 0.0,
                startDate = startDate.ifBlank { SecurityUtils.currentDateString() },
                maturityDate = maturityDate.trim(),
                managedBy = managedBy.trim().ifBlank { actor.name },
                status = status.ifBlank { "ACTIVE" },
                description = description.trim().ifBlank { "RSG Group Investment in ${title.trim()}" },
                addedBy = "${actor.name} (${actor.userRole.displayName})"
            )
            val outcome = repository.addInvestment(inv, actor)
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "বিনিয়োগ '${inv.title}' যোগ ও সিঙ্ক হয়েছে! ক্যাশ ব্যালেন্স থেকে ${SecurityUtils.formatCurrency(investedAmount, currency)} কেটে নেওয়া হয়েছে।",
                localOnlyMsg = "বিনিয়োগ '${inv.title}' ফোনে যোগ হয়েছে। ক্যাশ ব্যালেন্স থেকে ${SecurityUtils.formatCurrency(investedAmount, currency)} কেটে নেওয়া হয়েছে।"
            )
        }
    }

    fun updateInvestment(
        existing: InvestmentEntity,
        projectCode: String,
        title: String,
        category: String,
        investedAmount: Double,
        expectedReturnRate: Double,
        @Suppress("UNUSED_PARAMETER") returnedAmount: Double,
        startDate: String,
        maturityDate: String,
        managedBy: String,
        status: String,
        description: String
    ) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canEditInvestmentAndReceipt) {
            showFeedback("Only Super Admin, Member Admin & Finance Admin can edit investments.", isError = true)
            return
        }
        if (title.isBlank() || investedAmount <= 0.0) {
            showFeedback("অনুগ্রহ করে প্রজেক্টের নাম ও সঠিক বিনিয়োগ পরিমাণ (> 0) লিখুন।", isError = true)
            return
        }
        viewModelScope.launch {
            val preservedProfit = existing.effectiveProfitAmount
            val syncedReturn = preservedProfit + existing.withdrawnAmount
            val updated = existing.copy(
                projectCode = projectCode.trim().uppercase().ifBlank { existing.projectCode },
                title = title.trim(),
                category = category.trim(),
                investedAmount = investedAmount,
                expectedReturnRate = expectedReturnRate,
                returnedAmount = syncedReturn,
                profitAmount = preservedProfit,
                startDate = startDate.ifBlank { existing.startDate },
                maturityDate = maturityDate.trim(),
                managedBy = managedBy.trim(),
                status = status,
                description = description.trim()
            )
            val outcome = repository.updateInvestment(updated, actor)
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "Investment '${updated.title}' updated & synced across all devices!",
                localOnlyMsg = "Investment '${updated.title}' ফোনে আপডেট হয়েছে।"
            )
        }
    }

    fun recordInvestmentProfitLoss(
        investment: InvestmentEntity,
        isProfit: Boolean,
        amount: Double,
        date: String,
        note: String
    ) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canEditInvestmentAndReceipt) {
            showFeedback("Only Super Admin, Member Admin & Finance Admin can record Profit/Loss.", isError = true)
            return
        }
        if (amount <= 0.0) {
            showFeedback("সঠিক লাভ বা ক্ষতির পরিমাণ লিখুন।", isError = true)
            return
        }
        viewModelScope.launch {
            val currency = state.settings.currencySymbol
            val cleanDate = date.ifBlank { SecurityUtils.currentDateString() }
            val baseProfit = investment.effectiveProfitAmount
            val newProfit = if (isProfit) baseProfit + amount else baseProfit
            val newLoss = if (!isProfit) investment.lossAmount + amount else investment.lossAmount
            val newReturned = newProfit + investment.withdrawnAmount
            val newStatus = if (isProfit && investment.status != "COMPLETED") "PROFIT_SHARED" else investment.status
            val noteSuffix = note.trim().takeIf { it.isNotEmpty() }?.let {
                val tag = if (isProfit) "লাভ +${SecurityUtils.formatCurrency(amount, currency)}" else "ক্ষতি -${SecurityUtils.formatCurrency(amount, currency)}"
                "${investment.description} | [$cleanDate $tag: $it]"
            } ?: investment.description

            val updated = investment.copy(
                profitAmount = newProfit,
                lossAmount = newLoss,
                returnedAmount = newReturned,
                status = newStatus,
                description = noteSuffix
            )
            val actionText = if (isProfit) {
                "${actor.userRole.displayName} recorded Profit on ${investment.projectCode}."
            } else {
                "${actor.userRole.displayName} recorded Loss on ${investment.projectCode}."
            }
            val detailsText = "${investment.projectCode} (${investment.title}): " +
                (if (isProfit) "Profit +$amount recorded (not added to Cash Balance)" else "Loss -$amount recorded") +
                if (note.isNotBlank()) " • Note: ${note.trim()}" else ""
            val outcome = repository.updateInvestment(
                investment = updated,
                actor = actor,
                customAction = actionText,
                customDetails = detailsText
            )
            val fb = if (isProfit) {
                "লাভ ${SecurityUtils.formatCurrency(amount, currency)} যোগ ও সিঙ্ক হয়েছে! (ক্যাশ ব্যালেন্সে যোগ করা হয়নি)"
            } else {
                "ক্ষতি ${SecurityUtils.formatCurrency(amount, currency)} সংরক্ষণ ও সিঙ্ক করা হয়েছে।"
            }
            val localFb = if (isProfit) {
                "লাভ ${SecurityUtils.formatCurrency(amount, currency)} ফোনে যোগ হয়েছে!"
            } else {
                "ক্ষতি ${SecurityUtils.formatCurrency(amount, currency)} ফোনে সংরক্ষণ করা হয়েছে।"
            }
            feedbackForOutcome(outcome, syncedMsg = fb, localOnlyMsg = localFb)
        }
    }

    fun withdrawInvestment(
        investment: InvestmentEntity,
        amount: Double,
        markCompleted: Boolean,
        date: String,
        note: String
    ) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canEditInvestmentAndReceipt) {
            showFeedback("Only Super Admin, Member Admin & Finance Admin can record withdrawals.", isError = true)
            return
        }
        if (amount <= 0.0) {
            showFeedback("সঠিক ফেরতের পরিমাণ লিখুন।", isError = true)
            return
        }
        val maxWithdrawable = investment.remainingWithProfit
        if (amount > maxWithdrawable + 0.009) {
            showFeedback(
                "সর্বোচ্চ ${SecurityUtils.formatCurrency(maxWithdrawable, state.settings.currencySymbol)} পর্যন্ত ফেরত নেওয়া যাবে।",
                isError = true
            )
            return
        }
        viewModelScope.launch {
            val currency = state.settings.currencySymbol
            val cleanDate = date.ifBlank { SecurityUtils.currentDateString() }
            val baseProfit = investment.effectiveProfitAmount
            val newWithdrawn = investment.withdrawnAmount + amount
            val newReturned = baseProfit + newWithdrawn
            val remaining = (investment.investedAmount - investment.lossAmount - newWithdrawn).coerceAtLeast(0.0)
            val newStatus = if (markCompleted || remaining <= 0.0) "COMPLETED" else investment.status
            val noteSuffix = note.trim().takeIf { it.isNotEmpty() }?.let {
                "${investment.description} | [$cleanDate ফেরত +${SecurityUtils.formatCurrency(amount, currency)}: $it]"
            } ?: investment.description

            val updated = investment.copy(
                profitAmount = baseProfit,
                withdrawnAmount = newWithdrawn,
                returnedAmount = newReturned,
                status = newStatus,
                description = noteSuffix
            )
            val outcome = repository.updateInvestment(
                investment = updated,
                actor = actor,
                customAction = "${actor.userRole.displayName} withdrew investment funds (${investment.projectCode}).",
                customDetails = "${investment.projectCode} (${investment.title}): Withdrawn +$amount returned to Cash Balance (Total Withdrawn: $newWithdrawn, Remaining: $remaining)" +
                    if (note.isNotBlank()) " • Note: ${note.trim()}" else ""
            )
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "ফেরত ${SecurityUtils.formatCurrency(amount, currency)} ড্যাশবোর্ড ক্যাশ ব্যালেন্সে এড ও সিঙ্ক হয়েছে!",
                localOnlyMsg = "ফেরত ${SecurityUtils.formatCurrency(amount, currency)} ফোনে ক্যাশ ব্যালেন্সে এড হয়েছে।"
            )
        }
    }

    fun deleteInvestment(investment: InvestmentEntity) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canEditInvestmentAndReceipt) {
            showFeedback("Only Admins can delete investment records.", isError = true)
            return
        }
        viewModelScope.launch {
            val outcome = repository.deleteInvestment(investment, actor)
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "Investment '${investment.title}' removed & synced.",
                localOnlyMsg = "Investment '${investment.title}' ফোনে মুছে ফেলা হয়েছে।"
            )
        }
    }

    // Group Documents (PDF & Document Vault) CRUD — Strictly 3 Admins can Add/Edit/Delete; Members View-Only
    fun generateNextDocumentCode(): String {
        val docs = uiState.value.groupDocuments
        val maxNum = docs.mapNotNull {
            it.documentCode.removePrefix("RSG-DOC-").toIntOrNull()
        }.maxOrNull() ?: 0
        return "RSG-DOC-%03d".format(maxNum + 1)
    }

    fun addGroupDocument(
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
    ) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canManageDocuments) {
            showFeedback("Only Super Admin, Member Admin & Finance Admin can add documents.", isError = true)
            return
        }
        if (title.isBlank()) {
            showFeedback("Document title is required.", isError = true)
            return
        }
        viewModelScope.launch {
            val code = documentCode.trim().uppercase().ifBlank { generateNextDocumentCode() }
            val cleanFileName = fileName.trim().ifBlank {
                "${title.trim().replace("[^A-Za-z0-9_-]".toRegex(), "_").take(28)}.pdf"
            }.let { if (it.endsWith(".pdf", ignoreCase = true)) it else "$it.pdf" }

            val doc = GroupDocumentEntity(
                documentCode = code,
                title = title.trim(),
                category = category.trim().ifBlank { "General Document" },
                fileName = cleanFileName,
                fileSizeLabel = fileSizeLabel.ifBlank { "Official A4 PDF" },
                description = description.trim().ifBlank { "Official Rising Star Group (RSG) document & record." },
                localPdfPath = localPdfPath,
                pdfBase64 = pdfBase64,
                uploadDate = uploadDate.ifBlank { SecurityUtils.currentDateString() },
                uploadedBy = "${actor.name} (${actor.userRole.displayName})",
                isImportant = isImportant
            )
            val outcome = repository.addGroupDocument(doc, actor)
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "Document '${doc.title}' (${doc.fileName}) added & synced across all devices!",
                localOnlyMsg = "Document '${doc.title}' ফোনে সেভ হয়েছে।"
            )
        }
    }

    fun updateGroupDocument(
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
    ) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canManageDocuments) {
            showFeedback("Only Super Admin, Member Admin & Finance Admin can edit documents.", isError = true)
            return
        }
        if (title.isBlank()) {
            showFeedback("Document title is required.", isError = true)
            return
        }
        viewModelScope.launch {
            val cleanFileName = fileName.trim().ifBlank { existing.fileName }
                .let { if (it.endsWith(".pdf", ignoreCase = true)) it else "$it.pdf" }
            val updated = existing.copy(
                documentCode = documentCode.trim().uppercase().ifBlank { existing.documentCode },
                title = title.trim(),
                category = category.trim().ifBlank { existing.category },
                fileName = cleanFileName,
                fileSizeLabel = fileSizeLabel.ifBlank { existing.fileSizeLabel },
                description = description.trim(),
                localPdfPath = localPdfPath.ifBlank { existing.localPdfPath },
                pdfBase64 = pdfBase64.ifBlank { existing.pdfBase64 },
                uploadDate = uploadDate.ifBlank { existing.uploadDate },
                isImportant = isImportant
            )
            val outcome = repository.updateGroupDocument(updated, actor)
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "Document '${updated.title}' updated & synced!",
                localOnlyMsg = "Document '${updated.title}' ফোনে আপডেট হয়েছে।"
            )
        }
    }

    fun deleteGroupDocument(document: GroupDocumentEntity) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canManageDocuments) {
            showFeedback("Only Super Admin, Member Admin & Finance Admin can delete documents.", isError = true)
            return
        }
        viewModelScope.launch {
            val outcome = repository.deleteGroupDocument(document, actor)
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "Document '${document.title}' deleted & synced.",
                localOnlyMsg = "Document '${document.title}' ফোনে মুছে ফেলা হয়েছে।"
            )
        }
    }

    // Official Receipt Helpers
    fun openReceiptForInvestment(investment: InvestmentEntity) {
        val state = uiState.value
        val actor = state.currentUser
        val draft = OfficialReceiptData(
            receiptNumber = "RSG-RCPT-${investment.projectCode}-${(abs(investment.id % 1000L) + 100L)}",
            date = investment.startDate,
            recipientName = investment.managedBy,
            memberId = investment.projectCode,
            recipientEmail = actor?.email ?: "",
            mobile = actor?.mobile ?: "",
            receiptCategory = "Investment Allocation",
            paymentMethod = "Bank / Treasury Transfer",
            amount = investment.investedAmount,
            projectOrReference = "${investment.projectCode} • ${investment.title} (${investment.category})",
            description = "${investment.description} | Expected ROI: ${investment.expectedReturnRate}% | Profit: ${investment.effectiveProfitAmount} | Loss: ${investment.lossAmount} | Withdrawn: ${investment.withdrawnAmount}",
            issuedBy = investment.addedBy,
            status = investment.status,
            isIncomeFlow = false
        )
        localState.value = localState.value.copy(
            activeReceiptDraft = draft,
            currentModule = AppModule.RECEIPT
        )
    }

    fun openReceiptForFund(fund: FundContributionEntity) {
        val state = uiState.value
        val member = state.members.find { it.memberId.equals(fund.memberId, ignoreCase = true) }
        val draft = OfficialReceiptData(
            receiptNumber = "RSG-RCPT-FND-${1000L + abs(fund.id % 100000L)}",
            date = fund.date,
            recipientName = fund.memberName,
            memberId = fund.memberId,
            recipientEmail = member?.email ?: "",
            mobile = member?.mobile ?: "",
            receiptCategory = "Group Fund Deposit (টাকা জমা)",
            paymentMethod = "Verified Deposit",
            amount = fund.amount,
            projectOrReference = "RSG Monthly / Capital Fund (${fund.memberId})",
            description = fund.description,
            issuedBy = fund.addedBy,
            status = fund.status,
            isIncomeFlow = true
        )
        localState.value = localState.value.copy(
            activeReceiptDraft = draft,
            currentModule = AppModule.RECEIPT
        )
    }

    fun openReceiptForExpense(expense: ExpenseEntity) {
        val draft = OfficialReceiptData(
            receiptNumber = "RSG-RCPT-EXP-${2000L + abs(expense.id % 100000L)}",
            date = expense.date,
            recipientName = expense.category,
            memberId = "EXP-${abs(expense.id % 100000L)}",
            recipientEmail = "",
            mobile = "",
            receiptCategory = "Expense Voucher (খরচ ভাউচার)",
            paymentMethod = "Treasury Cash / Voucher",
            amount = expense.amount,
            projectOrReference = "${expense.category} Expense",
            description = expense.description,
            issuedBy = expense.addedBy,
            status = "APPROVED",
            isIncomeFlow = false
        )
        localState.value = localState.value.copy(
            activeReceiptDraft = draft,
            currentModule = AppModule.RECEIPT
        )
    }

    fun openReceiptForTransaction(tx: UnifiedTransaction) {
        val state = uiState.value
        val member = state.members.find { it.memberId.equals(tx.memberId, ignoreCase = true) }
        val draft = OfficialReceiptData(
            receiptNumber = "RSG-RCPT-${tx.uniqueKey.replace("_", "-")}",
            date = tx.date,
            recipientName = tx.memberName,
            memberId = tx.memberId,
            recipientEmail = member?.email ?: "",
            mobile = member?.mobile ?: "",
            receiptCategory = tx.type.label,
            paymentMethod = "RSG Verified Ledger",
            amount = tx.amount,
            projectOrReference = tx.categoryOrSub,
            description = tx.description,
            issuedBy = tx.addedBy,
            status = tx.status,
            isIncomeFlow = tx.type.isIncome
        )
        localState.value = localState.value.copy(
            activeReceiptDraft = draft,
            currentModule = AppModule.RECEIPT
        )
    }

    fun updateActiveReceiptDraft(draft: OfficialReceiptData) {
        localState.value = localState.value.copy(activeReceiptDraft = draft)
    }

    // Cash Entries CRUD
    fun addCashEntry(
        type: String,
        amount: Double,
        date: String,
        description: String
    ) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canManageFinance && !state.canEditInvestmentAndReceipt) return
        if (amount <= 0.0) {
            showFeedback("সঠিক টাকার পরিমাণ (> 0) লিখুন।", isError = true)
            return
        }
        viewModelScope.launch {
            val entry = CashEntryEntity(
                type = type,
                amount = amount,
                date = date.ifBlank { SecurityUtils.currentDateString() },
                description = description.trim().ifBlank { if (type == "CASH_IN") "Treasury Cash Deposit" else "Treasury Cash Withdrawal" },
                addedBy = "${actor.name} (${actor.userRole.displayName})"
            )
            val outcome = repository.addCashEntry(entry, actor)
            val feedback = if (entry.isCashIn) {
                "Cash In (+) saved & synced! Total Fund & Cash Balance updated automatically."
            } else {
                "Cash Out (-) saved & synced! Total Expense & Cash Balance updated automatically."
            }
            val localMsg = if (entry.isCashIn) {
                "Cash In (+) ফোনে সংরক্ষণ করা হয়েছে।"
            } else {
                "Cash Out (-) ফোনে সংরক্ষণ করা হয়েছে।"
            }
            feedbackForOutcome(outcome, syncedMsg = feedback, localOnlyMsg = localMsg)
        }
    }

    fun updateCashEntry(
        existing: CashEntryEntity,
        type: String,
        amount: Double,
        date: String,
        description: String
    ) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canManageFinance && !state.canEditInvestmentAndReceipt) return
        if (amount <= 0.0) {
            showFeedback("সঠিক টাকার পরিমাণ (> 0) লিখুন।", isError = true)
            return
        }
        viewModelScope.launch {
            val updated = existing.copy(
                type = type,
                amount = amount,
                date = date.ifBlank { existing.date },
                description = description.trim()
            )
            val outcome = repository.updateCashEntry(updated, actor)
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "Cash entry updated & synced! Total Fund, Total Expense & Cash Balance recalculated.",
                localOnlyMsg = "Cash entry ফোনে আপডেট হয়েছে।"
            )
        }
    }

    fun deleteCashEntry(entry: CashEntryEntity) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canManageFinance && !state.canEditInvestmentAndReceipt) return
        viewModelScope.launch {
            val outcome = repository.deleteCashEntry(entry, actor)
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "Cash entry deleted & synced! Balances updated.",
                localOnlyMsg = "Cash entry ফোনে মুছে ফেলা হয়েছে।"
            )
        }
    }

    // Expenses CRUD
    fun addExpense(
        category: String,
        amount: Double,
        date: String,
        description: String
    ) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canManageFinance) return
        if (amount <= 0.0) {
            showFeedback("সঠিক খরচের পরিমাণ (> 0) লিখুন।", isError = true)
            return
        }
        viewModelScope.launch {
            val expense = ExpenseEntity(
                category = category,
                amount = amount,
                date = date.ifBlank { SecurityUtils.currentDateString() },
                description = description.trim().ifBlank { "$category Expense" },
                addedBy = "${actor.name} (${actor.userRole.displayName})"
            )
            val outcome = repository.addExpense(expense, actor)
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "Expense added under $category & synced!",
                localOnlyMsg = "$category খরচ ফোনে সংরক্ষণ হয়েছে।"
            )
        }
    }

    fun updateExpense(
        existing: ExpenseEntity,
        category: String,
        amount: Double,
        date: String,
        description: String
    ) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canManageFinance) return
        if (amount <= 0.0) {
            showFeedback("সঠিক খরচের পরিমাণ (> 0) লিখুন।", isError = true)
            return
        }
        viewModelScope.launch {
            val updated = existing.copy(
                category = category,
                amount = amount,
                date = date.ifBlank { existing.date },
                description = description.trim()
            )
            val outcome = repository.updateExpense(updated, actor)
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "Expense voucher updated & synced!",
                localOnlyMsg = "Expense voucher ফোনে আপডেট হয়েছে।"
            )
        }
    }

    fun deleteExpense(expense: ExpenseEntity) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canManageFinance) return
        viewModelScope.launch {
            val outcome = repository.deleteExpense(expense, actor)
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "Expense deleted & synced.",
                localOnlyMsg = "Expense ফোনে মুছে ফেলা হয়েছে।"
            )
        }
    }

    // Notices CRUD
    fun addNotice(
        title: String,
        message: String,
        isPinned: Boolean
    ) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canManageNotices) {
            showFeedback("You do not have Notice permission to publish notices.", isError = true)
            return
        }
        if (title.isBlank() || message.isBlank()) {
            showFeedback("নোটিশের শিরোনাম ও বিস্তারিত বার্তা লিখুন।", isError = true)
            return
        }
        viewModelScope.launch {
            val notice = NoticeEntity(
                title = title.trim(),
                message = message.trim(),
                date = SecurityUtils.currentDateString(),
                author = actor.name,
                authorRole = actor.userRole.displayName,
                isPinned = isPinned
            )
            val outcome = repository.addNotice(notice, actor)
            PhoneDownloadManager.showNoticeNotification(getApplication(), notice.title, notice.message)
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "Notice published to RSG Board & synced to all devices!",
                localOnlyMsg = "Notice ফোনের বোর্ডে প্রকাশিত হয়েছে।"
            )
        }
    }

    fun updateNotice(
        existing: NoticeEntity,
        title: String,
        message: String,
        isPinned: Boolean
    ) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canManageNotices) return
        if (title.isBlank() || message.isBlank()) {
            showFeedback("নোটিশের শিরোনাম ও বিস্তারিত বার্তা লিখুন।", isError = true)
            return
        }
        viewModelScope.launch {
            val updated = existing.copy(
                title = title.trim(),
                message = message.trim(),
                isPinned = isPinned,
                date = SecurityUtils.currentDateString()
            )
            val outcome = repository.updateNotice(updated, actor)
            PhoneDownloadManager.showNoticeNotification(getApplication(), updated.title, updated.message)
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "Notice updated & synced across all devices!",
                localOnlyMsg = "Notice ফোনে আপডেট হয়েছে।"
            )
        }
    }

    fun deleteNotice(notice: NoticeEntity) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canManageNotices) return
        viewModelScope.launch {
            val outcome = repository.deleteNotice(notice, actor)
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "Notice removed & synced.",
                localOnlyMsg = "Notice ফোনে মুছে ফেলা হয়েছে।"
            )
        }
    }

    // Profile & Password Updates
    fun updateOwnProfile(
        name: String,
        mobile: String,
        email: String,
        avatarColorHex: String,
        photoPath: String?
    ) {
        val current = uiState.value.currentUser ?: return
        viewModelScope.launch {
            val updated = current.copy(
                name = name.trim(),
                mobile = mobile.trim(),
                email = email.trim(),
                avatarColorHex = avatarColorHex,
                photoPath = photoPath
            )
            val outcome = repository.updateMember(
                member = updated,
                oldName = current.name,
                actor = updated,
                actionSummary = "${updated.userRole.displayName} updated their personal profile."
            )
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "Profile updated across the entire app & cloud!",
                localOnlyMsg = "Profile ফোনে আপডেট হয়েছে।"
            )
        }
    }

    fun changePassword(
        currentPassword: String,
        newPassword: String,
        confirmPassword: String
    ) {
        val current = uiState.value.currentUser ?: return
        if (!SecurityUtils.verifyPassword(currentPassword, current.passwordHash)) {
            showFeedback("Current password is incorrect.", isError = true)
            return
        }
        if (newPassword.length < 4) {
            showFeedback("New password must be at least 4 characters.", isError = true)
            return
        }
        if (newPassword != confirmPassword) {
            showFeedback("New password and confirmation do not match.", isError = true)
            return
        }
        viewModelScope.launch {
            val updated = current.copy(
                passwordHash = SecurityUtils.hashPassword(newPassword),
                assignedPasswordPlain = newPassword
            )
            val outcome = repository.updateMember(
                member = updated,
                oldName = current.name,
                actor = current,
                actionSummary = "${current.userRole.displayName} changed account password."
            )
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "Password changed & synced to cloud.",
                localOnlyMsg = "Password ফোনে পরিবর্তন হয়েছে।"
            )
        }
    }

    fun updateOwnAppEntryPassword(
        newPassword: String,
        confirmPassword: String
    ) {
        val current = uiState.value.currentUser ?: return
        val clean = newPassword.trim()
        val cleanConfirm = confirmPassword.trim()
        if (clean.length < 4) {
            showFeedback("অ্যাপ এন্ট্রি পাসওয়ার্ড কমপক্ষে ৪ অক্ষরের হতে হবে।", isError = true)
            return
        }
        if (clean != cleanConfirm) {
            showFeedback("নতুন অ্যাপ এন্ট্রি পাসওয়ার্ড এবং কনফার্ম পাসওয়ার্ড মেলেনি।", isError = true)
            return
        }
        viewModelScope.launch {
            val updated = current.copy(appEntryPassword = clean)
            localState.value = localState.value.copy(isAppEntryUnlocked = true, appEntryError = null)
            val outcome = repository.updateMember(
                member = updated,
                oldName = current.name,
                actor = current,
                actionSummary = "${current.name} (${current.memberId}) updated their App Entry Lock password."
            )
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "অ্যাপ এন্ট্রি পাসওয়ার্ড সেট ও ক্লাউডে সিঙ্ক হয়েছে!",
                localOnlyMsg = "অ্যাপ এন্ট্রি পাসওয়ার্ড ফোনে সেট হয়েছে।"
            )
        }
    }

    fun clearOwnAppEntryPassword() {
        val current = uiState.value.currentUser ?: return
        viewModelScope.launch {
            val updated = current.copy(appEntryPassword = "")
            RsgBiometricManager.setFingerprintEnabledForMember(getApplication(), current.memberId, false)
            localState.value = localState.value.copy(
                isAppEntryUnlocked = true,
                appEntryError = null,
                isFingerprintLockEnabled = false
            )
            val outcome = repository.updateMember(
                member = updated,
                oldName = current.name,
                actor = current,
                actionSummary = "${current.name} (${current.memberId}) disabled their App Entry Lock password."
            )
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "অ্যাপ এন্ট্রি পাসওয়ার্ড ও ফিঙ্গারপ্রিন্ট লক বন্ধ ও সিঙ্ক করা হয়েছে।",
                localOnlyMsg = "অ্যাপ এন্ট্রি পাসওয়ার্ড ও ফিঙ্গারপ্রিন্ট লক ফোনে বন্ধ করা হয়েছে।"
            )
        }
    }

    fun setFingerprintLockEnabled(enabled: Boolean) {
        val current = uiState.value.currentUser ?: return
        if (enabled && current.appEntryPassword.isBlank()) {
            showFeedback("ফিঙ্গারপ্রিন্ট সেটআপ করার আগে একটি App Entry Lock Password সেট করুন।", isError = true)
            return
        }
        RsgBiometricManager.setFingerprintEnabledForMember(getApplication(), current.memberId, enabled)
        localState.value = localState.value.copy(isFingerprintLockEnabled = enabled)
        viewModelScope.launch {
            repository.logAction(
                actor = current,
                action = if (enabled) {
                    "${current.name} (${current.memberId}) enabled Fingerprint App Lock."
                } else {
                    "${current.name} (${current.memberId}) disabled Fingerprint App Lock."
                },
                module = "SECURITY",
                details = "Fingerprint App Entry Lock set to $enabled"
            )
        }
        showFeedback(
            if (enabled) "আপনার ফিঙ্গারপ্রিন্ট লক সফলভাবে সেটআপ হয়েছে!"
            else "ফিঙ্গারপ্রিন্ট লক বন্ধ করা হয়েছে। পাসওয়ার্ড লক চালু থাকবে।"
        )
    }

    fun adminUpdateUserPasswords(
        target: MemberEntity,
        newLoginPassword: String?,
        newAppEntryPassword: String?
    ) {
        val actor = uiState.value.currentUser ?: return
        if (actor.userRole != UserRole.SUPER_ADMIN) {
            showFeedback("শুধুমাত্র Super Admin সকল পাসওয়ার্ড দেখতে ও পরিবর্তন করতে পারবেন।", isError = true)
            return
        }
        val cleanLogin = newLoginPassword?.trim()
        if (!cleanLogin.isNullOrBlank() && cleanLogin.length < 4) {
            showFeedback("লগইন পাসওয়ার্ড কমপক্ষে ৪ অক্ষরের হতে হবে।", isError = true)
            return
        }
        val cleanEntry = newAppEntryPassword?.trim()
        if (!cleanEntry.isNullOrBlank() && cleanEntry.length < 4) {
            showFeedback("অ্যাপ এন্ট্রি পাসওয়ার্ড কমপক্ষে ৪ অক্ষরের হতে হবে (অথবা মুছতে চাইলে ফাঁকা রাখুন)।", isError = true)
            return
        }

        viewModelScope.launch {
            val updatedHash = if (!cleanLogin.isNullOrBlank()) {
                SecurityUtils.hashPassword(cleanLogin)
            } else {
                target.passwordHash
            }
            val updatedPlain = if (!cleanLogin.isNullOrBlank()) {
                cleanLogin
            } else {
                target.assignedPasswordPlain
            }
            val updatedEntry = newAppEntryPassword?.trim() ?: target.appEntryPassword

            val updated = target.copy(
                passwordHash = updatedHash,
                assignedPasswordPlain = updatedPlain,
                appEntryPassword = updatedEntry
            )
            val outcome = repository.updateMember(
                member = updated,
                oldName = target.name,
                actor = actor,
                actionSummary = "Super Admin updated security passwords for ${target.name} (${target.memberId})."
            )
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "${target.name} (${target.memberId})-এর পাসওয়ার্ড আপডেট ও সিঙ্ক হয়েছে!",
                localOnlyMsg = "${target.name} (${target.memberId})-এর পাসওয়ার্ড ফোনে আপডেট হয়েছে।"
            )
        }
    }

    // Settings & Security Controls
    fun toggleNoticeMarquee(enabled: Boolean) {
        viewModelScope.launch {
            val s = repository.getSettingsOnce()
            repository.saveSettings(s.copy(noticeMarqueeEnabled = enabled), syncToCloud = true)
        }
    }

    fun updateCurrencySymbol(symbol: String) {
        viewModelScope.launch {
            val s = repository.getSettingsOnce()
            val outcome = repository.saveSettings(s.copy(currencySymbol = symbol), syncToCloud = true)
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "Currency updated to $symbol across all devices.",
                localOnlyMsg = "Currency updated to $symbol locally."
            )
        }
    }

    fun updateCloudSyncConfig(enabled: Boolean, customEndpoint: String) {
        viewModelScope.launch {
            val s = repository.getSettingsOnce()
            val cleanUrl = customEndpoint.trim()
            if (enabled && !RsgCloudSyncManager.isEndpointConfigured(cleanUrl)) {
                showFeedback(
                    "সঠিক Cloud Sync URL দিন (যেমন: https://your-project-default-rtdb.firebaseio.com/rsg_state.json)।",
                    isError = true
                )
                return@launch
            }
            val endpointChanged = !cleanUrl.equals(s.cloudSyncEndpoint.trim(), ignoreCase = true)
            repository.saveSettings(
                s.copy(
                    cloudSyncEnabled = enabled,
                    cloudSyncEndpoint = cleanUrl,
                    lastSyncTimestamp = if (enabled && endpointChanged) 0L else s.lastSyncTimestamp
                ),
                syncToCloud = false
            )
            if (enabled) {
                val synced = repository.syncWithCloudNow(forcePull = endpointChanged)
                if (synced) {
                    showFeedback("Cloud Sync চালু ও সিঙ্ক হয়েছে! এখন সব ডিভাইসে একসাথে পরিবর্তন দেখাবে।")
                } else {
                    showFeedback("Cloud Sync URL সংরক্ষিত হয়েছে (ইন্টারনেট বা URL পরীক্ষা করুন)।", isError = true)
                }
            } else {
                showFeedback("Custom Cloud URL Sync বন্ধ করা হয়েছে।")
            }
        }
    }

    fun updateSecuritySettings(
        loginProtectionEnabled: Boolean,
        maxLoginAttempts: Int,
        sessionLockEnabled: Boolean,
        highGlowMode: Boolean
    ) {
        val actor = uiState.value.currentUser ?: return
        viewModelScope.launch {
            val s = repository.getSettingsOnce()
            val outcome = repository.saveSettings(
                s.copy(
                    loginProtectionEnabled = loginProtectionEnabled,
                    maxLoginAttempts = maxLoginAttempts,
                    sessionLockEnabled = sessionLockEnabled,
                    highGlowMode = highGlowMode
                ),
                syncToCloud = true
            )
            repository.logAction(
                actor = actor,
                action = "${actor.userRole.displayName} updated security & system settings.",
                module = "SECURITY",
                details = "Login protection: $loginProtectionEnabled (max $maxLoginAttempts attempts)"
            )
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "Security & display settings saved across all devices.",
                localOnlyMsg = "Security & display settings ফোনে সেভ হয়েছে।"
            )
        }
    }

    fun clearAuditLogs() {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canViewAuditLog) return
        viewModelScope.launch {
            repository.clearAuditLogs(actor)
            showFeedback("Audit logs cleared.")
        }
    }

    // =========================================================================
    // LIVESTOCK INVESTMENT MODULE ACTIONS (ROLE-GATED + AUDIT + ATOMIC CASH)
    // =========================================================================

    fun generateNextLivestockAnimalCode(): String {
        val maxNum = (uiState.value.lvAnimals + emptyList()).mapNotNull {
            it.animalCode.removePrefix("RSG-LV-").toIntOrNull()
        }.maxOrNull() ?: 0
        return "RSG-LV-%03d".format(maxNum + 1)
    }

    fun generateNextCaretakerCode(): String {
        val maxNum = uiState.value.lvCaretakers.mapNotNull {
            it.caretakerCode.removePrefix("RSG-CT-").toIntOrNull()
        }.maxOrNull() ?: 0
        return "RSG-CT-%03d".format(maxNum + 1)
    }

    fun generateNextAgreementCode(): String {
        val maxNum = uiState.value.lvAgreements.mapNotNull {
            it.agreementCode.removePrefix("RSG-AGR-").toIntOrNull()
        }.maxOrNull() ?: 0
        return "RSG-AGR-%03d".format(maxNum + 1)
    }

    fun generateNextHealthCode(): String {
        val maxNum = uiState.value.lvHealthRecords.mapNotNull {
            it.recordCode.removePrefix("RSG-HL-").toIntOrNull()
        }.maxOrNull() ?: 0
        return "RSG-HL-%03d".format(maxNum + 1)
    }

    fun generateNextLivestockExpenseCode(): String {
        val maxNum = uiState.value.lvExpenses.mapNotNull {
            it.expenseCode.removePrefix("RSG-LVE-").toIntOrNull()
        }.maxOrNull() ?: 0
        return "RSG-LVE-%03d".format(maxNum + 1)
    }

    fun generateNextLivestockSaleCode(): String {
        val maxNum = uiState.value.lvSales.mapNotNull {
            it.saleCode.removePrefix("RSG-LVS-").toIntOrNull()
        }.maxOrNull() ?: 0
        return "RSG-LVS-%03d".format(maxNum + 1)
    }

    fun addLivestockCaretaker(
        name: String,
        phone: String,
        address: String,
        agreementDate: String,
        responsibilities: String,
        defaultProfitSharePercent: Double,
        notes: String
    ) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canManageLivestockOperations) {
            showFeedback("Only Super Admin or Manager Admin can add caretakers.", isError = true)
            return
        }
        if (name.isBlank()) {
            showFeedback("Caretaker name is required.", isError = true)
            return
        }
        viewModelScope.launch {
            val caretaker = LivestockCaretakerEntity(
                caretakerCode = generateNextCaretakerCode(),
                name = name.trim(),
                phone = phone.trim(),
                address = address.trim(),
                agreementDate = agreementDate.ifBlank { SecurityUtils.currentDateString() },
                responsibilities = responsibilities.trim().ifBlank { "Daily feeding, shelter, health care & RSG inspection" },
                defaultProfitSharePercent = defaultProfitSharePercent.coerceIn(0.0, 100.0),
                notes = notes.trim(),
                createdBy = "${actor.name} (${actor.userRole.displayName})"
            )
            val outcome = repository.upsertLivestockCaretaker(caretaker, isNew = true, actor = actor)
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "Caretaker ${caretaker.name} (${caretaker.caretakerCode}) added & synced!",
                localOnlyMsg = "Caretaker ${caretaker.name} saved locally."
            )
        }
    }

    fun updateLivestockCaretaker(existing: LivestockCaretakerEntity) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canManageLivestockOperations) {
            showFeedback("Only Super Admin or Manager Admin can edit caretakers.", isError = true)
            return
        }
        if (existing.name.isBlank()) {
            showFeedback("Caretaker name cannot be empty.", isError = true)
            return
        }
        viewModelScope.launch {
            val outcome = repository.upsertLivestockCaretaker(existing, isNew = false, actor = actor)
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "Caretaker ${existing.name} updated & synced!",
                localOnlyMsg = "Caretaker ${existing.name} updated locally."
            )
        }
    }

    fun softDeleteLivestockCaretaker(caretaker: LivestockCaretakerEntity) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canManageLivestockOperations) {
            showFeedback("Unauthorized to remove caretaker.", isError = true)
            return
        }
        viewModelScope.launch {
            val outcome = repository.softDeleteLivestockCaretaker(caretaker, actor)
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "Caretaker ${caretaker.caretakerCode} archived safely (history preserved).",
                localOnlyMsg = "Caretaker ${caretaker.caretakerCode} archived locally."
            )
        }
    }

    fun addLivestockPurchaseAnimal(
        category: String,
        breed: String,
        ageLabel: String,
        gender: String,
        identifyingMarks: String,
        photoDataUri: String?,
        purchaseDate: String,
        purchasePrice: Double,
        sellerName: String,
        sellerPhone: String,
        sellerAddress: String,
        caretakerCode: String,
        location: String,
        notes: String,
        approveImmediately: Boolean = false
    ) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canSubmitLivestockFinancial) {
            showFeedback("Unauthorized to add livestock purchases.", isError = true)
            return
        }
        if (purchasePrice <= 0.0) {
            showFeedback("Enter a valid purchase price (> 0).", isError = true)
            return
        }
        viewModelScope.launch {
            val caretaker = state.lvCaretakers.find { it.caretakerCode.equals(caretakerCode, ignoreCase = true) }
            val autoApprove = approveImmediately && actor.userRole == UserRole.SUPER_ADMIN
            val animal = LivestockAnimalEntity(
                animalCode = generateNextLivestockAnimalCode(),
                category = category.ifBlank { "Cow" },
                photoDataUri = photoDataUri,
                breed = breed.trim(),
                ageLabel = ageLabel.trim(),
                gender = gender.ifBlank { "Male" },
                identifyingMarks = identifyingMarks.trim(),
                purchaseDate = purchaseDate.ifBlank { SecurityUtils.currentDateString() },
                purchasePrice = purchasePrice,
                sellerName = sellerName.trim(),
                sellerPhone = sellerPhone.trim(),
                sellerAddress = sellerAddress.trim(),
                purchaseApprovalStatus = LivestockConstants.APPROVAL_PENDING,
                currentCaretakerCode = caretaker?.caretakerCode ?: "",
                currentCaretakerName = caretaker?.name ?: "",
                location = location.trim(),
                ownershipOwner = LivestockConstants.DEFAULT_OWNER,
                notes = notes.trim(),
                createdBy = "${actor.name} (${actor.userRole.displayName})"
            )
            val outcome = repository.addLivestockPurchaseAnimal(animal, autoApprove = autoApprove, actor = actor)
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = if (autoApprove) "Animal ${animal.animalCode} purchased, approved & deducted from Cash Balance!" else "Animal ${animal.animalCode} recorded for verification & approval.",
                localOnlyMsg = "Animal ${animal.animalCode} saved locally."
            )
        }
    }

    fun updateLivestockAnimal(updated: LivestockAnimalEntity) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canManageLivestockOperations && !state.canVerifyLivestockFinance) {
            showFeedback("Unauthorized to edit animal record.", isError = true)
            return
        }
        viewModelScope.launch {
            val existing = state.lvAnimals.find { it.animalCode.equals(updated.animalCode, ignoreCase = true) }
            // Protect ownershipOwner from silent overwrite unless Super Admin transfer API is used
            val safeUpdated = if (existing != null && existing.ownershipOwner != updated.ownershipOwner && !state.canTransferLivestockOwnership) {
                updated.copy(ownershipOwner = existing.ownershipOwner)
            } else {
                updated
            }
            val caretakerName = state.lvCaretakers.find {
                it.caretakerCode.equals(safeUpdated.currentCaretakerCode, ignoreCase = true)
            }?.name ?: safeUpdated.currentCaretakerName
            val outcome = repository.updateLivestockAnimal(
                updated = safeUpdated.copy(currentCaretakerName = caretakerName),
                previous = existing ?: safeUpdated,
                actor = actor
            )
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "Animal ${safeUpdated.animalCode} updated & synced!",
                localOnlyMsg = "Animal ${safeUpdated.animalCode} updated locally."
            )
        }
    }

    fun verifyAnimalPurchase(animal: LivestockAnimalEntity) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canVerifyLivestockFinance) {
            showFeedback("Only Finance Admin or Super Admin can verify purchases.", isError = true)
            return
        }
        viewModelScope.launch {
            val outcome = repository.verifyAnimalPurchase(animal, actor)
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "Purchase ${animal.animalCode} marked VERIFIED for Super Admin approval!",
                localOnlyMsg = "Purchase ${animal.animalCode} verified locally."
            )
        }
    }

    fun approveOrRejectAnimalPurchase(animal: LivestockAnimalEntity, approve: Boolean) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canApproveLivestockFinance) {
            showFeedback("Only Super Admin can give final approval on purchases.", isError = true)
            return
        }
        viewModelScope.launch {
            val res = repository.approveOrRejectAnimalPurchase(animal, approve, actor)
            showFeedback(res.message, isError = !res.success)
        }
    }

    fun transferAnimalOwnership(animal: LivestockAnimalEntity, newOwner: String, reason: String) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canTransferLivestockOwnership) {
            showFeedback("Ownership cannot be transferred without Super Admin authorization.", isError = true)
            return
        }
        viewModelScope.launch {
            val res = repository.transferAnimalOwnershipAuthorized(animal, newOwner, reason, actor)
            showFeedback(res.message, isError = !res.success)
        }
    }

    fun softDeleteLivestockAnimal(animal: LivestockAnimalEntity) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canSoftDeleteLivestockFinancial) {
            showFeedback("Only Super Admin can authorize soft-deletion of livestock financial records.", isError = true)
            return
        }
        viewModelScope.launch {
            val outcome = repository.softDeleteLivestockAnimal(animal, actor)
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "Animal ${animal.animalCode} soft-deleted (audit trail preserved).",
                localOnlyMsg = "Animal ${animal.animalCode} soft-deleted locally."
            )
        }
    }

    fun addLivestockAgreement(
        caretaker: LivestockCaretakerEntity,
        selectedAnimalCodes: List<String>,
        agreementDate: String,
        endDate: String,
        responsibilities: String,
        rsgSharePercent: Double,
        caretakerSharePercent: Double,
        ownershipClause: String,
        documentTitle: String,
        fileName: String,
        localPdfPath: String,
        pdfBase64: String
    ) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canManageLivestockOperations) {
            showFeedback("Only Super Admin or Manager Admin can create agreements.", isError = true)
            return
        }
        viewModelScope.launch {
            val agr = LivestockAgreementEntity(
                agreementCode = generateNextAgreementCode(),
                caretakerCode = caretaker.caretakerCode,
                caretakerName = caretaker.name,
                animalCodesCsv = selectedAnimalCodes.distinct().joinToString(","),
                agreementDate = agreementDate.ifBlank { SecurityUtils.currentDateString() },
                endDate = endDate.trim(),
                responsibilities = responsibilities.trim().ifBlank { caretaker.responsibilities },
                rsgSharePercent = rsgSharePercent.coerceIn(0.0, 100.0),
                caretakerSharePercent = caretakerSharePercent.coerceIn(0.0, 100.0),
                ownershipClause = ownershipClause.trim().ifBlank { LivestockAgreementEntity(agreementCode = "", caretakerCode = "").ownershipClause },
                documentTitle = documentTitle.trim().ifBlank { "RSG Caretaker Agreement - ${caretaker.name}" },
                fileName = fileName.trim(),
                localPdfPath = localPdfPath,
                pdfBase64 = pdfBase64,
                approvalStatus = if (actor.userRole == UserRole.SUPER_ADMIN) LivestockConstants.APPROVAL_APPROVED else LivestockConstants.APPROVAL_PENDING,
                approvedBy = if (actor.userRole == UserRole.SUPER_ADMIN) "${actor.name} (${actor.userRole.displayName})" else "",
                createdBy = "${actor.name} (${actor.userRole.displayName})"
            )
            val outcome = repository.upsertLivestockAgreement(agr, isNew = true, actor = actor)
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "Agreement ${agr.agreementCode} saved & assigned animals linked!",
                localOnlyMsg = "Agreement ${agr.agreementCode} saved locally."
            )
        }
    }

    fun updateLivestockAgreement(existing: LivestockAgreementEntity) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canManageLivestockOperations) {
            showFeedback("Only Super Admin or Manager Admin can edit agreements.", isError = true)
            return
        }
        viewModelScope.launch {
            val outcome = repository.upsertLivestockAgreement(existing, isNew = false, actor = actor)
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "Agreement ${existing.agreementCode} updated & synced!",
                localOnlyMsg = "Agreement ${existing.agreementCode} updated locally."
            )
        }
    }

    fun softDeleteLivestockAgreement(agr: LivestockAgreementEntity) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canSoftDeleteLivestockFinancial && !state.canManageLivestockOperations) {
            showFeedback("Unauthorized to remove agreement.", isError = true)
            return
        }
        viewModelScope.launch {
            val outcome = repository.softDeleteLivestockAgreement(agr, actor)
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "Agreement ${agr.agreementCode} archived safely.",
                localOnlyMsg = "Agreement ${agr.agreementCode} archived locally."
            )
        }
    }

    fun addLivestockHealthRecord(
        animalCode: String,
        recordType: String,
        date: String,
        title: String,
        vetOrClinic: String,
        costHint: Double,
        nextDueDate: String,
        notes: String
    ) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canManageLivestockOperations) {
            showFeedback("Only Super Admin or Manager Admin can record health & vaccination logs.", isError = true)
            return
        }
        if (animalCode.isBlank() || title.isBlank()) {
            showFeedback("Select an animal and enter treatment/vaccine title.", isError = true)
            return
        }
        viewModelScope.launch {
            val record = LivestockHealthRecordEntity(
                recordCode = generateNextHealthCode(),
                animalCode = animalCode.uppercase(),
                recordType = recordType.ifBlank { "VACCINATION" },
                date = date.ifBlank { SecurityUtils.currentDateString() },
                title = title.trim(),
                vetOrClinic = vetOrClinic.trim(),
                costHint = costHint.coerceAtLeast(0.0),
                nextDueDate = nextDueDate.trim(),
                notes = notes.trim(),
                recordedBy = "${actor.name} (${actor.userRole.displayName})"
            )
            val outcome = repository.upsertLivestockHealthRecord(record, isNew = true, actor = actor)
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = "Health record ${record.recordCode} added for ${record.animalCode}!",
                localOnlyMsg = "Health record ${record.recordCode} saved locally."
            )
        }
    }

    fun updateLivestockHealthRecord(record: LivestockHealthRecordEntity) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canManageLivestockOperations) return
        viewModelScope.launch {
            val outcome = repository.upsertLivestockHealthRecord(record, isNew = false, actor = actor)
            feedbackForOutcome(outcome, "Health log updated!", "Health log updated locally.")
        }
    }

    fun softDeleteLivestockHealthRecord(record: LivestockHealthRecordEntity) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canManageLivestockOperations) return
        viewModelScope.launch {
            val outcome = repository.softDeleteLivestockHealthRecord(record, actor)
            feedbackForOutcome(outcome, "Health record removed safely.", "Health record removed locally.")
        }
    }

    fun addLivestockExpense(
        animalCode: String,
        expenseDate: String,
        category: String,
        amount: Double,
        description: String,
        receiptPhotoDataUri: String?,
        approveImmediately: Boolean = false
    ) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canSubmitLivestockFinancial) {
            showFeedback("Unauthorized to add livestock expense.", isError = true)
            return
        }
        if (animalCode.isBlank() || amount <= 0.0) {
            showFeedback("Select an animal and enter a valid expense amount (> 0).", isError = true)
            return
        }
        viewModelScope.launch {
            val autoApprove = approveImmediately && actor.userRole == UserRole.SUPER_ADMIN
            val expense = LivestockExpenseEntity(
                expenseCode = generateNextLivestockExpenseCode(),
                animalCode = animalCode.uppercase(),
                expenseDate = expenseDate.ifBlank { SecurityUtils.currentDateString() },
                category = category.ifBlank { "Food" },
                amount = amount,
                description = description.trim().ifBlank { "$category for $animalCode" },
                receiptPhotoDataUri = receiptPhotoDataUri,
                createdBy = "${actor.name} (${actor.userRole.displayName})",
                approvalStatus = LivestockConstants.APPROVAL_PENDING
            )
            val outcome = repository.addLivestockExpense(expense, autoApprove = autoApprove, actor = actor)
            feedbackForOutcome(
                outcome = outcome,
                syncedMsg = if (autoApprove) "Expense ${expense.expenseCode} approved & deducted from Cash Balance!" else "Expense ${expense.expenseCode} submitted for Finance review & Super Admin approval.",
                localOnlyMsg = "Expense ${expense.expenseCode} saved locally."
            )
        }
    }

    fun updateLivestockExpense(expense: LivestockExpenseEntity) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canSubmitLivestockFinancial) return
        viewModelScope.launch {
            val outcome = repository.updateLivestockExpense(expense, actor)
            feedbackForOutcome(outcome, "Livestock expense updated!", "Expense updated locally.")
        }
    }

    fun verifyLivestockExpense(expense: LivestockExpenseEntity) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canVerifyLivestockFinance) {
            showFeedback("Only Finance Admin or Super Admin can verify expenses.", isError = true)
            return
        }
        viewModelScope.launch {
            val outcome = repository.verifyLivestockExpense(expense, actor)
            feedbackForOutcome(outcome, "Expense ${expense.expenseCode} verified for Super Admin approval!", "Expense verified locally.")
        }
    }

    fun approveOrRejectLivestockExpense(expense: LivestockExpenseEntity, approve: Boolean) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canApproveLivestockFinance) {
            showFeedback("Only Super Admin can give final approval for Cash Balance deduction.", isError = true)
            return
        }
        viewModelScope.launch {
            val res = repository.approveOrRejectLivestockExpense(expense, approve, actor)
            showFeedback(res.message, isError = !res.success)
        }
    }

    fun softDeleteLivestockExpense(expense: LivestockExpenseEntity) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canSoftDeleteLivestockFinancial) {
            showFeedback("Only Super Admin can authorize soft-deletion of expense records.", isError = true)
            return
        }
        viewModelScope.launch {
            val outcome = repository.softDeleteLivestockExpense(expense, actor)
            feedbackForOutcome(outcome, "Expense ${expense.expenseCode} soft-deleted (audit preserved).", "Expense soft-deleted locally.")
        }
    }

    fun submitLivestockSale(
        animalCode: String,
        saleDate: String,
        buyerName: String,
        buyerPhone: String,
        buyerAddress: String,
        salePrice: Double,
        notes: String,
        approveImmediately: Boolean = false
    ) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canSubmitLivestockFinancial) {
            showFeedback("Unauthorized to submit livestock sale.", isError = true)
            return
        }
        if (animalCode.isBlank() || buyerName.isBlank() || salePrice <= 0.0) {
            showFeedback("Select an active animal, buyer name, and valid sale price (> 0).", isError = true)
            return
        }
        viewModelScope.launch {
            val autoApprove = approveImmediately && actor.userRole == UserRole.SUPER_ADMIN
            val sale = LivestockSaleEntity(
                saleCode = generateNextLivestockSaleCode(),
                animalCode = animalCode.uppercase(),
                saleDate = saleDate.ifBlank { SecurityUtils.currentDateString() },
                buyerName = buyerName.trim(),
                buyerPhone = buyerPhone.trim(),
                buyerAddress = buyerAddress.trim(),
                salePrice = salePrice,
                notes = notes.trim(),
                createdBy = "${actor.name} (${actor.userRole.displayName})"
            )
            val res = repository.submitLivestockSale(sale, autoApprove = autoApprove, actor = actor)
            showFeedback(res.message, isError = !res.success)
        }
    }

    fun verifyLivestockSale(sale: LivestockSaleEntity) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canVerifyLivestockFinance) {
            showFeedback("Only Finance Admin or Super Admin can verify sales.", isError = true)
            return
        }
        viewModelScope.launch {
            val outcome = repository.verifyLivestockSale(sale, actor)
            feedbackForOutcome(outcome, "Sale ${sale.saleCode} verified for Super Admin final approval!", "Sale verified locally.")
        }
    }

    fun approveOrRejectLivestockSale(sale: LivestockSaleEntity, approve: Boolean) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canApproveLivestockFinance) {
            showFeedback("Only Super Admin can give final approval to post sale proceeds to Cash Balance.", isError = true)
            return
        }
        viewModelScope.launch {
            val res = repository.approveOrRejectLivestockSale(sale, approve, actor)
            showFeedback(res.message, isError = !res.success)
        }
    }

    fun softDeleteLivestockSale(sale: LivestockSaleEntity) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canSoftDeleteLivestockFinancial) {
            showFeedback("Only Super Admin can authorize soft-deletion of sales records.", isError = true)
            return
        }
        viewModelScope.launch {
            val outcome = repository.softDeleteLivestockSale(sale, actor)
            feedbackForOutcome(outcome, "Sale ${sale.saleCode} soft-deleted (audit preserved).", "Sale soft-deleted locally.")
        }
    }

    fun updateProfitDistributionShares(
        dist: LivestockProfitDistributionEntity,
        rsgSharePercent: Double,
        caretakerSharePercent: Double,
        notes: String
    ) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canVerifyLivestockFinance && !state.canApproveLivestockFinance) {
            showFeedback("Only Finance Admin or Super Admin can adjust profit-sharing ratios.", isError = true)
            return
        }
        viewModelScope.launch {
            val res = repository.updateProfitDistributionShares(dist, rsgSharePercent, caretakerSharePercent, notes, actor)
            showFeedback(res.message, isError = !res.success)
        }
    }

    fun approveProfitDistribution(dist: LivestockProfitDistributionEntity, approve: Boolean) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canApproveLivestockFinance) {
            showFeedback("Only Super Admin can authorize caretaker profit payout.", isError = true)
            return
        }
        viewModelScope.launch {
            val res = repository.approveProfitDistribution(dist, approve, actor)
            showFeedback(res.message, isError = !res.success)
        }
    }

    fun payCaretakerProfitDistribution(
        dist: LivestockProfitDistributionEntity,
        paidDate: String,
        paymentMethod: String,
        notes: String
    ) {
        val state = uiState.value
        val actor = state.currentUser ?: return
        if (!state.canVerifyLivestockFinance) {
            showFeedback("Only Finance Admin or Super Admin can disburse caretaker payments.", isError = true)
            return
        }
        viewModelScope.launch {
            val res = repository.payCaretakerProfitDistribution(dist, paidDate, paymentMethod, notes, actor)
            showFeedback(res.message, isError = !res.success)
        }
    }

    fun openReceiptForLivestockPayout(dist: LivestockProfitDistributionEntity) {
        val draft = OfficialReceiptData(
            receiptNumber = dist.receiptNumber.ifBlank { "RSG-LVR-${dist.distributionCode}" },
            date = dist.paidDate.ifBlank { SecurityUtils.currentDateString() },
            recipientName = dist.caretakerName.ifBlank { "Caretaker (${dist.caretakerCode})" },
            memberId = dist.caretakerCode.ifBlank { dist.animalCode },
            recipientEmail = "",
            mobile = uiState.value.lvCaretakers.find { it.caretakerCode == dist.caretakerCode }?.phone ?: "",
            receiptCategory = "Livestock Caretaker Profit Share",
            paymentMethod = dist.paymentMethod,
            amount = dist.paidToCaretakerAmount,
            projectOrReference = "${dist.animalCode} • ${dist.distributionCode} (${dist.caretakerSharePercent}% share)",
            description = "Sale: ${dist.salePrice} | Net P/L: ${dist.netProfitOrLoss} | Tx ID: ${dist.transactionId} | ${dist.notes}",
            issuedBy = dist.paidBy.ifBlank { uiState.value.currentUser?.name ?: "RSG Finance" },
            status = dist.paymentStatus,
            isIncomeFlow = false
        )
        localState.value = localState.value.copy(
            activeReceiptDraft = draft,
            currentModule = AppModule.RECEIPT
        )
    }

    private fun notifyPdEvent(outcome: RsgRepository.PdMutationOutcome) {
        if (outcome.success) {
            outcome.notificationEvent?.let { (title, msg) ->
                PhoneDownloadManager.showNoticeNotification(
                    context = getApplication(),
                    title = title,
                    message = msg
                )
            }
        }
    }

    fun setPdEligibleInvestmentBasis(basis: String) {
        RsgThemePreferences.setPdEligibleBasis(getApplication(), basis)
        localState.value = localState.value.copy(pdEligibleBasis = basis)
        showFeedback(
            if (basis == ProfitDistributionConstants.BASIS_ALL_DEPOSITED) {
                "Investment basis set to All Non-Withdrawn Deposited Contributions."
            } else {
                "Investment basis set to Verified Deposited Contributions only."
            }
        )
    }

    fun createOrUpdateProfitPeriod(
        title: String,
        startDate: String,
        endDate: String,
        profitSource: String,
        verifiedNetProfit: Double,
        periodCodeOverride: String = ""
    ) {
        viewModelScope.launch {
            val res = repository.createOrUpdateProfitPeriodManaged(
                title = title,
                startDate = startDate,
                endDate = endDate,
                profitSource = profitSource,
                verifiedNetProfit = verifiedNetProfit,
                actor = uiState.value.currentUser,
                periodCodeOverride = periodCodeOverride
            )
            showFeedback(res.message, isError = !res.success)
        }
    }

    fun calculateAndCreateProfitDistributionRun(
        title: String,
        netProfit: Double,
        eligibleBasis: String = uiState.value.pdEligibleInvestmentBasis,
        approveImmediately: Boolean = true,
        periodCode: String = "",
        profitSource: String = "CONSOLIDATED",
        saveAsDraft: Boolean = false,
        submitForApproval: Boolean = false
    ) {
        viewModelScope.launch {
            val res = repository.createProfitDistributionRunManaged(
                title = title,
                netProfit = netProfit,
                actor = uiState.value.currentUser,
                eligibleInvestmentBasis = eligibleBasis,
                approveImmediately = approveImmediately,
                periodCode = periodCode,
                profitSource = profitSource,
                saveAsDraft = saveAsDraft,
                submitForApproval = submitForApproval
            )
            notifyPdEvent(res)
            showFeedback(res.message, isError = !res.success)
        }
    }

    fun advanceDistributionWorkflow(
        runCode: String,
        targetStage: String,
        remarks: String = ""
    ) {
        viewModelScope.launch {
            val res = repository.advanceDistributionWorkflowManaged(
                runCode = runCode,
                targetStage = targetStage,
                remarks = remarks,
                actor = uiState.value.currentUser
            )
            notifyPdEvent(res)
            showFeedback(res.message, isError = !res.success)
        }
    }

    fun approveOrRejectDistributionRun(runCode: String, approve: Boolean) {
        viewModelScope.launch {
            val res = repository.approveOrRejectDistributionRunManaged(
                runCode = runCode,
                approve = approve,
                actor = uiState.value.currentUser
            )
            notifyPdEvent(res)
            showFeedback(res.message, isError = !res.success)
        }
    }

    fun recordProfitPayment(
        runCode: String,
        memberId: String,
        amount: Double,
        method: String,
        receipt: String,
        txId: String,
        notes: String,
        approveImmediately: Boolean = true
    ) {
        viewModelScope.launch {
            val res = repository.recordProfitPaymentManaged(
                runCode = runCode,
                memberId = memberId,
                amountPaid = amount,
                paymentMethod = method,
                receiptNumber = receipt,
                transactionId = txId,
                notes = notes,
                actor = uiState.value.currentUser,
                approveImmediately = approveImmediately
            )
            notifyPdEvent(res)
            showFeedback(res.message, isError = !res.success)
        }
    }

    fun approveOrRejectProfitPayment(paymentCode: String, approve: Boolean) {
        viewModelScope.launch {
            val res = repository.approveOrRejectProfitPaymentManaged(
                paymentCode = paymentCode,
                approve = approve,
                actor = uiState.value.currentUser
            )
            notifyPdEvent(res)
            showFeedback(res.message, isError = !res.success)
        }
    }

    fun adjustShareholderStatement(
        runCode: String,
        memberId: String,
        deltaAmount: Double,
        reason: String
    ) {
        viewModelScope.launch {
            val res = repository.adjustShareholderStatementManaged(
                runCode = runCode,
                memberId = memberId,
                adjustmentDelta = deltaAmount,
                reason = reason,
                actor = uiState.value.currentUser
            )
            showFeedback(res.message, isError = !res.success)
        }
    }

    fun reverseProfitPayment(paymentCode: String, reason: String) {
        viewModelScope.launch {
            val res = repository.reverseProfitPaymentManaged(
                paymentCode = paymentCode,
                reason = reason,
                actor = uiState.value.currentUser
            )
            showFeedback(res.message, isError = !res.success)
        }
    }

    fun addGroupLedgerSpend(amount: Double, description: String, runCode: String = "") {
        viewModelScope.launch {
            val res = repository.addGroupLedgerSpendManaged(amount, description, uiState.value.currentUser, runCode)
            notifyPdEvent(res)
            showFeedback(res.message, isError = !res.success)
        }
    }

    fun addGroupLedgerTransaction(
        transactionType: String,
        category: String,
        amount: Double,
        description: String,
        recipientOrTarget: String = "",
        documentRef: String = "",
        runCode: String = ""
    ) {
        viewModelScope.launch {
            val res = repository.addGroupLedgerTransactionManaged(
                transactionType = transactionType,
                category = category,
                amount = amount,
                description = description,
                recipientOrTarget = recipientOrTarget,
                documentRef = documentRef,
                actor = uiState.value.currentUser,
                runCode = runCode
            )
            notifyPdEvent(res)
            showFeedback(res.message, isError = !res.success)
        }
    }

    fun addWelfareLedgerSpend(amount: Double, description: String, runCode: String = "") {
        viewModelScope.launch {
            val res = repository.addWelfareLedgerSpendManaged(amount, description, uiState.value.currentUser, runCode)
            notifyPdEvent(res)
            showFeedback(res.message, isError = !res.success)
        }
    }

    fun addWelfareLedgerTransaction(
        transactionType: String,
        category: String,
        amount: Double,
        description: String,
        recipientName: String = "",
        documentRef: String = "",
        runCode: String = ""
    ) {
        viewModelScope.launch {
            val res = repository.addWelfareLedgerTransactionManaged(
                transactionType = transactionType,
                category = category,
                amount = amount,
                description = description,
                recipientName = recipientName,
                documentRef = documentRef,
                actor = uiState.value.currentUser,
                runCode = runCode
            )
            notifyPdEvent(res)
            showFeedback(res.message, isError = !res.success)
        }
    }

    fun approveOrRejectLedgerSpend(isGroupLedger: Boolean, txCode: String, approve: Boolean) {
        viewModelScope.launch {
            val res = repository.approveOrRejectLedgerSpendManaged(
                isGroupLedger = isGroupLedger,
                txCode = txCode,
                approve = approve,
                actor = uiState.value.currentUser
            )
            notifyPdEvent(res)
            showFeedback(res.message, isError = !res.success)
        }
    }

    fun exportPdReport(
        reportType: ProfitDistributionReportType,
        format: String,
        selectedMemberId: String? = null
    ) {
        val state = uiState.value
        val ctx = getApplication<Application>()
        val targetMemberId = if (state.currentUser?.userRole == UserRole.MEMBER) {
            state.currentUser.memberId
        } else {
            selectedMemberId
        }
        when (format.uppercase()) {
            "PDF" -> {
                val res = ProfitDistributionReportManager.exportReportPdfToDownloads(ctx, reportType, state, targetMemberId)
                showFeedback(
                    if (res.success) "Saved PDF: ${res.displayLocation}" else (res.errorMessage ?: "PDF export failed"),
                    isError = !res.success
                )
            }
            "EXCEL" -> {
                val res = ProfitDistributionReportManager.exportReportExcelToDownloads(ctx, reportType, state, targetMemberId)
                showFeedback(
                    if (res.success) "Saved Excel: ${res.displayLocation}" else (res.errorMessage ?: "Excel export failed"),
                    isError = !res.success
                )
            }
            "CSV" -> {
                val res = ProfitDistributionReportManager.exportReportCsvToDownloads(ctx, reportType, state, targetMemberId)
                showFeedback(
                    if (res.success) "Saved CSV: ${res.displayLocation}" else (res.errorMessage ?: "CSV export failed"),
                    isError = !res.success
                )
            }
            "SHARE" -> {
                val ok = ProfitDistributionReportManager.shareReport(ctx, reportType, asPdf = true, uiState = state, selectedMemberId = targetMemberId)
                showFeedback(if (ok) "Opening share sheet for ${reportType.title}..." else "Unable to share report right now.", isError = !ok)
            }
        }
    }

    fun openReceiptForProfitPayment(payment: ProfitPaymentEntity) {
        val member = uiState.value.members.find { it.memberId.equals(payment.memberId, ignoreCase = true) }
        val draft = OfficialReceiptData(
            receiptNumber = payment.receiptNumber.ifBlank { payment.paymentCode },
            date = payment.paymentDate.ifBlank { SecurityUtils.currentDateString() },
            recipientName = payment.memberName,
            memberId = payment.memberId,
            recipientEmail = member?.email ?: "",
            mobile = member?.mobile ?: "",
            receiptCategory = "Shareholder Profit Distribution Payout",
            paymentMethod = payment.paymentMethod,
            amount = payment.amountPaid,
            projectOrReference = "${payment.runCode} • ${payment.paymentCode}",
            description = "Tx ID: ${payment.transactionId.ifBlank { "N/A" }} • ${payment.notes}",
            issuedBy = payment.approvedBy.ifBlank { payment.paidBy.ifBlank { uiState.value.currentUser?.name ?: "RSG Finance" } },
            status = payment.approvalStatus,
            isIncomeFlow = false
        )
        localState.value = localState.value.copy(
            activeReceiptDraft = draft,
            currentModule = AppModule.RECEIPT
        )
    }

    // ==================== RSG COMMUNICATION & MEETING CENTER ====================

    private fun setupCommunicationCallbacks() {
        commFirestore?.onIncomingMessageNotification = { msg ->
            val currentConv = commLiveState.value.activeConversationId
            val currentMod = uiState.value.currentModule
            val myId = uiState.value.currentUser?.memberId
            val isViewingThisChat = currentMod == AppModule.COMMUNICATION &&
                currentConv.equals(msg.conversationId, ignoreCase = true)
            if (!isViewingThisChat && myId != null) {
                val preview = when {
                    msg.text.isNotBlank() -> msg.text
                    msg.attachmentType == CommunicationConstants.ATTACH_IMAGE -> "Sent a photo"
                    msg.attachmentType == CommunicationConstants.ATTACH_PDF -> "Sent PDF: ${msg.attachmentName}"
                    msg.attachmentType == CommunicationConstants.ATTACH_VOICE -> "Sent a voice note"
                    else -> "New message"
                }
                RsgCommunicationNotificationManager.showMessageNotification(
                    context = getApplication(),
                    conversationId = msg.conversationId,
                    senderName = msg.senderName,
                    previewText = preview
                )
            } else if (isViewingThisChat && myId != null) {
                viewModelScope.launch {
                    commFirestore.markConversationSeen(msg.conversationId, myId, commDao)
                }
            }
        }

        commFirestore?.onIncomingCommNotification = { notif ->
            if (notif.type == CommunicationConstants.NOTIF_MEETING_INVITE ||
                notif.type == CommunicationConstants.NOTIF_MEETING_REMINDER ||
                notif.type == CommunicationConstants.NOTIF_MEETING_CANCEL
            ) {
                RsgCommunicationNotificationManager.showMeetingNotification(
                    context = getApplication(),
                    meetingId = notif.referenceId,
                    title = notif.title,
                    message = notif.message
                )
            } else if (notif.type == CommunicationConstants.NOTIF_MISSED_CALL) {
                RsgCommunicationNotificationManager.showMissedCallNotification(
                    context = getApplication(),
                    callId = notif.referenceId,
                    callerName = notif.message.removePrefix("From ").ifBlank { notif.title },
                    callType = CommunicationConstants.CALL_AUDIO
                )
            }
        }

        commFirestore?.onIncomingCallSignal = { call ->
            viewModelScope.launch {
                handleIncomingCallSignal(call)
            }
        }

        commFirestore?.onRemoteCallStateUpdated = { call ->
            viewModelScope.launch {
                handleRemoteCallStateUpdate(call)
            }
        }

        commFirestore?.onCommError = { msg ->
            showFeedback(msg, isError = true)
        }
    }

    private fun startCommunicationForMember(member: MemberEntity) {
        val repo = commFirestore ?: return
        val allMembers = uiState.value.members
        repo.startListeners(member, commDao, allMembers, viewModelScope)
        presenceHeartbeatJob?.cancel()
        presenceHeartbeatJob = viewModelScope.launch {
            repo.publishPresence(
                member = member,
                isOnline = true,
                typingInConversationId = commLiveState.value.activeConversationId.orEmpty(),
                activeCallId = commLiveState.value.activeCallSession?.callId.orEmpty(),
                commDao = commDao
            )
            while (isActive) {
                delay(30_000L)
                val liveUser = uiState.value.currentUser
                if (liveUser != null && liveUser.memberId.equals(member.memberId, ignoreCase = true)) {
                    repo.publishPresence(
                        member = liveUser,
                        isOnline = true,
                        activeCallId = commLiveState.value.activeCallSession?.callId.orEmpty(),
                        commDao = commDao
                    )
                }
            }
        }
    }

    private fun stopCommunicationForSession(markOffline: Boolean, actorOverride: MemberEntity? = null) {
        presenceHeartbeatJob?.cancel()
        presenceHeartbeatJob = null
        callRingTimeoutJob?.cancel()
        callRingTimeoutJob = null
        callDurationTickerJob?.cancel()
        callDurationTickerJob = null
        typingClearJob?.cancel()
        typingClearJob = null
        stopIncomingRingtone()
        webRtcManager.endCall()
        webRtcManager.endMeetingMesh()
        voiceManager.releaseAll()
        val actor = actorOverride ?: uiState.value.currentUser
        if (markOffline && actor != null) {
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                runCatching { commFirestore?.publishPresence(actor, isOnline = false, commDao = commDao) }
            }
        }
        commFirestore?.stopListeners()
        commLiveState.value = CommLiveSessionState()
    }

    fun setAppForegroundState(isForeground: Boolean) {
        val member = uiState.value.currentUser ?: return
        viewModelScope.launch {
            commFirestore?.publishPresence(
                member = member,
                isOnline = isForeground,
                typingInConversationId = if (isForeground) "" else "",
                activeCallId = commLiveState.value.activeCallSession?.callId.orEmpty(),
                commDao = commDao
            )
            if (isForeground) {
                commFirestore?.flushPendingQueue(member, commDao)
            }
        }
    }

    fun handleCommunicationIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.getStringExtra(RsgCommunicationNotificationManager.EXTRA_COMM_ACTION) ?: return
        val current = uiState.value.currentUser
        if (current == null || uiState.value.requiresAppEntryUnlock) {
            pendingCommIntent = intent
            return
        }
        executeCommunicationIntent(action, intent)
    }

    private fun consumePendingCommIntentIfReady(member: MemberEntity, unlockedOverride: Boolean = false) {
        val pending = pendingCommIntent ?: return
        if (member.appEntryPassword.isBlank() || unlockedOverride || uiState.value.isAppEntryUnlocked) {
            pendingCommIntent = null
            val action = pending.getStringExtra(RsgCommunicationNotificationManager.EXTRA_COMM_ACTION) ?: return
            executeCommunicationIntent(action, pending)
        }
    }

    private fun executeCommunicationIntent(action: String, intent: Intent) {
        val convId = intent.getStringExtra(RsgCommunicationNotificationManager.EXTRA_CONVERSATION_ID)
        val callId = intent.getStringExtra(RsgCommunicationNotificationManager.EXTRA_CALL_ID)
        val meetingId = intent.getStringExtra(RsgCommunicationNotificationManager.EXTRA_MEETING_ID)
        when (action) {
            RsgCommunicationNotificationManager.ACTION_OPEN_CHAT -> {
                navigateTo(AppModule.COMMUNICATION)
                if (!convId.isNullOrBlank()) openConversation(convId)
            }
            RsgCommunicationNotificationManager.ACTION_OPEN_CALL -> {
                navigateTo(AppModule.COMMUNICATION)
            }
            RsgCommunicationNotificationManager.ACTION_ACCEPT_CALL -> {
                if (!callId.isNullOrBlank()) acceptIncomingCall(callId)
            }
            RsgCommunicationNotificationManager.ACTION_REJECT_CALL -> {
                if (!callId.isNullOrBlank()) rejectIncomingCall(callId)
            }
            RsgCommunicationNotificationManager.ACTION_OPEN_MEETING -> {
                navigateTo(AppModule.COMMUNICATION)
                if (!meetingId.isNullOrBlank()) {
                    val existing = uiState.value.commMeetings.firstOrNull { it.meetingId == meetingId }
                    if (existing != null && existing.password.isBlank()) {
                        joinMeeting(meetingId, "")
                    }
                }
            }
        }
    }

    fun openOrCreateDirectConversation(peer: MemberEntity) {
        val actor = uiState.value.currentUser ?: return
        val convId = CommIdHelper.directConversationId(actor.memberId, peer.memberId)
        val myClean = CommIdHelper.cleanMemberId(actor.memberId)
        val peerClean = CommIdHelper.cleanMemberId(peer.memberId)
        viewModelScope.launch {
            val repo = commFirestore
            if (repo != null) {
                repo.ensureConversation(
                    conversationId = convId,
                    title = "${actor.name} & ${peer.name}",
                    isGroup = false,
                    participantMemberIds = listOf(myClean, peerClean),
                    actor = actor,
                    memberships = uiState.value.cloudSyncStatus.memberships,
                    allMembers = uiState.value.members,
                    commDao = commDao,
                    scope = viewModelScope
                )
            } else {
                val now = System.currentTimeMillis()
                if (commDao.getConversationById(convId) == null) {
                    commDao.insertConversation(
                        ConversationEntity(
                            conversationId = convId,
                            title = "${actor.name} & ${peer.name}",
                            isGroup = false,
                            adminMemberId = myClean,
                            createdAt = now,
                            lastMessageText = "",
                            lastMessageTime = now,
                            participantIdsCsv = "$myClean,$peerClean"
                        )
                    )
                }
            }
            openConversation(convId)
        }
    }

    fun createGroupConversation(title: String, selectedMemberIds: List<String>) {
        val actor = uiState.value.currentUser ?: return
        val cleanTitle = title.trim().ifBlank { "RSG Group Discussion" }
        val convId = "CONV_GRP_${System.currentTimeMillis()}"
        val participants = (selectedMemberIds.map { CommIdHelper.cleanMemberId(it) } + CommIdHelper.cleanMemberId(actor.memberId))
            .filter { it.isNotBlank() }
            .distinct()
        viewModelScope.launch {
            val repo = commFirestore
            if (repo != null) {
                repo.ensureConversation(
                    conversationId = convId,
                    title = cleanTitle,
                    isGroup = true,
                    participantMemberIds = participants,
                    actor = actor,
                    memberships = uiState.value.cloudSyncStatus.memberships,
                    allMembers = uiState.value.members,
                    commDao = commDao,
                    scope = viewModelScope
                )
            } else {
                val now = System.currentTimeMillis()
                commDao.insertConversation(
                    ConversationEntity(
                        conversationId = convId,
                        title = cleanTitle,
                        isGroup = true,
                        adminMemberId = CommIdHelper.cleanMemberId(actor.memberId),
                        createdAt = now,
                        lastMessageText = "",
                        lastMessageTime = now,
                        participantIdsCsv = participants.joinToString(",")
                    )
                )
            }
            openConversation(convId)
            showFeedback("Group created: $cleanTitle")
        }
    }

    fun openConversation(conversationId: String) {
        val member = uiState.value.currentUser ?: return
        commLiveState.value = commLiveState.value.copy(activeConversationId = conversationId)
        viewModelScope.launch {
            commFirestore?.markConversationSeen(conversationId, member.memberId, commDao)
        }
    }

    fun closeConversation() {
        setTypingInConversation(null)
        commLiveState.value = commLiveState.value.copy(activeConversationId = null)
    }

    fun setTypingInConversation(conversationId: String?) {
        val member = uiState.value.currentUser ?: return
        typingClearJob?.cancel()
        val targetConv = conversationId.orEmpty()
        viewModelScope.launch {
            commFirestore?.publishPresence(
                member = member,
                isOnline = true,
                typingInConversationId = targetConv,
                activeCallId = commLiveState.value.activeCallSession?.callId.orEmpty(),
                commDao = commDao
            )
        }
        if (targetConv.isNotBlank()) {
            typingClearJob = viewModelScope.launch {
                delay(3500L)
                commFirestore?.publishPresence(
                    member = member,
                    isOnline = true,
                    typingInConversationId = "",
                    activeCallId = commLiveState.value.activeCallSession?.callId.orEmpty(),
                    commDao = commDao
                )
            }
        }
    }

    fun sendCommunicationMessage(
        conversationId: String,
        text: String,
        attachmentType: String = CommunicationConstants.ATTACH_NONE,
        attachmentUri: String = "",
        attachmentName: String = "",
        localFilePath: String = "",
        replyToMessage: MessageEntity? = null,
        forwardedFrom: String = ""
    ) {
        viewModelScope.launch {
            sendCommunicationMessageInternal(
                conversationId = conversationId,
                text = text,
                attachmentType = attachmentType,
                attachmentUri = attachmentUri,
                attachmentName = attachmentName,
                localFilePath = localFilePath,
                replyToMessage = replyToMessage,
                forwardedFrom = forwardedFrom
            )
        }
    }

    private suspend fun sendCommunicationMessageInternal(
        conversationId: String,
        text: String,
        attachmentType: String = CommunicationConstants.ATTACH_NONE,
        attachmentUri: String = "",
        attachmentName: String = "",
        localFilePath: String = "",
        replyToMessage: MessageEntity? = null,
        forwardedFrom: String = ""
    ): Result<MessageEntity> {
        val actor = uiState.value.currentUser
            ?: return Result.failure(IllegalStateException("Not logged in"))
        val cleanText = text.trim()
        if (cleanText.isBlank() && attachmentType == CommunicationConstants.ATTACH_NONE) {
            return Result.failure(IllegalArgumentException("Empty message"))
        }
        setTypingInConversation(null)
        val conv = commDao.getConversationById(conversationId)
        val partIds = conv?.participantMemberIdsList()?.ifEmpty { listOf(CommIdHelper.cleanMemberId(actor.memberId)) }
            ?: listOf(CommIdHelper.cleanMemberId(actor.memberId))
        val convTitle = conv?.title ?: "RSG Chat"
        val isGrp = conv?.isGroup ?: false
        val repo = commFirestore
        return if (repo != null) {
            val res = repo.sendMessage(
                conversationId = conversationId,
                conversationTitle = convTitle,
                isGroup = isGrp,
                participantMemberIds = partIds,
                actor = actor,
                text = cleanText,
                attachmentType = attachmentType,
                attachmentName = attachmentName,
                attachmentUri = attachmentUri,
                localFilePath = localFilePath,
                replyToMessageId = replyToMessage?.messageId.orEmpty(),
                replyToText = replyToMessage?.let { "${it.senderName}: ${it.text.ifBlank { it.attachmentType }}" }.orEmpty(),
                forwardedFrom = forwardedFrom,
                memberships = uiState.value.cloudSyncStatus.memberships,
                allMembers = uiState.value.members,
                commDao = commDao,
                scope = viewModelScope
            )
            if (res.isFailure) {
                showFeedback(
                    "Cloud message failed: ${res.exceptionOrNull()?.localizedMessage ?: "Check connection & Google Sign-In"}",
                    isError = true
                )
            }
            res
        } else {
            val now = System.currentTimeMillis()
            val msg = MessageEntity(
                messageId = "MSG_${now}_${(100..999).random()}",
                conversationId = conversationId,
                senderId = CommIdHelper.cleanMemberId(actor.memberId),
                senderName = actor.name,
                text = cleanText,
                attachmentType = attachmentType,
                attachmentUri = attachmentUri,
                attachmentName = attachmentName,
                localFilePath = localFilePath,
                replyToMessageId = replyToMessage?.messageId.orEmpty(),
                replyToText = replyToMessage?.let { "${it.senderName}: ${it.text.ifBlank { it.attachmentType }}" }.orEmpty(),
                forwardedFrom = forwardedFrom,
                deliveredToCsv = CommIdHelper.cleanMemberId(actor.memberId),
                seenByCsv = CommIdHelper.cleanMemberId(actor.memberId),
                timestamp = now,
                deliveryStatus = CommunicationConstants.STATUS_SENT,
                syncStatus = CommunicationConstants.SYNC_PENDING
            )
            commDao.insertMessage(msg)
            conv?.let {
                commDao.insertConversation(it.copy(lastMessageText = cleanText.ifBlank { "[$attachmentType]" }, lastMessageTime = now))
            }
            Result.success(msg)
        }
    }

    fun sendPhotoAttachment(conversationId: String, uri: Uri, caption: String = "") {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val res = RsgAttachmentCodec.encodeImageFromUri(getApplication(), uri)
            if (res.success) {
                sendCommunicationMessageInternal(
                    conversationId = conversationId,
                    text = caption,
                    attachmentType = res.attachmentType,
                    attachmentUri = res.dataUri,
                    attachmentName = res.fileName,
                    localFilePath = res.localFilePath
                )
            } else {
                showFeedback(res.errorMessage ?: "Image upload failed.", isError = true)
            }
        }
    }

    fun sendPdfAttachment(conversationId: String, uri: Uri, caption: String = "") {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val res = RsgAttachmentCodec.encodePdfFromUri(getApplication(), uri)
            if (res.success) {
                sendCommunicationMessageInternal(
                    conversationId = conversationId,
                    text = caption,
                    attachmentType = res.attachmentType,
                    attachmentUri = res.dataUri,
                    attachmentName = res.fileName,
                    localFilePath = res.localFilePath
                )
            } else {
                showFeedback(res.errorMessage ?: "PDF upload failed.", isError = true)
            }
        }
    }

    fun startVoiceRecording() {
        val res = voiceManager.startRecording()
        if (res.isFailure) {
            showFeedback("Unable to start voice recording: ${res.exceptionOrNull()?.localizedMessage ?: "Mic busy"}", isError = true)
        }
    }

    fun stopAndSendVoiceRecording(conversationId: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val res = voiceManager.stopAndEncodeRecording()
            if (res.success) {
                sendCommunicationMessageInternal(
                    conversationId = conversationId,
                    text = "Voice Message",
                    attachmentType = res.attachmentType,
                    attachmentUri = res.dataUri,
                    attachmentName = res.fileName,
                    localFilePath = res.localFilePath
                )
            } else {
                showFeedback(res.errorMessage ?: "Voice note could not be sent.", isError = true)
            }
        }
    }

    fun cancelVoiceRecording() {
        voiceManager.cancelRecording()
    }

    fun togglePlayVoiceNote(msg: MessageEntity) {
        val ok = voiceManager.togglePlayVoiceMessage(msg)
        if (!ok) {
            showFeedback("Unable to play voice message.", isError = true)
        }
    }

    fun editCommunicationMessage(message: MessageEntity, newText: String) {
        val trimmed = newText.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            val repo = commFirestore
            if (repo != null) {
                repo.editMessage(message, trimmed, commDao)
            } else {
                commDao.insertMessage(message.copy(text = trimmed, isEdited = true))
            }
        }
    }

    fun deleteCommunicationMessage(message: MessageEntity) {
        viewModelScope.launch {
            val repo = commFirestore
            if (repo != null) {
                repo.deleteMessage(message, commDao)
            } else {
                commDao.insertMessage(message.copy(isDeleted = true, text = "This message was deleted"))
            }
        }
    }

    fun forwardCommunicationMessage(sourceMsg: MessageEntity, targetMember: MemberEntity) {
        val actor = uiState.value.currentUser ?: return
        val convId = CommIdHelper.directConversationId(actor.memberId, targetMember.memberId)
        val myClean = CommIdHelper.cleanMemberId(actor.memberId)
        val peerClean = CommIdHelper.cleanMemberId(targetMember.memberId)
        viewModelScope.launch {
            commFirestore?.ensureConversation(
                conversationId = convId,
                title = "${actor.name} & ${targetMember.name}",
                isGroup = false,
                participantMemberIds = listOf(myClean, peerClean),
                actor = actor,
                memberships = uiState.value.cloudSyncStatus.memberships,
                allMembers = uiState.value.members,
                commDao = commDao,
                scope = viewModelScope
            )
            sendCommunicationMessage(
                conversationId = convId,
                text = sourceMsg.text,
                attachmentType = sourceMsg.attachmentType,
                attachmentUri = sourceMsg.attachmentUri,
                attachmentName = sourceMsg.attachmentName,
                localFilePath = sourceMsg.localFilePath,
                forwardedFrom = sourceMsg.senderName
            )
            showFeedback("Message forwarded to ${targetMember.name}")
        }
    }

    fun forwardMessageToConversation(sourceMsg: MessageEntity, targetConv: ConversationEntity) {
        sendCommunicationMessage(
            conversationId = targetConv.conversationId,
            text = sourceMsg.text,
            attachmentType = sourceMsg.attachmentType,
            attachmentUri = sourceMsg.attachmentUri,
            attachmentName = sourceMsg.attachmentName,
            localFilePath = sourceMsg.localFilePath,
            forwardedFrom = sourceMsg.senderName
        )
        showFeedback("Forwarded to ${targetConv.title}")
    }

    // ==================== 1-ON-1 WEBRTC VOICE & VIDEO CALLING ====================

    fun startOneToOneCall(peerMemberId: String, peerName: String, callType: String) {
        val caller = uiState.value.currentUser ?: return
        val repo = commFirestore
        if (repo == null || repo.currentUid().isNullOrBlank()) {
            showFeedback("Please sign in to RSG Cloud before placing voice or video calls.", isError = true)
            return
        }
        if (commLiveState.value.activeCallSession != null) {
            showFeedback("You already have an active call in progress.", isError = true)
            return
        }
        viewModelScope.launch {
            val peerMember = uiState.value.members.firstOrNull {
                it.memberId.equals(peerMemberId, ignoreCase = true)
            }
            val peerUid = repo.resolvePeerUid(
                targetMemberId = peerMemberId,
                targetEmail = peerMember?.email.orEmpty(),
                memberships = uiState.value.cloudSyncStatus.memberships
            ) ?: repo.lookupPeerUidRemote(peerMemberId)

            if (peerUid.isNullOrBlank()) {
                showFeedback(
                    "$peerName must sign in to RSG Cloud at least once before receiving calls.",
                    isError = true
                )
                return@launch
            }
            val callerUid = repo.currentUid() ?: return@launch
            val callId = "CALL_${System.currentTimeMillis()}_${(100..999).random()}"
            val isVideo = callType == CommunicationConstants.CALL_VIDEO
            val participantUids = listOf(callerUid, peerUid)

            val pendingDoc = CallSignalingDoc(
                callId = callId,
                callerMemberId = CommIdHelper.cleanMemberId(caller.memberId),
                callerUid = callerUid,
                callerName = caller.name,
                receiverMemberId = CommIdHelper.cleanMemberId(peerMemberId),
                receiverUid = peerUid,
                receiverName = peerName,
                participantUids = participantUids,
                callType = callType,
                state = CommunicationConstants.CALL_CALLING,
                startedAtMillis = System.currentTimeMillis()
            )
            commLiveState.value = commLiveState.value.copy(
                activeCallSession = pendingDoc,
                callDurationSeconds = 0L
            )

            val offerDeferred = CompletableDeferred<String>()
            webRtcManager.startOutgoingCall(
                isVideo = isVideo,
                onOfferCreated = { sdp ->
                    if (!offerDeferred.isCompleted) offerDeferred.complete(sdp)
                },
                onLocalIceCandidate = { ice ->
                    viewModelScope.launch {
                        repo.addCallIceCandidate(
                            callId = callId,
                            isCallerSide = true,
                            participantUids = participantUids,
                            sdpMid = ice.sdpMid.orEmpty(),
                            sdpMLineIndex = ice.sdpMLineIndex,
                            candidate = ice.sdp
                        )
                    }
                },
                onStateChanged = { st ->
                    if (st == "FAILED") {
                        if (!offerDeferred.isCompleted) offerDeferred.complete("")
                        if (commLiveState.value.activeCallSession?.callId == callId) {
                            viewModelScope.launch {
                                terminateCallWithState(callId, CommunicationConstants.CALL_FAILED)
                            }
                        }
                    }
                }
            )

            val sdpOffer = withTimeoutOrNull(8000L) { offerDeferred.await() }
            if (sdpOffer.isNullOrBlank()) {
                webRtcManager.endCall()
                commLiveState.value = commLiveState.value.copy(activeCallSession = null)
                showFeedback("Unable to initialize microphone/media offer for call.", isError = true)
                return@launch
            }

            val finalOffer = sdpOffer
            val createRes = repo.createOutgoingCall(
                callId = callId,
                caller = caller,
                receiverId = peerMemberId,
                receiverUid = peerUid,
                receiverName = peerName,
                callType = callType,
                sdpOffer = finalOffer,
                commDao = commDao
            )
            if (createRes.isFailure) {
                webRtcManager.endCall()
                commLiveState.value = commLiveState.value.copy(activeCallSession = null)
                showFeedback(
                    "Call failed to reach $peerName: ${createRes.exceptionOrNull()?.localizedMessage ?: "Network error"}",
                    isError = true
                )
                return@launch
            }

            val created = createRes.getOrThrow()
            commLiveState.value = commLiveState.value.copy(activeCallSession = created)
            repo.observeRemoteIceCandidates(callId, listenToCallerSide = false, scope = viewModelScope) { remoteIce ->
                webRtcManager.addRemoteIceCandidate(remoteIce.sdpMid, remoteIce.sdpMLineIndex, remoteIce.candidate)
            }
            startCallRingTimeout(callId, isCaller = true, peerMemberId = peerMemberId, peerUid = peerUid, callerName = caller.name, callType = callType)
        }
    }

    private suspend fun handleIncomingCallSignal(call: CallSignalingDoc) {
        val myUid = commFirestore?.currentUid() ?: return
        val myMemberId = CommIdHelper.cleanMemberId(uiState.value.currentUser?.memberId.orEmpty())
        val matchesMe = (myMemberId.isNotBlank() && call.receiverMemberId.equals(myMemberId, ignoreCase = true)) ||
            (call.receiverUid == myUid && call.callerUid != myUid)
        if (!matchesMe || (myMemberId.isNotBlank() && call.callerMemberId.equals(myMemberId, ignoreCase = true))) return
        val currentActive = commLiveState.value.activeCallSession
        val currentIncoming = commLiveState.value.incomingCallSession
        if (currentActive?.callId == call.callId || currentIncoming?.callId == call.callId) return

        // If busy on another call, still update RINGING notification
        commLiveState.value = commLiveState.value.copy(incomingCallSession = call)
        if (call.state == CommunicationConstants.CALL_CALLING) {
            commFirestore?.updateCallState(call.callId, CommunicationConstants.CALL_RINGING, commDao = commDao)
        }
        RsgCommunicationNotificationManager.showIncomingCallNotification(
            context = getApplication(),
            callId = call.callId,
            callerName = call.callerName,
            callType = call.callType
        )
        startIncomingRingtone()
        startCallRingTimeout(
            callId = call.callId,
            isCaller = false,
            peerMemberId = call.callerMemberId,
            peerUid = call.callerUid,
            callerName = call.callerName,
            callType = call.callType
        )
    }

    private suspend fun handleRemoteCallStateUpdate(doc: CallSignalingDoc) {
        val active = commLiveState.value.activeCallSession
        val incoming = commLiveState.value.incomingCallSession
        if (incoming?.callId == doc.callId &&
            doc.state in listOf(
                CommunicationConstants.CALL_ACCEPTED,
                CommunicationConstants.CALL_REJECTED,
                CommunicationConstants.CALL_MISSED,
                CommunicationConstants.CALL_ENDED,
                CommunicationConstants.CALL_FAILED
            )
        ) {
            callRingTimeoutJob?.cancel()
            stopIncomingRingtone()
            RsgCommunicationNotificationManager.cancelCallNotification(getApplication(), doc.callId)
            commLiveState.value = commLiveState.value.copy(incomingCallSession = null)
            if (doc.state == CommunicationConstants.CALL_MISSED) {
                RsgCommunicationNotificationManager.showMissedCallNotification(
                    context = getApplication(),
                    callId = doc.callId,
                    callerName = doc.callerName,
                    callType = doc.callType
                )
            }
        }

        if (active?.callId == doc.callId) {
            commLiveState.value = commLiveState.value.copy(activeCallSession = doc)
            when (doc.state) {
                CommunicationConstants.CALL_ACCEPTED -> {
                    callRingTimeoutJob?.cancel()
                    stopIncomingRingtone()
                    if (doc.sdpAnswer.isNotBlank() && lastAppliedAnswerCallId != doc.callId) {
                        lastAppliedAnswerCallId = doc.callId
                        webRtcManager.applyRemoteAnswer(doc.sdpAnswer)
                    }
                    startCallDurationTicker(
                        if (doc.connectedAtMillis > 0L) doc.connectedAtMillis else System.currentTimeMillis()
                    )
                }
                CommunicationConstants.CALL_REJECTED,
                CommunicationConstants.CALL_MISSED,
                CommunicationConstants.CALL_ENDED,
                CommunicationConstants.CALL_FAILED -> {
                    callRingTimeoutJob?.cancel()
                    callDurationTickerJob?.cancel()
                    stopIncomingRingtone()
                    RsgCommunicationNotificationManager.cancelCallNotification(getApplication(), doc.callId)
                    commFirestore?.stopCallCandidateListeners(doc.callId)
                    webRtcManager.endCall()
                    commLiveState.value = commLiveState.value.copy(
                        activeCallSession = null,
                        callDurationSeconds = 0L
                    )
                    if (doc.state == CommunicationConstants.CALL_REJECTED) {
                        showFeedback("${doc.receiverName} declined the call.")
                    } else if (doc.state == CommunicationConstants.CALL_MISSED) {
                        showFeedback("No answer from ${doc.receiverName}.")
                    } else if (doc.state == CommunicationConstants.CALL_FAILED) {
                        showFeedback("Call connection failed.", isError = true)
                    }
                }
            }
        }
    }

    fun acceptIncomingCall(callId: String) {
        val repo = commFirestore ?: return
        val call = commLiveState.value.incomingCallSession?.takeIf { it.callId == callId }
            ?: repo.liveCalls.value[callId]
            ?: return
        val isVideo = call.callType == CommunicationConstants.CALL_VIDEO
        val ctx = getApplication<Application>()
        val hasAudioPerm = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val hasCameraPerm = !isVideo || ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (!hasAudioPerm || !hasCameraPerm) {
            commLiveState.value = commLiveState.value.copy(incomingCallSession = call)
            showFeedback("Please allow microphone/camera permission and tap Accept.", isError = true)
            return
        }
        callRingTimeoutJob?.cancel()
        stopIncomingRingtone()
        RsgCommunicationNotificationManager.cancelCallNotification(getApplication(), callId)
        commLiveState.value = commLiveState.value.copy(
            incomingCallSession = null,
            activeCallSession = call.copy(state = CommunicationConstants.CALL_ACCEPTED),
            callDurationSeconds = 0L
        )
        viewModelScope.launch {
            val answerDeferred = CompletableDeferred<String>()
            webRtcManager.acceptIncomingCall(
                isVideo = isVideo,
                remoteOfferSdp = call.sdpOffer,
                onAnswerCreated = { sdp ->
                    if (!answerDeferred.isCompleted) answerDeferred.complete(sdp)
                },
                onLocalIceCandidate = { ice ->
                    viewModelScope.launch {
                        repo.addCallIceCandidate(
                            callId = callId,
                            isCallerSide = false,
                            participantUids = call.participantUids,
                            sdpMid = ice.sdpMid.orEmpty(),
                            sdpMLineIndex = ice.sdpMLineIndex,
                            candidate = ice.sdp
                        )
                    }
                },
                onStateChanged = { st ->
                    if (st == "FAILED") {
                        if (!answerDeferred.isCompleted) answerDeferred.complete("")
                        if (commLiveState.value.activeCallSession?.callId == callId) {
                            viewModelScope.launch {
                                terminateCallWithState(callId, CommunicationConstants.CALL_FAILED)
                            }
                        }
                    }
                }
            )
            repo.observeRemoteIceCandidates(callId, listenToCallerSide = true, scope = viewModelScope) { remoteIce ->
                webRtcManager.addRemoteIceCandidate(remoteIce.sdpMid, remoteIce.sdpMLineIndex, remoteIce.candidate)
            }
            val sdpAnswer = withTimeoutOrNull(8000L) { answerDeferred.await() } ?: ""
            if (sdpAnswer.isBlank() && webRtcManager.isNativeSupported) {
                terminateCallWithState(callId, CommunicationConstants.CALL_FAILED)
                showFeedback("Unable to establish audio/video stream for call.", isError = true)
                return@launch
            }
            val connectedAt = System.currentTimeMillis()
            repo.updateCallState(
                callId = callId,
                newState = CommunicationConstants.CALL_ACCEPTED,
                sdpAnswer = sdpAnswer,
                connectedAtMillis = connectedAt,
                commDao = commDao
            )
            startCallDurationTicker(connectedAt)
        }
    }

    fun rejectIncomingCall(callId: String) {
        callRingTimeoutJob?.cancel()
        stopIncomingRingtone()
        RsgCommunicationNotificationManager.cancelCallNotification(getApplication(), callId)
        commLiveState.value = commLiveState.value.copy(incomingCallSession = null)
        viewModelScope.launch {
            commFirestore?.updateCallState(
                callId = callId,
                newState = CommunicationConstants.CALL_REJECTED,
                endedAtMillis = System.currentTimeMillis(),
                durationSeconds = 0L,
                commDao = commDao
            )
        }
    }

    fun endActiveCall() {
        val active = commLiveState.value.activeCallSession ?: return
        viewModelScope.launch {
            val endState = if (active.state == CommunicationConstants.CALL_ACCEPTED || commLiveState.value.callDurationSeconds > 0L) {
                CommunicationConstants.CALL_ENDED
            } else {
                CommunicationConstants.CALL_MISSED
            }
            terminateCallWithState(active.callId, endState)
        }
    }

    private suspend fun terminateCallWithState(callId: String, targetState: String) {
        val active = commLiveState.value.activeCallSession
        val now = System.currentTimeMillis()
        val durSec = if (active != null && active.callId == callId && active.connectedAtMillis > 0L) {
            ((now - active.connectedAtMillis) / 1000L).coerceAtLeast(commLiveState.value.callDurationSeconds)
        } else {
            commLiveState.value.callDurationSeconds
        }
        callRingTimeoutJob?.cancel()
        callDurationTickerJob?.cancel()
        stopIncomingRingtone()
        RsgCommunicationNotificationManager.cancelCallNotification(getApplication(), callId)
        commFirestore?.stopCallCandidateListeners(callId)
        webRtcManager.endCall()
        commLiveState.value = commLiveState.value.copy(
            activeCallSession = null,
            incomingCallSession = null,
            callDurationSeconds = 0L
        )
        commFirestore?.updateCallState(
            callId = callId,
            newState = targetState,
            endedAtMillis = now,
            durationSeconds = durSec,
            commDao = commDao
        )
    }

    private fun startCallRingTimeout(
        callId: String,
        isCaller: Boolean,
        peerMemberId: String,
        peerUid: String,
        callerName: String,
        callType: String
    ) {
        callRingTimeoutJob?.cancel()
        callRingTimeoutJob = viewModelScope.launch {
            delay(CommunicationConstants.CALL_RING_TIMEOUT_MS)
            val active = commLiveState.value.activeCallSession
            val incoming = commLiveState.value.incomingCallSession
            val stillRinging = (active?.callId == callId && active.state in listOf(CommunicationConstants.CALL_CALLING, CommunicationConstants.CALL_RINGING)) ||
                (incoming?.callId == callId)
            if (stillRinging) {
                stopIncomingRingtone()
                RsgCommunicationNotificationManager.cancelCallNotification(getApplication(), callId)
                commFirestore?.stopCallCandidateListeners(callId)
                if (active?.callId == callId) webRtcManager.endCall()
                commLiveState.value = commLiveState.value.copy(
                    activeCallSession = if (active?.callId == callId) null else active,
                    incomingCallSession = if (incoming?.callId == callId) null else incoming
                )
                commFirestore?.updateCallState(
                    callId = callId,
                    newState = CommunicationConstants.CALL_MISSED,
                    endedAtMillis = System.currentTimeMillis(),
                    durationSeconds = 0L,
                    commDao = commDao
                )
                if (isCaller) {
                    val actor = uiState.value.currentUser
                    val myUid = commFirestore?.currentUid().orEmpty()
                    if (actor != null && myUid.isNotBlank() && peerUid.isNotBlank()) {
                        commFirestore?.pushCommNotification(
                            recipientMemberId = peerMemberId,
                            recipientUid = peerUid,
                            senderMemberId = CommIdHelper.cleanMemberId(actor.memberId),
                            senderUid = myUid,
                            title = "Missed ${if (callType == CommunicationConstants.CALL_VIDEO) "Video" else "Audio"} Call",
                            message = "Missed call from ${actor.name}",
                            type = CommunicationConstants.NOTIF_MISSED_CALL,
                            referenceId = callId
                        )
                    }
                } else {
                    RsgCommunicationNotificationManager.showMissedCallNotification(
                        context = getApplication(),
                        callId = callId,
                        callerName = callerName,
                        callType = callType
                    )
                }
            }
        }
    }

    private fun startCallDurationTicker(connectedAtMillis: Long) {
        if (callDurationTickerJob?.isActive == true) return
        callDurationTickerJob = viewModelScope.launch {
            while (isActive) {
                val secs = ((System.currentTimeMillis() - connectedAtMillis) / 1000L).coerceAtLeast(0L)
                commLiveState.value = commLiveState.value.copy(callDurationSeconds = secs)
                delay(1000L)
            }
        }
    }

    private fun startIncomingRingtone() {
        stopIncomingRingtone()
        runCatching {
            val ctx = getApplication<Application>()
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            val rt = RingtoneManager.getRingtone(ctx, uri)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                rt?.isLooping = true
            }
            rt?.play()
            incomingRingtone = rt
            val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib?.vibrate(VibrationEffect.createOneShot(500L, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    }

    private fun stopIncomingRingtone() {
        runCatching { incomingRingtone?.stop() }
        incomingRingtone = null
    }

    fun toggleCallMicMute() {
        webRtcManager.setMicMuted(!webRtcManager.isMicMutedFlow.value)
    }

    fun toggleCallSpeaker() {
        webRtcManager.setSpeakerphone(!webRtcManager.isSpeakerOnFlow.value)
    }

    fun toggleCallCamera() {
        webRtcManager.setCameraEnabled(!webRtcManager.isCameraEnabledFlow.value)
    }

    fun switchCallCamera() {
        webRtcManager.switchCamera()
    }

    // ==================== GROUP VIDEO MEETINGS & HOST MODERATION ====================

    fun createInstantMeeting(title: String, agenda: String, password: String) {
        val user = uiState.value.currentUser ?: return
        val meetingId = "RSG-MTG-${System.currentTimeMillis().toString().takeLast(6)}"
        val meeting = MeetingRecordEntity(
            meetingId = meetingId,
            title = title.trim().ifBlank { "RSG Instant Meeting" },
            agenda = agenda.trim(),
            organizerId = CommIdHelper.cleanMemberId(user.memberId),
            organizerName = user.name,
            password = password.trim(),
            scheduledStartTime = System.currentTimeMillis(),
            durationMinutes = 60,
            status = CommunicationConstants.MEETING_ONGOING,
            isInstant = true,
            syncStatus = CommunicationConstants.SYNC_PENDING
        )
        viewModelScope.launch {
            val created = commFirestore?.createMeeting(
                meeting = meeting,
                allMembers = uiState.value.members,
                memberships = uiState.value.cloudSyncStatus.memberships,
                commDao = commDao
            )?.getOrDefault(meeting) ?: run {
                commDao.insertMeeting(meeting)
                meeting
            }
            joinMeeting(created.meetingId, created.password)
        }
    }

    fun scheduleCommunicationMeeting(
        title: String,
        agenda: String,
        password: String,
        scheduledStartTime: Long,
        durationMinutes: Int
    ) {
        val user = uiState.value.currentUser ?: return
        val meetingId = "RSG-MTG-${System.currentTimeMillis().toString().takeLast(6)}"
        val meeting = MeetingRecordEntity(
            meetingId = meetingId,
            title = title.trim().ifBlank { "RSG Meeting" },
            agenda = agenda.trim(),
            organizerId = CommIdHelper.cleanMemberId(user.memberId),
            organizerName = user.name,
            password = password.trim(),
            scheduledStartTime = scheduledStartTime,
            durationMinutes = durationMinutes.coerceIn(5, 720),
            status = CommunicationConstants.MEETING_UPCOMING,
            isInstant = false,
            syncStatus = CommunicationConstants.SYNC_PENDING
        )
        viewModelScope.launch {
            if (commFirestore != null) {
                commFirestore.createMeeting(
                    meeting = meeting,
                    allMembers = uiState.value.members,
                    memberships = uiState.value.cloudSyncStatus.memberships,
                    commDao = commDao
                )
            } else {
                commDao.insertMeeting(meeting)
            }
            showFeedback("Meeting scheduled: $meetingId")
        }
    }

    fun joinMeeting(meetingId: String, password: String) {
        val user = uiState.value.currentUser ?: return
        val cleanId = CommIdHelper.sanitizeId(meetingId)
        viewModelScope.launch {
            val meeting = uiState.value.commMeetings.firstOrNull { it.meetingId.equals(cleanId, ignoreCase = true) }
                ?: commDao.getMeetingById(cleanId)
            if (meeting == null) {
                showFeedback("Meeting '$cleanId' not found. Ask host to verify Meeting ID.", isError = true)
                return@launch
            }
            if (meeting.status == CommunicationConstants.MEETING_CANCELLED ||
                meeting.status == CommunicationConstants.MEETING_COMPLETED
            ) {
                showFeedback("This meeting has ended or been cancelled.", isError = true)
                return@launch
            }
            if (meeting.password.isNotBlank() && meeting.password.trim() != password.trim()) {
                showFeedback("Incorrect meeting password.", isError = true)
                return@launch
            }

            val repo = commFirestore
            val attendance = if (repo != null) {
                repo.joinMeetingRoom(
                    meeting = meeting,
                    member = user,
                    audioMuted = false,
                    videoEnabled = true,
                    commDao = commDao
                ).getOrNull()
            } else {
                val now = System.currentTimeMillis()
                val att = MeetingAttendanceEntity(
                    meetingId = cleanId,
                    memberId = CommIdHelper.cleanMemberId(user.memberId),
                    memberName = user.name,
                    joinedAt = now
                )
                commDao.insertAttendance(att)
                commDao.insertMeetingParticipant(
                    MeetingParticipantEntity(
                        meetingId = cleanId,
                        memberId = CommIdHelper.cleanMemberId(user.memberId),
                        memberName = user.name,
                        role = if (meeting.organizerId.equals(user.memberId, ignoreCase = true)) "HOST" else "PARTICIPANT",
                        isAudioMuted = false,
                        isVideoEnabled = true,
                        joinedTime = now
                    )
                )
                att
            }

            commLiveState.value = commLiveState.value.copy(
                activeMeetingSession = meeting,
                activeMeetingJoinedAt = attendance?.joinedAt ?: System.currentTimeMillis()
            )

            val myUid = repo?.currentUid().orEmpty()
            if (myUid.isNotBlank()) {
                webRtcManager.startMeetingMesh(
                    localUid = myUid,
                    enableVideo = true,
                    audioMuted = false
                ) { toUid, sigType, sdpOrCand, mid, idx ->
                    val targetPeer = commLiveState.value.activeMeetingParticipants.firstOrNull { it.uid == toUid }
                    viewModelScope.launch {
                        repo?.sendMeetingSignal(
                            meetingId = cleanId,
                            fromMemberId = user.memberId,
                            toUid = toUid,
                            toMemberId = targetPeer?.memberId ?: "PEER",
                            signalType = sigType,
                            sdpOrCandidate = sdpOrCand,
                            sdpMid = mid,
                            sdpMLineIndex = idx
                        )
                    }
                }

                repo?.startMeetingRoomListeners(
                    meetingId = cleanId,
                    myMemberId = user.memberId,
                    commDao = commDao,
                    scope = viewModelScope,
                    onParticipantsChanged = { participants ->
                        commLiveState.value = commLiveState.value.copy(activeMeetingParticipants = participants)
                        val cleanMe = CommIdHelper.cleanMemberId(user.memberId)
                        val myParticipant = participants.firstOrNull {
                            CommIdHelper.cleanMemberId(it.memberId) == cleanMe
                        }
                        if (myParticipant != null) {
                            if (myParticipant.mutedByHost && !webRtcManager.isMicMutedFlow.value) {
                                webRtcManager.setMicMuted(true)
                                showFeedback("Host muted your microphone.")
                            }
                            if (myParticipant.cameraDisabledByHost && webRtcManager.isCameraEnabledFlow.value) {
                                webRtcManager.setCameraEnabled(false)
                                showFeedback("Host disabled your camera.")
                            }
                            if (!myParticipant.isActiveInRoom) {
                                viewModelScope.launch {
                                    leaveActiveMeeting()
                                    showFeedback("You were removed from the meeting by Host.")
                                }
                            }
                        }
                        val remoteUids = participants
                            .filter { it.isActiveInRoom && it.uid.isNotBlank() && it.uid != myUid }
                            .map { it.uid }
                            .toSet()
                        webRtcManager.syncMeetingPeers(remoteUids)
                    },
                    onSignalReceived = { sig ->
                        webRtcManager.handleMeetingSignal(
                            fromUid = sig.fromUid,
                            signalType = sig.signalType,
                            sdpOrCandidate = sig.sdpOrCandidate,
                            sdpMid = sig.sdpMid,
                            sdpMLineIndex = sig.sdpMLineIndex
                        )
                    }
                )
            }
        }
    }

    fun leaveActiveMeeting() {
        val active = commLiveState.value.activeMeetingSession ?: return
        val user = uiState.value.currentUser ?: return
        val joinedAt = commLiveState.value.activeMeetingJoinedAt
        commFirestore?.stopMeetingRoomListeners()
        webRtcManager.endMeetingMesh()
        commLiveState.value = commLiveState.value.copy(
            activeMeetingSession = null,
            activeMeetingJoinedAt = 0L,
            activeMeetingParticipants = emptyList()
        )
        viewModelScope.launch {
            commFirestore?.leaveMeetingRoom(active.meetingId, user.memberId, joinedAt, commDao)
        }
    }

    fun endMeetingForAll(meeting: MeetingRecordEntity) {
        viewModelScope.launch {
            commFirestore?.updateMeetingStatus(
                meeting = meeting,
                newStatus = CommunicationConstants.MEETING_COMPLETED,
                allMembers = uiState.value.members,
                memberships = uiState.value.cloudSyncStatus.memberships,
                commDao = commDao
            ) ?: commDao.insertMeeting(meeting.copy(status = CommunicationConstants.MEETING_COMPLETED))
            if (commLiveState.value.activeMeetingSession?.meetingId == meeting.meetingId) {
                leaveActiveMeeting()
            }
            showFeedback("Meeting ended: ${meeting.title}")
        }
    }

    fun cancelScheduledMeeting(meeting: MeetingRecordEntity) {
        viewModelScope.launch {
            commFirestore?.updateMeetingStatus(
                meeting = meeting,
                newStatus = CommunicationConstants.MEETING_CANCELLED,
                allMembers = uiState.value.members,
                memberships = uiState.value.cloudSyncStatus.memberships,
                commDao = commDao
            ) ?: commDao.insertMeeting(meeting.copy(status = CommunicationConstants.MEETING_CANCELLED))
            showFeedback("Meeting cancelled: ${meeting.title}")
        }
    }

    fun toggleMeetingMicMute() {
        val active = commLiveState.value.activeMeetingSession ?: return
        val user = uiState.value.currentUser ?: return
        val myClean = CommIdHelper.cleanMemberId(user.memberId)
        val me = commLiveState.value.activeMeetingParticipants.firstOrNull {
            CommIdHelper.cleanMemberId(it.memberId) == myClean
        }
        val targetMuted = !webRtcManager.isMicMutedFlow.value
        if (!targetMuted && me?.mutedByHost == true && me.role != "HOST") {
            showFeedback("Microphone locked by Meeting Host.", isError = true)
            return
        }
        webRtcManager.setMicMuted(targetMuted)
        viewModelScope.launch {
            commFirestore?.updateOwnMeetingMediaState(
                meetingId = active.meetingId,
                memberId = user.memberId,
                audioMuted = targetMuted,
                videoEnabled = webRtcManager.isCameraEnabledFlow.value,
                isActiveInRoom = true,
                commDao = commDao
            )
        }
    }

    fun toggleMeetingCamera() {
        val active = commLiveState.value.activeMeetingSession ?: return
        val user = uiState.value.currentUser ?: return
        val myClean = CommIdHelper.cleanMemberId(user.memberId)
        val me = commLiveState.value.activeMeetingParticipants.firstOrNull {
            CommIdHelper.cleanMemberId(it.memberId) == myClean
        }
        val targetEnabled = !webRtcManager.isCameraEnabledFlow.value
        if (targetEnabled && me?.cameraDisabledByHost == true && me.role != "HOST") {
            showFeedback("Camera disabled by Meeting Host.", isError = true)
            return
        }
        webRtcManager.setCameraEnabled(targetEnabled)
        viewModelScope.launch {
            commFirestore?.updateOwnMeetingMediaState(
                meetingId = active.meetingId,
                memberId = user.memberId,
                audioMuted = webRtcManager.isMicMutedFlow.value,
                videoEnabled = targetEnabled,
                isActiveInRoom = true,
                commDao = commDao
            )
        }
    }

    fun moderateMeetingParticipant(
        target: MeetingParticipantEntity,
        muteAudio: Boolean? = null,
        disableCamera: Boolean? = null,
        promoteCoHost: Boolean? = null,
        removeFromRoom: Boolean = false
    ) {
        val active = commLiveState.value.activeMeetingSession ?: return
        viewModelScope.launch {
            commFirestore?.moderateMeetingParticipant(
                meetingId = active.meetingId,
                target = target,
                muteAudio = muteAudio,
                disableCamera = disableCamera,
                promoteCoHost = promoteCoHost,
                removeFromRoom = removeFromRoom,
                commDao = commDao
            )
        }
    }

    // ==================== COMMUNICATION NOTIFICATIONS ====================

    fun markNotificationRead(notification: NotificationRecordEntity) {
        viewModelScope.launch {
            commFirestore?.markNotificationRead(notification, commDao)
                ?: commDao.insertNotification(notification.copy(isRead = true))
        }
    }

    fun markAllNotificationsRead() {
        val member = uiState.value.currentUser ?: return
        viewModelScope.launch {
            commFirestore?.markAllNotificationsRead(member.memberId, commDao)
                ?: commDao.markAllNotificationsRead(CommIdHelper.cleanMemberId(member.memberId))
        }
    }

    fun handleNotificationTap(notif: NotificationRecordEntity) {
        markNotificationRead(notif)
        when (notif.type) {
            CommunicationConstants.NOTIF_MESSAGE -> {
                if (notif.referenceId.isNotBlank()) {
                    navigateTo(AppModule.COMMUNICATION)
                    openConversation(notif.referenceId)
                }
            }
            CommunicationConstants.NOTIF_MEETING_INVITE,
            CommunicationConstants.NOTIF_MEETING_REMINDER -> {
                val mtg = uiState.value.commMeetings.firstOrNull { it.meetingId == notif.referenceId }
                if (mtg != null && mtg.password.isBlank()) {
                    joinMeeting(mtg.meetingId, "")
                } else {
                    navigateTo(AppModule.COMMUNICATION)
                }
            }
            else -> navigateTo(AppModule.COMMUNICATION)
        }
    }
}


