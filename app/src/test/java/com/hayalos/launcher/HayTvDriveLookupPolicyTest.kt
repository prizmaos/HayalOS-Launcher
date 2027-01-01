package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvDriveLookupPolicyTest {
    private val p=HayTvDriveLookupPolicy
    private val md5="9e107d9d372bb6826bd81d3542a419d6"
    private fun entry(id:String,mime:String="video/mp4",size:Long?=42,hash:String?=md5)=
        HayTvDriveLookupPolicy.Entry(id,mime,size,hash)
    private fun rejects(action:()->Unit){
        try{action();fail("Expected ambiguous or incomplete Drive lookup to fail")}
        catch(_:HayTvDriveLookupPolicy.DestinationException){}
    }

    @Test fun emptyIntermediatePageDoesNotAuthorizeDuplicateCreate(){
        val calls=mutableListOf<String?>()
        val found=p.collect{ token ->
            calls.add(token)
            if(token==null)HayTvDriveLookupPolicy.Page(emptyList(),"page-2")
            else HayTvDriveLookupPolicy.Page(listOf(entry("id1")),null)
        }
        assertEquals(listOf(null,"page-2"),calls)
        assertTrue(p.alreadyUploaded(found,42,md5))
    }
    @Test fun exactFileOnlyAndNoOverwritingSameName(){
        assertFalse(p.alreadyUploaded(emptyList(),42,md5))
        assertTrue(p.alreadyUploaded(listOf(entry("id1",hash=md5.uppercase())),42,md5))
        rejects{p.alreadyUploaded(listOf(entry("id1",size=43)),42,md5)}
        rejects{p.alreadyUploaded(listOf(entry("id1",hash=null)),42,md5)}
        rejects{p.alreadyUploaded(listOf(entry("id1"),entry("id2")),42,md5)}
        rejects{p.alreadyUploaded(listOf(entry("id1",mime=p.FOLDER_MIME)),42,md5)}
    }
    @Test fun sameNameFolderMustBeUniqueAndActuallyFolder(){
        assertNull(p.existingFolder(emptyList()))
        assertEquals("folder1",p.existingFolder(listOf(entry("folder1",mime=p.FOLDER_MIME))))
        rejects{p.existingFolder(listOf(entry("id1")))}
        rejects{p.existingFolder(listOf(entry("id1",mime=p.FOLDER_MIME),entry("id2",mime=p.FOLDER_MIME)))}
    }
    @Test fun rejectsIncompleteRepeatedTokensMalformedIdsAndPageLimit(){
        rejects{p.collect{HayTvDriveLookupPolicy.Page(emptyList(),null,incomplete=true)}}
        rejects{p.collect{HayTvDriveLookupPolicy.Page(emptyList(),"same")}}
        rejects{p.collect{HayTvDriveLookupPolicy.Page(listOf(entry("bad id")),null)}}
        rejects{p.collect{HayTvDriveLookupPolicy.Page(listOf(entry("id1"),entry("id1")),null)}}
        var count=0
        rejects{p.collect{HayTvDriveLookupPolicy.Page(emptyList(),"next-${++count}")}}
        assertEquals(p.MAX_PAGES,count)
    }
}
