package com.nghiaboard.ime

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.os.Build
import android.view.View
import androidx.annotation.RequiresApi
import kotlin.math.max

class LiquidGlassBackdrop(
    val backdropBitmap: Bitmap,
    val blurredBitmap: Bitmap
) {
    fun recycle() {
        if (!backdropBitmap.isRecycled) backdropBitmap.recycle()
        if (!blurredBitmap.isRecycled) blurredBitmap.recycle()
    }
}

object LiquidGlassFactory {

    private const val AGSL_LIQUID_KEY = """
        uniform float2 uSize;
        uniform float uRadius;
        uniform float uPressed;
        uniform float uClarity;
        uniform float uAccent;
        uniform float uSpecial;

        float sdRoundRect(float2 p, float2 b, float r) {
            float2 q = abs(p) - b + float2(r);
            return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
        }

        half4 main(float2 fragCoord) {
            float2 halfSize = uSize * 0.5;
            float2 p = fragCoord - halfSize;
            float d = sdRoundRect(p, halfSize, uRadius);
            if (d > 0.0) {
                return half4(0.0);
            }
            float2 uv = fragCoord / max(uSize, float2(1.0));

            float3 tintCol = float3(1.0, 1.0, 1.0);
            float baseAlpha = mix(0.10, 0.26, uClarity);
            if (uSpecial > 0.5) {
                tintCol = float3(0.76, 0.84, 0.98);
                baseAlpha = mix(0.08, 0.22, uClarity);
            }
            if (uAccent > 0.5) {
                tintCol = float3(0.32, 0.52, 1.0);
                baseAlpha = mix(0.56, 0.80, uClarity);
            }

            float topDome = smoothstep(0.50, 0.0, uv.y) * (0.38 + 0.22 * (1.0 - uv.x));
            float bottomCaustic = smoothstep(0.70, 1.0, uv.y) * 0.16;

            float rimDist = -d;
            float edgeRim = smoothstep(3.0, 0.0, rimDist);
            float topLeftBias = clamp((1.0 - uv.y) * 0.78 + (1.0 - uv.x) * 0.34, 0.14, 1.0);
            float bottomRightBias = clamp(uv.y * 0.72 + uv.x * 0.36, 0.10, 0.90);

            float3 rimColor = mix(float3(0.74, 0.88, 1.0), float3(1.0, 1.0, 1.0), topLeftBias);
            rimColor += float3(0.14, 0.05, 0.24) * bottomRightBias;

            float aspect = uSize.y / max(uSize.x, 1.0);
            float centerDist = length((uv - float2(0.5)) * float2(1.0, aspect));
            float pressBloom = uPressed * smoothstep(0.78, 0.0, centerDist) * 0.44;

            float highlightWeight = topDome * 0.24 + bottomCaustic * 0.14 + pressBloom;
            float rimWeight = edgeRim * (0.58 * topLeftBias + 0.20 * bottomRightBias);

            float alpha = clamp(baseAlpha + highlightWeight * 0.75 + rimWeight * 0.85, 0.0, 0.95);
            float3 col = tintCol * baseAlpha + float3(1.0) * highlightWeight + rimColor * rimWeight;
            float3 finalRgb = clamp(col, 0.0, alpha);
            return half4(finalRgb, alpha);
        }
    """

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun createLiquidShader(): RuntimeShader? {
        return try {
            RuntimeShader(AGSL_LIQUID_KEY)
        } catch (_: Throwable) {
            null
        }
    }

    fun createPresetBackdrop(style: Int, w: Int = 420, h: Int = 260): LiquidGlassBackdrop {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        when (style) {
            1 -> { // Ocean Cyan
                paint.shader = LinearGradient(
                    0f, 0f, w.toFloat(), h.toFloat(),
                    intArrayOf(Color.parseColor("#081B33"), Color.parseColor("#0D3B66"), Color.parseColor("#0B2545")),
                    null, Shader.TileMode.CLAMP
                )
                c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
                drawOrb(c, w * 0.18f, h * 0.25f, w * 0.42f, Color.parseColor("#AA00D2FF"))
                drawOrb(c, w * 0.82f, h * 0.72f, w * 0.45f, Color.parseColor("#AA3A7BD5"))
                drawOrb(c, w * 0.55f, h * 0.15f, w * 0.35f, Color.parseColor("#8800F5A0"))
            }
            2 -> { // Sunset Rose
                paint.shader = LinearGradient(
                    0f, 0f, w.toFloat(), h.toFloat(),
                    intArrayOf(Color.parseColor("#240B36"), Color.parseColor("#511845"), Color.parseColor("#1D1135")),
                    null, Shader.TileMode.CLAMP
                )
                c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
                drawOrb(c, w * 0.20f, h * 0.22f, w * 0.46f, Color.parseColor("#AAFF5E7E"))
                drawOrb(c, w * 0.80f, h * 0.30f, w * 0.42f, Color.parseColor("#AAFF9966"))
                drawOrb(c, w * 0.48f, h * 0.85f, w * 0.45f, Color.parseColor("#998E2DE2"))
            }
            3 -> { // Midnight Obsidian
                paint.shader = LinearGradient(
                    0f, 0f, w.toFloat(), h.toFloat(),
                    intArrayOf(Color.parseColor("#0A0D14"), Color.parseColor("#161D2B"), Color.parseColor("#0C1018")),
                    null, Shader.TileMode.CLAMP
                )
                c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
                drawOrb(c, w * 0.25f, h * 0.20f, w * 0.45f, Color.parseColor("#664A6CF7"))
                drawOrb(c, w * 0.78f, h * 0.78f, w * 0.45f, Color.parseColor("#5564DFDF"))
            }
            else -> { // 0 = Aurora
                paint.shader = LinearGradient(
                    0f, 0f, w.toFloat(), h.toFloat(),
                    intArrayOf(Color.parseColor("#11132A"), Color.parseColor("#1D1B4B"), Color.parseColor("#0F1D3A")),
                    null, Shader.TileMode.CLAMP
                )
                c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
                drawOrb(c, w * 0.16f, h * 0.20f, w * 0.48f, Color.parseColor("#BB7F5AF0"))
                drawOrb(c, w * 0.84f, h * 0.26f, w * 0.44f, Color.parseColor("#AA2CB67D"))
                drawOrb(c, w * 0.54f, h * 0.86f, w * 0.48f, Color.parseColor("#AA38BDF8"))
                drawOrb(c, w * 0.35f, h * 0.65f, w * 0.34f, Color.parseColor("#88EC4899"))
            }
        }

        val blurred = createFrostedCopy(bmp, radius = 5)
        return LiquidGlassBackdrop(bmp, blurred)
    }

    fun createFromPhoto(photo: Bitmap): LiquidGlassBackdrop {
        val blurred = createFrostedCopy(photo, radius = 4)
        return LiquidGlassBackdrop(photo, blurred)
    }

    private fun drawOrb(canvas: Canvas, cx: Float, cy: Float, radius: Float, centerColor: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = RadialGradient(
            cx, cy, radius,
            intArrayOf(centerColor, Color.TRANSPARENT),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, radius, p)
    }

    fun createFrostedCopy(src: Bitmap, radius: Int = 4): Bitmap {
        val tw = 96
        val th = max(48, (src.height.toFloat() / max(1, src.width) * tw).toInt().coerceAtMost(96))
        val scaled = Bitmap.createScaledBitmap(src, tw, th, true)
        val pixels = IntArray(tw * th)
        scaled.getPixels(pixels, 0, tw, 0, 0, tw, th)
        val temp = IntArray(tw * th)

        repeat(2) {
            boxBlurHorizontal(pixels, temp, tw, th, radius)
            boxBlurVertical(temp, pixels, tw, th, radius)
        }

        val out = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, tw, 0, 0, tw, th)
        if (scaled != src && !scaled.isRecycled) scaled.recycle()
        return out
    }

    private fun boxBlurHorizontal(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
        val div = r * 2 + 1
        for (y in 0 until h) {
            val row = y * w
            var rSum = 0
            var gSum = 0
            var bSum = 0
            for (i in -r..r) {
                val px = src[row + i.coerceIn(0, w - 1)]
                rSum += (px shr 16) and 0xFF
                gSum += (px shr 8) and 0xFF
                bSum += px and 0xFF
            }
            for (x in 0 until w) {
                dst[row + x] = (0xFF shl 24) or ((rSum / div) shl 16) or ((gSum / div) shl 8) or (bSum / div)
                val remPx = src[row + (x - r).coerceIn(0, w - 1)]
                val addPx = src[row + (x + r + 1).coerceIn(0, w - 1)]
                rSum += ((addPx shr 16) and 0xFF) - ((remPx shr 16) and 0xFF)
                gSum += ((addPx shr 8) and 0xFF) - ((remPx shr 8) and 0xFF)
                bSum += (addPx and 0xFF) - (remPx and 0xFF)
            }
        }
    }

    private fun boxBlurVertical(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
        val div = r * 2 + 1
        for (x in 0 until w) {
            var rSum = 0
            var gSum = 0
            var bSum = 0
            for (i in -r..r) {
                val px = src[i.coerceIn(0, h - 1) * w + x]
                rSum += (px shr 16) and 0xFF
                gSum += (px shr 8) and 0xFF
                bSum += px and 0xFF
            }
            for (y in 0 until h) {
                dst[y * w + x] = (0xFF shl 24) or ((rSum / div) shl 16) or ((gSum / div) shl 8) or (bSum / div)
                val remPx = src[(y - r).coerceIn(0, h - 1) * w + x]
                val addPx = src[(y + r + 1).coerceIn(0, h - 1) * w + x]
                rSum += ((addPx shr 16) and 0xFF) - ((remPx shr 16) and 0xFF)
                gSum += ((addPx shr 8) and 0xFF) - ((remPx shr 8) and 0xFF)
                bSum += (addPx and 0xFF) - (remPx and 0xFF)
            }
        }
    }
}

class LiquidGlassKeyDrawable(
    private val shellView: View,
    private val keyView: View,
    private val backdropProvider: () -> LiquidGlassBackdrop?,
    private val isSpecial: Boolean,
    private val isAccent: Boolean,
    private val clarityLevel: Int,
    private val cornerRadiusPx: Float
) : Drawable() {

    private var pressed = false
    private val rectF = RectF()
    private val clipPath = Path()
    private val srcRect = Rect()
    private val shellLoc = IntArray(2)
    private val keyLoc = IntArray(2)

    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val shaderPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fallbackFillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fallbackSheenPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fallbackBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }

    private val runtimeShader: Any? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        LiquidGlassFactory.createLiquidShader()
    } else {
        null
    }

    override fun isStateful(): Boolean = true

    override fun onStateChange(state: IntArray): Boolean {
        val nowPressed = state.contains(android.R.attr.state_pressed)
        if (nowPressed != pressed) {
            pressed = nowPressed
            invalidateSelf()
            return true
        }
        return false
    }

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        rectF.set(bounds)
        clipPath.reset()
        clipPath.addRoundRect(rectF, cornerRadiusPx, cornerRadiusPx, Path.Direction.CW)
    }

    override fun draw(canvas: Canvas) {
        if (bounds.isEmpty) return
        if (rectF.isEmpty) onBoundsChange(bounds)

        val save = canvas.save()
        canvas.clipPath(clipPath)

        val backdrop = backdropProvider()
        val blurBmp = backdrop?.blurredBitmap
        if (blurBmp != null && !blurBmp.isRecycled && shellView.width > 0 && shellView.height > 0) {
            shellView.getLocationInWindow(shellLoc)
            keyView.getLocationInWindow(keyLoc)
            val relL = (keyLoc[0] - shellLoc[0]).toFloat()
            val relT = (keyLoc[1] - shellLoc[1]).toFloat()
            val sw = shellView.width.toFloat()
            val sh = shellView.height.toFloat()

            val bw = blurBmp.width.toFloat()
            val bh = blurBmp.height.toFloat()

            val centerU = ((relL + bounds.width() * 0.5f) / sw).coerceIn(0f, 1f)
            val centerV = ((relT + bounds.height() * 0.5f) / sh).coerceIn(0f, 1f)
            val refractZoom = if (pressed) 1.18f else 1.09f
            val halfSpanU = (bounds.width() / sw) * 0.5f / refractZoom
            val halfSpanV = (bounds.height() / sh) * 0.5f / refractZoom

            val sx0 = ((centerU - halfSpanU) * bw).toInt().coerceIn(0, blurBmp.width - 1)
            val sy0 = ((centerV - halfSpanV) * bh).toInt().coerceIn(0, blurBmp.height - 1)
            val sx1 = ((centerU + halfSpanU) * bw).toInt().coerceIn(sx0 + 1, blurBmp.width)
            val sy1 = ((centerV + halfSpanV) * bh).toInt().coerceIn(sy0 + 1, blurBmp.height)
            srcRect.set(sx0, sy0, sx1, sy1)
            canvas.drawBitmap(blurBmp, srcRect, bounds, bmpPaint)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && runtimeShader is RuntimeShader) {
            drawAgslGlass(canvas, runtimeShader)
        } else {
            drawFallbackGlass(canvas)
        }

        canvas.restoreToCount(save)
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun drawAgslGlass(canvas: Canvas, shader: RuntimeShader) {
        val w = bounds.width().toFloat().coerceAtLeast(1f)
        val h = bounds.height().toFloat().coerceAtLeast(1f)
        val clarityNorm = when (clarityLevel) {
            0 -> 0.0f
            2 -> 1.0f
            else -> 0.5f
        }
        shader.setFloatUniform("uSize", w, h)
        shader.setFloatUniform("uRadius", cornerRadiusPx)
        shader.setFloatUniform("uPressed", if (pressed) 1f else 0f)
        shader.setFloatUniform("uClarity", clarityNorm)
        shader.setFloatUniform("uAccent", if (isAccent) 1f else 0f)
        shader.setFloatUniform("uSpecial", if (isSpecial) 1f else 0f)
        shaderPaint.shader = shader
        canvas.drawRect(rectF, shaderPaint)
    }

    private fun drawFallbackGlass(canvas: Canvas) {
        val w = rectF.width()
        val h = rectF.height()
        val clarityAlphaBoost = when (clarityLevel) {
            0 -> 0
            2 -> 42
            else -> 20
        }

        val fillColor = when {
            isAccent -> Color.argb((155 + clarityAlphaBoost + if (pressed) 45 else 0).coerceAtMost(245), 74, 108, 247)
            isSpecial -> Color.argb((26 + clarityAlphaBoost + if (pressed) 60 else 0).coerceAtMost(210), 195, 212, 245)
            else -> Color.argb((34 + clarityAlphaBoost + if (pressed) 65 else 0).coerceAtMost(220), 255, 255, 255)
        }
        fallbackFillPaint.color = fillColor
        canvas.drawRoundRect(rectF, cornerRadiusPx, cornerRadiusPx, fallbackFillPaint)

        fallbackSheenPaint.shader = LinearGradient(
            0f, 0f, 0f, h,
            intArrayOf(
                Color.argb(if (pressed) 145 else 92, 255, 255, 255),
                Color.argb(14, 255, 255, 255),
                Color.argb(38, 190, 225, 255)
            ),
            floatArrayOf(0f, 0.48f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(rectF, cornerRadiusPx, cornerRadiusPx, fallbackSheenPaint)

        fallbackBorderPaint.shader = LinearGradient(
            0f, 0f, w, h,
            intArrayOf(
                Color.argb(if (pressed) 235 else 170, 255, 255, 255),
                Color.argb(45, 200, 220, 255),
                Color.argb(110, 175, 205, 255)
            ),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(rectF, cornerRadiusPx, cornerRadiusPx, fallbackBorderPaint)
    }

    override fun setAlpha(alpha: Int) {
        bmpPaint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        bmpPaint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
