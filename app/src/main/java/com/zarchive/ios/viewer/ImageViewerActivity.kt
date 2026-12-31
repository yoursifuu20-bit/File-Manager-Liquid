package com.zarchive.ios.viewer

import android.annotation.SuppressLint
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.os.Bundle
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.widget.PopupMenu
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.zarchive.ios.R
import com.zarchive.ios.databinding.ActivityImageViewerBinding
import com.zarchive.ios.glass.LiquidGlassConfig
import com.zarchive.ios.glass.LiquidGlassHelper
import com.zarchive.ios.util.FormatUtils
import java.io.File

class ImageViewerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityImageViewerBinding
    private val matrix = Matrix()
    private var scaleFactor = 1f
    private var lastX = 0f
    private var lastY = 0f

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityImageViewerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val cfg = LiquidGlassConfig.load(this)
        LiquidGlassHelper.applyLiquidBar(binding.viewerToolbar, cfg)
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val top = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars()).top
            (binding.viewerToolbar.layoutParams as? android.view.ViewGroup.MarginLayoutParams)?.let {
                it.topMargin = top
                binding.viewerToolbar.layoutParams = it
            }
            insets
        }
        androidx.core.view.WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = false

        val path = intent.getStringExtra("path") ?: intent.data?.path
        val file = path?.let { File(it) }
        binding.tvImageTitle.text = file?.name ?: getString(R.string.app_image_viewer_name)

        if (file != null && file.exists()) {
            val bmp = BitmapFactory.decodeFile(file.absolutePath)
            binding.ivZoomImage.setImageBitmap(bmp)
        } else {
            Toast.makeText(this, "Image not found", Toast.LENGTH_SHORT).show()
        }

        val scaleDetector = ScaleGestureDetector(this, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                scaleFactor = (scaleFactor * detector.scaleFactor).coerceIn(0.5f, 6f)
                matrix.postScale(detector.scaleFactor, detector.scaleFactor, detector.focusX, detector.focusY)
                binding.ivZoomImage.imageMatrix = matrix
                return true
            }
        })

        binding.ivZoomImage.setOnTouchListener { _, event ->
            scaleDetector.onTouchEvent(event)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> { lastX = event.x; lastY = event.y }
                MotionEvent.ACTION_MOVE -> if (!scaleDetector.isInProgress) {
                    matrix.postTranslate(event.x - lastX, event.y - lastY)
                    binding.ivZoomImage.imageMatrix = matrix
                    lastX = event.x; lastY = event.y
                }
            }
            true
        }

        binding.btnBack.setOnClickListener { finish() }
        binding.btnMore.setOnClickListener { anchor ->
            val pm = PopupMenu(this, anchor)
            pm.menuInflater.inflate(R.menu.menu_image_viewer, pm.menu)
            pm.setOnMenuItemClickListener { item ->
                if (file != null) when (item.itemId) {
                    R.id.img_info -> AlertDialog.Builder(this)
                        .setTitle(file.name)
                        .setMessage("Path: ${file.absolutePath}\nSize: ${FormatUtils.formatSize(file.length())}")
                        .setPositiveButton("OK", null).show()
                    R.id.img_delete -> { file.delete(); finish() }
                }
                true
            }
            pm.show()
        }
    }
}
