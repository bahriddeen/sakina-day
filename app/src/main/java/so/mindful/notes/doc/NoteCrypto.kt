package so.mindful.notes.doc

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Note Lock: one password for locked notes. The key comes from the password (PBKDF2-SHA256) and each locked note's
 * content is sealed with AES-GCM, so a locked note's text can't be read from the database or a backup file without
 * the password. Only a check value of the key is stored, never the password.
 */
object NoteCrypto {
    private const val ITERATIONS = 60_000
    private const val IV_BYTES = 12
    private val random = SecureRandom()
    private val b64 = Base64.getEncoder()
    private val unb64 = Base64.getDecoder()

    fun newSalt(): String = ByteArray(16).also(random::nextBytes).let(b64::encodeToString)

    fun deriveKey(password: String, salt: String): SecretKey {
        val spec = PBEKeySpec(password.toCharArray(), unb64.decode(salt), ITERATIONS, 256)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(bytes, "AES")
    }

    /** Stored to tell a right password from a wrong one without keeping the key. */
    fun check(key: SecretKey): String =
        b64.encodeToString(MessageDigest.getInstance("SHA-256").digest("mindful-notes-lock".toByteArray() + key.encoded))

    fun encrypt(key: SecretKey, plain: String): String {
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv)) }
        return b64.encodeToString(iv + cipher.doFinal(plain.toByteArray(Charsets.UTF_8)))
    }

    /** Null when the key is wrong or the data was changed. */
    fun decrypt(key: SecretKey, sealed: String): String? = runCatching {
        val bytes = unb64.decode(sealed)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            .apply { init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, bytes, 0, IV_BYTES)) }
        String(cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES), Charsets.UTF_8)
    }.getOrNull()
}
