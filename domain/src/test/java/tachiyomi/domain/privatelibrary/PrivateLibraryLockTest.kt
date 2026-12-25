package tachiyomi.domain.privatelibrary

import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.Preference
import tachiyomi.domain.privatelibrary.service.PrivateLibraryLock
import tachiyomi.domain.privatelibrary.service.PrivateLibraryLock.Result
import tachiyomi.domain.privatelibrary.service.PrivateLibraryPreferences
import tachiyomi.domain.privatelibrary.service.PrivatePasswordHasher

class PrivateLibraryLockTest {

    private var time = 1_000_000L
    private var elapsed = 0L
    private val store = FakePreferenceStore()
    private val preferences = PrivateLibraryPreferences(store)
    private val hasher = PrivatePasswordHasher(iterations = 10)
    private val lock = newLock()

    private fun newLock() = PrivateLibraryLock(preferences, hasher, now = { time }, elapsedRealtime = { elapsed })

    @Test
    fun `Creating a password unlocks and a restart locks again`() {
        lock.hasPassword() shouldBe false
        lock.createPassword("secret") shouldBe true
        lock.isUnlocked.value shouldBe true

        val afterRestart = newLock()
        afterRestart.hasPassword() shouldBe true
        afterRestart.isUnlocked.value shouldBe false
    }

    @Test
    fun `Private mode needs the open tab and the password, and every lock goes back to Main`() {
        lock.setTabOpen(true)
        lock.isInPrivateMode() shouldBe false
        lock.createPassword("secret")
        lock.isInPrivateMode() shouldBe true

        lock.setTabOpen(false)
        lock.isInPrivateMode() shouldBe false
        lock.isUnlocked.value shouldBe true

        lock.setTabOpen(true)
        lock.onAppClosed()
        lock.onAppOpened()
        lock.isTabOpen.value shouldBe false
        lock.isInPrivateMode() shouldBe false
    }

    @Test
    fun `With a delay, private mode only survives a short break`() {
        preferences.lockDelayMinutes.set(1)
        lock.createPassword("secret")
        lock.setTabOpen(true)
        lock.onAppClosed()
        elapsed += 30_000
        lock.onAppOpened()
        lock.isInPrivateMode() shouldBe true

        lock.onAppClosed()
        elapsed += 60_000
        lock.onAppOpened()
        lock.isInPrivateMode() shouldBe false
        lock.isTabOpen.value shouldBe false
    }

    @Test
    fun `Only the right password unlocks`() {
        lock.createPassword("secret")
        lock.lock()

        lock.unlock("Secret") shouldBe Result.WrongPassword
        lock.unlock("") shouldBe Result.WrongPassword
        lock.isUnlocked.value shouldBe false
        lock.unlock("secret") shouldBe Result.Success
        lock.isUnlocked.value shouldBe true
    }

    @Test
    fun `Nothing unlocks without a password set`() {
        lock.unlock("") shouldBe Result.WrongPassword
        lock.unlock("anything") shouldBe Result.WrongPassword
        preferences.useBiometrics.set(true)
        lock.unlockWithBiometrics() shouldBe false
        lock.isUnlocked.value shouldBe false
    }

    @Test
    fun `An existing password can't be replaced without the current one`() {
        lock.createPassword("secret")
        lock.createPassword("other") shouldBe false
        lock.changePassword("wrong", "other") shouldBe Result.WrongPassword
        lock.changePassword("secret", "abc") shouldBe Result.TooShort
        lock.unlock("secret") shouldBe Result.Success

        lock.changePassword("secret", "other") shouldBe Result.Success
        lock.unlock("secret") shouldBe Result.WrongPassword
        lock.unlock("other") shouldBe Result.Success
    }

    @Test
    fun `Short passwords are refused`() {
        lock.createPassword("123") shouldBe false
        lock.hasPassword() shouldBe false
    }

    @Test
    fun `Biometrics unlock only when enabled`() {
        lock.createPassword("secret")
        lock.lock()
        lock.unlockWithBiometrics() shouldBe false
        preferences.useBiometrics.set(true)
        lock.unlockWithBiometrics() shouldBe true
    }

    @Test
    fun `Wrong attempts have to wait, even after a restart`() {
        lock.createPassword("secret")
        lock.lock()
        repeat(5) { lock.unlock("wrong") shouldBe Result.WrongPassword }

        lock.unlock("secret") shouldBe Result.TooManyAttempts(30_000)
        newLock().unlock("secret") shouldBe Result.TooManyAttempts(30_000)
        time += 29_999
        lock.unlock("secret") shouldBe Result.TooManyAttempts(1)
        time += 1
        lock.unlock("wrong") shouldBe Result.WrongPassword
        lock.unlock("secret") shouldBe Result.TooManyAttempts(60_000)

        // Moving the clock back doesn't skip the wait
        time -= 500_000
        lock.unlock("secret") shouldBe Result.TooManyAttempts(60_000)
        time += 560_000
        lock.unlock("secret") shouldBe Result.Success
        lock.unlock("wrong") shouldBe Result.WrongPassword
    }

    @Test
    fun `Closing the app during the password check keeps it locked`() {
        lock.createPassword("secret")
        lock.lock()
        lateinit var slowLock: PrivateLibraryLock
        // The password check reads the clock, which stands in for the app closing in the middle of it
        slowLock = PrivateLibraryLock(
            preferences,
            hasher,
            now = { slowLock.lock().let { time } },
            elapsedRealtime = { elapsed },
        )
        preferences.failedAttempts.set(5)

        slowLock.unlock("secret") shouldBe Result.Success
        slowLock.isUnlocked.value shouldBe false
    }

    @Test
    fun `Leaving the app locks at once without a delay`() {
        lock.createPassword("secret")
        lock.onAppClosed()
        lock.isUnlocked.value shouldBe false
        lock.unlock("secret")
        lock.onAppOpened()
        lock.isUnlocked.value shouldBe false
    }

    @Test
    fun `A delay keeps it unlocked for short breaks only`() {
        preferences.lockDelayMinutes.set(5)
        lock.createPassword("secret")
        lock.onAppOpened()
        lock.isUnlocked.value shouldBe true

        lock.onAppClosed()
        elapsed += 5 * 60_000 - 1
        // Moving the clock doesn't matter
        time -= 1_000_000
        lock.onAppOpened()
        lock.isUnlocked.value shouldBe true

        lock.onAppClosed()
        elapsed += 5 * 60_000
        lock.onAppOpened()
        lock.isUnlocked.value shouldBe false
    }

    @Test
    fun `The password isn't stored as text and stays out of backups`() {
        lock.createPassword("secret")
        preferences.passwordHash.get().contains("secret") shouldBe false
        Preference.isAppState(preferences.passwordHash.key()) shouldBe true
        Preference.isAppState(preferences.entries.key()) shouldBe false
        Preference.isPrivate(preferences.entries.key()) shouldBe false
        hasher.hash("secret") shouldNotBe hasher.hash("secret")
    }

    @Test
    fun `The decoy password opens the tab but not the private library`() {
        lock.createPassword("secret")
        lock.setTabOpen(true)
        lock.setDecoyPassword("decoy") shouldBe Result.Success
        lock.lock()
        lock.setTabOpen(true)

        lock.unlock("decoy") shouldBe Result.Success
        lock.isTabUnlocked.value shouldBe true
        lock.isDecoyUnlocked.value shouldBe true
        lock.isUnlocked.value shouldBe false
        lock.isInPrivateMode() shouldBe false

        lock.lock()
        lock.isTabUnlocked.value shouldBe false
        lock.isDecoyUnlocked.value shouldBe false

        lock.unlock("secret") shouldBe Result.Success
        lock.isUnlocked.value shouldBe true
        lock.isDecoyUnlocked.value shouldBe false
    }

    @Test
    fun `The decoy password can only be managed from the real private library`() {
        lock.createPassword("secret")
        lock.lock()
        lock.setDecoyPassword("decoy") shouldBe Result.WrongPassword
        lock.unlock("secret")
        lock.setDecoyPassword("secret") shouldBe Result.AlreadyUsed
        lock.setDecoyPassword("abc") shouldBe Result.TooShort
        lock.setDecoyPassword("decoy") shouldBe Result.Success
        lock.changePassword("secret", "decoy") shouldBe Result.AlreadyUsed

        lock.lock()
        lock.unlock("decoy")
        lock.removeDecoyPassword()
        lock.hasDecoyPassword() shouldBe true

        lock.unlock("secret")
        lock.removeDecoyPassword()
        lock.lock()
        lock.unlock("decoy") shouldBe Result.WrongPassword
    }

    @Test
    fun `The decoy password doesn't give more guesses at the real one`() {
        lock.createPassword("secret")
        lock.setDecoyPassword("decoy")
        lock.lock()
        repeat(4) { lock.unlock("wrong") }
        lock.unlock("decoy") shouldBe Result.Success
        lock.unlock("wrong") shouldBe Result.WrongPassword
        lock.unlock("wrong") shouldBe Result.TooManyAttempts(30_000)
        lock.unlock("decoy") shouldBe Result.TooManyAttempts(30_000)
    }

    @Test
    fun `Changing the password in the decoy only changes the decoy one, and counts as a guess`() {
        lock.createPassword("secret")
        lock.setDecoyPassword("decoy")
        lock.lock()
        lock.unlock("decoy")
        lock.changePassword("wrong", "guess1") shouldBe Result.WrongPassword
        lock.changePassword("decoy", "guess1") shouldBe Result.Success
        lock.lock()
        lock.unlock("decoy") shouldBe Result.WrongPassword
        lock.unlock("guess1") shouldBe Result.Success
        lock.isUnlocked.value shouldBe false
        repeat(2) { lock.changePassword("guess1", "guess1") shouldBe Result.Success }
        lock.changePassword("guess1", "guess2") shouldBe Result.TooManyAttempts(30_000)

        time += 30_000
        lock.unlock("secret") shouldBe Result.Success
        lock.isUnlocked.value shouldBe true
    }

    @Test
    fun `Tells about wrong passwords, but not about typos right before unlocking`() = runTest {
        lock.createPassword("secret")
        lock.lock()
        lock.unlock("guess1")
        val firstTime = time
        time += 1000
        lock.unlock("guess2")
        time += 10 * 60_000
        lock.unlock("secrte")
        time += 5000
        lock.unlock("secret") shouldBe Result.Success
        lock.wrongAttempts.first() shouldBe listOf(firstTime, firstTime + 1000)

        // They stay until the user has seen them
        lock.lock()
        lock.dismissWrongAttempts()
        lock.unlock("secret")
        lock.wrongAttempts.first() shouldBe listOf(firstTime, firstTime + 1000)
        lock.dismissWrongAttempts()
        lock.wrongAttempts.first() shouldBe emptyList()
    }

    @Test
    fun `The decoy keeps the wrong attempts, and a wrong current password isn't one`() = runTest {
        lock.createPassword("secret")
        lock.setDecoyPassword("decoy")
        lock.changePassword("wrong", "secret2") shouldBe Result.WrongPassword
        lock.wrongAttempts.first() shouldBe emptyList()

        lock.lock()
        lock.unlock("guess1")
        lock.unlock("decoy") shouldBe Result.Success
        lock.dismissWrongAttempts()
        lock.wrongAttempts.first() shouldBe listOf(time)
        Preference.isAppState(preferences.wrongAttempts.key()) shouldBe true
    }

    @Test
    fun `The decoy password stays out of backups`() {
        Preference.isAppState(preferences.decoyPasswordHash.key()) shouldBe true
    }

    @Test
    fun `Damaged hashes never match`() {
        listOf("", "x", "10:a:b:c", "ten:AAAA:AAAA", "10:!!:AAAA", "0:AAAA:AAAA").forEach {
            hasher.verify("secret", it) shouldBe false
        }
    }
}
