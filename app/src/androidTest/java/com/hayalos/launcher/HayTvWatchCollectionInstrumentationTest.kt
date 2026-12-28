package com.hayalos.launcher

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class HayTvWatchCollectionInstrumentationTest {
    @Test fun persistentCollectionStaleWriteProfileAndCorruptData() {
        val inst=InstrumentationRegistry.getInstrumentation()
        val ctx=inst.targetContext
        val advanced=AdvancedPrefs.get(ctx)
        val previous=advanced.profile
        val prefs=ctx.getSharedPreferences("haytv_watch_collections_local_v1",0)
        val raw=prefs.getString("collections",null)
        val locks=ctx.getSharedPreferences("haytv_player",0)
        val previousLocks=locks.getStringSet("locked_channels",null)?.toSet()
        try {
            inst.runOnMainSync { advanced.changeProfile(HayalProfile.MAIN) }
            prefs.edit().remove("collections").commit()
            locks.edit().remove("locked_channels").commit()
            val source=HAYALOS_OPEN_FILMS
            val entry=IptvEntry("collection-fixture","Fixture","https://example.invalid/test.mp4",kind="movie",sourceId=source.id)
            val candidate=HayTvWatchCollections.candidates(ctx,listOf(entry),listOf(source)).single()
            val record=HayTvWatchCollectionPolicy.Collection(UUID.randomUUID().toString(),"Test",emptyList())
            assertTrue(HayTvWatchCollections.create(ctx,record))
            val added=HayTvWatchCollectionPolicy.add(record,candidate.key)!!
            assertTrue(HayTvWatchCollections.replace(ctx,record,added))
            assertEquals(listOf(added),HayTvWatchCollections.read(ctx))
            assertFalse(HayTvWatchCollections.replace(ctx,record,null))
            assertFalse(prefs.getString("collections","")!!.contains(entry.streamUrl))
            assertEquals(entry,HayTvWatchCollections.resolveFresh(ctx,candidate,listOf(entry),listOf(source)))
            locks.edit().putStringSet("locked_channels",setOf("${entry.sourceId}|${entry.id}")).commit()
            assertNull(HayTvWatchCollections.resolveFresh(ctx,candidate,listOf(entry),listOf(source)))
            inst.runOnMainSync { advanced.changeProfile(HayalProfile.CHILD) }
            assertNull(HayTvWatchCollections.read(ctx))
            assertFalse(HayTvWatchCollections.replace(ctx,added,null))
            inst.runOnMainSync { advanced.changeProfile(HayalProfile.MAIN) }
            assertEquals(listOf(added),HayTvWatchCollections.read(ctx))
            prefs.edit().putString("collections","not-json").commit()
            assertNull(HayTvWatchCollections.read(ctx))
            assertFalse(HayTvWatchCollections.create(ctx,record))
            assertEquals("not-json",prefs.getString("collections",null))
        } finally {
            if(raw==null)prefs.edit().remove("collections").commit() else prefs.edit().putString("collections",raw).commit()
            if(previousLocks==null)locks.edit().remove("locked_channels").commit() else locks.edit().putStringSet("locked_channels",previousLocks).commit()
            inst.runOnMainSync { advanced.changeProfile(previous) }
        }
    }
}
