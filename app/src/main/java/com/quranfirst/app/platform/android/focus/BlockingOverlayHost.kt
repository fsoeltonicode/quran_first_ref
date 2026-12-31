package com.quranfirst.app.platform.android.focus

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.provider.Settings
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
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
    private var drawObserver: ViewTreeObserver.OnDrawListener? = null
    private val pendingDrawCallbacks = mutableListOf<() -> Unit>()
    private var drawConfirmedForCurrentView = false
    private var drawGeneration = 0L

    fun show(
        displayName: String,
        onDrawConfirmed: () -> Unit,
    ): OverlayOperationResult {
        if (!Settings.canDrawOverlays(appContext)) {
            return OverlayOperationResult.PERMISSION_MISSING
        }

        val existing = rootView
        if (existing != null) {
            // A new gate cycle or changed target requires a fresh draw pass;
            // an earlier frame must never be reused as visibility evidence.
            drawGeneration += 1L
            removeDrawObserver(existing)
            drawConfirmedForCurrentView = false
            pendingDrawCallbacks.clear()
            updateContent(existing, displayName)
            pendingDrawCallbacks += onDrawConfirmed
            installDrawObserver(existing, drawGeneration)
            return OverlayOperationResult.ALREADY_ATTACHED
        }

        val view = TouchConsumingFrameLayout(appContext).apply {
            setBackgroundColor(Color.rgb(12, 39, 31))
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        }
        updateContent(view, displayName)
        drawGeneration += 1L
        drawConfirmedForCurrentView = false
        pendingDrawCallbacks.clear()
        pendingDrawCallbacks += onDrawConfirmed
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
            installDrawObserver(view, drawGeneration)
            OverlayOperationResult.ATTACHED
        } catch (_: SecurityException) {
            removeDrawObserver(view)
            pendingDrawCallbacks.clear()
            OverlayOperationResult.PERMISSION_MISSING
        } catch (_: Exception) {
            removeDrawObserver(view)
            pendingDrawCallbacks.clear()
            OverlayOperationResult.FAILED
        }
    }

    fun hide(): OverlayOperationResult {
        val existing = rootView ?: return OverlayOperationResult.ALREADY_REMOVED
        return try {
            windowManager.removeViewImmediate(existing)
            drawGeneration += 1L
            rootView = null
            removeDrawObserver(existing)
            pendingDrawCallbacks.clear()
            drawConfirmedForCurrentView = false
            OverlayOperationResult.REMOVED
        } catch (_: Exception) {
            OverlayOperationResult.FAILED
        }
    }

    private fun installDrawObserver(
        view: TouchConsumingFrameLayout,
        generation: Long,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && view.isHardwareAccelerated) {
            // API 29+ can confirm that a rendered frame was committed to the
            // surface, which is stronger than addView or an OnDraw callback.
            view.viewTreeObserver.registerFrameCommitCallback {
                // Serialize view and host state checks on the UI thread.
                view.post { confirmDrawTraversal(view, generation) }
            }
        } else {
            // Older Android or software-rendered views expose only a pre-draw signal.
            // Posting back to the UI queue ensures the current traversal returns
            // before we publish this best-available app-level evidence.
            val listener = object : ViewTreeObserver.OnDrawListener {
                private var callbackPosted = false

                override fun onDraw() {
                    if (callbackPosted ||
                        !view.isAttachedToWindow ||
                        !view.isShown ||
                        view.width <= 0 ||
                        view.height <= 0
                    ) return

                    callbackPosted = true
                    view.post { confirmDrawTraversal(view, generation) }
                }
            }
            drawObserver = listener
            view.viewTreeObserver.addOnDrawListener(listener)
        }
        view.invalidate()
    }

    private fun confirmDrawTraversal(
        view: TouchConsumingFrameLayout,
        generation: Long,
    ) {
        // Frame-commit callbacks cannot be unregistered; stale callbacks from
        // an earlier target must never confirm a later gate cycle.
        if (generation != drawGeneration) return
        if (rootView !== view ||
            !view.isAttachedToWindow ||
            !view.isShown ||
            view.width <= 0 ||
            view.height <= 0
        ) {
            removeDrawObserver(view)
            pendingDrawCallbacks.clear()
            return
        }

        drawConfirmedForCurrentView = true
        removeDrawObserver(view)
        val callbacks = pendingDrawCallbacks.toList()
        pendingDrawCallbacks.clear()
        callbacks.forEach { callback -> runCatching { callback() } }
    }

    private fun removeDrawObserver(view: View) {
        val listener = drawObserver ?: return
        val observer = view.viewTreeObserver
        if (observer.isAlive) observer.removeOnDrawListener(listener)
        drawObserver = null
    }

    private fun updateContent(root: FrameLayout, displayName: String) {
        root.removeAllViews()
        val density = appContext.resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()
        val appName = displayName.ifBlank { "Aplikasi pilihan" }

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
