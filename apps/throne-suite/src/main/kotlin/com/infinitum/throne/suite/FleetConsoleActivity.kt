package com.infinitum.throne.suite

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.infinitum.throne.core.fleet.FleetDevice
import com.infinitum.throne.core.fleet.FleetHealth
import com.infinitum.throne.core.fleet.FleetState
import com.infinitum.throne.ui.FleetDeviceCard
import com.infinitum.throne.ui.FleetSummaryStrip
import com.infinitum.throne.ui.IosEmpty
import com.infinitum.throne.ui.IosFooter
import com.infinitum.throne.ui.IosGroup
import com.infinitum.throne.ui.IosScreen
import com.infinitum.throne.ui.IosSectionHeader
import com.infinitum.throne.ui.ThroneTheme
import java.time.Duration
import java.time.OffsetDateTime

/**
 * Fleet Health Console: one offline screen showing every THRONE device the phone
 * knows about, with its agent connection state and threat level. Data ships in the
 * APK as fleet-seed.json (schema fleet-health.v1) until a live agent relay exists;
 * parsing lives in throne-core so Windows and iOS reuse the same rules.
 *
 * Acknowledgements are device-local (this phone's user silencing an alert they saw)
 * and persist in plain SharedPreferences because they contain no secret material.
 */
class FleetConsoleActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt()),
            navigationBarStyle = SystemBarStyle.light(0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt()),
        )
        val state = loadState()
        val storedAcks = readAcknowledged()
        setContent {
            ThroneTheme {
                ConsoleScreen(
                    state = state,
                    initialAcks = storedAcks,
                    onAcknowledge = ::persistAcknowledged,
                )
            }
        }
    }

    private fun loadState(): FleetState? = try {
        assets.open("fleet-seed.json").bufferedReader().use { reader ->
            FleetHealth.parse(reader.readText())
        }
    } catch (_: Exception) {
        null
    }

    private fun readAcknowledged(): Set<String> =
        getSharedPreferences(PREFS, Context.MODE_PRIVATE).getStringSet(KEY_ACKED, null)?.toSet() ?: emptySet()

    private fun persistAcknowledged(deviceId: String) {
        getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_ACKED, readAcknowledged() + deviceId)
            .apply()
    }

    private companion object {
        const val PREFS = "throne.fleet.console"
        const val KEY_ACKED = "ackedIds"
    }
}

@Composable
private fun ConsoleScreen(
    state: FleetState?,
    initialAcks: Set<String>,
    onAcknowledge: (String) -> Unit,
) {
    var acknowledged by remember { mutableStateOf(initialAcks) }
    IosScreen(title = "Fleet Health Console™") {
        when {
            state == null -> item(key = "error") {
                IosGroup { IosEmpty("The fleet document failed to load or verify.") }
            }
            else -> {
                item(key = "summary") { FleetSummaryStrip(state = state, modifier = Modifier.padding(bottom = 6.dp)) }
                item(key = "devices-header") { IosSectionHeader("Devices") }
                items(state.devices, key = { it.id }) { device ->
                    DeviceBlock(
                        device = device,
                        acknowledged = device.id in acknowledged,
                        onAcknowledge = { id ->
                            if (!acknowledged.contains(id)) {
                                acknowledged = acknowledged + id
                                onAcknowledge(id)
                            }
                        },
                    )
                }
                item(key = "footer") {
                    IosFooter("Every THRONE PHONE, Book, Tower and Rack reports through its on-device agent. Nothing on this screen leaves your fleet.")
                    IosFooter("AI-powered. Blockchain-governed™.")
                }
            }
        }
    }
}

@Composable
private fun DeviceBlock(device: FleetDevice, acknowledged: Boolean, onAcknowledge: (String) -> Unit) {
    FleetDeviceCard(
        device = device,
        acknowledged = acknowledged,
        onAcknowledge = { onAcknowledge(device.id) },
        lastSeenLabel = remember(device.lastSeenIso) { lastSeenLabel(device.lastSeenIso) },
        modifier = Modifier.padding(bottom = 12.dp),
    )
}

/** Human phrase for how stale an offline device's last report is; empty on parse failure. */
private fun lastSeenLabel(iso: String): String = try {
    val minutes = Duration.between(OffsetDateTime.parse(iso), OffsetDateTime.now()).toMinutes()
    when {
        minutes < 1 -> "seen just now"
        minutes < 60 -> "seen ${minutes}m ago"
        minutes < 48 * 60 -> "seen ${minutes / 60}h ago"
        else -> "seen ${minutes / (24 * 60)}d ago"
    }
} catch (_: Exception) {
    ""
}
