package com.example.model

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.CategoryErrandsColor
import com.example.ui.theme.CategoryFinanceColor
import com.example.ui.theme.CategoryHealthColor
import com.example.ui.theme.CategoryPersonalColor
import com.example.ui.theme.CategoryStudyColor
import com.example.ui.theme.CategoryWorkColor
import com.example.ui.theme.PriorityHighColor
import com.example.ui.theme.PriorityLowColor
import com.example.ui.theme.PriorityMediumColor
import com.example.ui.theme.PriorityUrgentColor
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class TaskCategory(val labelAr: String, val color: Color) {
    WORK("العمل", CategoryWorkColor),
    PERSONAL("شخصي", CategoryPersonalColor),
    HEALTH("صحة", CategoryHealthColor),
    STUDY("دراسة", CategoryStudyColor),
    FINANCE("مالية", CategoryFinanceColor),
    ERRANDS("مشاوير", CategoryErrandsColor);

    companion object {
        fun fromRaw(raw: String): TaskCategory =
            entries.firstOrNull { it.name == raw } ?: PERSONAL
    }
}

enum class TaskPriority(val labelAr: String, val weight: Int, val color: Color) {
    LOW("منخفضة", 1, PriorityLowColor),
    MEDIUM("متوسطة", 2, PriorityMediumColor),
    HIGH("عالية", 3, PriorityHighColor),
    URGENT("عاجلة", 4, PriorityUrgentColor);

    companion object {
        fun fromRaw(raw: String): TaskPriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class RepeatRule(val labelAr: String) {
    NONE("مرة واحدة"),
    DAILY("يومياً"),
    WEEKDAYS("أيام العمل"),
    WEEKLY("أسبوعياً");

    companion object {
        fun fromRaw(raw: String): RepeatRule =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

@Keep
@IgnoreExtraProperties
data class TaskItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val notes: String = "",
    val category: String = TaskCategory.PERSONAL.name,
    val priority: String = TaskPriority.MEDIUM.name,
    val dueDateMillis: Long = 0L,
    val reminderEnabled: Boolean = true,
    val reminderMinutesBefore: Long = 15L,
    val repeatRule: String = RepeatRule.NONE.name,
    val completed: Boolean = false,
    val completedAtMillis: Long = 0L,
    val snoozeCount: Long = 0L,
    val smartNudge: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: TaskCategory
        get() = TaskCategory.fromRaw(category)

    val priorityEnum: TaskPriority
        get() = TaskPriority.fromRaw(priority)

    val repeatRuleEnum: RepeatRule
        get() = RepeatRule.fromRaw(repeatRule)

    val isOverdue: Boolean
        get() = !completed && dueDateMillis > 0L && dueDateMillis < System.currentTimeMillis()
}

@Keep
@IgnoreExtraProperties
data class NotificationSettings(
    val userId: String = "",
    val morningDigestEnabled: Boolean = true,
    val morningDigestHour: Long = 8L,
    val morningDigestMinute: Long = 0L,
    val eveningReviewEnabled: Boolean = true,
    val eveningReviewHour: Long = 21L,
    val eveningReviewMinute: Long = 0L,
    val quietHoursEnabled: Boolean = true,
    val quietStartHour: Long = 22L,
    val quietEndHour: Long = 7L,
    val smartOverdueEscalation: Boolean = true,
    val autoSnoozeMinutes: Long = 30L,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class TaskFilter(val labelAr: String) {
    ALL("الكل"),
    TODAY("اليوم"),
    URGENT("عاجل"),
    UPCOMING("قادم"),
    COMPLETED("مكتمل")
}

enum class AppThemeMode(val labelAr: String) {
    SYSTEM("تلقائي"),
    LIGHT("فاتح"),
    DARK("داكن")
}
