package com.infinitum.throne.core.fleet

import org.json.JSONObject

/**
 * How a device's hardening agent rates the device right now. The console never
 * derives these levels itself: an agent publishes them and this layer only carries them.
 */
enum class ThreatLevel(val label: String) {
    CLEAR("CLEAR"),
    WATCH("WATCH"),
    ALERT("ALERT"),
    ;

    companion object {
        fun parse(raw: String): ThreatLevel {
            val name = raw.trim().uppercase()
            return entries.firstOrNull { it.name == name }
                ?: throw FleetFormatException("Unknown threat level \"$raw\".")
        }
    }
}

/** One managed THRONE device as its agent last reported it. */
data class FleetDevice(
    val id: String,
    val name: String,
    val model: String,
    val platform: String,
    val role: String,
    val agentOnline: Boolean,
    val lastSeenIso: String,
    val batteryPct: Int?,
    val storageFreeMb: Long?,
    val totalStorageMb: Long?,
    val uptimeMin: Long?,
    val vpnActive: Boolean,
    val threatLevel: ThreatLevel,
)

data class FleetSummary(
    val online: Int,
    val offline: Int,
    val watch: Int,
    val alert: Int,
) {
    /** Devices that exist in the fleet regardless of connection state. */
    val total: Int get() = online + offline
}

data class FleetState(
    val schema: String,
    val fleet: String,
    val devices: List<FleetDevice>,
) {
    /** Counts by connection state and by non-clear threat, as the summary strip shows them. */
    fun summary(): FleetSummary {
        var online = 0
        var offline = 0
        var watch = 0
        var alert = 0
        for (device in devices) {
            if (device.agentOnline) online++ else offline++
            when (device.threatLevel) {
                ThreatLevel.WATCH -> watch++
                ThreatLevel.ALERT -> alert++
                ThreatLevel.CLEAR -> Unit
            }
        }
        return FleetSummary(online, offline, watch, alert)
    }

    companion object {
        const val SCHEMA = "fleet-health.v1"
    }
}

class FleetFormatException(message: String) : Exception(message)

/**
 * Parser and human formatting for the fleet-health.v1 document shared with the Windows
 * console and the iOS companion.
 *
 * Quantities travel as integer milli-units (battery percent, storage megabytes, uptime
 * minutes) so every platform parses identical bytes; conversion happens only at render
 * time through [storageLabel], [uptimeLabel] and [batteryLabel]. Formatting is pinned to
 * US locale so tests do not depend on the host's regional settings.
 */
object FleetHealth {

    private val ID = Regex("[a-z0-9]+(?:-[a-z0-9]+)*")
    private val ISO_MINUTE = Regex("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}")
    private val PLATFORMS = setOf("android", "ios", "windows", "linux")
    private val ROLES = setOf("phone", "book", "tower", "rack")

    fun parse(json: String): FleetState {
        val root = try {
            JSONObject(json)
        } catch (_: Exception) {
            throw FleetFormatException("Fleet document is not valid JSON.")
        }
        val schema = root.optString("schema").trim()
        if (schema != FleetState.SCHEMA) throw FleetFormatException("Unsupported fleet schema \"$schema\".")
        units(root.optJSONObject("units"))
        val fleet = root.optString("fleet").trim()
        if (fleet.isEmpty() || fleet.length > 80) throw FleetFormatException("Bad fleet name.")
        val array = root.optJSONArray("devices") ?: throw FleetFormatException("Fleet has no devices array.")
        if (array.length() == 0) throw FleetFormatException("Fleet is empty.")
        val devices = ArrayList<FleetDevice>(array.length())
        val seen = HashSet<String>()
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: throw FleetFormatException("Device $index is not an object.")
            devices += device(item, index, seen)
        }
        return FleetState(schema, fleet, devices)
    }

    private fun units(units: JSONObject?) {
        if (units == null) throw FleetFormatException("The units block is missing.")
        val battery = units.optString("battery")
        val storage = units.optString("storage")
        val uptime = units.optString("uptime")
        if (battery != "PCT" || storage != "MB" || uptime != "MIN") {
            throw FleetFormatException("Unexpected units block; expected PCT/MB/MIN.")
        }
    }

    private fun device(item: JSONObject, index: Int, seen: MutableSet<String>): FleetDevice {
        val id = item.optString("id").trim()
        if (!ID.matches(id)) throw FleetFormatException("Device $index has a bad id.")
        if (!seen.add(id)) throw FleetFormatException("Duplicate device id \"$id\".")
        val name = item.optString("name").trim()
        if (name.isEmpty() || name.length > 80) throw FleetFormatException("Device $index has a bad name.")
        val model = item.optString("model").trim()
        if (model.isEmpty() || model.length > 80) throw FleetFormatException("Device $index has a bad model.")
        val platform = item.optString("platform").trim().lowercase()
        if (platform !in PLATFORMS) throw FleetFormatException("Device $index has an unknown platform \"$platform\".")
        val role = item.optString("role").trim().lowercase()
        if (role !in ROLES) throw FleetFormatException("Device $index has an unknown role \"$role\".")
        val lastSeenIso = item.optString("lastSeenIso").trim()
        if (!ISO_MINUTE.containsMatchIn(lastSeenIso)) throw FleetFormatException("Device $index has a bad timestamp.")
        val agentOnline = item.optBoolean("agentOnline")
        val vpnActive = item.optBoolean("vpnActive")
        val batteryPct = optIntRange(item, "batteryPct", 0, 100, index)
        val storageFreeMb = optNonNegative(item, "storageFreeMb", index)
        val totalStorageMb = optNonNegative(item, "totalStorageMb", index)
        if (storageFreeMb != null && totalStorageMb != null && storageFreeMb > totalStorageMb) {
            throw FleetFormatException("Device $index reports more free storage than total storage.")
        }
        val uptimeMin = optNonNegative(item, "uptimeMin", index)
        val threatLevel = ThreatLevel.parse(item.optString("threatLevel"))
        return FleetDevice(
            id = id,
            name = name,
            model = model,
            platform = platform,
            role = role,
            agentOnline = agentOnline,
            lastSeenIso = lastSeenIso,
            batteryPct = batteryPct,
            storageFreeMb = storageFreeMb,
            totalStorageMb = totalStorageMb,
            uptimeMin = uptimeMin,
            vpnActive = vpnActive,
            threatLevel = threatLevel,
        )
    }

    private fun optIntRange(item: JSONObject, key: String, min: Int, max: Int, index: Int): Int? {
        if (!item.has(key) || item.isNull(key)) return null
        val raw = item.optLong(key, Long.MIN_VALUE)
        if (raw < min || raw > max) throw FleetFormatException("Device $index has $key out of range.")
        return raw.toInt()
    }

    private fun optNonNegative(item: JSONObject, key: String, index: Int): Long? {
        if (!item.has(key) || item.isNull(key)) return null
        val raw = item.optLong(key, -1L)
        if (raw < 0) throw FleetFormatException("Device $index has negative $key.")
        return raw
    }

    /** "41.2 GB of 128 GB" or null when the device reports no storage figures. */
    fun storageLabel(storageFreeMb: Long?, totalStorageMb: Long?): String? {
        val free = storageFreeMb ?: return null
        val freeGb = free / 1024.0
        return if (totalStorageMb == null) {
            "${number(freeGb)} GB free"
        } else {
            "${number(freeGb)} GB of ${number(totalStorageMb / 1024.0)} GB"
        }
    }

    /** "37.5 h up" or null when unknown. */
    fun uptimeLabel(uptimeMin: Long?): String? {
        val minutes = uptimeMin ?: return null
        return "${number(minutes / 60.0)} h up"
    }

    /** "82% battery" or null when the device has no battery. */
    fun batteryLabel(batteryPct: Int?): String? = batteryPct?.let { "$it% battery" }

    /** Whole numbers stay whole; fractions keep one decimal. */
    private fun number(value: Double): String =
        if (value == value.toLong().toDouble()) value.toLong().toString()
        else String.format(java.util.Locale.US, "%.1f", value)
}
