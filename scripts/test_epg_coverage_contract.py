from pathlib import Path
from unittest import TestCase
root=Path(__file__).resolve().parents[1]
class CoverageContract(TestCase):
    def test_both_guides_use_real_owner_scoped_snapshot(self):
        player=(root/'app/src/main/java/com/hayalos/launcher/HayTvPlayer.kt').read_text()
        self.assertEqual(player.count('HayTvEpgCoveragePanel('),2)
        self.assertEqual(player.count('HayTvEpgCoveragePanel(guideSource?.id.orEmpty(),allEntries,programs,lockedChannelKeys,epgLoading,epgError.isNotBlank(),guideMappings.keys)'),2)
        policy=(root/'app/src/main/java/com/hayalos/launcher/HayTvEpgCoveragePolicy.kt').read_text()
        self.assertIn('it.sourceId==sourceId',policy)
        self.assertIn('it.endMillis>it.startMillis',policy)
        self.assertIn('lockedKeys',policy)
    def test_manual_mapping_is_wired_to_both_loaders_and_exact_scope(self):
        player=(root/'app/src/main/java/com/hayalos/launcher/HayTvPlayer.kt').read_text()
        iptv=(root/'app/src/main/java/com/hayalos/launcher/Iptv.kt').read_text()
        policy=(root/'app/src/main/java/com/hayalos/launcher/HayTvEpgManualMapping.kt').read_text()
        self.assertIn('HayTvEpgSourcePolicy.catalogKey(guideEntries,guideMappings)',player)
        self.assertIn('loadHayTvEpg(source, guideEntries, force,guideMappings)',player)
        self.assertIn('it.first===guideScope',player)
        self.assertIn('epgSnapshot=null;epgCache.remove(source);epgMappingRevision++;epgRefreshSignal++',player)
        self.assertIn('HayTvEpgManualMappingPolicy.eligibleTarget(source,current,allEntries,lockedChannelKeys)!=target',player)
        self.assertIn('if(!canManageHayTvSources(context)',policy)
        self.assertIn('existing[target]!=expected',policy)
        self.assertIn('edit.commit()',policy)
        self.assertIn('val catalogKey=HayTvEpgSourcePolicy.catalogKey(entries,manualMappings)',iptv)
        self.assertIn('manualMappings=manualMappings',iptv)
        self.assertIn('else IptvRepository.loadEpg(source,entries,manualMappings)',iptv)
        self.assertIn('target?.takeUnless{it.trim().lowercase(Locale.ROOT) in manualTargets}',iptv)
        self.assertIn('mapped.add(programme.copy(channelId=manual))',iptv)
        self.assertEqual(player.count('if(manualTarget!=null)epgIndex[manualTarget].orEmpty()'),2)
