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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FamilyLifeState
import com.example.data.GirlfriendCatalog
import com.example.data.HudSnapshot
import com.example.data.LuxuryCatalog
import com.example.data.RelationshipStage
import com.example.data.VehicleType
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

enum class LifeTab(val title: String) {
    ROMANCE("Girlfriend"),
    FAMILY("Family & Baby"),
    LUXURY("Aish & Villa")
}

@Composable
fun LifeGoalsOverlay(
    hud: HudSnapshot,
    cashBalance: Long,
    family: FamilyLifeState,
    initialTab: LifeTab = LifeTab.ROMANCE,
    viewModel: GameViewModel,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    var activeTab by remember { mutableStateOf(initialTab) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.64f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = ObsidianAsphalt,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .widthIn(max = 660.dp)
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.94f)
                .border(
                    width = 2.dp,
                    brush = Brush.linearGradient(listOf(ViceMagenta, SunsetGold, CoastalTeal)),
                    shape = RoundedCornerShape(24.dp)
                )
                .testTag("life_goals_overlay")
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
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(ViceMagenta.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Favorite, contentDescription = null, tint = ViceMagenta)
                        }
                        Column {
                            Text(
                                text = "LOVE, FAMILY & AISH LIFE",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "${family.lifestyleTitle} • Cash: $$cashBalance",
                                style = MaterialTheme.typography.labelSmall,
                                color = SunsetGold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_life_goals_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close Love & Family", tint = WantedCrimson)
                    }
                }

                // 3-Pillar Main Motive Summary Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ElevatedGlass)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MotiveBadge(
                        title = "1. GIRLFRIEND",
                        value = family.girlfriendName ?: "Not Yet",
                        done = family.activeGirlfriendId != null,
                        accent = ViceMagenta,
                        modifier = Modifier.weight(1f)
                    )
                    MotiveBadge(
                        title = "2. FAMILY / KIDS",
                        value = if (family.children.isEmpty()) family.stage.label else "${family.children.size} Kid(s)",
                        done = family.children.isNotEmpty(),
                        accent = MoneyEmerald,
                        modifier = Modifier.weight(1f)
                    )
                    MotiveBadge(
                        title = "3. AISH / LUXURY",
                        value = "${family.luxuryPoints} PTS",
                        done = family.luxuryPoints >= 50,
                        accent = SunsetGold,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Tab Switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LifeTab.entries.forEach { tab ->
                        val selected = tab == activeTab
                        val accent = when (tab) {
                            LifeTab.ROMANCE -> ViceMagenta
                            LifeTab.FAMILY -> MoneyEmerald
                            LifeTab.LUXURY -> SunsetGold
                        }
                        Surface(
                            color = if (selected) accent.copy(alpha = 0.22f) else MidnightSlate,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.5.dp, if (selected) accent else SteelBorder, RoundedCornerShape(12.dp))
                                .clickable { activeTab = tab }
                                .testTag("life_tab_${tab.name.lowercase()}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = tab.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) accent else Color.White,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                // Tab Content
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (activeTab) {
                        LifeTab.ROMANCE -> RomanceTabContent(
                            hud = hud,
                            family = family,
                            viewModel = viewModel,
                            onJumpToFamily = { activeTab = LifeTab.FAMILY },
                            onCloseWorldAction = onClose
                        )
                        LifeTab.FAMILY -> FamilyTabContent(
                            family = family,
                            viewModel = viewModel,
                            onJumpToRomance = { activeTab = LifeTab.ROMANCE },
                            onCloseWorldAction = onClose
                        )
                        LifeTab.LUXURY -> LuxuryAishTabContent(
                            cashBalance = cashBalance,
                            family = family,
                            viewModel = viewModel,
                            onCloseWorldAction = onClose
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
}

@Composable
private fun MotiveBadge(
    title: String,
    value: String,
    done: Boolean,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MidnightSlate,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.border(1.dp, if (done) accent else SteelBorder, RoundedCornerShape(12.dp))
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1)
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                color = if (done) accent else Color.White,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RomanceTabContent(
    hud: HudSnapshot,
    family: FamilyLifeState,
    viewModel: GameViewModel,
    onJumpToFamily: () -> Unit,
    onCloseWorldAction: () -> Unit
) {
    val activePartner = GirlfriendCatalog.byId(family.activeGirlfriendId)
    if (activePartner != null) {
        Surface(
            color = MidnightSlate,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, ViceMagenta, RoundedCornerShape(16.dp))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = activePartner.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "${family.stage.label} • ${family.datesCompleted} Dates",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(family.stage.badgeColorRgb)
                        )
                    }
                    Surface(
                        color = ViceMagenta.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "LOVE ${family.affectionScore}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = ViceMagenta,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                LinearProgressIndicator(
                    progress = { (family.affectionScore / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = ViceMagenta,
                    trackColor = ObsidianAsphalt
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { viewModel.togglePartnerFollow() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (family.girlfriendFollowing) CoastalTeal else ElevatedGlass,
                            contentColor = if (family.girlfriendFollowing) ObsidianAsphalt else Color.White
                        ),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text(
                            text = if (family.girlfriendFollowing) "CRUISING TOGETHER" else "CALL TO FOLLOW",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Button(
                        onClick = {
                            viewModel.goOnDate(activePartner)
                            onCloseWorldAction()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SunsetGold, contentColor = ObsidianAsphalt),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("SUNSET DATE (+LOVE)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.sendRomanceGift("Red Roses & Perfume", 350L, 18, 10) },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("SEND GIFT ($350)", style = MaterialTheme.typography.labelSmall, color = SunsetGold)
                    }
                    if (family.stage != RelationshipStage.MARRIED && family.stage != RelationshipStage.FAMILY) {
                        Button(
                            onClick = { viewModel.proposeMarriage() },
                            colors = ButtonDefaults.buttonColors(containerColor = MoneyEmerald, contentColor = ObsidianAsphalt),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("propose_marriage_button")
                        ) {
                            Icon(Icons.Filled.Diamond, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("MARRY ($1,500)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Button(
                            onClick = onJumpToFamily,
                            colors = ButtonDefaults.buttonColors(containerColor = MoneyEmerald, contentColor = ObsidianAsphalt),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Filled.ChildCare, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("FAMILY & BABY", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    Text(
        text = "MEET GIRLFRIENDS IN LOS SANTOSH",
        style = MaterialTheme.typography.labelLarge,
        color = SunsetGold,
        fontWeight = FontWeight.Bold
    )

    GirlfriendCatalog.candidates.forEach { gf ->
        val dist = LosSantoshWorld.distance2D(hud.playerX, hud.playerZ, gf.x, gf.z).toInt()
        val isCurrent = family.activeGirlfriendId == gf.id
        Surface(
            color = MidnightSlate,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, if (isCurrent) ViceMagenta else Color(gf.outfitRgb).copy(alpha = 0.55f), RoundedCornerShape(14.dp))
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${gf.name} ${if (isCurrent) "• YOUR PARTNER" else ""}",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color(gf.outfitRgb),
                            fontWeight = FontWeight.Bold
                        )
                        Text(gf.vibe, style = MaterialTheme.typography.labelSmall, color = Color.White)
                        Text("${gf.favoriteSpot} • ${dist}m away", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            viewModel.simulation.setWaypoint(gf.x, gf.z)
                            viewModel.showNotice("GPS set to ${gf.name} (${gf.favoriteSpot})")
                            onCloseWorldAction()
                        },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Filled.LocationOn, null, tint = CoastalTeal, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("GPS ROUTE", style = MaterialTheme.typography.labelSmall, color = CoastalTeal)
                    }
                    Button(
                        onClick = {
                            viewModel.warpAndMeetGirlfriend(gf)
                            onCloseWorldAction()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ViceMagenta, contentColor = Color.White),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("date_${gf.id}")
                    ) {
                        Icon(Icons.Filled.Favorite, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isCurrent) "DATE NOW" else "MEET & DATE", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun FamilyTabContent(
    family: FamilyLifeState,
    viewModel: GameViewModel,
    onJumpToRomance: () -> Unit,
    onCloseWorldAction: () -> Unit
) {
    var babyNameInput by remember { mutableStateOf("Aarav") }
    val outfitChoices = listOf(
        "Sky Blue" to 0xFF38BDF8.toInt(),
        "Rose Pink" to 0xFFFF2E88.toInt(),
        "Gold Star" to 0xFFFFB300.toInt(),
        "Mint" to 0xFF10B981.toInt()
    )
    var selectedOutfitRgb by remember { mutableStateOf(outfitChoices.first().second) }

    if (family.activeGirlfriendId == null) {
        Surface(
            color = MidnightSlate,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, SunsetGold, RoundedCornerShape(16.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Step 1: Make a Girlfriend First!", style = MaterialTheme.typography.titleMedium, color = SunsetGold, fontWeight = FontWeight.Bold)
                Text(
                    "Meet Aanya, Sofia, Meera, or Chloe in Los Santosh first to start your family and welcome kids.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Button(
                    onClick = onJumpToRomance,
                    colors = ButtonDefaults.buttonColors(containerColor = ViceMagenta, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("CHOOSE GIRLFRIEND", fontWeight = FontWeight.Bold)
                }
            }
        }
        return
    }

    // Welcome Baby ("Bachaa Paida Karo") Card
    Surface(
        color = MidnightSlate,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, MoneyEmerald, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "WELCOME NEW BABY TO YOUR FAMILY",
                style = MaterialTheme.typography.titleSmall,
                color = MoneyEmerald,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "With ${family.girlfriendName ?: "your partner"} (${family.stage.label}). Kids appear right beside you in 3D and ride with the family!",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("Aarav", "Zoya", "Kabir", "Ananya", "Leo").forEach { presetName ->
                    Surface(
                        color = if (babyNameInput == presetName) MoneyEmerald.copy(alpha = 0.25f) else ObsidianAsphalt,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, if (babyNameInput == presetName) MoneyEmerald else SteelBorder, RoundedCornerShape(10.dp))
                            .clickable { babyNameInput = presetName }
                    ) {
                        Text(
                            text = presetName,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = babyNameInput,
                onValueChange = { if (it.length <= 18) babyNameInput = it },
                label = { Text("Baby Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                outfitChoices.forEach { (label, rgb) ->
                    val chosen = selectedOutfitRgb == rgb
                    Surface(
                        color = Color(rgb).copy(alpha = if (chosen) 0.35f else 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.5.dp, if (chosen) Color.White else Color(rgb), RoundedCornerShape(10.dp))
                            .clickable { selectedOutfitRgb = rgb }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White)
                        }
                    }
                }
            }

            Button(
                onClick = { viewModel.welcomeNewBaby(babyNameInput, selectedOutfitRgb) },
                colors = ButtonDefaults.buttonColors(containerColor = MoneyEmerald, contentColor = ObsidianAsphalt),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("welcome_baby_button")
            ) {
                Icon(Icons.Filled.ChildCare, null)
                Spacer(Modifier.width(8.dp))
                Text("WELCOME BABY (${babyNameInput.ifBlank { "Aarav" }.uppercase()})", fontWeight = FontWeight.ExtraBold)
            }
        }
    }

    // Children List & 3D Family Outing Controls
    if (family.children.isNotEmpty()) {
        Text(
            text = "YOUR CHILDREN (${family.children.size})",
            style = MaterialTheme.typography.labelLarge,
            color = SunsetGold,
            fontWeight = FontWeight.Bold
        )
        family.children.forEach { kid ->
            Surface(
                color = MidnightSlate,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color(kid.outfitRgb).copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier.size(36.dp).clip(CircleShape).background(Color(kid.outfitRgb).copy(alpha = 0.25f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.ChildCare, null, tint = Color(kid.outfitRgb))
                        }
                        Column {
                            Text(kid.name, style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
                            Text("${kid.ageLabel} • Mood ${kid.mood}%", style = MaterialTheme.typography.labelSmall, color = MoneyEmerald)
                        }
                    }
                    Text("HAPPY", style = MaterialTheme.typography.labelSmall, color = SunsetGold, fontWeight = FontWeight.Bold)
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { viewModel.toggleFamilyOuting() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (family.familyStrollActive) CoastalTeal else ElevatedGlass,
                    contentColor = if (family.familyStrollActive) ObsidianAsphalt else Color.White
                ),
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Text(
                    text = if (family.familyStrollActive) "FAMILY STROLL: ON" else "BRING KIDS OUTSIDE",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Button(
                onClick = {
                    viewModel.familyFunDay("Del Perro Pier Ice Cream & Rides", 250L, 14)
                    onCloseWorldAction()
                },
                colors = ButtonDefaults.buttonColors(containerColor = SunsetGold, contentColor = ObsidianAsphalt),
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Text("PIER ICE CREAM ($250)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }
        Button(
            onClick = {
                viewModel.spawnFamilyJoyride()
                onCloseWorldAction()
            },
            colors = ButtonDefaults.buttonColors(containerColor = SunsetOrange, contentColor = ObsidianAsphalt),
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Icon(Icons.Filled.DirectionsCar, null)
            Spacer(Modifier.width(8.dp))
            Text("SPAWN 4-DOOR FAMILY SEDAN FOR JOYRIDE", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun LuxuryAishTabContent(
    cashBalance: Long,
    family: FamilyLifeState,
    viewModel: GameViewModel,
    onCloseWorldAction: () -> Unit
) {
    // VIP Fireworks & Sunset Party Banner
    Surface(
        color = MidnightSlate,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, SunsetGold, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("AISH & ROYAL LIFESTYLE", style = MaterialTheme.typography.titleMedium, color = SunsetGold, fontWeight = FontWeight.ExtraBold)
                    Text("${family.lifestyleTitle} • Score: ${family.luxuryPoints}", style = MaterialTheme.typography.labelSmall, color = CoastalTeal)
                }
                Icon(Icons.Filled.Star, null, tint = SunsetGold, modifier = Modifier.size(28.dp))
            }
            Button(
                onClick = {
                    viewModel.celebrateAishParty()
                    onCloseWorldAction()
                },
                colors = ButtonDefaults.buttonColors(containerColor = ViceMagenta, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("throw_aish_party_button")
            ) {
                Icon(Icons.Filled.Celebration, null)
                Spacer(Modifier.width(8.dp))
                Text("THROW VIP SUNSET FIREWORKS PARTY (+12 AISH)", fontWeight = FontWeight.Bold)
            }
        }
    }

    Text(
        text = "LUXURY MANSIONS, YACHTS & CLUBS",
        style = MaterialTheme.typography.labelLarge,
        color = SunsetGold,
        fontWeight = FontWeight.Bold
    )

    LuxuryCatalog.assets.forEach { asset ->
        val owned = asset.id in family.ownedLuxuryIds
        Surface(
            color = MidnightSlate,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, if (owned) MoneyEmerald else SteelBorder, RoundedCornerShape(14.dp))
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Apartment, null, tint = if (owned) MoneyEmerald else SunsetGold)
                        Column {
                            Text(asset.title, style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
                            Text("${asset.subtitle} (${asset.district})", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }
                    Text(
                        text = if (owned) "OWNED" else "$${asset.cost}",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (owned) MoneyEmerald else SunsetGold,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!owned) {
                        Button(
                            onClick = { viewModel.buyLuxuryAsset(asset) },
                            enabled = cashBalance >= asset.cost,
                            colors = ButtonDefaults.buttonColors(containerColor = SunsetGold, contentColor = ObsidianAsphalt),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("BUY (+${asset.luxuryPoints} AISH)", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Button(
                            onClick = {
                                viewModel.simulation.visitWorldSpot(asset.x, asset.z, "ARRIVED AT ${asset.title.uppercase()}")
                                onCloseWorldAction()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MoneyEmerald, contentColor = ObsidianAsphalt),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("TELEPORT TO VILLA", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = {
                viewModel.simulation.spawnOrderedVehicle(VehicleType.BANSHEE)
                onCloseWorldAction()
            },
            modifier = Modifier.weight(1f).height(48.dp)
        ) {
            Text("LUXURY BANSHEE", color = SunsetOrange, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
        OutlinedButton(
            onClick = {
                viewModel.simulation.spawnOrderedVehicle(VehicleType.BUZZARD)
                onCloseWorldAction()
            },
            modifier = Modifier.weight(1f).height(48.dp)
        ) {
            Text("PRIVATE CHOPPER", color = CoastalTeal, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
    }
}
