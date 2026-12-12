package com.nghiaboard.ime

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.text.InputType
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import androidx.core.content.ContextCompat
import kotlin.math.abs

class NghiaBoardService : InputMethodService() {

    private enum class Panel { KEYS, CLIPBOARD, CURSOR, EMOJI, NUMPAD, TOOLS }

    private lateinit var outerShell: LinearLayout
    private lateinit var oneHandRailLeft: LinearLayout
    private lateinit var oneHandRailRight: LinearLayout
    private lateinit var btnOneHandExpandL: TextView
    private lateinit var btnOneHandSwapL: TextView
    private lateinit var btnOneHandExpandR: TextView
    private lateinit var btnOneHandSwapR: TextView
    private lateinit var rootView: LinearLayout

    // Top strips
    private lateinit var stripToolbar: LinearLayout
    private lateinit var stripSuggestions: LinearLayout
    private lateinit var suggestionContainer: LinearLayout
    private lateinit var btnBackToToolbar: TextView

    // Toolbar buttons
    private lateinit var btnQuickTools: TextView
    private lateinit var btnQuickCursor: TextView
    private lateinit var btnQuickClipboard: TextView
    private lateinit var btnQuickPaste: TextView
    private lateinit var btnQuickUndo: TextView
    private lateinit var btnQuickLang: TextView
    private lateinit var btnQuickHide: TextView

    // Panels
    private lateinit var panelKeys: LinearLayout
    private lateinit var panelTools: LinearLayout
    private lateinit var panelNumpad: LinearLayout
    private lateinit var panelEmoji: LinearLayout
    private lateinit var panelClipboard: LinearLayout
    private lateinit var panelCursor: LinearLayout

    // Key rows
    private lateinit var rowNumbers: LinearLayout
    private lateinit var row1: LinearLayout
    private lateinit var row2: LinearLayout
    private lateinit var row3: LinearLayout
    private lateinit var rowBottom: LinearLayout

    // Tools drawer views
    private lateinit var btnToolsBack: TextView
    private lateinit var btnToolOneHand: TextView
    private lateinit var btnToolNumpad: TextView
    private lateinit var btnToolNumRow: TextView
    private lateinit var btnToolBgTheme: TextView
    private lateinit var btnToolLiquidGlass: TextView
    private lateinit var btnToolSettings: TextView

    // Emoji panel views
    private lateinit var emojiTabs: LinearLayout
    private lateinit var emojiGridContainer: LinearLayout
    private lateinit var btnEmojiBack: TextView
    private lateinit var btnEmojiSpace: TextView
    private lateinit var btnEmojiBackspace: TextView

    // Clipboard panel views
    private lateinit var btnClipBack: TextView
    private lateinit var btnClipHumanToggle: TextView
    private lateinit var btnClipSpeed: TextView
    private lateinit var btnClipRefresh: TextView
    private lateinit var chunkActionBar: LinearLayout
    private lateinit var btnChunkModeToggle: TextView
    private lateinit var btnChunkSelectAll: TextView
    private lateinit var btnChunkPasteSelected: TextView
    private lateinit var clipboardListContainer: LinearLayout

    // Cursor panel views
    private lateinit var btnCursorBack: TextView
    private lateinit var btnCurHome: TextView
    private lateinit var btnCurUp: TextView
    private lateinit var btnCurEnd: TextView
    private lateinit var btnCurSelectAll: TextView
    private lateinit var btnCurLeft: TextView
    private lateinit var btnCurSelectMode: TextView
    private lateinit var btnCurRight: TextView
    private lateinit var btnCurCopy: TextView
    private lateinit var btnCurCut: TextView
    private lateinit var btnCurDown: TextView
    private lateinit var btnCurBackspace: TextView
    private lateinit var btnCurPaste: TextView

    // Keyboard state
    private var activePanel = Panel.KEYS
    private var isSymbols = false
    private var isMoreSymbols = false
    private var shiftState = 0
    private var lastShiftTapTime = 0L
    private var lastSpaceTapTime = 0L
    private var isCursorSelecting = false
    private var showingQuickPunctuation = false
    private var activeEmojiTab = 1

    // Prefs & Theme
    private var telexEnabled = true
    private var showNumberRow = true
    private var vibrateEnabled = true
    private var humanPasteEnabled = true
    private var typingSpeed = 1
    private var longPressSymbolsEnabled = true
    private var keyPopupEnabled = true
    private var doubleSpacePeriodEnabled = true
    private var kbHeightLevel = 2
    private var oneHandMode = 0
    private var bgEnabled = false
    private var bgKeyAlphaPercent = 50
    private var liquidGlassEnabled = true
    private var glassBackdropStyle = 0
    private var glassClarityLevel = 1
    private var springBounceEnabled = true
    private var loadedBgVersion = -1L
    private var bgBitmap: Bitmap? = null
    private var glassBackdrop: LiquidGlassBackdrop? = null

    // Personal dictionary shortcuts
    private var shortcuts: Map<String, String> = emptyMap()

    // Composing & simulated human typing
    private val composing = StringBuilder()
    private val rawComposing = StringBuilder()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var isDeletingHeld = false
    private var typingRunnable: Runnable? = null
    private var typingPackageName: String? = null
    private var typingFieldId: Int = -1

    // Undo buffer (for swipe-delete restore & paste undo)
    private var undoDeletedText: String = ""
    private var undoPastedCount: Int = 0

    // Floating key preview bubble
    private var keyPreviewPopup: PopupWindow? = null
    private var keyPreviewText: TextView? = null
    private val hidePopupRunnable = Runnable { dismissKeyPopup() }

    // Persistent Clipboard History (with Pin) & Multi-Part Selection
    private val clipEntries = mutableListOf<ClipEntry>()
    private var lastCapturedClip = ""
    private var chunkTargetText: String? = null
    private var chunkByLine = false
    private var currentChunks: List<String> = emptyList()
    private val selectedChunkIndices = LinkedHashSet<Int>()
    private var clipboardManager: ClipboardManager? = null

    // Recent emojis
    private val recentEmojis = mutableListOf<String>()

    // Gboard-style long-press secondary hints
    private val secondaryHints: Map<String, String> = mapOf(
        "q" to "1", "w" to "2", "e" to "3", "r" to "4", "t" to "5",
        "y" to "6", "u" to "7", "i" to "8", "o" to "9", "p" to "0",
        "a" to "@", "s" to "#", "d" to "$", "f" to "%", "g" to "&",
        "h" to "-", "j" to "+", "k" to "(", "l" to ")",
        "z" to "*", "x" to "\"", "c" to "'", "v" to ":", "b" to ";",
        "n" to "!", "m" to "?"
    )

    private val quickPunctuationList = listOf(
        ",", "?", "!", "...", "@", "_", "-", ":", ";", "(", ")", "\"", "'", "/", "#"
    )

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        captureCurrentClipboard()
        if (::rootView.isInitialized && activePanel == Panel.CLIPBOARD && chunkTargetText == null) {
            renderClipboardPanel()
        }
    }

    private val deleteRunnable = object : Runnable {
        override fun run() {
            if (isDeletingHeld) {
                handleBackspace()
                mainHandler.postDelayed(this, 60L)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        clipboardManager = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipEntries.clear()
        clipEntries.addAll(Prefs.loadClipEntries(this))
        lastCapturedClip = clipEntries.firstOrNull()?.text.orEmpty()
        recentEmojis.clear()
        recentEmojis.addAll(Prefs.loadRecentEmojis(this))
        try {
            clipboardManager?.addPrimaryClipChangedListener(clipListener)
        } catch (_: Exception) {
        }
    }

    override fun onDestroy() {
        stopSimulatedTyping()
        dismissKeyPopup()
        recycleBackdropBitmaps()
        try {
            clipboardManager?.removePrimaryClipChangedListener(clipListener)
        } catch (_: Exception) {
        }
        super.onDestroy()
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onCreateInputView(): View {
        loadPrefs()

        outerShell = layoutInflater.inflate(R.layout.keyboard_view, null) as LinearLayout
        outerShell.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

        bindViews()
        setupActions()
        applyOneHandedLayout()
        applyKeyboardRowHeights()
        applyBackgroundThemeIfNeeded(force = true)
        buildNumberRow()
        buildNumpadPanel()
        renderKeyboard()
        updateTopStrip()
        showPanel(Panel.KEYS)

        try {
            window?.window?.navigationBarColor = ContextCompat.getColor(this, R.color.kb_background)
        } catch (_: Exception) {
        }

        return outerShell
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        val oldHeight = kbHeightLevel
        val oldOneHand = oneHandMode
        loadPrefs()
        captureCurrentClipboard()

        // Never abort human typing when app restarts input on newline resize
        val sameField = typingRunnable != null &&
            (restarting || (info?.packageName == typingPackageName && info?.fieldId == typingFieldId))
        if (!sameField) {
            stopSimulatedTyping()
        }

        if (typingRunnable == null) {
            clearComposingBuffers()
            isSymbols = false
            isMoreSymbols = false
            isCursorSelecting = false
            showingQuickPunctuation = false
            chunkTargetText = null
            selectedChunkIndices.clear()

            val inputType = info?.inputType ?: 0
            val isPassword =
                (inputType and InputType.TYPE_TEXT_VARIATION_PASSWORD) == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                    (inputType and InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD) == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
                    (inputType and InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD) == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD

            shiftState = if (!isPassword && shouldAutoCap(info)) 1 else 0
        }

        if (::rootView.isInitialized) {
            val bgChanged = applyBackgroundThemeIfNeeded(force = false)
            if (oldHeight != kbHeightLevel) applyKeyboardRowHeights()
            if (oldOneHand != oneHandMode) applyOneHandedLayout()
            rowNumbers.visibility = if (showNumberRow) View.VISIBLE else View.GONE
            if (bgChanged) {
                buildNumberRow()
                buildNumpadPanel()
            }
            if (typingRunnable == null) {
                val inputClass = (info?.inputType ?: 0) and InputType.TYPE_MASK_CLASS
                if (inputClass == InputType.TYPE_CLASS_NUMBER || inputClass == InputType.TYPE_CLASS_PHONE) {
                    showPanel(Panel.NUMPAD)
                } else {
                    showPanel(Panel.KEYS)
                }
                updateTopStrip()
                renderKeyboard()
            } else if (bgChanged) {
                renderKeyboard()
                updateTopStrip()
            }
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        commitComposing()
        dismissKeyPopup()
        if (finishingInput) {
            stopSimulatedTyping()
        }
        isDeletingHeld = false
        mainHandler.removeCallbacks(deleteRunnable)
        super.onFinishInputView(finishingInput)
    }

    override fun onWindowHidden() {
        dismissKeyPopup()
        stopSimulatedTyping()
        super.onWindowHidden()
    }

    private fun bindViews() {
        oneHandRailLeft = outerShell.findViewById(R.id.oneHandRailLeft)
        oneHandRailRight = outerShell.findViewById(R.id.oneHandRailRight)
        btnOneHandExpandL = outerShell.findViewById(R.id.btnOneHandExpandL)
        btnOneHandSwapL = outerShell.findViewById(R.id.btnOneHandSwapL)
        btnOneHandExpandR = outerShell.findViewById(R.id.btnOneHandExpandR)
        btnOneHandSwapR = outerShell.findViewById(R.id.btnOneHandSwapR)
        rootView = outerShell.findViewById(R.id.keyboardRoot)

        stripToolbar = rootView.findViewById(R.id.stripToolbar)
        stripSuggestions = rootView.findViewById(R.id.stripSuggestions)
        suggestionContainer = rootView.findViewById(R.id.suggestionContainer)
        btnBackToToolbar = rootView.findViewById(R.id.btnBackToToolbar)

        btnQuickTools = rootView.findViewById(R.id.btnQuickTools)
        btnQuickCursor = rootView.findViewById(R.id.btnQuickCursor)
        btnQuickClipboard = rootView.findViewById(R.id.btnQuickClipboard)
        btnQuickPaste = rootView.findViewById(R.id.btnQuickPaste)
        btnQuickUndo = rootView.findViewById(R.id.btnQuickUndo)
        btnQuickLang = rootView.findViewById(R.id.btnQuickLang)
        btnQuickHide = rootView.findViewById(R.id.btnQuickHide)

        panelKeys = rootView.findViewById(R.id.panelKeys)
        panelTools = rootView.findViewById(R.id.panelTools)
        panelNumpad = rootView.findViewById(R.id.panelNumpad)
        panelEmoji = rootView.findViewById(R.id.panelEmoji)
        panelClipboard = rootView.findViewById(R.id.panelClipboard)
        panelCursor = rootView.findViewById(R.id.panelCursor)

        rowNumbers = rootView.findViewById(R.id.rowNumbers)
        row1 = rootView.findViewById(R.id.row1)
        row2 = rootView.findViewById(R.id.row2)
        row3 = rootView.findViewById(R.id.row3)
        rowBottom = rootView.findViewById(R.id.rowBottom)

        btnToolsBack = rootView.findViewById(R.id.btnToolsBack)
        btnToolOneHand = rootView.findViewById(R.id.btnToolOneHand)
        btnToolNumpad = rootView.findViewById(R.id.btnToolNumpad)
        btnToolNumRow = rootView.findViewById(R.id.btnToolNumRow)
        btnToolBgTheme = rootView.findViewById(R.id.btnToolBgTheme)
        btnToolLiquidGlass = rootView.findViewById(R.id.btnToolLiquidGlass)
        btnToolSettings = rootView.findViewById(R.id.btnToolSettings)

        emojiTabs = rootView.findViewById(R.id.emojiTabs)
        emojiGridContainer = rootView.findViewById(R.id.emojiGridContainer)
        btnEmojiBack = rootView.findViewById(R.id.btnEmojiBack)
        btnEmojiSpace = rootView.findViewById(R.id.btnEmojiSpace)
        btnEmojiBackspace = rootView.findViewById(R.id.btnEmojiBackspace)

        btnClipBack = rootView.findViewById(R.id.btnClipBack)
        btnClipHumanToggle = rootView.findViewById(R.id.btnClipHumanToggle)
        btnClipSpeed = rootView.findViewById(R.id.btnClipSpeed)
        btnClipRefresh = rootView.findViewById(R.id.btnClipRefresh)
        chunkActionBar = rootView.findViewById(R.id.chunkActionBar)
        btnChunkModeToggle = rootView.findViewById(R.id.btnChunkModeToggle)
        btnChunkSelectAll = rootView.findViewById(R.id.btnChunkSelectAll)
        btnChunkPasteSelected = rootView.findViewById(R.id.btnChunkPasteSelected)
        clipboardListContainer = rootView.findViewById(R.id.clipboardListContainer)

        btnCursorBack = rootView.findViewById(R.id.btnCursorBack)
        btnCurHome = rootView.findViewById(R.id.btnCurHome)
        btnCurUp = rootView.findViewById(R.id.btnCurUp)
        btnCurEnd = rootView.findViewById(R.id.btnCurEnd)
        btnCurSelectAll = rootView.findViewById(R.id.btnCurSelectAll)
        btnCurLeft = rootView.findViewById(R.id.btnCurLeft)
        btnCurSelectMode = rootView.findViewById(R.id.btnCurSelectMode)
        btnCurRight = rootView.findViewById(R.id.btnCurRight)
        btnCurCopy = rootView.findViewById(R.id.btnCurCopy)
        btnCurCut = rootView.findViewById(R.id.btnCurCut)
        btnCurDown = rootView.findViewById(R.id.btnCurDown)
        btnCurBackspace = rootView.findViewById(R.id.btnCurBackspace)
        btnCurPaste = rootView.findViewById(R.id.btnCurPaste)
    }

    private fun loadPrefs() {
        telexEnabled = Prefs.isTelexEnabled(this)
        showNumberRow = Prefs.showNumberRow(this)
        vibrateEnabled = Prefs.isVibrateEnabled(this)
        humanPasteEnabled = Prefs.isHumanPasteEnabled(this)
        typingSpeed = Prefs.getTypingSpeed(this)
        longPressSymbolsEnabled = Prefs.isLongPressSymbolsEnabled(this)
        keyPopupEnabled = Prefs.isKeyPopupEnabled(this)
        doubleSpacePeriodEnabled = Prefs.isDoubleSpacePeriodEnabled(this)
        kbHeightLevel = Prefs.getKeyboardHeightLevel(this)
        oneHandMode = Prefs.getOneHandMode(this)
        bgEnabled = Prefs.isBgEnabled(this)
        bgKeyAlphaPercent = Prefs.getBgKeyAlphaPercent(this)
        liquidGlassEnabled = Prefs.isLiquidGlassEnabled(this)
        glassBackdropStyle = Prefs.getGlassBackdropStyle(this)
        glassClarityLevel = Prefs.getGlassClarityLevel(this)
        springBounceEnabled = Prefs.isSpringBounceEnabled(this)
        shortcuts = Prefs.loadShortcuts(this)
    }

    private fun applyKeyboardRowHeights() {
        val rowH = dp(Prefs.keyRowHeightDp(kbHeightLevel))
        val numH = dp((Prefs.keyRowHeightDp(kbHeightLevel) - 10).coerceAtLeast(30))
        rowNumbers.layoutParams = (rowNumbers.layoutParams as LinearLayout.LayoutParams).apply { height = numH }
        for (r in listOf(row1, row2, row3, rowBottom)) {
            r.layoutParams = (r.layoutParams as LinearLayout.LayoutParams).apply { height = rowH }
        }
    }

    private fun applyOneHandedLayout() {
        when (oneHandMode) {
            1 -> { // Docked LEFT
                oneHandRailLeft.visibility = View.GONE
                oneHandRailRight.visibility = View.VISIBLE
            }
            2 -> { // Docked RIGHT
                oneHandRailLeft.visibility = View.VISIBLE
                oneHandRailRight.visibility = View.GONE
            }
            else -> { // Full width
                oneHandRailLeft.visibility = View.GONE
                oneHandRailRight.visibility = View.GONE
            }
        }
        rootView.requestLayout()
    }

    private fun recycleBackdropBitmaps() {
        val gb = glassBackdrop
        val bb = bgBitmap
        glassBackdrop = null
        bgBitmap = null
        if (gb != null) {
            gb.recycle()
        } else if (bb != null && !bb.isRecycled) {
            bb.recycle()
        }
    }

    private fun setWindowBlurBehind(enabled: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                val w = window?.window ?: return
                if (enabled) {
                    w.addFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    w.setBackgroundBlurRadius(48)
                } else {
                    w.setBackgroundBlurRadius(0)
                    w.clearFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                }
            } catch (_: Throwable) {
            }
        }
    }

    private fun applyBackgroundThemeIfNeeded(force: Boolean): Boolean {
        val currentVersion = Prefs.getBgVersion(this)
        if (!force && currentVersion == loadedBgVersion) return false
        loadedBgVersion = currentVersion

        recycleBackdropBitmaps()

        if (liquidGlassEnabled) {
            if (glassBackdropStyle == 4) {
                setWindowBlurBehind(true)
                outerShell.setBackgroundColor(Color.argb(148, 16, 20, 32))
                styleStaticToolbarButtons()
                return true
            }
            setWindowBlurBehind(false)

            if (glassBackdropStyle == 0 && bgEnabled) {
                val photo = BgImageHelper.loadBitmapSafe(Prefs.getCroppedBgFile(this), 1440)
                if (photo != null) {
                    val bd = LiquidGlassFactory.createFromPhoto(photo)
                    bgBitmap = photo
                    glassBackdrop = bd
                    outerShell.background = KeyboardBgDrawable(photo, Prefs.getBgDimPercent(this))
                    styleStaticToolbarButtons()
                    return true
                }
            }

            val bd = LiquidGlassFactory.createPresetBackdrop(glassBackdropStyle)
            glassBackdrop = bd
            bgBitmap = bd.backdropBitmap
            outerShell.background = KeyboardBgDrawable(bd.backdropBitmap, 12)
            styleStaticToolbarButtons()
            return true
        }

        setWindowBlurBehind(false)
        if (bgEnabled) {
            val bmp = BgImageHelper.loadBitmapSafe(Prefs.getCroppedBgFile(this), 1440)
            if (bmp != null) {
                bgBitmap = bmp
                outerShell.background = KeyboardBgDrawable(bmp, Prefs.getBgDimPercent(this))
                styleStaticToolbarButtons()
                return true
            }
        }

        bgEnabled = false
        outerShell.setBackgroundColor(ContextCompat.getColor(this, R.color.kb_background))
        styleStaticToolbarButtons()
        return true
    }

    private fun styleStaticToolbarButtons() {
        val specialBtns = listOf(
            btnQuickTools, btnQuickCursor, btnQuickClipboard, btnQuickUndo,
            btnQuickLang, btnQuickHide, btnBackToToolbar
        )
        for (btn in specialBtns) {
            btn.background = makeKeyDrawable(isSpecial = true, isAccent = false, targetView = btn)
            applyTextReadability(btn)
        }
        btnQuickPaste.background = makeKeyDrawable(isSpecial = false, isAccent = true, targetView = btnQuickPaste)
        applyTextReadability(btnQuickPaste)
    }

    private fun applyTextReadability(tv: TextView) {
        if (bgEnabled || liquidGlassEnabled) {
            tv.setShadowLayer(2.6f, 0f, 1f, Color.argb(215, 0, 0, 0))
        } else {
            tv.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
        }
    }

    private fun makeKeyDrawable(
        isSpecial: Boolean,
        isAccent: Boolean,
        targetView: View? = null
    ): Drawable {
        val radius = dp(10).toFloat()
        if (liquidGlassEnabled && targetView != null && ::outerShell.isInitialized) {
            return LiquidGlassKeyDrawable(
                shellView = outerShell,
                keyView = targetView,
                backdropProvider = { glassBackdrop },
                isSpecial = isSpecial,
                isAccent = isAccent,
                clarityLevel = glassClarityLevel,
                cornerRadiusPx = radius
            )
        }

        val normalBase = when {
            isAccent -> ContextCompat.getColor(this, R.color.kb_key_accent)
            isSpecial -> ContextCompat.getColor(this, R.color.kb_key_special)
            else -> ContextCompat.getColor(this, R.color.kb_key_normal)
        }
        val pressedBase = when {
            isAccent -> ContextCompat.getColor(this, R.color.kb_key_accent_pressed)
            isSpecial -> ContextCompat.getColor(this, R.color.kb_key_special_pressed)
            else -> ContextCompat.getColor(this, R.color.kb_key_normal_pressed)
        }

        val alphaNorm = if (bgEnabled) {
            val basePct = if (isAccent) maxOf(bgKeyAlphaPercent, 72) else bgKeyAlphaPercent
            ((basePct / 100f) * 255f).toInt().coerceIn(0, 255)
        } else {
            255
        }
        val alphaPress = if (bgEnabled) 225 else 255

        val normalColor = Color.argb(alphaNorm, Color.red(normalBase), Color.green(normalBase), Color.blue(normalBase))
        val pressedColor = Color.argb(alphaPress, Color.red(pressedBase), Color.green(pressedBase), Color.blue(pressedBase))

        val normalShape = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(8).toFloat()
            setColor(normalColor)
            if (bgEnabled && alphaNorm < 120) {
                setStroke(dp(1), Color.argb(65, 255, 255, 255))
            }
        }
        val pressedShape = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(8).toFloat()
            setColor(pressedColor)
        }

        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), pressedShape)
            addState(intArrayOf(), normalShape)
        }
    }

    private fun setupActions() {
        // One-handed rail controls
        val expandAction = View.OnClickListener {
            vibrateClick()
            oneHandMode = 0
            Prefs.setOneHandMode(this, 0)
            applyOneHandedLayout()
        }
        btnOneHandExpandL.setOnClickListener(expandAction)
        btnOneHandExpandR.setOnClickListener(expandAction)

        btnOneHandSwapL.setOnClickListener {
            vibrateClick()
            oneHandMode = 1
            Prefs.setOneHandMode(this, 1)
            applyOneHandedLayout()
        }
        btnOneHandSwapR.setOnClickListener {
            vibrateClick()
            oneHandMode = 2
            Prefs.setOneHandMode(this, 2)
            applyOneHandedLayout()
        }

        // Toolbar buttons
        btnQuickTools.setOnClickListener {
            vibrateClick()
            commitComposing()
            if (activePanel == Panel.TOOLS) {
                showPanel(Panel.KEYS)
            } else {
                updateToolsPanelLabels()
                showPanel(Panel.TOOLS)
            }
        }

        btnQuickCursor.setOnClickListener {
            vibrateClick()
            commitComposing()
            if (activePanel == Panel.CURSOR) {
                showPanel(Panel.KEYS)
            } else {
                showPanel(Panel.CURSOR)
            }
        }

        btnQuickClipboard.setOnClickListener {
            vibrateClick()
            commitComposing()
            captureCurrentClipboard()
            chunkTargetText = null
            selectedChunkIndices.clear()
            if (activePanel == Panel.CLIPBOARD) {
                showPanel(Panel.KEYS)
            } else {
                showPanel(Panel.CLIPBOARD)
                renderClipboardPanel()
            }
        }

        btnQuickPaste.setOnClickListener {
            vibrateClick()
            if (typingRunnable != null) {
                stopSimulatedTyping()
            } else {
                pasteLatestClipboard()
            }
        }

        btnQuickUndo.setOnClickListener {
            vibrateClick()
            performUndo()
        }

        btnQuickLang.setOnClickListener {
            vibrateClick()
            commitComposing()
            telexEnabled = !telexEnabled
            Prefs.setTelexEnabled(this, telexEnabled)
            updateToolbarLabels()
            renderBottomRow()
        }

        btnQuickHide.setOnClickListener {
            vibrateClick()
            commitComposing()
            stopSimulatedTyping()
            requestHideSelf(0)
        }

        btnBackToToolbar.setOnClickListener {
            vibrateClick()
            showingQuickPunctuation = false
            commitComposing()
            updateTopStrip()
        }

        // Quick tools drawer
        btnToolsBack.setOnClickListener { vibrateClick(); showPanel(Panel.KEYS) }

        btnToolOneHand.setOnClickListener {
            vibrateClick()
            oneHandMode = if (oneHandMode == 0) 2 else 0
            Prefs.setOneHandMode(this, oneHandMode)
            applyOneHandedLayout()
            showPanel(Panel.KEYS)
        }

        btnToolNumpad.setOnClickListener {
            vibrateClick()
            showPanel(Panel.NUMPAD)
        }

        btnToolNumRow.setOnClickListener {
            vibrateClick()
            showNumberRow = !showNumberRow
            Prefs.setShowNumberRow(this, showNumberRow)
            rowNumbers.visibility = if (showNumberRow) View.VISIBLE else View.GONE
            updateToolsPanelLabels()
            showPanel(Panel.KEYS)
        }

        val openAppSettings = View.OnClickListener {
            vibrateClick()
            commitComposing()
            stopSimulatedTyping()
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        }
        btnToolBgTheme.setOnClickListener(openAppSettings)
        btnToolLiquidGlass.setOnClickListener {
            vibrateClick()
            liquidGlassEnabled = !liquidGlassEnabled
            Prefs.setLiquidGlassEnabled(this, liquidGlassEnabled)
            applyBackgroundThemeIfNeeded(force = true)
            buildNumberRow()
            buildNumpadPanel()
            renderKeyboard()
            updateToolsPanelLabels()
            showPanel(Panel.KEYS)
        }
        btnToolSettings.setOnClickListener(openAppSettings)

        // Emoji panel footer
        btnEmojiBack.setOnClickListener { vibrateClick(); showPanel(Panel.KEYS) }
        btnEmojiSpace.setOnClickListener {
            vibrateClick()
            currentInputConnection?.commitText(" ", 1)
        }
        btnEmojiBackspace.setOnClickListener {
            vibrateClick()
            handleBackspace()
        }

        // Clipboard panel actions
        btnClipBack.setOnClickListener {
            vibrateClick()
            if (chunkTargetText != null) {
                chunkTargetText = null
                selectedChunkIndices.clear()
                renderClipboardPanel()
            } else {
                showPanel(Panel.KEYS)
            }
        }

        btnClipHumanToggle.setOnClickListener {
            vibrateClick()
            humanPasteEnabled = !humanPasteEnabled
            Prefs.setHumanPasteEnabled(this, humanPasteEnabled)
            updateClipboardHeader()
        }

        btnClipSpeed.setOnClickListener {
            vibrateClick()
            typingSpeed = (typingSpeed + 1) % 3
            Prefs.setTypingSpeed(this, typingSpeed)
            updateClipboardHeader()
        }

        btnClipRefresh.setOnClickListener {
            vibrateClick()
            captureCurrentClipboard()
            renderClipboardPanel()
        }

        btnChunkModeToggle.setOnClickListener {
            vibrateClick()
            chunkByLine = !chunkByLine
            selectedChunkIndices.clear()
            renderClipboardPanel()
        }

        btnChunkSelectAll.setOnClickListener {
            vibrateClick()
            if (selectedChunkIndices.size == currentChunks.size && currentChunks.isNotEmpty()) {
                selectedChunkIndices.clear()
            } else {
                selectedChunkIndices.clear()
                for (i in currentChunks.indices) selectedChunkIndices.add(i)
            }
            renderClipboardPanel()
        }

        btnChunkPasteSelected.setOnClickListener {
            vibrateClick()
            if (selectedChunkIndices.isEmpty()) return@setOnClickListener
            val sep = if (chunkByLine) "\n" else "\n\n"
            val joined = selectedChunkIndices.sorted()
                .mapNotNull { currentChunks.getOrNull(it) }
                .joinToString(sep)
            chunkTargetText = null
            selectedChunkIndices.clear()
            dispatchPaste(joined)
        }

        // Cursor panel actions
        btnCursorBack.setOnClickListener {
            vibrateClick()
            isCursorSelecting = false
            updateCursorSelectUi()
            showPanel(Panel.KEYS)
        }

        btnCurUp.setOnClickListener { vibrateClick(); moveCursor(KeyEvent.KEYCODE_DPAD_UP) }
        btnCurDown.setOnClickListener { vibrateClick(); moveCursor(KeyEvent.KEYCODE_DPAD_DOWN) }
        btnCurLeft.setOnClickListener { vibrateClick(); moveCursor(KeyEvent.KEYCODE_DPAD_LEFT) }
        btnCurRight.setOnClickListener { vibrateClick(); moveCursor(KeyEvent.KEYCODE_DPAD_RIGHT) }
        btnCurHome.setOnClickListener { vibrateClick(); moveCursor(KeyEvent.KEYCODE_MOVE_HOME) }
        btnCurEnd.setOnClickListener { vibrateClick(); moveCursor(KeyEvent.KEYCODE_MOVE_END) }

        btnCurSelectMode.setOnClickListener {
            vibrateClick()
            isCursorSelecting = !isCursorSelecting
            updateCursorSelectUi()
        }

        btnCurSelectAll.setOnClickListener {
            vibrateClick()
            commitComposing()
            currentInputConnection?.performContextMenuAction(android.R.id.selectAll)
        }

        btnCurCopy.setOnClickListener {
            vibrateClick()
            commitComposing()
            currentInputConnection?.performContextMenuAction(android.R.id.copy)
            mainHandler.postDelayed({ captureCurrentClipboard() }, 120L)
        }

        btnCurCut.setOnClickListener {
            vibrateClick()
            commitComposing()
            val selected = currentInputConnection?.getSelectedText(0)?.toString().orEmpty()
            if (selected.isNotEmpty()) {
                undoDeletedText = selected
                undoPastedCount = 0
            }
            currentInputConnection?.performContextMenuAction(android.R.id.cut)
            mainHandler.postDelayed({ captureCurrentClipboard() }, 120L)
        }

        btnCurBackspace.setOnClickListener {
            vibrateClick()
            handleBackspace()
        }

        btnCurPaste.setOnClickListener {
            vibrateClick()
            isCursorSelecting = false
            updateCursorSelectUi()
            if (typingRunnable != null) {
                stopSimulatedTyping()
            } else {
                pasteLatestClipboard()
            }
        }
    }

    private fun updateToolsPanelLabels() {
        btnToolOneHand.text = if (oneHandMode == 0) "📱\nMột tay: Tắt" else "📱\nMột tay: Bật"
        btnToolNumRow.text = if (showNumberRow) "123\nHàng số: Bật" else "123\nHàng số: Tắt"
        btnToolLiquidGlass.text = if (liquidGlassEnabled) "💧\nKính lỏng: Bật" else "💧\nKính lỏng: Tắt"
    }

    private fun showPanel(panel: Panel) {
        activePanel = panel
        panelKeys.visibility = if (panel == Panel.KEYS) View.VISIBLE else View.GONE
        panelTools.visibility = if (panel == Panel.TOOLS) View.VISIBLE else View.GONE
        panelNumpad.visibility = if (panel == Panel.NUMPAD) View.VISIBLE else View.GONE
        panelEmoji.visibility = if (panel == Panel.EMOJI) View.VISIBLE else View.GONE
        panelClipboard.visibility = if (panel == Panel.CLIPBOARD) View.VISIBLE else View.GONE
        panelCursor.visibility = if (panel == Panel.CURSOR) View.VISIBLE else View.GONE
        if (panel == Panel.EMOJI) renderEmojiPanel()
        updateToolbarLabels()
    }

    private fun updateToolbarLabels() {
        btnQuickLang.text = if (telexEnabled) "VI" else "EN"
        btnQuickPaste.text = "Dán"
        btnQuickTools.background = makeKeyDrawable(
            isSpecial = activePanel != Panel.TOOLS,
            isAccent = activePanel == Panel.TOOLS,
            targetView = btnQuickTools
        )
        btnQuickCursor.background = makeKeyDrawable(
            isSpecial = activePanel != Panel.CURSOR,
            isAccent = activePanel == Panel.CURSOR,
            targetView = btnQuickCursor
        )
        btnQuickClipboard.background = makeKeyDrawable(
            isSpecial = activePanel != Panel.CLIPBOARD,
            isAccent = activePanel == Panel.CLIPBOARD,
            targetView = btnQuickClipboard
        )
    }

    private fun updateCursorSelectUi() {
        btnCurSelectMode.setBackgroundResource(
            if (isCursorSelecting) R.drawable.bg_key_accent else R.drawable.bg_key_special
        )
        btnCurSelectMode.setTextColor(
            if (isCursorSelecting) Color.WHITE else ContextCompat.getColor(this, R.color.kb_text_primary)
        )
    }

    private fun updateTopStrip() {
        updateToolbarLabels()
        when {
            showingQuickPunctuation -> {
                stripToolbar.visibility = View.GONE
                stripSuggestions.visibility = View.VISIBLE
                renderQuickPunctuationStrip()
            }
            composing.isNotEmpty() -> {
                stripToolbar.visibility = View.GONE
                stripSuggestions.visibility = View.VISIBLE
                renderSuggestions()
            }
            else -> {
                stripSuggestions.visibility = View.GONE
                stripToolbar.visibility = View.VISIBLE
            }
        }
    }

    private fun renderQuickPunctuationStrip() {
        suggestionContainer.removeAllViews()
        for (sym in quickPunctuationList) {
            val chip = TextView(this).apply {
                text = sym
                gravity = Gravity.CENTER
                setPadding(dp(12), 0, dp(12), 0)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                setTextColor(ContextCompat.getColor(context, R.color.kb_text_primary))
                background = makeKeyDrawable(isSpecial = false, isAccent = false, targetView = this)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(32))
                    .apply { marginEnd = dp(6) }
                setOnClickListener {
                    vibrateClick()
                    commitComposing()
                    currentInputConnection?.commitText(sym, 1)
                    showingQuickPunctuation = false
                    updateTopStrip()
                }
            }
            applyTextReadability(chip)
            suggestionContainer.addView(chip)
        }
    }

    private fun renderSuggestions() {
        suggestionContainer.removeAllViews()
        val currentWord = composing.toString()
        val rawWord = rawComposing.toString()

        val candidates = LinkedHashSet<String>()

        // Check personal dictionary text shortcuts first!
        val shortcutMatch = shortcuts[currentWord.lowercase()] ?: shortcuts[rawWord.lowercase()]
        if (!shortcutMatch.isNullOrEmpty()) {
            candidates.add(shortcutMatch)
        }

        candidates.add(currentWord)
        if (rawWord.isNotEmpty() && rawWord != currentWord) {
            candidates.add(rawWord)
        }
        val capWord = currentWord.replaceFirstChar {
            if (it.isLowerCase()) it.titlecase() else it.toString()
        }
        if (capWord != currentWord) {
            candidates.add(capWord)
        }

        for ((idx, word) in candidates.withIndex()) {
            val chip = TextView(this)
            val lp = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                dp(32)
            )
            lp.marginEnd = dp(6)
            chip.layoutParams = lp
            chip.text = word
            chip.gravity = Gravity.CENTER
            chip.setPadding(dp(12), 0, dp(12), 0)
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            chip.setTextColor(
                if (idx == 0) Color.WHITE else ContextCompat.getColor(this, R.color.kb_text_primary)
            )
            chip.background = makeKeyDrawable(isSpecial = false, isAccent = idx == 0, targetView = chip)
            applyTextReadability(chip)
            chip.setOnClickListener {
                vibrateClick()
                val ic = currentInputConnection ?: return@setOnClickListener
                ic.setComposingText(word, 1)
                ic.finishComposingText()
                ic.commitText(" ", 1)
                clearComposingBuffers()
                updateTopStrip()
            }
            suggestionContainer.addView(chip)
        }
    }

    // ==================== UNDO ====================

    private fun performUndo() {
        stopSimulatedTyping()
        commitComposing()
        val ic = currentInputConnection ?: return

        if (undoDeletedText.isNotEmpty()) {
            val toRestore = undoDeletedText
            undoDeletedText = ""
            ic.commitText(toRestore, 1)
            return
        }

        if (undoPastedCount > 0) {
            val count = undoPastedCount
            undoPastedCount = 0
            ic.deleteSurroundingText(count, 0)
            return
        }

        // Fallback: native Ctrl+Z for apps supporting undo
        val now = SystemClock.uptimeMillis()
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_Z, 0, KeyEvent.META_CTRL_ON))
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_Z, 0, KeyEvent.META_CTRL_ON))
    }

    // ==================== FLOATING KEY POPUP ====================

    private fun showKeyPopup(anchor: View, label: String) {
        if (!keyPopupEnabled) return
        if (!anchor.isAttachedToWindow || anchor.windowToken == null) return

        try {
            if (keyPreviewPopup == null) {
                val tv = TextView(this).apply {
                    gravity = Gravity.CENTER
                    setTextColor(Color.WHITE)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
                    setBackgroundResource(R.drawable.bg_popup)
                }
                keyPreviewText = tv
                keyPreviewPopup = PopupWindow(tv, dp(48), dp(54), false).apply {
                    isTouchable = false
                    isFocusable = false
                    isClippingEnabled = false
                }
            }
            val popup = keyPreviewPopup ?: return
            keyPreviewText?.text = label

            val loc = IntArray(2)
            anchor.getLocationInWindow(loc)
            val x = loc[0] + (anchor.width - dp(48)) / 2
            val y = loc[1] - dp(60)

            mainHandler.removeCallbacks(hidePopupRunnable)
            if (popup.isShowing) {
                popup.update(x, y, dp(48), dp(54))
            } else {
                popup.showAtLocation(anchor, Gravity.NO_GRAVITY, x, y)
            }
            mainHandler.postDelayed(hidePopupRunnable, 160L)
        } catch (_: Exception) {
            dismissKeyPopup()
        }
    }

    private fun dismissKeyPopup() {
        mainHandler.removeCallbacks(hidePopupRunnable)
        try {
            keyPreviewPopup?.dismiss()
        } catch (_: Exception) {
        }
    }

    // ==================== EMOJI & KAOMOJI PANEL ====================

    private fun renderEmojiPanel() {
        emojiTabs.removeAllViews()
        for ((idx, icon) in EmojiData.tabLabels.withIndex()) {
            val tab = TextView(this).apply {
                text = icon
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, if (idx == 5) 12f else 16f)
                setTextColor(
                    if (idx == activeEmojiTab) Color.WHITE else ContextCompat.getColor(context, R.color.kb_text_secondary)
                )
                setBackgroundResource(
                    if (idx == activeEmojiTab) R.drawable.bg_key_accent else R.drawable.bg_key_special
                )
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                    .apply { setMargins(dp(2), 0, dp(2), 0) }
                setOnClickListener {
                    vibrateClick()
                    activeEmojiTab = idx
                    renderEmojiPanel()
                }
            }
            emojiTabs.addView(tab)
        }

        emojiGridContainer.removeAllViews()
        val items = when (activeEmojiTab) {
            0 -> recentEmojis
            1 -> EmojiData.smileys
            2 -> EmojiData.handsAndPeople
            3 -> EmojiData.symbols
            4 -> EmojiData.foodAndAnimals
            else -> EmojiData.kaomojis
        }

        if (items.isEmpty()) {
            val empty = TextView(this).apply {
                text = "Chưa có biểu tượng dùng gần đây"
                gravity = Gravity.CENTER
                setTextColor(ContextCompat.getColor(context, R.color.kb_text_secondary))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setPadding(dp(16), dp(48), dp(16), dp(16))
            }
            emojiGridContainer.addView(empty)
            return
        }

        val isKaomoji = activeEmojiTab == 5
        val cols = if (isKaomoji) 2 else 7

        var i = 0
        while (i < items.size) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(if (isKaomoji) 40 else 42)
                ).apply { bottomMargin = dp(4) }
            }
            for (c in 0 until cols) {
                val item = items.getOrNull(i + c)
                if (item != null) {
                    val cell = TextView(this).apply {
                        text = item
                        gravity = Gravity.CENTER
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, if (isKaomoji) 13f else 22f)
                        setTextColor(ContextCompat.getColor(context, R.color.kb_text_primary))
                        setBackgroundResource(if (isKaomoji) R.drawable.bg_key_normal else R.drawable.bg_key_special)
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                            .apply { setMargins(dp(2), 0, dp(2), 0) }
                        setOnClickListener {
                            vibrateClick()
                            commitComposing()
                            currentInputConnection?.commitText(item, 1)
                            recordRecentEmoji(item)
                        }
                    }
                    row.addView(cell)
                } else {
                    addSpacer(row, 1f)
                }
            }
            emojiGridContainer.addView(row)
            i += cols
        }
    }

    private fun recordRecentEmoji(emoji: String) {
        recentEmojis.remove(emoji)
        recentEmojis.add(0, emoji)
        while (recentEmojis.size > 24) recentEmojis.removeAt(recentEmojis.lastIndex)
        Prefs.saveRecentEmojis(this, recentEmojis)
    }

    // ==================== NUMPAD 4x4 PANEL ====================

    private fun buildNumpadPanel() {
        panelNumpad.removeAllViews()
        val grid = listOf(
            listOf("1", "2", "3", "-"),
            listOf("4", "5", "6", "+"),
            listOf("7", "8", "9", "⌫"),
            listOf("ABC", "0", ".", "↵")
        )
        for ((rIdx, rowKeys) in grid.withIndex()) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    0,
                    1f
                ).apply { if (rIdx < grid.lastIndex) bottomMargin = dp(5) }
            }
            for (label in rowKeys) {
                val isAccent = label == "↵"
                val isSpecial = label in listOf("-", "+", "⌫", "ABC", ".")
                val key = createKeyView(
                    label = label,
                    weight = 1f,
                    isSpecial = isSpecial,
                    isAccent = isAccent,
                    textSizeSp = if (label == "ABC") 15f else 20f
                )
                key.setOnClickListener {
                    vibrateClick()
                    when (label) {
                        "ABC" -> showPanel(Panel.KEYS)
                        "⌫" -> handleBackspace()
                        "↵" -> handleEnterAction()
                        else -> {
                            commitComposing()
                            currentInputConnection?.commitText(label, 1)
                        }
                    }
                }
                row.addView(key)
            }
            panelNumpad.addView(row)
        }
    }

    // ==================== CLIPBOARD (WITH PIN) & MULTI-PART PASTE ====================

    private fun normalizeNewlines(raw: String): String =
        raw.replace("\r\n", "\n").replace("\r", "\n")

    private fun sortAndTrimClips() {
        val pinned = clipEntries.filter { it.pinned }
        val unpinned = clipEntries.filter { !it.pinned }.take(20)
        clipEntries.clear()
        clipEntries.addAll(pinned)
        clipEntries.addAll(unpinned)
        Prefs.saveClipEntries(this, clipEntries)
    }

    private fun captureCurrentClipboard(): String? {
        val cm = clipboardManager ?: return null
        val clip = try {
            cm.primaryClip
        } catch (_: Exception) {
            null
        } ?: return null
        if (clip.itemCount <= 0) return null

        val parts = mutableListOf<String>()
        for (i in 0 until clip.itemCount) {
            val s = clip.getItemAt(i).coerceToText(this)?.toString().orEmpty()
            if (s.isNotEmpty()) parts.add(s)
        }
        val combined = normalizeNewlines(parts.joinToString("\n"))
        if (combined.isEmpty()) return null

        if (combined != lastCapturedClip) {
            lastCapturedClip = combined
            val existing = clipEntries.firstOrNull { it.text == combined }
            val wasPinned = existing?.pinned == true
            clipEntries.removeAll { it.text == combined }
            clipEntries.add(0, ClipEntry(combined, wasPinned))
            sortAndTrimClips()
        }
        return combined
    }

    private fun pasteLatestClipboard() {
        commitComposing()
        val latest = captureCurrentClipboard() ?: clipEntries.firstOrNull()?.text
        if (latest.isNullOrEmpty()) return
        dispatchPaste(latest)
    }

    private fun dispatchPaste(text: String) {
        commitComposing()
        showPanel(Panel.KEYS)
        val clean = normalizeNewlines(text)
        if (clean.isEmpty()) return
        undoDeletedText = ""
        if (humanPasteEnabled) {
            startHumanTyping(clean)
        } else {
            stopSimulatedTyping()
            currentInputConnection?.commitText(clean, 1)
            undoPastedCount = clean.length
        }
    }

    private fun startHumanTyping(rawText: String) {
        stopSimulatedTyping()
        val text = normalizeNewlines(rawText)
        if (text.isEmpty()) return

        val info = currentInputEditorInfo
        typingPackageName = info?.packageName
        typingFieldId = info?.fieldId ?: -1
        undoPastedCount = 0

        var offset = 0
        var nullIcRetries = 0

        val runner = object : Runnable {
            override fun run() {
                if (offset >= text.length) {
                    stopSimulatedTyping()
                    return
                }

                val ic = currentInputConnection
                if (ic == null) {
                    nullIcRetries++
                    if (nullIcRetries > 8) {
                        stopSimulatedTyping()
                    } else {
                        mainHandler.postDelayed(this, 60L)
                    }
                    return
                }
                nullIcRetries = 0

                val cp = text.codePointAt(offset)
                val charCount = Character.charCount(cp)
                val piece = text.substring(offset, offset + charCount)
                offset += charCount

                if (piece == "\n") {
                    ic.finishComposingText()
                    val committed = ic.commitText("\n", 1)
                    if (!committed) {
                        sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
                    }
                    undoPastedCount += 1
                } else {
                    ic.commitText(piece, 1)
                    undoPastedCount += piece.length
                }

                val baseDelay = when (typingSpeed) {
                    0 -> (14L..30L).random()
                    2 -> (60L..125L).random()
                    else -> (26L..62L).random()
                }
                val pause = when (piece) {
                    "\n" -> when (typingSpeed) {
                        0 -> (65L..110L).random()
                        2 -> (150L..240L).random()
                        else -> (95L..160L).random()
                    }
                    " ", ",", ".", "!", "?", ";", ":" -> when (typingSpeed) {
                        0 -> (18L..40L).random()
                        2 -> (65L..130L).random()
                        else -> (35L..80L).random()
                    }
                    else -> 0L
                }

                mainHandler.postDelayed(this, baseDelay + pause)
            }
        }

        typingRunnable = runner
        mainHandler.post(runner)
    }

    private fun stopSimulatedTyping() {
        typingRunnable?.let { mainHandler.removeCallbacks(it) }
        typingRunnable = null
        typingPackageName = null
        typingFieldId = -1
    }

    private fun updateClipboardHeader() {
        val inChunkMode = chunkTargetText != null
        btnClipBack.text = if (inChunkMode) "← Danh sách" else "← Phím"
        btnClipHumanToggle.text = if (humanPasteEnabled) "Gõ người: BẬT" else "Gõ người: TẮT"
        btnClipHumanToggle.setBackgroundResource(
            if (humanPasteEnabled) R.drawable.bg_key_accent else R.drawable.bg_key_special
        )
        btnClipSpeed.text = "Tốc: ${Prefs.speedLabel(typingSpeed)}"
        chunkActionBar.visibility = if (inChunkMode) View.VISIBLE else View.GONE
        if (inChunkMode) {
            btnChunkModeToggle.text = if (chunkByLine) "Chia: Dòng" else "Chia: Đoạn"
            btnChunkSelectAll.text =
                if (selectedChunkIndices.size == currentChunks.size && currentChunks.isNotEmpty()) {
                    "Bỏ chọn"
                } else {
                    "Chọn hết"
                }
            btnChunkPasteSelected.text = "Dán đã chọn (${selectedChunkIndices.size})"
        }
    }

    private fun splitForSelection(text: String, byLine: Boolean): List<String> {
        val clean = normalizeNewlines(text)
        if (byLine) {
            val lines = clean.split("\n").filter { it.isNotBlank() }
            if (lines.size >= 2) return lines
        } else {
            val paragraphs = clean.split(Regex("\n\\s*\n")).map { it.trim() }.filter { it.isNotEmpty() }
            if (paragraphs.size >= 2) return paragraphs

            val sentences = clean.split(Regex("(?<=[.!?;])\\s+")).map { it.trim() }.filter { it.isNotEmpty() }
            if (sentences.size >= 2) return sentences

            val lines = clean.split("\n").filter { it.isNotBlank() }
            if (lines.size >= 2) return lines
        }

        val words = clean.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.size <= 6) return listOf(clean)

        val chunks = mutableListOf<String>()
        val cur = StringBuilder()
        for (w in words) {
            if (cur.isNotEmpty() && cur.length + w.length + 1 > 42) {
                chunks.add(cur.toString())
                cur.clear()
            }
            if (cur.isNotEmpty()) cur.append(' ')
            cur.append(w)
        }
        if (cur.isNotEmpty()) chunks.add(cur.toString())
        return chunks
    }

    private fun renderClipboardPanel() {
        clipboardListContainer.removeAllViews()

        val targetForChunks = chunkTargetText
        if (targetForChunks != null) {
            currentChunks = splitForSelection(targetForChunks, chunkByLine)
            updateClipboardHeader()

            for ((idx, chunk) in currentChunks.withIndex()) {
                val isSelected = selectedChunkIndices.contains(idx)
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setBackgroundResource(
                        if (isSelected) R.drawable.bg_key_accent else R.drawable.bg_card
                    )
                    setPadding(dp(10), dp(8), dp(8), dp(8))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(6) }
                }

                val check = TextView(this).apply {
                    text = if (isSelected) "☑" else "☐"
                    setTextColor(
                        if (isSelected) Color.WHITE else ContextCompat.getColor(context, R.color.kb_text_secondary)
                    )
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                    setPadding(0, 0, dp(8), 0)
                }

                val body = TextView(this).apply {
                    text = chunk
                    maxLines = 4
                    ellipsize = TextUtils.TruncateAt.END
                    setTextColor(
                        if (isSelected) Color.WHITE else ContextCompat.getColor(context, R.color.kb_text_primary)
                    )
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }

                val quickOne = makeSmallClipAction("Dán", isAccent = !isSelected) {
                    vibrateClick()
                    chunkTargetText = null
                    selectedChunkIndices.clear()
                    dispatchPaste(chunk)
                }

                card.addView(check)
                card.addView(body)
                card.addView(quickOne)

                card.setOnClickListener {
                    vibrateClick()
                    if (selectedChunkIndices.contains(idx)) {
                        selectedChunkIndices.remove(idx)
                    } else {
                        selectedChunkIndices.add(idx)
                    }
                    renderClipboardPanel()
                }
                clipboardListContainer.addView(card)
            }
            return
        }

        currentChunks = emptyList()
        updateClipboardHeader()

        if (clipEntries.isEmpty()) {
            val empty = TextView(this).apply {
                text = "Chưa có gì trong bộ nhớ tạm.\nSao chép văn bản rồi bấm ↻ Lấy."
                gravity = Gravity.CENTER
                setTextColor(ContextCompat.getColor(context, R.color.kb_text_secondary))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setPadding(dp(16), dp(36), dp(16), dp(16))
            }
            clipboardListContainer.addView(empty)
            return
        }

        for (entry in clipEntries.toList()) {
            val item = entry.text
            val lineCount = item.count { it == '\n' } + 1
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundResource(R.drawable.bg_card)
                setPadding(dp(10), dp(8), dp(10), dp(8))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6) }
            }

            val preview = TextView(this).apply {
                text = if (entry.pinned) "📌 $item" else item
                maxLines = 3
                ellipsize = TextUtils.TruncateAt.END
                setTextColor(ContextCompat.getColor(context, R.color.kb_text_primary))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setOnClickListener {
                    vibrateClick()
                    dispatchPaste(item)
                }
            }
            card.addView(preview)

            val footer = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(6) }
            }

            val meta = TextView(this).apply {
                text = "$lineCount dòng • ${item.length} kt"
                setTextColor(ContextCompat.getColor(context, R.color.kb_text_secondary))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            footer.addView(meta)

            val btnPin = makeSmallClipAction(if (entry.pinned) "Bỏ ghim" else "Ghim", isAccent = false) {
                vibrateClick()
                val idx = clipEntries.indexOfFirst { it.text == item }
                if (idx >= 0) {
                    clipEntries[idx] = entry.copy(pinned = !entry.pinned)
                    sortAndTrimClips()
                    renderClipboardPanel()
                }
            }
            footer.addView(btnPin)

            if (item.length > 20 || lineCount > 1) {
                val btnSplit = makeSmallClipAction("Chọn phần", isAccent = false) {
                    vibrateClick()
                    chunkTargetText = item
                    chunkByLine = false
                    selectedChunkIndices.clear()
                    renderClipboardPanel()
                }
                footer.addView(btnSplit)
            }

            val btnPasteItem = makeSmallClipAction("Dán", isAccent = true) {
                vibrateClick()
                dispatchPaste(item)
            }
            footer.addView(btnPasteItem)

            val btnDelete = makeSmallClipAction("✕", isAccent = false) {
                vibrateClick()
                clipEntries.removeAll { it.text == item }
                if (lastCapturedClip == item) lastCapturedClip = ""
                Prefs.saveClipEntries(this, clipEntries)
                renderClipboardPanel()
            }
            footer.addView(btnDelete)

            card.addView(footer)
            clipboardListContainer.addView(card)
        }
    }

    private fun makeSmallClipAction(
        label: String,
        isAccent: Boolean,
        onClick: () -> Unit
    ): TextView {
        return TextView(this).apply {
            text = label
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setTextColor(
                if (isAccent) Color.WHITE else ContextCompat.getColor(context, R.color.kb_text_primary)
            )
            setBackgroundResource(
                if (isAccent) R.drawable.bg_key_accent else R.drawable.bg_key_normal
            )
            setPadding(dp(8), dp(4), dp(8), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                dp(28)
            ).apply { marginStart = dp(5) }
            setOnClickListener { onClick() }
        }
    }

    // ==================== CURSOR NAVIGATION ====================

    private fun moveCursor(keyCode: Int, forceNoSelect: Boolean = false) {
        commitComposing()
        val ic = currentInputConnection ?: return
        if (isCursorSelecting && !forceNoSelect) {
            val now = SystemClock.uptimeMillis()
            ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0, KeyEvent.META_SHIFT_ON))
            ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0, KeyEvent.META_SHIFT_ON))
        } else {
            sendDownUpKeyEvents(keyCode)
        }
    }

    // ==================== KEYBOARD RENDERING ====================

    private fun buildNumberRow() {
        rowNumbers.removeAllViews()
        val nums = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
        for (n in nums) {
            val key = createKeyView(n, weight = 1f, isSpecial = false, textSizeSp = 15f)
            key.setOnClickListener {
                vibrateClick()
                showKeyPopup(key, n)
                stopSimulatedTyping()
                commitComposing()
                currentInputConnection?.commitText(n, 1)
            }
            rowNumbers.addView(key)
        }
        rowNumbers.visibility = if (showNumberRow) View.VISIBLE else View.GONE
    }

    private fun renderKeyboard() {
        row1.removeAllViews()
        row2.removeAllViews()
        row3.removeAllViews()

        if (!isSymbols) {
            val r1 = listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p")
            val r2 = listOf("a", "s", "d", "f", "g", "h", "j", "k", "l")
            val r3 = listOf("z", "x", "c", "v", "b", "n", "m")

            for (ch in r1) {
                val label = if (shiftState > 0) ch.uppercase() else ch
                val hint = if (longPressSymbolsEnabled) secondaryHints[ch].orEmpty() else ""
                val key = createKeyView(label, weight = 1f, hintText = hint)
                bindLetterKeyEvents(key, label[0], hint)
                row1.addView(key)
            }

            addSpacer(row2, 0.45f)
            for (ch in r2) {
                val label = if (shiftState > 0) ch.uppercase() else ch
                val hint = if (longPressSymbolsEnabled) secondaryHints[ch].orEmpty() else ""
                val key = createKeyView(label, weight = 1f, hintText = hint)
                bindLetterKeyEvents(key, label[0], hint)
                row2.addView(key)
            }
            addSpacer(row2, 0.45f)

            val shiftLabel = when (shiftState) {
                2 -> "⇪"
                1 -> "⬆"
                else -> "⇧"
            }
            val shiftKey = createKeyView(
                shiftLabel,
                weight = 1.45f,
                isSpecial = shiftState == 0,
                isAccent = shiftState > 0,
                textSizeSp = 18f
            )
            shiftKey.setOnClickListener {
                vibrateClick()
                val now = System.currentTimeMillis()
                shiftState = when {
                    shiftState == 1 && (now - lastShiftTapTime) < 350L -> 2
                    shiftState == 0 -> 1
                    else -> 0
                }
                lastShiftTapTime = now
                renderKeyboard()
            }
            row3.addView(shiftKey)

            for (ch in r3) {
                val label = if (shiftState > 0) ch.uppercase() else ch
                val hint = if (longPressSymbolsEnabled) secondaryHints[ch].orEmpty() else ""
                val key = createKeyView(label, weight = 1f, hintText = hint)
                bindLetterKeyEvents(key, label[0], hint)
                row3.addView(key)
            }

            row3.addView(createBackspaceKey(weight = 1.45f))
        } else {
            val r1 = if (!isMoreSymbols) {
                listOf("@", "#", "$", "_", "&", "-", "+", "(", ")", "/")
            } else {
                listOf("~", "`", "|", "•", "√", "π", "÷", "×", "{", "}")
            }
            val r2 = if (!isMoreSymbols) {
                listOf("*", "\"", "'", ":", ";", "!", "?", "%", "=")
            } else {
                listOf("£", "€", "¥", "^", "°", "[", "]", "\\", "<")
            }
            val r3 = if (!isMoreSymbols) {
                listOf("1234", "(", ")", "-", "_", "/", ":")
            } else {
                listOf(">", "©", "®", "™", "✓", "«", "»")
            }

            for (sym in r1) {
                val key = createKeyView(sym, weight = 1f, textSizeSp = 17f)
                key.setOnClickListener { showKeyPopup(key, sym); onSymbolPressed(sym) }
                row1.addView(key)
            }

            addSpacer(row2, 0.4f)
            for (sym in r2) {
                val key = createKeyView(sym, weight = 1f, textSizeSp = 17f)
                key.setOnClickListener { showKeyPopup(key, sym); onSymbolPressed(sym) }
                row2.addView(key)
            }
            addSpacer(row2, 0.4f)

            val moreBtn = createKeyView(
                if (isMoreSymbols) "123" else "=\\<",
                weight = 1.45f,
                isSpecial = true,
                textSizeSp = 13f
            )
            moreBtn.setOnClickListener {
                vibrateClick()
                isMoreSymbols = !isMoreSymbols
                renderKeyboard()
            }
            row3.addView(moreBtn)

            for (sym in r3) {
                if (sym == "1234") {
                    val numBtn = createKeyView("1234", weight = 1.2f, isSpecial = true, textSizeSp = 12f)
                    numBtn.setOnClickListener {
                        vibrateClick()
                        showPanel(Panel.NUMPAD)
                    }
                    row3.addView(numBtn)
                } else {
                    val key = createKeyView(sym, weight = 1f, textSizeSp = 17f)
                    key.setOnClickListener { showKeyPopup(key, sym); onSymbolPressed(sym) }
                    row3.addView(key)
                }
            }

            row3.addView(createBackspaceKey(weight = 1.45f))
        }

        renderBottomRow()
    }

    private fun bindLetterKeyEvents(key: KeyButton, ch: Char, hint: String) {
        key.setOnClickListener {
            showKeyPopup(key, ch.toString())
            onLetterPressed(ch)
        }
        if (hint.isNotEmpty()) {
            key.setOnLongClickListener {
                vibrateClick(22L)
                showKeyPopup(key, hint)
                onSymbolPressed(hint)
                true
            }
        }
    }

    private fun renderBottomRow() {
        rowBottom.removeAllViews()

        val modeKey = createKeyView(
            if (isSymbols) "ABC" else "?123",
            weight = 1.35f,
            isSpecial = true,
            textSizeSp = 13.5f
        )
        modeKey.setOnClickListener {
            vibrateClick()
            commitComposing()
            isSymbols = !isSymbols
            isMoreSymbols = false
            renderKeyboard()
        }
        rowBottom.addView(modeKey)

        // Emoji key (like Gboard)
        val emojiKey = createKeyView("😊", weight = 0.95f, isSpecial = true, textSizeSp = 16f)
        emojiKey.setOnClickListener {
            vibrateClick()
            commitComposing()
            showPanel(Panel.EMOJI)
        }
        rowBottom.addView(emojiKey)

        // Globe / quick switch IME key
        val globeKey = createKeyView("🌐", weight = 0.9f, isSpecial = true, textSizeSp = 15f)
        globeKey.setOnClickListener {
            vibrateClick()
            commitComposing()
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showInputMethodPicker()
        }
        rowBottom.addView(globeKey)

        // Spacebar with Gboard Glide Cursor Control + Double-Space Period + Long-press IME Switch
        val spaceLabel = if (telexEnabled) "NghiaBoard • VI" else "NghiaBoard • EN"
        val spaceKey = createKeyView(spaceLabel, weight = 4.1f, isSpecial = false, textSizeSp = 12.5f)
        spaceKey.setTextColor(
            if (bgEnabled || liquidGlassEnabled) Color.WHITE else ContextCompat.getColor(this, R.color.kb_text_secondary)
        )
        attachSpacebarGestures(spaceKey)
        rowBottom.addView(spaceKey)

        // Period key with Long-press Quick Punctuation strip
        val dotKey = createKeyView(".", weight = 0.95f, isSpecial = true, textSizeSp = 18f, hintText = "…")
        dotKey.setOnClickListener {
            vibrateClick()
            stopSimulatedTyping()
            commitComposing()
            currentInputConnection?.commitText(".", 1)
        }
        dotKey.setOnLongClickListener {
            vibrateClick(20L)
            showingQuickPunctuation = true
            updateTopStrip()
            true
        }
        rowBottom.addView(dotKey)

        val enterLabel = getActionLabel(currentInputEditorInfo)
        val enterKey = createKeyView(
            enterLabel,
            weight = 1.65f,
            isSpecial = false,
            isAccent = true,
            textSizeSp = 15.5f
        )
        enterKey.setOnClickListener {
            vibrateClick()
            stopSimulatedTyping()
            handleEnterAction()
        }
        rowBottom.addView(enterKey)
    }

    private fun attachSpacebarGestures(spaceKey: TextView) {
        var downX = 0f
        var lastCursorX = 0f
        var isGliding = false
        var longPressed = false
        val stepPx = dp(14).toFloat()
        val thresholdPx = dp(16).toFloat()

        val longPressRunner = Runnable {
            longPressed = true
            vibrateClick(24L)
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showInputMethodPicker()
        }

        spaceKey.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    v.isPressed = true
                    downX = event.x
                    lastCursorX = event.x
                    isGliding = false
                    longPressed = false
                    mainHandler.removeCallbacks(longPressRunner)
                    mainHandler.postDelayed(longPressRunner, 550L)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val totalDx = event.x - downX
                    if (!isGliding && abs(totalDx) > thresholdPx) {
                        isGliding = true
                        mainHandler.removeCallbacks(longPressRunner)
                        stopSimulatedTyping()
                        commitComposing()
                    }
                    if (isGliding) {
                        val delta = event.x - lastCursorX
                        if (abs(delta) >= stepPx) {
                            val steps = (delta / stepPx).toInt()
                            val keyCode = if (steps > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
                            repeat(abs(steps)) { moveCursor(keyCode, forceNoSelect = true) }
                            lastCursorX += steps * stepPx
                            vibrateClick(6L)
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    v.isPressed = false
                    mainHandler.removeCallbacks(longPressRunner)
                    if (!isGliding && !longPressed) {
                        handleSpaceTap()
                    }
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    v.isPressed = false
                    mainHandler.removeCallbacks(longPressRunner)
                    true
                }
                else -> false
            }
        }
    }

    private fun handleSpaceTap() {
        vibrateClick()
        stopSimulatedTyping()
        showingQuickPunctuation = false
        val wasComposing = composing.isNotEmpty()
        commitComposing()
        val ic = currentInputConnection ?: return

        val now = System.currentTimeMillis()
        if (doubleSpacePeriodEnabled && !wasComposing && (now - lastSpaceTapTime) < 360L) {
            val before = ic.getTextBeforeCursor(3, 0)?.toString().orEmpty()
            if (before.length >= 2 && before.endsWith(" ") && before[before.length - 2].isLetterOrDigit()) {
                ic.deleteSurroundingText(1, 0)
                ic.commitText(". ", 1)
                lastSpaceTapTime = 0L
                if (shiftState == 0 && shouldAutoCap(currentInputEditorInfo)) {
                    shiftState = 1
                    renderKeyboard()
                }
                return
            }
        }

        ic.commitText(" ", 1)
        lastSpaceTapTime = now
        if (shiftState == 0 && shouldAutoCap(currentInputEditorInfo)) {
            shiftState = 1
            renderKeyboard()
        }
    }

    private fun createBackspaceKey(weight: Float): KeyButton {
        val bk = createKeyView("⌫", weight = weight, isSpecial = true, textSizeSp = 18f)
        var downX = 0f
        var lastSwipeX = 0f
        var isSwipingDelete = false
        val swipeThreshold = dp(24).toFloat()
        val wordStepPx = dp(24).toFloat()
        val swipedAccumulator = StringBuilder()

        bk.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    v.isPressed = true
                    downX = event.x
                    lastSwipeX = event.x
                    isSwipingDelete = false
                    swipedAccumulator.clear()
                    vibrateClick()
                    stopSimulatedTyping()
                    handleBackspace()
                    isDeletingHeld = true
                    mainHandler.removeCallbacks(deleteRunnable)
                    mainHandler.postDelayed(deleteRunnable, 420L)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val movedLeft = downX - event.x
                    if (!isSwipingDelete && movedLeft > swipeThreshold) {
                        isSwipingDelete = true
                        isDeletingHeld = false
                        mainHandler.removeCallbacks(deleteRunnable)
                        commitComposing()
                    }
                    if (isSwipingDelete) {
                        val deltaLeft = lastSwipeX - event.x
                        if (deltaLeft >= wordStepPx) {
                            val steps = (deltaLeft / wordStepPx).toInt()
                            repeat(steps) {
                                val removed = deleteOneWordBeforeCursor()
                                if (removed.isNotEmpty()) {
                                    swipedAccumulator.insert(0, removed)
                                }
                            }
                            lastSwipeX -= steps * wordStepPx
                            vibrateClick(10L)
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.isPressed = false
                    isDeletingHeld = false
                    mainHandler.removeCallbacks(deleteRunnable)
                    if (isSwipingDelete && swipedAccumulator.isNotEmpty()) {
                        undoDeletedText = swipedAccumulator.toString()
                        undoPastedCount = 0
                    }
                    true
                }
                else -> false
            }
        }
        return bk
    }

    private fun deleteOneWordBeforeCursor(): String {
        val ic = currentInputConnection ?: return ""
        val before = ic.getTextBeforeCursor(60, 0)?.toString().orEmpty()
        if (before.isEmpty()) return ""

        var idx = before.length
        while (idx > 0 && before[idx - 1].isWhitespace()) idx--
        while (idx > 0 && !before[idx - 1].isWhitespace()) idx--

        val deleteLen = before.length - idx
        if (deleteLen <= 0) return ""

        val removed = before.substring(idx)
        ic.deleteSurroundingText(deleteLen, 0)
        return removed
    }

    private fun createKeyView(
        label: String,
        weight: Float,
        isSpecial: Boolean = false,
        isAccent: Boolean = false,
        textSizeSp: Float = 18f,
        hintText: String = ""
    ): KeyButton {
        val tv = KeyButton(this)
        val lp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, weight)
        val m = dp(2)
        lp.setMargins(m, 0, m, 0)
        tv.layoutParams = lp
        tv.text = label
        tv.hintLabel = hintText
        tv.springBounceEnabled = springBounceEnabled
        tv.hintColor = if (bgEnabled || liquidGlassEnabled) Color.argb(210, 235, 242, 255) else ContextCompat.getColor(this, R.color.kb_text_secondary)
        tv.gravity = Gravity.CENTER
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
        tv.setTextColor(
            if (isAccent || bgEnabled || liquidGlassEnabled) Color.WHITE else ContextCompat.getColor(this, R.color.kb_text_primary)
        )
        tv.background = makeKeyDrawable(isSpecial = isSpecial, isAccent = isAccent, targetView = tv)
        applyTextReadability(tv)
        tv.isClickable = true
        tv.isFocusable = false
        return tv
    }

    private fun addSpacer(row: LinearLayout, weight: Float) {
        val v = View(this)
        v.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, weight)
        row.addView(v)
    }

    // ==================== INPUT LOGIC ====================

    private fun onLetterPressed(ch: Char) {
        vibrateClick()
        stopSimulatedTyping()
        showingQuickPunctuation = false
        val ic = currentInputConnection ?: return

        if (telexEnabled) {
            rawComposing.append(ch)
            val updated = VietnameseTelex.process(composing.toString(), ch)
            composing.clear()
            composing.append(updated)
            ic.setComposingText(composing.toString(), 1)
            updateTopStrip()
        } else {
            rawComposing.append(ch)
            composing.append(ch)
            ic.setComposingText(composing.toString(), 1)
            updateTopStrip()
        }

        if (shiftState == 1) {
            shiftState = 0
            renderKeyboard()
        }
    }

    private fun onSymbolPressed(sym: String) {
        vibrateClick()
        stopSimulatedTyping()
        showingQuickPunctuation = false
        commitComposing()
        currentInputConnection?.commitText(sym, 1)
    }

    private fun handleBackspace() {
        val ic = currentInputConnection ?: return
        if (composing.isNotEmpty()) {
            composing.deleteCharAt(composing.length - 1)
            if (rawComposing.isNotEmpty()) {
                rawComposing.deleteCharAt(rawComposing.length - 1)
            }
            if (composing.isEmpty()) {
                rawComposing.clear()
                ic.setComposingText("", 1)
                ic.finishComposingText()
            } else {
                ic.setComposingText(composing.toString(), 1)
            }
            updateTopStrip()
        } else {
            val selected = ic.getSelectedText(0)
            if (!selected.isNullOrEmpty()) {
                undoDeletedText = selected.toString()
                undoPastedCount = 0
                ic.commitText("", 1)
            } else {
                ic.deleteSurroundingText(1, 0)
            }
        }
    }

    private fun clearComposingBuffers() {
        composing.clear()
        rawComposing.clear()
    }

    private fun commitComposing() {
        if (composing.isNotEmpty()) {
            currentInputConnection?.finishComposingText()
            clearComposingBuffers()
            if (::rootView.isInitialized) {
                updateTopStrip()
            }
        }
    }

    private fun handleEnterAction() {
        commitComposing()
        val ic = currentInputConnection ?: return
        val info = currentInputEditorInfo
        val actionId = (info?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
        val isMultiLine = ((info?.inputType ?: 0) and InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0

        if (!isMultiLine && actionId != EditorInfo.IME_ACTION_NONE && actionId != EditorInfo.IME_ACTION_UNSPECIFIED) {
            ic.performEditorAction(actionId)
        } else {
            ic.commitText("\n", 1)
        }
    }

    private fun getActionLabel(info: EditorInfo?): String {
        val actionId = (info?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
        return when (actionId) {
            EditorInfo.IME_ACTION_SEARCH -> "Tìm"
            EditorInfo.IME_ACTION_SEND -> "Gửi"
            EditorInfo.IME_ACTION_GO -> "Đi"
            EditorInfo.IME_ACTION_NEXT -> "Tiếp"
            EditorInfo.IME_ACTION_DONE -> "Xong"
            else -> "↵"
        }
    }

    private fun shouldAutoCap(info: EditorInfo?): Boolean {
        val ic = currentInputConnection ?: return false
        val inputType = info?.inputType ?: return false
        if ((inputType and InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT) return false
        val capsMode = ic.getCursorCapsMode(inputType)
        return capsMode != 0
    }

    private fun vibrateClick(durationMs: Long = 12L) {
        if (!vibrateEnabled) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(
                    VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                val v = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v?.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    v?.vibrate(durationMs)
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
}
