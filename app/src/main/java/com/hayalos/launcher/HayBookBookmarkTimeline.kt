package com.hayalos.launcher

import java.util.Locale

/** A local reading-position timeline. It never fabricates dates or modifies saved locators. */
internal object HayBookBookmarkTimeline {
    private const val PAGE_SIZE=6
    internal data class Slice<T>(val items:List<T>,val index:Int,val pages:Int)

    fun valid(position:HayBookPosition,audio:Boolean,total:Int):Boolean =
        if(audio)position.audio>=0L else position.page in 0 until total && position.offset>=0

    fun ordered(positions:List<HayBookPosition>,audio:Boolean,total:Int):List<HayBookPosition> =
        positions.sortedWith(compareBy<HayBookPosition>{ !valid(it,audio,total) }
            .thenBy{if(audio)it.audio else it.page.toLong()}.thenBy{if(audio)0 else it.offset})

    fun <T> slice(positions:List<T>,requested:Int):Slice<T> {
        val pages=(positions.size/PAGE_SIZE+if(positions.size%PAGE_SIZE==0)0 else 1).coerceAtLeast(1)
        val index=requested.coerceIn(0,pages-1)
        return Slice(positions.drop(index*PAGE_SIZE).take(PAGE_SIZE),index,pages)
    }

    fun progress(position:HayBookPosition,total:Int):Float =
        if(total<=1)0f else (position.page.coerceIn(0,total-1).toFloat()/(total-1)).coerceIn(0f,1f)

    fun preview(text:String,offset:Int):String {
        if(offset !in text.indices)return ""
        val end=offset+minOf(240,text.length-offset)
        val start=if(offset>0&&text[offset].isLowSurrogate()&&text[offset-1].isHighSurrogate())offset-1 else offset
        val normalized=text.substring(start,end).replace(Regex("\\s+")," ").trim()
        val limit=normalized.take(120).trimEnd().trimEnd { it.isHighSurrogate() }
        return if(normalized.length>120||end<text.length) limit+"…" else limit
    }

    fun audioLabel(milliseconds:Long):String {
        val seconds=milliseconds.coerceAtLeast(0L)/1000L
        val hours=seconds/3600L
        return if(hours>0)String.format(Locale.ROOT,"%d:%02d:%02d",hours,(seconds/60)%60,seconds%60)
        else String.format(Locale.ROOT,"%02d:%02d",seconds/60,seconds%60)
    }
}
