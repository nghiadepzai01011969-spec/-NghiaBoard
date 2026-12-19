package com.nghiaboard.ime

import android.graphics.Bitmap
import android.graphics.BitmapShader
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
import android.util.Log
import android.view.View
import androidx.annotation.RequiresApi
import kotlin.math.max
import kotlin.math.min

class LiquidGlassBackdrop(
    val backdropBitmap: Bitmap,
    val blurredBitmap: Bitmap
) {
    val blurredShader: BitmapShader = BitmapShader(
        blurredBitmap,
        Shader.TileMode.CLAMP,
        Shader.TileMode.CLAMP
    )

    fun recycle() {
        if (!backdropBitmap.isRecycled) backdropBitmap.recycle()
        if (!blurredBitmap.isRecycled) blurredBitmap.recycle()
    }
}

object LiquidGlassFactory {

    /**
     * Full refractive Liquid Glass AGSL shader (Android 13+):
     * - Per-pixel convex lens refraction sampling uBackdrop
     * - Subtle RGB chromatic dispersion along the glass bevel rim
     * - Top specular catchlight dome + bottom internal caustic glow
     * - Directional Fresnel edge highlight + smooth radial press bloom
     * - Antialiased rounded-rect SDF edge (premultiplied output)
     */
    private const val AGSL_LIQUID_REFRACT_KEY = """
        uniform shader uBackdrop;
        uniform float2 uSize;
        uniform float2 uKeyOrigin;
        uniform float2 uShellSize;
        uniform float2 uBmpSize;
        uniform float2 uCropOffset;
        uniform float2 uCropScale;
        uniform float uRadius;
        uniform float uPressed;
        uniform float uClarity;
        uniform float uTintScale;
        uniform float uRefraction;
        uniform float uSpecular;
        uniform float uAccent;
        uniform float uSpecial;

        float sdRoundRect(float2 p, float2 b, float r) {
            float2 q = abs(p) - b + float2(r);
            return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
        }

        half4 main(float2 fragCoord) {
            float2 halfSize = uSize * 0.5;
            float2 p = fragCoord - halfSize;
            float d = sdRoundRect(p, halfSize - float2(0.5), uRadius);
            float aa = clamp(0.5 - d, 0.0, 1.0);
            if (aa <= 0.001) {
                return half4(0.0);
            }

            float2 uv = fragCoord / max(uSize, float2(1.0));
            float rimDist = max(-d, 0.0);
            float bevelBand = smoothstep(14.0, 0.0, rimDist);
            float2 normDir = p / max(halfSize, float2(1.0));

            // Convex liquid lens magnification + edge refraction bend (aligned with KeyboardBgDrawable center-crop)
            float refractStrength = mix(0.06, 0.19, uRefraction) + uPressed * 0.05;
            float2 refractedLocal = halfSize + p * (1.0 - refractStrength * (0.42 + 0.58 * bevelBand));
            float2 shellUv = clamp((uKeyOrigin + refractedLocal) / max(uShellSize, float2(1.0)), float2(0.002), float2(0.998));
            float2 bmpUv = clamp(uCropOffset + shellUv * uCropScale, float2(0.002), float2(0.998));
            float2 baseSample = bmpUv * uBmpSize;

            // Chromatic dispersion right on the glass bevel edge
            float2 chromaOffset = normDir * bevelBand * (0.55 + 0.95 * uRefraction);
            float2 maxPos = max(uBmpSize - float2(1.0), float2(1.0));
            float rCh = uBackdrop.eval(clamp(baseSample + chromaOffset, float2(0.5), maxPos)).r;
            float gCh = uBackdrop.eval(clamp(baseSample, float2(0.5), maxPos)).g;
            float bCh = uBackdrop.eval(clamp(baseSample - chromaOffset, float2(0.5), maxPos)).b;
            float3 refractedRgb = float3(rCh, gCh, bCh);

            // Base glass tint & frost opacity (respects Clarity + custom photo key opacity)
            float3 tintCol = float3(1.0, 1.0, 1.0);
            float tintAlpha = mix(0.05, 0.28, uClarity) * uTintScale;
            if (uSpecial > 0.5) {
                tintCol = float3(0.75, 0.84, 0.99);
                tintAlpha = mix(0.04, 0.24, uClarity) * uTintScale;
            }
            if (uAccent > 0.5) {
                tintCol = float3(0.28, 0.50, 1.0);
                tintAlpha = mix(0.56, 0.82, uClarity);
            }

            float3 glassRgb = mix(refractedRgb, tintCol, tintAlpha);

            // Top specular dome + thin top edge catchlight + bottom caustic
            float specScale = mix(0.25, 1.0, uSpecular);
            float topArc = smoothstep(0.46, 0.0, uv.y) * (0.28 + 0.20 * (1.0 - uv.x)) * specScale * mix(0.55, 1.0, uTintScale);
            float topEdgeGlint = smoothstep(2.6, 0.0, rimDist) * smoothstep(0.52, 0.0, uv.y) * 0.42 * specScale;
            float bottomCaustic = smoothstep(0.66, 1.0, uv.y) * 0.14 * (0.65 + 0.35 * uRefraction);

            // Directional Fresnel rim lighting
            float edgeRim = smoothstep(2.6, 0.0, rimDist);
            float topLeftBias = clamp((1.0 - uv.y) * 0.80 + (1.0 - uv.x) * 0.34, 0.12, 1.0);
            float bottomRightBias = clamp(uv.y * 0.72 + uv.x * 0.36, 0.08, 0.92);
            float3 rimCol = mix(float3(0.72, 0.89, 1.0), float3(1.0, 1.0, 1.0), topLeftBias);
            rimCol += float3(0.16, 0.06, 0.28) * bottomRightBias;
            float rimWeight = edgeRim * (0.58 * topLeftBias + 0.22 * bottomRightBias) * (0.55 + 0.45 * uSpecular);

            // Radial press bloom
            float aspect = uSize.y / max(uSize.x, 1.0);
            float centerDist = length((uv - float2(0.5)) * float2(1.0, aspect));
            float pressBloom = uPressed * smoothstep(0.82, 0.0, centerDist) * 0.42;

            glassRgb += float3(1.0) * (topArc * 0.25 + topEdgeGlint + bottomCaustic * 0.22 + pressBloom);
            glassRgb = mix(glassRgb, rimCol, clamp(rimWeight, 0.0, 0.88));
            glassRgb = clamp(glassRgb, 0.0, 1.0);

            return half4(glassRgb * aa, aa);
        }
    """

    /**
     * Overlay-only AGSL shader used when window blur-behind (style 4) has no local bitmap backdrop.
     */
    private const val AGSL_LIQUID_KEY = """
        uniform float2 uSize;
        uniform float uRadius;
        uniform float uPressed;
        uniform float uClarity;
        uniform float uTintScale;
        uniform float uSpecular;
        uniform float uAccent;
        uniform float uSpecial;

        float sdRoundRect(float2 p, float2 b, float r) {
            float2 q = abs(p) - b + float2(r);
            return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
        }

        half4 main(float2 fragCoord) {
            float2 halfSize = uSize * 0.5;
            float2 p = fragCoord - halfSize;
            float d = sdRoundRect(p, halfSize - float2(0.5), uRadius);
            float aa = clamp(0.5 - d, 0.0, 1.0);
            if (aa <= 0.001) {
                return half4(0.0);
            }
            float2 uv = fragCoord / max(uSize, float2(1.0));

            float3 tintCol = float3(1.0, 1.0, 1.0);
            float baseAlpha = mix(0.06, 0.27, uClarity) * uTintScale;
            if (uSpecial > 0.5) {
                tintCol = float3(0.76, 0.84, 0.98);
                baseAlpha = mix(0.05, 0.22, uClarity) * uTintScale;
            }
            if (uAccent > 0.5) {
                tintCol = float3(0.32, 0.52, 1.0);
                baseAlpha = mix(0.56, 0.80, uClarity);
            }

            float specScale = mix(0.25, 1.0, uSpecular);
            float topDome = smoothstep(0.50, 0.0, uv.y) * (0.38 + 0.22 * (1.0 - uv.x)) * specScale;
            float bottomCaustic = smoothstep(0.70, 1.0, uv.y) * 0.16;

            float rimDist = max(-d, 0.0);
            float edgeRim = smoothstep(2.8, 0.0, rimDist);
            float topLeftBias = clamp((1.0 - uv.y) * 0.78 + (1.0 - uv.x) * 0.34, 0.14, 1.0);
            float bottomRightBias = clamp(uv.y * 0.72 + uv.x * 0.36, 0.10, 0.90);

            float3 rimColor = mix(float3(0.74, 0.88, 1.0), float3(1.0, 1.0, 1.0), topLeftBias);
            rimColor += float3(0.14, 0.05, 0.24) * bottomRightBias;

            float aspect = uSize.y / max(uSize.x, 1.0);
            float centerDist = length((uv - float2(0.5)) * float2(1.0, aspect));
            float pressBloom = uPressed * smoothstep(0.78, 0.0, centerDist) * 0.44;

            float highlightWeight = topDome * 0.25 + bottomCaustic * 0.14 + pressBloom;
            float rimWeight = edgeRim * (0.58 * topLeftBias + 0.20 * bottomRightBias) * (0.55 + 0.45 * uSpecular);

            float alpha = clamp(baseAlpha + highlightWeight * 0.75 + rimWeight * 0.85, 0.0, 0.95) * aa;
            float3 col = (tintCol * baseAlpha + float3(1.0) * highlightWeight + rimColor * rimWeight) * aa;
            float3 finalRgb = clamp(col, 0.0, alpha);
            return half4(finalRgb, alpha);
        }
    """

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun createRefractShader(): RuntimeShader? {
        return try {
            RuntimeShader(AGSL_LIQUID_REFRACT_KEY)
        } catch (t: Throwable) {
            Log.w("LiquidGlass", "AGSL_LIQUID_REFRACT_KEY compile failed", t)
            null
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun createLiquidShader(): RuntimeShader? {
        return try {
            RuntimeShader(AGSL_LIQUID_KEY)
        } catch (t: Throwable) {
            Log.w("LiquidGlass", "AGSL_LIQUID_KEY compile failed", t)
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
                drawOrb(c, w * 0.18f, h * 0.25f, w * 0.44f, Color.parseColor("#BB00D8FF"))
                drawOrb(c, w * 0.82f, h * 0.72f, w * 0.46f, Color.parseColor("#BB3A7BD5"))
                drawOrb(c, w * 0.55f, h * 0.15f, w * 0.36f, Color.parseColor("#9900F5A0"))
            }
            2 -> { // Sunset Rose
                paint.shader = LinearGradient(
                    0f, 0f, w.toFloat(), h.toFloat(),
                    intArrayOf(Color.parseColor("#240B36"), Color.parseColor("#541848"), Color.parseColor("#1D1135")),
                    null, Shader.TileMode.CLAMP
                )
                c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
                drawOrb(c, w * 0.20f, h * 0.22f, w * 0.46f, Color.parseColor("#BBFF5E7E"))
                drawOrb(c, w * 0.80f, h * 0.30f, w * 0.44f, Color.parseColor("#BBFF9966"))
                drawOrb(c, w * 0.48f, h * 0.85f, w * 0.46f, Color.parseColor("#AA8E2DE2"))
            }
            3 -> { // Midnight Obsidian
                paint.shader = LinearGradient(
                    0f, 0f, w.toFloat(), h.toFloat(),
                    intArrayOf(Color.parseColor("#0A0D14"), Color.parseColor("#161E2E"), Color.parseColor("#0C1018")),
                    null, Shader.TileMode.CLAMP
                )
                c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
                drawOrb(c, w * 0.25f, h * 0.20f, w * 0.46f, Color.parseColor("#774A6CF7"))
                drawOrb(c, w * 0.78f, h * 0.78f, w * 0.46f, Color.parseColor("#6664DFDF"))
            }
            else -> { // 0 = Aurora
                paint.shader = LinearGradient(
                    0f, 0f, w.toFloat(), h.toFloat(),
                    intArrayOf(Color.parseColor("#16193B"), Color.parseColor("#272364"), Color.parseColor("#12264B")),
                    null, Shader.TileMode.CLAMP
                )
                c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
                drawOrb(c, w * 0.18f, h * 0.24f, w * 0.48f, Color.parseColor("#DD8B5CF6"))
                drawOrb(c, w * 0.82f, h * 0.28f, w * 0.46f, Color.parseColor("#CC14B8A6"))
                drawOrb(c, w * 0.52f, h * 0.78f, w * 0.52f, Color.parseColor("#CC38BDF8"))
                drawOrb(c, w * 0.34f, h * 0.56f, w * 0.38f, Color.parseColor("#BBE879F9"))
            }
        }

        val blurred = createFrostedCopy(bmp, radius = 5, vibrancyBoost = 1.18f)
        return LiquidGlassBackdrop(bmp, blurred)
    }

    fun createFromPhoto(photo: Bitmap): LiquidGlassBackdrop {
        val blurred = createFrostedCopy(photo, radius = 3, vibrancyBoost = 1.16f)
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

    fun createFrostedCopy(src: Bitmap, radius: Int = 4, vibrancyBoost: Float = 1.18f): Bitmap {
        val tw = 112
        val th = max(56, (src.height.toFloat() / max(1, src.width) * tw).toInt().coerceAtMost(112))
        val scaled = Bitmap.createScaledBitmap(src, tw, th, true)
        val pixels = IntArray(tw * th)
        scaled.getPixels(pixels, 0, tw, 0, 0, tw, th)
        val temp = IntArray(tw * th)

        repeat(2) {
            boxBlurHorizontal(pixels, temp, tw, th, radius)
            boxBlurVertical(temp, pixels, tw, th, radius)
        }

        if (vibrancyBoost > 1.01f) {
            boostVibrancyInPlace(pixels, vibrancyBoost)
        }

        val out = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, tw, 0, 0, tw, th)
        if (scaled != src && !scaled.isRecycled) scaled.recycle()
        return out
    }

    private fun boostVibrancyInPlace(pixels: IntArray, sat: Float) {
        for (i in pixels.indices) {
            val px = pixels[i]
            val r = (px shr 16) and 0xFF
            val g = (px shr 8) and 0xFF
            val b = px and 0xFF
            val luma = 0.299f * r + 0.587f * g + 0.114f * b
            val nr = (luma + (r - luma) * sat).toInt().coerceIn(0, 255)
            val ng = (luma + (g - luma) * sat).toInt().coerceIn(0, 255)
            val nb = (luma + (b - luma) * sat).toInt().coerceIn(0, 255)
            pixels[i] = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
        }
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
    private var isSpecial: Boolean,
    private var isAccent: Boolean,
    private val clarityLevel: Int,
    private val cornerRadiusPx: Float,
    private val refractionLevel: Int = 1,
    private val specularEnabled: Boolean = true,
    private val tintScale: Float = 1f
) : Drawable() {

    private var pressed = false
    private val rectF = RectF()
    private val innerStrokeRect = RectF()
    private val clipPath = Path()
    private val srcRect = Rect()
    private val relOrigin = FloatArray(2)

    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val shaderPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fallbackFillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fallbackSheenPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fallbackBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.2f
    }
    private val fallbackInnerRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f
    }

    // Cached fallback gradient state so draw() allocates ZERO objects per frame
    private var cachedFallbackW = -1f
    private var cachedFallbackH = -1f
    private var cachedFallbackPressed = false
    private var cachedFallbackSpecial = false
    private var cachedFallbackAccent = false

    private val refractShader: Any? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        LiquidGlassFactory.createRefractShader()
    } else null

    private val runtimeShader: Any? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        LiquidGlassFactory.createLiquidShader()
    } else null

    /**
     * Updates special/accent style in-place without recreating this drawable or its AGSL RuntimeShader.
     */
    fun updateStyle(special: Boolean, accent: Boolean) {
        if (isSpecial != special || isAccent != accent) {
            isSpecial = special
            isAccent = accent
            cachedFallbackW = -1f
            invalidateSelf()
        }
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
        innerStrokeRect.set(
            bounds.left + 1.2f,
            bounds.top + 1.2f,
            bounds.right - 1.2f,
            bounds.bottom - 1.2f
        )
        val safeRadius = min(cornerRadiusPx, min(rectF.width(), rectF.height()) * 0.28f)
        clipPath.reset()
        clipPath.addRoundRect(rectF, safeRadius, safeRadius, Path.Direction.CW)
        cachedFallbackW = -1f
    }

    /**
     * Walks view hierarchy up to [shellView] using layout left/top (immune to Spring Bounce scale jitter
     * and avoids getLocationInWindow() overhead on every frame).
     */
    private fun computeRelativeOrigin(): Boolean {
        var x = 0f
        var y = 0f
        var cur: View? = keyView
        var steps = 0
        while (cur != null && cur !== shellView && steps < 18) {
            x += cur.left.toFloat()
            y += cur.top.toFloat()
            val parent = cur.parent
            cur = if (parent is View) parent else null
            steps++
        }
        if (cur === shellView) {
            relOrigin[0] = x
            relOrigin[1] = y
            return true
        }
        return false
    }

    override fun draw(canvas: Canvas) {
        if (bounds.isEmpty) return
        if (rectF.isEmpty) onBoundsChange(bounds)

        val backdrop = backdropProvider()
        val blurBmp = backdrop?.blurredBitmap
        val hasValidBackdrop = blurBmp != null && !blurBmp.isRecycled && shellView.width > 0 && shellView.height > 0
        val hasOrigin = hasValidBackdrop && computeRelativeOrigin()

        // GPU per-pixel lens refraction + chromatic edge bevel on Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && hasOrigin && backdrop != null && refractShader is RuntimeShader) {
            if (drawAgslRefractGlass(canvas, refractShader, backdrop)) {
                return
            }
        }

        val save = canvas.save()
        canvas.clipPath(clipPath)

        if (hasOrigin && blurBmp != null) {
            val sw = shellView.width.toFloat().coerceAtLeast(1f)
            val sh = shellView.height.toFloat().coerceAtLeast(1f)
            val bw = blurBmp.width.toFloat().coerceAtLeast(1f)
            val bh = blurBmp.height.toFloat().coerceAtLeast(1f)
            val cropScale = max(sw / bw, sh / bh)
            val visU = (sw / cropScale) / bw
            val visV = (sh / cropScale) / bh
            val offU = (1f - visU) * 0.5f
            val offV = (1f - visV) * 0.5f

            val shellCenterU = ((relOrigin[0] + bounds.width() * 0.5f) / sw).coerceIn(0f, 1f)
            val shellCenterV = ((relOrigin[1] + bounds.height() * 0.5f) / sh).coerceIn(0f, 1f)
            val centerU = (offU + shellCenterU * visU).coerceIn(0f, 1f)
            val centerV = (offV + shellCenterV * visV).coerceIn(0f, 1f)
            val baseZoom = when (refractionLevel) {
                0 -> 1.05f
                2 -> 1.18f
                else -> 1.11f
            }
            val refractZoom = if (pressed) baseZoom + 0.09f else baseZoom
            val halfSpanU = (bounds.width() / sw) * visU * 0.5f / refractZoom
            val halfSpanV = (bounds.height() / sh) * visV * 0.5f / refractZoom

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
    private fun drawAgslRefractGlass(
        canvas: Canvas,
        shader: RuntimeShader,
        backdrop: LiquidGlassBackdrop
    ): Boolean {
        return try {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            val blurBmp = backdrop.blurredBitmap
            val sw = shellView.width.toFloat().coerceAtLeast(1f)
            val sh = shellView.height.toFloat().coerceAtLeast(1f)
            val bw = blurBmp.width.toFloat().coerceAtLeast(1f)
            val bh = blurBmp.height.toFloat().coerceAtLeast(1f)
            val cropScale = max(sw / bw, sh / bh)
            val visU = (sw / cropScale) / bw
            val visV = (sh / cropScale) / bh
            val offU = (1f - visU) * 0.5f
            val offV = (1f - visV) * 0.5f

            shader.setInputShader("uBackdrop", backdrop.blurredShader)
            shader.setFloatUniform("uSize", w, h)
            shader.setFloatUniform("uKeyOrigin", relOrigin[0], relOrigin[1])
            shader.setFloatUniform("uShellSize", sw, sh)
            shader.setFloatUniform("uBmpSize", bw, bh)
            shader.setFloatUniform("uCropOffset", offU, offV)
            shader.setFloatUniform("uCropScale", visU, visV)
            shader.setFloatUniform("uRadius", min(cornerRadiusPx, min(w, h) * 0.28f))
            shader.setFloatUniform("uPressed", if (pressed) 1f else 0f)
            shader.setFloatUniform("uClarity", clarityLevel / 2f)
            shader.setFloatUniform("uTintScale", tintScale.coerceIn(0.12f, 1f))
            shader.setFloatUniform("uRefraction", refractionLevel / 2f)
            shader.setFloatUniform("uSpecular", if (specularEnabled) 1f else 0f)
            shader.setFloatUniform("uAccent", if (isAccent) 1f else 0f)
            shader.setFloatUniform("uSpecial", if (isSpecial) 1f else 0f)
            shaderPaint.shader = shader
            canvas.drawRect(rectF, shaderPaint)
            true
        } catch (_: Throwable) {
            false
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun drawAgslGlass(canvas: Canvas, shader: RuntimeShader) {
        val w = bounds.width().toFloat().coerceAtLeast(1f)
        val h = bounds.height().toFloat().coerceAtLeast(1f)
        shader.setFloatUniform("uSize", w, h)
        shader.setFloatUniform("uRadius", min(cornerRadiusPx, min(w, h) * 0.28f))
        shader.setFloatUniform("uPressed", if (pressed) 1f else 0f)
        shader.setFloatUniform("uClarity", clarityLevel / 2f)
        shader.setFloatUniform("uTintScale", tintScale.coerceIn(0.12f, 1f))
        shader.setFloatUniform("uSpecular", if (specularEnabled) 1f else 0f)
        shader.setFloatUniform("uAccent", if (isAccent) 1f else 0f)
        shader.setFloatUniform("uSpecial", if (isSpecial) 1f else 0f)
        shaderPaint.shader = shader
        canvas.drawRect(rectF, shaderPaint)
    }

    private fun ensureFallbackShaders(w: Float, h: Float) {
        if (cachedFallbackW == w &&
            cachedFallbackH == h &&
            cachedFallbackPressed == pressed &&
            cachedFallbackSpecial == isSpecial &&
            cachedFallbackAccent == isAccent
        ) {
            return
        }
        cachedFallbackW = w
        cachedFallbackH = h
        cachedFallbackPressed = pressed
        cachedFallbackSpecial = isSpecial
        cachedFallbackAccent = isAccent

        val clarityAlphaBoost = when (clarityLevel) {
            0 -> 0
            2 -> 46
            else -> 22
        }

        val scale = tintScale.coerceIn(0.15f, 1f)
        fallbackFillPaint.color = when {
            isAccent -> Color.argb((155 + clarityAlphaBoost + if (pressed) 45 else 0).coerceAtMost(245), 72, 108, 247)
            isSpecial -> Color.argb((((20 + clarityAlphaBoost) * scale).toInt() + if (pressed) 58 else 0).coerceAtMost(215), 192, 212, 248)
            else -> Color.argb((((26 + clarityAlphaBoost) * scale).toInt() + if (pressed) 66 else 0).coerceAtMost(225), 255, 255, 255)
        }

        val specTop = if (specularEnabled) (if (pressed) 160 else 104) else 42
        fallbackSheenPaint.shader = LinearGradient(
            0f, 0f, 0f, h,
            intArrayOf(
                Color.argb(specTop, 255, 255, 255),
                Color.argb(12, 255, 255, 255),
                Color.argb(if (pressed) 64 else 42, 185, 225, 255)
            ),
            floatArrayOf(0f, 0.48f, 1f),
            Shader.TileMode.CLAMP
        )

        val borderTop = if (specularEnabled) (if (pressed) 245 else 188) else 115
        fallbackBorderPaint.shader = LinearGradient(
            0f, 0f, w, h,
            intArrayOf(
                Color.argb(borderTop, 255, 255, 255),
                Color.argb(52, 195, 222, 255),
                Color.argb(if (pressed) 180 else 128, 175, 205, 255)
            ),
            null,
            Shader.TileMode.CLAMP
        )

        fallbackInnerRimPaint.color = Color.argb(if (specularEnabled) 55 else 24, 210, 236, 255)
    }

    private fun drawFallbackGlass(canvas: Canvas) {
        val w = rectF.width().coerceAtLeast(1f)
        val h = rectF.height().coerceAtLeast(1f)
        val safeRadius = min(cornerRadiusPx, min(w, h) * 0.28f)
        ensureFallbackShaders(w, h)

        canvas.drawRoundRect(rectF, safeRadius, safeRadius, fallbackFillPaint)
        canvas.drawRoundRect(rectF, safeRadius, safeRadius, fallbackSheenPaint)
        canvas.drawRoundRect(innerStrokeRect, safeRadius, safeRadius, fallbackInnerRimPaint)
        canvas.drawRoundRect(rectF, safeRadius, safeRadius, fallbackBorderPaint)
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
