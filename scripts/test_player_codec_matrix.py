import pathlib,unittest
ROOT=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/java/com/hayalos/launcher'
class CodecMatrix(unittest.TestCase):
 def test_actual_android_capabilities_in_player_diagnostics(self):
  player=(ROOT/'HayTvPlayer.kt').read_text()
  panel=(ROOT/'HayTvDeviceCodecPanel.kt').read_text() if (ROOT/'HayTvDeviceCodecPanel.kt').exists() else ''
  self.assertTrue('HayTvDeviceCodecPanel(context)' in player)
  for x in ['MediaCodecList.REGULAR_CODECS','getCapabilitiesForType','areSizeAndRateSupported','isHardwareAccelerated','maxInputChannelCount','readDisplayCapabilities','Dispatchers.IO','Cihaz kodeklerini incele']:
   self.assertTrue(x in panel,x)
  self.assertFalse('MediaCodec.create' in panel)
if __name__=='__main__':unittest.main()
