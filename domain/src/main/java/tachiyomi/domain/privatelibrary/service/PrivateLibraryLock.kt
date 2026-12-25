package tachiyomi.domain.privatelibrary.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Password and lock state of the private library. It's always locked when the app starts.
 *
 * Checking a password is slow on purpose, so [unlock], [createPassword] and [changePassword] mustn't be called from the
 * main thread.
 */
class PrivateLibraryLock(
    private val preferences: PrivateLibraryPreferences,
    private val hasher: PrivatePasswordHasher = PrivatePasswordHasher(),
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    /** Counts the calls to [lock], so a password check that was running when the app closed can't unlock it. */
    private var lockCount = 0

    fun hasPassword(): Boolean = preferences.passwordHash.get().isNotEmpty()

    /**
     * Sets the first password and unlocks. Does nothing if there is a password already.
     */
    fun createPassword(password: String): Boolean {
        if (password.length < MIN_PASSWORD_LENGTH) return false
        val startCount = currentLockCount()
        val hash = hasher.hash(password)
        synchronized(this) {
            if (hasPassword()) return false
            preferences.passwordHash.set(hash)
        }
        openIfNotLockedSince(startCount)
        return true
    }

    fun changePassword(currentPassword: String, newPassword: String): Result {
        if (newPassword.length < MIN_PASSWORD_LENGTH) return Result.TooShort
        val result = check(currentPassword)
        if (result == Result.Success) preferences.passwordHash.set(hasher.hash(newPassword))
        return result
    }

    fun unlock(password: String): Result {
        val startCount = currentLockCount()
        val result = check(password)
        if (result == Result.Success) openIfNotLockedSince(startCount)
        return result
    }

    /**
     * Call this only after the system has confirmed the user's fingerprint or face.
     */
    fun unlockWithBiometrics(): Boolean {
        if (!hasPassword() || !preferences.useBiometrics.get()) return false
        _isUnlocked.value = true
        return true
    }

    fun lock() {
        synchronized(this) {
            lockCount++
            _isUnlocked.value = false
        }
    }

    private fun check(password: String): Result {
        val waitMillis = remainingWaitMillis()
        if (waitMillis > 0) return Result.TooManyAttempts(waitMillis)

        if (hasher.verify(password, preferences.passwordHash.get())) {
            preferences.failedAttempts.delete()
            preferences.lastFailedAttempt.delete()
            return Result.Success
        }
        synchronized(this) {
            preferences.failedAttempts.set(preferences.failedAttempts.get() + 1)
            preferences.lastFailedAttempt.set(now())
        }
        return Result.WrongPassword
    }

    /**
     * After [FREE_ATTEMPTS] wrong passwords, every further attempt has to wait. The wait doubles up to [MAX_WAIT_MILLIS].
     */
    private fun remainingWaitMillis(): Long {
        val extraAttempts = preferences.failedAttempts.get() - FREE_ATTEMPTS
        if (extraAttempts < 0) return 0
        val wait = (FIRST_WAIT_MILLIS shl extraAttempts.coerceAtMost(10)).coerceAtMost(MAX_WAIT_MILLIS)
        val elapsed = now() - preferences.lastFailedAttempt.get()
        // A negative time means the clock was moved back, so start the wait again
        return if (elapsed < 0) wait else (wait - elapsed).coerceAtLeast(0)
    }

    private fun currentLockCount(): Int = synchronized(this) { lockCount }

    private fun openIfNotLockedSince(startCount: Int) {
        synchronized(this) {
            if (lockCount == startCount) _isUnlocked.value = true
        }
    }

    sealed interface Result {
        data object Success : Result
        data object WrongPassword : Result
        data object TooShort : Result
        data class TooManyAttempts(val waitMillis: Long) : Result
    }

    companion object {
        const val MIN_PASSWORD_LENGTH = 4
        private const val FREE_ATTEMPTS = 5
        private const val FIRST_WAIT_MILLIS = 30_000L
        private const val MAX_WAIT_MILLIS = 15 * 60_000L
    }
}
