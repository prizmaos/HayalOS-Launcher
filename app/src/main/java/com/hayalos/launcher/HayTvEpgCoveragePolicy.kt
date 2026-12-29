package com.hayalos.launcher

import java.util.Locale
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Actual mapping coverage for the current authorized source, independent of guide filters. */
internal object HayTvEpgCoveragePolicy {
    data class Coverage(val channels:Int,val covered:Int) {
        val missing get() = channels - covered
    }
    fun summarize(sourceId:String,entries:List<IptvEntry>,programs:List<IptvProgram>,lockedKeys:Set<String>,manualTargets:Set<String> = emptySet()):Coverage {
        if(sourceId.isBlank())return Coverage(0,0)
        fun key(value:String)=value.trim().lowercase(Locale.ROOT)
        val guideIds=programs.asSequence().filter{it.sourceId==sourceId&&it.endMillis>it.startMillis}
            .map{key(it.channelId)}.filter{it.isNotBlank()}.toSet()
        val guideNames=guideIds.map{it.filter(Char::isLetterOrDigit)}.filter{it.isNotBlank()}.toSet()
        val visible=entries.asSequence().filter{it.sourceId==sourceId&&it.kind=="live"&&it.id.isNotBlank()&&
            !hayRadioKind(it.kind,it.group,it.sourceId,url=it.streamUrl)&&(it.sourceId+"|"+it.id) !in lockedKeys}.distinctBy{it.id}.toList()
        val matched=visible.count{entry->
            val manualTarget=HayTvEpgManualMappingPolicy.target(entry)?.takeIf{it in manualTargets}
            if(manualTarget!=null)manualTarget in guideIds else key(entry.id) in guideIds||key(entry.epgId) in guideIds||
                key(entry.name).filter(Char::isLetterOrDigit) in guideNames
        }
        return Coverage(visible.size,matched)
    }
    fun current(sourceId:String,entries:List<IptvEntry>,programs:List<IptvProgram>,lockedKeys:Set<String>,now:Long):Coverage {
        if(sourceId.isBlank())return Coverage(0,0)
        fun key(value:String)=value.trim().lowercase(Locale.ROOT)
        val active=programs.asSequence().filter{it.sourceId==sourceId&&it.startMillis<=now&&it.endMillis>now}.map{key(it.channelId)}.toSet()
        val visible=entries.asSequence().filter{it.sourceId==sourceId&&it.kind=="live"&&it.id.isNotBlank()&&
            !hayRadioKind(it.kind,it.group,it.sourceId,url=it.streamUrl)&&(it.sourceId+"|"+it.id) !in lockedKeys}.distinctBy{it.id}.toList()
        return Coverage(visible.size,visible.count{key(it.epgId.ifBlank{it.id}) in active})
    }
}

@Composable internal fun HayTvEpgCoveragePanel(sourceId:String,entries:List<IptvEntry>,programs:List<IptvProgram>,lockedKeys:Set<String>,loading:Boolean,failed:Boolean,manualTargets:Set<String> = emptySet(),reportMessage:String = "") {
    if(sourceId.isBlank())return
    var coverage by remember(sourceId,entries,programs,lockedKeys,manualTargets){mutableStateOf<HayTvEpgCoveragePolicy.Coverage?>(null)}
    var current by remember(sourceId,entries,programs,lockedKeys){mutableStateOf<HayTvEpgCoveragePolicy.Coverage?>(null)}
    LaunchedEffect(sourceId,entries,programs,lockedKeys,manualTargets){
        coverage=withContext(Dispatchers.Default){HayTvEpgCoveragePolicy.summarize(sourceId,entries,programs,lockedKeys,manualTargets)}
    }
    LaunchedEffect(sourceId,entries,programs,lockedKeys){
        while(true){
            current=withContext(Dispatchers.Default){HayTvEpgCoveragePolicy.current(sourceId,entries,programs,lockedKeys,System.currentTimeMillis())}
            kotlinx.coroutines.delay(60_000L)
        }
    }
    val result=coverage?:return
    Column(verticalArrangement=Arrangement.spacedBy(2.dp)){
        Text("EPG eşleşme durumu",color=Color.White,fontSize=11.sp,fontWeight=FontWeight.SemiBold)
        Text("${result.covered} / ${result.channels} kanal • ${result.missing} kanalda eşleşme yok",color=Color(0xFFD0D1DA),fontSize=10.sp)
        current?.let{Text("Şu anı kapsayan program: ${it.covered} / ${it.channels} kanal",color=Color(0xFFD0D1DA),fontSize=10.sp)}
        if(reportMessage.isNotBlank())Text(reportMessage,color=Color(0xFFD0D1DA),fontSize=10.sp)
        Text(when{
            loading->"Rehber yenileniyor; gösterilen sayılar son eldeki veridir."
            failed&&result.covered>0->"Son yenileme başarısız; eldeki eşleşmeler güncel olmayabilir."
            failed->"Kaynak güncel program vermedi. XMLTV adresini kontrol et."
            result.channels==0->"Bu kaynakta erişilebilir canlı kanal bulunmuyor."
            result.covered==0->"Bu kaynakta eşleşen program verisi bulunmuyor."
            else->"Mevcut program verisi; bu her kanal için anlık yayın bilgisi garantisi değildir."
        },color=Color(0xFFD0D1DA),fontSize=10.sp)
    }
}
