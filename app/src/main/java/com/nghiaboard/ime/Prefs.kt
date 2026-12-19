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
    private const val PREF_NAME = "nghiaboard_prefs_v7"

    // Languages
    private const val KEY_ENABLED_LANGS = "enabled_langs_json"
    private const val KEY_ACTIVE_LANG_ID = "active_lang_id"

    // Preferences (Gboard-style)
    private const val KEY_NUMBER_ROW = "show_number_row"
    private const val KEY_SHOW_EMOJI_KEY = "show_emoji_key"
    private const val KEY_SHOW_LANG_KEY = "show_lang_key"
    private const val KEY_SHOW_COMMA_KEY = "show_comma_key"
    private const val KEY_SHOW_PERIOD_KEY = "show_period_key"
    private const val KEY_SHOW_MIC_KEY = "show_mic_key"
    private const val KEY_ONE_HAND_MODE = "one_hand_mode"          // 0=Off, 1=Left, 2=Right
    private const val KEY_KB_HEIGHT = "keyboard_height_level"      // 0..4 (default 2)
    private const val KEY_FONT_SCALE = "key_font_scale_level"      // 0=Nhỏ, 1=Vừa, 2=Lớn, 3=Rất lớn
    private const val KEY_KEY_BORDERS = "key_borders_enabled"
    private const val KEY_VIBRATE = "vibrate_enabled"
    private const val KEY_VIBRATE_MS = "vibrate_strength_ms"       // 5..40
    private const val KEY_SOUND = "sound_enabled"
    private const val KEY_KEY_POPUP = "key_popup_enabled"
    private const val KEY_LONG_PRESS_SYMBOLS = "long_press_symbols"
    private const val KEY_DOUBLE_SPACE_PERIOD = "double_space_period"
    private const val KEY_AUTO_SPACE_PUNCT = "auto_space_punct"

    // Floating & Resize
    private const val KEY_FLOATING_MODE = "floating_mode"
    private const val KEY_FLOAT_WIDTH_PCT = "float_width_pct"      // 65..100
    private const val KEY_FLOAT_OFFSET_X = "float_offset_x"        // -100..100 (percent of free space)
    private const val KEY_FLOAT_BOTTOM_DP = "float_bottom_dp"      // 0..260

    // Theme & Liquid Glass
    private const val KEY_LIQUID_GLASS = "liquid_glass_enabled"
    private const val KEY_THEME_PRESET = "theme_preset"            // 0=Tối Gboard, 1=Sáng Gboard, 2=Material Xanh, 3=Hồng Pastel, 4=Đen AMOLED
    private const val KEY_GLASS_BACKDROP = "glass_backdrop_style"  // 0=Ảnh/Aurora, 1=Ocean, 2=Sunset, 3=Midnight, 4=Xuyên thấu mờ
    private const val KEY_GLASS_CLARITY = "glass_clarity_level"    // 0..2
    private const val KEY_SPRING_BOUNCE = "spring_bounce_enabled"
    private const val KEY_BG_ENABLED = "bg_enabled"
    private const val KEY_BG_DIM = "bg_dim_percent"
    private const val KEY_BG_KEY_ALPHA = "bg_key_alpha"
    private const val KEY_BG_VERSION = "bg_version"

    // Text Correction & Suggestions
    private const val KEY_SUGGESTION_STRIP = "suggestion_strip_enabled"
    private const val KEY_AUTO_CORRECT = "auto_correct_enabled"
    private const val KEY_AUTO_CAP = "auto_cap_enabled"
    private const val KEY_SPELL_CHECK = "spell_check_enabled"
    private const val KEY_GRAMMAR_CHECK = "grammar_check_enabled"
    private const val KEY_BLOCK_OFFENSIVE = "block_offensive_words"
    private const val KEY_NEXT_WORD_SUGGEST = "next_word_suggest"
    private const val KEY_CONTACT_SUGGEST = "contact_suggest"
    private const val KEY_SMART_REPLY = "smart_reply_enabled"
    private const val KEY_SHORTHAND_AUTO = "shorthand_auto_replace"

    // Glide Typing & Gestures
    private const val KEY_GLIDE_TYPING = "glide_typing_enabled"
    private const val KEY_GLIDE_TRAIL = "glide_trail_enabled"
    private const val KEY_GESTURE_DELETE = "gesture_delete_enabled"
    private const val KEY_GESTURE_CURSOR = "gesture_cursor_enabled"

    // Emoji, Stickers & GIF
    private const val KEY_EMOJI_FAST_BAR = "emoji_fast_bar"
    private const val KEY_EMOJI_ON_SYMBOL = "emoji_on_symbol"
    private const val KEY_EMOJI_SIZE = "emoji_size_level"          // 0=Nhỏ, 1=Vừa, 2=Lớn

    // Clipboard & Media
    private const val KEY_CLIPBOARD_ENABLED = "clipboard_enabled"
    private const val KEY_CLIP_SUGGEST_BAR = "clip_suggest_bar"
    private const val KEY_CLIP_EXTRACT_ENTITIES = "clip_extract_entities"
    private const val KEY_CLIP_SAVE_SCREENSHOTS = "clip_save_screenshots"
    private const val KEY_HUMAN_PASTE = "human_paste_enabled"
    private const val KEY_TYPING_SPEED = "typing_speed"
    private const val KEY_LAST_SUGGESTED_MEDIA_ID = "last_suggested_media_id"

    // Persistent Collections
    private const val KEY_CLIP_ENTRIES = "clip_entries_v7_json"
    private const val KEY_RECENT_EMOJIS = "recent_emojis_json"
    private const val KEY_SHORTCUTS = "text_shortcuts_v7_json"
    private const val KEY_SHORTCUTS_INIT = "text_shortcuts_v7_init"
    private const val KEY_LEARNED_WORDS = "learned_words_json"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    // ---- Languages ----
    fun getEnabledLanguageIds(ctx: Context): MutableList<String> {
        val raw = prefs(ctx).getString(KEY_ENABLED_LANGS, null)
        if (raw == null) {
            return mutableListOf("vi_telex", "en_us", "vi_vni_pc", "abcd_vn")
        }
        val list = mutableListOf<String>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val id = arr.optString(i, "")
                if (id.isNotEmpty()) list.add(id)
            }
        } catch (_: Exception) {
        }
        if (list.isEmpty()) list.add("vi_telex")
        return list
    }

    fun setEnabledLanguageIds(ctx: Context, ids: List<String>) {
        val safe = if (ids.isEmpty()) listOf("vi_telex") else ids.distinct()
        val arr = JSONArray()
        safe.forEach { arr.put(it) }
        prefs(ctx).edit().putString(KEY_ENABLED_LANGS, arr.toString()).apply()
        if (!safe.contains(getActiveLanguageId(ctx))) {
            setActiveLanguageId(ctx, safe.first())
        }
    }

    fun getActiveLanguageId(ctx: Context): String =
        prefs(ctx).getString(KEY_ACTIVE_LANG_ID, "vi_telex") ?: "vi_telex"

    fun setActiveLanguageId(ctx: Context, id: String) {
        prefs(ctx).edit().putString(KEY_ACTIVE_LANG_ID, id).apply()
    }

    // ---- Preferences ----
    fun showNumberRow(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_NUMBER_ROW, true)
    fun setShowNumberRow(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_NUMBER_ROW, v).apply()

    fun showEmojiKey(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_SHOW_EMOJI_KEY, true)
    fun setShowEmojiKey(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_SHOW_EMOJI_KEY, v).apply()

    fun showLangKey(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_SHOW_LANG_KEY, true)
    fun setShowLangKey(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_SHOW_LANG_KEY, v).apply()

    fun showCommaKey(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_SHOW_COMMA_KEY, true)
    fun setShowCommaKey(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_SHOW_COMMA_KEY, v).apply()

    fun showPeriodKey(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_SHOW_PERIOD_KEY, true)
    fun setShowPeriodKey(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_SHOW_PERIOD_KEY, v).apply()

    fun showMicKey(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_SHOW_MIC_KEY, true)
    fun setShowMicKey(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_SHOW_MIC_KEY, v).apply()

    fun getOneHandMode(ctx: Context): Int = prefs(ctx).getInt(KEY_ONE_HAND_MODE, 0).coerceIn(0, 2)
    fun setOneHandMode(ctx: Context, m: Int) = prefs(ctx).edit().putInt(KEY_ONE_HAND_MODE, m.coerceIn(0, 2)).apply()

    fun getKeyboardHeightLevel(ctx: Context): Int = prefs(ctx).getInt(KEY_KB_HEIGHT, 2).coerceIn(0, 4)
    fun setKeyboardHeightLevel(ctx: Context, lvl: Int) = prefs(ctx).edit().putInt(KEY_KB_HEIGHT, lvl.coerceIn(0, 4)).apply()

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
        4 -> 55
        else -> 46
    }

    fun getFontScaleLevel(ctx: Context): Int = prefs(ctx).getInt(KEY_FONT_SCALE, 1).coerceIn(0, 3)
    fun setFontScaleLevel(ctx: Context, lvl: Int) = prefs(ctx).edit().putInt(KEY_FONT_SCALE, lvl.coerceIn(0, 3)).apply()

    fun fontScaleLabel(level: Int): String = when (level) {
        0 -> "Nhỏ"
        2 -> "Lớn"
        3 -> "Rất lớn"
        else -> "Vừa"
    }

    fun fontDeltaSp(level: Int): Float = when (level) {
        0 -> -2f
        2 -> 2.5f
        3 -> 5f
        else -> 0f
    }

    fun showKeyBorders(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_KEY_BORDERS, true)
    fun setShowKeyBorders(ctx: Context, v: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_KEY_BORDERS, v).putLong(KEY_BG_VERSION, System.currentTimeMillis()).apply()
    }

    fun isVibrateEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_VIBRATE, true)
    fun setVibrateEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_VIBRATE, v).apply()

    fun getVibrateMs(ctx: Context): Int = prefs(ctx).getInt(KEY_VIBRATE_MS, 12).coerceIn(5, 40)
    fun setVibrateMs(ctx: Context, ms: Int) = prefs(ctx).edit().putInt(KEY_VIBRATE_MS, ms.coerceIn(5, 40)).apply()

    fun isSoundEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_SOUND, false)
    fun setSoundEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_SOUND, v).apply()

    fun isKeyPopupEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_KEY_POPUP, true)
    fun setKeyPopupEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_KEY_POPUP, v).apply()

    fun isLongPressSymbolsEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_LONG_PRESS_SYMBOLS, true)
    fun setLongPressSymbolsEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_LONG_PRESS_SYMBOLS, v).apply()

    fun isDoubleSpacePeriodEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_DOUBLE_SPACE_PERIOD, true)
    fun setDoubleSpacePeriodEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_DOUBLE_SPACE_PERIOD, v).apply()

    fun isAutoSpaceAfterPunctEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_AUTO_SPACE_PUNCT, false)
    fun setAutoSpaceAfterPunctEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_AUTO_SPACE_PUNCT, v).apply()

    // ---- Floating & Resize ----
    fun isFloatingMode(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_FLOATING_MODE, false)
    fun setFloatingMode(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_FLOATING_MODE, v).apply()

    fun getFloatWidthPct(ctx: Context): Int = prefs(ctx).getInt(KEY_FLOAT_WIDTH_PCT, 84).coerceIn(65, 100)
    fun setFloatWidthPct(ctx: Context, pct: Int) = prefs(ctx).edit().putInt(KEY_FLOAT_WIDTH_PCT, pct.coerceIn(65, 100)).apply()

    fun getFloatOffsetX(ctx: Context): Int = prefs(ctx).getInt(KEY_FLOAT_OFFSET_X, 0).coerceIn(-100, 100)
    fun setFloatOffsetX(ctx: Context, off: Int) = prefs(ctx).edit().putInt(KEY_FLOAT_OFFSET_X, off.coerceIn(-100, 100)).apply()

    fun getFloatBottomDp(ctx: Context): Int = prefs(ctx).getInt(KEY_FLOAT_BOTTOM_DP, 36).coerceIn(0, 260)
    fun setFloatBottomDp(ctx: Context, dpVal: Int) = prefs(ctx).edit().putInt(KEY_FLOAT_BOTTOM_DP, dpVal.coerceIn(0, 260)).apply()

    fun resetSizeAndFloatingToDefault(ctx: Context) {
        prefs(ctx).edit()
            .putBoolean(KEY_FLOATING_MODE, false)
            .putInt(KEY_FLOAT_WIDTH_PCT, 84)
            .putInt(KEY_FLOAT_OFFSET_X, 0)
            .putInt(KEY_FLOAT_BOTTOM_DP, 36)
            .putInt(KEY_ONE_HAND_MODE, 0)
            .putInt(KEY_KB_HEIGHT, 2)
            .putInt(KEY_FONT_SCALE, 1)
            .apply()
    }

    // ---- Theme & Liquid Glass ----
    fun isLiquidGlassEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_LIQUID_GLASS, true)
    fun setLiquidGlassEnabled(ctx: Context, enabled: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_LIQUID_GLASS, enabled).putLong(KEY_BG_VERSION, System.currentTimeMillis()).apply()
    }

    fun getThemePreset(ctx: Context): Int = prefs(ctx).getInt(KEY_THEME_PRESET, 0).coerceIn(0, 4)
    fun setThemePreset(ctx: Context, preset: Int) {
        prefs(ctx).edit().putInt(KEY_THEME_PRESET, preset.coerceIn(0, 4)).putLong(KEY_BG_VERSION, System.currentTimeMillis()).apply()
    }

    fun themePresetLabel(preset: Int): String = when (preset) {
        1 -> "Sáng Gboard"
        2 -> "Material Xanh"
        3 -> "Hồng Pastel"
        4 -> "Đen AMOLED"
        else -> "Tối Gboard"
    }

    fun getGlassBackdropStyle(ctx: Context): Int = prefs(ctx).getInt(KEY_GLASS_BACKDROP, 0).coerceIn(0, 4)
    fun setGlassBackdropStyle(ctx: Context, style: Int) {
        prefs(ctx).edit().putInt(KEY_GLASS_BACKDROP, style.coerceIn(0, 4)).putLong(KEY_BG_VERSION, System.currentTimeMillis()).apply()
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
        prefs(ctx).edit().putInt(KEY_GLASS_CLARITY, level.coerceIn(0, 2)).putLong(KEY_BG_VERSION, System.currentTimeMillis()).apply()
    }

    fun glassClarityLabel(level: Int): String = when (level) {
        0 -> "Trong suốt"
        2 -> "Đậm rõ chữ"
        else -> "Kính mờ vừa"
    }

    fun isSpringBounceEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_SPRING_BOUNCE, true)
    fun setSpringBounceEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_SPRING_BOUNCE, v).apply()

    fun getRawBgFile(ctx: Context): File = File(ctx.filesDir, "keyboard_bg_raw.jpg")
    fun getCroppedBgFile(ctx: Context): File = File(ctx.filesDir, "keyboard_bg.jpg")

    fun isBgEnabled(ctx: Context): Boolean =
        prefs(ctx).getBoolean(KEY_BG_ENABLED, false) && getCroppedBgFile(ctx).exists()

    fun setBgEnabled(ctx: Context, enabled: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_BG_ENABLED, enabled).putLong(KEY_BG_VERSION, System.currentTimeMillis()).apply()
    }

    fun getBgDimPercent(ctx: Context): Int = prefs(ctx).getInt(KEY_BG_DIM, 35).coerceIn(0, 85)
    fun setBgDimPercent(ctx: Context, p: Int) = prefs(ctx).edit().putInt(KEY_BG_DIM, p.coerceIn(0, 85)).apply()

    fun getBgKeyAlphaPercent(ctx: Context): Int = prefs(ctx).getInt(KEY_BG_KEY_ALPHA, 50).coerceIn(0, 100)
    fun setBgKeyAlphaPercent(ctx: Context, p: Int) = prefs(ctx).edit().putInt(KEY_BG_KEY_ALPHA, p.coerceIn(0, 100)).apply()

    fun getBgVersion(ctx: Context): Long = prefs(ctx).getLong(KEY_BG_VERSION, 0L)

    // ---- Text Correction & Suggestions ----
    fun isSuggestionStripEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_SUGGESTION_STRIP, true)
    fun setSuggestionStripEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_SUGGESTION_STRIP, v).apply()

    fun isAutoCorrectEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_AUTO_CORRECT, true)
    fun setAutoCorrectEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_AUTO_CORRECT, v).apply()

    fun isAutoCapEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_AUTO_CAP, true)
    fun setAutoCapEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_AUTO_CAP, v).apply()

    fun isSpellCheckEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_SPELL_CHECK, true)
    fun setSpellCheckEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_SPELL_CHECK, v).apply()

    fun isGrammarCheckEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_GRAMMAR_CHECK, true)
    fun setGrammarCheckEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_GRAMMAR_CHECK, v).apply()

    fun isBlockOffensiveEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_BLOCK_OFFENSIVE, true)
    fun setBlockOffensiveEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_BLOCK_OFFENSIVE, v).apply()

    fun isNextWordSuggestEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_NEXT_WORD_SUGGEST, true)
    fun setNextWordSuggestEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_NEXT_WORD_SUGGEST, v).apply()

    fun isContactSuggestEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_CONTACT_SUGGEST, false)
    fun setContactSuggestEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_CONTACT_SUGGEST, v).apply()

    fun isSmartReplyEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_SMART_REPLY, true)
    fun setSmartReplyEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_SMART_REPLY, v).apply()

    fun isShorthandAutoReplace(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_SHORTHAND_AUTO, false)
    fun setShorthandAutoReplace(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_SHORTHAND_AUTO, v).apply()

    // ---- Glide Typing & Gestures ----
    fun isGlideTypingEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_GLIDE_TYPING, true)
    fun setGlideTypingEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_GLIDE_TYPING, v).apply()

    fun isGlideTrailEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_GLIDE_TRAIL, true)
    fun setGlideTrailEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_GLIDE_TRAIL, v).apply()

    fun isGestureDeleteEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_GESTURE_DELETE, true)
    fun setGestureDeleteEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_GESTURE_DELETE, v).apply()

    fun isGestureCursorEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_GESTURE_CURSOR, true)
    fun setGestureCursorEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_GESTURE_CURSOR, v).apply()

    // ---- Emoji & Stickers ----
    fun isEmojiFastBarEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_EMOJI_FAST_BAR, false)
    fun setEmojiFastBarEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_EMOJI_FAST_BAR, v).apply()

    fun isEmojiOnSymbolEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_EMOJI_ON_SYMBOL, true)
    fun setEmojiOnSymbolEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_EMOJI_ON_SYMBOL, v).apply()

    fun getEmojiSizeLevel(ctx: Context): Int = prefs(ctx).getInt(KEY_EMOJI_SIZE, 1).coerceIn(0, 2)
    fun setEmojiSizeLevel(ctx: Context, lvl: Int) = prefs(ctx).edit().putInt(KEY_EMOJI_SIZE, lvl.coerceIn(0, 2)).apply()

    fun emojiSizeLabel(level: Int): String = when (level) {
        0 -> "Nhỏ"
        2 -> "Lớn"
        else -> "Vừa"
    }

    // ---- Clipboard & Media ----
    fun isClipboardEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_CLIPBOARD_ENABLED, true)
    fun setClipboardEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_CLIPBOARD_ENABLED, v).apply()

    fun isClipSuggestBarEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_CLIP_SUGGEST_BAR, true)
    fun setClipSuggestBarEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_CLIP_SUGGEST_BAR, v).apply()

    fun isClipExtractEntitiesEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_CLIP_EXTRACT_ENTITIES, true)
    fun setClipExtractEntitiesEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_CLIP_EXTRACT_ENTITIES, v).apply()

    fun isClipSaveScreenshotsEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_CLIP_SAVE_SCREENSHOTS, true)
    fun setClipSaveScreenshotsEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_CLIP_SAVE_SCREENSHOTS, v).apply()

    fun isHumanPasteEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_HUMAN_PASTE, true)
    fun setHumanPasteEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_HUMAN_PASTE, v).apply()

    fun getTypingSpeed(ctx: Context): Int = prefs(ctx).getInt(KEY_TYPING_SPEED, 1).coerceIn(0, 2)
    fun setTypingSpeed(ctx: Context, s: Int) = prefs(ctx).edit().putInt(KEY_TYPING_SPEED, s.coerceIn(0, 2)).apply()

    fun speedLabel(speed: Int): String = when (speed) {
        0 -> "Nhanh"
        2 -> "Chậm"
        else -> "Vừa"
    }

    fun getLastSuggestedMediaId(ctx: Context): Long = prefs(ctx).getLong(KEY_LAST_SUGGESTED_MEDIA_ID, -1L)
    fun setLastSuggestedMediaId(ctx: Context, id: Long) = prefs(ctx).edit().putLong(KEY_LAST_SUGGESTED_MEDIA_ID, id).apply()

    // ---- Persistent Lists ----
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
        for (e in emojis.take(28)) arr.put(e)
        prefs(ctx).edit().putString(KEY_RECENT_EMOJIS, arr.toString()).apply()
    }

    fun loadShortcuts(ctx: Context): LinkedHashMap<String, String> {
        val p = prefs(ctx)
        if (!p.getBoolean(KEY_SHORTCUTS_INIT, false)) {
            val defaults = LinkedHashMap(TextIntelligence.defaultVietnameseShortcuts)
            saveShortcuts(ctx, defaults)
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

    fun resetShortcutsToDefault(ctx: Context): LinkedHashMap<String, String> {
        val defaults = LinkedHashMap(TextIntelligence.defaultVietnameseShortcuts)
        saveShortcuts(ctx, defaults)
        return defaults
    }

    fun loadLearnedWords(ctx: Context): MutableList<String> {
        val raw = prefs(ctx).getString(KEY_LEARNED_WORDS, null) ?: return mutableListOf()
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

    fun recordLearnedWord(ctx: Context, word: String) {
        val clean = word.trim()
        if (clean.length < 2 || clean.length > 24 || clean.any { it.isDigit() || it.isWhitespace() }) return
        val list = loadLearnedWords(ctx)
        list.remove(clean)
        list.add(0, clean)
        val arr = JSONArray()
        list.take(300).forEach { arr.put(it) }
        prefs(ctx).edit().putString(KEY_LEARNED_WORDS, arr.toString()).apply()
    }
}
