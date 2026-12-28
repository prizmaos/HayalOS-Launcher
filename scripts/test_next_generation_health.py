"""Source contract / inventory checks, complements the Kotlin and Android behavior tests."""
import json
import pathlib
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]
K = ROOT / "app/src/main/java/com/hayalos/launcher"

class NextGenerationHealthContract(unittest.TestCase):
    def test_inventory_preserves_all_source_references(self):
        manifest = json.loads((ROOT / "docs/roadmap/next-generation.json").read_text())
        items = [i for p in manifest["phase_files"].values() for i in json.loads((ROOT / "docs/roadmap" / p["file"]).read_text())]
        self.assertEqual(len(items), 453)
        self.assertEqual(len({i["id"] for i in items}), 453)
        self.assertEqual(sum(i["origin"] == "roadmap" for i in items), 316)
        self.assertEqual(sum(i["origin"] == "rival" for i in items), 137)

    def test_crosswalk_retains_all_rival_references_without_complete_claim(self):
        files = sorted((ROOT / "docs/roadmap").glob("next-generation-?.json"))
        items = {i["id"]: i for f in files for i in json.loads(f.read_text())}
        cross = json.loads((ROOT / "docs/roadmap/REFERENCE_CROSSWALK.json").read_text())["records"]
        self.assertEqual({r["rival_id"] for r in cross}, {k for k,v in items.items() if v["origin"] == "rival"})
        for row in cross:
            self.assertTrue(all(items[k]["origin"] == "roadmap" for k in row["related_plan_ids"]))
            if row["relation"] == "explicit_plan_overlap":
                self.assertEqual(items[row["rival_id"]]["status"], "linked_duplicate")
        self.assertEqual(sum(r["relation"] == "explicit_plan_overlap" for r in cross), 5)

    def test_source_dialog_persists_only_manual_checks_and_can_clear(self):
        dialog = (K / "HayTvSourceCenter.kt").read_text()
        self.assertIn("HayTvSourceProbeHistoryStore", dialog)
        self.assertIn("Bağlantı geçmişi", dialog)
        self.assertIn("Geçmişi temizle", dialog)
        self.assertIn("historyStore.record(", dialog)
        self.assertIn("historyStore.clear(", dialog)
        self.assertIn("HayalProfile.MAIN", dialog)
        self.assertEqual(dialog.count("probeHayTvSource(source.address)"), 1)

if __name__ == "__main__":
    unittest.main()
