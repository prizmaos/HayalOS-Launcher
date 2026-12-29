package com.hayalos.launcher

import android.app.ActivityOptions
import android.content.Context
import android.os.Bundle

/** Optional cosmetic OS animation only: never retries or starts a second activity. */
internal object AppLaunchAnimation {
    internal fun effect(config:ThemeMenuTransitionPolicy.Config,enabled:Boolean):String? {
        if(!enabled||config.duration !in ThemeMenuTransitionPolicy.durations)return null
        val name=when(config.mode){
            ThemeMenuTransitionPolicy.Mode.OFF->return null
            ThemeMenuTransitionPolicy.Mode.FADE->"fade"
            ThemeMenuTransitionPolicy.Mode.DEPTH->"depth"
            ThemeMenuTransitionPolicy.Mode.SLIDE->config.direction.name.lowercase(java.util.Locale.ROOT)
            else->"depth"
        }
        return "$name:"+config.duration.coerceAtMost(350)
    }
    private fun enter(effect:String):Int?=when(effect){
            "fade:150" -> R.anim.hay_launch_fade_150
            "depth:150" -> R.anim.hay_launch_depth_150
            "left:150" -> R.anim.hay_launch_left_150
            "right:150" -> R.anim.hay_launch_right_150
            "up:150" -> R.anim.hay_launch_up_150
            "down:150" -> R.anim.hay_launch_down_150
            "fade:250" -> R.anim.hay_launch_fade_250
            "depth:250" -> R.anim.hay_launch_depth_250
            "left:250" -> R.anim.hay_launch_left_250
            "right:250" -> R.anim.hay_launch_right_250
            "up:250" -> R.anim.hay_launch_up_250
            "down:250" -> R.anim.hay_launch_down_250
            "fade:350" -> R.anim.hay_launch_fade_350
            "depth:350" -> R.anim.hay_launch_depth_350
            "left:350" -> R.anim.hay_launch_left_350
            "right:350" -> R.anim.hay_launch_right_350
            "up:350" -> R.anim.hay_launch_up_350
            "down:350" -> R.anim.hay_launch_down_350
        else->null
    }
    fun options(context:Context):Bundle?=runCatching{
        val prefs=context.getSharedPreferences("hayalos_v2",Context.MODE_PRIVATE)
        val index=unifiedThemeIndex(prefs.getInt("theme",0),prefs.getBoolean("signatureSkinCatalogV1",false),prefs.all[ThemeSelectionPolicy.KEY] as? String)
        val config=ThemeMenuTransitionPrefs.read(context,Themes[index.coerceIn(0,Themes.lastIndex)].id)
        val enabled=ThemeMenuTransitionPrefs.allowed(context)&&prefs.getBoolean("anim",true)&&!prefs.getBoolean("lite",false)&&!HayalDiagnostics.isSafeModeActive(context)&&!shouldReduceSetupMotion(context)
        val key=effect(config,enabled)?:return null
        val res=enter(key)?:return null
        val exit=when(config.duration.coerceAtMost(350)){150->R.anim.hay_launch_exit_150;250->R.anim.hay_launch_exit_250;350->R.anim.hay_launch_exit_350;else->return null}
        ActivityOptions.makeCustomAnimation(context,res,exit).toBundle()
    }.getOrNull()
}
