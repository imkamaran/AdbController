package com.adbcontroller.adb

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import io.github.muntashirakon.adb.AbsAdbConnectionManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException
import java.security.PrivateKey
import java.security.cert.Certificate
import java.util.concurrent.TimeUnit

/**
 * Android 11+ "Wireless debugging" support, built on libadb-android, which implements the
 * SPAKE2-over-TLS pairing protocol and TLS connections.
 *
 * After pairing, the device is switched into classic TCP mode (`adb tcpip`) so the rest of the
 * app can use its normal ADB connection.
 */
class WirelessDebugging(private val crypto: AdbCrypto) {

    private inner class Manager : AbsAdbConnectionManager() {
        init {
            // Wireless debugging only exists on Android 11 (API 30) and later.
            setApi(Build.VERSION_CODES.R)
            setTimeout(20, TimeUnit.SECONDS)
        }

        override fun getPrivateKey(): PrivateKey = crypto.privateKey
        override fun getCertificate(): Certificate = crypto.certificate()
        override fun getDeviceName(): String = "ADB Controller on ${Build.MODEL}"
    }

    /** Pairs with the device's pairing service. Throws if the device rejects the code. */
    fun pair(host: String, pairingPort: Int, pairingCode: String) {
        Manager().use { manager ->
            if (!manager.pair(host, pairingPort, pairingCode.trim())) {
                throw IOException("The device rejected the pairing. Check the code and try again.")
            }
        }
    }

    /**
     * Connects to a paired device's wireless-debugging port and switches its ADB daemon into
     * TCP mode on [tcpPort]. Returns the daemon's response text.
     */
    fun enableTcpMode(host: String, connectPort: Int, tcpPort: Int = 5555): String {
        Manager().use { manager ->
            if (!manager.connect(host, connectPort)) {
                throw IOException("Couldn't connect to $host:$connectPort")
            }
            val stream = manager.openStream("tcpip:$tcpPort")
            val response = StringBuilder()
            try {
                stream.openInputStream().use { input ->
                    val buffer = ByteArray(256)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        response.append(String(buffer, 0, n, Charsets.UTF_8))
                    }
                }
            } catch (_: IOException) {
                // adbd restarts into TCP mode and drops this connection, which ends the read.
            }
            return response.toString().trim()
        }
    }
}

data class AdbService(
    val name: String,
    val type: Type,
    val host: String,
    val port: Int
) {
    enum class Type { PAIRING, CONNECT }
}

/**
 * Finds devices on the local network that advertise wireless-debugging pairing or connect
 * services over mDNS (the same discovery Android Studio and Shizuku rely on).
 */
class AdbServiceDiscovery(context: Context) {

    private val nsd = context.applicationContext.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val discoveryListeners = mutableListOf<NsdManager.DiscoveryListener>()
    private val pendingResolves = ArrayDeque<Pair<NsdServiceInfo, AdbService.Type>>()
    private var resolving = false
    private var generation = 0
    private val present = mutableSetOf<Pair<String, AdbService.Type>>()
    private val wifi = context.applicationContext.getSystemService(android.net.wifi.WifiManager::class.java)
    private var multicast: android.net.wifi.WifiManager.MulticastLock? = null
    private val lock = Any()

    private val _services = MutableStateFlow<List<AdbService>>(emptyList())
    val services: StateFlow<List<AdbService>> = _services.asStateFlow()

    fun start() {
        synchronized(lock) {
            if (discoveryListeners.isNotEmpty()) return
            // Some Wi-Fi chipsets filter multicast packets while the screen is idle.
            multicast = runCatching {
                wifi?.createMulticastLock("adbcontroller:pairing")?.apply { acquire() }
            }.getOrNull()
            discover(PAIRING_SERVICE, AdbService.Type.PAIRING)
            discover(CONNECT_SERVICE, AdbService.Type.CONNECT)
        }
    }

    fun stop() {
        synchronized(lock) {
            discoveryListeners.forEach { runCatching { nsd.stopServiceDiscovery(it) } }
            discoveryListeners.clear()
            generation++
            present.clear()
            runCatching { multicast?.release() }
            multicast = null
            pendingResolves.clear()
            resolving = false
            _services.value = emptyList()
        }
    }

    private fun discover(serviceType: String, type: AdbService.Type) {
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) {}
            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                synchronized(lock) { discoveryListeners.remove(this) }
            }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}

            override fun onServiceFound(info: NsdServiceInfo) {
                synchronized(lock) {
                    if (this !in discoveryListeners) return
                    present.add(info.serviceName to type)
                    pendingResolves.removeAll { it.first.serviceName == info.serviceName && it.second == type }
                    pendingResolves.addLast(info to type)
                    resolveNext()
                }
            }

            override fun onServiceLost(info: NsdServiceInfo) {
                synchronized(lock) {
                    if (this !in discoveryListeners) return
                    present.remove(info.serviceName to type)
                    pendingResolves.removeAll { it.first.serviceName == info.serviceName && it.second == type }
                    _services.value = _services.value.filterNot { it.name == info.serviceName && it.type == type }
                }
            }
        }
        discoveryListeners += listener
        runCatching { nsd.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener) }
    }

    // NsdManager only resolves one service at a time on older Android versions.
    private fun resolveNext() {
        if (resolving) return
        val (info, type) = pendingResolves.removeFirstOrNull() ?: return
        resolving = true
        val session = generation
        val listener = object : NsdManager.ResolveListener {
            override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) = finishResolve(session, null)

            override fun onServiceResolved(info: NsdServiceInfo) {
                @Suppress("DEPRECATION")
                val host = info.host?.hostAddress
                val service = if (host != null && info.port in 1..65535) {
                    AdbService(info.serviceName, type, host, info.port)
                } else null
                finishResolve(session, service)
            }
        }
        @Suppress("DEPRECATION")
        try {
            nsd.resolveService(info, listener)
        } catch (_: RuntimeException) {
            finishResolve(session, null)
        }
    }

    private fun finishResolve(session: Int, service: AdbService?) {
        synchronized(lock) {
            if (session != generation) return
            if (service != null && (service.name to service.type) in present) {
                _services.value = _services.value
                    .filterNot { it.name == service.name && it.type == service.type } + service
            }
            resolving = false
            resolveNext()
        }
    }

    companion object {
        private const val PAIRING_SERVICE = "_adb-tls-pairing._tcp"
        private const val CONNECT_SERVICE = "_adb-tls-connect._tcp"
    }
}
