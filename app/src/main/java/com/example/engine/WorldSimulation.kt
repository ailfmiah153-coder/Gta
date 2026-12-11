package com.example.engine

import com.example.data.ActiveMissionRuntime
import com.example.data.BuiltInMissions
import com.example.data.CharacterPresets
import com.example.data.ChildMember
import com.example.data.CustomMission
import com.example.data.ExplosionFx
import com.example.data.FamilyLifeState
import com.example.data.GameSettings
import com.example.data.GirlfriendCandidate
import com.example.data.GirlfriendCatalog
import com.example.data.HudSnapshot
import com.example.data.LuxuryAsset
import com.example.data.MissionObjectiveType
import com.example.data.NpcPedestrian
import com.example.data.ProjectileEntity
import com.example.data.RadioStation
import com.example.data.RelationshipStage
import com.example.data.RemotePlayerRender
import com.example.data.ShopLocation
import com.example.data.TireSmokeFx
import com.example.data.VehicleEntity
import com.example.data.VehicleType
import com.example.data.WeaponType
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

data class ControlInput(
    val moveX: Float = 0f,     // Joystick X (-1..1)
    val moveY: Float = 0f,     // Joystick Y (-1..1, +1 = forward)
    val throttle: Boolean = false,
    val brake: Boolean = false,
    val handbrake: Boolean = false,
    val sprint: Boolean = false,
    val heliUp: Boolean = false,
    val heliDown: Boolean = false
)

class WorldSimulation(
    initialVehicleType: VehicleType = VehicleType.BANSHEE
) {
    val stateLock = Any()

    // Player & Character Trio state
    var playerX = 0f
    var playerY = 0f
    var playerZ = 18f
    var playerYaw = 0f
    var playerVy = 0f
    var playerWalkPhase = 0f
    var playerHealth = 100f
    var playerArmor = 50f
    var playerStamina = 100f
    var isWasted = false
    var isBusted = false
    var isParachuting = false
    var specialAbilityCharge = 100f
    var specialAbilityActive = false
    var explosiveAmmoCheat = false
    var activeCharacterIndex = 0
    var customShirtRgb: Int? = null
    var customPantsRgb: Int? = null

    var playerInVehicleId: String? = null
    var activeVehicleType: VehicleType = initialVehicleType
    var activeRadio: RadioStation = RadioStation.RADIO_LOS_SANTOSH

    // Weapons & Combat
    val ownedWeapons = mutableSetOf(WeaponType.FISTS, WeaponType.PISTOL)
    val weaponAmmo = mutableMapOf(
        WeaponType.FISTS to 0,
        WeaponType.PISTOL to 48,
        WeaponType.CARBINE to 0,
        WeaponType.RPG to 0
    )
    var activeWeapon: WeaponType = WeaponType.PISTOL
    val projectiles = mutableListOf<ProjectileEntity>()
    val explosions = mutableListOf<ExplosionFx>()

    // Wanted & Crime
    var wantedStars = 0
    private var heatCooldown = 0f
    private var collisionGrace = 0f
    private var policeDamageCooldown = 1.8f
    private var bustMeter = 0f

    // Camera orbit angles (controlled by touch drag)
    var cameraYawOffset = 0f
    var cameraPitch = 0.30f

    // Day/Sunset/Night cycle (0.72 = golden sunset, smoothly progressing)
    var timeOfDay = 0.72f
    var timeCycleEnabled = true
    var cameraShakeTimer = 0f

    // Effects, GPS Waypoint & HUD notices
    var flareTimer = 0f
    var flareX = 0f
    var flareZ = 0f
    var waypointX: Float? = null
    var waypointZ: Float? = null
    private var airTimeCurrent = 0f
    private var stuntBannerTimer = 0f
    private var stuntBannerText: String? = null
    private var lsCustomsTimer = 0f
    private var lsCustomsMessage = "LS CUSTOMS: VEHICLE REPAIRED & HEAT CLEARED"
    private var smokeEmitAccum = 0f

    // World entities
    val vehicles = mutableListOf<VehicleEntity>()
    val pedestrians = mutableListOf<NpcPedestrian>()
    val smokeParticles = mutableListOf<TireSmokeFx>()
    var remotePlayers: List<RemotePlayerRender> = emptyList()

    // Missions & End-Moment Cinematics
    var availableMissions: List<CustomMission> = BuiltInMissions.defaults
    var activeMission: ActiveMissionRuntime? = null
    var lastMissionOutcome: ActiveMissionRuntime? = null
    var finaleVictoryOpen = false
    var onMissionFinished: ((CustomMission, Boolean) -> Unit)? = null

    // Live Graphics & Realism Settings + Telemetry
    var settings: GameSettings = GameSettings()
    private var liveFps: Int = 60
    private var liveRenderRes: String = ""

    // Romance, Family ("Bachaa") & Luxury ("Aish") Main Motive State
    var familyState: FamilyLifeState = FamilyLifeState()
    var partnerCompX = 3f
    var partnerCompY = 0f
    var partnerCompZ = 16f
    var partnerCompYaw = 0f
    var partnerCompWalkPhase = 0f
    val childCompStates = mutableListOf<NpcPedestrian>()
    private var dateDriveDistanceAccum = 0f

    init {
        spawnInitialWorldEntities(initialVehicleType)
    }

    fun setStarterVehicle(type: VehicleType) {
        synchronized(stateLock) {
            activeVehicleType = type
            val starter = vehicles.firstOrNull { it.id == "starter_ride" }
            if (starter != null && !starter.occupiedByPlayer) {
                val idx = vehicles.indexOf(starter)
                vehicles[idx] = starter.copy(type = type)
            }
        }
    }

    fun updateSettings(newSettings: GameSettings) {
        synchronized(stateLock) {
            settings = newSettings
            if (!newSettings.fxParticles) {
                smokeParticles.clear()
            }
            lsCustomsMessage = "GRAPHICS: ${newSettings.preset.title.uppercase()} (${(newSettings.renderScale * 100).toInt()}% RES)"
            lsCustomsTimer = 2.4f
        }
    }

    fun updateRenderTelemetry(fps: Int, resLabel: String) {
        synchronized(stateLock) {
            liveFps = fps
            liveRenderRes = resLabel
        }
    }

    fun hydrateFamilyState(state: FamilyLifeState) {
        synchronized(stateLock) {
            familyState = state
            syncCompanionSpawnsLocked()
        }
    }

    private fun syncCompanionSpawnsLocked() {
        partnerCompX = playerX + 2.2f
        partnerCompZ = playerZ + 1.4f
        partnerCompY = LosSantoshWorld.getGroundHeightWithRamps(partnerCompX, partnerCompZ)
        childCompStates.clear()
        familyState.children.forEachIndexed { idx, child ->
            val cx = playerX - 1.8f - idx * 1.1f
            val cz = playerZ + 1.8f
            childCompStates.add(
                NpcPedestrian(
                    id = 900 + idx,
                    x = cx,
                    y = LosSantoshWorld.getGroundHeightWithRamps(cx, cz),
                    z = cz,
                    yaw = playerYaw,
                    walkSpeed = 6.2f,
                    walkPhase = 0f,
                    shirtColor = child.outfitRgb,
                    pantsColor = 0xFF1E293B.toInt()
                )
            )
        }
    }

    fun meetOrDateGirlfriend(candidate: GirlfriendCandidate): FamilyLifeState {
        synchronized(stateLock) {
            val samePartner = familyState.activeGirlfriendId == candidate.id
            val nextAffection = if (samePartner) {
                (familyState.affectionScore + 15).coerceIn(0, 100)
            } else {
                28
            }
            val nextStage = when {
                samePartner && familyState.children.isNotEmpty() -> RelationshipStage.FAMILY
                samePartner && familyState.stage == RelationshipStage.MARRIED -> RelationshipStage.MARRIED
                nextAffection >= 60 -> RelationshipStage.PARTNER
                else -> RelationshipStage.DATING
            }
            familyState = familyState.copy(
                activeGirlfriendId = candidate.id,
                girlfriendName = candidate.name,
                affectionScore = nextAffection,
                stage = nextStage,
                datesCompleted = familyState.datesCompleted + 1,
                luxuryPoints = familyState.luxuryPoints + 8,
                girlfriendFollowing = true
            )
            playerHealth = (playerHealth + 25f).coerceAtMost(100f)
            playerStamina = 100f
            syncCompanionSpawnsLocked()
            lsCustomsMessage = if (samePartner) {
                "DATE WITH ${candidate.name.uppercase()} • LOVE $nextAffection%"
            } else {
                "NEW GIRLFRIEND: ${candidate.name.uppercase()} IS WITH YOU!"
            }
            lsCustomsTimer = 3.2f
            return familyState
        }
    }

    fun boostRomance(affectionGain: Int, luxuryGain: Int, notice: String): FamilyLifeState {
        synchronized(stateLock) {
            if (familyState.activeGirlfriendId == null) return familyState
            val nextAffection = (familyState.affectionScore + affectionGain).coerceIn(0, 100)
            val nextStage = when {
                familyState.children.isNotEmpty() -> RelationshipStage.FAMILY
                familyState.stage == RelationshipStage.MARRIED -> RelationshipStage.MARRIED
                nextAffection >= 60 -> RelationshipStage.PARTNER
                else -> RelationshipStage.DATING
            }
            familyState = familyState.copy(
                affectionScore = nextAffection,
                stage = nextStage,
                datesCompleted = familyState.datesCompleted + 1,
                luxuryPoints = familyState.luxuryPoints + luxuryGain,
                girlfriendFollowing = true
            )
            playerHealth = 100f
            playerStamina = 100f
            lsCustomsMessage = notice
            lsCustomsTimer = 3.0f
            return familyState
        }
    }

    fun proposeMarriage(): FamilyLifeState {
        synchronized(stateLock) {
            if (familyState.activeGirlfriendId == null) return familyState
            val nextStage = if (familyState.children.isNotEmpty()) RelationshipStage.FAMILY else RelationshipStage.MARRIED
            familyState = familyState.copy(
                affectionScore = (familyState.affectionScore + 22).coerceIn(0, 100),
                stage = nextStage,
                luxuryPoints = familyState.luxuryPoints + 20,
                girlfriendFollowing = true
            )
            spawnCelebrationFireworksLocked()
            lsCustomsMessage = "JUST MARRIED ${familyState.girlfriendName?.uppercase() ?: "PARTNER"}! +20 AISH"
            lsCustomsTimer = 3.6f
            return familyState
        }
    }

    fun welcomeBaby(babyName: String, outfitRgb: Int): FamilyLifeState {
        synchronized(stateLock) {
            val cleanName = babyName.trim().ifBlank { "Aarav" }.take(18)
            val child = ChildMember(
                id = "kid_${System.currentTimeMillis()}",
                name = cleanName,
                ageLabel = if (familyState.children.isEmpty()) "Bundle of Joy" else "Happy Kid",
                mood = 100,
                outfitRgb = outfitRgb
            )
            val updatedKids = (familyState.children + child).take(4)
            familyState = familyState.copy(
                children = updatedKids,
                stage = RelationshipStage.FAMILY,
                affectionScore = (familyState.affectionScore + 15).coerceIn(0, 100),
                luxuryPoints = familyState.luxuryPoints + 25,
                girlfriendFollowing = true,
                familyStrollActive = true
            )
            syncCompanionSpawnsLocked()
            spawnCelebrationFireworksLocked()
            lsCustomsMessage = "WELCOME BABY ${cleanName.uppercase()} TO LOS SANTOSH!"
            lsCustomsTimer = 3.8f
            return familyState
        }
    }

    fun playWithFamily(activity: String, luxuryGain: Int): FamilyLifeState {
        synchronized(stateLock) {
            val happyKids = familyState.children.map { it.copy(mood = 100) }
            familyState = familyState.copy(
                children = happyKids,
                affectionScore = (familyState.affectionScore + 8).coerceIn(0, 100),
                luxuryPoints = familyState.luxuryPoints + luxuryGain,
                familyStrollActive = true
            )
            playerHealth = 100f
            playerStamina = 100f
            lsCustomsMessage = "FAMILY JOY: ${activity.uppercase()} (+${luxuryGain} AISH)"
            lsCustomsTimer = 2.8f
            return familyState
        }
    }

    fun togglePartnerFollowing(): FamilyLifeState {
        synchronized(stateLock) {
            if (familyState.activeGirlfriendId == null) return familyState
            val next = !familyState.girlfriendFollowing
            familyState = familyState.copy(girlfriendFollowing = next)
            if (next) syncCompanionSpawnsLocked()
            lsCustomsMessage = if (next) "${familyState.girlfriendName} IS CRUISING WITH YOU" else "${familyState.girlfriendName} STAYING AT VILLA"
            lsCustomsTimer = 2.4f
            return familyState
        }
    }

    fun toggleFamilyStroll(): FamilyLifeState {
        synchronized(stateLock) {
            if (familyState.children.isEmpty()) return familyState
            val next = !familyState.familyStrollActive
            familyState = familyState.copy(familyStrollActive = next)
            if (next) syncCompanionSpawnsLocked()
            lsCustomsMessage = if (next) "FAMILY OUTING STARTED!" else "KIDS RESTING SAFE AT HOME"
            lsCustomsTimer = 2.4f
            return familyState
        }
    }

    fun acquireLuxuryAsset(asset: LuxuryAsset): FamilyLifeState {
        synchronized(stateLock) {
            if (asset.id in familyState.ownedLuxuryIds) return familyState
            familyState = familyState.copy(
                ownedLuxuryIds = familyState.ownedLuxuryIds + asset.id,
                luxuryPoints = familyState.luxuryPoints + asset.luxuryPoints
            )
            playerHealth = 100f
            playerArmor = 100f
            spawnCelebrationFireworksLocked()
            lsCustomsMessage = "PURCHASED ${asset.title.uppercase()} (+${asset.luxuryPoints} AISH)"
            lsCustomsTimer = 3.5f
            return familyState
        }
    }

    fun throwAishParty(): FamilyLifeState {
        synchronized(stateLock) {
            timeOfDay = 0.72f
            wantedStars = 0
            bustMeter = 0f
            syncPoliceChasers()
            playerHealth = 100f
            playerArmor = 100f
            playerStamina = 100f
            familyState = familyState.copy(
                luxuryPoints = familyState.luxuryPoints + 12,
                affectionScore = if (familyState.activeGirlfriendId != null) (familyState.affectionScore + 6).coerceIn(0, 100) else familyState.affectionScore
            )
            spawnCelebrationFireworksLocked()
            lsCustomsMessage = "VIP AISH PARTY! FIREWORKS & SUNSET VIBES"
            lsCustomsTimer = 3.4f
            return familyState
        }
    }

    fun visitWorldSpot(x: Float, z: Float, notice: String) {
        synchronized(stateLock) {
            playerInVehicleId?.let { id ->
                vehicles.firstOrNull { it.id == id }?.occupiedByPlayer = false
            }
            playerInVehicleId = null
            playerX = x.coerceIn(-350f, 360f)
            playerZ = z.coerceIn(-350f, 360f)
            playerY = LosSantoshWorld.getGroundHeightWithRamps(playerX, playerZ)
            syncCompanionSpawnsLocked()
            lsCustomsMessage = notice
            lsCustomsTimer = 2.6f
        }
    }

    private fun spawnCelebrationFireworksLocked() {
        val offsets = listOf(-12f to -14f, 14f to -10f, 0f to 16f)
        for ((ox, oz) in offsets) {
            explosions.add(
                ExplosionFx(
                    x = playerX + ox,
                    y = playerY + 18f,
                    z = playerZ + oz,
                    maxAgeSec = 1.1f
                )
            )
        }
    }

    private fun spawnInitialWorldEntities(starterType: VehicleType) {
        vehicles.clear()
        // Player's starter car parked right in front of spawn
        vehicles.add(
            VehicleEntity(
                id = "starter_ride",
                type = starterType,
                x = 6f, y = 0f, z = 12f,
                yaw = 0f
            )
        )
        // Iconic parked rides across districts + Buzzard & Rhino at Elysian Airfield
        vehicles.add(VehicleEntity("parked_banshee_vw", VehicleType.BANSHEE, 18f, LosSantoshWorld.getTerrainHeight(18f, -205f), -205f, 1.57f))
        vehicles.add(VehicleEntity("parked_bati_pier", VehicleType.BATI, -210f, 0f, -108f, -1.57f))
        vehicles.add(VehicleEntity("parked_sandking_docks", VehicleType.SANDKING, 165f, 0f, 235f, 0.8f))
        vehicles.add(VehicleEntity("parked_kuruma_davis", VehicleType.KURUMA, 102f, 0f, 134f, 0f))
        vehicles.add(VehicleEntity("parked_police_dt", VehicleType.POLICE, -62f, 0f, -18f, 3.14f))
        vehicles.add(VehicleEntity("parked_sandking_sandy", VehicleType.SANDKING, 224f, LosSantoshWorld.getTerrainHeight(224f, -208f), -208f, 2.2f))
        vehicles.add(VehicleEntity("parked_buzzard_airport", VehicleType.BUZZARD, 210f, 0f, 265f, -1.57f))
        vehicles.add(VehicleEntity("parked_rhino_airport", VehicleType.RHINO, 192f, 0f, 250f, -1.2f))

        // Autonomous Traffic Cars cruising Los Santosh avenues
        val trafficTypes = listOf(VehicleType.KURUMA, VehicleType.BANSHEE, VehicleType.SANDKING, VehicleType.BATI)
        for (i in 0 until 10) {
            val axisX = i % 2 == 0
            val dir = if (i % 4 < 2) 1f else -1f
            val tx: Float
            val tz: Float
            val yaw: Float
            if (axisX) {
                tz = LosSantoshWorld.roadZCoords[i % LosSantoshWorld.roadZCoords.size] + dir * 3.5f
                tx = -160f + (i * 53f) % 300f
                yaw = if (dir > 0) Math.PI.toFloat() / 2f else -Math.PI.toFloat() / 2f
            } else {
                tx = LosSantoshWorld.roadXCoords[i % LosSantoshWorld.roadXCoords.size] + dir * 3.5f
                tz = -130f + (i * 61f) % 320f
                yaw = if (dir > 0) 0f else Math.PI.toFloat()
            }
            vehicles.add(
                VehicleEntity(
                    id = "traffic_$i",
                    type = trafficTypes[i % trafficTypes.size],
                    x = tx,
                    y = LosSantoshWorld.getTerrainHeight(tx, tz),
                    z = tz,
                    yaw = yaw,
                    speed = 11f + (i % 3) * 2.5f,
                    isTraffic = true,
                    trafficAxisX = axisX,
                    trafficDir = dir
                )
            )
        }

        // 28 GTA-style Pedestrians walking across sidewalks & beach
        pedestrians.clear()
        val shirtPalette = intArrayOf(
            0xFFEF4444.toInt(), 0xFF3B82F6.toInt(), 0xFF10B981.toInt(),
            0xFFF59E0B.toInt(), 0xFFEC4899.toInt(), 0xFFF8FAFC.toInt(), 0xFF8B5CF6.toInt()
        )
        val rng = Random(42)
        for (i in 0 until 28) {
            val px = when {
                i < 16 -> rng.nextFloat() * 240f - 120f
                i < 22 -> -215f + rng.nextFloat() * 25f // Vespucci beachgoers
                else -> 65f + rng.nextFloat() * 80f // Davis
            }
            val pz = rng.nextFloat() * 280f - 120f
            pedestrians.add(
                NpcPedestrian(
                    id = i,
                    x = px,
                    y = LosSantoshWorld.getTerrainHeight(px, pz),
                    z = pz,
                    yaw = rng.nextFloat() * 6.28f,
                    walkSpeed = 1.6f + rng.nextFloat() * 0.9f,
                    walkPhase = rng.nextFloat() * 6.28f,
                    shirtColor = shirtPalette[i % shirtPalette.size],
                    pantsColor = if (i % 2 == 0) 0xFF1E293B.toInt() else 0xFF334155.toInt()
                )
            )
        }
    }

    fun startMission(mission: CustomMission) {
        synchronized(stateLock) {
            isWasted = false
            isBusted = false
            isParachuting = false
            bustMeter = 0f
            lastMissionOutcome = null
            finaleVictoryOpen = false
            playerHealth = 100f
            val vType = VehicleType.fromRaw(mission.vehicleType)
            val sy = LosSantoshWorld.getTerrainHeight(mission.startX.toFloat(), mission.startZ.toFloat())
            val car = vehicles.firstOrNull { it.id == "mission_ride" }
            if (car == null) {
                vehicles.add(
                    VehicleEntity(
                        id = "mission_ride",
                        type = vType,
                        x = mission.startX.toFloat(),
                        y = sy,
                        z = mission.startZ.toFloat(),
                        yaw = atan2(
                            mission.targetX.toFloat() - mission.startX.toFloat(),
                            mission.targetZ.toFloat() - mission.startZ.toFloat()
                        ),
                        occupiedByPlayer = true
                    )
                )
            } else {
                val idx = vehicles.indexOf(car)
                vehicles[idx] = car.copy(
                    type = vType,
                    x = mission.startX.toFloat(),
                    y = sy,
                    z = mission.startZ.toFloat(),
                    yaw = atan2(
                        mission.targetX.toFloat() - mission.startX.toFloat(),
                        mission.targetZ.toFloat() - mission.startZ.toFloat()
                    ),
                    speed = 0f,
                    vy = 0f,
                    occupiedByPlayer = true
                )
            }
            for (i in vehicles.indices) {
                if (vehicles[i].id != "mission_ride") {
                    vehicles[i].occupiedByPlayer = false
                }
            }
            playerInVehicleId = "mission_ride"
            activeVehicleType = vType
            playerX = mission.startX.toFloat()
            playerY = sy
            playerZ = mission.startZ.toFloat()
            wantedStars = mission.wantedStars.toInt().coerceIn(0, 5)
            heatCooldown = if (wantedStars > 0) 25f else 0f
            activeMission = ActiveMissionRuntime(
                mission = mission,
                timeRemainingSec = mission.timeLimitSec.toFloat(),
                statusNote = mission.briefing
            )
            syncPoliceChasers()
        }
    }

    fun abortMission() {
        synchronized(stateLock) {
            activeMission = null
        }
    }

    fun toggleEnterExitVehicle() {
        synchronized(stateLock) {
            if (isWasted || isBusted) return
            val currentId = playerInVehicleId
            if (currentId != null) {
                val car = vehicles.firstOrNull { it.id == currentId }
                if (car != null) {
                    car.occupiedByPlayer = false
                    playerX = car.x - cos(car.yaw) * 2.5f
                    playerZ = car.z + sin(car.yaw) * 2.5f
                    val ground = LosSantoshWorld.getGroundHeightWithRamps(playerX, playerZ)
                    if (car.type.isHeli && car.y > ground + 6f) {
                        playerY = car.y - 1.0f
                        isParachuting = true
                        lsCustomsMessage = "PARACHUTE DEPLOYED! GLIDE TO LAND"
                        lsCustomsTimer = 2.6f
                    } else {
                        playerY = ground
                        isParachuting = false
                    }
                }
                playerInVehicleId = null
            } else {
                val nearest = findNearestVehicle(7.2f) ?: return
                isParachuting = false
                nearest.occupiedByPlayer = true
                nearest.isTraffic = false
                nearest.isPoliceChaser = false
                playerInVehicleId = nearest.id
                activeVehicleType = nearest.type
                playerX = nearest.x
                playerY = nearest.y
                playerZ = nearest.z
                playerYaw = nearest.yaw
                if (nearest.type.isPolice && wantedStars == 0) {
                    wantedStars = 1
                    heatCooldown = 14f
                    syncPoliceChasers()
                }
            }
        }
    }

    fun triggerJumpOrHorn() {
        synchronized(stateLock) {
            if (isWasted || isBusted) return
            if (playerInVehicleId == null) {
                val ground = LosSantoshWorld.getGroundHeightWithRamps(playerX, playerZ)
                if (playerY <= ground + 0.15f && playerStamina > 10f) {
                    playerVy = 9.5f
                    playerStamina = max(0f, playerStamina - 10f)
                }
            } else {
                for (ped in pedestrians) {
                    if (LosSantoshWorld.distance2D(playerX, playerZ, ped.x, ped.z) < 24f) {
                        ped.panicTimer = 4.0f
                        ped.yaw = atan2(ped.x - playerX, ped.z - playerZ)
                    }
                }
            }
        }
    }

    fun fireActiveWeapon() {
        synchronized(stateLock) {
            if (isWasted || isBusted) return
            val car = playerInVehicleId?.let { id -> vehicles.firstOrNull { it.id == id } }
            val fwdX = sin(playerYaw)
            val fwdZ = cos(playerYaw)

            // Buzzard Chopper Missiles or Rhino Tank Cannon
            if (car != null && (car.type.isHeli || car.type.isTank)) {
                val spawnY = if (car.type.isHeli) car.y + 0.8f else car.y + 2.0f
                val pitchFactor = if (car.type.isHeli) -0.18f else 0.02f
                projectiles.add(
                    ProjectileEntity(
                        x = car.x + fwdX * 3.8f,
                        y = spawnY,
                        z = car.z + fwdZ * 3.8f,
                        vx = fwdX * 92f,
                        vy = pitchFactor * 30f,
                        vz = fwdZ * 92f,
                        isRocket = true,
                        lifeSec = 2.6f
                    )
                )
                flareTimer = 0.28f
                flareX = car.x + fwdX * 3.5f
                flareZ = car.z + fwdZ * 3.5f
                raiseWantedStars(1)
                return
            }

            if (activeWeapon == WeaponType.FISTS) {
                flareTimer = 0.25f
                flareX = playerX + fwdX * 2.0f
                flareZ = playerZ + fwdZ * 2.0f
                var hitAny = false
                for (ped in pedestrians) {
                    if (LosSantoshWorld.distance2D(flareX, flareZ, ped.x, ped.z) < 4.5f) {
                        ped.panicTimer = 7.0f
                        ped.yaw = atan2(ped.x - playerX, ped.z - playerZ)
                        hitAny = true
                    }
                }
                if (hitAny) raiseWantedStars(1)
                return
            }

            val ammo = weaponAmmo[activeWeapon] ?: 0
            if (ammo <= 0) {
                lsCustomsMessage = "${activeWeapon.displayName}: OUT OF AMMO — Visit Ammu-Nation!"
                lsCustomsTimer = 2.5f
                return
            }
            weaponAmmo[activeWeapon] = ammo - 1
            if (!specialAbilityActive) {
                specialAbilityCharge = (specialAbilityCharge + 5f).coerceAtMost(100f)
            }

            val vikramFury = activeCharacterIndex == 2 && specialAbilityActive
            val isRocket = activeWeapon.isExplosive || explosiveAmmoCheat || vikramFury
            val speed = if (isRocket) 82f else 135f
            projectiles.add(
                ProjectileEntity(
                    x = playerX + fwdX * 1.4f,
                    y = playerY + 1.35f,
                    z = playerZ + fwdZ * 1.4f,
                    vx = fwdX * speed,
                    vy = if (activeWeapon.isExplosive) -0.8f else 0f,
                    vz = fwdZ * speed,
                    isRocket = isRocket,
                    lifeSec = if (isRocket) 2.5f else 1.1f
                )
            )
            flareTimer = 0.22f
            flareX = playerX + fwdX * 1.8f
            flareZ = playerZ + fwdZ * 1.8f

            // Gunfire scatters pedestrians and can alert police
            for (ped in pedestrians) {
                if (LosSantoshWorld.distance2D(playerX, playerZ, ped.x, ped.z) < 28f) {
                    ped.panicTimer = 6.5f
                    ped.yaw = atan2(ped.x - playerX, ped.z - playerZ)
                }
            }
            if (wantedStars == 0) {
                raiseWantedStars(1)
            }
        }
    }

    fun cycleWeapon() {
        synchronized(stateLock) {
            val ordered = WeaponType.entries.filter { it in ownedWeapons }
            if (ordered.isEmpty()) return
            val idx = ordered.indexOf(activeWeapon)
            activeWeapon = ordered[(idx + 1) % ordered.size]
        }
    }

    fun selectWeapon(weapon: WeaponType) {
        synchronized(stateLock) {
            if (weapon in ownedWeapons) {
                activeWeapon = weapon
            }
        }
    }

    fun unlockWeapon(weapon: WeaponType) {
        synchronized(stateLock) {
            ownedWeapons.add(weapon)
            val prev = weaponAmmo[weapon] ?: 0
            weaponAmmo[weapon] = (prev + weapon.ammoPack).coerceAtMost(999)
            activeWeapon = weapon
        }
    }

    fun refillSnacksAndArmor() {
        synchronized(stateLock) {
            playerHealth = 100f
            playerArmor = 100f
            playerStamina = 100f
            lsCustomsMessage = "24/7 MARKET: HEALTH & ARMOR MAXED"
            lsCustomsTimer = 2.6f
        }
    }

    fun applyLsCustomsUpgrade(paintRgb: Int?) {
        synchronized(stateLock) {
            val target = playerInVehicleId?.let { id -> vehicles.firstOrNull { it.id == id } }
                ?: vehicles.firstOrNull { it.id == "starter_ride" }
            target?.let {
                if (paintRgb != null) it.customColorRgb = paintRgb
                it.turboLevel = (it.turboLevel + 1).coerceAtMost(3)
                it.health = 100f
            }
            wantedStars = 0
            playerHealth = max(playerHealth, 100f)
            syncPoliceChasers()
            lsCustomsMessage = "LS CUSTOMS: RESPRAY & TURBO LV.${target?.turboLevel ?: 1} FITTED"
            lsCustomsTimer = 3.0f
        }
    }

    fun setOutfitColors(shirtRgb: Int, pantsRgb: Int) {
        synchronized(stateLock) {
            customShirtRgb = shirtRgb
            customPantsRgb = pantsRgb
            lsCustomsMessage = "SUBURBAN: NEW OUTFIT EQUIPPED"
            lsCustomsTimer = 2.4f
        }
    }

    fun spawnOrderedVehicle(type: VehicleType) {
        synchronized(stateLock) {
            val spawnX = (playerX + sin(playerYaw) * 6f).coerceIn(-340f, 370f)
            val spawnZ = (playerZ + cos(playerYaw) * 6f).coerceIn(-370f, 370f)
            val spawnY = LosSantoshWorld.getGroundHeightWithRamps(spawnX, spawnZ)

            val existing = vehicles.firstOrNull { it.id == "pegasus_order" }
            if (existing != null) {
                val idx = vehicles.indexOf(existing)
                vehicles[idx] = existing.copy(
                    type = type,
                    x = spawnX, y = spawnY, z = spawnZ,
                    yaw = playerYaw, speed = 0f, vy = 0f,
                    occupiedByPlayer = false
                )
            } else {
                vehicles.add(
                    VehicleEntity(
                        id = "pegasus_order",
                        type = type,
                        x = spawnX, y = spawnY, z = spawnZ,
                        yaw = playerYaw
                    )
                )
            }
            activeVehicleType = type
            lsCustomsMessage = "DELIVERED: ${type.displayName.uppercase()} NEARBY"
            lsCustomsTimer = 3.0f
        }
    }

    fun switchCharacter(index: Int) {
        synchronized(stateLock) {
            val safeIdx = index.coerceIn(0, CharacterPresets.trio.lastIndex)
            if (safeIdx == activeCharacterIndex) return
            val preset = CharacterPresets.trio[safeIdx]
            activeCharacterIndex = safeIdx
            customShirtRgb = null
            customPantsRgb = null

            // Exit any current vehicle before switching protagonist across the map
            playerInVehicleId?.let { id ->
                vehicles.firstOrNull { it.id == id }?.occupiedByPlayer = false
            }
            playerInVehicleId = null
            isWasted = false
            isBusted = false
            isParachuting = false
            specialAbilityActive = false
            bustMeter = 0f
            playerHealth = 100f
            playerStamina = 100f

            if (activeMission == null) {
                playerX = preset.homeX
                playerZ = preset.homeZ
                playerY = LosSantoshWorld.getGroundHeightWithRamps(playerX, playerZ)
                wantedStars = 0
                syncPoliceChasers()
            }
            activeVehicleType = preset.signatureVehicle
            spawnOrderedVehicle(preset.signatureVehicle)
            lsCustomsMessage = "SWITCHED TO ${preset.name.uppercase()} (${preset.role})"
            lsCustomsTimer = 2.8f
        }
    }

    fun toggleSpecialAbility() {
        synchronized(stateLock) {
            if (isWasted || isBusted) return
            if (specialAbilityActive) {
                specialAbilityActive = false
                return
            }
            if (specialAbilityCharge < 20f) {
                lsCustomsMessage = "SPECIAL ABILITY RECHARGING..."
                lsCustomsTimer = 2.0f
                return
            }
            specialAbilityActive = true
            val abilityName = when (activeCharacterIndex) {
                0 -> "ROUSAN: BULLET-TIME SLOW-MO"
                1 -> "KARAN: DRIVING REFLEX NITRO"
                else -> "VIKRAM: RAMPAGE FURY"
            }
            lsCustomsMessage = abilityName
            lsCustomsTimer = 2.6f
        }
    }

    fun toggleExplosiveAmmoCheat() {
        synchronized(stateLock) {
            explosiveAmmoCheat = !explosiveAmmoCheat
            lsCustomsMessage = if (explosiveAmmoCheat) {
                "CHEAT ACTIVE: EXPLOSIVE AMMO ROUNDS"
            } else {
                "EXPLOSIVE AMMO CHEAT OFF"
            }
            lsCustomsTimer = 2.6f
        }
    }

    fun triggerSkyfallDrop() {
        synchronized(stateLock) {
            isWasted = false
            isBusted = false
            playerInVehicleId?.let { id ->
                vehicles.firstOrNull { it.id == id }?.occupiedByPlayer = false
            }
            playerInVehicleId = null
            val ground = LosSantoshWorld.getGroundHeightWithRamps(playerX, playerZ)
            playerY = ground + 96f
            playerVy = -1.5f
            isParachuting = true
            lsCustomsMessage = "SKYFALL CHEAT: PARACHUTE OVER ${LosSantoshWorld.getDistrictAt(playerX, playerZ).title.uppercase()}"
            lsCustomsTimer = 3.2f
        }
    }

    fun setWaypoint(wx: Float, wz: Float) {
        synchronized(stateLock) {
            waypointX = wx.coerceIn(-340f, 360f)
            waypointZ = wz.coerceIn(-360f, 360f)
            val dist = LosSantoshWorld.distance2D(playerX, playerZ, waypointX!!, waypointZ!!).toInt()
            lsCustomsMessage = "GPS WAYPOINT SET (${dist}m)"
            lsCustomsTimer = 2.4f
        }
    }

    fun clearWaypoint() {
        synchronized(stateLock) {
            waypointX = null
            waypointZ = null
        }
    }

    fun dismissMissionOutcome() {
        synchronized(stateLock) {
            lastMissionOutcome = null
            activeMission = null
        }
    }

    fun openFinaleVictory() {
        synchronized(stateLock) {
            finaleVictoryOpen = true
        }
    }

    fun dismissFinaleVictory() {
        synchronized(stateLock) {
            finaleVictoryOpen = false
        }
    }

    fun launchBigScoreFinale() {
        val finale = availableMissions.firstOrNull { it.id == "builtin_big_score_finale" }
            ?: BuiltInMissions.defaults.last()
        startMission(finale)
    }

    fun cycleRadio() {
        synchronized(stateLock) {
            val all = RadioStation.entries
            activeRadio = all[(all.indexOf(activeRadio) + 1) % all.size]
        }
    }

    fun selectRadio(station: RadioStation) {
        synchronized(stateLock) {
            activeRadio = station
        }
    }

    fun lesterClearWanted() {
        synchronized(stateLock) {
            wantedStars = 0
            heatCooldown = 0f
            bustMeter = 0f
            syncPoliceChasers()
            lsCustomsMessage = "LESTER: WANTED LEVEL CLEARED"
            lsCustomsTimer = 2.8f
        }
    }

    fun respawnFromHospital() {
        synchronized(stateLock) {
            isWasted = false
            isBusted = false
            isParachuting = false
            specialAbilityActive = false
            bustMeter = 0f
            playerHealth = 100f
            playerArmor = 25f
            playerStamina = 100f
            wantedStars = 0
            playerInVehicleId?.let { id ->
                vehicles.firstOrNull { it.id == id }?.occupiedByPlayer = false
            }
            playerInVehicleId = null
            playerX = 12f
            playerZ = 52f
            playerY = LosSantoshWorld.getGroundHeightWithRamps(playerX, playerZ)
            playerVy = 0f
            syncPoliceChasers()
            lsCustomsMessage = "PILLBOX HILL MEDICAL: DISCHARGED"
            lsCustomsTimer = 3.0f
        }
    }

    fun respawnFromPrecinct() {
        synchronized(stateLock) {
            isBusted = false
            isWasted = false
            isParachuting = false
            specialAbilityActive = false
            bustMeter = 0f
            playerHealth = 100f
            playerStamina = 100f
            wantedStars = 0
            playerInVehicleId?.let { id ->
                vehicles.firstOrNull { it.id == id }?.occupiedByPlayer = false
            }
            playerInVehicleId = null
            playerX = -62f
            playerZ = -10f
            playerY = LosSantoshWorld.getGroundHeightWithRamps(playerX, playerZ)
            playerVy = 0f
            syncPoliceChasers()
            lsCustomsMessage = "MISSION ROW PRECINCT: BAIL POSTED"
            lsCustomsTimer = 3.0f
        }
    }

    fun cycleTimeOfDay() {
        synchronized(stateLock) {
            timeOfDay = when {
                timeOfDay < 0.3f -> 0.50f // Noon
                timeOfDay < 0.65f -> 0.72f // Golden Sunset
                timeOfDay < 0.85f -> 0.94f // Neon Night
                else -> 0.18f // Dawn
            }
        }
    }

    fun resetToDowntown() {
        synchronized(stateLock) {
            isWasted = false
            isBusted = false
            isParachuting = false
            bustMeter = 0f
            specialAbilityActive = false
            val currentId = playerInVehicleId
            if (currentId != null) {
                vehicles.firstOrNull { it.id == currentId }?.let {
                    it.x = 0f; it.z = 18f; it.y = 0f; it.speed = 0f; it.vy = 0f
                }
            }
            playerX = 0f; playerY = 0f; playerZ = 18f; playerVy = 0f
            playerHealth = 100f
            playerStamina = 100f
            wantedStars = 0
            syncPoliceChasers()
        }
    }

    private fun raiseWantedStars(delta: Int) {
        if (collisionGrace > 0f && delta == 1 && wantedStars > 0) return
        wantedStars = (wantedStars + delta).coerceIn(0, 5)
        heatCooldown = 20f + wantedStars * 4f
        collisionGrace = 3.0f
        syncPoliceChasers()
    }

    private fun syncPoliceChasers() {
        val desiredPolice = when (wantedStars) {
            0 -> 0
            1 -> 1
            2 -> 2
            else -> 3
        }
        val currentPolice = vehicles.filter { it.isPoliceChaser && !it.occupiedByPlayer }
        if (currentPolice.size < desiredPolice) {
            val toSpawn = desiredPolice - currentPolice.size
            for (i in 0 until toSpawn) {
                val angle = (i * 2.1f) + playerYaw + 1.2f
                val sx = (playerX + sin(angle) * 75f).coerceIn(-210f, 280f)
                val sz = (playerZ + cos(angle) * 75f).coerceIn(-220f, 270f)
                vehicles.add(
                    VehicleEntity(
                        id = "lspd_${System.nanoTime()}_$i",
                        type = VehicleType.POLICE,
                        x = sx,
                        y = LosSantoshWorld.getTerrainHeight(sx, sz),
                        z = sz,
                        yaw = atan2(playerX - sx, playerZ - sz),
                        speed = 18f,
                        isPoliceChaser = true
                    )
                )
            }
        } else if (desiredPolice == 0 && currentPolice.isNotEmpty()) {
            vehicles.removeAll { it.isPoliceChaser && !it.occupiedByPlayer }
        }
    }

    private fun findNearestVehicle(maxRange: Float): VehicleEntity? {
        var best: VehicleEntity? = null
        var bestD = maxRange
        for (v in vehicles) {
            val d = LosSantoshWorld.distance2D(playerX, playerZ, v.x, v.z)
            if (d < bestD) {
                bestD = d
                best = v
            }
        }
        return best
    }

    private fun getShopAtPlayer(): ShopLocation? {
        val ground = LosSantoshWorld.getGroundHeightWithRamps(playerX, playerZ)
        if (playerY - ground > 9f) return null
        return LosSantoshWorld.shops.firstOrNull {
            LosSantoshWorld.distance2D(playerX, playerZ, it.x, it.z) < 12f
        }
    }

    fun step(rawDt: Float, input: ControlInput) {
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        synchronized(stateLock) {
            if (specialAbilityActive) {
                specialAbilityCharge = max(0f, specialAbilityCharge - 15f * dt)
                if (specialAbilityCharge <= 0f) {
                    specialAbilityActive = false
                }
            } else {
                specialAbilityCharge = (specialAbilityCharge + 6.5f * dt).coerceAtMost(100f)
            }

            val isBulletTime = activeCharacterIndex == 0 && specialAbilityActive
            val worldDt = if (isBulletTime) dt * 0.42f else dt
            val playerDt = if (isBulletTime) dt * 0.78f else dt

            if (timeCycleEnabled) {
                timeOfDay = (timeOfDay + worldDt * 0.0022f) % 1f
            }
            if (flareTimer > 0f) flareTimer = max(0f, flareTimer - dt)
            if (cameraShakeTimer > 0f) cameraShakeTimer = max(0f, cameraShakeTimer - dt)
            if (stuntBannerTimer > 0f) {
                stuntBannerTimer = max(0f, stuntBannerTimer - dt)
                if (stuntBannerTimer <= 0f) stuntBannerText = null
            }
            if (lsCustomsTimer > 0f) lsCustomsTimer = max(0f, lsCustomsTimer - dt)
            if (collisionGrace > 0f) collisionGrace = max(0f, collisionGrace - dt)

            val blocked = isWasted || isBusted
            val safeInput = if (blocked) ControlInput() else input

            val drivingVehicle = playerInVehicleId?.let { id -> vehicles.firstOrNull { it.id == id } }
            if (drivingVehicle != null) {
                stepPlayerVehicle(drivingVehicle, playerDt, safeInput)
            } else {
                stepPlayerOnFoot(playerDt, safeInput)
            }

            // GPS Waypoint arrival check
            val wx = waypointX
            val wz = waypointZ
            if (wx != null && wz != null && LosSantoshWorld.distance2D(playerX, playerZ, wx, wz) < 14f) {
                waypointX = null
                waypointZ = null
                lsCustomsMessage = "GPS: ARRIVED AT WAYPOINT"
                lsCustomsTimer = 2.6f
            }

            stepProjectilesAndExplosions(worldDt)
            stepSmokeParticles(worldDt)
            stepTrafficAndPolice(worldDt)
            stepPedestrians(worldDt)
            stepCompanionsAndRomance(playerDt)
            stepWantedAndPoliceCombat(worldDt)
            stepLsCustomsPad()
            stepMissionObjective(worldDt)
        }
    }

    private fun stepCompanionsAndRomance(dt: Float) {
        val hasPartner = familyState.activeGirlfriendId != null && familyState.girlfriendFollowing
        val car = playerInVehicleId?.let { id -> vehicles.firstOrNull { it.id == id } }
        if (hasPartner) {
            if (car != null) {
                val (offX, offZ) = if (car.type.isBike) {
                    -sin(car.yaw) * 0.85f to -cos(car.yaw) * 0.85f
                } else {
                    cos(car.yaw) * 0.56f - sin(car.yaw) * 0.1f to -sin(car.yaw) * 0.56f - cos(car.yaw) * 0.1f
                }
                partnerCompX = car.x + offX
                partnerCompZ = car.z + offZ
                partnerCompY = car.y + (if (car.type.isBike) 0.55f else 0.15f)
                partnerCompYaw = car.yaw

                // Scenic drive affection bonus while cruising together
                if (abs(car.speed) > 10f) {
                    dateDriveDistanceAccum += abs(car.speed) * dt
                    if (dateDriveDistanceAccum >= 220f) {
                        dateDriveDistanceAccum = 0f
                        val nextAff = (familyState.affectionScore + 4).coerceIn(0, 100)
                        val nextStage = when {
                            familyState.children.isNotEmpty() -> RelationshipStage.FAMILY
                            familyState.stage == RelationshipStage.MARRIED -> RelationshipStage.MARRIED
                            nextAff >= 60 -> RelationshipStage.PARTNER
                            else -> RelationshipStage.DATING
                        }
                        familyState = familyState.copy(
                            affectionScore = nextAff,
                            stage = nextStage,
                            luxuryPoints = familyState.luxuryPoints + 3
                        )
                        lsCustomsMessage = "CRUISE WITH ${familyState.girlfriendName?.uppercase()}: +4 LOVE, +3 AISH"
                        lsCustomsTimer = 2.2f
                    }
                }
            } else {
                val targetX = playerX + cos(playerYaw) * 1.45f - sin(playerYaw) * 1.25f
                val targetZ = playerZ - sin(playerYaw) * 1.45f - cos(playerYaw) * 1.25f
                val dx = targetX - partnerCompX
                val dz = targetZ - partnerCompZ
                val dist = sqrt(dx * dx + dz * dz)
                if (dist > 0.45f) {
                    val stepDist = minOf(dist, (if (dist > 6f) 11.5f else 6.8f) * dt)
                    partnerCompX += (dx / dist) * stepDist
                    partnerCompZ += (dz / dist) * stepDist
                    partnerCompYaw = atan2(dx, dz)
                    partnerCompWalkPhase += dt * 9f
                }
                partnerCompY = LosSantoshWorld.getGroundHeightWithRamps(partnerCompX, partnerCompZ)
            }
        }

        if (familyState.familyStrollActive && childCompStates.isNotEmpty()) {
            childCompStates.forEachIndexed { idx, kid ->
                if (car != null && !car.type.isBike) {
                    val rearSide = if (idx % 2 == 0) -0.48f else 0.48f
                    kid.x = car.x - sin(car.yaw) * 0.95f + cos(car.yaw) * rearSide
                    kid.z = car.z - cos(car.yaw) * 0.95f - sin(car.yaw) * rearSide
                    kid.y = car.y + 0.2f
                    kid.yaw = car.yaw
                } else {
                    val side = if (idx % 2 == 0) -1.35f else 2.25f
                    val targetX = playerX + cos(playerYaw) * side - sin(playerYaw) * 1.9f
                    val targetZ = playerZ - sin(playerYaw) * side - cos(playerYaw) * 1.9f
                    val dx = targetX - kid.x
                    val dz = targetZ - kid.z
                    val dist = sqrt(dx * dx + dz * dz)
                    if (dist > 0.4f) {
                        val stepDist = minOf(dist, (if (dist > 6f) 11f else 6.4f) * dt)
                        kid.x += (dx / dist) * stepDist
                        kid.z += (dz / dist) * stepDist
                        kid.yaw = atan2(dx, dz)
                        kid.walkPhase += dt * 11f
                    }
                    kid.y = LosSantoshWorld.getGroundHeightWithRamps(kid.x, kid.z)
                }
            }
        }
    }

    private fun stepSmokeParticles(dt: Float) {
        val iter = smokeParticles.iterator()
        while (iter.hasNext()) {
            val s = iter.next()
            s.x += s.vx * dt
            s.y += s.vy * dt
            s.z += s.vz * dt
            s.vy += 0.9f * dt
            s.ageSec += dt
            if (s.ageSec >= s.maxAgeSec) {
                iter.remove()
            }
        }
        if (smokeParticles.size > 90) {
            smokeParticles.subList(0, smokeParticles.size - 90).clear()
        }
    }

    private fun emitRearWheelSmoke(car: VehicleEntity, isFire: Boolean) {
        val backX = car.x - sin(car.yaw) * 1.55f
        val backZ = car.z - cos(car.yaw) * 1.55f
        val sideX = cos(car.yaw) * 0.72f
        val sideZ = -sin(car.yaw) * 0.72f
        smokeParticles.add(
            TireSmokeFx(
                x = backX - sideX, y = car.y + 0.28f, z = backZ - sideZ,
                vx = (Random.nextFloat() - 0.5f) * 1.4f, vy = 1.1f, vz = (Random.nextFloat() - 0.5f) * 1.4f,
                isFire = isFire
            )
        )
        if (!car.type.isBike) {
            smokeParticles.add(
                TireSmokeFx(
                    x = backX + sideX, y = car.y + 0.28f, z = backZ + sideZ,
                    vx = (Random.nextFloat() - 0.5f) * 1.4f, vy = 1.1f, vz = (Random.nextFloat() - 0.5f) * 1.4f,
                    isFire = isFire
                )
            )
        }
    }

    private fun stepPlayerOnFoot(dt: Float, input: ControlInput) {
        val mag = sqrt(input.moveX * input.moveX + input.moveY * input.moveY).coerceAtMost(1f)
        val canSprint = input.sprint && playerStamina > 2f && !isParachuting
        if (canSprint && mag > 0.1f) {
            playerStamina = max(0f, playerStamina - 20f * dt)
        } else {
            playerStamina = (playerStamina + 14f * dt).coerceAtMost(100f)
        }

        val ground = LosSantoshWorld.getGroundHeightWithRamps(playerX, playerZ)
        val inOceanWater = playerX < LosSantoshWorld.OCEAN_LINE_X && ground < -0.2f && playerY <= 0.25f
        if (mag > 0.08f) {
            val camYaw = playerYaw + cameraYawOffset
            val inputAngle = atan2(input.moveX, input.moveY)
            val worldMoveYaw = camYaw + inputAngle
            val speed = when {
                isParachuting -> 17.5f
                inOceanWater -> 4.8f
                canSprint -> 12.8f
                else -> 6.8f
            }
            val vx = sin(worldMoveYaw) * speed * mag
            val vz = cos(worldMoveYaw) * speed * mag

            val (nx, nz, _) = LosSantoshWorld.resolveBuildingCollision(
                playerX + vx * dt, playerY, playerZ + vz * dt, 0.6f
            )
            playerX = nx
            playerZ = nz
            val diff = normalizeAngle(worldMoveYaw - playerYaw)
            playerYaw = normalizeAngle(playerYaw + diff * (dt * 10f).coerceAtMost(1f))
            if (!isParachuting) {
                playerWalkPhase += dt * (if (canSprint) 14f else if (inOceanWater) 6f else 9f) * mag
            }
        }

        if (isParachuting) {
            playerVy = (playerVy - 6.5f * dt).coerceAtLeast(-5.4f)
            playerY += playerVy * dt
        } else if (inOceanWater && playerY <= -0.15f) {
            playerY = -0.35f
            playerVy = 0f
        } else {
            playerVy -= 24f * dt
            playerY += playerVy * dt
        }
        val effectiveFloor = if (inOceanWater) -0.35f else ground
        if (playerY <= effectiveFloor) {
            playerY = effectiveFloor
            playerVy = 0f
            if (isParachuting) {
                isParachuting = false
                lsCustomsMessage = if (inOceanWater) "SPLASHDOWN SAFE!" else "TOUCHDOWN SAFE!"
                lsCustomsTimer = 2.0f
            }
        }
    }

    private fun stepPlayerVehicle(car: VehicleEntity, dt: Float, input: ControlInput) {
        val spec = car.type

        // Helicopter 3D Flight Physics
        if (spec.isHeli) {
            val ground = LosSantoshWorld.getGroundHeightWithRamps(car.x, car.z)
            val liftAccel = when {
                input.heliUp -> 22f
                input.heliDown -> -20f
                else -> 0f
            }
            if (input.heliUp || input.heliDown) {
                car.vy = (car.vy + liftAccel * dt).coerceIn(-22f, 22f)
            } else {
                // Hover stabilize
                car.vy *= (1f - (dt * 3.8f)).coerceIn(0f, 1f)
                if (abs(car.vy) < 0.2f) car.vy = 0f
            }
            car.y = (car.y + car.vy * dt).coerceIn(ground, 135f)
            val isAirborne = car.y > ground + 0.4f

            val throttleVal = when {
                input.throttle -> 1f
                input.brake -> -0.6f
                abs(input.moveY) > 0.1f -> input.moveY
                else -> 0f
            }
            val steerInput = (-input.moveX).coerceIn(-1f, 1f)
            val maxHeliSpeed = spec.maxSpeed + car.turboLevel * 5f
            if (isAirborne) {
                car.speed = (car.speed + (spec.acceleration * throttleVal - car.speed * 0.45f) * dt)
                    .coerceIn(-20f, maxHeliSpeed)
                car.yaw = normalizeAngle(car.yaw + steerInput * spec.handling * dt)
            } else {
                car.speed *= 0.85f
                car.yaw = normalizeAngle(car.yaw + steerInput * 0.8f * dt)
            }

            val targetPitch = if (isAirborne) (throttleVal * 0.24f) else 0f
            val targetRoll = if (isAirborne) (-steerInput * 0.30f) else 0f
            car.pitch += (targetPitch - car.pitch) * (dt * 6f).coerceAtMost(1f)
            car.roll += (targetRoll - car.roll) * (dt * 6f).coerceAtMost(1f)
            car.wheelSpin += (if (isAirborne || input.heliUp || input.throttle) 26f else 6f) * dt

            val (nx, nz, hitWall) = LosSantoshWorld.resolveBuildingCollision(
                car.x + sin(car.yaw) * car.speed * dt,
                car.y,
                car.z + cos(car.yaw) * car.speed * dt,
                2.5f
            )
            car.x = nx
            car.z = nz
            if (hitWall) car.speed *= -0.3f

            playerX = car.x
            playerY = car.y
            playerZ = car.z
            playerYaw = car.yaw
            return
        }

        val throttleVal = when {
            input.throttle -> 1f
            input.brake -> -0.65f
            abs(input.moveY) > 0.1f -> input.moveY
            else -> 0f
        }
        val steerInput = (-input.moveX).coerceIn(-1f, 1f)
        val karanReflex = activeCharacterIndex == 1 && specialAbilityActive
        val turboMult = (1f + car.turboLevel * 0.14f) * (if (karanReflex) 1.42f else 1f)

        val accelForce = if (throttleVal >= 0f) {
            spec.acceleration * turboMult * throttleVal
        } else {
            spec.acceleration * 1.15f * throttleVal
        }
        val drag = car.speed * 0.42f + (if (input.handbrake) car.speed * 2.1f else 0f)
        car.speed = (car.speed + (accelForce - drag) * dt).coerceIn(-18f, spec.maxSpeed * turboMult)
        if (abs(car.speed) < 0.25f && abs(throttleVal) < 0.05f) {
            car.speed = 0f
        }

        val speedFactor = if (spec.isTank) 1f else (abs(car.speed) / 14f).coerceIn(0f, 1f)
        val reverseSign = if (car.speed < -0.5f) -1f else 1f
        val isDrifting = (input.handbrake && abs(car.speed) > 9f) || (abs(steerInput) > 0.72f && abs(car.speed) > 26f)
        val driftBoost = (if (input.handbrake && abs(car.speed) > 10f) 1.45f else 1f) * (if (karanReflex) 1.30f else 1f)
        val turnRate = steerInput * spec.handling * speedFactor * driftBoost * reverseSign
        car.yaw = normalizeAngle(car.yaw + turnRate * dt)
        car.steerAngle = steerInput * 0.45f
        car.driftIntensity += ((if (isDrifting) 1f else 0f) - car.driftIntensity) * (dt * 7f).coerceAtMost(1f)

        // Realistic terrain slope alignment + suspension dive/roll
        val fwdX = sin(car.yaw)
        val fwdZ = cos(car.yaw)
        val groundCenter = LosSantoshWorld.getGroundHeightWithRamps(car.x, car.z)
        val slopePitch = if (car.y <= groundCenter + 0.35f) {
            val hAhead = LosSantoshWorld.getGroundHeightWithRamps(car.x + fwdX * 1.7f, car.z + fwdZ * 1.7f)
            val hBehind = LosSantoshWorld.getGroundHeightWithRamps(car.x - fwdX * 1.7f, car.z - fwdZ * 1.7f)
            atan2(hBehind - hAhead, 3.4f).coerceIn(-0.42f, 0.42f)
        } else {
            (-car.vy * 0.015f).coerceIn(-0.28f, 0.28f)
        }
        val targetPitch = slopePitch + (-accelForce * 0.0022f).coerceIn(-0.08f, 0.08f)
        val targetRoll = (turnRate * (car.speed / 35f) * 0.11f).coerceIn(-0.18f, 0.18f)
        car.pitch += (targetPitch - car.pitch) * (dt * 9f).coerceAtMost(1f)
        car.roll += (targetRoll - car.roll) * (dt * 9f).coerceAtMost(1f)
        car.wheelSpin += (car.speed / 0.42f) * dt

        // Realistic lateral drift momentum & rear tire smoke
        val driftSlipSide = if (isDrifting && !spec.isTank) steerInput * car.speed * 0.16f else 0f
        val vx = fwdX * car.speed - cos(car.yaw) * driftSlipSide
        val vz = fwdZ * car.speed + sin(car.yaw) * driftSlipSide

        val prevGround = LosSantoshWorld.getGroundHeightWithRamps(car.x, car.z)
        val (nx, nz, hitWall) = LosSantoshWorld.resolveBuildingCollision(
            car.x + vx * dt, car.y, car.z + vz * dt,
            when {
                spec.isBike -> 1.0f
                spec.isTank -> 2.3f
                else -> 1.75f
            }
        )
        car.x = nx
        car.z = nz
        if (hitWall) {
            if (abs(car.speed) > 15f) {
                if (settings.dynamicCameraFx) cameraShakeTimer = 0.25f
                if (settings.fxParticles) emitRearWheelSmoke(car, isFire = true)
            }
            car.speed *= -0.25f
        }

        val ground = LosSantoshWorld.getGroundHeightWithRamps(car.x, car.z)
        val drivingInOcean = car.x < LosSantoshWorld.OCEAN_LINE_X && ground < -0.2f && car.y <= 0.35f
        if (drivingInOcean) {
            car.speed *= (1f - dt * 2.2f).coerceIn(0.2f, 1f)
            if (settings.fxParticles && abs(car.speed) > 4f) {
                smokeEmitAccum += dt
                if (smokeEmitAccum > 0.06f) {
                    smokeEmitAccum = 0f
                    emitRearWheelSmoke(car, isFire = false)
                }
            }
        } else if (settings.fxParticles && car.y <= ground + 0.25f &&
            (car.driftIntensity > 0.35f || (!LosSantoshWorld.isOnRoad(car.x, car.z) && abs(car.speed) > 18f))
        ) {
            smokeEmitAccum += dt
            if (smokeEmitAccum > 0.055f) {
                smokeEmitAccum = 0f
                emitRearWheelSmoke(car, isFire = false)
            }
        }
        val wasAirborne = car.y > ground + 0.45f
        val slopeBoost = if (!wasAirborne && ground > prevGround + 0.08f && car.speed > 18f) {
            (ground - prevGround) / dt * 0.92f
        } else 0f

        if (slopeBoost > car.vy) {
            car.vy = slopeBoost.coerceAtMost(24f)
        }

        car.vy -= 22f * dt
        car.y += car.vy * dt
        if (car.y <= ground) {
            if (airTimeCurrent > 0.75f) {
                val dist = (airTimeCurrent * abs(car.speed)).toInt()
                stuntBannerText = "INSANE STUNT BONUS! ${String.format("%.1f", airTimeCurrent)}s AIR (${dist}m)"
                stuntBannerTimer = 3.2f
            }
            airTimeCurrent = 0f
            car.y = ground
            car.vy = 0f
        } else if (car.y > ground + 0.6f) {
            airTimeCurrent += dt
            activeMission?.let { m ->
                if (airTimeCurrent > m.maxAirTimeSec) {
                    activeMission = m.copy(maxAirTimeSec = airTimeCurrent)
                }
            }
        }

        // Collide with other vehicles (Rhino Tank crushes/blasts through!)
        for (other in vehicles) {
            if (other.id == car.id) continue
            val d = LosSantoshWorld.distance2D(car.x, car.z, other.x, other.z)
            val hitDist = if (spec.isTank) 3.9f else 3.1f
            if (d < hitDist && abs(car.y - other.y) < 2.4f) {
                val pushX = (other.x - car.x) / max(0.2f, d)
                val pushZ = (other.z - car.z) / max(0.2f, d)
                if (spec.isTank) {
                    other.x += pushX * 4.2f
                    other.z += pushZ * 4.2f
                    if (abs(car.speed) > 8f) {
                        explosions.add(ExplosionFx(other.x, other.y + 1f, other.z))
                        raiseWantedStars(1)
                    }
                } else {
                    other.x += pushX * 1.4f
                    other.z += pushZ * 1.4f
                    car.x -= pushX * 0.6f
                    car.z -= pushZ * 0.6f
                    if (abs(car.speed) > 14f) {
                        car.speed *= 0.65f
                        if (other.type.isPolice || other.isTraffic) {
                            raiseWantedStars(1)
                        }
                    }
                }
            }
        }

        playerX = car.x
        playerY = car.y
        playerZ = car.z
        playerYaw = car.yaw
    }

    private fun stepProjectilesAndExplosions(dt: Float) {
        val projIter = projectiles.iterator()
        while (projIter.hasNext()) {
            val p = projIter.next()
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt
            p.lifeSec -= dt

            val ground = LosSantoshWorld.getGroundHeightWithRamps(p.x, p.z)
            val (_, _, hitBuilding) = LosSantoshWorld.resolveBuildingCollision(p.x, p.y, p.z, 0.35f)
            var hitTarget = p.y <= ground || hitBuilding

            if (!hitTarget) {
                for (v in vehicles) {
                    if (v.occupiedByPlayer) continue
                    if (LosSantoshWorld.distance2D(p.x, p.z, v.x, v.z) < 2.6f && abs(p.y - (v.y + 1f)) < 2.2f) {
                        hitTarget = true
                        v.x += (p.vx * 0.04f)
                        v.z += (p.vz * 0.04f)
                        if (v.isPoliceChaser || v.isTraffic) {
                            raiseWantedStars(1)
                        }
                        break
                    }
                }
            }
            if (!hitTarget) {
                for (ped in pedestrians) {
                    if (LosSantoshWorld.distance2D(p.x, p.z, ped.x, ped.z) < 1.8f) {
                        hitTarget = true
                        ped.panicTimer = 8.0f
                        ped.yaw = atan2(ped.x - p.x, ped.z - p.z)
                        raiseWantedStars(1)
                        break
                    }
                }
            }

            if (hitTarget || p.lifeSec <= 0f) {
                if (p.isRocket) {
                    triggerExplosion(p.x, max(ground, p.y), p.z)
                }
                projIter.remove()
            }
        }

        val expIter = explosions.iterator()
        while (expIter.hasNext()) {
            val e = expIter.next()
            e.ageSec += dt
            if (e.ageSec >= e.maxAgeSec) {
                expIter.remove()
            }
        }
    }

    private fun triggerExplosion(ex: Float, ey: Float, ez: Float) {
        explosions.add(ExplosionFx(ex, ey, ez))
        cameraShakeTimer = 0.42f
        for (i in 0 until 6) {
            smokeParticles.add(
                TireSmokeFx(
                    x = ex + (Random.nextFloat() - 0.5f) * 3f,
                    y = ey + 0.8f,
                    z = ez + (Random.nextFloat() - 0.5f) * 3f,
                    vx = (Random.nextFloat() - 0.5f) * 5f,
                    vy = 4f + Random.nextFloat() * 4f,
                    vz = (Random.nextFloat() - 0.5f) * 5f,
                    maxAgeSec = 1.1f,
                    isFire = i < 3
                )
            )
        }
        for (v in vehicles) {
            if (v.occupiedByPlayer) continue
            val d = LosSantoshWorld.distance2D(ex, ez, v.x, v.z)
            if (d < 16f) {
                val pushX = (v.x - ex) / max(0.5f, d)
                val pushZ = (v.z - ez) / max(0.5f, d)
                v.x += pushX * (16f - d) * 0.7f
                v.z += pushZ * (16f - d) * 0.7f
                v.vy = max(v.vy, 7.5f)
            }
        }
        for (ped in pedestrians) {
            if (LosSantoshWorld.distance2D(ex, ez, ped.x, ped.z) < 28f) {
                ped.panicTimer = 9f
                ped.yaw = atan2(ped.x - ex, ped.z - ez)
            }
        }
        raiseWantedStars(1)
    }

    private fun stepTrafficAndPolice(dt: Float) {
        var trafficStepped = 0
        for (v in vehicles) {
            if (v.occupiedByPlayer) continue
            if (v.isPoliceChaser) {
                val dx = playerX - v.x
                val dz = playerZ - v.z
                val dist = sqrt(dx * dx + dz * dz)
                val targetYaw = atan2(dx, dz)
                val diff = normalizeAngle(targetYaw - v.yaw)
                v.yaw = normalizeAngle(v.yaw + diff.coerceIn(-2.5f * dt, 2.5f * dt))
                val targetSpeed = if (dist > 14f) 32f else 18f
                v.speed += (targetSpeed - v.speed) * (dt * 2.5f).coerceAtMost(1f)
                val (nx, nz, hit) = LosSantoshWorld.resolveBuildingCollision(
                    v.x + sin(v.yaw) * v.speed * dt, v.y, v.z + cos(v.yaw) * v.speed * dt, 1.7f
                )
                v.x = nx; v.z = nz
                if (hit) v.yaw = normalizeAngle(v.yaw + 1.2f)
                v.y = LosSantoshWorld.getTerrainHeight(v.x, v.z)
                v.wheelSpin += (v.speed / 0.42f) * dt
            } else if (v.isTraffic) {
                if (trafficStepped >= settings.trafficCap) continue
                trafficStepped++
                val distToPlayer = LosSantoshWorld.distance2D(v.x, v.z, playerX, playerZ)
                val targetTrafficSpd = when {
                    distToPlayer < 9f -> 0f
                    distToPlayer < 18f -> v.speed * 0.35f
                    else -> v.speed
                }
                val activeSpeed = targetTrafficSpd
                val vx = sin(v.yaw) * activeSpeed * dt
                val vz = cos(v.yaw) * activeSpeed * dt
                v.x += vx
                v.z += vz
                if (v.x > 260f) v.x = -195f
                if (v.x < -198f) v.x = 255f
                if (v.z > 250f) v.z = -170f
                if (v.z < -175f) v.z = 245f
                v.y = LosSantoshWorld.getTerrainHeight(v.x, v.z)
                v.wheelSpin += (activeSpeed / 0.42f) * dt
            }
        }
    }

    private fun stepPedestrians(dt: Float) {
        val playerSpeed = playerInVehicleId?.let { id ->
            abs(vehicles.firstOrNull { it.id == id }?.speed ?: 0f)
        } ?: 0f

        val cap = settings.pedCap.coerceAtMost(pedestrians.size)
        for (i in 0 until cap) {
            val ped = pedestrians[i]
            val d = LosSantoshWorld.distance2D(ped.x, ped.z, playerX, playerZ)
            if (d < 4.5f && playerSpeed > 12f && playerY < 5f) {
                ped.panicTimer = 5.0f
                ped.yaw = atan2(ped.x - playerX, ped.z - playerZ)
                raiseWantedStars(1)
            }
            if (ped.panicTimer > 0f) {
                ped.panicTimer -= dt
            }
            val spd = if (ped.panicTimer > 0f) ped.walkSpeed * 3.1f else ped.walkSpeed
            val nx = ped.x + sin(ped.yaw) * spd * dt
            val nz = ped.z + cos(ped.yaw) * spd * dt
            val (rx, rz, hit) = LosSantoshWorld.resolveBuildingCollision(nx, ped.y, nz, 0.5f)
            ped.x = rx
            ped.z = rz
            if (hit || ped.x < -235f || ped.x > 240f || ped.z < -180f || ped.z > 240f) {
                ped.yaw = normalizeAngle(ped.yaw + 2.3f)
            }
            ped.y = LosSantoshWorld.getTerrainHeight(ped.x, ped.z)
            ped.walkPhase += dt * spd * 3.2f
        }
    }

    private fun stepWantedAndPoliceCombat(dt: Float) {
        if (wantedStars > 0 && !isWasted && !isBusted) {
            val nearestCop = vehicles.filter { it.isPoliceChaser }.minOfOrNull {
                LosSantoshWorld.distance2D(playerX, playerZ, it.x, it.z)
            } ?: 999f

            if (nearestCop > 45f || playerY > 22f) {
                bustMeter = 0f
                heatCooldown -= dt
                if (heatCooldown <= 0f) {
                    wantedStars = (wantedStars - 1).coerceAtLeast(0)
                    heatCooldown = 14f
                    syncPoliceChasers()
                }
            } else {
                heatCooldown = 16f
                val activeVehicle = vehicles.firstOrNull { it.id == playerInVehicleId }
                val inTank = activeVehicle?.type?.isTank == true
                val playerSpeed = abs(activeVehicle?.speed ?: 0f)
                if (nearestCop < 10.5f && playerSpeed < 3.5f && playerY < 6f && !inTank && !isParachuting) {
                    bustMeter += dt
                    if (bustMeter >= 2.6f) {
                        isBusted = true
                        bustMeter = 0f
                        specialAbilityActive = false
                        return
                    }
                } else {
                    bustMeter = max(0f, bustMeter - dt * 1.5f)
                }

                // Cops shoot if very close and player isn't flying high or in Rhino Tank
                if (nearestCop < 15f && playerY < 10f && !inTank) {
                    policeDamageCooldown -= dt
                    if (policeDamageCooldown <= 0f) {
                        policeDamageCooldown = 1.6f
                        applyDamageToPlayer(6f + wantedStars * 2f)
                    }
                }
            }
        } else {
            bustMeter = 0f
        }
    }

    private fun applyDamageToPlayer(dmg: Float) {
        if (isWasted || isBusted) return
        val armorScale = if (activeCharacterIndex == 2 && specialAbilityActive) 0.25f else 1f
        var rem = dmg * armorScale
        if (playerArmor > 0f) {
            val absorbed = minOf(playerArmor, rem)
            playerArmor -= absorbed
            rem -= absorbed
        }
        if (rem > 0f) {
            playerHealth = max(0f, playerHealth - rem)
        }
        if (playerHealth <= 0f) {
            isWasted = true
            specialAbilityActive = false
        }
    }

    private fun stepLsCustomsPad() {
        val (padX, padZ) = LosSantoshWorld.lsCustomsPos
        if (LosSantoshWorld.distance2D(playerX, playerZ, padX, padZ) < 9f && playerY < 6f) {
            if (wantedStars > 0 || playerHealth < 100f) {
                wantedStars = 0
                bustMeter = 0f
                playerHealth = 100f
                syncPoliceChasers()
                lsCustomsMessage = "LS CUSTOMS: VEHICLE REPAIRED & HEAT CLEARED"
                lsCustomsTimer = 3.0f
            }
        }
    }

    private fun stepMissionObjective(dt: Float) {
        val m = activeMission ?: return
        if (m.completed || m.failed) return

        val remaining = m.timeRemainingSec - dt
        if (remaining <= 0f) {
            val failedMission = m.copy(timeRemainingSec = 0f, failed = true, statusNote = "Time expired!")
            activeMission = failedMission
            lastMissionOutcome = failedMission
            onMissionFinished?.invoke(m.mission, false)
            return
        }

        val dist = LosSantoshWorld.distance2D(
            playerX, playerZ,
            m.mission.targetX.toFloat(), m.mission.targetZ.toFloat()
        )
        val isSurvival = MissionObjectiveType.fromRaw(m.mission.objectiveType) == MissionObjectiveType.SURVIVAL
        val reached = dist < 16f && (!isSurvival || remaining < m.mission.timeLimitSec - 15f)
        if (reached) {
            val done = m.copy(timeRemainingSec = remaining, completed = true, statusNote = "Mission Passed! +$${m.mission.rewardCash}")
            activeMission = done
            lastMissionOutcome = done
            wantedStars = 0
            bustMeter = 0f
            syncPoliceChasers()
            if (m.mission.id == "builtin_big_score_finale") {
                finaleVictoryOpen = true
            }
            onMissionFinished?.invoke(m.mission, true)
        } else {
            activeMission = m.copy(timeRemainingSec = remaining)
        }
    }

    fun buildHudSnapshot(projectedTags: List<com.example.data.ProjectedTag>): HudSnapshot {
        synchronized(stateLock) {
            val car = playerInVehicleId?.let { id -> vehicles.firstOrNull { it.id == id } }
            val nearest = if (car == null) findNearestVehicle(7.2f) else null
            val nearBeacon = if (activeMission == null) {
                availableMissions.firstOrNull {
                    LosSantoshWorld.distance2D(playerX, playerZ, it.startX.toFloat(), it.startZ.toFloat()) < 14f
                }
            } else null

            val ground = LosSantoshWorld.getGroundHeightWithRamps(playerX, playerZ)
            val alt = max(0, (playerY - ground).toInt())

                val nearGf = GirlfriendCatalog.candidates.firstOrNull {
                    LosSantoshWorld.distance2D(playerX, playerZ, it.x, it.z) < 10.5f
                }

                return HudSnapshot(
                    playerX = playerX,
                    playerY = playerY,
                    playerZ = playerZ,
                    playerYaw = playerYaw,
                    speedKmh = ((abs(car?.speed ?: 0f)) * 3.6f).toInt(),
                    altitudeM = alt,
                    inVehicle = car != null,
                    vehicleName = car?.type?.displayName ?: "",
                    vehicleType = car?.type ?: activeVehicleType,
                    isFlyingHeli = car?.type?.isHeli == true,
                    isInTank = car?.type?.isTank == true,
                    canEnterNearestVehicle = nearest != null,
                    nearestVehicleName = nearest?.type?.displayName ?: "",
                    wantedStars = wantedStars,
                    districtName = LosSantoshWorld.getDistrictAt(playerX, playerZ).title,
                    health = playerHealth.toInt(),
                    armor = playerArmor.toInt(),
                    stamina = playerStamina.toInt(),
                    specialAbilityCharge = specialAbilityCharge.toInt(),
                    specialAbilityActive = specialAbilityActive,
                    isWasted = isWasted,
                    isBusted = isBusted,
                    isParachuting = isParachuting,
                    explosiveAmmoCheat = explosiveAmmoCheat,
                    activeWeapon = activeWeapon,
                    weaponAmmo = weaponAmmo[activeWeapon] ?: 0,
                    ownedWeapons = ownedWeapons.toSet(),
                    activeCharacterIndex = activeCharacterIndex,
                    activeRadio = activeRadio,
                    nearbyShop = getShopAtPlayer(),
                    timeOfDay = timeOfDay,
                    activeMission = activeMission,
                    lastMissionOutcome = lastMissionOutcome,
                    finaleVictoryOpen = finaleVictoryOpen,
                    nearbyBeaconMission = nearBeacon,
                    waypointX = waypointX,
                    waypointZ = waypointZ,
                    remoteTags = projectedTags,
                    minimapVehicles = vehicles.filter { !it.isPoliceChaser && !it.occupiedByPlayer }
                        .map { it.x to it.z },
                    minimapPolice = vehicles.filter { it.isPoliceChaser }
                        .map { it.x to it.z },
                    minimapRemotes = remotePlayers.map { it.x to it.z },
                    minimapShops = LosSantoshWorld.shops.map { Triple(it.x, it.z, it.type.markerColorRgb) },
                    stuntAirText = if (stuntBannerTimer > 0f) stuntBannerText else null,
                    lsCustomsNotice = if (lsCustomsTimer > 0f) lsCustomsMessage else null,
                    fps = liveFps,
                    renderResolutionLabel = liveRenderRes,
                    activePresetTitle = settings.preset.title,
                    familyState = familyState,
                    nearbyGirlfriend = nearGf,
                    minimapGirlfriends = GirlfriendCatalog.candidates.map { it.x to it.z }
                )
        }
    }

    private fun normalizeAngle(a: Float): Float {
        var r = a
        while (r > Math.PI) r -= (2.0 * Math.PI).toFloat()
        while (r < -Math.PI) r += (2.0 * Math.PI).toFloat()
        return r
    }
}
