package com.hayalos.launcher

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.MediaType.Companion.toMediaType
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.security.KeyStore
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Explicit HTTPS WebDAV destination. Credentials never appear in WorkManager data or backup JSON. */
internal object HayTvWebDavRecording {
    const val PREFIX="webdav:"
    private const val ALIAS="haytv_webdav_recording_v1"
    private const val MAX_AGE=30L*24*60*60*1000
    private fun prefs(ctx:Context)=ctx.getSharedPreferences("haytv_webdav_private",Context.MODE_PRIVATE)
    internal fun endpoint(raw:String):HttpUrl?{
        val url=raw.trim().takeIf{it.length in 9..2048}?.toHttpUrlOrNull()?:return null
        if(!url.isHttps||url.username.isNotEmpty()||url.password.isNotEmpty()||url.query!=null||url.fragment!=null)return null
        return url
    }
    @Synchronized private fun key():SecretKey{
        val ks=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
        (ks.getKey(ALIAS,null) as? SecretKey)?.let{return it}
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply{
            init(KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
        }.generateKey()
    }
    private fun b64(bytes:ByteArray)=Base64.encodeToString(bytes,Base64.NO_WRAP)
    private fun decode(value:String)=Base64.decode(value,Base64.NO_WRAP)
    private fun wrap(text:String):String{
        val c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key())
        return b64(c.iv)+":"+b64(c.doFinal(text.toByteArray(Charsets.UTF_8)))
    }
    private fun unwrap(text:String):JSONObject{
        val parts=text.split(':',limit=2);require(parts.size==2)
        val c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,decode(parts[0])))
        return JSONObject(c.doFinal(decode(parts[1])).toString(Charsets.UTF_8))
    }
    @Synchronized fun save(ctx:Context,address:String,user:String,password:String):String{
        check(AdvancedPrefs.get(ctx).profile==HayalProfile.MAIN)
        val url=endpoint(address)?:error("HTTPS WebDAV klasör adresi gerekli.")
        require(user.length<=256&&password.length<=1024&&user.none{it.isISOControl()||it==':'}&&password.none{it.isISOControl()})
        require(user.isNotBlank()||password.isBlank())
        val p=prefs(ctx);val now=System.currentTimeMillis()
        val edit=p.edit()
        p.all.forEach{(id,value)->if(runCatching{now-unwrap(value as String).getLong("created")>MAX_AGE}.getOrDefault(true))edit.remove(id)}
        check(edit.commit())
        require(p.all.size<64){"Çok fazla bekleyen sunucu hedefi var."}
        val id=UUID.randomUUID().toString()
        check(p.edit().putString(id,wrap(JSONObject().put("url",url.toString()).put("user",user).put("pass",password).put("created",now).toString())).commit())
        return PREFIX+id
    }
    fun forget(ctx:Context,address:String){
        if(address.startsWith(PREFIX))prefs(ctx).edit().remove(address.removePrefix(PREFIX)).apply()
    }
    private fun read(ctx:Context,address:String):JSONObject{
        val id=address.removePrefix(PREFIX);require(address.startsWith(PREFIX)&&id.matches(Regex("[0-9a-f-]{36}")))
        val config=unwrap(requireNotNull(prefs(ctx).getString(id,null)))
        require(System.currentTimeMillis()-config.getLong("created") in 0..MAX_AGE)
        return config
    }
    private val http=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .retryOnConnectionFailure(false).connectTimeout(20,TimeUnit.SECONDS).readTimeout(60,TimeUnit.SECONDS)
        .writeTimeout(60,TimeUnit.SECONDS).callTimeout(30,TimeUnit.MINUTES).build()
    private fun child(base:HttpUrl,name:String):HttpUrl=base.newBuilder().apply{
        if(base.pathSegments.lastOrNull()=="")removePathSegment(base.pathSegments.lastIndex)
        addPathSegment(name)
    }.build()
    private fun mime(file:File)=when(file.extension.lowercase()){
        "m3u8"->"application/vnd.apple.mpegurl";"ts"->"video/mp2t";"mp4"->"video/mp4";"mkv"->"video/x-matroska"
        "mov"->"video/quicktime";"webm"->"video/webm";"json"->"application/json";else->"application/octet-stream"
    }.toMediaType()
    private suspend fun digest(input:InputStream,limit:Long):Pair<Long,ByteArray>{
        val md=MessageDigest.getInstance("SHA-256");val buffer=ByteArray(128*1024);var total=0L
        while(true){kotlin.coroutines.coroutineContext.ensureActive();val n=input.read(buffer);if(n<0)break
            total+=n;require(total<=limit){"Sunucu dosya boyutu eşleşmedi."};md.update(buffer,0,n)}
        return total to md.digest()
    }
    suspend fun copy(ctx:Context,address:String,id:String)=withContext(Dispatchers.IO){
        val config=read(ctx,address)
        val base=endpoint(config.getString("url"))?:error("WebDAV hedefi geçersiz.")
        val local=HayTvRecordingStorage.find(ctx,id)?:error("Yerel kayıt bulunamadı.")
        require(File(local,"title.txt").isFile){"Yerel kayıt tamamlanmadı."}
        val files=local.listFiles().orEmpty().filter{it.isFile}.sortedWith(compareBy<File>{it.name=="title.txt"}.thenBy{it.extension=="m3u8"})
        require(files.isNotEmpty()&&files.size<=20000)
        val directory=child(base,id)
        fun request(url:HttpUrl)=Request.Builder().url(url).apply{
            if(config.getString("user").isNotBlank())header("Authorization",Credentials.basic(config.getString("user"),config.getString("pass"),Charsets.UTF_8))
        }
        http.newCall(request(directory).method("MKCOL",null).header("If-None-Match","*").build()).execute().use{
            require(it.code==201){"WebDAV kayıt klasörü oluşturulamadı (HTTP ${it.code})."}
        }
        for(file in files){
            coroutineContext.ensureActive()
            require(file.canonicalFile.parentFile==local.canonicalFile&&file.length()>=0)
            val size=file.length();val expected=file.inputStream().use{digest(it,size)}
            val remote=child(directory,file.name)
            http.newCall(request(remote).put(file.asRequestBody(mime(file))).header("If-None-Match","*").build()).execute().use{
                require(it.code in 200..299){"WebDAV yazma başarısız (HTTP ${it.code})."}
            }
            http.newCall(request(remote).get().build()).execute().use{
                require(it.isSuccessful){"Sunucu dosyası geri okunamadı."}
                val actual=it.body?.byteStream()?.use{stream->digest(stream,size)}?:error("Sunucu dosyası boş.")
                require(actual.first==expected.first&&actual.second.contentEquals(expected.second)){"WebDAV dosya doğrulaması başarısız."}
            }
        }
        // Never remove the local recording or a partial remote directory on upload failure.
        forget(ctx,address)
    }
}
