package com.hayalos.launcher

internal object HayBookCatalogDownloadPolicy {
    /** Count actual rendered page text, not ZIP or source metadata bytes. */
    fun complete(pages:List<String>,minimum:Int):Boolean =
        minimum in 1..12*1024*1024&&pages.isNotEmpty()&&pages.sumOf{it.length.toLong()}>=minimum.toLong()
}
