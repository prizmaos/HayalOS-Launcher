package com.hayalos.launcher

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream

private fun readOwnerPortable(input:InputStream):ByteArray?{
    val out=ByteArrayOutputStream()
    val buffer=ByteArray(2048)
    while(true){
        val room=OwnerPortableLayoutPolicy.MAX_BYTES+1-out.size()
        if(room<=0)return null
        val count=input.read(buffer,0,minOf(room,buffer.size))
        if(count<0)return out.toByteArray()
        if(count==0)return null
        out.write(buffer,0,count)
        if(out.size()>OwnerPortableLayoutPolicy.MAX_BYTES)return null
    }
}

private data class OwnerPortableExport(
    val bytes:ByteArray,
    val section:HayCastLayoutProposalPolicy.Snapshot?=null,
    val widget:OwnerPortableLayoutPolicy.WidgetSnapshot?=null
)

/** Explicit local SAF transfer, no network and no account/profile/content export; review applies only selected compatible fields. */
@Composable
internal fun OwnerPortableLayoutDialog(theme:AppTheme,sections:UnifiedHomeSections,guest:Boolean,onResult:(Boolean)->Unit,onClose:()->Unit){
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    HayalDialogFocusGuard("owner_portable_layout")
    val known=Themes.map{it.id}.toSet()
    val shelves=UnifiedHomeSections.defaultShelfOrder.toSet()
    val widgets=HayalWidgetKeys.toSet()
    fun allowed()=!guest&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN&&
        ThemeAppearanceScope.currentId()==theme.id&&sections.canEditLayout()
    var sourceSection by remember(theme.id){mutableStateOf<HayCastLayoutProposalPolicy.Snapshot?>(null)}
    var sourceWidget by remember(theme.id){mutableStateOf<OwnerPortableLayoutPolicy.WidgetSnapshot?>(null)}
    var beforeSection by remember(theme.id){mutableStateOf<HayCastLayoutProposalPolicy.Snapshot?>(null)}
    var beforeWidget by remember(theme.id){mutableStateOf<OwnerPortableLayoutPolicy.WidgetSnapshot?>(null)}
    var selected by remember(theme.id){mutableStateOf<Set<String>>(emptySet())}
    var exportRequest by remember(theme.id){mutableStateOf<OwnerPortableExport?>(null)}
    var importRequested by remember(theme.id){mutableStateOf(false)}
    var busy by remember(theme.id){mutableStateOf(false)}
    var status by remember(theme.id){mutableStateOf("")}
    val ss=sourceSection;val bs=beforeSection;val sw=sourceWidget;val bw=beforeWidget
    val fields=when{
        ss!=null&&bs!=null->OwnerPortableLayoutPolicy.sectionFields(ss,bs)
        sw!=null&&bw!=null->OwnerPortableLayoutPolicy.widgetFields(sw,bw,known,widgets)
        else->emptyList()
    }
    fun reviewCurrent(){
        if(!allowed()){status="Ana profil, aktif tema ve açık yerleşim kilidi gerekir.";return}
        val section=sourceSection
        val widget=sourceWidget
        beforeSection=if(section!=null)sections.remoteLayoutSnapshot()else null
        beforeWidget=if(widget!=null)WidgetLayoutState.portableGeometrySnapshot(context,theme.id)else null
        val targetSection=beforeSection;val targetWidget=beforeWidget
        selected=when{
            section!=null&&targetSection!=null->OwnerPortableLayoutPolicy.sectionFields(section,targetSection).map{it.key}.toSet()
            widget!=null&&targetWidget!=null->OwnerPortableLayoutPolicy.widgetFields(widget,targetWidget,known,widgets).map{it.key}.toSet()
            else->emptySet()
        }
        status=if(section!=null&&targetSection==null||widget!=null&&targetWidget==null)"Geçerli düzen okunamadı. Aktif tema ve kilidi kontrol et."else ""
    }
    val exporter=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")){uri->
        val request=exportRequest;exportRequest=null
        if(uri!=null&&request!=null&&uri.scheme=="content"&&allowed()){
            val current=request.section?.let{sections.remoteLayoutSnapshot()==it}?:request.widget?.let{WidgetLayoutState.portableGeometrySnapshot(context,theme.id)==it}?:false
            if(!current){status="Yerleşim değişti. Yeniden dışa aktar.";return@rememberLauncherForActivityResult}
            busy=true
            scope.launch{
                try{
                    val saved=withContext(Dispatchers.IO){runCatching{
                        context.contentResolver.openOutputStream(uri,"wt")?.use{it.write(request.bytes);it.flush()}?:return@runCatching false
                        context.contentResolver.openInputStream(uri)?.use{readOwnerPortable(it)?.contentEquals(request.bytes)}==true
                    }.getOrDefault(false)}
                    if(allowed())status=if(saved)"Veri paketi kaydedildi ve geri okuma ile doğrulandı."else "Dosya yazma veya geri okuma doğrulanamadı."
                }finally{busy=false}
            }
        }
    }
    val importer=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        val requested=importRequested;importRequested=false
        if(requested&&uri!=null&&uri.scheme=="content"&&allowed()){
            busy=true
            scope.launch{
                try{
                    val bytes=withContext(Dispatchers.IO){runCatching{context.contentResolver.openInputStream(uri)?.use(::readOwnerPortable)}.getOrNull()}
                    if(!allowed())return@launch
                    val section=bytes?.let{OwnerPortableLayoutPolicy.decodeSections(it,known,shelves)}
                    val widget=bytes?.let{OwnerPortableLayoutPolicy.decodeWidgets(it,known,widgets)}
                    sourceSection=section;sourceWidget=widget
                    beforeSection=null;beforeWidget=null;selected=emptySet()
                    if(section==null&&widget==null)status="Dosya geçersiz: yalnızca bilinen HayalOS bölüm ve widget geometrisi kabul edilir."
                    else reviewCurrent()
                }finally{busy=false}
            }
        }
    }
    val sectionLabels=HayalSettingsCatalog.shelfLabels.toMap()+mapOf("top" to "Üst menü","poster" to "Poster","dock" to "Dock","continue" to "İzlemeye devam et","radio_bar" to "Radyo barı","widgets" to "Widget rafı")
    val widgetLabels=mapOf("clock" to "Saat","weather" to "Hava durumu","prayer" to "Namaz","quran" to "Kur’an","system" to "Sistem","media" to "Medya","continue" to "Devam et","recent" to "Son uygulamalar","favorites" to "Favoriler","quick" to "Hızlı menü","analog" to "Analog saat","calendar" to "Takvim","timer" to "Sayaç","appcards" to "Uygulama kartları")
    AlertDialog(onDismissRequest={if(!busy)onClose()},title={Text("Taşınabilir ana ekran yerleşimi")},text={
        Column(Modifier.heightIn(max=440.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(7.dp)){
            Text("Yalnız bilinen bölüm boyutu, görünürlük, sıralama ve widget ölçülerini taşır. Uygulama/paket kimliği, özel başlık, hesap, not, medya, renk dosyası ve anahtar içermez.")
            Text("Bölüm ve widget dosyaları ayrı işlenir; seçilmemiş alanlara dokunulmaz. Kapalı modül/widget ayarları etkinleştirilmez.")
            GlassButton("Bölüm yerleşimini dışa aktar",Icons.Rounded.Download,enabled=allowed()&&!busy){
                if(allowed()){
                    val snapshot=sections.remoteLayoutSnapshot()
                    val bytes=snapshot?.let{OwnerPortableLayoutPolicy.encodeSections(it,known,shelves)}
                    if(snapshot!=null&&bytes!=null){
                        exportRequest=OwnerPortableExport(bytes,section=snapshot)
                        runCatching{exporter.launch("HayalOS-"+theme.id+"-bolum.hayallayout")}.onFailure{exportRequest=null;status="Dosya seçici açılamadı."}
                    }else status="Geçerli bölüm düzeni doğrulanamadı."
                }
            }
            GlassButton("Widget yerleşimini dışa aktar",Icons.Rounded.Download,enabled=allowed()&&!busy){
                if(allowed()){
                    val snapshot=WidgetLayoutState.portableGeometrySnapshot(context,theme.id)
                    val bytes=snapshot?.let{OwnerPortableLayoutPolicy.encodeWidgets(it,known,widgets)}
                    if(snapshot!=null&&bytes!=null){
                        exportRequest=OwnerPortableExport(bytes,widget=snapshot)
                        runCatching{exporter.launch("HayalOS-"+theme.id+"-widget.hayalwidgets")}.onFailure{exportRequest=null;status="Dosya seçici açılamadı."}
                    }else status="Widget düzeni henüz hazır değil veya boyut sınırı dışında."
                }
            }
            GlassButton("Veri dosyası seç",Icons.Rounded.Add,enabled=allowed()&&!busy){
                importRequested=true;runCatching{importer.launch(arrayOf("text/plain","application/octet-stream","*/*"))}.onFailure{importRequested=false;status="Dosya seçici açılamadı."}
            }
            val sourceTheme=ss?.themeId?:sw?.themeId
            if(sourceTheme!=null){
                Text("Kaynak tema: "+(Themes.firstOrNull{it.id==sourceTheme}?.title?:sourceTheme)+" • Hedef: "+theme.title)
                Text("Uyumlu değişiklik: "+fields.size+" • Seçili: "+selected.size)
                if(fields.isEmpty())Text("Uygulanabilir fark yok.")
                val labels=if(ss!=null)sectionLabels else widgetLabels
                fields.forEach{field->
                    val suffix=when(field.key.substringBefore(':')){"visible"->"Görünürlük";"size"->"Ölçü";"width"->"Genişlik";"height"->"Yükseklik";"align"->"Hizalama";else->""}
                    val heading=(labels[field.label]?:field.label)+(if(suffix.isBlank())""else " • "+suffix)
                    GlassButton(heading,Icons.Rounded.CheckCircle,selected=field.key in selected,enabled=allowed()&&!busy){
                        selected=if(field.key in selected)selected-field.key else selected+field.key
                    }
                    Text(field.before+" → "+field.after,color=homeMuted(theme))
                }
                TextButton(enabled=!busy&&allowed(),onClick={reviewCurrent()}){Text("Güncel farkları yeniden incele")}
            }
            if(status.isNotBlank())Text(status)
        }
    },confirmButton={TextButton(enabled=!busy&&allowed()&&selected.isNotEmpty(),onClick={
        if(!allowed())return@TextButton
        val ok=when{
            ss!=null&&bs!=null->{
                val review=OwnerPortableLayoutPolicy.sectionReview(ss,bs,selected,known,shelves)
                review!=null&&sections.compareAndSetRemoteLayout(review,::allowed)
            }
            sw!=null&&bw!=null->{
                val review=OwnerPortableLayoutPolicy.widgetReview(sw,bw,selected,known,widgets)
                review!=null&&WidgetLayoutState.compareAndSetPortableGeometry(context,theme.id,review,::allowed)
            }
            else->false
        }
        onResult(ok)
        if(ok)onClose()else status="Yerleşim veya izin değişti; hiçbir seçili alan uygulanmadı. Yeniden incele."
    }){Text("Seçilen farkları uygula")}},
    dismissButton={TextButton(enabled=!busy,onClick=onClose){Text("Kapat")}})
}
