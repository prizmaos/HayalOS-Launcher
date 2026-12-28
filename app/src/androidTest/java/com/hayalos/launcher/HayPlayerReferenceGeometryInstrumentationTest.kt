package com.hayalos.launcher

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Actual Player UI, isolated local fixtures (no external streams or production history). */
class HayPlayerReferenceGeometryInstrumentationTest {
    @get:Rule val screen=createComposeRule()

    @Test fun playerReferenceScreensUseDistinctRealPanelBounds() {
        val inst=InstrumentationRegistry.getInstrumentation()
        val ctx=inst.targetContext
        val prefs=ctx.getSharedPreferences("haytv_player",0)
        val initialPrefs=prefs.all
        val theme=Themes.first()
        val styleKey=HayTvApprovedPlayerPolicy.preferenceKey(theme.id)
        // Keep one Player session mounted: production observes style preferences and initial-entry identity.
        // Re-keying by style and kind destroyed every ExoPlayer/focus tree while preferences were changing.
        val requestedKind=mutableStateOf("live")
        val fixtureMounted=mutableStateOf(true)
        var failure:Throwable?=null
        var checkpoint="initialization"
        val folder=File(InstrumentationRegistry.getArguments().getString("additionalTestOutputDir") ?: ctx.cacheDir.absolutePath,"player-reference").apply { mkdirs() }
        val fixture=File(ctx.cacheDir,"reference-player-fixture.png")
        BitmapFactory.decodeResource(ctx.resources,R.drawable.hayal_ref_aurora).let{ b ->
            fixture.outputStream().use{ b.compress(Bitmap.CompressFormat.PNG,100,it) };b.recycle()
        }
        // A 30 second silent PCM stream for radio layout only, not a real station.
        val audio=File(ctx.cacheDir,"reference-radio-fixture.wav")
        val bytes=16000*2*30
        val hdr=ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        hdr.put("RIFF".toByteArray()).putInt(36+bytes).put("WAVEfmt ".toByteArray()).putInt(16)
            .putShort(1.toShort()).putShort(1.toShort()).putInt(16000).putInt(32000).putShort(2.toShort()).putShort(16.toShort())
            .put("data".toByteArray()).putInt(bytes)
        audio.outputStream().use{it.write(hdr.array());it.write(ByteArray(bytes))}
        val url=Uri.fromFile(fixture).toString()
        val logoServer=object:fi.iki.elonen.NanoHTTPD("127.0.0.1",0){
            override fun serve(session:fi.iki.elonen.NanoHTTPD.IHTTPSession):fi.iki.elonen.NanoHTTPD.Response =
                newFixedLengthResponse(fi.iki.elonen.NanoHTTPD.Response.Status.OK,"image/png",fixture.inputStream(),fixture.length())
        }
        logoServer.start()
        val logoUrl="http://127.0.0.1:${logoServer.listeningPort}/fixture.png"
        val src=IptvSource("reference-geometry-fixture","Yerel test kaynağı","m3u",url)
        val entries= listOf(
            IptvEntry("ref-live-1","Test Kanalı 1",url,"Ulusal",logo=logoUrl,sourceId=src.id,epgId="ref-live-1"),
            IptvEntry("ref-live-2","Test Kanalı 2",url,"Ulusal • Belgesel",logo=logoUrl,sourceId=src.id,epgId="ref-live-2"),
            IptvEntry("ref-film","Test Film",url,"Macera",logo=logoUrl,kind="movie",sourceId=src.id),
            IptvEntry("ref-series","Test Dizi","","Dram",kind="series",seriesId="ref-series",sourceId=src.id),
            IptvEntry("ref-ep-1","Test Dizi S01E01",url,"Sezon 1",kind="episode",seriesId="ref-series",sourceId=src.id,seasonNumber=1,episodeNumber=1),
            IptvEntry("ref-ep-2","Test Dizi S01E02",url,"Sezon 1",kind="episode",seriesId="ref-series",sourceId=src.id,seasonNumber=1,episodeNumber=2),
            IptvEntry("ref-radio","Sessiz test istasyonu",Uri.fromFile(audio).toString(),"Radyo",kind="radio",sourceId=src.id)
        )+(3..12).map{i->IptvEntry("ref-live-$i","Test Kanalı $i",url,listOf("Ulusal","Haber","Belgesel","Spor","Çocuk")[i%5],logo=logoUrl,sourceId=src.id,epgId="ref-live-$i")}
        val now=System.currentTimeMillis()
        val programs=listOf(IptvProgram("ref-live-1","Test programı",now-900000,now+900000,src.id),
            IptvProgram("ref-live-1","Sonraki test programı",now+900000,now+1800000,src.id))+
            (2..5).map{i->IptvProgram("ref-live-1","Test programı ${i+1}",now+i*900000,now+(i+1)*900000,src.id)}
        fun selected(kind:String)=entries.first{it.kind==kind}
        try {
            // Ignore mode-specific visual preferences left by other instrumentation fixtures.
            // Restore the complete original snapshot only after this composition is disposed.
            prefs.edit().apply {
                listOf("live","movie","series","radio").forEach { mode ->
                    HayTvApprovedPlayerPolicy.modePreferenceKey(theme.id,mode)?.let { remove(it) }
                }
                putString(styleKey,"atlas").putInt("controls_hide_seconds",0).putBoolean("remember_catalog_category",true)
            }.commit().let { assertTrue("Player fixture preferences must persist",it) }
            screen.setContent {
                if(fixtureMounted.value){
                    CompositionLocalProvider(LocalTheme provides theme,LocalHues provides theme.hues){
                        Box(Modifier.fillMaxSize()){
                            HayTvPlayerPage(onBack={},initialEntry=selected(requestedKind.value),initialCatalog=entries,initialSources=listOf(src),initialPrograms=programs)
                        }
                    }
                }
            }
            fun await(tag:String){
                screen.waitUntil(timeoutMillis=15000){screen.onAllNodesWithTag(tag,useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty()}
            }
            // Use the calibrated control layer (not the device window) as the edge contract.
            fun bounds(tag:String)=screen.onNodeWithTag(tag,useUnmergedTree=true).fetchSemanticsNode().boundsInRoot
            fun assertBottomDock(tag:String){
                await(tag)
                val root=bounds("hayplayer_control_dock_area")
                val footer=bounds(tag)
                assertTrue("$tag must reach the usable bottom edge",kotlin.math.abs(footer.bottom-root.bottom)<=3f)
                assertTrue("$tag must span the usable left and right edges",kotlin.math.abs(footer.left-root.left)<=3f&&kotlin.math.abs(footer.right-root.right)<=3f)
            }
            fun assertSideDock(tag:String,left:Boolean){
                await(tag)
                val root=bounds("hayplayer_control_dock_area")
                val panel=bounds(tag)
                assertTrue("$tag must reach the usable ${if(left) "left" else "right"} edge",kotlin.math.abs(if(left)panel.left-root.left else panel.right-root.right)<=3f)
                assertTrue("$tag must remain visible",panel.height>0f&&panel.width>0f&&panel.top>=root.top-3f&&panel.bottom<=root.bottom+3f)
            }
            fun assertAbove(upper:String,lower:String){
                await(upper);await(lower)
                assertTrue("$upper must not cover $lower",bounds(upper).bottom<=bounds(lower).top+3f)
            }
            var previousPanel:String?=null
            fun capture(style:String,kind:String,tag:String){
                checkpoint="capture $style/$kind ($tag)"
                screen.runOnIdle {
                    prefs.edit().putString(styleKey,style).apply()
                    requestedKind.value=kind
                }
                await(tag)
                // A unique new panel must replace, not coexist with or be mistaken for, the old layout.
                previousPanel?.takeIf { it!=tag }?.let { oldTag ->
                    screen.waitUntil(timeoutMillis=15000){screen.onAllNodesWithTag(oldTag,useUnmergedTree=true).fetchSemanticsNodes().isEmpty()}
                }
                previousPanel=tag
                screen.waitForIdle();inst.waitForIdleSync();SystemClock.sleep(600)
                val bitmap=checkNotNull(inst.uiAutomation.takeScreenshot())
                try{assertTrue(bitmap.width>bitmap.height)
                    File(folder,"fixture-${style}-${kind}.png").outputStream().use{assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,it))}
                }finally{bitmap.recycle()}
            }
            fun assertInlineCatalog(placement:String,railTag:String){
                checkpoint="$placement inline catalog/geometry"
                val rowTag="hayplayer_inline_categories_$placement"
                await(rowTag)
                await("hayplayer_channel_ref-live-1")
                val categories=screen.onNodeWithTag(rowTag,useUnmergedTree=true)
                val categoryBounds=categories.fetchSemanticsNode().boundsInRoot
                val railBounds=screen.onNodeWithTag(railTag,useUnmergedTree=true).fetchSemanticsNode().boundsInRoot
                if(placement=="prism") {
                    assertTrue("Prism categories must be immediately above the horizontal channel strip",categoryBounds.bottom<=railBounds.top+2f)
                    val modes=screen.onNodeWithTag("hayplayer_context_prism_modes",useUnmergedTree=true).fetchSemanticsNode().boundsInRoot
                    assertTrue("Prism mode panel must never cover the enlarged category rail",modes.bottom<=categoryBounds.top+2f)
                }
                else assertTrue("$placement categories belong to the channel panel",categoryBounds.left>=railBounds.left-2f&&categoryBounds.right<=railBounds.right+2f)
                val filter="hayplayer_inline_category_Belgesel"
                categories.performScrollToNode(hasTestTag(filter))
                screen.onNodeWithTag(filter,useUnmergedTree=true).performClick()
                screen.waitUntil(timeoutMillis=10000){
                    screen.onAllNodesWithTag("hayplayer_channel_ref-live-2",useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty() &&
                    screen.onAllNodesWithTag("hayplayer_channel_ref-live-1",useUnmergedTree=true).fetchSemanticsNodes().isEmpty()
                }
                categories.performScrollToNode(hasTestTag("hayplayer_inline_category_Tümü"))
                screen.onNodeWithTag("hayplayer_inline_category_Tümü",useUnmergedTree=true).performClick()
                await("hayplayer_channel_ref-live-1")
            }
            capture("atlas","live","hayplayer_context_atlas_rail")
            checkpoint="atlas search and category restoration"
            screen.onNodeWithContentDescription("Ara",useUnmergedTree=true).performClick()
            await("hayplayer-open-category-search")
            screen.onNodeWithTag("hayplayer-open-category-search",useUnmergedTree=true).performClick()
            await("hayplayer-category-search-dialog")
            val input=screen.onNodeWithTag("hayplayer-category-search-input",useUnmergedTree=true)
            input.performClick()
            input.performTextInput("belgesel")
            await("hayplayer-category-search-select_Belgesel")
            screen.waitUntil(10000) {
                screen.onAllNodesWithTag("hayplayer-category-search-select_Ulusal",useUnmergedTree=true).fetchSemanticsNodes().isEmpty()
            }
            screen.onNodeWithTag("hayplayer-category-search-select_Belgesel",useUnmergedTree=true).performClick()
            await("hayplayer_channel_ref-live-2")
            screen.onNodeWithContentDescription("Film").performClick()
            await("hayplayer_channel_ref-film")
            screen.onNodeWithContentDescription("TV").performClick()
            await("hayplayer_channel_ref-live-2")
            screen.waitUntil(10000) {
                screen.onAllNodesWithTag("hayplayer_channel_ref-live-1",useUnmergedTree=true).fetchSemanticsNodes().isEmpty()
            }
            val categoryRail=screen.onNodeWithTag("hayplayer_inline_categories_atlas",useUnmergedTree=true)
            categoryRail.performScrollToNode(hasTestTag("hayplayer_inline_category_Tümü"))
            screen.onNodeWithTag("hayplayer_inline_category_Tümü",useUnmergedTree=true).performClick()
            assertInlineCatalog("atlas","hayplayer_context_atlas_rail")
            await("hayplayer_atlas_video")
            await("hayplayer_compact_live_guide")
            await("hayplayer_reference_tv_footer")
            assertBottomDock("hayplayer_context_tv_controls")
            assertSideDock("hayplayer_context_atlas_rail",true)
            assertAbove("hayplayer_context_atlas_rail","hayplayer_context_tv_controls")
            assertAbove("hayplayer_atlas_video","hayplayer_context_tv_controls")
            assertTrue("Atlas video must stay right of the left catalog",bounds("hayplayer_context_atlas_rail").right<=bounds("hayplayer_atlas_video").left+3f)
            capture("prism","live","hayplayer_context_prism_modes")
            await("hayplayer_prism_card")
            await("hayplayer_prism_transport")
            await("hayplayer_compact_live_guide")
            assertInlineCatalog("prism","hayplayer_context_prism_rail")
            assertBottomDock("hayplayer_context_tv_controls")
            assertSideDock("hayplayer_context_prism_modes",false)
            assertAbove("hayplayer_context_prism_modes","hayplayer_inline_categories_prism")
            assertAbove("hayplayer_context_prism_rail","hayplayer_context_tv_controls")
            capture("signature","live","hayplayer_context_signature_grid")
            await("hayplayer_signature_epg_column")
            assertInlineCatalog("signature","hayplayer_context_signature_rail")
            val grid=screen.onNodeWithTag("hayplayer_context_signature_grid",useUnmergedTree=true).fetchSemanticsNode().boundsInRoot
            val epg=screen.onNodeWithTag("hayplayer_context_tv_info",useUnmergedTree=true).fetchSemanticsNode().boundsInRoot
            assertTrue("Signature EPG must be right of its grid",grid.right<=epg.left+2f)
            assertBottomDock("hayplayer_context_tv_controls")
            assertSideDock("hayplayer_context_tv_info",false)
            assertAbove("hayplayer_context_signature_rail","hayplayer_context_tv_controls")
            assertTrue("Signature video must not cover its central catalog",bounds("hayplayer_signature_video").right<=bounds("hayplayer_context_signature_rail").left+3f)
            capture("content_adaptive","live","hayplayer_content_tv_separate_categories")
            assertBottomDock("hayplayer_context_tv_controls")
            assertSideDock("hayplayer_context_content_adaptive_rail",true)
            assertAbove("hayplayer_context_content_adaptive_rail","hayplayer_context_tv_controls")
            checkpoint="content series category strip"
            screen.onNodeWithContentDescription("Dizi",useUnmergedTree=true).performClick()
            await("hayplayer_series_top_categories")
            await("hayplayer_context_content_adaptive_rail")
            assertTrue("Series category strip must stop before the right catalog",bounds("hayplayer_series_top_categories").right<=bounds("hayplayer_context_content_adaptive_rail").left+3f)
            assertTrue("Series categories must not be duplicated in the side panel",screen.onAllNodesWithTag("hayplayer_inline_categories_side",useUnmergedTree=true).fetchSemanticsNodes().isEmpty())
            capture("content_adaptive","movie","hayplayer_content_film_categories")
            await("hayplayer_reference_vod_title")
            await("hayplayer_context_film_controls")
            await("hayplayer_reference_vod_timeline")
            await("hayplayer_reference_vod_transport")
            val timeline=screen.onNodeWithTag("hayplayer_reference_vod_timeline",useUnmergedTree=true).fetchSemanticsNode().boundsInRoot
            val transport=screen.onNodeWithTag("hayplayer_reference_vod_transport",useUnmergedTree=true).fetchSemanticsNode().boundsInRoot
            assertTrue("Content VOD timeline must be above the dedicated action strip",timeline.bottom<=transport.top+2f)
            assertBottomDock("hayplayer_context_film_controls")
            assertAbove("hayplayer_context_film_info","hayplayer_content_film_categories")
            assertAbove("hayplayer_context_content_adaptive_rail","hayplayer_context_film_controls")
            capture("content_adaptive","episode","hayplayer_context_series_seasons")
            await("hayplayer_context_series_controls")
            await("hayplayer_reference_vod_timeline")
            await("hayplayer_reference_vod_transport")
            assertBottomDock("hayplayer_context_series_controls")
            assertSideDock("hayplayer_context_content_adaptive_rail",false)
            assertAbove("hayplayer_context_content_adaptive_rail","hayplayer_context_series_controls")
            assertTrue("Episode mode uses one season strip, not a duplicate category strip",screen.onAllNodesWithTag("hayplayer_series_top_categories",useUnmergedTree=true).fetchSemanticsNodes().isEmpty())
            capture("content_adaptive","radio","hayradio-full-station-stage")
        }catch(t:Throwable){
            failure=t
            // Older Compose test runners can report a secondary detach exception instead of the
            // original modifier/application failure. Log the original with the exact test stage.
            Log.e("HayPlayerGeometry","Failed before activity teardown: $checkpoint",t)
            throw t
        }finally{
            try{
                // Give the real Player a normal disposal frame before restoring prefs/closing files.
                screen.runOnIdle { fixtureMounted.value=false }
                screen.waitForIdle()
            }catch(cleanup:Throwable){
                Log.e("HayPlayerGeometry","Player fixture disposal failed after $checkpoint",cleanup)
                val original=failure
                if(original==null)throw cleanup else original.addSuppressed(cleanup)
            }finally{
                // Restore only this isolated instrumentation application's Player preferences.
                val e=prefs.edit().clear()
                initialPrefs.forEach{(k,v)->when(v){
                    is String->e.putString(k,v)
                    is Int->e.putInt(k,v)
                    is Long->e.putLong(k,v)
                    is Float->e.putFloat(k,v)
                    is Boolean->e.putBoolean(k,v)
                    is Set<*>->e.putStringSet(k,v.filterIsInstance<String>().toSet())
                }}
                e.commit()
                logoServer.stop();fixture.delete();audio.delete()
            }
        }
    }
}
