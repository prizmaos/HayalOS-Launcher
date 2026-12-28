package com.hayalos.launcher

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.*
import org.junit.Test

class WallpaperRemotePolicyTest {
    @Test fun onlyExactHttpsCommonsMediaHostIsAccepted() {
        assertNotNull(WallpaperRemotePolicy.approved("https://upload.wikimedia.org/wikipedia/commons/a/ab/Photo.jpg"))
        listOf(
            "http://upload.wikimedia.org/photo.jpg",
            "https://upload.wikimedia.org.attacker.example/photo.jpg",
            "https://upload.wikimedia.org@127.0.0.1/photo.jpg",
            "https://upload.wikimedia.org:444/photo.jpg",
            "file:///etc/passwd",
            "https://upload.wikimedia.org/%2e%2e/photo.jpg"
        ).forEach { assertNull(WallpaperRemotePolicy.approved(it)) }
    }
    @Test fun redirectIsRevalidatedAndHashIsStable() {
        val uri = WallpaperRemotePolicy.approved("https://upload.wikimedia.org/a/photo.jpg")!!
        assertEquals("https://upload.wikimedia.org/b/thumbnail.jpg", WallpaperRemotePolicy.redirect(uri, "/b/thumbnail.jpg").toString())
        assertNull(WallpaperRemotePolicy.redirect(uri, "https://example.org/file.jpg"))
        assertEquals(64, WallpaperRemotePolicy.cacheKey(uri.toString()).length)
        assertNotEquals(WallpaperRemotePolicy.cacheKey(uri.toString()), WallpaperRemotePolicy.cacheKey(uri.toString()+"?different"))
    }
    @Test fun boundedCopyAcceptsExactSizeAndRejectsOverflowAndEmpty() {
        val out = ByteArrayOutputStream()
        assertEquals(4L, WallpaperRemotePolicy.copyBounded(ByteArrayInputStream(byteArrayOf(1,2,3,4)),out,4))
        assertArrayEquals(byteArrayOf(1,2,3,4),out.toByteArray())
        assertThrows(IllegalArgumentException::class.java) {
            WallpaperRemotePolicy.copyBounded(ByteArrayInputStream(byteArrayOf(1,2,3,4,5)),ByteArrayOutputStream(),4)
        }
        assertThrows(IllegalArgumentException::class.java) {
            WallpaperRemotePolicy.copyBounded(ByteArrayInputStream(byteArrayOf()),ByteArrayOutputStream(),4)
        }
    }
    @Test fun invalidAndExcessivelyLargeDimensionsAreRejected() {
        assertTrue(WallpaperRemotePolicy.validDimensions(1920,1080))
        assertFalse(WallpaperRemotePolicy.validDimensions(0,1080))
        assertFalse(WallpaperRemotePolicy.validDimensions(32768,32768))
    }
}
