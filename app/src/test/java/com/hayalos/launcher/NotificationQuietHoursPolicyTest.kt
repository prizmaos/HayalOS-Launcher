package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test

class NotificationQuietHoursPolicyTest{
    @Test fun daytimeAndMidnightBoundaries(){
        val day=NotificationQuietHoursPolicy.Window(true,600,720)
        assertFalse(NotificationQuietHoursPolicy.active(day,599))
        assertTrue(NotificationQuietHoursPolicy.active(day,600))
        assertFalse(NotificationQuietHoursPolicy.active(day,720))
        val night=NotificationQuietHoursPolicy.Window(true,1320,420)
        assertTrue(NotificationQuietHoursPolicy.active(night,0))
        assertTrue(NotificationQuietHoursPolicy.active(night,1439))
        assertFalse(NotificationQuietHoursPolicy.active(night,420))
        assertFalse(NotificationQuietHoursPolicy.active(night,1319))
    }
    @Test fun disabledOrInvalidNeverMutesAndRoundTrip(){
        val window=NotificationQuietHoursPolicy.Window(true,1320,420)
        assertFalse(NotificationQuietHoursPolicy.active(window.copy(enabled=false),0))
        assertFalse(NotificationQuietHoursPolicy.active(window.copy(end=1320),1320))
        assertFalse(NotificationQuietHoursPolicy.active(window,-1))
        assertEquals(window,NotificationQuietHoursPolicy.decode(NotificationQuietHoursPolicy.encode(window)))
        assertEquals(NotificationQuietHoursPolicy.Window(),NotificationQuietHoursPolicy.decode("true,9999,0"))
    }
    @Test fun strictTimeEntryAndFormatting(){
        assertEquals(5,NotificationQuietHoursPolicy.parseMinute("00:05"))
        assertEquals(1439,NotificationQuietHoursPolicy.parseMinute("23:59"))
        assertEquals("07:05",NotificationQuietHoursPolicy.label(425))
        assertNull(NotificationQuietHoursPolicy.parseMinute("24:00"))
        assertNull(NotificationQuietHoursPolicy.parseMinute("7:5"))
    }
}
