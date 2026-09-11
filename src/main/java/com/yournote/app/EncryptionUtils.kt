package com.yournote.app

import android.util.Base64
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Backup encryption.
 *
 * v2 format: password-derived key (PBKDF2-HMAC-SHA256, random salt) + AES/GCM
 * with a random IV. Nothing secret is hard-coded, so this stays meaningful even
 * if the app is open-sourced.
 *
 * Legacy format (v1, hard-coded AES/CBC key) is still accepted on import so
 * backups made by older releases keep working. It is never used for new exports.
 */
object EncryptionUtils {
    private const val PREFIX_V2 = "v2:"
    private const val PBKDF2_ITERATIONS = 100_000
    private const val SALT_SIZE = 16
    private const val GCM_TAG_BITS = 128
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    // v1 legacy constants, kept only to decrypt old backups.
    private val LEGACY_KEY = "NotesAppSecretKeyDoNotShare12345".toByteArray()
    private val LEGACY_IV = "RandomInitVector".toByteArray()

    fun isV2(cipherText: String): Boolean = cipherText.startsWith(PREFIX_V2)

    /** Encrypts [plainText] with a key derived from [password]. Format: v2:<salt>:<iv>:<ct>. */
    fun encrypt(plainText: String, password: String): String {
        val salt = ByteArray(SALT_SIZE).also { SecureRandom().nextBytes(it) }
        val key = deriveKey(password, salt)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val ct = cipher.doFinal(plainText.toByteArray())
        return PREFIX_V2 +
            Base64.encodeToString(salt, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(ct, Base64.NO_WRAP)
    }

    /** Decrypts a v2 payload. Returns null when the password is wrong or the data is corrupt. */
    fun decrypt(cipherText: String, password: String): String? {
        if (!cipherText.startsWith(PREFIX_V2)) return null
        val parts = cipherText.removePrefix(PREFIX_V2).split(":")
        if (parts.size != 3) return null
        return try {
            val salt = Base64.decode(parts[0], Base64.NO_WRAP)
            val iv = Base64.decode(parts[1], Base64.NO_WRAP)
            val ct = Base64.decode(parts[2], Base64.NO_WRAP)
            val key = deriveKey(password, salt)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ct))
        } catch (e: Exception) {
            null
        }
    }

    /** Decrypts a legacy v1 backup (hard-coded AES/CBC key). Throws on corrupt input. */
    fun decryptLegacy(encryptedText: String): String {
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        val keySpec = SecretKeySpec(LEGACY_KEY, "AES")
        val ivSpec = IvParameterSpec(LEGACY_IV)
        cipher.init(Cipher.DECRYPT_MODE, keySpec, ivSpec)
        val decodedBytes = Base64.decode(encryptedText, Base64.DEFAULT)
        val decryptedBytes = cipher.doFinal(decodedBytes)
        return String(decryptedBytes)
    }

    private fun deriveKey(password: String, salt: ByteArray): SecretKey {
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
    }
}
