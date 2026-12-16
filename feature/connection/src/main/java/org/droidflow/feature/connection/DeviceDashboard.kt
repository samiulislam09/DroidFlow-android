package org.droidflow.feature.connection

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import java.util.Date
import org.droidflow.core.platform.ConnectionManager
import org.droidflow.core.platform.LinkState

@Composable
fun DeviceDashboard(model: DeviceViewModel) {
    val device by model.device.collectAsStateWithLifecycle()
    val manager = model.connections
    val link by manager.link.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val alerts = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("DroidFlow", style = MaterialTheme.typography.headlineLarge)
            Text("Android meets macOS", style = MaterialTheme.typography.titleMedium)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(link.status, style = MaterialTheme.typography.titleLarge)
                    if (!link.ready && link.status.startsWith("Loading")) LinearProgressIndicator()
                    if (link.ready) Pairing(manager, link)
                    link.lastSync?.let {
                        Text("Last acknowledged update · " + DateFormat.getTimeFormat(context).format(Date(it)))
                    }
                }
            }
            if (Build.VERSION.SDK_INT >= 33 &&
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                TextButton(onClick = { alerts.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                    Text("Show connection status and Disconnect in notifications")
                }
            }
            HorizontalDivider()
            Text("This phone", style = MaterialTheme.typography.titleLarge)
            device?.let { info ->
                Text("${info.manufacturer} ${info.model} · Android ${info.androidVersion}")
                val power = if (info.charging == true) " · Charging" else ""
                Text(info.batteryPercent?.let { "Battery $it%$power" } ?: "Battery unavailable")
                Text("Network · ${info.network}")
                Text("Free space · ${info.availableStorage / (1024 * 1024)} MiB")
            } ?: Text("Reading device information…")
        }
    }
}

@Composable
private fun Pairing(manager: ConnectionManager, link: LinkState) {
    var manual by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    val scan = rememberLauncherForActivityResult(ScanContract()) { result ->
        result.contents?.let { manager.review(it, "") }
    }
    val preview = link.preview
    val trusted = link.trusted
    if (link.running) {
        link.phoneFingerprint?.let {
            Text("Compare this phone key on your Mac")
            Text(it, fontFamily = FontFamily.Monospace)
        }
        OutlinedButton(onClick = { manager.disconnect() }) { Text("Disconnect") }
    } else if (preview != null) {
        Text("Mac at ${preview.host}:${preview.port}")
        Text(preview.pin, fontFamily = FontFamily.Monospace)
        Text("Check this fingerprint on your Mac. Pairing shares the device information below until you disconnect.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { manager.connect() }) { Text("Trust and pair") }
            TextButton(onClick = manager::dismiss) { Text("Cancel") }
        }
    } else if (trusted == null) {
        Text("On your Mac, start sharing and choose Pair an Android phone. Use the camera to scan the code on your own Mac.")
        Button(onClick = {
            input = ""
            address = ""
            scan.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE).setBeepEnabled(false).setPrompt("Scan the DroidFlow pairing code"))
        }) { Text("Scan QR code") }
        TextButton(onClick = { manual = !manual }) { Text("Enter code manually") }
        if (manual) {
            OutlinedTextField(
                value = input, onValueChange = { input = it.take(2048) },
                label = { Text("Private pairing code") }, visualTransformation = PasswordVisualTransformation(),
            )
            OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Mac IPv4 address (optional)") })
            Button(onClick = {
                manager.review(input, address.trim())
                input = ""
                address = ""
            }) { Text("Review Mac") }
        }
    } else {
        Text("Find the trusted Mac on this network or enter its current IP and port.")
        OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("IP:port (optional)") })
        Button(onClick = { manager.connect(address.trim()) }) { Text("Connect") }
    }
    if (trusted != null) {
        Text("Trusted Mac", style = MaterialTheme.typography.titleSmall)
        Text(trusted.pin, fontFamily = FontFamily.Monospace)
        TextButton(onClick = manager::forget) { Text("Forget Mac and disconnect") }
    }
}
