package com.hayalos.launcher

import com.hayalos.launcher.HayTvSceneBookmarkPolicy.Bookmark
import com.hayalos.launcher.HayTvSceneBookmarkPolicy.Playback
import kotlin.math.abs

/** Local time-based EDL scene markers only. No cut, mute, commercial skip or frame-rate guessing. */
internal object HayTvSceneEdlPolicy {
    const val MAX_BYTES=64*1024
    private const val MAX_LINES=1024
    data class Parsed(val positions:List<Long>,val ignored:Int,val invalid:Int)
    data class Review(val captured:Playback,val expected:List<Bookmark>,val marks:List<Bookmark>,
        val ignored:Int,val invalid:Int,val duplicates:Int,val outside:Int,val capacity:Int)

    private fun timeMs(raw:String):Long? {
        val fields=raw.split(':')
        if(fields.size !in 1..3)return null
        val last=fields.last()
        if(!Regex("""[0-9]{1,7}(?:\.[0-9]{1,3})?""").matches(last))return null
        val seconds=last.substringBefore('.').toLongOrNull()?:return null
        val millis=last.substringAfter('.',"").padEnd(3,'0').toLongOrNull()?:return null
        if(fields.size>1&&seconds>=60)return null
        var total=seconds
        var multiplier=60L
        for(part in fields.dropLast(1).asReversed()){
            if(!Regex("[0-9]{1,7}").matches(part))return null
            val n=part.toLongOrNull()?:return null
            if(fields.size==3&&multiplier==60L&&n>=60L)return null
            total+=n*multiplier;multiplier*=60
        }
        val result=total*1000+millis
        return result.takeIf{it in 0..HayTvSceneBookmarkPolicy.MAX_DURATION}
    }

    fun parse(text:String):Parsed?{
        if(text.length>MAX_BYTES||text.toByteArray(Charsets.UTF_8).size>MAX_BYTES)return null
        val lines=text.removePrefix("\uFEFF").lineSequence().take(MAX_LINES+1).toList()
        if(lines.size>MAX_LINES)return null
        val positions=mutableListOf<Long>();var ignored=0;var invalid=0
        for(raw in lines){
            val line=raw.trim()
            if(line.isEmpty()||line.startsWith("# ")||line=="#"||line.startsWith(";")||line.startsWith("//"))continue
            if(line.length>256){invalid++;continue}
            val parts=line.split(Regex("\\s+"))
            if(parts.size !in 2..3){invalid++;continue}
            when(parts.last()){
                "0","1","3"->{ignored++;continue}
                "2"->{
                    val start=timeMs(parts[0]);val end=if(parts.size==3)timeMs(parts[1])else start
                    if(start==null||end==null||start>end){invalid++;continue}
                    positions.add(end)
                }
                else->invalid++
            }
        }
        return Parsed(positions,ignored,invalid)
    }

    fun review(parsed:Parsed,captured:Playback,current:Playback,existing:List<Bookmark>):Review?{
        val policy=HayTvSceneBookmarkPolicy
        if(captured.scope!=current.scope||!captured.valid()||!current.valid()||
            policy.create(captured.copy(positionMs=0),current,"")==null||
            existing.any{!it.valid()||it.mediaKey!=captured.scope.mediaKey}||
            existing.indices.any{i->!policy.canAdd(existing.take(i),existing[i])})return null
        if(parsed.positions.size>MAX_LINES)return null
        val marks=mutableListOf<Bookmark>()
        var duplicates=0;var outside=0;var capacity=0
        for(position in parsed.positions.sorted()){
            val mark=policy.create(captured.copy(positionMs=position),current,"EDL sahnesi")
            if(mark==null){outside++;continue}
            if((existing+marks).any{abs(it.positionMs-position)<1000}){duplicates++;continue}
            if(!policy.canAdd(existing+marks,mark)){capacity++;continue}
            marks.add(mark)
        }
        return Review(captured,existing.sortedBy{it.positionMs},marks,parsed.ignored,parsed.invalid,duplicates,outside,capacity)
    }
}
