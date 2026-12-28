package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvWebDavRecordingTest{
    @Test fun onlyExplicitHttpsFolderWithoutEmbeddedSecrets(){
        assertEquals("https://example.org/dav/files",HayTvWebDavRecording.endpoint("https://example.org/dav/files")?.toString())
        for(value in listOf("http://example.org/dav","https://user:pass@example.org/dav","https://example.org/dav?token=secret","https://example.org/dav#target","file:///tmp/file",""))assertNull(value,HayTvWebDavRecording.endpoint(value))
    }
}
