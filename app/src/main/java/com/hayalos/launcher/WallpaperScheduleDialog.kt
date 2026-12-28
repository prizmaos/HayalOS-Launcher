package com.hayalos.launcher

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
internal fun WallpaperScheduleDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    if (AdvancedPrefs.get(context).profile != HayalProfile.MAIN) return
    val initial = remember { WallpaperSchedulePrefs.load(context) }
    var draft by remember { mutableStateOf(initial ?: WallpaperArtSchedule()) }
    val arts = GalleryArt.entries.filter { it != GalleryArt.ALL }
    val palettes = GalleryPalette.entries.toList()
    fun <T> cycle(list: List<T>, current: T) = list[(list.indexOf(current) + 1).coerceAtLeast(0) % list.size]
    fun hourLabel(h: Int) = java.lang.String.format(java.util.Locale.ROOT, "%02d:00", h)
    HayalDialogFocusGuard("wallpaper_art_schedule")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Duvar kâğıdı zamanlaması") },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                if (initial == null) Text("Kayıt okunamadı. Mevcut ayar korunacak.")
                else {
                    Text("Yerel saate göre iki farklı sanat sahnesi. Uygulama açıkken çalışır; kişisel duvar kâğıdını değiştirmez ve internet kullanmaz.")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { draft = draft.copy(enabled = !draft.enabled) }) {
                            Text(if (draft.enabled) "Etkin" else "Kapalı")
                        }
                    }
                    Text("Gündüz • ${hourLabel(draft.dayHour)}")
                    Row {
                        TextButton(onClick = { draft = draft.copy(dayHour = (draft.dayHour + 23) % 24) }) { Text("−1 saat") }
                        TextButton(onClick = { draft = draft.copy(dayHour = (draft.dayHour + 1) % 24) }) { Text("+1 saat") }
                    }
                    TextButton(onClick = { draft = draft.copy(dayArt = cycle(arts, draft.dayArt)) }) { Text("Sahne: ${draft.dayArt.label}") }
                    TextButton(onClick = { draft = draft.copy(dayPalette = cycle(palettes, draft.dayPalette)) }) { Text("Renk: ${draft.dayPalette.label}") }
                    Text("Gece • ${hourLabel(draft.nightHour)}")
                    Row {
                        TextButton(onClick = { draft = draft.copy(nightHour = (draft.nightHour + 23) % 24) }) { Text("−1 saat") }
                        TextButton(onClick = { draft = draft.copy(nightHour = (draft.nightHour + 1) % 24) }) { Text("+1 saat") }
                    }
                    TextButton(onClick = { draft = draft.copy(nightArt = cycle(arts, draft.nightArt)) }) { Text("Sahne: ${draft.nightArt.label}") }
                    TextButton(onClick = { draft = draft.copy(nightPalette = cycle(palettes, draft.nightPalette)) }) { Text("Renk: ${draft.nightPalette.label}") }
                    Text("Çalışacağı günler")
                    listOf(listOf(2 to "Pzt", 3 to "Sal", 4 to "Çar", 5 to "Per"), listOf(6 to "Cum", 7 to "Cmt", 1 to "Paz")).forEach { group ->
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            group.forEach { (day, text) ->
                                val bit = 1 shl (day - 1)
                                FilterChip(selected = draft.weekdays and bit != 0,
                                    onClick = { draft = draft.copy(weekdays = draft.weekdays xor bit) },
                                    label = { Text(text) }, modifier = Modifier.hayTvFocusOutline())
                            }
                        }
                    }
                    if (!draft.valid()) Text("Farklı başlangıç saatleri ve en az bir gün seç.")
                }
            }
        },
        confirmButton = {
            TextButton(enabled = initial != null && draft.valid(), onClick = {
                val ok = initial != null && WallpaperSchedulePrefs.save(context, initial, draft)
                Toast.makeText(context, if (ok) "Zamanlama kaydedildi" else "Zamanlama uygulanamadı", Toast.LENGTH_SHORT).show()
                onDismiss()
            }) { Text("Kaydet") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } }
    )
}
