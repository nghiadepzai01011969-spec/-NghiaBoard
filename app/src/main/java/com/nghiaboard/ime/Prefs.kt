package com.nghiaboard.ime

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class ClipEntry(
    val text: String,
    val pinned: Boolean = false
)

object Prefs {
    private const val PREF_NAME = "nghiaboard_prefs_v6"
    private const val KEY_TELEX = "telex_enabled"
    private const val KEY_NUMBER_ROW = "show_number_row"
    private const val KEY_VIBRATE = "vibrate_enabled"
    private const val KEY_HUMAN_PASTE = "human_paste_enabled"
    private const val KEY_TYPING_SPEED = "typing_speed" // 0 = Nhanh, 1 = Vừa, 2 = Chậm

    // Gboard-like preferences
    private const val KEY_LONG_PRESS_SYMBOLS = "long_press_symbols"
    private const val KEY_KEY_POPUP = "key_popup_enabled"
    private const val KEY_DOUBLE_SPACE_PERIOD = "double_space_period"
    private const val KEY_KB_HEIGHT = "keyboard_height_level" // 0..4 (default 2 = Vừa)
    private const val KEY_ONE_HAND_MODE = "one_hand_mode"     // 0 = Tắt, 1 = Trái, 2 = Phải

    // Liquid Glass prefs
    private const val KEY_LIQUID_GLASS = "liquid_glass_enabled"
    private const val KEY_GLASS_BACKDROP = "glass_backdrop_style"
    private const val KEY_GLASS_CLARITY = "glass_clarity_level"
    private const val KEY_SPRING_BOUNCE = "spring_bounce_enabled"

    // Background image prefs
    private const val KEY_BG_ENABLED = "bg_enabled"
    private const val KEY_BG_DIM = "bg_dim_percent"
    private const val KEY_BG_KEY_ALPHA = "bg_key_alpha"
    private const val KEY_BG_VERSION = "bg_version"

    // Persistent data
    private const val KEY_CLIP_ENTRIES = "clip_entries_v5_json"
    private const val KEY_RECENT_EMOJIS = "recent_emojis_json"
    private const val KEY_SHORTCUTS = "text_shortcuts_json"
    private const val KEY_SHORTCUTS_INIT = "text_shortcuts_init"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun isTelexEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_TELEX, true)
    fun setTelexEnabled(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_TELEX, value).apply()
    }

    fun showNumberRow(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_NUMBER_ROW, true)
    fun setShowNumberRow(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_NUMBER_ROW, value).apply()
    }

    fun isVibrateEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_VIBRATE, true)
    fun setVibrateEnabled(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_VIBRATE, value).apply()
    }

    fun isHumanPasteEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_HUMAN_PASTE, true)
    fun setHumanPasteEnabled(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_HUMAN_PASTE, value).apply()
    }

    fun getTypingSpeed(ctx: Context): Int = prefs(ctx).getInt(KEY_TYPING_SPEED, 1).coerceIn(0, 2)
    fun setTypingSpeed(ctx: Context, speed: Int) {
        prefs(ctx).edit().putInt(KEY_TYPING_SPEED, speed.coerceIn(0, 2)).apply()
    }

    fun speedLabel(speed: Int): String = when (speed) {
        0 -> "Nhanh"
        2 -> "Chậm"
        else -> "Vừa"
    }

    // Gboard-like toggles
    fun isLongPressSymbolsEnabled(ctx: Context): Boolean =
        prefs(ctx).getBoolean(KEY_LONG_PRESS_SYMBOLS, true)

    fun setLongPressSymbolsEnabled(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_LONG_PRESS_SYMBOLS, value).apply()
    }

    fun isKeyPopupEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_KEY_POPUP, true)
    fun setKeyPopupEnabled(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_KEY_POPUP, value).apply()
    }

    fun isDoubleSpacePeriodEnabled(ctx: Context): Boolean =
        prefs(ctx).getBoolean(KEY_DOUBLE_SPACE_PERIOD, true)

    fun setDoubleSpacePeriodEnabled(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_DOUBLE_SPACE_PERIOD, value).apply()
    }

    fun getKeyboardHeightLevel(ctx: Context): Int =
        prefs(ctx).getInt(KEY_KB_HEIGHT, 2).coerceIn(0, 4)

    fun setKeyboardHeightLevel(ctx: Context, level: Int) {
        prefs(ctx).edit().putInt(KEY_KB_HEIGHT, level.coerceIn(0, 4)).apply()
    }

    fun heightLabel(level: Int): String = when (level) {
        0 -> "Rất thấp"
        1 -> "Thấp"
        3 -> "Cao"
        4 -> "Rất cao"
        else -> "Vừa"
    }

    fun keyRowHeightDp(level: Int): Int = when (level) {
        0 -> 38
        1 -> 42
        3 -> 50
        4 -> 54
        else -> 46
    }

    fun getOneHandMode(ctx: Context): Int = prefs(ctx).getInt(KEY_ONE_HAND_MODE, 0).coerceIn(0, 2)
    fun setOneHandMode(ctx: Context, mode: Int) {
        prefs(ctx).edit().putInt(KEY_ONE_HAND_MODE, mode.coerceIn(0, 2)).apply()
    }

    // Liquid Glass getters & setters
    fun isLiquidGlassEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_LIQUID_GLASS, true)
    fun setLiquidGlassEnabled(ctx: Context, enabled: Boolean) {
        prefs(ctx).edit()
            .putBoolean(KEY_LIQUID_GLASS, enabled)
            .putLong(KEY_BG_VERSION, System.currentTimeMillis())
            .apply()
    }

    fun getGlassBackdropStyle(ctx: Context): Int = prefs(ctx).getInt(KEY_GLASS_BACKDROP, 0).coerceIn(0, 4)
    fun setGlassBackdropStyle(ctx: Context, style: Int) {
        prefs(ctx).edit()
            .putInt(KEY_GLASS_BACKDROP, style.coerceIn(0, 4))
            .putLong(KEY_BG_VERSION, System.currentTimeMillis())
            .apply()
    }

    fun glassBackdropLabel(style: Int): String = when (style) {
        1 -> "Ocean Xanh"
        2 -> "Sunset Hồng"
        3 -> "Midnight Đen"
        4 -> "Xuyên thấu mờ"
        else -> "Ảnh nền / Aurora"
    }

    fun getGlassClarityLevel(ctx: Context): Int = prefs(ctx).getInt(KEY_GLASS_CLARITY, 1).coerceIn(0, 2)
    fun setGlassClarityLevel(ctx: Context, level: Int) {
        prefs(ctx).edit()
            .putInt(KEY_GLASS_CLARITY, level.coerceIn(0, 2))
            .putLong(KEY_BG_VERSION, System.currentTimeMillis())
            .apply()
    }

    fun glassClarityLabel(level: Int): String = when (level) {
        0 -> "Trong suốt"
        2 -> "Đậm rõ chữ"
        else -> "Kính mờ vừa"
    }

    fun isSpringBounceEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_SPRING_BOUNCE, true)
    fun setSpringBounceEnabled(ctx: Context, enabled: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_SPRING_BOUNCE, enabled).apply()
    }

    // Background files & config
    fun getRawBgFile(ctx: Context): File = File(ctx.filesDir, "keyboard_bg_raw.jpg")
    fun getCroppedBgFile(ctx: Context): File = File(ctx.filesDir, "keyboard_bg.jpg")

    fun isBgEnabled(ctx: Context): Boolean =
        prefs(ctx).getBoolean(KEY_BG_ENABLED, false) && getCroppedBgFile(ctx).exists()

    fun setBgEnabled(ctx: Context, enabled: Boolean) {
        prefs(ctx).edit()
            .putBoolean(KEY_BG_ENABLED, enabled)
            .putLong(KEY_BG_VERSION, System.currentTimeMillis())
            .apply()
    }

    fun getBgDimPercent(ctx: Context): Int = prefs(ctx).getInt(KEY_BG_DIM, 35).coerceIn(0, 85)
    fun setBgDimPercent(ctx: Context, percent: Int) {
        prefs(ctx).edit().putInt(KEY_BG_DIM, percent.coerceIn(0, 85)).apply()
    }

    fun getBgKeyAlphaPercent(ctx: Context): Int =
        prefs(ctx).getInt(KEY_BG_KEY_ALPHA, 50).coerceIn(0, 100)

    fun setBgKeyAlphaPercent(ctx: Context, percent: Int) {
        prefs(ctx).edit().putInt(KEY_BG_KEY_ALPHA, percent.coerceIn(0, 100)).apply()
    }

    fun getBgVersion(ctx: Context): Long = prefs(ctx).getLong(KEY_BG_VERSION, 0L)

    // Clipboard persistence (with Pin support + intact multi-line text)
    fun loadClipEntries(ctx: Context): MutableList<ClipEntry> {
        val raw = prefs(ctx).getString(KEY_CLIP_ENTRIES, null) ?: return mutableListOf()
        val list = mutableListOf<ClipEntry>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val text = obj.optString("text", "")
                val pinned = obj.optBoolean("pinned", false)
                if (text.isNotEmpty()) list.add(ClipEntry(text, pinned))
            }
        } catch (_: Exception) {
        }
        return list
    }

    fun saveClipEntries(ctx: Context, entries: List<ClipEntry>) {
        val arr = JSONArray()
        for (e in entries) {
            val obj = JSONObject()
            obj.put("text", e.text)
            obj.put("pinned", e.pinned)
            arr.put(obj)
        }
        prefs(ctx).edit().putString(KEY_CLIP_ENTRIES, arr.toString()).apply()
    }

    // Recent emojis
    fun loadRecentEmojis(ctx: Context): MutableList<String> {
        val raw = prefs(ctx).getString(KEY_RECENT_EMOJIS, null) ?: return mutableListOf()
        val list = mutableListOf<String>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val s = arr.optString(i, "")
                if (s.isNotEmpty()) list.add(s)
            }
        } catch (_: Exception) {
        }
        return list
    }

    fun saveRecentEmojis(ctx: Context, emojis: List<String>) {
        val arr = JSONArray()
        for (e in emojis.take(24)) arr.put(e)
        prefs(ctx).edit().putString(KEY_RECENT_EMOJIS, arr.toString()).apply()
    }

    // Personal dictionary / text shortcuts
    fun loadShortcuts(ctx: Context): LinkedHashMap<String, String> {
        val p = prefs(ctx)
        if (!p.getBoolean(KEY_SHORTCUTS_INIT, false)) {
            val defaults = linkedMapOf(
                "ko" to "không",
                "dc" to "được",
                "đc" to "được",
                "ntn" to "như thế nào",
                "mn" to "mọi người",
                "ib" to "nhắn tin",
                "ok" to "oke nha"
            )
            saveShortcuts(ctx, defaults)
            p.edit().putBoolean(KEY_SHORTCUTS_INIT, true).apply()
            return defaults
        }
        val map = LinkedHashMap<String, String>()
        val raw = p.getString(KEY_SHORTCUTS, null) ?: return map
        try {
            val obj = JSONObject(raw)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optString(k, "")
                if (k.isNotBlank() && v.isNotBlank()) map[k.lowercase()] = v
            }
        } catch (_: Exception) {
        }
        return map
    }

    fun saveShortcuts(ctx: Context, shortcuts: Map<String, String>) {
        val obj = JSONObject()
        for ((k, v) in shortcuts) {
            if (k.isNotBlank() && v.isNotBlank()) {
                obj.put(k.trim().lowercase(), v.trim())
            }
        }
        prefs(ctx).edit()
            .putString(KEY_SHORTCUTS, obj.toString())
            .putBoolean(KEY_SHORTCUTS_INIT, true)
            .apply()
    }
}
