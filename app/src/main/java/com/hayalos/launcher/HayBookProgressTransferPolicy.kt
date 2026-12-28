package com.hayalos.launcher

/** Exact same edition only; new annotations, never deletion or an implicit position replacement. */
internal object HayBookProgressTransferPolicy {
    const val MAX_MARKS=2000
    const val MAX_NOTES=1000
    const val MAX_BYTES=4_000_000
    data class Snapshot(val digest:String,val total:Int,val position:HayBookPosition,
        val marks:List<HayBookPosition>,val notes:List<HayBookNote>)

    fun valid(snapshot:Snapshot):Boolean {
        fun positionValid(p:HayBookPosition)=p.page in 0 until snapshot.total&&p.offset in 0..12_000_000&&p.audio==0L
        return snapshot.digest.matches(Regex("[a-f0-9]{64}"))&&snapshot.total in 1..100000&&positionValid(snapshot.position)&&
            snapshot.marks.size<=MAX_MARKS&&snapshot.marks.all(::positionValid)&&
            snapshot.notes.size<=MAX_NOTES&&snapshot.notes.all{it.page in 0 until snapshot.total&&it.offset in 0..12_000_000&&it.text.length in 1..2000&&it.text.isNotBlank()}&&
            snapshot.notes.sumOf{it.text.toByteArray(Charsets.UTF_8).size.toLong()}<=MAX_BYTES
    }

    fun merge(local:Snapshot,incoming:Snapshot,useIncomingPosition:Boolean):Snapshot?{
        if(!valid(local)||!valid(incoming)||local.digest!=incoming.digest||local.total!=incoming.total)return null
        val next=local.copy(position=if(useIncomingPosition)incoming.position else local.position,
            marks=local.marks+incoming.marks.filterNot{it in local.marks}.distinct(),notes=local.notes+incoming.notes.filterNot{it in local.notes}.distinct())
        return next.takeIf(::valid)
    }
}
