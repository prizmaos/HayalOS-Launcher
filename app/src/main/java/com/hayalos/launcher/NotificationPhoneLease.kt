package com.hayalos.launcher

import java.security.SecureRandom

/** Per-browser, short-lived one-use capabilities. No stable hash, raw key or timestamp on the wire. */
internal class NotificationPhoneLease<T> {
    data class PublicRow(val id:String,val read:Boolean)
    data class Snapshot(val token:String,val rows:List<PublicRow>)
    data class Entry<T>(val value:T,val expectedRead:Boolean)
    companion object {
        const val TTL_MS=45_000L
        const val MAX_ROWS=60
        fun grantAllowed(owner:Boolean,local:Boolean,guest:Boolean,requested:Boolean)=owner&&local&&!guest&&requested
        private val secure=SecureRandom()
        private fun randomId()=ByteArray(24).also(secure::nextBytes).joinToString(""){"%02x".format(it.toInt() and 255)}
    }
    private var token=""
    private var issuedAt=-1L
    private var entries=emptyMap<String,Entry<T>>()
    @Synchronized fun clear(){token="";issuedAt=-1;entries=emptyMap()}
    @Synchronized fun issue(rows:List<Pair<T,Boolean>>,now:Long):Snapshot{
        clear()
        if(now<0||now>Long.MAX_VALUE-TTL_MS)return Snapshot("",emptyList())
        token=randomId();issuedAt=now
        entries=rows.take(MAX_ROWS).associate{randomId() to Entry(it.first,it.second)}
        return Snapshot(token,entries.map{PublicRow(it.key,it.value.expectedRead)})
    }
    @Synchronized fun take(snapshot:String,id:String,now:Long):Entry<T>?{
        if(issuedAt<0||now<issuedAt||now-issuedAt>=TTL_MS){clear();return null}
        if(snapshot!=token||snapshot.isBlank())return null
        val entry=entries[id]?:return null
        // Successful row lookup consumes the entire snapshot; refresh before another mutation.
        clear()
        return entry
    }
}
