package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

object CommunicationConstants {
    const val STATUS_SENT = "SENT"
    const val STATUS_DELIVERED = "DELIVERED"
    const val STATUS_SEEN = "SEEN"

    const val ATTACH_NONE = "NONE"
    const val ATTACH_IMAGE = "IMAGE"
    const val ATTACH_PDF = "PDF"
    const val ATTACH_VOICE = "VOICE"

    const val CALL_AUDIO = "AUDIO"
    const val CALL_VIDEO = "VIDEO"

    // Call State Machine
    const val CALL_CALLING = "CALLING"
    const val CALL_RINGING = "RINGING"
    const val CALL_ACCEPTED = "ACCEPTED"
    const val CALL_REJECTED = "REJECTED"
    const val CALL_MISSED = "MISSED"
    const val CALL_ENDED = "ENDED"
    const val CALL_FAILED = "FAILED"
    const val CALL_COMPLETED = "ENDED" // Alias for backwards-compatibility

    const val MEETING_UPCOMING = "UPCOMING"
    const val MEETING_ONGOING = "ONGOING"
    const val MEETING_COMPLETED = "COMPLETED"
    const val MEETING_CANCELLED = "CANCELLED"

    const val NOTIF_MESSAGE = "MESSAGE"
    const val NOTIF_CALL = "CALL"
    const val NOTIF_MISSED_CALL = "MISSED_CALL"
    const val NOTIF_MEETING_INVITE = "MEETING_INVITE"
    const val NOTIF_MEETING_REMINDER = "MEETING_REMINDER"
    const val NOTIF_MEETING_CANCEL = "MEETING_CANCELLED"

    const val SYNC_PENDING = "SYNC_PENDING"
    const val SYNC_SYNCED = "SYNC_SYNCED"

    const val MAX_IMAGE_BASE64_CHARS = 450_000
    const val MAX_PDF_BASE64_CHARS = 720_000
    const val MAX_VOICE_BASE64_CHARS = 650_000
    const val MAX_MESH_PEERS = 6
    const val CALL_RING_TIMEOUT_MS = 45_000L
}

object CommIdHelper {
    fun cleanMemberId(memberId: String): String {
        return memberId.trim().uppercase().replace(Regex("[^A-Z0-9_-]"), "_").take(32)
    }

    fun directConversationId(memberIdA: String, memberIdB: String): String {
        val a = cleanMemberId(memberIdA)
        val b = cleanMemberId(memberIdB)
        val sorted = listOf(a, b).sorted()
        return "CONV_DM_${sorted[0]}__${sorted[1]}"
    }

    fun sanitizeId(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return cleaned.ifBlank { "id_${System.currentTimeMillis()}" }.take(128)
    }
}

@Entity(tableName = "rsg_presence")
data class MemberPresenceEntity(
    @PrimaryKey val memberId: String,
    val firebaseUid: String = "",
    val memberName: String = "",
    val role: String = "MEMBER",
    val isOnline: Boolean = false,
    val lastSeenMillis: Long = 0L,
    val typingInConversationId: String = "",
    val activeCallId: String = ""
) {
    fun isEffectivelyOnline(nowMillis: Long = System.currentTimeMillis()): Boolean {
        return isOnline && (nowMillis - lastSeenMillis) <= 90_000L
    }
}

@Entity(tableName = "rsg_conversations")
data class ConversationEntity(
    @PrimaryKey val conversationId: String,
    val title: String,
    val isGroup: Boolean,
    val adminMemberId: String,
    val createdAt: Long,
    val lastMessageText: String,
    val lastMessageTime: Long,
    val syncStatus: String = CommunicationConstants.SYNC_PENDING,
    val isDeleted: Boolean = false,
    val participantIdsCsv: String = "",
    val participantUidsCsv: String = ""
) {
    fun participantMemberIdsList(): List<String> =
        participantIdsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }.distinct()

    fun participantUidsList(): List<String> =
        participantUidsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }.distinct()
}

@Entity(tableName = "rsg_conversation_participants")
data class ConversationParticipantEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val conversationId: String,
    val memberId: String,
    val memberName: String,
    val role: String = "MEMBER", // HOST, ADMIN, MEMBER
    val joinedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = CommunicationConstants.SYNC_PENDING
)

@Entity(tableName = "rsg_messages")
data class MessageEntity(
    @PrimaryKey val messageId: String,
    val conversationId: String,
    val senderId: String,
    val senderName: String,
    val text: String,
    val attachmentType: String = CommunicationConstants.ATTACH_NONE, // NONE, IMAGE, PDF, VOICE
    val attachmentUri: String = "",
    val replyToMessageId: String = "",
    val isEdited: Boolean = false,
    val isDeleted: Boolean = false,
    val deliveryStatus: String = CommunicationConstants.STATUS_SENT, // SENT, DELIVERED, SEEN
    val timestamp: Long = System.currentTimeMillis(),
    val syncStatus: String = CommunicationConstants.SYNC_PENDING,
    val senderUid: String = "",
    val attachmentName: String = "",
    val replyToText: String = "",
    val forwardedFrom: String = "",
    val deliveredToCsv: String = "",
    val seenByCsv: String = "",
    val localFilePath: String = ""
) {
    fun deliveredToList(): List<String> =
        deliveredToCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }.distinct()

    fun seenByList(): List<String> =
        seenByCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }.distinct()
}

@Entity(tableName = "rsg_calls")
data class CallRecordEntity(
    @PrimaryKey val callId: String,
    val callerId: String,
    val callerName: String,
    val receiverId: String,
    val receiverName: String,
    val callType: String = CommunicationConstants.CALL_AUDIO, // AUDIO, VIDEO
    val status: String = CommunicationConstants.CALL_ENDED, // CALLING, RINGING, ACCEPTED, REJECTED, MISSED, ENDED, FAILED
    val durationSeconds: Long = 0L,
    val startTime: Long = System.currentTimeMillis(),
    val syncStatus: String = CommunicationConstants.SYNC_PENDING,
    val callerUid: String = "",
    val receiverUid: String = "",
    val endTime: Long = 0L,
    val direction: String = "OUTGOING" // OUTGOING, INCOMING
)

@Entity(tableName = "rsg_meetings")
data class MeetingRecordEntity(
    @PrimaryKey val meetingId: String,
    val title: String,
    val agenda: String,
    val organizerId: String,
    val organizerName: String,
    val password: String,
    val scheduledStartTime: Long,
    val durationMinutes: Int = 45,
    val status: String = CommunicationConstants.MEETING_UPCOMING, // UPCOMING, ONGOING, COMPLETED, CANCELLED
    val syncStatus: String = CommunicationConstants.SYNC_PENDING,
    val timestamp: Long = System.currentTimeMillis(),
    val organizerUid: String = "",
    val isInstant: Boolean = false,
    val coHostMemberIdsCsv: String = ""
) {
    fun coHostMemberIdsList(): List<String> =
        coHostMemberIdsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }.distinct()
}

@Entity(tableName = "rsg_meeting_participants")
data class MeetingParticipantEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val meetingId: String,
    val memberId: String,
    val memberName: String,
    val role: String = "PARTICIPANT", // HOST, CO_HOST, PARTICIPANT
    val isAudioMuted: Boolean = false,
    val isVideoEnabled: Boolean = true,
    val joinedTime: Long = System.currentTimeMillis(),
    val syncStatus: String = CommunicationConstants.SYNC_PENDING,
    val uid: String = "",
    val mutedByHost: Boolean = false,
    val cameraDisabledByHost: Boolean = false,
    val isActiveInRoom: Boolean = true
)

@Entity(tableName = "rsg_meeting_attendance")
data class MeetingAttendanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val meetingId: String,
    val memberId: String,
    val memberName: String,
    val attendedDurationSeconds: Long = 0L,
    val joinedAt: Long = System.currentTimeMillis(),
    val leftAt: Long = 0L,
    val syncStatus: String = CommunicationConstants.SYNC_PENDING
)

@Entity(tableName = "rsg_notifications")
data class NotificationRecordEntity(
    @PrimaryKey val notificationId: String,
    val recipientMemberId: String,
    val title: String,
    val message: String,
    val type: String = CommunicationConstants.NOTIF_MESSAGE,
    val referenceId: String = "",
    val isRead: Boolean = false,
    val timestamp: Long = System.currentTimeMillis(),
    val syncStatus: String = CommunicationConstants.SYNC_PENDING
)
