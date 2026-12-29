package com.hayalos.launcher

import android.content.Context
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Base64

data class RemoteContentResult(
    val manifestVersion: Int,
    val updatedFiles: Int,
    val unchangedFiles: Int,
    val message: String
)

internal class CatalogQuotaUnavailableException:IllegalStateException("Uzak içerik depolama kotası dolu veya alan doğrulanamadı.")

/** Owner-selected public JSON mirror. Immutable digest blobs + one atomic receipt, never stream probing. */
object RemoteContentUpdates {
    private const val RECEIPT="active_verified_catalog_v2"
    private const val MAX_RECEIPT=400_000
    private val blobPattern=Regex("blob-[a-f0-9]{64}\\.json")
    private fun prefs(context:Context)=context.getSharedPreferences("hayalos_content_updates",Context.MODE_PRIVATE)
    private fun directory(context:Context)=File(context.filesDir,"remote_content")
    private fun blob(dir:File,hash:String)=File(dir,"blob-$hash.json")
    private data class Verified(val selection:CatalogSourcePolicy.Selection,val manifest:CatalogTrustPolicy.Manifest,val time:Long)
    internal data class Health(val label:String,val total:Int,val readable:Int,val verifiedAt:Long,val signed:Boolean)

    private fun selection(context:Context)=CatalogSourcePolicy.selection(context)
    private fun readReceipt(context:Context,choice:CatalogSourcePolicy.Selection):Verified?=runCatching{
        val raw=prefs(context).getString(RECEIPT,null)?:return@runCatching null
        if(raw.length !in 1..MAX_RECEIPT)return@runCatching null
        val row=JSONObject(raw)
        val fingerprint=choice.key?.fingerprint.orEmpty()
        if(row.getString("repo")!=choice.repo||row.getString("key")!=fingerprint)return@runCatching null
        val bytes=Base64.getDecoder().decode(row.getString("manifest"))
        val sig=Base64.getDecoder().decode(row.getString("signature"))
        if(choice.key!=null&&!CatalogTrustPolicy.verifies(choice.key,bytes,sig))return@runCatching null
        if(choice.key==null&&sig.isNotEmpty())return@runCatching null
        val base=CatalogSourcePolicy.base(choice.repo)?:return@runCatching null
        val manifest=CatalogTrustPolicy.manifest(bytes,base)?:return@runCatching null
        val time=row.getLong("at")
        if(time<=0L)return@runCatching null
        Verified(choice,manifest,time)
    }.getOrNull()

    private fun readBounded(input:InputStream,max:Int):ByteArray=input.use{
        val out=ByteArrayOutputStream()
        val buffer=ByteArray(8192)
        while(true){
            val count=it.read(buffer,0,minOf(buffer.size,max-out.size()+1))
            if(count<0)break
            require(count>0&&out.size()+count<=max){"İçerik boyut sınırını aştı."}
            out.write(buffer,0,count)
        }
        out.toByteArray()
    }
    private fun localBytes(dir:File,file:File,entry:CatalogTrustPolicy.Entry):ByteArray?=runCatching{
        if(Files.isSymbolicLink(dir.toPath())||!file.isFile||Files.isSymbolicLink(file.toPath())||file.canonicalFile.parentFile!=dir.canonicalFile||file.length()!=entry.size)
            return@runCatching null
        val data=readBounded(file.inputStream(),CatalogTrustPolicy.MAX_CONTENT)
        data.takeIf{CatalogTrustPolicy.validData(it,entry)&&runCatching{JSONObject(it.toString(Charsets.UTF_8));true}.getOrDefault(false)}
    }.getOrNull()

    @Synchronized
    fun checkAndInstall(context: Context, authorization:()->Boolean = { AdvancedPrefs.get(context).profile==HayalProfile.MAIN }): RemoteContentResult {
        require(authorization()){"İçerik güncellemesi yetkisi yok."}
        val choice=selection(context)?:error("Yetkili katalog aynası veya imza anahtarı geçersiz.")
        val base=CatalogSourcePolicy.base(choice.repo)?:error("Katalog kaynağı geçersiz.")
        fun authorized()=authorization()&&selection(context)==choice
        val manifestBytes=download(base+"manifest.json",CatalogTrustPolicy.MAX_MANIFEST)
        require(authorized()){"İçerik güncellemesi iptal edildi."}
        val signature=if(choice.key!=null)download(base+"manifest.json.sig",CatalogTrustPolicy.MAX_SIGNATURE)else ByteArray(0)
        if(choice.key!=null)require(CatalogTrustPolicy.verifies(choice.key,manifestBytes,signature)){"Katalog imzası doğrulanamadı."}
        val manifest=CatalogTrustPolicy.manifest(manifestBytes,base)?:error("İçerik manifesti geçersiz.")
        val previous=readReceipt(context,choice)
        val pinEpoch=choice.repo+":"+choice.key?.fingerprint.orEmpty()
        val preferences=prefs(context)
        if(choice.key!=null&&preferences.getString("signed_epoch_v2",null)==pinEpoch){
            val priorVersion=preferences.getInt("signed_version_v2",-1)
            val priorHash=preferences.getString("signed_manifest_hash_v2","").orEmpty()
            require(priorVersion>=1&&CatalogTrustPolicy.hashPattern.matches(priorHash)&&
                (manifest.version>priorVersion||manifest.version==priorVersion&&manifest.digest==priorHash)){"İmzalı katalog sürümü geri alınamaz."}
        }
        require(CatalogTrustPolicy.versionAllowed(previous?.manifest,manifest,choice.key!=null)){"İmzalı katalog sürümü geri alınamaz."}
        require(authorized()){"İçerik güncellemesi iptal edildi."}
        val dir=directory(context).apply{mkdirs()}
        require(dir.isDirectory&&!Files.isSymbolicLink(dir.toPath()))
        val stages=mutableListOf<File>()
        val created=mutableListOf<File>()
        var published=false
        var updated=0
        var unchanged=0
        try{
            for(entry in manifest.entries){
                require(authorized()){"İçerik güncellemesi iptal edildi."}
                val target=blob(dir,entry.hash)
                if(localBytes(dir,target,entry)!=null){unchanged++;continue}
                // Migrate a matching app-owned old cache without treating it as trusted until
                // the newly selected mirror's manifest and (when enabled) signature are accepted.
                val legacy=localBytes(dir,File(dir,entry.id+".json"),entry)
                val budget=kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO){
                    StorageCategoryQuota.tryReserveGrowth(context,"catalogs",entry.size)
                }?:throw CatalogQuotaUnavailableException()
                try{
                    val bytes=legacy?:download(base+entry.file,entry.size.toInt())
                    require(authorized()){"İçerik güncellemesi iptal edildi."}
                    require(CatalogTrustPolicy.validData(bytes,entry)){"Katalog dosyasının boyut veya SHA-256 doğrulaması başarısız."}
                    JSONObject(bytes.toString(Charsets.UTF_8)) // data-only JSON object
                    val stage=File.createTempFile(".verified-",".stage",dir);stages.add(stage)
                    stage.outputStream().use{out->out.write(bytes);out.flush();out.fd.sync()}
                    require(localBytes(dir,stage,entry)!=null){"Geçici içerik doğrulanamadı."}
                    val existed=target.exists()
                    if(existed)require(!Files.isSymbolicLink(target.toPath())&&target.isFile)
                    try{Files.move(stage.toPath(),target.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING)}
                    catch(_:java.nio.file.AtomicMoveNotSupportedException){Files.move(stage.toPath(),target.toPath(),StandardCopyOption.REPLACE_EXISTING)}
                    if(!existed)created.add(target)
                    require(localBytes(dir,target,entry)!=null){"Yerel katalog doğrulanamadı."}
                    updated++
                }finally{
                    // Staged/closed blobs remain included in the measured catalogue quota.
                    kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO){budget.close()}
                }
            }
            require(manifest.entries.all{localBytes(dir,blob(dir,it.hash),it)!=null})
            require(authorized()){"İçerik güncellemesi iptal edildi."}
            val stamp=System.currentTimeMillis()
            val raw=JSONObject().put("repo",choice.repo).put("key",choice.key?.fingerprint.orEmpty())
                .put("manifest",Base64.getEncoder().encodeToString(manifestBytes)).put("signature",Base64.getEncoder().encodeToString(signature))
                .put("at",stamp).toString()
            require(raw.length<=MAX_RECEIPT)
            val keys=listOf(RECEIPT,"signed_epoch_v2","signed_version_v2","signed_manifest_hash_v2")
            val old=preferences.all.filterKeys{it in keys}
            val edit=preferences.edit().putString(RECEIPT,raw)
            if(choice.key!=null)edit.putString("signed_epoch_v2",pinEpoch).putInt("signed_version_v2",manifest.version)
                .putString("signed_manifest_hash_v2",manifest.digest)
            if(!edit.commit()){
                val rollback=preferences.edit()
                for(key in keys)when(val value=old[key]){
                    null->rollback.remove(key)
                    is String->rollback.putString(key,value)
                    is Int->rollback.putInt(key,value)
                }
                rollback.commit()
                error("Katalog makbuzu kaydedilemedi.")
            }
            published=true
            // Source/key may be changed immediately after publication; readText always verifies the
            // current selection against the receipt and will never serve the former mirror.
            require(authorized()){"Katalog kaynağı değişti."}
            val keep=manifest.entries.map{"blob-"+it.hash+".json"}.toSet()
            runCatching{Files.newDirectoryStream(dir.toPath()).use{stream->
                for(path in stream.asSequence().take(10_000)){
                    val file=path.toFile()
                    if(file.isFile&&!Files.isSymbolicLink(path)&&file.canonicalFile.parentFile==dir.canonicalFile&&
                        (blobPattern.matches(file.name)&&file.name !in keep || file.name.endsWith(".json")&&
                            CatalogTrustPolicy.idPattern.matches(file.name.removeSuffix(".json"))))runCatching{file.delete()}
                }
            }}
        }finally{
            stages.forEach{if(it.exists())runCatching{it.delete()}}
            if(!published)created.forEach{if(it.isFile&&!Files.isSymbolicLink(it.toPath()))runCatching{it.delete()}}
        }
        val mode=if(choice.key!=null)"İmza ve SHA-256 doğrulandı." else "SHA-256 doğrulandı; yayıncı imzası yapılandırılmadı."
        return RemoteContentResult(manifest.version,updated,unchanged,"$updated dosya güncellendi, $unchanged değişmedi. $mode")
    }

    fun readText(context:Context,id:String):String?{
        if(!CatalogTrustPolicy.idPattern.matches(id))return null
        val current=selection(context)?:return null
        val receipt=readReceipt(context,current)?:return null
        val entry=receipt.manifest.entries.singleOrNull{it.id==id}?:return null
        val dir=directory(context)
        val bytes=localBytes(dir,blob(dir,entry.hash),entry)?:return null
        if(selection(context)!=current)return null
        return bytes.toString(Charsets.UTF_8)
    }
    fun lastCheck(context:Context):Long{
        val choice=selection(context)?:return 0L
        return readReceipt(context,choice)?.time?:0L
    }
    /** Local-only verification. This never opens a channel stream, EPG feed or network connection. */
    internal fun health(context:Context):Health {
        if(AdvancedPrefs.get(context).profile!=HayalProfile.MAIN)return Health("Ana kullanıcı gerekli",0,0,0,false)
        val choice=selection(context)?:return Health("Ayna veya imza anahtarı tanımlı/geçerli değil",0,0,0,CatalogSourcePolicy.signingEnabled(context))
        val receipt=readReceipt(context,choice)?:return Health("Bu kaynak için doğrulanmış yerel katalog henüz yok",0,0,0,choice.key!=null)
        val dir=directory(context)
        val count=receipt.manifest.entries.count{localBytes(dir,blob(dir,it.hash),it)!=null}
        if(selection(context)!=choice||AdvancedPrefs.get(context).profile!=HayalProfile.MAIN)return Health("Kaynak veya izin değişti",0,0,0,false)
        val label=if(count==receipt.manifest.entries.size) {
            if(choice.key!=null)"İmzalı katalog yerelde doğrulandı"else "SHA-256 doğrulandı; yayıncı imzası yok"
        }else "Yerel katalog eksik veya bozuk"
        return Health(label,receipt.manifest.entries.size,count,receipt.time,choice.key!=null)
    }

    private fun download(url:String,max:Int):ByteArray{
        var connection:HttpURLConnection?=null
        return try{
            require(url.startsWith("https://raw.githubusercontent.com/"))
            connection=(URL(url).openConnection() as HttpURLConnection).apply{
                connectTimeout=8000;readTimeout=12000;instanceFollowRedirects=false
                setRequestProperty("Accept","*/*")
                setRequestProperty("User-Agent","HayalOS-ContentUpdater/2")
                setRequestProperty("Cache-Control","no-cache");setRequestProperty("Accept-Encoding","identity")
            }
            require(connection.responseCode==HttpURLConnection.HTTP_OK){"Katalog sunucusuna ulaşılamadı (${connection.responseCode})."}
            require(connection.contentLengthLong<=max.toLong()){"Katalog yanıtı çok büyük."}
            readBounded(connection.inputStream,max)
        }finally{connection?.disconnect()}
    }
}
