package com.hayalos.launcher

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Uses the verified native typeface; selected built-in font families remain untouched. */
@Composable
internal fun HayalImportedThemeFont(themeId:String):FontFamily? {
    val context=LocalContext.current
    val owner=HayalThemeAssetStore.owner(context)
    val revision=HayalThemeAssetStore.revision.intValue
    if(!owner)return null
    val font by produceState<FontFamily?>(null,themeId,revision,owner){
        value=null
        val face=withContext(Dispatchers.IO){HayalThemeAssetStore.font(context,themeId)}
        value=face?.let{FontFamily(it)}
    }
    return font
}

/** Decorative icon only. The caller preserves its native focus, action and accessibility label. */
@Composable
internal fun HayalImportedNavigationIcon(themeId:String,slot:String,modifier:Modifier,contentDescription:String?,
    fallback:@Composable ()->Unit) {
    val context=LocalContext.current
    val revision=HayalThemeAssetStore.revision.intValue
    val owner=HayalThemeAssetStore.owner(context)
    val allowed=HayalThemeAssetPolicy.canonicalSlot(slot)!=null
    if(!owner||!allowed){fallback();return}
    val image by produceState<Bitmap?>(null,themeId,slot,revision){
        value=null
        value=withContext(Dispatchers.IO){HayalThemeAssetStore.icon(context,themeId,slot)}
    }
    val bitmap=image
    if(bitmap!=null)Image(bitmap.asImageBitmap(),contentDescription,modifier,contentScale=ContentScale.Fit)
    else fallback()
}

/** Owner-selected local files with a visible license declaration and real preview before commit. */
@Composable
internal fun HayalThemeAssetPanel(themeId:String,ownerAllowed:()->Boolean,onDismiss:()->Unit) {
    val context=LocalContext.current
    if(!HayalThemeAssetStore.owner(context)||!ownerAllowed()){
        LaunchedEffect(Unit){onDismiss()};return
    }
    val policy=HayalThemeAssetPolicy
    var slot by remember(themeId){mutableStateOf("font")}
    var license by remember(themeId){mutableStateOf(HayalThemeAssetPolicy.License.OWN)}
    var name by remember(themeId){mutableStateOf("")}
    var creator by remember(themeId){mutableStateOf("")}
    var source by remember(themeId){mutableStateOf("")}
    var acknowledged by remember(themeId){mutableStateOf(false)}
    var busy by remember(themeId){mutableStateOf(false)}
    var prepared by remember(themeId){mutableStateOf<HayalThemeAssetStore.Prepared?>(null)}
    var chosenSlot by remember(themeId){mutableStateOf<String?>(null)}
    var removing by remember(themeId){mutableStateOf<HayalThemeAssetStore.Record?>(null)}
    var message by remember(themeId){mutableStateOf("")}
    val revision=HayalThemeAssetStore.revision.intValue
    var records by remember(themeId){mutableStateOf<List<HayalThemeAssetStore.Record>?>(null)}
    LaunchedEffect(themeId,revision){records=withContext(Dispatchers.IO){HayalThemeAssetStore.records(context,themeId)}}
    val scope=rememberCoroutineScope()
    val latestOwner by rememberUpdatedState(ownerAllowed)
    fun allowed()=HayalThemeAssetStore.owner(context)&&latestOwner()
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){ uri->
        val requested=chosenSlot
        chosenSlot=null
        if(uri==null||requested==null||requested!=slot||!allowed()||!acknowledged)return@rememberLauncherForActivityResult
        busy=true
        scope.launch{
            val result=withContext(Dispatchers.IO){runCatching{HayalThemeAssetStore.prepare(context,uri,requested)}}
            busy=false
            if(allowed()&&requested==slot){
                prepared=result.getOrNull()
                message=if(prepared==null)"Dosya geçersiz, biçim/dosya sınırı desteklenmiyor veya Android dosyayı açamadı." else
                    "Dosya doğrulandı; henüz temaya uygulanmadı."
            }
        }
    }
    val fontPreview=remember(prepared){prepared?.typeface?.let{FontFamily(it)}}
    HayalDialogFocusGuard("theme_local_assets")
    AlertDialog(onDismissRequest=onDismiss,title={Text("Yerel lisanslı ikon ve yazı tipi")},
        text={
            Column(Modifier.heightIn(max=470.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(7.dp)){
                Text("Yalnız seçilen cihaz dosyası; ağdan indirme, arşiv, SVG, APK veya çalıştırılabilir paket yok. Statik TTF/OTF en fazla 4 MiB; PNG 16–512 px, en fazla 1 MiB. Varsayılan bileşen yazı ailesi ve desteklenen ana ekran gezinme ikonları değişir. Özel aile tercihi olan bileşenler korunur.")
                Text("Bu dosya paylaşılan .hayaltheme paketine veya bulut yedeğine eklenmez. Lisans beyanı kullanıcıya aittir.")
                Text("Hedef: "+policy.slots[slot].orEmpty())
                policy.slots.entries.chunked(2).forEach{group->
                    Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                        group.forEach{(key,label)->
                            FilterChip(selected=slot==key,onClick={
                                slot=key;license=HayalThemeAssetPolicy.License.OWN;prepared=null;acknowledged=false;name="";creator="";source="";message=""
                            },label={Text(label)},enabled=!busy)
                        }
                    }
                }
                val (nameEdit,nameGate)=rememberTvKeyboardGate()
                OutlinedTextField(name,{name=it.take(80);acknowledged=false},label={Text("Eser adı")},singleLine=true,
                    readOnly=!nameEdit,modifier=Modifier.fillMaxWidth().then(nameGate),enabled=!busy)
                val (authorEdit,authorGate)=rememberTvKeyboardGate()
                OutlinedTextField(creator,{creator=it.take(100);acknowledged=false},label={Text("Eser sahibi / üretici")},singleLine=true,
                    readOnly=!authorEdit,modifier=Modifier.fillMaxWidth().then(authorGate),enabled=!busy)
                val (sourceEdit,sourceGate)=rememberTvKeyboardGate()
                OutlinedTextField(source,{source=it.take(180);acknowledged=false},label={Text("Lisans kaynağı veya izin açıklaması")},maxLines=2,
                    readOnly=!sourceEdit,modifier=Modifier.fillMaxWidth().then(sourceGate),enabled=!busy)
                HayalThemeAssetPolicy.License.values().filter{slot=="font"||it!=HayalThemeAssetPolicy.License.OFL}.toList().chunked(2).forEach{group->
                    Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                        group.forEach{item->FilterChip(selected=license==item,onClick={license=item;acknowledged=false},
                            label={Text(item.label)},enabled=!busy)}
                    }
                }
                Row(verticalAlignment=Alignment.CenterVertically){
                    Checkbox(checked=acknowledged,onCheckedChange={acknowledged=it},enabled=!busy)
                    Text("Bu eserin cihazımda kullanılmasına izin sahibiyim ve doğru lisansı belirttim.")
                }
                val provenance=HayalThemeAssetPolicy.Provenance(name.trim(),creator.trim(),source.trim(),license)
                val expected=if(slot=="font")HayalThemeAssetPolicy.Kind.TRUE_TYPE else HayalThemeAssetPolicy.Kind.PNG
                Button(onClick={
                    if(allowed()&&acknowledged){
                        prepared=null;chosenSlot=slot
                        picker.launch(if(slot=="font")arrayOf("font/ttf","font/otf","font/sfnt","application/font-sfnt","application/x-font-ttf","application/x-font-opentype","application/vnd.ms-opentype","application/octet-stream")
                            else arrayOf("image/png","application/octet-stream"))
                    }
                },enabled=!busy&&acknowledged&&policy.validProvenance(provenance,expected)){Text("Dosya seç ve önizle")}
                if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
                prepared?.let{item->
                    Surface(shape=androidx.compose.foundation.shape.RoundedCornerShape(12.dp),tonalElevation=2.dp,modifier=Modifier.fillMaxWidth()){
                        Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                            item.preview?.let{bitmap->Image(bitmap.asImageBitmap(),"Yüklenen ikon önizleme",Modifier.size(64.dp),contentScale=ContentScale.Fit)}
                            if(fontPreview!=null)Text("HayalOS • Çınar • İstanbul • 123",fontFamily=fontPreview,style=MaterialTheme.typography.headlineSmall)
                            Text("${item.kind.ext.uppercase()} • ${item.bytes.size/1024} KiB • "+policy.sha256(item.bytes).take(12)+"…")
                            Button(onClick={
                                if(allowed()&&acknowledged){
                                    val capturedSlot=slot;val captured=provenance
                                    busy=true
                                    scope.launch{
                                        val ok=withContext(Dispatchers.IO){HayalThemeAssetStore.install(context,themeId,capturedSlot,item,captured,::allowed)}
                                        busy=false
                                        message=if(ok)"Yerel asset seçili temaya kaydedildi." else "Kaydedilemedi; izin, biçim veya 24 MiB sınırını kontrol edin."
                                        if(ok){prepared=null;acknowledged=false}
                                    }
                                }
                            },enabled=!busy&&acknowledged&&policy.validProvenance(provenance,item.kind)){Text("Bu temaya uygula")}
                        }
                    }
                }
                if(message.isNotBlank())Text(message)
                Text("Bu temanın yerel dosyaları",style=MaterialTheme.typography.titleSmall)
                if(records==null)Text("Yerel kayıtlar okunuyor veya güvenli kayıt bulunamadı.")
                else if(records!!.isEmpty())Text("Henüz yerel yazı tipi veya ikon yok.")
                records.orEmpty().forEach{row->
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                        Column(Modifier.weight(1f)){
                            Text(policy.slots[row.slot].orEmpty()+" • "+row.provenance.name)
                            Text(row.provenance.creator+" • "+row.provenance.license.label,style=MaterialTheme.typography.bodySmall)
                            Text(row.provenance.source,style=MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick={removing=row},enabled=!busy){Text("Kaldır")}
                    }
                }
            }
        },
        confirmButton={TextButton(onClick=onDismiss){Text("Kapat")}})
    removing?.let{row->
        AlertDialog(onDismissRequest={removing=null},title={Text("Varsayılan görünüme dön?")},
            text={Text("Yalnız bu temadaki "+policy.slots[row.slot].orEmpty()+" yerel varlığı kaldırılır. Kaynak belgeniz silinmez.")},
            confirmButton={TextButton(onClick={
                removing=null
                if(allowed()&&!busy){busy=true;scope.launch{
                    val ok=withContext(Dispatchers.IO){HayalThemeAssetStore.remove(context,row,::allowed)}
                    busy=false;message=if(ok)"Yerel varlık kaldırıldı."else "Varlık kaldırılmadı."
                }}
            }){Text("Kaldır")}},dismissButton={TextButton(onClick={removing=null}){Text("Vazgeç")}})
    }
}
