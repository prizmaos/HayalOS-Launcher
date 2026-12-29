package com.hayalos.launcher

import java.security.MessageDigest

/** Main preserves legacy keys; child is separate; guest never touches persistent watch history. */
internal object HayTvHistoryScope {
    private fun scoped(base: String, profile: String): String? = when(profile) {
        "MAIN" -> base
        "CHILD" -> "$base.child"
        else -> null
    }
    fun recentKey(profile: String) = scoped("recent_entries_ordered", profile)
    fun lastKey(profile: String) = scoped("last_successful_entry", profile)
    fun historyKey(profile: String) = scoped("home_watch_history_v1", profile)
    fun statsKey(profile: String) = scoped("watch_stats_daily_v1", profile)
    fun mayReadDeviceHistory(profile: String) = profile == "MAIN"

    fun resumeKey(profile: String, source: String, item: String): String? {
        if (source==HAYTV_LOCAL_SAF_SOURCE||source.isBlank() || item.isBlank()) return null
        if (profile == "MAIN") return "resume_${source}_${item}"
        if (profile != "CHILD") return null
        val identity = "${source.length}:$source${item.length}:$item"
        val digest = MessageDigest.getInstance("SHA-256").digest(identity.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 255) }
        return "child_resume_v2_$digest"
    }
}
