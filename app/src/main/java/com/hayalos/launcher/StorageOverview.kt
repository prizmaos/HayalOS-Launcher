package com.hayalos.launcher

import android.content.Context
import android.os.Environment
import android.os.StatFs
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files

internal object StorageOverview {
    const val MAX_ENTRIES=4000
    const val MAX_DEPTH=16
    data class Category(val id:String,val title:String,val bytes:Long,val files:Int,val largest:Long,val partial:Boolean,val largestFiles:List<StorageLargestFilesPolicy.Item> = emptyList())
    data class Report(val internalTotal:Long?,val internalFree:Long?,val rows:List<Category>)
    private data class Root(val id:String,val title:String,val paths:List<File>,val acceptFile:(File)->Boolean={true})
    fun allowed(context:Context)=AdvancedPrefs.get(context).profile==HayalProfile.MAIN
    private fun warningPrefs(context:Context)=context.getSharedPreferences("hayal_storage_warnings_v1",Context.MODE_PRIVATE)
    fun warning(context:Context,id:String):Int {
        if(!allowed(context)||!StorageOverviewPolicy.warningCategory(id))return 0
        return runCatching{warningPrefs(context).getInt(id,0)}.getOrDefault(0).takeIf(StorageOverviewPolicy::validWarning)?:0
    }
    fun saveWarning(context:Context,id:String,limit:Int):Boolean {
        if(!allowed(context)||!StorageOverviewPolicy.warningCategory(id)||!StorageOverviewPolicy.validWarning(limit))return false
        warningPrefs(context).edit().putInt(id,limit).apply()
        return allowed(context)&&warning(context,id)==limit
    }
    private fun roots(context:Context):List<Root>{
        val files=context.filesDir;val cache=context.cacheDir
        return listOf(
            Root("books","HayBook kitap ve kapaklar",listOf(File(files,"haybook"))),
            Root("recordings","HayPlayer kayıtları",listOf(File(files,"haytv_recordings"))),
            Root("transfers","HayCast aktarım dosyaları",listOfNotNull(File(cache,"haycast-transfers"),context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.let{File(it,"haycast-transfers")})),
            Root("captures","HayCast ekran kayıtları",listOfNotNull(File(files,"HayCast"),context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)?.let{File(it,"HayCast")})),
            Root("wallpapers","İndirilen duvar kâğıtları",listOf(File(files,"wallpaper_cache"))),
            Root("images","Görsel küçük resim önbelleği",listOf(File(cache,"hayalos_image_cache"))),
            Root("updates","Güncelleme dosyaları",listOf(File(cache,"hayalos-updates"))),
            Root("components","İndirilen bileşenler",listOf(File(cache,"components"))),
            Root("catalogs","Doğrulanmış uzak katalog ve geçici dosyalar",listOf(File(files,"remote_content"))),
            Root("package_staging","Kullanıcı APK hazırlama kopyaları",listOf(File(cache,"hayal-package-install")))
        )
    }
    private suspend fun scan(root:Root):Category{
        var files=0;var bytes=0L;var largest=0L;var walked=0;var partial=false
        var largestFiles=emptyList<StorageLargestFilesPolicy.Item>()
        val showNames=root.id in setOf("books","recordings","transfers","captures","wallpapers")
        val used=mutableSetOf<String>()
        for(directory in root.paths){
            currentCoroutineContext().ensureActive()
            if(!directory.exists())continue
            if(Files.isSymbolicLink(directory.toPath())){partial=true;continue}
            val canonical=runCatching{directory.canonicalFile}.getOrNull()
            if(canonical==null){partial=true;continue}
            if(!used.add(canonical.path))continue
            val queue=ArrayDeque<Pair<File,Int>>();queue.add(canonical to 0)
            while(queue.isNotEmpty()){
                currentCoroutineContext().ensureActive()
                if(walked>=MAX_ENTRIES){partial=true;break}
                val (file,depth)=queue.removeFirst();walked++
                if(Files.isSymbolicLink(file.toPath())){partial=true;continue}
                val checked=runCatching{file.canonicalFile}.getOrNull()
                if(checked==null||(checked!=canonical&&!checked.path.startsWith(canonical.path+File.separator))){partial=true;continue}
                if(file.isFile){if(!root.acceptFile(file))continue;val length=file.length().coerceAtLeast(0);bytes=if(bytes>Long.MAX_VALUE-length)Long.MAX_VALUE else bytes+length;largest=maxOf(largest,length);files++;if(showNames)largestFiles=StorageLargestFilesPolicy.offer(largestFiles,file.name,length)}
                else if(file.isDirectory){
                    if(depth>=MAX_DEPTH){partial=true;continue}
                    try{Files.newDirectoryStream(file.toPath()).use{entries->
                        for(child in entries){if(walked+queue.size>=MAX_ENTRIES){partial=true;break};queue.add(child.toFile() to depth+1)}
                    }}catch(_:Exception){partial=true}
                }else partial=true
            }
        }
        return Category(root.id,root.title,bytes,files,largest,partial,largestFiles)
    }
    suspend fun categoryMeasurement(context:Context,id:String,requireOwner:Boolean=true):Category?=withContext(Dispatchers.IO){
        if(requireOwner&&!allowed(context))return@withContext null
        val root=if(id=="capture_wav")Root("capture_wav","HayCast sistem sesi WAV",listOfNotNull(File(context.filesDir,"HayCast"),context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)?.let{File(it,"HayCast")})){file->file.name.startsWith("HayCast_SystemAudio_")&&file.extension.equals("wav",true)}
            else if(id=="transfer_payloads")Root("transfer_payloads","HayCast aktarım içerikleri",listOfNotNull(File(context.cacheDir,"haycast-transfers"),context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.let{File(it,"haycast-transfers")})){file->file.name.matches(Regex("[a-f0-9]{32}\\.part"))||file.name.matches(Regex("[a-f0-9]{32}-.+"))}
            else if(id=="book_payloads")Root("book_payloads","HayBook kitap içerikleri",listOf(File(context.filesDir,"haybook"))){file->StorageCategoryQuotaPolicy.bookPayload(file.name)}
            else roots(context).firstOrNull{it.id==id}?:return@withContext null
        val result=scan(root)
        if(!requireOwner||allowed(context))result else null
    }
    fun categoryIds(context:Context):List<String> = roots(context).map{it.id}
    suspend fun report(context:Context,selected:Set<String>?=null):Report=withContext(Dispatchers.IO){
        require(allowed(context)){"Depolama raporu yalnız ana profilde açık."}
        val disk=runCatching{StatFs(context.filesDir.absolutePath)}.getOrNull()
        val rows=roots(context).filter{selected==null||it.id in selected}.map{scan(it)}
        require(allowed(context)){"Profil değişti."}
        Report(disk?.totalBytes,disk?.availableBytes,rows)
    }
    suspend fun clearImageCache(context:Context):Pair<Long,Long>?=withContext(Dispatchers.IO){
        if(!allowed(context))return@withContext null
        val root=roots(context).first{it.id=="images"}
        val before=scan(root)
        if(before.partial||!allowed(context))return@withContext null
        HayalImageCache.clearAll(context)
        val after=scan(root)
        if(after.partial||!allowed(context))null else before.bytes to after.bytes
    }
    fun size(bytes:Long?):String=bytes?.let{if(it>=1024L*1024*1024)"%.2f GiB".format(it/1073741824.0)else "%.1f MiB".format(it/1048576.0)}?:"Bilinmiyor"
}

@Composable internal fun StorageOverviewPage(onOpenCategory:(String)->Unit = {},onBack:()->Unit){
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val allowed=StorageOverview.allowed(context)
    var report by remember{mutableStateOf<StorageOverview.Report?>(null)}
    var busy by remember{mutableStateOf(false)}
    var confirm by remember{mutableStateOf(false)}
    var largestCategory by remember{mutableStateOf<String?>(null)}
    var warningCategory by remember{mutableStateOf<String?>(null)}
    var reviewTransfers by remember{mutableStateOf(false)}
    var reviewRecordBudget by remember{mutableStateOf(false)}
    var warningRevision by remember{mutableIntStateOf(0)}
    var selectedIds by remember{mutableStateOf(StorageOverview.categoryIds(context).toSet())}
    var selectedDialog by remember{mutableStateOf(false)}
    var message by remember{mutableStateOf("")}
    var revision by remember{mutableIntStateOf(0)}
    LaunchedEffect(allowed,revision,selectedIds){
        if(!allowed){report=null;confirm=false;largestCategory=null;warningCategory=null;reviewTransfers=false;reviewRecordBudget=false;return@LaunchedEffect}
        busy=true
        try{report=StorageOverview.report(context,selectedIds)}
        catch(c:kotlinx.coroutines.CancellationException){throw c}
        catch(_:Exception){report=null;message="Depolama raporu okunamadı."}
        finally{busy=false}
    }
    Column(Modifier.fillMaxSize().padding(14.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
        PageHeader("Depolama yönetimi","HayalOS'a ait dosyalar • ölçülen alan",onBack)
        if(!allowed)Text("Ayrıntılı depolama raporu yalnız ana profilde açık.",color=homeMuted(LocalTheme.current))
        else{
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                GlassButton("Yenile",Icons.Rounded.Refresh,Modifier.weight(1f),enabled=!busy){revision++;message="";largestCategory=null}
                GlassButton("Kategoriler ("+selectedIds.size+")",Icons.Rounded.Settings,Modifier.weight(1f),enabled=!busy){selectedDialog=true}
                GlassButton("Görsel önbelleğini temizle",Icons.Rounded.Delete,Modifier.weight(1f),enabled=!busy&&report?.rows?.any{it.id=="images"&&!it.partial&&it.bytes>0}==true){confirm=true}
            }
            if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
            if(message.isNotBlank())Text(message,color=homeInk(LocalTheme.current),fontSize=12.sp)
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
                HayalMaintenancePanel()
                HayalExternalStoragePanel()
                report?.let{r->
                    val summary=remember(r){StorageOverviewPolicy.summarize(r)}
                    Text("Dahili disk: ${StorageOverview.size(r.internalFree)} boş / ${StorageOverview.size(r.internalTotal)} toplam"+(summary.freeDiskRatioPercent?.let{" (%$it boş)"}?:""),color=homeInk(LocalTheme.current),fontWeight=FontWeight.Bold,fontSize=15.sp)
                    Column(Modifier.fillMaxWidth().background(hayalSurfaceBrush(LocalTheme.current)).padding(9.dp),verticalArrangement=Arrangement.spacedBy(2.dp)){
                        Text("Ölçülen HayalOS alanı: ${StorageOverview.size(summary.totalMeasuredBytes)}"+if(summary.anyPartial)" (kısmi)"else "",color=homeInk(LocalTheme.current),fontWeight=FontWeight.SemiBold,fontSize=13.sp)
                        summary.largestCategoryTitle?.let{title->
                            Text("En büyük kategori: $title (${StorageOverview.size(summary.largestCategoryBytes)})",color=homeMuted(LocalTheme.current),fontSize=11.sp)
                        }
                        Text(
                            if(summary.reclaimableExact)"Tahmini güvenli kazanım (görsel önbelleği): ${StorageOverview.size(summary.reclaimableCacheBytes)}"
                            else "Görsel önbelleği ölçülmedi veya kısmi; kazanım tahmini gösterilmiyor.",
                            color=homeMuted(LocalTheme.current),fontSize=11.sp
                        )
                    }
                    Text("Seçili gelen "+selectedIds.size+" kategori ölçülür. Tüm Android verileri veya harici diskin tamamı taranmaz; dosya içeriği okunmaz.",color=homeMuted(LocalTheme.current),fontSize=11.sp)
                    r.rows.forEach{row->
                        val share=StorageOverviewPolicy.sharePercent(row.bytes,summary.totalMeasuredBytes)
                        Column(Modifier.fillMaxWidth().background(hayalSurfaceBrush(LocalTheme.current)).padding(9.dp)){
                            Text(row.title,color=homeInk(LocalTheme.current),fontWeight=FontWeight.SemiBold,fontSize=13.sp)
                            Text("${StorageOverview.size(row.bytes)} (%$share) • ${row.files} dosya • En büyük ${StorageOverview.size(row.largest)}"+if(row.partial)" • Kısmi ölçüm"else "",color=homeMuted(LocalTheme.current),fontSize=11.sp)
                            if(StorageOverviewPolicy.warningCategory(row.id)){
                                val warning=remember(warningRevision,row.id,allowed){StorageOverview.warning(context,row.id)}
                                val warningStatus=StorageOverviewPolicy.warningStatus(row.bytes,row.partial,warning)
                                val warningText=when(warningStatus){
                                    StorageOverviewPolicy.WarningStatus.OFF->"Uyarı eşiği kapalı"
                                    StorageOverviewPolicy.WarningStatus.BELOW_LIMIT->"$warning GiB uyarı eşiğinin altında"
                                    StorageOverviewPolicy.WarningStatus.LIMIT_REACHED->"$warning GiB uyarı eşiğine ulaşıldı"
                                    StorageOverviewPolicy.WarningStatus.PARTIAL_UNKNOWN->"$warning GiB • kısmi ölçüm, kalan alan bilinmiyor"
                                }
                                Text(warningText,color=if(warningStatus==StorageOverviewPolicy.WarningStatus.LIMIT_REACHED)MaterialTheme.colorScheme.error else homeMuted(LocalTheme.current),fontSize=11.sp)
                                if(row.id !in StorageCategoryQuota.integratedCategories)Text("Yazma kotası bu bölümde henüz etkin değil; yalnızca ölçüm ve uyarı.",color=homeMuted(LocalTheme.current),fontSize=10.sp)
                                else {
                                    val limit=remember(warningRevision,row.id){StorageCategoryQuota.limit(context,row.id)}
                                    Text("Uygulanan yerel yazma kotası: "+limit+" GiB (0=kapalı)",color=homeMuted(LocalTheme.current),fontSize=10.sp)
                                    GlassButton("Yazma kotası",Icons.Rounded.Settings,Modifier.fillMaxWidth(),enabled=!busy){
                                        val limits=StorageCategoryQuotaPolicy.limits
                                        val next=limits[(limits.indexOf(limit)+1)%limits.size]
                                        scope.launch {
                                            if(StorageCategoryQuota.configure(context,row.id,next)){warningRevision++;message="Yeni yazma sınırı kaydedildi; mevcut dosyalar korunur."}
                                            else message="Yazma işlemi sürüyor veya kota kaydedilemedi."
                                        }
                                    }
                                }
                                GlassButton("Uyarı eşiği",Icons.Rounded.Settings,Modifier.fillMaxWidth(),enabled=!busy){
                                    if(StorageOverview.allowed(context))warningCategory=row.id
                                }
                            }
                            if(row.id in setOf("recordings","books")){
                                val id=if(row.id=="books")"book_payloads" else "recordings"
                                val limit=remember(warningRevision){StorageCategoryQuota.limit(context,id)}
                                Text(if(id=="books")"Kitap içeriği için yerel kota: "+limit+" GiB (0=kapalı); kapak ve örnek kitap hariç. Yeni aktarım en fazla 150 MiB ayırır." else "Yerel kayıt toplam kotası: "+limit+" GiB (0=kapalı); yeni kayıt başına ayarlanan üst sınır ve sonlandırma alanı önceden ayrılır.",color=homeMuted(LocalTheme.current),fontSize=11.sp)
                                GlassButton("Toplam içerik kotası",Icons.Rounded.Settings,Modifier.fillMaxWidth(),enabled=!busy){
                                    val limits=StorageCategoryQuotaPolicy.limits
                                    scope.launch {
                                        if(StorageCategoryQuota.configure(context,id,limits[(limits.indexOf(limit)+1)%limits.size])){warningRevision++;message="Kota kaydedildi; mevcut dosyalar korunur."}
                                        else message="Etkin yazım sürüyor veya kota kaydedilemedi."
                                    }
                                }
                            }
                            if(row.id=="recordings"){
                                GlassButton("Kayıt yazma sınırları",Icons.Rounded.Settings,Modifier.fillMaxWidth(),enabled=!busy){if(StorageOverview.allowed(context))reviewRecordBudget=true}
                            }
                            if(row.id=="transfers"){
                                val limit=remember(warningRevision){StorageCategoryQuota.limit(context,"transfer_payloads")}
                                GlassButton("Tamamlanan aktarımları seç",Icons.Rounded.FolderOpen,Modifier.fillMaxWidth(),enabled=!busy){if(StorageOverview.allowed(context))reviewTransfers=true}
                                Text("Kesin yerel aktarım içerik kotası: "+limit+" GiB (0=kapalı). Yarım yüklemeler ve tamamlanan içerikler dahil; küçük kimlik/işlem kayıtları hariç. Mevcut dosyalar korunur.",color=homeMuted(LocalTheme.current),fontSize=11.sp)
                                GlassButton("Aktarım içerik kotası",Icons.Rounded.Settings,Modifier.fillMaxWidth(),enabled=!busy){
                                    val limits=StorageCategoryQuotaPolicy.limits
                                    scope.launch{if(StorageCategoryQuota.configure(context,"transfer_payloads",limits[(limits.indexOf(limit)+1)%limits.size])){warningRevision++;message="Yeni aktarım kotası kaydedildi."}else message="Etkin aktarım varken daha düşük kota uygulanamaz."}
                                }
                            }
                            if(row.id=="captures"){
                                val wav=remember(warningRevision){StorageCategoryQuota.limit(context,"capture_wav")}
                                val video=remember(warningRevision){HayCastLocalCaptureBudget.videoMb(context)}
                                Text("Kesin WAV sistem sesi toplam yazma kotası: "+wav+" GiB (0=kapalı). Tüm ekran kayıtlarının kotası değildir.",color=homeMuted(LocalTheme.current),fontSize=11.sp)
                                GlassButton("WAV yazma kotası",Icons.Rounded.Settings,Modifier.fillMaxWidth(),enabled=!busy){
                                    val limits=StorageCategoryQuotaPolicy.limits
                                    scope.launch {
                                        if(StorageCategoryQuota.configure(context,"capture_wav",limits[(limits.indexOf(wav)+1)%limits.size])){warningRevision++;message="Yeni WAV yazma kotası etkin; mevcut dosyalar korunur."}
                                        else message="Ses kaydı sürüyor veya kota kaydedilemedi."
                                    }
                                }
                                val captureStatus=HayCastCaptureService.localCaptureBudgetStatus(context)
                                if(captureStatus.isNotBlank())Text(captureStatus,color=homeMuted(LocalTheme.current),fontSize=11.sp)
                                Text("MP4 video başına yaklaşık Android kayıt sınırı: "+video+" MiB (0=kapalı). Aygıt bu sınırı küçük ölçüde aşabilir; kesin kota değildir.",color=homeMuted(LocalTheme.current),fontSize=11.sp)
                                GlassButton("MP4 kayıt boyutu",Icons.Rounded.Settings,Modifier.fillMaxWidth(),enabled=!busy){
                                    val sizes=HayCastLocalCaptureBudget.videoChoicesMb
                                    if(HayCastLocalCaptureBudget.configureVideo(context,sizes[(sizes.indexOf(video)+1)%sizes.size])){warningRevision++;message="Sonraki ekran kaydının yaklaşık sınırı kaydedildi."}
                                    else message="Kayıt sürüyor veya sınır kaydedilemedi."
                                }
                            }
                            if(row.id=="package_staging"){
                                val cap=remember(warningRevision){StorageCategoryQuota.limit(context,"package_staging")}
                                Text("Kesin yerel APK hazırlama kotası: "+cap+" GiB (0=kapalı). Android yükleyici veya güncelleme indirme alanını kapsamaz.",color=homeMuted(LocalTheme.current),fontSize=11.sp)
                                GlassButton("APK hazırlama kotası",Icons.Rounded.Settings,Modifier.fillMaxWidth(),enabled=!busy){
                                    val limits=StorageCategoryQuotaPolicy.limits
                                    scope.launch {
                                        if(StorageCategoryQuota.configure(context,"package_staging",limits[(limits.indexOf(cap)+1)%limits.size])){warningRevision++;message="Yeni APK hazırlama kotası kaydedildi; mevcut paketler korunur."}
                                        else message="APK hazırlama sürüyor veya kota kaydedilemedi."
                                    }
                                }
                            }
                            if(row.id=="catalogs")Text("Etkin yazma kotası: "+CatalogMaintenance.quotaMb(context)+" MiB (0=kapalı) • geçici dosyalar dahil",color=homeMuted(LocalTheme.current),fontSize=11.sp)
                            val destination=when(row.id){"books"->"haybook";"recordings"->"haytv";"transfers","captures"->"haycast";"wallpapers"->"wallpaper";"updates"->"update";else->null}
                            if(row.largestFiles.isNotEmpty()||destination!=null){
                                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                    if(row.largestFiles.isNotEmpty())GlassButton("Büyük dosyalar",Icons.Rounded.FolderOpen,Modifier.weight(1f),enabled=!busy){
                                        if(StorageOverview.allowed(context))largestCategory=row.id
                                    }
                                    if(destination!=null)GlassButton("İlgili bölüme git",Icons.Rounded.ArrowForward,Modifier.weight(1f),enabled=!busy){
                                        if(StorageOverview.allowed(context))onOpenCategory(destination)
                                    }
                                }
                            }
                        }
                    }
                    Text("Kitaplar, TV kayıtları, güncelleme ve HayCast dosyaları otomatik silinmez. Görsel önbelleği temizlenirse yeniden oluşabilir.",color=homeMuted(LocalTheme.current),fontSize=11.sp)
                }
            }
        }
    }
    if(reviewRecordBudget&&allowed){
        HayalDialogFocusGuard("storage_recording_budget")
        AlertDialog(onDismissRequest={reviewRecordBudget=false},title={Text("Kayıt depolama sınırları")},text={
            Column(Modifier.heightIn(max=380.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(5.dp)){
                HayTvRecordingBudgetPanel(context)
            }
        },confirmButton={TextButton(onClick={reviewRecordBudget=false;revision++}){Text("Kapat")}})
    }
    if(reviewTransfers&&allowed){
        StorageTransferReviewDialog(context,onClose={reviewTransfers=false},onChanged={revision++})
    }
    if(selectedDialog&&allowed){
        HayalDialogFocusGuard("storage_category_selection")
        var draft by remember{mutableStateOf(selectedIds)}
        val labels=mapOf("books" to "Kitaplar","recordings" to "Kayıtlar","transfers" to "Aktarımlar","captures" to "Ekran kayıtları","wallpapers" to "Duvar kağıtları","images" to "Görseller","updates" to "Güncellemeler","components" to "Bileşenler","catalogs" to "Uzak katalog","package_staging" to "APK hazırlama")
        AlertDialog(onDismissRequest={selectedDialog=false},title={Text("Ölçülecek kategoriler")},text={
            Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState())){
                StorageOverview.categoryIds(context).forEach{id->Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
                    Checkbox(id in draft,{checked->draft=if(checked)draft+id else draft-id})
                    Text(labels[id]?:id)
                }}
                TextButton(onClick={draft=StorageOverview.categoryIds(context).toSet()}){Text("Tümünü seç")}
            }
        },confirmButton={TextButton(onClick={if(StorageOverview.allowed(context)){selectedIds=draft;selectedDialog=false;largestCategory=null}},enabled=draft.isNotEmpty()){Text("Ölç")}},dismissButton={TextButton(onClick={selectedDialog=false}){Text("Vazgeç")}})
    }
    val selected=report?.rows?.firstOrNull{it.id==largestCategory}
    if(selected!=null&&allowed){
        HayalDialogFocusGuard("storage_largest_files")
        AlertDialog(onDismissRequest={largestCategory=null},title={Text(selected.title+" • Büyük dosyalar")},text={
            Column(Modifier.fillMaxWidth().heightIn(max=320.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
                Text("Bu ölçümde en büyük ${selected.largestFiles.size} dosya. Yol ve içerik gösterilmez."+if(selected.partial)" Tarama kısmi; listelenmeyen dosyalar olabilir."else "")
                selected.largestFiles.forEachIndexed{index,file->
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        Text("${index+1}. ${file.label}",Modifier.weight(1f),maxLines=2,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        Text(StorageOverview.size(file.bytes),fontWeight=FontWeight.SemiBold)
                    }
                }
                Text("Dosyaları silmek için ilgili bölümdeki kendi yönetim ve onay ekranını kullan. Bu liste hiçbir şeyi silmez.",fontSize=11.sp)
            }
        },confirmButton={TextButton(onClick={largestCategory=null}){Text("Kapat")}})
    }
    val warningRow=report?.rows?.firstOrNull{it.id==warningCategory&&StorageOverviewPolicy.warningCategory(it.id)}
    if(warningRow!=null&&allowed){
        HayalDialogFocusGuard("storage_warning_threshold")
        val current=remember(warningRevision,warningRow.id){StorageOverview.warning(context,warningRow.id)}
        AlertDialog(onDismissRequest={warningCategory=null},title={Text(warningRow.title+" • Uyarı eşiği")},text={
            Column(Modifier.fillMaxWidth().heightIn(max=320.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(5.dp)){
                Text("Yalnız bu ekrandaki gerçek ölçüm için uyarı eşiği. Seçim hemen kaydedilir. Dosyalar otomatik silinmez, kayıt ve indirme engellenmez.")
                StorageOverviewPolicy.warningLimits.forEach{limit->
                    val label=if(limit==0)"Kapalı"else "$limit GiB"
                    GlassButton(label+(if(current==limit)" ✓"else ""),Icons.Rounded.Settings,Modifier.fillMaxWidth(),enabled=!busy){
                        if(StorageOverview.allowed(context)){
                            message=if(StorageOverview.saveWarning(context,warningRow.id,limit))"Uyarı eşiği kaydedildi."else "Uyarı eşiği kaydedilemedi."
                            warningRevision++
                            warningCategory=null
                        }
                    }
                }
            }
        },confirmButton={TextButton(onClick={warningCategory=null}){Text("Kapat")}})
    }
    if(confirm&&allowed){
        HayalDialogFocusGuard("storage_image_clear")
        AlertDialog(onDismissRequest={confirm=false},title={Text("Görsel önbelleği temizlensin mi?")},text={Text("Yalnız yeniden oluşturulabilen görsel önbelleği temizlenecek. Kitap, kayıt, duvar kâğıdı ve ayarlar korunur.")},confirmButton={
            TextButton(onClick={
                confirm=false
                if(!busy&&StorageOverview.allowed(context)){busy=true;scope.launch{
                    try{
                        val measured=StorageOverview.clearImageCache(context)
                        message=if(measured==null)"Temizleme doğrulanamadı; diğer dosyalara dokunulmadı." else "Ölçülen azalma: ${StorageOverview.size((measured.first-measured.second).coerceAtLeast(0))}."
                        report=StorageOverview.report(context,selectedIds)
                    }catch(c:kotlinx.coroutines.CancellationException){throw c}catch(_:Exception){message="İşlem tamamlanamadı."}finally{busy=false}
                }}
            }){Text("Onayla ve temizle")}
        },dismissButton={TextButton(onClick={confirm=false}){Text("Vazgeç")}})
    }
}
