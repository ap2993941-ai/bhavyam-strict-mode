package com.disciplinedminds.focus

enum class AppCategory(val label: String) {
    SOCIAL("Social"),
    GAMES("Games"),
    STUDY("Study"),
    VIDEO("Video"),
    OTHER("App")
}

/**
 * Classifies installed apps for bulk selection chips, default study pins,
 * and distraction budget popups.
 */
object AppClassifier {

    private val socialPackages = setOf(
        "com.instagram.android",
        "com.facebook.katana",
        "com.facebook.orca",
        "com.facebook.lite",
        "com.twitter.android",
        "com.x.android",
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.snapchat.android",
        "com.whatsapp",
        "com.whatsapp.w4b",
        "org.telegram.messenger",
        "com.reddit.frontpage",
        "com.pinterest",
        "com.linkedin.android",
        "com.discord",
        "com.tumblr",
        "in.mohalla.sharechat",
        "in.mohalla.video",
        "com.threads.android",
        "com.instagram.barcelona",
        "com.viber.voip",
        "jp.naver.line.android"
    )

    private val socialKeywords = listOf(
        "instagram", "facebook", "messenger", "snapchat", "tiktok", "twitter",
        "reddit", "whatsapp", "telegram", "discord", "sharechat", "moj", "josh",
        "threads", "pinterest", "social", "chat"
    )

    private val gamePackages = setOf(
        "com.pubg.imobile",
        "com.tencent.ig",
        "com.dts.freefireth",
        "com.dts.freefiremax",
        "com.activision.callofduty.shooter",
        "com.supercell.clashofclans",
        "com.supercell.clashroyale",
        "com.supercell.brawlstars",
        "com.mojang.minecraftpe",
        "com.roblox.client",
        "com.king.candycrushsaga",
        "com.ludo.king",
        "com.ea.gp.fifamobile",
        "com.kiloo.subwaysurf",
        "com.imangi.templerun2",
        "com.miniclip.eightballpool",
        "com.innersloth.spacemafia",
        "com.garena.game.codm"
    )

    private val gameKeywords = listOf(
        "game", "bgmi", "pubg", "free fire", "clash", "ludo", "chess",
        "roblox", "minecraft", "subway", "candy crush", "call of duty",
        "valorant", "fortnite", "temple run", "8 ball pool"
    )

    private val studyPackages = setOf(
        "com.google.android.apps.classroom",
        "com.duolingo",
        "org.khanacademy.android",
        "com.coursera.android",
        "com.udemy.android",
        "com.quizlet.quizletandroid",
        "com.ichi2.anki",
        "notion.id",
        "com.microsoft.office.onenote",
        "com.google.android.apps.docs",
        "com.google.android.keep",
        "com.adobe.reader",
        "co.allen.plus",
        "com.physicswallah.app",
        "xyz.penpencil.physicswala",
        "com.byjus.thelearningapp",
        "com.unacademy.app",
        "com.toppr.app",
        "com.sololearn",
        "com.wolfram.android.alpha",
        "com.desmos.calculator",
        "com.photomath.android",
        "com.google.android.apps.books",
        "com.amazon.kindle",
        "com.evernote",
        "md.obsidian"
    )

    private val studyKeywords = listOf(
        "study", "learn", "education", "classroom", "physics wallah", "pw",
        "unacademy", "allen", "khan academy", "coursera", "udemy", "duolingo",
        "anki", "quizlet", "notion", "notes", "obsidian", "kindle", "dictionary",
        "calculator", "photomath", "desmos", "docs", "pdf", "reader", "books"
    )

    val distractionPackages = setOf(
        "com.google.android.youtube",
        "com.google.android.apps.youtube.music",
        "com.google.android.apps.youtube.kids",
        "app.revanced.android.youtube",
        "com.netflix.mediaclient",
        "com.amazon.avod.thirdpartyclient",
        "in.startv.hotstar",
        "com.jio.media.jiobeats",
        "tv.twitch.android.app",
        "com.instagram.android",
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill"
    )

    fun classify(packageName: String, appName: String): AppCategory {
        val pkg = packageName.lowercase()
        val label = appName.lowercase()
        return when {
            pkg in studyPackages -> AppCategory.STUDY
            pkg in gamePackages -> AppCategory.GAMES
            pkg in socialPackages -> AppCategory.SOCIAL
            pkg.contains("youtube") || pkg == "com.netflix.mediaclient" || pkg == "tv.twitch.android.app" -> AppCategory.VIDEO
            gameKeywords.any { label.contains(it) || pkg.contains(it.replace(" ", "")) } -> AppCategory.GAMES
            socialKeywords.any { label.contains(it) } -> AppCategory.SOCIAL
            studyKeywords.any { label.contains(it) } -> AppCategory.STUDY
            else -> AppCategory.OTHER
        }
    }

    fun isSocial(packageName: String, appName: String): Boolean =
        classify(packageName, appName) == AppCategory.SOCIAL

    fun isGame(packageName: String, appName: String): Boolean =
        classify(packageName, appName) == AppCategory.GAMES

    fun isStudyDefault(packageName: String, appName: String): Boolean =
        classify(packageName, appName) == AppCategory.STUDY

    fun isDistractionPopupTarget(packageName: String): Boolean =
        packageName.lowercase() in distractionPackages
}
