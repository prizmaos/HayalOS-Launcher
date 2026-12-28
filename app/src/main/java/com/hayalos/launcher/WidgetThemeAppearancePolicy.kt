package com.hayalos.launcher

internal object WidgetThemeAppearancePolicy {
    fun key(themeId: String, field: String) = "theme.$themeId.$field"

    data class Clock(val style: Int = 0, val color: Int = -1, val size: Int = 1, val position: Int = 1) {
        fun sizeScale() = when (size) { 0 -> .78f; 2 -> 1.18f; 3 -> 1.38f; else -> 1f }
    }
    data class Weather(val enabled: Boolean, val style: Int = 1, val color: Int = 0, val intensity: Int = 1)

    val clockDefaults = mapOf("style" to 0, "color" to -1, "size" to 1, "position" to 1)
    val weatherDefaults = mapOf("style" to 1, "color" to 0, "intensity" to 1)
    private val clockRanges = mapOf("style" to 0..49, "color" to -1..13, "size" to 0..3, "position" to 0..2)
    private val weatherRanges = mapOf("style" to 0..2, "color" to 0..5, "intensity" to 0..2)

    fun clockValue(field: String, value: Int): Int? = clockRanges[field]?.let { value.coerceIn(it) }
    fun weatherValue(field: String, value: Int): Int? = weatherRanges[field]?.let { value.coerceIn(it) }

    fun clock(legacy: Map<String, Int>, scoped: Map<String, Int>): Clock {
        fun v(field: String) = clockValue(field, scoped[field] ?: legacy[field] ?: clockDefaults.getValue(field))!!
        return Clock(v("style"), v("color"), v("size"), v("position"))
    }

    fun weather(legacy: Map<String, Int>, scoped: Map<String, Int>, legacyEnabled: Boolean?,
                scopedEnabled: Boolean?, legacyVisible: Boolean): Weather {
        fun v(field: String) = weatherValue(field, scoped[field] ?: legacy[field] ?: weatherDefaults.getValue(field))!!
        // Approved reference layouts historically omitted the effect. Only explicit theme opt-in enables it.
        return Weather(scopedEnabled ?: (legacyVisible && (legacyEnabled ?: true)),v("style"),v("color"),v("intensity"))
    }
}
