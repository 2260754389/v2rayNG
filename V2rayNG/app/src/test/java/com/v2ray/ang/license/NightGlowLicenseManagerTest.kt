package com.v2ray.ang.license

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NightGlowLicenseManagerTest {
    @Test
    fun remainingTimeUsesMonotonicElapsedTime() {
        assertEquals(
            3_590L,
            NightGlowLicenseManager.calculateRemainingSeconds(
                expiresAt = 4_600L,
                serverTime = 1_000L,
                elapsedAt = 5_000L,
                currentElapsed = 15_000L
            )
        )
    }

    @Test
    fun remainingTimeNeverBecomesNegative() {
        assertEquals(
            0L,
            NightGlowLicenseManager.calculateRemainingSeconds(
                expiresAt = 1_100L,
                serverTime = 1_000L,
                elapsedAt = 5_000L,
                currentElapsed = 205_000L
            )
        )
    }

    @Test
    fun elapsedClockMovingBackwardsDoesNotExtendLicense() {
        assertEquals(
            3_600L,
            NightGlowLicenseManager.calculateRemainingSeconds(
                expiresAt = 4_600L,
                serverTime = 1_000L,
                elapsedAt = 5_000L,
                currentElapsed = 4_000L
            )
        )
    }

    @Test
    fun cachedBaselineIsRejectedAfterReboot() {
        assertTrue(NightGlowLicenseManager.isSameBoot(12, 12))
        assertFalse(NightGlowLicenseManager.isSameBoot(12, 13))
        assertFalse(NightGlowLicenseManager.isSameBoot(-1, -1))
    }
}
