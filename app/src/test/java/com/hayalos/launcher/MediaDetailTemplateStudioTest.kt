package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class MediaDetailTemplateStudioTest {
    @Test fun legacySettingsKeepDefaultGeometryAndExistingActions(){
        val old=MediaDetailAppearancePolicy.decode("false|true|false|true|110")!!
        assertFalse(old.showFavorite)
        assertTrue(old.showWatchlist)
        assertFalse(old.showNavigation)
        assertTrue(old.showSimilar)
        assertEquals(110,old.textScale)
        assertEquals(MediaDetailAppearancePolicy.Template.THEME,old.template)
        assertEquals(MediaDetailAppearancePolicy.Density.THEME,old.density)
        assertEquals(old,MediaDetailAppearancePolicy.decode(MediaDetailAppearancePolicy.encode(old)))
    }

    @Test fun everyTemplateAndDensityRoundTripsAndUnknownValuesFailClosed(){
        for(template in MediaDetailAppearancePolicy.Template.values()){
            for(density in MediaDetailAppearancePolicy.Density.values()){
                val setting=MediaDetailAppearancePolicy.Settings(showFavorite=false,textScale=120,template=template,density=density)
                assertEquals(setting,MediaDetailAppearancePolicy.decode(MediaDetailAppearancePolicy.encode(setting)))
            }
        }
        assertNull(MediaDetailAppearancePolicy.decode("true|true|true|true|100|UNKNOWN|THEME"))
        assertNull(MediaDetailAppearancePolicy.decode("true|true|true|true|100|THEME|UNKNOWN"))
        assertNull(MediaDetailAppearancePolicy.decode("true|true|true|true|100|THEME"))
        assertNull(MediaDetailAppearancePolicy.decode("true|true|true|true|100|THEME|COMPACT|extra"))
        assertNull(MediaDetailAppearancePolicy.key("GUEST","midnight"))
    }

    @Test fun namedLayoutsOverrideGeometryNotThemeRadiusOrPlayback(){
        val id="skin-ivory-lounge"
        val base=MediaDetailPresentation.layout(id,1080f,600f)
        val left=MediaDetailPresentation.layout(id,1080f,600f,MediaDetailAppearancePolicy.Template.POSTER_LEFT)
        val right=MediaDetailPresentation.layout(id,1080f,600f,MediaDetailAppearancePolicy.Template.POSTER_RIGHT)
        val cinema=MediaDetailPresentation.layout(id,1080f,600f,MediaDetailAppearancePolicy.Template.CINEMA)
        val stacked=MediaDetailPresentation.layout(id,1080f,600f,MediaDetailAppearancePolicy.Template.STACKED)
        assertFalse(left.posterOnRight || left.guideFirst || left.heroStacked)
        assertTrue(right.posterOnRight && right.guideFirst && !right.heroStacked)
        assertTrue(cinema.landscapeArtwork && cinema.posterFraction>left.posterFraction)
        assertTrue(stacked.heroStacked && stacked.stackedGuide && !stacked.posterOnRight)
        assertTrue(listOf(left,right,cinema,stacked).all { it.radius==base.radius })
    }

    @Test fun everyCustomLayoutRetainsResponsiveGuardAndSeparateDensity(){
        val ids=listOf("skin-ivory-lounge","skin-nova-command","skin-mosaic-pro","midnight")
        for(id in ids) for(template in MediaDetailAppearancePolicy.Template.values()){
            val narrow=MediaDetailPresentation.layout(id,360f,640f,template)
            val short=MediaDetailPresentation.layout(id,780f,280f,template)
            assertTrue(narrow.heroStacked && narrow.stackedGuide && !narrow.posterOnRight)
            assertTrue(short.stackedGuide)
            val base=MediaDetailPresentation.layout(id,1080f,600f,template)
            val tight=MediaDetailPresentation.layout(id,1080f,600f,template,MediaDetailAppearancePolicy.Density.COMPACT)
            val airy=MediaDetailPresentation.layout(id,1080f,600f,template,MediaDetailAppearancePolicy.Density.SPACIOUS)
            assertTrue(tight.spacing<airy.spacing && tight.horizontalPadding<airy.horizontalPadding)
            assertEquals(base,tight.copy(spacing=base.spacing,horizontalPadding=base.horizontalPadding))
            assertEquals(base,airy.copy(spacing=base.spacing,horizontalPadding=base.horizontalPadding))
        }
    }

    @Test fun artworkFallbackTriesOnlyKnownDistinctModelsAndIgnoresStaleErrors(){
        val models=MediaDetailArtworkPolicy.models("poster","backdrop")
        assertEquals(listOf("poster","backdrop"),models)
        assertEquals(listOf("poster"),MediaDetailArtworkPolicy.models("poster","poster"))
        assertEquals(listOf("backdrop"),MediaDetailArtworkPolicy.models(" ","backdrop"))
        assertTrue(MediaDetailArtworkPolicy.models(""," ").isEmpty())
        assertEquals(0,MediaDetailArtworkPolicy.afterFailure(models,0,"stale"))
        assertEquals(1,MediaDetailArtworkPolicy.afterFailure(models,0,"poster"))
        assertEquals(1,MediaDetailArtworkPolicy.afterFailure(models,1,"poster"))
        assertEquals(2,MediaDetailArtworkPolicy.afterFailure(models,1,"backdrop"))
        assertEquals(2,MediaDetailArtworkPolicy.afterFailure(models,2,"backdrop"))
    }
}
