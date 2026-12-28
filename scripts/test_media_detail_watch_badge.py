import unittest
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class MediaDetailWatchBadge(unittest.TestCase):
    def test_actual_details_use_exact_watch_and_profile_lists(self):
        s=(ROOT/"HayalMediaDetailDialog.kt").read_text()
        self.assertIn("val watchedItem = remember",s)
        self.assertIn("MediaDetailWatchPolicy.badge",s)
        self.assertIn('if(favorite)DetailTag("Favori")',s)
        self.assertIn('if(watchlist)DetailTag("İzleme listemde")',s)
if __name__=="__main__":unittest.main()
