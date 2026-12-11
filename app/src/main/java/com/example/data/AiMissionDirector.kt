package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiMissionDirector"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class AiMissionDirector {

    private val missionSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Short punchy mission title (2-5 words)"),
            "briefing" to Schema.string(description = "Action briefing in Los Santosh (1-2 sentences, max 250 chars)"),
            "objectiveType" to Schema.enumeration(
                values = listOf("RACE", "DELIVERY", "SURVIVAL", "STUNT"),
                description = "Type of mission objective"
            ),
            "district" to Schema.enumeration(
                values = DistrictId.entries.map { it.title },
                description = "Primary target district in Los Santosh"
            ),
            "startX" to Schema.double(description = "Start X coordinate between -320 and 320"),
            "startZ" to Schema.double(description = "Start Z coordinate between -320 and 320"),
            "targetX" to Schema.double(description = "Target X coordinate between -320 and 320"),
            "targetZ" to Schema.double(description = "Target Z coordinate between -320 and 320"),
            "rewardCash" to Schema.integer(description = "Cash reward between 5000 and 75000"),
            "timeLimitSec" to Schema.integer(description = "Time limit in seconds between 45 and 240"),
            "wantedStars" to Schema.integer(description = "Initial police wanted level from 0 to 5"),
            "vehicleType" to Schema.enumeration(
                values = VehicleType.entries.map { it.name },
                description = "Recommended vehicle class"
            )
        )
    )

    private fun missionConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = missionSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val sysInstruction = content {
        text(
            "You are the Mission Director for Los Santosh, a 3D open-world action driving game created by Rousan Habib. " +
                "Map districts and approximate coordinates (X, Z): " +
                "Downtown Los Santosh (0, -20), Vinewood Hills (20, -230), Vespucci Beach (-235, 30), " +
                "Del Perro Pier (-280, -110), Davis & LS Customs (110, 140), Elysian Docks & Runway (180, 260), " +
                "Sandy Shores Outskirts (230, -210). Ensure start and target coordinates are at least 120m apart."
        )
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = missionConfig(ThinkingLevel.LOW),
            systemInstruction = sysInstruction
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = missionConfig(ThinkingLevel.MINIMAL),
            systemInstruction = sysInstruction
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun generateMission(userPrompt: String, creatorUid: String): CustomMission {
        val cleanPrompt = userPrompt.trim().ifBlank {
            "High-speed midnight heist escape across Los Santosh"
        }
        val jsonString = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(
                "Create a thrilling Los Santosh mission based on: $cleanPrompt"
            ).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonString.isBlank()) {
            throw IllegalStateException("AI Mission Director returned an empty response.")
        }

        val json = JSONObject(jsonString)
        val districtTitle = json.optString("district", DistrictId.DOWNTOWN.title)
        val matchedDistrict = DistrictId.entries.firstOrNull {
            it.title.equals(districtTitle, ignoreCase = true)
        } ?: DistrictId.DOWNTOWN

        return CustomMission(
            id = "ai_${System.currentTimeMillis()}",
            userId = creatorUid,
            title = json.optString("title", "Los Santosh Contract").take(60),
            briefing = json.optString("briefing", "Reach the target waypoint before time runs out.").take(350),
            objectiveType = MissionObjectiveType.fromRaw(json.optString("objectiveType")).name,
            district = matchedDistrict.title,
            startX = json.optDouble("startX", 0.0).coerceIn(-360.0, 360.0),
            startZ = json.optDouble("startZ", 18.0).coerceIn(-360.0, 360.0),
            targetX = json.optDouble("targetX", matchedDistrict.centerX.toDouble()).coerceIn(-360.0, 360.0),
            targetZ = json.optDouble("targetZ", matchedDistrict.centerZ.toDouble()).coerceIn(-360.0, 360.0),
            rewardCash = json.optLong("rewardCash", 15000L).coerceIn(1000L, 150000L),
            timeLimitSec = json.optLong("timeLimitSec", 90L).coerceIn(30L, 300L),
            wantedStars = json.optLong("wantedStars", 2L).coerceIn(0L, 5L),
            vehicleType = VehicleType.fromRaw(json.optString("vehicleType")).name,
            aiGenerated = true
        )
    }
}
