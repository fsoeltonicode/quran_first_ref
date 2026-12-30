package com.quranfirst.app.platform.android.focus

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.quranfirst.app.application.focus.ManualOverlayTestOutcome

/**
 * Android-only owner for the explicitly requested manual overlay probe.
 * Its view lifetime is still bounded by the launcher Activity lifecycle.
 */
internal class ManualOverlayTestHost(context: Context) {
    private val appContext = context.applicationContext
    private val windowManager =
        appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var overlayView: View? = null

    fun show(onDismiss: () -> Unit): ManualOverlayTestOutcome {
        if (!Settings.canDrawOverlays(appContext)) {
            return ManualOverlayTestOutcome.PERMISSION_REQUIRED
        }
        if (overlayView != null) return ManualOverlayTestOutcome.ALREADY_SHOWN

        val density = appContext.resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()

        val panel = LinearLayout(appContext).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(12))
            background = GradientDrawable().apply {
                setColor(Color.rgb(27, 83, 65))
                cornerRadius = dp(18).toFloat()
            }
            elevation = dp(10).toFloat()
        }
        panel.addView(
            TextView(appContext).apply {
                text = "Quran First — Uji Overlay"
                setTextColor(Color.WHITE)
                textSize = 17f
                setTypeface(typeface, Typeface.BOLD)
            },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )
        panel.addView(
            TextView(appContext).apply {
                text = "Ini hanya pengujian tampilan sementara, bukan pemblokiran aplikasi."
                setTextColor(Color.WHITE)
                textSize = 14f
                setPadding(0, dp(6), 0, dp(8))
            },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )
        panel.addView(
            Button(appContext).apply {
                text = "Tutup overlay uji"
                setOnClickListener {
                    if (remove()) onDismiss()
                }
            },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP
            y = dp(48)
            title = "Quran First Manual Overlay Test"
        }

        return try {
            windowManager.addView(panel, params)
            overlayView = panel
            ManualOverlayTestOutcome.SHOWN
        } catch (_: Exception) {
            overlayView = null
            ManualOverlayTestOutcome.FAILED
        }
    }

    fun remove(): Boolean {
        val view = overlayView ?: return true
        return runCatching {
            windowManager.removeViewImmediate(view)
            overlayView = null
            true
        }.getOrDefault(false)
    }
}
