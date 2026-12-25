package com.yetneh.app

import com.yetneh.app.data.LocationPrivacy
import com.yetneh.app.model.FriendLocation
import com.yetneh.app.model.LocationPrecision
import com.yetneh.app.model.ShareDuration
import com.yetneh.app.model.distanceKm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FriendModelsTest {

    @Test
    fun distanceKm_isZeroForSamePoint() {
        val d = distanceKm(9.0054, 38.7636, 9.0054, 38.7636)
        assertEquals(0.0, d, 0.0001)
    }

    @Test
    fun distanceKm_isSymmetric() {
        val a = distanceKm(9.0, 38.0, 10.0, 39.0)
        val b = distanceKm(10.0, 39.0, 9.0, 38.0)
        assertEquals(a, b, 0.0001)
    }

    @Test
    fun friendLocation_hasUsableLocation_respectsGhostAndPrecision() {
        val now = 1_700_000_000_000L
        val live = FriendLocation(
            id = "u1",
            name = "Abel",
            initials = "AB",
            colorHex = 0xFF000000.toInt(),
            latitude = 9.0,
            longitude = 38.0,
            status = "Coffee",
            statusEmoji = "☕",
            updatedAtMillis = now - 60_000L,
            isLive = true,
            batteryPercent = 80,
        )
        assertTrue(live.hasUsableLocation)

        val hidden = live.copy(locationPrecision = LocationPrecision.HIDDEN)
        assertFalse(hidden.hasUsableLocation)

        val ghosted = live.copy(isGhosted = true)
        assertFalse(ghosted.hasUsableLocation)
    }

    @Test
    fun shareDuration_minutesAreExpected() {
        assertEquals(0, ShareDuration.CHECK_IN.minutes)
        assertEquals(30, ShareDuration.THIRTY_MIN.minutes)
        assertEquals(60, ShareDuration.ONE_HOUR.minutes)
        assertEquals(120, ShareDuration.TWO_HOURS.minutes)
    }

    @Test
    fun coarsePoint_isStableForSameInputs() {
        val a = LocationPrivacy.coarsePoint(9.0054, 38.7636)
        val b = LocationPrivacy.coarsePoint(9.0054, 38.7636)
        assertEquals(a.first, b.first, 0.0)
        assertEquals(a.second, b.second, 0.0)
    }

    @Test
    fun resolvePrecision_exactWhenNotGhostNotFuzzyNotExpired() {
        val now = 1_700_000_000_000L
        val p = LocationPrivacy.resolvePrecision(
            isGhostMode = false,
            fuzzyLocationEnabled = false,
            shareExpiresAtMillis = null,
            nowMillis = now,
        )
        assertEquals(LocationPrecision.EXACT, p)
    }
}
