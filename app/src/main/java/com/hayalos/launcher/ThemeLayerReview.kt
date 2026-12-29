package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Lists only existing, explicit numeric component overrides; does not invent renderer layers. */
internal object ThemeLayerReviewPolicy {
    data class Field(val key:String,val property:String,val value:Int)
    data class Layer(val component:String,val group:String,val fields:List<Field>)
    private val labels=mapOf(
        "top" to "Üst menü", "dock" to "Alt menü", "html" to "HTML referans kartları",
        "widget" to "Widget'lar","widgets" to "Widget'lar","row" to "Raflar","shelf" to "Raflar",
        "card" to "Kartlar","haytv" to "HayPlayer","hayplayer" to "HayPlayer","player" to "HayPlayer",
        "haycast" to "HayCast","haybook" to "HayBook","apps" to "Uygulamalar","settings" to "Ayarlar"
    )
    fun group(component:String):String=labels[component.substringBefore('.').substringBefore(':').lowercase()]?:"Diğer bileşenler"
    fun layers(values:Map<String,Int>):List<Layer> {
        if(values.size>ThemeAppearancePresetPolicy.MAX_VALUES)return emptyList()
        return values.entries.filter{ThemeAppearancePresetPolicy.validValue(it.key,it.value)}
            .groupBy{it.key.substringBeforeLast('.')}.map{(component,rows)->
                Layer(component,group(component),rows.sortedBy{it.key}.map{Field(it.key,it.key.substringAfterLast('.'),it.value)})
            }.sortedWith(compareBy<Layer>{it.group}.thenBy{it.component})
    }
    fun clearFields(theme:String,component:String,before:Map<String,Any?>,fields:List<Field>):Map<String,Any?>?{
        if(fields.isEmpty()||fields.any{it.key.substringBeforeLast('.')!=component||
            !ThemeAppearancePresetPolicy.validValue(it.key,it.value)})return null
        val prefix="${theme}::"
        val remove=fields.flatMap{listOf(prefix+it.key,prefix+it.key+"_explicit")}.toSet()
        if(fields.any{before[prefix+it.key]!=it.value})return null
        return before.filterKeys{it !in remove}
    }
    fun display(field:Field):String=if(field.property in setOf("background","foreground","border","shadowColor","glowColor"))
        "#"+field.value.toUInt().toString(16).uppercase().padStart(8,'0') else field.value.toString()
}
internal object ThemeLayerReviewStore {
    data class Reset(val theme:String,val component:String,val before:Map<String,Any?>,val after:Map<String,Any?>)
    private fun authorized(context:Context,theme:String,allowed:()->Boolean)=
        allowed()&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN&&Themes.any{it.id==theme}
    fun review(context:Context,theme:String,layer:ThemeLayerReviewPolicy.Layer,allowed:()->Boolean):Reset?=
        synchronized(ThemeElementAppearancePrefs){
            if(!authorized(context,theme,allowed))return@synchronized null
            val actual=ThemeElementAppearancePrefs.presetValues(context,theme)?:return@synchronized null
            if(ThemeLayerReviewPolicy.layers(actual).singleOrNull{it.component==layer.component}!=layer)return@synchronized null
            val before=ThemeElementAppearancePrefs.snapshot(context,theme,layer.component)
            val after=ThemeLayerReviewPolicy.clearFields(theme,layer.component,before,layer.fields)?:return@synchronized null
            Reset(theme,layer.component,before,after)
        }
    fun apply(context:Context,expected:Reset,undo:Boolean,allowed:()->Boolean):Boolean=
        synchronized(ThemeElementAppearancePrefs){
            if(!authorized(context,expected.theme,allowed))return@synchronized false
            val old=if(undo)expected.after else expected.before
            val new=if(undo)expected.before else expected.after
            if(ThemeElementAppearancePrefs.snapshot(context,expected.theme,expected.component)!=old)return@synchronized false
            if(!authorized(context,expected.theme,allowed))return@synchronized false
            ThemeElementAppearancePrefs.restoreSnapshot(context,expected.theme,expected.component,new)
            ThemeElementAppearancePrefs.snapshot(context,expected.theme,expected.component)==new
        }
}

@Composable internal fun ThemeLayerReviewDialog(themeId:String,ownerAllowed:()->Boolean,onChanged:()->Unit,onDismiss:()->Unit){
    val context=LocalContext.current
    if(AdvancedPrefs.get(context).profile!=HayalProfile.MAIN||!ownerAllowed()){
        LaunchedEffect(Unit){onDismiss()};return
    }
    val latestAllowed by rememberUpdatedState(ownerAllowed)
    var revision by remember(themeId){mutableIntStateOf(0)}
    var group by remember(themeId){mutableStateOf<String?>(null)}
    var layer by remember(themeId){mutableStateOf<ThemeLayerReviewPolicy.Layer?>(null)}
    var pending by remember(themeId){mutableStateOf<ThemeLayerReviewStore.Reset?>(null)}
    var last by remember(themeId){mutableStateOf<ThemeLayerReviewStore.Reset?>(null)}
    var message by remember(themeId){mutableStateOf("")}
    var page by remember(themeId,group){mutableIntStateOf(0)}
    val values=remember(themeId,revision){ThemeElementAppearancePrefs.presetValues(context,themeId)}
    val layers=remember(values){ThemeLayerReviewPolicy.layers(values.orEmpty())}
    val filtered=layers.filter{group==null||it.group==group}
    val currentPage=page.coerceIn(0,((filtered.size-1).coerceAtLeast(0))/8)
    HayalDialogFocusGuard("theme_layer_review")
    AlertDialog(onDismissRequest=onDismiss,title={Text("Seçili temanın görünüm katmanları")},text={
        Column(Modifier.heightIn(max=410.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Text("Yalnız kayıtlı açık değişiklikler listelenir. Yerleşim, medya, diğer temalar ve değişmeyen bileşenler korunur.")
            if(values==null)Text("Kayıtlar okunamadı veya sınırı aştı; değişiklik yapılmayacak.")
            else Text("${layers.size} bileşen • ${values.size} görünüm ayarı")
            val groups=listOf<String?>(null)+layers.map{it.group}.distinct()
            Button(onClick={group=groups[(groups.indexOf(group)+1)%groups.size];layer=null}){Text(group?:"Tüm katmanlar")}
            if(last!=null)OutlinedButton(onClick={
                val reset=last?:return@OutlinedButton
                val ok=ThemeLayerReviewStore.apply(context,reset,true,latestAllowed)
                message=if(ok)"Son katman değişikliği geri alındı." else "Katman değişti; eski kayıt uygulanmadı."
                last=null;revision++;layer=null;if(ok)onChanged()
            }){Text("Son katman sıfırlamasını geri al")}
            if(filtered.isEmpty())Text("Bu grupta kayıtlı özelleştirme yok.")
            filtered.drop(currentPage*8).take(8).forEach{item->
                OutlinedButton(onClick={layer=if(layer==item)null else item},modifier=Modifier.fillMaxWidth()){
                    Text("${item.component} • ${item.fields.size} ayar")
                }
                if(layer==item){
                    item.fields.forEach{field->Text("${field.property}: ${ThemeLayerReviewPolicy.display(field)}",style=MaterialTheme.typography.bodySmall)}
                    OutlinedButton(onClick={
                        pending=ThemeLayerReviewStore.review(context,themeId,item,latestAllowed)
                        if(pending==null){message="Katman değişti; liste yenilendi.";revision++;layer=null}
                    }){Text("Bu katmanı tema varsayılanına döndür")}
                }
            }
            if(filtered.size>8)Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                TextButton(enabled=currentPage>0,onClick={page=currentPage-1;layer=null}){Text("Önceki")}
                Text("${currentPage+1}/${(filtered.size+7)/8}")
                TextButton(enabled=(currentPage+1)*8<filtered.size,onClick={page=currentPage+1;layer=null}){Text("Sonraki")}
            }
            if(message.isNotBlank())Text(message)
        }
    },confirmButton={TextButton(onClick=onDismiss){Text("Kapat")}})
    pending?.let{reset->
        AlertDialog(onDismissRequest={pending=null},title={Text("Yalnız bu katman sıfırlansın mı?")},
            text={Text("${reset.component}: kayıtlı görünüm ayarları kaldırılacak. Bu oturumda geri alabilirsiniz.")},
            confirmButton={TextButton(onClick={
                val ok=ThemeLayerReviewStore.apply(context,reset,false,latestAllowed)
                message=if(ok)"Katman varsayılana döndü." else "Katman değişti; hiçbir eski kayıt uygulanmadı."
                if(ok){last=reset;onChanged()};pending=null;layer=null;revision++
            }){Text("Sıfırla")}},dismissButton={TextButton(onClick={pending=null}){Text("Vazgeç")}})
    }
}
