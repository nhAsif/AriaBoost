package com.ariaboost.app.component.system

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.ClipDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextView
import com.ariaboost.app.common.utils.DownloadUtils
import com.ariaboost.app.component.settings.AppSettings
import com.ariaboost.app.component.settings.OverlayHorizontalAlign
import com.ariaboost.app.component.settings.OverlayVerticalAlign
import kotlin.math.roundToInt

class OverlayProgressController(private val context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val windowManager: WindowManager? = appContext.getSystemService(WindowManager::class.java)

    private var rootView: FrameLayout? = null
    private var progressBar: ProgressBar? = null
    private var labelView: TextView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var isAttached: Boolean = false
    private var currentSettings: AppSettings = AppSettings()

    fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(appContext)

    fun update(
        tasks: List<NotificationTaskSummary>,
        totalSpeedBytesPerSec: Long,
        settings: AppSettings,
    ) {
        currentSettings = settings
        val active = tasks.filter { it.isActive || it.isCopying }
        if (!settings.overlayEnabled || !canDrawOverlays() || active.isEmpty()) {
            hide()
            return
        }

        val totalBytes = active.sumOf { it.totalBytes }
        val completedBytes = active.sumOf { it.completedBytes }
        val pct = if (totalBytes > 0L) ((completedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100) else 0
        val text = formatOverlayText(active, totalBytes, completedBytes, pct, totalSpeedBytesPerSec, settings)

        mainHandler.post {
            if (!isAttached) {
                attachView(settings)
            }
            applyStyling(settings)
            progressBar?.isIndeterminate = totalBytes <= 0L
            progressBar?.progress = pct
            labelView?.text = text
            updateLayoutParams(settings)
        }
    }

    fun showPreview(settings: AppSettings) {
        currentSettings = settings
        if (!canDrawOverlays()) return
        val sample = listOf(
            NotificationTaskSummary(
                id = "preview",
                fileName = "Sample.zip",
                totalBytes = 100L * 1024L * 1024L,
                completedBytes = 64L * 1024L * 1024L,
                isActive = true,
                isCopying = false,
                isQueued = false,
                isPaused = false,
            ),
        )
        val text = formatOverlayText(
            active = sample,
            totalBytes = sample.first().totalBytes,
            completedBytes = sample.first().completedBytes,
            pct = 64,
            totalSpeedBytesPerSec = 4L * 1024L * 1024L,
            settings = settings,
        )
        mainHandler.post {
            if (!isAttached) attachView(settings)
            applyStyling(settings)
            progressBar?.isIndeterminate = false
            progressBar?.progress = 64
            labelView?.text = text
            updateLayoutParams(settings)
        }
    }

    fun hide() {
        mainHandler.post {
            val view = rootView ?: return@post
            if (isAttached) {
                runCatching { windowManager?.removeViewImmediate(view) }
                isAttached = false
            }
            rootView = null
            progressBar = null
            labelView = null
            layoutParams = null
        }
    }

    private fun formatOverlayText(
        active: List<NotificationTaskSummary>,
        totalBytes: Long,
        completedBytes: Long,
        pct: Int,
        totalSpeedBytesPerSec: Long,
        settings: AppSettings,
    ): String {
        val fields = settings.overlayInfoFields()
        val parts = mutableListOf<String>()
        if ("FILE_NAME" in fields) {
            val name = if (settings.overlayCombineNotifications && active.size > 1) {
                "${active.size} files"
            } else {
                active.firstOrNull()?.fileName.orEmpty().take(18)
            }
            if (name.isNotBlank()) parts.add(name)
        }
        if ("PERCENT" in fields) {
            parts.add(if (totalBytes > 0L) "$pct%" else "--%")
        }
        if ("SPEED" in fields) {
            parts.add(DownloadUtils.formatSpeed(totalSpeedBytesPerSec, settings.speedUnitBitsPerSecond))
        }
        if ("ETA" in fields) {
            parts.add(DownloadUtils.formatEta((totalBytes - completedBytes).coerceAtLeast(0L), totalSpeedBytesPerSec))
        }
        if ("SIZE" in fields && totalBytes > 0L) {
            parts.add("${DownloadUtils.formatBytes(completedBytes)}/${DownloadUtils.formatBytes(totalBytes)}")
        }
        return parts.joinToString(" ").ifBlank { "$pct%" }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachView(settings: AppSettings) {
        val wm = windowManager ?: return
        val container = FrameLayout(appContext)
        val bar = ProgressBar(appContext, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
        }
        val text = TextView(appContext).apply {
            gravity = Gravity.CENTER
            maxLines = 1
            includeFontPadding = false
            setPadding(dpToPx(4), dpToPx(2), dpToPx(4), dpToPx(2))
        }
        container.addView(
            bar,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        container.addView(
            text,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )

        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        container.setOnTouchListener { _: View, event: MotionEvent ->
            if (!currentSettings.overlayDraggable) return@setOnTouchListener false
            val params = layoutParams ?: return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = startX + (event.rawX - touchX).roundToInt()
                    params.y = startY + (event.rawY - touchY).roundToInt()
                    runCatching { wm.updateViewLayout(container, params) }
                    true
                }
                else -> false
            }
        }

        val params = buildLayoutParams(settings)
        runCatching {
            wm.addView(container, params)
            rootView = container
            progressBar = bar
            labelView = text
            layoutParams = params
            isAttached = true
        }
    }

    private fun buildLayoutParams(settings: AppSettings): WindowManager.LayoutParams {
        val hGravity = when (settings.overlayHorizontalAlign) {
            OverlayHorizontalAlign.LEFT -> Gravity.START
            OverlayHorizontalAlign.CENTER -> Gravity.CENTER_HORIZONTAL
            OverlayHorizontalAlign.RIGHT -> Gravity.END
        }
        val vGravity = when (settings.overlayVerticalAlign) {
            OverlayVerticalAlign.TOP -> Gravity.TOP
            OverlayVerticalAlign.CENTER -> Gravity.CENTER_VERTICAL
            OverlayVerticalAlign.BOTTOM -> Gravity.BOTTOM
        }
        return WindowManager.LayoutParams(
            dpToPx(settings.overlayWidthDp),
            dpToPx(settings.overlayHeightDp),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = hGravity or vGravity
            x = settings.overlayHorizontalOffsetPx
            y = settings.overlayVerticalOffsetPx
        }
    }

    private fun updateLayoutParams(settings: AppSettings) {
        val view = rootView ?: return
        val wm = windowManager ?: return
        val params = layoutParams ?: return
        val hGravity = when (settings.overlayHorizontalAlign) {
            OverlayHorizontalAlign.LEFT -> Gravity.START
            OverlayHorizontalAlign.CENTER -> Gravity.CENTER_HORIZONTAL
            OverlayHorizontalAlign.RIGHT -> Gravity.END
        }
        val vGravity = when (settings.overlayVerticalAlign) {
            OverlayVerticalAlign.TOP -> Gravity.TOP
            OverlayVerticalAlign.CENTER -> Gravity.CENTER_VERTICAL
            OverlayVerticalAlign.BOTTOM -> Gravity.BOTTOM
        }
        params.width = dpToPx(settings.overlayWidthDp)
        params.height = dpToPx(settings.overlayHeightDp)
        params.gravity = hGravity or vGravity
        params.x = settings.overlayHorizontalOffsetPx
        params.y = settings.overlayVerticalOffsetPx
        runCatching { wm.updateViewLayout(view, params) }
    }

    private fun applyStyling(settings: AppSettings) {
        val textColor = parseColorSafe(settings.overlayTextColorHex, Color.WHITE)
        val bgColor = parseColorSafe(settings.overlayBackgroundColorHex, Color.parseColor("#CCF46C36"))
        val barColor = parseColorSafe(settings.overlayProgressBarColorHex, Color.parseColor("#CC8CA638"))

        rootView?.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpToPx(6).toFloat()
            setColor(bgColor)
        }
        val clip = ClipDrawable(ColorDrawable(barColor), Gravity.START, ClipDrawable.HORIZONTAL)
        val track = ColorDrawable(Color.TRANSPARENT)
        progressBar?.progressDrawable = LayerDrawable(arrayOf(track, clip)).apply {
            setId(0, android.R.id.background)
            setId(1, android.R.id.progress)
        }
        labelView?.setTextColor(textColor)
        labelView?.setTextSize(TypedValue.COMPLEX_UNIT_SP, settings.overlayTextSizeSp.toFloat())
    }

    private fun parseColorSafe(hex: String, fallback: Int): Int =
        runCatching { Color.parseColor(hex.trim()) }.getOrDefault(fallback)

    private fun dpToPx(dp: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            appContext.resources.displayMetrics,
        ).roundToInt()
}
