package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.layout.*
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
            val images=report.rows.firstOrNull{it.id=="images"}
            prefs(c).edit().putLong("at",System.currentTimeMillis())
                .putLong("free",report.internalFree?:-1).putLong("total",report.internalTotal?:-1)
                .putLong("images",images?.bytes?:-1)
                .putBoolean("partial",report.rows.any{it.partial}||report.internalFree==null)
                .putLong("catalog_at",RemoteContentUpdates.lastCheck(c))
                .putString("result","Yerel denetim tamamlandı").commit()
        }catch(cancel:CancellationException){throw cancel}
        catch(_:Exception){
            if(LocalMaintenancePolicy.shouldRun(allowed(c),days(c),manual))prefs(c).edit().putLong("at",System.currentTimeMillis())
                .putLong("free",-1).putLong("total",-1).putLong("images",-1)
                .putBoolean("partial",true).putLong("catalog_at",0).putString("result","Yerel denetim tamamlanamadı").commit()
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
    val owner=HayalLocalMaintenance.allowed(context)
    var revision by remember{mutableIntStateOf(0)}
    var status by remember{mutableStateOf("Android görev durumu okunuyor…")}
    var report by remember{mutableStateOf<HayalLocalMaintenance.Summary?>(null)}
    var message by remember{mutableStateOf("")}
    val interval=remember(revision){HayalLocalMaintenance.days(context)}
    LaunchedEffect(owner,revision){
        report=null
        if(owner)while(true){
            status=HayalLocalMaintenance.workState(context)
            report=HayalLocalMaintenance.latest(context)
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
        val snapshot=report
        if(snapshot==null)Text("Henüz yerel bakım raporu yok.",color=homeMuted(theme),fontSize=11.sp)
        else {
            Text(snapshot.result+" • "+java.text.DateFormat.getDateTimeInstance().format(java.util.Date(snapshot.at)),color=homeInk(theme),fontSize=12.sp)
            Text("Kullanılabilir alan: ${StorageOverview.size(snapshot.free)} / ${StorageOverview.size(snapshot.total)} • Görsel cache: ${StorageOverview.size(snapshot.imageBytes)}",color=homeMuted(theme),fontSize=11.sp)
            if(snapshot.partial)Text("Tarama kısmi veya kesintili; ölçülmeyen alanlar olabilir.",color=theme.hues.a,fontSize=11.sp)
            if(LocalMaintenancePolicy.lowSpace(snapshot.free,snapshot.total)==true)Text("Depolama az. Temizlenecek alanı aşağıdaki depolama denetiminde kendin seç.",color=if(theme.light)Color(0xFF87570F)else Color(0xFFE8BD68),fontSize=11.sp)
            Text("Son başarılı içerik kontrolü: ${if(snapshot.catalogAt>0)java.text.DateFormat.getDateTimeInstance().format(java.util.Date(snapshot.catalogAt))else "bilinmiyor"}",color=homeMuted(theme),fontSize=11.sp)
        }
        if(message.isNotBlank())Text(message,color=homeMuted(theme),fontSize=11.sp)
    }
}
