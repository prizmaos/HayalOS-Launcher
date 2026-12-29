package com.hayalos.launcher

/** Only numeric, known component appearance fields are portable. No layouts, files or private media. */
internal object ThemeAppearancePresetPolicy {
    const val MAX_VALUES = 1024
    const val MAX_PRESETS = 8
    private val elementPattern = Regex("[a-zA-Z0-9_.-]{1,160}")
    private val colors = setOf("background", "foreground", "border", "shadowColor", "glowColor")
    private val ranges = mapOf(
        "radius" to 5, "width" to 4, "height" to 4, "shadow" to 3, "glow" to 3,
        "animation" to 4, "font" to 4, "iconPack" to 5, "backgroundPack" to 8,
        "borderWidth" to 4, "textSize" to 4, "overlay" to 4, "artworkFit" to 3,
        "artworkPositionX" to 4, "artworkPositionY" to 4, "textAlignment" to 2,
        "textPositionY" to 2, "textPadding" to 4, "titleAlignment" to 2,
        "subtitleAlignment" to 2, "titleTextSize" to 4, "subtitleTextSize" to 4,
        "borderStyle" to 3, "titlePositionY" to 4, "subtitlePositionY" to 4, "artworkZoom" to 4
    )
    val properties = colors + ranges.keys
    fun validName(value: String): String? = value.trim().takeIf {
        it.length in 1..40 && it.none { c -> c.isISOControl() }
    }
    fun validValue(key: String, value: Int): Boolean {
        val element = key.substringBeforeLast('.', "")
        val property = key.substringAfterLast('.')
        if (!elementPattern.matches(element) || element.startsWith('.') || element.endsWith('.') || ".." in element) return false
        return property in colors || ranges[property]?.let { value in 0..it } == true
    }
    fun validValues(values: Map<String, Int>) =
        values.isNotEmpty() && values.size <= MAX_VALUES && values.all { validValue(it.key, it.value) }
    fun extract(all: Map<String, *>, themeId: String, defaultValue: (String) -> Int): Map<String, Int>? {
        val prefix = "$themeId::"
        val result = linkedMapOf<String, Int>()
        for ((key, raw) in all) {
            if (!key.startsWith(prefix) || raw !is Int) continue
            val relative = key.removePrefix(prefix)
            if (!validValue(relative, raw)) continue
            val property = relative.substringAfterLast('.')
            val marker = all[key + "_explicit"]
            val explicit = when (marker) {
                is Boolean -> marker
                null -> raw != defaultValue(property)
                else -> false
            }
            if (explicit) {
                result[relative] = raw
                if (result.size > MAX_VALUES) return null
            }
        }
        return result
    }
}
