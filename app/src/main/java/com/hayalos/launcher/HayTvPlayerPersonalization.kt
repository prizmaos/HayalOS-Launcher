package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.util.Locale

/** Opt-in per-theme placement for the three actual independent overlay drawers. */
internal object HayTvPanelStudioPolicy {
    val panels=listOf("epg","tools","library")
    val widths=listOf(85,100,115,125)
    data class Placement(val left:Boolean=false,val percent:Int=100){
        fun valid()=percent in widths
    }
    fun themeKey(theme:String,panel:String):String?=if(theme.matches(Regex("[a-z0-9-]{1,64}"))&&panel in panels)
        "player_panel_v1_${theme}_$panel" else null
    fun width(defaultDp:Float,viewportDp:Float,placement:Placement):Float{
        if(!defaultDp.isFinite()||!viewportDp.isFinite()||defaultDp<=0f||viewportDp<=0f)return 1f
        if(!placement.valid()||placement.percent==100)return defaultDp.coerceAtMost(viewportDp)
        val min= minOf(defaultDp,190f,viewportDp)
        return (defaultDp*placement.percent/100f).coerceIn(min,maxOf(min,viewportDp*.92f))
    }
}
internal object HayTvPanelStudioStore {
    private fun prefs(ctx:Context)=ctx.getSharedPreferences("haytv_panel_studio_v1",Context.MODE_PRIVATE)
    fun read(ctx:Context,theme:String,panel:String):HayTvPanelStudioPolicy.Placement{
        val key=HayTvPanelStudioPolicy.themeKey(theme,panel)?:return HayTvPanelStudioPolicy.Placement()
        return runCatching{
            val raw=prefs(ctx).getString(key,null)?:return HayTvPanelStudioPolicy.Placement()
            val json=JSONObject(raw)
            HayTvPanelStudioPolicy.Placement(json.getBoolean("left"),json.getInt("percent")).takeIf{it.valid()}
        }.getOrNull()?:HayTvPanelStudioPolicy.Placement()
    }
    @Synchronized fun save(ctx:Context,theme:String,panel:String,expected:HayTvPanelStudioPolicy.Placement,next:HayTvPanelStudioPolicy.Placement):Boolean{
        val key=HayTvPanelStudioPolicy.themeKey(theme,panel)?:return false
        if(!canManageHayTvSources(ctx)||!next.valid()||read(ctx,theme,panel)!=expected)return false
        val edit=prefs(ctx).edit()
        if(next==HayTvPanelStudioPolicy.Placement())edit.remove(key)
        else edit.putString(key,JSONObject().put("left",next.left).put("percent",next.percent).toString())
        return edit.commit()
    }
}
@Composable internal fun HayTvPanelStudioEditor(context:Context,theme:String,placements:Map<String,HayTvPanelStudioPolicy.Placement>,onSave:(String,HayTvPanelStudioPolicy.Placement,HayTvPanelStudioPolicy.Placement)->Boolean){
    var message by remember(theme){mutableStateOf("")}
    Text("Yan panel stüdyosu • Bu tema",fontSize=13.sp)
    Text("Yayın akışı, araçlar ve kütüphane ayrı ayrı. Önizlemeden ve onaydan önce hiçbir ayar değişmez. EPG önizlemesi yalnız TV modunda.",fontSize=11.sp)
    HayTvPanelStudioPolicy.panels.forEach{panel->key(panel){
        val saved=placements[panel]?:HayTvPanelStudioPolicy.Placement()
        var draft by remember(theme,panel,saved){mutableStateOf(saved)}
        Text(when(panel){"epg"->"Yayın akışı";"tools"->"Player araçları";else->"Kütüphane"},fontSize=12.sp)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
            HayTvTextButton(modifier=Modifier.weight(1f),onClick={draft=draft.copy(left=!draft.left)}){Text(if(draft.left)"Sol kenar"else "Sağ kenar",fontSize=11.sp)}
            HayTvTextButton(modifier=Modifier.weight(1f),onClick={
                val i=HayTvPanelStudioPolicy.widths.indexOf(draft.percent)
                draft=draft.copy(percent=HayTvPanelStudioPolicy.widths[(i+1)%HayTvPanelStudioPolicy.widths.size])
            }){Text("Genişlik %${draft.percent}",fontSize=11.sp)}
            HayTvTextButton(modifier=Modifier.weight(1f),enabled=draft!=HayTvPanelStudioPolicy.Placement(),onClick={draft=HayTvPanelStudioPolicy.Placement()}){Text("Sıfırla",fontSize=11.sp)}
        }
        if(draft!=saved)HayTvTextButton(modifier=Modifier.fillMaxWidth(),onClick={
            message=if(onSave(panel,saved,draft))"Gerçek panel önizlemesi başladı; Kaydet ile onayla."else "Önizleme bu içerikte veya oturumda kullanılamıyor."
        }){Text("Gerçek paneli önizle",fontSize=11.sp)}
    }}
    if(message.isNotBlank())Text(message,fontSize=11.sp)
}

/** Named, independent calibration slots; no secret, media URL or global setting writes. */
internal object HayTvModePresetPolicy {
    val modes=setOf("live","movie","series","radio")
    val speeds=listOf(.5f,.75f,1f,1.25f,1.5f,2f)
    val seeks=listOf(5,10,15,30,60)
    val hides=listOf(0,5,8,10,15,30,60)
    val caps=listOf(0,10,15,25,35,50)
    data class Preset(val name:String,val aspect:Int=0,val speed:Float=1f,val seek:Int=10,val hide:Int=8,val highest:Boolean=false,val cap:Int=0){
        fun valid(mode:String)=mode in modes&&name.length in 1..24&&name==name.trim()&&name.none{it.isISOControl()}&&aspect in 0..2&&
            speed in speeds&&(mode in setOf("movie","series")||speed==1f)&&seek in seeks&&hide in hides&&cap in caps
    }
    data class State(val slots:Map<Int,Preset> = emptyMap(), val active:Int?=null){
        fun valid(mode:String)=mode in modes&&slots.size<=3&&slots.all{it.key in 0..2&&it.value.valid(mode)}&&(active==null||active in slots)
        val selected get()=active?.let(slots::get)
    }
    fun normalized(mode:String,current:Preset):Preset {
        fun nearest(v:Int,choices:List<Int>)=choices.minByOrNull{kotlin.math.abs(it-v)}?:choices.first()
        return current.copy(name=current.name.trim().take(24).ifBlank{"Ön ayar"},aspect=current.aspect.coerceIn(0,2),
            speed=if(mode in setOf("movie","series")&&current.speed in speeds)current.speed else 1f,
            seek=nearest(current.seek,seeks),hide=nearest(current.hide,hides),cap=nearest(current.cap,caps))
    }
    fun cap(globalEnabled:Boolean,globalLimit:Int,modeCap:Int):Pair<Boolean,Int>{
        val global=HayTvNightVolumePolicy.normalizeLimit(globalLimit)
        if(modeCap !in caps||modeCap==0)return globalEnabled to global
        return true to if(globalEnabled)minOf(global,modeCap)else modeCap
    }
}
internal object HayTvModePresetStore{
    private fun prefs(ctx:Context)=ctx.getSharedPreferences("haytv_mode_preset_v1",Context.MODE_PRIVATE)
    private fun decode(raw:String?,mode:String):HayTvModePresetPolicy.State{
        if(raw==null)return HayTvModePresetPolicy.State()
        require(raw.length<=4096)
        val json=JSONObject(raw);val slots=json.getJSONObject("slots")
        require(slots.length()<=3)
        val items=linkedMapOf<Int,HayTvModePresetPolicy.Preset>()
        val keys=slots.keys()
        while(keys.hasNext()){
            val key=keys.next();val index=key.toInt();require(index in 0..2&&key==index.toString())
            val item=slots.getJSONObject(key)
            items[index]=HayTvModePresetPolicy.Preset(item.getString("name"),item.getInt("aspect"),item.getDouble("speed").toFloat(),
                item.getInt("seek"),item.getInt("hide"),item.getBoolean("highest"),item.getInt("cap"))
        }
        val active=if(json.isNull("active"))null else json.getInt("active")
        return HayTvModePresetPolicy.State(items,active).also{require(it.valid(mode))}
    }
    fun read(ctx:Context,mode:String):HayTvModePresetPolicy.State=if(mode !in HayTvModePresetPolicy.modes)HayTvModePresetPolicy.State()
        else runCatching{decode(prefs(ctx).getString(mode,null),mode)}.getOrDefault(HayTvModePresetPolicy.State())
    @Synchronized fun save(ctx:Context,mode:String,expected:HayTvModePresetPolicy.State,next:HayTvModePresetPolicy.State):Boolean=runCatching{
        if(!canManageHayTvSources(ctx)||!next.valid(mode)||decode(prefs(ctx).getString(mode,null),mode)!=expected)return false
        val slots=JSONObject()
        next.slots.toSortedMap().forEach{(id,p)->slots.put(id.toString(),JSONObject().put("name",p.name).put("aspect",p.aspect)
            .put("speed",p.speed.toDouble()).put("seek",p.seek).put("hide",p.hide).put("highest",p.highest).put("cap",p.cap))}
        val edit=prefs(ctx).edit()
        if(next.slots.isEmpty())edit.remove(mode)
        else edit.putString(mode,JSONObject().put("slots",slots).put("active",next.active?:JSONObject.NULL).toString())
        edit.commit()
    }.getOrDefault(false)
}
@Composable internal fun HayTvModePresetPanel(mode:String,state:HayTvModePresetPolicy.State,current:HayTvModePresetPolicy.Preset,onSave:(HayTvModePresetPolicy.State)->Boolean){
    var slot by remember(mode){mutableIntStateOf(state.active?:0)}
    var draft by remember(mode,slot,state){mutableStateOf(state.slots[slot]?:HayTvModePresetPolicy.normalized(mode,current.copy(name="Ön ayar ${slot+1}")))}
    var confirmDelete by remember(mode,slot,state){mutableStateOf(false)}
    var message by remember(mode){mutableStateOf("")}
    fun next(values:List<Int>,cur:Int)=values[(values.indexOf(cur)+1)%values.size]
    fun save(next:HayTvModePresetPolicy.State){message=if(onSave(next))"Ön ayar tercihi kaydedildi." else "Ayar değişmiş veya erişim kapalı."}
    Text("Oynatma ön ayarları • "+when(mode){"live"->"TV";"movie"->"Film";"series"->"Dizi";else->"Radyo"},fontSize=13.sp)
    Text("3 ayrı yuva. Etkin ön ayar yalnız bu türde uygulanır; ortak ayarlar değiştirilmez. Genel gece sınırı gevşetilmez.",fontSize=11.sp)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
        (0..2).forEach{id->HayTvTextButton(modifier=Modifier.weight(1f),onClick={slot=id;confirmDelete=false}){
            Text((if(slot==id)"✓ " else "")+(state.slots[id]?.name?:"Yuva ${id+1}")+(if(state.active==id)" • Etkin" else ""),fontSize=10.sp,maxLines=2)
        }}
    }
    HayalGatedTextField(value=draft.name,onValueChange={draft=draft.copy(name=it.take(24))},singleLine=true,label={Text("Ön ayar adı")},modifier=Modifier.fillMaxWidth())
    HayTvTextButton(onClick={draft=draft.copy(aspect=(draft.aspect+1)%3)}){Text("Görüntü: "+listOf("Sığdır","Yakınlaştır","Doldur")[draft.aspect])}
    if(mode in setOf("movie","series"))HayTvTextButton(onClick={
        val choices=HayTvModePresetPolicy.speeds;draft=draft.copy(speed=choices[(choices.indexOf(draft.speed)+1)%choices.size])
    }){Text("Hız: ${draft.speed}x")}
    HayTvTextButton(onClick={draft=draft.copy(seek=next(HayTvModePresetPolicy.seeks,draft.seek))}){Text("Sarma: ${draft.seek} sn")}
    HayTvTextButton(onClick={draft=draft.copy(hide=next(HayTvModePresetPolicy.hides,draft.hide))}){Text("Kontrol gizleme: ${if(draft.hide==0)"Kapalı" else "${draft.hide} sn"}")}
    if(mode!="radio")HayTvTextButton(onClick={draft=draft.copy(highest=!draft.highest)}){Text("En yüksek kalite: ${if(draft.highest)"Tercih et" else "Otomatik"}")}
    HayTvTextButton(onClick={draft=draft.copy(cap=next(HayTvModePresetPolicy.caps,draft.cap))}){Text("Türe özel gece sınırı: ${if(draft.cap==0)"Yok" else "%${draft.cap}"}")}
    HayTvTextButton(onClick={draft=HayTvModePresetPolicy.normalized(mode,current.copy(name=draft.name))}){Text("Mevcut oynatma değerlerini al")}
    val candidate=draft.copy(name=draft.name.trim())
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
        HayTvTextButton(modifier=Modifier.weight(1f),enabled=candidate.valid(mode),onClick={save(state.copy(slots=state.slots+(slot to candidate)) )}){Text("Kaydet")}
        HayTvTextButton(modifier=Modifier.weight(1f),enabled=state.slots[slot]!=null,onClick={save(state.copy(active=slot))}){Text("Kullan")}
        HayTvTextButton(modifier=Modifier.weight(1f),enabled=state.active!=null,onClick={save(state.copy(active=null))}){Text("Ortak ayara dön")}
    }
    if(state.slots[slot]!=null){
        HayTvTextButton(onClick={if(!confirmDelete)confirmDelete=true else{
            save(state.copy(slots=state.slots-slot,active=state.active?.takeUnless{it==slot}));confirmDelete=false
        }}){Text(if(confirmDelete)"Bu ön ayarı silmeyi onayla" else "Ön ayarı sil")}
    }
    if(message.isNotBlank())Text(message,fontSize=11.sp)
}


/** Source-and-theme specific appearance only; stream identity and fixed rail bounds are untouched. */
internal object HayTvSourceCardStylePolicy{
    val logos=listOf(70,85,100)
    val fonts=listOf(90,100,110)
    val corners=listOf("theme","square","round")
    data class Style(val logo:Int=100,val font:Int=100,val group:Boolean=true,val corner:String="theme"){
        fun valid()=logo in logos&&font in fonts&&corner in corners
        val logoScale get()=logo/100f
        val fontScale get()=font/100f
        fun radius(original:Int)=when(corner){"square"->3;"round"->12;else->original}
    }
    fun key(source:IptvSource,theme:String):String?=if(source.id.isNotBlank()&&theme.matches(Regex("[a-z0-9-]{1,64}")))
        HayTvEpisodePersonalizationPolicy.hash(source.id,source.type,source.address,source.username,theme)else null
}
internal object HayTvSourceCardStyleStore{
    private fun prefs(ctx:Context)=ctx.getSharedPreferences("haytv_source_card_style_v1",Context.MODE_PRIVATE)
    fun read(ctx:Context,source:IptvSource,theme:String):HayTvSourceCardStylePolicy.Style=runCatching{
        val key=HayTvSourceCardStylePolicy.key(source,theme)?:return HayTvSourceCardStylePolicy.Style()
        val raw=prefs(ctx).getString(key,null)?:return HayTvSourceCardStylePolicy.Style()
        val json=JSONObject(raw)
        HayTvSourceCardStylePolicy.Style(json.getInt("logo"),json.getInt("font"),json.getBoolean("group"),json.getString("corner"))
            .takeIf{it.valid()}?:HayTvSourceCardStylePolicy.Style()
    }.getOrDefault(HayTvSourceCardStylePolicy.Style())
    @Synchronized fun save(ctx:Context,source:IptvSource,theme:String,expected:HayTvSourceCardStylePolicy.Style,next:HayTvSourceCardStylePolicy.Style):Boolean=runCatching{
        val key=HayTvSourceCardStylePolicy.key(source,theme)?:return false
        if(!canManageHayTvSources(ctx)||!next.valid()||read(ctx,source,theme)!=expected)return false
        val editor=prefs(ctx).edit()
        if(next==HayTvSourceCardStylePolicy.Style())editor.remove(key)
        else editor.putString(key,JSONObject().put("logo",next.logo).put("font",next.font).put("group",next.group).put("corner",next.corner).toString())
        editor.commit()
    }.getOrDefault(false)
}
@Composable internal fun HayTvSourceCardStylePanel(source:IptvSource,theme:String,style:HayTvSourceCardStylePolicy.Style,onSave:(HayTvSourceCardStylePolicy.Style)->Boolean){
    var message by remember(source,theme){mutableStateOf("")}
    fun apply(next:HayTvSourceCardStylePolicy.Style){message=if(onSave(next))"Kaynağın kart görünümü güncellendi." else "Kaynak, tema veya yetki değişti."}
    fun next(choices:List<Int>,value:Int)=choices[(choices.indexOf(value)+1)%choices.size]
    Text("Kaynağa özel kart seti • "+source.name.take(80),fontSize=13.sp,maxLines=2)
    Text("Bu temada logolar, yazı, grup etiketi ve köşe görünümü. Referans liste ölçüleri değişmez.",fontSize=11.sp)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
        HayTvTextButton(modifier=Modifier.weight(1f),onClick={apply(style.copy(logo=next(HayTvSourceCardStylePolicy.logos,style.logo)))}){Text("Logo %${style.logo}",fontSize=11.sp)}
        HayTvTextButton(modifier=Modifier.weight(1f),onClick={apply(style.copy(font=next(HayTvSourceCardStylePolicy.fonts,style.font)))}){Text("Yazı %${style.font}",fontSize=11.sp)}
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
        HayTvTextButton(modifier=Modifier.weight(1f),onClick={apply(style.copy(group=!style.group))}){Text(if(style.group)"Grup: Görünür" else "Grup: Gizli",fontSize=11.sp)}
        HayTvTextButton(modifier=Modifier.weight(1f),onClick={
            val choices=HayTvSourceCardStylePolicy.corners
            apply(style.copy(corner=choices[(choices.indexOf(style.corner)+1)%choices.size]))
        }){Text("Köşe: "+when(style.corner){"square"->"Düz";"round"->"Yuvarlak";else->"Tema"},fontSize=11.sp)}
    }
    HayTvTextButton(enabled=style!=HayTvSourceCardStylePolicy.Style(),onClick={apply(HayTvSourceCardStylePolicy.Style())}){Text("Kaynak kartlarını varsayılana döndür")}
    if(message.isNotBlank())Text(message,fontSize=11.sp)
}

internal object HayTvInfoModeStore {
    private fun prefs(ctx:Context)=ctx.getSharedPreferences("haytv_info_mode_layout_v1",Context.MODE_PRIVATE)
    fun key(theme:String,mode:String):String?=if(theme.matches(Regex("[a-z0-9-]{1,64}"))&&mode in HayTvModePresetPolicy.modes)
        "${theme}_$mode" else null
    fun read(ctx:Context,theme:String,mode:String):HayPlayerLayoutPreviewPolicy.Layout?=runCatching{
        val key=key(theme,mode)?:return null
        val raw=prefs(ctx).getString(key,null)?:return null
        val json=JSONObject(raw);val position=json.getString("position");val scale=json.getDouble("scale").toFloat()
        HayPlayerLayoutPreviewPolicy.normalize(position,scale).takeIf{it.position==position&&it.scale==scale}
    }.getOrNull()
    @Synchronized fun save(ctx:Context,theme:String,mode:String,expected:HayPlayerLayoutPreviewPolicy.Layout?,next:HayPlayerLayoutPreviewPolicy.Layout?):Boolean=runCatching{
        val key=key(theme,mode)?:return false
        if(!canManageHayTvSources(ctx)||read(ctx,theme,mode)!=expected||
            (next!=null&&HayPlayerLayoutPreviewPolicy.normalize(next.position,next.scale)!=next))return false
        val edit=prefs(ctx).edit()
        if(next==null)edit.remove(key)else edit.putString(key,JSONObject().put("position",next.position).put("scale",next.scale.toDouble()).toString())
        edit.commit()
    }.getOrDefault(false)
}
