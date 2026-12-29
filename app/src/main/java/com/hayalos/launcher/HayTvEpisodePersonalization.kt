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

/** Source/item/series preference keys never contain raw endpoint, URL or credential. */
internal object HayTvEpisodePersonalizationPolicy {
    internal fun hash(vararg values:String):String{
        val md=MessageDigest.getInstance("SHA-256")
        values.forEach{value->
            val data=value.toByteArray(Charsets.UTF_8);val n=data.size
            md.update((n ushr 24).toByte());md.update((n ushr 16).toByte());md.update((n ushr 8).toByte());md.update(n.toByte());md.update(data)
        }
        return md.digest().joinToString(""){"%02x".format(Locale.ROOT,it.toInt() and 255)}
    }
    data class Scope(val sourceId:String,val seriesId:String,val key:String){
        fun owns(entry:IptvEntry)=entry.kind=="episode"&&entry.sourceId==sourceId&&entry.seriesId==seriesId&&entry.id.isNotBlank()
    }
    fun scope(source:IptvSource?,seriesId:String):Scope?{
        if(source==null||source.id.isBlank()||seriesId.isBlank()||seriesId.length>512)return null
        if(source.id in setOf("external-share","haytv-recording","haycast-received"))return null
        return Scope(source.id,seriesId,hash(source.id,source.type,source.address,source.username,seriesId))
    }
    fun episodeKey(entry:IptvEntry)=hash(entry.id)
    data class Coordinates(val season:Int?=null,val episode:Int?=null){
        fun valid()=(season==null||season in 0..999)&&(episode==null||episode in 1..9999)
        val empty get()=season==null&&episode==null
    }
    fun season(entry:IptvEntry,override:Coordinates?)=override?.season?:entry.seasonNumber?:HayTvAdaptivePolicy.season(entry.group,entry.name)
    fun episode(entry:IptvEntry,override:Coordinates?)=override?.episode?:entry.episodeNumber?:HayTvAdaptivePolicy.episode("",entry.name)
    fun group(entry:IptvEntry,override:Coordinates?)=override?.season?.let{"Sezon $it"}?:entry.group
    fun resolved(scope:Scope?,entries:List<IptvEntry>,stored:Map<String,Coordinates>):Map<String,Coordinates>{
        if(scope==null||stored.isEmpty())return emptyMap()
        return entries.asSequence().filter(scope::owns).mapNotNull{entry->stored[episodeKey(entry)]?.let{entry.id to it}}.toMap()
    }
    fun ordered(entries:List<IptvEntry>,overrides:Map<String,Coordinates>):List<IptvEntry> = entries.sortedWith(
        compareBy<IptvEntry>({season(it,overrides[it.id])?:Int.MAX_VALUE},{episode(it,overrides[it.id])?:Int.MAX_VALUE},
            {it.name.lowercase(Locale.forLanguageTag("tr-TR"))}))
    data class Intro(val start:Long,val end:Long){
        fun valid()=start>=0L&&end-start>=1000L&&end in 1000L..600000L
        fun target(position:Long,duration:Long):Long?=end.takeIf{valid()&&duration>10000L&&end<duration-5000L&&position in start until end}
    }
    fun parseClock(raw:String):Long?{
        if(!raw.matches(Regex("[0-9]{1,2}:[0-9]{2}")))return null
        val min=raw.substringBefore(':').toIntOrNull()?:return null
        val sec=raw.substringAfter(':').toIntOrNull()?:return null
        return (min*60000L+sec*1000L).takeIf{min in 0..10&&sec in 0..59&&it<=600000L}
    }
    fun clock(ms:Long):String=String.format(Locale.ROOT,"%02d:%02d",ms.coerceIn(0L,600000L)/60000L,ms.coerceIn(0L,600000L)/1000L%60L)
}
internal object HayTvEpisodePersonalizationStore {
    private fun prefs(ctx:Context)=ctx.getSharedPreferences("haytv_episode_personalization_v1",Context.MODE_PRIVATE)
    private fun decodeCoordinates(raw:String?):Map<String,HayTvEpisodePersonalizationPolicy.Coordinates>{
        if(raw==null)return emptyMap()
        require(raw.length<=48*1024)
        val json=JSONObject(raw);require(json.length()<=256)
        val result=linkedMapOf<String,HayTvEpisodePersonalizationPolicy.Coordinates>()
        val keys=json.keys()
        while(keys.hasNext()){
            val key=keys.next();require(key.matches(Regex("[0-9a-f]{64}")))
            val item=json.getJSONObject(key)
            val value=HayTvEpisodePersonalizationPolicy.Coordinates(if(item.isNull("s"))null else item.getInt("s"),
                if(item.isNull("e"))null else item.getInt("e"))
            require(value.valid()&&!value.empty);result[key]=value
        }
        return result
    }
    fun coordinates(ctx:Context,scope:HayTvEpisodePersonalizationPolicy.Scope?):Map<String,HayTvEpisodePersonalizationPolicy.Coordinates> =
        if(scope==null)emptyMap()else runCatching{decodeCoordinates(prefs(ctx).getString("group."+scope.key,null))}.getOrDefault(emptyMap())
    @Synchronized fun saveCoordinates(ctx:Context,scope:HayTvEpisodePersonalizationPolicy.Scope,entry:IptvEntry,expected:HayTvEpisodePersonalizationPolicy.Coordinates?,next:HayTvEpisodePersonalizationPolicy.Coordinates):Boolean=runCatching{
        if(!canManageHayTvSources(ctx)||!scope.owns(entry)||!next.valid())return false
        val key="group."+scope.key;val id=HayTvEpisodePersonalizationPolicy.episodeKey(entry)
        val values=decodeCoordinates(prefs(ctx).getString(key,null))
        if(values[id]!=expected||(!next.empty&&id !in values&&values.size>=256))return false
        val updated=if(next.empty)values-id else values+(id to next)
        val json=JSONObject();updated.forEach{(k,v)->json.put(k,JSONObject().put("s",v.season?:JSONObject.NULL).put("e",v.episode?:JSONObject.NULL))}
        val editor=prefs(ctx).edit();if(updated.isEmpty())editor.remove(key)else editor.putString(key,json.toString())
        editor.commit()
    }.getOrDefault(false)
    private fun introKey(scope:HayTvEpisodePersonalizationPolicy.Scope,entry:IptvEntry)="intro."+HayTvEpisodePersonalizationPolicy.hash(scope.key,entry.id)
    fun intro(ctx:Context,scope:HayTvEpisodePersonalizationPolicy.Scope?,entry:IptvEntry?):HayTvEpisodePersonalizationPolicy.Intro?=runCatching{
        if(scope==null||entry==null||!scope.owns(entry))return null
        val raw=prefs(ctx).getString(introKey(scope,entry),null)?:return null
        val json=JSONObject(raw);HayTvEpisodePersonalizationPolicy.Intro(json.getLong("start"),json.getLong("end")).takeIf{it.valid()}
    }.getOrNull()
    @Synchronized fun saveIntro(ctx:Context,scope:HayTvEpisodePersonalizationPolicy.Scope,entry:IptvEntry,expected:HayTvEpisodePersonalizationPolicy.Intro?,next:HayTvEpisodePersonalizationPolicy.Intro?):Boolean=runCatching{
        if(!canManageHayTvSources(ctx)||!scope.owns(entry)||(next!=null&&!next.valid())||intro(ctx,scope,entry)!=expected)return false
        val key=introKey(scope,entry);val p=prefs(ctx)
        if(next!=null&&p.getString(key,null)==null&&p.all.keys.count{it.startsWith("intro.")}>=512)return false
        val edit=p.edit();if(next==null)edit.remove(key)else edit.putString(key,JSONObject().put("start",next.start).put("end",next.end).toString())
        edit.commit()
    }.getOrDefault(false)
}

@Composable internal fun HayTvEpisodeGroupingEditor(identity:String,entry:IptvEntry,current:HayTvEpisodePersonalizationPolicy.Coordinates?,onSave:(HayTvEpisodePersonalizationPolicy.Coordinates)->Boolean){
    var expanded by remember(identity){mutableStateOf(false)}
    var season by remember(identity,current){mutableStateOf(current?.season?.toString().orEmpty())}
    var episode by remember(identity,current){mutableStateOf(current?.episode?.toString().orEmpty())}
    var message by remember(identity,current){mutableStateOf("")}
    HayTvTextButton(modifier=Modifier.fillMaxWidth(),onClick={expanded=!expanded}){Text("Sezon / bölüm düzenle")}
    if(expanded){
        Text("Bu bölüm • "+entry.name,fontSize=11.sp,maxLines=2)
        Text("Yalnız sıralama ve kategori değişir; yayın kimliği, izleme geçmişi ve kayıt dosyaları korunur. Boş alan sağlayıcı bilgisini kullanır.",fontSize=11.sp)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
            HayalGatedTextField(value=season,onValueChange={season=it.filter{c->c in '0'..'9'}.take(3)},modifier=Modifier.weight(1f),singleLine=true,label={Text("Sezon")})
            HayalGatedTextField(value=episode,onValueChange={episode=it.filter{c->c in '0'..'9'}.take(4)},modifier=Modifier.weight(1f),singleLine=true,label={Text("Bölüm")})
        }
        val value=HayTvEpisodePersonalizationPolicy.Coordinates(season.toIntOrNull(),episode.toIntOrNull())
        HayTvTextButton(enabled=value.valid(),onClick={message=if(onSave(value))"Bölüm sırası güncellendi."else "Kaynak değişti veya sınır dolu."}){Text("Kaydet")}
        if(current!=null)HayTvTextButton(onClick={message=if(onSave(HayTvEpisodePersonalizationPolicy.Coordinates()))"Sağlayıcı düzenine dönüldü." else "Kaynak değişti."}){Text("Sağlayıcı düzenine dön")}
        if(message.isNotBlank())Text(message,fontSize=11.sp)
    }
}
@Composable internal fun HayTvIntroEditor(identity:String,current:HayTvEpisodePersonalizationPolicy.Intro?,position:Long,duration:Long,
    onSave:(HayTvEpisodePersonalizationPolicy.Intro?)->Boolean){
    var expanded by remember(identity){mutableStateOf(false)}
    var start by remember(identity,current){mutableStateOf(HayTvEpisodePersonalizationPolicy.clock(current?.start?:0L))}
    var end by remember(identity,current){mutableStateOf(HayTvEpisodePersonalizationPolicy.clock(current?.end?:0L))}
    var message by remember(identity,current){mutableStateOf("")}
    HayTvTextButton(modifier=Modifier.fillMaxWidth(),onClick={expanded=!expanded}){Text("Bölüm giriş işareti")}
    if(expanded){
        Text("Bu bölümde giriş aralığını kendin işaretle. Sağlayıcının doğrulanmamış giriş bilgisi kullanılmaz. Otomatik atlama yok.",fontSize=11.sp)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
            HayalGatedTextField(value=start,onValueChange={start=it.filter{c->c.isDigit()||c==':'}.take(5)},modifier=Modifier.weight(1f),singleLine=true,label={Text("Başlangıç dk:sn")})
            HayalGatedTextField(value=end,onValueChange={end=it.filter{c->c.isDigit()||c==':'}.take(5)},modifier=Modifier.weight(1f),singleLine=true,label={Text("Bitiş dk:sn")})
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
            HayTvTextButton(modifier=Modifier.weight(1f),enabled=position in 0L..600000L,onClick={start=HayTvEpisodePersonalizationPolicy.clock(position)}){Text("Şimdiki başlangıç")}
            HayTvTextButton(modifier=Modifier.weight(1f),enabled=position in 0L..600000L,onClick={end=HayTvEpisodePersonalizationPolicy.clock(position)}){Text("Şimdiki bitiş")}
        }
        val from=HayTvEpisodePersonalizationPolicy.parseClock(start)
        val to=HayTvEpisodePersonalizationPolicy.parseClock(end)
        val candidate=if(from!=null&&to!=null)HayTvEpisodePersonalizationPolicy.Intro(from,to).takeIf{it.target(from,duration)!=null}else null
        HayTvTextButton(enabled=candidate!=null,onClick={candidate?.let{message=if(onSave(it))"İşaret kaydedildi."else "Bölüm değişti veya sınır dolu."}}){Text("Giriş aralığını kaydet")}
        if(current!=null)HayTvTextButton(onClick={message=if(onSave(null))"İşaret kaldırıldı."else "Bölüm değişti."}){Text("Giriş işaretini kaldır")}
        if(message.isNotBlank())Text(message,fontSize=11.sp)
    }
}
