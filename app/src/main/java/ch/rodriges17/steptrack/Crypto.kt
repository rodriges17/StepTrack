package ch.rodriges17.steptrack

import java.security.SecureRandom
import javax.crypto.*
import javax.crypto.spec.*

private val magic = "STEPTRACK01".toByteArray()
private fun passwordKey(password: CharArray, salt: ByteArray): SecretKey {
    require(password.isNotEmpty())
    val spec = PBEKeySpec(password,salt,600000,256)
    return try {
        SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded,"AES")
    } finally { spec.clearPassword(); password.fill('\u0000') }
}
fun seal(data: ByteArray, password: CharArray): ByteArray {
    val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE,passwordKey(password,salt))
    cipher.updateAAD(magic)
    return magic + salt + cipher.iv + cipher.doFinal(data)
}
fun unseal(bytes: ByteArray, password: CharArray): ByteArray {
    val i = magic.size
    require(bytes.size >= i+44 && bytes.copyOf(i).contentEquals(magic))
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.DECRYPT_MODE,passwordKey(password,bytes.copyOfRange(i,i+16)),
        GCMParameterSpec(128,bytes,i+16,12))
    cipher.updateAAD(magic)
    return cipher.doFinal(bytes,i+28,bytes.size-i-28)
}
