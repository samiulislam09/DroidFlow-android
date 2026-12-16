package org.droidflow.feature.connection

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun DeviceDashboard(model: DeviceViewModel) {
    val device by model.device.collectAsStateWithLifecycle()
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("DroidFlow", style = MaterialTheme.typography.headlineLarge)
            Text("Android meets macOS", style = MaterialTheme.typography.titleMedium)
            HorizontalDivider()
            Text("This phone", style = MaterialTheme.typography.titleLarge)
            device?.let { info ->
                Text("${info.manufacturer} ${info.model}")
                Text("Android ${info.androidVersion}")
                Text(info.batteryPercent?.let { "Battery: $it%" } ?: "Battery: unavailable")
                Text("Network: ${info.network}")
                Text("Available app storage: ${info.availableStorage / (1024 * 1024)} MiB")
            } ?: Text("Reading device information…")
            HorizontalDivider()
            Text("Development checkpoint", style = MaterialTheme.typography.titleMedium)
            Text("Secure pairing and Mac connectivity are the next implementation phase. No Mac is connected.")
        }
    }
}
