package com.doquan.bamgio.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.selectAll
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.doquan.bamgio.model.WorkoutPhase
import com.doquan.bamgio.model.WorkoutPhaseKind
import com.doquan.bamgio.ui.theme.Bam
import com.doquan.bamgio.ui.theme.BamLayout
import com.doquan.bamgio.ui.theme.BamMotion
import com.doquan.bamgio.ui.theme.BamNumbers
import com.doquan.bamgio.ui.theme.BamPhaseColors
import com.doquan.bamgio.ui.theme.BamRadius
import com.doquan.bamgio.ui.theme.BamSpace
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

// Component dùng chung, tương ứng BamComponents.swift. Component nhận giá trị + callback;
// không đọc WorkoutStore, không tự lưu dữ liệu. Hình ảnh theo Google Health (docs/android-ui-foundation.md).

/** Cỡ chữ hệ thống đủ lớn để xếp dọc hàng/đổi vòng thành thẻ (tương đương chữ trợ năng iOS). */
@Composable
fun isLargeFontScale(): Boolean = LocalDensity.current.fontScale >= 1.5f

// MARK: - Bố cục

/** Khung nội dung: rộng tối đa 448dp, căn giữa, lề 20dp (16dp khi màn hẹp hơn 375dp). */
@Composable
fun BamScreenContent(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        val gutter = if (maxWidth < BamLayout.compactBreakpoint) BamLayout.compactGutter else BamLayout.gutter
        Column(
            Modifier
                .widthIn(max = BamLayout.maxContentWidth + gutter * 2)
                .fillMaxWidth()
                .padding(horizontal = gutter),
            content = content,
        )
    }
}

// MARK: - Nhóm danh sách phân đoạn

class BamGroupScope {
    internal val rows = mutableListOf<@Composable () -> Unit>()
    fun row(content: @Composable () -> Unit) { rows += content }
}

/**
 * Nhóm có tiêu đề + danh sách phân đoạn kiểu Google Health: mỗi hàng là một khối
 * `surfaceContainer`, cách nhau 2dp; hàng đầu/cuối bo 24 phía ngoài, phía trong bo 4.
 */
@Composable
fun BamGroup(title: String, note: String? = null, content: BamGroupScope.() -> Unit) {
    val rows = BamGroupScope().apply(content).rows
    Column(Modifier.padding(top = BamSpace.s6)) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .padding(start = BamSpace.s1, bottom = if (note == null) BamSpace.s3 else BamSpace.s1)
                .semantics { heading() },
        )
        if (note != null) {
            Text(
                note,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = BamSpace.s1, end = BamSpace.s1, bottom = BamSpace.s3),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(BamSpace.segmentGap)) {
            rows.forEachIndexed { index, row ->
                Surface(
                    shape = segmentShape(index, rows.size),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(Modifier.padding(horizontal = BamSpace.s4)) { row() }
                }
            }
        }
    }
}

private fun segmentShape(index: Int, count: Int): RoundedCornerShape {
    val top = if (index == 0) BamRadius.segmentOuter else BamRadius.segmentInner
    val bottom = if (index == count - 1) BamRadius.segmentOuter else BamRadius.segmentInner
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

/**
 * Hàng nhãn + gợi ý bên trái, điều khiển bên phải; xếp dọc khi chữ rất lớn hoặc hàng hẹp
 * hơn 260dp (iOS dùng 300pt; máy Android phổ biến rộng ~360dp nên hàng chỉ còn ~290dp).
 */
@Composable
fun BamFieldRow(title: String, hint: String, control: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = BamSpace.s4)) {
        val stacked = isLargeFontScale() || maxWidth < 260.dp
        val label = @Composable {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontSize = MaterialTheme.typography.bodyLarge.fontSize),
                    color = MaterialTheme.colorScheme.onSurface)
                Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (stacked) {
            Column(verticalArrangement = Arrangement.spacedBy(BamSpace.s3), horizontalAlignment = Alignment.End) {
                Box(Modifier.fillMaxWidth()) { label() }
                control()
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(BamSpace.s2)) {
                Box(Modifier.weight(1f)) { label() }
                control()
            }
        }
    }
}

@Composable
fun BamSwitchRow(title: String, hint: String, checked: Boolean, contentDescription: String, onCheckedChange: (Boolean) -> Unit) {
    BamFieldRow(title, hint) {
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier
                .heightIn(min = BamLayout.minTarget)
                .semantics { this.contentDescription = contentDescription },
        )
    }
}

// MARK: - Thẻ số liệu

/**
 * Thẻ số liệu kiểu "Số bước"/"Giấc ngủ" của Google Health: nền màu nhạt bo 28, cột biểu
 * tượng lõm bên trái, tiêu đề và số liệu cùng màu chữ của thẻ.
 */
@Composable
fun BamMetricTile(
    title: String,
    value: String,
    icon: ImageVector,
    colors: BamPhaseColors,
    modifier: Modifier = Modifier,
    valueStyle: TextStyle = BamNumbers.metric,
) {
    Surface(color = colors.container, shape = RoundedCornerShape(BamRadius.card), modifier = modifier) {
        Row(
            Modifier
                .height(IntrinsicSize.Min)
                .padding(BamSpace.s2)
                .semantics(mergeDescendants = true) {},
        ) {
            Box(
                Modifier
                    .width(36.dp)
                    .fillMaxHeight()
                    .heightIn(min = 72.dp),
            ) {
                Surface(color = colors.inset, shape = RoundedCornerShape(BamRadius.inset), modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, tint = colors.onContainer, modifier = Modifier.size(22.dp))
                    }
                }
            }
            Column(
                Modifier.padding(start = BamSpace.s3, end = BamSpace.s2, top = BamSpace.s2, bottom = BamSpace.s2),
                verticalArrangement = Arrangement.spacedBy(BamSpace.s1),
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontSize = MaterialTheme.typography.bodyLarge.fontSize),
                    color = colors.onContainer)
                // Số liệu co chữ cho vừa thẻ thay vì bị cắt (như minimumScaleFactor của iOS).
                Text(value, style = valueStyle, color = colors.onContainer, maxLines = 1, softWrap = false,
                    autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = valueStyle.fontSize))
            }
        }
    }
}

// MARK: - Nút

/** Nút chính rộng hết chỗ, cao 56dp (primary đặc). */
@Composable
fun BamPrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = BamLayout.buttonHeight),
        contentPadding = ButtonDefaults.ContentPadding,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(BamSpace.s2))
        }
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}

/** Nút phụ tông "secondaryContainer", như nút "Ghi lại"/"Bắt đầu" của Google Health. */
@Composable
fun BamTonalButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = BamLayout.buttonHeight),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(BamSpace.s2))
        }
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}

/** Nút tròn chỉ có biểu tượng, tông secondaryContainer; giữ để lặp khi có [repeatOnHold]. */
@Composable
fun BamIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = BamLayout.minTarget,
    enabled: Boolean = true,
    repeatOnHold: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    var repeated by remember { mutableStateOf(false) }
    val currentOnClick by rememberUpdatedState(onClick)
    if (repeatOnHold) {
        LaunchedEffect(pressed, enabled) {
            if (!pressed || !enabled) return@LaunchedEffect
            repeated = false
            delay(450)
            while (true) {
                repeated = true
                currentOnClick()
                delay(90)
            }
        }
    }
    FilledTonalIconButton(
        onClick = { if (!repeated) onClick(); repeated = false },
        enabled = enabled,
        interactionSource = interaction,
        modifier = modifier.size(size).semantics { this.contentDescription = contentDescription },
        colors = IconButtonDefaults.filledTonalIconButtonColors(),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(if (size >= BamLayout.controlTarget) 26.dp else 22.dp))
    }
}

// MARK: - Nhập số

/**
 * Ô số sửa trực tiếp + nút −/+ 48dp giữ để lặp (`createNumberStepper` của PWA).
 * Số hợp lệ đang gõ được ghi ngay (bấm Start không cần rời ô trước); rời ô thì chốt và kẹp.
 */
@Composable
fun BamNumberStepper(title: String, value: Int, range: IntRange, step: Int, onValueChange: (Int) -> Unit) {
    val draft = rememberTextFieldState(value.toString())
    var focused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val currentValue by rememberUpdatedState(value)
    val currentOnChange by rememberUpdatedState(onValueChange)
    fun clamp(n: Int) = n.coerceIn(range.first, range.last)
    // Giá trị đổi từ nơi khác (nút −/+, khôi phục) khi không gõ: cập nhật ô.
    LaunchedEffect(value) {
        if (!focused && draft.text.toString() != value.toString()) draft.setTextAndPlaceCursorAtEnd(value.toString())
    }
    // Ghi ngay số hợp lệ đang gõ: bấm Start không làm ô mất focus trước khi đọc cấu hình.
    LaunchedEffect(draft) {
        snapshotFlow { draft.text.toString() }.collect { text ->
            val n = text.toIntOrNull()
            if (focused && n != null && n in range && n != currentValue) currentOnChange(n)
        }
    }
    fun commit() {
        val n = clamp(draft.text.toString().toIntOrNull() ?: range.first)
        if (n != currentValue) onValueChange(n)
        draft.setTextAndPlaceCursorAtEnd(n.toString())
    }
    fun change(delta: Int) {
        if (focused) focusManager.clearFocus()
        val n = clamp(currentValue + delta)
        onValueChange(n)
        draft.setTextAndPlaceCursorAtEnd(n.toString())
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        BamIconButton(Icons.Rounded.Remove, "Decrease $title", { change(-step) },
            enabled = value > range.first, repeatOnHold = true)
        BasicTextField(
            state = draft,
            inputTransformation = DigitsOnly.maxLengthReject(4),
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = BamNumbers.value.copy(color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            onKeyboardAction = { focusManager.clearFocus() },
            modifier = Modifier
                .width(68.dp)
                .height(BamLayout.minTarget)
                .onFocusChanged { state ->
                    if (focused && !state.isFocused) commit()
                    if (state.isFocused && !focused) draft.edit { selectAll() }
                    focused = state.isFocused
                }
                .semantics {
                    contentDescription = title
                    stateDescription = "$value"
                },
            decorator = { inner ->
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHighest) {
                    Box(Modifier.fillMaxSize().padding(horizontal = BamSpace.s2), contentAlignment = Alignment.Center) { inner() }
                }
            },
        )
        BamIconButton(Icons.Rounded.Add, "Increase $title", { change(step) },
            enabled = value < range.last, repeatOnHold = true)
    }
}

/** Chỉ nhận chữ số (bàn phím số vẫn có thể dán chữ). */
private val DigitsOnly = InputTransformation {
    if (!asCharSequence().all(Char::isDigit)) revertAllChanges()
}

// MARK: - Nhãn trạng thái

/** Badge pha: chữ màu pha trên nền container của pha. */
@Composable
fun BamPhaseBadge(kind: WorkoutPhaseKind, modifier: Modifier = Modifier) {
    val c = Bam.phases[kind]
    Surface(color = c.container, contentColor = c.onContainer, shape = CircleShape, modifier = modifier) {
        Text(
            kind.title,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
        )
    }
}

enum class BamTone { Positive, Info, Warning }

/** Nhãn trạng thái nhỏ, luôn có biểu tượng + chữ đi kèm màu. */
@Composable
fun BamStatusPill(text: String, icon: ImageVector, tone: BamTone = BamTone.Positive) {
    val c = when (tone) {
        BamTone.Positive -> Bam.phases.work
        BamTone.Info -> Bam.phases.restSet
        BamTone.Warning -> Bam.phases.prep
    }
    Surface(color = c.container, contentColor = c.onContainer, shape = CircleShape) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = BamSpace.s2),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Thông báo lỗi/quyền: tông cảnh báo (cam) của design; có thể kèm một nút hành động. */
@Composable
fun BamNotice(
    message: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val c = Bam.phases.prep
    Surface(color = c.container, contentColor = c.onContainer, shape = RoundedCornerShape(BamRadius.control), modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(BamSpace.s3)) {
            Row(horizontalArrangement = Arrangement.spacedBy(BamSpace.s2)) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
                Text(message, style = MaterialTheme.typography.bodyMedium)
            }
            if (actionLabel != null && onAction != null) {
                TextButton(
                    onClick = onAction,
                    colors = ButtonDefaults.textButtonColors(contentColor = c.onContainer),
                    modifier = Modifier.align(Alignment.End).heightIn(min = BamLayout.minTarget),
                ) { Text(actionLabel, style = MaterialTheme.typography.labelLarge) }
            }
        }
    }
}

// MARK: - Timeline và vòng tiến độ

/** Timeline buổi tập: mỗi pha một khúc theo độ dài, lớp che phần chưa tập khi có [progress]. */
@Composable
fun BamPhaseTimeline(phases: List<WorkoutPhase>, modifier: Modifier = Modifier, progress: Double? = null) {
    val palette = Bam.phases
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Canvas(
        modifier
            .fillMaxWidth()
            .height(BamLayout.timelineHeight)
            .clearAndSetSemantics {},
    ) {
        val h = size.height
        val radius = CornerRadius(h / 2, h / 2)
        drawRoundRect(track, cornerRadius = radius)
        val total = phases.lastOrNull()?.end?.takeIf { it > 0 } ?: return@Canvas
        if (phases.size > MAX_TIMELINE_SEGMENTS) {
            drawRoundRect(palette.work.accent.copy(alpha = 0.85f), cornerRadius = radius)
        } else {
            val gap = if (phases.size * 2.dp.toPx() < size.width / 3) 2.dp.toPx() else 1.dp.toPx()
            val usable = size.width - gap * (phases.size - 1)
            var x = 0f
            phases.forEach { p ->
                val w = (usable * (p.duration / total)).toFloat()
                drawRoundRect(
                    palette[p.kind].accent,
                    topLeft = Offset(x, 0f),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(minOf(h / 2, w / 2), minOf(h / 2, w / 2)),
                )
                x += w + gap
            }
        }
        if (progress != null) {
            val p = progress.coerceIn(0.0, 1.0).toFloat()
            val left = size.width * p
            if (left < size.width) {
                drawRoundRect(
                    track.copy(alpha = 0.88f),
                    topLeft = Offset(left, 0f),
                    size = Size(size.width - left, h),
                    cornerRadius = radius,
                )
            }
        }
    }
}

private const val MAX_TIMELINE_SEGMENTS = 160

/** Chú giải: chấm màu kèm nhãn chữ, xuống dòng khi thiếu chỗ. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BamPhaseLegend() {
    val palette = Bam.phases
    val label = "Legend: " + WorkoutPhaseKind.entries.joinToString(", ") { it.shortTitle }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(BamSpace.s4),
        verticalArrangement = Arrangement.spacedBy(BamSpace.s2),
        modifier = Modifier.clearAndSetSemantics { contentDescription = label },
    ) {
        WorkoutPhaseKind.entries.forEach { kind ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Canvas(Modifier.size(8.dp)) { drawCircle(palette[kind].accent) }
                Text(kind.shortTitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/**
 * Vòng tiến độ pha dày 20dp, rãnh màu container của pha, đầu bo tròn. Chữ rất lớn thì đổi
 * thành thẻ viền màu pha để chữ không đè lên vòng.
 */
@Composable
fun BamProgressRing(fraction: Double, colors: BamPhaseColors, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    if (isLargeFontScale()) {
        Box(
            modifier
                .fillMaxWidth()
                .border(4.dp, colors.accent, RoundedCornerShape(BamRadius.card))
                .padding(vertical = BamSpace.s6, horizontal = BamSpace.s4),
            contentAlignment = Alignment.Center,
        ) { content() }
        return
    }
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth, BamLayout.ringMaxSize)
        Box(Modifier.size(side).aspectRatio(1f), contentAlignment = Alignment.Center) {
            Canvas(Modifier.matchParentSize()) {
                val stroke = BamLayout.ringLineWidth.toPx()
                val inset = stroke / 2
                val arcSize = Size(size.width - stroke, size.height - stroke)
                drawArc(colors.container, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
                val sweep = (fraction.coerceIn(0.0, 1.0) * 360).toFloat()
                if (sweep > 0f) {
                    drawArc(colors.accent, -90f, sweep, false, Offset(inset, inset), arcSize,
                        style = Stroke(stroke, cap = StrokeCap.Round))
                }
            }
            Box(Modifier.padding(BamLayout.ringLineWidth + BamSpace.s3), contentAlignment = Alignment.Center) { content() }
        }
    }
}

// MARK: - Điều khiển buổi tập

/**
 * Nút điều khiển buổi tập kèm nhãn. Nút chính 88dp đổi hình kiểu Material 3 Expressive:
 * tròn khi đang chạy (nút Tạm dừng), vuông bo 28 khi tạm dừng (nút Tiếp tục).
 */
@Composable
fun BamSessionControl(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    primary: Boolean = false,
    squircle: Boolean = false,
    enabled: Boolean = true,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(BamSpace.s2)) {
        if (primary) {
            val corner by animateDpAsState(if (squircle) BamRadius.card else BamLayout.primaryControl / 2,
                tween(BamMotion.STATE_MS * 2), label = "primaryShape")
            Button(
                onClick = onClick,
                enabled = enabled,
                shape = RoundedCornerShape(corner),
                contentPadding = ButtonDefaults.ContentPadding,
                modifier = Modifier.size(BamLayout.primaryControl).semantics { contentDescription = title },
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(36.dp))
            }
        } else {
            BamIconButton(icon, title, onClick, size = BamLayout.controlTarget, enabled = enabled)
        }
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.clearAndSetSemantics {})
    }
}

// MARK: - Âm thanh

/** Nút tắt/bật tiếng tích. */
@Composable
fun TickMuteButton(volume: Float, onToggle: () -> Unit) {
    BamIconButton(
        icon = if (volume > 0f) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
        contentDescription = if (volume > 0f) "Mute countdown ticks" else "Unmute countdown ticks",
        onClick = onToggle,
    )
}

/**
 * Thanh âm lượng tiếng tích 3 giây cuối mỗi pha. Nhãn ở trên, thanh trượt rộng hết hàng
 * bên dưới (màn Android hẹp hơn iPhone); giá trị làm tròn 5% như `step: 0.05` của iOS.
 */
@Composable
fun TickVolumeRow(volume: Float, onVolumeChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = BamSpace.s4), verticalArrangement = Arrangement.spacedBy(BamSpace.s1)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Tick volume", style = MaterialTheme.typography.titleSmall.copy(fontSize = MaterialTheme.typography.bodyLarge.fontSize),
                color = MaterialTheme.colorScheme.onSurface)
            Text("Ticks in the last 3 seconds of each phase", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(BamSpace.s2)) {
            Icon(Icons.AutoMirrored.Rounded.VolumeOff, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            val sliderState = rememberSliderState(volume, trackRange = 0f..1f)
            // Đồng bộ khi giá trị đổi từ nơi khác (nút tắt tiếng) mà người dùng không kéo.
            LaunchedEffect(volume) { if (kotlin.math.abs(sliderState.value - volume) > 0.001f) sliderState.value = volume }
            Slider(
                state = sliderState,
                onValueChange = {
                    sliderState.value = it
                    onVolumeChange((it * 20).roundToInt() / 20f)
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = BamLayout.minTarget)
                    .semantics {
                        contentDescription = "Countdown tick volume"
                        stateDescription = "${(volume * 100).roundToInt()} percent"
                    },
            )
            Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    }
}

/** Màu chữ phụ dùng chung. */
val secondaryText: Color
    @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
