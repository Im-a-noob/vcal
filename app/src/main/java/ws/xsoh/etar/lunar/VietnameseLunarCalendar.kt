package ws.xsoh.etar.lunar

import java.util.Calendar
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Thread-safe, memory-bounded cached entry point for Vietnamese Lunar Calendar calculations.
 *
 * Designed specifically for smooth 60/120fps `Canvas.onDraw()` rendering in Etar's
 * Month, Week, and Day views as well as AppWidgets:
 * - **Day cache**: keyed by integral Julian Day Number (`Int`), avoiding string keys and
 *   providing O(1) zero-allocation lookups on hot draw paths.
 * - **Month cache**: precomputes an entire solar month (`Array<LunarDate>`) once per
 *   `(year, month)` key so scrolling month views never recompute astronomy per frame.
 */
object VietnameseLunarCalendar {

    private const val MAX_DAY_CACHE_ENTRIES = 1096   // ~3 years of individual days
    private const val MAX_MONTH_CACHE_ENTRIES = 48   // 4 years of precomputed months

    private val dayCache = ConcurrentHashMap<Int, LunarDate>(256)
    private val monthCache = ConcurrentHashMap<Int, Array<LunarDate>>(24)

    /**
     * Looks up a [LunarDate] by Gregorian/Android Julian Day Number (Jan 1, 1970 = 2440588).
     * Ideal for Etar's `MonthWeekEventsView`, `DayView`, `AgendaByDayAdapter`, and Widgets.
     */
    @JvmStatic
    fun fromJulianDay(julianDay: Int): LunarDate {
        dayCache[julianDay]?.let { return it }
        if (dayCache.size >= MAX_DAY_CACHE_ENTRIES) {
            dayCache.clear()
        }
        val computed = VietnameseLunarEngine.convertJulianDayToLunar(julianDay)
        dayCache[julianDay] = computed
        return computed
    }

    /**
     * Looks up a [LunarDate] using a **1-based** solar month (`1 = January .. 12 = December`).
     */
    @JvmStatic
    fun fromSolar(year: Int, month1Based: Int, day: Int): LunarDate {
        val monthDates = getMonth(year, month1Based)
        val index = day - 1
        if (index in monthDates.indices) {
            return monthDates[index]
        }
        // Fallback for normalized out-of-range dates if ever passed
        val jd = VietnameseLunarEngine.jdFromDate(day, month1Based, year)
        return fromJulianDay(jd)
    }

    /**
     * Looks up a [LunarDate] using a **0-based** solar month (`0 = January .. 11 = December`),
     * matching `java.util.Calendar.MONTH` and Etar's `Time.month`.
     */
    @JvmStatic
    fun fromSolarZeroBasedMonth(year: Int, month0Based: Int, day: Int): LunarDate {
        return fromSolar(year, month0Based + 1, day)
    }

    /**
     * Looks up a [LunarDate] from a [Calendar] instance's local Y/M/D fields.
     */
    @JvmStatic
    fun fromCalendar(calendar: Calendar): LunarDate {
        return fromSolar(
            year = calendar.get(Calendar.YEAR),
            month1Based = calendar.get(Calendar.MONTH) + 1,
            day = calendar.get(Calendar.DAY_OF_MONTH)
        )
    }

    /**
     * Returns all [LunarDate] entries for the given solar [year] and **1-based** [month1Based]
     * (index `0` corresponds to day `1`). Results are cached per month and also populate
     * [dayCache] for instant Julian Day lookups.
     */
    @JvmStatic
    fun getMonth(year: Int, month1Based: Int): Array<LunarDate> {
        val key = year * 16 + month1Based
        monthCache[key]?.let { return it }

        if (monthCache.size >= MAX_MONTH_CACHE_ENTRIES) {
            monthCache.clear()
        }

        val daysInMonth = daysInSolarMonth(year, month1Based)
        val firstJd = VietnameseLunarEngine.jdFromDate(1, month1Based, year)
        val result = Array(daysInMonth) { idx ->
            val day = idx + 1
            val jd = firstJd + idx
            dayCache[jd] ?: VietnameseLunarEngine.convertSolarToLunar(year, month1Based, day)
                .also { date ->
                    if (dayCache.size < MAX_DAY_CACHE_ENTRIES) {
                        dayCache[jd] = date
                    }
                }
        }
        monthCache[key] = result
        return result
    }

    /**
     * Returns true when the current default locale is Vietnamese (`vi`).
     */
    @JvmStatic
    fun isVietnameseLocale(): Boolean {
        return Locale.getDefault().language.equals("vi", ignoreCase = true)
    }

    /**
     * Clears both day and month caches (useful for testing or low-memory callbacks).
     */
    @JvmStatic
    fun clearCache() {
        dayCache.clear()
        monthCache.clear()
    }

    internal fun dayCacheSize(): Int = dayCache.size
    internal fun monthCacheSize(): Int = monthCache.size

    private fun daysInSolarMonth(year: Int, month1Based: Int): Int {
        return when (month1Based) {
            1, 3, 5, 7, 8, 10, 12 -> 31
            4, 6, 9, 11 -> 30
            2 -> if (isSolarLeapYear(year)) 29 else 28
            else -> throw IllegalArgumentException("Invalid solar month: $month1Based")
        }
    }

    private fun isSolarLeapYear(year: Int): Boolean {
        return (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)
    }
}
