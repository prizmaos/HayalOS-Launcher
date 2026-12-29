package com.hayalos.launcher

import android.content.Context
import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.ceil

/**
 * Opt-in, bounded local DVR for unencrypted HLS MPEG-TS media playlists.
 * Never rewrites encryption, DRM, fragmented MP4, byte ranges or low-latency parts.
 * The rolling manifest and segments stay in the app's private cache.
 */
internal class HayTvRecordingControl {
    @Volatile var paused = false
    @Volatile var stopRequested = false
}

internal data class HayRecordingMeta(val kind:String="live",val series:String="",val season:String="",val episode:String="",val year:String="",val date:String="",val channel:String="",val quality:String="",val completion:String="") {
    fun json()=org.json.JSONObject().put("kind",kind).put("series",series).put("season",season).put("episode",episode).put("year",year).put("date",date).put("channel",channel).put("quality",quality).put("completion",completion)
}

internal class HayTvLocalTimeshift(
    context: Context,
    private val streamUrl: String,
    private val source: IptvSource?,
    private val maxWindowSeconds: Int = 600,
    private val maxBytes: Long = 128L * 1024 * 1024,
    private val recordingTitle: String? = null,
    private val recordingControl: HayTvRecordingControl? = null,
    private val recordingMeta:HayRecordingMeta=HayRecordingMeta(),
    private val vod:Boolean=false,
    recordingId:String="haytv-dvr-"+java.util.UUID.randomUUID()
) {
    private val folder = if (recordingTitle == null) File(context.cacheDir, recordingId) else HayTvRecordingStorage.folder(context, recordingId, recordingTitle, recordingMeta)
    private val manifest = File(folder, "index.m3u8")
    private val recordingContext=context.applicationContext
    private val recordingBudget=HayTvRecordingBudget.read(recordingContext)
    private val recordingTimeout=HayTvRecordingNetworkPolicy.resolve(
        if(recordingTitle!=null)HayTvRecordingNetworkPrefs.read(recordingContext)else 0,source?.timeoutSeconds,false)
    private data class Segment(val sequence: Long, val duration: Double, val url: String, val discontinuity: Boolean)
    private data class Saved(val sequence: Long, val duration: Double, val file: File, val discontinuity: Boolean)
    private val saved = java.util.ArrayDeque<Saved>()
    private var bytes = 0L
    private var nextSequence = 0L
    private var removedDiscontinuities = 0L
    private var lastSourceSequence: Long? = null
    private var targetSeconds = 0
    private var recordedQuality="HLS • tek kalite"
    private var completion="Tamamlandı"
    private var savedDuration=0.0
    private var quota:StorageCategoryQuota.Reservation?=null

    private fun origin(url: URL): String = url.protocol.lowercase(Locale.ROOT) + "://" + url.host.lowercase(Locale.ROOT) + ":" +
        (if (url.port < 0) url.defaultPort else url.port)

    private fun fetch(raw: String, limit: Int): Pair<String, ByteArray> {
        var current = URL(raw)
        val originalOrigin = origin(URL(streamUrl))
        repeat(5) {
            require(current.protocol.equals("https", true) || current.protocol.equals("http", true)) { "Yalnızca HTTP(S) HLS desteklenir." }
            val connection = current.openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = recordingTimeout.connectMs
                connection.readTimeout = recordingTimeout.readMs
                connection.instanceFollowRedirects = false
                connection.setRequestProperty("User-Agent", source?.userAgent?.takeIf { it.isNotBlank() } ?: "HayalOS")
                if (origin(current) == originalOrigin) source?.let { IptvRepository.requestHeaders(it) }?.forEach { (k, v) -> connection.setRequestProperty(k, v) }
                val status = connection.responseCode
                if (status in 300..399) {
                    val location = connection.getHeaderField("Location") ?: error("HLS yönlendirmesi geçersiz.")
                    val next = URL(current, location)
                    require(!current.protocol.equals("https", true) || next.protocol.equals("https", true)) { "Güvensiz HLS yönlendirmesi." }
                    current = next
                } else {
                    require(status in 200..299) { "HLS isteği başarısız (HTTP $status)." }
                    val data = connection.inputStream.use { input ->
                        val out = ByteArrayOutputStream()
                        val buffer = ByteArray(32 * 1024)
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            require(out.size() + n <= limit) { "HLS öğesi boyut sınırını aşıyor." }
                            out.write(buffer, 0, n)
                        }
                        out.toByteArray()
                    }
                    return current.toString() to data
                }
            } finally { connection.disconnect() }
        }
        error("Çok fazla HLS yönlendirmesi.")
    }

    private fun lines(text: String): List<String> {
        val result = text.removePrefix("\uFEFF").lineSequence().map { it.trim() }.filter { it.isNotBlank() }.toList()
        require(result.firstOrNull() == "#EXTM3U") { "Kaynak HLS listesi değil." }
        require(result.none { (it.startsWith("#EXT-X-KEY:") && !it.contains("METHOD=NONE")) ||
            it.startsWith("#EXT-X-SESSION-KEY:") || it.startsWith("#EXT-X-MAP:") ||
            it.startsWith("#EXT-X-BYTERANGE:") || it.startsWith("#EXT-X-PART:") ||
            it.startsWith("#EXT-X-GAP") }) { "Yerel Timeshift yalnızca şifresiz, standart MPEG-TS HLS yayınlarını destekler." }
        return result
    }

    private fun mediaPlaylist(): String {
        val (address, data) = fetch(streamUrl, 1024 * 1024)
        val list = lines(data.toString(Charsets.UTF_8))
        data class Variant(val url:String,val height:Int,val bandwidth:Long)
        val variants=list.mapIndexedNotNull{index,line->
            if(!line.startsWith("#EXT-X-STREAM-INF:")||line.contains("AUDIO="))return@mapIndexedNotNull null
            val variant=list.getOrNull(index+1)?.takeIf{!it.startsWith("#")}?:return@mapIndexedNotNull null
            val height=Regex("(?:^|,)RESOLUTION=[0-9]+x([0-9]+)",RegexOption.IGNORE_CASE).find(line.substringAfter(':'))?.groupValues?.get(1)?.toIntOrNull()?:0
            val bandwidth=Regex("(?:^|,)BANDWIDTH=([0-9]+)").find(line.substringAfter(':'))?.groupValues?.get(1)?.toLongOrNull()?:0L
            Variant(variant,height,bandwidth)
        }
        if(variants.isNotEmpty()){
            val quality=if(recordingTitle!=null)recordingBudget.quality else HayTvRecordingQualityPolicy.Quality.BEST
            val best=HayTvRecordingQualityPolicy.select(quality,variants.mapIndexed{index,v->HayTvRecordingQualityPolicy.Variant(index,v.height,v.bandwidth)})
                ?:error("Seçilen kayıt kalitesi için uygun HLS varyantı bulunamadı.")
            recordedQuality=HayTvRecordingQualityPolicy.label(best)
            return URL(URL(address),variants[best.index].url).toString()
        }
        require(list.none { it.startsWith("#EXT-X-STREAM-INF:") }) { "Ayrı ses kanallı HLS yerel Timeshift için desteklenmiyor." }
        return address
    }

    private fun parse(address: String, text: String): List<Segment> {
        val list = lines(text)
        require(vod || list.none { it.startsWith("#EXT-X-ENDLIST") }) { "Bu HLS kaynağı canlı yayın değil." }
        val first = list.firstOrNull { it.startsWith("#EXT-X-MEDIA-SEQUENCE:") }?.substringAfter(':')?.toLongOrNull() ?: 0L
        val target = list.firstOrNull { it.startsWith("#EXT-X-TARGETDURATION:") }?.substringAfter(':')?.toIntOrNull() ?: 6
        require(target in 1..120) { "HLS hedef süresi geçersiz." }
        if (targetSeconds == 0) targetSeconds = target
        require(target <= targetSeconds) { "HLS hedef süresi değişti." }
        var duration = 0.0
        var discontinuity = false
        val output = mutableListOf<Segment>()
        for (line in list) {
            when {
                line.startsWith("#EXTINF:") -> duration = line.substringAfter(':').substringBefore(',').toDoubleOrNull() ?: 0.0
                line == "#EXT-X-DISCONTINUITY" -> discontinuity = true
                !line.startsWith("#") && duration > 0.0 -> {
                    require(duration.isFinite() && ceil(duration).toInt() <= targetSeconds + 1) { "HLS parça süresi geçersiz." }
                    output.add(Segment(first + output.size, duration, URL(URL(address), line).toString(), discontinuity))
                    duration = 0.0
                    discontinuity = false
                }
            }
        }
        return output
    }

    private suspend fun store(segment: Segment) {
        val (_, data) = fetch(segment.url, 16 * 1024 * 1024)
        // TS sync-byte check; reject fMP4, encrypted and unknown formats.
        require(data.size >= 377 && data[0] == 0x47.toByte() && data[188] == 0x47.toByte() && data[376] == 0x47.toByte()) {
            "Yayın parçası MPEG-TS biçiminde değil."
        }
        val file = File(folder, "s-" + nextSequence + ".ts")
        if (recordingTitle != null) {
            if(saved.size>=11990||bytes+data.size>minOf(maxBytes,recordingBudget.capBytes))throw HayTvRecordingSpaceException("Kayıt boyut veya parça sınırına ulaşıldı.")
            val temp=File(folder,"s-$nextSequence.part")
            try{
                HayTvRecordingBudget.withWriteSpace(folder,recordingBudget,data.size.toLong()){
                    temp.writeBytes(data)
                    check(!file.exists()&&temp.renameTo(file)){"Kayıt parçası tamamlanamadı."}
                }
            }finally{temp.delete()}
            check(quota?.written(data.size.toLong())==true){"Kayıt kota rezervasyonu kayboldu."}
        }else file.writeBytes(data)
        val jump = lastSourceSequence?.let { segment.sequence != it + 1L } ?: false
        saved.add(Saved(nextSequence++, segment.duration, file, segment.discontinuity || jump))
        lastSourceSequence = segment.sequence
        bytes += data.size
        savedDuration+=segment.duration
        var seconds = savedDuration
        while (recordingTitle == null && saved.size > 3 && (seconds > maxWindowSeconds || bytes > maxBytes || saved.size > 300)) {
            val old = saved.removeFirst()
            seconds -= old.duration
            savedDuration-=old.duration
            bytes -= old.file.length()
            if (old.discontinuity) removedDiscontinuities++
            old.file.delete()
        }
        require(bytes <= maxBytes) { "Yerel Timeshift depolama sınırına ulaştı." }
    }

    private fun publish(finalized: Boolean = false) {
        val first = saved.peekFirst() ?: return
        val value = buildString {
            append("#EXTM3U\n#EXT-X-VERSION:3\n")
            append("#EXT-X-TARGETDURATION:").append(targetSeconds + 1).append('\n')
            append("#EXT-X-MEDIA-SEQUENCE:").append(first.sequence).append('\n')
            append("#EXT-X-DISCONTINUITY-SEQUENCE:").append(removedDiscontinuities).append('\n')
            saved.forEach { item ->
                if (item.discontinuity) append("#EXT-X-DISCONTINUITY\n")
                append("#EXTINF:").append(String.format(Locale.US, "%.3f", item.duration)).append(",\n")
                append(item.file.name).append('\n')
            }
            if (finalized) append("#EXT-X-ENDLIST\n")
        }
        val temp = File(folder, "index.tmp")
        val data=value.toByteArray(Charsets.UTF_8)
        fun write(){try{temp.writeBytes(data);check(temp.renameTo(manifest)){"Yerel yayın listesi güncellenemedi."}}finally{temp.delete()}}
        if(recordingTitle!=null)HayTvRecordingBudget.withFinalizationSpace(folder,recordingBudget,data.size.toLong(),::write)
        else write()
    }

    suspend fun record(onReady: suspend (String) -> Unit) = withContext(Dispatchers.IO) {
        if(recordingTitle!=null){
            require(!File(folder,"title.txt").isFile){"Bu kayıt zaten tamamlandı."}
            HayTvRecordingBudget.requireStart(recordingContext,recordingBudget)
        }
        if(recordingTitle!=null)quota=StorageCategoryQuota.tryReserveGrowth(recordingContext,"recordings",recordingBudget.capBytes+HayTvRecordingBudgetPolicy.FINALIZATION_BYTES)
            ?:throw HayTvRecordingSpaceException("Yerel toplam kayıt kotasında yeterli rezerv alanı yok.")
        var prepared=false
        try {
            HayTvRecordings.prepareRecordingFolder(folder, "Yerel Timeshift klasörü oluşturulamadı.");prepared=true
            val media = mediaPlaylist()
            var ready = false
            var lastNew = SystemClock.elapsedRealtime()
            var observedSequence: Long? = null
            while (recordingControl?.stopRequested != true) {
                val (address, data) = fetch(media, 1024 * 1024)
                val playlistText=data.toString(Charsets.UTF_8)
                val entries = parse(address, playlistText)
                if(vod)require(playlistText.lineSequence().any{it.trim()=="#EXT-X-ENDLIST"}){"Tamamlanmış VOD listesi gerekli."}
                val last = if(recordingControl != null) observedSequence else lastSourceSequence
                val fresh = if (last == null) {if(vod)entries else entries.takeLast(3)} else entries.filter { it.sequence > last }
                for (segment in fresh) {
                    if (recordingControl?.stopRequested == true) break
                    while(vod&&recordingControl?.paused==true&&recordingControl.stopRequested!=true)delay(200)
                    if(recordingControl?.stopRequested==true)break
                    if (recordingControl?.paused == true) {
                        observedSequence=segment.sequence;lastNew=SystemClock.elapsedRealtime();continue
                    }
                    if (recordingTitle != null && savedDuration >= maxWindowSeconds){if(vod)completion="Kısmi • süre sınırı";return@withContext}
                    store(segment)
                    observedSequence=segment.sequence
                    lastNew = SystemClock.elapsedRealtime()
                }
                if(recordingControl?.paused == true)lastNew=SystemClock.elapsedRealtime()
                if (saved.isNotEmpty()) publish()
                if (!ready && saved.size >= 3) {
                    ready = true
                    withContext(Dispatchers.Main) { onReady(android.net.Uri.fromFile(manifest).toString()) }
                }
                if(vod||recordingControl?.stopRequested == true)break
                require(SystemClock.elapsedRealtime() - lastNew < 45_000L) { "Yerel canlı yayın güncellenmiyor." }
                delay((targetSeconds * 500L).coerceIn(1000L, 6000L))
            }
        } catch(cancel:kotlinx.coroutines.CancellationException){
            completion="Kısmi • işlem kesildi"
            throw cancel
        } catch(error:Exception){
            completion=if(error is HayTvRecordingSpaceException)"Kısmi • boyut veya alan sınırı" else "Kısmi • yayın veya cihaz hatası"
            throw error
        } finally {
            try {
            if(recordingTitle!=null&&saved.isNotEmpty()){
                try{
                    if(vod&&recordingControl?.stopRequested==true&&completion=="Tamamlandı")completion="Kısmi • VOD durduruldu"
                    publish(finalized=true)
                    HayTvRecordings.writeFinalMetadata(folder,recordingBudget,recordingMeta.copy(quality=recordedQuality,completion=completion),recordingTitle)
                }catch(error:Exception){
                    // Never delete already acquired TS segments if the disk fills during finalization.
                    // The missing title marker keeps the incomplete directory out of completed exports.
                    if(completion!="Kısmi • işlem kesildi")throw HayTvRecordingSpaceException("Kayıt sonlandırılamadı; yerel bölümler korundu.")
                }
            }else if(prepared){if(recordingTitle==null)folder.deleteRecursively() else if(folder.listFiles()?.isEmpty()==true)folder.delete()}
            }finally{quota?.close();quota=null}
        }
    }
}

internal data class HayTvRecording(val id: String, val title: String, val uri: String, val bytes: Long, val created: Long,val meta:HayRecordingMeta=HayRecordingMeta())
internal object HayTvRecordings {
    private fun root(context: Context) = File(context.filesDir, "haytv_recordings")
    fun directExtension(url:String):String?=runCatching{
        val parsed=URL(url)
        if(parsed.protocol!="https")null else parsed.path.substringAfterLast('.',"").lowercase(Locale.ROOT).takeIf{it in setOf("mp4","mkv","mov","webm")}
    }.getOrNull()
    fun prepareRecordingFolder(folder: File, errorMessage: String = "Kayıt klasörü oluşturulamadı.") {
        require(!folder.exists()||(folder.isDirectory&&folder.listFiles()?.isEmpty()==true)){"Önceki kayıt klasörü korunuyor; üzerine yazılmadı."}
        require(folder.isDirectory||folder.mkdirs()){errorMessage}
    }
    internal fun writeFinalMetadata(folder:File,budget:HayTvRecordingBudgetPolicy.Settings,meta:HayRecordingMeta,title:String){
        val items=listOf("metadata.json" to meta.json().toString(),"title.txt" to title.take(200))
        val data=items.map{(name,value)->name to value.toByteArray(Charsets.UTF_8)}
        HayTvRecordingBudget.withFinalizationSpace(folder,budget,data.sumOf{it.second.size.toLong()}){
            for((name,bytes) in data){
                val target=File(folder,name);val temp=File(folder,"$name.pending")
                try{temp.writeBytes(bytes);check(temp.renameTo(target)){"Kayıt bilgisi tamamlanamadı."}}finally{temp.delete()}
            }
        }
    }
    fun incompleteCount(context:Context):Int=root(context).walkTopDown().maxDepth(8).count{folder->
        folder.isDirectory&&HayTvRecordingStorage.validId(folder.name)&&!File(folder,"title.txt").isFile&&
            folder.listFiles().orEmpty().any{it.isFile&&it.name.matches(Regex("s-[0-9]+[.]ts"))}
    }
    suspend fun saveDirect(context:Context,url:String,source:IptvSource?,title:String,meta:HayRecordingMeta,control:HayTvRecordingControl,recordingId:String="haytv-dvr-"+java.util.UUID.randomUUID())=withContext(Dispatchers.IO){
        val ext=directExtension(url)?:error("Doğrudan HTTPS video dosyası gerekli.")
        val folder=HayTvRecordingStorage.folder(context,recordingId,title,meta)
        val recordingBudget=HayTvRecordingBudget.read(context)
        val directTimeout=HayTvRecordingNetworkPolicy.resolve(HayTvRecordingNetworkPrefs.read(context),source?.timeoutSeconds,true)
        require(!File(folder,"title.txt").isFile){"Bu kayıt zaten tamamlandı."}
        HayTvRecordingBudget.requireStart(context,recordingBudget)
        val reservation=StorageCategoryQuota.tryReserveGrowth(context,"recordings",recordingBudget.capBytes+HayTvRecordingBudgetPolicy.FINALIZATION_BYTES)
            ?:throw HayTvRecordingSpaceException("Yerel toplam kayıt kotasında yeterli rezerv alanı yok.")
        var prepared=false
        var completed=false
        var connectionToClose:HttpURLConnection?=null
        try{
            prepareRecordingFolder(folder);prepared=true
            val target=File(folder,"video."+ext)
            val connection=URL(url).openConnection() as HttpURLConnection
            connectionToClose=connection
            connection.connectTimeout=directTimeout.connectMs;connection.readTimeout=directTimeout.readMs;connection.instanceFollowRedirects=false
            connection.setRequestProperty("User-Agent",source?.userAgent?.ifBlank{"HayalOS"}?:"HayalOS")
            source?.let{IptvRepository.requestHeaders(it)}?.forEach{(k,v)->connection.setRequestProperty(k,v)}
            require(connection.responseCode==200){"Dosya sunucusu doğrudan indirmeye izin vermiyor."}
            val mime=connection.contentType.orEmpty().substringBefore(';').lowercase(Locale.ROOT)
            require(mime.startsWith("video/")||mime in setOf("application/octet-stream","application/x-matroska")){"Video dosyası türü doğrulanamadı."}
            val cap=recordingBudget.capBytes
            val declared=connection.contentLengthLong
            require(declared<=cap){"Dosya seçili kayıt boyut sınırını aşıyor."}
            if(declared>0)require(HayTvRecordingBudgetPolicy.canWriteMedia(recordingBudget,folder.usableSpace,declared)){"Bu dosya için ayrılan boş alan yetersiz."}
            connection.inputStream.use{input->target.outputStream().buffered().use{out->
                val buffer=ByteArray(128*1024);var count=0L
                while(true){
                    kotlinx.coroutines.currentCoroutineContext().ensureActive()
                    while(control.paused&&!control.stopRequested)delay(200)
                    if(control.stopRequested)throw kotlinx.coroutines.CancellationException("Kayıt sonlandırıldı")
                    val n=input.read(buffer);if(n<0)break
                    count+=n;require(count<=cap){"Kayıt boyut sınırı."}
                    HayTvRecordingBudget.withWriteSpace(folder,recordingBudget,n.toLong()){out.write(buffer,0,n);out.flush()}
                    check(reservation.written(n.toLong())){"Kayıt kota rezervasyonu kayboldu."}
                }
                require(count>0&&(declared<0||count==declared)){"Eksik video dosyası."}
            }}
            writeFinalMetadata(folder,recordingBudget,meta.copy(quality="Doğrudan "+ext.uppercase(Locale.ROOT),completion="Tamamlandı"),title);completed=true
        }finally{try{connectionToClose?.disconnect();if(prepared&&!completed)folder.deleteRecursively()}finally{reservation.close()}}
    }
    fun list(context: Context): List<HayTvRecording> = root(context).walkTopDown().maxDepth(8).filter { it.isDirectory && HayTvRecordingStorage.validId(it.name) }.mapNotNull { folder ->
        val manifest = File(folder, "index.m3u8").takeIf{it.isFile}?:folder.listFiles().orEmpty().firstOrNull{it.isFile&&it.name.matches(Regex("video[.](mp4|mkv|mov|webm)"))}?:return@mapNotNull null
        val title = File(folder, "title.txt")
        if (!folder.isDirectory || !title.isFile) return@mapNotNull null
        val meta=runCatching{org.json.JSONObject(File(folder,"metadata.json").readText())}.getOrNull()
        HayTvRecording(folder.name, title.readText().take(200), android.net.Uri.fromFile(manifest).toString(), folder.listFiles().orEmpty().sumOf { it.length() }, title.lastModified(),HayRecordingMeta(meta?.optString("kind","live")?:"live",meta?.optString("series").orEmpty(),meta?.optString("season").orEmpty(),meta?.optString("episode").orEmpty(),meta?.optString("year").orEmpty(),meta?.optString("date").orEmpty(),meta?.optString("channel").orEmpty(),meta?.optString("quality").orEmpty().take(80),meta?.optString("completion").orEmpty().take(80)))
    }.sortedByDescending { it.created }.toList()
    private fun safeName(value:String)=value.replace(Regex("[^\\p{L}\\p{N} ._-]"),"_").trim('.',' ').take(80).ifBlank{"Bilinmiyor"}
    suspend fun export(context:Context,uri:android.net.Uri,ids:Set<String>)=withContext(Dispatchers.IO){
        val records=list(context).filter{it.id in ids}
        require(records.isNotEmpty()){"Yedeklenecek kayıt yok."}
        val stream=context.contentResolver.openOutputStream(uri,"w")?:error("Hedef açılamadı.")
        java.util.zip.ZipOutputStream(stream.buffered()).use{zip->
            zip.setLevel(0)
            for(record in records){
                val meta=record.meta
                val section=when(meta.kind){"movie"->"Filmler";"episode"->"Diziler/"+safeName(meta.series)+"/Sezon "+safeName(meta.season);else->"TV"}
                val folder=HayTvRecordingStorage.find(context,record.id)?:continue
                val prefix=folder.relativeTo(root(context)).invariantSeparatorsPath+"/"
                for(file in folder.listFiles().orEmpty().filter{it.isFile&&(it.name in setOf("title.txt","metadata.json","index.m3u8")||it.name.matches(Regex("s-[0-9]+[.]ts"))||it.name.matches(Regex("video[.](mp4|mkv|mov|webm)")))}){
                    kotlinx.coroutines.currentCoroutineContext().ensureActive()
                    zip.putNextEntry(java.util.zip.ZipEntry(prefix+file.name));file.inputStream().use{it.copyTo(zip,128*1024)};zip.closeEntry()
                }
            }
        }
        records.size
    }
    fun delete(context: Context, id: String): Boolean {
        if (!id.matches(Regex("haytv-dvr-[0-9a-fA-F-]{36}"))) return false
        return HayTvRecordingStorage.find(context,id)?.deleteRecursively() ?: false
    }
}
