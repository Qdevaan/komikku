package eu.kanade.tachiyomi.data.download

import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.source.Source
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.spyk
import org.junit.jupiter.api.Test

class HiddenDownloadsTest {

    private val source = mockk<Source>()
    private val sourceDir = mockk<UniFile> {
        every { findFile(any()) } returns null
        every { createDirectory(any()) } answers { folder(firstArg()) }
    }
    private val downloadsDir = mockk<UniFile> {
        every { createDirectory("Source") } returns sourceDir
    }
    private val provider = spyk(
        DownloadProvider(
            context = mockk(),
            storageManager = mockk { every { getDownloadsDirectory() } returns downloadsDir },
            libraryPreferences = mockk(),
            downloadPreferences = mockk(),
        ),
    ) {
        every { getSourceDirName(source) } returns "Source"
        every { findSourceDir(source) } returns sourceDir
        every { getMangaDirName(any()) } answers { firstArg() }
    }

    private fun folder(folderName: String) = mockk<UniFile> { every { name } returns folderName }

    private fun addFolder(name: String) {
        val folder = folder(name)
        every { sourceDir.findFile(name) } returns folder
    }

    @Test
    fun `a hidden name doesn't tell the title and stays the same`() {
        val name = provider.getHiddenMangaDirName("Title")

        name shouldBe provider.getHiddenMangaDirName("Title")
        name shouldNotBe provider.getHiddenMangaDirName("Title 2")
        name.contains("Title") shouldBe false
        DownloadProvider.isHiddenMangaDirName(name) shouldBe true
        DownloadProvider.isHiddenMangaDirName("Title") shouldBe false
    }

    @Test
    fun `finds downloads under both names`() {
        val hiddenName = provider.getHiddenMangaDirName("Title")
        provider.findMangaDirs("Title", source) shouldBe emptyList()

        addFolder(hiddenName)
        provider.findMangaDirs("Title", source).map { it.name } shouldBe listOf(hiddenName)

        addFolder("Title")
        provider.findMangaDirs("Title", source).map { it.name } shouldBe listOf("Title", hiddenName)
    }

    @Test
    fun `new folders of private titles are hidden`() {
        provider.getMangaDir("Title", source, hideTitle = false).getOrThrow().name shouldBe "Title"
        provider.getMangaDir("Title", source, hideTitle = true).getOrThrow().name shouldBe
            provider.getHiddenMangaDirName("Title")
    }

    @Test
    fun `downloads go to the folder that is there already`() {
        addFolder("Visible")
        provider.getMangaDir("Visible", source, hideTitle = true).getOrThrow().name shouldBe "Visible"

        val hiddenName = provider.getHiddenMangaDirName("Hidden")
        addFolder(hiddenName)
        provider.getMangaDir("Hidden", source, hideTitle = false).getOrThrow().name shouldBe hiddenName
    }
}
