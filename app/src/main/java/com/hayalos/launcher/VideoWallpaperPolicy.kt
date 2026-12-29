package com.hayalos.launcher

/** Bounded, local-only material, independently of network/streaming wallpaper support. */
internal object VideoWallpaperPolicy {
    const val MAX_BYTES=64L*1024*1024
    const val MAX_DURATION_MS=60_000L
    fun acceptable(bytes:Long,duration:Long,width:Int,height:Int):Boolean =
        bytes in 1..MAX_BYTES && duration in 1..MAX_DURATION_MS &&
            width in 1..1920 && height in 1..1920 && width.toLong()*height<=1920L*1080
    fun allowedName(name:String?)=name?.matches(Regex("[a-f0-9]{32}\\.video"))==true
    fun eligible(foreground:Boolean,motion:Boolean,owner:Boolean,memory:Boolean)=foreground&&motion&&owner&&!memory

    enum class Fit(val label:String){CROP("Ekranı doldur"),FIT("Tam görüntü")}
    data class Clip(val startMs:Long,val endMs:Long,val rotation:Int=0,val loop:Boolean=true,val fit:Fit=Fit.CROP){
        fun valid(duration:Long)=duration in 1..MAX_DURATION_MS&&startMs>=0&&endMs<=duration&&
            endMs-startMs>=minOf(1000L,duration)&&rotation in setOf(0,90,180,270)
    }
    data class Record(val filename:String,val durationMs:Long,val clip:Clip)
    fun full(duration:Long)=Clip(0,duration)
    fun encode(record:Record):String?=if(allowedName(record.filename)&&record.clip.valid(record.durationMs))
        listOf(record.filename,record.durationMs,record.clip.startMs,record.clip.endMs,record.clip.rotation,record.clip.loop,record.clip.fit.name).joinToString("|")
        else null
    fun decode(raw:String):Record?=runCatching{
        val p=raw.split('|');require(p.size==7)
        Record(p[0],p[1].toLong(),Clip(p[2].toLong(),p[3].toLong(),p[4].toInt(),p[5].toBooleanStrict(),Fit.valueOf(p[6])))
            .takeIf{encode(it)==raw}
    }.getOrNull()
    fun stepStart(clip:Clip,duration:Long,delta:Long)=clip.copy(startMs=(clip.startMs+delta.coerceIn(-1000L,1000L)).coerceIn(0L,clip.endMs-minOf(duration,1000L)))
    fun stepEnd(clip:Clip,duration:Long,delta:Long)=clip.copy(endMs=(clip.endMs+delta.coerceIn(-1000L,1000L)).coerceIn(clip.startMs+minOf(duration,1000L),duration))
    data class Transform(val scaleX:Float,val scaleY:Float,val rotation:Int)
    fun transform(sourceAspect:Float,width:Float,height:Float,rotation:Int,fit:Fit):Transform?{
        if(!sourceAspect.isFinite()||!width.isFinite()||!height.isFinite()||sourceAspect<=0f||width<=0f||height<=0f||rotation !in setOf(0,90,180,270))return null
        val quarter=rotation==90||rotation==270
        val aspect=if(quarter)1f/sourceAspect else sourceAspect
        val target=width/height
        val displayWidth:Float
        val displayHeight:Float
        if((aspect>=target&&fit==Fit.CROP)||(aspect<target&&fit==Fit.FIT)){
            displayHeight=height;displayWidth=height*aspect
        }else{displayWidth=width;displayHeight=width/aspect}
        return Transform((if(quarter)displayHeight else displayWidth)/width,(if(quarter)displayWidth else displayHeight)/height,rotation)
            .takeIf{it.scaleX.isFinite()&&it.scaleY.isFinite()&&it.scaleX>0&&it.scaleY>0}
    }
}
