package com.hayalos.launcher

import org.jsoup.Jsoup
import org.jsoup.parser.Parser

/** Extracts only unambiguous metadata in the OPF metadata element, never reads external URLs. */
internal object HayBookEpubBibliographic{
    private fun unique(values:List<String>)=values.map{it.trim()}.filter{it.isNotBlank()}.distinct().singleOrNull().orEmpty()
    private fun bounded(value:String,max:Int)=value.replace(Regex("\\s+")," ").trim().takeIf{it.length<=max&&!it.any(Char::isISOControl)}.orEmpty()
    fun parse(raw:String):HayBookBibliographic{
        require(raw.length<=2_000_000)
        val doc=Jsoup.parse(raw,"",Parser.xmlParser())
        val metadata=doc.getElementsByTag("metadata").singleOrNull()?:return HayBookBibliographic()
        fun values(tag:String)=metadata.children().filter{it.tagName()==tag}.map{it.text()}
        val ids=values("dc:identifier").mapNotNull{v->
            val value=v.trim().replace(Regex("^(urn:isbn:|ISBN(?:-1[03])?:?)\\s*",RegexOption.IGNORE_CASE),"")
            HayBookBibliographicPolicy.isbn(value)?.takeIf{it.isNotBlank()}
        }
        val metas=metadata.children().filter{it.tagName()=="meta"}
        val calibre=unique(metas.filter{it.attr("name")=="calibre:series"}.map{it.attr("content")})
        val epubSeries=metas.filter{it.attr("property")=="belongs-to-collection"&&it.id().isNotBlank()&&
            metas.any{m->m.attr("refines")=="#"+it.id()&&m.attr("property")=="collection-type"&&m.text()=="series"}}
        val epubName=unique(epubSeries.map{it.text()})
        val series=bounded(unique(listOf(calibre,epubName)),120)
        val positions=mutableListOf<String>()
        if(series.isNotBlank()&&calibre==series)positions+=metas.filter{it.attr("name")=="calibre:series_index"}.map{it.attr("content")}
        if(series.isNotBlank()&&epubSeries.size==1&&epubName==series)positions+=metas.filter{it.attr("refines")=="#"+epubSeries.single().id()&&it.attr("property")=="group-position"}.map{it.text()}
        val volume=unique(positions.mapNotNull{it.toIntOrNull()?.takeIf{n->n in 1..10000}?.toString()})
        val years=values("dc:date").mapNotNull{v->
            Regex("^(\\d{4})(?:-\\d{2}(?:-\\d{2})?(?:T.*)?|\\b)").find(v.trim())?.groupValues?.get(1)
                ?.let{HayBookBibliographicPolicy.year(it)?.takeIf(String::isNotBlank)}
        }
        return HayBookBibliographic(
            unique(ids),bounded(unique(values("dc:publisher")),120),series,volume,
            bounded(Jsoup.parse(unique(values("dc:description"))).text(),1000),
            unique(years)
        )
    }
    fun fillEmpty(current:HayBookBibliographic,candidate:HayBookBibliographic)=current.copy(
        isbn=current.isbn.ifBlank{candidate.isbn},
        publisher=current.publisher.ifBlank{candidate.publisher},
        series=current.series.ifBlank{candidate.series},
        volume=if(current.volume.isBlank()&&candidate.series.isNotBlank()&&(current.series.isBlank()||current.series==candidate.series))candidate.volume else current.volume,
        description=current.description.ifBlank{candidate.description},
        year=current.year.ifBlank{candidate.year}
    )
}
