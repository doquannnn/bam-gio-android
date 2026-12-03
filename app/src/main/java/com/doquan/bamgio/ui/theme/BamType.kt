package com.doquan.bamgio.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.doquan.bamgio.R

// Chữ: Google Sans Flex (OFL, licenses/GoogleSansFlex-OFL.txt) — font của Google Health.
// Đây là font biến thiên; mỗi độ đậm là một instance qua trục `wght`.
// Số liệu dùng thêm trục `ROND` = 100 (bo tròn), thay cho SF Pro Rounded của bản iOS.
// Cỡ chữ dùng sp nên tự co giãn theo cỡ chữ hệ thống.

private fun flex(weight: FontWeight, round: Float = 0f) = Font(
    R.font.google_sans_flex,
    weight = weight,
    variationSettings = FontVariation.Settings(
        FontVariation.weight(weight.weight),
        FontVariation.Setting("ROND", round),
    ),
)

private val weights = listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)

val GoogleSansFlex = FontFamily(weights.map { flex(it) })
val GoogleSansFlexRounded = FontFamily(weights.map { flex(it, round = 100f) })

private fun style(size: Int, line: Int, weight: FontWeight = FontWeight.Normal, tracking: Double = 0.0) = TextStyle(
    fontFamily = GoogleSansFlex,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.em,
)

/** Thang chữ M3 với Google Sans Flex; tiêu đề đậm hơn baseline giống Google Health. */
val BamTypography = Typography(
    displayLarge = style(57, 64),
    displayMedium = style(45, 52),
    displaySmall = style(36, 44),
    headlineLarge = style(32, 40, FontWeight.Medium),
    headlineMedium = style(28, 36, FontWeight.Medium),
    headlineSmall = style(24, 32, FontWeight.Medium),
    titleLarge = style(22, 28, FontWeight.Medium),
    titleMedium = style(18, 24, FontWeight.Medium),
    titleSmall = style(14, 20, FontWeight.Medium, 0.006),
    bodyLarge = style(16, 24),
    bodyMedium = style(14, 20, tracking = 0.01),
    bodySmall = style(12, 16, tracking = 0.02),
    labelLarge = style(14, 20, FontWeight.Medium, 0.006),
    labelMedium = style(12, 16, FontWeight.Medium, 0.03),
    labelSmall = style(11, 16, FontWeight.Medium, 0.03),
)

/** Kiểu chữ số liệu (trục ROND), tương ứng `BamFont.metric/countdown` của iOS. */
object BamNumbers {
    private fun rounded(size: Int, line: Int, weight: FontWeight = FontWeight.Medium, tracking: Double = 0.0) = TextStyle(
        fontFamily = GoogleSansFlexRounded,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = line.sp,
        letterSpacing = tracking.em,
        fontFeatureSettings = "tnum",
    )

    val value = rounded(20, 24)
    val metricCompact = rounded(30, 36)
    val metric = rounded(36, 44)
    val finish = rounded(28, 34)
    val countdown = rounded(96, 100, FontWeight.Medium, -0.02)
    val countdownMinutes = rounded(64, 72, FontWeight.Medium, -0.01)
}
