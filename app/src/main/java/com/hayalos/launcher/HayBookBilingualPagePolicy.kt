package com.hayalos.launcher

import java.util.Locale

/** Single-page bilingual preview only; no persisted translation or implicit document upload. */
internal object HayBookBilingualPagePolicy {
    data class Request(val source:String,val original:String)
    fun request(language:String,text:String):Request? {
        val source=Locale.forLanguageTag(language).language
        if(!source.matches(Regex("[a-z]{2,3}"))||source in setOf("tr","und")||
            text.isBlank()||text.length>12000)return null
        return Request(source,text)
    }
    fun acceptResult(text:String):String?=text.takeIf{it.isNotBlank()&&it.length<=48000}
}
