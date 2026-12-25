package eu.kanade.tachiyomi.extension.bulk

import eu.kanade.tachiyomi.extension.model.Extension
import io.kotest.matchers.shouldBe
import mihon.domain.extension.model.ExtensionStore
import org.junit.jupiter.api.Test

class SelectForBulkInstallTest {

    private val extensions = listOf(
        extension("english", "en"),
        extension("Arabic", "ar"),
        extension("multi", "en", "ja"),
        extension("adult", "en", isNsfw = true),
        extension("old", "en", versionCode = 1),
    )

    private fun select(
        from: List<Extension.Available> = extensions,
        present: Set<String> = emptySet(),
        languages: Set<String>? = null,
        includeNsfw: Boolean = true,
    ) = from.selectForBulkInstall(present, languages, includeNsfw).map { it.name }

    @Test
    fun `Everything that isn't installed yet is selected`() {
        select() shouldBe listOf("adult", "Arabic", "english", "multi", "old")
        select(present = setOf("english", "adult")) shouldBe listOf("Arabic", "multi", "old")
    }

    @Test
    fun `One enabled language is enough`() {
        select(languages = setOf("ja")) shouldBe listOf("multi")
        select(languages = setOf("ar", "ja")) shouldBe listOf("Arabic", "multi")
        select(languages = emptySet()) shouldBe emptyList()
    }

    @Test
    fun `18+ extensions can be left out`() {
        select(languages = setOf("en"), includeNsfw = false) shouldBe listOf("english", "multi", "old")
    }

    @Test
    fun `The newest version is taken when several stores offer the same package`() {
        val newest = extension("old", "en", versionCode = 3)
        (extensions + newest).selectForBulkInstall(emptySet(), null, true).filter { it.pkgName == "old" } shouldBe
            listOf(newest)
    }

    private fun extension(
        name: String,
        vararg languages: String,
        isNsfw: Boolean = false,
        versionCode: Long = 2,
    ) = Extension.Available(
        name = name,
        pkgName = name,
        versionName = "1.4.$versionCode",
        versionCode = versionCode,
        libVersion = 1.4,
        lang = languages.singleOrNull() ?: "all",
        isNsfw = isNsfw,
        signatureHash = "key",
        storeName = "store",
        sources = languages.mapIndexed { index, lang ->
            Extension.Available.Source(id = index.toLong(), lang = lang, name = name, baseUrl = "")
        },
        apkUrl = "",
        iconUrl = "",
        store = ExtensionStore(
            indexUrl = "https://store.example/repo.json",
            name = "store",
            badgeLabel = "store",
            signingKey = "key",
            contact = ExtensionStore.Contact(website = "", discord = null),
            isLegacy = true,
            extensionListUrl = null,
        ),
    )
}
