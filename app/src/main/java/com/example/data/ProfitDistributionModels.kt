package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlin.math.floor
import kotlin.math.round
import kotlin.math.roundToLong

object ProfitDistributionConstants {
    const val GROUP_SHARE_PCT = 38.0
    const val SHAREHOLDER_SHARE_PCT = 60.0
    const val WELFARE_SHARE_PCT = 2.0

    const val STATUS_DRAFT = "DRAFT"
    const val STATUS_PENDING = "PENDING"
    const val STATUS_APPROVED = "APPROVED"
    const val STATUS_REJECTED = "REJECTED"

    const val STAGE_DRAFT = "DRAFT"
    const val STAGE_FINANCIAL_VERIFIED = "FINANCIAL_VERIFIED"
    const val STAGE_PENDING_APPROVAL = "PENDING_APPROVAL"
    const val STAGE_APPROVED = "APPROVED"
    const val STAGE_REJECTED = "REJECTED"

    const val PAYOUT_UNPAID = "UNPAID"
    const val PAYOUT_PARTIAL = "PARTIAL"
    const val PAYOUT_PAID = "PAID"

    const val BASIS_VERIFIED_DEPOSITED = "VERIFIED_DEPOSITED_FUND"
    const val BASIS_ALL_DEPOSITED = "ALL_DEPOSITED_FUND"

    const val SYNC_SYNCED = "SYNCED"
    const val SYNC_PENDING = "PENDING_SYNC"
    const val SYNC_CONFLICT = "CONFLICT"

    val EXCLUDED_CONTRIBUTION_STATUSES = setOf("WITHDRAWN", "REVERSED", "REJECTED", "CANCELLED")

    // Group Fund Categories
    const val GROUP_CAT_ALLOCATION = "ALLOCATION"
    const val GROUP_CAT_ADJUSTMENT = "ADJUSTMENT"
    const val GROUP_CAT_INVESTMENT = "BUSINESS_INVESTMENT"
    const val GROUP_CAT_EXPENSE = "BUSINESS_EXPENSE"
    const val GROUP_CAT_TRANSFER = "FUND_TRANSFER"
    const val GROUP_CAT_REVERSAL = "REVERSAL"

    // Human Welfare Fund Categories
    const val WELFARE_CAT_ALLOCATION = "ALLOCATION"
    const val WELFARE_CAT_DONATION = "DONATION"
    const val WELFARE_CAT_HUMANITARIAN = "HUMANITARIAN"
    const val WELFARE_CAT_MEDICAL = "MEDICAL"
    const val WELFARE_CAT_EMERGENCY = "EMERGENCY"
    const val WELFARE_CAT_OTHER = "OTHER_WELFARE"
    const val WELFARE_CAT_ADJUSTMENT = "ADJUSTMENT"
    const val WELFARE_CAT_REVERSAL = "REVERSAL"
}

@Entity(tableName = "pd_periods")
data class ProfitPeriodEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val periodCode: String, // e.g., RSG-PER-2026Q4
    val title: String,
    val startDate: String = "",
    val endDate: String = "",
    val profitSource: String = "CONSOLIDATED", // CONSOLIDATED, INVESTMENTS, LIVESTOCK, MANUAL_VERIFIED
    val verifiedNetProfit: Double = 0.0,
    val status: String = "OPEN", // OPEN, DISTRIBUTED, CLOSED
    val verifiedBy: String = "",
    val createdBy: String = "Admin",
    val syncStatus: String = ProfitDistributionConstants.SYNC_SYNCED,
    val isDeleted: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "pd_runs")
data class ProfitDistributionRunEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val runCode: String, // e.g., RSG-PDF-001
    val title: String,
    val netDistributableProfit: Double = 0.0,
    val groupAllocation: Double = 0.0, // 38%
    val shareholderAllocation: Double = 0.0, // 60%
    val welfareAllocation: Double = 0.0, // 2%
    val approvalStatus: String = ProfitDistributionConstants.STATUS_PENDING,
    val approvedBy: String = "",
    val date: String = "",
    val createdBy: String = "Admin",
    val eligibleInvestmentBasis: String = ProfitDistributionConstants.BASIS_VERIFIED_DEPOSITED,
    val adjustmentNote: String = "",
    val adjustedBy: String = "",
    val periodCode: String = "",
    val profitSource: String = "CONSOLIDATED",
    val workflowStage: String = ProfitDistributionConstants.STAGE_APPROVED,
    val verifiedBy: String = "",
    val syncStatus: String = ProfitDistributionConstants.SYNC_SYNCED,
    val isDeleted: Boolean = false,
    val deletedAt: Long = 0L,
    val timestamp: Long = System.currentTimeMillis()
) {
    val isApproved: Boolean
        get() = approvalStatus.equals(ProfitDistributionConstants.STATUS_APPROVED, ignoreCase = true)

    val isPending: Boolean
        get() = approvalStatus.equals(ProfitDistributionConstants.STATUS_PENDING, ignoreCase = true) ||
            approvalStatus.equals(ProfitDistributionConstants.STATUS_DRAFT, ignoreCase = true)

    val isDraft: Boolean
        get() = workflowStage.equals(ProfitDistributionConstants.STAGE_DRAFT, ignoreCase = true) ||
            approvalStatus.equals(ProfitDistributionConstants.STATUS_DRAFT, ignoreCase = true)

    val isFinanciallyVerified: Boolean
        get() = workflowStage.equals(ProfitDistributionConstants.STAGE_FINANCIAL_VERIFIED, ignoreCase = true)

    val isRejected: Boolean
        get() = approvalStatus.equals(ProfitDistributionConstants.STATUS_REJECTED, ignoreCase = true)
}

@Entity(tableName = "pd_shareholder_statements")
data class ShareholderStatementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val runCode: String,
    val memberId: String,
    val memberName: String,
    val eligibleInvestment: Double = 0.0,
    val investmentPercentage: Double = 0.0,
    val profitEntitlement: Double = 0.0,
    val adjustmentAmount: Double = 0.0,
    val adjustmentReason: String = "",
    val totalPaid: Double = 0.0,
    val remainingPayable: Double = 0.0,
    val paymentStatus: String = ProfitDistributionConstants.PAYOUT_UNPAID,
    val lastPaymentDate: String = "",
    val syncStatus: String = ProfitDistributionConstants.SYNC_SYNCED,
    val isDeleted: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
) {
    val effectiveEntitlement: Double
        get() = ((profitEntitlement + adjustmentAmount).coerceAtLeast(0.0) * 100.0).roundToLong() / 100.0
}

@Entity(tableName = "pd_payments")
data class ProfitPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val paymentCode: String, // e.g., RSG-PDP-001
    val runCode: String,
    val memberId: String,
    val memberName: String,
    val amountPaid: Double = 0.0,
    val paymentDate: String = "",
    val paymentMethod: String = "Cash",
    val receiptNumber: String = "",
    val transactionId: String = "",
    val notes: String = "",
    val paidBy: String = "",
    val approvalStatus: String = ProfitDistributionConstants.STATUS_APPROVED,
    val approvedBy: String = "",
    val isAdjustment: Boolean = false,
    val adjustmentReason: String = "",
    val postedTransactionKey: String = "",
    val syncStatus: String = ProfitDistributionConstants.SYNC_SYNCED,
    val isDeleted: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
) {
    val isApproved: Boolean
        get() = approvalStatus.equals(ProfitDistributionConstants.STATUS_APPROVED, ignoreCase = true)

    val isPending: Boolean
        get() = approvalStatus.equals(ProfitDistributionConstants.STATUS_PENDING, ignoreCase = true)
}

interface LedgerEntryItem {
    val id: Long
    val txCode: String
    val runCode: String
    val type: String
    val category: String
    val amount: Double
    val date: String
    val description: String
    val recipientOrTarget: String
    val documentRef: String
    val addedBy: String
    val approvalStatus: String
    val approvedBy: String
    val isAdjustment: Boolean
    val adjustmentReason: String
    val syncStatus: String
    val isDeleted: Boolean
    val timestamp: Long
}

@Entity(tableName = "pd_group_ledger")
data class GroupLedgerEntity(
    @PrimaryKey(autoGenerate = true) override val id: Long = 0,
    override val txCode: String, // RSG-PDG-001
    override val runCode: String = "",
    override val type: String = "ALLOCATION", // ALLOCATION, ADDITION, SPEND, ADJUSTMENT
    override val category: String = ProfitDistributionConstants.GROUP_CAT_ALLOCATION,
    override val amount: Double = 0.0,
    override val date: String = "",
    override val description: String = "",
    override val recipientOrTarget: String = "",
    override val documentRef: String = "",
    override val addedBy: String = "Admin",
    override val approvalStatus: String = ProfitDistributionConstants.STATUS_APPROVED,
    override val approvedBy: String = "",
    override val isAdjustment: Boolean = false,
    override val adjustmentReason: String = "",
    override val syncStatus: String = ProfitDistributionConstants.SYNC_SYNCED,
    override val isDeleted: Boolean = false,
    override val timestamp: Long = System.currentTimeMillis()
) : LedgerEntryItem

@Entity(tableName = "pd_welfare_ledger")
data class WelfareLedgerEntity(
    @PrimaryKey(autoGenerate = true) override val id: Long = 0,
    override val txCode: String, // RSG-PDW-001
    override val runCode: String = "",
    override val type: String = "ALLOCATION", // ALLOCATION, ADDITION, SPEND, ADJUSTMENT
    override val category: String = ProfitDistributionConstants.WELFARE_CAT_ALLOCATION,
    override val amount: Double = 0.0,
    override val date: String = "",
    override val description: String = "",
    val recipientName: String = "",
    override val documentRef: String = "",
    override val addedBy: String = "Admin",
    override val approvalStatus: String = ProfitDistributionConstants.STATUS_APPROVED,
    override val approvedBy: String = "",
    override val isAdjustment: Boolean = false,
    override val adjustmentReason: String = "",
    override val syncStatus: String = ProfitDistributionConstants.SYNC_SYNCED,
    override val isDeleted: Boolean = false,
    override val timestamp: Long = System.currentTimeMillis()
) : LedgerEntryItem {
    override val recipientOrTarget: String
        get() = recipientName
}

@Entity(tableName = "pd_ledger")
data class ProfitLedgerEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val txId: String, // Unique Ledger ID e.g., RSG-PDL-0001
    val runCode: String = "",
    val periodCode: String = "",
    val memberId: String = "",
    val transactionType: String, // NET_PROFIT_VERIFIED, SHAREHOLDER_POOL_60, MEMBER_ALLOCATION, GROUP_ALLOCATION_38, WELFARE_ALLOCATION_2, MEMBER_PAYMENT, GROUP_EXPENSE, WELFARE_EXPENSE, ADJUSTMENT, REVERSAL
    val amount: Double = 0.0,
    val date: String = "",
    val dateTime: String = "",
    val userId: String = "",
    val userName: String = "",
    val description: String = "",
    val approvalStatus: String = ProfitDistributionConstants.STATUS_APPROVED,
    val auditHistory: String = "",
    val syncStatus: String = ProfitDistributionConstants.SYNC_SYNCED,
    val isDeleted: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "pd_approvals")
data class DistributionApprovalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val approvalCode: String, // RSG-PDA-0001
    val runCode: String = "",
    val targetType: String = "DISTRIBUTION_RUN", // DISTRIBUTION_RUN, PROFIT_PAYMENT, GROUP_LEDGER, WELFARE_LEDGER
    val targetCode: String = "",
    val stage: String = ProfitDistributionConstants.STAGE_APPROVED,
    val decision: String = "APPROVED", // DRAFT_SAVED, VERIFIED, SUBMITTED, APPROVED, REJECTED, ADJUSTED, REVERSED
    val actorMemberId: String = "",
    val actorName: String = "",
    val actorRole: String = "",
    val remarks: String = "",
    val dateTime: String = "",
    val syncStatus: String = ProfitDistributionConstants.SYNC_SYNCED,
    val timestamp: Long = System.currentTimeMillis()
)

data class ProfitDistributionBreakdown(
    val netProfit: Double,
    val groupAllocation: Double,
    val shareholderAllocation: Double,
    val welfareAllocation: Double
)

data class ShareholderAllocationResult(
    val memberId: String,
    val eligibleInvestment: Double,
    val investmentPercentage: Double,
    val profitEntitlement: Double
)

data class EligibleInvestmentSummary(
    val memberId: String,
    val eligibleAmount: Double,
    val excludedWithdrawnAmount: Double,
    val investmentPercentage: Double,
    val contributionCount: Int
)

data class MemberProfitAggregateRow(
    val member: MemberEntity,
    val totalInvestmentAmount: Double,
    val excludedInvestmentAmount: Double,
    val investmentPercentage: Double,
    val totalProfitEarned: Double,
    val totalProfitPaid: Double,
    val remainingProfitPayable: Double,
    val latestDistributionDate: String,
    val statements: List<ShareholderStatementEntity>,
    val investmentsHistory: List<FundContributionEntity>,
    val paymentHistory: List<ProfitPaymentEntity>
)

object ProfitDistributionCalculator {

    private fun round2(value: Double): Double = round(value * 100.0) / 100.0

    fun filterEligibleContributions(
        contributions: List<FundContributionEntity>,
        eligibleInvestmentBasis: String
    ): Pair<List<FundContributionEntity>, List<FundContributionEntity>> {
        val seenKeys = HashSet<String>()
        val deduped = contributions.filter { item ->
            val key = "${item.id}_${item.memberId.trim().uppercase()}_${item.date}_${item.amount}_${item.description.trim().lowercase()}"
            seenKeys.add(key)
        }
        val activePool = mutableListOf<FundContributionEntity>()
        val excludedPool = mutableListOf<FundContributionEntity>()

        deduped.forEach { c ->
            val st = c.status.trim().uppercase()
            val isWithdrawnOrReversed = st in ProfitDistributionConstants.EXCLUDED_CONTRIBUTION_STATUSES || c.amount <= 0.0
            if (isWithdrawnOrReversed) {
                excludedPool.add(c)
            } else if (eligibleInvestmentBasis == ProfitDistributionConstants.BASIS_ALL_DEPOSITED) {
                activePool.add(c)
            } else if (st == "VERIFIED" || st.isBlank()) {
                activePool.add(c)
            } else {
                excludedPool.add(c)
            }
        }
        return activePool to excludedPool
    }

    fun calculateLiveMemberInvestments(
        members: List<MemberEntity>,
        contributions: List<FundContributionEntity>,
        eligibleInvestmentBasis: String = ProfitDistributionConstants.BASIS_VERIFIED_DEPOSITED
    ): List<EligibleInvestmentSummary> {
        val activeMembers = members.filter { it.isActive }
        val (eligible, excluded) = filterEligibleContributions(contributions, eligibleInvestmentBasis)

        val memberRaw = activeMembers.map { m ->
            val mEligible = eligible.filter { it.memberId.equals(m.memberId, ignoreCase = true) }
            val mExcluded = excluded.filter { it.memberId.equals(m.memberId, ignoreCase = true) }
            Triple(m.memberId, round2(mEligible.sumOf { it.amount }), round2(mExcluded.sumOf { it.amount }) to mEligible.size)
        }
        val totalEligible = memberRaw.sumOf { it.second }
        return memberRaw.map { (memberId, eligibleSum, excludedAndCount) ->
            val pct = if (totalEligible > 0.0) round2((eligibleSum / totalEligible) * 100.0) else 0.0
            EligibleInvestmentSummary(
                memberId = memberId,
                eligibleAmount = eligibleSum,
                excludedWithdrawnAmount = excludedAndCount.first,
                investmentPercentage = pct,
                contributionCount = excludedAndCount.second
            )
        }
    }

    /**
     * Divides netProfit into 38% Group Fund, 60% Shareholders, and 2% Human Welfare Fund
     * using largest-remainder cent reconciliation so the sum ALWAYS equals netProfit strictly.
     */
    fun calculateBreakdown(netProfit: Double): ProfitDistributionBreakdown {
        val totalCents = round(netProfit.coerceAtLeast(0.0) * 100.0).toLong()
        val safeProfit = totalCents / 100.0
        if (totalCents <= 0L) {
            return ProfitDistributionBreakdown(0.0, 0.0, 0.0, 0.0)
        }

        val rawShares = doubleArrayOf(
            totalCents * (ProfitDistributionConstants.GROUP_SHARE_PCT / 100.0),
            totalCents * (ProfitDistributionConstants.SHAREHOLDER_SHARE_PCT / 100.0),
            totalCents * (ProfitDistributionConstants.WELFARE_SHARE_PCT / 100.0)
        )
        val floorCents = LongArray(3) { i -> floor(rawShares[i]).toLong() }
        val remainders = DoubleArray(3) { i -> rawShares[i] - floorCents[i] }
        var diff = totalCents - floorCents.sum()

        val order = listOf(1, 0, 2).sortedByDescending { remainders[it] }
        var idx = 0
        while (diff > 0L) {
            floorCents[order[idx % 3]] += 1L
            diff -= 1L
            idx++
        }

        return ProfitDistributionBreakdown(
            netProfit = safeProfit,
            groupAllocation = floorCents[0] / 100.0,
            shareholderAllocation = floorCents[1] / 100.0,
            welfareAllocation = floorCents[2] / 100.0
        )
    }

    /**
     * Distributes the 60% shareholder pool strictly pro-rata by eligible investment
     * using largest-remainder cent reconciliation so total distributed profit ALWAYS equals
     * shareholderAllocation strictly. Never divides equally unless investments are equal.
     */
    fun calculateShareholderAllocations(
        shareholderAllocation: Double,
        eligibleInvestments: List<Pair<String, Double>>
    ): List<ShareholderAllocationResult> {
        val totalPoolCents = round(shareholderAllocation.coerceAtLeast(0.0) * 100.0).toLong()
        val cleanInvestments = eligibleInvestments.map { it.first to it.second.coerceAtLeast(0.0) }
        val totalEligible = cleanInvestments.sumOf { it.second }

        if (cleanInvestments.isEmpty()) return emptyList()
        if (totalEligible <= 0.0 || totalPoolCents <= 0L) {
            return cleanInvestments.map { (memberId, eligible) ->
                ShareholderAllocationResult(
                    memberId = memberId,
                    eligibleInvestment = round2(eligible),
                    investmentPercentage = 0.0,
                    profitEntitlement = 0.0
                )
            }
        }

        val exactCents = cleanInvestments.map { (_, eligible) ->
            (totalPoolCents.toDouble() * eligible) / totalEligible
        }
        val allocatedCents = exactCents.map { floor(it).toLong() }.toLongArray()
        val remainders = exactCents.indices.map { i -> exactCents[i] - allocatedCents[i] }
        var remainingCents = totalPoolCents - allocatedCents.sum()

        val priorityIndices = cleanInvestments.indices
            .filter { cleanInvestments[it].second > 0.0 }
            .sortedWith(
                compareByDescending<Int> { remainders[it] }
                    .thenByDescending { cleanInvestments[it].second }
                    .thenBy { cleanInvestments[it].first }
            )

        var k = 0
        while (remainingCents > 0L && priorityIndices.isNotEmpty()) {
            allocatedCents[priorityIndices[k % priorityIndices.size]] += 1L
            remainingCents -= 1L
            k++
        }

        return cleanInvestments.mapIndexed { i, (memberId, eligible) ->
            val pct = round2((eligible / totalEligible) * 100.0)
            ShareholderAllocationResult(
                memberId = memberId,
                eligibleInvestment = round2(eligible),
                investmentPercentage = pct,
                profitEntitlement = allocatedCents[i] / 100.0
            )
        }
    }
}

data class ProfitDistributionSummary(
    val totalNetProfit: Double = 0.0,
    val totalGroupAllocation: Double = 0.0,
    val totalShareholderAllocation: Double = 0.0,
    val totalWelfareAllocation: Double = 0.0,
    val totalAllocatedProfit: Double = 0.0,
    val totalPaidProfit: Double = 0.0,
    val remainingPayableProfit: Double = 0.0,
    val totalGroupSpent: Double = 0.0,
    val groupLedgerBalance: Double = 0.0,
    val totalWelfareReceived: Double = 0.0,
    val totalWelfareSpent: Double = 0.0,
    val welfareLedgerBalance: Double = 0.0,
    val approvedRunsCount: Int = 0,
    val pendingRunsCount: Int = 0,
    val draftRunsCount: Int = 0,
    val verifiedRunsCount: Int = 0,
    val pendingPaymentsCount: Int = 0,
    val totalPendingPaymentAmount: Double = 0.0,
    val currentPeriodCode: String = "",
    val currentPeriodTitle: String = "Current Period",
    val latestDistributionDate: String = "",
    val latestDistributionStatus: String = "READY",
    val groupOpeningBalance: Double = 0.0,
    val groupTotalMoneyReceived: Double = 0.0,
    val welfareOpeningBalance: Double = 0.0,
    val pendingSyncCount: Int = 0,
    val conflictSyncCount: Int = 0,
    val pendingNetProfit: Double = 0.0,
    val pendingGroupAllocation: Double = 0.0,
    val pendingShareholderAllocation: Double = 0.0,
    val pendingWelfareAllocation: Double = 0.0
)
