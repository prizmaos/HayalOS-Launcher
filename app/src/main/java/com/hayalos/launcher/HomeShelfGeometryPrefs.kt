package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

internal object HomeShelfGeometryPrefs{
    private const val FILE="hayalos_home_shelf_geometry_v1"
    var revision by mutableIntStateOf(0);private set
    private fun prefs(c:Context)=c.getSharedPreferences(FILE,Context.MODE_PRIVATE)
    private fun owner(c:Context,themeId:String)=AdvancedPrefs.get(c).profile==HayalProfile.MAIN&&
        ThemeAppearanceScope.currentId()==themeId&&UnifiedHomeSections(c,themeId).canEditLayout()
    fun read(c:Context,themeId:String,id:String):HomeShelfGeometryPolicy.Placement?{
        val key=HomeShelfGeometryPolicy.canonical(id)?:return null
        if(Themes.none{it.id==themeId})return null
        return runCatching{
            val raw=prefs(c).getString("$themeId::$key",null)
            if(raw==null)HomeShelfGeometryPolicy.Placement()else HomeShelfGeometryPolicy.decode(raw)
        }.getOrNull()
    }
    @Synchronized fun save(c:Context,themeId:String,id:String,expected:HomeShelfGeometryPolicy.Placement,next:HomeShelfGeometryPolicy.Placement):Boolean{
        val key=HomeShelfGeometryPolicy.canonical(id)?:return false
        val encoded=HomeShelfGeometryPolicy.encode(next)?:return false
        if(!owner(c,themeId)||read(c,themeId,key)!=expected)return false
        val ok=prefs(c).edit().putString("$themeId::$key",encoded).commit()&&read(c,themeId,key)==next
        if(ok)revision++
        return ok
    }
    @Synchronized fun copy(c:Context,target:String,source:String,id:String,expectedTarget:HomeShelfGeometryPolicy.Placement,expectedSource:HomeShelfGeometryPolicy.Placement):Boolean{
        if(target==source||!owner(c,target)||read(c,source,id)!=expectedSource||read(c,target,id)!=expectedTarget)return false
        return save(c,target,id,expectedTarget,expectedSource)
    }
    @Synchronized fun resetAll(c:Context,themeId:String){
        if(!owner(c,themeId))return
        val e=prefs(c).edit()
        HomeShelfGeometryPolicy.shelves.forEach{e.remove("$themeId::$it")}
        if(e.commit())revision++
    }
}
@Composable
internal fun HomeShelfGeometryEditor(theme:AppTheme,shelf:String,guest:Boolean){
    val context=LocalContext.current
    val id=HomeShelfGeometryPolicy.canonical(shelf)?:return
    val allowed=!guest&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN&&UnifiedHomeSections(context,theme.id).canEditLayout()
    val current=remember(theme.id,id,HomeShelfGeometryPrefs.revision){HomeShelfGeometryPrefs.read(context,theme.id,id)}
    var status by remember(theme.id,id){mutableStateOf("")}
    var copyOpen by remember(theme.id,id){mutableStateOf(false)}
    var selectedSource by remember(theme.id,id){mutableStateOf<Pair<String,HomeShelfGeometryPolicy.Placement>?>(null)}
    var copyTarget by remember(theme.id,id){mutableStateOf<HomeShelfGeometryPolicy.Placement?>(null)}
    Text("Izgaraya oturan yatay yerleşim",color=homeInk(theme))
    Text("Rafın genişliğini %5 adımla ayarla; dar ekranlarda otomatik tam genişliğe dönülür. Kartlar ve kategori şeridi birlikte kaydırılır.",color=homeMuted(theme))
    if(allowed&&current!=null){
        fun apply(next:HomeShelfGeometryPolicy.Placement){status=if(HomeShelfGeometryPrefs.save(context,theme.id,id,current,next))"Yerleşim kaydedildi."else"Yerleşim değişti, önceki değer korundu."}
        Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
            GlassButton("− %5",Icons.Rounded.CheckCircle){apply(current.copy(widthPercent=(current.widthPercent-5).coerceAtLeast(70)))}
            Text("%${current.widthPercent}",color=homeInk(theme))
            GlassButton("+ %5",Icons.Rounded.CheckCircle){apply(current.copy(widthPercent=(current.widthPercent+5).coerceAtMost(100)))}
        }
        Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
            HomeShelfGeometryPolicy.Anchor.entries.forEach{anchor->
                GlassButton(anchor.label,Icons.Rounded.CheckCircle,selected=current.anchor==anchor){apply(current.copy(anchor=anchor))}
            }
        }
        GlassButton("Başka temadan yatay yerleşim",Icons.Rounded.CheckCircle){copyTarget=current;selectedSource=null;copyOpen=true}
        GlassButton("Bu rafın yerleşimini sıfırla",Icons.Rounded.Refresh){apply(HomeShelfGeometryPolicy.Placement())}
    }else Text("Yerleşim kilitli veya kayıt okunamadı.",color=homeMuted(theme))
    if(status.isNotBlank())Text(status,color=homeMuted(theme))
    if(copyOpen){
        HayalDialogFocusGuard("home_shelf_geometry_copy")
        val selection=selectedSource
        val expected=copyTarget
        AlertDialog(onDismissRequest={copyOpen=false},title={Text("Raf yerleşimi kopyala")},
            text={
                Column(Modifier.heightIn(max=320.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
                    if(selection==null){
                        Themes.filter{it.id!=theme.id}.forEach{other->
                            val value=HomeShelfGeometryPrefs.read(context,other.id,id)
                            if(value!=null&&value!=expected)GlassButton("${other.title} • %${value.widthPercent} / ${value.anchor.label}",Icons.Rounded.CheckCircle){selectedSource=other.id to value}
                        }
                    }else{
                        Text("Şu an: %${expected?.widthPercent} / ${expected?.anchor?.label}")
                        Text("Yeni: %${selection.second.widthPercent} / ${selection.second.anchor.label}")
                        TextButton(onClick={selectedSource=null}){Text("Kaynağı değiştir")}
                    }
                }
            },
            confirmButton={TextButton(enabled=selection!=null&&expected!=null,onClick={
                if(selection!=null&&expected!=null&&HomeShelfGeometryPrefs.copy(context,theme.id,selection.first,id,expected,selection.second)){
                    status="Yatay yerleşim kopyalandı.";copyOpen=false
                }else status="Kaynak veya hedef değişti, kopyalanmadı."
            }){Text("Uygula")}},
            dismissButton={TextButton(onClick={copyOpen=false}){Text("Vazgeç")}})
    }
}
