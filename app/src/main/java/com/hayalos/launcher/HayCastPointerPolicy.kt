package com.hayalos.launcher

/** Pointer movement is visual only; no click or input action is encoded here. */
internal object HayCastPointerPolicy {
    data class Request(val mode:String,val sequence:Long,val activate:Boolean,val visible:Boolean,val x:Double,val y:Double)
    fun valid(request:Request):Boolean=request.mode.matches(Regex("[a-f0-9]{32}"))&&request.sequence in 1L..Int.MAX_VALUE.toLong()&&
        request.x.isFinite()&&request.y.isFinite()&&request.x in 0.0..1.0&&request.y in 0.0..1.0&&
        (!request.activate||request.visible&&request.sequence==1L)
    class State {
        private var activeMode:String?=null
        private var last:Request?=null
        private var lastMove=0L
        @Synchronized fun accept(request:Request,now:Long):Boolean{
            if(!valid(request)||now<0)return false
            if(request.activate){
                if(last?.mode==request.mode||last!=null&&(now<lastMove||now-lastMove<75L))return false
                activeMode=request.mode;last=request;lastMove=now;return true
            }
            if(activeMode!=request.mode||request.sequence<=(last?.sequence?:0L))return false
            if(request.visible&&(now<lastMove||now-lastMove<75L))return false
            last=request
            if(request.visible)lastMove=now else activeMode=null
            return true
        }
        @Synchronized fun current(request:Request):Boolean=last==request
        @Synchronized fun clear(){activeMode=null;last=null;lastMove=0L}
    }
}
