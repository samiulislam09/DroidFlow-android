package org.droidflow.core.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.StatFs
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class DeviceSnapshot(
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val batteryPercent: Int?,
    val charging: Boolean?,
    val network: String,
    val availableStorage: Long,
)

@Singleton
class DeviceInfoRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun observe(): Flow<DeviceSnapshot> = callbackFlow {
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        val battery = AtomicReference<Intent?>(null)
        fun snapshot() {
            val batteryIntent = battery.get()
            val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1) ?: -1
            val caps = connectivity.getNetworkCapabilities(connectivity.activeNetwork)
            val network = when {
                caps == null -> "Offline"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
                else -> "Other"
            }
            trySend(
                DeviceSnapshot(
                    manufacturer = Build.MANUFACTURER,
                    model = Build.MODEL,
                    androidVersion = Build.VERSION.RELEASE,
                    batteryPercent = if (level >= 0 && scale > 0) level * 100 / scale else null,
                    charging = plugged.takeIf { it >= 0 }?.let { it != 0 },
                    network = network,
                    availableStorage = StatFs(context.filesDir.path).availableBytes,
                ),
            )
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                battery.set(intent)
                snapshot()
            }
        }
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        // BATTERY_CHANGED is a protected system broadcast on API 31/32.
        val stickyBattery = if (Build.VERSION.SDK_INT >= 33) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(receiver, filter)
        }
        battery.set(stickyBattery)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = snapshot()
            override fun onLost(network: Network) = snapshot()
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) = snapshot()
        }
        try {
            connectivity.registerDefaultNetworkCallback(callback)
        } catch (error: RuntimeException) {
            context.unregisterReceiver(receiver)
            close(error)
            return@callbackFlow
        }
        snapshot()
        awaitClose {
            context.unregisterReceiver(receiver)
            connectivity.unregisterNetworkCallback(callback)
        }
    }
}
