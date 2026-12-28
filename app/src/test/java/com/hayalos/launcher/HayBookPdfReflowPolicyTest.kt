package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookPdfReflowPolicyTest{
    @Test fun actualPageOnlyAndPreservedText(){
        val p=HayBookPdfReflowPolicy.result(2,4," ilk satır\n\n ikinci ",HayBookPdfReflowPolicy.Source.EMBEDDED)
        assertEquals("ilk satır\n\n ikinci",p?.text)
        assertEquals(2,p?.index)
        assertNull(HayBookPdfReflowPolicy.result(4,4,"text",HayBookPdfReflowPolicy.Source.EMBEDDED))
        assertNull(HayBookPdfReflowPolicy.result(0,4," ",HayBookPdfReflowPolicy.Source.LATIN_OCR))
        assertNull(HayBookPdfReflowPolicy.result(0,4,"x".repeat(120001),HayBookPdfReflowPolicy.Source.EMBEDDED))
    }
}
