package com.example.data

import android.graphics.Bitmap
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class VehicleType(
    val displayName: String,
    val maxSpeed: Float,
    val acceleration: Float,
    val handling: Float,
    val colorRgb: Int,
    val accentRgb: Int,
    val priceCash: Long = 15000L,
    val isBike: Boolean = false,
    val isTruck: Boolean = false,
    val isPolice: Boolean = false,
    val isHeli: Boolean = false,
    val isTank: Boolean = false
) {
    BANSHEE("Banshee GT", maxSpeed = 64f, acceleration = 31f, handling = 2.95f, colorRgb = 0xFFFF5E1A.toInt(), accentRgb = 0xFF111827.toInt(), priceCash = 45000L),
    KURUMA("Kuruma Sport", maxSpeed = 52f, acceleration = 25f, handling = 2.65f, colorRgb = 0xFF2563EB.toInt(), accentRgb = 0xFFE2E8F0.toInt(), priceCash = 28000L),
    SANDKING("Sandking XL", maxSpeed = 43f, acceleration = 21f, handling = 2.15f, colorRgb = 0xFFF59E0B.toInt(), accentRgb = 0xFF1F2937.toInt(), priceCash = 22000L, isTruck = true),
    POLICE("LSPD Cruiser", maxSpeed = 55f, acceleration = 27f, handling = 2.75f, colorRgb = 0xFF111827.toInt(), accentRgb = 0xFFF8FAFC.toInt(), priceCash = 35000L, isPolice = true),
    BATI("Bati 801 RR", maxSpeed = 60f, acceleration = 34f, handling = 3.45f, colorRgb = 0xFFFF2E88.toInt(), accentRgb = 0xFF00E5CC.toInt(), priceCash = 15000L, isBike = true),
    BUZZARD("Buzzard Chopper", maxSpeed = 58f, acceleration = 26f, handling = 2.4f, colorRgb = 0xFF1E293B.toInt(), accentRgb = 0xFF00E5CC.toInt(), priceCash = 95000L, isHeli = true),
    RHINO("Rhino Tank", maxSpeed = 28f, acceleration = 16f, handling = 1.6f, colorRgb = 0xFF4D5D3B.toInt(), accentRgb = 0xFF1F2937.toInt(), priceCash = 120000L, isTank = true);

    companion object {
        fun fromRaw(raw: String?): VehicleType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BANSHEE
    }
}

enum class WeaponType(
    val displayName: String,
    val damage: Float,
    val range: Float,
    val priceCash: Long,
    val ammoPack: Int,
    val isExplosive: Boolean = false
) {
    FISTS("Unarmed", damage = 25f, range = 4f, priceCash = 0L, ammoPack = 0),
    PISTOL("Combat Pistol", damage = 45f, range = 55f, priceCash = 1200L, ammoPack = 48),
    CARBINE("Carbine Rifle", damage = 65f, range = 85f, priceCash = 4500L, ammoPack = 120),
    RPG("RPG Launcher", damage = 180f, range = 120f, priceCash = 12000L, ammoPack = 8, isExplosive = true)
}

enum class ShopType(val label: String, val markerColorRgb: Int) {
    AMMUNATION("Ammu-Nation", 0xFFFF3B4E.toInt()),
    LS_CUSTOMS("LS Customs", 0xFF22C55E.toInt()),
    SUPERMARKET_247("24/7 Market", 0xFF00E5CC.toInt()),
    CLOTHING_SUBURBAN("Suburban Style", 0xFFFF2E88.toInt()),
    PEGASUS_HELIPAD("Pegasus Helipad", 0xFFFFB300.toInt())
}

data class ShopLocation(
    val id: String,
    val type: ShopType,
    val title: String,
    val subtitle: String,
    val x: Float,
    val z: Float
)

data class GtaCharacterPreset(
    val index: Int,
    val name: String,
    val role: String,
    val shirtRgb: Int,
    val pantsRgb: Int,
    val homeX: Float,
    val homeZ: Float,
    val signatureVehicle: VehicleType
)

object CharacterPresets {
    val trio = listOf(
        GtaCharacterPreset(0, "Rousan", "Downtown Mastermind", 0xFF00E5CC.toInt(), 0xFF0F172A.toInt(), 0f, 18f, VehicleType.BANSHEE),
        GtaCharacterPreset(1, "Karan", "Vinewood High-Roller", 0xFFFFB300.toInt(), 0xFF1E293B.toInt(), 18f, -205f, VehicleType.KURUMA),
        GtaCharacterPreset(2, "Vikram", "Vespucci Wheelman", 0xFFFF2E88.toInt(), 0xFF111827.toInt(), -195f, 32f, VehicleType.BATI)
    )
}

enum class RadioStation(val title: String, val genre: String) {
    RADIO_LOS_SANTOSH("Radio Los Santosh", "West Coast Hip-Hop"),
    WEST_COAST_CLASSICS("West Coast Classics", "90s G-Funk"),
    NON_STOP_POP("Non-Stop-Pop FM", "Neon Synth Pop"),
    FLYLO_FM("FlyLo FM", "Electronic Beats"),
    OFF("Radio Off", "Engine & City Ambience")
}

enum class MissionObjectiveType(val label: String) {
    RACE("Checkpoint Race"),
    DELIVERY("Cargo Delivery"),
    SURVIVAL("Heat Evasion"),
    STUNT("Stunt Launch");

    companion object {
        fun fromRaw(raw: String?): MissionObjectiveType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: RACE
    }
}

enum class DistrictId(
    val title: String,
    val centerX: Float,
    val centerZ: Float,
    val description: String
) {
    DOWNTOWN("Downtown Los Santosh", 0f, -20f, "Maze skyline, wide boulevards, and overpass"),
    VINEWOOD_HILLS("Vinewood Hills", 20f, -230f, "Terraced hills, villas & LOS SANTOSH overlook"),
    VESPUCCI_BEACH("Vespucci Beach", -235f, 30f, "Golden sand coastline & palm boardwalk"),
    DEL_PERRO_PIER("Del Perro Pier", -280f, -110f, "Ocean pier & glowing Ferris wheel"),
    DAVIS_HOOD("Davis & LS Customs", 110f, 140f, "Neighborhood blocks & repair garage"),
    ELYSIAN_DOCKS("Elysian Docks & Runway", 180f, 260f, "Shipping containers, cranes & stunt runway"),
    SANDY_SHORES("Sandy Shores Outskirts", 230f, -210f, "Desert scrubland & northern airfield")
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Driver",
    val cash: Long = 15000L,
    val missionsCompleted: Long = 0L,
    val favoriteVehicle: String = VehicleType.BANSHEE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CustomMission(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val briefing: String = "",
    val objectiveType: String = MissionObjectiveType.RACE.name,
    val district: String = DistrictId.DOWNTOWN.title,
    val startX: Double = 0.0,
    val startZ: Double = 0.0,
    val targetX: Double = 40.0,
    val targetZ: Double = -200.0,
    val rewardCash: Long = 10000L,
    val timeLimitSec: Long = 90L,
    val wantedStars: Long = 0L,
    val vehicleType: String = VehicleType.BANSHEE.name,
    val aiGenerated: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MultiplayerLobby(
    @DocumentId val id: String = "",
    val hostUid: String = "",
    val name: String = "Los Santosh Free Mode",
    val visibility: String = "PUBLIC",
    val status: String = "ACTIVE",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LobbyPlayerState(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Player",
    val publicLobby: Boolean = true,
    val x: Double = 0.0,
    val y: Double = 0.0,
    val z: Double = 0.0,
    val yaw: Double = 0.0,
    val speed: Double = 0.0,
    val inVehicle: Boolean = false,
    val vehicleType: String = VehicleType.BANSHEE.name,
    val wantedStars: Long = 0L,
    val talking: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VoicePacket(
    @DocumentId val id: String = "",
    val userId: String = "",
    val senderName: String = "Player",
    val publicLobby: Boolean = true,
    val audioBase64: String = "",
    val sampleRate: Long = 8000L,
    val durationMs: Long = 1000L,
    val posX: Double = 0.0,
    val posZ: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class BuildingBlock(
    val x: Float,
    val z: Float,
    val halfW: Float,
    val halfD: Float,
    val height: Float,
    val colorRgb: Int,
    val litWindows: Boolean = false,
    val cylindrical: Boolean = false,
    val baseY: Float = 0f
)

data class StuntRamp(
    val x: Float,
    val z: Float,
    val yaw: Float,
    val width: Float,
    val length: Float,
    val height: Float
)

data class VehicleEntity(
    val id: String,
    val type: VehicleType,
    var x: Float,
    var y: Float,
    var z: Float,
    var yaw: Float,
    var speed: Float = 0f,
    var vy: Float = 0f,
    var steerAngle: Float = 0f,
    var pitch: Float = 0f,
    var roll: Float = 0f,
    var wheelSpin: Float = 0f,
    var occupiedByPlayer: Boolean = false,
    var isTraffic: Boolean = false,
    var isPoliceChaser: Boolean = false,
    var trafficAxisX: Boolean = false,
    var trafficDir: Float = 1f,
    var health: Float = 100f,
    var customColorRgb: Int? = null,
    var turboLevel: Int = 0,
    var driftIntensity: Float = 0f
)

data class ProjectileEntity(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    val isRocket: Boolean,
    var lifeSec: Float = 2.4f
)

data class ExplosionFx(
    val x: Float,
    val y: Float,
    val z: Float,
    var ageSec: Float = 0f,
    val maxAgeSec: Float = 0.75f
)

data class TireSmokeFx(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    var ageSec: Float = 0f,
    val maxAgeSec: Float = 0.70f,
    val isFire: Boolean = false
)

data class NpcPedestrian(
    val id: Int,
    var x: Float,
    var y: Float,
    var z: Float,
    var yaw: Float,
    var walkSpeed: Float,
    var walkPhase: Float,
    var shirtColor: Int,
    var pantsColor: Int,
    var panicTimer: Float = 0f
)

data class RemotePlayerRender(
    val userId: String,
    val displayName: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val yaw: Float,
    val inVehicle: Boolean,
    val vehicleType: VehicleType,
    val talking: Boolean,
    val wantedStars: Int
)

data class ProjectedTag(
    val userId: String,
    val displayName: String,
    val screenX: Float,
    val screenY: Float,
    val talking: Boolean,
    val distanceMeters: Int
)

data class ActiveMissionRuntime(
    val mission: CustomMission,
    val timeRemainingSec: Float,
    val maxAirTimeSec: Float = 0f,
    val completed: Boolean = false,
    val failed: Boolean = false,
    val statusNote: String = ""
)

data class SnapmaticPhoto(
    val id: String,
    val title: String,
    val district: String,
    val bitmap: Bitmap
)

enum class GraphicsPreset(
    val title: String,
    val subtitle: String,
    val renderScale: Float,
    val drawDistance: Float,
    val shadowsEnabled: Boolean,
    val reflectionsEnabled: Boolean,
    val volumetricSkyEnabled: Boolean,
    val wetRoadsPuddles: Boolean,
    val bloomTonemap: Boolean,
    val fxParticles: Boolean,
    val trafficCap: Int,
    val pedCap: Int
) {
    LOW(
        title = "Low",
        subtitle = "Max FPS • 55% Res • Fast Culling",
        renderScale = 0.55f,
        drawDistance = 220f,
        shadowsEnabled = false,
        reflectionsEnabled = false,
        volumetricSkyEnabled = false,
        wetRoadsPuddles = false,
        bloomTonemap = false,
        fxParticles = false,
        trafficCap = 4,
        pedCap = 10
    ),
    MEDIUM(
        title = "Medium",
        subtitle = "Balanced • 75% Res • Shadows",
        renderScale = 0.75f,
        drawDistance = 350f,
        shadowsEnabled = true,
        reflectionsEnabled = false,
        volumetricSkyEnabled = true,
        wetRoadsPuddles = false,
        bloomTonemap = false,
        fxParticles = true,
        trafficCap = 6,
        pedCap = 16
    ),
    HIGH(
        title = "High",
        subtitle = "Crisp • 90% Res • Reflections & Bloom",
        renderScale = 0.90f,
        drawDistance = 540f,
        shadowsEnabled = true,
        reflectionsEnabled = true,
        volumetricSkyEnabled = true,
        wetRoadsPuddles = true,
        bloomTonemap = true,
        fxParticles = true,
        trafficCap = 8,
        pedCap = 22
    ),
    ULTRA(
        title = "Ultra",
        subtitle = "Native 100% • Full Puddles & Sky",
        renderScale = 1.00f,
        drawDistance = 760f,
        shadowsEnabled = true,
        reflectionsEnabled = true,
        volumetricSkyEnabled = true,
        wetRoadsPuddles = true,
        bloomTonemap = true,
        fxParticles = true,
        trafficCap = 10,
        pedCap = 28
    ),
    MAX(
        title = "Max",
        subtitle = "120% Supersampled • ACES Cinema",
        renderScale = 1.20f,
        drawDistance = 950f,
        shadowsEnabled = true,
        reflectionsEnabled = true,
        volumetricSkyEnabled = true,
        wetRoadsPuddles = true,
        bloomTonemap = true,
        fxParticles = true,
        trafficCap = 10,
        pedCap = 28
    );

    companion object {
        fun fromRaw(raw: String?): GraphicsPreset =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: HIGH
    }
}

data class GameSettings(
    val preset: GraphicsPreset = GraphicsPreset.HIGH,
    val renderScale: Float = preset.renderScale,
    val drawDistance: Float = preset.drawDistance,
    val shadowsEnabled: Boolean = preset.shadowsEnabled,
    val reflectionsEnabled: Boolean = preset.reflectionsEnabled,
    val volumetricSkyEnabled: Boolean = preset.volumetricSkyEnabled,
    val wetRoadsPuddles: Boolean = preset.wetRoadsPuddles,
    val bloomTonemap: Boolean = preset.bloomTonemap,
    val fxParticles: Boolean = preset.fxParticles,
    val dynamicCameraFx: Boolean = true,
    val trafficCap: Int = preset.trafficCap,
    val pedCap: Int = preset.pedCap,
    val showFpsCounter: Boolean = true
) {
    companion object {
        fun fromPreset(preset: GraphicsPreset, showFps: Boolean = true, dynamicCam: Boolean = true) = GameSettings(
            preset = preset,
            renderScale = preset.renderScale,
            drawDistance = preset.drawDistance,
            shadowsEnabled = preset.shadowsEnabled,
            reflectionsEnabled = preset.reflectionsEnabled,
            volumetricSkyEnabled = preset.volumetricSkyEnabled,
            wetRoadsPuddles = preset.wetRoadsPuddles,
            bloomTonemap = preset.bloomTonemap,
            fxParticles = preset.fxParticles,
            dynamicCameraFx = dynamicCam,
            trafficCap = preset.trafficCap,
            pedCap = preset.pedCap,
            showFpsCounter = showFps
        )
    }
}

data class HudSnapshot(
    val playerX: Float = 0f,
    val playerY: Float = 0f,
    val playerZ: Float = 18f,
    val playerYaw: Float = 0f,
    val speedKmh: Int = 0,
    val altitudeM: Int = 0,
    val inVehicle: Boolean = false,
    val vehicleName: String = "",
    val vehicleType: VehicleType = VehicleType.BANSHEE,
    val isFlyingHeli: Boolean = false,
    val isInTank: Boolean = false,
    val canEnterNearestVehicle: Boolean = false,
    val nearestVehicleName: String = "",
    val wantedStars: Int = 0,
    val districtName: String = DistrictId.DOWNTOWN.title,
    val health: Int = 100,
    val armor: Int = 50,
    val stamina: Int = 100,
    val specialAbilityCharge: Int = 100,
    val specialAbilityActive: Boolean = false,
    val isWasted: Boolean = false,
    val isBusted: Boolean = false,
    val isParachuting: Boolean = false,
    val explosiveAmmoCheat: Boolean = false,
    val activeWeapon: WeaponType = WeaponType.PISTOL,
    val weaponAmmo: Int = 48,
    val ownedWeapons: Set<WeaponType> = setOf(WeaponType.FISTS, WeaponType.PISTOL),
    val activeCharacterIndex: Int = 0,
    val activeRadio: RadioStation = RadioStation.RADIO_LOS_SANTOSH,
    val nearbyShop: ShopLocation? = null,
    val waypointX: Float? = null,
    val waypointZ: Float? = null,
    val timeOfDay: Float = 0.72f,
    val activeMission: ActiveMissionRuntime? = null,
    val lastMissionOutcome: ActiveMissionRuntime? = null,
    val finaleVictoryOpen: Boolean = false,
    val nearbyBeaconMission: CustomMission? = null,
    val remoteTags: List<ProjectedTag> = emptyList(),
    val minimapVehicles: List<Pair<Float, Float>> = emptyList(),
    val minimapPolice: List<Pair<Float, Float>> = emptyList(),
    val minimapRemotes: List<Pair<Float, Float>> = emptyList(),
    val minimapShops: List<Triple<Float, Float, Int>> = emptyList(),
    val stuntAirText: String? = null,
    val lsCustomsNotice: String? = null,
    val fps: Int = 60,
    val renderResolutionLabel: String = "",
    val activePresetTitle: String = GraphicsPreset.HIGH.title,
    val familyState: FamilyLifeState = FamilyLifeState(),
    val nearbyGirlfriend: GirlfriendCandidate? = null,
    val minimapGirlfriends: List<Pair<Float, Float>> = emptyList()
)

enum class RelationshipStage(val label: String, val badgeColorRgb: Int) {
    SINGLE("Single in Los Santosh", 0xFF94A3B8.toInt()),
    DATING("Dating", 0xFFFF2E88.toInt()),
    PARTNER("Steady Girlfriend", 0xFFFF5E1A.toInt()),
    MARRIED("Married Couple", 0xFFFFB300.toInt()),
    FAMILY("Happy Royal Family", 0xFF10B981.toInt());

    companion object {
        fun fromRaw(raw: String?): RelationshipStage =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SINGLE
    }
}

data class GirlfriendCandidate(
    val id: String,
    val name: String,
    val vibe: String,
    val district: String,
    val favoriteSpot: String,
    val x: Float,
    val z: Float,
    val outfitRgb: Int,
    val accentRgb: Int
)

object GirlfriendCatalog {
    val candidates: List<GirlfriendCandidate> = listOf(
        GirlfriendCandidate(
            id = "gf_aanya",
            name = "Aanya Kapoor",
            vibe = "Sunset Beach Cruiser • Loves Golden Drives",
            district = DistrictId.VESPUCCI_BEACH.title,
            favoriteSpot = "Vespucci Boardwalk",
            x = -194f,
            z = 16f,
            outfitRgb = 0xFFFF2E88.toInt(),
            accentRgb = 0xFFFFB300.toInt()
        ),
        GirlfriendCandidate(
            id = "gf_sofia",
            name = "Sofia Morales",
            vibe = "Vinewood Supercar Queen • Loves Fast Rides",
            district = DistrictId.VINEWOOD_HILLS.title,
            favoriteSpot = "Vinewood Overlook",
            x = -18f,
            z = -190f,
            outfitRgb = 0xFF00E5CC.toInt(),
            accentRgb = 0xFFF472B6.toInt()
        ),
        GirlfriendCandidate(
            id = "gf_meera",
            name = "Meera Verma",
            vibe = "Downtown Penthouse VIP • Loves Luxury Parties",
            district = DistrictId.DOWNTOWN.title,
            favoriteSpot = "Maze Bank Plaza",
            x = 14f,
            z = -38f,
            outfitRgb = 0xFFF59E0B.toInt(),
            accentRgb = 0xFFFF2E88.toInt()
        ),
        GirlfriendCandidate(
            id = "gf_chloe",
            name = "Chloe Bennett",
            vibe = "Del Perro Pier Star • Loves Chopper & Ferris Dates",
            district = DistrictId.DEL_PERRO_PIER.title,
            favoriteSpot = "Del Perro Pier",
            x = -265f,
            z = -110f,
            outfitRgb = 0xFFA855F7.toInt(),
            accentRgb = 0xFF00E5CC.toInt()
        )
    )

    fun byId(id: String?): GirlfriendCandidate? = candidates.firstOrNull { it.id == id }
}

data class ChildMember(
    val id: String,
    val name: String,
    val ageLabel: String = "Toddler",
    val mood: Int = 100,
    val outfitRgb: Int = 0xFF38BDF8.toInt()
)

data class LuxuryAsset(
    val id: String,
    val title: String,
    val subtitle: String,
    val district: String,
    val cost: Long,
    val luxuryPoints: Int,
    val x: Float,
    val z: Float
)

object LuxuryCatalog {
    val assets: List<LuxuryAsset> = listOf(
        LuxuryAsset(
            id = "lux_vespucci_club",
            title = "Vespucci Beach Club VIP",
            subtitle = "Oceanfront cabanas, DJ decks & beach parties",
            district = DistrictId.VESPUCCI_BEACH.title,
            cost = 4000L,
            luxuryPoints = 20,
            x = -198f,
            z = 38f
        ),
        LuxuryAsset(
            id = "lux_penthouse",
            title = "Maze Penthouse Suite",
            subtitle = "Skyline terrace & champagne lounge downtown",
            district = DistrictId.DOWNTOWN.title,
            cost = 8000L,
            luxuryPoints = 28,
            x = 24f,
            z = -32f
        ),
        LuxuryAsset(
            id = "lux_vinewood_mansion",
            title = "Vinewood Glass Mansion",
            subtitle = "Infinity pool villa overlooking LOS SANTOSH",
            district = DistrictId.VINEWOOD_HILLS.title,
            cost = 14000L,
            luxuryPoints = 38,
            x = -15f,
            z = -200f
        ),
        LuxuryAsset(
            id = "lux_del_perro_yacht",
            title = "Del Perro Super Yacht",
            subtitle = "Private ocean cruiser & helipad deck party",
            district = DistrictId.DEL_PERRO_PIER.title,
            cost = 22000L,
            luxuryPoints = 48,
            x = -310f,
            z = -110f
        )
    )
}

data class FamilyLifeState(
    val activeGirlfriendId: String? = null,
    val girlfriendName: String? = null,
    val affectionScore: Int = 0,
    val stage: RelationshipStage = RelationshipStage.SINGLE,
    val datesCompleted: Int = 0,
    val children: List<ChildMember> = emptyList(),
    val luxuryPoints: Int = 10,
    val ownedLuxuryIds: Set<String> = emptySet(),
    val girlfriendFollowing: Boolean = false,
    val familyStrollActive: Boolean = false
) {
    val lifestyleTitle: String
        get() = when {
            children.isNotEmpty() && luxuryPoints >= 70 -> "Royal Family & Kingpin Aish"
            children.isNotEmpty() -> "Proud Parent in Los Santosh"
            stage == RelationshipStage.MARRIED -> "Married High-Roller"
            activeGirlfriendId != null && luxuryPoints >= 45 -> "Couple Living Lavishly"
            activeGirlfriendId != null -> "In Love • ${girlfriendName ?: "Partner"}"
            else -> "Single Hustler"
        }
}

object BuiltInMissions {
    val defaults: List<CustomMission> = listOf(
        CustomMission(
            id = "builtin_sunset_date_cruise",
            userId = "system",
            title = "Sunset Date: Pier to Vinewood",
            briefing = "Pick up your girl and take a romantic supercar cruise from Vespucci Beach to Vinewood Overlook!",
            objectiveType = MissionObjectiveType.RACE.name,
            district = DistrictId.VINEWOOD_HILLS.title,
            startX = -188.0,
            startZ = 18.0,
            targetX = -18.0,
            targetZ = -190.0,
            rewardCash = 12000L,
            timeLimitSec = 95L,
            wantedStars = 0L,
            vehicleType = VehicleType.BANSHEE.name,
            aiGenerated = false
        ),
        CustomMission(
            id = "builtin_pacific_heist",
            userId = "system",
            title = "Pacific Bank Heist Escape",
            briefing = "Grab the armored Kuruma outside Downtown Bank and escape to Vinewood Hills with LSPD on your tail!",
            objectiveType = MissionObjectiveType.RACE.name,
            district = DistrictId.VINEWOOD_HILLS.title,
            startX = -12.0,
            startZ = -8.0,
            targetX = 20.0,
            targetZ = -215.0,
            rewardCash = 35000L,
            timeLimitSec = 95L,
            wantedStars = 3L,
            vehicleType = VehicleType.KURUMA.name,
            aiGenerated = false
        ),
        CustomMission(
            id = "builtin_vinewood_heist",
            userId = "system",
            title = "Vinewood Overlook Run",
            briefing = "Boost the Banshee GT in Downtown and reach the LOS SANTOSH hillside sign before cops lock down the boulevard.",
            objectiveType = MissionObjectiveType.RACE.name,
            district = DistrictId.VINEWOOD_HILLS.title,
            startX = 0.0,
            startZ = 12.0,
            targetX = 20.0,
            targetZ = -215.0,
            rewardCash = 18500L,
            timeLimitSec = 85L,
            wantedStars = 2L,
            vehicleType = VehicleType.BANSHEE.name,
            aiGenerated = false
        ),
        CustomMission(
            id = "builtin_pier_stunt",
            userId = "system",
            title = "Del Perro Pier Stunt",
            briefing = "Tear down the Vespucci coast and hit the Del Perro Pier ramp at high speed to clear the boardwalk.",
            objectiveType = MissionObjectiveType.STUNT.name,
            district = DistrictId.DEL_PERRO_PIER.title,
            startX = -170.0,
            startZ = 40.0,
            targetX = -275.0,
            targetZ = -110.0,
            rewardCash = 14000L,
            timeLimitSec = 75L,
            wantedStars = 0L,
            vehicleType = VehicleType.BATI.name,
            aiGenerated = false
        ),
        CustomMission(
            id = "builtin_chopper_airdrop",
            userId = "system",
            title = "Buzzard Sky Extraction",
            briefing = "Pilot the Buzzard Attack Chopper from Elysian Airfield over the Downtown skyscrapers to Sandy Shores.",
            objectiveType = MissionObjectiveType.DELIVERY.name,
            district = DistrictId.SANDY_SHORES.title,
            startX = 210.0,
            startZ = 265.0,
            targetX = 230.0,
            targetZ = -210.0,
            rewardCash = 28000L,
            timeLimitSec = 90L,
            wantedStars = 1L,
            vehicleType = VehicleType.BUZZARD.name,
            aiGenerated = false
        ),
        CustomMission(
            id = "builtin_big_score_finale",
            userId = "system",
            title = "The Big Score: Union Finale",
            briefing = "Grand Heist Finale! Storm out of Downtown Union Depository with gold bars and reach the Elysian Airfield getaway!",
            objectiveType = MissionObjectiveType.RACE.name,
            district = DistrictId.ELYSIAN_DOCKS.title,
            startX = 12.0,
            startZ = -20.0,
            targetX = 210.0,
            targetZ = 265.0,
            rewardCash = 150000L,
            timeLimitSec = 110L,
            wantedStars = 4L,
            vehicleType = VehicleType.BANSHEE.name,
            aiGenerated = false
        )
    )
}
