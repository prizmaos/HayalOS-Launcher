package com.hayalos.launcher

import android.content.Context
import java.security.MessageDigest

/** Separate shelf visibility preference. Never deletes playback history or provider records. */
internal object ContinueShelfVisibility {
    const val MAX_HIDDEN = 500
    private val digestPattern = Regex("[0-9a-f]{64}")

    fun identity(id: String, packageName: String, sourceId: String, itemId: String): String {
        val fields = if (sourceId.isNotBlank() && itemId.isNotBlank()) listOf("iptv", sourceId, itemId)
            else listOf("provider", packageName, id)
        val key = fields.joinToString("") { "${it.length}:$it" }
        return MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 255) }
    }

    fun identity(entry: MosaicMediaEntry): String =
        identity(entry.id, entry.packageName, entry.sourceId, entry.sourceItemId)

    fun normalize(keys: Collection<String>): Set<String> =
        keys.filter { digestPattern.matches(it) }.distinct().take(MAX_HIDDEN).toSet()

    fun hide(keys: Set<String>, key: String): Set<String> =
        if (key in keys || keys.size >= MAX_HIDDEN || !digestPattern.matches(key)) keys else keys + key

    fun visible(entries: List<MosaicMediaEntry>, hidden: Set<String>): List<MosaicMediaEntry> =
        if (hidden.isEmpty()) entries else entries.filterNot { identity(it) in hidden }
}

internal class ContinueShelfVisibilityStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("hayalos_continue_visibility_v1", Context.MODE_PRIVATE)
    private fun key(profile: HayalProfile): String? = HayTvGuidePolicy.profileKey("hidden_shelf_items", profile.name)

    fun read(profile: HayalProfile): Set<String> = key(profile)?.let { pref ->
        ContinueShelfVisibility.normalize(runCatching { prefs.getStringSet(pref, emptySet()).orEmpty() }.getOrDefault(emptySet()))
    }.orEmpty()

    fun write(profile: HayalProfile, keys: Set<String>) {
        val pref = key(profile) ?: return
        prefs.edit().putStringSet(pref, ContinueShelfVisibility.normalize(keys)).apply()
    }
}
