package com.doquan.bamgio

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.app.NotificationManager
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.lifecycleScope
import com.doquan.bamgio.service.WorkoutService
import com.doquan.bamgio.ui.BamGioRoot
import com.doquan.bamgio.ui.theme.BamTheme
import kotlinx.coroutines.launch

const val NOTIFICATIONS_OFF = "Notifications are off. Turn them on to follow the workout from the Lock Screen."

class MainActivity : ComponentActivity() {
    private val app get() = application as BamGioApp

    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        app.store.setNotificationMessage(if (granted) null else NOTIFICATIONS_OFF)
        requestHealthThenStart()
    }

    private val healthPermission = registerForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { granted -> startWorkout(granted.containsAll(app.health.permissions)) }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            BamTheme {
                BamGioRoot(
                    store = app.store,
                    onStart = ::requestStart,
                    onOpenNotificationSettings = ::openNotificationSettings,
                    onOpenLiveUpdateSettings = ::openLiveUpdateSettings,
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val store = app.store
        // Người dùng có thể vừa bật/tắt thông báo trong Cài đặt.
        val notificationsOn = NotificationManagerCompat.from(this).areNotificationsEnabled()
        if (notificationsOn) store.setNotificationMessage(null)
        store.setLiveUpdatesOff(
            notificationsOn && Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA &&
                getSystemService(NotificationManager::class.java)?.canPostPromotedNotifications() == false
        )
        store.finalizeIfDone()
        // Tiến trình bị hệ thống dừng giữa buổi: thời gian vẫn đúng theo mốc đã lưu,
        // mở app thì dựng lại service để có thông báo và tiếng tích.
        val session = store.state.value.session
        if (session != null && !session.finalized) WorkoutService.sync(this)
    }

    /** Bấm Start: xin quyền thông báo (Android 13+) → quyền ghi Health Connect → bắt đầu. */
    private fun requestStart() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            requestHealthThenStart()
        }
    }

    private fun requestHealthThenStart() {
        val health = app.health
        if (!app.store.state.value.saveToHealth || !health.isAvailable) return startWorkout(null)
        lifecycleScope.launch {
            if (health.hasPermission()) startWorkout(true)
            else runCatching { healthPermission.launch(health.permissions) }.onFailure { startWorkout(false) }
        }
    }

    private fun openNotificationSettings() {
        startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        )
    }

    /** Android 16+: trang bật "Live Updates" của app; máy cũ hơn mở trang thông báo. */
    private fun openLiveUpdateSettings() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS)
        } else {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        }
        runCatching { startActivity(intent.putExtra(Settings.EXTRA_APP_PACKAGE, packageName)) }
            .onFailure { openNotificationSettings() }
    }

    private fun startWorkout(healthGranted: Boolean?) {
        val state = app.store.state.value
        val message = when {
            !state.saveToHealth -> null
            !app.health.isAvailable -> "Health Connect isn’t available on this phone, so this workout won’t be saved."
            healthGranted == false ->
                "Health Connect access wasn’t granted, so this workout won’t be saved. You can allow it in Health Connect settings."
            else -> null
        }
        app.store.start(message)
    }
}
