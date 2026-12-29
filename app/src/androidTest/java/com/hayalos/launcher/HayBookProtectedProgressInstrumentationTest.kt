package com.hayalos.launcher

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HayBookProtectedProgressInstrumentationTest{
    @Test fun encryptedProgressAuthenticatesAndDoesNotExposeNoteOrEdition(){
        val source=HayBookProgressTransferPolicy.Snapshot("a".repeat(64),10,HayBookPosition(2,1,0),
            listOf(HayBookPosition(3,4,0)),listOf(HayBookNote(2,0,"private note text")))
        val password="local-book-share-2026".toCharArray()
        try{
            val first=HayBookProtectedProgressCodec.encrypt(source,password)
            val second=HayBookProtectedProgressCodec.encrypt(source,password)
            assertFalse(first.contentEquals(second))
            assertFalse(first.toString(Charsets.UTF_8).contains("private note text"))
            assertFalse(first.toString(Charsets.UTF_8).contains("a".repeat(64)))
            assertEquals(source,HayBookProtectedProgressCodec.decrypt(first,password))
            assertTrue(runCatching{HayBookProtectedProgressCodec.decrypt(first,"incorrect-password".toCharArray())}.isFailure)
            val tampered=first.copyOf();tampered[tampered.lastIndex]=(tampered.last().toInt() xor 1).toByte()
            assertTrue(runCatching{HayBookProtectedProgressCodec.decrypt(tampered,password)}.isFailure)
            val file=java.io.File.createTempFile("haybook-protected",".haysecure",androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext.cacheDir)
            try{
                file.writeBytes(first)
                assertTrue(HayBookProtectedProgressCodec.headerMatches(file))
                assertTrue(HayCastContentTypePolicy.matches(file,file.name))
                file.writeBytes(byteArrayOf(1,2,3))
                assertFalse(HayBookProtectedProgressCodec.headerMatches(file))
                assertFalse(HayCastContentTypePolicy.matches(file,file.name))
            }finally{file.delete()}
        }finally{password.fill('\u0000')}
    }
}
