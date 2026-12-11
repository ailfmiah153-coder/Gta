package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class LosSantoshRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user profile read." }
        val docRef = db.collection("users").document(uid)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(userId: String, displayName: String): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "User ID mismatch" }
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().ifBlank { "Racer_${uid.take(5)}" }.take(40)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "cash" to 15000L,
                    "missionsCompleted" to 0L,
                    "favoriteVehicle" to VehicleType.BANSHEE.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateFavoriteVehicle(userId: String, vehicleType: VehicleType): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "User ID mismatch" }
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "favoriteVehicle" to vehicleType.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordMissionPayout(userId: String, rewardCash: Long): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "User ID mismatch" }
            val safeReward = rewardCash.coerceIn(0L, 500000L)
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "cash" to FieldValue.increment(safeReward),
                    "missionsCompleted" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun spendCash(userId: String, amount: Long): Result<Long> {
        var docPath = "users/$userId"
        if (amount <= 0L) return Result.success(0L)
        return try {
            val uid = requireUserId()
            check(uid == userId) { "User ID mismatch" }
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val updatedBalance = db.runTransaction { tx ->
                val snap = tx.get(docRef)
                val currentCash = snap.getLong("cash") ?: 0L
                if (currentCash < amount) {
                    throw IllegalStateException("Insufficient Maze Bank funds (need $$amount)")
                }
                val nextCash = (currentCash - amount).coerceAtLeast(0L)
                tx.update(
                    docRef,
                    mapOf(
                        "cash" to nextCash,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                nextCash
            }.await()
            Result.success(updatedBalance)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e !is IllegalStateException) {
                handleFirestoreError(e, OperationType.UPDATE, docPath)
            }
            Result.failure(e)
        }
    }

    fun observeCustomMissions(userId: String): Flow<List<CustomMission>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User ID mismatch" }
        val colRef = db.collection("users").document(uid).collection("missions")
        emitAll(
            colRef.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CustomMission::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, colRef.path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveCustomMission(mission: CustomMission): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/missions"
        return try {
            val uid = requireUserId()
            val missionId = mission.id.takeIf { it.matches(Regex("^[a-zA-Z0-9_\\-]+$")) && !it.startsWith("builtin_") }
                ?: "m_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val docRef = db.collection("users").document(uid).collection("missions").document(missionId)
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to mission.title.trim().ifBlank { "Custom Run" }.take(60),
                "briefing" to mission.briefing.trim().ifBlank { "Complete the Los Santosh contract." }.take(400),
                "objectiveType" to MissionObjectiveType.fromRaw(mission.objectiveType).name,
                "district" to mission.district.trim().ifBlank { DistrictId.DOWNTOWN.title }.take(40),
                "startX" to mission.startX.coerceIn(-450.0, 450.0),
                "startZ" to mission.startZ.coerceIn(-450.0, 450.0),
                "targetX" to mission.targetX.coerceIn(-450.0, 450.0),
                "targetZ" to mission.targetZ.coerceIn(-450.0, 450.0),
                "rewardCash" to mission.rewardCash.coerceIn(100L, 500000L),
                "timeLimitSec" to mission.timeLimitSec.coerceIn(15L, 600L),
                "wantedStars" to mission.wantedStars.coerceIn(0L, 5L),
                "vehicleType" to VehicleType.fromRaw(mission.vehicleType).name,
                "aiGenerated" to mission.aiGenerated,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(missionId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomMission(missionId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/missions/$missionId"
        return try {
            val uid = requireUserId()
            require(missionId.isNotBlank()) { "Mission ID must not be blank" }
            val docRef = db.collection("users").document(uid).collection("missions").document(missionId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observePublicLobbies(): Flow<List<MultiplayerLobby>> = flow {
        val uid = requireUserId()
        val query = db.collection("lobbies").whereEqualTo("visibility", "PUBLIC")
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MultiplayerLobby::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).filter { it.status == "ACTIVE" }
                        .sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, "lobbies")
                    }
                    throw error
                }
        )
    }

    suspend fun createLobby(name: String): Result<String> {
        var docPath = "lobbies"
        return try {
            val uid = requireUserId()
            val lobbyId = "ls_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val docRef = db.collection("lobbies").document(lobbyId)
            docPath = docRef.path
            val cleanName = name.trim().ifBlank { "Los Santosh Free Mode" }.take(50)
            val payload = mapOf(
                "hostUid" to uid,
                "name" to cleanName,
                "visibility" to "PUBLIC",
                "status" to "ACTIVE",
                "memberUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(lobbyId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinLobby(lobbyId: String): Result<Unit> {
        var docPath = "lobbies/$lobbyId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("lobbies").document(lobbyId)
            docPath = docRef.path
            val snap = docRef.get().await()
            val lobby = snap.toObject(MultiplayerLobby::class.java)
                ?: return Result.failure(IllegalStateException("Lobby no longer exists"))
            if (lobby.status != "ACTIVE") {
                return Result.failure(IllegalStateException("Lobby is closed"))
            }
            if (uid !in lobby.memberUids) {
                if (lobby.memberUids.size >= 16) {
                    return Result.failure(IllegalStateException("Lobby is full (16 players max)"))
                }
                docRef.update(
                    mapOf(
                        "memberUids" to FieldValue.arrayUnion(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun leaveLobby(lobbyId: String): Result<Unit> {
        var docPath = "lobbies/$lobbyId"
        return try {
            val uid = requireUserId()
            val lobbyRef = db.collection("lobbies").document(lobbyId)
            docPath = lobbyRef.path
            try {
                lobbyRef.collection("players").document(uid).delete().await()
            } catch (_: Exception) {
                // Player doc might not exist yet
            }
            val snap = lobbyRef.get().await()
            val lobby = snap.toObject(MultiplayerLobby::class.java)
            if (lobby != null && lobby.status == "ACTIVE" && uid in lobby.memberUids) {
                lobbyRef.update(
                    mapOf(
                        "memberUids" to FieldValue.arrayRemove(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeLobbyPlayers(lobbyId: String): Flow<List<LobbyPlayerState>> = flow {
        val uid = requireUserId()
        val query = db.collection("lobbies").document(lobbyId)
            .collection("players")
            .whereEqualTo("publicLobby", true)
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LobbyPlayerState::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, "lobbies/$lobbyId/players")
                    }
                    throw error
                }
        )
    }

    suspend fun syncPlayerState(
        lobbyId: String,
        displayName: String,
        x: Float,
        y: Float,
        z: Float,
        yaw: Float,
        speed: Float,
        inVehicle: Boolean,
        vehicleType: VehicleType,
        wantedStars: Int,
        talking: Boolean,
        hasCreatedDoc: Boolean
    ): Result<Boolean> {
        var docPath = "lobbies/$lobbyId/players"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("lobbies").document(lobbyId)
                .collection("players").document(uid)
            docPath = docRef.path
            val safeName = displayName.trim().ifBlank { "Player_${uid.take(4)}" }.take(40)
            val safeX = x.toDouble().coerceIn(-550.0, 550.0)
            val safeY = y.toDouble().coerceIn(-40.0, 250.0)
            val safeZ = z.toDouble().coerceIn(-550.0, 550.0)
            val safeYaw = yaw.toDouble().coerceIn(-90.0, 90.0)
            val safeSpeed = speed.toDouble().coerceIn(-120.0, 180.0)
            val safeStars = wantedStars.toLong().coerceIn(0L, 5L)

            if (!hasCreatedDoc) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "publicLobby" to true,
                    "x" to safeX,
                    "y" to safeY,
                    "z" to safeZ,
                    "yaw" to safeYaw,
                    "speed" to safeSpeed,
                    "inVehicle" to inVehicle,
                    "vehicleType" to vehicleType.name,
                    "wantedStars" to safeStars,
                    "talking" to talking,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val updateMap = mapOf(
                    "displayName" to safeName,
                    "x" to safeX,
                    "y" to safeY,
                    "z" to safeZ,
                    "yaw" to safeYaw,
                    "speed" to safeSpeed,
                    "inVehicle" to inVehicle,
                    "vehicleType" to vehicleType.name,
                    "wantedStars" to safeStars,
                    "talking" to talking,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updateMap).await()
            }
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeVoicePackets(lobbyId: String): Flow<List<VoicePacket>> = flow {
        val uid = requireUserId()
        val query = db.collection("lobbies").document(lobbyId)
            .collection("voice_comms")
            .whereEqualTo("publicLobby", true)
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        VoicePacket::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                        .take(12)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, "lobbies/$lobbyId/voice_comms")
                    }
                    throw error
                }
        )
    }

    suspend fun sendVoicePacket(
        lobbyId: String,
        senderName: String,
        audioBase64: String,
        sampleRate: Long,
        durationMs: Long,
        posX: Float,
        posZ: Float
    ): Result<Unit> {
        var docPath = "lobbies/$lobbyId/voice_comms"
        return try {
            val uid = requireUserId()
            if (audioBase64.length !in 4..120000) {
                return Result.failure(IllegalArgumentException("Voice burst outside allowed size"))
            }
            val packetId = "v_${System.currentTimeMillis()}_${uid.take(6)}"
            val docRef = db.collection("lobbies").document(lobbyId)
                .collection("voice_comms").document(packetId)
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "senderName" to senderName.trim().ifBlank { "Player" }.take(40),
                "publicLobby" to true,
                "audioBase64" to audioBase64,
                "sampleRate" to sampleRate.coerceIn(4000L, 48000L),
                "durationMs" to durationMs.coerceIn(100L, 12000L),
                "posX" to posX.toDouble().coerceIn(-550.0, 550.0),
                "posZ" to posZ.toDouble().coerceIn(-550.0, 550.0),
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }
}
