package com.hayalos.launcher

/** Bounded, format-independent navigation of a preview without modifying the saved anchor. */
internal object HayBookReaderNavigationPolicy{
    private const val MAX_PAGES=100000
    fun valid(page:Int,total:Int)=total in 1..MAX_PAGES&&page in 0 until total
    fun step(page:Int,total:Int,delta:Int):Int?{
        if(!valid(page,total)||delta !in listOf(-10,-1,1,10))return null
        return (page+delta).takeIf{valid(it,total)}
    }
    fun oneBased(raw:String,total:Int):Int?{
        if(raw.isEmpty()||raw.length>6||raw.any{it !in '0'..'9'})return null
        val number=raw.toIntOrNull()?:return null
        return (number-1).takeIf{valid(it,total)}
    }
    /** Keep exact text; prefer a nearby paragraph or space and never split a surrogate pair. */
    fun parts(text:String,max:Int=2400):List<String>{
        require(max in 16..4800)
        if(text.isEmpty())return emptyList()
        val result=ArrayList<String>()
        var start=0
        while(start<text.length){
            var end=minOf(start+max,text.length)
            if(end<text.length){
                val minimum=start+max/2
                val newline=text.lastIndexOf('\n',end-1)
                val space=text.lastIndexOf(' ',end-1)
                if(newline>=minimum)end=newline+1
                else if(space>=minimum)end=space+1
                if(end<text.length&&Character.isHighSurrogate(text[end-1])&&Character.isLowSurrogate(text[end]))end--
            }
            result+=text.substring(start,end)
            start=end
        }
        return result
    }
}

/** Duration values come from the actual local media player; never invent chapter boundaries. */
internal object HayBookAudioTimelinePolicy{
    val speeds=listOf(.75f,1f,1.25f,1.5f,1.75f,2f)
    val percent=listOf(0,25,50,75,90)
    private const val MAX_MS=604800000L // 7 days; bounded UI input.
    fun duration(value:Long)=value in 1..MAX_MS
    fun clock(value:Long):String{
        if(value<0)return "—"
        val sec=value/1000
        val h=sec/3600;val m=(sec/60)%60;val s=sec%60
        return if(h>0)java.lang.String.format(java.util.Locale.ROOT,"%d:%02d:%02d",h,m,s)
        else java.lang.String.format(java.util.Locale.ROOT,"%d:%02d",m,s)
    }
    fun relative(position:Long,delta:Long,total:Long):Long?{
        if(!duration(total)||position !in 0..total||delta !in listOf(-60000L,-15000L,15000L,60000L))return null
        return (position+delta).coerceIn(0,total)
    }
    fun percent(total:Long,value:Int):Long?=if(duration(total)&&value in percent)total*value/100L else null
    fun parse(raw:String,total:Long):Long?{
        if(!duration(total)||raw.length !in 1..11||raw.any{it !in '0'..'9'&&it!=':'})return null
        val fields=raw.split(':')
        if(fields.size !in 2..3||fields.any{it.isEmpty()})return null
        val numbers=fields.map{it.toLongOrNull()?:return null}
        val values=if(numbers.size==2)listOf(0L,numbers[0],numbers[1])else numbers
        if(values[1] !in 0..59||values[2] !in 0..59||values[0] !in 0..168)return null
        val target=(values[0]*3600+values[1]*60+values[2])*1000L
        return target.takeIf{it<=total}
    }
}
