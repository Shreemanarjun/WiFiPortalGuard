package dev.shreeman.wifiportalguard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View

/** Four-bar Wi-Fi signal strength icon. */
class SignalView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var level = 0

    fun setLevel(level: Int) {
        this.level = level.coerceIn(0, 4)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val gap = w * 0.07f
        val barW = (w - gap * 3f) / 4f
        val radius = barW * 0.45f
        for (i in 0 until 4) {
            val barH = h * (0.32f + 0.226f * i)
            val left = i * (barW + gap)
            val top = h - barH
            paint.color = if (i < level) ACTIVE else INACTIVE
            canvas.drawRoundRect(left, top, left + barW, h, radius, radius, paint)
        }
    }

    companion object {
        private const val ACTIVE = 0xFFE6EFEA.toInt()
        private const val INACTIVE = 0xFF33413A.toInt()
    }
}
