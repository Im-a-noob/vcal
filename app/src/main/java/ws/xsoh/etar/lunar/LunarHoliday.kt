package ws.xsoh.etar.lunar

/**
 * Major traditional Vietnamese Lunar Calendar holidays.
 *
 * Holidays are strictly matched against non-leap lunar months per Vietnamese custom.
 */
enum class LunarHoliday(
    val lunarMonth: Int,
    val lunarDay: Int,
    val nameVi: String,
    val shortNameVi: String,
    val nameEn: String,
    val shortNameEn: String,
    val isMajor: Boolean = true
) {
    TET_DAY_1(
        lunarMonth = 1,
        lunarDay = 1,
        nameVi = "Tết Nguyên Đán (Mùng 1)",
        shortNameVi = "Mùng 1 Tết",
        nameEn = "Lunar New Year (Tết Day 1)",
        shortNameEn = "Tết 1"
    ),
    TET_DAY_2(
        lunarMonth = 1,
        lunarDay = 2,
        nameVi = "Mùng 2 Tết Nguyên Đán",
        shortNameVi = "Mùng 2 Tết",
        nameEn = "Lunar New Year (Tết Day 2)",
        shortNameEn = "Tết 2"
    ),
    TET_DAY_3(
        lunarMonth = 1,
        lunarDay = 3,
        nameVi = "Mùng 3 Tết Nguyên Đán",
        shortNameVi = "Mùng 3 Tết",
        nameEn = "Lunar New Year (Tết Day 3)",
        shortNameEn = "Tết 3"
    ),
    LANTERN_FESTIVAL(
        lunarMonth = 1,
        lunarDay = 15,
        nameVi = "Rằm tháng Giêng",
        shortNameVi = "Rằm T.Giêng",
        nameEn = "Lantern Festival",
        shortNameEn = "Lantern Fest"
    ),
    HUNG_KINGS(
        lunarMonth = 3,
        lunarDay = 10,
        nameVi = "Giỗ Tổ Hùng Vương",
        shortNameVi = "Giỗ Tổ HV",
        nameEn = "Hung Kings' Commemoration Day",
        shortNameEn = "Hung Kings"
    ),
    VESAK(
        lunarMonth = 4,
        lunarDay = 15,
        nameVi = "Lễ Phật Đản",
        shortNameVi = "Phật Đản",
        nameEn = "Buddha's Birthday (Vesak)",
        shortNameEn = "Vesak"
    ),
    DOAN_NGO(
        lunarMonth = 5,
        lunarDay = 5,
        nameVi = "Tết Đoan Ngọ",
        shortNameVi = "Đoan Ngọ",
        nameEn = "Doan Ngo Festival",
        shortNameEn = "Doan Ngo"
    ),
    VU_LAN(
        lunarMonth = 7,
        lunarDay = 15,
        nameVi = "Lễ Vu Lan",
        shortNameVi = "Vu Lan",
        nameEn = "Vu Lan Festival",
        shortNameEn = "Vu Lan"
    ),
    MID_AUTUMN(
        lunarMonth = 8,
        lunarDay = 15,
        nameVi = "Tết Trung Thu",
        shortNameVi = "Trung Thu",
        nameEn = "Mid-Autumn Festival",
        shortNameEn = "Mid-Autumn"
    ),
    KITCHEN_GODS(
        lunarMonth = 12,
        lunarDay = 23,
        nameVi = "Ông Công Ông Táo",
        shortNameVi = "Ông Táo",
        nameEn = "Kitchen Gods Day",
        shortNameEn = "Kitchen Gods"
    ),
    TET_EVE(
        lunarMonth = 12,
        lunarDay = 30, // Also dynamically matched for 29/12 in 29-day Chạp months
        nameVi = "Giao Thừa (Tất Niên)",
        shortNameVi = "Giao Thừa",
        nameEn = "Lunar New Year's Eve",
        shortNameEn = "Tết Eve"
    );

    fun getDisplayName(isVietnamese: Boolean): String = if (isVietnamese) nameVi else nameEn

    fun getShortName(isVietnamese: Boolean): String = if (isVietnamese) shortNameVi else shortNameEn

    companion object {
        /**
         * Finds a Vietnamese lunar holiday for the given lunar date.
         *
         * @param lunarMonth Lunar month (1..12)
         * @param lunarDay Lunar day (1..30)
         * @param isLeapMonth Whether the lunar month is a leap month
         * @param isLastDayOfLunarYear True if this day is the last day of lunar month 12
         *   (handles both 30/12 and 29/12 in short Chạp months)
         */
        @JvmStatic
        @JvmOverloads
        fun find(
            lunarMonth: Int,
            lunarDay: Int,
            isLeapMonth: Boolean,
            isLastDayOfLunarYear: Boolean = false
        ): LunarHoliday? {
            if (isLeapMonth) return null
            if (lunarMonth == 12 && isLastDayOfLunarYear) {
                return TET_EVE
            }
            return when (lunarMonth) {
                1 -> when (lunarDay) {
                    1 -> TET_DAY_1
                    2 -> TET_DAY_2
                    3 -> TET_DAY_3
                    15 -> LANTERN_FESTIVAL
                    else -> null
                }
                3 -> if (lunarDay == 10) HUNG_KINGS else null
                4 -> if (lunarDay == 15) VESAK else null
                5 -> if (lunarDay == 5) DOAN_NGO else null
                7 -> if (lunarDay == 15) VU_LAN else null
                8 -> if (lunarDay == 15) MID_AUTUMN else null
                12 -> if (lunarDay == 23) KITCHEN_GODS else null
                else -> null
            }
        }
    }
}
