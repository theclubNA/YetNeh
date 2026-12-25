package com.yetneh.app.ui.screens

import android.content.ClipData
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import com.yetneh.app.model.*
import com.yetneh.app.ui.theme.AlertRed
import com.yetneh.app.ui.theme.EmeraldPrimary
import com.yetneh.app.ui.theme.LiveGreen
import com.yetneh.app.ui.theme.MutedText
import com.yetneh.app.ui.theme.UberBlack
import com.yetneh.app.ui.theme.UberWhite

@Composable
fun PrivacyDashboardScreen(
    state: YetNehUiState,
    onToggleGhostMode: () -> Unit,
    onToggleFuzzy: () -> Unit,
    onToggleMutual: () -> Unit,
    onToggleHideFriend: (String) -> Unit,
    onSelectTimedGhost: (GhostDuration) -> Unit,
    onDismiss: () -> Unit,
    onCopyCode: (String) -> Unit,
    onSwitchGroup: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", modifier = Modifier.size(24.dp))
                }
                Text(
                    text = "Privacy Dashboard",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                IconButton(onClick = {}) { Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(24.dp)) }
            }
            Text(
                text = "Who can see your exact location, and how you're sharing.",
                fontSize = 13.sp,
                color = MutedText,
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        // Ghost status banner
        itemGhostBanner(state, onToggleGhostMode)

        // Privacy mode cards
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            privacyCard(
                title = "Ghost Mode",
                subtitle = if (state.isGhostMode) "Your exact location is hidden from everyone" else "Your exact location is shared with your crew",
                icon = Icons.Rounded.VisibilityOff,
                iconColor = if (state.isGhostMode) AlertRed else EmeraldPrimary,
                isActive = state.isGhostMode,
                onClick = onToggleGhostMode,
            ) {
                GhostDuration.entries.forEach { duration ->
                    AssistChip(
                        onClick = { onSelectTimedGhost(duration) },
                        label = { Text("${duration.label} · ${duration.amharic}", fontSize = 11.sp) },
                    )
                }
            }

            privacyCard(
                title = "Approximate Area (~500m)",
                subtitle = if (state.fuzzyLocationEnabled) "Friends see a neighborhood cell, not your exact street" else "Friends see your exact coordinates",
                icon = Icons.Rounded.Layers,
                iconColor = if (state.fuzzyLocationEnabled) EmeraldPrimary else MutedText,
                isActive = state.fuzzyLocationEnabled,
                onClick = onToggleFuzzy,
            )

            privacyCard(
                title = "Mutual Ghost Rule",
                subtitle = "While you're hidden, you won't see friends' exact pins either",
                icon = Icons.Rounded.SwapHoriz,
                iconColor = if (state.mutualGhostRule) EmeraldPrimary else MutedText,
                isActive = state.mutualGhostRule,
                onClick = onToggleMutual,
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        // Who can see me
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "WHO CAN SEE YOUR EXACT LOCATION",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = MutedText,
            )
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.friends, key = { it.id }) { friend ->
                    val isHidden = friend.id in state.hiddenFromFriendIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable { onToggleHideFriend(friend.id) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (isHidden) Color(0xFF94A3B8) else Color(friend.colorHex)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(friend.initials, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = friend.name,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                            )
                            Text(
                                text = if (friend.isGhosted) {
                                    "${friend.name} is hidden too"
                                } else if (isHidden) {
                                    "Hidden from you"
                                } else {
                                    "Can see your exact location"
                                },
                                fontSize = 12.sp,
                                color = if (isHidden || friend.isGhosted) AlertRed else EmeraldPrimary,
                            )
                        }
                        Box(
                            modifier = Modifier.size(24.dp).clip(CircleShape).background(
                                if (isHidden) Color(0xFFE57373) else Color(0xFFE6F4EC)
                            ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (isHidden) Icons.Rounded.Block else Icons.Rounded.Check,
                                contentDescription = null,
                                tint = if (isHidden) UberWhite else LiveGreen,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
                if (state.friends.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PeopleOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(32.dp),
                                    tint = MutedText,
                                )
                                Text("No friends in your crew yet", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Text(
                                    text = "Share your invite code so friends can join.",
                                    fontSize = 12.sp,
                                    color = MutedText,
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Invite code + share
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Invite code", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MutedText, letterSpacing = 0.8.sp)
                    Text(state.group.inviteCode, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                }
                Row(
                    modifier = Modifier.padding(start = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            scope.launch {
                                clipboard.setClipEntry(
                                    ClipEntry(ClipData.newPlainText("Invite code", state.group.inviteCode))
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Button(
                        onClick = {
                            val shareText = "Join my YetNeh crew (${state.group.name}) · code ${state.group.inviteCode}\nhttps://yetneh.app/join/${state.group.inviteCode}"
                            val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(android.content.Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(
                                android.content.Intent.createChooser(intent, "Share YetNeh invite")
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        Spacer(Modifier.weight(1f))

        // Footer note
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "Privacy notes",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = MutedText,
            )
            Text(
                text = "• Exact coordinates are never sent to Firebase while Ghost Mode is on.\n" +
                    "• Hidden friends cannot read your exact-pin documents.\n" +
                    "• Approximate area shows a ~500m cell around you, not your street.\n" +
                    "• Temporary shares auto-expire and stop publishing your location.",
                fontSize = 12.sp,
                color = MutedText,
                lineHeight = 20.sp,
            )
        }
    }
}

@Composable
private fun itemGhostBanner(state: YetNehUiState, onToggleGhostMode: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (state.isGhostMode) UberBlack.copy(alpha = 0.85f) else MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleGhostMode() }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = if (state.isGhostMode) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                contentDescription = null,
                tint = if (state.isGhostMode) Color(0xFFFF6F6F) else LiveGreen,
                modifier = Modifier.size(24.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (state.isGhostMode) "Ghost Mode is ON" else "You're Visible",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = if (state.isGhostMode) UberWhite else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (state.isGhostMode) {
                        "Tap to go visible · ተደብቄያለሁ"
                    } else {
                        "Your crew can see your exact pin · Tap to hide"
                    },
                    fontSize = 12.sp,
                    color = if (state.isGhostMode) Color(0xFFFFB3BA) else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = state.isGhostMode,
                onCheckedChange = { onToggleGhostMode() },
                colors = SwitchDefaults.colors(
                    checkedTrackColor = if (state.isGhostMode) Color(0xFFFF6F6F).copy(alpha = 0.3f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                    uncheckedTrackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.12f),
                    checkedThumbColor = if (state.isGhostMode) Color(0xFFFF6F6F) else LiveGreen,
                    uncheckedThumbColor = if (state.isGhostMode) Color(0xFFFF6F6F) else LiveGreen,
                ),
            )
        }
    }
}

@Composable
private fun privacyCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconColor: Color,
    isActive: Boolean,
    onClick: () -> Unit,
    trailing: @Composable () -> Unit = {},
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = title) { onClick() },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(
                        if (isActive) iconColor.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(imageVector = icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(18.dp))
                }
                Column {
                    Text(
                        text = title,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = subtitle,
                        fontSize = 12.sp,
                        color = MutedText,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isActive) {
                    Icon(
                        imageVector = Icons.Rounded.ToggleOn,
                        contentDescription = null,
                        tint = EmeraldPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.ToggleOff,
                        contentDescription = null,
                        tint = MutedText,
                        modifier = Modifier.size(18.dp),
                    )
                }
                trailing()
            }
        }
    }
}
