package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

internal object AccessiblePalettePrefs{
    private const val FILE="hayalos_accessible_palette_v1"
    var revision by mutableIntStateOf(0);private set
    fun read(c:Context):AccessiblePalettePolicy.Mode=
        runCatching{val raw=c.getSharedPreferences(FILE,Context.MODE_PRIVATE).getString("mode",null)
            AccessiblePalettePolicy.Mode.entries.firstOrNull{it.name==raw}?:AccessiblePalettePolicy.Mode.ORIGINAL}.getOrDefault(AccessiblePalettePolicy.Mode.ORIGINAL)
    fun save(c:Context,expected:AccessiblePalettePolicy.Mode,next:AccessiblePalettePolicy.Mode):Boolean{
        if(AdvancedPrefs.get(c).profile!=HayalProfile.MAIN||read(c)!=expected)return false
        if(!c.getSharedPreferences(FILE,Context.MODE_PRIVATE).edit().putString("mode",next.name).commit()||read(c)!=next)return false
        revision++;return true
    }
    fun apply(c:Context,theme:AppTheme):AppTheme{
        revision
        val mode=read(c)
        val p=AccessiblePalettePolicy.palette(mode,theme.light)?:return theme
        if(theme.accessiblePalette==mode)return theme
        return theme.copy(hues=Hues(theme.title,Color(p.focus),Color(p.base),Color(p.secondary)),panelFill=Color(p.panel),
            border1=Color(p.border),border2=Color(p.muted),accessiblePalette=mode)
    }
}
internal fun AppTheme.accessibleColors()=AccessiblePalettePolicy.palette(accessiblePalette,light)
@Composable
internal fun AccessiblePaletteDialog(guest:Boolean,onClose:()->Unit){
    val context=LocalContext.current
    val theme=LocalTheme.current
    HayalDialogFocusGuard("accessible_palette")
    val base=remember{AccessiblePalettePrefs.read(context)}
    var mode by remember{mutableStateOf(base)}
    var failed by remember{mutableStateOf(false)}
    val owner=!guest&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN
    AlertDialog(onDismissRequest=onClose,title={Text("Erişilebilir renk paletleri")},
        text={
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("Renkler ve odak çizgileri, kontrastı yüksek ayırt edilebilir paletlerle değiştirilir. Tema yerleşimi, içerik afişleri ve kişisel renk seçimleri korunur.")
                Text("Bunlar destekleyici renk seçenekleridir; tıbbi renk görme testi değildir.")
                AccessiblePalettePolicy.Mode.entries.forEach{option->
                    GlassButton(option.label,Icons.Rounded.CheckCircle,selected=mode==option,enabled=owner){mode=option}
                    AccessiblePalettePolicy.palette(option,theme.light)?.let{p->
                        Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                            listOf(p.base,p.focus,p.secondary,p.ink).forEach{swatch->Box(Modifier.size(24.dp).background(Color(swatch)))}
                        }
                    }
                }
                if(failed)Text("Palet kaydedilemedi; profil değişmiş olabilir.")
            }
        },confirmButton={TextButton(enabled=owner,onClick={if(!guest&&AccessiblePalettePrefs.save(context,base,mode))onClose()else failed=true}){Text("Uygula")}},
        dismissButton={TextButton(onClick=onClose){Text("Vazgeç")}})
}
