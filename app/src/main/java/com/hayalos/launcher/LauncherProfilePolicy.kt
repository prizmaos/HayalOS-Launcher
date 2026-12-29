package com.hayalos.launcher

/** Profiles keep owner-managed preferences separate from browsing-only sessions.
 * This policy protects launcher UI and its local store; it is not an Android device lock.
 */
internal object LauncherProfilePolicy {
    fun owner(profile: HayalProfile, guestFlag: Boolean) = profile == HayalProfile.MAIN && !guestFlag
    fun mayOpenRestrictedApp(profile: HayalProfile, hidden: Boolean, permitted: Boolean) =
        profile != HayalProfile.MAIN && !hidden && permitted

    fun layoutKey(profile: HayalProfile, theme: String, field: String): String? {
        if (profile == HayalProfile.GUEST || !theme.matches(Regex("[a-zA-Z0-9_-]{1,80}"))) return null
        if (field !in setOf("list_mode", "groups_visible")) return null
        return "${profile.name}.$theme.$field"
    }
    fun normalizeChildHistory(entries: Map<String, Long>, now: Long): Map<String, Long> =
        entries.entries.filter { (pkg, at) ->
            pkg.matches(Regex("[A-Za-z0-9_.]{1,240}")) && at in 1L..now &&
                now - at <= 30L * 24 * 60 * 60 * 1000
        }.sortedWith(compareByDescending<Map.Entry<String, Long>> { it.value }.thenBy { it.key })
            .take(64).associate { it.key to it.value }
}
