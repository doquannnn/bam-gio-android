package com.doquan.bamgio.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.TextAutoSize
import com.doquan.bamgio.model.WorkoutConfig
import com.doquan.bamgio.model.WorkoutPhase
import com.doquan.bamgio.model.WorkoutPhaseKind
import com.doquan.bamgio.model.WorkoutSession
import com.doquan.bamgio.model.nextDescription
import com.doquan.bamgio.model.workoutTime
import com.doquan.bamgio.ui.components.BamPhaseBadge
import com.doquan.bamgio.ui.components.BamPhaseTimeline
import com.doquan.bamgio.ui.components.BamPrimaryButton
import com.doquan.bamgio.ui.components.BamProgressRing
import com.doquan.bamgio.ui.components.BamScreenContent
import com.doquan.bamgio.ui.components.BamSessionControl
import com.doquan.bamgio.ui.components.BamStatusPill
import com.doquan.bamgio.ui.components.BamNotice
import com.doquan.bamgio.ui.components.BamTonalButton
import com.doquan.bamgio.ui.components.BamTone
import com.doquan.bamgio.ui.components.TickMuteButton
import com.doquan.bamgio.ui.components.TickVolumeRow
import com.doquan.bamgio.ui.theme.Bam
import com.doquan.bamgio.ui.theme.BamMotion
import com.doquan.bamgio.ui.theme.BamNumbers
import com.doquan.bamgio.ui.theme.BamRadius
import com.doquan.bamgio.ui.theme.BamSpace
import com.doquan.bamgio.ui.theme.BamTheme
import kotlin.math.ceil
import kotlin.math.max

/** Giá trị hiển thị của một thời điểm, tính một lần cho mỗi lần vẽ (WorkoutSnapshot của iOS). */
class WorkoutSnapshot(session: WorkoutSession, nowMs: Long) {
    val config: WorkoutConfig = session.config
    val phases: List<WorkoutPhase> = config.phases
    val elapsed: Double = session.elapsed(nowMs)
    val remaining: Double = session.remaining(nowMs)
    val phase: WorkoutPhase? = phases.firstOrNull { elapsed < it.end }
    val isPaused: Boolean = session.isPaused
    val isDone: Boolean get() = phase == null
    val kind: WorkoutPhaseKind get() = phase?.kind ?: WorkoutPhaseKind.Work
    val total: Double get() = phases.lastOrNull()?.end ?: 0.0
    val totalFraction: Double get() = if (total > 0) elapsed / total else 0.0
    val phaseFraction: Double
        get() = phase?.let { (elapsed - it.start) / max(0.001, it.duration) } ?: 1.0
    private val phaseSecondsLeft: Int get() = ceil(max(0.0, (phase?.end ?: 0.0) - elapsed)).toInt()
    val countdownHasMinutes: Boolean get() = phaseSecondsLeft >= 60
    val countdownText: String
        get() = if (countdownHasMinutes) workoutTime(phaseSecondsLeft.toDouble()) else phaseSecondsLeft.toString()
    val repSet: String get() = phase?.let { config.repSetDescription(it, phases) } ?: ""
    val nextLine: String? get() = phase?.let { "Next: " + phases.nextDescription(it) }
    val announcement: String
        get() = if (phase == null) "Workout complete" else kind.title + (if (isPaused) ", paused" else "") + ". " + repSet
}

/**
 * Màn hình Đang tập và Hoàn thành (Hoàn thành là một trạng thái của màn này, như PWA).
 * Thời gian luôn tính từ mốc trong [WorkoutSession]; [nowMs] chỉ quyết định lúc vẽ lại.
 */
@Composable
fun WorkoutScreen(
    session: WorkoutSession,
    nowMs: Long,
    tickVolume: Float,
    onTickVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onTogglePause: () -> Unit,
    onSkip: () -> Unit,
    onEnd: (save: Boolean) -> Unit,
    onRestart: () -> Unit,
    onSettings: () -> Unit,
    notices: List<WorkoutNotice> = emptyList(),
    busy: Boolean = false,
    savesWorkout: Boolean = true,
) {
    val s = WorkoutSnapshot(session, nowMs)
    var confirmEnd by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(s.isDone) { if (s.isDone) confirmEnd = false }

    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            val minHeight = maxHeight
            Column(Modifier.verticalScroll(rememberScrollState())) {
                BamScreenContent(Modifier.heightIn(min = minHeight)) {
                    Column(
                        Modifier.heightIn(min = minHeight).padding(top = BamSpace.s4, bottom = 28.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        TopBar(s, tickVolume, onToggleMute)
                        Center(s, session)
                        Bottom(s, tickVolume, onTickVolumeChange, onTogglePause, onSkip, { confirmEnd = true },
                            onRestart, onSettings, notices, busy)
                    }
                }
            }
        }
    }

    if (confirmEnd) {
        EndDialog(savesWorkout, onDismiss = { confirmEnd = false }) { save ->
            confirmEnd = false
            onEnd(save)
        }
    }
}

@Composable
private fun TopBar(s: WorkoutSnapshot, tickVolume: Float, onToggleMute: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = BamSpace.s8)) {
        if (!s.isDone) {
            if (s.isPaused) BamStatusPill("Paused", Icons.Rounded.Pause, BamTone.Info)
            else BamStatusPill("Workout in progress", Icons.Rounded.FitnessCenter)
        }
        Spacer(Modifier.weight(1f))
        TickMuteButton(tickVolume, onToggleMute)
    }
}

@Composable
private fun Center(s: WorkoutSnapshot, session: WorkoutSession) {
    val palette = Bam.phases
    val target = if (s.isDone) palette.work else palette[s.kind]
    val accent by animateColorAsState(target.accent, tween(BamMotion.STATE_MS), label = "accent")
    val container by animateColorAsState(target.container, tween(BamMotion.STATE_MS), label = "container")
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(BamSpace.s6),
        modifier = Modifier.fillMaxWidth()) {
        BamProgressRing(s.phaseFraction, target.copy(accent = accent, container = container)) {
            if (s.isDone) Completion(session) else Running(s)
        }
        s.nextLine?.let {
            Text(it, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun Running(s: WorkoutSnapshot) {
    val c = Bam.phases[s.kind]
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Chỉ vùng này là live region: đọc khi đổi pha/tạm dừng, không đọc từng giây.
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.semantics(mergeDescendants = true) {
                liveRegion = LiveRegionMode.Polite
                contentDescription = s.announcement
            },
        ) {
            AnimatedContent(s.kind, transitionSpec = { fadeIn(tween(BamMotion.STATE_MS)) togetherWith fadeOut(tween(BamMotion.STATE_MS)) },
                label = "phase") { kind -> BamPhaseBadge(kind, Modifier.testTag("phaseBadge")) }
            Text(s.kind.encouragement, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val countdownStyle = if (s.countdownHasMinutes) BamNumbers.countdownMinutes else BamNumbers.countdown
        Text(
            s.countdownText,
            style = countdownStyle,
            color = c.accent,
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = 32.sp, maxFontSize = countdownStyle.fontSize),
            modifier = Modifier
                .testTag("countdown")
                .semantics { contentDescription = "${s.countdownText} left in ${s.kind.title}" },
        )
        Text(s.repSet, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (s.isPaused) {
            Text("Paused", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Completion(session: WorkoutSession) {
    val c = Bam.phases.work
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(BamSpace.s2)) {
        Surface(color = c.container, contentColor = c.onContainer, shape = RoundedCornerShape(BamRadius.segmentOuter),
            modifier = Modifier.padding(bottom = BamSpace.s2)) {
            Icon(Icons.Rounded.EmojiEvents, null, modifier = Modifier.padding(BamSpace.s4).size(34.dp))
        }
        Text("Done!", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() }.testTag("done"))
        Text("You finished your workout.", style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(BamSpace.s5), modifier = Modifier.padding(top = BamSpace.s3)) {
            FinishMetric("${session.config.totalSets}", "Total sets")
            FinishMetric(workoutTime(session.totalSeconds), "Time")
        }
    }
}

@Composable
private fun FinishMetric(value: String, title: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.semantics(mergeDescendants = true) {}) {
        Text(value, style = BamNumbers.finish, color = MaterialTheme.colorScheme.onSurface)
        Text(title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Bottom(
    s: WorkoutSnapshot,
    tickVolume: Float,
    onTickVolumeChange: (Float) -> Unit,
    onTogglePause: () -> Unit,
    onSkip: () -> Unit,
    onEndRequested: () -> Unit,
    onRestart: () -> Unit,
    onSettings: () -> Unit,
    notices: List<WorkoutNotice>,
    busy: Boolean,
) {
    Column(Modifier.padding(top = BamSpace.s8)) {
        Row(Modifier.padding(bottom = 10.dp)) {
            Text("Elapsed ${workoutTime(s.elapsed)}", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f).width(BamSpace.s3))
            Text("Remaining ${workoutTime(s.remaining)}", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        BamPhaseTimeline(s.phases, progress = s.totalFraction)

        if (s.isDone) {
            val buttons = @Composable { m: Modifier ->
                BamPrimaryButton("Go Again", onRestart, m.testTag("goAgain"), enabled = !busy)
                BamTonalButton("Settings", onSettings, m.testTag("settings"), enabled = !busy)
            }
            BoxWithConstraints(Modifier.padding(top = BamSpace.s6)) {
                if (maxWidth >= 300.dp) {
                    Row(horizontalArrangement = Arrangement.spacedBy(BamSpace.s3)) { buttons(Modifier.weight(1f)) }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(BamSpace.s3)) { buttons(Modifier) }
                }
            }
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(BamSpace.s8, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(BamSpace.s4),
                itemVerticalAlignment = Alignment.Bottom,
                modifier = Modifier.fillMaxWidth().padding(top = BamSpace.s6),
            ) {
                BamSessionControl("End", Icons.Rounded.Stop, onEndRequested, enabled = !busy)
                BamSessionControl(
                    if (s.isPaused) "Resume" else "Pause",
                    if (s.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    onTogglePause, primary = true, squircle = s.isPaused, enabled = !busy,
                )
                BamSessionControl("Skip", Icons.Rounded.SkipNext, onSkip, enabled = !busy)
            }
            Box(Modifier.padding(top = BamSpace.s2)) { TickVolumeRow(tickVolume, onTickVolumeChange) }
        }
        notices.forEach { BamNotice(it.message, it.icon, Modifier.padding(top = BamSpace.s3), it.actionLabel, it.onAction) }
    }
}

@Composable
private fun EndDialog(savesWorkout: Boolean, onDismiss: () -> Unit, onEnd: (Boolean) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Stop, null) },
        title = { Text("End this workout?") },
        text = if (savesWorkout) {
            { Text("Save this workout to Health Connect, or end it without saving.") }
        } else null,
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                if (savesWorkout) {
                    TextButton(onClick = { onEnd(true) }, Modifier.testTag("endSave")) { Text("End and Save") }
                    TextButton(onClick = { onEnd(false) }, Modifier.testTag("endDiscard")) {
                        Text("End Without Saving", color = MaterialTheme.colorScheme.error)
                    }
                } else {
                    TextButton(onClick = { onEnd(false) }, Modifier.testTag("endDiscard")) {
                        Text("End Workout", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

// MARK: - Preview

private fun previewSession(elapsedS: Int, paused: Boolean, config: WorkoutConfig = WorkoutConfig(restRep = 30)): Pair<WorkoutSession, Long> {
    val now = 1_000_000_000L
    val s = WorkoutSession(config = config, accumulatedMs = elapsedS * 1000L, startedAtMs = if (paused) null else now, createdAtMs = now)
    return s to now
}

@Composable
private fun WorkoutPreview(elapsedS: Int, paused: Boolean, dark: Boolean, config: WorkoutConfig = WorkoutConfig(restRep = 30)) {
    val (s, now) = previewSession(elapsedS, paused, config)
    BamTheme(darkTheme = dark) {
        WorkoutScreen(s, now, 0.45f, {}, {}, {}, {}, {}, {}, {})
    }
}

@Preview(name = "Prep · light", widthDp = 390, heightDp = 844) @Composable private fun PPrep() = WorkoutPreview(3, false, false)
@Preview(name = "Work · dark", widthDp = 390, heightDp = 844) @Composable private fun PWork() = WorkoutPreview(18, false, true)
@Preview(name = "Set rest · light", widthDp = 390, heightDp = 844) @Composable private fun PRestSet() = WorkoutPreview(40, false, false)
@Preview(name = "Rep rest · dark", widthDp = 390, heightDp = 844) @Composable private fun PRestRep() = WorkoutPreview(190, false, true)
@Preview(name = "Paused · 430", widthDp = 430, heightDp = 932) @Composable private fun PPaused() = WorkoutPreview(40, true, false)
@Preview(name = "Minutes", widthDp = 390, heightDp = 844) @Composable private fun PMinutes() = WorkoutPreview(12, true, true, WorkoutConfig(work = 3599))
@Preview(name = "Done · 320", widthDp = 320, heightDp = 640) @Composable private fun PDone() = WorkoutPreview(565, true, false)
@Preview(name = "Work · font 2x", widthDp = 390, heightDp = 1400, fontScale = 2f) @Composable private fun PLarge() = WorkoutPreview(18, true, true)
