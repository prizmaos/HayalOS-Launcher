package com.hayalos.launcher

/** Guest is an explicit, narrower and time-bounded authorization, never a normal session. */
internal object HayCastGuestPolicy {
    val allowedMinutes = setOf(15, 30, 60, 120)
    private val guestActions = setOf("up", "down", "left", "right", "ok", "back", "home", "vol_up", "vol_down")
    private val guestPaths = setOf("/status", "/command", "/disconnect")

    data class Window(val minutes: Int, val startWall: Long, val startElapsed: Long, val endWall: Long, val endElapsed: Long)

    fun create(minutes: Int, wall: Long, elapsed: Long): Window? {
        if (minutes !in allowedMinutes || wall < 0 || elapsed < 0) return null
        val length = minutes * 60_000L
        if (wall > Long.MAX_VALUE - length || elapsed > Long.MAX_VALUE - length) return null
        return Window(minutes, wall, elapsed, wall + length, elapsed + length)
    }

    fun remainingMillis(window: Window?, wall: Long, elapsed: Long): Long {
        if (window == null || wall < window.startWall || elapsed < window.startElapsed) return 0L
        if (wall >= window.endWall || elapsed >= window.endElapsed) return 0L
        return minOf(window.endWall - wall, window.endElapsed - elapsed)
    }

    fun allowsPath(path: String): Boolean = path in guestPaths
    fun allowsAction(action: String): Boolean = action in guestActions || action.matches(Regex("digit_[0-9]"))
}
