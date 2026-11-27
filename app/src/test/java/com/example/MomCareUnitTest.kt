package com.example

import com.example.data.model.AncProfile
import com.example.data.model.DateUtils
import com.example.data.model.MedicineSchedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

class MomCareUnitTest {

    @Test
    fun `anc remaining days matches esp32 today and tomorrow logic`() {
        val todayCal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 1, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val ancProfile = AncProfile(ancDay = 1L, ancMonth = 12L, ancYear = 2026L)
        assertEquals(0L, ancProfile.daysUntilAnc(todayCal.timeInMillis))

        val dayBeforeCal = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 30, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        assertEquals(1L, ancProfile.daysUntilAnc(dayBeforeCal.timeInMillis))
    }

    @Test
    fun `edd and pregnancy week calculation from lmp`() {
        val lmp = Calendar.getInstance().apply {
            set(2026, Calendar.JUNE, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val edd = DateUtils.calculateEddFromLmp(lmp)
        assertEquals(lmp + 280L * 24L * 60L * 60L * 1000L, edd)

        val tenWeeksLater = lmp + (73L * 24L * 60L * 60L * 1000L)
        val anc = AncProfile(lmpTimestampMs = lmp, eddTimestampMs = edd)
        val weekDay = anc.pregnancyWeekAndDay(tenWeeksLater)
        assertNotNull(weekDay)
        assertEquals(10 to 3, weekDay)
        assertNull(AncProfile(lmpTimestampMs = 0L).pregnancyWeekAndDay(tenWeeksLater))
    }

    @Test
    fun `medicine schedule formats 24h and 12h time accurately`() {
        val morning = MedicineSchedule(slotNumber = 1, hour = 8, minute = 5)
        val afternoon = MedicineSchedule(slotNumber = 2, hour = 14, minute = 30)
        val midnight = MedicineSchedule(slotNumber = 3, hour = 0, minute = 0)

        assertEquals("08:05", morning.formattedTime())
        assertEquals("08:05 AM", morning.formattedTime12h())
        assertEquals("02:30 PM", afternoon.formattedTime12h())
        assertEquals("12:00 AM", midnight.formattedTime12h())
    }
}
