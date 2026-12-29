package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test
import java.security.KeyPairGenerator
import java.security.Signature
import java.util.Base64

class CatalogTrustPolicyTest {
    private val p=CatalogTrustPolicy
    private val base="https://raw.githubusercontent.com/owner/repo/main/content/"
    private val content="""{"categories":[]}""".toByteArray()
    private val hash=p.sha256(content)
    private fun raw(version:Int=1,url:String=base+"catalog.json",sha:String=hash):ByteArray =
        """{"version":$version,"files":[{"id":"catalog","file":"catalog.json","url":"$url","size":${content.size},"sha256":"$sha"}]}""".toByteArray()
    @Test fun exactSourceManifestAndContentHashRequired() {
        val parsed=p.manifest(raw(),base)!!
        assertEquals("catalog",parsed.entries.single().id)
        assertTrue(p.validData(content,parsed.entries.single()))
        assertFalse(p.validData(content.copyOf().also{it[0]=0},parsed.entries.single()))
        assertNull(p.manifest(raw(url="https://other.example/catalog.json"),base))
        assertNull(p.manifest(raw().toString(Charsets.UTF_8).replace("\"version\":1","\"version\":1,\"version\":1").toByteArray(),base))
        assertNull(p.manifest(raw().toString(Charsets.UTF_8).replace("\"size\":${content.size}","\"size\":\"${content.size}\"").toByteArray(),base))
        assertNull(p.manifest(raw().toString(Charsets.UTF_8).replace("\"id\":\"catalog\"","\"id\":\"../bad\"").toByteArray(),base))
    }
    @Test fun pinnedPublicKeyAuthenticatesExactBytesRejectsTamperingAndWrongKey() {
        val generator=KeyPairGenerator.getInstance("RSA").apply{initialize(2048)}
        val pair=generator.generateKeyPair()
        val public=Base64.getEncoder().encodeToString(pair.public.encoded)
        val pin=p.publicKey("-----BEGIN PUBLIC KEY-----\n$public\n-----END PUBLIC KEY-----")!!
        val message=raw()
        val sig=Signature.getInstance("SHA256withRSA").run{initSign(pair.private);update(message);Base64.getEncoder().encode(sign())}
        assertTrue(p.verifies(pin,message,sig))
        assertFalse(p.verifies(pin,raw(version=2),sig))
        assertFalse(p.verifies(pin,message,sig.copyOf().also{it[0]=(it[0].toInt() xor 1).toByte()}))
        val wrong=p.publicKey(Base64.getEncoder().encodeToString(generator.generateKeyPair().public.encoded))!!
        assertFalse(p.verifies(wrong,message,sig))
        assertNull(p.publicKey(Base64.getEncoder().encodeToString(pair.private.encoded)))
    }
    @Test fun signedVersionPreventsRollbackSameVersionMutationButUnsignedCompatibilityRemains() {
        val previous=p.manifest(raw(2),base)!!
        assertFalse(p.versionAllowed(previous,p.manifest(raw(1),base)!!,true))
        assertFalse(p.versionAllowed(previous,p.manifest(raw(2,sha="a".repeat(64)),base)!!,true))
        assertTrue(p.versionAllowed(previous,previous,true))
        assertTrue(p.versionAllowed(previous,p.manifest(raw(3),base)!!,true))
        assertTrue(p.versionAllowed(previous,p.manifest(raw(1),base)!!,false))
    }
}
