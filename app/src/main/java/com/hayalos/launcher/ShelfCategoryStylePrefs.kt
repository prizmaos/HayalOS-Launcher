package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

internal object ShelfCategoryStylePrefs{
    private const val FILE="hayalos_shelf_category_style"
    var revision by mutableIntStateOf(0);private set
    private fun key(theme:String,shelf:String)=HomeShelfGeometryPolicy.canonical(shelf)?.let{"$theme::$it"}
    fun read(c:Context,theme:String,shelf:String):ShelfCategoryStylePolicy.Style?{
        val key=key(theme,shelf)?:return null
        if(Themes.none{it.id==theme})return null
        return runCatching{
            val raw=c.getSharedPreferences(FILE,Context.MODE_PRIVATE).getString(key,null)
            if(raw==null)ShelfCategoryStylePolicy.Style()else ShelfCategoryStylePolicy.decode(raw)
        }.getOrNull()
    }
    @Synchronized fun save(c:Context,theme:String,shelf:String,expected:ShelfCategoryStylePolicy.Style,next:ShelfCategoryStylePolicy.Style):Boolean{
        val key=key(theme,shelf)?:return false
        val raw=ShelfCategoryStylePolicy.encode(next)?:return false
        if(AdvancedPrefs.get(c).profile!=HayalProfile.MAIN||ThemeAppearanceScope.currentId()!=theme||
            !UnifiedHomeSections(c,theme).canEditLayout()||read(c,theme,shelf)!=expected)return false
        if(!c.getSharedPreferences(FILE,Context.MODE_PRIVATE).edit().putString(key,raw).commit()||read(c,theme,shelf)!=next)return false
        revision++;return true
    }
    @Synchronized fun resetAll(c:Context,theme:String){
        if(AdvancedPrefs.get(c).profile!=HayalProfile.MAIN||ThemeAppearanceScope.currentId()!=theme||
            !UnifiedHomeSections(c,theme).canEditLayout())return
        val e=c.getSharedPreferences(FILE,Context.MODE_PRIVATE).edit()
        HomeShelfGeometryPolicy.shelves.forEach{key(theme,it)?.let(e::remove)}
        if(e.commit())revision++
    }
}

@Composable
internal fun ShelfCategoryStyleEditor(theme:AppTheme,shelf:String,guest:Boolean){
    val context=LocalContext.current
    val id=HomeShelfGeometryPolicy.canonical(shelf)?:return
    val allowed=!guest&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN&&UnifiedHomeSections(context,theme.id).canEditLayout()
    val current=remember(theme.id,id,ShelfCategoryStylePrefs.revision){ShelfCategoryStylePrefs.read(context,theme.id,id)}
    var status by remember(theme.id,id){mutableStateOf("")}
    Text("Kategori şeridi ve takip çizgisi",color=homeInk(theme))
    Text("Kategori ve kart satırı aynı gerçek alanda kalır. Kaydırırken çizgi seçili öğenin ölçüsüne anında oturur; kumanda odağının hareketi geciktirilmez.",color=homeMuted(theme))
    if(allowed&&current!=null){
        fun apply(next:ShelfCategoryStylePolicy.Style){status=if(ShelfCategoryStylePrefs.save(context,theme.id,id,current,next))"Kategori görünümü kaydedildi."else"Kategori görünümü değişti; işlem uygulanmadı."}
        Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
            ShelfCategoryStylePolicy.Position.entries.forEach{p->GlassButton(p.label,Icons.Rounded.CheckCircle,selected=current.position==p){apply(current.copy(position=p))}}
        }
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){
            ShelfCategoryStylePolicy.Marker.entries.forEach{m->GlassButton(m.label,Icons.Rounded.CheckCircle,selected=current.marker==m){apply(current.copy(marker=m))}}
        }
        Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
            ShelfCategoryStylePolicy.Edge.entries.forEach{e->GlassButton(e.label,Icons.Rounded.CheckCircle,selected=current.edge==e){apply(current.copy(edge=e))}}
        }
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){
            listOf(0,120,200,320).forEach{ms->GlassButton(if(ms==0)"Tema süresi"else"$ms ms",Icons.Rounded.CheckCircle,selected=current.duration==ms){apply(current.copy(duration=ms))}}
        }
        Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
            listOf(0,30,60).forEach{ms->GlassButton("Gecikme $ms",Icons.Rounded.CheckCircle,selected=current.delay==ms){apply(current.copy(delay=ms))}}
        }
        Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
            (1..4).forEach{dp->GlassButton("$dp dp",Icons.Rounded.CheckCircle,selected=current.thickness==dp){apply(current.copy(thickness=dp))}}
        }
        GlassButton("Kategori şeridini sıfırla",Icons.Rounded.Refresh){apply(ShelfCategoryStylePolicy.Style())}
    }else Text("Yerleşim kilitli veya kayıt okunamadı.",color=homeMuted(theme))
    if(status.isNotBlank())Text(status,color=homeMuted(theme))
}
