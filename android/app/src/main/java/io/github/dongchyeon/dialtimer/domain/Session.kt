package io.github.dongchyeon.dialtimer.domain

enum class SessionKind { FOCUS, SHORT, LONG }

/** A running timer. The dial angle is always derived from [endAt], never stored. */
data class Session(val kind: SessionKind, val durationMin: Int, val endAt: Long) {
    /** Remaining milliseconds, never negative. */
    fun remaining(now: Long): Long = (endAt - now).coerceAtLeast(0L)

    companion object {
        fun create(kind: SessionKind, durationMin: Int, now: Long) =
            Session(kind, durationMin, now + durationMin * 60_000L)
    }
}
