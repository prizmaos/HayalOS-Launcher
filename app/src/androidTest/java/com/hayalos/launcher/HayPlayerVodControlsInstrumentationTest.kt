package com.hayalos.launcher

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Real PlayerView + Compose touch layer: no remote network media and no production account. */
class HayPlayerVodControlsInstrumentationTest{
    @get:Rule val screen=createComposeRule()
    @Test fun filmAndSeriesMenusReopenAfterTouchAndSettingsRemainReachable(){
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        val prefs=ctx.getSharedPreferences("haytv_player",0)
        val before=prefs.all
        val theme=Themes.first{it.id=="skin-terra-atelier"}
        val image=File(ctx.cacheDir,"vod-control-fixture.png")
        BitmapFactory.decodeResource(ctx.resources,R.drawable.hayal_ref_aurora).let{b->image.outputStream().use{b.compress(Bitmap.CompressFormat.PNG,100,it)};b.recycle()}
        val video=File(ctx.cacheDir,"vod-controls-test-pattern.mp4")
        InstrumentationRegistry.getInstrumentation().context.assets.open("vod-controls-fixture.mp4").use{input->video.outputStream().use{input.copyTo(it)}}
        val url=Uri.fromFile(image).toString()
        val movieUrl=Uri.fromFile(video).toString()
        val src=IptvSource("vod-controls-fixture","Yerel kontrol testi","m3u",url)
        val tv=IptvEntry("vc-tv","Kontrol Test TV",url,"Ulusal",sourceId=src.id)
        val sport=IptvEntry("vc-sport","Kontrol Test Spor",url,"Spor",sourceId=src.id)
        val film=IptvEntry("vc-film","Kontrol Test Film",movieUrl,"Macera",kind="movie",sourceId=src.id)
        val series=IptvEntry("vc-series","Kontrol Test Dizi","","Dram",kind="series",seriesId="vc-series",sourceId=src.id)
        val ep=IptvEntry("vc-episode","Kontrol Test Bölüm",movieUrl,"Sezon 1",kind="episode",seriesId=series.seriesId,sourceId=src.id,seasonNumber=1,episodeNumber=1)
        prefs.edit().putString(HayTvApprovedPlayerPolicy.preferenceKey(theme.id),"html_right").putInt("controls_hide_seconds",1).putString("category_pins_v1","")
            .putInt("subtitle_background_percent",0).putString("subtitle_edge","outline")
            .putInt("subtitle_bottom_percent",8).putString("subtitle_font","default").apply()
        fun waitTag(tag:String){screen.waitUntil(12000){screen.onAllNodesWithTag(tag,useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty()}}
        fun missing(tag:String){screen.waitUntil(12000){screen.onAllNodesWithTag(tag,useUnmergedTree=true).fetchSemanticsNodes().isEmpty()}}
        fun touchVideo(){waitTag("hayplayer-video-gesture-surface");screen.onNodeWithTag("hayplayer-video-gesture-surface",useUnmergedTree=true).performTouchInput{click(center)}}
        fun clickSubtitleOption(group: String, option: String) {
            // Compose performScrollTo selects only the nearest scrolling parent.
            // First bring the entire chip row into the vertical settings pane; then
            // reveal the chosen chip horizontally and click its actual visible bounds.
            screen.onNodeWithTag("hayplayer_subtitle_options_$group", useUnmergedTree = true)
                .performScrollTo().assertIsDisplayed()
            screen.onNodeWithTag("hayplayer_subtitle_${group}_$option", useUnmergedTree = true)
                .performScrollTo().assertIsDisplayed().assertHasClickAction().performClick().assertIsSelected()
        }
        try{
            screen.setContent{CompositionLocalProvider(LocalTheme provides theme,LocalHues provides theme.hues){Box(Modifier.fillMaxSize()){
                HayTvPlayerPage(onBack={},initialEntry=tv,initialCatalog=listOf(tv,sport,film,series,ep),initialSources=listOf(src),initialPrograms=emptyList())
            }}}
            waitTag("hayplayer_context_tv_controls")
            screen.onNodeWithContentDescription("Player ayarları").performClick()
            waitTag("hayplayer-settings-center")
            screen.onNodeWithTag("hayplayer-setting-tab-favorites",useUnmergedTree=true).performScrollTo().performClick()
            val pin = screen.onNodeWithTag("hayplayer_category_pin_Spor",useUnmergedTree=true)
            pin.performScrollTo().performClick()
            screen.runOnIdle {
                assertTrue(HayTvCategoryPinPolicy.isPinned(prefs.getString("category_pins_v1","").orEmpty(),"live","Spor"))
            }
            pin.performClick()
            screen.runOnIdle {
                assertTrue(!HayTvCategoryPinPolicy.isPinned(prefs.getString("category_pins_v1","").orEmpty(),"live","Spor"))
            }
            screen.onNodeWithContentDescription("Ayarları kapat").performClick()
            screen.onNodeWithContentDescription("Film").performClick()
            waitTag("hayplayer_context_film_controls")
            SystemClock.sleep(1400);screen.waitForIdle()
            screen.onNodeWithTag("hayplayer_context_film_controls").assertExists()
            // Disable timeout for the deterministic manual hide/reveal sequence.
            screen.runOnIdle{prefs.edit().putInt("controls_hide_seconds",0).apply()}
            touchVideo();missing("hayplayer_context_film_controls")
            touchVideo();waitTag("hayplayer_context_film_controls")
            screen.onNodeWithContentDescription("Dizi").performClick()
            waitTag("hayplayer_context_series_controls")
            SystemClock.sleep(1400);screen.waitForIdle()
            screen.onNodeWithTag("hayplayer_context_series_controls").assertExists()
            screen.onNodeWithTag("hayplayer_channel_vc-series",useUnmergedTree=true).performClick()
            waitTag("hayplayer_channel_vc-episode")
            // A selected series' real local episode is playable; return to the themed overlay.
            screen.onNodeWithTag("hayplayer_channel_vc-episode",useUnmergedTree=true).performClick()
            waitTag("hayplayer-video-gesture-surface")
            // Depending on initial selected episode, selection may already hide playback controls.
            if(screen.onAllNodesWithTag("hayplayer_context_series_controls",useUnmergedTree=true).fetchSemanticsNodes().isEmpty())touchVideo()
            waitTag("hayplayer_context_series_controls")
            screen.onNodeWithContentDescription("Player ayarları").performClick()
            waitTag("hayplayer-settings-center")
            screen.onNodeWithTag("hayplayer-setting-tab-appearance",useUnmergedTree=true).performClick()
            screen.onNodeWithText("Görüntü oranı").assertExists()
            screen.onNodeWithTag("hayplayer-setting-tab-general",useUnmergedTree=true).performClick()
            screen.onNodeWithText("Film/dizi kontrolleri açık kalsın").assertExists()
            assertTrue(screen.onAllNodesWithText("Oynatma tamponu").fetchSemanticsNodes().isEmpty())
            screen.onNodeWithTag("hayplayer-setting-tab-audio",useUnmergedTree=true).performClick()
            val shadowChip = screen.onNodeWithTag("hayplayer_subtitle_edge_shadow",useUnmergedTree=true)
            // Capture an already mounted action before the background changes. A delayed
            // event must not overwrite fields changed since that action was composed.
            val delayedShadow = checkNotNull(shadowChip.fetchSemanticsNode().config.getOrNull(SemanticsActions.OnClick)?.action)
            clickSubtitleOption("background", "70")
            screen.runOnIdle {
                assertTrue("Opacity action must persist 70 immediately",prefs.getInt("subtitle_background_percent",-1)==70)
                assertTrue("Delayed shadow action must dispatch",delayedShadow())
                assertTrue("A shadow action cannot revert the independently chosen opacity",prefs.getInt("subtitle_background_percent",-1)==70)
                assertTrue("Shadow action must persist",prefs.getString("subtitle_edge","")=="shadow")
            }
            clickSubtitleOption("edge", "outline") // Change away, so the following real click must dispatch.
            clickSubtitleOption("edge", "shadow")
            clickSubtitleOption("bottom", "18")
            screen.runOnIdle {
                assertTrue("Bottom action must preserve opacity and shadow",prefs.getInt("subtitle_background_percent",-1)==70&&prefs.getString("subtitle_edge","")=="shadow")
                assertTrue("Bottom action must persist",prefs.getInt("subtitle_bottom_percent",-1)==18)
            }
            clickSubtitleOption("font", "bold")
            screen.onNodeWithTag("hayplayer_subtitle_preview",useUnmergedTree=true).performScrollTo().assertExists()
            screen.runOnIdle {
                assertTrue(prefs.getInt("subtitle_background_percent",0)==70)
                assertTrue(prefs.getString("subtitle_edge","")=="shadow")
                assertTrue(prefs.getInt("subtitle_bottom_percent",0)==18)
                assertTrue(prefs.getString("subtitle_font","")=="bold")
            }
            screen.onNodeWithText("Altyazı görünümünü sıfırla").performScrollTo().performClick()
            screen.runOnIdle {
                assertTrue(prefs.getInt("subtitle_background_percent",-1)==0)
                assertTrue(prefs.getString("subtitle_edge","")=="outline")
                assertTrue(prefs.getInt("subtitle_bottom_percent",0)==8)
                assertTrue(prefs.getString("subtitle_font","")=="default")
            }
            screen.onNodeWithTag("hayplayer-setting-tab-network",useUnmergedTree=true).performClick()
            screen.onNodeWithText("Bağlantı ve oynatma istatistikleri").performScrollTo().performClick()
            // Generated local MP4 must really render, not just produce a simulated state.
            screen.waitUntil(15000) {
                screen.onAllNodesWithText("İlk oluşturulan video karesi:",substring=true,useUnmergedTree=true)
                    .fetchSemanticsNodes().any { node ->
                        node.config.getOrNull(SemanticsProperties.Text).orEmpty().any {
                            Regex("İlk oluşturulan video karesi: [0-9]+ ms").containsMatchIn(it.text)
                        }
                    }
            }

        }finally{
            screen.runOnIdle{val e=prefs.edit().clear();before.forEach{(k,v)->when(v){is String->e.putString(k,v);is Int->e.putInt(k,v);is Long->e.putLong(k,v);is Float->e.putFloat(k,v);is Boolean->e.putBoolean(k,v);is Set<*>->e.putStringSet(k,v.filterIsInstance<String>().toSet())}};e.apply()}
            image.delete();video.delete()
        }
    }
}
