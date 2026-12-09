package ws.xsoh.etar.lunar.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.TextView
import com.google.android.material.bottomsheet.BottomSheetDialog
import ws.xsoh.etar.lunar.VietnameseLunarDetails
import ws.xsoh.etar.lunar.VietnameseLunarEngine

/**
 * Bidirectional Solar <-> Lunar Date Converter bottom sheet ("Đổi ngày âm / dương").
 * Supports years 938–2999, dynamic Vietnamese leap month entries in Lunar -> Solar mode,
 * and a one-tap "Xem ngày này trên lịch" action jumping the main dashboard to the converted date.
 */
object DateConverterBottomSheet {

    private data class LunarMonthSlot(
        val month: Int,
        val isLeap: Boolean,
        val label: String
    )

    fun show(
        context: Context,
        initialJulianDay: Int,
        onJumpToJulianDay: (Int) -> Unit
    ) {
        val palette = LichVietThemePalette.resolve(context)
        val dp = { v: Float -> LichVietThemePalette.dp(context, v) }
        val dialog = BottomSheetDialog(context)

        // State
        var mode = 0 // 0 = Dương -> Âm, 1 = Âm -> Dương
        val initSolar = VietnameseLunarEngine.jdToDate(initialJulianDay)
        val initLunar = VietnameseLunarDetails.fromJulianDay(initialJulianDay).lunarDate

        var solarYear = initSolar.year.coerceIn(
            VietnameseLunarDetails.MIN_SUPPORTED_YEAR,
            VietnameseLunarDetails.MAX_SUPPORTED_YEAR
        )
        var solarMonth = initSolar.month
        var solarDay = initSolar.day

        var lunarYear = initLunar.lunarYear.coerceIn(
            VietnameseLunarDetails.MIN_SUPPORTED_YEAR,
            VietnameseLunarDetails.MAX_SUPPORTED_YEAR
        )
        var lunarMonth = initLunar.lunarMonth
        var lunarIsLeap = initLunar.isLeapMonth
        var lunarDay = initLunar.lunarDay

        var currentLunarSlots: List<LunarMonthSlot> = buildLunarMonthSlots(lunarYear)
        var resolvedTargetJd: Int = initialJulianDay

        val sheetRoot = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, dp(24f))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        sheetRoot.addView(LichVietUiHelpers.createDragHandle(context, palette))

        // Top Bar: Đóng | Đổi ngày âm / dương
        val header = FrameLayout(context).apply {
            setPadding(dp(16f), 0, dp(16f), dp(14f))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        header.addView(
            LichVietUiHelpers.createPillButton(context, "Đóng", palette) { dialog.dismiss() }.apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.START or Gravity.CENTER_VERTICAL
                )
            }
        )
        header.addView(TextView(context).apply {
            text = "Đổi ngày âm / dương"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(palette.textPrimary)
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        })
        sheetRoot.addView(header)

        val body = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16f), 0, dp(16f), 0)
        }

        // Wheel card
        val wheelCard = FrameLayout(context).apply {
            background = LichVietThemePalette.cardDrawable(context, palette.surfaceCard, palette.border, 18f)
            setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(14f)
                bottomMargin = dp(14f)
            }
        }

        // Center pill highlight bar behind pickers
        val centerHighlight = View(context).apply {
            background = LichVietThemePalette.pillDrawable(context, palette.surfacePill)
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(42f),
                Gravity.CENTER_VERTICAL
            )
        }
        wheelCard.addView(centerHighlight)

        val pickersRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val dayPicker = NumberPicker(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(184f), 0.9f)
        }
        val monthPicker = NumberPicker(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(184f), 1.45f)
        }
        val yearPicker = NumberPicker(context).apply {
            minValue = VietnameseLunarDetails.MIN_SUPPORTED_YEAR
            maxValue = VietnameseLunarDetails.MAX_SUPPORTED_YEAR
            layoutParams = LinearLayout.LayoutParams(0, dp(184f), 1.05f)
        }

        LichVietUiHelpers.styleNumberPicker(dayPicker, palette)
        LichVietUiHelpers.styleNumberPicker(monthPicker, palette)
        LichVietUiHelpers.styleNumberPicker(yearPicker, palette)

        pickersRow.addView(dayPicker)
        pickersRow.addView(monthPicker)
        pickersRow.addView(yearPicker)
        wheelCard.addView(pickersRow)

        // Result card
        val resultCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = LichVietThemePalette.cardDrawable(context, palette.surfaceCard, palette.border, 18f)
            setPadding(dp(18f), dp(16f), dp(18f), dp(8f))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(10f)
            }
        }

        val resultMainText = TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(palette.accentGold)
        }
        val resultSubText = TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(palette.textSecondary)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(4f)
            }
        }
        val jumpAction = TextView(context).apply {
            text = "Xem ngày này trên lịch"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(palette.accentTerracotta)
            gravity = Gravity.CENTER
            minHeight = dp(48f)
            background = LichVietThemePalette.rippleCardDrawable(
                context, Color.TRANSPARENT, Color.TRANSPARENT, palette.rippleColor, radiusDp = 12f, strokeWidthDp = 0f
            )
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setOnClickListener {
                if (resolvedTargetJd > 0) {
                    dialog.dismiss()
                    onJumpToJulianDay(resolvedTargetJd)
                }
            }
        }

        resultCard.addView(resultMainText)
        resultCard.addView(resultSubText)
        resultCard.addView(LichVietUiHelpers.dividerView(context, palette, marginVerticalDp = 12f))
        resultCard.addView(jumpAction)

        fun updateResultDisplay() {
            if (mode == 0) {
                val jd = VietnameseLunarEngine.jdFromDate(solarDay, solarMonth, solarYear)
                resolvedTargetJd = jd
                val details = VietnameseLunarDetails.fromJulianDay(jd)
                val ld = details.lunarDate
                val leapNote = if (ld.isLeapMonth) " (nhuận)" else ""
                resultMainText.text = "Ngày ${ld.lunarDay} tháng ${ld.lunarMonth}$leapNote năm ${ld.lunarYear}"
                resultSubText.text = "Năm ${ld.yearCanChi} · ${details.formattedMonthWithSize} · Ngày ${ld.dayCanChi}"
                // Keep lunar state synced if user flips tab
                lunarYear = ld.lunarYear.coerceIn(
                    VietnameseLunarDetails.MIN_SUPPORTED_YEAR,
                    VietnameseLunarDetails.MAX_SUPPORTED_YEAR
                )
                lunarMonth = ld.lunarMonth
                lunarIsLeap = ld.isLeapMonth
                lunarDay = ld.lunarDay
            } else {
                val solar = VietnameseLunarDetails.convertLunarToSolarOrNull(
                    lunarYear, lunarMonth, lunarDay, lunarIsLeap
                )
                if (solar != null) {
                    val jd = VietnameseLunarEngine.jdFromDate(solar.day, solar.month, solar.year)
                    resolvedTargetJd = jd
                    val details = VietnameseLunarDetails.fromJulianDay(jd)
                    resultMainText.text = LichVietUiHelpers.formatFullVietnameseSolarDate(jd)
                    resultSubText.text = "Năm ${details.lunarDate.yearCanChi} · Ngày ${details.lunarDate.dayCanChi} · ${details.dayQualityLabel}"
                    solarYear = solar.year.coerceIn(
                        VietnameseLunarDetails.MIN_SUPPORTED_YEAR,
                        VietnameseLunarDetails.MAX_SUPPORTED_YEAR
                    )
                    solarMonth = solar.month
                    solarDay = solar.day
                } else {
                    resolvedTargetJd = -1
                    resultMainText.text = "Ngày âm không tồn tại"
                    resultSubText.text = "Vui lòng chọn ngày hợp lệ trong tháng này."
                }
            }
        }

        fun configureWheelsForCurrentMode() {
            // Detach listeners while reconfiguring ranges to prevent spurious callbacks
            dayPicker.setOnValueChangedListener(null)
            monthPicker.setOnValueChangedListener(null)
            yearPicker.setOnValueChangedListener(null)

            if (mode == 0) {
                val solarMonths = Array(12) { i -> "tháng ${i + 1}" }
                yearPicker.value = solarYear
                monthPicker.displayedValues = null
                monthPicker.minValue = 1
                monthPicker.maxValue = 12
                monthPicker.displayedValues = solarMonths
                monthPicker.value = solarMonth

                val maxDay = LichVietUiHelpers.solarDaysInMonth(solarYear, solarMonth)
                solarDay = solarDay.coerceIn(1, maxDay)
                dayPicker.displayedValues = null
                dayPicker.minValue = 1
                dayPicker.maxValue = maxDay
                dayPicker.value = solarDay
            } else {
                yearPicker.value = lunarYear
                currentLunarSlots = buildLunarMonthSlots(lunarYear)
                var slotIdx = currentLunarSlots.indexOfFirst { it.month == lunarMonth && it.isLeap == lunarIsLeap }
                if (slotIdx < 0) {
                    slotIdx = currentLunarSlots.indexOfFirst { it.month == lunarMonth && !it.isLeap }.coerceAtLeast(0)
                    lunarIsLeap = false
                }
                monthPicker.displayedValues = null
                monthPicker.minValue = 0
                monthPicker.maxValue = currentLunarSlots.size - 1
                monthPicker.displayedValues = currentLunarSlots.map { it.label }.toTypedArray()
                monthPicker.value = slotIdx

                val maxDay = VietnameseLunarDetails.getLunarMonthLength(lunarYear, lunarMonth, lunarIsLeap)
                    .coerceIn(29, 30)
                lunarDay = lunarDay.coerceIn(1, maxDay)
                dayPicker.displayedValues = null
                dayPicker.minValue = 1
                dayPicker.maxValue = maxDay
                dayPicker.value = lunarDay
            }

            LichVietUiHelpers.styleNumberPicker(dayPicker, palette)
            LichVietUiHelpers.styleNumberPicker(monthPicker, palette)
            LichVietUiHelpers.styleNumberPicker(yearPicker, palette)

            dayPicker.setOnValueChangedListener { _, _, newVal ->
                if (mode == 0) solarDay = newVal else lunarDay = newVal
                updateResultDisplay()
            }
            monthPicker.setOnValueChangedListener { _, _, newVal ->
                if (mode == 0) {
                    solarMonth = newVal
                    val maxD = LichVietUiHelpers.solarDaysInMonth(solarYear, solarMonth)
                    if (solarDay > maxD) solarDay = maxD
                    dayPicker.maxValue = maxD
                    dayPicker.value = solarDay
                } else {
                    val slot = currentLunarSlots[newVal.coerceIn(0, currentLunarSlots.lastIndex)]
                    lunarMonth = slot.month
                    lunarIsLeap = slot.isLeap
                    val maxD = VietnameseLunarDetails.getLunarMonthLength(lunarYear, lunarMonth, lunarIsLeap)
                        .coerceIn(29, 30)
                    if (lunarDay > maxD) lunarDay = maxD
                    dayPicker.maxValue = maxD
                    dayPicker.value = lunarDay
                }
                updateResultDisplay()
            }
            yearPicker.setOnValueChangedListener { _, _, newVal ->
                if (mode == 0) {
                    solarYear = newVal
                    val maxD = LichVietUiHelpers.solarDaysInMonth(solarYear, solarMonth)
                    if (solarDay > maxD) solarDay = maxD
                    dayPicker.maxValue = maxD
                    dayPicker.value = solarDay
                    updateResultDisplay()
                } else {
                    lunarYear = newVal
                    configureWheelsForCurrentMode()
                    updateResultDisplay()
                }
            }
        }

        val (segmented, _) = LichVietUiHelpers.createSegmentedControl(
            context = context,
            palette = palette,
            leftLabel = "Dương → Âm",
            rightLabel = "Âm → Dương",
            initialIndex = 0
        ) { selectedIndex ->
            if (mode != selectedIndex) {
                mode = selectedIndex
                configureWheelsForCurrentMode()
                updateResultDisplay()
            }
        }

        body.addView(segmented)
        body.addView(wheelCard)
        body.addView(resultCard)
        body.addView(TextView(context).apply {
            text = "Hỗ trợ năm ${VietnameseLunarDetails.MIN_SUPPORTED_YEAR}–${VietnameseLunarDetails.MAX_SUPPORTED_YEAR}."
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setTextColor(palette.textSecondary)
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        })

        sheetRoot.addView(body)

        configureWheelsForCurrentMode()
        updateResultDisplay()

        LichVietUiHelpers.configureBottomSheetDialog(dialog, sheetRoot, palette, fullHeight = false)
        dialog.show()
    }

    private fun buildLunarMonthSlots(lunarYear: Int): List<LunarMonthSlot> {
        val leapMonth = VietnameseLunarEngine.getLeapMonth(lunarYear)
        val slots = ArrayList<LunarMonthSlot>(13)
        for (m in 1..12) {
            slots.add(LunarMonthSlot(m, false, "tháng $m"))
            if (m == leapMonth) {
                slots.add(LunarMonthSlot(m, true, "tháng $m nhuận"))
            }
        }
        return slots
    }
}
