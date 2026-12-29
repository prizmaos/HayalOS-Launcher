package com.hayalos.launcher

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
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
import kotlinx.coroutines.withContext
import java.util.Calendar

internal object AppUsageReportPolicy {
    val periods=listOf(1,7,30)
    enum class Sort(val label:String){DURATION("Kullanım"),LAST("Son kullanım"),NAME("Ad")}
    data class Sample(val pkg:String,val duration:Long,val last:Long)
    data class Row(val pkg:String,val label:String,val duration:Long,val last:Long)
    fun add(a:Long,b:Long):Long {
        val x=a.coerceAtLeast(0L);val y=b.coerceAtLeast(0L)
        return if(x>Long.MAX_VALUE-y)Long.MAX_VALUE else x+y
    }
    fun rows(samples:List<Sample>,eligible:Map<String,String>,from:Long,to:Long):List<Row>{
        if(from<=0L||from>=to)return emptyList()
        return samples.asSequence().filter{it.pkg in eligible&&it.duration>=0L}
            .groupBy{it.pkg}.mapNotNull{(pkg,group)->
                val validLast=group.map{it.last}.filter{it in from..to}.maxOrNull()?:0L
                val duration=group.fold(0L){acc,sample->add(acc,sample.duration)}
                if(duration==0L&&validLast==0L)null else Row(pkg,eligible.getValue(pkg),duration,validLast)
            }
    }
    fun sorted(rows:List<Row>,sort:Sort):List<Row>{
        val byName=compareBy<Row>{it.label.lowercase(java.util.Locale.forLanguageTag("tr"))}.thenBy{it.pkg}
        return when(sort){
            Sort.DURATION->rows.sortedWith(compareByDescending<Row>{it.duration}.then(byName))
            Sort.LAST->rows.sortedWith(compareByDescending<Row>{it.last}.then(byName))
            Sort.NAME->rows.sortedWith(byName)
        }
    }
    fun begin(now:Long,days:Int):Long=Calendar.getInstance().apply{
        timeInMillis=now
        set(Calendar.HOUR_OF_DAY,0);set(Calendar.MINUTE,0);set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0)
        add(Calendar.DAY_OF_YEAR,1-(days.takeIf{it in periods}?:7))
    }.timeInMillis
}

internal object AppUsageReportReader {
    data class Report(val access:Boolean,val failed:Boolean,val from:Long,val until:Long,val rows:List<AppUsageReportPolicy.Row>)
    fun permitted(c:Context)=AdvancedPrefs.get(c).profile==HayalProfile.MAIN
    fun hasAccess(c:Context):Boolean=runCatching{
        val ops=c.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,Process.myUid(),c.packageName)==AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)
    suspend fun load(c:Context,days:Int,eligible:Map<String,String>):Report=withContext(Dispatchers.IO){
        val now=System.currentTimeMillis();val from=AppUsageReportPolicy.begin(now,days)
        if(!permitted(c)||!hasAccess(c))return@withContext Report(false,false,from,now,emptyList())
        val samples=runCatching {
            val manager=c.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            manager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY,from,now).orEmpty()
                .filter{it.packageName in eligible&&it.lastTimeStamp>=from&&it.firstTimeStamp<=now}
                .map{AppUsageReportPolicy.Sample(it.packageName,it.totalTimeInForeground,it.lastTimeUsed)}
        }.getOrNull()
        if(!permitted(c)||!hasAccess(c))return@withContext Report(false,false,from,now,emptyList())
        if(samples==null)return@withContext Report(true,true,from,now,emptyList())
        Report(true,false,from,now,AppUsageReportPolicy.rows(samples,eligible,from,now))
    }
}

@Composable
internal fun AppUsageReportDialog(ui:UiCtx,apps:List<TvApp>,onDismiss:()->Unit){
    val c=LocalContext.current
    val allowed=ui.store.mayManageLibrary()
    var days by remember{mutableIntStateOf(7)}
    var sort by remember{mutableStateOf(AppUsageReportPolicy.Sort.DURATION)}
    var revision by remember{mutableIntStateOf(0)}
    var report by remember{mutableStateOf<AppUsageReportReader.Report?>(null)}
    val eligible=apps.filter{it.pkg !in ui.store.hidden&&it.pkg!=c.packageName}
        .distinctBy{it.pkg}.associate{it.pkg to it.originalLabel}
    val lifecycle=androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycle){
        val observer=androidx.lifecycle.LifecycleEventObserver{_,event->
            if(event==androidx.lifecycle.Lifecycle.Event.ON_RESUME)revision++
        }
        lifecycle.lifecycle.addObserver(observer)
        onDispose{lifecycle.lifecycle.removeObserver(observer)}
    }
    LaunchedEffect(days,revision,eligible,allowed){
        report=null
        if(allowed) {
            val result=AppUsageReportReader.load(c,days,eligible)
            if(ui.store.mayManageLibrary())report=result
        }
    }
    if(!allowed)return
    HayalDialogFocusGuard("app_usage_report")
    AlertDialog(onDismissRequest=onDismiss,title={Text("Uygulama kullanım raporu")},text={
        Column(Modifier.fillMaxWidth().heightIn(max=420.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
            LazyRow(horizontalArrangement=Arrangement.spacedBy(5.dp)){
                items(AppUsageReportPolicy.periods){n->
                    GlassButton(if(n==1)"Bugün" else "$n gün",Icons.Rounded.Dashboard,selected=days==n){days=n}
                }
            }
            Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
                GlassButton("Sırala: ${sort.label}",Icons.Rounded.SwapVert,Modifier.weight(1f)){
                    val options=AppUsageReportPolicy.Sort.entries;sort=options[(options.indexOf(sort)+1)%options.size]
                }
                GlassButton("Yenile",Icons.Rounded.Refresh,Modifier.weight(1f)){revision++}
            }
            Text("Android'in döndürdüğü günlük uygulama ön-plan süreleri. Profil bazında değildir; birden çok pencere süreleri örtüşebilir, cihaz ekran açık toplamı değildir.",fontSize=11.sp)
            val current=report
            when {
                current==null -> Text("Ölçümler okunuyor…")
                !current.access-> {
                    Text("Kullanım erişimi kapalı. Gerçek ölçüm olmadan sayı gösterilmez.")
                    GlassButton("Kullanım iznini aç",Icons.Rounded.Settings,Modifier.fillMaxWidth()){
                        if(ui.store.mayManageLibrary())openSystemSettingsSafe(c,primaryAction=android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS,
                            helpOnFailure="Android kullanım erişimi ayarını aç.")
                    }
                }
                current.failed->Text("Android ölçümleri okuyamadı. Yeniden dene.")
                else->{
                    val rows=AppUsageReportPolicy.sorted(current.rows,sort)
                    val total=rows.fold(0L){acc,row->AppUsageReportPolicy.add(acc,row.duration)}
                    Text("${rows.size} ölçülen uygulama • ${formatUsageDurationTurkish(total)} uygulama süreleri toplamı",fontWeight=FontWeight.SemiBold)
                    if(rows.isEmpty()) Text("Bu aralıkta gösterilebilir ölçüm yok.",fontSize=12.sp)
                    LazyColumn(Modifier.weight(1f,fill=false),verticalArrangement=Arrangement.spacedBy(6.dp)){
                        items(rows,key={it.pkg}){row->
                            Column{
                                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                                    Text(row.label,Modifier.weight(1f),maxLines=1)
                                    Text(formatUsageDurationTurkish(row.duration),fontWeight=FontWeight.SemiBold)
                                }
                                if(total>0)LinearProgressIndicator(progress={ (row.duration.toDouble()/total.toDouble()).toFloat().coerceIn(0f,1f) },modifier=Modifier.fillMaxWidth())
                                if(row.last>0L)Text("Son kullanım: "+java.text.SimpleDateFormat("dd.MM HH:mm",TrLocale).format(java.util.Date(row.last)),fontSize=11.sp)
                            }
                        }
                    }
                }
            }
        }
    },confirmButton={TextButton(onClick=onDismiss){Text("Kapat")}})
}
