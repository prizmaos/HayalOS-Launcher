package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal object DisplaySafeAreaPolicy{
    const val MAX_PERCENT=6
    data class Calibration(val horizontal:Int=0,val vertical:Int=0){
        fun normalized()=copy(horizontal=horizontal.coerceIn(0,MAX_PERCENT),vertical=vertical.coerceIn(0,MAX_PERCENT))
    }
    fun supported(scale:ScreenScaleClass)=scale.name.startsWith("TV_")
    fun appliesTo(page:String,scale:ScreenScaleClass)=supported(scale)&&page !in setOf("haytv","safe_area","setup","ambient_gallery")
    // Uniform control-only transform preserves text/icon aspect ratio. Larger inset wins.
    fun playerControlScale(scale:ScreenScaleClass,enabled:Boolean,value:Calibration):Float{
        if(!supported(scale)||!enabled)return 1f
        val v=value.normalized()
        return 1f-2f*maxOf(v.horizontal,v.vertical)/100f
    }
}
internal object DisplaySafeAreaPrefs{
    private val revision=mutableIntStateOf(0)
    private fun prefs(ctx:Context)=ctx.getSharedPreferences("hayal_display_safe_area",Context.MODE_PRIVATE)
    private fun readActual(ctx:Context,scale:ScreenScaleClass):DisplaySafeAreaPolicy.Calibration{
        if(!DisplaySafeAreaPolicy.supported(scale))return DisplaySafeAreaPolicy.Calibration()
        val p=prefs(ctx);return DisplaySafeAreaPolicy.Calibration(p.getInt("${scale.name}.h",0),p.getInt("${scale.name}.v",0)).normalized()
    }
    fun read(ctx:Context,scale:ScreenScaleClass):DisplaySafeAreaPolicy.Calibration{revision.intValue;return readActual(ctx,scale)}
    fun playerControlsEnabled(ctx:Context,scale:ScreenScaleClass):Boolean{
        revision.intValue
        return DisplaySafeAreaPolicy.supported(scale)&&prefs(ctx).getBoolean("${scale.name}.player_controls",false)
    }
    fun setPlayerControlsEnabled(ctx:Context,scale:ScreenScaleClass,enabled:Boolean):Boolean{
        if(AdvancedPrefs.get(ctx).profile!=HayalProfile.MAIN||!DisplaySafeAreaPolicy.supported(scale))return false
        val ok=prefs(ctx).edit().putBoolean("${scale.name}.player_controls",enabled).commit()
        if(ok)revision.intValue++
        return ok
    }
    fun save(ctx:Context,scale:ScreenScaleClass,value:DisplaySafeAreaPolicy.Calibration):Boolean{
        if(AdvancedPrefs.get(ctx).profile!=HayalProfile.MAIN||!DisplaySafeAreaPolicy.supported(scale)||value!=value.normalized())return false
        val ok=prefs(ctx).edit().putInt("${scale.name}.h",value.horizontal).putInt("${scale.name}.v",value.vertical).commit()
        if(ok)revision.intValue++
        return ok&&readActual(ctx,scale)==value
    }
}

@Composable internal fun DisplaySafeAreaPage(onBack:()->Unit){
    val ctx=LocalContext.current
    val scale=LocalDisplayScale.current.scaleClass
    val original=DisplaySafeAreaPrefs.read(ctx,scale)
    var draft by remember(scale,original){mutableStateOf(original)}
    var note by remember{mutableStateOf("")}
    val owner=AdvancedPrefs.get(ctx).profile==HayalProfile.MAIN
    val supported=DisplaySafeAreaPolicy.supported(scale)
    val metrics=ctx.resources.displayMetrics
    Box(Modifier.fillMaxSize().background(Color(0xFF101A26)),contentAlignment=Alignment.Center){
        Canvas(Modifier.fillMaxSize()){
            val x=size.width*draft.horizontal/100f;val y=size.height*draft.vertical/100f
            val edgeX=maxOf(2.dp.toPx(),x);val edgeY=maxOf(2.dp.toPx(),y)
            val right=size.width-edgeX;val bottom=size.height-edgeY
            drawRect(Color(0xFFFFD679),Offset(edgeX,edgeY),Size((right-edgeX).coerceAtLeast(1f),(bottom-edgeY).coerceAtLeast(1f)),style=Stroke(2.dp.toPx()))
            val length=minOf(size.width,size.height)*.08f
            listOf(Offset(edgeX,edgeY),Offset(right,edgeY),Offset(edgeX,bottom),Offset(right,bottom)).forEachIndexed{i,corner->
                val dx=if(i%2==0)length else -length;val dy=if(i<2)length else -length
                drawLine(Color.White,corner,Offset(corner.x+dx,corner.y),5.dp.toPx())
                drawLine(Color.White,corner,Offset(corner.x,corner.y+dy),5.dp.toPx())
            }
        }
        Column(Modifier.fillMaxWidth(.78f).widthIn(max=610.dp).background(hayalSurfaceBrush(LocalTheme.current)).padding(12.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(6.dp)){
            Text("TV güvenli alan kalibrasyonu",color=homeInk(LocalTheme.current),fontWeight=FontWeight.Bold,fontSize=18.sp)
            Text("${scale.label} • ${metrics.widthPixels} × ${metrics.heightPixels} px",color=homeMuted(LocalTheme.current),fontSize=12.sp)
            Text("Dört beyaz köşe ve çizgi tamamıyla görünene kadar kenarı artır. Sadece HayalOS arayüzü etkilenir, tam ekran video ve ekran koruyucu değişmez.",color=homeInk(LocalTheme.current),fontSize=12.sp)
            if(!supported||!owner)Text(if(!supported)"Bu kalibrasyon TV ekranlarına özeldir."else "Kalibrasyonu yalnız ana profil değiştirebilir.",color=homeMuted(LocalTheme.current),fontSize=12.sp)
            else{
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp),verticalAlignment=Alignment.CenterVertically){
                    GlassButton("−",Icons.Rounded.Remove,Modifier.weight(1f),enabled=draft.horizontal>0){draft=draft.copy(horizontal=draft.horizontal-1)}
                    Text("Yatay %${draft.horizontal}",modifier=Modifier.weight(2f),color=homeInk(LocalTheme.current),fontSize=13.sp)
                    GlassButton("+",Icons.Rounded.Add,Modifier.weight(1f),enabled=draft.horizontal<DisplaySafeAreaPolicy.MAX_PERCENT){draft=draft.copy(horizontal=draft.horizontal+1)}
                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp),verticalAlignment=Alignment.CenterVertically){
                    GlassButton("−",Icons.Rounded.Remove,Modifier.weight(1f),enabled=draft.vertical>0){draft=draft.copy(vertical=draft.vertical-1)}
                    Text("Dikey %${draft.vertical}",modifier=Modifier.weight(2f),color=homeInk(LocalTheme.current),fontSize=13.sp)
                    GlassButton("+",Icons.Rounded.Add,Modifier.weight(1f),enabled=draft.vertical<DisplaySafeAreaPolicy.MAX_PERCENT){draft=draft.copy(vertical=draft.vertical+1)}
                }
                Text("Kayıtlı: yatay %${original.horizontal} • dikey %${original.vertical}. Varsayılan 0; köşe başına en çok %6.",color=homeMuted(LocalTheme.current),fontSize=11.sp)
                val playerSafe=DisplaySafeAreaPrefs.playerControlsEnabled(ctx,scale)
                GlassButton(if(playerSafe)"Player güvenli kontrolleri açık"else"Player güvenli kontrolleri kapalı",Icons.Rounded.Tv,Modifier.fillMaxWidth(),selected=playerSafe){
                    if(!DisplaySafeAreaPrefs.setPlayerControlsEnabled(ctx,scale,!playerSafe))note="Ayar kaydedilemedi."
                }
                Text("Player seçeneği ayrı kaydedilir. Kontroller kayıtlı en büyük kenar ölçüsüne göre orantılı içeri alınır; tam ekran video değişmez.",color=homeMuted(LocalTheme.current),fontSize=11.sp)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                    GlassButton("Taslağı sıfırla",Icons.Rounded.Refresh,Modifier.weight(1f)){draft=DisplaySafeAreaPolicy.Calibration()}
                    GlassButton("Onayla ve kaydet",Icons.Rounded.Check,Modifier.weight(1f)){if(DisplaySafeAreaPrefs.save(ctx,scale,draft))onBack()else note="Ayar kaydedilemedi."}
                }
            }
            if(note.isNotBlank())Text(note,color=homeInk(LocalTheme.current),fontSize=11.sp)
            GlassButton("Kaydetmeden geri dön",Icons.Rounded.Close,Modifier.fillMaxWidth()){onBack()}
        }
    }
}
