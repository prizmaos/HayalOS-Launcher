package com.hayalos.launcher

import android.content.Context
import android.content.SharedPreferences
import com.hayalos.launcher.HayTvSettingsDiagnosticsPolicy.Row
import com.hayalos.launcher.HayTvSettingsDiagnosticsPolicy.Change

internal object HayTvSettingsDiagnostics {
    private fun prefs(context:Context)=context.getSharedPreferences("haytv_player",Context.MODE_PRIVATE)
    fun allowed(context:Context)=canManageHayTvSources(context)
    private fun safeValues(prefs:SharedPreferences): Map<String,Any?> {
        val snapshot = prefs.all
        return HayTvSettingsDiagnosticsPolicy.descriptors.associate { d -> d.key to snapshot[d.key] }
    }
    fun rows(context:Context):List<Row> =
        if(allowed(context))HayTvSettingsDiagnosticsPolicy.rows(safeValues(prefs(context))) else emptyList()
    @Synchronized fun reset(context:Context,expected:Row):Change? {
        if(!allowed(context))return null
        val prefs=prefs(context)
        val current=prefs.all[expected.key] ?: return null
        if(!HayTvSettingsDiagnosticsPolicy.canReset(expected,current))return null
        return if(prefs.edit().remove(expected.key).commit() && !prefs.contains(expected.key)) Change(expected.key,current) else null
    }
    @Synchronized fun undo(context:Context,change:Change):Boolean {
        if(!allowed(context))return false
        val prefs=prefs(context)
        if(!HayTvSettingsDiagnosticsPolicy.canUndo(change.key,change.previous,prefs.contains(change.key)))return false
        val editor=prefs.edit()
        when(val value=change.previous){
            is Int -> editor.putInt(change.key,value)
            is Float -> editor.putFloat(change.key,value)
            is String -> editor.putString(change.key,value)
            is Boolean -> editor.putBoolean(change.key,value)
            else -> return false
        }
        return editor.commit() && prefs.all[change.key]==change.previous
    }
}
