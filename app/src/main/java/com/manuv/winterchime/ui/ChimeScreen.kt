package com.manuv.winterchime.ui

import android.Manifest
import android.app.TimePickerDialog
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.manuv.winterchime.alarm.ChimeScheduler
import com.manuv.winterchime.audio.ChimePlayer
import com.manuv.winterchime.data.ChimePreferences
import com.manuv.winterchime.data.ChimeSettings
import com.manuv.winterchime.data.ChimeSound
import com.manuv.winterchime.data.OutputMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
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
    var showTimingInfo by remember { mutableStateOf(false) }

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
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
                        text = when {
                            settings.isActive && settings.isQuietSleeping ->
                                "Quiet Hours · ${formatInterval(settings.intervalMinutes)}"
                            settings.isActive ->
                                "Active · Every ${formatInterval(settings.intervalMinutes)}"
                            else ->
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

                    val isClockAligned = settings.alignToClock
                    val showHoursUnit = remainingMs >= 3_600_000L

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    ) {
                        Text(
                            text = if (settings.isActive && settings.isQuietSleeping) {
                                "QUIET HOURS"
                            } else {
                                "NEXT CHIME"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            letterSpacing = 1.2.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = formatCountdown(remainingMs),
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Light,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = if (showHoursUnit) "hr : min : sec" else "min : sec",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        if (settings.isActive && settings.nextChimeEpochMs > 0L) {
                            Text(
                                text = if (settings.isQuietSleeping) {
                                    "Next chime"
                                } else {
                                    "at ${formatClockTime(settings.nextChimeEpochMs)}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (settings.isQuietSleeping) {
                                    "at ${formatClockTime(settings.nextChimeEpochMs)}"
                                } else if (isClockAligned) {
                                    "With Clock"
                                } else {
                                    "From Now"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Text(
                                text = "Paused",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Primary Start / Pause Action + From Now / With Clock Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (settings.isActive) {
                    FilledTonalButton(
                        onClick = {
                            scope.launch { ChimeScheduler.cancel(context) }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        Text(
                            text = "Pause Chimes",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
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
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Text(
                            text = "Start Chimes",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.height(52.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TimingModeButton(
                            label = "From Now",
                            selected = !settings.alignToClock,
                            enabled = true,
                            onClick = {
                                scope.launch {
                                    prefs.setAlignToClock(false)
                                    if (settings.isActive) {
                                        ChimeScheduler.scheduleNext(context, settings.intervalMinutes)
                                    }
                                }
                            }
                        )
                        TimingModeButton(
                            label = "With Clock",
                            selected = settings.alignToClock,
                            enabled = true,
                            onClick = {
                                scope.launch {
                                    prefs.setAlignToClock(true)
                                    if (settings.isActive) {
                                        ChimeScheduler.scheduleNext(context, settings.intervalMinutes)
                                    }
                                }
                            }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    text = "How timing works ⓘ",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clickable { showTimingInfo = true }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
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
                                    label = "Hours (0–23)",
                                    value = customHours,
                                    minValue = 0,
                                    maxValue = 23,
                                    modifier = Modifier.weight(1f),
                                    onValueChange = { nextHours ->
                                        customHours = nextHours
                                        if (customHours == 0 && customMins == 0) {
                                            customMins = 1
                                        }
                                        applyCustom(customHours, customMins, settings.isActive, prefs, context, scope)
                                    },
                                    onDecrement = {
                                        if (customHours > 0) {
                                            customHours--
                                            if (customHours == 0 && customMins == 0) {
                                                customMins = 1
                                            }
                                            applyCustom(customHours, customMins, settings.isActive, prefs, context, scope)
                                        }
                                    },
                                    onIncrement = {
                                        if (customHours < 23) {
                                            customHours++
                                            applyCustom(customHours, customMins, settings.isActive, prefs, context, scope)
                                        }
                                    }
                                )
                                val minMins = if (customHours == 0) 1 else 0
                                StepperBox(
                                    label = "Minutes ($minMins–59)",
                                    value = customMins,
                                    minValue = minMins,
                                    maxValue = 59,
                                    modifier = Modifier.weight(1f),
                                    onValueChange = { nextMins ->
                                        customMins = nextMins
                                        applyCustom(customHours, customMins, settings.isActive, prefs, context, scope)
                                    },
                                    onDecrement = {
                                        customMins = stepMinutesDown(customMins, minMins)
                                        applyCustom(customHours, customMins, settings.isActive, prefs, context, scope)
                                    },
                                    onIncrement = {
                                        customMins = stepMinutesUp(customMins)
                                        applyCustom(customHours, customMins, settings.isActive, prefs, context, scope)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Quiet Hours (Collapsible Card)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Quiet Hours",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (settings.quietHoursEnabled) {
                                    "Silent ${formatMinuteOfDay(settings.quietStartMinuteOfDay)} – ${formatMinuteOfDay(settings.quietEndMinuteOfDay)}"
                                } else {
                                    "Off · Chimes ring anytime"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.quietHoursEnabled,
                            onCheckedChange = { enabled ->
                                scope.launch {
                                    prefs.setQuietHoursEnabled(enabled)
                                    if (settings.isActive) {
                                        ChimeScheduler.scheduleNext(context, settings.intervalMinutes)
                                    }
                                }
                            }
                        )
                    }

                    AnimatedVisibility(visible = settings.quietHoursEnabled) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val h = settings.quietStartMinuteOfDay / 60
                                    val m = settings.quietStartMinuteOfDay % 60
                                    TimePickerDialog(
                                        context,
                                        { _, hour, minute ->
                                            scope.launch {
                                                prefs.setQuietStartMinuteOfDay(hour * 60 + minute)
                                                if (settings.isActive) {
                                                    ChimeScheduler.scheduleNext(context, settings.intervalMinutes)
                                                }
                                            }
                                        },
                                        h,
                                        m,
                                        false
                                    ).show()
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Text(
                                    text = "Start: ${formatMinuteOfDay(settings.quietStartMinuteOfDay)}",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    val h = settings.quietEndMinuteOfDay / 60
                                    val m = settings.quietEndMinuteOfDay % 60
                                    TimePickerDialog(
                                        context,
                                        { _, hour, minute ->
                                            scope.launch {
                                                prefs.setQuietEndMinuteOfDay(hour * 60 + minute)
                                                if (settings.isActive) {
                                                    ChimeScheduler.scheduleNext(context, settings.intervalMinutes)
                                                }
                                            }
                                        },
                                        h,
                                        m,
                                        false
                                    ).show()
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Text(
                                    text = "End: ${formatMinuteOfDay(settings.quietEndMinuteOfDay)}",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            }

            // Feedback Mode & Sound Selector
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Feedback & Sound",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(
                        onClick = {
                            scope.launch(Dispatchers.IO) {
                                ChimePlayer.playFeedback(context, settings.chimeSound, settings.outputMode)
                            }
                        }
                    ) {
                        Text(
                            if (settings.outputMode == OutputMode.HAPTIC_ONLY) {
                                "Test Vibration"
                            } else {
                                "Test Selected ♪"
                            }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutputMode.entries.forEach { mode ->
                        val selected = settings.outputMode == mode
                        val weight = when (mode) {
                            OutputMode.SOUND -> 0.85f
                            OutputMode.SOUND_AND_HAPTIC -> 1.35f
                            OutputMode.HAPTIC_ONLY -> 1.1f
                        }
                        IntervalPill(
                            label = mode.label,
                            selected = selected,
                            compactText = true,
                            modifier = Modifier.weight(weight),
                            onClick = {
                                scope.launch {
                                    prefs.setOutputMode(mode)
                                }
                                scope.launch(Dispatchers.IO) {
                                    ChimePlayer.playFeedback(context, settings.chimeSound, mode)
                                }
                            }
                        )
                    }
                }

                val isHapticOnly = settings.outputMode == OutputMode.HAPTIC_ONLY
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.alpha(if (isHapticOnly) 0.5f else 1f)
                ) {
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
                                            nextChimeEpochMs = settings.nextChimeEpochMs,
                                            isQuietSleeping = settings.isQuietSleeping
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

    if (showTimingInfo) {
        AlertDialog(
            onDismissRequest = { showTimingInfo = false },
            title = {
                Text(
                    text = "How Chime Timing Works",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "• From Now: Counts your exact interval starting from the moment you tap Start Chimes (e.g., 20m from 9:09 am chimes at 9:29 am, 9:49 am, …).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "• With Clock: Anchors your interval to 12:00 am (00:00) on the clock (e.g., 30m chimes at :00 and :30; 5h 59m chimes at 5:59 am, 11:58 am, …). The first countdown may be shorter so it lands on the next clock boundary.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showTimingInfo = false }) {
                    Text("Got it")
                }
            }
        )
    }
}

@Composable
private fun TimingModeButton(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxHeight()
            .alpha(if (enabled) 1f else 0.4f),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            androidx.compose.ui.graphics.Color.Transparent
        }
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1
            )
        }
    }
}

@Composable
private fun IntervalPill(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    compactText: Boolean = false,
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
        Box(
            modifier = Modifier.padding(horizontal = if (compactText) 6.dp else 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = if (compactText) {
                    MaterialTheme.typography.labelMedium
                } else {
                    MaterialTheme.typography.labelLarge
                },
                maxLines = 1,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun StepperBox(
    label: String,
    value: Int,
    minValue: Int,
    maxValue: Int,
    modifier: Modifier = Modifier,
    onValueChange: (Int) -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit
) {
    var textValue by remember(value) { mutableStateOf(value.toString()) }
    var isFocused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    fun commitTypedValue() {
        val parsed = textValue.toIntOrNull() ?: value
        val clamped = parsed.coerceIn(minValue, maxValue)
        textValue = clamped.toString()
        if (clamped != value) {
            onValueChange(clamped)
        }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(
                1.dp,
                if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        focusManager.clearFocus()
                        onDecrement()
                    },
                    modifier = Modifier.width(38.dp)
                ) {
                    Text("−", fontSize = 16.sp)
                }
                BasicTextField(
                    value = textValue,
                    onValueChange = { raw ->
                        val digits = raw.filter(Char::isDigit).take(2)
                        textValue = digits
                        val parsed = digits.toIntOrNull()
                        if (parsed != null && parsed in minValue..maxValue) {
                            onValueChange(parsed)
                        }
                    },
                    singleLine = true,
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            commitTypedValue()
                            focusManager.clearFocus()
                        }
                    ),
                    textStyle = TextStyle(
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { state ->
                            if (isFocused && !state.isFocused) {
                                commitTypedValue()
                            }
                            isFocused = state.isFocused
                        }
                )
                TextButton(
                    onClick = {
                        focusManager.clearFocus()
                        onIncrement()
                    },
                    modifier = Modifier.width(38.dp)
                ) {
                    Text("+", fontSize = 16.sp)
                }
            }
        }
    }
}

private fun stepMinutesUp(current: Int): Int {
    if (current < 5) return 5
    if (current < 55) return ((current / 5) + 1) * 5
    return 59
}

private fun stepMinutesDown(current: Int, minMins: Int): Int {
    if (current > 55) return 55
    if (current > 5) return (((current - 1) / 5) * 5).coerceAtLeast(minMins)
    return minMins
}

private fun applyCustom(
    hours: Int,
    mins: Int,
    isActive: Boolean,
    prefs: ChimePreferences,
    context: android.content.Context,
    scope: kotlinx.coroutines.CoroutineScope
) {
    val total = (hours * 60 + mins).coerceIn(1, 23 * 60 + 59)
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

private fun formatMinuteOfDay(minuteOfDay: Int): String {
    val cal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, (minuteOfDay / 60).coerceIn(0, 23))
        set(Calendar.MINUTE, (minuteOfDay % 60).coerceIn(0, 59))
    }
    return SimpleDateFormat("h:mm a", Locale.getDefault()).format(cal.time)
}
