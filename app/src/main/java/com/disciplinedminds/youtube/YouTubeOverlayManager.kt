package com.disciplinedminds.youtube

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import com.disciplinedminds.R
import kotlinx.coroutines.*

/**
 * Manages overlay display for YouTube content warnings
 * Shows non-intrusive nudges for unproductive content
 */
class YouTubeOverlayManager(private val context: Context) {

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var dismissJob: Job? = null
    private val coroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /**
     * Shows a gentle nudge overlay for productive/unproductive content
     */
    fun showContentNudge(analysis: ProductivityAnalysis, videoTitle: String) {
        if (!canDrawOverlay()) {
            Log.w(TAG, "Cannot draw overlay - permission not granted")
            return
        }

        // Remove existing overlay if present
        removeOverlay()

        when (analysis.category) {
            ProductivityCategory.HIGHLY_DISTRACTING,
            ProductivityCategory.MILDLY_DISTRACTING -> {
                showWarningNudge(analysis, videoTitle)
            }
            ProductivityCategory.HIGHLY_PRODUCTIVE -> {
                showEncouragementNudge(analysis, videoTitle)
            }
            else -> {
                // Don't show anything for neutral/moderately productive
            }
        }
    }

    private fun showWarningNudge(analysis: ProductivityAnalysis, videoTitle: String) {
        try {
            if (windowManager == null) {
                windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            }

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                        WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            )

            params.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            params.y = 100 // Distance from top

            // Inflate the custom overlay layout (we'll create this)
            overlayView = LayoutInflater.from(context).inflate(
                R.layout.youtube_overlay_warning,
                null
            )

            // Customize the overlay based on analysis
            setupWarningView(overlayView!!, analysis, videoTitle)

            windowManager?.addView(overlayView, params)

            // Auto-dismiss after delay
            dismissJob = coroutineScope.launch {
                delay(8000) // Show for 8 seconds
                removeOverlay()
            }

        } catch (e: Exception) {
            Log.e(TAG, "Error showing warning nudge", e)
        }
    }

    private fun showEncouragementNudge(analysis: ProductivityAnalysis, videoTitle: String) {
        try {
            if (windowManager == null) {
                windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            }

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT
            )

            params.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            params.y = 100

            overlayView = LayoutInflater.from(context).inflate(
                R.layout.youtube_overlay_encouragement,
                null
            )

            setupEncouragementView(overlayView!!, analysis, videoTitle)

            windowManager?.addView(overlayView, params)

            // Auto-dismiss after shorter delay for positive messages
            dismissJob = coroutineScope.launch {
                delay(5000) // Show for 5 seconds
                removeOverlay()
            }

        } catch (e: Exception) {
            Log.e(TAG, "Error showing encouragement nudge", e)
        }
    }

    private fun setupWarningView(view: View, analysis: ProductivityAnalysis, videoTitle: String) {
        val titleText = view.findViewById<TextView>(R.id.tvTitle)
        val messageText = view.findViewById<TextView>(R.id.tvMessage)
        val scoreText = view.findViewById<TextView>(R.id.tvScore)
        val closeButton = view.findViewById<View>(R.id.btnClose)

        titleText?.text = "⚠️ Consider Your Goals"
        
        val message = when (analysis.category) {
            ProductivityCategory.HIGHLY_DISTRACTING -> 
                "This content might not help you reach your goals. Take a moment to reconsider."
            ProductivityCategory.MILDLY_DISTRACTING ->
                "This seems like a distraction. Is this the best use of your time right now?"
            else -> analysis.recommendation
        }
        
        messageText?.text = message
        scoreText?.text = "Productivity Score: ${analysis.score.toInt()}/100"

        closeButton?.setOnClickListener {
            removeOverlay()
        }
    }

    private fun setupEncouragementView(view: View, analysis: ProductivityAnalysis, videoTitle: String) {
        val titleText = view.findViewById<TextView>(R.id.tvTitle)
        val messageText = view.findViewById<TextView>(R.id.tvMessage)
        val closeButton = view.findViewById<View>(R.id.btnClose)

        titleText?.text = "🎯 Great Choice!"
        messageText?.text = "You're watching productive content. Keep up the good work!"

        closeButton?.setOnClickListener {
            removeOverlay()
        }
    }

    fun removeOverlay() {
        dismissJob?.cancel()
        overlayView?.let { view ->
            try {
                windowManager?.removeView(view)
            } catch (e: Exception) {
                Log.e(TAG, "Error removing overlay", e)
            }
        }
        overlayView = null
    }

    private fun canDrawOverlay(): Boolean = Settings.canDrawOverlays(context)

    fun cleanup() {
        removeOverlay()
        coroutineScope.cancel()
        windowManager = null
    }

    companion object {
        private const val TAG = "YouTubeOverlayManager"
    }
}
