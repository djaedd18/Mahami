package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AppThemeMode
import com.example.model.NotificationSettings
import com.example.model.TaskItem
import com.example.ui.components.TaskCard
import com.example.ui.components.ThemeToggleIconButton
import com.example.util.ArabicDateUtils
import com.example.viewmodel.UiState
import java.util.Calendar

@Composable
fun ScheduleScreen(
    tasksState: UiState<List<TaskItem>>,
    selectedDayMillis: Long,
    settings: NotificationSettings,
    themeMode: AppThemeMode,
    onCycleTheme: () -> Unit,
    onSelectDay: (Long) -> Unit,
    onAddTaskForDay: (Long) -> Unit,
    onToggleComplete: (TaskItem) -> Unit,
    onEditTask: (TaskItem) -> Unit,
    onSnoozeTask: (TaskItem) -> Unit,
    onDeleteTask: (TaskItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val upcomingDays = remember { ArabicDateUtils.buildUpcomingDays(14) }
    val allTasks = (tasksState as? UiState.Success)?.data ?: emptyList()

    val dayTasks = remember(allTasks, selectedDayMillis) {
        allTasks
            .filter { it.dueDateMillis > 0L && ArabicDateUtils.isSameDay(it.dueDateMillis, selectedDayMillis) }
            .sortedBy { it.dueDateMillis }
    }

    val morningTasks = dayTasks.filter { ArabicDateUtils.extractDayPart(it.dueDateMillis) == 0 }
    val afternoonTasks = dayTasks.filter { ArabicDateUtils.extractDayPart(it.dueDateMillis) == 1 }
    val eveningTasks = dayTasks.filter { ArabicDateUtils.extractDayPart(it.dueDateMillis) == 2 }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "المخطط الزمني",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = ArabicDateUtils.formatFullTodayDate(selectedDayMillis),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                ThemeToggleIconButton(
                    themeMode = themeMode,
                    onCycleTheme = onCycleTheme
                )
            }
        }

        // 14-day horizontal strip with task density dots
        item(key = "calendar_strip") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                items(upcomingDays) { dayMillis ->
                    val isSelected = ArabicDateUtils.isSameDay(dayMillis, selectedDayMillis)
                    val isToday = ArabicDateUtils.isSameDay(dayMillis, System.currentTimeMillis())
                    val countForDay = allTasks.count {
                        !it.completed && it.dueDateMillis > 0L && ArabicDateUtils.isSameDay(it.dueDateMillis, dayMillis)
                    }
                    val cal = remember(dayMillis) {
                        Calendar.getInstance().apply { timeInMillis = dayMillis }
                    }
                    val bg by animateColorAsState(
                        targetValue = when {
                            isSelected -> MaterialTheme.colorScheme.primary
                            isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                            else -> MaterialTheme.colorScheme.surface
                        },
                        animationSpec = tween(220),
                        label = "day_bg"
                    )
                    val fg by animateColorAsState(
                        targetValue = when {
                            isSelected -> MaterialTheme.colorScheme.onPrimary
                            isToday -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                        animationSpec = tween(220),
                        label = "day_fg"
                    )

                    Column(
                        modifier = Modifier
                            .width(56.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(bg)
                            .border(
                                width = 1.dp,
                                color = if (isSelected) Color.Transparent else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(18.dp)
                            )
                            .clickable { onSelectDay(dayMillis) }
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = ArabicDateUtils.formatShortDayName(dayMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = fg.copy(alpha = 0.85f)
                        )
                        Text(
                            text = cal.get(Calendar.DAY_OF_MONTH).toString(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = fg
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            val dots = countForDay.coerceAtMost(3)
                            if (dots == 0) {
                                Spacer(modifier = Modifier.height(5.dp))
                            } else {
                                repeat(dots) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) Color(0xFFFBBF24) else MaterialTheme.colorScheme.primary)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Day summary strip
        item(key = "summary_strip") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "${dayTasks.size} مهام مجدولة",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "مكتمل: ${dayTasks.count { it.completed }} • متبقي: ${dayTasks.count { !it.completed }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(
                        onClick = { onAddTaskForDay(selectedDayMillis) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("add_task_for_day_button")
                    ) {
                        Icon(imageVector = Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("إضافة")
                    }
                }
            }
        }

        if (dayTasks.isEmpty()) {
            item(key = "empty_day") {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp, horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WbSunny,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "لا توجد مهام مجدولة لهذا اليوم",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "اضغط «إضافة» لتخطيط يومك وتحديد أوقات التذكيرات الذكية.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            if (morningTasks.isNotEmpty()) {
                item(key = "morning_header") {
                    TimeBlockHeader("الصباح", Icons.Rounded.WbTwilight, morningTasks.size)
                }
                items(morningTasks, key = { "m_${it.id}" }) { task ->
                    TaskCard(
                        task = task,
                        settings = settings,
                        onToggleComplete = { onToggleComplete(task) },
                        onEdit = { onEditTask(task) },
                        onSnooze = { onSnoozeTask(task) },
                        onDelete = { onDeleteTask(task) }
                    )
                }
            }

            if (afternoonTasks.isNotEmpty()) {
                item(key = "afternoon_header") {
                    TimeBlockHeader("الظهيرة", Icons.Rounded.WbSunny, afternoonTasks.size)
                }
                items(afternoonTasks, key = { "a_${it.id}" }) { task ->
                    TaskCard(
                        task = task,
                        settings = settings,
                        onToggleComplete = { onToggleComplete(task) },
                        onEdit = { onEditTask(task) },
                        onSnooze = { onSnoozeTask(task) },
                        onDelete = { onDeleteTask(task) }
                    )
                }
            }

            if (eveningTasks.isNotEmpty()) {
                item(key = "evening_header") {
                    TimeBlockHeader("المساء", Icons.Rounded.Bedtime, eveningTasks.size)
                }
                items(eveningTasks, key = { "e_${it.id}" }) { task ->
                    TaskCard(
                        task = task,
                        settings = settings,
                        onToggleComplete = { onToggleComplete(task) },
                        onEdit = { onEditTask(task) },
                        onSnooze = { onSnoozeTask(task) },
                        onDelete = { onDeleteTask(task) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TimeBlockHeader(title: String, icon: ImageVector, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold
        )
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
    }
}
