package com.hayalos.launcher

/** Exact sRGB ARGB input; never interpret ambiguous RGBA or arbitrary strings. */
internal object ThemeCustomColorPolicy {
    private val hex = Regex("#?[0-9A-Fa-f]{6}(?:[0-9A-Fa-f]{2})?")
    fun parse(input: String): Int? {
        val trimmed = input.trim()
        if (!hex.matches(trimmed)) return null
        val digits = trimmed.removePrefix("#")
        val parsed = digits.toLongOrNull(16) ?: return null
        return (if (digits.length == 6) parsed or 0xFF000000L else parsed).toInt()
    }
    fun format(color: Int): String = "#" + color.toUInt().toString(16).uppercase(java.util.Locale.ROOT).padStart(8,'0')
}
