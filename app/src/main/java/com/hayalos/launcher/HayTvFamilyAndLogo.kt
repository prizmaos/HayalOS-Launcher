package com.hayalos.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.AtomicFile
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

/** Stable source-owned review and logo scopes; no raw URL or credential in preference keys. */
internal object HayTvFamilyAgePolicy {
    val ages=listOf(0,6,7,12,13,14,15,16,18)
    const val MAX_REVIEWS=1024
    data class State(val maxAge:Int=12,val allowUnknown:Boolean=false,val reviews:Map<String,Int> = emptyMap()){
        fun valid()=maxAge in ages&&reviews.size<=MAX_REVIEWS&&reviews.all{it.key.matches(Regex("[0-9a-f]{64}"))&&it.value in ages}
    }
    fun reviewKey(source:IptvSource?,entry:IptvEntry):String?{
        if(entry.id.isBlank()||entry.sourceId.isBlank()||
            (source!=null&&source.id!=entry.sourceId)||
            (source==null&&entry.sourceId !in setOf("external-share","haycast-received","haytv-recording")))return null
        // Bind the review to the actual catalogue entry and its current stream, not guessed names.
        return HayTvEpisodePersonalizationPolicy.hash(entry.sourceId,source?.type.orEmpty(),source?.address.orEmpty(),
            source?.username.orEmpty(),entry.id,entry.seriesId,entry.kind,entry.name,entry.streamUrl)
    }
    fun age(state:State,source:IptvSource?,entry:IptvEntry)=reviewKey(source,entry)?.let(state.reviews::get)
    fun allows(profile:String,state:State,source:IptvSource?,entry:IptvEntry):Boolean{
        if(profile!="CHILD")return true
        if(state.reviews.isEmpty())return state.allowUnknown
        val age=age(state,source,entry)
        return age?.let{it<=state.maxAge}?:state.allowUnknown
    }
    fun editReview(state:State,key:String,age:Int?):State?{
        if(!key.matches(Regex("[0-9a-f]{64}"))||(age!=null&&age !in ages))return null
        if(age!=null&&key !in state.reviews&&state.reviews.size>=MAX_REVIEWS)return null
        return state.copy(reviews=if(age==null)state.reviews-key else state.reviews+(key to age)).takeIf{it.valid()}
    }
    fun label(age:Int?)=when(age){null->"Yaş bilgisi yok";0->"Ebeveyn değerlendirmesi: Genel";else->"Ebeveyn değerlendirmesi: $age+"}
}
internal object HayTvFamilyAgeStore{
    fun prefs(ctx:Context)=ctx.getSharedPreferences("haytv_family_age_v1",Context.MODE_PRIVATE)
    private const val KEY="policy"
    private fun decode(raw:String?):HayTvFamilyAgePolicy.State{
        if(raw==null)return HayTvFamilyAgePolicy.State()
        require(raw.length<=128*1024)
        val json=JSONObject(raw);val entries=json.getJSONObject("reviews")
        require(entries.length()<=HayTvFamilyAgePolicy.MAX_REVIEWS)
        val map=linkedMapOf<String,Int>();val keys=entries.keys()
        while(keys.hasNext()){val key=keys.next();map[key]=entries.getInt(key)}
        return HayTvFamilyAgePolicy.State(json.getInt("maxAge"),json.getBoolean("allowUnknown"),map).also{require(it.valid())}
    }
    fun read(ctx:Context):HayTvFamilyAgePolicy.State=runCatching{decode(prefs(ctx).getString(KEY,null))}.getOrDefault(HayTvFamilyAgePolicy.State())
    @Synchronized fun save(ctx:Context,expected:HayTvFamilyAgePolicy.State,next:HayTvFamilyAgePolicy.State):Boolean=runCatching{
        if(!canManageHayTvSources(ctx)||!next.valid()||decode(prefs(ctx).getString(KEY,null))!=expected)return false
        prefs(ctx).edit().putString(KEY,JSONObject().put("maxAge",next.maxAge).put("allowUnknown",next.allowUnknown)
            .put("reviews",JSONObject(next.reviews)).toString()).commit()
    }.getOrDefault(false)
}
@Composable internal fun HayTvFamilyAgePanel(state:HayTvFamilyAgePolicy.State,entry:IptvEntry?,entryAge:Int?,canReview:Boolean,onSettings:(HayTvFamilyAgePolicy.State)->Boolean,onReview:(Int?)->Boolean){
    var confirmUnknown by remember(state.allowUnknown){mutableStateOf(false)}
    var selected by remember(entry?.sourceId,entry?.id,entryAge){mutableStateOf(entryAge)}
    var message by remember{mutableStateOf("")}
    Text("Çocuk profili • Aile oynatma koruması",fontSize=13.sp)
    Text("Sağlayıcı yaş bilgisi bu katalogda doğrulanmıyorsa bilinmiyor kabul edilir. Yalnız ebeveynin açıkça verdiği değerlendirme etkindir.",fontSize=11.sp)
    HayTvTextButton(onClick={
        val ages=HayTvFamilyAgePolicy.ages
        message=if(onSettings(state.copy(maxAge=ages[(ages.indexOf(state.maxAge)+1)%ages.size])))"Yaş sınırı kaydedildi."else "Ayar değişti."
    }){Text("Çocuk yaş sınırı: ${state.maxAge}+")}
    if(state.allowUnknown)HayTvTextButton(onClick={message=if(onSettings(state.copy(allowUnknown=false)))"Yaş bilgisi olmayanlar engellendi."else "Ayar değişti."}){Text("Bilinmeyen yaşa izin: Açık • Kapat")}
    else if(confirmUnknown){
        Text("Bu izin, ebeveyn değerlendirmesi olmayan yayınları çocuk profilinde oynatabilir. Emin misin?",fontSize=11.sp)
        HayTvTextButton(onClick={
            message=if(onSettings(state.copy(allowUnknown=true)))"Bilinmeyen yaşa izin verildi."else "Ayar değişti."
            confirmUnknown=false
        }){Text("Bilinmeyen yaş iznini onayla")}
        HayTvTextButton(onClick={confirmUnknown=false}){Text("Vazgeç")}
    }else HayTvTextButton(onClick={confirmUnknown=true}){Text("Bilinmeyen yaşa izin: Kapalı")}
    if(entry!=null&&canReview){
        Text("Seçili: "+entry.name.take(80),fontSize=12.sp,maxLines=2)
        Text(HayTvFamilyAgePolicy.label(entryAge),fontSize=11.sp)
        if(entry.kind in setOf("live","radio"))Text("Canlı yayının içeriği değişebilir; kanal değerlendirmesi her programa güvence değildir.",fontSize=11.sp)
        val choices=listOf<Int?>(null)+HayTvFamilyAgePolicy.ages
        HayTvTextButton(onClick={selected=choices[(choices.indexOf(selected)+1)%choices.size]}){Text(HayTvFamilyAgePolicy.label(selected))}
        HayTvTextButton(enabled=selected!=entryAge,onClick={message=if(onReview(selected))"Seçili içeriğin ebeveyn değerlendirmesi kaydedildi."else "Kaynak veya değerlendirme değişti."}){Text("Değerlendirmeyi kaydet")}
    }
    Text("${state.reviews.size} değerlendirme • Çocuk profilinde PIN ve aile koruması ayrı ayrı uygulanır.",fontSize=11.sp)
    if(message.isNotBlank())Text(message,fontSize=11.sp)
}

/** Local still-image override. Decode and re-encode instead of retaining untrusted source bytes or grants. */
internal object HayTvManualLogoStore{
    const val MAX_BYTES=2*1024*1024
    fun key(source:IptvSource?,entry:IptvEntry?):String?{
        if(source==null||entry==null||source.id!=entry.sourceId||entry.id.isBlank()||entry.kind !in setOf("live","radio"))return null
        return HayTvEpisodePersonalizationPolicy.hash(source.id,source.type,source.address,source.username,entry.id,entry.kind,entry.name)
    }
    private fun file(ctx:Context,key:String):File{
        require(key.matches(Regex("[0-9a-f]{64}")))
        return File(File(ctx.filesDir,"haytv_manual_logos"),"$key.png")
    }
    fun url(ctx:Context,key:String):String?=runCatching{file(ctx,key).takeIf{it.isFile&&it.length() in 1L..MAX_BYTES.toLong()}?.let{Uri.fromFile(it).toString()}}.getOrNull()
    fun stamp(ctx:Context,key:String):String?=runCatching{
        val f=file(ctx,key);if(!f.isFile)return null
        require(f.length() in 1L..MAX_BYTES.toLong())
        val hash=MessageDigest.getInstance("SHA-256").digest(f.readBytes())
        hash.joinToString(""){"%02x".format(it.toInt() and 255)}
    }.getOrNull()
    suspend fun image(ctx:Context,uri:Uri):ByteArray?{return try{
        require(uri.scheme=="content")
        val original=ctx.contentResolver.openInputStream(uri)?.use{input->
            val output=ByteArrayOutputStream();val buffer=ByteArray(16384)
            while(true){coroutineContext.ensureActive();val n=input.read(buffer);if(n<0)break
                require(output.size()+n<=MAX_BYTES);output.write(buffer,0,n)}
            output.toByteArray()
        }?:return null
        val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
        BitmapFactory.decodeByteArray(original,0,original.size,bounds)
        require(bounds.outWidth in 1..4096&&bounds.outHeight in 1..4096&&bounds.outMimeType in setOf("image/png","image/jpeg","image/webp"))
        val sample=generateSequence(1){it*2}.first{maxOf(bounds.outWidth,bounds.outHeight)/it<=512}
        val decoded=BitmapFactory.decodeByteArray(original,0,original.size,BitmapFactory.Options().apply{inSampleSize=sample})?:return null
        try{
            coroutineContext.ensureActive()
            val output=ByteArrayOutputStream()
            require(decoded.compress(Bitmap.CompressFormat.PNG,100,output)&&output.size() in 1..MAX_BYTES)
            output.toByteArray()
        }finally{decoded.recycle()}
    }catch(cancel:CancellationException){throw cancel}catch(_:Exception){null}}
    @Synchronized fun save(ctx:Context,key:String,expected:String?,png:ByteArray):Boolean=runCatching{
        if(!canManageHayTvSources(ctx)||png.size !in 1..MAX_BYTES||stamp(ctx,key)!=expected)return false
        val f=file(ctx,key);val dir=requireNotNull(f.parentFile)
        if(!dir.isDirectory&&!dir.mkdirs())return false
        if(!f.isFile&&dir.listFiles().orEmpty().count{it.isFile&&it.name.endsWith(".png")}>=512)return false
        val atomic=AtomicFile(f);val out=atomic.startWrite()
        try{out.write(png);atomic.finishWrite(out);true}catch(error:Throwable){atomic.failWrite(out);false}
    }.getOrDefault(false)
    @Synchronized fun reset(ctx:Context,key:String,expected:String?):Boolean=runCatching{
        if(!canManageHayTvSources(ctx)||expected==null||stamp(ctx,key)!=expected)return false
        AtomicFile(file(ctx,key)).delete();url(ctx,key)==null
    }.getOrDefault(false)
}
