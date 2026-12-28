package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal object AppCategoryOrderPolicy {
    const val MAX=128
    private val token=Regex("[0-9a-f]{64}")
    fun encode(theme:String,choices:List<String>):String? {
        if(choices.size>MAX||choices.distinct().size!=choices.size)return null
        return choices.map{AppCategoryStylePolicy.key(theme,it)?:return null}.joinToString(",")
    }
    fun restore(theme:String,choices:List<String>,raw:String?):List<String>{
        if(raw.isNullOrEmpty()||raw.length>MAX*65||choices.size>MAX)return choices
        val keys=raw.split(',')
        if(keys.size>MAX||keys.distinct().size!=keys.size||keys.any{!token.matches(it)})return choices
        val lookup=choices.mapNotNull{choice->AppCategoryStylePolicy.key(theme,choice)?.let{it to choice}}.toMap()
        val ordered=keys.mapNotNull{lookup[it]}
        return ordered+choices.filterNot{it in ordered}
    }
    fun move(choices:List<String>,choice:String,direction:Int):List<String>{
        if(direction != -1 && direction != 1)return choices
        val index=choices.indexOf(choice)
        if(index<0||index+direction !in choices.indices)return choices
        return choices.toMutableList().apply{add(index+direction,removeAt(index))}
    }
}
internal object AppCategoryOrderStore {
    private const val PREFS="hayalos_app_category_order"
    private fun key(theme:String)=AppCategoryStylePolicy.key(theme,"Grup:Sıralama")
    fun read(ctx:Context,theme:String,choices:List<String>):List<String>{
        if(!AppCategoryStyleStore.allowed(ctx))return choices
        val key=key(theme)?:return choices
        val raw=runCatching{ctx.getSharedPreferences(PREFS,Context.MODE_PRIVATE).getString(key,null)}.getOrNull()
        return AppCategoryOrderPolicy.restore(theme,choices,raw)
    }
    fun save(ctx:Context,theme:String,available:List<String>,choices:List<String>):Boolean{
        if(!AppCategoryStyleStore.allowed(ctx)||choices.size!=available.size||choices.toSet()!=available.toSet())return false
        val key=key(theme)?:return false
        val raw=AppCategoryOrderPolicy.encode(theme,choices)?:return false
        val prefs=ctx.getSharedPreferences(PREFS,Context.MODE_PRIVATE)
        if(!AppCategoryStyleStore.allowed(ctx))return false
        return if(choices==available)prefs.edit().remove(key).commit()
        else if(!prefs.contains(key)&&prefs.all.size>=64)false else prefs.edit().putString(key,raw).commit()
    }
}
@Composable internal fun AppCategoryOrderDialog(defaultOrder:List<String>,initial:List<String>,onSave:(List<String>)->Boolean,onDismiss:()->Unit){
    var draft by remember(defaultOrder,initial){mutableStateOf(initial)}
    var error by remember(defaultOrder,initial){mutableStateOf(false)}
    HayalDialogFocusGuard("app_category_order")
    AlertDialog(onDismissRequest=onDismiss,title={Text("Grup ve klasör sırası")},text={
        Column(Modifier.fillMaxWidth().heightIn(max=350.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Text("Yalnız bu temanın özel kategorileri. Sistem sekmeleri ve uygulama üyelikleri değişmez.",fontSize=12.sp)
            if(defaultOrder.size>AppCategoryOrderPolicy.MAX)Text("En fazla 128 kategori için sıralama düzenlenebilir.",fontSize=12.sp)
            else {
                draft.forEachIndexed{index,choice->
                    androidx.compose.runtime.key(choice){
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                            Text("${index+1}. ${choice.substringAfter(":")}",modifier=Modifier.weight(1f),fontSize=12.sp)
                            TextButton(enabled=index>0,onClick={draft=AppCategoryOrderPolicy.move(draft,choice,-1);error=false}){Text("Yukarı")}
                            TextButton(enabled=index<draft.lastIndex,onClick={draft=AppCategoryOrderPolicy.move(draft,choice,1);error=false}){Text("Aşağı")}
                        }
                    }
                }
                GlassButton("Varsayılan sıra",Icons.Rounded.Restore,Modifier.fillMaxWidth()){draft=defaultOrder;error=false}
            }
            if(error)Text("Sıra kaydedilemedi. Kategorileri yeniden açıp kontrol et.",color=MaterialTheme.colorScheme.error,fontSize=12.sp)
        }
    },confirmButton={TextButton(enabled=defaultOrder.size<=AppCategoryOrderPolicy.MAX,onClick={if(onSave(draft))onDismiss()else error=true}){Text("Kaydet")}},dismissButton={TextButton(onClick=onDismiss){Text("Vazgeç")}})
}
