package com.disciplinedminds

import com.disciplinedminds.reels.Detect
import com.disciplinedminds.reels.ReelsLimitStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReelsBlockerTest {

    @Test
    fun detect_adultContentMatchesExpectedKeywordsAndSites() {
        assertTrue(Detect.isAdult("https://www.pornhub.com/video"))
        assertTrue(Detect.isAdult("xxx video"))
        assertTrue(Detect.isAdult("nsfw clip"))
        assertFalse(Detect.isAdult("Physics Class 12 NCERT One Shot"))
        assertFalse(Detect.isAdult("Kotlin tutorial for beginners"))
    }

    @Test
    fun detect_studyContentMatchesExpectedKeywords() {
        assertTrue(Detect.isStudy("JEE Physics Lecture Chapter 4"))
        assertTrue(Detect.isStudy("NEET Biology NCERT Revision PYQ"))
        assertTrue(Detect.isStudy("Python programming tutorial"))
        assertTrue(Detect.isStudy("Aaj padhai karte hain"))
        assertFalse(Detect.isStudy("Funny comedy prank compilation"))
        assertFalse(Detect.isStudy("Cricket match highlights"))
    }

    @Test
    fun studyPoints_awardsFivePerTenMinutes() {
        assertEquals(0, ReelsLimitStore.calculateEarnedStudyPoints(590, 8))
        assertEquals(5, ReelsLimitStore.calculateEarnedStudyPoints(590, 10))
        assertEquals(10, ReelsLimitStore.calculateEarnedStudyPoints(0, 1200))
    }
}
