package com.hayalos.launcher

import java.io.File
import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Test

class HayTvRecordingTransferPolicyTest {
    @Test fun targetOnlyAcceptsTheSupportedExplicitDestinations(){
        val p=HayTvRecordingTransferPolicy
        assertEquals(HayTvRecordingTransferPolicy.Target.DRIVE,p.target("drive:owner@example.invalid"))
        assertEquals(HayTvRecordingTransferPolicy.Target.WEBDAV,p.target("webdav:12345678-1234-1234-1234-123456789abc"))
        assertEquals(HayTvRecordingTransferPolicy.Target.DOCUMENT,p.target("content://example.documents/tree/root%3Arecordings"))
        for(bad in listOf("","drive:","drive:owner\nsecond","webdav:bad","file:///storage/recordings","https://example.invalid","content://example.documents/document/item"))
            assertNull(bad,p.target(bad))
    }

    private fun temporary(block:(File,File)->Unit){
        val root=Files.createTempDirectory("haytv-transfer-test").toFile()
        try{val folder=File(root,"haytv-dvr-12345678-1234-1234-1234-123456789abc").apply{mkdir()}
            block(root,folder)
        }finally{root.deleteRecursively()}
    }
    private fun File.put(name:String,text:String="data")=File(this,name).apply{writeText(text)}
    private fun rejected(block:()->Unit){
        try{block();fail("Invalid snapshot accepted")}catch(_:IllegalArgumentException){}
    }

    @Test fun noMarkerOrEmptyRecordingNeverTransfers()=temporary{root,folder->
        folder.put("video.mp4")
        rejected{HayTvRecordingTransferPolicy.completedFiles(root,folder)}
        folder.put("title.txt")
        folder.put("video.mp4","")
        rejected{HayTvRecordingTransferPolicy.completedFiles(root,folder)}
        folder.put("video.mp4","valid fixture")
        assertEquals(listOf("video.mp4","title.txt"),HayTvRecordingTransferPolicy.completedFiles(root,folder).map{it.name})
    }
    @Test fun partiallyCapturedButFinalizedHlsRetainsActualSegmentsOnly()=temporary{root,folder->
        folder.put("title.txt","Partial capture")
        folder.put("metadata.json","{}")
        folder.put("s-1.ts")
        folder.put("s-2.ts")
        folder.put("index.m3u8","#EXTM3U\n#EXTINF:3,\ns-1.ts\n#EXTINF:3,\ns-2.ts\n")
        rejected{HayTvRecordingTransferPolicy.completedFiles(root,folder)}
        folder.put("index.m3u8","#EXTM3U\n#EXTINF:3,\ns-1.ts\n#EXTINF:3,\ns-2.ts\n#EXT-X-ENDLIST\n")
        assertEquals(listOf("metadata.json","s-1.ts","s-2.ts","index.m3u8","title.txt"),HayTvRecordingTransferPolicy.completedFiles(root,folder).map{it.name})
        File(folder,"s-2.ts").delete()
        rejected{HayTvRecordingTransferPolicy.completedFiles(root,folder)}
    }
    @Test fun unrelatedFilesAndSymlinksDoNotBecomeCloudUploads()=temporary{root,folder->
        folder.put("title.txt");folder.put("video.mp4")
        folder.put("unrelated.txt")
        rejected{HayTvRecordingTransferPolicy.completedFiles(root,folder)}
        File(folder,"unrelated.txt").delete()
        File(folder,"video.mp4").delete()
        val external=root.put("external.mp4")
        Files.createSymbolicLink(File(folder,"video.mp4").toPath(),external.toPath())
        rejected{HayTvRecordingTransferPolicy.completedFiles(root,folder)}
    }
    @Test fun resumableSessionIsBoundToAccountParentAndContent(){
        val p=HayTvRecordingTransferPolicy
        val a=p.sessionKey("a","parent","video.mp4",5,"deadbeef")
        assertEquals(a,p.sessionKey("a","parent","video.mp4",5,"DEADBEEF"))
        assertNotEquals(a,p.sessionKey("b","parent","video.mp4",5,"deadbeef"))
        assertNotEquals(a,p.sessionKey("a","other","video.mp4",5,"deadbeef"))
        assertNotEquals(a,p.sessionKey("a","parent","video.mp4",6,"deadbeef"))
    }
}
