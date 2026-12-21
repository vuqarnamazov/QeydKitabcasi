package com.qeyd.kitabcasi.security

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** PIN heç vaxt açıq saxlanmır: yalnız təsadüfi "duz" ilə hesablanmış hash yazılır. */
object PinHasher {
    private const val ITERATIONS = 60_000

    fun hash(pin: String): String {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        return encode(salt) + ":" + encode(derive(pin, salt))
    }

    fun matches(pin: String, stored: String): Boolean {
        val (salt, hash) = stored.split(":").map { Base64.decode(it, Base64.NO_WRAP) }
        return MessageDigest.isEqual(hash, derive(pin, salt))
    }

    private fun derive(pin: String, salt: ByteArray): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
            .generateSecret(PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, 160)).encoded

    private fun encode(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)
}
