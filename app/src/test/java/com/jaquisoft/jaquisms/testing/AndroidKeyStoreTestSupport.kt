package com.jaquisoft.jaquisms.testing

import android.security.keystore.KeyGenParameterSpec
import java.io.InputStream
import java.io.OutputStream
import java.security.Key
import java.security.KeyStore
import java.security.KeyStoreSpi
import java.security.Provider
import java.security.SecureRandom
import java.security.Security
import java.security.cert.Certificate
import java.security.spec.AlgorithmParameterSpec
import java.util.Collections
import java.util.Date
import java.util.Enumeration
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.KeyGeneratorSpi
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

/**
 * Robolectric has no Android Keystore backend, so unit tests install this
 * software stand-in under the same provider name and type. Generated AES keys
 * are kept per alias like the real keystore (ciphertexts stay decryptable
 * across calls). Never used outside the test JVM.
 */
class SoftwareAndroidKeyStoreProvider : Provider("AndroidKeyStore", 1.0, "JaquiSMS test stub") {
    init {
        put("KeyStore.AndroidKeyStore", SoftwareKeyStore::class.java.name)
        put("KeyGenerator.AES", SoftwareAesKeyGenerator::class.java.name)
    }
}

object SoftwareKeyStoreBacking {
    val keys = ConcurrentHashMap<String, ByteArray>()
}

open class SoftwareKeyStore : KeyStoreSpi() {

    override fun engineLoad(stream: InputStream?, password: CharArray?) = Unit
    override fun engineStore(stream: OutputStream?, password: CharArray?) = Unit
    override fun engineAliases(): Enumeration<String> =
        Collections.enumeration(SoftwareKeyStoreBacking.keys.keys)

    override fun engineContainsAlias(alias: String?): Boolean =
        alias != null && SoftwareKeyStoreBacking.keys.containsKey(alias)

    override fun engineDeleteEntry(alias: String?) {
        alias?.let(SoftwareKeyStoreBacking.keys::remove)
    }

    override fun engineGetCertificate(alias: String?): Certificate? = null
    override fun engineGetCertificateAlias(cert: Certificate?): String? = null
    override fun engineGetCertificateChain(alias: String?): Array<Certificate>? = null
    override fun engineGetCreationDate(alias: String?): Date = Date()
    override fun engineGetKey(alias: String?, password: CharArray?): Key? =
        alias?.let(SoftwareKeyStoreBacking.keys::get)?.let { SecretKeySpec(it, "AES") }

    override fun engineGetEntry(
        alias: String?,
        protParam: KeyStore.ProtectionParameter?,
    ): KeyStore.Entry? =
        (engineGetKey(alias, null) as? SecretKey)?.let { KeyStore.SecretKeyEntry(it) }

    override fun engineIsCertificateEntry(alias: String?): Boolean = false
    override fun engineIsKeyEntry(alias: String?): Boolean =
        alias != null && SoftwareKeyStoreBacking.keys.containsKey(alias)

    override fun engineSetCertificateEntry(alias: String?, cert: Certificate?) = Unit
    override fun engineSetKeyEntry(
        alias: String?,
        key: Key?,
        password: CharArray?,
        chain: Array<out Certificate>?,
    ) {
        if (alias != null && key is SecretKey) SoftwareKeyStoreBacking.keys[alias] = key.encoded
    }

    override fun engineSetKeyEntry(
        alias: String?,
        key: ByteArray?,
        chain: Array<out Certificate>?,
    ) {
        if (alias != null && key != null) SoftwareKeyStoreBacking.keys[alias] = key
    }

    override fun engineSize(): Int = SoftwareKeyStoreBacking.keys.size
}

class SoftwareAesKeyGenerator : KeyGeneratorSpi() {
    private var size = 256
    private var alias: String? = null

    override fun engineInit(random: SecureRandom?) = Unit

    override fun engineInit(params: AlgorithmParameterSpec?, random: SecureRandom?) {
        if (params is KeyGenParameterSpec) {
            if (params.keySize > 0) size = params.keySize
            alias = params.keystoreAlias
        }
    }

    override fun engineInit(keysize: Int, random: SecureRandom?) {
        size = keysize
    }

    override fun engineGenerateKey(): SecretKey {
        val bytes = ByteArray(size / 8).also(SecureRandom()::nextBytes)
        alias?.let { SoftwareKeyStoreBacking.keys[it] = bytes }
        return SecretKeySpec(bytes, "AES")
    }
}

object AndroidKeyStoreTestSupport {

    private var original: Provider? = null

    fun install() {
        if (original != null) return
        original = Security.getProvider("AndroidKeyStore")
        original?.let { Security.removeProvider("AndroidKeyStore") }
        SoftwareKeyStoreBacking.keys.clear()
        Security.insertProviderAt(SoftwareAndroidKeyStoreProvider(), 1)
    }

    fun restore() {
        Security.removeProvider("AndroidKeyStore")
        original?.let { Security.insertProviderAt(it, 1) }
        original = null
        SoftwareKeyStoreBacking.keys.clear()
    }
}