package com.example.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.BuiltInMissions
import com.example.data.CustomMission
import com.example.data.DistrictId
import com.example.data.MissionObjectiveType
import com.example.data.VehicleType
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MissionsScreen(
    viewModel: GameViewModel,
    onBack: () -> Unit,
    onLaunchMission: (CustomMission) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableIntStateOf(0) }
    val customMissionsState by viewModel.customMissions.collectAsStateWithLifecycle()
    val aiState by viewModel.aiMissionState.collectAsStateWithLifecycle()
    val notice by viewModel.actionNotice.collectAsStateWithLifecycle()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianAsphalt)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(48.dp).testTag("missions_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
                    }
                    Spacer(Modifier.width(4.dp))
                    Column {
                        Text("CUSTOM MISSIONS", style = MaterialTheme.typography.displayMedium, color = Color.White)
                        Text("Story Contracts • AI Director • Custom Builder", style = MaterialTheme.typography.labelSmall, color = CoastalTeal)
                    }
                }

                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MidnightSlate,
                    contentColor = SunsetGold
                ) {
                    Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("MISSIONS") })
                    Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("AI DIRECTOR") })
                    Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("BUILDER") })
                }

                if (notice != null) {
                    Surface(
                        color = ElevatedGlass,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().clickable { viewModel.clearActionNotice() }
                    ) {
                        Text(
                            text = notice ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SunsetGold,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                when (selectedTab) {
                    0 -> {
                        val cloudList = (customMissionsState as? UiState.Success<List<CustomMission>>)?.data.orEmpty()
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (cloudList.isNotEmpty()) {
                                item {
                                    Text("YOUR CUSTOM & AI MISSIONS", style = MaterialTheme.typography.titleMedium, color = CoastalTeal)
                                }
                                items(cloudList, key = { it.id }) { m ->
                                    MissionCard(
                                        mission = m,
                                        canDelete = true,
                                        onPlay = { onLaunchMission(m) },
                                        onDelete = { viewModel.deleteCustomMission(m.id) }
                                    )
                                }
                            }
                            item {
                                Text("LOS SANTOSH STORY CONTRACTS", style = MaterialTheme.typography.titleMedium, color = SunsetGold)
                            }
                            items(BuiltInMissions.defaults, key = { it.id }) { m ->
                                MissionCard(
                                    mission = m,
                                    canDelete = false,
                                    onPlay = { onLaunchMission(m) },
                                    onDelete = {}
                                )
                            }
                        }
                    }

                    1 -> {
                        var prompt by remember { mutableStateOf("High-speed midnight police chase from Downtown to Del Perro Pier on a sport bike") }
                        Column(
                            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                color = MidnightSlate,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, ViceMagenta.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Filled.AutoAwesome, null, tint = ViceMagenta)
                                        Text("AI MISSION DIRECTOR", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                                    }
                                    Text(
                                        "Describe the heist, stunt, or pursuit you want across Los Santosh. The AI Director plots coordinates, vehicle, wanted level, and payout.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary
                                    )
                                    OutlinedTextField(
                                        value = prompt,
                                        onValueChange = { prompt = it.take(240) },
                                        label = { Text("Mission Idea") },
                                        minLines = 2,
                                        maxLines = 4,
                                        modifier = Modifier.fillMaxWidth().testTag("ai_mission_prompt_input")
                                    )
                                    Button(
                                        onClick = { viewModel.generateAiMission(prompt) },
                                        enabled = aiState !is UiState.Loading,
                                        colors = ButtonDefaults.buttonColors(containerColor = ViceMagenta, contentColor = Color.White),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("generate_ai_mission_button")
                                    ) {
                                        if (aiState is UiState.Loading) {
                                            CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                                            Spacer(Modifier.width(10.dp))
                                            Text("DRAFTING CONTRACT...")
                                        } else {
                                            Icon(Icons.Filled.AutoAwesome, null)
                                            Spacer(Modifier.width(8.dp))
                                            Text("GENERATE MISSION", style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                }
                            }

                            when (val ai = aiState) {
                                is UiState.Error -> {
                                    Surface(
                                        color = WantedCrimson.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth().border(1.dp, WantedCrimson, RoundedCornerShape(14.dp))
                                    ) {
                                        Text(ai.message, style = MaterialTheme.typography.bodyMedium, color = Color.White, modifier = Modifier.padding(14.dp))
                                    }
                                }
                                is UiState.Success -> {
                                    val generated = ai.data
                                    if (generated != null) {
                                        MissionCard(
                                            mission = generated,
                                            canDelete = false,
                                            onPlay = { onLaunchMission(generated) },
                                            onDelete = {},
                                            extraAction = {
                                                OutlinedButton(
                                                    onClick = { viewModel.saveMissionToCloud(generated) { selectedTab = 0 } },
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Icon(Icons.Filled.Save, null, tint = CoastalTeal)
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("SAVE TO MY MISSIONS", color = CoastalTeal)
                                                }
                                            }
                                        )
                                    }
                                }
                                is UiState.Loading -> Unit
                            }
                        }
                    }

                    2 -> {
                        var title by remember { mutableStateOf("Sunset Boulevard Blitz") }
                        var briefing by remember { mutableStateOf("Outrun the cops from Downtown to Vespucci Beach!") }
                        var startDistrict by remember { mutableStateOf(DistrictId.DOWNTOWN) }
                        var targetDistrict by remember { mutableStateOf(DistrictId.VESPUCCI_BEACH) }
                        var objective by remember { mutableStateOf(MissionObjectiveType.RACE) }
                        var vehicle by remember { mutableStateOf(VehicleType.BANSHEE) }
                        var wantedStars by remember { mutableFloatStateOf(2f) }
                        var timeLimit by remember { mutableFloatStateOf(90f) }
                        var reward by remember { mutableFloatStateOf(20000f) }

                        Column(
                            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = title,
                                onValueChange = { title = it.take(60) },
                                label = { Text("Mission Title") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("builder_title_input")
                            )
                            OutlinedTextField(
                                value = briefing,
                                onValueChange = { briefing = it.take(350) },
                                label = { Text("Briefing") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Text("OBJECTIVE TYPE", style = MaterialTheme.typography.labelLarge, color = SunsetGold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MissionObjectiveType.entries.forEach { obj ->
                                    FilterChip(
                                        selected = objective == obj,
                                        onClick = { objective = obj },
                                        label = { Text(obj.label) }
                                    )
                                }
                            }

                            Text("START DISTRICT", style = MaterialTheme.typography.labelLarge, color = CoastalTeal)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DistrictId.entries.forEach { d ->
                                    FilterChip(
                                        selected = startDistrict == d,
                                        onClick = { startDistrict = d },
                                        label = { Text(d.title.substringBefore(" ")) }
                                    )
                                }
                            }

                            Text("TARGET DISTRICT", style = MaterialTheme.typography.labelLarge, color = ViceMagenta)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DistrictId.entries.forEach { d ->
                                    FilterChip(
                                        selected = targetDistrict == d,
                                        onClick = { targetDistrict = d },
                                        label = { Text(d.title.substringBefore(" ")) }
                                    )
                                }
                            }

                            Text("MISSION VEHICLE", style = MaterialTheme.typography.labelLarge, color = SunsetOrange)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                VehicleType.entries.forEach { v ->
                                    FilterChip(
                                        selected = vehicle == v,
                                        onClick = { vehicle = v },
                                        label = { Text(v.displayName) }
                                    )
                                }
                            }

                            Text("Wanted Stars: ${wantedStars.toInt()} ★", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                            Slider(value = wantedStars, onValueChange = { wantedStars = it }, valueRange = 0f..5f, steps = 4)

                            Text("Time Limit: ${timeLimit.toInt()}s", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                            Slider(value = timeLimit, onValueChange = { timeLimit = it }, valueRange = 30f..240f)

                            Text("Payout: $${reward.toInt()}", style = MaterialTheme.typography.bodyMedium, color = MoneyEmerald)
                            Slider(value = reward, onValueChange = { reward = it }, valueRange = 2000f..75000f)

                            Button(
                                onClick = {
                                    val custom = CustomMission(
                                        userId = viewModel.currentUserId,
                                        title = title.ifBlank { "Custom Run" },
                                        briefing = briefing.ifBlank { "Complete the Los Santosh contract." },
                                        objectiveType = objective.name,
                                        district = targetDistrict.title,
                                        startX = startDistrict.centerX.toDouble(),
                                        startZ = startDistrict.centerZ.toDouble(),
                                        targetX = targetDistrict.centerX.toDouble(),
                                        targetZ = targetDistrict.centerZ.toDouble(),
                                        rewardCash = reward.toLong(),
                                        timeLimitSec = timeLimit.toLong(),
                                        wantedStars = wantedStars.toLong(),
                                        vehicleType = vehicle.name,
                                        aiGenerated = false
                                    )
                                    viewModel.saveMissionToCloud(custom) {
                                        selectedTab = 0
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = SunsetGold, contentColor = ObsidianAsphalt),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_custom_mission_button")
                            ) {
                                Icon(Icons.Filled.Add, null)
                                Spacer(Modifier.width(8.dp))
                                Text("SAVE CUSTOM MISSION", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MissionCard(
    mission: CustomMission,
    canDelete: Boolean,
    onPlay: () -> Unit,
    onDelete: () -> Unit,
    extraAction: (@Composable () -> Unit)? = null
) {
    val accent = if (mission.aiGenerated) ViceMagenta else SunsetGold
    Surface(
        color = MidnightSlate,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (mission.aiGenerated) Icons.Filled.AutoAwesome else Icons.Filled.Flag,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = mission.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (canDelete) {
                    IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Delete, "Delete mission", tint = TextSecondary)
                    }
                }
            }

            Text(mission.briefing, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "${mission.district} • ${VehicleType.fromRaw(mission.vehicleType).displayName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CoastalTeal
                )
                Text(
                    "+$${mission.rewardCash} • ${mission.timeLimitSec}s",
                    style = MaterialTheme.typography.labelLarge,
                    color = MoneyEmerald
                )
            }

            Button(
                onClick = onPlay,
                colors = ButtonDefaults.buttonColors(containerColor = SunsetGold, contentColor = ObsidianAsphalt),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Filled.PlayArrow, null)
                Spacer(Modifier.width(6.dp))
                Text("START CONTRACT", style = MaterialTheme.typography.labelLarge)
            }

            extraAction?.invoke()
        }
    }
}
