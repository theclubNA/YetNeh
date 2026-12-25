package com.yetneh.app.ui.screens

import android.content.ClipData
import android.content.Intent
import android.location.Geocoder
import android.net.Uri
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yetneh.app.BuildConfig
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.yetneh.app.model.*
import com.yetneh.app.ui.AppStrings
import com.yetneh.app.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YetNehScreen(
    state: YetNehUiState,
    onSplashFinished: () -> Unit,
    onSignInWithGoogle: () -> Unit,
    onSignInWithEmail: (String, String, String, Boolean) -> Unit,
    onContinueAsGuest: () -> Unit,
    onSignOut: () -> Unit,
    onSelectTab: (AppTab) -> Unit,
    onToggleGhostMode: () -> Unit,
    onSelectTimedGhost: (GhostDuration) -> Unit,
    onToggleFuzzy: () -> Unit,
    onToggleMutual: () -> Unit,
    onToggleHideFriend: (String) -> Unit,
    onCheckIn: (String, String, ShareDuration) -> Unit,
    onStopLiveShare: () -> Unit,
    onPingFriend: (FriendLocation) -> Unit,
    onToggleArrivalAlert: (String) -> Unit,
    onCreateMeetPin: (String, String) -> Unit,
    onUpdateMeetRsvp: (MeetRsvp) -> Unit,
    onClearMeetPin: () -> Unit,
    onSelectFriend: (String?) -> Unit,
    onRecenter: () -> Unit,
    onFitAll: () -> Unit,
    onSwitchGroup: (String, String) -> Unit,
    onSendChatMessage: (String) -> Unit,
    onShareLocationInChat: () -> Unit,
    onRetryFailedMessages: () -> Unit,
    onJumpToMapFromChat: (String?) -> Unit,
    onMessageFriend: (FriendLocation) -> Unit,
    onUpdateProfileName: (String) -> Unit,
    onSetMapThemeMode: (MapThemeMode) -> Unit,
    onSetLanguageMode: (AppLanguageMode) -> Unit,
    onSetNotifications: (Boolean, Boolean, Boolean) -> Unit,
    onRequestLocation: () -> Unit,
    onDismissOnboarding: () -> Unit,
    onDismissSyncError: () -> Unit,
    onConsumeToast: () -> Unit,
    onOpenPrivacyDashboard: () -> Unit,
    onClosePrivacyDashboard: () -> Unit,
    onToggleReaction: (String, String) -> Unit,
    onMapLongClick: (Double, Double) -> Unit,
    onCreateMeetPinAt: (String, String, Double, Double) -> Unit,
    onClearLongPressedLatLng: () -> Unit,
    onShowInviteCodePrompt: () -> Unit,
    onMarkInviteCodeHandled: () -> Unit,
    onJoinInviteCode: (String) -> Unit,
    onCreateCrew: (String, String) -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var showGhostSheet by remember { mutableStateOf(false) }
    var showCheckInDialog by remember { mutableStateOf(false) }
    var showMeetDialog by remember { mutableStateOf(false) }
    var showGroupDialog by remember { mutableStateOf(false) }
    var showMeetCard by remember { mutableStateOf(false) }

    LaunchedEffect(state.toastMessage) {
        val message = state.toastMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Short)
            onConsumeToast()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = UberBlack,
                        contentColor = UberWhite,
                        shape = RoundedCornerShape(12.dp),
                    )
                }
            },
            bottomBar = {
                YetNehBottomBar(
                    currentTab = state.currentTab,
                    languageMode = state.languageMode,
                    unreadChatCount = state.unreadChatCount,
                    onSelectTab = { tab ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectTab(tab)
                    },
                )
            },
            containerColor = MaterialTheme.colorScheme.background,
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                if (state.syncError != null && !state.isOffline) {
                    Surface(
                        color = com.yetneh.app.ui.theme.AlertRed.copy(alpha = 0.12f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onDismissSyncError() },
                    ) {
                        Text(
                            text = "Sync warning: ${state.syncError} · Tap to dismiss",
                            color = com.yetneh.app.ui.theme.AlertRed,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                        )
                    }
                }

                // Gate all tabs behind having joined a crew
                if (state.isSignedIn && !state.hasJoinedCrew) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .padding(horizontal = 32.dp)
                                .defaultMinSize(300.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Groups,
                                    contentDescription = null,
                                    modifier = Modifier.size(48.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = "Join a Crew",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "You need an invite code to see your crew's live map and chat. Ask a friend for their code, or create your own crew.",
                                    fontSize = 13.sp,
                                    color = MutedText,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    lineHeight = 20.sp,
                                )
                                Spacer(Modifier.height(8.dp))
                                Button(
                                    onClick = onShowInviteCodePrompt,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                ) {
                                    Text("Enter invite code / Create crew", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                } else {
                    AnimatedContent(
                        targetState = state.currentTab,
                        transitionSpec = {
                            (fadeIn(tween(200)) + slideInHorizontally(tween(220)) { if (targetState.ordinal > initialState.ordinal) 48 else -48 })
                                .togetherWith(fadeOut(tween(150)))
                        },
                        label = "tabTransition",
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f),
                    ) { tab ->
                        when (tab) {
                            AppTab.MAP -> MapTabContent(
                                state = state,
                                showMeetCard = showMeetCard,
                                onSetShowMeetCard = { showMeetCard = it },
                                onOpenGhostSheet = { showGhostSheet = true },
                                onOpenCheckIn = { showCheckInDialog = true },
                                onOpenMeetDialog = { showMeetDialog = true },
                                onOpenGroupDialog = { showGroupDialog = true },
                                onToggleGhostMode = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onToggleGhostMode()
                                },
                                onStopLiveShare = onStopLiveShare,
                                onSelectFriend = onSelectFriend,
                                onPingFriend = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onPingFriend(it)
                                },
                                onMessageFriend = onMessageFriend,
                                onDirections = { friend ->
                                    val uri = Uri.parse("google.navigation:q=${friend.latitude},${friend.longitude}")
                                    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                                        setPackage("com.google.android.apps.maps")
                                    }
                                    runCatching { context.startActivity(intent) }.onFailure {
                                        context.startActivity(
                                            Intent(
                                                Intent.ACTION_VIEW,
                                                Uri.parse("https://maps.google.com/?q=${friend.latitude},${friend.longitude}"),
                                            )
                                        )
                                    }
                                },
                                onToggleArrival = onToggleArrivalAlert,
                                onUpdateMeetRsvp = onUpdateMeetRsvp,
                                onClearMeetPin = {
                                    showMeetCard = false
                                    onClearMeetPin()
                                },
                                onRecenter = onRecenter,
                                onFitAll = onFitAll,
                                onRequestLocation = onRequestLocation,
                                onCheckIn = { note, emoji, duration ->
                                    onCheckIn(note, emoji, duration)
                                    showCheckInDialog = false
                                },
                                onMapLongClick = { lat, lng ->
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onMapLongClick(lat, lng)
                                    showMeetDialog = true
                                },
                            )

                            AppTab.CHAT -> ChatScreen(
                                state = state,
                                onSendMessage = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSendChatMessage(it)
                                },
                                onShareLocation = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onShareLocationInChat()
                                },
                                onRetryFailed = onRetryFailedMessages,
                                onJumpToMap = onJumpToMapFromChat,
                                onToggleReaction = { messageId, emoji ->
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleReaction(messageId, emoji)
                                },
                            )

                            AppTab.CREW -> CrewScreen(
                                state = state,
                                onSwitchGroup = onSwitchGroup,
                                onPingFriend = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onPingFriend(it)
                                },
                                onMessageFriend = onMessageFriend,
                                onLocateFriend = { friend ->
                                    onSelectFriend(friend.id)
                                    onSelectTab(AppTab.MAP)
                                },
                            )

                            AppTab.SETTINGS -> SettingsScreen(
                                state = state,
                                onUpdateName = onUpdateProfileName,
                                onToggleGhostMode = onToggleGhostMode,
                                onToggleFuzzy = onToggleFuzzy,
                                onToggleMutual = onToggleMutual,
                                onSetMapTheme = onSetMapThemeMode,
                                onSetLanguage = onSetLanguageMode,
                                onSetNotifications = onSetNotifications,
                                onSignOut = onSignOut,
                                onOpenPrivacyDashboard = onOpenPrivacyDashboard,
                            )
                        }
                    }
                }
            }
        }

        // Uber-style Sign-In screen (shown after splash when signed out)
        AnimatedVisibility(
            visible = !state.showSplash && !state.isSignedIn,
            enter = fadeIn(tween(260)),
            exit = fadeOut(tween(200)),
        ) {
            SignInScreen(
                isLoading = state.authLoading,
                errorMessage = state.authError,
                onSignInWithGoogle = onSignInWithGoogle,
                onSignInWithEmail = onSignInWithEmail,
                onContinueAsGuest = onContinueAsGuest,
            )
        }

        // Friendly first-run permission overlay (after splash & sign-in)
        AnimatedVisibility(
            visible = !state.showSplash && state.isSignedIn && !state.onboardingDismissed,
            enter = fadeIn(tween(260)),
            exit = fadeOut(tween(200)),
        ) {
            OnboardingOverlay(
                onEnableLocation = {
                    onRequestLocation()
                    onDismissOnboarding()
                },
                onSkip = onDismissOnboarding,
            )
        }

        // Signature Uber-style pure black "YetNeh" splash launch screen
        AnimatedVisibility(
            visible = state.showSplash,
            enter = fadeIn(tween(100)),
            exit = fadeOut(tween(380)),
        ) {
            YetNehSplashScreen(onFinished = onSplashFinished)
        }
    }

    if (showGhostSheet) {
        ModalBottomSheet(
            onDismissRequest = { showGhostSheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            GhostControlSheetContent(
                state = state,
                onToggleGhostMode = onToggleGhostMode,
                onSelectTimedGhost = {
                    onSelectTimedGhost(it)
                    showGhostSheet = false
                },
                onToggleFuzzy = onToggleFuzzy,
                onToggleMutual = onToggleMutual,
                onToggleHideFriend = onToggleHideFriend,
            )
        }
    }

    if (showCheckInDialog) {
        CheckInDialog(
            initialStatus = state.myStatus,
            initialEmoji = state.myStatusEmoji,
            onDismiss = { showCheckInDialog = false },
            onConfirm = { note, emoji, duration ->
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onCheckIn(note, emoji, duration)
                showCheckInDialog = false
            },
        )
    }

    if (showMeetDialog) {
        MeetHereDialog(
            onDismiss = { showMeetDialog = false },
            onCreate = { title, timeLabel ->
                state.longPressedLatLng?.let { (lat, lng) ->
                    onCreateMeetPinAt(title, timeLabel, lat, lng)
                    onClearLongPressedLatLng()
                } ?: run {
                    onCreateMeetPin(title, timeLabel)
                }
                showMeetDialog = false
                showMeetCard = true
            },
        )
    }

    if (showGroupDialog) {
        GroupDialog(
            currentGroup = state.group,
            onDismiss = { showGroupDialog = false },
            onSave = { name, code ->
                val cleanCode = code.trim().uppercase()
                scope.launch {
                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Invite code", cleanCode)))
                }
                onSwitchGroup(name, cleanCode)
                showGroupDialog = false
                val shareText = "Join my YetNeh crew ($name) · code $cleanCode\nhttps://yetneh.app/join/$cleanCode"
                runCatching {
                    context.startActivity(
                        Intent.createChooser(
                            Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            },
                            "Share YetNeh invite",
                        ),
                    )
                }
            },
        )
    }

    if (state.showPrivacyDashboard) {
        PrivacyDashboardScreen(
            state = state,
            onToggleGhostMode = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onToggleGhostMode()
            },
            onToggleFuzzy = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggleFuzzy()
            },
            onToggleMutual = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggleMutual()
            },
            onToggleHideFriend = { friendId ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggleHideFriend(friendId)
            },
            onSelectTimedGhost = { duration ->
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onSelectTimedGhost(duration)
            },
            onDismiss = onClosePrivacyDashboard,
            onCopyCode = { code ->
                scope.launch {
                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Invite code", code)))
                }
            },
            onSwitchGroup = { name, code ->
                onSwitchGroup(name, code)
                onClosePrivacyDashboard()
            },
            modifier = Modifier.fillMaxSize(),
        )
    }

    if (state.showInviteCodePrompt) {
        InviteCodeDialog(
            onJoinCode = { code ->
                onMarkInviteCodeHandled()
                onJoinInviteCode(code)
            },
            onCreateCrew = { name, code ->
                onMarkInviteCodeHandled()
                onCreateCrew(name, code)
            },
            onDismiss = { /* cannot dismiss until they join or create */ },
        )
    }
}

@Composable
private fun YetNehBottomBar(
    currentTab: AppTab,
    languageMode: AppLanguageMode,
    unreadChatCount: Int,
    onSelectTab: (AppTab) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BottomNavItem(AppTab.MAP, Icons.Rounded.Map, currentTab == AppTab.MAP, 0, languageMode) { onSelectTab(AppTab.MAP) }
                BottomNavItem(AppTab.CHAT, Icons.Rounded.ChatBubble, currentTab == AppTab.CHAT, unreadChatCount, languageMode) { onSelectTab(AppTab.CHAT) }
                BottomNavItem(AppTab.CREW, Icons.Rounded.Groups, currentTab == AppTab.CREW, 0, languageMode) { onSelectTab(AppTab.CREW) }
                BottomNavItem(AppTab.SETTINGS, Icons.Rounded.Settings, currentTab == AppTab.SETTINGS, 0, languageMode) { onSelectTab(AppTab.SETTINGS) }
            }
        }
    }
}

@Composable
private fun BottomNavItem(
    tab: AppTab,
    icon: ImageVector,
    selected: Boolean,
    badgeCount: Int,
    languageMode: AppLanguageMode,
    onClick: () -> Unit,
) {
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onBackground
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClickLabel = "${tab.label} tab") { onClick() }
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .defaultMinSize(minHeight = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box {
            Icon(
                imageVector = icon,
                contentDescription = tab.label,
                tint = contentColor,
                modifier = Modifier.size(22.dp),
            )
            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 5.dp, y = (-3).dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(LiveGreen),
                )
            }
        }
        Text(
            text = AppStrings.tab(tab, languageMode),
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = contentColor,
        )
    }
}

@Composable
private fun MapTabContent(
    state: YetNehUiState,
    showMeetCard: Boolean,
    onSetShowMeetCard: (Boolean) -> Unit,
    onOpenGhostSheet: () -> Unit,
    onOpenCheckIn: () -> Unit,
    onOpenMeetDialog: () -> Unit,
    onOpenGroupDialog: () -> Unit,
    onToggleGhostMode: () -> Unit,
    onStopLiveShare: () -> Unit,
    onSelectFriend: (String?) -> Unit,
    onPingFriend: (FriendLocation) -> Unit,
    onMessageFriend: (FriendLocation) -> Unit,
    onDirections: (FriendLocation) -> Unit,
    onToggleArrival: (String) -> Unit,
    onUpdateMeetRsvp: (MeetRsvp) -> Unit,
    onClearMeetPin: () -> Unit,
    onRecenter: () -> Unit,
    onFitAll: () -> Unit,
    onRequestLocation: () -> Unit,
    onCheckIn: (String, String, ShareDuration) -> Unit,
    onMapLongClick: (Double, Double) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    Box(modifier = Modifier.fillMaxSize()) {
        GoogleMapView(
            state = state,
            onFriendClick = { friend ->
                onSetShowMeetCard(false)
                onSelectFriend(friend.id)
            },
            onClusterClick = { onSelectFriend(it.firstOrNull()?.id) },
            onMeetPinClick = {
                onSelectFriend(null)
                onSetShowMeetCard(true)
            },
            onMapTap = {
                onSelectFriend(null)
                onSetShowMeetCard(false)
            },
            onMapLongClick = { latLng ->
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onMapLongClick(latLng.latitude, latLng.longitude)
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (!BuildConfig.HAS_MAPS_API_KEY) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = UberBlack,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Maps API key missing", fontWeight = FontWeight.Bold, color = UberWhite)
                    Text("Add MAPS_API_KEY to local.properties", color = Color(0xFFBDBDBD), fontSize = 12.sp)
                }
            }
        }

        // Top floating header: Brand/Group pill + Ghost split pill
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 6.dp,
                    modifier = Modifier.clickable { onOpenGroupDialog() },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(LiveGreen),
                        )
                        Text(
                            text = state.group.name,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                        )
                        Text(
                            text = "የት ነህ?",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                GhostSplitPill(
                    isGhostMode = state.isGhostMode,
                    languageMode = state.languageMode,
                    onToggle = onToggleGhostMode,
                    onOpenControls = onOpenGhostSheet,
                )
            }

            AnimatedVisibility(visible = state.isOffline, enter = fadeIn(), exit = fadeOut()) {
                Surface(shape = RoundedCornerShape(50), color = AlertRed, shadowElevation = 4.dp) {
                    Text(
                        text = "Offline · showing last seen",
                        color = UberWhite,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
            }

            AnimatedVisibility(visible = state.isGhostMode, enter = fadeIn(), exit = fadeOut()) {
                val expiry = state.ghostExpiresAtMillis?.let { " · ${formatRemaining(it)}" } ?: ""
                Surface(
                    shape = RoundedCornerShape(50),
                    color = UberBlack,
                    shadowElevation = 4.dp,
                    modifier = Modifier.clickable { onOpenGhostSheet() },
                ) {
                    Text(
                        text = "ተደብቄያለሁ$expiry · Hidden from crew",
                        color = UberWhite,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
            }

            AnimatedVisibility(
                visible = !state.isGhostMode && state.shareExpiresAtMillis != null,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                val expiresAt = state.shareExpiresAtMillis ?: 0L
                Surface(shape = RoundedCornerShape(50), color = LiveGreen, shadowElevation = 4.dp) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Live · ${formatRemaining(expiresAt)}", color = UberWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "Stop",
                            color = UberWhite,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.clickable { onStopLiveShare() },
                        )
                    }
                }
            }
        }

        // Bottom controls & rich cards
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallFloatingActionButton(
                        onClick = onOpenMeetDialog,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        shape = CircleShape,
                    ) { Icon(Icons.Rounded.Event, contentDescription = "Meet pin") }

                    SmallFloatingActionButton(
                        onClick = onFitAll,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        shape = CircleShape,
                    ) { Icon(Icons.Rounded.ZoomOutMap, contentDescription = "See everyone") }

                    SmallFloatingActionButton(
                        onClick = { if (state.hasLocationPermission) onRecenter() else onRequestLocation() },
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        shape = CircleShape,
                    ) {
                        Icon(
                            if (state.hasLocationPermission) Icons.Rounded.MyLocation else Icons.Rounded.LocationSearching,
                            contentDescription = "Center",
                        )
                    }
                }
            }

            val selectedFriend = state.selectedFriend
            AnimatedVisibility(
                visible = selectedFriend != null,
                enter = slideInVertically { it / 2 } + fadeIn(),
                exit = slideOutVertically { it / 2 } + fadeOut(),
            ) {
                selectedFriend?.let { friend ->
                    FriendDetailCard(
                        friend = friend,
                        myLat = state.myLatitude,
                        myLng = state.myLongitude,
                        onPing = { onPingFriend(friend) },
                        onMessage = { onMessageFriend(friend) },
                        onDirections = { onDirections(friend) },
                        onToggleArrival = { onToggleArrival(friend.id) },
                        onClose = { onSelectFriend(null) },
                    )
                }
            }

            val meetPin = state.meetPin
            AnimatedVisibility(
                visible = showMeetCard && meetPin != null && selectedFriend == null,
                enter = slideInVertically { it / 2 } + fadeIn(),
                exit = slideOutVertically { it / 2 } + fadeOut(),
            ) {
                meetPin?.let { meet ->
                    MeetHereCard(
                        meet = meet,
                        onRsvp = onUpdateMeetRsvp,
                        onClear = onClearMeetPin,
                        onClose = { onSetShowMeetCard(false) },
                    )
                }
            }

            // Status quick-select chips
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
            ) {
                items(DefaultStatusPresets) { preset ->
                    val isActive = state.myStatusEmoji == preset.emoji && state.myStatus == preset.label
                    FilterChip(
                        selected = isActive,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCheckIn(preset.label, preset.emoji, ShareDuration.CHECK_IN)
                        },
                        label = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = preset.emoji,
                                    fontSize = 12.sp,
                                )
                                Text(
                                    text = preset.label,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        },
                        modifier = Modifier.size(70.dp, 40.dp),
                    )
                }
            }

            // Primary Uber-style "Check in" pill bar
            Button(
                onClick = onOpenCheckIn,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Text(
                    text = if (state.isGhostMode) "Go Visible · አለሁ" else "Check In · ${state.myStatusEmoji} ${state.myStatus}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                )
            }
        }
    }
}

@Composable
private fun GhostSplitPill(
    isGhostMode: Boolean,
    languageMode: AppLanguageMode,
    onToggle: () -> Unit,
    onOpenControls: () -> Unit,
) {
    val bgColor by animateColorAsState(
        targetValue = if (isGhostMode) UberBlack else MaterialTheme.colorScheme.surface,
        label = "ghostBg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (isGhostMode) UberWhite else MaterialTheme.colorScheme.onSurface,
        label = "ghostFg",
    )

    Surface(shape = RoundedCornerShape(50), color = bgColor, shadowElevation = 6.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier
                    .clickable(onClickLabel = if (isGhostMode) "Turn off Ghost Mode" else "Turn on Ghost Mode") { onToggle() }
                    .padding(start = 13.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = if (isGhostMode) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = "Ghost toggle",
                    tint = if (isGhostMode) UberWhite else LiveGreen,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = AppStrings.ghostPill(isGhostMode, languageMode),
                    color = contentColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(16.dp)
                    .background(contentColor.copy(alpha = 0.2f)),
            )
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = "Ghost options",
                tint = contentColor,
                modifier = Modifier
                    .clickable(onClickLabel = "Ghost options") { onOpenControls() }
                    .padding(start = 9.dp, end = 13.dp, top = 12.dp, bottom = 12.dp)
                    .size(16.dp),
            )
        }
    }
}

@Composable
private fun FriendDetailCard(
    friend: FriendLocation,
    myLat: Double,
    myLng: Double,
    onPing: () -> Unit,
    onMessage: () -> Unit,
    onDirections: () -> Unit,
    onToggleArrival: () -> Unit,
    onClose: () -> Unit,
) {
    val dist = formatDistance(distanceKm(myLat, myLng, friend.latitude, friend.longitude))
    val context = LocalContext.current
    var placeName by remember(friend.id, friend.latitude, friend.longitude) { mutableStateOf<String?>(null) }

    LaunchedEffect(friend.id, friend.latitude, friend.longitude) {
        placeName = withContext(Dispatchers.IO) {
            runCatching {
                @Suppress("DEPRECATION")
                val results = Geocoder(context, Locale.getDefault())
                    .getFromLocation(friend.latitude, friend.longitude, 1)
                val addr = results?.firstOrNull()
                listOfNotNull(
                    addr?.featureName?.takeIf { it.isNotBlank() && it.length < 28 && !it.all { c -> c.isDigit() } },
                    addr?.subLocality ?: addr?.thoroughfare,
                    addr?.locality,
                ).distinct().take(2).joinToString(", ").ifBlank { null }
            }.getOrNull()
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 10.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(friend.colorHex)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(friend.initials, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(friend.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        if (friend.isLive) {
                            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(LiveGreen))
                        }
                        Text(
                            "${friend.batteryPercent}%",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (friend.batteryPercent < 15) AlertRed else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        "${friend.statusEmoji} ${friend.status} · $dist · ${formatTimeAgo(friend.updatedAtMillis)}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    placeName?.let { area ->
                        Text(
                            text = "📍 Near $area",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                IconButton(onClick = onClose, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(18.dp))
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onPing,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("የት ነህ?", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                FilledTonalButton(
                    onClick = onMessage,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = "Message", modifier = Modifier.size(16.dp))
                }
                FilledTonalButton(
                    onClick = onDirections,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Rounded.Directions, contentDescription = "Go", modifier = Modifier.size(16.dp))
                }
                FilledTonalIconButton(onClick = onToggleArrival) {
                    Icon(
                        if (friend.arrivalAlertEnabled) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsNone,
                        contentDescription = "Arrival alert",
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MeetHereCard(
    meet: MeetPin,
    onRsvp: (MeetRsvp) -> Unit,
    onClear: () -> Unit,
    onClose: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 10.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(meet.title, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(
                        "${meet.timeLabel} · ${meet.inCount} in, ${meet.otwCount} otw",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onClear) { Text("Clear", color = AlertRed, fontSize = 12.sp) }
                IconButton(onClick = onClose, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(18.dp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                MeetRsvp.entries.forEach { rsvp ->
                    FilterChip(
                        selected = meet.myRsvp == rsvp,
                        onClick = { onRsvp(rsvp) },
                        label = { Text(rsvp.amharic, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingOverlay(
    onEnableLocation: () -> Unit,
    onSkip: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD9000000))
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("YetNeh", fontSize = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.2).sp)
                Text(
                    "ሰላም! See where your crew is, chat with live pins, or flip Ghost Mode (ተደብቄያለሁ) in one tap.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = onEnableLocation,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                ) {
                    Text("Allow Location & Start", fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = onSkip) {
                    Text("Explore demo first", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
