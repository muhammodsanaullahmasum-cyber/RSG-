package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlin.math.abs

object RsgCommunicationNotificationManager {
    const val CHANNEL_MESSAGES = "rsg_comm_messages"
    const val CHANNEL_CALLS_URGENT = "rsg_comm_calls_urgent"
    const val CHANNEL_MEETINGS = "rsg_comm_meetings"

    const val EXTRA_COMM_ACTION = "rsg_comm_action"
    const val EXTRA_CALL_ID = "rsg_comm_call_id"
    const val EXTRA_CONVERSATION_ID = "rsg_comm_conversation_id"
    const val EXTRA_MEETING_ID = "rsg_comm_meeting_id"

    const val ACTION_OPEN_CHAT = "OPEN_CHAT"
    const val ACTION_ACCEPT_CALL = "ACCEPT_CALL"
    const val ACTION_REJECT_CALL = "REJECT_CALL"
    const val ACTION_OPEN_CALL = "OPEN_CALL"
    const val ACTION_OPEN_MEETING = "OPEN_MEETING"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val msgChannel = NotificationChannel(
            CHANNEL_MESSAGES,
            "RSG Chat Messages",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Real-time 1-on-1 and group chat messages"
            enableVibration(true)
        }

        val ringtoneUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        val callChannel = NotificationChannel(
            CHANNEL_CALLS_URGENT,
            "RSG Incoming Audio & Video Calls",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Urgent incoming audio/video call alerts with Accept and Reject controls"
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 600L, 400L, 600L)
            setSound(
                ringtoneUri,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
        }

        val meetingChannel = NotificationChannel(
            CHANNEL_MEETINGS,
            "RSG Meetings & Invites",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Scheduled meeting invites, reminders, and cancellations"
            enableVibration(true)
        }

        mgr.createNotificationChannels(listOf(msgChannel, callChannel, meetingChannel))
    }

    private fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return true
    }

    private fun buildMainActivityIntent(
        context: Context,
        requestCode: Int,
        action: String,
        conversationId: String? = null,
        callId: String? = null,
        meetingId: String? = null
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_COMM_ACTION, action)
            conversationId?.let { putExtra(EXTRA_CONVERSATION_ID, it) }
            callId?.let { putExtra(EXTRA_CALL_ID, it) }
            meetingId?.let { putExtra(EXTRA_MEETING_ID, it) }
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    @SuppressLint("MissingPermission")
    fun showMessageNotification(
        context: Context,
        conversationId: String,
        senderName: String,
        previewText: String
    ) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val notifId = 51000 + (abs(conversationId.hashCode()) % 4000)
        val pendingIntent = buildMainActivityIntent(
            context = context,
            requestCode = notifId,
            action = ACTION_OPEN_CHAT,
            conversationId = conversationId
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.drawable.ic_rsg_official_logo)
            .setContentTitle(senderName.ifBlank { "RSG Message" })
            .setContentText(previewText.ifBlank { "New attachment" })
            .setStyle(NotificationCompat.BigTextStyle().bigText(previewText.ifBlank { "New attachment" }))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        runCatching { NotificationManagerCompat.from(context).notify(notifId, builder.build()) }
    }

    @SuppressLint("MissingPermission")
    fun showIncomingCallNotification(
        context: Context,
        callId: String,
        callerName: String,
        callType: String
    ) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val notifId = callNotificationId(callId)
        val openIntent = buildMainActivityIntent(
            context = context,
            requestCode = notifId,
            action = ACTION_OPEN_CALL,
            callId = callId
        )
        val acceptIntent = buildMainActivityIntent(
            context = context,
            requestCode = notifId + 1,
            action = ACTION_ACCEPT_CALL,
            callId = callId
        )
        val rejectIntent = buildMainActivityIntent(
            context = context,
            requestCode = notifId + 2,
            action = ACTION_REJECT_CALL,
            callId = callId
        )

        val typeLabel = if (callType == CommunicationConstants.CALL_VIDEO) "Incoming Video Call" else "Incoming Audio Call"
        val builder = NotificationCompat.Builder(context, CHANNEL_CALLS_URGENT)
            .setSmallIcon(R.drawable.ic_rsg_official_logo)
            .setContentTitle(callerName.ifBlank { "RSG Member" })
            .setContentText(typeLabel)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(openIntent, true)
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_menu_call, "Accept", acceptIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Reject", rejectIntent)

        runCatching { NotificationManagerCompat.from(context).notify(notifId, builder.build()) }
    }

    fun cancelCallNotification(context: Context, callId: String) {
        runCatching { NotificationManagerCompat.from(context).cancel(callNotificationId(callId)) }
    }

    @SuppressLint("MissingPermission")
    fun showMissedCallNotification(
        context: Context,
        callId: String,
        callerName: String,
        callType: String
    ) {
        cancelCallNotification(context, callId)
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val notifId = 56000 + (abs(callId.hashCode()) % 3000)
        val openIntent = buildMainActivityIntent(
            context = context,
            requestCode = notifId,
            action = ACTION_OPEN_CALL,
            callId = callId
        )
        val label = if (callType == CommunicationConstants.CALL_VIDEO) "Missed Video Call" else "Missed Audio Call"
        val builder = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.drawable.ic_rsg_official_logo)
            .setContentTitle(label)
            .setContentText("From $callerName")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
        runCatching { NotificationManagerCompat.from(context).notify(notifId, builder.build()) }
    }

    @SuppressLint("MissingPermission")
    fun showMeetingNotification(
        context: Context,
        meetingId: String,
        title: String,
        message: String
    ) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val notifId = 59000 + (abs(meetingId.hashCode()) % 3000)
        val openIntent = buildMainActivityIntent(
            context = context,
            requestCode = notifId,
            action = ACTION_OPEN_MEETING,
            meetingId = meetingId
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_MEETINGS)
            .setSmallIcon(R.drawable.ic_rsg_official_logo)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
        runCatching { NotificationManagerCompat.from(context).notify(notifId, builder.build()) }
    }

    private fun callNotificationId(callId: String): Int =
        55000 + (abs(callId.hashCode()) % 900)
}
