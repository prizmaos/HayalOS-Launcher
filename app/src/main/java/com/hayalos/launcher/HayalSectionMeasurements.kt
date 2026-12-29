package com.hayalos.launcher

import android.content.Context
import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/** Composition-start to first nonempty section container layout callback, not draw/interactive readiness or FPS. */
internal object HayalSectionMeasurementPolicy {
    val names=linkedMapOf("home" to "Ana ekran","apps" to "Uygulamalar","search" to "Arama","settings" to "Ayarlar","control" to "Kontrol merkezi","haytv" to "HayPlayer","haycast" to "HayCast","haybook" to "HayBook","update" to "Güncelleme","guide" to "Kılavuz","perf" to "Performans","storage_overview" to "Depolama","theme_install" to "Temalar","permissions" to "İzinler","ambient_gallery" to "Tablo modu","notif" to "Bildirimler")
    data class Sample(val section:String,val at:Long,val millis:Long)
    data class Summary(val count:Int,val latest:Long,val median:Long)
    fun valid(s:Sample,now:Long)=s.section in names&&s.at in 1..now&&s.millis in 0..60_000L
    fun bound(samples:List<Sample>,now:Long)=samples.filter{valid(it,now)}.sortedByDescending{it.at}.take(80)
    fun summarize(samples:List<Sample>,section:String):Summary? {
        val rows=samples.filter{it.section==section}.sortedByDescending{it.at}
        if(rows.isEmpty())return null
        val values=rows.map{it.millis}.sorted()
        val middle=values.size/2
        val median=if(values.size%2==0)(values[middle-1]+values[middle])/2 else values[middle]
        return Summary(rows.size,rows.first().millis,median)
    }
}
internal object HayalSectionMeasurements {
    private fun prefs(c:Context)=c.getSharedPreferences("hayal_section_layout_v1",Context.MODE_PRIVATE)
    fun owner(c:Context)=AdvancedPrefs.get(c).profile==HayalProfile.MAIN
    fun enabled(c:Context)=owner(c)&&prefs(c).getBoolean("enabled",false)
    fun configure(c:Context,value:Boolean)=owner(c)&&prefs(c).edit().putBoolean("enabled",value).commit()
    @Synchronized fun read(c:Context):List<HayalSectionMeasurementPolicy.Sample>{
        if(!owner(c))return emptyList()
        return runCatching{
            val raw=prefs(c).getString("samples","[]").orEmpty();require(raw.length<=32*1024)
            val json=JSONArray(raw);require(json.length()<=80)
            HayalSectionMeasurementPolicy.bound((0 until json.length()).map{index->
                val j=json.getJSONObject(index)
                HayalSectionMeasurementPolicy.Sample(j.getString("section"),j.getLong("at"),j.getLong("ms"))
            },System.currentTimeMillis())
        }.getOrDefault(emptyList())
    }
    @Synchronized fun record(c:Context,sample:HayalSectionMeasurementPolicy.Sample):Boolean{
        if(!enabled(c)||!HayalSectionMeasurementPolicy.valid(sample,System.currentTimeMillis()))return false
        val data=JSONArray().apply{
            HayalSectionMeasurementPolicy.bound(listOf(sample)+read(c),System.currentTimeMillis()).forEach{
                put(JSONObject().put("section",it.section).put("at",it.at).put("ms",it.millis))
            }
        }
        return enabled(c)&&prefs(c).edit().putString("samples",data.toString()).commit()
    }
}
@Composable internal fun rememberHayalSectionProbe(c:Context,page:String):Modifier{
    val scope=rememberCoroutineScope()
    val owner=HayalSectionMeasurements.owner(c)
    val enabled=remember(page,owner){HayalSectionMeasurements.enabled(c)}
    val start=remember(page,enabled){SystemClock.elapsedRealtime()}
    // Non-state latch: measurement itself never triggers another layout.
    val recorded=remember(page,enabled){java.util.concurrent.atomic.AtomicBoolean(false)}
    return if(!enabled||page !in HayalSectionMeasurementPolicy.names)Modifier else Modifier.onGloballyPositioned{position->
        if(position.size.width>0&&position.size.height>0&&HayalSectionMeasurements.enabled(c)&&recorded.compareAndSet(false,true)){
            val elapsed=SystemClock.elapsedRealtime()-start
            val sample=HayalSectionMeasurementPolicy.Sample(page,System.currentTimeMillis(),elapsed)
            scope.launch(Dispatchers.IO){HayalSectionMeasurements.record(c,sample)}
        }
    }
}
@Composable internal fun HayalSectionMeasurementPanel(c:Context){
    if(!HayalSectionMeasurements.owner(c))return
    val theme=LocalTheme.current
    var enabled by remember{mutableStateOf(HayalSectionMeasurements.enabled(c))}
    var rows by remember{mutableStateOf<List<HayalSectionMeasurementPolicy.Sample>>(emptyList())}
    LaunchedEffect(enabled){
        while(true){rows=kotlinx.coroutines.withContext(Dispatchers.IO){HayalSectionMeasurements.read(c)};kotlinx.coroutines.delay(2000)}
    }
    Panel(Modifier.fillMaxWidth(),"Bölüm yerleşim ölçümleri"){
        Text("İsteğe bağlı yerel ölçüm: bölüm oluşturulmaya başladıktan ilk dolu ölçülmüş yerleşim geri çağrısına kadar. Tam açılış, işlevsel hazırlık veya FPS ölçümü değildir.",color=homeMuted(theme),fontSize=11.sp)
        GlassButton(if(enabled)"Ölçüm açık"else "Ölçüm kapalı",Icons.Rounded.Tune,Modifier.fillMaxWidth(),selected=enabled){
            if(HayalSectionMeasurements.configure(c,!enabled))enabled=!enabled
        }
        if(rows.isEmpty())Text("Henüz gerçek bölüm ölçümü yok. Açıkken farklı bir bölüme geçin.",color=homeMuted(theme))
        HayalSectionMeasurementPolicy.names.forEach{(section,name)->
            HayalSectionMeasurementPolicy.summarize(rows,section)?.let{m->
                Text(name+" • son "+m.latest+" ms • medyan "+m.median+" ms • "+m.count+" örnek",color=homeInk(theme),fontSize=12.sp)
            }
        }
    }
}
