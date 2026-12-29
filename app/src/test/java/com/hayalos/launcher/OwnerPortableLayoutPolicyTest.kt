package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class OwnerPortableLayoutPolicyTest {
    private val known=setOf("midnight","skin-nature","skin-aurora-tv")
    private val shelves=setOf("movies","series","channels","favorite_tv","favorite_radio","radio","widgets")
    private val order=shelves.toList()
    private val keys=setOf("clock","weather","media")
    private fun section(theme:String):HayCastLayoutProposalPolicy.Snapshot=
        HayCastLayoutProposalPolicy.Snapshot(theme,HayCastLayoutProposalPolicy.visibleKeys.associateWith{true},
            HayCastLayoutProposalPolicy.sizeKeys.associateWith{100},order,"privateRevision")
    private fun widget(theme:String)=OwnerPortableLayoutPolicy.WidgetSnapshot(theme,keys.toList(),setOf("clock"),
        keys.associateWith{240},keys.associateWith{150},keys.associateWith{1},"localStamp")
    @Test fun portableSectionsRoundTripAndNeverCarryRevisionOrArbitraryIds(){
        val source=section("midnight")
        val data=OwnerPortableLayoutPolicy.encodeSections(source,known,shelves)!!
        assertFalse(data.toString(Charsets.US_ASCII).contains("privateRevision"))
        assertEquals(source.copy(revisionStamp=""),OwnerPortableLayoutPolicy.decodeSections(data,known,shelves))
        assertNull(OwnerPortableLayoutPolicy.decodeSections((data.toString(Charsets.US_ASCII)+"\nVISIBLE.private_account=1").toByteArray(),known,shelves))
        assertNull(OwnerPortableLayoutPolicy.decodeSections(data.toString(Charsets.US_ASCII).replace("VISIBLE.poster=1","VISIBLE.poster=1\nVISIBLE.poster=0").toByteArray(),known,shelves))
    }
    @Test fun sectionSelectionPreservesOtherFieldsAndCrossThemeCompatibility(){
        val target=section("skin-aurora-tv")
        val source=section("midnight").copy(visible=section("midnight").visible+("poster" to false)+("movies" to false),
            size=section("midnight").size+("movies" to 110))
        val fields=OwnerPortableLayoutPolicy.sectionFields(source,target).map{it.key}
        assertTrue("visible:movies" in fields)
        assertFalse("visible:poster" in fields)
        val review=OwnerPortableLayoutPolicy.sectionReview(source,target,setOf("visible:movies"),known,shelves)!!
        assertFalse(review.after.visible.getValue("movies"))
        assertTrue(review.after.visible.getValue("poster"))
        assertEquals(100,review.after.size["movies"])
        assertEquals(target,review.before)
    }
    @Test fun selectedWidgetsPreserveOtherFieldsAndNoPrivateContentInPackage(){
        val target=widget("skin-nature")
        val source=widget("midnight").copy(visible=setOf("clock","media"),widths=widget("midnight").widths+("clock" to 300))
        val data=OwnerPortableLayoutPolicy.encodeWidgets(source,known,keys)!!
        assertFalse(data.toString(Charsets.US_ASCII).contains("localStamp"))
        assertEquals(source.copy(revisionStamp=""),OwnerPortableLayoutPolicy.decodeWidgets(data,known,keys))
        val review=OwnerPortableLayoutPolicy.widgetReview(source,target,setOf("width:clock"),known,keys)!!
        assertEquals(300,review.after.widths["clock"])
        assertEquals(240,review.after.widths["media"])
        assertEquals(setOf("clock"),review.after.visible)
        assertEquals(target.order,review.after.order)
        assertEquals("localStamp",review.after.revisionStamp)
        assertNull(OwnerPortableLayoutPolicy.widgetReview(source,target,setOf("title:clock"),known,keys))
    }
    @Test fun malformedOrTooLargeWidgetPacksAreRejected(){
        val data=OwnerPortableLayoutPolicy.encodeWidgets(widget("midnight"),known,keys)!!.toString(Charsets.US_ASCII)
        assertNull(OwnerPortableLayoutPolicy.decodeWidgets(data.replace("WIDTH.clock=240","WIDTH.clock=999").toByteArray(),known,keys))
        assertNull(OwnerPortableLayoutPolicy.decodeWidgets(data.replace("WIDTH.clock=240","TITLE.clock=personal").toByteArray(),known,keys))
        assertNull(OwnerPortableLayoutPolicy.decodeWidgets(data.replace("THEME=midnight","THEME=../other").toByteArray(),known,keys))
        assertNull(OwnerPortableLayoutPolicy.decodeWidgets(ByteArray(OwnerPortableLayoutPolicy.MAX_BYTES+1){65},known,keys))
    }
}
