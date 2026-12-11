package com.manuv.winterchime.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.manuv.winterchime.alarm.ChimeScheduler
import com.manuv.winterchime.audio.ChimePlayer
import com.manuv.winterchime.data.ChimePreferences
import com.manuv.winterchime.data.ChimeSettings
import com.manuv.winterchime.data.ChimeSound
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChimeScreen(
    settings: ChimeSettings,
    prefs: ChimePreferences
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(settings.isActive, settings.nextChimeEpochMs) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    var hasExactAlarm by remember { mutableStateOf(ChimeScheduler.canScheduleExact(context)) }
    var hasNotificationPerm by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPerm = granted
    }

    // Re-check exact alarm permission periodically when returning from Settings
    LaunchedEffect(nowMs) {
        hasExactAlarm = ChimeScheduler.canScheduleExact(context)
    }

    var customHours by remember(settings.intervalMinutes) {
        mutableIntStateOf(settings.intervalMinutes / 60)
    }
    var customMins by remember(settings.intervalMinutes) {
        mutableIntStateOf(settings.intervalMinutes % 60)
    }

    val totalDurationMs = settings.intervalMinutes * 60_000L
    val remainingMs = if (settings.isActive && settings.nextChimeEpochMs > nowMs) {
        settings.nextChimeEpochMs - nowMs
    } else if (settings.isActive) {
        0L
    } else {
        totalDurationMs
    }

    val rawProgress = if (totalDurationMs > 0 && settings.isActive) {
        1f - (remainingMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 450),
        label = "ringProgress"
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "WINTER CHIME",
                        style = MaterialTheme.typography.labelMedium,
                        letterSpacing = 1.6.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (settings.isActive) {
                            "Active · Every ${formatInterval(settings.intervalMinutes)}"
                        } else {
                            "Paused · ${formatInterval(settings.intervalMinutes)}"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        FilterChip(
                            selected = settings.useDynamicColor,
                            onClick = {
                                scope.launch { prefs.toggleDynamicColor(settings.useDynamicColor) }
                            },
                            label = {
                                Text(
                                    text = if (settings.useDynamicColor) "Wallpaper" else "Pastel",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            scope.launch { prefs.cycleThemeMode(settings.themeMode) }
                        },
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            horizontal = 12.dp,
                            vertical = 6.dp
                        )
                    ) {
                        Text(
                            text = settings.themeMode.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }

            // Optional Permission Helper Banner
            if (!hasExactAlarm || !hasNotificationPerm) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Ensure reliable background chimes",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!hasExactAlarm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                TextButton(
                                    onClick = {
                                        val intent = Intent(
                                            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                            Uri.parse("package:${context.packageName}")
                                        )
                                        context.startActivity(intent)
                                    }
                                ) {
                                    Text("Allow Exact Alarms")
                                }
                            }
                            if (!hasNotificationPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                TextButton(
                                    onClick = {
                                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                ) {
                                    Text("Allow Notifications")
                                }
                            }
                        }
                    }
                }
            }

            // Hero Countdown Ring
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                val trackColor = MaterialTheme.colorScheme.outlineVariant
                val accentColor = MaterialTheme.colorScheme.primary

                Box(
                    modifier = Modifier.size(204.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 8.dp.toPx()
                        drawArc(
                            color = trackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = accentColor,
                            startAngle = -90f,
                            sweepAngle = 360f * animatedProgress,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "NEXT CHIME",
                            style = MaterialTheme.typography.labelSmall,
                            letterSpacing = 1.2.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = formatCountdown(remainingMs),
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Light,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (settings.isActive && settings.nextChimeEpochMs > 0L) {
                                "at ${formatClockTime(settings.nextChimeEpochMs)}"
                            } else {
                                "Paused"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Primary Start / Pause Action right under the timer circle
            if (settings.isActive) {
                FilledTonalButton(
                    onClick = {
                        scope.launch { ChimeScheduler.cancel(context) }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Text(
                        text = "Pause Chimes",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            } else {
                Button(
                    onClick = {
                        scope.launch {
                            ChimeScheduler.scheduleNext(context, settings.intervalMinutes)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(
                        text = "Start Chimes",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Interval Presets
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Chime Interval",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val presets = listOf(20 to "20m", 30 to "30m", 60 to "1h")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.forEach { (mins, label) ->
                        val selected = !settings.isCustomInterval && settings.intervalMinutes == mins
                        IntervalPill(
                            label = label,
                            selected = selected,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                scope.launch {
                                    prefs.setInterval(mins, isCustom = false)
                                    if (settings.isActive) {
                                        ChimeScheduler.scheduleNext(context, mins)
                                    }
                                }
                            }
                        )
                    }
                    IntervalPill(
                        label = "Custom",
                        selected = settings.isCustomInterval,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            scope.launch {
                                prefs.setInterval(settings.intervalMinutes, isCustom = true)
                            }
                        }
                    )
                }

                AnimatedVisibility(visible = settings.isCustomInterval) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Custom interval",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = formatInterval((customHours * 60 + customMins).coerceAtLeast(1)),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                StepperBox(
                                    label = "Hours",
                                    value = customHours,
                                    modifier = Modifier.weight(1f),
                                    onDecrement = {
                                        if (customHours > 0) {
                                            customHours--
                                            applyCustom(customHours, customMins, settings.isActive, prefs, context, scope)
                                        }
                                    },
                                    onIncrement = {
                                        if (customHours < 24) {
                                            customHours++
                                            applyCustom(customHours, customMins, settings.isActive, prefs, context, scope)
                                        }
                                    }
                                )
                                StepperBox(
                                    label = "Minutes",
                                    value = customMins,
                                    modifier = Modifier.weight(1f),
                                    onDecrement = {
                                        if (customMins >= 5) {
                                            customMins -= 5
                                        } else if (customMins > 1) {
                                            customMins = 1
                                        } else if (customHours > 0) {
                                            customMins = 0
                                        }
                                        applyCustom(customHours, customMins, settings.isActive, prefs, context, scope)
                                    },
                                    onIncrement = {
                                        customMins = if (customMins + 5 <= 55) customMins + 5 else 59
                                        applyCustom(customHours, customMins, settings.isActive, prefs, context, scope)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Sound Selector (All 3 Chimes)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Chime Sound",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(
                        onClick = {
                            scope.launch(Dispatchers.IO) {
                                ChimePlayer.play(context, settings.chimeSound)
                            }
                        }
                    ) {
                        Text("Test Selected ♪")
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChimeSound.entries.forEach { sound ->
                        val selected = settings.chimeSound == sound
                        Surface(
                            onClick = {
                                scope.launch {
                                    prefs.setChimeSound(sound)
                                    if (settings.isActive && settings.nextChimeEpochMs > 0L) {
                                        ChimeScheduler.showOngoingCountdownNotification(
                                            context = context,
                                            sound = sound,
                                            intervalMinutes = settings.intervalMinutes,
                                            nextChimeEpochMs = settings.nextChimeEpochMs
                                        )
                                    }
                                }
                                scope.launch(Dispatchers.IO) { ChimePlayer.play(context, sound) }
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = sound.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    Text(
                                        text = sound.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                                Text(
                                    text = if (selected) "Selected ♪" else "Preview ♪",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                )
                            }
                        }
                    }
                }
            }

        }
    }
}

@Composable
private fun IntervalPill(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(44.dp),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun StepperBox(
    label: String,
    value: Int,
    modifier: Modifier = Modifier,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDecrement, modifier = Modifier.width(38.dp)) {
                    Text("−", fontSize = 16.sp)
                }
                Text(
                    text = value.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                TextButton(onClick = onIncrement, modifier = Modifier.width(38.dp)) {
                    Text("+", fontSize = 16.sp)
                }
            }
        }
    }
}

private fun applyCustom(
    hours: Int,
    mins: Int,
    isActive: Boolean,
    prefs: ChimePreferences,
    context: android.content.Context,
    scope: kotlinx.coroutines.CoroutineScope
) {
    val total = (hours * 60 + mins).coerceIn(1, 24 * 60)
    scope.launch {
        prefs.setInterval(total, isCustom = true)
        if (isActive) {
            ChimeScheduler.scheduleNext(context, total)
        }
    }
}

private fun formatInterval(mins: Int): String {
    if (mins >= 60 && mins % 60 == 0) {
        val h = mins / 60
        return if (h == 1) "1 hr" else "$h hrs"
    }
    if (mins > 60) {
        return "${mins / 60}h ${mins % 60}m"
    }
    return "$mins min"
}

private fun formatCountdown(remainingMs: Long): String {
    val totalSec = (remainingMs / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600
    val mins = (totalSec % 3600) / 60
    val secs = totalSec % 60
    return if (hrs > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

private fun formatClockTime(epochMs: Long): String {
    return SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(epochMs))
}
