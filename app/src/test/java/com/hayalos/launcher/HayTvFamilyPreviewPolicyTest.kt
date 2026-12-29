package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvFamilyPreviewPolicyTest {
    private val source=IptvSource("s","Kaynak","m3u","https://example.invalid/list")
    private val movie=IptvEntry("one","Aile filmi","https://example.invalid/movie",kind="movie",sourceId="s")
    private val key=requireNotNull(HayTvFamilyAgePolicy.reviewKey(source,movie))
    private val reviewed=HayTvFamilyAgePolicy.State(maxAge=12,reviews=mapOf(key to 7))
    @Test fun previewNeedsExactReviewedItemAndSource(){
        assertTrue(HayTvFamilyPreviewPolicy.allowed(reviewed,source,movie,"movie",emptySet()))
        assertFalse(HayTvFamilyPreviewPolicy.allowed(reviewed,source,movie.copy(streamUrl="https://example.invalid/other"),"movie",emptySet()))
        assertFalse(HayTvFamilyPreviewPolicy.allowed(reviewed,source,movie,"series",emptySet()))
        assertFalse(HayTvFamilyPreviewPolicy.allowed(reviewed,source.copy(id="other"),movie,"movie",emptySet()))
        assertFalse(HayTvFamilyPreviewPolicy.allowed(reviewed,source,movie,"movie",setOf("s|one")))
    }
    @Test fun unknownRequiresExplicitPermissionEvenWhenSourceMatches(){
        val initial=HayTvFamilyAgePolicy.State()
        assertFalse(HayTvFamilyPreviewPolicy.allowed(initial,source,movie,"movie",emptySet()))
        assertTrue(HayTvFamilyPreviewPolicy.allowed(initial.copy(allowUnknown=true),source,movie,"movie",emptySet()))
        assertFalse(HayTvFamilyPreviewPolicy.allowed(reviewed.copy(maxAge=6,allowUnknown=true),source,movie,"movie",emptySet()))
        assertFalse(HayTvFamilyPreviewPolicy.allowed(initial.copy(allowUnknown=true),source,movie,"media",emptySet()))
    }
    @Test fun automaticUnboundPreviewIsNeverAvailableToChild(){
        assertFalse(HayTvFamilyPreviewPolicy.automaticAllowed("CHILD"))
        assertTrue(HayTvFamilyPreviewPolicy.automaticAllowed("MAIN"))
        assertTrue(HayTvFamilyPreviewPolicy.automaticAllowed("GUEST"))
    }
}
