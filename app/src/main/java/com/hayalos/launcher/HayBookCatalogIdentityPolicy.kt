package com.hayalos.launcher

import java.util.Locale

internal object HayBookCatalogIdentityPolicy {
    data class Identity(val title:String,val author:String)
    data class Suggestion(val identity:Identity,val year:String?)
    private val formats=setOf("pdf","epub","txt","fb2","cbz","html","htm","xhtml","md","markdown","docx","mp3","m4a","aac","ogg","opus","wav","flac")
    fun normalize(title:String,author:String):Identity? {
        if(title.any{it.isISOControl()}||author.any{it.isISOControl()})return null
        val t=title.trim();val a=author.trim()
        return Identity(t,a).takeIf{t.isNotBlank()&&t.length<=160&&a.length<=100}
    }
    /** Only the display basename from a new local import, never the private path. */
    fun sourceName(name:String):String? {
        val n=name.substringAfterLast('/').substringAfterLast('\\').trim()
        return n.takeIf{it.isNotBlank()&&it.length<=255&&it.none{c->c.isISOControl()}&&it.substringAfterLast('.',"").lowercase(Locale.ROOT) in formats}
    }
    /** Best-effort proposal for the explicit 'Author - Title (year)' convention, never applied automatically. */
    fun suggest(name:String):Suggestion? {
        val file=sourceName(name)?:return null
        val parts=file.substringBeforeLast('.').split(" - ")
        if(parts.size!=2)return null
        val raw=parts[1].trim()
        val match=Regex("""^(.+?)\s+\((\d{4})\)$""").matchEntire(raw)
        val year=match?.groupValues?.get(2)
        val identity=normalize(match?.groupValues?.get(1)?:raw,parts[0])?:return null
        if(identity.author.isBlank())return null
        return Suggestion(identity,year)
    }
}
