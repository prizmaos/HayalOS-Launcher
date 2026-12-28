package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test
class HayPlayerLayoutPreviewPolicyTest {
    private val original=HayPlayerLayoutPreviewPolicy.Layout("left",1f)
    private val changed=HayPlayerLayoutPreviewPolicy.Layout("bottom",1.2f)
    @Test fun normalizesWithoutChangingExistingPreferredLayout() {
        assertEquals(original,HayPlayerLayoutPreviewPolicy.normalize("unknown",Float.NaN))
        assertEquals(changed,HayPlayerLayoutPreviewPolicy.normalize("bottom",2f))
        assertNull(HayPlayerLayoutPreviewPolicy.begin(original,original,100))
    }
    @Test fun onlyOwnerCanConfirmBeforeDeadlineAndUnchangedBase() {
        val pending=HayPlayerLayoutPreviewPolicy.begin(original,changed,10)!!
        assertTrue(HayPlayerLayoutPreviewPolicy.mayConfirm(pending,original,100,true))
        assertFalse(HayPlayerLayoutPreviewPolicy.mayConfirm(pending,original,15010,true))
        assertFalse(HayPlayerLayoutPreviewPolicy.mayConfirm(pending,original,100,false))
        assertFalse(HayPlayerLayoutPreviewPolicy.mayConfirm(pending,changed,100,true))
    }
}
