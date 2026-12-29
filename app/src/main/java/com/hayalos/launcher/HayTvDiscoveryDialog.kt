package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Locale

private object HayTvDiscoveryStore{
    private const val KEY="rules_v1"
    private fun prefs(context:Context)=context.getSharedPreferences("haytv_discovery_local",Context.MODE_PRIVATE)
    fun read(context:Context):List<HayTvDiscoveryPolicy.Rule>{
        if(!canManageHayTvSources(context))return emptyList()
        return runCatching{
            val raw=prefs(context).getString(KEY,"[]").orEmpty()
            require(raw.length<=8192)
            val array=JSONArray(raw)
            require(array.length()<=HayTvDiscoveryPolicy.MAX_RULES)
            (0 until array.length()).mapNotNull{index->
                val o=array.getJSONObject(index)
                HayTvDiscoveryPolicy.Rule(o.getString("title"),o.getString("kind"),o.getString("term"),o.getString("group"),o.getString("source")).takeIf{it.valid()}
            }
        }.getOrDefault(emptyList())
    }
    @Synchronized fun replace(context:Context,expected:List<HayTvDiscoveryPolicy.Rule>,next:List<HayTvDiscoveryPolicy.Rule>):Boolean{
        if(!canManageHayTvSources(context)||read(context)!=expected||next.size>HayTvDiscoveryPolicy.MAX_RULES||
            next.any{!it.valid()}||next.distinct().size!=next.size)return false
        val data=JSONArray().apply{next.forEach{rule->put(JSONObject().put("title",rule.title).put("kind",rule.kind).put("term",rule.term)
            .put("group",rule.group).put("source",rule.source))}}
        return canManageHayTvSources(context)&&prefs(context).edit().putString(KEY,data.toString()).commit()
    }
}
private fun discoverySourceKey(source:IptvSource):String{
    val value=listOf(source.id,source.type,source.address).joinToString(""){"${it.length}:$it"}
    return MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8)).joinToString(""){"%02x".format(Locale.ROOT,it.toInt() and 255)}
}
private data class HayTvDiscoveryCandidate(val entry:IptvEntry,val source:IptvSource)
@Composable internal fun HayTvDiscoveryDialog(
    context:Context,entries:List<IptvEntry>,sources:List<IptvSource>,locked:Set<String>,
    freshAllowed:(IptvEntry,IptvSource)->Boolean,onClose:()->Unit,onOpen:(IptvEntry,IptvSource)->Boolean
){
    if(!canManageHayTvSources(context)){LaunchedEffect(Unit){onClose()};return}
    var rules by remember{mutableStateOf(HayTvDiscoveryStore.read(context))}
    var title by remember{mutableStateOf("Keşif listem")}
    var kind by remember{mutableStateOf("all")}
    var term by remember{mutableStateOf("")}
    var group by remember{mutableStateOf("")}
    var selectedSource by remember{mutableStateOf("")}
    var editing by remember{mutableStateOf<Int?>(null)}
    var selectedRule by remember{mutableStateOf<HayTvDiscoveryPolicy.Rule?>(null)}
    var results by remember{mutableStateOf(emptyList<HayTvDiscoveryCandidate>())}
    var totalMatches by remember{mutableIntStateOf(0)}
    var page by remember{mutableIntStateOf(0)}
    var running by remember{mutableStateOf(false)}
    var status by remember{mutableStateOf("")}
    val sourceKeys=remember(sources){sources.associateWith(::discoverySourceKey)}
    fun draft()=HayTvDiscoveryPolicy.Rule(title.trim(),kind,term.trim(),group.trim(),selectedSource)
    fun select(rule:HayTvDiscoveryPolicy.Rule,index:Int?){
        title=rule.title;kind=rule.kind;term=rule.term;group=rule.group;selectedSource=rule.source;editing=index
    }
    LaunchedEffect(selectedRule,entries,sources,locked){
        page=0;results=emptyList();totalMatches=0
        val rule=selectedRule?:return@LaunchedEffect
        running=true
        try{
            val matches=withContext(Dispatchers.Default){
                val indexed=sourceKeys.entries.groupBy{it.key.id}.mapNotNull{(id,matches)->matches.singleOrNull()?.let{id to it}}.toMap()
                val authorized=indexed.filterValues{(_,sourceKey)->rule.source.isEmpty()||sourceKey==rule.source}
                    .filterValues{(source,_)->HayTvSourceConsent.accepted(context,source.address,source.type)}
                val result=ArrayList<HayTvDiscoveryCandidate>()
                val seen=HashSet<Pair<String,String>>()
                val low=(context.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager)?.isLowRamDevice?:true
                val maxResults=if(low)500 else 2000
                for(entry in entries){
                    ensureActive()
                    val (source,key)=authorized[entry.sourceId]?:continue
                    if(entry.sourceId+"|"+entry.id in locked||!HayTvDiscoveryPolicy.matches(rule,entry.kind,entry.name,entry.group,key))continue
                    if(seen.add(entry.sourceId to entry.id)&&result.size<maxResults)result.add(HayTvDiscoveryCandidate(entry,source))
                }
                result.toList() to seen.size
            }
            if(canManageHayTvSources(context)){results=matches.first;totalMatches=matches.second}
        }finally{running=false}
    }
    HayTvAlertDialog(onDismissRequest=onClose,dialogId="haytv_discovery_local_rules",title={Text("HayPlayer • akıllı keşif")},text={
        Column(Modifier.fillMaxWidth().heightIn(max=550.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Text("Sadece yüklenmiş ve izinli kaynakların gerçek içerikleri. Kaynaklar birleştirilmez, yeni yayın aranmaz.",fontSize=11.sp)
            if(rules.isNotEmpty())Text("Kural kitaplığım",fontWeight=FontWeight.Bold)
            rules.forEachIndexed{index,rule->
                Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    HayTvTextButton(modifier=Modifier.weight(1f),onClick={select(rule,index);selectedRule=rule}){Text(rule.title,maxLines=1)}
                    HayTvTextButton(onClick={
                        if(HayTvDiscoveryStore.replace(context,rules,rules.filterIndexed{i,_->i!=index})){
                            rules=HayTvDiscoveryStore.read(context);editing=null;selectedRule=null;status="Kural silindi."
                        }else status="Kural değişti; yeniden açın."
                    }){Text("Sil")}
                }
            }
            OutlinedTextField(value=title,onValueChange={title=it.take(48)},label={Text("Kural adı")},singleLine=true,modifier=Modifier.fillMaxWidth())
            Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                listOf("all" to "Tümü","live" to "TV","radio" to "Radyo","movie" to "Film","series" to "Dizi").forEach{(key,label)->
                    HayTvTextButton(modifier=Modifier.weight(1f),onClick={kind=key}){Text(if(kind==key)"✓ $label"else label,fontSize=10.sp,maxLines=1)}
                }
            }
            OutlinedTextField(value=term,onValueChange={term=it.take(80)},label={Text("İçerik adı içerir")},singleLine=true,modifier=Modifier.fillMaxWidth())
            OutlinedTextField(value=group,onValueChange={group=it.take(80)},label={Text("Kategori içerir")},singleLine=true,modifier=Modifier.fillMaxWidth())
            HayTvTextButton(onClick={selectedSource=""},modifier=Modifier.fillMaxWidth()){Text(if(selectedSource.isEmpty())"✓ Tüm izinli kaynaklar"else "Tüm izinli kaynaklar")}
            sourceKeys.entries.take(40).forEach{(source,key)->
                HayTvTextButton(onClick={selectedSource=key},modifier=Modifier.fillMaxWidth()){
                    Text((if(selectedSource==key)"✓ "else "")+source.name.take(70),maxLines=1)
                }
            }
            if(sourceKeys.size>40)Text("İlk 40 kaynak gösteriliyor; kayıtlı kural kaynak değiştiğinde sonuç vermez.",fontSize=10.sp)
            Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                HayTvTextButton(modifier=Modifier.weight(1f),enabled=draft().valid(),onClick={selectedRule=draft();status=""}){Text("Uygula")}
                HayTvTextButton(modifier=Modifier.weight(1f),enabled=draft().valid(),onClick={
                    val rule=draft();val index=editing
                    val next=if(index!=null&&index in rules.indices)rules.mapIndexed{i,old->if(i==index)rule else old}else rules+rule
                    if(HayTvDiscoveryStore.replace(context,rules,next)){rules=HayTvDiscoveryStore.read(context);editing=null;selectedRule=rule;status="Kural kaydedildi."}
                    else status="Kural kaydedilemedi; 12 kural sınırı veya değişiklik var."
                }){Text("Kaydet")}
                HayTvTextButton(onClick={editing=null;title="Yeni keşif";kind="all";term="";group="";selectedSource=""}){Text("Yeni")}
            }
            if(status.isNotBlank())Text(status,fontSize=11.sp)
            if(running)Text("Mevcut katalog süzülüyor…")
            else if(selectedRule!=null){
                val pageMax=(results.size-1).coerceAtLeast(0)/HayTvDiscoveryPolicy.PAGE_SIZE
                val safePage=page.coerceIn(0,pageMax)
                Text("$totalMatches gerçek eşleşme • Sayfa ${safePage+1}/${pageMax+1}")
                if(totalMatches>results.size)Text("İlk ${results.size} sonuç cihaz belleği için gösteriliyor. Daha dar kural uygulayın.",fontSize=10.sp)
                Row{
                    HayTvTextButton(enabled=safePage>0,onClick={page=safePage-1}){Text("Önceki")}
                    HayTvTextButton(enabled=safePage<pageMax,onClick={page=safePage+1}){Text("Sonraki")}
                }
                results.drop(safePage*HayTvDiscoveryPolicy.PAGE_SIZE).take(HayTvDiscoveryPolicy.PAGE_SIZE).forEach{candidate->
                    HayTvTextButton(onClick={
                        if(!canManageHayTvSources(context)||!freshAllowed(candidate.entry,candidate.source)||!onOpen(candidate.entry,candidate.source))
                            status="İçerik veya kaynak izni değişti; tekrar uygulayın."
                    },modifier=Modifier.fillMaxWidth()){
                        Column(Modifier.fillMaxWidth()){
                            Text(candidate.entry.name.take(120),maxLines=1)
                            Text(candidate.source.name.take(48)+" • "+candidate.entry.group.take(72),fontSize=10.sp,maxLines=1)
                        }
                    }
                }
            }
        }
    },confirmButton={HayTvTextButton(onClick=onClose){Text("Kapat")}})
}
