package com.hayalos.launcher

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

internal data class ThemeAppearancePreset(
    val id: String, val themeId: String, val name: String, val values: Map<String, Int>
)

internal object ThemeAppearancePresetStore {
    private const val FILE = "hayalos_theme_appearance_presets"
    private const val KEY = "presets_v1"
    private fun allowed(context: Context) = AdvancedPrefs.get(context).profile == HayalProfile.MAIN
    private fun read(context: Context): List<ThemeAppearancePreset>? {
        if (!allowed(context)) return null
        val raw = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyList()
        return runCatching {
            require(raw.length <= 512_000)
            val arr = JSONArray(raw)
            require(arr.length() <= ThemeAppearancePresetPolicy.MAX_PRESETS)
            val rows = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val id = o.getString("id")
                require(UUID.fromString(id).toString() == id)
                val themeId = o.getString("themeId")
                require(Themes.any { it.id == themeId })
                val name = o.getString("name")
                require(ThemeAppearancePresetPolicy.validName(name) == name)
                val data = o.getJSONObject("values")
                val values = data.keys().asSequence().associateWith { key ->
                    val value = data.get(key)
                    require(value is Int)
                    value
                }
                require(ThemeAppearancePresetPolicy.validValues(values))
                ThemeAppearancePreset(id, themeId, name, values)
            }
            require(rows.map { it.id }.distinct().size == rows.size)
            require(rows.map { it.themeId to it.name.lowercase(java.util.Locale.ROOT) }.distinct().size == rows.size)
            rows
        }.getOrNull()
    }
    fun list(context: Context): List<ThemeAppearancePreset>? = read(context)

    private fun write(context: Context, rows: List<ThemeAppearancePreset>): Boolean {
        if (!allowed(context) || rows.size > ThemeAppearancePresetPolicy.MAX_PRESETS) return false
        val data = JSONArray()
        rows.forEach { row ->
            data.put(JSONObject().put("id", row.id).put("themeId", row.themeId)
                .put("name", row.name).put("values", JSONObject(row.values)))
        }
        val raw = data.toString()
        if (raw.length > 512_000) return false
        return context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, raw).commit()
    }

    fun save(context: Context, themeId: String, rawName: String): Boolean {
        if (!allowed(context) || Themes.none { it.id == themeId }) return false
        val name = ThemeAppearancePresetPolicy.validName(rawName) ?: return false
        val rows = read(context) ?: return false
        if (rows.size >= ThemeAppearancePresetPolicy.MAX_PRESETS ||
            rows.any { it.themeId == themeId && it.name.equals(name, ignoreCase = true) }) return false
        val values = ThemeElementAppearancePrefs.presetValues(context, themeId) ?: return false
        if (!ThemeAppearancePresetPolicy.validValues(values)) return false
        return write(context, rows + ThemeAppearancePreset(UUID.randomUUID().toString(), themeId, name, values))
    }

    fun apply(context: Context, activeThemeId: String, expected: ThemeAppearancePreset): Boolean {
        if (!allowed(context) || activeThemeId != expected.themeId) return false
        val current = read(context)?.singleOrNull { it.id == expected.id } ?: return false
        if (current != expected) return false
        return ThemeElementAppearancePrefs.applyPresetValues(context, activeThemeId, current.values)
    }

    fun review(context:Context,activeThemeId:String,expected:ThemeAppearancePreset):ThemeAppearanceChangePolicy.Review?{
        if(!allowed(context)||activeThemeId!=expected.themeId)return null
        if(read(context)?.singleOrNull{it.id==expected.id}!=expected)return null
        return ThemeElementAppearancePrefs.reviewPreset(context,activeThemeId,expected.values)
    }

    fun applyReviewed(
        context:Context,activeThemeId:String,expected:ThemeAppearancePreset,
        review:ThemeAppearanceChangePolicy.Review,components:Set<String>
    ):Boolean{
        if(!allowed(context)||activeThemeId!=expected.themeId||review.themeId!=activeThemeId)return false
        if(read(context)?.singleOrNull{it.id==expected.id}!=expected||review.requestedValues!=expected.values)return false
        return ThemeElementAppearancePrefs.applyReviewedPreset(context,activeThemeId,review,components)
    }


    /** Save a reviewed portable appearance under a new local name, without applying it. */
    fun importPortable(context: Context, activeThemeId: String, rawName: String, values: Map<String, Int>): Boolean {
        if (!allowed(context) || Themes.none { it.id == activeThemeId } ||
            values.isEmpty() || values.size > PortableThemeAppearancePolicy.MAX_VALUES ||
            values.any { !PortableThemeAppearancePolicy.portableKey(it.key, it.value) }) return false
        val name = ThemeAppearancePresetPolicy.validName(rawName) ?: return false
        val rows = read(context) ?: return false
        if (rows.size >= ThemeAppearancePresetPolicy.MAX_PRESETS ||
            rows.any { it.themeId == activeThemeId && it.name.equals(name, ignoreCase = true) }) return false
        val next = rows + ThemeAppearancePreset(UUID.randomUUID().toString(), activeThemeId, name, values.toMap())
        return write(context, next) && read(context) == next
    }

    fun delete(context: Context, expected: ThemeAppearancePreset): Boolean {
        val rows = read(context) ?: return false
        val current = rows.singleOrNull { it.id == expected.id } ?: return false
        if (current != expected) return false
        return write(context, rows.filterNot { it.id == current.id })
    }
}
