from pathlib import Path
from unittest import TestCase
root=Path(__file__).resolve().parents[1]
class CoverageContract(TestCase):
    def test_both_guides_use_real_owner_scoped_snapshot(self):
        player=(root/'app/src/main/java/com/hayalos/launcher/HayTvPlayer.kt').read_text()
        self.assertEqual(player.count('HayTvEpgCoveragePanel('),2)
        self.assertEqual(player.count('HayTvEpgCoveragePanel(guideSource?.id.orEmpty(),allEntries,programs,lockedChannelKeys,epgLoading,epgError.isNotBlank())'),2)
        policy=(root/'app/src/main/java/com/hayalos/launcher/HayTvEpgCoveragePolicy.kt').read_text()
        self.assertIn('it.sourceId==sourceId',policy)
        self.assertIn('it.endMillis>it.startMillis',policy)
        self.assertIn('lockedKeys',policy)
