package eu.kanade.tachiyomi.data.backup

import eu.kanade.tachiyomi.data.backup.create.BackupCreator
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class BackupFinderTest {

    @Test
    fun `finds the latest backup of any version of the app`() {
        val names = listOf(
            "app.komikku_2026-12-01_08-00.tachibk",
            "app.komikku.beta_2026-11-30_23-59.tachibk",
            "app.komikku_2026-12-01_07-59.tachibk",
        )

        BackupFinder.findLatest(names) shouldBe "app.komikku_2026-12-01_08-00.tachibk"
    }

    @Test
    fun `ignores backups with only the private library`() {
        val names = listOf(
            "app.komikku_2026-12-01_08-00.tachibk",
            "app.komikku_p_2026-12-01_08-01.tachibk",
        )

        BackupFinder.findLatest(names) shouldBe "app.komikku_2026-12-01_08-00.tachibk"
        BackupFinder.findLatest(names.drop(1)) shouldBe null
    }

    @Test
    fun `ignores other files`() {
        val names = listOf(
            "downloads",
            "notes.tachibk",
            "app.komikku_2026-12-01_08-00.tachibk.tmp",
            "app.komikku_2026-99-99_08-00.tachibk",
        )

        BackupFinder.findLatest(names) shouldBe null
    }

    @Test
    fun `recognizes the names of new backups`() {
        val normal = BackupCreator.getFilename()
        val onlyPrivate = BackupCreator.getFilename(onlyPrivate = true)

        BackupFinder.findLatest(listOf(onlyPrivate, normal)) shouldBe normal
        BackupFinder.findLatest(listOf(onlyPrivate)) shouldBe null
    }
}
