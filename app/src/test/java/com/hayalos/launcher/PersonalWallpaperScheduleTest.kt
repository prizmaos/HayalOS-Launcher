package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class PersonalWallpaperScheduleTest {
    @Test fun photoIdsAreOpaqueAndResolveOnlyCurrentApprovedGalleryEntries(){
        val uri="content://com.example.docs/document/family%2Fimage.png"
        val second="content://com.example.docs/document/image2"
        val id=PersonalWallpaperPolicy.id(uri)!!
        assertEquals(64,id.length)
        assertFalse(id.contains("family"))
        assertNotEquals(id,PersonalWallpaperPolicy.id(second))
        assertNull(PersonalWallpaperPolicy.id("file:///tmp/photo"))
        assertNull(PersonalWallpaperPolicy.id("https://example.invalid/image"))
        assertNull(PersonalWallpaperPolicy.id("content://x\n"))
        assertEquals(uri,PersonalWallpaperPolicy.find(id,listOf(uri,second,uri)))
        assertNull(PersonalWallpaperPolicy.find(id,listOf(second)))
        assertNull(PersonalWallpaperPolicy.find("invalid",listOf(uri)))
    }

    @Test fun generatedPhotoReferenceRetainsOnlyLocalFallbackAndRejectsInjectedUri(){
        val id=PersonalWallpaperPolicy.id("content://example/photo")!!
        val value=PersonalWallpaperPolicy.uri(id,GalleryArt.ORBIT,GalleryPalette.MONO)
        assertEquals("hayal-photo://gallery/$id/ORBIT/MONO",value)
        assertEquals(PersonalWallpaperPolicy.Choice(id,GalleryArt.ORBIT,GalleryPalette.MONO),PersonalWallpaperPolicy.parse(value))
        assertNull(PersonalWallpaperPolicy.parse("hayal-photo://gallery/content://example/photo/ORBIT/MONO"))
        assertNull(PersonalWallpaperPolicy.parse("hayal-photo://gallery/$id/ALL/MONO"))
        assertNull(PersonalWallpaperPolicy.parse(value+"/extra"))
        assertEquals("hayal-art://gallery/ORBIT/MONO",PersonalWallpaperPolicy.uri(null,GalleryArt.ORBIT,GalleryPalette.MONO))
    }

    @Test fun schedulesComposeSeasonWeekdayAndReverseHoursWithoutOverwritingBase(){
        val dayId=PersonalWallpaperPolicy.id("content://example/day")!!
        val nightId=PersonalWallpaperPolicy.id("content://example/night")!!
        val schedule=WallpaperArtSchedule(enabled=true,dayHour=18,nightHour=6,weekdays=2,months=1 shl 6,dayPhotoId=dayId,nightPhotoId=nightId)
        assertEquals(dayId,PersonalWallpaperPolicy.parse(schedule.scene(2,23,7)!!)!!.id)
        assertEquals(dayId,PersonalWallpaperPolicy.parse(schedule.scene(2,5,7)!!)!!.id)
        assertEquals(nightId,PersonalWallpaperPolicy.parse(schedule.scene(2,6,7)!!)!!.id)
        assertNull(schedule.scene(2,6,6))
        assertNull(schedule.scene(3,23,7))
        assertNull(schedule.scene(2,6,13))
        assertNull(schedule.copy(months=0).scene(2,6,7))
        assertFalse(schedule.copy(dayPhotoId="content://example/day").valid())
        assertEquals("hayal-art://gallery/HORIZON/OCEAN",WallpaperArtSchedule(enabled=true).scene(2,12))
    }

    @Test fun independentSectionRecordsAcceptLegacyArtOrOpaquePhotoOnly(){
        val legacy=SectionWallpaperPolicy.decode("true|ORBIT|OCEAN|25")!!
        assertNull(legacy.photoId)
        assertEquals("hayal-art://gallery/ORBIT/OCEAN",legacy.uri())
        val id=PersonalWallpaperPolicy.id("content://example/owner-photo")!!
        val chosen=legacy.copy(photoId=id)
        val encoded=SectionWallpaperPolicy.encode(chosen)
        assertFalse(encoded.contains("content://"))
        assertEquals(chosen,SectionWallpaperPolicy.decode(encoded))
        assertEquals(legacy,SectionWallpaperPolicy.decode(SectionWallpaperPolicy.encode(legacy)))
        assertEquals(id,PersonalWallpaperPolicy.parse(chosen.uri()!!)!!.id)
        assertNull(chosen.copy(enabled=false).uri())
        assertNull(SectionWallpaperPolicy.decode("true|ORBIT|OCEAN|25|content://example/x"))
        assertNotEquals(SectionWallpaperPolicy.key("midnight","home"),SectionWallpaperPolicy.key("midnight","settings"))
    }

    @Test fun slideshowShuffleIsBoundedStableAndPreservesMixSlotOrder(){
        val sequential=AmbientGalleryPolicy.photoOrder(5,GalleryPhotoOrder.SEQUENTIAL,42)
        assertEquals((0 until 5).toList(),sequential)
        val shuffled=AmbientGalleryPolicy.photoOrder(20,GalleryPhotoOrder.SHUFFLED,123)
        assertEquals(shuffled,AmbientGalleryPolicy.photoOrder(20,GalleryPhotoOrder.SHUFFLED,123))
        assertEquals((0 until 20).toList(),shuffled.sorted())
        assertEquals(30,AmbientGalleryPolicy.photoOrder(99,GalleryPhotoOrder.SHUFFLED,2).size)
        assertTrue(AmbientGalleryPolicy.photoOrder(0,GalleryPhotoOrder.SHUFFLED,0).isEmpty())
        assertNull(AmbientGalleryPolicy.photoIndex(GalleryMode.MIX,2,20))
        val index=AmbientGalleryPolicy.photoIndex(GalleryMode.MIX,3,20)!!
        assertEquals(shuffled[1],shuffled[index])
    }

    @Test fun transitionsRespectLowMemoryAndReduceMotion(){
        assertEquals(300,AmbientGalleryPolicy.fadeDuration(GalleryOptions(),false))
        assertEquals(180,AmbientGalleryPolicy.fadeDuration(GalleryOptions(transition=GalleryTransition.QUICK),false))
        assertEquals(0,AmbientGalleryPolicy.fadeDuration(GalleryOptions(transition=GalleryTransition.CUT),false))
        assertEquals(0,AmbientGalleryPolicy.fadeDuration(GalleryOptions(reduceMotion=true,transition=GalleryTransition.QUICK),false))
        assertEquals(0,AmbientGalleryPolicy.fadeDuration(GalleryOptions(),true))
    }
}
