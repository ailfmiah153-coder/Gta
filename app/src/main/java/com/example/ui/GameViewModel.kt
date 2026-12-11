package com.example.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.VoiceCommsEngine
import com.example.data.AiMissionDirector
import com.example.data.BuiltInMissions
import com.example.data.CustomMission
import com.example.data.FamilyLifeState
import com.example.data.GameSettings
import com.example.data.GirlfriendCandidate
import com.example.data.GraphicsPreset
import com.example.data.HudSnapshot
import com.example.data.LobbyPlayerState
import com.example.data.LosSantoshRepository
import com.example.data.LuxuryAsset
import com.example.data.MultiplayerLobby
import com.example.data.RadioStation
import com.example.data.RemotePlayerRender
import com.example.data.ShopLocation
import com.example.data.SnapmaticPhoto
import com.example.data.UserProfile
import com.example.data.VehicleType
import com.example.data.WeaponType
import com.example.engine.ControlInput
import com.example.engine.WorldSimulation
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class GameViewModel(
    private val repository: LosSantoshRepository,
    private val aiDirector: AiMissionDirector,
    val voiceEngine: VoiceCommsEngine,
    val currentUserId: String,
    initialDisplayName: String
) : ViewModel() {

    private val _displayName = MutableStateFlow(
        initialDisplayName.ifBlank { "Driver_${currentUserId.take(5)}" }.take(40)
    )
    val displayName: StateFlow<String> = _displayName.asStateFlow()

    val simulation = WorldSimulation(VehicleType.BANSHEE)

    private val _controlInput = MutableStateFlow(ControlInput())
    fun currentControlInput(): ControlInput = _controlInput.value

    fun updateControlInput(transform: (ControlInput) -> ControlInput) {
        _controlInput.value = transform(_controlInput.value)
    }

    private val _hudSnapshot = MutableStateFlow(HudSnapshot())
    val hudSnapshot: StateFlow<HudSnapshot> = _hudSnapshot.asStateFlow()

    private val _familyLife = MutableStateFlow(FamilyLifeState())
    val familyLife: StateFlow<FamilyLifeState> = _familyLife.asStateFlow()

    fun emitHudSnapshot(snapshot: HudSnapshot) {
        _hudSnapshot.value = snapshot
        if (snapshot.familyState != _familyLife.value) {
            _familyLife.value = snapshot.familyState
        }
    }

    private val _actionNotice = MutableStateFlow<String?>(null)
    val actionNotice: StateFlow<String?> = _actionNotice.asStateFlow()

    fun clearActionNotice() {
        _actionNotice.value = null
    }

    fun showNotice(msg: String) {
        _actionNotice.value = msg
    }

    private val _activeLobbyId = MutableStateFlow<String?>(null)
    val activeLobbyId: StateFlow<String?> = _activeLobbyId.asStateFlow()

    private val _onlinePlayers = MutableStateFlow<List<LobbyPlayerState>>(emptyList())
    val onlinePlayers: StateFlow<List<LobbyPlayerState>> = _onlinePlayers.asStateFlow()

    private val _aiMissionState = MutableStateFlow<UiState<CustomMission?>>(UiState.Success(null))
    val aiMissionState: StateFlow<UiState<CustomMission?>> = _aiMissionState.asStateFlow()

    private val _phoneOpen = MutableStateFlow(false)
    val phoneOpen: StateFlow<Boolean> = _phoneOpen.asStateFlow()

    private val _worldMapOpen = MutableStateFlow(false)
    val worldMapOpen: StateFlow<Boolean> = _worldMapOpen.asStateFlow()

    private val _graphicsSettingsOpen = MutableStateFlow(false)
    val graphicsSettingsOpen: StateFlow<Boolean> = _graphicsSettingsOpen.asStateFlow()

    private val _lifeGoalsOpen = MutableStateFlow(false)
    val lifeGoalsOpen: StateFlow<Boolean> = _lifeGoalsOpen.asStateFlow()

    private val _lifeGoalsTab = MutableStateFlow(LifeTab.ROMANCE)
    val lifeGoalsTab: StateFlow<LifeTab> = _lifeGoalsTab.asStateFlow()

    private val _gameSettings = MutableStateFlow(GameSettings())
    val gameSettings: StateFlow<GameSettings> = _gameSettings.asStateFlow()

    private val _activeShopDialog = MutableStateFlow<ShopLocation?>(null)
    val activeShopDialog: StateFlow<ShopLocation?> = _activeShopDialog.asStateFlow()

    private val _snapmaticPhotos = MutableStateFlow<List<SnapmaticPhoto>>(emptyList())
    val snapmaticPhotos: StateFlow<List<SnapmaticPhoto>> = _snapmaticPhotos.asStateFlow()

    private val _bleeterPosts = MutableStateFlow(
        listOf(
            "Rousan Habib" to "Welcome to Los Santosh! Explore Vinewood Hills, Vespucci Beach & Elysian Airfield.",
            "Lester Crest" to "Need heat off your back? Call me from SantoshPhone Contacts anytime.",
            "Maze Bank Alert" to "Legendary Motorsport & Warstock now deliver straight to your GPS."
        )
    )
    val bleeterPosts: StateFlow<List<Pair<String, String>>> = _bleeterPosts.asStateFlow()

    private val _ownedProperties = MutableStateFlow<Set<String>>(emptySet())
    val ownedProperties: StateFlow<Set<String>> = _ownedProperties.asStateFlow()

    private var multiplayerSyncJob: Job? = null
    private var multiplayerObserveJob: Job? = null
    private var voiceObserveJob: Job? = null
    private var hasCreatedPlayerDoc = false

    val userProfile: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { profile ->
            if (profile != null) {
                _displayName.value = profile.displayName
                simulation.setStarterVehicle(VehicleType.fromRaw(profile.favoriteVehicle))
            }
            UiState.Success(profile)
        }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            val root = fsErr ?: error
            Log.w(TAG, "Profile observation error", root)
            emit(UiState.Error(root.message ?: "Failed to load profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val customMissions: StateFlow<UiState<List<CustomMission>>> = repository.observeCustomMissions(currentUserId)
        .map<List<CustomMission>, UiState<List<CustomMission>>> { list ->
            simulation.availableMissions = BuiltInMissions.defaults + list
            UiState.Success(list)
        }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            val root = fsErr ?: error
            Log.w(TAG, "Missions observation error", root)
            emit(UiState.Error(root.message ?: "Failed to load custom missions"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val publicLobbies: StateFlow<UiState<List<MultiplayerLobby>>> = repository.observePublicLobbies()
        .map<List<MultiplayerLobby>, UiState<List<MultiplayerLobby>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            val root = fsErr ?: error
            Log.w(TAG, "Lobbies observation error", root)
            emit(UiState.Error(root.message ?: "Failed to load lobbies"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val allPlayableMissions: StateFlow<List<CustomMission>> = customMissions
        .map { state ->
            when (state) {
                is UiState.Success -> BuiltInMissions.defaults + state.data
                else -> BuiltInMissions.defaults
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = BuiltInMissions.defaults
        )

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUserId, _displayName.value)
        }

        simulation.onMissionFinished = { mission, passed ->
            viewModelScope.launch {
                if (passed) {
                    val result = repository.recordMissionPayout(currentUserId, mission.rewardCash)
                    if (result.isSuccess) {
                        _actionNotice.value = "Mission Passed! +$${mission.rewardCash} banked"
                    } else {
                        _actionNotice.value = "Mission Passed! (Offline payout pending)"
                    }
                } else {
                    _actionNotice.value = "Mission Failed: Time expired"
                }
            }
        }
    }

    fun selectFavoriteVehicle(vehicleType: VehicleType) {
        simulation.setStarterVehicle(vehicleType)
        viewModelScope.launch {
            repository.updateFavoriteVehicle(currentUserId, vehicleType)
        }
    }

    fun openPhone() {
        _phoneOpen.value = true
    }

    fun closePhone() {
        _phoneOpen.value = false
    }

    fun openWorldMap() {
        _worldMapOpen.value = true
    }

    fun closeWorldMap() {
        _worldMapOpen.value = false
    }

    fun openGraphicsSettings() {
        _graphicsSettingsOpen.value = true
    }

    fun closeGraphicsSettings() {
        _graphicsSettingsOpen.value = false
    }

    fun applyGraphicsPreset(preset: GraphicsPreset) {
        val next = GameSettings.fromPreset(
            preset = preset,
            showFps = _gameSettings.value.showFpsCounter,
            dynamicCam = _gameSettings.value.dynamicCameraFx
        )
        updateGameSettings(next)
        _actionNotice.value = "Graphics: ${preset.title} (${(preset.renderScale * 100).toInt()}% • ${preset.drawDistance.toInt()}m)"
    }

    fun updateGameSettings(newSettings: GameSettings) {
        _gameSettings.value = newSettings
        simulation.updateSettings(newSettings)
    }

    fun openLifeGoals(tab: LifeTab = LifeTab.ROMANCE) {
        _lifeGoalsTab.value = tab
        _lifeGoalsOpen.value = true
    }

    fun closeLifeGoals() {
        _lifeGoalsOpen.value = false
    }

    fun hydrateFamilyLife(state: FamilyLifeState) {
        _familyLife.value = state
        simulation.hydrateFamilyState(state)
    }

    fun warpAndMeetGirlfriend(gf: GirlfriendCandidate) {
        simulation.visitWorldSpot(gf.x - 3f, gf.z, "MET ${gf.name.uppercase()}")
        val updated = simulation.meetOrDateGirlfriend(gf)
        _familyLife.value = updated
        _actionNotice.value = "${gf.name} joined you in ${gf.district}! Love ${updated.affectionScore}%"
    }

    fun meetNearbyGirlfriend(gf: GirlfriendCandidate) {
        val updated = simulation.meetOrDateGirlfriend(gf)
        _familyLife.value = updated
        _actionNotice.value = "${gf.name}: Love ${updated.affectionScore}% • Cruise together for bonus Aish!"
    }

    fun goOnDate(gf: GirlfriendCandidate) {
        simulation.spawnOrderedVehicle(VehicleType.BANSHEE)
        synchronized(simulation.stateLock) {
            simulation.timeOfDay = 0.72f
        }
        val updated = simulation.boostRomance(15, 10, "SUNSET DATE WITH ${gf.name.uppercase()}! +15% LOVE")
        _familyLife.value = updated
        _actionNotice.value = "Romantic sunset ride with ${gf.name} (+15% Love, +10 Aish)"
    }

    fun sendRomanceGift(name: String, cost: Long, affectionGain: Int, luxuryGain: Int) {
        trySpendAndApply(cost, "Sent $name!") {
            _familyLife.value = simulation.boostRomance(
                affectionGain = affectionGain,
                luxuryGain = luxuryGain,
                notice = "${name.uppercase()} (+${affectionGain}% LOVE)"
            )
        }
    }

    fun proposeMarriage() {
        trySpendAndApply(1500L, "Diamond Ring accepted! Just Married!") {
            _familyLife.value = simulation.proposeMarriage()
        }
    }

    fun welcomeNewBaby(name: String, outfitRgb: Int) {
        val updated = simulation.welcomeBaby(name, outfitRgb)
        _familyLife.value = updated
        val kidName = updated.children.lastOrNull()?.name ?: "Baby"
        _actionNotice.value = "Welcome Baby $kidName! Family outing active in Los Santosh!"
    }

    fun togglePartnerFollow() {
        val updated = simulation.togglePartnerFollowing()
        _familyLife.value = updated
        _actionNotice.value = if (updated.girlfriendFollowing) {
            "${updated.girlfriendName ?: "Partner"} is cruising alongside you"
        } else {
            "${updated.girlfriendName ?: "Partner"} resting at villa"
        }
    }

    fun toggleFamilyOuting() {
        val updated = simulation.toggleFamilyStroll()
        _familyLife.value = updated
        _actionNotice.value = if (updated.familyStrollActive) {
            "Family outing active — kids are walking & riding with you!"
        } else {
            "Kids resting safe at villa"
        }
    }

    fun familyFunDay(activity: String, cost: Long, luxuryGain: Int) {
        trySpendAndApply(cost, "$activity with the family!") {
            _familyLife.value = simulation.playWithFamily(activity, luxuryGain)
        }
    }

    fun spawnFamilyJoyride() {
        simulation.spawnOrderedVehicle(VehicleType.KURUMA)
        _familyLife.value = simulation.playWithFamily("4-Door Family Joyride", 10)
        _actionNotice.value = "4-Door Kuruma spawned for the whole family! (+10 Aish)"
    }

    fun buyLuxuryAsset(asset: LuxuryAsset) {
        if (asset.id in _familyLife.value.ownedLuxuryIds) {
            _actionNotice.value = "You already own ${asset.title}"
            return
        }
        trySpendAndApply(asset.cost, "Purchased ${asset.title}!") {
            _familyLife.value = simulation.acquireLuxuryAsset(asset)
        }
    }

    fun celebrateAishParty() {
        _familyLife.value = simulation.throwAishParty()
        _actionNotice.value = "VIP Aish Fireworks Party! Full Health, Armor & Wanted Cleared!"
    }

    fun openShop(shop: ShopLocation) {
        _activeShopDialog.value = shop
    }

    fun closeShop() {
        _activeShopDialog.value = null
    }

    fun addSnapmaticPhoto(bitmap: Bitmap, district: String) {
        val next = SnapmaticPhoto(
            id = "snap_${System.currentTimeMillis()}",
            title = "Los Santosh #${_snapmaticPhotos.value.size + 1}",
            district = district,
            bitmap = bitmap
        )
        _snapmaticPhotos.value = (listOf(next) + _snapmaticPhotos.value).take(12)
        _actionNotice.value = "Snapmatic saved in-memory (0 MB data/storage)"
    }

    fun postBleeter(message: String) {
        val clean = message.trim().take(140)
        if (clean.isBlank()) return
        _bleeterPosts.value = (listOf(_displayName.value to clean) + _bleeterPosts.value).take(20)
    }

    fun buyWeapon(weapon: WeaponType) {
        trySpendAndApply(weapon.priceCash, "Purchased ${weapon.displayName}") {
            simulation.unlockWeapon(weapon)
        }
    }

    fun buySnacksAndArmor(cost: Long = 350L) {
        trySpendAndApply(cost, "Full Health & Body Armor equipped") {
            simulation.refillSnacksAndArmor()
        }
    }

    fun buyLsCustomsTune(cost: Long = 750L, paintRgb: Int? = null) {
        trySpendAndApply(cost, "LS Customs Respray & Turbo installed") {
            simulation.applyLsCustomsUpgrade(paintRgb)
        }
    }

    fun buyOutfit(cost: Long = 500L, name: String, shirtRgb: Int, pantsRgb: Int) {
        trySpendAndApply(cost, "Equipped $name outfit") {
            simulation.setOutfitColors(shirtRgb, pantsRgb)
        }
    }

    fun orderVehicleDelivery(vehicle: VehicleType, cost: Long = vehicle.priceCash) {
        trySpendAndApply(cost, "${vehicle.displayName} delivered nearby!") {
            simulation.spawnOrderedVehicle(vehicle)
            selectFavoriteVehicle(vehicle)
        }
    }

    fun buyProperty(propertyId: String, title: String, cost: Long) {
        if (propertyId in _ownedProperties.value) {
            _actionNotice.value = "You already own $title"
            return
        }
        trySpendAndApply(cost, "Purchased $title via Dynasty 8!") {
            _ownedProperties.value = _ownedProperties.value + propertyId
        }
    }

    fun callLesterClearWanted() {
        trySpendAndApply(500L, "Lester cleared your Wanted stars") {
            simulation.lesterClearWanted()
        }
    }

    fun callMechanicDeliverRide() {
        val currentFav = (userProfile.value as? UiState.Success<UserProfile?>)?.data?.favoriteVehicle
        val vType = VehicleType.fromRaw(currentFav)
        simulation.spawnOrderedVehicle(vType)
        _actionNotice.value = "Mechanic delivered ${vType.displayName} nearby"
    }

    fun callPegasusBuzzard() {
        trySpendAndApply(1000L, "Pegasus delivered Buzzard Attack Chopper") {
            simulation.spawnOrderedVehicle(VehicleType.BUZZARD)
        }
    }

    fun switchRadio(station: RadioStation) {
        simulation.selectRadio(station)
        _actionNotice.value = "Tuned: ${station.title}"
    }

    private fun trySpendAndApply(cost: Long, successNotice: String, onSuccess: () -> Unit) {
        if (cost <= 0L) {
            onSuccess()
            _actionNotice.value = successNotice
            return
        }
        viewModelScope.launch {
            val res = repository.spendCash(currentUserId, cost)
            res.onSuccess {
                onSuccess()
                _actionNotice.value = "$successNotice (-$$cost)"
            }.onFailure { err ->
                _actionNotice.value = err.localizedMessage ?: "Insufficient Maze Bank funds"
            }
        }
    }

    fun generateAiMission(prompt: String) {
        viewModelScope.launch {
            _aiMissionState.value = UiState.Loading
            try {
                val mission = aiDirector.generateMission(prompt, currentUserId)
                _aiMissionState.value = UiState.Success(mission)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI mission generation failed", e)
                _aiMissionState.value = UiState.Error(e.localizedMessage ?: "AI Mission Director failed.")
            }
        }
    }

    fun saveMissionToCloud(mission: CustomMission, onSaved: (() -> Unit)? = null) {
        viewModelScope.launch {
            val res = repository.saveCustomMission(mission)
            if (res.isSuccess) {
                _actionNotice.value = "Saved \"${mission.title}\" to Los Santosh Cloud"
                onSaved?.invoke()
            } else {
                _actionNotice.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to save mission"
            }
        }
    }

    fun deleteCustomMission(missionId: String) {
        viewModelScope.launch {
            val res = repository.deleteCustomMission(missionId)
            if (res.isFailure) {
                _actionNotice.value = "Failed to delete mission"
            }
        }
    }

    fun startMission(mission: CustomMission) {
        simulation.startMission(mission)
    }

    fun createAndJoinLobby(lobbyName: String, onJoined: (String) -> Unit) {
        viewModelScope.launch {
            val createRes = repository.createLobby(lobbyName)
            createRes.onSuccess { lobbyId ->
                startMultiplayerSession(lobbyId)
                onJoined(lobbyId)
            }.onFailure { err ->
                _actionNotice.value = err.localizedMessage ?: "Could not create session"
            }
        }
    }

    fun joinLobby(lobbyId: String, onJoined: (String) -> Unit) {
        viewModelScope.launch {
            val joinRes = repository.joinLobby(lobbyId)
            joinRes.onSuccess {
                startMultiplayerSession(lobbyId)
                onJoined(lobbyId)
            }.onFailure { err ->
                _actionNotice.value = err.localizedMessage ?: "Could not join session"
            }
        }
    }

    fun startMultiplayerSession(lobbyId: String) {
        stopMultiplayerSession(leaveFirestoreLobby = false)
        _activeLobbyId.value = lobbyId
        hasCreatedPlayerDoc = false

        // 1. Observe remote players in this lobby
        multiplayerObserveJob = viewModelScope.launch {
            repository.observeLobbyPlayers(lobbyId)
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    Log.w(TAG, "Lobby players stream error", fsErr ?: error)
                }
                .collect { players ->
                    _onlinePlayers.value = players
                    val remotes = players.filter { it.userId != currentUserId }.map { p ->
                        RemotePlayerRender(
                            userId = p.userId,
                            displayName = p.displayName,
                            x = p.x.toFloat(),
                            y = p.y.toFloat(),
                            z = p.z.toFloat(),
                            yaw = p.yaw.toFloat(),
                            inVehicle = p.inVehicle,
                            vehicleType = VehicleType.fromRaw(p.vehicleType),
                            talking = p.talking,
                            wantedStars = p.wantedStars.toInt()
                        )
                    }
                    synchronized(simulation.stateLock) {
                        simulation.remotePlayers = remotes
                    }
                }
        }

        // 2. Observe online voice radio packets
        var initializedVoiceSnapshot = false
        voiceObserveJob = viewModelScope.launch {
            repository.observeVoicePackets(lobbyId)
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    Log.w(TAG, "Voice comms stream error", fsErr ?: error)
                }
                .collect { packets ->
                    if (!initializedVoiceSnapshot) {
                        initializedVoiceSnapshot = true
                        voiceEngine.markExistingPacketsAsSeen(packets.map { it.id })
                        return@collect
                    }
                    for (pkt in packets.reversed()) {
                        if (pkt.userId != currentUserId) {
                            voiceEngine.playIncomingIfNew(
                                packetId = pkt.id,
                                senderName = pkt.senderName,
                                audioBase64 = pkt.audioBase64,
                                sampleRate = pkt.sampleRate.toInt()
                            )
                        }
                    }
                }
        }

        // 3. Broadcast local player telemetry at ~3 Hz
        multiplayerSyncJob = viewModelScope.launch {
            while (isActive && _activeLobbyId.value == lobbyId) {
                val snap = _hudSnapshot.value
                val isTalking = voiceEngine.isRecording.value
                val res = repository.syncPlayerState(
                    lobbyId = lobbyId,
                    displayName = _displayName.value,
                    x = snap.playerX,
                    y = snap.playerY,
                    z = snap.playerZ,
                    yaw = snap.playerYaw,
                    speed = snap.speedKmh / 3.6f,
                    inVehicle = snap.inVehicle,
                    vehicleType = snap.vehicleType,
                    wantedStars = snap.wantedStars,
                    talking = isTalking,
                    hasCreatedDoc = hasCreatedPlayerDoc
                )
                if (res.isSuccess) {
                    hasCreatedPlayerDoc = true
                }
                delay(350L)
            }
        }
    }

    fun stopMultiplayerSession(leaveFirestoreLobby: Boolean = true) {
        val prevLobby = _activeLobbyId.value
        _activeLobbyId.value = null
        multiplayerSyncJob?.cancel()
        multiplayerObserveJob?.cancel()
        voiceObserveJob?.cancel()
        multiplayerSyncJob = null
        multiplayerObserveJob = null
        voiceObserveJob = null
        hasCreatedPlayerDoc = false
        _onlinePlayers.value = emptyList()
        synchronized(simulation.stateLock) {
            simulation.remotePlayers = emptyList()
        }
        if (leaveFirestoreLobby && prevLobby != null) {
            viewModelScope.launch {
                repository.leaveLobby(prevLobby)
            }
        }
    }

    fun startVoicePtt(): Boolean {
        if (_activeLobbyId.value == null) return false
        return voiceEngine.startRecording()
    }

    fun stopAndSendVoicePtt() {
        val lobbyId = _activeLobbyId.value ?: return
        viewModelScope.launch {
            val encoded = voiceEngine.stopRecordingAndEncode() ?: return@launch
            val (b64, durationMs) = encoded
            val snap = _hudSnapshot.value
            val res = repository.sendVoicePacket(
                lobbyId = lobbyId,
                senderName = _displayName.value,
                audioBase64 = b64,
                sampleRate = 8000L,
                durationMs = durationMs,
                posX = snap.playerX,
                posZ = snap.playerZ
            )
            if (res.isFailure) {
                _actionNotice.value = "Voice packet failed to send"
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopMultiplayerSession(leaveFirestoreLobby = true)
        voiceEngine.release()
    }

    private companion object {
        const val TAG = "GameViewModel"
    }
}
