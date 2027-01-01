package com.hayalos.launcher

import android.accounts.Account
import android.content.Context
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Tasks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.HttpUrl
import java.io.IOException
import java.io.RandomAccessFile
import java.security.MessageDigest
import androidx.work.*
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.pm.ServiceInfo
import android.os.Build
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.io.File
import kotlin.coroutines.coroutineContext

/** Drive file scope: recordings only, never access arbitrary files or store OAuth tokens. */
internal object HayTvDriveRecording {
    const val PREFIX="drive:"
    private const val SCOPE="https://www.googleapis.com/auth/drive.file"
    private val jsonType="application/json; charset=utf-8".toMediaType()
    private val client=OkHttpClient.Builder().connectTimeout(20,TimeUnit.SECONDS)
        .readTimeout(120,TimeUnit.SECONDS).writeTimeout(120,TimeUnit.SECONDS)
        .followRedirects(false).followSslRedirects(false).build()

    fun authorization(account:String):AuthorizationRequest=AuthorizationRequest.builder()
        .setAccount(Account(account,"com.google")).setRequestedScopes(listOf(Scope(SCOPE))).build()

    fun granted(result:AuthorizationResult):Boolean = !result.accessToken.isNullOrBlank() && SCOPE in result.grantedScopes

    private class DriveAuthorizationRequired : IllegalStateException("Google Drive hesabını tekrar yetkilendir.")
    private class DriveUnauthorized : IOException("Google Drive oturumu yenilenmeli.")

    private fun token(ctx:Context,account:String):String{
        val result=Tasks.await(Identity.getAuthorizationClient(ctx).authorize(authorization(account)),30,TimeUnit.SECONDS)
        if(result.hasResolution()||!granted(result))throw DriveAuthorizationRequired()
        return result.accessToken!!
    }
    private suspend fun <T> authorized(ctx:Context,account:String,action:suspend(String)->T):T{
        try{return action(token(ctx,account))}
        catch(_:DriveUnauthorized){return try{action(token(ctx,account))}catch(_:DriveUnauthorized){throw DriveAuthorizationRequired()}}
    }

    private fun retryableHttp(code:Int)=code==408||code==429||code in 500..599
    private fun request(url:String,access:String)=Request.Builder().url(url).header("Authorization","Bearer "+access)
    private fun escaped(value:String)=value.replace("\\","\\\\").replace("'","\\'")
    private fun listNamed(access:String,parent:String,name:String):List<HayTvDriveLookupPolicy.Entry>{
        val q="'"+escaped(parent)+"' in parents and name = '"+escaped(name)+"' and trashed = false"
        return HayTvDriveLookupPolicy.collect { pageToken ->
            val url="https://www.googleapis.com/drive/v3/files".toHttpUrl().newBuilder()
                .addQueryParameter("q",q).addQueryParameter("spaces","drive")
                .addQueryParameter("fields","nextPageToken,incompleteSearch,files(id,mimeType,size,md5Checksum)")
                .addQueryParameter("pageSize",HayTvDriveLookupPolicy.PAGE_SIZE.toString()).apply{
                    if(pageToken!=null)addQueryParameter("pageToken",pageToken)
                }.build()
            client.newCall(Request.Builder().url(url).header("Authorization","Bearer "+access).build()).execute().use{response->
                if(response.code==401)throw DriveUnauthorized()
                if(retryableHttp(response.code))throw IOException("Drive hedef sorgusu geçici olarak başarısız.")
                if(!response.isSuccessful)throw HayTvDriveLookupPolicy.DestinationException("Drive hedef sorgusu başarısız (HTTP ${response.code}).")
                val body=response.body?:throw HayTvDriveLookupPolicy.DestinationException("Drive hedef yanıtı boş.")
                val limit=512*1024
                if(body.contentLength()>limit)throw HayTvDriveLookupPolicy.DestinationException("Drive hedef yanıtı çok büyük.")
                val out=java.io.ByteArrayOutputStream()
                val buffer=ByteArray(8192)
                body.byteStream().use{input->
                    while(true){
                        val n=input.read(buffer,0,minOf(buffer.size,limit-out.size()+1))
                        if(n<0)break
                        if(n==0||out.size()+n>limit)throw HayTvDriveLookupPolicy.DestinationException("Drive hedef yanıtı çok büyük.")
                        out.write(buffer,0,n)
                    }
                }
                try{
                    val result=JSONObject(out.toString("UTF-8"))
                    if(!result.has("files")&&!result.has("incompleteSearch")&&!result.has("nextPageToken"))
                        throw HayTvDriveLookupPolicy.DestinationException("Drive hedef yanıtı doğrulanamadı.")
                    val files=if(result.has("files"))result.getJSONArray("files") else org.json.JSONArray()
                    val entries=(0 until files.length()).map{index->
                        val file=files.getJSONObject(index)
                        HayTvDriveLookupPolicy.Entry(file.getString("id"),
                            file.optString("mimeType").takeIf{it.isNotBlank()},
                            file.optString("size").toLongOrNull(),
                            file.optString("md5Checksum").takeIf{it.isNotBlank()})
                    }
                    HayTvDriveLookupPolicy.Page(entries,
                        if(result.has("nextPageToken"))result.getString("nextPageToken").takeIf{it.isNotEmpty()} else null,
                        if(result.has("incompleteSearch"))result.getBoolean("incompleteSearch") else false)
                }catch(_:org.json.JSONException){
                    throw HayTvDriveLookupPolicy.DestinationException("Drive hedef yanıtı doğrulanamadı.")
                }
            }
        }
    }
    @Synchronized private fun folder(access:String,parent:String,name:String):String{
        HayTvDriveLookupPolicy.existingFolder(listNamed(access,parent,name))?.let{return it}
        val metadata=JSONObject().put("name",name).put("mimeType",HayTvDriveLookupPolicy.FOLDER_MIME).put("parents",org.json.JSONArray().put(parent))
        return client.newCall(request("https://www.googleapis.com/drive/v3/files?fields=id",access).post(metadata.toString().toRequestBody(jsonType)).build()).execute().use{response->
            if(response.code==401)throw DriveUnauthorized()
            if(retryableHttp(response.code))throw IOException("Drive klasörü geçici olarak oluşturulamadı.")
            if(!response.isSuccessful)throw HayTvDriveLookupPolicy.DestinationException("Drive klasörü oluşturulamadı (HTTP ${response.code}).")
            val id=JSONObject(response.body?.string().orEmpty()).getString("id")
            if(!HayTvDriveLookupPolicy.validId(id))throw HayTvDriveLookupPolicy.DestinationException("Drive klasör kimliği doğrulanamadı.")
            id
        }
    }
    private suspend fun digest(file:File):String {
        val md=MessageDigest.getInstance("MD5")
        file.inputStream().use{input->
            val buffer=ByteArray(128*1024)
            while(true){coroutineContext.ensureActive();val n=input.read(buffer);if(n<0)break;md.update(buffer,0,n)}
        }
        return md.digest().joinToString(""){"%02x".format(it.toInt() and 255)}
    }
    private fun alreadyUploaded(access:String,parent:String,file:File,md5:String):Boolean=
        HayTvDriveLookupPolicy.alreadyUploaded(listNamed(access,parent,file.name),file.length(),md5)
    private data class UploadProgress(val code:Int,val range:String?,val body:String)
    private fun putChunk(url:HttpUrl,access:String,bytes:ByteArray,mime:String,range:String?):UploadProgress{
        val builder=Request.Builder().url(url).header("Authorization","Bearer "+access)
            .put(bytes.toRequestBody(mime.toMediaType()))
        if(range!=null)builder.header("Content-Range",range)
        return client.newCall(builder.build()).execute().use{r->UploadProgress(r.code,r.header("Range"),r.body?.string().orEmpty())}
    }
    private fun acceptedOffset(progress:UploadProgress,total:Long):Long{
        val range=progress.range?:return 0L
        val end=Regex("^bytes=0-([0-9]+)$").matchEntire(range)?.groupValues?.get(1)?.toLongOrNull()
            ?:error("Drive aktarım aralığı geçersiz.")
        require(end in 0 until total){"Drive aktarım aralığı dosya sınırını aşıyor."}
        return end+1
    }
    private fun verifyComplete(progress:UploadProgress,total:Long,md5:String){
        val data=JSONObject(progress.body)
        check(data.optString("id").isNotBlank()&&data.optLong("size",-1L)==total&&data.optString("md5Checksum").equals(md5,true)){
            "Drive dosya bütünlüğü doğrulanamadı."
        }
    }
    internal fun isValidResumableUrl(rawUrl: String): Boolean = runCatching {
        val url = rawUrl.toHttpUrl()
        url.isHttps && url.host in setOf("www.googleapis.com", "upload.googleapis.com") &&
            url.port==443 && url.encodedPath=="/upload/drive/v3/files" &&
            !url.queryParameter("upload_id").isNullOrBlank() && url.fragment==null &&
            url.username.isEmpty() && url.password.isEmpty()
    }.getOrDefault(false)

    internal fun shouldClearResumableSession(httpCode: Int): Boolean =
        httpCode in 200..299 || httpCode == 404 || httpCode == 410

    internal fun shouldRefreshAuth(code: Int, hasRefresher: Boolean, alreadyRetried: Boolean): Boolean =
        code == 401 && hasRefresher && !alreadyRetried

    private const val SESSION_TTL_MS = 24L * 60L * 60L * 1000L

    private fun readSavedSession(ctx: Context?, key: String, nowMs: Long = System.currentTimeMillis()): String? {
        ctx ?: return null
        return runCatching {
            val raw = prefs(ctx).getString(key, null) ?: return null
            val parts = raw.split('|', limit = 2)
            val savedAt = parts.getOrNull(0)?.toLongOrNull() ?: return null
            val url = parts.getOrNull(1).orEmpty()
            if (nowMs - savedAt in 0..SESSION_TTL_MS && isValidResumableUrl(url)) url else null
        }.getOrNull()
    }

    private fun saveSession(ctx: Context?, key: String, url: String, nowMs: Long = System.currentTimeMillis()) {
        ctx ?: return
        if (!isValidResumableUrl(url)) return
        prefs(ctx).edit().putString(key, "$nowMs|$url").apply()
    }

    private fun clearSession(ctx: Context?, key: String) {
        ctx ?: return
        prefs(ctx).edit().remove(key).apply()
    }

    private suspend fun upload(
        ctx: Context?,
        access: String,
        account: String,
        parent: String,
        file: File,
        refreshAccess: (() -> String)? = null,
        onProgress: (Long) -> Unit
    ) {
        var currentAccess = access
        var retriedAuth = false
        val total = file.length()
        val modified = file.lastModified()
        val md5 = digest(file)
        require(file.length()==total&&file.lastModified()==modified){"Yerel kayıt dosyası değişti."}
        val sKey = HayTvRecordingTransferPolicy.sessionKey(account,parent,file.name,total,md5)
        if (alreadyUploaded(currentAccess, parent, file, md5)) {
            require(file.length()==total&&file.lastModified()==modified){"Yerel kayıt dosyası değişti."}
            clearSession(ctx, sKey)
            onProgress(total)
            return
        }
        val mime = when (file.extension) {
            "m3u8" -> "application/vnd.apple.mpegurl"
            "ts" -> "video/mp2t"
            "mp4" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "mov" -> "video/quicktime"
            "webm" -> "video/webm"
            "json" -> "application/json"
            else -> "text/plain"
        }
        val savedLocation = readSavedSession(ctx, sKey)
        val location = if (savedLocation != null) {
            savedLocation
        } else {
            val metadata = JSONObject().put("name", file.name).put("parents", org.json.JSONArray().put(parent))
            var created: String? = null
            while (created == null) {
                val (code, headerLocation, ok) = client.newCall(
                    request("https://www.googleapis.com/upload/drive/v3/files?uploadType=resumable&fields=id,size,md5Checksum", currentAccess)
                        .header("X-Upload-Content-Type", mime)
                        .header("X-Upload-Content-Length", total.toString())
                        .post(metadata.toString().toRequestBody(jsonType)).build()
                ).execute().use { response ->
                    Triple(response.code, response.header("Location"), response.isSuccessful)
                }
                if (shouldRefreshAuth(code, refreshAccess != null, retriedAuth)) {
                    currentAccess = refreshAccess!!.invoke()
                    retriedAuth = true
                    continue
                }
                if (code==401)throw DriveAuthorizationRequired()
                if (retryableHttp(code)) throw IOException("Drive geçici olarak erişilemiyor.")
                check(ok) { "Drive aktarımı başlatılamadı ($code)." }
                created = headerLocation ?: error("Drive aktarım adresi yok.")
            }
            require(isValidResumableUrl(created)) { "Geçersiz Drive aktarım adresi." }
            saveSession(ctx, sKey, created)
            created
        }
        val url = location.toHttpUrl()
        var offset = 0L
        var failures = 0
        var probe = savedLocation != null
        RandomAccessFile(file, "r").use { input ->
            while (true) {
                coroutineContext.ensureActive()
                if (failures >= 5) throw IOException("Drive aktarımı kesildi; yeniden denenecek.")
                val progress = try {
                    if (probe) putChunk(url, currentAccess, ByteArray(0), mime, "bytes */$total")
                    else {
                        val count = minOf(4L * 1024 * 1024, total - offset).toInt()
                        val bytes = ByteArray(count)
                        input.seek(offset)
                        input.readFully(bytes)
                        putChunk(url, currentAccess, bytes, mime, if (total == 0L) null else "bytes $offset-${offset + count - 1}/$total")
                    }
                } catch (error: IOException) {
                    failures++
                    probe = true
                    delay(1000L shl failures.coerceAtMost(4))
                    continue
                }
                when {
                    progress.code in 200..299 -> {
                        verifyComplete(progress, total, md5)
                        require(file.length()==total&&file.lastModified()==modified){"Yerel kayıt dosyası değişti."}
                        clearSession(ctx, sKey)
                        onProgress(total)
                        return
                    }
                    progress.code == 308 -> {
                        retriedAuth = false
                        val next = acceptedOffset(progress, total)
                        require(next >= offset) { "Drive aktarım konumu geri gitti." }
                        if (next > offset) failures = 0 else if (!probe) failures++
                        offset = next
                        onProgress(offset)
                        probe = offset == total
                        if (probe) { failures++; delay(1000L) }
                    }
                    progress.code == 401 -> {
                        if (shouldRefreshAuth(progress.code, refreshAccess != null, retriedAuth)) {
                            currentAccess = refreshAccess!!.invoke()
                            retriedAuth = true
                            probe = true
                            continue
                        }
                        throw DriveAuthorizationRequired()
                    }
                    retryableHttp(progress.code) -> {
                        failures++
                        probe = true
                        delay(1000L shl failures.coerceAtMost(4))
                    }
                    shouldClearResumableSession(progress.code) -> {
                        clearSession(ctx, sKey)
                        throw IOException("Drive aktarım oturumu sona erdi.")
                    }
                    else -> error("Drive aktarımı tamamlanamadı (${progress.code}).")
                }
            }
        }
    }
    suspend fun copy(ctx:Context,account:String,id:String)=withContext(Dispatchers.IO){
        require(HayTvRecordingTransferPolicy.target(PREFIX+account)==HayTvRecordingTransferPolicy.Target.DRIVE)
        val local=HayTvRecordingStorage.find(ctx,id)?:error("Yerel kayıt bulunamadı.")
        val files=HayTvRecordingStorage.completedFiles(ctx,id)
        val parts=local.relativeTo(HayTvRecordingStorage.root(ctx)).invariantSeparatorsPath.split("/")
        var dest=authorized(ctx,account){access->folder(access,"root","HayalOS Kayıtlar")}
        for(part in parts){
            coroutineContext.ensureActive()
            val parent=dest
            dest=authorized(ctx,account){access->folder(access,parent,part)}
        }
        val totalBytes=files.sumOf{it.length()}.coerceAtLeast(1L)
        var completedBytes=0L
        var lastPercent=-1
        files.forEachIndexed{index,file->
            coroutineContext.ensureActive()
            authorized(ctx,account){access->
                upload(ctx,access,account,dest,file,refreshAccess = { token(ctx,account) }){accepted->
                    // Server-confirmed offsets, not bytes merely written to the socket.
                    val percent=(((completedBytes+accepted).toDouble()/totalBytes)*100).toInt().coerceIn(0,99)
                    if(percent!=lastPercent){
                        status(ctx,id,"Google Drive aktarılıyor: %"+percent+" · "+(index+1)+"/"+files.size+" dosya")
                        lastPercent=percent
                    }
                }
            }
            completedBytes+=file.length()
        }
    }

    private fun prefs(ctx:Context)=ctx.getSharedPreferences("haytv_drive_uploads",Context.MODE_PRIVATE)
    fun status(ctx:Context,id:String):String=prefs(ctx).getString(id,"").orEmpty()
    fun status(ctx:Context,id:String,value:String){prefs(ctx).edit().putString(id,value).apply()}

    private val queueLock=Mutex()
    fun pendingTarget(ctx:Context,id:String):String?=
        prefs(ctx).getString("target:"+id,null)?.takeIf{HayTvRecordingTransferPolicy.target(it)!=null}
    fun clearPendingTarget(ctx:Context,id:String){prefs(ctx).edit().remove("target:"+id).apply()}

    /** Existing unique-work identity is retained so older queued Drive jobs
     * cannot race a newly selected destination for the same recording. */
    suspend fun enqueue(ctx:Context,account:String,id:String):Boolean=enqueueTarget(ctx,PREFIX+account,id)
    suspend fun enqueueTarget(ctx:Context,target:String,id:String):Boolean=withContext(Dispatchers.IO){
        val kind=HayTvRecordingTransferPolicy.target(target)?:error("Kayıt hedefi geçersiz.")
        require(HayTvRecordingStorage.validId(id))
        HayTvRecordingStorage.completedFiles(ctx,id)
        queueLock.withLock {
            val manager=WorkManager.getInstance(ctx)
            val name="haytv-drive-"+id
            val active=manager.getWorkInfosForUniqueWork(name).get(8,TimeUnit.SECONDS).any{!it.state.isFinished}
            if(active)return@withLock false
            val request=OneTimeWorkRequestBuilder<HayTvDriveUploadWorker>()
                .setConstraints(Constraints.Builder().apply{
                    if(kind!=HayTvRecordingTransferPolicy.Target.DOCUMENT)setRequiredNetworkType(NetworkType.CONNECTED)
                }.build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL,30,TimeUnit.SECONDS)
                .setInputData(workDataOf("target" to target,"recordId" to id)).build()
            // A target reference survives process death; WebDAV passwords stay
            // in their existing Android Keystore encrypted credential store.
            val submitted=kind.label+" aktarım isteği hazırlanıyor."
            check(prefs(ctx).edit().putString("target:"+id,target).putString(id,submitted).commit())
            try{
                manager.enqueueUniqueWork(name,ExistingWorkPolicy.KEEP,request).result.get(10,TimeUnit.SECONDS)
                if(status(ctx,id)==submitted)status(ctx,id,kind.label+" aktarımı sırada.")
                true
            }catch(error:Exception){
                status(ctx,id,"Aktarım isteği doğrulanamadı. Yerel kayıt korundu; Kayıtlarım'dan yeniden dene.")
                throw error
            }
        }
    }

}

/** Transfers only a finished local recording to its explicitly selected
 * destination. Legacy work input ("account") remains compatible. */
class HayTvDriveUploadWorker(ctx:Context,params:WorkerParameters):CoroutineWorker(ctx,params){
    override suspend fun doWork():Result {
        val ctx=applicationContext
        val recordId=inputData.getString("recordId").orEmpty()
        val account=inputData.getString("account").orEmpty()
        val target=inputData.getString("target")?:HayTvDriveRecording.PREFIX+account
        val kind=HayTvRecordingTransferPolicy.target(target)?:return Result.failure()
        if(!HayTvRecordingStorage.validId(recordId))return Result.failure()
        return try {
            HayTvRecordingStorage.completedFiles(ctx,recordId)
            val nm=ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel("haytv_drive","HayPlayer bulut kayıtları",NotificationManager.IMPORTANCE_LOW))
            val note=Notification.Builder(ctx,"haytv_drive").setSmallIcon(android.R.drawable.stat_sys_upload)
                .setContentTitle("HayPlayer • "+kind.label).setContentText("Kayıt hedefe aktarılıyor").setOngoing(true).build()
            val notificationId=10000+(id.hashCode() and 0x3fffffff)
            setForeground(if(Build.VERSION.SDK_INT>=29)ForegroundInfo(notificationId,note,ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)else ForegroundInfo(notificationId,note))
            HayTvDriveRecording.status(ctx,recordId,kind.label+" aktarılıyor…")
            HayTvRecordingStorage.copyToTree(ctx,target,recordId)
            HayTvDriveRecording.clearPendingTarget(ctx,recordId)
            HayTvDriveRecording.status(ctx,recordId,kind.label+" aktarımı doğrulandı.")
            Result.success()
        }catch(cancel:CancellationException){
            HayTvDriveRecording.status(ctx,recordId,"Aktarım kesildi; yerel kayıt korundu.");throw cancel
        }catch(conflict:HayTvDriveLookupPolicy.DestinationException){
            HayTvDriveRecording.status(ctx,recordId,conflict.userMessage+" Yerel kayıt korundu.")
            Result.failure()
        }catch(io:IOException){
            val retry=runAttemptCount<3
            HayTvDriveRecording.status(ctx,recordId,if(retry)"Ağ veya hedef hatası; yeniden denenecek." else "Aktarım başarısız; Kayıtlarım'dan yeniden dene.")
            if(retry)Result.retry() else Result.failure()
        }catch(error:Exception){
            val message=when(kind){
                HayTvRecordingTransferPolicy.Target.DRIVE->"Drive aktarımı başarısız. Hesabı yeniden yetkilendir veya OAuth yapılandırmasını kontrol et."
                HayTvRecordingTransferPolicy.Target.DOCUMENT->"Hedef klasör aktarımı başarısız. Android yazma iznini ve hedefteki eksik kopyayı kontrol et."
                HayTvRecordingTransferPolicy.Target.WEBDAV->"Sunucu aktarımı başarısız. HTTPS adresini, yetkiyi ve hedefteki eksik kopyayı kontrol et."
            }
            HayTvDriveRecording.status(ctx,recordId,message+" Yerel kayıt korundu.")
            Result.failure()
        }
    }
}
