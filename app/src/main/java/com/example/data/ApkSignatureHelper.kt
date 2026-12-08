package com.example.data

import android.content.Context
import com.android.apksig.ApkSigner
import com.android.apksig.ApkVerifier
import com.example.model.ApkSignatureStatus
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.Date

class ApkSignatureHelper(private val context: Context) {

    private val prefs = context.getSharedPreferences("kirimapk_signer_prefs", Context.MODE_PRIVATE)
    private val keystoreFile: File
        get() = File(File(context.filesDir, "signing").apply { mkdirs() }, "local_signer.p12")

    fun inspectSignature(apkFile: File, isBundle: Boolean): Pair<ApkSignatureStatus, String> {
        if (isBundle) return ApkSignatureStatus.BUNDLE to "APKS"
        if (!apkFile.exists() || apkFile.length() == 0L) {
            return ApkSignatureStatus.UNKNOWN to ""
        }
        return runCatching {
            val result = ApkVerifier.Builder(apkFile).build().verify()
            if (result.isVerified) {
                val schemes = buildList {
                    if (result.isVerifiedUsingV1Scheme) add("v1")
                    if (result.isVerifiedUsingV2Scheme) add("v2")
                    if (result.isVerifiedUsingV3Scheme) add("v3")
                    if (result.isVerifiedUsingV31Scheme) add("v3.1")
                }.joinToString("+")
                ApkSignatureStatus.SIGNED to schemes.ifEmpty { "Signed" }
            } else {
                ApkSignatureStatus.UNSIGNED to "Unsigned"
            }
        }.getOrElse {
            ApkSignatureStatus.UNSIGNED to "Unsigned"
        }
    }

    fun signApk(inputApk: File, outputApk: File) {
        val (privateKey, certificate) = loadOrCreateLocalSignerKey()
        val signerConfig = ApkSigner.SignerConfig.Builder(
            "KHIMDEV_LOCAL",
            privateKey,
            listOf(certificate)
        ).build()

        val tempOut = File(outputApk.parentFile, "${outputApk.name}.tmp")
        runCatching {
            ApkSigner.Builder(listOf(signerConfig))
                .setInputApk(inputApk)
                .setOutputApk(tempOut)
                .setV1SigningEnabled(true)
                .setV2SigningEnabled(true)
                .setV3SigningEnabled(true)
                .setCreatedBy("KirimAPK Signer")
                .build()
                .sign()

            if (outputApk.exists()) {
                outputApk.delete()
            }
            if (!tempOut.renameTo(outputApk)) {
                tempOut.copyTo(outputApk, overwrite = true)
                tempOut.delete()
            }
        }.onFailure { err ->
            tempOut.delete()
            throw err
        }
    }

    private fun loadOrCreateLocalSignerKey(): Pair<PrivateKey, X509Certificate> {
        val alias = "kirimapk_signer"
        val pass = getOrGenerateStorePass().toCharArray()
        val ks = KeyStore.getInstance("PKCS12")

        if (keystoreFile.exists()) {
            val loaded = runCatching {
                FileInputStream(keystoreFile).use { ks.load(it, pass) }
                val key = ks.getKey(alias, pass) as? PrivateKey
                val cert = ks.getCertificate(alias) as? X509Certificate
                if (key != null && cert != null) key to cert else null
            }.getOrNull()
            if (loaded != null) return loaded
        }

        val keyPairGen = KeyPairGenerator.getInstance("RSA")
        keyPairGen.initialize(2048, SecureRandom())
        val keyPair = keyPairGen.generateKeyPair()

        val now = System.currentTimeMillis()
        val notBefore = Date(now - 24L * 60 * 60 * 1000)
        val notAfter = Date(now + 25L * 365 * 24 * 60 * 60 * 1000)
        val serial = BigInteger(64, SecureRandom()).abs().max(BigInteger.ONE)
        val subject = X500Name("CN=KirimAPK Local Signer, O=Khimdev")

        val certBuilder = JcaX509v3CertificateBuilder(
            subject,
            serial,
            notBefore,
            notAfter,
            subject,
            keyPair.public
        )
        val contentSigner = JcaContentSignerBuilder("SHA256withRSA").build(keyPair.private)
        val certHolder = certBuilder.build(contentSigner)
        val cert = JcaX509CertificateConverter().getCertificate(certHolder)

        ks.load(null, null)
        ks.setKeyEntry(alias, keyPair.private, pass, arrayOf(cert))
        FileOutputStream(keystoreFile).use { ks.store(it, pass) }

        return keyPair.private to cert
    }

    private fun getOrGenerateStorePass(): String {
        prefs.getString("ks_secret", null)?.let { return it }
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        val generated = bytes.joinToString("") { "%02x".format(it) }
        prefs.edit().putString("ks_secret", generated).apply()
        return generated
    }
}
