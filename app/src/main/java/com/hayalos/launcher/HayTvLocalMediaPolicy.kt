package com.hayalos.launcher

import java.text.Normalizer
import java.util.ArrayDeque
import java.util.Locale

/** A data-only, deterministic index. The visitor must stop as soon as it returns false. */
internal object HayTvLocalMediaPolicy {
    const val DIRECTORY = "vnd.android.document/directory"
    enum class Kind { AUDIO, VIDEO }
    data class Limits(val rows: Int = 6000, val directories: Int = 256, val depth: Int = 12, val media: Int = 1200) {
        init { require(rows in 1..6000 && directories in 1..256 && depth in 0..12 && media in 1..1200) }
    }
    data class Row(val id:String, val name:String, val mime:String, val bytes:Long?, val modified:Long?, val virtual:Boolean)
    data class Entry(val id:String, val name:String, val relativeFolder:String, val kind:Kind, val bytes:Long?, val modified:Long?)
    data class Result(val media:List<Entry>, val examined:Int, val scannedDirectories:Int, val truncated:Boolean) {
        fun search(query:String, kind:Kind?):List<Entry> {
            val needle = fold(query.take(128).trim())
            return media.filter { (kind == null || it.kind == kind) &&
                (needle.isEmpty() || fold(it.name + " " + it.relativeFolder).contains(needle)) }
        }
    }
    private val videoExtensions = setOf("mp4","m4v","mkv","webm","mov","avi","ts","mpeg","mpg","3gp")
    private val audioExtensions = setOf("mp3","m4a","aac","ogg","oga","opus","wav","flac","amr","mka")
    private val videoMimes = setOf("video/mp4","video/x-m4v","video/x-matroska","video/webm","video/quicktime",
        "video/avi","video/x-msvideo","video/mp2t","video/mpeg","video/3gpp")
    private val audioMimes = setOf("audio/mpeg","audio/mp4","audio/x-m4a","audio/aac","audio/aacp","audio/x-aac",
        "audio/ogg","application/ogg","audio/opus","audio/wav","audio/x-wav","audio/wave","audio/flac","audio/x-flac",
        "audio/amr","audio/x-matroska")
    fun kind(name:String,mime:String):Kind? {
        val extension = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val type = mime.substringBefore(';').trim().lowercase(Locale.ROOT)
        val expected = when(extension) {
            in videoExtensions -> Kind.VIDEO
            in audioExtensions -> Kind.AUDIO
            else -> return null
        }
        if(type in setOf("","application/octet-stream","binary/octet-stream")) return expected
        return expected.takeIf { if(it == Kind.VIDEO) type in videoMimes else type in audioMimes }
    }
    private fun normalizeName(value:String) = value.take(240).map { if(it.isISOControl() || it == '/' || it == '\\' ||
        it in '\u202A'..'\u202E' || it in '\u2066'..'\u2069') ' ' else it }.joinToString("").trim().ifBlank { "Adsız" }
    private fun fold(value:String) = Normalizer.normalize(value.lowercase(Locale.forLanguageTag("tr-TR")).replace('ı','i'),
        Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
    private data class Folder(val id:String,val display:String,val depth:Int)
    fun scan(rootId:String, limits:Limits = Limits(), children:(String,(Row)->Boolean)->Boolean):Result {
        require(rootId.isNotEmpty() && rootId.length <= 8192)
        val pending = ArrayDeque<Folder>()
        pending.add(Folder(rootId,"",0))
        val folders = hashSetOf(rootId)
        val files = hashSetOf<String>()
        val items = ArrayList<Entry>()
        var examined = 0
        var scanned = 0
        var truncated = false
        while(pending.isNotEmpty() && examined < limits.rows && items.size < limits.media) {
            val folder = pending.removeFirst()
            scanned++
            val exhausted = children(folder.id) { row ->
                examined++
                if(row.id.isNotEmpty() && row.id.length <= 8192 && !row.virtual) {
                    val name = normalizeName(row.name)
                    if(row.mime == DIRECTORY) {
                        if(row.id !in folders) {
                            if(folder.depth >= limits.depth || folders.size >= limits.directories) truncated = true
                            else { folders.add(row.id); pending.add(Folder(row.id,listOf(folder.display,name).filter { it.isNotEmpty() }.joinToString(" / ").take(480),folder.depth+1)) }
                        }
                    } else if(row.id !in folders && row.id !in files) {
                        val kind = kind(name,row.mime)
                        if(kind != null) {
                            files.add(row.id)
                            items.add(Entry(row.id,name,folder.display,kind,row.bytes?.takeIf { it>=0 },row.modified?.takeIf { it>0 }))
                        }
                    }
                }
                examined < limits.rows && items.size < limits.media
            }
            if(!exhausted || examined >= limits.rows || items.size >= limits.media) truncated = true
        }
        if(pending.isNotEmpty()) truncated = true
        return Result(items.sortedWith(compareBy<Entry>{ fold(it.name) }.thenBy{ it.relativeFolder }.thenBy{it.id}),examined,scanned,truncated)
    }
}
