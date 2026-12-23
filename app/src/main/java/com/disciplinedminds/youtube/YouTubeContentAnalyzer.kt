package com.disciplinedminds.youtube

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.exp

/**
 * Analyzes YouTube content to determine if it's productive or distracting
 * Uses keyword matching and ML-style scoring
 */
class YouTubeContentAnalyzer(private val context: Context) {

    // Productive keywords (educational, learning, professional development)
    private val productiveKeywords = setOf(
        // Education & Learning
        "tutorial", "learn", "course", "lecture", "education", "study", "lesson",
        "guide", "how to", "explained", "understanding", "concept", "theory",
        "training", "workshop", "class", "academic", "knowledge", "skill",

        // Programming & Tech
        "programming", "coding", "developer", "software", "algorithm", "database",
        "python", "java", "kotlin", "javascript", "react", "android", "ios",
        "web development", "data science", "machine learning", "ai", "artificial intelligence",
        "cybersecurity", "cloud computing", "devops", "git", "api", "framework",

        // Science & Mathematics
        "science", "physics", "chemistry", "biology", "mathematics", "math",
        "calculus", "algebra", "geometry", "statistics", "engineering", "research",
        "experiment", "scientific", "analysis", "quantum", "astronomy", "medical",

        // Professional Development
        "career", "business", "entrepreneurship", "startup", "leadership", "management",
        "productivity", "time management", "communication", "presentation", "negotiation",
        "interview", "resume", "job", "professional", "workplace", "strategy",

        // Languages & Communication
        "language learning", "english", "spanish", "french", "german", "chinese",
        "grammar", "vocabulary", "speaking", "writing", "reading", "communication",

        // Finance & Investment
        "investing", "stocks", "finance", "economics", "trading", "cryptocurrency",
        "personal finance", "budgeting", "savings", "retirement", "tax",

        // Health & Wellness (educational)
        "health", "nutrition", "fitness", "exercise", "workout", "yoga",
        "meditation", "mental health", "psychology", "therapy", "wellness",

        // Arts & Humanities (educational)
        "history", "philosophy", "literature", "art history", "music theory",
        "documentary", "architecture", "design", "creative writing",

        // Self-Improvement
        "self improvement", "personal development", "motivation", "discipline",
        "habits", "focus", "concentration", "memory", "learning techniques",

        // Academic Institutions
        "mit", "stanford", "harvard", "university", "college", "khan academy",
        "coursera", "udemy", "ted", "ted-ed", "crash course"
    )

    // Unproductive keywords (entertainment, gossip, gaming for fun)
    private val unproductiveKeywords = setOf(
        // Entertainment
        "funny", "comedy", "memes", "prank", "vlog", "challenge",
        "reaction", "roast", "drama", "gossip", "celebrity", "entertainment",
        "tiktok", "shorts compilation", "viral", "trending",

        // Gaming (non-educational)
        "gameplay", "gaming", "let's play", "stream", "twitch", "montage",
        "funny moments", "highlights", "fails", "gaming compilation",

        // Time-wasters
        "rabbit hole", "binge", "addictive", "click bait", "you won't believe",
        "shocking", "insane", "crazy", "must watch", "gone wrong",

        // Music videos & Pop culture
        "music video", "official video", "lyric video", "mv", "album",
        "concert", "live performance", "awards show", "red carpet",

        // Reality & Lifestyle
        "reality tv", "house tour", "day in the life", "shopping haul",
        "what i eat", "get ready with me", "grwm", "unboxing",

        // Sports highlights (non-instructional)
        "highlights", "best moments", "compilation", "top 10", "epic",
        "greatest", "all time", "hall of fame"
    )

    // Productive channel patterns
    private val productiveChannelPatterns = setOf(
        "academy", "university", "edu", "education", "learning",
        "tutorial", "course", "training", "official", "school",
        "institute", "lab", "research", "mit", "stanford", "harvard",
        "khan", "crash course", "ted", "vsauce", "veritasium",
        "3blue1brown", "kurzgesagt", "cgp grey", "smarter every day",
        "computerphile", "numberphile", "freecodecamp", "traversy",
        "programming", "code", "dev", "tech", "science"
    )

    /**
     * Analyzes YouTube content and returns a productivity score
     * @param videoTitle The title of the YouTube video
     * @param channelName The name of the YouTube channel
     * @param description Optional video description
     * @return ProductivityAnalysis with score and category
     */
    suspend fun analyzeContent(
        videoTitle: String,
        channelName: String,
        description: String = ""
    ): ProductivityAnalysis = withContext(Dispatchers.Default) {

        val titleLower = videoTitle.lowercase()
        val channelLower = channelName.lowercase()
        val descLower = description.lowercase()
        val combinedText = "$titleLower $channelLower $descLower"

        var productivityScore = 50.0 // Neutral starting point (0-100 scale)

        // Channel name analysis (strong indicator)
        var channelBonus = 0.0
        productiveChannelPatterns.forEach { pattern ->
            if (channelLower.contains(pattern)) {
                channelBonus += 15.0
            }
        }
        productivityScore += channelBonus.coerceAtMost(30.0)

        // Keyword analysis
        var productiveMatches = 0
        var unproductiveMatches = 0

        productiveKeywords.forEach { keyword ->
            if (combinedText.contains(keyword)) {
                productiveMatches++
                productivityScore += 3.0
            }
        }

        unproductiveKeywords.forEach { keyword ->
            if (combinedText.contains(keyword)) {
                unproductiveMatches++
                productivityScore -= 4.0
            }
        }

        // Context-based adjustments
        when {
            titleLower.contains("how to") || titleLower.contains("tutorial") -> {
                productivityScore += 15.0
            }

            titleLower.contains("explained") || titleLower.contains("understanding") -> {
                productivityScore += 12.0
            }

            titleLower.contains("part") && titleLower.contains(Regex("\\d+")) -> {
                // Likely a course series
                productivityScore += 8.0
            }

            titleLower.matches(Regex(".*\\b(funny|meme|prank|fails?)\\b.*")) -> {
                productivityScore -= 15.0
            }

            titleLower.contains("vlog") || titleLower.contains("day in") -> {
                productivityScore -= 10.0
            }
        }

        // Duration pattern analysis (shorts are usually less productive)
        if (titleLower.contains("shorts") || titleLower.contains("#shorts")) {
            productivityScore -= 12.0
        }

        // Clickbait detection
        val clickbaitPatterns = listOf(
            "you won't believe", "shocking", "insane", "gone wrong",
            "number \\d+ will", "doctors hate", "this one trick"
        )
        clickbaitPatterns.forEach { pattern ->
            if (titleLower.contains(pattern)) {
                productivityScore -= 8.0
            }
        }

        // Normalize score to 0-100
        productivityScore = productivityScore.coerceIn(0.0, 100.0)

        // Determine category
        val category = when {
            productivityScore >= 70.0 -> ProductivityCategory.HIGHLY_PRODUCTIVE
            productivityScore >= 50.0 -> ProductivityCategory.MODERATELY_PRODUCTIVE
            productivityScore >= 30.0 -> ProductivityCategory.NEUTRAL
            productivityScore >= 15.0 -> ProductivityCategory.MILDLY_DISTRACTING
            else -> ProductivityCategory.HIGHLY_DISTRACTING
        }

        // Confidence calculation
        val totalMatches = productiveMatches + unproductiveMatches
        val confidence = calculateConfidence(
            totalMatches = totalMatches,
            channelBonus = channelBonus,
            productiveMatches = productiveMatches,
            unproductiveMatches = unproductiveMatches
        )

        Log.d(
            TAG,
            "Analysis: '$videoTitle' | Channel: '$channelName' | Score: $productivityScore | Category: $category"
        )

        ProductivityAnalysis(
            score = productivityScore,
            category = category,
            confidence = confidence,
            productiveSignals = productiveMatches,
            distractingSignals = unproductiveMatches,
            recommendation = generateRecommendation(category, productivityScore)
        )
    }

    /**
     * Quick check if content is definitely unproductive
     * Used for fast filtering without full analysis
     */
    fun isLikelyUnproductive(title: String, channelName: String): Boolean {
        val titleLower = title.lowercase()
        val channelLower = channelName.lowercase()

        // Quick blacklist check
        val quickUnproductivePatterns = listOf(
            "funny", "meme", "prank", "vlog", "shorts", "compilation",
            "fails", "gone wrong", "challenge", "reaction"
        )

        return quickUnproductivePatterns.any {
            titleLower.contains(it) || channelLower.contains(it)
        }
    }

    private fun calculateConfidence(
        totalMatches: Int,
        channelBonus: Double,
        productiveMatches: Int,
        unproductiveMatches: Int
    ): Double {
        var confidence = 50.0

        // More matches = higher confidence
        confidence += (totalMatches * 5.0).coerceAtMost(30.0)

        // Channel recognition adds confidence
        if (channelBonus > 0) {
            confidence += 15.0
        }

        // Clear distinction adds confidence
        if (productiveMatches > 0 && unproductiveMatches == 0) {
            confidence += 10.0
        } else if (unproductiveMatches > 0 && productiveMatches == 0) {
            confidence += 10.0
        } else if (productiveMatches > 0 && unproductiveMatches > 0) {
            // Mixed signals reduce confidence
            confidence -= 5.0
        }

        return confidence.coerceIn(0.0, 100.0)
    }

    private fun generateRecommendation(
        category: ProductivityCategory,
        score: Double
    ): String {
        return when (category) {
            ProductivityCategory.HIGHLY_PRODUCTIVE ->
                "Great choice! This content aligns with your learning goals. 🎯"

            ProductivityCategory.MODERATELY_PRODUCTIVE ->
                "Good content for learning. Stay focused on the key takeaways! 📚"

            ProductivityCategory.NEUTRAL ->
                "This seems neutral. Consider if it truly helps your goals. 🤔"

            ProductivityCategory.MILDLY_DISTRACTING ->
                "This might be a distraction. Take a moment to reconsider. ⚠️"

            ProductivityCategory.HIGHLY_DISTRACTING ->
                "This content is likely a time-waster. Your goals deserve better! 🚫"
        }
    }

    companion object {
        private const val TAG = "YouTubeContentAnalyzer"
    }
}

/**
 * Result of content analysis
 */
data class ProductivityAnalysis(
    val score: Double, // 0-100, higher = more productive
    val category: ProductivityCategory,
    val confidence: Double, // 0-100, how confident we are in this classification
    val productiveSignals: Int,
    val distractingSignals: Int,
    val recommendation: String
)

/**
 * Categories for content productivity
 */
enum class ProductivityCategory(val displayName: String, val color: Long) {
    HIGHLY_PRODUCTIVE("Highly Productive", 0xFF10B981), // Green
    MODERATELY_PRODUCTIVE("Moderately Productive", 0xFF3B82F6), // Blue
    NEUTRAL("Neutral", 0xFF6B7280), // Gray
    MILDLY_DISTRACTING("Mildly Distracting", 0xFFF59E0B), // Orange
    HIGHLY_DISTRACTING("Highly Distracting", 0xFFEF4444) // Red
}
