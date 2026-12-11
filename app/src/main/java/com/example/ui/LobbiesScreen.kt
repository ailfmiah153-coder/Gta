package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.MultiplayerLobby
import com.example.ui.theme.CoastalTeal
import com.example.ui.theme.ElevatedGlass
import com.example.ui.theme.MidnightSlate
import com.example.ui.theme.ObsidianAsphalt
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SunsetGold
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ViceMagenta
import com.example.ui.theme.WantedCrimson

@Composable
fun LobbiesScreen(
    viewModel: GameViewModel,
    onBack: () -> Unit,
    onEnterLobbyWorld: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val lobbiesState by viewModel.publicLobbies.collectAsStateWithLifecycle()
    val notice by viewModel.actionNotice.collectAsStateWithLifecycle()
    var newLobbyName by remember { mutableStateOf("Los Santosh Free Mode") }
    var isCreating by remember { mutableStateOf(false) }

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
                modifier = Modifier.widthIn(max = 640.dp).fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.size(48.dp).testTag("lobbies_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
                        }
                        Spacer(Modifier.width(4.dp))
                        Column {
                            Text("LOS SANTOSH ONLINE", style = MaterialTheme.typography.displayMedium, color = Color.White)
                            Text("Multiplayer + Live Voice Chat • by Rousan Habib", style = MaterialTheme.typography.labelSmall, color = CoastalTeal)
                        }
                    }
                    Icon(Icons.Filled.Mic, null, tint = ViceMagenta, modifier = Modifier.size(26.dp))
                }

                // Create Lobby Card
                Surface(
                    color = MidnightSlate,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ViceMagenta.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("HOST PUBLIC SESSION", style = MaterialTheme.typography.headlineMedium, color = SunsetGold)
                        OutlinedTextField(
                            value = newLobbyName,
                            onValueChange = { newLobbyName = it.take(50) },
                            label = { Text("Session Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("lobby_name_input")
                        )
                        Button(
                            onClick = {
                                isCreating = true
                                viewModel.createAndJoinLobby(newLobbyName) { lobbyId ->
                                    isCreating = false
                                    onEnterLobbyWorld(lobbyId)
                                }
                            },
                            enabled = !isCreating && newLobbyName.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ViceMagenta,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("create_lobby_button")
                        ) {
                            if (isCreating) {
                                CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Filled.Add, null)
                                Spacer(Modifier.width(8.dp))
                                Text("CREATE & ENTER SESSION", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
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

                Text("ACTIVE PUBLIC SESSIONS", style = MaterialTheme.typography.headlineMedium, color = Color.White)

                when (val state = lobbiesState) {
                    is UiState.Loading -> {
                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = SunsetGold)
                        }
                    }
                    is UiState.Error -> {
                        Surface(
                            color = WantedCrimson.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().border(1.dp, WantedCrimson, RoundedCornerShape(14.dp))
                        ) {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                    is UiState.Success<List<MultiplayerLobby>> -> {
                        if (state.data.isEmpty()) {
                            Surface(
                                color = MidnightSlate,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().border(1.dp, SteelBorder, RoundedCornerShape(16.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Filled.Groups, null, tint = TextSecondary, modifier = Modifier.size(36.dp))
                                    Text("No active lobbies right now", style = MaterialTheme.typography.titleMedium, color = Color.White)
                                    Text("Host a public session above to invite friends & use Push-to-Talk voice chat.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                }
                            }
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                items(state.data, key = { it.id }) { lobby ->
                                    Surface(
                                        color = MidnightSlate,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .border(1.dp, SteelBorder, RoundedCornerShape(16.dp))
                                            .clickable {
                                                viewModel.joinLobby(lobby.id) { id ->
                                                    onEnterLobbyWorld(id)
                                                }
                                            }
                                            .testTag("lobby_item_${lobby.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(16.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(lobby.name, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
                                                Text(
                                                    "${lobby.memberUids.size}/16 Players • Voice Radio Enabled",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = CoastalTeal
                                                )
                                            }
                                            Surface(
                                                color = SunsetGold,
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Text(
                                                    "JOIN",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = ObsidianAsphalt,
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
