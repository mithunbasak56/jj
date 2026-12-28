package com.example.data.remote

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class MrCredentialBundle(
  val passwordSalt: String,
  val passwordVerifier: String,
  val encryptedBucketKey: String,
  val bucketKey: String
)

/**
 * Pure-Kotlin / JCE cryptographic helper compatible with Android API 24+ and JVM unit tests.
 * Uses RFC 2898 PBKDF2-HMAC-SHA256 (100,000 rounds), SHA-256 verification commitment,
 * and AES-256-GCM to protect each MR's unique consumer allotment bucket key.
 */
object MrCredentialCrypto {
  private const val PBKDF2_ITERATIONS = 100_000
  private const val KEY_LENGTH_BYTES = 32
  private const val SALT_LENGTH_BYTES = 16
  private const val BUCKET_KEY_BYTES = 32
  private const val GCM_IV_LENGTH_BYTES = 12
  private const val GCM_TAG_LENGTH_BITS = 128

  private val secureRandom = SecureRandom()

  fun generateBucketKey(): String {
    val bytes = ByteArray(BUCKET_KEY_BYTES)
    secureRandom.nextBytes(bytes)
    return base64UrlEncode(bytes)
  }

  fun createCredentialBundle(
    rawPassword: String,
    existingBucketKey: String? = null
  ): MrCredentialBundle {
    val cleanPassword = rawPassword.trim()
    require(cleanPassword.length >= 4) { "Password must be at least 4 characters." }

    val saltBytes = ByteArray(SALT_LENGTH_BYTES)
    secureRandom.nextBytes(saltBytes)
    val saltB64 = base64UrlEncode(saltBytes)

    val derivedKey = pbkdf2HmacSha256(
      password = cleanPassword.toCharArray(),
      salt = saltBytes,
      iterations = PBKDF2_ITERATIONS,
      keyLenBytes = KEY_LENGTH_BYTES
    )
    val verifierHex = sha256Hex(derivedKey)
    val bucketKey = existingBucketKey?.takeIf { it.length in 32..64 } ?: generateBucketKey()
    val encryptedBucketKey = encryptAesGcm(bucketKey.toByteArray(StandardCharsets.UTF_8), derivedKey)

    return MrCredentialBundle(
      passwordSalt = saltB64,
      passwordVerifier = verifierHex,
      encryptedBucketKey = encryptedBucketKey,
      bucketKey = bucketKey
    )
  }

  fun verifyAndDecryptBucketKey(
    rawPassword: String,
    passwordSalt: String,
    expectedVerifierHex: String,
    encryptedBucketKey: String
  ): String? {
    val cleanPassword = rawPassword.trim()
    if (cleanPassword.isEmpty() || passwordSalt.isBlank() || expectedVerifierHex.isBlank() || encryptedBucketKey.isBlank()) {
      return null
    }
    return try {
      val saltBytes = base64UrlDecode(passwordSalt)
      val derivedKey = pbkdf2HmacSha256(
        password = cleanPassword.toCharArray(),
        salt = saltBytes,
        iterations = PBKDF2_ITERATIONS,
        keyLenBytes = KEY_LENGTH_BYTES
      )
      val computedVerifier = sha256Hex(derivedKey)
      val matches = MessageDigest.isEqual(
        computedVerifier.toByteArray(StandardCharsets.UTF_8),
        expectedVerifierHex.lowercase().toByteArray(StandardCharsets.UTF_8)
      )
      if (!matches) {
        null
      } else {
        val plainBytes = decryptAesGcm(encryptedBucketKey, derivedKey)
        String(plainBytes, StandardCharsets.UTF_8)
      }
    } catch (_: Exception) {
      null
    }
  }

  internal fun pbkdf2HmacSha256(
    password: CharArray,
    salt: ByteArray,
    iterations: Int = PBKDF2_ITERATIONS,
    keyLenBytes: Int = KEY_LENGTH_BYTES
  ): ByteArray {
    val passwordBytes = String(password).toByteArray(StandardCharsets.UTF_8)
    val mac = Mac.getInstance("HmacSHA256")
    mac.init(SecretKeySpec(passwordBytes, "HmacSHA256"))

    val hashLen = mac.macLength
    val blockCount = (keyLenBytes + hashLen - 1) / hashLen
    val output = ByteArray(blockCount * hashLen)
    var outOffset = 0

    for (blockIndex in 1..blockCount) {
      val intBlock = byteArrayOf(
        ((blockIndex ushr 24) and 0xFF).toByte(),
        ((blockIndex ushr 16) and 0xFF).toByte(),
        ((blockIndex ushr 8) and 0xFF).toByte(),
        (blockIndex and 0xFF).toByte()
      )
      mac.reset()
      mac.update(salt)
      mac.update(intBlock)
      var u = mac.doFinal()
      val t = u.copyOf()

      for (iter in 2..iterations) {
        mac.reset()
        u = mac.doFinal(u)
        for (i in t.indices) {
          t[i] = (t[i].toInt() xor u[i].toInt()).toByte()
        }
      }
      System.arraycopy(t, 0, output, outOffset, hashLen)
      outOffset += hashLen
    }

    return output.copyOf(keyLenBytes)
  }

  internal fun sha256Hex(bytes: ByteArray): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
    return digest.joinToString("") { "%02x".format(it) }
  }

  private fun encryptAesGcm(plaintext: ByteArray, keyBytes: ByteArray): String {
    val iv = ByteArray(GCM_IV_LENGTH_BYTES)
    secureRandom.nextBytes(iv)
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
    val ciphertext = cipher.doFinal(plaintext)
    return "${base64UrlEncode(iv)}:${base64UrlEncode(ciphertext)}"
  }

  private fun decryptAesGcm(encoded: String, keyBytes: ByteArray): ByteArray {
    val parts = encoded.split(':')
    require(parts.size == 2) { "Malformed encrypted bucket key." }
    val iv = base64UrlDecode(parts[0])
    val ciphertext = base64UrlDecode(parts[1])
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
    return cipher.doFinal(ciphertext)
  }

  private const val B64_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"

  internal fun base64UrlEncode(data: ByteArray): String {
    if (data.isEmpty()) return ""
    val sb = StringBuilder(((data.size + 2) / 3) * 4)
    var i = 0
    while (i < data.size) {
      val b0 = data[i].toInt() and 0xFF
      val b1 = if (i + 1 < data.size) data[i + 1].toInt() and 0xFF else 0
      val b2 = if (i + 2 < data.size) data[i + 2].toInt() and 0xFF else 0
      val triple = (b0 shl 16) or (b1 shl 8) or b2
      sb.append(B64_ALPHABET[(triple ushr 18) and 0x3F])
      sb.append(B64_ALPHABET[(triple ushr 12) and 0x3F])
      if (i + 1 < data.size) sb.append(B64_ALPHABET[(triple ushr 6) and 0x3F])
      if (i + 2 < data.size) sb.append(B64_ALPHABET[triple and 0x3F])
      i += 3
    }
    return sb.toString()
  }

  internal fun base64UrlDecode(input: String): ByteArray {
    val clean = input.trim().trimEnd('=')
    if (clean.isEmpty()) return ByteArray(0)
    val rev = IntArray(128) { -1 }
    for (idx in B64_ALPHABET.indices) {
      rev[B64_ALPHABET[idx].code] = idx
    }
    val outLen = (clean.length * 3) / 4
    val out = ByteArray(outLen)
    var outIdx = 0
    var i = 0
    while (i < clean.length) {
      val c0 = rev[clean[i].code]
      val c1 = if (i + 1 < clean.length) rev[clean[i + 1].code] else 0
      val c2 = if (i + 2 < clean.length) rev[clean[i + 2].code] else 0
      val c3 = if (i + 3 < clean.length) rev[clean[i + 3].code] else 0
      require(c0 >= 0 && c1 >= 0 && c2 >= 0 && c3 >= 0) { "Invalid Base64URL character" }
      val triple = (c0 shl 18) or (c1 shl 12) or (c2 shl 6) or c3
      if (outIdx < outLen) out[outIdx++] = ((triple ushr 16) and 0xFF).toByte()
      if (outIdx < outLen && i + 2 < clean.length) out[outIdx++] = ((triple ushr 8) and 0xFF).toByte()
      if (outIdx < outLen && i + 3 < clean.length) out[outIdx++] = (triple and 0xFF).toByte()
      i += 4
    }
    return out
  }
}
