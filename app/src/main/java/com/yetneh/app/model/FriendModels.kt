package com.yetneh.app.model

import kotlin.math.*

enum class AppTab(val label: String, val amharic: String) {
    MAP("Map", "ካርታ"),
    CHAT("Chat", "ቻት"),
    CREW("Crew", "ጓደኞች"),
    SETTINGS("Settings", "ቅንብር"),
}

enum class MapThemeMode(val label: String) {
    AUTO("Auto"),
    LIGHT("Light"),
    DARK("Dark"),
}

enum class AppLanguageMode(val label: String) {
    MIX("EN + አማ"),
    ENGLISH("English"),
    AMHARIC("አማርኛ"),
}

enum class ShareDuration(val label: String, val amharic: String, val minutes: Int) {
    CHECK_IN("Pin once", "አንድ ጊዜ", 0),
    THIRTY_MIN("30 min", "30 ደቂቃ", 30),
    ONE_HOUR("1 hr", "1 ሰዓት", 60),
    TWO_HOURS("2 hr", "2 ሰዓት", 120),
}

enum class GhostDuration(val label: String, val amharic: String, val minutes: Int) {
    ONE_HOUR("1 hr", "1 ሰዓት", 60),
    UNTIL_TOMORROW("Until tomorrow", "እስከ ነገ", 720),
    INDEFINITELY("Until I turn off", "እስክመልስ", 0),
}

enum class MeetRsvp(val label: String, val amharic: String) {
    IN("In", "እመጣለሁ"),
    OTW("On my way", "በመንገድ"),
    OUT("Out", "አልችልም"),
}

enum class ChatMessageType {
    TEXT,
    LOCATION_PIN,
    MEET_PLAN,
    PING,
}

enum class ChatDeliveryStatus {
    SENDING,
    SENT,
    FAILED,
}

/** How precisely our coordinates may be published to the group. */
enum class LocationPrecision {
    /** Exact coordinates shared to the group (or to permitted friends only). */
    EXACT,
    /** Coarse ~500m cell published to the group. */
    APPROXIMATE,
    /** No coordinates published at all. */
    HIDDEN,
}

data class ChatMessage(
    val id: String,
    val senderId: String,
    val senderName: String,
    val senderInitials: String,
    val senderColorHex: Int,
    val text: String,
    val timestampMillis: Long,
    val isMe: Boolean,
    val type: ChatMessageType = ChatMessageType.TEXT,
    val attachedLatitude: Double? = null,
    val attachedLongitude: Double? = null,
    val attachedLabel: String? = null,
    val deliveryStatus: ChatDeliveryStatus = ChatDeliveryStatus.SENT,
)

data class StatusPreset(
    val emoji: String,
    val label: String,
    val amharic: String,
)

val DefaultStatusPresets = listOf(
    StatusPreset("☕", "Coffee", "ቡና ላይ"),
    StatusPreset("🚶", "On my way", "በመንገድ ላይ"),
    StatusPreset("📚", "Studying", "ማጥናት ላይ"),
    StatusPreset("🍽️", "Eating", "ምሳ / እራት"),
    StatusPreset("🏋️", "Gym", "ጂም ላይ"),
    StatusPreset("🏠", "At home", "ቤት ነኝ"),
)

val ChatQuickReplies = listOf(
    "የት ነህ?",
    "እመጣለሁ",
    "5 ደቂቃ",
    "ቡና?",
    "አለሁ",
)

data class FriendLocation(
    val id: String,
    val name: String,
    val initials: String,
    val colorHex: Int,
    val latitude: Double,
    val longitude: Double,
    val status: String,
    val statusEmoji: String = "📍",
    val updatedAtMillis: Long,
    val isLive: Boolean,
    val batteryPercent: Int = 82,
    val isGhosted: Boolean = false,
    val lastPingedAtMillis: Long? = null,
    val arrivalAlertEnabled: Boolean = false,
    val shareExpiresAtMillis: Long? = null,
    /** True when the coordinates came from an approximate (~500m) cell. */
    val locationPrecision: LocationPrecision = LocationPrecision.EXACT,
) {
    val hasUsableLocation: Boolean
        get() = !isGhosted && locationPrecision != LocationPrecision.HIDDEN &&
            latitude.isFinite() && longitude.isFinite()
}

data class MeetPin(
    val id: String,
    val title: String,
    val timeLabel: String,
    val latitude: Double,
    val longitude: Double,
    val createdBy: String,
    val createdByUid: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val rsvps: Map<String, String> = emptyMap(),
    val myRsvp: MeetRsvp = MeetRsvp.IN,
    val inCount: Int = 1,
    val otwCount: Int = 0,
)

data class FriendGroup(
    val id: String,
    val name: String,
    val inviteCode: String,
)

val SampleGroups = listOf(
    FriendGroup("grp_weekend_crew", "Weekend Crew", "YET-429"),
)

/** UI-independent snapshot of what this device is willing to publish about itself. */
data class MyPresence(
    val name: String,
    val initials: String,
    val colorHex: Int,
    val latitude: Double,
    val longitude: Double,
    val status: String,
    val statusEmoji: String,
    val locationPrecision: LocationPrecision,
    val isGhostMode: Boolean,
    val ghostExpiresAtMillis: Long?,
    val shareExpiresAtMillis: Long?,
    val hiddenFromFriendIds: Set<String>,
    val mutualGhostRule: Boolean,
    val fuzzyLocationEnabled: Boolean,
    val batteryPercent: Int,
    val updatedAtMillis: Long,
    val arrivalAlertFriendIds: Set<String>,
    val notifyPings: Boolean,
    val notifyChat: Boolean,
    val notifyArrival: Boolean,
) {
    val isLive: Boolean
        get() = !isGhostMode &&
            (shareExpiresAtMillis == null || shareExpiresAtMillis > updatedAtMillis)
}

data class YetNehUiState(
    val currentTab: AppTab = AppTab.MAP,
    val showSplash: Boolean = true,
    val isSignedIn: Boolean = false,
    val userEmail: String = "",
    val authProvider: String = "",
    val authLoading: Boolean = false,
    val authError: String? = null,
    val group: FriendGroup = SampleGroups.first(),
    val myName: String = "You",
    val myLatitude: Double = 9.0054,
    val myLongitude: Double = 38.7636,
    val myStatus: String = "Free for coffee",
    val myStatusEmoji: String = "☕",
    val isGhostMode: Boolean = false,
    val ghostExpiresAtMillis: Long? = null,
    val mutualGhostRule: Boolean = true,
    val fuzzyLocationEnabled: Boolean = false,
    val hiddenFromFriendIds: Set<String> = emptySet(),
    val activeShareDuration: ShareDuration? = null,
    val shareExpiresAtMillis: Long? = null,
    val hasLocationPermission: Boolean = false,
    val onboardingDismissed: Boolean = false,
    val isOffline: Boolean = false,
    val syncError: String? = null,
    val mapThemeMode: MapThemeMode = MapThemeMode.AUTO,
    val languageMode: AppLanguageMode = AppLanguageMode.MIX,
    val notifyPings: Boolean = true,
    val notifyChat: Boolean = true,
    val notifyArrival: Boolean = true,
    val friends: List<FriendLocation> = emptyList(),
    val messages: List<ChatMessage> = emptyList(),
    val unreadChatCount: Int = 0,
    val lastSeenMessageAtMillis: Long = 0L,
    val arrivalAlertFriendIds: Set<String> = emptySet(),
    val selectedFriendId: String? = null,
    val meetPin: MeetPin? = null,
    val toastMessage: String? = null,
    val recenterTrigger: Int = 0,
    val fitAllTrigger: Int = 0,
    val showPrivacyDashboard: Boolean = false,
    val messageReactions: Map<String, Map<String, Int>> = emptyMap(),
    val myReactions: Map<String, String> = emptyMap(),
    val longPressedLatLng: Pair<Double, Double>? = null,
    val showInviteCodePrompt: Boolean = false,
    val hasJoinedCrew: Boolean = false,
    val selectedFriendLocationHistory: List<LocationHistoryPoint> = emptyList(),
) {
    val visibleFriendsCount: Int
        get() = friends.count { it.hasUsableLocation && it.id !in hiddenFromFriendIds }

    val selectedFriend: FriendLocation?
        get() = friends.firstOrNull { it.id == selectedFriendId }

    val locationTrackingEnabled: Boolean
        get() = isSignedIn && hasLocationPermission && !isGhostMode && activeShareDuration != null
}

fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val earthRadiusKm = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2).pow(2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
        sin(dLon / 2).pow(2)
    val c = 2 * atan2(sqrt(a), sqrt(1 - a))
    return earthRadiusKm * c
}

fun formatDistance(km: Double): String {
    return if (km < 1.0) {
        "${(km * 1000).roundToInt()} m"
    } else {
        String.format("%.1f km", km)
    }
}

fun formatTimeAgo(timestampMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
    val diffSec = ((nowMillis - timestampMillis) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60 -> "now"
        diffSec < 3600 -> "${diffSec / 60}m"
        diffSec < 86400 -> "${diffSec / 3600}h"
        else -> "${diffSec / 86400}d"
    }
}

fun formatRemaining(expiresAtMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
    val diffMin = ((expiresAtMillis - nowMillis) / 60_000L).coerceAtLeast(0L)
    return when {
        diffMin < 1 -> "<1m"
        diffMin < 60 -> "${diffMin}m"
        else -> "${diffMin / 60}h ${diffMin % 60}m"
    }
}

object FriendPalette {
    // Plain ARGB integers so models remain pure JVM-testable.
    val Obsidian = 0xFF111111.toInt()
    val Graphite = 0xFF3F3F46.toInt()
    val LiveGreen = 0xFF05944F.toInt()
    val SteelBlue = 0xFF2563EB.toInt()
    val WarmRust = 0xFFC2410C.toInt()
    val Slate = 0xFF475569.toInt()

    private val MemberColors = listOf(
        Obsidian,
        SteelBlue,
        WarmRust,
        LiveGreen,
        Graphite,
        Slate,
        0xFF7C3AED.toInt(),
        0xFF0E7490.toInt(),
    )

    /** Stable color per member UID so avatars remain recognizable across devices. */
    fun forUid(uid: String): Int {
        if (uid.isEmpty()) return Obsidian
        var hash = 0
        for (char in uid) hash = 31 * hash + char.code
        return MemberColors[(hash and Int.MAX_VALUE) % MemberColors.size]
    }
}

/** A single breadcrumb point in a friend's recent location trail. */
data class LocationHistoryPoint(
    val latitude: Double,
    val longitude: Double,
    val timestampMillis: Long,
)
