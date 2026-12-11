package com.example.engine

import com.example.data.BuildingBlock
import com.example.data.DistrictId
import com.example.data.ShopLocation
import com.example.data.StuntRamp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

object LosSantoshWorld {
    const val WORLD_HALF = 420f
    const val OCEAN_LINE_X = -265f
    const val BEACH_LINE_X = -205f

    // Major road centerlines (N-S X coords, E-W Z coords)
    val roadXCoords = floatArrayOf(-150f, -65f, 0f, 65f, 150f)
    val roadZCoords = floatArrayOf(-140f, -65f, 0f, 65f, 150f, 240f)

    val lsCustomsPos = Pair(110f, 140f)

    val shops: List<ShopLocation> = listOf(
        ShopLocation(
            id = "shop_ammunation_dt",
            type = com.example.data.ShopType.AMMUNATION,
            title = "Ammu-Nation Downtown",
            subtitle = "Pistols, Carbine Rifles, RPG & Armor",
            x = -46f, z = 14f
        ),
        ShopLocation(
            id = "shop_247_dt",
            type = com.example.data.ShopType.SUPERMARKET_247,
            title = "24/7 Supermarket",
            subtitle = "Snacks, Medkits & Body Armor",
            x = 46f, z = 62f
        ),
        ShopLocation(
            id = "shop_suburban_dt",
            type = com.example.data.ShopType.CLOTHING_SUBURBAN,
            title = "Suburban Outfitters",
            subtitle = "Streetwear, Suits & Style",
            x = 46f, z = -12f
        ),
        ShopLocation(
            id = "shop_lscustoms_davis",
            type = com.example.data.ShopType.LS_CUSTOMS,
            title = "LS Customs Garage",
            subtitle = "Respray, Turbo Tune & Clear Heat",
            x = 110f, z = 140f
        ),
        ShopLocation(
            id = "shop_247_vespucci",
            type = com.example.data.ShopType.SUPERMARKET_247,
            title = "Vespucci 24/7",
            subtitle = "Beach Snacks & Armor",
            x = -168f, z = 35f
        ),
        ShopLocation(
            id = "shop_pegasus_airport",
            type = com.example.data.ShopType.PEGASUS_HELIPAD,
            title = "Pegasus Helipad",
            subtitle = "Spawn Buzzard Chopper & Rhino Tank",
            x = 210f, z = 265f
        ),
        ShopLocation(
            id = "shop_ammunation_sandy",
            type = com.example.data.ShopType.AMMUNATION,
            title = "Ammu-Nation Sandy Shores",
            subtitle = "Heavy Weapons & Desert Gear",
            x = 208f, z = -195f
        )
    )

    val buildings: List<BuildingBlock> by lazy { buildCityArchitecture() }
    val ramps: List<StuntRamp> by lazy { buildStuntRamps() }
    val palmTrees: List<Pair<Float, Float>> by lazy { buildPalms() }
    val streetLights: List<Pair<Float, Float>> by lazy { buildStreetLights() }

    // Giant 3D "LOS SANTOSH" hillside sign letter positions (north hills)
    val hillsideSignLetters: List<Triple<Float, Float, Char>> by lazy {
        val text = "LOS SANTOSH"
        val startX = -45f
        val spacing = 9f
        text.mapIndexedNotNull { idx, ch ->
            if (ch == ' ') null
            else Triple(startX + idx * spacing, -252f, ch)
        }
    }

    fun isOnRoad(x: Float, z: Float): Boolean {
        if (x < BEACH_LINE_X) return false
        for (rx in roadXCoords) {
            if (abs(x - rx) <= 9.5f && z in -180f..280f) return true
        }
        for (rz in roadZCoords) {
            if (abs(z - rz) <= 9.5f && x in -205f..290f) return true
        }
        // Airport runway strip in Elysian Docks
        if (z in 248f..282f && x in 90f..320f) return true
        // Coast highway
        if (x in -205f..-185f && z in -220f..260f) return true
        return false
    }

    fun getDistrictAt(x: Float, z: Float): DistrictId = when {
        x < -235f && z in -150f..-75f -> DistrictId.DEL_PERRO_PIER
        x < -190f -> DistrictId.VESPUCCI_BEACH
        z < -145f && x < 140f -> DistrictId.VINEWOOD_HILLS
        x >= 140f && z < -95f -> DistrictId.SANDY_SHORES
        z > 190f && x > 40f -> DistrictId.ELYSIAN_DOCKS
        x > 55f && z in 70f..190f -> DistrictId.DAVIS_HOOD
        else -> DistrictId.DOWNTOWN
    }

    fun getTerrainHeight(x: Float, z: Float): Float {
        // Vinewood Hills smooth mountain slope in north
        var h = 0f
        if (z < -145f && x in -220f..160f) {
            val zFactor = ((-145f - z) / 145f).coerceIn(0f, 1.3f)
            val xFade = (1f - (abs(x + 20f) / 210f)).coerceIn(0f, 1f)
            val ridge = sin(x * 0.035f) * 2.4f + cos(z * 0.04f) * 1.8f
            h = max(0f, zFactor * xFade * 26f + ridge * zFactor * 0.5f)
        }
        // Sandy Shores gentle desert dunes
        if (x > 160f && z < -100f) {
            val dFactor = ((x - 160f) / 140f).coerceIn(0f, 1f)
            h = max(h, (sin(x * 0.05f) * cos(z * 0.05f) + 1f) * 2.8f * dFactor)
        }
        // Ocean seabed drop
        if (x < OCEAN_LINE_X) {
            val depth = ((OCEAN_LINE_X - x) / 35f).coerceIn(0f, 1f)
            h = -2.8f * depth
        }
        return h
    }

    fun getGroundHeightWithRamps(x: Float, z: Float): Float {
        var best = getTerrainHeight(x, z)
        // Del Perro Pier wooden deck over ocean
        if (x in -340f..-205f && z in -122f..-98f) {
            best = max(best, 2.2f)
        }
        for (ramp in ramps) {
            val dx = x - ramp.x
            val dz = z - ramp.z
            val c = cos(-ramp.yaw)
            val s = sin(-ramp.yaw)
            val lx = dx * c - dz * s
            val lz = dx * s + dz * c
            if (abs(lx) <= ramp.width * 0.55f && abs(lz) <= ramp.length * 0.55f) {
                // Ramp rises from -length/2 (0) to +length/2 (height)
                val t = ((lz + ramp.length * 0.5f) / ramp.length).coerceIn(0f, 1f)
                val rampH = getTerrainHeight(ramp.x, ramp.z) + t * ramp.height
                if (rampH > best) best = rampH
            }
        }
        return best
    }

    private fun buildCityArchitecture(): List<BuildingBlock> {
        val list = mutableListOf<BuildingBlock>()

        // 1. Downtown Maze Bank Spire (tall cylindrical landmark with helipad crown)
        list.add(
            BuildingBlock(
                x = 30f, z = -30f, halfW = 11f, halfD = 11f, height = 88f,
                colorRgb = 0xFFCBD5E1.toInt(), litWindows = true, cylindrical = true
            )
        )
        list.add(
            BuildingBlock(
                x = 30f, z = -30f, halfW = 13f, halfD = 13f, height = 4f,
                colorRgb = 0xFF334155.toInt(), baseY = 88f, cylindrical = true
            )
        )

        // Downtown Skyscrapers & Midtown Towers (placed strictly inside city blocks away from roads)
        val downtownBlocks = listOf(
            // Block (-32, -32)
            BuildingBlock(-32f, -32f, 14f, 14f, 62f, 0xFF1E293B.toInt(), litWindows = true),
            // Block (-32, 32)
            BuildingBlock(-32f, 32f, 13f, 15f, 48f, 0xFF283548.toInt(), litWindows = true),
            // Block (32, 32)
            BuildingBlock(32f, 32f, 15f, 13f, 54f, 0xFF1F2937.toInt(), litWindows = true),
            // Block (-108, -32)
            BuildingBlock(-108f, -32f, 15f, 14f, 44f, 0xFF334155.toInt(), litWindows = true),
            // Block (-108, 32)
            BuildingBlock(-108f, 32f, 14f, 14f, 38f, 0xFF2B3445.toInt(), litWindows = true),
            // Block (-108, -102)
            BuildingBlock(-108f, -102f, 14f, 13f, 52f, 0xFF1E293B.toInt(), litWindows = true),
            // Block (-32, -102)
            BuildingBlock(-32f, -102f, 15f, 14f, 68f, 0xFF0F172A.toInt(), litWindows = true),
            // Block (32, -102)
            BuildingBlock(32f, -102f, 13f, 15f, 58f, 0xFF253247.toInt(), litWindows = true),
            // Block (108, -32)
            BuildingBlock(108f, -32f, 14f, 14f, 42f, 0xFF374151.toInt(), litWindows = true),
            // Block (108, 32)
            BuildingBlock(108f, 32f, 15f, 13f, 36f, 0xFF2B3544.toInt(), litWindows = true),
            // Block (108, -102)
            BuildingBlock(108f, -102f, 13f, 13f, 46f, 0xFF1E293B.toInt(), litWindows = true),
            // Mid-rise apartments
            BuildingBlock(-32f, 105f, 14f, 14f, 24f, 0xFF475569.toInt(), litWindows = true),
            BuildingBlock(32f, 105f, 14f, 14f, 28f, 0xFF3B4758.toInt(), litWindows = true),
            BuildingBlock(-108f, 105f, 13f, 13f, 22f, 0xFF52525B.toInt(), litWindows = true),
            BuildingBlock(-32f, 195f, 15f, 13f, 20f, 0xFF4B5563.toInt(), litWindows = true),
            BuildingBlock(32f, 195f, 14f, 14f, 26f, 0xFF374151.toInt(), litWindows = true)
        )
        list.addAll(downtownBlocks)

        // 2. Davis & LS Customs Garage Structure
        list.add(BuildingBlock(125f, 118f, 14f, 9f, 11f, 0xFF1E293B.toInt(), litWindows = true))
        list.add(BuildingBlock(92f, 168f, 10f, 9f, 9f, 0xFF78350F.toInt()))
        list.add(BuildingBlock(126f, 168f, 11f, 8f, 10f, 0xFF57534E.toInt()))

        // 3. Vinewood Hills Luxury Villas (elevated on terrain)
        val villaCoords = listOf(
            Triple(-75f, -195f, 0xFFF1F5F9.toInt()),
            Triple(-15f, -200f, 0xFFE2E8F0.toInt()),
            Triple(65f, -190f, 0xFFF8FAFC.toInt()),
            Triple(105f, -215f, 0xFFFEF3C7.toInt()),
            Triple(-115f, -220f, 0xFFE0F2FE.toInt())
        )
        for ((vx, vz, col) in villaCoords) {
            val ty = getTerrainHeight(vx, vz)
            list.add(BuildingBlock(vx, vz, 11f, 8f, 8f, col, litWindows = true, baseY = ty))
        }
        // Vinewood Galileo Observatory Landmark Dome
        val obsY = getTerrainHeight(-55f, -225f)
        list.add(BuildingBlock(-55f, -225f, 12f, 10f, 8f, 0xFFE2E8F0.toInt(), litWindows = true, baseY = obsY))
        list.add(BuildingBlock(-55f, -225f, 7f, 7f, 7f, 0xFFCBD5E1.toInt(), cylindrical = true, baseY = obsY + 8f))

        // 4. Del Perro Pier & Ferris Wheel Landmark
        list.add(BuildingBlock(-272f, -110f, 66f, 12f, 2.2f, 0xFF92400E.toInt(), baseY = 0f))
        list.add(BuildingBlock(-305f, -110f, 8f, 6f, 9f, 0xFFFF2E88.toInt(), litWindows = true, baseY = 2.2f))
        // Ferris wheel ring support tower
        list.add(BuildingBlock(-328f, -110f, 3f, 10f, 24f, 0xFF00E5CC.toInt(), baseY = 2.2f, cylindrical = true))

        // 5. Vespucci Beach Lifeguard Towers & Boardwalk Shops
        list.add(BuildingBlock(-235f, 20f, 4f, 4f, 6.5f, 0xFFEF4444.toInt()))
        list.add(BuildingBlock(-235f, 110f, 4f, 4f, 6.5f, 0xFF38BDF8.toInt()))
        list.add(BuildingBlock(-178f, -35f, 8f, 14f, 10f, 0xFFF472B6.toInt(), litWindows = true))
        list.add(BuildingBlock(-178f, 35f, 8f, 14f, 11f, 0xFF38BDF8.toInt(), litWindows = true))
        list.add(BuildingBlock(-178f, 105f, 8f, 14f, 9f, 0xFFFBBF24.toInt(), litWindows = true))

        // 6. Elysian Docks Shipping Containers & Cranes
        val containerColors = intArrayOf(0xFFDC2626.toInt(), 0xFF2563EB.toInt(), 0xFFD97706.toInt(), 0xFF0D9488.toInt())
        for (i in 0 until 8) {
            val cx = 175f + (i % 4) * 26f
            val cz = 205f + (i / 4) * 18f
            list.add(BuildingBlock(cx, cz, 9f, 4f, 5.5f, containerColors[i % containerColors.size]))
            if (i % 2 == 0) {
                list.add(BuildingBlock(cx, cz, 8.5f, 3.8f, 5.5f, containerColors[(i + 1) % containerColors.size], baseY = 5.5f))
            }
        }
        // Tall Dock Cranes
        list.add(BuildingBlock(265f, 215f, 3f, 3f, 42f, 0xFFF59E0B.toInt()))
        list.add(BuildingBlock(265f, 215f, 16f, 2.5f, 3f, 0xFFF59E0B.toInt(), baseY = 39f))

        // 7. Sandy Shores Desert Airfield Hangar & Control Tower
        val sandyY = getTerrainHeight(230f, -210f)
        list.add(BuildingBlock(255f, -225f, 16f, 12f, 12f, 0xFFB45309.toInt(), baseY = sandyY))
        list.add(BuildingBlock(210f, -235f, 4.5f, 4.5f, 24f, 0xFFD6D3D1.toInt(), litWindows = true, baseY = sandyY))

        return list
    }

    private fun buildStuntRamps(): List<StuntRamp> = listOf(
        // Del Perro Pier Ocean Jump
        StuntRamp(x = -265f, z = -110f, yaw = -Math.PI.toFloat() / 2f, width = 10f, length = 18f, height = 4.8f),
        // Elysian Runway High-Speed Launchers
        StuntRamp(x = 165f, z = 265f, yaw = Math.PI.toFloat() / 2f, width = 12f, length = 20f, height = 5.5f),
        StuntRamp(x = 245f, z = 265f, yaw = Math.PI.toFloat() / 2f, width = 12f, length = 20f, height = 6.2f),
        // Downtown Central Avenue Stunt Ramp
        StuntRamp(x = 0f, z = -42f, yaw = 0f, width = 9f, length = 16f, height = 4.2f),
        // Sandy Shores Canyon Ramp
        StuntRamp(x = 215f, z = -180f, yaw = 0.4f, width = 11f, length = 18f, height = 5.0f)
    )

    private fun buildPalms(): List<Pair<Float, Float>> {
        val list = mutableListOf<Pair<Float, Float>>()
        // Vespucci Beach boardwalk palms
        for (z in -180..200 step 24) {
            if (abs(z + 110) > 18) {
                list.add(-199f to z.toFloat())
            }
        }
        // Downtown central boulevard medians
        for (z in -120..120 step 35) {
            list.add(-13f to z.toFloat())
            list.add(13f to z.toFloat())
        }
        // Vinewood hills palms
        list.add(-50f to -175f)
        list.add(25f to -175f)
        list.add(85f to -175f)
        return list
    }

    private fun buildStreetLights(): List<Pair<Float, Float>> {
        val list = mutableListOf<Pair<Float, Float>>()
        for (z in -135..195 step 38) {
            list.add(-10.5f to z.toFloat())
            list.add(10.5f to z.toFloat())
            list.add(-75.5f to z.toFloat())
            list.add(75.5f to z.toFloat())
        }
        for (x in -150..150 step 40) {
            if (abs(x) > 12) {
                list.add(x.toFloat() to -10.5f)
                list.add(x.toFloat() to 75.5f)
            }
        }
        return list
    }

    fun resolveBuildingCollision(x: Float, y: Float, z: Float, radius: Float): Triple<Float, Float, Boolean> {
        var nx = x
        var nz = z
        var hit = false
        for (b in buildings) {
            // Skip if player is above building roof or below base
            if (y > b.baseY + b.height - 0.5f || y + 1.8f < b.baseY) continue
            val minX = b.x - b.halfW - radius
            val maxX = b.x + b.halfW + radius
            val minZ = b.z - b.halfD - radius
            val maxZ = b.z + b.halfD + radius
            if (nx in minX..maxX && nz in minZ..maxZ) {
                hit = true
                val dLeft = abs(nx - minX)
                val dRight = abs(maxX - nx)
                val dTop = abs(nz - minZ)
                val dBottom = abs(maxZ - nz)
                val minD = min(min(dLeft, dRight), min(dTop, dBottom))
                when (minD) {
                    dLeft -> nx = minX
                    dRight -> nx = maxX
                    dTop -> nz = minZ
                    else -> nz = maxZ
                }
            }
        }
        // World boundary clamp
        nx = nx.coerceIn(-375f, WORLD_HALF - 15f)
        nz = nz.coerceIn(-WORLD_HALF + 20f, WORLD_HALF - 20f)
        return Triple(nx, nz, hit)
    }

    fun distance2D(ax: Float, az: Float, bx: Float, bz: Float): Float {
        val dx = ax - bx
        val dz = az - bz
        return sqrt(dx * dx + dz * dz)
    }
}
