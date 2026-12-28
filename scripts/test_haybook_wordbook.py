from pathlib import Path
import unittest
ROOT = Path(__file__).resolve().parents[1] / 'app/src/main/java/com/hayalos/launcher'

class WordbookContract(unittest.TestCase):
    def test_reader_and_library_real_entry_points(self):
        source = (ROOT/'HayBookPage.kt').read_text()
        for needle in ('fun openWordbook()', 'HayBookWordbookStore.allowed(ctx)', 'HayBookWordbookPolicy.candidates',
                       'textPages.getOrNull(speakPage)', 'BookKey("Kelime defteri"', 'wordbook_candidates',
                       '"Kelime defteri" ->', 'HayBookWordbookContent('):
            self.assertTrue(needle in source, needle)

    def test_private_bounded_owner_store_and_review(self):
        path=ROOT/'HayBookWordbookStore.kt'
        self.assertTrue(path.exists(),str(path))
        store=path.read_text()
        policy=(ROOT/'HayBookWordbookPolicy.kt').read_text()
        for needle in ('haybook_wordbook_local_v1','HayalSections.enabled(c, "book")','AdvancedPrefs.get(c).profile == HayalProfile.MAIN',
                       'read(c) ?: return false','expected in cards','.commit()','HayBookWordbookPolicy.review'):
            self.assertTrue(needle in store,needle)
        self.assertIn('MAX_CARDS',policy)
        self.assertIn('MAX_MEANING',policy)
        self.assertIn('card.dueAt > now',policy)
        self.assertIn('enum class Grade',policy)
        for sensitive in ('bookId','sourceUrl','streamUrl'):
            self.assertNotIn(sensitive,store)

    def test_explicit_selection_save_reveal_grade_and_delete(self):
        path=ROOT/'HayBookWordbookContent.kt'
        self.assertTrue(path.exists(),str(path))
        ui=path.read_text()
        for needle in ('HayalGatedTextField','Kartı kaydet','Anlamı göster','if (revealed','HayBookWordbookStore.grade',
                       'Silme onayı','HayBookWordbookStore.remove','HayBookWordbookStore.allowed(context)',
                       'Kendi açıklaman','Sözlük hizmeti bağlı değil'):
            self.assertTrue(needle in ui,needle)
if __name__ == "__main__": unittest.main()
