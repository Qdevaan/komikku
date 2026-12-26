package tachiyomi.domain.backup.service

import tachiyomi.core.common.preference.Preference
import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Encrypts backup files with a password (PBKDF2 and AES-256-GCM).
 *
 * The app keeps the key and not the password, so it can make automatic backups. The key never leaves the phone: it's
 * saved as app state, which isn't part of backups.
 *
 * File layout: [MAGIC], iterations (4 bytes), salt, nonce, encrypted data.
 */
class BackupEncryption(
    private val keyPreference: Preference<String>,
    private val iterations: Int = DEFAULT_ITERATIONS,
) {
    constructor(preferences: BackupPreferences, iterations: Int = DEFAULT_ITERATIONS) :
        this(preferences.backupKey, iterations)

    /** Keys of files that the user entered the password for, by salt. */
    private val openedKeys = ConcurrentHashMap<String, Key>()

    fun isEnabled(): Boolean = getKey() != null

    /** Slow on purpose, don't call this from the main thread. */
    fun setPassword(password: String) {
        val salt = randomBytes(SALT_BYTES)
        keyPreference.set(Key(iterations, salt, derive(password, salt, iterations)).serialize())
    }

    /**
     * @return False if [currentPassword] is wrong.
     */
    fun turnOff(currentPassword: String): Boolean {
        val key = getKey() ?: return true
        val isRight = MessageDigest.isEqual(key.bytes, derive(currentPassword, key.salt, key.iterations))
        if (isRight) keyPreference.delete()
        return isRight
    }

    /** Returns [data] as it is if encryption is turned off. */
    fun encryptIfEnabled(data: ByteArray): ByteArray {
        val key = getKey() ?: return data
        val nonce = randomBytes(NONCE_BYTES)
        val header = ByteBuffer.allocate(HEADER_BYTES)
            .put(MAGIC)
            .putInt(key.iterations)
            .put(key.salt)
            .put(nonce)
            .array()
        return header + cipher(Cipher.ENCRYPT_MODE, key, nonce, header).doFinal(data)
    }

    /**
     * @throws PasswordRequiredException if the file was made with a password that isn't known. Call [open] first.
     */
    fun decrypt(file: ByteArray): ByteArray {
        val header = Header.parse(file) ?: throw GeneralSecurityException("Not an encrypted backup")
        val key = openedKeys[header.salt.encode()]
            ?: getKey()?.takeIf { it.salt.contentEquals(header.salt) }
            ?: throw PasswordRequiredException()
        return decrypt(file, header, key)
    }

    /**
     * Remembers the key of [file] until the app closes. Slow on purpose, don't call this from the main thread.
     *
     * @return False if [password] is wrong or the file is damaged.
     */
    fun open(file: ByteArray, password: String): Boolean {
        val key = findKey(file, password) ?: return false
        openedKeys[key.salt.encode()] = key
        return true
    }

    /**
     * From now on uses the same key as [file], so this phone and the one that made it can read each other's files.
     * Slow on purpose, don't call this from the main thread.
     *
     * @return False if [password] is wrong or the file is damaged.
     */
    fun join(file: ByteArray, password: String): Boolean {
        val key = findKey(file, password) ?: return false
        keyPreference.set(key.serialize())
        return true
    }

    private fun findKey(file: ByteArray, password: String): Key? {
        val header = Header.parse(file) ?: return null
        val key = Key(header.iterations, header.salt, derive(password, header.salt, header.iterations))
        return try {
            decrypt(file, header, key)
            key
        } catch (_: GeneralSecurityException) {
            null
        }
    }

    private fun decrypt(file: ByteArray, header: Header, key: Key): ByteArray {
        val headerBytes = file.copyOf(HEADER_BYTES)
        return cipher(Cipher.DECRYPT_MODE, key, header.nonce, headerBytes)
            .doFinal(file, HEADER_BYTES, file.size - HEADER_BYTES)
    }

    private fun cipher(mode: Int, key: Key, nonce: ByteArray, header: ByteArray): Cipher {
        return Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(key.bytes, "AES"), GCMParameterSpec(TAG_BITS, nonce))
            updateAAD(header)
        }
    }

    private fun getKey(): Key? = Key.parse(keyPreference.get())

    class PasswordRequiredException : GeneralSecurityException("This backup needs its password")

    private class Key(val iterations: Int, val salt: ByteArray, val bytes: ByteArray) {
        fun serialize(): String = "$iterations:${salt.encode()}:${bytes.encode()}"

        companion object {
            fun parse(value: String): Key? {
                val parts = value.split(":")
                if (parts.size != 3) return null
                return Key(parts[0].toIntOrNull() ?: return null, parts[1].decode(), parts[2].decode())
            }
        }
    }

    private class Header(val iterations: Int, val salt: ByteArray, val nonce: ByteArray) {
        companion object {
            fun parse(file: ByteArray): Header? {
                if (file.size <= HEADER_BYTES || !isEncrypted(file)) return null
                val buffer = ByteBuffer.wrap(file, MAGIC.size, HEADER_BYTES - MAGIC.size)
                val iterations = buffer.getInt()
                // A damaged file shouldn't keep the phone busy for hours
                if (iterations !in 1..MAX_ITERATIONS) return null
                val salt = ByteArray(SALT_BYTES).also(buffer::get)
                val nonce = ByteArray(NONCE_BYTES).also(buffer::get)
                return Header(iterations, salt, nonce)
            }
        }
    }

    companion object {
        const val MIN_PASSWORD_LENGTH = 8

        private val MAGIC = "KMKBAK01".toByteArray(Charsets.US_ASCII)
        private const val SALT_BYTES = 16
        private const val NONCE_BYTES = 12
        private const val TAG_BITS = 128
        private const val KEY_BITS = 256
        private const val DEFAULT_ITERATIONS = 600_000
        private const val MAX_ITERATIONS = 10_000_000
        private val HEADER_BYTES = MAGIC.size + Int.SIZE_BYTES + SALT_BYTES + NONCE_BYTES

        /** @param start The first bytes of a file. */
        fun isEncrypted(start: ByteArray): Boolean {
            return start.size >= MAGIC.size && MAGIC.indices.all { start[it] == MAGIC[it] }
        }

        private fun derive(password: String, salt: ByteArray, iterations: Int): ByteArray {
            val spec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_BITS)
            return try {
                SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            } finally {
                spec.clearPassword()
            }
        }

        private fun randomBytes(size: Int) = ByteArray(size).also(SecureRandom()::nextBytes)

        private fun ByteArray.encode(): String = Base64.getEncoder().encodeToString(this)

        private fun String.decode(): ByteArray = Base64.getDecoder().decode(this)
    }
}
