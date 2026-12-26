package com.example.parkcar.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RotateLeft
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.parkcar.data.LevelRepository
import com.example.parkcar.model.BayType
import com.example.parkcar.model.CarPaint
import com.example.parkcar.model.GameSettings
import com.example.parkcar.model.LevelDef
import com.example.parkcar.model.Obstacle
import com.example.parkcar.model.ObstacleKind
import com.example.parkcar.model.Telemetry
import com.example.parkcar.model.VehicleType
import com.example.parkcar.ui.render.TopDownRenderer.renderWorld
import com.example.ui.theme.AmberReverse
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.DisplayFont
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.MonoFont
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateGlass
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.hypot

@Composable
fun MapEditorScreen(
    settings: GameSettings,
    onTestPlay: (LevelDef) -> Unit,
    onSaveMap: (LevelDef) -> Unit,
    onCheckSolvable: (LevelDef, (String) -> Unit) -> Unit,
    onExportJson: (LevelDef) -> String,
    onImportJson: (String) -> LevelDef?,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    var draft by remember { mutableStateOf(LevelRepository.emptyCustomTemplate()) }
    var undoStack by remember { mutableStateOf(listOf<LevelDef>()) }
    var selectedId by remember { mutableStateOf<String?>(null) } // null, "BAY", "START", or obstacle id
    var pxPerMeter by remember { mutableFloatStateOf(28f) }
    var statusMsg by remember { mutableStateOf("Tap objects to select & drag • Precise degree rotation") }
    var jsonDialogMode by remember { mutableStateOf<String?>(null) } // "EXPORT" or "IMPORT"
    var jsonText by remember { mutableStateOf("") }

    fun pushUndo() { undoStack = (undoStack + draft).takeLast(15) }

    val textMeasurer = rememberTextMeasurer()

    Row(modifier = Modifier.fillMaxSize().background(ObsidianBg)) {
        // Left interactive canvas
        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(draft, pxPerMeter) {
                        detectTapGestures { pos ->
                            val wx = (pos.x - size.width * 0.5f) / pxPerMeter
                            val wy = (pos.y - size.height * 0.5f) / pxPerMeter
                            // Hit test obstacles -> bay -> start
                            val hitObs = draft.obstacles.lastOrNull { o ->
                                hypot(wx - o.x, wy - o.y) <= (maxOf(o.length, o.width) * 0.55f).coerceAtLeast(0.75f)
                            }
                            selectedId = when {
                                hitObs != null -> hitObs.id
                                hypot(wx - draft.startPose.x, wy - draft.startPose.y) <= 2.2f -> "START"
                                hypot(wx - draft.bay.centerX, wy - draft.bay.centerY) <= 2.6f -> "BAY"
                                else -> null
                            }
                        }
                    }
                    .pointerInput(selectedId, pxPerMeter) {
                        detectDragGestures(
                            onDragStart = { if (selectedId != null) pushUndo() },
                            onDrag = { change, drag ->
                                change.consume()
                                val dx = drag.x / pxPerMeter
                                val dy = drag.y / pxPerMeter
                                val sid = selectedId ?: return@detectDragGestures
                                draft = when (sid) {
                                    "START" -> draft.copy(startPose = draft.startPose.copy(x = draft.startPose.x + dx, y = draft.startPose.y + dy))
                                    "BAY" -> draft.copy(bay = draft.bay.copy(centerX = draft.bay.centerX + dx, centerY = draft.bay.centerY + dy))
                                    else -> draft.copy(obstacles = draft.obstacles.map { o ->
                                        if (o.id == sid) o.copy(x = o.x + dx, y = o.y + dy) else o
                                    })
                                }
                            }
                        )
                    }
            ) {
                renderWorld(
                    level = draft,
                    carPose = draft.startPose,
                    telemetry = Telemetry(),
                    settings = settings,
                    timeOfDay = draft.defaultTime,
                    weather = draft.defaultWeather,
                    camX = 0f,
                    camY = 1.0f,
                    camRotDeg = 0f,
                    pxPerMeter = pxPerMeter,
                    animPhase = 0f,
                    brakeLightOn = false,
                    coachPlan = null,
                    showSearchTree = false,
                    activeGhostPose = null,
                    activeMirrorHighlight = null,
                    textMeasurer = textMeasurer,
                    selectedObstacleId = selectedId,
                    isEditor = true
                )
            }

            // Top bar overlay
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SlateGlass)
                    .border(1.dp, GlassBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TextPrimary) }
                Text("MAP EDITOR", fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = CyanPrimary)
                Spacer(Modifier.width(8.dp))
                IconButton(onClick = {
                    if (undoStack.isNotEmpty()) {
                        draft = undoStack.last()
                        undoStack = undoStack.dropLast(1)
                    }
                }) { Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo", tint = if (undoStack.isNotEmpty()) TextPrimary else Color(0xFF475569)) }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(SlateGlass)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(statusMsg, fontFamily = MonoFont, fontSize = 10.sp, color = CyanPrimary)
            }
        }

        // Right toolbar panel
        Column(
            modifier = Modifier
                .width(236.dp)
                .fillMaxHeight()
                .background(Color(0xFF0A1220))
                .border(1.dp, GlassBorder)
                .padding(10.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("ADD OBJECTS", fontFamily = MonoFont, fontSize = 10.sp, color = CyanPrimary, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MiniAddBtn("Sedan") {
                    pushUndo()
                    val id = "car_${System.currentTimeMillis()}"
                    draft = draft.copy(obstacles = draft.obstacles + Obstacle(id, ObstacleKind.VEHICLE, 0f, -1.2f, VehicleType.SEDAN.lengthM, VehicleType.SEDAN.bodyWidthM, 0f, vehicleType = VehicleType.SEDAN, paint = CarPaint.CRIMSON, label = "Sedan"))
                    selectedId = id
                }
                MiniAddBtn("SUV") {
                    pushUndo()
                    val id = "suv_${System.currentTimeMillis()}"
                    draft = draft.copy(obstacles = draft.obstacles + Obstacle(id, ObstacleKind.VEHICLE, 1f, -1.5f, VehicleType.SUV.lengthM, VehicleType.SUV.bodyWidthM, 0f, vehicleType = VehicleType.SUV, paint = CarPaint.OBSIDIAN, label = "SUV"))
                    selectedId = id
                }
                MiniAddBtn("Cone") {
                    pushUndo()
                    val id = "cone_${System.currentTimeMillis()}"
                    draft = draft.copy(obstacles = draft.obstacles + Obstacle(id, ObstacleKind.CONE, -1.5f, -0.5f, 0.38f, 0.38f, height = 0.65f, label = "Cone"))
                    selectedId = id
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MiniAddBtn("Pillar") {
                    pushUndo()
                    val id = "pil_${System.currentTimeMillis()}"
                    draft = draft.copy(obstacles = draft.obstacles + Obstacle(id, ObstacleKind.PILLAR, -2.5f, 1.0f, 0.62f, 0.62f, height = 3f, label = "Pillar"))
                    selectedId = id
                }
                MiniAddBtn("Wall") {
                    pushUndo()
                    val id = "wall_${System.currentTimeMillis()}"
                    draft = draft.copy(obstacles = draft.obstacles + Obstacle(id, ObstacleKind.WALL, 0f, -3.5f, 6.0f, 0.5f, height = 2.8f, label = "Wall"))
                    selectedId = id
                }
                MiniAddBtn("Tree") {
                    pushUndo()
                    val id = "tree_${System.currentTimeMillis()}"
                    draft = draft.copy(obstacles = draft.obstacles + Obstacle(id, ObstacleKind.TREE, 3.5f, 3.8f, 1.0f, 1.0f, height = 3.5f, label = "Tree"))
                    selectedId = id
                }
            }

            // Selection manipulation (precise degree rotation!)
            if (selectedId != null) {
                Text("SELECTED: ${if (selectedId == "BAY") "TARGET BAY" else if (selectedId == "START") "START POSE" else "OBJECT"}", fontFamily = MonoFont, fontSize = 10.sp, color = AmberReverse, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(onClick = {
                        pushUndo()
                        val dRad = (-15f * PI / 180f).toFloat()
                        draft = rotateSelected(draft, selectedId!!, dRad)
                    }) { Icon(Icons.Rounded.RotateLeft, contentDescription = "Rotate -15°", tint = TextPrimary) }
                    IconButton(onClick = {
                        pushUndo()
                        val dRad = (15f * PI / 180f).toFloat()
                        draft = rotateSelected(draft, selectedId!!, dRad)
                    }) { Icon(Icons.Rounded.RotateRight, contentDescription = "Rotate +15°", tint = TextPrimary) }
                    if (selectedId != "BAY" && selectedId != "START") {
                        IconButton(onClick = {
                            pushUndo()
                            val src = draft.obstacles.firstOrNull { it.id == selectedId } ?: return@IconButton
                            val dup = src.copy(id = "dup_${System.currentTimeMillis()}", x = src.x + 0.9f, y = src.y - 0.6f)
                            draft = draft.copy(obstacles = draft.obstacles + dup)
                            selectedId = dup.id
                        }) { Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate", tint = CyanPrimary) }
                        IconButton(onClick = {
                            pushUndo()
                            draft = draft.copy(obstacles = draft.obstacles.filterNot { it.id == selectedId })
                            selectedId = null
                        }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = Color(0xFFEF4444)) }
                    }
                }
            }

            LabeledSlider("Bay Length", draft.bay.length, 4.9f..9.5f, "${"%.2f".format(draft.bay.length)} m") {
                draft = draft.copy(bay = draft.bay.copy(length = it))
            }
            LabeledSlider("Bay Angle", Math.toDegrees(draft.bay.targetYaw.toDouble()).toFloat(), -90f..90f, "${Math.toDegrees(draft.bay.targetYaw.toDouble()).toInt()}°") {
                val bType = when {
                    kotlin.math.abs(it) > 70f -> BayType.PERP_REVERSE
                    kotlin.math.abs(it) > 25f -> BayType.ANGLED_45
                    else -> BayType.PARALLEL_RIGHT
                }
                draft = draft.copy(bay = draft.bay.copy(targetYaw = (it * PI / 180f).toFloat(), bayType = bType))
            }
            LabeledSlider("Zoom", pxPerMeter, 14f..48f, "${pxPerMeter.toInt()} px/m") { pxPerMeter = it }

            Spacer(Modifier.height(2.dp))
            Button(
                onClick = { onTestPlay(draft) },
                colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = ObsidianBg),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().testTag("editor_test_play_btn")
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("TEST DRIVE", fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(
                    onClick = {
                        statusMsg = "Checking solvability..."
                        onCheckSolvable(draft) { statusMsg = it }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = AmberReverse),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("SOLVE", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = {
                        onSaveMap(draft)
                        statusMsg = "Saved locally!"
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSafe, contentColor = ObsidianBg),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("SAVE", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconButton(onClick = { jsonText = onExportJson(draft); jsonDialogMode = "EXPORT" }, modifier = Modifier.weight(1f).background(Color(0xFF162235), RoundedCornerShape(8.dp))) {
                    Icon(Icons.Rounded.FileUpload, contentDescription = "Export JSON", tint = TextPrimary)
                }
                IconButton(onClick = { jsonText = ""; jsonDialogMode = "IMPORT" }, modifier = Modifier.weight(1f).background(Color(0xFF162235), RoundedCornerShape(8.dp))) {
                    Icon(Icons.Rounded.FileDownload, contentDescription = "Import JSON", tint = TextPrimary)
                }
            }
        }
    }

    if (jsonDialogMode != null) {
        Box(modifier = Modifier.fillMaxSize().background(Color(0xCC04070D)), contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier.width(480.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFF0F1726)).border(1.dp, GlassBorder, RoundedCornerShape(16.dp)).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(if (jsonDialogMode == "EXPORT") "EXPORT MAP JSON" else "IMPORT MAP JSON", fontFamily = DisplayFont, fontWeight = FontWeight.Bold, color = CyanPrimary)
                OutlinedTextField(
                    value = jsonText,
                    onValueChange = { jsonText = it },
                    modifier = Modifier.fillMaxWidth().height(150.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (jsonDialogMode == "IMPORT") {
                        Button(onClick = {
                            val imported = onImportJson(jsonText)
                            if (imported != null) {
                                draft = imported
                                statusMsg = "Imported \"${imported.title}\"!"
                                jsonDialogMode = null
                            } else {
                                statusMsg = "Invalid JSON map format"
                            }
                        }) { Text("LOAD") }
                    }
                    Button(onClick = { jsonDialogMode = null }) { Text("CLOSE") }
                }
            }
        }
    }
}

private fun rotateSelected(draft: LevelDef, id: String, dRad: Float): LevelDef = when (id) {
    "START" -> draft.copy(startPose = draft.startPose.copy(yaw = draft.startPose.yaw + dRad))
    "BAY" -> draft.copy(bay = draft.bay.copy(targetYaw = draft.bay.targetYaw + dRad))
    else -> draft.copy(obstacles = draft.obstacles.map { o ->
        if (o.id == id) o.copy(yaw = o.yaw + dRad) else o
    })
}

@Composable
private fun MiniAddBtn(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF162235))
            .border(1.dp, GlassBorder, RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Text(label, fontSize = 11.sp, color = TextPrimary, fontWeight = FontWeight.SemiBold)
    }
}
