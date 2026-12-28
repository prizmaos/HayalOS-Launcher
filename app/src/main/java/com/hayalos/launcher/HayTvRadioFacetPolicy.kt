package com.hayalos.launcher

import java.text.Normalizer
import java.util.Locale

/** Radio country and genre facets are derived only from available metadata, not guessed from names. */
internal object HayTvRadioFacetPolicy{
    const val UNKNOWN="?"
    private val countries=Locale.getISOCountries().toSet()
    private val validTag=Regex("[\\p{L}\\p{N} ._()'-]{1,40}")
    data class Meta(val country:String?,val tags:Map<String,String>)
    data class Facet(val key:String,val label:String,val count:Int)
    data class Facets(val countries:List<Facet>,val tags:List<Facet>)
    private fun tagKey(raw:String)=Normalizer.normalize(raw.lowercase(Locale.ROOT).replace('ı','i'),Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"),"")
    fun metadata(sourceType:String,countryCode:String,genre:String):Meta{
        val country=countryCode.trim().uppercase(Locale.ROOT).takeIf{sourceType=="radio-browser"&&it in countries}
        val tags=genre.take(2048).split(',',';','|','•').asSequence()
            .map{it.trim().replace(Regex("\\s+")," ")}.filter{it.matches(validTag)}
            .map{tagKey(it) to it}.distinctBy{it.first}.take(32).toMap()
        return Meta(country,tags)
    }
    fun matches(meta:Meta,country:String?,tag:String?):Boolean=
        (country==null||(meta.country?:UNKNOWN)==country)&&(tag==null||if(tag==UNKNOWN)meta.tags.isEmpty()else tag in meta.tags)
    fun countryLabel(code:String):String=if(code==UNKNOWN)"Bilinmiyor"else runCatching{Locale.Builder().setRegion(code).build().getDisplayCountry(Locale.forLanguageTag("tr-TR"))}.getOrDefault(code).ifBlank{code}
    fun facets(items:List<Meta>):Facets{
        val countries=items.groupingBy{it.country?:UNKNOWN}.eachCount().map{(key,count)->Facet(key,countryLabel(key),count)}
        val tags=linkedMapOf<String,Pair<String,Int>>()
        items.forEach{m->
            val values=if(m.tags.isEmpty())mapOf(UNKNOWN to "Bilinmiyor")else m.tags
            values.forEach{(key,label)->val before=tags[key];tags[key]=(before?.first?:label) to ((before?.second?:0)+1)}
        }
        val order=compareByDescending<Facet>{it.count}.thenBy{it.label.lowercase(Locale.forLanguageTag("tr-TR"))}
        return Facets(countries.sortedWith(order),tags.map{(key,value)->Facet(key,value.first,value.second)}.sortedWith(order))
    }
}
