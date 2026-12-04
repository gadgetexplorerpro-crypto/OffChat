package com.example.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class EncryptedCiphertext(
    val ciphertextBase64: String,
    val ivBase64: String
)

class CryptoManager(private val context: Context) {

    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val secureRandom = SecureRandom()
    @Volatile
    private var cachedKeyPair: KeyPair? = null
    @Volatile
    private var jvmFallbackKey: SecretKey? = null

    val isHardwareKeystoreBacked: Boolean
        get() = runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE)
            ks.load(null)
            true
        }.getOrDefault(false)

    @Synchronized
    fun getOrCreateIdentityKeyPair(): KeyPair {
        cachedKeyPair?.let { return it }

        val storedPub = prefs.getString(KEY_PUB_B64, null)
        val storedWrappedPriv = prefs.getString(KEY_WRAPPED_PRIV_B64, null)
        val storedPrivIv = prefs.getString(KEY_WRAPPED_PRIV_IV, null)

        if (storedPub != null && storedWrappedPriv != null && storedPrivIv != null) {
            val loaded = runCatching {
                val privBytes = unwrapPrivateKey(
                    Base64.decode(storedWrappedPriv, Base64.NO_WRAP),
                    Base64.decode(storedPrivIv, Base64.NO_WRAP)
                )
                val pubBytes = Base64.decode(storedPub, Base64.NO_WRAP)
                val kf = KeyFactory.getInstance(EC_ALGO)
                val privKey = kf.generatePrivate(PKCS8EncodedKeySpec(privBytes))
                val pubKey = kf.generatePublic(X509EncodedKeySpec(pubBytes))
                KeyPair(pubKey, privKey)
            }.getOrNull()
            if (loaded != null) {
                cachedKeyPair = loaded
                return loaded
            }
        }

        val kpg = KeyPairGenerator.getInstance(EC_ALGO)
        kpg.initialize(ECGenParameterSpec(EC_CURVE), secureRandom)
        val newPair = kpg.generateKeyPair()

        val pubB64 = Base64.encodeToString(newPair.public.encoded, Base64.NO_WRAP)
        val (wrappedPriv, privIv) = wrapPrivateKey(newPair.private.encoded)
        prefs.edit()
            .putString(KEY_PUB_B64, pubB64)
            .putString(KEY_WRAPPED_PRIV_B64, Base64.encodeToString(wrappedPriv, Base64.NO_WRAP))
            .putString(KEY_WRAPPED_PRIV_IV, Base64.encodeToString(privIv, Base64.NO_WRAP))
            .apply()

        cachedKeyPair = newPair
        return newPair
    }

    fun getPublicKeyBase64(): String {
        val kp = getOrCreateIdentityKeyPair()
        return Base64.encodeToString(kp.public.encoded, Base64.NO_WRAP)
    }

    fun getOffChatId(): String {
        return deriveOffChatId(getPublicKeyBase64())
    }

    fun deriveOffChatId(publicKeyBase64: String): String {
        val pubBytes = Base64.decode(publicKeyBase64, Base64.NO_WRAP)
        val digest = MessageDigest.getInstance("SHA-256").digest(pubBytes)
        val chars = CharArray(12)
        for (i in 0 until 12) {
            val idx = (digest[i].toInt() and 0xFF) % ID_ALPHABET.length
            chars[i] = ID_ALPHABET[idx]
        }
        val raw = String(chars)
        return "OC-${raw.substring(0, 4)}-${raw.substring(4, 8)}-${raw.substring(8, 12)}"
    }

    fun computeFingerprint(publicKeyBase64: String): String {
        val pubBytes = Base64.decode(publicKeyBase64, Base64.NO_WRAP)
        val digest = MessageDigest.getInstance("SHA-256").digest(pubBytes)
        return digest.take(16).joinToString("") { "%02X".format(it) }
            .chunked(4)
            .joinToString(" ")
    }

    fun signData(data: ByteArray): String {
        val kp = getOrCreateIdentityKeyPair()
        val sig = Signature.getInstance(ECDSA_ALGO)
        sig.initSign(kp.private, secureRandom)
        sig.update(data)
        return Base64.encodeToString(sig.sign(), Base64.NO_WRAP)
    }

    fun verifySignature(publicKeyBase64: String, data: ByteArray, signatureBase64: String): Boolean {
        return runCatching {
            val pubBytes = Base64.decode(publicKeyBase64, Base64.NO_WRAP)
            val pubKey = KeyFactory.getInstance(EC_ALGO).generatePublic(X509EncodedKeySpec(pubBytes))
            val sig = Signature.getInstance(ECDSA_ALGO)
            sig.initVerify(pubKey)
            sig.update(data)
            sig.verify(Base64.decode(signatureBase64, Base64.NO_WRAP))
        }.getOrDefault(false)
    }

    fun encryptForPeer(
        peerPublicKeyBase64: String,
        plaintext: ByteArray,
        associatedData: String
    ): EncryptedCiphertext {
        val kp = getOrCreateIdentityKeyPair()
        val peerPub = decodePublicKey(peerPublicKeyBase64)
        val aesKey = deriveSharedAesKey(kp.private, peerPub)

        val iv = ByteArray(GCM_IV_BYTES)
        secureRandom.nextBytes(iv)

        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.ENCRYPT_MODE, aesKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(associatedData.toByteArray(StandardCharsets.UTF_8))
        val encrypted = cipher.doFinal(plaintext)

        return EncryptedCiphertext(
            ciphertextBase64 = Base64.encodeToString(encrypted, Base64.NO_WRAP),
            ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        )
    }

    fun decryptFromPeer(
        peerPublicKeyBase64: String,
        ciphertextBase64: String,
        ivBase64: String,
        associatedData: String
    ): ByteArray {
        val kp = getOrCreateIdentityKeyPair()
        val peerPub = decodePublicKey(peerPublicKeyBase64)
        val aesKey = deriveSharedAesKey(kp.private, peerPub)

        val cipher = Cipher.getInstance(AES_GCM)
        val iv = Base64.decode(ivBase64, Base64.NO_WRAP)
        cipher.init(Cipher.DECRYPT_MODE, aesKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(associatedData.toByteArray(StandardCharsets.UTF_8))
        return cipher.doFinal(Base64.decode(ciphertextBase64, Base64.NO_WRAP))
    }

    fun encryptLocalSecret(plaintext: String): Pair<String, String> {
        val key = getOrCreateKeystoreMasterKey()
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        return Base64.encodeToString(ciphertext, Base64.NO_WRAP) to
            Base64.encodeToString(iv, Base64.NO_WRAP)
    }

    fun decryptLocalSecret(ciphertextBase64: String, ivBase64: String): String? {
        return runCatching {
            val key = getOrCreateKeystoreMasterKey()
            val cipher = Cipher.getInstance(AES_GCM)
            val iv = Base64.decode(ivBase64, Base64.NO_WRAP)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            val plain = cipher.doFinal(Base64.decode(ciphertextBase64, Base64.NO_WRAP))
            String(plain, StandardCharsets.UTF_8)
        }.getOrNull()
    }

    fun rotateIdentityKeys() {
        prefs.edit().clear().apply()
        cachedKeyPair = null
        getOrCreateIdentityKeyPair()
    }

    private fun decodePublicKey(publicKeyBase64: String): PublicKey {
        val pubBytes = Base64.decode(publicKeyBase64, Base64.NO_WRAP)
        return KeyFactory.getInstance(EC_ALGO).generatePublic(X509EncodedKeySpec(pubBytes))
    }

    private fun deriveSharedAesKey(privateKey: PrivateKey, peerPublicKey: PublicKey): SecretKeySpec {
        val agreement = KeyAgreement.getInstance("ECDH")
        agreement.init(privateKey)
        agreement.doPhase(peerPublicKey, true)
        val sharedSecret = agreement.generateSecret()

        // HKDF-SHA256 Extract & Expand
        val salt = "OffChat-Salt-v1".toByteArray(StandardCharsets.UTF_8)
        val prkMac = Mac.getInstance("HmacSHA256")
        prkMac.init(SecretKeySpec(salt, "HmacSHA256"))
        val prk = prkMac.doFinal(sharedSecret)

        val expandMac = Mac.getInstance("HmacSHA256")
        expandMac.init(SecretKeySpec(prk, "HmacSHA256"))
        expandMac.update("OffChat-E2EE-AES256-GCM".toByteArray(StandardCharsets.UTF_8))
        expandMac.update(0x01.toByte())
        val okm = expandMac.doFinal().copyOf(32)
        return SecretKeySpec(okm, "AES")
    }

    private fun wrapPrivateKey(privateKeyBytes: ByteArray): Pair<ByteArray, ByteArray> {
        val masterKey = getOrCreateKeystoreMasterKey()
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.ENCRYPT_MODE, masterKey)
        val iv = cipher.iv
        val wrapped = cipher.doFinal(privateKeyBytes)
        return wrapped to iv
    }

    private fun unwrapPrivateKey(wrappedBytes: ByteArray, iv: ByteArray): ByteArray {
        val masterKey = getOrCreateKeystoreMasterKey()
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.DECRYPT_MODE, masterKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(wrappedBytes)
    }

    private fun getOrCreateKeystoreMasterKey(): SecretKey {
        val keystoreKey = runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE)
            ks.load(null)
            val existing = ks.getKey(MASTER_KEY_ALIAS, null) as? SecretKey
            if (existing != null) {
                existing
            } else {
                val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
                kg.init(
                    KeyGenParameterSpec.Builder(
                        MASTER_KEY_ALIAS,
                        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                    )
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setKeySize(256)
                        .build()
                )
                kg.generateKey()
            }
        }.getOrNull()

        if (keystoreKey != null) return keystoreKey

        // Fallback strictly for non-Android Robolectric JVM unit test runners
        jvmFallbackKey?.let { return it }
        val kg = KeyGenerator.getInstance("AES")
        kg.init(256, secureRandom)
        return kg.generateKey().also { jvmFallbackKey = it }
    }

    companion object {
        private const val PREFS_NAME = "offchat_secure_identity_v1"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val MASTER_KEY_ALIAS = "OffChatMasterIdentityKey"
        private const val KEY_PUB_B64 = "id_pub_b64"
        private const val KEY_WRAPPED_PRIV_B64 = "id_priv_wrapped"
        private const val KEY_WRAPPED_PRIV_IV = "id_priv_iv"
        private const val EC_ALGO = "EC"
        private const val EC_CURVE = "secp256r1"
        private const val ECDSA_ALGO = "SHA256withECDSA"
        private const val AES_GCM = "AES/GCM/NoPadding"
        private const val GCM_IV_BYTES = 12
        private const val GCM_TAG_BITS = 128
        private const val ID_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"
    }
}
