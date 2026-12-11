package com.example.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ChildMember
import com.example.data.FamilyLifeState
import com.example.data.GameSettings
import com.example.data.GraphicsPreset
import com.example.data.RelationshipStage
import com.example.data.UserProfile
import com.example.engine.LosSantoshGLView

@Composable
fun GameScreen(
    viewModel: GameViewModel,
    onOpenMissions: () -> Unit,
    onOpenLobbies: () -> Unit,
    onOpenHub: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val hud by viewModel.hudSnapshot.collectAsStateWithLifecycle()
    val profileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val activeLobbyId by viewModel.activeLobbyId.collectAsStateWithLifecycle()
    val onlinePlayers by viewModel.onlinePlayers.collectAsStateWithLifecycle()
    val isRecording by viewModel.voiceEngine.isRecording.collectAsStateWithLifecycle()
    val micAmp by viewModel.voiceEngine.micAmplitude.collectAsStateWithLifecycle()
    val isMuted by viewModel.voiceEngine.isMuted.collectAsStateWithLifecycle()
    val activeSpeaker by viewModel.voiceEngine.activeSpeaker.collectAsStateWithLifecycle()
    val notice by viewModel.actionNotice.collectAsStateWithLifecycle()
    val phoneOpen by viewModel.phoneOpen.collectAsStateWithLifecycle()
    val worldMapOpen by viewModel.worldMapOpen.collectAsStateWithLifecycle()
    val graphicsSettingsOpen by viewModel.graphicsSettingsOpen.collectAsStateWithLifecycle()
    val lifeGoalsOpen by viewModel.lifeGoalsOpen.collectAsStateWithLifecycle()
    val lifeGoalsTab by viewModel.lifeGoalsTab.collectAsStateWithLifecycle()
    val familyLife by viewModel.familyLife.collectAsStateWithLifecycle()
    val gameSettings by viewModel.gameSettings.collectAsStateWithLifecycle()
    val activeShopDialog by viewModel.activeShopDialog.collectAsStateWithLifecycle()

    val prefs = remember { context.getSharedPreferences("los_santosh_graphics", Context.MODE_PRIVATE) }
    val familyPrefs = remember { context.getSharedPreferences("los_santosh_family", Context.MODE_PRIVATE) }
    var prefsHydrated by remember { mutableStateOf(false) }
    var familyPrefsHydrated by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val preset = GraphicsPreset.fromRaw(prefs.getString("preset", GraphicsPreset.HIGH.name))
        val loaded = GameSettings(
            preset = preset,
            renderScale = prefs.getFloat("render_scale", preset.renderScale).coerceIn(0.50f, 1.25f),
            drawDistance = prefs.getFloat("draw_distance", preset.drawDistance).coerceIn(180f, 950f),
            shadowsEnabled = prefs.getBoolean("shadows", preset.shadowsEnabled),
            reflectionsEnabled = prefs.getBoolean("reflections", preset.reflectionsEnabled),
            volumetricSkyEnabled = prefs.getBoolean("volumetric_sky", preset.volumetricSkyEnabled),
            wetRoadsPuddles = prefs.getBoolean("wet_puddles", preset.wetRoadsPuddles),
            bloomTonemap = prefs.getBoolean("bloom", preset.bloomTonemap),
            fxParticles = prefs.getBoolean("fx_particles", preset.fxParticles),
            dynamicCameraFx = prefs.getBoolean("dynamic_cam", true),
            trafficCap = prefs.getInt("traffic_cap", preset.trafficCap).coerceIn(2, 12),
            pedCap = prefs.getInt("ped_cap", preset.pedCap).coerceIn(4, 30),
            showFpsCounter = prefs.getBoolean("show_fps", true)
        )
        viewModel.updateGameSettings(loaded)
        prefsHydrated = true

        val encodedKids = familyPrefs.getString("children_v1", "") ?: ""
        val parsedKids = if (encodedKids.isBlank()) {
            emptyList()
        } else {
            encodedKids.split(";;").mapNotNull { entry ->
                val parts = entry.split("|")
                if (parts.size >= 4) {
                    ChildMember(
                        id = parts[0],
                        name = parts[1],
                        ageLabel = parts[2],
                        outfitRgb = parts[3].toIntOrNull() ?: 0xFF38BDF8.toInt()
                    )
                } else {
                    null
                }
            }
        }
        val ownedLux = familyPrefs.getStringSet("owned_luxury", emptySet())?.toSet() ?: emptySet()
        val hydratedFamily = FamilyLifeState(
            activeGirlfriendId = familyPrefs.getString("gf_id", null),
            girlfriendName = familyPrefs.getString("gf_name", null),
            affectionScore = familyPrefs.getInt("affection", 0).coerceIn(0, 100),
            stage = RelationshipStage.fromRaw(familyPrefs.getString("stage", RelationshipStage.SINGLE.name)),
            datesCompleted = familyPrefs.getInt("dates_done", 0),
            children = parsedKids,
            luxuryPoints = familyPrefs.getInt("luxury_pts", 10),
            ownedLuxuryIds = ownedLux,
            girlfriendFollowing = familyPrefs.getBoolean("gf_follow", false),
            familyStrollActive = familyPrefs.getBoolean("family_stroll", false)
        )
        viewModel.hydrateFamilyLife(hydratedFamily)
        familyPrefsHydrated = true
    }

    LaunchedEffect(familyLife, familyPrefsHydrated) {
        if (!familyPrefsHydrated) return@LaunchedEffect
        val kidsStr = familyLife.children.joinToString(";;") { kid ->
            val safeId = kid.id.replace("|", "").replace(";;", "")
            val safeName = kid.name.replace("|", " ").replace(";;", " ")
            val safeAge = kid.ageLabel.replace("|", " ").replace(";;", " ")
            "$safeId|$safeName|$safeAge|${kid.outfitRgb}"
        }
        familyPrefs.edit()
            .putString("gf_id", familyLife.activeGirlfriendId)
            .putString("gf_name", familyLife.girlfriendName)
            .putInt("affection", familyLife.affectionScore)
            .putString("stage", familyLife.stage.name)
            .putInt("dates_done", familyLife.datesCompleted)
            .putString("children_v1", kidsStr)
            .putInt("luxury_pts", familyLife.luxuryPoints)
            .putStringSet("owned_luxury", familyLife.ownedLuxuryIds)
            .putBoolean("gf_follow", familyLife.girlfriendFollowing)
            .putBoolean("family_stroll", familyLife.familyStrollActive)
            .apply()
    }

    LaunchedEffect(gameSettings, prefsHydrated) {
        if (!prefsHydrated) return@LaunchedEffect
        prefs.edit()
            .putString("preset", gameSettings.preset.name)
            .putFloat("render_scale", gameSettings.renderScale)
            .putFloat("draw_distance", gameSettings.drawDistance)
            .putBoolean("shadows", gameSettings.shadowsEnabled)
            .putBoolean("reflections", gameSettings.reflectionsEnabled)
            .putBoolean("volumetric_sky", gameSettings.volumetricSkyEnabled)
            .putBoolean("wet_puddles", gameSettings.wetRoadsPuddles)
            .putBoolean("bloom", gameSettings.bloomTonemap)
            .putBoolean("fx_particles", gameSettings.fxParticles)
            .putBoolean("dynamic_cam", gameSettings.dynamicCameraFx)
            .putInt("traffic_cap", gameSettings.trafficCap)
            .putInt("ped_cap", gameSettings.pedCap)
            .putBoolean("show_fps", gameSettings.showFpsCounter)
            .apply()
    }

    BackHandler(enabled = activeShopDialog != null) {
        viewModel.closeShop()
    }
    BackHandler(enabled = lifeGoalsOpen) {
        viewModel.closeLifeGoals()
    }
    BackHandler(enabled = graphicsSettingsOpen) {
        viewModel.closeGraphicsSettings()
    }
    BackHandler(enabled = worldMapOpen) {
        viewModel.closeWorldMap()
    }

    val profile = (profileState as? UiState.Success<UserProfile?>)?.data
    val cashBalance = profile?.cash ?: 15000L

    val glView = remember {
        LosSantoshGLView(
            context = context,
            simulation = viewModel.simulation,
            inputProvider = { viewModel.currentControlInput() },
            onHudSnapshot = { snapshot -> viewModel.emitHudSnapshot(snapshot) }
        )
    }

    DisposableEffect(lifecycleOwner, glView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glView.onResume()
                Lifecycle.Event.ON_PAUSE -> glView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            glView.onPause()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { glView },
            modifier = Modifier.fillMaxSize()
        )

        GameHudOverlay(
            hud = hud,
            cashBalance = cashBalance,
            isOnline = activeLobbyId != null,
            onlineCount = onlinePlayers.size,
            isRecordingVoice = isRecording,
            micAmplitude = micAmp,
            isVoiceMuted = isMuted,
            activeSpeaker = activeSpeaker,
            actionNotice = notice,
            activeShopDialog = activeShopDialog,
            gameSettings = gameSettings,
            viewModel = viewModel,
            onOpenWorldMap = { viewModel.openWorldMap() },
            onOpenPhone = { viewModel.openPhone() },
            onOpenGraphicsSettings = { viewModel.openGraphicsSettings() },
            onOpenLifeGoals = { tab -> viewModel.openLifeGoals(tab) },
            onOpenMissions = onOpenMissions,
            onOpenLobbies = onOpenLobbies,
            onLeaveWorld = {
                viewModel.stopMultiplayerSession(leaveFirestoreLobby = true)
                onOpenHub()
            }
        )

        if (worldMapOpen) {
            WorldMapOverlay(
                hud = hud,
                viewModel = viewModel,
                onClose = { viewModel.closeWorldMap() }
            )
        }

        if (phoneOpen) {
            SantoshPhoneOverlay(
                hud = hud,
                cashBalance = cashBalance,
                profile = profile,
                viewModel = viewModel,
                onCaptureSnapmatic = {
                    glView.captureSnapmaticPhoto { bitmap ->
                        glView.post {
                            viewModel.addSnapmaticPhoto(bitmap, hud.districtName)
                        }
                    }
                },
                onOpenMissions = onOpenMissions,
                onOpenOnlineLobbies = onOpenLobbies,
                onOpenGraphicsSettings = { viewModel.openGraphicsSettings() },
                onOpenLifeGoals = { viewModel.openLifeGoals(LifeTab.ROMANCE) },
                onClose = { viewModel.closePhone() }
            )
        }

        if (graphicsSettingsOpen) {
            GraphicsSettingsOverlay(
                hud = hud,
                settings = gameSettings,
                onSelectPreset = { viewModel.applyGraphicsPreset(it) },
                onUpdateSettings = { viewModel.updateGameSettings(it) },
                onClose = { viewModel.closeGraphicsSettings() }
            )
        }

        if (lifeGoalsOpen) {
            LifeGoalsOverlay(
                hud = hud,
                cashBalance = cashBalance,
                family = familyLife,
                initialTab = lifeGoalsTab,
                viewModel = viewModel,
                onClose = { viewModel.closeLifeGoals() }
            )
        }
    }
}
