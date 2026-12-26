package com.example.parkcar.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.parkcar.model.AssistantLevel
import com.example.parkcar.model.CarPaint
import com.example.parkcar.model.DrivingControlMode
import com.example.parkcar.model.GameSettings
import com.example.parkcar.model.GraphicsMode
import com.example.parkcar.model.ReleaseBehavior
import com.example.parkcar.model.SeatConfig
import com.example.parkcar.model.SteeringInputMode
import com.example.parkcar.model.VehicleType
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.DisplayFont
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.MonoFont
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateGlass
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun SettingsOverlay(
    settings: GameSettings,
    onUpdate: (GameSettings) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = listOf("Vehicle", "Controls", "2-Button", "Assists", "Seat & Cam", "Graphics", "Audio")
    var tabIdx by remember { mutableIntStateOf(0) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xB8040810))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .fillMaxHeight(0.86f)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xF50D1524))
                .border(1.5.dp, GlassBorder, RoundedCornerShape(22.dp))
                .clickable(enabled = false) {}
        ) {
            // Left vertical tab rail (ergonomic landscape design!)
            Column(
                modifier = Modifier
                    .width(142.dp)
                    .fillMaxHeight()
                    .background(Color(0xFF090F1A))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text("SETTINGS", fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = CyanPrimary, modifier = Modifier.padding(8.dp))
                tabs.forEachIndexed { idx, label ->
                    val sel = idx == tabIdx
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (sel) Color(0xFF0E3A4E) else Color.Transparent)
                            .clickable { tabIdx = idx }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(label, fontSize = 12.5.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal, color = if (sel) CyanPrimary else TextSecondary)
                    }
                }
            }

            // Right content area
            Column(modifier = Modifier.weight(1f).fillMaxHeight().padding(16.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(tabs[tabIdx], fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 19.sp, color = TextPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = { onUpdate(GameSettings()) }) {
                            Icon(Icons.Rounded.Restore, contentDescription = "Reset defaults", tint = TextSecondary)
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_settings_btn")) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = TextPrimary)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (tabIdx) {
                        0 -> {
                            Text("Player Car Model (Real Dimensions & Turning Radius)", fontSize = 11.5.sp, color = TextSecondary)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                VehicleType.entries.forEach { vt ->
                                    SelectPill(vt.displayName, settings.vehicleType == vt) {
                                        onUpdate(settings.copy(vehicleType = vt))
                                    }
                                }
                            }
                            val v = settings.vehicleType
                            Text(
                                "Length ${v.lengthM}m  •  Width ${v.bodyWidthM}m (Mirrors ${v.mirrorWidthM}m)  •  Wheelbase ${v.wheelbaseM}m  •  Max Lock ±${v.maxSteeringWheelDeg.toInt()}°",
                                fontFamily = MonoFont, fontSize = 10.5.sp, color = CyanPrimary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text("Metallic Paint Finish", fontSize = 11.5.sp, color = TextSecondary)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CarPaint.entries.forEach { paint ->
                                    val sel = paint == settings.carPaint
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(paint.bodyColor)
                                            .border(if (sel) 3.dp else 1.dp, if (sel) CyanPrimary else Color(0x55FFFFFF), CircleShape)
                                            .clickable { onUpdate(settings.copy(carPaint = paint)) }
                                    )
                                }
                            }
                        }
                        1 -> {
                            Text("Driving Mode", fontSize = 11.5.sp, color = TextSecondary)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DrivingControlMode.entries.forEach { m ->
                                    SelectPill(m.label, settings.controlMode == m) { onUpdate(settings.copy(controlMode = m)) }
                                }
                            }
                            Text("Steering Input Style", fontSize = 11.5.sp, color = TextSecondary)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SteeringInputMode.entries.forEach { m ->
                                    SelectPill(m.label, settings.steeringInputMode == m) { onUpdate(settings.copy(steeringInputMode = m)) }
                                }
                            }
                            LabeledSlider("Steering Sensitivity", settings.steeringSensitivity, 0.5f..1.8f, "${"%.2f".format(settings.steeringSensitivity)}x") {
                                onUpdate(settings.copy(steeringSensitivity = it))
                            }
                            LabeledSlider("Self-Centering Rate (Moving)", settings.steeringReturnRate, 0.2f..2.0f, "${"%.1f".format(settings.steeringReturnRate)}x") {
                                onUpdate(settings.copy(steeringReturnRate = it))
                            }
                            LabeledSlider("Auto Creep Forward", settings.creepFwdSpeedKmh, 1.0f..6.0f, "${"%.1f".format(settings.creepFwdSpeedKmh)} km/h") {
                                onUpdate(settings.copy(creepFwdSpeedKmh = it))
                            }
                            LabeledSlider("Auto Creep Reverse", settings.creepRevSpeedKmh, 1.0f..5.0f, "${"%.1f".format(settings.creepRevSpeedKmh)} km/h") {
                                onUpdate(settings.copy(creepRevSpeedKmh = it))
                            }
                            LabeledSlider("Controls Scale", settings.controlsScale, 0.78f..1.25f, "${(settings.controlsScale * 100).toInt()}%") {
                                onUpdate(settings.copy(controlsScale = it))
                            }
                            LabeledSlider("Controls Opacity", settings.controlsOpacity, 0.45f..1.0f, "${(settings.controlsOpacity * 100).toInt()}%") {
                                onUpdate(settings.copy(controlsOpacity = it))
                            }
                            ToggleRow("Hill-Hold Assist on Slopes", settings.hillHoldAssist) { onUpdate(settings.copy(hillHoldAssist = it)) }
                            ToggleRow("Steering Lock End Haptic", settings.lockHapticEnabled) { onUpdate(settings.copy(lockHapticEnabled = it)) }
                        }
                        2 -> {
                            Text("2-Button Direct Mode replaces P/R/N/D gears & auto-creep with direct hold buttons (FWD / REV).", fontSize = 11.5.sp, color = TextSecondary)
                            ToggleRow("Enable 2-Button Direct Mode", settings.controlMode == DrivingControlMode.TWO_BUTTON) {
                                onUpdate(settings.copy(controlMode = if (it) DrivingControlMode.TWO_BUTTON else DrivingControlMode.GEARS))
                            }
                            LabeledSlider("Hold Sensitivity Ramp", settings.twoBtnSensitivity, 0.5f..1.8f, "${"%.2f".format(settings.twoBtnSensitivity)}x") {
                                onUpdate(settings.copy(twoBtnSensitivity = it))
                            }
                            LabeledSlider("Max Speed Forward", settings.twoBtnMaxFwdKmh, 3.0f..11.0f, "${"%.1f".format(settings.twoBtnMaxFwdKmh)} km/h") {
                                onUpdate(settings.copy(twoBtnMaxFwdKmh = it))
                            }
                            LabeledSlider("Max Speed Reverse", settings.twoBtnMaxRevKmh, 2.0f..8.0f, "${"%.1f".format(settings.twoBtnMaxRevKmh)} km/h") {
                                onUpdate(settings.copy(twoBtnMaxRevKmh = it))
                            }
                            Text("On Finger Release", fontSize = 11.5.sp, color = TextSecondary)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ReleaseBehavior.entries.forEach { rb ->
                                    SelectPill(rb.label, settings.twoBtnRelease == rb) { onUpdate(settings.copy(twoBtnRelease = rb)) }
                                }
                            }
                            ToggleRow("Show Power Duration Bar", settings.twoBtnShowPowerBar) { onUpdate(settings.copy(twoBtnShowPowerBar = it)) }
                            ToggleRow("Last Tap Wins (vs Lockout)", settings.twoBtnLastTapWins) { onUpdate(settings.copy(twoBtnLastTapWins = it)) }
                        }
                        3 -> {
                            Text("Live Driving Assistant Level", fontSize = 11.5.sp, color = TextSecondary)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AssistantLevel.entries.forEach { a ->
                                    SelectPill(a.label, settings.assistantLevel == a) { onUpdate(settings.copy(assistantLevel = a)) }
                                }
                            }
                            ToggleRow("Predicted Corner Sweep Arcs", settings.showPathLines) { onUpdate(settings.copy(showPathLines = it)) }
                            LabeledSlider("Predicted Arc Length", settings.pathLengthM, 1.5f..5.5f, "${"%.1f".format(settings.pathLengthM)} m") {
                                onUpdate(settings.copy(pathLengthM = it))
                            }
                            ToggleRow("Color-Coded Proximity Arcs", settings.showProximityZones) { onUpdate(settings.copy(showProximityZones = it)) }
                            ToggleRow("Live Numeric Angle & cm Readouts", settings.showNumericReadouts) { onUpdate(settings.copy(showNumericReadouts = it)) }
                            ToggleRow("Mirror Vision Cones (Top-Down)", settings.showMirrorCones) { onUpdate(settings.copy(showMirrorCones = it)) }
                            ToggleRow("A/C Pillar Occlusion Wedges", settings.showPillarOcclusion) { onUpdate(settings.copy(showPillarOcclusion = it)) }
                            ToggleRow("360° Surround Camera Inset", settings.show360Cam) { onUpdate(settings.copy(show360Cam = it)) }
                            ToggleRow("Auto-Zoom Near Parking Bay", settings.autoZoomNearBay) { onUpdate(settings.copy(autoZoomNearBay = it)) }
                        }
                        4 -> {
                            Text("Driver Seat & Eye Position (live in Cockpit & Mirrors)", fontSize = 11.5.sp, color = TextSecondary)
                            LabeledSlider("Seat Height (Z)", settings.seat.offsetZ, -0.12f..0.15f, "${(settings.seat.offsetZ * 100).toInt()} cm") {
                                onUpdate(settings.copy(seat = settings.seat.copy(offsetZ = it)))
                            }
                            LabeledSlider("Fore / Aft (X)", settings.seat.offsetX, -0.15f..0.15f, "${(settings.seat.offsetX * 100).toInt()} cm") {
                                onUpdate(settings.copy(seat = settings.seat.copy(offsetX = it)))
                            }
                            LabeledSlider("Left / Right (Y)", settings.seat.offsetY, -0.10f..0.10f, "${(settings.seat.offsetY * 100).toInt()} cm") {
                                onUpdate(settings.copy(seat = settings.seat.copy(offsetY = it)))
                            }
                            LabeledSlider("Vertical Eye FOV", settings.seat.fovDeg, 46f..74f, "${settings.seat.fovDeg.toInt()}°") {
                                onUpdate(settings.copy(seat = settings.seat.copy(fovDeg = it)))
                            }
                            ToggleRow("Auto-Tilt Right Mirror in Reverse", settings.autoTiltRightInReverse) {
                                onUpdate(settings.copy(autoTiltRightInReverse = it))
                            }
                            SelectPill("Reset Seat Position", false) { onUpdate(settings.copy(seat = SeatConfig())) }
                        }
                        5 -> {
                            Text("Graphics Mode (zero physics/dimension difference!)", fontSize = 11.5.sp, color = TextSecondary)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GraphicsMode.entries.forEach { gm ->
                                    SelectPill(gm.label, settings.graphicsMode == gm) { onUpdate(settings.copy(graphicsMode = gm)) }
                                }
                            }
                            ToggleRow("Dynamic Sun Shadows", settings.shadowsEnabled) { onUpdate(settings.copy(shadowsEnabled = it)) }
                            ToggleRow("Paint & Asphalt Reflections", settings.reflectionsEnabled) { onUpdate(settings.copy(reflectionsEnabled = it)) }
                            LabeledSlider("Night Brightness", settings.nightBrightness, 0.7f..1.4f, "${(settings.nightBrightness * 100).toInt()}%") {
                                onUpdate(settings.copy(nightBrightness = it))
                            }
                        }
                        6 -> {
                            LabeledSlider("Engine Sound", settings.engineVolume, 0f..1f, "${(settings.engineVolume * 100).toInt()}%") {
                                onUpdate(settings.copy(engineVolume = it))
                            }
                            LabeledSlider("Ultrasonic Sensors", settings.sensorVolume, 0f..1f, "${(settings.sensorVolume * 100).toInt()}%") {
                                onUpdate(settings.copy(sensorVolume = it))
                            }
                            LabeledSlider("Ambience & Rain", settings.ambienceVolume, 0f..1f, "${(settings.ambienceVolume * 100).toInt()}%") {
                                onUpdate(settings.copy(ambienceVolume = it))
                            }
                            LabeledSlider("Alerts & Impacts", settings.alertsVolume, 0f..1f, "${(settings.alertsVolume * 100).toInt()}%") {
                                onUpdate(settings.copy(alertsVolume = it))
                            }
                            ToggleRow("Precision Haptic Feedback", settings.hapticsEnabled) { onUpdate(settings.copy(hapticsEnabled = it)) }
                            LabeledSlider("Haptic Strength", settings.hapticsStrength, 0.2f..1f, "${(settings.hapticsStrength * 100).toInt()}%") {
                                onUpdate(settings.copy(hapticsStrength = it))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SelectPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) CyanPrimary else Color(0xFF162235))
            .border(1.dp, if (selected) CyanPrimary else GlassBorder, RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 13.dp, vertical = 9.dp)
    ) {
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) ObsidianBg else TextPrimary
        )
    }
}

@Composable
fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    readout: String,
    onChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 12.sp, color = TextPrimary)
            Text(readout, fontFamily = MonoFont, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = CyanPrimary)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = CyanPrimary, activeTrackColor = CyanPrimary, inactiveTrackColor = Color(0xFF283548))
        )
    }
}

@Composable
fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(SlateGlass.copy(alpha = 0.5f))
            .clickable { onChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 12.sp, color = TextPrimary)
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedThumbColor = ObsidianBg, checkedTrackColor = EmeraldSafe)
        )
    }
}
