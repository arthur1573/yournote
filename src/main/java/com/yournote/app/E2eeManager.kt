package com.yournote.app

import android.content.Context
import android.util.Base64
import java.io.File
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * End-to-end encryption for note content.
 *
 * Key model:
 *  - A random 256-bit data key (DEK) encrypts all note text and image files
 *    (AES-256-GCM).
 *  - The DEK is wrapped (AES-GCM) with a key derived from the user's master
 *    password via PBKDF2-HMAC-SHA256 (120k iterations, random salt). The
 *    wrapped DEK + salt are stored locally; nothing recoverable is kept.
 *  - The DEK lives in memory only while the app is unlocked. Forgetting the
 *    password means the data is unrecoverable — by design.
 *
 * Text format: "e1:<b64 iv>:<b64 ct+tag>". Plain text (encryption disabled)
 * is stored unchanged, so enabling E2EE is fully optional and reversible.
 * Image files are stored as 12-byte IV + AES-GCM cipher stream (+16B tag).
 */
object E2eeManager {

    private const val PREFS = "e2ee_prefs"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_SALT = "salt"
    private const val KEY_WRAPPED = "wrapped"

    private const val PBKDF2_ITERATIONS = 120_000
    private const val SALT_BYTES = 16
    private const val DEK_BYTES = 32
    private const val GCM_TAG_BITS = 128
    private const val IV_BYTES = 12
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val FIELD_PREFIX = "e1:"
    private const val IMAGE_HEADER = "e2i:" // magic marker for encrypted image files

    private val dekLock = Any()
    private var dek: SecretKey? = null

    // ─── State ─────────────────────────────────────────────────────────

    fun isEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ENABLED, false)

    fun isUnlocked(): Boolean = synchronized(dekLock) { dek != null }

    fun isLocked(context: Context): Boolean =
        isEnabled(context) && !isUnlocked()

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ─── Setup / unlock ────────────────────────────────────────────────

    /** Enables E2EE with a new master [password]; stores the wrapped DEK. */
    fun enable(context: Context, password: String) {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val rawDek = ByteArray(DEK_BYTES).also { SecureRandom().nextBytes(it) }
        val wrapped = wrap(deriveKek(password, salt), rawDek)
        prefs(context).edit()
            .putBoolean(KEY_ENABLED, true)
            .putString(KEY_SALT, b64(salt))
            .putString(KEY_WRAPPED, wrapped)
            .apply()
        synchronized(dekLock) { dek = SecretKeySpec(rawDek, "AES") }
    }

    /** Returns true when [password] is correct and the DEK is now in memory. */
    fun unlock(context: Context, password: String): Boolean {
        val salt = b64decode(prefs(context).getString(KEY_SALT, "") ?: "")
        val wrapped = prefs(context).getString(KEY_WRAPPED, "") ?: ""
        if (salt.isEmpty() || wrapped.isEmpty()) return false
        val raw = unwrap(deriveKek(password, salt), wrapped) ?: return false
        synchronized(dekLock) { dek = SecretKeySpec(raw, "AES") }
        return true
    }

    fun lock(context: Context) {
        synchronized(dekLock) { dek = null }
    }

    /** Changes the master password (old password must be correct). */
    fun changePassword(context: Context, oldPassword: String, newPassword: String): Boolean {
        val salt = b64decode(prefs(context).getString(KEY_SALT, "") ?: "")
        val wrapped = prefs(context).getString(KEY_WRAPPED, "") ?: ""
        if (salt.isEmpty() || wrapped.isEmpty()) return false
        val raw = unwrap(deriveKek(oldPassword, salt), wrapped) ?: return false
        val newSalt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        prefs(context).edit()
            .putString(KEY_SALT, b64(newSalt))
            .putString(KEY_WRAPPED, wrap(deriveKek(newPassword, newSalt), raw))
            .apply()
        return true
    }

    /** Disables E2EE after verifying the password; caller re-encrypts nothing
     *  (notes stay in their encrypted form until the user exports/decrypts). */
    fun disable(context: Context, password: String): Boolean {
        if (!unlock(context, password)) return false
        prefs(context).edit().remove(KEY_ENABLED).remove(KEY_SALT).remove(KEY_WRAPPED).apply()
        synchronized(dekLock) { dek = null }
        return true
    }

    // ─── Text ──────────────────────────────────────────────────────────

    /** Encrypts [plain]; returns plaintext unchanged when disabled/locked. */
    fun encryptText(plain: String): String {
        val key = synchronized(dekLock) { dek } ?: return plain
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
            FIELD_PREFIX + b64(cipher.iv) + ":" + b64(ct)
        }.getOrDefault(plain)
    }

    /** True when [field] is an encrypted payload ("e1:" prefix). */
    fun isEncrypted(field: String): Boolean = field.startsWith(FIELD_PREFIX)

    /** Decrypts an "e1:" field; returns the field unchanged when it is plain
     *  text, the app is locked, or the payload is corrupt. */
    fun decryptText(field: String): String {
        if (!field.startsWith(FIELD_PREFIX)) return field
        val key = synchronized(dekLock) { dek } ?: return field
        return runCatching {
            val parts = field.removePrefix(FIELD_PREFIX).split(":")
            if (parts.size != 2) return field
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE, key,
                GCMParameterSpec(GCM_TAG_BITS, b64decode(parts[0]))
            )
            String(cipher.doFinal(b64decode(parts[1])), Charsets.UTF_8)
        }.getOrDefault(field)
    }

    // ─── Image files ───────────────────────────────────────────────────

    /** Encrypts [src] into [dest] (12-byte IV header + AES-GCM stream).
     *  Returns false when locked or on failure. */
    fun encryptFile(src: File, dest: File): Boolean {
        val key = synchronized(dekLock) { dek } ?: return false
        return runCatching {
            val iv = ByteArray(IV_BYTES).also { SecureRandom().nextBytes(it) }
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            dest.outputStream().use { raw ->
                raw.write(IMAGE_HEADER.toByteArray(Charsets.UTF_8))
                raw.write(iv)
                CipherOutputStream(raw, cipher).use { cout ->
                    src.inputStream().use { input -> input.copyTo(cout) }
                }
            }
            true
        }.getOrDefault(false)
    }

    /** Decrypts an encrypted image file into [dest]. Returns false when the
     *  file is not an encrypted image, the app is locked, or it fails. */
    fun decryptFile(src: File, dest: File): Boolean {
        if (!src.exists()) return false
        val key = synchronized(dekLock) { dek } ?: return false
        return runCatching {
            src.inputStream().use { raw ->
                val header = ByteArray(4)
                if (raw.read(header) != 4 ||
                    String(header, Charsets.UTF_8) != IMAGE_HEADER
                ) return false
                val iv = ByteArray(IV_BYTES)
                if (raw.read(iv) != IV_BYTES) return false
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(
                    Cipher.DECRYPT_MODE, key,
                    GCMParameterSpec(GCM_TAG_BITS, iv)
                )
                dest.outputStream().use { out ->
                    CipherInputStream(raw, cipher).use { cin -> cin.copyTo(out) }
                }
            }
            true
        }.getOrDefault(false)
    }

    /** True when [file] looks like an encrypted image. */
    fun isEncryptedImage(file: File): Boolean {
        return runCatching {
            file.inputStream().use { raw ->
                val header = ByteArray(4)
                raw.read(header) == 4 && String(header, Charsets.UTF_8) == IMAGE_HEADER
            }
        }.getOrDefault(false)
    }

    // ─── Key helpers ───────────────────────────────────────────────────

    private fun deriveKek(password: String, salt: ByteArray): SecretKey {
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(spec)
    }

    /** b64(iv):b64(ct+tag) */
    private fun wrap(kek: SecretKey, rawDek: ByteArray): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, kek)
        val ct = cipher.doFinal(rawDek)
        return b64(cipher.iv) + ":" + b64(ct)
    }

    /** Returns the raw DEK or null when the password/key is wrong. */
    private fun unwrap(kek: SecretKey, wrapped: String): ByteArray? {
        return runCatching {
            val parts = wrapped.split(":")
            if (parts.size != 2) return null
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE, kek,
                GCMParameterSpec(GCM_TAG_BITS, b64decode(parts[0]))
            )
            cipher.doFinal(b64decode(parts[1]))
        }.getOrNull()
    }

    private fun b64(bytes: ByteArray): String =
        Base64.encodeToString(bytes, Base64.NO_WRAP)

    private fun b64decode(s: String): ByteArray =
        Base64.decode(s, Base64.NO_WRAP)
}
