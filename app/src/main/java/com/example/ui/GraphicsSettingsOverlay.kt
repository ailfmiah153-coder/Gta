package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.GameSettings
import com.example.data.GraphicsPreset
import com.example.data.HudSnapshot
import com.example.ui.theme.CoastalTeal
import com.example.ui.theme.ElevatedGlass
import com.example.ui.theme.MidnightSlate
import com.example.ui.theme.MoneyEmerald
import com.example.ui.theme.ObsidianAsphalt
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SunsetGold
import com.example.ui.theme.SunsetOrange
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ViceMagenta
import com.example.ui.theme.WantedCrimson
import kotlin.math.roundToInt

@Composable
fun GraphicsSettingsOverlay(
    hud: HudSnapshot,
    settings: GameSettings,
    onSelectPreset: (GraphicsPreset) -> Unit,
    onUpdateSettings: (GameSettings) -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = ObsidianAsphalt,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.94f)
                .border(
                    width = 2.dp,
                    brush = Brush.linearGradient(listOf(CoastalTeal, SunsetGold, ViceMagenta)),
                    shape = RoundedCornerShape(24.dp)
                )
                .testTag("graphics_settings_overlay")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MidnightSlate)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.Tune, contentDescription = null, tint = SunsetGold)
                        Column {
                            Text(
                                text = "GRAPHICS & REALISM ENGINE",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Real-time OpenGL ES 3.0 scaling • Rousan Habib",
                                style = MaterialTheme.typography.labelSmall,
                                color = CoastalTeal
                            )
                        }
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_graphics_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close graphics settings", tint = WantedCrimson)
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Live Telemetry Card
                    Surface(
                        color = ElevatedGlass,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, CoastalTeal.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TelemetryStat(
                                label = "LIVE FPS",
                                value = "${hud.fps} FPS",
                                color = if (hud.fps >= 45) MoneyEmerald else if (hud.fps >= 28) SunsetGold else WantedCrimson
                            )
                            TelemetryStat(
                                label = "RENDER BUFFER",
                                value = hud.renderResolutionLabel.ifBlank { "${(settings.renderScale * 100).roundToInt()}%" },
                                color = CoastalTeal
                            )
                            TelemetryStat(
                                label = "ACTIVE TIER",
                                value = settings.preset.title.uppercase(),
                                color = SunsetGold
                            )
                        }
                    }

                    // 5 Graphics Tier Presets
                    Text(
                        text = "QUALITY PRESET",
                        style = MaterialTheme.typography.labelLarge,
                        color = SunsetGold,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GraphicsPreset.entries.forEach { preset ->
                            val selected = settings.preset == preset
                            val accent = when (preset) {
                                GraphicsPreset.LOW -> CoastalTeal
                                GraphicsPreset.MEDIUM -> MoneyEmerald
                                GraphicsPreset.HIGH -> SunsetGold
                                GraphicsPreset.ULTRA -> SunsetOrange
                                GraphicsPreset.MAX -> ViceMagenta
                            }
                            Surface(
                                color = if (selected) accent.copy(alpha = 0.18f) else MidnightSlate,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .width(124.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) accent else SteelBorder,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { onSelectPreset(preset) }
                                    .testTag("preset_${preset.name.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = preset.title.uppercase(),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (selected) accent else Color.White,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = "${(preset.renderScale * 100).roundToInt()}% • ${preset.drawDistance.roundToInt()}m",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.85f)
                                    )
                                    Text(
                                        text = preset.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                        maxLines = 2
                                    )
                                }
                            }
                        }
                    }

                    // Sliders for Resolution Scale & Draw Distance
                    Surface(
                        color = MidnightSlate,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, SteelBorder, RoundedCornerShape(16.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Render Resolution Scale", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                Text(
                                    text = "${(settings.renderScale * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = CoastalTeal,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Slider(
                                value = settings.renderScale,
                                onValueChange = { scale ->
                                    val snapped = ((scale * 20f).roundToInt() / 20f).coerceIn(0.50f, 1.25f)
                                    onUpdateSettings(settings.copy(renderScale = snapped))
                                },
                                valueRange = 0.50f..1.25f,
                                colors = SliderDefaults.colors(
                                    thumbColor = CoastalTeal,
                                    activeTrackColor = CoastalTeal
                                )
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("World Draw Distance & Fog", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                Text(
                                    text = "${settings.drawDistance.roundToInt()} m",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SunsetGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Slider(
                                value = settings.drawDistance,
                                onValueChange = { dist ->
                                    val snapped = ((dist / 10f).roundToInt() * 10f).coerceIn(180f, 950f)
                                    onUpdateSettings(settings.copy(drawDistance = snapped))
                                },
                                valueRange = 180f..950f,
                                colors = SliderDefaults.colors(
                                    thumbColor = SunsetGold,
                                    activeTrackColor = SunsetGold
                                )
                            )
                        }
                    }

                    // Granular Visual & Simulation Realism Toggles
                    Text(
                        text = "VISUAL & SIMULATION REALISM",
                        style = MaterialTheme.typography.labelLarge,
                        color = SunsetGold,
                        fontWeight = FontWeight.Bold
                    )

                    Surface(
                        color = MidnightSlate,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, SteelBorder, RoundedCornerShape(16.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            RealismToggleRow(
                                title = "Dynamic Contact Shadows",
                                subtitle = "Soft ground shadows under cars, peds & choppers",
                                checked = settings.shadowsEnabled,
                                onCheckedChange = { onUpdateSettings(settings.copy(shadowsEnabled = it)) }
                            )
                            RealismToggleRow(
                                title = "PBR Reflections & Ocean Sheen",
                                subtitle = "Fresnel clearcoat cars, glass towers & water glare",
                                checked = settings.reflectionsEnabled,
                                onCheckedChange = { onUpdateSettings(settings.copy(reflectionsEnabled = it)) }
                            )
                            RealismToggleRow(
                                title = "Wet Asphalt & Road Puddles",
                                subtitle = "Mirror-like rain puddles reflecting sky & sun",
                                checked = settings.wetRoadsPuddles,
                                onCheckedChange = { onUpdateSettings(settings.copy(wetRoadsPuddles = it)) }
                            )
                            RealismToggleRow(
                                title = "Volumetric Clouds & Night Stars",
                                subtitle = "Multi-octave drifting clouds & twinkling night sky",
                                checked = settings.volumetricSkyEnabled,
                                onCheckedChange = { onUpdateSettings(settings.copy(volumetricSkyEnabled = it)) }
                            )
                            RealismToggleRow(
                                title = "ACES Filmic Tone Mapping & Bloom",
                                subtitle = "Cinematic HDR glow on neon, headlights & sun",
                                checked = settings.bloomTonemap,
                                onCheckedChange = { onUpdateSettings(settings.copy(bloomTonemap = it)) }
                            )
                            RealismToggleRow(
                                title = "Tire Smoke & Impact Particles",
                                subtitle = "Drift smoke plumes, sparks & explosion fireballs",
                                checked = settings.fxParticles,
                                onCheckedChange = { onUpdateSettings(settings.copy(fxParticles = it)) }
                            )
                            RealismToggleRow(
                                title = "Dynamic Speed FOV & Shake",
                                subtitle = "Wide-angle rush at top speed + collision rumble",
                                checked = settings.dynamicCameraFx,
                                onCheckedChange = { onUpdateSettings(settings.copy(dynamicCameraFx = it)) }
                            )
                            RealismToggleRow(
                                title = "Show Live FPS Telemetry Pill",
                                subtitle = "Display real-time FPS & preset badge on HUD",
                                checked = settings.showFpsCounter,
                                onCheckedChange = { onUpdateSettings(settings.copy(showFpsCounter = it)) }
                            )
                        }
                    }

                    // Crowd & Traffic Density
                    Surface(
                        color = MidnightSlate,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, SteelBorder, RoundedCornerShape(16.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Traffic Density (${settings.trafficCap} active cars)", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(4 to "Light", 6 to "Normal", 8 to "Dense", 10 to "Max").forEach { (cap, label) ->
                                    DensityChip(
                                        label = label,
                                        selected = settings.trafficCap == cap,
                                        onClick = { onUpdateSettings(settings.copy(trafficCap = cap)) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            Text("Pedestrian Crowds (${settings.pedCap} NPCs)", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(10 to "Low", 16 to "Medium", 22 to "High", 28 to "Ultra").forEach { (cap, label) ->
                                    DensityChip(
                                        label = label,
                                        selected = settings.pedCap == cap,
                                        onClick = { onUpdateSettings(settings.copy(pedCap = cap)) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom Apply & Return Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MidnightSlate)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.Speed, contentDescription = null, tint = MoneyEmerald, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Changes apply live with 0 restart",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Button(
                        onClick = onClose,
                        colors = ButtonDefaults.buttonColors(containerColor = SunsetGold, contentColor = ObsidianAsphalt),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("APPLY & RETURN", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.titleMedium, color = color, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun RealismToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = Color.White, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianAsphalt,
                checkedTrackColor = CoastalTeal
            )
        )
    }
}

@Composable
private fun DensityChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (selected) SunsetGold.copy(alpha = 0.22f) else ObsidianAsphalt,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, if (selected) SunsetGold else SteelBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) SunsetGold else Color.White,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}
