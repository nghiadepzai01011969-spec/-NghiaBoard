package com.nghiaboard.ime

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.media.ExifInterface
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

object BgImageHelper {

    fun importPickedImage(ctx: Context, uri: Uri): Boolean {
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, boundsOpts)
            }
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return false

            var sample = 1
            val maxDim = 2048
            while (boundsOpts.outWidth / sample > maxDim || boundsOpts.outHeight / sample > maxDim) {
                sample *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            var bitmap = ctx.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return false

            val rotation = readExifRotation(ctx, uri)
            if (rotation != 0) {
                val m = Matrix().apply { postRotate(rotation.toFloat()) }
                val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, true)
                if (rotated != bitmap) {
                    bitmap.recycle()
                    bitmap = rotated
                }
            }

            saveBitmapJpeg(bitmap, Prefs.getRawBgFile(ctx), 92)
            bitmap.recycle()
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun readExifRotation(ctx: Context, uri: Uri): Int {
        return try {
            ctx.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } ?: 0
        } catch (_: Exception) {
            0
        }
    }

    fun saveBitmapJpeg(bitmap: Bitmap, dest: File, quality: Int = 92) {
        FileOutputStream(dest).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        }
    }

    fun loadBitmapSafe(file: File, maxDim: Int = 1600): Bitmap? {
        if (!file.exists()) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        } catch (_: Exception) {
            null
        }
    }

    fun deleteAllBgFiles(ctx: Context) {
        try {
            Prefs.getRawBgFile(ctx).delete()
            Prefs.getCroppedBgFile(ctx).delete()
        } catch (_: Exception) {
        }
        Prefs.setBgEnabled(ctx, false)
    }
}

class KeyboardBgDrawable(
    private val bitmap: Bitmap,
    private val dimPercent: Int
) : Drawable() {

    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val dimPaint = Paint().apply {
        color = Color.argb(((dimPercent.coerceIn(0, 85) / 100f) * 255f).toInt(), 0, 0, 0)
    }
    private val drawMatrix = Matrix()

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        updateMatrix(bounds)
    }

    private fun updateMatrix(bounds: Rect) {
        val bw = bitmap.width.toFloat()
        val bh = bitmap.height.toFloat()
        val vw = bounds.width().toFloat()
        val vh = bounds.height().toFloat()
        if (bw <= 0f || bh <= 0f || vw <= 0f || vh <= 0f) return

        val scale = max(vw / bw, vh / bh)
        val dx = (vw - bw * scale) * 0.5f + bounds.left
        val dy = (vh - bh * scale) * 0.5f + bounds.top
        drawMatrix.reset()
        drawMatrix.postScale(scale, scale)
        drawMatrix.postTranslate(dx, dy)
    }

    override fun draw(canvas: Canvas) {
        if (bitmap.isRecycled) return
        if (drawMatrix.isIdentity) updateMatrix(bounds)
        val save = canvas.save()
        canvas.clipRect(bounds)
        canvas.drawBitmap(bitmap, drawMatrix, bmpPaint)
        if (dimPercent > 0) {
            canvas.drawRect(bounds, dimPaint)
        }
        canvas.restoreToCount(save)
    }

    override fun setAlpha(alpha: Int) {
        bmpPaint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        bmpPaint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE
}
