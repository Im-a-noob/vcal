package ws.xsoh.etar.lunar

import android.content.Context
import android.graphics.Color
import android.text.SpannableString
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import com.android.calendar.calendarcommon2.Time
import com.android.calendar.theme.getColor
import java.util.TimeZone

/**
 * UI formatting and theme-aware styling helper for rendering Vietnamese Lunar Calendar info
 * across Etar's Month, Week, Day, Agenda, Event Info/Editor views, and AppWidgets.
 *
 * Isolates all lunar presentation rules inside `ws.xsoh.etar.lunar` so upstream Etar classes
 * only require minimal, clean integration hooks.
 */
object LunarDisplayHelper {

    /**
     * Resolves a [LunarDate] from epoch milliseconds in the given [timeZone].
     */
    @JvmStatic
    fun fromMillis(millis: Long, timeZone: String?): LunarDate {
        val t = if (TextUtils.isEmpty(timeZone)) Time() else Time(timeZone)
        t.set(millis)
        val julianDay = Time.getJulianDay(millis, t.gmtOffset)
        return VietnameseLunarCalendar.fromJulianDay(julianDay)
    }

    /**
     * Returns true if the given [lunarDate] should be highlighted with accent color
     * (Mùng 1, Rằm 15, or Vietnamese lunar holiday according to user settings).
     */
    @JvmStatic
    fun shouldHighlight(context: Context, lunarDate: LunarDate): Boolean {
        val highlightSpecial = LunarPreferences.isHighlightSpecialDaysEnabled(context)
        val showHolidays = LunarPreferences.isShowHolidaysAndCanChiEnabled(context)
        return (highlightSpecial && lunarDate.isSpecialDay) || (showHolidays && lunarDate.hasHoliday)
    }

    /**
     * Returns the concise cell label for Month View cells:
     * - If holidays are enabled and the date is a holiday, returns the short holiday name.
     * - Otherwise returns `"1/8"` / `"1/8N"` on Mùng 1 or `"2".."30"` on other days.
     */
    @JvmStatic
    fun getMonthCellLabel(context: Context, lunarDate: LunarDate): String {
        val showHolidays = LunarPreferences.isShowHolidaysAndCanChiEnabled(context)
        val isVi = VietnameseLunarCalendar.isVietnameseLocale()
        return lunarDate.formatCellLabel(isVietnamese = isVi, showHoliday = showHolidays)
    }

    /**
     * Returns the compact numeric label for tight spaces (Week header, Month/Week widget cells):
     * `"1/8"`, `"1/8N"`, `"15"`, `"29"`, `"30"`.
     */
    @JvmStatic
    fun getCompactCellLabel(lunarDate: LunarDate): String = lunarDate.shortLabel

    /**
     * Theme-aware text color for normal lunar labels (compatible with Light, Dark, and Pure Black).
     */
    @JvmStatic
    fun getLunarTextColor(context: Context, isFocusMonth: Boolean): Int {
        return if (isFocusMonth) {
            getColor(context, "lunar_text_normal")
        } else {
            getColor(context, "lunar_text_other_month")
        }
    }

    /**
     * Theme-aware accent color for Mùng 1, Rằm (15), and Vietnamese lunar holidays.
     */
    @JvmStatic
    fun getLunarAccentColor(context: Context, isFocusMonth: Boolean): Int {
        val accent = getColor(context, "lunar_text_special")
        return if (isFocusMonth) {
            accent
        } else {
            // Soften accent alpha for out-of-focus month cells
            Color.argb(138, Color.red(accent), Color.green(accent), Color.blue(accent))
        }
    }

    /**
     * Resolves the exact ARGB color for a [lunarDate] in Month/Week/Day views.
     */
    @JvmStatic
    fun resolveCellColor(context: Context, lunarDate: LunarDate, isFocusMonth: Boolean): Int {
        return if (shouldHighlight(context, lunarDate)) {
            getLunarAccentColor(context, isFocusMonth)
        } else {
            getLunarTextColor(context, isFocusMonth)
        }
    }

    /**
     * Formats full lunar subtitle for Day/Agenda toolbar, e.g.:
     * `"Thứ Tư • 1/11 Âm lịch (Bính Ngọ)"` or `"Thứ Tư • 15/8 Âm lịch (Bính Ngọ) • Tết Trung Thu"`.
     */
    @JvmStatic
    fun appendLunarToToolbarSubtitle(
        context: Context,
        baseSubtitle: String?,
        millis: Long,
        timeZone: String?
    ): String {
        val base = baseSubtitle ?: ""
        if (!LunarPreferences.isLunarEnabledInApp(context)) {
            return base
        }
        val lunar = fromMillis(millis, timeZone)
        val isVi = VietnameseLunarCalendar.isVietnameseLocale()
        val showHolidayAndCanChi = LunarPreferences.isShowHolidaysAndCanChiEnabled(context)
        val lunarPart = lunar.formatFull(
            isVietnamese = isVi,
            includeCanChi = showHolidayAndCanChi,
            includeHoliday = showHolidayAndCanChi
        )
        return if (base.isEmpty()) lunarPart else "$base • $lunarPart"
    }

    /**
     * Formats lunar subtitle for Month View toolbar.
     * Shows full lunar info of the selected/current date (e.g. `"1/11 Âm lịch (Bính Ngọ)"`).
     */
    @JvmStatic
    fun formatMonthToolbarSubtitle(context: Context, millis: Long, timeZone: String?): String {
        if (!LunarPreferences.isLunarEnabledInApp(context)) {
            return ""
        }
        val lunar = fromMillis(millis, timeZone)
        val isVi = VietnameseLunarCalendar.isVietnameseLocale()
        val showHolidayAndCanChi = LunarPreferences.isShowHolidaysAndCanChiEnabled(context)
        return lunar.formatFull(
            isVietnamese = isVi,
            includeCanChi = showHolidayAndCanChi,
            includeHoliday = showHolidayAndCanChi
        )
    }

    /**
     * Formats lunar label for single-day `DayView` header bar, e.g.:
     * `"15/8 Âm lịch (Bính Ngọ) • Tết Trung Thu"` or `"15/8 ÂL"`.
     */
    @JvmStatic
    fun formatDayViewHeaderLunar(context: Context, julianDay: Int): String {
        if (!LunarPreferences.isLunarEnabledInApp(context)) return ""
        val lunar = VietnameseLunarCalendar.fromJulianDay(julianDay)
        val isVi = VietnameseLunarCalendar.isVietnameseLocale()
        val showHolidayAndCanChi = LunarPreferences.isShowHolidaysAndCanChiEnabled(context)
        return lunar.formatFull(
            isVietnamese = isVi,
            includeCanChi = showHolidayAndCanChi,
            includeHoliday = showHolidayAndCanChi
        )
    }

    /**
     * Formats lunar text appended next to the solar date in Agenda View day headers.
     * Example: `" • 15/8 ÂL • Tết Trung Thu"` or `" • 2/11 ÂL"`.
     */
    @JvmStatic
    fun formatAgendaHeaderSuffix(context: Context, julianDay: Int): String {
        if (!LunarPreferences.isLunarEnabledInApp(context)) return ""
        val lunar = VietnameseLunarCalendar.fromJulianDay(julianDay)
        val isVi = VietnameseLunarCalendar.isVietnameseLocale()
        val showHolidayAndCanChi = LunarPreferences.isShowHolidaysAndCanChiEnabled(context)
        val sb = StringBuilder(32)
        sb.append(" • ").append(lunar.formatCompactLabel(isVi))
        if (showHolidayAndCanChi && lunar.holiday != null) {
            sb.append(" • ").append(lunar.holiday.getShortName(isVi))
        }
        return sb.toString()
    }

    /**
     * Formats lunar date line for Event Info (`EventInfoFragment`).
     * Supports both single-day and multi-day events (including all-day UTC normalization).
     */
    @JvmStatic
    fun formatEventInfoLunarLine(
        context: Context,
        startMillis: Long,
        endMillis: Long,
        allDay: Boolean,
        localTimeZone: String?
    ): String {
        if (!LunarPreferences.isLunarEnabledInApp(context)) return ""
        val tz = if (allDay) Time.TIMEZONE_UTC else (localTimeZone ?: TimeZone.getDefault().id)
        val startTime = Time(tz)
        startTime.set(startMillis)
        val startJd = Time.getJulianDay(startMillis, startTime.gmtOffset)

        // All-day events in CalendarProvider have exclusive end midnight -> subtract 1ms
        val adjustedEnd = if (allDay && endMillis > startMillis) endMillis - 1L else endMillis
        val endTime = Time(tz)
        endTime.set(adjustedEnd)
        val endJd = Time.getJulianDay(adjustedEnd, endTime.gmtOffset)

        val startLunar = VietnameseLunarCalendar.fromJulianDay(startJd)
        val isVi = VietnameseLunarCalendar.isVietnameseLocale()
        val showHolidayAndCanChi = LunarPreferences.isShowHolidaysAndCanChiEnabled(context)

        return if (endJd <= startJd) {
            val base = startLunar.formatFull(
                isVietnamese = isVi,
                includeCanChi = showHolidayAndCanChi,
                includeHoliday = showHolidayAndCanChi
            )
            if (showHolidayAndCanChi) {
                "$base\n${startLunar.formatCanChiDetails(isVi)}"
            } else {
                base
            }
        } else {
            val endLunar = VietnameseLunarCalendar.fromJulianDay(endJd)
            val prefix = if (isVi) "Âm lịch: " else "Lunar: "
            val range = if (startLunar.lunarYear == endLunar.lunarYear) {
                val canChiSuffix = if (showHolidayAndCanChi) " (${startLunar.yearCanChi})" else ""
                "$prefix${startLunar.dayMonthLabel} – ${endLunar.dayMonthLabel}$canChiSuffix"
            } else {
                "$prefix${startLunar.dayMonthLabel}/${startLunar.lunarYear} – ${endLunar.dayMonthLabel}/${endLunar.lunarYear}"
            }
            range
        }
    }

    /**
     * Formats solar date text with compact Vietnamese lunar reference for `EditEventView`
     * start/end date buttons, e.g. `"Wed, Dec 9, 2026 (1/11 ÂL)"`.
     */
    @JvmStatic
    fun appendLunarToEditDate(
        context: Context,
        solarDateText: String,
        millis: Long,
        timeZone: String?
    ): String {
        if (!LunarPreferences.isLunarEnabledInApp(context)) return solarDateText
        val lunar = fromMillis(millis, timeZone)
        val isVi = VietnameseLunarCalendar.isVietnameseLocale()
        return "$solarDateText (${lunar.formatCompactLabel(isVi)})"
    }

    /**
     * Appends the Vietnamese Lunar Year Can Chi to the Month Widget header title when lunar
     * and Can Chi display are enabled for [appWidgetId], e.g. `"December 2026 • Bính Ngọ"`.
     */
    @JvmStatic
    fun appendLunarToMonthWidgetTitle(
        context: Context,
        baseTitle: String,
        appWidgetId: Int,
        millis: Long,
        timeZone: String?
    ): String {
        if (!LunarPreferences.isLunarEnabledForWidget(context, appWidgetId)) return baseTitle
        if (!LunarPreferences.isShowHolidaysAndCanChiEnabled(context)) return baseTitle
        val lunar = fromMillis(millis, timeZone)
        return "$baseTitle • ${lunar.yearCanChi}"
    }

    /**
     * Appends compact today's Vietnamese lunar date (and holiday if applicable) to the
     * Agenda Widget header date line, e.g. `"9 thg 12 • 1/11 ÂL"` or `"25 thg 9 • 15/8 ÂL • Trung Thu"`.
     */
    @JvmStatic
    fun appendLunarToAgendaWidgetHeader(
        context: Context,
        baseDate: String,
        appWidgetId: Int,
        millis: Long,
        timeZone: String?
    ): String {
        if (!LunarPreferences.isLunarEnabledForWidget(context, appWidgetId)) return baseDate
        val lunar = fromMillis(millis, timeZone)
        val isVi = VietnameseLunarCalendar.isVietnameseLocale()
        val showHoliday = LunarPreferences.isShowHolidaysAndCanChiEnabled(context)
        val sb = StringBuilder(48)
        sb.append(baseDate).append(" • ").append(lunar.formatCompactLabel(isVi))
        if (showHoliday && lunar.holiday != null) {
            sb.append(" • ").append(lunar.holiday.getShortName(isVi))
        }
        return sb.toString()
    }

    /**
     * Builds a styled [CharSequence] for an Agenda Widget day group header (`appwidget_day.xml`),
     * appending the compact Vietnamese lunar date (and holiday if enabled) and highlighting
     * Mùng 1, Rằm (15), or Vietnamese lunar holidays in accent color.
     */
    @JvmStatic
    fun formatAgendaWidgetDayHeader(
        context: Context,
        baseLabel: String,
        julianDay: Int,
        appWidgetId: Int
    ): CharSequence {
        if (!LunarPreferences.isLunarEnabledForWidget(context, appWidgetId)) return baseLabel
        val lunar = VietnameseLunarCalendar.fromJulianDay(julianDay)
        val isVi = VietnameseLunarCalendar.isVietnameseLocale()
        val showHoliday = LunarPreferences.isShowHolidaysAndCanChiEnabled(context)
        val suffix = StringBuilder(32)
        suffix.append(" • ").append(lunar.formatCompactLabel(isVi))
        if (showHoliday && lunar.holiday != null) {
            suffix.append(" • ").append(lunar.holiday.getShortName(isVi))
        }
        val combined = baseLabel + suffix.toString()
        if (!shouldHighlight(context, lunar)) {
            return combined
        }
        val spannable = SpannableString(combined)
        val accentColor = getLunarAccentColor(context, true)
        spannable.setSpan(
            ForegroundColorSpan(accentColor),
            baseLabel.length,
            combined.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        )
        return spannable
    }
}
