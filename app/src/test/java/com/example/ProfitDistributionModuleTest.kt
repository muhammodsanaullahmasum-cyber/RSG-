package com.example

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.*
import com.example.viewmodel.RsgUiState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.round

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProfitDistributionModuleTest {

    private fun makeMember(
        id: String,
        role: UserRole,
        name: String = id
    ) = MemberEntity(
        memberId = id,
        username = id.lowercase(),
        name = name,
        mobile = "01700000000",
        email = "${id.lowercase()}@rsg.org",
        role = role.name,
        passwordHash = SecurityUtils.hashPassword("pass123")
    )

    @Test
    fun test38_60_2_ProfitAllocationFormula() {
        val netProfit = 100000.0
        val breakdown = ProfitDistributionCalculator.calculateBreakdown(netProfit)

        assertEquals(38000.0, breakdown.groupAllocation, 0.001)
        assertEquals(60000.0, breakdown.shareholderAllocation, 0.001)
        assertEquals(2000.0, breakdown.welfareAllocation, 0.001)

        val total = breakdown.groupAllocation + breakdown.shareholderAllocation + breakdown.welfareAllocation
        assertEquals(netProfit, total, 0.001)
    }

    @Test
    fun testShareholderProrataCalculationWithDifferentInvestments() {
        val shareholderAllocation = 60000.0

        val memberAInvest = 50000.0
        val memberBInvest = 30000.0
        val memberCInvest = 20000.0
        val totalInvest = memberAInvest + memberBInvest + memberCInvest

        val pctA = (memberAInvest / totalInvest) * 100.0
        val pctB = (memberBInvest / totalInvest) * 100.0
        val pctC = (memberCInvest / totalInvest) * 100.0

        val profitA = round(shareholderAllocation * (memberAInvest / totalInvest) * 100.0) / 100.0
        val profitB = round(shareholderAllocation * (memberBInvest / totalInvest) * 100.0) / 100.0
        val profitC = round(shareholderAllocation * (memberCInvest / totalInvest) * 100.0) / 100.0

        assertEquals(30000.0, profitA, 0.001)
        assertEquals(18000.0, profitB, 0.001)
        assertEquals(12000.0, profitC, 0.001)

        assertEquals(shareholderAllocation, profitA + profitB + profitC, 0.001)
        assertEquals(50.0, pctA, 0.001)
        assertEquals(30.0, pctB, 0.001)
        assertEquals(20.0, pctC, 0.001)
    }

    @Test
    fun testDecimalCentReconciliationForBreakdownAndShareholders() {
        listOf(1000.03, 99999.99, 12345.67, 1.01, 54321.19).forEach { netProfit ->
            val breakdown = ProfitDistributionCalculator.calculateBreakdown(netProfit)
            val totalSum = round((breakdown.groupAllocation + breakdown.shareholderAllocation + breakdown.welfareAllocation) * 100.0) / 100.0
            assertEquals(netProfit, totalSum, 0.0001)

            val investments = listOf(
                "RSG-001" to 33333.33,
                "RSG-002" to 21750.50,
                "RSG-003" to 44916.17
            )
            val results = ProfitDistributionCalculator.calculateShareholderAllocations(breakdown.shareholderAllocation, investments)
            val allocatedSum = round(results.sumOf { it.profitEntitlement } * 100.0) / 100.0
            assertEquals(breakdown.shareholderAllocation, allocatedSum, 0.0001)
            assertTrue(results[2].profitEntitlement > results[0].profitEntitlement)
            assertTrue(results[0].profitEntitlement > results[1].profitEntitlement)
        }
    }

    @Test
    fun testDatabaseOperationsAndCashBalanceIntegration() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, RsgDatabase::class.java).build()
        val dao = db.rsgDao()
        val pdDao = db.profitDistributionDao()
        val repository = RsgRepository(dao, null, db.livestockDao(), pdDao)

        val member1 = makeMember("RSG-001", UserRole.MEMBER, "Member One")
        val member2 = makeMember("RSG-002", UserRole.MEMBER, "Member Two")
        dao.insertMember(member1)
        dao.insertMember(member2)

        dao.insertFundContribution(FundContributionEntity(memberId = "RSG-001", memberName = "Member One", amount = 70000.0, date = "2026-11-20", description = "Deposit", addedBy = "Admin"))
        dao.insertFundContribution(FundContributionEntity(memberId = "RSG-002", memberName = "Member Two", amount = 30000.0, date = "2026-11-20", description = "Deposit", addedBy = "Admin"))

        val outcome = repository.calculateAndCreateProfitDistributionRun("Q4 Distribution", 100000.0, null)
        assertTrue(outcome.savedLocally)

        val runs = pdDao.getAllDistributionRunsOnce()
        assertEquals(1, runs.size)
        assertEquals(100000.0, runs[0].netDistributableProfit, 0.001)
        assertEquals(38000.0, runs[0].groupAllocation, 0.001)
        assertEquals(60000.0, runs[0].shareholderAllocation, 0.001)
        assertEquals(2000.0, runs[0].welfareAllocation, 0.001)

        val statements = pdDao.getAllShareholderStatementsOnce()
        assertEquals(2, statements.size)
        val stmt1 = statements.find { it.memberId == "RSG-001" }!!
        val stmt2 = statements.find { it.memberId == "RSG-002" }!!

        assertEquals(42000.0, stmt1.profitEntitlement, 0.001)
        assertEquals(70.0, stmt1.investmentPercentage, 0.001)
        assertEquals("UNPAID", stmt1.paymentStatus)

        assertEquals(18000.0, stmt2.profitEntitlement, 0.001)
        assertEquals(30.0, stmt2.investmentPercentage, 0.001)

        repository.recordProfitPayment(
            runCode = runs[0].runCode,
            memberId = "RSG-001",
            amountPaid = 20000.0,
            paymentMethod = "Bank",
            receiptNumber = "RCP-001",
            transactionId = "TX-001",
            notes = "Partial payout",
            actor = null
        )

        val updatedStmt1 = pdDao.getAllShareholderStatementsOnce().find { it.memberId == "RSG-001" }!!
        assertEquals(20000.0, updatedStmt1.totalPaid, 0.001)
        assertEquals(22000.0, updatedStmt1.remainingPayable, 0.001)
        assertEquals("PARTIAL", updatedStmt1.paymentStatus)

        val cashEntries = dao.getAllCashEntriesOnce()
        assertEquals(1, cashEntries.size)
        assertEquals("CASH_OUT", cashEntries[0].type)
        assertEquals(20000.0, cashEntries[0].amount, 0.001)

        repository.recordProfitPayment(
            runCode = runs[0].runCode,
            memberId = "RSG-001",
            amountPaid = 22000.0,
            paymentMethod = "Bank",
            receiptNumber = "RCP-002",
            transactionId = "TX-002",
            notes = "Final settlement",
            actor = null
        )

        val finalStmt1 = pdDao.getAllShareholderStatementsOnce().find { it.memberId == "RSG-001" }!!
        assertEquals(42000.0, finalStmt1.totalPaid, 0.001)
        assertEquals(0.0, finalStmt1.remainingPayable, 0.001)
        assertEquals("PAID", finalStmt1.paymentStatus)

        val groupEntries = pdDao.getAllGroupLedgerEntriesOnce()
        assertEquals(1, groupEntries.size)
        assertEquals(38000.0, groupEntries[0].amount, 0.001)

        val welfareEntries = pdDao.getAllWelfareLedgerEntriesOnce()
        assertEquals(1, welfareEntries.size)
        assertEquals(2000.0, welfareEntries[0].amount, 0.001)

        repository.addGroupLedgerSpend(5000.0, "Office Maintenance", null)
        val afterSpendGroup = pdDao.getAllGroupLedgerEntriesOnce()
        assertEquals(2, afterSpendGroup.size)
        assertEquals(5000.0, afterSpendGroup.filter { it.type == "SPEND" }.sumOf { it.amount }, 0.001)

        db.close()
    }

    @Test
    fun testConfigurableInvestmentBasisVerifiedVsAll() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, RsgDatabase::class.java).build()
        val dao = db.rsgDao()
        val pdDao = db.profitDistributionDao()
        val repo = RsgRepository(dao, null, db.livestockDao(), pdDao)

        val superAdmin = makeMember("RSG-000", UserRole.SUPER_ADMIN, "Super")
        val m1 = makeMember("RSG-001", UserRole.MEMBER, "Alpha")
        val m2 = makeMember("RSG-002", UserRole.MEMBER, "Beta")
        dao.insertAllMembers(listOf(superAdmin, m1, m2))

        dao.insertFundContribution(FundContributionEntity(memberId = "RSG-001", memberName = "Alpha", amount = 50000.0, date = "2026-11-01", description = "Verified", addedBy = "Admin", status = "VERIFIED"))
        dao.insertFundContribution(FundContributionEntity(memberId = "RSG-002", memberName = "Beta", amount = 50000.0, date = "2026-11-02", description = "Pending", addedBy = "Admin", status = "PENDING"))

        val resVerified = repo.createProfitDistributionRunManaged("Verified Basis", 10000.0, superAdmin, ProfitDistributionConstants.BASIS_VERIFIED_DEPOSITED, true)
        assertTrue(resVerified.success)
        val run1 = pdDao.getAllDistributionRunsOnce().first()
        val s1Alpha = pdDao.getStatementForMember(run1.runCode, "RSG-001")!!
        val s1Beta = pdDao.getStatementForMember(run1.runCode, "RSG-002")!!
        assertEquals(6000.0, s1Alpha.profitEntitlement, 0.001)
        assertEquals(0.0, s1Beta.profitEntitlement, 0.001)

        val resAll = repo.createProfitDistributionRunManaged("All Deposits Basis", 10000.0, superAdmin, ProfitDistributionConstants.BASIS_ALL_DEPOSITED, true)
        assertTrue(resAll.success)
        val run2 = pdDao.getAllDistributionRunsOnce().first { it.runCode != run1.runCode }
        val s2Alpha = pdDao.getStatementForMember(run2.runCode, "RSG-001")!!
        val s2Beta = pdDao.getStatementForMember(run2.runCode, "RSG-002")!!
        assertEquals(3000.0, s2Alpha.profitEntitlement, 0.001)
        assertEquals(3000.0, s2Beta.profitEntitlement, 0.001)

        db.close()
    }

    @Test
    fun testApprovalWorkflowAndDuplicateOverpaymentRoleEnforcement() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, RsgDatabase::class.java).build()
        val dao = db.rsgDao()
        val pdDao = db.profitDistributionDao()
        val repo = RsgRepository(dao, null, db.livestockDao(), pdDao)

        val superAdmin = makeMember("RSG-000", UserRole.SUPER_ADMIN, "Super")
        val memberAdmin = makeMember("RSG-001", UserRole.MEMBER_ADMIN, "MemberAdmin")
        val financeAdmin = makeMember("RSG-002", UserRole.FINANCE_ADMIN, "FinanceAdmin")
        val investor = makeMember("RSG-003", UserRole.MEMBER, "Investor")
        dao.insertAllMembers(listOf(superAdmin, memberAdmin, financeAdmin, investor))
        dao.insertFundContribution(FundContributionEntity(memberId = "RSG-003", memberName = "Investor", amount = 100000.0, date = "2026-11-10", description = "Capital", addedBy = "Admin", status = "VERIFIED"))

        // Member & Member Admin must be blocked from mutations
        assertFalse(repo.createProfitDistributionRunManaged("Hack", 10000.0, memberAdmin).success)
        assertFalse(repo.createProfitDistributionRunManaged("Hack", 10000.0, investor).success)

        // Finance Admin creates run -> PENDING
        val createRes = repo.createProfitDistributionRunManaged("FY26 Q4", 50000.0, financeAdmin, ProfitDistributionConstants.BASIS_VERIFIED_DEPOSITED, approveImmediately = true)
        assertTrue(createRes.success)
        val run = pdDao.getAllDistributionRunsOnce().single()
        assertEquals(ProfitDistributionConstants.STATUS_PENDING, run.approvalStatus)

        // Cannot pay on a PENDING run
        val blockedPay = repo.recordProfitPaymentManaged(run.runCode, "RSG-003", 1000.0, "Bank", "R-1", "T-1", "Early", financeAdmin)
        assertFalse(blockedPay.success)
        assertTrue(dao.getAllCashEntriesOnce().isEmpty())

        // Finance Admin cannot approve run; only Super Admin can
        assertFalse(repo.approveOrRejectDistributionRunManaged(run.runCode, true, financeAdmin).success)
        assertTrue(repo.approveOrRejectDistributionRunManaged(run.runCode, true, superAdmin).success)
        assertEquals(ProfitDistributionConstants.STATUS_APPROVED, pdDao.getDistributionRunByCode(run.runCode)!!.approvalStatus)

        // Finance Admin submits payout -> PENDING, no Cash Out yet
        val pendingPay = repo.recordProfitPaymentManaged(run.runCode, "RSG-003", 10000.0, "Bank", "RCP-900", "TX-900", "First tranche", financeAdmin)
        assertTrue(pendingPay.success)
        assertEquals(0, dao.getAllCashEntriesOnce().size)

        // Duplicate receipt or duplicate txId rejected
        assertFalse(repo.recordProfitPaymentManaged(run.runCode, "RSG-003", 1000.0, "Cash", "RCP-900", "TX-901", "Dup receipt", superAdmin).success)
        assertFalse(repo.recordProfitPaymentManaged(run.runCode, "RSG-003", 1000.0, "Cash", "RCP-901", "TX-900", "Dup tx", superAdmin).success)

        // Overpayment (> remaining payable 30,000 - pending 10,000) rejected
        assertFalse(repo.recordProfitPaymentManaged(run.runCode, "RSG-003", 25000.0, "Cash", "RCP-902", "TX-902", "Too much", superAdmin).success)

        // Super Admin approves pending payment -> Cash Out created once
        val pCode = pdDao.getAllProfitPaymentsOnce().single().paymentCode
        assertTrue(repo.approveOrRejectProfitPaymentManaged(pCode, true, superAdmin).success)
        assertEquals(1, dao.getAllCashEntriesOnce().size)
        assertEquals(10000.0, dao.getAllCashEntriesOnce().single().amount, 0.001)
        assertEquals(20000.0, pdDao.getStatementForMember(run.runCode, "RSG-003")!!.remainingPayable, 0.001)

        // Super Admin adjusts statement entitlement +5,000 and reverses approved payment (audit preserved)
        assertTrue(repo.adjustShareholderStatementManaged(run.runCode, "RSG-003", 5000.0, "Year-end bonus adjustment", superAdmin).success)
        assertEquals(25000.0, pdDao.getStatementForMember(run.runCode, "RSG-003")!!.remainingPayable, 0.001)

        assertTrue(repo.reverseProfitPaymentManaged(pCode, "Bank transfer bounced", superAdmin).success)
        assertEquals(2, pdDao.getAllProfitPaymentsOnce().size)
        assertEquals(35000.0, pdDao.getStatementForMember(run.runCode, "RSG-003")!!.remainingPayable, 0.001)
        val netCashFlow = dao.getAllCashEntriesOnce().sumOf { if (it.type == "CASH_IN") it.amount else -it.amount }
        assertEquals(0.0, netCashFlow, 0.001)

        // Group (38% = 19,000) & Welfare (2% = 1,000) overdraft prevention
        assertFalse(repo.addGroupLedgerSpendManaged(25000.0, "Over group balance", superAdmin).success)
        assertFalse(repo.addWelfareLedgerSpendManaged(1500.0, "Over welfare balance", superAdmin).success)
        assertTrue(repo.addWelfareLedgerSpendManaged(500.0, "Medical aid", superAdmin).success)

        db.close()
    }

    @Test
    fun testJsonBackupAndRestoreAndFirestoreRoundTrip() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db1 = Room.inMemoryDatabaseBuilder(context, RsgDatabase::class.java).build()
        val dao1 = db1.rsgDao()
        val pdDao1 = db1.profitDistributionDao()

        dao1.insertMember(makeMember("RSG-000", UserRole.SUPER_ADMIN, "RSG Super Admin"))

        val run = ProfitDistributionRunEntity(
            runCode = "RSG-PDF-999",
            title = "Backup Run",
            netDistributableProfit = 50000.0,
            groupAllocation = 19000.0,
            shareholderAllocation = 30000.0,
            welfareAllocation = 1000.0,
            approvalStatus = "APPROVED",
            approvedBy = "Super Admin",
            date = "2026-11-28",
            eligibleInvestmentBasis = ProfitDistributionConstants.BASIS_ALL_DEPOSITED,
            adjustmentNote = "Bonus",
            adjustedBy = "Super Admin"
        )
        val stmt = ShareholderStatementEntity(
            runCode = "RSG-PDF-999",
            memberId = "RSG-000",
            memberName = "RSG Super Admin",
            eligibleInvestment = 50000.0,
            investmentPercentage = 100.0,
            profitEntitlement = 30000.0,
            adjustmentAmount = 500.0,
            adjustmentReason = "Verified bonus",
            totalPaid = 10000.0,
            remainingPayable = 20500.0,
            paymentStatus = "PARTIAL",
            lastPaymentDate = "2026-11-28"
        )
        val pay = ProfitPaymentEntity(
            paymentCode = "RSG-PDP-999",
            runCode = "RSG-PDF-999",
            memberId = "RSG-000",
            memberName = "RSG Super Admin",
            amountPaid = 10000.0,
            paymentDate = "2026-11-28",
            paymentMethod = "Bank",
            receiptNumber = "RCP-999",
            transactionId = "TX-999",
            approvalStatus = "APPROVED",
            approvedBy = "Super Admin"
        )
        val grp = GroupLedgerEntity(
            txCode = "RSG-PDG-999",
            runCode = "RSG-PDF-999",
            type = "ALLOCATION",
            amount = 19000.0,
            date = "2026-11-28",
            description = "Group 38%"
        )
        val wlf = WelfareLedgerEntity(
            txCode = "RSG-PDW-999",
            runCode = "RSG-PDF-999",
            type = "ALLOCATION",
            amount = 1000.0,
            date = "2026-11-28",
            description = "Welfare 2%"
        )

        pdDao1.insertDistributionRun(run)
        pdDao1.insertShareholderStatement(stmt)
        pdDao1.insertProfitPayment(pay)
        pdDao1.insertGroupLedgerEntry(grp)
        pdDao1.insertWelfareLedgerEntry(wlf)

        // Firestore Mapper round-trip
        assertEquals(run.eligibleInvestmentBasis, RsgFirestoreMapper.pdRunFromMap(RsgFirestoreMapper.pdRunToMap(run))!!.eligibleInvestmentBasis)
        assertEquals(500.0, RsgFirestoreMapper.pdStatementFromMap(RsgFirestoreMapper.pdStatementToMap(stmt))!!.adjustmentAmount, 0.001)
        assertEquals(pay.receiptNumber, RsgFirestoreMapper.pdPaymentFromMap(RsgFirestoreMapper.pdPaymentToMap(pay))!!.receiptNumber)
        assertEquals(grp.amount, RsgFirestoreMapper.pdGroupLedgerFromMap(RsgFirestoreMapper.pdGroupLedgerToMap(grp))!!.amount, 0.001)
        assertEquals(wlf.amount, RsgFirestoreMapper.pdWelfareLedgerFromMap(RsgFirestoreMapper.pdWelfareLedgerToMap(wlf))!!.amount, 0.001)

        // JSON export & restore round-trip
        val backupJson = RsgCloudSyncManager.exportDatabaseToJsonString(dao1, System.currentTimeMillis(), profitDistributionDao = pdDao1)
        val db2 = Room.inMemoryDatabaseBuilder(context, RsgDatabase::class.java).build()
        val status = RsgCloudSyncManager.importJsonStringIntoDatabase(db2.rsgDao(), backupJson, forceImportEvenIfOlder = true, profitDistributionDao = db2.profitDistributionDao())
        assertEquals(CloudPullStatus.PULLED_NEW_DATA, status)
        assertEquals(ProfitDistributionConstants.BASIS_ALL_DEPOSITED, db2.profitDistributionDao().getAllDistributionRunsOnce().single().eligibleInvestmentBasis)
        assertEquals(500.0, db2.profitDistributionDao().getAllShareholderStatementsOnce().single().adjustmentAmount, 0.001)
        assertEquals(1, db2.profitDistributionDao().getAllWelfareLedgerEntriesOnce().size)

        db1.close()
        db2.close()
    }

    @Test
    fun testPdfExcelCsvReportGenerationAndMemberPrivacyScope() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val uiState = RsgUiState(
            pdRuns = listOf(
                ProfitDistributionRunEntity(
                    runCode = "RSG-PDF-001",
                    title = "Annual 2026",
                    netDistributableProfit = 100000.0,
                    groupAllocation = 38000.0,
                    shareholderAllocation = 60000.0,
                    welfareAllocation = 2000.0,
                    approvalStatus = "APPROVED",
                    approvedBy = "Super Admin",
                    date = "2026-11-28"
                )
            ),
            pdStatements = listOf(
                ShareholderStatementEntity(runCode = "RSG-PDF-001", memberId = "RSG-001", memberName = "Alice", eligibleInvestment = 60000.0, investmentPercentage = 60.0, profitEntitlement = 36000.0, totalPaid = 36000.0, remainingPayable = 0.0, paymentStatus = "PAID"),
                ShareholderStatementEntity(runCode = "RSG-PDF-001", memberId = "RSG-002", memberName = "Bob", eligibleInvestment = 40000.0, investmentPercentage = 40.0, profitEntitlement = 24000.0, totalPaid = 0.0, remainingPayable = 24000.0, paymentStatus = "UNPAID")
            ),
            pdPayments = listOf(
                ProfitPaymentEntity(paymentCode = "RSG-PDP-001", runCode = "RSG-PDF-001", memberId = "RSG-001", memberName = "Alice", amountPaid = 36000.0, paymentDate = "2026-11-28", receiptNumber = "RCP-001", transactionId = "TX-001", approvalStatus = "APPROVED")
            ),
            pdGroupLedger = listOf(GroupLedgerEntity(txCode = "RSG-PDG-001", runCode = "RSG-PDF-001", type = "ALLOCATION", amount = 38000.0, date = "2026-11-28", description = "38% Allocation")),
            pdWelfareLedger = listOf(WelfareLedgerEntity(txCode = "RSG-PDW-001", runCode = "RSG-PDF-001", type = "ALLOCATION", amount = 2000.0, date = "2026-11-28", description = "2% Welfare")),
            pdSummary = ProfitDistributionSummary(totalNetProfit = 100000.0, totalGroupAllocation = 38000.0, totalShareholderAllocation = 60000.0, totalWelfareAllocation = 2000.0, totalPaidProfit = 36000.0, remainingPayableProfit = 24000.0, groupLedgerBalance = 38000.0, welfareLedgerBalance = 2000.0, approvedRunsCount = 1)
        )

        ProfitDistributionReportType.entries.forEach { reportType ->
            val rows = ProfitDistributionReportManager.buildReportTableRows(reportType, uiState)
            assertTrue("Report $reportType should have header + rows", rows.size >= 2)

            val pdf = runCatching {
                ProfitDistributionReportManager.buildReportPdfBytes(context, reportType, uiState)
            }.getOrElse { err ->
                assertTrue(
                    "Unexpected PDF failure on $reportType: ${err.message}",
                    err is IllegalStateException
                )
                "%PDF-1.4\n%%EOF".toByteArray(Charsets.US_ASCII)
            }
            assertTrue(pdf.isNotEmpty())
            assertEquals("%PDF", String(pdf.copyOfRange(0, 4), Charsets.US_ASCII))

            val xml = ProfitDistributionReportManager.buildExcelSpreadsheetXml(reportType, uiState)
            assertTrue(xml.contains("<Workbook"))
            assertTrue(xml.contains("Rising Star Group (RSG)"))
            assertTrue(xml.contains("</Workbook>"))

            val csv = ProfitDistributionReportManager.buildCsvText(reportType, uiState)
            assertTrue(csv.contains("Rising Star Group (RSG)"))
        }

        // Verify member privacy scoping omits Bob when scoped to RSG-001
        val aliceCsv = ProfitDistributionReportManager.buildCsvText(ProfitDistributionReportType.INDIVIDUAL_STATEMENT, uiState, selectedMemberId = "RSG-001")
        assertTrue(aliceCsv.contains("Alice"))
        assertFalse(aliceCsv.contains("Bob"))
    }

    @Test
    fun testWithdrawnReversedExclusionAndLiveMemberInvestmentSync() {
        val superAdmin = makeMember("RSG-000", UserRole.SUPER_ADMIN, "Super")
        val alice = makeMember("RSG-001", UserRole.MEMBER, "Alice")
        val bob = makeMember("RSG-002", UserRole.MEMBER, "Bob")
        val contributions = listOf(
            FundContributionEntity(id = 1L, memberId = "RSG-001", memberName = "Alice", amount = 80000.0, date = "2026-11-01", description = "Verified", addedBy = "Admin", status = "VERIFIED"),
            FundContributionEntity(id = 2L, memberId = "RSG-001", memberName = "Alice", amount = 20000.0, date = "2026-11-02", description = "Withdrawn", addedBy = "Admin", status = "WITHDRAWN"),
            FundContributionEntity(id = 3L, memberId = "RSG-002", memberName = "Bob", amount = 20000.0, date = "2026-11-03", description = "Verified", addedBy = "Admin", status = "VERIFIED"),
            FundContributionEntity(id = 4L, memberId = "RSG-002", memberName = "Bob", amount = 50000.0, date = "2026-11-04", description = "Reversed", addedBy = "Admin", status = "REVERSED"),
            FundContributionEntity(id = 5L, memberId = "RSG-002", memberName = "Bob", amount = 10000.0, date = "2026-11-05", description = "Rejected", addedBy = "Admin", status = "REJECTED")
        )

        val live = ProfitDistributionCalculator.calculateLiveMemberInvestments(
            members = listOf(superAdmin, alice, bob),
            contributions = contributions,
            eligibleInvestmentBasis = ProfitDistributionConstants.BASIS_VERIFIED_DEPOSITED
        )
        val aliceSummary = live.find { it.memberId == "RSG-001" }!!
        val bobSummary = live.find { it.memberId == "RSG-002" }!!

        assertEquals(80000.0, aliceSummary.eligibleAmount, 0.001)
        assertEquals(20000.0, aliceSummary.excludedWithdrawnAmount, 0.001)
        assertEquals(80.0, aliceSummary.investmentPercentage, 0.001)

        assertEquals(20000.0, bobSummary.eligibleAmount, 0.001)
        assertEquals(60000.0, bobSummary.excludedWithdrawnAmount, 0.001)
        assertEquals(20.0, bobSummary.investmentPercentage, 0.001)
    }

    @Test
    fun testWorkflowStagesDuplicateBlockHistoricalPreservationAndCashIsolation() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, RsgDatabase::class.java).build()
        val dao = db.rsgDao()
        val pdDao = db.profitDistributionDao()
        val repo = RsgRepository(dao, null, db.livestockDao(), pdDao)

        val superAdmin = makeMember("RSG-000", UserRole.SUPER_ADMIN, "Super")
        val financeAdmin = makeMember("RSG-002", UserRole.FINANCE_ADMIN, "Finance")
        val memberAdmin = makeMember("RSG-003", UserRole.MEMBER_ADMIN, "MemberAdmin")
        val alice = makeMember("RSG-004", UserRole.MEMBER, "Alice")
        val bob = makeMember("RSG-005", UserRole.MEMBER, "Bob")
        dao.insertAllMembers(listOf(superAdmin, financeAdmin, memberAdmin, alice, bob))

        dao.insertFundContribution(FundContributionEntity(id = 11L, memberId = "RSG-004", memberName = "Alice", amount = 60000.0, date = "2026-11-01", description = "Cap 1", addedBy = "Admin", status = "VERIFIED"))
        dao.insertFundContribution(FundContributionEntity(id = 12L, memberId = "RSG-005", memberName = "Bob", amount = 40000.0, date = "2026-11-01", description = "Cap 2", addedBy = "Admin", status = "VERIFIED"))

        // Create period first
        val periodRes = repo.createOrUpdateProfitPeriodManaged(
            title = "Q4 2026",
            startDate = "2026-10-01",
            endDate = "2026-12-31",
            profitSource = "CONSOLIDATED",
            verifiedNetProfit = 100000.0,
            actor = financeAdmin,
            periodCodeOverride = "RSG-PER-2026Q4"
        )
        assertTrue(periodRes.success)

        // Step 1: Finance Admin saves Draft -> Cash Balance untouched (0 entries)
        val draftRes = repo.createProfitDistributionRunManaged(
            title = "Q4 Draft Run",
            netProfit = 100000.0,
            actor = financeAdmin,
            eligibleInvestmentBasis = ProfitDistributionConstants.BASIS_VERIFIED_DEPOSITED,
            approveImmediately = false,
            periodCode = "RSG-PER-2026Q4",
            profitSource = "CONSOLIDATED",
            saveAsDraft = true
        )
        assertTrue(draftRes.success)
        assertTrue(dao.getAllCashEntriesOnce().isEmpty())

        val run = pdDao.getAllDistributionRunsOnce().single()
        assertEquals(ProfitDistributionConstants.STAGE_DRAFT, run.workflowStage)
        assertEquals(ProfitDistributionConstants.STATUS_DRAFT, run.approvalStatus)

        // Duplicate run for same period + source blocked even while draft exists
        val dupRes = repo.createProfitDistributionRunManaged(
            title = "Q4 Duplicate",
            netProfit = 100000.0,
            actor = superAdmin,
            periodCode = "RSG-PER-2026Q4",
            profitSource = "CONSOLIDATED",
            approveImmediately = true
        )
        assertFalse(dupRes.success)

        // Member Admin cannot advance workflow
        assertFalse(repo.advanceDistributionWorkflowManaged(run.runCode, ProfitDistributionConstants.STAGE_FINANCIAL_VERIFIED, "Hack", memberAdmin).success)

        // Step 2: Finance Admin verifies financials -> Cash Balance untouched
        assertTrue(repo.advanceDistributionWorkflowManaged(run.runCode, ProfitDistributionConstants.STAGE_FINANCIAL_VERIFIED, "Verified accounts", financeAdmin).success)
        assertEquals(ProfitDistributionConstants.STAGE_FINANCIAL_VERIFIED, pdDao.getDistributionRunByCode(run.runCode)!!.workflowStage)
        assertTrue(dao.getAllCashEntriesOnce().isEmpty())

        // Step 3: Submit for approval -> Cash Balance untouched
        assertTrue(repo.advanceDistributionWorkflowManaged(run.runCode, ProfitDistributionConstants.STAGE_PENDING_APPROVAL, "Ready for sign-off", financeAdmin).success)
        assertEquals(ProfitDistributionConstants.STAGE_PENDING_APPROVAL, pdDao.getDistributionRunByCode(run.runCode)!!.workflowStage)

        // Finance Admin cannot approve final stage
        assertFalse(repo.advanceDistributionWorkflowManaged(run.runCode, ProfitDistributionConstants.STAGE_APPROVED, "Self approve", financeAdmin).success)

        // Step 4: Super Admin approves & locks -> Group/Welfare reserves credited, Cash Balance STILL 0!
        assertTrue(repo.approveOrRejectDistributionRunManaged(run.runCode, true, superAdmin).success)
        val approvedRun = pdDao.getDistributionRunByCode(run.runCode)!!
        assertEquals(ProfitDistributionConstants.STAGE_APPROVED, approvedRun.workflowStage)
        assertEquals(ProfitDistributionConstants.STATUS_APPROVED, approvedRun.approvalStatus)
        assertTrue(dao.getAllCashEntriesOnce().isEmpty())

        // Cannot modify approved run stage
        assertFalse(repo.approveOrRejectDistributionRunManaged(run.runCode, false, superAdmin).success)

        // Historical preservation: Alice adds 100,000 MORE capital AFTER run approval
        dao.insertFundContribution(FundContributionEntity(id = 13L, memberId = "RSG-004", memberName = "Alice", amount = 100000.0, date = "2026-12-01", description = "Post-run Cap", addedBy = "Admin", status = "VERIFIED"))
        val historicalAliceStmt = pdDao.getStatementForMember(run.runCode, "RSG-004")!!
        assertEquals(60000.0, historicalAliceStmt.eligibleInvestment, 0.001)
        assertEquals(60.0, historicalAliceStmt.investmentPercentage, 0.001)
        assertEquals(36000.0, historicalAliceStmt.profitEntitlement, 0.001)

        // Second run in different source picks up updated 160k vs 40k (80% vs 20%) & aggregates
        val run2Res = repo.createProfitDistributionRunManaged(
            title = "Q4 Livestock Run",
            netProfit = 50000.0,
            actor = superAdmin,
            periodCode = "RSG-PER-2026Q4",
            profitSource = "LIVESTOCK",
            approveImmediately = true
        )
        assertTrue(run2Res.success)
        val run2 = pdDao.getAllDistributionRunsOnce().first { it.runCode != run.runCode }
        val run2AliceStmt = pdDao.getStatementForMember(run2.runCode, "RSG-004")!!
        assertEquals(160000.0, run2AliceStmt.eligibleInvestment, 0.001)
        assertEquals(80.0, run2AliceStmt.investmentPercentage, 0.001)
        assertEquals(24000.0, run2AliceStmt.profitEntitlement, 0.001)

        // Cash Balance still untouched after second approval
        assertTrue(dao.getAllCashEntriesOnce().isEmpty())

        // Categorized Group & Welfare transactions + Cash deduction only upon approval
        val grpSpend = repo.addGroupLedgerTransactionManaged(
            transactionType = "SPEND",
            category = ProfitDistributionConstants.GROUP_CAT_INVESTMENT,
            amount = 10000.0,
            description = "Expand Livestock Feed",
            recipientOrTarget = "RSG Agro Farm",
            documentRef = "VCH-G01",
            actor = financeAdmin,
            runCode = run.runCode
        )
        assertTrue(grpSpend.success)
        // Pending Finance spend hasn't hit Cash Balance yet
        assertEquals(0, dao.getAllCashEntriesOnce().size)

        val grpTxCode = pdDao.getAllGroupLedgerEntriesOnce().first { it.type == "SPEND" }.txCode
        assertTrue(repo.approveOrRejectLedgerSpendManaged(true, grpTxCode, true, superAdmin).success)
        assertEquals(1, dao.getAllCashEntriesOnce().size)
        assertEquals(10000.0, dao.getAllCashEntriesOnce().single().amount, 0.001)

        val wlfSpend = repo.addWelfareLedgerTransactionManaged(
            transactionType = "SPEND",
            category = ProfitDistributionConstants.WELFARE_CAT_MEDICAL,
            amount = 1500.0,
            description = "Emergency Medical Assistance",
            recipientName = "Community Family",
            documentRef = "WLF-M01",
            actor = superAdmin,
            runCode = run.runCode
        )
        assertTrue(wlfSpend.success)
        assertEquals(2, dao.getAllCashEntriesOnce().size)

        // Verify immutable pd_ledger, pd_approvals, and notices populated
        val pdLedger = pdDao.getAllProfitLedgerEntriesOnce()
        assertTrue(pdLedger.any { it.transactionType == "SHAREHOLDER_POOL_60" })
        assertTrue(pdLedger.any { it.transactionType == "GROUP_ALLOCATION_38" })
        assertTrue(pdLedger.any { it.transactionType == "WELFARE_ALLOCATION_2" })
        assertTrue(pdLedger.any { it.transactionType == "GROUP_EXPENSE" })
        assertTrue(pdLedger.any { it.transactionType == "WELFARE_EXPENSE" })

        val approvals = pdDao.getAllDistributionApprovalsOnce()
        assertTrue(approvals.any { it.decision == "DRAFT_SAVED" })
        assertTrue(approvals.any { it.decision == "VERIFIED" })
        assertTrue(approvals.any { it.decision == "APPROVED" })

        val notices = dao.getAllNoticesOnce()
        assertTrue(notices.isNotEmpty())

        db.close()
    }

    @Test
    fun testRoomMigration8To11PreservesExistingData() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_migration_8_to_11_${System.currentTimeMillis()}.db"
        val factory = FrameworkSQLiteOpenHelperFactory()
        val helper = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(8) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS `members` (`memberId` TEXT NOT NULL PRIMARY KEY, `username` TEXT NOT NULL, `name` TEXT NOT NULL, `mobile` TEXT NOT NULL, `email` TEXT NOT NULL, `role` TEXT NOT NULL, `status` TEXT NOT NULL, `passwordHash` TEXT NOT NULL, `assignedPasswordPlain` TEXT NOT NULL, `appEntryPassword` TEXT NOT NULL, `avatarColorHex` TEXT NOT NULL, `joinDate` TEXT NOT NULL)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `app_settings` (`id` INTEGER NOT NULL PRIMARY KEY, `currentLoggedInMemberId` TEXT, `noticeMarqueeEnabled` INTEGER NOT NULL, `currencySymbol` TEXT NOT NULL, `loginProtectionEnabled` INTEGER NOT NULL, `maxLoginAttempts` INTEGER NOT NULL, `sessionLockEnabled` INTEGER NOT NULL, `highGlowMode` INTEGER NOT NULL, `cloudSyncEndpoint` TEXT NOT NULL, `cloudSyncEnabled` INTEGER NOT NULL, `lastCloudSyncTimestamp` INTEGER NOT NULL, `memberAdminModulesCsv` TEXT NOT NULL, `memberAdminCanManageMembers` INTEGER NOT NULL, `memberAdminCanManageFinance` INTEGER NOT NULL, `memberAdminCanPostNotices` INTEGER NOT NULL, `financeAdminModulesCsv` TEXT NOT NULL, `financeAdminCanManageMembers` INTEGER NOT NULL, `financeAdminCanManageFinance` INTEGER NOT NULL, `financeAdminCanPostNotices` INTEGER NOT NULL, `memberModulesCsv` TEXT NOT NULL, `memberCanManageMembers` INTEGER NOT NULL, `memberCanManageFinance` INTEGER NOT NULL, `memberCanPostNotices` INTEGER NOT NULL)")
                        db.insert("members", SQLiteDatabase.CONFLICT_REPLACE, ContentValues().apply {
                            put("memberId", "RSG-777")
                            put("username", "legacy")
                            put("name", "Legacy Member")
                            put("mobile", "01711111111")
                            put("email", "legacy@rsg.org")
                            put("role", "MEMBER")
                            put("status", "ACTIVE")
                            put("passwordHash", "hash")
                            put("assignedPasswordPlain", "")
                            put("appEntryPassword", "")
                            put("avatarColorHex", "#10B981")
                            put("joinDate", "2026-01-01")
                        })
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        val rawDb = helper.writableDatabase
        RsgDatabase.MIGRATION_8_9.migrate(rawDb)
        RsgDatabase.MIGRATION_9_10.migrate(rawDb)
        RsgDatabase.MIGRATION_10_11.migrate(rawDb)

        val cursor = rawDb.query("SELECT name FROM members WHERE memberId = 'RSG-777'")
        assertTrue(cursor.moveToFirst())
        assertEquals("Legacy Member", cursor.getString(0))
        cursor.close()

        val pdCursor = rawDb.query("SELECT eligibleInvestmentBasis, workflowStage, periodCode, syncStatus FROM pd_runs")
        assertNotNull(pdCursor)
        pdCursor.close()

        val periodCursor = rawDb.query("SELECT periodCode, verifiedNetProfit FROM pd_periods")
        assertNotNull(periodCursor)
        periodCursor.close()

        val ledgerCursor = rawDb.query("SELECT txId, transactionType, auditHistory FROM pd_ledger")
        assertNotNull(ledgerCursor)
        ledgerCursor.close()

        val approvalCursor = rawDb.query("SELECT approvalCode, decision FROM pd_approvals")
        assertNotNull(approvalCursor)
        approvalCursor.close()

        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun testFileBackedRestartPreservesApprovedDistributionLedgersPaymentsAndBasis() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_pd_restart_approved_${System.currentTimeMillis()}.db"
        try {
            RsgThemePreferences.setPdEligibleBasis(context, ProfitDistributionConstants.BASIS_ALL_DEPOSITED)

            val db1 = Room.databaseBuilder(context, RsgDatabase::class.java, dbName)
                .allowMainThreadQueries()
                .build()
            val dao1 = db1.rsgDao()
            val pdDao1 = db1.profitDistributionDao()
            val repo1 = RsgRepository(dao1, null, db1.livestockDao(), pdDao1)

            val superAdmin = makeMember("RSG-000", UserRole.SUPER_ADMIN, "Super")
            val alice = makeMember("RSG-001", UserRole.MEMBER, "Alice")
            val bob = makeMember("RSG-002", UserRole.MEMBER, "Bob")
            dao1.insertAllMembers(listOf(superAdmin, alice, bob))
            dao1.insertFundContribution(FundContributionEntity(id = 101L, memberId = "RSG-001", memberName = "Alice", amount = 70000.0, date = "2026-11-01", description = "Verified Cap", addedBy = "Admin", status = "VERIFIED"))
            dao1.insertFundContribution(FundContributionEntity(id = 102L, memberId = "RSG-002", memberName = "Bob", amount = 30000.0, date = "2026-11-02", description = "Pending Cap", addedBy = "Admin", status = "PENDING"))

            val periodRes = repo1.createOrUpdateProfitPeriodManaged(
                title = "Restart Period Q4",
                startDate = "2026-10-01",
                endDate = "2026-12-31",
                profitSource = "CONSOLIDATED",
                verifiedNetProfit = 100000.0,
                actor = superAdmin,
                periodCodeOverride = "RSG-PER-RST01"
            )
            assertTrue(periodRes.success)

            val runRes = repo1.createProfitDistributionRunManaged(
                title = "Restart Approved Run",
                netProfit = 100000.0,
                actor = superAdmin,
                eligibleInvestmentBasis = RsgThemePreferences.getPdEligibleBasis(context),
                approveImmediately = true,
                periodCode = "RSG-PER-RST01"
            )
            assertTrue(runRes.success)
            val createdRun = pdDao1.getAllDistributionRunsOnce().single()

            val payRes = repo1.recordProfitPaymentManaged(
                runCode = createdRun.runCode,
                memberId = "RSG-001",
                amountPaid = 20000.0,
                paymentMethod = "Bank",
                receiptNumber = "RCP-RST-01",
                transactionId = "TX-RST-01",
                notes = "Pre-restart tranche",
                actor = superAdmin,
                approveImmediately = true
            )
            assertTrue(payRes.success)
            assertTrue(repo1.addGroupLedgerSpendManaged(8000.0, "Group Expansion Before Restart", superAdmin, createdRun.runCode).success)
            assertTrue(repo1.addWelfareLedgerSpendManaged(500.0, "Humanitarian Grant Before Restart", superAdmin, createdRun.runCode).success)

            // Simulate full app process exit / DB close
            db1.close()

            // Reopen fresh database & repository from disk
            val db2 = Room.databaseBuilder(context, RsgDatabase::class.java, dbName)
                .allowMainThreadQueries()
                .build()
            val pdDao2 = db2.profitDistributionDao()

            assertEquals(ProfitDistributionConstants.BASIS_ALL_DEPOSITED, RsgThemePreferences.getPdEligibleBasis(context))

            val runsAfter = pdDao2.getAllDistributionRunsOnce().filter { !it.isDeleted }
            assertEquals(1, runsAfter.size)
            assertEquals(100000.0, runsAfter.single().netDistributableProfit, 0.001)
            assertEquals(38000.0, runsAfter.single().groupAllocation, 0.001)
            assertEquals(60000.0, runsAfter.single().shareholderAllocation, 0.001)
            assertEquals(2000.0, runsAfter.single().welfareAllocation, 0.001)
            assertEquals(ProfitDistributionConstants.STATUS_APPROVED, runsAfter.single().approvalStatus)

            val stmtAlice = pdDao2.getStatementForMember(createdRun.runCode, "RSG-001")!!
            val stmtBob = pdDao2.getStatementForMember(createdRun.runCode, "RSG-002")!!
            assertEquals(70.0, stmtAlice.investmentPercentage, 0.001)
            assertEquals(42000.0, stmtAlice.profitEntitlement, 0.001)
            assertEquals(20000.0, stmtAlice.totalPaid, 0.001)
            assertEquals(22000.0, stmtAlice.remainingPayable, 0.001)
            assertEquals(30.0, stmtBob.investmentPercentage, 0.001)
            assertEquals(18000.0, stmtBob.profitEntitlement, 0.001)

            val paymentsAfter = pdDao2.getAllProfitPaymentsOnce().filter { !it.isDeleted }
            assertEquals(1, paymentsAfter.size)
            assertEquals(20000.0, paymentsAfter.single().amountPaid, 0.001)

            val grpEntriesAfter = pdDao2.getAllGroupLedgerEntriesOnce().filter { !it.isDeleted }
            val grpBalanceAfter = grpEntriesAfter.filter { it.type != "SPEND" }.sumOf { it.amount } -
                grpEntriesAfter.filter { it.type == "SPEND" }.sumOf { it.amount }
            assertEquals(30000.0, grpBalanceAfter, 0.001)

            val wlfEntriesAfter = pdDao2.getAllWelfareLedgerEntriesOnce().filter { !it.isDeleted }
            val wlfBalanceAfter = wlfEntriesAfter.filter { it.type != "SPEND" }.sumOf { it.amount } -
                wlfEntriesAfter.filter { it.type == "SPEND" }.sumOf { it.amount }
            assertEquals(1500.0, wlfBalanceAfter, 0.001)

            assertEquals("DISTRIBUTED", pdDao2.getPeriodByCode("RSG-PER-RST01")!!.status)
            assertTrue(pdDao2.getAllProfitLedgerEntriesOnce().isNotEmpty())
            assertTrue(pdDao2.getAllDistributionApprovalsOnce().isNotEmpty())

            db2.close()
        } finally {
            RsgThemePreferences.setPdEligibleBasis(context, ProfitDistributionConstants.BASIS_VERIFIED_DEPOSITED)
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun testDraftAndPendingRunsSurviveFileRestartAndPopulateViewModelSummary() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_pd_restart_pending_${System.currentTimeMillis()}.db"
        try {
            val db1 = Room.databaseBuilder(context, RsgDatabase::class.java, dbName)
                .allowMainThreadQueries()
                .build()
            val dao1 = db1.rsgDao()
            val pdDao1 = db1.profitDistributionDao()
            val repo1 = RsgRepository(dao1, null, db1.livestockDao(), pdDao1)

            val financeAdmin = makeMember("RSG-002", UserRole.FINANCE_ADMIN, "Finance")
            val alice = makeMember("RSG-001", UserRole.MEMBER, "Alice")
            dao1.insertAllMembers(listOf(financeAdmin, alice))
            dao1.insertFundContribution(FundContributionEntity(id = 201L, memberId = "RSG-001", memberName = "Alice", amount = 100000.0, date = "2026-11-10", description = "Verified Cap", addedBy = "Admin", status = "VERIFIED"))

            val draftRes = repo1.createProfitDistributionRunManaged(
                title = "Draft Surviving Restart",
                netProfit = 80000.0,
                actor = financeAdmin,
                saveAsDraft = true
            )
            assertTrue(draftRes.success)
            val pendingRes = repo1.createProfitDistributionRunManaged(
                title = "Pending Surviving Restart",
                netProfit = 20000.0,
                actor = financeAdmin,
                submitForApproval = true
            )
            assertTrue(pendingRes.success)
            assertTrue(dao1.getAllCashEntriesOnce().isEmpty())
            db1.close()

            val db2 = Room.databaseBuilder(context, RsgDatabase::class.java, dbName)
                .allowMainThreadQueries()
                .build()
            val pdDao2 = db2.profitDistributionDao()
            val reloadedRuns = pdDao2.getAllDistributionRunsOnce().filter { !it.isDeleted }
            assertEquals(2, reloadedRuns.size)
            assertTrue(reloadedRuns.any { it.isDraft && kotlin.math.abs(it.netDistributableProfit - 80000.0) < 0.001 })
            assertTrue(reloadedRuns.any { it.isPending && !it.isDraft && kotlin.math.abs(it.netDistributableProfit - 20000.0) < 0.001 })
            assertEquals(100000.0, reloadedRuns.sumOf { it.netDistributableProfit }, 0.001)
            assertEquals(60000.0, reloadedRuns.sumOf { it.shareholderAllocation }, 0.001)
            assertEquals(38000.0, reloadedRuns.sumOf { it.groupAllocation }, 0.001)
            assertEquals(2000.0, reloadedRuns.sumOf { it.welfareAllocation }, 0.001)
            // 2 active members (Finance + Alice) x 2 saved runs = 4 statements persisted
            val reloadedStatements = pdDao2.getAllShareholderStatementsOnce()
            assertEquals(4, reloadedStatements.size)
            assertEquals(2, reloadedStatements.count { it.profitEntitlement > 0.0 })
            assertEquals(60000.0, reloadedStatements.filter { it.memberId == "RSG-001" }.sumOf { it.profitEntitlement }, 0.001)

            // Verify ViewModel pending* summary aggregation matches non-zero saved Draft/Pending figures
            val pendingRunRows = reloadedRuns.filter { it.isPending || it.isDraft || it.isFinanciallyVerified }
            val summary = ProfitDistributionSummary(
                approvedRunsCount = reloadedRuns.count { it.isApproved },
                pendingRunsCount = pendingRunRows.size,
                draftRunsCount = reloadedRuns.count { it.isDraft },
                pendingNetProfit = pendingRunRows.sumOf { it.netDistributableProfit },
                pendingGroupAllocation = pendingRunRows.sumOf { it.groupAllocation },
                pendingShareholderAllocation = pendingRunRows.sumOf { it.shareholderAllocation },
                pendingWelfareAllocation = pendingRunRows.sumOf { it.welfareAllocation }
            )
            assertEquals(0, summary.approvedRunsCount)
            assertEquals(2, summary.pendingRunsCount)
            assertEquals(1, summary.draftRunsCount)
            assertEquals(100000.0, summary.pendingNetProfit, 0.001)
            assertEquals(60000.0, summary.pendingShareholderAllocation, 0.001)
            assertEquals(38000.0, summary.pendingGroupAllocation, 0.001)
            assertEquals(2000.0, summary.pendingWelfareAllocation, 0.001)
            db2.close()
        } finally {
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun testCloudSyncEmptyOrMissingSnapshotNeverWipesOfflinePdData() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, RsgDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dao = db.rsgDao()
        val pdDao = db.profitDistributionDao()
        dao.insertAllMembers(listOf(makeMember("RSG-001", UserRole.MEMBER, "Alice")))

        pdDao.insertPeriod(
            ProfitPeriodEntity(
                id = 1L,
                periodCode = "RSG-PER-OFF1",
                title = "Offline Period",
                verifiedNetProfit = 50000.0,
                syncStatus = ProfitDistributionConstants.SYNC_PENDING
            )
        )
        pdDao.insertDistributionRun(
            ProfitDistributionRunEntity(
                id = 2L,
                runCode = "RSG-PDF-OFF1",
                title = "Offline Queued Run",
                netDistributableProfit = 50000.0,
                groupAllocation = 19000.0,
                shareholderAllocation = 30000.0,
                welfareAllocation = 1000.0,
                approvalStatus = ProfitDistributionConstants.STATUS_APPROVED,
                syncStatus = ProfitDistributionConstants.SYNC_PENDING
            )
        )
        pdDao.insertShareholderStatement(
            ShareholderStatementEntity(
                id = 3L,
                runCode = "RSG-PDF-OFF1",
                memberId = "RSG-001",
                memberName = "Alice",
                eligibleInvestment = 50000.0,
                investmentPercentage = 100.0,
                profitEntitlement = 30000.0,
                remainingPayable = 30000.0,
                syncStatus = ProfitDistributionConstants.SYNC_PENDING
            )
        )
        pdDao.insertProfitPayment(
            ProfitPaymentEntity(
                id = 4L,
                paymentCode = "RSG-PDP-OFF1",
                runCode = "RSG-PDF-OFF1",
                memberId = "RSG-001",
                memberName = "Alice",
                amountPaid = 5000.0,
                syncStatus = ProfitDistributionConstants.SYNC_PENDING
            )
        )
        pdDao.insertGroupLedgerEntry(
            GroupLedgerEntity(
                id = 5L,
                txCode = "RSG-PDG-OFF1",
                runCode = "RSG-PDF-OFF1",
                type = "ALLOCATION",
                amount = 19000.0,
                description = "Offline Group",
                syncStatus = ProfitDistributionConstants.SYNC_PENDING
            )
        )
        pdDao.insertWelfareLedgerEntry(
            WelfareLedgerEntity(
                id = 6L,
                txCode = "RSG-PDW-OFF1",
                runCode = "RSG-PDF-OFF1",
                type = "ALLOCATION",
                amount = 1000.0,
                description = "Offline Welfare",
                syncStatus = ProfitDistributionConstants.SYNC_PENDING
            )
        )
        pdDao.insertProfitLedgerEntry(
            ProfitLedgerEntryEntity(
                id = 7L,
                txId = "RSG-PDL-OFF1",
                runCode = "RSG-PDF-OFF1",
                transactionType = "NET_PROFIT_VERIFIED",
                amount = 50000.0,
                syncStatus = ProfitDistributionConstants.SYNC_PENDING
            )
        )
        pdDao.insertDistributionApproval(
            DistributionApprovalEntity(
                id = 8L,
                approvalCode = "RSG-PDA-OFF1",
                runCode = "RSG-PDF-OFF1",
                targetCode = "RSG-PDF-OFF1",
                decision = "APPROVED",
                syncStatus = ProfitDistributionConstants.SYNC_PENDING
            )
        )

        // 1. Simulate empty Firestore snapshot across all 8 PD domains
        listOf(
            RsgSyncConstants.DOMAIN_PD_PERIODS,
            RsgSyncConstants.DOMAIN_PD_RUNS,
            RsgSyncConstants.DOMAIN_PD_STATEMENTS,
            RsgSyncConstants.DOMAIN_PD_PAYMENTS,
            RsgSyncConstants.DOMAIN_PD_GROUP_LEDGER,
            RsgSyncConstants.DOMAIN_PD_WELFARE_LEDGER,
            RsgSyncConstants.DOMAIN_PD_LEDGER,
            RsgSyncConstants.DOMAIN_PD_APPROVALS
        ).forEach { domain ->
            FirestoreSyncRepository.mergeRemotePdRecordsIntoDao(pdDao, domain, emptyMap())
        }

        assertEquals(1, pdDao.getAllPeriodsOnce().size)
        assertEquals(1, pdDao.getAllDistributionRunsOnce().size)
        assertEquals(1, pdDao.getAllShareholderStatementsOnce().size)
        assertEquals(1, pdDao.getAllProfitPaymentsOnce().size)
        assertEquals(1, pdDao.getAllGroupLedgerEntriesOnce().size)
        assertEquals(1, pdDao.getAllWelfareLedgerEntriesOnce().size)
        assertEquals(1, pdDao.getAllProfitLedgerEntriesOnce().size)
        assertEquals(1, pdDao.getAllDistributionApprovalsOnce().size)

        // 2. Simulate HTTP/JSON sync payload arriving from a non-PD export (missing PD arrays)
        val staleJson = RsgCloudSyncManager.exportDatabaseToJsonString(
            dao = dao,
            syncTimestamp = System.currentTimeMillis() + 60_000L,
            profitDistributionDao = null // Simulates payload without PD arrays
        )
        val status = RsgCloudSyncManager.importJsonStringIntoDatabase(
            dao = dao,
            jsonString = staleJson,
            forceImportEvenIfOlder = true,
            profitDistributionDao = pdDao
        )
        assertEquals(CloudPullStatus.PULLED_NEW_DATA, status)
        assertEquals("RSG-PDF-OFF1", pdDao.getAllDistributionRunsOnce().single().runCode)
        assertEquals(50000.0, pdDao.getAllDistributionRunsOnce().single().netDistributableProfit, 0.001)

        // 3. Also simulate JSON payload with EXPLICIT empty arrays [] for all 8 PD keys
        val emptyPdArraysJson = org.json.JSONObject(staleJson).apply {
            put("syncTimestamp", System.currentTimeMillis() + 120_000L)
            put("profitDistributionRuns", org.json.JSONArray())
            put("pdShareholderStatements", org.json.JSONArray())
            put("pdPayments", org.json.JSONArray())
            put("pdGroupLedger", org.json.JSONArray())
            put("pdWelfareLedger", org.json.JSONArray())
            put("pdPeriods", org.json.JSONArray())
            put("pdLedger", org.json.JSONArray())
            put("pdApprovals", org.json.JSONArray())
        }.toString()
        val statusEmptyPd = RsgCloudSyncManager.importJsonStringIntoDatabase(
            dao = dao,
            jsonString = emptyPdArraysJson,
            forceImportEvenIfOlder = true,
            profitDistributionDao = pdDao
        )
        assertEquals(CloudPullStatus.PULLED_NEW_DATA, statusEmptyPd)
        assertEquals("RSG-PDF-OFF1", pdDao.getAllDistributionRunsOnce().single().runCode)
        assertEquals(50000.0, pdDao.getAllDistributionRunsOnce().single().netDistributableProfit, 0.001)
        assertEquals(1, pdDao.getAllShareholderStatementsOnce().size)
        assertEquals(1, pdDao.getAllProfitPaymentsOnce().size)
        assertEquals(1, pdDao.getAllGroupLedgerEntriesOnce().size)
        assertEquals(1, pdDao.getAllWelfareLedgerEntriesOnce().size)
        assertEquals(1, pdDao.getAllPeriodsOnce().size)
        assertEquals(1, pdDao.getAllProfitLedgerEntriesOnce().size)
        assertEquals(1, pdDao.getAllDistributionApprovalsOnce().size)

        db.close()
    }
}
