package com.hayalos.launcher

import android.app.ActivityManager
import android.content.Context
import android.media.MediaCodecList
import android.os.Build
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

internal object HayTvMultiBudgetPolicy{
    data class Budget(val ramMiB:Long?,val lowRam:Boolean,val reportedInstances:Int?,val limit:Int)
    fun budget(ramMiB:Long?,lowRam:Boolean,reportedInstances:Int?):Budget{
        val ramLimit=when{
            lowRam->1
            ramMiB==null->2
            ramMiB<1536->1
            ramMiB<3072->2
            ramMiB<5120->3
            else->4
        }
        val reported=reportedInstances?.takeIf{it>0}?.coerceAtMost(4)
        return Budget(ramMiB,lowRam,reportedInstances,minOf(ramLimit,reported?:2).coerceIn(1,4))
    }
    /** The selected/focused tile has priority; inactive decoders are not created. */
    fun activeSlots(visible:List<Int>,focused:Int,occupied:Set<Int>,limit:Int,foreground:Boolean):Set<Int>{
        if(!foreground)return emptySet()
        val present=visible.distinct().filter{it in occupied&&it in 0..3}
        return (listOf(focused).filter{it in present}+present.filterNot{it==focused}).take(limit.coerceIn(1,4)).toSet()
    }
}
@Composable internal fun rememberHayTvMultiBudget(context:Context):HayTvMultiBudgetPolicy.Budget{
    var budget by remember(context){mutableStateOf(HayTvMultiBudgetPolicy.budget(null,true,null))}
    LaunchedEffect(context){
        budget=withContext(Dispatchers.IO){
            val manager=context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val memory=runCatching{ActivityManager.MemoryInfo().also{manager?.getMemoryInfo(it)}.totalMem/1024/1024}
                .getOrNull()?.takeIf{it>0L}
            val low=manager?.isLowRamDevice?:true
            val reported=runCatching{
                val matching=MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filter{info->
                    !info.isEncoder&&(if(Build.VERSION.SDK_INT>=29)info.isHardwareAccelerated else
                        !info.name.lowercase(Locale.ROOT).let{it.startsWith("omx.google.")||it.startsWith("c2.android.")||it.startsWith("c2.google.")})
                }
                // Reported per-codec concurrent capacity, not a guarantee for arbitrary resolutions or DRM.
                listOf("video/avc","video/hevc").mapNotNull{type->
                    matching.filter{it.supportedTypes.any{t->t.equals(type,true)}}.mapNotNull{info->
                        runCatching{info.getCapabilitiesForType(type).maxSupportedInstances}.getOrNull()?.takeIf{it>0}
                    }.maxOrNull()
                }.minOrNull()
            }.getOrNull()
            HayTvMultiBudgetPolicy.budget(memory,low,reported)
        }
    }
    return budget
}
