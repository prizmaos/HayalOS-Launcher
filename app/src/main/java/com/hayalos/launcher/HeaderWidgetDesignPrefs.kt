package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal object HeaderWidgetDesignPrefs{
    private const val FILE="hayalos_header_widget_design"
    var revision by mutableIntStateOf(0);private set
    fun read(c:Context,id:String):HeaderWidgetDesignPolicy.Design?=runCatching{
        val raw=c.getSharedPreferences(FILE,Context.MODE_PRIVATE).getString(id,null)
        if(raw==null)HeaderWidgetDesignPolicy.Design()else HeaderWidgetDesignPolicy.decode(raw)
    }.getOrNull()
    @Synchronized fun save(c:Context,id:String,expected:HeaderWidgetDesignPolicy.Design,next:HeaderWidgetDesignPolicy.Design):Boolean{
        val raw=HeaderWidgetDesignPolicy.encode(next)?:return false
        if(AdvancedPrefs.get(c).profile!=HayalProfile.MAIN||ThemeAppearanceScope.currentId()!=id||!UnifiedHomeSections(c,id).canEditLayout()||read(c,id)!=expected)return false
        if(!c.getSharedPreferences(FILE,Context.MODE_PRIVATE).edit().putString(id,raw).commit()||read(c,id)!=next)return false
        revision++;return true
    }
    fun reset(c:Context,id:String){read(c,id)?.let{save(c,id,it,HeaderWidgetDesignPolicy.Design())}}
}

@Composable
internal fun rememberHeaderWidgetDesign(theme:String):HeaderWidgetDesignPolicy.Design{
    val context=LocalContext.current
    return remember(theme,HeaderWidgetDesignPrefs.revision){HeaderWidgetDesignPrefs.read(context,theme)?:HeaderWidgetDesignPolicy.Design()}
}
internal data class HeaderWidgetLook(val appearance:ThemeElementAppearance,val shape:Shape,val widthScale:Float,val heightScale:Float,val foreground:Color?,val border:Color?,val background:Color?,val stroke:Dp,val font:androidx.compose.ui.text.font.FontFamily?,val textScale:Float,val glyphScale:Float,val glyph:String){
    fun brush(theme:AppTheme,focused:Boolean):Brush=background?.let{themeElementBackgroundBrush(appearance,it,theme.hues.a)}?:hayalSurfaceBrush(theme,focused)
    fun ink(theme:AppTheme)=foreground?:homeInk(theme)
    fun muted(theme:AppTheme)=foreground?.copy(alpha=.84f)?:homeMuted(theme)
    fun outline(theme:AppTheme,focused:Boolean)=if(focused)homeFocus(theme)else border?:hayalOutline(theme)
}
@Composable
internal fun headerWidgetLook(theme:AppTheme,id:String):HeaderWidgetLook{
    val context=LocalContext.current
    val element="top.$id"
    val appearance=ThemeElementAppearancePrefs.get(context,theme.id,element)
    val icon=TopIconAppearancePrefs.get(context,id)
    fun changed(field:String)=ThemeElementAppearancePrefs.isPropertyCustomized(context,theme.id,element,field)
    val shape=if(changed("radius"))RoundedCornerShape(listOf(0,4,8,14,20,32)[appearance.radius.coerceIn(0,5)].dp)else if(icon.shape!=2)TopIconAppearancePrefs.shape(context,id)else RoundedCornerShape(8.dp)
    return HeaderWidgetLook(appearance,shape,
        if(changed("width"))(.85f+appearance.width.coerceIn(0,4)*.075f)else 1f,
        if(changed("height"))(.9f+appearance.height.coerceIn(0,4)*.05f)else 1f,
        if(changed("foreground"))Color(appearance.foreground)else if(icon.color!=0)TopIconAppearancePrefs.tint(context,id,homeInk(theme))else null,
        if(changed("border"))Color(appearance.border)else if(icon.outline)TopIconAppearancePrefs.outlineColor(context,id,homeFocus(theme))else null,
        if(changed("background"))Color(appearance.background)else if(changed("backgroundPack"))theme.panelFill else if(icon.ring||icon.iconBackground)TopIconAppearancePrefs.background(context,id,theme.hues.a)else null,
        if(changed("borderWidth"))(appearance.borderWidth.coerceIn(0,4)*.5f).dp else if(icon.outline)icon.outlineWidth.dp else .7.dp,
        if(changed("font"))themeElementFontFamily(appearance)else null,
        if(changed("textSize"))(.8f+appearance.textSize.coerceIn(0,4)*.10f)else 1f,
        TopIconAppearancePrefs.scale(context,id).coerceIn(.70f,1.30f),icon.customGlyph.take(8))
}
@Composable
internal fun HeaderWidgetDesignEditor(theme:AppTheme,guest:Boolean,onClock:()->Unit){
    val context=LocalContext.current
    val owner=!guest&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN&&UnifiedHomeSections(context,theme.id).canEditLayout()
    val current=remember(theme.id,HeaderWidgetDesignPrefs.revision){HeaderWidgetDesignPrefs.read(context,theme.id)}
    var status by remember(theme.id){mutableStateOf("")}
    Text("Üst menü • ayrı widget tasarımları",color=homeInk(theme))
    if(owner&&current!=null){
        fun apply(next:HeaderWidgetDesignPolicy.Design){status=if(HeaderWidgetDesignPrefs.save(context,theme.id,current,next))"Widget görünümü kaydedildi."else"Kayıt değişti."}
        Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
            HeaderWidgetDesignPolicy.WeatherMode.entries.forEach{mode->GlassButton(mode.label,Icons.Rounded.CheckCircle,selected=current.weather==mode){apply(current.copy(weather=mode))}}
        }
        if(current.weather==HeaderWidgetDesignPolicy.WeatherMode.FORECAST)Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
            listOf(3,5).forEach{days->GlassButton("$days gün",Icons.Rounded.CheckCircle,selected=current.days==days){apply(current.copy(days=days))}}
        }
        GlassButton("Hava şehri",Icons.Rounded.CheckCircle,selected=current.city){apply(current.copy(city=!current.city))}
        GlassButton("Hava simgesi",Icons.Rounded.CheckCircle,selected=current.glyph){apply(current.copy(glyph=!current.glyph))}
        Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
            HeaderWidgetDesignPolicy.PrayerMode.entries.forEach{mode->GlassButton(mode.label,Icons.Rounded.CheckCircle,selected=current.prayer==mode){apply(current.copy(prayer=mode))}}
        }
        GlassButton("Namaz adı",Icons.Rounded.CheckCircle,selected=current.prayerName){apply(current.copy(prayerName=!current.prayerName))}
        GlassButton("Saat: 50 tasarım ve yazı seçenekleri",Icons.Rounded.CheckCircle,onClick=onClock)
        GlassButton("Widget düzenlerini sıfırla",Icons.Rounded.Refresh){apply(HeaderWidgetDesignPolicy.Design())}
    }else Text("Widget ayarları okunamadı veya düzenleme yetkisi yok.",color=homeMuted(theme))
    if(status.isNotBlank())Text(status,color=homeMuted(theme))
}
