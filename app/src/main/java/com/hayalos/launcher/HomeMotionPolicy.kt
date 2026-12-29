package com.hayalos.launcher

/** Home decorations only: never alter focus target sizes or intercept directional keys. */
internal object HomeMotionPolicy{
    val strengths=listOf(0,4,8,12)
    val durations=listOf(120,200,320)
    val waveDelays=listOf(0,25,45)
    val hideSeconds=listOf(5,10,20)
    enum class Menu(val title:String){PINNED("Sabit"),MANUAL("Elle aç/kapat"),AUTO("Otomatik daralt")}
    data class Settings(
        val parallaxDp:Int=0,val wave:Boolean=false,val indicator:Boolean=false,
        val duration:Int=200,val neighborDelay:Int=25,val menu:Menu=Menu.PINNED,val hideAfter:Int=10,
        val dockMenu:Menu=Menu.PINNED,val dockHideAfter:Int=10,val railBoundary:Boolean=false
    ){
        fun valid()=parallaxDp in strengths&&duration in durations&&neighborDelay in waveDelays&&hideAfter in hideSeconds&&dockHideAfter in hideSeconds
    }
    data class Point(val x:Float,val y:Float)
    data class Span(val left:Float,val width:Float)

    fun focusPoint(x:Float,y:Float,left:Float,top:Float,width:Float,height:Float):Point{
        if(!listOf(x,y,left,top,width,height).all{it.isFinite()}||width<=0f||height<=0f)return Point(0f,0f)
        return Point(((x-left)/width*2f-1f).coerceIn(-1f,1f),((y-top)/height*2f-1f).coerceIn(-1f,1f))
    }
    /** Up to 2% of each layer's size: its 1.04 scale can cover the translated edge. */
    fun translation(point:Float,extentPx:Float,strengthPx:Float,depth:Float):Float{
        if(!listOf(point,extentPx,strengthPx,depth).all{it.isFinite()}||extentPx<=0f)return 0f
        return -point.coerceIn(-1f,1f)*strengthPx.coerceAtLeast(0f).coerceAtMost(extentPx*.02f)*depth.coerceIn(0f,1f)
    }
    fun neighborDistance(focusedIndex:Int,index:Int,count:Int):Int?{
        if(focusedIndex !in 0 until count||index !in 0 until count)return null
        val distance=kotlin.math.abs(focusedIndex-index)
        return distance.takeIf{it in 1..2}
    }
    fun waveScale(distance:Int?)=when(distance){1->.972f;2->.987f;else->1f}
    /** Actual LazyRow item span restricted to the visible viewport, no guessed widths. */
    fun indicatorSpan(left:Float,itemWidth:Float,viewport:Float):Span?{
        if(!listOf(left,itemWidth,viewport).all{it.isFinite()}||itemWidth<=0f||viewport<=0f)return null
        val start=(left+itemWidth*.16f).coerceIn(0f,viewport)
        val end=(left+itemWidth*.84f).coerceIn(0f,viewport)
        return if(end>start)Span(start,end-start)else null
    }
    /** Frame-clock pacing is a diagnostic, not rendered FPS. Two slow windows throttle; three healthy windows recover. */
    data class Budget(val throttled:Boolean=false,val slow:Int=0,val healthy:Int=0)
    fun budget(previous:Budget,lowMemory:Boolean,frameIntervalsMs:List<Long>,refreshHz:Float):Budget{
        if(lowMemory)return Budget(true,0,0)
        if(frameIntervalsMs.size<8||!refreshHz.isFinite()||refreshHz !in 24f..240f)return previous
        val limit=(1000f/refreshHz)*1.8f
        val slow=frameIntervalsMs.count{it>limit}*3>=frameIntervalsMs.size
        return if(slow){val n=(previous.slow+1).coerceAtMost(2);Budget(previous.throttled||n>=2,n,0)}
        else{val n=(previous.healthy+1).coerceAtMost(3);Budget(previous.throttled&&n<3,0,n)}
    }
    fun railEdge(index:Int,count:Int,first:Boolean)=index in 0 until count && (if(first)index==0 else index==count-1)
    fun canAutoHide(mode:Menu,active:Boolean,focusRegion:String?)=mode==Menu.AUTO&&active&&focusRegion=="body"
    fun encode(s:Settings)=listOf(s.parallaxDp,s.wave,s.indicator,s.duration,s.neighborDelay,s.menu.name,s.hideAfter,s.dockMenu.name,s.dockHideAfter,s.railBoundary).joinToString("|")
    fun decode(raw:String):Settings?=runCatching{
        val p=raw.split('|');require(p.size in setOf(7,10))
        Settings(p[0].toInt(),p[1].toBooleanStrict(),p[2].toBooleanStrict(),p[3].toInt(),p[4].toInt(),Menu.valueOf(p[5]),p[6].toInt(),
            if(p.size==10)Menu.valueOf(p[7])else Menu.PINNED,if(p.size==10)p[8].toInt()else 10,if(p.size==10)p[9].toBooleanStrict()else false).takeIf{it.valid()}
    }.getOrNull()
}
