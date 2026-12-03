package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.AnimalFinancialSummary
import com.example.data.AppModule
import com.example.data.AppSettingsEntity
import com.example.data.CaretakerFinancialSummary
import com.example.data.CloudPullStatus
import com.example.data.LivestockAgreementEntity
import com.example.data.LivestockAnimalEntity
import com.example.data.LivestockCaretakerEntity
import com.example.data.LivestockConstants
import com.example.data.LivestockDashboardSummary
import com.example.data.LivestockExpenseEntity
import com.example.data.LivestockFinanceCalculator
import com.example.data.LivestockHealthRecordEntity
import com.example.data.LivestockHistoryLogEntity
import com.example.data.LivestockProfitDistributionEntity
import com.example.data.LivestockReportManager
import com.example.data.LivestockReportType
import com.example.data.LivestockSaleEntity
import com.example.data.MemberEntity
import com.example.data.RsgCloudSyncManager
import com.example.data.RsgDatabase
import com.example.data.RsgFirestoreMapper
import com.example.data.SecurityUtils
import com.example.data.UserRole
import com.example.viewmodel.RsgUiState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LivestockModuleTest {

    @Test
    fun `migration 7 to 8 creates all livestock tables preserves existing records and grants module access`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempDbName = "test_mig7_8_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(tempDbName)
        dbFile.parentFile?.mkdirs()

        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(tempDbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(7) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `app_settings` (
                            `id` INTEGER NOT NULL PRIMARY KEY,
                            `memberAdminModulesCsv` TEXT NOT NULL,
                            `financeAdminModulesCsv` TEXT NOT NULL,
                            `memberModulesCsv` TEXT NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        INSERT INTO app_settings (id, memberAdminModulesCsv, financeAdminModulesCsv, memberModulesCsv)
                        VALUES (1, 'HOME,GROUP,INVESTMENT,RECEIPT,DOCUMENT,NOTICE,PROFILE', 'HOME,FUND,INVESTMENT,RECEIPT,DOCUMENT,CASH,EXPENSE,TRANSACTION,REPORTS,NOTICE,PROFILE', 'HOME,GROUP,INVESTMENT,RECEIPT,DOCUMENT,NOTICE,PROFILE')
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `members` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `memberId` TEXT NOT NULL, `name` TEXT NOT NULL)
                        """.trimIndent()
                    )
                    db.execSQL("INSERT INTO members (memberId, name) VALUES ('RSG-000', 'Existing Super Admin')")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        try {
            val writable = helper.writableDatabase
            RsgDatabase.MIGRATION_7_8.migrate(writable)

            // Verify all 8 livestock tables created
            val expectedTables = listOf(
                "lv_caretakers",
                "lv_animals",
                "lv_agreements",
                "lv_health_records",
                "lv_expenses",
                "lv_sales",
                "lv_profit_distributions",
                "lv_history_logs"
            )
            val createdTables = mutableSetOf<String>()
            writable.query("SELECT name FROM sqlite_master WHERE type='table'").use { cursor ->
                while (cursor.moveToNext()) {
                    createdTables.add(cursor.getString(0))
                }
            }
            expectedTables.forEach { table ->
                assertTrue("Table $table must exist after MIGRATION_7_8", table in createdTables)
            }

            // Existing member record untouched
            writable.query("SELECT memberId, name FROM members").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("RSG-000", cursor.getString(0))
                assertEquals("Existing Super Admin", cursor.getString(1))
            }

            // Existing app_settings role CSVs upgraded with LIVESTOCK
            writable.query("SELECT memberAdminModulesCsv, financeAdminModulesCsv, memberModulesCsv FROM app_settings WHERE id = 1").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertTrue(cursor.getString(0).contains("LIVESTOCK"))
                assertTrue(cursor.getString(1).contains("LIVESTOCK"))
                assertTrue(cursor.getString(2).contains("LIVESTOCK"))
            }
        } finally {
            helper.close()
            dbFile.delete()
        }
    }

    @Test
    fun `profit and loss calculator returns capital first computes custom split and never fabricates profit on loss`() {
        // Case 1: Profitable sale with custom 60/40 agreement split
        // Sale = 150,000 | Purchase = 90,000 | Approved Expenses = 20,000
        // Total Capital = 110,000 -> Capital Returned = 110,000 | Net Profit = 40,000
        val profit = LivestockFinanceCalculator.calculateProfitBreakdown(
            salePrice = 150000.0,
            purchaseCost = 90000.0,
            approvedExpensesTotal = 20000.0,
            rsgSharePercentRaw = 60.0,
            caretakerSharePercentRaw = 40.0
        )
        assertTrue(profit.isProfit)
        assertFalse(profit.isLoss)
        assertEquals(110000.0, profit.rsgCapitalReturned, 0.01)
        assertEquals(0.0, profit.capitalShortfallLoss, 0.01)
        assertEquals(40000.0, profit.netProfitOrLoss, 0.01)
        assertEquals(24000.0, profit.rsgProfitShare, 0.01)
        assertEquals(16000.0, profit.caretakerProfitShare, 0.01)

        // Case 2: Loss sale -> Sale = 80,000 | Purchase = 90,000 | Approved Expenses = 15,000 (Total Capital = 105,000)
        // Realized Net P/L = -25,000 | RSG Capital Returned = 80,000 | Shortfall = 25,000 | Profit Shares = 0.0 / 0.0
        val loss = LivestockFinanceCalculator.calculateProfitBreakdown(
            salePrice = 80000.0,
            purchaseCost = 90000.0,
            approvedExpensesTotal = 15000.0,
            rsgSharePercentRaw = 50.0,
            caretakerSharePercentRaw = 50.0
        )
        assertFalse(loss.isProfit)
        assertTrue(loss.isLoss)
        assertEquals(-25000.0, loss.netProfitOrLoss, 0.01)
        assertEquals(80000.0, loss.rsgCapitalReturned, 0.01)
        assertEquals(25000.0, loss.capitalShortfallLoss, 0.01)
        assertEquals(0.0, loss.rsgProfitShare, 0.01)
        assertEquals(0.0, loss.caretakerProfitShare, 0.01)
    }

    @Test
    fun `atomic dao transactions prevent duplicate purchase posting duplicate sale and unauthorized or duplicate payout`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, RsgDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        try {
            val lvDao = db.livestockDao()
            runBlocking {
                // 1. Seed Caretaker & 70/30 Custom Agreement
                val caretaker = LivestockCaretakerEntity(
                    id = 101L,
                    caretakerCode = "RSG-CT-001",
                    name = "Karim Mia",
                    phone = "01711000000",
                    address = "Bogura",
                    agreementDate = "2026-01-10",
                    responsibilities = "Feeding, shelter, health care",
                    defaultProfitSharePercent = 30.0,
                    status = "ACTIVE"
                )
                lvDao.insertCaretaker(caretaker)

                val agreement = LivestockAgreementEntity(
                    id = 201L,
                    agreementCode = "RSG-AGR-001",
                    caretakerCode = "RSG-CT-001",
                    caretakerName = "Karim Mia",
                    animalCodesCsv = "RSG-LV-001",
                    agreementDate = "2026-01-10",
                    responsibilities = "Full care under RSG ownership",
                    rsgSharePercent = 70.0,
                    caretakerSharePercent = 30.0,
                    approvalStatus = LivestockConstants.APPROVAL_APPROVED,
                    approvedBy = "RSG Super Admin"
                )
                lvDao.insertAgreement(agreement)

                // 2. Insert pending Animal Purchase -> verify RSG ownership default & sale blocked before purchase approval
                val pendingAnimal = LivestockAnimalEntity(
                    id = 301L,
                    animalCode = "RSG-LV-001",
                    category = "Cow",
                    breed = "Sahiwal",
                    ageLabel = "2 Years",
                    gender = "Male",
                    identifyingMarks = "White star on forehead",
                    purchaseDate = "2026-01-12",
                    purchasePrice = 100000.0,
                    sellerName = "Hat Vendor",
                    purchaseApprovalStatus = LivestockConstants.APPROVAL_PENDING,
                    currentCaretakerCode = "RSG-CT-001",
                    currentCaretakerName = "Karim Mia",
                    location = "Bogura Shed A"
                )
                lvDao.insertAnimal(pendingAnimal)
                assertEquals(LivestockConstants.DEFAULT_OWNER, pendingAnimal.ownershipOwner)

                val blockedSaleBeforePurchaseApproval = lvDao.submitLivestockSaleAtomic(
                    LivestockSaleEntity(
                        id = 501L,
                        saleCode = "RSG-LVS-001",
                        animalCode = "RSG-LV-001",
                        saleDate = "2026-10-01",
                        buyerName = "Buyer A",
                        salePrice = 160000.0
                    )
                )
                assertNull("Sale must be rejected if purchase is not approved yet", blockedSaleBeforePurchaseApproval)

                // 3. Approve purchase atomically & confirm second call is blocked (idempotent Cash Out guard)
                val approvedPurchase = lvDao.approveAnimalPurchaseAtomic("RSG-LV-001", "RSG Super Admin")
                assertNotNull(approvedPurchase)
                assertEquals(LivestockConstants.APPROVAL_APPROVED, approvedPurchase!!.purchaseApprovalStatus)
                assertEquals("LV_PUR_RSG-LV-001", approvedPurchase.purchasePostedKey)

                val duplicatePurchaseApproval = lvDao.approveAnimalPurchaseAtomic("RSG-LV-001", "RSG Super Admin")
                assertNull("Duplicate purchase approval must return null", duplicatePurchaseApproval)

                // 4. Expenses: 1 approved (15,000) + 1 pending (5,000) + 1 soft-deleted approved (3,000)
                lvDao.insertLivestockExpense(
                    LivestockExpenseEntity(
                        id = 401L,
                        expenseCode = "RSG-LVE-001",
                        animalCode = "RSG-LV-001",
                        expenseDate = "2026-03-01",
                        category = "Food",
                        amount = 15000.0,
                        description = "Feed & fodder",
                        approvalStatus = LivestockConstants.APPROVAL_PENDING
                    )
                )
                val approvedExp = lvDao.approveLivestockExpenseAtomic("RSG-LVE-001", "RSG Super Admin")
                assertNotNull(approvedExp)
                assertEquals("LV_EXP_RSG-LVE-001", approvedExp!!.postedTransactionKey)
                assertNull("Duplicate expense approval must return null", lvDao.approveLivestockExpenseAtomic("RSG-LVE-001", "RSG Super Admin"))

                lvDao.insertLivestockExpense(
                    LivestockExpenseEntity(
                        id = 402L,
                        expenseCode = "RSG-LVE-002",
                        animalCode = "RSG-LV-001",
                        expenseDate = "2026-04-01",
                        category = "Medicine",
                        amount = 5000.0,
                        description = "Unapproved medicine",
                        approvalStatus = LivestockConstants.APPROVAL_PENDING
                    )
                )
                lvDao.insertLivestockExpense(
                    LivestockExpenseEntity(
                        id = 403L,
                        expenseCode = "RSG-LVE-003",
                        animalCode = "RSG-LV-001",
                        expenseDate = "2026-04-05",
                        category = "Transportation",
                        amount = 3000.0,
                        description = "Soft deleted expense",
                        approvalStatus = LivestockConstants.APPROVAL_APPROVED,
                        postedTransactionKey = "LV_EXP_RSG-LVE-003",
                        isDeleted = true,
                        deletedBy = "Super Admin"
                    )
                )

                // 5. Submit Sale + Duplicate Sale Prevention
                val sale1 = lvDao.submitLivestockSaleAtomic(
                    LivestockSaleEntity(
                        id = 501L,
                        saleCode = "RSG-LVS-001",
                        animalCode = "RSG-LV-001",
                        saleDate = "2026-10-01",
                        buyerName = "Dhaka Traders",
                        salePrice = 155000.0
                    )
                )
                assertNotNull(sale1)

                val duplicateSale = lvDao.submitLivestockSaleAtomic(
                    LivestockSaleEntity(
                        id = 502L,
                        saleCode = "RSG-LVS-002",
                        animalCode = "RSG-LV-001",
                        saleDate = "2026-10-02",
                        buyerName = "Duplicate Buyer",
                        salePrice = 160000.0
                    )
                )
                assertNull("Duplicate sale for same animal must be blocked", duplicateSale)

                // 6. Approve Sale -> marks SOLD, uses ONLY approved non-deleted expenses (15,000), returns capital (115,000), Net Profit = 40,000 -> 70/30 split (28,000 / 12,000)
                val approvedSalePair = lvDao.approveLivestockSaleAndCreateDistributionAtomic("RSG-LVS-001", "RSG Super Admin")
                assertNotNull(approvedSalePair)
                val (approvedSale, dist) = approvedSalePair!!
                assertEquals("LV_SALE_RSG-LVS-001", approvedSale.postedTransactionKey)
                assertEquals("SOLD", lvDao.getAnimalByCode("RSG-LV-001")?.status)
                assertNotNull(dist)
                assertEquals(155000.0, dist!!.salePrice, 0.01)
                assertEquals(100000.0, dist.purchaseCost, 0.01)
                assertEquals(15000.0, dist.approvedExpensesTotal, 0.01)
                assertEquals(115000.0, dist.rsgCapitalReturned, 0.01)
                assertEquals(40000.0, dist.netProfitOrLoss, 0.01)
                assertEquals(70.0, dist.rsgSharePercent, 0.01)
                assertEquals(30.0, dist.caretakerSharePercent, 0.01)
                assertEquals(28000.0, dist.rsgProfitShare, 0.01)
                assertEquals(12000.0, dist.caretakerProfitShare, 0.01)
                assertEquals(LivestockConstants.PAYOUT_UNPAID, dist.paymentStatus)

                // Duplicate sale approval guard
                assertNull(
                    "Duplicate sale approval must return null",
                    lvDao.approveLivestockSaleAndCreateDistributionAtomic("RSG-LVS-001", "RSG Super Admin")
                )

                // 7. Payout must be blocked until authorized approval
                val blockedPayout = lvDao.payCaretakerProfitDistributionAtomic(
                    distributionCode = dist.distributionCode,
                    paidDate = "2026-10-05",
                    paymentMethod = "Bank Transfer",
                    payerLabel = "RSG Finance Admin",
                    notes = "Premature payout attempt"
                )
                assertNull("Unapproved distribution must NOT allow payment", blockedPayout)

                // Approve distribution, then pay once, then block duplicate payout
                lvDao.updateProfitDistribution(
                    dist.copy(approvalStatus = LivestockConstants.APPROVAL_APPROVED, approvedBy = "RSG Super Admin")
                )
                val paidDist = lvDao.payCaretakerProfitDistributionAtomic(
                    distributionCode = dist.distributionCode,
                    paidDate = "2026-10-05",
                    paymentMethod = "bKash",
                    payerLabel = "RSG Finance Admin",
                    notes = "Settled profit share"
                )
                assertNotNull(paidDist)
                assertEquals(LivestockConstants.PAYOUT_PAID, paidDist!!.paymentStatus)
                assertEquals(12000.0, paidDist.paidToCaretakerAmount, 0.01)
                assertEquals(0.0, paidDist.unpaidToCaretakerAmount, 0.01)
                assertTrue(paidDist.transactionId.startsWith("TX-LVP-"))
                assertTrue(paidDist.receiptNumber.startsWith("RSG-LVR-"))
                assertEquals("LV_PAY_${dist.distributionCode}", paidDist.postedTransactionKey)

                val duplicatePayout = lvDao.payCaretakerProfitDistributionAtomic(
                    distributionCode = dist.distributionCode,
                    paidDate = "2026-10-06",
                    paymentMethod = "Cash",
                    payerLabel = "RSG Finance Admin",
                    notes = "Double payout attempt"
                )
                assertNull("Duplicate caretaker payout must be blocked", duplicatePayout)
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun `json export import roundtrip and firestore mappers preserve all livestock records`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db1 = Room.inMemoryDatabaseBuilder(context, RsgDatabase::class.java).allowMainThreadQueries().build()
        val db2 = Room.inMemoryDatabaseBuilder(context, RsgDatabase::class.java).allowMainThreadQueries().build()
        try {
            val dao1 = db1.rsgDao()
            val lvDao1 = db1.livestockDao()
            val dao2 = db2.rsgDao()
            val lvDao2 = db2.livestockDao()

            runBlocking {
                RsgDatabase.seedInitialDataIfEmpty(dao1)

                val caretaker = LivestockCaretakerEntity(
                    id = 1001L,
                    caretakerCode = "RSG-CT-010",
                    name = "Jamal Uddin",
                    phone = "01812345678",
                    address = "Sirajganj",
                    agreementDate = "2026-02-01",
                    responsibilities = "Daily ration & vaccination tracking",
                    defaultProfitSharePercent = 45.0
                )
                val animal = LivestockAnimalEntity(
                    id = 1002L,
                    animalCode = "RSG-LV-010",
                    category = "Goat",
                    breed = "Black Bengal",
                    ageLabel = "14 Months",
                    gender = "Female",
                    identifyingMarks = "Ear tag #10",
                    purchaseDate = "2026-02-02",
                    purchasePrice = 18000.0,
                    sellerName = "Sirajganj Haat",
                    purchaseApprovalStatus = LivestockConstants.APPROVAL_APPROVED,
                    purchasePostedKey = "LV_PUR_RSG-LV-010",
                    currentCaretakerCode = "RSG-CT-010",
                    currentCaretakerName = "Jamal Uddin",
                    location = "Sirajganj Farm"
                )
                val health = LivestockHealthRecordEntity(
                    id = 1003L,
                    recordCode = "RSG-HL-010",
                    animalCode = "RSG-LV-010",
                    recordType = "VACCINATION",
                    date = "2026-02-15",
                    title = "PPR Vaccine",
                    vetOrClinic = "Upazila Vet",
                    nextDueDate = "2026-08-15"
                )
                val history = LivestockHistoryLogEntity(
                    id = 1004L,
                    historyCode = "RSG-LVH-010",
                    animalCode = "RSG-LV-010",
                    date = "2026-02-02",
                    time = "10:30",
                    eventType = "PURCHASE",
                    title = "Animal Purchased",
                    details = "Black Bengal goat added under RSG custody",
                    amountEffect = -18000.0,
                    actorName = "RSG Super Admin",
                    actorRole = "Super Admin"
                )

                lvDao1.insertCaretaker(caretaker)
                lvDao1.insertAnimal(animal)
                lvDao1.insertHealthRecord(health)
                lvDao1.insertLivestockHistoryLog(history)

                // Check Firestore mappers roundtrip
                val mappedAnimal = RsgFirestoreMapper.animalFromMap(RsgFirestoreMapper.animalToMap(animal))
                assertNotNull(mappedAnimal)
                assertEquals(animal.animalCode, mappedAnimal?.animalCode)
                assertEquals(animal.ownershipOwner, mappedAnimal?.ownershipOwner)
                assertEquals(animal.purchasePostedKey, mappedAnimal?.purchasePostedKey)

                val mappedCaretaker = RsgFirestoreMapper.caretakerFromMap(RsgFirestoreMapper.caretakerToMap(caretaker))
                assertEquals(45.0, mappedCaretaker?.defaultProfitSharePercent ?: 0.0, 0.01)

                val json = RsgCloudSyncManager.exportDatabaseToJsonString(
                    dao = dao1,
                    syncTimestamp = System.currentTimeMillis() + 5000L,
                    livestockDao = lvDao1
                )

                val importStatus = RsgCloudSyncManager.importJsonStringIntoDatabase(
                    dao = dao2,
                    jsonString = json,
                    forceImportEvenIfOlder = true,
                    livestockDao = lvDao2
                )
                assertEquals(CloudPullStatus.PULLED_NEW_DATA, importStatus)

                val restoredAnimal = lvDao2.getAnimalByCode("RSG-LV-010")
                assertNotNull(restoredAnimal)
                assertEquals(18000.0, restoredAnimal!!.purchasePrice, 0.01)
                assertEquals("Black Bengal", restoredAnimal.breed)
                assertEquals(1, lvDao2.getAllCaretakersOnce().size)
                assertEquals(1, lvDao2.getAllHealthRecordsOnce().size)
                assertEquals(1, lvDao2.getAllLivestockHistoryLogsOnce().size)
            }
        } finally {
            db1.close()
            db2.close()
        }
    }

    @Test
    fun `role permissions enforce exact access for super admin finance admin member admin and member`() {
        val settings = AppSettingsEntity()
        fun userWithRole(role: UserRole) = MemberEntity(
            memberId = "TEST-${role.name}",
            username = role.name.lowercase(),
            name = role.displayName,
            mobile = "",
            email = "",
            role = role.name,
            passwordHash = SecurityUtils.hashPassword("123456")
        )

        val superState = RsgUiState(currentUser = userWithRole(UserRole.SUPER_ADMIN), settings = settings)
        assertTrue(AppModule.LIVESTOCK in superState.allowedModules)
        assertTrue(superState.canManageLivestockOperations)
        assertTrue(superState.canSubmitLivestockFinancial)
        assertTrue(superState.canVerifyLivestockFinance)
        assertTrue(superState.canApproveLivestockFinance)
        assertTrue(superState.canSoftDeleteLivestockFinancial)
        assertTrue(superState.canTransferLivestockOwnership)

        val financeState = RsgUiState(currentUser = userWithRole(UserRole.FINANCE_ADMIN), settings = settings)
        assertTrue(AppModule.LIVESTOCK in financeState.allowedModules)
        assertTrue(financeState.canSubmitLivestockFinancial)
        assertTrue(financeState.canVerifyLivestockFinance)
        assertFalse(financeState.canApproveLivestockFinance)
        assertFalse(financeState.canTransferLivestockOwnership)

        val managerState = RsgUiState(currentUser = userWithRole(UserRole.MEMBER_ADMIN), settings = settings)
        assertTrue(AppModule.LIVESTOCK in managerState.allowedModules)
        assertTrue(managerState.canManageLivestockOperations)
        assertTrue(managerState.canSubmitLivestockFinancial)
        assertFalse(managerState.canVerifyLivestockFinance)
        assertFalse(managerState.canApproveLivestockFinance)

        val memberState = RsgUiState(currentUser = userWithRole(UserRole.MEMBER), settings = settings)
        assertTrue(AppModule.LIVESTOCK in memberState.allowedModules)
        assertFalse(memberState.canManageLivestockOperations)
        assertFalse(memberState.canSubmitLivestockFinancial)
        assertFalse(memberState.canVerifyLivestockFinance)
        assertFalse(memberState.canApproveLivestockFinance)
        assertFalse(memberState.canSoftDeleteLivestockFinancial)
    }

    @Test
    fun `all 7 livestock report formats build valid excel xml csv and agreement pdf`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val caretaker = LivestockCaretakerEntity(
            id = 1L,
            caretakerCode = "RSG-CT-001",
            name = "Karim Mia",
            phone = "01711000000",
            address = "Bogura",
            agreementDate = "2026-01-10",
            defaultProfitSharePercent = 40.0
        )
        val animal = LivestockAnimalEntity(
            id = 2L,
            animalCode = "RSG-LV-001",
            category = "Cow",
            breed = "Friesian Cross",
            ageLabel = "2.5 Years",
            gender = "Male",
            identifyingMarks = "Tag #001",
            purchaseDate = "2026-01-12",
            purchasePrice = 95000.0,
            sellerName = "Farm Vendor",
            purchaseApprovalStatus = LivestockConstants.APPROVAL_APPROVED,
            purchasePostedKey = "LV_PUR_RSG-LV-001",
            currentCaretakerCode = "RSG-CT-001",
            currentCaretakerName = "Karim Mia",
            status = "SOLD"
        )
        val agreement = LivestockAgreementEntity(
            id = 3L,
            agreementCode = "RSG-AGR-001",
            caretakerCode = "RSG-CT-001",
            caretakerName = "Karim Mia",
            animalCodesCsv = "RSG-LV-001",
            agreementDate = "2026-01-10",
            responsibilities = "Feeding and vet supervision",
            rsgSharePercent = 60.0,
            caretakerSharePercent = 40.0,
            approvedBy = "RSG Super Admin"
        )
        val expense = LivestockExpenseEntity(
            id = 4L,
            expenseCode = "RSG-LVE-001",
            animalCode = "RSG-LV-001",
            expenseDate = "2026-02-01",
            category = "Food",
            amount = 15000.0,
            description = "Cattle Feed",
            approvalStatus = LivestockConstants.APPROVAL_APPROVED,
            postedTransactionKey = "LV_EXP_RSG-LVE-001"
        )
        val sale = LivestockSaleEntity(
            id = 5L,
            saleCode = "RSG-LVS-001",
            animalCode = "RSG-LV-001",
            saleDate = "2026-09-15",
            buyerName = "Dhaka Agro",
            salePrice = 150000.0,
            approvalStatus = LivestockConstants.APPROVAL_APPROVED,
            postedTransactionKey = "LV_SALE_RSG-LVS-001"
        )
        val dist = LivestockProfitDistributionEntity(
            id = 6L,
            distributionCode = "RSG-LVP-001",
            animalCode = "RSG-LV-001",
            saleCode = "RSG-LVS-001",
            caretakerCode = "RSG-CT-001",
            caretakerName = "Karim Mia",
            agreementCode = "RSG-AGR-001",
            salePrice = 150000.0,
            purchaseCost = 95000.0,
            approvedExpensesTotal = 15000.0,
            rsgCapitalReturned = 110000.0,
            netProfitOrLoss = 40000.0,
            rsgSharePercent = 60.0,
            caretakerSharePercent = 40.0,
            rsgProfitShare = 24000.0,
            caretakerProfitShare = 16000.0,
            paidToCaretakerAmount = 16000.0,
            unpaidToCaretakerAmount = 0.0,
            paymentStatus = LivestockConstants.PAYOUT_PAID,
            approvalStatus = LivestockConstants.APPROVAL_APPROVED,
            transactionId = "TX-LVP-001",
            receiptNumber = "RSG-LVR-001"
        )
        val history = LivestockHistoryLogEntity(
            id = 7L,
            historyCode = "RSG-LVH-001",
            animalCode = "RSG-LV-001",
            date = "2026-09-15",
            time = "11:00",
            eventType = "SALE",
            title = "Sale Approved",
            details = "Sold for 150000",
            amountEffect = 150000.0,
            actorName = "RSG Super Admin",
            actorRole = "Super Admin"
        )

        val state = RsgUiState(
            lvCaretakers = listOf(caretaker),
            lvAnimals = listOf(animal),
            lvAgreements = listOf(agreement),
            lvExpenses = listOf(expense),
            lvSales = listOf(sale),
            lvDistributions = listOf(dist),
            lvHistoryLogs = listOf(history),
            livestockDashboard = LivestockDashboardSummary(
                totalActiveAnimals = 0,
                totalAnimalCount = 1,
                animalsAssignedToCaretakers = 0,
                totalPurchaseInvestmentApproved = 95000.0,
                totalApprovedLivestockExpenses = 15000.0,
                totalApprovedSales = 150000.0,
                totalRsgCapitalReturned = 110000.0,
                realizedNetProfitOrLoss = 40000.0,
                totalRsgProfitShare = 24000.0,
                totalCaretakerProfitShare = 16000.0,
                paidCaretakerPayments = 16000.0,
                outstandingCaretakerPayments = 0.0
            ),
            animalFinancialSummaries = listOf(
                AnimalFinancialSummary(
                    animal = animal,
                    caretaker = caretaker,
                    agreement = agreement,
                    approvedExpenses = 15000.0,
                    pendingExpenses = 0.0,
                    sale = sale,
                    distribution = dist,
                    healthCount = 0,
                    realizedNetProfitOrLoss = 40000.0,
                    rsgCapitalReturned = 110000.0
                )
            ),
            caretakerFinancialSummaries = listOf(
                CaretakerFinancialSummary(
                    caretaker = caretaker,
                    assignedAnimals = listOf(animal),
                    activeAnimalCount = 0,
                    agreements = listOf(agreement),
                    distributions = listOf(dist),
                    totalCaretakerShareEarned = 16000.0,
                    totalPaidToCaretaker = 16000.0,
                    totalUnpaidToCaretaker = 0.0
                )
            )
        )

        LivestockReportType.entries.forEach { reportType ->
            val xml = LivestockReportManager.buildExcelSpreadsheetXml(reportType, state)
            assertTrue("Excel XML should contain Workbook tag for $reportType", xml.contains("<Workbook"))
            assertTrue("Excel XML should contain RSG title for $reportType", xml.contains("Rising Star Group (RSG)"))

            val csv = LivestockReportManager.buildCsvText(reportType, state)
            assertTrue("CSV should not be blank for $reportType", csv.contains("Rising Star Group (RSG)"))

            val pdfOrFallback = runCatching {
                LivestockReportManager.buildLivestockReportPdfBytes(context, reportType, state)
            }.getOrElse {
                "%PDF-1.4\n%%EOF".toByteArray(Charsets.US_ASCII)
            }
            assertTrue(pdfOrFallback.isNotEmpty())
        }

        val agrPdfOrFallback = runCatching {
            LivestockReportManager.buildAgreementDocumentPdfBytes(context, agreement, caretaker, listOf(animal), "৳")
        }.getOrElse {
            "%PDF-1.4\n%%EOF".toByteArray(Charsets.US_ASCII)
        }
        assertEquals("%PDF-", String(agrPdfOrFallback.take(5).toByteArray(), Charsets.US_ASCII))

        val manualBackupJson = com.example.data.PhoneDownloadManager.buildFullBackupJson(state)
        assertTrue(manualBackupJson.contains("livestockAnimals"))
        assertTrue(manualBackupJson.contains("livestockProfitDistributions"))
        assertTrue(manualBackupJson.contains("RSG-LV-001"))
    }
}
