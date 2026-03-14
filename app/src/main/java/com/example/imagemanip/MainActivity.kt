package com.example.imagemanip

import android.app.Dialog
import android.content.ContentValues
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.AppCompatImageView
import androidx.core.view.setPadding
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.color.DynamicColors
import com.google.android.material.color.MaterialColors
import com.google.android.material.slider.Slider
import com.google.android.material.textview.MaterialTextView
import kotlin.math.atan2

class MainActivity : AppCompatActivity() {

    private data class ImagePaneViews(
        val title: MaterialTextView,
        val image: ImageView,
        val container: LinearLayout,
        val downloadButton: MaterialButton?
    )

    companion object {
        private const val REQUEST_PICK_IMAGE = 1001
    }

    private var originalPixels: IntArray? = null
    private var originalWidth: Int = 0
    private var originalHeight: Int = 0

    private lateinit var bitLabel: MaterialTextView
    private lateinit var bitSlider: Slider
    private lateinit var processedTitle: MaterialTextView
    private lateinit var originalImageView: ImageView
    private lateinit var processedImageView: ImageView
    private var processedDownloadButton: MaterialButton? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        DynamicColors.applyToActivityIfAvailable(this)
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        setContentView(buildContentView())
    }

    @Deprecated("Uses legacy API for broader OEM compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode != REQUEST_PICK_IMAGE || resultCode != RESULT_OK) return

        val uri = data?.data
        if (uri == null) {
            Toast.makeText(this, "No image selected.", Toast.LENGTH_SHORT).show()
            return
        }

        loadImage(uri)
    }

    private fun buildContentView(): View {
        val dp8 = dp(8)
        val dp12 = dp(12)
        val dp16 = dp(16)
        val dp20 = dp(20)

        val surfaceColor = materialColor(com.google.android.material.R.attr.colorSurface)
        val surfaceVariantColor = materialColor(com.google.android.material.R.attr.colorSurfaceVariant)
        val onSurfaceColor = materialColor(com.google.android.material.R.attr.colorOnSurface)
        val primaryContainer = materialColor(com.google.android.material.R.attr.colorPrimaryContainer)
        val onPrimaryContainer = materialColor(com.google.android.material.R.attr.colorOnPrimaryContainer)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(surfaceColor)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            )
        }

        val toolbar = MaterialToolbar(this).apply {
            title = "Gray-Level & IGS Quantization"
            setBackgroundColor(primaryContainer)
            setTitleTextColor(onPrimaryContainer)
            elevation = dp(2).toFloat()
        }
        root.addView(toolbar)

        val controlsCard = MaterialCardView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = dp16
                marginEnd = dp16
                topMargin = dp16
            }
            radius = dp(14).toFloat()
            setCardBackgroundColor(surfaceVariantColor)
            cardElevation = dp(1).toFloat()
        }

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp16)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val controlsTitle = MaterialTextView(this).apply {
            text = "Controls"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setTextColor(onSurfaceColor)
        }
        controls.addView(controlsTitle)

        val loadButton = MaterialButton(this).apply {
            text = "Load Image"
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp12
            }
            setOnClickListener { launchImagePicker() }
        }
        controls.addView(loadButton)

        bitLabel = MaterialTextView(this).apply {
            text = "Target Bit Level: 4"
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp16
            }
            setTextColor(onSurfaceColor)
        }
        controls.addView(bitLabel)

        bitSlider = Slider(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp8
            }
            valueFrom = 1f
            valueTo = 7f
            stepSize = 1f
            value = 4f
            addOnChangeListener { _, value, _ ->
                bitLabel.text = "Target Bit Level: ${value.toInt()}"
            }
        }
        controls.addView(bitSlider)

        val actionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp12
            }
        }

        val uniformButton = MaterialButton(this).apply {
            text = "Apply Uniform"
            layoutParams = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            ).apply {
                marginEnd = dp8
            }
            setOnClickListener { applyUniformQuantization() }
        }

        val igsButton = MaterialButton(this).apply {
            text = "Apply IGS"
            layoutParams = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            )
            setOnClickListener { applyIgsQuantization() }
        }

        actionRow.addView(uniformButton)
        actionRow.addView(igsButton)
        controls.addView(actionRow)

        controlsCard.addView(controls)
        root.addView(controlsCard)

        val imagesRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp12, dp16, dp12, dp12)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        val originalPane = createImagePane("Original Image (8-bit)")
        val processedPane = createImagePane("Processed Image", withDownload = true)

        originalImageView = originalPane.image
        processedImageView = processedPane.image
        processedTitle = processedPane.title
        processedDownloadButton = processedPane.downloadButton
        processedDownloadButton?.isEnabled = false

        processedDownloadButton?.setOnClickListener {
            saveProcessedImageToGallery()
        }

        originalImageView.setOnClickListener {
            showFullScreenPreview(originalImageView)
        }
        processedImageView.setOnClickListener {
            showFullScreenPreview(processedImageView)
        }

        imagesRow.addView(originalPane.container)
        imagesRow.addView(processedPane.container)

        root.addView(imagesRow)
        root.setPadding(0, 0, 0, dp20)
        return root
    }

    private fun createImagePane(title: String, withDownload: Boolean = false): ImagePaneViews {
        val dp8 = dp(8)
        val dp12 = dp(12)
        val dp14 = dp(14)

        val surfaceColor = materialColor(com.google.android.material.R.attr.colorSurface)
        val onSurfaceColor = materialColor(com.google.android.material.R.attr.colorOnSurface)
        val outlineColor = materialColor(com.google.android.material.R.attr.colorOutline)

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                marginStart = dp8
                marginEnd = dp8
            }
        }

        val titleView = MaterialTextView(this).apply {
            text = title
            gravity = Gravity.CENTER
            setTextColor(onSurfaceColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        }

        val card = MaterialCardView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply {
                topMargin = dp12
            }
            radius = dp14.toFloat()
            strokeWidth = dp(1)
            strokeColor = outlineColor
            setCardBackgroundColor(surfaceColor)
            cardElevation = dp(1).toFloat()
        }

        val imageView = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            )
            setPadding(dp8)
            scaleType = ImageView.ScaleType.FIT_CENTER
            adjustViewBounds = true
            contentDescription = title
            isClickable = true
            isFocusable = true
        }

        val frame = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        frame.addView(imageView)

        var downloadButton: MaterialButton? = null
        if (withDownload) {
            downloadButton = MaterialButton(this).apply {
                text = "↓"
                insetTop = 0
                insetBottom = 0
                minWidth = dp(36)
                minimumWidth = dp(36)
                minHeight = dp(36)
                minimumHeight = dp(36)
                setPadding(dp8, 0, dp8, 0)
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP or Gravity.END
                ).apply {
                    topMargin = dp8
                    marginEnd = dp8
                }
            }
            frame.addView(downloadButton)
        }

        card.addView(frame)
        container.addView(titleView)
        container.addView(card)

        return ImagePaneViews(titleView, imageView, container, downloadButton)
    }

    @Suppress("DEPRECATION")
    private fun launchImagePicker() {
        val pickIntent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI).apply {
            type = "image/*"
        }

        val getContentIntent = Intent(Intent.ACTION_GET_CONTENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
        }

        val chooser = Intent.createChooser(pickIntent, "Select Image").apply {
            putExtra(Intent.EXTRA_INITIAL_INTENTS, arrayOf(getContentIntent))
        }

        try {
            startActivityForResult(chooser, REQUEST_PICK_IMAGE)
        } catch (_: Exception) {
            Toast.makeText(this, "No compatible image picker found.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun loadImage(uri: Uri) {
        try {
            val decoded = decodeBitmapSafely(uri)
            if (decoded == null) {
                Toast.makeText(this, "Failed to decode image.", Toast.LENGTH_SHORT).show()
                return
            }

            originalWidth = decoded.width
            originalHeight = decoded.height
            originalPixels = toGrayscalePixels(decoded)

            val originalBitmap = createGrayBitmap(
                originalPixels ?: return,
                originalWidth,
                originalHeight
            )

            originalImageView.setImageBitmap(originalBitmap)
            processedImageView.setImageDrawable(null)
            processedTitle.text = "Processed Image"
            processedDownloadButton?.isEnabled = false
        } catch (_: Exception) {
            Toast.makeText(this, "Failed to load image.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun saveProcessedImageToGallery() {
        val bitmap = (processedImageView.drawable as? BitmapDrawable)?.bitmap
        if (bitmap == null) {
            Toast.makeText(this, "No processed image to download.", Toast.LENGTH_SHORT).show()
            return
        }

        val fileName = "quantized_${System.currentTimeMillis()}.png"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/ImageManip")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }

        val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        if (uri == null) {
            Toast.makeText(this, "Failed to save image.", Toast.LENGTH_SHORT).show()
            return
        }

        try {
            contentResolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            contentResolver.update(uri, values, null, null)
            Toast.makeText(this, "Saved to Gallery.", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            contentResolver.delete(uri, null, null)
            Toast.makeText(this, "Failed to save image.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun decodeBitmapSafely(uri: Uri): Bitmap? {
        return contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        }
    }

    private fun showFullScreenPreview(source: ImageView) {
        val bitmap = (source.drawable as? BitmapDrawable)?.bitmap
        if (bitmap == null) {
            Toast.makeText(this, "No image to preview.", Toast.LENGTH_SHORT).show()
            return
        }

        val dialog = Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        val previewImage = ZoomableImageView(this).apply {
            setImageBitmap(bitmap)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.BLACK)
        }

        dialog.setContentView(previewImage)
        dialog.show()
    }

    private fun applyUniformQuantization() {
        val src = originalPixels
        if (src == null) {
            Toast.makeText(this, "Please load an image first.", Toast.LENGTH_SHORT).show()
            return
        }

        val bits = bitSlider.value.toInt()
        val shift = 8 - bits
        val mask = (0xFF shl shift) and 0xFF

        val out = IntArray(src.size)
        for (i in src.indices) {
            out[i] = src[i] and mask
        }

        processedImageView.setImageBitmap(createGrayBitmap(out, originalWidth, originalHeight))
        processedTitle.text = "Uniform Quantization (${bits}-bit)"
        processedDownloadButton?.isEnabled = true
    }

    private fun applyIgsQuantization() {
        val src = originalPixels
        if (src == null) {
            Toast.makeText(this, "Please load an image first.", Toast.LENGTH_SHORT).show()
            return
        }

        val bits = bitSlider.value.toInt()
        val shift = 8 - bits
        val maskHigh = (0xFF shl shift) and 0xFF
        val maskLow = maskHigh.inv() and 0xFF

        val out = IntArray(src.size)
        var error = 0

        for (i in src.indices) {
            val pixel = src[i]
            val sumVal = if ((pixel and maskHigh) == maskHigh) pixel else pixel + error
            out[i] = sumVal and maskHigh
            error = sumVal and maskLow
        }

        processedImageView.setImageBitmap(createGrayBitmap(out, originalWidth, originalHeight))
        processedTitle.text = "IGS Quantization (${bits}-bit)"
        processedDownloadButton?.isEnabled = true
    }

    private fun toGrayscalePixels(bitmap: Bitmap): IntArray {
        val width = bitmap.width
        val height = bitmap.height
        val argb = IntArray(width * height)
        bitmap.getPixels(argb, 0, width, 0, 0, width, height)

        val gray = IntArray(argb.size)
        for (i in argb.indices) {
            val px = argb[i]
            val r = (px shr 16) and 0xFF
            val g = (px shr 8) and 0xFF
            val b = px and 0xFF
            gray[i] = (0.299f * r + 0.587f * g + 0.114f * b).toInt().coerceIn(0, 255)
        }
        return gray
    }

    private fun createGrayBitmap(grayPixels: IntArray, width: Int, height: Int): Bitmap {
        val argb = IntArray(grayPixels.size)
        for (i in grayPixels.indices) {
            val v = grayPixels[i].coerceIn(0, 255)
            argb[i] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        }
        return Bitmap.createBitmap(argb, width, height, Bitmap.Config.ARGB_8888)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun materialColor(attr: Int): Int = MaterialColors.getColor(this, attr, 0)

    private class ZoomableImageView(context: android.content.Context) : AppCompatImageView(context) {
        private val matrixValues = FloatArray(9)
        private val matrixInternal = Matrix()
        private val last = PointF()

        private var saveScale = 1f
        private var lastAngle = 0f

        private val minScale = 1f
        private val maxScale = 6f

        private var viewWidth = 0
        private var viewHeight = 0
        private var origWidth = 0f
        private var origHeight = 0f
        private var mode = NONE

        private val scaleDetector = ScaleGestureDetector(context, ScaleListener())

        init {
            scaleType = ScaleType.MATRIX
            imageMatrix = matrixInternal

            setOnTouchListener { _, event ->
                scaleDetector.onTouchEvent(event)

                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        last.set(event.x, event.y)
                        mode = DRAG
                    }

                    MotionEvent.ACTION_POINTER_DOWN -> {
                        if (event.pointerCount >= 2) {
                            lastAngle = calculateAngle(event)
                            mode = ROTATE
                        }
                    }

                    MotionEvent.ACTION_MOVE -> {
                        if (event.pointerCount >= 2 && mode == ROTATE) {
                            val newAngle = calculateAngle(event)
                            val delta = newAngle - lastAngle
                            matrixInternal.postRotate(delta, viewWidth / 2f, viewHeight / 2f)
                            fixTranslation()
                            imageMatrix = matrixInternal
                            lastAngle = newAngle
                        } else if (mode == DRAG && !scaleDetector.isInProgress && saveScale > minScale) {
                            val dx = event.x - last.x
                            val dy = event.y - last.y
                            matrixInternal.postTranslate(dx, dy)
                            fixTranslation()
                            imageMatrix = matrixInternal
                            last.set(event.x, event.y)
                        }
                    }

                    MotionEvent.ACTION_UP,
                    MotionEvent.ACTION_CANCEL,
                    MotionEvent.ACTION_POINTER_UP -> {
                        mode = NONE
                    }
                }
                true
            }
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            viewWidth = w
            viewHeight = h
            fitToCenter()
        }

        private fun fitToCenter() {
            val d = drawable ?: return
            if (viewWidth == 0 || viewHeight == 0) return

            val bmWidth = d.intrinsicWidth.toFloat()
            val bmHeight = d.intrinsicHeight.toFloat()
            if (bmWidth <= 0f || bmHeight <= 0f) return

            matrixInternal.reset()
            saveScale = 1f

            val scale = minOf(viewWidth / bmWidth, viewHeight / bmHeight)
            matrixInternal.setScale(scale, scale)

            val redundantYSpace = viewHeight - scale * bmHeight
            val redundantXSpace = viewWidth - scale * bmWidth
            matrixInternal.postTranslate(redundantXSpace / 2f, redundantYSpace / 2f)

            origWidth = viewWidth - redundantXSpace
            origHeight = viewHeight - redundantYSpace
            imageMatrix = matrixInternal
        }

        private fun fixTranslation() {
            matrixInternal.getValues(matrixValues)
            val transX = matrixValues[Matrix.MTRANS_X]
            val transY = matrixValues[Matrix.MTRANS_Y]

            val fixX = getFixTranslation(transX, viewWidth.toFloat(), origWidth * saveScale)
            val fixY = getFixTranslation(transY, viewHeight.toFloat(), origHeight * saveScale)

            if (fixX != 0f || fixY != 0f) {
                matrixInternal.postTranslate(fixX, fixY)
            }
        }

        private fun getFixTranslation(trans: Float, viewSize: Float, contentSize: Float): Float {
            val minTrans: Float
            val maxTrans: Float

            if (contentSize <= viewSize) {
                minTrans = 0f
                maxTrans = viewSize - contentSize
            } else {
                minTrans = viewSize - contentSize
                maxTrans = 0f
            }

            return when {
                trans < minTrans -> -trans + minTrans
                trans > maxTrans -> -trans + maxTrans
                else -> 0f
            }
        }

        private fun getMatrixRectF(): RectF {
            val rect = RectF()
            val d = drawable ?: return rect
            rect.set(0f, 0f, d.intrinsicWidth.toFloat(), d.intrinsicHeight.toFloat())
            matrixInternal.mapRect(rect)
            return rect
        }

        private fun calculateAngle(event: MotionEvent): Float {
            if (event.pointerCount < 2) return 0f
            val dx = event.getX(1) - event.getX(0)
            val dy = event.getY(1) - event.getY(0)
            return Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
        }

        private inner class ScaleListener : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                mode = ZOOM
                return true
            }

            override fun onScale(detector: ScaleGestureDetector): Boolean {
                var scaleFactor = detector.scaleFactor
                val originalScale = saveScale
                saveScale *= scaleFactor

                if (saveScale > maxScale) {
                    saveScale = maxScale
                    scaleFactor = maxScale / originalScale
                } else if (saveScale < minScale) {
                    saveScale = minScale
                    scaleFactor = minScale / originalScale
                }

                val rect = getMatrixRectF()
                val focusX = detector.focusX
                val focusY = detector.focusY

                if (rect.width() <= viewWidth || rect.height() <= viewHeight) {
                    matrixInternal.postScale(
                        scaleFactor,
                        scaleFactor,
                        viewWidth / 2f,
                        viewHeight / 2f
                    )
                } else {
                    matrixInternal.postScale(scaleFactor, scaleFactor, focusX, focusY)
                }

                fixTranslation()
                imageMatrix = matrixInternal
                return true
            }
        }

        companion object {
            private const val NONE = 0
            private const val DRAG = 1
            private const val ZOOM = 2
            private const val ROTATE = 3
        }
    }
}
