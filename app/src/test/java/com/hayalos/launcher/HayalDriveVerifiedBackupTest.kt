package com.hayalos.launcher

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import java.util.Base64

class HayalDriveVerifiedBackupTest {
    private fun b64(n:Int)=Base64.getEncoder().encodeToString(ByteArray(n))
    private val envelope="""{"format":"HayalOS-encrypted-backup-v1","salt":"${b64(16)}","nonce":"${b64(12)}","data":"${b64(32)}"}"""
    private val id="test_file_12345"
    private fun client(download:String,calls:MutableList<String>,returnedId:String=id):HayalDriveClient {
        val http=OkHttpClient.Builder().addInterceptor{chain->
            val req=chain.request()
            assertEquals("www.googleapis.com",req.url.host)
            assertEquals("Bearer test-only-token",req.header("Authorization"))
            calls.add(req.method+" "+req.url.encodedPath)
            val text=if(req.method=="POST") {
                assertTrue(req.url.encodedPath.startsWith("/upload/drive/v3/files"))
                """{"id":"$returnedId"}"""
            }else{
                assertEquals("/drive/v3/files/$id",req.url.encodedPath)
                assertEquals("media",req.url.queryParameter("alt"))
                download
            }
            Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(text.toResponseBody("application/json".toMediaType())).build()
        }.build()
        return HayalDriveClient(DriveApiConfig("unit-test-only"),http)
    }
    @Test fun uploadSuccessRequiresExactReadback() {
        val calls=mutableListOf<String>()
        assertEquals(id,client(envelope,calls).uploadEncryptedBackup("test-only-token","backup.json",envelope).getOrThrow())
        assertEquals(listOf("POST /upload/drive/v3/files","GET /drive/v3/files/$id"),calls)
    }
    @Test fun corruptReadbackFailsAndDoesNotAutomaticallyDelete() {
        val calls=mutableListOf<String>()
        val corrupted=envelope.replace("\"data\":\"A","\"data\":\"B")
        assertNotEquals(envelope,corrupted)
        assertTrue(client(corrupted,calls).uploadEncryptedBackup("test-only-token","backup.json",envelope).isFailure)
        assertEquals(2,calls.size)
        assertTrue(calls.none{it.startsWith("DELETE")})
    }
    @Test fun invalidIdFailsBeforeReadAndOversizedReadFails() {
        val calls=mutableListOf<String>()
        assertTrue(client(envelope,calls,returnedId="bad/id").uploadEncryptedBackup("test-only-token","backup.json",envelope).isFailure)
        assertEquals(1,calls.size)
        val other=mutableListOf<String>()
        assertTrue(client("x".repeat(HayalCloudBackup.MAX_FILE+1),other).downloadBackup("test-only-token",id).isFailure)
    }
}
