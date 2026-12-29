from pathlib import Path
import unittest
R=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class SeriesCountdownContract(unittest.TestCase):
 def test_end_has_pending_offer_not_immediate_autoplay(self):
  s=(R/"HayTvPlayer.kt").read_text()
  end=s[s.index("val onEpisodeEnded ="):s.index("val latestNumberSelection =")]
  self.assertIn("HayTvNextEpisodePolicy.offer(",end)
  self.assertIn('if(ended.kind=="episode"&&canContinueEpisode()&&nextEpisodeOffer==null)',end)
  self.assertIn("if(offer!=null&&latestNextEpisode.value(offer,true)!=null){nextEpisodeSeconds=nextEpisodeDelaySeconds;nextEpisodeOffer=offer}",end)
  self.assertRegex(end,r"if\(nextEpisodeOffer\s*==\s*null\)\s*playbackRequested\s*=\s*false")
  self.assertIn("player.playbackState==Player.STATE_ENDED",end)
  self.assertIn("player.currentMediaItem?.mediaId==entryPlaybackKey&&frameTracker.owns",end)
  queue=(R/"HayTvPlayQueueController.kt").read_text()
  # Explicit playback-queue continuation is separate from series countdown.
  self.assertIn("val run=running?:return null",queue)
  self.assertIn("actualGeneration<run.generation",queue)
  self.assertIn("if(request.arm&&fresh.autoNext)",queue)
  policy=(R/"HayTvPlayQueuePolicy.kt").read_text()
  self.assertIn('kind !in setOf("film","local-audio","local-film")',policy)
  self.assertIn("val queuedNext=playQueue.nextOnEnded",end)
  self.assertIn("if(freshQueueStartAllowed()",end)
  self.assertNotIn("openEntry(episodes[next])",end)
 def test_prompt_has_live_checks_and_cancellation(self):
  s=(R/"HayTvPlayer.kt").read_text()
  for token in ("val latestNextEpisode = rememberUpdatedState", "player.currentMediaItem?.mediaId", "player.playbackState == Player.STATE_ENDED", "HayTvNextEpisodePolicy.resolve(", "IptvPreferences.autoNext(context)", "Lifecycle.Event.ON_STOP", 'dialogId = "haytv_next_episode"', 'Text("Şimdi izle")', 'Text("İptal")'):
   self.assertIn(token,s)
  for fn in ("fun openEntry(","fun setMediaMode(","fun playActivePlayer(","fun pauseActivePlayer(","fun handlePlayerBack("):
   self.assertIn("nextEpisodeOffer",s[s.index(fn):s.index(fn)+290],fn)
 def test_loaded_series_identity_is_normalized(self):
  s=(R/"HayTvPlayer.kt").read_text()
  self.assertIn("selectedSeries = entry.copy(seriesId = seriesId)",s)
  self.assertIn("nextEpisodeDelaySeconds",s)
  self.assertIn("next_episode_delay_seconds",s)
 def test_ended_movie_or_final_episode_replays_in_one_action(self):
  s=(R/"HayTvPlayer.kt").read_text()
  play=s[s.index("fun playActivePlayer("):s.index("fun pauseActivePlayer(")]
  self.assertIn("player.playbackState==Player.STATE_ENDED",play)
  self.assertIn("player.seekTo(0L)",play)
  end=s[s.index("val onEpisodeEnded ="):s.index("val latestNumberSelection =")]
  self.assertRegex(end,r"if\(nextEpisodeOffer\s*==\s*null\)\s*playbackRequested\s*=\s*false")
  self.assertIn('val filmOrEpisode=ended.kind in setOf("movie","episode")',end)
  self.assertIn("if(filmOrEpisode||completedLocalAudio)",end)
  self.assertIn("HayTvNextEpisodePolicy.seriesIdentity(it.id, it.seriesId)",s)
 def test_episode_page_navigation_stays_in_source_and_does_not_reopen_same_entry(self):
  s=(R/"HayTvPlayer.kt").read_text()
  page=s[s.index("fun stepChannelPage("):s.index("fun seekBy(")]
  self.assertIn('it.kind == "episode" && it.sourceId == active.sourceId && it.seriesId == active.seriesId',page)
  self.assertIn("if (item.id != active?.id || item.sourceId != active?.sourceId) openEntry(item)",page)
 def test_green_key_and_guide_share_context_aware_nonoverlapping_panel(self):
  s=(R/"HayTvPlayer.kt").read_text()
  self.assertIn('"epg" -> openProgramOrCatalog(toggleGuide = true)',s)
  self.assertIn('"color_green" -> openProgramOrCatalog(toggleGuide = false)',s)
  section=s[s.index("fun openProgramOrCatalog("):s.index("fun dispatchRemoteAction(")]
  self.assertIn('if (mediaMode == "live")',section)
  self.assertIn('adaptiveTray = "channels"',section)
  self.assertIn('epgDialog = false',section)
  self.assertIn('toolsDrawer = false',section)
  self.assertIn('libraryDialog = false',section)
 def test_offer_rechecks_current_pin_and_exact_catalog_before_play(self):
  s=(R/"HayTvPlayer.kt").read_text()
  section=s[s.index("val latestNextEpisode = rememberUpdatedState"):s.index("fun finishNextEpisode(")]
  self.assertIn("offer.ended.key !in blocked || unlockedPlaybackKey == offer.ended.key",section)
  self.assertIn("allEntries.singleOrNull",section)
  self.assertIn("== it",section)
if __name__=="__main__":unittest.main()
