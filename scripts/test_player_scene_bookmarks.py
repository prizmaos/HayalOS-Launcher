from pathlib import Path
import unittest
ROOT = Path(__file__).resolve().parents[1] / 'app/src/main/java/com/hayalos/launcher'

class SceneBookmarkContract(unittest.TestCase):
    def test_actual_player_routes_and_back_modal(self):
        source = (ROOT/'HayTvPlayer.kt').read_text()
        for needle in ('HayTvSceneBookmarkDialog(', 'scope = bookmarkScope', 'var sceneBookmarkScope by mutableStateOf<',
                       'sceneBookmarkScope != null ||', 'sceneBookmarkScope != null -> sceneBookmarkScope = null',
                       'HayPlayerKey(Icons.Rounded.Bookmark', 'ToolAction(Icons.Rounded.Bookmark, "Sahne işaretleri"'):
            self.assertTrue(needle in source, needle)

    def test_fresh_media_and_owner_checks_at_capture_and_seek(self):
        source = (ROOT/'HayTvPlayer.kt').read_text()
        for needle in ('fun currentScenePlayback()', 'HayTvSceneBookmarkStore.allowed(context)',
                       'player.currentMediaItem?.mediaId != liveMediaId',
                       'localConfiguration?.uri?.toString() != activePlaybackUrl',
                       'player.isCurrentMediaItemLive', 'player.isCurrentMediaItemSeekable',
                       'liveMediaId in lockedChannelKeys && unlockedPlaybackKey != liveMediaId',
                       'HayTvSceneBookmarkPolicy.canJump', 'player.seekTo(bookmark.positionMs)'):
            self.assertTrue(needle in source, needle)

    def test_bounded_private_storage_and_explicit_delete(self):
        store = ROOT/'HayTvSceneBookmarks.kt'
        self.assertTrue(store.exists(), str(store))
        policy = (ROOT/'HayTvSceneBookmarkPolicy.kt').read_text()
        dialog = (ROOT/'HayTvSceneBookmarkDialog.kt').read_text()
        s = store.read_text()
        for needle in ('haytv_scene_bookmarks_local_v1', 'AdvancedPrefs.get(c).profile == HayalProfile.MAIN',
                       'HayTvSceneBookmarkPolicy.MAX_TOTAL', 'read(c) ?: return false',
                       'expected in marks', '.commit()'):
            self.assertTrue(needle in s, needle)
        self.assertNotIn('streamUrl', s)
        self.assertIn('MessageDigest.getInstance("SHA-256")', policy)
        self.assertIn('MAX_PER_CONTENT', policy)
        self.assertIn('currentPlayback()', dialog)
        self.assertIn('Silme onayı', dialog)
        self.assertIn('HayalGatedTextField', dialog)
        self.assertIn('HayTvSceneBookmarkStore.remove(context, expected)', dialog)

if __name__ == "__main__": unittest.main()
