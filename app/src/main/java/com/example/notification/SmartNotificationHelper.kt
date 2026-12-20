package com.example.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object SmartNotificationHelper {

    const val CHANNEL_URGENT = "tasks_urgent"
    const val CHANNEL_REMINDERS = "tasks_reminders"
    const val CHANNEL_DIGEST = "tasks_digest"

    const val EXTRA_TASK_ID = "extra_task_id"
    const val EXTRA_TASK_TITLE = "extra_task_title"
    const val EXTRA_TASK_PRIORITY = "extra_task_priority"
    const val EXTRA_TASK_CATEGORY = "extra_task_category"
    const val EXTRA_SNOOZE_COUNT = "extra_snooze_count"
    const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
    const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    const val EXTRA_IS_DIGEST = "extra_is_digest"
    const val EXTRA_DIGEST_TYPE = "extra_digest_type"
    const val EXTRA_IS_FOLLOW_UP = "extra_is_follow_up"

    const val DIGEST_MORNING = "morning"
    const val DIGEST_EVENING = "evening"

    const val ACTION_MARK_DONE = "com.example.action.MARK_DONE"
    const val ACTION_SNOOZE = "com.example.action.SNOOZE"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val urgentChannel = NotificationChannel(
            CHANNEL_URGENT,
            context.getString(R.string.channel_urgent_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_urgent_desc)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 220, 120, 220)
        }

        val remindersChannel = NotificationChannel(
            CHANNEL_REMINDERS,
            context.getString(R.string.channel_reminders_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_reminders_desc)
            enableVibration(true)
        }

        val digestChannel = NotificationChannel(
            CHANNEL_DIGEST,
            context.getString(R.string.channel_digest_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.channel_digest_desc)
        }

        manager.createNotificationChannels(listOf(urgentChannel, remindersChannel, digestChannel))
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun showTaskReminder(
        context: Context,
        taskId: String,
        title: String,
        priority: String,
        categoryLabel: String,
        snoozeCount: Long,
        snoozeMinutes: Int,
        isFollowUp: Boolean = false
    ) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return

        val notificationId = taskId.hashCode() and 0x7FFFFFFF
        val isUrgent = priority == "URGENT" || priority == "HIGH"
        val channelId = if (isUrgent) CHANNEL_URGENT else CHANNEL_REMINDERS

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TASK_ID, taskId)
        }
        val openPending = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val doneIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ACTION_MARK_DONE
            putExtra(EXTRA_TASK_ID, taskId)
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
        }
        val donePending = PendingIntent.getBroadcast(
            context,
            notificationId + 1,
            doneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ACTION_SNOOZE
            putExtra(EXTRA_TASK_ID, taskId)
            putExtra(EXTRA_TASK_TITLE, title)
            putExtra(EXTRA_TASK_PRIORITY, priority)
            putExtra(EXTRA_TASK_CATEGORY, categoryLabel)
            putExtra(EXTRA_SNOOZE_COUNT, snoozeCount)
            putExtra(EXTRA_SNOOZE_MINUTES, snoozeMinutes)
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
        }
        val snoozePending = PendingIntent.getBroadcast(
            context,
            notificationId + 2,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val heading = when {
            isFollowUp -> "تذكير متابعة ذكي"
            priority == "URGENT" -> "مهمة عاجلة الآن"
            priority == "HIGH" -> "تذكير أولوية عالية"
            else -> "تذكير بمهمتك • $categoryLabel"
        }

        val bodyText = if (snoozeCount > 0L) {
            "$title (تم تأجيلها $snoozeCount مرة)"
        } else {
            title
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(heading)
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setPriority(if (isUrgent) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .addAction(
                android.R.drawable.ic_menu_save,
                context.getString(R.string.action_mark_done),
                donePending
            )
            .addAction(
                android.R.drawable.ic_popup_reminder,
                "${context.getString(R.string.action_snooze)} $snoozeMinutes د",
                snoozePending
            )

        try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }

    fun showDigestNotification(context: Context, isMorning: Boolean) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return

        val notificationId = if (isMorning) 900101 else 900102
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isMorning) "صباح الإنجاز — خطة يومك جاهزة" else "مراجعة المساء — كيف كان يومك؟"
        val body = if (isMorning) {
            "افتح إنجاز لترتيب أولوياتك اليوم والبدء بأهم مهمة لديك."
        } else {
            "استعرض ما أنجزته اليوم وخطط بهدوء لمهام الغد."
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_DIGEST)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }

    fun sendTestSmartNotification(context: Context, snoozeMinutes: Int) {
        showTaskReminder(
            context = context,
            taskId = "demo_smart_preview",
            title = "اختبار نظام الإشعارات الذكي — يمكنك تحديدها كمكتملة أو تأجيلها مباشرة!",
            priority = "HIGH",
            categoryLabel = "العمل",
            snoozeCount = 0L,
            snoozeMinutes = snoozeMinutes,
            isFollowUp = false
        )
    }

    fun cancelNotification(context: Context, notificationId: Int) {
        NotificationManagerCompat.from(context).cancel(notificationId)
    }
}
