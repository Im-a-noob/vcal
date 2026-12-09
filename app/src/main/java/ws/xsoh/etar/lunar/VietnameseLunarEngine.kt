package ws.xsoh.etar.lunar

import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

/**
 * Pure astronomical implementation of the Vietnamese Lunar Calendar algorithm
 * by Hồ Ngọc Đức, derived from Jean Meeus's "Astronomical Algorithms" (1998).
 *
 * Uses **UTC+7 (Hanoi, 105°E meridian)** by default per the official Vietnamese calendar
 * standard (distinct from the Chinese calendar at UTC+8 / 120°E).
 *
 * Completely offline with zero external library dependencies.
 */
object VietnameseLunarEngine {

    /** Official Vietnamese standard time zone: UTC+7 (Hanoi, 105°E). */
    const val TIME_ZONE_VIETNAM: Double = 7.0

    /** Chinese standard time zone: UTC+8 (Beijing, 120°E) — exposed for comparison tests only. */
    const val TIME_ZONE_CHINA: Double = 8.0

    /** Julian Day Number for 1970-01-01 (matches Android/Etar Time.EPOCH_JULIAN_DAY). */
    const val EPOCH_JULIAN_DAY: Int = 2440588

    private const val SYNODIC_MONTH = 29.530588853
    private const val NEW_MOON_1900_JDN = 2415021.076998695

    private val CAN = arrayOf(
        "Giáp", "Ất", "Bính", "Đinh", "Mậu",
        "Kỷ", "Canh", "Tân", "Nhâm", "Quý"
    )

    private val CHI = arrayOf(
        "Tý", "Sửu", "Dần", "Mão", "Thìn", "Tỵ",
        "Ngọ", "Mùi", "Thân", "Dậu", "Tuất", "Hợi"
    )

    /** Simple Gregorian / Julian solar date triple. */
    data class SolarDate(val year: Int, val month: Int, val day: Int)

    /** Raw astronomical conversion result without holiday/Can Chi decoration. */
    data class RawLunarDate(
        val year: Int,
        val month: Int,
        val day: Int,
        val isLeapMonth: Boolean,
        val julianDay: Int
    )

    /**
     * Computes the integral Julian Day Number for a given calendar date.
     * Supports Gregorian dates after Oct 15, 1582 and Julian dates before.
     *
     * @param day Day of month (1..31)
     * @param month Month of year (1..12)
     * @param year Calendar year
     */
    @JvmStatic
    fun jdFromDate(day: Int, month: Int, year: Int): Int {
        val a = (14 - month) / 12
        val y = year + 4800 - a
        val m = month + 12 * a - 3
        var jd = day + (153 * m + 2) / 5 + 365 * y + y / 4 - y / 100 + y / 400 - 32045
        if (jd < 2299161) {
            jd = day + (153 * m + 2) / 5 + 365 * y + y / 4 - 32083
        }
        return jd
    }

    /**
     * Converts a Julian Day Number back to a [SolarDate] (year, 1-based month, day).
     */
    @JvmStatic
    fun jdToDate(jd: Int): SolarDate {
        val a: Int
        val b: Int
        val c: Int
        if (jd > 2299160) {
            a = jd + 32044
            b = (4 * a + 3) / 146097
            c = a - (b * 146097) / 4
        } else {
            b = 0
            c = jd + 32082
        }
        val d = (4 * c + 3) / 1461
        val e = c - (1461 * d) / 4
        val m = (5 * e + 2) / 153
        val day = e - (153 * m + 2) / 5 + 1
        val month = m + 3 - 12 * (m / 10)
        val year = b * 100 + d - 4800 + m / 10
        return SolarDate(year, month, day)
    }

    /**
     * Computes the exact Julian Day (UTC) of the k-th New Moon after Jan 1, 1900.
     * Algorithm from Jean Meeus, "Astronomical Algorithms" (1998), Chapter 49.
     */
    internal fun newMoon(k: Int): Double {
        val t = k / 1236.85
        val t2 = t * t
        val t3 = t2 * t
        val dr = PI / 180.0
        var jd1 = 2415020.75933 + 29.53058868 * k + 0.0001178 * t2 - 0.000000155 * t3
        jd1 += 0.00033 * sin((166.56 + 132.87 * t - 0.009173 * t2) * dr)
        val m = 359.2242 + 29.10535608 * k - 0.0000333 * t2 - 0.00000347 * t3
        val mpr = 306.0253 + 385.81691806 * k + 0.0107306 * t2 + 0.00001236 * t3
        val f = 21.2964 + 390.67050646 * k - 0.0016528 * t2 - 0.00000239 * t3
        var c1 = (0.1734 - 0.000393 * t) * sin(m * dr) + 0.0021 * sin(2.0 * dr * m)
        c1 = c1 - 0.4068 * sin(mpr * dr) + 0.0161 * sin(dr * 2.0 * mpr)
        c1 -= 0.0004 * sin(dr * 3.0 * mpr)
        c1 = c1 + 0.0104 * sin(dr * 2.0 * f) - 0.0051 * sin(dr * (m + mpr))
        c1 = c1 - 0.0074 * sin(dr * (m - mpr)) + 0.0004 * sin(dr * (2.0 * f + m))
        c1 = c1 - 0.0004 * sin(dr * (2.0 * f - m)) - 0.0006 * sin(dr * (2.0 * f + mpr))
        c1 = c1 + 0.0010 * sin(dr * (2.0 * f - mpr)) + 0.0005 * sin(dr * (2.0 * mpr + m))
        val deltaT = if (t < -11.0) {
            0.001 + 0.000839 * t + 0.0002261 * t2 - 0.00000845 * t3 - 0.000000081 * t * t3
        } else {
            -0.000278 + 0.000265 * t + 0.000262 * t2
        }
        return jd1 + c1 - deltaT
    }

    /**
     * Computes the local Julian Day Number of the k-th New Moon in the given [timeZone].
     */
    internal fun getNewMoonDay(k: Int, timeZone: Double): Int {
        return floor(newMoon(k) + 0.5 + timeZone / 24.0).toInt()
    }

    /**
     * Computes the true ecliptic longitude of the Sun (in radians, normalized to [0, 2π))
     * at the given Julian Day Number (UTC).
     * Algorithm from Jean Meeus, "Astronomical Algorithms" (1998), Chapter 25.
     */
    internal fun sunLongitude(jdn: Double): Double {
        val t = (jdn - 2451545.0) / 36525.0
        val t2 = t * t
        val dr = PI / 180.0
        val m = 357.52910 + 35999.05030 * t - 0.0001559 * t2 - 0.00000048 * t * t2
        val l0 = 280.46645 + 36000.76983 * t + 0.0003032 * t2
        var dl = (1.914600 - 0.004817 * t - 0.000014 * t2) * sin(dr * m)
        dl += (0.019993 - 0.000101 * t) * sin(dr * 2.0 * m) + 0.000290 * sin(dr * 3.0 * m)
        var l = (l0 + dl) * dr
        l -= PI * 2.0 * floor(l / (PI * 2.0))
        return l
    }

    /**
     * Computes the 30-degree solar longitude sector (0..11) at midnight local time of [dayNumber].
     * Sector 0 = Vernal Equinox (0°..30°), Sector 9 = Winter Solstice (270°..300°).
     */
    internal fun getSunLongitudeSector(dayNumber: Int, timeZone: Double): Int {
        return floor(sunLongitude(dayNumber - 0.5 - timeZone / 24.0) / PI * 6.0).toInt()
    }

    /**
     * Finds the Julian Day Number of the start of Lunar Month 11 (the month containing
     * the Winter Solstice) in the given Gregorian year [yy].
     */
    internal fun getLunarMonth11(yy: Int, timeZone: Double): Int {
        val off = jdFromDate(31, 12, yy) - 2415021
        val k = floor(off / SYNODIC_MONTH).toInt()
        var nm = getNewMoonDay(k, timeZone)
        val sunLong = getSunLongitudeSector(nm, timeZone)
        if (sunLong >= 9) {
            nm = getNewMoonDay(k - 1, timeZone)
        }
        return nm
    }

    /**
     * Finds the offset (1..13) of the leap month after Lunar Month 11 starting at [a11].
     * A leap month is the first lunar month without a major solar term (Trung Khí).
     */
    internal fun getLeapMonthOffset(a11: Int, timeZone: Double): Int {
        val k = floor((a11 - NEW_MOON_1900_JDN) / SYNODIC_MONTH + 0.5).toInt()
        var last: Int
        var i = 1
        var arc = getSunLongitudeSector(getNewMoonDay(k + i, timeZone), timeZone)
        do {
            last = arc
            i++
            arc = getSunLongitudeSector(getNewMoonDay(k + i, timeZone), timeZone)
        } while (arc != last && i < 14)
        return i - 1
    }

    /**
     * Converts a solar date (year, 1-based month, day) to a [RawLunarDate] in [timeZone].
     */
    @JvmStatic
    @JvmOverloads
    fun convertSolarToRawLunar(
        year: Int,
        month: Int,
        day: Int,
        timeZone: Double = TIME_ZONE_VIETNAM
    ): RawLunarDate {
        val dayNumber = jdFromDate(day, month, year)
        return convertJulianDayToRawLunar(dayNumber, year, timeZone)
    }

    /**
     * Converts a Julian Day Number to a [RawLunarDate] in [timeZone].
     */
    internal fun convertJulianDayToRawLunar(
        dayNumber: Int,
        solarYear: Int,
        timeZone: Double = TIME_ZONE_VIETNAM
    ): RawLunarDate {
        val k = floor((dayNumber - NEW_MOON_1900_JDN) / SYNODIC_MONTH).toInt()
        var monthStart = getNewMoonDay(k + 1, timeZone)
        if (monthStart > dayNumber) {
            monthStart = getNewMoonDay(k, timeZone)
        }
        var a11 = getLunarMonth11(solarYear, timeZone)
        var b11 = a11
        var lunarYear: Int
        if (a11 >= monthStart) {
            lunarYear = solarYear
            a11 = getLunarMonth11(solarYear - 1, timeZone)
        } else {
            lunarYear = solarYear + 1
            b11 = getLunarMonth11(solarYear + 1, timeZone)
        }
        val lunarDay = dayNumber - monthStart + 1
        val diff = floor((monthStart - a11) / 29.0).toInt()
        var lunarLeap = false
        var lunarMonth = diff + 11
        if (b11 - a11 > 365) {
            val leapMonthDiff = getLeapMonthOffset(a11, timeZone)
            if (diff >= leapMonthDiff) {
                lunarMonth = diff + 10
                if (diff == leapMonthDiff) {
                    lunarLeap = true
                }
            }
        }
        if (lunarMonth > 12) {
            lunarMonth -= 12
        }
        if (lunarMonth >= 11 && diff < 4) {
            lunarYear -= 1
        }
        return RawLunarDate(
            year = lunarYear,
            month = lunarMonth,
            day = lunarDay,
            isLeapMonth = lunarLeap,
            julianDay = dayNumber
        )
    }

    /**
     * Converts a solar date (year, 1-based month, day) to a complete [LunarDate]
     * including Can Chi and Vietnamese Lunar Holiday info.
     */
    @JvmStatic
    @JvmOverloads
    fun convertSolarToLunar(
        year: Int,
        month: Int,
        day: Int,
        timeZone: Double = TIME_ZONE_VIETNAM
    ): LunarDate {
        val dayNumber = jdFromDate(day, month, year)
        return buildLunarDate(dayNumber, year, month, day, timeZone)
    }

    /**
     * Converts a Julian Day Number directly to a complete [LunarDate].
     */
    @JvmStatic
    @JvmOverloads
    fun convertJulianDayToLunar(
        julianDay: Int,
        timeZone: Double = TIME_ZONE_VIETNAM
    ): LunarDate {
        val solar = jdToDate(julianDay)
        return buildLunarDate(julianDay, solar.year, solar.month, solar.day, timeZone)
    }

    private fun buildLunarDate(
        dayNumber: Int,
        solarYear: Int,
        solarMonth: Int,
        solarDay: Int,
        timeZone: Double
    ): LunarDate {
        val raw = convertJulianDayToRawLunar(dayNumber, solarYear, timeZone)
        val isLastDayOfLunarYear = if (raw.month == 12 && !raw.isLeapMonth && raw.day >= 29) {
            val tomorrowSolar = jdToDate(dayNumber + 1)
            val tomorrow = convertJulianDayToRawLunar(dayNumber + 1, tomorrowSolar.year, timeZone)
            tomorrow.month == 1 && tomorrow.day == 1 && !tomorrow.isLeapMonth
        } else {
            false
        }

        val holiday = LunarHoliday.find(
            lunarMonth = raw.month,
            lunarDay = raw.day,
            isLeapMonth = raw.isLeapMonth,
            isLastDayOfLunarYear = isLastDayOfLunarYear
        )

        return LunarDate(
            solarYear = solarYear,
            solarMonth = solarMonth,
            solarDay = solarDay,
            lunarYear = raw.year,
            lunarMonth = raw.month,
            lunarDay = raw.day,
            isLeapMonth = raw.isLeapMonth,
            julianDay = dayNumber,
            yearCanChi = getYearCanChi(raw.year),
            monthCanChi = getMonthCanChi(raw.year, raw.month),
            dayCanChi = getDayCanChi(dayNumber),
            holiday = holiday
        )
    }

    /**
     * Converts a lunar date back to a Gregorian/Julian [SolarDate] in [timeZone].
     */
    @JvmStatic
    @JvmOverloads
    fun convertLunarToSolar(
        lunarYear: Int,
        lunarMonth: Int,
        lunarDay: Int,
        isLeapMonth: Boolean = false,
        timeZone: Double = TIME_ZONE_VIETNAM
    ): SolarDate {
        val a11: Int
        val b11: Int
        if (lunarMonth < 11) {
            a11 = getLunarMonth11(lunarYear - 1, timeZone)
            b11 = getLunarMonth11(lunarYear, timeZone)
        } else {
            a11 = getLunarMonth11(lunarYear, timeZone)
            b11 = getLunarMonth11(lunarYear + 1, timeZone)
        }
        val k = floor(0.5 + (a11 - NEW_MOON_1900_JDN) / SYNODIC_MONTH).toInt()
        var off = lunarMonth - 11
        if (off < 0) {
            off += 12
        }
        if (b11 - a11 > 365) {
            val leapOff = getLeapMonthOffset(a11, timeZone)
            var leapMonth = leapOff - 2
            if (leapMonth < 0) {
                leapMonth += 12
            }
            if (isLeapMonth && lunarMonth != leapMonth) {
                throw IllegalArgumentException(
                    "Lunar year $lunarYear does not have a leap month $lunarMonth (leap month is $leapMonth)"
                )
            } else if (isLeapMonth || off >= leapOff) {
                off += 1
            }
        }
        val monthStart = getNewMoonDay(k + off, timeZone)
        return jdToDate(monthStart + lunarDay - 1)
    }

    /**
     * Returns the leap lunar month (1..12) for [lunarYear], or 0 if [lunarYear] is not a leap year.
     */
    @JvmStatic
    @JvmOverloads
    fun getLeapMonth(lunarYear: Int, timeZone: Double = TIME_ZONE_VIETNAM): Int {
        // Check leap month belonging to lunarYear: months 1..10 lie between a11(year-1) and b11(year),
        // while months 11..12 lie between a11(year) and b11(year+1).
        val prevA11 = getLunarMonth11(lunarYear - 1, timeZone)
        val currA11 = getLunarMonth11(lunarYear, timeZone)
        if (currA11 - prevA11 > 365) {
            val leapOff = getLeapMonthOffset(prevA11, timeZone)
            val leapMonth = leapOff - 2
            if (leapMonth in 1..10) {
                return leapMonth
            }
        }
        val nextA11 = getLunarMonth11(lunarYear + 1, timeZone)
        if (nextA11 - currA11 > 365) {
            val leapOff = getLeapMonthOffset(currA11, timeZone)
            var leapMonth = leapOff - 2
            if (leapMonth <= 0) {
                leapMonth += 12
            }
            if (leapMonth == 11 || leapMonth == 12) {
                return leapMonth
            }
        }
        return 0
    }

    /**
     * Returns the sexagenary (Can Chi) name of a lunar year, e.g. 2026 -> `"Bính Ngọ"`.
     */
    @JvmStatic
    fun getYearCanChi(lunarYear: Int): String {
        val canIndex = floorMod(lunarYear + 6, 10)
        val chiIndex = floorMod(lunarYear + 8, 12)
        return "${CAN[canIndex]} ${CHI[chiIndex]}"
    }

    /**
     * Returns the sexagenary (Can Chi) name of a lunar month (1..12) in [lunarYear],
     * following the Ngũ Hổ Độn rule.
     */
    @JvmStatic
    fun getMonthCanChi(lunarYear: Int, lunarMonth: Int): String {
        val canIndex = floorMod(lunarYear * 12 + lunarMonth + 3, 10)
        val chiIndex = floorMod(lunarMonth + 1, 12)
        return "${CAN[canIndex]} ${CHI[chiIndex]}"
    }

    /**
     * Returns the sexagenary (Can Chi) name of a day given its Julian Day Number.
     */
    @JvmStatic
    fun getDayCanChi(julianDay: Int): String {
        val canIndex = floorMod(julianDay + 9, 10)
        val chiIndex = floorMod(julianDay + 1, 12)
        return "${CAN[canIndex]} ${CHI[chiIndex]}"
    }

    private fun floorMod(value: Int, modulus: Int): Int {
        val r = value % modulus
        return if (r < 0) r + modulus else r
    }
}
