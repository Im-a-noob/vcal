package ws.xsoh.etar.lunar.ui

import android.content.Context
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
 * Quick Solar Date Picker bottom sheet ("Chọn ngày") matching the Lịch Việt reference screenshot.
 */
object DateJumpBottomSheet {

    fun show(
        context: Context,
        initialJulianDay: Int,
        onDateChosen: (Int) -> Unit
    ) {
        val palette = LichVietThemePalette.resolve(context)
        val dp = { v: Float -> LichVietThemePalette.dp(context, v) }
        val dialog = BottomSheetDialog(context)

        val initSolar = VietnameseLunarEngine.jdToDate(initialJulianDay)
        var pickedYear = initSolar.year.coerceIn(
            VietnameseLunarDetails.MIN_SUPPORTED_YEAR,
            VietnameseLunarDetails.MAX_SUPPORTED_YEAR
        )
        var pickedMonth = initSolar.month
        var pickedDay = initSolar.day

        val sheetRoot = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, dp(24f))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        sheetRoot.addView(LichVietUiHelpers.createDragHandle(context, palette))

        // Wheel views declared before header so "Hôm nay" pill can reset them
        val dayPicker = NumberPicker(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(200f), 0.9f)
        }
        val monthPicker = NumberPicker(context).apply {
            minValue = 1
            maxValue = 12
            displayedValues = Array(12) { i -> "tháng ${i + 1}" }
            layoutParams = LinearLayout.LayoutParams(0, dp(200f), 1.3f)
        }
        val yearPicker = NumberPicker(context).apply {
            minValue = VietnameseLunarDetails.MIN_SUPPORTED_YEAR
            maxValue = VietnameseLunarDetails.MAX_SUPPORTED_YEAR
            layoutParams = LinearLayout.LayoutParams(0, dp(200f), 1.1f)
        }

        fun syncPickers() {
            val maxD = LichVietUiHelpers.solarDaysInMonth(pickedYear, pickedMonth)
            pickedDay = pickedDay.coerceIn(1, maxD)
            yearPicker.value = pickedYear
            monthPicker.value = pickedMonth
            dayPicker.minValue = 1
            dayPicker.maxValue = maxD
            dayPicker.value = pickedDay
        }

        // Top Bar: Đóng | Hôm nay | Chọn ngày | Xong
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14f), 0, dp(14f), dp(14f))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        header.addView(LichVietUiHelpers.createPillButton(context, "Đóng", palette) {
            dialog.dismiss()
        })

        header.addView(
            LichVietUiHelpers.createPillButton(context, "Hôm nay", palette) {
                val today = VietnameseLunarEngine.jdToDate(LichVietUiHelpers.todayJulianDay())
                pickedYear = today.year
                pickedMonth = today.month
                pickedDay = today.day
                syncPickers()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginStart = dp(8f)
                }
            }
        )

        header.addView(TextView(context).apply {
            text = "Chọn ngày"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(palette.textPrimary)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })

        header.addView(
            LichVietUiHelpers.createPillButton(
                context = context,
                label = "Xong",
                palette = palette,
                textColor = palette.accentTerracotta
            ) {
                val jd = VietnameseLunarEngine.jdFromDate(pickedDay, pickedMonth, pickedYear)
                dialog.dismiss()
                onDateChosen(jd)
            }
        )
        sheetRoot.addView(header)

        // Wheel picker frame with full-width rounded selection bar
        val wheelBox = FrameLayout(context).apply {
            setPadding(dp(16f), dp(8f), dp(16f), dp(8f))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        wheelBox.addView(View(context).apply {
            background = LichVietThemePalette.pillDrawable(context, palette.surfacePill)
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(44f),
                Gravity.CENTER_VERTICAL
            )
        })

        val pickersRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        LichVietUiHelpers.styleNumberPicker(dayPicker, palette)
        LichVietUiHelpers.styleNumberPicker(monthPicker, palette)
        LichVietUiHelpers.styleNumberPicker(yearPicker, palette)
        syncPickers()

        dayPicker.setOnValueChangedListener { _, _, newVal -> pickedDay = newVal }
        monthPicker.setOnValueChangedListener { _, _, newVal ->
            pickedMonth = newVal
            syncPickers()
        }
        yearPicker.setOnValueChangedListener { _, _, newVal ->
            pickedYear = newVal
            syncPickers()
        }

        pickersRow.addView(dayPicker)
        pickersRow.addView(monthPicker)
        pickersRow.addView(yearPicker)
        wheelBox.addView(pickersRow)
        sheetRoot.addView(wheelBox)

        LichVietUiHelpers.configureBottomSheetDialog(dialog, sheetRoot, palette, fullHeight = false)
        dialog.show()
    }
}
