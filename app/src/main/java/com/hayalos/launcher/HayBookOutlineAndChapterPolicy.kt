package com.hayalos.launcher

import com.google.gson.JsonParser

/** Component v3 wire carries only real local page destinations, never executable actions. */
internal object HayBookPdfOutlinePolicy {
    const val MAX_ROWS=256
    const val MAX_WIRE_BYTES=192*1024
    const val MAX_DEPTH=12
    data class Entry(val title:String,val page:Int,val depth:Int)
    data class Outline(val pageCount:Int,val partial:Boolean,val skipped:Int,val entries:List<Entry>)
    fun decode(raw:String,actualPages:Int):Outline?=runCatching{
        if(actualPages !in 1..100_000||raw.isEmpty()||raw.length>MAX_WIRE_BYTES||raw.toByteArray(Charsets.UTF_8).size>MAX_WIRE_BYTES)return@runCatching null
        val root=JsonParser.parseString(raw).asJsonObject
        require(root.keySet()==setOf("version","pageCount","partial","skipped","entries"))
        fun exactInt(value:com.google.gson.JsonElement):Int {
            require(value.isJsonPrimitive&&value.asJsonPrimitive.isNumber&&value.asString.matches(Regex("0|[1-9][0-9]{0,8}")))
            return value.asInt
        }
        require(exactInt(root["version"])==1&&exactInt(root["pageCount"])==actualPages)
        require(root["partial"].isJsonPrimitive&&root["partial"].asJsonPrimitive.isBoolean)
        val skipped=exactInt(root["skipped"]);require(skipped in 0..2048)
        val array=root["entries"].asJsonArray;require(array.size()<=MAX_ROWS)
        val entries=array.map{element->
            val row=element.asJsonObject
            require(row.keySet()==setOf("title","page","depth")&&row["title"].isJsonPrimitive&&row["title"].asJsonPrimitive.isString)
            val title=row["title"].asString
            require(title==title.trim()&&title.length in 1..180&&title.none{it.isISOControl()||it in '\u202A'..'\u202E'||it in '\u2066'..'\u2069'})
            val page=exactInt(row["page"]);val depth=exactInt(row["depth"])
            require(page in 0 until actualPages&&depth in 0..MAX_DEPTH)
            Entry(title,page,depth)
        }
        Outline(actualPages,root["partial"].asBoolean,skipped,entries)
    }.getOrNull()
}

internal object HayBookMetadataChapterPolicy {
    const val MAX_ENTRIES=512
    data class Raw(val start:Long,val end:Long?,val title:String?,val hidden:Boolean)
    data class Chapter(val start:Long,val end:Long?,val title:String?)
    data class Result(val entries:List<Chapter>,val partial:Boolean)
    private fun safeTitle(raw:String?):String?=raw?.take(180)?.map{
        if(it.isISOControl()||it in '\u202A'..'\u202E'||it in '\u2066'..'\u2069')' ' else it
    }?.joinToString("")?.trim()?.takeIf{it.isNotBlank()}
    fun normalize(raw:List<Raw>,duration:Long,windowOffset:Long):Result {
        if(!HayBookAudioTimelinePolicy.duration(duration)||windowOffset !in 0..604_800_000L)return Result(emptyList(),false)
        val limited=raw.take(MAX_ENTRIES)
        val accepted=limited.mapNotNull{row->
            if(row.hidden||row.start<windowOffset)return@mapNotNull null
            val start=runCatching{Math.subtractExact(row.start,windowOffset)}.getOrNull()?:return@mapNotNull null
            if(start !in 0L until duration)return@mapNotNull null
            val end=row.end?.takeIf{it>=windowOffset}?.let{runCatching{Math.subtractExact(it,windowOffset)}.getOrNull()}
                ?.takeIf{it in (start+1)..duration}
            Chapter(start,end,safeTitle(row.title))
        }.distinct()
        val grouped=accepted.groupBy{it.start}
        // Conflicting entries at the same start are ambiguous; never invent a preferred name or range.
        val chapters=grouped.values.mapNotNull{it.singleOrNull()}.sortedBy{it.start}
        return Result(chapters,raw.size>MAX_ENTRIES||grouped.values.any{it.size>1})
    }
    /** Current is only asserted when genuine metadata defines its end. */
    fun current(entries:List<Chapter>,position:Long)=entries.singleOrNull{position>=it.start&&it.end?.let{end->position<end}==true}
    fun previous(entries:List<Chapter>,position:Long)=entries.lastOrNull{it.start<position}
    fun next(entries:List<Chapter>,position:Long)=entries.firstOrNull{it.start>position}
}
