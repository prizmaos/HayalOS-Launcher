package com.hayalos.launcher

import java.net.URI

data class WallpaperCredit(val title:String,val license:String,val artist:String,val page:String)

internal object WallpaperCreditPolicy {
    private val attribution = Regex("CC BY(?:-SA)? (?:1\\.0|2\\.0|2\\.5|3\\.0|4\\.0)")
    private val permissive = setOf("Public domain","CC0","CC0 1.0","PDM","PDM 1.0")
    fun fromMetadata(title:String,license:String,artist:String):WallpaperCredit?=runCatching{
        val t=title.trim();val l=license.trim();val a=artist.trim()
        require(t.startsWith("File:")&&t.length in 6..256&&t.none(Char::isISOControl))
        require(l in permissive||attribution.matches(l))
        require(a.length<=512&&a.none(Char::isISOControl)&&(l in permissive||a.isNotBlank()))
        val page=URI("https","commons.wikimedia.org","/wiki/"+t.replace(' ','_'),null).toASCIIString()
        WallpaperCredit(t,l,a,page)
    }.getOrNull()
    fun licensePage(c:WallpaperCredit):String? {
        if(!valid(c))return null
        return when(c.license){
            "CC0","CC0 1.0" -> "https://creativecommons.org/publicdomain/zero/1.0/"
            "PDM","PDM 1.0","Public domain" -> "https://creativecommons.org/publicdomain/mark/1.0/"
            else -> {
                val version=c.license.substringAfterLast(' ')
                val code=if(c.license.startsWith("CC BY-SA"))"by-sa"else"by"
                "https://creativecommons.org/licenses/$code/$version/"
            }
        }
    }
    fun valid(c:WallpaperCredit)=fromMetadata(c.title,c.license,c.artist)==c
}
