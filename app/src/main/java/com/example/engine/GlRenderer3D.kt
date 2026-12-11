package com.example.engine

import android.graphics.Bitmap
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.data.CharacterPresets
import com.example.data.DistrictId
import com.example.data.ExplosionFx
import com.example.data.FamilyLifeState
import com.example.data.GameSettings
import com.example.data.GirlfriendCatalog
import com.example.data.GraphicsPreset
import com.example.data.NpcPedestrian
import com.example.data.ProjectedTag
import com.example.data.ProjectileEntity
import com.example.data.TireSmokeFx
import com.example.data.VehicleEntity
import com.example.data.VehicleType
import com.example.data.WeaponType
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.IntBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

class GlRenderer3D(
    private val simulation: WorldSimulation,
    private val inputProvider: () -> ControlInput,
    private val onHudSnapshot: (com.example.data.HudSnapshot) -> Unit
) : GLSurfaceView.Renderer {

    @Volatile
    private var pendingSnapCallback: ((Bitmap) -> Unit)? = null

    fun requestSnapCapture(onCaptured: (Bitmap) -> Unit) {
        pendingSnapCallback = onCaptured
    }

    // World shader
    private var program = 0
    private var uMvpLoc = 0
    private var uModelLoc = 0
    private var uColorLoc = 0
    private var uLightDirLoc = 0
    private var uSkyColorLoc = 0
    private var uHorizonColorLoc = 0
    private var uFogColorLoc = 0
    private var uCamPosLoc = 0
    private var uTimeLoc = 0
    private var uNightFactorLoc = 0
    private var uModeLoc = 0
    private var uReflectStrengthLoc = 0
    private var uWetnessLoc = 0
    private var uDrawDistLoc = 0

    // Atmospheric Sky Dome shader
    private var skyProgram = 0
    private var skyCamFwdLoc = 0
    private var skyCamRightLoc = 0
    private var skyCamUpLoc = 0
    private var skyTanHalfFovLoc = 0
    private var skyAspectLoc = 0
    private var skyLightDirLoc = 0
    private var skyTopLoc = 0
    private var skyHorizonLoc = 0
    private var skySunColorLoc = 0
    private var skyTimeLoc = 0
    private var skyNightFactorLoc = 0
    private var skyQualityLoc = 0
    private var skyQuadVbo = 0

    // Post-Process FBO & ACES Filmic Bloom shader
    private var postProgram = 0
    private var postTexLoc = 0
    private var postTexelSizeLoc = 0
    private var postBloomEnabledLoc = 0
    private var fboId = 0
    private var fboColorTexId = 0
    private var fboDepthRboId = 0
    private var fboW = 0
    private var fboH = 0

    private val viewMatrix = FloatArray(16)
    private val projMatrix = FloatArray(16)
    private val viewProjMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var viewportW = 1
    private var viewportH = 1

    private var cubeMesh: MeshBuffer? = null
    private var cylinderMesh: MeshBuffer? = null
    private var rampMesh: MeshBuffer? = null
    private var terrainMesh: MeshBuffer? = null
    private var oceanMesh: MeshBuffer? = null

    private var lastFrameNs = System.nanoTime()
    private var lastHudEmitNs = 0L
    private var fpsWindowStartNs = System.nanoTime()
    private var fpsFrameCount = 0
    private var measuredFps = 60
    private var elapsedTimeSec = 0f

    // Smoothed third-person follow camera & dynamic speed FOV
    private var camX = 0f
    private var camY = 6f
    private var camZ = 32f
    private var currentFov = 58f

    private class MeshBuffer(val vboId: Int, val vertexCount: Int, val hasVertexColor: Boolean)

    private data class Atmosphere(
        val topR: Float, val topG: Float, val topB: Float,
        val horR: Float, val horG: Float, val horB: Float,
        val sunColR: Float, val sunColG: Float, val sunColB: Float,
        val sunDirX: Float, val sunDirY: Float, val sunDirZ: Float,
        val nightFactor: Float
    )

    override fun onSurfaceCreated(unused: GL10?, config: EGLConfig?) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        program = buildShaderProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        uMvpLoc = GLES30.glGetUniformLocation(program, "uMVPMatrix")
        uModelLoc = GLES30.glGetUniformLocation(program, "uModelMatrix")
        uColorLoc = GLES30.glGetUniformLocation(program, "uColor")
        uLightDirLoc = GLES30.glGetUniformLocation(program, "uLightDir")
        uSkyColorLoc = GLES30.glGetUniformLocation(program, "uSkyColor")
        uHorizonColorLoc = GLES30.glGetUniformLocation(program, "uHorizonColor")
        uFogColorLoc = GLES30.glGetUniformLocation(program, "uFogColor")
        uCamPosLoc = GLES30.glGetUniformLocation(program, "uCamPos")
        uTimeLoc = GLES30.glGetUniformLocation(program, "uTime")
        uNightFactorLoc = GLES30.glGetUniformLocation(program, "uNightFactor")
        uModeLoc = GLES30.glGetUniformLocation(program, "uMode")
        uReflectStrengthLoc = GLES30.glGetUniformLocation(program, "uReflectStrength")
        uWetnessLoc = GLES30.glGetUniformLocation(program, "uWetness")
        uDrawDistLoc = GLES30.glGetUniformLocation(program, "uDrawDist")

        skyProgram = buildShaderProgram(SKY_VERTEX_SHADER, SKY_FRAGMENT_SHADER)
        skyCamFwdLoc = GLES30.glGetUniformLocation(skyProgram, "uCamFwd")
        skyCamRightLoc = GLES30.glGetUniformLocation(skyProgram, "uCamRight")
        skyCamUpLoc = GLES30.glGetUniformLocation(skyProgram, "uCamUp")
        skyTanHalfFovLoc = GLES30.glGetUniformLocation(skyProgram, "uTanHalfFov")
        skyAspectLoc = GLES30.glGetUniformLocation(skyProgram, "uAspect")
        skyLightDirLoc = GLES30.glGetUniformLocation(skyProgram, "uLightDir")
        skyTopLoc = GLES30.glGetUniformLocation(skyProgram, "uSkyTop")
        skyHorizonLoc = GLES30.glGetUniformLocation(skyProgram, "uSkyHorizon")
        skySunColorLoc = GLES30.glGetUniformLocation(skyProgram, "uSunColor")
        skyTimeLoc = GLES30.glGetUniformLocation(skyProgram, "uTime")
        skyNightFactorLoc = GLES30.glGetUniformLocation(skyProgram, "uNightFactor")
        skyQualityLoc = GLES30.glGetUniformLocation(skyProgram, "uSkyQuality")
        skyQuadVbo = createSkyQuadVbo()

        postProgram = buildShaderProgram(POST_VERTEX_SHADER, POST_FRAGMENT_SHADER)
        postTexLoc = GLES30.glGetUniformLocation(postProgram, "uSceneTex")
        postTexelSizeLoc = GLES30.glGetUniformLocation(postProgram, "uTexelSize")
        postBloomEnabledLoc = GLES30.glGetUniformLocation(postProgram, "uBloomEnabled")

        fboId = 0
        fboColorTexId = 0
        fboDepthRboId = 0
        fboW = 0
        fboH = 0

        cubeMesh = createCubeMesh()
        cylinderMesh = createCylinderMesh(16)
        rampMesh = createRampMesh()
        terrainMesh = createTerrainMesh()
        oceanMesh = createOceanMesh()

        lastFrameNs = System.nanoTime()
        fpsWindowStartNs = lastFrameNs
        fpsFrameCount = 0
    }

    override fun onSurfaceChanged(unused: GL10?, width: Int, height: Int) {
        viewportW = max(1, width)
        viewportH = max(1, height)
        GLES30.glViewport(0, 0, viewportW, viewportH)
        val aspect = viewportW.toFloat() / viewportH.toFloat()
        Matrix.perspectiveM(projMatrix, 0, currentFov, aspect, 0.5f, 950f)
    }

    override fun onDrawFrame(unused: GL10?) {
        val nowNs = System.nanoTime()
        val dt = ((nowNs - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = nowNs
        elapsedTimeSec += dt

        fpsFrameCount++
        val fpsElapsedNs = nowNs - fpsWindowStartNs
        if (fpsElapsedNs >= 450_000_000L) {
            measuredFps = ((fpsFrameCount * 1_000_000_000.0) / fpsElapsedNs).roundToInt().coerceIn(1, 240)
            fpsFrameCount = 0
            fpsWindowStartNs = nowNs
        }

        simulation.step(dt, inputProvider())

        val px: Float
        val py: Float
        val pz: Float
        val pYaw: Float
        val inCar: Boolean
        val walkPhase: Float
        val camYawOff: Float
        val camPitch: Float
        val tod: Float
        val shakeT: Float
        val flareT: Float
        val fx: Float
        val fz: Float
        val vehiclesCopy: List<VehicleEntity>
        val pedsCopy: List<NpcPedestrian>
        val projectilesCopy: List<ProjectileEntity>
        val explosionsCopy: List<ExplosionFx>
        val smokeCopy: List<TireSmokeFx>
        val remotesCopy: List<com.example.data.RemotePlayerRender>
        val activeMission = simulation.activeMission
        val missionsCopy = simulation.availableMissions
        val charIdx: Int
        val customShirt: Int?
        val customPants: Int?
        val heldWeapon: WeaponType
        val parachuting: Boolean
        val abilityActive: Boolean
        val wpX: Float?
        val wpZ: Float?
        val settings: GameSettings
        val familyStateCopy: FamilyLifeState
        val partnerX: Float
        val partnerY: Float
        val partnerZ: Float
        val partnerYaw: Float
        val partnerWalk: Float
        val childrenCopy: List<NpcPedestrian>

        synchronized(simulation.stateLock) {
            px = simulation.playerX
            py = simulation.playerY
            pz = simulation.playerZ
            pYaw = simulation.playerYaw
            inCar = simulation.playerInVehicleId != null
            walkPhase = simulation.playerWalkPhase
            camYawOff = simulation.cameraYawOffset
            camPitch = simulation.cameraPitch
            tod = simulation.timeOfDay
            shakeT = simulation.cameraShakeTimer
            flareT = simulation.flareTimer
            fx = simulation.flareX
            fz = simulation.flareZ
            charIdx = simulation.activeCharacterIndex
            customShirt = simulation.customShirtRgb
            customPants = simulation.customPantsRgb
            heldWeapon = simulation.activeWeapon
            parachuting = simulation.isParachuting
            abilityActive = simulation.specialAbilityActive
            wpX = simulation.waypointX
            wpZ = simulation.waypointZ
            settings = simulation.settings
            familyStateCopy = simulation.familyState
            partnerX = simulation.partnerCompX
            partnerY = simulation.partnerCompY
            partnerZ = simulation.partnerCompZ
            partnerYaw = simulation.partnerCompYaw
            partnerWalk = simulation.partnerCompWalkPhase
            childrenCopy = simulation.childCompStates.map { it.copy() }
            vehiclesCopy = simulation.vehicles.map { it.copy() }
            pedsCopy = simulation.pedestrians.take(settings.pedCap).map { it.copy() }
            projectilesCopy = simulation.projectiles.map { it.copy() }
            explosionsCopy = simulation.explosions.map { it.copy() }
            smokeCopy = if (settings.fxParticles) simulation.smokeParticles.map { it.copy() } else emptyList()
            remotesCopy = simulation.remotePlayers.toList()
        }

        val targetRenderW = (viewportW * settings.renderScale).roundToInt().coerceIn(320, 2560)
        val targetRenderH = (viewportH * settings.renderScale).roundToInt().coerceIn(180, 1440)
        val usingFbo = ensureOffscreenFbo(targetRenderW, targetRenderH)
        if (usingFbo) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboId)
            GLES30.glViewport(0, 0, fboW, fboH)
        } else {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            GLES30.glViewport(0, 0, viewportW, viewportH)
        }
        val activeW = if (usingFbo) fboW else viewportW
        val activeH = if (usingFbo) fboH else viewportH
        simulation.updateRenderTelemetry(measuredFps, "${activeW}x${activeH}")

        val atmos = computeAtmosphere(tod)
        val playerVehicle = vehiclesCopy.firstOrNull { it.occupiedByPlayer }
        val speedNorm = if (settings.dynamicCameraFx) ((abs(playerVehicle?.speed ?: 0f)) / 65f).coerceIn(0f, 1f) else 0f
        val desiredFov = 58f + speedNorm * 10f
        currentFov += (desiredFov - currentFov) * (dt * 4f).coerceAtMost(1f)
        val aspect = viewportW.toFloat() / viewportH.toFloat()
        val drawDist = settings.drawDistance.coerceIn(180f, 1000f)
        Matrix.perspectiveM(projMatrix, 0, currentFov, aspect, 0.5f, drawDist)

        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        // Smooth 3rd-person chase camera with dynamic impact shake
        val followDist = when {
            playerVehicle?.type?.isHeli == true -> 16.5f
            playerVehicle?.type?.isTank == true -> 14.5f
            inCar -> 11.2f + speedNorm * 1.4f
            else -> 6.6f
        }
        val lookHeight = if (playerVehicle?.type?.isHeli == true) 2.2f else if (inCar) 1.75f else 1.5f
        val orbitYaw = pYaw + camYawOff
        val horizDist = followDist * cos(camPitch)
        val desiredCamX = px - sin(orbitYaw) * horizDist
        val desiredCamZ = pz - cos(orbitYaw) * horizDist
        val groundAtCam = LosSantoshWorld.getTerrainHeight(desiredCamX, desiredCamZ)
        val desiredCamY = max(groundAtCam + 1.35f, py + 1.6f + followDist * sin(camPitch))

        val smooth = (dt * 9.5f).coerceAtMost(1f)
        camX += (desiredCamX - camX) * smooth
        camY += (desiredCamY - camY) * smooth
        camZ += (desiredCamZ - camZ) * smooth

        val shakeAmp = if (settings.dynamicCameraFx && shakeT > 0f) shakeT * 0.85f else 0f
        val renderCamX = camX + sin(elapsedTimeSec * 58f) * shakeAmp
        val renderCamY = camY + cos(elapsedTimeSec * 47f) * shakeAmp * 0.7f
        val renderCamZ = camZ + sin(elapsedTimeSec * 41f) * shakeAmp

        val targetX = px
        val targetY = py + lookHeight
        val targetZ = pz

        Matrix.setLookAtM(
            viewMatrix, 0,
            renderCamX, renderCamY, renderCamZ,
            targetX, targetY, targetZ,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(viewProjMatrix, 0, projMatrix, 0, viewMatrix, 0)

        val skyQuality = when {
            !settings.volumetricSkyEnabled -> 0
            settings.preset.ordinal >= GraphicsPreset.ULTRA.ordinal -> 2
            else -> 1
        }
        // 0. Atmospheric Sky Dome (Sun, Halo, Clouds, Moon & Night Stars)
        drawSkyDome(
            atmos = atmos,
            aspect = aspect,
            camX = renderCamX, camY = renderCamY, camZ = renderCamZ,
            targetX = targetX, targetY = targetY, targetZ = targetZ,
            skyQuality = skyQuality
        )

        // Activate World PBR-inspired Shader with live Graphics Preset uniforms
        GLES30.glUseProgram(program)
        GLES30.glUniform3f(uLightDirLoc, atmos.sunDirX, atmos.sunDirY, atmos.sunDirZ)
        GLES30.glUniform3f(uSkyColorLoc, atmos.topR, atmos.topG, atmos.topB)
        GLES30.glUniform3f(uHorizonColorLoc, atmos.horR, atmos.horG, atmos.horB)
        GLES30.glUniform3f(uFogColorLoc, atmos.horR, atmos.horG, atmos.horB)
        GLES30.glUniform3f(uCamPosLoc, renderCamX, renderCamY, renderCamZ)
        GLES30.glUniform1f(uTimeLoc, elapsedTimeSec)
        GLES30.glUniform1f(uNightFactorLoc, atmos.nightFactor)
        GLES30.glUniform1f(uReflectStrengthLoc, if (settings.reflectionsEnabled) 1f else 0f)
        val wetnessStrength = if (!settings.wetRoadsPuddles) 0f
        else when (settings.preset) {
            GraphicsPreset.LOW -> 0f
            GraphicsPreset.MEDIUM -> 0.25f
            GraphicsPreset.HIGH -> 0.55f
            GraphicsPreset.ULTRA -> 0.80f
            GraphicsPreset.MAX -> 1.0f
        }
        GLES30.glUniform1f(uWetnessLoc, wetnessStrength)
        GLES30.glUniform1f(uDrawDistLoc, drawDist)

        // 1. Procedural Terrain, Sidewalks & Wet-Look Asphalt Grid
        terrainMesh?.let { mesh ->
            Matrix.setIdentityM(modelMatrix, 0)
            drawMesh(mesh, modelMatrix, 1f, 1f, 1f, 1f, mode = 5)
        }

        // 2. Animated Pacific Ocean with Sun Glare & Surf Foam
        oceanMesh?.let { mesh ->
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, -395f, -0.35f, 0f)
            Matrix.scaleM(modelMatrix, 0, 260f, 1f, 880f)
            drawMesh(mesh, modelMatrix, 0.04f, 0.34f, 0.56f, 1f, mode = 3)
        }

        // 3. Stunt Ramps
        rampMesh?.let { ramp ->
            for (r in LosSantoshWorld.ramps) {
                if (LosSantoshWorld.distance2D(renderCamX, renderCamZ, r.x, r.z) > drawDist) continue
                val baseY = LosSantoshWorld.getTerrainHeight(r.x, r.z)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, r.x, baseY, r.z)
                Matrix.rotateM(modelMatrix, 0, (r.yaw * 180f / PI).toFloat(), 0f, 1f, 0f)
                Matrix.scaleM(modelMatrix, 0, r.width, r.height, r.length)
                drawMesh(ramp, modelMatrix, 0.96f, 0.58f, 0.12f, 1f, mode = 0)
            }
        }

        // 4. Glass Skyscrapers, Landmarks & Pier Ferris Wheel (distance-culled per preset)
        for (b in LosSantoshWorld.buildings) {
            if (LosSantoshWorld.distance2D(renderCamX, renderCamZ, b.x, b.z) > drawDist + 40f) continue
            val mesh = if (b.cylindrical) cylinderMesh else cubeMesh
            if (mesh != null) {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, b.x, b.baseY + b.height * 0.5f, b.z)
                Matrix.scaleM(modelMatrix, 0, b.halfW * 2f, b.height, b.halfD * 2f)
                val (cr, cg, cb) = rgbFloats(b.colorRgb)
                drawMesh(mesh, modelMatrix, cr, cg, cb, 1f, mode = if (b.litWindows) 2 else 0)
            }
        }
        if (LosSantoshWorld.distance2D(renderCamX, renderCamZ, -328f, -110f) <= drawDist + 40f) {
            drawFerrisWheel()
        }

        // 5. Giant 3D "LOS SANTOSH" Hillside Sign
        if (LosSantoshWorld.distance2D(renderCamX, renderCamZ, 0f, -252f) <= drawDist + 60f) {
            drawVinewoodSign()
        }

        // 6. Palm Trees & Boulevard Streetlights
        drawPalms(renderCamX, renderCamZ, drawDist)
        drawStreetLights(atmos.nightFactor, renderCamX, renderCamZ, drawDist, settings.preset.ordinal >= GraphicsPreset.MEDIUM.ordinal)

        // 7. 3D Shops, LS Customs Repair Pad + Mission Beacons + Girlfriend Romance Spots + Custom GPS Waypoint
        drawShops()
        drawLsCustomsPad()
        drawMissionBeacons(missionsCopy, activeMission?.mission)
        drawGirlfriendCandidates(familyStateCopy.activeGirlfriendId, familyStateCopy.girlfriendFollowing, renderCamX, renderCamZ, drawDist)
        if (wpX != null && wpZ != null) {
            drawWaypointBeacon(wpX, wpZ)
        }

        // 8. Soft Ground Contact Shadows (toggled by Graphics Preset / Shadows switch)
        if (settings.shadowsEnabled) {
            drawContactShadows(vehiclesCopy, pedsCopy, remotesCopy, inCar, px, pz, renderCamX, renderCamZ, drawDist)
        }

        // 9. Vehicles (Cars, Bikes, Police, Buzzard, Rhino — traffic capped per preset)
        var trafficDrawn = 0
        for (v in vehiclesCopy) {
            if (v.isTraffic) {
                if (trafficDrawn >= settings.trafficCap) continue
                trafficDrawn++
            }
            if (!v.occupiedByPlayer && LosSantoshWorld.distance2D(renderCamX, renderCamZ, v.x, v.z) > drawDist) continue
            drawVehicle(v, atmos.nightFactor, settings.preset.ordinal >= GraphicsPreset.MEDIUM.ordinal)
        }

        // 10. Pedestrians
        for (ped in pedsCopy) {
            if (LosSantoshWorld.distance2D(renderCamX, renderCamZ, ped.x, ped.z) > min(drawDist, 240f)) continue
            drawHumanoid(
                x = ped.x, y = ped.y, z = ped.z, yaw = ped.yaw,
                walkPhase = ped.walkPhase,
                shirtRgb = ped.shirtColor,
                pantsRgb = ped.pantsColor,
                isPlayer = false,
                weapon = WeaponType.FISTS
            )
        }

        // 10B. Active Girlfriend/Wife Companion & Children ("Bachaa") in 3D
        val activePartner = GirlfriendCatalog.byId(familyStateCopy.activeGirlfriendId)
        if (activePartner != null && familyStateCopy.girlfriendFollowing) {
            drawHumanoid(
                x = partnerX, y = partnerY, z = partnerZ, yaw = partnerYaw,
                walkPhase = if (inCar) 0f else partnerWalk,
                shirtRgb = activePartner.outfitRgb,
                pantsRgb = activePartner.accentRgb,
                isPlayer = true,
                weapon = WeaponType.FISTS,
                scale = 0.94f
            )
        }
        if (familyStateCopy.familyStrollActive) {
            for (kid in childrenCopy) {
                drawHumanoid(
                    x = kid.x, y = kid.y, z = kid.z, yaw = kid.yaw,
                    walkPhase = if (inCar) 0f else kid.walkPhase,
                    shirtRgb = kid.shirtColor,
                    pantsRgb = kid.pantsColor,
                    isPlayer = true,
                    weapon = WeaponType.FISTS,
                    scale = 0.58f
                )
            }
        }

        // 11. Local Player (on foot) with GTA Trio Outfit, Held Weapon & Optional 3D Parachute
        if (!inCar) {
            val preset = CharacterPresets.trio[charIdx.coerceIn(0, CharacterPresets.trio.lastIndex)]
            drawHumanoid(
                x = px, y = py, z = pz, yaw = pYaw,
                walkPhase = walkPhase,
                shirtRgb = customShirt ?: preset.shirtRgb,
                pantsRgb = customPants ?: preset.pantsRgb,
                isPlayer = true,
                weapon = heldWeapon
            )
            if (parachuting) {
                drawParachuteCanopy(px, py, pz, pYaw)
            }
        }
        if (abilityActive) {
            cylinderMesh?.let { cyl ->
                val pulse = 1.0f + sin(elapsedTimeSec * 8f) * 0.14f
                GLES30.glDepthMask(false)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, px, py + 0.18f, pz)
                Matrix.scaleM(modelMatrix, 0, (if (inCar) 5.5f else 2.2f) * pulse, 0.12f, (if (inCar) 5.5f else 2.2f) * pulse)
                val (ar, ag, ab) = when (charIdx) {
                    0 -> Triple(0f, 0.90f, 0.80f)
                    1 -> Triple(1f, 0.72f, 0f)
                    else -> Triple(1f, 0.25f, 0.18f)
                }
                drawMesh(cyl, modelMatrix, ar, ag, ab, 0.42f, mode = 6)
                GLES30.glDepthMask(true)
            }
        }

        // 12. Tire Smoke, Crash Fire, Projectiles, Explosions & Action Flare
        drawSmokeParticles(smokeCopy)
        drawProjectilesAndExplosions(projectilesCopy, explosionsCopy)
        if (flareT > 0f) {
            cylinderMesh?.let { cyl ->
                val radius = (0.45f - flareT) * 16f + 1.5f
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, fx, LosSantoshWorld.getTerrainHeight(fx, fz) + 0.8f, fz)
                Matrix.scaleM(modelMatrix, 0, radius, 0.35f, radius)
                drawMesh(cyl, modelMatrix, 1f, 0.4f, 0.08f, 0.8f, mode = 4)
            }
        }

        // 13. Remote Multiplayer Players + Screen Tag Projection
        val projectedTags = mutableListOf<ProjectedTag>()
        for (rp in remotesCopy) {
            if (rp.inVehicle) {
                drawVehicle(
                    VehicleEntity(
                        id = rp.userId,
                        type = rp.vehicleType,
                        x = rp.x, y = rp.y, z = rp.z, yaw = rp.yaw
                    ),
                    atmos.nightFactor,
                    settings.preset.ordinal >= GraphicsPreset.MEDIUM.ordinal
                )
            } else {
                drawHumanoid(
                    x = rp.x, y = rp.y, z = rp.z, yaw = rp.yaw,
                    walkPhase = elapsedTimeSec * 4f,
                    shirtRgb = 0xFFFF2E88.toInt(),
                    pantsRgb = 0xFF1E293B.toInt(),
                    isPlayer = false
                )
            }
            projectToScreen(rp.x, rp.y + if (rp.inVehicle) 2.5f else 2.2f, rp.z)?.let { (sx, sy) ->
                val dist = LosSantoshWorld.distance2D(px, pz, rp.x, rp.z).toInt()
                projectedTags.add(
                    ProjectedTag(
                        userId = rp.userId,
                        displayName = rp.displayName,
                        screenX = sx,
                        screenY = sy,
                        talking = rp.talking,
                        distanceMeters = dist
                    )
                )
            }
        }

        // 13B. Composite Offscreen FBO to Screen with ACES Filmic Tone Mapping & Bloom
        if (usingFbo) {
            drawPostProcessToScreen(settings.bloomTonemap)
        }

        // 14. In-Memory Snapmatic Capture (Zero device storage or mobile data used)
        pendingSnapCallback?.let { cb ->
            pendingSnapCallback = null
            captureGlFrameBitmap(viewportW, viewportH)?.let(cb)
        }

        // Throttle Compose HUD snapshot emission to ~20 Hz
        if (nowNs - lastHudEmitNs > 50_000_000L) {
            lastHudEmitNs = nowNs
            onHudSnapshot(simulation.buildHudSnapshot(projectedTags))
        }
    }

    private fun ensureOffscreenFbo(targetW: Int, targetH: Int): Boolean {
        if (targetW <= 0 || targetH <= 0) return false
        if (fboId != 0 && fboW == targetW && fboH == targetH) return true

        if (fboId != 0) {
            GLES30.glDeleteFramebuffers(1, intArrayOf(fboId), 0)
            fboId = 0
        }
        if (fboColorTexId != 0) {
            GLES30.glDeleteTextures(1, intArrayOf(fboColorTexId), 0)
            fboColorTexId = 0
        }
        if (fboDepthRboId != 0) {
            GLES30.glDeleteRenderbuffers(1, intArrayOf(fboDepthRboId), 0)
            fboDepthRboId = 0
        }

        val texIds = IntArray(1)
        GLES30.glGenTextures(1, texIds, 0)
        fboColorTexId = texIds[0]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, fboColorTexId)
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, targetW, targetH, 0,
            GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)

        val rboIds = IntArray(1)
        GLES30.glGenRenderbuffers(1, rboIds, 0)
        fboDepthRboId = rboIds[0]
        GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, fboDepthRboId)
        GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, GLES30.GL_DEPTH_COMPONENT16, targetW, targetH)
        GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, 0)

        val fboIds = IntArray(1)
        GLES30.glGenFramebuffers(1, fboIds, 0)
        fboId = fboIds[0]
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboId)
        GLES30.glFramebufferTexture2D(
            GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0,
            GLES30.GL_TEXTURE_2D, fboColorTexId, 0
        )
        GLES30.glFramebufferRenderbuffer(
            GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT,
            GLES30.GL_RENDERBUFFER, fboDepthRboId
        )

        val status = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        if (status != GLES30.GL_FRAMEBUFFER_COMPLETE) {
            GLES30.glDeleteFramebuffers(1, intArrayOf(fboId), 0)
            GLES30.glDeleteTextures(1, intArrayOf(fboColorTexId), 0)
            GLES30.glDeleteRenderbuffers(1, intArrayOf(fboDepthRboId), 0)
            fboId = 0; fboColorTexId = 0; fboDepthRboId = 0; fboW = 0; fboH = 0
            return false
        }
        fboW = targetW
        fboH = targetH
        return true
    }

    private fun drawPostProcessToScreen(bloomEnabled: Boolean) {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glViewport(0, 0, viewportW, viewportH)
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glDepthMask(false)

        GLES30.glUseProgram(postProgram)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, fboColorTexId)
        GLES30.glUniform1i(postTexLoc, 0)
        GLES30.glUniform2f(postTexelSizeLoc, 1f / max(1, fboW), 1f / max(1, fboH))
        GLES30.glUniform1i(postBloomEnabledLoc, if (bloomEnabled) 1 else 0)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, skyQuadVbo)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 2 * 4, 0)
        GLES30.glDisableVertexAttribArray(1)
        GLES30.glDisableVertexAttribArray(2)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 6)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)

        GLES30.glDepthMask(true)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
    }

    private fun drawSkyDome(
        atmos: Atmosphere,
        aspect: Float,
        camX: Float, camY: Float, camZ: Float,
        targetX: Float, targetY: Float, targetZ: Float,
        skyQuality: Int
    ) {
        val fx = targetX - camX
        val fy = targetY - camY
        val fz = targetZ - camZ
        val fLen = sqrt(fx * fx + fy * fy + fz * fz).coerceAtLeast(0.001f)
        val fwdX = fx / fLen; val fwdY = fy / fLen; val fwdZ = fz / fLen

        // right = normalize(cross(fwd, up(0,1,0))) = (-fwdZ, 0, fwdX)
        var rx = -fwdZ
        val ry = 0f
        var rz = fwdX
        val rLen = sqrt(rx * rx + rz * rz).coerceAtLeast(0.001f)
        rx /= rLen; rz /= rLen

        // camUp = cross(right, fwd)
        val ux = ry * fwdZ - rz * fwdY
        val uy = rz * fwdX - rx * fwdZ
        val uz = rx * fwdY - ry * fwdX

        val tanHalfFov = tan((currentFov * 0.5f) * PI.toFloat() / 180f)

        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glDepthMask(false)

        GLES30.glUseProgram(skyProgram)
        GLES30.glUniform3f(skyCamFwdLoc, fwdX, fwdY, fwdZ)
        GLES30.glUniform3f(skyCamRightLoc, rx, ry, rz)
        GLES30.glUniform3f(skyCamUpLoc, ux, uy, uz)
        GLES30.glUniform1f(skyTanHalfFovLoc, tanHalfFov)
        GLES30.glUniform1f(skyAspectLoc, aspect)
        GLES30.glUniform3f(skyLightDirLoc, atmos.sunDirX, atmos.sunDirY, atmos.sunDirZ)
        GLES30.glUniform3f(skyTopLoc, atmos.topR, atmos.topG, atmos.topB)
        GLES30.glUniform3f(skyHorizonLoc, atmos.horR, atmos.horG, atmos.horB)
        GLES30.glUniform3f(skySunColorLoc, atmos.sunColR, atmos.sunColG, atmos.sunColB)
        GLES30.glUniform1f(skyTimeLoc, elapsedTimeSec)
        GLES30.glUniform1f(skyNightFactorLoc, atmos.nightFactor)
        GLES30.glUniform1i(skyQualityLoc, skyQuality)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, skyQuadVbo)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 2 * 4, 0)
        GLES30.glDisableVertexAttribArray(1)
        GLES30.glDisableVertexAttribArray(2)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 6)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)

        GLES30.glDepthMask(true)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
    }

    private fun drawContactShadows(
        vehicles: List<VehicleEntity>,
        peds: List<NpcPedestrian>,
        remotes: List<com.example.data.RemotePlayerRender>,
        inCar: Boolean,
        px: Float,
        pz: Float,
        camX: Float,
        camZ: Float,
        drawDist: Float
    ) {
        val cyl = cylinderMesh ?: return
        val shadowDist = min(drawDist, 230f)
        GLES30.glDepthMask(false)
        for (v in vehicles) {
            if (!v.occupiedByPlayer && LosSantoshWorld.distance2D(camX, camZ, v.x, v.z) > shadowDist) continue
            val gy = LosSantoshWorld.getGroundHeightWithRamps(v.x, v.z) + 0.05f
            val hAbove = max(0f, v.y - gy)
            val shadowAlpha = (0.48f - hAbove * 0.008f).coerceIn(0.12f, 0.48f)
            val radX = when {
                v.type.isHeli -> 3.6f
                v.type.isTank -> 3.2f
                v.type.isBike -> 1.1f
                else -> 2.35f
            }
            val radZ = when {
                v.type.isHeli -> 5.4f
                v.type.isTank -> 5.6f
                v.type.isBike -> 2.4f
                else -> 4.6f
            }
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, v.x, gy, v.z)
            Matrix.rotateM(modelMatrix, 0, (v.yaw * 180f / PI).toFloat(), 0f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, radX, 0.04f, radZ)
            drawMesh(cyl, modelMatrix, 0.02f, 0.03f, 0.05f, shadowAlpha, mode = 6)
        }
        for (ped in peds) {
            if (LosSantoshWorld.distance2D(camX, camZ, ped.x, ped.z) > min(shadowDist, 160f)) continue
            val gy = LosSantoshWorld.getTerrainHeight(ped.x, ped.z) + 0.04f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, ped.x, gy, ped.z)
            Matrix.scaleM(modelMatrix, 0, 0.9f, 0.03f, 0.9f)
            drawMesh(cyl, modelMatrix, 0.02f, 0.03f, 0.05f, 0.36f, mode = 6)
        }
        if (!inCar) {
            val gy = LosSantoshWorld.getGroundHeightWithRamps(px, pz) + 0.05f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, px, gy, pz)
            Matrix.scaleM(modelMatrix, 0, 1.0f, 0.03f, 1.0f)
            drawMesh(cyl, modelMatrix, 0.02f, 0.03f, 0.05f, 0.42f, mode = 6)
        }
        for (rp in remotes) {
            val gy = LosSantoshWorld.getTerrainHeight(rp.x, rp.z) + 0.04f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, rp.x, gy, rp.z)
            Matrix.scaleM(modelMatrix, 0, if (rp.inVehicle) 2.2f else 0.9f, 0.03f, if (rp.inVehicle) 4.4f else 0.9f)
            drawMesh(cyl, modelMatrix, 0.02f, 0.03f, 0.05f, 0.35f, mode = 6)
        }
        GLES30.glDepthMask(true)
    }

    private fun drawStreetLights(
        nightFactor: Float,
        camX: Float,
        camZ: Float,
        drawDist: Float,
        poolsEnabled: Boolean
    ) {
        val cyl = cylinderMesh ?: return
        val cube = cubeMesh ?: return
        val maxLightDist = min(drawDist, 340f)
        val glowStrength = 0.45f + nightFactor * 0.55f
        for ((lx, lz) in LosSantoshWorld.streetLights) {
            if (LosSantoshWorld.distance2D(camX, camZ, lx, lz) > maxLightDist) continue
            val by = LosSantoshWorld.getTerrainHeight(lx, lz)
            // Metallic pole
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, lx, by + 3.4f, lz)
            Matrix.scaleM(modelMatrix, 0, 0.24f, 6.8f, 0.24f)
            drawMesh(cyl, modelMatrix, 0.25f, 0.29f, 0.36f, 1f, mode = 1)

            // Lamp fixture arm + warm street bulb
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, lx, by + 6.75f, lz)
            Matrix.scaleM(modelMatrix, 0, 0.95f, 0.22f, 0.55f)
            drawMesh(cube, modelMatrix, 1f * glowStrength, 0.84f * glowStrength, 0.45f * glowStrength, 1f, mode = if (nightFactor > 0.25f) 4 else 0)

            // Soft ground light pool at dusk/night
            if (poolsEnabled && nightFactor > 0.25f) {
                GLES30.glDepthMask(false)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, lx, by + 0.06f, lz)
                Matrix.scaleM(modelMatrix, 0, 9.5f, 0.04f, 9.5f)
                drawMesh(cyl, modelMatrix, 1f, 0.78f, 0.38f, 0.16f * nightFactor, mode = 6)
                GLES30.glDepthMask(true)
            }
        }
    }

    private fun drawSmokeParticles(particles: List<TireSmokeFx>) {
        val cyl = cylinderMesh ?: return
        if (particles.isEmpty()) return
        GLES30.glDepthMask(false)
        for (p in particles) {
            val t = (p.ageSec / p.maxAgeSec).coerceIn(0f, 1f)
            val rad = if (p.isFire) 0.7f + t * 2.4f else 0.55f + t * 2.1f
            val alpha = (1f - t) * (if (p.isFire) 0.65f else 0.38f)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, p.x, p.y, p.z)
            Matrix.scaleM(modelMatrix, 0, rad, rad * 0.75f, rad)
            if (p.isFire) {
                drawMesh(cyl, modelMatrix, 1f, 0.48f * (1f - t * 0.6f), 0.10f, alpha, mode = 6)
            } else {
                drawMesh(cyl, modelMatrix, 0.82f, 0.84f, 0.88f, alpha, mode = 6)
            }
        }
        GLES30.glDepthMask(true)
    }

    private fun captureGlFrameBitmap(width: Int, height: Int): Bitmap? {
        if (width <= 2 || height <= 2) return null
        return try {
            val pixelCount = width * height
            val raw = IntArray(pixelCount)
            val flipped = IntArray(pixelCount)
            val buf = IntBuffer.wrap(raw)
            buf.position(0)
            GLES30.glFinish()
            GLES30.glReadPixels(0, 0, width, height, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, buf)
            for (y in 0 until height) {
                val srcRow = y * width
                val dstRow = (height - y - 1) * width
                for (x in 0 until width) {
                    val abgr = raw[srcRow + x]
                    val r = abgr and 0xFF
                    val g = (abgr shr 8) and 0xFF
                    val b = (abgr shr 16) and 0xFF
                    flipped[dstRow + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
            val full = Bitmap.createBitmap(flipped, width, height, Bitmap.Config.ARGB_8888)
            val targetW = 480
            val targetH = ((480f * height) / width).toInt().coerceIn(220, 480)
            val scaled = Bitmap.createScaledBitmap(full, targetW, targetH, true)
            if (scaled !== full) full.recycle()
            scaled
        } catch (_: Throwable) {
            null
        }
    }

    private fun projectToScreen(wx: Float, wy: Float, wz: Float): Pair<Float, Float>? {
        val worldVec = floatArrayOf(wx, wy, wz, 1f)
        val clipVec = FloatArray(4)
        Matrix.multiplyMV(clipVec, 0, viewProjMatrix, 0, worldVec, 0)
        if (clipVec[3] <= 0.1f) return null
        val ndcX = clipVec[0] / clipVec[3]
        val ndcY = clipVec[1] / clipVec[3]
        if (ndcX < -1.1f || ndcX > 1.1f || ndcY < -1.1f || ndcY > 1.1f) return null
        val sx = (ndcX * 0.5f + 0.5f) * viewportW
        val sy = (1f - (ndcY * 0.5f + 0.5f)) * viewportH
        return sx to sy
    }

    private fun drawVehicle(v: VehicleEntity, nightFactor: Float, headlightPoolsEnabled: Boolean) {
        val cube = cubeMesh ?: return
        val cyl = cylinderMesh ?: return
        val (r, g, b) = rgbFloats(v.customColorRgb ?: v.type.colorRgb)
        val (ar, ag, ab) = rgbFloats(v.type.accentRgb)

        val baseMat = FloatArray(16)
        Matrix.setIdentityM(baseMat, 0)
        Matrix.translateM(baseMat, 0, v.x, v.y, v.z)
        Matrix.rotateM(baseMat, 0, (v.yaw * 180f / PI).toFloat(), 0f, 1f, 0f)
        Matrix.rotateM(baseMat, 0, (v.pitch * 180f / PI).toFloat(), 1f, 0f, 0f)
        Matrix.rotateM(baseMat, 0, (v.roll * 180f / PI).toFloat(), 0f, 0f, 1f)

        if (v.type.isHeli) {
            drawTransformed(cube, baseMat, 0f, 1.35f, 0.4f, 1.8f, 1.25f, 3.8f, r, g, b, mode = 1)
            drawTransformed(cube, baseMat, 0f, 1.55f, 1.75f, 1.45f, 0.85f, 1.4f, 0.12f, 0.72f, 0.86f, mode = 1)
            drawTransformed(cube, baseMat, 0f, 1.55f, -3.1f, 0.52f, 0.52f, 4.2f, r, g, b, mode = 1)
            drawTransformed(cube, baseMat, 0f, 2.05f, -5.0f, 0.25f, 1.15f, 0.9f, ar, ag, ab, mode = 1)
            drawTransformed(cube, baseMat, -1.0f, 0.16f, 0.2f, 0.16f, 0.14f, 3.8f, 0.25f, 0.28f, 0.32f, mode = 0)
            drawTransformed(cube, baseMat, 1.0f, 0.16f, 0.2f, 0.16f, 0.14f, 3.8f, 0.25f, 0.28f, 0.32f, mode = 0)
            drawTransformed(cube, baseMat, -1.35f, 1.05f, 0.6f, 0.55f, 0.4f, 1.5f, ar, ag, ab, mode = 1)
            drawTransformed(cube, baseMat, 1.35f, 1.05f, 0.6f, 0.55f, 0.4f, 1.5f, ar, ag, ab, mode = 1)
            drawTransformed(cyl, baseMat, 0f, 2.35f, 0.2f, 0.34f, 0.8f, 0.34f, 0.2f, 0.22f, 0.25f, mode = 0)
            val rotorDeg = (v.wheelSpin * 65f) % 360f
            drawTransformed(cube, baseMat, 0f, 2.75f, 0.2f, 7.6f, 0.08f, 0.38f, 0.08f, 0.10f, 0.14f, rotY = rotorDeg, mode = 1)
            drawTransformed(cube, baseMat, 0f, 2.75f, 0.2f, 0.38f, 0.08f, 7.6f, 0.08f, 0.10f, 0.14f, rotY = rotorDeg, mode = 1)
            drawTransformed(cube, baseMat, 0.24f, 2.25f, -5.0f, 0.08f, 1.55f, 0.22f, ar, ag, ab, rotX = rotorDeg, mode = 4)
            return
        }

        if (v.type.isTank) {
            drawTransformed(cube, baseMat, -1.38f, 0.62f, 0f, 0.72f, 1.05f, 5.4f, 0.12f, 0.13f, 0.14f, mode = 0)
            drawTransformed(cube, baseMat, 1.38f, 0.62f, 0f, 0.72f, 1.05f, 5.4f, 0.12f, 0.13f, 0.14f, mode = 0)
            drawTransformed(cube, baseMat, 0f, 1.05f, 0f, 2.5f, 1.15f, 4.9f, r, g, b, mode = 0)
            drawTransformed(cyl, baseMat, 0f, 1.95f, -0.2f, 2.1f, 0.85f, 2.2f, r * 0.9f, g * 0.9f, b * 0.9f, mode = 0)
            drawTransformed(cube, baseMat, 0f, 2.02f, 2.4f, 0.28f, 0.28f, 3.9f, ar, ag, ab, mode = 1)
            return
        }

        if (v.type.isBike) {
            drawTransformed(cube, baseMat, 0f, 0.72f, 0f, 0.65f, 0.52f, 2.2f, r, g, b, mode = 1)
            drawTransformed(cube, baseMat, 0f, 1.05f, 0.55f, 0.52f, 0.35f, 0.6f, ar, ag, ab, mode = 1)
            drawTransformed(cyl, baseMat, 0f, 0.42f, 0.85f, 0.25f, 0.84f, 0.84f, 0.1f, 0.1f, 0.12f, rotZ = 90f, mode = 0)
            drawTransformed(cyl, baseMat, 0f, 0.42f, 0.85f, 0.28f, 0.50f, 0.50f, 0.78f, 0.82f, 0.86f, rotZ = 90f, mode = 1)
            drawTransformed(cyl, baseMat, 0f, 0.42f, -0.85f, 0.28f, 0.84f, 0.84f, 0.1f, 0.1f, 0.12f, rotZ = 90f, mode = 0)
            drawTransformed(cyl, baseMat, 0f, 0.42f, -0.85f, 0.30f, 0.50f, 0.50f, 0.78f, 0.82f, 0.86f, rotZ = 90f, mode = 1)
            drawTransformed(cube, baseMat, 0f, 0.85f, 1.12f, 0.35f, 0.18f, 0.1f, 1f, 0.96f, 0.75f, mode = 4)
            drawTransformed(cube, baseMat, 0f, 0.85f, -1.12f, 0.3f, 0.14f, 0.1f, 1f, 0.1f, 0.15f, mode = 4)
            return
        }

        val bodyH = if (v.type.isTruck) 0.88f else 0.62f
        val bodyY = if (v.type.isTruck) 0.92f else 0.68f
        val length = if (v.type.isTruck) 4.6f else 4.3f
        val width = if (v.type.isTruck) 2.1f else 1.92f

        // Lower front aerodynamic splitter & rear bumper
        drawTransformed(cube, baseMat, 0f, bodyY - bodyH * 0.42f, length * 0.49f, width * 0.95f, 0.14f, 0.25f, 0.08f, 0.10f, 0.14f, mode = 1)
        // Main painted metallic chassis
        drawTransformed(cube, baseMat, 0f, bodyY, 0f, width, bodyH, length, r, g, b, mode = 1)

        // Tinted Windshield & Gloss Cabin
        val cabColorR = if (v.type.isPolice) ar else 0.09f
        val cabColorG = if (v.type.isPolice) ag else 0.15f
        val cabColorB = if (v.type.isPolice) ab else 0.24f
        drawTransformed(
            cube, baseMat,
            0f, bodyY + bodyH * 0.65f, -0.15f,
            width * 0.82f, 0.56f, length * 0.48f,
            cabColorR, cabColorG, cabColorB,
            mode = 1
        )

        // Side mirrors + twin chrome exhaust tips
        drawTransformed(cube, baseMat, -width * 0.53f, bodyY + 0.35f, 0.65f, 0.22f, 0.12f, 0.18f, r, g, b, mode = 1)
        drawTransformed(cube, baseMat, width * 0.53f, bodyY + 0.35f, 0.65f, 0.22f, 0.12f, 0.18f, r, g, b, mode = 1)
        drawTransformed(cyl, baseMat, -width * 0.28f, bodyY - 0.22f, -length * 0.51f, 0.16f, 0.22f, 0.16f, 0.82f, 0.85f, 0.90f, rotX = 90f, mode = 1)
        drawTransformed(cyl, baseMat, width * 0.28f, bodyY - 0.22f, -length * 0.51f, 0.16f, 0.22f, 0.16f, 0.82f, 0.85f, 0.90f, rotX = 90f, mode = 1)

        if (v.type == VehicleType.BANSHEE) {
            drawTransformed(cube, baseMat, 0f, bodyY + 0.58f, -length * 0.46f, width * 0.9f, 0.10f, 0.35f, ar, ag, ab, mode = 1)
        }

        if (v.type.isPolice) {
            val flashPhase = ((elapsedTimeSec * 7f).toInt() % 2 == 0)
            val lR = if (flashPhase) 1f else 0.1f
            val lB = if (flashPhase) 0.15f else 1f
            val rR = if (!flashPhase) 1f else 0.1f
            val rB = if (!flashPhase) 0.15f else 1f
            drawTransformed(cube, baseMat, -0.35f, bodyY + bodyH + 0.34f, -0.1f, 0.5f, 0.18f, 0.28f, lR, 0.1f, lB, mode = 4)
            drawTransformed(cube, baseMat, 0.35f, bodyY + bodyH + 0.34f, -0.1f, 0.5f, 0.18f, 0.28f, rR, 0.1f, rB, mode = 4)
        }

        // Headlights & Dynamic Braking Taillights
        val brakingGlow = if (abs(v.driftIntensity) > 0.15f || v.speed < -0.3f) 1.35f else 0.95f
        drawTransformed(cube, baseMat, -width * 0.33f, bodyY, length * 0.5f + 0.03f, 0.38f, 0.18f, 0.08f, 1f, 0.96f, 0.78f, mode = 4)
        drawTransformed(cube, baseMat, width * 0.33f, bodyY, length * 0.5f + 0.03f, 0.38f, 0.18f, 0.08f, 1f, 0.96f, 0.78f, mode = 4)
        drawTransformed(cube, baseMat, -width * 0.33f, bodyY + 0.05f, -length * 0.5f - 0.03f, 0.42f, 0.16f, 0.08f, 1f * brakingGlow, 0.12f, 0.18f, mode = 4)
        drawTransformed(cube, baseMat, width * 0.33f, bodyY + 0.05f, -length * 0.5f - 0.03f, 0.42f, 0.16f, 0.08f, 1f * brakingGlow, 0.12f, 0.18f, mode = 4)

        // Night Headlight Road Pool
        if (headlightPoolsEnabled && nightFactor > 0.3f) {
            GLES30.glDepthMask(false)
            drawTransformed(cyl, baseMat, 0f, 0.08f, length * 1.15f, 3.2f, 0.04f, 6.2f, 1f, 0.95f, 0.75f, mode = 6)
            GLES30.glDepthMask(true)
        }

        // 4 Wheels with metallic alloy hubs
        val wheelR = if (v.type.isTruck) 1.0f else 0.76f
        val wx = width * 0.48f
        val wzFront = length * 0.32f
        val wzRear = -length * 0.32f
        val steerDeg = (v.steerAngle * 180f / PI).toFloat()
        val spinDeg = (v.wheelSpin * 57.3f) % 360f
        drawWheel(cyl, baseMat, -wx, wheelR * 0.48f, wzFront, wheelR, steerDeg, spinDeg)
        drawWheel(cyl, baseMat, wx, wheelR * 0.48f, wzFront, wheelR, steerDeg, spinDeg)
        drawWheel(cyl, baseMat, -wx, wheelR * 0.48f, wzRear, wheelR, 0f, spinDeg)
        drawWheel(cyl, baseMat, wx, wheelR * 0.48f, wzRear, wheelR, 0f, spinDeg)
    }

    private fun drawWheel(
        cyl: MeshBuffer,
        parent: FloatArray,
        tx: Float, ty: Float, tz: Float,
        wheelR: Float,
        steerDeg: Float,
        spinDeg: Float
    ) {
        drawTransformed(cyl, parent, tx, ty, tz, 0.32f, wheelR, wheelR, 0.10f, 0.11f, 0.13f, rotY = steerDeg, rotX = spinDeg, rotZ = 90f, mode = 0)
        drawTransformed(cyl, parent, tx + (if (tx > 0) 0.02f else -0.02f), ty, tz, 0.33f, wheelR * 0.58f, wheelR * 0.58f, 0.78f, 0.82f, 0.88f, rotY = steerDeg, rotZ = 90f, mode = 1)
    }

    private fun drawHumanoid(
        x: Float,
        y: Float,
        z: Float,
        yaw: Float,
        walkPhase: Float,
        shirtRgb: Int,
        pantsRgb: Int,
        isPlayer: Boolean,
        weapon: WeaponType = WeaponType.FISTS,
        scale: Float = 1.0f
    ) {
        val cube = cubeMesh ?: return
        val cyl = cylinderMesh ?: return
        val (sr, sg, sb) = rgbFloats(shirtRgb)
        val (pr, pg, pb) = rgbFloats(pantsRgb)

        val baseMat = FloatArray(16)
        Matrix.setIdentityM(baseMat, 0)
        Matrix.translateM(baseMat, 0, x, y, z)
        Matrix.rotateM(baseMat, 0, (yaw * 180f / PI).toFloat(), 0f, 1f, 0f)
        if (scale != 1.0f) {
            Matrix.scaleM(baseMat, 0, scale, scale, scale)
        }

        val swing = sin(walkPhase) * 28f

        // Shoes + Legs
        drawTransformed(cube, baseMat, -0.15f, 0.42f, 0f, 0.22f, 0.80f, 0.24f, pr, pg, pb, rotX = swing, mode = 0)
        drawTransformed(cube, baseMat, 0.15f, 0.42f, 0f, 0.22f, 0.80f, 0.24f, pr, pg, pb, rotX = -swing, mode = 0)
        drawTransformed(cube, baseMat, -0.15f, 0.08f, 0.05f, 0.23f, 0.14f, 0.32f, 0.92f, 0.94f, 0.96f, rotX = swing, mode = 0)
        drawTransformed(cube, baseMat, 0.15f, 0.08f, 0.05f, 0.23f, 0.14f, 0.32f, 0.92f, 0.94f, 0.96f, rotX = -swing, mode = 0)

        // Torso / Jacket
        drawTransformed(cube, baseMat, 0f, 1.12f, 0f, 0.52f, 0.68f, 0.28f, sr, sg, sb, mode = if (isPlayer) 1 else 0)

        // Arms
        drawTransformed(cube, baseMat, -0.35f, 1.12f, 0f, 0.16f, 0.60f, 0.18f, sr * 0.85f, sg * 0.85f, sb * 0.85f, rotX = -swing * 0.8f, mode = 0)
        drawTransformed(cube, baseMat, 0.35f, 1.12f, 0f, 0.16f, 0.60f, 0.18f, sr * 0.85f, sg * 0.85f, sb * 0.85f, rotX = swing * 0.8f, mode = 0)

        // Held Weapon
        if (weapon != WeaponType.FISTS) {
            val wLen = when (weapon) {
                WeaponType.RPG -> 1.15f
                WeaponType.CARBINE -> 0.85f
                else -> 0.40f
            }
            val wr = if (weapon == WeaponType.RPG) 0.24f else 0.14f
            drawTransformed(cube, baseMat, 0.38f, 1.15f, 0.38f, 0.12f, 0.14f, wLen, wr, 0.26f, 0.22f, mode = 1)
        }

        // Head + Hair + Shades Visor
        drawTransformed(cyl, baseMat, 0f, 1.66f, 0f, 0.34f, 0.36f, 0.34f, 0.88f, 0.68f, 0.54f, mode = 0)
        drawTransformed(cyl, baseMat, 0f, 1.82f, -0.02f, 0.35f, 0.12f, 0.35f, 0.12f, 0.10f, 0.09f, mode = 0)
        drawTransformed(cube, baseMat, 0f, 1.70f, 0.16f, 0.28f, 0.08f, 0.08f, 0.06f, 0.08f, 0.12f, mode = 1)
    }

    private fun drawShops() {
        val cyl = cylinderMesh ?: return
        val cube = cubeMesh ?: return
        val pulse = 0.88f + sin(elapsedTimeSec * 3.5f) * 0.12f
        for (shop in LosSantoshWorld.shops) {
            val py = LosSantoshWorld.getTerrainHeight(shop.x, shop.z)
            val (sr, sg, sb) = rgbFloats(shop.type.markerColorRgb)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, shop.x, py + 0.18f, shop.z)
            Matrix.scaleM(modelMatrix, 0, 7.5f * pulse, 0.25f, 7.5f * pulse)
            drawMesh(cyl, modelMatrix, sr, sg, sb, 1f, mode = 4)

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, shop.x, py + 2.4f, shop.z - 5.2f)
            Matrix.scaleM(modelMatrix, 0, 7.8f, 4.8f, 2.2f)
            drawMesh(cube, modelMatrix, sr * 0.35f, sg * 0.35f, sb * 0.35f, 1f, mode = 2)

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, shop.x, py + 5.2f, shop.z - 4.8f)
            Matrix.scaleM(modelMatrix, 0, 6.4f, 0.85f, 0.6f)
            drawMesh(cube, modelMatrix, sr, sg, sb, 1f, mode = 4)
        }
    }

    private fun drawGirlfriendCandidates(
        activeId: String?,
        following: Boolean,
        camX: Float,
        camZ: Float,
        drawDist: Float
    ) {
        val cyl = cylinderMesh ?: return
        val pulse = 0.85f + sin(elapsedTimeSec * 4.2f) * 0.15f
        for (gf in GirlfriendCatalog.candidates) {
            if (gf.id == activeId && following) continue
            if (LosSantoshWorld.distance2D(camX, camZ, gf.x, gf.z) > drawDist) continue
            val gy = LosSantoshWorld.getGroundHeightWithRamps(gf.x, gf.z)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, gf.x, gy + 0.14f, gf.z)
            Matrix.scaleM(modelMatrix, 0, 4.2f * pulse, 0.18f, 4.2f * pulse)
            drawMesh(cyl, modelMatrix, 1f, 0.18f, 0.58f, 1f, mode = 4)

            GLES30.glDepthMask(false)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, gf.x, gy + 5.5f, gf.z)
            Matrix.scaleM(modelMatrix, 0, 0.7f * pulse, 11f, 0.7f * pulse)
            drawMesh(cyl, modelMatrix, 1f, 0.28f, 0.65f, 0.45f, mode = 6)
            GLES30.glDepthMask(true)

            drawHumanoid(
                x = gf.x, y = gy, z = gf.z,
                yaw = sin(elapsedTimeSec * 0.8f + gf.x) * 0.4f,
                walkPhase = 0f,
                shirtRgb = gf.outfitRgb,
                pantsRgb = gf.accentRgb,
                isPlayer = true,
                weapon = WeaponType.FISTS,
                scale = 0.94f
            )
        }
    }

    private fun drawProjectilesAndExplosions(
        projectiles: List<ProjectileEntity>,
        explosions: List<ExplosionFx>
    ) {
        val cyl = cylinderMesh ?: return
        val cube = cubeMesh ?: return
        for (p in projectiles) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, p.x, p.y, p.z)
            if (p.isRocket) {
                Matrix.scaleM(modelMatrix, 0, 0.45f, 0.45f, 1.35f)
                drawMesh(cube, modelMatrix, 1f, 0.48f, 0.08f, 1f, mode = 4)
            } else {
                Matrix.scaleM(modelMatrix, 0, 0.2f, 0.2f, 0.7f)
                drawMesh(cube, modelMatrix, 1f, 0.92f, 0.35f, 1f, mode = 4)
            }
        }
        GLES30.glDepthMask(false)
        for (e in explosions) {
            val t = (e.ageSec / e.maxAgeSec).coerceIn(0f, 1f)
            val rad = 1.5f + t * 14f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, e.x, e.y + 0.5f, e.z)
            Matrix.scaleM(modelMatrix, 0, rad, rad * 0.85f, rad)
            drawMesh(cyl, modelMatrix, 1f, 0.42f * (1f - t * 0.6f), 0.06f, 1f - t * 0.7f, mode = 6)
        }
        GLES30.glDepthMask(true)
    }

    private fun drawPalms(camX: Float, camZ: Float, drawDist: Float) {
        val cyl = cylinderMesh ?: return
        val cube = cubeMesh ?: return
        val maxPalmDist = min(drawDist, 380f)
        for ((px, pz) in LosSantoshWorld.palmTrees) {
            if (LosSantoshWorld.distance2D(camX, camZ, px, pz) > maxPalmDist) continue
            val baseY = LosSantoshWorld.getTerrainHeight(px, pz)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, px, baseY + 4.5f, pz)
            Matrix.scaleM(modelMatrix, 0, 0.55f, 9f, 0.55f)
            drawMesh(cyl, modelMatrix, 0.46f, 0.31f, 0.19f, 1f, mode = 0)

            for (angle in floatArrayOf(0f, 60f, 120f)) {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, px, baseY + 9.2f, pz)
                Matrix.rotateM(modelMatrix, 0, angle + sin(elapsedTimeSec * 1.4f + px) * 2.5f, 0f, 1f, 0f)
                Matrix.scaleM(modelMatrix, 0, 4.6f, 0.30f, 1.15f)
                drawMesh(cube, modelMatrix, 0.12f, 0.54f, 0.22f, 1f, mode = 0)
            }
        }
    }

    private fun drawVinewoodSign() {
        val cube = cubeMesh ?: return
        for ((lx, lz, _) in LosSantoshWorld.hillsideSignLetters) {
            val baseY = LosSantoshWorld.getTerrainHeight(lx, lz)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, lx, baseY + 4f, lz)
            Matrix.scaleM(modelMatrix, 0, 0.7f, 8f, 0.7f)
            drawMesh(cube, modelMatrix, 0.25f, 0.28f, 0.34f, 1f, mode = 0)

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, lx, baseY + 11f, lz)
            Matrix.scaleM(modelMatrix, 0, 5.5f, 9.5f, 1.4f)
            drawMesh(cube, modelMatrix, 0.98f, 0.98f, 1f, 1f, mode = 4)
        }
    }

    private fun drawFerrisWheel() {
        val cube = cubeMesh ?: return
        val cx = -328f
        val cy = 22f
        val cz = -110f
        val radius = 14f
        val spin = elapsedTimeSec * 0.45f
        for (i in 0 until 8) {
            val ang = spin + i * (PI.toFloat() / 4f)
            val gx = cx
            val gy = cy + sin(ang) * radius
            val gz = cz + cos(ang) * radius
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, gx, gy, gz)
            Matrix.scaleM(modelMatrix, 0, 2.2f, 2.2f, 2.2f)
            val isAlt = i % 2 == 0
            drawMesh(
                cube, modelMatrix,
                if (isAlt) 1f else 0f,
                if (isAlt) 0.2f else 0.9f,
                if (isAlt) 0.55f else 0.8f,
                1f, mode = 4
            )
        }
    }

    private fun drawLsCustomsPad() {
        val cyl = cylinderMesh ?: return
        val (px, pz) = LosSantoshWorld.lsCustomsPos
        val py = LosSantoshWorld.getTerrainHeight(px, pz)
        val pulse = 1f + sin(elapsedTimeSec * 4f) * 0.08f
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, px, py + 0.15f, pz)
        Matrix.scaleM(modelMatrix, 0, 12f * pulse, 0.25f, 12f * pulse)
        drawMesh(cyl, modelMatrix, 0.13f, 0.85f, 0.45f, 1f, mode = 4)
    }

    private fun drawMissionBeacons(
        missions: List<com.example.data.CustomMission>,
        active: com.example.data.CustomMission?
    ) {
        val cyl = cylinderMesh ?: return
        val pulse = 0.85f + sin(elapsedTimeSec * 4f) * 0.15f
        if (active != null) {
            val tx = active.targetX.toFloat()
            val tz = active.targetZ.toFloat()
            val ty = LosSantoshWorld.getTerrainHeight(tx, tz)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, tx, ty + 18f, tz)
            Matrix.scaleM(modelMatrix, 0, 4.2f * pulse, 36f, 4.2f * pulse)
            drawMesh(cyl, modelMatrix, 1f, 0.72f, 0.05f, 1f, mode = 4)
        } else {
            for (m in missions.take(8)) {
                val bx = m.startX.toFloat()
                val bz = m.startZ.toFloat()
                val by = LosSantoshWorld.getTerrainHeight(bx, bz)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, bx, by + 6f, bz)
                Matrix.scaleM(modelMatrix, 0, 2.2f * pulse, 12f, 2.2f * pulse)
                val isAi = m.aiGenerated
                drawMesh(
                    cyl, modelMatrix,
                    if (isAi) 1f else 0f,
                    if (isAi) 0.18f else 0.90f,
                    if (isAi) 0.55f else 0.80f,
                    1f, mode = 4
                )
            }
        }
    }

    private fun drawWaypointBeacon(wx: Float, wz: Float) {
        val cyl = cylinderMesh ?: return
        val wy = LosSantoshWorld.getTerrainHeight(wx, wz)
        val pulse = 0.85f + sin(elapsedTimeSec * 5f) * 0.18f
        GLES30.glDepthMask(false)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, wx, wy + 26f, wz)
        Matrix.scaleM(modelMatrix, 0, 2.8f * pulse, 52f, 2.8f * pulse)
        drawMesh(cyl, modelMatrix, 1f, 0.18f, 0.65f, 0.45f, mode = 6)
        GLES30.glDepthMask(true)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, wx, wy + 0.2f, wz)
        Matrix.scaleM(modelMatrix, 0, 7.5f * pulse, 0.25f, 7.5f * pulse)
        drawMesh(cyl, modelMatrix, 1f, 0.18f, 0.65f, 1f, mode = 4)
    }

    private fun drawParachuteCanopy(px: Float, py: Float, pz: Float, yaw: Float) {
        val cube = cubeMesh ?: return
        val baseMat = FloatArray(16)
        Matrix.setIdentityM(baseMat, 0)
        Matrix.translateM(baseMat, 0, px, py + 1.5f, pz)
        Matrix.rotateM(baseMat, 0, (yaw * 180f / PI).toFloat(), 0f, 1f, 0f)

        // Four harness suspension cords
        drawTransformed(cube, baseMat, -0.7f, 1.35f, -0.35f, 0.05f, 2.5f, 0.05f, 0.85f, 0.88f, 0.92f, rotZ = -18f, mode = 0)
        drawTransformed(cube, baseMat, 0.7f, 1.35f, -0.35f, 0.05f, 2.5f, 0.05f, 0.85f, 0.88f, 0.92f, rotZ = 18f, mode = 0)
        drawTransformed(cube, baseMat, -0.7f, 1.35f, 0.35f, 0.05f, 2.5f, 0.05f, 0.85f, 0.88f, 0.92f, rotZ = -18f, mode = 0)
        drawTransformed(cube, baseMat, 0.7f, 1.35f, 0.35f, 0.05f, 2.5f, 0.05f, 0.85f, 0.88f, 0.92f, rotZ = 18f, mode = 0)

        // Curved 3-panel stunt canopy in GTA Vice Magenta + Sunset Gold + Coastal Teal
        drawTransformed(cube, baseMat, -1.65f, 2.55f, 0f, 1.65f, 0.18f, 2.3f, 0f, 0.90f, 0.80f, rotZ = 18f, mode = 1)
        drawTransformed(cube, baseMat, 0f, 2.82f, 0f, 1.95f, 0.20f, 2.4f, 1f, 0.72f, 0.05f, mode = 1)
        drawTransformed(cube, baseMat, 1.65f, 2.55f, 0f, 1.65f, 0.18f, 2.3f, 1f, 0.18f, 0.55f, rotZ = -18f, mode = 1)
    }

    private fun drawTransformed(
        mesh: MeshBuffer,
        parent: FloatArray,
        tx: Float, ty: Float, tz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        rotX: Float = 0f, rotY: Float = 0f, rotZ: Float = 0f,
        mode: Int = 0
    ) {
        val local = FloatArray(16)
        Matrix.setIdentityM(local, 0)
        Matrix.translateM(local, 0, tx, ty, tz)
        if (rotY != 0f) Matrix.rotateM(local, 0, rotY, 0f, 1f, 0f)
        if (rotX != 0f) Matrix.rotateM(local, 0, rotX, 1f, 0f, 0f)
        if (rotZ != 0f) Matrix.rotateM(local, 0, rotZ, 0f, 0f, 1f)
        Matrix.scaleM(local, 0, sx, sy, sz)
        Matrix.multiplyMM(modelMatrix, 0, parent, 0, local, 0)
        drawMesh(mesh, modelMatrix, r, g, b, 1f, mode)
    }

    private fun drawMesh(
        mesh: MeshBuffer,
        model: FloatArray,
        r: Float, g: Float, b: Float, a: Float,
        mode: Int
    ) {
        Matrix.multiplyMM(mvpMatrix, 0, viewProjMatrix, 0, model, 0)
        GLES30.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(uModelLoc, 1, false, model, 0)
        GLES30.glUniform4f(uColorLoc, r, g, b, a)
        GLES30.glUniform1i(uModeLoc, mode)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, mesh.vboId)
        val stride = if (mesh.hasVertexColor) 9 * 4 else 6 * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * 4)
        if (mesh.hasVertexColor) {
            GLES30.glEnableVertexAttribArray(2)
            GLES30.glVertexAttribPointer(2, 3, GLES30.GL_FLOAT, false, stride, 6 * 4)
        } else {
            GLES30.glDisableVertexAttribArray(2)
            GLES30.glVertexAttrib3f(2, 1f, 1f, 1f)
        }

        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, mesh.vertexCount)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
    }

    private fun computeAtmosphere(tod: Float): Atmosphere {
        return when {
            tod < 0.35f -> Atmosphere(
                topR = 0.24f, topG = 0.36f, topB = 0.62f,
                horR = 0.95f, horG = 0.62f, horB = 0.44f,
                sunColR = 1f, sunColG = 0.78f, sunColB = 0.52f,
                sunDirX = 0.72f, sunDirY = 0.38f, sunDirZ = -0.56f,
                nightFactor = 0.15f
            ) // Golden Dawn
            tod < 0.62f -> Atmosphere(
                topR = 0.12f, topG = 0.44f, topB = 0.86f,
                horR = 0.62f, horG = 0.82f, horB = 0.96f,
                sunColR = 1f, sunColG = 0.96f, sunColB = 0.86f,
                sunDirX = 0.35f, sunDirY = 0.88f, sunDirZ = -0.30f,
                nightFactor = 0.0f
            ) // Crisp California Noon
            tod < 0.84f -> Atmosphere(
                topR = 0.16f, topG = 0.14f, topB = 0.36f,
                horR = 0.88f, horG = 0.44f, horB = 0.36f,
                sunColR = 1f, sunColG = 0.62f, sunColB = 0.28f,
                sunDirX = -0.78f, sunDirY = 0.26f, sunDirZ = -0.54f,
                nightFactor = 0.42f
            ) // Iconic GTA 5 Golden-Violet Sunset
            else -> Atmosphere(
                topR = 0.02f, topG = 0.04f, topB = 0.10f,
                horR = 0.09f, horG = 0.12f, horB = 0.24f,
                sunColR = 0.65f, sunColG = 0.76f, sunColB = 1f,
                sunDirX = 0.32f, sunDirY = 0.72f, sunDirZ = 0.52f,
                nightFactor = 0.95f
            ) // Neon Midnight
        }
    }

    private fun rgbFloats(rgb: Int): Triple<Float, Float, Float> {
        val r = ((rgb shr 16) and 0xFF) / 255f
        val g = ((rgb shr 8) and 0xFF) / 255f
        val b = (rgb and 0xFF) / 255f
        return Triple(r, g, b)
    }

    private fun createSkyQuadVbo(): Int {
        val verts = floatArrayOf(
            -1f, -1f,  1f, -1f,  1f,  1f,
            -1f, -1f,  1f,  1f, -1f,  1f
        )
        val buf = ByteBuffer.allocateDirect(verts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(verts)
        buf.position(0)
        val ids = IntArray(1)
        GLES30.glGenBuffers(1, ids, 0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, ids[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, verts.size * 4, buf, GLES30.GL_STATIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        return ids[0]
    }

    private fun uploadVbo(data: FloatArray, hasVertexColor: Boolean): MeshBuffer {
        val buf: FloatBuffer = ByteBuffer.allocateDirect(data.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(data)
        buf.position(0)
        val ids = IntArray(1)
        GLES30.glGenBuffers(1, ids, 0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, ids[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.size * 4, buf, GLES30.GL_STATIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        val floatsPerVert = if (hasVertexColor) 9 else 6
        return MeshBuffer(ids[0], data.size / floatsPerVert, hasVertexColor)
    }

    private fun createCubeMesh(): MeshBuffer {
        val v = floatArrayOf(
            -0.5f,-0.5f, 0.5f, 0f,0f,1f,   0.5f,-0.5f, 0.5f, 0f,0f,1f,   0.5f, 0.5f, 0.5f, 0f,0f,1f,
            -0.5f,-0.5f, 0.5f, 0f,0f,1f,   0.5f, 0.5f, 0.5f, 0f,0f,1f,  -0.5f, 0.5f, 0.5f, 0f,0f,1f,
             0.5f,-0.5f,-0.5f, 0f,0f,-1f, -0.5f,-0.5f,-0.5f, 0f,0f,-1f, -0.5f, 0.5f,-0.5f, 0f,0f,-1f,
             0.5f,-0.5f,-0.5f, 0f,0f,-1f, -0.5f, 0.5f,-0.5f, 0f,0f,-1f,  0.5f, 0.5f,-0.5f, 0f,0f,-1f,
             0.5f,-0.5f, 0.5f, 1f,0f,0f,   0.5f,-0.5f,-0.5f, 1f,0f,0f,   0.5f, 0.5f,-0.5f, 1f,0f,0f,
             0.5f,-0.5f, 0.5f, 1f,0f,0f,   0.5f, 0.5f,-0.5f, 1f,0f,0f,   0.5f, 0.5f, 0.5f, 1f,0f,0f,
            -0.5f,-0.5f,-0.5f,-1f,0f,0f,  -0.5f,-0.5f, 0.5f,-1f,0f,0f,  -0.5f, 0.5f, 0.5f,-1f,0f,0f,
            -0.5f,-0.5f,-0.5f,-1f,0f,0f,  -0.5f, 0.5f, 0.5f,-1f,0f,0f,  -0.5f, 0.5f,-0.5f,-1f,0f,0f,
            -0.5f, 0.5f, 0.5f, 0f,1f,0f,   0.5f, 0.5f, 0.5f, 0f,1f,0f,   0.5f, 0.5f,-0.5f, 0f,1f,0f,
            -0.5f, 0.5f, 0.5f, 0f,1f,0f,   0.5f, 0.5f,-0.5f, 0f,1f,0f,  -0.5f, 0.5f,-0.5f, 0f,1f,0f,
            -0.5f,-0.5f,-0.5f, 0f,-1f,0f,  0.5f,-0.5f,-0.5f, 0f,-1f,0f,  0.5f,-0.5f, 0.5f, 0f,-1f,0f,
            -0.5f,-0.5f,-0.5f, 0f,-1f,0f,  0.5f,-0.5f, 0.5f, 0f,-1f,0f, -0.5f,-0.5f, 0.5f, 0f,-1f,0f
        )
        return uploadVbo(v, hasVertexColor = false)
    }

    private fun createCylinderMesh(segments: Int): MeshBuffer {
        val list = ArrayList<Float>(segments * 12 * 6)
        fun addVert(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float) {
            list.add(x); list.add(y); list.add(z)
            list.add(nx); list.add(ny); list.add(nz)
        }
        val r = 0.5f
        for (i in 0 until segments) {
            val a0 = (2.0 * PI * i / segments).toFloat()
            val a1 = (2.0 * PI * (i + 1) / segments).toFloat()
            val x0 = cos(a0) * r; val z0 = sin(a0) * r
            val x1 = cos(a1) * r; val z1 = sin(a1) * r
            val nx0 = cos(a0); val nz0 = sin(a0)
            val nx1 = cos(a1); val nz1 = sin(a1)
            addVert(x0, -0.5f, z0, nx0, 0f, nz0)
            addVert(x1, -0.5f, z1, nx1, 0f, nz1)
            addVert(x1, 0.5f, z1, nx1, 0f, nz1)
            addVert(x0, -0.5f, z0, nx0, 0f, nz0)
            addVert(x1, 0.5f, z1, nx1, 0f, nz1)
            addVert(x0, 0.5f, z0, nx0, 0f, nz0)
            addVert(0f, 0.5f, 0f, 0f, 1f, 0f)
            addVert(x0, 0.5f, z0, 0f, 1f, 0f)
            addVert(x1, 0.5f, z1, 0f, 1f, 0f)
            addVert(0f, -0.5f, 0f, 0f, -1f, 0f)
            addVert(x1, -0.5f, z1, 0f, -1f, 0f)
            addVert(x0, -0.5f, z0, 0f, -1f, 0f)
        }
        return uploadVbo(list.toFloatArray(), hasVertexColor = false)
    }

    private fun createRampMesh(): MeshBuffer {
        val nLen = sqrt(2f)
        val ny = 1f / nLen
        val nz = -1f / nLen
        val v = floatArrayOf(
            -0.5f, 0f,-0.5f, 0f,ny,nz,  0.5f, 0f,-0.5f, 0f,ny,nz,  0.5f, 1f, 0.5f, 0f,ny,nz,
            -0.5f, 0f,-0.5f, 0f,ny,nz,  0.5f, 1f, 0.5f, 0f,ny,nz, -0.5f, 1f, 0.5f, 0f,ny,nz,
             0.5f, 0f, 0.5f, 0f,0f,1f, -0.5f, 0f, 0.5f, 0f,0f,1f, -0.5f, 1f, 0.5f, 0f,0f,1f,
             0.5f, 0f, 0.5f, 0f,0f,1f, -0.5f, 1f, 0.5f, 0f,0f,1f,  0.5f, 1f, 0.5f, 0f,0f,1f,
             0.5f, 0f,-0.5f, 1f,0f,0f,  0.5f, 0f, 0.5f, 1f,0f,0f,  0.5f, 1f, 0.5f, 1f,0f,0f,
            -0.5f, 0f, 0.5f,-1f,0f,0f, -0.5f, 0f,-0.5f,-1f,0f,0f, -0.5f, 1f, 0.5f,-1f,0f,0f
        )
        return uploadVbo(v, hasVertexColor = false)
    }

    private fun createOceanMesh(): MeshBuffer {
        val v = floatArrayOf(
            -0.5f, 0f, 0.5f, 0f,1f,0f,  0.5f, 0f, 0.5f, 0f,1f,0f,  0.5f, 0f,-0.5f, 0f,1f,0f,
            -0.5f, 0f, 0.5f, 0f,1f,0f,  0.5f, 0f,-0.5f, 0f,1f,0f, -0.5f, 0f,-0.5f, 0f,1f,0f
        )
        return uploadVbo(v, hasVertexColor = false)
    }

    private fun createTerrainMesh(): MeshBuffer {
        val cells = 128
        val minCoord = -420f
        val maxCoord = 420f
        val step = (maxCoord - minCoord) / cells
        val out = ArrayList<Float>(cells * cells * 6 * 9)

        fun colorForPoint(x: Float, z: Float): Triple<Float, Float, Float> {
            if (z in 248f..282f && x in 90f..320f) {
                val centerLine = abs(z - 265f) < 1.2f && ((x.toInt() / 8) % 2 == 0)
                return if (centerLine) Triple(0.95f, 0.95f, 0.95f) else Triple(0.12f, 0.14f, 0.18f)
            }
            if (LosSantoshWorld.isOnRoad(x, z)) {
                val onCenterX = LosSantoshWorld.roadXCoords.any { abs(x - it) < 0.7f }
                val onCenterZ = LosSantoshWorld.roadZCoords.any { abs(z - it) < 0.7f }
                return if (onCenterX || onCenterZ) Triple(0.92f, 0.76f, 0.16f) else Triple(0.14f, 0.16f, 0.21f)
            }
            val onSidewalkX = LosSantoshWorld.roadXCoords.any { abs(x - it) in 5.8f..8.6f }
            val onSidewalkZ = LosSantoshWorld.roadZCoords.any { abs(z - it) in 5.8f..8.6f }
            if ((onSidewalkX || onSidewalkZ) && x > LosSantoshWorld.BEACH_LINE_X) {
                return Triple(0.56f, 0.58f, 0.62f)
            }
            if (x < LosSantoshWorld.BEACH_LINE_X) {
                return Triple(0.86f, 0.74f, 0.52f)
            }
            return when (LosSantoshWorld.getDistrictAt(x, z)) {
                DistrictId.VINEWOOD_HILLS -> Triple(0.18f, 0.34f, 0.19f)
                DistrictId.SANDY_SHORES -> Triple(0.70f, 0.50f, 0.31f)
                DistrictId.ELYSIAN_DOCKS -> Triple(0.25f, 0.28f, 0.32f)
                DistrictId.DAVIS_HOOD -> Triple(0.23f, 0.31f, 0.23f)
                else -> Triple(0.22f, 0.25f, 0.30f)
            }
        }

        fun normalAt(x: Float, z: Float): Triple<Float, Float, Float> {
            val e = 1.5f
            val hL = LosSantoshWorld.getTerrainHeight(x - e, z)
            val hR = LosSantoshWorld.getTerrainHeight(x + e, z)
            val hD = LosSantoshWorld.getTerrainHeight(x, z - e)
            val hU = LosSantoshWorld.getTerrainHeight(x, z + e)
            val nx = hL - hR
            val ny = 2f * e
            val nz = hD - hU
            val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.001f)
            return Triple(nx / len, ny / len, nz / len)
        }

        fun emit(x: Float, z: Float, cr: Float, cg: Float, cb: Float) {
            val y = LosSantoshWorld.getTerrainHeight(x, z)
            val (nx, ny, nz) = normalAt(x, z)
            out.add(x); out.add(y); out.add(z)
            out.add(nx); out.add(ny); out.add(nz)
            out.add(cr); out.add(cg); out.add(cb)
        }

        for (ix in 0 until cells) {
            val x0 = minCoord + ix * step
            val x1 = x0 + step
            for (iz in 0 until cells) {
                val z0 = minCoord + iz * step
                val z1 = z0 + step
                val (cr, cg, cb) = colorForPoint((x0 + x1) * 0.5f, (z0 + z1) * 0.5f)
                emit(x0, z1, cr, cg, cb)
                emit(x1, z1, cr, cg, cb)
                emit(x1, z0, cr, cg, cb)
                emit(x0, z1, cr, cg, cb)
                emit(x1, z0, cr, cg, cb)
                emit(x0, z0, cr, cg, cb)
            }
        }
        return uploadVbo(out.toFloatArray(), hasVertexColor = true)
    }

    private fun buildShaderProgram(vs: String, fs: String): Int {
        val vShader = compileShader(GLES30.GL_VERTEX_SHADER, vs)
        val fShader = compileShader(GLES30.GL_FRAGMENT_SHADER, fs)
        return GLES30.glCreateProgram().also { prog ->
            GLES30.glAttachShader(prog, vShader)
            GLES30.glAttachShader(prog, fShader)
            GLES30.glLinkProgram(prog)
        }
    }

    private fun compileShader(type: Int, src: String): Int {
        return GLES30.glCreateShader(type).also { shader ->
            GLES30.glShaderSource(shader, src)
            GLES30.glCompileShader(shader)
        }
    }

    private companion object {
        const val SKY_VERTEX_SHADER = """#version 300 es
            layout(location = 0) in vec2 aPos;
            out vec2 vNdc;
            void main() {
                vNdc = aPos;
                gl_Position = vec4(aPos, 0.9999, 1.0);
            }
        """

        const val SKY_FRAGMENT_SHADER = """#version 300 es
            precision mediump float;
            in vec2 vNdc;
            uniform vec3 uCamFwd;
            uniform vec3 uCamRight;
            uniform vec3 uCamUp;
            uniform float uTanHalfFov;
            uniform float uAspect;
            uniform vec3 uLightDir;
            uniform vec3 uSkyTop;
            uniform vec3 uSkyHorizon;
            uniform vec3 uSunColor;
            uniform float uTime;
            uniform float uNightFactor;
            uniform int uSkyQuality;
            out vec4 fragColor;

            float hash21(vec2 p) {
                return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
            }
            float vnoise(vec2 p) {
                vec2 i = floor(p);
                vec2 f = fract(p);
                f = f * f * (3.0 - 2.0 * f);
                float a = hash21(i);
                float b = hash21(i + vec2(1.0, 0.0));
                float c = hash21(i + vec2(0.0, 1.0));
                float d = hash21(i + vec2(1.0, 1.0));
                return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
            }
            float fbm(vec2 p, int octaves) {
                float s = 0.55 * vnoise(p);
                if (octaves >= 2) {
                    s += 0.30 * vnoise(p * 2.13 + vec2(3.7, 1.4));
                    s += 0.15 * vnoise(p * 4.31);
                } else {
                    s += 0.32 * vnoise(p * 2.05 + vec2(3.7, 1.4));
                }
                return s;
            }

            void main() {
                vec3 dir = normalize(uCamFwd + vNdc.x * uAspect * uTanHalfFov * uCamRight + vNdc.y * uTanHalfFov * uCamUp);
                float h = clamp(dir.y, 0.0, 1.0);
                vec3 col = mix(uSkyHorizon, uSkyTop, pow(h, 0.58));

                vec3 L = normalize(uLightDir);
                float sunAmt = max(dot(dir, L), 0.0);
                // Mie glow + crisp solar/lunar orb
                col += uSunColor * pow(sunAmt, 10.0) * 0.42;
                float orbBoost = mix(1.65, 0.95, uNightFactor);
                col += uSunColor * smoothstep(0.9965, 0.9994, sunAmt) * orbBoost;

                // Drifting coastal clouds above horizon (enabled for Medium..Max)
                if (uSkyQuality > 0 && dir.y > 0.02) {
                    vec2 cloudUv = dir.xz / (dir.y + 0.18) * 1.4 + vec2(uTime * 0.018, uTime * 0.009);
                    float c = fbm(cloudUv, uSkyQuality);
                    float mask = smoothstep(0.47, 0.80, c) * smoothstep(0.02, 0.22, dir.y);
                    vec3 cloudCol = mix(uSkyHorizon * 1.06 + uSunColor * 0.38, vec3(0.14, 0.17, 0.27), uNightFactor * 0.85);
                    col = mix(col, cloudCol, mask * 0.68);
                }

                // Twinkling night stars
                if (uSkyQuality > 0 && uNightFactor > 0.2 && dir.y > 0.08) {
                    vec2 starCell = floor((dir.xz / (dir.y + 0.25)) * (uSkyQuality >= 2 ? 140.0 : 95.0));
                    float sv = hash21(starCell);
                    if (sv > 0.991) {
                        float twinkle = 0.6 + 0.4 * sin(uTime * 3.0 + sv * 90.0);
                        col += vec3(0.9, 0.94, 1.0) * uNightFactor * twinkle * smoothstep(0.08, 0.35, dir.y);
                    }
                }

                fragColor = vec4(col, 1.0);
            }
        """

        const val VERTEX_SHADER = """#version 300 es
            layout(location = 0) in vec3 aPosition;
            layout(location = 1) in vec3 aNormal;
            layout(location = 2) in vec3 aVertColor;
            uniform mat4 uMVPMatrix;
            uniform mat4 uModelMatrix;
            out vec3 vWorldPos;
            out vec3 vNormal;
            out vec3 vVertColor;
            void main() {
                vec4 wp = uModelMatrix * vec4(aPosition, 1.0);
                vWorldPos = wp.xyz;
                vNormal = normalize(mat3(uModelMatrix) * aNormal);
                vVertColor = aVertColor;
                gl_Position = uMVPMatrix * vec4(aPosition, 1.0);
            }
        """

        const val FRAGMENT_SHADER = """#version 300 es
            precision mediump float;
            in vec3 vWorldPos;
            in vec3 vNormal;
            in vec3 vVertColor;
            uniform vec4 uColor;
            uniform vec3 uLightDir;
            uniform vec3 uSkyColor;
            uniform vec3 uHorizonColor;
            uniform vec3 uFogColor;
            uniform vec3 uCamPos;
            uniform float uTime;
            uniform float uNightFactor;
            uniform float uReflectStrength;
            uniform float uWetness;
            uniform float uDrawDist;
            uniform int uMode;
            out vec4 fragColor;

            float hash(vec2 p) {
                return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
            }
            float vnoise(vec2 p) {
                vec2 i = floor(p);
                vec2 f = fract(p);
                f = f * f * (3.0 - 2.0 * f);
                return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x),
                           mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
            }

            void main() {
                vec3 base = uColor.rgb * vVertColor;
                if (uMode == 6) {
                    fragColor = vec4(base, uColor.a);
                    return;
                }
                if (uMode == 4) {
                    fragColor = vec4(base * 1.28, uColor.a);
                    return;
                }

                vec3 N = normalize(vNormal);
                vec3 L = normalize(uLightDir);
                vec3 V = normalize(uCamPos - vWorldPos);
                float diff = max(dot(N, L), 0.0);
                float hemi = 0.5 + 0.5 * N.y;
                vec3 skyAmb = mix(vec3(0.11, 0.11, 0.16), uSkyColor * 0.55 + uHorizonColor * 0.35 + vec3(0.14), hemi);
                vec3 sunCol = mix(vec3(1.06, 0.90, 0.72), vec3(0.38, 0.48, 0.72), uNightFactor);
                vec3 lit = base * (skyAmb + diff * sunCol);

                if (uMode == 1) {
                    // Automotive clearcoat + Fresnel sky reflection scaled by Graphics Preset
                    vec3 H = normalize(L + V);
                    float spec = pow(max(dot(N, H), 0.0), 56.0);
                    float fresnel = pow(1.0 - max(dot(N, V), 0.0), 3.0);
                    vec3 R = reflect(-V, N);
                    vec3 env = mix(uHorizonColor, uSkyColor, clamp(R.y * 0.5 + 0.5, 0.0, 1.0));
                    lit = mix(lit, env, fresnel * 0.44 * uReflectStrength) + sunCol * spec * (0.35 + 0.65 * uReflectStrength);
                } else if (uMode == 2 && abs(N.y) < 0.5) {
                    // Glass skyscrapers with mullions & realistic night office windows
                    vec3 R = reflect(-V, N);
                    float fresnel = pow(1.0 - max(dot(N, V), 0.0), 2.5);
                    vec3 env = mix(uHorizonColor, uSkyColor, clamp(R.y * 0.5 + 0.5, 0.0, 1.0));
                    float wx = fract(vWorldPos.x * 0.25 + vWorldPos.z * 0.25);
                    float wy = fract(vWorldPos.y * 0.22);
                    float winMask = step(0.18, wx) * step(wx, 0.82) * step(0.22, wy) * step(wy, 0.78);
                    float flicker = hash(vec2(floor(vWorldPos.y * 0.22) * 1.7, floor((vWorldPos.x + vWorldPos.z) * 0.25)));
                    vec3 glow = mix(vec3(1.0, 0.80, 0.42), vec3(0.22, 0.90, 0.98), step(0.72, flicker));
                    float glowStrength = 0.34 + uNightFactor * 0.58;
                    lit = mix(lit, env, fresnel * 0.40 * uReflectStrength) + glow * winMask * step(0.32, flicker) * glowStrength;
                } else if (uMode == 3) {
                    // Realistic Pacific Ocean waves, sun shimmer & Vespucci surf foam
                    float w1 = sin(vWorldPos.x * 0.26 + uTime * 2.1) * cos(vWorldPos.z * 0.20 - uTime * 1.6);
                    float w2 = sin(vWorldPos.x * 0.52 - uTime * 1.5 + vWorldPos.z * 0.35);
                    float wave = w1 * 0.7 + w2 * 0.3;
                    vec3 Nw = normalize(vec3(wave * 0.22, 1.0, wave * 0.16));
                    vec3 H = normalize(L + V);
                    float spec = pow(max(dot(Nw, H), 0.0), 72.0);
                    float fresnel = pow(1.0 - max(dot(Nw, V), 0.0), 3.0);
                    vec3 deepWater = mix(vec3(0.02, 0.22, 0.42), vec3(0.06, 0.46, 0.62), wave * 0.5 + 0.5);
                    lit = mix(deepWater, uHorizonColor * 0.88, fresnel * 0.48 * (0.35 + 0.65 * uReflectStrength)) + sunCol * spec * (0.4 + 0.8 * uReflectStrength);
                    float foam = smoothstep(-272.0, -263.5, vWorldPos.x + sin(vWorldPos.z * 0.15 + uTime * 2.4) * 2.2);
                    lit = mix(lit, vec3(0.92, 0.96, 1.0), foam * 0.65);
                } else if (uMode == 5) {
                    // Micro-grain terrain + reflective wet-look asphalt puddles
                    float grain = (hash(floor(vWorldPos.xz * 1.8)) - 0.5) * 0.09;
                    lit += base * grain;
                    if (base.r < 0.23 && base.b < 0.28) {
                        float puddle = smoothstep(0.46, 0.72, vnoise(vWorldPos.xz * 0.11)) * uWetness;
                        vec3 H = normalize(L + V);
                        float wetSpec = pow(max(dot(N, H), 0.0), mix(24.0, 68.0, puddle));
                        vec3 R = reflect(-V, N);
                        vec3 env = mix(uHorizonColor, uSkyColor, clamp(R.y * 0.5 + 0.5, 0.0, 1.0));
                        float fres = pow(1.0 - max(dot(N, V), 0.0), 3.2);
                        lit = mix(lit, env * 0.95, puddle * fres * 0.65 * uReflectStrength);
                        lit += mix(uHorizonColor, sunCol, 0.55) * wetSpec * (0.20 + puddle * 0.75 + uNightFactor * 0.25);
                    }
                }

                float dist = length(uCamPos - vWorldPos);
                float fogRate = 1.08 / max(180.0, uDrawDist);
                float fog = 1.0 - exp(-pow(dist * fogRate, 1.65));
                vec3 finalCol = mix(lit, uFogColor, clamp(fog, 0.0, 0.92));
                fragColor = vec4(finalCol, uColor.a);
            }
        """

        const val POST_VERTEX_SHADER = """#version 300 es
            layout(location = 0) in vec2 aPos;
            out vec2 vUv;
            void main() {
                vUv = aPos * 0.5 + 0.5;
                gl_Position = vec4(aPos, 0.0, 1.0);
            }
        """

        const val POST_FRAGMENT_SHADER = """#version 300 es
            precision mediump float;
            in vec2 vUv;
            uniform sampler2D uSceneTex;
            uniform vec2 uTexelSize;
            uniform int uBloomEnabled;
            out vec4 fragColor;

            vec3 acesFilmic(vec3 x) {
                float a = 2.51;
                float b = 0.03;
                float c = 2.43;
                float d = 0.59;
                float e = 0.14;
                return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
            }

            void main() {
                vec3 col = texture(uSceneTex, vUv).rgb;
                if (uBloomEnabled == 1) {
                    vec2 off = uTexelSize * 2.5;
                    vec3 s0 = texture(uSceneTex, vUv + vec2(off.x, off.y)).rgb;
                    vec3 s1 = texture(uSceneTex, vUv + vec2(-off.x, off.y)).rgb;
                    vec3 s2 = texture(uSceneTex, vUv + vec2(off.x, -off.y)).rgb;
                    vec3 s3 = texture(uSceneTex, vUv + vec2(-off.x, -off.y)).rgb;
                    vec3 avg = (s0 + s1 + s2 + s3) * 0.25;
                    float lum = dot(avg, vec3(0.2126, 0.7152, 0.0722));
                    vec3 bloom = max(avg - vec3(0.72), vec3(0.0)) * smoothstep(0.62, 1.0, lum);
                    col += bloom * 0.65;
                    col = acesFilmic(col * 1.12);
                }
                fragColor = vec4(col, 1.0);
            }
        """
    }
}
