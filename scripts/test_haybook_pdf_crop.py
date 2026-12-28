import pathlib,unittest
ROOT=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/java/com/hayalos/launcher'
class PdfCrop(unittest.TestCase):
 def test_crop_is_a_real_painter_viewport_not_file_edit(self):
  s=(ROOT/'HayBookPage.kt').read_text()
  for x in ['HayBookPdfCropPolicy.geometry','BitmapPainter','srcOffset','srcSize','PDF kenarları','HayBookPdfCropPolicy.key','loadedId==chosen']:
   self.assertTrue(x in s,x)
if __name__=='__main__':unittest.main()
