package com.doquan.bamgio.service

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.IconCompat

/**
 * Hình vẽ tay cho thanh tiến độ của thông báo Live Update, mô phỏng thanh nhạc trên thẻ
 * trình phát của ColorOS (YouTube Music): đầu thanh phát sáng có vệt kéo dài phía sau, và
 * nhãn giờ ở hai đầu. Live Update không cho view tuỳ biến nên vẽ thành bitmap làm icon
 * tracker/đầu/cuối của ProgressStyle.
 */
internal class ProgressArt(private val context: Context) {
    private val density = context.resources.displayMetrics.density
    private val glowCache = HashMap<Int, IconCompat>()

    /**
     * Đầu thanh: vệt sáng mờ dần bên trái + quầng màu pha + lõi trắng.
     * ColorOS thu icon tracker còn ~0,63 lần và đặt lệch lên trên/lùi về trái so với đầu phần
     * đã chạy (đo trên CPH2873, ColorOS 17), nên hình được vẽ dịch xuống/sang phải để bù.
     */
    fun glowTip(color: Int): IconCompat = glowCache.getOrPut(color) {
        val size = (TIP_DP * density).toInt()
        val cx = size / 2f + TIP_SHIFT_X_DP * density
        val cy = size / 2f + TIP_SHIFT_Y_DP * density
        val radius = size / 2f - maxOf(TIP_SHIFT_X_DP, TIP_SHIFT_Y_DP) * density
        val bitmap = createBitmap(size, size)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Vệt sáng: dải ngang từ mép trái (trong suốt) tới tâm (màu pha).
        val tailHalf = 2.5f * density
        paint.shader = LinearGradient(
            0f, 0f, cx, 0f,
            intArrayOf(Color.TRANSPARENT, ColorUtils.setAlphaComponent(color, 200), color),
            floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(0f, cy - tailHalf, cx, cy + tailHalf, tailHalf, tailHalf, paint)

        // Quầng sáng tròn quanh đầu thanh.
        paint.shader = RadialGradient(
            cx, cy, radius,
            intArrayOf(
                ColorUtils.blendARGB(color, Color.WHITE, 0.35f),
                ColorUtils.setAlphaComponent(color, 140),
                Color.TRANSPARENT,
            ),
            floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(cx, cy, radius, paint)

        // Lõi trắng sáng.
        paint.shader = null
        paint.color = Color.WHITE
        canvas.drawCircle(cx, cy, 3.5f * density, paint)
        IconCompat.createWithBitmap(bitmap)
    }

    /**
     * Nhãn giờ (vd "5:58") vẽ thành bitmap vuông: ColorOS cắt icon đầu/cuối thanh thành ô
     * vuông, nên chữ được thu nhỏ cho vừa bề ngang và căn giữa theo chiều dọc.
     */
    fun timeLabel(text: String): IconCompat {
        val size = (LABEL_BOX_DP * density).toInt()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = LABEL_COLOR
            typeface = Typeface.create(Typeface.DEFAULT, 600, false)
            fontFeatureSettings = "tnum"
            textAlign = Paint.Align.CENTER
            textSize = size.toFloat()
        }
        // Chữ chiếm tối đa bề ngang ô và không cao quá nửa ô.
        paint.textSize *= minOf(size / paint.measureText(text), 0.5f)
        val bitmap = createBitmap(size, size)
        val fm = paint.fontMetrics
        Canvas(bitmap).drawText(text, size / 2f, size / 2f - (fm.ascent + fm.descent) / 2f, paint)
        return IconCompat.createWithBitmap(bitmap)
    }

    private companion object {
        const val TIP_DP = 28f
        const val TIP_SHIFT_X_DP = 2.3f
        const val TIP_SHIFT_Y_DP = 2.95f
        const val LABEL_BOX_DP = 32f
        val LABEL_COLOR = Color.argb(200, 255, 255, 255)
    }
}
