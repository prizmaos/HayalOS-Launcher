package com.hayalos.launcher

import java.net.URI
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.text.Normalizer
import java.util.Locale

/** Strict XMLTV times, single explicitly advertised guide, and safe name normalization. */
internal object HayTvEpgSourcePolicy{
    /** In-memory identity for actual guide mappings; never includes stream URLs or credentials. */
    fun catalogKey(entries:List<IptvEntry>,manualMappings:Map<String,String> = emptyMap()):String {
        val digest=java.security.MessageDigest.getInstance("SHA-256")
        fun add(value:String){
            val bytes=value.toByteArray(Charsets.UTF_8)
            val n=bytes.size
            digest.update((n ushr 24).toByte());digest.update((n ushr 16).toByte())
            digest.update((n ushr 8).toByte());digest.update(n.toByte())
            digest.update(bytes)
        }
        if(manualMappings.isNotEmpty()){digest.update(0xFF.toByte());add(entries.size.toString())}
        entries.forEach{entry->add(entry.sourceId);add(entry.id);add(entry.epgId);add(entry.name)}
        if(manualMappings.isNotEmpty()){
            add("manual-xmltv-v1");manualMappings.toSortedMap().forEach{(target,provider)->add(target);add(provider)}
        }
        return digest.digest().joinToString(""){"%02x".format(it.toInt() and 255)}
    }
    fun name(value:String,turkishFoxAlias:Boolean=false):String{
        val plain=Normalizer.normalize(value.lowercase(Locale.ROOT).replace('ı','i'),Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"),"").replace(Regex("^(?:tr|turkiye)[: ._-]+"),"")
            .replace(Regex("\\b(hd|sd|uhd|4k|tv)\\b"),"").filter{it.isLetterOrDigit()}
        return if(turkishFoxAlias&&plain in setOf("fox","foxhd"))"now" else plain
    }
    fun date(raw:String):Long? { return runCatching{
        val m=Regex("^(\\d{12}|\\d{14})(?:\\s*(Z|[+-]\\d{2}:?\\d{2}))?$").matchEntire(raw.trim())?:return null
        val digits=m.groupValues[1]
        val format=DateTimeFormatter.ofPattern(if(digits.length==14)"uuuuMMddHHmmss" else "uuuuMMddHHmm",Locale.ROOT).withResolverStyle(ResolverStyle.STRICT)
        val zone=m.groupValues[2].ifBlank{"Z"}
        LocalDateTime.parse(digits,format).toInstant(ZoneOffset.of(zone)).toEpochMilli()
    }.getOrNull() }

    /** Reads only a bounded playlist header, including content-URI and gzip imports. */
    fun readPlaylistGuide(raw:java.io.InputStream):String?=raw.buffered().use{buffered->
        buffered.mark(2);val first=buffered.read();val second=buffered.read();buffered.reset()
        val input=if(first==0x1f&&second==0x8b)java.util.zip.GZIPInputStream(buffered) else buffered
        input.use{stream->
            val out=java.io.ByteArrayOutputStream()
            while(out.size()<8192){
                val ch=stream.read()
                if(ch<0||ch==10||ch==13)return playlistGuide(out.toString("UTF-8"))
                out.write(ch)
            }
            null
        }
    }

    fun playlistGuide(header:String):String?{
        val line=header.removePrefix("\uFEFF").lineSequence().firstOrNull()?.trim().orEmpty()
        if(!line.startsWith("#EXTM3U",true)||line.length>8192)return null
        val matches=Regex("(?:^|\\s)(?:x-tvg-url|url-tvg)\\s*=\\s*\"([^\"]+)\"",RegexOption.IGNORE_CASE).findAll(line)
            .map{it.groupValues[1].trim()}.distinct().toList()
        val value=matches.singleOrNull()?:return null
        if(value.length>2048||value.any{it.isWhitespace()||it==','})return null
        return runCatching{val uri=URI(value)
            value.takeIf{uri.scheme.equals("https",true)&&!uri.host.isNullOrBlank()&&uri.userInfo==null&&uri.fragment==null}
        }.getOrNull()
    }
}
