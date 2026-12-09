package ws.xsoh.etar.lunar.ui

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.widget.NestedScrollView
import com.google.android.material.bottomsheet.BottomSheetDialog
import ws.xsoh.etar.lunar.LunarDayDetails
import ws.xsoh.etar.lunar.VietnameseLunarDetails

/**
 * Full Vietnamese Day Detail bottom sheet ("Chi tiết ngày") displaying:
 * - Solar date + Ngày Hoàng Đạo / Hắc Đạo badge
 * - Âm lịch card with 2x2 Năm / Tháng / Ngày / Giờ Chính Tý Can Chi
 * - Giờ hoàng đạo 2x3 pills
 * - Thông tin trong ngày (Mệnh ngày 60 Nạp âm + Tiết khí + Holiday)
 * - Native Android Share Sheet action ("Chia sẻ")
 */
object DayDetailBottomSheet {

    fun show(context: Context, julianDay: Int) {
        val palette = LichVietThemePalette.resolve(context)
        val details = VietnameseLunarDetails.fromJulianDay(julianDay)
        val dp = { v: Float -> LichVietThemePalette.dp(context, v) }
        val dialog = BottomSheetDialog(context)

        val sheetRoot = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        sheetRoot.addView(LichVietUiHelpers.createDragHandle(context, palette))

        // Top Bar: Đóng | Chi tiết ngày | Chia sẻ
        val header = FrameLayout(context).apply {
            setPadding(dp(16f), 0, dp(16f), dp(12f))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val closeBtn = LichVietUiHelpers.createPillButton(context, "Đóng", palette) {
            dialog.dismiss()
        }.apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.START or Gravity.CENTER_VERTICAL
            )
        }
        header.addView(closeBtn)

        val titleView = TextView(context).apply {
            text = "Chi tiết ngày"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(palette.textPrimary)
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        }
        header.addView(titleView)

        val shareBtn = LichVietUiHelpers.createPillButton(context, "Chia sẻ", palette) {
            shareDayDetails(context, julianDay, details)
        }.apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.END or Gravity.CENTER_VERTICAL
            )
        }
        header.addView(shareBtn)
        sheetRoot.addView(header)

        // Scrollable body
        val scroll = NestedScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            )
        }

        val body = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16f), dp(4f), dp(16f), dp(28f))
        }

        // Eyebrow LỊCH VIỆT
        body.addView(TextView(context).apply {
            text = "LỊCH VIỆT"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.12f
            setTextColor(palette.accentGold)
        })

        // Full solar date
        body.addView(TextView(context).apply {
            text = LichVietUiHelpers.formatFullVietnameseSolarDate(julianDay)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 21f)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(palette.textPrimary)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(4f)
                bottomMargin = dp(10f)
            }
        })

        // Badges row: Ngày Hoàng Đạo / Hắc Đạo + optional Holiday badge
        val badgesRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(16f)
            }
        }

        badgesRow.addView(TextView(context).apply {
            text = details.dayQualityLabel
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(
                if (details.isAuspiciousDay) palette.auspiciousBadgeText else palette.inauspiciousBadgeText
            )
            setPadding(dp(14f), dp(6f), dp(14f), dp(6f))
            background = LichVietThemePalette.pillDrawable(
                context,
                if (details.isAuspiciousDay) palette.auspiciousBadgeBg else palette.inauspiciousBadgeBg
            )
        })

        val holiday = details.lunarDate.holiday?.getDisplayName(true)
        if (!holiday.isNullOrBlank()) {
            badgesRow.addView(TextView(context).apply {
                text = holiday
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setTypeface(Typeface.DEFAULT, Typeface.BOLD)
                setTextColor(palette.accentGold)
                setPadding(dp(12f), dp(6f), dp(12f), dp(6f))
                background = LichVietThemePalette.pillDrawable(context, palette.surfacePill, palette.border)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginStart = dp(8f)
                }
            })
        }
        body.addView(badgesRow)

        // Card 1: ÂM LỊCH + 2x2 Can Chi
        body.addView(buildLunarCard(context, palette, details, dp))

        // Card 2: Giờ hoàng đạo
        body.addView(buildAuspiciousHoursCard(context, palette, details, dp))

        // Card 3: Thông tin trong ngày
        body.addView(buildDayInfoCard(context, palette, details, dp))

        scroll.addView(body)
        sheetRoot.addView(scroll)

        LichVietUiHelpers.configureBottomSheetDialog(dialog, sheetRoot, palette, fullHeight = true)
        dialog.show()
    }

    private fun buildLunarCard(
        context: Context,
        palette: LichVietPalette,
        details: LunarDayDetails,
        dp: (Float) -> Int
    ): View {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = LichVietThemePalette.cardDrawable(context, palette.surfaceCard, palette.border, 18f)
            setPadding(dp(18f), dp(16f), dp(18f), dp(18f))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(14f)
            }
        }

        val topRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        topRow.addView(TextView(context).apply {
            text = details.lunarDate.lunarDay.toString()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 44f)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(palette.accentGold)
            includeFontPadding = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = dp(18f)
            }
        })

        val metaCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        metaCol.addView(TextView(context).apply {
            text = "ÂM LỊCH"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.08f
            setTextColor(palette.accentGold)
        })
        metaCol.addView(TextView(context).apply {
            text = details.formattedMonthWithSize
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(palette.textPrimary)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(3f)
            }
        })
        metaCol.addView(TextView(context).apply {
            text = "Năm ${details.lunarDate.yearCanChi}"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(palette.textSecondary)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(2f)
            }
        })
        topRow.addView(metaCol)
        card.addView(topRow)

        card.addView(LichVietUiHelpers.dividerView(context, palette, marginVerticalDp = 14f))

        fun pairRow(l1: String, v1: String, l2: String, v2: String, addBottom: Boolean): View {
            val r = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (addBottom) bottomMargin = dp(14f)
                }
            }
            fun cell(label: String, value: String): View {
                val col = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                col.addView(TextView(context).apply {
                    text = label
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    setTextColor(palette.textSecondary)
                })
                col.addView(TextView(context).apply {
                    text = value
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                    setTypeface(Typeface.DEFAULT, Typeface.BOLD)
                    setTextColor(palette.textPrimary)
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        topMargin = dp(3f)
                    }
                })
                return col
            }
            r.addView(cell(l1, v1))
            r.addView(cell(l2, v2))
            return r
        }

        card.addView(pairRow("Năm", details.lunarDate.yearCanChi, "Tháng", details.lunarDate.monthCanChi, true))
        card.addView(pairRow("Ngày", details.lunarDate.dayCanChi, "Giờ Chính Tý", details.gioChinhTyCanChi, false))
        return card
    }

    private fun buildAuspiciousHoursCard(
        context: Context,
        palette: LichVietPalette,
        details: LunarDayDetails,
        dp: (Float) -> Int
    ): View {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = LichVietThemePalette.cardDrawable(context, palette.surfaceCard, palette.border, 18f)
            setPadding(dp(18f), dp(16f), dp(18f), dp(18f))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(14f)
            }
        }

        card.addView(TextView(context).apply {
            text = "Giờ hoàng đạo"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17.5f)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(palette.textPrimary)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(12f)
            }
        })

        val hours = details.auspiciousHours
        for (r in 0 until 2) {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (r == 0) bottomMargin = dp(8f)
                }
            }
            for (c in 0 until 3) {
                val idx = r * 3 + c
                val label = if (idx < hours.size) hours[idx].detailedLabel else ""
                row.addView(TextView(context).apply {
                    text = label
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    setTypeface(Typeface.DEFAULT, Typeface.BOLD)
                    setTextColor(palette.textPrimary)
                    gravity = Gravity.CENTER
                    maxLines = 1
                    setPadding(dp(6f), dp(11f), dp(6f), dp(11f))
                    background = LichVietThemePalette.cardDrawable(
                        context, palette.surfacePill, Color.TRANSPARENT, radiusDp = 12f, strokeWidthDp = 0f
                    )
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (c < 2) marginEnd = dp(8f)
                    }
                })
            }
            card.addView(row)
        }

        return card
    }

    private fun buildDayInfoCard(
        context: Context,
        palette: LichVietPalette,
        details: LunarDayDetails,
        dp: (Float) -> Int
    ): View {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = LichVietThemePalette.cardDrawable(context, palette.surfaceCard, palette.border, 18f)
            setPadding(dp(18f), dp(16f), dp(18f), dp(18f))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        card.addView(TextView(context).apply {
            text = "Thông tin trong ngày"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17.5f)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(palette.textPrimary)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(12f)
            }
        })

        fun addInfoRow(label: String, value: String, valueColor: Int = palette.textPrimary) {
            card.addView(TextView(context).apply {
                text = label
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setTextColor(palette.textSecondary)
            })
            card.addView(TextView(context).apply {
                text = value
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                setTypeface(Typeface.DEFAULT, Typeface.NORMAL)
                setTextColor(valueColor)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = dp(4f)
                }
            })
        }

        addInfoRow("Mệnh ngày:", details.dayElement)
        card.addView(LichVietUiHelpers.dividerView(context, palette, marginVerticalDp = 12f))
        addInfoRow("Tiết khí:", details.solarTerm)

        val holiday = details.lunarDate.holiday?.getDisplayName(true)
        if (!holiday.isNullOrBlank()) {
            card.addView(LichVietUiHelpers.dividerView(context, palette, marginVerticalDp = 12f))
            addInfoRow("Ngày lễ Âm lịch:", holiday, palette.accentTerracotta)
        }

        return card
    }

    private fun shareDayDetails(context: Context, julianDay: Int, details: LunarDayDetails) {
        val hoursText = details.auspiciousHours.joinToString(", ") { it.detailedLabel }
        val text = buildString {
            appendLine("LỊCH VIỆT — ${LichVietUiHelpers.formatFullVietnameseSolarDate(julianDay)}")
            appendLine("Âm lịch: Ngày ${details.lunarDate.lunarDay} ${details.formattedMonthWithSize}, năm ${details.lunarDate.yearCanChi}")
            appendLine("Can Chi: Năm ${details.lunarDate.yearCanChi} · Tháng ${details.lunarDate.monthCanChi} · Ngày ${details.lunarDate.dayCanChi} · Giờ Chính Tý ${details.gioChinhTyCanChi}")
            appendLine("Chất lượng ngày: ${details.dayQualityLabel}")
            appendLine("Giờ hoàng đạo: $hoursText")
            appendLine("Mệnh ngày: ${details.dayElement}")
            append("Tiết khí: ${details.solarTerm}")
            details.lunarDate.holiday?.getDisplayName(true)?.let {
                appendLine()
                append("Ngày lễ: $it")
            }
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Chi tiết ngày ${LichVietUiHelpers.formatSolarSlash(julianDay)}")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Chia sẻ chi tiết ngày"))
    }
}
