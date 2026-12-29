package com.hayalos.launcher

import java.security.MessageDigest

/** Store only opaque IDs derived from already approved gallery entries, never new file paths. */
internal object PersonalWallpaperPolicy {
    private val idPattern=Regex("[a-f0-9]{64}")
    data class Choice(val id:String,val art:GalleryArt,val palette:GalleryPalette)
    fun validId(id:String?)=id==null||idPattern.matches(id)
    fun id(uri:String):String?{
        if(!uri.startsWith("content://")||uri.length !in 11..4096||uri.any{it.isISOControl()})return null
        return MessageDigest.getInstance("SHA-256").digest(uri.toByteArray(Charsets.UTF_8))
            .joinToString(""){"%02x".format(it.toInt() and 0xFF)}
    }
    fun artUri(art:GalleryArt,palette:GalleryPalette)="hayal-art://gallery/${art.name}/${palette.name}"
    fun uri(id:String?,art:GalleryArt,palette:GalleryPalette):String=
        if(id!=null&&validId(id)&&art!=GalleryArt.ALL)"hayal-photo://gallery/$id/${art.name}/${palette.name}" else artUri(art,palette)
    fun parse(uri:String):Choice?=runCatching{
        require(uri.startsWith("hayal-photo://gallery/"))
        val parts=uri.removePrefix("hayal-photo://gallery/").split("/")
        require(parts.size==3&&idPattern.matches(parts[0]))
        Choice(parts[0],GalleryArt.valueOf(parts[1]),GalleryPalette.valueOf(parts[2])).takeIf{it.art!=GalleryArt.ALL}
    }.getOrNull()
    /** A selected ID must still exist in the current approved list; duplicates are deduplicated. */
    fun find(id:String,uris:List<String>):String?{
        if(!idPattern.matches(id))return null
        return uris.distinct().filter{this.id(it)==id}.singleOrNull()
    }
}
