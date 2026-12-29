package com.hayalos.launcher

import java.security.MessageDigest

/** Real completed media-load samples only; TCP probe latency is not throughput. */
internal object HayTvInitialQualityPolicy {
    const val MAX_AGE_MS=24L*60*60*1000
    const val MAX_ROWS=16
    const val MAX_SOURCES=64
    const val WINDOW_MS=12_000L
    enum class Network { ETHERNET,WIFI,CELLULAR }
    data class Sample(val time:Long,val bytes:Long,val durationMs:Long,val bitsPerSecond:Long)
    data class Hint(val maxVideoBitrate:Int,val count:Int)
    fun key(sourceId:String,type:String,address:String,network:Network):String{
        val value="${sourceId.length}:$sourceId${type.length}:$type${address.length}:$address:${network.name}"
        return MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8)).joinToString(""){"%02x".format(it.toInt() and 255)}
    }
    fun sample(time:Long,bytes:Long,durationMs:Long):Sample?{
        if(time<=0||bytes !in 128_000L..64_000_000L||durationMs !in 250L..30_000L)return null
        val rate=bytes*8_000L/durationMs
        return if(rate in 128_000L..250_000_000L)Sample(time,bytes,durationMs,rate)else null
    }
    fun normalize(rows:List<Sample>,now:Long):List<Sample>{
        val result=mutableListOf<Sample>()
        for(row in rows.sortedByDescending{it.time}){
            if(row.time>now||row.time<=0||now-row.time>MAX_AGE_MS||sample(row.time,row.bytes,row.durationMs)!=row)continue
            if(result.lastOrNull()?.let{it.time-row.time<2_000L}==true)continue
            result.add(row);if(result.size>=MAX_ROWS)break
        }
        return result
    }
    fun hint(rows:List<Sample>,now:Long):Hint?{
        val valid=normalize(rows,now)
        if(valid.size<4||valid.first().time-valid.last().time<9_000L)return null
        val rates=valid.map{it.bitsPerSecond}.sorted()
        val lower=rates[(rates.size-1)/4]
        val ceiling=minOf(12_000_000L,lower*65/100)
        if(ceiling<80_000)return null
        return Hint(ceiling.toInt(),valid.size)
    }
    fun applyHint(hint:Int,currentMax:Int,highest:Boolean,manual:Boolean):Int?=
        hint.takeIf{it>0&&it<currentMax&&!highest&&!manual}
    fun encode(rows:List<Sample>)=rows.take(MAX_ROWS).joinToString("\n"){"${it.time}|${it.bytes}|${it.durationMs}"}
    fun decode(raw:String,now:Long):List<Sample>{
        if(raw.length>2048)return emptyList()
        return normalize(raw.lineSequence().mapNotNull{line->
            val p=line.split('|');if(p.size!=3)return@mapNotNull null
            sample(p[0].toLongOrNull()?:return@mapNotNull null,p[1].toLongOrNull()?:return@mapNotNull null,p[2].toLongOrNull()?:return@mapNotNull null)
        }.toList(),now)
    }
}
