package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

enum class CloudPullStatus {
    PULLED_NEW_DATA,
    ALREADY_UP_TO_DATE,
    REMOTE_EMPTY,
    NETWORK_ERROR
}

object RsgCloudSyncManager {

    private val syncMutex = Mutex()

    fun isEndpointConfigured(endpoint: String): Boolean {
        val trimmed = endpoint.trim()
        return trimmed.startsWith("https://", ignoreCase = true) ||
                trimmed.startsWith("http://", ignoreCase = true)
    }

    private fun isCustomHttpUrl(endpoint: String): Boolean = isEndpointConfigured(endpoint)

    private fun optNullableBoolean(obj: JSONObject, key: String): Boolean? {
        return if (obj.has(key) && !obj.isNull(key)) obj.optBoolean(key) else null
    }

    private fun normalizeCustomUrl(customEndpoint: String): String {
        val trimmed = customEndpoint.trim()
        if (trimmed.contains("firebaseio.com") || trimmed.contains("firebasedatabase.app")) {
            return if (trimmed.endsWith(".json")) {
                trimmed
            } else {
                "${trimmed.trimEnd('/')}/rsg_business_manager_sync.json"
            }
        }
        return trimmed
    }

    suspend fun exportDatabaseToJsonString(
        dao: RsgDao,
        syncTimestamp: Long,
        maxAuditLogs: Int = 100,
        livestockDao: LivestockDao? = null,
        profitDistributionDao: ProfitDistributionDao? = null
    ): String = withContext(Dispatchers.IO) {
        val settings = dao.getAppSettingsOnce() ?: AppSettingsEntity()
        val members = dao.getAllMembersOnce()
        val funds = dao.getAllFundContributionsOnce()
        val investments = dao.getAllInvestmentsOnce()
        val cash = dao.getAllCashEntriesOnce()
        val expenses = dao.getAllExpensesOnce()
        val notices = dao.getAllNoticesOnce()
        val documents = dao.getAllGroupDocumentsOnce()
        val logs = dao.getAllAuditLogsOnce()

        val root = JSONObject()
        root.put("app", "RSG Business Manager")
        root.put("organization", "Rising Star Group")
        root.put("syncTimestamp", syncTimestamp)

        // Shared global settings & dynamic role permissions
        val settingsObj = JSONObject().apply {
            put("noticeMarqueeEnabled", settings.noticeMarqueeEnabled)
            put("currencySymbol", settings.currencySymbol)
            put("loginProtectionEnabled", settings.loginProtectionEnabled)
            put("maxLoginAttempts", settings.maxLoginAttempts)
            put("sessionLockEnabled", settings.sessionLockEnabled)
            put("highGlowMode", settings.highGlowMode)
            put("memberAdminModulesCsv", settings.memberAdminModulesCsv)
            put("financeAdminModulesCsv", settings.financeAdminModulesCsv)
            put("memberModulesCsv", settings.memberModulesCsv)
            put("memberAdminCanManageMembers", settings.memberAdminCanManageMembers)
            put("memberAdminCanManageFinance", settings.memberAdminCanManageFinance)
            put("memberAdminCanManageNotices", settings.memberAdminCanManageNotices)
            put("financeAdminCanManageMembers", settings.financeAdminCanManageMembers)
            put("financeAdminCanManageFinance", settings.financeAdminCanManageFinance)
            put("financeAdminCanManageNotices", settings.financeAdminCanManageNotices)
            put("memberCanManageMembers", settings.memberCanManageMembers)
            put("memberCanManageFinance", settings.memberCanManageFinance)
            put("memberCanManageNotices", settings.memberCanManageNotices)
        }
        root.put("sharedSettings", settingsObj)

        val membersArr = JSONArray()
        members.forEach { m ->
            membersArr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("memberId", m.memberId)
                    put("username", m.username)
                    put("name", m.name)
                    put("mobile", m.mobile)
                    put("email", m.email)
                    put("role", m.role)
                    put("status", m.status)
                    put("passwordHash", m.passwordHash)
                    put("assignedPasswordPlain", m.assignedPasswordPlain)
                    put("appEntryPassword", m.appEntryPassword)
                    put("avatarColorHex", m.avatarColorHex)
                    put("photoPath", m.photoPath ?: "")
                    put("joinDate", m.joinDate)
                    put("customModulesCsv", m.customModulesCsv)
                    if (m.canManageMembersOverride != null) put("canManageMembersOverride", m.canManageMembersOverride)
                    if (m.canManageFinanceOverride != null) put("canManageFinanceOverride", m.canManageFinanceOverride)
                    if (m.canManageNoticesOverride != null) put("canManageNoticesOverride", m.canManageNoticesOverride)
                    if (m.canViewAuditLogOverride != null) put("canViewAuditLogOverride", m.canViewAuditLogOverride)
                    put("createdAt", m.createdAt)
                }
            )
        }
        root.put("members", membersArr)

        val fundsArr = JSONArray()
        funds.forEach { f ->
            fundsArr.put(
                JSONObject().apply {
                    put("id", f.id)
                    put("memberId", f.memberId)
                    put("memberName", f.memberName)
                    put("amount", f.amount)
                    put("date", f.date)
                    put("description", f.description)
                    put("addedBy", f.addedBy)
                    put("status", f.status)
                    put("timestamp", f.timestamp)
                }
            )
        }
        root.put("fundContributions", fundsArr)

        val invArr = JSONArray()
        investments.forEach { inv ->
            invArr.put(
                JSONObject().apply {
                    put("id", inv.id)
                    put("projectCode", inv.projectCode)
                    put("title", inv.title)
                    put("category", inv.category)
                    put("investedAmount", inv.investedAmount)
                    put("expectedReturnRate", inv.expectedReturnRate)
                    put("returnedAmount", inv.returnedAmount)
                    put("profitAmount", inv.profitAmount)
                    put("lossAmount", inv.lossAmount)
                    put("withdrawnAmount", inv.withdrawnAmount)
                    put("startDate", inv.startDate)
                    put("maturityDate", inv.maturityDate)
                    put("managedBy", inv.managedBy)
                    put("status", inv.status)
                    put("description", inv.description)
                    put("addedBy", inv.addedBy)
                    put("timestamp", inv.timestamp)
                }
            )
        }
        root.put("investments", invArr)

        val cashArr = JSONArray()
        cash.forEach { c ->
            cashArr.put(
                JSONObject().apply {
                    put("id", c.id)
                    put("type", c.type)
                    put("amount", c.amount)
                    put("date", c.date)
                    put("description", c.description)
                    put("addedBy", c.addedBy)
                    put("timestamp", c.timestamp)
                }
            )
        }
        root.put("cashEntries", cashArr)

        val expArr = JSONArray()
        expenses.forEach { e ->
            expArr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("category", e.category)
                    put("amount", e.amount)
                    put("date", e.date)
                    put("description", e.description)
                    put("addedBy", e.addedBy)
                    put("timestamp", e.timestamp)
                }
            )
        }
        root.put("expenses", expArr)

        val noticesArr = JSONArray()
        notices.forEach { n ->
            noticesArr.put(
                JSONObject().apply {
                    put("id", n.id)
                    put("title", n.title)
                    put("message", n.message)
                    put("date", n.date)
                    put("author", n.author)
                    put("authorRole", n.authorRole)
                    put("isPinned", n.isPinned)
                    put("timestamp", n.timestamp)
                }
            )
        }
        root.put("notices", noticesArr)

        val docsArr = JSONArray()
        documents.forEach { d ->
            docsArr.put(
                JSONObject().apply {
                    put("id", d.id)
                    put("documentCode", d.documentCode)
                    put("title", d.title)
                    put("category", d.category)
                    put("fileName", d.fileName)
                    put("fileSizeLabel", d.fileSizeLabel)
                    put("description", d.description)
                    // Include pdfBase64 if compact (<= 24000 chars) or when exporting full backup
                    if (maxAuditLogs >= 50 && d.pdfBase64.length <= 150000) {
                        put("pdfBase64", d.pdfBase64)
                    }
                    put("uploadDate", d.uploadDate)
                    put("uploadedBy", d.uploadedBy)
                    put("isImportant", d.isImportant)
                    put("timestamp", d.timestamp)
                }
            )
        }
        root.put("groupDocuments", docsArr)

        val logsArr = JSONArray()
        logs.take(maxAuditLogs).forEach { l ->
            logsArr.put(
                JSONObject().apply {
                    put("id", l.id)
                    put("user", l.user)
                    put("userRole", l.userRole)
                    put("action", l.action)
                    put("date", l.date)
                    put("time", l.time)
                    put("module", l.module)
                    put("details", l.details)
                    put("timestamp", l.timestamp)
                }
            )
        }
        root.put("auditLogs", logsArr)

        if (livestockDao != null) {
            val caretakersArr = JSONArray()
            livestockDao.getAllCaretakersOnce().forEach { c ->
                caretakersArr.put(JSONObject().apply {
                    put("id", c.id)
                    put("caretakerCode", c.caretakerCode)
                    put("name", c.name)
                    put("phone", c.phone)
                    put("address", c.address)
                    put("agreementDate", c.agreementDate)
                    put("responsibilities", c.responsibilities)
                    put("defaultProfitSharePercent", c.defaultProfitSharePercent)
                    put("status", c.status)
                    put("notes", c.notes)
                    put("createdBy", c.createdBy)
                    put("isDeleted", c.isDeleted)
                    put("deletedAt", c.deletedAt)
                    put("deletedBy", c.deletedBy)
                    put("timestamp", c.timestamp)
                })
            }
            root.put("livestockCaretakers", caretakersArr)

            val animalsArr = JSONArray()
            livestockDao.getAllAnimalsOnce().forEach { a ->
                animalsArr.put(JSONObject().apply {
                    put("id", a.id)
                    put("animalCode", a.animalCode)
                    put("category", a.category)
                    put("photoDataUri", a.photoDataUri ?: "")
                    put("breed", a.breed)
                    put("ageLabel", a.ageLabel)
                    put("gender", a.gender)
                    put("identifyingMarks", a.identifyingMarks)
                    put("purchaseDate", a.purchaseDate)
                    put("purchasePrice", a.purchasePrice)
                    put("sellerName", a.sellerName)
                    put("sellerPhone", a.sellerPhone)
                    put("sellerAddress", a.sellerAddress)
                    put("purchaseApprovalStatus", a.purchaseApprovalStatus)
                    put("purchaseVerifiedBy", a.purchaseVerifiedBy)
                    put("purchaseApprovedBy", a.purchaseApprovedBy)
                    put("purchasePostedKey", a.purchasePostedKey)
                    put("currentCaretakerCode", a.currentCaretakerCode)
                    put("currentCaretakerName", a.currentCaretakerName)
                    put("location", a.location)
                    put("ownershipOwner", a.ownershipOwner)
                    put("ownershipTransferRequestedTo", a.ownershipTransferRequestedTo)
                    put("ownershipTransferReason", a.ownershipTransferReason)
                    put("ownershipTransferApprovedBy", a.ownershipTransferApprovedBy)
                    put("status", a.status)
                    put("notes", a.notes)
                    put("createdBy", a.createdBy)
                    put("isDeleted", a.isDeleted)
                    put("deletedAt", a.deletedAt)
                    put("deletedBy", a.deletedBy)
                    put("timestamp", a.timestamp)
                })
            }
            root.put("livestockAnimals", animalsArr)

            val agreementsArr = JSONArray()
            livestockDao.getAllAgreementsOnce().forEach { agr ->
                agreementsArr.put(JSONObject().apply {
                    put("id", agr.id)
                    put("agreementCode", agr.agreementCode)
                    put("caretakerCode", agr.caretakerCode)
                    put("caretakerName", agr.caretakerName)
                    put("animalCodesCsv", agr.animalCodesCsv)
                    put("agreementDate", agr.agreementDate)
                    put("endDate", agr.endDate)
                    put("responsibilities", agr.responsibilities)
                    put("rsgSharePercent", agr.rsgSharePercent)
                    put("caretakerSharePercent", agr.caretakerSharePercent)
                    put("ownershipClause", agr.ownershipClause)
                    put("documentTitle", agr.documentTitle)
                    put("fileName", agr.fileName)
                    if (maxAuditLogs >= 50 && agr.pdfBase64.length <= 150000) {
                        put("pdfBase64", agr.pdfBase64)
                    }
                    put("approvalStatus", agr.approvalStatus)
                    put("approvedBy", agr.approvedBy)
                    put("createdBy", agr.createdBy)
                    put("isDeleted", agr.isDeleted)
                    put("deletedAt", agr.deletedAt)
                    put("deletedBy", agr.deletedBy)
                    put("timestamp", agr.timestamp)
                })
            }
            root.put("livestockAgreements", agreementsArr)

            val healthArr = JSONArray()
            livestockDao.getAllHealthRecordsOnce().forEach { h ->
                healthArr.put(JSONObject().apply {
                    put("id", h.id)
                    put("recordCode", h.recordCode)
                    put("animalCode", h.animalCode)
                    put("recordType", h.recordType)
                    put("date", h.date)
                    put("title", h.title)
                    put("vetOrClinic", h.vetOrClinic)
                    put("costHint", h.costHint)
                    put("nextDueDate", h.nextDueDate)
                    put("notes", h.notes)
                    put("recordedBy", h.recordedBy)
                    put("isDeleted", h.isDeleted)
                    put("deletedAt", h.deletedAt)
                    put("deletedBy", h.deletedBy)
                    put("timestamp", h.timestamp)
                })
            }
            root.put("livestockHealthRecords", healthArr)

            val lvExpArr = JSONArray()
            livestockDao.getAllLivestockExpensesOnce().forEach { e ->
                lvExpArr.put(JSONObject().apply {
                    put("id", e.id)
                    put("expenseCode", e.expenseCode)
                    put("animalCode", e.animalCode)
                    put("expenseDate", e.expenseDate)
                    put("category", e.category)
                    put("amount", e.amount)
                    put("description", e.description)
                    put("receiptPhotoDataUri", e.receiptPhotoDataUri ?: "")
                    put("createdBy", e.createdBy)
                    put("approvalStatus", e.approvalStatus)
                    put("verifiedBy", e.verifiedBy)
                    put("approvedBy", e.approvedBy)
                    put("postedTransactionKey", e.postedTransactionKey)
                    put("isDeleted", e.isDeleted)
                    put("deletedAt", e.deletedAt)
                    put("deletedBy", e.deletedBy)
                    put("timestamp", e.timestamp)
                })
            }
            root.put("livestockExpenses", lvExpArr)

            val lvSalesArr = JSONArray()
            livestockDao.getAllLivestockSalesOnce().forEach { s ->
                lvSalesArr.put(JSONObject().apply {
                    put("id", s.id)
                    put("saleCode", s.saleCode)
                    put("animalCode", s.animalCode)
                    put("saleDate", s.saleDate)
                    put("buyerName", s.buyerName)
                    put("buyerPhone", s.buyerPhone)
                    put("buyerAddress", s.buyerAddress)
                    put("salePrice", s.salePrice)
                    put("notes", s.notes)
                    put("createdBy", s.createdBy)
                    put("approvalStatus", s.approvalStatus)
                    put("verifiedBy", s.verifiedBy)
                    put("approvedBy", s.approvedBy)
                    put("postedTransactionKey", s.postedTransactionKey)
                    put("isDeleted", s.isDeleted)
                    put("deletedAt", s.deletedAt)
                    put("deletedBy", s.deletedBy)
                    put("timestamp", s.timestamp)
                })
            }
            root.put("livestockSales", lvSalesArr)

            val distArr = JSONArray()
            livestockDao.getAllProfitDistributionsOnce().forEach { d ->
                distArr.put(JSONObject().apply {
                    put("id", d.id)
                    put("distributionCode", d.distributionCode)
                    put("animalCode", d.animalCode)
                    put("saleCode", d.saleCode)
                    put("caretakerCode", d.caretakerCode)
                    put("caretakerName", d.caretakerName)
                    put("agreementCode", d.agreementCode)
                    put("salePrice", d.salePrice)
                    put("purchaseCost", d.purchaseCost)
                    put("approvedExpensesTotal", d.approvedExpensesTotal)
                    put("rsgCapitalReturned", d.rsgCapitalReturned)
                    put("netProfitOrLoss", d.netProfitOrLoss)
                    put("rsgSharePercent", d.rsgSharePercent)
                    put("caretakerSharePercent", d.caretakerSharePercent)
                    put("rsgProfitShare", d.rsgProfitShare)
                    put("caretakerProfitShare", d.caretakerProfitShare)
                    put("paidToCaretakerAmount", d.paidToCaretakerAmount)
                    put("unpaidToCaretakerAmount", d.unpaidToCaretakerAmount)
                    put("paymentStatus", d.paymentStatus)
                    put("approvalStatus", d.approvalStatus)
                    put("approvedBy", d.approvedBy)
                    put("paidDate", d.paidDate)
                    put("transactionId", d.transactionId)
                    put("receiptNumber", d.receiptNumber)
                    put("paidBy", d.paidBy)
                    put("paymentMethod", d.paymentMethod)
                    put("notes", d.notes)
                    put("postedTransactionKey", d.postedTransactionKey)
                    put("isDeleted", d.isDeleted)
                    put("deletedAt", d.deletedAt)
                    put("deletedBy", d.deletedBy)
                    put("timestamp", d.timestamp)
                })
            }
            root.put("livestockProfitDistributions", distArr)

            val lvHistArr = JSONArray()
            livestockDao.getAllLivestockHistoryLogsOnce().take(300).forEach { h ->
                lvHistArr.put(JSONObject().apply {
                    put("id", h.id)
                    put("historyCode", h.historyCode)
                    put("animalCode", h.animalCode)
                    put("date", h.date)
                    put("time", h.time)
                    put("eventType", h.eventType)
                    put("title", h.title)
                    put("details", h.details)
                    put("amountEffect", h.amountEffect)
                    put("actorName", h.actorName)
                    put("actorRole", h.actorRole)
                    put("timestamp", h.timestamp)
                })
            }
            root.put("livestockHistoryLogs", lvHistArr)
        }

        if (profitDistributionDao != null) {
            val pdRunsArr = JSONArray()
            profitDistributionDao.getAllDistributionRunsOnce().forEach { r ->
                pdRunsArr.put(JSONObject().apply {
                    put("id", r.id)
                    put("runCode", r.runCode)
                    put("title", r.title)
                    put("netDistributableProfit", r.netDistributableProfit)
                    put("groupAllocation", r.groupAllocation)
                    put("shareholderAllocation", r.shareholderAllocation)
                    put("welfareAllocation", r.welfareAllocation)
                    put("approvalStatus", r.approvalStatus)
                    put("approvedBy", r.approvedBy)
                    put("date", r.date)
                    put("createdBy", r.createdBy)
                    put("eligibleInvestmentBasis", r.eligibleInvestmentBasis)
                    put("adjustmentNote", r.adjustmentNote)
                    put("adjustedBy", r.adjustedBy)
                    put("periodCode", r.periodCode)
                    put("profitSource", r.profitSource)
                    put("workflowStage", r.workflowStage)
                    put("verifiedBy", r.verifiedBy)
                    put("syncStatus", r.syncStatus)
                    put("isDeleted", r.isDeleted)
                    put("deletedAt", r.deletedAt)
                    put("timestamp", r.timestamp)
                })
            }
            root.put("pdRuns", pdRunsArr)

            val pdStatementsArr = JSONArray()
            profitDistributionDao.getAllShareholderStatementsOnce().forEach { s ->
                pdStatementsArr.put(JSONObject().apply {
                    put("id", s.id)
                    put("runCode", s.runCode)
                    put("memberId", s.memberId)
                    put("memberName", s.memberName)
                    put("eligibleInvestment", s.eligibleInvestment)
                    put("investmentPercentage", s.investmentPercentage)
                    put("profitEntitlement", s.profitEntitlement)
                    put("adjustmentAmount", s.adjustmentAmount)
                    put("adjustmentReason", s.adjustmentReason)
                    put("totalPaid", s.totalPaid)
                    put("remainingPayable", s.remainingPayable)
                    put("paymentStatus", s.paymentStatus)
                    put("lastPaymentDate", s.lastPaymentDate)
                    put("syncStatus", s.syncStatus)
                    put("isDeleted", s.isDeleted)
                    put("timestamp", s.timestamp)
                })
            }
            root.put("pdShareholderStatements", pdStatementsArr)

            val pdPaymentsArr = JSONArray()
            profitDistributionDao.getAllProfitPaymentsOnce().forEach { p ->
                pdPaymentsArr.put(JSONObject().apply {
                    put("id", p.id)
                    put("paymentCode", p.paymentCode)
                    put("runCode", p.runCode)
                    put("memberId", p.memberId)
                    put("memberName", p.memberName)
                    put("amountPaid", p.amountPaid)
                    put("paymentDate", p.paymentDate)
                    put("paymentMethod", p.paymentMethod)
                    put("receiptNumber", p.receiptNumber)
                    put("transactionId", p.transactionId)
                    put("notes", p.notes)
                    put("paidBy", p.paidBy)
                    put("approvalStatus", p.approvalStatus)
                    put("approvedBy", p.approvedBy)
                    put("isAdjustment", p.isAdjustment)
                    put("adjustmentReason", p.adjustmentReason)
                    put("postedTransactionKey", p.postedTransactionKey)
                    put("syncStatus", p.syncStatus)
                    put("isDeleted", p.isDeleted)
                    put("timestamp", p.timestamp)
                })
            }
            root.put("pdPayments", pdPaymentsArr)

            val pdGroupLedgerArr = JSONArray()
            profitDistributionDao.getAllGroupLedgerEntriesOnce().forEach { g ->
                pdGroupLedgerArr.put(JSONObject().apply {
                    put("id", g.id)
                    put("txCode", g.txCode)
                    put("runCode", g.runCode)
                    put("type", g.type)
                    put("category", g.category)
                    put("amount", g.amount)
                    put("date", g.date)
                    put("description", g.description)
                    put("recipientOrTarget", g.recipientOrTarget)
                    put("documentRef", g.documentRef)
                    put("addedBy", g.addedBy)
                    put("approvalStatus", g.approvalStatus)
                    put("approvedBy", g.approvedBy)
                    put("isAdjustment", g.isAdjustment)
                    put("adjustmentReason", g.adjustmentReason)
                    put("syncStatus", g.syncStatus)
                    put("isDeleted", g.isDeleted)
                    put("timestamp", g.timestamp)
                })
            }
            root.put("pdGroupLedger", pdGroupLedgerArr)

            val pdWelfareLedgerArr = JSONArray()
            profitDistributionDao.getAllWelfareLedgerEntriesOnce().forEach { w ->
                pdWelfareLedgerArr.put(JSONObject().apply {
                    put("id", w.id)
                    put("txCode", w.txCode)
                    put("runCode", w.runCode)
                    put("type", w.type)
                    put("category", w.category)
                    put("amount", w.amount)
                    put("date", w.date)
                    put("description", w.description)
                    put("recipientName", w.recipientName)
                    put("documentRef", w.documentRef)
                    put("addedBy", w.addedBy)
                    put("approvalStatus", w.approvalStatus)
                    put("approvedBy", w.approvedBy)
                    put("isAdjustment", w.isAdjustment)
                    put("adjustmentReason", w.adjustmentReason)
                    put("syncStatus", w.syncStatus)
                    put("isDeleted", w.isDeleted)
                    put("timestamp", w.timestamp)
                })
            }
            root.put("pdWelfareLedger", pdWelfareLedgerArr)

            val pdPeriodsArr = JSONArray()
            profitDistributionDao.getAllPeriodsOnce().forEach { p ->
                pdPeriodsArr.put(JSONObject().apply {
                    put("id", p.id)
                    put("periodCode", p.periodCode)
                    put("title", p.title)
                    put("startDate", p.startDate)
                    put("endDate", p.endDate)
                    put("profitSource", p.profitSource)
                    put("verifiedNetProfit", p.verifiedNetProfit)
                    put("status", p.status)
                    put("verifiedBy", p.verifiedBy)
                    put("createdBy", p.createdBy)
                    put("syncStatus", p.syncStatus)
                    put("isDeleted", p.isDeleted)
                    put("timestamp", p.timestamp)
                })
            }
            root.put("pdPeriods", pdPeriodsArr)

            val pdLedgerArr = JSONArray()
            profitDistributionDao.getAllProfitLedgerEntriesOnce().take(500).forEach { e ->
                pdLedgerArr.put(JSONObject().apply {
                    put("id", e.id)
                    put("txId", e.txId)
                    put("runCode", e.runCode)
                    put("periodCode", e.periodCode)
                    put("memberId", e.memberId)
                    put("transactionType", e.transactionType)
                    put("amount", e.amount)
                    put("date", e.date)
                    put("dateTime", e.dateTime)
                    put("userId", e.userId)
                    put("userName", e.userName)
                    put("description", e.description)
                    put("approvalStatus", e.approvalStatus)
                    put("auditHistory", e.auditHistory)
                    put("syncStatus", e.syncStatus)
                    put("isDeleted", e.isDeleted)
                    put("timestamp", e.timestamp)
                })
            }
            root.put("pdLedger", pdLedgerArr)

            val pdApprovalsArr = JSONArray()
            profitDistributionDao.getAllDistributionApprovalsOnce().take(400).forEach { a ->
                pdApprovalsArr.put(JSONObject().apply {
                    put("id", a.id)
                    put("approvalCode", a.approvalCode)
                    put("runCode", a.runCode)
                    put("targetType", a.targetType)
                    put("targetCode", a.targetCode)
                    put("stage", a.stage)
                    put("decision", a.decision)
                    put("actorMemberId", a.actorMemberId)
                    put("actorName", a.actorName)
                    put("actorRole", a.actorRole)
                    put("remarks", a.remarks)
                    put("dateTime", a.dateTime)
                    put("syncStatus", a.syncStatus)
                    put("timestamp", a.timestamp)
                })
            }
            root.put("pdApprovals", pdApprovalsArr)
        }

        root.toString()
    }

    suspend fun importJsonStringIntoDatabase(
        dao: RsgDao,
        jsonString: String,
        forceImportEvenIfOlder: Boolean = false,
        livestockDao: LivestockDao? = null,
        profitDistributionDao: ProfitDistributionDao? = null
    ): CloudPullStatus = syncMutex.withLock {
        importJsonStringLocked(dao, jsonString, forceImportEvenIfOlder, livestockDao, profitDistributionDao)
    }

    private suspend fun importJsonStringLocked(
        dao: RsgDao,
        jsonString: String,
        forceImportEvenIfOlder: Boolean = false,
        livestockDao: LivestockDao? = null,
        profitDistributionDao: ProfitDistributionDao? = null
    ): CloudPullStatus = withContext(Dispatchers.IO) {
        try {
            val root = JSONObject(jsonString)
            val remoteTimestamp = root.optLong("syncTimestamp", 0L)
            val localSettings = dao.getAppSettingsOnce() ?: AppSettingsEntity()

            if (!forceImportEvenIfOlder && remoteTimestamp <= localSettings.lastSyncTimestamp) {
                return@withContext CloudPullStatus.ALREADY_UP_TO_DATE
            }

            val currentMembers = dao.getAllMembersOnce().associateBy { it.memberId.trim().uppercase() }

            val membersArr = root.optJSONArray("members") ?: return@withContext CloudPullStatus.NETWORK_ERROR
            if (membersArr.length() == 0) return@withContext CloudPullStatus.REMOTE_EMPTY

            val parsedMembers = mutableListOf<MemberEntity>()
            for (i in 0 until membersArr.length()) {
                val obj = membersArr.getJSONObject(i)
                val mId = obj.optString("memberId").trim()
                if (mId.isBlank()) continue
                val existingLocal = currentMembers[mId.uppercase()]
                parsedMembers.add(
                    MemberEntity(
                        id = obj.optLong("id", 0L).takeIf { it > 0L } ?: existingLocal?.id ?: 0L,
                        memberId = mId,
                        username = obj.optString("username", mId.lowercase()),
                        name = obj.optString("name", "Member"),
                        mobile = obj.optString("mobile", ""),
                        email = obj.optString("email", ""),
                        role = obj.optString("role", UserRole.MEMBER.name),
                        status = obj.optString("status", "ACTIVE"),
                        passwordHash = obj.optString("passwordHash").ifBlank {
                            existingLocal?.passwordHash ?: ""
                        },
                        assignedPasswordPlain = obj.optString("assignedPasswordPlain").ifBlank {
                            existingLocal?.assignedPasswordPlain ?: ""
                        },
                        appEntryPassword = if (obj.has("appEntryPassword") && !obj.isNull("appEntryPassword")) {
                            obj.optString("appEntryPassword", "")
                        } else {
                            existingLocal?.appEntryPassword ?: ""
                        },
                        avatarColorHex = obj.optString("avatarColorHex", "#06B6D4"),
                        photoPath = if (obj.has("photoPath") && !obj.isNull("photoPath")) {
                            obj.optString("photoPath", "").trim().ifBlank { null }
                        } else {
                            existingLocal?.photoPath
                        },
                        joinDate = obj.optString("joinDate", SecurityUtils.currentDateString()),
                        customModulesCsv = obj.optString("customModulesCsv", ""),
                        canManageMembersOverride = optNullableBoolean(obj, "canManageMembersOverride"),
                        canManageFinanceOverride = optNullableBoolean(obj, "canManageFinanceOverride"),
                        canManageNoticesOverride = optNullableBoolean(obj, "canManageNoticesOverride"),
                        canViewAuditLogOverride = optNullableBoolean(obj, "canViewAuditLogOverride"),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
            if (parsedMembers.isEmpty()) return@withContext CloudPullStatus.REMOTE_EMPTY

            val parsedFunds = mutableListOf<FundContributionEntity>()
            val fundsArr = root.optJSONArray("fundContributions")
            if (fundsArr != null) {
                for (i in 0 until fundsArr.length()) {
                    val obj = fundsArr.getJSONObject(i)
                    parsedFunds.add(
                        FundContributionEntity(
                            id = obj.optLong("id", 0L),
                            memberId = obj.optString("memberId"),
                            memberName = obj.optString("memberName"),
                            amount = obj.optDouble("amount", 0.0),
                            date = obj.optString("date"),
                            description = obj.optString("description"),
                            addedBy = obj.optString("addedBy", "Admin"),
                            status = obj.optString("status", "VERIFIED"),
                            timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                        )
                    )
                }
            }

            val parsedInvestments = mutableListOf<InvestmentEntity>()
            val invArr = root.optJSONArray("investments")
            if (invArr != null) {
                for (i in 0 until invArr.length()) {
                    val obj = invArr.getJSONObject(i)
                    val legacyRet = obj.optDouble("returnedAmount", 0.0)
                    val hasBreakdown = obj.has("profitAmount") || obj.has("withdrawnAmount") || obj.has("lossAmount")
                    val profitAmt = if (hasBreakdown) obj.optDouble("profitAmount", 0.0) else legacyRet
                    val lossAmt = obj.optDouble("lossAmount", 0.0)
                    val withdrawnAmt = obj.optDouble("withdrawnAmount", 0.0)
                    val resolvedReturn = if (hasBreakdown && (profitAmt > 0.0 || withdrawnAmt > 0.0)) {
                        profitAmt + withdrawnAmt
                    } else {
                        legacyRet
                    }
                    parsedInvestments.add(
                        InvestmentEntity(
                            id = obj.optLong("id", 0L),
                            projectCode = obj.optString("projectCode", "RSG-INV-%03d".format(i + 1)),
                            title = obj.optString("title", "Investment Project"),
                            category = obj.optString("category", "General"),
                            investedAmount = obj.optDouble("investedAmount", 0.0),
                            expectedReturnRate = obj.optDouble("expectedReturnRate", 15.0),
                            returnedAmount = resolvedReturn,
                            profitAmount = profitAmt,
                            lossAmount = lossAmt,
                            withdrawnAmount = withdrawnAmt,
                            startDate = obj.optString("startDate", SecurityUtils.currentDateString()),
                            maturityDate = obj.optString("maturityDate", ""),
                            managedBy = obj.optString("managedBy", "Admin"),
                            status = obj.optString("status", "ACTIVE"),
                            description = obj.optString("description", ""),
                            addedBy = obj.optString("addedBy", "Admin"),
                            timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                        )
                    )
                }
            } else {
                parsedInvestments.addAll(dao.getAllInvestmentsOnce())
            }

            val parsedCash = mutableListOf<CashEntryEntity>()
            val cashArr = root.optJSONArray("cashEntries")
            if (cashArr != null) {
                for (i in 0 until cashArr.length()) {
                    val obj = cashArr.getJSONObject(i)
                    parsedCash.add(
                        CashEntryEntity(
                            id = obj.optLong("id", 0L),
                            type = obj.optString("type", "CASH_IN"),
                            amount = obj.optDouble("amount", 0.0),
                            date = obj.optString("date"),
                            description = obj.optString("description"),
                            addedBy = obj.optString("addedBy", "Admin"),
                            timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                        )
                    )
                }
            }

            val parsedExpenses = mutableListOf<ExpenseEntity>()
            val expArr = root.optJSONArray("expenses")
            if (expArr != null) {
                for (i in 0 until expArr.length()) {
                    val obj = expArr.getJSONObject(i)
                    parsedExpenses.add(
                        ExpenseEntity(
                            id = obj.optLong("id", 0L),
                            category = obj.optString("category", "Miscellaneous"),
                            amount = obj.optDouble("amount", 0.0),
                            date = obj.optString("date"),
                            description = obj.optString("description"),
                            addedBy = obj.optString("addedBy", "Admin"),
                            timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                        )
                    )
                }
            }

            val parsedNotices = mutableListOf<NoticeEntity>()
            val noticesArr = root.optJSONArray("notices")
            if (noticesArr != null) {
                for (i in 0 until noticesArr.length()) {
                    val obj = noticesArr.getJSONObject(i)
                    parsedNotices.add(
                        NoticeEntity(
                            id = obj.optLong("id", 0L),
                            title = obj.optString("title"),
                            message = obj.optString("message"),
                            date = obj.optString("date"),
                            author = obj.optString("author", "Admin"),
                            authorRole = obj.optString("authorRole", "Admin"),
                            isPinned = obj.optBoolean("isPinned", false),
                            timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                        )
                    )
                }
            } else {
                parsedNotices.addAll(dao.getAllNoticesOnce())
            }

            val existingDocsByCode = dao.getAllGroupDocumentsOnce().associateBy { it.documentCode.trim().uppercase() }
            val parsedDocuments = mutableListOf<GroupDocumentEntity>()
            val docsArr = root.optJSONArray("groupDocuments")
            if (docsArr != null) {
                for (i in 0 until docsArr.length()) {
                    val obj = docsArr.getJSONObject(i)
                    val code = obj.optString("documentCode", "RSG-DOC-%03d".format(i + 1)).trim()
                    val localExisting = existingDocsByCode[code.uppercase()]
                    parsedDocuments.add(
                        GroupDocumentEntity(
                            id = obj.optLong("id", 0L).takeIf { it > 0L } ?: localExisting?.id ?: 0L,
                            documentCode = code,
                            title = obj.optString("title", "Group Document"),
                            category = obj.optString("category", "General Document"),
                            fileName = obj.optString("fileName", "${code}.pdf"),
                            fileSizeLabel = obj.optString("fileSizeLabel", "Official A4 PDF"),
                            description = obj.optString("description", ""),
                            localPdfPath = localExisting?.localPdfPath ?: "",
                            pdfBase64 = obj.optString("pdfBase64", "").ifBlank { localExisting?.pdfBase64 ?: "" },
                            uploadDate = obj.optString("uploadDate", SecurityUtils.currentDateString()),
                            uploadedBy = obj.optString("uploadedBy", "Admin"),
                            isImportant = obj.optBoolean("isImportant", false),
                            timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                        )
                    )
                }
            } else {
                parsedDocuments.addAll(dao.getAllGroupDocumentsOnce())
            }

            val parsedLogs = mutableListOf<AuditLogEntity>()
            val logsArr = root.optJSONArray("auditLogs")
            if (logsArr != null) {
                for (i in 0 until logsArr.length()) {
                    val obj = logsArr.getJSONObject(i)
                    parsedLogs.add(
                        AuditLogEntity(
                            id = obj.optLong("id", 0L),
                            user = obj.optString("user", "Admin"),
                            userRole = obj.optString("userRole", "Admin"),
                            action = obj.optString("action"),
                            date = obj.optString("date"),
                            time = obj.optString("time"),
                            module = obj.optString("module", "SYSTEM"),
                            details = obj.optString("details"),
                            timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                        )
                    )
                }
            } else {
                parsedLogs.addAll(dao.getAllAuditLogsOnce())
            }

            val sharedObj = root.optJSONObject("sharedSettings")
            val mergedSettings = if (sharedObj != null) {
                localSettings.copy(
                    noticeMarqueeEnabled = sharedObj.optBoolean("noticeMarqueeEnabled", localSettings.noticeMarqueeEnabled),
                    currencySymbol = sharedObj.optString("currencySymbol", localSettings.currencySymbol),
                    loginProtectionEnabled = sharedObj.optBoolean("loginProtectionEnabled", localSettings.loginProtectionEnabled),
                    maxLoginAttempts = sharedObj.optInt("maxLoginAttempts", localSettings.maxLoginAttempts),
                    sessionLockEnabled = sharedObj.optBoolean("sessionLockEnabled", localSettings.sessionLockEnabled),
                    highGlowMode = sharedObj.optBoolean("highGlowMode", localSettings.highGlowMode),
                    memberAdminModulesCsv = sharedObj.optString("memberAdminModulesCsv", localSettings.memberAdminModulesCsv),
                    financeAdminModulesCsv = sharedObj.optString("financeAdminModulesCsv", localSettings.financeAdminModulesCsv),
                    memberModulesCsv = sharedObj.optString("memberModulesCsv", localSettings.memberModulesCsv),
                    memberAdminCanManageMembers = sharedObj.optBoolean("memberAdminCanManageMembers", localSettings.memberAdminCanManageMembers),
                    memberAdminCanManageFinance = sharedObj.optBoolean("memberAdminCanManageFinance", localSettings.memberAdminCanManageFinance),
                    memberAdminCanManageNotices = sharedObj.optBoolean("memberAdminCanManageNotices", localSettings.memberAdminCanManageNotices),
                    financeAdminCanManageMembers = sharedObj.optBoolean("financeAdminCanManageMembers", localSettings.financeAdminCanManageMembers),
                    financeAdminCanManageFinance = sharedObj.optBoolean("financeAdminCanManageFinance", localSettings.financeAdminCanManageFinance),
                    financeAdminCanManageNotices = sharedObj.optBoolean("financeAdminCanManageNotices", localSettings.financeAdminCanManageNotices),
                    memberCanManageMembers = sharedObj.optBoolean("memberCanManageMembers", localSettings.memberCanManageMembers),
                    memberCanManageFinance = sharedObj.optBoolean("memberCanManageFinance", localSettings.memberCanManageFinance),
                    memberCanManageNotices = sharedObj.optBoolean("memberCanManageNotices", localSettings.memberCanManageNotices),
                    lastSyncTimestamp = remoteTimestamp
                )
            } else {
                localSettings.copy(lastSyncTimestamp = remoteTimestamp)
            }

            dao.replaceAllSyncedData(
                members = RsgSyncNormalizer.normalizeMembers(parsedMembers),
                funds = RsgSyncNormalizer.normalizeFunds(parsedFunds),
                investments = RsgSyncNormalizer.normalizeInvestments(parsedInvestments),
                cash = RsgSyncNormalizer.normalizeCashEntries(parsedCash),
                expenses = RsgSyncNormalizer.normalizeExpenses(parsedExpenses),
                notices = RsgSyncNormalizer.normalizeNotices(parsedNotices),
                documents = RsgSyncNormalizer.normalizeDocuments(parsedDocuments),
                logs = RsgSyncNormalizer.normalizeAuditLogs(parsedLogs),
                mergedSettings = mergedSettings
            )

            if (livestockDao != null) {
                root.optJSONArray("livestockCaretakers")?.let { arr ->
                    val list = (0 until arr.length()).map { i ->
                        val o = arr.getJSONObject(i)
                        LivestockCaretakerEntity(
                            id = o.optLong("id", 0L),
                            caretakerCode = o.optString("caretakerCode"),
                            name = o.optString("name", "Caretaker"),
                            phone = o.optString("phone", ""),
                            address = o.optString("address", ""),
                            agreementDate = o.optString("agreementDate", ""),
                            responsibilities = o.optString("responsibilities", ""),
                            defaultProfitSharePercent = o.optDouble("defaultProfitSharePercent", 50.0),
                            status = o.optString("status", "ACTIVE"),
                            notes = o.optString("notes", ""),
                            createdBy = o.optString("createdBy", "Admin"),
                            isDeleted = o.optBoolean("isDeleted", false),
                            deletedAt = o.optLong("deletedAt", 0L),
                            deletedBy = o.optString("deletedBy", ""),
                            timestamp = o.optLong("timestamp", System.currentTimeMillis())
                        )
                    }.filter { it.caretakerCode.isNotBlank() }
                    livestockDao.replaceCaretakersSynced(RsgSyncNormalizer.normalizeCaretakers(list))
                }

                root.optJSONArray("livestockAnimals")?.let { arr ->
                    val existingMap = livestockDao.getAllAnimalsOnce().associateBy { it.animalCode.trim().uppercase() }
                    val list = (0 until arr.length()).map { i ->
                        val o = arr.getJSONObject(i)
                        val code = o.optString("animalCode").trim()
                        val local = existingMap[code.uppercase()]
                        LivestockAnimalEntity(
                            id = o.optLong("id", 0L).takeIf { it > 0L } ?: local?.id ?: 0L,
                            animalCode = code,
                            category = o.optString("category", "Cow"),
                            photoDataUri = if (o.has("photoDataUri") && !o.isNull("photoDataUri")) {
                                o.optString("photoDataUri", "").trim().ifBlank { null }
                            } else local?.photoDataUri,
                            breed = o.optString("breed", ""),
                            ageLabel = o.optString("ageLabel", ""),
                            gender = o.optString("gender", "Male"),
                            identifyingMarks = o.optString("identifyingMarks", ""),
                            purchaseDate = o.optString("purchaseDate", SecurityUtils.currentDateString()),
                            purchasePrice = o.optDouble("purchasePrice", 0.0),
                            sellerName = o.optString("sellerName", ""),
                            sellerPhone = o.optString("sellerPhone", ""),
                            sellerAddress = o.optString("sellerAddress", ""),
                            purchaseApprovalStatus = o.optString("purchaseApprovalStatus", LivestockConstants.APPROVAL_PENDING),
                            purchaseVerifiedBy = o.optString("purchaseVerifiedBy", ""),
                            purchaseApprovedBy = o.optString("purchaseApprovedBy", ""),
                            purchasePostedKey = o.optString("purchasePostedKey", ""),
                            currentCaretakerCode = o.optString("currentCaretakerCode", ""),
                            currentCaretakerName = o.optString("currentCaretakerName", ""),
                            location = o.optString("location", ""),
                            ownershipOwner = o.optString("ownershipOwner", LivestockConstants.DEFAULT_OWNER),
                            ownershipTransferRequestedTo = o.optString("ownershipTransferRequestedTo", ""),
                            ownershipTransferReason = o.optString("ownershipTransferReason", ""),
                            ownershipTransferApprovedBy = o.optString("ownershipTransferApprovedBy", ""),
                            status = o.optString("status", "ACTIVE"),
                            notes = o.optString("notes", ""),
                            createdBy = o.optString("createdBy", "Admin"),
                            isDeleted = o.optBoolean("isDeleted", false),
                            deletedAt = o.optLong("deletedAt", 0L),
                            deletedBy = o.optString("deletedBy", ""),
                            timestamp = o.optLong("timestamp", System.currentTimeMillis())
                        )
                    }.filter { it.animalCode.isNotBlank() }
                    livestockDao.replaceAnimalsSynced(RsgSyncNormalizer.normalizeAnimals(list))
                }

                root.optJSONArray("livestockAgreements")?.let { arr ->
                    val existingMap = livestockDao.getAllAgreementsOnce().associateBy { it.agreementCode.trim().uppercase() }
                    val list = (0 until arr.length()).map { i ->
                        val o = arr.getJSONObject(i)
                        val code = o.optString("agreementCode").trim()
                        val local = existingMap[code.uppercase()]
                        LivestockAgreementEntity(
                            id = o.optLong("id", 0L).takeIf { it > 0L } ?: local?.id ?: 0L,
                            agreementCode = code,
                            caretakerCode = o.optString("caretakerCode", ""),
                            caretakerName = o.optString("caretakerName", ""),
                            animalCodesCsv = o.optString("animalCodesCsv", ""),
                            agreementDate = o.optString("agreementDate", SecurityUtils.currentDateString()),
                            endDate = o.optString("endDate", ""),
                            responsibilities = o.optString("responsibilities", ""),
                            rsgSharePercent = o.optDouble("rsgSharePercent", 50.0),
                            caretakerSharePercent = o.optDouble("caretakerSharePercent", 50.0),
                            ownershipClause = o.optString("ownershipClause", ""),
                            documentTitle = o.optString("documentTitle", ""),
                            fileName = o.optString("fileName", ""),
                            localPdfPath = local?.localPdfPath ?: "",
                            pdfBase64 = o.optString("pdfBase64", "").ifBlank { local?.pdfBase64 ?: "" },
                            approvalStatus = o.optString("approvalStatus", LivestockConstants.APPROVAL_APPROVED),
                            approvedBy = o.optString("approvedBy", ""),
                            createdBy = o.optString("createdBy", "Admin"),
                            isDeleted = o.optBoolean("isDeleted", false),
                            deletedAt = o.optLong("deletedAt", 0L),
                            deletedBy = o.optString("deletedBy", ""),
                            timestamp = o.optLong("timestamp", System.currentTimeMillis())
                        )
                    }.filter { it.agreementCode.isNotBlank() }
                    livestockDao.replaceAgreementsSynced(RsgSyncNormalizer.normalizeAgreements(list))
                }

                root.optJSONArray("livestockHealthRecords")?.let { arr ->
                    val list = (0 until arr.length()).map { i ->
                        val o = arr.getJSONObject(i)
                        LivestockHealthRecordEntity(
                            id = o.optLong("id", 0L),
                            recordCode = o.optString("recordCode"),
                            animalCode = o.optString("animalCode"),
                            recordType = o.optString("recordType", "VACCINATION"),
                            date = o.optString("date", SecurityUtils.currentDateString()),
                            title = o.optString("title", "Health Check"),
                            vetOrClinic = o.optString("vetOrClinic", ""),
                            costHint = o.optDouble("costHint", 0.0),
                            nextDueDate = o.optString("nextDueDate", ""),
                            notes = o.optString("notes", ""),
                            recordedBy = o.optString("recordedBy", "Admin"),
                            isDeleted = o.optBoolean("isDeleted", false),
                            deletedAt = o.optLong("deletedAt", 0L),
                            deletedBy = o.optString("deletedBy", ""),
                            timestamp = o.optLong("timestamp", System.currentTimeMillis())
                        )
                    }.filter { it.recordCode.isNotBlank() && it.animalCode.isNotBlank() }
                    livestockDao.replaceHealthRecordsSynced(RsgSyncNormalizer.normalizeHealthRecords(list))
                }

                root.optJSONArray("livestockExpenses")?.let { arr ->
                    val existingMap = livestockDao.getAllLivestockExpensesOnce().associateBy { it.expenseCode.trim().uppercase() }
                    val list = (0 until arr.length()).map { i ->
                        val o = arr.getJSONObject(i)
                        val code = o.optString("expenseCode").trim()
                        val local = existingMap[code.uppercase()]
                        LivestockExpenseEntity(
                            id = o.optLong("id", 0L).takeIf { it > 0L } ?: local?.id ?: 0L,
                            expenseCode = code,
                            animalCode = o.optString("animalCode"),
                            expenseDate = o.optString("expenseDate", SecurityUtils.currentDateString()),
                            category = o.optString("category", "Other"),
                            amount = o.optDouble("amount", 0.0),
                            description = o.optString("description", ""),
                            receiptPhotoDataUri = if (o.has("receiptPhotoDataUri") && !o.isNull("receiptPhotoDataUri")) {
                                o.optString("receiptPhotoDataUri", "").trim().ifBlank { null }
                            } else local?.receiptPhotoDataUri,
                            createdBy = o.optString("createdBy", "Admin"),
                            approvalStatus = o.optString("approvalStatus", LivestockConstants.APPROVAL_PENDING),
                            verifiedBy = o.optString("verifiedBy", ""),
                            approvedBy = o.optString("approvedBy", ""),
                            postedTransactionKey = o.optString("postedTransactionKey", ""),
                            isDeleted = o.optBoolean("isDeleted", false),
                            deletedAt = o.optLong("deletedAt", 0L),
                            deletedBy = o.optString("deletedBy", ""),
                            timestamp = o.optLong("timestamp", System.currentTimeMillis())
                        )
                    }.filter { it.expenseCode.isNotBlank() && it.animalCode.isNotBlank() }
                    livestockDao.replaceLivestockExpensesSynced(RsgSyncNormalizer.normalizeLivestockExpenses(list))
                }

                root.optJSONArray("livestockSales")?.let { arr ->
                    val list = (0 until arr.length()).map { i ->
                        val o = arr.getJSONObject(i)
                        LivestockSaleEntity(
                            id = o.optLong("id", 0L),
                            saleCode = o.optString("saleCode"),
                            animalCode = o.optString("animalCode"),
                            saleDate = o.optString("saleDate", SecurityUtils.currentDateString()),
                            buyerName = o.optString("buyerName", ""),
                            buyerPhone = o.optString("buyerPhone", ""),
                            buyerAddress = o.optString("buyerAddress", ""),
                            salePrice = o.optDouble("salePrice", 0.0),
                            notes = o.optString("notes", ""),
                            createdBy = o.optString("createdBy", "Admin"),
                            approvalStatus = o.optString("approvalStatus", LivestockConstants.APPROVAL_PENDING),
                            verifiedBy = o.optString("verifiedBy", ""),
                            approvedBy = o.optString("approvedBy", ""),
                            postedTransactionKey = o.optString("postedTransactionKey", ""),
                            isDeleted = o.optBoolean("isDeleted", false),
                            deletedAt = o.optLong("deletedAt", 0L),
                            deletedBy = o.optString("deletedBy", ""),
                            timestamp = o.optLong("timestamp", System.currentTimeMillis())
                        )
                    }.filter { it.saleCode.isNotBlank() && it.animalCode.isNotBlank() }
                    livestockDao.replaceLivestockSalesSynced(RsgSyncNormalizer.normalizeLivestockSales(list))
                }

                root.optJSONArray("livestockProfitDistributions")?.let { arr ->
                    val list = (0 until arr.length()).map { i ->
                        val o = arr.getJSONObject(i)
                        LivestockProfitDistributionEntity(
                            id = o.optLong("id", 0L),
                            distributionCode = o.optString("distributionCode"),
                            animalCode = o.optString("animalCode"),
                            saleCode = o.optString("saleCode"),
                            caretakerCode = o.optString("caretakerCode", ""),
                            caretakerName = o.optString("caretakerName", ""),
                            agreementCode = o.optString("agreementCode", ""),
                            salePrice = o.optDouble("salePrice", 0.0),
                            purchaseCost = o.optDouble("purchaseCost", 0.0),
                            approvedExpensesTotal = o.optDouble("approvedExpensesTotal", 0.0),
                            rsgCapitalReturned = o.optDouble("rsgCapitalReturned", 0.0),
                            netProfitOrLoss = o.optDouble("netProfitOrLoss", 0.0),
                            rsgSharePercent = o.optDouble("rsgSharePercent", 50.0),
                            caretakerSharePercent = o.optDouble("caretakerSharePercent", 50.0),
                            rsgProfitShare = o.optDouble("rsgProfitShare", 0.0),
                            caretakerProfitShare = o.optDouble("caretakerProfitShare", 0.0),
                            paidToCaretakerAmount = o.optDouble("paidToCaretakerAmount", 0.0),
                            unpaidToCaretakerAmount = o.optDouble("unpaidToCaretakerAmount", 0.0),
                            paymentStatus = o.optString("paymentStatus", LivestockConstants.PAYOUT_UNPAID),
                            approvalStatus = o.optString("approvalStatus", LivestockConstants.APPROVAL_PENDING),
                            approvedBy = o.optString("approvedBy", ""),
                            paidDate = o.optString("paidDate", ""),
                            transactionId = o.optString("transactionId", ""),
                            receiptNumber = o.optString("receiptNumber", ""),
                            paidBy = o.optString("paidBy", ""),
                            paymentMethod = o.optString("paymentMethod", "Cash"),
                            notes = o.optString("notes", ""),
                            postedTransactionKey = o.optString("postedTransactionKey", ""),
                            isDeleted = o.optBoolean("isDeleted", false),
                            deletedAt = o.optLong("deletedAt", 0L),
                            deletedBy = o.optString("deletedBy", ""),
                            timestamp = o.optLong("timestamp", System.currentTimeMillis())
                        )
                    }.filter { it.distributionCode.isNotBlank() && it.animalCode.isNotBlank() }
                    livestockDao.replaceProfitDistributionsSynced(RsgSyncNormalizer.normalizeProfitDistributions(list))
                }

                root.optJSONArray("livestockHistoryLogs")?.let { arr ->
                    val list = (0 until arr.length()).map { i ->
                        val o = arr.getJSONObject(i)
                        LivestockHistoryLogEntity(
                            id = o.optLong("id", 0L),
                            historyCode = o.optString("historyCode"),
                            animalCode = o.optString("animalCode"),
                            date = o.optString("date", SecurityUtils.currentDateString()),
                            time = o.optString("time", SecurityUtils.currentTimeString()),
                            eventType = o.optString("eventType", "EVENT"),
                            title = o.optString("title", "Livestock Activity"),
                            details = o.optString("details", ""),
                            amountEffect = o.optDouble("amountEffect", 0.0),
                            actorName = o.optString("actorName", "Admin"),
                            actorRole = o.optString("actorRole", "Admin"),
                            timestamp = o.optLong("timestamp", System.currentTimeMillis())
                        )
                    }.filter { it.historyCode.isNotBlank() && it.animalCode.isNotBlank() }
                    livestockDao.replaceLivestockHistoryLogsSynced(RsgSyncNormalizer.normalizeLivestockHistory(list))
                }
            }

            if (profitDistributionDao != null) {
                if (root.has("pdRuns")) {
                    val arr = root.optJSONArray("pdRuns") ?: JSONArray()
                    val list = mutableListOf<ProfitDistributionRunEntity>()
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val apStatus = obj.optString("approvalStatus", ProfitDistributionConstants.STATUS_APPROVED)
                        list.add(
                            ProfitDistributionRunEntity(
                                id = obj.optLong("id", 0L),
                                runCode = obj.optString("runCode"),
                                title = obj.optString("title", "Profit Distribution"),
                                netDistributableProfit = obj.optDouble("netDistributableProfit", 0.0),
                                groupAllocation = obj.optDouble("groupAllocation", 0.0),
                                shareholderAllocation = obj.optDouble("shareholderAllocation", 0.0),
                                welfareAllocation = obj.optDouble("welfareAllocation", 0.0),
                                approvalStatus = apStatus,
                                approvedBy = obj.optString("approvedBy", ""),
                                date = obj.optString("date", SecurityUtils.currentDateString()),
                                createdBy = obj.optString("createdBy", "Admin"),
                                eligibleInvestmentBasis = obj.optString(
                                    "eligibleInvestmentBasis",
                                    ProfitDistributionConstants.BASIS_VERIFIED_DEPOSITED
                                ).ifBlank { ProfitDistributionConstants.BASIS_VERIFIED_DEPOSITED },
                                adjustmentNote = obj.optString("adjustmentNote", ""),
                                adjustedBy = obj.optString("adjustedBy", ""),
                                periodCode = obj.optString("periodCode", ""),
                                profitSource = obj.optString("profitSource", "CONSOLIDATED").ifBlank { "CONSOLIDATED" },
                                workflowStage = obj.optString("workflowStage", apStatus).ifBlank { apStatus },
                                verifiedBy = obj.optString("verifiedBy", ""),
                                syncStatus = obj.optString("syncStatus", ProfitDistributionConstants.SYNC_SYNCED)
                                    .ifBlank { ProfitDistributionConstants.SYNC_SYNCED },
                                isDeleted = obj.optBoolean("isDeleted", false),
                                deletedAt = obj.optLong("deletedAt", 0L),
                                timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                            )
                        )
                    }
                    val merged = RsgPdSyncMergeHelper.mergeRuns(profitDistributionDao.getAllDistributionRunsOnce(), list)
                    profitDistributionDao.replaceDistributionRunsSynced(merged)
                }
                if (root.has("pdShareholderStatements")) {
                    val arr = root.optJSONArray("pdShareholderStatements") ?: JSONArray()
                    val list = mutableListOf<ShareholderStatementEntity>()
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        list.add(
                            ShareholderStatementEntity(
                                id = obj.optLong("id", 0L),
                                runCode = obj.optString("runCode"),
                                memberId = obj.optString("memberId"),
                                memberName = obj.optString("memberName"),
                                eligibleInvestment = obj.optDouble("eligibleInvestment", 0.0),
                                investmentPercentage = obj.optDouble("investmentPercentage", 0.0),
                                profitEntitlement = obj.optDouble("profitEntitlement", 0.0),
                                adjustmentAmount = obj.optDouble("adjustmentAmount", 0.0),
                                adjustmentReason = obj.optString("adjustmentReason", ""),
                                totalPaid = obj.optDouble("totalPaid", 0.0),
                                remainingPayable = obj.optDouble("remainingPayable", 0.0),
                                paymentStatus = obj.optString("paymentStatus", ProfitDistributionConstants.PAYOUT_UNPAID),
                                lastPaymentDate = obj.optString("lastPaymentDate", ""),
                                syncStatus = obj.optString("syncStatus", ProfitDistributionConstants.SYNC_SYNCED)
                                    .ifBlank { ProfitDistributionConstants.SYNC_SYNCED },
                                isDeleted = obj.optBoolean("isDeleted", false),
                                timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                            )
                        )
                    }
                    val merged = RsgPdSyncMergeHelper.mergeStatements(profitDistributionDao.getAllShareholderStatementsOnce(), list)
                    profitDistributionDao.replaceShareholderStatementsSynced(merged)
                }
                if (root.has("pdPayments")) {
                    val arr = root.optJSONArray("pdPayments") ?: JSONArray()
                    val list = mutableListOf<ProfitPaymentEntity>()
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        list.add(
                            ProfitPaymentEntity(
                                id = obj.optLong("id", 0L),
                                paymentCode = obj.optString("paymentCode"),
                                runCode = obj.optString("runCode"),
                                memberId = obj.optString("memberId"),
                                memberName = obj.optString("memberName"),
                                amountPaid = obj.optDouble("amountPaid", 0.0),
                                paymentDate = obj.optString("paymentDate", SecurityUtils.currentDateString()),
                                paymentMethod = obj.optString("paymentMethod", "Cash"),
                                receiptNumber = obj.optString("receiptNumber", ""),
                                transactionId = obj.optString("transactionId", ""),
                                notes = obj.optString("notes", ""),
                                paidBy = obj.optString("paidBy", ""),
                                approvalStatus = obj.optString("approvalStatus", ProfitDistributionConstants.STATUS_APPROVED),
                                approvedBy = obj.optString("approvedBy", ""),
                                isAdjustment = obj.optBoolean("isAdjustment", false),
                                adjustmentReason = obj.optString("adjustmentReason", ""),
                                postedTransactionKey = obj.optString("postedTransactionKey", ""),
                                syncStatus = obj.optString("syncStatus", ProfitDistributionConstants.SYNC_SYNCED)
                                    .ifBlank { ProfitDistributionConstants.SYNC_SYNCED },
                                isDeleted = obj.optBoolean("isDeleted", false),
                                timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                            )
                        )
                    }
                    val merged = RsgPdSyncMergeHelper.mergePayments(profitDistributionDao.getAllProfitPaymentsOnce(), list)
                    profitDistributionDao.replaceProfitPaymentsSynced(merged)
                }
                if (root.has("pdGroupLedger")) {
                    val arr = root.optJSONArray("pdGroupLedger") ?: JSONArray()
                    val list = mutableListOf<GroupLedgerEntity>()
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val typeVal = obj.optString("type", "ALLOCATION")
                        list.add(
                            GroupLedgerEntity(
                                id = obj.optLong("id", 0L),
                                txCode = obj.optString("txCode"),
                                runCode = obj.optString("runCode", ""),
                                type = typeVal,
                                category = obj.optString("category", typeVal).ifBlank { typeVal },
                                amount = obj.optDouble("amount", 0.0),
                                date = obj.optString("date", SecurityUtils.currentDateString()),
                                description = obj.optString("description", ""),
                                recipientOrTarget = obj.optString("recipientOrTarget", ""),
                                documentRef = obj.optString("documentRef", ""),
                                addedBy = obj.optString("addedBy", "Admin"),
                                approvalStatus = obj.optString("approvalStatus", ProfitDistributionConstants.STATUS_APPROVED),
                                approvedBy = obj.optString("approvedBy", ""),
                                isAdjustment = obj.optBoolean("isAdjustment", false),
                                adjustmentReason = obj.optString("adjustmentReason", ""),
                                syncStatus = obj.optString("syncStatus", ProfitDistributionConstants.SYNC_SYNCED)
                                    .ifBlank { ProfitDistributionConstants.SYNC_SYNCED },
                                isDeleted = obj.optBoolean("isDeleted", false),
                                timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                            )
                        )
                    }
                    val merged = RsgPdSyncMergeHelper.mergeGroupLedger(profitDistributionDao.getAllGroupLedgerEntriesOnce(), list)
                    profitDistributionDao.replaceGroupLedgerSynced(merged)
                }
                if (root.has("pdWelfareLedger")) {
                    val arr = root.optJSONArray("pdWelfareLedger") ?: JSONArray()
                    val list = mutableListOf<WelfareLedgerEntity>()
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val typeVal = obj.optString("type", "ALLOCATION")
                        list.add(
                            WelfareLedgerEntity(
                                id = obj.optLong("id", 0L),
                                txCode = obj.optString("txCode"),
                                runCode = obj.optString("runCode", ""),
                                type = typeVal,
                                category = obj.optString("category", typeVal).ifBlank { typeVal },
                                amount = obj.optDouble("amount", 0.0),
                                date = obj.optString("date", SecurityUtils.currentDateString()),
                                description = obj.optString("description", ""),
                                recipientName = obj.optString("recipientName", ""),
                                documentRef = obj.optString("documentRef", ""),
                                addedBy = obj.optString("addedBy", "Admin"),
                                approvalStatus = obj.optString("approvalStatus", ProfitDistributionConstants.STATUS_APPROVED),
                                approvedBy = obj.optString("approvedBy", ""),
                                isAdjustment = obj.optBoolean("isAdjustment", false),
                                adjustmentReason = obj.optString("adjustmentReason", ""),
                                syncStatus = obj.optString("syncStatus", ProfitDistributionConstants.SYNC_SYNCED)
                                    .ifBlank { ProfitDistributionConstants.SYNC_SYNCED },
                                isDeleted = obj.optBoolean("isDeleted", false),
                                timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                            )
                        )
                    }
                    val merged = RsgPdSyncMergeHelper.mergeWelfareLedger(profitDistributionDao.getAllWelfareLedgerEntriesOnce(), list)
                    profitDistributionDao.replaceWelfareLedgerSynced(merged)
                }
                if (root.has("pdPeriods")) {
                    val arr = root.optJSONArray("pdPeriods") ?: JSONArray()
                    val list = mutableListOf<ProfitPeriodEntity>()
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        list.add(
                            ProfitPeriodEntity(
                                id = obj.optLong("id", 0L),
                                periodCode = obj.optString("periodCode"),
                                title = obj.optString("title", obj.optString("periodCode")),
                                startDate = obj.optString("startDate", ""),
                                endDate = obj.optString("endDate", ""),
                                profitSource = obj.optString("profitSource", "CONSOLIDATED"),
                                verifiedNetProfit = obj.optDouble("verifiedNetProfit", 0.0),
                                status = obj.optString("status", "OPEN"),
                                verifiedBy = obj.optString("verifiedBy", ""),
                                createdBy = obj.optString("createdBy", "Admin"),
                                syncStatus = obj.optString("syncStatus", ProfitDistributionConstants.SYNC_SYNCED)
                                    .ifBlank { ProfitDistributionConstants.SYNC_SYNCED },
                                isDeleted = obj.optBoolean("isDeleted", false),
                                timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                            )
                        )
                    }
                    val merged = RsgPdSyncMergeHelper.mergePeriods(profitDistributionDao.getAllPeriodsOnce(), list)
                    profitDistributionDao.replacePeriodsSynced(merged)
                }
                if (root.has("pdLedger")) {
                    val arr = root.optJSONArray("pdLedger") ?: JSONArray()
                    val list = mutableListOf<ProfitLedgerEntryEntity>()
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        list.add(
                            ProfitLedgerEntryEntity(
                                id = obj.optLong("id", 0L),
                                txId = obj.optString("txId"),
                                runCode = obj.optString("runCode", ""),
                                periodCode = obj.optString("periodCode", ""),
                                memberId = obj.optString("memberId", ""),
                                transactionType = obj.optString("transactionType", "EVENT"),
                                amount = obj.optDouble("amount", 0.0),
                                date = obj.optString("date", SecurityUtils.currentDateString()),
                                dateTime = obj.optString("dateTime", ""),
                                userId = obj.optString("userId", ""),
                                userName = obj.optString("userName", ""),
                                description = obj.optString("description", ""),
                                approvalStatus = obj.optString("approvalStatus", ProfitDistributionConstants.STATUS_APPROVED),
                                auditHistory = obj.optString("auditHistory", ""),
                                syncStatus = obj.optString("syncStatus", ProfitDistributionConstants.SYNC_SYNCED)
                                    .ifBlank { ProfitDistributionConstants.SYNC_SYNCED },
                                isDeleted = obj.optBoolean("isDeleted", false),
                                timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                            )
                        )
                    }
                    val merged = RsgPdSyncMergeHelper.mergeLedger(profitDistributionDao.getAllProfitLedgerEntriesOnce(), list)
                    profitDistributionDao.replaceProfitLedgerSynced(merged)
                }
                if (root.has("pdApprovals")) {
                    val arr = root.optJSONArray("pdApprovals") ?: JSONArray()
                    val list = mutableListOf<DistributionApprovalEntity>()
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        list.add(
                            DistributionApprovalEntity(
                                id = obj.optLong("id", 0L),
                                approvalCode = obj.optString("approvalCode"),
                                runCode = obj.optString("runCode", ""),
                                targetType = obj.optString("targetType", "DISTRIBUTION_RUN"),
                                targetCode = obj.optString("targetCode", ""),
                                stage = obj.optString("stage", ProfitDistributionConstants.STAGE_APPROVED),
                                decision = obj.optString("decision", "APPROVED"),
                                actorMemberId = obj.optString("actorMemberId", ""),
                                actorName = obj.optString("actorName", ""),
                                actorRole = obj.optString("actorRole", ""),
                                remarks = obj.optString("remarks", ""),
                                dateTime = obj.optString("dateTime", ""),
                                syncStatus = obj.optString("syncStatus", ProfitDistributionConstants.SYNC_SYNCED)
                                    .ifBlank { ProfitDistributionConstants.SYNC_SYNCED },
                                timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                            )
                        )
                    }
                    val merged = RsgPdSyncMergeHelper.mergeApprovals(profitDistributionDao.getAllDistributionApprovalsOnce(), list)
                    profitDistributionDao.replaceDistributionApprovalsSynced(merged)
                }
            }
            CloudPullStatus.PULLED_NEW_DATA
        } catch (_: Exception) {
            CloudPullStatus.NETWORK_ERROR
        }
    }

    suspend fun pushStateToCloud(
        dao: RsgDao,
        livestockDao: LivestockDao? = null,
        profitDistributionDao: ProfitDistributionDao? = null
    ): Boolean = syncMutex.withLock {
        withContext(Dispatchers.IO) {
            try {
                val settings = dao.getAppSettingsOnce() ?: AppSettingsEntity()
                if (!settings.cloudSyncEnabled || !isCustomHttpUrl(settings.cloudSyncEndpoint)) {
                    return@withContext false
                }

                val now = maxOf(System.currentTimeMillis(), settings.lastSyncTimestamp + 1L)
                val payload = exportDatabaseToJsonString(dao, now, maxAuditLogs = 100, livestockDao = livestockDao, profitDistributionDao = profitDistributionDao)
                val endpoint = normalizeCustomUrl(settings.cloudSyncEndpoint)
                val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "PUT"
                    connectTimeout = 7000
                    readTimeout = 7000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("Accept", "application/json")
                }
                OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(payload)
                    writer.flush()
                }
                val code = connection.responseCode
                connection.disconnect()
                if (code in 200..299) {
                    val latestSettings = dao.getAppSettingsOnce() ?: settings
                    dao.saveAppSettings(latestSettings.copy(lastSyncTimestamp = now))
                    return@withContext true
                }
                false
            } catch (_: Exception) {
                false
            }
        }
    }

    suspend fun pullStateFromCloud(
        dao: RsgDao,
        forcePull: Boolean = false,
        livestockDao: LivestockDao? = null,
        profitDistributionDao: ProfitDistributionDao? = null
    ): CloudPullStatus =
        syncMutex.withLock {
            withContext(Dispatchers.IO) {
                try {
                    val settings = dao.getAppSettingsOnce() ?: AppSettingsEntity()
                    if (!settings.cloudSyncEnabled || !isCustomHttpUrl(settings.cloudSyncEndpoint)) {
                        return@withContext CloudPullStatus.ALREADY_UP_TO_DATE
                    }

                    val endpoint = normalizeCustomUrl(settings.cloudSyncEndpoint)
                    val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 7000
                        readTimeout = 7000
                        setRequestProperty("Accept", "application/json")
                    }
                    val code = connection.responseCode
                    if (code == 404) {
                        connection.disconnect()
                        return@withContext CloudPullStatus.REMOTE_EMPTY
                    }
                    if (code !in 200..299) {
                        connection.disconnect()
                        return@withContext CloudPullStatus.NETWORK_ERROR
                    }
                    val responseText = BufferedReader(
                        InputStreamReader(connection.inputStream, Charsets.UTF_8)
                    ).use { it.readText() }
                    connection.disconnect()

                    if (responseText.isBlank() || responseText == "null") {
                        return@withContext CloudPullStatus.REMOTE_EMPTY
                    }
                    return@withContext importJsonStringLocked(
                        dao = dao,
                        jsonString = responseText,
                        forceImportEvenIfOlder = forcePull,
                        livestockDao = livestockDao,
                        profitDistributionDao = profitDistributionDao
                    )
                } catch (_: Exception) {
                    CloudPullStatus.NETWORK_ERROR
                }
            }
        }
}
