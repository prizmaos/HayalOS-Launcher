package com.hayalos.launcher

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Named appearance snapshots keep the original theme and its actual layout intact. */
@Composable
internal fun ThemeAppearancePresetPanel(ui: UiCtx) {
    val context = LocalContext.current
    val theme = Themes[ui.cfg.theme.intValue.coerceIn(0, Themes.lastIndex)]
    val owner = AdvancedPrefs.get(context).profile == HayalProfile.MAIN && !ui.store.guestMode
    if (!owner) return
    var revision by remember { mutableIntStateOf(0) }
    val data = remember(theme.id, revision) { ThemeAppearancePresetStore.list(context) }
    var adding by remember(theme.id) { mutableStateOf(false) }
    var name by remember(theme.id) { mutableStateOf("") }
    var selected by remember(theme.id) { mutableStateOf<ThemeAppearancePreset?>(null) }
    var deleting by remember(theme.id) { mutableStateOf(false) }
    fun freshOwner() = AdvancedPrefs.get(context).profile == HayalProfile.MAIN && !ui.store.guestMode
    fun activeId() = Themes[ui.cfg.theme.intValue.coerceIn(0, Themes.lastIndex)].id
    fun result(ok: Boolean) {
        Toast.makeText(context, if (ok) "Görünüm kaydı güncellendi" else "İşlem uygulanamadı; kayıtlar korundu", Toast.LENGTH_SHORT).show()
        revision++
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Kişisel tema görünümlerim", color = homeInk(theme))
        Text("Hazır temanın yerleşimini değiştirmeden açıkça özelleştirilmiş bileşen renk, ölçü, yazı ve efektlerini adla sakla. Diğer ayarlar ve temalar korunur.", color = homeMuted(theme))
        if (data == null) {
            Text("Görünüm kayıtları okunamadı; mevcut kayıtlar üzerine yazılmayacak.", color = homeMuted(theme))
        } else {
            val contrastReport = remember(theme.id) { ThemeContrastAuditPolicy.audit(theme) }
            Text("${data.size} / ${ThemeAppearancePresetPolicy.MAX_PRESETS} kayıt • ${theme.title}", color = homeMuted(theme))
            Text(ThemeContrastAuditPolicy.summaryLine(contrastReport), color = homeMuted(theme))
            GlassButton("Geçerli görünümü kaydet", Icons.Rounded.Bookmark) {
                if (freshOwner()) { name = ""; adding = true }
            }
            data.filter { it.themeId == theme.id }.forEach { preset ->
                GlassButton("${preset.name} • ${preset.values.size} ayar", Icons.Rounded.Bookmark) {
                    if (freshOwner()) { selected = preset; deleting = false }
                }
            }
        }
    }
    if (adding) {
        HayalDialogFocusGuard("theme_personal_style_save")
        val (editing, keyboardGate) = rememberTvKeyboardGate()
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text("Görünümü adlandır") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Yalnız bu temanın özelleştirilmiş bileşen ayarları saklanır.")
                    OutlinedTextField(
                        value = name, onValueChange = { if (it.length <= 40) name = it },
                        modifier = keyboardGate, readOnly = !editing,
                        label = { Text("Görünüm adı") }, singleLine = true
                    )
                }
            },
            confirmButton = { TextButton(onClick = {
                result(freshOwner() && activeId() == theme.id && ThemeAppearancePresetStore.save(context, theme.id, name))
                adding = false
            }) { Text("Kaydet") } },
            dismissButton = { TextButton(onClick = { adding = false }) { Text("Vazgeç") } }
        )
    }
    selected?.let { preset ->
        HayalDialogFocusGuard("theme_personal_style_apply")
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(if (deleting) "Bu görünüm silinsin mi?" else preset.name) },
            text = {
                Text(if (deleting) "Yalnız saklanan görünüm kaldırılır; etkin tema değişmez."
                    else "${preset.values.size} kayıtlı bileşen ayarı bu temaya uygulanır. Aynı öğelerin mevcut ayarları değişebilir; diğer ayarlar ve yerleşim korunur.")
            },
            confirmButton = { TextButton(onClick = {
                val ok = freshOwner() && activeId() == theme.id && if (deleting)
                    ThemeAppearancePresetStore.delete(context, preset)
                else ThemeAppearancePresetStore.apply(context, activeId(), preset)
                result(ok)
                selected = null
            }) { Text(if (deleting) "Sil" else "Uygula") } },
            dismissButton = {
                Row {
                    if (!deleting) TextButton(onClick = { deleting = true }) { Text("Kaydı sil") }
                    TextButton(onClick = { selected = null }) { Text("Vazgeç") }
                }
            }
        )
    }
}
