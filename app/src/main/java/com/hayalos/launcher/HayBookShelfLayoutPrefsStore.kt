package com.hayalos.launcher

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf

internal val LocalHayBookShelfLayoutPrefs=staticCompositionLocalOf{HayBookShelfLayoutPrefs()}

internal object HayBookShelfLayoutPrefsStore{
    private fun allowed(c:Context,id:String)=HayalSections.enabled(c,"book")&&AdvancedPrefs.get(c).profile==HayalProfile.MAIN&&Themes.any{it.id==id}
    private fun prefs(c:Context)=c.getSharedPreferences("haybook_shelf_layout_v1",Context.MODE_PRIVATE)
    fun read(c:Context,id:String):HayBookShelfLayoutPrefs?{
        if(!allowed(c,id))return HayBookShelfLayoutPrefs()
        return runCatching{
            val p=prefs(c)
            HayBookShelfLayoutPrefs(p.getInt("$id.width",100),p.getInt("$id.height",100),
                p.getBoolean("$id.favorites",true),p.getBoolean("$id.children",true),p.getBoolean("$id.heritage",true),p.getBoolean("$id.suggested",true),
                p.getString("$id.order",HayBookShelfLayoutPrefs.DEFAULT_ORDER.joinToString(","))?.split(",")?:emptyList(),
                HayBookShelfLayoutPrefs.decodeDimensions(p.getString("$id.dimensions","")?:return null)?:return null,
                p.getBoolean("$id.flatBooks",false),p.getString("$id.fullOrder",null)?.split(",")).takeIf{it.valid()}
        }.getOrNull()
    }
    @Synchronized fun save(c:Context,id:String,expected:HayBookShelfLayoutPrefs,next:HayBookShelfLayoutPrefs):Boolean{
        if(!allowed(c,id)||!next.valid()||read(c,id)!=expected)return false
        val edit=prefs(c).edit().putInt("$id.width",next.width).putInt("$id.height",next.height)
            .putBoolean("$id.favorites",next.favorites).putBoolean("$id.children",next.children)
            .putBoolean("$id.heritage",next.heritage).putBoolean("$id.suggested",next.suggested).putString("$id.order",next.order.joinToString(","))
            .putString("$id.dimensions",next.encodeDimensions()).putBoolean("$id.flatBooks",next.flatBooks)
        if(next.fullOrder==null)edit.remove("$id.fullOrder")else edit.putString("$id.fullOrder",next.fullOrder.joinToString(","))
        return edit.commit()&&read(c,id)==next
    }
}
