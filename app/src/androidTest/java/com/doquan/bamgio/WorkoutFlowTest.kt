package com.doquan.bamgio

import android.app.NotificationManager
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.doquan.bamgio.data.AppState
import com.doquan.bamgio.model.WorkoutConfig
import com.doquan.bamgio.service.WorkoutService
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Luồng thật trên máy: store + foreground service + thông báo Live Update + Health Connect.
 * Chạy với bản debug (com.doquan.bamgio.debug); giữ lại và khôi phục cài đặt của người dùng.
 * Không ghi buổi tập rác vào Health Connect: test ghi rồi xoá ngay bản ghi của chính nó.
 */
@RunWith(AndroidJUnit4::class)
class WorkoutFlowTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val app = context.applicationContext as BamGioApp
    private val store = app.store
    private lateinit var saved: AppState

    private fun main(block: () -> Unit) = instrumentation.runOnMainSync(block)
    private val state get() = store.state.value

    private fun waitUntil(timeoutMs: Long = 10_000, what: String, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return
            Thread.sleep(50)
        }
        throw AssertionError("Timed out waiting for: $what")
    }

    private fun liveNotificationShown() = context.getSystemService(NotificationManager::class.java)
        .activeNotifications.any { it.id == WorkoutService.NOTIFICATION_ID }

    @Before fun setUp() {
        saved = state
        main { store.end(save = false) }
        waitUntil(what = "previous session cleared") { state.session == null && !state.busy }
        main {
            store.setSaveToHealth(false)
            store.setTickVolume(0f)
            store.setConfig(WorkoutConfig(reps = 1, sets = 2, work = 2, restSet = 1, restRep = 0, prep = 0))
        }
    }

    @After fun tearDown() {
        main { store.end(save = false) }
        waitUntil(what = "session cleared") { state.session == null && !state.busy }
        main {
            store.setConfig(saved.config)
            store.setSaveToHealth(saved.saveToHealth)
            store.setTickVolume(saved.tickVolume)
            store.setHealthMessage(null)
        }
        // Store lưu bằng apply() (chạy nền), mà instrumentation tắt tiến trình ngay khi test xong:
        // commit() rỗng để chờ cài đặt của người dùng được ghi xuống đĩa.
        assertTrue(context.getSharedPreferences(com.doquan.bamgio.data.WorkoutStore.PREFS, 0).edit().commit())
    }

    @Test fun runsPausesSkipsAndFinishesInForegroundService() {
        main { store.start() }
        assertEquals(5.0, state.session!!.totalSeconds, 0.0)
        if (NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            waitUntil(what = "live notification") { liveNotificationShown() }
        }

        // Nút Pause/Skip trên thông báo gửi intent tới service.
        context.startService(Intent(context, WorkoutService::class.java).setAction(WorkoutService.ACTION_TOGGLE_PAUSE))
        waitUntil(what = "paused from notification action") { state.session?.isPaused == true }
        val frozen = state.session!!.elapsed(System.currentTimeMillis())
        Thread.sleep(600)
        assertEquals("Paused time stays frozen", frozen, state.session!!.elapsed(System.currentTimeMillis()), 0.0)
        context.startService(Intent(context, WorkoutService::class.java).setAction(WorkoutService.ACTION_SKIP))
        waitUntil(what = "skip while paused") {
            state.session!!.accumulatedMs >= 2000L && state.session!!.accumulatedMs % 1000L == 0L
        }
        assertTrue("Skip while paused stays paused", state.session!!.isPaused)
        context.startService(Intent(context, WorkoutService::class.java).setAction(WorkoutService.ACTION_TOGGLE_PAUSE))
        waitUntil(what = "resumed") { state.session?.isPaused == false }

        // Hết giờ: service đánh dấu hoàn tất (không lưu vì công tắc tắt) rồi tự gỡ thông báo.
        waitUntil(timeoutMs = 8_000, what = "finalized") { state.session?.finalized == true }
        assertNull("Not saved when Save to Health Connect is off", state.healthMessage)
        waitUntil(what = "live notification removed") { !liveNotificationShown() }

        main { store.end(save = true) }
        waitUntil(what = "back to settings") { state.session == null }
    }

    @Test fun restoresSessionFromStorageAfterProcessDeath() {
        main { store.start() }
        val running = state.session!!
        val prefs = context.getSharedPreferences(com.doquan.bamgio.data.WorkoutStore.PREFS, 0)
        val reloaded = com.doquan.bamgio.data.WorkoutStore(prefs, null, app.appScope)
        assertEquals("Persisted session is identical", running, reloaded.state.value.session)
        assertEquals(state.config, reloaded.state.value.config)
    }

    @Test fun writesAndDeletesHealthConnectExerciseSession() = runBlocking {
        val health = app.health
        assumeTrue("Health Connect available", health.isAvailable)
        assumeTrue("Write permission granted", health.hasPermission())
        val end = System.currentTimeMillis() - 2 * 3600_000L
        val id = health.saveWorkout(end - 60_000, end, "Bấm Giờ · test")
        assertNotNull(id)
        health.deleteWorkout(id)
    }
}
