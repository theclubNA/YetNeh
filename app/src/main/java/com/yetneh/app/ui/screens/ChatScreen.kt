package com.yetneh.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddReaction
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yetneh.app.model.*
import com.yetneh.app.ui.theme.LiveGreen
import com.yetneh.app.ui.theme.MutedText
import com.yetneh.app.ui.theme.UberBlack
import com.yetneh.app.ui.theme.UberWhite

@Composable
fun ChatScreen(
    state: YetNehUiState,
    onSendMessage: (String) -> Unit,
    onShareLocation: () -> Unit,
    onRetryFailed: () -> Unit,
    onJumpToMap: (String?) -> Unit,
    onToggleReaction: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var draft by remember { mutableStateOf("") }
    var filterPlansOnly by remember { mutableStateOf(false) }
    var reactionPickerMessageId by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    val displayedMessages = remember(state.messages, filterPlansOnly) {
        if (filterPlansOnly) {
            state.messages.filter {
                it.type == ChatMessageType.LOCATION_PIN || it.type == ChatMessageType.MEET_PLAN
            }
        } else {
            state.messages
        }
    }

    LaunchedEffect(displayedMessages.size) {
        if (displayedMessages.isNotEmpty()) {
            listState.animateScrollToItem(displayedMessages.size - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = state.group.name,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "ቻት · ${state.friends.count { it.isLive && !it.isGhosted }} live now",
                        style = MaterialTheme.typography.labelSmall,
                        color = LiveGreen,
                    )
                }

                // Segmented All / Plans filter
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Row(modifier = Modifier.padding(3.dp)) {
                        FilterSegment(
                            text = "All",
                            selected = !filterPlansOnly,
                            onClick = { filterPlansOnly = false },
                        )
                        FilterSegment(
                            text = "Plans",
                            selected = filterPlansOnly,
                            onClick = { filterPlansOnly = true },
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        val failedCount = state.messages.count { it.deliveryStatus == ChatDeliveryStatus.FAILED }
        if (failedCount > 0) {
            Surface(
                color = com.yetneh.app.ui.theme.AlertRed.copy(alpha = 0.12f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClickLabel = "Retry failed messages") { onRetryFailed() },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "$failedCount message${if (failedCount == 1) "" else "s"} failed to send",
                        fontSize = 12.sp,
                        color = com.yetneh.app.ui.theme.AlertRed,
                    )
                    Text(
                        text = "Retry",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = com.yetneh.app.ui.theme.AlertRed,
                    )
                }
            }
        }

        // Messages
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (displayedMessages.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (filterPlansOnly) "No pins or plans shared yet." else "No messages yet · Say ሰላም!",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            } else {
                items(displayedMessages, key = { it.id }) { msg ->
                    val msgReactions = state.messageReactions[msg.id] ?: emptyMap()
                    val myReaction = state.myReactions[msg.id]

                    ChatBubbleRow(
                        msg = msg,
                        onOpenLocation = {
                            val friendId = if (msg.isMe) null else msg.senderId
                            onJumpToMap(friendId)
                        },
                        onToggleReaction = { id, emoji ->
                            onToggleReaction(id, emoji)
                        },
                        reactions = msgReactions,
                        myReaction = myReaction,
                        onReactionPicker = { reactionPickerMessageId = msg.id },
                    )
                }
            }
        }

        // Quick reply chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 8.dp),
        ) {
            items(ChatQuickReplies) { chip ->
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClickLabel = "Send quick reply $chip") { onSendMessage(chip) },
                ) {
                    Text(
                        text = chip,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }

        // Composer
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        onClick = onShareLocation,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = "Share pin",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        placeholder = { Text("Message ${state.group.name}…") },
                        singleLine = true,
                        shape = RoundedCornerShape(50),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.onBackground,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        ),
                        modifier = Modifier.weight(1f),
                    )

                    IconButton(
                        onClick = {
                            if (draft.isNotBlank()) {
                                onSendMessage(draft)
                                draft = ""
                            }
                        },
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = reactionPickerMessageId != null,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(150)),
        ) {
            val msgId = reactionPickerMessageId ?: return@AnimatedVisibility
            val msg = displayedMessages.firstOrNull { it.id == msgId } ?: return@AnimatedVisibility
            ReactionPickerDialog(
                onDismiss = { reactionPickerMessageId = null },
                onSelect = { emoji ->
                    onToggleReaction(msgId, emoji)
                    reactionPickerMessageId = null
                },
            )
        }
    }
}

@Composable
private fun FilterSegment(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClickLabel = text) { onClick() },
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun ChatBubbleRow(
    msg: ChatMessage,
    onOpenLocation: () -> Unit,
    onToggleReaction: (String, String) -> Unit,
    reactions: Map<String, Int>,
    myReaction: String?,
    onReactionPicker: () -> Unit,
) {
    val reactionEmojis = listOf("❤️", "🔥", "😂", "👍", "😮", "🥺")

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (msg.isMe) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (!msg.isMe) {
            Box(
                modifier = Modifier
                    .padding(end = 8.dp)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color(msg.senderColorHex)),
                contentAlignment = Alignment.Center,
            ) {
                Text(msg.senderInitials, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }

        Column(
            horizontalAlignment = if (msg.isMe) Alignment.End else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (!msg.isMe) {
                Text(
                    text = msg.senderName,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }

            if (msg.type == ChatMessageType.LOCATION_PIN || msg.type == ChatMessageType.MEET_PLAN) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (msg.type == ChatMessageType.MEET_PLAN) UberBlack else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .widthIn(max = 260.dp)
                        .clickable { onOpenLocation() },
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (msg.type == ChatMessageType.MEET_PLAN) LiveGreen else MaterialTheme.colorScheme.primary
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = UberWhite,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Column {
                            Text(
                                text = msg.attachedLabel ?: "Location Pin",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = if (msg.type == ChatMessageType.MEET_PLAN) UberWhite else MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${msg.text} · View on map",
                                fontSize = 11.sp,
                                color = if (msg.type == ChatMessageType.MEET_PLAN) Color(0xFFD4D4D4) else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (msg.isMe) 18.dp else 4.dp,
                        bottomEnd = if (msg.isMe) 4.dp else 18.dp,
                    ),
                    color = if (msg.isMe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .widthIn(max = 270.dp)
                        .clickable(onClickLabel = "Add reaction") { onReactionPicker() },
                ) {
                    Text(
                        text = msg.text,
                        color = if (msg.isMe) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }

            // Reaction bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (msg.isMe) 4.dp else 34.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (msg.isMe) Arrangement.End else Arrangement.Start,
            ) {
                if (reactions.isNotEmpty()) {
                    reactions.entries.forEach { (emoji, count) ->
                        val isMine = myReaction == emoji
                        Row(
                            modifier = Modifier
                                .clickable { onToggleReaction(msg.id, emoji) }
                                .padding(vertical = 2.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = emoji,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(horizontal = 2.dp),
                            )
                            Text(
                                text = "$count${if (isMine) " · You" else ""}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isMine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (msg.isMe || myReaction != null || reactions.isNotEmpty()) {
                    IconButton(
                        onClick = onReactionPicker,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddReaction,
                            contentDescription = "Add reaction",
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            Text(
                text = buildString {
                    append(formatTimeAgo(msg.timestampMillis))
                    if (msg.isMe) {
                        append(" · ")
                        append(
                            when (msg.deliveryStatus) {
                                ChatDeliveryStatus.SENDING -> "Sending…"
                                ChatDeliveryStatus.SENT -> "Sent"
                                ChatDeliveryStatus.FAILED -> "Failed"
                            },
                        )
                    }
                },
                fontSize = 10.sp,
                color = if (msg.deliveryStatus == ChatDeliveryStatus.FAILED) {
                    com.yetneh.app.ui.theme.AlertRed
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.padding(horizontal = if (msg.isMe) 4.dp else 34.dp),
            )
        }
    }
}

@Composable
private fun ReactionPickerDialog(
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val emojis = listOf("❤️", "🔥", "😂", "👍", "😮", "🥺", "🎉", "🙏", "💯", "😎", "🤔", "👋", "🙌", "💪", "🔥", "✨")

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
        Text(
            text = "React with emoji",
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "Tap to react to this message",
            fontSize = 12.sp,
            color = MutedText,
        )

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            emojis.chunked(6).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    row.forEach { emoji ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .size(56.dp)
                                .clickable(onClickLabel = "React $emoji") {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelect(emoji)
                                    onDismiss()
                                },
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = emoji,
                                    fontSize = 24.sp,
                                    modifier = Modifier.align(Alignment.Center),
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = onDismiss) {
                Text("Close", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
}


