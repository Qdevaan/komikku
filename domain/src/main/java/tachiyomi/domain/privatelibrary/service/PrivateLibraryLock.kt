package tachiyomi.domain.privatelibrary.service

import android.os.SystemClock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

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

    private val _isDecoyUnlocked = MutableStateFlow(false)

    /** Whether the decoy password was used. [isUnlocked] stays false then, so nothing private can show up. */
    val isDecoyUnlocked: StateFlow<Boolean> = _isDecoyUnlocked.asStateFlow()

    private val _isTabUnlocked = MutableStateFlow(false)

    /**
     * Whether to show the Private tab instead of asking for the password, with either password. Only for the looks: use
     * [isUnlocked] to decide whether to show a private entry.
     */
    val isTabUnlocked: StateFlow<Boolean> = _isTabUnlocked.asStateFlow()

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

    /** Like [isPrivateMode], but the decoy looks the same. */
    val looksPrivate: Flow<Boolean> = combine(isTabOpen, isTabUnlocked) { isTabOpen, isTabUnlocked ->
        isTabOpen && isTabUnlocked
    }
        .distinctUntilChanged()

    /** Times of wrong passwords, oldest first. Only show them while the real private library is unlocked. */
    val wrongAttempts: Flow<List<Long>> = preferences.wrongAttempts.changes().map(::parseTimes)

    /** When the app was closed, or null while it's open. */
    private var closedAt: Long? = null

    val lockDelayMillis: Long
        get() = preferences.lockDelayMinutes.get().coerceAtLeast(0) * 60_000L

    fun hasPassword(): Boolean = preferences.passwordHash.get().isNotEmpty()

    fun hasDecoyPassword(): Boolean = preferences.decoyPasswordHash.get().isNotEmpty()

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
        if (isDecoyUnlocked.value) return changeDecoyPassword(currentPassword, newPassword)
        if (isDecoy(newPassword)) return Result.AlreadyUsed
        val result = check(currentPassword)
        if (result == Result.Success) preferences.passwordHash.set(hasher.hash(newPassword))
        return result
    }

    /**
     * Opens the private library, or the empty decoy if [password] is the decoy one. The result doesn't tell which.
     */
    fun unlock(password: String): Result {
        val startCount = currentLockCount()
        // Checked every time, so the time it takes doesn't tell the passwords apart
        val isDecoy = isDecoy(password)
        val result = check(password, countFailure = !isDecoy)
        return when {
            result == Result.Success -> {
                openIfNotLockedSince(startCount)
                result
            }
            isDecoy && result == Result.WrongPassword -> {
                // Keeps the failed attempts, or the decoy could be used to go on guessing the real password
                openIfNotLockedSince(startCount, isDecoy = true)
                Result.Success
            }
            else -> result
        }
    }

    /**
     * Sets a second password that opens an empty Private tab. Only while the real one is unlocked.
     */
    fun setDecoyPassword(password: String): Result {
        if (password.length < MIN_PASSWORD_LENGTH) return Result.TooShort
        if (!isUnlocked.value) return Result.WrongPassword
        if (hasher.verify(password, preferences.passwordHash.get())) return Result.AlreadyUsed
        preferences.decoyPasswordHash.set(hasher.hash(password))
        return Result.Success
    }

    fun removeDecoyPassword() {
        if (isUnlocked.value) preferences.decoyPasswordHash.delete()
    }

    /** Someone who only knows the decoy password shouldn't notice that there is another one. */
    private fun changeDecoyPassword(currentPassword: String, newPassword: String): Result {
        val waitMillis = remainingWaitMillis()
        if (waitMillis > 0) return Result.TooManyAttempts(waitMillis)
        // Counts even if it's right: a guess at the real password could be set here and then tried for free
        countFailedAttempt()
        if (!isDecoy(currentPassword)) return Result.WrongPassword
        preferences.decoyPasswordHash.set(hasher.hash(newPassword))
        return Result.Success
    }

    private fun isDecoy(password: String): Boolean {
        return hasDecoyPassword() && hasher.verify(password, preferences.decoyPasswordHash.get())
    }

    /**
     * Call this only after the system has confirmed the user's fingerprint or face.
     */
    fun unlockWithBiometrics(): Boolean {
        if (!hasPassword() || !preferences.useBiometrics.get()) return false
        synchronized(this) { open(isDecoy = false) }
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
            _isDecoyUnlocked.value = false
            _isTabUnlocked.value = false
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

    private fun check(password: String, countFailure: Boolean = true): Result {
        val waitMillis = remainingWaitMillis()
        if (waitMillis > 0) return Result.TooManyAttempts(waitMillis)

        if (hasher.verify(password, preferences.passwordHash.get())) {
            preferences.failedAttempts.delete()
            preferences.lastFailedAttempt.delete()
            return Result.Success
        }
        if (countFailure) countFailedAttempt()
        return Result.WrongPassword
    }

    private fun countFailedAttempt() {
        synchronized(this) {
            preferences.failedAttempts.set(preferences.failedAttempts.get() + 1)
            preferences.lastFailedAttempt.set(now())
            // Somebody who already sees everything isn't guessing
            if (!isUnlocked.value) {
                val times = parseTimes(preferences.wrongAttempts.get()) + now()
                preferences.wrongAttempts.set(times.takeLast(MAX_WRONG_ATTEMPTS).joinToString(","))
            }
        }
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

    private fun openIfNotLockedSince(startCount: Int, isDecoy: Boolean = false) {
        synchronized(this) {
            if (lockCount.value == startCount) open(isDecoy)
        }
    }

    /** Forgets the wrong attempts, after the user was told about them. */
    fun dismissWrongAttempts() {
        if (isUnlocked.value) preferences.wrongAttempts.delete()
    }

    private fun parseTimes(times: String): List<Long> = times.split(",").mapNotNull(String::toLongOrNull)

    private fun open(isDecoy: Boolean) {
        if (!isDecoy) {
            // Right before the right password, so these are typos of the user
            val times = parseTimes(preferences.wrongAttempts.get()).filter { now() - it > TYPO_MILLIS }
            preferences.wrongAttempts.set(times.joinToString(","))
        }
        _isUnlocked.value = !isDecoy
        _isDecoyUnlocked.value = isDecoy
        _isTabUnlocked.value = true
    }

    sealed interface Result {
        data object Success : Result
        data object WrongPassword : Result
        data object TooShort : Result

        /** The real and the decoy password have to be different. */
        data object AlreadyUsed : Result
        data class TooManyAttempts(val waitMillis: Long) : Result
    }

    companion object {
        private const val MAX_WRONG_ATTEMPTS = 100
        private const val TYPO_MILLIS = 2 * 60_000L
        const val MIN_PASSWORD_LENGTH = 4
        private const val FREE_ATTEMPTS = 5
        private const val FIRST_WAIT_MILLIS = 30_000L
        private const val MAX_WAIT_MILLIS = 15 * 60_000L
    }
}
