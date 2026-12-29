package com.hayalos.launcher

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** Reader-owned callbacks only; never holds a document, screenshot or URI. */
internal object HayCastBookControl {
    data class Command(val kind:String,val x:Float=0f,val y:Float=0f)
    data class Snapshot(val generation:String,val page:Int,val total:Int,val zoom:Float)
    private data class Reader(val owner:Any,val snapshot:Snapshot,val apply:(Command)->Boolean,val hideLaser:()->Unit)
    private data class Laser(val readerOwner:Any,val device:Any,val expires:Long,val authorized:()->Boolean)
    private val main=Handler(Looper.getMainLooper())
    @Volatile private var reader:Reader?=null
    private var laser:Laser?=null
    private val tick=object:Runnable{
        override fun run(){
            val active=laser?:return
            if(SystemClock.elapsedRealtime()>=active.expires||reader?.owner!==active.readerOwner||!runCatching(active.authorized).getOrDefault(false))hide()
            else main.postDelayed(this,150)
        }
    }
    fun valid(command:Command)=command.kind in setOf("previous","next","zoom_in","zoom_out","zoom_reset","laser","hide_laser")&&command.x.isFinite()&&command.y.isFinite()&&command.x in 0f..1f&&command.y in 0f..1f
    fun publish(owner:Any,page:Int,total:Int,zoom:Float,apply:(Command)->Boolean,hideLaser:()->Unit){
        check(Looper.myLooper()==Looper.getMainLooper())
        if(total !in 1..100000||page !in 1..total||!zoom.isFinite()||zoom !in 1f..4f){clear(owner);return}
        val previous=reader
        if(previous?.owner!==owner)hide()
        val id=previous?.takeIf{it.owner===owner}?.snapshot?.generation?:java.util.UUID.randomUUID().toString()
        if(previous!=null&&previous.owner===owner&&(previous.snapshot.page!=page||previous.snapshot.zoom!=zoom))hide()
        reader=Reader(owner,Snapshot(id,page,total,zoom),apply,hideLaser)
    }
    fun snapshot():Snapshot?=reader?.snapshot
    fun clear(owner:Any){
        check(Looper.myLooper()==Looper.getMainLooper())
        if(reader?.owner===owner){hide();reader=null}
    }
    private fun hide(){
        if(laser!=null){laser=null;runCatching{reader?.hideLaser?.invoke()}}
        main.removeCallbacks(tick)
    }
    fun revoke(device:Any?=null){main.post{if(device==null||laser?.device===device)hide()}}
    fun request(device:Any,generation:String,command:Command,authorized:()->Boolean):Boolean{
        if(!valid(command)||reader?.snapshot?.generation!=generation||!runCatching(authorized).getOrDefault(false))return false
        val done=CountDownLatch(1);val cancelled=AtomicBoolean(false);val accepted=AtomicBoolean(false)
        main.post{
            try{
                val current=reader
                if(cancelled.get()||current==null||current.snapshot.generation!=generation||!runCatching(authorized).getOrDefault(false))return@post
                val existing=laser
                if(command.kind in setOf("laser","hide_laser")&&existing!=null&&existing.device!==device&&SystemClock.elapsedRealtime()<existing.expires&&runCatching(existing.authorized).getOrDefault(false))return@post
                if(command.kind!="laser"||existing?.device!==device)hide()
                if(cancelled.get())return@post
                val result=runCatching{current.apply(command)}.getOrDefault(false)
                if(result&&command.kind=="laser"){
                    laser=Laser(current.owner,device,SystemClock.elapsedRealtime()+2_200,authorized)
                    main.removeCallbacks(tick);main.postDelayed(tick,150)
                }
                if(cancelled.get()||!runCatching(authorized).getOrDefault(false)){if(command.kind=="laser")hide();return@post}
                accepted.set(result)
            }finally{done.countDown()}
        }
        if(!done.await(850,TimeUnit.MILLISECONDS)){cancelled.set(true);revoke(device);return false}
        return accepted.get()
    }
}
