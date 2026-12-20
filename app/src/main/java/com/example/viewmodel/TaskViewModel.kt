package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.TaskRepository
import com.example.model.NotificationSettings
import com.example.model.TaskCategory
import com.example.model.TaskFilter
import com.example.model.TaskItem
import com.example.model.TaskPriority
import com.example.notification.ScheduledReminderPreview
import com.example.notification.SmartNotificationScheduler
import com.example.util.ArabicDateUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class DailySummary(
    val totalToday: Int = 0,
    val completedToday: Int = 0,
    val overdueCount: Int = 0,
    val highPriorityPending: Int = 0,
    val totalAll: Int = 0,
    val completedAll: Int = 0
) {
    val todayProgress: Float
        get() = if (totalToday == 0) 0f else completedToday.toFloat() / totalToday.toFloat()
}

data class DayActivityPoint(
    val dayMillis: Long,
    val shortLabel: String,
    val completedCount: Int,
    val totalCount: Int
)

class TaskViewModel(
    private val repository: TaskRepository,
    private val currentUserId: String,
    private val appContext: Context
) : ViewModel() {

    private val _selectedFilter = MutableStateFlow(TaskFilter.ALL)
    val selectedFilter: StateFlow<TaskFilter> = _selectedFilter.asStateFlow()

    private val _selectedCategory = MutableStateFlow<TaskCategory?>(null)
    val selectedCategory: StateFlow<TaskCategory?> = _selectedCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedScheduleDay = MutableStateFlow(ArabicDateUtils.startOfDayMillis())
    val selectedScheduleDay: StateFlow<Long> = _selectedScheduleDay.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    val tasksState: StateFlow<UiState<List<TaskItem>>> = repository.observeTasks(currentUserId)
        .map<List<TaskItem>, UiState<List<TaskItem>>> { tasks ->
            val sorted = tasks.sortedWith(
                compareBy<TaskItem> { it.completed }
                    .thenByDescending { it.priorityEnum.weight }
                    .thenBy { if (it.dueDateMillis > 0L) it.dueDateMillis else Long.MAX_VALUE }
            )
            UiState.Success(sorted)
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing tasks", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "تعذّر تحميل المهام"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val settingsState: StateFlow<NotificationSettings> = repository.observeSettings(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing settings", firestoreError ?: error)
            emit(NotificationSettings(userId = currentUserId))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = NotificationSettings(userId = currentUserId)
        )

    val upcomingReminders: StateFlow<List<ScheduledReminderPreview>> = combine(
        tasksState,
        settingsState
    ) { state, settings ->
        if (state is UiState.Success) {
            SmartNotificationScheduler.syncAll(appContext, state.data, settings)
            val now = System.currentTimeMillis()
            state.data
                .mapNotNull { SmartNotificationScheduler.computeEffectiveTriggerTime(it, settings, now) }
                .sortedBy { it.effectiveTriggerMillis }
                .take(8)
        } else {
            emptyList()
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList()
    )

    val filteredTasks: StateFlow<List<TaskItem>> = combine(
        tasksState,
        _selectedFilter,
        _selectedCategory,
        _searchQuery
    ) { state, filter, category, query ->
        if (state !is UiState.Success) return@combine emptyList()
        val now = System.currentTimeMillis()
        val endOfToday = ArabicDateUtils.endOfDayMillis(now)
        val trimmedQuery = query.trim()

        state.data.filter { task ->
            val matchesFilter = when (filter) {
                TaskFilter.ALL -> !task.completed
                TaskFilter.TODAY -> !task.completed && task.dueDateMillis > 0L &&
                    ArabicDateUtils.isSameDay(task.dueDateMillis, now)
                TaskFilter.URGENT -> !task.completed &&
                    (task.priorityEnum == TaskPriority.URGENT || task.priorityEnum == TaskPriority.HIGH || task.isOverdue)
                TaskFilter.UPCOMING -> !task.completed && task.dueDateMillis > endOfToday
                TaskFilter.COMPLETED -> task.completed
            }
            val matchesCategory = category == null || task.categoryEnum == category
            val matchesQuery = trimmedQuery.isEmpty() ||
                task.title.contains(trimmedQuery, ignoreCase = true) ||
                task.notes.contains(trimmedQuery, ignoreCase = true)
            matchesFilter && matchesCategory && matchesQuery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList()
    )

    val dailySummary: StateFlow<DailySummary> = tasksState.map { state ->
        if (state !is UiState.Success) return@map DailySummary()
        val now = System.currentTimeMillis()
        val tasks = state.data
        val todayTasks = tasks.filter {
            it.dueDateMillis > 0L && ArabicDateUtils.isSameDay(it.dueDateMillis, now)
        }
        val overdue = tasks.count { it.isOverdue }
        val highPending = tasks.count {
            !it.completed && (it.priorityEnum == TaskPriority.HIGH || it.priorityEnum == TaskPriority.URGENT)
        }
        DailySummary(
            totalToday = todayTasks.size,
            completedToday = todayTasks.count { it.completed },
            overdueCount = overdue,
            highPriorityPending = highPending,
            totalAll = tasks.size,
            completedAll = tasks.count { it.completed }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = DailySummary()
    )

    val weeklyActivity: StateFlow<List<DayActivityPoint>> = tasksState.map { state ->
        val tasks = (state as? UiState.Success)?.data ?: emptyList()
        val todayStart = ArabicDateUtils.startOfDayMillis()
        (-6..0).map { offset ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = todayStart
                add(Calendar.DAY_OF_YEAR, offset)
            }
            val dayMillis = cal.timeInMillis
            val matching = tasks.filter {
                (it.dueDateMillis > 0L && ArabicDateUtils.isSameDay(it.dueDateMillis, dayMillis)) ||
                    (it.completedAtMillis > 0L && ArabicDateUtils.isSameDay(it.completedAtMillis, dayMillis))
            }
            DayActivityPoint(
                dayMillis = dayMillis,
                shortLabel = ArabicDateUtils.formatShortDayName(dayMillis),
                completedCount = matching.count { it.completed },
                totalCount = matching.size
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList()
    )

    fun setFilter(filter: TaskFilter) {
        _selectedFilter.value = filter
    }

    fun setCategoryFilter(category: TaskCategory?) {
        _selectedCategory.value = if (_selectedCategory.value == category) null else category
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectScheduleDay(dayStartMillis: Long) {
        _selectedScheduleDay.value = dayStartMillis
    }

    fun showMessage(message: String) {
        viewModelScope.launch {
            _snackbarEvents.emit(message)
        }
    }

    fun saveTask(task: TaskItem, isNew: Boolean) {
        viewModelScope.launch {
            if (isNew) {
                repository.createTask(task)
                    .onSuccess {
                        _snackbarEvents.emit("تمت إضافة المهمة وجدولة التذكير الذكي")
                    }
                    .onFailure {
                        _snackbarEvents.emit("تعذّر حفظ المهمة، تحقق من الاتصال وحاول مجدداً")
                    }
            } else {
                repository.updateTask(task)
                    .onSuccess {
                        _snackbarEvents.emit("تم تحديث المهمة بنجاح")
                    }
                    .onFailure {
                        _snackbarEvents.emit("تعذّر تحديث المهمة")
                    }
            }
        }
    }

    fun toggleTaskCompleted(task: TaskItem) {
        val nextState = !task.completed
        viewModelScope.launch {
            if (nextState) {
                SmartNotificationScheduler.cancelTaskAlarm(appContext, task.id)
                SmartNotificationScheduler.cancelTaskAlarm(appContext, "${task.id}_followup")
            }
            repository.setTaskCompleted(task.id, nextState)
                .onSuccess {
                    if (nextState) {
                        _snackbarEvents.emit("أحسنت! تم إنجاز «${task.title}»")
                    }
                }
                .onFailure {
                    _snackbarEvents.emit("تعذّر تحديث حالة المهمة")
                }
        }
    }

    fun snoozeTask(task: TaskItem) {
        val snoozeMinutes = settingsState.value.autoSnoozeMinutes.toInt().coerceAtLeast(5)
        val baseTime = maxOf(task.dueDateMillis, System.currentTimeMillis())
        val newDueMillis = baseTime + snoozeMinutes * 60_000L
        viewModelScope.launch {
            repository.snoozeTask(task.id, newDueMillis, task.snoozeCount)
                .onSuccess {
                    _snackbarEvents.emit("تم تأجيل المهمة $snoozeMinutes دقيقة")
                }
                .onFailure {
                    _snackbarEvents.emit("تعذّر تأجيل المهمة")
                }
        }
    }

    fun deleteTask(task: TaskItem) {
        viewModelScope.launch {
            SmartNotificationScheduler.cancelTaskAlarm(appContext, task.id)
            SmartNotificationScheduler.cancelTaskAlarm(appContext, "${task.id}_followup")
            repository.deleteTask(task.id)
                .onSuccess {
                    _snackbarEvents.emit("تم حذف المهمة")
                }
                .onFailure {
                    _snackbarEvents.emit("تعذّر حذف المهمة")
                }
        }
    }

    fun updateSettings(transform: (NotificationSettings) -> NotificationSettings) {
        val updated = transform(settingsState.value).copy(userId = currentUserId)
        viewModelScope.launch {
            repository.saveSettings(updated)
                .onSuccess {
                    val currentTasks = (tasksState.value as? UiState.Success)?.data ?: emptyList()
                    SmartNotificationScheduler.syncAll(appContext, currentTasks, updated)
                }
                .onFailure {
                    _snackbarEvents.emit("تعذّر حفظ إعدادات الإشعارات")
                }
        }
    }

    fun seedStarterTasksIfRequested() {
        val now = System.currentTimeMillis()
        val starters = listOf(
            TaskItem(
                userId = currentUserId,
                title = "تحديد أولويات اليوم الثلاث الأهم",
                notes = "ابدأ بالمهام ذات الأثر الأعلى قبل فتح الرسائل",
                category = TaskCategory.WORK.name,
                priority = TaskPriority.HIGH.name,
                dueDateMillis = now + 45 * 60_000L,
                reminderEnabled = true,
                reminderMinutesBefore = 10L,
                repeatRule = "DAILY",
                smartNudge = true
            ),
            TaskItem(
                userId = currentUserId,
                title = "المشي لمدة 25 دقيقة في الهواء الطلق",
                notes = "استراحة نشطة لتجديد التركيز والطاقة",
                category = TaskCategory.HEALTH.name,
                priority = TaskPriority.MEDIUM.name,
                dueDateMillis = ArabicDateUtils.defaultDueMillisForDay(
                    ArabicDateUtils.startOfDayMillis(now),
                    hour = 17,
                    minute = 30
                ).let { if (it < now) it + 24 * 3600_000L else it },
                reminderEnabled = true,
                reminderMinutesBefore = 15L,
                repeatRule = "DAILY",
                smartNudge = false
            ),
            TaskItem(
                userId = currentUserId,
                title = "مراجعة المصروفات الأسبوعية",
                notes = "التأكد من الفواتير وميزانية الشهر",
                category = TaskCategory.FINANCE.name,
                priority = TaskPriority.LOW.name,
                dueDateMillis = ArabicDateUtils.defaultDueMillisForDay(
                    ArabicDateUtils.startOfDayMillis(now),
                    hour = 20,
                    minute = 0
                ).let { if (it < now) it + 24 * 3600_000L else it },
                reminderEnabled = true,
                reminderMinutesBefore = 30L,
                repeatRule = "WEEKLY",
                smartNudge = true
            )
        )
        viewModelScope.launch {
            var created = 0
            starters.forEach {
                if (repository.createTask(it).isSuccess) created++
            }
            if (created > 0) {
                _snackbarEvents.emit("تمت إضافة $created مهام بداية لتجربة النظام الذكي")
            }
        }
    }

    private companion object {
        const val TAG = "TaskVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
