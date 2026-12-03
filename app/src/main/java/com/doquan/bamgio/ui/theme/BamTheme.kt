package com.doquan.bamgio.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.doquan.bamgio.model.WorkoutPhaseKind

// Token thiết kế BamGio bản Android. Nguồn hình ảnh: app Google Health (com.fitbit.FitbitMobile
// 5.13.1) đọc qua ADB ngày 03/12/2026, ở cả chế độ sáng và tối: bảng màu Google Material 3
// (GM3), nền phẳng, thẻ màu nhạt bo lớn có cột biểu tượng lõm, danh sách phân đoạn bo 24/4,
// nút viên thuốc tông "secondaryContainer", chữ Google Sans Flex. Xem docs/android-ui-foundation.md.
// Đây là nguồn màu/khoảng cách/bo góc duy nhất: composable không tự viết hex hoặc dp rời.

/** Bảng màu GM3 sáng (đo từ ảnh chụp Google Health: nền F0F4F9, primary 0B57D0, tonal C2E7FF). */
val BamLightColors: ColorScheme = lightColorScheme(
    primary = Color(0xFF0B57D0),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD3E3FD),
    onPrimaryContainer = Color(0xFF041E49),
    secondary = Color(0xFF00639B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFC2E7FF),
    onSecondaryContainer = Color(0xFF004A77),
    tertiary = Color(0xFF146C2E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFC4EED0),
    onTertiaryContainer = Color(0xFF072711),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF1F1F1F),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1F1F1F),
    surfaceVariant = Color(0xFFE1E3E1),
    onSurfaceVariant = Color(0xFF444746),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8FAFD),
    surfaceContainer = Color(0xFFF0F4F9),
    surfaceContainerHigh = Color(0xFFE9EEF6),
    surfaceContainerHighest = Color(0xFFDDE3EA),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFD3DBE5),
    outline = Color(0xFF747775),
    outlineVariant = Color(0xFFC4C7C5),
    inverseSurface = Color(0xFF303030),
    inverseOnSurface = Color(0xFFF2F2F2),
    inversePrimary = Color(0xFFA8C7FA),
    scrim = Color(0xFF000000),
)

/** Bảng màu GM3 tối (đo: nền 131314, thẻ 1E1F20 / 333537, primary A8C7FA, tonal 004A77). */
val BamDarkColors: ColorScheme = darkColorScheme(
    primary = Color(0xFFA8C7FA),
    onPrimary = Color(0xFF062E6F),
    primaryContainer = Color(0xFF0842A0),
    onPrimaryContainer = Color(0xFFD3E3FD),
    secondary = Color(0xFF7FCFFF),
    onSecondary = Color(0xFF003355),
    secondaryContainer = Color(0xFF004A77),
    onSecondaryContainer = Color(0xFFC2E7FF),
    tertiary = Color(0xFF6DD58C),
    onTertiary = Color(0xFF0A3818),
    tertiaryContainer = Color(0xFF0F5223),
    onTertiaryContainer = Color(0xFFC4EED0),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
    background = Color(0xFF131314),
    onBackground = Color(0xFFE3E3E3),
    surface = Color(0xFF131314),
    onSurface = Color(0xFFE3E3E3),
    surfaceVariant = Color(0xFF444746),
    onSurfaceVariant = Color(0xFFC4C7C5),
    surfaceContainerLowest = Color(0xFF0E0E0E),
    surfaceContainerLow = Color(0xFF1B1B1B),
    surfaceContainer = Color(0xFF1E1F20),
    surfaceContainerHigh = Color(0xFF282A2C),
    surfaceContainerHighest = Color(0xFF333537),
    surfaceBright = Color(0xFF37393B),
    surfaceDim = Color(0xFF131314),
    outline = Color(0xFF8E918F),
    outlineVariant = Color(0xFF444746),
    inverseSurface = Color(0xFFE3E3E3),
    inverseOnSurface = Color(0xFF303030),
    inversePrimary = Color(0xFF0B57D0),
    scrim = Color(0xFF000000),
)

/**
 * Màu một pha, theo các thẻ màu của Google Health (Cardio xanh dương, Số bước xanh ngọc,
 * Giấc ngủ tím; Chuẩn bị dùng cam cùng công thức).
 * - [container]: nền thẻ/badge, rãnh vòng tiến độ.
 * - [onContainer]: chữ/biểu tượng trên [container].
 * - [inset]: cột biểu tượng lõm trong thẻ (đậm hơn ở tối, nhạt hơn ở sáng).
 * - [accent]: vòng tiến độ, khúc timeline, chấm chú giải, số đếm ngược trên nền surface.
 */
@Immutable
data class BamPhaseColors(val container: Color, val onContainer: Color, val inset: Color, val accent: Color)

@Immutable
data class BamPhasePalette(
    val prep: BamPhaseColors,
    val work: BamPhaseColors,
    val restSet: BamPhaseColors,
    val restRep: BamPhaseColors,
) {
    operator fun get(kind: WorkoutPhaseKind) = when (kind) {
        WorkoutPhaseKind.Prep -> prep
        WorkoutPhaseKind.Work -> work
        WorkoutPhaseKind.RestSet -> restSet
        WorkoutPhaseKind.RestRep -> restRep
    }
}

val BamLightPhases = BamPhasePalette(
    prep = BamPhaseColors(Color(0xFFFFDCBE), Color(0xFF6E3900), Color(0xFFFFEEDE), Color(0xFFC05A00)),
    work = BamPhaseColors(Color(0xFFD0E4FF), Color(0xFF04409F), Color(0xFFE7F2FF), Color(0xFF0B57D0)),
    restSet = BamPhaseColors(Color(0xFF90F4EA), Color(0xFF00504B), Color(0xFFBBFDF5), Color(0xFF007A70)),
    restRep = BamPhaseColors(Color(0xFFEDDCFF), Color(0xFF5A2F90), Color(0xFFF6EDFF), Color(0xFF7B4BC2)),
)

val BamDarkPhases = BamPhasePalette(
    prep = BamPhaseColors(Color(0xFF6B3A00), Color(0xFFFFDCBE), Color(0xFF4A2800), Color(0xFFFFB77C)),
    work = BamPhaseColors(Color(0xFF04409F), Color(0xFFD0E4FF), Color(0xFF012C6F), Color(0xFFA8C7FA)),
    restSet = BamPhaseColors(Color(0xFF00504B), Color(0xFF90F4EA), Color(0xFF003733), Color(0xFF4FDBCC)),
    restRep = BamPhaseColors(Color(0xFF5A2F90), Color(0xFFEDDCFF), Color(0xFF421378), Color(0xFFD4BBFF)),
)

/** Khoảng cách (dp). */
object BamSpace {
    val s1 = 4.dp
    val s2 = 8.dp
    val s3 = 12.dp
    val s4 = 16.dp
    val s5 = 20.dp
    val s6 = 24.dp
    val s8 = 32.dp
    /** Khe giữa các hàng của danh sách phân đoạn (Google Health). */
    val segmentGap = 2.dp
}

/** Bo góc theo Google Health: thẻ 28, nhóm danh sách 24 ngoài / 4 trong, ô điều khiển 16. */
object BamRadius {
    val card = 28.dp
    val segmentOuter = 24.dp
    val segmentInner = 4.dp
    val control = 16.dp
    val inset = 20.dp
}

object BamLayout {
    val maxContentWidth = 448.dp
    val gutter = 20.dp
    val compactGutter = 16.dp
    val compactBreakpoint = 375.dp
    /** Vùng chạm tối thiểu BamGio chọn (Material: 48dp). */
    val minTarget = 48.dp
    val controlTarget = 56.dp
    val primaryControl = 88.dp
    val ringMaxSize = 300.dp
    val ringLineWidth = 20.dp
    val timelineHeight = 10.dp
    val buttonHeight = 56.dp
}

object BamMotion {
    const val PRESS_MS = 120
    const val STATE_MS = 180
}

val BamShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private val LocalPhases = staticCompositionLocalOf { BamLightPhases }

object Bam {
    val phases: BamPhasePalette
        @Composable @ReadOnlyComposable get() = LocalPhases.current
}

@Composable
fun BamTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalPhases provides if (darkTheme) BamDarkPhases else BamLightPhases) {
        MaterialTheme(
            colorScheme = if (darkTheme) BamDarkColors else BamLightColors,
            typography = BamTypography,
            shapes = BamShapes,
            content = content,
        )
    }
}
