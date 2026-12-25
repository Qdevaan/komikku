package tachiyomi.domain.backup

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.Preference
import tachiyomi.domain.backup.service.BackupEncryption
import tachiyomi.domain.backup.service.BackupPreferences
import tachiyomi.domain.privatelibrary.FakePreferenceStore
import java.security.GeneralSecurityException

class BackupEncryptionTest {

    private val preferences = BackupPreferences(FakePreferenceStore())
    private val phone = BackupEncryption(preferences, iterations = 10)
    private val otherPhone = BackupEncryption(BackupPreferences(FakePreferenceStore()), iterations = 20)
    private val data = ByteArray(100_000) { (it * 31).toByte() }

    private fun isRefused(block: () -> Unit): Boolean = try {
        block()
        false
    } catch (_: GeneralSecurityException) {
        true
    }

    private fun needsPassword(file: ByteArray, on: BackupEncryption): Boolean = try {
        on.decrypt(file)
        false
    } catch (_: BackupEncryption.PasswordRequiredException) {
        true
    }

    @Test
    fun `Backups aren't changed while it's turned off`() {
        phone.isEnabled() shouldBe false
        phone.encryptIfEnabled(data).contentEquals(data) shouldBe true
        BackupEncryption.isEncrypted(data) shouldBe false
        BackupEncryption.isEncrypted(ByteArray(3)) shouldBe false
    }

    @Test
    fun `The same phone restores without asking`() {
        phone.setPassword("long password")
        val file = phone.encryptIfEnabled(data)
        BackupEncryption.isEncrypted(file) shouldBe true
        phone.decrypt(file).contentEquals(data) shouldBe true
        // Also after the app restarts
        BackupEncryption(preferences).decrypt(file).contentEquals(data) shouldBe true
    }

    @Test
    fun `Another phone needs the right password`() {
        phone.setPassword("long password")
        val file = phone.encryptIfEnabled(data)

        needsPassword(file, otherPhone) shouldBe true
        otherPhone.open(file, "Long password") shouldBe false
        otherPhone.open(file, "") shouldBe false
        needsPassword(file, otherPhone) shouldBe true
        otherPhone.open(file, "long password") shouldBe true
        otherPhone.decrypt(file).contentEquals(data) shouldBe true
        // Opening a file doesn't turn on encryption for new backups
        otherPhone.isEnabled() shouldBe false
    }

    @Test
    fun `Older files still open after the password changes`() {
        phone.setPassword("first password")
        val file = phone.encryptIfEnabled(data)
        phone.turnOff("wrong") shouldBe false
        phone.isEnabled() shouldBe true
        phone.turnOff("first password") shouldBe true
        phone.isEnabled() shouldBe false
        phone.setPassword("second password")

        needsPassword(file, phone) shouldBe true
        phone.open(file, "second password") shouldBe false
        phone.open(file, "first password") shouldBe true
        phone.decrypt(file).contentEquals(data) shouldBe true
    }

    @Test
    fun `Damaged files are refused`() {
        phone.setPassword("long password")
        val file = phone.encryptIfEnabled(data)
        // Iterations, salt, nonce, data and checksum
        listOf(11, 15, 30, 5_000, file.lastIndex).forEach { index ->
            val damaged = file.copyOf().also { it[index] = (it[index] + 1).toByte() }
            isRefused { phone.decrypt(damaged) } shouldBe true
            phone.open(damaged, "long password") shouldBe false
        }
        listOf(8, 20, 40, file.size - 1).forEach { size ->
            isRefused { phone.decrypt(file.copyOf(size)) } shouldBe true
            phone.open(file.copyOf(size), "long password") shouldBe false
        }
        val hugeIterations = file.copyOf().also { it[8] = 0x7f }
        phone.open(hugeIterations, "long password") shouldBe false
    }

    @Test
    fun `Two backups of the same data look different and the key stays out of backups`() {
        phone.setPassword("long password")
        phone.encryptIfEnabled(data).contentEquals(phone.encryptIfEnabled(data)) shouldBe false
        Preference.isAppState(preferences.backupKey.key()) shouldBe true
    }
}
