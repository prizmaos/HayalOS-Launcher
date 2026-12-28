from pathlib import Path
import unittest
root=Path(__file__).resolve().parents[1]
source=root/'app/src/main/java/com/hayalos/launcher'
class HayBookTextSearchContract(unittest.TestCase):
    def test_reader_entry_and_actual_navigation(self):
        reader=(source/'HayBookPage.kt').read_text()
        for marker in ('"Metinde ara"', '"Kitap içinde ara"', 'HayBookTextSearch.find', 'jump(hit.page,hit.start)', 'speakEnd=hit.end', 'Dispatchers.Default', 'ensureActive()'):
            self.assertIn(marker,reader)
        self.assertIn('textPages.isNotEmpty()',reader)
    def test_search_has_no_external_io(self):
        implementation=(source/'HayBookTextSearch.kt').read_text()
        self.assertIn('indexOf',implementation)
        self.assertNotIn('http',implementation.lower())
        self.assertNotIn('SharedPreferences',implementation)
if __name__=='__main__':unittest.main()
