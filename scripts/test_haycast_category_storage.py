import unittest
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class HayCastCategoryStorage(unittest.TestCase):
    def test_real_transfer_store_and_tv_filter(self):
        p=(ROOT/"HayCastFileTransferStore.kt").read_text()
        panel=(ROOT/"PhoneEditCenter.kt").read_text()
        self.assertIn("HayCastStorageCategory.of(entry.transfer.fileName)",p)
        self.assertIn("safeCategoryDirectory",p)
        self.assertIn("singleOrNull",p)
        self.assertIn("HayCastStorageCategory.of(file.name)",panel)
        self.assertIn("Dosya türüne göre",panel)
if __name__=="__main__":unittest.main()
