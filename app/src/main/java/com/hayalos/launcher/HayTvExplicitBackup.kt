package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject

/** Only explicitly approved equivalent live entries; no provider/name guessing or credential reuse. */
internal object HayTvExplicitBackupPolicy{
    data class Target(val key:String,val label:String)
    data class Session(val primary:String,val chain:List<Target>,val visited:Set<String>,val active:String){
        fun remaining()=chain.filter{it.key !in visited}
        fun advance(target:Target)=copy(visited=visited+target.key,active=target.key)
    }
    fun kind(entry:IptvEntry)=when{
        hayRadioKind(entry.kind,entry.group,entry.sourceId,url=entry.streamUrl)->"radio"
        entry.kind=="live"->"live"
        else->null
    }
    private fun direct(entry:IptvEntry,source:IptvSource)=source.id==entry.sourceId&&source.type !in setOf("stalker","stremio")&&
        kind(entry)!=null&&entry.id.isNotBlank()&&entry.streamUrl.startsWith("http",true)&&
        runCatching{java.net.URI(entry.streamUrl).let{it.scheme.lowercase(java.util.Locale.ROOT) in setOf("http","https")&&it.host!=null&&it.userInfo==null}}.getOrDefault(false)
    fun key(source:IptvSource?,entry:IptvEntry?):String?{
        if(source==null||entry==null||!direct(entry,source))return null
        return HayTvEpisodePersonalizationPolicy.hash(source.id,source.type,source.address,source.username,
            entry.id,kind(entry).orEmpty(),entry.name,entry.streamUrl)
    }
    fun valid(chain:List<Target>,primary:String)=chain.size<=3&&chain.map{it.key}.distinct().size==chain.size&&
        chain.all{it.key!=primary&&it.key.matches(Regex("[0-9a-f]{64}"))&&it.label.length in 1..100&&it.label.none{c->c.isISOControl()}&&"://" !in it.label}
    fun eligible(primary:IptvEntry,primarySource:IptvSource,target:IptvEntry,targetSource:IptvSource,locked:Set<String>,allowed:Set<String>):Boolean =
        direct(primary,primarySource)&&direct(target,targetSource)&&primarySource.id!=targetSource.id&&kind(primary)==kind(target)&&
            primarySource.id in allowed&&targetSource.id in allowed&&primary.sourceId+"|"+primary.id !in locked&&target.sourceId+"|"+target.id !in locked
    fun target(source:IptvSource,entry:IptvEntry):Target?=key(source,entry)?.let{key->
        val label=(entry.name+" • "+source.name).take(100).filterNot{it.isISOControl()}.takeUnless{"://" in it}.orEmpty().ifBlank{"Yedek yayın"}
        Target(key,label)
    }
    /** Match exactly one currently present catalogue item. Never pick an ambiguous or stale reference. */
    fun resolve(target:Target,entries:List<IptvEntry>,sources:Map<String,IptvSource>):IptvEntry?=
        entries.asSequence().filter{key(sources[it.sourceId],it)==target.key}.take(2).toList().singleOrNull()
}
internal object HayTvExplicitBackupStore{
    private fun prefs(ctx:Context)=ctx.getSharedPreferences("haytv_explicit_backup_v1",Context.MODE_PRIVATE)
    private fun decode(raw:String?,primary:String):List<HayTvExplicitBackupPolicy.Target>{
        if(raw==null)return emptyList()
        require(raw.length<=2048)
        val array=JSONArray(raw);require(array.length()<=3)
        val chain=(0 until array.length()).map{
            val obj=array.getJSONObject(it);HayTvExplicitBackupPolicy.Target(obj.getString("ref"),obj.getString("label"))
        }
        require(HayTvExplicitBackupPolicy.valid(chain,primary));return chain
    }
    fun read(ctx:Context,primary:String):List<HayTvExplicitBackupPolicy.Target> = runCatching{
        if(!primary.matches(Regex("[0-9a-f]{64}")))return emptyList()
        decode(prefs(ctx).getString(primary,null),primary)
    }.getOrDefault(emptyList())
    @Synchronized fun save(ctx:Context,primary:String,expected:List<HayTvExplicitBackupPolicy.Target>,next:List<HayTvExplicitBackupPolicy.Target>):Boolean=runCatching{
        if(!canManageHayTvSources(ctx)||!primary.matches(Regex("[0-9a-f]{64}"))||!HayTvExplicitBackupPolicy.valid(next,primary))return false
        val p=prefs(ctx)
        if(decode(p.getString(primary,null),primary)!=expected||(next.isNotEmpty()&&!p.contains(primary)&&p.all.size>=128))return false
        val array=JSONArray();next.forEach{array.put(JSONObject().put("ref",it.key).put("label",it.label))}
        val edit=p.edit();if(next.isEmpty())edit.remove(primary)else edit.putString(primary,array.toString())
        edit.commit()
    }.getOrDefault(false)
}
@Composable internal fun HayTvExplicitBackupEditor(primary:String,saved:List<HayTvExplicitBackupPolicy.Target>,candidates:List<Pair<IptvSource,IptvEntry>>,onSave:(List<HayTvExplicitBackupPolicy.Target>)->Boolean){
    var draft by remember(primary,saved){mutableStateOf(saved)}
    var query by remember(primary){mutableStateOf("")}
    var confirmed by remember(primary,saved){mutableStateOf(false)}
    var message by remember(primary){mutableStateOf("")}
    Text("Açıkça onaylanan yedek yayın zinciri",fontWeight=FontWeight.Bold)
    Text("En fazla üç yedek; her biri farklı kaynak olmalı. Yalnız aynı yayın olduğunu ve kişisel izleme hakkını doğruladığın içeriği seç. Kaynak/akış değişirse bağlantı geçersiz olur.",fontSize=11.sp)
    draft.forEachIndexed{index,target->key(target.key){
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
            Text("${index+1}. "+target.label,modifier=Modifier.weight(1f),fontSize=11.sp)
            HayTvTextButton(enabled=index>0,onClick={draft=draft.toMutableList().also{val item=it.removeAt(index);it.add(index-1,item)};confirmed=false}){Text("↑")}
            HayTvTextButton(enabled=index<draft.lastIndex,onClick={draft=draft.toMutableList().also{val item=it.removeAt(index);it.add(index+1,item)};confirmed=false}){Text("↓")}
            HayTvTextButton(onClick={draft=draft-target;confirmed=false}){Text("Kaldır")}
        }
    }}
    HayalGatedTextField(value=query,onValueChange={query=it.take(100)},singleLine=true,modifier=Modifier.fillMaxWidth(),label={Text("Diğer kaynakta gerçek yayın ara")})
    // Require a query to avoid loading thousands of candidate rows just by opening settings.
    val results=remember(candidates,query){
        if(query.isBlank())emptyList()else {
            val search=HayTvSearchQuery(query)
            candidates.asSequence().filter{search.matches(it.second.name,it.first.name,it.second.group)}.take(30).toList()
        }
    }
    if(results.isEmpty())Text(if(query.isBlank())"Kanal veya istasyon adını yaz."else "Erişimli eşleşme bulunamadı.",fontSize=11.sp)
    results.forEach{(source,entry)->
        val target=HayTvExplicitBackupPolicy.target(source,entry)
        if(target!=null)HayTvTextButton(enabled=draft.size<3&&draft.none{it.key==target.key},modifier=Modifier.fillMaxWidth(),onClick={draft=draft+target;confirmed=false}){Text("+ "+target.label,fontSize=11.sp)}
    }
    if(draft.isNotEmpty())HayTvTextButton(onClick={confirmed=!confirmed}){Text(if(confirmed)"✓ Yayın eşdeğerliği ve hakkım onaylı"else "Aynı yayın ve izleme hakkını onayla")}
    HayTvTextButton(enabled=draft!=saved&&(draft.isEmpty()||confirmed),onClick={message=if(onSave(draft))"Yedek zincir kaydedildi."else "Kaynak veya onay değişti."}){Text("Zinciri kaydet")}
    if(message.isNotBlank())Text(message,fontSize=11.sp)
}
