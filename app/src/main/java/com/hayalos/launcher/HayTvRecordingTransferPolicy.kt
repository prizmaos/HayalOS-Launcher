package com.hayalos.launcher

import java.io.File
import java.net.URI
import java.nio.file.Files
import java.security.MessageDigest
import java.util.Locale

/** Only finished, locally playable snapshots may be transferred. No provider
 * credential, stream URL or authorization is invented by this policy. */
internal object HayTvRecordingTransferPolicy {
    enum class Target(val label:String){DRIVE("Google Drive"),DOCUMENT("Hedef klasör"),WEBDAV("WebDAV")}
    fun target(address:String):Target? {
        if(address.isBlank()||address.length>4096||address.any{it.isISOControl()})return null
        if(address.startsWith("drive:"))return address.removePrefix("drive:").takeIf{
            it.isNotBlank()&&it.length<=320&&it.none{c->c.isWhitespace()}
        }?.let{Target.DRIVE}
        if(address.startsWith("webdav:"))return address.removePrefix("webdav:").takeIf{
            it.matches(Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"))
        }?.let{Target.WEBDAV}
        return runCatching {
            val uri=URI(address)
            Target.DOCUMENT.takeIf{uri.scheme=="content"&&!uri.rawAuthority.isNullOrBlank()&&uri.rawPath.orEmpty().startsWith("/tree/")&&uri.rawFragment==null}
        }.getOrNull()
    }

    private val segment=Regex("s-[0-9]+[.]ts")
    private val direct=Regex("video[.](mp4|mkv|mov|webm)")
    private val known=setOf("title.txt","metadata.json","index.m3u8")
    private const val MAX_FILES=20000
    private const val MAX_MANIFEST=8*1024*1024L

    fun completedFiles(root:File,local:File):List<File>{
        require(local.isDirectory&&!Files.isSymbolicLink(local.toPath())&&
            local.canonicalFile.toPath().startsWith(root.canonicalFile.toPath())&&local.canonicalFile!=root.canonicalFile){"Kayıt klasörü geçersiz."}
        val files=local.listFiles()?.toList()?:error("Yerel kayıt okunamadı.")
        require(files.size in 2..MAX_FILES&&files.all{it.isFile&&!Files.isSymbolicLink(it.toPath())&&it.canonicalFile.parentFile==local.canonicalFile}){"Yerel kayıt dosyaları okunamadı."}
        val names=files.associateBy{it.name}
        require(names.containsKey("title.txt")&&names.keys.all{it in known||segment.matches(it)||direct.matches(it)}){"Yerel kayıt tamamlanmadı."}
        val manifest=names["index.m3u8"]
        if(manifest!=null){
            require(manifest.length() in 1..MAX_MANIFEST){"Yerel HLS listesi geçersiz."}
            val lines=manifest.readLines().map{it.trim()}
            val parts=lines.filter{it.isNotBlank()&&!it.startsWith("#")}
            require(lines.firstOrNull()=="#EXTM3U"&&lines.any{it=="#EXT-X-ENDLIST"}&&parts.isNotEmpty()&&
                parts.all{segment.matches(it)&&(names[it]?.length()?:0L)>0L}&&
                parts.toSet()==names.keys.filter(segment::matches).toSet()&&names.keys.none(direct::matches)){"Yerel HLS kaydı eksik."}
        }else{
            val videos=files.filter{direct.matches(it.name)}
            require(videos.size==1&&videos.single().length()>0L&&names.keys.none(segment::matches)){"Yerel video kaydı eksik."}
        }
        // A destination uses title.txt as the last completed marker. Do not
        // advertise a playlist before its referenced segments are present.
        return files.sortedWith(compareBy<File>{it.name=="title.txt"}.thenBy{it.name=="index.m3u8"}.thenBy{it.name})
    }

    /** A resumable capability must not collide across a second account/file. */
    fun sessionKey(account:String,parent:String,name:String,size:Long,md5:String):String {
        val parts=listOf(account,parent,name,size.toString(),md5.lowercase(Locale.ROOT))
        val encoded=parts.joinToString(""){it.length.toString()+":"+it}
        val digest=MessageDigest.getInstance("SHA-256").digest(encoded.toByteArray(Charsets.UTF_8))
        return "session_v2_"+digest.joinToString(""){"%02x".format(Locale.ROOT,it.toInt() and 255)}
    }
}
