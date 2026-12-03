package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppModule
import com.example.data.AppSettingsEntity
import com.example.data.CallRecordEntity
import com.example.data.CallSignalingDoc
import com.example.data.CommIdHelper
import com.example.data.CommunicationConstants
import com.example.data.ConversationEntity
import com.example.data.MeetingAttendanceEntity
import com.example.data.MeetingParticipantEntity
import com.example.data.MeetingRecordEntity
import com.example.data.MemberEntity
import com.example.data.MemberPresenceEntity
import com.example.data.MessageEntity
import com.example.data.NotificationRecordEntity
import com.example.data.RsgAttachmentCodec
import com.example.data.RsgDatabase
import com.example.data.SecurityUtils
import com.example.data.UserRole
import com.example.viewmodel.RsgUiState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CommunicationModuleTest {

    @Test
    fun `migration 12 to 13 upgrades schema preserves existing comm records and grants module access`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempDbName = "test_mig12_13_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(tempDbName)
        dbFile.parentFile?.mkdirs()

        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(tempDbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(12) {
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
                        VALUES (1, 'HOME,GROUP,PROFIT_DISTRIBUTION', 'HOME,FUND,PROFIT_DISTRIBUTION', 'HOME,GROUP,PROFIT_DISTRIBUTION')
                        """.trimIndent()
                    )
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
                        INSERT INTO rsg_conversations VALUES ('CONV_1', 'Legacy Chat', 0, 'RSG-000', 1000, 'Hi', 1000, 'SYNC_SYNCED', 0)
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
                        INSERT INTO rsg_messages VALUES ('MSG_1', 'CONV_1', 'RSG-000', 'Admin', 'Legacy Message', 'NONE', '', '', 0, 0, 'SENT', 1000, 'SYNC_SYNCED')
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
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        try {
            val writable = helper.writableDatabase
            RsgDatabase.MIGRATION_12_13.migrate(writable)

            val tables = mutableSetOf<String>()
            writable.query("SELECT name FROM sqlite_master WHERE type='table'").use { c ->
                while (c.moveToNext()) tables.add(c.getString(0))
            }
            assertTrue("rsg_presence must exist after MIGRATION_12_13", "rsg_presence" in tables)

            writable.query("SELECT conversationId, lastMessageText FROM rsg_conversations").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("CONV_1", c.getString(0))
                assertEquals("Hi", c.getString(1))
            }
            writable.query("SELECT messageId, text FROM rsg_messages").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("MSG_1", c.getString(0))
                assertEquals("Legacy Message", c.getString(1))
            }
            writable.query("SELECT memberAdminModulesCsv, financeAdminModulesCsv, memberModulesCsv FROM app_settings WHERE id = 1").use { c ->
                assertTrue(c.moveToFirst())
                assertTrue(c.getString(0).contains("COMMUNICATION"))
                assertTrue(c.getString(1).contains("COMMUNICATION"))
                assertTrue(c.getString(2).contains("COMMUNICATION"))
            }
        } finally {
            helper.close()
            dbFile.delete()
        }
    }

    @Test
    fun `direct conversation id is deterministic and communication module is enabled for all active roles`() {
        val idAB = CommIdHelper.directConversationId("RSG-001", "RSG-002")
        val idBA = CommIdHelper.directConversationId("rsg-002", "rsg-001")
        assertEquals(idAB, idBA)
        assertEquals("CONV_DM_RSG-001__RSG-002", idAB)

        val settings = AppSettingsEntity()
        UserRole.entries.forEach { role ->
            val member = MemberEntity(
                memberId = "RSG-999",
                username = "u_${role.name}",
                name = role.displayName,
                mobile = "",
                email = "",
                role = role.name,
                passwordHash = SecurityUtils.hashPassword("pass123")
            )
            val state = RsgUiState(currentUser = member, settings = settings)
            assertTrue("Role ${role.name} should allow COMMUNICATION", AppModule.COMMUNICATION in state.allowedModules)
        }
    }

    @Test
    fun `offline pending messages replies edits deletes and call history persist across database reopen`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_comm_persist_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        val convId = CommIdHelper.directConversationId("RSG-000", "RSG-003")
        val db1 = Room.databaseBuilder(context, RsgDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()

        runBlocking {
            val dao1 = db1.communicationDao()
            dao1.upsertPresence(
                MemberPresenceEntity(
                    memberId = "RSG-003",
                    firebaseUid = "uid_bob",
                    memberName = "Kamrul Hasan",
                    role = "MEMBER",
                    isOnline = true,
                    lastSeenMillis = System.currentTimeMillis()
                )
            )
            dao1.insertConversation(
                ConversationEntity(
                    conversationId = convId,
                    title = "Rafiqul Islam & Kamrul Hasan",
                    isGroup = false,
                    adminMemberId = "RSG-000",
                    createdAt = 1000L,
                    lastMessageText = "Please review Q4 numbers",
                    lastMessageTime = 2000L,
                    syncStatus = CommunicationConstants.SYNC_PENDING,
                    participantIdsCsv = "RSG-000,RSG-003",
                    participantUidsCsv = "uid_admin,uid_bob"
                )
            )
            dao1.insertMessage(
                MessageEntity(
                    messageId = "MSG-001",
                    conversationId = convId,
                    senderId = "RSG-000",
                    senderUid = "uid_admin",
                    senderName = "Rafiqul Islam",
                    text = "Please review Q4 numbers",
                    attachmentType = CommunicationConstants.ATTACH_NONE,
                    deliveryStatus = CommunicationConstants.STATUS_SENT,
                    timestamp = 2000L,
                    syncStatus = CommunicationConstants.SYNC_PENDING
                )
            )
            dao1.insertMessage(
                MessageEntity(
                    messageId = "MSG-002",
                    conversationId = convId,
                    senderId = "RSG-003",
                    senderUid = "uid_bob",
                    senderName = "Kamrul Hasan",
                    text = "Reviewed and confirmed!",
                    replyToMessageId = "MSG-001",
                    replyToText = "Please review Q4 numbers",
                    deliveryStatus = CommunicationConstants.STATUS_SEEN,
                    timestamp = 2500L,
                    syncStatus = CommunicationConstants.SYNC_SYNCED
                )
            )
            dao1.updateMessage(
                dao1.getMessageById("MSG-001")!!.copy(
                    text = "Please review Q4 numbers (Updated)",
                    isEdited = true,
                    deliveryStatus = CommunicationConstants.STATUS_DELIVERED,
                    deliveredToCsv = "RSG-003"
                )
            )
            dao1.insertCall(
                CallRecordEntity(
                    callId = "CALL-901",
                    callerId = "RSG-000",
                    callerUid = "uid_admin",
                    callerName = "Rafiqul Islam",
                    receiverId = "RSG-003",
                    receiverUid = "uid_bob",
                    receiverName = "Kamrul Hasan",
                    callType = CommunicationConstants.CALL_VIDEO,
                    status = CommunicationConstants.CALL_ENDED,
                    durationSeconds = 128L,
                    startTime = 3000L,
                    endTime = 131_000L,
                    direction = "OUTGOING",
                    syncStatus = CommunicationConstants.SYNC_PENDING
                )
            )
        }
        db1.close()

        // Reopen DB (simulates full app kill & relaunch)
        val db2 = Room.databaseBuilder(context, RsgDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        try {
            runBlocking {
                val dao2 = db2.communicationDao()
                val conv = dao2.getConversationById(convId)
                assertNotNull(conv)
                assertEquals(listOf("RSG-000", "RSG-003"), conv!!.participantMemberIdsList())

                val pendingConvs = dao2.getPendingConversationsOnce()
                assertEquals(1, pendingConvs.size)

                val msgs = dao2.getMessagesOnce(convId)
                assertEquals(2, msgs.size)
                assertTrue(msgs[0].isEdited)
                assertEquals("Please review Q4 numbers (Updated)", msgs[0].text)
                assertEquals(CommunicationConstants.STATUS_DELIVERED, msgs[0].deliveryStatus)
                assertEquals("MSG-001", msgs[1].replyToMessageId)
                assertEquals(CommunicationConstants.STATUS_SEEN, msgs[1].deliveryStatus)

                // Soft delete check
                dao2.updateMessage(msgs[1].copy(isDeleted = true, text = "This message was deleted"))
                val searchRes = dao2.searchMessages("Reviewed")
                assertTrue(searchRes.isEmpty())

                val call = dao2.getCallById("CALL-901")
                assertNotNull(call)
                assertEquals(CommunicationConstants.CALL_ENDED, call!!.status)
                assertEquals(128L, call.durationSeconds)

                val presence = dao2.getPresenceByMemberId("RSG-003")
                assertNotNull(presence)
                assertTrue(presence!!.isEffectivelyOnline())
            }
        } finally {
            db2.close()
            dbFile.delete()
        }
    }

    @Test
    fun `meetings moderation attendance duration and notification unread badge logic work accurately`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, RsgDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        try {
            runBlocking {
                val dao = db.communicationDao()
                val meeting = MeetingRecordEntity(
                    meetingId = "RSG-MTG-777",
                    title = "Shareholder Audit Review",
                    agenda = "Discuss FY26 Payout",
                    organizerId = "RSG-000",
                    organizerUid = "uid_admin",
                    organizerName = "Rafiqul Islam",
                    password = "4321",
                    scheduledStartTime = 5000L,
                    durationMinutes = 60,
                    status = CommunicationConstants.MEETING_ONGOING,
                    isInstant = true
                )
                dao.insertMeeting(meeting)

                dao.insertMeetingParticipant(
                    MeetingParticipantEntity(
                        meetingId = "RSG-MTG-777",
                        memberId = "RSG-000",
                        uid = "uid_admin",
                        memberName = "Rafiqul Islam",
                        role = "HOST",
                        isAudioMuted = false,
                        isVideoEnabled = true
                    )
                )
                dao.insertMeetingParticipant(
                    MeetingParticipantEntity(
                        meetingId = "RSG-MTG-777",
                        memberId = "RSG-003",
                        uid = "uid_bob",
                        memberName = "Kamrul Hasan",
                        role = "PARTICIPANT",
                        isAudioMuted = true,
                        mutedByHost = true,
                        cameraDisabledByHost = true,
                        isVideoEnabled = false
                    )
                )

                dao.insertAttendance(
                    MeetingAttendanceEntity(
                        meetingId = "RSG-MTG-777",
                        memberId = "RSG-003",
                        memberName = "Kamrul Hasan",
                        attendedDurationSeconds = 540L,
                        joinedAt = 6000L,
                        leftAt = 546_000L
                    )
                )

                val loadedParticipants = dao.getMeetingParticipantsOnce("RSG-MTG-777")
                assertEquals(2, loadedParticipants.size)
                val mutedPart = loadedParticipants.first { it.memberId == "RSG-003" }
                assertTrue(mutedPart.mutedByHost)
                assertTrue(mutedPart.cameraDisabledByHost)
                assertFalse(mutedPart.isVideoEnabled)

                val att = dao.getMeetingAttendance("RSG-MTG-777")
                assertEquals(1, att.size)
                assertEquals(540L, att[0].attendedDurationSeconds)

                // Notification unread badge computation
                dao.insertNotifications(
                    listOf(
                        NotificationRecordEntity(
                            notificationId = "NTF-1",
                            recipientMemberId = "RSG-003",
                            title = "Missed Audio Call",
                            message = "Missed call from Rafiqul Islam",
                            type = CommunicationConstants.NOTIF_MISSED_CALL,
                            isRead = false
                        ),
                        NotificationRecordEntity(
                            notificationId = "NTF-2",
                            recipientMemberId = "RSG-003",
                            title = "Meeting Invite",
                            message = "Join RSG-MTG-777",
                            type = CommunicationConstants.NOTIF_MEETING_INVITE,
                            isRead = true
                        )
                    )
                )
                val userBob = MemberEntity(
                    memberId = "RSG-003",
                    username = "kamrul",
                    name = "Kamrul Hasan",
                    mobile = "",
                    email = "",
                    role = UserRole.MEMBER.name,
                    passwordHash = SecurityUtils.hashPassword("1234")
                )
                val stateBefore = RsgUiState(
                    currentUser = userBob,
                    commNotifications = dao.getNotificationsOnce("RSG-003")
                )
                assertEquals(1, stateBefore.unreadNotificationCount)

                dao.markAllNotificationsRead("RSG-003")
                val stateAfter = RsgUiState(
                    currentUser = userBob,
                    commNotifications = dao.getNotificationsOnce("RSG-003")
                )
                assertEquals(0, stateAfter.unreadNotificationCount)
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun `voice attachment codec round-trips and CallSignalingDoc carries participantMemberIds`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempAudio = java.io.File(context.cacheDir, "test_voice_note_${System.nanoTime()}.m4a")
        val sampleBytes = byteArrayOf(0, 0, 0, 24, 102, 116, 121, 112, 109, 112, 52, 50)
        try {
            tempAudio.writeBytes(sampleBytes)
            val encoded = RsgAttachmentCodec.encodeVoiceFile(tempAudio)
            assertTrue("Voice file encoding should succeed", encoded.success)
            assertEquals(CommunicationConstants.ATTACH_VOICE, encoded.attachmentType)
            assertTrue(encoded.dataUri.startsWith("data:audio/mp4;base64,"))

            val decodedFile = RsgAttachmentCodec.ensureLocalFileForAttachment(
                context = context,
                messageId = "MSG_VOICE_TEST",
                attachmentType = encoded.attachmentType,
                attachmentName = encoded.fileName,
                attachmentUri = encoded.dataUri,
                existingLocalPath = ""
            )
            assertNotNull("Decoded voice file should exist", decodedFile)
            assertTrue(decodedFile!!.readBytes().contentEquals(sampleBytes))
            decodedFile.delete()

            val callDoc = CallSignalingDoc(
                callId = "CALL-TEST-1",
                callerMemberId = "RSG-000",
                callerUid = "uid_1",
                callerName = "Admin",
                receiverMemberId = "RSG-003",
                receiverUid = "uid_2",
                receiverName = "Kamrul",
                participantUids = listOf("uid_1", "uid_2"),
                participantMemberIds = listOf("RSG-000", "RSG-003"),
                callType = CommunicationConstants.CALL_VIDEO,
                state = CommunicationConstants.CALL_CALLING
            )
            assertEquals(listOf("RSG-000", "RSG-003"), callDoc.participantMemberIds)
        } finally {
            tempAudio.delete()
        }
    }
}

