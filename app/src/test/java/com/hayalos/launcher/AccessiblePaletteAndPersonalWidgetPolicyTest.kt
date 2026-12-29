package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test
import java.time.ZoneId

class AccessiblePaletteAndPersonalWidgetPolicyTest{
    @Test fun accessibleSolidTextAndFocusContrast(){
        assertNull(AccessiblePalettePolicy.palette(AccessiblePalettePolicy.Mode.ORIGINAL,false))
        AccessiblePalettePolicy.Mode.entries.filter{it!=AccessiblePalettePolicy.Mode.ORIGINAL}.forEach{mode->
            listOf(false,true).forEach{light->
                val p=AccessiblePalettePolicy.palette(mode,light)!!
                assertTrue(ThemeContrastPolicy.evaluate(p.panel,p.ink,p.base).ratio>=4.5)
                assertTrue(ThemeContrastPolicy.evaluate(p.panel,p.muted,p.base).ratio>=4.5)
                assertTrue(ThemeContrastPolicy.evaluate(p.panel,p.focus,p.base).ratio>=3.0)
                assertTrue(p.rails.all{ThemeContrastPolicy.evaluate(it,p.ink,p.base).ratio>=4.5})
                assertEquals(10,p.rails.size)
            }
        }
    }
    @Test fun notesChecklistsAndCountdownsValidate(){
        val id="0123456789abcdef0123456789abcdef"
        val note=PersonalInfoWidgetPolicy.Card(id,"Alışveriş",PersonalInfoWidgetPolicy.Kind.NOTE,"Ekmek")
        assertTrue(note.valid())
        val list=note.copy(kind=PersonalInfoWidgetPolicy.Kind.CHECKLIST,body="Bir\nİki",checked=setOf(1))
        assertTrue(list.valid())
        assertFalse(list.copy(checked=setOf(2)).valid())
        assertFalse(list.copy(body=(1..7).joinToString("\n")).valid())
        val zone=ZoneId.of("UTC")
        val target=PersonalInfoWidgetPolicy.parseTarget("2030-03-20 12:30",zone)!!
        assertEquals("2030-03-20 12:30",PersonalInfoWidgetPolicy.targetText(target,zone))
        assertNull(PersonalInfoWidgetPolicy.parseTarget("2030-02-30 12:30",zone))
        val countdown=note.copy(kind=PersonalInfoWidgetPolicy.Kind.COUNTDOWN,targetMs=target)
        assertTrue(countdown.valid())
        assertEquals("Süre doldu",PersonalInfoWidgetPolicy.remaining(target,target))
        assertEquals("0 gün · 1 sa · 0 dk",PersonalInfoWidgetPolicy.remaining(target,target-3600000))
        assertFalse(PersonalInfoWidgetPolicy.changed(listOf(note),listOf(note,note)))
    }
}
