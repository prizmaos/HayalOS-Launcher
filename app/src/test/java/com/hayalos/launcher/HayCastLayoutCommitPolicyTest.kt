package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayCastLayoutCommitPolicyTest {
    private val p=HayCastLayoutProposalPolicy
    private val shelves=setOf("movies","series","widgets")
    private val before=HayCastLayoutProposalPolicy.Snapshot("midnight",p.visibleKeys.associateWith{true},
        p.sizeKeys.associateWith{100},listOf("movies","series","widgets"),"exact-raw-stamp")
    @Test fun exactSnapshotWritesOnlyReviewedThemeLayoutFields() {
        val target=before.copy(visible=before.visible+("movies" to false),size=before.size+("poster" to 120),
            order=listOf("widgets","movies","series"))
        val writes=HayCastLayoutCommitPolicy.plan(HayCastLayoutProposalPolicy.Review(before,target),before,mapOf("other.private" to "never touched"),shelves)
        assertEquals(mapOf("midnight.movies" to false,"midnight.size.poster" to 120,
            "midnight.shelfOrder" to "widgets,movies,series"),writes)
    }
    @Test fun staleRawStampOrForgedTargetCannotWrite() {
        val review=HayCastLayoutProposalPolicy.Review(before,before.copy(size=before.size+("poster" to 120)))
        assertNull(HayCastLayoutCommitPolicy.plan(review,before.copy(revisionStamp="new-raw-stamp"),emptyMap<String,Any>(),shelves))
        assertNull(HayCastLayoutCommitPolicy.plan(review.copy(after=review.after.copy(themeId="skin-sky-cloud")),before,emptyMap<String,Any>(),shelves))
        assertNull(HayCastLayoutCommitPolicy.plan(review.copy(after=review.after.copy(visible=before.visible+("catalog_permission" to false))),before,emptyMap<String,Any>(),shelves))
        assertNull(HayCastLayoutCommitPolicy.plan(review.copy(after=review.after.copy(size=before.size+("poster" to 81))),before,emptyMap<String,Any>(),shelves))
        assertNull(HayCastLayoutCommitPolicy.plan(review.copy(after=review.after.copy(order=listOf("movies","movies","widgets"))),before,emptyMap<String,Any>(),shelves))
    }
    @Test fun inheritedRadioBarCannotChangeSilently() {
        val radioOnly=before.copy(visible=before.visible+("radio" to false))
        val review=HayCastLayoutProposalPolicy.Review(before,radioOnly)
        assertNull(HayCastLayoutCommitPolicy.plan(review,before,emptyMap<String,Any>(),shelves))
        assertEquals(mapOf("midnight.radio" to false),
            HayCastLayoutCommitPolicy.plan(review,before,mapOf("midnight.radio_bar" to true),shelves))
        val both=radioOnly.copy(visible=radioOnly.visible+("radio_bar" to false))
        assertEquals(mapOf("midnight.radio" to false,"midnight.radio_bar" to false),
            HayCastLayoutCommitPolicy.plan(review.copy(after=both),before,emptyMap<String,Any>(),shelves))
    }
}
