package com.android.calendar.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ws.xsoh.etar.lunar.LunarHoliday
import ws.xsoh.etar.lunar.VietnameseLunarCalendar
import java.util.Calendar

class WidgetLunarModelTest {

    @Test
    fun monthWidgetModel_mapsCurrentAndOverflowCellsToExactVietnameseLunarDates() {
        // February 2026 (Monday first day of week):
        // Feb 17, 2026 is Mùng 1 Tết Bính Ngọ (1/1/2026 lunar).
        // Feb 16, 2026 is Giao Thừa (29/12/2025 lunar).
        // Overflow cell March 1, 2026 is 13/1/2026 lunar.
        val model = MonthAppWidgetModel.buildFromCalendar(
            2026, Calendar.FEBRUARY,
            2026, Calendar.FEBRUARY, 17,
            Calendar.MONDAY,
            null
        )

        assertTrue("Grid size must be a multiple of 7", model.mCells.size % 7 == 0)

        val tetCell = model.mCells.first { it.isCurrentMonth && it.dayNumber == 17 }
        assertTrue(tetCell.isToday)
        val tetLunar = VietnameseLunarCalendar.fromJulianDay(tetCell.julianDay)
        assertEquals(1, tetLunar.lunarDay)
        assertEquals(1, tetLunar.lunarMonth)
        assertEquals("1/1", tetLunar.shortLabel)
        assertEquals("Bính Ngọ", tetLunar.yearCanChi)
        assertEquals(LunarHoliday.TET_DAY_1, tetLunar.holiday)

        val eveCell = model.mCells.first { it.isCurrentMonth && it.dayNumber == 16 }
        val eveLunar = VietnameseLunarCalendar.fromJulianDay(eveCell.julianDay)
        assertEquals(29, eveLunar.lunarDay)
        assertEquals(12, eveLunar.lunarMonth)
        assertEquals(LunarHoliday.TET_EVE, eveLunar.holiday)

        // Verify leading overflow cell (Jan 26, 2026 -> 8/12/2025 lunar)
        val firstOverflowCell = model.mCells.first()
        assertEquals(false, firstOverflowCell.isCurrentMonth)
        val firstOverflowLunar = VietnameseLunarCalendar.fromJulianDay(firstOverflowCell.julianDay)
        assertEquals(8, firstOverflowLunar.lunarDay)
        assertEquals(12, firstOverflowLunar.lunarMonth)
    }

    @Test
    fun weekWidgetModel_mapsAllSevenDaysToExactVietnameseLunarDates() {
        // Week containing Feb 17, 2026 (Monday Feb 16 .. Sunday Feb 22)
        val model = WeekAppWidgetModel.buildWeek(
            2026, Calendar.FEBRUARY, 17,
            Calendar.MONDAY
        )

        assertEquals(7, model.mDays.size)

        // Monday Feb 16 -> 29/12 Ất Tỵ
        val monLunar = VietnameseLunarCalendar.fromJulianDay(model.mDays[0].julianDay)
        assertEquals(29, monLunar.lunarDay)
        assertEquals(12, monLunar.lunarMonth)

        // Tuesday Feb 17 -> 1/1 Bính Ngọ (Mùng 1 Tết)
        val tueLunar = VietnameseLunarCalendar.fromJulianDay(model.mDays[1].julianDay)
        assertEquals(1, tueLunar.lunarDay)
        assertEquals(1, tueLunar.lunarMonth)
        assertEquals("1/1", tueLunar.shortLabel)
        assertTrue(tueLunar.isSpecialDay)
    }

    @Test
    fun gridWidgetEventLimit_neverNegativeWhenLunarRowReserved() {
        val density = 3.0f
        // Compact 4x4 widget cell height (~44dp)
        val compactCellPx = (44 * density).toInt()
        val withLunar = BaseGridWidgetProvider.calculateMaxVisibleEvents(
            compactCellPx, density,
            /* dayNumberHeightDp + lunarRowHeightDp */ 31,
            /* eventRowHeightDp */ 12,
            /* overflowHeightDp */ 11,
            /* maxSlots */ 3
        )
        assertEquals(1, withLunar[0])
        assertEquals(0, withLunar[1])

        // Very small cell height (~24dp) must clamp safely to 0
        val tinyCellPx = (24 * density).toInt()
        val tinyLimits = BaseGridWidgetProvider.calculateMaxVisibleEvents(
            tinyCellPx, density, 31, 12, 11, 3
        )
        assertEquals(0, tinyLimits[0])
        assertEquals(0, tinyLimits[1])
    }
}
