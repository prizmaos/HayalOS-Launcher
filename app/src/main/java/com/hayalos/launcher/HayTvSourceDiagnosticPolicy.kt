package com.hayalos.launcher

import java.util.Locale

/** Construct a diagnostic report from fixed fields only; never serialize a source, URL or media item. */
internal object HayTvSourceDiagnosticPolicy{
    private val types=setOf("m3u","url","hls","dash","rtsp","txt","xtream","stalker","file","json","archive","nexus","radio-browser","open-films","enigma2","tvheadend","stremio")
    private const val MAX_COUNT=10_000_000L
    private fun time(value:Long,now:Long)=value>0&&value<=now
    private fun count(value:Long)=value in 0..MAX_COUNT
    fun report(sourceType:String,now:Long,summary:HayTvSourceCatalogSummary?,history:List<SourceProbeCheck>,frame:HayTvFrameSample?):String{
        val type=sourceType.lowercase(Locale.ROOT).takeIf{it in types}?:"other"
        val catalog=summary?.takeIf{time(it.indexedAt,now)&&listOf(it.tv,it.radio,it.movies,it.series).all(::count)}
        val delta=catalog?.delta?.takeIf{
            time(it.checkedAt,now)&&listOf(it.added,it.removed,it.changed,it.previousCount,it.currentCount).all(::count)&&
                it.previousCount+it.added-it.removed==it.currentCount
        }
        val automatic=summary?.takeIf{time(it.automaticCheckAt,now)}
        val rows=HayTvSourceProbeHistory.normalize(history,now).filter{(it.result as? SourceProbeResult.Reachable)?.elapsedMs?.let{ms->ms in 0..120_000}?:true}
        val sample=frame?.takeIf{it.valid(now)}
        return buildString{
            append("{\n  \"schema\":1,\n  \"source_type\":\"").append(type).append("\",\n")
            append("  \"captured_at_ms\":").append(now.coerceAtLeast(0)).append(",\n")
            append("  \"catalog\":")
            if(catalog==null)append("null")else append("{\"tv\":${catalog.tv},\"radio\":${catalog.radio},\"movies\":${catalog.movies},\"series\":${catalog.series},\"indexed_at_ms\":${catalog.indexedAt}}")
            append(",\n  \"automatic_check\":")
            if(automatic==null)append("null")else append("{\"checked_at_ms\":${automatic.automaticCheckAt},\"succeeded\":${automatic.automaticCheckSucceeded}}")
            append(",\n  \"catalog_delta\":")
            if(delta==null)append("null")else append("{\"checked_at_ms\":${delta.checkedAt},\"added\":${delta.added},\"removed\":${delta.removed},\"changed\":${delta.changed},\"previous_count\":${delta.previousCount},\"current_count\":${delta.currentCount},\"partial\":${delta.partial}}")
            append(",\n  \"tcp_checks\":[")
            rows.forEachIndexed{i,row->
                if(i>0)append(",")
                val state=when(row.result){
                    is SourceProbeResult.Reachable->"reachable"
                    SourceProbeResult.Unreachable->"unreachable"
                    SourceProbeResult.NotApplicable->"not_applicable"
                }
                append("{\"checked_at_ms\":${row.checkedAt},\"tcp_status\":\"$state\"")
                (row.result as? SourceProbeResult.Reachable)?.let{append(",\"elapsed_ms\":${it.elapsedMs}")}
                append("}")
            }
            append("],\n  \"first_frame\":")
            if(sample==null)append("null")else append("{\"checked_at_ms\":${sample.checkedAt},\"elapsed_ms\":${sample.elapsedMs}}")
            append("\n}\n")
        }
    }
}
