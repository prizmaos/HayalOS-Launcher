package com.hayalos.launcher

/** Explicitly saved numeric practice summaries only. No text, audio, title or file identity. */
internal object HayBookReadAloudHistoryPolicy {
    const val MAX_RECORDS=20
    const val MAX_BYTES=4096
    private const val HEADER="HAYBOOK_PRACTICE_SUMMARY_V1"
    data class Record(val id:String,val savedAt:Long,val result:HayBookReadAloudPolicy.Result)
    private val idPattern=Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")
    fun validResult(r:HayBookReadAloudPolicy.Result):Boolean =
        r.targetWords in 3..24&&r.heardWords in 1..60&&
            r.edits in kotlin.math.abs(r.targetWords-r.heardWords)..maxOf(r.targetWords,r.heardWords)&&
            r.agreement==((r.targetWords-r.edits).coerceAtLeast(0)*100/r.targetWords)
    fun valid(r:Record)=idPattern.matches(r.id)&&r.savedAt>0&&validResult(r.result)
    fun validList(records:List<Record>)=records.size<=MAX_RECORDS&&records.all(::valid)&&records.map{it.id}.distinct().size==records.size
    fun add(current:List<Record>,record:Record):List<Record>? =
        if(validList(current)&&valid(record)&&current.size<MAX_RECORDS&&current.none{it.id==record.id})listOf(record)+current else null
    fun remove(current:List<Record>,id:String):List<Record>? =
        if(validList(current)&&current.count{it.id==id}==1)current.filterNot{it.id==id} else null
    fun encode(records:List<Record>):String? {
        if(!validList(records))return null
        return buildString{
            append(HEADER).append('\n')
            records.forEach{row->
                val r=row.result
                append(row.id).append('|').append(row.savedAt).append('|').append(r.targetWords).append('|')
                    .append(r.heardWords).append('|').append(r.edits).append('|').append(r.agreement).append('\n')
            }
        }.takeIf{it.length<=MAX_BYTES}
    }
    fun decode(raw:String):List<Record>?{
        if(raw.length>MAX_BYTES||raw.any{it!='\n'&&(it.code !in 32..126)}||!raw.endsWith("\n"))return null
        val lines=raw.dropLast(1).split('\n')
        if(lines.firstOrNull()!=HEADER||lines.size>MAX_RECORDS+1)return null
        val decoded=lines.drop(1).map{line->
            val fields=line.split('|')
            if(fields.size!=6||fields.drop(1).any{it.isEmpty()||it.any{ch->ch !in '0'..'9'}})return null
            val savedAt=fields[1].toLongOrNull()?:return null
            val target=fields[2].toIntOrNull()?:return null
            val heard=fields[3].toIntOrNull()?:return null
            val edits=fields[4].toIntOrNull()?:return null
            val agreement=fields[5].toIntOrNull()?:return null
            Record(fields[0],savedAt,HayBookReadAloudPolicy.Result(target,heard,edits,agreement))
        }
        return decoded.takeIf(::validList)
    }
}
