package eu.kanade.presentation.more.settings.topic

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import org.junit.jupiter.api.Test

class SetupStateTest {
    private val good = SetupState(
        hasStorageLocation = true,
        freeSpace = 50L * SetupState.LOW_STORAGE_BYTES,
        backsUpAutomatically = true,
        encryptsBackups = true,
        canNotify = true,
        hasBatteryLimits = false,
        updatesInBackground = true,
    )

    @Test
    fun `a good setup has no issues`() {
        good.findIssues().shouldBeEmpty()
        // Some phones don't tell
        good.copy(freeSpace = -1).findIssues().shouldBeEmpty()
    }

    @Test
    fun `finds what is wrong, the most important first`() {
        good.copy(backsUpAutomatically = false, freeSpace = 1000, canNotify = false).findIssues() shouldContainExactly
            listOf(SetupIssue.LOW_STORAGE, SetupIssue.NO_BACKUPS, SetupIssue.NO_NOTIFICATIONS)
    }

    @Test
    fun `asks for a backup password only when there are backups`() {
        good.copy(encryptsBackups = false).findIssues() shouldContainExactly listOf(SetupIssue.OPEN_BACKUPS)
        good.copy(encryptsBackups = false, backsUpAutomatically = false).findIssues() shouldContainExactly
            listOf(SetupIssue.NO_BACKUPS)
    }

    @Test
    fun `battery limits only matter when something runs in the background`() {
        good.copy(hasBatteryLimits = true).findIssues() shouldContainExactly listOf(SetupIssue.BATTERY_LIMITS)
        good.copy(hasBatteryLimits = true, updatesInBackground = false).findIssues().shouldBeEmpty()
    }

    @Test
    fun `leaves out what the user ignores`() {
        good.copy(canNotify = false).findIssues(ignored = setOf("NO_NOTIFICATIONS")).shouldBeEmpty()
    }
}
