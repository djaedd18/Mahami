package com.example.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.model.NotificationSettings
import com.example.model.TaskItem
import com.example.model.TaskPriority
import com.example.util.ThemePreferences
import java.util.Calendar

data class ScheduledReminderPreview(
    val taskId: String,
    val title: String,
    val categoryLabel: String,
    val priority: TaskPriority,
    val originalTriggerMillis: Long,
    val effectiveTriggerMillis: Long,
    val deferredByQuietHours: Boolean,
    val smartNudge: Boolean
)

object SmartNotificationScheduler {

    private const val MORNING_DIGEST_REQ_CODE = 8001
    private const val EVENING_REVIEW_REQ_CODE = 8002

    fun computeEffectiveTriggerTime(
        task: TaskItem,
        settings: NotificationSettings,
        nowMillis: Long = System.currentTimeMillis()
    ): ScheduledReminderPreview? {
        if (task.completed || !task.reminderEnabled || task.dueDateMillis <= 0L) return null
        val priorityMinutesOffset = when (task.priorityEnum) {
            TaskPriority.URGENT -> maxOf(task.reminderMinutesBefore, 20L)
            TaskPriority.HIGH -> maxOf(task.reminderMinutesBefore, 15L)
            TaskPriority.MEDIUM -> task.reminderMinutesBefore
            TaskPriority.LOW -> task.reminderMinutesBefore
        }
        val originalTrigger = task.dueDateMillis - (priorityMinutesOffset * 60_000L)
        if (originalTrigger <= nowMillis && task.dueDateMillis <= nowMillis) return null
        val clampedTrigger = if (originalTrigger <= nowMillis) nowMillis + 5_000L else originalTrigger

        val isUrgent = task.priorityEnum == TaskPriority.URGENT
        val shouldDefer = settings.quietHoursEnabled && !isUrgent && isInsideQuietHours(
            clampedTrigger,
            settings.quietStartHour.toInt(),
            settings.quietEndHour.toInt()
        )

        val effectiveTrigger = if (shouldDefer) {
            nextQuietHoursEndMillis(clampedTrigger, settings.quietEndHour.toInt())
        } else {
            clampedTrigger
        }

        return ScheduledReminderPreview(
            taskId = task.id,
            title = task.title,
            categoryLabel = task.categoryEnum.labelAr,
            priority = task.priorityEnum,
            originalTriggerMillis = originalTrigger,
            effectiveTriggerMillis = effectiveTrigger,
            deferredByQuietHours = shouldDefer,
            smartNudge = task.smartNudge || (settings.smartOverdueEscalation && (isUrgent || task.priorityEnum == TaskPriority.HIGH))
        )
    }

    fun isInsideQuietHours(timeMillis: Long, startHour: Int, endHour: Int): Boolean {
        if (startHour == endHour) return false
        val cal = Calendar.getInstance().apply { timeInMillis = timeMillis }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        return if (startHour < endHour) {
            hour in startHour until endHour
        } else {
            hour >= startHour || hour < endHour
        }
    }

    private fun nextQuietHoursEndMillis(timeMillis: Long, endHour: Int): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = timeMillis
            val currentHour = get(Calendar.HOUR_OF_DAY)
            if (currentHour >= endHour) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
            set(Calendar.HOUR_OF_DAY, endHour)
            set(Calendar.MINUTE, 5)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun syncAll(context: Context, tasks: List<TaskItem>, settings: NotificationSettings) {
        SmartNotificationHelper.ensureChannels(context)
        ThemePreferences(context).saveDigestCache(
            morningEnabled = settings.morningDigestEnabled,
            morningHour = settings.morningDigestHour.toInt(),
            morningMinute = settings.morningDigestMinute.toInt(),
            eveningEnabled = settings.eveningReviewEnabled,
            eveningHour = settings.eveningReviewHour.toInt(),
            eveningMinute = settings.eveningReviewMinute.toInt(),
            autoSnoozeMinutes = settings.autoSnoozeMinutes.toInt(),
            soundEnabled = settings.soundEnabled,
            vibrationEnabled = settings.vibrationEnabled
        )

        syncDailyDigests(context)

        val now = System.currentTimeMillis()
        tasks.forEach { task ->
            val preview = computeEffectiveTriggerTime(task, settings, now)
            if (preview != null) {
                scheduleTaskAlarm(
                    context = context,
                    taskId = preview.taskId,
                    title = preview.title,
                    priority = preview.priority.name,
                    categoryLabel = preview.categoryLabel,
                    snoozeCount = task.snoozeCount,
                    snoozeMinutes = settings.autoSnoozeMinutes.toInt(),
                    triggerAtMillis = preview.effectiveTriggerMillis,
                    isFollowUp = false
                )
                // Schedule an automatic smart follow-up escalation for HIGH / URGENT tasks if enabled
                val shouldEscalate = settings.smartOverdueEscalation &&
                    preview.smartNudge &&
                    (preview.priority == TaskPriority.URGENT || preview.priority == TaskPriority.HIGH)
                if (shouldEscalate && task.dueDateMillis > now) {
                    val followUpDelayMs = if (preview.priority == TaskPriority.URGENT) {
                        15 * 60_000L
                    } else {
                        settings.autoSnoozeMinutes * 60_000L
                    }
                    scheduleTaskAlarm(
                        context = context,
                        taskId = "${preview.taskId}_followup",
                        title = preview.title,
                        priority = preview.priority.name,
                        categoryLabel = preview.categoryLabel,
                        snoozeCount = task.snoozeCount,
                        snoozeMinutes = settings.autoSnoozeMinutes.toInt(),
                        triggerAtMillis = task.dueDateMillis + followUpDelayMs,
                        isFollowUp = true
                    )
                } else {
                    cancelTaskAlarm(context, "${task.id}_followup")
                }
            } else {
                cancelTaskAlarm(context, task.id)
                cancelTaskAlarm(context, "${task.id}_followup")
            }
        }
    }

    fun syncDailyDigests(context: Context) {
        val prefs = ThemePreferences(context)
        val (morningEnabled, morningHour, morningMinute) = prefs.getMorningDigestConfig()
        val (eveningEnabled, eveningHour, eveningMinute) = prefs.getEveningReviewConfig()

        if (morningEnabled) {
            scheduleDigestAlarm(
                context = context,
                requestCode = MORNING_DIGEST_REQ_CODE,
                digestType = SmartNotificationHelper.DIGEST_MORNING,
                hour = morningHour,
                minute = morningMinute
            )
        } else {
            cancelDigestAlarm(context, MORNING_DIGEST_REQ_CODE)
        }

        if (eveningEnabled) {
            scheduleDigestAlarm(
                context = context,
                requestCode = EVENING_REVIEW_REQ_CODE,
                digestType = SmartNotificationHelper.DIGEST_EVENING,
                hour = eveningHour,
                minute = eveningMinute
            )
        } else {
            cancelDigestAlarm(context, EVENING_REVIEW_REQ_CODE)
        }
    }

    fun scheduleTaskAlarm(
        context: Context,
        taskId: String,
        title: String,
        priority: String,
        categoryLabel: String,
        snoozeCount: Long,
        snoozeMinutes: Int,
        triggerAtMillis: Long,
        isFollowUp: Boolean
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, NotificationAlarmReceiver::class.java).apply {
            putExtra(SmartNotificationHelper.EXTRA_TASK_ID, taskId)
            putExtra(SmartNotificationHelper.EXTRA_TASK_TITLE, title)
            putExtra(SmartNotificationHelper.EXTRA_TASK_PRIORITY, priority)
            putExtra(SmartNotificationHelper.EXTRA_TASK_CATEGORY, categoryLabel)
            putExtra(SmartNotificationHelper.EXTRA_SNOOZE_COUNT, snoozeCount)
            putExtra(SmartNotificationHelper.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
            putExtra(SmartNotificationHelper.EXTRA_IS_FOLLOW_UP, isFollowUp)
            putExtra(SmartNotificationHelper.EXTRA_IS_DIGEST, false)
        }
        val reqCode = (taskId.hashCode() and 0x7FFFFFFF)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        setAlarmSafely(alarmManager, triggerAtMillis, pendingIntent)
    }

    fun cancelTaskAlarm(context: Context, taskId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, NotificationAlarmReceiver::class.java)
        val reqCode = (taskId.hashCode() and 0x7FFFFFFF)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    private fun scheduleDigestAlarm(
        context: Context,
        requestCode: Int,
        digestType: String,
        hour: Int,
        minute: Int
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, NotificationAlarmReceiver::class.java).apply {
            putExtra(SmartNotificationHelper.EXTRA_IS_DIGEST, true)
            putExtra(SmartNotificationHelper.EXTRA_DIGEST_TYPE, digestType)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        setAlarmSafely(alarmManager, cal.timeInMillis, pendingIntent)
    }

    private fun cancelDigestAlarm(context: Context, requestCode: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, NotificationAlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    private fun setAlarmSafely(
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        pendingIntent: PendingIntent
    ) {
        try {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        }
    }
}
