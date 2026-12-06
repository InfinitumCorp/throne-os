package com.infinitum.throne.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infinitum.throne.core.fleet.FleetDevice
import com.infinitum.throne.core.fleet.FleetHealth
import com.infinitum.throne.core.fleet.FleetState
import com.infinitum.throne.core.fleet.ThreatLevel

/*
 * Fleet Health Console building blocks. The house rule holds: white field, ink
 * glyphs and labels first, colour never carries meaning on its own. Threat is
 * drawn as glyph plus label (outlined circle = CLEAR, half-filled = WATCH,
 * filled ring with a core dot = ALERT); the only tinted element is the alert
 * hairline, which echoes the label rather than replacing it.
 */

/** Hairline used by console cards; slightly cooler than ThroneLine per design tokens. */
val FleetHairline = Color(0xFFD6DCE1)

private val CardShape = RoundedCornerShape(20.dp)
private val PillShape = RoundedCornerShape(50)

/** Summary strip: count chips for ONLINE / OFFLINE / WATCH / ALERT across the fleet. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FleetSummaryStrip(state: FleetState, modifier: Modifier = Modifier) {
    val summary = state.summary()
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FleetChip("${summary.online} ONLINE")
        FleetChip("${summary.offline} OFFLINE")
        if (summary.watch > 0) FleetChip("${summary.watch} WATCH")
        if (summary.alert > 0) FleetChip("${summary.alert} ALERT", emphasized = true)
    }
}

@Composable
private fun FleetChip(text: String, emphasized: Boolean = false) {
    Box(
        Modifier
            .clip(PillShape)
            .background(if (emphasized) ThroneInk else IosFieldFill)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text,
            style = IosText.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
            color = if (emphasized) Color.White else ThroneInk,
        )
    }
}

/** One white rounded device tile with status, metrics, threat pill and acknowledge action. */
@Composable
fun FleetDeviceCard(
    device: FleetDevice,
    acknowledged: Boolean,
    onAcknowledge: () -> Unit,
    modifier: Modifier = Modifier,
    lastSeenLabel: String? = null,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(Color.White)
            .border(1.dp, FleetHairline, CardShape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(device.name, style = IosText.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold))
                Text(
                    "${device.model} · ${device.platform.uppercase()}",
                    style = IosText.copy(fontSize = 13.sp),
                    color = ThroneMuted,
                )
            }
            FleetRoleTag(device.role)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            IosStatusDot(device.agentOnline)
            Text(
                when {
                    device.agentOnline -> "AGENT ONLINE"
                    lastSeenLabel != null -> "AGENT OFFLINE · $lastSeenLabel"
                    else -> "AGENT OFFLINE"
                },
                style = IosText.copy(fontSize = 12.sp, letterSpacing = 0.6.sp),
                color = ThroneMuted,
            )
        }
        MetricRow("Battery", FleetHealth.batteryLabel(device.batteryPct))
        MetricRow("Storage", FleetHealth.storageLabel(device.storageFreeMb, device.totalStorageMb))
        MetricRow("Uptime", FleetHealth.uptimeLabel(device.uptimeMin))
        MetricRow("VPN", if (device.vpnActive) "ON" else "OFF")
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            FleetThreatPill(device.threatLevel, borderColor = if (device.threatLevel == ThreatLevel.ALERT) ThroneInk else null)
            when {
                device.threatLevel != ThreatLevel.CLEAR && !acknowledged ->
                    AcknowledgePill(onClick = onAcknowledge)
                acknowledged ->
                    Text("ACKNOWLEDGED", style = IosText.copy(fontSize = 12.sp, letterSpacing = 0.8.sp), color = ThroneMuted)
                else -> Unit
            }
        }
    }
}

@Composable
private fun FleetRoleTag(role: String) {
    Box(
        Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(IosFieldFill)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(role.uppercase(), style = IosText.copy(fontSize = 11.sp, letterSpacing = 1.sp), color = ThroneMuted)
    }
}

@Composable
private fun MetricRow(label: String, value: String?) {
    if (value == null) return
    Row(Modifier.fillMaxWidth()) {
        Text(label, style = IosText.copy(fontSize = 15.sp), color = ThroneMuted, modifier = Modifier.weight(1f))
        Text(value, style = IosText.copy(fontSize = 15.sp), textAlign = TextAlign.End)
    }
}

@Composable
fun FleetThreatPill(level: ThreatLevel, modifier: Modifier = Modifier, borderColor: Color? = null) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .clip(PillShape)
            .let { base -> if (borderColor == null) base else base.border(1.dp, borderColor, PillShape) }
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        ThreatGlyph(level)
        Text(
            level.label,
            style = IosText.copy(
                fontSize = 13.sp,
                fontWeight = if (level == ThreatLevel.ALERT) FontWeight.Bold else FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
            ),
        )
    }
}

@Composable
private fun ThreatGlyph(level: ThreatLevel) {
    Canvas(Modifier.size(14.dp)) {
        val stroke = Stroke(width = 1.4.dp.toPx())
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension / 2f - stroke.width
        val topLeft = Offset(center.x - radius, center.y - radius)
        val circle = Size(radius * 2f, radius * 2f)
        when (level) {
            ThreatLevel.CLEAR -> drawCircle(ThroneInk, radius = radius, center = center, style = stroke)
            ThreatLevel.WATCH -> {
                drawCircle(ThroneInk, radius = radius, center = center, style = stroke)
                drawArc(
                    ThroneInk,
                    startAngle = -90f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = topLeft,
                    size = circle,
                )
            }
            ThreatLevel.ALERT -> {
                drawCircle(ThroneInk, radius = radius, center = center, style = stroke)
                drawCircle(ThroneInk, radius = radius * 0.45f, center = center)
            }
        }
    }
}

/** 44dp-minimum pill so the acknowledge action passes touch-target rules. */
@Composable
private fun AcknowledgePill(onClick: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = 44.dp)
            .clip(PillShape)
            .background(IosFieldFill)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "ACKNOWLEDGE",
            style = IosText.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp),
        )
    }
}
