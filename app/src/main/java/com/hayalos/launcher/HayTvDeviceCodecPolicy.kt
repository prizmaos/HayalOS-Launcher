package com.hayalos.launcher

/** Decoder-advertised capabilities, not benchmark or evidence of successful playback. */
internal object HayTvDeviceCodecPolicy{
    enum class Support(val label:String){YES("Var"),NO("Yok"),UNKNOWN("Bilinmiyor")}
    data class Mode(val width:Int,val height:Int,val fps:Double,val label:String)
    val modes=listOf(Mode(1280,720,30.0,"720p30"),Mode(1920,1080,60.0,"1080p60"),Mode(3840,2160,30.0,"2160p30"),Mode(3840,2160,60.0,"2160p60"))
    val video=linkedMapOf("video/avc" to "H.264 / AVC","video/hevc" to "H.265 / HEVC","video/x-vnd.on2.vp9" to "VP9","video/av01" to "AV1","video/mpeg2" to "MPEG-2","video/dolby-vision" to "Dolby Vision")
    val audio=linkedMapOf("audio/mp4a-latm" to "AAC","audio/ac3" to "AC-3","audio/eac3" to "E-AC-3","audio/ac4" to "AC-4","audio/opus" to "Opus","audio/flac" to "FLAC","audio/vnd.dts" to "DTS","audio/vnd.dts.hd" to "DTS-HD")
    data class Claim(val hardware:Boolean?,val video:List<Boolean?>,val maxChannels:Int?)
    data class Aggregate(val count:Int,val hardware:Support,val video:List<Support>,val maxChannels:Int?)
    fun support(values:List<Boolean?>):Support=when{
        values.any{it==true}->Support.YES
        values.isNotEmpty()&&values.all{it==false}->Support.NO
        else->Support.UNKNOWN
    }
    fun combine(claims:List<Claim>):Aggregate=Aggregate(claims.size,support(claims.map{it.hardware}),
        modes.indices.map{i->support(claims.map{it.video.getOrNull(i)})},
        claims.mapNotNull{it.maxChannels?.takeIf{n->n in 1..64}}.maxOrNull())
}
