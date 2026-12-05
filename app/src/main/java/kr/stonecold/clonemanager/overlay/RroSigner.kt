package kr.stonecold.clonemanager.overlay

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.android.apksig.ApkSigner
import com.android.apksig.ApkVerifier
import com.android.apksig.KeyConfig
import java.io.File
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate

object RroSigner {
    private const val STORE = "AndroidKeyStore"
    private const val ALIAS = "clonemanager-rro-signing-v1"

    fun sign(input: File, output: File) {
        val keyStore = KeyStore.getInstance(STORE).apply { load(null) }
        if (!keyStore.containsAlias(ALIAS)) {
            KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA, STORE).apply {
                initialize(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
                    .setKeySize(2048)
                    .setDigests(KeyProperties.DIGEST_SHA256, KeyProperties.DIGEST_SHA512)
                    .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1)
                    .build())
                generateKeyPair()
            }
        }
        val privateKey = keyStore.getKey(ALIAS, null) as PrivateKey
        val certificate = keyStore.getCertificate(ALIAS) as X509Certificate
        val signer = ApkSigner.SignerConfig.Builder("CloneManager", KeyConfig.Jca(privateKey), listOf(certificate)).build()
        try {
            ApkSigner.Builder(listOf(signer)).setInputApk(input).setOutputApk(output)
                .setMinSdkVersion(33).setV1SigningEnabled(false).setV2SigningEnabled(true)
                .setV3SigningEnabled(false).setV4SigningEnabled(false).build().sign()
            val verified = ApkVerifier.Builder(output).setMinCheckedPlatformVersion(33).build().verify()
            check(verified.isVerified && verified.isVerifiedUsingV2Scheme) { "RRO 서명 검증에 실패했습니다: ${verified.errors}" }
        } catch (e: Exception) {
            output.delete()
            throw e
        }
    }
}
