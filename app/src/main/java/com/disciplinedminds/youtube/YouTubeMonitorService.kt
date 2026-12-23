package com.disciplinedminds.youtube

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.disciplinedminds.pref.PreferenceDataHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Accessibility Service to monitor YouTube content
 * Tracks video titles, channel names, and viewing duration
 */
class YouTubeMonitorService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var contentAnalyzer: YouTubeContentAnalyzer
    private lateinit var gamificationManager: YouTubeGamificationManager
    private lateinit var preferenceHelper: PreferenceDataHelper
    
    private var currentVideoTitle: String = ""
    private var currentChannelName: String = ""
    private var videoStartTime: Long = 0L
    private var lastAnalysis: ProductivityAnalysis? = null
    private var analysisJob: Job? = null
    
    // Debouncing
    private var lastEventTime: Long = 0L
    private val eventDebounceMs = 1000L // Analyze at most once per second
    
    override fun onCreate() {
        super.onCreate()
        contentAnalyzer = YouTubeContentAnalyzer(this)
        gamificationManager = YouTubeGamificationManager(this)
        preferenceHelper = PreferenceDataHelper.getInstance(this)
        Log.d(TAG, "YouTubeMonitorService created")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        
        // Only process if YouTube monitoring is enabled
        if (!preferenceHelper.isYouTubeMonitoringEnabled()) return
        
        // Check if this is YouTube app
        val packageName = event.packageName?.toString() ?: return
        if (packageName != YOUTUBE_PACKAGE && packageName != YOUTUBE_MUSIC_PACKAGE) return
        
        // Process based on event type
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                // Debounce events
                val currentTime = System.currentTimeMillis()
                if (currentTime - lastEventTime < eventDebounceMs) return
                lastEventTime = currentTime
                
                extractYouTubeContent(event)
            }
        }
    }

    private fun extractYouTubeContent(event: AccessibilityEvent) {
        try {
            val rootNode = rootInActiveWindow ?: return
            
            // Extract video title and channel name
            val videoInfo = findVideoInfo(rootNode)
            
            if (videoInfo.title.isNotEmpty() && videoInfo.title != currentVideoTitle) {
                // New video detected
                onVideoChanged(videoInfo.title, videoInfo.channelName)
            }
            
            rootNode.recycle()
        } catch (e: Exception) {
            Log.e(TAG, "Error extracting YouTube content", e)
        }
    }
    
    private fun findVideoInfo(node: AccessibilityNodeInfo): VideoInfo {
        var title = ""
        var channelName = ""
        
        try {
            // Strategy 1: Find by resource IDs (most reliable)
            val titleNodes = node.findAccessibilityNodeInfosByViewId("com.google.android.youtube:id/title")
            if (titleNodes.isNotEmpty()) {
                title = titleNodes[0].text?.toString() ?: ""
                titleNodes.forEach { it.recycle() }
            }
            
            val channelNodes = node.findAccessibilityNodeInfosByViewId("com.google.android.youtube:id/channel_name")
            if (channelNodes.isEmpty()) {
                // Alternative ID for channel name
                val altChannelNodes = node.findAccessibilityNodeInfosByViewId("com.google.android.youtube:id/text")
                if (altChannelNodes.isNotEmpty()) {
                    channelName = altChannelNodes[0].text?.toString() ?: ""
                    altChannelNodes.forEach { it.recycle() }
                }
            } else {
                channelName = channelNodes[0].text?.toString() ?: ""
                channelNodes.forEach { it.recycle() }
            }
            
            // Strategy 2: Traverse the node tree if IDs didn't work
            if (title.isEmpty()) {
                title = traverseForTitle(node)
            }
            if (channelName.isEmpty()) {
                channelName = traverseForChannel(node)
            }
            
        } catch (e: Exception) {
            Log.e(TAG, "Error finding video info", e)
        }
        
        return VideoInfo(title, channelName)
    }
    
    private fun traverseForTitle(node: AccessibilityNodeInfo): String {
        // Look for text nodes that could be titles (usually longer text)
        val queue = mutableListOf(node)
        val visited = mutableSetOf<AccessibilityNodeInfo>()
        
        while (queue.isNotEmpty()) {
            val current = queue.removeAt(0)
            if (visited.contains(current)) continue
            visited.add(current)
            
            val text = current.text?.toString()
            if (!text.isNullOrEmpty() && text.length > 10 && text.length < 200) {
                // Likely a video title
                if (!text.contains("Subscribe") && !text.contains("Like") && !text.contains("Share")) {
                    return text
                }
            }
            
            for (i in 0 until current.childCount) {
                current.getChild(i)?.let { queue.add(it) }
            }
        }
        
        return ""
    }
    
    private fun traverseForChannel(node: AccessibilityNodeInfo): String {
        // Look for smaller text that could be channel names
        val queue = mutableListOf(node)
        val visited = mutableSetOf<AccessibilityNodeInfo>()
        
        while (queue.isNotEmpty()) {
            val current = queue.removeAt(0)
            if (visited.contains(current)) continue
            visited.add(current)
            
            val text = current.text?.toString()
            if (!text.isNullOrEmpty() && text.length > 3 && text.length < 50) {
                // Likely a channel name (shorter than title)
                if (!text.contains("Subscribe") && !text.contains("views") && !text.contains("ago")) {
                    return text
                }
            }
            
            for (i in 0 until current.childCount) {
                current.getChild(i)?.let { queue.add(it) }
            }
        }
        
        return ""
    }
    
    private fun onVideoChanged(title: String, channelName: String) {
        // Save previous video watch time
        if (currentVideoTitle.isNotEmpty() && videoStartTime > 0) {
            val watchDuration = System.currentTimeMillis() - videoStartTime
            val durationMinutes = (watchDuration / 60000.0)
            
            // Record the watch session
            lastAnalysis?.let { analysis ->
                gamificationManager.recordWatchSession(
                    videoTitle = currentVideoTitle,
                    channelName = currentChannelName,
                    durationMinutes = durationMinutes,
                    productivityScore = analysis.score,
                    category = analysis.category
                )
            }
        }
        
        // Update to new video
        currentVideoTitle = title
        currentChannelName = channelName
        videoStartTime = System.currentTimeMillis()
        
        Log.d(TAG, "Video changed: $title by $channelName")
        
        // Analyze content asynchronously
        analysisJob?.cancel()
        analysisJob = serviceScope.launch {
            try {
                val analysis = contentAnalyzer.analyzeContent(title, channelName)
                lastAnalysis = analysis
                
                // Broadcast the analysis result
                broadcastContentAnalysis(title, channelName, analysis)
                
                // Update gamification
                gamificationManager.onVideoStarted(analysis)
                
            } catch (e: Exception) {
                Log.e(TAG, "Error analyzing content", e)
            }
        }
    }
    
    private fun broadcastContentAnalysis(
        title: String,
        channelName: String,
        analysis: ProductivityAnalysis
    ) {
        val intent = Intent(ACTION_YOUTUBE_CONTENT_DETECTED).apply {
            putExtra(EXTRA_VIDEO_TITLE, title)
            putExtra(EXTRA_CHANNEL_NAME, channelName)
            putExtra(EXTRA_PRODUCTIVITY_SCORE, analysis.score)
            putExtra(EXTRA_PRODUCTIVITY_CATEGORY, analysis.category.name)
            putExtra(EXTRA_CONFIDENCE, analysis.confidence)
            putExtra(EXTRA_RECOMMENDATION, analysis.recommendation)
        }
        LocalBroadcastManager.getInstance(this).sendBroadcast(intent)
    }

    override fun onInterrupt() {
        Log.d(TAG, "YouTubeMonitorService interrupted")
    }
    
    override fun onDestroy() {
        serviceScope.cancel()
        analysisJob?.cancel()
        super.onDestroy()
        Log.d(TAG, "YouTubeMonitorService destroyed")
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.d(TAG, "YouTubeMonitorService connected")
    }

    private data class VideoInfo(
        val title: String,
        val channelName: String
    )
    
    companion object {
        private const val TAG = "YouTubeMonitorService"
        private const val YOUTUBE_PACKAGE = "com.google.android.youtube"
        private const val YOUTUBE_MUSIC_PACKAGE = "com.google.android.apps.youtube.music"
        
        // Broadcast actions
        const val ACTION_YOUTUBE_CONTENT_DETECTED = "com.disciplinedminds.YOUTUBE_CONTENT_DETECTED"
        const val EXTRA_VIDEO_TITLE = "video_title"
        const val EXTRA_CHANNEL_NAME = "channel_name"
        const val EXTRA_PRODUCTIVITY_SCORE = "productivity_score"
        const val EXTRA_PRODUCTIVITY_CATEGORY = "productivity_category"
        const val EXTRA_CONFIDENCE = "confidence"
        const val EXTRA_RECOMMENDATION = "recommendation"
    }
}
