package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class WallpaperLicensePagePolicyTest{
    @Test fun onlyValidatedReceiptCanProduceCanonicalLicensePage(){
        val credit=WallpaperCreditPolicy.fromMetadata("File:forest.jpg","CC BY-SA 4.0","Artist")!!
        assertEquals("https://creativecommons.org/licenses/by-sa/4.0/",WallpaperCreditPolicy.licensePage(credit))
        assertNull(WallpaperCreditPolicy.licensePage(credit.copy(page="https://evil.example/")))
        val cc0=WallpaperCreditPolicy.fromMetadata("File:forest.jpg","CC0 1.0","")!!
        assertEquals("https://creativecommons.org/publicdomain/zero/1.0/",WallpaperCreditPolicy.licensePage(cc0))
    }
}
