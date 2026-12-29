package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream

class HayalWebDavBackupTest {
    @Test fun onlyExplicitHttpsWithoutEmbeddedCredentialsOrQueryIsAllowed() {
        assertNotNull(HayalWebDavBackupPolicy.endpoint("https://backup.example.test:8443/dav/folder/"))
        for (raw in listOf("http://backup.example.test/dav","https://user:pass@backup.example.test/dav",
            "https://backup.example.test/dav?token=x","https://backup.example.test/dav#frag",
            "https://backup.example.test/dav\n","file:///tmp/backup")) {
            assertNull(raw, HayalWebDavBackupPolicy.endpoint(raw))
        }
    }

    @Test fun backupNameRemainsOnePathSegmentAndSameOrigin() {
        val base = requireNotNull(HayalWebDavBackupPolicy.endpoint("https://backup.example.test/dav/a%20b/"))
        val name = "HayalOS-20261230-012345-12345678.json"
        val target = HayalWebDavBackupPolicy.child(base,name)
        assertEquals("https://backup.example.test/dav/a%20b/$name", target.toString())
        assertNull(HayalWebDavBackupPolicy.fileEndpoint("https://backup.example.test/dav/"))
        assertNotNull(HayalWebDavBackupPolicy.fileEndpoint(target.toString()))
        assertNull(HayalWebDavBackupPolicy.fileEndpoint("https://backup.example.test/dav/file.zip"))
    }

    @Test fun credentialsRejectControlCharactersAndUnpairedPassword() {
        assertTrue(HayalWebDavBackupPolicy.validCredentials("owner","secret"))
        assertTrue(HayalWebDavBackupPolicy.validCredentials("",""))
        assertFalse(HayalWebDavBackupPolicy.validCredentials("","secret"))
        assertFalse(HayalWebDavBackupPolicy.validCredentials("owner:admin","secret"))
        assertFalse(HayalWebDavBackupPolicy.validCredentials("owner","bad\nvalue"))
    }

    @Test fun readbackRechecksOwnerAndHardByteLimit() {
        val data=byteArrayOf(1,2,3)
        assertArrayEquals(data,HayalWebDavBackupPolicy.readBounded(ByteArrayInputStream(data),3){true})
        assertTrue(runCatching{HayalWebDavBackupPolicy.readBounded(ByteArrayInputStream(data),2){true}}.isFailure)
        assertTrue(runCatching{HayalWebDavBackupPolicy.readBounded(ByteArrayInputStream(data),3){false}}.isFailure)
    }
}
