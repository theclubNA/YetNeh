package com.yetneh.app.data

import com.yetneh.app.model.LocationPrecision
import com.yetneh.app.model.MyPresence
import com.yetneh.app.model.YetNehUiState

/** Converts UI state into a privacy-resolved, UI-independent sync snapshot. */
object PresenceMapper {

    fun fromState(
        state: YetNehUiState,
        batteryPercent: Int,
        nowMillis: Long = System.currentTimeMillis(),
    ): MyPresence {
        val precision = LocationPrivacy.resolvePrecision(
            isGhostMode = state.isGhostMode,
            fuzzyLocationEnabled = state.fuzzyLocationEnabled,
            shareExpiresAtMillis = state.shareExpiresAtMillis,
            nowMillis = nowMillis,
        )
        val (publishLat, publishLng) = when (precision) {
            LocationPrecision.EXACT -> state.myLatitude to state.myLongitude
            LocationPrecision.APPROXIMATE -> LocationPrivacy.coarsePoint(state.myLatitude, state.myLongitude)
            LocationPrecision.HIDDEN -> 0.0 to 0.0
        }
        val safeName = state.myName.trim().ifEmpty { "Friend" }
        return MyPresence(
            name = safeName,
            initials = safeName.take(2).uppercase(),
            colorHex = com.yetneh.app.model.FriendPalette.Obsidian,
            latitude = publishLat,
            longitude = publishLng,
            status = state.myStatus,
            statusEmoji = state.myStatusEmoji,
            locationPrecision = precision,
            isGhostMode = state.isGhostMode,
            ghostExpiresAtMillis = state.ghostExpiresAtMillis,
            shareExpiresAtMillis = state.shareExpiresAtMillis,
            hiddenFromFriendIds = state.hiddenFromFriendIds,
            mutualGhostRule = state.mutualGhostRule,
            fuzzyLocationEnabled = state.fuzzyLocationEnabled,
            batteryPercent = batteryPercent.coerceIn(0, 100),
            updatedAtMillis = nowMillis,
            arrivalAlertFriendIds = state.arrivalAlertFriendIds,
            notifyPings = state.notifyPings,
            notifyChat = state.notifyChat,
            notifyArrival = state.notifyArrival,
        )
    }
}
