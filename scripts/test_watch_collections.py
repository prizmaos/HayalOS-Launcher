from pathlib import Path
import unittest
ROOT=Path("app/src/main/java/com/hayalos/launcher")
class WatchCollections(unittest.TestCase):
    def test_player_accessible_library_modal_and_back(self):
        t=(ROOT/"HayTvPlayer.kt").read_text()
        self.assertIn("İzleme koleksiyonlarım",t)
        self.assertIn("HayTvWatchCollectionDialog(",t)
        self.assertIn("watchCollectionsOpen -> watchCollectionsOpen = false",t)
        self.assertIn("watchCollectionsOpen ||",t)
    def test_owner_catalog_revalidation_and_corrupt_data(self):
        p=ROOT/"HayTvWatchCollections.kt"
        self.assertTrue(p.exists())
        s=p.read_text()
        self.assertIn("canManageHayTvSources(context)",s)
        self.assertIn("IptvVault.load(context)",s)
        self.assertIn("HayTvSourceConsent.builtInAllowed",s)
        self.assertIn("locked_channels",s)
        self.assertIn("val current = read(context) ?: return false",s)
        self.assertIn("if (expected !in current)",s)
        self.assertIn("replace(context, expected", (ROOT/"HayTvWatchCollectionDialog.kt").read_text())
    def test_rename_and_reorder_from_existing_collection(self):
        policy=(ROOT/"HayTvWatchCollectionPolicy.kt").read_text()
        d=(ROOT/"HayTvWatchCollectionDialog.kt").read_text()
        self.assertIn("fun rename(",policy)
        self.assertIn("fun move(",policy)
        self.assertIn("p.rename(",d)
        self.assertIn("p.move(",d)
        self.assertIn("Adı değiştir",d)
        self.assertIn("Sırala",d)
        self.assertIn("replace(collection,",d)
if __name__=="__main__": unittest.main()
