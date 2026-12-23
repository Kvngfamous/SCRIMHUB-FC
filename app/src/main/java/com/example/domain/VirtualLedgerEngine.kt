package com.example.domain

import com.example.model.DAILY_FLOOR_COINS
import com.example.model.DEFAULT_RAKE_PERCENT
import com.example.model.MatchResultClaim
import com.example.model.STARTING_PITCH_COINS
import com.example.model.VIRTUAL_STAKE_OPTIONS
import com.example.model.WalletAuditResult
import com.example.model.WalletTransaction
import com.example.model.WalletTxType
import java.security.MessageDigest
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Pure Kotlin mirror of the PostgreSQL virtual coins ledger engine:
 * - Append-only coin_ledger with strict sign and non-negative balance checks.
 * - Fixed stake tiers (100, 250, 500) and burned rake on wins (default 10%).
 * - Elo calculation with repeat-pair (7d) K-factor reduction.
 * - SHA-256 hashing for dual-half screenshot deduplication.
 */
object VirtualLedgerEngine {

    const val DEFAULT_K_FACTOR = 32
    const val REPEAT_PAIR_K_FACTOR = 16
    const val REPEAT_PAIR_THRESHOLD = 2

    sealed class PostResult {
        data class Success(
            val newBalance: Int,
            val entry: WalletTransaction,
            val updatedLedger: List<WalletTransaction>
        ) : PostResult()

        data class Error(val message: String) : PostResult()
    }

    data class SettlementBreakdown(
        val pool: Int,
        val rakeBurned: Int,
        val payoutToUser: Int
    )

    data class EloUpdate(
        val before: Int,
        val after: Int,
        val kFactor: Int,
        val repeatPairReduced: Boolean
    )

    fun isValidStakeTier(stakeCoins: Int): Boolean = stakeCoins in VIRTUAL_STAKE_OPTIONS

    fun starterLedger(nowMillis: Long = System.currentTimeMillis()): List<WalletTransaction> = listOf(
        WalletTransaction(
            id = "tx_signup_starter",
            type = WalletTxType.SIGNUP_BONUS,
            title = "Welcome Bonus",
            amountDelta = STARTING_PITCH_COINS,
            balanceAfter = STARTING_PITCH_COINS,
            note = "welcome bonus",
            timestampMillis = nowMillis
        )
    )

    /**
     * Exact Kotlin equivalent of PostgreSQL `post_ledger()`.
     * Prepends newest entry so UI displays chronological latest-first while keeping append-only history.
     */
    fun postLedger(
        currentBalance: Int,
        currentLedger: List<WalletTransaction>,
        amount: Int,
        kind: WalletTxType,
        title: String,
        matchId: String? = null,
        note: String? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): PostResult {
        if (amount == 0) {
            return PostResult.Error("Ledger amount must be non-zero.")
        }
        when (kind.signRule) {
            1 -> if (amount <= 0) return PostResult.Error("${kind.dbValue} must be positive.")
            -1 -> if (amount >= 0) return PostResult.Error("${kind.dbValue} must be negative.")
        }
        if (kind == WalletTxType.ADMIN_GIFT || kind == WalletTxType.SPONSOR_EVENT) {
            if (note.isNullOrBlank() || note.length < 5) {
                return PostResult.Error("${kind.dbValue} requires an audit note (5+ chars).")
            }
        }
        val newBalance = currentBalance + amount
        if (newBalance < 0) {
            return PostResult.Error("Insufficient credits: balance cannot go negative.")
        }
        val entry = WalletTransaction(
            id = "tx_${nowMillis}_${currentLedger.size + 1}",
            type = kind,
            title = title,
            amountDelta = amount,
            balanceAfter = newBalance,
            matchId = matchId,
            note = note,
            timestampMillis = nowMillis
        )
        return PostResult.Success(
            newBalance = newBalance,
            entry = entry,
            updatedLedger = listOf(entry) + currentLedger
        )
    }

    /**
     * Mirrors PostgreSQL `settle_match()` pool, rake, and payout math.
     * Draw refunds stake with 0 rake burned. Win burns `(pool * rakePercent) / 100`.
     */
    fun calculateSettlement(
        stakeCoins: Int,
        outcome: MatchResultClaim,
        rakePercent: Int = DEFAULT_RAKE_PERCENT
    ): SettlementBreakdown {
        val pool = stakeCoins * 2
        return when (outcome) {
            MatchResultClaim.DRAW -> SettlementBreakdown(
                pool = pool,
                rakeBurned = 0,
                payoutToUser = stakeCoins
            )
            MatchResultClaim.WIN -> {
                val rake = (pool * rakePercent.coerceIn(0, 30)) / 100
                SettlementBreakdown(
                    pool = pool,
                    rakeBurned = rake,
                    payoutToUser = pool - rake
                )
            }
            MatchResultClaim.LOSS -> {
                val rake = (pool * rakePercent.coerceIn(0, 30)) / 100
                SettlementBreakdown(
                    pool = pool,
                    rakeBurned = rake,
                    payoutToUser = 0
                )
            }
        }
    }

    /**
     * Computes Elo change with repeat-pair dampening (mirrors `pair_counts_7d`).
     */
    fun calculateElo(
        currentRating: Int,
        opponentRating: Int,
        outcome: MatchResultClaim,
        matchesVsOpponentLast7d: Int
    ): EloUpdate {
        val repeatReduced = matchesVsOpponentLast7d >= REPEAT_PAIR_THRESHOLD
        val kFactor = if (repeatReduced) REPEAT_PAIR_K_FACTOR else DEFAULT_K_FACTOR
        val expected = 1.0 / (1.0 + 10.0.pow((opponentRating - currentRating) / 400.0))
        val actual = when (outcome) {
            MatchResultClaim.WIN -> 1.0
            MatchResultClaim.DRAW -> 0.5
            MatchResultClaim.LOSS -> 0.0
        }
        val delta = (kFactor * (actual - expected)).roundToInt()
        val updated = (currentRating + delta).coerceAtLeast(100)
        return EloUpdate(
            before = currentRating,
            after = updated,
            kFactor = kFactor,
            repeatPairReduced = repeatReduced
        )
    }

    /**
     * Tops broke players back up to [floorCoins] using `daily_floor_topup`.
     */
    fun calculateFloorTopUpAmount(currentBalance: Int, floorCoins: Int = DAILY_FLOOR_COINS): Int {
        return if (currentBalance < floorCoins) floorCoins - currentBalance else 0
    }

    /**
     * Mirrors PostgreSQL `wallet_audit` sanity view.
     */
    fun auditWallet(
        walletBalance: Int,
        ledger: List<WalletTransaction>,
        totalRakeBurned: Int
    ): WalletAuditResult {
        val ledgerSum = ledger.sumOf { it.amountDelta }
        return WalletAuditResult(
            walletBalance = walletBalance,
            ledgerSum = ledgerSum,
            totalRakeBurned = totalRakeBurned,
            entryCount = ledger.size
        )
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
