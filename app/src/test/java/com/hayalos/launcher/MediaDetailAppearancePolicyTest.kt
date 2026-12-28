package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test
class MediaDetailAppearancePolicyTest{
 @Test fun defaultKeepsAllOptionalActionsAndStrictDecode(){
   val default=MediaDetailAppearancePolicy.Settings()
   assertTrue(default.showFavorite&&default.showWatchlist&&default.showNavigation&&default.showSimilar)
   assertEquals(100,default.textScale)
   val changed=default.copy(showFavorite=false,textScale=120)
   assertEquals(changed,MediaDetailAppearancePolicy.decode(MediaDetailAppearancePolicy.encode(changed)))
   assertNull(MediaDetailAppearancePolicy.decode("true|true|true|true|999"))
 }
 @Test fun profileThemeAndWindowCompatibility(){
   assertNotEquals(MediaDetailAppearancePolicy.key("MAIN","midnight"),MediaDetailAppearancePolicy.key("CHILD","midnight"))
   assertNotEquals(MediaDetailAppearancePolicy.key("MAIN","midnight"),MediaDetailAppearancePolicy.key("MAIN","skin-aurora-tv"))
   assertNull(MediaDetailAppearancePolicy.key("GUEST","midnight"))
   assertTrue(MediaDetailAppearancePolicy.canCompact(110))
   assertFalse(MediaDetailAppearancePolicy.canCompact(120))
 }
}
