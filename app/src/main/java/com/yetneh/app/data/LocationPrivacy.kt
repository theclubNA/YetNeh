package com.yetneh.app.data

import com.yetneh.app.model.LocationPrecision
import kotlin.math.*

/**
 * Pure, unit-testable privacy rules for location sharing.
 *
 * The app never sends exact GPS to Firestore when Ghost Mode is on, when the live
 * share has expired, or when the user chose approximate location. Per-friend
 * exact sharing is written to separate `viewers/{viewerUid}/pins/{publisherUid}`
 * documents so Firestore rules can prevent hidden friends from reading them.
 */
object LocationPrivacy {

    const val DEFAULT_FUZZY_RADIUS_METERS = 500.0
    private const val METERS_PER_DEGREE_LAT = 111_320.0

    fun resolvePrecision(
        isGhostMode: Boolean,
        fuzzyLocationEnabled: Boolean,
        shareExpiresAtMillis: Long?,
        nowMillis: Long = System.currentTimeMillis(),
    ): LocationPrecision = when {
        isGhostMode -> LocationPrecision.HIDDEN
        shareExpiresAtMillis != null && shareExpiresAtMillis <= nowMillis -> LocationPrecision.HIDDEN
        fuzzyLocationEnabled -> LocationPrecision.APPROXIMATE
        else -> LocationPrecision.EXACT
    }

    /**
     * Snaps a coordinate to the centre of a grid cell roughly [radiusMeters] wide.
     * The real position is guaranteed to be inside the cell (max error ~0.71 * radius).
     */
    fun coarsePoint(
        latitude: Double,
        longitude: Double,
        radiusMeters: Double = DEFAULT_FUZZY_RADIUS_METERS,
    ): Pair<Double, Double> {
        val safeRadius = radiusMeters.coerceIn(50.0, 10_000.0)
        val latStep = safeRadius / METERS_PER_DEGREE_LAT
        val cosLat = cos(Math.toRadians(latitude.coerceIn(-85.0, 85.0))).coerceAtLeast(0.01)
        val lngStep = safeRadius / (METERS_PER_DEGREE_LAT * cosLat)
        val centerLat = (floor(latitude / latStep) * latStep + latStep / 2).coerceIn(-85.0, 85.0)
        val rawLng = floor(longitude / lngStep) * lngStep + lngStep / 2
        val centerLng = ((rawLng + 180.0) % 360.0 + 360.0) % 360.0 - 180.0
        return centerLat to centerLng
    }

    fun shouldWriteExactTo(
        viewerUid: String,
        hiddenFromFriendIds: Set<String>,
        precision: LocationPrecision,
    ): Boolean = precision == LocationPrecision.EXACT && viewerUid !in hiddenFromFriendIds

    fun isLive(
        isGhostMode: Boolean,
        updatedAtMillis: Long,
        shareExpiresAtMillis: Long?,
        nowMillis: Long = System.currentTimeMillis(),
        maxStaleMillis: Long = 10 * 60_000L,
    ): Boolean = !isGhostMode &&
        (shareExpiresAtMillis == null || shareExpiresAtMillis > nowMillis) &&
        (nowMillis - updatedAtMillis) <= maxStaleMillis
}
