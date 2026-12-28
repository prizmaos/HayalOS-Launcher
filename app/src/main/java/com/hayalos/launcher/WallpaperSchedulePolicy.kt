package com.hayalos.launcher

internal data class WallpaperArtSchedule(
    val enabled: Boolean = false,
    val dayHour: Int = 6,
    val nightHour: Int = 18,
    val weekdays: Int = 127,
    val dayArt: GalleryArt = GalleryArt.HORIZON,
    val dayPalette: GalleryPalette = GalleryPalette.OCEAN,
    val nightArt: GalleryArt = GalleryArt.ORBIT,
    val nightPalette: GalleryPalette = GalleryPalette.MONO
) {
    fun valid() = dayHour in 0..23 && nightHour in 0..23 && dayHour != nightHour &&
        weekdays in 1..127 && dayArt != GalleryArt.ALL && nightArt != GalleryArt.ALL
    /** Calendar.DAY_OF_WEEK is Sunday=1 to Saturday=7; use the device's current local day/hour. */
    fun scene(dayOfWeek: Int, hour: Int): String? {
        if (!enabled || !valid() || dayOfWeek !in 1..7 || hour !in 0..23 ||
            weekdays and (1 shl (dayOfWeek - 1)) == 0) return null
        val day = if (dayHour < nightHour) hour >= dayHour && hour < nightHour
            else hour >= dayHour || hour < nightHour
        val art = if (day) dayArt else nightArt
        val palette = if (day) dayPalette else nightPalette
        return "hayal-art://gallery/${art.name}/${palette.name}"
    }
}
