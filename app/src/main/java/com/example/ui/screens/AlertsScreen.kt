package com.example.ui.screens

import android.Manifest
import android.app.TimePickerDialog
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppThemeMode
import com.example.model.NotificationSettings
import com.example.model.TaskPriority
import com.example.notification.ScheduledReminderPreview
import com.example.notification.SmartNotificationHelper
import com.example.ui.components.MetaChip
import com.example.ui.components.ThemeToggleIconButton
import com.example.util.ArabicDateUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AlertsScreen(
    settings: NotificationSettings,
    upcomingReminders: List<ScheduledReminderPreview>,
    themeMode: AppThemeMode,
    onCycleTheme: () -> Unit,
    onUpdateSettings: ((NotificationSettings) -> NotificationSettings) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var permissionGranted by remember {
        mutableStateOf(SmartNotificationHelper.hasNotificationPermission(context))
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted
        onShowMessage(
            if (granted) "تم تفعيل إذن الإشعارات الذكية بنجاح"
            else "تم رفض الإذن — يمكنك تفعيله لاحقاً من إعدادات الجهاز"
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "نظام الإشعارات الذكية",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "تذكيرات مخصصة حسب الوقت والأولوية",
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

        // Visual hero banner
        item(key = "banner") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(156.dp)
                    .clip(RoundedCornerShape(24.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_smart_alerts_banner_1797772669326),
                    contentDescription = stringResource(R.string.cd_alerts_banner),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xCC0F172A),
                                    Color(0x550F172A),
                                    Color.Transparent
                                )
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column(
                        modifier = Modifier.align(Alignment.CenterStart),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (permissionGranted) Color(0xFF10B981).copy(alpha = 0.25f)
                            else Color(0xFFF59E0B).copy(alpha = 0.30f)
                        ) {
                            Text(
                                text = if (permissionGranted) "المحرك الذكي نشط" else "يتطلب إذن الإشعارات",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            text = "${upcomingReminders.size} تذكيرات مجدولة الآن",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (settings.quietHoursEnabled) {
                                "ساعات الهدوء: ${ArabicDateUtils.formatHourMinuteAr(settings.quietStartHour.toInt(), 0)} – ${ArabicDateUtils.formatHourMinuteAr(settings.quietEndHour.toInt(), 0)}"
                            } else {
                                "التنبيهات متاحة طوال اليوم"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                }
            }
        }

        // Permission prompt + instant test button
        item(key = "actions") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!permissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("grant_notification_permission_button")
                    ) {
                        Icon(imageVector = Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("تفعيل الإشعارات")
                    }
                }
                OutlinedButton(
                    onClick = {
                        if (!permissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            SmartNotificationHelper.sendTestSmartNotification(
                                context = context,
                                snoozeMinutes = settings.autoSnoozeMinutes.toInt()
                            )
                            onShowMessage("تم إرسال إشعار تجريبي بأزرار الإنجاز والتأجيل")
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("send_test_notification_button")
                ) {
                    Icon(imageVector = Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("إشعار تجريبي")
                }
            }
        }

        // Priority-based smart rules breakdown
        item(key = "priority_matrix") {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PriorityHigh,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "سلوك التذكير حسب الأولوية",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    PriorityRuleRow(
                        priority = TaskPriority.URGENT,
                        description = "يتجاوز ساعات الهدوء • صوت واهتزاز قوي • متابعة تلقائية عند التأخر"
                    )
                    PriorityRuleRow(
                        priority = TaskPriority.HIGH,
                        description = "قناة أولوية عالية • تنبيه مبكر • تذكير متابعة لطيف عند التفعيل"
                    )
                    PriorityRuleRow(
                        priority = TaskPriority.MEDIUM,
                        description = "يحترم ساعات الهدوء ويُؤجَّل إلى الصباح التالي تلقائياً"
                    )
                    PriorityRuleRow(
                        priority = TaskPriority.LOW,
                        description = "إشعار هادئ بدون إزعاج ومناسب للمهام المرنة"
                    )
                }
            }
        }

        // Daily digests & smart controls
        item(key = "smart_rules") {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "قواعد الجدولة الذكية",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    SmartToggleRow(
                        icon = Icons.Rounded.WbTwilight,
                        title = "الملخص الصباحي",
                        subtitle = "ملخص مهامك اليوم في الساعة ${ArabicDateUtils.formatHourMinuteAr(settings.morningDigestHour.toInt(), settings.morningDigestMinute.toInt())}",
                        checked = settings.morningDigestEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateSettings { it.copy(morningDigestEnabled = enabled) }
                        },
                        onClickRow = {
                            TimePickerDialog(
                                context,
                                { _, h, m ->
                                    onUpdateSettings {
                                        it.copy(morningDigestHour = h.toLong(), morningDigestMinute = m.toLong())
                                    }
                                },
                                settings.morningDigestHour.toInt(),
                                settings.morningDigestMinute.toInt(),
                                false
                            ).show()
                        }
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    SmartToggleRow(
                        icon = Icons.Rounded.WbSunny,
                        title = "مراجعة المساء",
                        subtitle = "مراجعة الإنجاز والتحضير للغد الساعة ${ArabicDateUtils.formatHourMinuteAr(settings.eveningReviewHour.toInt(), settings.eveningReviewMinute.toInt())}",
                        checked = settings.eveningReviewEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateSettings { it.copy(eveningReviewEnabled = enabled) }
                        },
                        onClickRow = {
                            TimePickerDialog(
                                context,
                                { _, h, m ->
                                    onUpdateSettings {
                                        it.copy(eveningReviewHour = h.toLong(), eveningReviewMinute = m.toLong())
                                    }
                                },
                                settings.eveningReviewHour.toInt(),
                                settings.eveningReviewMinute.toInt(),
                                false
                            ).show()
                        }
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    SmartToggleRow(
                        icon = Icons.Rounded.Bedtime,
                        title = "ساعات الهدوء",
                        subtitle = "تأجيل التنبيهات غير العاجلة (${ArabicDateUtils.formatHourMinuteAr(settings.quietStartHour.toInt(), 0)} – ${ArabicDateUtils.formatHourMinuteAr(settings.quietEndHour.toInt(), 0)})",
                        checked = settings.quietHoursEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateSettings { it.copy(quietHoursEnabled = enabled) }
                        }
                    )

                    if (settings.quietHoursEnabled) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    TimePickerDialog(
                                        context,
                                        { _, h, _ -> onUpdateSettings { it.copy(quietStartHour = h.toLong()) } },
                                        settings.quietStartHour.toInt(),
                                        0,
                                        false
                                    ).show()
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("يبدأ: ${ArabicDateUtils.formatHourMinuteAr(settings.quietStartHour.toInt(), 0)}")
                            }
                            OutlinedButton(
                                onClick = {
                                    TimePickerDialog(
                                        context,
                                        { _, h, _ -> onUpdateSettings { it.copy(quietEndHour = h.toLong()) } },
                                        settings.quietEndHour.toInt(),
                                        0,
                                        false
                                    ).show()
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("ينتهي: ${ArabicDateUtils.formatHourMinuteAr(settings.quietEndHour.toInt(), 0)}")
                            }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    SmartToggleRow(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "التصعيد الذكي للمتأخر",
                        subtitle = "تذكير متابعة لطيف للمهام المهمة التي لم تُنجَز",
                        checked = settings.smartOverdueEscalation,
                        onCheckedChange = { enabled ->
                            onUpdateSettings { it.copy(smartOverdueEscalation = enabled) }
                        }
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    Text(
                        text = "مدة التأجيل الافتراضية",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(10L, 15L, 30L, 60L).forEach { mins ->
                            FilterChip(
                                selected = settings.autoSnoozeMinutes == mins,
                                onClick = { onUpdateSettings { it.copy(autoSnoozeMinutes = mins) } },
                                label = { Text("$mins دقيقة") }
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    SmartToggleRow(
                        icon = Icons.Rounded.VolumeUp,
                        title = "الصوت",
                        subtitle = "تشغيل نغمة التنبيه للمهام المجدولة",
                        checked = settings.soundEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateSettings { it.copy(soundEnabled = enabled) }
                        }
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    SmartToggleRow(
                        icon = Icons.Rounded.Vibration,
                        title = "الاهتزاز",
                        subtitle = "نمط اهتزاز مميز للمهام العاجلة",
                        checked = settings.vibrationEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateSettings { it.copy(vibrationEnabled = enabled) }
                        }
                    )
                }
            }
        }

        // Upcoming Smart Reminder Queue
        item(key = "queue_header") {
            Text(
                text = "قائمة التذكيرات القادمة",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold
            )
        }

        if (upcomingReminders.isEmpty()) {
            item(key = "queue_empty") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsPaused,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "لا توجد تذكيرات قادمة مجدولة حالياً. فعّل التذكير عند إضافة مهمة جديدة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(upcomingReminders, key = { it.taskId }) { item ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(item.priority.color)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MetaChip(
                                    text = ArabicDateUtils.formatRelativeDue(item.effectiveTriggerMillis),
                                    icon = Icons.Rounded.Schedule,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (item.deferredByQuietHours) {
                                    MetaChip(
                                        text = "أُجّلت لانتهاء الهدوء",
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PriorityRuleRow(priority: TaskPriority, description: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = priority.color.copy(alpha = 0.16f)
        ) {
            Text(
                text = priority.labelAr,
                style = MaterialTheme.typography.labelSmall,
                color = priority.color,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SmartToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onClickRow: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClickRow != null) Modifier.clickable { onClickRow() } else Modifier
            )
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
