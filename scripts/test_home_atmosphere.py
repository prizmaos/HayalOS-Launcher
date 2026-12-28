import pathlib,unittest
ROOT=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/java/com/hayalos/launcher'
class Atmosphere(unittest.TestCase):
 def test_rendering_and_settings_on_real_surfaces(self):
  files={f:(ROOT/f).read_text() for f in ['TvHome.kt','HayBookPage.kt','HayTvPlayer.kt','Wallpaper.kt','SceneAtmosphere.kt','SceneAtmosphereDialog.kt'] if (ROOT/f).exists()}
  for f,x in [('TvHome.kt','SceneAtmosphereLayer("home")'),('TvHome.kt','SceneAtmosphereLayer(active)'),('HayBookPage.kt','if(showLibrary)SceneAtmosphereLayer("haybook")'),('HayTvPlayer.kt','SceneAtmosphereLayer("haytv")'),('Wallpaper.kt','Canlı atmosfer'),('SceneAtmosphere.kt','LocalDecorativeMotionEnabled.current'),('SceneAtmosphere.kt','repeatOnLifecycle'),('SceneAtmosphere.kt','SceneAtmospherePolicy.nightAlpha'),('SceneAtmosphereDialog.kt','SceneAtmospherePrefs.save')]:
   self.assertTrue(x in files.get(f,''),f'{f}: {x}')
if __name__=='__main__':unittest.main()
