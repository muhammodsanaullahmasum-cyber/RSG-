package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CommunicationDao {

    // Presence
    @Query("SELECT * FROM rsg_presence ORDER BY memberId ASC")
    fun getAllPresence(): Flow<List<MemberPresenceEntity>>

    @Query("SELECT * FROM rsg_presence ORDER BY memberId ASC")
    suspend fun getAllPresenceOnce(): List<MemberPresenceEntity>

    @Query("SELECT * FROM rsg_presence WHERE memberId = :memberId LIMIT 1")
    suspend fun getPresenceByMemberId(memberId: String): MemberPresenceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPresence(presence: MemberPresenceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPresenceList(presences: List<MemberPresenceEntity>)

    // Conversations
    @Query("SELECT * FROM rsg_conversations WHERE isDeleted = 0 ORDER BY lastMessageTime DESC")
    fun getAllConversations(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM rsg_conversations WHERE isDeleted = 0 ORDER BY lastMessageTime DESC")
    suspend fun getAllConversationsOnce(): List<ConversationEntity>

    @Query("SELECT * FROM rsg_conversations WHERE syncStatus = 'SYNC_PENDING' AND isDeleted = 0")
    suspend fun getPendingConversationsOnce(): List<ConversationEntity>

    @Query("SELECT * FROM rsg_conversations WHERE conversationId = :id")
    suspend fun getConversationById(id: String): ConversationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConversation(conversation: ConversationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConversations(conversations: List<ConversationEntity>)

    @Update
    suspend fun updateConversation(conversation: ConversationEntity)

    // Participants
    @Query("SELECT * FROM rsg_conversation_participants WHERE conversationId = :convId")
    fun getParticipantsForConversation(convId: String): Flow<List<ConversationParticipantEntity>>

    @Query("SELECT * FROM rsg_conversation_participants WHERE conversationId = :convId")
    suspend fun getParticipantsOnce(convId: String): List<ConversationParticipantEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertParticipant(participant: ConversationParticipantEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertParticipants(participants: List<ConversationParticipantEntity>)

    // Messages
    @Query("SELECT * FROM rsg_messages WHERE isDeleted = 0 ORDER BY timestamp ASC")
    fun getAllMessages(): Flow<List<MessageEntity>>

    @Query("SELECT * FROM rsg_messages WHERE conversationId = :convId AND isDeleted = 0 ORDER BY timestamp ASC")
    fun getMessagesForConversation(convId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM rsg_messages WHERE conversationId = :convId ORDER BY timestamp ASC")
    suspend fun getMessagesOnce(convId: String): List<MessageEntity>

    @Query("SELECT * FROM rsg_messages WHERE messageId = :messageId LIMIT 1")
    suspend fun getMessageById(messageId: String): MessageEntity?

    @Query("SELECT * FROM rsg_messages WHERE syncStatus = 'SYNC_PENDING'")
    suspend fun getPendingMessagesOnce(): List<MessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: MessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessages(messages: List<MessageEntity>)

    @Update
    suspend fun updateMessage(message: MessageEntity)

    @Query("SELECT * FROM rsg_messages WHERE text LIKE '%' || :query || '%' AND isDeleted = 0 ORDER BY timestamp DESC")
    suspend fun searchMessages(query: String): List<MessageEntity>

    // Calls
    @Query("SELECT * FROM rsg_calls ORDER BY startTime DESC")
    fun getAllCalls(): Flow<List<CallRecordEntity>>

    @Query("SELECT * FROM rsg_calls ORDER BY startTime DESC")
    suspend fun getAllCallsOnce(): List<CallRecordEntity>

    @Query("SELECT * FROM rsg_calls WHERE callId = :callId LIMIT 1")
    suspend fun getCallById(callId: String): CallRecordEntity?

    @Query("SELECT * FROM rsg_calls WHERE syncStatus = 'SYNC_PENDING'")
    suspend fun getPendingCallsOnce(): List<CallRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCall(call: CallRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCalls(calls: List<CallRecordEntity>)

    @Update
    suspend fun updateCall(call: CallRecordEntity)

    // Meetings
    @Query("SELECT * FROM rsg_meetings ORDER BY scheduledStartTime DESC")
    fun getAllMeetings(): Flow<List<MeetingRecordEntity>>

    @Query("SELECT * FROM rsg_meetings ORDER BY scheduledStartTime DESC")
    suspend fun getAllMeetingsOnce(): List<MeetingRecordEntity>

    @Query("SELECT * FROM rsg_meetings WHERE syncStatus = 'SYNC_PENDING'")
    suspend fun getPendingMeetingsOnce(): List<MeetingRecordEntity>

    @Query("SELECT * FROM rsg_meetings WHERE meetingId = :id")
    suspend fun getMeetingById(id: String): MeetingRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeeting(meeting: MeetingRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeetings(meetings: List<MeetingRecordEntity>)

    @Update
    suspend fun updateMeeting(meeting: MeetingRecordEntity)

    // Meeting Participants
    @Query("SELECT * FROM rsg_meeting_participants WHERE meetingId = :meetingId")
    fun getMeetingParticipants(meetingId: String): Flow<List<MeetingParticipantEntity>>

    @Query("SELECT * FROM rsg_meeting_participants WHERE meetingId = :meetingId")
    suspend fun getMeetingParticipantsOnce(meetingId: String): List<MeetingParticipantEntity>

    @Query("DELETE FROM rsg_meeting_participants WHERE meetingId = :meetingId")
    suspend fun deleteMeetingParticipants(meetingId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeetingParticipant(participant: MeetingParticipantEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeetingParticipants(participants: List<MeetingParticipantEntity>)

    // Meeting Attendance
    @Query("SELECT * FROM rsg_meeting_attendance WHERE meetingId = :meetingId ORDER BY joinedAt DESC")
    suspend fun getMeetingAttendance(meetingId: String): List<MeetingAttendanceEntity>

    @Query("SELECT * FROM rsg_meeting_attendance ORDER BY joinedAt DESC")
    fun getAllMeetingAttendance(): Flow<List<MeetingAttendanceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttendance(attendance: MeetingAttendanceEntity)

    @Update
    suspend fun updateAttendance(attendance: MeetingAttendanceEntity)

    // Notifications
    @Query("SELECT * FROM rsg_notifications ORDER BY timestamp DESC")
    fun getAllNotifications(): Flow<List<NotificationRecordEntity>>

    @Query("SELECT * FROM rsg_notifications WHERE recipientMemberId = :memberId ORDER BY timestamp DESC")
    fun getNotificationsForMember(memberId: String): Flow<List<NotificationRecordEntity>>

    @Query("SELECT * FROM rsg_notifications WHERE recipientMemberId = :memberId ORDER BY timestamp DESC")
    suspend fun getNotificationsOnce(memberId: String): List<NotificationRecordEntity>

    @Query("SELECT * FROM rsg_notifications WHERE notificationId = :notificationId LIMIT 1")
    suspend fun getNotificationById(notificationId: String): NotificationRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(notification: NotificationRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotifications(notifications: List<NotificationRecordEntity>)

    @Update
    suspend fun updateNotification(notification: NotificationRecordEntity)

    @Query("UPDATE rsg_notifications SET isRead = 1 WHERE recipientMemberId = :memberId")
    suspend fun markAllNotificationsRead(memberId: String)
}
