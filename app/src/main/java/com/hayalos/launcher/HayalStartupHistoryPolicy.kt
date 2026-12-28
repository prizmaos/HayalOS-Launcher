package com.hayalos.launcher

internal object HayalStartupHistoryPolicy {
    const val RETENTION_MS=30L*24*60*60*1000
    enum class Kind(val label:String){PROCESS_FIRST("Süreçte ilk Activity"),ACTIVITY_LATER("Sonraki Activity oluşumu")}
    data class Sample(val at:Long,val durationMs:Long,val kind:Kind)
    data class Summary(val p50Ms:Long,val p95Ms:Long)
    fun bounded(items:List<Sample>,now:Long)=items.filter{it.at in 1..now&&now-it.at<=RETENTION_MS&&it.durationMs in 1..60_000L}
        .distinct().sortedByDescending{it.at}.take(30)
    fun summary(items:List<Sample>):Summary?{
        val sorted=items.map{it.durationMs}.filter{it in 1..60_000L}.sorted()
        if(sorted.size<5)return null
        fun percentage(p:Int)=sorted[((sorted.size*p+99)/100-1).coerceIn(0,sorted.lastIndex)]
        return Summary(percentage(50),percentage(95))
    }
}
