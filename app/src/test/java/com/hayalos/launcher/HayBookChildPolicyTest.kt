package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookChildPolicyTest {
    private val s=HayBookChildPolicy.Story("1","Kitap","Yazar","4–6","Metin")
    @Test fun approvalRequiresReviewedExactContentAndAllowedAge(){
        val approved=setOf(HayBookChildPolicy.fingerprint(s))
        assertTrue(HayBookChildPolicy.approved(s,"7–9",approved))
        assertFalse(HayBookChildPolicy.approved(s.copy(text="Değişmiş"),"7–9",approved))
        assertFalse(HayBookChildPolicy.approved(s.copy(age="18+"),"13–17",approved))
        assertFalse(HayBookChildPolicy.approved(s,"0–3",approved))
        assertFalse(HayBookChildPolicy.approved(s,"7–9",emptySet()))
    }
    @Test fun noEmptyOrUntypedStories(){
        val blank=s.copy(text="")
        val unknown=s.copy(age="Belirtilmemiş")
        assertFalse(HayBookChildPolicy.approved(blank,"13–17",setOf(HayBookChildPolicy.fingerprint(blank))))
        assertFalse(HayBookChildPolicy.approved(unknown,"13–17",setOf(HayBookChildPolicy.fingerprint(unknown))))
    }
    @Test fun sessionTimerBoundaryAndInvalidInput(){
        assertEquals(301000L,HayBookChildPolicy.deadline(5,1000))
        assertEquals(1L,HayBookChildPolicy.secondsLeft(301000,300999))
        assertEquals(0L,HayBookChildPolicy.secondsLeft(301000,301000))
        assertNull(HayBookChildPolicy.deadline(45,0))
        assertNull(HayBookChildPolicy.deadline(5,Long.MAX_VALUE))
    }
}
