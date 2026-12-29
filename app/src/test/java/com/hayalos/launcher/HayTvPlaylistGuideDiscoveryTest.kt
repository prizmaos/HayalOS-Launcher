package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

class HayTvPlaylistGuideDiscoveryTest {
    @Test fun boundedHeaderFromPlainAndCompressedPlaylist(){
        val guide="https://guide.example.invalid/guide.xml"
        val bytes=("\uFEFF#EXTM3U x-tvg-url=\""+guide+"\"\r\n#EXTINF:-1,Test\nhttps://example.invalid/stream").toByteArray()
        assertEquals(guide,HayTvEpgSourcePolicy.readPlaylistGuide(bytes.inputStream()))
        val compressed=ByteArrayOutputStream()
        GZIPOutputStream(compressed).use{it.write(bytes)}
        assertEquals(guide,HayTvEpgSourcePolicy.readPlaylistGuide(compressed.toByteArray().inputStream()))
    }
    @Test fun invalidAndOversizedHeadersAreNotUsed(){
        assertNull(HayTvEpgSourcePolicy.readPlaylistGuide(("#EXTM3U "+"x".repeat(8192)).byteInputStream()))
        assertNull(HayTvEpgSourcePolicy.readPlaylistGuide("#EXTM3U url-tvg=\"http://example.invalid/guide.xml\"".byteInputStream()))
        assertNull(HayTvEpgSourcePolicy.readPlaylistGuide("#EXTM3U url-tvg=\"https://example.invalid/a.xml\" x-tvg-url=\"https://example.invalid/b.xml\"".byteInputStream()))
    }
}
