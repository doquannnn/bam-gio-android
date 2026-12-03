package com.doquan.bamgio.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.doquan.bamgio.model.WorkoutConfig
import com.doquan.bamgio.model.WorkoutPhaseKind
import com.doquan.bamgio.model.workoutTime
import com.doquan.bamgio.ui.components.BamGroup
import com.doquan.bamgio.ui.components.BamMetricTile
import com.doquan.bamgio.ui.components.BamNotice
import com.doquan.bamgio.ui.components.BamNumberStepper
import com.doquan.bamgio.ui.components.BamFieldRow
import com.doquan.bamgio.ui.components.BamPhaseLegend
import com.doquan.bamgio.ui.components.BamPhaseTimeline
import com.doquan.bamgio.ui.components.BamPrimaryButton
import com.doquan.bamgio.ui.components.BamScreenContent
import com.doquan.bamgio.ui.components.BamSwitchRow
import com.doquan.bamgio.ui.components.TickMuteButton
import com.doquan.bamgio.ui.components.TickVolumeRow
import com.doquan.bamgio.ui.components.isLargeFontScale
import com.doquan.bamgio.ui.theme.Bam
import com.doquan.bamgio.ui.theme.BamNumbers
import com.doquan.bamgio.ui.theme.BamSpace
import com.doquan.bamgio.ui.theme.BamTheme

/** Thông báo trạng thái hiển thị dưới nội dung (quyền Health Connect, thông báo, âm thanh). */
data class WorkoutNotice(
    val message: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
)

/** Màn hình Cài đặt. Chỉ đọc giá trị và gọi callback; BamGioRoot nối với WorkoutStore. */
@Composable
fun SettingsScreen(
    config: WorkoutConfig,
    tickVolume: Float,
    keepScreenAwake: Boolean,
    saveToHealth: Boolean,
    onConfigChange: (WorkoutConfig) -> Unit,
    onTickVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onKeepScreenAwakeChange: (Boolean) -> Unit,
    onSaveToHealthChange: (Boolean) -> Unit,
    onStart: () -> Unit,
    notices: List<WorkoutNotice> = emptyList(),
    busy: Boolean = false,
) {
    val focus = LocalFocusManager.current
    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
        // Thanh trạng thái phủ nền surface; nội dung cuộn không lấn xuống dưới giờ/pin.
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
            ) {
                BamScreenContent(Modifier.padding(top = BamSpace.s6, bottom = BamSpace.s6)) {
                    Header(tickVolume, onToggleMute)
                    Metrics(config)
                    BamGroup("Count") {
                        SettingField.entries.take(2).forEach { field -> row { StepperRow(field, config, onConfigChange) } }
                    }
                    BamGroup("Time", note = "In seconds · +/− changes by 5 seconds") {
                        SettingField.entries.drop(2).forEach { field -> row { StepperRow(field, config, onConfigChange) } }
                    }
                    BamGroup("Device") {
                        row { TickVolumeRow(tickVolume, onTickVolumeChange) }
                        row {
                            BamSwitchRow("Keep screen on", "While a workout runs with the app open",
                                keepScreenAwake, "Keep screen on during workouts", onKeepScreenAwakeChange)
                        }
                        row {
                            BamSwitchRow(
                                "Save to Health Connect",
                                if (saveToHealth) "Saves each workout; only asks to write exercise."
                                else "Workouts aren’t saved.",
                                saveToHealth, "Save workouts to Health Connect", onSaveToHealthChange,
                            )
                        }
                    }
                    BamGroup("Workout structure") {
                        row {
                            Column(Modifier.padding(vertical = BamSpace.s4), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                BamPhaseTimeline(config.phases)
                                BamPhaseLegend()
                                Text(config.structureDescription, style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    Column(Modifier.padding(top = BamSpace.s6), verticalArrangement = Arrangement.spacedBy(BamSpace.s3)) {
                        notices.forEach { BamNotice(it.message, it.icon, actionLabel = it.actionLabel, onAction = it.onAction) }
                        Row(horizontalArrangement = Arrangement.spacedBy(BamSpace.s2)) {
                            Icon(Icons.Rounded.Notifications, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            Text("Follow reps, sets and phase time from the notification, right on the Lock Screen.",
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            // Thanh nút dưới: nền surface liền với nội dung (Google Health không dùng kính/bóng).
            Surface(color = MaterialTheme.colorScheme.surface) {
                BamScreenContent(Modifier.navigationBarsPadding().padding(vertical = BamSpace.s3)) {
                    BamPrimaryButton(
                        "Start",
                        onClick = { focus.clearFocus(); onStart() },
                        icon = Icons.Rounded.PlayArrow,
                        enabled = !busy,
                        modifier = Modifier.testTag("start"),
                    )
                }
            }
        }
    }
}

@Composable
private fun Header(tickVolume: Float, onToggleMute: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = BamSpace.s6)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Workout Timer", style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.semantics { heading() })
            Text("One workout, at your own pace.", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TickMuteButton(tickVolume, onToggleMute)
    }
}

@Composable
private fun Metrics(config: WorkoutConfig) {
    val time = @Composable { m: Modifier ->
        BamMetricTile("Total time", workoutTime(config.totalSeconds), Icons.Rounded.Timer, Bam.phases.work, m)
    }
    val sets = @Composable { m: Modifier ->
        BamMetricTile("Total sets", if (config.totalSets == 1) "1 set" else "${config.totalSets} sets",
            Icons.Rounded.FitnessCenter, Bam.phases[WorkoutPhaseKind.RestRep], m, BamNumbers.metricCompact)
    }
    if (isLargeFontScale()) {
        Column(verticalArrangement = Arrangement.spacedBy(BamSpace.s3)) {
            time(Modifier.fillMaxWidth())
            sets(Modifier.fillMaxWidth())
        }
    } else {
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(BamSpace.s3)) {
            time(Modifier.weight(1f).fillMaxHeight())
            sets(Modifier.weight(1f).fillMaxHeight())
        }
    }
    Spacer(Modifier.height(BamSpace.s1))
}

@Composable
private fun StepperRow(field: SettingField, config: WorkoutConfig, onConfigChange: (WorkoutConfig) -> Unit) {
    BamFieldRow(field.title, field.hint) {
        BamNumberStepper(field.title, field.get(config), field.range, field.step) { onConfigChange(field.set(config, it)) }
    }
}

/** Các ô số của màn Cài đặt, cùng nhãn/giới hạn với `FIELDS` + `LIMITS` của PWA. */
enum class SettingField(val title: String, val hint: String, val range: IntRange, val step: Int) {
    Reps("Reps", "Each rep contains several sets", 1..99, 1),
    Sets("Sets per rep", "Work intervals in one rep", 1..99, 1),
    Work("Work per set", "Seconds of work in one set", 1..3599, 5),
    RestSet("Rest between sets", "Within the same rep", 0..3599, 5),
    RestRep("Rest between reps", "After all sets of a rep", 0..3599, 5),
    Prep("Get ready", "Countdown before the first set", 0..300, 5);

    fun get(c: WorkoutConfig) = when (this) {
        Reps -> c.reps; Sets -> c.sets; Work -> c.work; RestSet -> c.restSet; RestRep -> c.restRep; Prep -> c.prep
    }

    fun set(c: WorkoutConfig, v: Int) = when (this) {
        Reps -> c.copy(reps = v); Sets -> c.copy(sets = v); Work -> c.copy(work = v)
        RestSet -> c.copy(restSet = v); RestRep -> c.copy(restRep = v); Prep -> c.copy(prep = v)
    }
}

// MARK: - Preview

@Composable
private fun SettingsPreview(dark: Boolean, notices: List<WorkoutNotice> = emptyList()) {
    BamTheme(darkTheme = dark) {
        SettingsScreen(WorkoutConfig(restRep = 30), 0.45f, true, true, {}, {}, {}, {}, {}, {}, notices)
    }
}

@Preview(name = "Settings · light · 390", widthDp = 390, heightDp = 1400)
@Composable private fun SettingsLight() = SettingsPreview(false)

@Preview(name = "Settings · dark · 390", widthDp = 390, heightDp = 1400)
@Composable private fun SettingsDark() = SettingsPreview(true)

@Preview(name = "Settings · 320 · notice", widthDp = 320, heightDp = 1500)
@Composable private fun SettingsNarrow() =
    SettingsPreview(false, listOf(WorkoutNotice("Health Connect access wasn’t granted.", Icons.Rounded.Notifications)))

@Preview(name = "Settings · font 2x", widthDp = 390, heightDp = 2400, fontScale = 2f)
@Composable private fun SettingsLargeFont() = SettingsPreview(true)
