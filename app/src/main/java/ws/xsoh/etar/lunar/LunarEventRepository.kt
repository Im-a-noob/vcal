package ws.xsoh.etar.lunar

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.CalendarContract
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.Instances
import android.provider.CalendarContract.Reminders
import android.text.format.DateUtils
import android.util.Log
import androidx.core.content.edit
import com.android.calendar.Utils
import com.android.calendar.calendarcommon2.Time
import com.android.calendar.settings.GeneralPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

/**
 * Persisted definition for a user-created Lunar or fallback local event rule.
 * For Lunar yearly events (e.g. ngày giỗ), this rule materializes real [Events] + [Reminders]
 * rows into Android's Calendar Provider for multiple upcoming years so Etar's Week/Day/Agenda
 * views, reminders, and all 3 AppWidgets automatically stay in sync.
 */
data class LunarEventRule(
    val id: String,
    val title: String,
    val notes: String,
    val isLunar: Boolean,
    val year: Int,
    val month: Int,
    val day: Int,
    val isLeapMonth: Boolean,
    val hour: Int,
    val minute: Int,
    val repeatYearly: Boolean,
    val reminderMinutes: Int, // -1 = none, 0 = on time, 15, 60, 1440
    val calendarId: Long,
    val providerEventIds: List<Long>
)

/**
 * Writable Calendar Provider account option for saving newly created events.
 */
data class WritableCalendarOption(
    val id: Long,
    val displayName: String,
    val accountName: String,
    val color: Int
)

/**
 * Unified event card model shown in the Lịch Việt Month Dashboard ("Sự kiện trong ngày")
 * and the yearly Personal Events sheet ("Sự kiện -> Cá nhân").
 */
data class DayEventSummary(
    val providerEventId: Long,
    val lunarRuleId: String?,
    val title: String,
    val notes: String,
    val startMillis: Long,
    val endMillis: Long,
    val allDay: Boolean,
    val julianDay: Int,
    val color: Int,
    val subtitleLine1: String,
    val subtitleLine2: String
)

/**
 * Repository bridging Lịch Việt events with Android's Calendar Provider (`CalendarContract`)
 * and lightweight local rule storage for Lunar yearly recurrence.
 */
object LunarEventRepository {

    private const val TAG = "LunarEventRepository"
    private const val PREFS_NAME = "etar_lunar_event_rules"
    private const val KEY_RULES_JSON = "rules_json_v1"
    private const val YEARLY_LUNAR_HORIZON_YEARS = 10
    private const val LUNAR_TAG_PREFIX = "[Âm lịch"

    fun loadAllRules(context: Context): List<LunarEventRule> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_RULES_JSON, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val result = ArrayList<LunarEventRule>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val idsArr = obj.optJSONArray("providerEventIds")
                val ids = ArrayList<Long>()
                if (idsArr != null) {
                    for (j in 0 until idsArr.length()) {
                        ids.add(idsArr.getLong(j))
                    }
                }
                result.add(
                    LunarEventRule(
                        id = obj.getString("id"),
                        title = obj.getString("title"),
                        notes = obj.optString("notes", ""),
                        isLunar = obj.optBoolean("isLunar", true),
                        year = obj.getInt("year"),
                        month = obj.getInt("month"),
                        day = obj.getInt("day"),
                        isLeapMonth = obj.optBoolean("isLeapMonth", false),
                        hour = obj.optInt("hour", 9),
                        minute = obj.optInt("minute", 0),
                        repeatYearly = obj.optBoolean("repeatYearly", false),
                        reminderMinutes = obj.optInt("reminderMinutes", 0),
                        calendarId = obj.optLong("calendarId", -1L),
                        providerEventIds = ids
                    )
                )
            }
            result
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse lunar event rules", e)
            emptyList()
        }
    }

    private fun saveAllRules(context: Context, rules: List<LunarEventRule>) {
        val arr = JSONArray()
        for (rule in rules) {
            val obj = JSONObject().apply {
                put("id", rule.id)
                put("title", rule.title)
                put("notes", rule.notes)
                put("isLunar", rule.isLunar)
                put("year", rule.year)
                put("month", rule.month)
                put("day", rule.day)
                put("isLeapMonth", rule.isLeapMonth)
                put("hour", rule.hour)
                put("minute", rule.minute)
                put("repeatYearly", rule.repeatYearly)
                put("reminderMinutes", rule.reminderMinutes)
                put("calendarId", rule.calendarId)
                put("providerEventIds", JSONArray(rule.providerEventIds))
            }
            arr.put(obj)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit(commit = true) {
            putString(KEY_RULES_JSON, arr.toString())
        }
    }

    /**
     * Queries writable visible calendars from Calendar Provider, preferring Etar's default calendar.
     */
    fun getDefaultWritableCalendar(context: Context): WritableCalendarOption? {
        if (!Utils.isCalendarPermissionGranted(context, true)) return null
        val projection = arrayOf(
            Calendars._ID,
            Calendars.CALENDAR_DISPLAY_NAME,
            Calendars.ACCOUNT_NAME,
            Calendars.CALENDAR_COLOR,
            Calendars.IS_PRIMARY
        )
        val selection = "${Calendars.CALENDAR_ACCESS_LEVEL}>=${Calendars.CAL_ACCESS_CONTRIBUTOR} AND ${Calendars.VISIBLE}=1"
        val defaultCalName = Utils.getSharedPreference(
            context,
            GeneralPreferences.KEY_DEFAULT_CALENDAR,
            null as String?
        )
        var fallback: WritableCalendarOption? = null
        var primary: WritableCalendarOption? = null
        try {
            context.contentResolver.query(
                Calendars.CONTENT_URI,
                projection,
                selection,
                null,
                null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(0)
                    val displayName = cursor.getString(1) ?: ""
                    val accountName = cursor.getString(2) ?: ""
                    val color = cursor.getInt(3)
                    val isPrimary = cursor.getInt(4) == 1
                    val option = WritableCalendarOption(id, displayName, accountName, color)
                    if (fallback == null) fallback = option
                    if (isPrimary && primary == null) primary = option
                    if (!defaultCalName.isNullOrEmpty() &&
                        (displayName == defaultCalName || accountName == defaultCalName)
                    ) {
                        return option
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error querying writable calendars", e)
        }
        return primary ?: fallback
    }

    /**
     * Creates a new Solar or Lunar event (optionally repeating yearly) and syncs it to
     * Android's Calendar Provider + Reminders when available, while persisting lunar metadata.
     *
     * @return pair of `(savedToProvider, createdRuleOrNull)`
     */
    fun createEvent(
        context: Context,
        title: String,
        notes: String,
        isLunar: Boolean,
        year: Int,
        month: Int,
        day: Int,
        isLeapMonth: Boolean,
        hour: Int,
        minute: Int,
        repeatYearly: Boolean,
        reminderMinutes: Int
    ): Pair<Boolean, LunarEventRule?> {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return Pair(false, null)

        val defaultCal = getDefaultWritableCalendar(context)
        val canWriteProvider = defaultCal != null && Utils.isCalendarPermissionGranted(context, true)
        val tzId = Utils.getTimeZone(context, null) ?: TimeZone.getDefault().id
        val providerIds = ArrayList<Long>()

        if (isLunar) {
            val yearCount = if (repeatYearly) YEARLY_LUNAR_HORIZON_YEARS else 1
            val leapSuffix = if (isLeapMonth) " Nhuận" else ""
            val tag = String.format(
                Locale.US,
                "%s %02d/%02d%s%s]",
                LUNAR_TAG_PREFIX,
                day,
                month,
                leapSuffix,
                if (repeatYearly) " · Hằng năm" else ""
            )
            val fullDescription = if (notes.isBlank()) tag else "${notes.trim()}\n\n$tag"

            if (canWriteProvider && defaultCal != null) {
                for (offset in 0 until yearCount) {
                    val targetLunarYear = year + offset
                    val solar = VietnameseLunarDetails.convertLunarToSolarOrNull(
                        targetLunarYear, month, day, isLeapMonth
                    ) ?: continue // Skip years lacking day 30 or leap month
                    val eventId = insertProviderEvent(
                        context = context,
                        calendarId = defaultCal.id,
                        title = cleanTitle,
                        description = fullDescription,
                        solarYear = solar.year,
                        solarMonth = solar.month,
                        solarDay = solar.day,
                        hour = hour,
                        minute = minute,
                        tzId = tzId,
                        rrule = null,
                        reminderMinutes = reminderMinutes
                    )
                    if (eventId > 0L) {
                        providerIds.add(eventId)
                    }
                }
            }

            val rule = LunarEventRule(
                id = UUID.randomUUID().toString(),
                title = cleanTitle,
                notes = notes.trim(),
                isLunar = true,
                year = year,
                month = month,
                day = day,
                isLeapMonth = isLeapMonth,
                hour = hour,
                minute = minute,
                repeatYearly = repeatYearly,
                reminderMinutes = reminderMinutes,
                calendarId = defaultCal?.id ?: -1L,
                providerEventIds = providerIds
            )
            val updated = loadAllRules(context).toMutableList()
            updated.add(rule)
            saveAllRules(context, updated)
            Utils.sendUpdateWidgetIntent(context)
            return Pair(providerIds.isNotEmpty(), rule)
        } else {
            val rrule = if (repeatYearly) "FREQ=YEARLY" else null
            var eventId = -1L
            if (canWriteProvider && defaultCal != null) {
                eventId = insertProviderEvent(
                    context = context,
                    calendarId = defaultCal.id,
                    title = cleanTitle,
                    description = notes.trim(),
                    solarYear = year,
                    solarMonth = month,
                    solarDay = day,
                    hour = hour,
                    minute = minute,
                    tzId = tzId,
                    rrule = rrule,
                    reminderMinutes = reminderMinutes
                )
                if (eventId > 0L) {
                    providerIds.add(eventId)
                }
            }
            // If no writable system calendar exists yet, persist as a local rule so user never loses it
            var savedRule: LunarEventRule? = null
            if (eventId <= 0L) {
                savedRule = LunarEventRule(
                    id = UUID.randomUUID().toString(),
                    title = cleanTitle,
                    notes = notes.trim(),
                    isLunar = false,
                    year = year,
                    month = month,
                    day = day,
                    isLeapMonth = false,
                    hour = hour,
                    minute = minute,
                    repeatYearly = repeatYearly,
                    reminderMinutes = reminderMinutes,
                    calendarId = -1L,
                    providerEventIds = emptyList()
                )
                val updated = loadAllRules(context).toMutableList()
                updated.add(savedRule)
                saveAllRules(context, updated)
            }
            Utils.sendUpdateWidgetIntent(context)
            return Pair(eventId > 0L, savedRule)
        }
    }

    fun deleteRule(context: Context, ruleId: String) {
        val rules = loadAllRules(context)
        val target = rules.firstOrNull { it.id == ruleId } ?: return
        if (target.providerEventIds.isNotEmpty() && Utils.isCalendarPermissionGranted(context, true)) {
            for (eventId in target.providerEventIds) {
                try {
                    val uri = ContentUris.withAppendedId(Events.CONTENT_URI, eventId)
                    context.contentResolver.delete(uri, null, null)
                } catch (e: Exception) {
                    Log.w(TAG, "Could not delete provider event $eventId", e)
                }
            }
        }
        saveAllRules(context, rules.filterNot { it.id == ruleId })
        Utils.sendUpdateWidgetIntent(context)
    }

    private fun insertProviderEvent(
        context: Context,
        calendarId: Long,
        title: String,
        description: String,
        solarYear: Int,
        solarMonth: Int,
        solarDay: Int,
        hour: Int,
        minute: Int,
        tzId: String,
        rrule: String?,
        reminderMinutes: Int
    ): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone(tzId))
        cal.clear()
        cal.set(solarYear, solarMonth - 1, solarDay, hour, minute, 0)
        val startMillis = cal.timeInMillis
        val endMillis = startMillis + DateUtils.HOUR_IN_MILLIS

        val values = ContentValues().apply {
            put(Events.CALENDAR_ID, calendarId)
            put(Events.TITLE, title)
            put(Events.DESCRIPTION, description)
            put(Events.DTSTART, startMillis)
            put(Events.EVENT_TIMEZONE, tzId)
            put(Events.ALL_DAY, 0)
            if (rrule != null) {
                put(Events.RRULE, rrule)
                put(Events.DURATION, "PT1H")
            } else {
                put(Events.DTEND, endMillis)
            }
            if (reminderMinutes >= 0) {
                put(Events.HAS_ALARM, 1)
            }
        }

        return try {
            val uri: Uri? = context.contentResolver.insert(Events.CONTENT_URI, values)
            val eventId = uri?.lastPathSegment?.toLongOrNull() ?: -1L
            if (eventId > 0L && reminderMinutes >= 0) {
                val reminderValues = ContentValues().apply {
                    put(Reminders.EVENT_ID, eventId)
                    put(Reminders.MINUTES, reminderMinutes)
                    put(Reminders.METHOD, Reminders.METHOD_ALERT)
                }
                context.contentResolver.insert(Reminders.CONTENT_URI, reminderValues)
            }
            eventId
        } catch (e: Exception) {
            Log.e(TAG, "Error inserting CalendarContract event", e)
            -1L
        }
    }

    /**
     * Queries all Julian days inside [startJulianDay]..[endJulianDay] that contain at least one event.
     */
    fun queryEventJulianDaysInRange(
        context: Context,
        startJulianDay: Int,
        endJulianDay: Int
    ): Set<Int> {
        val result = HashSet<Int>(32)

        // 1. Calendar Provider instances
        if (Utils.isCalendarPermissionGranted(context, false)) {
            val tz = Utils.getTimeZone(context, null) ?: TimeZone.getDefault().id
            val tStart = Time(tz).apply { setJulianDay(startJulianDay - 1) }
            val tEnd = Time(tz).apply { setJulianDay(endJulianDay + 2) }
            val uri = Uri.withAppendedPath(
                Instances.CONTENT_URI,
                "${tStart.toMillis()}/${tEnd.toMillis()}"
            )
            val projection = arrayOf(Instances.START_DAY, Instances.END_DAY)
            val selection = "${Calendars.VISIBLE}=1"
            try {
                context.contentResolver.query(uri, projection, selection, null, null)?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val sDay = cursor.getInt(0).coerceAtLeast(startJulianDay)
                        val eDay = cursor.getInt(1).coerceAtMost(endJulianDay)
                        for (jd in sDay..eDay) {
                            result.add(jd)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error querying month event dots", e)
            }
        }

        // 2. Local lunar/fallback rules (ensures dots appear even for local-only events)
        val startSolar = VietnameseLunarEngine.jdToDate(startJulianDay)
        val endSolar = VietnameseLunarEngine.jdToDate(endJulianDay)
        for (rule in loadAllRules(context)) {
            for (occJd in resolveRuleJulianDaysInYearSpan(rule, startSolar.year - 1, endSolar.year + 1)) {
                if (occJd in startJulianDay..endJulianDay) {
                    result.add(occJd)
                }
            }
        }
        return result
    }

    /**
     * Queries all events occurring on a single [julianDay] (both Calendar Provider and local rules).
     */
    fun queryEventsForDay(context: Context, julianDay: Int): List<DayEventSummary> {
        val items = ArrayList<DayEventSummary>()
        val rules = loadAllRules(context)
        val ruleByProviderId = HashMap<Long, LunarEventRule>()
        for (rule in rules) {
            for (pid in rule.providerEventIds) {
                ruleByProviderId[pid] = rule
            }
        }
        val matchedRuleIds = HashSet<String>()

        if (Utils.isCalendarPermissionGranted(context, false)) {
            val tz = Utils.getTimeZone(context, null) ?: TimeZone.getDefault().id
            val tStart = Time(tz).apply { setJulianDay(julianDay - 1) }
            val tEnd = Time(tz).apply { setJulianDay(julianDay + 2) }
            val uri = Uri.withAppendedPath(
                Instances.CONTENT_URI,
                "${tStart.toMillis()}/${tEnd.toMillis()}"
            )
            val projection = arrayOf(
                Instances.EVENT_ID,
                Instances.TITLE,
                Instances.DESCRIPTION,
                Instances.BEGIN,
                Instances.END,
                Instances.ALL_DAY,
                Instances.START_DAY,
                Instances.END_DAY,
                Instances.DISPLAY_COLOR
            )
            val selection = "${Calendars.VISIBLE}=1"
            val sortOrder = "${Instances.ALL_DAY} DESC, ${Instances.START_MINUTE} ASC, ${Instances.TITLE} ASC"
            try {
                context.contentResolver.query(uri, projection, selection, null, sortOrder)?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val sDay = cursor.getInt(6)
                        val eDay = cursor.getInt(7)
                        if (julianDay < sDay || julianDay > eDay) continue

                        val eventId = cursor.getLong(0)
                        val title = cursor.getString(1)?.takeIf { it.isNotBlank() } ?: "(Không tiêu đề)"
                        val desc = cursor.getString(2) ?: ""
                        val begin = cursor.getLong(3)
                        val end = cursor.getLong(4)
                        val allDay = cursor.getInt(5) != 0
                        val color = Utils.getDisplayColorFromColor(context, cursor.getInt(8))

                        val linkedRule = ruleByProviderId[eventId]
                        if (linkedRule != null) {
                            matchedRuleIds.add(linkedRule.id)
                            items.add(buildRuleSummary(linkedRule, eventId, julianDay, color))
                        } else {
                            val timeStr = if (allDay) {
                                "Cả ngày"
                            } else {
                                formatClockTime(begin, tz)
                            }
                            val lunar = VietnameseLunarCalendar.fromJulianDay(julianDay)
                            val line1 = "$timeStr · ${lunar.dayMonthLabel} · Âm lịch"
                            val line2 = if (desc.isNotBlank()) desc.lineSequence().first().take(60) else "Lịch hệ thống"
                            items.add(
                                DayEventSummary(
                                    providerEventId = eventId,
                                    lunarRuleId = null,
                                    title = title,
                                    notes = desc,
                                    startMillis = begin,
                                    endMillis = end,
                                    allDay = allDay,
                                    julianDay = julianDay,
                                    color = color,
                                    subtitleLine1 = line1,
                                    subtitleLine2 = line2
                                )
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error querying events for day $julianDay", e)
            }
        }

        // Add any local rules occurring on this day that were not already returned via Calendar Provider
        val solar = VietnameseLunarEngine.jdToDate(julianDay)
        for (rule in rules) {
            if (matchedRuleIds.contains(rule.id)) continue
            val jds = resolveRuleJulianDaysInYearSpan(rule, solar.year - 1, solar.year + 1)
            if (jds.contains(julianDay)) {
                items.add(buildRuleSummary(rule, -1L, julianDay, 0xFFD9685B.toInt()))
            }
        }

        return items
    }

    /**
     * Queries all personal events occurring in [solarYear] for the `Sự kiện -> Cá nhân` sheet.
     */
    fun queryPersonalEventsForYear(context: Context, solarYear: Int): List<DayEventSummary> {
        val items = ArrayList<DayEventSummary>()
        val rules = loadAllRules(context)
        val ruleByProviderId = HashMap<Long, LunarEventRule>()
        for (rule in rules) {
            for (pid in rule.providerEventIds) {
                ruleByProviderId[pid] = rule
            }
        }
        val matchedRuleDayKeys = HashSet<String>()

        val yearStartJd = VietnameseLunarEngine.jdFromDate(1, 1, solarYear)
        val yearEndJd = VietnameseLunarEngine.jdFromDate(31, 12, solarYear)

        if (Utils.isCalendarPermissionGranted(context, false)) {
            val tz = Utils.getTimeZone(context, null) ?: TimeZone.getDefault().id
            val tStart = Time(tz).apply { setJulianDay(yearStartJd) }
            val tEnd = Time(tz).apply { setJulianDay(yearEndJd + 1) }
            val uri = Uri.withAppendedPath(
                Instances.CONTENT_URI,
                "${tStart.toMillis()}/${tEnd.toMillis()}"
            )
            val projection = arrayOf(
                Instances.EVENT_ID,
                Instances.TITLE,
                Instances.DESCRIPTION,
                Instances.BEGIN,
                Instances.END,
                Instances.ALL_DAY,
                Instances.START_DAY,
                Instances.DISPLAY_COLOR
            )
            val selection = "${Calendars.VISIBLE}=1"
            val sortOrder = "${Instances.START_DAY} ASC, ${Instances.START_MINUTE} ASC LIMIT 250"
            try {
                context.contentResolver.query(uri, projection, selection, null, sortOrder)?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val sDay = cursor.getInt(6)
                        if (sDay < yearStartJd || sDay > yearEndJd) continue
                        val eventId = cursor.getLong(0)
                        val title = cursor.getString(1)?.takeIf { it.isNotBlank() } ?: "(Không tiêu đề)"
                        val desc = cursor.getString(2) ?: ""
                        val begin = cursor.getLong(3)
                        val end = cursor.getLong(4)
                        val allDay = cursor.getInt(5) != 0
                        val color = Utils.getDisplayColorFromColor(context, cursor.getInt(7))

                        val linkedRule = ruleByProviderId[eventId]
                        if (linkedRule != null) {
                            matchedRuleDayKeys.add("${linkedRule.id}_$sDay")
                            items.add(buildRuleSummary(linkedRule, eventId, sDay, color))
                        } else {
                            val timeStr = if (allDay) "Cả ngày" else formatClockTime(begin, tz)
                            val lunar = VietnameseLunarCalendar.fromJulianDay(sDay)
                            items.add(
                                DayEventSummary(
                                    providerEventId = eventId,
                                    lunarRuleId = null,
                                    title = title,
                                    notes = desc,
                                    startMillis = begin,
                                    endMillis = end,
                                    allDay = allDay,
                                    julianDay = sDay,
                                    color = color,
                                    subtitleLine1 = "$timeStr · ${lunar.dayMonthLabel} · Âm lịch",
                                    subtitleLine2 = "Cá nhân · Lịch hệ thống"
                                )
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error querying yearly events for $solarYear", e)
            }
        }

        // Include any local lunar/fallback rules occurring inside solarYear
        for (rule in rules) {
            for (occJd in resolveRuleJulianDaysInYearSpan(rule, solarYear - 1, solarYear + 1)) {
                if (occJd in yearStartJd..yearEndJd) {
                    val key = "${rule.id}_$occJd"
                    if (!matchedRuleDayKeys.contains(key)) {
                        items.add(buildRuleSummary(rule, -1L, occJd, 0xFFD9685B.toInt()))
                    }
                }
            }
        }

        items.sortWith(compareBy<DayEventSummary> { it.julianDay }.thenBy { it.startMillis })
        return items
    }

    private fun resolveRuleJulianDaysInYearSpan(
        rule: LunarEventRule,
        fromYear: Int,
        toYear: Int
    ): List<Int> {
        val result = ArrayList<Int>(4)
        if (rule.isLunar) {
            if (rule.repeatYearly) {
                for (ly in fromYear..toYear) {
                    if (ly < rule.year) continue
                    val solar = VietnameseLunarDetails.convertLunarToSolarOrNull(
                        ly, rule.month, rule.day, rule.isLeapMonth
                    ) ?: continue
                    result.add(VietnameseLunarEngine.jdFromDate(solar.day, solar.month, solar.year))
                }
            } else {
                val solar = VietnameseLunarDetails.convertLunarToSolarOrNull(
                    rule.year, rule.month, rule.day, rule.isLeapMonth
                )
                if (solar != null) {
                    result.add(VietnameseLunarEngine.jdFromDate(solar.day, solar.month, solar.year))
                }
            }
        } else {
            if (rule.repeatYearly) {
                for (sy in fromYear..toYear) {
                    if (sy < rule.year) continue
                    if (rule.month == 2 && rule.day == 29 && !isSolarLeap(sy)) continue
                    result.add(VietnameseLunarEngine.jdFromDate(rule.day, rule.month, sy))
                }
            } else {
                result.add(VietnameseLunarEngine.jdFromDate(rule.day, rule.month, rule.year))
            }
        }
        return result
    }

    private fun buildRuleSummary(
        rule: LunarEventRule,
        providerEventId: Long,
        julianDay: Int,
        color: Int
    ): DayEventSummary {
        val solar = VietnameseLunarEngine.jdToDate(julianDay)
        val cal = Calendar.getInstance()
        cal.clear()
        cal.set(solar.year, solar.month - 1, solar.day, rule.hour, rule.minute, 0)
        val startMillis = cal.timeInMillis
        val endMillis = startMillis + DateUtils.HOUR_IN_MILLIS

        val timeText = String.format(Locale.US, "%02d:%02d", rule.hour, rule.minute)
        val datePart = if (rule.isLunar) {
            val leap = if (rule.isLeapMonth) "N" else ""
            String.format(Locale.US, "%02d/%02d%s · Âm lịch", rule.day, rule.month, leap)
        } else {
            String.format(Locale.US, "%02d/%02d · Dương lịch", rule.day, rule.month)
        }
        val repeatPart = if (rule.repeatYearly) " · Hằng năm" else ""
        val line1 = "$timeText · $datePart$repeatPart"

        val reminderPart = if (rule.reminderMinutes >= 0) " · Có nhắc lịch" else ""
        val line2 = "Cá nhân$reminderPart"

        return DayEventSummary(
            providerEventId = providerEventId,
            lunarRuleId = rule.id,
            title = rule.title,
            notes = rule.notes,
            startMillis = startMillis,
            endMillis = endMillis,
            allDay = false,
            julianDay = julianDay,
            color = color,
            subtitleLine1 = line1,
            subtitleLine2 = line2
        )
    }

    private fun formatClockTime(millis: Long, tzId: String): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone(tzId))
        cal.timeInMillis = millis
        return String.format(
            Locale.US,
            "%02d:%02d",
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE)
        )
    }

    private fun isSolarLeap(year: Int): Boolean {
        return (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)
    }
}
