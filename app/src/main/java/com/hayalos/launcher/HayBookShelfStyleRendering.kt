package com.hayalos.launcher

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

internal val LocalHayBookShelfStyle=staticCompositionLocalOf{HayBookShelfStyle.THEME}

internal object HayBookShelfStyleStore{
    private fun allowed(c:Context,id:String)=HayalSections.enabled(c,"book")&&AdvancedPrefs.get(c).profile==HayalProfile.MAIN&&Themes.any{it.id==id}
    private fun prefs(c:Context)=c.getSharedPreferences("haybook_shelf_style_v1",Context.MODE_PRIVATE)
    fun read(c:Context,id:String)=if(!allowed(c,id))HayBookShelfStyle.THEME else
        runCatching{HayBookShelfStyle.parse(prefs(c).getString(id,null))}.getOrDefault(HayBookShelfStyle.THEME)
    fun save(c:Context,id:String,value:HayBookShelfStyle):Boolean=
        allowed(c,id)&&runCatching{prefs(c).edit().putString(id,value.name).commit()&&read(c,id)==value}.getOrDefault(false)
}

/** Keep theme contrast and layout; only change the shelf surface and ledge. */
internal fun HayBookShelfStyle.surface(p:HayBookPalette):Brush=when(this){
    HayBookShelfStyle.WOOD->Brush.horizontalGradient(listOf(lerp(p.surface,Color(0xFF654021),.16f),lerp(p.panel,Color(0xFFA67640),.20f),lerp(p.surface,Color(0xFF654021),.12f)))
    HayBookShelfStyle.GLASS->Brush.verticalGradient(listOf(lerp(p.panel,p.accent,.13f),p.surface,lerp(p.panel,p.accent,.08f)))
    HayBookShelfStyle.MODERN->Brush.verticalGradient(listOf(p.panel,lerp(p.surface,p.edge,.10f),p.surface))
    HayBookShelfStyle.MINIMAL->Brush.verticalGradient(listOf(p.surface,p.surface))
    HayBookShelfStyle.THEME->Brush.verticalGradient(listOf(p.panel,p.surface))
}
internal fun HayBookShelfStyle.ledge(p:HayBookPalette):Brush=when(this){
    HayBookShelfStyle.WOOD->Brush.verticalGradient(listOf(lerp(Color(0xFFD2A56E),p.accent,.18f),Color(0xFF80512D),Color(0xFF342219)))
    HayBookShelfStyle.GLASS->Brush.verticalGradient(listOf(p.accent.copy(alpha=.78f),p.edge.copy(alpha=.45f),p.surface))
    HayBookShelfStyle.MODERN->Brush.verticalGradient(listOf(p.edge,p.surface))
    HayBookShelfStyle.MINIMAL->Brush.verticalGradient(listOf(p.edge,p.edge))
    HayBookShelfStyle.THEME->Brush.verticalGradient(listOf(p.edge,p.surface))
}
