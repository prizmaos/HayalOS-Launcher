package com.hayalos.launcher

import org.junit.Assert.assertEquals
import org.junit.Test

class HayTvNightVolumePolicyTest {
    @Test fun capNeverRaisesRequestedVolumeAndOffRestoresIt() {
        assertEquals(.25f, HayTvNightVolumePolicy.requestedLevel(.8f, true, 25), .0001f)
        assertEquals(.10f, HayTvNightVolumePolicy.requestedLevel(.10f, true, 25), .0001f)
        assertEquals(.8f, HayTvNightVolumePolicy.requestedLevel(.8f, false, 25), .0001f)
    }
    @Test fun duckingAndMuteAreAppliedAfterCap() {
        assertEquals(.05f, HayTvNightVolumePolicy.output(.9f, .2f, false, true, 25), .0001f)
        assertEquals(0f, HayTvNightVolumePolicy.output(.9f, 1f, true, true, 25), .0001f)
        assertEquals(.18f, HayTvNightVolumePolicy.output(.9f, .2f, false, false, 25), .0001f)
    }
    @Test fun corruptOrOutOfRangeValuesCannotProduceUnboundedOutput() {
        assertEquals(.1f, HayTvNightVolumePolicy.output(4f, 3f, false, true, -20), .0001f)
        assertEquals(.5f, HayTvNightVolumePolicy.output(4f, 3f, false, true, 120), .0001f)
        assertEquals(0f, HayTvNightVolumePolicy.output(Float.NaN, 1f, false, true, 25), .0001f)
        assertEquals(0f, HayTvNightVolumePolicy.output(.9f, Float.NaN, false, true, 25), .0001f)
    }
}
