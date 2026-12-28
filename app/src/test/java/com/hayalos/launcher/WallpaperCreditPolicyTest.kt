package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class WallpaperCreditPolicyTest {
    @Test fun verifiedCreativeCommonsRecordRequiresAttribution() {
        val p=WallpaperCreditPolicy
        val credit=p.fromMetadata("File:Örnek görsel.jpg","CC BY-SA 4.0","Example Artist")!!
        assertEquals("Example Artist",credit.artist)
        assertTrue(credit.page.startsWith("https://commons.wikimedia.org/wiki/File:"))
        assertTrue(credit.page.contains("%20") || credit.page.contains("_"))
        assertNull(p.fromMetadata("File:Example.jpg","CC BY 4.0",""))
        assertNull(p.fromMetadata("File:Example.jpg","All rights reserved","Artist"))
        assertNull(p.fromMetadata("File:Example.jpg","CC BY-NC 4.0","Artist"))
        assertNull(p.fromMetadata("File:Bad\nTitle.jpg","CC BY 4.0","Artist"))
    }
    @Test fun publicDomainMayLackArtistButNeverUnknownLicense() {
        assertNotNull(WallpaperCreditPolicy.fromMetadata("File:Historic.jpg","Public domain",""))
        assertNotNull(WallpaperCreditPolicy.fromMetadata("File:Historic.jpg","CC0 1.0",""))
        assertNull(WallpaperCreditPolicy.fromMetadata("File:Historic.jpg","",""))
        assertNull(WallpaperCreditPolicy.fromMetadata("https://evil.invalid","Public domain",""))
    }
}
