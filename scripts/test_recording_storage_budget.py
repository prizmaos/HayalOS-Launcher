import pathlib,unittest
ROOT=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/java/com/hayalos/launcher'
class RecordingBudget(unittest.TestCase):
 def test_actual_recorder_and_worker_preflight_and_writes(self):
  recording=(ROOT/'HayTvLocalTimeshift.kt').read_text();worker=(ROOT/'HayTvScheduledRecording.kt').read_text();player=(ROOT/'HayTvPlayer.kt').read_text()
  self.assertTrue('HayTvRecordingBudget.requireStart' in worker)
  self.assertTrue('HayTvRecordingBudgetPanel(context)' in player)
  self.assertTrue('HayTvRecordingBudget.canStart(context)' in player)
  self.assertGreaterEqual(recording.count('HayTvRecordingBudget.requireStart'),2)
  self.assertGreaterEqual(recording.count('HayTvRecordingBudget.withWriteSpace'),2)
  self.assertGreaterEqual(recording.count('Bu kayıt zaten tamamlandı'),2)
  self.assertTrue('recordingBudget.capBytes' in recording)
if __name__=='__main__':unittest.main()
