package com.hayalos.launcher

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** Actual wallpaper and both editor preview ratios use identical pixel geometry. */
@Composable
internal fun FramedWallpaper(image:ImageBitmap,frame:WallpaperFrame,modifier:Modifier=Modifier,alpha:Float=1f){
    Canvas(modifier.clipToBounds().semantics { contentDescription="Duvar kâğıdı" }){
        val rect=WallpaperFramePolicy.geometry(image.width,image.height,size.width.roundToInt(),size.height.roundToInt(),frame)
        if(rect!=null)clipRect {
            drawImage(image,srcOffset=IntOffset.Zero,srcSize=IntSize(image.width,image.height),
                dstOffset=IntOffset(rect.left,rect.top),dstSize=IntSize(rect.width,rect.height),
                alpha=alpha.coerceIn(0f,1f),filterQuality=FilterQuality.Medium)
        }
    }
}
@Composable
internal fun WallpaperFrameDialog(image:ImageBitmap,expectedUri:String,onDismiss:()->Unit){
    val context=LocalContext.current
    if(AdvancedPrefs.get(context).profile!=HayalProfile.MAIN){LaunchedEffect(Unit){onDismiss()};return}
    val initial=remember(expectedUri){WallpaperFramePrefs.load(context)}
    var draft by remember(expectedUri){mutableStateOf(initial?:WallpaperFrame())}
    var wide by remember{mutableStateOf(true)}
    var status by remember{mutableStateOf("")}
    HayTvAlertDialog(dialogId="wallpaper_framing",onDismissRequest=onDismiss,title={Text("Duvar kâğıdı kompozisyonu")},
        text={
            Column(Modifier.fillMaxWidth().heightIn(max=420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement=Arrangement.spacedBy(5.dp)){
                if(initial==null)Text("Mevcut ayar okunamadı; üzerine yazılmayacak.")
                else{
                    Row(Modifier.fillMaxWidth()){
                        HayTvTextButton(onClick={wide=true},modifier=Modifier.weight(1f)){Text((if(wide)"✓ " else "")+"16:9")}
                        HayTvTextButton(onClick={wide=false},modifier=Modifier.weight(1f)){Text((if(!wide)"✓ " else "")+"4:3")}
                    }
                    FramedWallpaper(image,draft,Modifier.fillMaxWidth().aspectRatio(if(wide)16f/9 else 4f/3).background(Color(0xFF111827)))
                    Text("Görseli sığdır, yakınlaştır ve odak noktasını seç.",fontSize=11.sp)
                    Row(Modifier.fillMaxWidth()){
                        HayTvTextButton(onClick={draft=draft.copy(fit=false)},modifier=Modifier.weight(1f)){Text((if(!draft.fit)"✓ " else "")+"Doldur")}
                        HayTvTextButton(onClick={draft=draft.copy(fit=true)},modifier=Modifier.weight(1f)){Text((if(draft.fit)"✓ " else "")+"Sığdır")}
                    }
                    Row(Modifier.fillMaxWidth()){
                        HayTvTextButton(enabled=draft.zoom>100,onClick={
                            val z=WallpaperFramePolicy.zooms;draft=draft.copy(zoom=z[(z.indexOf(draft.zoom)-1).coerceAtLeast(0)])
                        },modifier=Modifier.weight(1f)){Text("−")}
                        Text("Yakınlaştır: %${draft.zoom}",fontSize=12.sp)
                        HayTvTextButton(enabled=draft.zoom<175,onClick={
                            val z=WallpaperFramePolicy.zooms;draft=draft.copy(zoom=z[(z.indexOf(draft.zoom)+1).coerceAtMost(z.lastIndex)])
                        },modifier=Modifier.weight(1f)){Text("+")}
                    }
                    Text("Yatay odak")
                    Row(Modifier.fillMaxWidth()){
                        listOf(-1 to "Sol",0 to "Orta",1 to "Sağ").forEach{(v,t)->
                            HayTvTextButton(onClick={draft=draft.copy(x=v)},modifier=Modifier.weight(1f)){Text((if(draft.x==v)"✓ " else "")+t)}
                        }
                    }
                    Text("Dikey odak")
                    Row(Modifier.fillMaxWidth()){
                        listOf(-1 to "Üst",0 to "Orta",1 to "Alt").forEach{(v,t)->
                            HayTvTextButton(onClick={draft=draft.copy(y=v)},modifier=Modifier.weight(1f)){Text((if(draft.y==v)"✓ " else "")+t)}
                        }
                    }
                    HayTvTextButton(onClick={draft=WallpaperFrame()}){Text("Varsayılan kompozisyon")}
                    Text("Önizleme tam yoğunlukta gösterilir. Ana ekranda mevcut yoğunluk korunur.",fontSize=11.sp)
                }
                if(status.isNotBlank())Text(status,fontSize=11.sp)
            }
        },confirmButton={HayTvTextButton(enabled=initial!=null&&draft.valid(),onClick={
            if(initial!=null&&WallpaperFramePrefs.save(context,expectedUri,initial,draft)){
                Toast.makeText(context,"Kompozisyon kaydedildi.",Toast.LENGTH_SHORT).show();onDismiss()
            }else status="Arka plan, profil ya da ayarlar değişti; mevcut kompozisyon korundu."
        }){Text("Kaydet")}},dismissButton={HayTvTextButton(onClick=onDismiss){Text("Vazgeç")}})
}
