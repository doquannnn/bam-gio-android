package com.doquan.bamgio.data

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import java.time.Instant
import java.time.ZoneId

/**
 * Tương đương HealthWorkout.swift: chỉ xin quyền GHI buổi tập (ExerciseSession), không đọc
 * dữ liệu sức khoẻ nào. Trên Android, việc giữ app chạy nền do foreground service đảm nhận,
 * nên Health Connect chỉ dùng để lưu kết quả khi kết thúc.
 */
class HealthConnectWriter(private val context: Context) {
    val permissions: Set<String> = setOf(HealthPermission.getWritePermission(ExerciseSessionRecord::class))

    val isAvailable: Boolean
        get() = HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE

    private val client: HealthConnectClient? by lazy {
        if (isAvailable) HealthConnectClient.getOrCreate(context) else null
    }

    suspend fun hasPermission(): Boolean {
        val c = client ?: return false
        return c.permissionController.getGrantedPermissions().containsAll(permissions)
    }

    /** Ghi một buổi tập thể lực; trả về id bản ghi. Ném lỗi để store báo cho người dùng. */
    suspend fun saveWorkout(startMs: Long, endMs: Long, title: String): String {
        val c = client ?: throw IllegalStateException("Health Connect isn’t available on this phone.")
        if (!hasPermission()) throw SecurityException("Permission to write exercise to Health Connect is off.")
        val start = Instant.ofEpochMilli(startMs)
        val end = Instant.ofEpochMilli(maxOf(endMs, startMs + 1000))
        val zone = ZoneId.systemDefault().rules
        return c.insertRecords(
            listOf(
                ExerciseSessionRecord(
                    startTime = start,
                    startZoneOffset = zone.getOffset(start),
                    endTime = end,
                    endZoneOffset = zone.getOffset(end),
                    exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
                    title = title,
                    metadata = Metadata.activelyRecorded(Device(type = Device.TYPE_PHONE)),
                )
            )
        ).recordIdsList.single()
    }

    /** Xoá bản ghi do chính app tạo (chỉ cần quyền ghi). Dùng cho test trên máy thật. */
    suspend fun deleteWorkout(id: String) {
        val c = client ?: return
        c.deleteRecords(ExerciseSessionRecord::class, recordIdsList = listOf(id), clientRecordIdsList = emptyList())
    }
}
