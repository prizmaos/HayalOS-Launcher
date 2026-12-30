package com.hayalos.launcher

import org.junit.Assert.assertEquals
import org.junit.Test

class HayalWebDavFieldScrollPolicyTest {
    @Test fun visibleFieldDoesNotScrollTowardFractionalTvPivot() {
        assertEquals(0f, HayalWebDavFieldScrollPolicy.distance(123.25f, 56f, 410.5f), 0f)
        assertEquals(0f, HayalWebDavFieldScrollPolicy.distance(-0.25f, 56f, 410.5f), 0f)
        assertEquals(0f, HayalWebDavFieldScrollPolicy.distance(354.75f, 56f, 410.5f), 0f)
    }

    @Test fun clippedFieldsStillScrollToNearestVisibleEdge() {
        assertEquals(-28f, HayalWebDavFieldScrollPolicy.distance(-28f, 56f, 410f), 0f)
        assertEquals(16f, HayalWebDavFieldScrollPolicy.distance(370f, 56f, 410f), 0f)
        assertEquals(0f, HayalWebDavFieldScrollPolicy.distance(-10f, 500f, 410f), 0f)
    }
}
