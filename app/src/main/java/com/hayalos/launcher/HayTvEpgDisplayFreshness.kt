package com.hayalos.launcher

/** A displayed stale/cached guide is informative only, never a scheduling authority. */
internal object HayTvEpgDisplayFreshness {
    const val CACHE_AGE_MS=15L*60_000L
    fun fresh(report:HayTvGuideReport?,now:Long,refreshing:Boolean):Boolean=
        report!=null&&!refreshing&&report.fresh&&report.fetchedAt in 1L..now&&
            now-report.fetchedAt<=CACHE_AGE_MS&&report.programs.any{it.endMillis>now&&it.endMillis>it.startMillis}
    fun cacheKey(catalogKey:String,profile:String,fallback:Boolean)=catalogKey+"|"+profile+"|"+fallback
}
