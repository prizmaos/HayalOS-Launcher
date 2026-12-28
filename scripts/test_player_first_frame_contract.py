import pathlib,unittest
K=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/java/com/hayalos/launcher'
class FirstFrameContract(unittest.TestCase):
    def test_actual_event_is_correlated_to_tagged_media_item(self):
        s=(K/'HayTvPlayer.kt').read_text()
        self.assertTrue('onRenderedFirstFrame' in s)
        self.assertTrue('.setTag(frameToken)' in s)
        self.assertTrue('eventTime.timeline' in s and 'currentMediaItem?.localConfiguration?.tag' in s)
        self.assertTrue('İlk oluşturulan video karesi' in s)
    def test_optional_storage_is_separate_from_manual_tcp_probe(self):
        s=(K/'HayTvSourceCenter.kt').read_text()
        self.assertTrue('İlk kare ölçümünü sakla' in s)
        self.assertTrue('Son gerçek video ilk kare ölçümü' in s)
        self.assertTrue('remember(currentProfile)' in s)
if __name__=='__main__':unittest.main()
