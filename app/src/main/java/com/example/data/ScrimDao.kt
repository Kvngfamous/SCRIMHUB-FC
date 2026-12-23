package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ScrimDao {
    // Profiles
    @Query("SELECT * FROM profiles")
    fun observeProfiles(): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM profiles")
    suspend fun getAllProfiles(): List<ProfileEntity>

    @Query("SELECT * FROM profiles WHERE id = :id")
    suspend fun getProfileById(id: String): ProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: ProfileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfiles(profiles: List<ProfileEntity>)

    @Query("DELETE FROM profiles")
    suspend fun clearProfiles()

    // Lobbies
    @Query("SELECT * FROM lobbies WHERE status = 'open' ORDER BY createdAt DESC")
    fun observeOpenLobbies(): Flow<List<LobbyEntity>>

    @Query("SELECT * FROM lobbies WHERE id = :id")
    suspend fun getLobbyById(id: String): LobbyEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLobby(lobby: LobbyEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLobbies(lobbies: List<LobbyEntity>)

    @Query("DELETE FROM lobbies")
    suspend fun clearLobbies()

    // Matches
    @Query("SELECT * FROM matches ORDER BY joinedAt DESC")
    fun observeMatches(): Flow<List<MatchEntity>>

    @Query("SELECT * FROM matches WHERE id = :id")
    suspend fun getMatchById(id: String): MatchEntity?

    @Query("SELECT * FROM matches WHERE hostId = :playerId OR guestId = :playerId ORDER BY joinedAt DESC")
    suspend fun getMatchesForPlayer(playerId: String): List<MatchEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMatch(match: MatchEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMatches(matches: List<MatchEntity>)

    @Query("DELETE FROM matches")
    suspend fun clearMatches()

    // Match Ratings
    @Query("SELECT * FROM match_ratings ORDER BY createdAt DESC")
    fun observeRatings(): Flow<List<MatchRatingEntity>>

    @Query("SELECT * FROM match_ratings WHERE matchId = :matchId")
    suspend fun getRatingsForMatch(matchId: String): List<MatchRatingEntity>

    @Query("SELECT * FROM match_ratings WHERE rateeId = :playerId ORDER BY createdAt DESC")
    suspend fun getRatingsReceivedBy(playerId: String): List<MatchRatingEntity>

    @Query("SELECT * FROM match_ratings WHERE raterId = :playerId ORDER BY createdAt DESC")
    suspend fun getRatingsSubmittedBy(playerId: String): List<MatchRatingEntity>

    @Query("SELECT * FROM match_ratings WHERE (raterId = :a AND rateeId = :b) OR (raterId = :b AND rateeId = :a) ORDER BY createdAt DESC")
    suspend fun getRatingsBetweenPair(a: String, b: String): List<MatchRatingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRating(rating: MatchRatingEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRatings(ratings: List<MatchRatingEntity>)

    @Query("DELETE FROM match_ratings")
    suspend fun clearRatings()

    // Weekly Leaderboard
    @Query("SELECT * FROM weekly_leaderboard ORDER BY points DESC")
    fun observeLeaderboard(): Flow<List<WeeklyLeaderboardEntity>>

    @Query("SELECT * FROM weekly_leaderboard WHERE playerId = :playerId")
    suspend fun getLeaderboardRow(playerId: String): WeeklyLeaderboardEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLeaderboardRow(row: WeeklyLeaderboardEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLeaderboardRows(rows: List<WeeklyLeaderboardEntity>)

    @Query("DELETE FROM weekly_leaderboard")
    suspend fun clearLeaderboard()
}
