package com.doquan.bamgio.model

import java.util.Locale
import java.util.UUID
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

// Mô hình buổi tập, chuyển 1:1 từ Shared/Workout.swift của bản iOS.
// Đồng hồ luôn tính từ mốc thời gian (epoch ms), không cộng dồn tick: khi app bị
// đưa nền/treo, mở lại vẫn ra đúng pha và thời gian còn lại.

data class WorkoutConfig(
    val reps: Int = 3,
    val sets: Int = 4,
    val work: Int = 30,
    val restSet: Int = 15,
    val restRep: Int = 60,
    val prep: Int = 10,
) {
    val normalized: WorkoutConfig
        get() = WorkoutConfig(
            reps = reps.coerceIn(1, 99),
            sets = sets.coerceIn(1, 99),
            work = work.coerceIn(1, 3599),
            restSet = restSet.coerceIn(0, 3599),
            restRep = restRep.coerceIn(0, 3599),
            prep = prep.coerceIn(0, 300),
        )

    /** Lịch pha: chuẩn bị → (tập, nghỉ hiệp)… → nghỉ rep → … Pha dài 0 giây bị bỏ. */
    val phases: List<WorkoutPhase> by lazy {
        val c = normalized
        val result = ArrayList<WorkoutPhase>()
        var cursor = 0.0
        fun append(kind: WorkoutPhaseKind, seconds: Int, rep: Int, set: Int) {
            if (seconds <= 0) return
            result += WorkoutPhase(kind, rep, set, cursor, cursor + seconds)
            cursor += seconds
        }
        append(WorkoutPhaseKind.Prep, c.prep, 1, 1)
        for (rep in 1..c.reps) {
            for (set in 1..c.sets) {
                append(WorkoutPhaseKind.Work, c.work, rep, set)
                if (set < c.sets) append(WorkoutPhaseKind.RestSet, c.restSet, rep, set)
            }
            if (rep < c.reps) append(WorkoutPhaseKind.RestRep, c.restRep, rep, c.sets)
        }
        result
    }

    val totalSeconds: Double get() = phases.lastOrNull()?.end ?: 0.0
    val totalSets: Int get() = normalized.let { it.reps * it.sets }

    fun repSetDescription(phase: WorkoutPhase, phases: List<WorkoutPhase> = this.phases): String {
        val active = phases.activeWorkPhase(phase)
        val c = normalized
        return "Rep ${active.rep}/${c.reps} · Set ${active.set}/${c.sets}"
    }

    /** Mô tả cấu trúc dưới timeline (PWA `describeStructure`). */
    val structureDescription: String
        get() {
            val c = normalized
            val sets = if (c.sets == 1) "1 set" else "${c.sets} sets"
            val betweenSets = if (c.sets > 1 && c.restSet > 0) ", ${c.restSet}s rest between sets" else ""
            val betweenReps = if (c.reps > 1 && c.restRep > 0) {
                " After each rep, rest ${c.restRep}s before the next one."
            } else ""
            return "Each rep has $sets × ${c.work}s$betweenSets.$betweenReps"
        }
}

data class WorkoutPhase(
    val kind: WorkoutPhaseKind,
    val rep: Int,
    val set: Int,
    /** Giây tính từ đầu buổi tập. */
    val start: Double,
    val end: Double,
) {
    val duration: Double get() = end - start
}

enum class WorkoutPhaseKind(val title: String, val shortTitle: String, val encouragement: String) {
    Prep("Get Ready", "Get Ready", "Get set!"),
    Work("Work", "Work", "Keep going!"),
    RestSet("Rest Between Sets", "Set rest", "Shake it out"),
    RestRep("Rest Between Reps", "Rep rest", "Recover for the next rep");

    val isRest: Boolean get() = this == RestSet || this == RestRep
}

fun List<WorkoutPhase>.phaseAfter(phase: WorkoutPhase): WorkoutPhase? = firstOrNull { it.start >= phase.end }

/** Hiệp người tập đang làm hoặc sắp làm: pha nghỉ lấy theo pha tập kế tiếp (PWA `describeRepSet`). */
fun List<WorkoutPhase>.activeWorkPhase(phase: WorkoutPhase): WorkoutPhase =
    if (phase.kind == WorkoutPhaseKind.Work) phase else phaseAfter(phase) ?: phase

/** Phần sau "Next: " (PWA `describeNext`). */
fun List<WorkoutPhase>.nextDescription(phase: WorkoutPhase): String {
    val next = phaseAfter(phase) ?: return "End of workout"
    return if (next.kind == WorkoutPhaseKind.Work) "Work · Rep ${next.rep} · Set ${next.set}" else next.kind.title
}

/**
 * Phiên đang tập. Chỉ lưu mốc thời gian: [accumulatedMs] là thời gian đã tập trước lần
 * bắt đầu/tiếp tục gần nhất, [startedAtMs] là lúc đó (null khi tạm dừng).
 */
data class WorkoutSession(
    val id: String = UUID.randomUUID().toString(),
    val config: WorkoutConfig,
    val accumulatedMs: Long = 0,
    val startedAtMs: Long?,
    /** Lúc bấm Bắt đầu, dùng làm mốc đầu buổi tập khi lưu vào Health Connect. */
    val createdAtMs: Long,
    /** Đã ghi/huỷ việc lưu vào Health Connect cho buổi tập đã hết giờ. */
    val finalized: Boolean = false,
) {
    val isPaused: Boolean get() = startedAtMs == null
    val totalSeconds: Double get() = config.totalSeconds

    fun elapsed(nowMs: Long): Double {
        val running = startedAtMs?.let { max(0L, nowMs - it) } ?: 0L
        return min(totalSeconds, max(0.0, (accumulatedMs + running) / 1000.0))
    }

    fun remaining(nowMs: Long): Double = max(0.0, totalSeconds - elapsed(nowMs))
    fun isDone(nowMs: Long): Boolean = remaining(nowMs) <= 0.0
    fun isRunning(nowMs: Long): Boolean = startedAtMs != null && !isDone(nowMs)

    fun phase(nowMs: Long): WorkoutPhase? {
        val e = elapsed(nowMs)
        return config.phases.firstOrNull { e < it.end }
    }

    /** Lúc buổi tập đang chạy hết giờ, kể cả khi đã qua; null khi tạm dừng. */
    val finishAtMs: Long? get() = startedAtMs?.let { it + (totalSeconds * 1000).toLong() - accumulatedMs }

    fun paused(nowMs: Long): WorkoutSession =
        copy(accumulatedMs = (elapsed(nowMs) * 1000).toLong(), startedAtMs = null)

    fun resumed(nowMs: Long): WorkoutSession =
        if (startedAtMs != null || remaining(nowMs) <= 0) this else copy(startedAtMs = nowMs)

    fun skipped(nowMs: Long): WorkoutSession {
        val p = phase(nowMs) ?: return this
        return copy(accumulatedMs = (p.end * 1000).toLong(), startedAtMs = startedAtMs?.let { nowMs })
    }

    /** Mốc kết thúc pha hiện tại theo đồng hồ tường (ms); null khi tạm dừng hoặc đã xong. */
    fun phaseEndAtMs(nowMs: Long): Long? {
        val start = startedAtMs ?: return null
        val p = phase(nowMs) ?: return null
        return start + (p.end * 1000).toLong() - accumulatedMs
    }

    fun phaseSecondsLeft(nowMs: Long): Double {
        val p = phase(nowMs) ?: return 0.0
        return max(0.0, p.end - elapsed(nowMs))
    }

    /** Các mốc (giây tính từ [nowMs]) phải kêu tiếng tích 3-2-1 của mọi pha còn lại. */
    fun countdownCueOffsets(nowMs: Long): List<Double> {
        val start = startedAtMs ?: return emptyList()
        return config.phases.flatMap { phase ->
            val tickCount = min(3, max(1, ceil(phase.duration).toInt()))
            val phaseEndMs = start + (phase.end * 1000).toLong() - accumulatedMs
            (tickCount downTo 1).mapNotNull { secondsLeft ->
                val offset = (phaseEndMs - secondsLeft * 1000L - nowMs) / 1000.0
                if (offset >= 0.05) offset else null
            }
        }
    }

    companion object {
        fun start(config: WorkoutConfig, nowMs: Long) =
            WorkoutSession(config = config.normalized, startedAtMs = nowMs, createdAtMs = nowMs)
    }
}

/**
 * Chặn tiếng tích trùng khi vòng lặp chạy nhiều lần trong cùng một giây.
 * Khoá gồm phiên + mốc cuối pha + số giây nên pause/resume không kêu lại.
 */
class CountdownCueTracker {
    private var lastKey: String? = null

    fun shouldPlay(session: WorkoutSession, nowMs: Long, enabled: Boolean): Boolean {
        if (!enabled || session.startedAtMs == null) return false
        val phase = session.phase(nowMs) ?: return false
        val secondsLeft = ceil(phase.end - session.elapsed(nowMs)).toInt()
        if (secondsLeft !in 1..3) return false
        val key = "${session.id}:${phase.end}:$secondsLeft"
        if (key == lastKey) return false
        lastKey = key
        return true
    }
}

fun workoutTime(seconds: Double): String {
    val value = ceil(max(0.0, seconds)).toInt()
    return if (value >= 3600) {
        String.format(Locale.US, "%d:%02d:%02d", value / 3600, value / 60 % 60, value % 60)
    } else {
        String.format(Locale.US, "%d:%02d", value / 60, value % 60)
    }
}
