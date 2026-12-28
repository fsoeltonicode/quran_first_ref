package com.quranfirst.app.platform.android.focus

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

internal enum class OverlayOperationResult {
    ATTACHED,
    ALREADY_ATTACHED,
    REMOVED,
    ALREADY_REMOVED,
    PERMISSION_MISSING,
    FAILED,
}

/**
 * Owns only the Android WindowManager side effect. It does not decide whether
 * access should be granted, and it has no dismiss/skip action.
 */
internal class BlockingOverlayHost(context: Context) {
    private val appContext = context.applicationContext
    private val windowManager =
        appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var rootView: TouchConsumingFrameLayout? = null

    fun show(targetPackage: String): OverlayOperationResult {
        if (!Settings.canDrawOverlays(appContext)) {
            return OverlayOperationResult.PERMISSION_MISSING
        }

        val existing = rootView
        if (existing != null) {
            updateContent(existing, targetPackage)
            return OverlayOperationResult.ALREADY_ATTACHED
        }

        val view = TouchConsumingFrameLayout(appContext).apply {
            setBackgroundColor(Color.rgb(12, 39, 31))
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        }
        updateContent(view, targetPackage)

        val params = WindowManager.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.OPAQUE,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            title = "Quran First Focus Gate"
        }

        return try {
            windowManager.addView(view, params)
            rootView = view
            OverlayOperationResult.ATTACHED
        } catch (_: SecurityException) {
            OverlayOperationResult.PERMISSION_MISSING
        } catch (_: Exception) {
            OverlayOperationResult.FAILED
        }
    }

    fun hide(): OverlayOperationResult {
        val existing = rootView ?: return OverlayOperationResult.ALREADY_REMOVED
        return try {
            windowManager.removeViewImmediate(existing)
            rootView = null
            OverlayOperationResult.REMOVED
        } catch (_: Exception) {
            OverlayOperationResult.FAILED
        }
    }

    private fun updateContent(root: FrameLayout, targetPackage: String) {
        root.removeAllViews()
        val density = appContext.resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()
        val appName = TargetAppPresentation.displayName(targetPackage) ?: "Aplikasi target"

        val panel = LinearLayout(appContext).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(28), dp(28), dp(28), dp(28))
            background = GradientDrawable().apply {
                setColor(Color.rgb(27, 83, 65))
                cornerRadius = dp(24).toFloat()
            }
            elevation = dp(8).toFloat()
        }

        panel.addView(
            TextView(appContext).apply {
                text = "QURAN FIRST"
                setTextColor(Color.rgb(221, 190, 111))
                textSize = 14f
                letterSpacing = 0.12f
                gravity = Gravity.CENTER
                setTypeface(typeface, Typeface.BOLD)
            },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        panel.addView(
            TextView(appContext).apply {
                text = "Gerbang Fokus Otomatis"
                setTextColor(Color.WHITE)
                textSize = 24f
                gravity = Gravity.CENTER
                setTypeface(typeface, Typeface.BOLD)
                setPadding(0, dp(16), 0, dp(16))
            },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        panel.addView(
            TextView(appContext).apply {
                text = "$appName terdeteksi"
                setTextColor(Color.WHITE)
                textSize = 19f
                gravity = Gravity.CENTER
                setTypeface(typeface, Typeface.BOLD)
            },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        panel.addView(
            TextView(appContext).apply {
                text = "Ini adalah uji otomatis tampilan overlay dan penerimaan sentuhan. Konten tilawah, verifikasi bacaan, dan pembukaan akses belum tersedia pada prototipe ini. Gunakan navigasi Android untuk kembali ke Quran First; hentikan sesi melalui notifikasi."
                setTextColor(Color.rgb(235, 242, 238))
                textSize = 15f
                gravity = Gravity.CENTER
                setLineSpacing(dp(4).toFloat(), 1f)
                setPadding(0, dp(20), 0, 0)
            },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )

        val contentParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER,
        ).apply {
            leftMargin = dp(24)
            rightMargin = dp(24)
        }
        root.addView(panel, contentParams)
    }

    /**
     * The overlay receives touches inside its app-area window. It does not take
     * key focus, so Android system navigation remains under system control.
     */
    private class TouchConsumingFrameLayout(context: Context) : FrameLayout(context) {
        override fun dispatchTouchEvent(event: MotionEvent): Boolean = true
    }
}
