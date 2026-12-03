package com.doquan.bamgio

import android.app.Application
import android.content.Context
import com.doquan.bamgio.data.HealthConnectWriter
import com.doquan.bamgio.data.WorkoutStore
import com.doquan.bamgio.service.WorkoutService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Store sống cùng tiến trình, không phụ thuộc Activity (như AppDelegate của bản iOS):
 * foreground service và giao diện dùng chung một nguồn trạng thái.
 */
class BamGioApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val health: HealthConnectWriter by lazy { HealthConnectWriter(this) }

    val store: WorkoutStore by lazy {
        WorkoutStore(
            prefs = getSharedPreferences(WorkoutStore.PREFS, Context.MODE_PRIVATE),
            health = health,
            scope = appScope,
        ).also { store ->
            store.onSessionActive = { WorkoutService.sync(this) }
        }
    }

    override fun onCreate() {
        super.onCreate()
        WorkoutService.createChannels(this)
        // Buổi tập hết giờ trong lúc tiến trình không chạy: lưu/bỏ theo công tắc ngay khi mở lại.
        store.finalizeIfDone()
    }
}
