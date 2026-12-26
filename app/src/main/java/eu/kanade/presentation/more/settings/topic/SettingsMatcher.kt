package eu.kanade.presentation.more.settings.topic

import java.text.Normalizer
import java.util.Locale
import kotlin.math.min

/** Finds settings by their words, by other words for the same thing, and despite typos. */
object SettingsMatcher {

    /**
     * @property place The names of its page and heading.
     * @property keywords Other words to find it by.
     */
    data class Candidate(
        val title: String,
        val summary: String = "",
        val place: String = "",
        val keywords: String = "",
    )

    /** How well [candidate] fits [query]: 0 if it doesn't. Every word of the query has to fit. */
    fun score(query: String, candidate: Candidate): Int {
        val queryWords = query.toWords()
        if (queryWords.isEmpty()) return 0

        val title = candidate.title.toWords()
        val keywords = candidate.keywords.toWords()
        val place = candidate.place.toWords()
        val summary = candidate.summary.toWords()

        val total = queryWords.sumOf { word ->
            val score = scoreWord(word, title, keywords, place, summary)
            if (score == 0) return 0
            score
        }
        val isWhole = title.joinToString(" ").startsWith(queryWords.joinToString(" "))
        return total / queryWords.size + if (isWhole) WHOLE_TITLE_BONUS else 0
    }

    private fun scoreWord(
        word: String,
        title: List<String>,
        keywords: List<String>,
        place: List<String>,
        summary: List<String>,
    ): Int {
        val synonyms = synonymsOf(word)
        return when {
            word in title -> 100
            title.any { it.startsWith(word) } -> 85
            word in keywords -> 80
            synonyms.any { it in title } -> 70
            word.length > 2 && title.any { word in it } -> 65
            synonyms.any { it in keywords } -> 60
            word.length > 2 && keywords.any { it.startsWith(word) } -> 55
            word.length > 1 && place.any { it.startsWith(word) } -> 40
            title.any { isTypoOf(word, it) } -> 35
            word.length > 2 && summary.any { it.startsWith(word) } -> 25
            keywords.any { isTypoOf(word, it) } -> 20
            synonyms.any { it in place } -> 15
            // A typo in a word that only a synonym has, like "fingerprnt"
            SYNONYMS.keys.any { key -> isTypoOf(word, key) && SYNONYMS.getValue(key).any { it in title } } -> 10
            else -> 0
        }
    }

    private fun synonymsOf(word: String): Set<String> {
        // "notif" finds what "notification" does
        return SYNONYMS.entries
            .filter { (key, _) -> key == word || (word.length >= 4 && key.startsWith(word)) }
            .flatMapTo(mutableSetOf()) { it.value }
    }

    private fun String.toWords(): List<String> {
        return Normalizer.normalize(this, Normalizer.Form.NFD)
            .replace(ACCENTS, "")
            .lowercase(Locale.ROOT)
            // Keeps "wi-fi" findable as "wifi"
            .replace("-", "")
            .split(SEPARATORS)
            .filter { it.isNotEmpty() }
    }

    private fun isTypoOf(typed: String, word: String): Boolean {
        val allowed = when {
            typed.length < 4 || word.length < 4 -> return false
            typed.length < 8 -> 1
            else -> 2
        }
        // While it's still being typed, only compare with the same part of the word
        return distance(typed, word) <= allowed ||
            (word.length > typed.length && typed.length >= 5 && distance(typed, word.take(typed.length)) <= 1)
    }

    /** The number of letters to add, remove, change or swap with the next one. */
    private fun distance(a: String, b: String): Int {
        val d = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) d[i][0] = i
        for (j in 0..b.length) d[0][j] = j
        for (i in 1..a.length) {
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                d[i][j] = min(min(d[i - 1][j] + 1, d[i][j - 1] + 1), d[i - 1][j - 1] + cost)
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    d[i][j] = min(d[i][j], d[i - 2][j - 2] + 1)
                }
            }
        }
        return d[a.length][b.length]
    }

    private const val WHOLE_TITLE_BONUS = 50
    private val ACCENTS = Regex("\\p{M}+")
    private val SEPARATORS = Regex("[^\\p{L}\\p{N}]+")

    /** What people type, and the words that the settings use for it. */
    private val SYNONYMS: Map<String, Set<String>> = mapOf(
        "dark" to setOf("theme", "black"),
        "night" to setOf("theme", "dark", "black"),
        "light" to setOf("theme"),
        "amoled" to setOf("black"),
        "color" to setOf("theme", "colour", "palette"),
        "colour" to setOf("theme", "color", "palette"),
        "style" to setOf("theme", "layout"),
        "fingerprint" to setOf("lock", "biometric", "biometrics", "private"),
        "face" to setOf("lock", "biometric", "biometrics", "private"),
        "biometric" to setOf("lock", "private"),
        "pin" to setOf("lock", "password"),
        "passcode" to setOf("lock", "password"),
        "password" to setOf("lock", "encrypt", "private"),
        "hide" to setOf("private", "disguise"),
        "secret" to setOf("private", "disguise"),
        "vault" to setOf("private"),
        "screenshot" to setOf("screenshots"),
        "cloud" to setOf("google", "drive", "sync", "backup", "backups"),
        "save" to setOf("backup", "backups", "download", "storage"),
        "restore" to setOf("backup", "backups"),
        "import" to setOf("restore", "backup", "backups"),
        "export" to setOf("backup", "library"),
        "wifi" to setOf("restrictions", "network"),
        "mobile" to setOf("wifi", "saver"),
        "data" to setOf("saver"),
        "translate" to setOf("language"),
        "locale" to setOf("language"),
        "slow" to setOf("performance", "ahead", "threads"),
        "fast" to setOf("performance", "ahead", "same"),
        "speed" to setOf("performance", "ahead", "same", "animation"),
        "lag" to setOf("performance", "animate"),
        "buffer" to setOf("ahead"),
        "preload" to setOf("ahead"),
        "nsfw" to setOf("18"),
        "adult" to setOf("18", "nsfw"),
        "hentai" to setOf("18", "nsfw", "ehentai"),
        "porn" to setOf("18", "nsfw"),
        "manhwa" to setOf("strip"),
        "webtoon" to setOf("strip"),
        "scroll" to setOf("strip", "tap"),
        "margin" to setOf("padding", "borders", "space"),
        "border" to setOf("borders", "padding"),
        "zone" to setOf("zones"),
        "gesture" to setOf("swipe", "tap", "shake"),
        "button" to setOf("buttons", "keys"),
        "repo" to setOf("stores"),
        "repository" to setOf("stores"),
        "plugin" to setOf("extension", "extensions"),
        "addon" to setOf("extension", "extensions"),
        "space" to setOf("storage", "cache", "clean"),
        "delete" to setOf("clear", "clean", "remove"),
        "clean" to setOf("clear", "delete", "free"),
        "folder" to setOf("location", "folders"),
        "directory" to setOf("location"),
        "sdcard" to setOf("location"),
        "icon" to setOf("disguise"),
        "calculator" to setOf("icon", "disguise"),
        "tracker" to setOf("trackers", "track", "progress"),
        "anilist" to setOf("trackers", "track"),
        "myanimelist" to setOf("trackers", "track"),
        "mal" to setOf("trackers", "track"),
        "kitsu" to setOf("trackers", "track"),
        "rotate" to setOf("rotation", "orientation"),
        "landscape" to setOf("rotation"),
        "refresh" to setOf("update", "updates"),
        "notification" to setOf("notifications", "progress", "reminder"),
        "alert" to setOf("notifications", "reminder"),
        "battery" to setOf("background"),
        "background" to setOf("battery"),
        "sync" to setOf("synchronization", "backup"),
        "log" to setOf("logs"),
        "bug" to setOf("crash", "logs", "debug"),
        "tab" to setOf("nav", "layout"),
        "home" to setOf("layout"),
        "menu" to setOf("nav", "buttons"),
        "cover" to setOf("covers"),
    )
}
