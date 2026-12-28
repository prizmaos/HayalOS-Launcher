package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.security.MessageDigest
import java.util.Locale

internal object HayTvSourceGroupVisibilityPolicy{
    const val MAX_RULES=256
    private val modes=setOf("live","radio","movie","series")
    private val fingerprint=Regex("[0-9a-f]{64}")
    fun normalized(group:String)=group.trim().lowercase(Locale.ROOT)
    fun key(sourceFingerprint:String,mode:String,group:String,episodeContext:Boolean=false):String?{
        if(episodeContext||mode !in modes||!sourceFingerprint.matches(fingerprint)||group.length>512)return null
        val normalized=normalized(group)
        val raw="$sourceFingerprint|$mode|${normalized.length}:$normalized"
        return MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8)).joinToString(""){"%02x".format(it.toInt() and 255)}
    }
    fun visible(hidden:Set<String>,sourceFingerprint:String,mode:String,group:String,episodeContext:Boolean)=
        key(sourceFingerprint,mode,group,episodeContext)?.let{it !in hidden}?:true
    fun change(old:Set<String>,key:String,expectedHidden:Boolean,hide:Boolean):Set<String>?{
        if(!key.matches(fingerprint)||old.size>MAX_RULES||old.any{!it.matches(fingerprint)}||(key in old)!=expectedHidden)return null
        val next=if(hide)old+key else old-key
        return next.takeIf{it.size<=MAX_RULES}
    }
}

internal object HayTvSourceGroupVisibilityStore{
    private const val KEY="source_group_hidden_v1"
    private fun prefs(context:Context)=context.getSharedPreferences("haytv_player",Context.MODE_PRIVATE)
    private fun checked(context:Context):Set<String>?=runCatching{
        val set=prefs(context).getStringSet(KEY,emptySet()).orEmpty().toSet()
        require(set.size<=HayTvSourceGroupVisibilityPolicy.MAX_RULES&&set.all{it.matches(Regex("[0-9a-f]{64}"))})
        set
    }.getOrNull()
    @Synchronized fun read(context:Context):Set<String> = if(canManageHayTvSources(context))checked(context).orEmpty()else emptySet()
    @Synchronized fun change(context:Context,key:String,expectedHidden:Boolean,hide:Boolean):Boolean{
        if(!canManageHayTvSources(context))return false
        val old=checked(context)?:return false
        val next=HayTvSourceGroupVisibilityPolicy.change(old,key,expectedHidden,hide)?:return false
        return prefs(context).edit().putStringSet(KEY,next).commit()&&checked(context)==next
    }
}

private data class SourceGroupRow(val key:String,val source:IptvSource,val group:String,val count:Int)
private fun sourceFingerprint(source:IptvSource)=HayTvSourceProbeHistory.key(source.id,source.type,source.address)

@Composable
internal fun HayTvSourceGroupVisibilityPanel(context:Context,channels:List<IptvEntry>,sources:List<IptvSource>,mode:String,hidden:Set<String>,onChanged:()->Unit){
    if(!canManageHayTvSources(context))return
    val latestChannels by rememberUpdatedState(channels)
    val latestSources by rememberUpdatedState(sources)
    val latestMode by rememberUpdatedState(mode)
    val rows=remember(channels,sources,mode){
        val byId=sources.associateBy{it.id}
        channels.groupBy{it.sourceId to HayTvSourceGroupVisibilityPolicy.normalized(it.group)}.values.mapNotNull{items->
            val entry=items.first()
            val source=byId[entry.sourceId]?:return@mapNotNull null
            val key=HayTvSourceGroupVisibilityPolicy.key(sourceFingerprint(source),mode,entry.group)?:return@mapNotNull null
            SourceGroupRow(key,source,entry.group.trim(),items.size)
        }.sortedWith(compareBy<SourceGroupRow>{it.source.name.lowercase(Locale.ROOT)}.thenBy{it.group.lowercase(Locale.ROOT)})
    }
    var query by remember(mode){mutableStateOf("")}
    var page by remember(mode,query){mutableIntStateOf(0)}
    var expanded by remember(mode){mutableStateOf(false)}
    var message by remember(mode){mutableStateOf("")}
    fun stillPresent(row:SourceGroupRow):Boolean{
        if(!canManageHayTvSources(context)||latestMode!=mode||latestSources.none{it==row.source})return false
        val valid=IptvVault.load(context).any{it==row.source}||
            (HAYALOS_BUILTIN_IPTV_SOURCES+HAYALOS_OPEN_FILMS).any{it==row.source&&HayTvSourceConsent.builtInAllowed(context,it)}
        val identity=sourceFingerprint(row.source)
        return valid&&latestChannels.any{it.sourceId==row.source.id&&HayTvSourceGroupVisibilityPolicy.key(identity,mode,it.group)==row.key}
    }
    Text("Kaynağa özel grup görünürlüğü",fontSize=13.sp)
    Text("Yalnız Player kategori, arama ve gezinti listelerini düzenler. Aktif yayını kesmez; PIN veya ebeveyn kilidi değildir.",fontSize=11.sp)
    HayTvTextButton(onClick={expanded=!expanded},modifier=Modifier.fillMaxWidth()){
        Text(if(expanded)"Grup düzenini kapat" else "Kaynak gruplarını düzenle")
    }
    if(expanded){
        HayalGatedTextField(value=query,onValueChange={query=it.take(80)},label={Text("Kaynak veya grup ara")},singleLine=true,modifier=Modifier.fillMaxWidth())
        val filtered=remember(rows,query){rows.filter{query.isBlank()||it.source.name.contains(query,true)||it.group.contains(query,true)}}
        val pages=((filtered.size+11)/12).coerceAtLeast(1)
        val currentPage=page.coerceIn(0,pages-1)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
            HayTvTextButton(enabled=currentPage>0,onClick={page=currentPage-1},modifier=Modifier.weight(1f)){Text("Önceki")}
            Text("${currentPage+1}/$pages • ${filtered.size}",fontSize=11.sp)
            HayTvTextButton(enabled=currentPage+1<pages,onClick={page=currentPage+1},modifier=Modifier.weight(1f)){Text("Sonraki")}
        }
        if(filtered.isEmpty())Text("Bu katalogda düzenlenebilir kaynak grubu bulunamadı.",fontSize=11.sp)
        filtered.drop(currentPage*12).take(12).forEach{row->
            val expectedHidden=row.key in hidden
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                Column(Modifier.weight(1f)){
                    Text(row.source.name+" • "+row.group.ifBlank{"Kategori yok"},fontSize=12.sp,maxLines=2)
                    Text("${row.count} içerik • "+(if(expectedHidden)"Gizli" else "Görünür"),fontSize=11.sp)
                }
                HayTvTextButton(onClick={
                    if(stillPresent(row)&&HayTvSourceGroupVisibilityStore.change(context,row.key,expectedHidden,!expectedHidden)){
                        message=if(expectedHidden)"Grup yeniden görünür." else "Grup katalogda gizlendi."
                        onChanged()
                    }else message="Kaynak veya görünürlük değişti; yeniden kontrol et."
                }){Text(if(expectedHidden)"Göster" else "Gizle")}
            }
        }
        if(message.isNotBlank())Text(message,fontSize=11.sp)
    }
}
