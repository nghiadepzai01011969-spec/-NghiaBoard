package com.nghiaboard.ime

import android.content.Context
import android.util.AttributeSet
import android.util.TypedValue
import android.view.MotionEvent
import android.widget.FrameLayout
import kotlin.math.hypot

/**
 * Intercepts continuous finger drags over the letter rows to enable Gboard-style Glide Typing
 * while keeping normal taps, long-presses, Spacebar cursor glide, and Backspace swipe untouched.
 */
class GlideContainerLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    var glideEnabled: Boolean = true
    var canStartGlideAt: ((x: Float, y: Float) -> Boolean)? = null
    var onGlidePoint: ((x: Float, y: Float) -> Unit)? = null
    var onGlideEnd: (() -> Unit)? = null

    private var downX = 0f
    private var downY = 0f
    private var isGliding = false
    private var eligible = false
    private val dragSlop = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        24f,
        resources.displayMetrics
    )

    /**
     * Measures keyboard row content first, then sizes any GlideTrailOverlayView to match
     * the exact content bounds so MATCH_PARENT overlay never expands the IME to full screen.
     */
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        var maxW = 0
        var maxH = 0
        var childState = 0

        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.visibility == GONE || child is GlideTrailOverlayView) continue
            measureChildWithMargins(child, widthMeasureSpec, 0, heightMeasureSpec, 0)
            val lp = child.layoutParams as LayoutParams
            maxW = maxOf(maxW, child.measuredWidth + lp.leftMargin + lp.rightMargin)
            maxH = maxOf(maxH, child.measuredHeight + lp.topMargin + lp.bottomMargin)
            childState = combineMeasuredStates(childState, child.measuredState)
        }

        maxW += paddingLeft + paddingRight
        maxH += paddingTop + paddingBottom
        maxW = maxOf(maxW, suggestedMinimumWidth)
        maxH = maxOf(maxH, suggestedMinimumHeight)

        val resolvedW = resolveSizeAndState(maxW, widthMeasureSpec, childState)
        val resolvedH = resolveSizeAndState(maxH, heightMeasureSpec, childState shl MEASURED_HEIGHT_STATE_SHIFT)
        setMeasuredDimension(resolvedW, resolvedH)

        val overlayW = (measuredWidth - paddingLeft - paddingRight).coerceAtLeast(0)
        val overlayH = (measuredHeight - paddingTop - paddingBottom).coerceAtLeast(0)
        val exactW = MeasureSpec.makeMeasureSpec(overlayW, MeasureSpec.EXACTLY)
        val exactH = MeasureSpec.makeMeasureSpec(overlayH, MeasureSpec.EXACTLY)
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.visibility != GONE && child is GlideTrailOverlayView) {
                child.measure(exactW, exactH)
            }
        }
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (!glideEnabled) return false
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                isGliding = false
                eligible = canStartGlideAt?.invoke(ev.x, ev.y) == true
                return false
            }
            MotionEvent.ACTION_MOVE -> {
                if (eligible && !isGliding) {
                    val dist = hypot((ev.x - downX).toDouble(), (ev.y - downY).toDouble()).toFloat()
                    if (dist > dragSlop) {
                        isGliding = true
                        onGlidePoint?.invoke(downX, downY)
                        onGlidePoint?.invoke(ev.x, ev.y)
                        return true
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                eligible = false
                isGliding = false
            }
        }
        return false
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isGliding) return super.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                onGlidePoint?.invoke(event.x, event.y)
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isGliding = false
                eligible = false
                onGlideEnd?.invoke()
                return true
            }
        }
        return true
    }
}
