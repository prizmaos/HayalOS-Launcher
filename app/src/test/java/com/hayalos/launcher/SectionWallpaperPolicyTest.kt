package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test
class SectionWallpaperPolicyTest {
 @Test fun validRoutesAndIndependentThemeKeys(){
  assertEquals("haycast",SectionWallpaperPolicy.section("phone_edit"))
  assertEquals("haytv",SectionWallpaperPolicy.section("iptv"))
  assertNull(SectionWallpaperPolicy.section("setup"))
  assertNotEquals(SectionWallpaperPolicy.key("midnight","home"),SectionWallpaperPolicy.key("midnight","apps"))
  assertNotEquals(SectionWallpaperPolicy.key("midnight","home"),SectionWallpaperPolicy.key("skin-aurora-tv","home"))
  assertNull(SectionWallpaperPolicy.key("../bad","home"))
 }
 @Test fun serializationAndDisabledScene(){
  val d=SectionWallpaperPolicy.Choice(true,GalleryArt.ORBIT,GalleryPalette.OCEAN,25)
  assertEquals(d,SectionWallpaperPolicy.decode(SectionWallpaperPolicy.encode(d)))
  assertEquals("hayal-art://gallery/ORBIT/OCEAN",d.uri())
  assertNull(d.copy(enabled=false).uri())
  assertNull(d.copy(art=GalleryArt.ALL).uri())
  assertNull(SectionWallpaperPolicy.decode("true|ORBIT|OCEAN|99"))
  assertNull(SectionWallpaperPolicy.decode("true|ALL|OCEAN|25"))
 }
}
