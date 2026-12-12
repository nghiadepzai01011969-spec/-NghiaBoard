package com.nghiaboard.ime

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var tvBgStatus: TextView
    private lateinit var ivBgPreview: ImageView
    private lateinit var btnPickBgImage: TextView
    private lateinit var btnAdjustBgFrame: TextView
    private lateinit var btnClearBg: TextView
    private lateinit var shortcutListContainer: LinearLayout
    private var previewBitmap: Bitmap? = null

    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            if (BgImageHelper.importPickedImage(this, uri)) {
                startActivity(Intent(this, CropBgActivity::class.java))
            } else {
                Toast.makeText(this, "Không mở được tấm ảnh này", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val btnEnableIme = findViewById<TextView>(R.id.btnEnableIme)
        val btnPickIme = findViewById<TextView>(R.id.btnPickIme)
        val swTelex = findViewById<SwitchCompat>(R.id.swTelex)
        val swNumberRow = findViewById<SwitchCompat>(R.id.swNumberRow)
        val swLongPressSymbols = findViewById<SwitchCompat>(R.id.swLongPressSymbols)
        val swKeyPopup = findViewById<SwitchCompat>(R.id.swKeyPopup)
        val swDoubleSpacePeriod = findViewById<SwitchCompat>(R.id.swDoubleSpacePeriod)
        val swVibrate = findViewById<SwitchCompat>(R.id.swVibrate)
        val swHumanPaste = findViewById<SwitchCompat>(R.id.swHumanPaste)
        val swLiquidGlass = findViewById<SwitchCompat>(R.id.swLiquidGlass)
        val swSpringBounce = findViewById<SwitchCompat>(R.id.swSpringBounce)
        val btnGlassBackdrop = findViewById<TextView>(R.id.btnGlassBackdrop)
        val btnGlassClarity = findViewById<TextView>(R.id.btnGlassClarity)
        val btnSpeedSetting = findViewById<TextView>(R.id.btnSpeedSetting)
        val btnHeightSetting = findViewById<TextView>(R.id.btnHeightSetting)

        val etShortcutKey = findViewById<EditText>(R.id.etShortcutKey)
        val etShortcutValue = findViewById<EditText>(R.id.etShortcutValue)
        val btnAddShortcut = findViewById<TextView>(R.id.btnAddShortcut)
        shortcutListContainer = findViewById(R.id.shortcutListContainer)

        tvBgStatus = findViewById(R.id.tvBgStatus)
        ivBgPreview = findViewById(R.id.ivBgPreview)
        btnPickBgImage = findViewById(R.id.btnPickBgImage)
        btnAdjustBgFrame = findViewById(R.id.btnAdjustBgFrame)
        btnClearBg = findViewById(R.id.btnClearBg)

        btnEnableIme.setOnClickListener {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }

        btnPickIme.setOnClickListener {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showInputMethodPicker()
        }

        btnPickBgImage.setOnClickListener {
            pickImageLauncher.launch("image/*")
        }

        btnAdjustBgFrame.setOnClickListener {
            if (Prefs.getRawBgFile(this).exists()) {
                startActivity(Intent(this, CropBgActivity::class.java))
            } else {
                pickImageLauncher.launch("image/*")
            }
        }

        btnClearBg.setOnClickListener {
            BgImageHelper.deleteAllBgFiles(this)
            refreshBgPreview()
            Toast.makeText(this, "Đã gỡ ảnh nền bàn phím", Toast.LENGTH_SHORT).show()
        }

        swLiquidGlass.isChecked = Prefs.isLiquidGlassEnabled(this)
        swSpringBounce.isChecked = Prefs.isSpringBounceEnabled(this)
        btnGlassBackdrop.text = Prefs.glassBackdropLabel(Prefs.getGlassBackdropStyle(this))
        btnGlassClarity.text = Prefs.glassClarityLabel(Prefs.getGlassClarityLevel(this))

        swLiquidGlass.setOnCheckedChangeListener { _, isChecked -> Prefs.setLiquidGlassEnabled(this, isChecked) }
        swSpringBounce.setOnCheckedChangeListener { _, isChecked -> Prefs.setSpringBounceEnabled(this, isChecked) }
        btnGlassBackdrop.setOnClickListener {
            val next = (Prefs.getGlassBackdropStyle(this) + 1) % 5
            Prefs.setGlassBackdropStyle(this, next)
            btnGlassBackdrop.text = Prefs.glassBackdropLabel(next)
        }
        btnGlassClarity.setOnClickListener {
            val next = (Prefs.getGlassClarityLevel(this) + 1) % 3
            Prefs.setGlassClarityLevel(this, next)
            btnGlassClarity.text = Prefs.glassClarityLabel(next)
        }

        swTelex.isChecked = Prefs.isTelexEnabled(this)
        swNumberRow.isChecked = Prefs.showNumberRow(this)
        swLongPressSymbols.isChecked = Prefs.isLongPressSymbolsEnabled(this)
        swKeyPopup.isChecked = Prefs.isKeyPopupEnabled(this)
        swDoubleSpacePeriod.isChecked = Prefs.isDoubleSpacePeriodEnabled(this)
        swVibrate.isChecked = Prefs.isVibrateEnabled(this)
        swHumanPaste.isChecked = Prefs.isHumanPasteEnabled(this)
        btnSpeedSetting.text = Prefs.speedLabel(Prefs.getTypingSpeed(this))
        btnHeightSetting.text = Prefs.heightLabel(Prefs.getKeyboardHeightLevel(this))

        swTelex.setOnCheckedChangeListener { _, isChecked -> Prefs.setTelexEnabled(this, isChecked) }
        swNumberRow.setOnCheckedChangeListener { _, isChecked -> Prefs.setShowNumberRow(this, isChecked) }
        swLongPressSymbols.setOnCheckedChangeListener { _, isChecked -> Prefs.setLongPressSymbolsEnabled(this, isChecked) }
        swKeyPopup.setOnCheckedChangeListener { _, isChecked -> Prefs.setKeyPopupEnabled(this, isChecked) }
        swDoubleSpacePeriod.setOnCheckedChangeListener { _, isChecked -> Prefs.setDoubleSpacePeriodEnabled(this, isChecked) }
        swVibrate.setOnCheckedChangeListener { _, isChecked -> Prefs.setVibrateEnabled(this, isChecked) }
        swHumanPaste.setOnCheckedChangeListener { _, isChecked -> Prefs.setHumanPasteEnabled(this, isChecked) }

        btnSpeedSetting.setOnClickListener {
            val next = (Prefs.getTypingSpeed(this) + 1) % 3
            Prefs.setTypingSpeed(this, next)
            btnSpeedSetting.text = Prefs.speedLabel(next)
        }

        btnHeightSetting.setOnClickListener {
            val next = (Prefs.getKeyboardHeightLevel(this) + 1) % 5
            Prefs.setKeyboardHeightLevel(this, next)
            btnHeightSetting.text = Prefs.heightLabel(next)
        }

        btnAddShortcut.setOnClickListener {
            val key = etShortcutKey.text.toString().trim().lowercase()
            val value = etShortcutValue.text.toString().trim()
            if (key.isEmpty() || value.isEmpty()) {
                Toast.makeText(this, "Nhập đủ từ gõ tắt và nội dung thay thế", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val map = Prefs.loadShortcuts(this)
            map[key] = value
            Prefs.saveShortcuts(this, map)
            etShortcutKey.setText("")
            etShortcutValue.setText("")
            renderShortcuts()
        }

        renderShortcuts()
    }

    override fun onResume() {
        super.onResume()
        refreshBgPreview()
    }

    private fun renderShortcuts() {
        shortcutListContainer.removeAllViews()
        val map = Prefs.loadShortcuts(this)
        for ((k, v) in map) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundResource(R.drawable.bg_key_special)
                setPadding(dp(10), dp(6), dp(8), dp(6))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6) }
            }

            val label = TextView(this).apply {
                text = "$k  →  $v"
                setTextColor(ContextCompat.getColor(context, R.color.kb_text_primary))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }

            val del = TextView(this).apply {
                text = "✕"
                gravity = Gravity.CENTER
                setTextColor(ContextCompat.getColor(context, R.color.kb_text_secondary))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setPadding(dp(10), dp(2), dp(6), dp(2))
                setOnClickListener {
                    val updated = Prefs.loadShortcuts(this@MainActivity)
                    updated.remove(k)
                    Prefs.saveShortcuts(this@MainActivity, updated)
                    renderShortcuts()
                }
            }

            row.addView(label)
            row.addView(del)
            shortcutListContainer.addView(row)
        }
    }

    private fun refreshBgPreview() {
        previewBitmap?.recycle()
        previewBitmap = null

        if (Prefs.isBgEnabled(this)) {
            val bmp = BgImageHelper.loadBitmapSafe(Prefs.getCroppedBgFile(this), 900)
            if (bmp != null) {
                previewBitmap = bmp
                ivBgPreview.setImageBitmap(bmp)
                ivBgPreview.visibility = View.VISIBLE
                btnPickBgImage.text = "Đổi ảnh"
                btnAdjustBgFrame.visibility = View.VISIBLE
                btnClearBg.visibility = View.VISIBLE
                tvBgStatus.text = "Đang dùng ảnh nền • Tối nền ${Prefs.getBgDimPercent(this)}% • Đậm phím ${Prefs.getBgKeyAlphaPercent(this)}%"
                return
            }
        }

        ivBgPreview.setImageDrawable(null)
        ivBgPreview.visibility = View.GONE
        btnPickBgImage.text = "Chèn ảnh nền"
        btnAdjustBgFrame.visibility = View.GONE
        btnClearBg.visibility = View.GONE
        tvBgStatus.text = "Đang dùng nền tối mặc định"
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()

    override fun onDestroy() {
        previewBitmap?.recycle()
        previewBitmap = null
        super.onDestroy()
    }
}
