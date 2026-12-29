package com.hayalos.launcher

import android.content.Context
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

internal object SmartBackdropPrefs{
    private const val FILE="hayalos_smart_backdrop_v1"
    var revision by mutableIntStateOf(0);private set
    fun read(c:Context,id:String):SmartBackdropPolicy.Settings? {
        if(Themes.none{it.id==id})return null
        return runCatching{
            val raw=c.getSharedPreferences(FILE,Context.MODE_PRIVATE).getString(id,null)
            if(raw==null)SmartBackdropPolicy.Settings()else SmartBackdropPolicy.settings(raw)
        }.getOrNull()
    }
    @Synchronized fun save(c:Context,id:String,expected:SmartBackdropPolicy.Settings,next:SmartBackdropPolicy.Settings):Boolean{
        if(AdvancedPrefs.get(c).profile!=HayalProfile.MAIN||ThemeAppearanceScope.currentId()!=id||
            !next.valid()||read(c,id)!=expected)return false
        if(!c.getSharedPreferences(FILE,Context.MODE_PRIVATE).edit().putString(id,"${next.mode.name}|${next.strength}").commit()||read(c,id)!=next)return false
        revision++;return true
    }
}
@Composable
internal fun rememberSmartBackdrop(theme:String):SmartBackdropPolicy.Settings{
    val context=LocalContext.current
    return remember(theme,SmartBackdropPrefs.revision){SmartBackdropPrefs.read(context,theme)?:SmartBackdropPolicy.Settings()}
}
@Composable
internal fun SmartBackdropStaticArtLayer(effect:SmartBackdropPolicy.Effect,content:@Composable ()->Unit){
    if(effect.blurDp==0){content();return}
    // Only already-rendered static artwork; no CPU bitmap copies, no media surfaces or foreground UI.
    Box(Modifier.fillMaxSize().blur(effect.blurDp.dp,BlurredEdgeTreatment.Rectangle)){content()}
}
@Composable
internal fun SmartBackdropDim(effect:SmartBackdropPolicy.Effect){
    if(effect.dim>0f)Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha=effect.dim)))
}
@Composable
internal fun SmartBackdropDialog(theme:String,guest:Boolean,onClose:()->Unit){
    val context=LocalContext.current
    HayalDialogFocusGuard("smart_backdrop_settings")
    val base=remember(theme){SmartBackdropPrefs.read(context,theme)}
    var draft by remember(base){mutableStateOf(base)}
    var error by remember{mutableStateOf(false)}
    val allowed=!guest&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN&&ThemeAppearanceScope.currentId()==theme
    AlertDialog(onDismissRequest=onClose,title={Text("Akıllı arka plan")},
        text={
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("Yalnız ana ekranın arka planı etkilenir; yazılar, kartlar ve menüler keskin kalır. Akıllı mod gerçek kumanda odağına ve açılan menüye göre değişir.")
                Text(if(Build.VERSION.SDK_INT>=31)"Bu Android sürümü bulanıklaştırmayı destekler. Düşük bellek veya az hareket modunda karartma kullanılır; video katmanı bulanıklaştırılmaz." else "Bu Android sürümünde donanımsal bulanıklaştırma yok. Okunaklı karartma kullanılır.")
                if(allowed&&draft!=null){
                    SmartBackdropPolicy.Mode.entries.forEach{mode->GlassButton(mode.label,Icons.Rounded.CheckCircle,selected=draft?.mode==mode){draft=draft?.copy(mode=mode)}}
                    Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
                        listOf(4,8,12,16).forEach{strength->GlassButton("$strength dp",Icons.Rounded.CheckCircle,selected=draft?.strength==strength){draft=draft?.copy(strength=strength)}}
                    }
                }
                if(error)Text("Ayar kaydedilemedi; tema veya profil değişmiş olabilir.")
            }
        },confirmButton={TextButton(enabled=allowed&&draft!=null&&base!=null,onClick={
            val next=draft
            if(base!=null&&next!=null&&SmartBackdropPrefs.save(context,theme,base,next))onClose()else error=true
        }){Text("Uygula")}},dismissButton={TextButton(onClick=onClose){Text("Vazgeç")}})
}
