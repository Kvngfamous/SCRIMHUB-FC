package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.example.model.MatchFormat
import com.example.model.MatchResultClaim
import com.example.model.MatchStatus
import com.example.model.PlayerProfile
import com.example.model.ScoreboardScanResult
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.snapshots
import androidx.annotation.Keep
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = try {
        FirebaseAuth.getInstance().currentUser
    } catch (_: Exception) {
        null
    }

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

@Keep
@IgnoreExtraProperties
data class SyncedMatchRecord(
    val userId: String = "",
    val opponentName: String = "",
    val roomCode: String = "",
    val format: String = "1_match",
    val status: String = "verified",
    val myClaim: String = "win",
    val opponentClaim: String = "loss",
    val pointsDelta: Long = 0L,
    val aiHomeScore: Long? = null,
    val aiAwayScore: Long? = null,
    val aiSuggestedResult: String? = null,
    val aiNotes: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

/**
 * Cloud sync repository backed by the provisioned Firestore Enterprise named database.
 * Uses strict owner-scoped paths matching firestore.rules 1-to-1.
 */
class FirestoreSyncRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before syncing to Firestore.")
    }

    fun observeSyncedMatches(): Flow<List<SyncedMatchRecord>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/synced_matches"
        emitAll(
            db.collection("users").document(uid).collection("synced_matches")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SyncedMatchRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun syncUserProfile(profile: PlayerProfile): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updatePayload = mapOf(
                    "username" to profile.username.take(30).ifBlank { "Player" },
                    "platform" to profile.platform.dbValue,
                    "region" to profile.region.take(40).ifBlank { "Abuja" },
                    "division" to profile.division.coerceIn(1, 10).toLong(),
                    "playstyle" to profile.playstyle.label.take(40),
                    "cleanRating" to profile.cleanRating.coerceIn(0, 100).toLong(),
                    "avgPingBars" to profile.avgPingBars.coerceIn(1.0, 5.0),
                    "reliabilityScore" to profile.reliabilityScore.coerceIn(0, 100).toLong(),
                    "noShowCount" to profile.noShowCount.coerceAtLeast(0).toLong(),
                    "wins" to profile.wins.coerceAtLeast(0).toLong(),
                    "draws" to profile.draws.coerceAtLeast(0).toLong(),
                    "losses" to profile.losses.coerceAtLeast(0).toLong(),
                    "verifiedMatches" to profile.verifiedMatches.coerceAtLeast(0).toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            } else {
                val createPayload = mapOf(
                    "userId" to uid,
                    "username" to profile.username.take(30).ifBlank { "Player" },
                    "platform" to profile.platform.dbValue,
                    "region" to profile.region.take(40).ifBlank { "Abuja" },
                    "division" to profile.division.coerceIn(1, 10).toLong(),
                    "playstyle" to profile.playstyle.label.take(40),
                    "cleanRating" to profile.cleanRating.coerceIn(0, 100).toLong(),
                    "avgPingBars" to profile.avgPingBars.coerceIn(1.0, 5.0),
                    "reliabilityScore" to profile.reliabilityScore.coerceIn(0, 100).toLong(),
                    "noShowCount" to profile.noShowCount.coerceAtLeast(0).toLong(),
                    "wins" to profile.wins.coerceAtLeast(0).toLong(),
                    "draws" to profile.draws.coerceAtLeast(0).toLong(),
                    "losses" to profile.losses.coerceAtLeast(0).toLong(),
                    "verifiedMatches" to profile.verifiedMatches.coerceAtLeast(0).toLong(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncMatchRecord(
        matchId: String,
        opponentName: String,
        roomCode: String,
        format: MatchFormat,
        status: MatchStatus,
        myClaim: MatchResultClaim,
        opponentClaim: MatchResultClaim,
        pointsDelta: Int,
        scanResult: ScoreboardScanResult?
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/synced_matches/$matchId"
        return try {
            val uid = requireUserId()
            val safeId = matchId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
            docPath = "users/$uid/synced_matches/$safeId"
            val payload = buildMap<String, Any?> {
                put("userId", uid)
                put("opponentName", opponentName.take(40).ifBlank { "Opponent" })
                put("roomCode", roomCode.take(20).ifBlank { "0000-0000" })
                put("format", format.dbValue)
                put("status", status.dbValue)
                put("myClaim", myClaim.dbValue)
                put("opponentClaim", opponentClaim.dbValue)
                put("pointsDelta", pointsDelta.coerceIn(0, 1000).toLong())
                if (scanResult != null) {
                    put("aiHomeScore", scanResult.homeScore.coerceIn(0, 99).toLong())
                    put("aiAwayScore", scanResult.awayScore.coerceIn(0, 99).toLong())
                    put("aiSuggestedResult", scanResult.suggestedResult.name.take(20))
                    put("aiNotes", scanResult.notesWithAuthenticity())
                }
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }.filterValues { it != null }
            db.document(docPath).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncTournamentEntry(
        tournamentId: String,
        cupName: String,
        roundReached: String,
        registered: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tournaments/$tournamentId"
        return try {
            val uid = requireUserId()
            val safeId = tournamentId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
            docPath = "users/$uid/tournaments/$safeId"
            val docRef = db.document(docPath)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "roundReached" to roundReached.take(40),
                        "registered" to registered,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "cupName" to cupName.take(80),
                        "roundReached" to roundReached.take(40),
                        "registered" to registered,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeMatchChat(matchId: String): Flow<List<com.example.model.MatchChatMessage>> = flow {
        val uid = requireUserId()
        val safeMatchId = matchId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
        val path = "users/$uid/match_chats/$safeMatchId/messages"
        emitAll(
            db.collection("users").document(uid)
                .collection("match_chats").document(safeMatchId)
                .collection("messages")
                .orderBy("createdAt")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        val text = doc.getString("text") ?: return@mapNotNull null
                        com.example.model.MatchChatMessage(
                            id = doc.id,
                            matchId = safeMatchId,
                            senderId = doc.getString("senderId").orEmpty(),
                            senderName = doc.getString("senderName") ?: "Player",
                            text = text,
                            isPreset = doc.getBoolean("isPreset") == true,
                            reported = doc.getBoolean("reported") == true,
                            timestampMillis = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                ?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    suspend fun sendMatchChatMessage(
        matchId: String,
        messageId: String,
        senderId: String,
        senderName: String,
        text: String,
        isPreset: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/match_chats/$matchId/messages/$messageId"
        return try {
            val uid = requireUserId()
            val safeMatchId = matchId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
            val safeMsgId = messageId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
            docPath = "users/$uid/match_chats/$safeMatchId/messages/$safeMsgId"
            val payload = mapOf(
                "userId" to uid,
                "matchId" to safeMatchId,
                "senderId" to senderId.take(128).ifBlank { uid },
                "senderName" to senderName.take(40).ifBlank { "Player" },
                "text" to text.take(240),
                "isPreset" to isPreset,
                "reported" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.document(docPath).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun reportMatchChatMessage(matchId: String, messageId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/match_chats/$matchId/messages/$messageId"
        return try {
            val uid = requireUserId()
            val safeMatchId = matchId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
            val safeMsgId = messageId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
            docPath = "users/$uid/match_chats/$safeMatchId/messages/$safeMsgId"
            db.document(docPath).update("reported", true).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }
}
