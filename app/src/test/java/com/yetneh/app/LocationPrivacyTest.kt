package com.yetneh.app

import com.yetneh.app.data.LocationPrivacy
import com.yetneh.app.data.PresenceMapper
import com.yetneh.app.model.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class LocationPrivacyTest {

    private val now = 1_700_000_000_000L
    private val addisLat = 9.0054
    private val addisLng = 38.7636

    @Test
    fun ghostModeAlwaysHidesCoordinates() {
        assertEquals(
            LocationPrecision.HIDDEN,
            LocationPrivacy.resolvePrecision(
                isGhostMode = true,
                fuzzyLocationEnabled = false,
                shareExpiresAtMillis = null,
                nowMillis = now,
            ),
        )
    }

    @Test
    fun expiredShareHidesCoordinates() {
        assertEquals(
            LocationPrecision.HIDDEN,
            LocationPrivacy.resolvePrecision(
                isGhostMode = false,
                fuzzyLocationEnabled = false,
                shareExpiresAtMillis = now - 1L,
                nowMillis = now,
            ),
        )
    }

    @Test
    fun fuzzyUsesApproximatePrecisionAndStaysWithinRadius() {
        assertEquals(
            LocationPrecision.APPROXIMATE,
            LocationPrivacy.resolvePrecision(false, true, null, now),
        )
        val (lat, lng) = LocationPrivacy.coarsePoint(addisLat, addisLng)
        val distanceMeters = distanceKm(addisLat, addisLng, lat, lng) * 1000
        assertTrue(
            "Snapped cell should be within ~500m, was ${distanceMeters}m",
            distanceMeters <= LocationPrivacy.DEFAULT_FUZZY_RADIUS_METERS,
        )
        assertTrue(abs(lat - addisLat) < 0.01)
        assertTrue(abs(lng - addisLng) < 0.01)
    }

    @Test
    fun exactCoordsOnlyGoToNonHiddenViewers() {
        assertTrue(LocationPrivacy.shouldWriteExactTo("friendA", emptySet(), LocationPrecision.EXACT))
        assertFalse(LocationPrivacy.shouldWriteExactTo("friendA", setOf("friendA"), LocationPrecision.EXACT))
        assertTrue(LocationPrivacy.shouldWriteExactTo("friendA", setOf("friendB"), LocationPrecision.EXACT))
        assertFalse(LocationPrivacy.shouldWriteExactTo("friendA", emptySet(), LocationPrecision.APPROXIMATE))
        assertFalse(LocationPrivacy.shouldWriteExactTo("friendA", emptySet(), LocationPrecision.HIDDEN))
    }

    @Test
    fun livenessExpiresWithoutHeartbeat() {
        assertTrue(LocationPrivacy.isLive(false, now - 60_000L, null, now))
        assertFalse(LocationPrivacy.isLive(true, now, null, now))
        assertFalse(LocationPrivacy.isLive(false, now, now - 1L, now))
        assertFalse(LocationPrivacy.isLive(false, now - 20 * 60_000L, null, now))
    }

    @Test
    fun mapperNeverLeaksExactPositionWhenFuzzyOrGhost() {
        val fuzzyState = YetNehUiState(
            myLatitude = addisLat,
            myLongitude = addisLng,
            fuzzyLocationEnabled = true,
        )
        val fuzzyPresence = PresenceMapper.fromState(fuzzyState, batteryPercent = 42, nowMillis = now)
        assertEquals(LocationPrecision.APPROXIMATE, fuzzyPresence.locationPrecision)
        assertNotEquals(addisLat, fuzzyPresence.latitude, 0.000001)
        assertEquals(42, fuzzyPresence.batteryPercent)

        val ghostState = fuzzyState.copy(isGhostMode = true)
        val ghostPresence = PresenceMapper.fromState(ghostState, batteryPercent = 42, nowMillis = now)
        assertEquals(LocationPrecision.HIDDEN, ghostPresence.locationPrecision)
        assertEquals(0.0, ghostPresence.latitude, 0.0)
        assertEquals(0.0, ghostPresence.longitude, 0.0)
        assertFalse(ghostPresence.isLive)
    }

    @Test
    fun distanceKmComputesGreatCircleDistance() {
        val dist = distanceKm(9.0, 38.0, 9.0, 39.0)
        assertTrue("Expected ~109.9 km at 9° latitude, got $dist", abs(dist - 109.9) < 1.0)
    }
}
