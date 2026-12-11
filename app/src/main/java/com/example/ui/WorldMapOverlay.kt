package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.DistrictId
import com.example.data.HudSnapshot
import com.example.data.LuxuryCatalog
import com.example.engine.LosSantoshWorld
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
import kotlin.math.PI

private data class MapDistrictBadge(
    val id: DistrictId,
    val wx: Float,
    val wz: Float,
    val accent: Color
)

private val districtBadges = listOf(
    MapDistrictBadge(DistrictId.VINEWOOD_HILLS, -20f, -235f, MoneyEmerald),
    MapDistrictBadge(DistrictId.SANDY_SHORES, 235f, -195f, SunsetOrange),
    MapDistrictBadge(DistrictId.DEL_PERRO_PIER, -295f, -110f, ViceMagenta),
    MapDistrictBadge(DistrictId.VESPUCCI_BEACH, -228f, 40f, CoastalTeal),
    MapDistrictBadge(DistrictId.DOWNTOWN, 0f, 0f, SunsetGold),
    MapDistrictBadge(DistrictId.DAVIS_HOOD, 110f, 130f, Color(0xFF818CF8)),
    MapDistrictBadge(DistrictId.ELYSIAN_DOCKS, 210f, 265f, Color(0xFF38BDF8))
)

@Composable
fun WorldMapOverlay(
    hud: HudSnapshot,
    viewModel: GameViewModel,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    val worldMinX = -380f
    val worldMaxX = 360f
    val worldMinZ = -340f
    val worldMaxZ = 340f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianAsphalt.copy(alpha = 0.92f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = MidnightSlate,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .widthIn(max = 940.dp)
                .fillMaxSize()
                .border(
                    width = 1.8.dp,
                    brush = Brush.linearGradient(listOf(SunsetGold, CoastalTeal)),
                    shape = RoundedCornerShape(22.dp)
                )
                .testTag("world_map_overlay")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "LOS SANTOSH WORLD MINI-MAP",
                            style = MaterialTheme.typography.titleLarge,
                            color = SunsetGold,
                            fontWeight = FontWeight.ExtraBold
                        )
                        val wpText = if (hud.waypointX != null && hud.waypointZ != null) {
                            val dist = LosSantoshWorld.distance2D(hud.playerX, hud.playerZ, hud.waypointX, hud.waypointZ).toInt()
                            "Tap map to move GPS Waypoint • Active GPS: ${dist}m • Creator: Rousan Habib"
                        } else {
                            "Tap anywhere on map to drop a GPS Waypoint • District: ${hud.districtName} • By Rousan Habib"
                        }
                        Text(
                            text = wpText,
                            style = MaterialTheme.typography.labelSmall,
                            color = CoastalTeal
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (hud.waypointX != null) {
                            OutlinedButton(
                                onClick = { viewModel.simulation.clearWaypoint() },
                                modifier = Modifier.testTag("clear_waypoint_button")
                            ) {
                                Icon(Icons.Filled.LocationOff, "Clear GPS", tint = ViceMagenta, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("CLEAR GPS", color = ViceMagenta, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(ElevatedGlass)
                                .border(1.dp, SteelBorder, CircleShape)
                                .testTag("close_world_map_button")
                        ) {
                            Icon(Icons.Filled.Close, "Close world map", tint = Color.White)
                        }
                    }
                }

                // Interactive Map Canvas
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF0F2537))
                        .border(1.5.dp, SteelBorder, RoundedCornerShape(16.dp))
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures { offset ->
                                    val wx = worldMinX + (offset.x / size.width) * (worldMaxX - worldMinX)
                                    val wz = worldMinZ + (offset.y / size.height) * (worldMaxZ - worldMinZ)
                                    viewModel.simulation.setWaypoint(wx, wz)
                                }
                            }
                            .testTag("world_map_canvas")
                    ) {
                        fun toScreenX(wx: Float): Float =
                            ((wx - worldMinX) / (worldMaxX - worldMinX)) * size.width
                        fun toScreenY(wz: Float): Float =
                            ((wz - worldMinZ) / (worldMaxZ - worldMinZ)) * size.height

                        val oceanEdge = toScreenX(LosSantoshWorld.OCEAN_LINE_X)
                        val beachEdge = toScreenX(LosSantoshWorld.BEACH_LINE_X)

                        // Landmass base
                        drawRect(color = Color(0xFF1F2B38))
                        // Pacific Ocean
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color(0xFF072B44), Color(0xFF0B466C))
                            ),
                            topLeft = Offset.Zero,
                            size = Size(oceanEdge.coerceAtLeast(0f), size.height)
                        )
                        // Vespucci golden sand strip
                        drawRect(
                            color = Color(0xFFB59A6B),
                            topLeft = Offset(oceanEdge, 0f),
                            size = Size((beachEdge - oceanEdge).coerceAtLeast(0f), size.height)
                        )
                        // Vinewood Hills lush green ridge
                        drawRect(
                            color = Color(0xFF1E4431).copy(alpha = 0.72f),
                            topLeft = Offset(beachEdge, 0f),
                            size = Size(toScreenX(140f) - beachEdge, toScreenY(-145f))
                        )
                        // Sandy Shores arid desert
                        drawRect(
                            color = Color(0xFF6B553A).copy(alpha = 0.65f),
                            topLeft = Offset(toScreenX(140f), 0f),
                            size = Size(size.width - toScreenX(140f), toScreenY(-95f))
                        )
                        // Del Perro Pier over ocean
                        drawRect(
                            color = Color(0xFF8C6239),
                            topLeft = Offset(toScreenX(-340f), toScreenY(-124f)),
                            size = Size(toScreenX(-205f) - toScreenX(-340f), toScreenY(-96f) - toScreenY(-124f))
                        )
                        // Elysian Airfield Runway
                        drawRect(
                            color = Color(0xFF334155),
                            topLeft = Offset(toScreenX(90f), toScreenY(246f)),
                            size = Size(toScreenX(325f) - toScreenX(90f), toScreenY(284f) - toScreenY(246f))
                        )

                        // City Blocks & Skyscrapers footprint
                        for (b in LosSantoshWorld.buildings) {
                            val left = toScreenX(b.x - b.halfW)
                            val top = toScreenY(b.z - b.halfD)
                            val right = toScreenX(b.x + b.halfW)
                            val bottom = toScreenY(b.z + b.halfD)
                            drawRect(
                                color = Color(0xFF3F4E63).copy(alpha = 0.75f),
                                topLeft = Offset(left, top),
                                size = Size((right - left).coerceAtLeast(2f), (bottom - top).coerceAtLeast(2f))
                            )
                        }

                        // Major Avenues
                        for (rx in LosSantoshWorld.roadXCoords) {
                            val sx = toScreenX(rx)
                            drawLine(Color(0xFF64748B), Offset(sx, toScreenY(-180f)), Offset(sx, toScreenY(280f)), strokeWidth = 4f)
                        }
                        for (rz in LosSantoshWorld.roadZCoords) {
                            val sy = toScreenY(rz)
                            drawLine(Color(0xFF64748B), Offset(beachEdge, sy), Offset(toScreenX(290f), sy), strokeWidth = 4f)
                        }

                        // Shops
                        hud.minimapShops.forEach { (sx, sz, rgb) ->
                            val pt = Offset(toScreenX(sx), toScreenY(sz))
                            drawCircle(Color.Black, radius = 9f, center = pt)
                            drawCircle(Color(rgb), radius = 7f, center = pt)
                        }

                        // Luxury Mansions, Clubs & Yacht
                        LuxuryCatalog.assets.forEach { asset ->
                            val pt = Offset(toScreenX(asset.x), toScreenY(asset.z))
                            drawCircle(SunsetGold, radius = 7.5f, center = pt, style = Stroke(2.5f))
                        }

                        // Girlfriend Candidates
                        hud.minimapGirlfriends.forEach { (gx, gz) ->
                            val pt = Offset(toScreenX(gx), toScreenY(gz))
                            drawCircle(ViceMagenta.copy(alpha = 0.28f), radius = 15f, center = pt)
                            drawCircle(ViceMagenta, radius = 7.5f, center = pt)
                            drawCircle(Color.White, radius = 3.0f, center = pt)
                        }

                        // Vehicles
                        hud.minimapVehicles.forEach { (vx, vz) ->
                            drawCircle(Color(0xFFCBD5E1), radius = 3.2f, center = Offset(toScreenX(vx), toScreenY(vz)))
                        }

                        // Remote Online Players
                        hud.minimapRemotes.forEach { (rx, rz) ->
                            drawCircle(ViceMagenta, radius = 7f, center = Offset(toScreenX(rx), toScreenY(rz)))
                        }

                        // Police Chasers
                        hud.minimapPolice.forEach { (px, pz) ->
                            val pt = Offset(toScreenX(px), toScreenY(pz))
                            drawCircle(WantedCrimson, radius = 7.5f, center = pt)
                            drawCircle(Color(0xFF38BDF8), radius = 3.5f, center = pt)
                        }

                        val playerPt = Offset(toScreenX(hud.playerX), toScreenY(hud.playerZ))

                        // Active Mission Target Route & Pulsing Marker
                        hud.activeMission?.let { m ->
                            val targetPt = Offset(
                                toScreenX(m.mission.targetX.toFloat()),
                                toScreenY(m.mission.targetZ.toFloat())
                            )
                            drawLine(
                                color = SunsetGold,
                                start = playerPt,
                                end = targetPt,
                                strokeWidth = 4f
                            )
                            drawCircle(SunsetGold.copy(alpha = 0.28f), radius = 22f, center = targetPt)
                            drawCircle(SunsetGold, radius = 10f, center = targetPt)
                        }

                        // Custom GPS Waypoint Route & Marker
                        if (hud.waypointX != null && hud.waypointZ != null) {
                            val wpPt = Offset(toScreenX(hud.waypointX), toScreenY(hud.waypointZ))
                            drawLine(
                                color = ViceMagenta,
                                start = playerPt,
                                end = wpPt,
                                strokeWidth = 4.5f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 10f), 0f)
                            )
                            drawCircle(ViceMagenta.copy(alpha = 0.30f), radius = 20f, center = wpPt)
                            drawCircle(ViceMagenta, radius = 9f, center = wpPt, style = Stroke(3.5f))
                        }

                        // Player Directional Arrow + FOV Cone
                        val deg = (hud.playerYaw * 180f / PI).toFloat()
                        rotate(degrees = -deg, pivot = playerPt) {
                            val fov = Path().apply {
                                moveTo(playerPt.x, playerPt.y)
                                lineTo(playerPt.x - 24f, playerPt.y - 44f)
                                lineTo(playerPt.x + 24f, playerPt.y - 44f)
                                close()
                            }
                            drawPath(fov, CoastalTeal.copy(alpha = 0.24f))

                            val arrow = Path().apply {
                                moveTo(playerPt.x, playerPt.y - 14f)
                                lineTo(playerPt.x - 9f, playerPt.y + 9f)
                                lineTo(playerPt.x, playerPt.y + 4f)
                                lineTo(playerPt.x + 9f, playerPt.y + 9f)
                                close()
                            }
                            drawPath(arrow, CoastalTeal)
                        }
                    }

                    // North Badge
                    Surface(
                        color = ObsidianAsphalt.copy(alpha = 0.88f),
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .size(34.dp)
                            .border(1.5.dp, SunsetGold, CircleShape)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("N", style = MaterialTheme.typography.labelLarge, color = SunsetGold, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }

                // Bottom Quick GPS Chips + Launch Big Score Finale
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        districtBadges.forEach { d ->
                            Surface(
                                color = ElevatedGlass,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .border(1.dp, d.accent.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                                    .clickable {
                                        viewModel.simulation.setWaypoint(d.wx, d.wz)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Filled.Navigation, null, tint = d.accent, modifier = Modifier.size(13.dp))
                                    Text(d.id.title, style = MaterialTheme.typography.labelSmall, color = Color.White)
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            viewModel.simulation.launchBigScoreFinale()
                            onClose()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SunsetGold, contentColor = ObsidianAsphalt),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("map_launch_finale_button")
                    ) {
                        Icon(Icons.Filled.RocketLaunch, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("PLAY FINALE", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
                    }
                }

                // Compact Map Legend
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LegendDot("You", CoastalTeal)
                    LegendDot("Girlfriends", ViceMagenta)
                    LegendDot("GPS Waypoint", ViceMagenta)
                    LegendDot("Mission / Aish", SunsetGold)
                    LegendDot("Police", WantedCrimson)
                    LegendDot("Shops & Customs", MoneyEmerald)
                    Text("• Tap anywhere on map to pin GPS", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White)
    }
}
