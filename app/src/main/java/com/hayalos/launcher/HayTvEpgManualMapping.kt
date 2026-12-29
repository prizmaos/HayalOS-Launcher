package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Locale

/** Owner-defined XMLTV IDs never replace playback/catalog IDs. HD/SD aliases share one logical target. */
internal object HayTvEpgManualMappingPolicy {
    const val MAX_MAPPINGS = 128
    const val MAX_ID_LENGTH = 160
    private fun hash(vararg values:String):String {
        val digest=MessageDigest.getInstance("SHA-256")
        for(value in values) {
            val bytes=value.toByteArray(Charsets.UTF_8)
            val size=bytes.size
            digest.update((size ushr 24).toByte());digest.update((size ushr 16).toByte())
            digest.update((size ushr 8).toByte());digest.update(size.toByte());digest.update(bytes)
        }
        return digest.digest().joinToString(""){"%02x".format(it.toInt() and 255)}
    }
    // Never store a raw endpoint/account/credential as a preference key.
    fun scopeKey(source:IptvSource):String = hash(source.id,source.type,source.address,source.username,source.epgUrl)
    fun xmlId(value:String):String? {
        if(value.length>MAX_ID_LENGTH || value.any{it.isISOControl()})return null
        val normalized=value.trim().lowercase(Locale.ROOT)
        return normalized.takeIf{it.length in 1..MAX_ID_LENGTH&&it.any(Char::isLetterOrDigit)&&
            it.all{c->c.isLetterOrDigit()||Character.getType(c)==Character.NON_SPACING_MARK.toInt()||c in " ._:-@+"}}
    }
    fun target(entry:IptvEntry):String?=xmlId(entry.epgId.ifBlank{entry.id})
    fun supports(source:IptvSource):Boolean=source.id.isNotBlank()&&
        (source.epgUrl.isNotBlank()||source.type in setOf("nexus","m3u","url","txt","xtream","file"))
    private fun live(source:IptvSource,entry:IptvEntry):Boolean=entry.sourceId==source.id&&entry.kind=="live"&&entry.id.isNotBlank()&&
        !hayRadioKind(entry.kind,entry.group,entry.sourceId,url=entry.streamUrl)
    fun eligibleTarget(source:IptvSource,entry:IptvEntry,entries:List<IptvEntry>,locked:Set<String>):String? {
        if(!supports(source)||!live(source,entry))return null
        val wanted=target(entry)?:return null
        val variants=entries.filter{live(source,it)&&target(it)==wanted}
        return wanted.takeIf{variants.any{it.id==entry.id}&&variants.none{(it.sourceId+"|"+it.id) in locked}}
    }
    fun effective(source:IptvSource,entries:List<IptvEntry>,locked:Set<String>,saved:Map<String,String>):Map<String,String> {
        if(!supports(source)||saved.isEmpty())return emptyMap()
        val candidates=entries.asSequence().filter{live(source,it)}.mapNotNull{entry->
            target(entry)?.takeIf{it in saved}?.let{it to ((entry.sourceId+"|"+entry.id) in locked)}
        }.groupBy({it.first},{it.second})
        return saved.filterKeys{key->candidates[key]?.let{states->states.isNotEmpty()&&states.none{it}}==true}
    }
    // Empty input resets one override; duplicate provider aliases, URLs and unbounded IDs are rejected.
    fun update(existing:Map<String,String>,target:String,raw:String):Map<String,String>? {
        if(xmlId(target)!=target||existing.size>MAX_MAPPINGS)return null
        if(raw.isEmpty())return existing-target
        val provider=xmlId(raw)?:return null
        if(existing.any{it.key!=target&&it.value==provider})return null
        if(target !in existing&&existing.size>=MAX_MAPPINGS)return null
        return existing+(target to provider)
    }
}

internal object HayTvEpgManualMappingStore {
    private const val PREFS="haytv_epg_manual_mapping_v1"
    private fun decode(text:String?):Map<String,String> {
        if(text==null)return emptyMap()
        require(text.length<=64*1024)
        val json=JSONObject(text)
        require(json.length()<=HayTvEpgManualMappingPolicy.MAX_MAPPINGS)
        var map=emptyMap<String,String>()
        val keys=json.keys()
        while(keys.hasNext()){
            val target=keys.next()
            val value=json.get(target) as? String ?: error("Invalid XMLTV ID")
            require(HayTvEpgManualMappingPolicy.xmlId(value)==value)
            map=HayTvEpgManualMappingPolicy.update(map,target,value) ?: error("Invalid XMLTV mapping")
        }
        return map
    }
    @Synchronized fun read(context:Context,source:IptvSource):Map<String,String> = runCatching {
        decode(context.getSharedPreferences(PREFS,Context.MODE_PRIVATE)
            .getString(HayTvEpgManualMappingPolicy.scopeKey(source),null))
    }.getOrDefault(emptyMap())

    @Synchronized fun save(context:Context,source:IptvSource,target:String,raw:String,expected:String?):Boolean {
        if(!canManageHayTvSources(context)||!HayTvEpgManualMappingPolicy.supports(source))return false
        return runCatching {
            val prefs=context.getSharedPreferences(PREFS,Context.MODE_PRIVATE)
            val key=HayTvEpgManualMappingPolicy.scopeKey(source)
            val existing=decode(prefs.getString(key,null))
            if(existing[target]!=expected)return false
            val updated=HayTvEpgManualMappingPolicy.update(existing,target,raw)?:return false
            val edit=prefs.edit()
            if(updated.isEmpty())edit.remove(key)else edit.putString(key,JSONObject(updated).toString())
            edit.commit()
        }.getOrDefault(false)
    }
}

@Composable internal fun HayTvEpgManualMappingEditor(scope:String,target:String,current:String?,onSave:(String)->Boolean) {
    var expanded by remember(scope,target){mutableStateOf(false)}
    var draft by remember(scope,target,current){mutableStateOf(current.orEmpty())}
    var failed by remember(scope,target,current){mutableStateOf(false)}
    Column(verticalArrangement=Arrangement.spacedBy(3.dp)){
        Text(if(current==null)"EPG kimliği: otomatik" else "EPG kimliği: elle eşleştirilmiş",color=Color.White,fontSize=10.sp,fontWeight=FontWeight.SemiBold)
        HayTvTextButton(onClick={expanded=!expanded;draft=current.orEmpty();failed=false}){Text(if(expanded)"Kimlik düzenlemeyi kapat" else "XMLTV kanal kimliğini düzenle",fontSize=10.sp)}
        if(expanded){
            Text("Sağlayıcının XMLTV kanal kimliğini yaz (URL değil). Aynı rehber kimliğini kullanan HD/SD yayınlar birlikte değişir.",color=Color(0xFFD0D1DA),fontSize=10.sp)
            HayalGatedTextField(value=draft,onValueChange={draft=it.take(HayTvEpgManualMappingPolicy.MAX_ID_LENGTH);failed=false},
                modifier=Modifier.fillMaxWidth(),singleLine=true,label={Text("XMLTV kanal kimliği",fontSize=10.sp)})
            HayTvTextButton(enabled=HayTvEpgManualMappingPolicy.xmlId(draft)!=null,onClick={
                failed=!onSave(draft)
                if(!failed)expanded=false
            }){Text("Kaydet ve rehberi yenile",fontSize=10.sp)}
            if(current!=null)HayTvTextButton(onClick={
                failed=!onSave("")
                if(!failed)expanded=false
            }){Text("Otomatik eşleştirmeye dön",fontSize=10.sp)}
            if(failed)Text("Kaydedilemedi. Kimlik başka kanala atanmış, sınır dolu veya kaynak/değer değişmiş olabilir.",color=Color(0xFFFFC8A5),fontSize=10.sp)
        }
    }
}
