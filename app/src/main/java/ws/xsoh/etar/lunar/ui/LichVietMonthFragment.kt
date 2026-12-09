package ws.xsoh.etar.lunar.ui

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.NestedScrollView
import androidx.fragment.app.Fragment
import com.android.calendar.CalendarController
import com.android.calendar.CalendarController.EventInfo
import com.android.calendar.CalendarController.EventType
import com.android.calendar.EventInfoActivity
import com.android.calendar.Utils
import com.android.calendar.calendarcommon2.Time
import ws.xsoh.etar.R
import ws.xsoh.etar.lunar.DayEventSummary
import ws.xsoh.etar.lunar.LunarDayDetails
import ws.xsoh.etar.lunar.LunarEventRepository
import ws.xsoh.etar.lunar.VietnameseLunarDetails
import ws.xsoh.etar.lunar.VietnameseLunarEngine
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Primary Lịch Việt Month Dashboard replacing Etar's Month view when Lunar mode is active.
 * Combines the terracotta-and-gold Vietnamese almanac overview, collapsible Giờ Hoàng đạo,
 * interactive Month Grid, and real-time Calendar Provider + Lunar recurring events list.
 */
class LichVietMonthFragment : Fragment(), CalendarController.EventHandler {

    companion object {
        private const val ARG_INITIAL_TIME_MILLIS = "initial_time_millis"
        private const val STATE_SELECTED_JD = "state_selected_jd"
        private const val STATE_DISPLAY_YEAR = "state_display_year"
        private const val STATE_DISPLAY_MONTH = "state_display_month"
        private const val STATE_HOURS_EXPANDED = "state_hours_expanded"

        @JvmStatic
        fun newInstance(timeMillis: Long): LichVietMonthFragment {
            return LichVietMonthFragment().apply {
                arguments = Bundle().apply {
                    putLong(ARG_INITIAL_TIME_MILLIS, timeMillis)
                }
            }
        }
    }

    private lateinit var palette: LichVietPalette

    private var selectedJulianDay: Int = LichVietUiHelpers.todayJulianDay()
    private var displayYear: Int = 2026
    private var displayMonth: Int = 12
    private var auspiciousHoursExpanded: Boolean = true
    private var monthEventDays: Set<Int> = emptySet()
    private var selectedDayEvents: List<DayEventSummary> = emptyList()

    // UI references
    private lateinit var rootScroll: NestedScrollView
    private lateinit var topMonthTitle: TextView
    private lateinit var heroDayNumber: TextView
    private lateinit var heroWeekday: TextView
    private lateinit var heroSubLink: TextView
    private lateinit var heroHolidayBadge: TextView

    private lateinit var lunarDayBig: TextView
    private lateinit var lunarMonthSize: TextView
    private lateinit var lunarYearCanChi: TextView
    private lateinit var lunarMonthCanChi: TextView
    private lateinit var lunarDayCanChi: TextView
    private lateinit var lunarHourCanChi: TextView
    private lateinit var lunarSolarTerm: TextView
    private lateinit var lunarRightFooter: TextView

    private lateinit var hoursChevron: TextView
    private lateinit var hoursGridContainer: LinearLayout
    private val hourChipViews = ArrayList<TextView>(6)

    private lateinit var navMonthLabel: TextView
    private lateinit var monthGridView: LichVietMonthGridView
    private lateinit var dayEventsContainer: LinearLayout

    private val ioExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var loadGeneration: Int = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) {
            selectedJulianDay = savedInstanceState.getInt(STATE_SELECTED_JD, LichVietUiHelpers.todayJulianDay())
            displayYear = savedInstanceState.getInt(STATE_DISPLAY_YEAR, 2026)
            displayMonth = savedInstanceState.getInt(STATE_DISPLAY_MONTH, 12)
            auspiciousHoursExpanded = savedInstanceState.getBoolean(STATE_HOURS_EXPANDED, true)
        } else {
            val initMillis = arguments?.getLong(ARG_INITIAL_TIME_MILLIS, -1L) ?: -1L
            val jd = if (initMillis > 0L) millisToJulianDay(initMillis) else LichVietUiHelpers.todayJulianDay()
            selectedJulianDay = jd
            val s = VietnameseLunarEngine.jdToDate(jd)
            displayYear = s.year
            displayMonth = s.month
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_SELECTED_JD, selectedJulianDay)
        outState.putInt(STATE_DISPLAY_YEAR, displayYear)
        outState.putInt(STATE_DISPLAY_MONTH, displayMonth)
        outState.putBoolean(STATE_HOURS_EXPANDED, auspiciousHoursExpanded)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val ctx = requireContext()
        palette = LichVietThemePalette.resolve(ctx)
        val dp = { v: Float -> LichVietThemePalette.dp(ctx, v) }

        val outerFrame = FrameLayout(ctx).apply {
            setBackgroundColor(palette.background)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        rootScroll = NestedScrollView(ctx).apply {
            isFillViewport = true
            clipToPadding = false
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // Centered responsive wrapper (caps width cleanly on tablets/foldables)
        val centeringWrapper = FrameLayout(ctx).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val contentColumn = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            val maxW = dp(640f)
            val screenW = ctx.resources.displayMetrics.widthPixels
            layoutParams = FrameLayout.LayoutParams(
                if (screenW > maxW) maxW else ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER_HORIZONTAL
            )
            setPadding(dp(16f), dp(8f), dp(16f), dp(96f))
        }

        contentColumn.addView(buildTopHeaderRow(ctx, dp))
        contentColumn.addView(buildHeroDaySection(ctx, dp))
        contentColumn.addView(buildLunarOverviewCard(ctx, dp))
        contentColumn.addView(buildAuspiciousHoursSection(ctx, dp))
        contentColumn.addView(buildMonthSection(ctx, dp))
        contentColumn.addView(buildDayEventsSection(ctx, dp))

        centeringWrapper.addView(contentColumn)
        rootScroll.addView(centeringWrapper)
        outerFrame.addView(rootScroll)

        // Respect bottom navigation bar insets
        ViewCompat.setOnApplyWindowInsetsListener(rootScroll) { v, insets ->
            val navBottom = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            v.setPadding(0, 0, 0, navBottom)
            insets
        }

        renderAll()
        reloadEventsAsync()
        return outerFrame
    }

    override fun onResume() {
        super.onResume()
        if (::topMonthTitle.isInitialized) {
            renderSelectedDayMeta()
            reloadEventsAsync()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        ioExecutor.shutdownNow()
    }

    private fun buildTopHeaderRow(ctx: android.content.Context, dp: (Float) -> Int): View {
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(4f)
            }
        }

        topMonthTitle = TextView(ctx).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(palette.textPrimary)
            minHeight = dp(48f)
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { openDateJumpSheet() }
        }
        row.addView(topMonthTitle)

        fun iconAction(drawableRes: Int, contentDesc: String, onClick: () -> Unit): ImageButton {
            return ImageButton(ctx).apply {
                setImageResource(drawableRes)
                contentDescription = contentDesc
                imageTintList = LichVietUiHelpers.tintIconColorStateList(palette.accentTerracotta)
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                background = LichVietThemePalette.pillDrawable(
                    context = ctx,
                    fillColor = Color.TRANSPARENT,
                    rippleColor = palette.rippleColor
                )
                layoutParams = LinearLayout.LayoutParams(dp(44f), dp(44f)).apply {
                    marginStart = dp(2f)
                }
                setPadding(dp(10f), dp(10f), dp(10f), dp(10f))
                setOnClickListener { onClick() }
            }
        }

        row.addView(iconAction(R.drawable.ic_lichviet_swap, "Đổi ngày Âm Dương") {
            openDateConverterSheet()
        })
        row.addView(iconAction(R.drawable.ic_lichviet_events, "Danh sách sự kiện") {
            openEventsListSheet()
        })
        row.addView(iconAction(R.drawable.ic_lichviet_calendar_jump, "Chọn ngày nhanh") {
            openDateJumpSheet()
        })

        return row
    }

    private fun buildHeroDaySection(ctx: android.content.Context, dp: (Float) -> Int): View {
        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isClickable = true
            isFocusable = true
            background = LichVietThemePalette.rippleCardDrawable(
                ctx, Color.TRANSPARENT, Color.TRANSPARENT, palette.rippleColor, radiusDp = 14f, strokeWidthDp = 0f
            )
            setPadding(dp(2f), dp(4f), dp(8f), dp(10f))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(6f)
            }
            setOnClickListener { openDayDetailSheet() }
        }

        heroDayNumber = TextView(ctx).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 44f)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(palette.textPrimary)
            includeFontPadding = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = dp(16f)
            }
        }
        container.addView(heroDayNumber)

        val rightCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val weekdayRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        heroWeekday = TextView(ctx).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(palette.textPrimary)
        }
        weekdayRow.addView(heroWeekday)

        heroHolidayBadge = TextView(ctx).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(palette.auspiciousBadgeText)
            setPadding(dp(10f), dp(3f), dp(10f), dp(3f))
            background = LichVietThemePalette.pillDrawable(ctx, palette.auspiciousBadgeBg)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = dp(10f)
            }
        }
        weekdayRow.addView(heroHolidayBadge)
        rightCol.addView(weekdayRow)

        heroSubLink = TextView(ctx).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setTextColor(palette.textSecondary)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(2f)
            }
        }
        rightCol.addView(heroSubLink)
        container.addView(rightCol)

        return container
    }

    private fun buildLunarOverviewCard(ctx: android.content.Context, dp: (Float) -> Int): View {
        val cardFrame = FrameLayout(ctx).apply {
            background = LichVietThemePalette.rippleCardDrawable(
                ctx, palette.surfaceCard, palette.border, palette.rippleColor, radiusDp = 20f
            )
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(18f)
            }
            setOnClickListener { openDayDetailSheet() }
        }

        // Subtle traditional motif watermark
        val watermark = ImageView(ctx).apply {
            setImageResource(R.drawable.ic_lichviet_watermark)
            alpha = if (palette.isDark) 0.35f else 0.14f
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = null
            layoutParams = FrameLayout.LayoutParams(dp(136f), dp(136f)).apply {
                gravity = Gravity.CENTER_VERTICAL or Gravity.CENTER_HORIZONTAL
            }
        }
        cardFrame.addView(watermark)

        val inner = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18f), dp(16f), dp(18f), dp(14f))
        }

        val topSplit = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        // Left column: ÂM LỊCH + day + month + year
        val leftCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.08f)
        }

        leftCol.addView(TextView(ctx).apply {
            text = "ÂM LỊCH"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.08f
            setTextColor(palette.textSecondary)
        })

        lunarDayBig = TextView(ctx).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 34f)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(palette.accentGold)
            includeFontPadding = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(2f)
                bottomMargin = dp(2f)
            }
        }
        leftCol.addView(lunarDayBig)

        lunarMonthSize = TextView(ctx).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(palette.accentGold)
        }
        leftCol.addView(lunarMonthSize)

        lunarYearCanChi = TextView(ctx).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setTextColor(palette.accentGold)
            alpha = 0.88f
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(2f)
            }
        }
        leftCol.addView(lunarYearCanChi)
        topSplit.addView(leftCol)

        // Right column: Tháng / Ngày / Giờ Can Chi
        val rightCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12f), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        fun metaLine(): TextView = TextView(ctx).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
            setTypeface(Typeface.DEFAULT, Typeface.NORMAL)
            setTextColor(palette.textPrimary)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(6f)
            }
        }

        lunarMonthCanChi = metaLine()
        lunarDayCanChi = metaLine()
        lunarHourCanChi = metaLine().apply {
            (layoutParams as LinearLayout.LayoutParams).bottomMargin = 0
        }
        rightCol.addView(lunarMonthCanChi)
        rightCol.addView(lunarDayCanChi)
        rightCol.addView(lunarHourCanChi)
        topSplit.addView(rightCol)

        inner.addView(topSplit)
        inner.addView(LichVietUiHelpers.dividerView(ctx, palette, marginVerticalDp = 12f))

        // Footer: Tiết khí (left) + Live hour / day quality (right)
        val footerRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        lunarSolarTerm = TextView(ctx).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(palette.textSecondary)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        footerRow.addView(lunarSolarTerm)

        lunarRightFooter = TextView(ctx).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(palette.textSecondary)
            gravity = Gravity.END
        }
        footerRow.addView(lunarRightFooter)
        inner.addView(footerRow)

        cardFrame.addView(inner)
        return cardFrame
    }

    private fun buildAuspiciousHoursSection(ctx: android.content.Context, dp: (Float) -> Int): View {
        val wrapper = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(16f)
            }
        }

        val headerRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(44f)
            isClickable = true
            isFocusable = true
            setOnClickListener {
                auspiciousHoursExpanded = !auspiciousHoursExpanded
                updateHoursCollapseState()
            }
        }

        headerRow.addView(TextView(ctx).apply {
            text = "Giờ Hoàng đạo"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(palette.textPrimary)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })

        hoursChevron = TextView(ctx).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(palette.accentTerracotta)
            setPadding(dp(12f), dp(4f), dp(4f), dp(4f))
        }
        headerRow.addView(hoursChevron)
        wrapper.addView(headerRow)

        hoursGridContainer = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(4f)
            }
        }

        hourChipViews.clear()
        for (r in 0 until 2) {
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (r == 0) bottomMargin = dp(8f)
                }
            }
            for (c in 0 until 3) {
                val chip = TextView(ctx).apply {
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    setTypeface(Typeface.DEFAULT, Typeface.BOLD)
                    setTextColor(palette.textPrimary)
                    gravity = Gravity.CENTER
                    maxLines = 1
                    setPadding(dp(6f), dp(10f), dp(6f), dp(10f))
                    background = LichVietThemePalette.cardDrawable(
                        ctx, palette.surfacePill, Color.TRANSPARENT, radiusDp = 12f, strokeWidthDp = 0f
                    )
                    layoutParams = LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                    ).apply {
                        if (c < 2) marginEnd = dp(8f)
                    }
                }
                hourChipViews.add(chip)
                row.addView(chip)
            }
            hoursGridContainer.addView(row)
        }
        wrapper.addView(hoursGridContainer)
        updateHoursCollapseState()
        return wrapper
    }

    private fun buildMonthSection(ctx: android.content.Context, dp: (Float) -> Int): View {
        val wrapper = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(20f)
            }
        }

        val navRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(48f)
            ).apply {
                bottomMargin = dp(6f)
            }
        }

        val prevBtn = TextView(ctx).apply {
            text = "‹"
            contentDescription = "Tháng trước"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
            setTextColor(palette.accentTerracotta)
            gravity = Gravity.CENTER
            background = LichVietThemePalette.pillDrawable(ctx, Color.TRANSPARENT, rippleColor = palette.rippleColor)
            layoutParams = LinearLayout.LayoutParams(dp(48f), dp(48f))
            setOnClickListener { shiftMonth(-1) }
        }
        navRow.addView(prevBtn)

        navMonthLabel = TextView(ctx).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(palette.textPrimary)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { openDateJumpSheet() }
        }
        navRow.addView(navMonthLabel)

        val nextBtn = TextView(ctx).apply {
            text = "›"
            contentDescription = "Tháng sau"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
            setTextColor(palette.accentTerracotta)
            gravity = Gravity.CENTER
            background = LichVietThemePalette.pillDrawable(ctx, Color.TRANSPARENT, rippleColor = palette.rippleColor)
            layoutParams = LinearLayout.LayoutParams(dp(48f), dp(48f))
            setOnClickListener { shiftMonth(+1) }
        }
        navRow.addView(nextBtn)

        val todayBtn = TextView(ctx).apply {
            text = "Hôm nay"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(palette.accentTerracotta)
            gravity = Gravity.CENTER
            minHeight = dp(48f)
            setPadding(dp(10f), 0, dp(4f), 0)
            background = LichVietThemePalette.pillDrawable(ctx, Color.TRANSPARENT, rippleColor = palette.rippleColor)
            setOnClickListener { jumpToJulianDay(LichVietUiHelpers.todayJulianDay()) }
        }
        navRow.addView(todayBtn)
        wrapper.addView(navRow)

        monthGridView = LichVietMonthGridView(ctx).apply {
            applyPalette(palette)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            onDayClickListener = { tappedJd ->
                selectJulianDay(tappedJd)
            }
            onMonthSwipeListener = { delta ->
                shiftMonth(delta)
            }
        }
        wrapper.addView(monthGridView)

        return wrapper
    }

    private fun buildDayEventsSection(ctx: android.content.Context, dp: (Float) -> Int): View {
        val wrapper = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val headerRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(48f)
            ).apply {
                bottomMargin = dp(4f)
            }
        }

        headerRow.addView(TextView(ctx).apply {
            text = "Sự kiện trong ngày"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(palette.textPrimary)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })

        val addBtn = TextView(ctx).apply {
            text = "+ Thêm"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(palette.accentTerracotta)
            gravity = Gravity.CENTER
            minHeight = dp(48f)
            setPadding(dp(12f), 0, dp(4f), 0)
            background = LichVietThemePalette.pillDrawable(ctx, Color.TRANSPARENT, rippleColor = palette.rippleColor)
            setOnClickListener { openCreateEventSheet() }
        }
        headerRow.addView(addBtn)
        wrapper.addView(headerRow)

        dayEventsContainer = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        wrapper.addView(dayEventsContainer)

        return wrapper
    }

    private fun updateHoursCollapseState() {
        hoursGridContainer.visibility = if (auspiciousHoursExpanded) View.VISIBLE else View.GONE
        hoursChevron.text = if (auspiciousHoursExpanded) "⌃" else "⌄"
    }

    private fun renderAll() {
        topMonthTitle.text = "Tháng $displayMonth, $displayYear"
        navMonthLabel.text = "Tháng $displayMonth"
        renderSelectedDayMeta()
        monthGridView.setMonthState(
            year = displayYear,
            month = displayMonth,
            selectedJd = selectedJulianDay,
            todayJd = LichVietUiHelpers.todayJulianDay(),
            eventsOnDays = monthEventDays
        )
        renderDayEventsList()
    }

    private fun renderSelectedDayMeta() {
        val solar = VietnameseLunarEngine.jdToDate(selectedJulianDay)
        val details: LunarDayDetails = VietnameseLunarDetails.fromJulianDay(selectedJulianDay)
        val todayJd = LichVietUiHelpers.todayJulianDay()
        val isToday = (selectedJulianDay == todayJd)

        heroDayNumber.text = solar.day.toString()
        heroWeekday.text = LichVietUiHelpers.weekdayNameFromJulianDay(selectedJulianDay)
        heroSubLink.text = if (isToday) "Hôm nay · Xem chi tiết ngày ›" else "Xem chi tiết ngày ›"

        val holiday = details.lunarDate.holiday?.getDisplayName(true)
        if (!holiday.isNullOrBlank()) {
            heroHolidayBadge.text = holiday
            heroHolidayBadge.visibility = View.VISIBLE
        } else {
            heroHolidayBadge.visibility = View.GONE
        }

        lunarDayBig.text = details.lunarDate.lunarDay.toString()
        lunarMonthSize.text = details.formattedMonthWithSize
        lunarYearCanChi.text = "Năm ${details.lunarDate.yearCanChi}"
        lunarMonthCanChi.text = "Tháng ${details.lunarDate.monthCanChi}"
        lunarDayCanChi.text = "Ngày ${details.lunarDate.dayCanChi}"
        lunarHourCanChi.text = "Giờ ${details.gioChinhTyCanChi}"
        lunarSolarTerm.text = "Tiết ${details.solarTerm}"

        if (isToday) {
            val now = Calendar.getInstance()
            val hh = now.get(Calendar.HOUR_OF_DAY)
            val mm = now.get(Calendar.MINUTE)
            val chiNow = VietnameseLunarDetails.getCurrentHourChiLabel(hh)
            lunarRightFooter.text = String.format(Locale.US, "%02d:%02d · %s", hh, mm, chiNow)
            lunarRightFooter.visibility = View.VISIBLE
        } else {
            lunarRightFooter.text = details.dayQualityLabel
            lunarRightFooter.visibility = View.VISIBLE
        }

        val hours = details.auspiciousHours
        for (i in hourChipViews.indices) {
            if (i < hours.size) {
                hourChipViews[i].text = hours[i].compactLabel
                hourChipViews[i].visibility = View.VISIBLE
            } else {
                hourChipViews[i].visibility = View.INVISIBLE
            }
        }
    }

    private fun renderDayEventsList() {
        val ctx = context ?: return
        val dp = { v: Float -> LichVietThemePalette.dp(ctx, v) }
        dayEventsContainer.removeAllViews()

        if (selectedDayEvents.isEmpty()) {
            dayEventsContainer.addView(TextView(ctx).apply {
                text = "Chưa có sự kiện. Thêm một ngày bạn muốn nhớ."
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setTextColor(palette.textSecondary)
                setPadding(dp(2f), dp(6f), dp(2f), dp(12f))
            })
            return
        }

        for (event in selectedDayEvents) {
            val card = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = LichVietThemePalette.rippleCardDrawable(
                    ctx, palette.surfaceCard, palette.border, palette.rippleColor, radiusDp = 16f
                )
                setPadding(dp(12f), dp(12f), dp(14f), dp(12f))
                isClickable = true
                isFocusable = true
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(10f)
                }
                setOnClickListener { onDayEventClicked(event) }
            }

            // Color accent stripe
            card.addView(View(ctx).apply {
                background = LichVietThemePalette.pillDrawable(ctx, event.color)
                layoutParams = LinearLayout.LayoutParams(dp(4f), dp(42f)).apply {
                    marginEnd = dp(12f)
                }
            })

            val textCol = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }

            textCol.addView(TextView(ctx).apply {
                text = event.title
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
                setTypeface(Typeface.DEFAULT, Typeface.BOLD)
                setTextColor(palette.textPrimary)
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
            })

            textCol.addView(TextView(ctx).apply {
                text = event.subtitleLine1
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setTextColor(palette.textSecondary)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = dp(3f)
                }
            })

            textCol.addView(TextView(ctx).apply {
                text = event.subtitleLine2
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setTextColor(palette.textSecondary)
                alpha = 0.85f
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = dp(2f)
                }
            })

            card.addView(textCol)
            dayEventsContainer.addView(card)
        }
    }

    private fun onDayEventClicked(event: DayEventSummary) {
        val ctx = context ?: return
        if (event.providerEventId > 0L) {
            val uri = Uri.withAppendedPath(CalendarContract.Events.CONTENT_URI, event.providerEventId.toString())
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                setClass(ctx, EventInfoActivity::class.java)
                putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.startMillis)
                putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.endMillis)
                putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, event.allDay)
            }
            startActivity(intent)
        } else if (event.lunarRuleId != null) {
            AlertDialog.Builder(ctx)
                .setTitle(event.title)
                .setMessage(
                    buildString {
                        append(event.subtitleLine1)
                        append("\n")
                        append(event.subtitleLine2)
                        if (event.notes.isNotBlank()) {
                            append("\n\nGhi chú: ")
                            append(event.notes)
                        }
                    }
                )
                .setPositiveButton("Đóng", null)
                .setNegativeButton("Xóa sự kiện") { _, _ ->
                    LunarEventRepository.deleteRule(ctx, event.lunarRuleId)
                    Toast.makeText(ctx, "Đã xóa sự kiện", Toast.LENGTH_SHORT).show()
                    reloadEventsAsync()
                }
                .show()
        }
    }

    private fun selectJulianDay(jd: Int) {
        val solar = VietnameseLunarEngine.jdToDate(jd)
        val monthChanged = (solar.year != displayYear || solar.month != displayMonth)
        selectedJulianDay = jd
        displayYear = solar.year
        displayMonth = solar.month
        syncControllerTime(jd)
        renderAll()
        if (monthChanged) {
            reloadEventsAsync()
        } else {
            reloadSelectedDayOnlyAsync()
        }
    }

    private fun jumpToJulianDay(jd: Int) {
        val solar = VietnameseLunarEngine.jdToDate(jd)
        selectedJulianDay = jd
        displayYear = solar.year
        displayMonth = solar.month
        syncControllerTime(jd)
        renderAll()
        reloadEventsAsync()
    }

    private fun shiftMonth(delta: Int) {
        var newMonth = displayMonth + delta
        var newYear = displayYear
        while (newMonth > 12) {
            newMonth -= 12
            newYear += 1
        }
        while (newMonth < 1) {
            newMonth += 12
            newYear -= 1
        }
        newYear = newYear.coerceIn(
            VietnameseLunarDetails.MIN_SUPPORTED_YEAR,
            VietnameseLunarDetails.MAX_SUPPORTED_YEAR
        )
        displayYear = newYear
        displayMonth = newMonth
        // Keep day-of-month clamped to valid range in target month
        val prevDay = VietnameseLunarEngine.jdToDate(selectedJulianDay).day
        val maxDay = LichVietUiHelpers.solarDaysInMonth(newYear, newMonth)
        selectedJulianDay = VietnameseLunarEngine.jdFromDate(prevDay.coerceAtMost(maxDay), newMonth, newYear)
        syncControllerTime(selectedJulianDay)
        renderAll()
        reloadEventsAsync()
    }

    private fun reloadEventsAsync() {
        val ctx = context?.applicationContext ?: return
        val gen = ++loadGeneration
        val startJd = monthGridView.getGridStartJulianDay()
        val endJd = monthGridView.getGridEndJulianDay()
        val targetJd = selectedJulianDay
        ioExecutor.execute {
            val dots = LunarEventRepository.queryEventJulianDaysInRange(ctx, startJd, endJd)
            val dayList = LunarEventRepository.queryEventsForDay(ctx, targetJd)
            mainHandler.post {
                if (!isAdded || gen != loadGeneration) return@post
                monthEventDays = dots
                selectedDayEvents = dayList
                monthGridView.setMonthState(
                    year = displayYear,
                    month = displayMonth,
                    selectedJd = selectedJulianDay,
                    todayJd = LichVietUiHelpers.todayJulianDay(),
                    eventsOnDays = monthEventDays
                )
                renderDayEventsList()
            }
        }
    }

    private fun reloadSelectedDayOnlyAsync() {
        val ctx = context?.applicationContext ?: return
        val gen = ++loadGeneration
        val targetJd = selectedJulianDay
        ioExecutor.execute {
            val dayList = LunarEventRepository.queryEventsForDay(ctx, targetJd)
            mainHandler.post {
                if (!isAdded || gen != loadGeneration) return@post
                selectedDayEvents = dayList
                renderDayEventsList()
            }
        }
    }

    private fun syncControllerTime(jd: Int) {
        val ctx = context ?: return
        val tz = Utils.getTimeZone(ctx, null)
        val t = Time(tz).apply { setJulianDay(jd) }
        val controller = CalendarController.getInstance(ctx)
        controller.setTime(t.toMillis())
        controller.sendEvent(
            this,
            EventType.UPDATE_TITLE,
            t,
            t,
            t,
            -1L,
            CalendarController.ViewType.CURRENT,
            (android.text.format.DateUtils.FORMAT_SHOW_DATE or
                android.text.format.DateUtils.FORMAT_NO_MONTH_DAY or
                android.text.format.DateUtils.FORMAT_SHOW_YEAR).toLong(),
            null,
            null
        )
    }

    private fun millisToJulianDay(millis: Long): Int {
        val ctx = context
        val tz = if (ctx != null) Utils.getTimeZone(ctx, null) else java.util.TimeZone.getDefault().id
        val t = Time(tz).apply { set(millis) }
        return Time.getJulianDay(t.toMillis(), t.gmtOffset)
    }

    // --- Bottom Sheet launchers ---

    private fun openDayDetailSheet() {
        val ctx = context ?: return
        DayDetailBottomSheet.show(ctx, selectedJulianDay)
    }

    private fun openDateConverterSheet() {
        val ctx = context ?: return
        DateConverterBottomSheet.show(ctx, selectedJulianDay) { targetJd ->
            jumpToJulianDay(targetJd)
        }
    }

    private fun openDateJumpSheet() {
        val ctx = context ?: return
        DateJumpBottomSheet.show(ctx, selectedJulianDay) { targetJd ->
            jumpToJulianDay(targetJd)
        }
    }

    private fun openEventsListSheet() {
        val ctx = context ?: return
        EventsListBottomSheet.show(
            context = ctx,
            initialYear = displayYear,
            onJumpToDate = { targetJd -> jumpToJulianDay(targetJd) },
            onRequestCreateEvent = { openCreateEventSheet() },
            onEventsMutated = { reloadEventsAsync() }
        )
    }

    private fun openCreateEventSheet() {
        val ctx = context ?: return
        CreateLunarEventBottomSheet.show(
            context = ctx,
            initialJulianDay = selectedJulianDay,
            onEventCreated = { targetJd ->
                if (targetJd > 0) {
                    jumpToJulianDay(targetJd)
                } else {
                    reloadEventsAsync()
                }
            }
        )
    }

    // --- CalendarController.EventHandler ---

    override fun getSupportedEventTypes(): Long {
        return EventType.GO_TO or EventType.EVENTS_CHANGED
    }

    override fun handleEvent(event: EventInfo) {
        if (!isAdded) return
        when (event.eventType) {
            EventType.GO_TO -> {
                val timeObj = event.selectedTime ?: event.startTime ?: return
                val jd = Time.getJulianDay(timeObj.toMillis(), timeObj.gmtOffset)
                jumpToJulianDay(jd)
            }
            EventType.EVENTS_CHANGED -> {
                reloadEventsAsync()
            }
        }
    }

    override fun eventsChanged() {
        if (isAdded) {
            reloadEventsAsync()
        }
    }
}
