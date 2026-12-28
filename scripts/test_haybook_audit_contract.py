import pathlib, unittest
K=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/java/com/hayalos/launcher'
class HayBookAuditContract(unittest.TestCase):
    def test_records_missing_files_are_retained_when_adding_or_removing_another_record(self):
        library=(K/'HayBookLibrary.kt').read_text()
        self.assertTrue('recordsForAudit' in library)
        self.assertTrue('writeRecordChange(c,' in library)
        self.assertFalse('books(c).filterNot{it.id==b.id}' in library)
    def test_audit_is_explicit_local_and_non_destructive(self):
        page=(K/'HayBookPage.kt').read_text()
        self.assertTrue('Kitaplık denetimi' in page and 'HayBookLibraryAudit' in page)
        self.assertTrue('Yerel denetimi başlat' in page)
if __name__=='__main__':unittest.main()
