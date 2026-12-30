package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/** Explicitly selected HTTPS server/file. Never persist or export credentials. */
internal object HayalWebDavBackupPolicy {
    fun endpoint(raw:String):HttpUrl? {
        if(raw.length !in 9..2048||raw.any{it.isISOControl()})return null
        val url=raw.trim().toHttpUrlOrNull()?:return null
        if(!url.isHttps||url.username.isNotEmpty()||url.password.isNotEmpty()||url.query!=null||url.fragment!=null)return null
        return url
    }
    fun fileEndpoint(raw:String):HttpUrl?=endpoint(raw)?.takeIf {
        it.pathSegments.lastOrNull()?.endsWith(".json",ignoreCase=true)==true
    }
    fun validCredentials(user:String,pass:String):Boolean =
        user.length<=256&&pass.length<=1024&&user.none{it.isISOControl()||it==':'}&&
            pass.none{it.isISOControl()}&&(user.isNotBlank()||pass.isBlank())
    fun child(base:HttpUrl,name:String):HttpUrl {
        require(name.matches(Regex("HayalOS-[0-9]{8}-[0-9]{6}-[0-9a-f]{8}\\.json")))
        return base.newBuilder().apply {
            if(base.pathSegments.lastOrNull()=="")removePathSegment(base.pathSegments.lastIndex)
            addPathSegment(name)
        }.build()
    }
    fun readBounded(input:InputStream,limit:Int,allowed:()->Boolean):ByteArray {
        require(limit in 0..HayalCloudBackup.MAX_FILE)
        val out=ByteArrayOutputStream()
        val buffer=ByteArray(8192)
        while(true){
            check(allowed()){"Yedekleme yetkisi değişti."}
            val n=input.read(buffer)
            if(n<0)break
            if(n==0)continue
            require(n<=limit-out.size()){"Yedek dosyası boyut sınırını aşıyor."}
            out.write(buffer,0,n)
        }
        return out.toByteArray()
    }
}

internal object HayalWebDavBackup {
    private val http=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .retryOnConnectionFailure(false).connectTimeout(15,TimeUnit.SECONDS)
        .readTimeout(30,TimeUnit.SECONDS).writeTimeout(30,TimeUnit.SECONDS)
        .callTimeout(90,TimeUnit.SECONDS).build()

    private fun owner(ctx:Context)=AdvancedPrefs.get(ctx).profile==HayalProfile.MAIN
    private fun request(url:HttpUrl,user:String,pass:String):Request.Builder {
        require(HayalWebDavBackupPolicy.validCredentials(user,pass)){"Sunucu kullanıcı bilgileri geçersiz."}
        return Request.Builder().url(url).header("Accept-Encoding","identity").apply{
            if(user.isNotBlank())header("Authorization",Credentials.basic(user,pass,Charsets.UTF_8))
        }
    }
    private suspend fun download(ctx:Context,url:HttpUrl,user:String,pass:String,limit:Int):ByteArray {
        val scope=kotlin.coroutines.coroutineContext
        scope.ensureActive()
        check(owner(ctx)){"Ana kullanıcı gerekli."}
        http.newCall(request(url,user,pass).get().build()).execute().use { res ->
            require(res.code==200){"Sunucudan okuma başarısız (HTTP ${res.code})."}
            val body=res.body?:error("Sunucu yedeği boş.")
            require(body.contentLength()<=limit){"Yedek dosyası boyut sınırını aşıyor."}
            return body.byteStream().use { stream ->
                HayalWebDavBackupPolicy.readBounded(stream,limit){
                    scope.ensureActive();owner(ctx)
                }
            }
        }
    }
    suspend fun upload(ctx:Context,address:String,user:String,pass:String,backupPassword:String):String=withContext(Dispatchers.IO){
        check(owner(ctx)){"Ana kullanıcı gerekli."}
        val base=HayalWebDavBackupPolicy.endpoint(address)?:error("HTTPS WebDAV klasör adresi gerekli.")
        require(HayalWebDavBackupPolicy.validCredentials(user,pass)){"Sunucu kullanıcı bilgileri geçersiz."}
        require(backupPassword.length in 10..256){"Yedek parolası 10–256 karakter olmalı."}
        val data=HayalCloudBackup.createEncryptedBackup(ctx,backupPassword).toByteArray(Charsets.UTF_8)
        require(data.size<=HayalCloudBackup.MAX_FILE)
        val name="HayalOS-"+SimpleDateFormat("yyyyMMdd-HHmmss",Locale.ROOT).format(Date())+"-"+UUID.randomUUID().toString().take(8)+".json"
        val target=HayalWebDavBackupPolicy.child(base,name)
        coroutineContext.ensureActive()
        check(owner(ctx)){"Ana kullanıcı gerekli."}
        http.newCall(request(target,user,pass)
            .header("If-None-Match","*").put(data.toRequestBody("application/json".toMediaType())).build()).execute().use {
            require(it.code in listOf(200,201,204)){"Sunucuya yazma başarısız (HTTP ${it.code})."}
        }
        coroutineContext.ensureActive()
        check(owner(ctx)){"Ana kullanıcı gerekli."}
        val actual=download(ctx,target,user,pass,data.size)
        require(actual.contentEquals(data)){"Sunucudaki dosya geri okunarak doğrulanamadı."}
        check(owner(ctx)){"Ana kullanıcı gerekli."}
        target.toString()
    }
    suspend fun restorePreview(ctx:Context,address:String,user:String,pass:String,backupPassword:String):String=withContext(Dispatchers.IO){
        check(owner(ctx)){"Ana kullanıcı gerekli."}
        val target=HayalWebDavBackupPolicy.fileEndpoint(address)?:error("Şifreli JSON dosyasının tam HTTPS adresi gerekli.")
        require(backupPassword.length in 10..256){"Yedek parolası 10–256 karakter olmalı."}
        val data=download(ctx,target,user,pass,HayalCloudBackup.MAX_FILE).toString(Charsets.UTF_8)
        require(HayalCloudBackup.encrypted(data)){"Şifreli HayalOS yedeği doğrulanamadı."}
        check(owner(ctx)){"Ana kullanıcı gerekli."}
        val plain=HayalCloudBackup.decrypt(data,backupPassword)
        coroutineContext.ensureActive()
        check(owner(ctx)){"Ana kullanıcı gerekli."}
        require(HayalBackup.inspect(plain)!=null){"HayalOS yedek içeriği geçersiz."}
        plain
    }
}

/** Keep focused text-field movement finite. Android TV's default bring-into-
 * view pivot can repeatedly request a fractional pixel, especially when a
 * text field sends both its focus and cursor-rectangle bring-into-view requests.
 * The form only needs the nearest visible edge, not the TV carousel pivot.
 * https://issuetracker.google.com/issues/568935367
 */
internal object HayalWebDavFieldScrollPolicy {
    fun distance(offset: Float, size: Float, containerSize: Float): Float {
        if (!offset.isFinite() || !size.isFinite() || !containerSize.isFinite() ||
            size <= 0f || containerSize <= 0f) return 0f
        val end = offset + size
        val delta = when {
            (offset >= 0f && end <= containerSize) ||
                (offset < 0f && end > containerSize) -> 0f
            abs(offset) < abs(end - containerSize) -> offset
            else -> end - containerSize
        }
        // The integer scroll state cannot consume subpixel residuals.
        return if (abs(delta) <= 0.5f) 0f else delta
    }
}

@OptIn(ExperimentalFoundationApi::class)
private object HayalWebDavFieldBringIntoViewSpec : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float =
        HayalWebDavFieldScrollPolicy.distance(offset, size, containerSize)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HayalWebDavBackupDialog(
    restoring:Boolean,
    ownerAllowed:()->Boolean,
    onRestored:(String)->Unit,
    onDismiss:()->Unit
){
    val ctx=LocalContext.current
    val scope=rememberCoroutineScope()
    val clipboard=LocalClipboardManager.current
    val allowed by rememberUpdatedState(ownerAllowed)
    var address by remember(restoring){mutableStateOf("")}
    var user by remember(restoring){mutableStateOf("")}
    var serverPass by remember(restoring){mutableStateOf("")}
    var backupPass by remember(restoring){mutableStateOf("")}
    var confirmPass by remember(restoring){mutableStateOf("")}
    var busy by remember(restoring){mutableStateOf(false)}
    var resultUrl by remember(restoring){mutableStateOf<String?>(null)}
    var message by remember(restoring){mutableStateOf("")}
    if(!ownerAllowed()||AdvancedPrefs.get(ctx).profile!=HayalProfile.MAIN){
        LaunchedEffect(Unit){onDismiss()}
        return
    }
    val valid=(if(restoring)HayalWebDavBackupPolicy.fileEndpoint(address) else HayalWebDavBackupPolicy.endpoint(address))!=null&&
        HayalWebDavBackupPolicy.validCredentials(user,serverPass)&&backupPass.length in 10..256&&
        (restoring||backupPass==confirmPass)
    HayalDialogFocusGuard("settings_webdav_backup")
    AlertDialog(onDismissRequest={if(!busy)onDismiss()},title={Text(if(restoring)"Sunucudan yedek aç" else "Kendi sunucuna şifreli yedek")},
        text={
            CompositionLocalProvider(LocalBringIntoViewSpec provides HayalWebDavFieldBringIntoViewSpec) {
            Column(Modifier.heightIn(max=430.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                if(resultUrl==null){
                    Text(if(restoring)"Önceden kaydettiğiniz şifreli JSON dosyasının tam HTTPS adresini girin. Önce indirilecek ve şifresi yerelde çözülecek; ayarlar yalnız mevcut geri yükleme önizlemesindeki açık onayınızla değişir."
                    else "Yazılabilir HTTPS WebDAV klasörünüzü girin. Ayarlar cihazda şifrelenir; sunucuya yalnız şifreli dosya gönderilir. Yeni benzersiz dosya yazılır ve geri okunur. Bu elle başlatılan işlemdir.")
                    Text("Sunucu parolası yalnız bu HTTPS hedefine gönderilir. Yedek parolası sunucuya gönderilmez. Kimlik bilgileri saklanmaz.")
                    OutlinedTextField(value=address,onValueChange={address=it.take(2048)},enabled=!busy,singleLine=true,label={Text(if(restoring)"HTTPS yedek dosyası" else "HTTPS WebDAV klasörü")},modifier=Modifier.fillMaxWidth())
                    OutlinedTextField(value=user,onValueChange={user=it.take(256)},enabled=!busy,singleLine=true,label={Text("Sunucu kullanıcı adı (isteğe bağlı)")},modifier=Modifier.fillMaxWidth())
                    OutlinedTextField(value=serverPass,onValueChange={serverPass=it.take(1024)},enabled=!busy,singleLine=true,label={Text("Sunucu parolası")},visualTransformation=PasswordVisualTransformation(),modifier=Modifier.fillMaxWidth())
                    OutlinedTextField(value=backupPass,onValueChange={backupPass=it.take(256)},enabled=!busy,singleLine=true,label={Text("Yedek parolası (en az 10 karakter)")},visualTransformation=PasswordVisualTransformation(),modifier=Modifier.fillMaxWidth())
                    if(!restoring)OutlinedTextField(value=confirmPass,onValueChange={confirmPass=it.take(256)},enabled=!busy,singleLine=true,label={Text("Yedek parolasını tekrar girin")},visualTransformation=PasswordVisualTransformation(),modifier=Modifier.fillMaxWidth())
                }else{
                    Text("Şifreli dosya yazıldı ve sunucudan geri okunarak doğrulandı.")
                    Text("Geri yükleme için dosyanın adresini ve yedek parolanızı ayrı ayrı güvenli yerde saklayın.")
                    Text(resultUrl.orEmpty().substringAfterLast('/'),style=MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick={if(allowed())resultUrl?.let{clipboard.setText(AnnotatedString(it));message="Dosya adresi kopyalandı."}}){Text("Yedek adresini kopyala")}
                }
                if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
                if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall)
            }
            }
        },confirmButton={
            TextButton(enabled=!busy&&(resultUrl!=null||valid),onClick={
                if(!allowed()||AdvancedPrefs.get(ctx).profile!=HayalProfile.MAIN)return@TextButton
                if(resultUrl!=null){onDismiss();return@TextButton}
                val target=address;val login=user;val secret=serverPass;val pass=backupPass
                busy=true;message=if(restoring)"Sunucudan indiriliyor…" else "Şifreleniyor ve sunucuya gönderiliyor…"
                scope.launch{
                    try{
                        val result=if(restoring)HayalWebDavBackup.restorePreview(ctx,target,login,secret,pass)
                            else HayalWebDavBackup.upload(ctx,target,login,secret,pass)
                        if(!allowed()||AdvancedPrefs.get(ctx).profile!=HayalProfile.MAIN){onDismiss();return@launch}
                        serverPass="";backupPass="";confirmPass="";user="";address="";message=""
                        if(restoring){onRestored(result);onDismiss()}else resultUrl=result
                    }catch(e:CancellationException){throw e}
                    catch(_:Exception){
                        message=if(restoring)"Yedek indirilemedi veya doğrulanamadı. HTTPS adresini, sunucu erişimini ve yedek parolasını kontrol edin."
                        else "Yedek yazılamadı veya geri okuma doğrulanamadı. Sunucu klasörünü ve izinleri kontrol edin; kısmi sunucu dosyası otomatik silinmez."
                    }finally{busy=false}
                }
            }){Text(if(busy)"İşleniyor…" else if(resultUrl!=null)"Kapat" else if(restoring)"İndir ve önizle" else "Şifrele ve gönder")}
        },dismissButton={if(resultUrl==null)TextButton(enabled=!busy,onClick=onDismiss){Text("Vazgeç")}})
}
