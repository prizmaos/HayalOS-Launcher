package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

internal object LocalMaintenancePolicy {
    fun interval(raw:Int):Int=if(raw in setOf(0,1,3,7))raw else 0
    fun shouldRun(owner:Boolean,days:Int,manual:Boolean):Boolean = owner && (manual || interval(days)>0)
    fun lowSpace(free:Long?,total:Long?):Boolean? {
        if(free==null||total==null||total<=0||free<0||free>total)return null
        return free<512L*1024*1024 || free.toDouble()/total<.05
    }
}

internal object HayalLocalMaintenance {
    private const val PREFS="hayalos_local_maintenance"
    private const val PERIODIC="hayalos_local_maintenance_periodic"
    private const val MANUAL="hayalos_local_maintenance_manual"
    private fun prefs(c:Context)=c.getSharedPreferences(PREFS,Context.MODE_PRIVATE)
    fun allowed(c:Context)=AdvancedPrefs.get(c).profile==HayalProfile.MAIN
    fun days(c:Context)=LocalMaintenancePolicy.interval(runCatching{prefs(c).getInt("days",0)}.getOrDefault(0))
    data class Summary(val at:Long,val free:Long?,val total:Long?,val imageBytes:Long?,val partial:Boolean,val catalogAt:Long,val result:String)
    fun latest(c:Context):Summary?{
        if(!allowed(c))return null
        val p=prefs(c);val at=p.getLong("at",0L);if(at<=0)return null
        return Summary(at,p.getLong("free",-1).takeIf{it>=0},p.getLong("total",-1).takeIf{it>0},
            p.getLong("images",-1).takeIf{it>=0},p.getBoolean("partial",true),p.getLong("catalog_at",0),p.getString("result","Bilinmiyor").orEmpty())
    }
    private fun readHistoryRaw(c:Context,now:Long):List<LocalMaintenanceHistoryPolicy.Sample> {
        return runCatching{
            val raw=prefs(c).getString("history_v1","[]").orEmpty()
            require(raw.length<=64*1024)
            val array=org.json.JSONArray(raw)
            require(array.length()<=LocalMaintenanceHistoryPolicy.LIMIT)
            (0 until array.length()).map{i->
                val item=array.getJSONObject(i)
                val categories=item.getJSONObject("categories")
                val values=categories.keys().asSequence().associateWith{id->
                    val v=categories.getJSONObject(id)
                    LocalMaintenanceHistoryPolicy.Measurement(v.getLong("bytes"),v.getBoolean("partial"))
                }
                LocalMaintenanceHistoryPolicy.Sample(item.getLong("at"),item.getLong("free").takeIf{it>=0L},
                    item.getLong("total").takeIf{it>0L},item.getLong("images").takeIf{it>=0L},item.getBoolean("partial"),
                    item.getLong("catalogAt"),item.getBoolean("completed"),values)
            }.filter{it.valid(now)}.distinctBy{it.at}.sortedByDescending{it.at}
        }.getOrDefault(emptyList())
    }
    @Synchronized fun history(c:Context):List<LocalMaintenanceHistoryPolicy.Sample> =
        if(allowed(c))readHistoryRaw(c,System.currentTimeMillis())else emptyList()
    @Synchronized fun clearHistory(c:Context):Boolean=allowed(c)&&prefs(c).edit().remove("history_v1").commit()
    @Synchronized private fun record(c:Context,manual:Boolean,report:StorageOverview.Report?):Boolean{
        if(!LocalMaintenancePolicy.shouldRun(allowed(c),days(c),manual))return false
        val now=System.currentTimeMillis()
        val images=report?.rows?.firstOrNull{it.id=="images"}?.bytes
        val sample=LocalMaintenanceHistoryPolicy.Sample(now,report?.internalFree,report?.internalTotal,images,
            report==null||report.internalFree==null||report.rows.any{it.partial},
            if(report==null)0L else RemoteContentUpdates.lastCheck(c).coerceIn(0L,now),
            report!=null,report?.rows?.filter{it.id in LocalMaintenanceHistoryPolicy.categoryIds}
                ?.associate{it.id to LocalMaintenanceHistoryPolicy.Measurement(it.bytes,it.partial)}.orEmpty())
        if(!sample.valid(now))return false
        val history=LocalMaintenanceHistoryPolicy.append(readHistoryRaw(c,now),sample,now)
        val json=org.json.JSONArray().apply{history.forEach{row->
            val categories=org.json.JSONObject()
            row.categories.forEach{(id,value)->categories.put(id,org.json.JSONObject().put("bytes",value.bytes).put("partial",value.partial))}
            put(org.json.JSONObject().put("at",row.at).put("free",row.free?:-1L).put("total",row.total?:-1L)
                .put("images",row.images?:-1L).put("partial",row.partial).put("catalogAt",row.catalogAt)
                .put("completed",row.completed).put("categories",categories))
        }}.toString()
        if(!LocalMaintenancePolicy.shouldRun(allowed(c),days(c),manual))return false
        return prefs(c).edit().putLong("at",sample.at).putLong("free",sample.free?:-1L).putLong("total",sample.total?:-1L)
            .putLong("images",sample.images?:-1L).putBoolean("partial",sample.partial).putLong("catalog_at",sample.catalogAt)
            .putString("result",if(sample.completed)"Yerel denetim tamamlandı" else "Yerel denetim tamamlanamadı")
            .putString("history_v1",json).commit()
    }
    fun configure(c:Context,days:Int):Boolean=runCatching{
        require(allowed(c)&&days==LocalMaintenancePolicy.interval(days))
        val p=prefs(c)
        val old=this.days(c)
        require(p.edit().putInt("days",days).commit())
        try{
            val wm=WorkManager.getInstance(c)
            if(days==0){
                wm.cancelUniqueWork(PERIODIC)
                wm.cancelUniqueWork(MANUAL)
            }else{
                val request=PeriodicWorkRequestBuilder<HayalLocalMaintenanceWorker>(days.toLong(),TimeUnit.DAYS)
                    .setInitialDelay(days.toLong(),TimeUnit.DAYS)
                    .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build()).build()
                wm.enqueueUniquePeriodicWork(PERIODIC,ExistingPeriodicWorkPolicy.UPDATE,request)
            }
        }catch(e:Exception){p.edit().putInt("days",old).commit();throw e}
        true
    }.getOrDefault(false)

    fun now(c:Context):Boolean=runCatching{
        require(allowed(c))
        val request=OneTimeWorkRequestBuilder<HayalLocalMaintenanceWorker>()
            .setInputData(workDataOf("manual" to true)).build()
        WorkManager.getInstance(c).enqueueUniqueWork(MANUAL,ExistingWorkPolicy.KEEP,request)
        true
    }.getOrDefault(false)

    suspend fun workState(c:Context):String=withContext(Dispatchers.IO){
        if(!allowed(c))return@withContext "Ana kullanıcı gerekli"
        runCatching {
            val wm=WorkManager.getInstance(c)
            val periodic=wm.getWorkInfosForUniqueWork(PERIODIC).get()
            val manual=wm.getWorkInfosForUniqueWork(MANUAL).get()
            val active=manual+periodic
            when{
                active.any{it.state==WorkInfo.State.RUNNING}->"Android: çalışıyor"
                active.any{it.state==WorkInfo.State.ENQUEUED}->"Android: sırada"
                active.any{it.state==WorkInfo.State.BLOCKED}->"Android: koşul bekleniyor"
                days(c)>0->"Android: etkin görev doğrulanamadı"
                else->"Zamanlama kapalı"
            }
        }.getOrDefault("Android görev durumu okunamadı")
    }

    suspend fun run(c:Context,manual:Boolean):Boolean=withContext(Dispatchers.IO){
        if(!LocalMaintenancePolicy.shouldRun(allowed(c),days(c),manual))return@withContext true
        val taskId="local_maintenance_scan"
        if(!HayalBackgroundTasks.tryStart(taskId,TaskKind.REFRESH))return@withContext true
        try{
            val report=StorageOverview.report(c)
            if(!LocalMaintenancePolicy.shouldRun(allowed(c),days(c),manual))return@withContext true
            record(c,manual,report)
        }catch(cancel:CancellationException){throw cancel}
        catch(_:Exception){
            record(c,manual,null)
            false
        }finally{HayalBackgroundTasks.finish(taskId)}
    }
}

class HayalLocalMaintenanceWorker(context:Context,params:WorkerParameters):CoroutineWorker(context,params){
    override suspend fun doWork():Result = if(HayalLocalMaintenance.run(applicationContext,inputData.getBoolean("manual",false)))Result.success()else Result.failure()
}

@Composable
internal fun HayalMaintenancePanel(){
    val context=LocalContext.current
    val theme=LocalTheme.current
    val quotaScope=rememberCoroutineScope()
    val owner=HayalLocalMaintenance.allowed(context)
    var revision by remember{mutableIntStateOf(0)}
    var status by remember{mutableStateOf("Android görev durumu okunuyor…")}
    var report by remember{mutableStateOf<HayalLocalMaintenance.Summary?>(null)}
    var history by remember{mutableStateOf<List<LocalMaintenanceHistoryPolicy.Sample>>(emptyList())}
    var historyOpen by remember{mutableStateOf(false)}
    var clearHistory by remember{mutableStateOf(false)}
    var message by remember{mutableStateOf("")}
    var mirrorInput by remember{mutableStateOf(CatalogSourcePolicy.source(context).orEmpty())}
    var signingInput by remember{mutableStateOf("")}
    var removeSigningPin by remember{mutableStateOf(false)}
    var catalogHealth by remember{mutableStateOf<RemoteContentUpdates.Health?>(null)}
    LaunchedEffect(owner,revision){
        catalogHealth=null
        if(owner)catalogHealth=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO){RemoteContentUpdates.health(context)}
    }
    val interval=remember(revision){HayalLocalMaintenance.days(context)}
    LaunchedEffect(owner,revision){
        report=null;history=emptyList()
        if(!owner){historyOpen=false;clearHistory=false}
        if(owner)while(true){
            status=HayalLocalMaintenance.workState(context)
            report=HayalLocalMaintenance.latest(context)
            history=HayalLocalMaintenance.history(context)
            delay(2500)
        }
    }
    if(!owner)return
    Panel(Modifier.fillMaxWidth(),"Otomatik yerel bakım"){
        Text("Kitap, kayıt, aktarım ve görsel önbellek metadata taraması. Kişisel içerik silinmez; ağ isteği veya APK kurulumu yapılmaz.",color=homeMuted(theme),fontSize=11.sp)
        Text("Zamanlama: ${if(interval==0)"Kapalı" else "$interval günde bir"} • $status",color=homeInk(theme),fontSize=13.sp)
        Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
            GlassButton("Kapalı",Icons.Rounded.Tune,Modifier.weight(1f),selected=interval==0){
                if(HayalLocalMaintenance.configure(context,0)){revision++;message="Zamanlama kapatıldı."}else message="Zamanlama değişmedi."
            }
            listOf(1,3,7).forEach{days->GlassButton("$days gün",Icons.Rounded.Tune,Modifier.weight(1f),selected=interval==days){
                if(HayalLocalMaintenance.configure(context,days)){revision++;message="Android uygun koşullarda denetleyecek."}else message="Zamanlama değişmedi."
            }}
        }
        GlassButton("Şimdi yerel kontrol",Icons.Rounded.Refresh,Modifier.fillMaxWidth()){
            message=if(HayalLocalMaintenance.now(context))"Yerel kontrol Android iş kuyruğuna istendi." else "İstek oluşturulamadı."
            revision++
        }
        val catalogDays=CatalogMaintenance.days(context)
        val catalogQuota=CatalogMaintenance.quotaMb(context)
        Text("Doğrulanmış uzak katalog • yalnız ölçülmeyen ağda",color=homeInk(theme),fontSize=13.sp)
        Text("Kaynak: "+(CatalogSourcePolicy.source(context)?:"Tanımlı kamuya açık ayna yok; paketli içerik korunur."),color=homeMuted(theme),fontSize=11.sp)
        Text("Özel GitHub deposu anonim raw adresi olarak kullanılamaz. Yalnız yetkili olduğunuz kamuya açık GitHub sahibi/depo adını girin. API anahtarı istenmez.",color=homeMuted(theme),fontSize=11.sp)
        val (editing,gate)=rememberTvKeyboardGate()
        androidx.compose.material3.OutlinedTextField(mirrorInput,{mirrorInput=it.take(140)},label={Text("Kamuya açık GitHub sahibi/depo")},readOnly=!editing,singleLine=true,modifier=Modifier.fillMaxWidth().then(gate))
        GlassButton("Ayna kaynağını kaydet",Icons.Rounded.Tune,Modifier.fillMaxWidth()){
            if(CatalogSourcePolicy.configure(context,mirrorInput)){if(mirrorInput.isBlank())CatalogMaintenance.configure(context,0);signingInput="";revision++;message="Ayna ayarı kaydedildi; ağ erişimi henüz test edilmedi."}
            else message="Geçersiz depo adı veya yetki."
        }
        val pinned=CatalogSourcePolicy.signingEnabled(context)
        val key=CatalogSourcePolicy.signingKey(context)
        Text(if(pinned) "İmza zorunlu • "+(key?.fingerprint?.chunked(8)?.joinToString(" ") ?: "Anahtar geçersiz; güncelleme kapalı") else
            "SHA-256 modu • yayıncı imzası bulunmuyor",color=homeInk(theme),fontSize=11.sp)
        Text("İsteğe bağlı: yayıncının bağımsız olarak doğruladığın RSA 2048–4096 bit açık anahtarını gir. Özel anahtar veya parola girmeyin. İmza etkinleşirse manifest.json.sig zorunludur; imzasız içeriğe otomatik dönülmez.",color=homeMuted(theme),fontSize=11.sp)
        val (keyEditing,keyGate)=rememberTvKeyboardGate()
        androidx.compose.material3.OutlinedTextField(signingInput,{signingInput=it.take(CatalogTrustPolicy.MAX_KEY)},
            label={Text("Yayıncı açık anahtarı (PEM veya Base64)")},readOnly=!keyEditing,maxLines=4,
            modifier=Modifier.fillMaxWidth().then(keyGate),enabled=CatalogSourcePolicy.source(context)!=null)
        GlassButton("Açık anahtarı doğrula ve sabitle",Icons.Rounded.Tune,Modifier.fillMaxWidth(),
            enabled=CatalogSourcePolicy.source(context)!=null&&signingInput.isNotBlank()){
            if(CatalogSourcePolicy.configureSigningKey(context,signingInput)){signingInput="";revision++;message="İmza zorunlu. Bu anahtarla yeni doğrulanmış katalog gelene kadar eski katalog kullanılmaz."}
            else message="Geçersiz RSA açık anahtar veya izin."
        }
        if(pinned)GlassButton("İmza zorunluluğunu kaldır…",Icons.Rounded.Tune,Modifier.fillMaxWidth()){
            removeSigningPin=true
        }
        if(removeSigningPin)androidx.compose.material3.AlertDialog(onDismissRequest={removeSigningPin=false},
            title={Text("Yayıncı imzasını kaldır?")},
            text={Text("Sonraki kataloglar yalnız HTTPS ve manifestin SHA-256 değerleriyle doğrulanır; yayıncının imzası doğrulanmaz. Mevcut imzalı makbuz artık kullanılmaz.")},
            confirmButton={androidx.compose.material3.TextButton(onClick={
                if(CatalogSourcePolicy.configureSigningKey(context,"")){revision++;message="İmza zorunluluğu kaldırıldı."}
                else message="İmza ayarı değişmedi."
                removeSigningPin=false
            }){Text("İmzayı kaldır")}},
            dismissButton={androidx.compose.material3.TextButton(onClick={removeSigningPin=false}){Text("Vazgeç")}})
        val health=catalogHealth
        if(health!=null) {
            Text(health.label+" • ${health.readable}/${health.total} yerel dosya"+
                if(health.verifiedAt>0) " • "+java.text.DateFormat.getDateTimeInstance().format(java.util.Date(health.verifiedAt)) else "",
                color=homeMuted(theme),fontSize=11.sp)
        }
        GlassButton("Yerel katalog doğrulamasını yenile",Icons.Rounded.Refresh,Modifier.fillMaxWidth()){revision++}
        Text("Bu kontrol katalog dosyalarını doğrular; kanal, radyo, film ve dizi akışlarının oynatılabilirliğini veya yayın hakkını doğrulamaz. Medya akışlarına istek yapılmaz.",color=homeMuted(theme),fontSize=11.sp)
        Text("Seçim otomatik JSON içerik indirmesini açıkça etkinleştirir. APK veya kullanıcı dosyası indirilmez.",color=homeMuted(theme),fontSize=11.sp)
        Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
            CatalogMaintenancePolicy.intervals.forEach{days->
                GlassButton(if(days==0)"Kapalı"else days.toString()+" gün",Icons.Rounded.Tune,Modifier.weight(1f),selected=catalogDays==days,enabled=days==0||CatalogSourcePolicy.source(context)!=null){
                    if(CatalogMaintenance.configure(context,days)){revision++;message="Uzak katalog zamanlaması güncellendi."}
                    else message="Zamanlama değiştirilemedi."
                }
            }
        }
        Text(CatalogMaintenance.status(context),color=homeMuted(theme),fontSize=11.sp)
        GlassButton("Uzak katalog kotası • "+(if(catalogQuota==0)"Varsayılan"else catalogQuota.toString()+" MB"),Icons.Rounded.Tune,Modifier.fillMaxWidth()){
            val choices=CatalogMaintenancePolicy.quotasMb
            quotaScope.launch {
                if(CatalogMaintenance.configureQuota(context,choices[(choices.indexOf(catalogQuota)+1)%choices.size])){revision++;message="Yeni indirmeler kota sınırına uyar. Mevcut içerikler silinmez."}
                else message="İndirme sürüyor veya ayar kaydedilemedi; tamamlandıktan sonra tekrar deneyin."
            }
        }
        Text("Kota yalnız doğrulanmış uzak katalog ve geçici dosyaları için geçerlidir. Kitap ve kayıt dosyaları bu kotadan bağımsızdır.",color=homeMuted(theme),fontSize=11.sp)
        val snapshot=report
        if(snapshot==null)Text("Henüz yerel bakım raporu yok.",color=homeMuted(theme),fontSize=11.sp)
        else {
            Text(snapshot.result+" • "+java.text.DateFormat.getDateTimeInstance().format(java.util.Date(snapshot.at)),color=homeInk(theme),fontSize=12.sp)
            Text("Kullanılabilir alan: ${StorageOverview.size(snapshot.free)} / ${StorageOverview.size(snapshot.total)} • Görsel cache: ${StorageOverview.size(snapshot.imageBytes)}",color=homeMuted(theme),fontSize=11.sp)
            if(snapshot.partial)Text("Tarama kısmi veya kesintili; ölçülmeyen alanlar olabilir.",color=theme.hues.a,fontSize=11.sp)
            if(LocalMaintenancePolicy.lowSpace(snapshot.free,snapshot.total)==true)Text("Depolama az. Temizlenecek alanı aşağıdaki depolama denetiminde kendin seç.",color=if(theme.light)Color(0xFF87570F)else Color(0xFFE8BD68),fontSize=11.sp)
            Text("Son başarılı içerik kontrolü: ${if(snapshot.catalogAt>0)java.text.DateFormat.getDateTimeInstance().format(java.util.Date(snapshot.catalogAt))else "bilinmiyor"}",color=homeMuted(theme),fontSize=11.sp)
        }
        GlassButton("Bakım geçmişi (${history.size})",Icons.Rounded.Refresh,Modifier.fillMaxWidth(),enabled=history.isNotEmpty()){
            if(HayalLocalMaintenance.allowed(context))historyOpen=true
        }
        if(message.isNotBlank())Text(message,color=homeMuted(theme),fontSize=11.sp)
    }
    if(historyOpen&&owner){
        HayalDialogFocusGuard("maintenance_history")
        androidx.compose.material3.AlertDialog(onDismissRequest={historyOpen=false},title={Text("Yerel bakım geçmişi")},text={
            Column(Modifier.fillMaxWidth().heightIn(max=350.dp).verticalScroll(androidx.compose.foundation.rememberScrollState()),verticalArrangement=Arrangement.spacedBy(7.dp)){
                Text("Son 14 denetimde yalnız tarih, dosya kategorilerinin ölçülen boyutu ve disk alanı saklanır.")
                val pair=history.filter{it.completed}.take(2)
                if(pair.size==2){
                    val delta=LocalMaintenanceHistoryPolicy.freeDelta(pair[0],pair[1])
                    if(delta!=null)Text("İki son başarılı ölçüm: boş alan "+if(delta>=0)"+"+StorageOverview.size(delta)else "-"+StorageOverview.size(-delta))
                    val names=mapOf("books" to "Kitaplar","recordings" to "Kayıtlar","transfers" to "Aktarımlar","captures" to "Ekran kayıtları","wallpapers" to "Duvar kâğıtları","images" to "Görsel önbelleği","updates" to "Güncellemeler","components" to "Bileşenler")
                    names.forEach{(id,name)->
                        val change=LocalMaintenanceHistoryPolicy.categoryDelta(pair[0],pair[1],id)
                        if(change!=null&&change!=0L)Text("$name: "+if(change>0)"+"+StorageOverview.size(change)else "-"+StorageOverview.size(-change),fontSize=11.sp)
                    }
                    Text("Kısmi ölçüm kategorilerinde değişim hesaplanmaz.",fontSize=11.sp)
                }
                history.forEach{sample->
                    Text(java.text.DateFormat.getDateTimeInstance().format(java.util.Date(sample.at))+
                        if(sample.completed)" • boş alan "+StorageOverview.size(sample.free)+(if(sample.partial)" • kısmi"else "")else " • başarısız")
                }
            }
        },confirmButton={androidx.compose.material3.TextButton(onClick={historyOpen=false}){Text("Kapat")}},
            dismissButton={androidx.compose.material3.TextButton(onClick={clearHistory=true}){Text("Geçmişi temizle")}})
    }
    if(clearHistory&&owner){
        HayalDialogFocusGuard("maintenance_history_clear")
        androidx.compose.material3.AlertDialog(onDismissRequest={clearHistory=false},title={Text("Bakım geçmişi temizlensin mi?")},
            text={Text("Yalnız yerel ölçüm geçmişi kaldırılır. Dosyalar, zamanlama ve son rapor korunur.")},
            confirmButton={androidx.compose.material3.TextButton(onClick={HayalLocalMaintenance.clearHistory(context);clearHistory=false;historyOpen=false;revision++}){Text("Temizle")}},
            dismissButton={androidx.compose.material3.TextButton(onClick={clearHistory=false}){Text("Vazgeç")}})
    }
}
