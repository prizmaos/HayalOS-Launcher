package com.hayalos.launcher

import androidx.media3.common.MimeTypes
import java.nio.ByteBuffer
import java.security.MessageDigest

/**
 * Small, in-memory cache of actual MIME observations from selected live channels.
 * No network work, URL persistence, response body, header values or speculative player.
 * Caller owns source/profile/consent checks and clears on playback errors.
 */
internal class HayTvZapMimeMemory(private val capacity: Int, private val ttlMs: Long=60_000L){
    init { require(capacity in 1..8 && ttlMs in 1L..60_000L) }
    private data class Observation(val mime:String,val at:Long)
    private val data=LinkedHashMap<String,Observation>(capacity,0.75f,true)
    @Synchronized fun read(key:String,now:Long):String? {
        val observation=data[key]?:return null
        if(now<observation.at||now-observation.at>=ttlMs){data.remove(key);return null}
        return observation.mime
    }
    @Synchronized fun record(key:String,mime:String?,now:Long){
        if(now<0||key.length!=64||mime !in setOf(MimeTypes.APPLICATION_M3U8,MimeTypes.APPLICATION_MPD))return
        data[key]=Observation(mime!!,now)
        while(data.size>capacity)data.remove(data.keys.first())
    }
    @Synchronized fun clear(){data.clear()}
    companion object {
        // Exact source configuration including credentials/headers, item and selected URL.
        // Only a length-prefixed digest stays in memory; never expose the raw values.
        fun key(entryId:String,stream:String,source:IptvSource):String {
            val hash=MessageDigest.getInstance("SHA-256")
            listOf(entryId,stream,source.id,source.name,source.type,source.address,source.username,
                source.password,source.epgUrl,source.userAgent,source.referer,source.customHeaders,
                source.timeoutSeconds.toString(),source.portalModel,source.portalSerial,source.portalDeviceId,
                source.portalTimeZone).forEach{value->
                val bytes=value.toByteArray(Charsets.UTF_8)
                hash.update(ByteBuffer.allocate(4).putInt(bytes.size).array());hash.update(bytes)
            }
            return hash.digest().joinToString(""){"%02x".format(it.toInt() and 255)}
        }
    }
}
