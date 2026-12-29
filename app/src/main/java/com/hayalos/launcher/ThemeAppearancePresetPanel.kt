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
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp

/** Named appearance snapshots keep the original theme and its actual layout intact. */
@Composable
internal fun ThemeAppearancePresetPanel(ui: UiCtx) {
    val context = LocalContext.current
    val theme = Themes[ui.cfg.theme.intValue.coerceIn(0, Themes.lastIndex)]
    val owner = AdvancedPrefs.get(context).profile == HayalProfile.MAIN && !ui.store.guestMode
    if (!owner) return
    var revision by remember { mutableIntStateOf(0) }
    var localAssetsOpen by remember(theme.id){mutableStateOf(false)}
    var layerReviewOpen by remember(theme.id){mutableStateOf(false)}
    var fontLibraryOpen by remember(theme.id){mutableStateOf(false)}
    var posterLayersOpen by remember(theme.id){mutableStateOf(false)}
    var moduleLayersOpen by remember(theme.id){mutableStateOf(false)}
    val data = remember(theme.id, revision) { ThemeAppearancePresetStore.list(context) }
    var adding by remember(theme.id) { mutableStateOf(false) }
    var name by remember(theme.id) { mutableStateOf("") }
    var selected by remember(theme.id) { mutableStateOf<ThemeAppearancePreset?>(null) }
    var deleting by remember(theme.id) { mutableStateOf(false) }
    var reviewed by remember(theme.id) { mutableStateOf<ThemeAppearanceChangePolicy.Review?>(null) }
    var components by remember(theme.id) { mutableStateOf<Set<String>>(emptySet()) }
    val history=remember(theme.id,revision){ThemeElementAppearancePrefs.presetHistory(context,theme.id)}
    val availableUndo=remember(theme.id,revision){ThemeElementAppearancePrefs.presetUndo(context,theme.id)}
    var pendingUndo by remember(theme.id){mutableStateOf<ThemeAppearanceChangePolicy.Undo?>(null)}
    fun freshOwner() = AdvancedPrefs.get(context).profile == HayalProfile.MAIN && !ui.store.guestMode
    fun activeId() = Themes[ui.cfg.theme.intValue.coerceIn(0, Themes.lastIndex)].id
    fun refreshReview(preset:ThemeAppearancePreset){
        reviewed=if(freshOwner()&&activeId()==theme.id)ThemeAppearancePresetStore.review(context,theme.id,preset)else null
        components=reviewed?.components?.toSet().orEmpty()
    }
    fun result(ok: Boolean) {
        Toast.makeText(context, if (ok) "Görünüm kaydı güncellendi" else "İşlem uygulanamadı; kayıtlar korundu", Toast.LENGTH_SHORT).show()
        revision++
    }
    val scope = rememberCoroutineScope()
    var exportRequest by remember(theme.id) { mutableStateOf<ThemeAppearancePreset?>(null) }
    var importRequest by remember(theme.id) { mutableStateOf(false) }
    var importedValues by remember(theme.id) { mutableStateOf<Map<String, Int>?>(null) }
    var importedName by remember(theme.id) { mutableStateOf("") }
    var importedOrigin by remember(theme.id){mutableStateOf("")}
    var catalogueOpen by remember(theme.id){mutableStateOf(false)}
    var copyOpen by remember(theme.id){mutableStateOf(false)}
    var copySource by remember(theme.id){mutableStateOf<ThemeAppearancePreset?>(null)}
    var copyComponents by remember(theme.id){mutableStateOf<Set<String>>(emptySet())}
    var historyOpen by remember(theme.id){mutableStateOf(false)}
    val config=LocalConfiguration.current
    val windowLayout=PremiumHomeLayout.forWindow(theme.id,config.screenWidthDp.toFloat(),config.screenHeightDp.toFloat())
    fun availableAreas():Set<ThemeAddonCatalog.Area> = buildSet{
        if(windowLayout==PremiumHomeLayout.CLASSIC&&!theme.isArtReferenceTheme()&&!theme.isSignatureTheme())
            add(ThemeAddonCatalog.Area.CLASSIC_HEADER)
        if(ui.live.dockOrientation!=DockOrientation.VERTICAL&&!theme.isArtReferenceTheme())
            add(ThemeAddonCatalog.Area.HORIZONTAL_DOCK)
        if(windowLayout.htmlReference)add(ThemeAddonCatalog.Area.HTML_CARDS)
    }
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
                else { importedValues = values; importedName = "Paylaşılan görünüm"; importedOrigin="Dosya paketi" }
            }
        }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Kişisel tema görünümlerim", color = homeInk(theme))
        Text("Hazır temanın yerleşimini değiştirmeden açıkça özelleştirilmiş bileşen renk, ölçü, yazı ve efektlerini adla sakla. Diğer ayarlar ve temalar korunur.", color = homeMuted(theme))
        GlassButton("Yerel lisanslı ikon ve yazı tipi", Icons.Rounded.Bookmark){if(freshOwner()&&activeId()==theme.id)localAssetsOpen=true}
        GlassButton("Tema katmanları • incele / sıfırla",Icons.Rounded.Bookmark){if(freshOwner()&&activeId()==theme.id)layerReviewOpen=true}
        GlassButton("Yerel yazı tipi kütüphanesi",Icons.Rounded.Bookmark){if(freshOwner()&&activeId()==theme.id)fontLibraryOpen=true}
        GlassButton("Afiş katman sırası ve 3B perspektif",Icons.Rounded.Bookmark){if(freshOwner()&&activeId()==theme.id)posterLayersOpen=true}
        GlassButton("HayPlayer, HayCast ve HayBook katmanları",Icons.Rounded.Bookmark){if(freshOwner()&&activeId()==theme.id)moduleLayersOpen=true}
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
            GlassButton("Tema eklenti kataloğu", Icons.Rounded.Bookmark) {
                if(freshOwner()&&activeId()==theme.id)catalogueOpen=true
            }
            GlassButton("Diğer temadan bileşen kopyala",Icons.Rounded.Bookmark){
                if(freshOwner()&&activeId()==theme.id){copySource=null;copyComponents=emptySet();copyOpen=true}
            }
            if(history==null)Text("Görünüm geçmişi okunamadı; mevcut kayıtlar korunuyor.",color=homeMuted(theme))
            else if(history.isNotEmpty())GlassButton("Görünüm geçmişi • ${history.size} / ${ThemeAppearanceRevisionHistory.LIMIT}",Icons.Rounded.Restore){
                historyOpen=true
            }
            if(availableUndo!=null)GlassButton("Son görünümü geri al • ${availableUndo.fields.size} ayar",Icons.Rounded.Restore){
                if(freshOwner()&&activeId()==theme.id)pendingUndo=ThemeElementAppearancePrefs.presetUndo(context,theme.id)
            }
            data.filter { it.themeId == theme.id }.forEach { preset ->
                GlassButton("${preset.name} • ${preset.values.size} ayar", Icons.Rounded.Bookmark) {
                    if (freshOwner() && activeId()==theme.id) { selected = preset; deleting = false; refreshReview(preset) }
                }
            }
        }
    }
    if(layerReviewOpen)ThemeLayerReviewDialog(theme.id,{freshOwner()&&activeId()==theme.id},{revision++},{layerReviewOpen=false})
    if(posterLayersOpen)MediaPosterLayerStudio(theme.id,{freshOwner()&&activeId()==theme.id},{posterLayersOpen=false})
    if(moduleLayersOpen)ModuleLayerStudio(theme.id,{freshOwner()&&activeId()==theme.id},{moduleLayersOpen=false})
    if(fontLibraryOpen)HayalFontLibraryDialog(theme.id,{freshOwner()&&activeId()==theme.id},{fontLibraryOpen=false})
    if(localAssetsOpen)HayalThemeAssetPanel(theme.id,{freshOwner()&&activeId()==theme.id},{localAssetsOpen=false})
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
    if(historyOpen){
        HayalDialogFocusGuard("theme_revision_history")
        AlertDialog(onDismissRequest={historyOpen=false},title={Text("Görünüm değişiklik geçmişi")},
            text={
                Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Text("En son ${ThemeAppearanceRevisionHistory.LIMIT} onaylı görünüm işlemi. Geri alma en yeni işlemden sırasıyla yapılır.")
                    history.orEmpty().forEachIndexed{index,record->
                        val date=if(record.timestamp==0L)"Önceki sürüm kaydı"else java.text.DateFormat.getDateTimeInstance().format(java.util.Date(record.timestamp))
                        Text("${index+1}. $date • ${record.undo.fields.size} alan")
                        Text(record.undo.fields.map{it.component}.distinct().take(4).joinToString(", "))
                    }
                    if(availableUndo==null)Text("Son işlemden sonra ilgili alanlar değişmiş; geçmiş korundu ancak geri alma güvenli değil.")
                }
            },
            confirmButton={TextButton(enabled=availableUndo!=null,onClick={
                if(freshOwner()&&activeId()==theme.id){historyOpen=false;pendingUndo=ThemeElementAppearancePrefs.presetUndo(context,theme.id)}
            }){Text("Son işlemi geri al")}},dismissButton={TextButton(onClick={historyOpen=false}){Text("Kapat")}})
    }
    if(copyOpen){
        HayalDialogFocusGuard("theme_copy_components")
        val source=copySource
        val compatible=if(source==null)emptyMap()else ThemeComponentCopyPolicy.compatible(source.values,availableAreas())
        AlertDialog(onDismissRequest={copyOpen=false},title={Text("Başka temadan bileşen görünümü")},
            text={
                Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Text("Yalnız hedef yerleşimde kullanılan sabit bileşenlerin renk, boyut ve stil değerleri. İçerikler, kişisel medya, kaynaklar ve ana yerleşim taşınmaz.")
                    if(source==null){
                        val sources=data.orEmpty().filter{it.themeId!=theme.id&&ThemeComponentCopyPolicy.compatible(it.values,availableAreas()).isNotEmpty()}
                        if(sources.isEmpty())Text("Başka temalarda uyumlu kayıt bulunamadı.")
                        sources.forEach{preset->
                            val sourceTitle=Themes.firstOrNull{it.id==preset.themeId}?.title?:preset.themeId
                            GlassButton("$sourceTitle • ${preset.name}",Icons.Rounded.Bookmark){
                                copySource=preset
                                copyComponents=ThemeComponentCopyPolicy.compatible(preset.values,availableAreas()).keys.map{it.substringBeforeLast('.')}.toSet()
                            }
                        }
                    }else{
                        Text(source.name+" • "+compatible.size+" uyumlu ayar")
                        compatible.keys.groupBy{it.substringBeforeLast('.')}.forEach{(component,fields)->
                            GlassButton("$component • ${fields.size}",Icons.Rounded.Bookmark,selected=component in copyComponents){
                                copyComponents=if(component in copyComponents)copyComponents-component else copyComponents+component
                            }
                        }
                        TextButton(onClick={copySource=null;copyComponents=emptySet()}){Text("Kaynak değiştir")}
                    }
                }
            },
            confirmButton={TextButton(enabled=source!=null&&copyComponents.isNotEmpty(),onClick={
                if(source!=null&&freshOwner()&&activeId()==theme.id&&ThemeAppearancePresetStore.list(context)?.singleOrNull{it.id==source.id}==source){
                    val chosen=ThemeComponentCopyPolicy.select(ThemeComponentCopyPolicy.compatible(source.values,availableAreas()),copyComponents)
                    if(chosen.isNotEmpty()){
                        importedValues=chosen;importedName=("Kopya "+source.name).take(40)
                        importedOrigin="Yerel tema kaydından seçilmiş bileşenler"
                        copyOpen=false
                    }
                }else result(false)
            }){Text("Farkları incele")}},dismissButton={TextButton(onClick={copyOpen=false}){Text("Vazgeç")}})
    }
    if(catalogueOpen){
        HayalDialogFocusGuard("theme_addon_catalogue")
        AlertDialog(onDismissRequest={catalogueOpen=false},title={Text("Yerel tema eklentileri")},
            text={
                Column(Modifier.heightIn(max=380.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Text("HayalOS ile gelen özgün sayısal ayar paketleri. Dış dosya, ağ, kod veya ek izin içermez. Uygulamadan önce inceleme ve yerel kayıt gerekir.")
                    val packs=ThemeAddonCatalog.list(availableAreas())
                    if(packs.isEmpty())Text("Bu ekran düzenine uygun yerel paket yok.")
                    packs.forEach{pack->
                        Text(pack.name+" • v"+pack.version)
                        Text(pack.area.label+" • "+pack.description)
                        TextButton(onClick={
                            if(freshOwner()&&activeId()==theme.id){
                                val values=ThemeAddonCatalog.reviewedValues(theme.id,pack.id,availableAreas())
                                if(values!=null){
                                    importedValues=values;importedName=pack.name
                                    importedOrigin="HayalOS yerel veri paketi • v${pack.version} • ${pack.area.label}"
                                    catalogueOpen=false
                                }else result(false)
                            }
                        }){Text("Paketi incele")}
                    }
                }
            },confirmButton={TextButton(onClick={catalogueOpen=false}){Text("Kapat")}})
    }
    importedValues?.let { values ->
        HayalDialogFocusGuard("theme_portable_import")
        val (editing, keyboardGate) = rememberTvKeyboardGate()
        val importReview=remember(theme.id,values){ThemeElementAppearancePrefs.reviewPreset(context,theme.id,values)}
        AlertDialog(
            onDismissRequest = { importedValues = null },
            title = { Text("Görünüm paketini incele") },
            text = {
                Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState()),verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${theme.title} • ${values.size} güvenli bileşen ayarı")
                    if(importedOrigin.isNotBlank())Text(importedOrigin)
                    if(importReview!=null)ThemePresetChangePanel(importReview,emptySet(),null)
                    else Text("Mevcut görünümle karşılaştırma yapılamadı.")
                    Text("Yeni bir yerel kayıt oluşturulur; etkin görünüm otomatik değişmez. Uygulamadan önce yeniden karşılaştırılır.")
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
                Column(Modifier.heightIn(max=380.dp).verticalScroll(rememberScrollState()),verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (deleting) "Yalnız saklanan görünüm kaldırılır; etkin tema değişmez."
                    else "Yalnız seçtiğin bileşenlerin farklı kayıtları uygulanır; diğer ayarlar ve yerleşim korunur.")
                if (!deleting) {
                    val review=reviewed
                    if(review!=null)ThemePresetChangePanel(review,components){components=it}
                    else Text("Farklar okunamadı; görünüm uygulanamaz.")
                    TextButton(onClick={refreshReview(preset)}){Text("Güncel farkları hesapla")}
                    Text("Son başarılı görünüm uygulaması, değiştirilen alanlar sonradan düzenlenmediyse geri alınabilir.")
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
            confirmButton = { TextButton(enabled=deleting||(reviewed!=null&&components.isNotEmpty()),onClick = {
                val review=reviewed
                val ok = freshOwner() && activeId() == theme.id && if (deleting)
                    ThemeAppearancePresetStore.delete(context, preset)
                else review!=null&&ThemeAppearancePresetStore.applyReviewed(context,activeId(),preset,review,components)
                result(ok)
                if(ok)selected=null
                else if(!deleting)refreshReview(preset)
            }) { Text(if (deleting) "Sil" else "Seçilenleri uygula") } },
            dismissButton = {
                Row {
                    if (!deleting) TextButton(onClick = { deleting = true }) { Text("Kaydı sil") }
                    TextButton(onClick = { selected = null }) { Text("Vazgeç") }
                }
            }
        )
    }
    pendingUndo?.let{undo->
        HayalDialogFocusGuard("theme_preset_undo")
        AlertDialog(onDismissRequest={pendingUndo=null},title={Text("Son görünümü geri al")},
            text={Text("${undo.fields.size} değişen ayar, önceki kayıt ve miras durumuna döndürülür. Sonradan değişen herhangi bir hedef alan varsa işlem uygulanmaz.")},
            confirmButton={TextButton(onClick={
                result(freshOwner()&&activeId()==theme.id&&ThemeElementAppearancePrefs.undoReviewedPreset(context,theme.id,undo))
                pendingUndo=null
            }){Text("Geri al")}},
            dismissButton={TextButton(onClick={pendingUndo=null}){Text("Vazgeç")}})
    }
}

@Composable
private fun ThemePresetChangePanel(
    review:ThemeAppearanceChangePolicy.Review,
    selected:Set<String>,
    onSelection:((Set<String>)->Unit)?
){
    val groups=remember(review){review.changes.groupBy{it.component}}
    val members=remember(groups){groups.keys.toList()}
    var page by remember(review){mutableIntStateOf(0)}
    var expanded by remember(review){mutableStateOf<String?>(null)}
    val pages=(members.size.coerceAtLeast(1)+4)/5
    val selectedCount=review.changes.count{it.component in selected}
    Column(verticalArrangement=Arrangement.spacedBy(5.dp)){
        Text("${review.changes.size} farklı, ${review.fields.size-review.changes.size} aynı kayıt • ${members.size} bileşen")
        if(onSelection!=null&&members.isNotEmpty()){
            Text("Seçildi: ${selected.size} bileşen • $selectedCount ayar")
            Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                TextButton(onClick={onSelection(members.toSet())}){Text("Tümünü seç")}
                TextButton(onClick={onSelection(emptySet())}){Text("Seçimi kaldır")}
            }
        }
        if(members.isEmpty())Text("Bu kayıt görünümde değişiklik oluşturmaz.")
        members.drop(page*5).take(5).forEach{component->
            val fields=groups[component].orEmpty()
            if(onSelection!=null)TextButton(onClick={
                onSelection(if(component in selected)selected-component else selected+component)
            }){Text((if(component in selected)"✓ " else "○ ") + component)}
            else Text(component)
            TextButton(onClick={expanded=if(expanded==component)null else component}){
                Text("${fields.size} değişen ayar • ${if(expanded==component)"Kapat" else "Farkları göster"}")
            }
            if(expanded==component)fields.forEach{field->
                Text("${ThemeAppearanceChangePolicy.propertyLabel(field.key)}: ${ThemeAppearanceChangePolicy.beforeLabel(field)} → ${ThemeAppearanceChangePolicy.valueLabel(field.key,field.target)}")
            }
        }
        if(pages>1)Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
            TextButton(enabled=page>0,onClick={page--;expanded=null}){Text("Önceki")}
            Text("${page+1}/$pages")
            TextButton(enabled=page+1<pages,onClick={page++;expanded=null}){Text("Sonraki")}
        }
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
