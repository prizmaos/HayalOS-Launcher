package com.hayalos.launcher

import java.text.Normalizer
import java.text.Collator
import java.util.Locale

/** Match only the local catalog's explicit author label, not inferred identity or series membership. */
internal object HayBookRelatedCatalogPolicy{
    private val locale=Locale.forLanguageTag("tr-TR")
    private val whitespace=Regex("\\s+")
    private fun key(label:String)=Normalizer.normalize(label.trim().replace(whitespace," "),Normalizer.Form.NFC).lowercase(locale)
    fun matches(authorLabel:String,catalog:List<HayBookCatalog>):List<HayBookCatalog>{
        val label=key(authorLabel)
        if(label.isEmpty()||label==key("Yazarı bilinmiyor"))return emptyList()
        val comparator=Collator.getInstance(locale)
        return catalog.filter{it.title.isNotBlank()&&it.author.isNotBlank()&&key(it.author)==label&&(it.wikiPage.isNotBlank()||it.id>0)}
            .distinctBy{if(it.wikiPage.isNotBlank())"wiki:"+it.wikiPage else "pg:${it.id}:${it.language}"}
            .sortedWith{a,b->comparator.compare(a.title,b.title).takeIf{it!=0}?:a.id.compareTo(b.id).takeIf{it!=0}?:a.language.compareTo(b.language)}
    }
}
