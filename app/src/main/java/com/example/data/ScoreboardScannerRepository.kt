package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.example.model.MatchResultClaim
import com.example.model.ScoreboardScanResult
import com.example.model.TwoHalfVerificationResult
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "ScoreboardScanner"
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

/**
 * Automated eFootball scoreboard screenshot scanner & dispute integrity verifier
 * powered by Firebase AI Logic. No API key required — uses App Check attestation +
 * gemini-4-hydrogen with automatic failover to gemini-3.5-flash-lite.
 */
class ScoreboardScannerRepository {

    private val scoreboardSchema = Schema.obj(
        properties = mapOf(
            "homeTeam" to Schema.string(description = "Home team or player name visible on scoreboard"),
            "awayTeam" to Schema.string(description = "Away team or player name visible on scoreboard"),
            "homeScore" to Schema.integer(description = "Full-time home goals scored"),
            "awayScore" to Schema.integer(description = "Full-time away goals scored"),
            "suggestedResult" to Schema.enumeration(
                values = listOf("WIN", "DRAW", "LOSS"),
                description = "Match result from the home/left player's perspective"
            ),
            "confidence" to Schema.string(description = "High, Medium, or Low confidence"),
            "isGenuineScoreboard" to Schema.boolean(description = "True if image appears to be a real eFootball match scoreboard screenshot"),
            "authenticityVerdict" to Schema.enumeration(
                values = listOf("LIKELY_AUTHENTIC", "SUSPICIOUS_EDITED", "LIKELY_AI_GENERATED", "NOT_A_SCOREBOARD"),
                description = "Visual integrity verdict after checking for edits, overlays, or AI-generated artifacts"
            ),
            "tamperRiskScore" to Schema.integer(description = "0 to 100 risk score where 0=clean and 100=clearly fabricated or AI-generated"),
            "tamperSignals" to Schema.array(
                items = Schema.string(),
                description = "Short bulleted visual anomalies (empty if clean)"
            ),
            "namesMatchExpected" to Schema.boolean(description = "True if expected opponent name appears or no expected name provided"),
            "notes" to Schema.string(description = "Brief observation about score and authenticity")
        )
    )

    private val twoHalfSchema = Schema.obj(
        properties = mapOf(
            "verdict" to Schema.enumeration(
                values = listOf(
                    "VERIFIED_CONSISTENT",
                    "SUSPICIOUS_EDITED",
                    "LIKELY_AI_GENERATED",
                    "SCORE_REGRESSION",
                    "NAME_MISMATCH",
                    "NOT_A_SCOREBOARD"
                ),
                description = "Overall forensic integrity verdict across both halves"
            ),
            "tamperRiskScore" to Schema.integer(description = "0 to 100 tamper/AI-generation risk score"),
            "firstHalfScore" to Schema.string(description = "Score visible on 1st half image, e.g. '1 - 0'"),
            "secondHalfScore" to Schema.string(description = "Score visible on 2nd half image, e.g. '2 - 1'"),
            "progressionValid" to Schema.boolean(description = "True if 2nd half goals >= 1st half goals for both sides"),
            "teamsConsistent" to Schema.boolean(description = "True if home and away team/player names match across both screenshots"),
            "recommendedWinner" to Schema.enumeration(
                values = listOf("HOME", "AWAY", "DRAW", "REVIEW"),
                description = "Recommended dispute resolution winner based on the final score, or REVIEW if flagged"
            ),
            "signals" to Schema.array(
                items = Schema.string(),
                description = "Specific visual/consistency anomalies found (empty if clean)"
            ),
            "summary" to Schema.string(description = "Concise dispute-review summary in 1-2 sentences")
        )
    )

    private fun buildConfig(schema: Schema, level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = schema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun primaryModel(schema: Schema): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(schema, ThinkingLevel.LOW)
        )

    private fun fallbackModel(schema: Schema): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(schema, ThinkingLevel.MINIMAL)
        )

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

    private suspend fun <T> runWithFallback(schema: Schema, block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel(schema)) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary AI scan timed out; failing over to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary AI scan hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel(schema)) }
    }

    suspend fun scanScoreboard(
        context: Context,
        imageUri: Uri,
        expectedOpponentName: String? = null
    ): Result<ScoreboardScanResult> {
        return try {
            val bitmap = withContext(Dispatchers.IO) { decodeScaledBitmap(context, imageUri) }
                ?: return Result.failure(IllegalArgumentException("Unable to read screenshot image."))

            val opponentHint = if (!expectedOpponentName.isNullOrBlank()) {
                "Expected opponent name context: '$expectedOpponentName'. Set namesMatchExpected=false only if clearly contradictory player handles are shown (if only club names are shown, leave true). "
            } else {
                "Set namesMatchExpected=true. "
            }

            val prompt = content {
                image(bitmap)
                text(
                    "Analyze this image submitted as eFootball match proof. " +
                        "1) Extract homeTeam, awayTeam, homeScore, awayScore, and suggestedResult (WIN/DRAW/LOSS from left/home side). " +
                        "2) Carefully inspect for visual tampering or AI-generation tells: mismatched fonts/kerning on digits, " +
                        "blurry or smeared UI text, warped badges/crests, pasted rectangle overlays, inconsistent shadows/compression " +
                        "around the score, missing or nonsensical HUD elements, or hallmarks of generative AI rendering. " +
                        "3) Set isGenuineScoreboard=false and authenticityVerdict=NOT_A_SCOREBOARD if this is not a football scoreboard. " +
                        "Set authenticityVerdict to LIKELY_AUTHENTIC, SUSPICIOUS_EDITED, or LIKELY_AI_GENERATED with a 0-100 tamperRiskScore and concrete tamperSignals. " +
                        opponentHint +
                        "Be conservative and honest: never accuse clean compressed phone screenshots of being fake without visible evidence."
                )
            }

            val rawJson = runWithFallback(scoreboardSchema) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) buffer.append(delta)
                }
                buffer.toString()
            }

            if (rawJson.isBlank()) {
                return Result.failure(IllegalStateException("AI returned an empty scoreboard scan."))
            }

            val obj = JSONObject(rawJson)
            val resultEnum = when (obj.optString("suggestedResult", "DRAW").uppercase()) {
                "WIN" -> MatchResultClaim.WIN
                "LOSS" -> MatchResultClaim.LOSS
                else -> MatchResultClaim.DRAW
            }
            Result.success(
                ScoreboardScanResult(
                    homeTeam = obj.optString("homeTeam", "Home"),
                    awayTeam = obj.optString("awayTeam", "Away"),
                    homeScore = obj.optInt("homeScore", 0),
                    awayScore = obj.optInt("awayScore", 0),
                    suggestedResult = resultEnum,
                    confidence = obj.optString("confidence", "Medium"),
                    notes = obj.optString("notes", "Scoreboard analyzed successfully."),
                    authenticityVerdict = obj.optString("authenticityVerdict", "LIKELY_AUTHENTIC"),
                    tamperRiskScore = obj.optInt("tamperRiskScore", 0).coerceIn(0, 100),
                    tamperSignals = obj.optJSONArray("tamperSignals").toStringList(),
                    isGenuineScoreboard = obj.optBoolean("isGenuineScoreboard", true),
                    namesMatchExpected = obj.optBoolean("namesMatchExpected", true)
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Scoreboard scan timed out after fallback", e)
            Result.failure(Exception("Scan timed out. Please try again with a clearer screenshot."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Scoreboard scan failed", e)
            Result.failure(e)
        }
    }

    suspend fun verifyTwoHalfEvidence(
        context: Context,
        firstHalfUri: Uri,
        secondHalfUri: Uri,
        expectedOpponentName: String
    ): Result<TwoHalfVerificationResult> {
        return try {
            val pair = withContext(Dispatchers.IO) {
                val first = decodeScaledBitmap(context, firstHalfUri)
                val second = decodeScaledBitmap(context, secondHalfUri)
                first to second
            }
            val firstBitmap = pair.first
                ?: return Result.failure(IllegalArgumentException("Unable to read 1st-half screenshot."))
            val secondBitmap = pair.second
                ?: return Result.failure(IllegalArgumentException("Unable to read 2nd-half screenshot."))

            val prompt = content {
                text("IMAGE 1 (Claimed 1st-Half Screenshot):")
                image(firstBitmap)
                text("IMAGE 2 (Claimed 2nd-Half / Full-Time Screenshot):")
                image(secondBitmap)
                text(
                    "Perform a forensic eFootball dispute integrity check comparing IMAGE 1 (1st half) and IMAGE 2 (2nd half / full-time) " +
                        "for a match against '$expectedOpponentName'. Check all four rules:\n" +
                        "1. Authenticity: Look for AI-generated artifacts, warped fonts/logos, pasted score digits, mismatched lighting/compression boxes, or edited overlays on either image.\n" +
                        "2. Score Progression: Verify each team's score in IMAGE 2 is greater than or equal to its score in IMAGE 1. If goals went down, set progressionValid=false and verdict=SCORE_REGRESSION.\n" +
                        "3. Team/Player Consistency: Verify home and away team/player names match between IMAGE 1 and IMAGE 2. If they don't match, set teamsConsistent=false and verdict=NAME_MISMATCH.\n" +
                        "4. Recommendation: If clean & consistent (VERIFIED_CONSISTENT), set recommendedWinner to HOME, AWAY, or DRAW based on IMAGE 2. Otherwise set recommendedWinner=REVIEW.\n" +
                        "Note: Do not penalize normal JPEG compression or cropped phone status bars. Cite specific visible evidence in signals."
                )
            }

            val rawJson = runWithFallback(twoHalfSchema) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) buffer.append(delta)
                }
                buffer.toString()
            }

            if (rawJson.isBlank()) {
                return Result.failure(IllegalStateException("AI returned an empty two-half verification."))
            }

            val obj = JSONObject(rawJson)
            Result.success(
                TwoHalfVerificationResult(
                    verdict = obj.optString("verdict", "VERIFIED_CONSISTENT"),
                    tamperRiskScore = obj.optInt("tamperRiskScore", 0).coerceIn(0, 100),
                    firstHalfScore = obj.optString("firstHalfScore", "? - ?"),
                    secondHalfScore = obj.optString("secondHalfScore", "? - ?"),
                    progressionValid = obj.optBoolean("progressionValid", true),
                    teamsConsistent = obj.optBoolean("teamsConsistent", true),
                    recommendedWinner = obj.optString("recommendedWinner", "REVIEW"),
                    signals = obj.optJSONArray("signals").toStringList(),
                    summary = obj.optString("summary", "Two-half comparison complete.")
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Two-half verification timed out", e)
            Result.failure(Exception("Integrity check timed out. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Two-half verification failed", e)
            Result.failure(e)
        }
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return buildList {
            for (i in 0 until length()) {
                val item = optString(i).trim()
                if (item.isNotEmpty()) add(item)
            }
        }
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        val maxDim = 1280
        var sample = 1
        while (opts.outWidth / sample > maxDim || opts.outHeight / sample > maxDim) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        return context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        }
    }
}
