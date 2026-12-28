import pathlib
import re
import sqlite3
import unittest
ROOT = pathlib.Path(__file__).resolve().parents[1] / 'app/src/main/java/com/hayalos/launcher'
class CatalogDeltaContract(unittest.TestCase):
    def test_delta_has_migration_and_atomic_catalog_update(self):
        index = (ROOT/'HayTvHomeIndex.kt').read_text()
        self.assertTrue('catalog_delta' in index and 'oldVersion < 4' in index, 'persistent delta migration missing')
        self.assertTrue('saveCatalogDelta(db, source.id' in index, 'no delta recorded in replace transaction')
        self.assertTrue('Katalogda geçerli içerik bulunamadı.' in index, 'invalid refresh can delete healthy catalog')
    def test_report_explains_real_diff(self):
        self.assertTrue('Katalog değişiklikleri' in (ROOT/'HayTvSourceCenter.kt').read_text())
    def test_actual_sql_counts_identity_and_metadata_and_rolls_back(self):
        source = (ROOT/'HayTvHomeIndex.kt').read_text()
        with sqlite3.connect(':memory:') as db:
            schema = re.search(r'db.execSQL\("""\s*(CREATE TABLE catalog \(.*?\))\s*"""',source,re.S).group(1)
            db.execute(schema)
            cols = ['source_id','item_id','source_name','title','group_name','logo','kind','description','genre','release_year','rating','imdb_id','cast_names','updated','position']
            def add(key,title,source_id='s'):
                db.execute('INSERT INTO catalog('+','.join(cols)+') VALUES('+','.join('?'*len(cols))+')',
                    (source_id,key,source_id,title,'','','live','','','','','', '',1,0))
            add('keep','Keep'); add('rename','Old'); add('removed','Gone'); add('removed','Other','unrelated')
            db.commit()
            db.execute('BEGIN')
            snapshot = re.search(r'(CREATE TEMP TABLE haytv_previous_catalog AS.*?WHERE source_id=\?)""".trimIndent',source,re.S).group(1)
            db.execute(snapshot,('s',))
            db.execute('CREATE UNIQUE INDEX temp.haytv_previous_catalog_id ON haytv_previous_catalog(item_id)')
            db.execute('DELETE FROM catalog WHERE source_id=?',('s',))
            add('keep','Keep'); add('rename','New'); add('added','Added')
            queries = re.findall(r'(SELECT COUNT\(\*\) FROM (?:catalog c|temp.haytv_previous_catalog o).*?)"""\.trimIndent',source,re.S)
            self.assertEqual(len(queries),3)
            self.assertEqual([db.execute(q,('s',)).fetchone()[0] for q in queries],[1,1,1])
            db.execute('DROP TABLE temp.haytv_previous_catalog')
            db.rollback()
            self.assertEqual(db.execute("SELECT title FROM catalog WHERE source_id='s' AND item_id='rename'").fetchone(),('Old',))
            self.assertEqual(db.execute("SELECT title FROM catalog WHERE source_id='unrelated'").fetchone(),('Other',))

if __name__ == '__main__':
    unittest.main()
