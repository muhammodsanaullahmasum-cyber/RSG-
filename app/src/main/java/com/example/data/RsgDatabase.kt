package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        MemberEntity::class,
        FundContributionEntity::class,
        InvestmentEntity::class,
        CashEntryEntity::class,
        ExpenseEntity::class,
        NoticeEntity::class,
        GroupDocumentEntity::class,
        AuditLogEntity::class,
        AppSettingsEntity::class,
        LivestockCaretakerEntity::class,
        LivestockAnimalEntity::class,
        LivestockAgreementEntity::class,
        LivestockHealthRecordEntity::class,
        LivestockExpenseEntity::class,
        LivestockSaleEntity::class,
        LivestockProfitDistributionEntity::class,
        LivestockHistoryLogEntity::class,
        ProfitDistributionRunEntity::class,
        ShareholderStatementEntity::class,
        ProfitPaymentEntity::class,
        GroupLedgerEntity::class,
        WelfareLedgerEntity::class,
        ProfitPeriodEntity::class,
        ProfitLedgerEntryEntity::class,
        DistributionApprovalEntity::class,
        ConversationEntity::class,
        ConversationParticipantEntity::class,
        MessageEntity::class,
        CallRecordEntity::class,
        MeetingRecordEntity::class,
        MeetingParticipantEntity::class,
        MeetingAttendanceEntity::class,
        NotificationRecordEntity::class,
        MemberPresenceEntity::class
    ],
    version = 13,
    exportSchema = false
)
abstract class RsgDatabase : RoomDatabase() {
    abstract fun rsgDao(): RsgDao
    abstract fun livestockDao(): LivestockDao
    abstract fun profitDistributionDao(): ProfitDistributionDao
    abstract fun communicationDao(): CommunicationDao

    companion object {
        @Volatile
        private var INSTANCE: RsgDatabase? = null

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE members ADD COLUMN appEntryPassword TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE investments ADD COLUMN profitAmount REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE investments ADD COLUMN lossAmount REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE investments ADD COLUMN withdrawnAmount REAL NOT NULL DEFAULT 0.0")
                db.execSQL("UPDATE investments SET profitAmount = returnedAmount WHERE returnedAmount > 0.0")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `lv_caretakers` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `caretakerCode` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `phone` TEXT NOT NULL,
                        `address` TEXT NOT NULL,
                        `agreementDate` TEXT NOT NULL,
                        `responsibilities` TEXT NOT NULL,
                        `defaultProfitSharePercent` REAL NOT NULL,
                        `status` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdBy` TEXT NOT NULL,
                        `isDeleted` INTEGER NOT NULL,
                        `deletedAt` INTEGER NOT NULL,
                        `deletedBy` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `lv_animals` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `animalCode` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `photoDataUri` TEXT,
                        `breed` TEXT NOT NULL,
                        `ageLabel` TEXT NOT NULL,
                        `gender` TEXT NOT NULL,
                        `identifyingMarks` TEXT NOT NULL,
                        `purchaseDate` TEXT NOT NULL,
                        `purchasePrice` REAL NOT NULL,
                        `sellerName` TEXT NOT NULL,
                        `sellerPhone` TEXT NOT NULL,
                        `sellerAddress` TEXT NOT NULL,
                        `purchaseApprovalStatus` TEXT NOT NULL,
                        `purchaseVerifiedBy` TEXT NOT NULL,
                        `purchaseApprovedBy` TEXT NOT NULL,
                        `purchasePostedKey` TEXT NOT NULL,
                        `currentCaretakerCode` TEXT NOT NULL,
                        `currentCaretakerName` TEXT NOT NULL,
                        `location` TEXT NOT NULL,
                        `ownershipOwner` TEXT NOT NULL,
                        `ownershipTransferRequestedTo` TEXT NOT NULL,
                        `ownershipTransferReason` TEXT NOT NULL,
                        `ownershipTransferApprovedBy` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdBy` TEXT NOT NULL,
                        `isDeleted` INTEGER NOT NULL,
                        `deletedAt` INTEGER NOT NULL,
                        `deletedBy` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `lv_agreements` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `agreementCode` TEXT NOT NULL,
                        `caretakerCode` TEXT NOT NULL,
                        `caretakerName` TEXT NOT NULL,
                        `animalCodesCsv` TEXT NOT NULL,
                        `agreementDate` TEXT NOT NULL,
                        `endDate` TEXT NOT NULL,
                        `responsibilities` TEXT NOT NULL,
                        `rsgSharePercent` REAL NOT NULL,
                        `caretakerSharePercent` REAL NOT NULL,
                        `ownershipClause` TEXT NOT NULL,
                        `documentTitle` TEXT NOT NULL,
                        `fileName` TEXT NOT NULL,
                        `localPdfPath` TEXT NOT NULL,
                        `pdfBase64` TEXT NOT NULL,
                        `approvalStatus` TEXT NOT NULL,
                        `approvedBy` TEXT NOT NULL,
                        `createdBy` TEXT NOT NULL,
                        `isDeleted` INTEGER NOT NULL,
                        `deletedAt` INTEGER NOT NULL,
                        `deletedBy` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `lv_health_records` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `recordCode` TEXT NOT NULL,
                        `animalCode` TEXT NOT NULL,
                        `recordType` TEXT NOT NULL,
                        `date` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `vetOrClinic` TEXT NOT NULL,
                        `costHint` REAL NOT NULL,
                        `nextDueDate` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `recordedBy` TEXT NOT NULL,
                        `isDeleted` INTEGER NOT NULL,
                        `deletedAt` INTEGER NOT NULL,
                        `deletedBy` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `lv_expenses` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `expenseCode` TEXT NOT NULL,
                        `animalCode` TEXT NOT NULL,
                        `expenseDate` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `description` TEXT NOT NULL,
                        `receiptPhotoDataUri` TEXT,
                        `createdBy` TEXT NOT NULL,
                        `approvalStatus` TEXT NOT NULL,
                        `verifiedBy` TEXT NOT NULL,
                        `approvedBy` TEXT NOT NULL,
                        `postedTransactionKey` TEXT NOT NULL,
                        `isDeleted` INTEGER NOT NULL,
                        `deletedAt` INTEGER NOT NULL,
                        `deletedBy` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `lv_sales` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `saleCode` TEXT NOT NULL,
                        `animalCode` TEXT NOT NULL,
                        `saleDate` TEXT NOT NULL,
                        `buyerName` TEXT NOT NULL,
                        `buyerPhone` TEXT NOT NULL,
                        `buyerAddress` TEXT NOT NULL,
                        `salePrice` REAL NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdBy` TEXT NOT NULL,
                        `approvalStatus` TEXT NOT NULL,
                        `verifiedBy` TEXT NOT NULL,
                        `approvedBy` TEXT NOT NULL,
                        `postedTransactionKey` TEXT NOT NULL,
                        `isDeleted` INTEGER NOT NULL,
                        `deletedAt` INTEGER NOT NULL,
                        `deletedBy` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `lv_profit_distributions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `distributionCode` TEXT NOT NULL,
                        `animalCode` TEXT NOT NULL,
                        `saleCode` TEXT NOT NULL,
                        `caretakerCode` TEXT NOT NULL,
                        `caretakerName` TEXT NOT NULL,
                        `agreementCode` TEXT NOT NULL,
                        `salePrice` REAL NOT NULL,
                        `purchaseCost` REAL NOT NULL,
                        `approvedExpensesTotal` REAL NOT NULL,
                        `rsgCapitalReturned` REAL NOT NULL,
                        `netProfitOrLoss` REAL NOT NULL,
                        `rsgSharePercent` REAL NOT NULL,
                        `caretakerSharePercent` REAL NOT NULL,
                        `rsgProfitShare` REAL NOT NULL,
                        `caretakerProfitShare` REAL NOT NULL,
                        `paidToCaretakerAmount` REAL NOT NULL,
                        `unpaidToCaretakerAmount` REAL NOT NULL,
                        `paymentStatus` TEXT NOT NULL,
                        `approvalStatus` TEXT NOT NULL,
                        `approvedBy` TEXT NOT NULL,
                        `paidDate` TEXT NOT NULL,
                        `transactionId` TEXT NOT NULL,
                        `receiptNumber` TEXT NOT NULL,
                        `paidBy` TEXT NOT NULL,
                        `paymentMethod` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `postedTransactionKey` TEXT NOT NULL,
                        `isDeleted` INTEGER NOT NULL,
                        `deletedAt` INTEGER NOT NULL,
                        `deletedBy` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `lv_history_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `historyCode` TEXT NOT NULL,
                        `animalCode` TEXT NOT NULL,
                        `date` TEXT NOT NULL,
                        `time` TEXT NOT NULL,
                        `eventType` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `details` TEXT NOT NULL,
                        `amountEffect` REAL NOT NULL,
                        `actorName` TEXT NOT NULL,
                        `actorRole` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    UPDATE app_settings SET 
                        memberAdminModulesCsv = memberAdminModulesCsv || ',LIVESTOCK',
                        financeAdminModulesCsv = financeAdminModulesCsv || ',LIVESTOCK',
                        memberModulesCsv = memberModulesCsv || ',LIVESTOCK'
                    WHERE id = 1
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pd_runs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `runCode` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `netDistributableProfit` REAL NOT NULL,
                        `groupAllocation` REAL NOT NULL,
                        `shareholderAllocation` REAL NOT NULL,
                        `welfareAllocation` REAL NOT NULL,
                        `approvalStatus` TEXT NOT NULL,
                        `approvedBy` TEXT NOT NULL,
                        `date` TEXT NOT NULL,
                        `createdBy` TEXT NOT NULL,
                        `isDeleted` INTEGER NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pd_shareholder_statements` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `runCode` TEXT NOT NULL,
                        `memberId` TEXT NOT NULL,
                        `memberName` TEXT NOT NULL,
                        `eligibleInvestment` REAL NOT NULL,
                        `investmentPercentage` REAL NOT NULL,
                        `profitEntitlement` REAL NOT NULL,
                        `totalPaid` REAL NOT NULL,
                        `remainingPayable` REAL NOT NULL,
                        `paymentStatus` TEXT NOT NULL,
                        `lastPaymentDate` TEXT NOT NULL,
                        `isDeleted` INTEGER NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pd_payments` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `paymentCode` TEXT NOT NULL,
                        `runCode` TEXT NOT NULL,
                        `memberId` TEXT NOT NULL,
                        `memberName` TEXT NOT NULL,
                        `amountPaid` REAL NOT NULL,
                        `paymentMethod` TEXT NOT NULL,
                        `receiptNumber` TEXT NOT NULL,
                        `transactionId` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `date` TEXT NOT NULL,
                        `addedBy` TEXT NOT NULL,
                        `approvalStatus` TEXT NOT NULL,
                        `approvedBy` TEXT NOT NULL,
                        `isDeleted` INTEGER NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pd_group_ledger` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `txCode` TEXT NOT NULL,
                        `runCode` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `date` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `addedBy` TEXT NOT NULL,
                        `isDeleted` INTEGER NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pd_welfare_ledger` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `txCode` TEXT NOT NULL,
                        `runCode` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `date` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `addedBy` TEXT NOT NULL,
                        `isDeleted` INTEGER NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE pd_runs ADD COLUMN eligibleInvestmentBasis TEXT NOT NULL DEFAULT 'VERIFIED_DEPOSITED'")
                db.execSQL("ALTER TABLE pd_group_ledger ADD COLUMN approvalStatus TEXT NOT NULL DEFAULT 'APPROVED'")
                db.execSQL("ALTER TABLE pd_group_ledger ADD COLUMN approvedBy TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE pd_group_ledger ADD COLUMN isAdjustment INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE pd_group_ledger ADD COLUMN adjustmentReason TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE pd_welfare_ledger ADD COLUMN approvalStatus TEXT NOT NULL DEFAULT 'APPROVED'")
                db.execSQL("ALTER TABLE pd_welfare_ledger ADD COLUMN approvedBy TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE pd_welfare_ledger ADD COLUMN isAdjustment INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE pd_welfare_ledger ADD COLUMN adjustmentReason TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE pd_runs ADD COLUMN periodCode TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE pd_runs ADD COLUMN profitSource TEXT NOT NULL DEFAULT 'CONSOLIDATED'")
                db.execSQL("ALTER TABLE pd_runs ADD COLUMN workflowStage TEXT NOT NULL DEFAULT 'APPROVED'")
                db.execSQL("ALTER TABLE pd_runs ADD COLUMN verifiedBy TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE pd_runs ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'SYNCED'")

                db.execSQL("ALTER TABLE pd_shareholder_statements ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'SYNCED'")
                db.execSQL("ALTER TABLE pd_payments ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'SYNCED'")

                db.execSQL("ALTER TABLE pd_group_ledger ADD COLUMN category TEXT NOT NULL DEFAULT 'ALLOCATION'")
                db.execSQL("ALTER TABLE pd_group_ledger ADD COLUMN recipientOrTarget TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE pd_group_ledger ADD COLUMN documentRef TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE pd_group_ledger ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'SYNCED'")

                db.execSQL("ALTER TABLE pd_welfare_ledger ADD COLUMN category TEXT NOT NULL DEFAULT 'ALLOCATION'")
                db.execSQL("ALTER TABLE pd_welfare_ledger ADD COLUMN recipientName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE pd_welfare_ledger ADD COLUMN documentRef TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE pd_welfare_ledger ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'SYNCED'")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pd_periods` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `periodCode` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `startDate` TEXT NOT NULL,
                        `endDate` TEXT NOT NULL,
                        `profitSource` TEXT NOT NULL,
                        `verifiedNetProfit` REAL NOT NULL,
                        `status` TEXT NOT NULL,
                        `verifiedBy` TEXT NOT NULL,
                        `createdBy` TEXT NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        `isDeleted` INTEGER NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pd_ledger` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `txId` TEXT NOT NULL,
                        `runCode` TEXT NOT NULL,
                        `periodCode` TEXT NOT NULL,
                        `memberId` TEXT NOT NULL,
                        `transactionType` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `date` TEXT NOT NULL,
                        `dateTime` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `userName` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `approvalStatus` TEXT NOT NULL,
                        `auditHistory` TEXT NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        `isDeleted` INTEGER NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pd_approvals` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `approvalCode` TEXT NOT NULL,
                        `runCode` TEXT NOT NULL,
                        `targetType` TEXT NOT NULL,
                        `targetCode` TEXT NOT NULL,
                        `stage` TEXT NOT NULL,
                        `decision` TEXT NOT NULL,
                        `actorMemberId` TEXT NOT NULL,
                        `actorName` TEXT NOT NULL,
                        `actorRole` TEXT NOT NULL,
                        `remarks` TEXT NOT NULL,
                        `dateTime` TEXT NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `rsg_conversations` (
                        `conversationId` TEXT NOT NULL PRIMARY KEY,
                        `title` TEXT NOT NULL,
                        `isGroup` INTEGER NOT NULL,
                        `adminMemberId` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `lastMessageText` TEXT NOT NULL,
                        `lastMessageTime` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        `isDeleted` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `rsg_conversation_participants` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `conversationId` TEXT NOT NULL,
                        `memberId` TEXT NOT NULL,
                        `memberName` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `joinedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `rsg_messages` (
                        `messageId` TEXT NOT NULL PRIMARY KEY,
                        `conversationId` TEXT NOT NULL,
                        `senderId` TEXT NOT NULL,
                        `senderName` TEXT NOT NULL,
                        `text` TEXT NOT NULL,
                        `attachmentType` TEXT NOT NULL,
                        `attachmentUri` TEXT NOT NULL,
                        `replyToMessageId` TEXT NOT NULL,
                        `isEdited` INTEGER NOT NULL,
                        `isDeleted` INTEGER NOT NULL,
                        `deliveryStatus` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `rsg_calls` (
                        `callId` TEXT NOT NULL PRIMARY KEY,
                        `callerId` TEXT NOT NULL,
                        `callerName` TEXT NOT NULL,
                        `receiverId` TEXT NOT NULL,
                        `receiverName` TEXT NOT NULL,
                        `callType` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `durationSeconds` INTEGER NOT NULL,
                        `startTime` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `rsg_meetings` (
                        `meetingId` TEXT NOT NULL PRIMARY KEY,
                        `title` TEXT NOT NULL,
                        `agenda` TEXT NOT NULL,
                        `organizerId` TEXT NOT NULL,
                        `organizerName` TEXT NOT NULL,
                        `password` TEXT NOT NULL,
                        `scheduledStartTime` INTEGER NOT NULL,
                        `durationMinutes` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `rsg_meeting_participants` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `meetingId` TEXT NOT NULL,
                        `memberId` TEXT NOT NULL,
                        `memberName` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `isAudioMuted` INTEGER NOT NULL,
                        `isVideoEnabled` INTEGER NOT NULL,
                        `joinedTime` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `rsg_meeting_attendance` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `meetingId` TEXT NOT NULL,
                        `memberId` TEXT NOT NULL,
                        `memberName` TEXT NOT NULL,
                        `attendedDurationSeconds` INTEGER NOT NULL,
                        `joinedAt` INTEGER NOT NULL,
                        `leftAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `rsg_notifications` (
                        `notificationId` TEXT NOT NULL PRIMARY KEY,
                        `recipientMemberId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `message` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `referenceId` TEXT NOT NULL,
                        `isRead` INTEGER NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `rsg_presence` (
                        `memberId` TEXT NOT NULL PRIMARY KEY,
                        `firebaseUid` TEXT NOT NULL,
                        `memberName` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `isOnline` INTEGER NOT NULL,
                        `lastSeenMillis` INTEGER NOT NULL,
                        `typingInConversationId` TEXT NOT NULL,
                        `activeCallId` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("ALTER TABLE rsg_conversations ADD COLUMN participantIdsCsv TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE rsg_conversations ADD COLUMN participantUidsCsv TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE rsg_messages ADD COLUMN senderUid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE rsg_messages ADD COLUMN attachmentName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE rsg_messages ADD COLUMN replyToText TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE rsg_messages ADD COLUMN forwardedFrom TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE rsg_messages ADD COLUMN deliveredToCsv TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE rsg_messages ADD COLUMN seenByCsv TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE rsg_messages ADD COLUMN localFilePath TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE rsg_calls ADD COLUMN callerUid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE rsg_calls ADD COLUMN receiverUid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE rsg_calls ADD COLUMN endTime INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE rsg_calls ADD COLUMN direction TEXT NOT NULL DEFAULT 'OUTGOING'")

                db.execSQL("ALTER TABLE rsg_meetings ADD COLUMN organizerUid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE rsg_meetings ADD COLUMN isInstant INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE rsg_meetings ADD COLUMN coHostMemberIdsCsv TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE rsg_meeting_participants ADD COLUMN uid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE rsg_meeting_participants ADD COLUMN mutedByHost INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE rsg_meeting_participants ADD COLUMN cameraDisabledByHost INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE rsg_meeting_participants ADD COLUMN isActiveInRoom INTEGER NOT NULL DEFAULT 1")

                db.execSQL(
                    """
                    UPDATE app_settings SET
                        memberAdminModulesCsv = CASE WHEN memberAdminModulesCsv LIKE '%COMMUNICATION%' THEN memberAdminModulesCsv ELSE memberAdminModulesCsv || ',COMMUNICATION' END,
                        financeAdminModulesCsv = CASE WHEN financeAdminModulesCsv LIKE '%COMMUNICATION%' THEN financeAdminModulesCsv ELSE financeAdminModulesCsv || ',COMMUNICATION' END,
                        memberModulesCsv = CASE WHEN memberModulesCsv LIKE '%COMMUNICATION%' THEN memberModulesCsv ELSE memberModulesCsv || ',COMMUNICATION' END
                    WHERE id = 1
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): RsgDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    RsgDatabase::class.java,
                    "rsg_business_manager.db"
                )
                    .addMigrations(
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10,
                        MIGRATION_10_11,
                        MIGRATION_11_12,
                        MIGRATION_12_13
                    )
                    .build()
                INSTANCE = instance
                instance
            }
        }

        suspend fun seedInitialDataIfEmpty(dao: RsgDao) {
            if (dao.getAppSettingsOnce() == null) {
                dao.saveAppSettings(
                    AppSettingsEntity(
                        id = 1,
                        currentLoggedInMemberId = null,
                        noticeMarqueeEnabled = true,
                        currencySymbol = "৳",
                        loginProtectionEnabled = true,
                        maxLoginAttempts = 5,
                        sessionLockEnabled = true,
                        highGlowMode = true
                    )
                )
            }

            if (dao.getMemberCount() == 0) {
                dao.insertAllMembers(
                    listOf(
                        MemberEntity(
                            memberId = "RSG-000",
                            username = "superadmin",
                            name = "RSG Super Admin",
                            mobile = "",
                            email = RsgSyncConstants.BOOTSTRAPPED_ADMIN_EMAIL,
                            role = UserRole.SUPER_ADMIN.name,
                            status = "ACTIVE",
                            passwordHash = SecurityUtils.hashPassword("super123"),
                            assignedPasswordPlain = "super123",
                            avatarColorHex = "#FFD54F",
                            joinDate = SecurityUtils.currentDateString()
                        ),
                        MemberEntity(
                            memberId = "RSG-001",
                            username = "memberadmin",
                            name = "RSG Member Admin",
                            mobile = "",
                            email = "memberadmin@rsg.org",
                            role = UserRole.MEMBER_ADMIN.name,
                            status = "ACTIVE",
                            passwordHash = SecurityUtils.hashPassword("admin123"),
                            assignedPasswordPlain = "admin123",
                            avatarColorHex = "#38BDF8",
                            joinDate = SecurityUtils.currentDateString()
                        ),
                        MemberEntity(
                            memberId = "RSG-002",
                            username = "financeadmin",
                            name = "RSG Finance Admin",
                            mobile = "",
                            email = "financeadmin@rsg.org",
                            role = UserRole.FINANCE_ADMIN.name,
                            status = "ACTIVE",
                            passwordHash = SecurityUtils.hashPassword("finance123"),
                            assignedPasswordPlain = "finance123",
                            avatarColorHex = "#10B981",
                            joinDate = SecurityUtils.currentDateString()
                        ),
                        MemberEntity(
                            memberId = "RSG-003",
                            username = "member",
                            name = "RSG General Member",
                            mobile = "",
                            email = "member@rsg.org",
                            role = UserRole.MEMBER.name,
                            status = "ACTIVE",
                            passwordHash = SecurityUtils.hashPassword("member123"),
                            assignedPasswordPlain = "member123",
                            avatarColorHex = "#8B5CF6",
                            joinDate = SecurityUtils.currentDateString()
                        )
                    )
                )
            }
        }
    }
}
