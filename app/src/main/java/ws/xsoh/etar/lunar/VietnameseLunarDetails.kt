package ws.xsoh.etar.lunar

import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.floor

/**
 * Auspicious 2-hour block ("Giờ Hoàng Đạo") in the traditional Vietnamese calendar.
 */
data class AuspiciousHour(
    val chiName: String,
    val rangeShort: String
) {
    /** Compact pill text for main dashboard, e.g. `"Sửu 1-3"`. */
    val compactLabel: String get() = "$chiName $rangeShort"

    /** Detailed pill text for Day Detail sheet, e.g. `"Sửu (1-3)"`. */
    val detailedLabel: String get() = "$chiName ($rangeShort)"
}

/**
 * Full traditional Vietnamese day metadata computed offline from UTC+7 (Hanoi) astronomy.
 */
data class LunarDayDetails(
    val lunarDate: LunarDate,
    val lunarMonthLength: Int,
    val lunarMonthDisplayName: String,
    val gioChinhTyCanChi: String,
    val isAuspiciousDay: Boolean,
    val auspiciousHours: List<AuspiciousHour>,
    val solarTerm: String,
    val dayElement: String
) {
    /** True when the lunar month has 30 days (`(Đ)`), false when 29 days (`(T)`). */
    val isFullMonth: Boolean get() = lunarMonthLength >= 30

    /** Short month label matching Lịch Việt style, e.g. `"Tháng M.Một (Đ)"` or `"Tháng Sáu Nhuận (T)"`. */
    val formattedMonthWithSize: String
        get() = "$lunarMonthDisplayName (${if (isFullMonth) "Đ" else "T"})"

    val dayQualityLabel: String
        get() = if (isAuspiciousDay) "Ngày Hoàng Đạo" else "Ngày Hắc Đạo"
}

/**
 * A fixed Vietnamese solar or lunar holiday resolved onto an exact solar date in a target year.
 */
data class FixedHolidayItem(
    val name: String,
    val isLunar: Boolean,
    val solarYear: Int,
    val solarMonth: Int,
    val solarDay: Int,
    val julianDay: Int,
    val dateTag: String
)

/**
 * Traditional Vietnamese calendar astronomy & almanac helper:
 * - 24 Solar Terms (Tiết khí) from Sun true ecliptic longitude (UTC+7 Hanoi)
 * - Exact lunar month length (29 = Thiếu / 30 = Đủ)
 * - Ngày Hoàng Đạo / Hắc Đạo (12 Trực / Thanh Long Hoàng Đạo)
 * - 6 Giờ Hoàng Đạo per day
 * - Can Chi Giờ Chính Tý (Ngũ Thử Độn) & current double-hour Chi
 * - 60 Ngũ hành Nạp âm (Mệnh ngày)
 * - Safe Lunar -> Solar conversion (returns null when day 30 or leap month doesn't exist)
 * - Chronological list of Fixed Vietnamese Holidays (Solar & Lunar) for any year
 */
object VietnameseLunarDetails {

    const val MIN_SUPPORTED_YEAR = 938
    const val MAX_SUPPORTED_YEAR = 2999

    private val CAN = arrayOf(
        "Giáp", "Ất", "Bính", "Đinh", "Mậu",
        "Kỷ", "Canh", "Tân", "Nhâm", "Quý"
    )

    private val CHI = arrayOf(
        "Tý", "Sửu", "Dần", "Mão", "Thìn", "Tỵ",
        "Ngọ", "Mùi", "Thân", "Dậu", "Tuất", "Hợi"
    )

    private val HOUR_RANGES = arrayOf(
        "23-1", "1-3", "3-5", "5-7", "7-9", "9-11",
        "11-13", "13-15", "15-17", "17-19", "19-21", "21-23"
    )

    // 24 Solar Terms starting at 0° (Vernal Equinox / Xuân phân), 15° per sector
    private val SOLAR_TERMS = arrayOf(
        "Xuân phân", "Thanh minh", "Cốc vũ", "Lập hạ",
        "Tiểu mãn", "Mang chủng", "Hạ chí", "Tiểu thử",
        "Đại thử", "Lập thu", "Xử thử", "Bạch lộ",
        "Thu phân", "Hàn lộ", "Sương giáng", "Lập đông",
        "Tiểu tuyết", "Đại tuyết", "Đông chí", "Tiểu hàn",
        "Đại hàn", "Lập xuân", "Vũ thủy", "Kinh trập"
    )

    // Thanh Long start Chi index per lunar month (1..12)
    // Months 1,7 -> Tý(0); 2,8 -> Dần(2); 3,9 -> Thìn(4); 4,10 -> Ngọ(6); 5,11 -> Thân(8); 6,12 -> Tuất(10)
    private val THANH_LONG_START = intArrayOf(0, 2, 4, 6, 8, 10, 0, 2, 4, 6, 8, 10)
    // Offsets from Thanh Long for the 6 Hoàng Đạo days: Thanh Long(0), Minh Đường(1), Kim Quỹ(4), Kim Đường(5), Ngọc Đường(7), Tư Mệnh(10)
    private val HOANG_DAO_OFFSETS = intArrayOf(0, 1, 4, 5, 7, 10)

    // 6 Giờ Hoàng Đạo Chi indices keyed by (dayChi % 6)
    private val AUSPICIOUS_HOURS_BY_CHI_MOD6 = arrayOf(
        intArrayOf(0, 1, 3, 6, 8, 9),   // Tý, Ngọ
        intArrayOf(2, 3, 5, 8, 10, 11), // Sửu, Mùi
        intArrayOf(0, 1, 4, 5, 7, 10),  // Dần, Thân
        intArrayOf(0, 2, 3, 6, 7, 9),   // Mão, Dậu
        intArrayOf(2, 4, 5, 8, 9, 11),  // Thìn, Tuất
        intArrayOf(1, 4, 6, 7, 10, 11)  // Tỵ, Hợi
    )

    // 30 pairs of Ngũ Hành Nạp Âm (Lục Thập Hoa Giáp, index = sexagenaryIndex / 2)
    private val NAP_AM_PAIRS = arrayOf(
        "Vàng trong biển (Kim)",        // 0: Giáp Tý, Ất Sửu (Hải Trung Kim)
        "Lửa trong lò (Hỏa)",           // 1: Bính Dần, Đinh Mão (Lư Trung Hỏa)
        "Cây rừng lớn (Mộc)",           // 2: Mậu Thìn, Kỷ Tỵ (Đại Lâm Mộc)
        "Đất ven đường (Thổ)",          // 3: Canh Ngọ, Tân Mùi (Lộ Bàng Thổ)
        "Vàng mũi kiếm (Kim)",          // 4: Nhâm Thân, Quý Dậu (Kiếm Phong Kim)
        "Lửa trên núi (Hỏa)",           // 5: Giáp Tuất, Ất Hợi (Sơn Đầu Hỏa)
        "Nước dưới khe (Thủy)",         // 6: Bính Tý, Đinh Sửu (Giản Hạ Thủy)
        "Đất trên thành (Thổ)",         // 7: Mậu Dần, Kỷ Mão (Thành Đầu Thổ)
        "Vàng chân đèn (Kim)",          // 8: Canh Thìn, Tân Tỵ (Bạch Lạp Kim)
        "Cây dương liễu (Mộc)",         // 9: Nhâm Ngọ, Quý Mùi (Dương Liễu Mộc)
        "Nước trong khe (Thủy)",        // 10: Giáp Thân, Ất Dậu (Tuyền Trung Thủy)
        "Đất nóc nhà (Thổ)",            // 11: Bính Tuất, Đinh Hợi (Ốc Thượng Thổ)
        "Lửa sấm sét (Hỏa)",            // 12: Mậu Tý, Kỷ Sửu (Tích Lịch Hỏa)
        "Cây tùng bách (Mộc)",          // 13: Canh Dần, Tân Mão (Tùng Bách Mộc)
        "Nước dòng sông lớn (Thủy)",    // 14: Nhâm Thìn, Quý Tỵ (Trường Lưu Thủy)
        "Vàng trong cát (Kim)",         // 15: Giáp Ngọ, Ất Mùi (Sa Trung Kim)
        "Lửa chân núi (Hỏa)",           // 16: Bính Thân, Đinh Dậu (Sơn Hạ Hỏa)
        "Cây đồng bằng (Mộc)",          // 17: Mậu Tuất, Kỷ Hợi (Bình Địa Mộc)
        "Đất trên vách (Thổ)",          // 18: Canh Tý, Tân Sửu (Bích Thượng Thổ)
        "Vàng lá mỏng (Kim)",           // 19: Nhâm Dần, Quý Mão (Kim Bạch Kim)
        "Lửa đèn dầu (Hỏa)",            // 20: Giáp Thìn, Ất Tỵ (Phú Đăng Hỏa)
        "Nước trên trời (Thủy)",        // 21: Bính Ngọ, Đinh Mùi (Thiên Hà Thủy)
        "Đất đầm lầy (Thổ)",            // 22: Mậu Thân, Kỷ Dậu (Đại Trạch Thổ)
        "Vàng trang sức (Kim)",         // 23: Canh Tuất, Tân Hợi (Thoa Xuyến Kim)
        "Cây dâu tằm (Mộc)",            // 24: Nhâm Tý, Quý Sửu (Tang Đố Mộc)
        "Nước khe lớn (Thủy)",          // 25: Giáp Dần, Ất Mão (Đại Khê Thủy)
        "Đất trong cát (Thổ)",          // 26: Bính Thìn, Đinh Tỵ (Sa Trung Thổ)
        "Lửa trên trời (Hỏa)",          // 27: Mậu Ngọ, Kỷ Mùi (Thiên Thượng Hỏa)
        "Cây thạch lựu (Mộc)",          // 28: Canh Thân, Tân Dậu (Thạch Lựu Mộc)
        "Nước biển lớn (Thủy)"          // 29: Nhâm Tuất, Quý Hợi (Đại Hải Thủy)
    )

    private val detailsCache = ConcurrentHashMap<Int, LunarDayDetails>(256)

    @JvmStatic
    fun fromJulianDay(julianDay: Int): LunarDayDetails {
        detailsCache[julianDay]?.let { return it }
        if (detailsCache.size >= 512) {
            detailsCache.clear()
        }
        val lunar = VietnameseLunarCalendar.fromJulianDay(julianDay)
        val monthLength = computeLunarMonthLength(julianDay, lunar.lunarDay)
        val monthName = formatVietnameseLunarMonthName(lunar.lunarMonth, lunar.isLeapMonth)
        val dayCanIndex = floorMod(julianDay + 9, 10)
        val dayChiIndex = floorMod(julianDay + 1, 12)
        val gioChinhTyCan = CAN[(dayCanIndex % 5) * 2]
        val gioChinhTyCanChi = "$gioChinhTyCan Tý"

        val startChi = THANH_LONG_START[(lunar.lunarMonth - 1).coerceIn(0, 11)]
        val offsetFromStart = floorMod(dayChiIndex - startChi, 12)
        val isAuspicious = HOANG_DAO_OFFSETS.any { it == offsetFromStart }

        val hourIndices = AUSPICIOUS_HOURS_BY_CHI_MOD6[dayChiIndex % 6]
        val hours = hourIndices.map { chiIdx ->
            AuspiciousHour(CHI[chiIdx], HOUR_RANGES[chiIdx])
        }

        val solarTerm = computeSolarTerm(julianDay)
        val sexagenaryIndex = floorMod(julianDay + 49, 60)
        val dayElement = NAP_AM_PAIRS[sexagenaryIndex / 2]

        val details = LunarDayDetails(
            lunarDate = lunar,
            lunarMonthLength = monthLength,
            lunarMonthDisplayName = monthName,
            gioChinhTyCanChi = gioChinhTyCanChi,
            isAuspiciousDay = isAuspicious,
            auspiciousHours = hours,
            solarTerm = solarTerm,
            dayElement = dayElement
        )
        detailsCache[julianDay] = details
        return details
    }

    /**
     * Returns the traditional Vietnamese double-hour label for a 24h clock hour (0..23),
     * e.g. `18` -> `"Giờ Dậu"`.
     */
    @JvmStatic
    fun getCurrentHourChiLabel(hourOfDay: Int): String {
        val chiIndex = ((hourOfDay + 1) / 2) % 12
        return "Giờ ${CHI[chiIndex]}"
    }

    /**
     * Computes the active 24 Solar Term (`Tiết khí`) on [julianDay] at UTC+7 (Hanoi).
     * Evaluates Sun ecliptic longitude at end of local calendar day (`23:59 UTC+7`)
     * so the day a solar term starts already displays the new term.
     */
    @JvmStatic
    fun computeSolarTerm(
        julianDay: Int,
        timeZone: Double = VietnameseLunarEngine.TIME_ZONE_VIETNAM
    ): String {
        val sunLongRad = VietnameseLunarEngine.sunLongitude(julianDay + 0.5 - timeZone / 24.0)
        val sector = floor(sunLongRad / PI * 12.0).toInt()
        return SOLAR_TERMS[floorMod(sector, 24)]
    }

    /**
     * Computes exact length (29 or 30 days) of the lunar month containing [julianDay].
     */
    @JvmStatic
    fun computeLunarMonthLength(julianDay: Int, lunarDay: Int): Int {
        val monthStartJd = julianDay - lunarDay + 1
        val day30Lunar = VietnameseLunarCalendar.fromJulianDay(monthStartJd + 29)
        return if (day30Lunar.lunarDay == 30) 30 else 29
    }

    /**
     * Computes exact length (29 or 30 days) of a given lunar month, or 0 if the requested
     * leap month does not exist in [lunarYear].
     */
    @JvmStatic
    fun getLunarMonthLength(lunarYear: Int, lunarMonth: Int, isLeapMonth: Boolean): Int {
        if (isLeapMonth && VietnameseLunarEngine.getLeapMonth(lunarYear) != lunarMonth) {
            return 0
        }
        val firstDaySolar = convertLunarToSolarOrNull(lunarYear, lunarMonth, 1, isLeapMonth)
            ?: return 0
        val startJd = VietnameseLunarEngine.jdFromDate(
            firstDaySolar.day, firstDaySolar.month, firstDaySolar.year
        )
        val day30 = VietnameseLunarCalendar.fromJulianDay(startJd + 29)
        return if (day30.lunarDay == 30 && day30.lunarMonth == lunarMonth && day30.isLeapMonth == isLeapMonth) {
            30
        } else {
            29
        }
    }

    /**
     * Safe Lunar -> Solar conversion returning `null` if [isLeapMonth] does not exist in [lunarYear]
     * or if [lunarDay] exceeds the actual length (29 vs 30) of that lunar month.
     */
    @JvmStatic
    fun convertLunarToSolarOrNull(
        lunarYear: Int,
        lunarMonth: Int,
        lunarDay: Int,
        isLeapMonth: Boolean
    ): VietnameseLunarEngine.SolarDate? {
        if (lunarMonth !in 1..12 || lunarDay !in 1..30) return null
        if (isLeapMonth && VietnameseLunarEngine.getLeapMonth(lunarYear) != lunarMonth) {
            return null
        }
        return try {
            val solar = VietnameseLunarEngine.convertLunarToSolar(
                lunarYear, lunarMonth, lunarDay, isLeapMonth
            )
            // Verify round-trip so day 30 in a 29-day month does not silently spill to day 1 of next month
            val verify = VietnameseLunarEngine.convertSolarToRawLunar(
                solar.year, solar.month, solar.day
            )
            if (verify.year == lunarYear &&
                verify.month == lunarMonth &&
                verify.day == lunarDay &&
                verify.isLeapMonth == isLeapMonth
            ) {
                solar
            } else {
                null
            }
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    /**
     * Formats Vietnamese traditional lunar month name matching Lịch Việt conventions:
     * `Tháng Giêng`, `Tháng Hai`, ..., `Tháng Mười`, `Tháng M.Một`, `Tháng Chạp` (+ ` Nhuận`).
     */
    @JvmStatic
    fun formatVietnameseLunarMonthName(lunarMonth: Int, isLeapMonth: Boolean): String {
        val base = when (lunarMonth) {
            1 -> "Tháng Giêng"
            2 -> "Tháng Hai"
            3 -> "Tháng Ba"
            4 -> "Tháng Tư"
            5 -> "Tháng Năm"
            6 -> "Tháng Sáu"
            7 -> "Tháng Bảy"
            8 -> "Tháng Tám"
            9 -> "Tháng Chín"
            10 -> "Tháng Mười"
            11 -> "Tháng M.Một"
            12 -> "Tháng Chạp"
            else -> "Tháng $lunarMonth"
        }
        return if (isLeapMonth) "$base Nhuận" else base
    }

    /**
     * Builds the complete chronological list of fixed Vietnamese holidays (both Solar and Lunar)
     * falling within Gregorian [solarYear].
     */
    @JvmStatic
    fun getFixedHolidaysForYear(solarYear: Int): List<FixedHolidayItem> {
        val items = ArrayList<FixedHolidayItem>(28)

        fun addSolar(month: Int, day: Int, name: String) {
            val jd = VietnameseLunarEngine.jdFromDate(day, month, solarYear)
            items.add(
                FixedHolidayItem(
                    name = name,
                    isLunar = false,
                    solarYear = solarYear,
                    solarMonth = month,
                    solarDay = day,
                    julianDay = jd,
                    dateTag = String.format("%02d/%02d · Dương lịch · Cố định", day, month)
                )
            )
        }

        // Fixed Solar Holidays in Vietnam
        addSolar(1, 1, "Tết Dương lịch")
        addSolar(2, 14, "Lễ Tình nhân (Valentine)")
        addSolar(3, 8, "Ngày Quốc tế Phụ nữ")
        addSolar(4, 30, "Ngày Giải phóng miền Nam")
        addSolar(5, 1, "Ngày Quốc tế Lao động")
        addSolar(6, 1, "Ngày Quốc tế Thiếu nhi")
        addSolar(6, 28, "Ngày Gia đình Việt Nam")
        addSolar(7, 27, "Ngày Thương binh Liệt sĩ")
        addSolar(9, 2, "Ngày Quốc khánh Việt Nam")
        addSolar(10, 20, "Ngày Phụ nữ Việt Nam")
        addSolar(11, 20, "Ngày Nhà giáo Việt Nam")
        addSolar(12, 25, "Lễ Giáng sinh")

        // Fixed Lunar Holidays (check lunarYear - 1 and lunarYear so Jan/Dec dates in solarYear are covered)
        val lunarDefs = listOf(
            Triple(1, 1, "Tết Nguyên Đán (Mùng 1)"),
            Triple(1, 2, "Tết Nguyên Đán (Mùng 2)"),
            Triple(1, 3, "Tết Nguyên Đán (Mùng 3)"),
            Triple(1, 15, "Tết Nguyên Tiêu (Rằm tháng Giêng)"),
            Triple(3, 3, "Tết Hàn Thực"),
            Triple(3, 10, "Giỗ Tổ Hùng Vương"),
            Triple(4, 15, "Lễ Phật Đản"),
            Triple(5, 5, "Tết Đoan Ngọ"),
            Triple(7, 15, "Lễ Vu Lan (Rằm tháng 7)"),
            Triple(8, 15, "Tết Trung Thu"),
            Triple(12, 23, "Tiễn Ông Công Ông Táo")
        )

        for (ly in (solarYear - 1)..solarYear) {
            for ((lm, ld, name) in lunarDefs) {
                val solar = convertLunarToSolarOrNull(ly, lm, ld, false) ?: continue
                if (solar.year == solarYear) {
                    val jd = VietnameseLunarEngine.jdFromDate(solar.day, solar.month, solar.year)
                    items.add(
                        FixedHolidayItem(
                            name = name,
                            isLunar = true,
                            solarYear = solar.year,
                            solarMonth = solar.month,
                            solarDay = solar.day,
                            julianDay = jd,
                            dateTag = String.format("%02d/%02d · Âm lịch · Hằng năm", ld, lm)
                        )
                    )
                }
            }
            // Giao Thừa (29 or 30 Chạp)
            val chapLen = getLunarMonthLength(ly, 12, false)
            if (chapLen > 0) {
                val eveSolar = convertLunarToSolarOrNull(ly, 12, chapLen, false)
                if (eveSolar != null && eveSolar.year == solarYear) {
                    val jd = VietnameseLunarEngine.jdFromDate(
                        eveSolar.day, eveSolar.month, eveSolar.year
                    )
                    items.add(
                        FixedHolidayItem(
                            name = "Đêm Giao Thừa ($chapLen Tết)",
                            isLunar = true,
                            solarYear = eveSolar.year,
                            solarMonth = eveSolar.month,
                            solarDay = eveSolar.day,
                            julianDay = jd,
                            dateTag = String.format("%02d/12 · Âm lịch · Hằng năm", chapLen)
                        )
                    )
                }
            }
        }

        items.sortBy { it.julianDay }
        return items
    }

    private fun floorMod(value: Int, modulus: Int): Int {
        val r = value % modulus
        return if (r < 0) r + modulus else r
    }
}
