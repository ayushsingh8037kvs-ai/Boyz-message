package com.example.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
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

object AppNotificationHelper {
    const val CHANNEL_CALLS = "vaibhav_calls_channel"
    const val CHANNEL_VOICE_MESSAGES = "vaibhav_voice_messages_channel"
    const val CHANNEL_TEXT_MESSAGES = "vaibhav_text_messages_channel"

    const val NOTIF_ID_CALL = 2001
    const val NOTIF_ID_VOICE_MESSAGE = 2002
    const val NOTIF_ID_TEXT_MESSAGE = 2003

    const val ACTION_DISMISS_CALL = "com.example.notifications.ACTION_DISMISS_CALL"
    const val EXTRA_NOTIF_ID = "extra_notif_id"

    const val EXTRA_NAV_TYPE = "extra_nav_type"
    const val NAV_VIDEO_CALL = "video_call"
    const val NAV_CHAT_THREAD = "chat_thread"
    const val NAV_HOME_CALLS = "home_calls"
    const val NAV_HOME_CHATS = "home_chats"

    const val EXTRA_CONTACT_ID = "extra_contact_id"
    const val EXTRA_CONTACT_NAME = "extra_contact_name"
    const val EXTRA_PERSONAL_ID = "extra_personal_id"
    const val EXTRA_AVATAR_HEX = "extra_avatar_hex"
    const val EXTRA_CALL_TYPE = "extra_call_type"
    const val EXTRA_CONVERSATION_ID = "extra_conversation_id"

    @Volatile
    private var channelsReady = false

    fun ensureChannels(context: Context) {
        if (channelsReady || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val ringtoneUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        val ringtoneAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val callChannel = NotificationChannel(
            CHANNEL_CALLS,
            "Video & Voice Calls",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Heads-up alerts for video and voice calls"
            enableVibration(true)
            setSound(ringtoneUri, ringtoneAttrs)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
        }

        val voiceChannel = NotificationChannel(
            CHANNEL_VOICE_MESSAGES,
            "Voice Messages",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts when a voice message arrives"
            enableVibration(true)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
        }

        val textChannel = NotificationChannel(
            CHANNEL_TEXT_MESSAGES,
            "Text Messages",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts for encrypted text messages"
            enableVibration(true)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
        }

        nm.createNotificationChannels(listOf(callChannel, voiceChannel, textChannel))
        channelsReady = true
    }

    fun hasNotificationPermission(context: Context): Boolean {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return runtimeGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun cancelCallNotification(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIF_ID_CALL)
    }

    @SuppressLint("MissingPermission")
    fun showCallNotification(
        context: Context,
        contactName: String,
        personalId: String,
        callType: String = "VIDEO",
        contactId: String = "sim_call_alert",
        avatarColorHex: String = "#006B5E",
        conversationId: String? = null
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannels(context)

        val isVideo = callType == "VIDEO"
        val answerIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NAV_TYPE, NAV_VIDEO_CALL)
            putExtra(EXTRA_CONTACT_ID, contactId)
            putExtra(EXTRA_CONTACT_NAME, contactName)
            putExtra(EXTRA_PERSONAL_ID, personalId)
            putExtra(EXTRA_AVATAR_HEX, avatarColorHex)
            putExtra(EXTRA_CALL_TYPE, callType)
            if (!conversationId.isNullOrBlank()) {
                putExtra(EXTRA_CONVERSATION_ID, conversationId)
            }
        }
        val answerPending = PendingIntent.getActivity(
            context,
            101,
            answerIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val declineIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ACTION_DISMISS_CALL
            putExtra(EXTRA_NOTIF_ID, NOTIF_ID_CALL)
        }
        val declinePending = PendingIntent.getBroadcast(
            context,
            102,
            declineIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_CALLS)
            .setSmallIcon(R.drawable.ic_notif_alert)
            .setContentTitle(if (isVideo) "HD Video Call · $contactName" else "HD Voice Call · $contactName")
            .setContentText("Encrypted call alert · ID: $personalId")
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(answerPending)
            .addAction(android.R.drawable.ic_menu_call, "Answer", answerPending)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Decline", declinePending)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIF_ID_CALL, notification)
        return true
    }

    @SuppressLint("MissingPermission")
    fun showVoiceMessageNotification(
        context: Context,
        senderName: String,
        summaryText: String,
        conversationId: String? = null
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannels(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (!conversationId.isNullOrBlank()) {
                putExtra(EXTRA_NAV_TYPE, NAV_CHAT_THREAD)
                putExtra(EXTRA_CONVERSATION_ID, conversationId)
            } else {
                putExtra(EXTRA_NAV_TYPE, NAV_HOME_CHATS)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            201,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_VOICE_MESSAGES)
            .setSmallIcon(R.drawable.ic_notif_alert)
            .setContentTitle("Voice message · $senderName")
            .setContentText(summaryText.ifBlank { "New encrypted voice message" })
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIF_ID_VOICE_MESSAGE, notification)
        return true
    }

    @SuppressLint("MissingPermission")
    fun showTextMessageNotification(
        context: Context,
        senderName: String,
        messageText: String,
        conversationId: String? = null
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannels(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (!conversationId.isNullOrBlank()) {
                putExtra(EXTRA_NAV_TYPE, NAV_CHAT_THREAD)
                putExtra(EXTRA_CONVERSATION_ID, conversationId)
            } else {
                putExtra(EXTRA_NAV_TYPE, NAV_HOME_CHATS)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            301,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_TEXT_MESSAGES)
            .setSmallIcon(R.drawable.ic_notif_alert)
            .setContentTitle(senderName)
            .setContentText(messageText.ifBlank { "New encrypted message" })
            .setStyle(NotificationCompat.BigTextStyle().bigText(messageText))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIF_ID_TEXT_MESSAGE, notification)
        return true
    }
}

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == AppNotificationHelper.ACTION_DISMISS_CALL) {
            val notifId = intent.getIntExtra(
                AppNotificationHelper.EXTRA_NOTIF_ID,
                AppNotificationHelper.NOTIF_ID_CALL
            )
            NotificationManagerCompat.from(context).cancel(notifId)
        }
    }
}
