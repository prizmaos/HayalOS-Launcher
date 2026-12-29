package com.hayalos.launcher

import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import java.io.StringReader
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.interfaces.RSAPublicKey
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import java.util.Locale

/** Exact data-only manifest trust contract. Public keys are provided explicitly by the owner. */
internal object CatalogTrustPolicy {
    const val MAX_MANIFEST=256*1024
    const val MAX_CONTENT=2*1024*1024
    const val MAX_FILES=12
    const val MAX_KEY=8192
    const val MAX_SIGNATURE=4096
    val idPattern=Regex("[a-z0-9_]{1,48}")
    private val filePattern=Regex("[a-z0-9_-]{1,64}\\.json")
    val hashPattern=Regex("[a-f0-9]{64}")
    private val encodedPattern=Regex("[A-Za-z0-9+/]+={0,2}")
    data class Key(val encoded:String,val fingerprint:String)
    data class Entry(val id:String,val file:String,val size:Long,val hash:String)
    data class Manifest(val version:Int,val entries:List<Entry>,val digest:String)
    fun sha256(bytes:ByteArray)=MessageDigest.getInstance("SHA-256").digest(bytes)
        .joinToString(""){"%02x".format(Locale.ROOT,it.toInt() and 255)}
    private fun keyObject(encoded:String):RSAPublicKey?=runCatching{
        if(encoded.length !in 1..MAX_KEY||!encodedPattern.matches(encoded))return@runCatching null
        val bytes=Base64.getDecoder().decode(encoded)
        if(Base64.getEncoder().encodeToString(bytes)!=encoded)return@runCatching null
        (KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(bytes)) as? RSAPublicKey)
            ?.takeIf{it.modulus.bitLength() in 2048..4096&&it.publicExponent>=java.math.BigInteger.valueOf(65537L)&&it.publicExponent.testBit(0)}
    }.getOrNull()
    fun publicKey(input:String):Key? {
        if(input.isBlank()||input.length>MAX_KEY)return null
        val text=input.trim()
        val encoded=if(text.startsWith("-----BEGIN PUBLIC KEY-----")&&text.endsWith("-----END PUBLIC KEY-----"))
            text.removePrefix("-----BEGIN PUBLIC KEY-----").removeSuffix("-----END PUBLIC KEY-----").filterNot{it in listOf(' ','\r','\n','\t')}
            else text
        val key=keyObject(encoded)?:return null
        val canonical=Base64.getEncoder().encodeToString(key.encoded)
        if(canonical!=encoded)return null
        return Key(canonical,sha256(key.encoded))
    }
    fun verifies(key:Key,manifest:ByteArray,detached:ByteArray):Boolean=runCatching{
        if(manifest.isEmpty()||manifest.size>MAX_MANIFEST||detached.isEmpty()||detached.size>MAX_SIGNATURE||
            detached.any{it.toInt() !in 32..126&&it.toInt() !in listOf(10,13)})return@runCatching false
        val real=keyObject(key.encoded)?:return@runCatching false
        if(sha256(real.encoded)!=key.fingerprint)return@runCatching false
        val text=detached.toString(Charsets.US_ASCII).trim()
        if(!encodedPattern.matches(text))return@runCatching false
        val signature=Base64.getDecoder().decode(text)
        if(Base64.getEncoder().encodeToString(signature)!=text||signature.size!=(real.modulus.bitLength()+7)/8)return@runCatching false
        Signature.getInstance("SHA256withRSA").run{initVerify(real);update(manifest);verify(signature)}
    }.getOrDefault(false)
    private fun strictUtf8(bytes:ByteArray):String=Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString()
    fun manifest(bytes:ByteArray,base:String):Manifest?=runCatching{
        if(bytes.isEmpty()||bytes.size>MAX_MANIFEST||!base.startsWith("https://raw.githubusercontent.com/")||!base.endsWith("/main/content/"))
            return@runCatching null
        JsonReader(StringReader(strictUtf8(bytes))).use{r->
            r.isLenient=false
            fun text():String{require(r.peek()==JsonToken.STRING);return r.nextString()}
            fun number():Long{require(r.peek()==JsonToken.NUMBER);val raw=r.nextString();require(raw.matches(Regex("[1-9][0-9]{0,10}")));return raw.toLong()}
            r.beginObject()
            var version:Int?=null
            var entries:List<Entry>?=null
            val names=hashSetOf<String>()
            while(r.hasNext()){
                when(val name=r.nextName().also{require(names.add(it))}){
                    "version"->version=number().also{require(it<=Int.MAX_VALUE)}.toInt()
                    "files"->{
                        val files=mutableListOf<Entry>()
                        r.beginArray()
                        while(r.hasNext()){
                            require(files.size<MAX_FILES)
                            r.beginObject()
                            val values=hashMapOf<String,String>()
                            var size:Long?=null
                            val fields=hashSetOf<String>()
                            while(r.hasNext()){
                                val key=r.nextName();require(fields.add(key))
                                if(key=="size")size=number()
                                else {require(key in setOf("id","file","url","sha256"));values[key]=text()}
                            }
                            r.endObject()
                            val id=values["id"].orEmpty();val file=values["file"].orEmpty()
                            val hash=values["sha256"].orEmpty().lowercase(Locale.ROOT)
                            val byteCount=size?:error("Dosya boyutu eksik")
                            require(idPattern.matches(id)&&filePattern.matches(file)&&hashPattern.matches(hash)&&
                                values["url"]==base+file&&byteCount in 1L..MAX_CONTENT.toLong())
                            files.add(Entry(id,file,byteCount,hash))
                        }
                        r.endArray()
                        require(files.isNotEmpty()&&files.map{it.id}.distinct().size==files.size&&files.map{it.file}.distinct().size==files.size)
                        entries=files.toList()
                    }
                    else->error("Bilinmeyen manifest alanı")
                }
            }
            r.endObject()
            require(r.peek()==JsonToken.END_DOCUMENT&&version!=null&&entries!=null)
            Manifest(version!!,entries!!,sha256(bytes))
        }
    }.getOrNull()
    /** Signed mirror cannot replay an older accepted version or change same version content. */
    fun versionAllowed(previous:Manifest?,next:Manifest,signed:Boolean):Boolean =
        previous==null||!signed||next.version>previous.version||
            next.version==previous.version&&next.digest==previous.digest
    fun validData(bytes:ByteArray,entry:Entry):Boolean =
        bytes.size.toLong()==entry.size&&sha256(bytes)==entry.hash
}
