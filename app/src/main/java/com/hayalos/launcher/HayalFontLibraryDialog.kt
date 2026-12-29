package com.hayalos.launcher

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Real installed fonts only: preview, provenance and reviewed reuse without copying files outside the app. */
@Composable internal fun HayalFontLibraryDialog(themeId:String,ownerAllowed:()->Boolean,onDismiss:()->Unit){
    val context=LocalContext.current
    if(!HayalThemeAssetStore.owner(context)||!ownerAllowed()){
        LaunchedEffect(Unit){onDismiss()};return
    }
    val latestOwner by rememberUpdatedState(ownerAllowed)
    val revision=HayalThemeAssetStore.revision.intValue
    val typographyRevision=ThemeTypographyPrefs.revision.intValue
    var spacingScope by remember(themeId){mutableStateOf(ThemeTypographyPolicy.Scope.INFO)}
    val currentSpacing=remember(themeId,spacingScope,typographyRevision){ThemeTypographyPrefs.read(context,themeId,spacingScope)}
    var spacingPreview by remember(themeId,spacingScope,typographyRevision){mutableStateOf(currentSpacing)}
    val records by produceState<List<HayalThemeAssetStore.Record>?>(null,themeId,revision){
        value=withContext(Dispatchers.IO){HayalThemeAssetStore.fontRecords(context)}
    }
    var selected by remember(themeId){mutableStateOf<HayalThemeAssetStore.Record?>(null)}
    var expectedDestination by remember(themeId){mutableStateOf<HayalThemeAssetStore.Record?>(null)}
    var review by remember(themeId){mutableStateOf(false)}
    var confirmed by remember(themeId){mutableStateOf(false)}
    var busy by remember(themeId){mutableStateOf(false)}
    var status by remember(themeId){mutableStateOf("")}
    var sample by remember(themeId){mutableStateOf("HayalOS • Çınar • İstanbul • 123")}
    val current=records.orEmpty().firstOrNull{it.theme==themeId}
    val previewRecord=selected
    val preview by produceState<FontFamily?>(null,previewRecord,revision){
        value=null
        val selectedRecord=previewRecord?:return@produceState
        val face=withContext(Dispatchers.IO){
            if(HayalThemeAssetStore.records(context,selectedRecord.theme)?.singleOrNull{it.slot=="font"}!=selectedRecord)null
            else HayalThemeAssetStore.font(context,selectedRecord.theme)
        }
        value=face?.let{FontFamily(it)}
    }
    val scope=rememberCoroutineScope()
    fun allowed()=HayalThemeAssetStore.owner(context)&&latestOwner()
    HayalDialogFocusGuard("theme_local_font_library")
    AlertDialog(onDismissRequest=onDismiss,title={Text("Yerel yazı tipi kütüphanesi")},text={
        Column(Modifier.heightIn(max=450.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(7.dp)){
            Text("Satır aralığı • seçili temanın çok satırlı açıklamaları",style=MaterialTheme.typography.titleSmall)
            ThemeTypographyPolicy.Scope.values().forEach{item->
                OutlinedButton(onClick={spacingScope=item},modifier=Modifier.fillMaxWidth()){Text((if(spacingScope==item)"✓ " else "")+item.label)}
            }
            Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
                TextButton(onClick={
                    val choices=ThemeTypographyPolicy.Spacing.values()
                    spacingPreview=choices[(spacingPreview.ordinal+1)%choices.size]
                }){Text(spacingPreview.label)}
                TextButton(enabled=spacingPreview!=currentSpacing,onClick={
                    if(allowed()){
                        val ok=ThemeTypographyPrefs.set(context,themeId,spacingScope,currentSpacing,spacingPreview,::allowed)
                        status=if(ok)"Satır aralığı seçili temaya uygulandı."else "Ayar değişti; yeniden seçin."
                    }
                }){Text("Uygula")}
            }
            Text("HayalOS • Çınar\nİçerik ve bilgi açıklaması\nTürkçe satır aralığı önizlemesi",fontSize=13.sp,
                lineHeight=ThemeTypographyPolicy.height(19f,spacingPreview).sp)
            Text("Yalnız seçilen açıklama grubu değişir; tek satırlı menüler, altyazılar, kitap sayfaları ve referans ölçüler korunur.",style=MaterialTheme.typography.bodySmall)
            Text("Yalnız cihazda doğrulanmış ve daha önce içe aktarılan TTF/OTF dosyaları; dışarı paylaşılmaz.")
            Text("Seçili tema: "+(Themes.firstOrNull{it.id==themeId}?.title?:themeId))
            Text("Etkin özel yazı tipi: "+(current?.provenance?.name?:"Tema varsayılanı"))
            if(records==null)Text("Kütüphane okunuyor veya güvenli kayıt bulunamadı.")
            else if(records!!.isEmpty())Text("Yerel lisanslı ikon ve yazı tipi bölümünden önce bir font ekleyin.")
            records.orEmpty().forEach{record->
                OutlinedButton(onClick={selected=record;review=false;confirmed=false},enabled=!busy,modifier=Modifier.fillMaxWidth()){
                    Text((if(selected==record)"✓ " else "")+record.provenance.name+" • "+(Themes.firstOrNull{it.id==record.theme}?.title?:record.theme))
                }
            }
            selected?.let{record->
                Text("${record.provenance.creator} • ${record.provenance.license.label}")
                Text(record.provenance.source,style=MaterialTheme.typography.bodySmall)
                Text("${record.kind.ext.uppercase()} • ${record.bytes/1024} KiB • SHA-256 ${record.sha.take(12)}…",style=MaterialTheme.typography.bodySmall)
                val (editing,gate)=rememberTvKeyboardGate()
                OutlinedTextField(value=sample,onValueChange={sample=it.take(100)},readOnly=!editing,modifier=Modifier.fillMaxWidth().then(gate),label={Text("Önizleme metni")})
                if(preview!=null){
                    Text(sample,fontFamily=preview,style=MaterialTheme.typography.headlineMedium)
                    Text(sample,fontFamily=preview,style=MaterialTheme.typography.bodyMedium)
                    if(record.theme!=themeId)Button(enabled=!busy&&records!=null,onClick={expectedDestination=current;review=true;confirmed=false}){
                        Text("Seçili temada kullan")
                    }else Text("Bu yazı tipi zaten seçili temaya ait.")
                }else Text("Önizleme yüklenemedi veya dosyanın doğrulaması başarısız.")
            }
            if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
            if(status.isNotBlank())Text(status)
        }
    },confirmButton={TextButton(onClick=onDismiss){Text("Kapat")}})
    if(review){
        val source=selected
        AlertDialog(onDismissRequest={review=false;confirmed=false},title={Text("Lisanslı fontu bu temaya uygula?")},
            text={Column(verticalArrangement=Arrangement.spacedBy(5.dp)){
                Text("Kaynak temanın yazı tipi korunur. "+if(expectedDestination!=null)"Bu temadaki mevcut özel font kaydının yerini yeni seçim alır." else "Bu temanın varsayılan yazı ailesi değiştirilir.")
                Text("Font dosyası cihaz dışına çıkmaz; özel aile seçilmiş bileşenler korunur.")
                Row{Checkbox(checked=confirmed,onCheckedChange={confirmed=it});Text("Bu temada yerel kullanım hakkım var.")}
            }},confirmButton={TextButton(enabled=confirmed&&source!=null&&!busy,onClick={
                if(source!=null&&allowed()){
                    val destination=expectedDestination
                    review=false;busy=true
                    scope.launch{
                        val ok=withContext(Dispatchers.IO){HayalThemeAssetStore.copyFont(context,source,themeId,destination,::allowed)}
                        busy=false;confirmed=false;status=if(ok)"Yazı tipi bu temada etkin."else "Kayıt değişti, doğrulanamadı veya izin yok; tekrar seçin."
                    }
                }
            }){Text("Uygula")}},dismissButton={TextButton(onClick={review=false;confirmed=false}){Text("Vazgeç")}})
    }
}
