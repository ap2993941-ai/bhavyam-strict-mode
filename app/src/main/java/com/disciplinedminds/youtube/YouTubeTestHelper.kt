package com.disciplinedminds.youtube

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Helper class for testing YouTube content classification
 * Use this to verify the accuracy of the analyzer
 */
object YouTubeTestHelper {

    private const val TAG = "YouTubeTestHelper"

    /**
     * Test cases for educational content
     */
    private val educationalTestCases = listOf(
        TestCase("Python Tutorial for Beginners - Full Course", "freeCodeCamp.org"),
        TestCase("How to Build a REST API with Node.js", "Traversy Media"),
        TestCase("Understanding Quantum Computing", "MIT OpenCourseWare"),
        TestCase("Calculus 1 - Full College Course", "Khan Academy"),
        TestCase("Introduction to Machine Learning", "Stanford University"),
        TestCase("Learn Spanish in 30 Minutes", "Easy Languages"),
        TestCase("Personal Finance 101: Budgeting Basics", "The Financial Diet"),
        TestCase("World History: The Renaissance Explained", "CrashCourse"),
        TestCase("Biology: Cell Structure and Function", "Amoeba Sisters"),
        TestCase("Guitar Lesson: Beginner's Guide to Chords", "JustinGuitar")
    )

    /**
     * Test cases for entertainment/distracting content
     */
    private val entertainmentTestCases = listOf(
        TestCase("FUNNY CAT VIDEOS COMPILATION 2024", "Funny Moments"),
        TestCase("My Day in Life VLOG", "Random Vlogger"),
        TestCase("You Won't Believe What Happened!", "Clickbait Channel"),
        TestCase("PRANK GONE WRONG (MUST WATCH)", "Prank Bros"),
        TestCase("Minecraft Funny Moments #234", "Gaming Guy"),
        TestCase("Music Video - Pop Song 2024", "Music Label"),
        TestCase("Reaction to Viral TikTok", "React Channel"),
        TestCase("SHOPPING HAUL - I Spent $$$$", "Fashion Vlogger"),
        TestCase("Celebrity Drama Explained", "Gossip Channel"),
        TestCase("Top 10 Fails of the Week", "Fails Compilation")
    )

    /**
     * Run all test cases and log results
     */
    fun runTests(context: Context, onComplete: (TestResults) -> Unit) {
        val analyzer = YouTubeContentAnalyzer(context)
        val results = TestResults()

        CoroutineScope(Dispatchers.Default).launch {
            Log.d(TAG, "=== TESTING EDUCATIONAL CONTENT ===")
            educationalTestCases.forEach { testCase ->
                val analysis = analyzer.analyzeContent(testCase.title, testCase.channel)
                val passed = analysis.category == ProductivityCategory.HIGHLY_PRODUCTIVE ||
                        analysis.category == ProductivityCategory.MODERATELY_PRODUCTIVE

                results.educationalTests.add(
                    TestResult(
                        testCase = testCase,
                        analysis = analysis,
                        passed = passed
                    )
                )

                Log.d(
                    TAG, """
                    Title: ${testCase.title}
                    Channel: ${testCase.channel}
                    Score: ${analysis.score}
                    Category: ${analysis.category}
                    Confidence: ${analysis.confidence}
                    Result: ${if (passed) "✅ PASS" else "❌ FAIL"}
                """.trimIndent()
                )
            }

            Log.d(TAG, "\n=== TESTING ENTERTAINMENT CONTENT ===")
            entertainmentTestCases.forEach { testCase ->
                val analysis = analyzer.analyzeContent(testCase.title, testCase.channel)
                val passed = analysis.category == ProductivityCategory.HIGHLY_DISTRACTING ||
                        analysis.category == ProductivityCategory.MILDLY_DISTRACTING

                results.entertainmentTests.add(
                    TestResult(
                        testCase = testCase,
                        analysis = analysis,
                        passed = passed
                    )
                )

                Log.d(
                    TAG, """
                    Title: ${testCase.title}
                    Channel: ${testCase.channel}
                    Score: ${analysis.score}
                    Category: ${analysis.category}
                    Confidence: ${analysis.confidence}
                    Result: ${if (passed) "✅ PASS" else "❌ FAIL"}
                """.trimIndent()
                )
            }

            // Calculate statistics
            val educationalPassed = results.educationalTests.count { it.passed }
            val entertainmentPassed = results.entertainmentTests.count { it.passed }
            val totalTests = educationalTestCases.size + entertainmentTestCases.size
            val totalPassed = educationalPassed + entertainmentPassed

            Log.d(
                TAG, """
                
                === TEST SUMMARY ===
                Educational Content: $educationalPassed/${educationalTestCases.size} passed (${educationalPassed * 100 / educationalTestCases.size}%)
                Entertainment Content: $entertainmentPassed/${entertainmentTestCases.size} passed (${entertainmentPassed * 100 / entertainmentTestCases.size}%)
                Overall: $totalPassed/$totalTests passed (${totalPassed * 100 / totalTests}%)
            """.trimIndent()
            )

            onComplete(results)
        }
    }

    /**
     * Test a single video
     */
    suspend fun testSingleVideo(
        context: Context,
        title: String,
        channel: String
    ): ProductivityAnalysis {
        val analyzer = YouTubeContentAnalyzer(context)
        val analysis = analyzer.analyzeContent(title, channel)

        Log.d(
            TAG, """
            === SINGLE VIDEO TEST ===
            Title: $title
            Channel: $channel
            Score: ${analysis.score}
            Category: ${analysis.category}
            Confidence: ${analysis.confidence}
            Recommendation: ${analysis.recommendation}
            Productive Signals: ${analysis.productiveSignals}
            Distracting Signals: ${analysis.distractingSignals}
        """.trimIndent()
        )

        return analysis
    }

    data class TestCase(
        val title: String,
        val channel: String
    )

    data class TestResult(
        val testCase: TestCase,
        val analysis: ProductivityAnalysis,
        val passed: Boolean
    )

    data class TestResults(
        val educationalTests: MutableList<TestResult> = mutableListOf(),
        val entertainmentTests: MutableList<TestResult> = mutableListOf()
    ) {
        val totalTests: Int
            get() = educationalTests.size + entertainmentTests.size

        val passedTests: Int
            get() = educationalTests.count { it.passed } + entertainmentTests.count { it.passed }

        val accuracy: Double
            get() = if (totalTests > 0) (passedTests.toDouble() / totalTests) * 100.0 else 0.0
    }
}
