package ws.xsoh.etar.lunar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests verifying traditional Vietnamese almanac computations in [VietnameseLunarDetails]:
 * - Reference screenshot dates (09/12/2026 and 05/01/2027)
 * - 24 Solar Terms (Tiết khí)
 * - 60 Ngũ hành Nạp âm (Mệnh ngày)
 * - Ngày Hoàng Đạo / Hắc Đạo & 6 Giờ Hoàng Đạo
 * - Safe Lunar -> Solar conversion skipping missing day 30 or non-existent leap months
 * - Year boundary support (938..2999)
 * - Fixed Vietnamese Holidays list sorting and accuracy
 */
class VietnameseLunarDetailsTest {

    @Test
    fun verifyDec09_2026_matchesReferenceScreenshot() {
        val jd = VietnameseLunarEngine.jdFromDate(9, 12, 2026)
        val details = VietnameseLunarDetails.fromJulianDay(jd)

        assertEquals(1, details.lunarDate.lunarDay)
        assertEquals(11, details.lunarDate.lunarMonth)
        assertEquals(2026, details.lunarDate.lunarYear)
        assertFalse(details.lunarDate.isLeapMonth)
        assertEquals(30, details.lunarMonthLength)
        assertEquals("Tháng M.Một (Đ)", details.formattedMonthWithSize)

        assertEquals("Bính Ngọ", details.lunarDate.yearCanChi)
        assertEquals("Canh Tý", details.lunarDate.monthCanChi)
        assertEquals("Đinh Tỵ", details.lunarDate.dayCanChi)
        assertEquals("Canh Tý", details.gioChinhTyCanChi)
        assertEquals("Đại tuyết", details.solarTerm)

        val expectedHours = listOf("Sửu 1-3", "Thìn 7-9", "Ngọ 11-13", "Mùi 13-15", "Tuất 19-21", "Hợi 21-23")
        assertEquals(expectedHours, details.auspiciousHours.map { it.compactLabel })
    }

    @Test
    fun verifyJan05_2027_matchesReferenceDayDetailScreenshot() {
        val jd = VietnameseLunarEngine.jdFromDate(5, 1, 2027)
        val details = VietnameseLunarDetails.fromJulianDay(jd)

        assertEquals(28, details.lunarDate.lunarDay)
        assertEquals(11, details.lunarDate.lunarMonth)
        assertEquals(2026, details.lunarDate.lunarYear)
        assertEquals("Tháng M.Một (Đ)", details.formattedMonthWithSize)

        assertEquals("Bính Ngọ", details.lunarDate.yearCanChi)
        assertEquals("Canh Tý", details.lunarDate.monthCanChi)
        assertEquals("Giáp Thân", details.lunarDate.dayCanChi)
        assertEquals("Giáp Tý", details.gioChinhTyCanChi)

        assertTrue(details.isAuspiciousDay)
        assertEquals("Ngày Hoàng Đạo", details.dayQualityLabel)
        assertEquals("Nước trong khe (Thủy)", details.dayElement)
        assertEquals("Tiểu hàn", details.solarTerm)

        val expectedDetailedHours = listOf(
            "Tý (23-1)", "Sửu (1-3)", "Thìn (7-9)",
            "Tỵ (9-11)", "Mùi (13-15)", "Tuất (19-21)"
        )
        assertEquals(expectedDetailedHours, details.auspiciousHours.map { it.detailedLabel })
    }

    @Test
    fun verifySafeLunarToSolarHandlesMissingDay30AndLeapMonth() {
        // 2025 has a leap month 6 (Tháng 6 Nhuận)
        assertEquals(6, VietnameseLunarEngine.getLeapMonth(2025))
        val validLeap = VietnameseLunarDetails.convertLunarToSolarOrNull(2025, 6, 15, true)
        assertNotNull(validLeap)

        // 2026 has NO leap month -> requesting leap month 6 must return null
        assertEquals(0, VietnameseLunarEngine.getLeapMonth(2026))
        val invalidLeap = VietnameseLunarDetails.convertLunarToSolarOrNull(2026, 6, 15, true)
        assertNull(invalidLeap)

        // Find a 29-day lunar month in 2026 and verify day 30 returns null (no silent spill to day 1)
        var foundShortMonth = false
        for (m in 1..12) {
            val len = VietnameseLunarDetails.getLunarMonthLength(2026, m, false)
            if (len == 29) {
                foundShortMonth = true
                assertNotNull(VietnameseLunarDetails.convertLunarToSolarOrNull(2026, m, 29, false))
                assertNull(VietnameseLunarDetails.convertLunarToSolarOrNull(2026, m, 30, false))
                break
            }
        }
        assertTrue("Expected at least one 29-day lunar month in 2026", foundShortMonth)
    }

    @Test
    fun verifyWideYearRange938To2999() {
        val jd938 = VietnameseLunarEngine.jdFromDate(1, 1, 938)
        val details938 = VietnameseLunarDetails.fromJulianDay(jd938)
        assertTrue(details938.solarTerm.isNotBlank())
        assertEquals(6, details938.auspiciousHours.size)

        val jd2999 = VietnameseLunarEngine.jdFromDate(31, 12, 2999)
        val details2999 = VietnameseLunarDetails.fromJulianDay(jd2999)
        assertTrue(details2999.dayElement.isNotBlank())
        assertEquals(6, details2999.auspiciousHours.size)
    }

    @Test
    fun verifyFixedHolidays2027SortedAndContainsTetAndNationalDay() {
        val holidays = VietnameseLunarDetails.getFixedHolidaysForYear(2027)
        assertTrue(holidays.size >= 20)

        // Verify strictly chronological order
        for (i in 1 until holidays.size) {
            assertTrue(holidays[i].julianDay >= holidays[i - 1].julianDay)
        }

        // Tết Nguyên Đán 2027 (Mùng 1 Tết Đinh Mùi) = 06/02/2027
        val tet1 = holidays.firstOrNull { it.name.contains("Mùng 1") }
        assertNotNull(tet1)
        assertEquals(2027, tet1!!.solarYear)
        assertEquals(2, tet1.solarMonth)
        assertEquals(6, tet1.solarDay)

        // Quốc khánh 02/09/2027
        val nationalDay = holidays.firstOrNull { it.name.contains("Quốc khánh") }
        assertNotNull(nationalDay)
        assertEquals(9, nationalDay!!.solarMonth)
        assertEquals(2, nationalDay.solarDay)
    }

    @Test
    fun verifyCurrentHourChiLabels() {
        assertEquals("Giờ Tý", VietnameseLunarDetails.getCurrentHourChiLabel(0))
        assertEquals("Giờ Tý", VietnameseLunarDetails.getCurrentHourChiLabel(23))
        assertEquals("Giờ Sửu", VietnameseLunarDetails.getCurrentHourChiLabel(1))
        assertEquals("Giờ Ngọ", VietnameseLunarDetails.getCurrentHourChiLabel(12))
        assertEquals("Giờ Dậu", VietnameseLunarDetails.getCurrentHourChiLabel(18))
    }
}
