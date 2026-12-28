package com.hayalos.launcher

/** Per-theme presentation only; never changes the notification listener or system indicators. */
internal object NotificationThemeSizePolicy {
    const val DEFAULT_WIDTH = 430
    private val widths = listOf(330, DEFAULT_WIDTH, 540)
    fun key(themeId: String): String = "card_width_dp.theme." + themeId
    fun normalize(value: Int): Int = value.takeIf { it in widths } ?: DEFAULT_WIDTH
    fun next(value: Int): Int = widths[(widths.indexOf(normalize(value)) + 1) % widths.size]
    fun label(value: Int): String = when (normalize(value)) {
        330 -> "Kompakt"
        540 -> "Geniş"
        else -> "Standart"
    }
}
