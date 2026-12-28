package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookChildCustomPolicyTest{
    @Test fun onlyBoundedPlainTextWithExplicitAge(){
        assertTrue(HayBookChildCustomPolicy.valid("Masal","Yazar","7–9","Bir varmış\nBir yokmuş."))
        assertFalse(HayBookChildCustomPolicy.valid("","Yazar","7–9","Metin"))
        assertFalse(HayBookChildCustomPolicy.valid("Masal","Yazar","18+","Metin"))
        assertFalse(HayBookChildCustomPolicy.valid("Masal","Yazar","7–9","a".repeat(100001)))
        assertFalse(HayBookChildCustomPolicy.valid("Masal","Yazar","7–9","\u0000"))
    }
}
