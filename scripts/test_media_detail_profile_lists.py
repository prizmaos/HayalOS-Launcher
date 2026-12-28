import unittest
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class MediaDetailProfileLists(unittest.TestCase):
    def test_real_detail_controls_use_profile_keys(self):
        p=(ROOT/"HayalMediaDetailDialog.kt").read_text()
        self.assertIn("MediaDetailListPolicy.key",p)
        self.assertIn("remember(activeMedia.id, mediaFavoriteProfile)",p)
        self.assertIn("AdvancedPrefs.get(ctx).profile!=mediaFavoriteProfile",p)
        self.assertNotIn('prefs.getBoolean("fav.$listKey"',p)
        self.assertNotIn('prefs.edit().putBoolean("watch.$listKey"',p)
if __name__=="__main__":unittest.main()
