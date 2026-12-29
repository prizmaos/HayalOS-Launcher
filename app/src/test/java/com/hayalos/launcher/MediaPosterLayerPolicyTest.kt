package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test

class MediaPosterLayerPolicyTest {
    @Test fun exactEnumPairsRoundTripAndInvalidDataCannotAddLayers(){
        val state=MediaPosterLayerPolicy.State(MediaPosterLayerPolicy.Perspective.LEFT,MediaPosterLayerPolicy.Light.FRONT)
        assertEquals(state,MediaPosterLayerPolicy.decode(MediaPosterLayerPolicy.encode(state)))
        assertEquals(MediaPosterLayerPolicy.State(),MediaPosterLayerPolicy.decode("LEFT|FRONT|unknown"))
        assertEquals(MediaPosterLayerPolicy.State(),MediaPosterLayerPolicy.decode("bad|FRONT"))
        assertEquals(MediaPosterLayerPolicy.State(),MediaPosterLayerPolicy.decode(null))
    }
    @Test fun disabledDecorationUsesReferenceLayerAndAnglesAreBounded(){
        val state=MediaPosterLayerPolicy.State(MediaPosterLayerPolicy.Perspective.RIGHT,MediaPosterLayerPolicy.Light.BEHIND)
        assertEquals(MediaPosterLayerPolicy.State(),MediaPosterLayerPolicy.resolved(state,false))
        assertEquals(state,MediaPosterLayerPolicy.resolved(state,true))
        assertTrue(MediaPosterLayerPolicy.Perspective.values().all{ kotlin.math.abs(it.x)<=6f && kotlin.math.abs(it.y)<=6f })
    }
}
