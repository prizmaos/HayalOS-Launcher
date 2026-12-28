package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class PortableThemeAppearancePolicyTest {
    @Test fun roundTripOnlyPublicThemeComponents() {
        val values = mapOf("top.clock.background" to -1, "dock.container.width" to 3, "app.com.private.player.background" to -1, "iptv.live.secret.channel.radius" to 2)
        val bytes = requireNotNull(PortableThemeAppearancePolicy.encode("midnight", values))
        val text = bytes.toString(Charsets.US_ASCII)
        assertFalse(text.contains("com.private"))
        assertFalse(text.contains("secret"))
        assertEquals(mapOf("top.clock.background" to -1, "dock.container.width" to 3), PortableThemeAppearancePolicy.decode(bytes, "midnight"))
        assertNull(PortableThemeAppearancePolicy.decode(bytes, "skin-space"))
    }
    @Test fun rejectUntrustedKeysDuplicatesRangesAndUnknownVersion() {
        val prefix = "HAYALOS_THEME_APPEARANCE_V1\nTHEME=midnight\n"
        for (value in listOf("top.clock.width=5", "top.clock.width=2\ntop.clock.width=3", "media.user.id.width=2", "../top.clock.width=2", "top.clock.secret=2", "top.clock.width=2\n")) {
            assertNull(value, PortableThemeAppearancePolicy.decode((prefix + value).toByteArray(), "midnight"))
        }
        assertNull(PortableThemeAppearancePolicy.decode(("HAYALOS_THEME_APPEARANCE_V2\nTHEME=midnight\ntop.clock.width=2").toByteArray(), "midnight"))
        assertNull(PortableThemeAppearancePolicy.decode(ByteArray(16385), "midnight"))
        assertNull(PortableThemeAppearancePolicy.encode("midnight", mapOf("app.private.package.width" to 2)))
    }
}
