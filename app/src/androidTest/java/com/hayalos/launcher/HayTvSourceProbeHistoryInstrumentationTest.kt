package com.hayalos.launcher

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class HayTvSourceProbeHistoryInstrumentationTest {
    @Test fun ownerHistoryPersistsAcrossStoreInstancesButNotGuestProfile() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val advanced = AdvancedPrefs.get(context)
        val previous = advanced.profile
        val source = IptvSource(UUID.randomUUID().toString(), "Fixture", "m3u", "http://user:secret@127.0.0.1/list")
        val check = SourceProbeCheck(System.currentTimeMillis(), SourceProbeResult.Reachable(42))
        try {
            instrumentation.runOnMainSync { advanced.changeProfile(HayalProfile.MAIN) }
            val store = HayTvSourceProbeHistoryStore(context)
            assertEquals(listOf(check), store.record(source, check))
            assertEquals(listOf(check), HayTvSourceProbeHistoryStore(context).read(source))
            assertTrue(store.read(source.copy(address = "http://127.0.0.1/changed")).isEmpty())
            instrumentation.runOnMainSync { advanced.changeProfile(HayalProfile.GUEST) }
            assertTrue(store.read(source).isEmpty())
            assertTrue(store.record(source, check.copy(result = SourceProbeResult.Unreachable)).isEmpty())
            store.clear(source)
            instrumentation.runOnMainSync { advanced.changeProfile(HayalProfile.MAIN) }
            assertEquals(listOf(check), store.read(source))
            store.clear(source)
            assertTrue(HayTvSourceProbeHistoryStore(context).read(source).isEmpty())
        } finally {
            instrumentation.runOnMainSync { advanced.changeProfile(HayalProfile.MAIN) }
            HayTvSourceProbeHistoryStore(context).clear(source)
            instrumentation.runOnMainSync { advanced.changeProfile(previous) }
        }
    }
}
