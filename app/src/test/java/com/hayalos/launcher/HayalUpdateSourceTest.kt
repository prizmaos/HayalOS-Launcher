package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayalUpdateSourceTest {
    private val tag = "v4.4.0-ci.100019"
    private val name = "HayalOS-4.4.0-ci.100019-arm64-v8a.apk"
    private val publicSource = HayalUpdateSource.PUBLIC
    private val privateSource = HayalUpdateSource.PRIVATE
    private val publicApi = "https://api.github.com/repos/prizmaos/HayalOS-Updates/releases/assets/1"
    private val privateApi = "https://api.github.com/repos/prizmaos/HayalOS-Launcher/releases/assets/1"

    @Test fun normalStableUsesPublicWithoutCredentials() {
        assertEquals(publicSource, HayalUpdateSource.select("ci", false))
        assertEquals("https://api.github.com/repos/prizmaos/HayalOS-Updates/releases/tags/latest", publicSource.tagUrl("latest"))
        assertEquals("", publicSource.credential("never-forward"))
        assertEquals(publicSource, HayalUpdateSource.select("ci", true))
        assertEquals(privateSource, HayalUpdateSource.select("ci", true, preferPrivateCi=true))
        assertEquals(publicSource, HayalUpdateSource.select("ci", false, preferPrivateCi=true))
        assertEquals(privateSource, HayalUpdateSource.select("debug", false))
        assertEquals("owner-token", privateSource.credential("owner-token"))
    }

    @Test fun onlyExactImmutablePublicAssetAccepted() {
        val url = "${publicSource.web}/download/$tag/$name"
        val page = "${publicSource.web}/tag/$tag"
        assertTrue(publicSource.accepts(tag, name, url, publicApi, page))
        assertFalse(publicSource.accepts(tag, name, url, privateApi, page))
        assertFalse(publicSource.accepts(tag, name, "$url?x=1", publicApi, page))
        assertFalse(publicSource.accepts(tag, name, "${publicSource.web}/download/latest/$name", publicApi, page))
        assertFalse(publicSource.accepts(tag, name, url, publicApi, "${privateSource.web}/tag/$tag"))
        assertFalse(publicSource.accepts(tag, "source.zip", "${publicSource.web}/download/$tag/source.zip", publicApi, page))
        assertFalse(publicSource.accepts(tag, name, url, "$publicApi/other", page))
        assertFalse(publicSource.accepts(tag, name, url, publicApi, "$page/other"))
    }

    @Test fun privateAndPublicCannotBeMixed() {
        val url = "${privateSource.web}/download/$tag/$name"
        val page = "${privateSource.web}/tag/$tag"
        assertTrue(privateSource.accepts(tag, name, url, privateApi, page))
        assertFalse(publicSource.accepts(tag, name, url, privateApi, page))
        assertFalse(privateSource.accepts(tag, name, url, publicApi, page))
        assertNotEquals(publicSource.id, privateSource.id)
    }

    @Test fun publicDebugAndUntrustedTagRejected() {
        val debug = "v4.4.0-debug.100019"
        val debugName = "HayalOS-debug-4.4.0-ci.100019.apk"
        assertFalse(publicSource.accepts(debug, debugName, "${publicSource.web}/download/$debug/$debugName", publicApi, "${publicSource.web}/tag/$debug"))
        assertThrows(IllegalArgumentException::class.java) { publicSource.tagUrl("latest-debug") }
        assertThrows(IllegalArgumentException::class.java) { publicSource.tagUrl("../other") }
        assertThrows(IllegalArgumentException::class.java) { publicSource.tagUrl(debug) }
        assertEquals("https://api.github.com/repos/prizmaos/HayalOS-Launcher/releases/tags/latest-debug", privateSource.tagUrl("latest-debug"))
        assertEquals(GeminiRelease.tagUrl("hayalos-components-v1"), privateSource.tagUrl("hayalos-components-v1"))
        assertEquals(GeminiRelease.tagUrl("haybook-editions-v1"), privateSource.tagUrl("haybook-editions-v1"))
    }
}
