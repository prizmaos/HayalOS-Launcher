from pathlib import Path
import unittest
P=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class CategoryAlias(unittest.TestCase):
    def test_real_category_counts_filter_and_owner_editor(self):
        s=(P/"HayTvPlayer.kt").read_text()
        self.assertIn("HayTvCategoryAliasStore.read",s)
        part=s.split("val categoryItems = remember",1)[1].split("val modeCounts",1)[0]
        self.assertIn("categoryAliases",part)
        self.assertIn("HayTvCategoryAliasPolicy.keys",part)
        self.assertIn("HayTvCategoryAliasPolicy.matches",part)
        self.assertIn("HayTvCategoryAliasPanel",s)
        self.assertIn("sourceOwner&&selectedSeries==null",s)
    def test_scoped_local_mapping_only(self):
        s=(P/"HayTvCategoryAliases.kt").read_text()
        self.assertIn("MessageDigest",s);self.assertNotIn("streamUrl",s)
        self.assertIn("HayalProfile.MAIN",s)
        self.assertIn("canManageHayTvSources",s)
        self.assertIn("MAX_ALIASES",s)
        self.assertIn("commit()",s)
        self.assertIn("selectedSeries",s)
if __name__=="__main__":unittest.main()
