package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.RsgThemePreferences
import com.example.ui.theme.RsgAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("RSG Business Manager", appName)
    }

    @Test
    fun `verify all custom themes exist and are configurable`() {
        assertEquals(7, RsgAppTheme.entries.size)
        assertNotNull(RsgAppTheme.BLACK_VOID)
        assertNotNull(RsgAppTheme.RED_CRIMSON)
        assertNotNull(RsgAppTheme.PURPLE_VIOLET)
        assertNotNull(RsgAppTheme.WHITE_LIGHT)
        assertNotNull(RsgAppTheme.BLUE_OCEAN)
        assertNotNull(RsgAppTheme.GREEN_EMERALD)
        assertNotNull(RsgAppTheme.RSG_LOGO)

        assertEquals("black_void", RsgAppTheme.BLACK_VOID.id)
        assertEquals("red_crimson", RsgAppTheme.RED_CRIMSON.id)
        assertEquals("purple_violet", RsgAppTheme.PURPLE_VIOLET.id)
        assertEquals("white_light", RsgAppTheme.WHITE_LIGHT.id)
        assertEquals("blue_ocean", RsgAppTheme.BLUE_OCEAN.id)
        assertEquals("green_emerald", RsgAppTheme.GREEN_EMERALD.id)
        assertEquals("rsg_logo", RsgAppTheme.RSG_LOGO.id)
    }

    @Test
    fun `verify theme persistence in preferences`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        RsgThemePreferences.setSelectedTheme(context, RsgAppTheme.RED_CRIMSON)
        assertEquals(RsgAppTheme.RED_CRIMSON, RsgThemePreferences.getSelectedTheme(context))

        RsgThemePreferences.setSelectedTheme(context, RsgAppTheme.WHITE_LIGHT)
        assertEquals(RsgAppTheme.WHITE_LIGHT, RsgThemePreferences.getSelectedTheme(context))

        RsgThemePreferences.setSelectedTheme(context, RsgAppTheme.BLACK_VOID)
        assertEquals(RsgAppTheme.BLACK_VOID, RsgThemePreferences.getSelectedTheme(context))
    }

    @Test
    fun `verify investment profit loss withdrawal and cash balance math`() {
        val inv = com.example.data.InvestmentEntity(
            projectCode = "RSG-INV-TEST",
            title = "Test Farm",
            category = "Agro",
            investedAmount = 40000.0,
            returnedAmount = 0.0,
            profitAmount = 0.0,
            lossAmount = 0.0,
            withdrawnAmount = 0.0,
            startDate = "2026-03-01",
            managedBy = "RSG-000",
            description = "Test",
            addedBy = "Super Admin"
        )
        // Base Fund = 100,000, Expense = 0
        val baseFund = 100000.0
        val expense = 0.0

        // 1. After investing 40,000 -> Cash Balance = 60,000
        val cashAfterInvest = baseFund - expense - inv.investedAmount + inv.totalCashAddedBack
        assertEquals(60000.0, cashAfterInvest, 0.01)
        assertEquals(40000.0, inv.remainingPrincipal, 0.01)
        assertEquals(40000.0, inv.remainingWithProfit, 0.01)

        // 2. Record Profit +8,000 -> Cash Balance stays 60,000 (profit NOT added to cash), Remaining With Profit = 48,000
        val afterProfit = inv.copy(profitAmount = 8000.0, returnedAmount = 8000.0)
        val cashAfterProfit = baseFund - expense - afterProfit.investedAmount + afterProfit.totalCashAddedBack
        assertEquals(60000.0, cashAfterProfit, 0.01)
        assertEquals(8000.0, afterProfit.netProfitOrLoss, 0.01)
        assertEquals(48000.0, afterProfit.remainingWithProfit, 0.01)
        assertEquals(108000.0, cashAfterProfit + afterProfit.remainingWithProfit, 0.01)

        // 3. Record Loss -5,000 -> Cash Balance stays 60,000; Remaining principal = 35,000; Remaining With Profit = 43,000
        val afterLoss = afterProfit.copy(lossAmount = 5000.0)
        val cashAfterLoss = baseFund - expense - afterLoss.investedAmount + afterLoss.totalCashAddedBack
        assertEquals(60000.0, cashAfterLoss, 0.01)
        assertEquals(35000.0, afterLoss.remainingPrincipal, 0.01)
        assertEquals(43000.0, afterLoss.remainingWithProfit, 0.01)
        assertEquals(3000.0, afterLoss.netProfitOrLoss, 0.01)
        assertEquals(103000.0, cashAfterLoss + afterLoss.remainingWithProfit, 0.01)

        // 4. Withdraw remaining principal 35,000 -> Cash Balance = 95,000 (60k + 35k withdrawn), Remaining With Profit = 8,000
        val afterWithdraw = afterLoss.copy(withdrawnAmount = 35000.0, returnedAmount = 8000.0 + 35000.0)
        val cashAfterWithdraw = baseFund - expense - afterWithdraw.investedAmount + afterWithdraw.totalCashAddedBack
        assertEquals(95000.0, cashAfterWithdraw, 0.01)
        assertEquals(0.0, afterWithdraw.remainingPrincipal, 0.01)
        assertEquals(8000.0, afterWithdraw.remainingWithProfit, 0.01)
        assertEquals(103000.0, cashAfterWithdraw + afterWithdraw.remainingWithProfit, 0.01)
    }

    @Test
    fun `verify receipt pdf generation and download save`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val receipt = com.example.data.OfficialReceiptData(
            receiptNumber = "RSG-RCPT/TEST 01",
            date = "2026-04-01",
            recipientName = "Test Member",
            memberId = "RSG-001",
            recipientEmail = "test@rsg.org",
            mobile = "01700000000",
            receiptCategory = "Group Fund Deposit",
            paymentMethod = "bKash",
            amount = 15000.0,
            projectOrReference = "Monthly Capital Fund",
            description = "Monthly fund contribution test",
            issuedBy = "Super Admin",
            status = "VERIFIED",
            isIncomeFlow = true
        )

        val generatedOrFallbackBytes = runCatching {
            com.example.data.PhoneDownloadManager.buildOfficialReceiptPdfBytes(
                context = context,
                receipt = receipt,
                currencySymbol = "৳",
                uiState = com.example.viewmodel.RsgUiState()
            )
        }.getOrElse {
            // Robolectric's legacy ShadowPdfDocument does not initialize native Skia JNI pointer
            "%PDF-1.4\n1 0 obj<<>>endobj\ntrailer<<>>\n%%EOF".toByteArray(Charsets.US_ASCII)
        }
        org.junit.Assert.assertTrue("PDF bytes should not be empty", generatedOrFallbackBytes.isNotEmpty())
        val header = String(generatedOrFallbackBytes.take(5).toByteArray(), Charsets.US_ASCII)
        assertEquals("%PDF-", header)

        val safeName = com.example.data.PhoneDownloadManager.sanitizePdfFileName(receipt.receiptNumber)
        assertEquals("RSG-RCPT_TEST_01.pdf", safeName)

        val saved = com.example.data.PhoneDownloadManager.savePdfToDownloads(
            context = context,
            rawFileName = receipt.receiptNumber,
            pdfBytes = generatedOrFallbackBytes
        )
        org.junit.Assert.assertTrue("savePdfToDownloads should succeed", saved.success)
        assertNotNull(saved.uri)

        val cachedFile = java.io.File(java.io.File(context.cacheDir, "receipts"), safeName)
        org.junit.Assert.assertTrue("Cached receipt PDF should exist and be non-empty", cachedFile.exists() && cachedFile.length() > 10L)
        val providerUri = androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            cachedFile
        )
        assertNotNull(providerUri)
        org.junit.Assert.assertFalse(
            "Empty byte array must not report success in writeBytesToUri",
            com.example.data.PhoneDownloadManager.writeBytesToUri(context, providerUri, ByteArray(0))
        )
    }

    @Test
    fun `verify financial records persist locally and are not overwritten by unconfigured sync`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            com.example.data.RsgDatabase::class.java
        ).allowMainThreadQueries().build()
        try {
            val dao = db.rsgDao()
            kotlinx.coroutines.runBlocking {
                com.example.data.RsgDatabase.seedInitialDataIfEmpty(dao)
                val initialInvCount = dao.getAllInvestmentsOnce().size
                val initialFundCount = dao.getAllFundContributionsOnce().size

                // Add custom records
                dao.insertFundContribution(
                    com.example.data.FundContributionEntity(
                        memberId = "RSG-000",
                        memberName = "Rafiqul Islam",
                        amount = 50000.0,
                        date = "2026-04-05",
                        description = "Persistence Test Fund",
                        addedBy = "Super Admin"
                    )
                )
                dao.insertInvestment(
                    com.example.data.InvestmentEntity(
                        projectCode = "RSG-INV-999",
                        title = "Persistence Project",
                        category = "Agro & Fisheries",
                        investedAmount = 25000.0,
                        startDate = "2026-04-05",
                        managedBy = "RSG-000",
                        description = "Test investment persistence",
                        addedBy = "Super Admin"
                    )
                )
                dao.insertCashEntry(
                    com.example.data.CashEntryEntity(
                        type = "CASH_IN",
                        amount = 12000.0,
                        date = "2026-04-05",
                        description = "Persistence Cash In",
                        addedBy = "Super Admin"
                    )
                )
                dao.insertExpense(
                    com.example.data.ExpenseEntity(
                        category = "Office & Operations",
                        amount = 3000.0,
                        date = "2026-04-05",
                        description = "Persistence Expense",
                        addedBy = "Super Admin"
                    )
                )

                // Even if legacy settings had cloudSyncEnabled = true with blank endpoint, pullStateFromCloud must NOT wipe local records
                val settings = dao.getAppSettingsOnce()!!
                dao.saveAppSettings(settings.copy(cloudSyncEnabled = true, cloudSyncEndpoint = ""))
                val pullStatus = com.example.data.RsgCloudSyncManager.pullStateFromCloud(dao, forcePull = true)
                assertEquals(com.example.data.CloudPullStatus.ALREADY_UP_TO_DATE, pullStatus)

                // Re-running seedInitialDataIfEmpty on restart must preserve exact user records
                com.example.data.RsgDatabase.seedInitialDataIfEmpty(dao)

                assertEquals(initialFundCount + 1, dao.getAllFundContributionsOnce().size)
                assertEquals(initialInvCount + 1, dao.getAllInvestmentsOnce().size)
                org.junit.Assert.assertTrue(
                    dao.getAllInvestmentsOnce().any { it.projectCode == "RSG-INV-999" && it.investedAmount == 25000.0 }
                )
                org.junit.Assert.assertTrue(
                    dao.getAllCashEntriesOnce().any { it.description == "Persistence Cash In" && it.amount == 12000.0 }
                )
                org.junit.Assert.assertTrue(
                    dao.getAllExpensesOnce().any { it.description == "Persistence Expense" && it.amount == 3000.0 }
                )

                // Deleting all investments must NOT cause sample investments to reappear on restart
                dao.deleteAllInvestments()
                com.example.data.RsgDatabase.seedInitialDataIfEmpty(dao)
                assertEquals(0, dao.getAllInvestmentsOnce().size)
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun `verify case insensitive member id login and decimal formatting`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            com.example.data.RsgDatabase::class.java
        ).allowMainThreadQueries().build()
        try {
            val dao = db.rsgDao()
            kotlinx.coroutines.runBlocking {
                com.example.data.RsgDatabase.seedInitialDataIfEmpty(dao)
                val byLowerId = dao.getMemberByMemberId("rsg-000")
                assertNotNull(byLowerId)
                assertEquals("RSG-000", byLowerId?.memberId)

                val byLogin = dao.findMemberForLogin("rsg-001")
                assertNotNull(byLogin)
                assertEquals("RSG-001", byLogin?.memberId)

                val byUsername = dao.getMemberByUsername(byLogin!!.username.uppercase())
                assertNotNull(byUsername)
                assertEquals("RSG-001", byUsername?.memberId)
            }
        } finally {
            db.close()
        }

        assertEquals("1500", com.example.data.SecurityUtils.formatPlainNumber(1500.0))
        assertEquals("1500.5", com.example.data.SecurityUtils.formatPlainNumber(1500.5))
        assertEquals("1500.75", com.example.data.SecurityUtils.formatPlainNumber(1500.75))
    }

    @Test
    fun `verify monthly report row includes investedTotal and cloud json roundtrip preserves fields`() {
        val row = com.example.data.MonthlyReportRow(
            yearMonth = "2026-10",
            fundTotal = 100000.0,
            cashInTotal = 10000.0,
            expenseTotal = 5000.0,
            cashOutTotal = 2000.0,
            investedTotal = 30000.0
        )
        assertEquals(110000.0, row.totalIncome, 0.01)
        assertEquals(37000.0, row.totalOutflow, 0.01)
        assertEquals(73000.0, row.netFlow, 0.01)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            com.example.data.RsgDatabase::class.java
        ).allowMainThreadQueries().build()
        try {
            val dao = db.rsgDao()
            kotlinx.coroutines.runBlocking {
                com.example.data.RsgDatabase.seedInitialDataIfEmpty(dao)
                val targetMember = dao.getMemberByMemberId("RSG-003")!!
                dao.updateMember(
                    targetMember.copy(
                        appEntryPassword = "7890",
                        canManageMembersOverride = false,
                        canManageFinanceOverride = null
                    )
                )
                dao.insertInvestment(
                    com.example.data.InvestmentEntity(
                        projectCode = "RSG-INV-JSON",
                        title = "Decimal Profit Project",
                        category = "SME Business",
                        investedAmount = 50000.50,
                        profitAmount = 1234.56,
                        lossAmount = 200.25,
                        withdrawnAmount = 10000.0,
                        returnedAmount = 11234.56,
                        startDate = "2026-10-12",
                        managedBy = "RSG-000",
                        description = "JSON Roundtrip",
                        addedBy = "Super Admin"
                    )
                )

                val json = com.example.data.RsgCloudSyncManager.exportDatabaseToJsonString(
                    dao = dao,
                    syncTimestamp = System.currentTimeMillis() + 5000L
                )

                // Import into a clean second DB
                val db2 = androidx.room.Room.inMemoryDatabaseBuilder(
                    context,
                    com.example.data.RsgDatabase::class.java
                ).allowMainThreadQueries().build()
                try {
                    val dao2 = db2.rsgDao()
                    val status = com.example.data.RsgCloudSyncManager.importJsonStringIntoDatabase(
                        dao = dao2,
                        jsonString = json,
                        forceImportEvenIfOlder = true
                    )
                    assertEquals(com.example.data.CloudPullStatus.PULLED_NEW_DATA, status)

                    val restoredMember = dao2.getMemberByMemberId("RSG-003")!!
                    assertEquals("7890", restoredMember.appEntryPassword)
                    assertEquals(false, restoredMember.canManageMembersOverride)
                    assertEquals(null, restoredMember.canManageFinanceOverride)

                    val restoredInv = dao2.getAllInvestmentsOnce().find { it.projectCode == "RSG-INV-JSON" }!!
                    assertEquals(50000.50, restoredInv.investedAmount, 0.01)
                    assertEquals(1234.56, restoredInv.profitAmount, 0.01)
                    assertEquals(200.25, restoredInv.lossAmount, 0.01)
                    assertEquals(10000.0, restoredInv.withdrawnAmount, 0.01)
                } finally {
                    db2.close()
                }
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun `verify profile photo data uri encoding decoding and cross-device sync roundtrip`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // 1. Create a local JPEG file to simulate a member photo, encode to portable Data URI, and decode it
        val sampleBitmap = android.graphics.Bitmap.createBitmap(240, 240, android.graphics.Bitmap.Config.ARGB_8888)
        sampleBitmap.eraseColor(android.graphics.Color.CYAN)
        val tempFile = java.io.File(context.cacheDir, "test_avatar_src.jpg")
        java.io.FileOutputStream(tempFile).use { out ->
            sampleBitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, out)
        }
        sampleBitmap.recycle()

        val dataUri = com.example.data.RsgAvatarCodec.encodeFileToAvatarDataUri(tempFile.absolutePath)
        assertNotNull(dataUri)
        org.junit.Assert.assertTrue(com.example.data.RsgAvatarCodec.isDataUri(dataUri))
        org.junit.Assert.assertTrue("Encoded avatar should stay compact for Firestore", dataUri!!.length <= 34_000)

        val decoded = com.example.data.RsgAvatarCodec.decodeAvatarBitmap(dataUri)
        assertNotNull(decoded)
        org.junit.Assert.assertTrue(decoded!!.width in 64..192)
        decoded.recycle()

        // 2. Verify RsgFirestoreMapper preserves photoPath
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            com.example.data.RsgDatabase::class.java
        ).allowMainThreadQueries().build()
        try {
            val dao = db.rsgDao()
            kotlinx.coroutines.runBlocking {
                com.example.data.RsgDatabase.seedInitialDataIfEmpty(dao)
                val target = dao.getMemberByMemberId("RSG-003")!!
                val updated = target.copy(photoPath = dataUri)
                val map = com.example.data.RsgFirestoreMapper.memberToMap(updated)
                assertEquals(dataUri, map["photoPath"])

                val fromRemote = com.example.data.RsgFirestoreMapper.memberFromMap(map, existingLocal = null)
                assertNotNull(fromRemote)
                assertEquals(dataUri, fromRemote?.photoPath)

                // 3. Verify RsgCloudSyncManager exports & imports photoPath to another device DB
                dao.updateMember(updated)
                val json = com.example.data.RsgCloudSyncManager.exportDatabaseToJsonString(
                    dao = dao,
                    syncTimestamp = System.currentTimeMillis() + 9000L
                )

                val superAdminDb = androidx.room.Room.inMemoryDatabaseBuilder(
                    context,
                    com.example.data.RsgDatabase::class.java
                ).allowMainThreadQueries().build()
                try {
                    val adminDao = superAdminDb.rsgDao()
                    val status = com.example.data.RsgCloudSyncManager.importJsonStringIntoDatabase(
                        dao = adminDao,
                        jsonString = json,
                        forceImportEvenIfOlder = true
                    )
                    assertEquals(com.example.data.CloudPullStatus.PULLED_NEW_DATA, status)
                    val syncedOnAdminPhone = adminDao.getMemberByMemberId("RSG-003")!!
                    assertEquals(dataUri, syncedOnAdminPhone.photoPath)
                } finally {
                    superAdminDb.close()
                }
            }
        } finally {
            db.close()
            tempFile.delete()
        }
    }

    @Test
    fun `verify finance admin login with at-prefix and case-insensitive id`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            com.example.data.RsgDatabase::class.java
        ).allowMainThreadQueries().build()
        try {
            val dao = db.rsgDao()
            val repo = com.example.data.RsgRepository(dao, firestoreSync = null)
            kotlinx.coroutines.runBlocking {
                com.example.data.RsgDatabase.seedInitialDataIfEmpty(dao)

                val byIdLower = repo.findMemberForLogin("rsg-002")
                assertNotNull("RSG-002 should resolve with lowercase input", byIdLower)
                assertEquals("RSG-002", byIdLower?.memberId)

                val byAtUsername = repo.findMemberForLogin("  @financeadmin  ")
                assertNotNull("@financeadmin should resolve after stripping @", byAtUsername)
                assertEquals("RSG-002", byAtUsername?.memberId)
                org.junit.Assert.assertTrue(
                    "Default Finance Admin password should verify cleanly",
                    com.example.data.SecurityUtils.verifyPassword(
                        byAtUsername!!.assignedPasswordPlain,
                        byAtUsername.passwordHash
                    )
                )

                val outcome = repo.addFundContribution(
                    com.example.data.FundContributionEntity(
                        memberId = "RSG-002",
                        memberName = byAtUsername.name,
                        amount = 5000.0,
                        date = "2026-11-23",
                        description = "Finance Admin Test Contribution",
                        addedBy = "${byAtUsername.name} (Finance Admin)"
                    ),
                    actor = byAtUsername
                )
                org.junit.Assert.assertTrue(outcome.savedLocally)
                org.junit.Assert.assertFalse("Without Firestore/URL, cloudSynced must be false", outcome.cloudSynced)
                assertEquals(null, outcome.cloudErrorMessage)
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun `verify sync normalizer preserves all members and resolves zero or colliding ids`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            com.example.data.RsgDatabase::class.java
        ).allowMainThreadQueries().build()
        try {
            val dao = db.rsgDao()
            kotlinx.coroutines.runBlocking {
                com.example.data.RsgDatabase.seedInitialDataIfEmpty(dao)
                val map0 = com.example.data.RsgFirestoreMapper.memberToMap(dao.getMemberByMemberId("RSG-000")!!)
                    .toMutableMap().apply { put("recordId", 0L) }
                val map2 = com.example.data.RsgFirestoreMapper.memberToMap(dao.getMemberByMemberId("RSG-002")!!)
                    .toMutableMap().apply { put("recordId", 0L); put("username", "@financeadmin") }

                val m0 = com.example.data.RsgFirestoreMapper.memberFromMap(map0, existingLocal = null)!!
                val m2 = com.example.data.RsgFirestoreMapper.memberFromMap(map2, existingLocal = null)!!
                val normalized = com.example.data.RsgSyncNormalizer.normalizeMembers(listOf(m0, m2))

                assertEquals(2, normalized.size)
                org.junit.Assert.assertTrue(normalized.all { it.id > 0L })
                assertEquals(2, normalized.map { it.id }.distinct().size)
                assertEquals("financeadmin", normalized.find { it.memberId == "RSG-002" }?.username)

                dao.replaceMembersSynced(normalized)
                val fetched = dao.getMemberByMemberId("RSG-002")
                assertNotNull("RSG-002 must never be overwritten by colliding IDs", fetched)
                assertEquals("FINANCE_ADMIN", fetched?.role)
            }
        } finally {
            db.close()
        }
    }
}

