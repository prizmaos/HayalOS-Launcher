package com.hayalos.launcher

import java.text.BreakIterator
import java.util.Locale

/** Visual range only. Playback resume always keeps the exact underlying offset. */
internal object HayBookCursorPolicy{
    data class Range(val start:Int,val end:Int)
    enum class Mode(val label:String){
        ENGINE("Anlık"),LINE("Satır"),SENTENCE("Cümle");
        fun next()=entries[(ordinal+1)%entries.size]
    }
    fun key(profile:String):String?=if(profile in setOf("MAIN","CHILD"))"cursorMode.$profile" else null
    fun parse(raw:String?)=Mode.entries.firstOrNull{it.name==raw}?:Mode.ENGINE
    private fun boundary(text:String,i:Int)=i in 0..text.length && !(i>0&&i<text.length&&text[i].isLowSurrogate()&&text[i-1].isHighSurrogate())
    fun validEngineRange(text:String,start:Int,end:Int,chunkEnd:Int)=
        start>=0&&end>start&&end<=chunkEnd&&chunkEnd<=text.length&&boundary(text,start)&&boundary(text,end)

    fun range(text:String,offset:Int,reportedEnd:Int,mode:Mode,lineStarts:List<Int>,language:String):Range?{
        if(offset !in text.indices)return null
        val start=if(boundary(text,offset))offset else offset-1
        val engine=if(validEngineRange(text,start,reportedEnd,text.length))Range(start,reportedEnd)
            else Range(start,(start+Character.charCount(text.codePointAt(start))).coerceAtMost(text.length))
        return when(mode){
            Mode.ENGINE->engine
            Mode.LINE->{
                val lines=lineStarts.asSequence().filter{it in text.indices&&boundary(text,it)}.distinct().sorted().toList()
                val line=lines.indexOfLast{it<=start}
                if(line<0)engine else Range(lines[line],lines.getOrNull(line+1)?:text.length)
            }
            Mode.SENTENCE->runCatching{
                val iterator=BreakIterator.getSentenceInstance(Locale.forLanguageTag(language)).apply{setText(text)}
                var from=if(iterator.isBoundary(start))start else iterator.preceding(start)
                var to=iterator.following(start)
                if(from==BreakIterator.DONE||to==BreakIterator.DONE)return@runCatching engine
                while(from<start&&text[from].isWhitespace())from++
                while(to>start+1&&text[to-1].isWhitespace())to--
                if(from<=start&&to>start&&boundary(text,from)&&boundary(text,to))Range(from,to)else engine
            }.getOrDefault(engine)
        }
    }
}
