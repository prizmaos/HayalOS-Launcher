package com.hayalos.launcher

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class HomeLayoutLockInstrumentationTest {
    @Test fun lockBlocksActualGeometryWritesAcrossInstancesAndChildCannotUnlock() {
        val inst=InstrumentationRegistry.getInstrumentation()
        val ctx=inst.targetContext
        val advanced=AdvancedPrefs.get(ctx)
        val previous=advanced.profile
        val id="lock-fixture-${UUID.randomUUID()}"
        val sections=UnifiedHomeSections(ctx,id)
        try {
            inst.runOnMainSync{
                advanced.changeProfile(HayalProfile.MAIN)
                sections.set("movies",false)
                sections.resize("movies",20)
                sections.moveShelf("movies",1)
                val order=sections.shelfOrder()
                assertTrue(sections.setLayoutLocked(true))
                val recreated=UnifiedHomeSections(ctx,id)
                assertTrue(recreated.layoutLocked())
                recreated.set("movies",true)
                recreated.resize("movies",-20)
                recreated.moveShelf("movies",-1)
                recreated.reset()
                assertFalse(recreated.visible("movies"))
                assertEquals(120,recreated.sizePercent("movies"))
                assertEquals(order,recreated.shelfOrder())
                advanced.changeProfile(HayalProfile.CHILD)
                assertFalse(recreated.setLayoutLocked(false))
                advanced.changeProfile(HayalProfile.MAIN)
                assertTrue(recreated.setLayoutLocked(false))
                recreated.resize("movies",-20)
                assertEquals(100,recreated.sizePercent("movies"))
            }
        } finally {
            inst.runOnMainSync{
                advanced.changeProfile(HayalProfile.MAIN)
                sections.reset(explicitReset=true)
                ctx.getSharedPreferences("hayalos_home_geometry_lock_v1",0).edit().remove(id).commit()
                advanced.changeProfile(previous)
            }
        }
    }
}
