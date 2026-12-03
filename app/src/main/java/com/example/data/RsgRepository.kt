package com.example.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.withContext
import kotlin.math.round

data class CloudWriteOutcome(
    val savedLocally: Boolean = true,
    val cloudSynced: Boolean = false,
    val firestoreActive: Boolean = false,
    val cloudErrorMessage: String? = null
)

class RsgRepository(
    private val dao: RsgDao,
    private val firestoreSync: FirestoreSyncRepository? = null,
    private val livestockDao: LivestockDao? = null,
    private val profitDistributionDao: ProfitDistributionDao? = null,
    private val communicationDao: CommunicationDao? = null
) {
    val membersFlow: Flow<List<MemberEntity>> = dao.getAllMembers()
    val fundContributionsFlow: Flow<List<FundContributionEntity>> = dao.getAllFundContributions()
    val investmentsFlow: Flow<List<InvestmentEntity>> = dao.getAllInvestments()
    val cashEntriesFlow: Flow<List<CashEntryEntity>> = dao.getAllCashEntries()
    val expensesFlow: Flow<List<ExpenseEntity>> = dao.getAllExpenses()
    val noticesFlow: Flow<List<NoticeEntity>> = dao.getAllNotices()
    val groupDocumentsFlow: Flow<List<GroupDocumentEntity>> = dao.getAllGroupDocuments()
    val auditLogsFlow: Flow<List<AuditLogEntity>> = dao.getAllAuditLogs()
    val appSettingsFlow: Flow<AppSettingsEntity?> = dao.getAppSettings()
    val cloudStatusFlow: StateFlow<CloudSyncStatusSnapshot>? = firestoreSync?.cloudStatus

    val lvCaretakersFlow: Flow<List<LivestockCaretakerEntity>> =
        livestockDao?.getAllCaretakers() ?: emptyFlow()
    val lvAnimalsFlow: Flow<List<LivestockAnimalEntity>> =
        livestockDao?.getAllAnimals() ?: emptyFlow()
    val lvAgreementsFlow: Flow<List<LivestockAgreementEntity>> =
        livestockDao?.getAllAgreements() ?: emptyFlow()
    val lvHealthRecordsFlow: Flow<List<LivestockHealthRecordEntity>> =
        livestockDao?.getAllHealthRecords() ?: emptyFlow()
    val lvExpensesFlow: Flow<List<LivestockExpenseEntity>> =
        livestockDao?.getAllLivestockExpenses() ?: emptyFlow()
    val lvSalesFlow: Flow<List<LivestockSaleEntity>> =
        livestockDao?.getAllLivestockSales() ?: emptyFlow()
    val lvDistributionsFlow: Flow<List<LivestockProfitDistributionEntity>> =
        livestockDao?.getAllProfitDistributions() ?: emptyFlow()
    val lvHistoryLogsFlow: Flow<List<LivestockHistoryLogEntity>> =
        livestockDao?.getAllLivestockHistoryLogs() ?: emptyFlow()

    val pdRunsFlow: Flow<List<ProfitDistributionRunEntity>> =
        profitDistributionDao?.getAllDistributionRuns() ?: emptyFlow()
    val pdStatementsFlow: Flow<List<ShareholderStatementEntity>> =
        profitDistributionDao?.getAllShareholderStatements() ?: emptyFlow()
    val pdPaymentsFlow: Flow<List<ProfitPaymentEntity>> =
        profitDistributionDao?.getAllProfitPayments() ?: emptyFlow()
    val pdGroupLedgerFlow: Flow<List<GroupLedgerEntity>> =
        profitDistributionDao?.getAllGroupLedgerEntries() ?: emptyFlow()
    val pdWelfareLedgerFlow: Flow<List<WelfareLedgerEntity>> =
        profitDistributionDao?.getAllWelfareLedgerEntries() ?: emptyFlow()
    val pdPeriodsFlow: Flow<List<ProfitPeriodEntity>> =
        profitDistributionDao?.getAllPeriods() ?: emptyFlow()
    val pdLedgerFlow: Flow<List<ProfitLedgerEntryEntity>> =
        profitDistributionDao?.getAllProfitLedgerEntries() ?: emptyFlow()
    val pdApprovalsFlow: Flow<List<DistributionApprovalEntity>> =
        profitDistributionDao?.getAllDistributionApprovals() ?: emptyFlow()

    val commPresenceFlow: Flow<List<MemberPresenceEntity>> =
        communicationDao?.getAllPresence() ?: emptyFlow()
    val commConversationsFlow: Flow<List<ConversationEntity>> =
        communicationDao?.getAllConversations() ?: emptyFlow()
    val commMessagesFlow: Flow<List<MessageEntity>> =
        communicationDao?.getAllMessages() ?: emptyFlow()
    val commCallsFlow: Flow<List<CallRecordEntity>> =
        communicationDao?.getAllCalls() ?: emptyFlow()
    val commMeetingsFlow: Flow<List<MeetingRecordEntity>> =
        communicationDao?.getAllMeetings() ?: emptyFlow()
    val commAttendanceFlow: Flow<List<MeetingAttendanceEntity>> =
        communicationDao?.getAllMeetingAttendance() ?: emptyFlow()
    val commNotificationsFlow: Flow<List<NotificationRecordEntity>> =
        communicationDao?.getAllNotifications() ?: emptyFlow()

    private val activeFirestore: FirestoreSyncRepository?
        get() = firestoreSync?.takeIf { it.isSignedIn() }

    fun isFirestoreSignedIn(): Boolean = firestoreSync?.isSignedIn() == true

    fun hasActiveFirestoreListeners(): Boolean = firestoreSync?.hasActiveListeners() == true

    suspend fun ensureLocalDatabaseSeeded() {
        RsgDatabase.seedInitialDataIfEmpty(dao)
        migrateLocalAvatarFilesToDataUris()
    }

    suspend fun migrateLocalAvatarFilesToDataUris(): Boolean {
        var migratedAny = false
        dao.getAllMembersOnce().forEach { member ->
            val raw = member.photoPath?.trim()
            if (!raw.isNullOrBlank() && !RsgAvatarCodec.isDataUri(raw)) {
                val encoded = RsgAvatarCodec.encodeFileToAvatarDataUri(raw)
                if (!encoded.isNullOrBlank()) {
                    dao.updateMember(member.copy(photoPath = encoded))
                    migratedAny = true
                }
            }
        }
        return migratedAny
    }

    private fun normalizeMemberPhotoForSync(member: MemberEntity): MemberEntity {
        val raw = member.photoPath?.trim()
        if (raw.isNullOrBlank() || RsgAvatarCodec.isDataUri(raw)) return member
        val encoded = RsgAvatarCodec.encodeFileToAvatarDataUri(raw) ?: return member
        return member.copy(photoPath = encoded)
    }

    suspend fun startFirestoreSync(scope: CoroutineScope): Boolean {
        val fs = firestoreSync ?: return false
        if (!fs.isSignedIn()) return false
        return fs.bootstrapAndStartListeners(dao, scope, livestockDao, profitDistributionDao).getOrDefault(false)
    }

    suspend fun initializeDatabase(scope: CoroutineScope? = null) {
        ensureLocalDatabaseSeeded()
        if (scope != null && isFirestoreSignedIn()) {
            startFirestoreSync(scope)
        }
        val status = RsgCloudSyncManager.pullStateFromCloud(dao, forcePull = false, livestockDao = livestockDao, profitDistributionDao = profitDistributionDao)
        if (status == CloudPullStatus.REMOTE_EMPTY) {
            RsgCloudSyncManager.pushStateToCloud(dao, livestockDao = livestockDao, profitDistributionDao = profitDistributionDao)
        }
    }

    fun stopLiveCloudListeners(resetStatus: Boolean = false) {
        firestoreSync?.stopListeners(resetStatus = resetStatus)
    }

    private suspend fun pushHttpState(): Boolean = RsgCloudSyncManager.pushStateToCloud(
        dao = dao,
        livestockDao = livestockDao,
        profitDistributionDao = profitDistributionDao
    )

    suspend fun syncWithCloudNow(forcePull: Boolean = false): Boolean {
        if (isFirestoreSignedIn() && profitDistributionDao != null) {
            runCatching { firestoreSync?.pushPendingPdDomainsToCloud(profitDistributionDao) }
        }
        val fsOk = if (isFirestoreSignedIn()) {
            firestoreSync?.pullNow(dao, livestockDao, profitDistributionDao)?.getOrDefault(false) ?: false
        } else {
            false
        }
        val status = RsgCloudSyncManager.pullStateFromCloud(dao, forcePull = forcePull, livestockDao = livestockDao, profitDistributionDao = profitDistributionDao)
        val httpOk = when (status) {
            CloudPullStatus.PULLED_NEW_DATA -> true
            CloudPullStatus.ALREADY_UP_TO_DATE -> false
            CloudPullStatus.REMOTE_EMPTY -> pushHttpState()
            CloudPullStatus.NETWORK_ERROR -> false
        }
        return fsOk || httpOk || (status == CloudPullStatus.ALREADY_UP_TO_DATE && RsgCloudSyncManager.isEndpointConfigured(getSettingsOnce().cloudSyncEndpoint))
    }

    suspend fun pushToCloudNow(): Boolean {
        migrateLocalAvatarFilesToDataUris()
        val fsOk = if (isFirestoreSignedIn()) {
            val ok = firestoreSync?.pushAllDomainsFromDao(dao, livestockDao = livestockDao, pdDao = profitDistributionDao)?.getOrDefault(false) ?: false
            if (ok) {
                profitDistributionDao?.markAllPendingAsSyncedAtomically(System.currentTimeMillis())
            }
            ok
        } else {
            false
        }
        val httpOk = pushHttpState()
        if (httpOk) {
            profitDistributionDao?.markAllPendingAsSyncedAtomically(System.currentTimeMillis())
        }
        return fsOk || httpOk
    }

    suspend fun updateLinkedMemberId(memberId: String?) {
        activeFirestore?.updateLinkedMemberId(memberId)
    }

    suspend fun setMembershipCloudAdmin(targetUid: String, makeAdmin: Boolean): Result<Unit> {
        return activeFirestore?.setMembershipCloudAdmin(targetUid, makeAdmin)
            ?: Result.failure(IllegalStateException("Cloud sync unavailable"))
    }

    suspend fun exportFullBackupJson(): String {
        return RsgCloudSyncManager.exportDatabaseToJsonString(
            dao = dao,
            syncTimestamp = System.currentTimeMillis(),
            maxAuditLogs = 200,
            livestockDao = livestockDao,
            profitDistributionDao = profitDistributionDao
        )
    }

    suspend fun importFullBackupJson(jsonString: String): Boolean {
        val status = RsgCloudSyncManager.importJsonStringIntoDatabase(
            dao = dao,
            jsonString = jsonString,
            forceImportEvenIfOlder = true,
            livestockDao = livestockDao,
            profitDistributionDao = profitDistributionDao
        )
        if (status == CloudPullStatus.PULLED_NEW_DATA) {
            pushToCloudNow()
            return true
        }
        return false
    }

    suspend fun findMemberForLogin(query: String): MemberEntity? {
        val cleaned = query.trim().removePrefix("@").trim()
        if (cleaned.isBlank()) return null
        var member = dao.findMemberForLogin(cleaned)
        if (member == null && dao.getMemberCount() == 0) {
            val defaultMember = when (cleaned.lowercase()) {
                "superadmin", "rsg-000" -> MemberEntity(
                    memberId = "RSG-000", username = "superadmin", name = "RSG Super Admin",
                    mobile = "", email = RsgSyncConstants.BOOTSTRAPPED_ADMIN_EMAIL, role = UserRole.SUPER_ADMIN.name,
                    status = "ACTIVE", passwordHash = SecurityUtils.hashPassword("super123"), assignedPasswordPlain = "super123"
                )
                "memberadmin", "rsg-001" -> MemberEntity(
                    memberId = "RSG-001", username = "memberadmin", name = "RSG Member Admin",
                    mobile = "", email = "memberadmin@rsg.org", role = UserRole.MEMBER_ADMIN.name,
                    status = "ACTIVE", passwordHash = SecurityUtils.hashPassword("admin123"), assignedPasswordPlain = "admin123"
                )
                "financeadmin", "rsg-002" -> MemberEntity(
                    memberId = "RSG-002", username = "financeadmin", name = "RSG Finance Admin",
                    mobile = "", email = "financeadmin@rsg.org", role = UserRole.FINANCE_ADMIN.name,
                    status = "ACTIVE", passwordHash = SecurityUtils.hashPassword("finance123"), assignedPasswordPlain = "finance123"
                )
                "member", "rsg-003" -> MemberEntity(
                    memberId = "RSG-003", username = "member", name = "RSG General Member",
                    mobile = "", email = "member@rsg.org", role = UserRole.MEMBER.name,
                    status = "ACTIVE", passwordHash = SecurityUtils.hashPassword("member123"), assignedPasswordPlain = "member123"
                )
                else -> null
            }
            if (defaultMember != null) {
                dao.insertMember(defaultMember)
                member = defaultMember
            }
        }
        return member
    }

    suspend fun getMemberByMemberId(memberId: String): MemberEntity? {
        return dao.getMemberByMemberId(memberId)
    }

    suspend fun getMemberByUsername(username: String): MemberEntity? {
        return dao.getMemberByUsername(username)
    }

    private fun buildWriteOutcome(
        fsResult: Result<Unit>?,
        httpOk: Boolean
    ): CloudWriteOutcome {
        val fsSignedIn = isFirestoreSignedIn()
        val fsOk = fsResult?.isSuccess == true
        val err = if (fsResult?.isFailure == true && !httpOk) {
            firestoreSync?.cloudStatus?.value?.lastError
                ?: fsResult.exceptionOrNull()?.localizedMessage
                ?: "Cloud sync permission or network error"
        } else {
            null
        }
        return CloudWriteOutcome(
            savedLocally = true,
            cloudSynced = fsOk || httpOk,
            firestoreActive = fsSignedIn,
            cloudErrorMessage = err
        )
    }

    suspend fun saveSettings(settings: AppSettingsEntity, syncToCloud: Boolean = true): CloudWriteOutcome {
        val updated = if (syncToCloud) {
            settings.copy(lastSyncTimestamp = maxOf(System.currentTimeMillis(), settings.lastSyncTimestamp + 1L))
        } else {
            settings
        }
        dao.saveAppSettings(updated)
        if (!syncToCloud) {
            return CloudWriteOutcome(savedLocally = true, cloudSynced = false, firestoreActive = isFirestoreSignedIn())
        }
        val fsRes = if (isFirestoreSignedIn()) {
            activeFirestore?.pushSharedSettings(updated, updated.lastSyncTimestamp)
        } else {
            null
        }
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    suspend fun getSettingsOnce(): AppSettingsEntity {
        return dao.getAppSettingsOnce() ?: AppSettingsEntity()
    }

    suspend fun logAction(
        actor: MemberEntity?,
        action: String,
        module: String,
        details: String,
        syncToCloud: Boolean = false
    ) {
        val log = AuditLogEntity(
            id = RsgSyncConstants.nextUniqueRecordId(),
            user = actor?.name ?: "System",
            userRole = actor?.userRole?.displayName ?: "System",
            action = action,
            date = SecurityUtils.currentDateString(),
            time = SecurityUtils.currentTimeString(),
            module = module,
            details = details
        )
        dao.insertAuditLog(log)
        if (syncToCloud) {
            syncAuditLogRecord(log)
        }
    }

    private suspend fun syncAuditLogRecord(log: AuditLogEntity) {
        activeFirestore?.upsertDomainRecord(
            domainId = RsgSyncConstants.DOMAIN_AUDIT_LOGS,
            recordKey = RsgFirestoreMapper.recordKey("log", log.id),
            recordMap = RsgFirestoreMapper.auditLogToMap(log),
            allDomainRecordsFallback = {
                dao.getAllAuditLogsOnce().take(120).associate {
                    RsgFirestoreMapper.recordKey("log", it.id) to RsgFirestoreMapper.auditLogToMap(it)
                }
            }
        )
    }

    // Member operations
    suspend fun addMember(member: MemberEntity, actor: MemberEntity?): CloudWriteOutcome {
        val normalized = normalizeMemberPhotoForSync(member)
        val saved = if (normalized.id != 0L) normalized else normalized.copy(id = RsgSyncConstants.nextUniqueRecordId())
        dao.insertMember(saved)
        val fs = activeFirestore
        val fsRes = fs?.upsertDomainRecord(
            domainId = RsgSyncConstants.DOMAIN_MEMBERS,
            recordKey = RsgFirestoreMapper.memberKey(saved),
            recordMap = RsgFirestoreMapper.memberToMap(saved),
            allDomainRecordsFallback = {
                dao.getAllMembersOnce().associate {
                    RsgFirestoreMapper.memberKey(it) to RsgFirestoreMapper.memberToMap(it)
                }
            }
        )
        logAction(
            actor = actor,
            action = "${actor?.userRole?.displayName ?: "Admin"} added a new member.",
            module = "GROUP",
            details = "Added ${saved.name} (${saved.memberId}) with role ${saved.userRole.displayName}",
            syncToCloud = fs?.cloudStatus?.value?.isCloudAdmin == true
        )
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    suspend fun updateMember(
        member: MemberEntity,
        oldName: String = member.name,
        actor: MemberEntity?,
        actionSummary: String? = null
    ): CloudWriteOutcome {
        val previous = dao.getMemberByMemberId(member.memberId)
        val roleChanged = previous != null && !previous.role.equals(member.role, ignoreCase = true)
        val nameChanged = !oldName.equals(member.name, ignoreCase = false)
        val normalizedMember = normalizeMemberPhotoForSync(member)
        dao.updateMember(normalizedMember)
        dao.syncMemberNameInFunds(normalizedMember.memberId, normalizedMember.name)
        dao.syncAuthorInNotices(oldName, normalizedMember.name, normalizedMember.userRole.displayName)
        val newAddedBy = "${normalizedMember.name} (${normalizedMember.userRole.displayName})"
        val oldPattern = "$oldName (%"
        dao.syncAddedByInFunds(oldPattern, newAddedBy)
        dao.syncAddedByInCash(oldPattern, newAddedBy)
        dao.syncAddedByInExpenses(oldPattern, newAddedBy)
        dao.syncAddedByInInvestments(oldPattern, newAddedBy)
        dao.syncManagedByInInvestments("%(${normalizedMember.memberId})%", "${normalizedMember.name} (${normalizedMember.memberId})")
        dao.syncUploadedByInDocuments(oldPattern, newAddedBy)
        val fs = activeFirestore
        val fsRes = fs?.upsertDomainRecord(
            domainId = RsgSyncConstants.DOMAIN_MEMBERS,
            recordKey = RsgFirestoreMapper.memberKey(normalizedMember),
            recordMap = RsgFirestoreMapper.memberToMap(normalizedMember),
            allDomainRecordsFallback = {
                dao.getAllMembersOnce().associate {
                    RsgFirestoreMapper.memberKey(it) to RsgFirestoreMapper.memberToMap(it)
                }
            }
        )
        if (fs != null && fsRes?.isSuccess == true) {
            fs.refreshCloudAdminStatus(dao, normalizedMember.memberId)
            // Also sync cascaded name/role changes across all affected domains when a Cloud Admin edits a member profile
            if ((nameChanged || roleChanged) && fs.cloudStatus.value.isCloudAdmin) {
                val fundsMap = dao.getAllFundContributionsOnce().associate {
                    RsgFirestoreMapper.recordKey("fnd", it.id) to RsgFirestoreMapper.fundToMap(it)
                }
                fs.setFullDomain(RsgSyncConstants.DOMAIN_FUNDS, fundsMap)

                val cashMap = dao.getAllCashEntriesOnce().associate {
                    RsgFirestoreMapper.recordKey("csh", it.id) to RsgFirestoreMapper.cashToMap(it)
                }
                fs.setFullDomain(RsgSyncConstants.DOMAIN_CASH, cashMap)

                val expMap = dao.getAllExpensesOnce().associate {
                    RsgFirestoreMapper.recordKey("exp", it.id) to RsgFirestoreMapper.expenseToMap(it)
                }
                fs.setFullDomain(RsgSyncConstants.DOMAIN_EXPENSES, expMap)

                val invMap = dao.getAllInvestmentsOnce().associate {
                    RsgFirestoreMapper.investmentKey(it) to RsgFirestoreMapper.investmentToMap(it)
                }
                fs.setFullDomain(RsgSyncConstants.DOMAIN_INVESTMENTS, invMap)

                val docMap = dao.getAllGroupDocumentsOnce().associate {
                    RsgFirestoreMapper.documentKey(it) to RsgFirestoreMapper.documentToMap(it)
                }
                fs.setFullDomain(RsgSyncConstants.DOMAIN_DOCUMENTS, docMap)

                val noticeMap = dao.getAllNoticesOnce().associate {
                    RsgFirestoreMapper.recordKey("ntc", it.id) to RsgFirestoreMapper.noticeToMap(it)
                }
                fs.setFullDomain(RsgSyncConstants.DOMAIN_NOTICES, noticeMap)
            }
        }
        logAction(
            actor = actor,
            action = actionSummary ?: "${actor?.userRole?.displayName ?: "User"} updated member profile.",
            module = "GROUP",
            details = "Updated ${normalizedMember.name} (${normalizedMember.memberId}) [${normalizedMember.userRole.displayName} • ${normalizedMember.status}]",
            syncToCloud = fs?.cloudStatus?.value?.isCloudAdmin == true
        )
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    suspend fun deleteMember(member: MemberEntity, actor: MemberEntity?): CloudWriteOutcome {
        dao.deleteMember(member)
        val fs = activeFirestore
        val fsRes = fs?.deleteDomainRecord(
            domainId = RsgSyncConstants.DOMAIN_MEMBERS,
            recordKey = RsgFirestoreMapper.memberKey(member)
        )
        logAction(
            actor = actor,
            action = "${actor?.userRole?.displayName ?: "Admin"} removed a member.",
            module = "GROUP",
            details = "Deleted member ${member.name} (${member.memberId})",
            syncToCloud = fs?.cloudStatus?.value?.isCloudAdmin == true
        )
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    // Fund operations
    suspend fun addFundContribution(contribution: FundContributionEntity, actor: MemberEntity?): CloudWriteOutcome {
        val saved = if (contribution.id != 0L) contribution else contribution.copy(id = RsgSyncConstants.nextUniqueRecordId())
        dao.insertFundContribution(saved)
        val fs = activeFirestore
        val fsRes = fs?.upsertDomainRecord(
            domainId = RsgSyncConstants.DOMAIN_FUNDS,
            recordKey = RsgFirestoreMapper.recordKey("fnd", saved.id),
            recordMap = RsgFirestoreMapper.fundToMap(saved),
            allDomainRecordsFallback = {
                dao.getAllFundContributionsOnce().associate {
                    RsgFirestoreMapper.recordKey("fnd", it.id) to RsgFirestoreMapper.fundToMap(it)
                }
            }
        )
        logAction(
            actor = actor,
            action = "${actor?.userRole?.displayName ?: "Finance Admin"} added a fund contribution.",
            module = "FUND",
            details = "Contribution of ${saved.amount} for ${saved.memberName} (${saved.memberId})",
            syncToCloud = fsRes?.isSuccess == true
        )
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    suspend fun updateFundContribution(contribution: FundContributionEntity, actor: MemberEntity?): CloudWriteOutcome {
        dao.updateFundContribution(contribution)
        val fs = activeFirestore
        val fsRes = fs?.upsertDomainRecord(
            domainId = RsgSyncConstants.DOMAIN_FUNDS,
            recordKey = RsgFirestoreMapper.recordKey("fnd", contribution.id),
            recordMap = RsgFirestoreMapper.fundToMap(contribution),
            allDomainRecordsFallback = {
                dao.getAllFundContributionsOnce().associate {
                    RsgFirestoreMapper.recordKey("fnd", it.id) to RsgFirestoreMapper.fundToMap(it)
                }
            }
        )
        logAction(
            actor = actor,
            action = "${actor?.userRole?.displayName ?: "Finance Admin"} updated a fund contribution.",
            module = "FUND",
            details = "Updated contribution #${contribution.id} (${contribution.amount}) for ${contribution.memberName}",
            syncToCloud = fsRes?.isSuccess == true
        )
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    suspend fun deleteFundContribution(contribution: FundContributionEntity, actor: MemberEntity?): CloudWriteOutcome {
        dao.deleteFundContribution(contribution)
        val fs = activeFirestore
        val fsRes = fs?.deleteDomainRecord(
            domainId = RsgSyncConstants.DOMAIN_FUNDS,
            recordKey = RsgFirestoreMapper.recordKey("fnd", contribution.id)
        )
        logAction(
            actor = actor,
            action = "${actor?.userRole?.displayName ?: "Finance Admin"} deleted a fund contribution.",
            module = "FUND",
            details = "Deleted contribution of ${contribution.amount} from ${contribution.memberName}",
            syncToCloud = fsRes?.isSuccess == true
        )
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    // Investment operations
    suspend fun addInvestment(investment: InvestmentEntity, actor: MemberEntity?): CloudWriteOutcome {
        val saved = if (investment.id != 0L) investment else investment.copy(id = RsgSyncConstants.nextUniqueRecordId())
        dao.insertInvestment(saved)
        val fs = activeFirestore
        val fsRes = fs?.upsertDomainRecord(
            domainId = RsgSyncConstants.DOMAIN_INVESTMENTS,
            recordKey = RsgFirestoreMapper.investmentKey(saved),
            recordMap = RsgFirestoreMapper.investmentToMap(saved),
            allDomainRecordsFallback = {
                dao.getAllInvestmentsOnce().associate {
                    RsgFirestoreMapper.investmentKey(it) to RsgFirestoreMapper.investmentToMap(it)
                }
            }
        )
        logAction(
            actor = actor,
            action = "${actor?.userRole?.displayName ?: "Finance Admin"} added an investment.",
            module = "INVESTMENT",
            details = "${saved.projectCode}: ${saved.title} (${saved.investedAmount})",
            syncToCloud = fsRes?.isSuccess == true
        )
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    suspend fun updateInvestment(
        investment: InvestmentEntity,
        actor: MemberEntity?,
        customAction: String? = null,
        customDetails: String? = null
    ): CloudWriteOutcome {
        dao.updateInvestment(investment)
        val fs = activeFirestore
        val fsRes = fs?.upsertDomainRecord(
            domainId = RsgSyncConstants.DOMAIN_INVESTMENTS,
            recordKey = RsgFirestoreMapper.investmentKey(investment),
            recordMap = RsgFirestoreMapper.investmentToMap(investment),
            allDomainRecordsFallback = {
                dao.getAllInvestmentsOnce().associate {
                    RsgFirestoreMapper.investmentKey(it) to RsgFirestoreMapper.investmentToMap(it)
                }
            }
        )
        logAction(
            actor = actor,
            action = customAction ?: "${actor?.userRole?.displayName ?: "Finance Admin"} updated an investment.",
            module = "INVESTMENT",
            details = customDetails ?: "Updated ${investment.projectCode}: ${investment.title} (Invested: ${investment.investedAmount}, Profit: ${investment.effectiveProfitAmount}, Loss: ${investment.lossAmount}, Withdrawn: ${investment.withdrawnAmount})",
            syncToCloud = fsRes?.isSuccess == true
        )
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    suspend fun deleteInvestment(investment: InvestmentEntity, actor: MemberEntity?): CloudWriteOutcome {
        dao.deleteInvestment(investment)
        val fs = activeFirestore
        val fsRes = fs?.deleteDomainRecord(
            domainId = RsgSyncConstants.DOMAIN_INVESTMENTS,
            recordKey = RsgFirestoreMapper.investmentKey(investment)
        )
        logAction(
            actor = actor,
            action = "${actor?.userRole?.displayName ?: "Finance Admin"} deleted an investment.",
            module = "INVESTMENT",
            details = "Deleted ${investment.projectCode}: ${investment.title}",
            syncToCloud = fsRes?.isSuccess == true
        )
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    // Cash operations
    suspend fun addCashEntry(entry: CashEntryEntity, actor: MemberEntity?): CloudWriteOutcome {
        val saved = if (entry.id != 0L) entry else entry.copy(id = RsgSyncConstants.nextUniqueRecordId())
        dao.insertCashEntry(saved)
        val typeText = if (saved.isCashIn) "Cash In" else "Cash Out"
        val fs = activeFirestore
        val fsRes = fs?.upsertDomainRecord(
            domainId = RsgSyncConstants.DOMAIN_CASH,
            recordKey = RsgFirestoreMapper.recordKey("csh", saved.id),
            recordMap = RsgFirestoreMapper.cashToMap(saved),
            allDomainRecordsFallback = {
                dao.getAllCashEntriesOnce().associate {
                    RsgFirestoreMapper.recordKey("csh", it.id) to RsgFirestoreMapper.cashToMap(it)
                }
            }
        )
        logAction(
            actor = actor,
            action = "${actor?.userRole?.displayName ?: "Finance Admin"} recorded a $typeText.",
            module = "CASH",
            details = "$typeText of ${saved.amount}: ${saved.description}",
            syncToCloud = fsRes?.isSuccess == true
        )
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    suspend fun updateCashEntry(entry: CashEntryEntity, actor: MemberEntity?): CloudWriteOutcome {
        dao.updateCashEntry(entry)
        val fs = activeFirestore
        val fsRes = fs?.upsertDomainRecord(
            domainId = RsgSyncConstants.DOMAIN_CASH,
            recordKey = RsgFirestoreMapper.recordKey("csh", entry.id),
            recordMap = RsgFirestoreMapper.cashToMap(entry),
            allDomainRecordsFallback = {
                dao.getAllCashEntriesOnce().associate {
                    RsgFirestoreMapper.recordKey("csh", it.id) to RsgFirestoreMapper.cashToMap(it)
                }
            }
        )
        logAction(
            actor = actor,
            action = "${actor?.userRole?.displayName ?: "Finance Admin"} updated a cash entry.",
            module = "CASH",
            details = "Updated ${entry.type} #${entry.id} (${entry.amount}): ${entry.description}",
            syncToCloud = fsRes?.isSuccess == true
        )
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    suspend fun deleteCashEntry(entry: CashEntryEntity, actor: MemberEntity?): CloudWriteOutcome {
        dao.deleteCashEntry(entry)
        val fs = activeFirestore
        val fsRes = fs?.deleteDomainRecord(
            domainId = RsgSyncConstants.DOMAIN_CASH,
            recordKey = RsgFirestoreMapper.recordKey("csh", entry.id)
        )
        logAction(
            actor = actor,
            action = "${actor?.userRole?.displayName ?: "Finance Admin"} deleted a cash entry.",
            module = "CASH",
            details = "Deleted ${entry.type} of ${entry.amount}: ${entry.description}",
            syncToCloud = fsRes?.isSuccess == true
        )
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    // Expense operations
    suspend fun addExpense(expense: ExpenseEntity, actor: MemberEntity?): CloudWriteOutcome {
        val saved = if (expense.id != 0L) expense else expense.copy(id = RsgSyncConstants.nextUniqueRecordId())
        dao.insertExpense(saved)
        val fs = activeFirestore
        val fsRes = fs?.upsertDomainRecord(
            domainId = RsgSyncConstants.DOMAIN_EXPENSES,
            recordKey = RsgFirestoreMapper.recordKey("exp", saved.id),
            recordMap = RsgFirestoreMapper.expenseToMap(saved),
            allDomainRecordsFallback = {
                dao.getAllExpensesOnce().associate {
                    RsgFirestoreMapper.recordKey("exp", it.id) to RsgFirestoreMapper.expenseToMap(it)
                }
            }
        )
        logAction(
            actor = actor,
            action = "${actor?.userRole?.displayName ?: "Finance Admin"} added an expense.",
            module = "EXPENSE",
            details = "${saved.category}: ${saved.amount} - ${saved.description}",
            syncToCloud = fsRes?.isSuccess == true
        )
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    suspend fun updateExpense(expense: ExpenseEntity, actor: MemberEntity?): CloudWriteOutcome {
        dao.updateExpense(expense)
        val fs = activeFirestore
        val fsRes = fs?.upsertDomainRecord(
            domainId = RsgSyncConstants.DOMAIN_EXPENSES,
            recordKey = RsgFirestoreMapper.recordKey("exp", expense.id),
            recordMap = RsgFirestoreMapper.expenseToMap(expense),
            allDomainRecordsFallback = {
                dao.getAllExpensesOnce().associate {
                    RsgFirestoreMapper.recordKey("exp", it.id) to RsgFirestoreMapper.expenseToMap(it)
                }
            }
        )
        logAction(
            actor = actor,
            action = "${actor?.userRole?.displayName ?: "Finance Admin"} updated an expense.",
            module = "EXPENSE",
            details = "Updated ${expense.category} (${expense.amount}) - ${expense.description}",
            syncToCloud = fsRes?.isSuccess == true
        )
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    suspend fun deleteExpense(expense: ExpenseEntity, actor: MemberEntity?): CloudWriteOutcome {
        dao.deleteExpense(expense)
        val fs = activeFirestore
        val fsRes = fs?.deleteDomainRecord(
            domainId = RsgSyncConstants.DOMAIN_EXPENSES,
            recordKey = RsgFirestoreMapper.recordKey("exp", expense.id)
        )
        logAction(
            actor = actor,
            action = "${actor?.userRole?.displayName ?: "Finance Admin"} deleted an expense.",
            module = "EXPENSE",
            details = "Deleted ${expense.category} (${expense.amount}) - ${expense.description}",
            syncToCloud = fsRes?.isSuccess == true
        )
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    // Notice operations
    suspend fun addNotice(notice: NoticeEntity, actor: MemberEntity?): CloudWriteOutcome {
        val saved = if (notice.id != 0L) notice else notice.copy(id = RsgSyncConstants.nextUniqueRecordId())
        dao.insertNotice(saved)
        val fs = activeFirestore
        val fsRes = fs?.upsertDomainRecord(
            domainId = RsgSyncConstants.DOMAIN_NOTICES,
            recordKey = RsgFirestoreMapper.recordKey("ntc", saved.id),
            recordMap = RsgFirestoreMapper.noticeToMap(saved),
            allDomainRecordsFallback = {
                dao.getAllNoticesOnce().associate {
                    RsgFirestoreMapper.recordKey("ntc", it.id) to RsgFirestoreMapper.noticeToMap(it)
                }
            }
        )
        logAction(
            actor = actor,
            action = "${actor?.userRole?.displayName ?: "Admin"} published a notice.",
            module = "NOTICE",
            details = "Notice: '${saved.title}'",
            syncToCloud = fsRes?.isSuccess == true
        )
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    suspend fun updateNotice(notice: NoticeEntity, actor: MemberEntity?): CloudWriteOutcome {
        dao.updateNotice(notice)
        val fs = activeFirestore
        val fsRes = fs?.upsertDomainRecord(
            domainId = RsgSyncConstants.DOMAIN_NOTICES,
            recordKey = RsgFirestoreMapper.recordKey("ntc", notice.id),
            recordMap = RsgFirestoreMapper.noticeToMap(notice),
            allDomainRecordsFallback = {
                dao.getAllNoticesOnce().associate {
                    RsgFirestoreMapper.recordKey("ntc", it.id) to RsgFirestoreMapper.noticeToMap(it)
                }
            }
        )
        logAction(
            actor = actor,
            action = "${actor?.userRole?.displayName ?: "Admin"} updated a notice.",
            module = "NOTICE",
            details = "Updated notice: '${notice.title}'",
            syncToCloud = fsRes?.isSuccess == true
        )
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    suspend fun deleteNotice(notice: NoticeEntity, actor: MemberEntity?): CloudWriteOutcome {
        dao.deleteNotice(notice)
        val fs = activeFirestore
        val fsRes = fs?.deleteDomainRecord(
            domainId = RsgSyncConstants.DOMAIN_NOTICES,
            recordKey = RsgFirestoreMapper.recordKey("ntc", notice.id)
        )
        logAction(
            actor = actor,
            action = "${actor?.userRole?.displayName ?: "Admin"} deleted a notice.",
            module = "NOTICE",
            details = "Deleted notice: '${notice.title}'",
            syncToCloud = fsRes?.isSuccess == true
        )
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    // Group Document (PDF & Document Vault) operations
    suspend fun addGroupDocument(document: GroupDocumentEntity, actor: MemberEntity?): CloudWriteOutcome {
        val saved = if (document.id != 0L) document else document.copy(id = RsgSyncConstants.nextUniqueRecordId())
        dao.insertGroupDocument(saved)
        val fs = activeFirestore
        val fsRes = if (fs != null) {
            if (saved.pdfBase64.isNotBlank()) {
                fs.pushDocFileBase64(saved.documentCode, saved.pdfBase64)
            }
            fs.upsertDomainRecord(
                domainId = RsgSyncConstants.DOMAIN_DOCUMENTS,
                recordKey = RsgFirestoreMapper.documentKey(saved),
                recordMap = RsgFirestoreMapper.documentToMap(saved),
                allDomainRecordsFallback = {
                    dao.getAllGroupDocumentsOnce().associate {
                        RsgFirestoreMapper.documentKey(it) to RsgFirestoreMapper.documentToMap(it)
                    }
                }
            )
        } else null
        logAction(
            actor = actor,
            action = "${actor?.userRole?.displayName ?: "Admin"} added a group document / PDF.",
            module = "DOCUMENT",
            details = "${saved.documentCode}: '${saved.title}' (${saved.fileName})",
            syncToCloud = fsRes?.isSuccess == true
        )
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    suspend fun updateGroupDocument(document: GroupDocumentEntity, actor: MemberEntity?): CloudWriteOutcome {
        dao.updateGroupDocument(document)
        val fs = activeFirestore
        val fsRes = if (fs != null) {
            if (document.pdfBase64.isNotBlank()) {
                fs.pushDocFileBase64(document.documentCode, document.pdfBase64)
            }
            fs.upsertDomainRecord(
                domainId = RsgSyncConstants.DOMAIN_DOCUMENTS,
                recordKey = RsgFirestoreMapper.documentKey(document),
                recordMap = RsgFirestoreMapper.documentToMap(document),
                allDomainRecordsFallback = {
                    dao.getAllGroupDocumentsOnce().associate {
                        RsgFirestoreMapper.documentKey(it) to RsgFirestoreMapper.documentToMap(it)
                    }
                }
            )
        } else null
        logAction(
            actor = actor,
            action = "${actor?.userRole?.displayName ?: "Admin"} updated a group document / PDF.",
            module = "DOCUMENT",
            details = "Updated ${document.documentCode}: '${document.title}' (${document.fileName})",
            syncToCloud = fsRes?.isSuccess == true
        )
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    suspend fun deleteGroupDocument(document: GroupDocumentEntity, actor: MemberEntity?): CloudWriteOutcome {
        dao.deleteGroupDocument(document)
        val fs = activeFirestore
        val fsRes = if (fs != null) {
            val res = fs.deleteDomainRecord(
                domainId = RsgSyncConstants.DOMAIN_DOCUMENTS,
                recordKey = RsgFirestoreMapper.documentKey(document)
            )
            fs.deleteDocFile(document.documentCode)
            res
        } else null
        logAction(
            actor = actor,
            action = "${actor?.userRole?.displayName ?: "Admin"} deleted a group document / PDF.",
            module = "DOCUMENT",
            details = "Deleted ${document.documentCode}: '${document.title}'",
            syncToCloud = fsRes?.isSuccess == true
        )
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    suspend fun clearAuditLogs(actor: MemberEntity?) {
        dao.clearAuditLogs()
        logAction(
            actor = actor,
            action = "Super Admin cleared previous audit history.",
            module = "SECURITY",
            details = "Audit log reset initiated by ${actor?.name}",
            syncToCloud = false
        )
        activeFirestore?.setFullDomain(
            domainId = RsgSyncConstants.DOMAIN_AUDIT_LOGS,
            records = dao.getAllAuditLogsOnce().take(120).associate {
                RsgFirestoreMapper.recordKey("log", it.id) to RsgFirestoreMapper.auditLogToMap(it)
            }
        )
        pushHttpState()
    }

    // =========================================================================
    // LIVESTOCK INVESTMENT MODULE OPERATIONS
    // =========================================================================

    private suspend fun appendLivestockHistory(
        animalCode: String,
        eventType: String,
        title: String,
        details: String,
        amountEffect: Double = 0.0,
        actor: MemberEntity?
    ) {
        val lvDao = livestockDao ?: return
        val id = RsgSyncConstants.nextUniqueRecordId()
        val history = LivestockHistoryLogEntity(
            id = id,
            historyCode = "RSG-LVH-${id}",
            animalCode = animalCode.trim().uppercase(),
            date = SecurityUtils.currentDateString(),
            time = SecurityUtils.currentTimeString(),
            eventType = eventType,
            title = title,
            details = details,
            amountEffect = amountEffect,
            actorName = actor?.name ?: "System",
            actorRole = actor?.userRole?.displayName ?: "System",
            timestamp = System.currentTimeMillis()
        )
        lvDao.insertLivestockHistoryLog(history)
        activeFirestore?.upsertDomainRecord(
            domainId = RsgSyncConstants.DOMAIN_LV_HISTORY,
            recordKey = RsgFirestoreMapper.livestockHistoryKey(history),
            recordMap = RsgFirestoreMapper.livestockHistoryToMap(history),
            allDomainRecordsFallback = {
                lvDao.getAllLivestockHistoryLogsOnce().take(300).associate {
                    RsgFirestoreMapper.livestockHistoryKey(it) to RsgFirestoreMapper.livestockHistoryToMap(it)
                }
            }
        )
    }

    private suspend fun syncAnimalRecord(animal: LivestockAnimalEntity): Result<Unit>? {
        val lvDao = livestockDao ?: return null
        return activeFirestore?.upsertDomainRecord(
            domainId = RsgSyncConstants.DOMAIN_LV_ANIMALS,
            recordKey = RsgFirestoreMapper.animalKey(animal),
            recordMap = RsgFirestoreMapper.animalToMap(animal),
            allDomainRecordsFallback = {
                lvDao.getAllAnimalsOnce().associate {
                    RsgFirestoreMapper.animalKey(it) to RsgFirestoreMapper.animalToMap(it)
                }
            }
        )
    }

    private suspend fun syncCaretakerRecord(caretaker: LivestockCaretakerEntity): Result<Unit>? {
        val lvDao = livestockDao ?: return null
        return activeFirestore?.upsertDomainRecord(
            domainId = RsgSyncConstants.DOMAIN_LV_CARETAKERS,
            recordKey = RsgFirestoreMapper.caretakerKey(caretaker),
            recordMap = RsgFirestoreMapper.caretakerToMap(caretaker),
            allDomainRecordsFallback = {
                lvDao.getAllCaretakersOnce().associate {
                    RsgFirestoreMapper.caretakerKey(it) to RsgFirestoreMapper.caretakerToMap(it)
                }
            }
        )
    }

    private suspend fun syncAgreementRecord(agreement: LivestockAgreementEntity): Result<Unit>? {
        val lvDao = livestockDao ?: return null
        val fs = activeFirestore ?: return null
        if (agreement.pdfBase64.isNotBlank()) {
            fs.pushDocFileBase64(RsgFirestoreMapper.agreementDocFileKey(agreement.agreementCode), agreement.pdfBase64)
        }
        return fs.upsertDomainRecord(
            domainId = RsgSyncConstants.DOMAIN_LV_AGREEMENTS,
            recordKey = RsgFirestoreMapper.agreementKey(agreement),
            recordMap = RsgFirestoreMapper.agreementToMap(agreement),
            allDomainRecordsFallback = {
                lvDao.getAllAgreementsOnce().associate {
                    RsgFirestoreMapper.agreementKey(it) to RsgFirestoreMapper.agreementToMap(it)
                }
            }
        )
    }

    private suspend fun syncLivestockExpenseRecord(expense: LivestockExpenseEntity): Result<Unit>? {
        val lvDao = livestockDao ?: return null
        return activeFirestore?.upsertDomainRecord(
            domainId = RsgSyncConstants.DOMAIN_LV_EXPENSES,
            recordKey = RsgFirestoreMapper.livestockExpenseKey(expense),
            recordMap = RsgFirestoreMapper.livestockExpenseToMap(expense),
            allDomainRecordsFallback = {
                lvDao.getAllLivestockExpensesOnce().associate {
                    RsgFirestoreMapper.livestockExpenseKey(it) to RsgFirestoreMapper.livestockExpenseToMap(it)
                }
            }
        )
    }

    private suspend fun syncLivestockSaleRecord(sale: LivestockSaleEntity): Result<Unit>? {
        val lvDao = livestockDao ?: return null
        return activeFirestore?.upsertDomainRecord(
            domainId = RsgSyncConstants.DOMAIN_LV_SALES,
            recordKey = RsgFirestoreMapper.livestockSaleKey(sale),
            recordMap = RsgFirestoreMapper.livestockSaleToMap(sale),
            allDomainRecordsFallback = {
                lvDao.getAllLivestockSalesOnce().associate {
                    RsgFirestoreMapper.livestockSaleKey(it) to RsgFirestoreMapper.livestockSaleToMap(it)
                }
            }
        )
    }

    private suspend fun syncProfitDistributionRecord(dist: LivestockProfitDistributionEntity): Result<Unit>? {
        val lvDao = livestockDao ?: return null
        return activeFirestore?.upsertDomainRecord(
            domainId = RsgSyncConstants.DOMAIN_LV_DISTRIBUTIONS,
            recordKey = RsgFirestoreMapper.profitDistributionKey(dist),
            recordMap = RsgFirestoreMapper.profitDistributionToMap(dist),
            allDomainRecordsFallback = {
                lvDao.getAllProfitDistributionsOnce().associate {
                    RsgFirestoreMapper.profitDistributionKey(it) to RsgFirestoreMapper.profitDistributionToMap(it)
                }
            }
        )
    }

    // Caretakers
    suspend fun upsertLivestockCaretaker(
        caretaker: LivestockCaretakerEntity,
        isNew: Boolean,
        actor: MemberEntity?
    ): CloudWriteOutcome {
        val lvDao = livestockDao ?: return CloudWriteOutcome(savedLocally = false)
        val saved = if (caretaker.id != 0L) caretaker else caretaker.copy(id = RsgSyncConstants.nextUniqueRecordId())
        if (isNew) lvDao.insertCaretaker(saved) else lvDao.updateCaretaker(saved)
        if (!isNew) {
            // Keep animal caretaker display names synced
            lvDao.getAllAnimalsOnce()
                .filter { !it.isDeleted && it.currentCaretakerCode.equals(saved.caretakerCode, ignoreCase = true) }
                .forEach { animal ->
                    if (animal.currentCaretakerName != saved.name) {
                        val updatedAnimal = animal.copy(currentCaretakerName = saved.name, timestamp = System.currentTimeMillis())
                        lvDao.updateAnimal(updatedAnimal)
                        syncAnimalRecord(updatedAnimal)
                    }
                }
        }
        val fsRes = syncCaretakerRecord(saved)
        logAction(
            actor = actor,
            action = "${actor?.userRole?.displayName ?: "Admin"} ${if (isNew) "added" else "updated"} livestock caretaker.",
            module = "LIVESTOCK",
            details = "${saved.caretakerCode}: ${saved.name} (${saved.phone})",
            syncToCloud = fsRes?.isSuccess == true
        )
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    suspend fun softDeleteLivestockCaretaker(
        caretaker: LivestockCaretakerEntity,
        actor: MemberEntity?
    ): CloudWriteOutcome {
        val lvDao = livestockDao ?: return CloudWriteOutcome(savedLocally = false)
        val actorLabel = "${actor?.name ?: "Admin"} (${actor?.userRole?.displayName ?: "Admin"})"
        val softDeleted = caretaker.copy(
            isDeleted = true,
            deletedAt = System.currentTimeMillis(),
            deletedBy = actorLabel,
            timestamp = System.currentTimeMillis()
        )
        lvDao.updateCaretaker(softDeleted)
        val fsRes = syncCaretakerRecord(softDeleted)
        logAction(
            actor = actor,
            action = "$actorLabel archived/deleted caretaker ${caretaker.caretakerCode}.",
            module = "LIVESTOCK",
            details = "Soft-deleted caretaker ${caretaker.name} (${caretaker.caretakerCode})",
            syncToCloud = fsRes?.isSuccess == true
        )
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    // Animals & Purchases
    suspend fun addLivestockPurchaseAnimal(
        animal: LivestockAnimalEntity,
        autoApprove: Boolean,
        actor: MemberEntity?
    ): CloudWriteOutcome {
        val lvDao = livestockDao ?: return CloudWriteOutcome(savedLocally = false)
        val actorLabel = "${actor?.name ?: "Admin"} (${actor?.userRole?.displayName ?: "Admin"})"
        val saved = animal.copy(
            id = if (animal.id != 0L) animal.id else RsgSyncConstants.nextUniqueRecordId(),
            purchaseApprovalStatus = if (autoApprove) LivestockConstants.APPROVAL_APPROVED else LivestockConstants.APPROVAL_PENDING,
            purchaseVerifiedBy = if (autoApprove) actorLabel else "",
            purchaseApprovedBy = if (autoApprove) actorLabel else "",
            purchasePostedKey = if (autoApprove) "LV_PUR_${animal.animalCode}" else "",
            ownershipOwner = LivestockConstants.DEFAULT_OWNER
        )
        lvDao.insertAnimal(saved)
        appendLivestockHistory(
            animalCode = saved.animalCode,
            eventType = "PURCHASE",
            title = if (autoApprove) "Animal Purchased & Approved" else "Animal Purchase Recorded (Pending Approval)",
            details = "${saved.category} (${saved.breed.ifBlank { "Standard" }}) from ${saved.sellerName.ifBlank { "Seller" }} • Caretaker: ${saved.currentCaretakerName.ifBlank { "Unassigned" }}",
            amountEffect = -saved.purchasePrice,
            actor = actor
        )
        val fsRes = syncAnimalRecord(saved)
        logAction(
            actor = actor,
            action = "$actorLabel recorded livestock purchase ${saved.animalCode}.",
            module = "LIVESTOCK",
            details = "${saved.animalCode} (${saved.category}) Purchase ${saved.purchasePrice} [${saved.purchaseApprovalStatus}]",
            syncToCloud = fsRes?.isSuccess == true
        )
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    suspend fun updateLivestockAnimal(
        updated: LivestockAnimalEntity,
        previous: LivestockAnimalEntity,
        actor: MemberEntity?
    ): CloudWriteOutcome {
        val lvDao = livestockDao ?: return CloudWriteOutcome(savedLocally = false)
        val safeUpdated = updated.copy(
            // Preserve ownership & approved purchase key strictly unless modified by authorized flows
            ownershipOwner = previous.ownershipOwner,
            ownershipTransferApprovedBy = previous.ownershipTransferApprovedBy,
            purchaseApprovalStatus = previous.purchaseApprovalStatus,
            purchaseVerifiedBy = previous.purchaseVerifiedBy,
            purchaseApprovedBy = previous.purchaseApprovedBy,
            purchasePostedKey = previous.purchasePostedKey,
            timestamp = System.currentTimeMillis()
        )
        lvDao.updateAnimal(safeUpdated)
        if (safeUpdated.currentCaretakerCode != previous.currentCaretakerCode) {
            appendLivestockHistory(
                animalCode = safeUpdated.animalCode,
                eventType = "CARETAKER",
                title = "Caretaker Assignment Updated",
                details = "Assigned to ${safeUpdated.currentCaretakerName.ifBlank { "Unassigned" }} (${safeUpdated.currentCaretakerCode}) at ${safeUpdated.location}",
                actor = actor
            )
        } else {
            appendLivestockHistory(
                animalCode = safeUpdated.animalCode,
                eventType = "EDIT",
                title = "Animal Profile Updated",
                details = "Status: ${safeUpdated.status} • Location: ${safeUpdated.location}",
                actor = actor
            )
        }
        val fsRes = syncAnimalRecord(safeUpdated)
        logAction(
            actor = actor,
            action = "${actor?.userRole?.displayName ?: "Admin"} updated animal ${safeUpdated.animalCode}.",
            module = "LIVESTOCK",
            details = "Updated ${safeUpdated.animalCode} (${safeUpdated.category}, Status=${safeUpdated.status})",
            syncToCloud = fsRes?.isSuccess == true
        )
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    suspend fun verifyAnimalPurchase(
        animal: LivestockAnimalEntity,
        actor: MemberEntity?
    ): CloudWriteOutcome {
        val lvDao = livestockDao ?: return CloudWriteOutcome(savedLocally = false)
        if (animal.isPurchaseApproved || animal.isDeleted) {
            return CloudWriteOutcome(savedLocally = false, cloudErrorMessage = "Already approved or archived.")
        }
        val actorLabel = "${actor?.name ?: "Admin"} (${actor?.userRole?.displayName ?: "Finance Admin"})"
        val verified = animal.copy(
            purchaseApprovalStatus = LivestockConstants.APPROVAL_VERIFIED,
            purchaseVerifiedBy = actorLabel,
            timestamp = System.currentTimeMillis()
        )
        lvDao.updateAnimal(verified)
        appendLivestockHistory(
            animalCode = verified.animalCode,
            eventType = "APPROVAL",
            title = "Purchase Verified by Finance",
            details = "Verified by $actorLabel. Awaiting final Super Admin Cash Out approval.",
            amountEffect = -verified.purchasePrice,
            actor = actor
        )
        val fsRes = syncAnimalRecord(verified)
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    suspend fun approveOrRejectAnimalPurchase(
        animal: LivestockAnimalEntity,
        approve: Boolean,
        actor: MemberEntity?
    ): LivestockMutationOutcome {
        val lvDao = livestockDao ?: return LivestockMutationOutcome(false, "Livestock database unavailable")
        val actorLabel = "${actor?.name ?: "Super Admin"} (${actor?.userRole?.displayName ?: "Super Admin"})"
        val updated = if (approve) {
            lvDao.approveAnimalPurchaseAtomic(animal.animalCode, actorLabel)
                ?: return LivestockMutationOutcome(false, "Purchase is already approved or unavailable.")
        } else {
            if (animal.isPurchaseApproved) {
                return LivestockMutationOutcome(false, "Already posted purchases must be soft-deleted with audit trail instead of rejected.")
            }
            val rej = animal.copy(
                purchaseApprovalStatus = LivestockConstants.APPROVAL_REJECTED,
                purchaseApprovedBy = actorLabel,
                timestamp = System.currentTimeMillis()
            )
            lvDao.updateAnimal(rej)
            rej
        }
        appendLivestockHistory(
            animalCode = updated.animalCode,
            eventType = "APPROVAL",
            title = if (approve) "Purchase Approved (Cash Out Posted)" else "Purchase Rejected",
            details = if (approve) "Tx Key ${updated.purchasePostedKey} deducted from Cash Balance." else "Rejected by $actorLabel",
            amountEffect = if (approve) -updated.purchasePrice else 0.0,
            actor = actor
        )
        val fsRes = syncAnimalRecord(updated)
        logAction(
            actor = actor,
            action = "$actorLabel ${if (approve) "approved" else "rejected"} purchase ${updated.animalCode}.",
            module = "LIVESTOCK",
            details = "Purchase ${updated.animalCode}: ${updated.purchasePrice} -> ${updated.purchaseApprovalStatus}",
            syncToCloud = fsRes?.isSuccess == true
        )
        val httpOk = pushHttpState()
        val outcome = buildWriteOutcome(fsRes, httpOk)
        return LivestockMutationOutcome(true, if (approve) "Purchase approved & Cash Out posted!" else "Purchase rejected.", outcome)
    }

    suspend fun transferAnimalOwnershipAuthorized(
        animal: LivestockAnimalEntity,
        newOwnerName: String,
        reason: String,
        actor: MemberEntity?
    ): LivestockMutationOutcome {
        val lvDao = livestockDao ?: return LivestockMutationOutcome(false, "Livestock database unavailable")
        val actorLabel = "${actor?.name ?: "Super Admin"} (${actor?.userRole?.displayName ?: "Super Admin"})"
        val updated = animal.copy(
            ownershipOwner = newOwnerName.trim(),
            ownershipTransferRequestedTo = newOwnerName.trim(),
            ownershipTransferReason = reason.trim(),
            ownershipTransferApprovedBy = actorLabel,
            status = "TRANSFERRED",
            timestamp = System.currentTimeMillis()
        )
        lvDao.updateAnimal(updated)
        appendLivestockHistory(
            animalCode = updated.animalCode,
            eventType = "OWNERSHIP_TRANSFER",
            title = "Authorized Ownership Transfer",
            details = "Ownership transferred to '${updated.ownershipOwner}' approved by $actorLabel. Reason: ${updated.ownershipTransferReason}",
            actor = actor
        )
        val fsRes = syncAnimalRecord(updated)
        logAction(
            actor = actor,
            action = "$actorLabel approved ownership transfer for ${updated.animalCode}.",
            module = "LIVESTOCK",
            details = "Owner changed to ${updated.ownershipOwner}. Reason: ${updated.ownershipTransferReason}",
            syncToCloud = fsRes?.isSuccess == true
        )
        val httpOk = pushHttpState()
        return LivestockMutationOutcome(true, "Authorized ownership transfer recorded.", buildWriteOutcome(fsRes, httpOk))
    }

    suspend fun softDeleteLivestockAnimal(
        animal: LivestockAnimalEntity,
        actor: MemberEntity?
    ): CloudWriteOutcome {
        val lvDao = livestockDao ?: return CloudWriteOutcome(savedLocally = false)
        val actorLabel = "${actor?.name ?: "Super Admin"} (${actor?.userRole?.displayName ?: "Super Admin"})"
        val softDeleted = animal.copy(
            isDeleted = true,
            deletedAt = System.currentTimeMillis(),
            deletedBy = actorLabel,
            timestamp = System.currentTimeMillis()
        )
        lvDao.updateAnimal(softDeleted)
        appendLivestockHistory(
            animalCode = softDeleted.animalCode,
            eventType = "DELETE",
            title = "Animal Record Soft-Deleted",
            details = "Soft-deleted by $actorLabel (financial audit record preserved).",
            actor = actor
        )
        val fsRes = syncAnimalRecord(softDeleted)
        logAction(
            actor = actor,
            action = "$actorLabel soft-deleted livestock ${softDeleted.animalCode}.",
            module = "LIVESTOCK",
            details = "Soft-deleted animal ${softDeleted.animalCode} (${softDeleted.category})",
            syncToCloud = fsRes?.isSuccess == true
        )
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    // Agreements
    suspend fun upsertLivestockAgreement(
        agreement: LivestockAgreementEntity,
        isNew: Boolean,
        actor: MemberEntity?
    ): CloudWriteOutcome {
        val lvDao = livestockDao ?: return CloudWriteOutcome(savedLocally = false)
        val saved = if (agreement.id != 0L) agreement else agreement.copy(id = RsgSyncConstants.nextUniqueRecordId())
        if (isNew) lvDao.insertAgreement(saved) else lvDao.updateAgreement(saved)
        saved.assignedAnimalCodes().forEach { code ->
            appendLivestockHistory(
                animalCode = code,
                eventType = "CARETAKER",
                title = if (isNew) "Agreement Created (${saved.agreementCode})" else "Agreement Updated (${saved.agreementCode})",
                details = "Caretaker: ${saved.caretakerName} • Profit Split RSG ${saved.rsgSharePercent}% / Caretaker ${saved.caretakerSharePercent}%",
                actor = actor
            )
        }
        val fsRes = syncAgreementRecord(saved)
        logAction(
            actor = actor,
            action = "${actor?.userRole?.displayName ?: "Admin"} ${if (isNew) "created" else "updated"} agreement ${saved.agreementCode}.",
            module = "LIVESTOCK",
            details = "Caretaker ${saved.caretakerName} (${saved.caretakerCode}) • RSG ${saved.rsgSharePercent}% / Caretaker ${saved.caretakerSharePercent}%",
            syncToCloud = fsRes?.isSuccess == true
        )
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    suspend fun softDeleteLivestockAgreement(
        agreement: LivestockAgreementEntity,
        actor: MemberEntity?
    ): CloudWriteOutcome {
        val lvDao = livestockDao ?: return CloudWriteOutcome(savedLocally = false)
        val actorLabel = "${actor?.name ?: "Admin"} (${actor?.userRole?.displayName ?: "Admin"})"
        val softDeleted = agreement.copy(
            isDeleted = true,
            deletedAt = System.currentTimeMillis(),
            deletedBy = actorLabel,
            timestamp = System.currentTimeMillis()
        )
        lvDao.updateAgreement(softDeleted)
        val fsRes = syncAgreementRecord(softDeleted)
        logAction(
            actor = actor,
            action = "$actorLabel soft-deleted agreement ${agreement.agreementCode}.",
            module = "LIVESTOCK",
            details = "Archived agreement ${agreement.agreementCode}",
            syncToCloud = fsRes?.isSuccess == true
        )
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    // Health Records
    suspend fun upsertLivestockHealthRecord(
        record: LivestockHealthRecordEntity,
        isNew: Boolean,
        actor: MemberEntity?
    ): CloudWriteOutcome {
        val lvDao = livestockDao ?: return CloudWriteOutcome(savedLocally = false)
        val saved = if (record.id != 0L) record else record.copy(id = RsgSyncConstants.nextUniqueRecordId())
        if (isNew) lvDao.insertHealthRecord(saved) else lvDao.updateHealthRecord(saved)
        appendLivestockHistory(
            animalCode = saved.animalCode,
            eventType = "HEALTH",
            title = "${saved.recordType}: ${saved.title}",
            details = "Vet/Clinic: ${saved.vetOrClinic.ifBlank { "N/A" }} • Next Due: ${saved.nextDueDate.ifBlank { "None" }} • ${saved.notes}",
            actor = actor
        )
        val fsRes = activeFirestore?.upsertDomainRecord(
            domainId = RsgSyncConstants.DOMAIN_LV_HEALTH,
            recordKey = RsgFirestoreMapper.healthRecordKey(saved),
            recordMap = RsgFirestoreMapper.healthRecordToMap(saved),
            allDomainRecordsFallback = {
                lvDao.getAllHealthRecordsOnce().associate {
                    RsgFirestoreMapper.healthRecordKey(it) to RsgFirestoreMapper.healthRecordToMap(it)
                }
            }
        )
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    suspend fun softDeleteLivestockHealthRecord(
        record: LivestockHealthRecordEntity,
        actor: MemberEntity?
    ): CloudWriteOutcome {
        val lvDao = livestockDao ?: return CloudWriteOutcome(savedLocally = false)
        val actorLabel = "${actor?.name ?: "Admin"} (${actor?.userRole?.displayName ?: "Admin"})"
        val softDeleted = record.copy(
            isDeleted = true,
            deletedAt = System.currentTimeMillis(),
            deletedBy = actorLabel,
            timestamp = System.currentTimeMillis()
        )
        lvDao.updateHealthRecord(softDeleted)
        val fsRes = activeFirestore?.upsertDomainRecord(
            domainId = RsgSyncConstants.DOMAIN_LV_HEALTH,
            recordKey = RsgFirestoreMapper.healthRecordKey(softDeleted),
            recordMap = RsgFirestoreMapper.healthRecordToMap(softDeleted),
            allDomainRecordsFallback = {
                lvDao.getAllHealthRecordsOnce().associate {
                    RsgFirestoreMapper.healthRecordKey(it) to RsgFirestoreMapper.healthRecordToMap(it)
                }
            }
        )
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    // Livestock Expenses
    suspend fun addLivestockExpense(
        expense: LivestockExpenseEntity,
        autoApprove: Boolean,
        actor: MemberEntity?
    ): CloudWriteOutcome {
        val lvDao = livestockDao ?: return CloudWriteOutcome(savedLocally = false)
        val actorLabel = "${actor?.name ?: "Admin"} (${actor?.userRole?.displayName ?: "Admin"})"
        val saved = expense.copy(
            id = if (expense.id != 0L) expense.id else RsgSyncConstants.nextUniqueRecordId(),
            approvalStatus = if (autoApprove) LivestockConstants.APPROVAL_APPROVED else LivestockConstants.APPROVAL_PENDING,
            verifiedBy = if (autoApprove) actorLabel else "",
            approvedBy = if (autoApprove) actorLabel else "",
            postedTransactionKey = if (autoApprove) "LV_EXP_${expense.expenseCode}" else ""
        )
        lvDao.insertLivestockExpense(saved)
        appendLivestockHistory(
            animalCode = saved.animalCode,
            eventType = "EXPENSE",
            title = if (autoApprove) "Expense Approved: ${saved.category}" else "Expense Submitted (${saved.approvalStatus})",
            details = "${saved.expenseCode} • ${saved.description}",
            amountEffect = -saved.amount,
            actor = actor
        )
        val fsRes = syncLivestockExpenseRecord(saved)
        logAction(
            actor = actor,
            action = "$actorLabel logged livestock expense ${saved.expenseCode}.",
            module = "LIVESTOCK",
            details = "${saved.animalCode} • ${saved.category}: ${saved.amount} [${saved.approvalStatus}]",
            syncToCloud = fsRes?.isSuccess == true
        )
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    suspend fun updateLivestockExpense(
        expense: LivestockExpenseEntity,
        actor: MemberEntity?
    ): CloudWriteOutcome {
        val lvDao = livestockDao ?: return CloudWriteOutcome(savedLocally = false)
        val updated = expense.copy(timestamp = System.currentTimeMillis())
        lvDao.updateLivestockExpense(updated)
        appendLivestockHistory(
            animalCode = updated.animalCode,
            eventType = "EDIT",
            title = "Expense Edited (${updated.expenseCode})",
            details = "${updated.category}: ${updated.amount} • ${updated.description}",
            amountEffect = -updated.amount,
            actor = actor
        )
        val fsRes = syncLivestockExpenseRecord(updated)
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    suspend fun verifyLivestockExpense(
        expense: LivestockExpenseEntity,
        actor: MemberEntity?
    ): CloudWriteOutcome {
        val lvDao = livestockDao ?: return CloudWriteOutcome(savedLocally = false)
        val actorLabel = "${actor?.name ?: "Finance"} (${actor?.userRole?.displayName ?: "Finance Admin"})"
        val verified = expense.copy(
            approvalStatus = LivestockConstants.APPROVAL_VERIFIED,
            verifiedBy = actorLabel,
            timestamp = System.currentTimeMillis()
        )
        lvDao.updateLivestockExpense(verified)
        val fsRes = syncLivestockExpenseRecord(verified)
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    suspend fun approveOrRejectLivestockExpense(
        expense: LivestockExpenseEntity,
        approve: Boolean,
        actor: MemberEntity?
    ): LivestockMutationOutcome {
        val lvDao = livestockDao ?: return LivestockMutationOutcome(false, "Livestock database unavailable")
        val actorLabel = "${actor?.name ?: "Super Admin"} (${actor?.userRole?.displayName ?: "Super Admin"})"
        val updated = if (approve) {
            lvDao.approveLivestockExpenseAtomic(expense.expenseCode, actorLabel)
                ?: return LivestockMutationOutcome(false, "Expense already approved or unavailable.")
        } else {
            if (expense.isApproved) {
                return LivestockMutationOutcome(false, "Approved expense cannot be rejected; use authorized soft delete instead.")
            }
            val rej = expense.copy(
                approvalStatus = LivestockConstants.APPROVAL_REJECTED,
                approvedBy = actorLabel,
                timestamp = System.currentTimeMillis()
            )
            lvDao.updateLivestockExpense(rej)
            rej
        }
        appendLivestockHistory(
            animalCode = updated.animalCode,
            eventType = "APPROVAL",
            title = if (approve) "Expense Approved (Cash Out)" else "Expense Rejected",
            details = "${updated.expenseCode} • ${updated.category}: ${updated.amount}",
            amountEffect = if (approve) -updated.amount else 0.0,
            actor = actor
        )
        val fsRes = syncLivestockExpenseRecord(updated)
        val httpOk = pushHttpState()
        return LivestockMutationOutcome(true, if (approve) "Livestock expense approved & deducted from Cash Balance!" else "Expense rejected.", buildWriteOutcome(fsRes, httpOk))
    }

    suspend fun softDeleteLivestockExpense(
        expense: LivestockExpenseEntity,
        actor: MemberEntity?
    ): CloudWriteOutcome {
        val lvDao = livestockDao ?: return CloudWriteOutcome(savedLocally = false)
        val actorLabel = "${actor?.name ?: "Super Admin"} (${actor?.userRole?.displayName ?: "Super Admin"})"
        val softDeleted = expense.copy(
            isDeleted = true,
            deletedAt = System.currentTimeMillis(),
            deletedBy = actorLabel,
            timestamp = System.currentTimeMillis()
        )
        lvDao.updateLivestockExpense(softDeleted)
        appendLivestockHistory(
            animalCode = softDeleted.animalCode,
            eventType = "DELETE",
            title = "Expense Soft-Deleted (${softDeleted.expenseCode})",
            details = "Soft-deleted by $actorLabel (Audit preserved).",
            actor = actor
        )
        val fsRes = syncLivestockExpenseRecord(softDeleted)
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    // Livestock Sales & Profit Calculation / Distribution
    suspend fun submitLivestockSale(
        sale: LivestockSaleEntity,
        autoApprove: Boolean,
        actor: MemberEntity?
    ): LivestockMutationOutcome {
        val lvDao = livestockDao ?: return LivestockMutationOutcome(false, "Livestock database unavailable")
        val submitted = lvDao.submitLivestockSaleAtomic(sale)
            ?: return LivestockMutationOutcome(false, "Cannot sell this animal: it must be ACTIVE with an approved purchase and no duplicate sale.")
        if (autoApprove) {
            return approveOrRejectLivestockSale(submitted, approve = true, actor = actor)
        }
        appendLivestockHistory(
            animalCode = submitted.animalCode,
            eventType = "SALE",
            title = "Sale Recorded (Pending Approval)",
            details = "${submitted.saleCode} to ${submitted.buyerName} (${submitted.salePrice})",
            amountEffect = submitted.salePrice,
            actor = actor
        )
        val fsRes = syncLivestockSaleRecord(submitted)
        logAction(
            actor = actor,
            action = "${actor?.userRole?.displayName ?: "Admin"} recorded sale ${submitted.saleCode}.",
            module = "LIVESTOCK",
            details = "Sale of ${submitted.animalCode} for ${submitted.salePrice} to ${submitted.buyerName}",
            syncToCloud = fsRes?.isSuccess == true
        )
        val httpOk = pushHttpState()
        return LivestockMutationOutcome(true, "Sale submitted for financial verification & Super Admin approval.", buildWriteOutcome(fsRes, httpOk))
    }

    suspend fun verifyLivestockSale(
        sale: LivestockSaleEntity,
        actor: MemberEntity?
    ): CloudWriteOutcome {
        val lvDao = livestockDao ?: return CloudWriteOutcome(savedLocally = false)
        val actorLabel = "${actor?.name ?: "Finance"} (${actor?.userRole?.displayName ?: "Finance Admin"})"
        val verified = sale.copy(
            approvalStatus = LivestockConstants.APPROVAL_VERIFIED,
            verifiedBy = actorLabel,
            timestamp = System.currentTimeMillis()
        )
        lvDao.updateLivestockSale(verified)
        val fsRes = syncLivestockSaleRecord(verified)
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    suspend fun approveOrRejectLivestockSale(
        sale: LivestockSaleEntity,
        approve: Boolean,
        actor: MemberEntity?
    ): LivestockMutationOutcome {
        val lvDao = livestockDao ?: return LivestockMutationOutcome(false, "Livestock database unavailable")
        val actorLabel = "${actor?.name ?: "Super Admin"} (${actor?.userRole?.displayName ?: "Super Admin"})"
        if (!approve) {
            if (sale.isApproved) {
                return LivestockMutationOutcome(false, "Approved sale cannot be rejected; use authorized soft delete.")
            }
            val rej = sale.copy(
                approvalStatus = LivestockConstants.APPROVAL_REJECTED,
                approvedBy = actorLabel,
                timestamp = System.currentTimeMillis()
            )
            lvDao.updateLivestockSale(rej)
            appendLivestockHistory(
                animalCode = rej.animalCode,
                eventType = "APPROVAL",
                title = "Sale Rejected (${rej.saleCode})",
                details = "Rejected by $actorLabel",
                actor = actor
            )
            val fsRes = syncLivestockSaleRecord(rej)
            val httpOk = pushHttpState()
            return LivestockMutationOutcome(true, "Sale rejected.", buildWriteOutcome(fsRes, httpOk))
        }

        val (approvedSale, createdDist) = lvDao.approveLivestockSaleAndCreateDistributionAtomic(
            saleCode = sale.saleCode,
            approverLabel = actorLabel
        ) ?: return LivestockMutationOutcome(false, "Sale already approved or invalid animal.")

        val updatedAnimal = lvDao.getAnimalByCode(approvedSale.animalCode)
        appendLivestockHistory(
            animalCode = approvedSale.animalCode,
            eventType = "SALE",
            title = "Sale Approved & Cash In Posted (${approvedSale.saleCode})",
            details = "Buyer: ${approvedSale.buyerName} • Tx ${approvedSale.postedTransactionKey}",
            amountEffect = approvedSale.salePrice,
            actor = actor
        )
        val fsRes = syncLivestockSaleRecord(approvedSale)
        if (updatedAnimal != null) syncAnimalRecord(updatedAnimal)
        if (createdDist != null) syncProfitDistributionRecord(createdDist)

        logAction(
            actor = actor,
            action = "$actorLabel approved livestock sale ${approvedSale.saleCode}.",
            module = "LIVESTOCK",
            details = "Sale ${approvedSale.saleCode} (${approvedSale.animalCode}) = ${approvedSale.salePrice} posted to Cash Balance",
            syncToCloud = fsRes?.isSuccess == true
        )
        val httpOk = pushHttpState()
        return LivestockMutationOutcome(true, "Sale approved, Cash In posted & P/L calculated!", buildWriteOutcome(fsRes, httpOk))
    }

    suspend fun softDeleteLivestockSale(
        sale: LivestockSaleEntity,
        actor: MemberEntity?
    ): CloudWriteOutcome {
        val lvDao = livestockDao ?: return CloudWriteOutcome(savedLocally = false)
        val actorLabel = "${actor?.name ?: "Super Admin"} (${actor?.userRole?.displayName ?: "Super Admin"})"
        val softDeleted = sale.copy(
            isDeleted = true,
            deletedAt = System.currentTimeMillis(),
            deletedBy = actorLabel,
            timestamp = System.currentTimeMillis()
        )
        lvDao.updateLivestockSale(softDeleted)
        // Also soft-delete linked unpaid distribution if any
        val linkedDist = lvDao.getProfitDistributionBySaleCode(softDeleted.saleCode)
        if (linkedDist != null && !linkedDist.isPaid) {
            val softDist = linkedDist.copy(
                isDeleted = true,
                deletedAt = System.currentTimeMillis(),
                deletedBy = actorLabel,
                timestamp = System.currentTimeMillis()
            )
            lvDao.updateProfitDistribution(softDist)
            syncProfitDistributionRecord(softDist)
        }
        val animal = lvDao.getAnimalByCode(softDeleted.animalCode)
        if (animal != null && animal.status.equals("SOLD", ignoreCase = true)) {
            val restored = animal.copy(status = "ACTIVE", timestamp = System.currentTimeMillis())
            lvDao.updateAnimal(restored)
            syncAnimalRecord(restored)
        }
        appendLivestockHistory(
            animalCode = softDeleted.animalCode,
            eventType = "DELETE",
            title = "Sale Soft-Deleted (${softDeleted.saleCode})",
            details = "Soft-deleted by $actorLabel",
            actor = actor
        )
        val fsRes = syncLivestockSaleRecord(softDeleted)
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    suspend fun updateProfitDistributionShares(
        dist: LivestockProfitDistributionEntity,
        newRsgSharePercent: Double,
        newCaretakerSharePercent: Double,
        notes: String,
        actor: MemberEntity?
    ): LivestockMutationOutcome {
        val lvDao = livestockDao ?: return LivestockMutationOutcome(false, "Livestock database unavailable")
        if (dist.isPaid) {
            return LivestockMutationOutcome(false, "Paid profit distributions cannot change percentages.")
        }
        val breakdown = LivestockFinanceCalculator.calculateProfitBreakdown(
            salePrice = dist.salePrice,
            purchaseCost = dist.purchaseCost,
            approvedExpensesTotal = dist.approvedExpensesTotal,
            rsgSharePercentRaw = newRsgSharePercent,
            caretakerSharePercentRaw = newCaretakerSharePercent
        )
        val updated = dist.copy(
            rsgCapitalReturned = breakdown.rsgCapitalReturned,
            netProfitOrLoss = breakdown.netProfitOrLoss,
            rsgSharePercent = breakdown.rsgSharePercent,
            caretakerSharePercent = breakdown.caretakerSharePercent,
            rsgProfitShare = breakdown.rsgProfitShare,
            caretakerProfitShare = breakdown.caretakerProfitShare,
            unpaidToCaretakerAmount = if (dist.caretakerCode.isNotBlank()) breakdown.caretakerProfitShare else 0.0,
            notes = notes.trim().ifBlank { dist.notes },
            timestamp = System.currentTimeMillis()
        )
        lvDao.updateProfitDistribution(updated)
        val fsRes = syncProfitDistributionRecord(updated)
        val httpOk = pushHttpState()
        return LivestockMutationOutcome(true, "Profit sharing percentages recalculated.", buildWriteOutcome(fsRes, httpOk))
    }

    suspend fun approveProfitDistribution(
        dist: LivestockProfitDistributionEntity,
        approve: Boolean,
        actor: MemberEntity?
    ): LivestockMutationOutcome {
        val lvDao = livestockDao ?: return LivestockMutationOutcome(false, "Livestock database unavailable")
        if (dist.isPaid) return LivestockMutationOutcome(false, "Already paid.")
        val actorLabel = "${actor?.name ?: "Super Admin"} (${actor?.userRole?.displayName ?: "Super Admin"})"
        val updated = dist.copy(
            approvalStatus = if (approve) LivestockConstants.APPROVAL_APPROVED else LivestockConstants.APPROVAL_REJECTED,
            paymentStatus = if (approve && dist.caretakerProfitShare > 0.001) LivestockConstants.PAYOUT_APPROVED else LivestockConstants.PAYOUT_UNPAID,
            approvedBy = actorLabel,
            timestamp = System.currentTimeMillis()
        )
        lvDao.updateProfitDistribution(updated)
        appendLivestockHistory(
            animalCode = updated.animalCode,
            eventType = "PROFIT_DIST",
            title = if (approve) "Profit Distribution Approved" else "Profit Distribution Rejected",
            details = "${updated.distributionCode} • RSG Share: ${updated.rsgProfitShare}, Caretaker Share: ${updated.caretakerProfitShare}",
            actor = actor
        )
        val fsRes = syncProfitDistributionRecord(updated)
        val httpOk = pushHttpState()
        return LivestockMutationOutcome(true, if (approve) "Profit distribution authorized for caretaker payout!" else "Distribution rejected.", buildWriteOutcome(fsRes, httpOk))
    }

    suspend fun payCaretakerProfitDistribution(
        dist: LivestockProfitDistributionEntity,
        paidDate: String,
        paymentMethod: String,
        notes: String,
        actor: MemberEntity?
    ): LivestockMutationOutcome {
        val lvDao = livestockDao ?: return LivestockMutationOutcome(false, "Livestock database unavailable")
        val actorLabel = "${actor?.name ?: "Finance"} (${actor?.userRole?.displayName ?: "Admin"})"
        val paid = lvDao.payCaretakerProfitDistributionAtomic(
            distributionCode = dist.distributionCode,
            paidDate = paidDate.ifBlank { SecurityUtils.currentDateString() },
            paymentMethod = paymentMethod.ifBlank { "Cash" },
            payerLabel = actorLabel,
            notes = notes
        ) ?: return LivestockMutationOutcome(
            false,
            "Cannot pay: distribution must be approved first, have positive caretaker share, and not already be paid."
        )
        appendLivestockHistory(
            animalCode = paid.animalCode,
            eventType = "PAYOUT",
            title = "Caretaker Profit Paid (${paid.receiptNumber})",
            details = "Paid ${paid.paidToCaretakerAmount} to ${paid.caretakerName} via ${paid.paymentMethod} • Tx ${paid.transactionId}",
            amountEffect = -paid.paidToCaretakerAmount,
            actor = actor
        )
        val fsRes = syncProfitDistributionRecord(paid)
        logAction(
            actor = actor,
            action = "$actorLabel paid caretaker share ${paid.distributionCode}.",
            module = "LIVESTOCK",
            details = "Paid ${paid.paidToCaretakerAmount} to ${paid.caretakerName} • Receipt ${paid.receiptNumber}",
            syncToCloud = fsRes?.isSuccess == true
        )
        val httpOk = pushHttpState()
        return LivestockMutationOutcome(true, "Caretaker profit paid & deducted from Cash Balance! Receipt ${paid.receiptNumber} ready.", buildWriteOutcome(fsRes, httpOk))
    }

    suspend fun softDeleteLivestockSaleAndDist(
        dist: LivestockProfitDistributionEntity,
        actor: MemberEntity?
    ): CloudWriteOutcome {
        val lvDao = livestockDao ?: return CloudWriteOutcome(savedLocally = false)
        val actorLabel = "${actor?.name ?: "Super Admin"} (${actor?.userRole?.displayName ?: "Super Admin"})"
        val softDist = dist.copy(
            isDeleted = true,
            deletedAt = System.currentTimeMillis(),
            deletedBy = actorLabel,
            timestamp = System.currentTimeMillis()
        )
        lvDao.updateProfitDistribution(softDist)
        val fsRes = syncProfitDistributionRecord(softDist)
        val httpOk = pushHttpState()
        return buildWriteOutcome(fsRes, httpOk)
    }

    // =========================================================================
    // PROFIT DISTRIBUTION MANAGEMENT SYSTEM OPERATIONS
    // =========================================================================

    data class PdMutationOutcome(
        val success: Boolean,
        val message: String,
        val cloudOutcome: CloudWriteOutcome = CloudWriteOutcome(savedLocally = success),
        val notificationEvent: Pair<String, String>? = null
    )

    private suspend fun isCloudSyncConfigured(): Boolean {
        if (firestoreSync != null) return true
        val settings = dao.getAppSettingsOnce()
        return settings?.cloudSyncEnabled == true && RsgCloudSyncManager.isEndpointConfigured(settings.cloudSyncEndpoint)
    }

    private suspend fun initialPdSyncStatus(): String {
        return if (isCloudSyncConfigured()) {
            ProfitDistributionConstants.SYNC_PENDING
        } else {
            ProfitDistributionConstants.SYNC_SYNCED
        }
    }

    private fun resolvePdSyncStatus(fsRes: Result<Unit>?, httpOk: Boolean, cloudConfigured: Boolean): String {
        return when {
            fsRes?.isSuccess == true || httpOk -> ProfitDistributionConstants.SYNC_SYNCED
            cloudConfigured -> ProfitDistributionConstants.SYNC_PENDING
            else -> ProfitDistributionConstants.SYNC_SYNCED
        }
    }

    private suspend fun markPendingPdRecordsSynced() {
        profitDistributionDao?.markAllPendingAsSyncedAtomically(System.currentTimeMillis())
    }

    private suspend fun syncPdRun(run: ProfitDistributionRunEntity): Result<Unit>? {
        val pdDao = profitDistributionDao ?: return null
        return runCatching {
            activeFirestore?.upsertDomainRecord(
                domainId = RsgSyncConstants.DOMAIN_PD_RUNS,
                recordKey = RsgFirestoreMapper.pdRunKey(run),
                recordMap = RsgFirestoreMapper.pdRunToMap(run),
                allDomainRecordsFallback = {
                    pdDao.getAllDistributionRunsOnce().associate {
                        RsgFirestoreMapper.pdRunKey(it) to RsgFirestoreMapper.pdRunToMap(it)
                    }
                }
            )
        }.getOrElse { Result.failure(it) }
    }

    private suspend fun syncPdStatement(stmt: ShareholderStatementEntity): Result<Unit>? {
        val pdDao = profitDistributionDao ?: return null
        return runCatching {
            activeFirestore?.upsertDomainRecord(
                domainId = RsgSyncConstants.DOMAIN_PD_STATEMENTS,
                recordKey = RsgFirestoreMapper.pdStatementKey(stmt),
                recordMap = RsgFirestoreMapper.pdStatementToMap(stmt),
                allDomainRecordsFallback = {
                    pdDao.getAllShareholderStatementsOnce().associate {
                        RsgFirestoreMapper.pdStatementKey(it) to RsgFirestoreMapper.pdStatementToMap(it)
                    }
                }
            )
        }.getOrElse { Result.failure(it) }
    }

    private suspend fun syncPdPayment(payment: ProfitPaymentEntity): Result<Unit>? {
        val pdDao = profitDistributionDao ?: return null
        return runCatching {
            activeFirestore?.upsertDomainRecord(
                domainId = RsgSyncConstants.DOMAIN_PD_PAYMENTS,
                recordKey = RsgFirestoreMapper.pdPaymentKey(payment),
                recordMap = RsgFirestoreMapper.pdPaymentToMap(payment),
                allDomainRecordsFallback = {
                    pdDao.getAllProfitPaymentsOnce().associate {
                        RsgFirestoreMapper.pdPaymentKey(it) to RsgFirestoreMapper.pdPaymentToMap(it)
                    }
                }
            )
        }.getOrElse { Result.failure(it) }
    }

    private suspend fun syncPdGroupLedger(entry: GroupLedgerEntity): Result<Unit>? {
        val pdDao = profitDistributionDao ?: return null
        return runCatching {
            activeFirestore?.upsertDomainRecord(
                domainId = RsgSyncConstants.DOMAIN_PD_GROUP_LEDGER,
                recordKey = RsgFirestoreMapper.pdGroupLedgerKey(entry),
                recordMap = RsgFirestoreMapper.pdGroupLedgerToMap(entry),
                allDomainRecordsFallback = {
                    pdDao.getAllGroupLedgerEntriesOnce().associate {
                        RsgFirestoreMapper.pdGroupLedgerKey(it) to RsgFirestoreMapper.pdGroupLedgerToMap(it)
                    }
                }
            )
        }.getOrElse { Result.failure(it) }
    }

    private suspend fun syncPdWelfareLedger(entry: WelfareLedgerEntity): Result<Unit>? {
        val pdDao = profitDistributionDao ?: return null
        return runCatching {
            activeFirestore?.upsertDomainRecord(
                domainId = RsgSyncConstants.DOMAIN_PD_WELFARE_LEDGER,
                recordKey = RsgFirestoreMapper.pdWelfareLedgerKey(entry),
                recordMap = RsgFirestoreMapper.pdWelfareLedgerToMap(entry),
                allDomainRecordsFallback = {
                    pdDao.getAllWelfareLedgerEntriesOnce().associate {
                        RsgFirestoreMapper.pdWelfareLedgerKey(it) to RsgFirestoreMapper.pdWelfareLedgerToMap(it)
                    }
                }
            )
        }.getOrElse { Result.failure(it) }
    }

    private suspend fun syncPdPeriod(period: ProfitPeriodEntity): Result<Unit>? {
        val pdDao = profitDistributionDao ?: return null
        return runCatching {
            activeFirestore?.upsertDomainRecord(
                domainId = RsgSyncConstants.DOMAIN_PD_PERIODS,
                recordKey = RsgFirestoreMapper.pdPeriodKey(period),
                recordMap = RsgFirestoreMapper.pdPeriodToMap(period),
                allDomainRecordsFallback = {
                    pdDao.getAllPeriodsOnce().associate {
                        RsgFirestoreMapper.pdPeriodKey(it) to RsgFirestoreMapper.pdPeriodToMap(it)
                    }
                }
            )
        }.getOrElse { Result.failure(it) }
    }

    private suspend fun syncPdLedgerEntry(entry: ProfitLedgerEntryEntity): Result<Unit>? {
        val pdDao = profitDistributionDao ?: return null
        return runCatching {
            activeFirestore?.upsertDomainRecord(
                domainId = RsgSyncConstants.DOMAIN_PD_LEDGER,
                recordKey = RsgFirestoreMapper.pdLedgerKey(entry),
                recordMap = RsgFirestoreMapper.pdLedgerToMap(entry),
                allDomainRecordsFallback = {
                    pdDao.getAllProfitLedgerEntriesOnce().take(500).associate {
                        RsgFirestoreMapper.pdLedgerKey(it) to RsgFirestoreMapper.pdLedgerToMap(it)
                    }
                }
            )
        }.getOrElse { Result.failure(it) }
    }

    private suspend fun syncPdApproval(approval: DistributionApprovalEntity): Result<Unit>? {
        val pdDao = profitDistributionDao ?: return null
        return runCatching {
            activeFirestore?.upsertDomainRecord(
                domainId = RsgSyncConstants.DOMAIN_PD_APPROVALS,
                recordKey = RsgFirestoreMapper.pdApprovalKey(approval),
                recordMap = RsgFirestoreMapper.pdApprovalToMap(approval),
                allDomainRecordsFallback = {
                    pdDao.getAllDistributionApprovalsOnce().take(400).associate {
                        RsgFirestoreMapper.pdApprovalKey(it) to RsgFirestoreMapper.pdApprovalToMap(it)
                    }
                }
            )
        }.getOrElse { Result.failure(it) }
    }

    private fun buildPdLedgerEntry(
        runCode: String = "",
        periodCode: String = "",
        memberId: String = "",
        transactionType: String,
        amount: Double,
        date: String = SecurityUtils.currentDateString(),
        actor: MemberEntity?,
        description: String,
        approvalStatus: String,
        auditHistory: String,
        syncStatus: String
    ): ProfitLedgerEntryEntity {
        val id = RsgSyncConstants.nextUniqueRecordId()
        val txId = "RSG-PDL-${id.toString().takeLast(6)}"
        val nowTime = SecurityUtils.currentTimeString()
        val safeDate = date.ifBlank { SecurityUtils.currentDateString() }
        return ProfitLedgerEntryEntity(
            id = id,
            txId = txId,
            runCode = runCode,
            periodCode = periodCode,
            memberId = memberId,
            transactionType = transactionType,
            amount = round(amount * 100.0) / 100.0,
            date = safeDate,
            dateTime = "$safeDate $nowTime",
            userId = actor?.memberId ?: "SYSTEM",
            userName = actor?.let { "${it.name} (${it.userRole.displayName})" } ?: "RSG System",
            description = description,
            approvalStatus = approvalStatus,
            auditHistory = auditHistory,
            syncStatus = syncStatus
        )
    }

    private fun buildDistributionApproval(
        runCode: String = "",
        targetType: String,
        targetCode: String,
        stage: String,
        decision: String,
        actor: MemberEntity?,
        remarks: String,
        syncStatus: String
    ): DistributionApprovalEntity {
        val id = RsgSyncConstants.nextUniqueRecordId()
        val approvalCode = "RSG-PDA-${id.toString().takeLast(6)}"
        return DistributionApprovalEntity(
            id = id,
            approvalCode = approvalCode,
            runCode = runCode,
            targetType = targetType,
            targetCode = targetCode,
            stage = stage,
            decision = decision,
            actorMemberId = actor?.memberId ?: "SYSTEM",
            actorName = actor?.name ?: "RSG System",
            actorRole = actor?.userRole?.displayName ?: "Super Admin",
            remarks = remarks,
            dateTime = "${SecurityUtils.currentDateString()} ${SecurityUtils.currentTimeString()}",
            syncStatus = syncStatus
        )
    }

    private suspend fun syncCashEntryRecord(entry: CashEntryEntity): Result<Unit>? {
        return runCatching {
            activeFirestore?.upsertDomainRecord(
                domainId = RsgSyncConstants.DOMAIN_CASH,
                recordKey = RsgFirestoreMapper.recordKey("csh", entry.id),
                recordMap = RsgFirestoreMapper.cashToMap(entry),
                allDomainRecordsFallback = {
                    dao.getAllCashEntriesOnce().associate {
                        RsgFirestoreMapper.recordKey("csh", it.id) to RsgFirestoreMapper.cashToMap(it)
                    }
                }
            )
        }.getOrElse { Result.failure(it) }
    }

    private suspend fun insertIdempotentPdCashEntryLocal(
        type: String,
        amount: Double,
        date: String,
        uniqueTag: String,
        description: String,
        addedBy: String
    ): CashEntryEntity? {
        if (amount <= 0.0) return null
        val existingCash = dao.getAllCashEntriesOnce()
        val taggedDesc = "$description [$uniqueTag]"
        if (existingCash.any { it.description.contains("[$uniqueTag]") }) {
            return null
        }
        val entry = CashEntryEntity(
            id = RsgSyncConstants.nextUniqueRecordId(),
            type = type,
            amount = round(amount * 100.0) / 100.0,
            date = date.ifBlank { SecurityUtils.currentDateString() },
            description = taggedDesc,
            addedBy = addedBy
        )
        dao.insertCashEntry(entry)
        return entry
    }

    private suspend fun insertPdNoticeLocal(title: String, message: String, actor: MemberEntity?): NoticeEntity {
        val notice = NoticeEntity(
            id = RsgSyncConstants.nextUniqueRecordId(),
            title = title,
            message = message,
            date = SecurityUtils.currentDateString(),
            author = actor?.name ?: "RSG System",
            authorRole = actor?.userRole?.displayName ?: "Admin",
            isPinned = false
        )
        dao.insertNotice(notice)
        return notice
    }

    private suspend fun syncPdNoticeRecord(notice: NoticeEntity) {
        runCatching {
            activeFirestore?.upsertDomainRecord(
                domainId = RsgSyncConstants.DOMAIN_NOTICES,
                recordKey = RsgFirestoreMapper.recordKey("ntc", notice.id),
                recordMap = RsgFirestoreMapper.noticeToMap(notice),
                allDomainRecordsFallback = {
                    dao.getAllNoticesOnce().associate {
                        RsgFirestoreMapper.recordKey("ntc", it.id) to RsgFirestoreMapper.noticeToMap(it)
                    }
                }
            )
        }
    }

    private suspend fun insertPdAuditLogLocal(
        actor: MemberEntity?,
        action: String,
        details: String
    ): AuditLogEntity {
        val log = AuditLogEntity(
            id = RsgSyncConstants.nextUniqueRecordId(),
            user = actor?.name ?: "System",
            userRole = actor?.userRole?.displayName ?: "System",
            action = action,
            date = SecurityUtils.currentDateString(),
            time = SecurityUtils.currentTimeString(),
            module = "PROFIT_DISTRIBUTION",
            details = details
        )
        dao.insertAuditLog(log)
        return log
    }

    private suspend fun computeRecalculatedStatement(
        pdDao: ProfitDistributionDao,
        statement: ShareholderStatementEntity,
        extraApprovedPayment: ProfitPaymentEntity? = null
    ): ShareholderStatementEntity {
        val existingApproved = pdDao.getAllProfitPaymentsOnce().filter {
            !it.isDeleted &&
                it.runCode.equals(statement.runCode, ignoreCase = true) &&
                it.memberId.equals(statement.memberId, ignoreCase = true) &&
                it.isApproved
        }.toMutableList()
        if (extraApprovedPayment != null && extraApprovedPayment.isApproved) {
            existingApproved.removeAll { it.paymentCode.equals(extraApprovedPayment.paymentCode, ignoreCase = true) }
            existingApproved.add(extraApprovedPayment)
        }
        val netPaid = (round(existingApproved.sumOf { it.amountPaid } * 100.0) / 100.0).coerceAtLeast(0.0)
        val remaining = (round((statement.effectiveEntitlement - netPaid) * 100.0) / 100.0).coerceAtLeast(0.0)
        val status = when {
            statement.effectiveEntitlement <= 0.0 -> ProfitDistributionConstants.PAYOUT_PAID
            remaining <= 0.001 -> ProfitDistributionConstants.PAYOUT_PAID
            netPaid > 0.001 -> ProfitDistributionConstants.PAYOUT_PARTIAL
            else -> ProfitDistributionConstants.PAYOUT_UNPAID
        }
        val latestDate = existingApproved
            .filter { !it.isAdjustment && it.amountPaid > 0.0 }
            .maxByOrNull { it.timestamp }
            ?.paymentDate
            .orEmpty()
        return statement.copy(
            totalPaid = netPaid,
            remainingPayable = remaining,
            paymentStatus = status,
            lastPaymentDate = latestDate,
            syncStatus = statement.syncStatus,
            timestamp = System.currentTimeMillis()
        )
    }

    suspend fun computeVerifiedAvailableNetProfit(profitSource: String = "CONSOLIDATED"): Double {
        val investmentsNet = dao.getAllInvestmentsOnce().sumOf { it.netProfitOrLoss }
        val livestockNet = livestockDao?.getAllProfitDistributionsOnce()
            ?.filter { !it.isDeleted && it.approvalStatus.equals(LivestockConstants.APPROVAL_APPROVED, ignoreCase = true) }
            ?.sumOf { it.rsgProfitShare } ?: 0.0
        val alreadyAllocated = profitDistributionDao?.getAllDistributionRunsOnce()
            ?.filter { !it.isDeleted && !it.isRejected }
            ?.sumOf { it.netDistributableProfit } ?: 0.0

        val grossSourceProfit = when (profitSource.trim().uppercase()) {
            "INVESTMENTS" -> investmentsNet
            "LIVESTOCK" -> livestockNet
            else -> investmentsNet + livestockNet
        }
        return (round((grossSourceProfit - alreadyAllocated) * 100.0) / 100.0).coerceAtLeast(0.0)
    }

    suspend fun createOrUpdateProfitPeriodManaged(
        title: String,
        startDate: String,
        endDate: String,
        profitSource: String,
        verifiedNetProfit: Double,
        actor: MemberEntity?,
        periodCodeOverride: String = ""
    ): PdMutationOutcome = withContext(Dispatchers.IO + NonCancellable) {
        val pdDao = profitDistributionDao
            ?: return@withContext PdMutationOutcome(false, "Profit Distribution database unavailable.")
        if (actor != null && actor.userRole !in listOf(UserRole.SUPER_ADMIN, UserRole.FINANCE_ADMIN)) {
            return@withContext PdMutationOutcome(false, "Only Finance Admin or Super Admin can manage accounting periods.")
        }
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) {
            return@withContext PdMutationOutcome(false, "Enter a financial period title.")
        }
        val cleanProfit = round(verifiedNetProfit.coerceAtLeast(0.0) * 100.0) / 100.0
        val cleanSource = profitSource.trim().uppercase().ifBlank { "CONSOLIDATED" }
        val actorLabel = actor?.let { "${it.name} (${it.userRole.displayName})" } ?: "Finance Admin"
        val cloudConfigured = isCloudSyncConfigured()
        val syncState = initialPdSyncStatus()

        val existing = if (periodCodeOverride.isNotBlank()) {
            pdDao.getPeriodByCode(periodCodeOverride.trim())
        } else {
            null
        }
        val period = if (existing != null) {
            existing.copy(
                title = cleanTitle,
                startDate = startDate.trim(),
                endDate = endDate.trim(),
                profitSource = cleanSource,
                verifiedNetProfit = cleanProfit,
                verifiedBy = actorLabel,
                syncStatus = syncState,
                timestamp = System.currentTimeMillis()
            )
        } else {
            val id = RsgSyncConstants.nextUniqueRecordId()
            ProfitPeriodEntity(
                id = id,
                periodCode = periodCodeOverride.trim().ifBlank { "RSG-PER-${id.toString().takeLast(6)}" },
                title = cleanTitle,
                startDate = startDate.trim().ifBlank { SecurityUtils.currentDateString() },
                endDate = endDate.trim().ifBlank { SecurityUtils.currentDateString() },
                profitSource = cleanSource,
                verifiedNetProfit = cleanProfit,
                status = "OPEN",
                verifiedBy = actorLabel,
                createdBy = actorLabel,
                syncStatus = syncState
            )
        }
        if (existing != null) pdDao.updatePeriod(period) else pdDao.insertPeriod(period)
        val verifiedPeriod = pdDao.getPeriodByCode(period.periodCode)
            ?: return@withContext PdMutationOutcome(false, "Failed to persist period ${period.periodCode} to local database.")
        val auditLog = insertPdAuditLogLocal(
            actor = actor,
            action = "Saved Financial Period ${verifiedPeriod.periodCode}",
            details = "$cleanTitle ($cleanSource) • Verified Net Profit: $cleanProfit"
        )

        val fsRes = syncPdPeriod(verifiedPeriod)
        val httpOk = pushHttpState()
        val finalSync = resolvePdSyncStatus(fsRes, httpOk, cloudConfigured)
        if (finalSync == ProfitDistributionConstants.SYNC_SYNCED && verifiedPeriod.syncStatus != ProfitDistributionConstants.SYNC_SYNCED) {
            pdDao.markAllPendingAsSyncedAtomically(System.currentTimeMillis())
        }
        if (fsRes?.isSuccess == true) {
            runCatching { syncAuditLogRecord(auditLog) }
        }
        PdMutationOutcome(
            success = true,
            message = "Financial Period ${verifiedPeriod.periodCode} saved (Verified Profit: $cleanProfit).",
            cloudOutcome = buildWriteOutcome(fsRes, httpOk)
        )
    }

    suspend fun calculateAndCreateProfitDistributionRun(
        title: String,
        netProfit: Double,
        actor: MemberEntity?,
        eligibleInvestmentBasis: String = ProfitDistributionConstants.BASIS_VERIFIED_DEPOSITED,
        approveImmediately: Boolean = (actor == null || actor.userRole == UserRole.SUPER_ADMIN)
    ): CloudWriteOutcome {
        val outcome = createProfitDistributionRunManaged(
            title = title,
            netProfit = netProfit,
            actor = actor,
            eligibleInvestmentBasis = eligibleInvestmentBasis,
            approveImmediately = approveImmediately
        )
        return if (outcome.success) {
            outcome.cloudOutcome.copy(savedLocally = true)
        } else {
            CloudWriteOutcome(savedLocally = false, cloudSynced = false, cloudErrorMessage = outcome.message)
        }
    }

    suspend fun createProfitDistributionRunManaged(
        title: String,
        netProfit: Double,
        actor: MemberEntity?,
        eligibleInvestmentBasis: String = ProfitDistributionConstants.BASIS_VERIFIED_DEPOSITED,
        approveImmediately: Boolean = (actor == null || actor.userRole == UserRole.SUPER_ADMIN),
        periodCode: String = "",
        profitSource: String = "CONSOLIDATED",
        saveAsDraft: Boolean = false,
        submitForApproval: Boolean = false
    ): PdMutationOutcome = withContext(Dispatchers.IO + NonCancellable) {
        val pdDao = profitDistributionDao
            ?: return@withContext PdMutationOutcome(false, "Profit Distribution database unavailable.")
        if (actor != null && actor.userRole !in listOf(UserRole.SUPER_ADMIN, UserRole.FINANCE_ADMIN)) {
            return@withContext PdMutationOutcome(false, "Only Super Admin or Finance Admin can create distribution runs.")
        }
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank() || netProfit <= 0.0) {
            return@withContext PdMutationOutcome(false, "Enter a valid run title and positive net distributable profit.")
        }

        val cleanPeriodCode = periodCode.trim()
        val cleanSource = profitSource.trim().uppercase().ifBlank { "CONSOLIDATED" }
        val existingRuns = pdDao.getAllDistributionRunsOnce().filter { !it.isDeleted && !it.isRejected }
        if (cleanPeriodCode.isNotBlank() && existingRuns.any {
                it.periodCode.equals(cleanPeriodCode, ignoreCase = true) &&
                    it.profitSource.equals(cleanSource, ignoreCase = true)
            }
        ) {
            return@withContext PdMutationOutcome(
                false,
                "Duplicate distribution prevented: A distribution run already exists for period $cleanPeriodCode ($cleanSource)."
            )
        }

        val members = dao.getAllMembersOnce().filter { it.isActive }
        val allContributions = dao.getAllFundContributionsOnce()
        val (eligibleContributions, _) = ProfitDistributionCalculator.filterEligibleContributions(
            contributions = allContributions,
            eligibleInvestmentBasis = eligibleInvestmentBasis
        )
        val investmentPairs = members.map { m ->
            val sum = eligibleContributions
                .filter { it.memberId.equals(m.memberId, ignoreCase = true) }
                .sumOf { it.amount }
            m.memberId to sum
        }
        val totalEligible = investmentPairs.sumOf { it.second }
        if (totalEligible <= 0.0) {
            return@withContext PdMutationOutcome(false, "Total eligible deposited shareholder investment must be greater than 0.")
        }

        val breakdown = ProfitDistributionCalculator.calculateBreakdown(netProfit)
        val allocations = ProfitDistributionCalculator.calculateShareholderAllocations(
            shareholderAllocation = breakdown.shareholderAllocation,
            eligibleInvestments = investmentPairs
        )

        val runId = RsgSyncConstants.nextUniqueRecordId()
        val runCode = "RSG-PDF-${runId.toString().takeLast(6)}"
        val dateStr = SecurityUtils.currentDateString()
        val canSuperApproveNow = (actor == null) || (actor.userRole == UserRole.SUPER_ADMIN && approveImmediately)
        val isApprovedNow = !saveAsDraft && !submitForApproval && canSuperApproveNow

        val workflowStage = when {
            saveAsDraft -> ProfitDistributionConstants.STAGE_DRAFT
            isApprovedNow -> ProfitDistributionConstants.STAGE_APPROVED
            else -> ProfitDistributionConstants.STAGE_PENDING_APPROVAL
        }
        val approvalStatus = when {
            saveAsDraft -> ProfitDistributionConstants.STATUS_DRAFT
            isApprovedNow -> ProfitDistributionConstants.STATUS_APPROVED
            else -> ProfitDistributionConstants.STATUS_PENDING
        }

        val actorLabel = actor?.let { "${it.name} (${it.userRole.displayName})" } ?: "Super Admin"
        val approvedByLabel = if (isApprovedNow) actorLabel else ""
        val verifiedByLabel = if (!saveAsDraft && (actor == null || actor.userRole in listOf(UserRole.SUPER_ADMIN, UserRole.FINANCE_ADMIN))) actorLabel else ""
        val initialSyncStatus = initialPdSyncStatus()

        val runEntity = ProfitDistributionRunEntity(
            id = runId,
            runCode = runCode,
            title = cleanTitle,
            netDistributableProfit = breakdown.netProfit,
            groupAllocation = breakdown.groupAllocation,
            shareholderAllocation = breakdown.shareholderAllocation,
            welfareAllocation = breakdown.welfareAllocation,
            approvalStatus = approvalStatus,
            approvedBy = approvedByLabel,
            date = dateStr,
            createdBy = actorLabel,
            eligibleInvestmentBasis = eligibleInvestmentBasis,
            periodCode = cleanPeriodCode,
            profitSource = cleanSource,
            workflowStage = workflowStage,
            verifiedBy = verifiedByLabel,
            syncStatus = initialSyncStatus
        )

        val memberLookup = members.associateBy { it.memberId.uppercase() }
        val createdStatements = allocations.mapNotNull { alloc ->
            val m = memberLookup[alloc.memberId.uppercase()] ?: return@mapNotNull null
            ShareholderStatementEntity(
                id = RsgSyncConstants.nextUniqueRecordId(),
                runCode = runCode,
                memberId = m.memberId,
                memberName = m.name,
                eligibleInvestment = alloc.eligibleInvestment,
                investmentPercentage = alloc.investmentPercentage,
                profitEntitlement = alloc.profitEntitlement,
                totalPaid = 0.0,
                remainingPayable = alloc.profitEntitlement,
                paymentStatus = if (alloc.profitEntitlement > 0.001) {
                    ProfitDistributionConstants.PAYOUT_UNPAID
                } else {
                    ProfitDistributionConstants.PAYOUT_PAID
                },
                lastPaymentDate = "",
                syncStatus = initialSyncStatus
            )
        }

        val grpEntry = GroupLedgerEntity(
            id = RsgSyncConstants.nextUniqueRecordId(),
            txCode = "RSG-PDG-${RsgSyncConstants.nextUniqueRecordId().toString().takeLast(6)}",
            runCode = runCode,
            type = "ALLOCATION",
            category = ProfitDistributionConstants.GROUP_CAT_ALLOCATION,
            amount = breakdown.groupAllocation,
            date = dateStr,
            description = "38% Group Fund Allocation from $runCode ($cleanTitle)",
            recipientOrTarget = "RSG Group Fund Reserve",
            documentRef = cleanPeriodCode.ifBlank { runCode },
            addedBy = actorLabel,
            approvalStatus = approvalStatus,
            approvedBy = approvedByLabel,
            syncStatus = initialSyncStatus
        )

        val wlfEntry = WelfareLedgerEntity(
            id = RsgSyncConstants.nextUniqueRecordId(),
            txCode = "RSG-PDW-${RsgSyncConstants.nextUniqueRecordId().toString().takeLast(6)}",
            runCode = runCode,
            type = "ALLOCATION",
            category = ProfitDistributionConstants.WELFARE_CAT_ALLOCATION,
            amount = breakdown.welfareAllocation,
            date = dateStr,
            description = "2% Human Welfare Fund Allocation from $runCode ($cleanTitle)",
            recipientName = "RSG Human Welfare Reserve",
            documentRef = cleanPeriodCode.ifBlank { runCode },
            addedBy = actorLabel,
            approvalStatus = approvalStatus,
            approvedBy = approvedByLabel,
            syncStatus = initialSyncStatus
        )

        val ledgerEntries = mutableListOf<ProfitLedgerEntryEntity>()
        val approvals = mutableListOf<DistributionApprovalEntity>()
        var updatedPeriod: ProfitPeriodEntity? = null

        if (isApprovedNow) {
            val (lEntries, aEntries, updPeriod) = buildApprovedRunAccountingArtifacts(
                pdDao = pdDao,
                run = runEntity,
                statements = createdStatements,
                actor = actor,
                syncStatus = initialSyncStatus
            )
            ledgerEntries.addAll(lEntries)
            approvals.addAll(aEntries)
            updatedPeriod = updPeriod
        } else {
            ledgerEntries.add(
                buildPdLedgerEntry(
                    runCode = runCode,
                    periodCode = cleanPeriodCode,
                    transactionType = "NET_PROFIT_VERIFIED",
                    amount = breakdown.netProfit,
                    date = dateStr,
                    actor = actor,
                    description = "${if (saveAsDraft) "Draft" else "Submitted"} distribution run $runCode ($cleanTitle) from $cleanSource",
                    approvalStatus = approvalStatus,
                    auditHistory = "$workflowStage by $actorLabel",
                    syncStatus = initialSyncStatus
                )
            )
            approvals.add(
                buildDistributionApproval(
                    runCode = runCode,
                    targetType = "DISTRIBUTION_RUN",
                    targetCode = runCode,
                    stage = workflowStage,
                    decision = if (saveAsDraft) "DRAFT_SAVED" else "SUBMITTED",
                    actor = actor,
                    remarks = "$cleanTitle • Net ${breakdown.netProfit}",
                    syncStatus = initialSyncStatus
                )
            )
        }

        // 1. Atomic Room SQLite transaction FIRST (all-or-nothing, non-cancellable)
        pdDao.insertDistributionRunAtomically(
            run = runEntity,
            statements = createdStatements,
            groupEntry = grpEntry,
            welfareEntry = wlfEntry,
            ledgerEntries = ledgerEntries,
            approvals = approvals,
            updatedPeriod = updatedPeriod
        )

        // Readback verification to guarantee durability on disk before returning
        val persistedRun = pdDao.getDistributionRunByCode(runCode)
        val persistedStmts = pdDao.getStatementsForRunOnce(runCode)
        if (persistedRun == null || persistedStmts.size != createdStatements.size) {
            return@withContext PdMutationOutcome(
                false,
                "Local SQLite verification failed for $runCode. Please try again."
            )
        }

        val notifPair = when {
            isApprovedNow -> "Profit Distribution Approved ($runCode)" to
                "$cleanTitle: Net Profit ${breakdown.netProfit} allocated (60% Shareholders: ${breakdown.shareholderAllocation}, 38% Group: ${breakdown.groupAllocation}, 2% Welfare: ${breakdown.welfareAllocation}). New shareholder statements are now available."
            saveAsDraft -> "Distribution Draft Saved ($runCode)" to
                "$cleanTitle (${breakdown.netProfit}) saved as Draft by $actorLabel."
            else -> "Distribution Submitted for Approval ($runCode)" to
                "$cleanTitle (${breakdown.netProfit}) submitted for Super Admin authorization."
        }
        val notice = insertPdNoticeLocal(title = notifPair.first, message = notifPair.second, actor = actor)
        val auditLog = insertPdAuditLogLocal(
            actor = actor,
            action = "Created Profit Distribution Run $runCode ($workflowStage)",
            details = "Net: ${breakdown.netProfit} • Group(38%): ${breakdown.groupAllocation} • Shareholders(60%): ${breakdown.shareholderAllocation} • Welfare(2%): ${breakdown.welfareAllocation} • Basis: $eligibleInvestmentBasis • Source: $cleanSource"
        )

        // 2. Cloud sync AFTER local transaction commits
        val fsRes = syncPdRun(persistedRun)
        if (fsRes?.isSuccess == true) {
            createdStatements.forEach { syncPdStatement(it) }
            syncPdGroupLedger(grpEntry)
            syncPdWelfareLedger(wlfEntry)
            ledgerEntries.forEach { syncPdLedgerEntry(it) }
            approvals.forEach { syncPdApproval(it) }
            updatedPeriod?.let { syncPdPeriod(it) }
            syncPdNoticeRecord(notice)
            runCatching { syncAuditLogRecord(auditLog) }
        }
        val httpOk = pushHttpState()
        if (fsRes?.isSuccess == true || httpOk) {
            markPendingPdRecordsSynced()
        }
        val cloudOutcome = buildWriteOutcome(fsRes, httpOk)
        val msg = when {
            isApprovedNow -> "Distribution run $runCode approved & 60% / 38% / 2% allocated!"
            saveAsDraft -> "Distribution draft $runCode saved cleanly (Cash Balance untouched)."
            else -> "Distribution run $runCode submitted as PENDING Super Admin approval."
        }
        PdMutationOutcome(true, msg, cloudOutcome, notifPair)
    }

    private suspend fun buildApprovedRunAccountingArtifacts(
        pdDao: ProfitDistributionDao,
        run: ProfitDistributionRunEntity,
        statements: List<ShareholderStatementEntity>,
        actor: MemberEntity?,
        syncStatus: String
    ): Triple<List<ProfitLedgerEntryEntity>, List<DistributionApprovalEntity>, ProfitPeriodEntity?> {
        val approverLabel = actor?.let { "${it.name} (${it.userRole.displayName})" } ?: "Super Admin"
        val ledgerEntries = listOf(
            buildPdLedgerEntry(
                runCode = run.runCode,
                periodCode = run.periodCode,
                transactionType = "NET_PROFIT_VERIFIED",
                amount = run.netDistributableProfit,
                date = run.date,
                actor = actor,
                description = "Verified distributable profit (${run.profitSource}) for ${run.title}",
                approvalStatus = ProfitDistributionConstants.STATUS_APPROVED,
                auditHistory = "Approved by $approverLabel",
                syncStatus = syncStatus
            ),
            buildPdLedgerEntry(
                runCode = run.runCode,
                periodCode = run.periodCode,
                transactionType = "SHAREHOLDER_POOL_60",
                amount = run.shareholderAllocation,
                date = run.date,
                actor = actor,
                description = "60% Shareholder Profit Pool for ${statements.size} shareholders (${run.runCode})",
                approvalStatus = ProfitDistributionConstants.STATUS_APPROVED,
                auditHistory = "Approved by $approverLabel",
                syncStatus = syncStatus
            ),
            buildPdLedgerEntry(
                runCode = run.runCode,
                periodCode = run.periodCode,
                transactionType = "GROUP_ALLOCATION_38",
                amount = run.groupAllocation,
                date = run.date,
                actor = actor,
                description = "38% Group Fund Reserve Allocation (${run.runCode})",
                approvalStatus = ProfitDistributionConstants.STATUS_APPROVED,
                auditHistory = "Approved by $approverLabel",
                syncStatus = syncStatus
            ),
            buildPdLedgerEntry(
                runCode = run.runCode,
                periodCode = run.periodCode,
                transactionType = "WELFARE_ALLOCATION_2",
                amount = run.welfareAllocation,
                date = run.date,
                actor = actor,
                description = "2% Human Welfare Fund Reserve Allocation (${run.runCode})",
                approvalStatus = ProfitDistributionConstants.STATUS_APPROVED,
                auditHistory = "Approved by $approverLabel",
                syncStatus = syncStatus
            )
        )
        val approvals = listOf(
            buildDistributionApproval(
                runCode = run.runCode,
                targetType = "DISTRIBUTION_RUN",
                targetCode = run.runCode,
                stage = ProfitDistributionConstants.STAGE_APPROVED,
                decision = "APPROVED",
                actor = actor,
                remarks = "${run.title} • Net ${run.netDistributableProfit}",
                syncStatus = syncStatus
            )
        )
        val updPeriod = if (run.periodCode.isNotBlank()) {
            pdDao.getPeriodByCode(run.periodCode)?.copy(
                status = "DISTRIBUTED",
                syncStatus = syncStatus,
                timestamp = System.currentTimeMillis()
            )
        } else {
            null
        }
        return Triple(ledgerEntries, approvals, updPeriod)
    }

    suspend fun advanceDistributionWorkflowManaged(
        runCode: String,
        targetStage: String,
        remarks: String = "",
        actor: MemberEntity?
    ): PdMutationOutcome = withContext(Dispatchers.IO + NonCancellable) {
        val pdDao = profitDistributionDao
            ?: return@withContext PdMutationOutcome(false, "Profit Distribution database unavailable.")
        val run = pdDao.getDistributionRunByCode(runCode)
            ?: return@withContext PdMutationOutcome(false, "Distribution run $runCode not found.")
        if (run.isApproved) {
            return@withContext PdMutationOutcome(false, "Approved distribution ${run.runCode} cannot be edited directly. Use authorized adjustments/reversals only.")
        }
        if (run.isRejected) {
            return@withContext PdMutationOutcome(false, "Rejected run ${run.runCode} cannot transition further.")
        }

        val cleanStage = targetStage.trim().uppercase()
        val actorLabel = actor?.let { "${it.name} (${it.userRole.displayName})" } ?: "Super Admin"
        val syncStatus = initialPdSyncStatus()

        when (cleanStage) {
            ProfitDistributionConstants.STAGE_FINANCIAL_VERIFIED -> {
                if (actor != null && actor.userRole !in listOf(UserRole.SUPER_ADMIN, UserRole.FINANCE_ADMIN)) {
                    return@withContext PdMutationOutcome(false, "Only Finance Admin or Super Admin can financially verify a distribution run.")
                }
                val updated = run.copy(
                    workflowStage = ProfitDistributionConstants.STAGE_FINANCIAL_VERIFIED,
                    approvalStatus = ProfitDistributionConstants.STATUS_PENDING,
                    verifiedBy = actorLabel,
                    syncStatus = syncStatus,
                    timestamp = System.currentTimeMillis()
                )
                val approval = buildDistributionApproval(
                    runCode = run.runCode,
                    targetType = "DISTRIBUTION_RUN",
                    targetCode = run.runCode,
                    stage = ProfitDistributionConstants.STAGE_FINANCIAL_VERIFIED,
                    decision = "VERIFIED",
                    actor = actor,
                    remarks = remarks.ifBlank { "Financial verification completed" },
                    syncStatus = syncStatus
                )
                pdDao.updateDistributionRunStatusAtomically(
                    run = updated,
                    approvals = listOf(approval)
                )
                val notice = insertPdNoticeLocal(
                    title = "Distribution Financially Verified (${run.runCode})",
                    message = "${run.title} verified by $actorLabel and ready for Super Admin approval.",
                    actor = actor
                )
                val auditLog = insertPdAuditLogLocal(
                    actor = actor,
                    action = "Financially Verified Distribution ${run.runCode}",
                    details = remarks.ifBlank { run.title }
                )
                val fsRes = syncPdRun(updated)
                if (fsRes?.isSuccess == true) {
                    syncPdApproval(approval)
                    syncPdNoticeRecord(notice)
                    runCatching { syncAuditLogRecord(auditLog) }
                }
                val httpOk = pushHttpState()
                if (fsRes?.isSuccess == true || httpOk) {
                    markPendingPdRecordsSynced()
                }
                PdMutationOutcome(
                    true,
                    "Run ${run.runCode} moved to Financial Verification.",
                    buildWriteOutcome(fsRes, httpOk),
                    "Distribution Verified (${run.runCode})" to "${run.title} verified & awaiting approval."
                )
            }

            ProfitDistributionConstants.STAGE_PENDING_APPROVAL -> {
                if (actor != null && actor.userRole !in listOf(UserRole.SUPER_ADMIN, UserRole.FINANCE_ADMIN)) {
                    return@withContext PdMutationOutcome(false, "Only Finance Admin or Super Admin can submit for Super Admin approval.")
                }
                val updated = run.copy(
                    workflowStage = ProfitDistributionConstants.STAGE_PENDING_APPROVAL,
                    approvalStatus = ProfitDistributionConstants.STATUS_PENDING,
                    verifiedBy = run.verifiedBy.ifBlank { actorLabel },
                    syncStatus = syncStatus,
                    timestamp = System.currentTimeMillis()
                )
                val approval = buildDistributionApproval(
                    runCode = run.runCode,
                    targetType = "DISTRIBUTION_RUN",
                    targetCode = run.runCode,
                    stage = ProfitDistributionConstants.STAGE_PENDING_APPROVAL,
                    decision = "SUBMITTED",
                    actor = actor,
                    remarks = remarks.ifBlank { "Submitted for Super Admin approval" },
                    syncStatus = syncStatus
                )
                pdDao.updateDistributionRunStatusAtomically(
                    run = updated,
                    approvals = listOf(approval)
                )
                val notice = insertPdNoticeLocal(
                    title = "Distribution Pending Super Admin Approval (${run.runCode})",
                    message = "${run.title} (${run.netDistributableProfit}) submitted for final approval.",
                    actor = actor
                )
                val auditLog = insertPdAuditLogLocal(
                    actor = actor,
                    action = "Submitted Distribution ${run.runCode} for Approval",
                    details = run.title
                )
                val fsRes = syncPdRun(updated)
                if (fsRes?.isSuccess == true) {
                    syncPdApproval(approval)
                    syncPdNoticeRecord(notice)
                    runCatching { syncAuditLogRecord(auditLog) }
                }
                val httpOk = pushHttpState()
                if (fsRes?.isSuccess == true || httpOk) {
                    markPendingPdRecordsSynced()
                }
                PdMutationOutcome(
                    true,
                    "Run ${run.runCode} submitted for Super Admin approval.",
                    buildWriteOutcome(fsRes, httpOk),
                    "Approval Requested (${run.runCode})" to "${run.title} awaits Super Admin approval."
                )
            }

            ProfitDistributionConstants.STAGE_APPROVED -> approveOrRejectDistributionRunManaged(runCode, approve = true, actor = actor)
            ProfitDistributionConstants.STAGE_REJECTED -> approveOrRejectDistributionRunManaged(runCode, approve = false, actor = actor)
            else -> PdMutationOutcome(false, "Unsupported workflow stage: $cleanStage")
        }
    }

    suspend fun approveOrRejectDistributionRunManaged(
        runCode: String,
        approve: Boolean,
        actor: MemberEntity?
    ): PdMutationOutcome = withContext(Dispatchers.IO + NonCancellable) {
        val pdDao = profitDistributionDao
            ?: return@withContext PdMutationOutcome(false, "Profit Distribution database unavailable.")
        if (actor != null && actor.userRole != UserRole.SUPER_ADMIN) {
            return@withContext PdMutationOutcome(false, "Only Super Admin can approve or reject profit distribution runs.")
        }
        val run = pdDao.getDistributionRunByCode(runCode)
            ?: return@withContext PdMutationOutcome(false, "Distribution run $runCode not found.")
        if (run.isApproved || run.isRejected) {
            return@withContext PdMutationOutcome(false, "Run $runCode is already ${run.approvalStatus}.")
        }
        val newStatus = if (approve) ProfitDistributionConstants.STATUS_APPROVED else ProfitDistributionConstants.STATUS_REJECTED
        val newStage = if (approve) ProfitDistributionConstants.STAGE_APPROVED else ProfitDistributionConstants.STAGE_REJECTED
        val approverLabel = actor?.let { "${it.name} (${it.userRole.displayName})" } ?: "Super Admin"
        val syncStatus = initialPdSyncStatus()
        val nowMillis = System.currentTimeMillis()

        val updatedRun = run.copy(
            approvalStatus = newStatus,
            workflowStage = newStage,
            approvedBy = approverLabel,
            syncStatus = syncStatus,
            timestamp = nowMillis
        )
        val updatedGroupEntries = pdDao.getAllGroupLedgerEntriesOnce()
            .filter { !it.isDeleted && it.runCode.equals(run.runCode, ignoreCase = true) && it.type.equals("ALLOCATION", ignoreCase = true) }
            .map { it.copy(approvalStatus = newStatus, approvedBy = approverLabel, syncStatus = syncStatus, timestamp = nowMillis) }
        val updatedWelfareEntries = pdDao.getAllWelfareLedgerEntriesOnce()
            .filter { !it.isDeleted && it.runCode.equals(run.runCode, ignoreCase = true) && it.type.equals("ALLOCATION", ignoreCase = true) }
            .map { it.copy(approvalStatus = newStatus, approvedBy = approverLabel, syncStatus = syncStatus, timestamp = nowMillis) }

        val ledgerEntries: List<ProfitLedgerEntryEntity>
        val approvals: List<DistributionApprovalEntity>
        val updatedPeriod: ProfitPeriodEntity?
        if (approve) {
            val statements = pdDao.getStatementsForRunOnce(run.runCode)
            val artifacts = buildApprovedRunAccountingArtifacts(
                pdDao = pdDao,
                run = updatedRun,
                statements = statements,
                actor = actor,
                syncStatus = syncStatus
            )
            ledgerEntries = artifacts.first
            approvals = artifacts.second
            updatedPeriod = artifacts.third
        } else {
            ledgerEntries = emptyList()
            approvals = listOf(
                buildDistributionApproval(
                    runCode = run.runCode,
                    targetType = "DISTRIBUTION_RUN",
                    targetCode = run.runCode,
                    stage = newStage,
                    decision = "REJECTED",
                    actor = actor,
                    remarks = "${run.title} rejected",
                    syncStatus = syncStatus
                )
            )
            updatedPeriod = null
        }

        // Atomic SQLite update BEFORE cloud sync
        pdDao.updateDistributionRunStatusAtomically(
            run = updatedRun,
            groupEntries = updatedGroupEntries,
            welfareEntries = updatedWelfareEntries,
            ledgerEntries = ledgerEntries,
            approvals = approvals,
            updatedPeriod = updatedPeriod
        )
        val persistedRun = pdDao.getDistributionRunByCode(run.runCode)
        if (persistedRun == null || persistedRun.approvalStatus != newStatus) {
            return@withContext PdMutationOutcome(false, "Failed to update run ${run.runCode} in local database.")
        }

        val notice = if (approve) {
            insertPdNoticeLocal(
                title = "Profit Distribution Authorized (${run.runCode})",
                message = "${run.title} approved by Super Admin. Shareholder statements, Group Fund (38%), and Welfare Fund (2%) are now active.",
                actor = actor
            )
        } else {
            null
        }
        val auditLog = insertPdAuditLogLocal(
            actor = actor,
            action = "${if (approve) "Approved" else "Rejected"} Profit Distribution Run ${run.runCode}",
            details = "${run.title} • Net: ${run.netDistributableProfit}"
        )

        val fsRes = syncPdRun(persistedRun)
        if (fsRes?.isSuccess == true) {
            updatedGroupEntries.forEach { syncPdGroupLedger(it) }
            updatedWelfareEntries.forEach { syncPdWelfareLedger(it) }
            ledgerEntries.forEach { syncPdLedgerEntry(it) }
            approvals.forEach { syncPdApproval(it) }
            updatedPeriod?.let { syncPdPeriod(it) }
            notice?.let { syncPdNoticeRecord(it) }
            runCatching { syncAuditLogRecord(auditLog) }
        }
        val httpOk = pushHttpState()
        if (fsRes?.isSuccess == true || httpOk) {
            markPendingPdRecordsSynced()
        }
        val notif = if (approve) {
            "Profit Distribution Approved (${run.runCode})" to "${run.title} authorized! New shareholder profit statement available."
        } else {
            "Distribution Rejected (${run.runCode})" to "${run.title} was rejected by Super Admin."
        }
        PdMutationOutcome(
            success = true,
            message = if (approve) "Run ${run.runCode} approved & ready for payouts!" else "Run ${run.runCode} rejected.",
            cloudOutcome = buildWriteOutcome(fsRes, httpOk),
            notificationEvent = notif
        )
    }

    suspend fun recordProfitPayment(
        runCode: String,
        memberId: String,
        amountPaid: Double,
        paymentMethod: String,
        receiptNumber: String,
        transactionId: String,
        notes: String,
        actor: MemberEntity?,
        approveImmediately: Boolean = (actor == null || actor.userRole == UserRole.SUPER_ADMIN)
    ): CloudWriteOutcome {
        val outcome = recordProfitPaymentManaged(
            runCode = runCode,
            memberId = memberId,
            amountPaid = amountPaid,
            paymentMethod = paymentMethod,
            receiptNumber = receiptNumber,
            transactionId = transactionId,
            notes = notes,
            actor = actor,
            approveImmediately = approveImmediately
        )
        return if (outcome.success) {
            outcome.cloudOutcome.copy(savedLocally = true)
        } else {
            CloudWriteOutcome(savedLocally = false, cloudSynced = false, cloudErrorMessage = outcome.message)
        }
    }

    suspend fun recordProfitPaymentManaged(
        runCode: String,
        memberId: String,
        amountPaid: Double,
        paymentMethod: String,
        receiptNumber: String,
        transactionId: String,
        notes: String,
        actor: MemberEntity?,
        approveImmediately: Boolean = (actor == null || actor.userRole == UserRole.SUPER_ADMIN)
    ): PdMutationOutcome = withContext(Dispatchers.IO + NonCancellable) {
        val pdDao = profitDistributionDao
            ?: return@withContext PdMutationOutcome(false, "Profit Distribution database unavailable.")
        if (actor != null && actor.userRole !in listOf(UserRole.SUPER_ADMIN, UserRole.FINANCE_ADMIN)) {
            return@withContext PdMutationOutcome(false, "Only Finance Admin or Super Admin can record profit payouts.")
        }
        if (amountPaid <= 0.0 || memberId.isBlank() || runCode.isBlank()) {
            return@withContext PdMutationOutcome(false, "Select a valid approved run, shareholder, and positive amount.")
        }

        val run = pdDao.getDistributionRunByCode(runCode)
            ?: return@withContext PdMutationOutcome(false, "Distribution run $runCode not found.")
        if (!run.isApproved) {
            return@withContext PdMutationOutcome(false, "Cannot pay profit: Run $runCode is ${run.approvalStatus} (requires Super Admin approval).")
        }

        val stmt = pdDao.getStatementForMember(runCode, memberId)
            ?: return@withContext PdMutationOutcome(false, "No shareholder profit statement found for $memberId in run $runCode.")

        val cleanAmount = round(amountPaid * 100.0) / 100.0
        val existingPayments = pdDao.getAllProfitPaymentsOnce().filter { !it.isDeleted }
        val pendingSameMember = existingPayments
            .filter {
                it.runCode.equals(runCode, ignoreCase = true) &&
                    it.memberId.equals(memberId, ignoreCase = true) &&
                    it.isPending &&
                    !it.isAdjustment
            }
            .sumOf { it.amountPaid }

        if (cleanAmount > stmt.remainingPayable + 0.001 || (cleanAmount + pendingSameMember) > stmt.remainingPayable + 0.001) {
            return@withContext PdMutationOutcome(
                false,
                "Overpayment prevented! Remaining payable for ${stmt.memberName} is ${stmt.remainingPayable} (pending approvals: $pendingSameMember)."
            )
        }

        val cleanReceipt = receiptNumber.trim()
        val cleanTxId = transactionId.trim()
        if (cleanReceipt.isNotBlank() && existingPayments.any {
                !it.approvalStatus.equals(ProfitDistributionConstants.STATUS_REJECTED, ignoreCase = true) &&
                    it.receiptNumber.equals(cleanReceipt, ignoreCase = true)
            }
        ) {
            return@withContext PdMutationOutcome(false, "Duplicate Receipt Number '$cleanReceipt' already exists.")
        }
        if (cleanTxId.isNotBlank() && existingPayments.any {
                !it.approvalStatus.equals(ProfitDistributionConstants.STATUS_REJECTED, ignoreCase = true) &&
                    it.transactionId.equals(cleanTxId, ignoreCase = true)
            }
        ) {
            return@withContext PdMutationOutcome(false, "Duplicate Transaction ID '$cleanTxId' already exists.")
        }

        val payId = RsgSyncConstants.nextUniqueRecordId()
        val paymentCode = "RSG-PDP-${payId.toString().takeLast(6)}"
        val postedKey = "PD_PAY_${paymentCode}"
        val dateStr = SecurityUtils.currentDateString()
        val member = dao.getMemberByMemberId(memberId)
        val memberName = member?.name ?: stmt.memberName
        val isApprovedNow = (actor == null) || (actor.userRole == UserRole.SUPER_ADMIN && approveImmediately)
        val approvalStatus = if (isApprovedNow) ProfitDistributionConstants.STATUS_APPROVED else ProfitDistributionConstants.STATUS_PENDING
        val actorLabel = actor?.let { "${it.name} (${it.userRole.displayName})" } ?: "Super Admin"
        val syncStatus = initialPdSyncStatus()

        val payment = ProfitPaymentEntity(
            id = payId,
            paymentCode = paymentCode,
            runCode = run.runCode,
            memberId = stmt.memberId,
            memberName = memberName,
            amountPaid = cleanAmount,
            paymentDate = dateStr,
            paymentMethod = paymentMethod.ifBlank { "Cash" },
            receiptNumber = cleanReceipt.ifBlank { "RCP-$paymentCode" },
            transactionId = cleanTxId.ifBlank { "TX-$paymentCode" },
            notes = notes.trim(),
            paidBy = actorLabel,
            approvalStatus = approvalStatus,
            approvedBy = if (isApprovedNow) actorLabel else "",
            postedTransactionKey = postedKey,
            syncStatus = syncStatus
        )

        val updatedStmt: ShareholderStatementEntity?
        val ledgerEntries = mutableListOf<ProfitLedgerEntryEntity>()
        val approvals = mutableListOf<DistributionApprovalEntity>()

        if (isApprovedNow) {
            updatedStmt = computeRecalculatedStatement(pdDao, stmt, extraApprovedPayment = payment)
                .copy(syncStatus = syncStatus)
            ledgerEntries.add(
                buildPdLedgerEntry(
                    runCode = run.runCode,
                    periodCode = run.periodCode,
                    memberId = stmt.memberId,
                    transactionType = "MEMBER_PAYMENT",
                    amount = cleanAmount,
                    date = dateStr,
                    actor = actor,
                    description = "Profit payout $paymentCode to $memberName via ${payment.paymentMethod} (${payment.receiptNumber})",
                    approvalStatus = ProfitDistributionConstants.STATUS_APPROVED,
                    auditHistory = "Disbursed by $actorLabel",
                    syncStatus = syncStatus
                )
            )
            approvals.add(
                buildDistributionApproval(
                    runCode = run.runCode,
                    targetType = "PROFIT_PAYMENT",
                    targetCode = paymentCode,
                    stage = ProfitDistributionConstants.STAGE_APPROVED,
                    decision = "APPROVED",
                    actor = actor,
                    remarks = "$cleanAmount to $memberName",
                    syncStatus = syncStatus
                )
            )
        } else {
            updatedStmt = null
            approvals.add(
                buildDistributionApproval(
                    runCode = run.runCode,
                    targetType = "PROFIT_PAYMENT",
                    targetCode = paymentCode,
                    stage = ProfitDistributionConstants.STAGE_PENDING_APPROVAL,
                    decision = "SUBMITTED",
                    actor = actor,
                    remarks = "$cleanAmount to $memberName",
                    syncStatus = syncStatus
                )
            )
        }

        pdDao.recordProfitPaymentAtomically(
            payment = payment,
            updatedStatement = updatedStmt,
            ledgerEntries = ledgerEntries,
            approvals = approvals
        )
        val persistedPayment = pdDao.getProfitPaymentByCode(paymentCode)
            ?: return@withContext PdMutationOutcome(false, "Failed to persist payment $paymentCode locally.")

        val cashEntry = if (isApprovedNow) {
            insertIdempotentPdCashEntryLocal(
                type = "CASH_OUT",
                amount = cleanAmount,
                date = dateStr,
                uniqueTag = postedKey,
                description = "Profit Payout to $memberName (${stmt.memberId}) • Receipt ${payment.receiptNumber} (${run.runCode})",
                addedBy = actorLabel
            )
        } else {
            null
        }
        val notice = if (isApprovedNow) {
            insertPdNoticeLocal(
                title = "Profit Payout Disbursed (${payment.paymentCode})",
                message = "$memberName (${stmt.memberId}) was paid $cleanAmount via ${payment.paymentMethod} for ${run.runCode}.",
                actor = actor
            )
        } else {
            null
        }
        val auditLog = insertPdAuditLogLocal(
            actor = actor,
            action = "Recorded Profit Payment $paymentCode ($approvalStatus)",
            details = "Run ${run.runCode} • $cleanAmount to $memberName via ${payment.paymentMethod} • Ref ${payment.transactionId}"
        )

        val fsRes = syncPdPayment(persistedPayment)
        if (fsRes?.isSuccess == true) {
            updatedStmt?.let { syncPdStatement(it) }
            cashEntry?.let { syncCashEntryRecord(it) }
            ledgerEntries.forEach { syncPdLedgerEntry(it) }
            approvals.forEach { syncPdApproval(it) }
            notice?.let { syncPdNoticeRecord(it) }
            runCatching { syncAuditLogRecord(auditLog) }
        }
        val httpOk = pushHttpState()
        if (fsRes?.isSuccess == true || httpOk) {
            markPendingPdRecordsSynced()
        }
        val cloudOutcome = buildWriteOutcome(fsRes, httpOk)
        val msg = if (isApprovedNow) {
            "Profit payout ${payment.paymentCode} approved & deducted from Cash Balance!"
        } else {
            "Profit payout ${payment.paymentCode} submitted as PENDING Super Admin approval."
        }
        val notif = if (isApprovedNow) {
            "Shareholder Payout Recorded (${payment.paymentCode})" to "$memberName paid $cleanAmount via ${payment.paymentMethod}."
        } else {
            "Payout Awaiting Approval (${payment.paymentCode})" to "$memberName payout of $cleanAmount submitted."
        }
        PdMutationOutcome(true, msg, cloudOutcome, notif)
    }

    suspend fun approveOrRejectProfitPaymentManaged(
        paymentCode: String,
        approve: Boolean,
        actor: MemberEntity?
    ): PdMutationOutcome = withContext(Dispatchers.IO + NonCancellable) {
        val pdDao = profitDistributionDao
            ?: return@withContext PdMutationOutcome(false, "Profit Distribution database unavailable.")
        if (actor != null && actor.userRole != UserRole.SUPER_ADMIN) {
            return@withContext PdMutationOutcome(false, "Only Super Admin can approve or reject profit payouts.")
        }
        val payment = pdDao.getProfitPaymentByCode(paymentCode)
            ?: return@withContext PdMutationOutcome(false, "Payment $paymentCode not found.")
        if (!payment.isPending) {
            return@withContext PdMutationOutcome(false, "Payment $paymentCode is already ${payment.approvalStatus}.")
        }
        val approverLabel = actor?.let { "${it.name} (${it.userRole.displayName})" } ?: "Super Admin"
        val syncStatus = initialPdSyncStatus()
        if (!approve) {
            val rejected = payment.copy(
                approvalStatus = ProfitDistributionConstants.STATUS_REJECTED,
                approvedBy = approverLabel,
                syncStatus = syncStatus,
                timestamp = System.currentTimeMillis()
            )
            val approval = buildDistributionApproval(
                runCode = payment.runCode,
                targetType = "PROFIT_PAYMENT",
                targetCode = payment.paymentCode,
                stage = ProfitDistributionConstants.STAGE_REJECTED,
                decision = "REJECTED",
                actor = actor,
                remarks = "${payment.memberName} • ${payment.amountPaid}",
                syncStatus = syncStatus
            )
            pdDao.recordProfitPaymentAtomically(
                payment = rejected,
                updatedStatement = null,
                ledgerEntries = emptyList(),
                approvals = listOf(approval)
            )
            val auditLog = insertPdAuditLogLocal(
                actor = actor,
                action = "Rejected Profit Payment ${payment.paymentCode}",
                details = "${payment.memberName} • ${payment.amountPaid}"
            )
            val fsRes = syncPdPayment(rejected)
            if (fsRes?.isSuccess == true) {
                syncPdApproval(approval)
                runCatching { syncAuditLogRecord(auditLog) }
            }
            val httpOk = pushHttpState()
            if (fsRes?.isSuccess == true || httpOk) {
                markPendingPdRecordsSynced()
            }
            return@withContext PdMutationOutcome(true, "Payment ${payment.paymentCode} rejected.", buildWriteOutcome(fsRes, httpOk))
        }

        val stmt = pdDao.getStatementForMember(payment.runCode, payment.memberId)
            ?: return@withContext PdMutationOutcome(false, "Shareholder statement not found for ${payment.memberId}.")
        if (payment.amountPaid > stmt.remainingPayable + 0.001) {
            return@withContext PdMutationOutcome(false, "Cannot approve: amount (${payment.amountPaid}) exceeds remaining payable (${stmt.remainingPayable}).")
        }

        val postedKey = payment.postedTransactionKey.ifBlank { "PD_PAY_${payment.paymentCode}" }
        val approved = payment.copy(
            approvalStatus = ProfitDistributionConstants.STATUS_APPROVED,
            approvedBy = approverLabel,
            postedTransactionKey = postedKey,
            syncStatus = syncStatus,
            timestamp = System.currentTimeMillis()
        )
        val updatedStmt = computeRecalculatedStatement(pdDao, stmt, extraApprovedPayment = approved)
            .copy(syncStatus = syncStatus)
        val ledgerEntry = buildPdLedgerEntry(
            runCode = approved.runCode,
            memberId = approved.memberId,
            transactionType = "MEMBER_PAYMENT",
            amount = approved.amountPaid,
            date = approved.paymentDate,
            actor = actor,
            description = "Approved payout ${approved.paymentCode} to ${approved.memberName} (${approved.receiptNumber})",
            approvalStatus = ProfitDistributionConstants.STATUS_APPROVED,
            auditHistory = "Approved by $approverLabel",
            syncStatus = syncStatus
        )
        val approval = buildDistributionApproval(
            runCode = approved.runCode,
            targetType = "PROFIT_PAYMENT",
            targetCode = approved.paymentCode,
            stage = ProfitDistributionConstants.STAGE_APPROVED,
            decision = "APPROVED",
            actor = actor,
            remarks = "${approved.memberName} • ${approved.amountPaid}",
            syncStatus = syncStatus
        )
        pdDao.recordProfitPaymentAtomically(
            payment = approved,
            updatedStatement = updatedStmt,
            ledgerEntries = listOf(ledgerEntry),
            approvals = listOf(approval)
        )
        val cashEntry = insertIdempotentPdCashEntryLocal(
            type = "CASH_OUT",
            amount = approved.amountPaid,
            date = approved.paymentDate,
            uniqueTag = postedKey,
            description = "Profit Payout to ${approved.memberName} (${approved.memberId}) • Receipt ${approved.receiptNumber} (${approved.runCode})",
            addedBy = approverLabel
        )
        val notice = insertPdNoticeLocal(
            title = "Profit Payout Approved (${approved.paymentCode})",
            message = "${approved.memberName} payout of ${approved.amountPaid} approved & posted.",
            actor = actor
        )
        val auditLog = insertPdAuditLogLocal(
            actor = actor,
            action = "Approved Profit Payment ${approved.paymentCode}",
            details = "Paid ${approved.amountPaid} to ${approved.memberName} • Cash Balance deducted"
        )

        val fsRes = syncPdPayment(approved)
        if (fsRes?.isSuccess == true) {
            syncPdStatement(updatedStmt)
            cashEntry?.let { syncCashEntryRecord(it) }
            syncPdLedgerEntry(ledgerEntry)
            syncPdApproval(approval)
            syncPdNoticeRecord(notice)
            runCatching { syncAuditLogRecord(auditLog) }
        }
        val httpOk = pushHttpState()
        if (fsRes?.isSuccess == true || httpOk) {
            markPendingPdRecordsSynced()
        }
        PdMutationOutcome(
            true,
            "Payment ${approved.paymentCode} approved & deducted from Cash Balance!",
            buildWriteOutcome(fsRes, httpOk),
            "Profit Payout Approved (${approved.paymentCode})" to "${approved.memberName} payout of ${approved.amountPaid} approved."
        )
    }

    suspend fun adjustShareholderStatementManaged(
        runCode: String,
        memberId: String,
        adjustmentDelta: Double,
        reason: String,
        actor: MemberEntity?
    ): PdMutationOutcome = withContext(Dispatchers.IO + NonCancellable) {
        val pdDao = profitDistributionDao
            ?: return@withContext PdMutationOutcome(false, "Profit Distribution database unavailable.")
        if (actor != null && actor.userRole != UserRole.SUPER_ADMIN) {
            return@withContext PdMutationOutcome(false, "Only Super Admin can authorize financial adjustments.")
        }
        val cleanReason = reason.trim()
        if (cleanReason.isBlank()) {
            return@withContext PdMutationOutcome(false, "An authorization reason is required for financial adjustments.")
        }
        val stmt = pdDao.getStatementForMember(runCode, memberId)
            ?: return@withContext PdMutationOutcome(false, "Statement not found for $memberId in $runCode.")
        val newAdj = round((stmt.adjustmentAmount + adjustmentDelta) * 100.0) / 100.0
        if ((stmt.profitEntitlement + newAdj) < stmt.totalPaid - 0.001) {
            return@withContext PdMutationOutcome(false, "Adjustment cannot reduce net entitlement below already paid amount (${stmt.totalPaid}).")
        }
        val syncStatus = initialPdSyncStatus()
        val adjustedStmt = stmt.copy(
            adjustmentAmount = newAdj,
            adjustmentReason = cleanReason,
            syncStatus = syncStatus,
            timestamp = System.currentTimeMillis()
        )
        val refreshed = computeRecalculatedStatement(pdDao, adjustedStmt).copy(syncStatus = syncStatus)
        val approverLabel = actor?.let { "${it.name} (${it.userRole.displayName})" } ?: "Super Admin"
        val updRun = pdDao.getDistributionRunByCode(runCode)?.let { run ->
            run.copy(
                adjustmentNote = "${run.adjustmentNote.takeIf { it.isNotBlank() }?.let { "$it | " } ?: ""}[${memberId}: $adjustmentDelta ($cleanReason)]",
                adjustedBy = approverLabel,
                syncStatus = syncStatus,
                timestamp = System.currentTimeMillis()
            )
        }
        val ledgerEntry = buildPdLedgerEntry(
            runCode = runCode,
            memberId = memberId,
            transactionType = "ADJUSTMENT",
            amount = adjustmentDelta,
            actor = actor,
            description = "Authorized shareholder adjustment for ${refreshed.memberName}: $cleanReason",
            approvalStatus = ProfitDistributionConstants.STATUS_APPROVED,
            auditHistory = "Adjusted by $approverLabel",
            syncStatus = syncStatus
        )
        val approval = buildDistributionApproval(
            runCode = runCode,
            targetType = "DISTRIBUTION_RUN",
            targetCode = "$runCode/$memberId",
            stage = ProfitDistributionConstants.STAGE_APPROVED,
            decision = "ADJUSTED",
            actor = actor,
            remarks = "Delta $adjustmentDelta • $cleanReason",
            syncStatus = syncStatus
        )

        pdDao.updateShareholderStatement(refreshed)
        updRun?.let { pdDao.updateDistributionRun(it) }
        pdDao.insertProfitLedgerEntry(ledgerEntry)
        pdDao.insertDistributionApproval(approval)
        val auditLog = insertPdAuditLogLocal(
            actor = actor,
            action = "Authorized Shareholder Profit Adjustment ($runCode / $memberId)",
            details = "Delta: $adjustmentDelta • Reason: $cleanReason • New Entitlement: ${refreshed.effectiveEntitlement}"
        )

        val fsRes = syncPdStatement(refreshed)
        if (fsRes?.isSuccess == true) {
            updRun?.let { syncPdRun(it) }
            syncPdLedgerEntry(ledgerEntry)
            syncPdApproval(approval)
            runCatching { syncAuditLogRecord(auditLog) }
        }
        val httpOk = pushHttpState()
        if (fsRes?.isSuccess == true || httpOk) {
            markPendingPdRecordsSynced()
        }
        PdMutationOutcome(true, "Adjustment applied for ${refreshed.memberName} (Audit preserved).", buildWriteOutcome(fsRes, httpOk))
    }

    suspend fun reverseProfitPaymentManaged(
        paymentCode: String,
        reason: String,
        actor: MemberEntity?
    ): PdMutationOutcome = withContext(Dispatchers.IO + NonCancellable) {
        val pdDao = profitDistributionDao
            ?: return@withContext PdMutationOutcome(false, "Profit Distribution database unavailable.")
        if (actor != null && actor.userRole != UserRole.SUPER_ADMIN) {
            return@withContext PdMutationOutcome(false, "Only Super Admin can reverse approved profit payments.")
        }
        val cleanReason = reason.trim()
        if (cleanReason.isBlank()) {
            return@withContext PdMutationOutcome(false, "A reason is required to record a reversal adjustment.")
        }
        val orig = pdDao.getProfitPaymentByCode(paymentCode)
            ?: return@withContext PdMutationOutcome(false, "Payment $paymentCode not found.")
        if (!orig.isApproved || orig.isAdjustment || orig.amountPaid <= 0.0) {
            return@withContext PdMutationOutcome(false, "Only positive approved payments can be reversed.")
        }
        val adjTag = "REV_${orig.paymentCode}"
        val alreadyReversed = pdDao.getAllProfitPaymentsOnce().any {
            !it.isDeleted && it.isAdjustment && it.notes.contains(adjTag)
        }
        if (alreadyReversed) {
            return@withContext PdMutationOutcome(false, "Payment ${orig.paymentCode} has already been reversed.")
        }

        val adjId = RsgSyncConstants.nextUniqueRecordId()
        val adjCode = "RSG-PDA-${adjId.toString().takeLast(6)}"
        val approverLabel = actor?.let { "${it.name} (${it.userRole.displayName})" } ?: "Super Admin"
        val syncStatus = initialPdSyncStatus()
        val reversal = ProfitPaymentEntity(
            id = adjId,
            paymentCode = adjCode,
            runCode = orig.runCode,
            memberId = orig.memberId,
            memberName = orig.memberName,
            amountPaid = -orig.amountPaid,
            paymentDate = SecurityUtils.currentDateString(),
            paymentMethod = orig.paymentMethod,
            receiptNumber = "ADJ-${orig.receiptNumber}",
            transactionId = "REV-${orig.transactionId}",
            notes = "Reversal of ${orig.paymentCode} [$adjTag]: $cleanReason",
            paidBy = approverLabel,
            approvalStatus = ProfitDistributionConstants.STATUS_APPROVED,
            approvedBy = approverLabel,
            isAdjustment = true,
            adjustmentReason = cleanReason,
            postedTransactionKey = "PD_ADJ_${adjCode}",
            syncStatus = syncStatus
        )
        val updatedStmt = pdDao.getStatementForMember(orig.runCode, orig.memberId)?.let { stmt ->
            computeRecalculatedStatement(pdDao, stmt, extraApprovedPayment = reversal)
                .copy(syncStatus = syncStatus)
        }
        val ledgerEntry = buildPdLedgerEntry(
            runCode = orig.runCode,
            memberId = orig.memberId,
            transactionType = "REVERSAL",
            amount = orig.amountPaid,
            actor = actor,
            description = "Reversal of payout ${orig.paymentCode} via $adjCode: $cleanReason",
            approvalStatus = ProfitDistributionConstants.STATUS_APPROVED,
            auditHistory = "Reversed by $approverLabel",
            syncStatus = syncStatus
        )
        val approval = buildDistributionApproval(
            runCode = orig.runCode,
            targetType = "PROFIT_PAYMENT",
            targetCode = orig.paymentCode,
            stage = ProfitDistributionConstants.STAGE_APPROVED,
            decision = "REVERSED",
            actor = actor,
            remarks = "$adjCode • $cleanReason",
            syncStatus = syncStatus
        )

        pdDao.recordProfitPaymentAtomically(
            payment = reversal,
            updatedStatement = updatedStmt,
            ledgerEntries = listOf(ledgerEntry),
            approvals = listOf(approval)
        )
        val cashEntry = insertIdempotentPdCashEntryLocal(
            type = "CASH_IN",
            amount = orig.amountPaid,
            date = SecurityUtils.currentDateString(),
            uniqueTag = reversal.postedTransactionKey,
            description = "Profit Payment Reversal (${orig.paymentCode} -> $adjCode): $cleanReason",
            addedBy = approverLabel
        )
        val auditLog = insertPdAuditLogLocal(
            actor = actor,
            action = "Reversed Profit Payment ${orig.paymentCode} via $adjCode",
            details = "Amount restored: ${orig.amountPaid} • Reason: $cleanReason"
        )

        val fsRes = syncPdPayment(reversal)
        if (fsRes?.isSuccess == true) {
            updatedStmt?.let { syncPdStatement(it) }
            cashEntry?.let { syncCashEntryRecord(it) }
            syncPdLedgerEntry(ledgerEntry)
            syncPdApproval(approval)
            runCatching { syncAuditLogRecord(auditLog) }
        }
        val httpOk = pushHttpState()
        if (fsRes?.isSuccess == true || httpOk) {
            markPendingPdRecordsSynced()
        }
        PdMutationOutcome(true, "Reversal adjustment $adjCode recorded & Cash Balance restored.", buildWriteOutcome(fsRes, httpOk))
    }

    suspend fun addGroupLedgerSpend(
        amount: Double,
        description: String,
        actor: MemberEntity?,
        runCode: String = ""
    ): CloudWriteOutcome {
        val res = addGroupLedgerSpendManaged(amount, description, actor, runCode)
        return if (res.success) res.cloudOutcome.copy(savedLocally = true)
        else CloudWriteOutcome(savedLocally = false, cloudSynced = false, cloudErrorMessage = res.message)
    }

    suspend fun addGroupLedgerSpendManaged(
        amount: Double,
        description: String,
        actor: MemberEntity?,
        runCode: String = ""
    ): PdMutationOutcome = addGroupLedgerTransactionManaged(
        transactionType = "SPEND",
        category = ProfitDistributionConstants.GROUP_CAT_EXPENSE,
        amount = amount,
        description = description,
        recipientOrTarget = "",
        documentRef = "",
        actor = actor,
        runCode = runCode
    )

    suspend fun addGroupLedgerTransactionManaged(
        transactionType: String, // "SPEND" or "ADDITION"
        category: String,        // BUSINESS_INVESTMENT, BUSINESS_EXPENSE, FUND_TRANSFER, ADJUSTMENT
        amount: Double,
        description: String,
        recipientOrTarget: String = "",
        documentRef: String = "",
        actor: MemberEntity?,
        runCode: String = ""
    ): PdMutationOutcome = withContext(Dispatchers.IO + NonCancellable) {
        val pdDao = profitDistributionDao
            ?: return@withContext PdMutationOutcome(false, "Profit Distribution database unavailable.")
        if (actor != null && actor.userRole !in listOf(UserRole.SUPER_ADMIN, UserRole.FINANCE_ADMIN)) {
            return@withContext PdMutationOutcome(false, "Only Finance Admin or Super Admin can record Group Fund transactions.")
        }
        val cleanDesc = description.trim()
        val cleanAmount = round(amount * 100.0) / 100.0
        val cleanType = if (transactionType.trim().uppercase() in setOf("ADDITION", "ALLOCATION")) "ADDITION" else "SPEND"
        val cleanCat = category.trim().uppercase().ifBlank {
            if (cleanType == "ADDITION") ProfitDistributionConstants.GROUP_CAT_ADJUSTMENT else ProfitDistributionConstants.GROUP_CAT_EXPENSE
        }
        if (cleanAmount <= 0.0 || cleanDesc.isBlank()) {
            return@withContext PdMutationOutcome(false, "Enter a valid amount (> 0) and transaction description.")
        }
        val activeGroup = pdDao.getAllGroupLedgerEntriesOnce().filter {
            !it.isDeleted && it.approvalStatus.equals(ProfitDistributionConstants.STATUS_APPROVED, ignoreCase = true)
        }
        val credits = activeGroup.filter {
            it.type.equals("ALLOCATION", ignoreCase = true) || it.type.equals("ADDITION", ignoreCase = true)
        }.sumOf { it.amount }
        val spends = activeGroup.filter { it.type.equals("SPEND", ignoreCase = true) }.sumOf { it.amount }
        val availableBalance = credits - spends
        if (cleanType == "SPEND" && cleanAmount > availableBalance + 0.001) {
            return@withContext PdMutationOutcome(false, "Insufficient Group Fund (38%) balance: Available $availableBalance.")
        }

        val id = RsgSyncConstants.nextUniqueRecordId()
        val txCode = "RSG-PDG-${id.toString().takeLast(6)}"
        val dateStr = SecurityUtils.currentDateString()
        val isApprovedNow = (actor == null) || (actor.userRole == UserRole.SUPER_ADMIN)
        val status = if (isApprovedNow) ProfitDistributionConstants.STATUS_APPROVED else ProfitDistributionConstants.STATUS_PENDING
        val actorLabel = actor?.let { "${it.name} (${it.userRole.displayName})" } ?: "Super Admin"
        val syncStatus = initialPdSyncStatus()

        val entry = GroupLedgerEntity(
            id = id,
            txCode = txCode,
            runCode = runCode,
            type = cleanType,
            category = cleanCat,
            amount = cleanAmount,
            date = dateStr,
            description = cleanDesc,
            recipientOrTarget = recipientOrTarget.trim(),
            documentRef = documentRef.trim(),
            addedBy = actorLabel,
            approvalStatus = status,
            approvedBy = if (isApprovedNow) actorLabel else "",
            isAdjustment = cleanCat == ProfitDistributionConstants.GROUP_CAT_ADJUSTMENT,
            adjustmentReason = if (cleanCat == ProfitDistributionConstants.GROUP_CAT_ADJUSTMENT) cleanDesc else "",
            syncStatus = syncStatus
        )
        val ledgerEntry = if (isApprovedNow) {
            buildPdLedgerEntry(
                runCode = runCode,
                transactionType = if (cleanType == "SPEND") "GROUP_EXPENSE" else "ADJUSTMENT",
                amount = cleanAmount,
                date = dateStr,
                actor = actor,
                description = "Group Fund ($cleanCat) ${if (cleanType == "SPEND") "expenditure" else "adjustment"}: $cleanDesc",
                approvalStatus = status,
                auditHistory = "Approved by $actorLabel",
                syncStatus = syncStatus
            )
        } else {
            null
        }
        val approval = buildDistributionApproval(
            runCode = runCode,
            targetType = "GROUP_LEDGER",
            targetCode = txCode,
            stage = if (isApprovedNow) ProfitDistributionConstants.STAGE_APPROVED else ProfitDistributionConstants.STAGE_PENDING_APPROVAL,
            decision = if (isApprovedNow) "APPROVED" else "SUBMITTED",
            actor = actor,
            remarks = "$cleanCat • $cleanAmount • $cleanDesc",
            syncStatus = syncStatus
        )

        pdDao.insertGroupLedgerEntry(entry)
        ledgerEntry?.let { pdDao.insertProfitLedgerEntry(it) }
        pdDao.insertDistributionApproval(approval)
        val cashEntry = if (isApprovedNow && cleanType == "SPEND") {
            insertIdempotentPdCashEntryLocal(
                type = "CASH_OUT",
                amount = cleanAmount,
                date = dateStr,
                uniqueTag = "PD_GRP_${txCode}",
                description = "Group Fund ($cleanCat): $cleanDesc",
                addedBy = actorLabel
            )
        } else {
            null
        }
        val notice = if (isApprovedNow) {
            insertPdNoticeLocal(
                title = "Group Fund Transaction ($txCode)",
                message = "$cleanCat of $cleanAmount recorded by $actorLabel: $cleanDesc",
                actor = actor
            )
        } else {
            null
        }
        val auditLog = insertPdAuditLogLocal(
            actor = actor,
            action = "Group Fund $cleanCat $txCode ($status)",
            details = "Amount $cleanAmount: $cleanDesc"
        )

        val fsRes = syncPdGroupLedger(entry)
        if (fsRes?.isSuccess == true) {
            cashEntry?.let { syncCashEntryRecord(it) }
            ledgerEntry?.let { syncPdLedgerEntry(it) }
            syncPdApproval(approval)
            notice?.let { syncPdNoticeRecord(it) }
            runCatching { syncAuditLogRecord(auditLog) }
        }
        val httpOk = pushHttpState()
        if (fsRes?.isSuccess == true || httpOk) {
            markPendingPdRecordsSynced()
        }
        val msg = if (isApprovedNow) "Group Fund transaction $txCode approved & recorded." else "Group Fund transaction $txCode submitted for Super Admin approval."
        val notif = "Group Fund $cleanCat ($txCode)" to "$cleanAmount ($status): $cleanDesc"
        PdMutationOutcome(true, msg, buildWriteOutcome(fsRes, httpOk), notif)
    }

    suspend fun addWelfareLedgerSpend(
        amount: Double,
        description: String,
        actor: MemberEntity?,
        runCode: String = ""
    ): CloudWriteOutcome {
        val res = addWelfareLedgerSpendManaged(amount, description, actor, runCode)
        return if (res.success) res.cloudOutcome.copy(savedLocally = true)
        else CloudWriteOutcome(savedLocally = false, cloudSynced = false, cloudErrorMessage = res.message)
    }

    suspend fun addWelfareLedgerSpendManaged(
        amount: Double,
        description: String,
        actor: MemberEntity?,
        runCode: String = ""
    ): PdMutationOutcome = addWelfareLedgerTransactionManaged(
        transactionType = "SPEND",
        category = ProfitDistributionConstants.WELFARE_CAT_HUMANITARIAN,
        amount = amount,
        description = description,
        recipientName = "",
        documentRef = "",
        actor = actor,
        runCode = runCode
    )

    suspend fun addWelfareLedgerTransactionManaged(
        transactionType: String, // "SPEND" or "ADDITION"
        category: String,        // DONATION, HUMANITARIAN, MEDICAL, EMERGENCY, OTHER_WELFARE, ADJUSTMENT
        amount: Double,
        description: String,
        recipientName: String = "",
        documentRef: String = "",
        actor: MemberEntity?,
        runCode: String = ""
    ): PdMutationOutcome = withContext(Dispatchers.IO + NonCancellable) {
        val pdDao = profitDistributionDao
            ?: return@withContext PdMutationOutcome(false, "Profit Distribution database unavailable.")
        if (actor != null && actor.userRole !in listOf(UserRole.SUPER_ADMIN, UserRole.FINANCE_ADMIN)) {
            return@withContext PdMutationOutcome(false, "Only Finance Admin or Super Admin can record Human Welfare Fund transactions.")
        }
        val cleanDesc = description.trim()
        val cleanAmount = round(amount * 100.0) / 100.0
        val cleanType = if (transactionType.trim().uppercase() in setOf("ADDITION", "ALLOCATION")) "ADDITION" else "SPEND"
        val cleanCat = category.trim().uppercase().ifBlank {
            if (cleanType == "ADDITION") ProfitDistributionConstants.WELFARE_CAT_ADJUSTMENT else ProfitDistributionConstants.WELFARE_CAT_HUMANITARIAN
        }
        if (cleanAmount <= 0.0 || cleanDesc.isBlank()) {
            return@withContext PdMutationOutcome(false, "Enter a valid amount (> 0) and welfare activity description.")
        }
        val activeWelfare = pdDao.getAllWelfareLedgerEntriesOnce().filter {
            !it.isDeleted && it.approvalStatus.equals(ProfitDistributionConstants.STATUS_APPROVED, ignoreCase = true)
        }
        val credits = activeWelfare.filter {
            it.type.equals("ALLOCATION", ignoreCase = true) || it.type.equals("ADDITION", ignoreCase = true)
        }.sumOf { it.amount }
        val spends = activeWelfare.filter { it.type.equals("SPEND", ignoreCase = true) }.sumOf { it.amount }
        val availableBalance = credits - spends
        if (cleanType == "SPEND" && cleanAmount > availableBalance + 0.001) {
            return@withContext PdMutationOutcome(false, "Insufficient Human Welfare Fund (2%) balance: Available $availableBalance.")
        }

        val id = RsgSyncConstants.nextUniqueRecordId()
        val txCode = "RSG-PDW-${id.toString().takeLast(6)}"
        val dateStr = SecurityUtils.currentDateString()
        val isApprovedNow = (actor == null) || (actor.userRole == UserRole.SUPER_ADMIN)
        val status = if (isApprovedNow) ProfitDistributionConstants.STATUS_APPROVED else ProfitDistributionConstants.STATUS_PENDING
        val actorLabel = actor?.let { "${it.name} (${it.userRole.displayName})" } ?: "Super Admin"
        val syncStatus = initialPdSyncStatus()

        val entry = WelfareLedgerEntity(
            id = id,
            txCode = txCode,
            runCode = runCode,
            type = cleanType,
            category = cleanCat,
            amount = cleanAmount,
            date = dateStr,
            description = cleanDesc,
            recipientName = recipientName.trim(),
            documentRef = documentRef.trim(),
            addedBy = actorLabel,
            approvalStatus = status,
            approvedBy = if (isApprovedNow) actorLabel else "",
            isAdjustment = cleanCat == ProfitDistributionConstants.WELFARE_CAT_ADJUSTMENT,
            adjustmentReason = if (cleanCat == ProfitDistributionConstants.WELFARE_CAT_ADJUSTMENT) cleanDesc else "",
            syncStatus = syncStatus
        )
        val ledgerEntry = if (isApprovedNow) {
            buildPdLedgerEntry(
                runCode = runCode,
                transactionType = if (cleanType == "SPEND") "WELFARE_EXPENSE" else "ADJUSTMENT",
                amount = cleanAmount,
                date = dateStr,
                actor = actor,
                description = "Human Welfare ($cleanCat) ${if (cleanType == "SPEND") "assistance" else "adjustment"}: $cleanDesc",
                approvalStatus = status,
                auditHistory = "Approved by $actorLabel",
                syncStatus = syncStatus
            )
        } else {
            null
        }
        val approval = buildDistributionApproval(
            runCode = runCode,
            targetType = "WELFARE_LEDGER",
            targetCode = txCode,
            stage = if (isApprovedNow) ProfitDistributionConstants.STAGE_APPROVED else ProfitDistributionConstants.STAGE_PENDING_APPROVAL,
            decision = if (isApprovedNow) "APPROVED" else "SUBMITTED",
            actor = actor,
            remarks = "$cleanCat • $cleanAmount • $cleanDesc",
            syncStatus = syncStatus
        )

        pdDao.insertWelfareLedgerEntry(entry)
        ledgerEntry?.let { pdDao.insertProfitLedgerEntry(it) }
        pdDao.insertDistributionApproval(approval)
        val cashEntry = if (isApprovedNow && cleanType == "SPEND") {
            insertIdempotentPdCashEntryLocal(
                type = "CASH_OUT",
                amount = cleanAmount,
                date = dateStr,
                uniqueTag = "PD_WLF_${txCode}",
                description = "Human Welfare ($cleanCat): $cleanDesc",
                addedBy = actorLabel
            )
        } else {
            null
        }
        val notice = if (isApprovedNow) {
            insertPdNoticeLocal(
                title = "Human Welfare Fund Activity ($txCode)",
                message = "$cleanCat of $cleanAmount recorded${recipientName.trim().takeIf { it.isNotBlank() }?.let { " for $it" } ?: ""}: $cleanDesc",
                actor = actor
            )
        } else {
            null
        }
        val auditLog = insertPdAuditLogLocal(
            actor = actor,
            action = "Human Welfare Fund $cleanCat $txCode ($status)",
            details = "Amount $cleanAmount: $cleanDesc"
        )

        val fsRes = syncPdWelfareLedger(entry)
        if (fsRes?.isSuccess == true) {
            cashEntry?.let { syncCashEntryRecord(it) }
            ledgerEntry?.let { syncPdLedgerEntry(it) }
            syncPdApproval(approval)
            notice?.let { syncPdNoticeRecord(it) }
            runCatching { syncAuditLogRecord(auditLog) }
        }
        val httpOk = pushHttpState()
        if (fsRes?.isSuccess == true || httpOk) {
            markPendingPdRecordsSynced()
        }
        val msg = if (isApprovedNow) "Human Welfare Fund entry $txCode approved & recorded." else "Human Welfare Fund entry $txCode submitted for Super Admin approval."
        val notif = "Human Welfare $cleanCat ($txCode)" to "$cleanAmount ($status): $cleanDesc"
        PdMutationOutcome(true, msg, buildWriteOutcome(fsRes, httpOk), notif)
    }

    suspend fun approveOrRejectLedgerSpendManaged(
        isGroupLedger: Boolean,
        txCode: String,
        approve: Boolean,
        actor: MemberEntity?
    ): PdMutationOutcome = withContext(Dispatchers.IO + NonCancellable) {
        val pdDao = profitDistributionDao
            ?: return@withContext PdMutationOutcome(false, "Profit Distribution database unavailable.")
        if (actor != null && actor.userRole != UserRole.SUPER_ADMIN) {
            return@withContext PdMutationOutcome(false, "Only Super Admin can approve or reject ledger spends.")
        }
        val approverLabel = actor?.let { "${it.name} (${it.userRole.displayName})" } ?: "Super Admin"
        val newStatus = if (approve) ProfitDistributionConstants.STATUS_APPROVED else ProfitDistributionConstants.STATUS_REJECTED
        val syncStatus = initialPdSyncStatus()

        if (isGroupLedger) {
            val entry = pdDao.getAllGroupLedgerEntriesOnce().firstOrNull { !it.isDeleted && it.txCode.equals(txCode, ignoreCase = true) }
                ?: return@withContext PdMutationOutcome(false, "Group ledger entry $txCode not found.")
            if (!entry.approvalStatus.equals(ProfitDistributionConstants.STATUS_PENDING, ignoreCase = true)) {
                return@withContext PdMutationOutcome(false, "Entry $txCode is already ${entry.approvalStatus}.")
            }
            val updated = entry.copy(approvalStatus = newStatus, approvedBy = approverLabel, syncStatus = syncStatus, timestamp = System.currentTimeMillis())
            val ledgerEntry = if (approve) {
                buildPdLedgerEntry(
                    runCode = updated.runCode,
                    transactionType = if (updated.type.equals("SPEND", ignoreCase = true)) "GROUP_EXPENSE" else "ADJUSTMENT",
                    amount = updated.amount,
                    date = updated.date,
                    actor = actor,
                    description = "Approved Group Fund (${updated.category}) $txCode: ${updated.description}",
                    approvalStatus = newStatus,
                    auditHistory = "Approved by $approverLabel",
                    syncStatus = syncStatus
                )
            } else {
                null
            }
            val approval = buildDistributionApproval(
                runCode = updated.runCode,
                targetType = "GROUP_LEDGER",
                targetCode = txCode,
                stage = if (approve) ProfitDistributionConstants.STAGE_APPROVED else ProfitDistributionConstants.STAGE_REJECTED,
                decision = if (approve) "APPROVED" else "REJECTED",
                actor = actor,
                remarks = "${updated.amount}: ${updated.description}",
                syncStatus = syncStatus
            )
            pdDao.updateGroupLedgerEntry(updated)
            ledgerEntry?.let { pdDao.insertProfitLedgerEntry(it) }
            pdDao.insertDistributionApproval(approval)
            val cashEntry = if (approve && updated.type.equals("SPEND", ignoreCase = true)) {
                insertIdempotentPdCashEntryLocal(
                    type = "CASH_OUT",
                    amount = updated.amount,
                    date = updated.date,
                    uniqueTag = "PD_GRP_${updated.txCode}",
                    description = "Group Fund (${updated.category}): ${updated.description}",
                    addedBy = approverLabel
                )
            } else {
                null
            }
            val notice = if (approve) {
                insertPdNoticeLocal(
                    title = "Group Fund Transaction Approved ($txCode)",
                    message = "${updated.amount} (${updated.category}) approved & posted.",
                    actor = actor
                )
            } else {
                null
            }
            val auditLog = insertPdAuditLogLocal(
                actor = actor,
                action = "${if (approve) "Approved" else "Rejected"} Group Ledger Spend $txCode",
                details = "${updated.amount}: ${updated.description}"
            )

            val fsRes = syncPdGroupLedger(updated)
            if (fsRes?.isSuccess == true) {
                cashEntry?.let { syncCashEntryRecord(it) }
                ledgerEntry?.let { syncPdLedgerEntry(it) }
                syncPdApproval(approval)
                notice?.let { syncPdNoticeRecord(it) }
                runCatching { syncAuditLogRecord(auditLog) }
            }
            val httpOk = pushHttpState()
            if (fsRes?.isSuccess == true || httpOk) {
                markPendingPdRecordsSynced()
            }
            PdMutationOutcome(true, if (approve) "Group spend $txCode approved!" else "Group spend $txCode rejected.", buildWriteOutcome(fsRes, httpOk))
        } else {
            val entry = pdDao.getAllWelfareLedgerEntriesOnce().firstOrNull { !it.isDeleted && it.txCode.equals(txCode, ignoreCase = true) }
                ?: return@withContext PdMutationOutcome(false, "Welfare ledger entry $txCode not found.")
            if (!entry.approvalStatus.equals(ProfitDistributionConstants.STATUS_PENDING, ignoreCase = true)) {
                return@withContext PdMutationOutcome(false, "Entry $txCode is already ${entry.approvalStatus}.")
            }
            val updated = entry.copy(approvalStatus = newStatus, approvedBy = approverLabel, syncStatus = syncStatus, timestamp = System.currentTimeMillis())
            val ledgerEntry = if (approve) {
                buildPdLedgerEntry(
                    runCode = updated.runCode,
                    transactionType = if (updated.type.equals("SPEND", ignoreCase = true)) "WELFARE_EXPENSE" else "ADJUSTMENT",
                    amount = updated.amount,
                    date = updated.date,
                    actor = actor,
                    description = "Approved Human Welfare (${updated.category}) $txCode: ${updated.description}",
                    approvalStatus = newStatus,
                    auditHistory = "Approved by $approverLabel",
                    syncStatus = syncStatus
                )
            } else {
                null
            }
            val approval = buildDistributionApproval(
                runCode = updated.runCode,
                targetType = "WELFARE_LEDGER",
                targetCode = txCode,
                stage = if (approve) ProfitDistributionConstants.STAGE_APPROVED else ProfitDistributionConstants.STAGE_REJECTED,
                decision = if (approve) "APPROVED" else "REJECTED",
                actor = actor,
                remarks = "${updated.amount}: ${updated.description}",
                syncStatus = syncStatus
            )
            pdDao.updateWelfareLedgerEntry(updated)
            ledgerEntry?.let { pdDao.insertProfitLedgerEntry(it) }
            pdDao.insertDistributionApproval(approval)
            val cashEntry = if (approve && updated.type.equals("SPEND", ignoreCase = true)) {
                insertIdempotentPdCashEntryLocal(
                    type = "CASH_OUT",
                    amount = updated.amount,
                    date = updated.date,
                    uniqueTag = "PD_WLF_${updated.txCode}",
                    description = "Human Welfare (${updated.category}): ${updated.description}",
                    addedBy = approverLabel
                )
            } else {
                null
            }
            val notice = if (approve) {
                insertPdNoticeLocal(
                    title = "Human Welfare Assistance Approved ($txCode)",
                    message = "${updated.amount} (${updated.category}) approved & posted.",
                    actor = actor
                )
            } else {
                null
            }
            val auditLog = insertPdAuditLogLocal(
                actor = actor,
                action = "${if (approve) "Approved" else "Rejected"} Welfare Spend $txCode",
                details = "${updated.amount}: ${updated.description}"
            )

            val fsRes = syncPdWelfareLedger(updated)
            if (fsRes?.isSuccess == true) {
                cashEntry?.let { syncCashEntryRecord(it) }
                ledgerEntry?.let { syncPdLedgerEntry(it) }
                syncPdApproval(approval)
                notice?.let { syncPdNoticeRecord(it) }
                runCatching { syncAuditLogRecord(auditLog) }
            }
            val httpOk = pushHttpState()
            if (fsRes?.isSuccess == true || httpOk) {
                markPendingPdRecordsSynced()
            }
            PdMutationOutcome(true, if (approve) "Welfare spend $txCode approved!" else "Welfare spend $txCode rejected.", buildWriteOutcome(fsRes, httpOk))
        }
    }
}
