package com.hayalos.launcher

import java.text.Normalizer
import java.text.Collator
import java.util.Locale

/** Match only the local catalog's explicit author label, not inferred identity or series membership. */
internal object HayBookRelatedCatalogPolicy{
    private val locale=Locale.forLanguageTag("tr-TR")
    private val whitespace=Regex("\\s+")
    private fun key(label:String)=Normalizer.normalize(label.trim().replace(whitespace," "),Normalizer.Form.NFC).lowercase(locale)
    /** Explicit bibliographic membership, not title similarity; source: Gutenberg index 59324. */
    data class SeriesEntry(val label:String,val volume:Int)
    private val anne=mapOf(45 to ("Anne of Green Gables" to 1),47 to ("Anne of Avonlea" to 2),51 to ("Anne of the Island" to 3))
    fun confirmedSeries(book:HayBookCatalog):SeriesEntry?{
        if(book.wikiPage.isNotBlank()||book.language!="en"||key(book.author)!=key("Lucy Maud Montgomery"))return null
        val item=anne[book.id]?:return null
        return if(key(book.title)==key(item.first))SeriesEntry("Anne Shirley",item.second)else null
    }
    fun matches(authorLabel:String,catalog:List<HayBookCatalog>):List<HayBookCatalog>{
        val label=key(authorLabel)
        if(label.isEmpty()||label==key("Yazarı bilinmiyor"))return emptyList()
        val comparator=Collator.getInstance(locale)
        return catalog.filter{it.title.isNotBlank()&&it.author.isNotBlank()&&key(it.author)==label&&(it.wikiPage.isNotBlank()||it.id>0)}
            .distinctBy{if(it.wikiPage.isNotBlank())"wiki:"+it.wikiPage else "pg:${it.id}:${it.language}"}
            .sortedWith{a,b->comparator.compare(a.title,b.title).takeIf{it!=0}?:a.id.compareTo(b.id).takeIf{it!=0}?:a.language.compareTo(b.language)}
    }
}
