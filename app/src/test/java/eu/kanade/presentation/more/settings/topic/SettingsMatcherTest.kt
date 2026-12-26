package eu.kanade.presentation.more.settings.topic

import eu.kanade.presentation.more.settings.topic.SettingsMatcher.Candidate
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class SettingsMatcherTest {
    private val theme = Candidate("App theme", place = "Look and feel › Theme")
    private val pureBlack = Candidate("Pure black dark mode", place = "Look and feel › Theme")
    private val appLock = Candidate(
        title = "App lock",
        summary = "Asks for your fingerprint, face or screen lock when you open the app",
        place = "Privacy and security › Security",
    )
    private val wifi = Candidate("Only on Wi-Fi", place = "Downloads")
    private val cropPaged = Candidate("Crop borders", place = "Reader › Paged")
    private val cropLongStrip = Candidate("Crop borders", place = "Reader › Long strip")
    private val backup = Candidate("Automatic backup frequency", place = "Backup and sync › Backup and restore")
    private val stores = Candidate("Extension stores", place = "Sources and extensions", keywords = "repo repository")
    private val language = Candidate("App language", place = "Look and feel › Display")

    private val all = listOf(theme, pureBlack, appLock, wifi, cropPaged, cropLongStrip, backup, stores, language)

    private fun search(query: String): List<Candidate> {
        return all.map { it to SettingsMatcher.score(query, it) }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .map { it.first }
    }

    @Test
    fun `finds a setting by other words for it`() {
        search("fingerprint").first() shouldBe appLock
        search("repository") shouldContainExactly listOf(stores)
        search("translate") shouldContainExactly listOf(language)
        search("light") shouldContain theme
    }

    @Test
    fun `puts the setting that has the word itself first`() {
        val results = search("dark")

        results.first() shouldBe pureBlack
        results shouldContain theme
    }

    @Test
    fun `finds a setting despite typos`() {
        search("langauge") shouldContainExactly listOf(language)
        search("bakcup").first() shouldBe backup
        search("extnsion").first() shouldBe stores
        search("fingerprnt") shouldContain appLock
    }

    @Test
    fun `finds it while the word is still being typed`() {
        search("lang").first() shouldBe language
        search("b").contains(backup) shouldBe true
    }

    @Test
    fun `a page narrows the results down`() {
        search("crop long strip") shouldContainExactly listOf(cropLongStrip)
        search("crop").toSet() shouldBe setOf(cropPaged, cropLongStrip)
    }

    @Test
    fun `ignores case, accents and dashes`() {
        search("WIFI").first() shouldBe wifi
        search("wi-fi").first() shouldBe wifi
        SettingsMatcher.score("creer", Candidate("Créer")) shouldBe SettingsMatcher.score("créer", Candidate("Créer"))
    }

    @Test
    fun `every word has to fit`() {
        search("theme zebra").shouldBeEmpty()
        search("zebra").shouldBeEmpty()
        search("   ").shouldBeEmpty()
    }
}
