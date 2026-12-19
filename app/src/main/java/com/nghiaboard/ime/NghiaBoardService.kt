package com.nghiaboard.ime

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.text.InputType
import android.text.TextUtils
import android.util.LruCache
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.abs

class NghiaBoardService : InputMethodService() {

    private enum class Panel { KEYS, CLIPBOARD, CURSOR, EMOJI, NUMPAD, TOOLS }
    private enum class ClipTab { TEXT, IMAGES, ENTITIES }

    // Root & floating layout
    private lateinit var floatOuter: FrameLayout
    private lateinit var outerShell: LinearLayout
    private lateinit var oneHandRailLeft: LinearLayout
    private lateinit var oneHandRailRight: LinearLayout
    private lateinit var btnOneHandExpandL: TextView
    private lateinit var btnOneHandSwapL: TextView
    private lateinit var btnOneHandExpandR: TextView
    private lateinit var btnOneHandSwapR: TextView
    private lateinit var rootView: LinearLayout

    // Floating & Resize bars
    private lateinit var stripFloatBar: LinearLayout
    private lateinit var btnFloatDrag: TextView
    private lateinit var btnFloatResizeOpen: TextView
    private lateinit var btnFloatDock: TextView
    private lateinit var stripResizeBar: LinearLayout
    private lateinit var btnResizeWMinus: TextView
    private lateinit var btnResizeWPlus: TextView
    private lateinit var btnResizeHMinus: TextView
    private lateinit var btnResizeHPlus: TextView
    private lateinit var btnResizeReset: TextView
    private lateinit var btnResizeDone: TextView

    // Optional fast emoji bar
    private lateinit var stripFastEmoji: LinearLayout

    // Top strips
    private lateinit var stripToolbar: LinearLayout
    private lateinit var stripSuggestions: LinearLayout
    private lateinit var suggestionContainer: LinearLayout
    private lateinit var btnBackToToolbar: TextView
    private lateinit var stripVoice: LinearLayout
    private lateinit var tvVoiceStatus: TextView
    private lateinit var btnVoiceStop: TextView

    // Toolbar buttons
    private lateinit var btnQuickTools: TextView
    private lateinit var btnQuickCursor: TextView
    private lateinit var btnQuickClipboard: TextView
    private lateinit var btnQuickPaste: TextView
    private lateinit var btnQuickMic: TextView
    private lateinit var btnQuickUndo: TextView
    private lateinit var btnQuickLang: TextView
    private lateinit var btnQuickHide: TextView

    // Panels
    private lateinit var panelKeys: GlideContainerLayout
    private lateinit var glideTrail: GlideTrailOverlayView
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
    private lateinit var btnToolFloating: TextView
    private lateinit var btnToolResize: TextView
    private lateinit var btnToolOneHand: TextView
    private lateinit var btnToolNumpad: TextView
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
    private lateinit var clipSubTabs: LinearLayout
    private lateinit var btnClipTabText: TextView
    private lateinit var btnClipTabImages: TextView
    private lateinit var btnClipTabEntities: TextView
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

    // Runtime state
    private var activePanel = Panel.KEYS
    private var activeClipTab = ClipTab.TEXT
    private var isSymbols = false
    private var isMoreSymbols = false
    private var shiftState = 0
    private var lastShiftTapTime = 0L
    private var lastSpaceTapTime = 0L
    private var isCursorSelecting = false
    private var showingQuickPunctuation = false
    private var isResizeBarOpen = false
    private var activeEmojiTab = 1
    private var lastCommittedWord = ""
    private var freshRecentMedia: RecentMediaItem? = null
    private var dismissRecentMediaBanner = false
    private var dismissRecentClipBanner = false

    // Active language & cached settings
    private var enabledLangIds: List<String> = listOf("vi_telex")
    private var activeLang: LanguageSpec = LanguageCatalog.allLanguages.first()
    private var showNumberRow = true
    private var showEmojiKey = true
    private var showLangKey = true
    private var showCommaKey = true
    private var showPeriodKey = true
    private var showMicKey = true
    private var oneHandMode = 0
    private var kbHeightLevel = 2
    private var fontScaleLevel = 1
    private var showKeyBorders = true
    private var vibrateEnabled = true
    private var vibrateMs = 12L
    private var soundEnabled = false
    private var keyPopupEnabled = true
    private var longPressSymbolsEnabled = true
    private var doubleSpacePeriodEnabled = true
    private var autoSpaceAfterPunct = false

    // Floating state
    private var floatingMode = false
    private var floatWidthPct = 84
    private var floatOffsetX = 0
    private var floatBottomDp = 36

    // Theme & Liquid Glass state
    private var liquidGlassEnabled = true
    private var themePreset = 0
    private var glassBackdropStyle = 0
    private var glassClarityLevel = 1
    private var glassRefractionLevel = 1
    private var glassSpecularEnabled = true
    private var lowLatencyEnabled = true
    private var springBounceEnabled = true
    private var bgEnabled = false
    private var bgKeyAlphaPercent = 50
    private var loadedBgVersion = -1L
    private var loadedExtraThemeVersion = -1L
    private var bgBitmap: Bitmap? = null
    private var glassBackdrop: LiquidGlassBackdrop? = null

    // In-place key references & latency caches
    private val letterKeyViews = mutableListOf<KeyButton>()
    private var shiftKeyView: KeyButton? = null
    private var renderedLayoutSignature = ""
    private val glideParentLoc = IntArray(2)
    private val glideKeyLoc = IntArray(2)
    private var cachedVibrator: Vibrator? = null
    private val ioExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val thumbCache = LruCache<String, Bitmap>(28)
    private var mediaLoadGeneration = 0
    private var clipImageFilterMode = 0
    private var contactsLoadedOnce = false
    private var lastInternalComposingMs = 0L
    private var editorHasComposingSpan = false

    // Correction & Intelligence state
    private var suggestionStripEnabled = true
    private var autoCorrectEnabled = true
    private var autoCapEnabled = true
    private var spellCheckEnabled = true
    private var grammarCheckEnabled = true
    private var blockOffensiveEnabled = true
    private var nextWordSuggestEnabled = true
    private var contactSuggestEnabled = false
    private var smartReplyEnabled = true
    private var shorthandAutoReplace = false

    // Glide & Gestures
    private var glideTypingEnabled = true
    private var glideTrailEnabled = true
    private var gestureDeleteEnabled = true
    private var gestureCursorEnabled = true
    private val glideLetterViews = mutableListOf<Pair<KeyButton, Char>>()
    private val glideTouchedChars = mutableListOf<Char>()

    // Emoji & Clipboard prefs
    private var emojiFastBarEnabled = false
    private var emojiOnSymbolEnabled = true
    private var emojiSizeLevel = 1
    private var clipboardEnabled = true
    private var clipSuggestBarEnabled = true
    private var clipExtractEntitiesEnabled = true
    private var clipSaveScreenshotsEnabled = true
    private var humanPasteEnabled = true
    private var typingSpeed = 1

    // Loaded dictionaries / media / thumbnails
    private var shortcuts: Map<String, String> = emptyMap()
    private var learnedWords: MutableList<String> = mutableListOf()
    private var contactNames: List<String> = emptyList()
    private val panelThumbBitmaps = mutableListOf<Bitmap>()

    // Composing, typing & voice
    private val composing = StringBuilder()
    private val rawComposing = StringBuilder()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var isDeletingHeld = false
    private var typingRunnable: Runnable? = null
    private var typingPackageName: String? = null
    private var typingFieldId: Int = -1
    private var voiceHelper: VoiceInputHelper? = null
    private var audioManager: AudioManager? = null

    // Undo buffer
    private var undoDeletedText: String = ""
    private var undoPastedCount: Int = 0

    // Floating key preview bubble
    private var keyPreviewPopup: PopupWindow? = null
    private var keyPreviewText: TextView? = null
    private val hidePopupRunnable = Runnable { dismissKeyPopup() }

    // Persistent Clipboard & Multi-Part
    private val clipEntries = mutableListOf<ClipEntry>()
    private var lastCapturedClip = ""
    private var chunkTargetText: String? = null
    private var chunkByLine = false
    private var currentChunks: List<String> = emptyList()
    private val selectedChunkIndices = LinkedHashSet<Int>()
    private var clipboardManager: ClipboardManager? = null
    private val recentEmojis = mutableListOf<String>()

    private val fastEmojis = listOf("😂", "❤️", "😭", "👍", "🔥", "🥰", "😍", "🙏", "😎", "🎉")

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
        dismissRecentClipBanner = false
        if (::rootView.isInitialized) {
            if (activePanel == Panel.CLIPBOARD && chunkTargetText == null && activeClipTab != ClipTab.IMAGES) {
                renderClipboardPanel()
            } else {
                updateTopStrip()
            }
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
        cachedVibrator = resolveVibrator()
        clipImageFilterMode = V7ExtraPrefs.getImageFilterMode(this)
        clipboardManager = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        clipEntries.clear()
        clipEntries.addAll(Prefs.loadClipEntries(this))
        lastCapturedClip = clipEntries.firstOrNull()?.text.orEmpty()
        recentEmojis.clear()
        recentEmojis.addAll(Prefs.loadRecentEmojis(this))
        try {
            clipboardManager?.addPrimaryClipChangedListener(clipListener)
        } catch (_: Exception) {
        }
        voiceHelper = VoiceInputHelper(
            context = this,
            onStatus = { listening, msg ->
                if (!::rootView.isInitialized) return@VoiceInputHelper
                if (listening) {
                    tvVoiceStatus.text = msg
                    stripToolbar.visibility = View.GONE
                    stripSuggestions.visibility = View.GONE
                    stripVoice.visibility = View.VISIBLE
                } else {
                    if (msg.isNotEmpty()) {
                        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                    }
                    stripVoice.visibility = View.GONE
                    updateTopStrip()
                }
            },
            onPartialText = { partial ->
                currentInputConnection?.setComposingText(partial, 1)
            },
            onFinalText = { finalText ->
                val ic = currentInputConnection ?: return@VoiceInputHelper
                ic.finishComposingText()
                ic.setComposingText("", 1)
                ic.commitText("$finalText ", 1)
                clearComposingBuffers()
            }
        )
    }

    override fun onDestroy() {
        stopSimulatedTyping()
        voiceHelper?.stopListening()
        dismissKeyPopup()
        recycleBackdropBitmaps()
        recyclePanelThumbs()
        thumbCache.evictAll()
        ioExecutor.shutdownNow()
        try {
            clipboardManager?.removePrimaryClipChangedListener(clipListener)
        } catch (_: Exception) {
        }
        super.onDestroy()
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onComputeInsets(outInsets: Insets) {
        super.onComputeInsets(outInsets)
        if (::floatOuter.isInitialized && ::outerShell.isInitialized && floatingMode) {
            val h = floatOuter.height
            outInsets.contentTopInsets = h
            outInsets.visibleTopInsets = h
            outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_REGION
            outInsets.touchableRegion.set(
                outerShell.left,
                outerShell.top,
                outerShell.right,
                outerShell.bottom
            )
        }
    }

    override fun onCreateInputView(): View {
        loadPrefs()

        floatOuter = layoutInflater.inflate(R.layout.keyboard_view, null) as FrameLayout
        floatOuter.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

        bindViews()
        setupActions()
        setupGlideTyping()
        buildFastEmojiBar()
        applyFloatingAndOneHandLayout()
        applyKeyboardRowHeights()
        applyBackgroundThemeIfNeeded(force = true)
        buildNumberRow()
        buildNumpadPanel()
        renderKeyboard()
        updateTopStrip()
        showPanel(Panel.KEYS)

        return floatOuter
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        val oldHeight = kbHeightLevel
        val oldFont = fontScaleLevel
        val oldOneHand = oneHandMode
        val oldFloating = floatingMode
        val oldFloatW = floatWidthPct
        val oldFloatX = floatOffsetX
        val oldFloatB = floatBottomDp
        val oldLangId = activeLang.id
        val oldLowLatency = lowLatencyEnabled
        val oldSpring = springBounceEnabled
        val oldLongPress = longPressSymbolsEnabled
        val oldGlassEnabled = liquidGlassEnabled
        val oldGlassStyle = glassBackdropStyle
        val oldGlassClarity = glassClarityLevel
        val oldGlassRefract = glassRefractionLevel
        val oldGlassSpecular = glassSpecularEnabled
        val oldThemePreset = themePreset
        val oldBgEnabled = bgEnabled
        val oldBgKeyAlpha = bgKeyAlphaPercent
        val oldShowBorders = showKeyBorders

        loadPrefs()
        captureCurrentClipboard()
        checkRecentScreenshotForAutoSuggestAsync()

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
            isResizeBarOpen = false
            chunkTargetText = null
            selectedChunkIndices.clear()
            lastCommittedWord = ""

            val inputType = info?.inputType ?: 0
            val isPassword =
                (inputType and InputType.TYPE_TEXT_VARIATION_PASSWORD) == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                    (inputType and InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD) == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
                    (inputType and InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD) == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD

            shiftState = if (!isPassword && autoCapEnabled && shouldAutoCap(info)) 1 else 0
        }

        if (::rootView.isInitialized) {
            val themeStateChanged = oldGlassEnabled != liquidGlassEnabled ||
                oldGlassStyle != glassBackdropStyle ||
                oldGlassClarity != glassClarityLevel ||
                oldGlassRefract != glassRefractionLevel ||
                oldGlassSpecular != glassSpecularEnabled ||
                oldThemePreset != themePreset ||
                oldBgEnabled != bgEnabled ||
                oldBgKeyAlpha != bgKeyAlphaPercent ||
                oldShowBorders != showKeyBorders
            val bgChanged = applyBackgroundThemeIfNeeded(force = themeStateChanged)
            if (oldHeight != kbHeightLevel) applyKeyboardRowHeights()
            if (oldOneHand != oneHandMode || oldFloating != floatingMode ||
                oldFloatW != floatWidthPct || oldFloatX != floatOffsetX || oldFloatB != floatBottomDp
            ) {
                applyFloatingAndOneHandLayout()
            }
            stripFastEmoji.visibility = if (emojiFastBarEnabled) View.VISIBLE else View.GONE
            stripResizeBar.visibility = if (isResizeBarOpen) View.VISIBLE else View.GONE
            btnQuickMic.visibility = if (showMicKey) View.VISIBLE else View.GONE
            rowNumbers.visibility = if (showNumberRow) View.VISIBLE else View.GONE
            panelKeys.glideEnabled = glideTypingEnabled

            val needKeyRebuild = bgChanged ||
                oldFont != fontScaleLevel ||
                oldLangId != activeLang.id ||
                oldLowLatency != lowLatencyEnabled ||
                oldSpring != springBounceEnabled ||
                oldLongPress != longPressSymbolsEnabled ||
                letterKeyViews.isEmpty() ||
                renderedLayoutSignature != "${activeLang.layout.name}:$isSymbols:$isMoreSymbols"

            if (bgChanged || oldFont != fontScaleLevel) {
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
                if (needKeyRebuild) {
                    renderKeyboard()
                } else {
                    updateShiftVisualsInPlace()
                    renderBottomRow()
                }
                updateTopStrip()
            } else if (bgChanged) {
                renderKeyboard()
                updateTopStrip()
            }
        }
    }

    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        if (typingRunnable != null) return
        if (candidatesStart >= 0 && candidatesEnd > candidatesStart) {
            editorHasComposingSpan = true
            return
        }
        val elapsed = SystemClock.uptimeMillis() - lastInternalComposingMs
        if (candidatesStart == -1 && candidatesEnd == -1) {
            editorHasComposingSpan = false
            if (composing.isNotEmpty() && elapsed > 140L) {
                clearComposingBuffers()
                if (::rootView.isInitialized) updateTopStrip()
            }
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        commitComposing()
        dismissKeyPopup()
        voiceHelper?.stopListening()
        if (finishingInput) stopSimulatedTyping()
        isDeletingHeld = false
        mainHandler.removeCallbacks(deleteRunnable)
        super.onFinishInputView(finishingInput)
    }

    override fun onWindowHidden() {
        dismissKeyPopup()
        voiceHelper?.stopListening()
        stopSimulatedTyping()
        super.onWindowHidden()
    }

    private fun bindViews() {
        outerShell = floatOuter.findViewById(R.id.outerShell)
        oneHandRailLeft = outerShell.findViewById(R.id.oneHandRailLeft)
        oneHandRailRight = outerShell.findViewById(R.id.oneHandRailRight)
        btnOneHandExpandL = outerShell.findViewById(R.id.btnOneHandExpandL)
        btnOneHandSwapL = outerShell.findViewById(R.id.btnOneHandSwapL)
        btnOneHandExpandR = outerShell.findViewById(R.id.btnOneHandExpandR)
        btnOneHandSwapR = outerShell.findViewById(R.id.btnOneHandSwapR)
        rootView = outerShell.findViewById(R.id.keyboardRoot)

        stripFloatBar = rootView.findViewById(R.id.stripFloatBar)
        btnFloatDrag = rootView.findViewById(R.id.btnFloatDrag)
        btnFloatResizeOpen = rootView.findViewById(R.id.btnFloatResizeOpen)
        btnFloatDock = rootView.findViewById(R.id.btnFloatDock)

        stripResizeBar = rootView.findViewById(R.id.stripResizeBar)
        btnResizeWMinus = rootView.findViewById(R.id.btnResizeWMinus)
        btnResizeWPlus = rootView.findViewById(R.id.btnResizeWPlus)
        btnResizeHMinus = rootView.findViewById(R.id.btnResizeHMinus)
        btnResizeHPlus = rootView.findViewById(R.id.btnResizeHPlus)
        btnResizeReset = rootView.findViewById(R.id.btnResizeReset)
        btnResizeDone = rootView.findViewById(R.id.btnResizeDone)

        stripFastEmoji = rootView.findViewById(R.id.stripFastEmoji)

        stripToolbar = rootView.findViewById(R.id.stripToolbar)
        stripSuggestions = rootView.findViewById(R.id.stripSuggestions)
        suggestionContainer = rootView.findViewById(R.id.suggestionContainer)
        btnBackToToolbar = rootView.findViewById(R.id.btnBackToToolbar)
        stripVoice = rootView.findViewById(R.id.stripVoice)
        tvVoiceStatus = rootView.findViewById(R.id.tvVoiceStatus)
        btnVoiceStop = rootView.findViewById(R.id.btnVoiceStop)

        btnQuickTools = rootView.findViewById(R.id.btnQuickTools)
        btnQuickCursor = rootView.findViewById(R.id.btnQuickCursor)
        btnQuickClipboard = rootView.findViewById(R.id.btnQuickClipboard)
        btnQuickPaste = rootView.findViewById(R.id.btnQuickPaste)
        btnQuickMic = rootView.findViewById(R.id.btnQuickMic)
        btnQuickUndo = rootView.findViewById(R.id.btnQuickUndo)
        btnQuickLang = rootView.findViewById(R.id.btnQuickLang)
        btnQuickHide = rootView.findViewById(R.id.btnQuickHide)

        panelKeys = rootView.findViewById(R.id.panelKeys)
        glideTrail = rootView.findViewById(R.id.glideTrail)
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
        btnToolFloating = rootView.findViewById(R.id.btnToolFloating)
        btnToolResize = rootView.findViewById(R.id.btnToolResize)
        btnToolOneHand = rootView.findViewById(R.id.btnToolOneHand)
        btnToolNumpad = rootView.findViewById(R.id.btnToolNumpad)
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
        clipSubTabs = rootView.findViewById(R.id.clipSubTabs)
        btnClipTabText = rootView.findViewById(R.id.btnClipTabText)
        btnClipTabImages = rootView.findViewById(R.id.btnClipTabImages)
        btnClipTabEntities = rootView.findViewById(R.id.btnClipTabEntities)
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
        enabledLangIds = Prefs.getEnabledLanguageIds(this)
        val activeId = Prefs.getActiveLanguageId(this)
        activeLang = LanguageCatalog.findById(
            if (enabledLangIds.contains(activeId)) activeId else enabledLangIds.first()
        )
        showNumberRow = Prefs.showNumberRow(this)
        showEmojiKey = Prefs.showEmojiKey(this)
        showLangKey = Prefs.showLangKey(this)
        showCommaKey = Prefs.showCommaKey(this)
        showPeriodKey = Prefs.showPeriodKey(this)
        showMicKey = Prefs.showMicKey(this)
        oneHandMode = Prefs.getOneHandMode(this)
        kbHeightLevel = Prefs.getKeyboardHeightLevel(this)
        fontScaleLevel = Prefs.getFontScaleLevel(this)
        showKeyBorders = Prefs.showKeyBorders(this)
        vibrateEnabled = Prefs.isVibrateEnabled(this)
        vibrateMs = Prefs.getVibrateMs(this).toLong()
        soundEnabled = Prefs.isSoundEnabled(this)
        keyPopupEnabled = Prefs.isKeyPopupEnabled(this)
        longPressSymbolsEnabled = Prefs.isLongPressSymbolsEnabled(this)
        doubleSpacePeriodEnabled = Prefs.isDoubleSpacePeriodEnabled(this)
        autoSpaceAfterPunct = Prefs.isAutoSpaceAfterPunctEnabled(this)

        floatingMode = Prefs.isFloatingMode(this)
        floatWidthPct = Prefs.getFloatWidthPct(this)
        floatOffsetX = Prefs.getFloatOffsetX(this)
        floatBottomDp = Prefs.getFloatBottomDp(this)

        liquidGlassEnabled = Prefs.isLiquidGlassEnabled(this)
        themePreset = Prefs.getThemePreset(this)
        glassBackdropStyle = Prefs.getGlassBackdropStyle(this)
        glassClarityLevel = Prefs.getGlassClarityLevel(this)
        glassRefractionLevel = V7ExtraPrefs.getGlassRefractionLevel(this)
        glassSpecularEnabled = V7ExtraPrefs.isGlassSpecularEnabled(this)
        lowLatencyEnabled = V7ExtraPrefs.isLowLatencyEnabled(this)
        springBounceEnabled = Prefs.isSpringBounceEnabled(this)
        bgEnabled = Prefs.isBgEnabled(this)
        bgKeyAlphaPercent = Prefs.getBgKeyAlphaPercent(this)

        suggestionStripEnabled = Prefs.isSuggestionStripEnabled(this)
        autoCorrectEnabled = Prefs.isAutoCorrectEnabled(this)
        autoCapEnabled = Prefs.isAutoCapEnabled(this)
        spellCheckEnabled = Prefs.isSpellCheckEnabled(this)
        grammarCheckEnabled = Prefs.isGrammarCheckEnabled(this)
        blockOffensiveEnabled = Prefs.isBlockOffensiveEnabled(this)
        nextWordSuggestEnabled = Prefs.isNextWordSuggestEnabled(this)
        contactSuggestEnabled = Prefs.isContactSuggestEnabled(this)
        smartReplyEnabled = Prefs.isSmartReplyEnabled(this)
        shorthandAutoReplace = Prefs.isShorthandAutoReplace(this)

        glideTypingEnabled = Prefs.isGlideTypingEnabled(this)
        glideTrailEnabled = Prefs.isGlideTrailEnabled(this)
        gestureDeleteEnabled = Prefs.isGestureDeleteEnabled(this)
        gestureCursorEnabled = Prefs.isGestureCursorEnabled(this)

        emojiFastBarEnabled = Prefs.isEmojiFastBarEnabled(this)
        emojiOnSymbolEnabled = Prefs.isEmojiOnSymbolEnabled(this)
        emojiSizeLevel = Prefs.getEmojiSizeLevel(this)
        clipboardEnabled = Prefs.isClipboardEnabled(this)
        clipSuggestBarEnabled = Prefs.isClipSuggestBarEnabled(this)
        clipExtractEntitiesEnabled = Prefs.isClipExtractEntitiesEnabled(this)
        clipSaveScreenshotsEnabled = Prefs.isClipSaveScreenshotsEnabled(this)
        humanPasteEnabled = Prefs.isHumanPasteEnabled(this)
        typingSpeed = Prefs.getTypingSpeed(this)

        shortcuts = Prefs.loadShortcuts(this)
        if (learnedWords.isEmpty()) {
            learnedWords = Prefs.loadLearnedWords(this)
        }
        if (contactSuggestEnabled) {
            if (!contactsLoadedOnce && MediaAndStickerHelper.hasContactsPermission(this)) {
                contactsLoadedOnce = true
                ioExecutor.execute {
                    val loaded = MediaAndStickerHelper.loadContactFirstNames(applicationContext)
                    mainHandler.post {
                        if (contactSuggestEnabled) {
                            contactNames = loaded
                        }
                    }
                }
            }
        } else {
            contactNames = emptyList()
            contactsLoadedOnce = false
        }
    }

    // ==================== FLOATING, RESIZE & ONE-HANDED ====================

    private fun applyFloatingAndOneHandLayout() {
        val screenW = resources.displayMetrics.widthPixels
        val lp = outerShell.layoutParams as FrameLayout.LayoutParams
        if (floatingMode) {
            val w = (screenW * (floatWidthPct / 100f)).toInt().coerceIn(dp(240), screenW)
            lp.width = w
            val free = (screenW - w) / 2
            val shiftX = ((floatOffsetX / 100f) * free).toInt()
            lp.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            lp.leftMargin = shiftX.coerceAtLeast(0)
            lp.rightMargin = (-shiftX).coerceAtLeast(0)
            lp.bottomMargin = dp(floatBottomDp)
            outerShell.elevation = dp(10).toFloat()
            stripFloatBar.visibility = View.VISIBLE
            oneHandRailLeft.visibility = View.GONE
            oneHandRailRight.visibility = View.GONE
        } else {
            lp.width = ViewGroup.LayoutParams.MATCH_PARENT
            lp.gravity = Gravity.BOTTOM
            lp.leftMargin = 0
            lp.rightMargin = 0
            lp.bottomMargin = 0
            outerShell.elevation = 0f
            stripFloatBar.visibility = View.GONE
            when (oneHandMode) {
                1 -> {
                    oneHandRailLeft.visibility = View.GONE
                    oneHandRailRight.visibility = View.VISIBLE
                }
                2 -> {
                    oneHandRailLeft.visibility = View.VISIBLE
                    oneHandRailRight.visibility = View.GONE
                }
                else -> {
                    oneHandRailLeft.visibility = View.GONE
                    oneHandRailRight.visibility = View.GONE
                }
            }
        }
        outerShell.layoutParams = lp
        outerShell.requestLayout()
    }

    private fun applyKeyboardRowHeights() {
        val rowH = dp(Prefs.keyRowHeightDp(kbHeightLevel))
        val numH = dp((Prefs.keyRowHeightDp(kbHeightLevel) - 10).coerceAtLeast(30))
        rowNumbers.layoutParams = (rowNumbers.layoutParams as LinearLayout.LayoutParams).apply { height = numH }
        for (r in listOf(row1, row2, row3, rowBottom)) {
            r.layoutParams = (r.layoutParams as LinearLayout.LayoutParams).apply { height = rowH }
        }
    }

    private fun buildFastEmojiBar() {
        stripFastEmoji.removeAllViews()
        for (em in fastEmojis) {
            val tv = TextView(this).apply {
                text = em
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                setOnClickListener {
                    keyFeedback()
                    commitComposing()
                    currentInputConnection?.commitText(em, 1)
                    recordRecentEmoji(em)
                }
            }
            stripFastEmoji.addView(tv)
        }
        stripFastEmoji.visibility = if (emojiFastBarEnabled) View.VISIBLE else View.GONE
    }

    // ==================== THEME, LIQUID GLASS & GBOARD COLOR PALETTES ====================

    private fun isLightThemeActive(): Boolean = !liquidGlassEnabled && !bgEnabled && themePreset == 1

    private fun themePaletteColors(): IntArray {
        // [bg, keyNormal, keySpecial, keyAccent, textPrimary, textSecondary]
        return when (themePreset) {
            1 -> intArrayOf( // Light Gboard
                Color.parseColor("#ECEFF4"),
                Color.parseColor("#FFFFFF"),
                Color.parseColor("#D8DEE9"),
                Color.parseColor("#1A73E8"),
                Color.parseColor("#1E2433"),
                Color.parseColor("#5A6577")
            )
            2 -> intArrayOf( // Material Blue
                Color.parseColor("#0D1B2A"),
                Color.parseColor("#1B314C"),
                Color.parseColor("#13263D"),
                Color.parseColor("#38BDF8"),
                Color.parseColor("#F1F5F9"),
                Color.parseColor("#94A3B8")
            )
            3 -> intArrayOf( // Pastel Rose
                Color.parseColor("#2A1624"),
                Color.parseColor("#44243A"),
                Color.parseColor("#351B2E"),
                Color.parseColor("#F472B6"),
                Color.parseColor("#FDF2F8"),
                Color.parseColor("#F9A8D4")
            )
            4 -> intArrayOf( // Pure AMOLED Black
                Color.parseColor("#000000"),
                Color.parseColor("#141418"),
                Color.parseColor("#0D0D11"),
                Color.parseColor("#4A6CF7"),
                Color.parseColor("#F8FAFC"),
                Color.parseColor("#9CA3AF")
            )
            else -> intArrayOf( // Dark Gboard Default
                ContextCompat.getColor(this, R.color.kb_background),
                ContextCompat.getColor(this, R.color.kb_key_normal),
                ContextCompat.getColor(this, R.color.kb_key_special),
                ContextCompat.getColor(this, R.color.kb_key_accent),
                ContextCompat.getColor(this, R.color.kb_text_primary),
                ContextCompat.getColor(this, R.color.kb_text_secondary)
            )
        }
    }

    private fun recycleBackdropBitmaps() {
        val gb = glassBackdrop
        val bb = bgBitmap
        glassBackdrop = null
        bgBitmap = null
        if (gb != null) gb.recycle()
        else if (bb != null && !bb.isRecycled) bb.recycle()
    }

    private fun recyclePanelThumbs() {
        panelThumbBitmaps.forEach { if (!it.isRecycled) it.recycle() }
        panelThumbBitmaps.clear()
    }

    private fun setWindowBlurBehind(enabled: Boolean) {
        try {
            val w = window?.window ?: return
            if (enabled) {
                w.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                w.decorView.setBackgroundColor(Color.TRANSPARENT)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    w.addFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    w.attributes = w.attributes.apply { blurBehindRadius = 52 }
                    w.setBackgroundBlurRadius(52)
                }
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    w.setBackgroundBlurRadius(0)
                    w.attributes = w.attributes.apply { blurBehindRadius = 0 }
                    w.clearFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                }
            }
        } catch (_: Throwable) {
        }
    }

    private fun applyBackgroundThemeIfNeeded(force: Boolean): Boolean {
        val currentVersion = Prefs.getBgVersion(this)
        val extraVersion = V7ExtraPrefs.getExtraThemeVersion(this)
        if (!force && currentVersion == loadedBgVersion && extraVersion == loadedExtraThemeVersion) return false
        loadedBgVersion = currentVersion
        loadedExtraThemeVersion = extraVersion
        recycleBackdropBitmaps()

        if (liquidGlassEnabled) {
            // If user selected a custom photo ("Ảnh nền / Aurora" or "Xuyên thấu mờ" with photo enabled),
            // render real refractive Liquid Glass directly over their photo instead of hiding it.
            if ((glassBackdropStyle == 0 || glassBackdropStyle == 4) && bgEnabled) {
                val photo = BgImageHelper.loadBitmapSafe(Prefs.getCroppedBgFile(this), 1440)
                if (photo != null) {
                    setWindowBlurBehind(false)
                    val bd = LiquidGlassFactory.createFromPhoto(photo)
                    bgBitmap = photo
                    glassBackdrop = bd
                    outerShell.background = KeyboardBgDrawable(photo, Prefs.getBgDimPercent(this))
                    styleStaticToolbarButtons()
                    return true
                }
            }
            if (glassBackdropStyle == 4) {
                setWindowBlurBehind(true)
                outerShell.setBackgroundColor(Color.argb(76, 16, 22, 36))
                styleStaticToolbarButtons()
                return true
            }
            setWindowBlurBehind(false)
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
        val pal = themePaletteColors()
        outerShell.setBackgroundColor(pal[0])
        try {
            @Suppress("DEPRECATION")
            window?.window?.navigationBarColor = pal[0]
        } catch (_: Exception) {
        }
        styleStaticToolbarButtons()
        return true
    }

    private fun styleStaticToolbarButtons() {
        val pal = themePaletteColors()
        val textCol = if (bgEnabled || liquidGlassEnabled) Color.WHITE else pal[4]
        val specialBtns = listOf(
            btnQuickTools, btnQuickCursor, btnQuickClipboard, btnQuickMic,
            btnQuickUndo, btnQuickLang, btnQuickHide, btnBackToToolbar
        )
        for (btn in specialBtns) {
            btn.background = makeKeyDrawable(isSpecial = true, isAccent = false, targetView = btn)
            btn.setTextColor(textCol)
            applyTextReadability(btn)
        }
        btnQuickPaste.background = makeKeyDrawable(isSpecial = false, isAccent = true, targetView = btnQuickPaste)
        btnQuickPaste.setTextColor(Color.WHITE)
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
        if (liquidGlassEnabled && targetView != null && ::outerShell.isInitialized) {
            val photoTintScale = if (bgEnabled) {
                val base = 0.16f + (bgKeyAlphaPercent / 100f) * 0.84f
                if (glassBackdropStyle == 4) base * 0.72f else base
            } else if (glassBackdropStyle == 4) {
                0.78f
            } else {
                1f
            }
            return LiquidGlassKeyDrawable(
                shellView = outerShell,
                keyView = targetView,
                backdropProvider = { glassBackdrop },
                isSpecial = isSpecial,
                isAccent = isAccent,
                clarityLevel = glassClarityLevel,
                cornerRadiusPx = dp(8).toFloat(),
                refractionLevel = glassRefractionLevel,
                specularEnabled = glassSpecularEnabled && showKeyBorders,
                tintScale = photoTintScale
            )
        }

        val pal = themePaletteColors()
        val normalBase = when {
            isAccent -> pal[3]
            isSpecial -> pal[2]
            else -> pal[1]
        }
        val pressedBase = if (isAccent) ContextCompat.getColor(this, R.color.kb_key_accent_pressed)
        else pal[3]

        val alphaNorm = when {
            bgEnabled -> {
                val basePct = if (isAccent) maxOf(bgKeyAlphaPercent, 72) else bgKeyAlphaPercent
                ((basePct / 100f) * 255f).toInt().coerceIn(0, 255)
            }
            !showKeyBorders && !isAccent -> 0
            else -> 255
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
            } else if (isLightThemeActive() && showKeyBorders && !isAccent) {
                setStroke(dp(1), Color.parseColor("#CBD5E1"))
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

    // ==================== GLIDE TYPING (SWIPE TO TYPE) ====================

    private fun setupGlideTyping() {
        panelKeys.glideEnabled = glideTypingEnabled
        panelKeys.canStartGlideAt = { x, y ->
            !isSymbols && activePanel == Panel.KEYS && findLetterKeyAt(x, y) != null
        }
        panelKeys.onGlidePoint = { x, y ->
            if (glideTrailEnabled) glideTrail.addPoint(x, y)
            val hit = findLetterKeyAt(x, y)
            if (hit != null) {
                if (glideTouchedChars.isEmpty() || glideTouchedChars.last() != hit.lowercaseChar()) {
                    glideTouchedChars.add(hit.lowercaseChar())
                }
            }
        }
        panelKeys.onGlideEnd = {
            glideTrail.clearTrail()
            if (glideTouchedChars.size >= 2) {
                val matched = TextIntelligence.matchGlidePath(
                    touchedKeys = glideTouchedChars,
                    learnedWords = learnedWords,
                    shortcuts = shortcuts,
                    blockOffensive = blockOffensiveEnabled
                )
                if (!matched.isNullOrEmpty()) {
                    keyFeedback()
                    commitComposing()
                    val finalWord = if (shiftState > 0) {
                        matched.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
                    } else matched
                    currentInputConnection?.commitText("$finalWord ", 1)
                    lastCommittedWord = finalWord
                    rememberLearnedWordInMemory(finalWord)
                    if (shiftState == 1) {
                        shiftState = 0
                        updateShiftVisualsInPlace()
                    }
                    updateTopStrip()
                }
            }
            glideTouchedChars.clear()
        }
    }

    private fun findLetterKeyAt(x: Float, y: Float): Char? {
        panelKeys.getLocationInWindow(glideParentLoc)
        val absX = glideParentLoc[0] + x
        val absY = glideParentLoc[1] + y
        for ((btn, ch) in glideLetterViews) {
            if (!btn.isShown) continue
            btn.getLocationInWindow(glideKeyLoc)
            if (absX >= glideKeyLoc[0] && absX <= glideKeyLoc[0] + btn.width &&
                absY >= glideKeyLoc[1] && absY <= glideKeyLoc[1] + btn.height
            ) {
                return ch
            }
        }
        return null
    }

    // ==================== ACTIONS & LISTENERS ====================

    private fun setupActions() {
        // Floating drag bar
        var dragStartX = 0f
        var dragStartY = 0f
        var startOffX = 0
        var startBotDp = 0
        btnFloatDrag.setOnTouchListener { _, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    dragStartX = ev.rawX
                    dragStartY = ev.rawY
                    startOffX = floatOffsetX
                    startBotDp = floatBottomDp
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.rawX - dragStartX
                    val dy = dragStartY - ev.rawY
                    val screenW = resources.displayMetrics.widthPixels.coerceAtLeast(1)
                    val deltaPct = ((dx / (screenW * 0.25f)) * 100f).toInt()
                    floatOffsetX = (startOffX + deltaPct).coerceIn(-100, 100)
                    val deltaDp = (dy / resources.displayMetrics.density).toInt()
                    floatBottomDp = (startBotDp + deltaDp).coerceIn(0, 260)
                    applyFloatingAndOneHandLayout()
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    Prefs.setFloatOffsetX(this, floatOffsetX)
                    Prefs.setFloatBottomDp(this, floatBottomDp)
                    true
                }
                else -> false
            }
        }

        btnFloatResizeOpen.setOnClickListener {
            keyFeedback()
            isResizeBarOpen = !isResizeBarOpen
            stripResizeBar.visibility = if (isResizeBarOpen) View.VISIBLE else View.GONE
        }
        btnFloatDock.setOnClickListener {
            keyFeedback()
            floatingMode = false
            Prefs.setFloatingMode(this, false)
            applyFloatingAndOneHandLayout()
        }

        // Resize Bar
        btnResizeWMinus.setOnClickListener {
            keyFeedback()
            if (!floatingMode) {
                floatingMode = true
                Prefs.setFloatingMode(this, true)
            }
            floatWidthPct = (floatWidthPct - 5).coerceAtLeast(65)
            Prefs.setFloatWidthPct(this, floatWidthPct)
            applyFloatingAndOneHandLayout()
        }
        btnResizeWPlus.setOnClickListener {
            keyFeedback()
            floatWidthPct = (floatWidthPct + 5).coerceAtMost(100)
            Prefs.setFloatWidthPct(this, floatWidthPct)
            if (floatWidthPct >= 100) {
                floatingMode = false
                Prefs.setFloatingMode(this, false)
            }
            applyFloatingAndOneHandLayout()
        }
        btnResizeHMinus.setOnClickListener {
            keyFeedback()
            kbHeightLevel = (kbHeightLevel - 1).coerceAtLeast(0)
            Prefs.setKeyboardHeightLevel(this, kbHeightLevel)
            applyKeyboardRowHeights()
        }
        btnResizeHPlus.setOnClickListener {
            keyFeedback()
            kbHeightLevel = (kbHeightLevel + 1).coerceAtMost(4)
            Prefs.setKeyboardHeightLevel(this, kbHeightLevel)
            applyKeyboardRowHeights()
        }
        btnResizeReset.setOnClickListener {
            keyFeedback()
            Prefs.resetSizeAndFloatingToDefault(this)
            loadPrefs()
            applyKeyboardRowHeights()
            applyFloatingAndOneHandLayout()
            renderKeyboard()
            Toast.makeText(this, "Đã đặt lại kích thước mặc định", Toast.LENGTH_SHORT).show()
        }
        btnResizeDone.setOnClickListener {
            keyFeedback()
            isResizeBarOpen = false
            stripResizeBar.visibility = View.GONE
        }

        // One-handed rail controls
        val expandAction = View.OnClickListener {
            keyFeedback()
            oneHandMode = 0
            Prefs.setOneHandMode(this, 0)
            applyFloatingAndOneHandLayout()
        }
        btnOneHandExpandL.setOnClickListener(expandAction)
        btnOneHandExpandR.setOnClickListener(expandAction)
        btnOneHandSwapL.setOnClickListener {
            keyFeedback()
            oneHandMode = 1
            Prefs.setOneHandMode(this, 1)
            applyFloatingAndOneHandLayout()
        }
        btnOneHandSwapR.setOnClickListener {
            keyFeedback()
            oneHandMode = 2
            Prefs.setOneHandMode(this, 2)
            applyFloatingAndOneHandLayout()
        }

        // Top toolbar
        btnQuickTools.setOnClickListener {
            keyFeedback()
            commitComposing()
            if (activePanel == Panel.TOOLS) showPanel(Panel.KEYS) else {
                updateToolsPanelLabels()
                showPanel(Panel.TOOLS)
            }
        }
        btnQuickCursor.setOnClickListener {
            keyFeedback()
            commitComposing()
            showPanel(if (activePanel == Panel.CURSOR) Panel.KEYS else Panel.CURSOR)
        }
        btnQuickClipboard.setOnClickListener {
            keyFeedback()
            commitComposing()
            captureCurrentClipboard()
            chunkTargetText = null
            selectedChunkIndices.clear()
            if (activePanel == Panel.CLIPBOARD) showPanel(Panel.KEYS) else {
                showPanel(Panel.CLIPBOARD)
                renderClipboardPanel()
            }
        }
        btnQuickPaste.setOnClickListener {
            keyFeedback()
            if (typingRunnable != null) stopSimulatedTyping() else pasteLatestClipboard()
        }
        btnQuickMic.setOnClickListener {
            keyFeedback()
            triggerVoiceInput()
        }
        btnVoiceStop.setOnClickListener {
            keyFeedback()
            voiceHelper?.stopListening()
            stripVoice.visibility = View.GONE
            updateTopStrip()
        }
        btnQuickUndo.setOnClickListener {
            keyFeedback()
            performUndo()
        }
        btnQuickLang.setOnClickListener {
            keyFeedback()
            cycleActiveLanguage()
        }
        btnQuickHide.setOnClickListener {
            keyFeedback()
            commitComposing()
            stopSimulatedTyping()
            requestHideSelf(0)
        }
        btnBackToToolbar.setOnClickListener {
            keyFeedback()
            showingQuickPunctuation = false
            dismissRecentMediaBanner = true
            dismissRecentClipBanner = true
            lastCommittedWord = ""
            commitComposing()
            stripSuggestions.visibility = View.GONE
            stripToolbar.visibility = View.VISIBLE
        }

        // Tools drawer
        btnToolsBack.setOnClickListener { keyFeedback(); showPanel(Panel.KEYS) }
        btnToolFloating.setOnClickListener {
            keyFeedback()
            floatingMode = !floatingMode
            Prefs.setFloatingMode(this, floatingMode)
            applyFloatingAndOneHandLayout()
            updateToolsPanelLabels()
            showPanel(Panel.KEYS)
        }
        btnToolResize.setOnClickListener {
            keyFeedback()
            isResizeBarOpen = true
            stripResizeBar.visibility = View.VISIBLE
            showPanel(Panel.KEYS)
        }
        btnToolOneHand.setOnClickListener {
            keyFeedback()
            floatingMode = false
            Prefs.setFloatingMode(this, false)
            oneHandMode = if (oneHandMode == 0) 2 else 0
            Prefs.setOneHandMode(this, oneHandMode)
            applyFloatingAndOneHandLayout()
            showPanel(Panel.KEYS)
        }
        btnToolNumpad.setOnClickListener { keyFeedback(); showPanel(Panel.NUMPAD) }
        btnToolLiquidGlass.setOnClickListener {
            keyFeedback()
            liquidGlassEnabled = !liquidGlassEnabled
            Prefs.setLiquidGlassEnabled(this, liquidGlassEnabled)
            applyBackgroundThemeIfNeeded(force = true)
            buildNumberRow()
            buildNumpadPanel()
            renderKeyboard()
            updateToolsPanelLabels()
            showPanel(Panel.KEYS)
        }
        btnToolSettings.setOnClickListener {
            keyFeedback()
            openSettingsPage(null, null)
        }

        // Emoji footer
        btnEmojiBack.setOnClickListener { keyFeedback(); showPanel(Panel.KEYS) }
        btnEmojiSpace.setOnClickListener { keyFeedback(); currentInputConnection?.commitText(" ", 1) }
        btnEmojiBackspace.setOnClickListener { keyFeedback(); handleBackspace() }

        // Clipboard panel actions & sub-tabs
        btnClipBack.setOnClickListener {
            keyFeedback()
            if (chunkTargetText != null) {
                chunkTargetText = null
                selectedChunkIndices.clear()
                renderClipboardPanel()
            } else {
                showPanel(Panel.KEYS)
            }
        }
        btnClipHumanToggle.setOnClickListener {
            keyFeedback()
            humanPasteEnabled = !humanPasteEnabled
            Prefs.setHumanPasteEnabled(this, humanPasteEnabled)
            updateClipboardHeader()
        }
        btnClipSpeed.setOnClickListener {
            keyFeedback()
            typingSpeed = (typingSpeed + 1) % 3
            Prefs.setTypingSpeed(this, typingSpeed)
            updateClipboardHeader()
        }
        btnClipRefresh.setOnClickListener {
            keyFeedback()
            captureCurrentClipboard()
            renderClipboardPanel()
        }
        btnClipTabText.setOnClickListener {
            keyFeedback()
            activeClipTab = ClipTab.TEXT
            chunkTargetText = null
            renderClipboardPanel()
        }
        btnClipTabImages.setOnClickListener {
            keyFeedback()
            activeClipTab = ClipTab.IMAGES
            chunkTargetText = null
            renderClipboardPanel()
        }
        btnClipTabEntities.setOnClickListener {
            keyFeedback()
            activeClipTab = ClipTab.ENTITIES
            chunkTargetText = null
            renderClipboardPanel()
        }
        btnChunkModeToggle.setOnClickListener {
            keyFeedback()
            chunkByLine = !chunkByLine
            selectedChunkIndices.clear()
            renderClipboardPanel()
        }
        btnChunkSelectAll.setOnClickListener {
            keyFeedback()
            if (selectedChunkIndices.size == currentChunks.size && currentChunks.isNotEmpty()) {
                selectedChunkIndices.clear()
            } else {
                selectedChunkIndices.clear()
                for (i in currentChunks.indices) selectedChunkIndices.add(i)
            }
            renderClipboardPanel()
        }
        btnChunkPasteSelected.setOnClickListener {
            keyFeedback()
            if (selectedChunkIndices.isEmpty()) return@setOnClickListener
            val sep = if (chunkByLine) "\n" else "\n\n"
            val joined = selectedChunkIndices.sorted()
                .mapNotNull { currentChunks.getOrNull(it) }
                .joinToString(sep)
            chunkTargetText = null
            selectedChunkIndices.clear()
            dispatchPaste(joined)
        }

        // Cursor panel
        btnCursorBack.setOnClickListener {
            keyFeedback()
            isCursorSelecting = false
            updateCursorSelectUi()
            showPanel(Panel.KEYS)
        }
        btnCurUp.setOnClickListener { keyFeedback(); moveCursor(KeyEvent.KEYCODE_DPAD_UP) }
        btnCurDown.setOnClickListener { keyFeedback(); moveCursor(KeyEvent.KEYCODE_DPAD_DOWN) }
        btnCurLeft.setOnClickListener { keyFeedback(); moveCursor(KeyEvent.KEYCODE_DPAD_LEFT) }
        btnCurRight.setOnClickListener { keyFeedback(); moveCursor(KeyEvent.KEYCODE_DPAD_RIGHT) }
        btnCurHome.setOnClickListener { keyFeedback(); moveCursor(KeyEvent.KEYCODE_MOVE_HOME) }
        btnCurEnd.setOnClickListener { keyFeedback(); moveCursor(KeyEvent.KEYCODE_MOVE_END) }
        btnCurSelectMode.setOnClickListener {
            keyFeedback()
            isCursorSelecting = !isCursorSelecting
            updateCursorSelectUi()
        }
        btnCurSelectAll.setOnClickListener {
            keyFeedback(); commitComposing()
            currentInputConnection?.performContextMenuAction(android.R.id.selectAll)
        }
        btnCurCopy.setOnClickListener {
            keyFeedback(); commitComposing()
            currentInputConnection?.performContextMenuAction(android.R.id.copy)
            mainHandler.postDelayed({ captureCurrentClipboard() }, 120L)
        }
        btnCurCut.setOnClickListener {
            keyFeedback(); commitComposing()
            val sel = currentInputConnection?.getSelectedText(0)?.toString().orEmpty()
            if (sel.isNotEmpty()) { undoDeletedText = sel; undoPastedCount = 0 }
            currentInputConnection?.performContextMenuAction(android.R.id.cut)
            mainHandler.postDelayed({ captureCurrentClipboard() }, 120L)
        }
        btnCurBackspace.setOnClickListener { keyFeedback(); handleBackspace() }
        btnCurPaste.setOnClickListener {
            keyFeedback()
            isCursorSelecting = false
            updateCursorSelectUi()
            if (typingRunnable != null) stopSimulatedTyping() else pasteLatestClipboard()
        }
    }

    private fun openSettingsPage(section: String?, requestPerm: String?) {
        commitComposing()
        stopSimulatedTyping()
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (section != null) putExtra("open_section", section)
            if (requestPerm != null) putExtra("request_perm", requestPerm)
        }
        startActivity(intent)
    }

    private fun triggerVoiceInput() {
        commitComposing()
        stopSimulatedTyping()
        if (!MediaAndStickerHelper.hasMicPermission(this)) {
            Toast.makeText(this, "Hãy cấp quyền Micro để dùng giọng nói", Toast.LENGTH_SHORT).show()
            openSettingsPage("voice", "mic")
            return
        }
        val vh = voiceHelper ?: return
        if (vh.isListening) {
            vh.stopListening()
            stripVoice.visibility = View.GONE
            updateTopStrip()
        } else {
            vh.startListening(activeLang.localeTag)
        }
    }

    private fun cycleActiveLanguage() {
        commitComposing()
        enabledLangIds = Prefs.getEnabledLanguageIds(this)
        if (enabledLangIds.size <= 1) {
            openSettingsPage("languages", null)
            return
        }
        val curIdx = enabledLangIds.indexOf(activeLang.id)
        val nextId = enabledLangIds[(curIdx + 1) % enabledLangIds.size]
        Prefs.setActiveLanguageId(this, nextId)
        activeLang = LanguageCatalog.findById(nextId)
        updateToolbarLabels()
        renderKeyboard()
    }

    private fun updateToolsPanelLabels() {
        btnToolFloating.text = if (floatingMode) "🪟\nNổi: Bật" else "🪟\nBàn phím nổi"
        btnToolOneHand.text = if (oneHandMode == 0) "📱\nMột tay: Tắt" else "📱\nMột tay: Bật"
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

    private fun updateToolbarButtonStyleInPlace(btn: TextView, isActive: Boolean) {
        val bg = btn.background
        if (bg is LiquidGlassKeyDrawable) {
            bg.updateStyle(special = !isActive, accent = isActive)
        } else {
            btn.background = makeKeyDrawable(isSpecial = !isActive, isAccent = isActive, targetView = btn)
        }
    }

    private fun updateToolbarLabels() {
        btnQuickLang.text = activeLang.shortLabel
        btnQuickPaste.text = "Dán"
        updateToolbarButtonStyleInPlace(btnQuickTools, activePanel == Panel.TOOLS)
        updateToolbarButtonStyleInPlace(btnQuickCursor, activePanel == Panel.CURSOR)
        updateToolbarButtonStyleInPlace(btnQuickClipboard, activePanel == Panel.CLIPBOARD)
    }

    private fun updateCursorSelectUi() {
        btnCurSelectMode.setBackgroundResource(if (isCursorSelecting) R.drawable.bg_key_accent else R.drawable.bg_key_special)
        btnCurSelectMode.setTextColor(if (isCursorSelecting) Color.WHITE else ContextCompat.getColor(this, R.color.kb_text_primary))
    }

    // ==================== TOP SUGGESTION STRIP (MEDIA + ENTITIES + WORDS + NEXT-WORD + SMART REPLY) ====================

    private fun checkRecentScreenshotForAutoSuggestAsync() {
        freshRecentMedia = null
        dismissRecentMediaBanner = false
        if (!clipSaveScreenshotsEnabled || !clipSuggestBarEnabled) return
        if (!MediaAndStickerHelper.hasMediaPermission(this)) return
        ioExecutor.execute {
            val latest = MediaAndStickerHelper.queryRecentImages(applicationContext, 1).firstOrNull() ?: return@execute
            val nowSec = System.currentTimeMillis() / 1000L
            val ageSec = nowSec - latest.dateAddedSec
            val lastDismissedId = Prefs.getLastSuggestedMediaId(applicationContext)
            if (ageSec in 0..300 && latest.id != lastDismissedId) {
                mainHandler.post {
                    freshRecentMedia = latest
                    if (::rootView.isInitialized && composing.isEmpty() && activePanel == Panel.KEYS) {
                        updateTopStrip()
                    }
                }
            }
        }
    }

    private fun updateTopStrip() {
        if (voiceHelper?.isListening == true) return
        if (stripVoice.visibility != View.GONE) stripVoice.visibility = View.GONE

        if (showingQuickPunctuation) {
            if (stripToolbar.visibility != View.GONE) stripToolbar.visibility = View.GONE
            if (stripSuggestions.visibility != View.VISIBLE) stripSuggestions.visibility = View.VISIBLE
            renderQuickPunctuationStrip()
            return
        }

        if (!suggestionStripEnabled) {
            if (stripSuggestions.visibility != View.GONE) stripSuggestions.visibility = View.GONE
            if (stripToolbar.visibility != View.VISIBLE) stripToolbar.visibility = View.VISIBLE
            updateToolbarLabels()
            return
        }

        // Priority 1: Active composing word suggestions (skip toolbar redraws for minimum typing latency)
        if (composing.isNotEmpty()) {
            if (stripToolbar.visibility != View.GONE) stripToolbar.visibility = View.GONE
            if (stripSuggestions.visibility != View.VISIBLE) stripSuggestions.visibility = View.VISIBLE
            renderWordSuggestions()
            return
        }

        updateToolbarLabels()

        // Priority 2: Fresh screenshot / newly taken photo suggestion OR Next-word OR Smart Reply OR Recent Clipboard Entity
        val chips = mutableListOf<Pair<String, () -> Unit>>()

        val media = freshRecentMedia
        if (media != null && !dismissRecentMediaBanner && clipSuggestBarEnabled) {
            val label = if (media.isScreenshot) "🖼 Gửi ảnh chụp MH" else "🖼 Gửi ảnh mới chụp"
            chips.add(label to {
                keyFeedback()
                Prefs.setLastSuggestedMediaId(this, media.id)
                dismissRecentMediaBanner = true
                sendGalleryImage(media)
                updateTopStrip()
            })
        }

        if (lastCommittedWord.isNotEmpty() && nextWordSuggestEnabled) {
            val nexts = TextIntelligence.getNextWordSuggestions(lastCommittedWord, blockOffensiveEnabled)
            for (nw in nexts) {
                chips.add(nw to {
                    keyFeedback()
                    currentInputConnection?.commitText("$nw ", 1)
                    lastCommittedWord = nw
                    updateTopStrip()
                })
            }
        }

        if (chips.isEmpty() && clipSuggestBarEnabled && !dismissRecentClipBanner && clipEntries.isNotEmpty()) {
            val topClip = clipEntries.first().text
            if (clipExtractEntitiesEnabled) {
                val ents = TextIntelligence.extractEntities(topClip)
                for (e in ents.take(2)) {
                    chips.add("${e.type}: ${e.value.take(22)}" to {
                        keyFeedback()
                        dismissRecentClipBanner = true
                        dispatchPaste(e.value)
                        updateTopStrip()
                    })
                }
            }
            val shortPreview = topClip.replace("\n", " ").take(20)
            chips.add("📋 $shortPreview" to {
                keyFeedback()
                dismissRecentClipBanner = true
                dispatchPaste(topClip)
                updateTopStrip()
            })
        }

        if (chips.isEmpty() && smartReplyEnabled) {
            val before = currentInputConnection?.getTextBeforeCursor(2, 0)?.toString().orEmpty()
            if (before.isEmpty()) {
                for (sr in TextIntelligence.smartReplies) {
                    chips.add(sr to {
                        keyFeedback()
                        currentInputConnection?.commitText(sr, 1)
                        updateTopStrip()
                    })
                }
            }
        }

        if (chips.isNotEmpty()) {
            stripToolbar.visibility = View.GONE
            stripSuggestions.visibility = View.VISIBLE
            renderActionChips(chips)
        } else {
            stripSuggestions.visibility = View.GONE
            stripToolbar.visibility = View.VISIBLE
        }
    }

    private fun renderActionChips(chips: List<Pair<String, () -> Unit>>) {
        suggestionContainer.removeAllViews()
        val pal = themePaletteColors()
        for ((idx, pair) in chips.withIndex()) {
            val isFirst = idx == 0
            val chip = TextView(this).apply {
                text = pair.first
                gravity = Gravity.CENTER
                setPadding(dp(11), 0, dp(11), 0)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                setTextColor(if (isFirst || bgEnabled || liquidGlassEnabled) Color.WHITE else pal[4])
                background = makeKeyDrawable(isSpecial = false, isAccent = isFirst, targetView = this)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(32))
                    .apply { marginEnd = dp(6) }
                setOnClickListener { pair.second.invoke() }
            }
            applyTextReadability(chip)
            suggestionContainer.addView(chip)
        }
    }

    private fun renderQuickPunctuationStrip() {
        val chips = quickPunctuationList.map { sym ->
            sym to {
                keyFeedback()
                commitComposing()
                val tail = if (autoSpaceAfterPunct && sym in listOf(",", "!", "?", ":", ";")) " " else ""
                currentInputConnection?.commitText(sym + tail, 1)
                showingQuickPunctuation = false
                updateTopStrip()
            }
        }
        renderActionChips(chips)
    }

    private fun renderWordSuggestions() {
        val currentWord = composing.toString()
        val rawWord = rawComposing.toString()
        val candidates = TextIntelligence.getWordSuggestions(
            currentWord = currentWord,
            rawWord = rawWord,
            shortcuts = shortcuts,
            learnedWords = learnedWords,
            contactNames = contactNames,
            blockOffensive = blockOffensiveEnabled
        )
        val chips = candidates.map { word ->
            word to {
                keyFeedback()
                val ic = currentInputConnection
                if (ic != null) {
                    ic.setComposingText(word, 1)
                    ic.finishComposingText()
                    ic.commitText(" ", 1)
                    lastCommittedWord = word
                    rememberLearnedWordInMemory(word)
                    clearComposingBuffers()
                    updateTopStrip()
                }
            }
        }
        renderActionChips(chips)
    }

    // ==================== SEND IMAGE / STICKER (ASYNC PREP + MAIN-THREAD COMMIT) ====================

    private fun sendGalleryImage(item: RecentMediaItem) {
        commitComposing()
        val compat = V7MediaCompat.inspect(currentInputEditorInfo)
        ioExecutor.execute {
            val shareFile = V7MediaCompat.prepareGalleryShareFileBackground(applicationContext, item.uri)
            mainHandler.post {
                if (shareFile == null) {
                    Toast.makeText(this, "Không đọc được tệp ảnh này", Toast.LENGTH_SHORT).show()
                    return@post
                }
                val ok = MediaAndStickerHelper.commitImageToEditor(
                    this, currentInputConnection, currentInputEditorInfo, shareFile, item.displayName
                )
                if (ok) {
                    Toast.makeText(this, "Đã gửi ảnh tới ${compat.appDisplayName}", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(
                        this,
                        "${compat.appDisplayName} không nhận commitContent — đã sao chép ảnh vào bộ nhớ tạm!",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    private fun sendStickerFile(file: File) {
        commitComposing()
        val compat = V7MediaCompat.inspect(currentInputEditorInfo)
        val ok = MediaAndStickerHelper.commitImageToEditor(
            this, currentInputConnection, currentInputEditorInfo, file, "NghiaBoard Sticker"
        )
        if (!ok) {
            Toast.makeText(
                this,
                "Đã sao chép nhãn dán (${compat.appDisplayName} không nhận commitContent trực tiếp)",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    // ==================== UNDO ====================

    private fun performUndo() {
        stopSimulatedTyping()
        commitComposing()
        val ic = currentInputConnection ?: return
        if (undoDeletedText.isNotEmpty()) {
            val restore = undoDeletedText
            undoDeletedText = ""
            ic.commitText(restore, 1)
            return
        }
        if (undoPastedCount > 0) {
            val c = undoPastedCount
            undoPastedCount = 0
            ic.deleteSurroundingText(c, 0)
            return
        }
        val now = SystemClock.uptimeMillis()
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_Z, 0, KeyEvent.META_CTRL_ON))
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_Z, 0, KeyEvent.META_CTRL_ON))
    }

    // ==================== FLOATING KEY POPUP ====================

    private fun showKeyPopup(anchor: View, label: String, autoHideMs: Long = if (lowLatencyEnabled) 125L else 155L) {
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
            if (popup.isShowing) popup.update(x, y, dp(48), dp(54))
            else popup.showAtLocation(anchor, Gravity.NO_GRAVITY, x, y)
            mainHandler.postDelayed(hidePopupRunnable, autoHideMs)
        } catch (_: Exception) {
            dismissKeyPopup()
        }
    }

    private fun dismissKeyPopup() {
        mainHandler.removeCallbacks(hidePopupRunnable)
        try { keyPreviewPopup?.dismiss() } catch (_: Exception) {}
    }

    // ==================== EMOJI, CUSTOM STICKERS & KAOMOJI ====================

    private fun renderEmojiPanel() {
        recyclePanelThumbs()
        val tabs = listOf("🕒", "😀", "👍", "❤️", "🍕", "🏷️", "(ツ)")
        emojiTabs.removeAllViews()
        for ((idx, icon) in tabs.withIndex()) {
            val tab = TextView(this).apply {
                text = icon
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, if (idx == 6) 11.5f else 15.5f)
                setTextColor(if (idx == activeEmojiTab) Color.WHITE else ContextCompat.getColor(context, R.color.kb_text_secondary))
                setBackgroundResource(if (idx == activeEmojiTab) R.drawable.bg_key_accent else R.drawable.bg_key_special)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                    .apply { setMargins(dp(2), 0, dp(2), 0) }
                setOnClickListener {
                    keyFeedback()
                    activeEmojiTab = idx
                    renderEmojiPanel()
                }
            }
            emojiTabs.addView(tab)
        }

        emojiGridContainer.removeAllViews()

        // Custom Stickers Tab (idx == 5)
        if (activeEmojiTab == 5) {
            val stickers = MediaAndStickerHelper.listCustomStickers(this)
            val addBtn = TextView(this).apply {
                text = "+ Tạo nhãn dán mới từ ảnh của bạn"
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                setBackgroundResource(R.drawable.bg_key_accent)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(34))
                    .apply { bottomMargin = dp(8) }
                setOnClickListener {
                    keyFeedback()
                    openSettingsPage("stickers", null)
                }
            }
            emojiGridContainer.addView(addBtn)

            if (stickers.isEmpty()) {
                val empty = TextView(this).apply {
                    text = "Chưa có nhãn dán tự làm.\nBấm nút xanh ở trên để chọn ảnh tạo nhãn dán!"
                    gravity = Gravity.CENTER
                    setTextColor(ContextCompat.getColor(context, R.color.kb_text_secondary))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    setPadding(dp(12), dp(28), dp(12), dp(12))
                }
                emojiGridContainer.addView(empty)
                return
            }

            var i = 0
            while (i < stickers.size) {
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(72))
                        .apply { bottomMargin = dp(6) }
                }
                for (c in 0 until 4) {
                    val file = stickers.getOrNull(i + c)
                    if (file != null) {
                        val iv = ImageView(this).apply {
                            setBackgroundResource(R.drawable.bg_card)
                            setPadding(dp(4), dp(4), dp(4), dp(4))
                            scaleType = ImageView.ScaleType.FIT_CENTER
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                                .apply { setMargins(dp(2), 0, dp(2), 0) }
                            setOnClickListener {
                                keyFeedback()
                                sendStickerFile(file)
                            }
                        }
                        val bmp = BgImageHelper.loadBitmapSafe(file, 200)
                        if (bmp != null) {
                            panelThumbBitmaps.add(bmp)
                            iv.setImageBitmap(bmp)
                        }
                        row.addView(iv)
                    } else {
                        addSpacer(row, 1f)
                    }
                }
                emojiGridContainer.addView(row)
                i += 4
            }
            return
        }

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
                setPadding(dp(16), dp(44), dp(16), dp(16))
            }
            emojiGridContainer.addView(empty)
            return
        }

        val isKaomoji = activeEmojiTab == 6
        val emojiFontSp = when (emojiSizeLevel) { 0 -> 18f; 2 -> 26f; else -> 22f }
        val cols = if (isKaomoji) 2 else when (emojiSizeLevel) { 0 -> 8; 2 -> 6; else -> 7 }
        val rowH = if (isKaomoji) 40 else when (emojiSizeLevel) { 0 -> 36; 2 -> 48; else -> 42 }

        var i = 0
        while (i < items.size) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(rowH))
                    .apply { bottomMargin = dp(4) }
            }
            for (c in 0 until cols) {
                val item = items.getOrNull(i + c)
                if (item != null) {
                    val cell = TextView(this).apply {
                        text = item
                        gravity = Gravity.CENTER
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, if (isKaomoji) 13f else emojiFontSp)
                        setTextColor(ContextCompat.getColor(context, R.color.kb_text_primary))
                        setBackgroundResource(if (isKaomoji) R.drawable.bg_key_normal else R.drawable.bg_key_special)
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                            .apply { setMargins(dp(2), 0, dp(2), 0) }
                        setOnClickListener {
                            keyFeedback()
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
        while (recentEmojis.size > 28) recentEmojis.removeAt(recentEmojis.lastIndex)
        Prefs.saveRecentEmojis(this, recentEmojis)
    }

    // ==================== NUMPAD 4x4 ====================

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
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
                    .apply { if (rIdx < grid.lastIndex) bottomMargin = dp(5) }
            }
            for (label in rowKeys) {
                val isAccent = label == "↵"
                val isSpecial = label in listOf("-", "+", "⌫", "ABC", ".")
                val key = createKeyView(label, 1f, isSpecial, isAccent, if (label == "ABC") 15f else 20f)
                key.setOnClickListener {
                    keyFeedback()
                    when (label) {
                        "ABC" -> showPanel(Panel.KEYS)
                        "⌫" -> handleBackspace()
                        "↵" -> handleEnterAction()
                        else -> { commitComposing(); currentInputConnection?.commitText(label, 1) }
                    }
                }
                row.addView(key)
            }
            panelNumpad.addView(row)
        }
    }

    // ==================== CLIPBOARD (TEXT + IMAGES/SCREENSHOTS + ENTITIES) ====================

    private fun normalizeNewlines(raw: String): String =
        raw.replace("\r\n", "\n").replace("\r", "\n")

    private fun sortAndTrimClips() {
        val pinned = clipEntries.filter { it.pinned }
        val unpinned = clipEntries.filter { !it.pinned }.take(24)
        clipEntries.clear()
        clipEntries.addAll(pinned)
        clipEntries.addAll(unpinned)
        Prefs.saveClipEntries(this, clipEntries)
    }

    private fun captureCurrentClipboard(): String? {
        if (!clipboardEnabled) return null
        val cm = clipboardManager ?: return null
        val clip = try { cm.primaryClip } catch (_: Exception) { null } ?: return null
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
                    if (nullIcRetries > 8) stopSimulatedTyping()
                    else mainHandler.postDelayed(this, 60L)
                    return
                }
                nullIcRetries = 0

                val cp = text.codePointAt(offset)
                val charCount = Character.charCount(cp)
                val piece = text.substring(offset, offset + charCount)
                offset += charCount

                if (piece == "\n") {
                    ic.finishComposingText()
                    val ok = ic.commitText("\n", 1)
                    if (!ok) sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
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
                        0 -> (65L..110L).random(); 2 -> (150L..240L).random(); else -> (95L..160L).random()
                    }
                    " ", ",", ".", "!", "?", ";", ":" -> when (typingSpeed) {
                        0 -> (18L..40L).random(); 2 -> (65L..130L).random(); else -> (35L..80L).random()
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
        btnClipHumanToggle.setBackgroundResource(if (humanPasteEnabled) R.drawable.bg_key_accent else R.drawable.bg_key_special)
        btnClipSpeed.text = "Tốc: ${Prefs.speedLabel(typingSpeed)}"
        clipSubTabs.visibility = if (inChunkMode) View.GONE else View.VISIBLE
        chunkActionBar.visibility = if (inChunkMode) View.VISIBLE else View.GONE

        btnClipTabText.setBackgroundResource(if (activeClipTab == ClipTab.TEXT) R.drawable.bg_key_accent else R.drawable.bg_key_special)
        btnClipTabImages.setBackgroundResource(if (activeClipTab == ClipTab.IMAGES) R.drawable.bg_key_accent else R.drawable.bg_key_special)
        btnClipTabEntities.setBackgroundResource(if (activeClipTab == ClipTab.ENTITIES) R.drawable.bg_key_accent else R.drawable.bg_key_special)

        if (inChunkMode) {
            btnChunkModeToggle.text = if (chunkByLine) "Chia: Dòng" else "Chia: Đoạn"
            btnChunkSelectAll.text =
                if (selectedChunkIndices.size == currentChunks.size && currentChunks.isNotEmpty()) "Bỏ chọn" else "Chọn hết"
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
                chunks.add(cur.toString()); cur.clear()
            }
            if (cur.isNotEmpty()) cur.append(' ')
            cur.append(w)
        }
        if (cur.isNotEmpty()) chunks.add(cur.toString())
        return chunks
    }

    private fun renderClipboardPanel() {
        recyclePanelThumbs()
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
                    setBackgroundResource(if (isSelected) R.drawable.bg_key_accent else R.drawable.bg_card)
                    setPadding(dp(10), dp(8), dp(8), dp(8))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                        .apply { bottomMargin = dp(6) }
                }
                val check = TextView(this).apply {
                    text = if (isSelected) "☑" else "☐"
                    setTextColor(if (isSelected) Color.WHITE else ContextCompat.getColor(context, R.color.kb_text_secondary))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                    setPadding(0, 0, dp(8), 0)
                }
                val body = TextView(this).apply {
                    text = chunk; maxLines = 4; ellipsize = TextUtils.TruncateAt.END
                    setTextColor(if (isSelected) Color.WHITE else ContextCompat.getColor(context, R.color.kb_text_primary))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                val quickOne = makeSmallClipAction("Dán", !isSelected) {
                    keyFeedback(); chunkTargetText = null; selectedChunkIndices.clear(); dispatchPaste(chunk)
                }
                card.addView(check); card.addView(body); card.addView(quickOne)
                card.setOnClickListener {
                    keyFeedback()
                    if (selectedChunkIndices.contains(idx)) selectedChunkIndices.remove(idx) else selectedChunkIndices.add(idx)
                    renderClipboardPanel()
                }
                clipboardListContainer.addView(card)
            }
            return
        }

        currentChunks = emptyList()
        updateClipboardHeader()

        when (activeClipTab) {
            ClipTab.IMAGES -> renderClipboardImagesTab()
            ClipTab.ENTITIES -> renderClipboardEntitiesTab()
            ClipTab.TEXT -> renderClipboardTextTab()
        }
    }

    private fun renderClipboardImagesTab() {
        val compat = V7MediaCompat.inspect(currentInputEditorInfo)
        val compatBadge = TextView(this).apply {
            text = compat.badgeText
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setTextColor(if (compat.isSupported) Color.parseColor("#A7F3D0") else Color.parseColor("#FDE68A"))
            setBackgroundResource(R.drawable.bg_card)
            setPadding(dp(10), dp(6), dp(10), dp(6))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { bottomMargin = dp(6) }
        }
        clipboardListContainer.addView(compatBadge)

        if (!MediaAndStickerHelper.hasMediaPermission(this)) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackgroundResource(R.drawable.bg_card)
                setPadding(dp(14), dp(18), dp(14), dp(18))
            }
            val msg = TextView(this).apply {
                text = "Cần cấp quyền truy cập Ảnh/Tệp để lưu ảnh chụp màn hình & ảnh mới chụp vào Bộ nhớ tạm."
                gravity = Gravity.CENTER
                setTextColor(ContextCompat.getColor(context, R.color.kb_text_secondary))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            }
            val btn = TextView(this).apply {
                text = "Cấp quyền đọc Ảnh ngay"
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setBackgroundResource(R.drawable.bg_key_accent)
                setPadding(dp(14), dp(8), dp(14), dp(8))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    .apply { topMargin = dp(10) }
                setOnClickListener {
                    keyFeedback()
                    openSettingsPage("clipboard", "media")
                }
            }
            card.addView(msg); card.addView(btn)
            clipboardListContainer.addView(card)
            return
        }

        val filterRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(28))
                .apply { bottomMargin = dp(6) }
        }
        val filterLabels = listOf("Tất cả", "Ảnh chụp MH", "📌 Đã ghim")
        for ((idx, lbl) in filterLabels.withIndex()) {
            val active = clipImageFilterMode == idx
            val pill = TextView(this).apply {
                text = lbl
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                setTextColor(if (active) Color.WHITE else ContextCompat.getColor(context, R.color.kb_text_secondary))
                setBackgroundResource(if (active) R.drawable.bg_key_accent else R.drawable.bg_key_special)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                    .apply { if (idx < filterLabels.lastIndex) marginEnd = dp(4) }
                setOnClickListener {
                    keyFeedback()
                    if (clipImageFilterMode != idx) {
                        clipImageFilterMode = idx
                        V7ExtraPrefs.setImageFilterMode(this@NghiaBoardService, idx)
                        renderClipboardPanel()
                    }
                }
            }
            filterRow.addView(pill)
        }
        clipboardListContainer.addView(filterRow)

        val gridHost = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val loadingTv = TextView(this).apply {
            text = "Đang tải ảnh gần đây..."
            gravity = Gravity.CENTER
            setTextColor(ContextCompat.getColor(context, R.color.kb_text_secondary))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setPadding(dp(12), dp(24), dp(12), dp(16))
        }
        gridHost.addView(loadingTv)
        clipboardListContainer.addView(gridHost)

        val gen = ++mediaLoadGeneration
        val filterSnapshot = clipImageFilterMode
        val pinnedIds = V7ExtraPrefs.getPinnedMediaIds(this)

        ioExecutor.execute {
            val rawItems = MediaAndStickerHelper.queryRecentImages(applicationContext, 36)
            val items = V7MediaCompat.filterAndSortMedia(rawItems, pinnedIds, filterSnapshot).take(15)
            mainHandler.post {
                if (gen != mediaLoadGeneration || activePanel != Panel.CLIPBOARD || activeClipTab != ClipTab.IMAGES || chunkTargetText != null) {
                    return@post
                }
                gridHost.removeAllViews()
                if (items.isEmpty()) {
                    val emptyMsg = when (filterSnapshot) {
                        1 -> "Chưa có ảnh chụp màn hình nào trong thư viện."
                        2 -> "Chưa ghim ảnh nào. Bấm ☆ trên ảnh để ghim nhanh."
                        else -> "Chưa tìm thấy ảnh chụp màn hình hay ảnh gần đây."
                    }
                    val empty = TextView(this).apply {
                        text = emptyMsg
                        gravity = Gravity.CENTER
                        setTextColor(ContextCompat.getColor(context, R.color.kb_text_secondary))
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                        setPadding(dp(16), dp(28), dp(16), dp(16))
                    }
                    gridHost.addView(empty)
                    return@post
                }

                var i = 0
                while (i < items.size) {
                    val row = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(112))
                            .apply { bottomMargin = dp(6) }
                    }
                    for (c in 0 until 3) {
                        val media = items.getOrNull(i + c)
                        if (media != null) {
                            val isPinned = pinnedIds.contains(media.id)
                            val tile = LinearLayout(this).apply {
                                orientation = LinearLayout.VERTICAL
                                setBackgroundResource(R.drawable.bg_card)
                                setPadding(dp(4), dp(4), dp(4), dp(4))
                                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                                    .apply { if (c < 2) marginEnd = dp(5) }
                            }
                            val iv = ImageView(this).apply {
                                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
                                scaleType = ImageView.ScaleType.CENTER_CROP
                                setBackgroundColor(Color.parseColor("#1D2230"))
                                setOnClickListener {
                                    keyFeedback()
                                    sendGalleryImage(media)
                                }
                            }
                            val cacheKey = "${media.id}_${media.dateAddedSec}"
                            val cachedBmp = thumbCache.get(cacheKey)
                            if (cachedBmp != null && !cachedBmp.isRecycled) {
                                iv.setImageBitmap(cachedBmp)
                            } else {
                                ioExecutor.execute {
                                    val bmp = MediaAndStickerHelper.loadThumbnail(applicationContext, media.uri, 220)
                                    if (bmp != null) {
                                        thumbCache.put(cacheKey, bmp)
                                        mainHandler.post {
                                            if (gen == mediaLoadGeneration && !bmp.isRecycled) {
                                                iv.setImageBitmap(bmp)
                                            }
                                        }
                                    }
                                }
                            }

                            val actRow = LinearLayout(this).apply {
                                orientation = LinearLayout.HORIZONTAL
                                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(22))
                                    .apply { topMargin = dp(3) }
                            }
                            val pinBtn = TextView(this).apply {
                                text = if (isPinned) "📌" else "☆"
                                gravity = Gravity.CENTER
                                setTextColor(if (isPinned) Color.WHITE else ContextCompat.getColor(context, R.color.kb_text_secondary))
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                                setBackgroundResource(if (isPinned) R.drawable.bg_key_accent else R.drawable.bg_key_special)
                                layoutParams = LinearLayout.LayoutParams(dp(24), ViewGroup.LayoutParams.MATCH_PARENT)
                                    .apply { marginEnd = dp(2) }
                                setOnClickListener {
                                    keyFeedback()
                                    V7ExtraPrefs.togglePinnedMediaId(this@NghiaBoardService, media.id)
                                    renderClipboardPanel()
                                }
                            }
                            val sendBtn = TextView(this).apply {
                                text = if (media.isScreenshot) "Gửi MH" else "Gửi"
                                gravity = Gravity.CENTER
                                setTextColor(Color.WHITE)
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
                                setBackgroundResource(R.drawable.bg_key_accent)
                                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                                    .apply { marginEnd = dp(2) }
                                setOnClickListener { keyFeedback(); sendGalleryImage(media) }
                            }
                            val copyBtn = TextView(this).apply {
                                text = "Copy"
                                gravity = Gravity.CENTER
                                setTextColor(ContextCompat.getColor(context, R.color.kb_text_primary))
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
                                setBackgroundResource(R.drawable.bg_key_normal)
                                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.78f)
                                setOnClickListener {
                                    keyFeedback()
                                    ioExecutor.execute {
                                        val ok = MediaAndStickerHelper.copyGalleryImageToClipboard(applicationContext, media.uri)
                                        mainHandler.post {
                                            Toast.makeText(
                                                this@NghiaBoardService,
                                                if (ok) "Đã sao chép ảnh vào bộ nhớ tạm!" else "Lỗi sao chép ảnh",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                }
                            }
                            actRow.addView(pinBtn); actRow.addView(sendBtn); actRow.addView(copyBtn)
                            tile.addView(iv); tile.addView(actRow)
                            row.addView(tile)
                        } else {
                            addSpacer(row, 1f)
                        }
                    }
                    gridHost.addView(row)
                    i += 3
                }
            }
        }
    }

    private fun renderClipboardEntitiesTab() {
        val combined = clipEntries.take(8).joinToString("\n") { it.text }
        val entities = TextIntelligence.extractEntities(combined)
        if (entities.isEmpty()) {
            val empty = TextView(this).apply {
                text = "Chưa phát hiện SĐT, Email, Link hay Địa chỉ nào trong các đoạn vừa sao chép."
                gravity = Gravity.CENTER
                setTextColor(ContextCompat.getColor(context, R.color.kb_text_secondary))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                setPadding(dp(16), dp(36), dp(16), dp(16))
            }
            clipboardListContainer.addView(empty)
            return
        }
        for (ent in entities) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundResource(R.drawable.bg_card)
                setPadding(dp(10), dp(8), dp(8), dp(8))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    .apply { bottomMargin = dp(6) }
            }
            val badge = TextView(this).apply {
                text = ent.type
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                setBackgroundResource(R.drawable.bg_key_accent)
                setPadding(dp(7), dp(3), dp(7), dp(3))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    .apply { marginEnd = dp(8) }
            }
            val valTv = TextView(this).apply {
                text = ent.value; maxLines = 2; ellipsize = TextUtils.TruncateAt.END
                setTextColor(ContextCompat.getColor(context, R.color.kb_text_primary))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val pasteBtn = makeSmallClipAction("Dán", true) { keyFeedback(); dispatchPaste(ent.value) }
            card.addView(badge); card.addView(valTv); card.addView(pasteBtn)
            card.setOnClickListener { keyFeedback(); dispatchPaste(ent.value) }
            clipboardListContainer.addView(card)
        }
    }

    private fun renderClipboardTextTab() {
        if (clipEntries.isEmpty()) {
            val empty = TextView(this).apply {
                text = "Chưa có văn bản nào trong bộ nhớ tạm.\nSao chép văn bản rồi bấm ↻."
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
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    .apply { bottomMargin = dp(6) }
            }
            val preview = TextView(this).apply {
                text = if (entry.pinned) "📌 $item" else item
                maxLines = 3; ellipsize = TextUtils.TruncateAt.END
                setTextColor(ContextCompat.getColor(context, R.color.kb_text_primary))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setOnClickListener { keyFeedback(); dispatchPaste(item) }
            }
            card.addView(preview)

            val footer = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    .apply { topMargin = dp(6) }
            }
            val meta = TextView(this).apply {
                text = "$lineCount dòng • ${item.length} kt"
                setTextColor(ContextCompat.getColor(context, R.color.kb_text_secondary))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            footer.addView(meta)
            footer.addView(makeSmallClipAction(if (entry.pinned) "Bỏ ghim" else "Ghim", false) {
                keyFeedback()
                val idx = clipEntries.indexOfFirst { it.text == item }
                if (idx >= 0) {
                    clipEntries[idx] = entry.copy(pinned = !entry.pinned)
                    sortAndTrimClips()
                    renderClipboardPanel()
                }
            })
            if (item.length > 20 || lineCount > 1) {
                footer.addView(makeSmallClipAction("Chọn phần", false) {
                    keyFeedback(); chunkTargetText = item; chunkByLine = false; selectedChunkIndices.clear(); renderClipboardPanel()
                })
            }
            footer.addView(makeSmallClipAction("Dán", true) { keyFeedback(); dispatchPaste(item) })
            footer.addView(makeSmallClipAction("✕", false) {
                keyFeedback()
                clipEntries.removeAll { it.text == item }
                if (lastCapturedClip == item) lastCapturedClip = ""
                Prefs.saveClipEntries(this, clipEntries)
                renderClipboardPanel()
            })
            card.addView(footer)
            clipboardListContainer.addView(card)
        }
    }

    private fun makeSmallClipAction(label: String, isAccent: Boolean, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label; gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setTextColor(if (isAccent) Color.WHITE else ContextCompat.getColor(context, R.color.kb_text_primary))
            setBackgroundResource(if (isAccent) R.drawable.bg_key_accent else R.drawable.bg_key_normal)
            setPadding(dp(8), dp(4), dp(8), dp(4))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(28))
                .apply { marginStart = dp(5) }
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
                keyFeedback()
                showKeyPopup(key, n)
                stopSimulatedTyping()
                if (activeLang.layout == KeyboardLayoutType.VI_VNI_PC && composing.isNotEmpty()) {
                    onVniNumberPressed(n[0])
                } else {
                    commitComposing()
                    currentInputConnection?.commitText(n, 1)
                }
            }
            rowNumbers.addView(key)
        }
        rowNumbers.visibility = if (showNumberRow) View.VISIBLE else View.GONE
    }

    private fun renderKeyboard() {
        row1.removeAllViews()
        row2.removeAllViews()
        row3.removeAllViews()
        glideLetterViews.clear()
        letterKeyViews.clear()
        shiftKeyView = null
        renderedLayoutSignature = "${activeLang.layout.name}:$isSymbols:$isMoreSymbols"

        if (!isSymbols) {
            val (r1, r2, r3) = LanguageCatalog.getRowsForLayout(activeLang.layout)
            val isLatin = activeLang.layout in listOf(
                KeyboardLayoutType.VI_TELEX, KeyboardLayoutType.VI_VNI_PC,
                KeyboardLayoutType.ABCD, KeyboardLayoutType.QWERTY,
                KeyboardLayoutType.AZERTY, KeyboardLayoutType.QWERTZ
            )

            for (ch in r1) {
                val label = if (shiftState > 0) ch.uppercase() else ch
                val hint = if (longPressSymbolsEnabled && isLatin) secondaryHints[ch].orEmpty() else ""
                val key = createKeyView(label, weight = 1f, hintText = hint).apply {
                    baseKeyText = ch
                    isLetterKey = true
                }
                letterKeyViews.add(key)
                bindLetterKeyEvents(key, ch, hint)
                row1.addView(key)
            }

            if (r2.size <= 9) addSpacer(row2, 0.45f)
            for (ch in r2) {
                val label = if (shiftState > 0) ch.uppercase() else ch
                val hint = if (longPressSymbolsEnabled && isLatin) secondaryHints[ch].orEmpty() else ""
                val key = createKeyView(label, weight = 1f, hintText = hint).apply {
                    baseKeyText = ch
                    isLetterKey = true
                }
                letterKeyViews.add(key)
                bindLetterKeyEvents(key, ch, hint)
                row2.addView(key)
            }
            if (r2.size <= 9) addSpacer(row2, 0.45f)

            val shiftLabel = when (shiftState) { 2 -> "⇪"; 1 -> "⬆"; else -> "⇧" }
            val shiftKey = createKeyView(shiftLabel, 1.4f, shiftState == 0, shiftState > 0, 18f)
            shiftKeyView = shiftKey
            shiftKey.setOnClickListener {
                keyFeedback()
                val now = System.currentTimeMillis()
                shiftState = when {
                    shiftState == 1 && (now - lastShiftTapTime) < 350L -> 2
                    shiftState == 0 -> 1
                    else -> 0
                }
                lastShiftTapTime = now
                updateShiftVisualsInPlace()
            }
            row3.addView(shiftKey)

            for (ch in r3) {
                val label = if (shiftState > 0) ch.uppercase() else ch
                val hint = if (longPressSymbolsEnabled && isLatin) secondaryHints[ch].orEmpty() else ""
                val key = createKeyView(label, weight = 1f, hintText = hint).apply {
                    baseKeyText = ch
                    isLetterKey = true
                }
                letterKeyViews.add(key)
                bindLetterKeyEvents(key, ch, hint)
                row3.addView(key)
            }

            row3.addView(createBackspaceKey(weight = 1.4f))
        } else {
            val r1 = if (!isMoreSymbols) listOf("@", "#", "$", "_", "&", "-", "+", "(", ")", "/")
            else listOf("~", "`", "|", "•", "√", "π", "÷", "×", "{", "}")
            val r2 = if (!isMoreSymbols) listOf("*", "\"", "'", ":", ";", "!", "?", "%", "=")
            else listOf("£", "€", "¥", "^", "°", "[", "]", "\\", "<")
            val r3 = if (!isMoreSymbols) listOf("1234", "(", ")", "-", "_", "/", ":")
            else listOf(">", "©", "®", "™", "✓", "«", "»")

            for (sym in r1) {
                val key = createKeyView(sym, 1f, textSizeSp = 17f)
                key.setOnClickListener { showKeyPopup(key, sym); onSymbolPressed(sym) }
                row1.addView(key)
            }
            addSpacer(row2, 0.4f)
            for (sym in r2) {
                val key = createKeyView(sym, 1f, textSizeSp = 17f)
                key.setOnClickListener { showKeyPopup(key, sym); onSymbolPressed(sym) }
                row2.addView(key)
            }
            addSpacer(row2, 0.4f)

            val moreBtn = createKeyView(if (isMoreSymbols) "123" else "=\\<", 1.4f, isSpecial = true, textSizeSp = 13f)
            moreBtn.setOnClickListener { keyFeedback(); isMoreSymbols = !isMoreSymbols; renderKeyboard() }
            row3.addView(moreBtn)

            for (sym in r3) {
                if (sym == "1234") {
                    val numBtn = createKeyView("1234", 1.2f, isSpecial = true, textSizeSp = 12f)
                    numBtn.setOnClickListener { keyFeedback(); showPanel(Panel.NUMPAD) }
                    row3.addView(numBtn)
                } else {
                    val key = createKeyView(sym, 1f, textSizeSp = 17f)
                    key.setOnClickListener { showKeyPopup(key, sym); onSymbolPressed(sym) }
                    row3.addView(key)
                }
            }
            row3.addView(createBackspaceKey(weight = 1.4f))
        }

        renderBottomRow()
    }

    /**
     * Updates letter case & Shift key appearance in-place without recreating 30+ key views or LiquidGlass shaders.
     */
    private fun updateShiftVisualsInPlace() {
        if (isSymbols || letterKeyViews.isEmpty()) return
        val upper = shiftState > 0
        glideLetterViews.clear()
        for (key in letterKeyViews) {
            val base = key.baseKeyText
            val label = if (upper) base.uppercase() else base
            if (key.text.toString() != label) {
                key.text = label
            }
            if (label.length == 1) {
                glideLetterViews.add(key to label[0])
            }
        }
        val sk = shiftKeyView ?: return
        val shiftLabel = when (shiftState) { 2 -> "⇪"; 1 -> "⬆"; else -> "⇧" }
        if (sk.text.toString() != shiftLabel) sk.text = shiftLabel
        val isAccent = shiftState > 0
        val pal = themePaletteColors()
        sk.setTextColor(if (isAccent || bgEnabled || liquidGlassEnabled) Color.WHITE else pal[4])
        val bg = sk.background
        if (bg is LiquidGlassKeyDrawable) {
            bg.updateStyle(special = !isAccent, accent = isAccent)
        } else {
            sk.background = makeKeyDrawable(isSpecial = !isAccent, isAccent = isAccent, targetView = sk)
        }
    }

    private fun bindLetterKeyEvents(key: KeyButton, baseChar: String, hint: String) {
        val initialLabel = if (shiftState > 0) baseChar.uppercase() else baseChar
        if (initialLabel.length == 1) {
            glideLetterViews.add(key to initialLabel[0])
        }
        if (lowLatencyEnabled) {
            key.setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        val cur = if (shiftState > 0) baseChar.uppercase() else baseChar
                        showKeyPopup(key, cur, autoHideMs = 450L)
                    }
                    MotionEvent.ACTION_UP -> {
                        mainHandler.removeCallbacks(hidePopupRunnable)
                        mainHandler.postDelayed(hidePopupRunnable, 95L)
                    }
                    MotionEvent.ACTION_CANCEL -> dismissKeyPopup()
                }
                false
            }
        }
        key.setOnClickListener {
            val cur = if (shiftState > 0) baseChar.uppercase() else baseChar
            showKeyPopup(key, cur, autoHideMs = if (lowLatencyEnabled) 95L else 155L)
            onTextKeyPressed(cur)
        }
        if (hint.isNotEmpty()) {
            key.setOnLongClickListener {
                vibrateClick(22L)
                showKeyPopup(key, hint)
                if (activeLang.layout == KeyboardLayoutType.VI_VNI_PC && composing.isNotEmpty() && hint.length == 1 && VietnameseInput.isVniModifier(hint[0])) {
                    onVniNumberPressed(hint[0])
                } else {
                    onSymbolPressed(hint)
                }
                true
            }
        }
    }

    private fun renderBottomRow() {
        rowBottom.removeAllViews()

        val modeKey = createKeyView(if (isSymbols) "ABC" else "?123", 1.3f, isSpecial = true, textSizeSp = 13f)
        modeKey.setOnClickListener {
            keyFeedback(); commitComposing(); isSymbols = !isSymbols; isMoreSymbols = false; renderKeyboard()
        }
        rowBottom.addView(modeKey)

        if (showCommaKey) {
            val commaKey = createKeyView(",", 0.85f, isSpecial = true, textSizeSp = 18f)
            commaKey.setOnClickListener {
                keyFeedback(); stopSimulatedTyping(); commitComposing()
                currentInputConnection?.commitText(if (autoSpaceAfterPunct) ", " else ",", 1)
            }
            rowBottom.addView(commaKey)
        }

        val showEmojiBtn = if (isSymbols) emojiOnSymbolEnabled else showEmojiKey
        if (showEmojiBtn) {
            val emojiKey = createKeyView("😊", 0.9f, isSpecial = true, textSizeSp = 15.5f)
            emojiKey.setOnClickListener { keyFeedback(); commitComposing(); showPanel(Panel.EMOJI) }
            rowBottom.addView(emojiKey)
        }

        if (showLangKey) {
            val globeKey = createKeyView("🌐", 0.85f, isSpecial = true, textSizeSp = 14.5f)
            globeKey.setOnClickListener { keyFeedback(); cycleActiveLanguage() }
            globeKey.setOnLongClickListener {
                vibrateClick(22L)
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.showInputMethodPicker()
                true
            }
            rowBottom.addView(globeKey)
        }

        val spaceKey = createKeyView(activeLang.displayName.substringBefore(" ("), 3.8f, isSpecial = false, textSizeSp = 12f)
        val pal = themePaletteColors()
        spaceKey.setTextColor(if (bgEnabled || liquidGlassEnabled) Color.WHITE else pal[5])
        attachSpacebarGestures(spaceKey)
        rowBottom.addView(spaceKey)

        if (showPeriodKey) {
            val dotKey = createKeyView(".", 0.9f, isSpecial = true, textSizeSp = 18f, hintText = "…")
            dotKey.setOnClickListener {
                keyFeedback(); stopSimulatedTyping(); commitComposing()
                currentInputConnection?.commitText(if (autoSpaceAfterPunct) ". " else ".", 1)
            }
            dotKey.setOnLongClickListener {
                vibrateClick(20L)
                showingQuickPunctuation = true
                updateTopStrip()
                true
            }
            rowBottom.addView(dotKey)
        }

        val enterKey = createKeyView(getActionLabel(currentInputEditorInfo), 1.6f, isSpecial = false, isAccent = true, textSizeSp = 15f)
        enterKey.setOnClickListener { keyFeedback(); stopSimulatedTyping(); handleEnterAction() }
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
                    downX = event.x; lastCursorX = event.x
                    isGliding = false; longPressed = false
                    mainHandler.removeCallbacks(longPressRunner)
                    mainHandler.postDelayed(longPressRunner, 550L)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val totalDx = event.x - downX
                    if (gestureCursorEnabled && !isGliding && abs(totalDx) > thresholdPx) {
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
                    if (!isGliding && !longPressed) handleSpaceTap()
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
        keyFeedback()
        stopSimulatedTyping()
        showingQuickPunctuation = false

        val ic = currentInputConnection ?: return
        val wasComposing = composing.isNotEmpty()
        if (wasComposing) {
            val rawWord = composing.toString()
            val corrected = TextIntelligence.autoCorrectWord(
                word = rawWord,
                shortcuts = shortcuts,
                shorthandAuto = shorthandAutoReplace,
                autoCorrect = autoCorrectEnabled,
                grammarCheck = grammarCheckEnabled,
                blockOffensive = blockOffensiveEnabled
            )
            ic.setComposingText(corrected, 1)
            ic.finishComposingText()
            lastCommittedWord = corrected
            rememberLearnedWordInMemory(corrected)
            clearComposingBuffers()
        }

        val now = System.currentTimeMillis()
        if (doubleSpacePeriodEnabled && !wasComposing && (now - lastSpaceTapTime) < 360L) {
            val before = ic.getTextBeforeCursor(3, 0)?.toString().orEmpty()
            if (before.length >= 2 && before.endsWith(" ") && before[before.length - 2].isLetterOrDigit()) {
                ic.deleteSurroundingText(1, 0)
                ic.commitText(". ", 1)
                lastSpaceTapTime = 0L
                if (shiftState == 0 && autoCapEnabled && shouldAutoCap(currentInputEditorInfo)) {
                    shiftState = 1; updateShiftVisualsInPlace()
                }
                updateTopStrip()
                return
            }
        }

        ic.commitText(" ", 1)
        lastSpaceTapTime = now
        if (shiftState == 0 && autoCapEnabled && shouldAutoCap(currentInputEditorInfo)) {
            shiftState = 1; updateShiftVisualsInPlace()
        }
        updateTopStrip()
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
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.isPressed = true
                    downX = event.rawX; lastSwipeX = event.rawX
                    isSwipingDelete = false; swipedAccumulator.clear()
                    keyFeedback(); stopSimulatedTyping(); handleBackspace()
                    isDeletingHeld = true
                    mainHandler.removeCallbacks(deleteRunnable)
                    mainHandler.postDelayed(deleteRunnable, 420L)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val movedLeft = downX - event.rawX
                    if (gestureDeleteEnabled && !isSwipingDelete && movedLeft > swipeThreshold) {
                        isSwipingDelete = true
                        isDeletingHeld = false
                        mainHandler.removeCallbacks(deleteRunnable)
                        commitComposing()
                    }
                    if (isSwipingDelete) {
                        val deltaLeft = lastSwipeX - event.rawX
                        if (deltaLeft >= wordStepPx) {
                            val steps = (deltaLeft / wordStepPx).toInt()
                            repeat(steps) {
                                val removed = deleteOneWordBeforeCursor()
                                if (removed.isNotEmpty()) swipedAccumulator.insert(0, removed)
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
        if (!ic.deleteSurroundingText(deleteLen, 0)) {
            val cpCount = removed.codePointCount(0, removed.length)
            repeat(cpCount) { dispatchHardBackspace(ic) }
        }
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
        val pal = themePaletteColors()
        val tv = KeyButton(this)
        val lp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, weight)
        val m = dp(2)
        lp.setMargins(m, 0, m, 0)
        tv.layoutParams = lp
        tv.text = label
        tv.hintLabel = hintText
        tv.springBounceEnabled = springBounceEnabled
        tv.hintColor = if (bgEnabled || liquidGlassEnabled) Color.argb(210, 235, 242, 255) else pal[5]
        tv.gravity = Gravity.CENTER
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, (textSizeSp + Prefs.fontDeltaSp(fontScaleLevel)).coerceAtLeast(10f))
        tv.setTextColor(if (isAccent || bgEnabled || liquidGlassEnabled) Color.WHITE else pal[4])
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

    // ==================== INPUT LOGIC (TELEX + VNI/PC + MULTILINGUAL) ====================

    private fun onTextKeyPressed(text: String) {
        keyFeedback()
        stopSimulatedTyping()
        showingQuickPunctuation = false
        val ic = currentInputConnection ?: return

        if (V7InputHelper.shouldBypassComposing(currentInputEditorInfo?.inputType ?: 0)) {
            clearComposingBuffers()
            ic.commitText(text, 1)
        } else if (text.length == 1) {
            val ch = text[0]
            when (activeLang.layout) {
                KeyboardLayoutType.VI_TELEX, KeyboardLayoutType.ABCD -> {
                    rawComposing.append(ch)
                    val isVi = activeLang.code == "vi"
                    val updated = if (isVi) {
                        VietnameseInput.processTelex(composing.toString(), ch)
                    } else {
                        composing.toString() + ch
                    }
                    composing.clear(); composing.append(updated)
                    if (isVi || spellCheckEnabled) {
                        lastInternalComposingMs = SystemClock.uptimeMillis()
                        editorHasComposingSpan = true
                        ic.setComposingText(composing.toString(), 1)
                    } else {
                        ic.commitText(composing.toString(), 1)
                        clearComposingBuffers()
                    }
                }
                KeyboardLayoutType.VI_VNI_PC -> {
                    rawComposing.append(ch)
                    composing.append(ch)
                    lastInternalComposingMs = SystemClock.uptimeMillis()
                    editorHasComposingSpan = true
                    ic.setComposingText(composing.toString(), 1)
                }
                else -> {
                    rawComposing.append(ch)
                    composing.append(ch)
                    if (spellCheckEnabled) {
                        lastInternalComposingMs = SystemClock.uptimeMillis()
                        editorHasComposingSpan = true
                        ic.setComposingText(composing.toString(), 1)
                    } else {
                        ic.commitText(ch.toString(), 1)
                        clearComposingBuffers()
                    }
                }
            }
        } else {
            commitComposing()
            ic.commitText(text, 1)
        }

        updateTopStrip()
        if (shiftState == 1) {
            shiftState = 0
            updateShiftVisualsInPlace()
        }
    }

    private fun onVniNumberPressed(digit: Char) {
        val ic = currentInputConnection ?: return
        rawComposing.append(digit)
        val updated = VietnameseInput.processVni(composing.toString(), digit)
        composing.clear(); composing.append(updated)
        lastInternalComposingMs = SystemClock.uptimeMillis()
        editorHasComposingSpan = true
        ic.setComposingText(composing.toString(), 1)
        updateTopStrip()
    }

    private fun onSymbolPressed(sym: String) {
        keyFeedback()
        stopSimulatedTyping()
        showingQuickPunctuation = false
        commitComposing()
        currentInputConnection?.commitText(sym, 1)
        updateTopStrip()
    }

    private fun handleBackspace() {
        val ic = currentInputConnection ?: return
        if (composing.isNotEmpty()) {
            val curComp = composing.toString()
            val before = try { ic.getTextBeforeCursor(curComp.length, 0)?.toString() } catch (_: Exception) { null }
            if (editorHasComposingSpan && V7InputHelper.isComposingInSync(curComp, before)) {
                val shortened = V7InputHelper.dropLastCodePoint(curComp)
                composing.clear(); composing.append(shortened)
                if (rawComposing.isNotEmpty()) {
                    val rawShort = V7InputHelper.dropLastCodePoint(rawComposing.toString())
                    rawComposing.clear(); rawComposing.append(rawShort)
                }
                if (composing.isEmpty()) {
                    rawComposing.clear()
                    lastInternalComposingMs = SystemClock.uptimeMillis()
                    editorHasComposingSpan = false
                    if (!ic.commitText("", 1)) {
                        ic.setComposingText("", 1)
                        ic.finishComposingText()
                    }
                } else {
                    lastInternalComposingMs = SystemClock.uptimeMillis()
                    ic.setComposingText(composing.toString(), 1)
                }
                updateTopStrip()
                return
            } else {
                ic.finishComposingText()
                clearComposingBuffers()
                updateTopStrip()
            }
        }

        val selected = try { ic.getSelectedText(0) } catch (_: Exception) { null }
        if (!selected.isNullOrEmpty()) {
            undoDeletedText = selected.toString()
            undoPastedCount = 0
            if (!ic.commitText("", 1)) {
                dispatchHardBackspace(ic)
            }
            return
        }
        dispatchHardBackspace(ic)
    }

    private fun dispatchHardBackspace(ic: InputConnection) {
        val now = SystemClock.uptimeMillis()
        val flags = KeyEvent.FLAG_SOFT_KEYBOARD or KeyEvent.FLAG_KEEP_TOUCH_MODE
        val downSent = ic.sendKeyEvent(
            KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL, 0, 0, KeyCharacterMap.VIRTUAL_KEYBOARD, 0, flags)
        )
        val upSent = ic.sendKeyEvent(
            KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL, 0, 0, KeyCharacterMap.VIRTUAL_KEYBOARD, 0, flags)
        )
        if (!downSent || !upSent) {
            if (!ic.deleteSurroundingTextInCodePoints(1, 0)) {
                ic.deleteSurroundingText(1, 0)
            }
        }
    }

    private fun clearComposingBuffers() {
        composing.clear()
        rawComposing.clear()
        editorHasComposingSpan = false
    }

    private fun commitComposing() {
        if (composing.isNotEmpty()) {
            currentInputConnection?.finishComposingText()
            clearComposingBuffers()
            if (::rootView.isInitialized) updateTopStrip()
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
        return ic.getCursorCapsMode(inputType) != 0
    }

    private fun rememberLearnedWordInMemory(word: String) {
        val w = word.trim()
        if (w.length < 2 || w.length > 32) return
        learnedWords.removeAll { it.equals(w, ignoreCase = true) }
        learnedWords.add(0, w)
        while (learnedWords.size > 200) learnedWords.removeAt(learnedWords.lastIndex)
        ioExecutor.execute {
            Prefs.recordLearnedWord(applicationContext, w)
        }
    }

    private fun resolveVibrator(): Vibrator? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun keyFeedback() {
        vibrateClick(vibrateMs)
        if (soundEnabled) {
            try { audioManager?.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD) } catch (_: Exception) {}
        }
    }

    private fun vibrateClick(durationMs: Long = 12L) {
        if (!vibrateEnabled) return
        try {
            val v = cachedVibrator ?: resolveVibrator().also { cachedVibrator = it } ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(durationMs)
            }
        } catch (_: Exception) {
        }
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()
}
