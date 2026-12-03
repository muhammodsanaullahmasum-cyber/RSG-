package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfitDistributionDao {

    // Financial Profit Periods
    @Query("SELECT * FROM pd_periods ORDER BY startDate DESC, timestamp DESC")
    fun getAllPeriods(): Flow<List<ProfitPeriodEntity>>

    @Query("SELECT * FROM pd_periods ORDER BY startDate DESC, timestamp DESC")
    suspend fun getAllPeriodsOnce(): List<ProfitPeriodEntity>

    @Query("SELECT * FROM pd_periods WHERE LOWER(periodCode) = LOWER(:periodCode) AND isDeleted = 0 LIMIT 1")
    suspend fun getPeriodByCode(periodCode: String): ProfitPeriodEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPeriod(period: ProfitPeriodEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllPeriods(periods: List<ProfitPeriodEntity>)

    @Update
    suspend fun updatePeriod(period: ProfitPeriodEntity)

    @Query("DELETE FROM pd_periods")
    suspend fun deleteAllPeriods()

    // Profit Distribution Runs
    @Query("SELECT * FROM pd_runs ORDER BY date DESC, timestamp DESC")
    fun getAllDistributionRuns(): Flow<List<ProfitDistributionRunEntity>>

    @Query("SELECT * FROM pd_runs ORDER BY date DESC, timestamp DESC")
    suspend fun getAllDistributionRunsOnce(): List<ProfitDistributionRunEntity>

    @Query("SELECT * FROM pd_runs WHERE LOWER(runCode) = LOWER(:runCode) AND isDeleted = 0 LIMIT 1")
    suspend fun getDistributionRunByCode(runCode: String): ProfitDistributionRunEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDistributionRun(run: ProfitDistributionRunEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllDistributionRuns(runs: List<ProfitDistributionRunEntity>)

    @Update
    suspend fun updateDistributionRun(run: ProfitDistributionRunEntity)

    @Query("DELETE FROM pd_runs")
    suspend fun deleteAllDistributionRuns()

    // Shareholder Statements
    @Query("SELECT * FROM pd_shareholder_statements ORDER BY profitEntitlement DESC, memberName ASC")
    fun getAllShareholderStatements(): Flow<List<ShareholderStatementEntity>>

    @Query("SELECT * FROM pd_shareholder_statements ORDER BY profitEntitlement DESC, memberName ASC")
    suspend fun getAllShareholderStatementsOnce(): List<ShareholderStatementEntity>

    @Query("SELECT * FROM pd_shareholder_statements WHERE LOWER(runCode) = LOWER(:runCode) AND isDeleted = 0")
    suspend fun getStatementsForRunOnce(runCode: String): List<ShareholderStatementEntity>

    @Query("SELECT * FROM pd_shareholder_statements WHERE LOWER(runCode) = LOWER(:runCode) AND LOWER(memberId) = LOWER(:memberId) AND isDeleted = 0 LIMIT 1")
    suspend fun getStatementForMember(runCode: String, memberId: String): ShareholderStatementEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShareholderStatement(statement: ShareholderStatementEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllShareholderStatements(statements: List<ShareholderStatementEntity>)

    @Update
    suspend fun updateShareholderStatement(statement: ShareholderStatementEntity)

    @Query("DELETE FROM pd_shareholder_statements")
    suspend fun deleteAllShareholderStatements()

    // Profit Payments
    @Query("SELECT * FROM pd_payments ORDER BY paymentDate DESC, timestamp DESC")
    fun getAllProfitPayments(): Flow<List<ProfitPaymentEntity>>

    @Query("SELECT * FROM pd_payments ORDER BY paymentDate DESC, timestamp DESC")
    suspend fun getAllProfitPaymentsOnce(): List<ProfitPaymentEntity>

    @Query("SELECT * FROM pd_payments WHERE LOWER(paymentCode) = LOWER(:paymentCode) AND isDeleted = 0 LIMIT 1")
    suspend fun getProfitPaymentByCode(paymentCode: String): ProfitPaymentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfitPayment(payment: ProfitPaymentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllProfitPayments(payments: List<ProfitPaymentEntity>)

    @Update
    suspend fun updateProfitPayment(payment: ProfitPaymentEntity)

    @Query("DELETE FROM pd_payments")
    suspend fun deleteAllProfitPayments()

    // Group Ledger (38%)
    @Query("SELECT * FROM pd_group_ledger ORDER BY date DESC, timestamp DESC")
    fun getAllGroupLedgerEntries(): Flow<List<GroupLedgerEntity>>

    @Query("SELECT * FROM pd_group_ledger ORDER BY date DESC, timestamp DESC")
    suspend fun getAllGroupLedgerEntriesOnce(): List<GroupLedgerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroupLedgerEntry(entry: GroupLedgerEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllGroupLedgerEntries(entries: List<GroupLedgerEntity>)

    @Update
    suspend fun updateGroupLedgerEntry(entry: GroupLedgerEntity)

    @Query("DELETE FROM pd_group_ledger")
    suspend fun deleteAllGroupLedgerEntries()

    // Human Welfare Fund Ledger (2%)
    @Query("SELECT * FROM pd_welfare_ledger ORDER BY date DESC, timestamp DESC")
    fun getAllWelfareLedgerEntries(): Flow<List<WelfareLedgerEntity>>

    @Query("SELECT * FROM pd_welfare_ledger ORDER BY date DESC, timestamp DESC")
    suspend fun getAllWelfareLedgerEntriesOnce(): List<WelfareLedgerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWelfareLedgerEntry(entry: WelfareLedgerEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllWelfareLedgerEntries(entries: List<WelfareLedgerEntity>)

    @Update
    suspend fun updateWelfareLedgerEntry(entry: WelfareLedgerEntity)

    @Query("DELETE FROM pd_welfare_ledger")
    suspend fun deleteAllWelfareLedgerEntries()

    // Complete Profit Distribution Accounting Ledger
    @Query("SELECT * FROM pd_ledger ORDER BY date DESC, timestamp DESC")
    fun getAllProfitLedgerEntries(): Flow<List<ProfitLedgerEntryEntity>>

    @Query("SELECT * FROM pd_ledger ORDER BY date DESC, timestamp DESC")
    suspend fun getAllProfitLedgerEntriesOnce(): List<ProfitLedgerEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfitLedgerEntry(entry: ProfitLedgerEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllProfitLedgerEntries(entries: List<ProfitLedgerEntryEntity>)

    @Query("DELETE FROM pd_ledger")
    suspend fun deleteAllProfitLedgerEntries()

    // Distribution Approvals & Audit Trail
    @Query("SELECT * FROM pd_approvals ORDER BY timestamp DESC")
    fun getAllDistributionApprovals(): Flow<List<DistributionApprovalEntity>>

    @Query("SELECT * FROM pd_approvals ORDER BY timestamp DESC")
    suspend fun getAllDistributionApprovalsOnce(): List<DistributionApprovalEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDistributionApproval(approval: DistributionApprovalEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllDistributionApprovals(approvals: List<DistributionApprovalEntity>)

    @Query("DELETE FROM pd_approvals")
    suspend fun deleteAllDistributionApprovals()

    // Sync replacements
    @Transaction
    suspend fun replacePeriodsSynced(periods: List<ProfitPeriodEntity>) {
        deleteAllPeriods()
        insertAllPeriods(periods)
    }

    @Transaction
    suspend fun replaceDistributionRunsSynced(runs: List<ProfitDistributionRunEntity>) {
        deleteAllDistributionRuns()
        insertAllDistributionRuns(runs)
    }

    @Transaction
    suspend fun replaceShareholderStatementsSynced(statements: List<ShareholderStatementEntity>) {
        deleteAllShareholderStatements()
        insertAllShareholderStatements(statements)
    }

    @Transaction
    suspend fun replaceProfitPaymentsSynced(payments: List<ProfitPaymentEntity>) {
        deleteAllProfitPayments()
        insertAllProfitPayments(payments)
    }

    @Transaction
    suspend fun replaceGroupLedgerSynced(entries: List<GroupLedgerEntity>) {
        deleteAllGroupLedgerEntries()
        insertAllGroupLedgerEntries(entries)
    }

    @Transaction
    suspend fun replaceWelfareLedgerSynced(entries: List<WelfareLedgerEntity>) {
        deleteAllWelfareLedgerEntries()
        insertAllWelfareLedgerEntries(entries)
    }

    @Transaction
    suspend fun replaceProfitLedgerSynced(entries: List<ProfitLedgerEntryEntity>) {
        deleteAllProfitLedgerEntries()
        insertAllProfitLedgerEntries(entries)
    }

    @Transaction
    suspend fun replaceDistributionApprovalsSynced(approvals: List<DistributionApprovalEntity>) {
        deleteAllDistributionApprovals()
        insertAllDistributionApprovals(approvals)
    }

    // Atomic multi-table financial persistence transactions (all-or-nothing before any network sync)
    @Transaction
    suspend fun insertDistributionRunAtomically(
        run: ProfitDistributionRunEntity,
        statements: List<ShareholderStatementEntity>,
        groupEntry: GroupLedgerEntity,
        welfareEntry: WelfareLedgerEntity,
        ledgerEntries: List<ProfitLedgerEntryEntity>,
        approvals: List<DistributionApprovalEntity>,
        updatedPeriod: ProfitPeriodEntity? = null
    ) {
        insertDistributionRun(run)
        if (statements.isNotEmpty()) insertAllShareholderStatements(statements)
        insertGroupLedgerEntry(groupEntry)
        insertWelfareLedgerEntry(welfareEntry)
        if (ledgerEntries.isNotEmpty()) insertAllProfitLedgerEntries(ledgerEntries)
        if (approvals.isNotEmpty()) insertAllDistributionApprovals(approvals)
        if (updatedPeriod != null) updatePeriod(updatedPeriod)
    }

    @Transaction
    suspend fun updateDistributionRunStatusAtomically(
        run: ProfitDistributionRunEntity,
        groupEntries: List<GroupLedgerEntity> = emptyList(),
        welfareEntries: List<WelfareLedgerEntity> = emptyList(),
        ledgerEntries: List<ProfitLedgerEntryEntity> = emptyList(),
        approvals: List<DistributionApprovalEntity> = emptyList(),
        updatedPeriod: ProfitPeriodEntity? = null
    ) {
        updateDistributionRun(run)
        if (groupEntries.isNotEmpty()) insertAllGroupLedgerEntries(groupEntries)
        if (welfareEntries.isNotEmpty()) insertAllWelfareLedgerEntries(welfareEntries)
        if (ledgerEntries.isNotEmpty()) insertAllProfitLedgerEntries(ledgerEntries)
        if (approvals.isNotEmpty()) insertAllDistributionApprovals(approvals)
        if (updatedPeriod != null) updatePeriod(updatedPeriod)
    }

    @Transaction
    suspend fun recordProfitPaymentAtomically(
        payment: ProfitPaymentEntity,
        updatedStatement: ShareholderStatementEntity?,
        ledgerEntries: List<ProfitLedgerEntryEntity>,
        approvals: List<DistributionApprovalEntity>
    ) {
        insertProfitPayment(payment)
        if (updatedStatement != null) updateShareholderStatement(updatedStatement)
        if (ledgerEntries.isNotEmpty()) insertAllProfitLedgerEntries(ledgerEntries)
        if (approvals.isNotEmpty()) insertAllDistributionApprovals(approvals)
    }

    @Transaction
    suspend fun markAllPendingAsSyncedAtomically(nowMillis: Long) {
        getAllPeriodsOnce()
            .filter { it.syncStatus != ProfitDistributionConstants.SYNC_SYNCED }
            .forEach { updatePeriod(it.copy(syncStatus = ProfitDistributionConstants.SYNC_SYNCED, timestamp = nowMillis)) }
        getAllDistributionRunsOnce()
            .filter { it.syncStatus != ProfitDistributionConstants.SYNC_SYNCED }
            .forEach { updateDistributionRun(it.copy(syncStatus = ProfitDistributionConstants.SYNC_SYNCED, timestamp = nowMillis)) }
        getAllShareholderStatementsOnce()
            .filter { it.syncStatus != ProfitDistributionConstants.SYNC_SYNCED }
            .forEach { updateShareholderStatement(it.copy(syncStatus = ProfitDistributionConstants.SYNC_SYNCED, timestamp = nowMillis)) }
        getAllProfitPaymentsOnce()
            .filter { it.syncStatus != ProfitDistributionConstants.SYNC_SYNCED }
            .forEach { updateProfitPayment(it.copy(syncStatus = ProfitDistributionConstants.SYNC_SYNCED, timestamp = nowMillis)) }
        getAllGroupLedgerEntriesOnce()
            .filter { it.syncStatus != ProfitDistributionConstants.SYNC_SYNCED }
            .forEach { updateGroupLedgerEntry(it.copy(syncStatus = ProfitDistributionConstants.SYNC_SYNCED, timestamp = nowMillis)) }
        getAllWelfareLedgerEntriesOnce()
            .filter { it.syncStatus != ProfitDistributionConstants.SYNC_SYNCED }
            .forEach { updateWelfareLedgerEntry(it.copy(syncStatus = ProfitDistributionConstants.SYNC_SYNCED, timestamp = nowMillis)) }
        getAllProfitLedgerEntriesOnce()
            .filter { it.syncStatus != ProfitDistributionConstants.SYNC_SYNCED }
            .forEach { insertProfitLedgerEntry(it.copy(syncStatus = ProfitDistributionConstants.SYNC_SYNCED, timestamp = nowMillis)) }
        getAllDistributionApprovalsOnce()
            .filter { it.syncStatus != ProfitDistributionConstants.SYNC_SYNCED }
            .forEach { insertDistributionApproval(it.copy(syncStatus = ProfitDistributionConstants.SYNC_SYNCED, timestamp = nowMillis)) }
    }
}
