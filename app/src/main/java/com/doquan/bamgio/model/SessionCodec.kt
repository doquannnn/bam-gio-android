package com.doquan.bamgio.model

/**
 * Mã hoá cấu hình/phiên thành chuỗi `khoá=giá trị` để lưu SharedPreferences.
 * Viết tay (không dùng org.json) để test JVM thuần chạy được, không cần thư viện ngoài.
 */
object SessionCodec {
    private fun encode(map: Map<String, Any?>) =
        map.entries.filter { it.value != null }.joinToString(";") { "${it.key}=${it.value}" }

    private fun decode(text: String): Map<String, String> =
        text.split(';').mapNotNull { part ->
            val i = part.indexOf('=')
            if (i <= 0) null else part.substring(0, i) to part.substring(i + 1)
        }.toMap()

    private fun configMap(c: WorkoutConfig) = mapOf(
        "reps" to c.reps, "sets" to c.sets, "work" to c.work,
        "restSet" to c.restSet, "restRep" to c.restRep, "prep" to c.prep,
    )

    private fun configFrom(m: Map<String, String>): WorkoutConfig? {
        val d = WorkoutConfig()
        return runCatching {
            WorkoutConfig(
                reps = m["reps"]?.toInt() ?: d.reps,
                sets = m["sets"]?.toInt() ?: d.sets,
                work = m["work"]?.toInt() ?: d.work,
                restSet = m["restSet"]?.toInt() ?: d.restSet,
                restRep = m["restRep"]?.toInt() ?: d.restRep,
                prep = m["prep"]?.toInt() ?: d.prep,
            ).normalized
        }.getOrNull()
    }

    fun encodeConfig(c: WorkoutConfig): String = encode(configMap(c))
    fun decodeConfig(text: String?): WorkoutConfig? = text?.let { configFrom(decode(it)) }

    fun encodeSession(s: WorkoutSession): String = encode(
        configMap(s.config) + mapOf(
            "id" to s.id,
            "accumulatedMs" to s.accumulatedMs,
            "startedAtMs" to s.startedAtMs,
            "createdAtMs" to s.createdAtMs,
            "finalized" to s.finalized,
        )
    )

    fun decodeSession(text: String?): WorkoutSession? {
        if (text.isNullOrBlank()) return null
        val m = decode(text)
        val config = configFrom(m) ?: return null
        return runCatching {
            WorkoutSession(
                id = m.getValue("id"),
                config = config,
                accumulatedMs = m.getValue("accumulatedMs").toLong(),
                startedAtMs = m["startedAtMs"]?.toLong(),
                createdAtMs = m.getValue("createdAtMs").toLong(),
                finalized = m["finalized"]?.toBoolean() ?: false,
            )
        }.getOrNull()
    }
}
