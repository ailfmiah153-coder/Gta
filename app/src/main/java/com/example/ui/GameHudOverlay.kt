package com.example.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalPolice
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.CharacterPresets
import com.example.data.GameSettings
import com.example.data.HudSnapshot
import com.example.data.ShopLocation
import com.example.data.ShopType
import com.example.data.VehicleType
import com.example.data.WeaponType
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
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Composable
fun GameHudOverlay(
    hud: HudSnapshot,
    cashBalance: Long,
    isOnline: Boolean,
    onlineCount: Int,
    isRecordingVoice: Boolean,
    micAmplitude: Float,
    isVoiceMuted: Boolean,
    activeSpeaker: String?,
    actionNotice: String?,
    activeShopDialog: ShopLocation?,
    gameSettings: GameSettings,
    viewModel: GameViewModel,
    onOpenWorldMap: () -> Unit,
    onOpenPhone: () -> Unit,
    onOpenGraphicsSettings: () -> Unit,
    onOpenLifeGoals: (LifeTab) -> Unit,
    onOpenMissions: () -> Unit,
    onOpenLobbies: () -> Unit,
    onLeaveWorld: () -> Unit
) {
    var showPauseDialog by remember { mutableStateOf(false) }
    var showMicRationale by remember { mutableStateOf(false) }
    var showDistrictBanner by remember { mutableStateOf(true) }
    var lastDistrictShown by remember { mutableStateOf("") }

    LaunchedEffect(hud.districtName) {
        if (hud.districtName != lastDistrictShown) {
            lastDistrictShown = hud.districtName
            showDistrictBanner = true
            kotlinx.coroutines.delay(2800L)
            showDistrictBanner = false
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            showMicRationale = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Subtle Cinematic HDR Vignette framing the 3D Viewport
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Transparent,
                            ObsidianAsphalt.copy(alpha = 0.26f)
                        ),
                        radius = 1400f
                    )
                )
        )

        // Floating 3D Remote Multiplayer Nametags + Speaking Badges
        val density = LocalDensity.current
        hud.remoteTags.forEach { tag ->
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (tag.screenX - 60f).roundToInt(),
                            y = (tag.screenY - with(density) { 26.dp.toPx() }).roundToInt()
                        )
                    }
            ) {
                Surface(
                    color = if (tag.talking) ViceMagenta.copy(alpha = 0.88f) else ObsidianAsphalt.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.border(
                        1.dp,
                        if (tag.talking) Color.White else CoastalTeal.copy(alpha = 0.6f),
                        RoundedCornerShape(10.dp)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (tag.talking) {
                            Icon(Icons.Filled.GraphicEq, null, tint = Color.White, modifier = Modifier.size(12.dp))
                        }
                        Text(
                            text = "${tag.displayName} (${tag.distanceMeters}m)",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // TOP HUD ROW: Minimap Radar + Vital Bars (Left) + Mission/Shop Prompts (Center) + Wanted/Cash/Phone/Pause (Right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                // Left: GTA Minimap Radar (Tap to open Full World Map) + Health/Armor/Stamina/Ability Bars
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    LosSantoshRadar(hud = hud, onClick = onOpenWorldMap)

                    // Classic GTA 5 Vital Bars right under Minimap (Health, Armor, Stamina, Special Ability)
                    Row(
                        modifier = Modifier.width(120.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        VitalBar(
                            fraction = hud.health / 100f,
                            color = MoneyEmerald,
                            modifier = Modifier.weight(1f)
                        )
                        VitalBar(
                            fraction = hud.armor / 100f,
                            color = Color(0xFF38BDF8),
                            modifier = Modifier.weight(0.75f)
                        )
                        VitalBar(
                            fraction = hud.stamina / 100f,
                            color = SunsetGold,
                            modifier = Modifier.weight(0.65f)
                        )
                        VitalBar(
                            fraction = hud.specialAbilityCharge / 100f,
                            color = if (hud.specialAbilityActive) ViceMagenta else Color(0xFFA855F7),
                            modifier = Modifier.weight(0.7f)
                        )
                    }

                    val activeChar = CharacterPresets.trio[hud.activeCharacterIndex.coerceIn(0, CharacterPresets.trio.lastIndex)]
                    Surface(
                        color = ObsidianAsphalt.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.border(1.dp, SteelBorder, RoundedCornerShape(10.dp))
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                            Text(
                                text = "${activeChar.name.uppercase()} • ${hud.districtName.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CoastalTeal,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Los Santosh • Rousan Habib",
                                style = MaterialTheme.typography.labelSmall,
                                color = SunsetGold
                            )
                        }
                    }

                    if (gameSettings.showFpsCounter) {
                        Surface(
                            color = ObsidianAsphalt.copy(alpha = 0.80f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .border(1.dp, CoastalTeal.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                                .clickable(onClick = onOpenGraphicsSettings)
                                .testTag("hud_fps_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = "${hud.fps} FPS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hud.fps >= 45) MoneyEmerald else SunsetGold,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "• ${gameSettings.preset.title.uppercase()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    val fam = hud.familyState
                    val motiveSummary = when {
                        fam.girlfriendName != null && fam.children.isNotEmpty() ->
                            "♥ ${fam.girlfriendName.substringBefore(" ")} ${fam.affectionScore}% • ${fam.children.size} KID • AISH ${fam.luxuryPoints}"
                        fam.girlfriendName != null ->
                            "♥ ${fam.girlfriendName.substringBefore(" ")} ${fam.affectionScore}% • AISH ${fam.luxuryPoints}"
                        else ->
                            "♥ FIND GIRLFRIEND • KIDS • AISH ${fam.luxuryPoints}"
                    }
                    Surface(
                        color = ObsidianAsphalt.copy(alpha = 0.82f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .border(1.dp, ViceMagenta.copy(alpha = 0.72f), RoundedCornerShape(10.dp))
                            .clickable { onOpenLifeGoals(LifeTab.ROMANCE) }
                            .testTag("hud_motive_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Filled.Favorite, "Love, Family & Aish", tint = ViceMagenta, modifier = Modifier.size(12.dp))
                            Text(
                                text = motiveSummary,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Center: Active Mission Tracker, Nearby Mission/Shop Prompt & Notices
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                ) {
                    val activeM = hud.activeMission
                    if (activeM != null) {
                        val distM = LosSantoshWorld.distance2D(
                            hud.playerX, hud.playerZ,
                            activeM.mission.targetX.toFloat(), activeM.mission.targetZ.toFloat()
                        ).toInt()
                        Surface(
                            color = ObsidianAsphalt.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.border(1.dp, SunsetGold, RoundedCornerShape(14.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column {
                                    Text(activeM.mission.title.uppercase(), style = MaterialTheme.typography.labelLarge, color = SunsetGold)
                                    Text(
                                        text = if (activeM.completed) "PASSED! +$${activeM.mission.rewardCash}"
                                        else if (activeM.failed) "FAILED"
                                        else "${distM}m to Target • ${activeM.timeRemainingSec.toInt()}s",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.simulation.abortMission() },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Filled.Close, "Abort mission", tint = TextSecondary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    } else if (hud.nearbyBeaconMission != null) {
                        val near = hud.nearbyBeaconMission
                        Button(
                            onClick = { viewModel.startMission(near) },
                            colors = ButtonDefaults.buttonColors(containerColor = SunsetGold, contentColor = ObsidianAsphalt),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Filled.Flag, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("START: ${near.title}", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    AnimatedVisibility(
                        visible = showDistrictBanner && hud.activeMission == null && hud.nearbyShop == null && hud.nearbyGirlfriend == null,
                        enter = fadeIn() + slideInVertically { -it / 2 },
                        exit = fadeOut() + slideOutVertically { -it / 2 }
                    ) {
                        Surface(
                            color = ObsidianAsphalt.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.border(
                                1.dp,
                                Brush.horizontalGradient(listOf(CoastalTeal.copy(alpha = 0.7f), SunsetGold.copy(alpha = 0.7f))),
                                RoundedCornerShape(14.dp)
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = hud.districtName.uppercase(),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White
                                )
                                Text(
                                    text = "LOS SANTOSH • BY ROUSAN HABIB",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SunsetGold
                                )
                            }
                        }
                    }

                    // Walk-in / Drive-up 3D Shop Prompt
                    hud.nearbyShop?.let { shop ->
                        Button(
                            onClick = { viewModel.openShop(shop) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(shop.type.markerColorRgb),
                                contentColor = ObsidianAsphalt
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("enter_shop_button")
                        ) {
                            Icon(Icons.Filled.ShoppingCart, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("ENTER ${shop.title.uppercase()}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    }

                    // 3D Girlfriend Meet / Date Prompt
                    hud.nearbyGirlfriend?.let { gf ->
                        Button(
                            onClick = { viewModel.meetNearbyGirlfriend(gf) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ViceMagenta,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("meet_girlfriend_button")
                        ) {
                            Icon(Icons.Filled.Favorite, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            val verb = if (hud.familyState.activeGirlfriendId == gf.id) "DATE" else "MEET"
                            Text("$verb ${gf.name.uppercase()}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (hud.stuntAirText != null) {
                        Surface(color = ViceMagenta.copy(alpha = 0.9f), shape = RoundedCornerShape(10.dp)) {
                            Text(
                                text = hud.stuntAirText,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                    if (hud.lsCustomsNotice != null) {
                        Surface(color = MoneyEmerald.copy(alpha = 0.9f), shape = RoundedCornerShape(10.dp)) {
                            Text(
                                text = hud.lsCustomsNotice,
                                style = MaterialTheme.typography.labelLarge,
                                color = ObsidianAsphalt,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                    if (activeSpeaker != null) {
                        Surface(color = ViceMagenta.copy(alpha = 0.88f), shape = RoundedCornerShape(12.dp)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Filled.GraphicEq, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Text("$activeSpeaker speaking...", style = MaterialTheme.typography.labelLarge, color = Color.White)
                            }
                        }
                    }
                    if (actionNotice != null) {
                        Surface(
                            color = ElevatedGlass.copy(alpha = 0.92f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.clickable { viewModel.clearActionNotice() }
                        ) {
                            Text(
                                text = actionNotice,
                                style = MaterialTheme.typography.labelLarge,
                                color = SunsetGold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // Right: Wanted Stars, Cash, Weapon Pill, Radio Pill, Phone Button, Time & Pause
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (hud.wantedStars > 0) {
                            Surface(
                                color = ObsidianAsphalt.copy(alpha = 0.82f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.border(1.dp, WantedCrimson, RoundedCornerShape(10.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    repeat(5) { idx ->
                                        Icon(
                                            imageVector = Icons.Filled.Star,
                                            contentDescription = "Wanted star",
                                            tint = if (idx < hud.wantedStars) WantedCrimson else SteelBorder,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            color = ObsidianAsphalt.copy(alpha = 0.82f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.border(1.dp, MoneyEmerald.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        ) {
                            Text(
                                text = "$$cashBalance",
                                style = MaterialTheme.typography.labelLarge,
                                color = MoneyEmerald,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }

                        // Love, Family & Aish Quick Launch Button
                        IconButton(
                            onClick = { onOpenLifeGoals(LifeTab.ROMANCE) },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(ViceMagenta.copy(alpha = 0.24f))
                                .border(1.5.dp, ViceMagenta, RoundedCornerShape(12.dp))
                                .testTag("open_life_goals_button")
                        ) {
                            Icon(Icons.Filled.Favorite, "Love, Family & Aish Life", tint = ViceMagenta, modifier = Modifier.size(21.dp))
                        }

                        // SantoshPhone Quick Launch Button
                        IconButton(
                            onClick = onOpenPhone,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(CoastalTeal.copy(alpha = 0.22f))
                                .border(1.5.dp, CoastalTeal, RoundedCornerShape(12.dp))
                                .testTag("open_phone_button")
                        ) {
                            Icon(Icons.Filled.PhoneAndroid, "Open phone & internet", tint = CoastalTeal, modifier = Modifier.size(21.dp))
                        }

                        IconButton(
                            onClick = onOpenGraphicsSettings,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(ObsidianAsphalt.copy(alpha = 0.82f))
                                .border(1.dp, SunsetGold.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                                .testTag("open_graphics_button")
                        ) {
                            Icon(Icons.Filled.Tune, "Graphics & Realism Settings", tint = SunsetGold, modifier = Modifier.size(20.dp))
                        }

                        IconButton(
                            onClick = { viewModel.simulation.cycleTimeOfDay() },
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(ObsidianAsphalt.copy(alpha = 0.82f))
                                .border(1.dp, SteelBorder, RoundedCornerShape(12.dp))
                        ) {
                            Icon(Icons.Filled.WbSunny, "Cycle time of day", tint = SunsetGold, modifier = Modifier.size(20.dp))
                        }

                        IconButton(
                            onClick = { showPauseDialog = true },
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(ObsidianAsphalt.copy(alpha = 0.82f))
                                .border(1.dp, SteelBorder, RoundedCornerShape(12.dp))
                                .testTag("pause_menu_button")
                        ) {
                            Icon(Icons.Filled.Menu, "Pause menu", tint = Color.White)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        // Radio FM Pill
                        Surface(
                            color = ObsidianAsphalt.copy(alpha = 0.80f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .border(1.dp, ViceMagenta.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                                .clickable { viewModel.simulation.cycleRadio() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Filled.MusicNote, "Switch radio", tint = ViceMagenta, modifier = Modifier.size(13.dp))
                                Text(hud.activeRadio.title, style = MaterialTheme.typography.labelSmall, color = Color.White)
                            }
                        }

                        // Active Weapon Pill
                        Surface(
                            color = ObsidianAsphalt.copy(alpha = 0.80f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .border(1.dp, SunsetGold.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                                .clickable { viewModel.simulation.cycleWeapon() }
                                .testTag("weapon_pill")
                        ) {
                            val wLabel = when {
                                hud.isFlyingHeli -> "BUZZARD MISSILES"
                                hud.isInTank -> "RHINO CANNON"
                                hud.activeWeapon == WeaponType.FISTS -> "UNARMED"
                                else -> "${hud.activeWeapon.displayName} (${hud.weaponAmmo})"
                            }
                            Text(
                                text = wLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = SunsetGold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (isOnline) {
                            Surface(
                                color = ViceMagenta.copy(alpha = 0.25f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.border(1.dp, ViceMagenta, RoundedCornerShape(10.dp))
                            ) {
                                Text(
                                    text = "ONLINE • $onlineCount",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (hud.isParachuting) {
                            Surface(
                                color = CoastalTeal.copy(alpha = 0.25f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.border(1.dp, CoastalTeal, RoundedCornerShape(10.dp))
                            ) {
                                Text(
                                    text = "PARACHUTE • ALT ${hud.altitudeM}M",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CoastalTeal,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (hud.inVehicle) {
                            Surface(
                                color = ObsidianAsphalt.copy(alpha = 0.82f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.border(1.dp, SunsetOrange.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                            ) {
                                val telemetry = if (hud.isFlyingHeli) {
                                    "${hud.speedKmh} KM/H • ALT ${hud.altitudeM}M • ${hud.vehicleName}"
                                } else {
                                    "${hud.speedKmh} KM/H • ${hud.vehicleName}"
                                }
                                Text(
                                    text = telemetry,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SunsetOrange,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // BOTTOM CONTROLS: Analog Joystick (Left) + Voice Radio + Combat / Driving / Flight Pad (Right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                VirtualJoystick(
                    onVectorChanged = { x, y ->
                        viewModel.updateControlInput { it.copy(moveX = x, moveY = y) }
                    }
                )

                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (isOnline) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconButton(
                                onClick = { viewModel.voiceEngine.toggleMute() },
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(ObsidianAsphalt.copy(alpha = 0.82f))
                                    .border(1.dp, SteelBorder, CircleShape)
                            ) {
                                Icon(
                                    imageVector = if (isVoiceMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Toggle voice mute",
                                    tint = if (isVoiceMuted) WantedCrimson else CoastalTeal
                                )
                            }

                            val pttColor = if (isRecordingVoice) ViceMagenta else ElevatedGlass
                            Box(
                                modifier = Modifier
                                    .size((66 + micAmplitude * 12).dp)
                                    .clip(CircleShape)
                                    .background(pttColor.copy(alpha = 0.88f))
                                    .border(
                                        width = if (isRecordingVoice) 3.dp else 1.5.dp,
                                        color = if (isRecordingVoice) Color.White else ViceMagenta,
                                        shape = CircleShape
                                    )
                                    .pointerInput(Unit) {
                                        detectTapGestures(
                                            onPress = {
                                                if (!viewModel.voiceEngine.hasMicPermission()) {
                                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                } else {
                                                    val started = viewModel.startVoicePtt()
                                                    tryAwaitRelease()
                                                    if (started) {
                                                        viewModel.stopAndSendVoicePtt()
                                                    }
                                                }
                                            }
                                        )
                                    }
                                    .testTag("voice_ptt_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Filled.Mic, "Push to talk", tint = Color.White, modifier = Modifier.size(24.dp))
                                    Text(
                                        text = if (isRecordingVoice) "LIVE" else "PTT",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }

                    // Action, Combat, Flight & Driving Controls
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (hud.inVehicle || hud.canEnterNearestVehicle) {
                                ActionCircleButton(
                                    label = if (hud.inVehicle) "EXIT" else "ENTER",
                                    icon = if (hud.inVehicle) Icons.AutoMirrored.Filled.ExitToApp else Icons.Filled.DirectionsCar,
                                    tint = SunsetGold,
                                    onClick = { viewModel.simulation.toggleEnterExitVehicle() },
                                    modifier = Modifier.testTag("enter_exit_vehicle_button")
                                )
                            }

                            ActionCircleButton(
                                label = if (hud.specialAbilityActive) "ACTIVE" else "ABILITY",
                                icon = Icons.Filled.Bolt,
                                tint = if (hud.specialAbilityActive) ViceMagenta else Color(0xFFA855F7),
                                onClick = { viewModel.simulation.toggleSpecialAbility() },
                                modifier = Modifier.testTag("special_ability_button")
                            )

                            ActionCircleButton(
                                label = if (hud.inVehicle) "HORN" else "JUMP",
                                icon = Icons.Filled.Bolt,
                                tint = CoastalTeal,
                                onClick = { viewModel.simulation.triggerJumpOrHorn() }
                            )

                            if (!hud.inVehicle) {
                                ActionCircleButton(
                                    label = "SWAP",
                                    icon = Icons.Filled.SwapHoriz,
                                    tint = SunsetOrange,
                                    onClick = { viewModel.simulation.cycleWeapon() }
                                )
                            }

                            // FIRE button (guns/RPG on foot, missiles/cannon in Buzzard/Tank)
                            if (!hud.inVehicle || hud.isFlyingHeli || hud.isInTank) {
                                ActionCircleButton(
                                    label = if (hud.isFlyingHeli || hud.isInTank) "ROCKET" else "FIRE",
                                    icon = Icons.Filled.MyLocation,
                                    tint = WantedCrimson,
                                    onClick = { viewModel.simulation.fireActiveWeapon() },
                                    modifier = Modifier.testTag("fire_weapon_button")
                                )
                            }
                        }

                        if (hud.isFlyingHeli) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                HoldPadButton(
                                    label = "DOWN",
                                    tint = WantedCrimson,
                                    widthDp = 72,
                                    onHoldChanged = { held ->
                                        viewModel.updateControlInput { it.copy(heliDown = held) }
                                    }
                                )
                                HoldPadButton(
                                    label = "LIFT UP",
                                    tint = CoastalTeal,
                                    widthDp = 82,
                                    onHoldChanged = { held ->
                                        viewModel.updateControlInput { it.copy(heliUp = held) }
                                    }
                                )
                                HoldPadButton(
                                    label = "THRUST",
                                    tint = MoneyEmerald,
                                    widthDp = 82,
                                    onHoldChanged = { held ->
                                        viewModel.updateControlInput { it.copy(throttle = held) }
                                    }
                                )
                            }
                        } else if (hud.inVehicle) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                HoldPadButton(
                                    label = "DRIFT",
                                    tint = ViceMagenta,
                                    widthDp = 68,
                                    onHoldChanged = { held ->
                                        viewModel.updateControlInput { it.copy(handbrake = held) }
                                    }
                                )
                                HoldPadButton(
                                    label = "BRAKE",
                                    tint = WantedCrimson,
                                    widthDp = 68,
                                    onHoldChanged = { held ->
                                        viewModel.updateControlInput { it.copy(brake = held) }
                                    }
                                )
                                HoldPadButton(
                                    label = "GAS",
                                    tint = MoneyEmerald,
                                    widthDp = 82,
                                    onHoldChanged = { held ->
                                        viewModel.updateControlInput { it.copy(throttle = held) }
                                    }
                                )
                            }
                        } else {
                            HoldPadButton(
                                label = "SPRINT",
                                tint = SunsetGold,
                                widthDp = 110,
                                onHoldChanged = { held ->
                                    viewModel.updateControlInput { it.copy(sprint = held) }
                                }
                            )
                        }
                    }
                }
            }
        }

        // Dramatic GTA 5 WASTED Overlay
        if (hud.isWasted) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(WantedCrimson.copy(alpha = 0.56f))
                    .clickable(enabled = true, onClick = {}),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = ObsidianAsphalt.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.border(2.dp, WantedCrimson, RoundedCornerShape(24.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 36.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("WASTED", style = MaterialTheme.typography.displayLarge, color = WantedCrimson)
                        Text("Respawn at Pillbox Hill Medical Center", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        Button(
                            onClick = { viewModel.simulation.respawnFromHospital() },
                            colors = ButtonDefaults.buttonColors(containerColor = SunsetGold, contentColor = ObsidianAsphalt)
                        ) {
                            Icon(Icons.Filled.LocalHospital, null)
                            Spacer(Modifier.width(8.dp))
                            Text("DISCHARGE TO HOSPITAL", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Dramatic GTA 5 BUSTED Overlay
        if (hud.isBusted && !hud.isWasted) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF1E3A8A).copy(alpha = 0.60f))
                    .clickable(enabled = true, onClick = {}),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = ObsidianAsphalt.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.border(2.dp, Color(0xFF38BDF8), RoundedCornerShape(24.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 36.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("BUSTED", style = MaterialTheme.typography.displayLarge, color = Color(0xFF38BDF8))
                        Text("Booked at Mission Row LSPD Precinct", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        Button(
                            onClick = { viewModel.simulation.respawnFromPrecinct() },
                            colors = ButtonDefaults.buttonColors(containerColor = SunsetGold, contentColor = ObsidianAsphalt)
                        ) {
                            Icon(Icons.Filled.LocalPolice, null)
                            Spacer(Modifier.width(8.dp))
                            Text("POST BAIL & RESPAWN", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // GTA 5 End-Moment: Mission Passed / Failed Summary Card
        val outcome = hud.lastMissionOutcome
        if (outcome != null && !hud.finaleVictoryOpen && !hud.isWasted && !hud.isBusted) {
            val passed = outcome.completed
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianAsphalt.copy(alpha = 0.52f))
                    .clickable(enabled = true, onClick = {}),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = MidnightSlate.copy(alpha = 0.96f),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.border(
                        2.dp,
                        if (passed) SunsetGold else WantedCrimson,
                        RoundedCornerShape(22.dp)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 32.dp, vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (passed) "MISSION PASSED" else "MISSION FAILED",
                            style = MaterialTheme.typography.displaySmall,
                            color = if (passed) SunsetGold else WantedCrimson,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(outcome.mission.title.uppercase(), style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Text(
                            text = if (passed) "Payout: +$${outcome.mission.rewardCash} • Respect +" else outcome.statusNote,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (passed) MoneyEmerald else TextSecondary
                        )
                        Button(
                            onClick = { viewModel.simulation.dismissMissionOutcome() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (passed) MoneyEmerald else SunsetGold,
                                contentColor = ObsidianAsphalt
                            ),
                            modifier = Modifier.testTag("dismiss_mission_outcome_button")
                        ) {
                            Text("CONTINUE IN LOS SANTOSH", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // GTA 5 End-Moment: Grand Launch Finale & Creator Celebration Overlay
        if (hud.finaleVictoryOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                ObsidianAsphalt.copy(alpha = 0.90f),
                                Color(0xFF1A102B).copy(alpha = 0.94f),
                                ObsidianAsphalt.copy(alpha = 0.96f)
                            )
                        )
                    )
                    .clickable(enabled = true, onClick = {}),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = MidnightSlate.copy(alpha = 0.96f),
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier
                        .padding(20.dp)
                        .border(
                            2.5.dp,
                            Brush.linearGradient(listOf(SunsetGold, ViceMagenta, CoastalTeal)),
                            RoundedCornerShape(26.dp)
                        )
                        .testTag("finale_victory_overlay")
                ) {
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 32.dp, vertical = 26.dp)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "THE BIG SCORE COMPLETE",
                            style = MaterialTheme.typography.labelLarge,
                            color = CoastalTeal,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "LOS SANTOSH",
                            style = MaterialTheme.typography.displayMedium,
                            color = SunsetGold,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Created & Directed by Rousan Habib",
                            style = MaterialTheme.typography.titleMedium,
                            color = ViceMagenta,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Thank you for exploring all 7 districts — from Vespucci Beach and Vinewood Hills to Elysian Airfield. Ready for launch!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    viewModel.simulation.dismissFinaleVictory()
                                    viewModel.simulation.dismissMissionOutcome()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = SunsetGold, contentColor = ObsidianAsphalt),
                                modifier = Modifier.testTag("finale_free_roam_button")
                            ) {
                                Text("FREE ROAM LOS SANTOSH", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    viewModel.simulation.dismissFinaleVictory()
                                    viewModel.simulation.dismissMissionOutcome()
                                    onLeaveWorld()
                                }
                            ) {
                                Text("MAIN HUB", color = CoastalTeal)
                            }
                        }
                    }
                }
            }
        }
    }

    // Walk-in / Drive-up Shop Dialog
    if (activeShopDialog != null) {
        ShopModalDialog(
            shop = activeShopDialog,
            cashBalance = cashBalance,
            ownedWeapons = hud.ownedWeapons,
            viewModel = viewModel,
            onDismiss = { viewModel.closeShop() }
        )
    }

    if (showPauseDialog) {
        AlertDialog(
            onDismissRequest = { showPauseDialog = false },
            containerColor = MidnightSlate,
            titleContentColor = Color.White,
            title = {
                Column {
                    Text("LOS SANTOSH PAUSE", style = MaterialTheme.typography.headlineMedium, color = SunsetGold)
                    Text("Created by Rousan Habib", style = MaterialTheme.typography.labelSmall, color = CoastalTeal)
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "District: ${hud.districtName} • Wanted: ${hud.wantedStars} ★\nDrag anywhere to orbit 3D camera. Visit glowing Ammu-Nation, 24/7, Suburban, Pegasus & LS Customs shops across the map.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Button(
                        onClick = {
                            showPauseDialog = false
                            onOpenLifeGoals(LifeTab.ROMANCE)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ViceMagenta, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().testTag("pause_life_goals_button")
                    ) {
                        Icon(Icons.Filled.Favorite, null)
                        Spacer(Modifier.width(8.dp))
                        Text("LOVE, FAMILY & AISH LIFE")
                    }
                    Button(
                        onClick = {
                            showPauseDialog = false
                            onOpenWorldMap()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SunsetGold, contentColor = ObsidianAsphalt),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Map, null)
                        Spacer(Modifier.width(8.dp))
                        Text("WORLD MINI-MAP & GPS WAYPOINT")
                    }
                    Button(
                        onClick = {
                            showPauseDialog = false
                            onOpenGraphicsSettings()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SunsetGold, contentColor = ObsidianAsphalt),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Tune, null)
                        Spacer(Modifier.width(8.dp))
                        Text("GRAPHICS & REALISM (${gameSettings.preset.title.uppercase()})")
                    }
                    Button(
                        onClick = {
                            showPauseDialog = false
                            onOpenPhone()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CoastalTeal, contentColor = ObsidianAsphalt),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.PhoneAndroid, null)
                        Spacer(Modifier.width(8.dp))
                        Text("OPEN iFRUIT PHONE & CHEATS")
                    }
                    Button(
                        onClick = {
                            showPauseDialog = false
                            onOpenLobbies()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ViceMagenta, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Groups, null)
                        Spacer(Modifier.width(8.dp))
                        Text("ONLINE LOBBIES & VOICE CHAT")
                    }
                    Button(
                        onClick = {
                            showPauseDialog = false
                            onOpenMissions()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SunsetOrange, contentColor = ObsidianAsphalt),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Flag, null)
                        Spacer(Modifier.width(8.dp))
                        Text("CUSTOM MISSIONS & AI")
                    }
                    Button(
                        onClick = {
                            showPauseDialog = false
                            viewModel.simulation.launchBigScoreFinale()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MoneyEmerald, contentColor = ObsidianAsphalt),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.RocketLaunch, null)
                        Spacer(Modifier.width(8.dp))
                        Text("PLAY BIG SCORE LAUNCH FINALE")
                    }
                    OutlinedButton(
                        onClick = {
                            showPauseDialog = false
                            viewModel.simulation.openFinaleVictory()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("VIEW LAUNCH CREDITS (ROUSAN HABIB)", color = SunsetGold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        CharacterPresets.trio.forEach { ch ->
                            OutlinedButton(
                                onClick = {
                                    showPauseDialog = false
                                    viewModel.simulation.switchCharacter(ch.index)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Person, null, modifier = Modifier.size(14.dp), tint = Color(ch.shirtRgb))
                                Spacer(Modifier.width(3.dp))
                                Text(ch.name, style = MaterialTheme.typography.labelSmall, color = Color.White)
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            showPauseDialog = false
                            viewModel.simulation.resetToDowntown()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("RESPAWN IN DOWNTOWN", color = Color.White)
                    }
                    OutlinedButton(
                        onClick = {
                            showPauseDialog = false
                            onLeaveWorld()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("GARAGE & HUB MENU", color = SunsetGold)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showPauseDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = SunsetGold, contentColor = ObsidianAsphalt)
                ) {
                    Icon(Icons.Filled.PlayArrow, null)
                    Spacer(Modifier.width(4.dp))
                    Text("RESUME")
                }
            }
        )
    }

    if (showMicRationale) {
        AlertDialog(
            onDismissRequest = { showMicRationale = false },
            containerColor = MidnightSlate,
            title = { Text("Microphone Permission", color = Color.White) },
            text = {
                Text(
                    "Los Santosh uses microphone permission only while you hold the Push-to-Talk (PTT) button to transmit voice radio to players in your lobby.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(onClick = {
                    showMicRationale = false
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }) {
                    Text("GRANT MIC")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showMicRationale = false }) {
                    Text("CLOSE")
                }
            }
        )
    }
}

@Composable
private fun ShopModalDialog(
    shop: ShopLocation,
    cashBalance: Long,
    ownedWeapons: Set<WeaponType>,
    viewModel: GameViewModel,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightSlate,
        title = {
            Column {
                Text(shop.title.uppercase(), style = MaterialTheme.typography.headlineSmall, color = Color(shop.type.markerColorRgb))
                Text("${shop.subtitle} • Cash: $$cashBalance", style = MaterialTheme.typography.labelSmall, color = MoneyEmerald)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (shop.type) {
                    ShopType.AMMUNATION -> {
                        WeaponType.entries.filter { it != WeaponType.FISTS }.forEach { w ->
                            val owned = w in ownedWeapons
                            Button(
                                onClick = { viewModel.buyWeapon(w) },
                                colors = ButtonDefaults.buttonColors(containerColor = SunsetGold, contentColor = ObsidianAsphalt),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("${if (owned) "REFILL" else "BUY"} ${w.displayName} (+${w.ammoPack}) — $${w.priceCash}")
                            }
                        }
                        Button(
                            onClick = { viewModel.buySnacksAndArmor(350L) },
                            colors = ButtonDefaults.buttonColors(containerColor = CoastalTeal, contentColor = ObsidianAsphalt),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("HEAVY BODY ARMOR — $350")
                        }
                    }
                    ShopType.LS_CUSTOMS -> {
                        val paints = listOf(
                            "Hot Sunset Orange" to 0xFFFF5E1A.toInt(),
                            "Midnight Matte Black" to 0xFF111827.toInt(),
                            "Vice Neon Pink" to 0xFFFF2E88.toInt(),
                            "Coastal Emerald" to 0xFF10B981.toInt(),
                            "Chrome Gold" to 0xFFFFB300.toInt()
                        )
                        paints.forEach { (label, rgb) ->
                            Button(
                                onClick = { viewModel.buyLsCustomsTune(750L, rgb) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(rgb), contentColor = Color.White),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("RESPRAY & TURBO: $label — $750")
                            }
                        }
                    }
                    ShopType.SUPERMARKET_247 -> {
                        Button(
                            onClick = { viewModel.buySnacksAndArmor(250L) },
                            colors = ButtonDefaults.buttonColors(containerColor = CoastalTeal, contentColor = ObsidianAsphalt),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("eCOLA + SNACKS + ARMOR PACK — $250")
                        }
                    }
                    ShopType.CLOTHING_SUBURBAN -> {
                        val outfits = listOf(
                            Triple("Vinewood Tuxedo", 0xFF0F172A.toInt(), 0xFF020617.toInt()),
                            Triple("Vice Neon Tracksuit", 0xFFFF2E88.toInt(), 0xFF1E293B.toInt()),
                            Triple("Vespucci Beach Linen", 0xFF00E5CC.toInt(), 0xFFFDE68A.toInt()),
                            Triple("Ballas Street Purple", 0xFF7C3AED.toInt(), 0xFF111827.toInt())
                        )
                        outfits.forEach { (name, shirt, pants) ->
                            Button(
                                onClick = { viewModel.buyOutfit(500L, name, shirt, pants) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(shirt), contentColor = Color.White),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("$name — $500")
                            }
                        }
                    }
                    ShopType.PEGASUS_HELIPAD -> {
                        Button(
                            onClick = { viewModel.orderVehicleDelivery(VehicleType.BUZZARD, 2000L); onDismiss() },
                            colors = ButtonDefaults.buttonColors(containerColor = SunsetGold, contentColor = ObsidianAsphalt),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("SPAWN BUZZARD CHOPPER — $2,000")
                        }
                        Button(
                            onClick = { viewModel.orderVehicleDelivery(VehicleType.RHINO, 3500L); onDismiss() },
                            colors = ButtonDefaults.buttonColors(containerColor = MoneyEmerald, contentColor = ObsidianAsphalt),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("SPAWN RHINO ARMORED TANK — $3,500")
                        }
                    }
                }
            }
        },
        confirmButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("EXIT SHOP", color = Color.White)
            }
        }
    )
}

@Composable
private fun VitalBar(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(7.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(ObsidianAsphalt.copy(alpha = 0.85f))
            .border(0.8.dp, SteelBorder, RoundedCornerShape(4.dp))
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .background(color)
        )
    }
}

@Composable
private fun LosSantoshRadar(hud: HudSnapshot, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(120.dp)
            .clickable(onClick = onClick)
            .testTag("minimap_radar_button")
    ) {
        Surface(
            color = ObsidianAsphalt.copy(alpha = 0.86f),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .border(
                    width = 1.8.dp,
                    brush = Brush.linearGradient(listOf(SunsetGold.copy(alpha = 0.85f), CoastalTeal.copy(alpha = 0.65f))),
                    shape = RoundedCornerShape(16.dp)
                )
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                val scale = size.width / 480f
                val cx = size.width / 2f
                val cy = size.height / 2f

                fun mapX(wx: Float) = cx + (wx - hud.playerX) * scale * 1.45f
                fun mapZ(wz: Float) = cy + (wz - hud.playerZ) * scale * 1.45f

                // Pacific Ocean on West
                val oceanRight = mapX(LosSantoshWorld.OCEAN_LINE_X)
                if (oceanRight > 0f) {
                    drawRect(
                        color = Color(0xFF0A3E5E),
                        topLeft = Offset(0f, 0f),
                        size = Size(oceanRight.coerceAtMost(size.width), size.height)
                    )
                }

                // Subtle Tactical Radar Range Rings
                drawCircle(Color.White.copy(alpha = 0.08f), radius = size.width * 0.24f, center = Offset(cx, cy), style = Stroke(1f))
                drawCircle(Color.White.copy(alpha = 0.06f), radius = size.width * 0.44f, center = Offset(cx, cy), style = Stroke(1f))

                // Road Grid
                for (rx in LosSantoshWorld.roadXCoords) {
                    val sx = mapX(rx)
                    drawLine(Color(0xFF475569), Offset(sx, 0f), Offset(sx, size.height), strokeWidth = 2.6f)
                }
                for (rz in LosSantoshWorld.roadZCoords) {
                    val sy = mapZ(rz)
                    drawLine(Color(0xFF475569), Offset(0f, sy), Offset(size.width, sy), strokeWidth = 2.6f)
                }

                // Colored Shop Blips
                hud.minimapShops.forEach { (sx, sz, rgb) ->
                    drawCircle(
                        color = Color(rgb),
                        radius = 4.4f,
                        center = Offset(
                            mapX(sx).coerceIn(4f, size.width - 4f),
                            mapZ(sz).coerceIn(4f, size.height - 4f)
                        )
                    )
                }

                // Girlfriend Romance Blips
                hud.minimapGirlfriends.forEach { (gx, gz) ->
                    val pt = Offset(
                        mapX(gx).coerceIn(5f, size.width - 5f),
                        mapZ(gz).coerceIn(5f, size.height - 5f)
                    )
                    drawCircle(ViceMagenta, radius = 4.8f, center = pt)
                    drawCircle(Color.White, radius = 1.9f, center = pt)
                }

                // Vehicles
                hud.minimapVehicles.forEach { (vx, vz) ->
                    drawCircle(Color(0xFF94A3B8), radius = 2.1f, center = Offset(mapX(vx), mapZ(vz)))
                }

                // Police Chasers
                hud.minimapPolice.forEach { (px, pz) ->
                    drawCircle(WantedCrimson, radius = 4.4f, center = Offset(mapX(px), mapZ(pz)))
                }

                // Remote Multiplayer Players
                hud.minimapRemotes.forEach { (rx, rz) ->
                    drawCircle(ViceMagenta, radius = 4.6f, center = Offset(mapX(rx), mapZ(rz)))
                }

                // Custom GPS Waypoint + Route Line
                if (hud.waypointX != null && hud.waypointZ != null) {
                    val wpx = mapX(hud.waypointX).coerceIn(5f, size.width - 5f)
                    val wpy = mapZ(hud.waypointZ).coerceIn(5f, size.height - 5f)
                    drawLine(ViceMagenta.copy(alpha = 0.85f), Offset(cx, cy), Offset(wpx, wpy), strokeWidth = 2.5f)
                    drawCircle(ViceMagenta, radius = 5.5f, center = Offset(wpx, wpy))
                }

                // Active Mission Target Waypoint
                hud.activeMission?.let { m ->
                    val tx = mapX(m.mission.targetX.toFloat()).coerceIn(6f, size.width - 6f)
                    val ty = mapZ(m.mission.targetZ.toFloat()).coerceIn(6f, size.height - 6f)
                    drawLine(SunsetGold.copy(alpha = 0.75f), Offset(cx, cy), Offset(tx, ty), strokeWidth = 2.2f)
                    drawCircle(
                        color = SunsetGold,
                        radius = 6f,
                        center = Offset(tx, ty)
                    )
                }

                // Player Field-of-View Cone + Arrow in Center
                val deg = (hud.playerYaw * 180f / PI).toFloat()
                rotate(degrees = -deg, pivot = Offset(cx, cy)) {
                    val fovCone = Path().apply {
                        moveTo(cx, cy)
                        lineTo(cx - 18f, cy - 34f)
                        lineTo(cx + 18f, cy - 34f)
                        close()
                    }
                    drawPath(fovCone, color = CoastalTeal.copy(alpha = 0.18f))

                    val arrow = Path().apply {
                        moveTo(cx, cy - 8.5f)
                        lineTo(cx - 5.5f, cy + 6f)
                        lineTo(cx, cy + 3f)
                        lineTo(cx + 5.5f, cy + 6f)
                        close()
                    }
                    drawPath(arrow, color = CoastalTeal)
                }
            }
        }
        // North ("N") Compass Badge
        Surface(
            color = ObsidianAsphalt,
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-6).dp)
                .size(16.dp)
                .border(1.dp, SunsetGold, CircleShape)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text("N", style = MaterialTheme.typography.labelSmall, color = SunsetGold, fontWeight = FontWeight.Bold)
            }
        }
        // Subtle "MAP" hint pill on bottom-right corner of radar
        Surface(
            color = ObsidianAsphalt.copy(alpha = 0.88f),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(4.dp)
                .border(0.8.dp, CoastalTeal.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
        ) {
            Text(
                text = "MAP",
                style = MaterialTheme.typography.labelSmall,
                color = CoastalTeal,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
            )
        }
    }
}

@Composable
private fun VirtualJoystick(
    onVectorChanged: (Float, Float) -> Unit
) {
    var knobX by remember { mutableFloatStateOf(0f) }
    var knobY by remember { mutableFloatStateOf(0f) }
    val maxRadiusPx = with(LocalDensity.current) { 46.dp.toPx() }

    Box(
        modifier = Modifier
            .size(132.dp)
            .clip(CircleShape)
            .background(ObsidianAsphalt.copy(alpha = 0.48f))
            .border(2.dp, Color.White.copy(alpha = 0.25f), CircleShape)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        knobX = 0f; knobY = 0f
                        onVectorChanged(0f, 0f)
                    },
                    onDragCancel = {
                        knobX = 0f; knobY = 0f
                        onVectorChanged(0f, 0f)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val nx = knobX + dragAmount.x
                        val ny = knobY + dragAmount.y
                        val dist = sqrt(nx * nx + ny * ny)
                        if (dist > maxRadiusPx) {
                            knobX = nx / dist * maxRadiusPx
                            knobY = ny / dist * maxRadiusPx
                        } else {
                            knobX = nx
                            knobY = ny
                        }
                        onVectorChanged(
                            (knobX / maxRadiusPx).coerceIn(-1f, 1f),
                            (-knobY / maxRadiusPx).coerceIn(-1f, 1f)
                        )
                    }
                )
            }
            .testTag("virtual_joystick"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(knobX.roundToInt(), knobY.roundToInt()) }
                .size(54.dp)
                .clip(CircleShape)
                .background(SunsetGold.copy(alpha = 0.86f))
                .border(2.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.AutoMirrored.Filled.DirectionsRun, null, tint = ObsidianAsphalt, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun ActionCircleButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = ObsidianAsphalt.copy(alpha = 0.78f),
        shape = CircleShape,
        modifier = modifier
            .size(58.dp)
            .clip(CircleShape)
            .border(1.5.dp, tint, CircleShape)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, label, tint = tint, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White)
        }
    }
}

@Composable
private fun HoldPadButton(
    label: String,
    tint: Color,
    widthDp: Int,
    onHoldChanged: (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .size(width = widthDp.dp, height = 58.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (pressed) tint.copy(alpha = 0.9f) else ObsidianAsphalt.copy(alpha = 0.78f)
            )
            .border(2.dp, tint, RoundedCornerShape(16.dp))
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        onHoldChanged(true)
                        tryAwaitRelease()
                        pressed = false
                        onHoldChanged(false)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (pressed) ObsidianAsphalt else Color.White,
            fontWeight = FontWeight.Bold
        )
    }
}
