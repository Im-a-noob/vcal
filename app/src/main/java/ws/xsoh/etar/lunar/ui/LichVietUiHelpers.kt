package ws.xsoh.etar.lunar.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.TextView
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import ws.xsoh.etar.lunar.VietnameseLunarEngine
import java.util.Calendar
import java.util.Locale

/**
 * Shared UI building blocks for the Lịch Việt dashboard and bottom sheets.
 */
internal object LichVietUiHelpers {

    private val WEEKDAY_FULL = arrayOf(
        "Chủ nhật", "Thứ hai", "Thứ ba", "Thứ tư", "Thứ năm", "Thứ sáu", "Thứ bảy"
    )

    fun todayJulianDay(): Int {
        val cal = Calendar.getInstance()
        return VietnameseLunarEngine.jdFromDate(
            cal.get(Calendar.DAY_OF_MONTH),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.YEAR)
        )
    }

    fun weekdayNameFromJulianDay(jd: Int): String {
        // Julian day 0 was Monday; (jd + 1) % 7 maps 0 = Sunday .. 6 = Saturday
        val idx = ((jd + 1) % 7 + 7) % 7
        return WEEKDAY_FULL[idx]
    }

    fun formatFullVietnameseSolarDate(jd: Int): String {
        val s = VietnameseLunarEngine.jdToDate(jd)
        val weekday = weekdayNameFromJulianDay(jd)
        return "$weekday, ngày ${s.day} tháng ${s.month} năm ${s.year}"
    }

    fun formatSolarSlash(jd: Int): String {
        val s = VietnameseLunarEngine.jdToDate(jd)
        return String.format(Locale.US, "%02d/%02d/%04d", s.day, s.month, s.year)
    }

    fun solarDaysInMonth(year: Int, month: Int): Int {
        return when (month) {
            1, 3, 5, 7, 8, 10, 12 -> 31
            4, 6, 9, 11 -> 30
            2 -> if ((year % 4 == 0 && year % 100 != 0) || year % 400 == 0) 29 else 28
            else -> 30
        }
    }

    fun createDragHandle(context: Context, palette: LichVietPalette): View {
        val dp = { v: Float -> LichVietThemePalette.dp(context, v) }
        return View(context).apply {
            background = LichVietThemePalette.pillDrawable(context, palette.textMuted)
            layoutParams = LinearLayout.LayoutParams(dp(40f), dp(4f)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(10f)
                bottomMargin = dp(12f)
            }
        }
    }

    fun createPillButton(
        context: Context,
        label: String,
        palette: LichVietPalette,
        textColor: Int = palette.textPrimary,
        fillColor: Int = palette.surfacePill,
        strokeColor: Int = palette.border,
        onClick: () -> Unit
    ): TextView {
        val dp = { v: Float -> LichVietThemePalette.dp(context, v) }
        return TextView(context).apply {
            text = label
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(textColor)
            gravity = Gravity.CENTER
            minHeight = dp(40f)
            minWidth = dp(64f)
            setPadding(dp(16f), dp(8f), dp(16f), dp(8f))
            background = LichVietThemePalette.pillDrawable(
                context = context,
                fillColor = fillColor,
                strokeColor = strokeColor,
                rippleColor = palette.rippleColor
            )
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }
    }

    /**
     * Creates a 2-option segmented toggle matching the Lịch Việt reference screenshots.
     * Returns the container view plus an updater lambda `(selectedIndex: Int) -> Unit`.
     */
    fun createSegmentedControl(
        context: Context,
        palette: LichVietPalette,
        leftLabel: String,
        rightLabel: String,
        initialIndex: Int = 0,
        onSelect: (Int) -> Unit
    ): Pair<LinearLayout, (Int) -> Unit> {
        val dp = { v: Float -> LichVietThemePalette.dp(context, v) }
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(4f), dp(4f), dp(4f), dp(4f))
            background = LichVietThemePalette.pillDrawable(
                context = context,
                fillColor = palette.surfaceSegmentBg,
                strokeColor = palette.border
            )
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(46f)
            )
        }

        val leftTab = TextView(context).apply {
            text = leftLabel
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        }

        val rightTab = TextView(context).apply {
            text = rightLabel
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        }

        fun renderState(index: Int) {
            val activeBg = LichVietThemePalette.pillDrawable(
                context = context,
                fillColor = palette.surfaceSegmentSelected,
                strokeColor = Color.TRANSPARENT,
                rippleColor = palette.rippleColor
            )
            val inactiveBg = LichVietThemePalette.pillDrawable(
                context = context,
                fillColor = Color.TRANSPARENT,
                strokeColor = Color.TRANSPARENT,
                rippleColor = palette.rippleColor
            )
            if (index == 0) {
                leftTab.background = activeBg
                leftTab.setTextColor(palette.textPrimary)
                leftTab.setTypeface(Typeface.DEFAULT, Typeface.BOLD)
                rightTab.background = inactiveBg
                rightTab.setTextColor(palette.textSecondary)
                rightTab.setTypeface(Typeface.DEFAULT, Typeface.NORMAL)
            } else {
                leftTab.background = inactiveBg
                leftTab.setTextColor(palette.textSecondary)
                leftTab.setTypeface(Typeface.DEFAULT, Typeface.NORMAL)
                rightTab.background = activeBg
                rightTab.setTextColor(palette.textPrimary)
                rightTab.setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            }
        }

        renderState(initialIndex)
        leftTab.setOnClickListener {
            renderState(0)
            onSelect(0)
        }
        rightTab.setOnClickListener {
            renderState(1)
            onSelect(1)
        }

        container.addView(leftTab)
        container.addView(rightTab)
        return Pair(container, ::renderState)
    }

    /**
     * Styles an Android [NumberPicker] cleanly for Light, Dark, and Pure Black themes.
     */
    fun styleNumberPicker(picker: NumberPicker, palette: LichVietPalette) {
        picker.descendantFocusability = NumberPicker.FOCUS_BLOCK_DESCENDANTS
        picker.wrapSelectorWheel = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            picker.textColor = palette.textPrimary
            picker.selectionDividerHeight = 0
            picker.textSize = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP,
                18f,
                picker.resources.displayMetrics
            )
        } else {
            for (i in 0 until picker.childCount) {
                val child = picker.getChildAt(i)
                if (child is EditText) {
                    child.setTextColor(palette.textPrimary)
                    child.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                }
            }
            try {
                val wheelPaintField = NumberPicker::class.java.getDeclaredField("mSelectorWheelPaint")
                wheelPaintField.isAccessible = true
                (wheelPaintField.get(picker) as? Paint)?.color = palette.textPrimary
                val dividerField = NumberPicker::class.java.getDeclaredField("mSelectionDivider")
                dividerField.isAccessible = true
                dividerField.set(picker, ColorDrawable(Color.TRANSPARENT))
            } catch (_: Exception) {
                // Safe fallback on OEM ROMs where internal fields differ
            }
        }
    }

    /**
     * Configures a [BottomSheetDialog] with transparent sheet chrome, rounded top corners,
     * and expanded behavior so content renders crisply on phones and tablets.
     */
    fun configureBottomSheetDialog(
        dialog: BottomSheetDialog,
        contentRoot: View,
        palette: LichVietPalette,
        fullHeight: Boolean = false
    ) {
        contentRoot.background = LichVietThemePalette.topRoundedSheetDrawable(
            dialog.context,
            palette.sheetBackground,
            radiusDp = 24f
        )
        dialog.setContentView(contentRoot)
        dialog.setOnShowListener {
            val bottomSheet = dialog.findViewById<FrameLayout>(
                com.google.android.material.R.id.design_bottom_sheet
            ) ?: return@setOnShowListener
            bottomSheet.setBackgroundColor(Color.TRANSPARENT)
            val behavior = BottomSheetBehavior.from(bottomSheet)
            behavior.skipCollapsed = true
            behavior.state = BottomSheetBehavior.STATE_EXPANDED
            if (fullHeight) {
                val maxH = (dialog.context.resources.displayMetrics.heightPixels * 0.90f).toInt()
                bottomSheet.layoutParams = bottomSheet.layoutParams.apply {
                    height = maxH
                }
            }
        }
    }

    fun dividerView(context: Context, palette: LichVietPalette, marginVerticalDp: Float = 0f): View {
        val dp = { v: Float -> LichVietThemePalette.dp(context, v) }
        return View(context).apply {
            setBackgroundColor(palette.gridDivider)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(1f).coerceAtLeast(1)
            ).apply {
                if (marginVerticalDp > 0f) {
                    topMargin = dp(marginVerticalDp)
                    bottomMargin = dp(marginVerticalDp)
                }
            }
        }
    }

    fun tintIconColorStateList(color: Int): ColorStateList = ColorStateList.valueOf(color)
}
