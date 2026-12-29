package com.hayalos.launcher

/** Encoded track layout only: never infers the actual speaker wiring or downmix. */
internal object HayTvAudioChannelPolicy {
    enum class Layout(val label:String) { MONO("Mono"), STEREO("Stereo"), MULTI("Çok kanal"), UNKNOWN("Bilinmiyor") }
    fun layout(channels:Int):Layout=when{
        channels==1->Layout.MONO
        channels==2->Layout.STEREO
        channels>2->Layout.MULTI
        else->Layout.UNKNOWN
    }
    fun label(channels:Int):String=when(layout(channels)){
        Layout.MONO->"1 kanal • mono giriş"
        Layout.STEREO->"2 kanal • stereo giriş"
        Layout.MULTI->"$channels kanal • çok kanallı giriş"
        Layout.UNKNOWN->"Kanal sayısı bilinmiyor"
    }
    fun matches(filter:Layout?,channels:Int)=filter==null||layout(channels)==filter
    /** A preference only exists when a real renderer-supported candidate meets it. */
    fun canPrefer(maxChannels:Int,supportedChannelCounts:Iterable<Int>)=
        maxChannels in 1..2&&supportedChannelCounts.any{it in 1..maxChannels}
}
