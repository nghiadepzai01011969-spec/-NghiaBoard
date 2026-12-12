package com.nghiaboard.ime

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.TypedValue
import android.view.animation.OvershootInterpolator
import android.widget.TextView

class KeyButton(context: Context) : TextView(context) {

    var hintLabel: String = ""
        set(value) {
            field = value
            invalidate()
        }

    var hintColor: Int = Color.parseColor("#9AA4B8")
        set(value) {
            field = value
            hintPaint.color = value
            invalidate()
        }

    var springBounceEnabled: Boolean = false
    private var wasPressedState: Boolean = false

    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = hintColor
        textAlign = Paint.Align.RIGHT
        textSize = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP,
            9.5f,
            resources.displayMetrics
        )
    }

    private val padRightPx = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        4f,
        resources.displayMetrics
    )
    private val padTopPx = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        10.5f,
        resources.displayMetrics
    )

    override fun drawableStateChanged() {
        super.drawableStateChanged()
        if (!springBounceEnabled) return
        val nowPressed = isPressed
        if (nowPressed != wasPressedState) {
            wasPressedState = nowPressed
            animate().cancel()
            if (nowPressed) {
                animate()
                    .scaleX(0.92f)
                    .scaleY(0.92f)
                    .setDuration(45L)
                    .start()
            } else {
                animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(170L)
                    .setInterpolator(OvershootInterpolator(2.4f))
                    .start()
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (hintLabel.isNotEmpty() && width > 0) {
            canvas.drawText(hintLabel, width - padRightPx, padTopPx, hintPaint)
        }
    }
}
