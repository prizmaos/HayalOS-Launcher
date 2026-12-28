package com.hayalos.launcher

import java.util.Locale

/** Numeric native player measurements only. Codec strings are restricted to known MIME values. */
internal object HayTvNativeDiagnosticPolicy{
    private val videoMimes=setOf("video/avc","video/hevc","video/av01","video/x-vnd.on2.vp8","video/x-vnd.on2.vp9","video/mp4v-es","video/mpeg2","video/dolby-vision","video/3gpp")
    private val audioMimes=setOf("audio/mp4a-latm","audio/ac3","audio/eac3","audio/eac3-joc","audio/ac4","audio/opus","audio/flac","audio/mpeg","audio/raw","audio/vorbis","audio/vnd.dts","audio/vnd.dts.hd","audio/alac")
    data class Observation(
        val state:String="unknown",val videoMime:String?=null,val audioMime:String?=null,
        val width:Int?=null,val height:Int?=null,val fps:Float?=null,val videoBitrate:Int?=null,
        val channels:Int?=null,val sampleRate:Int?=null,val bufferMs:Long?=null,val firstFrameMs:Long?=null,
        val droppedFrames:Int?=null,val live:Boolean?=null,val seekable:Boolean?=null,val liveOffsetMs:Long?=null,
        val errorCode:Int?=null
    )
    private fun mime(raw:String?,allowed:Set<String>)=raw?.lowercase(Locale.ROOT)?.takeIf{it in allowed}?.let{"\"$it\""}?:"null"
    fun report(now:Long,o:Observation):String{
        val state=o.state.takeIf{it in setOf("playing","ready","buffering","ended","idle")}?: "unknown"
        val fps=o.fps?.takeIf{it.isFinite()&&it>0&&it<=240}?.let{String.format(Locale.ROOT,"%.2f",it)}?:"null"
        return """{
  "schema":1,
  "measurement":"native_player",
  "captured_at_ms":${now.coerceAtLeast(0)},
  "state":"$state",
  "video_codec":${mime(o.videoMime,videoMimes)},
  "audio_codec":${mime(o.audioMime,audioMimes)},
  "width":${o.width?.takeIf{it in 1..16384}},
  "height":${o.height?.takeIf{it in 1..16384}},
  "fps":$fps,
  "video_bitrate_bps":${o.videoBitrate?.takeIf{it in 1..1_000_000_000}},
  "audio_channels":${o.channels?.takeIf{it in 1..32}},
  "audio_sample_rate_hz":${o.sampleRate?.takeIf{it in 8000..384000}},
  "buffer_ms":${o.bufferMs?.takeIf{it in 0..86_400_000L}},
  "first_frame_ms":${o.firstFrameMs?.takeIf{it in 0..HayTvFirstFrameTracker.MAX_DURATION}},
  "dropped_frames":${o.droppedFrames?.takeIf{it>=0}},
  "live":${o.live},
  "seekable":${o.seekable},
  "live_offset_ms":${o.liveOffsetMs?.takeIf{it in 0..86_400_000L}},
  "error_code":${o.errorCode?.takeIf{it in 1000..6999}}
}
"""
    }
}

internal data class HayTvNativeDiagnosticSnapshot(val token:Any,val json:String)
