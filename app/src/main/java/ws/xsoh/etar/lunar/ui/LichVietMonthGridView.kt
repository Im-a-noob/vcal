package ws.xsoh.etar.lunar.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.util.TypedValue
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import ws.xsoh.etar.lunar.VietnameseLunarCalendar
import ws.xsoh.etar.lunar.VietnameseLunarEngine
import kotlin.math.abs

/**
 * High-performance custom 7x6 Month Calendar grid styled after Lịch Việt.
 * Renders Monday-Sunday headers (`T2..CN`), crisp hairline grid dividers, solar day top-left,
 * Vietnamese lunar day bottom-right (highlighting Mùng 1, Rằm, and Lunar holidays in terracotta),
 * event indicator dots, terracotta-filled active day cell, and horizontal swipe navigation.
 */
class LichVietMonthGridView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val weekdayHeaders = arrayOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")

    private var palette: LichVietPalette = LichVietThemePalette.resolve(context)

    private var displayYear: Int = 2026
    private var displayMonth: Int = 12
    private var selectedJulianDay: Int = LichVietUiHelpers.todayJulianDay()
    private var todayJulianDay: Int = LichVietUiHelpers.todayJulianDay()
    private var eventJulianDays: Set<Int> = emptySet()

    // Cached 42 cells (6 rows x 7 cols)
    private val cellJds = IntArray(42)
    private val cellSolarDays = IntArray(42)
    private val cellInCurrentMonth = BooleanArray(42)
    private val cellLunarLabels = Array(42) { "" }
    private val cellLunarAccent = BooleanArray(42)
    private var visibleRowCount: Int = 6

    var onDayClickListener: ((julianDay: Int) -> Unit)? = null
    var onMonthSwipeListener: ((monthDelta: Int) -> Unit)? = null

    private val cornerRadiusPx = dp(16f)
    private val headerHeightPx = dp(38f)
    private val cellHeightPx = dp(56f)
    private val strokeWidthPx = dp(1f).coerceAtLeast(1f)
    private val dotRadiusPx = dp(2.8f)

    private val clipPath = Path()
    private val outerRect = RectF()
    private val cellRect = RectF()

    private val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val selectedFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val todayStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1.5f)
    }
    private val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = strokeWidthPx
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = strokeWidthPx
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    private val headerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = sp(12.5f)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val solarTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.LEFT
        textSize = sp(16f)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val lunarTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.RIGHT
        textSize = sp(11f)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true

            override fun onSingleTapUp(e: MotionEvent): Boolean {
                val tappedJd = findJulianDayAt(e.x, e.y)
                if (tappedJd > 0) {
                    performClick()
                    onDayClickListener?.invoke(tappedJd)
                    return true
                }
                return false
            }

            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                if (e1 == null) return false
                val dx = e2.x - e1.x
                val dy = e2.y - e1.y
                if (abs(dx) > dp(48f) && abs(dx) > abs(dy) * 1.4f && abs(velocityX) > 250f) {
                    if (dx < 0) {
                        onMonthSwipeListener?.invoke(+1)
                    } else {
                        onMonthSwipeListener?.invoke(-1)
                    }
                    return true
                }
                return false
            }
        }
    )

    init {
        isClickable = true
        isFocusable = true
        applyPalette(palette)
        rebuildCells()
    }

    fun applyPalette(newPalette: LichVietPalette) {
        palette = newPalette
        cardBgPaint.color = palette.surfaceCard
        headerBgPaint.color = palette.surfaceSegmentBg
        selectedFillPaint.color = palette.selectedCellFill
        todayStrokePaint.color = palette.accentTerracotta
        dividerPaint.color = palette.gridDivider
        borderPaint.color = palette.border
        invalidate()
    }

    fun setMonthState(
        year: Int,
        month: Int,
        selectedJd: Int,
        todayJd: Int,
        eventsOnDays: Set<Int>
    ) {
        val monthChanged = (year != displayYear || month != displayMonth)
        displayYear = year
        displayMonth = month
        selectedJulianDay = selectedJd
        todayJulianDay = todayJd
        eventJulianDays = eventsOnDays
        if (monthChanged) {
            val prevRows = visibleRowCount
            rebuildCells()
            if (prevRows != visibleRowCount) {
                requestLayout()
            }
        }
        contentDescription = "Lịch tháng $month năm $year"
        invalidate()
    }

    fun getGridStartJulianDay(): Int = cellJds[0]

    fun getGridEndJulianDay(): Int = cellJds[(visibleRowCount * 7) - 1]

    private fun rebuildCells() {
        val firstOfMonthJd = VietnameseLunarEngine.jdFromDate(1, displayMonth, displayYear)
        // Monday-first column index: Monday=0 .. Sunday=6
        val firstDayCol = ((firstOfMonthJd % 7) + 7) % 7
        val daysInMonth = LichVietUiHelpers.solarDaysInMonth(displayYear, displayMonth)
        visibleRowCount = if (firstDayCol + daysInMonth > 35) 6 else 5
        val startJd = firstOfMonthJd - firstDayCol

        for (i in 0 until 42) {
            val jd = startJd + i
            cellJds[i] = jd
            val solar = VietnameseLunarEngine.jdToDate(jd)
            cellSolarDays[i] = solar.day
            cellInCurrentMonth[i] = (solar.year == displayYear && solar.month == displayMonth)
            val lunar = VietnameseLunarCalendar.fromJulianDay(jd)
            cellLunarLabels[i] = lunar.shortLabel
            cellLunarAccent[i] = lunar.isSpecialDay || lunar.hasHoliday
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val desiredHeight = (headerHeightPx + visibleRowCount * cellHeightPx).toInt()
        setMeasuredDimension(width, desiredHeight)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val halfStroke = strokeWidthPx / 2f
        outerRect.set(halfStroke, halfStroke, w - halfStroke, h - halfStroke)
        clipPath.reset()
        clipPath.addRoundRect(outerRect, cornerRadiusPx, cornerRadiusPx, Path.Direction.CW)

        canvas.save()
        canvas.clipPath(clipPath)

        // Base surface fill
        canvas.drawRect(0f, 0f, w, h, cardBgPaint)

        // Header strip fill
        canvas.drawRect(0f, 0f, w, headerHeightPx, headerBgPaint)

        val colW = w / 7f

        // Weekday header labels
        val headerFm = headerTextPaint.fontMetrics
        val headerBaseline = headerHeightPx / 2f - (headerFm.ascent + headerFm.descent) / 2f
        for (col in 0 until 7) {
            headerTextPaint.color = if (col == 6) palette.accentTerracotta else palette.textSecondary
            canvas.drawText(weekdayHeaders[col], col * colW + colW / 2f, headerBaseline, headerTextPaint)
        }

        // Draw cells
        val padH = dp(7f)
        val padTop = dp(8f)
        val padBottom = dp(7f)
        val solarAscent = -solarTextPaint.fontMetrics.ascent
        val lunarDescent = lunarTextPaint.fontMetrics.descent

        for (row in 0 until visibleRowCount) {
            val top = headerHeightPx + row * cellHeightPx
            val bottom = top + cellHeightPx
            for (col in 0 until 7) {
                val idx = row * 7 + col
                val left = col * colW
                val right = left + colW
                val jd = cellJds[idx]
                val inMonth = cellInCurrentMonth[idx]
                val isSelected = (jd == selectedJulianDay)
                val isToday = (jd == todayJulianDay)
                val isSunday = (col == 6)

                if (isSelected) {
                    canvas.drawRect(left, top, right, bottom, selectedFillPaint)
                }

                // Solar day (top-left)
                solarTextPaint.typeface = Typeface.create(
                    Typeface.DEFAULT,
                    if (inMonth || isSelected) Typeface.BOLD else Typeface.NORMAL
                )
                solarTextPaint.color = when {
                    isSelected -> palette.selectedCellText
                    !inMonth -> palette.textMuted
                    isSunday -> palette.accentTerracotta
                    isToday -> palette.accentTerracotta
                    else -> palette.textPrimary
                }
                canvas.drawText(
                    cellSolarDays[idx].toString(),
                    left + padH,
                    top + padTop + solarAscent * 0.88f,
                    solarTextPaint
                )

                // Lunar day (bottom-right)
                val isAccentLunar = cellLunarAccent[idx]
                lunarTextPaint.typeface = Typeface.create(
                    Typeface.DEFAULT,
                    if (isAccentLunar && inMonth) Typeface.BOLD else Typeface.NORMAL
                )
                lunarTextPaint.color = when {
                    isSelected -> palette.selectedCellText
                    !inMonth -> palette.textMuted
                    isAccentLunar -> palette.accentTerracotta
                    else -> palette.textSecondary
                }
                canvas.drawText(
                    cellLunarLabels[idx],
                    right - padH,
                    bottom - padBottom - lunarDescent,
                    lunarTextPaint
                )

                // Event dot (bottom-left)
                if (eventJulianDays.contains(jd)) {
                    dotPaint.color = if (isSelected) palette.selectedCellText else palette.accentTerracotta
                    canvas.drawCircle(
                        left + padH + dotRadiusPx,
                        bottom - padBottom - dotRadiusPx * 1.4f,
                        dotRadiusPx,
                        dotPaint
                    )
                }

                // Subtle today ring when today is not the active selected cell
                if (isToday && !isSelected) {
                    val inset = dp(2f)
                    cellRect.set(left + inset, top + inset, right - inset, bottom - inset)
                    canvas.drawRoundRect(cellRect, dp(6f), dp(6f), todayStrokePaint)
                }
            }
        }

        // Grid hairline dividers
        // Horizontal lines
        canvas.drawLine(0f, headerHeightPx, w, headerHeightPx, dividerPaint)
        for (row in 1 until visibleRowCount) {
            val y = headerHeightPx + row * cellHeightPx
            canvas.drawLine(0f, y, w, y, dividerPaint)
        }
        // Vertical lines
        for (col in 1 until 7) {
            val x = col * colW
            canvas.drawLine(x, 0f, x, h, dividerPaint)
        }

        canvas.restore()

        // Outer rounded border
        canvas.drawRoundRect(outerRect, cornerRadiusPx, cornerRadiusPx, borderPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val handled = gestureDetector.onTouchEvent(event)
        if (event.action == MotionEvent.ACTION_MOVE) {
            parent?.requestDisallowInterceptTouchEvent(true)
        }
        return handled || super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        return super.performClick()
    }

    private fun findJulianDayAt(x: Float, y: Float): Int {
        if (y < headerHeightPx || width <= 0) return -1
        val col = ((x / width) * 7f).toInt().coerceIn(0, 6)
        val row = ((y - headerHeightPx) / cellHeightPx).toInt()
        if (row !in 0 until visibleRowCount) return -1
        return cellJds[row * 7 + col]
    }

    private fun dp(value: Float): Float = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value,
        resources.displayMetrics
    )

    private fun sp(value: Float): Float = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_SP,
        value,
        resources.displayMetrics
    )
}
