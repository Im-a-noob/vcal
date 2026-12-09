package ws.xsoh.etar.lunar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Calendar
import java.util.GregorianCalendar

/**
 * Comprehensive unit test suite verifying Hồ Ngọc Đức's astronomical Vietnamese Lunar Calendar
 * engine (UTC+7 Hanoi), including:
 * - Tết Nguyên Đán across multiple years & Giao Thừa (29 and 30 Tết)
 * - Leap months (including 2020, 2023, 2025, 2028, 2031, 2033)
 * - Vietnam (UTC+7) vs China (UTC+8) divergence dates (1985, 2007, 2030, 2033)
 * - Vietnamese Lunar Holidays & Can Chi (Year, Month, Day)
 * - Display formatting (short cell labels, leap markers, full Vietnamese/English strings)
 * - 10-year continuous round-trip Solar <-> Lunar invariance & cache behavior
 */
class VietnameseLunarEngineTest {

    @Before
    fun setUp() {
        VietnameseLunarCalendar.clearCache()
    }

    @Test
    fun testEpochJulianDayMatchesAndroidAndEtar() {
        assertEquals(
            VietnameseLunarEngine.EPOCH_JULIAN_DAY,
            VietnameseLunarEngine.jdFromDate(1, 1, 1970)
        )
        val solar = VietnameseLunarEngine.jdToDate(2440588)
        assertEquals(VietnameseLunarEngine.SolarDate(1970, 1, 1), solar)
    }

    @Test
    fun testTetNguyenDanAcrossYears() {
        data class TetCase(
            val solarYear: Int,
            val solarMonth: Int,
            val solarDay: Int,
            val expectedYearCanChi: String
        )

        val tetCases = listOf(
            TetCase(2019, 2, 5, "Kỷ Hợi"),
            TetCase(2020, 1, 25, "Canh Tý"),
            TetCase(2021, 2, 12, "Tân Sửu"),
            TetCase(2022, 2, 1, "Nhâm Dần"),
            TetCase(2023, 1, 22, "Quý Mão"),
            TetCase(2024, 2, 10, "Giáp Thìn"),
            TetCase(2025, 1, 29, "Ất Tỵ"),
            TetCase(2026, 2, 17, "Bính Ngọ"),
            TetCase(2027, 2, 6, "Đinh Mùi"),
            TetCase(2028, 1, 26, "Mậu Thân"),
            TetCase(2029, 2, 13, "Kỷ Dậu"),
            TetCase(2030, 2, 2, "Canh Tuất"),   // Vietnam UTC+7 is Feb 2 (China UTC+8 is Feb 3!)
            TetCase(2031, 1, 23, "Tân Hợi"),
            TetCase(2032, 2, 11, "Nhâm Tý"),
            TetCase(2033, 1, 31, "Quý Sửu"),
            TetCase(2034, 2, 19, "Giáp Dần")
        )

        for (tc in tetCases) {
            val lunar = VietnameseLunarEngine.convertSolarToLunar(
                tc.solarYear, tc.solarMonth, tc.solarDay
            )
            assertEquals("Lunar year for ${tc.solarYear}", tc.solarYear, lunar.lunarYear)
            assertEquals("Lunar month for ${tc.solarYear}", 1, lunar.lunarMonth)
            assertEquals("Lunar day for ${tc.solarYear}", 1, lunar.lunarDay)
            assertFalse("Tết cannot be leap month (${tc.solarYear})", lunar.isLeapMonth)
            assertEquals("Can Chi for ${tc.solarYear}", tc.expectedYearCanChi, lunar.yearCanChi)
            assertEquals("Holiday for ${tc.solarYear}", LunarHoliday.TET_DAY_1, lunar.holiday)
            assertEquals("1/1", lunar.shortLabel)
        }
    }

    @Test
    fun testGiaoThuaTransitions_Both29And30DayChapMonths() {
        // 2024: Month 12 of Quý Mão has 30 days -> Feb 9, 2024 is 30/12 (Giao Thừa)
        val eve2024 = VietnameseLunarEngine.convertSolarToLunar(2024, 2, 9)
        assertEquals(2023, eve2024.lunarYear)
        assertEquals(12, eve2024.lunarMonth)
        assertEquals(30, eve2024.lunarDay)
        assertEquals(LunarHoliday.TET_EVE, eve2024.holiday)

        // 2025: Month 12 of Giáp Thìn has 29 days (no 30 Tết) -> Jan 28, 2025 is 29/12 (Giao Thừa)
        val eve2025 = VietnameseLunarEngine.convertSolarToLunar(2025, 1, 28)
        assertEquals(2024, eve2025.lunarYear)
        assertEquals(12, eve2025.lunarMonth)
        assertEquals(29, eve2025.lunarDay)
        assertEquals(LunarHoliday.TET_EVE, eve2025.holiday)

        // Next day is Mùng 1 Tết Ất Tỵ
        val tet2025 = VietnameseLunarEngine.convertSolarToLunar(2025, 1, 29)
        assertEquals(2025, tet2025.lunarYear)
        assertEquals(1, tet2025.lunarMonth)
        assertEquals(1, tet2025.lunarDay)
        assertEquals(LunarHoliday.TET_DAY_1, tet2025.holiday)

        // 2026: Month 12 of Ất Tỵ also has 29 days -> Feb 16, 2026 is 29/12 (Giao Thừa)
        val eve2026 = VietnameseLunarEngine.convertSolarToLunar(2026, 2, 16)
        assertEquals(2025, eve2026.lunarYear)
        assertEquals(12, eve2026.lunarMonth)
        assertEquals(29, eve2026.lunarDay)
        assertEquals(LunarHoliday.TET_EVE, eve2026.holiday)
    }

    @Test
    fun testVietnamUtc7VsChinaUtc8DivergenceDates() {
        // 1) 2030 Tết Nguyên Đán: New Moon is 2030-02-02 16:07 UTC = 23:07 UTC+7 (VN) vs 00:07 Feb 3 UTC+8 (CN)
        val vn2030Feb2 = VietnameseLunarEngine.convertSolarToLunar(
            2030, 2, 2, VietnameseLunarEngine.TIME_ZONE_VIETNAM
        )
        val cn2030Feb2 = VietnameseLunarEngine.convertSolarToLunar(
            2030, 2, 2, VietnameseLunarEngine.TIME_ZONE_CHINA
        )
        assertEquals(2030, vn2030Feb2.lunarYear)
        assertEquals(1, vn2030Feb2.lunarMonth)
        assertEquals(1, vn2030Feb2.lunarDay)
        assertEquals(2029, cn2030Feb2.lunarYear)
        assertEquals(12, cn2030Feb2.lunarMonth)
        assertEquals(30, cn2030Feb2.lunarDay)

        // 2) 2007 Tết Nguyên Đán: VN UTC+7 is Feb 17, China UTC+8 is Feb 18
        val vn2007Feb17 = VietnameseLunarEngine.convertSolarToLunar(
            2007, 2, 17, VietnameseLunarEngine.TIME_ZONE_VIETNAM
        )
        val cn2007Feb17 = VietnameseLunarEngine.convertSolarToLunar(
            2007, 2, 17, VietnameseLunarEngine.TIME_ZONE_CHINA
        )
        assertEquals(1, vn2007Feb17.lunarMonth)
        assertEquals(1, vn2007Feb17.lunarDay)
        assertEquals(12, cn2007Feb17.lunarMonth)
        assertEquals(30, cn2007Feb17.lunarDay)

        // 3) 1985 famous 1-month Tết divergence: VN = Jan 21, 1985 vs China = Feb 20, 1985
        val vn1985Jan21 = VietnameseLunarEngine.convertSolarToLunar(
            1985, 1, 21, VietnameseLunarEngine.TIME_ZONE_VIETNAM
        )
        val cn1985Jan21 = VietnameseLunarEngine.convertSolarToLunar(
            1985, 1, 21, VietnameseLunarEngine.TIME_ZONE_CHINA
        )
        assertEquals(1985, vn1985Jan21.lunarYear)
        assertEquals(1, vn1985Jan21.lunarMonth)
        assertEquals(1, vn1985Jan21.lunarDay)
        assertEquals(1984, cn1985Jan21.lunarYear)
        assertEquals(12, cn1985Jan21.lunarMonth)
        assertEquals(1, cn1985Jan21.lunarDay)

        // 4) 2033 famous "2033 problem" rare Leap Month 11 (tháng 11 nhuận):
        // 2033-12-21 is 30/11 Quý Sửu, and 2033-12-22 starts Leap Month 11 (1/11N).
        assertEquals(11, VietnameseLunarEngine.getLeapMonth(2033, VietnameseLunarEngine.TIME_ZONE_VIETNAM))
        val vn2033Dec21 = VietnameseLunarEngine.convertSolarToLunar(
            2033, 12, 21, VietnameseLunarEngine.TIME_ZONE_VIETNAM
        )
        assertEquals(2033, vn2033Dec21.lunarYear)
        assertEquals(11, vn2033Dec21.lunarMonth)
        assertEquals(30, vn2033Dec21.lunarDay)
        assertFalse(vn2033Dec21.isLeapMonth)

        val vn2033Dec22 = VietnameseLunarEngine.convertSolarToLunar(
            2033, 12, 22, VietnameseLunarEngine.TIME_ZONE_VIETNAM
        )
        assertEquals(2033, vn2033Dec22.lunarYear)
        assertEquals(11, vn2033Dec22.lunarMonth)
        assertEquals(1, vn2033Dec22.lunarDay)
        assertTrue("2033-12-22 must be 1/11N (Leap Month 11) in Vietnam UTC+7", vn2033Dec22.isLeapMonth)
        assertEquals("1/11N", vn2033Dec22.shortLabel)
    }

    @Test
    fun testLeapMonthsAndLabels() {
        // 2020: Leap Month 4 (1/4N = 2020-05-23)
        assertEquals(4, VietnameseLunarEngine.getLeapMonth(2020))
        val leap2020 = VietnameseLunarEngine.convertSolarToLunar(2020, 5, 23)
        assertEquals(2020, leap2020.lunarYear)
        assertEquals(4, leap2020.lunarMonth)
        assertEquals(1, leap2020.lunarDay)
        assertTrue(leap2020.isLeapMonth)
        assertEquals("1/4N", leap2020.shortLabel)

        // 15/4N 2020 must NOT trigger Vesak holiday (only regular 15/4 does)
        val fullMoonLeap4 = VietnameseLunarEngine.convertSolarToLunar(2020, 6, 6)
        assertEquals(4, fullMoonLeap4.lunarMonth)
        assertEquals(15, fullMoonLeap4.lunarDay)
        assertTrue(fullMoonLeap4.isLeapMonth)
        assertTrue(fullMoonLeap4.isFullMoonDay)
        assertNull("Holidays must not trigger in leap months", fullMoonLeap4.holiday)

        // 2023: Leap Month 2 (1/2N = 2023-03-22)
        assertEquals(2, VietnameseLunarEngine.getLeapMonth(2023))
        val leap2023 = VietnameseLunarEngine.convertSolarToLunar(2023, 3, 22)
        assertEquals(2, leap2023.lunarMonth)
        assertEquals(1, leap2023.lunarDay)
        assertTrue(leap2023.isLeapMonth)
        assertEquals("1/2N", leap2023.shortLabel)

        // 2025: Leap Month 6 (1/6N = 2025-07-25)
        assertEquals(6, VietnameseLunarEngine.getLeapMonth(2025))
        val leap2025 = VietnameseLunarEngine.convertSolarToLunar(2025, 7, 25)
        assertEquals(6, leap2025.lunarMonth)
        assertEquals(1, leap2025.lunarDay)
        assertTrue(leap2025.isLeapMonth)
        assertEquals("1/6N", leap2025.shortLabel)

        // Non-leap years return 0
        assertEquals(0, VietnameseLunarEngine.getLeapMonth(2024))
        assertEquals(0, VietnameseLunarEngine.getLeapMonth(2026))

        // 2028: Leap Month 5
        assertEquals(5, VietnameseLunarEngine.getLeapMonth(2028))
        // 2031: Leap Month 3
        assertEquals(3, VietnameseLunarEngine.getLeapMonth(2031))
    }

    @Test
    fun testCanChiYearMonthDay() {
        // 2024-02-10: Mùng 1 Tết Giáp Thìn -> Năm Giáp Thìn, Tháng Bính Dần, Ngày Giáp Thìn
        val tet2024 = VietnameseLunarEngine.convertSolarToLunar(2024, 2, 10)
        assertEquals("Giáp Thìn", tet2024.yearCanChi)
        assertEquals("Bính Dần", tet2024.monthCanChi)
        assertEquals("Giáp Thìn", tet2024.dayCanChi)

        // 2025-01-29: Mùng 1 Tết Ất Tỵ -> Năm Ất Tỵ, Tháng Mậu Dần, Ngày Mậu Tuất
        val tet2025 = VietnameseLunarEngine.convertSolarToLunar(2025, 1, 29)
        assertEquals("Ất Tỵ", tet2025.yearCanChi)
        assertEquals("Mậu Dần", tet2025.monthCanChi)
        assertEquals("Mậu Tuất", tet2025.dayCanChi)

        // 2026-09-25: Trung Thu 15/8 Bính Ngọ -> Năm Bính Ngọ, Tháng Đinh Dậu
        val midAutumn2026 = VietnameseLunarEngine.convertSolarToLunar(2026, 9, 25)
        assertEquals(2026, midAutumn2026.lunarYear)
        assertEquals(8, midAutumn2026.lunarMonth)
        assertEquals(15, midAutumn2026.lunarDay)
        assertEquals("Bính Ngọ", midAutumn2026.yearCanChi)
        assertEquals("Đinh Dậu", midAutumn2026.monthCanChi)
        assertEquals(LunarHoliday.MID_AUTUMN, midAutumn2026.holiday)
        assertEquals("15", midAutumn2026.shortLabel)
        assertEquals(
            "15/8 Âm lịch (Bính Ngọ) • Tết Trung Thu",
            midAutumn2026.formatFull(isVietnamese = true, includeCanChi = true, includeHoliday = true)
        )
        assertEquals(
            "15/8 Âm lịch (Bính Ngọ)",
            midAutumn2026.formatFull(isVietnamese = true, includeCanChi = true, includeHoliday = false)
        )
    }

    @Test
    fun testAllVietnameseLunarHolidaysIn2026() {
        val expectations = listOf(
            Triple(1, 1, LunarHoliday.TET_DAY_1),
            Triple(1, 2, LunarHoliday.TET_DAY_2),
            Triple(1, 3, LunarHoliday.TET_DAY_3),
            Triple(1, 15, LunarHoliday.LANTERN_FESTIVAL),
            Triple(3, 10, LunarHoliday.HUNG_KINGS),
            Triple(4, 15, LunarHoliday.VESAK),
            Triple(5, 5, LunarHoliday.DOAN_NGO),
            Triple(7, 15, LunarHoliday.VU_LAN),
            Triple(8, 15, LunarHoliday.MID_AUTUMN),
            Triple(12, 23, LunarHoliday.KITCHEN_GODS)
        )

        for ((lunarMonth, lunarDay, expectedHoliday) in expectations) {
            val solar = VietnameseLunarEngine.convertLunarToSolar(2026, lunarMonth, lunarDay, false)
            val roundTrip = VietnameseLunarEngine.convertSolarToLunar(solar.year, solar.month, solar.day)
            assertEquals("Month mismatch for $expectedHoliday", lunarMonth, roundTrip.lunarMonth)
            assertEquals("Day mismatch for $expectedHoliday", lunarDay, roundTrip.lunarDay)
            assertEquals("Holiday mismatch for $lunarDay/$lunarMonth", expectedHoliday, roundTrip.holiday)
            assertNotNull(roundTrip.holiday?.getDisplayName(true))
            assertNotNull(roundTrip.holiday?.getDisplayName(false))
        }
    }

    @Test
    fun testFormattingHelpers() {
        // 2026-12-09 -> Check lunar conversion & compact widget format
        val dec9 = VietnameseLunarEngine.convertSolarToLunar(2026, 12, 9)
        assertEquals(2026, dec9.lunarYear)
        assertEquals(11, dec9.lunarMonth)
        assertEquals(1, dec9.lunarDay)
        assertTrue(dec9.isFirstDayOfMonth)
        assertTrue(dec9.isSpecialDay)
        assertEquals("1/11", dec9.shortLabel)
        assertEquals("1/11 ÂL", dec9.formatCompactLabel(isVietnamese = true))
        assertEquals("1/11 Lunar", dec9.formatCompactLabel(isVietnamese = false))

        // Regular day
        val dec10 = VietnameseLunarEngine.convertSolarToLunar(2026, 12, 10)
        assertEquals("2", dec10.shortLabel)
        assertEquals("2/11", dec10.dayMonthLabel)
        assertFalse(dec10.isSpecialDay)
    }

    @Test
    fun testTenYearContinuousRoundTripInvariance() {
        val startJd = VietnameseLunarEngine.jdFromDate(1, 1, 2020)
        val endJd = VietnameseLunarEngine.jdFromDate(31, 12, 2030)

        var prevLunarDay = -1
        for (jd in startJd..endJd) {
            val solar = VietnameseLunarEngine.jdToDate(jd)
            assertEquals(jd, VietnameseLunarEngine.jdFromDate(solar.day, solar.month, solar.year))

            val lunar = VietnameseLunarEngine.convertSolarToLunar(solar.year, solar.month, solar.day)
            assertTrue("Lunar day must be 1..30, got ${lunar.lunarDay}", lunar.lunarDay in 1..30)
            assertTrue("Lunar month must be 1..12, got ${lunar.lunarMonth}", lunar.lunarMonth in 1..12)

            // Verify day continuity: either +1 or reset to 1 after day 29 or 30
            if (prevLunarDay != -1) {
                val validStep = (lunar.lunarDay == prevLunarDay + 1) ||
                    (lunar.lunarDay == 1 && (prevLunarDay == 29 || prevLunarDay == 30))
                assertTrue(
                    "Invalid lunar day step from $prevLunarDay to ${lunar.lunarDay} on $solar",
                    validStep
                )
            }
            prevLunarDay = lunar.lunarDay

            // Verify inverse lunar -> solar matches original solar date
            val backToSolar = VietnameseLunarEngine.convertLunarToSolar(
                lunar.lunarYear, lunar.lunarMonth, lunar.lunarDay, lunar.isLeapMonth
            )
            assertEquals("Round-trip mismatch on $solar -> $lunar", solar, backToSolar)
        }
    }

    @Test
    fun testCalendarCacheAndConvenienceApis() {
        val fromSolar = VietnameseLunarCalendar.fromSolar(2026, 2, 17)
        val fromZeroBased = VietnameseLunarCalendar.fromSolarZeroBasedMonth(2026, Calendar.FEBRUARY, 17)
        val fromJd = VietnameseLunarCalendar.fromJulianDay(fromSolar.julianDay)
        val cal = GregorianCalendar(2026, Calendar.FEBRUARY, 17)
        val fromCal = VietnameseLunarCalendar.fromCalendar(cal)

        // All cached lookups return the exact same object reference (zero allocations on cache hit)
        assertSame(fromSolar, fromZeroBased)
        assertSame(fromSolar, fromJd)
        assertSame(fromSolar, fromCal)

        val feb2026 = VietnameseLunarCalendar.getMonth(2026, 2)
        assertEquals(28, feb2026.size)
        assertSame(fromSolar, feb2026[16]) // 0-indexed day 17

        assertTrue(VietnameseLunarCalendar.monthCacheSize() >= 1)
        assertTrue(VietnameseLunarCalendar.dayCacheSize() >= 28)

        VietnameseLunarCalendar.clearCache()
        assertEquals(0, VietnameseLunarCalendar.monthCacheSize())
        assertEquals(0, VietnameseLunarCalendar.dayCacheSize())
    }
}
