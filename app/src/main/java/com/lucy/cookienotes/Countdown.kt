package com.lucy.cookienotes

/** Teks dan warna hitung mundur, dihitung dari sisa waktu (ms). Tanpa dependensi Android. */
object Countdown {
    const val MINUTE = 60_000L
    const val HOUR = 60 * MINUTE
    const val DAY = 24 * HOUR

    enum class Level { GREEN, YELLOW, RED, DONE }

    private fun ceilDiv(a: Long, b: Long) = (a + b - 1) / b

    fun text(remaining: Long): String = when {
        remaining <= 0 -> "Selesai ✅"
        remaining >= DAY -> "${ceilDiv(remaining, DAY)} day left"
        remaining >= HOUR -> "${remaining / HOUR} jam left"
        else -> "${minOf(59L, ceilDiv(remaining, MINUTE))} menit left"
    }

    fun level(remaining: Long): Level = when {
        remaining <= 0 -> Level.DONE
        remaining < DAY -> Level.RED
        remaining <= 3 * DAY -> Level.YELLOW
        else -> Level.GREEN
    }
}
