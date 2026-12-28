package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookReadAloudPolicyTest{
    @Test fun agreementUsesOrderAndTurkishNormalization(){
        assertEquals(100,HayBookReadAloudPolicy.compare("İyi günler arkadaşlar","iyi gunler arkadaslar")?.agreement)
        assertEquals(1,HayBookReadAloudPolicy.compare("Bir iki üç dört","bir üç dört")?.edits)
        assertTrue(requireNotNull(HayBookReadAloudPolicy.compare("bir iki üç dört","dört üç iki bir")).edits>0)
        assertNull(HayBookReadAloudPolicy.compare("bir iki üç",""))
    }
    @Test fun takesOnlyBoundedRealText(){
        assertNull(HayBookReadAloudPolicy.prompt("İki kelime"))
        val phrase=requireNotNull(HayBookReadAloudPolicy.prompt((1..40).joinToString(" "){"kelime$it"}))
        assertEquals(18,phrase.split(' ').size)
        assertTrue(phrase.length<=600)
    }
}
