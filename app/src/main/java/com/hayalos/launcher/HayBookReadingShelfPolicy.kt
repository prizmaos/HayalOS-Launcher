package com.hayalos.launcher

/** A measured local shelf snapshot; no estimated time for unmeasured or stale books. */
internal object HayBookReadingShelfPolicy {
    data class Snapshot(val page:Int,val total:Int,val fileBytes:Long,val modifiedMs:Long)
    private fun valid(s:Snapshot)=s.total in 2..100000 && s.page in 0 until s.total &&
        s.fileBytes>0 && s.modifiedMs>0
    fun encode(s:Snapshot):String? = if(valid(s)) "${s.page},${s.total},${s.fileBytes},${s.modifiedMs}" else null
    fun decode(raw:String?):Snapshot? {
        if(raw==null||raw.length>80)return null
        val fields=raw.split(',')
        if(fields.size!=4)return null
        val s=Snapshot(fields[0].toIntOrNull()?:return null,fields[1].toIntOrNull()?:return null,
            fields[2].toLongOrNull()?:return null,fields[3].toLongOrNull()?:return null)
        return s.takeIf { encode(it)==raw }
    }
    fun eta(snapshot:Snapshot,samples:List<Long>):Int? =
        if(!valid(snapshot)||snapshot.page>=snapshot.total-1)null
        else HayBookReadingPacePolicy.remainingMinutes(snapshot.page,snapshot.total,samples)
    fun rank(entries:List<Pair<String,Int?>>,limit:Int=12):List<Pair<String,Int>> =
        entries.mapNotNull { (id,minutes)->minutes?.takeIf { it>0&&id.isNotBlank() }?.let { id to it } }
            .distinctBy { it.first }.sortedWith(compareBy<Pair<String,Int>>{it.second}.thenBy{it.first}).take(limit.coerceIn(0,64))
}
