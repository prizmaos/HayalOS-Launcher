package com.hayalos.launcher

internal object HayBookPdfReflowPolicy{
    const val MAX_CHARS=120_000
    enum class Source{EMBEDDED,LATIN_OCR}
    data class Page(val index:Int,val text:String,val source:Source)
    fun validIndex(index:Int,total:Int)=total in 1..100000&&index in 0 until total
    fun result(index:Int,total:Int,raw:String,source:Source):Page?{
        if(!validIndex(index,total)||raw.length>MAX_CHARS)return null
        val text=raw.trim()
        return text.takeIf{it.isNotBlank()}?.let{Page(index,it,source)}
    }
}
