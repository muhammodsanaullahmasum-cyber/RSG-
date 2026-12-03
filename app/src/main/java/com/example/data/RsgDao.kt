package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RsgDao {
    // Members
    @Query("SELECT * FROM members ORDER BY id ASC")
    fun getAllMembers(): Flow<List<MemberEntity>>

    @Query("SELECT * FROM members ORDER BY id ASC")
    suspend fun getAllMembersOnce(): List<MemberEntity>

    @Query("SELECT COUNT(*) FROM members")
    suspend fun getMemberCount(): Int

    @Query("SELECT * FROM members WHERE LOWER(username) = LOWER(:identifier) OR LOWER(memberId) = LOWER(:identifier) OR mobile = :identifier LIMIT 1")
    suspend fun findMemberForLogin(identifier: String): MemberEntity?

    @Query("SELECT * FROM members WHERE LOWER(memberId) = LOWER(:memberId) LIMIT 1")
    suspend fun getMemberByMemberId(memberId: String): MemberEntity?

    @Query("SELECT * FROM members WHERE LOWER(username) = LOWER(:username) LIMIT 1")
    suspend fun getMemberByUsername(username: String): MemberEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMember(member: MemberEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllMembers(members: List<MemberEntity>)

    @Update
    suspend fun updateMember(member: MemberEntity)

    @Delete
    suspend fun deleteMember(member: MemberEntity)

    @Query("DELETE FROM members")
    suspend fun deleteAllMembers()

    // Cross-module name & role propagation when a member or admin is updated
    @Query("UPDATE fund_contributions SET memberName = :newName WHERE LOWER(memberId) = LOWER(:memberId)")
    suspend fun syncMemberNameInFunds(memberId: String, newName: String)

    @Query("UPDATE notices SET author = :newName, authorRole = :newRole WHERE author = :oldName")
    suspend fun syncAuthorInNotices(oldName: String, newName: String, newRole: String)

    @Query("UPDATE fund_contributions SET addedBy = :newAddedBy WHERE addedBy LIKE :oldNamePattern")
    suspend fun syncAddedByInFunds(oldNamePattern: String, newAddedBy: String)

    @Query("UPDATE cash_entries SET addedBy = :newAddedBy WHERE addedBy LIKE :oldNamePattern")
    suspend fun syncAddedByInCash(oldNamePattern: String, newAddedBy: String)

    @Query("UPDATE expenses SET addedBy = :newAddedBy WHERE addedBy LIKE :oldNamePattern")
    suspend fun syncAddedByInExpenses(oldNamePattern: String, newAddedBy: String)

    @Query("UPDATE investments SET addedBy = :newAddedBy WHERE addedBy LIKE :oldNamePattern")
    suspend fun syncAddedByInInvestments(oldNamePattern: String, newAddedBy: String)

    @Query("UPDATE investments SET managedBy = :newManagedBy WHERE LOWER(managedBy) LIKE LOWER(:memberIdPattern)")
    suspend fun syncManagedByInInvestments(memberIdPattern: String, newManagedBy: String)

    @Query("UPDATE group_documents SET uploadedBy = :newUploadedBy WHERE uploadedBy LIKE :oldNamePattern")
    suspend fun syncUploadedByInDocuments(oldNamePattern: String, newUploadedBy: String)

    // Fund Contributions
    @Query("SELECT * FROM fund_contributions ORDER BY date DESC, timestamp DESC")
    fun getAllFundContributions(): Flow<List<FundContributionEntity>>

    @Query("SELECT * FROM fund_contributions ORDER BY date DESC, timestamp DESC")
    suspend fun getAllFundContributionsOnce(): List<FundContributionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFundContribution(contribution: FundContributionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllFundContributions(items: List<FundContributionEntity>)

    @Update
    suspend fun updateFundContribution(contribution: FundContributionEntity)

    @Delete
    suspend fun deleteFundContribution(contribution: FundContributionEntity)

    @Query("DELETE FROM fund_contributions")
    suspend fun deleteAllFundContributions()

    // Investments
    @Query("SELECT * FROM investments ORDER BY startDate DESC, timestamp DESC")
    fun getAllInvestments(): Flow<List<InvestmentEntity>>

    @Query("SELECT * FROM investments ORDER BY startDate DESC, timestamp DESC")
    suspend fun getAllInvestmentsOnce(): List<InvestmentEntity>

    @Query("SELECT COUNT(*) FROM investments")
    suspend fun getInvestmentCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInvestment(investment: InvestmentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllInvestments(items: List<InvestmentEntity>)

    @Update
    suspend fun updateInvestment(investment: InvestmentEntity)

    @Delete
    suspend fun deleteInvestment(investment: InvestmentEntity)

    @Query("DELETE FROM investments")
    suspend fun deleteAllInvestments()

    // Cash Entries
    @Query("SELECT * FROM cash_entries ORDER BY date DESC, timestamp DESC")
    fun getAllCashEntries(): Flow<List<CashEntryEntity>>

    @Query("SELECT * FROM cash_entries ORDER BY date DESC, timestamp DESC")
    suspend fun getAllCashEntriesOnce(): List<CashEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCashEntry(entry: CashEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllCashEntries(items: List<CashEntryEntity>)

    @Update
    suspend fun updateCashEntry(entry: CashEntryEntity)

    @Delete
    suspend fun deleteCashEntry(entry: CashEntryEntity)

    @Query("DELETE FROM cash_entries")
    suspend fun deleteAllCashEntries()

    // Expenses
    @Query("SELECT * FROM expenses ORDER BY date DESC, timestamp DESC")
    fun getAllExpenses(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses ORDER BY date DESC, timestamp DESC")
    suspend fun getAllExpensesOnce(): List<ExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: ExpenseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllExpenses(items: List<ExpenseEntity>)

    @Update
    suspend fun updateExpense(expense: ExpenseEntity)

    @Delete
    suspend fun deleteExpense(expense: ExpenseEntity)

    @Query("DELETE FROM expenses")
    suspend fun deleteAllExpenses()

    // Notices
    @Query("SELECT * FROM notices ORDER BY isPinned DESC, timestamp DESC")
    fun getAllNotices(): Flow<List<NoticeEntity>>

    @Query("SELECT * FROM notices ORDER BY isPinned DESC, timestamp DESC")
    suspend fun getAllNoticesOnce(): List<NoticeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotice(notice: NoticeEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllNotices(items: List<NoticeEntity>)

    @Update
    suspend fun updateNotice(notice: NoticeEntity)

    @Delete
    suspend fun deleteNotice(notice: NoticeEntity)

    @Query("DELETE FROM notices")
    suspend fun deleteAllNotices()

    // Group Documents (PDF & Document Vault)
    @Query("SELECT * FROM group_documents ORDER BY isImportant DESC, uploadDate DESC, timestamp DESC")
    fun getAllGroupDocuments(): Flow<List<GroupDocumentEntity>>

    @Query("SELECT * FROM group_documents ORDER BY isImportant DESC, uploadDate DESC, timestamp DESC")
    suspend fun getAllGroupDocumentsOnce(): List<GroupDocumentEntity>

    @Query("SELECT COUNT(*) FROM group_documents")
    suspend fun getGroupDocumentCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroupDocument(document: GroupDocumentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllGroupDocuments(items: List<GroupDocumentEntity>)

    @Update
    suspend fun updateGroupDocument(document: GroupDocumentEntity)

    @Delete
    suspend fun deleteGroupDocument(document: GroupDocumentEntity)

    @Query("DELETE FROM group_documents")
    suspend fun deleteAllGroupDocuments()

    // Audit Logs
    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC")
    fun getAllAuditLogs(): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC")
    suspend fun getAllAuditLogsOnce(): List<AuditLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: AuditLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllAuditLogs(items: List<AuditLogEntity>)

    @Query("DELETE FROM audit_logs")
    suspend fun clearAuditLogs()

    // App Settings
    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    fun getAppSettings(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    suspend fun getAppSettingsOnce(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveAppSettings(settings: AppSettingsEntity)

    @Transaction
    suspend fun replaceMembersSynced(members: List<MemberEntity>) {
        deleteAllMembers()
        insertAllMembers(members)
    }

    @Transaction
    suspend fun replaceFundsSynced(funds: List<FundContributionEntity>) {
        deleteAllFundContributions()
        insertAllFundContributions(funds)
    }

    @Transaction
    suspend fun replaceInvestmentsSynced(investments: List<InvestmentEntity>) {
        deleteAllInvestments()
        insertAllInvestments(investments)
    }

    @Transaction
    suspend fun replaceCashEntriesSynced(cash: List<CashEntryEntity>) {
        deleteAllCashEntries()
        insertAllCashEntries(cash)
    }

    @Transaction
    suspend fun replaceExpensesSynced(expenses: List<ExpenseEntity>) {
        deleteAllExpenses()
        insertAllExpenses(expenses)
    }

    @Transaction
    suspend fun replaceNoticesSynced(notices: List<NoticeEntity>) {
        deleteAllNotices()
        insertAllNotices(notices)
    }

    @Transaction
    suspend fun replaceGroupDocumentsSynced(documents: List<GroupDocumentEntity>) {
        deleteAllGroupDocuments()
        insertAllGroupDocuments(documents)
    }

    @Transaction
    suspend fun replaceAuditLogsSynced(logs: List<AuditLogEntity>) {
        clearAuditLogs()
        insertAllAuditLogs(logs)
    }

    @Transaction
    suspend fun replaceAllSyncedData(
        members: List<MemberEntity>,
        funds: List<FundContributionEntity>,
        investments: List<InvestmentEntity>,
        cash: List<CashEntryEntity>,
        expenses: List<ExpenseEntity>,
        notices: List<NoticeEntity>,
        documents: List<GroupDocumentEntity>,
        logs: List<AuditLogEntity>,
        mergedSettings: AppSettingsEntity
    ) {
        deleteAllMembers()
        insertAllMembers(members)
        deleteAllFundContributions()
        insertAllFundContributions(funds)
        deleteAllInvestments()
        insertAllInvestments(investments)
        deleteAllCashEntries()
        insertAllCashEntries(cash)
        deleteAllExpenses()
        insertAllExpenses(expenses)
        deleteAllNotices()
        insertAllNotices(notices)
        deleteAllGroupDocuments()
        insertAllGroupDocuments(documents)
        clearAuditLogs()
        insertAllAuditLogs(logs)
        saveAppSettings(mergedSettings)
    }
}
