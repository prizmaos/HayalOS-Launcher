package com.hayalos.launcher

import java.security.MessageDigest

/** A single bounded ordered playlist; disk holds opaque references and explicit preferences only. */
internal object HayTvPlayQueuePolicy {
    const val MAX_ITEMS=64
    const val MAX_CATALOG=20_000
    private val hex=Regex("[0-9a-f]{64}")
    data class State(val enabled:Boolean=false,val autoNext:Boolean=false,val keys:List<String> = emptyList())
    fun fingerprint(kind:String,fields:List<String>):String?{
        if(kind !in setOf("film","local-audio","local-film")||fields.isEmpty()||fields.any{it.length>8192})return null
        val material=(listOf(kind)+fields).joinToString(""){"${it.length}:$it"}
        return MessageDigest.getInstance("SHA-256").digest(material.toByteArray(Charsets.UTF_8)).joinToString(""){"%02x".format(it.toInt() and 255)}
    }
    fun valid(state:State)=(!state.autoNext||state.enabled)&&state.keys.size<=MAX_ITEMS&&
        state.keys.distinct().size==state.keys.size&&state.keys.all(hex::matches)
    fun add(state:State,key:String):State?=
        state.copy(keys=state.keys+key).takeIf{state.enabled&&valid(state)&&valid(it)}
    fun remove(state:State,key:String):State?=
        state.copy(keys=state.keys.filterNot{it==key}).takeIf{valid(state)&&key in state.keys&&valid(it)}
    fun move(state:State,key:String,delta:Int):State?{
        if(!valid(state)||delta !in setOf(-1,1))return null
        val index=state.keys.indexOf(key)
        if(index<0||index+delta !in state.keys.indices)return null
        val next=state.keys.toMutableList()
        next.add(index+delta,next.removeAt(index))
        return state.copy(keys=next).takeIf(::valid)
    }
    fun next(state:State,current:String):String?{
        if(!valid(state)||!state.enabled||!state.autoNext)return null
        val index=state.keys.indexOf(current)
        return if(index>=0)state.keys.getOrNull(index+1)else null
    }
    fun canAdvance(expected:State,fresh:State,current:String,ended:String,generation:Long,actualGeneration:Long,eligible:Boolean):Boolean=
        eligible&&expected==fresh&&current==ended&&generation>=0&&generation==actualGeneration&&next(fresh,current)!=null
}
