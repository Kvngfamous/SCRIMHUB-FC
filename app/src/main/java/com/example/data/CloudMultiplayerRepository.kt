package com.example.data

import android.content.Context
import com.example.R
import com.example.model.MatchChatMessage
import com.example.model.MatchFormat
import com.example.model.Platform
import com.example.model.PlayerProfile
import com.example.model.Playstyle
import com.example.model.generatePlayerCode
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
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
import java.util.Date
import java.util.UUID

data class CloudPresencePlayer(
    val profile: PlayerProfile,
    val lastSeenMillis: Long
) {
    fun isActiveNow(nowMillis: Long = System.currentTimeMillis()): Boolean =
        (nowMillis - lastSeenMillis) <= ACTIVE_WINDOW_MILLIS

    companion object {
        const val ACTIVE_WINDOW_MILLIS = 7 * 60_000L // 7 minutes (matches 3-min heartbeat)
    }
}

data class CloudLobbyRecord(
    val id: String,
    val hostId: String,
    val hostProfile: PlayerProfile,
    val roomCode: String,
    val format: MatchFormat,
    val isRankedLadder: Boolean,
    val rules: List<String>,
    val minCleanRating: Int,
    val status: String, // "open", "matched", "closed"
    val guestId: String?,
    val guestName: String?,
    val matchId: String?,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

/**
 * Shared real-time multiplayer repository backed by the provisioned named Firestore database.
 * Powers live online presence, shared lobbies with transactional joining, and 2-player chat.
 */
class CloudMultiplayerRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUid(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google first.")

    fun currentAuthUid(): String? = auth.currentUser?.uid

    suspend fun sendPresenceHeartbeat(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "public_profiles/$uid"
        return try {
            db.document(path).update("updatedAt", FieldValue.serverTimestamp()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Document may not exist yet before onboarding completes — ignore gracefully.
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeOnlinePlayers(): Flow<List<CloudPresencePlayer>> = flow {
        val uid = requireUid()
        val path = "public_profiles"
        // Single-field server-side cutoff (auto-indexed, zero composite index needed)
        // so closed/inactive accounts never consume read quota as installs grow.
        val cutoff = Timestamp(Date(System.currentTimeMillis() - CloudPresencePlayer.ACTIVE_WINDOW_MILLIS))
        emitAll(
            db.collection(path)
                .whereGreaterThanOrEqualTo("updatedAt", cutoff)
                .limit(250)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc -> docToPresencePlayer(doc) }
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

    fun observeCloudLobbies(): Flow<List<CloudLobbyRecord>> = flow {
        val uid = requireUid()
        val path = "lobbies"
        // Only stream open or actively matched rooms so closed history never wastes reads
        // or pushes fresh open rooms out of the limit window.
        emitAll(
            db.collection(path)
                .whereIn("status", listOf("open", "matched"))
                .limit(120)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents
                        .mapNotNull { doc -> docToCloudLobby(doc) }
                        .sortedByDescending { it.createdAtMillis }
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

    suspend fun publishCloudLobby(
        hostProfile: PlayerProfile,
        roomCode: String,
        format: MatchFormat,
        isRankedLadder: Boolean,
        rules: List<String>,
        minCleanRating: Int
    ): Result<CloudLobbyRecord> {
        val uid = try {
            requireUid()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val lobbyId = "lob_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val path = "lobbies/$lobbyId"
        val cleanName = hostProfile.username.trim().take(30).ifBlank { "Player" }
        val cleanRoomCode = roomCode.trim().take(20).ifBlank { "0000-0000" }
        val cleanRules = rules.map { it.trim().take(30) }.filter { it.isNotEmpty() }.take(10)
        val playerCode = generatePlayerCode(uid)
        val payload = mapOf(
            "hostId" to uid,
            "hostName" to cleanName,
            "hostDivision" to hostProfile.division.coerceIn(1, 10).toLong(),
            "hostRegion" to hostProfile.region.trim().take(40).ifBlank { "Abuja" },
            "hostPlatform" to hostProfile.platform.dbValue,
            "hostPlaystyle" to hostProfile.playstyle.label.take(40),
            "hostCleanRating" to hostProfile.cleanRating.coerceIn(0, 100).toLong(),
            "hostReliability" to hostProfile.reliabilityScore.coerceIn(0, 100).toLong(),
            "hostAvgPingBars" to hostProfile.avgPingBars.coerceIn(1.0, 5.0),
            "hostPlayerCode" to playerCode,
            "roomCode" to cleanRoomCode,
            "format" to format.dbValue,
            "isRankedLadder" to isRankedLadder,
            "rules" to cleanRules,
            "minCleanRating" to minCleanRating.coerceIn(0, 100).toLong(),
            "status" to "open",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            db.document(path).set(payload).await()
            val now = System.currentTimeMillis()
            Result.success(
                CloudLobbyRecord(
                    id = lobbyId,
                    hostId = uid,
                    hostProfile = hostProfile.copy(id = uid, playerCodeOverride = playerCode),
                    roomCode = cleanRoomCode,
                    format = format,
                    isRankedLadder = isRankedLadder,
                    rules = cleanRules,
                    minCleanRating = minCleanRating.coerceIn(0, 100),
                    status = "open",
                    guestId = null,
                    guestName = null,
                    matchId = null,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinCloudLobby(lobbyId: String, guestName: String): Result<CloudLobbyRecord> {
        val uid = try {
            requireUid()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val safeId = sanitizeId(lobbyId)
        val path = "lobbies/$safeId"
        val docRef = db.document(path)
        val cleanGuest = guestName.trim().take(30).ifBlank { "Challenger" }
        return try {
            val joined = db.runTransaction { tx ->
                val snap = tx.get(docRef)
                val record = docToCloudLobby(snap)
                    ?: throw IllegalStateException("Lobby no longer exists.")
                if (record.status != "open") {
                    throw IllegalStateException("Another player already joined this room.")
                }
                if (record.hostId == uid) {
                    throw IllegalStateException("You are already hosting this lobby.")
                }
                tx.update(
                    docRef,
                    mapOf(
                        "status" to "matched",
                        "guestId" to uid,
                        "guestName" to cleanGuest,
                        "matchId" to safeId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                record.copy(
                    status = "matched",
                    guestId = uid,
                    guestName = cleanGuest,
                    matchId = safeId,
                    updatedAtMillis = System.currentTimeMillis()
                )
            }.await()
            Result.success(joined)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun closeCloudLobby(lobbyId: String): Result<Unit> {
        val safeId = sanitizeId(lobbyId)
        val path = "lobbies/$safeId"
        return try {
            requireUid()
            db.document(path).update(
                mapOf(
                    "status" to "closed",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeSharedChat(chatId: String): Flow<List<MatchChatMessage>> = flow {
        val uid = requireUid()
        val safeChatId = sanitizeId(chatId)
        val path = "shared_chats/$safeChatId/messages"
        emitAll(
            db.collection("shared_chats").document(safeChatId)
                .collection("messages")
                .whereArrayContains("participantIds", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        val text = doc.getString("text") ?: return@mapNotNull null
                        MatchChatMessage(
                            id = doc.id,
                            matchId = safeChatId,
                            senderId = doc.getString("senderId").orEmpty(),
                            senderName = doc.getString("senderName") ?: "Player",
                            text = text,
                            isPreset = doc.getBoolean("isPreset") == true,
                            reported = doc.getBoolean("reported") == true,
                            timestampMillis = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                ?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    }.sortedBy { it.timestampMillis }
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

    suspend fun sendSharedChatMessage(
        chatId: String,
        opponentUid: String,
        senderName: String,
        text: String,
        isPreset: Boolean,
        messageId: String? = null
    ): Result<Unit> {
        val uid = try {
            requireUid()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val safeChatId = sanitizeId(chatId)
        val safeOpp = sanitizeId(opponentUid)
        if (safeOpp == uid || safeOpp.isBlank()) {
            return Result.failure(IllegalArgumentException("Cannot send shared chat without a valid opponent."))
        }
        val msgId = messageId?.let(::sanitizeId)?.takeIf { it.isNotBlank() }
            ?: "msg_${System.currentTimeMillis()}_${(100..999).random()}"
        val path = "shared_chats/$safeChatId/messages/$msgId"
        val participants = listOf(uid, safeOpp).sorted()
        val payload = mapOf(
            "chatId" to safeChatId,
            "participantIds" to participants,
            "senderId" to uid,
            "senderName" to senderName.trim().take(40).ifBlank { "Player" },
            "text" to text.trim().take(240),
            "isPreset" to isPreset,
            "reported" to false,
            "createdAt" to FieldValue.serverTimestamp()
        )
        return try {
            db.document(path).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun reportSharedChatMessage(chatId: String, messageId: String): Result<Unit> {
        val safeChatId = sanitizeId(chatId)
        val safeMsgId = sanitizeId(messageId)
        val path = "shared_chats/$safeChatId/messages/$safeMsgId"
        return try {
            requireUid()
            db.document(path).update("reported", true).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun docToPresencePlayer(doc: DocumentSnapshot): CloudPresencePlayer? {
        val userId = doc.getString("userId") ?: doc.id
        val username = doc.getString("username") ?: return null
        val updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?.toDate()?.time ?: 0L
        val profile = PlayerProfile(
            id = userId,
            username = username,
            platform = Platform.fromDb(doc.getString("platform") ?: "mobile"),
            region = doc.getString("region") ?: "Abuja",
            division = (doc.get("division") as? Number)?.toInt()?.coerceIn(1, 10) ?: 5,
            playstyle = Playstyle.fromLabel(doc.getString("playstyle") ?: "Quick Counter"),
            cleanRating = (doc.get("cleanRating") as? Number)?.toInt()?.coerceIn(0, 100) ?: 95,
            avgPingBars = (doc.get("avgPingBars") as? Number)?.toDouble()?.coerceIn(1.0, 5.0) ?: 4.0,
            reliabilityScore = (doc.get("reliabilityScore") as? Number)?.toInt()?.coerceIn(0, 100) ?: 95,
            wins = (doc.get("wins") as? Number)?.toInt()?.coerceAtLeast(0) ?: 0,
            draws = (doc.get("draws") as? Number)?.toInt()?.coerceAtLeast(0) ?: 0,
            losses = (doc.get("losses") as? Number)?.toInt()?.coerceAtLeast(0) ?: 0,
            verifiedMatches = (doc.get("verifiedMatches") as? Number)?.toInt()?.coerceAtLeast(0) ?: 0,
            isOnline = (System.currentTimeMillis() - updatedAt) <= CloudPresencePlayer.ACTIVE_WINDOW_MILLIS,
            playerCodeOverride = doc.getString("playerCode")
        )
        return CloudPresencePlayer(profile = profile, lastSeenMillis = updatedAt)
    }

    @Suppress("UNCHECKED_CAST")
    private fun docToCloudLobby(doc: DocumentSnapshot): CloudLobbyRecord? {
        val hostId = doc.getString("hostId") ?: return null
        val hostName = doc.getString("hostName") ?: return null
        val roomCode = doc.getString("roomCode") ?: return null
        val rulesRaw = (doc.get("rules") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        val hostProfile = PlayerProfile(
            id = hostId,
            username = hostName,
            platform = Platform.fromDb(doc.getString("hostPlatform") ?: "mobile"),
            region = doc.getString("hostRegion") ?: "Abuja",
            division = (doc.get("hostDivision") as? Number)?.toInt()?.coerceIn(1, 10) ?: 5,
            playstyle = Playstyle.fromLabel(doc.getString("hostPlaystyle") ?: "Quick Counter"),
            cleanRating = (doc.get("hostCleanRating") as? Number)?.toInt()?.coerceIn(0, 100) ?: 95,
            avgPingBars = (doc.get("hostAvgPingBars") as? Number)?.toDouble()?.coerceIn(1.0, 5.0) ?: 4.0,
            reliabilityScore = (doc.get("hostReliability") as? Number)?.toInt()?.coerceIn(0, 100) ?: 95,
            isOnline = true,
            playerCodeOverride = doc.getString("hostPlayerCode")
        )
        return CloudLobbyRecord(
            id = doc.id,
            hostId = hostId,
            hostProfile = hostProfile,
            roomCode = roomCode,
            format = MatchFormat.fromDb(doc.getString("format") ?: "1_match"),
            isRankedLadder = doc.getBoolean("isRankedLadder") == true,
            rules = rulesRaw,
            minCleanRating = (doc.get("minCleanRating") as? Number)?.toInt()?.coerceIn(0, 100) ?: 0,
            status = doc.getString("status") ?: "open",
            guestId = doc.getString("guestId"),
            guestName = doc.getString("guestName"),
            matchId = doc.getString("matchId"),
            createdAtMillis = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.toDate()?.time ?: System.currentTimeMillis(),
            updatedAtMillis = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.toDate()?.time ?: System.currentTimeMillis()
        )
    }

    companion object {
        fun sanitizeId(raw: String): String =
            raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)

        fun directChatId(uidA: String, uidB: String): String {
            val pair = listOf(sanitizeId(uidA), sanitizeId(uidB)).sorted()
            return "dm_${pair[0]}_${pair[1]}".take(120)
        }

        fun matchChatId(lobbyId: String): String =
            "m_${sanitizeId(lobbyId)}".take(120)
    }
}
