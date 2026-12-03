package com.doquan.bamgio.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.doquan.bamgio.data.AppState
import com.doquan.bamgio.data.WorkoutStore
import com.doquan.bamgio.ui.screens.SettingsScreen
import com.doquan.bamgio.ui.screens.WorkoutNotice
import com.doquan.bamgio.ui.screens.WorkoutScreen
import kotlinx.coroutines.delay

/** Nối WorkoutStore với hai màn hình (ContentView của bản iOS). Màn hình không đọc store. */
@Composable
fun BamGioRoot(
    store: WorkoutStore,
    onStart: () -> Unit,
    onOpenNotificationSettings: () -> Unit = {},
    onOpenLiveUpdateSettings: () -> Unit = {},
) {
    val state by store.state.collectAsStateWithLifecycle()
    val session = state.session
    // Đồng hồ vẽ lại 4 lần/giây khi có buổi tập; thời gian thật luôn tính từ mốc trong phiên.
    val now by produceState(System.currentTimeMillis(), session != null) {
        value = System.currentTimeMillis()
        while (session != null) {
            delay(250)
            value = System.currentTimeMillis()
        }
    }

    // Giữ sáng màn hình khi bật công tắc, buổi tập đang chạy (không tạm dừng) và app đang mở.
    val keepOn = state.keepScreenAwake && session?.isRunning(now) == true
    val view = LocalView.current
    DisposableEffect(keepOn) {
        view.keepScreenOn = keepOn
        onDispose { view.keepScreenOn = false }
    }
    val done = session?.isDone(now) == true
    LaunchedEffect(done) { if (done) store.finalizeIfDone() }

    val notices = notices(state, onOpenNotificationSettings, onOpenLiveUpdateSettings)
    AnimatedContent(
        targetState = session != null,
        transitionSpec = {
            (fadeIn(tween(300)) + scaleIn(tween(300), initialScale = 0.96f)) togetherWith fadeOut(tween(150))
        },
        label = "screen",
    ) { inWorkout ->
        val s = state.session
        if (inWorkout && s != null) {
            WorkoutScreen(
                session = s,
                nowMs = now,
                tickVolume = state.tickVolume,
                onTickVolumeChange = store::setTickVolume,
                onToggleMute = store::toggleMute,
                onTogglePause = store::togglePause,
                onSkip = store::skip,
                onEnd = { save -> store.end(save) },
                onRestart = store::goAgain,
                onSettings = { store.end(save = true) },
                notices = notices,
                busy = state.busy,
                savesWorkout = state.saveToHealth,
            )
        } else {
            SettingsScreen(
                config = state.config,
                tickVolume = state.tickVolume,
                keepScreenAwake = state.keepScreenAwake,
                saveToHealth = state.saveToHealth,
                onConfigChange = store::setConfig,
                onTickVolumeChange = store::setTickVolume,
                onToggleMute = store::toggleMute,
                onKeepScreenAwakeChange = store::setKeepScreenAwake,
                onSaveToHealthChange = store::setSaveToHealth,
                onStart = onStart,
                notices = notices,
                busy = state.busy,
            )
        }
    }
}

private fun notices(
    state: AppState,
    onOpenNotificationSettings: () -> Unit,
    onOpenLiveUpdateSettings: () -> Unit,
): List<WorkoutNotice> = listOfNotNull(
    state.healthMessage?.let { WorkoutNotice(it, Icons.Rounded.MonitorHeart) },
    state.audioMessage?.let { WorkoutNotice(it, Icons.AutoMirrored.Rounded.VolumeOff) },
    state.notificationMessage?.let {
        WorkoutNotice(it, Icons.Rounded.NotificationsOff, "Turn on", onOpenNotificationSettings)
    },
    if (state.notificationMessage == null && state.liveUpdatesOff) {
        WorkoutNotice(
            "Live Updates are off. Turn them on to keep the countdown in the status bar and on the Lock Screen.",
            Icons.Rounded.Timer, "Turn on", onOpenLiveUpdateSettings,
        )
    } else null,
)
