package com.doquan.bamgio.data

import android.content.SharedPreferences
import android.util.Log
import androidx.core.content.edit
import com.doquan.bamgio.model.SessionCodec
import com.doquan.bamgio.model.WorkoutConfig
import com.doquan.bamgio.model.WorkoutSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Trạng thái app mà giao diện và foreground service cùng đọc. */
data class AppState(
    val config: WorkoutConfig = WorkoutConfig(),
    val tickVolume: Float = DEFAULT_TICK_VOLUME,
    val keepScreenAwake: Boolean = true,
    val saveToHealth: Boolean = true,
    val session: WorkoutSession? = null,
    val healthMessage: String? = null,
    val notificationMessage: String? = null,
    /** Android 16+: người dùng tắt "Live Updates" cho app (thông báo không được ghim lên thanh trạng thái). */
    val liveUpdatesOff: Boolean = false,
    val audioMessage: String? = null,
    val busy: Boolean = false,
)

const val DEFAULT_TICK_VOLUME = 0.45f

/**
 * Tương đương WorkoutStore.swift. Nguồn sự thật duy nhất của cài đặt và phiên tập; lưu ngay
 * mỗi thay đổi vào SharedPreferences (chỉ mốc thời gian, không lưu số tick). Không biết gì về
 * giao diện; [onSessionActive] báo cho tầng app khởi động foreground service.
 */
class WorkoutStore(
    private val prefs: SharedPreferences,
    private val health: HealthConnectWriter?,
    private val scope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    var onSessionActive: () -> Unit = {}

    private val _state = MutableStateFlow(load())
    val state: StateFlow<AppState> = _state.asStateFlow()
    private val current get() = _state.value

    private fun load(): AppState {
        val session = SessionCodec.decodeSession(prefs.getString(KEY_SESSION, null))
        return AppState(
            config = SessionCodec.decodeConfig(prefs.getString(KEY_CONFIG, null)) ?: WorkoutConfig(),
            tickVolume = prefs.getFloat(KEY_TICK_VOLUME, DEFAULT_TICK_VOLUME),
            keepScreenAwake = prefs.getBoolean(KEY_KEEP_AWAKE, true),
            saveToHealth = prefs.getBoolean(KEY_SAVE_HEALTH, true),
            session = session,
        )
    }

    private fun setSession(session: WorkoutSession?) {
        _state.update { it.copy(session = session) }
        prefs.edit {
            if (session == null) remove(KEY_SESSION) else putString(KEY_SESSION, SessionCodec.encodeSession(session))
        }
    }

    // MARK: Cài đặt

    fun setConfig(config: WorkoutConfig) {
        val c = config.normalized
        _state.update { it.copy(config = c) }
        prefs.edit { putString(KEY_CONFIG, SessionCodec.encodeConfig(c)) }
    }

    fun setTickVolume(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        _state.update { it.copy(tickVolume = v) }
        prefs.edit { putFloat(KEY_TICK_VOLUME, v) }
    }

    fun toggleMute() = setTickVolume(if (current.tickVolume > 0f) 0f else DEFAULT_TICK_VOLUME)

    fun setKeepScreenAwake(on: Boolean) {
        _state.update { it.copy(keepScreenAwake = on) }
        prefs.edit { putBoolean(KEY_KEEP_AWAKE, on) }
    }

    fun setSaveToHealth(on: Boolean) {
        _state.update { it.copy(saveToHealth = on) }
        prefs.edit { putBoolean(KEY_SAVE_HEALTH, on) }
    }

    fun setNotificationMessage(message: String?) = _state.update { it.copy(notificationMessage = message) }
    fun setLiveUpdatesOff(off: Boolean) = _state.update { it.copy(liveUpdatesOff = off) }
    fun setAudioMessage(message: String?) = _state.update { it.copy(audioMessage = message) }
    fun setHealthMessage(message: String?) = _state.update { it.copy(healthMessage = message) }

    // MARK: Điều khiển buổi tập

    /**
     * Bắt đầu buổi tập. [healthMessage] là lời báo từ bước xin quyền Health Connect (null khi
     * ổn). Khác iOS: thiếu quyền vẫn bắt đầu được, vì chạy nền không phụ thuộc Health Connect.
     */
    fun start(healthMessage: String? = null) {
        if (current.session != null || current.busy) return
        _state.update { it.copy(healthMessage = healthMessage) }
        setSession(WorkoutSession.start(current.config, clock()))
        onSessionActive()
    }

    fun togglePause() {
        val s = current.session ?: return
        val now = clock()
        if (current.busy || s.isDone(now)) return
        setSession(if (s.isPaused) s.resumed(now) else s.paused(now))
        onSessionActive()
    }

    fun skip() {
        val s = current.session ?: return
        if (current.busy) return
        setSession(s.skipped(clock()))
        onSessionActive()
    }

    /** Kết thúc giữa buổi hoặc rời màn Hoàn thành. [save]: người dùng chọn lưu vào Health Connect. */
    fun end(save: Boolean, then: () -> Unit = {}) {
        val s = current.session ?: return then()
        if (current.busy) return
        scope.launch {
            _state.update { it.copy(busy = true) }
            val now = clock()
            finishHealth(s, endMs = if (s.isDone(now)) s.finishAtMs ?: now else now, save = save, completed = false)
            setSession(null)
            _state.update { it.copy(busy = false) }
            then()
        }
    }

    fun goAgain() = end(save = true) { start(current.healthMessage) }

    /**
     * Buổi tập hết giờ (khi đang chạy, hoặc trong lúc app không chạy): lưu/bỏ theo công tắc,
     * kết thúc đúng lúc hết giờ chứ không phải lúc mở lại. Gọi nhiều lần chỉ ghi một lần.
     */
    fun finalizeIfDone() {
        val s = current.session ?: return
        val now = clock()
        if (s.finalized || !s.isDone(now) || current.busy) return
        scope.launch {
            _state.update { it.copy(busy = true) }
            finishHealth(s, endMs = s.finishAtMs ?: now, save = true, completed = true)
            // Phiên có thể đã bị thay trong lúc ghi; chỉ đánh dấu đúng phiên vừa ghi.
            current.session?.takeIf { it.id == s.id }?.let { setSession(it.copy(finalized = true)) }
            _state.update { it.copy(busy = false) }
        }
    }

    private suspend fun finishHealth(s: WorkoutSession, endMs: Long, save: Boolean, completed: Boolean) {
        if (s.finalized || !save || !current.saveToHealth || health == null) return
        try {
            val c = s.config
            health.saveWorkout(s.createdAtMs, endMs, "Bấm Giờ · ${c.reps} reps × ${c.sets} sets")
        } catch (e: Exception) {
            Log.w(TAG, "Health Connect save failed", e)
            val reason = e.message ?: e.javaClass.simpleName
            setHealthMessage(
                if (completed) "Workout finished but couldn’t be saved to Health Connect: $reason"
                else "Couldn’t save the workout: $reason"
            )
        }
    }

    companion object {
        const val PREFS = "bamgio"
        private const val TAG = "BamGio"
        private const val KEY_CONFIG = "native.config.v1"
        private const val KEY_SESSION = "native.session.v1"
        private const val KEY_TICK_VOLUME = "native.countdownTickVolume.v1"
        private const val KEY_KEEP_AWAKE = "native.keepScreenAwake.v1"
        private const val KEY_SAVE_HEALTH = "native.saveToHealth.v1"
    }
}
