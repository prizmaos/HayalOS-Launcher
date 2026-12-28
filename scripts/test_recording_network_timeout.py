import pathlib,unittest
ROOT=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/java/com/hayalos/launcher'
class RecordingTimeout(unittest.TestCase):
 def test_per_operation_timeout_reaches_http_connections(self):
  record=(ROOT/'HayTvLocalTimeshift.kt').read_text();panel=(ROOT/'HayTvRecordingBudget.kt').read_text()
  for x in ['HayTvRecordingNetworkPrefs.read','HayTvRecordingNetworkPolicy.resolve','connection.connectTimeout = recordingTimeout.connectMs','connection.readTimeout = recordingTimeout.readMs','connection.connectTimeout=directTimeout.connectMs','connection.readTimeout=directTimeout.readMs']:
   self.assertTrue(x in record,x)
  self.assertTrue('Kayıt bağlantısı' in panel)
  self.assertTrue('HayTvRecordingNetworkPrefs.change' in panel)
if __name__=='__main__':unittest.main()
