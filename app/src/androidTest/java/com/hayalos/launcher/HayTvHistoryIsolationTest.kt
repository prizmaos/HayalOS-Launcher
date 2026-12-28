package com.hayalos.launcher

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test

/** Real private SharedPreferences scoped to fixture rows; original test-device state is restored. */
class HayTvHistoryIsolationTest {
    @Test fun ownerAndChildNeverReadOrClearEachOthersHistoryAndGuestWritesNothing() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val advanced = AdvancedPrefs.get(context)
        val originalProfile = advanced.profile
        val prefs = context.getSharedPreferences("haytv_player",0)
        val keys = listOfNotNull(HayTvHistoryScope.historyKey("MAIN"),HayTvHistoryScope.historyKey("CHILD"))
        val previous = keys.associateWith { prefs.getString(it,null) }
        val owner = IptvEntry("history-owner","Owner fixture","file:///owner.mp4","Film",kind="movie",sourceId="history-test")
        val child = IptvEntry("history-child","Child fixture","file:///child.mp4","Film",kind="movie",sourceId="history-test")
        try {
            val editor=prefs.edit()
            keys.forEach(editor::remove)
            editor.commit()
            advanced.changeProfile(HayalProfile.MAIN)
            HayTvWatchHistory.record(context,owner,null,12000L,120000L)
            assertEquals(listOf("history-owner"),HayTvWatchHistory.read(context).map { it.itemId })
            advanced.changeProfile(HayalProfile.CHILD)
            assertTrue(HayTvWatchHistory.read(context).isEmpty())
            assertTrue(HayTvWatchHistory.read(context,"MAIN").isEmpty())
            HayTvWatchHistory.record(context,child,null,18000L,120000L)
            assertEquals(listOf("history-child"),HayTvWatchHistory.read(context).map { it.itemId })
            HayTvWatchHistory.clear(context,"MAIN")
            advanced.changeProfile(HayalProfile.GUEST)
            HayTvWatchHistory.record(context,owner,null,20000L,120000L)
            assertTrue(HayTvWatchHistory.read(context).isEmpty())
            advanced.changeProfile(HayalProfile.MAIN)
            assertEquals(listOf("history-owner"),HayTvWatchHistory.read(context).map { it.itemId })
            advanced.changeProfile(HayalProfile.CHILD)
            HayTvWatchHistory.clear(context)
            assertTrue(HayTvWatchHistory.read(context).isEmpty())
            advanced.changeProfile(HayalProfile.MAIN)
            assertEquals(listOf("history-owner"),HayTvWatchHistory.read(context).map { it.itemId })
        } finally {
            advanced.changeProfile(originalProfile)
            val editor=prefs.edit()
            previous.forEach { (k,v) -> if(v==null) editor.remove(k) else editor.putString(k,v) }
            editor.commit()
        }
    }
}
