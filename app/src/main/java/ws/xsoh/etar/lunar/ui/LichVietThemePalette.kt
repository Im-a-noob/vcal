package ws.xsoh.etar.lunar.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import com.android.calendar.theme.ThemeUtils
import com.android.calendar.theme.ThemeUtils.isPureBlackModeEnabled
import com.android.calendar.theme.isSystemInDarkTheme
import com.android.calendar.theme.model.Theme

/**
 * Adaptive warm-editorial color palette for the Lịch Việt dashboard and bottom sheets.
 * Automatically resolves to Light, Dark, or Pure Black (AMOLED) matching Etar's theme settings.
 */
data class LichVietPalette(
    val isDark: Boolean,
    val isPureBlack: Boolean,
    val background: Int,
    val sheetBackground: Int,
    val surfaceCard: Int,
    val surfacePill: Int,
    val surfaceSegmentBg: Int,
    val surfaceSegmentSelected: Int,
    val border: Int,
    val gridDivider: Int,
    val accentTerracotta: Int,
    val selectedCellFill: Int,
    val selectedCellText: Int,
    val accentGold: Int,
    val auspiciousBadgeBg: Int,
    val auspiciousBadgeText: Int,
    val inauspiciousBadgeBg: Int,
    val inauspiciousBadgeText: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val textMuted: Int,
    val rippleColor: Int
)

object LichVietThemePalette {

    private val DARK = LichVietPalette(
        isDark = true,
        isPureBlack = false,
        background = Color.parseColor("#111113"),
        sheetBackground = Color.parseColor("#161618"),
        surfaceCard = Color.parseColor("#1C1C1E"),
        surfacePill = Color.parseColor("#262629"),
        surfaceSegmentBg = Color.parseColor("#232326"),
        surfaceSegmentSelected = Color.parseColor("#35353A"),
        border = Color.parseColor("#2F2F34"),
        gridDivider = Color.parseColor("#29292E"),
        accentTerracotta = Color.parseColor("#D9685B"),
        selectedCellFill = Color.parseColor("#A8443A"),
        selectedCellText = Color.WHITE,
        accentGold = Color.parseColor("#D8A878"),
        auspiciousBadgeBg = Color.parseColor("#381E1C"),
        auspiciousBadgeText = Color.parseColor("#E57368"),
        inauspiciousBadgeBg = Color.parseColor("#262629"),
        inauspiciousBadgeText = Color.parseColor("#9A9AA0"),
        textPrimary = Color.parseColor("#F2F2F4"),
        textSecondary = Color.parseColor("#9A9AA0"),
        textMuted = Color.parseColor("#5C5C62"),
        rippleColor = Color.parseColor("#33FFFFFF")
    )

    private val PURE_BLACK = DARK.copy(
        isPureBlack = true,
        background = Color.parseColor("#000000"),
        sheetBackground = Color.parseColor("#0A0A0C"),
        surfaceCard = Color.parseColor("#121214"),
        surfacePill = Color.parseColor("#1D1D21"),
        surfaceSegmentBg = Color.parseColor("#18181B"),
        surfaceSegmentSelected = Color.parseColor("#2B2B30"),
        border = Color.parseColor("#26262B"),
        gridDivider = Color.parseColor("#202025")
    )

    private val LIGHT = LichVietPalette(
        isDark = false,
        isPureBlack = false,
        background = Color.parseColor("#F7F5F2"),
        sheetBackground = Color.parseColor("#F7F5F2"),
        surfaceCard = Color.parseColor("#FFFFFF"),
        surfacePill = Color.parseColor("#EFEAE3"),
        surfaceSegmentBg = Color.parseColor("#EAE4DC"),
        surfaceSegmentSelected = Color.parseColor("#FFFFFF"),
        border = Color.parseColor("#E3DCD2"),
        gridDivider = Color.parseColor("#E8E2D9"),
        accentTerracotta = Color.parseColor("#B83B30"),
        selectedCellFill = Color.parseColor("#C84B3E"),
        selectedCellText = Color.WHITE,
        accentGold = Color.parseColor("#9A6B2F"),
        auspiciousBadgeBg = Color.parseColor("#FBEAE7"),
        auspiciousBadgeText = Color.parseColor("#B83B30"),
        inauspiciousBadgeBg = Color.parseColor("#ECE8E2"),
        inauspiciousBadgeText = Color.parseColor("#6B6660"),
        textPrimary = Color.parseColor("#1C1B1A"),
        textSecondary = Color.parseColor("#6B6660"),
        textMuted = Color.parseColor("#ACA69E"),
        rippleColor = Color.parseColor("#1F000000")
    )

    @JvmStatic
    fun resolve(context: Context): LichVietPalette {
        val theme = ThemeUtils.getTheme(context)
        val pureBlack = context.isPureBlackModeEnabled
        return when (theme) {
            Theme.LIGHT -> LIGHT
            Theme.BLACK -> PURE_BLACK
            Theme.DARK -> if (pureBlack) PURE_BLACK else DARK
            Theme.SYSTEM -> {
                if (isSystemInDarkTheme(context)) {
                    if (pureBlack) PURE_BLACK else DARK
                } else {
                    LIGHT
                }
            }
            else -> DARK
        }
    }

    fun dp(context: Context, value: Float): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value,
            context.resources.displayMetrics
        ).toInt()
    }

    fun cardDrawable(
        context: Context,
        fillColor: Int,
        strokeColor: Int,
        radiusDp: Float = 18f,
        strokeWidthDp: Float = 1f
    ): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(context, radiusDp).toFloat()
            setColor(fillColor)
            if (strokeColor != Color.TRANSPARENT) {
                setStroke(dp(context, strokeWidthDp).coerceAtLeast(1), strokeColor)
            }
        }
    }

    fun rippleCardDrawable(
        context: Context,
        fillColor: Int,
        strokeColor: Int,
        rippleColor: Int,
        radiusDp: Float = 18f,
        strokeWidthDp: Float = 1f
    ): Drawable {
        val content = cardDrawable(context, fillColor, strokeColor, radiusDp, strokeWidthDp)
        val mask = cardDrawable(context, Color.WHITE, Color.TRANSPARENT, radiusDp, 0f)
        return RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask)
    }

    fun pillDrawable(
        context: Context,
        fillColor: Int,
        strokeColor: Int = Color.TRANSPARENT,
        rippleColor: Int = Color.TRANSPARENT
    ): Drawable {
        val content = cardDrawable(context, fillColor, strokeColor, radiusDp = 999f, strokeWidthDp = 1f)
        if (rippleColor == Color.TRANSPARENT) return content
        val mask = cardDrawable(context, Color.WHITE, Color.TRANSPARENT, radiusDp = 999f, strokeWidthDp = 0f)
        return RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask)
    }

    fun topRoundedSheetDrawable(context: Context, fillColor: Int, radiusDp: Float = 24f): GradientDrawable {
        val r = dp(context, radiusDp).toFloat()
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
            setColor(fillColor)
        }
    }

    fun circleDrawable(color: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
        }
    }
}
