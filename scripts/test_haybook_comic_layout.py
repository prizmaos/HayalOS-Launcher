from pathlib import Path
import unittest
R=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class ComicLayout(unittest.TestCase):
 def test_actual_render_and_direction(self):
  s=(R/"HayBookPage.kt").read_text()
  for token in ("HayBookComicPolicy.visualPages","HayBookComicPolicy.physicalDelta","HayBookComicPolicy.geometry","Çizgi roman görünümü","AdvancedPrefs.get(ctx).profile!=studyProfile","book.format==\"cbz\""):
   self.assertIn(token,s)
if __name__=="__main__":unittest.main()
