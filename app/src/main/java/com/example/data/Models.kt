package com.example.data

import androidx.compose.ui.graphics.Color
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.ui.theme.RsgStaticColors

enum class AppModule(
    val title: String,
    val subtitle: String,
    val glowColor: Color,
    val testTag: String
) {
    HOME("Home", "Executive Dashboard", RsgStaticColors.GoldPrimary, "nav_home"),
    GROUP("Group", "Members & Directory", RsgStaticColors.CyanGlow, "nav_group"),
    FUND("Fund", "Group Contributions", RsgStaticColors.GoldWarm, "nav_fund"),
    INVESTMENT("Investment List", "Projects & ROI Portfolio", RsgStaticColors.GoldPrimary, "nav_investment"),
    LIVESTOCK("Livestock", "Livestock Investment & Profit", RsgStaticColors.EmeraldGlow, "nav_livestock"),
    RECEIPT("Receipt", "Official PDF Money Receipt", RsgStaticColors.EmeraldGlow, "nav_receipt"),
    DOCUMENT("Document", "Group PDF & Document Vault", RsgStaticColors.SkyGlow, "nav_document"),
    CASH("Cash", "Treasury Cash Ledger", RsgStaticColors.EmeraldGlow, "nav_cash"),
    EXPENSE("Expense", "Organizational Vouchers", RsgStaticColors.RoseGlow, "nav_expense"),
    TRANSACTION("Transaction", "Unified Ledger Flow", RsgStaticColors.VioletGlow, "nav_transaction"),
    REPORTS("Reports", "Analytics & Summaries", RsgStaticColors.SkyGlow, "nav_reports"),
    PROFIT_DISTRIBUTION("Profit Distribution", "38% Group | 60% Shareholders | 2% Welfare", RsgStaticColors.GoldPrimary, "nav_profit_distribution"),
    COMMUNICATION("Communication Center", "Chat, Calls & Meeting Center", RsgStaticColors.CyanGlow, "nav_communication"),
    NOTICE("Notice", "Official Announcements", RsgStaticColors.CoralGlow, "nav_notice"),
    SECURITY("Security", "Access & Audit Log", RsgStaticColors.RoseGlow, "nav_security"),
    SETTINGS("Settings", "Accounts & System", RsgStaticColors.TealGlow, "nav_settings"),
    PROFILE("Profile", "My Identity & Card", RsgStaticColors.IndigoGlow, "nav_profile");

    companion object {
        fun parseCsv(csv: String): Set<AppModule> {
            if (csv.isBlank()) return setOf(HOME, INVESTMENT, LIVESTOCK, PROFIT_DISTRIBUTION, COMMUNICATION, RECEIPT, DOCUMENT, PROFILE)
            return csv.split(",")
                .mapNotNull { token ->
                    entries.find { it.name.equals(token.trim(), ignoreCase = true) }
                }
                .toSet() + HOME + INVESTMENT + LIVESTOCK + PROFIT_DISTRIBUTION + COMMUNICATION + RECEIPT + DOCUMENT + PROFILE
        }

        fun toCsv(modules: Collection<AppModule>): String {
            return (modules.toSet() + HOME + PROFILE).joinToString(",") { it.name }
        }
    }
}

enum class UserRole(
    val displayName: String,
    val badgeColor: Color,
    val allowedModules: Set<AppModule>,
    val canManageMembers: Boolean,
    val canManageFinance: Boolean,
    val canManageNotices: Boolean,
    val canViewAuditLog: Boolean,
    val canManageSystem: Boolean
) {
    SUPER_ADMIN(
        displayName = "Super Admin",
        badgeColor = RsgStaticColors.GoldPrimary,
        allowedModules = AppModule.entries.toSet(),
        canManageMembers = true,
        canManageFinance = true,
        canManageNotices = true,
        canViewAuditLog = true,
        canManageSystem = true
    ),
    MEMBER_ADMIN(
        displayName = "Member Admin",
        badgeColor = RsgStaticColors.CyanGlow,
        allowedModules = setOf(
            AppModule.HOME,
            AppModule.GROUP,
            AppModule.INVESTMENT,
            AppModule.LIVESTOCK,
            AppModule.PROFIT_DISTRIBUTION,
            AppModule.COMMUNICATION,
            AppModule.RECEIPT,
            AppModule.DOCUMENT,
            AppModule.NOTICE,
            AppModule.PROFILE
        ),
        canManageMembers = true,
        canManageFinance = false,
        canManageNotices = true,
        canViewAuditLog = false,
        canManageSystem = false
    ),
    FINANCE_ADMIN(
        displayName = "Finance Admin",
        badgeColor = RsgStaticColors.EmeraldGlow,
        allowedModules = setOf(
            AppModule.HOME,
            AppModule.FUND,
            AppModule.INVESTMENT,
            AppModule.LIVESTOCK,
            AppModule.PROFIT_DISTRIBUTION,
            AppModule.COMMUNICATION,
            AppModule.RECEIPT,
            AppModule.DOCUMENT,
            AppModule.CASH,
            AppModule.EXPENSE,
            AppModule.TRANSACTION,
            AppModule.REPORTS,
            AppModule.NOTICE,
            AppModule.PROFILE
        ),
        canManageMembers = false,
        canManageFinance = true,
        canManageNotices = true,
        canViewAuditLog = false,
        canManageSystem = false
    ),
    MEMBER(
        displayName = "Member",
        badgeColor = RsgStaticColors.VioletGlow,
        allowedModules = setOf(
            AppModule.HOME,
            AppModule.GROUP,
            AppModule.INVESTMENT,
            AppModule.LIVESTOCK,
            AppModule.PROFIT_DISTRIBUTION,
            AppModule.COMMUNICATION,
            AppModule.RECEIPT,
            AppModule.DOCUMENT,
            AppModule.NOTICE,
            AppModule.PROFILE
        ),
        canManageMembers = false,
        canManageFinance = false,
        canManageNotices = false,
        canViewAuditLog = false,
        canManageSystem = false
    );

    companion object {
        fun fromString(value: String?): UserRole {
            return entries.find { it.name.equals(value, ignoreCase = true) } ?: MEMBER
        }
    }
}

@Entity(tableName = "members")
data class MemberEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val memberId: String,
    val username: String,
    val name: String,
    val mobile: String,
    val email: String,
    val role: String, // UserRole.name
    val status: String = "ACTIVE", // "ACTIVE" or "DISABLED"
    val passwordHash: String,
    val assignedPasswordPlain: String = "",
    val appEntryPassword: String = "",
    val avatarColorHex: String = "#06B6D4",
    val photoPath: String? = null,
    val joinDate: String = "",
    val customModulesCsv: String = "",
    val canManageMembersOverride: Boolean? = null,
    val canManageFinanceOverride: Boolean? = null,
    val canManageNoticesOverride: Boolean? = null,
    val canViewAuditLogOverride: Boolean? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    val userRole: UserRole
        get() = UserRole.fromString(role)
    val isActive: Boolean
        get() = status.equals("ACTIVE", ignoreCase = true)

    fun effectiveCanManageMembers(settings: AppSettingsEntity): Boolean {
        if (userRole == UserRole.SUPER_ADMIN) return true
        if (canManageMembersOverride != null) return canManageMembersOverride
        return when (userRole) {
            UserRole.SUPER_ADMIN -> true
            UserRole.MEMBER_ADMIN -> settings.memberAdminCanManageMembers
            UserRole.FINANCE_ADMIN -> settings.financeAdminCanManageMembers
            UserRole.MEMBER -> settings.memberCanManageMembers
        }
    }

    fun effectiveCanManageFinance(settings: AppSettingsEntity): Boolean {
        if (userRole == UserRole.SUPER_ADMIN) return true
        if (canManageFinanceOverride != null) return canManageFinanceOverride
        return when (userRole) {
            UserRole.SUPER_ADMIN -> true
            UserRole.MEMBER_ADMIN -> settings.memberAdminCanManageFinance
            UserRole.FINANCE_ADMIN -> settings.financeAdminCanManageFinance
            UserRole.MEMBER -> settings.memberCanManageFinance
        }
    }

    fun effectiveCanManageNotices(settings: AppSettingsEntity): Boolean {
        if (userRole == UserRole.SUPER_ADMIN) return true
        if (canManageNoticesOverride != null) return canManageNoticesOverride
        return when (userRole) {
            UserRole.SUPER_ADMIN -> true
            UserRole.MEMBER_ADMIN -> settings.memberAdminCanManageNotices
            UserRole.FINANCE_ADMIN -> settings.financeAdminCanManageNotices
            UserRole.MEMBER -> settings.memberCanManageNotices
        }
    }

    fun effectiveCanViewAuditLog(settings: AppSettingsEntity): Boolean {
        if (userRole == UserRole.SUPER_ADMIN) return true
        if (canViewAuditLogOverride != null) return canViewAuditLogOverride
        val baseSet = if (customModulesCsv.isNotBlank()) {
            AppModule.parseCsv(customModulesCsv)
        } else {
            settings.roleModules(userRole)
        }
        return AppModule.SECURITY in baseSet
    }

    fun effectiveAllowedModules(settings: AppSettingsEntity): Set<AppModule> {
        if (userRole == UserRole.SUPER_ADMIN) return AppModule.entries.toSet()
        val baseModules = if (customModulesCsv.isNotBlank()) {
            AppModule.parseCsv(customModulesCsv)
        } else {
            settings.roleModules(userRole)
        }
        val result = baseModules.toMutableSet()
        result.add(AppModule.HOME)
        result.add(AppModule.INVESTMENT)
        result.add(AppModule.COMMUNICATION)
        result.add(AppModule.RECEIPT)
        result.add(AppModule.DOCUMENT)
        result.add(AppModule.PROFILE)
        if (effectiveCanManageMembers(settings)) {
            result.add(AppModule.GROUP)
        }
        if (effectiveCanManageFinance(settings)) {
            result.add(AppModule.FUND)
            result.add(AppModule.INVESTMENT)
            result.add(AppModule.RECEIPT)
            result.add(AppModule.DOCUMENT)
            result.add(AppModule.CASH)
            result.add(AppModule.EXPENSE)
            result.add(AppModule.TRANSACTION)
            result.add(AppModule.REPORTS)
        }
        if (effectiveCanManageNotices(settings)) {
            result.add(AppModule.NOTICE)
        }
        if (canViewAuditLogOverride == true) {
            result.add(AppModule.SECURITY)
        }
        return result
    }

    /**
     * Members can only view & download Investment List and Receipt PDF.
     * All 3 Admins (Super Admin, Member Admin, Finance Admin) can Add, Edit, and Delete.
     */
    fun effectiveCanEditInvestmentAndReceipt(settings: AppSettingsEntity): Boolean {
        return userRole == UserRole.SUPER_ADMIN ||
                userRole == UserRole.MEMBER_ADMIN ||
                userRole == UserRole.FINANCE_ADMIN ||
                effectiveCanManageFinance(settings)
    }

    /**
     * Members can only view & download Group Documents / PDF files.
     * All 3 Admins (Super Admin, Member Admin, Finance Admin) can Add, Edit, and Delete documents.
     */
    fun effectiveCanManageDocuments(settings: AppSettingsEntity): Boolean {
        return userRole == UserRole.SUPER_ADMIN ||
                userRole == UserRole.MEMBER_ADMIN ||
                userRole == UserRole.FINANCE_ADMIN ||
                effectiveCanManageFinance(settings) ||
                effectiveCanManageNotices(settings)
    }
}

@Entity(tableName = "fund_contributions")
data class FundContributionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val memberId: String,
    val memberName: String,
    val amount: Double,
    val date: String,
    val description: String,
    val addedBy: String,
    val status: String = "VERIFIED",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "investments")
data class InvestmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectCode: String,
    val title: String,
    val category: String,
    val investedAmount: Double,
    val expectedReturnRate: Double = 15.0,
    val returnedAmount: Double = 0.0,
    val profitAmount: Double = 0.0,
    val lossAmount: Double = 0.0,
    val withdrawnAmount: Double = 0.0,
    val startDate: String,
    val maturityDate: String = "",
    val managedBy: String,
    val status: String = "ACTIVE", // "ACTIVE", "PROFIT_SHARED", "COMPLETED", "PLANNED"
    val description: String,
    val addedBy: String,
    val timestamp: Long = System.currentTimeMillis()
) {
    val effectiveProfitAmount: Double
        get() = if (profitAmount == 0.0 && lossAmount == 0.0 && withdrawnAmount == 0.0 && returnedAmount > 0.0) {
            returnedAmount
        } else {
            profitAmount
        }

    val totalCashAddedBack: Double
        get() = withdrawnAmount

    val remainingPrincipal: Double
        get() = (investedAmount - lossAmount - withdrawnAmount).coerceAtLeast(0.0)

    val remainingWithProfit: Double
        get() = (investedAmount + effectiveProfitAmount - lossAmount - withdrawnAmount).coerceAtLeast(0.0)

    val netProfitOrLoss: Double
        get() = effectiveProfitAmount - lossAmount
}

@Entity(tableName = "cash_entries")
data class CashEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String, // "CASH_IN" or "CASH_OUT"
    val amount: Double,
    val date: String,
    val description: String,
    val addedBy: String,
    val timestamp: Long = System.currentTimeMillis()
) {
    val isCashIn: Boolean
        get() = type.equals("CASH_IN", ignoreCase = true)
}

@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,
    val amount: Double,
    val date: String,
    val description: String,
    val addedBy: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "notices")
data class NoticeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val message: String,
    val date: String,
    val author: String,
    val authorRole: String,
    val isPinned: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "group_documents")
data class GroupDocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val documentCode: String,
    val title: String,
    val category: String,
    val fileName: String,
    val fileSizeLabel: String = "Official A4 PDF",
    val description: String,
    val localPdfPath: String = "",
    val pdfBase64: String = "",
    val uploadDate: String,
    val uploadedBy: String,
    val isImportant: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val user: String,
    val userRole: String,
    val action: String,
    val date: String,
    val time: String,
    val module: String,
    val details: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val currentLoggedInMemberId: String? = null,
    val noticeMarqueeEnabled: Boolean = true,
    val currencySymbol: String = "৳",
    val loginProtectionEnabled: Boolean = true,
    val maxLoginAttempts: Int = 5,
    val sessionLockEnabled: Boolean = true,
    val highGlowMode: Boolean = true,
    // Dynamic Role Permissions (Configurable by Super Admin)
    val memberAdminModulesCsv: String = "HOME,GROUP,INVESTMENT,LIVESTOCK,PROFIT_DISTRIBUTION,COMMUNICATION,RECEIPT,DOCUMENT,NOTICE,PROFILE",
    val financeAdminModulesCsv: String = "HOME,FUND,INVESTMENT,LIVESTOCK,PROFIT_DISTRIBUTION,COMMUNICATION,RECEIPT,DOCUMENT,CASH,EXPENSE,TRANSACTION,REPORTS,NOTICE,PROFILE",
    val memberModulesCsv: String = "HOME,GROUP,INVESTMENT,LIVESTOCK,PROFIT_DISTRIBUTION,COMMUNICATION,RECEIPT,DOCUMENT,NOTICE,PROFILE",
    val memberAdminCanManageMembers: Boolean = true,
    val memberAdminCanManageFinance: Boolean = false,
    val memberAdminCanManageNotices: Boolean = true,
    val financeAdminCanManageMembers: Boolean = false,
    val financeAdminCanManageFinance: Boolean = true,
    val financeAdminCanManageNotices: Boolean = true,
    val memberCanManageMembers: Boolean = false,
    val memberCanManageFinance: Boolean = false,
    val memberCanManageNotices: Boolean = false,
    // Multi-Device Cloud Sync Settings
    val cloudSyncEnabled: Boolean = false,
    val cloudSyncEndpoint: String = "",
    val lastSyncTimestamp: Long = 0L
) {
    fun roleModules(role: UserRole): Set<AppModule> {
        return when (role) {
            UserRole.SUPER_ADMIN -> AppModule.entries.toSet()
            UserRole.MEMBER_ADMIN -> AppModule.parseCsv(memberAdminModulesCsv)
            UserRole.FINANCE_ADMIN -> AppModule.parseCsv(financeAdminModulesCsv)
            UserRole.MEMBER -> AppModule.parseCsv(memberModulesCsv)
        }
    }

    fun roleCanManageMembers(role: UserRole): Boolean = when (role) {
        UserRole.SUPER_ADMIN -> true
        UserRole.MEMBER_ADMIN -> memberAdminCanManageMembers
        UserRole.FINANCE_ADMIN -> financeAdminCanManageMembers
        UserRole.MEMBER -> memberCanManageMembers
    }

    fun roleCanManageFinance(role: UserRole): Boolean = when (role) {
        UserRole.SUPER_ADMIN -> true
        UserRole.MEMBER_ADMIN -> memberAdminCanManageFinance
        UserRole.FINANCE_ADMIN -> financeAdminCanManageFinance
        UserRole.MEMBER -> memberCanManageFinance
    }

    fun roleCanManageNotices(role: UserRole): Boolean = when (role) {
        UserRole.SUPER_ADMIN -> true
        UserRole.MEMBER_ADMIN -> memberAdminCanManageNotices
        UserRole.FINANCE_ADMIN -> financeAdminCanManageNotices
        UserRole.MEMBER -> memberCanManageNotices
    }
}

enum class UnifiedTxType(val label: String, val isIncome: Boolean, val color: Color) {
    FUND("Fund Contribution", true, RsgStaticColors.GoldPrimary),
    INVESTMENT("Investment", false, RsgStaticColors.CyanGlow),
    CASH_IN("Cash In", true, RsgStaticColors.EmeraldGlow),
    CASH_OUT("Cash Out", false, RsgStaticColors.CoralGlow),
    EXPENSE("Expense", false, RsgStaticColors.RoseGlow),
    LIVESTOCK_PURCHASE("Livestock Purchase", false, RsgStaticColors.CoralGlow),
    LIVESTOCK_EXPENSE("Livestock Expense", false, RsgStaticColors.RoseGlow),
    LIVESTOCK_SALE("Livestock Sale", true, RsgStaticColors.EmeraldGlow),
    LIVESTOCK_PAYOUT("Caretaker Profit Payout", false, RsgStaticColors.GoldWarm)
}

data class UnifiedTransaction(
    val uniqueKey: String,
    val sourceId: Long,
    val type: UnifiedTxType,
    val amount: Double,
    val date: String,
    val description: String,
    val categoryOrSub: String,
    val memberId: String,
    val memberName: String,
    val addedBy: String,
    val status: String,
    val timestamp: Long
)

data class MemberContributionSummary(
    val member: MemberEntity,
    val totalAmount: Double,
    val contributionCount: Int,
    val lastContributionDate: String,
    val sharePercentage: Float
)

data class MonthlyReportRow(
    val yearMonth: String,
    val fundTotal: Double,
    val cashInTotal: Double,
    val expenseTotal: Double,
    val cashOutTotal: Double,
    val investedTotal: Double = 0.0
) {
    val totalIncome: Double get() = fundTotal + cashInTotal
    val totalOutflow: Double get() = expenseTotal + cashOutTotal + investedTotal
    val netFlow: Double get() = totalIncome - totalOutflow
}

data class OfficialReceiptData(
    val receiptNumber: String,
    val date: String,
    val recipientName: String,
    val memberId: String,
    val recipientEmail: String = "",
    val mobile: String,
    val receiptCategory: String, // e.g., "Group Fund Deposit", "Expense Voucher", "Investment Allocation"
    val paymentMethod: String, // e.g., "Cash", "bKash", "Nagad", "Bank Transfer"
    val amount: Double,
    val projectOrReference: String,
    val description: String,
    val issuedBy: String,
    val status: String = "VERIFIED",
    val isIncomeFlow: Boolean = true
)

