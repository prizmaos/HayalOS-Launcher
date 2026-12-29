package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.JSONObject

internal object DockSnapGridPrefs{
    private const val FILE="hayalos_dock_grid_v1"
    var revision by mutableIntStateOf(0);private set
    private fun owner(c:Context,theme:String)=AdvancedPrefs.get(c).profile==HayalProfile.MAIN&&
        Themes.any{it.id==theme}&&UnifiedHomeSections(c,theme).canEditLayout()
    fun read(c:Context,theme:String):DockSnapGridPolicy.Grid?{
        return runCatching{
            val raw=c.getSharedPreferences(FILE,Context.MODE_PRIVATE).getString(theme,null)?:return@runCatching DockSnapGridPolicy.Grid()
            require(raw.length<=16_384)
            val o=JSONObject(raw)
            require(o.length()==3)
            val mapping=o.getJSONObject("placements").let{data->data.keys().asSequence().associateWith{id->
                (data.get(id) as? Int)?:error("invalid cell")
            }}
            DockSnapGridPolicy.Grid(o.get("enabled") as Boolean,o.get("columns") as Int,mapping).takeIf{it.valid()}
        }.getOrNull()
    }
    @Synchronized fun save(c:Context,theme:String,expected:DockSnapGridPolicy.Grid,next:DockSnapGridPolicy.Grid):Boolean{
        if(!owner(c,theme)||ThemeAppearanceScope.currentId()!=theme||!next.valid()||read(c,theme)!=expected)return false
        val text=JSONObject().put("enabled",next.enabled).put("columns",next.columns).put("placements",JSONObject(next.placements)).toString()
        if(!c.getSharedPreferences(FILE,Context.MODE_PRIVATE).edit().putString(theme,text).commit()||read(c,theme)!=next)return false
        revision++;return true
    }
}
@Composable
internal fun DockSnapGridDialog(theme:AppTheme,apps:List<TvApp>,rows:Int,guest:Boolean,onClose:()->Unit){
    HomeLayoutEditorScheduleGuard()
    val context=LocalContext.current
    HayalDialogFocusGuard("dock_snap_grid")
    val allowed=!guest&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN&&UnifiedHomeSections(context,theme.id).canEditLayout()
    val initial=remember(theme.id){DockSnapGridPrefs.read(context,theme.id)}
    var draft by remember(initial){mutableStateOf(initial)}
    var selected by remember{mutableStateOf<String?>(null)}
    var status by remember{mutableStateOf("")}
    val ids=apps.map{it.pkg}.distinct()
    val actual=draft?.let{DockSnapGridPolicy.layout(it,rows,ids)}
    AlertDialog(onDismissRequest=onClose,title={Text("Dock • Izgaraya yerleştir")},
        text={
            Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(7.dp)){
                Text("Bir uygulama seç, kumandayla hedef hücreye ilerle ve onayla. Dolu hücredeki uygulamayla yer değişir. Alt menü ve tüm uygulamalar düğmesi korunur.")
                Text("Geçerli dock satırı: $rows. Yatay kaydırılabilir ızgara; mevcut satır düzeni korunur.")
                if(!allowed||draft==null||actual==null)Text("Geometri kilitli veya ızgara kaydı okunamadı.")
                else{
                    val current=draft!!
                    GlassButton(if(current.enabled)"Izgara açık"else"Izgara kapalı",Icons.Rounded.Apps,selected=current.enabled){draft=current.copy(enabled=!current.enabled);selected=null}
                    Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
                        GlassButton("Sütun −",Icons.Rounded.Apps){
                            if(current.columns>3){draft=current.copy(columns=current.columns-1);selected=null}
                        }
                        Text("${actual.columns} sütun")
                        GlassButton("Sütun +",Icons.Rounded.Apps){if(current.columns<DockSnapGridPolicy.MAX_COLUMNS){draft=current.copy(columns=(actual.columns+1).coerceAtMost(DockSnapGridPolicy.MAX_COLUMNS));selected=null}}
                    }
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                        repeat(actual.columns){column->
                            Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
                                repeat(actual.rows){row->
                                    val index=actual.index(column,row)
                                    val id=actual.cells[index]
                                    val title=apps.firstOrNull{it.pkg==id}?.label?:id?:"Boş"
                                    GlassButton("${column+1}:${row+1} $title",Icons.Rounded.Apps,selected=id!=null&&id==selected){
                                        val source=selected
                                        if(source==null){if(id!=null)selected=id}
                                        else{draft=DockSnapGridPolicy.move(current,rows,ids,source,index)?:current;selected=null}
                                    }
                                }
                            }
                        }
                    }
                    GlassButton("Hücreleri sıfırla",Icons.Rounded.Refresh){draft=current.copy(placements=emptyMap());selected=null}
                }
                if(status.isNotBlank())Text(status)
            }
        },confirmButton={TextButton(enabled=allowed&&initial!=null&&draft!=null,onClick={
            val candidate=draft
            if(initial!=null&&candidate!=null&&DockSnapGridPrefs.save(context,theme.id,initial,candidate))onClose()
            else status="Izgara kaydedilmedi. Düzen veya kullanıcı profili değişmiş olabilir."
        }){Text("Uygula")}},dismissButton={TextButton(onClick=onClose){Text("Vazgeç")}})
}
