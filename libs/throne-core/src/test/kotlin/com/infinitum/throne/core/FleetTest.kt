package com.infinitum.throne.core

import com.infinitum.throne.core.fleet.FleetFormatException
import com.infinitum.throne.core.fleet.FleetHealth
import com.infinitum.throne.core.fleet.FleetState
import com.infinitum.throne.core.fleet.ThreatLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Fleet Health Console model checks against the exact document the Windows console and
 * the iOS companion ship with, byte for byte.
 */
class FleetTest {

    private fun seed(): String =
        javaClass.getResourceAsStream("/fleet/fleet-seed.json")!!.bufferedReader().readText()

    @Test
    fun parsesBundledSeed() {
        val state = FleetHealth.parse(seed())
        assertEquals(FleetState.SCHEMA, state.schema)
        assertEquals("THRONE][OS", state.fleet)
        assertEquals(4, state.devices.size)
        val phone = state.devices.first { it.id == "throne-phone-km4" }
        assertEquals("THRONE PHONE", phone.name)
        assertEquals(ThreatLevel.CLEAR, phone.threatLevel)
        assertEquals(true, phone.vpnActive)
    }

    @Test
    fun summaryCountsConnectionAndThreat() {
        val summary = FleetHealth.parse(seed()).summary()
        assertEquals(3, summary.online)
        assertEquals(1, summary.offline)
        assertEquals(1, summary.watch)
        assertEquals(1, summary.alert)
        assertEquals(4, summary.total)
    }

    @Test
    fun formatsMilliUnitsForHumans() {
        val phone = FleetHealth.parse(seed()).devices.first { it.id == "throne-phone-km4" }
        assertEquals("41.2 GB of 128 GB", FleetHealth.storageLabel(phone.storageFreeMb, phone.totalStorageMb))
        assertEquals("37.5 h up", FleetHealth.uptimeLabel(phone.uptimeMin))
        assertEquals("82% battery", FleetHealth.batteryLabel(phone.batteryPct))
    }

    @Test
    fun formatsWholeGigabytesWithoutDecimals() {
        val rack = FleetHealth.parse(seed()).devices.first { it.id == "throne-rack" }
        assertEquals("8210.5 GB of 16384 GB", FleetHealth.storageLabel(rack.storageFreeMb, rack.totalStorageMb))
    }

    @Test
    fun labelsAreNullWhenUnreported() {
        assertNull(FleetHealth.storageLabel(null, null))
        assertNull(FleetHealth.uptimeLabel(null))
        assertNull(FleetHealth.batteryLabel(null))
    }

    @Test
    fun rejectsUnknownSchema() {
        assertThrows(FleetFormatException::class.java) {
            FleetHealth.parse(seed().replace("\"schema\":\"fleet-health.v1\"", "\"schema\":\"fleet-health.v2\""))
        }
    }

    @Test
    fun rejectsBadThreatLevel() {
        assertThrows(FleetFormatException::class.java) {
            FleetHealth.parse(seed().replace("\"threatLevel\":\"watch\"", "\"threatLevel\":\"panic\""))
        }
    }

    @Test
    fun rejectsBatteryOutOfRange() {
        assertThrows(FleetFormatException::class.java) {
            FleetHealth.parse(seed().replace("\"batteryPct\":82", "\"batteryPct\":101"))
        }
    }

    @Test
    fun rejectsDuplicateDeviceIds() {
        assertThrows(FleetFormatException::class.java) {
            FleetHealth.parse(seed().replaceFirst("\"throne-book\"", "\"throne-phone-km4\""))
        }
    }

    @Test
    fun rejectsStorageAboveTotal() {
        assertThrows(FleetFormatException::class.java) {
            FleetHealth.parse(seed().replace("\"storageFreeMb\":326349", "\"storageFreeMb\":9999999"))
        }
    }

    @Test
    fun rejectsUnexpectedUnits() {
        assertThrows(FleetFormatException::class.java) {
            FleetHealth.parse(seed().replace("\"uptime\":\"MIN\"", "\"uptime\":\"H\""))
        }
    }

    @Test
    fun threatParsesCaseInsensitive() {
        assertEquals(ThreatLevel.ALERT, ThreatLevel.parse(" alert "))
        assertEquals(ThreatLevel.WATCH, ThreatLevel.parse("Watch"))
    }
}
