package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Locale

internal object HayTvCategoryAliasPolicy{
    const val MAX_ALIASES=256
    val modes=setOf("live","radio","movie","series")
    private val reserved=setOf("tumu","favoriler","favori tv","favori radyo")
    fun key(sourceId:String,mode:String,group:String,selectedSeries:Boolean=false):String?{
        if(selectedSeries||mode !in modes||sourceId.isBlank()||sourceId in setOf("external-share","haytv-recording")||group.isBlank()||sourceId.length>512||group.length>512)return null
        val normalized=group.trim().lowercase(Locale.ROOT)
        val raw="${sourceId.length}:$sourceId|$mode|${normalized.length}:$normalized"
        return MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8)).joinToString(""){"%02x".format(it.toInt() and 255)}
    }
    fun label(raw:String):String?{
        val value=raw.trim().replace(Regex("\\s+")," ")
        return value.takeIf{it.length in 1..40&&it.matches(Regex("[\\p{L}\\p{N} ._()'–-]+"))&&java.text.Normalizer.normalize(it.lowercase(Locale.ROOT).replace('ı','i'),java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"),"") !in reserved}
    }
    fun keys(aliases:Map<String,String>,source:String,mode:String,group:String,selectedSeries:Boolean):List<String>?=
        key(source,mode,group,selectedSeries)?.let{aliases[it]}?.let{label(it)}?.let(::listOf)
    fun matches(aliases:Map<String,String>,source:String,mode:String,group:String,selectedSeries:Boolean,category:String):Boolean?=
        keys(aliases,source,mode,group,selectedSeries)?.any{it.equals(category,true)}
}
internal object HayTvCategoryAliasStore{
    private const val KEY="local_category_aliases_v1"
    private fun prefs(c:Context)=c.getSharedPreferences("haytv_player",Context.MODE_PRIVATE)
    fun allowed(c:Context)=AdvancedPrefs.get(c).profile==HayalProfile.MAIN&&canManageHayTvSources(c)
    private fun checked(c:Context):Map<String,String>?=runCatching{
        val raw=prefs(c).getString(KEY,"{}")?:"{}";require(raw.length<=48_000)
        val obj=JSONObject(raw);require(obj.length()<=HayTvCategoryAliasPolicy.MAX_ALIASES)
        obj.keys().asSequence().associateWith{k->
            require(k.matches(Regex("[0-9a-f]{64}")))
            val v=obj.getString(k);require(HayTvCategoryAliasPolicy.label(v)==v);v
        }
    }.getOrNull()
    @Synchronized fun read(c:Context):Map<String,String> = if(allowed(c))checked(c).orEmpty()else emptyMap()
    @Synchronized fun change(c:Context,key:String,expected:String?,label:String?):Boolean{
        if(!allowed(c)||!key.matches(Regex("[0-9a-f]{64}"))||(label!=null&&HayTvCategoryAliasPolicy.label(label)!=label))return false
        val old=checked(c)?:return false
        if(old[key]!=expected)return false
        val next=if(label==null)old-key else old+(key to label)
        if(next.size>HayTvCategoryAliasPolicy.MAX_ALIASES||!allowed(c))return false
        val json=JSONObject();next.forEach{(k,v)->json.put(k,v)}
        return prefs(c).edit().putString(KEY,json.toString()).commit()&&checked(c)==next
    }
}
private data class CategoryAliasCandidate(val key:String,val source:String,val group:String,val count:Int)

@Composable internal fun HayTvCategoryAliasPanel(context:Context,channels:List<IptvEntry>,sources:List<IptvSource>,mode:String,aliases:Map<String,String>,onSaved:()->Unit){
    val latestChannels by rememberUpdatedState(channels)
    fun stillPresent(key:String)=latestChannels.any{HayTvCategoryAliasPolicy.key(it.sourceId,mode,it.group)==key}
    var expanded by remember(mode){mutableStateOf(false)}
    var query by remember(mode){mutableStateOf("")}
    var page by remember(mode){mutableIntStateOf(0)}
    var selected by remember(mode){mutableStateOf<String?>(null)}
    var draft by remember(mode){mutableStateOf("")}
    var expected by remember(mode){mutableStateOf<String?>(null)}
    var note by remember(mode){mutableStateOf("")}
    val candidates=remember(channels,sources,mode){
        val labels=sources.associate{it.id to it.name}
        channels.mapNotNull{entry->HayTvCategoryAliasPolicy.key(entry.sourceId,mode,entry.group)?.let{k->CategoryAliasCandidate(k,labels[entry.sourceId].orEmpty().ifBlank{"Kaynak"},entry.group.trim(),1)}}
            .groupBy{it.key}.values.map{items->items.first().copy(count=items.size)}.sortedWith(compareBy<CategoryAliasCandidate>{it.source}.thenBy{it.group})
    }
    HayTvTextButton(onClick={expanded=!expanded},modifier=Modifier.fillMaxWidth()){Text(if(expanded)"Kategori eşleştirmeyi kapat"else "Kaynak kategori eşleştirme • ${aliases.size} kural")}
    if(expanded&&HayTvCategoryAliasStore.allowed(context)){
        Text("Kaynağı değiştirmeden yalnız bu içerik türündeki kategorileri birleştir veya yeniden adlandır. Dizi sezonları, favoriler ve oynatma adresleri etkilenmez.",fontSize=11.sp,color=homeMuted(LocalTheme.current))
        HayalGatedTextField(value=query,onValueChange={query=it.take(80);page=0},label={Text("Kaynak veya kategori ara")},singleLine=true,modifier=Modifier.fillMaxWidth())
        val filtered=remember(candidates,query){candidates.filter{query.isBlank()||it.group.contains(query,true)||it.source.contains(query,true)}}
        val pageCount=((filtered.size+11)/12).coerceAtLeast(1);val currentPage=page.coerceIn(0,pageCount-1)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
            HayTvTextButton(onClick={page=(currentPage-1).coerceAtLeast(0)},modifier=Modifier.weight(1f)){Text("Önceki")}
            Text("${currentPage+1}/$pageCount • ${filtered.size}",fontSize=11.sp,color=homeInk(LocalTheme.current))
            HayTvTextButton(onClick={page=(currentPage+1).coerceAtMost(pageCount-1)},modifier=Modifier.weight(1f)){Text("Sonraki")}
        }
        filtered.drop(currentPage*12).take(12).forEach{row->
            HayTvTextButton(onClick={selected=row.key;expected=aliases[row.key];draft=expected.orEmpty();note=""},modifier=Modifier.fillMaxWidth()){
                Text((if(selected==row.key)"✓ "else "")+row.source+" • "+row.group+" (${row.count})"+(aliases[row.key]?.let{" → $it"}.orEmpty()),maxLines=2)
            }
        }
        selected?.let{key->
            val row=candidates.firstOrNull{it.key==key}
            if(row!=null){
                Text("Hedef ad: "+row.group,color=homeInk(LocalTheme.current),fontSize=12.sp)
                HayalGatedTextField(value=draft,onValueChange={draft=it.take(40)},label={Text("Türkçe kategori adı")},singleLine=true,modifier=Modifier.fillMaxWidth())
                val suggested=if(mode in setOf("live","radio"))HayTvLiveCategoryPolicy.order+listOf("Diğer") else listOf("Aksiyon","Macera","Dram","Komedi","Belgesel","Animasyon","Bilim Kurgu","Aile","Diğer")
                suggested.chunked(3).forEach{group->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(3.dp)){group.forEach{label->HayTvTextButton(onClick={draft=label},modifier=Modifier.weight(1f)){Text(label,fontSize=10.sp)}}}}
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    HayTvTextButton(onClick={
                        val label=HayTvCategoryAliasPolicy.label(draft)
                        if(label==null){note="Geçerli, özel olmayan bir kategori adı girin."}
                        else if(stillPresent(key)&&HayTvCategoryAliasStore.change(context,key,expected,label)){expected=label;note="Eşleştirme kaydedildi.";onSaved()}
                        else note="Kural veya profil değişti; yeniden seçin."
                    },modifier=Modifier.weight(1f)){Text("Eşleştir ve kaydet")}
                    if(expected!=null)HayTvTextButton(onClick={
                        if(stillPresent(key)&&HayTvCategoryAliasStore.change(context,key,expected,null)){expected=null;draft="";note="Asıl kategori geri geldi.";onSaved()}else note="Kural değişti; yeniden seçin."
                    },modifier=Modifier.weight(1f)){Text("Aslına dön")}
                }
            }
        }
        if(note.isNotBlank())Text(note,color=homeMuted(LocalTheme.current),fontSize=11.sp)
    }
}
