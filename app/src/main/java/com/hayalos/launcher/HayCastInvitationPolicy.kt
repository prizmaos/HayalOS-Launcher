package com.hayalos.launcher

import java.security.MessageDigest

/** Independent invitation window; approved session credentials are not rotated here. */
internal object HayCastInvitationPolicy {
    class Window(val token:String,val issuedWall:Long,val issuedElapsed:Long,val expiresWall:Long,val expiresElapsed:Long)
    fun create(token:String,wall:Long,elapsed:Long,ttl:Long):Window?{
        if(token.isBlank()||wall<0||elapsed<0||ttl<=0||wall>Long.MAX_VALUE-ttl||elapsed>Long.MAX_VALUE-ttl)return null
        return Window(token,wall,elapsed,wall+ttl,elapsed+ttl)
    }
    fun remainingSeconds(w:Window?,wall:Long,elapsed:Long):Long{
        if(w==null||wall<w.issuedWall||elapsed<w.issuedElapsed||wall>=w.expiresWall||elapsed>=w.expiresElapsed)return 0
        val left=minOf(w.expiresWall-wall,w.expiresElapsed-elapsed)
        return (left-1L)/1000L+1L
    }
    fun accepts(w:Window?,supplied:String,wall:Long,elapsed:Long):Boolean=
        w!=null&&supplied.isNotBlank()&&remainingSeconds(w,wall,elapsed)>0&&MessageDigest.isEqual(w.token.toByteArray(Charsets.UTF_8),supplied.toByteArray(Charsets.UTF_8))
}
