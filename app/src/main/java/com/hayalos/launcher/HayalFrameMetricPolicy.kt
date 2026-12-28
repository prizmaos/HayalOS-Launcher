package com.hayalos.launcher

/** Bounded, measured Window frame durations; callback losses are not claimed as dropped display frames. */
internal object HayalFrameMetricPolicy {
    const val MAX_SAMPLES=600
    data class Result(val count:Int,val p50Ms:Double?,val p95Ms:Double?,val missedCallbacks:Long,val capped:Boolean)
    class Collector {
        private val durations=mutableListOf<Long>()
        private var missed=0L
        private var capped=false
        private var closed=false
        @Synchronized fun add(nanos:Long,firstDraw:Boolean,droppedCallbacks:Int){
            if(closed)return
            missed=(missed+droppedCallbacks.coerceAtLeast(0).toLong()).coerceAtMost(1_000_000L)
            if(firstDraw||nanos !in 1..5_000_000_000L)return
            if(durations.size>=MAX_SAMPLES){capped=true;return}
            durations+=nanos
        }
        @Synchronized fun snapshot():Result{
            val sorted=durations.sorted()
            fun percentile(p:Int):Double?=if(sorted.size<5)null else sorted[((sorted.size*p+99)/100-1).coerceIn(0,sorted.lastIndex)]/1_000_000.0
            return Result(sorted.size,percentile(50),percentile(95),missed,capped)
        }
        @Synchronized fun finish():Result{closed=true;return snapshot()}
    }
}
