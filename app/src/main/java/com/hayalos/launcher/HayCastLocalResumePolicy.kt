package com.hayalos.launcher

import java.security.MessageDigest

/** Local media only: exact verified content + completed transfer identity. */
internal object HayCastLocalResumePolicy {
    const val MAX_BYTES=512L*1024*1024
    const val MAX_DURATION=7L*24*60*60*1000
    const val MAX_RECORDS=128
    const val MAX_AGE=30L*24*60*60*1000
    const val EMPTY_REVISION="0"
    data class Position(val positionMs:Long,val durationMs:Long)
    fun key(id:String,digest:String):String?{
        if(!id.matches(Regex("[a-f0-9]{32}"))||!digest.matches(Regex("[a-f0-9]{64}")))return null
        return MessageDigest.getInstance("SHA-256").digest("haycast-resume-v1:$id:$digest".toByteArray(Charsets.UTF_8))
            .joinToString(""){"%02x".format(it.toInt() and 255)}
    }
    fun position(positionMs:Long,durationMs:Long):Position?=
        Position(positionMs,durationMs).takeIf{durationMs in 1..MAX_DURATION&&positionMs in 0..durationMs}
    fun compatibleDuration(a:Long,b:Long):Boolean=
        a in 1..MAX_DURATION&&b in 1..MAX_DURATION&&kotlin.math.abs(a-b)<=maxOf(500L,minOf(2_000L,minOf(a,b)/100L))
    fun acceptRevision(expected:String,current:String)=expected.isNotBlank()&&expected.length<=36&&expected==current
}
