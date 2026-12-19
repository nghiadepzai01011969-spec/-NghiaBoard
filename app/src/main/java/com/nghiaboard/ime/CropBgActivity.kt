package com.nghiaboard.ime

import android.graphics.Bitmap
import android.os.Bundle
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

class CropBgActivity : AppCompatActivity() {

    private lateinit var cropView: KeyboardBgCropView
    private lateinit var seekZoom: SeekBar
    private lateinit var seekDim: SeekBar
    private lateinit var seekKeyAlpha: SeekBar
    private lateinit var tvZoomLabel: TextView
    private lateinit var tvDimLabel: TextView
    private lateinit var tvKeyAlphaLabel: TextView

    private var loadedBitmap: Bitmap? = null
    private var isUpdatingZoomSlider = false

    private val repickLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            if (BgImageHelper.importPickedImage(this, uri)) {
                loadRawIntoCropper()
            } else {
                Toast.makeText(this, "Không đọc được tấm ảnh này", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_crop_bg)

        cropView = findViewById(R.id.cropView)
        seekZoom = findViewById(R.id.seekZoom)
        seekDim = findViewById(R.id.seekDim)
        seekKeyAlpha = findViewById(R.id.seekKeyAlpha)
        tvZoomLabel = findViewById(R.id.tvZoomLabel)
        tvDimLabel = findViewById(R.id.tvDimLabel)
        tvKeyAlphaLabel = findViewById(R.id.tvKeyAlphaLabel)

        val btnCancel = findViewById<TextView>(R.id.btnCropCancel)
        val btnSave = findViewById<TextView>(R.id.btnCropSave)
        val btnReset = findViewById<TextView>(R.id.btnCropReset)
        val btnRepick = findViewById<TextView>(R.id.btnCropRepick)

        val initDim = Prefs.getBgDimPercent(this)
        val initKeyAlpha = Prefs.getBgKeyAlphaPercent(this)

        seekDim.progress = initDim
        seekKeyAlpha.progress = initKeyAlpha
        tvDimLabel.text = "Làm tối nền: $initDim%"
        tvKeyAlphaLabel.text = "Độ đậm phím: $initKeyAlpha%"
        cropView.setDimPercent(initDim)
        cropView.setKeyAlphaPercent(initKeyAlpha)

        cropView.onZoomChanged = { progress ->
            isUpdatingZoomSlider = true
            seekZoom.progress = progress
            val zoomPct = 100 + (progress * 3.5f).toInt()
            tvZoomLabel.text = "Phóng to: $zoomPct%"
            isUpdatingZoomSlider = false
        }

        seekZoom.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser && !isUpdatingZoomSlider) {
                    cropView.setZoomProgress(progress)
                    val zoomPct = 100 + (progress * 3.5f).toInt()
                    tvZoomLabel.text = "Phóng to: $zoomPct%"
                }
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        seekDim.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                tvDimLabel.text = "Làm tối nền: $progress%"
                cropView.setDimPercent(progress)
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        seekKeyAlpha.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                tvKeyAlphaLabel.text = "Độ đậm phím: $progress%"
                cropView.setKeyAlphaPercent(progress)
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        btnCancel.setOnClickListener { finish() }

        btnReset.setOnClickListener {
            cropView.resetTransform()
        }

        btnRepick.setOnClickListener {
            repickLauncher.launch("image/*")
        }

        btnSave.setOnClickListener {
            val cropped = cropView.renderCroppedBitmap(1080)
            if (cropped == null) {
                Toast.makeText(this, "Chưa có ảnh để lưu", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            try {
                BgImageHelper.saveBitmapJpeg(cropped, Prefs.getCroppedBgFile(this), 92)
                cropped.recycle()
                Prefs.setBgDimPercent(this, seekDim.progress)
                Prefs.setBgKeyAlphaPercent(this, seekKeyAlpha.progress)
                if (Prefs.getGlassBackdropStyle(this) != 0) {
                    Prefs.setGlassBackdropStyle(this, 0)
                }
                Prefs.setBgEnabled(this, true)
                Toast.makeText(this, "Đã lưu ảnh nền bàn phím!", Toast.LENGTH_SHORT).show()
                finish()
            } catch (_: Exception) {
                Toast.makeText(this, "Lỗi lưu ảnh nền", Toast.LENGTH_SHORT).show()
            }
        }

        loadRawIntoCropper()
    }

    private fun loadRawIntoCropper() {
        loadedBitmap?.recycle()
        loadedBitmap = BgImageHelper.loadBitmapSafe(Prefs.getRawBgFile(this), 2048)
        val bmp = loadedBitmap
        if (bmp == null) {
            Toast.makeText(this, "Không tìm thấy ảnh gốc", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        cropView.setImageBitmap(bmp)
    }

    override fun onDestroy() {
        loadedBitmap?.recycle()
        loadedBitmap = null
        super.onDestroy()
    }
}
