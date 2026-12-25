package com.yetneh.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yetneh.app.model.*
import com.yetneh.app.ui.theme.EmeraldPrimary
import com.yetneh.app.ui.theme.GhostSlate
import com.yetneh.app.ui.theme.LowBatteryRed
import com.yetneh.app.ui.theme.MutedText

@Composable
fun GhostControlSheetContent(
    state: YetNehUiState,
    onToggleGhostMode: () -> Unit,
    onSelectTimedGhost: (GhostDuration) -> Unit,
    onToggleFuzzy: () -> Unit,
    onToggleMutual: () -> Unit,
    onToggleHideFriend: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = if (state.isGhostMode) "Ghost Mode ON" else "You're Visible",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (state.isGhostMode) {
                        "ተደብቄያለሁ · Nobody can see your pin"
                    } else {
                        "አለሁ · ${state.visibleFriendsCount} of ${state.friends.size} friends can see you"
                    },
                    fontSize = 13.sp,
                    color = MutedText,
                )
            }
            Switch(
                checked = state.isGhostMode,
                onCheckedChange = { onToggleGhostMode() },
                colors = SwitchDefaults.colors(
                    checkedTrackColor = GhostSlate,
                    uncheckedTrackColor = EmeraldPrimary.copy(alpha = 0.35f),
                ),
            )
        }

        // Timed ghost pills
        Text(
            text = "Hide for a while",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = MutedText,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(GhostDuration.entries) { duration ->
                AssistChip(
                    onClick = { onSelectTimedGhost(duration) },
                    label = {
                        Text(
                            text = "${duration.label} · ${duration.amharic}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                )
            }
        }

        HorizontalDivider(color = Color.LightGray.copy(alpha = 0.3f))

        // Fuzzy location & mutual toggles
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleFuzzy() }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Approximate area (~500m)", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(
                    "Show your neighborhood instead of exact street",
                    fontSize = 12.sp,
                    color = MutedText,
                )
            }
            Switch(
                checked = state.fuzzyLocationEnabled,
                onCheckedChange = { onToggleFuzzy() },
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleMutual() }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Mutual Ghost rule", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(
                    "Hide friends' pins while you're hidden",
                    fontSize = 12.sp,
                    color = MutedText,
                )
            }
            Switch(
                checked = state.mutualGhostRule,
                onCheckedChange = { onToggleMutual() },
            )
        }

        HorizontalDivider(color = Color.LightGray.copy(alpha = 0.3f))

        // Per-friend visibility
        Text(
            text = "Who can see me",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = MutedText,
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            state.friends.forEach { friend ->
                val isHidden = friend.id in state.hiddenFromFriendIds
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.background)
                        .clickable { onToggleHideFriend(friend.id) }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (isHidden) Color(0xFF94A3B8) else Color(friend.colorHex)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(friend.initials, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    Text(
                        text = friend.name,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (isHidden) "Hidden" else "Can see",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isHidden) MutedText else EmeraldPrimary,
                    )
                }
            }
        }
    }
}

@Composable
fun FriendsSheetContent(
    state: YetNehUiState,
    onCopyCode: (String) -> Unit,
    onFriendRowClick: (FriendLocation) -> Unit,
    onPingClick: (FriendLocation) -> Unit,
    onToggleGhostMode: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = state.group.name,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Code: ${state.group.inviteCode} · ${state.friends.count { it.isLive && !it.isGhosted }} live",
                    fontSize = 13.sp,
                    color = MutedText,
                )
            }
            FilledTonalButton(
                onClick = { onCopyCode(state.group.inviteCode) },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("Copy", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        if (state.isGhostMode) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = GhostSlate,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Ghost ON · ተደብቄያለሁ",
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        fontSize = 13.sp,
                    )
                    TextButton(onClick = onToggleGhostMode) {
                        Text("Go Visible", color = Color(0xFF6EE7B7), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (state.friends.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "ሰላም! Share code ${state.group.inviteCode} to invite friends.",
                    color = MutedText,
                    fontSize = 14.sp,
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.heightIn(max = 380.dp),
            ) {
                items(state.friends, key = { it.id }) { friend ->
                    val dist = formatDistance(
                        distanceKm(state.myLatitude, state.myLongitude, friend.latitude, friend.longitude)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.background)
                            .clickable(enabled = !friend.isGhosted) { onFriendRowClick(friend) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    if (friend.isGhosted) Color(0xFF94A3B8) else Color(friend.colorHex)
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (friend.isGhosted) "••" else friend.initials,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = friend.name,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                )
                                if (friend.isLive && !friend.isGhosted) {
                                    Text(
                                        text = "LIVE",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = EmeraldPrimary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(Color(0xFFD1FAE5))
                                            .padding(horizontal = 5.dp, vertical = 1.dp),
                                    )
                                }
                                if (friend.batteryPercent < 15 && !friend.isGhosted) {
                                    Text(
                                        text = "${friend.batteryPercent}%",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = LowBatteryRed,
                                    )
                                }
                            }
                            Text(
                                text = if (friend.isGhosted) {
                                    "Hidden · ተደብቋል"
                                } else {
                                    "${friend.statusEmoji} ${friend.status} · $dist · ${formatTimeAgo(friend.updatedAtMillis)}"
                                },
                                fontSize = 12.sp,
                                color = MutedText,
                            )
                        }

                        FilledTonalButton(
                            onClick = { onPingClick(friend) },
                            enabled = !friend.isGhosted,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(
                                text = "የት ነህ?",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CheckInDialog(
    initialStatus: String,
    initialEmoji: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String, ShareDuration) -> Unit,
) {
    var statusText by remember { mutableStateOf(initialStatus) }
    var selectedEmoji by remember { mutableStateOf(initialEmoji) }
    var selectedDuration by remember { mutableStateOf(ShareDuration.CHECK_IN) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Check In", fontWeight = FontWeight.Bold)
                Text("አለሁ — drop your pin", fontSize = 12.sp, color = MutedText)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(DefaultStatusPresets) { preset ->
                        FilterChip(
                            selected = selectedEmoji == preset.emoji,
                            onClick = {
                                selectedEmoji = preset.emoji
                                statusText = "${preset.label} (${preset.amharic})"
                            },
                            label = { Text("${preset.emoji} ${preset.amharic}", fontSize = 11.sp) },
                        )
                    }
                }
                OutlinedTextField(
                    value = statusText,
                    onValueChange = { statusText = it },
                    label = { Text("What are you up to?") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "Share duration",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MutedText,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ShareDuration.entries) { duration ->
                        FilterChip(
                            selected = selectedDuration == duration,
                            onClick = { selectedDuration = duration },
                            label = { Text(duration.label, fontSize = 11.sp) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(statusText, selectedEmoji, selectedDuration) },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
            ) {
                Text("Share · እሺ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun MeetHereDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String) -> Unit,
) {
    var title by remember { mutableStateOf("Bole Café Meetup") }
    var timeLabel by remember { mutableStateOf("Today · 6:00 PM") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Meet here pin", fontWeight = FontWeight.Bold)
                Text("እዚህ እንገናኝ", fontSize = 12.sp, color = MutedText)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Place / plan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = timeLabel,
                    onValueChange = { timeLabel = it },
                    label = { Text("When") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(title, timeLabel) },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
            ) {
                Text("Drop pin")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun GroupDialog(
    currentGroup: FriendGroup,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var groupName by remember { mutableStateOf(currentGroup.name) }
    var inviteCode by remember { mutableStateOf(currentGroup.inviteCode) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Group & Invite Code", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = groupName,
                    onValueChange = { groupName = it },
                    label = { Text("Group name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = inviteCode,
                    onValueChange = { inviteCode = it },
                    label = { Text("Invite code") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "Saving copies your invite code and opens a share sheet with a direct join link (yetneh://join/$inviteCode). Only people with the code can see your crew's pins.",
                    fontSize = 12.sp,
                    color = MutedText,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(groupName, inviteCode) },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
fun InviteCodeDialog(
    onDismiss: () -> Unit,
    onJoinCode: (String) -> Unit,
    onCreateCrew: (String, String) -> Unit,
) {
    var joinCode by remember { mutableStateOf("") }
    var crewName by remember { mutableStateOf("") }
    var newCode by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf("join") } // "join" or "create"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = if (mode == "join") "Join a Crew" else "Create a Crew",
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (mode == "join") "Enter an invite code to join your crew's live map." else "Pick a name and code for your new crew.",
                    fontSize = 12.sp,
                    color = MutedText,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (mode == "join") {
                    OutlinedTextField(
                        value = joinCode,
                        onValueChange = { joinCode = it },
                        label = { Text("Invite code (e.g. YET-429)") },
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Text,
                            capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Characters
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextButton(
                        onClick = { mode = "create" },
                        modifier = Modifier.align(Alignment.Start),
                    ) {
                        Text("Don't have a code? Create a crew →")
                    }
                } else {
                    OutlinedTextField(
                        value = crewName,
                        onValueChange = { crewName = it },
                        label = { Text("Crew name (e.g. Weekend Crew)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = newCode,
                        onValueChange = { newCode = it },
                        label = { Text("Invite code (e.g. YET-999)") },
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Text,
                            capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Characters
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = "Only people with this code can see your crew's pins.",
                        fontSize = 11.sp,
                        color = MutedText,
                    )
                    TextButton(
                        onClick = { mode = "join" },
                        modifier = Modifier.align(Alignment.Start),
                    ) {
                        Text("← Already have a code?")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (mode == "join") {
                        val clean = joinCode.trim().uppercase()
                        if (clean.isNotEmpty()) {
                            onJoinCode(clean)
                            onDismiss()
                        }
                    } else {
                        val cleanName = crewName.trim().ifEmpty { "My Crew" }
                        val cleanCode = newCode.trim().uppercase().ifEmpty { "YET-${(100..999).random()}" }
                        if (Regex("^[A-Z0-9-]{3,24}$").matches(cleanCode)) {
                            onCreateCrew(cleanName, cleanCode)
                            onDismiss()
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                enabled = if (mode == "join") joinCode.isNotBlank() else crewName.isNotBlank() && newCode.isNotBlank(),
            ) {
                Text(if (mode == "join") "Join · ጎዳኝ" else "Create · ፍጹም", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (mode == "join") "Skip" else "Cancel")
            }
        },
    )
}
