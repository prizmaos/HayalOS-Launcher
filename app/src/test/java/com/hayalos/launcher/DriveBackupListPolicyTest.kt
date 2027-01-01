package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class DriveBackupListPolicyTest {
    private val p=DriveBackupListPolicy
    private fun rejects(action:()->Unit){
        try{action();fail("Expected a failed Drive listing")}
        catch(_:IllegalStateException){}
    }
    @Test fun malformedAndIncompleteResponsesNeverBecomeEmptySuccess(){
        listOf("not JSON","[]","{}","{\"files\":null}","{\"files\":[{}]}","{\"files\":[],\"incompleteSearch\":true}",
            "{\"files\":[],\"incompleteSearch\":\"false\"}","{\"files\":[{\"id\":\"abcdef12\",\"name\":\"backup.json\",\"size\":\"-1\"}]}")
            .forEach{raw->rejects{p.parsePage(raw)}}
        assertTrue(p.parsePage("{\"files\":[],\"incompleteSearch\":false}").files.isEmpty())
    }
    @Test fun emptyPageWithTokenFetchesNextPageRatherThanClaimingNoBackups(){
        val calls=mutableListOf<String?>()
        val files=p.collect{token->
            calls.add(token)
            if(token==null)p.parsePage("{\"files\":[],\"nextPageToken\":\"next\"}")
            else p.parsePage("{\"files\":[{\"id\":\"abcdef12\",\"name\":\"backup.json\",\"size\":\"42\",\"modifiedTime\":\"2026-12-01\"}]}")
        }
        assertEquals(listOf(null,"next"),calls)
        assertEquals(listOf(DriveBackupFile("abcdef12","backup.json",42,"2026-12-01")),files)
    }
    @Test fun latestTwentyAndRepeatedOrAmbiguousPageEvidenceAreBounded(){
        val files=(1..20).map{DriveBackupFile("abcdef"+it,"file$it.json",42,"")}
        assertEquals(files,p.collect{DriveBackupListPolicy.Page(files,"unused")})
        rejects{p.collect{DriveBackupListPolicy.Page(emptyList(),"repeat")}}
        rejects{p.collect{DriveBackupListPolicy.Page(listOf(files.first()),"next")}}
        var count=0
        rejects{p.collect{DriveBackupListPolicy.Page(emptyList(),"next-${++count}")}}
        assertEquals(8,count)
    }
}
