package com.hayalos.launcher

import android.content.Context
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.SoundEffectConstants
import android.view.View

/** Profile-specific opt-in; guest never loads or writes another profile's cue settings. */
internal object HayalFocusFeedback {
    data class Preferences(val sound:Boolean=false,val haptic:Boolean=false)
    private var last=0L
    private fun prefs(context:Context)=context.getSharedPreferences("hayalos_focus_feedback",Context.MODE_PRIVATE)
    fun read(context:Context):Preferences {
        val profile=AdvancedPrefs.get(context).profile
        if(profile==HayalProfile.GUEST)return Preferences()
        val key=profile.name
        val p=prefs(context)
        return Preferences(p.getBoolean("${key}_sound",false),p.getBoolean("${key}_haptic",false))
    }
    fun change(context:Context,sound:Boolean,value:Boolean):Boolean{
        val profile=AdvancedPrefs.get(context).profile
        if(profile==HayalProfile.GUEST)return false
        return prefs(context).edit().putBoolean(profile.name+if(sound)"_sound"else"_haptic",value).commit()
    }
    fun onFocusGained(view:View,context:Context,newFocus:Boolean) {
        if(!newFocus)return
        val p=read(context)
        val now=SystemClock.elapsedRealtime()
        if(!FocusCuePolicy.canEmit(p.sound||p.haptic,view.hasWindowFocus(),newFocus,now,last))return
        last=now
        if(p.sound)runCatching{view.playSoundEffect(SoundEffectConstants.NAVIGATION_DOWN)}
        // No FLAG_IGNORE_GLOBAL_SETTING or vibration permission: honor device/user support.
        if(p.haptic)runCatching{view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)}
    }
}
