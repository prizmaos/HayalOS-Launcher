package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

internal object HomeLayoutMapPrefs{
    private const val FILE="hayalos_home_layout_map"
    var revision by mutableIntStateOf(0);private set
    fun enabled(c:Context,theme:String)=AdvancedPrefs.get(c).profile==HayalProfile.MAIN&&runCatching{c.getSharedPreferences(FILE,Context.MODE_PRIVATE).getBoolean(theme,false)}.getOrDefault(false)
    fun set(c:Context,theme:String,enabled:Boolean):Boolean{
        if(AdvancedPrefs.get(c).profile!=HayalProfile.MAIN||ThemeAppearanceScope.currentId()!=theme)return false
        if(!c.getSharedPreferences(FILE,Context.MODE_PRIVATE).edit().putBoolean(theme,enabled).commit())return false
        revision++;return true
    }
}
internal class HomeLayoutMapRegistry{
    private var viewport:HomeLayoutMapPolicy.Bounds?=null
    private val rows=linkedMapOf<String,Pair<Any,HomeLayoutMapPolicy.Bounds>>()
    private fun Rect.copyBounds()=HomeLayoutMapPolicy.Bounds(left,top,right,bottom)
    fun viewport(rect:Rect){viewport=rect.copyBounds().takeIf{it.valid()}}
    fun record(id:String,token:Any,rect:Rect){
        if(id !in HomeLayoutMapPolicy.labels)return
        val b=rect.copyBounds()
        if(b.valid())rows[id]=token to b else remove(id,token)
    }
    fun remove(id:String,token:Any){if(rows[id]?.first===token)rows.remove(id)}
    fun snapshot()=HomeLayoutMapPolicy.Snapshot(viewport,rows.mapValues{it.value.second})
}
internal val LocalHomeLayoutMap=staticCompositionLocalOf<HomeLayoutMapRegistry?>{null}
@Composable
internal fun Modifier.homeLayoutProbe(id:String):Modifier{
    val registry=LocalHomeLayoutMap.current?:return this
    val token=remember(registry,id){Any()}
    DisposableEffect(registry,id,token){onDispose{registry.remove(id,token)}}
    return onGloballyPositioned{coords->registry.record(id,token,coords.boundsInRoot())}
}
@Composable
internal fun HomeLayoutMapDialog(theme:AppTheme,guest:Boolean,onClose:()->Unit){
    val context=LocalContext.current
    val registry=LocalHomeLayoutMap.current
    val owner=!guest&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN
    val enabled=remember(theme.id,HomeLayoutMapPrefs.revision){HomeLayoutMapPrefs.enabled(context,theme.id)}
    HayalDialogFocusGuard("home_layout_measured_map")
    val snapshot by produceState(HomeLayoutMapPolicy.Snapshot(null,emptyMap()),registry,enabled){
        if(registry!=null&&enabled)while(true){value=registry.snapshot();delay(500)}
        else value=HomeLayoutMapPolicy.Snapshot(null,emptyMap())
    }
    val viewport=snapshot.viewport
    val regions=viewport?.let{v->snapshot.regions.mapNotNull{(id,b)->HomeLayoutMapPolicy.visible(v,b)?.let{id to it}}}.orEmpty()
    AlertDialog(onDismissRequest=onClose,title={Text("Gerçek yerleşim haritası")},
        text={
            Column(Modifier.heightIn(max=380.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(7.dp)){
                Text("Yalnız ekranda ölçülen görünür alanlar. Kaydırılmış veya gizli bölgeler ölçülmemiş sayılır; kesişimler görsel inceleme adayıdır, kesin hata veya FPS raporu değildir.")
                GlassButton(if(enabled)"Ölçüm açık"else"Ölçümü etkinleştir",Icons.Rounded.CheckCircle,selected=enabled,enabled=owner){
                    if(owner)HomeLayoutMapPrefs.set(context,theme.id,!enabled)
                }
                if(viewport!=null&&viewport.valid()&&regions.isNotEmpty()){
                    Canvas(Modifier.fillMaxWidth().height(138.dp)){
                        regions.forEachIndexed{index,(_,rect)->
                            val l=(rect.left-viewport.left)/viewport.width*size.width
                            val t=(rect.top-viewport.top)/viewport.height*size.height
                            val w=rect.width/viewport.width*size.width
                            val h=rect.height/viewport.height*size.height
                            val color=homePalette(theme)[index%homePalette(theme).size]
                            drawRect(color.copy(alpha=.45f),Offset(l,t),Size(w,h))
                            drawRect(homeFocus(theme),Offset(l,t),Size(w,h),style=Stroke(1.dp.toPx()))
                        }
                    }
                    Text("Tuval ${viewport.width.toInt()} × ${viewport.height.toInt()} ölçülen px • ${regions.size} görünür alan")
                    regions.forEach{(id,b)->Text("${HomeLayoutMapPolicy.labels[id]}: ${(b.left-viewport.left).toInt()}, ${(b.top-viewport.top).toInt()} • ${b.width.toInt()} × ${b.height.toInt()} px")}
                    val overlaps=HomeLayoutMapPolicy.overlaps(snapshot)
                    if(overlaps.isEmpty())Text("Ölçülen bölgelerde belirgin kesişim bulunmadı.")
                    else overlaps.forEach{(a,b)->Text("Kesişim adayı: ${HomeLayoutMapPolicy.labels[a]} / ${HomeLayoutMapPolicy.labels[b]}")}
                }else Text("Henüz ölçülen görünür alan yok. Ölçümü açık bırakıp ana ekrana dönün.")
            }
        },confirmButton={TextButton(onClick=onClose){Text("Kapat")}})
}
