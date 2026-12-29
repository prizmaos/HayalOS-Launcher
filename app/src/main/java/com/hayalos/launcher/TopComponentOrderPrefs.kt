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
    val defaults=when {
        group==TopComponentOrderPolicy.Group.NAV->listOf(TopComponentOrderPolicy.navigation(theme.id))
        theme.isSignatureTheme()->listOf(TopComponentOrderPolicy.status)
        theme.isArtReferenceTheme()->listOf(listOf("clock","weather","wifi","sound","notifications"),listOf("prayer","adhan","qr"))
        else->listOf(listOf("weather","prayer","clock","qr"))
    }
    val groupedRows=defaults.map{row->TopComponentOrderPolicy.reorder(row,saved.orEmpty()){it}}
    val rows=groupedRows.flatten()
    fun reorder(id:String,delta:Int):List<String>{
        return groupedRows.flatMap{row->if(id in row)TopComponentOrderPolicy.move(row,id,delta)else row}
    }
    Text("Kumanda ile bileşen sıralaması",color=homeInk(theme))
    Text("Yalnız mevcut temanın gerçek bileşenleri yeniden sıralanır. İki şeritli temalarda kendi şeridi içinde taşınır. Namaz/ezan veya QR/bildirim gibi birleşik kartlar ayrılmaz. Gizli veya izin dışı öğeler açılmaz.",color=homeMuted(theme))
    Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
        TopComponentOrderPolicy.Group.entries.forEach{item->GlassButton(item.label,Icons.Rounded.CheckCircle,selected=group==item){group=item}}
    }
    if(allowed&&saved!=null){
        rows.forEachIndexed{index,id->
            val sub=groupedRows.first{ id in it }
            val position=sub.indexOf(id)
            if(position==0&&groupedRows.size>1)Text("Şerit ${groupedRows.indexOf(sub)+1}",color=homeMuted(theme))
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                Text("${index+1}. ${TopComponentOrderPolicy.label(id)}",Modifier.weight(1f),color=homeInk(theme))
                GlassButton("↑",Icons.Rounded.CheckCircle,enabled=position>0){
                    status=if(TopComponentOrderPrefs.save(context,theme.id,group,saved,reorder(id,-1)))"Sıra kaydedildi."else"Sıra değişti."
                }
                GlassButton("↓",Icons.Rounded.CheckCircle,enabled=position<sub.lastIndex){
                    status=if(TopComponentOrderPrefs.save(context,theme.id,group,saved,reorder(id,1)))"Sıra kaydedildi."else"Sıra değişti."
                }
            }
        }
        GlassButton("Tema sırasına dön",Icons.Rounded.Refresh){
            status=if(TopComponentOrderPrefs.save(context,theme.id,group,saved,emptyList()))"Varsayılan sıra geri geldi."else"Sıra değişti."
        }
    }else Text("Yerleşim kilitli veya sıra okunamadı.",color=homeMuted(theme))
    if(status.isNotBlank())Text(status,color=homeMuted(theme))
}
