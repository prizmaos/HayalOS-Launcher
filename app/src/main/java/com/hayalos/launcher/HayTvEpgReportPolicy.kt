package com.hayalos.launcher

import android.content.Context
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.util.Locale

internal enum class HayTvGuideCause(val label:String) {
    READY("Program rehberi güncellendi."),
    NO_ADDRESS("Bu kaynakta tanımlı veya ilan edilmiş bir XMLTV rehberi yok."),
    NO_CHANNELS("Bu kaynakta eşleşecek canlı TV kanalı yok."),
    NO_PROGRAMMES("Rehberde geçerli program kaydı bulunamadı."),
    NO_MATCH("Rehber var, ancak kanal kimlikleri eşleşmedi. XMLTV kimliğini düzenleyip yeniden deneyin."),
    STALE("Rehberin program tarihleri geçmiş veya güncel yayın dönemi dışında."),
    AUTH("Rehber sunucusu hesap/erişim iznini reddetti."),
    HTTP("Rehber sunucusu başarısız HTTP yanıtı verdi."),
    TIMEOUT("Rehber bağlantısı zaman aşımına uğradı."),
    NETWORK("Rehber bağlantısı kurulamadı."),
    INVALID_XML("Yanıt geçerli XMLTV rehberi değil."),
    LIMIT("Rehber izin verilen boyut veya program sınırını aştı."),
    DENIED("Kaynak veya rehber izni yok."),
    UNKNOWN("Rehber alınamadı; nedeni kesinleştirilemedi.")
}
internal class HayTvGuideFailure(val causeCode:HayTvGuideCause):IllegalStateException(causeCode.label)
internal data class HayTvParsedGuide(val programs:List<IptvProgram>,val rawCount:Int)
internal data class HayTvGuideReport(val programs:List<IptvProgram>,val cause:HayTvGuideCause,val fetchedAt:Long,
    val cached:Boolean=false,val fallbackCount:Int=0,val partial:Boolean=false,val primaryCause:HayTvGuideCause?=null,
    val fallbackCause:HayTvGuideCause?=null) {
    val fresh:Boolean get()=cause==HayTvGuideCause.READY&&!cached
    fun message():String=buildString{
        append(cause.label)
        if(cached)append(" Yalnız aynı kaynak ve kanal eşlemesinin son doğrulanmış yerel kopyası gösteriliyor.")
        if(fallbackCount>0)append(" • $fallbackCount ek program kaydı.")
        if(primaryCause!=null&&primaryCause!=HayTvGuideCause.READY&&fallbackCount>0)append(" Birincil: "+primaryCause.label)
        if(fallbackCause!=null&&fallbackCause!=HayTvGuideCause.READY)append(" Ek rehber: "+fallbackCause.label)
        if(partial)append(" • Sınırlandırılmış/kısmi rehber.")
    }
}

/** No arbitrary community fallback. Exact packaged source and its unchanged default XMLTV only. */
internal object HayTvEpgFallbackConsent {
    const val URL="https://raw.githubusercontent.com/ahmethascelik/epghost/main/xmltv.xml"
    private const val PREF="haytv_epg_fallback_consent_v1"
    fun eligible(source:IptvSource):Boolean=HAYALOS_BUILTIN_IPTV_SOURCES.any{
        it.type=="nexus"&&source.id==it.id&&source.type==it.type&&source.address==it.address&&
            (source.epgUrl.isBlank()||source.epgUrl==it.epgUrl)
    }
    fun enabled(context:Context,source:IptvSource):Boolean=runCatching{eligible(source)&&
        HayTvSourceConsent.builtInAllowed(context,source)&&context.getSharedPreferences(PREF,Context.MODE_PRIVATE).getBoolean("allow",false)}.getOrDefault(false)
    @Synchronized fun set(context:Context,source:IptvSource,allowed:Boolean):Boolean {
        if(AdvancedPrefs.get(context).profile!=HayalProfile.MAIN||!eligible(source)||!HayTvSourceConsent.builtInAllowed(context,source))return false
        val p=context.getSharedPreferences(PREF,Context.MODE_PRIVATE)
        val old=enabled(context,source)
        if(p.edit().putBoolean("allow",allowed).commit())return true
        // Never silently enable a third-party guide after a failed persistence operation.
        p.edit().putBoolean("allow",if(allowed)old else false).commit()
        return false
    }
}

internal object HayTvEpgReportPolicy {
    const val MAX_XML=50*1024*1024
    const val MAX_RAW=250_000
    const val MAX_VISIBLE=60_000
    const val CACHE_AGE_MS=6L*60*60*1000
    private const val DAY=86_400_000L
    private fun key(value:String)=value.trim().lowercase(Locale.ROOT)

    /** Decode common XMLTV encodings strictly; no unbounded character conversion or replacement. */
    fun decodeXml(bytes:ByteArray):String {
        if(bytes.isEmpty())throw HayTvGuideFailure(HayTvGuideCause.INVALID_XML)
        if(bytes.size>MAX_XML)throw HayTvGuideFailure(HayTvGuideCause.LIMIT)
        fun byte(index:Int)=bytes.getOrNull(index)?.toInt()?.and(255)
        val charset=when {
            byte(0)==0xff&&byte(1)==0xfe->Charsets.UTF_16LE
            byte(0)==0xfe&&byte(1)==0xff->Charsets.UTF_16BE
            byte(0)==0x3c&&byte(1)==0&&byte(2)==0x3f->Charsets.UTF_16LE
            byte(0)==0&&byte(1)==0x3c&&byte(2)==0->Charsets.UTF_16BE
            else->{
                val head=String(bytes,0,minOf(bytes.size,512),Charsets.ISO_8859_1)
                val declared=Regex("""<\?xml[^>]{0,400}\bencoding\s*=\s*["']([A-Za-z0-9_-]{1,40})["']""",RegexOption.IGNORE_CASE)
                    .find(head)?.groupValues?.get(1)?.lowercase(Locale.ROOT)
                when(declared) {
                    null,"utf-8","utf8"->Charsets.UTF_8
                    "iso-8859-1","latin1","iso-8859-9","latin5","windows-1254","cp1254","windows-1252","cp1252"->java.nio.charset.Charset.forName(declared)
                    "utf-16","utf-16le","utf-16be"->java.nio.charset.Charset.forName(declared)
                    else->throw HayTvGuideFailure(HayTvGuideCause.INVALID_XML)
                }
            }
        }
        val decoded=try{charset.newDecoder().onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
            .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT).decode(java.nio.ByteBuffer.wrap(bytes)).toString().removePrefix("\uFEFF")}
        catch(_:java.nio.charset.CharacterCodingException){throw HayTvGuideFailure(HayTvGuideCause.INVALID_XML)}
        if(!decoded.trimStart().startsWith("<"))throw HayTvGuideFailure(HayTvGuideCause.INVALID_XML)
        return decoded
    }
    /** Remove only a simple external XMLTV declaration; never resolve or permit an entity subset. */
    fun safeXml(raw:String):String {
        if(raw.length>MAX_XML)throw HayTvGuideFailure(HayTvGuideCause.LIMIT)
        if(raw.contains("<!ENTITY",ignoreCase=true))throw HayTvGuideFailure(HayTvGuideCause.INVALID_XML)
        val begin=raw.indexOf("<!DOCTYPE",ignoreCase=true)
        if(begin<0)return raw
        val end=raw.indexOf('>',begin)
        if(end<0||end-begin>2048||raw.indexOf("<!DOCTYPE",begin+1,ignoreCase=true)>=0)
            throw HayTvGuideFailure(HayTvGuideCause.INVALID_XML)
        val declaration=raw.substring(begin,end+1)
        if(declaration.contains('[')||declaration.contains(']')||
            !Regex("""<!DOCTYPE\s+tv(?:\s+SYSTEM\s+(?:"[^"<>]+"|'[^'<>]+')|\s+PUBLIC\s+(?:"[^"<>]+"|'[^'<>]+')\s+(?:"[^"<>]+"|'[^'<>]+'))?\s*>""",RegexOption.IGNORE_CASE).matches(declaration))
            throw HayTvGuideFailure(HayTvGuideCause.INVALID_XML)
        return raw.removeRange(begin,end+1)
    }
    fun parser(xml:String):XmlPullParser {
        val parser=android.util.Xml.newPullParser()
        // DOCTYPE was removed explicitly. Never enable document declaration processing.
        parser.setInput(StringReader(safeXml(xml)))
        var event=parser.eventType
        while(event!=XmlPullParser.START_TAG&&event!=XmlPullParser.END_DOCUMENT)event=parser.next()
        if(event!=XmlPullParser.START_TAG||!parser.name.equals("tv",true))
            throw HayTvGuideFailure(HayTvGuideCause.INVALID_XML)
        return parser
    }
    fun cause(error:Throwable)=when(error){
        is HayTvGuideFailure->error.causeCode
        is java.net.SocketTimeoutException->HayTvGuideCause.TIMEOUT
        is java.util.zip.ZipException->HayTvGuideCause.INVALID_XML
        is java.io.EOFException->HayTvGuideCause.INVALID_XML
        is java.io.IOException->HayTvGuideCause.NETWORK
        is org.xmlpull.v1.XmlPullParserException->HayTvGuideCause.INVALID_XML
        is IllegalArgumentException->HayTvGuideCause.INVALID_XML
        else->HayTvGuideCause.UNKNOWN
    }
    fun logicalIds(entries:List<IptvEntry>,sourceId:String)=entries.asSequence()
        .filter{(it.sourceId.isBlank()||it.sourceId==sourceId)&&it.kind=="live"&&!hayRadioKind(it.kind,it.group,it.sourceId,url=it.streamUrl)}
        .map{key(it.epgId.ifBlank{it.id})}.filter{it.isNotBlank()}.toSet()
    private fun relevant(program:IptvProgram,now:Long)=program.endMillis>now-7*DAY&&program.startMillis<now+14*DAY&&
        program.endMillis>program.startMillis
    private fun current(program:IptvProgram,now:Long)=program.endMillis>now&&program.startMillis<now+14*DAY&&program.endMillis>program.startMillis
    fun report(parsed:HayTvParsedGuide,sourceId:String,now:Long,fetchedAt:Long):HayTvGuideReport{
        val valid=parsed.programs.filter{it.sourceId==sourceId&&relevant(it,now)}.distinctBy{Triple(key(it.channelId),it.startMillis,it.endMillis)}
        val partial=valid.size>MAX_VISIBLE
        // Prioritize current/next programme records instead of retaining an unlimited historical feed.
        val bounded=if(partial)valid.sortedWith(compareBy<IptvProgram>{if(current(it,now))0 else 1}.thenBy{
            if(current(it,now))maxOf(now,it.startMillis)else -it.endMillis
        }).take(MAX_VISIBLE)else valid
        val cause=when{
            parsed.rawCount==0->HayTvGuideCause.NO_PROGRAMMES
            parsed.programs.none{it.sourceId==sourceId}->HayTvGuideCause.NO_MATCH
            bounded.none{current(it,now)}->HayTvGuideCause.STALE
            else->HayTvGuideCause.READY
        }
        return HayTvGuideReport(bounded,cause,fetchedAt,partial=partial)
    }
    fun failure(cause:HayTvGuideCause)=HayTvGuideReport(emptyList(),cause,0L)
    /** Fallback fills only missing programme intervals. Primary always wins overlaps. */
    fun merge(primary:HayTvGuideReport,fallback:HayTvGuideReport,sourceId:String,now:Long):HayTvGuideReport {
        val indexes=primary.programs.filter{it.sourceId==sourceId}.groupBy{key(it.channelId)}.mapValues{(_,list)->
            val sorted=list.sortedBy{it.startMillis}
            var max=Long.MIN_VALUE
            val ends=sorted.map{max=maxOf(max,it.endMillis);max}
            sorted.map{it.startMillis} to ends
        }
        fun overlaps(row:IptvProgram):Boolean{
            val (starts,ends)=indexes[key(row.channelId)]?:return false
            var lo=0;var hi=starts.size
            while(lo<hi){val mid=(lo+hi)/2;if(starts[mid]<row.endMillis)lo=mid+1 else hi=mid}
            return lo>0&&ends[lo-1]>row.startMillis
        }
        val additions=fallback.programs.filter{it.sourceId==sourceId&&relevant(it,now)&&!overlaps(it)}
        val combined=report(HayTvParsedGuide(primary.programs+additions,primary.programs.size+additions.size),sourceId,now,
            maxOf(primary.fetchedAt,fallback.fetchedAt))
        if(additions.isEmpty())return primary.copy(fallbackCause=fallback.cause)
        val cause=if(combined.cause==HayTvGuideCause.READY)combined.cause else primary.cause
        val addedKeys=additions.map{Triple(key(it.channelId),it.startMillis,it.endMillis)}.toSet()
        val actualAdded=combined.programs.count{Triple(key(it.channelId),it.startMillis,it.endMillis) in addedKeys}
        return combined.copy(cause=cause,fallbackCount=actualAdded,partial=primary.partial||fallback.partial||combined.partial,
            primaryCause=primary.cause,fallbackCause=fallback.cause)
    }
    fun needsFallback(primary:HayTvGuideReport,entries:List<IptvEntry>,sourceId:String,now:Long):Boolean {
        val currentIds=primary.programs.asSequence().filter{it.sourceId==sourceId&&current(it,now)&&it.startMillis<now+DAY}.map{key(it.channelId)}.toSet()
        val all=logicalIds(entries,sourceId)
        return all.isNotEmpty()&&!currentIds.containsAll(all)
    }
    /** A failed fetch may retain only an exact same-scope cache no older than six hours. */
    fun retained(failure:HayTvGuideReport,cache:HayTvGuideReport?,cacheAge:Long,now:Long):HayTvGuideReport{
        if(failure.fresh||cache==null||!cache.fresh||cacheAge !in 0L until CACHE_AGE_MS)return failure
        val usable=cache.programs.filter{relevant(it,now)}
        if(usable.none{current(it,now)})return failure
        if(failure.programs.any{current(it,now)})return failure
        return failure.copy(programs=usable,fetchedAt=cache.fetchedAt,cached=true,fallbackCount=cache.fallbackCount,
            partial=cache.partial,primaryCause=failure.primaryCause,fallbackCause=failure.fallbackCause)
    }
}

/** Memory-only two-source cache; retained identity is a digest, not credentials or URL. */
internal object HayTvEpgReportMemory {
    data class Key private constructor(val sourceFingerprint:String,val catalogKey:String,val allowFallback:Boolean) {
        constructor(source:IptvSource,catalogKey:String,allowFallback:Boolean):this(fingerprint(source),catalogKey,allowFallback)
        companion object {
            private fun fingerprint(source:IptvSource):String{
                val md=java.security.MessageDigest.getInstance("SHA-256")
                for(value in listOf(source.id,source.name,source.type,source.address,source.username,source.password,source.epgUrl,
                    source.userAgent,source.referer,source.customHeaders,source.timeoutSeconds.toString(),source.portalModel,
                    source.portalSerial,source.portalDeviceId,source.portalTimeZone)){
                    val bytes=value.toByteArray(Charsets.UTF_8);md.update(java.nio.ByteBuffer.allocate(4).putInt(bytes.size).array());md.update(bytes)
                }
                return md.digest().joinToString(""){"%02x".format(Locale.ROOT,it.toInt() and 255)}
            }
        }
    }
    private data class Cached(val report:HayTvGuideReport,val elapsed:Long)
    private val cache=linkedMapOf<Key,Cached>()
    @Synchronized fun complete(key:Key,report:HayTvGuideReport):HayTvGuideReport {
        val elapsed=android.os.SystemClock.elapsedRealtime()
        cache.entries.removeAll{elapsed-it.value.elapsed !in 0L until HayTvEpgReportPolicy.CACHE_AGE_MS}
        if(report.fresh){
            cache.remove(key);cache[key]=Cached(report,elapsed)
            while(cache.size>2)cache.remove(cache.keys.first())
            return report
        }
        val old=cache[key]
        return HayTvEpgReportPolicy.retained(report,old?.report,old?.let{elapsed-it.elapsed}?:Long.MAX_VALUE,System.currentTimeMillis())
    }
}
