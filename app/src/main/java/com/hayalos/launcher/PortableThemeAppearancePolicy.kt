package com.hayalos.launcher

/** Portable packs carry only fixed public UI identifiers, never app/package,
 * media, IPTV source IDs, filenames, profiles, credentials or theme labels. */
internal object PortableThemeAppearancePolicy {
    const val MAX_BYTES = 16_384
    const val MAX_VALUES = 256
    private const val HEADER = "HAYALOS_THEME_APPEARANCE_V1"
    private val fixedElements = setOf("top.clock", "top.weather", "top.prayer", "top.adhan", "dock.container", "dock.home", "html.cards")
    private val themePattern = Regex("[A-Za-z0-9_-]{1,80}")
    fun portableKey(key: String, value: Int): Boolean =
        key.substringBeforeLast('.', "") in fixedElements && ThemeAppearancePresetPolicy.validValue(key, value)

    fun encode(themeId: String, values: Map<String, Int>): ByteArray? {
        if (!themePattern.matches(themeId)) return null
        val portable = values.filter { (key, value) -> portableKey(key, value) }
        if (portable.isEmpty() || portable.size > MAX_VALUES) return null
        val text = buildString {
            append(HEADER).append('\n').append("THEME=").append(themeId)
            for ((key, value) in portable.toSortedMap()) append('\n').append(key).append('=').append(value)
        }
        return text.toByteArray(Charsets.US_ASCII).takeIf { it.size <= MAX_BYTES }
    }

    fun decode(bytes: ByteArray, expectedThemeId: String): Map<String, Int>? {
        if (!themePattern.matches(expectedThemeId) || bytes.isEmpty() || bytes.size > MAX_BYTES) return null
        if (bytes.any { b -> b.toInt() != 10 && b.toInt() !in 32..126 }) return null
        val lines = bytes.toString(Charsets.US_ASCII).split('\n')
        if (lines.size !in 3..(MAX_VALUES + 2) || lines[0] != HEADER ||
            lines[1] != "THEME=$expectedThemeId") return null
        val result = linkedMapOf<String, Int>()
        for (line in lines.drop(2)) {
            val equals = line.indexOf('=')
            if (equals <= 0 || equals != line.lastIndexOf('=')) return null
            val key = line.substring(0, equals)
            val raw = line.substring(equals + 1)
            val value = raw.toIntOrNull() ?: return null
            if (value.toString() != raw || !portableKey(key, value) || result.containsKey(key)) return null
            result[key] = value
        }
        return result
    }
}
