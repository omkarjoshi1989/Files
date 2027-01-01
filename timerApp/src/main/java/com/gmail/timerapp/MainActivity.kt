package com.gmail.timerapp

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerLayoutType
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import java.text.DateFormatSymbols
import java.util.Calendar
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

class MainActivity : ComponentActivity() {

    private var hasNotificationPermission by mutableStateOf(true)

    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            hasNotificationPermission = granted
            if (granted) {
                TimerNotificationService.start(this)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        TimerStorage.loadTimer(this)

        hasNotificationPermission = checkNotificationPermission()
        if (hasNotificationPermission) {
            TimerNotificationService.start(this)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            val isRunning by TimerNotificationService.isRunning.collectAsState()
            val activeTimer by TimerStorage.activeSession.collectAsState()
            MaterialTheme {
                TimerAppScreen(
                    hasNotificationPermission = hasNotificationPermission,
                    isNotificationRunning = isRunning,
                    activeTimer = activeTimer,
                    onStartClick = {
                        if (hasNotificationPermission) {
                            TimerNotificationService.start(this)
                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onStopClick = {
                        TimerNotificationService.stop(this)
                    },
                    onStartTimer = { hours, minutes, startHour, startMinute ->
                        val nowMillis = System.currentTimeMillis()
                        val startMillis = resolveStartTimeMillis(nowMillis, startHour, startMinute)
                        val durationMillis = (hours * 3600L + minutes * 60L) * 1000L
                        val endMillis = startMillis + durationMillis
                        TimerStorage.saveTimer(this, startMillis, endMillis)
                        if (hasNotificationPermission) {
                            TimerNotificationService.start(this)
                        }
                    },
                    onClearTimer = {
                        TimerStorage.clearTimer(this)
                        TimerNotificationService.refreshIfRunning(this)
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        hasNotificationPermission = checkNotificationPermission()
        TimerStorage.loadTimer(this)
    }

    private fun checkNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimerAppScreen(
    hasNotificationPermission: Boolean,
    isNotificationRunning: Boolean,
    activeTimer: TimerSession?,
    onStartClick: () -> Unit,
    onStopClick: () -> Unit,
    onStartTimer: (hours: Long, minutes: Long, startHour: Int?, startMinute: Int?) -> Unit,
    onClearTimer: () -> Unit,
    modifier: Modifier = Modifier
) {
    var currentTimeMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var selectedStartHour by rememberSaveable { mutableStateOf<Int?>(null) }
    var selectedStartMinute by rememberSaveable { mutableStateOf<Int?>(null) }
    var showStartTimePicker by remember { mutableStateOf(false) }
    var hoursInput by rememberSaveable { mutableStateOf("") }
    var minutesInput by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(Unit) {
        while (true) {
            val now = System.currentTimeMillis()
            currentTimeMillis = now
            delay((1000L - (now % 1000L)).milliseconds)
        }
    }

    val parsedHours = hoursInput.toLongOrNull() ?: 0L
    val parsedMinutes = minutesInput.toLongOrNull() ?: 0L
    val isDurationValid = parsedHours > 0L || parsedMinutes > 0L
    val isTimerActive = activeTimer != null
    val focusManager = LocalFocusManager.current

    Scaffold(modifier = modifier.fillMaxSize()) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            verticalArrangement = Arrangement.Top,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = formatClockTime(currentTimeMillis),
                style = MaterialTheme.typography.displayMedium
            )
            if (!hasNotificationPermission) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.timer_notification_permission_needed),
                    style = MaterialTheme.typography.bodyMedium
                )
            } else if (!isNotificationRunning) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.timer_notification_inactive),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
            when {
                !hasNotificationPermission -> {
                    Button(onClick = onStartClick) {
                        Text(text = stringResource(R.string.timer_grant_permission))
                    }
                }
                isNotificationRunning -> {
                    Button(onClick = onStopClick) {
                        Text(text = stringResource(R.string.timer_stop_notification))
                    }
                }
                else -> {
                    Button(onClick = onStartClick) {
                        Text(text = stringResource(R.string.timer_start_notification))
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            Text(
                text = stringResource(R.string.timer_start_time_section_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(4.dp))
            val openStartTimePicker = {
                focusManager.clearFocus()
                showStartTimePicker = true
            }
            val startAmPm = selectedStartHour?.let(::formatAmPmLabel)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StartTimePickerField(
                    value = selectedStartHour?.let(::formatHour12).orEmpty(),
                    label = stringResource(R.string.timer_start_hour_label),
                    trailingText = startAmPm,
                    enabled = !isTimerActive,
                    onOpenPicker = openStartTimePicker,
                    modifier = Modifier.weight(1f)
                )
                StartTimePickerField(
                    value = if (selectedStartHour != null) {
                        String.format(Locale.getDefault(), "%02d", selectedStartMinute ?: 0)
                    } else {
                        ""
                    },
                    label = stringResource(R.string.timer_start_minute_label),
                    trailingText = null,
                    enabled = !isTimerActive,
                    onOpenPicker = openStartTimePicker,
                    modifier = Modifier.weight(1f)
                )
                if (selectedStartHour != null) {
                    TextButton(
                        onClick = {
                            selectedStartHour = null
                            selectedStartMinute = null
                        },
                        enabled = !isTimerActive
                    ) {
                        Text(text = stringResource(R.string.timer_clear_start_time))
                    }
                }
            }
            if (selectedStartHour == null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.timer_pick_start_time),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = stringResource(R.string.timer_duration_section_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = hoursInput,
                    onValueChange = { value ->
                        hoursInput = value.filter { it.isDigit() }
                    },
                    label = { Text(text = stringResource(R.string.timer_hours_label)) },
                    enabled = !isTimerActive,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = minutesInput,
                    onValueChange = { value ->
                        minutesInput = value.filter { it.isDigit() }
                    },
                    label = { Text(text = stringResource(R.string.timer_minutes_label)) },
                    enabled = !isTimerActive,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        focusManager.clearFocus()
                        onStartTimer(
                            parsedHours,
                            parsedMinutes,
                            selectedStartHour,
                            selectedStartMinute
                        )
                        currentTimeMillis = System.currentTimeMillis()
                        selectedStartHour = null
                        selectedStartMinute = null
                        hoursInput = ""
                        minutesInput = ""
                    },
                    enabled = !isTimerActive && isDurationValid,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.timer_start_button),
                        maxLines = 1
                    )
                }
            }

            if (activeTimer != null) {
                val remainingMillis = activeTimer.endTimeMillis - currentTimeMillis
                val isOverdue = remainingMillis <= -1000L

                val remainingLabel = stringResource(R.string.timer_remaining_label)
                val remainingText = formatRemainingTime(remainingMillis)
                val remainingColor = if (isOverdue) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurface
                }

                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = stringResource(
                        R.string.timer_for_format,
                        formatDurationText(activeTimer.endTimeMillis - activeTimer.startTimeMillis)
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(
                        R.string.timer_started_at_format,
                        formatShortClockTime(activeTimer.startTimeMillis)
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(
                        R.string.timer_ending_at_format,
                        formatShortClockTime(activeTimer.endTimeMillis)
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = remainingLabel,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = remainingText,
                    style = MaterialTheme.typography.displayMedium,
                    color = remainingColor,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onClearTimer,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.timer_clear_button),
                        maxLines = 1
                    )
                }
            }
        }
    }

    if (showStartTimePicker) {
        val defaultCal = remember { Calendar.getInstance() }
        val timePickerState = rememberTimePickerState(
            initialHour = selectedStartHour ?: defaultCal.get(Calendar.HOUR_OF_DAY),
            initialMinute = selectedStartMinute ?: defaultCal.get(Calendar.MINUTE),
            is24Hour = false
        )
        StartTimePickerDialog(
            onDismiss = { showStartTimePicker = false },
            onConfirm = {
                selectedStartHour = timePickerState.hour
                selectedStartMinute = timePickerState.minute
                showStartTimePicker = false
            }
        ) {
            TimePicker(
                state = timePickerState,
                layoutType = TimePickerLayoutType.Vertical
            )
        }
    }
}

@Composable
private fun StartTimePickerField(
    value: String,
    label: String,
    trailingText: String?,
    enabled: Boolean,
    onOpenPicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            singleLine = true,
            label = { Text(text = label) },
            trailingIcon = trailingText?.let { amPm ->
                { Text(text = amPm, modifier = Modifier.padding(end = 12.dp)) }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )
        if (enabled) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clickable(onClick = onOpenPicker)
            )
        }
    }
}

@Composable
private fun StartTimePickerDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    content: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.timer_picker_title),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 20.dp)
                )
                content()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(text = stringResource(R.string.timer_picker_cancel))
                    }
                    TextButton(onClick = onConfirm) {
                        Text(text = stringResource(R.string.timer_picker_ok))
                    }
                }
            }
        }
    }
}

private fun formatHour12(hourOfDay: Int): String {
    val hour12 = when (val hour = hourOfDay % 12) {
        0 -> 12
        else -> hour
    }
    return hour12.toString()
}

private fun formatAmPmLabel(hourOfDay: Int): String {
    val symbols = DateFormatSymbols.getInstance(Locale.getDefault()).amPmStrings
    val index = if (hourOfDay < 12) Calendar.AM else Calendar.PM
    return symbols[index]
}

@Preview(showBackground = true)
@Composable
private fun TimerAppScreenPreview() {
    val now = System.currentTimeMillis()
    MaterialTheme {
        TimerAppScreen(
            hasNotificationPermission = true,
            isNotificationRunning = true,
            activeTimer = TimerSession(
                startTimeMillis = now,
                endTimeMillis = now + (6L * 60L + 10L) * 60L * 1000L
            ),
            onStartClick = {},
            onStopClick = {},
            onStartTimer = { _, _, _, _ -> },
            onClearTimer = {}
        )
    }
}
