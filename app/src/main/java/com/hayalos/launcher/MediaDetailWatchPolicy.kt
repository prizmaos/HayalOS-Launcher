package com.hayalos.launcher

internal object MediaDetailWatchPolicy{
    fun progressPercent(position:Long,duration:Long):Int?{
        if(position<=10_000||duration<=30_000||position>duration)return null
        val percent=(position.toDouble()/duration*100).toInt().coerceIn(0,100)
        return percent.takeIf{it>0}
    }
    fun badge(position:Long,duration:Long):String?{
        val percent=progressPercent(position,duration)?:return null
        return if(percent>=95)"Sonuna yakın • %$percent" else "İzleme • %$percent"
    }
}
