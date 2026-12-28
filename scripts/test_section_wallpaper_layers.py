import pathlib, unittest
ROOT=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/java/com/hayalos/launcher'
class SectionWallpapers(unittest.TestCase):
 def test_actual_layout_surfaces_and_settings(self):
  files={f:(ROOT/f).read_text() for f in ['TvHome.kt','HayBookPage.kt','HayTvPlayer.kt','Wallpaper.kt','SectionWallpaperPrefs.kt','SectionWallpaperDialog.kt'] if (ROOT/f).exists()}
  for f,x in [('TvHome.kt','SectionWallpaperLayer("home")'),('TvHome.kt','SectionWallpaperLayer(active)'),('HayBookPage.kt','if(showLibrary)SectionWallpaperLayer("haybook")'),('HayTvPlayer.kt','SectionWallpaperLayer("haytv")'),('Wallpaper.kt','Bölüm arka planları'),('SectionWallpaperPrefs.kt','AdvancedPrefs.get(context).profile==HayalProfile.MAIN'),('SectionWallpaperDialog.kt','SectionWallpaperPrefs.save')]:
   self.assertTrue(x in files.get(f,''),f'{f}: {x}')
if __name__=='__main__':unittest.main()
