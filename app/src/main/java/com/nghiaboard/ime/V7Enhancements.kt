package com.nghiaboard.ime

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.text.InputType
import android.view.inputmethod.EditorInfo
import androidx.core.view.inputmethod.EditorInfoCompat
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream
import java.text.Normalizer

/**
 * Additive v7.1 preferences stored in a separate SharedPreferences file so Prefs.kt stays 100% untouched.
 */
object V7ExtraPrefs {
    private const val PREF_NAME = "nghiaboard_v7_extras"
    private const val KEY_GLASS_REFRACTION = "glass_refraction_level" // 0=Nhẹ, 1=Vừa, 2=Thấu kính sâu
    private const val KEY_GLASS_SPECULAR = "glass_specular_enabled"
    private const val KEY_LOW_LATENCY = "low_latency_typing"
    private const val KEY_PINNED_MEDIA_IDS = "pinned_media_ids_json"
    private const val KEY_IMAGE_FILTER = "clip_image_filter" // 0=Tất cả, 1=Ảnh chụp MH, 2=Đã ghim
    private const val KEY_EXTRA_THEME_VER = "extra_theme_version"

    private fun p(ctx: Context) = ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun getGlassRefractionLevel(ctx: Context): Int = p(ctx).getInt(KEY_GLASS_REFRACTION, 1).coerceIn(0, 2)
    fun setGlassRefractionLevel(ctx: Context, level: Int) {
        p(ctx).edit()
            .putInt(KEY_GLASS_REFRACTION, level.coerceIn(0, 2))
            .putLong(KEY_EXTRA_THEME_VER, System.currentTimeMillis())
            .apply()
    }

    fun glassRefractionLabel(level: Int): String = when (level) {
        0 -> "Khúc xạ nhẹ"
        2 -> "Thấu kính sâu"
        else -> "Khúc xạ vừa"
    }

    fun isGlassSpecularEnabled(ctx: Context): Boolean = p(ctx).getBoolean(KEY_GLASS_SPECULAR, true)
    fun setGlassSpecularEnabled(ctx: Context, enabled: Boolean) {
        p(ctx).edit()
            .putBoolean(KEY_GLASS_SPECULAR, enabled)
            .putLong(KEY_EXTRA_THEME_VER, System.currentTimeMillis())
            .apply()
    }

    fun getExtraThemeVersion(ctx: Context): Long = p(ctx).getLong(KEY_EXTRA_THEME_VER, 0L)

    fun isLowLatencyEnabled(ctx: Context): Boolean = p(ctx).getBoolean(KEY_LOW_LATENCY, true)
    fun setLowLatencyEnabled(ctx: Context, enabled: Boolean) {
        p(ctx).edit().putBoolean(KEY_LOW_LATENCY, enabled).apply()
    }

    fun getImageFilterMode(ctx: Context): Int = p(ctx).getInt(KEY_IMAGE_FILTER, 0).coerceIn(0, 2)
    fun setImageFilterMode(ctx: Context, mode: Int) {
        p(ctx).edit().putInt(KEY_IMAGE_FILTER, mode.coerceIn(0, 2)).apply()
    }

    fun getPinnedMediaIds(ctx: Context): LinkedHashSet<Long> {
        val raw = p(ctx).getString(KEY_PINNED_MEDIA_IDS, null) ?: return LinkedHashSet()
        val set = LinkedHashSet<Long>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val id = arr.optLong(i, -1L)
                if (id >= 0L) set.add(id)
            }
        } catch (_: Exception) {
        }
        return set
    }

    fun togglePinnedMediaId(ctx: Context, mediaId: Long): Boolean {
        val set = getPinnedMediaIds(ctx)
        val nowPinned = if (set.contains(mediaId)) {
            set.remove(mediaId)
            false
        } else {
            val ordered = LinkedHashSet<Long>()
            ordered.add(mediaId)
            ordered.addAll(set.take(35))
            set.clear()
            set.addAll(ordered)
            true
        }
        val arr = JSONArray()
        for (id in set) arr.put(id)
        p(ctx).edit().putString(KEY_PINNED_MEDIA_IDS, arr.toString()).apply()
        return nowPinned
    }
}

data class CommitContentCompatInfo(
    val isSupported: Boolean,
    val packageName: String,
    val appDisplayName: String,
    val acceptedMimes: List<String>,
    val supportsPng: Boolean,
    val supportsJpeg: Boolean,
    val supportsGif: Boolean,
    val supportsWebp: Boolean,
    val badgeText: String
)

/**
 * Pure diagnostics & background media prep companion for MediaAndStickerHelper
 * (keeps MediaAndStickerHelper.kt 100% intact).
 */
object V7MediaCompat {

    fun inspect(editorInfo: EditorInfo?): CommitContentCompatInfo {
        val pkg = editorInfo?.packageName.orEmpty()
        val mimes = if (editorInfo != null) {
            EditorInfoCompat.getContentMimeTypes(editorInfo).filter { it.isNotBlank() }
        } else {
            emptyList()
        }
        return evaluateMimeTypes(pkg, mimes)
    }

    fun evaluateMimeTypes(packageName: String, rawMimes: List<String>): CommitContentCompatInfo {
        val mimes = rawMimes.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct()
        val wildcard = mimes.any { it == "*/*" || it == "image/*" }
        val png = wildcard || mimes.any { it == "image/png" }
        val jpeg = wildcard || mimes.any { it == "image/jpeg" || it == "image/jpg" }
        val gif = wildcard || mimes.any { it == "image/gif" }
        val webp = wildcard || mimes.any { it == "image/webp" }
        val supported = png || jpeg || webp || gif

        val appLabel = friendlyChatAppName(packageName)
        val badge = when {
            supported -> {
                val fmt = when {
                    wildcard -> "image/*"
                    else -> buildList {
                        if (png) add("PNG")
                        if (jpeg) add("JPG")
                        if (webp) add("WEBP")
                        if (gif) add("GIF")
                    }.joinToString("/")
                }
                "✓ $appLabel nhận ảnh trực tiếp ($fmt)"
            }
            packageName.isBlank() -> "Mở ô chat để kiểm tra commitContent"
            else -> "⚠ $appLabel không nhận commitContent • tự Copy ảnh"
        }

        return CommitContentCompatInfo(
            isSupported = supported,
            packageName = packageName,
            appDisplayName = appLabel,
            acceptedMimes = mimes,
            supportsPng = png,
            supportsJpeg = jpeg,
            supportsGif = gif,
            supportsWebp = webp,
            badgeText = badge
        )
    }

    fun friendlyChatAppName(pkg: String): String = when {
        pkg.contains("zing.zalo") -> "Zalo"
        pkg.contains("facebook.orca") -> "Messenger"
        pkg.contains("telegram") -> "Telegram"
        pkg.contains("whatsapp") -> "WhatsApp"
        pkg.contains("discord") -> "Discord"
        pkg.contains("instagram") -> "Instagram"
        pkg.contains("viber") -> "Viber"
        pkg.contains("mms") || pkg.contains("messaging") -> "Tin nhắn"
        pkg.contains("nghiaboard") -> "Ô test NghiaBoard"
        pkg.isNotBlank() -> pkg.substringAfterLast('.')
        else -> "App hiện tại"
    }

    /**
     * Filters and sorts recent media items with pinned screenshots/photos boosted to the top.
     */
    fun filterAndSortMedia(
        items: List<RecentMediaItem>,
        pinnedIds: Set<Long>,
        filterMode: Int
    ): List<RecentMediaItem> = filterAndSortByMeta(
        items = items,
        pinnedIds = pinnedIds,
        filterMode = filterMode,
        idOf = { it.id },
        isScreenshotOf = { it.isScreenshot },
        dateOf = { it.dateAddedSec }
    )

    fun <T> filterAndSortByMeta(
        items: List<T>,
        pinnedIds: Set<Long>,
        filterMode: Int,
        idOf: (T) -> Long,
        isScreenshotOf: (T) -> Boolean,
        dateOf: (T) -> Long
    ): List<T> {
        val filtered = when (filterMode) {
            1 -> items.filter(isScreenshotOf)
            2 -> items.filter { pinnedIds.contains(idOf(it)) }
            else -> items
        }
        return filtered.sortedWith(
            compareByDescending<T> { pinnedIds.contains(idOf(it)) }
                .thenByDescending(dateOf)
        )
    }

    /**
     * Decodes and writes a shareable PNG into cacheDir/ime_media (covered by res/xml/file_paths.xml)
     * so NghiaBoardService can perform disk I/O off the UI thread before calling commitImageToEditor on main thread.
     */
    fun prepareGalleryShareFileBackground(ctx: Context, galleryUri: Uri): File? {
        return try {
            val dir = File(ctx.cacheDir, "ime_media").apply { mkdirs() }
            dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(15)?.forEach { it.delete() }
            val outFile = File(dir, "share_${System.currentTimeMillis()}.png")
            val bmp = MediaAndStickerHelper.loadThumbnail(ctx, galleryUri, 1280) ?: return null
            FileOutputStream(outFile).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            bmp.recycle()
            outFile
        } catch (_: Exception) {
            null
        }
    }

    fun matchesLanguageQuery(lang: LanguageSpec, rawQuery: String): Boolean {
        val q = foldVi(rawQuery)
        if (q.isEmpty()) return true
        return foldVi(lang.displayName).contains(q) ||
            lang.code.lowercase().contains(q) ||
            lang.shortLabel.lowercase().contains(q) ||
            lang.id.lowercase().contains(q) ||
            lang.layout.name.lowercase().contains(q)
    }

    private fun foldVi(s: String): String {
        val norm = Normalizer.normalize(s.trim().lowercase(), Normalizer.Form.NFD)
        return norm.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "").replace('đ', 'd')
    }
}

/**
 * Pure helpers for reliable Backspace & composing synchronization across EditText, WebView,
 * Jetpack Compose, chat apps, password fields and raw/remote inputs.
 */
object V7InputHelper {

    fun shouldBypassComposing(inputType: Int): Boolean {
        if (inputType == InputType.TYPE_NULL) return true
        val cls = inputType and InputType.TYPE_MASK_CLASS
        val variation = inputType and InputType.TYPE_MASK_VARIATION
        if (cls == InputType.TYPE_CLASS_TEXT) {
            if (variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            ) {
                return true
            }
        }
        if (cls == InputType.TYPE_CLASS_NUMBER && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD) {
            return true
        }
        return false
    }

    fun dropLastCodePoint(text: String): String {
        if (text.isEmpty()) return ""
        val cut = Character.offsetByCodePoints(text, text.length, -1)
        return text.substring(0, cut)
    }

    fun isComposingInSync(composing: String, textBeforeCursor: String?): Boolean {
        return composing.isNotEmpty() && textBeforeCursor != null && textBeforeCursor.endsWith(composing)
    }
}
