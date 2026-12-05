package com.devmode.unlocker.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.provider.Settings
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.util.concurrent.TimeUnit

data class CapabilityReport(
    val writeSecureSettingsGranted: Boolean = false,
    val isRootAvailable: Boolean = false,
    val suPath: String = "Not found",
    val suIdOutput: String = "su command failed or missing",
    val adbEnabled: Int = -1,
    val adbWifiEnabled: Int = -1,
    val devSettingsEnabled: Int = -1,
    val propServicePort: String = "unset",
    val propPersistPort: String = "unset",
    val propInitAdBd: String = "unset",
    val deviceIp: String = "Unknown",
    /** The port network ADB is answering on, or null if it is closed. */
    val openAdbPort: Int? = null,
    val probeTimestamp: Long = 0L
)

/** Android's debugging switches: 1 is on, 0 is off, -1 is not set. */
data class DebugSettings(
    val adbEnabled: Int,
    val adbWifiEnabled: Int,
    val devSettingsEnabled: Int
)

data class FactoryActivityInfo(
    val packageName: String,
    val activityName: String,
    val label: String,
    val isExported: Boolean
)

data class ShellResult(
    val exitCode: Int,
    val stdout: String,
    val stderr: String
)

object NetworkAdbManager {

    private const val TAG = "NetworkAdbMgr"
    const val DEFAULT_ADB_PORT = 5555

    /**
     * Executes a shell command with a specified timeout and returns stdout, stderr, and exit code.
     */
    suspend fun runShellCommand(command: String, timeoutMs: Long = 3000): ShellResult = withContext(Dispatchers.IO) {
        return@withContext try {
            val process = Runtime.getRuntime().exec(arrayOf("sh", "-c", command))
            val stdoutBuilder = StringBuilder()
            val stderrBuilder = StringBuilder()

            val stdoutReader = BufferedReader(InputStreamReader(process.inputStream))
            val stderrReader = BufferedReader(InputStreamReader(process.errorStream))

            val exited = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
            } else {
                process.waitFor()
                true
            }

            if (!exited) {
                process.destroy()
                return@withContext ShellResult(-1, "", "Timeout after ${timeoutMs}ms")
            }

            var line: String?
            while (stdoutReader.readLine().also { line = it } != null) {
                stdoutBuilder.append(line).append("\n")
            }
            while (stderrReader.readLine().also { line = it } != null) {
                stderrBuilder.append(line).append("\n")
            }

            ShellResult(process.exitValue(), stdoutBuilder.toString().trim(), stderrBuilder.toString().trim())
        } catch (e: Exception) {
            ShellResult(-1, "", e.message ?: "Execution error")
        }
    }

    /**
     * Checks if the su binary exists and if root permission can be obtained via `su -c id`.
     */
    suspend fun probeRoot(): Pair<Boolean, Pair<String, String>> = withContext(Dispatchers.IO) {
        val whichResult = runShellCommand("which su", 2000)
        val suPath = if (whichResult.exitCode == 0 && whichResult.stdout.isNotBlank()) {
            whichResult.stdout.trim()
        } else {
            "Not found"
        }

        val suIdResult = runShellCommand("su -c id", 2500)
        val isRoot = suIdResult.exitCode == 0 && (suIdResult.stdout.contains("uid=0") || suIdResult.stdout.contains("root"))
        val idOutput = if (suIdResult.exitCode == 0) {
            suIdResult.stdout.trim()
        } else {
            suIdResult.stderr.ifBlank { "Exit code ${suIdResult.exitCode}" }
        }

        Pair(isRoot, Pair(suPath, idOutput))
    }

    /**
     * Reads a system property via `getprop` or reflection.
     */
    suspend fun getSystemProperty(key: String): String = withContext(Dispatchers.IO) {
        val shell = runShellCommand("getprop $key", 1000)
        if (shell.exitCode == 0 && shell.stdout.isNotBlank()) {
            return@withContext shell.stdout.trim()
        }
        return@withContext try {
            val c = Class.forName("android.os.SystemProperties")
            val m = c.getMethod("get", String::class.java, String::class.java)
            (m.invoke(null, key, "unset") as? String) ?: "unset"
        } catch (_: Exception) {
            "unset"
        }
    }

    /**
     * Tests whether a TCP port can be connected to.
     */
    suspend fun testTcpPort(host: String, port: Int = 5555, timeoutMs: Int = 800): Boolean = withContext(Dispatchers.IO) {
        if (host.isBlank() || host.contains("No ") || host.contains("Unknown") || host.contains("Disconnected")) {
            return@withContext false
        }
        return@withContext try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), timeoutMs)
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    fun readDebugSettings(context: Context): DebugSettings {
        fun read(name: String) = try {
            Settings.Global.getInt(context.contentResolver, name, -1)
        } catch (_: Exception) {
            -1
        }
        return DebugSettings(
            adbEnabled = read(Settings.Global.ADB_ENABLED),
            adbWifiEnabled = read("adb_wifi_enabled"),
            devSettingsEnabled = read(Settings.Global.DEVELOPMENT_SETTINGS_ENABLED)
        )
    }

    /** Ports ADB may use on this TV: not every manufacturer uses the standard 5555. */
    suspend fun adbPortCandidates(): List<Int> =
        (listOf(DEFAULT_ADB_PORT) + listOf("service.adb.tcp.port", "persist.adb.tcp.port")
            .mapNotNull { getSystemProperty(it).toIntOrNull() })
            .filter { it in 1..65535 }
            .distinct()

    /** The first of [ports] that accepts connections on this TV, or null. */
    suspend fun findOpenPort(ports: List<Int>): Int? {
        val ip = getDeviceIpAddress()
        return ports.firstOrNull { testTcpPort(ip, it, 600) || testTcpPort("127.0.0.1", it, 600) }
    }

    /**
     * Discovers active Wi-Fi or Ethernet IPv4 address.
     */
    fun getDeviceIpAddress(): String {
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return "No Network"
            var fallbackIp: String? = null

            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback) continue
                val name = iface.name.lowercase()
                val isPreferred = name.startsWith("wlan") || name.startsWith("eth") || name.startsWith("en")

                for (addr in iface.inetAddresses) {
                    if (!addr.isLoopbackAddress && addr is Inet4Address) {
                        val ip = addr.hostAddress ?: continue
                        if (isPreferred) {
                            return ip
                        }
                        if (fallbackIp == null) {
                            fallbackIp = ip
                        }
                    }
                }
            }
            fallbackIp ?: "Disconnected"
        } catch (_: Exception) {
            "Unknown"
        }
    }

    /**
     * Runs the full Capability Probe:
     * - WRITE_SECURE_SETTINGS granted
     * - Root: su -c id and which su
     * - Settings.Global adb_enabled, adb_wifi_enabled, development_settings_enabled
     * - Properties via getprop: service.adb.tcp.port, persist.adb.tcp.port, init.svc.adbd
     * - Device IP address
     * - Socket test on every port ADB may use
     */
    suspend fun runCapabilityProbe(context: Context): CapabilityReport = withContext(Dispatchers.IO) {
        val hasWriteSecure = context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED
        val (isRoot, rootDetails) = probeRoot()
        val (suPath, suId) = rootDetails

        val settings = readDebugSettings(context)

        val propServicePort = getSystemProperty("service.adb.tcp.port")
        val propPersistPort = getSystemProperty("persist.adb.tcp.port")
        val propInitAdBd = getSystemProperty("init.svc.adbd")

        val ip = getDeviceIpAddress()
        val openPort = findOpenPort(adbPortCandidates())

        CapabilityReport(
            writeSecureSettingsGranted = hasWriteSecure,
            isRootAvailable = isRoot,
            suPath = suPath,
            suIdOutput = suId,
            adbEnabled = settings.adbEnabled,
            adbWifiEnabled = settings.adbWifiEnabled,
            devSettingsEnabled = settings.devSettingsEnabled,
            propServicePort = propServicePort,
            propPersistPort = propPersistPort,
            propInitAdBd = propInitAdBd,
            deviceIp = ip,
            openAdbPort = openPort,
            probeTimestamp = System.currentTimeMillis()
        )
    }

    /**
     * Factory Menu Discovery:
     * Lists installed packages and exported activities matching:
     * factory, mstar, cvte, tvmenu, engineer, servicemenu, servicemode.
     * Anything that could erase or reflash the TV is never offered.
     */
    fun discoverFactoryActivities(context: Context): List<FactoryActivityInfo> {
        val keywords = listOf("factory", "mstar", "cvte", "tvmenu", "engineer", "servicemenu", "servicemode")
        val dangerous = listOf("reset", "wipe", "erase", "format", "clear", "recovery", "upgrade", "update", "restore")
        val pm = context.packageManager
        val results = mutableListOf<FactoryActivityInfo>()

        try {
            val packages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(PackageManager.GET_ACTIVITIES.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledPackages(PackageManager.GET_ACTIVITIES)
            }

            for (pkg in packages) {
                val activities = pkg.activities ?: continue
                for (act in activities) {
                    val actName = act.name.lowercase()
                    val pkgName = pkg.packageName.lowercase()

                    val matchesKeyword = keywords.any { kw ->
                        actName.contains(kw) || pkgName.contains(kw)
                    }

                    // Android refuses to open activities that are not exported, so leave them out.
                    if (matchesKeyword && act.exported && dangerous.none { actName.contains(it) }) {
                        val label = try {
                            act.loadLabel(pm).toString()
                        } catch (_: Exception) {
                            act.name.substringAfterLast('.')
                        }

                        results.add(
                            FactoryActivityInfo(
                                packageName = pkg.packageName,
                                activityName = act.name,
                                label = if (label.isNotBlank() && label != act.name) {
                                    "$label (${act.name.substringAfterLast('.')})"
                                } else {
                                    act.name.substringAfterLast('.')
                                },
                                isExported = act.exported
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error querying factory activities: ${e.message}")
        }

        return results.distinctBy { "${it.packageName}/${it.activityName}" }
    }

    /**
     * NsdManager discovery for Android 11+ Wireless Debugging
     * (_adb-tls-connect._tcp and _adb-tls-pairing._tcp).
     */
    fun startWirelessAdbNsdDiscovery(context: Context, onPortDiscovered: (Int) -> Unit): NsdManager.DiscoveryListener? {
        val nsdManager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return null

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String?) {
                Log.d(TAG, "NSD discovery started for $serviceType")
            }

            override fun onServiceFound(serviceInfo: NsdServiceInfo?) {
                if (serviceInfo == null) return
                Log.d(TAG, "NSD service found: ${serviceInfo.serviceName} (${serviceInfo.serviceType})")

                try {
                    nsdManager.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                        override fun onResolveFailed(serviceInfo: NsdServiceInfo?, errorCode: Int) {
                            Log.w(TAG, "NSD resolve failed for ${serviceInfo?.serviceName}: error $errorCode")
                        }

                        override fun onServiceResolved(resolvedInfo: NsdServiceInfo?) {
                            // Other devices on the network advertise this service too.
                            if (resolvedInfo != null && resolvedInfo.host?.hostAddress == getDeviceIpAddress()) {
                                val port = resolvedInfo.port
                                Log.d(TAG, "NSD Wireless ADB Port Resolved: $port")
                                onPortDiscovered(port)
                            }
                        }
                    })
                } catch (e: Exception) {
                    Log.e(TAG, "Resolve exception: ${e.message}")
                }
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo?) {
                Log.d(TAG, "NSD service lost: ${serviceInfo?.serviceName}")
            }

            override fun onDiscoveryStopped(serviceType: String?) {
                Log.d(TAG, "NSD discovery stopped for $serviceType")
            }

            override fun onStartDiscoveryFailed(serviceType: String?, errorCode: Int) {
                Log.w(TAG, "NSD start discovery failed for $serviceType: error $errorCode")
            }

            override fun onStopDiscoveryFailed(serviceType: String?, errorCode: Int) {
                Log.w(TAG, "NSD stop discovery failed for $serviceType: error $errorCode")
            }
        }

        try {
            nsdManager.discoverServices("_adb-tls-connect._tcp", NsdManager.PROTOCOL_DNS_SD, listener)
            return listener
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initiate NSD discovery: ${e.message}")
            return null
        }
    }
}
