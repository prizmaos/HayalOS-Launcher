package com.hayalos.launcher

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/** Explicitly opt-in line spacing for multiline content surfaces. Compact controls remain unchanged. */
internal object ThemeTypographyPolicy {
    enum class Scope(val label:String) {
        INFO("Bilgi, yardım ve tanılama"), MEDIA("İçerik açıklaması ve bölüm listesi"), CAST("HayCast bağlantı bilgisi")
    }
    enum class Spacing(val label:String,val percent:Int) {
        DEFAULT("Tema varsayılanı",100), COMPACT("Sıkı",90), RELAXED("Rahat",112), AIRY("Ferahlık",125)
    }
    fun parse(raw:String?):Spacing=Spacing.values().firstOrNull{it.name==raw}?:Spacing.DEFAULT
    fun height(baseSp:Float,spacing:Spacing):Float{
        if(!baseSp.isFinite()||baseSp<=0f)return 0f
        return baseSp*spacing.percent/100f
    }
}
internal object ThemeTypographyPrefs {
    val revision=mutableIntStateOf(0)
    private fun prefs(context:Context)=context.getSharedPreferences("hayalos_theme_typography_v1",Context.MODE_PRIVATE)
    private fun key(theme:String,scope:ThemeTypographyPolicy.Scope)="${theme}::${scope.name}"
    private fun owner(context:Context)=AdvancedPrefs.get(context).profile==HayalProfile.MAIN
    fun read(context:Context,theme:String,scope:ThemeTypographyPolicy.Scope):ThemeTypographyPolicy.Spacing=
        if(owner(context)&&Themes.any{it.id==theme})runCatching{ThemeTypographyPolicy.parse(prefs(context).getString(key(theme,scope),null))}.getOrDefault(ThemeTypographyPolicy.Spacing.DEFAULT)
        else ThemeTypographyPolicy.Spacing.DEFAULT
    @Synchronized fun set(context:Context,theme:String,scope:ThemeTypographyPolicy.Scope,expected:ThemeTypographyPolicy.Spacing,
        next:ThemeTypographyPolicy.Spacing,authorized:()->Boolean):Boolean{
        if(!owner(context)||!authorized()||Themes.none{it.id==theme}||read(context,theme,scope)!=expected)return false
        val store=prefs(context)
        if(!authorized()||!owner(context))return false
        val ok=store.edit().apply{
            if(next==ThemeTypographyPolicy.Spacing.DEFAULT)remove(key(theme,scope))
            else putString(key(theme,scope),next.name)
        }.commit()
        if(ok)revision.intValue++
        return ok&&read(context,theme,scope)==next
    }
}
@Composable internal fun themeBodyLineHeight(scope:ThemeTypographyPolicy.Scope,baseSp:Float,preserveUnspecifiedDefault:Boolean=false):TextUnit{
    val context=LocalContext.current
    val theme=LocalTheme.current.id
    // Reading Compose state makes already-visible information screens update immediately.
    ThemeTypographyPrefs.revision.intValue
    val choice=ThemeTypographyPrefs.read(context,theme,scope)
    return if(choice==ThemeTypographyPolicy.Spacing.DEFAULT&&preserveUnspecifiedDefault)TextUnit.Unspecified
        else ThemeTypographyPolicy.height(baseSp,choice).sp
}
