package com.hayalos.launcher

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class HayTvFrameSampleStoreInstrumentationTest {
    @Test fun optInAndProfileIsolationAndRevokeClearAllSamples() {
        val inst=InstrumentationRegistry.getInstrumentation()
        val ctx=inst.targetContext
        val prefs=ctx.getSharedPreferences("haytv_frame_metrics_v1",0)
        val saved=prefs.all
        val advanced=AdvancedPrefs.get(ctx)
        val previous=advanced.profile
        val src=IptvSource(UUID.randomUUID().toString(),"Fixture","m3u","https://example.invalid/private")
        val sample=HayTvFrameSample(System.currentTimeMillis(),200)
        try {
            inst.runOnMainSync { advanced.changeProfile(HayalProfile.MAIN) }
            prefs.edit().clear().commit()
            val store=HayTvFrameSampleStore(ctx)
            assertFalse(store.enabled())
            store.record(src,sample)
            assertNull(store.read(src))
            store.setEnabled(true)
            store.record(src,sample)
            assertEquals(sample,HayTvFrameSampleStore(ctx).read(src))
            assertNull(store.read(src.copy(address="https://example.invalid/other")))
            inst.runOnMainSync { advanced.changeProfile(HayalProfile.CHILD) }
            assertFalse(store.enabled())
            assertNull(store.read(src))
            store.setEnabled(false)
            inst.runOnMainSync { advanced.changeProfile(HayalProfile.MAIN) }
            assertEquals(sample,store.read(src))
            store.setEnabled(false)
            store.setEnabled(true)
            assertNull(store.read(src))
        } finally {
            val edit=prefs.edit().clear()
            saved.forEach { (k,v) -> when(v) { is Boolean->edit.putBoolean(k,v); is String->edit.putString(k,v) } }
            edit.commit()
            inst.runOnMainSync { advanced.changeProfile(previous) }
        }
    }
}
