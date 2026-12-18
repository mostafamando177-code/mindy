package com.mindy.app.data.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * تجزئة رمز القفل (PIN): PBKDF2-HMAC-SHA256 بملح عشوائي لكل جهاز.
 * الرمز نفسه ما بيتخزنش ولا بيتقرأ في أي مكان — المخزّن هو الملح والتجزئة وعدد اللفات بس.
 */
object PinHasher {

    /** عدد لفات PBKDF2. ثابت ومحفوظ مع التجزئة، فلو اتغير لاحقًا التجزئة القديمة تفضل قابلة للتحقق. */
    const val ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16

    fun newSalt(): String {
        val bytes = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(bytes)
        return bytes.toHex()
    }

    fun hash(pin: String, saltHex: String, iterations: Int = ITERATIONS): String {
        val spec = PBEKeySpec(pin.toCharArray(), saltHex.hexToBytes(), iterations, KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            factory.generateSecret(spec).encoded.toHex()
        } finally {
            spec.clearPassword()
        }
    }

    /** مقارنة بزمن ثابت: ما تسرّبش طول التطابق. */
    fun verify(pin: String, saltHex: String, hashHex: String, iterations: Int = ITERATIONS): Boolean {
        if (saltHex.isBlank() || hashHex.isBlank()) return false
        val actual = hash(pin, saltHex, iterations)
        return MessageDigest.isEqual(actual.toByteArray(Charsets.UTF_8), hashHex.toByteArray(Charsets.UTF_8))
    }

    private fun ByteArray.toHex(): String {
        val sb = StringBuilder(size * 2)
        for (b in this) sb.append(String.format("%02x", b))
        return sb.toString()
    }

    private fun String.hexToBytes(): ByteArray {
        val out = ByteArray(length / 2)
        for (i in out.indices) {
            out[i] = ((this[i * 2].digitToInt(16) shl 4) or this[i * 2 + 1].digitToInt(16)).toByte()
        }
        return out
    }
}

/**
 * متى يُقفل التطبيق بعد خروجه من المقدمة. القاعدة واحدة في كل مكان:
 * المدة صفر معناها قفل فورًا عند الخروج، وأي مدة أكبر بتقفل لو الغياب زاد عليها.
 */
object LockPolicy {

    /** المدد المعروضة للمستخدم بالدقائق؛ صفر = فورًا. */
    val TIMEOUT_OPTIONS = listOf(0, 1, 5, 15, 30)

    fun shouldLock(now: Long, lastActiveAt: Long, timeoutMinutes: Int): Boolean {
        if (lastActiveAt <= 0L) return false
        val elapsed = now - lastActiveAt
        if (elapsed < 0L) return false
        if (timeoutMinutes <= 0) return true
        return elapsed >= timeoutMinutes * 60_000L
    }
}
