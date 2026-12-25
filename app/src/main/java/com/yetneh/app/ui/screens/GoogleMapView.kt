package com.yetneh.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.maps.android.compose.*
import com.yetneh.app.R
import com.yetneh.app.model.*
import com.yetneh.app.ui.theme.AmberAccent
import com.yetneh.app.ui.theme.EmeraldPrimary
import com.yetneh.app.ui.theme.GhostSlate
import com.yetneh.app.ui.theme.LowBatteryRed

private data class FriendCluster(
    val members: List<FriendLocation>,
    val center: LatLng,
)

private fun buildClusters(friends: List<FriendLocation>): List<FriendCluster> {
    val visited = mutableSetOf<String>()
    val clusters = mutableListOf<FriendCluster>()
    for (friend in friends) {
        if (friend.id in visited) continue
        val group = mutableListOf(friend)
        visited.add(friend.id)
        for (other in friends) {
            if (other.id in visited) continue
            val dKm = distanceKm(friend.latitude, friend.longitude, other.latitude, other.longitude)
            if (dKm < 0.18) {
                group.add(other)
                visited.add(other.id)
            }
        }
        val avgLat = group.map { it.latitude }.average()
        val avgLng = group.map { it.longitude }.average()
        clusters.add(FriendCluster(members = group, center = LatLng(avgLat, avgLng)))
    }
    return clusters
}

@Composable
fun GoogleMapView(
    state: YetNehUiState,
    onFriendClick: (FriendLocation) -> Unit,
    onClusterClick: (List<FriendLocation>) -> Unit,
    onMeetPinClick: () -> Unit,
    onMapTap: () -> Unit,
    onMapLongClick: (com.google.android.gms.maps.model.LatLng) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (state.mapThemeMode) {
        MapThemeMode.AUTO -> systemDark
        MapThemeMode.LIGHT -> false
        MapThemeMode.DARK -> true
    }

    val mapStyle = remember(darkTheme) {
        val rawRes = if (darkTheme) R.raw.map_style_dark else R.raw.map_style_light
        runCatching { MapStyleOptions.loadRawResourceStyle(context, rawRes) }.getOrNull()
    }

    val myLatLng = LatLng(state.myLatitude, state.myLongitude)
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(myLatLng, 13.4f)
    }

    LaunchedEffect(state.recenterTrigger) {
        if (state.recenterTrigger > 0) {
            cameraPositionState.animate(
                update = CameraUpdateFactory.newLatLngZoom(myLatLng, 14.8f),
                durationMs = 450,
            )
        }
    }

    LaunchedEffect(state.fitAllTrigger) {
        if (state.fitAllTrigger > 0) {
            val points = mutableListOf(myLatLng)
            if (!(state.isGhostMode && state.mutualGhostRule)) {
                state.friends
                    .filter { it.hasUsableLocation }
                    .forEach { points.add(LatLng(it.latitude, it.longitude)) }
            }
            state.meetPin?.let { points.add(LatLng(it.latitude, it.longitude)) }

            if (points.size >= 2) {
                val boundsBuilder = LatLngBounds.builder()
                points.forEach { boundsBuilder.include(it) }
                cameraPositionState.animate(
                    update = CameraUpdateFactory.newLatLngBounds(boundsBuilder.build(), 160),
                    durationMs = 550,
                )
            } else {
                cameraPositionState.animate(
                    update = CameraUpdateFactory.newLatLngZoom(myLatLng, 14.5f),
                    durationMs = 450,
                )
            }
        }
    }

    LaunchedEffect(state.selectedFriendId) {
        val friend = state.selectedFriend
        if (friend != null && friend.hasUsableLocation && !(state.isGhostMode && state.mutualGhostRule)) {
            cameraPositionState.animate(
                update = CameraUpdateFactory.newLatLngZoom(
                    LatLng(friend.latitude, friend.longitude),
                    15.2f,
                ),
                durationMs = 450,
            )
        }
    }

    val visibleFriends = remember(state.friends, state.isGhostMode, state.mutualGhostRule) {
        if (state.isGhostMode && state.mutualGhostRule) {
            emptyList()
        } else {
            state.friends.filter { it.hasUsableLocation }
        }
    }
    val clusters = remember(visibleFriends) { buildClusters(visibleFriends) }

    GoogleMap(
        modifier = modifier.fillMaxSize(),
        cameraPositionState = cameraPositionState,
        properties = MapProperties(
            mapStyleOptions = mapStyle,
            isBuildingEnabled = true,
            isMyLocationEnabled = false,
        ),
        uiSettings = MapUiSettings(
            zoomControlsEnabled = false,
            myLocationButtonEnabled = false,
            compassEnabled = true,
            mapToolbarEnabled = false,
        ),
        onMapClick = { onMapTap() },
        onMapLongClick = { latLng -> onMapLongClick(latLng) },
    ) {
        // Approximate area (~500m) privacy circle
        if (!state.isGhostMode && state.fuzzyLocationEnabled) {
            Circle(
                center = myLatLng,
                radius = 500.0,
                fillColor = EmeraldPrimary.copy(alpha = 0.14f),
                strokeColor = EmeraldPrimary.copy(alpha = 0.55f),
                strokeWidth = 3f,
            )
        }

        // Own marker
        MarkerComposable(
            keys = arrayOf<Any>(
                state.myLatitude,
                state.myLongitude,
                state.isGhostMode,
                state.activeShareDuration?.name ?: "none",
                state.fuzzyLocationEnabled,
            ),
            state = MarkerState(position = myLatLng),
            title = if (state.isGhostMode) "You · ተደብቄያለሁ" else "You · አለሁ",
            snippet = if (state.isGhostMode) {
                "Hidden from group"
            } else if (state.fuzzyLocationEnabled) {
                "${state.myStatus} · ~500m area"
            } else {
                state.myStatus
            },
        ) {
            AvatarPin(
                label = if (state.isGhostMode) "••" else state.myStatusEmoji,
                color = if (state.isGhostMode) GhostSlate else EmeraldPrimary,
                isLive = !state.isGhostMode && state.activeShareDuration != null,
                isLowBattery = false,
                sizeDp = 46,
                isEmoji = !state.isGhostMode,
            )
        }

        // Friend markers & clusters
        clusters.forEach { cluster ->
            if (cluster.members.size == 1) {
                val friend = cluster.members.first()
                if (friend.locationPrecision == LocationPrecision.APPROXIMATE) {
                    Circle(
                        center = LatLng(friend.latitude, friend.longitude),
                        radius = 500.0,
                        fillColor = Color(friend.colorHex).copy(alpha = 0.10f),
                        strokeColor = Color(friend.colorHex).copy(alpha = 0.45f),
                        strokeWidth = 2f,
                    )
                }
                MarkerComposable(
                    keys = arrayOf<Any>(
                        friend.id,
                        friend.latitude,
                        friend.longitude,
                        friend.isLive,
                        friend.batteryPercent,
                        friend.updatedAtMillis,
                        friend.status,
                    ),
                    state = MarkerState(position = LatLng(friend.latitude, friend.longitude)),
                    onClick = {
                        onFriendClick(friend)
                        true // Use our rich floating card instead of default bubble
                    },
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        AvatarPin(
                            label = friend.initials,
                            color = Color(friend.colorHex),
                            isLive = friend.isLive,
                            isLowBattery = friend.batteryPercent < 15,
                            sizeDp = 42,
                            isEmoji = false,
                        )
                        PlaceLabelPill(text = friend.name)
                    }
                }
            } else {
                val count = cluster.members.size
                MarkerComposable(
                    keys = arrayOf<Any>(
                        "cluster",
                        cluster.members.joinToString(",") { it.id },
                    ),
                    state = MarkerState(position = cluster.center),
                    onClick = {
                        onClusterClick(cluster.members)
                        true
                    },
                ) {
                    ClusterPin(
                        count = count,
                        firstColor = Color(cluster.members[0].colorHex),
                        secondColor = Color(cluster.members[1].colorHex),
                    )
                }
            }
        }

        // Location history trail for selected friend
        val history = state.selectedFriendLocationHistory
        if (history.size >= 2) {
            Polyline(
                points = history.map { LatLng(it.latitude, it.longitude) },
                color = Color(0xFF05944F).copy(alpha = 0.6f),
                width = 6f,
            )
        }

        // Meet-Here pin
        val meet = state.meetPin
        if (meet != null) {
            MarkerComposable(
                keys = arrayOf<Any>(meet.id, meet.title, meet.timeLabel),
                state = MarkerState(position = LatLng(meet.latitude, meet.longitude)),
                onClick = {
                    onMeetPinClick()
                    true
                },
            ) {
                MeetHereMapBadge(title = meet.title)
            }
        }
    }
}

@Composable
private fun AvatarPin(
    label: String,
    color: Color,
    isLive: Boolean,
    isLowBattery: Boolean,
    sizeDp: Int,
    isEmoji: Boolean,
) {
    Box(
        modifier = Modifier.size((sizeDp + 12).dp),
        contentAlignment = Alignment.Center,
    ) {
        if (isLive) {
            Box(
                modifier = Modifier
                    .size((sizeDp + 10).dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.24f)),
            )
        }
        Box(
            modifier = Modifier
                .size(sizeDp.dp)
                .shadow(6.dp, CircleShape)
                .clip(CircleShape)
                .background(color)
                .border(2.5.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                color = Color.White,
                fontSize = if (isEmoji) 17.sp else 13.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        if (isLowBattery) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 4.dp, end = 4.dp)
                    .size(13.dp)
                    .clip(CircleShape)
                    .background(LowBatteryRed)
                    .border(1.5.dp, Color.White, CircleShape),
            )
        }
    }
}

@Composable
private fun ClusterPin(
    count: Int,
    firstColor: Color,
    secondColor: Color,
) {
    Box(
        modifier = Modifier.size(58.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(34.dp)
                .clip(CircleShape)
                .background(firstColor)
                .border(2.dp, Color.White, CircleShape),
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(34.dp)
                .clip(CircleShape)
                .background(secondColor)
                .border(2.dp, Color.White, CircleShape),
        )
        Box(
            modifier = Modifier
                .size(32.dp)
                .shadow(5.dp, CircleShape)
                .clip(CircleShape)
                .background(GhostSlate)
                .border(2.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "$count",
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
private fun PlaceLabelPill(text: String) {
    Box(
        modifier = Modifier
            .padding(top = 2.dp)
            .shadow(3.dp, RoundedCornerShape(50))
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.88f))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

@Composable
private fun MeetHereMapBadge(title: String) {
    Box(
        modifier = Modifier
            .shadow(6.dp, RoundedCornerShape(50))
            .clip(RoundedCornerShape(50))
            .background(AmberAccent)
            .border(2.dp, Color.White, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(
            text = "📍 $title",
            color = Color(0xFF451A03),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}
