package ws.xsoh.etar.lunar

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.android.calendar.settings.GeneralPreferences

/**
 * Centralized SharedPreferences storage for Vietnamese Lunar Calendar settings
 * across the main Etar app and per-instance AppWidgets.
 */
object LunarPreferences {

    const val KEY_CATEGORY_LUNAR = "preferences_lunar_category"
    const val KEY_SHOW_LUNAR_APP = "pref_lunar_show_in_app"
    const val KEY_SHOW_LUNAR_WIDGET = "pref_lunar_show_in_widget"
    const val KEY_HIGHLIGHT_SPECIAL_DAYS = "pref_lunar_highlight_special_days"
    const val KEY_SHOW_HOLIDAYS_CANCHI = "pref_lunar_show_holidays_canchi"

    private const val KEY_WIDGET_LUNAR_PREFIX = "widget_lunar_enabled_"

    const val DEFAULT_SHOW_LUNAR_APP = true
    const val DEFAULT_SHOW_LUNAR_WIDGET = true
    const val DEFAULT_HIGHLIGHT_SPECIAL_DAYS = true
    const val DEFAULT_SHOW_HOLIDAYS_CANCHI = true

    private fun prefs(context: Context): SharedPreferences {
        return GeneralPreferences.getSharedPreferences(context)
    }

    @JvmStatic
    fun isLunarEnabledInApp(context: Context?): Boolean {
        if (context == null) return false
        return prefs(context).getBoolean(KEY_SHOW_LUNAR_APP, DEFAULT_SHOW_LUNAR_APP)
    }

    @JvmStatic
    fun isLunarEnabledInWidgetGlobal(context: Context?): Boolean {
        if (context == null) return false
        return prefs(context).getBoolean(KEY_SHOW_LUNAR_WIDGET, DEFAULT_SHOW_LUNAR_WIDGET)
    }

    /**
     * Returns whether Vietnamese Lunar dates should be shown for a specific [appWidgetId].
     * Falls back to the global widget lunar preference if no per-widget override was saved.
     */
    @JvmStatic
    fun isLunarEnabledForWidget(context: Context?, appWidgetId: Int): Boolean {
        if (context == null) return false
        val sp = prefs(context)
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            val widgetKey = KEY_WIDGET_LUNAR_PREFIX + appWidgetId
            if (sp.contains(widgetKey)) {
                return sp.getBoolean(widgetKey, DEFAULT_SHOW_LUNAR_WIDGET)
            }
        }
        return sp.getBoolean(KEY_SHOW_LUNAR_WIDGET, DEFAULT_SHOW_LUNAR_WIDGET)
    }

    @JvmStatic
    fun saveWidgetLunarEnabled(context: Context, appWidgetId: Int, enabled: Boolean) {
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
        prefs(context).edit(commit = true) {
            putBoolean(KEY_WIDGET_LUNAR_PREFIX + appWidgetId, enabled)
        }
    }

    @JvmStatic
    fun deleteWidgetLunarPreference(context: Context, appWidgetId: Int) {
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
        prefs(context).edit {
            remove(KEY_WIDGET_LUNAR_PREFIX + appWidgetId)
        }
    }

    @JvmStatic
    fun isHighlightSpecialDaysEnabled(context: Context?): Boolean {
        if (context == null) return false
        return prefs(context).getBoolean(KEY_HIGHLIGHT_SPECIAL_DAYS, DEFAULT_HIGHLIGHT_SPECIAL_DAYS)
    }

    @JvmStatic
    fun isShowHolidaysAndCanChiEnabled(context: Context?): Boolean {
        if (context == null) return false
        return prefs(context).getBoolean(KEY_SHOW_HOLIDAYS_CANCHI, DEFAULT_SHOW_HOLIDAYS_CANCHI)
    }

    @JvmStatic
    fun isLunarPreferenceKey(key: String?): Boolean {
        return key == KEY_SHOW_LUNAR_APP ||
            key == KEY_SHOW_LUNAR_WIDGET ||
            key == KEY_HIGHLIGHT_SPECIAL_DAYS ||
            key == KEY_SHOW_HOLIDAYS_CANCHI
    }
}
