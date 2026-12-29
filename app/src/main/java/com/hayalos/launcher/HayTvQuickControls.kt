package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import coil.compose.AsyncImage
import org.json.JSONArray

internal object HayTvQuickControlPolicy{
    val labels=linkedMapOf("play_pause" to "Oynat / duraklat","prev" to "Önceki","next" to "Sonraki","seek_back" to "Geri sar",
        "seek_forward" to "İleri sar","mute" to "Sessize al","volume_down" to "Sesi azalt","volume_up" to "Sesi artır",
        "aspect" to "Ekran oranı","speed" to "Oynatma hızı","audio_track" to "Ses dili","quality" to "Kalite",
        "epg" to "Yayın akışı / liste","zap" to "Hızlı zap","info" to "Bilgi","settings" to "Player ayarları")
    fun valid(actions:List<String>)=actions.size<=6&&actions.distinct()==actions&&actions.all{it in labels}
    fun available(action:String,mode:String,seekable:Boolean,hasContent:Boolean,locked:Boolean):Boolean{
        if(locked||action !in labels)return false
        if(action in setOf("zap","settings","epg"))return true
        if(!hasContent)return false
        return when(action){
            "seek_back","seek_forward"->seekable&&mode!="radio"
            "speed"->mode in setOf("movie","series")
            "quality","aspect"->mode!="radio"
            else->true
        }
    }
    /** Reorder only recognized unique optional utility slots; mandatory transport and every unknown
     * control stay in their original positions. No duplicate or hidden playback action. */
    fun utilityOrder(ids:List<String?>,selected:List<String>):List<Int>{
        if(!valid(selected)||selected.isEmpty())return ids.indices.toList()
        val movable=setOf("mute","aspect","speed","audio_track","quality","epg")
        val slots=ids.indices.filter{index->val id=ids[index]?:return@filter false;id in movable&&ids.count{it==id}==1}
        val preferred=selected.mapNotNull{key->slots.firstOrNull{ids[it]==key}}
        val ordered=preferred+slots.filterNot{it in preferred}
        val bySlot=slots.zip(ordered).toMap()
        return ids.indices.map{bySlot[it]?:it}
    }
    fun key(theme:String,mode:String)=HayTvInfoModeStore.key(theme,mode)
    data class Zap(val entry:IptvEntry,val favorite:Boolean,val recent:Boolean)
    fun zap(entries:List<IptvEntry>,recentKeys:List<String>,favoriteKeys:List<String>):List<Zap>{
        fun key(entry:IptvEntry)=entry.sourceId+"|"+entry.id
        val recent=recentKeys.toSet();val favorite=favoriteKeys.toSet()
        val byKey=entries.filter{it.kind in setOf("live","radio")}.groupBy(::key).filterValues{it.size==1}.mapValues{it.value.single()}
        return (recentKeys+favoriteKeys).distinct().mapNotNull{k->byKey[k]?.let{Zap(it,k in favorite,k in recent)}}.take(240)
    }
}
internal object HayTvQuickControlStore{
    private fun prefs(ctx:Context)=ctx.getSharedPreferences("haytv_quick_control_v1",Context.MODE_PRIVATE)
    fun read(ctx:Context,theme:String,mode:String):List<String> = runCatching{
        val key=HayTvQuickControlPolicy.key(theme,mode)?:return emptyList()
        val raw=prefs(ctx).getString(key,null)?:return emptyList()
        val array=JSONArray(raw);require(array.length()<=6)
        (0 until array.length()).map(array::getString).takeIf{HayTvQuickControlPolicy.valid(it)}?:emptyList()
    }.getOrDefault(emptyList())
    @Synchronized fun save(ctx:Context,theme:String,mode:String,expected:List<String>,next:List<String>):Boolean=runCatching{
        val key=HayTvQuickControlPolicy.key(theme,mode)?:return false
        if(!canManageHayTvSources(ctx)||!HayTvQuickControlPolicy.valid(next)||read(ctx,theme,mode)!=expected)return false
        val edit=prefs(ctx).edit();if(next.isEmpty())edit.remove(key)else edit.putString(key,JSONArray(next).toString())
        edit.commit()
    }.getOrDefault(false)
}
@Composable internal fun HayTvQuickControlEditor(identity:String,saved:List<String>,onSave:(List<String>)->Boolean){
    var draft by remember(identity,saved){mutableStateOf(saved)}
    var message by remember(identity){mutableStateOf("")}
    Text("Kişisel hızlı kontrol paneli",fontWeight=FontWeight.Bold)
    Text("Tema ve içerik türü başına 6 isteğe bağlı düğme. Gerçek araç panelinde önizleyip onaylayın. Uyumlu referans alt menülerinde seçili araçlara öncelik verilir; zorunlu kumanda kontrolleri korunur.",fontSize=11.sp)
    draft.forEachIndexed{index,action->key(action){
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
            Text(HayTvQuickControlPolicy.labels[action].orEmpty(),modifier=Modifier.weight(1f),fontSize=11.sp)
            HayTvTextButton(enabled=index>0,onClick={draft=draft.toMutableList().also{val a=it.removeAt(index);it.add(index-1,a)}}){Text("↑")}
            HayTvTextButton(enabled=index<draft.lastIndex,onClick={draft=draft.toMutableList().also{val a=it.removeAt(index);it.add(index+1,a)}}){Text("↓")}
            HayTvTextButton(onClick={draft=draft-action}){Text("Kaldır")}
        }
    }}
    HayTvQuickControlPolicy.labels.filterKeys{it !in draft}.entries.chunked(2).forEach{row->
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
            row.forEach{(action,title)->HayTvTextButton(modifier=Modifier.weight(1f),enabled=draft.size<6,onClick={draft=draft+action}){Text("+ "+title,fontSize=10.sp)}}
            if(row.size==1)Spacer(Modifier.weight(1f))
        }
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
        HayTvTextButton(modifier=Modifier.weight(1f),enabled=draft!=saved,onClick={message=if(onSave(draft))"Gerçek kontrol paneli önizlemesi başladı."else "Görünüm veya yetki değişti."}){Text("Önizle")}
        HayTvTextButton(modifier=Modifier.weight(1f),onClick={draft=emptyList()}){Text("Paneli boşalt")}
    }
    if(message.isNotBlank())Text(message,fontSize=11.sp)
}
@Composable internal fun HayTvQuickControlPanel(actions:List<String>,mode:String,seekable:Boolean,hasContent:Boolean,locked:Boolean,onAction:(String)->Unit){
    if(actions.isEmpty())return
    Text("Kişisel hızlı kontroller",fontWeight=FontWeight.Bold,fontSize=12.sp)
    actions.chunked(2).forEach{row->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
        row.forEach{action->HayTvTextButton(modifier=Modifier.weight(1f),enabled=HayTvQuickControlPolicy.available(action,mode,seekable,hasContent,locked),onClick={onAction(action)}){
            Text(HayTvQuickControlPolicy.labels[action].orEmpty(),fontSize=11.sp)
        }}
        if(row.size==1)Spacer(Modifier.weight(1f))
    }}
}
@Composable internal fun HayTvQuickZapContent(items:List<HayTvQuickControlPolicy.Zap>,current:IptvEntry?,sourceNames:Map<String,String>,logo:(IptvEntry)->String,onSelect:(IptvEntry)->Unit){
    var query by remember{mutableStateOf("")}
    var filter by remember{mutableStateOf("Tümü")}
    var kind by remember{mutableStateOf("Tümü")}
    val shown=remember(items,query,filter,kind){
        val search=HayTvSearchQuery(query)
        items.filter{row->
            val radio=hayRadioKind(row.entry.kind,row.entry.group,row.entry.sourceId,url=row.entry.streamUrl)
            (kind=="Tümü"||kind=="Radyo"&&radio||kind=="TV"&&!radio)&&
                (filter=="Tümü"||filter=="Son"&&row.recent||filter=="Favori"&&row.favorite)&&
                search.matches(row.entry.name,row.entry.group,sourceNames[row.entry.sourceId].orEmpty())
        }
    }
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(4.dp)){
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
            listOf("Tümü","Son","Favori").forEach{label->HayTvTextButton(modifier=Modifier.weight(1f),onClick={filter=label}){Text((if(filter==label)"✓ "else "")+label)}}
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
            listOf("Tümü","TV","Radyo").forEach{label->HayTvTextButton(modifier=Modifier.weight(1f),onClick={kind=label}){Text((if(kind==label)"✓ "else "")+label)}}
        }
        HayalGatedTextField(value=query,onValueChange={query=it.take(100)},singleLine=true,modifier=Modifier.fillMaxWidth(),label={Text("Kanal, grup veya kaynak ara")})
        Text("${shown.size} / ${items.size} erişilebilir yayın",fontSize=11.sp)
        if(shown.isEmpty())Text("Eşleşen son izlenen veya favori yayın yok.",fontSize=11.sp)
        LazyColumn(Modifier.heightIn(max=300.dp),verticalArrangement=Arrangement.spacedBy(3.dp)){
            items(shown,key={it.entry.sourceId+"|"+it.entry.id}){row->
                val entry=row.entry
                HayTvTextButton(modifier=Modifier.fillMaxWidth(),onClick={onSelect(entry)}){
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                        val image=logo(entry);if(image.isNotBlank())AsyncImage(model=image,contentDescription=null,modifier=Modifier.size(28.dp))
                        Column(Modifier.weight(1f)){
                            Text(entry.name+(if(current?.let{it.sourceId==entry.sourceId&&it.id==entry.id}==true)" • Seçili"else ""),maxLines=1)
                            Text(listOf(sourceNames[entry.sourceId].orEmpty(),entry.group,if(row.favorite)"Favori"else "",if(row.recent)"Son kullanılan"else "").filter{it.isNotBlank()}.joinToString(" • "),fontSize=10.sp,maxLines=2)
                        }
                    }
                }
            }
        }
    }
}
