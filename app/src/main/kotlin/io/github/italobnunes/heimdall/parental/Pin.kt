package io.github.italobnunes.heimdall.parental

import io.github.italobnunes.heimdall.core.model.ParentalConfig
import java.security.MessageDigest
import java.security.SecureRandom

/** PIN do controle parental: só o hash (SHA-256 com sal aleatório) é salvo. */
object Pin {
    const val LENGTH = 4

    fun newSalt(): String {
        val bytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        return bytes.toHex()
    }

    fun hash(pin: String, salt: String): String =
        MessageDigest.getInstance("SHA-256").digest("$salt:$pin".encodeToByteArray()).toHex()

    fun matches(config: ParentalConfig, pin: String): Boolean {
        val hash = config.pinHash ?: return false
        val salt = config.pinSalt ?: return false
        // Comparação em tempo constante.
        return MessageDigest.isEqual(hash(pin, salt).encodeToByteArray(), hash.encodeToByteArray())
    }

    fun withPin(config: ParentalConfig, pin: String): ParentalConfig {
        val salt = newSalt()
        return config.copy(pinHash = hash(pin, salt), pinSalt = salt)
    }

    private fun ByteArray.toHex() = joinToString("") { "%02x".format(it) }
}
