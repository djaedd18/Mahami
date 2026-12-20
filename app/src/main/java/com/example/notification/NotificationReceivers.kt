package com.example.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.TaskRepository
import com.example.util.ThemePreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NotificationAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val isDigest = intent.getBooleanExtra(SmartNotificationHelper.EXTRA_IS_DIGEST, false)
        if (isDigest) {
            val type = intent.getStringExtra(SmartNotificationHelper.EXTRA_DIGEST_TYPE)
                ?: SmartNotificationHelper.DIGEST_MORNING
            SmartNotificationHelper.showDigestNotification(
                context = context,
                isMorning = type == SmartNotificationHelper.DIGEST_MORNING
            )
            // Schedule the next day's digest
            SmartNotificationScheduler.syncDailyDigests(context)
            return
        }

        val taskId = intent.getStringExtra(SmartNotificationHelper.EXTRA_TASK_ID) ?: return
        val title = intent.getStringExtra(SmartNotificationHelper.EXTRA_TASK_TITLE) ?: "مهمة يومية"
        val priority = intent.getStringExtra(SmartNotificationHelper.EXTRA_TASK_PRIORITY) ?: "MEDIUM"
        val categoryLabel = intent.getStringExtra(SmartNotificationHelper.EXTRA_TASK_CATEGORY) ?: "شخصي"
        val snoozeCount = intent.getLongExtra(SmartNotificationHelper.EXTRA_SNOOZE_COUNT, 0L)
        val snoozeMinutes = intent.getIntExtra(
            SmartNotificationHelper.EXTRA_SNOOZE_MINUTES,
            ThemePreferences(context).getAutoSnoozeMinutes()
        )
        val isFollowUp = intent.getBooleanExtra(SmartNotificationHelper.EXTRA_IS_FOLLOW_UP, false)

        SmartNotificationHelper.showTaskReminder(
            context = context,
            taskId = taskId,
            title = title,
            priority = priority,
            categoryLabel = categoryLabel,
            snoozeCount = snoozeCount,
            snoozeMinutes = snoozeMinutes,
            isFollowUp = isFollowUp
        )
    }
}

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getStringExtra(SmartNotificationHelper.EXTRA_TASK_ID) ?: return
        val notificationId = intent.getIntExtra(SmartNotificationHelper.EXTRA_NOTIFICATION_ID, 0)
        SmartNotificationHelper.cancelNotification(context, notificationId)

        // Ignore cloud updates for the local preview notification
        if (taskId == "demo_smart_preview") {
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = TaskRepository(context.applicationContext)
                when (intent.action) {
                    SmartNotificationHelper.ACTION_MARK_DONE -> {
                        SmartNotificationScheduler.cancelTaskAlarm(context, taskId)
                        repo.setTaskCompleted(taskId, true)
                    }
                    SmartNotificationHelper.ACTION_SNOOZE -> {
                        val snoozeMinutes = intent.getIntExtra(
                            SmartNotificationHelper.EXTRA_SNOOZE_MINUTES,
                            ThemePreferences(context).getAutoSnoozeMinutes()
                        )
                        val currentSnoozeCount = intent.getLongExtra(
                            SmartNotificationHelper.EXTRA_SNOOZE_COUNT,
                            0L
                        )
                        val title = intent.getStringExtra(SmartNotificationHelper.EXTRA_TASK_TITLE) ?: "مهمة يومية"
                        val priority = intent.getStringExtra(SmartNotificationHelper.EXTRA_TASK_PRIORITY) ?: "MEDIUM"
                        val categoryLabel = intent.getStringExtra(SmartNotificationHelper.EXTRA_TASK_CATEGORY) ?: "شخصي"
                        val newTrigger = System.currentTimeMillis() + snoozeMinutes * 60_000L

                        SmartNotificationScheduler.scheduleTaskAlarm(
                            context = context,
                            taskId = taskId,
                            title = title,
                            priority = priority,
                            categoryLabel = categoryLabel,
                            snoozeCount = currentSnoozeCount + 1L,
                            snoozeMinutes = snoozeMinutes,
                            triggerAtMillis = newTrigger,
                            isFollowUp = true
                        )
                        repo.snoozeTask(taskId, newTrigger, currentSnoozeCount)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            SmartNotificationHelper.ensureChannels(context)
            SmartNotificationScheduler.syncDailyDigests(context)
        }
    }
}
