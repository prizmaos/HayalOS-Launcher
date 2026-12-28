package com.hayalos.launcher

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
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
    val scope = rememberCoroutineScope()
    var exportRequest by remember(theme.id) { mutableStateOf<ThemeAppearancePreset?>(null) }
    var importRequest by remember(theme.id) { mutableStateOf(false) }
    var importedValues by remember(theme.id) { mutableStateOf<Map<String, Int>?>(null) }
    var importedName by remember(theme.id) { mutableStateOf("") }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val request = exportRequest
        exportRequest = null
        if (uri != null && uri.scheme == "content" && request != null && freshOwner() &&
            activeId() == theme.id && ThemeAppearancePresetStore.list(context)?.singleOrNull { it.id == request.id } == request) {
            val bytes = PortableThemeAppearancePolicy.encode(theme.id, request.values)
            if (bytes == null) result(false)
            else scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(bytes); it.flush() } ?: return@runCatching false
                        context.contentResolver.openInputStream(uri)?.use { readPortableAppearance(it)?.contentEquals(bytes) } == true
                    }.getOrDefault(false)
                }
                Toast.makeText(context, if (ok) "Güvenli görünüm paketi kaydedildi" else "Paket doğrulanamadı", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val requested = importRequest
        importRequest = false
        if (uri != null && uri.scheme == "content" && requested && freshOwner() && activeId() == theme.id) scope.launch {
            val values = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = context.contentResolver.openInputStream(uri)?.use(::readPortableAppearance)
                    bytes?.let { PortableThemeAppearancePolicy.decode(it, theme.id) }
                }.getOrNull()
            }
            if (freshOwner() && activeId() == theme.id) {
                if (values == null) Toast.makeText(context, "Geçersiz paket veya farklı tema", Toast.LENGTH_SHORT).show()
                else { importedValues = values; importedName = "Paylaşılan görünüm" }
            }
        }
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
            GlassButton("Güvenli görünüm paketi içe aktar", Icons.Rounded.Bookmark) {
                if (freshOwner() && activeId() == theme.id) {
                    importRequest = true
                    importLauncher.launch(arrayOf("text/plain", "application/octet-stream"))
                }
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
    importedValues?.let { values ->
        HayalDialogFocusGuard("theme_portable_import")
        val (editing, keyboardGate) = rememberTvKeyboardGate()
        AlertDialog(
            onDismissRequest = { importedValues = null },
            title = { Text("Görünüm paketini incele") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${theme.title} • ${values.size} güvenli bileşen ayarı")
                    Text(values.keys.map { it.substringBeforeLast('.') }.distinct().joinToString(", "))
                    Text("Yeni bir yerel kayıt oluşturulur; etkin görünüm otomatik değişmez.")
                    OutlinedTextField(value = importedName, onValueChange = { if (it.length <= 40) importedName = it },
                        modifier = keyboardGate, readOnly = !editing, singleLine = true, label = { Text("Kayıt adı") })
                }
            },
            confirmButton = { TextButton(onClick = {
                val ok = freshOwner() && activeId() == theme.id &&
                    ThemeAppearancePresetStore.importPortable(context, theme.id, importedName, values)
                result(ok)
                if (ok) importedValues = null
            }) { Text("Yeni kayıt olarak ekle") } },
            dismissButton = { TextButton(onClick = { importedValues = null }) { Text("Vazgeç") } }
        )
    }
    selected?.let { preset ->
        HayalDialogFocusGuard("theme_personal_style_apply")
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(if (deleting) "Bu görünüm silinsin mi?" else preset.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (deleting) "Yalnız saklanan görünüm kaldırılır; etkin tema değişmez."
                    else "${preset.values.size} kayıtlı bileşen ayarı bu temaya uygulanır. Aynı öğelerin mevcut ayarları değişebilir; diğer ayarlar ve yerleşim korunur.")
                if (!deleting) {
                    val safeCount = preset.values.count { (key, value) -> PortableThemeAppearancePolicy.portableKey(key, value) }
                    Text("Paylaşılabilir: $safeCount sabit bileşen ayarı. Uygulama, yayın, hesap, içerik ve kişisel kayıt adı pakete girmez.")
                    TextButton(enabled = safeCount > 0, onClick = {
                        if (freshOwner() && activeId() == theme.id &&
                            ThemeAppearancePresetStore.list(context)?.singleOrNull { it.id == preset.id } == preset) {
                            exportRequest = preset
                            selected = null
                            exportLauncher.launch("HayalOS-${theme.id}-gorunum.hayaltheme")
                        }
                    }) { Text("Paketi dışa aktar") }
                }
                }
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

/** Bounded SAF read, never read the rest of an oversized document. */
private fun readPortableAppearance(input: InputStream): ByteArray? {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(1024)
    while (true) {
        val count = input.read(buffer, 0, minOf(buffer.size, PortableThemeAppearancePolicy.MAX_BYTES + 1 - out.size()))
        if (count == -1) return out.toByteArray()
        if (count <= 0) return null
        out.write(buffer, 0, count)
        if (out.size() > PortableThemeAppearancePolicy.MAX_BYTES) return null
    }
}
