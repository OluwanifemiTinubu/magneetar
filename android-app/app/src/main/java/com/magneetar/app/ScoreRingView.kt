package com.magneetar.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import kotlin.math.min

/**
 * Security score ring — a true circle.
 *
 * The old screen drew the score with a horizontal ProgressBar. A linear bar
 * inside a square box has square corners and a flat cut end, so the score
 * never looked like a circle. This view draws one full-circle track and a
 * round-capped arc on top of it, so the shape stays a perfect circle at any
 * score and any size.
 *
 * The arc colour follows the score band, so every screen shows the same
 * meaning for the same number.
 */
class ScoreRingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = ContextCompat.getColor(context, R.color.score_track)
    }

    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = ContextCompat.getColor(context, R.color.status_online)
    }

    private val arcBounds = RectF()

    /** Score from 0 to 100. */
    var progress: Int = 0
        set(value) {
            field = value.coerceIn(0, 100)
            invalidate()
        }

    /** Set the score and colour it by band (green / amber / red). */
    fun setScore(score: Int) {
        progress = score
        arcPaint.color = ContextCompat.getColor(
            context,
            when {
                progress >= 80 -> R.color.status_online
                progress >= 50 -> R.color.alert_warning
                else -> R.color.alert_critical
            }
        )
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        // Keep the view square so the ring can never turn into an oval.
        val side = min(measuredWidth, measuredHeight)
        setMeasuredDimension(side, side)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val stroke = min(width, height) * 0.085f
        trackPaint.strokeWidth = stroke
        arcPaint.strokeWidth = stroke

        val radius = (min(width, height) - stroke) / 2f
        val cx = width / 2f
        val cy = height / 2f

        canvas.drawCircle(cx, cy, radius, trackPaint)

        if (progress <= 0) return

        arcBounds.set(cx - radius, cy - radius, cx + radius, cy + radius)
        val sweep = 360f * progress / 100f
        // Full scores draw a closed circle, which has no visible cap.
        if (progress >= 100) {
            canvas.drawCircle(cx, cy, radius, arcPaint)
        } else {
            canvas.drawArc(arcBounds, -90f, sweep, false, arcPaint)
        }
    }
}
