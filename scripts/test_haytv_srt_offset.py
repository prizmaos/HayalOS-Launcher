#!/usr/bin/env python3
"""Source integration guard: the user-selected SRT copy must be consumed by the real player."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / 'app/src/main/java/com/hayalos/launcher'
PLAYER = (SRC / 'HayTvPlayer.kt').read_text(encoding='utf-8')
CACHE = (SRC / 'HayTvSrtOffsetCache.kt').read_text(encoding='utf-8')
POLICY = (SRC / 'HayTvSrtOffsetPolicy.kt').read_text(encoding='utf-8')


class SrtOffsetIntegration(unittest.TestCase):
    def test_actual_media_item_consumes_private_shifted_copy(self):
        self.assertIn('effectiveExternalSubtitle = adjustedSubtitleFile?.let', PLAYER)
        self.assertIn('effectiveExternalSubtitle?.let { (uri, mime) ->', PLAYER)
        self.assertIn('setSubtitleConfigurations(listOf(MediaItem.SubtitleConfiguration.Builder(uri)', PLAYER)
        self.assertIn('mayPlaySelectedEntry, effectiveExternalSubtitle) {', PLAYER)
        self.assertIn('subtitleResumePosition = player.currentPosition.coerceAtLeast(0L)', PLAYER)
        self.assertIn('adjustedSubtitleFile = generated', PLAYER)

    def test_no_fake_live_or_audio_offset_and_scope_is_revalidated(self):
        self.assertNotIn('HayTvSyncOffsetStore.save(context, next, scopeSource, scopeItem)', PLAYER)
        self.assertIn('ses gecikmesi bu oynatma motorunda ayarlanamıyor', PLAYER)
        self.assertIn('latestSrtSelection.value === selection', PLAYER)
        self.assertIn('latestSrtStream.value == stream', PLAYER)
        self.assertIn('player.currentMediaItem?.mediaId == entryPlaybackKey', PLAYER)
        self.assertIn('AdvancedPrefs.get(context).profile == HayalProfile.MAIN', PLAYER)
        self.assertIn('subtitleSyncDialog -> subtitleSyncDialog = false', PLAYER)

    def test_bounded_read_only_original_and_cleanup(self):
        self.assertIn('original.scheme == "content"', CACHE)
        self.assertIn('openInputStream(original)', CACHE)
        self.assertNotIn('openOutputStream(original)', CACHE)
        self.assertIn('CodingErrorAction.REPORT', CACHE)
        self.assertIn('generated.size < 48', CACHE)
        self.assertIn('savedBytes + shifted.size <= 24L * 1024 * 1024', CACHE)
        self.assertIn('onDispose { srtCache.close() }', PLAYER)
        self.assertIn('if (end <= 0L) continue', POLICY)
        self.assertIn('MAX_CUES = 10_000', POLICY)


if __name__ == '__main__':
    unittest.main()
