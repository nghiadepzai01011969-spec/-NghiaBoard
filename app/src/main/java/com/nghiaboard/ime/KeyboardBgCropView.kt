package com.nghiaboard.ime

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import kotlin.math.max
import kotlin.math.roundToInt

class KeyboardBgCropView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var bitmap: Bitmap? = null
    private val imgMatrix = Matrix()
    private val matrixValues = FloatArray(9)
    private val cropRect = RectF()

    private var minScale = 1f
    private var maxScale = 4.5f
    private var dimPercent = 35
    private var keyAlphaPercent = 50

    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var activePointerId = MotionEvent.INVALID_POINTER_ID

    var onZoomChanged: ((progress0to100: Int) -> Unit)? = null

    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val scrimPaint = Paint().apply { color = Color.argb(185, 10, 12, 18) }
    private val dimPaint = Paint()
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#4A6CF7")
        style = Paint.Style.STROKE
        strokeWidth = 5f
    }
    private val keyPreviewPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val keyStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(75, 255, 255, 255)
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
    }

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val bmp = bitmap ?: return false
                if (cropRect.isEmpty) return false
                val cur = currentScale()
                val target = (cur * detector.scaleFactor).coerceIn(minScale, maxScale)
                val factor = target / cur
                imgMatrix.postScale(factor, factor, detector.focusX, detector.focusY)
                clampToCropRect(bmp)
                notifyZoomProgress()
                invalidate()
                return true
            }
        }
    )

    fun setImageBitmap(bmp: Bitmap) {
        bitmap = bmp
        if (width > 0 && height > 0) {
            setupCropRectAndFit()
        }
        invalidate()
    }

    fun setDimPercent(percent: Int) {
        dimPercent = percent.coerceIn(0, 85)
        invalidate()
    }

    fun setKeyAlphaPercent(percent: Int) {
        keyAlphaPercent = percent.coerceIn(0, 100)
        invalidate()
    }

    fun setZoomProgress(progress: Int) {
        val bmp = bitmap ?: return
        if (cropRect.isEmpty) return
        val p = progress.coerceIn(0, 100) / 100f
        val target = minScale + (maxScale - minScale) * p
        val cur = currentScale()
        if (cur <= 0f) return
        val factor = target / cur
        imgMatrix.postScale(factor, factor, cropRect.centerX(), cropRect.centerY())
        clampToCropRect(bmp)
        invalidate()
    }

    fun resetTransform() {
        val bmp = bitmap ?: return
        if (cropRect.isEmpty) return
        fitCenterCrop(bmp)
        notifyZoomProgress()
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        setupCropRectAndFit()
    }

    private fun setupCropRectAndFit() {
        if (width <= 0 || height <= 0) return

        val dm = resources.displayMetrics
        val kbHeightPx = 285f * dm.density
        val kbAspect = (dm.widthPixels / kbHeightPx).coerceIn(1.25f, 1.85f)

        val margin = 16f * dm.density
        val availW = max(100f, width - margin * 2f)
        val availH = max(100f, height - margin * 2f)

        var frameW = availW
        var frameH = frameW / kbAspect
        if (frameH > availH) {
            frameH = availH
            frameW = frameH * kbAspect
        }

        val left = (width - frameW) * 0.5f
        val top = (height - frameH) * 0.5f
        cropRect.set(left, top, left + frameW, top + frameH)

        bitmap?.let {
            fitCenterCrop(it)
            notifyZoomProgress()
        }
    }

    private fun fitCenterCrop(bmp: Bitmap) {
        val bw = bmp.width.toFloat()
        val bh = bmp.height.toFloat()
        if (bw <= 0f || bh <= 0f || cropRect.isEmpty) return

        minScale = max(cropRect.width() / bw, cropRect.height() / bh)
        maxScale = minScale * 4.5f

        val dx = cropRect.centerX() - (bw * minScale) * 0.5f
        val dy = cropRect.centerY() - (bh * minScale) * 0.5f
        imgMatrix.reset()
        imgMatrix.postScale(minScale, minScale)
        imgMatrix.postTranslate(dx, dy)
    }

    private fun currentScale(): Float {
        imgMatrix.getValues(matrixValues)
        return matrixValues[Matrix.MSCALE_X]
    }

    private fun clampToCropRect(bmp: Bitmap) {
        val mapped = RectF(0f, 0f, bmp.width.toFloat(), bmp.height.toFloat())
        imgMatrix.mapRect(mapped)

        var dx = 0f
        var dy = 0f

        if (mapped.left > cropRect.left) dx = cropRect.left - mapped.left
        else if (mapped.right < cropRect.right) dx = cropRect.right - mapped.right

        if (mapped.top > cropRect.top) dy = cropRect.top - mapped.top
        else if (mapped.bottom < cropRect.bottom) dy = cropRect.bottom - mapped.bottom

        if (dx != 0f || dy != 0f) {
            imgMatrix.postTranslate(dx, dy)
        }
    }

    private fun notifyZoomProgress() {
        val range = maxScale - minScale
        if (range <= 0f) {
            onZoomChanged?.invoke(0)
            return
        }
        val pct = (((currentScale() - minScale) / range) * 100f).roundToInt().coerceIn(0, 100)
        onZoomChanged?.invoke(pct)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val bmp = bitmap ?: return false
        scaleDetector.onTouchEvent(event)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                activePointerId = event.getPointerId(0)
                lastTouchX = event.x
                lastTouchY = event.y
            }
            MotionEvent.ACTION_MOVE -> {
                if (!scaleDetector.isInProgress) {
                    val idx = event.findPointerIndex(activePointerId)
                    if (idx >= 0) {
                        val x = event.getX(idx)
                        val y = event.getY(idx)
                        imgMatrix.postTranslate(x - lastTouchX, y - lastTouchY)
                        clampToCropRect(bmp)
                        lastTouchX = x
                        lastTouchY = y
                        invalidate()
                    }
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                val pIdx = event.actionIndex
                if (event.getPointerId(pIdx) == activePointerId) {
                    val newIdx = if (pIdx == 0) 1 else 0
                    if (newIdx < event.pointerCount) {
                        activePointerId = event.getPointerId(newIdx)
                        lastTouchX = event.getX(newIdx)
                        lastTouchY = event.getY(newIdx)
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                activePointerId = MotionEvent.INVALID_POINTER_ID
            }
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val bmp = bitmap ?: return
        if (cropRect.isEmpty) return

        canvas.drawBitmap(bmp, imgMatrix, bmpPaint)

        dimPaint.color = Color.argb(((dimPercent / 100f) * 255f).toInt(), 0, 0, 0)
        canvas.drawRect(cropRect, dimPaint)

        drawKeyGridPreview(canvas)

        canvas.drawRect(0f, 0f, width.toFloat(), cropRect.top, scrimPaint)
        canvas.drawRect(0f, cropRect.bottom, width.toFloat(), height.toFloat(), scrimPaint)
        canvas.drawRect(0f, cropRect.top, cropRect.left, cropRect.bottom, scrimPaint)
        canvas.drawRect(cropRect.right, cropRect.top, width.toFloat(), cropRect.bottom, scrimPaint)

        canvas.drawRect(cropRect, borderPaint)
    }

    private fun drawKeyGridPreview(canvas: Canvas) {
        val alphaInt = ((keyAlphaPercent / 100f) * 235f).toInt().coerceIn(0, 235)
        keyPreviewPaint.color = Color.argb(alphaInt, 37, 44, 61)

        val pad = cropRect.width() * 0.015f
        val innerL = cropRect.left + pad
        val innerR = cropRect.right - pad
        val innerT = cropRect.top + pad
        val innerH = cropRect.height() - pad * 2f
        val innerW = innerR - innerL

        val rows = listOf(7, 10, 10, 9, 9, 5)
        val rowWeights = listOf(0.85f, 0.78f, 1f, 1f, 1f, 1f)
        val totalW = rowWeights.sum()
        val gap = pad * 0.8f

        var curY = innerT
        val radius = 5f * resources.displayMetrics.density

        for (r in rows.indices) {
            val rowH = (innerH - gap * (rows.size - 1)) * (rowWeights[r] / totalW)
            val cols = rows[r]
            val colW = (innerW - gap * (cols - 1)) / cols
            for (c in 0 until cols) {
                val kl = innerL + c * (colW + gap)
                val rect = RectF(kl, curY, kl + colW, curY + rowH)
                if (alphaInt > 0) {
                    canvas.drawRoundRect(rect, radius, radius, keyPreviewPaint)
                }
                canvas.drawRoundRect(rect, radius, radius, keyStrokePaint)
            }
            curY += rowH + gap
        }
    }

    fun renderCroppedBitmap(outputWidth: Int = 1080): Bitmap? {
        val bmp = bitmap ?: return null
        if (cropRect.isEmpty) return null

        val aspect = cropRect.width() / cropRect.height()
        val outW = outputWidth.coerceAtLeast(320)
        val outH = max(200, (outW / aspect).roundToInt())

        val result = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val exportMatrix = Matrix(imgMatrix)
        exportMatrix.postTranslate(-cropRect.left, -cropRect.top)
        val scaleOut = outW.toFloat() / cropRect.width()
        exportMatrix.postScale(scaleOut, scaleOut)

        canvas.drawBitmap(bmp, exportMatrix, bmpPaint)
        return result
    }
}
