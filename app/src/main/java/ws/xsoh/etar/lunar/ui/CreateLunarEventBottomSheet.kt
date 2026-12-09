package ws.xsoh.etar.lunar.ui

import android.app.TimePickerDialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.SwitchCompat
import androidx.core.widget.NestedScrollView
import com.google.android.material.bottomsheet.BottomSheetDialog
import ws.xsoh.etar.lunar.LunarEventRepository
import ws.xsoh.etar.lunar.VietnameseLunarDetails
import ws.xsoh.etar.lunar.VietnameseLunarEngine
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Create Solar or Lunar Event bottom sheet ("Tạo sự kiện") supporting yearly lunar recurrence
 * (e.g., ngày giỗ), leap months, reminders, and automatic synchronization with Etar's Calendar Provider.
 */
object CreateLunarEventBottomSheet {

    private data class ReminderOption(val minutes: Int, val label: String)

    private val REMINDER_OPTIONS = listOf(
        ReminderOption(-1, "Không nhắc"),
        ReminderOption(0, "Đúng giờ sự kiện"),
        ReminderOption(15, "Trước 15 phút"),
        ReminderOption(60, "Trước 1 giờ"),
        ReminderOption(1440, "Trước 1 ngày")
    )

    private data class LunarMonthChoice(val month: Int, val isLeap: Boolean, val label: String)

    fun show(
        context: Context,
        initialJulianDay: Int,
        onEventCreated: (targetJulianDay: Int) -> Unit
    ) {
        val palette = LichVietThemePalette.resolve(context)
        val dp = { v: Float -> LichVietThemePalette.dp(context, v) }
        val dialog = BottomSheetDialog(context)
        val ioExecutor = Executors.newSingleThreadExecutor()
        val mainHandler = Handler(Looper.getMainLooper())

        dialog.setOnDismissListener { ioExecutor.shutdownNow() }

        val initSolar = VietnameseLunarEngine.jdToDate(initialJulianDay)
        val initLunar = VietnameseLunarDetails.fromJulianDay(initialJulianDay).lunarDate

        // Form state
        var isLunar = false
        var solarYear = initSolar.year
        var solarMonth = initSolar.month
        var solarDay = initSolar.day

        var lunarYear = initLunar.lunarYear
        var lunarMonth = initLunar.lunarMonth
        var lunarDay = initLunar.lunarDay
        var lunarIsLeap = initLunar.isLeapMonth

        var pickedHour = 9
        var pickedMinute = 0
        var repeatYearly = false
        var reminderIndex = 0 // default: Không nhắc
        var isSaving = false

        val sheetRoot = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        sheetRoot.addView(LichVietUiHelpers.createDragHandle(context, palette))

        // Forward references for header Save button
        lateinit var titleInput: EditText
        lateinit var notesInput: EditText
        lateinit var saveBtn: TextView

        // Top Bar: Hủy | Tạo sự kiện | Lưu
        val header = FrameLayout(context).apply {
            setPadding(dp(16f), 0, dp(16f), dp(12f))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        header.addView(
            LichVietUiHelpers.createPillButton(context, "Hủy", palette) {
                dialog.dismiss()
            }.apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.START or Gravity.CENTER_VERTICAL
                )
            }
        )

        header.addView(TextView(context).apply {
            text = "Tạo sự kiện"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(palette.textPrimary)
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        })

        saveBtn = LichVietUiHelpers.createPillButton(
            context = context,
            label = "Lưu",
            palette = palette,
            textColor = palette.textMuted
        ) {
            if (isSaving) return@createPillButton
            val title = titleInput.text.toString().trim()
            if (title.isEmpty()) {
                Toast.makeText(context, "Vui lòng nhập tên sự kiện", Toast.LENGTH_SHORT).show()
                return@createPillButton
            }
            val notes = notesInput.text.toString().trim()
            val chosenYear = if (isLunar) lunarYear else solarYear
            val chosenMonth = if (isLunar) lunarMonth else solarMonth
            val chosenDay = if (isLunar) lunarDay else solarDay
            val chosenLeap = if (isLunar) lunarIsLeap else false
            val reminderMinutes = REMINDER_OPTIONS[reminderIndex].minutes

            // Resolve target Julian day for jump feedback
            val targetJd = if (isLunar) {
                val resolvedSolar = VietnameseLunarDetails.convertLunarToSolarOrNull(
                    chosenYear, chosenMonth, chosenDay, chosenLeap
                )
                if (resolvedSolar == null) {
                    Toast.makeText(context, "Ngày âm lịch đã chọn không tồn tại trong năm $chosenYear", Toast.LENGTH_SHORT).show()
                    return@createPillButton
                }
                VietnameseLunarEngine.jdFromDate(resolvedSolar.day, resolvedSolar.month, resolvedSolar.year)
            } else {
                VietnameseLunarEngine.jdFromDate(chosenDay, chosenMonth, chosenYear)
            }

            isSaving = true
            saveBtn.text = "..."
            ioExecutor.execute {
                val (syncedProvider, _) = LunarEventRepository.createEvent(
                    context = context.applicationContext,
                    title = title,
                    notes = notes,
                    isLunar = isLunar,
                    year = chosenYear,
                    month = chosenMonth,
                    day = chosenDay,
                    isLeapMonth = chosenLeap,
                    hour = pickedHour,
                    minute = pickedMinute,
                    repeatYearly = repeatYearly,
                    reminderMinutes = reminderMinutes
                )
                mainHandler.post {
                    val msg = when {
                        isLunar && syncedProvider -> "Đã lưu sự kiện Âm lịch & đồng bộ lịch hệ thống"
                        isLunar -> "Đã lưu sự kiện Âm lịch trên thiết bị"
                        syncedProvider -> "Đã lưu sự kiện vào lịch hệ thống"
                        else -> "Đã lưu sự kiện trên thiết bị"
                    }
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    dialog.dismiss()
                    onEventCreated(targetJd)
                }
            }
        }.apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.END or Gravity.CENTER_VERTICAL
            )
        }
        header.addView(saveBtn)
        sheetRoot.addView(header)

        // Scrollable form body
        val scroll = NestedScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        val body = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16f), dp(4f), dp(16f), dp(32f))
        }

        fun sectionTitle(text: String): TextView = TextView(context).apply {
            this.text = text
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(palette.textSecondary)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(12f)
                bottomMargin = dp(8f)
                marginStart = dp(4f)
            }
        }

        // --- Section 1: Sự kiện ---
        body.addView(sectionTitle("Sự kiện"))

        val eventCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = LichVietThemePalette.cardDrawable(context, palette.surfaceCard, palette.border, 18f)
            setPadding(dp(16f), dp(6f), dp(16f), dp(8f))
        }

        titleInput = EditText(context).apply {
            hint = "Tên sự kiện"
            setTextColor(palette.textPrimary)
            setHintTextColor(palette.textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            background = null
            minHeight = dp(48f)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    val hasTitle = !s.isNullOrBlank()
                    saveBtn.setTextColor(if (hasTitle) palette.accentTerracotta else palette.textMuted)
                }
            })
        }
        eventCard.addView(titleInput)
        eventCard.addView(LichVietUiHelpers.dividerView(context, palette))

        notesInput = EditText(context).apply {
            hint = "Ghi chú (không bắt buộc)"
            setTextColor(palette.textPrimary)
            setHintTextColor(palette.textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            background = null
            minLines = 2
            maxLines = 4
            gravity = Gravity.TOP or Gravity.START
            setPadding(0, dp(10f), 0, dp(8f))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        }
        eventCard.addView(notesInput)
        body.addView(eventCard)

        // --- Section 2: Thời gian ---
        body.addView(sectionTitle("Thời gian"))

        val timeCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = LichVietThemePalette.cardDrawable(context, palette.surfaceCard, palette.border, 18f)
            setPadding(dp(16f), dp(14f), dp(16f), dp(6f))
        }

        lateinit var dateValuePill: TextView
        lateinit var timeValuePill: TextView

        fun updateDatePillText() {
            dateValuePill.text = if (isLunar) {
                val leapTag = if (lunarIsLeap) " nhuận" else ""
                "Ngày $lunarDay tháng $lunarMonth$leapTag, $lunarYear ÂL"
            } else {
                "$solarDay tháng $solarMonth, $solarYear"
            }
        }

        fun updateTimePillText() {
            timeValuePill.text = String.format(Locale.US, "%02d:%02d", pickedHour, pickedMinute)
        }

        val (calTypeToggle, _) = LichVietUiHelpers.createSegmentedControl(
            context = context,
            palette = palette,
            leftLabel = "Dương lịch",
            rightLabel = "Âm lịch",
            initialIndex = 0
        ) { idx ->
            isLunar = (idx == 1)
            updateDatePillText()
        }
        timeCard.addView(calTypeToggle)
        timeCard.addView(LichVietUiHelpers.dividerView(context, palette, marginVerticalDp = 10f))

        // Row: Ngày
        val dateRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(48f)
        }
        dateRow.addView(TextView(context).apply {
            text = "Ngày"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
            setTextColor(palette.textPrimary)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        dateValuePill = TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(palette.textPrimary)
            setPadding(dp(14f), dp(8f), dp(14f), dp(8f))
            background = LichVietThemePalette.pillDrawable(
                context, palette.surfacePill, palette.border, palette.rippleColor
            )
            isClickable = true
            isFocusable = true
            setOnClickListener {
                if (isLunar) {
                    showLunarDatePickerDialog(
                        context = context,
                        palette = palette,
                        initYear = lunarYear,
                        initMonth = lunarMonth,
                        initDay = lunarDay,
                        initLeap = lunarIsLeap
                    ) { y, m, d, leap ->
                        lunarYear = y
                        lunarMonth = m
                        lunarDay = d
                        lunarIsLeap = leap
                        updateDatePillText()
                    }
                } else {
                    val curJd = VietnameseLunarEngine.jdFromDate(solarDay, solarMonth, solarYear)
                    DateJumpBottomSheet.show(context, curJd) { chosenJd ->
                        val s = VietnameseLunarEngine.jdToDate(chosenJd)
                        solarYear = s.year
                        solarMonth = s.month
                        solarDay = s.day
                        updateDatePillText()
                    }
                }
            }
        }
        dateRow.addView(dateValuePill)
        timeCard.addView(dateRow)
        timeCard.addView(LichVietUiHelpers.dividerView(context, palette, marginVerticalDp = 6f))

        // Row: Giờ diễn ra
        val hourRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(48f)
        }
        hourRow.addView(TextView(context).apply {
            text = "Giờ diễn ra"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
            setTextColor(palette.textPrimary)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        timeValuePill = TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(palette.textPrimary)
            setPadding(dp(16f), dp(8f), dp(16f), dp(8f))
            background = LichVietThemePalette.pillDrawable(
                context, palette.surfacePill, palette.border, palette.rippleColor
            )
            isClickable = true
            isFocusable = true
            setOnClickListener {
                TimePickerDialog(
                    context,
                    { _, h, m ->
                        pickedHour = h
                        pickedMinute = m
                        updateTimePillText()
                    },
                    pickedHour,
                    pickedMinute,
                    true
                ).show()
            }
        }
        hourRow.addView(timeValuePill)
        timeCard.addView(hourRow)
        timeCard.addView(LichVietUiHelpers.dividerView(context, palette, marginVerticalDp = 6f))

        // Row: Lặp lại hằng năm
        val repeatRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(48f)
        }
        repeatRow.addView(TextView(context).apply {
            text = "Lặp lại hằng năm"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
            setTextColor(palette.textPrimary)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        val repeatSwitch = SwitchCompat(context).apply {
            isChecked = repeatYearly
            thumbTintList = ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                intArrayOf(Color.WHITE, palette.textSecondary)
            )
            trackTintList = ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                intArrayOf(palette.accentTerracotta, palette.surfacePill)
            )
            setOnCheckedChangeListener { _, checked -> repeatYearly = checked }
        }
        repeatRow.addView(repeatSwitch)
        timeCard.addView(repeatRow)
        body.addView(timeCard)

        body.addView(TextView(context).apply {
            text = "Khi lặp hằng năm, năm không có ngày hoặc tháng nhuận đã chọn sẽ được bỏ qua."
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setTextColor(palette.textSecondary)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(8f)
                marginStart = dp(4f)
                marginEnd = dp(4f)
            }
        })

        // --- Section 3: Lời nhắc ---
        body.addView(sectionTitle("Lời nhắc"))

        val reminderCard = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = LichVietThemePalette.rippleCardDrawable(
                context, palette.surfaceCard, palette.border, palette.rippleColor, radiusDp = 18f
            )
            setPadding(dp(16f), dp(14f), dp(16f), dp(14f))
            minimumHeight = dp(54f)
            isClickable = true
            isFocusable = true
        }

        reminderCard.addView(TextView(context).apply {
            text = "Nhắc lịch"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
            setTextColor(palette.textPrimary)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })

        val reminderValueView = TextView(context).apply {
            text = "${REMINDER_OPTIONS[reminderIndex].label} ⌄"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(palette.textSecondary)
        }
        reminderCard.addView(reminderValueView)

        reminderCard.setOnClickListener {
            val labels = REMINDER_OPTIONS.map { it.label }.toTypedArray()
            AlertDialog.Builder(context)
                .setTitle("Chọn thời gian nhắc lịch")
                .setSingleChoiceItems(labels, reminderIndex) { d, which ->
                    reminderIndex = which
                    reminderValueView.text = "${REMINDER_OPTIONS[reminderIndex].label} ⌄"
                    d.dismiss()
                }
                .setNegativeButton("Đóng", null)
                .show()
        }
        body.addView(reminderCard)

        body.addView(TextView(context).apply {
            text = "Nhắc trước vào cùng giờ đã chọn. Sự kiện sẽ tự động đồng bộ vào lịch hệ thống của Etar."
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setTextColor(palette.textSecondary)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(8f)
                marginStart = dp(4f)
                marginEnd = dp(4f)
            }
        })

        updateDatePillText()
        updateTimePillText()

        scroll.addView(body)
        sheetRoot.addView(scroll)

        LichVietUiHelpers.configureBottomSheetDialog(dialog, sheetRoot, palette, fullHeight = true)
        dialog.show()
    }

    private fun showLunarDatePickerDialog(
        context: Context,
        palette: LichVietPalette,
        initYear: Int,
        initMonth: Int,
        initDay: Int,
        initLeap: Boolean,
        onChosen: (year: Int, month: Int, day: Int, isLeap: Boolean) -> Unit
    ) {
        val dp = { v: Float -> LichVietThemePalette.dp(context, v) }
        val pickerDialog = BottomSheetDialog(context)

        var y = initYear.coerceIn(VietnameseLunarDetails.MIN_SUPPORTED_YEAR, VietnameseLunarDetails.MAX_SUPPORTED_YEAR)
        var m = initMonth
        var leap = initLeap
        var d = initDay

        fun buildSlots(yr: Int): List<LunarMonthChoice> {
            val leapM = VietnameseLunarEngine.getLeapMonth(yr)
            val list = ArrayList<LunarMonthChoice>(13)
            for (mo in 1..12) {
                list.add(LunarMonthChoice(mo, false, "tháng $mo"))
                if (mo == leapM) {
                    list.add(LunarMonthChoice(mo, true, "tháng $mo nhuận"))
                }
            }
            return list
        }

        var slots = buildSlots(y)

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, dp(24f))
        }
        root.addView(LichVietUiHelpers.createDragHandle(context, palette))

        val header = FrameLayout(context).apply {
            setPadding(dp(16f), 0, dp(16f), dp(12f))
        }
        header.addView(
            LichVietUiHelpers.createPillButton(context, "Đóng", palette) { pickerDialog.dismiss() }.apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.START or Gravity.CENTER_VERTICAL
                )
            }
        )
        header.addView(TextView(context).apply {
            text = "Chọn ngày Âm lịch"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(palette.textPrimary)
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        })
        header.addView(
            LichVietUiHelpers.createPillButton(
                context, "Xong", palette, textColor = palette.accentTerracotta
            ) {
                pickerDialog.dismiss()
                onChosen(y, m, d, leap)
            }.apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.END or Gravity.CENTER_VERTICAL
                )
            }
        )
        root.addView(header)

        val wheelBox = FrameLayout(context).apply {
            setPadding(dp(16f), dp(8f), dp(16f), dp(8f))
        }
        wheelBox.addView(View(context).apply {
            background = LichVietThemePalette.pillDrawable(context, palette.surfacePill)
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(44f),
                Gravity.CENTER_VERTICAL
            )
        })

        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val dayPicker = NumberPicker(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(196f), 0.9f)
        }
        val monthPicker = NumberPicker(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(196f), 1.45f)
        }
        val yearPicker = NumberPicker(context).apply {
            minValue = VietnameseLunarDetails.MIN_SUPPORTED_YEAR
            maxValue = VietnameseLunarDetails.MAX_SUPPORTED_YEAR
            layoutParams = LinearLayout.LayoutParams(0, dp(196f), 1.05f)
        }

        fun refreshWheels() {
            dayPicker.setOnValueChangedListener(null)
            monthPicker.setOnValueChangedListener(null)
            yearPicker.setOnValueChangedListener(null)

            yearPicker.value = y
            slots = buildSlots(y)
            var idx = slots.indexOfFirst { it.month == m && it.isLeap == leap }
            if (idx < 0) {
                idx = slots.indexOfFirst { it.month == m && !it.isLeap }.coerceAtLeast(0)
                leap = false
            }
            monthPicker.displayedValues = null
            monthPicker.minValue = 0
            monthPicker.maxValue = slots.size - 1
            monthPicker.displayedValues = slots.map { it.label }.toTypedArray()
            monthPicker.value = idx

            val maxD = VietnameseLunarDetails.getLunarMonthLength(y, m, leap).coerceIn(29, 30)
            d = d.coerceIn(1, maxD)
            dayPicker.displayedValues = null
            dayPicker.minValue = 1
            dayPicker.maxValue = maxD
            dayPicker.value = d

            LichVietUiHelpers.styleNumberPicker(dayPicker, palette)
            LichVietUiHelpers.styleNumberPicker(monthPicker, palette)
            LichVietUiHelpers.styleNumberPicker(yearPicker, palette)

            dayPicker.setOnValueChangedListener { _, _, newVal -> d = newVal }
            monthPicker.setOnValueChangedListener { _, _, newVal ->
                val chosen = slots[newVal.coerceIn(0, slots.lastIndex)]
                m = chosen.month
                leap = chosen.isLeap
                val len = VietnameseLunarDetails.getLunarMonthLength(y, m, leap).coerceIn(29, 30)
                if (d > len) d = len
                dayPicker.maxValue = len
                dayPicker.value = d
            }
            yearPicker.setOnValueChangedListener { _, _, newVal ->
                y = newVal
                refreshWheels()
            }
        }

        refreshWheels()
        row.addView(dayPicker)
        row.addView(monthPicker)
        row.addView(yearPicker)
        wheelBox.addView(row)
        root.addView(wheelBox)

        LichVietUiHelpers.configureBottomSheetDialog(pickerDialog, root, palette, fullHeight = false)
        pickerDialog.show()
    }
}
