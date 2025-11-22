package com.example.data.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

object SecurityManager {

    private const val AES_GCM_ALGO = "AES/GCM/NoPadding"
    private const val GCM_TAG_LENGTH = 128
    private const val GCM_IV_LENGTH = 12

    private const val BASE64_ALPHABET =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

    private val base64DecodeTable = IntArray(256) { -1 }.apply {
        BASE64_ALPHABET.forEachIndexed { index, c -> this[c.code] = index }
    }

    private fun encodeBase64(bytes: ByteArray): String {
        val sb = StringBuilder(((bytes.size + 2) / 3) * 4)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val b1 = if (i + 1 < bytes.size) bytes[i + 1].toInt() and 0xFF else 0
            val b2 = if (i + 2 < bytes.size) bytes[i + 2].toInt() and 0xFF else 0

            val triple = (b0 shl 16) or (b1 shl 8) or b2
            sb.append(BASE64_ALPHABET[(triple ushr 18) and 0x3F])
            sb.append(BASE64_ALPHABET[(triple ushr 12) and 0x3F])
            sb.append(if (i + 1 < bytes.size) BASE64_ALPHABET[(triple ushr 6) and 0x3F] else '=')
            sb.append(if (i + 2 < bytes.size) BASE64_ALPHABET[triple and 0x3F] else '=')
            i += 3
        }
        return sb.toString()
    }

    private fun decodeBase64(input: String): ByteArray {
        val clean = input.filter { !it.isWhitespace() }
        if (clean.isEmpty()) return ByteArray(0)
        require(clean.length % 4 == 0) { "Invalid Base64 length" }

        val padding = when {
            clean.endsWith("==") -> 2
            clean.endsWith("=") -> 1
            else -> 0
        }
        val outLen = (clean.length / 4) * 3 - padding
        val out = ByteArray(outLen)
        var outIndex = 0
        var i = 0
        while (i < clean.length) {
            val c0 = base64DecodeTable[clean[i].code]
            val c1 = base64DecodeTable[clean[i + 1].code]
            val c2 = if (clean[i + 2] == '=') 0 else base64DecodeTable[clean[i + 2].code]
            val c3 = if (clean[i + 3] == '=') 0 else base64DecodeTable[clean[i + 3].code]
            require(c0 >= 0 && c1 >= 0 && c2 >= 0 && c3 >= 0) { "Invalid Base64 character" }

            val triple = (c0 shl 18) or (c1 shl 12) or (c2 shl 6) or c3
            if (outIndex < outLen) out[outIndex++] = ((triple ushr 16) and 0xFF).toByte()
            if (outIndex < outLen) out[outIndex++] = ((triple ushr 8) and 0xFF).toByte()
            if (outIndex < outLen) out[outIndex++] = (triple and 0xFF).toByte()
            i += 4
        }
        return out
    }

    fun hashPin(pin: String): String {
        val salt = "NutritionScanner_PIN_Salt_v1"
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest((salt + pin).toByteArray(Charsets.UTF_8))
        return encodeBase64(hash)
    }

    fun verifyPin(pin: String, storedHash: String?): Boolean {
        if (storedHash.isNullOrBlank()) return true
        return hashPin(pin) == storedHash
    }

    private fun deriveKey(secret: String): SecretKey {
        val salt = "NutritionScanner_Vault_Salt_v1"
        val sha = MessageDigest.getInstance("SHA-256")
        val keyBytes = sha.digest((salt + secret).toByteArray(Charsets.UTF_8))
        return SecretKeySpec(keyBytes, "AES")
    }

    fun encryptData(plainText: String, secretKeyPass: String = "ai-nutrition-scanner-secure-key"): String {
        val key = deriveKey(secretKeyPass)
        val iv = ByteArray(GCM_IV_LENGTH)
        SecureRandom().nextBytes(iv)

        val cipher = Cipher.getInstance(AES_GCM_ALGO)
        val spec = GCMParameterSpec(GCM_TAG_LENGTH, iv)
        cipher.init(Cipher.ENCRYPT_MODE, key, spec)

        val cipherText = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + cipherText.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(cipherText, 0, combined, iv.size, cipherText.size)

        return encodeBase64(combined)
    }

    fun decryptData(encryptedBase64: String, secretKeyPass: String = "ai-nutrition-scanner-secure-key"): String? {
        return try {
            val combined = decodeBase64(encryptedBase64)
            if (combined.size < GCM_IV_LENGTH) return null

            val iv = ByteArray(GCM_IV_LENGTH)
            System.arraycopy(combined, 0, iv, 0, GCM_IV_LENGTH)
            val cipherTextSize = combined.size - GCM_IV_LENGTH
            val cipherText = ByteArray(cipherTextSize)
            System.arraycopy(combined, GCM_IV_LENGTH, cipherText, 0, cipherTextSize)

            val key = deriveKey(secretKeyPass)
            val cipher = Cipher.getInstance(AES_GCM_ALGO)
            val spec = GCMParameterSpec(GCM_TAG_LENGTH, iv)
            cipher.init(Cipher.DECRYPT_MODE, key, spec)

            val decryptedBytes = cipher.doFinal(cipherText)
            String(decryptedBytes, Charsets.UTF_8)
        } catch (e: Exception) {
            null
        }
    }
}
