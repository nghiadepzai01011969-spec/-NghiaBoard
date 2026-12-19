package com.nghiaboard.ime

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.TypedValue
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.TextView

class KeyButton(context: Context) : TextView(context) {

    var baseKeyText: String = ""
    var isLetterKey: Boolean = false

    var hintLabel: String = ""
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    var hintColor: Int = Color.parseColor("#9AA4B8")
        set(value) {
            if (field != value) {
                field = value
                hintPaint.color = value
                invalidate()
            }
        }

    var springBounceEnabled: Boolean = false
        set(value) {
            field = value
            if (!value) {
                animate().cancel()
                scaleX = 1f
                scaleY = 1f
                translationY = 0f
                wasPressedState = false
            }
        }

    private var wasPressedState: Boolean = false
    private val pressDipPx = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        1.4f,
        resources.displayMetrics
    )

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
        4.5f,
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
                    .scaleX(0.915f)
                    .scaleY(0.905f)
                    .translationY(pressDipPx)
                    .setDuration(38L)
                    .setInterpolator(PRESS_INTERPOLATOR)
                    .start()
            } else {
                animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .translationY(0f)
                    .setDuration(185L)
                    .setInterpolator(RELEASE_INTERPOLATOR)
                    .start()
            }
        }
    }

    override fun onDetachedFromWindow() {
        animate().cancel()
        scaleX = 1f
        scaleY = 1f
        translationY = 0f
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (hintLabel.isNotEmpty() && width > 0) {
            canvas.drawText(hintLabel, width - padRightPx, padTopPx, hintPaint)
        }
    }

    companion object {
        private val PRESS_INTERPOLATOR = DecelerateInterpolator(1.6f)
        private val RELEASE_INTERPOLATOR = OvershootInterpolator(2.6f)
    }
}
