package com.example.ytvietsub

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.roundToInt

/**
 * Cửa sổ phụ đề nổi (Floating Overlay) hiển thị trực tiếp trên YouTube.
 * Hỗ trợ kéo thả tự do lên/xuống vị trí mong muốn.
 */
class SubtitleOverlayManager(private val context: Context) {

    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var rootView: LinearLayout? = null
    private var subtitleView: TextView? = null
    private var statusBadge: TextView? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    @SuppressLint("ClickableViewAccessibility")
    fun show(cfg: SubtitleConfig) {
        if (rootView != null) {
            applyStyle(cfg)
            return
        }

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val padH = dp(16)
            val padV = dp(10)
            setPadding(padH, padV, padH, padV)
            background = makeBg(cfg.bgOpacity)
            elevation = dp(6).toFloat()
        }

        val badge = TextView(context).apply {
            text = "YT Việt Sub • kéo để di chuyển"
            setTextColor(Color.parseColor("#B3FFFFFF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(3))
        }

        val tv = TextView(context).apply {
            text = "Đang lắng nghe âm thanh YouTube…"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, cfg.fontSizeSp)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER
            maxLines = cfg.maxLines
            ellipsize = TextUtils.TruncateAt.START
            setShadowLayer(4f, 0f, 1.5f, Color.BLACK)
        }

        container.addView(badge)
        container.addView(tv)

        val maxW = (context.resources.displayMetrics.widthPixels * 0.92f).roundToInt()
        val lp = WindowManager.LayoutParams(
            maxW,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(90)
        }

        // Hỗ trợ kéo thả cửa sổ phụ đề trên màn hình
        var initX = 0
        var initY = 0
        var touchX = 0f
        var touchY = 0f
        container.setOnTouchListener { _: View, event: MotionEvent ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initX = lp.x
                    initY = lp.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    lp.x = initX + (event.rawX - touchX).roundToInt()
                    lp.y = initY - (event.rawY - touchY).roundToInt()
                    wm.updateViewLayout(container, lp)
                    true
                }
                else -> false
            }
        }

        wm.addView(container, lp)
        rootView = container
        subtitleView = tv
        statusBadge = badge
        layoutParams = lp
    }

    fun updateText(text: String, status: String? = null) {
        subtitleView?.post {
            subtitleView?.text = text
            if (status != null) {
                statusBadge?.text = status
            }
        }
    }

    fun applyStyle(cfg: SubtitleConfig) {
        rootView?.post {
            rootView?.background = makeBg(cfg.bgOpacity)
            subtitleView?.setTextSize(TypedValue.COMPLEX_UNIT_SP, cfg.fontSizeSp)
            subtitleView?.maxLines = cfg.maxLines
        }
    }

    fun hide() {
        rootView?.let {
            try {
                wm.removeView(it)
            } catch (_: IllegalArgumentException) {}
        }
        rootView = null
        subtitleView = null
        statusBadge = null
        layoutParams = null
    }

    private fun makeBg(opacity: Float): GradientDrawable {
        val alpha = (opacity.coerceIn(0.2f, 1.0f) * 255).roundToInt()
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(14).toFloat()
            setColor(Color.argb(alpha, 15, 23, 42))
            setStroke(dp(1), Color.argb(70, 255, 255, 255))
        }
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        ).roundToInt()
}
