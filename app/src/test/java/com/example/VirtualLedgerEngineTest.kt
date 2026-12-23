package com.example

import com.example.domain.VirtualLedgerEngine
import com.example.model.MatchResultClaim
import com.example.model.STARTING_PITCH_COINS
import com.example.model.WalletTxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VirtualLedgerEngineTest {

    @Test
    fun starterLedgerMatchesAuditSum() {
        val ledger = VirtualLedgerEngine.starterLedger()
        val audit = VirtualLedgerEngine.auditWallet(STARTING_PITCH_COINS, ledger, totalRakeBurned = 0)
        assertTrue(audit.isHealthy)
        assertEquals(STARTING_PITCH_COINS, audit.ledgerSum)
    }

    @Test
    fun postLedgerRejectsOverdraftAndWrongSign() {
        val ledger = VirtualLedgerEngine.starterLedger()
        val overdraft = VirtualLedgerEngine.postLedger(
            currentBalance = STARTING_PITCH_COINS,
            currentLedger = ledger,
            amount = -(STARTING_PITCH_COINS + 100),
            kind = WalletTxType.STAKE_LOCK,
            title = "Too large"
        )
        assertTrue(overdraft is VirtualLedgerEngine.PostResult.Error)

        val badSign = VirtualLedgerEngine.postLedger(
            currentBalance = STARTING_PITCH_COINS,
            currentLedger = ledger,
            amount = 100,
            kind = WalletTxType.STAKE_LOCK,
            title = "Positive lock should fail"
        )
        assertTrue(badSign is VirtualLedgerEngine.PostResult.Error)

        val missingAdminNote = VirtualLedgerEngine.postLedger(
            currentBalance = STARTING_PITCH_COINS,
            currentLedger = ledger,
            amount = 50,
            kind = WalletTxType.ADMIN_GIFT,
            title = "Gift",
            note = "hi"
        )
        assertTrue(missingAdminNote is VirtualLedgerEngine.PostResult.Error)
    }

    @Test
    fun settleWinBurnsTenPercentRakeAndDrawBurnsZero() {
        val win = VirtualLedgerEngine.calculateSettlement(stakeCoins = 250, outcome = MatchResultClaim.WIN)
        assertEquals(500, win.pool)
        assertEquals(50, win.rakeBurned)
        assertEquals(450, win.payoutToUser)

        val draw = VirtualLedgerEngine.calculateSettlement(stakeCoins = 250, outcome = MatchResultClaim.DRAW)
        assertEquals(500, draw.pool)
        assertEquals(0, draw.rakeBurned)
        assertEquals(250, draw.payoutToUser)
    }

    @Test
    fun eloDampensGainForRepeatPairLast7d() {
        val normal = VirtualLedgerEngine.calculateElo(1000, 1000, MatchResultClaim.WIN, matchesVsOpponentLast7d = 0)
        val repeat = VirtualLedgerEngine.calculateElo(1000, 1000, MatchResultClaim.WIN, matchesVsOpponentLast7d = 2)
        assertFalse(normal.repeatPairReduced)
        assertTrue(repeat.repeatPairReduced)
        assertEquals(32, normal.kFactor)
        assertEquals(16, repeat.kFactor)
        assertTrue((normal.after - normal.before) > (repeat.after - repeat.before))
    }

    @Test
    fun fixedStakeTiersAndFloorTopUpMatchSchema() {
        assertTrue(VirtualLedgerEngine.isValidStakeTier(100))
        assertTrue(VirtualLedgerEngine.isValidStakeTier(250))
        assertTrue(VirtualLedgerEngine.isValidStakeTier(500))
        assertFalse(VirtualLedgerEngine.isValidStakeTier(50))
        assertEquals(120, VirtualLedgerEngine.calculateFloorTopUpAmount(80))
        assertEquals(0, VirtualLedgerEngine.calculateFloorTopUpAmount(250))
    }

    @Test
    fun sha256ProducesDeterministic64HexChars() {
        val h1 = VirtualLedgerEngine.sha256Hex("first-half".toByteArray())
        val h2 = VirtualLedgerEngine.sha256Hex("first-half".toByteArray())
        val h3 = VirtualLedgerEngine.sha256Hex("second-half".toByteArray())
        assertEquals(64, h1.length)
        assertEquals(h1, h2)
        assertNotEquals(h1, h3)
    }
}
