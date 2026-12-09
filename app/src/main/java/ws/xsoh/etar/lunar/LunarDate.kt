package ws.xsoh.etar.lunar

/**
 * Immutable representation of a Vietnamese Lunar Calendar date paired with its Gregorian solar date,
 * Sexagenary (Can Chi) cycle metadata, and optional Vietnamese lunar holiday.
 *
 * Precomputes commonly drawn short labels so Canvas `onDraw()` calls do zero heap allocations.
 */
data class LunarDate(
    val solarYear: Int,
    /** 1-based solar month (1 = January .. 12 = December). */
    val solarMonth: Int,
    val solarDay: Int,
    val lunarYear: Int,
    /** 1-based lunar month (1..12). */
    val lunarMonth: Int,
    /** 1-based lunar day (1..30). */
    val lunarDay: Int,
    val isLeapMonth: Boolean,
    /** Astronomical / Android Julian Day Number (Jan 1, 1970 = 2440588). */
    val julianDay: Int,
    val yearCanChi: String,
    val monthCanChi: String,
    val dayCanChi: String,
    val holiday: LunarHoliday?
) {
    /** True on Mùng 1 (first day of a lunar month). */
    val isFirstDayOfMonth: Boolean
        get() = lunarDay == 1

    /** True on Rằm (15th day of a lunar month). */
    val isFullMoonDay: Boolean
        get() = lunarDay == 15

    /** True on Mùng 1 or Rằm (15). */
    val isSpecialDay: Boolean
        get() = lunarDay == 1 || lunarDay == 15

    /** True when this date corresponds to a traditional Vietnamese lunar holiday. */
    val hasHoliday: Boolean
        get() = holiday != null

    /**
     * Compact label optimized for calendar day cells:
     * - Mùng 1: `"1/8"` (or `"1/8N"` for a leap month)
     * - Other days: `"2"`, `"15"`, `"29"`, `"30"`
     */
    val shortLabel: String = if (lunarDay == 1) {
        if (isLeapMonth) "1/${lunarMonth}N" else "1/$lunarMonth"
    } else {
        lunarDay.toString()
    }

    /**
     * Compact `day/month` label (always includes lunar month), e.g. `"15/8"` or `"15/8N"`.
     */
    val dayMonthLabel: String = if (isLeapMonth) {
        "$lunarDay/${lunarMonth}N"
    } else {
        "$lunarDay/$lunarMonth"
    }

    /**
     * Returns compact cell label; when [showHoliday] is true and a holiday falls on this date,
     * returns the concise holiday label instead of the numeric lunar day.
     */
    @JvmOverloads
    fun formatCellLabel(isVietnamese: Boolean = true, showHoliday: Boolean = false): String {
        if (showHoliday && holiday != null) {
            return holiday.getShortName(isVietnamese)
        }
        return shortLabel
    }

    /**
     * Returns compact header/widget label such as `"1/11 ÂL"` (vi) or `"1/11 Lunar"` (en).
     */
    @JvmOverloads
    fun formatCompactLabel(isVietnamese: Boolean = true): String {
        return if (isVietnamese) "$dayMonthLabel ÂL" else "$dayMonthLabel Lunar"
    }

    /**
     * Returns full human-readable lunar date string, e.g.:
     * - Vietnamese: `"15/8 Âm lịch (Bính Ngọ)"` or `"15/8 Âm lịch (Bính Ngọ) • Tết Trung Thu"`
     * - English: `"15/8 Lunar (Bính Ngọ)"` or `"15/8 Lunar (Bính Ngọ) • Mid-Autumn Festival"`
     */
    @JvmOverloads
    fun formatFull(
        isVietnamese: Boolean = true,
        includeCanChi: Boolean = true,
        includeHoliday: Boolean = true
    ): String {
        val sb = StringBuilder(48)
        sb.append(dayMonthLabel)
        sb.append(if (isVietnamese) " Âm lịch" else " Lunar")
        if (includeCanChi) {
            sb.append(" (").append(yearCanChi).append(')')
        }
        if (includeHoliday && holiday != null) {
            sb.append(" • ").append(holiday.getDisplayName(isVietnamese))
        }
        return sb.toString()
    }

    /**
     * Returns full Can Chi breakdown for Year, Month, and Day.
     * Example (vi): `"Ngày Ất Mùi, tháng Đinh Dậu, năm Bính Ngọ"` (adds `" (nhuận)"` for leap months).
     */
    @JvmOverloads
    fun formatCanChiDetails(isVietnamese: Boolean = true): String {
        val leapSuffix = if (isLeapMonth) {
            if (isVietnamese) " (nhuận)" else " (leap)"
        } else {
            ""
        }
        return if (isVietnamese) {
            "Ngày $dayCanChi, tháng $monthCanChi$leapSuffix, năm $yearCanChi"
        } else {
            "Day $dayCanChi, Month $monthCanChi$leapSuffix, Year $yearCanChi"
        }
    }
}
