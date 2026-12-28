package com.hayalos.launcher

import android.content.Context

/** Independent recording timeout. Default preserves existing HLS and direct download behavior. */
internal object HayTvRecordingNetworkPolicy{
    val options=listOf(0,-1,10,20,30,60)
    data class Timeout(val connectMs:Int,val readMs:Int)
    fun label(mode:Int)=when(mode){-1->"Kaynağa göre";in options.filter{it>0}->"$mode sn";else->"Varsayılan"}
    fun resolve(mode:Int,sourceSeconds:Int?,direct:Boolean):Timeout{
        val seconds=when{
            mode==-1->sourceSeconds?.coerceIn(5,60)
            mode in options&&mode>0->mode
            else->null
        }
        return seconds?.let{Timeout(it*1000,it*1000)}?:if(direct)Timeout(10_000,15_000)else Timeout(8_000,8_000)
    }
}
internal object HayTvRecordingNetworkPrefs{
    private const val KEY="recording_network_timeout_mode"
    private fun prefs(context:Context)=context.getSharedPreferences("haytv_player",Context.MODE_PRIVATE)
    fun read(context:Context)=runCatching{prefs(context).getInt(KEY,0).takeIf{it in HayTvRecordingNetworkPolicy.options}}.getOrNull()?:0
    @Synchronized fun change(context:Context,expected:Int,next:Int):Boolean{
        if(!canManageHayTvSources(context)||next !in HayTvRecordingNetworkPolicy.options||read(context)!=expected)return false
        return prefs(context).edit().putInt(KEY,next).commit()&&read(context)==next
    }
}
