package com.hayalos.launcher

import android.content.Context
import android.content.SharedPreferences
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember

/** Every visible editor and renderer observes the actual theme namespace, never a single mutable
 * last-loaded theme. Legacy unscoped values remain a read-only fallback for existing installations. */
private val widgetAppearanceRevision = mutableIntStateOf(0)
private fun allowedWidgetTheme(context: Context, themeId: String): Boolean =
    AdvancedPrefs.get(context).profile == HayalProfile.MAIN &&
        ThemeAppearanceScope.currentId() == themeId && Themes.any { it.id == themeId }

private fun allowedOrWarn(context: Context, themeId: String): Boolean {
    if (allowedWidgetTheme(context, themeId)) return true
    Toast.makeText(context, "Bu ayar yalnız ana kullanıcının etkin temasında değiştirilebilir.", Toast.LENGTH_SHORT).show()
    return false
}

private fun SharedPreferences.safeInt(key: String): Int? = runCatching {
    if (contains(key)) getInt(key, 0) else null
}.getOrNull()
private fun SharedPreferences.safeBool(key: String): Boolean? = runCatching {
    if (contains(key)) getBoolean(key, false) else null
}.getOrNull()
private fun SharedPreferences.collectInts(fields: Set<String>, themeId: String? = null): Map<String, Int> =
    fields.mapNotNull { field -> safeInt(themeId?.let { WidgetThemeAppearancePolicy.key(it,field) } ?: field)?.let { field to it } }.toMap()

@Composable
private fun <T> observeWidgetLook(context: Context, file: String, themeId: String, read: (SharedPreferences) -> T): T {
    val preferences = remember(context, file) { context.getSharedPreferences(file, Context.MODE_PRIVATE) }
    val localRevision = remember(preferences, themeId) { mutableIntStateOf(0) }
    DisposableEffect(preferences, themeId) {
        val prefix = "theme.$themeId."
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || !key.startsWith("theme.") || key.startsWith(prefix)) localRevision.intValue++
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        onDispose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return remember(preferences, themeId, localRevision.intValue, widgetAppearanceRevision.intValue) { read(preferences) }
}

internal object ClockAppearancePrefs {
    private const val FILE = "hayalos_clock_appearance"
    @Composable
    fun appearance(context: Context, themeId: String): WidgetThemeAppearancePolicy.Clock =
        observeWidgetLook(context, FILE, themeId) { p ->
            WidgetThemeAppearancePolicy.clock(p.collectInts(WidgetThemeAppearancePolicy.clockDefaults.keys),
                p.collectInts(WidgetThemeAppearancePolicy.clockDefaults.keys,themeId))
        }

    fun set(context: Context, themeId: String, field: String, value: Int) {
        val normalized = WidgetThemeAppearancePolicy.clockValue(field,value) ?: return
        if (!allowedOrWarn(context,themeId)) return
        val p = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        p.edit().putInt(WidgetThemeAppearancePolicy.key(themeId,field),normalized).apply()
        widgetAppearanceRevision.intValue++
    }

    fun resetTheme(context: Context, themeId: String) {
        if (!allowedOrWarn(context,themeId)) return
        val editor = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
        WidgetThemeAppearancePolicy.clockDefaults.forEach { (field,value) ->
            editor.putInt(WidgetThemeAppearancePolicy.key(themeId,field),value)
        }
        editor.apply()
        widgetAppearanceRevision.intValue++
    }

    /** Existing user-confirmed all-Launcher reset. */
    fun reset(context: Context) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().clear().apply()
        widgetAppearanceRevision.intValue++
    }
}

internal object WeatherAppearancePrefs {
    private const val FILE = "hayalos_weather_appearance"
    @Composable
    fun appearance(context: Context, theme: AppTheme): WidgetThemeAppearancePolicy.Weather =
        observeWidgetLook(context, FILE, theme.id) { p ->
            val legacyVisible = !theme.isArtReferenceTheme() && !theme.isSignatureTheme()
            WidgetThemeAppearancePolicy.weather(p.collectInts(WidgetThemeAppearancePolicy.weatherDefaults.keys),
                p.collectInts(WidgetThemeAppearancePolicy.weatherDefaults.keys,theme.id),
                p.safeBool("enabled"),p.safeBool(WidgetThemeAppearancePolicy.key(theme.id,"enabled")),legacyVisible)
        }

    fun set(context: Context, theme: AppTheme, field: String, value: Int) {
        val themeId = theme.id
        val normalized = if (field == "enabled") value else WidgetThemeAppearancePolicy.weatherValue(field,value) ?: return
        if (!allowedOrWarn(context,themeId)) return
        val editor = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
        val key = WidgetThemeAppearancePolicy.key(themeId,field)
        if (field == "enabled") editor.putBoolean(key,normalized != 0) else editor.putInt(key,normalized)
        editor.apply()
        widgetAppearanceRevision.intValue++
    }

    fun resetTheme(context: Context, theme: AppTheme) {
        val themeId = theme.id
        if (!allowedOrWarn(context,themeId)) return
        val editor = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
        WidgetThemeAppearancePolicy.weatherDefaults.forEach { (field,value) ->
            editor.putInt(WidgetThemeAppearancePolicy.key(themeId,field),value)
        }
        editor.putBoolean(WidgetThemeAppearancePolicy.key(themeId,"enabled"), !theme.isArtReferenceTheme() && !theme.isSignatureTheme())
        editor.apply()
        widgetAppearanceRevision.intValue++
    }

    /** Existing user-confirmed all-Launcher reset. */
    fun reset(context: Context) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().clear().apply()
        widgetAppearanceRevision.intValue++
    }
}
