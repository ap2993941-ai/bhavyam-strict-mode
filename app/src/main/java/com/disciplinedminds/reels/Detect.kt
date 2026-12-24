// SPDX-License-Identifier: GPL-3.0-or-later
package com.disciplinedminds.reels

/** On-device keyword rules for 18+ blocking and YouTube study-content detection. */
object Detect {
    private val adult = Regex(
        "\\b(porn|porno|xxx|sex video|sexy video|nsfw|hentai|18\\+)\\b|xnxx|xvideos|xhamster|pornhub|redtube|brazzers|onlyfans",
        RegexOption.IGNORE_CASE
    )
    private val study = Regex(
        "\\b(lecture|class \\d+|chapter|ncert|cbse|jee|neet|upsc|ssc|board exam|physics|chemistry|maths?|biology|history|geography|economics|english grammar|grammar|tutorial|course|exam|revision|one shot|pyq|coding|programming|python|java|kotlin|padhai)\\b",
        RegexOption.IGNORE_CASE
    )

    fun isAdult(text: String): Boolean = adult.containsMatchIn(text)
    fun isStudy(text: String): Boolean = study.containsMatchIn(text)
}
