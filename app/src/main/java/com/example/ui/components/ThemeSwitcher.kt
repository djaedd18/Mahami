package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppThemeMode

/**
 * Smooth animated cycling button: SYSTEM -> LIGHT -> DARK -> SYSTEM.
 */
@Composable
fun ThemeToggleIconButton(
    themeMode: AppThemeMode,
    onCycleTheme: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rotation by animateFloatAsState(
        targetValue = when (themeMode) {
            AppThemeMode.SYSTEM -> 0f
            AppThemeMode.LIGHT -> 180f
            AppThemeMode.DARK -> 360f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "theme_icon_rotation"
    )
    val bgTint by animateColorAsState(
        targetValue = when (themeMode) {
            AppThemeMode.DARK -> MaterialTheme.colorScheme.secondaryContainer
            AppThemeMode.LIGHT -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
            AppThemeMode.SYSTEM -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = tween(280),
        label = "theme_bg_tint"
    )
    val iconTint by animateColorAsState(
        targetValue = when (themeMode) {
            AppThemeMode.DARK -> MaterialTheme.colorScheme.secondary
            AppThemeMode.LIGHT -> MaterialTheme.colorScheme.tertiary
            AppThemeMode.SYSTEM -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(280),
        label = "theme_icon_tint"
    )
    val cdText = stringResource(R.string.cd_theme_toggle)

    IconButton(
        onClick = onCycleTheme,
        modifier = modifier
            .testTag("theme_toggle_button")
            .semantics { contentDescription = "$cdText: ${themeMode.labelAr}" }
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(bgTint),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = themeMode,
                transitionSpec = {
                    (fadeIn(tween(220)) + scaleIn(initialScale = 0.72f)) togetherWith
                        (fadeOut(tween(180)) + scaleOut(targetScale = 0.72f))
                },
                label = "theme_icon_swap"
            ) { mode ->
                val icon = when (mode) {
                    AppThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                    AppThemeMode.LIGHT -> Icons.Rounded.LightMode
                    AppThemeMode.DARK -> Icons.Rounded.DarkMode
                }
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(rotation)
                )
            }
        }
    }
}

/**
 * Full 3-option segmented selector for Auto (System), Light, and Dark modes.
 */
@Composable
fun ThemeModeSegmentedSelector(
    selectedMode: AppThemeMode,
    onSelectMode: (AppThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AppThemeMode.entries.forEach { mode ->
            val isSelected = mode == selectedMode
            val containerColor by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                animationSpec = tween(250),
                label = "seg_bg_${mode.name}"
            )
            val contentColor by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = tween(250),
                label = "seg_fg_${mode.name}"
            )
            val borderColor by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f) else Color.Transparent,
                animationSpec = tween(250),
                label = "seg_border_${mode.name}"
            )
            val icon = when (mode) {
                AppThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                AppThemeMode.LIGHT -> Icons.Rounded.LightMode
                AppThemeMode.DARK -> Icons.Rounded.DarkMode
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(containerColor)
                    .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                    .clickable { onSelectMode(mode) }
                    .testTag("theme_mode_${mode.name.lowercase()}")
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = mode.labelAr,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = contentColor,
                    modifier = Modifier.padding(start = 6.dp),
                    maxLines = 1
                )
            }
        }
    }
}
