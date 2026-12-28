package com.hayalos.launcher

internal object HayCastPhotoPolicy {
    const val MAX_PHOTOS=30
    val durations=listOf(3,5,10,15)
    fun prune(queue:List<String>,available:Set<String>)=queue.filter{it in available}.distinct().take(MAX_PHOTOS)
    fun toggle(queue:List<String>,available:Set<String>,id:String):List<String>{
        val current=prune(queue,available)
        if(id !in available)return current
        return if(id in current)current-id else if(current.size<MAX_PHOTOS)current+id else current
    }
    fun move(queue:List<String>,id:String,delta:Int):List<String>{
        if(delta !in setOf(-1,1))return queue
        val i=queue.indexOf(id);val next=i+delta
        if(i<0||next !in queue.indices)return queue
        return queue.toMutableList().also{it.removeAt(i);it.add(next,id)}
    }
    fun nextIndex(size:Int,index:Int,delta:Int,loop:Boolean):Int?{
        if(size<=0||index !in 0 until size||delta !in setOf(-1,1))return null
        val next=index+delta
        return if(next in 0 until size)next else if(loop&&size>1)(next+size)%size else null
    }
}
