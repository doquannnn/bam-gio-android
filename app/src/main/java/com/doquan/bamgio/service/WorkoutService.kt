package com.doquan.bamgio.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.text.TextPaint
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.core.graphics.toColorInt
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import com.doquan.bamgio.BamGioApp
import com.doquan.bamgio.MainActivity
import com.doquan.bamgio.NOTIFICATIONS_OFF
import com.doquan.bamgio.R
import com.doquan.bamgio.data.AppState
import com.doquan.bamgio.data.WorkoutStore
import com.doquan.bamgio.model.CountdownCueTracker
import com.doquan.bamgio.model.WorkoutPhaseKind
import com.doquan.bamgio.model.WorkoutSession
import com.doquan.bamgio.model.activeWorkPhase
import com.doquan.bamgio.model.nextDescription
import com.doquan.bamgio.model.spreadTitle
import com.doquan.bamgio.model.workoutTime
import com.doquan.bamgio.ui.theme.BamDarkPhases
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.toArgb

/**
 * Foreground service giữ buổi tập chạy khi khoá máy/ở app khác — thay vai trò phiên
 * HealthKit + audio nền + Live Activity của bản iOS:
 * - Thông báo "Live Update" (Android 16+ được ghim lên chip thanh trạng thái/màn hình khoá):
 *   tên pha, rep/hiệp, đồng hồ đếm ngược do hệ thống tự chạy (chronometer; riêng thẻ ColorOS
 *   do app cập nhật mỗi giây để số to, nằm bên phải) và thanh tiến độ
 *   kiểu thanh nhạc (lấp đầy dần). Đang chạy thì đăng lại mỗi giây cho thanh tiến độ;
 *   tạm dừng thì chỉ đăng lại khi người dùng điều khiển.
 * - Tiếng tích 3-2-1 cuối mỗi pha; wake lock một phần khi đang chạy để tiếng tích đúng giờ.
 * - Hết giờ: lưu Health Connect (qua store), báo hoàn thành rồi tự dừng.
 */
class WorkoutService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var store: WorkoutStore
    private val ticks = TickPlayer()
    private val cues = CountdownCueTracker()
    private var wakeLock: PowerManager.WakeLock? = null
    private var renderedKey: String? = null
    private var renderedPhase = -1
    private val art by lazy { ProgressArt(this) }
    private var loopStarted = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        store = (application as BamGioApp).store
        createChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE_PAUSE -> store.togglePause()
            ACTION_SKIP -> store.skip()
        }
        val session = store.state.value.session
        // Luôn gọi startForeground ngay sau startForegroundService, kể cả khi sắp dừng.
        val notification = session?.let { buildNotification(it, System.currentTimeMillis()) }
            ?: NotificationCompat.Builder(this, CHANNEL_LIVE).setSmallIcon(R.drawable.ic_stat_timer)
                .setContentTitle(getString(R.string.app_name)).build()
        try {
            ServiceCompat.startForeground(
                this, NOTIFICATION_ID, notification,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                } else 0,
            )
        } catch (e: Exception) {
            Log.w(TAG, "startForeground failed", e)
            stopSelf()
            return START_NOT_STICKY
        }
        if (session == null || session.isDone(System.currentTimeMillis()) && session.finalized) {
            stopWorkoutService()
            return START_NOT_STICKY
        }
        renderedKey = null
        if (!loopStarted) {
            loopStarted = true
            scope.launch { loop() }
        }
        return START_STICKY
    }

    private suspend fun loop() {
        while (scope.isActive) {
            val state = store.state.value
            val session = state.session
            val now = System.currentTimeMillis()
            if (session == null) {
                stopWorkoutService()
                return
            }
            if (session.isDone(now)) {
                if (!session.finalized) {
                    // Chờ store lưu Health Connect xong (finalized) rồi mới báo hoàn thành.
                    store.finalizeIfDone()
                    delay(200)
                    continue
                }
                postCompletion(session)
                stopWorkoutService()
                return
            }
            updateWakeLock(session, now)
            if (cues.shouldPlay(session, now, state.tickVolume > 0f)) {
                val ok = ticks.play(state.tickVolume)
                store.setAudioMessage(if (ok) null else "Couldn’t play countdown ticks on this audio output.")
            }
            render(state, session, now)
            delay(if (session.isPaused) 250 else 40)
        }
    }

    private fun render(state: AppState, session: WorkoutSession, now: Long) {
        val phaseIndex = session.config.phases.indexOf(session.phase(now))
        // Đăng lại mỗi giây khi đang chạy để thanh tiến độ lấp đầy dần;
        // còn số giây đếm ngược vẫn do chronometer của hệ thống tự chạy.
        val step = if (session.isPaused) -1 else session.elapsed(now).toInt()
        val key = "${session.id}:${session.isPaused}:$phaseIndex:${session.accumulatedMs}:${session.startedAtMs}:$step"
        if (key == renderedKey) return
        renderedKey = key
        if (step <= 0 || renderedPhase != phaseIndex) {
            Log.i(TAG, "Publish R${session.phase(now)?.rep} S${session.phase(now)?.set} paused=${session.isPaused} " +
                "bg=${!isAppInForeground()} volume=${state.tickVolume}")
        }
        renderedPhase = phaseIndex
        notify(NOTIFICATION_ID, buildNotification(session, now))
    }

    private fun notify(id: Int, notification: Notification) {
        val manager = NotificationManagerCompat.from(this)
        if (!manager.areNotificationsEnabled()) {
            store.setNotificationMessage(NOTIFICATIONS_OFF)
            return
        }
        store.setNotificationMessage(null)
        try {
            manager.notify(id, notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "notify failed", e)
        }
    }

    private fun buildNotification(session: WorkoutSession, now: Long): Notification {
        val phase = session.phase(now)
        val config = session.config
        val phases = config.phases
        val kind = phase?.kind ?: WorkoutPhaseKind.Work
        val position = phase?.let { config.repSetDescription(it, phases) } ?: ""
        val next = phase?.let { "Next: " + phases.nextDescription(it) } ?: ""

        val builder = NotificationCompat.Builder(this, CHANNEL_LIVE)
            .setSmallIcon(R.drawable.ic_stat_walk)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openAppIntent())
            .setRequestPromotedOngoing(true)

        val phaseEnd = session.phaseEndAtMs(now)
        if (session.isPaused || phaseEnd == null) {
            builder.setContentTitle("Paused · ${kind.title}")
                .setOngoing(true)
                .setContentText("${workoutTime(session.phaseSecondsLeft(now))} left · $position")
                .setShowWhen(false)
                .setShortCriticalText("Paused")
        } else {
            // Thẻ Live Update của một số máy chỉ hiện tiêu đề: kèm vị trí gọn "R1 S2" như Island iOS.
            val compact = phase?.let { " · R${phases.activeWorkPhase(it).rep} S${phases.activeWorkPhase(it).set}" } ?: ""
            builder.setContentTitle(kind.title + compact)
                .setContentText("$position · $next")
                .setWhen(phaseEnd)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
        }

        // Thẻ ColorOS: chỉ còn "Work · R1 S2" và thời gian còn lại to ở bên phải, không icon.
        // Đồng hồ hệ thống luôn bị vẽ nhỏ ở dòng hai, nên ở đây app tự cập nhật số mỗi giây.
        if (phase != null && usesColorOsCard()) {
            val active = phases.activeWorkPhase(phase)
            val label = when {
                session.isPaused -> "Paused"
                kind.isRest -> "Rest"
                else -> kind.title
            }
            val left = workoutTime(session.phaseSecondsLeft(now))
            builder.setSmallIcon(R.drawable.ic_stat_blank)
                .setContentTitle(spreadOnCard("$label · R${active.rep} S${active.set}", left))
                .setContentText(null)
                .setUsesChronometer(false)
                .setShowWhen(false)
                .setShortCriticalText(left)
        }

        // Thanh tiến độ kiểu thanh nhạc YouTube Music: một rãnh liền, phần đã qua sáng màu pha
        // (pastel của bảng tối, vì thẻ Live Update luôn nền kính tối), phần còn lại nhạt
        // (styledByProgress); đầu thanh phát sáng do ProgressArt vẽ. Không đặt nhãn giờ hai đầu:
        // ColorOS ép vào ô vuông ~17dp nên chữ quá nhỏ; để thanh dài hết bề ngang như bản iOS.
        // Đăng lại mỗi giây nên thanh lấp đầy dần.
        val accent = BamDarkPhases[kind].accent.toArgb()
        val style = NotificationCompat.ProgressStyle()
            .setStyledByProgress(true)
            .addProgressSegment(
                NotificationCompat.ProgressStyle.Segment(maxOf(1, session.totalSeconds.toInt()))
                    .setColor(accent)
            )
            .setProgressTrackerIcon(art.glowTip(accent))
        style.setProgress(session.elapsed(now).toInt())
        builder.setStyle(style)

        builder.addAction(
            if (session.isPaused) R.drawable.ic_play else R.drawable.ic_pause,
            if (session.isPaused) "Resume" else "Pause",
            serviceIntent(ACTION_TOGGLE_PAUSE),
        )
        builder.addAction(R.drawable.ic_skip, "Skip", serviceIntent(ACTION_SKIP))
        return builder.build()
    }

    /** Thẻ Live Update của ColorOS (OPPO/OnePlus/realme); máy khác giữ bố cục chuẩn của Android. */
    private fun usesColorOsCard() =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA &&
            Build.MANUFACTURER.lowercase() in setOf("oppo", "oneplus", "realme") &&
            getSystemService<NotificationManager>()?.canPostPromotedNotifications() == true

    /** Chữ tiêu đề 20dp đậm, chừa 100dp cho lề thẻ và ô icon: đo trên CPH2873, quá mức này là rớt dòng. */
    private fun spreadOnCard(left: String, time: String): String {
        val metrics = resources.displayMetrics
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.DEFAULT, 700, false)
            textSize = 20f * metrics.density
        }
        return spreadTitle(left, time, metrics.widthPixels - 100f * metrics.density, paint::measureText)
    }

    private fun postCompletion(session: WorkoutSession) {
        if (isAppInForeground()) return
        val c = session.config
        val notification = NotificationCompat.Builder(this, CHANNEL_DONE)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle("Done! You finished your workout.")
            .setContentText("${c.totalSets} sets · ${workoutTime(session.totalSeconds)}")
            .setColor("#0B57D0".toColorInt())
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent())
            .build()
        notify(DONE_NOTIFICATION_ID, notification)
    }

    private fun updateWakeLock(session: WorkoutSession, now: Long) {
        val shouldHold = session.isRunning(now)
        val lock = wakeLock
        if (shouldHold && lock?.isHeld != true) {
            val pm = getSystemService<PowerManager>() ?: return
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "BamGio:workout").apply {
                setReferenceCounted(false)
                // Giới hạn an toàn: hết buổi + 1 phút.
                acquire((session.remaining(now) * 1000).toLong() + 60_000)
            }
        } else if (!shouldHold && lock?.isHeld == true) {
            lock.release()
        }
    }

    private fun stopWorkoutService() {
        wakeLock?.takeIf { it.isHeld }?.release()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        wakeLock?.takeIf { it.isHeld }?.release()
        ticks.release()
        scope.cancel()
        super.onDestroy()
    }

    private fun isAppInForeground() =
        ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        this, 0,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun serviceIntent(action: String): PendingIntent = PendingIntent.getService(
        this, action.hashCode(),
        Intent(this, WorkoutService::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object {
        private const val TAG = "BamGio"
        // Mức DEFAULT (không âm thanh nhờ setSilent): mục "Im lặng" (LOW) bị ẩn trên màn hình khoá.
        const val CHANNEL_LIVE = "workout_live_v2"
        private const val OLD_CHANNEL_LIVE = "workout_live"
        const val CHANNEL_DONE = "workout_done"
        const val NOTIFICATION_ID = 1
        const val DONE_NOTIFICATION_ID = 2
        const val ACTION_TOGGLE_PAUSE = "com.doquan.bamgio.TOGGLE_PAUSE"
        const val ACTION_SKIP = "com.doquan.bamgio.SKIP"

        fun createChannels(context: Context) {
            val manager = context.getSystemService<NotificationManager>() ?: return
            manager.deleteNotificationChannel(OLD_CHANNEL_LIVE)
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_LIVE, "Workout in progress", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Phase, rep/set and time left while a workout runs"
                    setSound(null, null)
                    enableVibration(false)
                    setShowBadge(false)
                }
            )
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_DONE, "Workout complete", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "When a workout finishes in the background"
                }
            )
        }

        /** Khởi động/đồng bộ service. Trả về false khi hệ thống chặn (app đang ở nền). */
        fun sync(context: Context): Boolean = try {
            ContextCompat.startForegroundService(context, Intent(context, WorkoutService::class.java))
            true
        } catch (e: IllegalStateException) {
            Log.w(TAG, "Can't start foreground service now", e)
            false
        }
    }
}
