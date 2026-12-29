package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

internal object TopComponentOrderPrefs{
    private const val FILE="hayalos_top_order_v1"
    var revision by mutableIntStateOf(0);private set
    private fun key(theme:String,group:TopComponentOrderPolicy.Group)="$theme::${group.name}"
    fun read(c:Context,theme:String,group:TopComponentOrderPolicy.Group):List<String>?{
        if(Themes.none{it.id==theme})return null
        return runCatching{
            val raw=c.getSharedPreferences(FILE,Context.MODE_PRIVATE).getString(key(theme,group),null)
            if(raw==null||raw.isEmpty())emptyList()
            else raw.split(',').takeIf{TopComponentOrderPolicy.valid(group,it)}
        }.getOrNull()
    }
    @Synchronized fun save(c:Context,theme:String,group:TopComponentOrderPolicy.Group,expected:List<String>,next:List<String>):Boolean{
        if(AdvancedPrefs.get(c).profile!=HayalProfile.MAIN||ThemeAppearanceScope.currentId()!=theme||
            !UnifiedHomeSections(c,theme).canEditLayout()||!TopComponentOrderPolicy.valid(group,next)||read(c,theme,group)!=expected)return false
        if(!c.getSharedPreferences(FILE,Context.MODE_PRIVATE).edit().putString(key(theme,group),next.joinToString(",")).commit()||read(c,theme,group)!=next)return false
        revision++;return true
    }
    fun <T> ordered(c:Context,theme:String,group:TopComponentOrderPolicy.Group,items:List<T>,key:(T)->String):List<T>{
        revision
        return TopComponentOrderPolicy.reorder(items,read(c,theme,group).orEmpty(),key)
    }
    @Synchronized fun reset(c:Context,theme:String){
        if(AdvancedPrefs.get(c).profile!=HayalProfile.MAIN||ThemeAppearanceScope.currentId()!=theme||
            !UnifiedHomeSections(c,theme).canEditLayout())return
        val e=c.getSharedPreferences(FILE,Context.MODE_PRIVATE).edit()
        TopComponentOrderPolicy.Group.entries.forEach{e.remove(key(theme,it))}
        if(e.commit())revision++
    }
}
@Composable
internal fun TopComponentOrderEditor(theme:AppTheme,guest:Boolean){
    val context=LocalContext.current
    val allowed=!guest&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN&&UnifiedHomeSections(context,theme.id).canEditLayout()
    var group by remember(theme.id){mutableStateOf(TopComponentOrderPolicy.Group.STATUS)}
    var status by remember(theme.id){mutableStateOf("")}
    val saved=remember(theme.id,group,TopComponentOrderPrefs.revision){TopComponentOrderPrefs.read(context,theme.id,group)}
    val defaults=if(group==TopComponentOrderPolicy.Group.STATUS)TopComponentOrderPolicy.status else TopComponentOrderPolicy.navigation(theme.id)
    val rows=TopComponentOrderPolicy.reorder(defaults,saved.orEmpty()){it}
    Text("Kumanda ile bileşen sıralaması",color=homeInk(theme))
    Text("Yalnız mevcut temanın gerçek bileşenleri yeniden sıralanır. Gizli veya izin dışı öğeler açılmaz; görünmeyenler etkinleşince kayıtlı konumunu alır.",color=homeMuted(theme))
    Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
        TopComponentOrderPolicy.Group.entries.forEach{item->GlassButton(item.label,Icons.Rounded.CheckCircle,selected=group==item){group=item}}
    }
    if(allowed&&saved!=null){
        rows.forEachIndexed{index,id->
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                Text("${index+1}. ${TopComponentOrderPolicy.label(id)}",Modifier.weight(1f),color=homeInk(theme))
                GlassButton("↑",Icons.Rounded.CheckCircle,enabled=index>0){
                    status=if(TopComponentOrderPrefs.save(context,theme.id,group,saved,TopComponentOrderPolicy.move(rows,id,-1)))"Sıra kaydedildi."else"Sıra değişti."
                }
                GlassButton("↓",Icons.Rounded.CheckCircle,enabled=index<rows.lastIndex){
                    status=if(TopComponentOrderPrefs.save(context,theme.id,group,saved,TopComponentOrderPolicy.move(rows,id,1)))"Sıra kaydedildi."else"Sıra değişti."
                }
            }
        }
        GlassButton("Tema sırasına dön",Icons.Rounded.Refresh){
            status=if(TopComponentOrderPrefs.save(context,theme.id,group,saved,emptyList()))"Varsayılan sıra geri geldi."else"Sıra değişti."
        }
    }else Text("Yerleşim kilitli veya sıra okunamadı.",color=homeMuted(theme))
    if(status.isNotBlank())Text(status,color=homeMuted(theme))
}
