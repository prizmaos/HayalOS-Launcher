package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class AllThemeDetailLayoutPolicyTest {
    private val ids=listOf("midnight","skin-nature","skin-islamic","skin-space","skin-aurora-glass","skin-obsidian-cinema",
        "skin-solar-luxe","skin-nova-command","skin-mosaic-pro","skin-ivory-lounge","skin-aurora-tv","skin-gold-vista",
        "skin-web-aurora-experience","skin-web-signature-studio","skin-eclipse-orbit","skin-terra-atelier",
        "skin-gold-aurora","skin-sky-cloud","skin-neon-circuit","skin-grand-theater")
    @Test fun allTwentyThemesHaveDistinctActualLayoutDefaults(){
        val layouts=ids.map{MediaDetailPresentation.layout(it,1000f,540f)}
        assertEquals(20,layouts.distinct().size)
        assertTrue(layouts.all{it.wide&&!it.heroStacked&&it.posterFraction in .21f..0.44f})
    }
    @Test fun allThemesKeepNarrowAndShortSafe(){
        ids.forEach{id->
            val phone=MediaDetailPresentation.layout(id,360f,740f)
            assertTrue(phone.heroStacked&&!phone.posterOnRight&&phone.stackedGuide)
            assertTrue(MediaDetailPresentation.layout(id,1000f,260f).stackedGuide)
        }
    }
    @Test fun explicitUserChoiceStillOverridesAllThemeDefaults(){
        ids.forEach{id->
            val layout=MediaDetailPresentation.layout(id,1000f,540f,MediaDetailAppearancePolicy.Template.POSTER_RIGHT,
                MediaDetailAppearancePolicy.Density.COMPACT)
            assertTrue(layout.posterOnRight)
            assertEquals(14,layout.horizontalPadding)
        }
    }
}
