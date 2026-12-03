package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlin.math.abs

object LivestockConstants {
    const val DEFAULT_OWNER = "Rising Star Group (RSG)"

    val ANIMAL_CATEGORIES = listOf("Cow", "Goat", "Other")
    val ANIMAL_GENDERS = listOf("Male", "Female")
    val ANIMAL_STATUSES = listOf("ACTIVE", "SOLD", "MISSING", "DECEASED", "TRANSFERRED")

    val EXPENSE_CATEGORIES = listOf(
        "Food",
        "Medicine",
        "Veterinary Treatment",
        "Transportation",
        "Other"
    )

    val HEALTH_RECORD_TYPES = listOf("HEALTH", "VACCINATION", "TREATMENT")

    const val APPROVAL_PENDING = "PENDING"
    const val APPROVAL_VERIFIED = "VERIFIED"
    const val APPROVAL_APPROVED = "APPROVED"
    const val APPROVAL_REJECTED = "REJECTED"

    const val PAYOUT_UNPAID = "UNPAID"
    const val PAYOUT_APPROVED = "APPROVED"
    const val PAYOUT_PAID = "PAID"
}

@Entity(tableName = "lv_caretakers")
data class LivestockCaretakerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val caretakerCode: String,
    val name: String,
    val phone: String = "",
    val address: String = "",
    val agreementDate: String = "",
    val responsibilities: String = "",
    val defaultProfitSharePercent: Double = 50.0,
    val status: String = "ACTIVE", // ACTIVE, INACTIVE
    val notes: String = "",
    val createdBy: String = "Admin",
    val isDeleted: Boolean = false,
    val deletedAt: Long = 0L,
    val deletedBy: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "lv_animals")
data class LivestockAnimalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val animalCode: String, // e.g., RSG-LV-001
    val category: String = "Cow", // Cow, Goat, Other
    val photoDataUri: String? = null,
    val breed: String = "",
    val ageLabel: String = "",
    val gender: String = "Male",
    val identifyingMarks: String = "",
    val purchaseDate: String = "",
    val purchasePrice: Double = 0.0,
    val sellerName: String = "",
    val sellerPhone: String = "",
    val sellerAddress: String = "",
    val purchaseApprovalStatus: String = LivestockConstants.APPROVAL_PENDING, // PENDING, VERIFIED, APPROVED, REJECTED
    val purchaseVerifiedBy: String = "",
    val purchaseApprovedBy: String = "",
    val purchasePostedKey: String = "", // Unique posting key e.g. LV_PUR_<animalCode>
    val currentCaretakerCode: String = "",
    val currentCaretakerName: String = "",
    val location: String = "",
    val ownershipOwner: String = LivestockConstants.DEFAULT_OWNER,
    val ownershipTransferRequestedTo: String = "",
    val ownershipTransferReason: String = "",
    val ownershipTransferApprovedBy: String = "",
    val status: String = "ACTIVE", // ACTIVE, SOLD, MISSING, DECEASED, TRANSFERRED
    val notes: String = "",
    val createdBy: String = "Admin",
    val isDeleted: Boolean = false,
    val deletedAt: Long = 0L,
    val deletedBy: String = "",
    val timestamp: Long = System.currentTimeMillis()
) {
    val isPurchaseApproved: Boolean
        get() = purchaseApprovalStatus.equals(LivestockConstants.APPROVAL_APPROVED, ignoreCase = true)

    val isPurchaseActiveCost: Boolean
        get() = !isDeleted && !purchaseApprovalStatus.equals(LivestockConstants.APPROVAL_REJECTED, ignoreCase = true)
}

@Entity(tableName = "lv_agreements")
data class LivestockAgreementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val agreementCode: String, // e.g., RSG-AGR-001
    val caretakerCode: String,
    val caretakerName: String = "",
    val animalCodesCsv: String = "",
    val agreementDate: String = "",
    val endDate: String = "",
    val responsibilities: String = "",
    val rsgSharePercent: Double = 50.0,
    val caretakerSharePercent: Double = 50.0,
    val ownershipClause: String = "All purchased livestock remain the sole legal property of Rising Star Group (RSG). Caretaker acts solely as custodian until authorized ownership transfer or sale.",
    val documentTitle: String = "",
    val fileName: String = "",
    val localPdfPath: String = "",
    val pdfBase64: String = "",
    val approvalStatus: String = LivestockConstants.APPROVAL_APPROVED,
    val approvedBy: String = "",
    val createdBy: String = "Admin",
    val isDeleted: Boolean = false,
    val deletedAt: Long = 0L,
    val deletedBy: String = "",
    val timestamp: Long = System.currentTimeMillis()
) {
    fun assignedAnimalCodes(): List<String> =
        animalCodesCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }.distinct()
}

@Entity(tableName = "lv_health_records")
data class LivestockHealthRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recordCode: String, // e.g., RSG-HL-001
    val animalCode: String,
    val recordType: String = "VACCINATION", // HEALTH, VACCINATION, TREATMENT
    val date: String = "",
    val title: String = "",
    val vetOrClinic: String = "",
    val costHint: Double = 0.0,
    val nextDueDate: String = "",
    val notes: String = "",
    val recordedBy: String = "Admin",
    val isDeleted: Boolean = false,
    val deletedAt: Long = 0L,
    val deletedBy: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "lv_expenses")
data class LivestockExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val expenseCode: String, // e.g., RSG-LVE-001
    val animalCode: String,
    val expenseDate: String = "",
    val category: String = "Food", // Food, Medicine, Veterinary Treatment, Transportation, Other
    val amount: Double = 0.0,
    val description: String = "",
    val receiptPhotoDataUri: String? = null,
    val createdBy: String = "Admin",
    val approvalStatus: String = LivestockConstants.APPROVAL_PENDING, // PENDING, VERIFIED, APPROVED, REJECTED
    val verifiedBy: String = "",
    val approvedBy: String = "",
    val postedTransactionKey: String = "", // LV_EXP_<expenseCode>
    val isDeleted: Boolean = false,
    val deletedAt: Long = 0L,
    val deletedBy: String = "",
    val timestamp: Long = System.currentTimeMillis()
) {
    val isApproved: Boolean
        get() = !isDeleted && approvalStatus.equals(LivestockConstants.APPROVAL_APPROVED, ignoreCase = true)
}

@Entity(tableName = "lv_sales")
data class LivestockSaleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val saleCode: String, // e.g., RSG-LVS-001
    val animalCode: String,
    val saleDate: String = "",
    val buyerName: String = "",
    val buyerPhone: String = "",
    val buyerAddress: String = "",
    val salePrice: Double = 0.0,
    val notes: String = "",
    val createdBy: String = "Admin",
    val approvalStatus: String = LivestockConstants.APPROVAL_PENDING, // PENDING, VERIFIED, APPROVED, REJECTED
    val verifiedBy: String = "",
    val approvedBy: String = "",
    val postedTransactionKey: String = "", // LV_SALE_<saleCode>
    val isDeleted: Boolean = false,
    val deletedAt: Long = 0L,
    val deletedBy: String = "",
    val timestamp: Long = System.currentTimeMillis()
) {
    val isApproved: Boolean
        get() = !isDeleted && approvalStatus.equals(LivestockConstants.APPROVAL_APPROVED, ignoreCase = true)
}

@Entity(tableName = "lv_profit_distributions")
data class LivestockProfitDistributionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val distributionCode: String, // e.g., RSG-LVP-001
    val animalCode: String,
    val saleCode: String,
    val caretakerCode: String = "",
    val caretakerName: String = "",
    val agreementCode: String = "",
    val salePrice: Double = 0.0,
    val purchaseCost: Double = 0.0,
    val approvedExpensesTotal: Double = 0.0,
    val rsgCapitalReturned: Double = 0.0,
    val netProfitOrLoss: Double = 0.0,
    val rsgSharePercent: Double = 50.0,
    val caretakerSharePercent: Double = 50.0,
    val rsgProfitShare: Double = 0.0,
    val caretakerProfitShare: Double = 0.0,
    val paidToCaretakerAmount: Double = 0.0,
    val unpaidToCaretakerAmount: Double = 0.0,
    val paymentStatus: String = LivestockConstants.PAYOUT_UNPAID, // UNPAID, APPROVED, PAID
    val approvalStatus: String = LivestockConstants.APPROVAL_PENDING, // PENDING, APPROVED, REJECTED
    val approvedBy: String = "",
    val paidDate: String = "",
    val transactionId: String = "",
    val receiptNumber: String = "",
    val paidBy: String = "",
    val paymentMethod: String = "Cash",
    val notes: String = "",
    val postedTransactionKey: String = "", // LV_PAY_<distributionCode>
    val isDeleted: Boolean = false,
    val deletedAt: Long = 0L,
    val deletedBy: String = "",
    val timestamp: Long = System.currentTimeMillis()
) {
    val isPaid: Boolean
        get() = !isDeleted &&
            paymentStatus.equals(LivestockConstants.PAYOUT_PAID, ignoreCase = true) &&
            postedTransactionKey.isNotBlank()
}

@Entity(tableName = "lv_history_logs")
data class LivestockHistoryLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val historyCode: String,
    val animalCode: String,
    val date: String,
    val time: String,
    val eventType: String, // PURCHASE, APPROVAL, CARETAKER, HEALTH, EXPENSE, SALE, PROFIT_DIST, PAYOUT, OWNERSHIP_TRANSFER, EDIT, DELETE
    val title: String,
    val details: String,
    val amountEffect: Double = 0.0,
    val actorName: String,
    val actorRole: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class LivestockProfitBreakdown(
    val salePrice: Double,
    val purchaseCost: Double,
    val approvedExpensesTotal: Double,
    val rsgCapitalReturned: Double,
    val capitalShortfallLoss: Double,
    val netProfitOrLoss: Double,
    val rsgSharePercent: Double,
    val caretakerSharePercent: Double,
    val rsgProfitShare: Double,
    val caretakerProfitShare: Double
) {
    val isProfit: Boolean get() = netProfitOrLoss > 0.0001
    val isLoss: Boolean get() = netProfitOrLoss < -0.0001
}

object LivestockFinanceCalculator {
    fun calculateProfitBreakdown(
        salePrice: Double,
        purchaseCost: Double,
        approvedExpensesTotal: Double,
        rsgSharePercentRaw: Double,
        caretakerSharePercentRaw: Double
    ): LivestockProfitBreakdown {
        val safeRsgPct = rsgSharePercentRaw.coerceIn(0.0, 100.0)
        val safeCarePct = if (abs((safeRsgPct + caretakerSharePercentRaw) - 100.0) <= 0.01) {
            caretakerSharePercentRaw.coerceIn(0.0, 100.0)
        } else {
            (100.0 - safeRsgPct).coerceIn(0.0, 100.0)
        }
        val totalCapital = (purchaseCost + approvedExpensesTotal).coerceAtLeast(0.0)
        val netProfitOrLoss = salePrice - totalCapital
        val capitalReturned = salePrice.coerceAtMost(totalCapital).coerceAtLeast(0.0)
        val shortfall = (totalCapital - capitalReturned).coerceAtLeast(0.0)
        val distributableProfit = netProfitOrLoss.coerceAtLeast(0.0)
        val rsgProfit = distributableProfit * (safeRsgPct / 100.0)
        val caretakerProfit = distributableProfit * (safeCarePct / 100.0)
        return LivestockProfitBreakdown(
            salePrice = salePrice,
            purchaseCost = purchaseCost,
            approvedExpensesTotal = approvedExpensesTotal,
            rsgCapitalReturned = capitalReturned,
            capitalShortfallLoss = shortfall,
            netProfitOrLoss = netProfitOrLoss,
            rsgSharePercent = safeRsgPct,
            caretakerSharePercent = safeCarePct,
            rsgProfitShare = rsgProfit,
            caretakerProfitShare = caretakerProfit
        )
    }
}

data class AnimalFinancialSummary(
    val animal: LivestockAnimalEntity,
    val caretaker: LivestockCaretakerEntity?,
    val agreement: LivestockAgreementEntity?,
    val approvedExpenses: Double,
    val pendingExpenses: Double,
    val sale: LivestockSaleEntity?,
    val distribution: LivestockProfitDistributionEntity?,
    val healthCount: Int,
    val realizedNetProfitOrLoss: Double?,
    val rsgCapitalReturned: Double
) {
    val totalInvestedInAnimal: Double
        get() = (if (animal.isPurchaseApproved) animal.purchasePrice else 0.0) + approvedExpenses
}

data class CaretakerFinancialSummary(
    val caretaker: LivestockCaretakerEntity,
    val assignedAnimals: List<LivestockAnimalEntity>,
    val activeAnimalCount: Int,
    val agreements: List<LivestockAgreementEntity>,
    val distributions: List<LivestockProfitDistributionEntity>,
    val totalCaretakerShareEarned: Double,
    val totalPaidToCaretaker: Double,
    val totalUnpaidToCaretaker: Double
)

data class LivestockDashboardSummary(
    val totalActiveAnimals: Int = 0,
    val totalAnimalCount: Int = 0,
    val animalsAssignedToCaretakers: Int = 0,
    val totalPurchaseInvestmentApproved: Double = 0.0,
    val totalPurchaseInvestmentPending: Double = 0.0,
    val totalApprovedLivestockExpenses: Double = 0.0,
    val totalPendingLivestockExpenses: Double = 0.0,
    val totalApprovedSales: Double = 0.0,
    val totalPendingSales: Double = 0.0,
    val totalRsgCapitalReturned: Double = 0.0,
    val realizedNetProfitOrLoss: Double = 0.0,
    val totalRsgProfitShare: Double = 0.0,
    val totalCaretakerProfitShare: Double = 0.0,
    val paidCaretakerPayments: Double = 0.0,
    val outstandingCaretakerPayments: Double = 0.0
)

data class LivestockMutationOutcome(
    val success: Boolean,
    val message: String,
    val cloudOutcome: CloudWriteOutcome = CloudWriteOutcome(savedLocally = false)
)
