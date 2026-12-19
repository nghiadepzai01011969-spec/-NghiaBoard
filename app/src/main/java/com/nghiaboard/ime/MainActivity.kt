package com.nghiaboard.ime

import android.Manifest
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat

class MainActivity : AppCompatActivity() {

    private enum class Page(val title: String) {
        HOME("Cài đặt NghiaBoard"),
        LANGUAGES("Ngôn ngữ (${LanguageCatalog.allLanguages.size})"),
        PREFERENCES("Lựa chọn ưu tiên"),
        THEME("Giao diện"),
        CORRECTION("Chỉnh sửa & Đề xuất"),
        GLIDE("Nhập bằng cách lướt"),
        EMOJI_STICKERS("Emoji, Nhãn dán & GIF"),
        CLIPBOARD("Bảng nhớ tạm"),
        VOICE("Nhập liệu bằng giọng nói"),
        SHORTCUTS("Từ điển & Gõ tắt tiếng Việt")
    }

    private lateinit var btnNavBack: TextView
    private lateinit var ivTopLogo: ImageView
    private lateinit var tvTopTitle: TextView
    private lateinit var mainScroll: ScrollView
    private lateinit var pageContainer: LinearLayout

    private var currentPage = Page.HOME
    private val ownedBitmaps = mutableListOf<Bitmap>()
    private var previewGlassBackdrop: LiquidGlassBackdrop? = null
    private var shouldRefreshOnResume = false

    // Live Home references updated in onResume() without clearing test box / search state
    private var tvHomeImeStatus: TextView? = null
    private var btnHomePermMedia: TextView? = null
    private var btnHomePermMic: TextView? = null
    private var btnHomePermContact: TextView? = null
    private var tvHomeLangSubtitle: TextView? = null

    private val pickBgLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            if (BgImageHelper.importPickedImage(this, uri)) {
                shouldRefreshOnResume = true
                startActivity(Intent(this, CropBgActivity::class.java))
            } else {
                Toast.makeText(this, "Không mở được tấm ảnh này", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val pickStickerLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val saved = MediaAndStickerHelper.addCustomStickerFromUri(this, uri)
            if (saved != null) {
                Toast.makeText(this, "Đã thêm nhãn dán tự làm!", Toast.LENGTH_SHORT).show()
                renderCurrentPage()
            } else {
                Toast.makeText(this, "Không tạo được nhãn dán từ ảnh này", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val permLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        renderCurrentPage()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        btnNavBack = findViewById(R.id.btnNavBack)
        ivTopLogo = findViewById(R.id.ivTopLogo)
        tvTopTitle = findViewById(R.id.tvTopTitle)
        mainScroll = findViewById(R.id.mainScroll)
        pageContainer = findViewById(R.id.pageContainer)
        findViewById<TextView>(R.id.tvVersionBadge)?.text = try {
            val vn = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty().substringBefore('-')
            if (vn.isNotEmpty()) "v$vn" else "v7.1"
        } catch (_: Exception) {
            "v7.1"
        }

        btnNavBack.setOnClickListener { navigateTo(Page.HOME) }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (currentPage != Page.HOME) {
                    navigateTo(Page.HOME)
                } else {
                    finish()
                }
            }
        })

        // Support deep-link request from IME (e.g. request mic/media permission or open specific section)
        val openSection = intent?.getStringExtra("open_section")
        val autoPerm = intent?.getStringExtra("request_perm")
        if (autoPerm == "mic") {
            permLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
        } else if (autoPerm == "media") {
            requestMediaPerm()
        }
        val initialPage = when (openSection) {
            "languages" -> Page.LANGUAGES
            "preferences" -> Page.PREFERENCES
            "theme" -> Page.THEME
            "correction" -> Page.CORRECTION
            "glide" -> Page.GLIDE
            "stickers" -> Page.EMOJI_STICKERS
            "clipboard" -> Page.CLIPBOARD
            "voice" -> Page.VOICE
            "shortcuts" -> Page.SHORTCUTS
            else -> Page.HOME
        }
        navigateTo(initialPage)
    }

    override fun onResume() {
        super.onResume()
        if (shouldRefreshOnResume) {
            shouldRefreshOnResume = false
            renderCurrentPage()
        } else if (currentPage == Page.HOME) {
            refreshHomeDynamicBadges()
        }
    }

    override fun onDestroy() {
        recycleOwnedBitmaps()
        super.onDestroy()
    }

    private fun recycleOwnedBitmaps() {
        ownedBitmaps.forEach { if (!it.isRecycled) it.recycle() }
        ownedBitmaps.clear()
        previewGlassBackdrop?.recycle()
        previewGlassBackdrop = null
    }

    private fun requestMediaPerm() {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        permLauncher.launch(arrayOf(perm))
    }

    private fun navigateTo(page: Page) {
        currentPage = page
        renderCurrentPage()
        mainScroll.post { mainScroll.scrollTo(0, 0) }
    }

    private fun renderCurrentPage() {
        recycleOwnedBitmaps()
        tvHomeImeStatus = null
        btnHomePermMedia = null
        btnHomePermMic = null
        btnHomePermContact = null
        tvHomeLangSubtitle = null
        pageContainer.removeAllViews()

        val isHome = currentPage == Page.HOME
        btnNavBack.visibility = if (isHome) View.GONE else View.VISIBLE
        ivTopLogo.visibility = if (isHome) View.VISIBLE else View.GONE
        tvTopTitle.text = currentPage.title

        when (currentPage) {
            Page.HOME -> renderHomePage()
            Page.LANGUAGES -> renderLanguagesPage()
            Page.PREFERENCES -> renderPreferencesPage()
            Page.THEME -> renderThemePage()
            Page.CORRECTION -> renderCorrectionPage()
            Page.GLIDE -> renderGlidePage()
            Page.EMOJI_STICKERS -> renderEmojiStickersPage()
            Page.CLIPBOARD -> renderClipboardPage()
            Page.VOICE -> renderVoicePage()
            Page.SHORTCUTS -> renderShortcutsPage()
        }
    }

    // ==================== PAGE 0: GBOARD-STYLE HOME ====================

    private fun renderHomePage() {
        // Quick Setup Card + Live IME Status Badge
        val setupCard = makeCard()
        setupCard.addView(makeSectionTitle("Kích hoạt nhanh"))
        val statusTv = TextView(this).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, 0, 0, dp(8))
        }
        tvHomeImeStatus = statusTv
        setupCard.addView(statusTv)

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42))
        }
        btnRow.addView(makeActionBtn("1. Bật bàn phím", isAccent = true, weight = 1f) {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        })
        btnRow.addView(makeActionBtn("2. Chọn NghiaBoard", isAccent = false, weight = 1f, marginStartDp = 8) {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showInputMethodPicker()
        })
        setupCard.addView(btnRow)

        // Permissions quick status row
        setupCard.addView(makeSubText("Quyền nâng cao (chạm để cấp quyền):", topMarginDp = 10))
        val permRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(34))
                .apply { topMargin = dp(4) }
        }
        val bMedia = makeActionBtn("+ Quyền Ảnh", isAccent = true, weight = 1f, textSp = 11.5f) {
            requestMediaPerm()
        }
        val bMic = makeActionBtn("+ Micro", isAccent = true, weight = 1f, marginStartDp = 6, textSp = 11.5f) {
            permLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
        }
        val bContact = makeActionBtn("+ Danh bạ", isAccent = true, weight = 1f, marginStartDp = 6, textSp = 11.5f) {
            permLauncher.launch(arrayOf(Manifest.permission.READ_CONTACTS))
        }
        btnHomePermMedia = bMedia
        btnHomePermMic = bMic
        btnHomePermContact = bContact
        permRow.addView(bMedia)
        permRow.addView(bMic)
        permRow.addView(bContact)
        setupCard.addView(permRow)
        pageContainer.addView(setupCard)

        // Gboard Settings Menu List
        val menuCard = makeCard(topMarginDp = 12)
        val enabledLangs = Prefs.getEnabledLanguageIds(this)
        val langSummary = enabledLangs.take(3).joinToString(", ") { LanguageCatalog.findById(it).shortLabel }

        val langRow = makeGboardMenuRow("🌐", "Ngôn ngữ", "Đang bật ${enabledLangs.size} ($langSummary) • Hỗ trợ ${LanguageCatalog.allLanguages.size} ngôn ngữ") {
            navigateTo(Page.LANGUAGES)
        }
        tvHomeLangSubtitle = (langRow.getChildAt(1) as? LinearLayout)?.getChildAt(1) as? TextView
        menuCard.addView(langRow)
        menuCard.addView(makeDivider())
        menuCard.addView(makeGboardMenuRow("⚙️", "Lựa chọn ưu tiên", "Hàng số, cỡ chữ, độ trễ gõ, bàn phím nổi, kích thước, một tay") {
            navigateTo(Page.PREFERENCES)
        })
        menuCard.addView(makeDivider())
        menuCard.addView(makeGboardMenuRow("🎨", "Giao diện", "Liquid Glass (khúc xạ, viền bắt sáng, xem trước), màu Gboard & ảnh nền") {
            navigateTo(Page.THEME)
        })
        menuCard.addView(makeDivider())
        menuCard.addView(makeGboardMenuRow("✍️", "Chỉnh sửa văn bản & Đề xuất", "Tự sửa, viết hoa, chính tả, ngữ pháp, danh bạ, Trả lời thông minh") {
            navigateTo(Page.CORRECTION)
        })
        menuCard.addView(makeDivider())
        menuCard.addView(makeGboardMenuRow("✨", "Nhập bằng cách lướt", "Lướt để gõ, vệt cử chỉ, trượt xóa & trượt con trỏ") {
            navigateTo(Page.GLIDE)
        })
        menuCard.addView(makeDivider())
        menuCard.addView(makeGboardMenuRow("😊", "Biểu tượng cảm xúc, Nhãn dán & GIF", "Thanh Emoji nhanh, cỡ Emoji & tạo nhãn dán từ ảnh") {
            navigateTo(Page.EMOJI_STICKERS)
        })
        menuCard.addView(makeDivider())
        menuCard.addView(makeGboardMenuRow("📋", "Bảng nhớ tạm", "Ghim/lọc ảnh chụp màn hình, kiểm tra commitContent & Dán giả lập") {
            navigateTo(Page.CLIPBOARD)
        })
        menuCard.addView(makeDivider())
        menuCard.addView(makeGboardMenuRow("🎤", "Nhập liệu bằng giọng nói", "Nút Mic thu giọng qua Google/Android chèn thẳng chữ") {
            navigateTo(Page.VOICE)
        })
        menuCard.addView(makeDivider())
        menuCard.addView(makeGboardMenuRow("⚡", "Từ điển & Gõ tắt tiếng Việt", "Tích hợp 90+ từ gõ nhanh tiếng Việt, tự chỉnh theo ý muốn") {
            navigateTo(Page.SHORTCUTS)
        })
        pageContainer.addView(menuCard)

        // Direct Test Box with real commitContent image/sticker receiver
        val testCard = makeCard(topMarginDp = 12)
        testCard.addView(makeSectionTitle("Ô test bàn phím & kiểm tra commitContent"))
        val tvCompatLog = makeSubText("Hỗ trợ nhận ảnh/nhãn dán (image/*) — mở Bộ nhớ → 🖼 Ảnh & MH để test gửi trực tiếp.")
        testCard.addView(tvCompatLog)

        val ivReceived = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(110))
                .apply { topMargin = dp(8); bottomMargin = dp(6) }
            setBackgroundResource(R.drawable.bg_key_special)
            scaleType = ImageView.ScaleType.FIT_CENTER
            visibility = View.GONE
        }
        testCard.addView(ivReceived)

        val et = EditText(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(115))
                .apply { topMargin = dp(6) }
            setBackgroundResource(R.drawable.bg_key_special)
            gravity = Gravity.TOP or Gravity.START
            hint = "Chạm vào đây để test bàn phím nổi, lướt gõ, mic, gửi ảnh chụp MH / nhãn dán commitContent..."
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            setPadding(dp(10), dp(10), dp(10), dp(10))
            setTextColor(ContextCompat.getColor(context, R.color.kb_text_primary))
            setHintTextColor(ContextCompat.getColor(context, R.color.kb_text_secondary))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        }
        ViewCompat.setOnReceiveContentListener(
            et,
            arrayOf("image/*", "image/png", "image/jpeg", "image/webp", "image/gif")
        ) { _, payload ->
            val clip = payload.clip
            if (clip.itemCount > 0) {
                val uri = clip.getItemAt(0).uri
                val mime = if (clip.description.mimeTypeCount > 0) clip.description.getMimeType(0) else "image/*"
                if (uri != null) {
                    val bmp = MediaAndStickerHelper.loadThumbnail(this, uri, 360)
                    if (bmp != null) {
                        ownedBitmaps.add(bmp)
                        ivReceived.setImageBitmap(bmp)
                        ivReceived.visibility = View.VISIBLE
                    }
                    tvCompatLog.text = "✓ Nhận commitContent thành công ($mime)!"
                    tvCompatLog.setTextColor(Color.parseColor("#4ADE80"))
                    Toast.makeText(this, "commitContent OK ($mime)", Toast.LENGTH_SHORT).show()
                    return@setOnReceiveContentListener null
                }
            }
            payload
        }
        testCard.addView(et)
        pageContainer.addView(testCard)

        refreshHomeDynamicBadges()
    }

    private fun refreshHomeDynamicBadges() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        val enabledList = imm?.enabledInputMethodList.orEmpty()
        val isEnabled = enabledList.any { it.packageName == packageName }
        val defaultIme = try {
            Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD).orEmpty()
        } catch (_: Exception) {
            ""
        }
        val isActive = defaultIme.startsWith("$packageName/")

        tvHomeImeStatus?.let { tv ->
            when {
                isActive -> {
                    tv.text = "● Đang sử dụng làm bàn phím mặc định"
                    tv.setTextColor(Color.parseColor("#4ADE80"))
                }
                isEnabled -> {
                    tv.text = "● Đã bật trong Cài đặt • Bấm Bước 2 để chọn NghiaBoard"
                    tv.setTextColor(ContextCompat.getColor(this, R.color.kb_pin))
                }
                else -> {
                    tv.text = "● Chưa kích hoạt • Bấm Bước 1 để bật trong Cài đặt"
                    tv.setTextColor(ContextCompat.getColor(this, R.color.kb_danger))
                }
            }
        }

        val mediaOk = MediaAndStickerHelper.hasMediaPermission(this)
        val micOk = MediaAndStickerHelper.hasMicPermission(this)
        val contactOk = MediaAndStickerHelper.hasContactsPermission(this)
        stylePermChip(btnHomePermMedia, mediaOk, "✓ Ảnh/MH", "+ Quyền Ảnh")
        stylePermChip(btnHomePermMic, micOk, "✓ Micro", "+ Micro")
        stylePermChip(btnHomePermContact, contactOk, "✓ Danh bạ", "+ Danh bạ")

        val enabledLangs = Prefs.getEnabledLanguageIds(this)
        val langSummary = enabledLangs.take(3).joinToString(", ") { LanguageCatalog.findById(it).shortLabel }
        tvHomeLangSubtitle?.text = "Đang bật ${enabledLangs.size} ($langSummary) • Hỗ trợ ${LanguageCatalog.allLanguages.size} ngôn ngữ"
    }

    private fun stylePermChip(btn: TextView?, granted: Boolean, okText: String, reqText: String) {
        btn ?: return
        btn.text = if (granted) okText else reqText
        btn.setBackgroundResource(if (granted) R.drawable.bg_key_normal else R.drawable.bg_key_accent)
        btn.setTextColor(if (granted) Color.parseColor("#4ADE80") else Color.WHITE)
    }

    // ==================== PAGE 1: LANGUAGES (166 LANGUAGES) ====================

    private fun renderLanguagesPage() {
        val searchCard = makeCard()
        searchCard.addView(makeSectionTitle("Tìm & bật ngôn ngữ (Tổng ${LanguageCatalog.allLanguages.size} ngôn ngữ)"))
        searchCard.addView(makeSubText("Hỗ trợ sẵn Tiếng Việt Telex, Việt Nam PC (VNI), Bàn phím ABCD và toàn bộ ${LanguageCatalog.allLanguages.size} ngôn ngữ. Tìm được cả khi gõ không dấu (vd: nhat, phap, abcd)."))

        val etSearch = EditText(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42))
                .apply { topMargin = dp(8) }
            setBackgroundResource(R.drawable.bg_key_special)
            hint = "Tìm ngôn ngữ (vd: Viet, PC, ABCD, Nga, Han, Nhat, Phap...)"
            isSingleLine = true
            setPadding(dp(10), 0, dp(10), 0)
            setTextColor(ContextCompat.getColor(context, R.color.kb_text_primary))
            setHintTextColor(ContextCompat.getColor(context, R.color.kb_text_secondary))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
        }
        searchCard.addView(etSearch)
        pageContainer.addView(searchCard)

        val listCard = makeCard(topMarginDp = 12)
        val listHolder = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        listCard.addView(listHolder)
        pageContainer.addView(listCard)

        var showAllUnfiltered = false

        fun populate(query: String) {
            listHolder.removeAllViews()
            val enabled = Prefs.getEnabledLanguageIds(this).toMutableSet()
            val filtered = LanguageCatalog.allLanguages
                .filter { V7MediaCompat.matchesLanguageQuery(it, query) }
                .sortedByDescending { enabled.contains(it.id) }

            val visible = if (showAllUnfiltered || query.isNotBlank()) filtered else filtered.take(80)
            for (lang in visible) {
                val sw = SwitchCompat(this).apply {
                    text = "${lang.displayName}  [${lang.shortLabel}]"
                    isChecked = enabled.contains(lang.id)
                    setTextColor(ContextCompat.getColor(context, R.color.kb_text_primary))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44))
                    setOnCheckedChangeListener { _, checked ->
                        val cur = Prefs.getEnabledLanguageIds(this@MainActivity).toMutableList()
                        if (checked) {
                            if (!cur.contains(lang.id)) cur.add(lang.id)
                        } else {
                            if (cur.size <= 1) {
                                isChecked = true
                                Toast.makeText(this@MainActivity, "Phải giữ ít nhất 1 ngôn ngữ", Toast.LENGTH_SHORT).show()
                                return@setOnCheckedChangeListener
                            }
                            cur.remove(lang.id)
                        }
                        Prefs.setEnabledLanguageIds(this@MainActivity, cur)
                    }
                }
                listHolder.addView(sw)
            }
            if (!showAllUnfiltered && query.isBlank() && filtered.size > 80) {
                val moreBtn = makeActionBtn("Hiện toàn bộ ${filtered.size} ngôn ngữ", isAccent = false, weight = 0f, topMarginDp = 6) {
                    showAllUnfiltered = true
                    populate(query)
                }
                listHolder.addView(moreBtn)
            }
        }

        populate("")
        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                populate(s?.toString().orEmpty())
            }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    // ==================== PAGE 2: PREFERENCES (FULL GBOARD MIRROR) ====================

    private fun renderPreferencesPage() {
        val keysCard = makeCard()
        keysCard.addView(makeSectionTitle("Phím hiển thị"))
        keysCard.addView(makeSwitch("Hàng phím số (1–0)", Prefs.showNumberRow(this)) { Prefs.setShowNumberRow(this, it) })
        keysCard.addView(makeSwitch("Phím biểu tượng cảm xúc (😊)", Prefs.showEmojiKey(this)) { Prefs.setShowEmojiKey(this, it) })
        keysCard.addView(makeSwitch("Phím chuyển đổi ngôn ngữ (🌐)", Prefs.showLangKey(this)) { Prefs.setShowLangKey(this, it) })
        keysCard.addView(makeSwitch("Phím dấu phẩy (,)", Prefs.showCommaKey(this)) { Prefs.setShowCommaKey(this, it) })
        keysCard.addView(makeSwitch("Phím dấu chấm (.)", Prefs.showPeriodKey(this)) { Prefs.setShowPeriodKey(this, it) })
        keysCard.addView(makeSwitch("Phím Micro giọng nói (🎤)", Prefs.showMicKey(this)) { Prefs.setShowMicKey(this, it) })
        pageContainer.addView(keysCard)

        val layoutCard = makeCard(topMarginDp = 12)
        layoutCard.addView(makeSectionTitle("Bố cục, Bàn phím nổi & Kích thước"))
        layoutCard.addView(makeSwitch("Chế độ Bàn phím nổi (Floating)", Prefs.isFloatingMode(this)) {
            Prefs.setFloatingMode(this, it)
        })
        layoutCard.addView(makeCycleRow("Chế độ một tay", when (Prefs.getOneHandMode(this)) {
            1 -> "Tay trái"; 2 -> "Tay phải"; else -> "Tắt"
        }) { btn ->
            val next = (Prefs.getOneHandMode(this) + 1) % 3
            Prefs.setOneHandMode(this, next)
            btn.text = when (next) { 1 -> "Tay trái"; 2 -> "Tay phải"; else -> "Tắt" }
        })
        layoutCard.addView(makeCycleRow("Chiều cao bàn phím", Prefs.heightLabel(Prefs.getKeyboardHeightLevel(this))) { btn ->
            val next = (Prefs.getKeyboardHeightLevel(this) + 1) % 5
            Prefs.setKeyboardHeightLevel(this, next)
            btn.text = Prefs.heightLabel(next)
        })
        layoutCard.addView(makeCycleRow("Cỡ chữ trên phím", Prefs.fontScaleLabel(Prefs.getFontScaleLevel(this))) { btn ->
            val next = (Prefs.getFontScaleLevel(this) + 1) % 4
            Prefs.setFontScaleLevel(this, next)
            btn.text = Prefs.fontScaleLabel(next)
        })
        layoutCard.addView(makeSliderRow("Độ rộng bàn phím nổi", Prefs.getFloatWidthPct(this) - 65, 35, { "${it + 65}%" }) {
            Prefs.setFloatWidthPct(this, it + 65)
        })
        val resetBtn = makeActionBtn("↺ Đặt lại kích thước & vị trí về mặc định", isAccent = false, weight = 0f, topMarginDp = 8) {
            Prefs.resetSizeAndFloatingToDefault(this)
            Toast.makeText(this, "Đã đưa bàn phím về kích thước mặc định!", Toast.LENGTH_SHORT).show()
            renderCurrentPage()
        }
        resetBtn.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40)).apply { topMargin = dp(8) }
        layoutCard.addView(resetBtn)
        pageContainer.addView(layoutCard)

        val pressCard = makeCard(topMarginDp = 12)
        pressCard.addView(makeSectionTitle("Nhấn phím & Hiệu năng gõ"))
        pressCard.addView(makeSwitch("Tối ưu độ trễ gõ (Phản hồi nhanh Low-Latency)", V7ExtraPrefs.isLowLatencyEnabled(this)) {
            V7ExtraPrefs.setLowLatencyEnabled(this, it)
        })
        pressCard.addView(makeSwitch("Âm thanh khi nhấn phím", Prefs.isSoundEnabled(this)) { Prefs.setSoundEnabled(this, it) })
        pressCard.addView(makeSwitch("Rung phản hồi khi nhấn phím", Prefs.isVibrateEnabled(this)) { Prefs.setVibrateEnabled(this, it) })
        pressCard.addView(makeSliderRow("Độ mạnh rung (ms)", Prefs.getVibrateMs(this) - 5, 35, { "${it + 5} ms" }) {
            Prefs.setVibrateMs(this, it + 5)
        })
        pressCard.addView(makeSwitch("Phóng to bong bóng phím khi nhấn", Prefs.isKeyPopupEnabled(this)) { Prefs.setKeyPopupEnabled(this, it) })
        pressCard.addView(makeSwitch("Nhấn giữ phím gõ số & ký tự phụ", Prefs.isLongPressSymbolsEnabled(this)) { Prefs.setLongPressSymbolsEnabled(this, it) })
        pressCard.addView(makeSwitch("Nhấn đúp phím Cách để thêm dấu chấm", Prefs.isDoubleSpacePeriodEnabled(this)) { Prefs.setDoubleSpacePeriodEnabled(this, it) })
        pressCard.addView(makeSwitch("Tự động thêm dấu cách sau dấu câu", Prefs.isAutoSpaceAfterPunctEnabled(this)) { Prefs.setAutoSpaceAfterPunctEnabled(this, it) })
        pageContainer.addView(pressCard)
    }

    // ==================== PAGE 3: THEME (GBOARD THEMES + LIQUID GLASS + PHOTO) ====================

    private fun renderThemePage() {
        val glassCard = makeCard()
        glassCard.addView(makeSectionTitle("Liquid Glass (Kính lỏng) • Xem trước trực tiếp"))
        glassCard.addView(makeSubText("Chạm vào các phím mẫu bên dưới để cảm nhận khúc xạ thấu kính, viền bắt sáng & nảy phím Spring Bounce."))

        val previewShell = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(8), dp(8), dp(8))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(64))
                .apply { topMargin = dp(8); bottomMargin = dp(6) }
        }
        glassCard.addView(previewShell)

        fun rebuildGlassPreview() {
            previewGlassBackdrop?.recycle()
            previewGlassBackdrop = null
            previewShell.removeAllViews()

            val enabled = Prefs.isLiquidGlassEnabled(this)
            val style = Prefs.getGlassBackdropStyle(this)
            val clarity = Prefs.getGlassClarityLevel(this)
            val refract = V7ExtraPrefs.getGlassRefractionLevel(this)
            val specular = V7ExtraPrefs.isGlassSpecularEnabled(this)
            val bounce = Prefs.isSpringBounceEnabled(this)
            val hasPhoto = Prefs.isBgEnabled(this)
            val bgDim = Prefs.getBgDimPercent(this)
            val bgKeyAlpha = Prefs.getBgKeyAlphaPercent(this)
            val borders = Prefs.showKeyBorders(this)
            val preset = Prefs.getThemePreset(this)

            val pal = when (preset) {
                1 -> intArrayOf(Color.parseColor("#ECEFF4"), Color.parseColor("#FFFFFF"), Color.parseColor("#D8DEE9"), Color.parseColor("#1A73E8"), Color.parseColor("#1E2433"))
                2 -> intArrayOf(Color.parseColor("#0D1B2A"), Color.parseColor("#1B314C"), Color.parseColor("#13263D"), Color.parseColor("#38BDF8"), Color.parseColor("#F1F5F9"))
                3 -> intArrayOf(Color.parseColor("#2A1624"), Color.parseColor("#44243A"), Color.parseColor("#351B2E"), Color.parseColor("#F472B6"), Color.parseColor("#FDF2F8"))
                4 -> intArrayOf(Color.parseColor("#000000"), Color.parseColor("#141418"), Color.parseColor("#0D0D11"), Color.parseColor("#4A6CF7"), Color.parseColor("#F8FAFC"))
                else -> intArrayOf(
                    ContextCompat.getColor(this, R.color.kb_background),
                    ContextCompat.getColor(this, R.color.kb_key_normal),
                    ContextCompat.getColor(this, R.color.kb_key_special),
                    ContextCompat.getColor(this, R.color.kb_key_accent),
                    ContextCompat.getColor(this, R.color.kb_text_primary)
                )
            }

            if (enabled) {
                val usePhoto = hasPhoto && (style == 0 || style == 4)
                if (usePhoto) {
                    val photo = BgImageHelper.loadBitmapSafe(Prefs.getCroppedBgFile(this), 720)
                    val bd = if (photo != null) LiquidGlassFactory.createFromPhoto(photo) else LiquidGlassFactory.createPresetBackdrop(0)
                    previewGlassBackdrop = bd
                    previewShell.background = KeyboardBgDrawable(bd.backdropBitmap, bgDim)
                } else if (style == 4) {
                    previewShell.setBackgroundColor(Color.argb(96, 18, 26, 44))
                } else {
                    val bd = LiquidGlassFactory.createPresetBackdrop(style)
                    previewGlassBackdrop = bd
                    previewShell.background = KeyboardBgDrawable(bd.backdropBitmap, 12)
                }
            } else if (hasPhoto) {
                val photo = BgImageHelper.loadBitmapSafe(Prefs.getCroppedBgFile(this), 720)
                if (photo != null) {
                    ownedBitmaps.add(photo)
                    previewShell.background = KeyboardBgDrawable(photo, bgDim)
                } else {
                    previewShell.setBackgroundColor(pal[0])
                }
            } else {
                previewShell.setBackgroundColor(pal[0])
            }

            val photoTintScale = if (hasPhoto) {
                val base = 0.16f + (bgKeyAlpha / 100f) * 0.84f
                if (style == 4) base * 0.72f else base
            } else if (style == 4) {
                0.78f
            } else {
                1f
            }

            val samples = listOf(
                Triple("Q", false, false),
                Triple("W", false, false),
                Triple("E", false, false),
                Triple("VI", true, false),
                Triple("↵", false, true)
            )
            for ((lbl, isSpec, isAcc) in samples) {
                val kb = KeyButton(this).apply {
                    text = lbl
                    hintLabel = if (lbl == "Q") "1" else if (lbl == "W") "2" else if (lbl == "E") "3" else ""
                    springBounceEnabled = bounce
                    gravity = Gravity.CENTER
                    setTextColor(if (isAcc || enabled || hasPhoto) Color.WHITE else pal[4])
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                    if (enabled || hasPhoto) {
                        setShadowLayer(2.5f, 0f, 1f, Color.argb(200, 0, 0, 0))
                    } else {
                        setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
                    }
                    isClickable = true
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                        .apply { setMargins(dp(3), 0, dp(3), 0) }
                    setOnClickListener { }
                }
                kb.background = if (enabled) {
                    LiquidGlassKeyDrawable(
                        shellView = previewShell,
                        keyView = kb,
                        backdropProvider = { previewGlassBackdrop },
                        isSpecial = isSpec,
                        isAccent = isAcc,
                        clarityLevel = clarity,
                        cornerRadiusPx = dp(8).toFloat(),
                        refractionLevel = refract,
                        specularEnabled = specular && borders,
                        tintScale = photoTintScale
                    )
                } else {
                    val baseCol = when {
                        isAcc -> pal[3]
                        isSpec -> pal[2]
                        else -> pal[1]
                    }
                    val alpha = when {
                        hasPhoto -> ((if (isAcc) maxOf(bgKeyAlpha, 72) else bgKeyAlpha) / 100f * 255f).toInt().coerceIn(0, 255)
                        !borders && !isAcc -> 0
                        else -> 255
                    }
                    GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dp(8).toFloat()
                        setColor(Color.argb(alpha, Color.red(baseCol), Color.green(baseCol), Color.blue(baseCol)))
                        if (hasPhoto && alpha < 120) {
                            setStroke(dp(1), Color.argb(75, 255, 255, 255))
                        } else if (preset == 1 && borders && !isAcc) {
                            setStroke(dp(1), Color.parseColor("#CBD5E1"))
                        }
                    }
                }
                previewShell.addView(kb)
            }
        }

        rebuildGlassPreview()

        glassCard.addView(makeSwitch("Bật hiệu ứng Liquid Glass", Prefs.isLiquidGlassEnabled(this)) {
            Prefs.setLiquidGlassEnabled(this, it)
            rebuildGlassPreview()
        })
        glassCard.addView(makeSwitch("Nảy phím đàn hồi (Spring Bounce)", Prefs.isSpringBounceEnabled(this)) {
            Prefs.setSpringBounceEnabled(this, it)
            rebuildGlassPreview()
        })
        glassCard.addView(makeSwitch("Viền bắt sáng & phản xạ cạnh (Specular Fresnel)", V7ExtraPrefs.isGlassSpecularEnabled(this)) {
            V7ExtraPrefs.setGlassSpecularEnabled(this, it)
            rebuildGlassPreview()
        })
        glassCard.addView(makeCycleRow("Nền kính lỏng", Prefs.glassBackdropLabel(Prefs.getGlassBackdropStyle(this))) { btn ->
            val next = (Prefs.getGlassBackdropStyle(this) + 1) % 5
            Prefs.setGlassBackdropStyle(this, next)
            btn.text = Prefs.glassBackdropLabel(next)
            rebuildGlassPreview()
        })
        glassCard.addView(makeCycleRow("Độ trong mặt kính", Prefs.glassClarityLabel(Prefs.getGlassClarityLevel(this))) { btn ->
            val next = (Prefs.getGlassClarityLevel(this) + 1) % 3
            Prefs.setGlassClarityLevel(this, next)
            btn.text = Prefs.glassClarityLabel(next)
            rebuildGlassPreview()
        })
        glassCard.addView(makeCycleRow("Độ khúc xạ thấu kính", V7ExtraPrefs.glassRefractionLabel(V7ExtraPrefs.getGlassRefractionLevel(this))) { btn ->
            val next = (V7ExtraPrefs.getGlassRefractionLevel(this) + 1) % 3
            V7ExtraPrefs.setGlassRefractionLevel(this, next)
            btn.text = V7ExtraPrefs.glassRefractionLabel(next)
            rebuildGlassPreview()
        })
        pageContainer.addView(glassCard)

        val gboardThemeCard = makeCard(topMarginDp = 12)
        gboardThemeCard.addView(makeSectionTitle("Bảng màu kiểu Gboard (khi tắt Kính lỏng)"))
        gboardThemeCard.addView(makeCycleRow("Chủ đề màu sắc", Prefs.themePresetLabel(Prefs.getThemePreset(this))) { btn ->
            val next = (Prefs.getThemePreset(this) + 1) % 5
            Prefs.setThemePreset(this, next)
            btn.text = Prefs.themePresetLabel(next)
            rebuildGlassPreview()
        })
        gboardThemeCard.addView(makeSwitch("Hiển thị đường viền phím", Prefs.showKeyBorders(this)) {
            Prefs.setShowKeyBorders(this, it)
            rebuildGlassPreview()
        })
        pageContainer.addView(gboardThemeCard)

        val photoCard = makeCard(topMarginDp = 12)
        photoCard.addView(makeSectionTitle("Ảnh nền của tôi & Chỉnh khung"))
        val hasBg = Prefs.isBgEnabled(this)
        photoCard.addView(makeSubText(
            if (hasBg) "Đang dùng ảnh nền • Tối nền ${Prefs.getBgDimPercent(this)}% • Đậm phím ${Prefs.getBgKeyAlphaPercent(this)}%"
            else "Chọn ảnh từ máy để làm nền bàn phím (có chỉnh khung hiện trực tiếp)."
        ))
        if (hasBg) {
            val bmp = BgImageHelper.loadBitmapSafe(Prefs.getCroppedBgFile(this), 900)
            if (bmp != null) {
                ownedBitmaps.add(bmp)
                val iv = ImageView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(145))
                        .apply { topMargin = dp(8); bottomMargin = dp(8) }
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    setImageBitmap(bmp)
                }
                photoCard.addView(iv)
            }
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42))
                .apply { topMargin = dp(8) }
        }
        row.addView(makeActionBtn(if (hasBg) "Đổi ảnh" else "Chèn ảnh nền", isAccent = true, weight = 1f) {
            pickBgLauncher.launch("image/*")
        })
        if (hasBg) {
            row.addView(makeActionBtn("Chỉnh khung", isAccent = false, weight = 1f, marginStartDp = 8) {
                if (Prefs.getRawBgFile(this).exists()) {
                    shouldRefreshOnResume = true
                    startActivity(Intent(this, CropBgActivity::class.java))
                } else {
                    pickBgLauncher.launch("image/*")
                }
            })
            row.addView(makeActionBtn("Xóa", isAccent = false, weight = 0.6f, marginStartDp = 8) {
                BgImageHelper.deleteAllBgFiles(this)
                renderCurrentPage()
            })
        }
        photoCard.addView(row)
        pageContainer.addView(photoCard)
    }

    // ==================== PAGE 4: TEXT CORRECTION & SUGGESTIONS ====================

    private fun renderCorrectionPage() {
        val card1 = makeCard()
        card1.addView(makeSectionTitle("Dải gợi ý & Đề xuất thông minh"))
        card1.addView(makeSwitch("Hiển thị dải gợi ý", Prefs.isSuggestionStripEnabled(this)) { Prefs.setSuggestionStripEnabled(this, it) })
        card1.addView(makeSwitch("Đề xuất từ tiếp theo (offline)", Prefs.isNextWordSuggestEnabled(this)) { Prefs.setNextWordSuggestEnabled(this, it) })
        card1.addView(makeSwitch("Trả lời thông minh (gợi ý câu nhanh)", Prefs.isSmartReplyEnabled(this)) { Prefs.setSmartReplyEnabled(this, it) })
        card1.addView(makeSwitch("Chặn từ phản cảm khỏi gợi ý", Prefs.isBlockOffensiveEnabled(this)) { Prefs.setBlockOffensiveEnabled(this, it) })
        card1.addView(makeSwitch("Đề xuất tên người liên hệ (Danh bạ)", Prefs.isContactSuggestEnabled(this)) { checked ->
            Prefs.setContactSuggestEnabled(this, checked)
            if (checked && !MediaAndStickerHelper.hasContactsPermission(this)) {
                permLauncher.launch(arrayOf(Manifest.permission.READ_CONTACTS))
            }
        })
        pageContainer.addView(card1)

        val card2 = makeCard(topMarginDp = 12)
        card2.addView(makeSectionTitle("Sửa lỗi chính tả & Ngữ pháp"))
        card2.addView(makeSwitch("Tự động sửa lỗi gõ phổ biến", Prefs.isAutoCorrectEnabled(this)) { Prefs.setAutoCorrectEnabled(this, it) })
        card2.addView(makeSwitch("Tự động viết hoa đầu câu", Prefs.isAutoCapEnabled(this)) { Prefs.setAutoCapEnabled(this, it) })
        card2.addView(makeSwitch("Kiểm tra chính tả & gạch chân từ đang gõ", Prefs.isSpellCheckEnabled(this)) { Prefs.setSpellCheckEnabled(this, it) })
        card2.addView(makeSwitch("Kiểm tra ngữ pháp cơ bản (lỗi 2 chữ hoa đầu)", Prefs.isGrammarCheckEnabled(this)) { Prefs.setGrammarCheckEnabled(this, it) })
        pageContainer.addView(card2)
    }

    // ==================== PAGE 5: GLIDE TYPING ====================

    private fun renderGlidePage() {
        val card = makeCard()
        card.addView(makeSectionTitle("Nhập bằng cách lướt & Cử chỉ"))
        card.addView(makeSwitch("Bật nhập bằng cách lướt (Glide Typing)", Prefs.isGlideTypingEnabled(this)) { Prefs.setGlideTypingEnabled(this, it) })
        card.addView(makeSwitch("Hiển thị vệt cử chỉ phát sáng", Prefs.isGlideTrailEnabled(this)) { Prefs.setGlideTrailEnabled(this, it) })
        card.addView(makeSwitch("Bật xóa bằng thao tác trượt từ ⌫", Prefs.isGestureDeleteEnabled(this)) { Prefs.setGestureDeleteEnabled(this, it) })
        card.addView(makeSwitch("Điều khiển con trỏ bằng trượt trên phím Cách", Prefs.isGestureCursorEnabled(this)) { Prefs.setGestureCursorEnabled(this, it) })
        card.addView(makeSubText("Mẹo: Kéo ngón tay lướt liên tục qua các chữ cái trên bàn phím để ghép thành từ tiếng Việt/Anh offline.", topMarginDp = 8))
        pageContainer.addView(card)
    }

    // ==================== PAGE 6: EMOJI, STICKERS & GIF ====================

    private fun renderEmojiStickersPage() {
        val optCard = makeCard()
        optCard.addView(makeSectionTitle("Tùy chọn Emoji & Biểu tượng"))
        optCard.addView(makeSwitch("Thanh truy cập nhanh Emoji trên đầu bàn phím", Prefs.isEmojiFastBarEnabled(this)) { Prefs.setEmojiFastBarEnabled(this, it) })
        optCard.addView(makeSwitch("Hiện nút Emoji trên bàn phím ký hiệu (?123)", Prefs.isEmojiOnSymbolEnabled(this)) { Prefs.setEmojiOnSymbolEnabled(this, it) })
        optCard.addView(makeCycleRow("Kích thước Emoji", Prefs.emojiSizeLabel(Prefs.getEmojiSizeLevel(this))) { btn ->
            val next = (Prefs.getEmojiSizeLevel(this) + 1) % 3
            Prefs.setEmojiSizeLevel(this, next)
            btn.text = Prefs.emojiSizeLabel(next)
        })
        pageContainer.addView(optCard)

        val stickerCard = makeCard(topMarginDp = 12)
        stickerCard.addView(makeSectionTitle("Nhãn dán tự làm từ ảnh của bạn"))
        stickerCard.addView(makeSubText("Chọn ảnh bất kỳ để tạo thành nhãn dán riêng. Khi chat (Messenger, Zalo, Telegram...), mở mục 😊 → tab 🏷️ để bấm gửi trực tiếp!"))
        val addBtn = makeActionBtn("+ Tạo nhãn dán mới từ thư viện ảnh", isAccent = true, weight = 0f) {
            pickStickerLauncher.launch("image/*")
        }
        addBtn.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42)).apply { topMargin = dp(8); bottomMargin = dp(10) }
        stickerCard.addView(addBtn)

        val stickers = MediaAndStickerHelper.listCustomStickers(this)
        if (stickers.isEmpty()) {
            stickerCard.addView(makeSubText("Chưa có nhãn dán tự làm nào."))
        } else {
            var idx = 0
            while (idx < stickers.size) {
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(88))
                        .apply { bottomMargin = dp(8) }
                }
                for (c in 0 until 3) {
                    val file = stickers.getOrNull(idx + c)
                    if (file != null) {
                        val box = LinearLayout(this).apply {
                            orientation = LinearLayout.VERTICAL
                            gravity = Gravity.CENTER
                            setBackgroundResource(R.drawable.bg_key_special)
                            setPadding(dp(4), dp(4), dp(4), dp(4))
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                                .apply { if (c < 2) marginEnd = dp(6) }
                        }
                        val bmp = BgImageHelper.loadBitmapSafe(file, 220)
                        if (bmp != null) {
                            ownedBitmaps.add(bmp)
                            val iv = ImageView(this).apply {
                                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
                                scaleType = ImageView.ScaleType.FIT_CENTER
                                setImageBitmap(bmp)
                            }
                            box.addView(iv)
                        }
                        val del = TextView(this).apply {
                            text = "Xóa"
                            gravity = Gravity.CENTER
                            setTextColor(ContextCompat.getColor(context, R.color.kb_danger))
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                            setOnClickListener {
                                MediaAndStickerHelper.deleteSticker(file)
                                renderCurrentPage()
                            }
                        }
                        box.addView(del)
                        row.addView(box)
                    } else {
                        val sp = View(this)
                        sp.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                        row.addView(sp)
                    }
                }
                stickerCard.addView(row)
                idx += 3
            }
        }
        pageContainer.addView(stickerCard)
    }

    // ==================== PAGE 7: CLIPBOARD & SCREENSHOTS ====================

    private fun renderClipboardPage() {
        val card = makeCard()
        card.addView(makeSectionTitle("Bảng nhớ tạm thông minh & Ảnh chụp màn hình"))
        card.addView(makeSwitch("Bật lịch sử Bảng nhớ tạm", Prefs.isClipboardEnabled(this)) { Prefs.setClipboardEnabled(this, it) })
        card.addView(makeSwitch("Hiện ảnh & văn bản sao chép gần đây trên thanh gợi ý", Prefs.isClipSuggestBarEnabled(this)) { Prefs.setClipSuggestBarEnabled(this, it) })
        card.addView(makeSwitch("Trích xuất SĐT, Email, Link, Địa chỉ từ văn bản copy", Prefs.isClipExtractEntitiesEnabled(this)) { Prefs.setClipExtractEntitiesEnabled(this, it) })
        card.addView(makeSwitch("Tự lưu & gợi ý ảnh chụp màn hình / ảnh mới chụp", Prefs.isClipSaveScreenshotsEnabled(this)) { checked ->
            Prefs.setClipSaveScreenshotsEnabled(this, checked)
            if (checked && !MediaAndStickerHelper.hasMediaPermission(this)) {
                requestMediaPerm()
            }
        })

        val hasMedia = MediaAndStickerHelper.hasMediaPermission(this)
        val pinnedCount = V7ExtraPrefs.getPinnedMediaIds(this).size
        card.addView(makeSubText(
            "Đã ghim $pinnedCount ảnh chụp màn hình / ảnh trong Bộ nhớ tạm. Mở Bộ nhớ → 🖼 Ảnh & MH để lọc nhanh (Tất cả / Chỉ ảnh chụp MH / Đã ghim) và xem tương thích commitContent theo app chat.",
            topMarginDp = 6
        ))
        val permBtn = makeActionBtn(
            if (hasMedia) "✓ Đã cấp quyền đọc Ảnh & Ảnh chụp màn hình" else "Cấp quyền truy cập Ảnh / Tệp ngay",
            isAccent = !hasMedia,
            weight = 0f
        ) { requestMediaPerm() }
        permBtn.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40)).apply { topMargin = dp(8) }
        card.addView(permBtn)
        pageContainer.addView(card)

        val pasteCard = makeCard(topMarginDp = 12)
        pasteCard.addView(makeSectionTitle("Dán giả lập người gõ (Đặc sản NghiaBoard)"))
        pasteCard.addView(makeSwitch("Dán kiểu giả lập người gõ từng chữ", Prefs.isHumanPasteEnabled(this)) { Prefs.setHumanPasteEnabled(this, it) })
        pasteCard.addView(makeCycleRow("Tốc độ giả lập gõ", Prefs.speedLabel(Prefs.getTypingSpeed(this))) { btn ->
            val next = (Prefs.getTypingSpeed(this) + 1) % 3
            Prefs.setTypingSpeed(this, next)
            btn.text = Prefs.speedLabel(next)
        })
        pageContainer.addView(pasteCard)
    }

    // ==================== PAGE 8: VOICE TYPING ====================

    private fun renderVoicePage() {
        val card = makeCard()
        card.addView(makeSectionTitle("Nhập liệu bằng giọng nói (Mic 🎤)"))
        card.addView(makeSubText("Dùng bộ nhận diện giọng nói Google/Android tích hợp trên máy — bấm 🎤 trên bàn phím là máy nghe trực tiếp và đẩy chữ ngược về ô nhập theo thời gian thực."))
        card.addView(makeSwitch("Hiển thị nút Micro (🎤) trên bàn phím", Prefs.showMicKey(this)) { Prefs.setShowMicKey(this, it) })
        val hasMic = MediaAndStickerHelper.hasMicPermission(this)
        val btn = makeActionBtn(
            if (hasMic) "✓ Đã cấp quyền Micro" else "Cấp quyền Micro (RECORD_AUDIO)",
            isAccent = !hasMic,
            weight = 0f
        ) {
            permLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
        }
        btn.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42)).apply { topMargin = dp(10) }
        card.addView(btn)
        pageContainer.addView(card)
    }

    // ==================== PAGE 9: VIETNAMESE SHORTHAND DICTIONARY ====================

    private fun renderShortcutsPage() {
        val topCard = makeCard()
        topCard.addView(makeSectionTitle("Bộ gõ tắt tiếng Việt (90+ từ phổ biến)"))
        topCard.addView(makeSwitch("Tự động bung từ gõ tắt khi bấm Space", Prefs.isShorthandAutoReplace(this)) {
            Prefs.setShorthandAutoReplace(this, it)
        })
        topCard.addView(makeSubText("Khi tắt tự động bung, từ thay thế vẫn luôn hiện sẵn ở vị trí đầu tiên trên thanh gợi ý để bạn chạm."))

        val addRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42))
                .apply { topMargin = dp(10) }
        }
        val etKey = EditText(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.85f).apply { marginEnd = dp(6) }
            setBackgroundResource(R.drawable.bg_key_special)
            hint = "Gõ tắt"
            isSingleLine = true
            setPadding(dp(8), 0, dp(8), 0)
            setTextColor(ContextCompat.getColor(context, R.color.kb_text_primary))
            setHintTextColor(ContextCompat.getColor(context, R.color.kb_text_secondary))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        }
        val etVal = EditText(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.45f).apply { marginEnd = dp(6) }
            setBackgroundResource(R.drawable.bg_key_special)
            hint = "Nội dung thay thế"
            isSingleLine = true
            setPadding(dp(8), 0, dp(8), 0)
            setTextColor(ContextCompat.getColor(context, R.color.kb_text_primary))
            setHintTextColor(ContextCompat.getColor(context, R.color.kb_text_secondary))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        }
        val btnAdd = makeActionBtn("Thêm", isAccent = true, weight = 0.65f) {
            val k = etKey.text.toString().trim().lowercase()
            val v = etVal.text.toString().trim()
            if (k.isEmpty() || v.isEmpty()) {
                Toast.makeText(this, "Nhập đủ từ gõ tắt và nội dung", Toast.LENGTH_SHORT).show()
                return@makeActionBtn
            }
            val map = Prefs.loadShortcuts(this)
            map[k] = v
            Prefs.saveShortcuts(this, map)
            renderCurrentPage()
        }
        addRow.addView(etKey)
        addRow.addView(etVal)
        addRow.addView(btnAdd)
        topCard.addView(addRow)

        val resetBtn = makeActionBtn("↺ Khôi phục trọn bộ 90+ từ gõ tắt tiếng Việt mặc định", isAccent = false, weight = 0f) {
            Prefs.resetShortcutsToDefault(this)
            Toast.makeText(this, "Đã khôi phục gói gõ tắt tiếng Việt!", Toast.LENGTH_SHORT).show()
            renderCurrentPage()
        }
        resetBtn.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38)).apply { topMargin = dp(8) }
        topCard.addView(resetBtn)
        pageContainer.addView(topCard)

        val listCard = makeCard(topMarginDp = 12)
        val map = Prefs.loadShortcuts(this)
        listCard.addView(makeSectionTitle("Danh sách đang bật (${map.size} từ)"))
        for ((k, v) in map) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundResource(R.drawable.bg_key_special)
                setPadding(dp(10), dp(6), dp(8), dp(6))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    .apply { bottomMargin = dp(6) }
            }
            val tv = TextView(this).apply {
                text = "$k  →  $v"
                setTextColor(ContextCompat.getColor(context, R.color.kb_text_primary))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val del = TextView(this).apply {
                text = "✕"
                setTextColor(ContextCompat.getColor(context, R.color.kb_text_secondary))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setPadding(dp(10), dp(2), dp(6), dp(2))
                setOnClickListener {
                    val m = Prefs.loadShortcuts(this@MainActivity)
                    m.remove(k)
                    Prefs.saveShortcuts(this@MainActivity, m)
                    renderCurrentPage()
                }
            }
            row.addView(tv)
            row.addView(del)
            listCard.addView(row)
        }
        pageContainer.addView(listCard)
    }

    // ==================== UI BUILDERS ====================

    private fun makeCard(topMarginDp: Int = 0): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundResource(R.drawable.bg_card)
        setPadding(dp(14), dp(12), dp(14), dp(12))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            .apply { topMargin = dp(topMarginDp) }
    }

    private fun makeSectionTitle(title: String): TextView = TextView(this).apply {
        text = title
        setTextColor(ContextCompat.getColor(context, R.color.kb_key_accent))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
        setTypeface(typeface, android.graphics.Typeface.BOLD)
        setPadding(0, 0, 0, dp(6))
    }

    private fun makeSubText(msg: String, topMarginDp: Int = 0): TextView = TextView(this).apply {
        text = msg
        setTextColor(ContextCompat.getColor(context, R.color.kb_text_secondary))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            .apply { topMargin = dp(topMarginDp) }
    }

    private fun makeDivider(): View = View(this).apply {
        setBackgroundColor(ContextCompat.getColor(context, R.color.kb_divider))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
    }

    private fun makeGboardMenuRow(icon: String, title: String, subtitle: String, onClick: () -> Unit): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(11), dp(2), dp(11))
            isClickable = true
            setOnClickListener { onClick() }

            val ic = TextView(context).apply {
                text = icon
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
                layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(10) }
            }
            val col = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val t = TextView(context).apply {
                text = title
                setTextColor(ContextCompat.getColor(context, R.color.kb_text_primary))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            }
            val s = TextView(context).apply {
                text = subtitle
                setTextColor(ContextCompat.getColor(context, R.color.kb_text_secondary))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            }
            col.addView(t)
            col.addView(s)

            val arrow = TextView(context).apply {
                text = "›"
                setTextColor(ContextCompat.getColor(context, R.color.kb_text_secondary))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
                setPadding(dp(8), 0, dp(2), 0)
            }
            addView(ic)
            addView(col)
            addView(arrow)
        }
    }

    private fun makeSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit): SwitchCompat {
        return SwitchCompat(this).apply {
            text = label
            isChecked = checked
            setTextColor(ContextCompat.getColor(context, R.color.kb_text_primary))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42))
            setOnCheckedChangeListener { _, isChecked -> onChange(isChecked) }
        }
    }

    private fun makeCycleRow(label: String, value: String, onClick: (TextView) -> Unit): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42))
                .apply { topMargin = dp(2) }
            val tv = TextView(context).apply {
                text = label
                setTextColor(ContextCompat.getColor(context, R.color.kb_text_primary))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val btn = TextView(context).apply {
                text = value
                gravity = Gravity.CENTER
                setTextColor(ContextCompat.getColor(context, R.color.kb_text_primary))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setBackgroundResource(R.drawable.bg_key_normal)
                setPadding(dp(12), 0, dp(12), 0)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34))
                setOnClickListener { onClick(this) }
            }
            addView(tv)
            addView(btn)
        }
    }

    private fun makeSliderRow(
        label: String,
        progress: Int,
        max: Int,
        formatter: (Int) -> String,
        onChanged: (Int) -> Unit
    ): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = dp(4); bottomMargin = dp(4) }
            val tv = TextView(context).apply {
                text = "$label: ${formatter(progress)}"
                setTextColor(ContextCompat.getColor(context, R.color.kb_text_primary))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            }
            val sb = SeekBar(context).apply {
                this.max = max
                this.progress = progress.coerceIn(0, max)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(seekBar: SeekBar?, p: Int, fromUser: Boolean) {
                        tv.text = "$label: ${formatter(p)}"
                        if (fromUser) onChanged(p)
                    }
                    override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                    override fun onStopTrackingTouch(seekBar: SeekBar?) {}
                })
            }
            addView(tv)
            addView(sb)
        }
    }

    private fun makeActionBtn(
        label: String,
        isAccent: Boolean,
        weight: Float,
        marginStartDp: Int = 0,
        topMarginDp: Int = 0,
        textSp: Float = 13f,
        onClick: () -> Unit
    ): TextView {
        return TextView(this).apply {
            text = label
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, textSp)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(if (isAccent) Color.WHITE else ContextCompat.getColor(context, R.color.kb_text_primary))
            setBackgroundResource(if (isAccent) R.drawable.bg_key_accent else R.drawable.bg_key_normal)
            layoutParams = if (weight > 0f) {
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, weight).apply {
                    marginStart = dp(marginStartDp)
                    topMargin = dp(topMarginDp)
                }
            } else {
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42)).apply {
                    topMargin = dp(topMarginDp)
                }
            }
            setOnClickListener { onClick() }
        }
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()
}
