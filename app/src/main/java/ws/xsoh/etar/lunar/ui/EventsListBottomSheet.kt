package ws.xsoh.etar.lunar.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.widget.NestedScrollView
import com.google.android.material.bottomsheet.BottomSheetDialog
import ws.xsoh.etar.lunar.DayEventSummary
import ws.xsoh.etar.lunar.FixedHolidayItem
import ws.xsoh.etar.lunar.LunarEventRepository
import ws.xsoh.etar.lunar.VietnameseLunarDetails
import ws.xsoh.etar.lunar.VietnameseLunarEngine
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Yearly Events sheet ("Sự kiện") with segmented tabs:
 * - "Cá nhân": Personal events from Calendar Provider + Lunar recurring rules for the chosen year.
 * - "Cố định": Fixed Vietnamese Solar & Lunar holidays resolved to exact solar dates for that year.
 */
object EventsListBottomSheet {

    fun show(
        context: Context,
        initialYear: Int,
        onJumpToDate: (Int) -> Unit,
        onRequestCreateEvent: () -> Unit,
        onEventsMutated: () -> Unit
    ) {
        val palette = LichVietThemePalette.resolve(context)
        val dp = { v: Float -> LichVietThemePalette.dp(context, v) }
        val dialog = BottomSheetDialog(context)
        val ioExecutor = Executors.newSingleThreadExecutor()
        val mainHandler = Handler(Looper.getMainLooper())

        var selectedTab = 0 // 0 = Cá nhân, 1 = Cố định
        var displayYear = initialYear.coerceIn(
            VietnameseLunarDetails.MIN_SUPPORTED_YEAR,
            VietnameseLunarDetails.MAX_SUPPORTED_YEAR
        )
        var loadGen = 0

        dialog.setOnDismissListener {
            ioExecutor.shutdownNow()
        }

        val sheetRoot = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        sheetRoot.addView(LichVietUiHelpers.createDragHandle(context, palette))

        // Top Bar: Đóng | Sự kiện | Hôm nay | +
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16f), 0, dp(16f), dp(12f))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        header.addView(LichVietUiHelpers.createPillButton(context, "Đóng", palette) {
            dialog.dismiss()
        })

        header.addView(TextView(context).apply {
            text = "Sự kiện"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(palette.textPrimary)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })

        val yearLabel = TextView(context).apply {
            text = displayYear.toString()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(palette.textPrimary)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val listContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16f), dp(4f), dp(16f), dp(28f))
        }

        lateinit var renderContent: () -> Unit

        header.addView(LichVietUiHelpers.createPillButton(context, "Hôm nay", palette) {
            val todaySolar = VietnameseLunarEngine.jdToDate(LichVietUiHelpers.todayJulianDay())
            displayYear = todaySolar.year
            yearLabel.text = displayYear.toString()
            renderContent()
        })

        val plusBtn = TextView(context).apply {
            text = "+"
            contentDescription = "Tạo sự kiện mới"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            setTypeface(Typeface.DEFAULT, Typeface.NORMAL)
            setTextColor(palette.accentTerracotta)
            gravity = Gravity.CENTER
            background = LichVietThemePalette.pillDrawable(
                context, palette.surfacePill, palette.border, palette.rippleColor
            )
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(dp(42f), dp(42f)).apply {
                marginStart = dp(8f)
            }
            setOnClickListener {
                dialog.dismiss()
                onRequestCreateEvent()
            }
        }
        header.addView(plusBtn)
        sheetRoot.addView(header)

        // Segmented tabs: Cá nhân | Cố định
        val tabWrapper = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16f), 0, dp(16f), dp(6f))
        }
        val (segmented, _) = LichVietUiHelpers.createSegmentedControl(
            context = context,
            palette = palette,
            leftLabel = "Cá nhân",
            rightLabel = "Cố định",
            initialIndex = 0
        ) { idx ->
            if (selectedTab != idx) {
                selectedTab = idx
                renderContent()
            }
        }
        tabWrapper.addView(segmented)

        // Sync status caption
        val hasSystemCal = LunarEventRepository.getDefaultWritableCalendar(context) != null
        val statusCaption = TextView(context).apply {
            text = if (hasSystemCal) {
                "Đồng bộ lịch hệ thống · Lưu sự kiện Âm lịch cục bộ"
            } else {
                "Lưu trên thiết bị · Chưa có đồng bộ đám mây"
            }
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setTextColor(palette.textSecondary)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(10f)
            }
        }
        tabWrapper.addView(statusCaption)

        // Year switcher: < YYYY >
        val yearRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(48f)
            ).apply {
                topMargin = dp(6f)
            }
        }

        val prevYearBtn = TextView(context).apply {
            text = "‹"
            contentDescription = "Năm trước"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
            setTextColor(palette.accentTerracotta)
            gravity = Gravity.CENTER
            background = LichVietThemePalette.pillDrawable(context, Color.TRANSPARENT, rippleColor = palette.rippleColor)
            layoutParams = LinearLayout.LayoutParams(dp(48f), dp(48f))
            setOnClickListener {
                if (displayYear > VietnameseLunarDetails.MIN_SUPPORTED_YEAR) {
                    displayYear--
                    yearLabel.text = displayYear.toString()
                    renderContent()
                }
            }
        }
        val nextYearBtn = TextView(context).apply {
            text = "›"
            contentDescription = "Năm sau"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
            setTextColor(palette.accentTerracotta)
            gravity = Gravity.CENTER
            background = LichVietThemePalette.pillDrawable(context, Color.TRANSPARENT, rippleColor = palette.rippleColor)
            layoutParams = LinearLayout.LayoutParams(dp(48f), dp(48f))
            setOnClickListener {
                if (displayYear < VietnameseLunarDetails.MAX_SUPPORTED_YEAR) {
                    displayYear++
                    yearLabel.text = displayYear.toString()
                    renderContent()
                }
            }
        }
        yearRow.addView(prevYearBtn)
        yearRow.addView(yearLabel)
        yearRow.addView(nextYearBtn)
        tabWrapper.addView(yearRow)
        sheetRoot.addView(tabWrapper)

        val scroll = NestedScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        scroll.addView(listContainer)
        sheetRoot.addView(scroll)

        fun renderPersonalEvents(events: List<DayEventSummary>) {
            listContainer.removeAllViews()
            if (events.isEmpty()) {
                listContainer.addView(TextView(context).apply {
                    text = "Chưa có sự kiện cá nhân trong năm $displayYear.\nNhấn nút + ở góc trên để thêm sự kiện Dương lịch hoặc Âm lịch."
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
                    setTextColor(palette.textSecondary)
                    gravity = Gravity.CENTER
                    setPadding(dp(16f), dp(36f), dp(16f), dp(36f))
                })
                return
            }

            val grouped = events.groupBy { it.julianDay }
            for ((jd, dayItems) in grouped) {
                listContainer.addView(TextView(context).apply {
                    text = LichVietUiHelpers.formatSolarSlash(jd)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                    setTypeface(Typeface.DEFAULT, Typeface.BOLD)
                    setTextColor(palette.textSecondary)
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        topMargin = dp(10f)
                        bottomMargin = dp(6f)
                    }
                })

                for (item in dayItems) {
                    val card = LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        background = LichVietThemePalette.rippleCardDrawable(
                            context, palette.surfaceCard, palette.border, palette.rippleColor, radiusDp = 16f
                        )
                        setPadding(dp(16f), dp(14f), dp(16f), dp(14f))
                        isClickable = true
                        isFocusable = true
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply {
                            bottomMargin = dp(10f)
                        }
                        setOnClickListener {
                            dialog.dismiss()
                            onJumpToDate(item.julianDay)
                        }
                        if (item.lunarRuleId != null) {
                            setOnLongClickListener {
                                AlertDialog.Builder(context)
                                    .setTitle(item.title)
                                    .setMessage("Xóa sự kiện này khỏi lịch của bạn?")
                                    .setPositiveButton("Xóa") { _, _ ->
                                        LunarEventRepository.deleteRule(context, item.lunarRuleId)
                                        Toast.makeText(context, "Đã xóa sự kiện", Toast.LENGTH_SHORT).show()
                                        onEventsMutated()
                                        renderContent()
                                    }
                                    .setNegativeButton("Hủy", null)
                                    .show()
                                true
                            }
                        }
                    }

                    card.addView(TextView(context).apply {
                        text = item.title
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                        setTypeface(Typeface.DEFAULT, Typeface.BOLD)
                        setTextColor(palette.textPrimary)
                        maxLines = 2
                        ellipsize = TextUtils.TruncateAt.END
                    })
                    card.addView(TextView(context).apply {
                        text = item.subtitleLine1
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                        setTextColor(palette.textSecondary)
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply {
                            topMargin = dp(4f)
                        }
                    })
                    card.addView(TextView(context).apply {
                        text = item.subtitleLine2
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                        setTextColor(palette.textSecondary)
                        alpha = 0.85f
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply {
                            topMargin = dp(2f)
                        }
                    })
                    listContainer.addView(card)
                }
            }
        }

        fun renderFixedHolidays(holidays: List<FixedHolidayItem>) {
            listContainer.removeAllViews()
            val grouped = holidays.groupBy { it.julianDay }
            for ((jd, dayHolidays) in grouped) {
                listContainer.addView(TextView(context).apply {
                    text = String.format(
                        Locale.US,
                        "%s · %s",
                        LichVietUiHelpers.formatSolarSlash(jd),
                        LichVietUiHelpers.weekdayNameFromJulianDay(jd)
                    )
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                    setTypeface(Typeface.DEFAULT, Typeface.BOLD)
                    setTextColor(palette.textSecondary)
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        topMargin = dp(10f)
                        bottomMargin = dp(6f)
                    }
                })

                for (h in dayHolidays) {
                    val card = LinearLayout(context).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        background = LichVietThemePalette.rippleCardDrawable(
                            context, palette.surfaceCard, palette.border, palette.rippleColor, radiusDp = 16f
                        )
                        setPadding(dp(16f), dp(14f), dp(14f), dp(14f))
                        isClickable = true
                        isFocusable = true
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply {
                            bottomMargin = dp(8f)
                        }
                        setOnClickListener {
                            dialog.dismiss()
                            onJumpToDate(h.julianDay)
                        }
                    }

                    val col = LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    col.addView(TextView(context).apply {
                        text = h.name
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
                        setTypeface(Typeface.DEFAULT, Typeface.BOLD)
                        setTextColor(palette.textPrimary)
                    })
                    col.addView(TextView(context).apply {
                        text = h.dateTag
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                        setTextColor(palette.textSecondary)
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply {
                            topMargin = dp(3f)
                        }
                    })
                    card.addView(col)

                    card.addView(TextView(context).apply {
                        text = if (h.isLunar) "Âm lịch" else "Dương lịch"
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                        setTypeface(Typeface.DEFAULT, Typeface.BOLD)
                        setTextColor(if (h.isLunar) palette.auspiciousBadgeText else palette.accentGold)
                        setPadding(dp(10f), dp(5f), dp(10f), dp(5f))
                        background = LichVietThemePalette.pillDrawable(
                            context,
                            if (h.isLunar) palette.auspiciousBadgeBg else palette.surfacePill
                        )
                    })

                    listContainer.addView(card)
                }
            }
        }

        renderContent = {
            statusCaption.visibility = if (selectedTab == 0) View.VISIBLE else View.GONE
            val gen = ++loadGen
            val targetYear = displayYear
            if (selectedTab == 0) {
                listContainer.removeAllViews()
                listContainer.addView(TextView(context).apply {
                    text = "Đang tải sự kiện..."
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                    setTextColor(palette.textSecondary)
                    gravity = Gravity.CENTER
                    setPadding(dp(16f), dp(28f), dp(16f), dp(28f))
                })
                ioExecutor.execute {
                    val events = LunarEventRepository.queryPersonalEventsForYear(context.applicationContext, targetYear)
                    mainHandler.post {
                        if (dialog.isShowing && gen == loadGen && selectedTab == 0) {
                            renderPersonalEvents(events)
                        }
                    }
                }
            } else {
                val holidays = VietnameseLunarDetails.getFixedHolidaysForYear(targetYear)
                renderFixedHolidays(holidays)
            }
        }

        LichVietUiHelpers.configureBottomSheetDialog(dialog, sheetRoot, palette, fullHeight = true)
        dialog.show()
        renderContent()
    }
}
