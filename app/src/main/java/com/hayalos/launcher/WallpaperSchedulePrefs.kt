package com.hayalos.launcher

import android.content.Context
import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import java.util.Calendar

internal object WallpaperSchedulePrefs {
    private const val FILE = "hayalos_wallpaper_art_schedule"
    var revision by mutableIntStateOf(0)
        private set
    private fun owner(context: Context) = AdvancedPrefs.get(context).profile == HayalProfile.MAIN
    fun load(context: Context): WallpaperArtSchedule? {
        if (!owner(context)) return null
        val p = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        return runCatching {
            WallpaperArtSchedule(
                p.getBoolean("enabled", false), p.getInt("dayHour", 6), p.getInt("nightHour", 18),
                p.getInt("weekdays", 127),
                GalleryArt.valueOf(p.getString("dayArt", GalleryArt.HORIZON.name)!!),
                GalleryPalette.valueOf(p.getString("dayPalette", GalleryPalette.OCEAN.name)!!),
                GalleryArt.valueOf(p.getString("nightArt", GalleryArt.ORBIT.name)!!),
                GalleryPalette.valueOf(p.getString("nightPalette", GalleryPalette.MONO.name)!!)
            ).takeIf { it.valid() }
        }.getOrNull()
    }
    fun save(context: Context, expected: WallpaperArtSchedule, value: WallpaperArtSchedule): Boolean {
        if (!owner(context) || !value.valid()) return false
        val current = load(context)
        if (current != expected) return false
        if (!context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
                .putBoolean("enabled", value.enabled)
                .putInt("dayHour", value.dayHour).putInt("nightHour", value.nightHour)
                .putInt("weekdays", value.weekdays)
                .putString("dayArt", value.dayArt.name).putString("dayPalette", value.dayPalette.name)
                .putString("nightArt", value.nightArt.name).putString("nightPalette", value.nightPalette.name)
                .commit()) return false
        revision++
        return true
    }
}

@Composable
internal fun rememberScheduledWallpaper(context: Context, base: String?): String? {
    val owner = AdvancedPrefs.get(context).profile == HayalProfile.MAIN
    val schedule = remember(owner, WallpaperSchedulePrefs.revision) {
        if (owner) WallpaperSchedulePrefs.load(context) else null
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(owner, schedule, lifecycle) {
        if (owner && schedule?.enabled == true) lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = System.currentTimeMillis()
                delay(60_000L - (now % 60_000L))
            }
        }
    }
    if (!owner || schedule?.enabled != true) return base
    val cal = Calendar.getInstance().apply { timeInMillis = now }
    return schedule.scene(cal.get(Calendar.DAY_OF_WEEK), cal.get(Calendar.HOUR_OF_DAY)) ?: base
}
