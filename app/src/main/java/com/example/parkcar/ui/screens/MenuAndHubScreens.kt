package com.example.parkcar.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.parkcar.data.AcademyMethod
import com.example.parkcar.data.AcademyRepository
import com.example.parkcar.model.CarPaint
import com.example.parkcar.model.GameSettings
import com.example.parkcar.model.LevelDef
import com.example.parkcar.model.VehicleType
import com.example.ui.theme.AmberReverse
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.DisplayFont
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GoldStar
import com.example.ui.theme.MonoFont
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateGlass
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun MainMenuScreen(
    settings: GameSettings,
    totalStars: Int,
    maxStars: Int,
    onPlayNow: () -> Unit,
    onOpenStages: () -> Unit,
    onOpenAcademy: () -> Unit,
    onOpenEditor: () -> Unit,
    onOpenSettings: () -> Unit,
    onUpdateSettings: (GameSettings) -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_hero_menu_1798289123841) else null

    Box(modifier = Modifier.fillMaxSize().background(ObsidianBg)) {
        // Atmospheric full-bleed twilight car hero art
        AsyncImage(
            model = R.drawable.img_hero_menu_1798289123841,
            contentDescription = "Park Car hero background",
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        // Left-heavy dark gradient for crisp readability over asphalt reflections
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xF0060A12),
                            Color(0xD4070D18),
                            Color(0x66080E1A),
                            Color(0x28080E1A)
                        )
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left column: branding & primary actions
            Column(
                modifier = Modifier.width(360.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .background(Color(0x3322D3EE), RoundedCornerShape(6.dp))
                            .border(1.dp, CyanPrimary.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text("PRECISION PARKING SIM", fontFamily = MonoFont, fontSize = 10.sp, color = CyanPrimary, fontWeight = FontWeight.Bold)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Star, contentDescription = null, tint = GoldStar, modifier = Modifier.size(14.dp))
                        Text("$totalStars/$maxStars", fontFamily = MonoFont, fontSize = 11.sp, color = GoldStar, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "PARK CAR",
                    fontFamily = DisplayFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 48.sp,
                    letterSpacing = 1.sp,
                    color = TextPrimary
                )
                Text(
                    text = "Ackermann physics • Live 3-mirror projection • AI Coach",
                    fontSize = 12.5.sp,
                    color = TextSecondary
                )
                Spacer(Modifier.height(20.dp))

                Button(
                    onClick = onPlayNow,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = ObsidianBg),
                    contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp),
                    modifier = Modifier.fillMaxWidth().height(54.dp).testTag("menu_play_btn")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("DRIVE NOW", fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }

                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MenuTile("STAGES", Icons.Rounded.Map, Modifier.weight(1f).testTag("menu_stages_btn"), onOpenStages)
                    MenuTile("ACADEMY", Icons.Rounded.School, Modifier.weight(1f).testTag("menu_academy_btn"), onOpenAcademy)
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MenuTile("MAP EDITOR", Icons.Rounded.Build, Modifier.weight(1f).testTag("menu_editor_btn"), onOpenEditor)
                    MenuTile("SETTINGS", Icons.Rounded.Settings, Modifier.weight(1f).testTag("menu_settings_btn"), onOpenSettings)
                }
            }

            // Right bottom: compact garage car & paint switcher
            Column(
                modifier = Modifier
                    .align(Alignment.Bottom)
                    .clip(RoundedCornerShape(16.dp))
                    .background(SlateGlass)
                    .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("YOUR VEHICLE • ${settings.vehicleType.lengthM}m × ${settings.vehicleType.bodyWidthM}m", fontFamily = MonoFont, fontSize = 10.sp, color = CyanPrimary, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VehicleType.entries.forEach { vt ->
                        SelectPill(vt.displayName, settings.vehicleType == vt) {
                            onUpdateSettings(settings.copy(vehicleType = vt))
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CarPaint.entries.forEach { p ->
                        val sel = settings.carPaint == p
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(p.bodyColor)
                                .border(if (sel) 2.5.dp else 1.dp, if (sel) CyanPrimary else Color(0x55FFFFFF), CircleShape)
                                .clickable { onUpdateSettings(settings.copy(carPaint = p)) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuTile(label: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(SlateGlass)
            .border(1.dp, GlassBorder, RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(7.dp))
        Text(label, fontFamily = DisplayFont, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = TextPrimary)
    }
}

@Composable
fun StagesMapScreen(
    levels: List<LevelDef>,
    customMaps: List<LevelDef>,
    stars: Map<String, Int>,
    playerCarLengthM: Float,
    onSelectLevel: (LevelDef) -> Unit,
    onDeleteCustom: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("stages_back_btn")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TextPrimary)
            }
            Spacer(Modifier.width(6.dp))
            Column {
                Text("CAMPAIGN ROADMAP", fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = TextPrimary)
                Text("Progressive city, mall, underground, old town & coastal challenges", fontSize = 11.5.sp, color = TextSecondary)
            }
        }
        Spacer(Modifier.height(14.dp))

        // Horizontal scenic roadmap cards
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(end = 24.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(levels, key = { it.id }) { lv ->
                val earned = stars[lv.id] ?: 0
                val marginCm = ((lv.bay.length - playerCarLengthM) * 100f).toInt()
                Column(
                    modifier = Modifier
                        .width(226.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.verticalGradient(listOf(Color(0xFF132036), Color(0xFF0C1422)))
                        )
                        .border(1.5.dp, if (earned == 3) EmeraldSafe else GlassBorder, RoundedCornerShape(18.dp))
                        .clickable { onSelectLevel(lv) }
                        .padding(14.dp)
                        .testTag("stage_card_${lv.index}"),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .background(Color(0xFF0E3A4E), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text("STAGE ${lv.index}", fontFamily = MonoFont, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = CyanPrimary)
                            }
                            Row {
                                repeat(3) { i ->
                                    Icon(
                                        Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = if (i < earned) GoldStar else Color(0xFF283548),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(lv.title, fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = TextPrimary)
                        Spacer(Modifier.height(3.dp))
                        Text(lv.subtitle, fontSize = 11.sp, color = TextSecondary, maxLines = 2)
                        Spacer(Modifier.height(8.dp))
                        Text("${lv.environment.displayName} • ${lv.defaultTime.displayName} • ${lv.defaultWeather.displayName}", fontFamily = MonoFont, fontSize = 9.5.sp, color = CyanPrimary)
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0x55070C14), RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                        ) {
                            Text(
                                "Bay ${"%.2f".format(lv.bay.length)}m  (${if (marginCm >= 0) "+" else ""}$marginCm cm)",
                                fontFamily = MonoFont,
                                fontSize = 10.sp,
                                color = if (marginCm < 80) AmberReverse else EmeraldSafe,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(CyanPrimary),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = ObsidianBg, modifier = Modifier.size(18.dp))
                            Text("PLAY", fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ObsidianBg)
                        }
                    }
                }
            }
        }

        if (customMaps.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text("CUSTOM MAPS (${customMaps.size})", fontFamily = MonoFont, fontSize = 10.5.sp, color = CyanPrimary, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(customMaps, key = { it.id }) { cm ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(SlateGlass)
                            .border(1.dp, GlassBorder, RoundedCornerShape(12.dp))
                            .clickable { onSelectLevel(cm) }
                            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(cm.title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                            Text("${cm.bay.bayType.displayName} • ${"%.1f".format(cm.bay.length)}m", fontFamily = MonoFont, fontSize = 9.5.sp, color = TextSecondary)
                        }
                        IconButton(onClick = { onDeleteCustom(cm.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete custom map", tint = Color(0xFFEF4444), modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AcademyScreen(
    levels: List<LevelDef>,
    seals: Set<String>,
    onStartLesson: (LevelDef, AcademyMethod, Boolean) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    var selectedScenario by remember { mutableStateOf(AcademyRepository.scenarios.first()) }
    var selectedMethod by remember(selectedScenario) { mutableStateOf(selectedScenario.methods.first()) }
    var showErrorCompare by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("academy_back_btn")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TextPrimary)
            }
            Spacer(Modifier.width(6.dp))
            Column {
                Text("DRIVING ACADEMY", fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = TextPrimary)
                Text("Master every scenario with multiple proven methods & mirror gaze sequences", fontSize = 11.5.sp, color = TextSecondary)
            }
        }
        Spacer(Modifier.height(10.dp))

        Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            // Left: Scenario List
            LazyColumn(
                modifier = Modifier.width(240.dp).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(AcademyRepository.scenarios) { sc ->
                    val sel = sc.id == selectedScenario.id
                    val mastered = sc.methods.count { seals.contains(it.id) }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (sel) Color(0xFF0E3A4E) else SlateGlass)
                            .border(1.dp, if (sel) CyanPrimary else GlassBorder, RoundedCornerShape(14.dp))
                            .clickable { selectedScenario = sc }
                            .padding(12.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(sc.title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = if (sel) CyanPrimary else TextPrimary)
                            if (mastered == sc.methods.size) {
                                Icon(Icons.Rounded.Verified, contentDescription = "Mastered", tint = EmeraldSafe, modifier = Modifier.size(16.dp))
                            }
                        }
                        Text("$mastered/${sc.methods.size} methods sealed", fontFamily = MonoFont, fontSize = 9.5.sp, color = TextSecondary)
                    }
                }
            }

            // Right: Method Details + Early/Late Comparison + Launch Modes
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(18.dp))
                    .background(SlateGlass)
                    .border(1.dp, GlassBorder, RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(selectedScenario.title, fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = TextPrimary)
                    Text(selectedScenario.realWorldContext, fontSize = 12.sp, color = TextSecondary)
                    Text("⚠ Biggest hazard: ${selectedScenario.biggestHazard}", fontSize = 11.5.sp, color = AmberReverse, fontWeight = FontWeight.SemiBold)

                    Spacer(Modifier.height(2.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(selectedScenario.methods) { m ->
                            val hasSeal = seals.contains(m.id)
                            SelectPill((if (hasSeal) "✓ " else "") + m.name, selectedMethod.id == m.id) {
                                selectedMethod = m
                            }
                        }
                    }

                    Text(selectedMethod.summary, fontSize = 12.5.sp, color = TextPrimary)
                    Text("Reference Cue: ${selectedMethod.referenceCue}", fontFamily = MonoFont, fontSize = 10.5.sp, color = CyanPrimary)
                    Text("Mirror Gaze Sequence: ${selectedMethod.mirrorSequence.joinToString("  →  ")}", fontFamily = MonoFont, fontSize = 10.5.sp, color = EmeraldSafe)

                    if (showErrorCompare) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f).background(Color(0x33EF4444), RoundedCornerShape(10.dp)).padding(8.dp)) {
                                Text("IF YOU TURN EARLY:", fontFamily = MonoFont, fontSize = 9.5.sp, color = Color(0xFFFCA5A5), fontWeight = FontWeight.Bold)
                                Text(selectedMethod.earlySteerError, fontSize = 11.sp, color = TextPrimary)
                            }
                            Column(modifier = Modifier.weight(1f).background(Color(0x33F59E0B), RoundedCornerShape(10.dp)).padding(8.dp)) {
                                Text("IF YOU TURN LATE:", fontFamily = MonoFont, fontSize = 9.5.sp, color = Color(0xFFFDE68A), fontWeight = FontWeight.Bold)
                                Text(selectedMethod.lateSteerError, fontSize = 11.sp, color = TextPrimary)
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    val linked = levels.firstOrNull { it.id == selectedScenario.linkedLevelId } ?: levels.first()
                    Button(
                        onClick = { onStartLesson(linked, selectedMethod, true) },
                        colors = ButtonDefaults.buttonColors(containerColor = AmberReverse, contentColor = ObsidianBg),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("WATCH DEMO", fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                    }
                    Button(
                        onClick = { onStartLesson(linked, selectedMethod, false) },
                        colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = ObsidianBg),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PRACTICE", fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                    }
                    SelectPill(if (showErrorCompare) "Hide Errors" else "Early vs Late?", showErrorCompare) {
                        showErrorCompare = !showErrorCompare
                    }
                }
            }
        }
    }
}
