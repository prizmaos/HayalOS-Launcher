package com.hayalos.launcher

import java.io.InputStream
import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import javax.crypto.spec.GCMParameterSpec

/** Portable passphrase-protected progress only. No book bytes, child content, account or device credential. */
internal object HayBookProtectedProgressCodec {
    private val magic="HAYBOOK_PROTECTED_PROGRESS_V1\n".toByteArray(Charsets.US_ASCII)
    private const val SALT_BYTES=16
    private const val NONCE_BYTES=12
    private const val TAG_BYTES=16
    private const val KDF_ROUNDS=210_000
    val MIN_BYTES=magic.size+SALT_BYTES+NONCE_BYTES+TAG_BYTES+1
    val MAX_BYTES=HayBookProgressTransferPolicy.MAX_BYTES+magic.size+SALT_BYTES+NONCE_BYTES+TAG_BYTES
    fun isProtectedName(name:String):Boolean{
        fun suffix(value:String)=value.trim().trim('.', ' ').substringAfterLast('.',"").equals("haysecure",true)
        // Also match the transfer store's sanitized/truncated projection, so a relay cannot
        // disguise the protected extension with trailing whitespace or an overlong raw name.
        val projected=name.trim().replace(Regex("[^\\p{L}\\p{N}._ -]"),"_").trim('.', ' ').take(120)
        return suffix(name)||suffix(projected)
    }
    fun sizeValid(bytes:Long)=bytes in MIN_BYTES.toLong()..MAX_BYTES.toLong()
    fun validPassword(value:CharArray)=value.size in 12..128&&value.any{!it.isWhitespace()}
    private fun derive(password:CharArray,salt:ByteArray):SecretKeySpec {
        require(validPassword(password)&&salt.size==SALT_BYTES)
        val spec=PBEKeySpec(password,salt,KDF_ROUNDS,256)
        val bytes=try{SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded}finally{spec.clearPassword()}
        return try{SecretKeySpec(bytes,"AES")}finally{bytes.fill(0)}
    }
    fun encrypt(snapshot:HayBookProgressTransferPolicy.Snapshot,password:CharArray):ByteArray{
        require(validPassword(password))
        val random=SecureRandom()
        val salt=ByteArray(SALT_BYTES).also{random.nextBytes(it)}
        val nonce=ByteArray(NONCE_BYTES).also{random.nextBytes(it)}
        val plain=HayBookProgressTransferCodec.encode(snapshot)
        return try{
            val cipher=Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE,derive(password,salt),GCMParameterSpec(TAG_BYTES*8,nonce))
            cipher.updateAAD(magic)
            (magic+salt+nonce+cipher.doFinal(plain)).also{require(it.size<=MAX_BYTES)}
        }finally{plain.fill(0)}
    }
    fun decrypt(bytes:ByteArray,password:CharArray):HayBookProgressTransferPolicy.Snapshot {
        require(validPassword(password)&&sizeValid(bytes.size.toLong()))
        require(bytes.copyOfRange(0,magic.size).contentEquals(magic))
        val salt=bytes.copyOfRange(magic.size,magic.size+SALT_BYTES)
        val ivStart=magic.size+SALT_BYTES
        val nonce=bytes.copyOfRange(ivStart,ivStart+NONCE_BYTES)
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,derive(password,salt),GCMParameterSpec(TAG_BYTES*8,nonce))
        cipher.updateAAD(magic)
        val plain=cipher.doFinal(bytes.copyOfRange(ivStart+NONCE_BYTES,bytes.size))
        return try{HayBookProgressTransferCodec.decode(plain)}finally{plain.fill(0)}
    }
    /** Container identification only. Authentication requires the receiving owner's passphrase. */
    fun headerMatches(file:java.io.File):Boolean {return runCatching{
        if(!file.isFile||!sizeValid(file.length()))return false
        val header=ByteArray(magic.size)
        file.inputStream().use{stream->var offset=0;while(offset<header.size){val count=stream.read(header,offset,header.size-offset);if(count<=0)return false;offset+=count}}
        header.contentEquals(magic)
    }.getOrDefault(false)}
    fun read(input:InputStream):ByteArray{
        val out=ByteArrayOutputStream();val buffer=ByteArray(8192)
        while(true){
            val room=MAX_BYTES+1-out.size()
            require(room>0)
            val count=input.read(buffer,0,minOf(buffer.size,room))
            if(count<0)return out.toByteArray()
            require(count>0)
            out.write(buffer,0,count);require(out.size()<=MAX_BYTES)
        }
    }
}
