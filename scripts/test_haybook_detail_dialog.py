from pathlib import Path
import unittest
SOURCE=(Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher/HayBookPage.kt").read_text()
class BookDetailDialog(unittest.TestCase):
    def test_local_and_reference_shelves_open_independent_detail(self):
        self.assertIn('fun showBookInfo(id:String)',SOURCE)
        self.assertIn('{showBookInfo(b.id)}',SOURCE)
        self.assertIn('{showBookInfo(found.id)}',SOURCE)
        self.assertIn('contentId="detail_info"',SOURCE)
    def test_dialog_resolves_selected_record_without_opening_reader(self):
        block=SOURCE.split('"Kitap ayrıntısı" -> {',1)[1].split('"Kelime defteri" ->',1)[0]
        self.assertIn('books.firstOrNull{it.id==bookInfoId}',block)
        for item in ('HayBookLibrary.position(ctx,entry.id)','HayBookLibrary.tags(ctx,entry.id)','HayBookLibrary.marks(ctx,entry.id)','HayBookLibrary.notes(ctx,entry.id)','loadedId==entry.id','HayBookLibrary.books(ctx).any','File(entry.file).isFile','selectBook(entry.id)'):
            self.assertIn(item,block)
        self.assertIn('Toplam sayfa henüz doğrulanmadı',block)
        self.assertNotIn('book!!.id',block)
    def test_tag_edit_does_not_open_or_count_book(self):
        block=SOURCE.split('"Kitap bilgileri"->{',1)[1].split('"Kitap içinde ara"',1)[0]
        self.assertIn('books.firstOrNull{it.id==bookInfoId}',block)
        self.assertIn('change(HayBookLibrary.tags(ctx,entry.id))',block)
        self.assertIn('HayBookLibrary.books(ctx).any',block)
        self.assertNotIn('selectBook(',block)
        self.assertNotIn('noteOpened(',block)

if __name__=='__main__':unittest.main()
