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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.security.MessageDigest

internal object AppCategoryStylePolicy {
    val icons=listOf("theme","folder","apps","tv","music","star","games")
    val colors=listOf("theme","blue","green","gold","purple","red")
    data class Style(val icon:String="theme",val color:String="theme")
    fun parse(raw:String?):Style {
        val p=raw?.split(':')?:return Style()
        return if(p.size==2&&p[0] in icons&&p[1] in colors)Style(p[0],p[1]) else Style()
    }
    fun encode(style:Style):String?=if(style.icon in icons&&style.color in colors)"${style.icon}:${style.color}" else null
    fun key(theme:String,category:String):String? {
        val prefix=when{category.startsWith("Grup:")->"Grup:";category.startsWith("Klasör:")->"Klasör:";else->return null}
        if(theme.isBlank()||theme.length>80||category.length>80||category.removePrefix(prefix).isBlank()||
            (theme+category).any{it.isISOControl()})return null
        return MessageDigest.getInstance("SHA-256").digest((theme+"\u0000"+category).toByteArray(Charsets.UTF_8)).joinToString(""){"%02x".format(it.toInt() and 255)}
    }
}
internal object AppCategoryStyleStore {
    private const val PREFS="hayalos_app_category_styles"
    private const val MAX=256
    fun allowed(ctx:Context)=AdvancedPrefs.get(ctx).profile==HayalProfile.MAIN
    fun read(ctx:Context,theme:String,category:String):AppCategoryStylePolicy.Style {
        if(!allowed(ctx))return AppCategoryStylePolicy.Style()
        val key=AppCategoryStylePolicy.key(theme,category)?:return AppCategoryStylePolicy.Style()
        return AppCategoryStylePolicy.parse(runCatching{ctx.getSharedPreferences(PREFS,Context.MODE_PRIVATE).getString(key,null)}.getOrNull())
    }
    fun save(ctx:Context,theme:String,category:String,style:AppCategoryStylePolicy.Style):Boolean {
        if(!allowed(ctx))return false
        val key=AppCategoryStylePolicy.key(theme,category)?:return false
        val raw=AppCategoryStylePolicy.encode(style)?:return false
        val prefs=ctx.getSharedPreferences(PREFS,Context.MODE_PRIVATE)
        val reset=style==AppCategoryStylePolicy.Style()
        if(!reset&&!prefs.contains(key)&&prefs.all.size>=MAX)return false
        if(!allowed(ctx))return false
        return if(reset)prefs.edit().remove(key).commit() else prefs.edit().putString(key,raw).commit()
    }
}
internal fun appCategoryStyleIcon(key:String):ImageVector?=when(key){
    "folder"->Icons.Rounded.FolderOpen;"apps"->Icons.Rounded.Apps;"tv"->Icons.Rounded.LiveTv
    "music"->Icons.Rounded.MusicNote;"star"->Icons.Rounded.Star;"games"->Icons.Rounded.SportsEsports;else->null
}
internal fun appCategoryStyleColor(key:String):Color?=when(key){
    "blue"->Color(0xFF69B6FF);"green"->Color(0xFF68D8AE);"gold"->Color(0xFFFFC86D)
    "purple"->Color(0xFFC3A7FF);"red"->Color(0xFFFF8D99);else->null
}
@Composable internal fun AppCategoryStyleDialog(category:String,initial:AppCategoryStylePolicy.Style,onSave:(AppCategoryStylePolicy.Style)->Boolean,onDismiss:()->Unit){
    var draft by remember(category,initial){mutableStateOf(initial)}
    var error by remember(category){mutableStateOf(false)}
    val labels=mapOf("theme" to "Tema", "folder" to "Klasör","apps" to "Uygulama","tv" to "TV","music" to "Müzik","star" to "Yıldız","games" to "Oyun",
        "blue" to "Mavi","green" to "Yeşil","gold" to "Altın","purple" to "Mor","red" to "Kırmızı")
    HayalDialogFocusGuard("app_category_style")
    AlertDialog(onDismissRequest=onDismiss,title={Text(category.substringAfter(":")+" · Kategori görünümü")},text={
        Column(Modifier.fillMaxWidth().heightIn(max=350.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Text("Yalnız seçili tema ve bu grup/klasör adı için görünüm. Üyelikler değişmez.",fontSize=12.sp)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                appCategoryStyleIcon(draft.icon)?.let{Icon(it,null,tint=appCategoryStyleColor(draft.color)?:homeFocus(LocalTheme.current),modifier=Modifier.size(24.dp))}
                Text(category.substringAfter(":"),color=appCategoryStyleColor(draft.color)?:homeInk(LocalTheme.current))
            }
            Text("Simge",fontSize=13.sp)
            AppCategoryStylePolicy.icons.chunked(3).forEach{row->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    row.forEach{key->GlassButton(labels.getValue(key),appCategoryStyleIcon(key)?:Icons.Rounded.Palette,Modifier.weight(1f),selected=draft.icon==key){draft=draft.copy(icon=key);error=false}}
                }
            }
            Text("Vurgu rengi",fontSize=13.sp)
            AppCategoryStylePolicy.colors.chunked(3).forEach{row->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    row.forEach{key->GlassButton(labels.getValue(key),Icons.Rounded.Palette,Modifier.weight(1f),selected=draft.color==key){draft=draft.copy(color=key);error=false}}
                }
            }
            GlassButton("Tema varsayılanına dön",Icons.Rounded.Restore,Modifier.fillMaxWidth()){draft=AppCategoryStylePolicy.Style();error=false}
            if(error)Text("Görünüm kaydedilemedi. Ana profil, grup ve tema durumunu kontrol et.",color=MaterialTheme.colorScheme.error,fontSize=12.sp)
        }
    },confirmButton={TextButton(onClick={if(onSave(draft))onDismiss()else error=true}){Text("Kaydet")}},dismissButton={TextButton(onClick=onDismiss){Text("Vazgeç")}})
}
