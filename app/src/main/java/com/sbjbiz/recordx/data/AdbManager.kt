package com.sbjbiz.recordx.data

import android.content.Context
import android.os.Build
import android.sun.security.x509.*
import android.util.Base64
import android.util.Log
import com.sbjbiz.recordx.utils.NetworkUtils
import io.github.muntashirakon.adb.AbsAdbConnectionManager
import io.github.muntashirakon.adb.AdbAuthenticationFailedException
import io.github.muntashirakon.adb.AdbPairingRequiredException
import io.github.muntashirakon.adb.android.AdbMdns
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.cert.Certificate
import java.security.cert.CertificateFactory
import java.util.*
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Manages wireless ADB pairing and TLS connection for RecordX's silent screen recording.
 *
 * Uses libadb (the :libadb module), which implements the full SPAKE2+ pairing
 * protocol and TLS-based authentication.
 */
object AdbManager {

    private const val TAG = "AdbManager"
    private val PAIRING_CODE_PATTERN = Regex("\\d{6}")
    private const val PAIRING_TIMEOUT_MS = 20_000L
    private const val DISCOVERY_TIMEOUT_MS = 8_000L
    private const val LOOPBACK = "127.0.0.1"

    private val pairingScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Live connection manager — null when not connected */
    @Volatile
    var manager: AbsAdbConnectionManager? = null
        private set

    val isConnected: Boolean get() = manager != null

    // ── Key + Certificate management (stored in SharedPreferences) ─────────────

    private fun configure(manager: AbsAdbConnectionManager) {
        manager.setApi(Build.VERSION.SDK_INT)
        manager.setTimeout(10, TimeUnit.SECONDS)
        manager.setThrowOnUnauthorised(true)
    }

    fun getOrCreateConnectionManager(context: Context): AbsAdbConnectionManager {
        val prefs = context.getSharedPreferences("recordx_adb_keys", Context.MODE_PRIVATE)
        val privKeyStr = prefs.getString("private_key", null)
        val certStr = prefs.getString("certificate", null)

        val privateKey: PrivateKey
        val certificate: Certificate

        if (privKeyStr != null && certStr != null) {
            try {
                val keyFactory = java.security.KeyFactory.getInstance("RSA")
                privateKey = keyFactory.generatePrivate(
                    java.security.spec.PKCS8EncodedKeySpec(Base64.decode(privKeyStr, Base64.DEFAULT))
                )
                certificate = CertificateFactory.getInstance("X.509")
                    .generateCertificate(Base64.decode(certStr, Base64.DEFAULT).inputStream())
            } catch (e: Exception) {
                Log.w(TAG, "Stored keys corrupt, regenerating", e)
                return generateAndSaveManager(context)
            }
        } else {
            return generateAndSaveManager(context)
        }

        return object : AbsAdbConnectionManager() {
            override fun getPrivateKey() = privateKey
            override fun getCertificate() = certificate
            override fun getDeviceName() = "RecordX"
        }.also { configure(it) }
    }

    private fun generateAndSaveManager(context: Context): AbsAdbConnectionManager {
        val kpg = KeyPairGenerator.getInstance("RSA")
        kpg.initialize(2048, SecureRandom.getInstance("SHA1PRNG"))
        val keyPair = kpg.generateKeyPair()

        // Self-signed X.509 cert (required by libadb-android's TLS auth)
        val subject = "CN=RecordX"
        val expiry = System.currentTimeMillis() + (365L * 24 * 60 * 60 * 1000 * 10)
        val exts = CertificateExtensions()
        exts.set(
            "SubjectKeyIdentifier",
            SubjectKeyIdentifierExtension(KeyIdentifier(keyPair.public).identifier)
        )

        val x500 = X500Name(subject)
        val now = Date()
        val then = Date(expiry)
        exts.set("PrivateKeyUsage", PrivateKeyUsageExtension(now, then))

        val info = X509CertInfo()
        info.set("version", CertificateVersion(2))
        info.set("serialNumber", CertificateSerialNumber(SecureRandom().nextInt() and Int.MAX_VALUE))
        info.set("algorithmID", CertificateAlgorithmId(AlgorithmId.get("SHA512withRSA")))
        info.set("subject", CertificateSubjectName(x500))
        info.set("key", CertificateX509Key(keyPair.public))
        info.set("validity", CertificateValidity(now, then))
        info.set("issuer", CertificateIssuerName(x500))
        info.set("extensions", exts)

        val cert = X509CertImpl(info)
        cert.sign(keyPair.private, "SHA512withRSA")

        // Persist
        context.getSharedPreferences("recordx_adb_keys", Context.MODE_PRIVATE).edit()
            .putString("private_key", Base64.encodeToString(keyPair.private.encoded, Base64.DEFAULT))
            .putString("certificate", Base64.encodeToString(cert.encoded, Base64.DEFAULT))
            .apply()

        Log.i(TAG, "Generated new ADB key + certificate for RecordX")

        return object : AbsAdbConnectionManager() {
            override fun getPrivateKey() = keyPair.private
            override fun getCertificate() = cert
            override fun getDeviceName() = "RecordX"
        }.also { configure(it) }
    }

    // ── Pairing (SPAKE2+) ─────────────────────────────────────────────────────

    /**
     * One-time SPAKE2+ pairing handshake.
     * [pairingPort] — port shown in Wireless Debugging → "Pair device with pairing code"
     * [pairingCode] — the 6-digit code shown on the same dialog
     * [host] — optional IP address to try after 127.0.0.1
     */
    suspend fun pair(
        context: Context,
        pairingPort: Int,
        pairingCode: String,
        host: String? = null
    ): Result<Boolean> {
        val code = pairingCode.trim()
        if (!PAIRING_CODE_PATTERN.matches(code)) {
            return Result.failure(Exception("Pairing code must be exactly 6 digits."))
        }
        if (pairingPort !in 1..65535) {
            return Result.failure(Exception("Invalid pairing port ($pairingPort)."))
        }

        val targetIps = targetHosts(context, host)
        Log.i(TAG, "Pairing on port $pairingPort, trying $targetIps")

        val attempt = pairingScope.async {
            val mgr = getOrCreateConnectionManager(context)
            var lastEx: Exception? = null
            for (ip in targetIps) {
                try {
                    Log.i(TAG, "Trying SPAKE2+ pair at $ip:$pairingPort")
                    val ok = mgr.pair(ip, pairingPort, code)
                    if (ok) return@async true
                } catch (e: Exception) {
                    Log.w(TAG, "Pair failed on $ip:$pairingPort: ${e.message}")
                    lastEx = e
                }
            }
            if (lastEx != null) throw lastEx
            false
        }

        return try {
            val paired = withTimeoutOrNull(PAIRING_TIMEOUT_MS) { attempt.await() }
            when (paired) {
                true -> {
                    SettingsManager(context).setAdbPaired(true)
                    Log.i(TAG, "Pairing successful on port $pairingPort")
                    Result.success(true)
                }
                false -> {
                    Result.failure(Exception("Device rejected code. Tap 'Pair device with pairing code' for a fresh code."))
                }
                null -> {
                    attempt.cancel()
                    Result.failure(Exception("Pairing timed out. Keep the pairing dialog open and try again."))
                }
            }
        } catch (e: CancellationException) {
            attempt.cancel()
            throw e
        } catch (e: Exception) {
            attempt.cancel()
            Log.w(TAG, "Pairing error", e)
            Result.failure(Exception("Pairing failed: ${e.message}"))
        }
    }

    // ── Connection ────────────────────────────────────────────────────────────

    /**
     * 127.0.0.1 first: Wireless debugging listens there on every interface and
     * it works without local network access. The Wi-Fi address is the fallback.
     */
    private fun targetHosts(context: Context, host: String?): List<String> =
        listOfNotNull(
            LOOPBACK,
            host?.trim()?.takeIf { it.isNotEmpty() },
            NetworkUtils.getLocalIpAddress(context)
        ).distinct()

    /** The port Wireless debugging announces for connections, or null. */
    private fun findConnectPort(context: Context): Int? {
        val port = AtomicInteger(-1)
        val found = CountDownLatch(1)
        val mdns = AdbMdns(context.applicationContext, AdbMdns.SERVICE_TYPE_TLS_CONNECT) { _, p ->
            if (p > 0 && port.compareAndSet(-1, p)) found.countDown()
        }
        return try {
            mdns.start()
            found.await(DISCOVERY_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            port.get().takeIf { it > 0 }
        } catch (e: Exception) {
            Log.w(TAG, "Port discovery failed", e)
            null
        } finally {
            runCatching { mdns.stop() }
        }
    }

    /**
     * Connects to this phone's Wireless debugging over TLS.
     * [connectionPort] 0 looks the port up first.
     */
    suspend fun connect(
        context: Context,
        connectionPort: Int = 0,
        host: String? = null
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        disconnect()
        val settings = SettingsManager(context)
        val port = if (connectionPort > 0) connectionPort else findConnectPort(context)
            ?: return@withContext Result.failure(
                Exception("Wireless debugging was not found. Turn it on in Developer options and stay on Wi-Fi.")
            )

        for (ip in targetHosts(context, host)) {
            val mgr = getOrCreateConnectionManager(context)
            try {
                Log.i(TAG, "Connecting to $ip:$port")
                if (mgr.connect(ip, port)) {
                    manager = mgr
                    settings.setAdbPort(port)
                    settings.setAdbPaired(true)
                    Log.i(TAG, "Connected to Wireless debugging on port $port")
                    return@withContext Result.success(true)
                }
            } catch (e: AdbPairingRequiredException) {
                // Android forgot this app's key: only pairing again helps.
                runCatching { mgr.close() }
                settings.setAdbPaired(false)
                return@withContext Result.failure(Exception("Wireless debugging forgot RecordX. Pair it again."))
            } catch (e: AdbAuthenticationFailedException) {
                runCatching { mgr.close() }
                settings.setAdbPaired(false)
                return@withContext Result.failure(Exception("Wireless debugging forgot RecordX. Pair it again."))
            } catch (e: Exception) {
                Log.w(TAG, "Connect to $ip:$port failed: ${e.message}")
            }
            runCatching { mgr.close() }
        }
        Result.failure(Exception("Could not connect to Wireless ADB. Ensure Wireless Debugging is ON in Developer Options."))
    }

    /**
     * Opens a new connection, on the last port if it still answers.
     *
     * Always new, never reused: adbd stops opening streams on a connection
     * after a few, and each recorded part uses one.
     */
    suspend fun freshConnection(context: Context): Boolean = withContext(Dispatchers.IO) {
        try {
            val savedPort = SettingsManager(context).adbPortFlow.first()
            (savedPort > 0 && connect(context, savedPort).isSuccess) || connect(context, 0).isSuccess
        } catch (e: Exception) {
            Log.w(TAG, "freshConnection failed: ${e.message}")
            false
        }
    }

    fun disconnect() {
        try {
            manager?.close()
        } catch (_: Exception) {}
        manager = null
    }
}
