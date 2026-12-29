package com.hayalos.launcher

import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest

/** Byte-level verification is independent of provider-reported size/hash. */
internal object HayalSafVerification {
    data class Digest(val bytes:Long,val sha256:String)
    data class Child(val id:String,val name:String,val mime:String)
    const val MAX_CHILDREN=12_000
    const val DIRECTORY="vnd.android.document/directory"

    /** Exactly one matching named document; duplicates and name/type collisions fail closed. */
    fun named(children:List<Child>,name:String,mime:String?=null):Child? {
        require(children.size<=MAX_CHILDREN && children.map{it.id}.toSet().size==children.size)
        val matches=children.filter{it.name==name}
        require(matches.size<=1)
        return matches.singleOrNull()?.also{require(mime==null||it.mime==mime)}
    }
    /** A returned provider ID must be new in this parent's complete bounded child list. */
    fun created(before:List<Child>,after:List<Child>,returnedId:String,name:String,mime:String?=null):Child? {
        if(returnedId.isBlank() || before.any{it.id==returnedId||it.name==name})return null
        return runCatching{named(after,name,mime)?.takeIf{it.id==returnedId}}.getOrNull()
    }

    /** Read exactly expected bytes (and reject any extra byte), optionally write, and return SHA-256. */
    fun digest(input:InputStream,expected:Long,output:OutputStream?=null,checkpoint:()->Unit={}):Digest {
        require(expected>=0)
        val md=MessageDigest.getInstance("SHA-256")
        val buffer=ByteArray(128*1024)
        var count=0L
        while(count<expected) {
            checkpoint()
            val want=minOf(buffer.size.toLong(),expected-count).toInt()
            val n=input.read(buffer,0,want)
            require(n in 1..want){"Dosya eksik veya okunamadı."}
            output?.write(buffer,0,n)
            md.update(buffer,0,n)
            count+=n
        }
        checkpoint()
        require(input.read()==-1){"Dosya beklenenden büyük."}
        return Digest(count,md.digest().joinToString("") { "%02x".format(java.util.Locale.ROOT,it.toInt() and 255) })
    }
    fun matches(first:Digest,second:Digest)=first==second
}
