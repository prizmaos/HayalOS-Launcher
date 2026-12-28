package com.hayalos.launcher

import android.content.Context

/** Local, opt-in reading durations. Only opaque book keys and bounded page durations are stored. */
internal object HayBookReadingPaceStore {
    private const val PREFS = "haybook_reading_pace_v1"
    private const val LIMIT_PER_PROFILE = 64

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun allowed(ctx: Context, profile: String): Boolean =
        HayBookReadingPacePolicy.profileKey(profile) != null &&
            HayalSections.enabled(ctx, "book") &&
            AdvancedPrefs.get(ctx).profile.name == profile

    fun enabled(ctx: Context, profile: String): Boolean =
        allowed(ctx, profile) && runCatching { prefs(ctx).getBoolean("enabled.$profile", false) }.getOrDefault(false)

    @Synchronized fun setEnabled(ctx: Context, profile: String, value: Boolean): Boolean {
        if (!allowed(ctx, profile)) return false
        return runCatching {
            allowed(ctx, profile) && prefs(ctx).edit().putBoolean("enabled.$profile", value).commit() &&
                allowed(ctx, profile) && enabled(ctx, profile) == value
        }.getOrDefault(false)
    }

    @Synchronized fun read(ctx: Context, profile: String, bookId: String): List<Long>? {
        if (!allowed(ctx, profile)) return null
        val key = HayBookReadingPacePolicy.bookKey(profile, bookId) ?: return null
        return runCatching {
            HayBookReadingPacePolicy.decode(prefs(ctx).getString(key, null)).takeIf { allowed(ctx, profile) }
        }.getOrNull()
    }

    @Synchronized fun append(ctx: Context, profile: String, bookId: String, seconds: Long): Boolean {
        if (!enabled(ctx, profile)) return false
        val key = HayBookReadingPacePolicy.bookKey(profile, bookId) ?: return false
        return runCatching {
            val p = prefs(ctx)
            if (!p.contains(key) && p.all.keys.count { it.startsWith("pace.$profile.") } >= LIMIT_PER_PROFILE) return false
            if (HayBookLibrary.books(ctx).none { it.id == bookId }) return false
            val current = read(ctx, profile, bookId) ?: return false
            val next = HayBookReadingPacePolicy.append(current, seconds) ?: return false
            enabled(ctx, profile) && p.edit().putString(key, next.joinToString(",")).commit() &&
                read(ctx, profile, bookId) == next
        }.getOrDefault(false)
    }

    @Synchronized fun clear(ctx: Context, profile: String, bookId: String): Boolean {
        if (!allowed(ctx, profile)) return false
        val key = HayBookReadingPacePolicy.bookKey(profile, bookId) ?: return false
        // Explicit per-book reset can clear malformed records; never touches other books or profiles.
        return runCatching {
            allowed(ctx, profile) && prefs(ctx).edit().remove(key).commit() &&
                allowed(ctx, profile) && !prefs(ctx).contains(key)
        }.getOrDefault(false)
    }
}
