package tachiyomi.domain.privatelibrary.service

import android.os.SystemClock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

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
    /** Unlike [now], this can't be changed in the phone's settings. */
    private val elapsedRealtime: () -> Long = SystemClock::elapsedRealtime,
) {
    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _lockCount = MutableStateFlow(0)

    /**
     * Counts the calls to [lock], so a password check that was running when the app closed can't unlock it, and
     * anything allowed until the next lock ends even if it was locked already.
     */
    val lockCount: StateFlow<Int> = _lockCount.asStateFlow()

    private val _isTabOpen = MutableStateFlow(false)

    /** Whether the Private tab is chosen, in the library and the history alike. Every [lock] goes back to Main. */
    val isTabOpen: StateFlow<Boolean> = _isTabOpen.asStateFlow()

    /** In private mode, titles that are new to the user become private when they're added or read. */
    val isPrivateMode: Flow<Boolean> = combine(isTabOpen, isUnlocked) { isTabOpen, isUnlocked ->
        isTabOpen && isUnlocked
    }
        .distinctUntilChanged()

    /** When the app was closed, or null while it's open. */
    private var closedAt: Long? = null

    val lockDelayMillis: Long
        get() = preferences.lockDelayMinutes.get().coerceAtLeast(0) * 60_000L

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

    fun setTabOpen(isOpen: Boolean) {
        _isTabOpen.value = isOpen
    }

    fun isInPrivateMode(): Boolean = isTabOpen.value && isUnlocked.value

    fun lock() {
        synchronized(this) {
            _isTabOpen.value = false
            _isUnlocked.value = false
            _lockCount.value++
        }
    }

    /** Locks right away, or remembers the time if there's a delay. Call [onAppOpened] when the app is back. */
    fun onAppClosed() {
        synchronized(this) {
            closedAt = elapsedRealtime()
            if (lockDelayMillis == 0L) lock()
        }
    }

    fun onAppOpened() {
        synchronized(this) {
            val closedFor = closedAt?.let { elapsedRealtime() - it } ?: return
            closedAt = null
            if (closedFor >= lockDelayMillis) lock()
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

    private fun currentLockCount(): Int = lockCount.value

    private fun openIfNotLockedSince(startCount: Int) {
        synchronized(this) {
            if (lockCount.value == startCount) _isUnlocked.value = true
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
