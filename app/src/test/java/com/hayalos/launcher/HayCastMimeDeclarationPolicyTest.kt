package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test
import java.nio.file.Files

class HayCastMimeDeclarationPolicyTest {
    @Test fun mediaDeclarationRequiresMatchingSubtype() {
        assertTrue(HayCastContentTypePolicy.declaredMediaTypeMatches("mp4","video/mp4"))
        assertTrue(HayCastContentTypePolicy.declaredMediaTypeMatches("opus","audio/ogg"))
        assertTrue(HayCastContentTypePolicy.declaredMediaTypeMatches("mp3","application/octet-stream"))
        assertFalse(HayCastContentTypePolicy.declaredMediaTypeMatches("mp4","video/webm"))
        assertFalse(HayCastContentTypePolicy.declaredMediaTypeMatches("mp3","audio/flac"))
    }
    @Test fun knownNonVideoContentRejected() {
        val file=Files.createTempFile("cast-content",".part").toFile()
        try{
            file.writeText("<html><body>Not video</body></html>")
            assertFalse(HayCastContentTypePolicy.matches(file,"file.mp4"))
            file.writeBytes(byteArrayOf(0x7f,0x45,0x4c,0x46))
            assertFalse(HayCastContentTypePolicy.matches(file,"file.mp4"))
            file.writeText("ID3")
            assertTrue(HayCastContentTypePolicy.matches(file,"music.mp3"))
            assertFalse(HayCastContentTypePolicy.matches(file,"video.mp4"))
        }finally{file.delete()}
    }
}
