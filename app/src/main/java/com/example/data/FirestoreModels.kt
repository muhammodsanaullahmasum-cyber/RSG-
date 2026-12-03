package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.concurrent.atomic.AtomicLong

object RsgSyncConstants {
    const val GROUP_ID = "rsg_rising_star"
    const val DEFAULT_GROUP_NAME = "Rising Star Group"
    const val DEFAULT_JOIN_CODE = "RSG-2026"
    const val BOOTSTRAPPED_ADMIN_EMAIL = "muhammodsanaullahmasum@gmail.com"

    const val DOMAIN_MEMBERS = "members"
    const val DOMAIN_FUNDS = "funds"
    const val DOMAIN_INVESTMENTS = "investments"
    const val DOMAIN_CASH = "cash"
    const val DOMAIN_EXPENSES = "expenses"
    const val DOMAIN_NOTICES = "notices"
    const val DOMAIN_DOCUMENTS = "documents"
    const val DOMAIN_AUDIT_LOGS = "audit_logs"
    const val DOMAIN_LV_CARETAKERS = "lv_caretakers"
    const val DOMAIN_LV_ANIMALS = "lv_animals"
    const val DOMAIN_LV_AGREEMENTS = "lv_agreements"
    const val DOMAIN_LV_HEALTH = "lv_health"
    const val DOMAIN_LV_EXPENSES = "lv_expenses"
    const val DOMAIN_LV_SALES = "lv_sales"
    const val DOMAIN_LV_DISTRIBUTIONS = "lv_distributions"
    const val DOMAIN_LV_HISTORY = "lv_history"
    const val DOMAIN_PD_RUNS = "pd_runs"
    const val DOMAIN_PD_STATEMENTS = "pd_statements"
    const val DOMAIN_PD_PAYMENTS = "pd_payments"
    const val DOMAIN_PD_GROUP_LEDGER = "pd_group_ledger"
    const val DOMAIN_PD_WELFARE_LEDGER = "pd_welfare_ledger"
    const val DOMAIN_PD_PERIODS = "pd_periods"
    const val DOMAIN_PD_LEDGER = "pd_ledger"
    const val DOMAIN_PD_APPROVALS = "pd_approvals"

    val ALL_DOMAINS = listOf(
        DOMAIN_MEMBERS,
        DOMAIN_FUNDS,
        DOMAIN_INVESTMENTS,
        DOMAIN_CASH,
        DOMAIN_EXPENSES,
        DOMAIN_NOTICES,
        DOMAIN_DOCUMENTS,
        DOMAIN_AUDIT_LOGS,
        DOMAIN_LV_CARETAKERS,
        DOMAIN_LV_ANIMALS,
        DOMAIN_LV_AGREEMENTS,
        DOMAIN_LV_HEALTH,
        DOMAIN_LV_EXPENSES,
        DOMAIN_LV_SALES,
        DOMAIN_LV_DISTRIBUTIONS,
        DOMAIN_LV_HISTORY,
        DOMAIN_PD_RUNS,
        DOMAIN_PD_STATEMENTS,
        DOMAIN_PD_PAYMENTS,
        DOMAIN_PD_GROUP_LEDGER,
        DOMAIN_PD_WELFARE_LEDGER,
        DOMAIN_PD_PERIODS,
        DOMAIN_PD_LEDGER,
        DOMAIN_PD_APPROVALS
    )

    private val idCounter = AtomicLong(0L)

    fun nextUniqueRecordId(): Long {
        val nowPart = (System.currentTimeMillis() % 10_000_000_000L) * 1000L
        val seq = idCounter.incrementAndGet() % 1000L
        return nowPart + seq + 1000L
    }

    fun sanitizeId(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return cleaned.ifBlank { "item_${nextUniqueRecordId()}" }.take(120)
    }
}

@Keep
@IgnoreExtraProperties
data class GroupWorkspaceDoc(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val groupName: String = RsgSyncConstants.DEFAULT_GROUP_NAME,
    val joinCode: String = RsgSyncConstants.DEFAULT_JOIN_CODE,
    val syncTimestamp: Long = 0L,
    val updatedByUid: String = "",
    val sharedSettings: Map<String, Any> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GroupMembershipDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val groupId: String = RsgSyncConstants.GROUP_ID,
    val joinCode: String = RsgSyncConstants.DEFAULT_JOIN_CODE,
    val role: String = "MEMBER",
    val displayName: String = "RSG User",
    val email: String = "",
    val linkedMemberId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SyncDomainDoc(
    @DocumentId val id: String = "",
    val groupId: String = RsgSyncConstants.GROUP_ID,
    val domainType: String = "",
    val records: Map<String, Any> = emptyMap(),
    val syncTimestamp: Long = 0L,
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GroupDocFileDoc(
    @DocumentId val id: String = "",
    val groupId: String = RsgSyncConstants.GROUP_ID,
    val documentCode: String = "",
    val pdfBase64: String = "",
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

object RsgFirestoreMapper {

    fun sharedSettingsToMap(settings: AppSettingsEntity): Map<String, Any> {
        return mapOf(
            "noticeMarqueeEnabled" to settings.noticeMarqueeEnabled,
            "currencySymbol" to settings.currencySymbol.ifBlank { "৳" }.take(8),
            "loginProtectionEnabled" to settings.loginProtectionEnabled,
            "maxLoginAttempts" to settings.maxLoginAttempts.coerceIn(1, 20),
            "sessionLockEnabled" to settings.sessionLockEnabled,
            "highGlowMode" to settings.highGlowMode,
            "memberAdminModulesCsv" to settings.memberAdminModulesCsv.take(500),
            "financeAdminModulesCsv" to settings.financeAdminModulesCsv.take(500),
            "memberModulesCsv" to settings.memberModulesCsv.take(500),
            "memberAdminCanManageMembers" to settings.memberAdminCanManageMembers,
            "memberAdminCanManageFinance" to settings.memberAdminCanManageFinance,
            "memberAdminCanManageNotices" to settings.memberAdminCanManageNotices,
            "financeAdminCanManageMembers" to settings.financeAdminCanManageMembers,
            "financeAdminCanManageFinance" to settings.financeAdminCanManageFinance,
            "financeAdminCanManageNotices" to settings.financeAdminCanManageNotices,
            "memberCanManageMembers" to settings.memberCanManageMembers,
            "memberCanManageFinance" to settings.memberCanManageFinance,
            "memberCanManageNotices" to settings.memberCanManageNotices
        )
    }

    fun mergeSharedSettings(local: AppSettingsEntity, map: Map<String, Any>, remoteTimestamp: Long): AppSettingsEntity {
        if (map.isEmpty()) return local
        return local.copy(
            noticeMarqueeEnabled = (map["noticeMarqueeEnabled"] as? Boolean) ?: local.noticeMarqueeEnabled,
            currencySymbol = (map["currencySymbol"] as? String)?.ifBlank { local.currencySymbol } ?: local.currencySymbol,
            loginProtectionEnabled = (map["loginProtectionEnabled"] as? Boolean) ?: local.loginProtectionEnabled,
            maxLoginAttempts = ((map["maxLoginAttempts"] as? Number)?.toInt() ?: local.maxLoginAttempts).coerceIn(1, 20),
            sessionLockEnabled = (map["sessionLockEnabled"] as? Boolean) ?: local.sessionLockEnabled,
            highGlowMode = (map["highGlowMode"] as? Boolean) ?: local.highGlowMode,
            memberAdminModulesCsv = (map["memberAdminModulesCsv"] as? String) ?: local.memberAdminModulesCsv,
            financeAdminModulesCsv = (map["financeAdminModulesCsv"] as? String) ?: local.financeAdminModulesCsv,
            memberModulesCsv = (map["memberModulesCsv"] as? String) ?: local.memberModulesCsv,
            memberAdminCanManageMembers = (map["memberAdminCanManageMembers"] as? Boolean) ?: local.memberAdminCanManageMembers,
            memberAdminCanManageFinance = (map["memberAdminCanManageFinance"] as? Boolean) ?: local.memberAdminCanManageFinance,
            memberAdminCanManageNotices = (map["memberAdminCanManageNotices"] as? Boolean) ?: local.memberAdminCanManageNotices,
            financeAdminCanManageMembers = (map["financeAdminCanManageMembers"] as? Boolean) ?: local.financeAdminCanManageMembers,
            financeAdminCanManageFinance = (map["financeAdminCanManageFinance"] as? Boolean) ?: local.financeAdminCanManageFinance,
            financeAdminCanManageNotices = (map["financeAdminCanManageNotices"] as? Boolean) ?: local.financeAdminCanManageNotices,
            memberCanManageMembers = (map["memberCanManageMembers"] as? Boolean) ?: local.memberCanManageMembers,
            memberCanManageFinance = (map["memberCanManageFinance"] as? Boolean) ?: local.memberCanManageFinance,
            memberCanManageNotices = (map["memberCanManageNotices"] as? Boolean) ?: local.memberCanManageNotices,
            lastSyncTimestamp = maxOf(local.lastSyncTimestamp, remoteTimestamp)
        )
    }

    fun memberKey(member: MemberEntity): String =
        RsgSyncConstants.sanitizeId(member.memberId.trim().uppercase()).take(32)

    fun memberToMap(m: MemberEntity): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "recordId" to m.id,
            "memberId" to m.memberId,
            "username" to m.username,
            "name" to m.name,
            "mobile" to m.mobile,
            "email" to m.email,
            "role" to m.role,
            "status" to m.status,
            "passwordHash" to m.passwordHash,
            "assignedPasswordPlain" to m.assignedPasswordPlain,
            "appEntryPassword" to m.appEntryPassword,
            "avatarColorHex" to m.avatarColorHex,
            "photoPath" to (m.photoPath ?: ""),
            "joinDate" to m.joinDate,
            "customModulesCsv" to m.customModulesCsv,
            "canManageMembersOverride" to m.canManageMembersOverride,
            "canManageFinanceOverride" to m.canManageFinanceOverride,
            "canManageNoticesOverride" to m.canManageNoticesOverride,
            "canViewAuditLogOverride" to m.canViewAuditLogOverride,
            "createdAt" to m.createdAt
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    private fun extractRecordId(map: Map<String, Any>, fallback: Long = 0L): Long {
        return (map["recordId"] as? Number)?.toLong()?.takeIf { it > 0L }
            ?: (map["id"] as? Number)?.toLong()?.takeIf { it > 0L }
            ?: fallback
    }

    fun memberFromMap(map: Map<String, Any>, existingLocal: MemberEntity?): MemberEntity? {
        val memberId = (map["memberId"] as? String)?.trim().orEmpty()
        if (memberId.isBlank()) return null
        val safeRole = UserRole.fromString(map["role"] as? String).name
        val remotePhoto = if (map.containsKey("photoPath")) {
            (map["photoPath"] as? String)?.trim()?.ifBlank { null }
        } else {
            existingLocal?.photoPath
        }
        val cleanUsername = (map["username"] as? String)
            ?.trim()
            ?.removePrefix("@")
            ?.trim()
            ?.ifBlank { memberId.lowercase() }
            ?: memberId.lowercase()
        return MemberEntity(
            id = extractRecordId(map, existingLocal?.id ?: 0L),
            memberId = memberId,
            username = cleanUsername,
            name = (map["name"] as? String)?.ifBlank { "Member" } ?: "Member",
            mobile = (map["mobile"] as? String)?.trim() ?: "",
            email = (map["email"] as? String)?.trim() ?: "",
            role = safeRole,
            status = (map["status"] as? String)?.ifBlank { "ACTIVE" } ?: "ACTIVE",
            passwordHash = (map["passwordHash"] as? String)?.trim()?.ifBlank {
                existingLocal?.passwordHash ?: ""
            } ?: (existingLocal?.passwordHash ?: ""),
            assignedPasswordPlain = (map["assignedPasswordPlain"] as? String)?.trim()?.ifBlank {
                existingLocal?.assignedPasswordPlain ?: ""
            } ?: (existingLocal?.assignedPasswordPlain ?: ""),
            appEntryPassword = (map["appEntryPassword"] as? String) ?: existingLocal?.appEntryPassword ?: "",
            avatarColorHex = (map["avatarColorHex"] as? String)?.ifBlank { "#06B6D4" } ?: "#06B6D4",
            photoPath = remotePhoto,
            joinDate = (map["joinDate"] as? String)?.trim()?.ifBlank { existingLocal?.joinDate ?: "" }
                ?: (existingLocal?.joinDate ?: ""),
            customModulesCsv = (map["customModulesCsv"] as? String) ?: "",
            canManageMembersOverride = map["canManageMembersOverride"] as? Boolean,
            canManageFinanceOverride = map["canManageFinanceOverride"] as? Boolean,
            canManageNoticesOverride = map["canManageNoticesOverride"] as? Boolean,
            canViewAuditLogOverride = map["canViewAuditLogOverride"] as? Boolean,
            createdAt = (map["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }

    fun recordKey(prefix: String, id: Long): String = "${prefix}_$id"

    fun fundToMap(f: FundContributionEntity): Map<String, Any> = mapOf(
        "recordId" to f.id,
        "memberId" to f.memberId,
        "memberName" to f.memberName,
        "amount" to f.amount,
        "date" to f.date,
        "description" to f.description,
        "addedBy" to f.addedBy,
        "status" to f.status,
        "timestamp" to f.timestamp
    )

    fun fundFromMap(map: Map<String, Any>): FundContributionEntity? {
        val recId = extractRecordId(map)
        val memberId = (map["memberId"] as? String)?.trim() ?: return null
        return FundContributionEntity(
            id = recId,
            memberId = memberId,
            memberName = (map["memberName"] as? String) ?: memberId,
            amount = (map["amount"] as? Number)?.toDouble() ?: 0.0,
            date = (map["date"] as? String) ?: SecurityUtils.currentDateString(),
            description = (map["description"] as? String) ?: "",
            addedBy = (map["addedBy"] as? String) ?: "Admin",
            status = (map["status"] as? String) ?: "VERIFIED",
            timestamp = (map["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }

    fun investmentKey(inv: InvestmentEntity): String =
        if (inv.id != 0L) recordKey("inv", inv.id) else RsgSyncConstants.sanitizeId(inv.projectCode)

    fun investmentToMap(inv: InvestmentEntity): Map<String, Any> = mapOf(
        "recordId" to inv.id,
        "projectCode" to inv.projectCode,
        "title" to inv.title,
        "category" to inv.category,
        "investedAmount" to inv.investedAmount,
        "expectedReturnRate" to inv.expectedReturnRate,
        "returnedAmount" to inv.returnedAmount,
        "profitAmount" to inv.profitAmount,
        "lossAmount" to inv.lossAmount,
        "withdrawnAmount" to inv.withdrawnAmount,
        "startDate" to inv.startDate,
        "maturityDate" to inv.maturityDate,
        "managedBy" to inv.managedBy,
        "status" to inv.status,
        "description" to inv.description,
        "addedBy" to inv.addedBy,
        "timestamp" to inv.timestamp
    )

    fun investmentFromMap(map: Map<String, Any>): InvestmentEntity? {
        val code = (map["projectCode"] as? String)?.ifBlank { null } ?: return null
        val legacyRet = (map["returnedAmount"] as? Number)?.toDouble() ?: 0.0
        val hasBreakdown = map.containsKey("profitAmount") || map.containsKey("withdrawnAmount") || map.containsKey("lossAmount")
        val profitAmt = if (hasBreakdown) (map["profitAmount"] as? Number)?.toDouble() ?: 0.0 else legacyRet
        val lossAmt = (map["lossAmount"] as? Number)?.toDouble() ?: 0.0
        val withdrawnAmt = (map["withdrawnAmount"] as? Number)?.toDouble() ?: 0.0
        val resolvedReturn = if (hasBreakdown && (profitAmt > 0.0 || withdrawnAmt > 0.0)) {
            profitAmt + withdrawnAmt
        } else {
            legacyRet
        }
        return InvestmentEntity(
            id = extractRecordId(map),
            projectCode = code,
            title = (map["title"] as? String) ?: "Investment Project",
            category = (map["category"] as? String) ?: "General",
            investedAmount = (map["investedAmount"] as? Number)?.toDouble() ?: 0.0,
            expectedReturnRate = (map["expectedReturnRate"] as? Number)?.toDouble() ?: 15.0,
            returnedAmount = resolvedReturn,
            profitAmount = profitAmt,
            lossAmount = lossAmt,
            withdrawnAmount = withdrawnAmt,
            startDate = (map["startDate"] as? String) ?: SecurityUtils.currentDateString(),
            maturityDate = (map["maturityDate"] as? String) ?: "",
            managedBy = (map["managedBy"] as? String) ?: "Admin",
            status = (map["status"] as? String) ?: "ACTIVE",
            description = (map["description"] as? String) ?: "",
            addedBy = (map["addedBy"] as? String) ?: "Admin",
            timestamp = (map["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }

    fun cashToMap(c: CashEntryEntity): Map<String, Any> = mapOf(
        "recordId" to c.id,
        "type" to c.type,
        "amount" to c.amount,
        "date" to c.date,
        "description" to c.description,
        "addedBy" to c.addedBy,
        "timestamp" to c.timestamp
    )

    fun cashFromMap(map: Map<String, Any>): CashEntryEntity? {
        val type = (map["type"] as? String) ?: return null
        return CashEntryEntity(
            id = extractRecordId(map),
            type = type,
            amount = (map["amount"] as? Number)?.toDouble() ?: 0.0,
            date = (map["date"] as? String) ?: SecurityUtils.currentDateString(),
            description = (map["description"] as? String) ?: "",
            addedBy = (map["addedBy"] as? String) ?: "Admin",
            timestamp = (map["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }

    fun expenseToMap(e: ExpenseEntity): Map<String, Any> = mapOf(
        "recordId" to e.id,
        "category" to e.category,
        "amount" to e.amount,
        "date" to e.date,
        "description" to e.description,
        "addedBy" to e.addedBy,
        "timestamp" to e.timestamp
    )

    fun expenseFromMap(map: Map<String, Any>): ExpenseEntity? {
        val cat = (map["category"] as? String) ?: return null
        return ExpenseEntity(
            id = extractRecordId(map),
            category = cat,
            amount = (map["amount"] as? Number)?.toDouble() ?: 0.0,
            date = (map["date"] as? String) ?: SecurityUtils.currentDateString(),
            description = (map["description"] as? String) ?: "",
            addedBy = (map["addedBy"] as? String) ?: "Admin",
            timestamp = (map["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }

    fun noticeToMap(n: NoticeEntity): Map<String, Any> = mapOf(
        "recordId" to n.id,
        "title" to n.title,
        "message" to n.message,
        "date" to n.date,
        "author" to n.author,
        "authorRole" to n.authorRole,
        "pinned" to n.isPinned,
        "timestamp" to n.timestamp
    )

    fun noticeFromMap(map: Map<String, Any>): NoticeEntity? {
        val title = (map["title"] as? String) ?: return null
        return NoticeEntity(
            id = extractRecordId(map),
            title = title,
            message = (map["message"] as? String) ?: "",
            date = (map["date"] as? String) ?: SecurityUtils.currentDateString(),
            author = (map["author"] as? String) ?: "Admin",
            authorRole = (map["authorRole"] as? String) ?: "Admin",
            isPinned = (map["pinned"] as? Boolean) ?: (map["isPinned"] as? Boolean) ?: false,
            timestamp = (map["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }

    fun documentKey(d: GroupDocumentEntity): String = RsgSyncConstants.sanitizeId(d.documentCode)

    fun documentToMap(d: GroupDocumentEntity): Map<String, Any> = mapOf(
        "recordId" to d.id,
        "documentCode" to d.documentCode,
        "title" to d.title,
        "category" to d.category,
        "fileName" to d.fileName,
        "fileSizeLabel" to d.fileSizeLabel,
        "description" to d.description,
        "uploadDate" to d.uploadDate,
        "uploadedBy" to d.uploadedBy,
        "important" to d.isImportant,
        "hasPdfFile" to d.pdfBase64.isNotBlank(),
        "timestamp" to d.timestamp
    )

    fun documentFromMap(map: Map<String, Any>, existingLocal: GroupDocumentEntity?): GroupDocumentEntity? {
        val code = (map["documentCode"] as? String)?.ifBlank { null } ?: return null
        return GroupDocumentEntity(
            id = extractRecordId(map, existingLocal?.id ?: 0L),
            documentCode = code,
            title = (map["title"] as? String) ?: "Group Document",
            category = (map["category"] as? String) ?: "General Document",
            fileName = (map["fileName"] as? String) ?: "$code.pdf",
            fileSizeLabel = (map["fileSizeLabel"] as? String) ?: "Official A4 PDF",
            description = (map["description"] as? String) ?: "",
            localPdfPath = existingLocal?.localPdfPath ?: "",
            pdfBase64 = existingLocal?.pdfBase64 ?: "",
            uploadDate = (map["uploadDate"] as? String) ?: SecurityUtils.currentDateString(),
            uploadedBy = (map["uploadedBy"] as? String) ?: "Admin",
            isImportant = (map["important"] as? Boolean) ?: (map["isImportant"] as? Boolean) ?: false,
            timestamp = (map["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }

    fun auditLogToMap(l: AuditLogEntity): Map<String, Any> = mapOf(
        "recordId" to l.id,
        "user" to l.user,
        "userRole" to l.userRole,
        "action" to l.action,
        "date" to l.date,
        "time" to l.time,
        "module" to l.module,
        "details" to l.details,
        "timestamp" to l.timestamp
    )

    fun auditLogFromMap(map: Map<String, Any>): AuditLogEntity? {
        val action = (map["action"] as? String) ?: return null
        return AuditLogEntity(
            id = extractRecordId(map),
            user = (map["user"] as? String) ?: "Admin",
            userRole = (map["userRole"] as? String) ?: "Admin",
            action = action,
            date = (map["date"] as? String) ?: SecurityUtils.currentDateString(),
            time = (map["time"] as? String) ?: SecurityUtils.currentTimeString(),
            module = (map["module"] as? String) ?: "SYSTEM",
            details = (map["details"] as? String) ?: "",
            timestamp = (map["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }

    fun userProfilePayload(
        uid: String,
        displayName: String,
        email: String,
        linkedMemberId: String?,
        includeCreatedAt: Boolean
    ): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "userId" to uid,
            "displayName" to displayName.ifBlank { "RSG Member" }.take(100),
            "email" to email.take(200),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!linkedMemberId.isNullOrBlank()) {
            map["linkedMemberId"] = RsgSyncConstants.sanitizeId(linkedMemberId.trim().uppercase()).take(32)
        }
        if (includeCreatedAt) {
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        return map
    }

    // --- Livestock Mappers ---
    fun caretakerKey(c: LivestockCaretakerEntity): String =
        RsgSyncConstants.sanitizeId(c.caretakerCode.trim().uppercase()).take(48)

    fun caretakerToMap(c: LivestockCaretakerEntity): Map<String, Any> = mapOf(
        "recordId" to c.id,
        "caretakerCode" to c.caretakerCode,
        "name" to c.name,
        "phone" to c.phone,
        "address" to c.address,
        "agreementDate" to c.agreementDate,
        "responsibilities" to c.responsibilities,
        "defaultProfitSharePercent" to c.defaultProfitSharePercent,
        "status" to c.status,
        "notes" to c.notes,
        "createdBy" to c.createdBy,
        "isDeleted" to c.isDeleted,
        "deletedAt" to c.deletedAt,
        "deletedBy" to c.deletedBy,
        "timestamp" to c.timestamp
    )

    fun caretakerFromMap(map: Map<String, Any>): LivestockCaretakerEntity? {
        val code = (map["caretakerCode"] as? String)?.trim()?.ifBlank { null } ?: return null
        return LivestockCaretakerEntity(
            id = extractRecordId(map),
            caretakerCode = code,
            name = (map["name"] as? String) ?: "Caretaker",
            phone = (map["phone"] as? String) ?: "",
            address = (map["address"] as? String) ?: "",
            agreementDate = (map["agreementDate"] as? String) ?: "",
            responsibilities = (map["responsibilities"] as? String) ?: "",
            defaultProfitSharePercent = (map["defaultProfitSharePercent"] as? Number)?.toDouble() ?: 50.0,
            status = (map["status"] as? String) ?: "ACTIVE",
            notes = (map["notes"] as? String) ?: "",
            createdBy = (map["createdBy"] as? String) ?: "Admin",
            isDeleted = (map["isDeleted"] as? Boolean) ?: false,
            deletedAt = (map["deletedAt"] as? Number)?.toLong() ?: 0L,
            deletedBy = (map["deletedBy"] as? String) ?: "",
            timestamp = (map["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }

    fun animalKey(a: LivestockAnimalEntity): String =
        RsgSyncConstants.sanitizeId(a.animalCode.trim().uppercase()).take(48)

    fun animalToMap(a: LivestockAnimalEntity): Map<String, Any> = mapOf(
        "recordId" to a.id,
        "animalCode" to a.animalCode,
        "category" to a.category,
        "photoDataUri" to (a.photoDataUri ?: ""),
        "breed" to a.breed,
        "ageLabel" to a.ageLabel,
        "gender" to a.gender,
        "identifyingMarks" to a.identifyingMarks,
        "purchaseDate" to a.purchaseDate,
        "purchasePrice" to a.purchasePrice,
        "sellerName" to a.sellerName,
        "sellerPhone" to a.sellerPhone,
        "sellerAddress" to a.sellerAddress,
        "purchaseApprovalStatus" to a.purchaseApprovalStatus,
        "purchaseVerifiedBy" to a.purchaseVerifiedBy,
        "purchaseApprovedBy" to a.purchaseApprovedBy,
        "purchasePostedKey" to a.purchasePostedKey,
        "currentCaretakerCode" to a.currentCaretakerCode,
        "currentCaretakerName" to a.currentCaretakerName,
        "location" to a.location,
        "ownershipOwner" to a.ownershipOwner,
        "ownershipTransferRequestedTo" to a.ownershipTransferRequestedTo,
        "ownershipTransferReason" to a.ownershipTransferReason,
        "ownershipTransferApprovedBy" to a.ownershipTransferApprovedBy,
        "status" to a.status,
        "notes" to a.notes,
        "createdBy" to a.createdBy,
        "isDeleted" to a.isDeleted,
        "deletedAt" to a.deletedAt,
        "deletedBy" to a.deletedBy,
        "timestamp" to a.timestamp
    )

    fun animalFromMap(map: Map<String, Any>, existingLocal: LivestockAnimalEntity? = null): LivestockAnimalEntity? {
        val code = (map["animalCode"] as? String)?.trim()?.ifBlank { null } ?: return null
        val remotePhoto = if (map.containsKey("photoDataUri")) {
            (map["photoDataUri"] as? String)?.trim()?.ifBlank { null }
        } else {
            existingLocal?.photoDataUri
        }
        return LivestockAnimalEntity(
            id = extractRecordId(map, existingLocal?.id ?: 0L),
            animalCode = code,
            category = (map["category"] as? String) ?: "Cow",
            photoDataUri = remotePhoto,
            breed = (map["breed"] as? String) ?: "",
            ageLabel = (map["ageLabel"] as? String) ?: "",
            gender = (map["gender"] as? String) ?: "Male",
            identifyingMarks = (map["identifyingMarks"] as? String) ?: "",
            purchaseDate = (map["purchaseDate"] as? String) ?: SecurityUtils.currentDateString(),
            purchasePrice = (map["purchasePrice"] as? Number)?.toDouble() ?: 0.0,
            sellerName = (map["sellerName"] as? String) ?: "",
            sellerPhone = (map["sellerPhone"] as? String) ?: "",
            sellerAddress = (map["sellerAddress"] as? String) ?: "",
            purchaseApprovalStatus = (map["purchaseApprovalStatus"] as? String) ?: LivestockConstants.APPROVAL_PENDING,
            purchaseVerifiedBy = (map["purchaseVerifiedBy"] as? String) ?: "",
            purchaseApprovedBy = (map["purchaseApprovedBy"] as? String) ?: "",
            purchasePostedKey = (map["purchasePostedKey"] as? String) ?: "",
            currentCaretakerCode = (map["currentCaretakerCode"] as? String) ?: "",
            currentCaretakerName = (map["currentCaretakerName"] as? String) ?: "",
            location = (map["location"] as? String) ?: "",
            ownershipOwner = (map["ownershipOwner"] as? String)?.ifBlank { LivestockConstants.DEFAULT_OWNER } ?: LivestockConstants.DEFAULT_OWNER,
            ownershipTransferRequestedTo = (map["ownershipTransferRequestedTo"] as? String) ?: "",
            ownershipTransferReason = (map["ownershipTransferReason"] as? String) ?: "",
            ownershipTransferApprovedBy = (map["ownershipTransferApprovedBy"] as? String) ?: "",
            status = (map["status"] as? String) ?: "ACTIVE",
            notes = (map["notes"] as? String) ?: "",
            createdBy = (map["createdBy"] as? String) ?: "Admin",
            isDeleted = (map["isDeleted"] as? Boolean) ?: false,
            deletedAt = (map["deletedAt"] as? Number)?.toLong() ?: 0L,
            deletedBy = (map["deletedBy"] as? String) ?: "",
            timestamp = (map["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }

    fun agreementKey(agr: LivestockAgreementEntity): String =
        RsgSyncConstants.sanitizeId(agr.agreementCode.trim().uppercase()).take(48)

    fun agreementDocFileKey(agrCode: String): String =
        "agr_${RsgSyncConstants.sanitizeId(agrCode.trim().uppercase())}"

    fun agreementToMap(agr: LivestockAgreementEntity): Map<String, Any> = mapOf(
        "recordId" to agr.id,
        "agreementCode" to agr.agreementCode,
        "caretakerCode" to agr.caretakerCode,
        "caretakerName" to agr.caretakerName,
        "animalCodesCsv" to agr.animalCodesCsv,
        "agreementDate" to agr.agreementDate,
        "endDate" to agr.endDate,
        "responsibilities" to agr.responsibilities,
        "rsgSharePercent" to agr.rsgSharePercent,
        "caretakerSharePercent" to agr.caretakerSharePercent,
        "ownershipClause" to agr.ownershipClause,
        "documentTitle" to agr.documentTitle,
        "fileName" to agr.fileName,
        "hasPdfFile" to agr.pdfBase64.isNotBlank(),
        "approvalStatus" to agr.approvalStatus,
        "approvedBy" to agr.approvedBy,
        "createdBy" to agr.createdBy,
        "isDeleted" to agr.isDeleted,
        "deletedAt" to agr.deletedAt,
        "deletedBy" to agr.deletedBy,
        "timestamp" to agr.timestamp
    )

    fun agreementFromMap(map: Map<String, Any>, existingLocal: LivestockAgreementEntity? = null): LivestockAgreementEntity? {
        val code = (map["agreementCode"] as? String)?.trim()?.ifBlank { null } ?: return null
        return LivestockAgreementEntity(
            id = extractRecordId(map, existingLocal?.id ?: 0L),
            agreementCode = code,
            caretakerCode = (map["caretakerCode"] as? String) ?: "",
            caretakerName = (map["caretakerName"] as? String) ?: "",
            animalCodesCsv = (map["animalCodesCsv"] as? String) ?: "",
            agreementDate = (map["agreementDate"] as? String) ?: SecurityUtils.currentDateString(),
            endDate = (map["endDate"] as? String) ?: "",
            responsibilities = (map["responsibilities"] as? String) ?: "",
            rsgSharePercent = (map["rsgSharePercent"] as? Number)?.toDouble() ?: 50.0,
            caretakerSharePercent = (map["caretakerSharePercent"] as? Number)?.toDouble() ?: 50.0,
            ownershipClause = (map["ownershipClause"] as? String) ?: "",
            documentTitle = (map["documentTitle"] as? String) ?: "",
            fileName = (map["fileName"] as? String) ?: "",
            localPdfPath = existingLocal?.localPdfPath ?: "",
            pdfBase64 = existingLocal?.pdfBase64 ?: "",
            approvalStatus = (map["approvalStatus"] as? String) ?: LivestockConstants.APPROVAL_APPROVED,
            approvedBy = (map["approvedBy"] as? String) ?: "",
            createdBy = (map["createdBy"] as? String) ?: "Admin",
            isDeleted = (map["isDeleted"] as? Boolean) ?: false,
            deletedAt = (map["deletedAt"] as? Number)?.toLong() ?: 0L,
            deletedBy = (map["deletedBy"] as? String) ?: "",
            timestamp = (map["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }

    fun healthRecordKey(h: LivestockHealthRecordEntity): String =
        RsgSyncConstants.sanitizeId(h.recordCode.trim().uppercase()).take(48)

    fun healthRecordToMap(h: LivestockHealthRecordEntity): Map<String, Any> = mapOf(
        "recordId" to h.id,
        "recordCode" to h.recordCode,
        "animalCode" to h.animalCode,
        "recordType" to h.recordType,
        "date" to h.date,
        "title" to h.title,
        "vetOrClinic" to h.vetOrClinic,
        "costHint" to h.costHint,
        "nextDueDate" to h.nextDueDate,
        "notes" to h.notes,
        "recordedBy" to h.recordedBy,
        "isDeleted" to h.isDeleted,
        "deletedAt" to h.deletedAt,
        "deletedBy" to h.deletedBy,
        "timestamp" to h.timestamp
    )

    fun healthRecordFromMap(map: Map<String, Any>): LivestockHealthRecordEntity? {
        val code = (map["recordCode"] as? String)?.trim()?.ifBlank { null } ?: return null
        val animalCode = (map["animalCode"] as? String)?.trim()?.ifBlank { null } ?: return null
        return LivestockHealthRecordEntity(
            id = extractRecordId(map),
            recordCode = code,
            animalCode = animalCode,
            recordType = (map["recordType"] as? String) ?: "VACCINATION",
            date = (map["date"] as? String) ?: SecurityUtils.currentDateString(),
            title = (map["title"] as? String) ?: "Health Check",
            vetOrClinic = (map["vetOrClinic"] as? String) ?: "",
            costHint = (map["costHint"] as? Number)?.toDouble() ?: 0.0,
            nextDueDate = (map["nextDueDate"] as? String) ?: "",
            notes = (map["notes"] as? String) ?: "",
            recordedBy = (map["recordedBy"] as? String) ?: "Admin",
            isDeleted = (map["isDeleted"] as? Boolean) ?: false,
            deletedAt = (map["deletedAt"] as? Number)?.toLong() ?: 0L,
            deletedBy = (map["deletedBy"] as? String) ?: "",
            timestamp = (map["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }

    fun livestockExpenseKey(e: LivestockExpenseEntity): String =
        RsgSyncConstants.sanitizeId(e.expenseCode.trim().uppercase()).take(48)

    fun livestockExpenseToMap(e: LivestockExpenseEntity): Map<String, Any> = mapOf(
        "recordId" to e.id,
        "expenseCode" to e.expenseCode,
        "animalCode" to e.animalCode,
        "expenseDate" to e.expenseDate,
        "category" to e.category,
        "amount" to e.amount,
        "description" to e.description,
        "receiptPhotoDataUri" to (e.receiptPhotoDataUri ?: ""),
        "createdBy" to e.createdBy,
        "approvalStatus" to e.approvalStatus,
        "verifiedBy" to e.verifiedBy,
        "approvedBy" to e.approvedBy,
        "postedTransactionKey" to e.postedTransactionKey,
        "isDeleted" to e.isDeleted,
        "deletedAt" to e.deletedAt,
        "deletedBy" to e.deletedBy,
        "timestamp" to e.timestamp
    )

    fun livestockExpenseFromMap(map: Map<String, Any>, existingLocal: LivestockExpenseEntity? = null): LivestockExpenseEntity? {
        val code = (map["expenseCode"] as? String)?.trim()?.ifBlank { null } ?: return null
        val animalCode = (map["animalCode"] as? String)?.trim()?.ifBlank { null } ?: return null
        val remoteReceipt = if (map.containsKey("receiptPhotoDataUri")) {
            (map["receiptPhotoDataUri"] as? String)?.trim()?.ifBlank { null }
        } else {
            existingLocal?.receiptPhotoDataUri
        }
        return LivestockExpenseEntity(
            id = extractRecordId(map, existingLocal?.id ?: 0L),
            expenseCode = code,
            animalCode = animalCode,
            expenseDate = (map["expenseDate"] as? String) ?: SecurityUtils.currentDateString(),
            category = (map["category"] as? String) ?: "Other",
            amount = (map["amount"] as? Number)?.toDouble() ?: 0.0,
            description = (map["description"] as? String) ?: "",
            receiptPhotoDataUri = remoteReceipt,
            createdBy = (map["createdBy"] as? String) ?: "Admin",
            approvalStatus = (map["approvalStatus"] as? String) ?: LivestockConstants.APPROVAL_PENDING,
            verifiedBy = (map["verifiedBy"] as? String) ?: "",
            approvedBy = (map["approvedBy"] as? String) ?: "",
            postedTransactionKey = (map["postedTransactionKey"] as? String) ?: "",
            isDeleted = (map["isDeleted"] as? Boolean) ?: false,
            deletedAt = (map["deletedAt"] as? Number)?.toLong() ?: 0L,
            deletedBy = (map["deletedBy"] as? String) ?: "",
            timestamp = (map["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }

    fun livestockSaleKey(s: LivestockSaleEntity): String =
        RsgSyncConstants.sanitizeId(s.saleCode.trim().uppercase()).take(48)

    fun livestockSaleToMap(s: LivestockSaleEntity): Map<String, Any> = mapOf(
        "recordId" to s.id,
        "saleCode" to s.saleCode,
        "animalCode" to s.animalCode,
        "saleDate" to s.saleDate,
        "buyerName" to s.buyerName,
        "buyerPhone" to s.buyerPhone,
        "buyerAddress" to s.buyerAddress,
        "salePrice" to s.salePrice,
        "notes" to s.notes,
        "createdBy" to s.createdBy,
        "approvalStatus" to s.approvalStatus,
        "verifiedBy" to s.verifiedBy,
        "approvedBy" to s.approvedBy,
        "postedTransactionKey" to s.postedTransactionKey,
        "isDeleted" to s.isDeleted,
        "deletedAt" to s.deletedAt,
        "deletedBy" to s.deletedBy,
        "timestamp" to s.timestamp
    )

    fun livestockSaleFromMap(map: Map<String, Any>): LivestockSaleEntity? {
        val code = (map["saleCode"] as? String)?.trim()?.ifBlank { null } ?: return null
        val animalCode = (map["animalCode"] as? String)?.trim()?.ifBlank { null } ?: return null
        return LivestockSaleEntity(
            id = extractRecordId(map),
            saleCode = code,
            animalCode = animalCode,
            saleDate = (map["saleDate"] as? String) ?: SecurityUtils.currentDateString(),
            buyerName = (map["buyerName"] as? String) ?: "",
            buyerPhone = (map["buyerPhone"] as? String) ?: "",
            buyerAddress = (map["buyerAddress"] as? String) ?: "",
            salePrice = (map["salePrice"] as? Number)?.toDouble() ?: 0.0,
            notes = (map["notes"] as? String) ?: "",
            createdBy = (map["createdBy"] as? String) ?: "Admin",
            approvalStatus = (map["approvalStatus"] as? String) ?: LivestockConstants.APPROVAL_PENDING,
            verifiedBy = (map["verifiedBy"] as? String) ?: "",
            approvedBy = (map["approvedBy"] as? String) ?: "",
            postedTransactionKey = (map["postedTransactionKey"] as? String) ?: "",
            isDeleted = (map["isDeleted"] as? Boolean) ?: false,
            deletedAt = (map["deletedAt"] as? Number)?.toLong() ?: 0L,
            deletedBy = (map["deletedBy"] as? String) ?: "",
            timestamp = (map["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }

    fun profitDistributionKey(d: LivestockProfitDistributionEntity): String =
        RsgSyncConstants.sanitizeId(d.distributionCode.trim().uppercase()).take(48)

    fun profitDistributionToMap(d: LivestockProfitDistributionEntity): Map<String, Any> = mapOf(
        "recordId" to d.id,
        "distributionCode" to d.distributionCode,
        "animalCode" to d.animalCode,
        "saleCode" to d.saleCode,
        "caretakerCode" to d.caretakerCode,
        "caretakerName" to d.caretakerName,
        "agreementCode" to d.agreementCode,
        "salePrice" to d.salePrice,
        "purchaseCost" to d.purchaseCost,
        "approvedExpensesTotal" to d.approvedExpensesTotal,
        "rsgCapitalReturned" to d.rsgCapitalReturned,
        "netProfitOrLoss" to d.netProfitOrLoss,
        "rsgSharePercent" to d.rsgSharePercent,
        "caretakerSharePercent" to d.caretakerSharePercent,
        "rsgProfitShare" to d.rsgProfitShare,
        "caretakerProfitShare" to d.caretakerProfitShare,
        "paidToCaretakerAmount" to d.paidToCaretakerAmount,
        "unpaidToCaretakerAmount" to d.unpaidToCaretakerAmount,
        "paymentStatus" to d.paymentStatus,
        "approvalStatus" to d.approvalStatus,
        "approvedBy" to d.approvedBy,
        "paidDate" to d.paidDate,
        "transactionId" to d.transactionId,
        "receiptNumber" to d.receiptNumber,
        "paidBy" to d.paidBy,
        "paymentMethod" to d.paymentMethod,
        "notes" to d.notes,
        "postedTransactionKey" to d.postedTransactionKey,
        "isDeleted" to d.isDeleted,
        "deletedAt" to d.deletedAt,
        "deletedBy" to d.deletedBy,
        "timestamp" to d.timestamp
    )

    fun profitDistributionFromMap(map: Map<String, Any>): LivestockProfitDistributionEntity? {
        val code = (map["distributionCode"] as? String)?.trim()?.ifBlank { null } ?: return null
        val animalCode = (map["animalCode"] as? String)?.trim()?.ifBlank { null } ?: return null
        return LivestockProfitDistributionEntity(
            id = extractRecordId(map),
            distributionCode = code,
            animalCode = animalCode,
            saleCode = (map["saleCode"] as? String) ?: "",
            caretakerCode = (map["caretakerCode"] as? String) ?: "",
            caretakerName = (map["caretakerName"] as? String) ?: "",
            agreementCode = (map["agreementCode"] as? String) ?: "",
            salePrice = (map["salePrice"] as? Number)?.toDouble() ?: 0.0,
            purchaseCost = (map["purchaseCost"] as? Number)?.toDouble() ?: 0.0,
            approvedExpensesTotal = (map["approvedExpensesTotal"] as? Number)?.toDouble() ?: 0.0,
            rsgCapitalReturned = (map["rsgCapitalReturned"] as? Number)?.toDouble() ?: 0.0,
            netProfitOrLoss = (map["netProfitOrLoss"] as? Number)?.toDouble() ?: 0.0,
            rsgSharePercent = (map["rsgSharePercent"] as? Number)?.toDouble() ?: 50.0,
            caretakerSharePercent = (map["caretakerSharePercent"] as? Number)?.toDouble() ?: 50.0,
            rsgProfitShare = (map["rsgProfitShare"] as? Number)?.toDouble() ?: 0.0,
            caretakerProfitShare = (map["caretakerProfitShare"] as? Number)?.toDouble() ?: 0.0,
            paidToCaretakerAmount = (map["paidToCaretakerAmount"] as? Number)?.toDouble() ?: 0.0,
            unpaidToCaretakerAmount = (map["unpaidToCaretakerAmount"] as? Number)?.toDouble() ?: 0.0,
            paymentStatus = (map["paymentStatus"] as? String) ?: LivestockConstants.PAYOUT_UNPAID,
            approvalStatus = (map["approvalStatus"] as? String) ?: LivestockConstants.APPROVAL_PENDING,
            approvedBy = (map["approvedBy"] as? String) ?: "",
            paidDate = (map["paidDate"] as? String) ?: "",
            transactionId = (map["transactionId"] as? String) ?: "",
            receiptNumber = (map["receiptNumber"] as? String) ?: "",
            paidBy = (map["paidBy"] as? String) ?: "",
            paymentMethod = (map["paymentMethod"] as? String) ?: "Cash",
            notes = (map["notes"] as? String) ?: "",
            postedTransactionKey = (map["postedTransactionKey"] as? String) ?: "",
            isDeleted = (map["isDeleted"] as? Boolean) ?: false,
            deletedAt = (map["deletedAt"] as? Number)?.toLong() ?: 0L,
            deletedBy = (map["deletedBy"] as? String) ?: "",
            timestamp = (map["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }

    fun livestockHistoryKey(h: LivestockHistoryLogEntity): String =
        RsgSyncConstants.sanitizeId(h.historyCode.trim().uppercase()).take(48)

    fun livestockHistoryToMap(h: LivestockHistoryLogEntity): Map<String, Any> = mapOf(
        "recordId" to h.id,
        "historyCode" to h.historyCode,
        "animalCode" to h.animalCode,
        "date" to h.date,
        "time" to h.time,
        "eventType" to h.eventType,
        "title" to h.title,
        "details" to h.details,
        "amountEffect" to h.amountEffect,
        "actorName" to h.actorName,
        "actorRole" to h.actorRole,
        "timestamp" to h.timestamp
    )

    fun livestockHistoryFromMap(map: Map<String, Any>): LivestockHistoryLogEntity? {
        val code = (map["historyCode"] as? String)?.trim()?.ifBlank { null } ?: return null
        val animalCode = (map["animalCode"] as? String)?.trim()?.ifBlank { null } ?: return null
        return LivestockHistoryLogEntity(
            id = extractRecordId(map),
            historyCode = code,
            animalCode = animalCode,
            date = (map["date"] as? String) ?: SecurityUtils.currentDateString(),
            time = (map["time"] as? String) ?: SecurityUtils.currentTimeString(),
            eventType = (map["eventType"] as? String) ?: "EVENT",
            title = (map["title"] as? String) ?: "Livestock Activity",
            details = (map["details"] as? String) ?: "",
            amountEffect = (map["amountEffect"] as? Number)?.toDouble() ?: 0.0,
            actorName = (map["actorName"] as? String) ?: "Admin",
            actorRole = (map["actorRole"] as? String) ?: "Admin",
            timestamp = (map["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }

    // --- Profit Distribution Mappers ---
    fun pdRunKey(r: ProfitDistributionRunEntity): String =
        RsgSyncConstants.sanitizeId(r.runCode.trim().uppercase()).take(48)

    fun pdRunToMap(r: ProfitDistributionRunEntity): Map<String, Any> = mapOf(
        "recordId" to r.id,
        "runCode" to r.runCode,
        "title" to r.title,
        "netDistributableProfit" to r.netDistributableProfit,
        "groupAllocation" to r.groupAllocation,
        "shareholderAllocation" to r.shareholderAllocation,
        "welfareAllocation" to r.welfareAllocation,
        "approvalStatus" to r.approvalStatus,
        "approvedBy" to r.approvedBy,
        "date" to r.date,
        "createdBy" to r.createdBy,
        "eligibleInvestmentBasis" to r.eligibleInvestmentBasis,
        "adjustmentNote" to r.adjustmentNote,
        "adjustedBy" to r.adjustedBy,
        "periodCode" to r.periodCode,
        "profitSource" to r.profitSource,
        "workflowStage" to r.workflowStage,
        "verifiedBy" to r.verifiedBy,
        "syncStatus" to r.syncStatus,
        "isDeleted" to r.isDeleted,
        "deletedAt" to r.deletedAt,
        "timestamp" to r.timestamp
    )

    fun pdRunFromMap(map: Map<String, Any>): ProfitDistributionRunEntity? {
        val code = (map["runCode"] as? String)?.trim()?.ifBlank { null } ?: return null
        val approvalStatus = (map["approvalStatus"] as? String) ?: ProfitDistributionConstants.STATUS_APPROVED
        return ProfitDistributionRunEntity(
            id = extractRecordId(map),
            runCode = code,
            title = (map["title"] as? String) ?: "Profit Distribution",
            netDistributableProfit = (map["netDistributableProfit"] as? Number)?.toDouble() ?: 0.0,
            groupAllocation = (map["groupAllocation"] as? Number)?.toDouble() ?: 0.0,
            shareholderAllocation = (map["shareholderAllocation"] as? Number)?.toDouble() ?: 0.0,
            welfareAllocation = (map["welfareAllocation"] as? Number)?.toDouble() ?: 0.0,
            approvalStatus = approvalStatus,
            approvedBy = (map["approvedBy"] as? String) ?: "",
            date = (map["date"] as? String) ?: SecurityUtils.currentDateString(),
            createdBy = (map["createdBy"] as? String) ?: "Admin",
            eligibleInvestmentBasis = (map["eligibleInvestmentBasis"] as? String)?.ifBlank {
                ProfitDistributionConstants.BASIS_VERIFIED_DEPOSITED
            } ?: ProfitDistributionConstants.BASIS_VERIFIED_DEPOSITED,
            adjustmentNote = (map["adjustmentNote"] as? String) ?: "",
            adjustedBy = (map["adjustedBy"] as? String) ?: "",
            periodCode = (map["periodCode"] as? String) ?: "",
            profitSource = (map["profitSource"] as? String)?.ifBlank { "CONSOLIDATED" } ?: "CONSOLIDATED",
            workflowStage = (map["workflowStage"] as? String)?.ifBlank { approvalStatus } ?: approvalStatus,
            verifiedBy = (map["verifiedBy"] as? String) ?: "",
            syncStatus = ProfitDistributionConstants.SYNC_SYNCED,
            isDeleted = (map["isDeleted"] as? Boolean) ?: false,
            deletedAt = (map["deletedAt"] as? Number)?.toLong() ?: 0L,
            timestamp = (map["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }

    fun pdStatementKey(s: ShareholderStatementEntity): String =
        RsgSyncConstants.sanitizeId("${s.runCode.trim().uppercase()}__${s.memberId.trim().uppercase()}").take(80)

    fun pdStatementToMap(s: ShareholderStatementEntity): Map<String, Any> = mapOf(
        "recordId" to s.id,
        "runCode" to s.runCode,
        "memberId" to s.memberId,
        "memberName" to s.memberName,
        "eligibleInvestment" to s.eligibleInvestment,
        "investmentPercentage" to s.investmentPercentage,
        "profitEntitlement" to s.profitEntitlement,
        "adjustmentAmount" to s.adjustmentAmount,
        "adjustmentReason" to s.adjustmentReason,
        "totalPaid" to s.totalPaid,
        "remainingPayable" to s.remainingPayable,
        "paymentStatus" to s.paymentStatus,
        "lastPaymentDate" to s.lastPaymentDate,
        "syncStatus" to s.syncStatus,
        "isDeleted" to s.isDeleted,
        "timestamp" to s.timestamp
    )

    fun pdStatementFromMap(map: Map<String, Any>): ShareholderStatementEntity? {
        val runCode = (map["runCode"] as? String)?.trim()?.ifBlank { null } ?: return null
        val memberId = (map["memberId"] as? String)?.trim()?.ifBlank { null } ?: return null
        return ShareholderStatementEntity(
            id = extractRecordId(map),
            runCode = runCode,
            memberId = memberId,
            memberName = (map["memberName"] as? String) ?: memberId,
            eligibleInvestment = (map["eligibleInvestment"] as? Number)?.toDouble() ?: 0.0,
            investmentPercentage = (map["investmentPercentage"] as? Number)?.toDouble() ?: 0.0,
            profitEntitlement = (map["profitEntitlement"] as? Number)?.toDouble() ?: 0.0,
            adjustmentAmount = (map["adjustmentAmount"] as? Number)?.toDouble() ?: 0.0,
            adjustmentReason = (map["adjustmentReason"] as? String) ?: "",
            totalPaid = (map["totalPaid"] as? Number)?.toDouble() ?: 0.0,
            remainingPayable = (map["remainingPayable"] as? Number)?.toDouble() ?: 0.0,
            paymentStatus = (map["paymentStatus"] as? String) ?: ProfitDistributionConstants.PAYOUT_UNPAID,
            lastPaymentDate = (map["lastPaymentDate"] as? String) ?: "",
            syncStatus = ProfitDistributionConstants.SYNC_SYNCED,
            isDeleted = (map["isDeleted"] as? Boolean) ?: false,
            timestamp = (map["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }

    fun pdPaymentKey(p: ProfitPaymentEntity): String =
        RsgSyncConstants.sanitizeId(p.paymentCode.trim().uppercase()).take(48)

    fun pdPaymentToMap(p: ProfitPaymentEntity): Map<String, Any> = mapOf(
        "recordId" to p.id,
        "paymentCode" to p.paymentCode,
        "runCode" to p.runCode,
        "memberId" to p.memberId,
        "memberName" to p.memberName,
        "amountPaid" to p.amountPaid,
        "paymentDate" to p.paymentDate,
        "paymentMethod" to p.paymentMethod,
        "receiptNumber" to p.receiptNumber,
        "transactionId" to p.transactionId,
        "notes" to p.notes,
        "paidBy" to p.paidBy,
        "approvalStatus" to p.approvalStatus,
        "approvedBy" to p.approvedBy,
        "isAdjustment" to p.isAdjustment,
        "adjustmentReason" to p.adjustmentReason,
        "postedTransactionKey" to p.postedTransactionKey,
        "syncStatus" to p.syncStatus,
        "isDeleted" to p.isDeleted,
        "timestamp" to p.timestamp
    )

    fun pdPaymentFromMap(map: Map<String, Any>): ProfitPaymentEntity? {
        val code = (map["paymentCode"] as? String)?.trim()?.ifBlank { null } ?: return null
        val memberId = (map["memberId"] as? String)?.trim()?.ifBlank { null } ?: return null
        return ProfitPaymentEntity(
            id = extractRecordId(map),
            paymentCode = code,
            runCode = (map["runCode"] as? String) ?: "",
            memberId = memberId,
            memberName = (map["memberName"] as? String) ?: memberId,
            amountPaid = (map["amountPaid"] as? Number)?.toDouble() ?: 0.0,
            paymentDate = (map["paymentDate"] as? String) ?: SecurityUtils.currentDateString(),
            paymentMethod = (map["paymentMethod"] as? String) ?: "Cash",
            receiptNumber = (map["receiptNumber"] as? String) ?: "",
            transactionId = (map["transactionId"] as? String) ?: "",
            notes = (map["notes"] as? String) ?: "",
            paidBy = (map["paidBy"] as? String) ?: "",
            approvalStatus = (map["approvalStatus"] as? String) ?: ProfitDistributionConstants.STATUS_APPROVED,
            approvedBy = (map["approvedBy"] as? String) ?: "",
            isAdjustment = (map["isAdjustment"] as? Boolean) ?: false,
            adjustmentReason = (map["adjustmentReason"] as? String) ?: "",
            postedTransactionKey = (map["postedTransactionKey"] as? String) ?: "",
            syncStatus = ProfitDistributionConstants.SYNC_SYNCED,
            isDeleted = (map["isDeleted"] as? Boolean) ?: false,
            timestamp = (map["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }

    fun pdGroupLedgerKey(g: GroupLedgerEntity): String =
        RsgSyncConstants.sanitizeId(g.txCode.trim().uppercase()).take(48)

    fun pdGroupLedgerToMap(g: GroupLedgerEntity): Map<String, Any> = mapOf(
        "recordId" to g.id,
        "txCode" to g.txCode,
        "runCode" to g.runCode,
        "type" to g.type,
        "category" to g.category,
        "amount" to g.amount,
        "date" to g.date,
        "description" to g.description,
        "recipientOrTarget" to g.recipientOrTarget,
        "documentRef" to g.documentRef,
        "addedBy" to g.addedBy,
        "approvalStatus" to g.approvalStatus,
        "approvedBy" to g.approvedBy,
        "isAdjustment" to g.isAdjustment,
        "adjustmentReason" to g.adjustmentReason,
        "syncStatus" to g.syncStatus,
        "isDeleted" to g.isDeleted,
        "timestamp" to g.timestamp
    )

    fun pdGroupLedgerFromMap(map: Map<String, Any>): GroupLedgerEntity? {
        val code = (map["txCode"] as? String)?.trim()?.ifBlank { null } ?: return null
        val type = (map["type"] as? String) ?: "ALLOCATION"
        return GroupLedgerEntity(
            id = extractRecordId(map),
            txCode = code,
            runCode = (map["runCode"] as? String) ?: "",
            type = type,
            category = (map["category"] as? String)?.ifBlank { type } ?: type,
            amount = (map["amount"] as? Number)?.toDouble() ?: 0.0,
            date = (map["date"] as? String) ?: SecurityUtils.currentDateString(),
            description = (map["description"] as? String) ?: "",
            recipientOrTarget = (map["recipientOrTarget"] as? String) ?: "",
            documentRef = (map["documentRef"] as? String) ?: "",
            addedBy = (map["addedBy"] as? String) ?: "Admin",
            approvalStatus = (map["approvalStatus"] as? String) ?: ProfitDistributionConstants.STATUS_APPROVED,
            approvedBy = (map["approvedBy"] as? String) ?: "",
            isAdjustment = (map["isAdjustment"] as? Boolean) ?: false,
            adjustmentReason = (map["adjustmentReason"] as? String) ?: "",
            syncStatus = ProfitDistributionConstants.SYNC_SYNCED,
            isDeleted = (map["isDeleted"] as? Boolean) ?: false,
            timestamp = (map["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }

    fun pdWelfareLedgerKey(w: WelfareLedgerEntity): String =
        RsgSyncConstants.sanitizeId(w.txCode.trim().uppercase()).take(48)

    fun pdWelfareLedgerToMap(w: WelfareLedgerEntity): Map<String, Any> = mapOf(
        "recordId" to w.id,
        "txCode" to w.txCode,
        "runCode" to w.runCode,
        "type" to w.type,
        "category" to w.category,
        "amount" to w.amount,
        "date" to w.date,
        "description" to w.description,
        "recipientName" to w.recipientName,
        "documentRef" to w.documentRef,
        "addedBy" to w.addedBy,
        "approvalStatus" to w.approvalStatus,
        "approvedBy" to w.approvedBy,
        "isAdjustment" to w.isAdjustment,
        "adjustmentReason" to w.adjustmentReason,
        "syncStatus" to w.syncStatus,
        "isDeleted" to w.isDeleted,
        "timestamp" to w.timestamp
    )

    fun pdWelfareLedgerFromMap(map: Map<String, Any>): WelfareLedgerEntity? {
        val code = (map["txCode"] as? String)?.trim()?.ifBlank { null } ?: return null
        val type = (map["type"] as? String) ?: "ALLOCATION"
        return WelfareLedgerEntity(
            id = extractRecordId(map),
            txCode = code,
            runCode = (map["runCode"] as? String) ?: "",
            type = type,
            category = (map["category"] as? String)?.ifBlank { type } ?: type,
            amount = (map["amount"] as? Number)?.toDouble() ?: 0.0,
            date = (map["date"] as? String) ?: SecurityUtils.currentDateString(),
            description = (map["description"] as? String) ?: "",
            recipientName = (map["recipientName"] as? String) ?: "",
            documentRef = (map["documentRef"] as? String) ?: "",
            addedBy = (map["addedBy"] as? String) ?: "Admin",
            approvalStatus = (map["approvalStatus"] as? String) ?: ProfitDistributionConstants.STATUS_APPROVED,
            approvedBy = (map["approvedBy"] as? String) ?: "",
            isAdjustment = (map["isAdjustment"] as? Boolean) ?: false,
            adjustmentReason = (map["adjustmentReason"] as? String) ?: "",
            syncStatus = ProfitDistributionConstants.SYNC_SYNCED,
            isDeleted = (map["isDeleted"] as? Boolean) ?: false,
            timestamp = (map["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }

    fun pdPeriodKey(p: ProfitPeriodEntity): String =
        RsgSyncConstants.sanitizeId(p.periodCode.trim().uppercase()).take(48)

    fun pdPeriodToMap(p: ProfitPeriodEntity): Map<String, Any> = mapOf(
        "recordId" to p.id,
        "periodCode" to p.periodCode,
        "title" to p.title,
        "startDate" to p.startDate,
        "endDate" to p.endDate,
        "profitSource" to p.profitSource,
        "verifiedNetProfit" to p.verifiedNetProfit,
        "status" to p.status,
        "verifiedBy" to p.verifiedBy,
        "createdBy" to p.createdBy,
        "syncStatus" to p.syncStatus,
        "isDeleted" to p.isDeleted,
        "timestamp" to p.timestamp
    )

    fun pdPeriodFromMap(map: Map<String, Any>): ProfitPeriodEntity? {
        val code = (map["periodCode"] as? String)?.trim()?.ifBlank { null } ?: return null
        return ProfitPeriodEntity(
            id = extractRecordId(map),
            periodCode = code,
            title = (map["title"] as? String) ?: code,
            startDate = (map["startDate"] as? String) ?: "",
            endDate = (map["endDate"] as? String) ?: "",
            profitSource = (map["profitSource"] as? String) ?: "CONSOLIDATED",
            verifiedNetProfit = (map["verifiedNetProfit"] as? Number)?.toDouble() ?: 0.0,
            status = (map["status"] as? String) ?: "OPEN",
            verifiedBy = (map["verifiedBy"] as? String) ?: "",
            createdBy = (map["createdBy"] as? String) ?: "Admin",
            syncStatus = ProfitDistributionConstants.SYNC_SYNCED,
            isDeleted = (map["isDeleted"] as? Boolean) ?: false,
            timestamp = (map["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }

    fun pdLedgerKey(e: ProfitLedgerEntryEntity): String =
        RsgSyncConstants.sanitizeId(e.txId.trim().uppercase()).take(48)

    fun pdLedgerToMap(e: ProfitLedgerEntryEntity): Map<String, Any> = mapOf(
        "recordId" to e.id,
        "txId" to e.txId,
        "runCode" to e.runCode,
        "periodCode" to e.periodCode,
        "memberId" to e.memberId,
        "transactionType" to e.transactionType,
        "amount" to e.amount,
        "date" to e.date,
        "dateTime" to e.dateTime,
        "userId" to e.userId,
        "userName" to e.userName,
        "description" to e.description,
        "approvalStatus" to e.approvalStatus,
        "auditHistory" to e.auditHistory,
        "syncStatus" to e.syncStatus,
        "isDeleted" to e.isDeleted,
        "timestamp" to e.timestamp
    )

    fun pdLedgerFromMap(map: Map<String, Any>): ProfitLedgerEntryEntity? {
        val code = (map["txId"] as? String)?.trim()?.ifBlank { null } ?: return null
        return ProfitLedgerEntryEntity(
            id = extractRecordId(map),
            txId = code,
            runCode = (map["runCode"] as? String) ?: "",
            periodCode = (map["periodCode"] as? String) ?: "",
            memberId = (map["memberId"] as? String) ?: "",
            transactionType = (map["transactionType"] as? String) ?: "EVENT",
            amount = (map["amount"] as? Number)?.toDouble() ?: 0.0,
            date = (map["date"] as? String) ?: SecurityUtils.currentDateString(),
            dateTime = (map["dateTime"] as? String) ?: "",
            userId = (map["userId"] as? String) ?: "",
            userName = (map["userName"] as? String) ?: "",
            description = (map["description"] as? String) ?: "",
            approvalStatus = (map["approvalStatus"] as? String) ?: ProfitDistributionConstants.STATUS_APPROVED,
            auditHistory = (map["auditHistory"] as? String) ?: "",
            syncStatus = ProfitDistributionConstants.SYNC_SYNCED,
            isDeleted = (map["isDeleted"] as? Boolean) ?: false,
            timestamp = (map["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }

    fun pdApprovalKey(a: DistributionApprovalEntity): String =
        RsgSyncConstants.sanitizeId(a.approvalCode.trim().uppercase()).take(48)

    fun pdApprovalToMap(a: DistributionApprovalEntity): Map<String, Any> = mapOf(
        "recordId" to a.id,
        "approvalCode" to a.approvalCode,
        "runCode" to a.runCode,
        "targetType" to a.targetType,
        "targetCode" to a.targetCode,
        "stage" to a.stage,
        "decision" to a.decision,
        "actorMemberId" to a.actorMemberId,
        "actorName" to a.actorName,
        "actorRole" to a.actorRole,
        "remarks" to a.remarks,
        "dateTime" to a.dateTime,
        "syncStatus" to a.syncStatus,
        "timestamp" to a.timestamp
    )

    fun pdApprovalFromMap(map: Map<String, Any>): DistributionApprovalEntity? {
        val code = (map["approvalCode"] as? String)?.trim()?.ifBlank { null } ?: return null
        return DistributionApprovalEntity(
            id = extractRecordId(map),
            approvalCode = code,
            runCode = (map["runCode"] as? String) ?: "",
            targetType = (map["targetType"] as? String) ?: "DISTRIBUTION_RUN",
            targetCode = (map["targetCode"] as? String) ?: "",
            stage = (map["stage"] as? String) ?: ProfitDistributionConstants.STAGE_APPROVED,
            decision = (map["decision"] as? String) ?: "APPROVED",
            actorMemberId = (map["actorMemberId"] as? String) ?: "",
            actorName = (map["actorName"] as? String) ?: "",
            actorRole = (map["actorRole"] as? String) ?: "",
            remarks = (map["remarks"] as? String) ?: "",
            dateTime = (map["dateTime"] as? String) ?: "",
            syncStatus = ProfitDistributionConstants.SYNC_SYNCED,
            timestamp = (map["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }
}

object RsgSyncNormalizer {

    private fun allocateUniquePositiveId(preferredId: Long, usedIds: MutableSet<Long>): Long {
        if (preferredId > 0L && usedIds.add(preferredId)) {
            return preferredId
        }
        var candidate = RsgSyncConstants.nextUniqueRecordId()
        while (!usedIds.add(candidate)) {
            candidate = RsgSyncConstants.nextUniqueRecordId()
        }
        return candidate
    }

    fun normalizeMembers(members: List<MemberEntity>): List<MemberEntity> {
        val deduped = LinkedHashMap<String, MemberEntity>()
        members.forEach { member ->
            val key = member.memberId.trim().uppercase()
            if (key.isNotBlank()) {
                val clean = member.copy(
                    memberId = member.memberId.trim(),
                    username = member.username.trim().removePrefix("@").trim().ifBlank { key.lowercase() },
                    email = member.email.trim(),
                    mobile = member.mobile.trim()
                )
                deduped[key] = clean
            }
        }
        val usedIds = HashSet<Long>()
        return deduped.values.map { m ->
            val uniqueId = allocateUniquePositiveId(m.id, usedIds)
            if (uniqueId == m.id) m else m.copy(id = uniqueId)
        }
    }

    fun normalizeFunds(funds: List<FundContributionEntity>): List<FundContributionEntity> {
        val usedIds = HashSet<Long>()
        return funds.map { f ->
            val uniqueId = allocateUniquePositiveId(f.id, usedIds)
            if (uniqueId == f.id) f else f.copy(id = uniqueId)
        }
    }

    fun normalizeInvestments(investments: List<InvestmentEntity>): List<InvestmentEntity> {
        val deduped = LinkedHashMap<String, InvestmentEntity>()
        investments.forEach { inv ->
            val key = inv.projectCode.trim().uppercase().ifBlank { "INV-${inv.id}-${inv.timestamp}" }
            deduped[key] = inv
        }
        val usedIds = HashSet<Long>()
        return deduped.values.map { inv ->
            val uniqueId = allocateUniquePositiveId(inv.id, usedIds)
            if (uniqueId == inv.id) inv else inv.copy(id = uniqueId)
        }
    }

    fun normalizeCashEntries(cash: List<CashEntryEntity>): List<CashEntryEntity> {
        val usedIds = HashSet<Long>()
        return cash.map { c ->
            val uniqueId = allocateUniquePositiveId(c.id, usedIds)
            if (uniqueId == c.id) c else c.copy(id = uniqueId)
        }
    }

    fun normalizeExpenses(expenses: List<ExpenseEntity>): List<ExpenseEntity> {
        val usedIds = HashSet<Long>()
        return expenses.map { e ->
            val uniqueId = allocateUniquePositiveId(e.id, usedIds)
            if (uniqueId == e.id) e else e.copy(id = uniqueId)
        }
    }

    fun normalizeNotices(notices: List<NoticeEntity>): List<NoticeEntity> {
        val usedIds = HashSet<Long>()
        return notices.map { n ->
            val uniqueId = allocateUniquePositiveId(n.id, usedIds)
            if (uniqueId == n.id) n else n.copy(id = uniqueId)
        }
    }

    fun normalizeDocuments(documents: List<GroupDocumentEntity>): List<GroupDocumentEntity> {
        val deduped = LinkedHashMap<String, GroupDocumentEntity>()
        documents.forEach { d ->
            val key = d.documentCode.trim().uppercase().ifBlank { "DOC-${d.id}-${d.timestamp}" }
            deduped[key] = d
        }
        val usedIds = HashSet<Long>()
        return deduped.values.map { d ->
            val uniqueId = allocateUniquePositiveId(d.id, usedIds)
            if (uniqueId == d.id) d else d.copy(id = uniqueId)
        }
    }

    fun normalizeAuditLogs(logs: List<AuditLogEntity>): List<AuditLogEntity> {
        val usedIds = HashSet<Long>()
        return logs.map { l ->
            val uniqueId = allocateUniquePositiveId(l.id, usedIds)
            if (uniqueId == l.id) l else l.copy(id = uniqueId)
        }
    }

    fun normalizeCaretakers(items: List<LivestockCaretakerEntity>): List<LivestockCaretakerEntity> {
        val deduped = LinkedHashMap<String, LivestockCaretakerEntity>()
        items.forEach { c ->
            val key = c.caretakerCode.trim().uppercase().ifBlank { "CT-${c.id}-${c.timestamp}" }
            deduped[key] = c
        }
        val usedIds = HashSet<Long>()
        return deduped.values.map { c ->
            val uniqueId = allocateUniquePositiveId(c.id, usedIds)
            if (uniqueId == c.id) c else c.copy(id = uniqueId)
        }
    }

    fun normalizeAnimals(items: List<LivestockAnimalEntity>): List<LivestockAnimalEntity> {
        val deduped = LinkedHashMap<String, LivestockAnimalEntity>()
        items.forEach { a ->
            val key = a.animalCode.trim().uppercase().ifBlank { "LV-${a.id}-${a.timestamp}" }
            deduped[key] = a
        }
        val usedIds = HashSet<Long>()
        return deduped.values.map { a ->
            val uniqueId = allocateUniquePositiveId(a.id, usedIds)
            if (uniqueId == a.id) a else a.copy(id = uniqueId)
        }
    }

    fun normalizeAgreements(items: List<LivestockAgreementEntity>): List<LivestockAgreementEntity> {
        val deduped = LinkedHashMap<String, LivestockAgreementEntity>()
        items.forEach { agr ->
            val key = agr.agreementCode.trim().uppercase().ifBlank { "AGR-${agr.id}-${agr.timestamp}" }
            deduped[key] = agr
        }
        val usedIds = HashSet<Long>()
        return deduped.values.map { agr ->
            val uniqueId = allocateUniquePositiveId(agr.id, usedIds)
            if (uniqueId == agr.id) agr else agr.copy(id = uniqueId)
        }
    }

    fun normalizeHealthRecords(items: List<LivestockHealthRecordEntity>): List<LivestockHealthRecordEntity> {
        val deduped = LinkedHashMap<String, LivestockHealthRecordEntity>()
        items.forEach { h ->
            val key = h.recordCode.trim().uppercase().ifBlank { "HL-${h.id}-${h.timestamp}" }
            deduped[key] = h
        }
        val usedIds = HashSet<Long>()
        return deduped.values.map { h ->
            val uniqueId = allocateUniquePositiveId(h.id, usedIds)
            if (uniqueId == h.id) h else h.copy(id = uniqueId)
        }
    }

    fun normalizeLivestockExpenses(items: List<LivestockExpenseEntity>): List<LivestockExpenseEntity> {
        val deduped = LinkedHashMap<String, LivestockExpenseEntity>()
        items.forEach { e ->
            val key = e.expenseCode.trim().uppercase().ifBlank { "LVE-${e.id}-${e.timestamp}" }
            deduped[key] = e
        }
        val usedIds = HashSet<Long>()
        return deduped.values.map { e ->
            val uniqueId = allocateUniquePositiveId(e.id, usedIds)
            if (uniqueId == e.id) e else e.copy(id = uniqueId)
        }
    }

    fun normalizeLivestockSales(items: List<LivestockSaleEntity>): List<LivestockSaleEntity> {
        val deduped = LinkedHashMap<String, LivestockSaleEntity>()
        items.forEach { s ->
            val key = s.saleCode.trim().uppercase().ifBlank { "LVS-${s.id}-${s.timestamp}" }
            deduped[key] = s
        }
        val usedIds = HashSet<Long>()
        return deduped.values.map { s ->
            val uniqueId = allocateUniquePositiveId(s.id, usedIds)
            if (uniqueId == s.id) s else s.copy(id = uniqueId)
        }
    }

    fun normalizeProfitDistributions(items: List<LivestockProfitDistributionEntity>): List<LivestockProfitDistributionEntity> {
        val deduped = LinkedHashMap<String, LivestockProfitDistributionEntity>()
        items.forEach { d ->
            val key = d.distributionCode.trim().uppercase().ifBlank { "LVP-${d.id}-${d.timestamp}" }
            deduped[key] = d
        }
        val usedIds = HashSet<Long>()
        return deduped.values.map { d ->
            val uniqueId = allocateUniquePositiveId(d.id, usedIds)
            if (uniqueId == d.id) d else d.copy(id = uniqueId)
        }
    }

    fun normalizeLivestockHistory(items: List<LivestockHistoryLogEntity>): List<LivestockHistoryLogEntity> {
        val deduped = LinkedHashMap<String, LivestockHistoryLogEntity>()
        items.forEach { h ->
            val key = h.historyCode.trim().uppercase().ifBlank { "LVH-${h.id}-${h.timestamp}" }
            deduped[key] = h
        }
        val usedIds = HashSet<Long>()
        return deduped.values.map { h ->
            val uniqueId = allocateUniquePositiveId(h.id, usedIds)
            if (uniqueId == h.id) h else h.copy(id = uniqueId)
        }
    }

    fun normalizePdRuns(items: List<ProfitDistributionRunEntity>): List<ProfitDistributionRunEntity> {
        val deduped = LinkedHashMap<String, ProfitDistributionRunEntity>()
        items.forEach { r ->
            val key = r.runCode.trim().uppercase().ifBlank { "PDF-${r.id}-${r.timestamp}" }
            deduped[key] = r
        }
        val usedIds = HashSet<Long>()
        return deduped.values.map { r ->
            val uniqueId = allocateUniquePositiveId(r.id, usedIds)
            if (uniqueId == r.id) r else r.copy(id = uniqueId)
        }
    }

    fun normalizePdStatements(items: List<ShareholderStatementEntity>): List<ShareholderStatementEntity> {
        val deduped = LinkedHashMap<String, ShareholderStatementEntity>()
        items.forEach { s ->
            val key = "${s.runCode.trim().uppercase()}__${s.memberId.trim().uppercase()}"
            if (s.runCode.isNotBlank() && s.memberId.isNotBlank()) {
                deduped[key] = s
            }
        }
        val usedIds = HashSet<Long>()
        return deduped.values.map { s ->
            val uniqueId = allocateUniquePositiveId(s.id, usedIds)
            if (uniqueId == s.id) s else s.copy(id = uniqueId)
        }
    }

    fun normalizePdPayments(items: List<ProfitPaymentEntity>): List<ProfitPaymentEntity> {
        val deduped = LinkedHashMap<String, ProfitPaymentEntity>()
        items.forEach { p ->
            val key = p.paymentCode.trim().uppercase().ifBlank { "PDP-${p.id}-${p.timestamp}" }
            deduped[key] = p
        }
        val usedIds = HashSet<Long>()
        return deduped.values.map { p ->
            val uniqueId = allocateUniquePositiveId(p.id, usedIds)
            if (uniqueId == p.id) p else p.copy(id = uniqueId)
        }
    }

    fun normalizePdGroupLedger(items: List<GroupLedgerEntity>): List<GroupLedgerEntity> {
        val deduped = LinkedHashMap<String, GroupLedgerEntity>()
        items.forEach { g ->
            val key = g.txCode.trim().uppercase().ifBlank { "PDG-${g.id}-${g.timestamp}" }
            deduped[key] = g
        }
        val usedIds = HashSet<Long>()
        return deduped.values.map { g ->
            val uniqueId = allocateUniquePositiveId(g.id, usedIds)
            if (uniqueId == g.id) g else g.copy(id = uniqueId)
        }
    }

    fun normalizePdWelfareLedger(items: List<WelfareLedgerEntity>): List<WelfareLedgerEntity> {
        val deduped = LinkedHashMap<String, WelfareLedgerEntity>()
        items.forEach { w ->
            val key = w.txCode.trim().uppercase().ifBlank { "PDW-${w.id}-${w.timestamp}" }
            deduped[key] = w
        }
        val usedIds = HashSet<Long>()
        return deduped.values.map { w ->
            val uniqueId = allocateUniquePositiveId(w.id, usedIds)
            if (uniqueId == w.id) w else w.copy(id = uniqueId)
        }
    }

    fun normalizePdPeriods(items: List<ProfitPeriodEntity>): List<ProfitPeriodEntity> {
        val deduped = LinkedHashMap<String, ProfitPeriodEntity>()
        items.forEach { p ->
            val key = p.periodCode.trim().uppercase().ifBlank { "PER-${p.id}-${p.timestamp}" }
            deduped[key] = p
        }
        val usedIds = HashSet<Long>()
        return deduped.values.map { p ->
            val uniqueId = allocateUniquePositiveId(p.id, usedIds)
            if (uniqueId == p.id) p else p.copy(id = uniqueId)
        }
    }

    fun normalizePdLedger(items: List<ProfitLedgerEntryEntity>): List<ProfitLedgerEntryEntity> {
        val deduped = LinkedHashMap<String, ProfitLedgerEntryEntity>()
        items.forEach { e ->
            val key = e.txId.trim().uppercase().ifBlank { "PDL-${e.id}-${e.timestamp}" }
            deduped[key] = e
        }
        val usedIds = HashSet<Long>()
        return deduped.values.map { e ->
            val uniqueId = allocateUniquePositiveId(e.id, usedIds)
            if (uniqueId == e.id) e else e.copy(id = uniqueId)
        }
    }

    fun normalizePdApprovals(items: List<DistributionApprovalEntity>): List<DistributionApprovalEntity> {
        val deduped = LinkedHashMap<String, DistributionApprovalEntity>()
        items.forEach { a ->
            val key = a.approvalCode.trim().uppercase().ifBlank { "PDA-${a.id}-${a.timestamp}" }
            deduped[key] = a
        }
        val usedIds = HashSet<Long>()
        return deduped.values.map { a ->
            val uniqueId = allocateUniquePositiveId(a.id, usedIds)
            if (uniqueId == a.id) a else a.copy(id = uniqueId)
        }
    }
}

object RsgPdSyncMergeHelper {

    private fun isUnsyncedOrConflicted(syncStatus: String): Boolean {
        return syncStatus == ProfitDistributionConstants.SYNC_PENDING ||
            syncStatus == ProfitDistributionConstants.SYNC_CONFLICT
    }

    fun mergeRuns(
        local: List<ProfitDistributionRunEntity>,
        remote: List<ProfitDistributionRunEntity>
    ): List<ProfitDistributionRunEntity> {
        if (remote.isEmpty() && local.isNotEmpty()) {
            return RsgSyncNormalizer.normalizePdRuns(
                local.map {
                    if (it.syncStatus == ProfitDistributionConstants.SYNC_SYNCED) {
                        it.copy(syncStatus = ProfitDistributionConstants.SYNC_PENDING)
                    } else it
                }
            )
        }
        val localByKey = local.associateBy { it.runCode.trim().uppercase() }
        val mergedByKey = LinkedHashMap<String, ProfitDistributionRunEntity>()

        remote.forEach { r ->
            val key = r.runCode.trim().uppercase()
            val l = localByKey[key]
            val resolved = if (l != null && isUnsyncedOrConflicted(l.syncStatus)) {
                val diverges = l.approvalStatus != r.approvalStatus ||
                    l.workflowStage != r.workflowStage ||
                    kotlin.math.abs(l.netDistributableProfit - r.netDistributableProfit) > 0.01
                when {
                    diverges && l.timestamp >= r.timestamp -> r.copy(
                        syncStatus = ProfitDistributionConstants.SYNC_CONFLICT,
                        adjustmentNote = listOfNotNull(
                            r.adjustmentNote.takeIf { it.isNotBlank() },
                            "[Sync Conflict: local offline stage ${l.workflowStage} vs remote ${r.workflowStage}]"
                        ).joinToString(" | ")
                    )
                    diverges -> r.copy(syncStatus = ProfitDistributionConstants.SYNC_CONFLICT)
                    else -> r
                }
            } else {
                r
            }
            mergedByKey[key] = resolved
        }

        local.forEach { l ->
            val key = l.runCode.trim().uppercase()
            if (key !in mergedByKey && isUnsyncedOrConflicted(l.syncStatus)) {
                mergedByKey[key] = l
            }
        }
        return RsgSyncNormalizer.normalizePdRuns(mergedByKey.values.toList())
    }

    fun mergeStatements(
        local: List<ShareholderStatementEntity>,
        remote: List<ShareholderStatementEntity>
    ): List<ShareholderStatementEntity> {
        if (remote.isEmpty() && local.isNotEmpty()) {
            return RsgSyncNormalizer.normalizePdStatements(
                local.map {
                    if (it.syncStatus == ProfitDistributionConstants.SYNC_SYNCED) {
                        it.copy(syncStatus = ProfitDistributionConstants.SYNC_PENDING)
                    } else it
                }
            )
        }
        val mergedByKey = LinkedHashMap<String, ShareholderStatementEntity>()
        val localByKey = local.associateBy { "${it.runCode.trim().uppercase()}__${it.memberId.trim().uppercase()}" }
        remote.forEach { r ->
            val key = "${r.runCode.trim().uppercase()}__${r.memberId.trim().uppercase()}"
            val l = localByKey[key]
            val resolved = if (l != null && isUnsyncedOrConflicted(l.syncStatus) && l.timestamp > r.timestamp) l else r
            mergedByKey[key] = resolved
        }
        local.forEach { l ->
            val key = "${l.runCode.trim().uppercase()}__${l.memberId.trim().uppercase()}"
            if (key !in mergedByKey && isUnsyncedOrConflicted(l.syncStatus)) {
                mergedByKey[key] = l
            }
        }
        return RsgSyncNormalizer.normalizePdStatements(mergedByKey.values.toList())
    }

    fun mergePayments(
        local: List<ProfitPaymentEntity>,
        remote: List<ProfitPaymentEntity>
    ): List<ProfitPaymentEntity> {
        if (remote.isEmpty() && local.isNotEmpty()) {
            return RsgSyncNormalizer.normalizePdPayments(
                local.map {
                    if (it.syncStatus == ProfitDistributionConstants.SYNC_SYNCED) {
                        it.copy(syncStatus = ProfitDistributionConstants.SYNC_PENDING)
                    } else it
                }
            )
        }
        val localByKey = local.associateBy { it.paymentCode.trim().uppercase() }
        val mergedByKey = LinkedHashMap<String, ProfitPaymentEntity>()
        remote.forEach { r ->
            val key = r.paymentCode.trim().uppercase()
            val l = localByKey[key]
            val resolved = if (l != null && isUnsyncedOrConflicted(l.syncStatus) && l.approvalStatus != r.approvalStatus) {
                r.copy(syncStatus = ProfitDistributionConstants.SYNC_CONFLICT)
            } else {
                r
            }
            mergedByKey[key] = resolved
        }
        local.forEach { l ->
            val key = l.paymentCode.trim().uppercase()
            if (key !in mergedByKey && isUnsyncedOrConflicted(l.syncStatus)) {
                mergedByKey[key] = l
            }
        }
        return RsgSyncNormalizer.normalizePdPayments(mergedByKey.values.toList())
    }

    fun mergeGroupLedger(
        local: List<GroupLedgerEntity>,
        remote: List<GroupLedgerEntity>
    ): List<GroupLedgerEntity> {
        if (remote.isEmpty() && local.isNotEmpty()) {
            return RsgSyncNormalizer.normalizePdGroupLedger(
                local.map {
                    if (it.syncStatus == ProfitDistributionConstants.SYNC_SYNCED) {
                        it.copy(syncStatus = ProfitDistributionConstants.SYNC_PENDING)
                    } else it
                }
            )
        }
        val localByKey = local.associateBy { it.txCode.trim().uppercase() }
        val mergedByKey = LinkedHashMap<String, GroupLedgerEntity>()
        remote.forEach { r ->
            val key = r.txCode.trim().uppercase()
            val l = localByKey[key]
            val resolved = if (l != null && isUnsyncedOrConflicted(l.syncStatus) && l.timestamp > r.timestamp) l else r
            mergedByKey[key] = resolved
        }
        local.forEach { l ->
            val key = l.txCode.trim().uppercase()
            if (key !in mergedByKey && isUnsyncedOrConflicted(l.syncStatus)) {
                mergedByKey[key] = l
            }
        }
        return RsgSyncNormalizer.normalizePdGroupLedger(mergedByKey.values.toList())
    }

    fun mergeWelfareLedger(
        local: List<WelfareLedgerEntity>,
        remote: List<WelfareLedgerEntity>
    ): List<WelfareLedgerEntity> {
        if (remote.isEmpty() && local.isNotEmpty()) {
            return RsgSyncNormalizer.normalizePdWelfareLedger(
                local.map {
                    if (it.syncStatus == ProfitDistributionConstants.SYNC_SYNCED) {
                        it.copy(syncStatus = ProfitDistributionConstants.SYNC_PENDING)
                    } else it
                }
            )
        }
        val localByKey = local.associateBy { it.txCode.trim().uppercase() }
        val mergedByKey = LinkedHashMap<String, WelfareLedgerEntity>()
        remote.forEach { r ->
            val key = r.txCode.trim().uppercase()
            val l = localByKey[key]
            val resolved = if (l != null && isUnsyncedOrConflicted(l.syncStatus) && l.timestamp > r.timestamp) l else r
            mergedByKey[key] = resolved
        }
        local.forEach { l ->
            val key = l.txCode.trim().uppercase()
            if (key !in mergedByKey && isUnsyncedOrConflicted(l.syncStatus)) {
                mergedByKey[key] = l
            }
        }
        return RsgSyncNormalizer.normalizePdWelfareLedger(mergedByKey.values.toList())
    }

    fun mergePeriods(
        local: List<ProfitPeriodEntity>,
        remote: List<ProfitPeriodEntity>
    ): List<ProfitPeriodEntity> {
        if (remote.isEmpty() && local.isNotEmpty()) {
            return RsgSyncNormalizer.normalizePdPeriods(
                local.map {
                    if (it.syncStatus == ProfitDistributionConstants.SYNC_SYNCED) {
                        it.copy(syncStatus = ProfitDistributionConstants.SYNC_PENDING)
                    } else it
                }
            )
        }
        val localByKey = local.associateBy { it.periodCode.trim().uppercase() }
        val mergedByKey = LinkedHashMap<String, ProfitPeriodEntity>()
        remote.forEach { r ->
            val key = r.periodCode.trim().uppercase()
            val l = localByKey[key]
            val resolved = if (l != null && isUnsyncedOrConflicted(l.syncStatus) && l.timestamp > r.timestamp) l else r
            mergedByKey[key] = resolved
        }
        local.forEach { l ->
            val key = l.periodCode.trim().uppercase()
            if (key !in mergedByKey && isUnsyncedOrConflicted(l.syncStatus)) {
                mergedByKey[key] = l
            }
        }
        return RsgSyncNormalizer.normalizePdPeriods(mergedByKey.values.toList())
    }

    fun mergeLedger(
        local: List<ProfitLedgerEntryEntity>,
        remote: List<ProfitLedgerEntryEntity>
    ): List<ProfitLedgerEntryEntity> {
        if (remote.isEmpty() && local.isNotEmpty()) {
            return RsgSyncNormalizer.normalizePdLedger(
                local.map {
                    if (it.syncStatus == ProfitDistributionConstants.SYNC_SYNCED) {
                        it.copy(syncStatus = ProfitDistributionConstants.SYNC_PENDING)
                    } else it
                }
            )
        }
        val mergedByKey = LinkedHashMap<String, ProfitLedgerEntryEntity>()
        remote.forEach { r -> mergedByKey[r.txId.trim().uppercase()] = r }
        local.forEach { l ->
            val key = l.txId.trim().uppercase()
            if (key !in mergedByKey && isUnsyncedOrConflicted(l.syncStatus)) {
                mergedByKey[key] = l
            }
        }
        return RsgSyncNormalizer.normalizePdLedger(mergedByKey.values.toList())
    }

    fun mergeApprovals(
        local: List<DistributionApprovalEntity>,
        remote: List<DistributionApprovalEntity>
    ): List<DistributionApprovalEntity> {
        if (remote.isEmpty() && local.isNotEmpty()) {
            return RsgSyncNormalizer.normalizePdApprovals(
                local.map {
                    if (it.syncStatus == ProfitDistributionConstants.SYNC_SYNCED) {
                        it.copy(syncStatus = ProfitDistributionConstants.SYNC_PENDING)
                    } else it
                }
            )
        }
        val mergedByKey = LinkedHashMap<String, DistributionApprovalEntity>()
        remote.forEach { r -> mergedByKey[r.approvalCode.trim().uppercase()] = r }
        local.forEach { l ->
            val key = l.approvalCode.trim().uppercase()
            if (key !in mergedByKey && isUnsyncedOrConflicted(l.syncStatus)) {
                mergedByKey[key] = l
            }
        }
        return RsgSyncNormalizer.normalizePdApprovals(mergedByKey.values.toList())
    }
}

