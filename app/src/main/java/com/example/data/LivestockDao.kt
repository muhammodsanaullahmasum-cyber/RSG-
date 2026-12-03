package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LivestockDao {

    // Caretakers
    @Query("SELECT * FROM lv_caretakers ORDER BY name ASC, timestamp DESC")
    fun getAllCaretakers(): Flow<List<LivestockCaretakerEntity>>

    @Query("SELECT * FROM lv_caretakers ORDER BY name ASC, timestamp DESC")
    suspend fun getAllCaretakersOnce(): List<LivestockCaretakerEntity>

    @Query("SELECT * FROM lv_caretakers WHERE LOWER(caretakerCode) = LOWER(:code) AND isDeleted = 0 LIMIT 1")
    suspend fun getCaretakerByCode(code: String): LivestockCaretakerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCaretaker(caretaker: LivestockCaretakerEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllCaretakers(items: List<LivestockCaretakerEntity>)

    @Update
    suspend fun updateCaretaker(caretaker: LivestockCaretakerEntity)

    @Query("DELETE FROM lv_caretakers")
    suspend fun deleteAllCaretakers()

    // Animals
    @Query("SELECT * FROM lv_animals ORDER BY purchaseDate DESC, timestamp DESC")
    fun getAllAnimals(): Flow<List<LivestockAnimalEntity>>

    @Query("SELECT * FROM lv_animals ORDER BY purchaseDate DESC, timestamp DESC")
    suspend fun getAllAnimalsOnce(): List<LivestockAnimalEntity>

    @Query("SELECT * FROM lv_animals WHERE LOWER(animalCode) = LOWER(:animalCode) AND isDeleted = 0 LIMIT 1")
    suspend fun getAnimalByCode(animalCode: String): LivestockAnimalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAnimal(animal: LivestockAnimalEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllAnimals(items: List<LivestockAnimalEntity>)

    @Update
    suspend fun updateAnimal(animal: LivestockAnimalEntity)

    @Query("DELETE FROM lv_animals")
    suspend fun deleteAllAnimals()

    // Agreements
    @Query("SELECT * FROM lv_agreements ORDER BY agreementDate DESC, timestamp DESC")
    fun getAllAgreements(): Flow<List<LivestockAgreementEntity>>

    @Query("SELECT * FROM lv_agreements ORDER BY agreementDate DESC, timestamp DESC")
    suspend fun getAllAgreementsOnce(): List<LivestockAgreementEntity>

    @Query("SELECT * FROM lv_agreements WHERE LOWER(agreementCode) = LOWER(:agreementCode) AND isDeleted = 0 LIMIT 1")
    suspend fun getAgreementByCode(agreementCode: String): LivestockAgreementEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAgreement(agreement: LivestockAgreementEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllAgreements(items: List<LivestockAgreementEntity>)

    @Update
    suspend fun updateAgreement(agreement: LivestockAgreementEntity)

    @Query("DELETE FROM lv_agreements")
    suspend fun deleteAllAgreements()

    // Health, Vaccination & Treatment Records
    @Query("SELECT * FROM lv_health_records ORDER BY date DESC, timestamp DESC")
    fun getAllHealthRecords(): Flow<List<LivestockHealthRecordEntity>>

    @Query("SELECT * FROM lv_health_records ORDER BY date DESC, timestamp DESC")
    suspend fun getAllHealthRecordsOnce(): List<LivestockHealthRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHealthRecord(record: LivestockHealthRecordEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllHealthRecords(items: List<LivestockHealthRecordEntity>)

    @Update
    suspend fun updateHealthRecord(record: LivestockHealthRecordEntity)

    @Query("DELETE FROM lv_health_records")
    suspend fun deleteAllHealthRecords()

    // Livestock Expenses
    @Query("SELECT * FROM lv_expenses ORDER BY expenseDate DESC, timestamp DESC")
    fun getAllLivestockExpenses(): Flow<List<LivestockExpenseEntity>>

    @Query("SELECT * FROM lv_expenses ORDER BY expenseDate DESC, timestamp DESC")
    suspend fun getAllLivestockExpensesOnce(): List<LivestockExpenseEntity>

    @Query("SELECT * FROM lv_expenses WHERE LOWER(expenseCode) = LOWER(:expenseCode) AND isDeleted = 0 LIMIT 1")
    suspend fun getLivestockExpenseByCode(expenseCode: String): LivestockExpenseEntity?

    @Query("SELECT * FROM lv_expenses WHERE LOWER(animalCode) = LOWER(:animalCode) AND isDeleted = 0 AND approvalStatus = 'APPROVED'")
    suspend fun getApprovedExpensesForAnimalOnce(animalCode: String): List<LivestockExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLivestockExpense(expense: LivestockExpenseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllLivestockExpenses(items: List<LivestockExpenseEntity>)

    @Update
    suspend fun updateLivestockExpense(expense: LivestockExpenseEntity)

    @Query("DELETE FROM lv_expenses")
    suspend fun deleteAllLivestockExpenses()

    // Livestock Sales
    @Query("SELECT * FROM lv_sales ORDER BY saleDate DESC, timestamp DESC")
    fun getAllLivestockSales(): Flow<List<LivestockSaleEntity>>

    @Query("SELECT * FROM lv_sales ORDER BY saleDate DESC, timestamp DESC")
    suspend fun getAllLivestockSalesOnce(): List<LivestockSaleEntity>

    @Query("SELECT * FROM lv_sales WHERE LOWER(animalCode) = LOWER(:animalCode) AND isDeleted = 0 AND approvalStatus != 'REJECTED' LIMIT 1")
    suspend fun findActiveOrPendingSaleForAnimal(animalCode: String): LivestockSaleEntity?

    @Query("SELECT * FROM lv_sales WHERE LOWER(saleCode) = LOWER(:saleCode) AND isDeleted = 0 LIMIT 1")
    suspend fun getLivestockSaleByCode(saleCode: String): LivestockSaleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLivestockSale(sale: LivestockSaleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllLivestockSales(items: List<LivestockSaleEntity>)

    @Update
    suspend fun updateLivestockSale(sale: LivestockSaleEntity)

    @Query("DELETE FROM lv_sales")
    suspend fun deleteAllLivestockSales()

    // Profit Distributions
    @Query("SELECT * FROM lv_profit_distributions ORDER BY timestamp DESC")
    fun getAllProfitDistributions(): Flow<List<LivestockProfitDistributionEntity>>

    @Query("SELECT * FROM lv_profit_distributions ORDER BY timestamp DESC")
    suspend fun getAllProfitDistributionsOnce(): List<LivestockProfitDistributionEntity>

    @Query("SELECT * FROM lv_profit_distributions WHERE LOWER(distributionCode) = LOWER(:distributionCode) AND isDeleted = 0 LIMIT 1")
    suspend fun getProfitDistributionByCode(distributionCode: String): LivestockProfitDistributionEntity?

    @Query("SELECT * FROM lv_profit_distributions WHERE LOWER(saleCode) = LOWER(:saleCode) AND isDeleted = 0 LIMIT 1")
    suspend fun getProfitDistributionBySaleCode(saleCode: String): LivestockProfitDistributionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfitDistribution(distribution: LivestockProfitDistributionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllProfitDistributions(items: List<LivestockProfitDistributionEntity>)

    @Update
    suspend fun updateProfitDistribution(distribution: LivestockProfitDistributionEntity)

    @Query("DELETE FROM lv_profit_distributions")
    suspend fun deleteAllProfitDistributions()

    // Animal Activity & Financial History Logs
    @Query("SELECT * FROM lv_history_logs ORDER BY timestamp DESC")
    fun getAllLivestockHistoryLogs(): Flow<List<LivestockHistoryLogEntity>>

    @Query("SELECT * FROM lv_history_logs ORDER BY timestamp DESC")
    suspend fun getAllLivestockHistoryLogsOnce(): List<LivestockHistoryLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLivestockHistoryLog(log: LivestockHistoryLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllLivestockHistoryLogs(items: List<LivestockHistoryLogEntity>)

    @Query("DELETE FROM lv_history_logs")
    suspend fun deleteAllLivestockHistoryLogs()

    // Bulk replace helpers for real-time Cloud Sync
    @Transaction
    suspend fun replaceCaretakersSynced(items: List<LivestockCaretakerEntity>) {
        deleteAllCaretakers()
        insertAllCaretakers(items)
    }

    @Transaction
    suspend fun replaceAnimalsSynced(items: List<LivestockAnimalEntity>) {
        deleteAllAnimals()
        insertAllAnimals(items)
    }

    @Transaction
    suspend fun replaceAgreementsSynced(items: List<LivestockAgreementEntity>) {
        deleteAllAgreements()
        insertAllAgreements(items)
    }

    @Transaction
    suspend fun replaceHealthRecordsSynced(items: List<LivestockHealthRecordEntity>) {
        deleteAllHealthRecords()
        insertAllHealthRecords(items)
    }

    @Transaction
    suspend fun replaceLivestockExpensesSynced(items: List<LivestockExpenseEntity>) {
        deleteAllLivestockExpenses()
        insertAllLivestockExpenses(items)
    }

    @Transaction
    suspend fun replaceLivestockSalesSynced(items: List<LivestockSaleEntity>) {
        deleteAllLivestockSales()
        insertAllLivestockSales(items)
    }

    @Transaction
    suspend fun replaceProfitDistributionsSynced(items: List<LivestockProfitDistributionEntity>) {
        deleteAllProfitDistributions()
        insertAllProfitDistributions(items)
    }

    @Transaction
    suspend fun replaceLivestockHistoryLogsSynced(items: List<LivestockHistoryLogEntity>) {
        deleteAllLivestockHistoryLogs()
        insertAllLivestockHistoryLogs(items)
    }

    // =========================================================================
    // ATOMIC FINANCIAL GUARDS (No Duplicate Sales / Approvals / Payouts)
    // =========================================================================

    @Transaction
    suspend fun approveAnimalPurchaseAtomic(
        animalCode: String,
        approverLabel: String
    ): LivestockAnimalEntity? {
        val current = getAnimalByCode(animalCode) ?: return null
        if (current.isDeleted) return null
        if (current.purchaseApprovalStatus.equals(LivestockConstants.APPROVAL_APPROVED, ignoreCase = true) &&
            current.purchasePostedKey.isNotBlank()
        ) {
            return null // Already approved & posted
        }
        val postKey = current.purchasePostedKey.ifBlank { "LV_PUR_${current.animalCode}" }
        val updated = current.copy(
            purchaseApprovalStatus = LivestockConstants.APPROVAL_APPROVED,
            purchaseApprovedBy = approverLabel,
            purchasePostedKey = postKey,
            timestamp = System.currentTimeMillis()
        )
        updateAnimal(updated)
        return updated
    }

    @Transaction
    suspend fun approveLivestockExpenseAtomic(
        expenseCode: String,
        approverLabel: String
    ): LivestockExpenseEntity? {
        val current = getLivestockExpenseByCode(expenseCode) ?: return null
        if (current.isDeleted) return null
        if (current.approvalStatus.equals(LivestockConstants.APPROVAL_APPROVED, ignoreCase = true) &&
            current.postedTransactionKey.isNotBlank()
        ) {
            return null // Prevent duplicate expense posting
        }
        val postKey = current.postedTransactionKey.ifBlank { "LV_EXP_${current.expenseCode}" }
        val updated = current.copy(
            approvalStatus = LivestockConstants.APPROVAL_APPROVED,
            approvedBy = approverLabel,
            postedTransactionKey = postKey,
            timestamp = System.currentTimeMillis()
        )
        updateLivestockExpense(updated)
        return updated
    }

    @Transaction
    suspend fun submitLivestockSaleAtomic(
        sale: LivestockSaleEntity
    ): LivestockSaleEntity? {
        val animal = getAnimalByCode(sale.animalCode) ?: return null
        if (animal.isDeleted) return null
        if (!animal.status.equals("ACTIVE", ignoreCase = true)) return null
        if (!animal.isPurchaseApproved) return null
        val existingSale = findActiveOrPendingSaleForAnimal(sale.animalCode)
        if (existingSale != null) return null // Prevent duplicate sale for same animal
        val saved = if (sale.id != 0L) sale else sale.copy(id = RsgSyncConstants.nextUniqueRecordId())
        insertLivestockSale(saved)
        return saved
    }

    @Transaction
    suspend fun approveLivestockSaleAndCreateDistributionAtomic(
        saleCode: String,
        approverLabel: String,
        rsgSharePercentOverride: Double? = null,
        caretakerSharePercentOverride: Double? = null
    ): Pair<LivestockSaleEntity, LivestockProfitDistributionEntity?>? {
        val currentSale = getLivestockSaleByCode(saleCode) ?: return null
        if (currentSale.isDeleted) return null
        if (currentSale.approvalStatus.equals(LivestockConstants.APPROVAL_APPROVED, ignoreCase = true) &&
            currentSale.postedTransactionKey.isNotBlank()
        ) {
            return null // Duplicate sale approval guard
        }
        val animal = getAnimalByCode(currentSale.animalCode) ?: return null
        if (animal.isDeleted) return null

        val postKey = currentSale.postedTransactionKey.ifBlank { "LV_SALE_${currentSale.saleCode}" }
        val approvedSale = currentSale.copy(
            approvalStatus = LivestockConstants.APPROVAL_APPROVED,
            approvedBy = approverLabel,
            postedTransactionKey = postKey,
            timestamp = System.currentTimeMillis()
        )
        updateLivestockSale(approvedSale)

        // Update Animal status to SOLD once sale is authorized & approved
        updateAnimal(
            animal.copy(
                status = "SOLD",
                timestamp = System.currentTimeMillis()
            )
        )

        // Create or update Profit Distribution ledger row if not already created for this sale
        val existingDist = getProfitDistributionBySaleCode(approvedSale.saleCode)
        if (existingDist != null) {
            return approvedSale to existingDist
        }

        val caretaker = animal.currentCaretakerCode.takeIf { it.isNotBlank() }?.let { getCaretakerByCode(it) }
        val allAgreements = getAllAgreementsOnce().filter { !it.isDeleted }
        val matchingAgreement = allAgreements.firstOrNull { agr ->
            val codes = agr.assignedAnimalCodes()
            codes.any { it.equals(animal.animalCode, ignoreCase = true) } ||
                (animal.currentCaretakerCode.isNotBlank() && agr.caretakerCode.equals(animal.currentCaretakerCode, ignoreCase = true))
        }

        val caretakerPct = caretakerSharePercentOverride
            ?: matchingAgreement?.caretakerSharePercent
            ?: caretaker?.defaultProfitSharePercent
            ?: 50.0
        val rsgPct = rsgSharePercentOverride
            ?: matchingAgreement?.rsgSharePercent
            ?: (100.0 - caretakerPct).coerceIn(0.0, 100.0)

        val approvedExp = getApprovedExpensesForAnimalOnce(animal.animalCode).sumOf { it.amount }
        val purchaseCost = if (animal.isPurchaseApproved) animal.purchasePrice else 0.0
        val breakdown = LivestockFinanceCalculator.calculateProfitBreakdown(
            salePrice = approvedSale.salePrice,
            purchaseCost = purchaseCost,
            approvedExpensesTotal = approvedExp,
            rsgSharePercentRaw = rsgPct,
            caretakerSharePercentRaw = caretakerPct
        )

        val distCode = "RSG-LVP-${System.currentTimeMillis().toString().takeLast(5)}"
        val hasCaretakerPayable = breakdown.caretakerProfitShare > 0.001 && animal.currentCaretakerCode.isNotBlank()
        val distribution = LivestockProfitDistributionEntity(
            id = RsgSyncConstants.nextUniqueRecordId(),
            distributionCode = distCode,
            animalCode = animal.animalCode,
            saleCode = approvedSale.saleCode,
            caretakerCode = animal.currentCaretakerCode,
            caretakerName = caretaker?.name ?: animal.currentCaretakerName,
            agreementCode = matchingAgreement?.agreementCode.orEmpty(),
            salePrice = approvedSale.salePrice,
            purchaseCost = purchaseCost,
            approvedExpensesTotal = approvedExp,
            rsgCapitalReturned = breakdown.rsgCapitalReturned,
            netProfitOrLoss = breakdown.netProfitOrLoss,
            rsgSharePercent = breakdown.rsgSharePercent,
            caretakerSharePercent = breakdown.caretakerSharePercent,
            rsgProfitShare = breakdown.rsgProfitShare,
            caretakerProfitShare = breakdown.caretakerProfitShare,
            paidToCaretakerAmount = 0.0,
            unpaidToCaretakerAmount = if (hasCaretakerPayable) breakdown.caretakerProfitShare else 0.0,
            paymentStatus = LivestockConstants.PAYOUT_UNPAID,
            approvalStatus = LivestockConstants.APPROVAL_PENDING,
            approvedBy = "",
            notes = if (breakdown.isLoss) {
                "Realized Loss: No distributable profit generated."
            } else {
                "Auto-calculated upon approved sale ${approvedSale.saleCode}."
            },
            timestamp = System.currentTimeMillis()
        )
        insertProfitDistribution(distribution)
        return approvedSale to distribution
    }

    @Transaction
    suspend fun payCaretakerProfitDistributionAtomic(
        distributionCode: String,
        paidDate: String,
        paymentMethod: String,
        payerLabel: String,
        notes: String
    ): LivestockProfitDistributionEntity? {
        val current = getProfitDistributionByCode(distributionCode) ?: return null
        if (current.isDeleted) return null
        if (!current.approvalStatus.equals(LivestockConstants.APPROVAL_APPROVED, ignoreCase = true)) {
            return null // Requires authorized approval before payment
        }
        if (current.paymentStatus.equals(LivestockConstants.PAYOUT_PAID, ignoreCase = true) ||
            current.postedTransactionKey.isNotBlank()
        ) {
            return null // Prevent duplicate payment
        }
        if (current.caretakerProfitShare <= 0.001) return null

        val postKey = "LV_PAY_${current.distributionCode}"
        val txId = "TX-LVP-${System.currentTimeMillis().toString().takeLast(6)}"
        val receiptNo = "RSG-LVR-${current.distributionCode.removePrefix("RSG-LVP-")}"
        val paid = current.copy(
            paidToCaretakerAmount = current.caretakerProfitShare,
            unpaidToCaretakerAmount = 0.0,
            paymentStatus = LivestockConstants.PAYOUT_PAID,
            paidDate = paidDate,
            transactionId = txId,
            receiptNumber = receiptNo,
            paidBy = payerLabel,
            paymentMethod = paymentMethod,
            notes = notes.ifBlank { current.notes },
            postedTransactionKey = postKey,
            timestamp = System.currentTimeMillis()
        )
        updateProfitDistribution(paid)
        return paid
    }
}
