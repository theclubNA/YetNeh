package com.yetneh.app.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.BatteryManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.yetneh.app.data.FirebaseYetNehService
import com.yetneh.app.data.FriendRepository
import com.yetneh.app.data.PreferencesStore
import com.yetneh.app.data.PresenceMapper
import com.yetneh.app.model.*
import com.yetneh.app.widget.YetNehWidgetProvider
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class YetNehViewModel(
    application: Application,
) : AndroidViewModel(application) {

    private val repository: FriendRepository = FirebaseYetNehService()
    private val prefsStore = PreferencesStore(application)
    private val connectivityManager =
        application.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private var membersJob: Job? = null
    private var messagesJob: Job? = null
    private var meetPinJob: Job? = null
    private var authJob: Job? = null
    private var locationHistoryJob: Job? = null
    private var lastPublishedAtMillis: Long = 0L
    private var knownRecipientUids: List<String> = emptyList()
    private var syncedInviteCode: String? = null

    private val _uiState = MutableStateFlow(
        YetNehUiState(
            group = SampleGroups.first(),
            isOffline = !isNetworkConnected(application),
        )
    )
    val uiState: StateFlow<YetNehUiState> = _uiState.asStateFlow()

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _uiState.update { it.copy(isOffline = false, syncError = null) }
        }

        override fun onLost(network: Network) {
            _uiState.update { it.copy(isOffline = true) }
        }
    }

    init {
        loadSavedPrefs()
        observeAuthState()
        startSessionExpiryWatcher()
        runCatching { connectivityManager.registerDefaultNetworkCallback(networkCallback) }
    }

    override fun onCleared() {
        runCatching { connectivityManager.unregisterNetworkCallback(networkCallback) }
        super.onCleared()
    }

    private fun loadSavedPrefs() {
        viewModelScope.launch {
            val saved = prefsStore.prefsFlow.first()
            val now = System.currentTimeMillis()
            val ghostActive = saved.isGhostMode &&
                (saved.ghostExpiresAtMillis == null || saved.ghostExpiresAtMillis > now)
            val resolvedName = saved.myName
                .takeIf { it.isNotBlank() && it != "You" }
                ?: repository.currentDisplayName.ifBlank { "You" }
            val signedIn = repository.isSignedIn // Firestore/Auth is the only source of truth
            if (saved.isSignedIn && !signedIn) {
                prefsStore.saveSession(signedIn = false, name = resolvedName, email = "", provider = "")
            }
            _uiState.update { state ->
                state.copy(
                    isSignedIn = signedIn,
                    userEmail = if (signedIn) saved.userEmail.ifEmpty { repository.currentEmail } else "",
                    authProvider = if (signedIn) saved.authProvider else "",
                    myName = resolvedName,
                    isGhostMode = ghostActive,
                    ghostExpiresAtMillis = if (ghostActive) saved.ghostExpiresAtMillis else null,
                    fuzzyLocationEnabled = saved.fuzzyLocationEnabled,
                    mutualGhostRule = saved.mutualGhostRule,
                    hiddenFromFriendIds = saved.hiddenFromFriendIds,
                    arrivalAlertFriendIds = saved.arrivalAlertFriendIds,
                    lastSeenMessageAtMillis = saved.lastSeenMessageAtMillis,
                    myStatus = saved.myStatus,
                    myStatusEmoji = saved.myStatusEmoji,
                    group = FriendGroup(
                        id = "grp_${saved.inviteCode.lowercase()}",
                        name = saved.groupName,
                        inviteCode = saved.inviteCode,
                    ),
                    hasJoinedCrew = signedIn && saved.inviteCode != "YET-429",
                    onboardingDismissed = saved.onboardingDismissed,
                    mapThemeMode = saved.mapThemeMode,
                    languageMode = saved.languageMode,
                    notifyPings = saved.notifyPings,
                    notifyChat = saved.notifyChat,
                    notifyArrival = saved.notifyArrival,
                )
            }
            pushWidgetUpdate()
            val needsCrew = signedIn && saved.inviteCode == "YET-429"
            if (needsCrew) {
                showInviteCodePrompt()
            } else if (signedIn) {
                startFirestoreSync(_uiState.value.group.inviteCode)
            }
        }
    }

    private fun observeAuthState() {
        authJob?.cancel()
        authJob = viewModelScope.launch {
            repository.authStateFlow().collect { signedIn ->
                _uiState.update { it.copy(isSignedIn = signedIn) }
                if (signedIn) {
                    startFirestoreSync(_uiState.value.group.inviteCode)
                    repository.fetchFcmToken().onSuccess { token ->
                        repository.uploadFcmToken(token)
                    }
                } else {
                    stopFirestoreSync()
                    knownRecipientUids = emptyList()
                }
            }
        }
    }

    private fun stopFirestoreSync() {
        membersJob?.cancel()
        messagesJob?.cancel()
        meetPinJob?.cancel()
        syncedInviteCode = null
    }

    private fun startFirestoreSync(inviteCode: String) {
        val code = inviteCode.trim().uppercase()
        if (!repository.isSignedIn || code == syncedInviteCode) return
        syncedInviteCode = code
        membersJob?.cancel()
        messagesJob?.cancel()
        meetPinJob?.cancel()
        knownRecipientUids = emptyList()

        viewModelScope.launch {
            repository.ensureGroup(code, _uiState.value.group.name)
                .onFailure { reportSyncError(it, "Could not join group") }
        }

        val onError: (Exception) -> Unit = { err -> reportSyncError(err, "Firestore sync error") }

        membersJob = viewModelScope.launch {
            repository.observeMembers(code, onError).collect { remoteFriends ->
                val ids = remoteFriends.map { it.id }
                val recipientsChanged = ids.toSet() != knownRecipientUids.toSet()
                knownRecipientUids = ids
                _uiState.update { it.copy(friends = remoteFriends) }
                pushWidgetUpdate()
                if (recipientsChanged) publishMyPresence(force = true)
            }
        }

        messagesJob = viewModelScope.launch {
            repository.observeMessages(code, onError).collect { remoteMessages ->
                _uiState.update { state ->
                    val pending = state.messages.filter { m ->
                        m.deliveryStatus != ChatDeliveryStatus.SENT &&
                            remoteMessages.none { remote -> remote.id == m.id }
                    }
                    val merged = (remoteMessages + pending).sortedBy { it.timestampMillis }
                    val unseen = merged.count { msg ->
                        !msg.isMe && msg.timestampMillis > state.lastSeenMessageAtMillis
                    }
                    state.copy(
                        messages = merged,
                        unreadChatCount = if (state.currentTab == AppTab.CHAT) 0 else unseen,
                    )
                }
            }
        }

        meetPinJob = viewModelScope.launch {
            repository.observeMeetPin(code, onError).collect { pin ->
                _uiState.update { it.copy(meetPin = pin) }
            }
        }

        publishMyPresence(force = true)
    }

    private fun reportSyncError(error: Throwable, fallback: String) {
        val message = error.localizedMessage ?: fallback
        _uiState.update { it.copy(syncError = message, toastMessage = "$fallback: $message") }
    }

    fun dismissSyncError() {
        _uiState.update { it.copy(syncError = null) }
    }

    private fun startSessionExpiryWatcher() {
        viewModelScope.launch {
            while (true) {
                val state = _uiState.value
                val now = System.currentTimeMillis()
                val deadlines = listOfNotNull(
                    state.shareExpiresAtMillis,
                    state.ghostExpiresAtMillis,
                    if (state.activeShareDuration != null) lastPublishedAtMillis + 5 * 60_000L else null,
                )
                val next = deadlines.minOrNull()
                val waitMs = if (next == null) 60_000L else (next - now).coerceIn(1_000L, 60_000L)
                delay(waitMs)

                val tickNow = System.currentTimeMillis()
                val current = _uiState.value
                if (current.shareExpiresAtMillis != null && tickNow >= current.shareExpiresAtMillis) {
                    _uiState.update {
                        it.copy(
                            activeShareDuration = null,
                            shareExpiresAtMillis = null,
                            toastMessage = "Live share ended",
                        )
                    }
                    pushWidgetUpdate()
                    publishMyPresence(force = true)
                }
                if (current.isGhostMode && current.ghostExpiresAtMillis != null &&
                    tickNow >= current.ghostExpiresAtMillis
                ) {
                    _uiState.update {
                        it.copy(
                            isGhostMode = false,
                            ghostExpiresAtMillis = null,
                            toastMessage = "Ghost Mode ended · አለሁ",
                        )
                    }
                    persistGhost()
                    pushWidgetUpdate()
                    publishMyPresence(force = true)
                }
                if (current.activeShareDuration != null && tickNow - lastPublishedAtMillis >= 5 * 60_000L) {
                    publishMyPresence(force = true)
                }
            }
        }
    }

    fun finishSplash() {
        _uiState.update { it.copy(showSplash = false) }
    }

    fun clearAuthError() {
        _uiState.update { it.copy(authError = null) }
    }

    fun signInWithEmail(name: String, email: String, password: String, createNew: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(authLoading = true, authError = null) }
            repository.signInWithEmail(name, email, password, createNew)
                .onSuccess { user ->
                    prefsStore.saveSession(
                        signedIn = true,
                        name = user.displayName,
                        email = user.email,
                        provider = "email",
                    )
                    _uiState.update {
                        it.copy(
                            isSignedIn = true,
                            authLoading = false,
                            authError = null,
                            myName = user.displayName,
                            userEmail = user.email,
                            authProvider = "email",
                            toastMessage = if (createNew) "Welcome, ${user.displayName}! ሰላም" else "ሰላም ${user.displayName}!",
                        )
                    }
                    startFirestoreSync(_uiState.value.group.inviteCode)
                    repository.fetchFcmToken().onSuccess { token -> repository.uploadFcmToken(token) }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            authLoading = false,
                            authError = err.localizedMessage ?: "Sign-in failed. Check your connection.",
                        )
                    }
                }
        }
    }

    fun setAuthLoading(loading: Boolean) {
        _uiState.update { it.copy(authLoading = loading, authError = if (loading) null else it.authError) }
    }

    fun completeGoogleSignIn(idToken: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(authLoading = true, authError = null) }
            repository.signInWithGoogleIdToken(idToken)
                .onSuccess { user ->
                    prefsStore.saveSession(
                        signedIn = true,
                        name = user.displayName,
                        email = user.email,
                        provider = "google",
                    )
                    _uiState.update {
                        it.copy(
                            isSignedIn = true,
                            authLoading = false,
                            authError = null,
                            myName = user.displayName,
                            userEmail = user.email,
                            authProvider = "google",
                            toastMessage = "ሰላም ${user.displayName}!",
                        )
                    }
                    startFirestoreSync(_uiState.value.group.inviteCode)
                    repository.fetchFcmToken().onSuccess { token -> repository.uploadFcmToken(token) }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            authLoading = false,
                            authError = err.localizedMessage ?: "Google Sign-In failed",
                        )
                    }
                }
        }
    }

    fun onGoogleSignInFailed(message: String) {
        _uiState.update { it.copy(authLoading = false, authError = message) }
    }

    fun continueAsGuest() {
        viewModelScope.launch {
            _uiState.update { it.copy(authLoading = true, authError = null) }
            repository.signInAsGuest().fold(
                onSuccess = { user ->
                    prefsStore.saveSession(
                        signedIn = true,
                        name = user.displayName,
                        email = "",
                        provider = "guest",
                    )
                    _uiState.update {
                        it.copy(
                            isSignedIn = true,
                            authLoading = false,
                            authError = null,
                            myName = user.displayName,
                            userEmail = "",
                            authProvider = "guest",
                            toastMessage = "Signed in as Guest",
                        )
                    }
                    startFirestoreSync(_uiState.value.group.inviteCode)
                    repository.fetchFcmToken().onSuccess { token -> repository.uploadFcmToken(token) }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            authLoading = false,
                            authError = err.localizedMessage ?: "Guest sign-in failed. Check your connection.",
                        )
                    }
                },
            )
        }
    }

    fun signOut() {
        stopFirestoreSync()
        knownRecipientUids = emptyList()
        repository.signOut()
        viewModelScope.launch {
            prefsStore.saveSession(signedIn = false, name = "You", email = "", provider = "")
            _uiState.update {
                it.copy(
                    isSignedIn = false,
                    userEmail = "",
                    authProvider = "",
                    currentTab = AppTab.MAP,
                    friends = emptyList(),
                    messages = emptyList(),
                    meetPin = null,
                    unreadChatCount = 0,
                    toastMessage = "Signed out",
                )
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update {
            it.copy(
                currentTab = tab,
                unreadChatCount = if (tab == AppTab.CHAT) 0 else it.unreadChatCount,
            )
        }
        if (tab == AppTab.CHAT) markChatSeen()
    }

    private fun markChatSeen() {
        val latest = _uiState.value.messages.maxOfOrNull { it.timestampMillis } ?: return
        if (latest <= _uiState.value.lastSeenMessageAtMillis) return
        _uiState.update { it.copy(lastSeenMessageAtMillis = latest, unreadChatCount = 0) }
        viewModelScope.launch { prefsStore.saveLastSeenMessage(latest) }
    }

    private fun newMessageId(prefix: String): String {
        val uid = repository.currentUid ?: "local"
        return "${prefix}_${uid}_${System.currentTimeMillis()}_${(1000..9999).random()}"
    }

    private fun enqueueAndSendMessage(message: ChatMessage) {
        _uiState.update {
            it.copy(messages = (it.messages + message).sortedBy { m -> m.timestampMillis })
        }
        viewModelScope.launch {
            repository.sendMessage(_uiState.value.group.inviteCode, message).fold(
                onSuccess = {
                    _uiState.update { state ->
                        state.copy(
                            messages = state.messages.map { m ->
                                if (m.id == message.id) m.copy(deliveryStatus = ChatDeliveryStatus.SENT) else m
                            },
                            syncError = null,
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update { state ->
                        state.copy(
                            messages = state.messages.map { m ->
                                if (m.id == message.id) m.copy(deliveryStatus = ChatDeliveryStatus.FAILED) else m
                            },
                            toastMessage = "Message failed: ${err.localizedMessage ?: "offline"}",
                        )
                    }
                },
            )
        }
    }

    fun retryFailedMessages() {
        val failed = _uiState.value.messages.filter { it.deliveryStatus == ChatDeliveryStatus.FAILED }
        failed.forEach { message ->
            enqueueAndSendMessage(message.copy(deliveryStatus = ChatDeliveryStatus.SENDING))
        }
    }

    fun sendChatMessage(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val state = _uiState.value
        val uid = repository.currentUid.orEmpty()
        enqueueAndSendMessage(
            ChatMessage(
                id = newMessageId("m"),
                senderId = uid,
                senderName = state.myName,
                senderInitials = state.myName.take(2).uppercase(),
                senderColorHex = FriendPalette.forUid(uid),
                text = clean,
                timestampMillis = System.currentTimeMillis(),
                isMe = true,
                deliveryStatus = ChatDeliveryStatus.SENDING,
            ),
        )
    }

    fun sendLocationInChat() {
        val state = _uiState.value
        val uid = repository.currentUid.orEmpty()
        enqueueAndSendMessage(
            ChatMessage(
                id = newMessageId("m_loc"),
                senderId = uid,
                senderName = state.myName,
                senderInitials = state.myName.take(2).uppercase(),
                senderColorHex = FriendPalette.forUid(uid),
                text = "${state.myStatusEmoji} ${state.myStatus}",
                timestampMillis = System.currentTimeMillis(),
                isMe = true,
                type = ChatMessageType.LOCATION_PIN,
                attachedLatitude = state.myLatitude,
                attachedLongitude = state.myLongitude,
                attachedLabel = if (state.fuzzyLocationEnabled) "${state.myName} · ~500m area" else "${state.myName} · Live Pin",
                deliveryStatus = ChatDeliveryStatus.SENDING,
            ),
        )
        _uiState.update { it.copy(toastMessage = "Shared pin in chat") }
        publishMyPresence(force = true)
    }

    fun jumpToMapFromChat(friendId: String?) {
        _uiState.update {
            it.copy(
                currentTab = AppTab.MAP,
                selectedFriendId = friendId,
                recenterTrigger = if (friendId == null) it.recenterTrigger + 1 else it.recenterTrigger,
            )
        }
    }

    fun openChatWithFriendPing(friend: FriendLocation) {
        val state = _uiState.value
        val uid = repository.currentUid.orEmpty()
        enqueueAndSendMessage(
            ChatMessage(
                id = newMessageId("m_ping"),
                senderId = uid,
                senderName = state.myName,
                senderInitials = state.myName.take(2).uppercase(),
                senderColorHex = FriendPalette.forUid(uid),
                text = "የት ነህ? @${friend.name}",
                timestampMillis = System.currentTimeMillis(),
                isMe = true,
                type = ChatMessageType.PING,
                deliveryStatus = ChatDeliveryStatus.SENDING,
            ),
        )
        _uiState.update { it.copy(currentTab = AppTab.CHAT) }
        markChatSeen()
    }

    fun toggleGhostMode() {
        _uiState.update { state ->
            val nextGhost = !state.isGhostMode
            state.copy(
                isGhostMode = nextGhost,
                ghostExpiresAtMillis = null,
                activeShareDuration = if (nextGhost) null else state.activeShareDuration,
                shareExpiresAtMillis = if (nextGhost) null else state.shareExpiresAtMillis,
                selectedFriendId = if (nextGhost && state.mutualGhostRule) null else state.selectedFriendId,
                toastMessage = if (nextGhost) "Ghost ON · ተደብቄያለሁ" else "Visible · አለሁ",
            )
        }
        persistGhost()
        pushWidgetUpdate()
        publishMyPresence(force = true)
    }

    fun setTimedGhostMode(duration: GhostDuration) {
        val expiresAt = if (duration.minutes > 0) {
            System.currentTimeMillis() + duration.minutes * 60_000L
        } else {
            null
        }
        _uiState.update { state ->
            state.copy(
                isGhostMode = true,
                ghostExpiresAtMillis = expiresAt,
                activeShareDuration = null,
                shareExpiresAtMillis = null,
                selectedFriendId = if (state.mutualGhostRule) null else state.selectedFriendId,
                toastMessage = "Ghost Mode · ${duration.label}",
            )
        }
        persistGhost()
        pushWidgetUpdate()
        publishMyPresence(force = true)
    }

    fun toggleFuzzyLocation() {
        _uiState.update {
            it.copy(
                fuzzyLocationEnabled = !it.fuzzyLocationEnabled,
                toastMessage = if (!it.fuzzyLocationEnabled) "Approximate area (~500m) ON" else "Exact location ON",
            )
        }
        persistGhost()
        publishMyPresence(force = true)
    }

    fun toggleMutualGhostRule() {
        _uiState.update { it.copy(mutualGhostRule = !it.mutualGhostRule) }
        persistGhost()
        publishMyPresence(force = true)
    }

    fun toggleHideFromFriend(friendId: String) {
        _uiState.update { state ->
            val nextSet = if (friendId in state.hiddenFromFriendIds) {
                state.hiddenFromFriendIds - friendId
            } else {
                state.hiddenFromFriendIds + friendId
            }
            state.copy(hiddenFromFriendIds = nextSet)
        }
        persistGhost()
        publishMyPresence(force = true)
    }

    fun checkIn(statusNote: String, emoji: String, duration: ShareDuration) {
        val now = System.currentTimeMillis()
        val cleanNote = statusNote.trim().ifEmpty { "Here!" }
        val expiresAt = if (duration.minutes > 0) now + duration.minutes * 60_000L else null

        _uiState.update { state ->
            state.copy(
                isGhostMode = false,
                ghostExpiresAtMillis = null,
                myStatus = cleanNote,
                myStatusEmoji = emoji,
                activeShareDuration = if (duration.minutes > 0) duration else null,
                shareExpiresAtMillis = expiresAt,
                recenterTrigger = state.recenterTrigger + 1,
                toastMessage = if (duration.minutes > 0) "Live for ${duration.label}" else "Checked in: $emoji $cleanNote",
            )
        }
        viewModelScope.launch { prefsStore.saveStatus(cleanNote, emoji) }
        persistGhost()
        pushWidgetUpdate()
        publishMyPresence(force = true)
    }

    fun stopLiveShare() {
        _uiState.update {
            it.copy(
                activeShareDuration = null,
                shareExpiresAtMillis = null,
                toastMessage = "Live share stopped",
            )
        }
        pushWidgetUpdate()
        publishMyPresence(force = true)
    }

    fun pingFriend(friend: FriendLocation) {
        if (friend.isGhosted) {
            _uiState.update { it.copy(toastMessage = "${friend.name} is hidden") }
            return
        }
        openChatWithFriendPing(friend)
        _uiState.update { it.copy(toastMessage = "Sent \"የት ነህ?\" to ${friend.name}") }
    }

    fun toggleArrivalAlert(friendId: String) {
        _uiState.update { state ->
            val nextSet = if (friendId in state.arrivalAlertFriendIds) {
                state.arrivalAlertFriendIds - friendId
            } else {
                state.arrivalAlertFriendIds + friendId
            }
            state.copy(
                arrivalAlertFriendIds = nextSet,
                toastMessage = if (friendId in nextSet) "Arrival alert ON" else "Arrival alert OFF",
            )
        }
        viewModelScope.launch { prefsStore.saveArrivalAlerts(_uiState.value.arrivalAlertFriendIds) }
        publishMyPresence(force = true)
    }

    fun setMeetPin(title: String, timeLabel: String) {
        val state = _uiState.value
        val uid = repository.currentUid.orEmpty()
        val pin = MeetPin(
            id = "meet_${System.currentTimeMillis()}",
            title = title.trim().ifEmpty { "Hangout Spot" },
            timeLabel = timeLabel.trim().ifEmpty { "Today" },
            latitude = state.myLatitude,
            longitude = state.myLongitude,
            createdBy = state.myName,
            createdByUid = uid,
            createdAtMillis = System.currentTimeMillis(),
            rsvps = mapOf(uid to MeetRsvp.IN.name),
            myRsvp = MeetRsvp.IN,
            inCount = 1,
            otwCount = 0,
        )
        val chatCard = ChatMessage(
            id = newMessageId("m_plan"),
            senderId = uid,
            senderName = state.myName,
            senderInitials = state.myName.take(2).uppercase(),
            senderColorHex = FriendPalette.forUid(uid),
            text = "${pin.title} · ${pin.timeLabel}",
            timestampMillis = System.currentTimeMillis(),
            isMe = true,
            type = ChatMessageType.MEET_PLAN,
            attachedLatitude = pin.latitude,
            attachedLongitude = pin.longitude,
            attachedLabel = pin.title,
            deliveryStatus = ChatDeliveryStatus.SENDING,
        )
        _uiState.update {
            it.copy(
                meetPin = pin,
                toastMessage = "Meet pin dropped: ${pin.title}",
            )
        }
        enqueueAndSendMessage(chatCard)
        viewModelScope.launch {
            repository.setMeetPin(_uiState.value.group.inviteCode, pin)
                .onFailure { reportSyncError(it, "Could not save meet pin") }
        }
    }

    fun setLongPressedLatLng(lat: Double, lng: Double) {
        _uiState.update { it.copy(longPressedLatLng = lat to lng) }
    }

    fun clearLongPressedLatLng() {
        _uiState.update { it.copy(longPressedLatLng = null) }
    }

    fun setMeetPinAt(title: String, timeLabel: String, lat: Double, lng: Double) {
        val state = _uiState.value
        val uid = repository.currentUid.orEmpty()
        val pin = MeetPin(
            id = "meet_${System.currentTimeMillis()}",
            title = title.trim().ifEmpty { "Hangout Spot" },
            timeLabel = timeLabel.trim().ifEmpty { "Today" },
            latitude = lat,
            longitude = lng,
            createdBy = state.myName,
            createdByUid = uid,
            createdAtMillis = System.currentTimeMillis(),
            rsvps = mapOf(uid to MeetRsvp.IN.name),
            myRsvp = MeetRsvp.IN,
            inCount = 1,
            otwCount = 0,
        )
        val chatCard = ChatMessage(
            id = newMessageId("m_plan"),
            senderId = uid,
            senderName = state.myName,
            senderInitials = state.myName.take(2).uppercase(),
            senderColorHex = FriendPalette.forUid(uid),
            text = "${pin.title} · ${pin.timeLabel}",
            timestampMillis = System.currentTimeMillis(),
            isMe = true,
            type = ChatMessageType.MEET_PLAN,
            attachedLatitude = pin.latitude,
            attachedLongitude = pin.longitude,
            attachedLabel = pin.title,
            deliveryStatus = ChatDeliveryStatus.SENDING,
        )
        _uiState.update {
            it.copy(
                meetPin = pin,
                longPressedLatLng = null,
                toastMessage = "Meet pin dropped: ${pin.title}",
            )
        }
        enqueueAndSendMessage(chatCard)
        viewModelScope.launch {
            repository.setMeetPin(_uiState.value.group.inviteCode, pin)
                .onFailure { reportSyncError(it, "Could not save meet pin") }
        }
    }

    fun updateMeetRsvp(rsvp: MeetRsvp) {
        val current = _uiState.value.meetPin ?: return
        val uid = repository.currentUid.orEmpty()
        val nextRsvps = current.rsvps + (uid to rsvp.name)
        _uiState.update {
            it.copy(
                meetPin = current.copy(
                    rsvps = nextRsvps,
                    myRsvp = rsvp,
                    inCount = nextRsvps.values.count { it == MeetRsvp.IN.name },
                    otwCount = nextRsvps.values.count { it == MeetRsvp.OTW.name },
                ),
                toastMessage = "RSVP: ${rsvp.label} (${rsvp.amharic})",
            )
        }
        viewModelScope.launch {
            repository.updateMeetRsvp(_uiState.value.group.inviteCode, rsvp)
                .onFailure { reportSyncError(it, "Could not update RSVP") }
        }
    }

    fun clearMeetPin() {
        _uiState.update { it.copy(meetPin = null, toastMessage = "Meet pin cleared") }
        viewModelScope.launch {
            repository.clearMeetPin(_uiState.value.group.inviteCode)
                .onFailure { reportSyncError(it, "Could not clear meet pin") }
        }
    }

    fun selectFriend(friendId: String?) {
        _uiState.update { it.copy(selectedFriendId = friendId, selectedFriendLocationHistory = emptyList()) }
        locationHistoryJob?.cancel()
        if (friendId == null) return
        val code = _uiState.value.group.inviteCode
        locationHistoryJob = viewModelScope.launch {
            repository.observeLocationHistory(
                inviteCode = code,
                friendUid = friendId,
                onError = { err -> reportSyncError(err, "Could not load location history") },
            ).collect { points ->
                _uiState.update { it.copy(selectedFriendLocationHistory = points) }
            }
        }
    }

    fun updateMyLocation(latitude: Double, longitude: Double, hasPermission: Boolean) {
        _uiState.update {
            it.copy(myLatitude = latitude, myLongitude = longitude, hasLocationPermission = hasPermission)
        }
        publishMyPresence(force = false)
    }

    private fun readBatteryPercent(): Int {
        return runCatching {
            val intent = getApplication<Application>()
                .registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            if (level >= 0 && scale > 0) (level * 100 / scale) else 90
        }.getOrDefault(90)
    }

    private fun publishMyPresence(force: Boolean) {
        if (!repository.isSignedIn) return
        val now = System.currentTimeMillis()
        if (!force && now - lastPublishedAtMillis < 10_000L) return
        lastPublishedAtMillis = now
        val snapshot = _uiState.value
        val presence = PresenceMapper.fromState(snapshot, batteryPercent = readBatteryPercent(), nowMillis = now)
        viewModelScope.launch {
            repository.publishMyPresence(
                inviteCode = snapshot.group.inviteCode,
                presence = presence,
                exactLat = snapshot.myLatitude,
                exactLng = snapshot.myLongitude,
                recipientUids = knownRecipientUids,
            ).onFailure { reportSyncError(it, "Could not publish presence") }
        }
    }

    fun setLocationPermission(granted: Boolean) {
        _uiState.update { it.copy(hasLocationPermission = granted) }
    }

    fun dismissOnboarding() {
        _uiState.update { it.copy(onboardingDismissed = true) }
        viewModelScope.launch { prefsStore.setOnboardingDismissed(true) }
    }

    fun recenterMap() {
        _uiState.update { it.copy(recenterTrigger = it.recenterTrigger + 1) }
    }

    fun fitAllFriends() {
        _uiState.update { it.copy(fitAllTrigger = it.fitAllTrigger + 1) }
    }

    fun openPrivacyDashboard() {
        _uiState.update { it.copy(showPrivacyDashboard = true) }
    }

    fun closePrivacyDashboard() {
        _uiState.update { it.copy(showPrivacyDashboard = false) }
    }

    fun showInviteCodePrompt() {
        _uiState.update { it.copy(showInviteCodePrompt = true) }
    }

    fun markInviteCodeHandled() {
        _uiState.update { it.copy(showInviteCodePrompt = false) }
    }

    fun toggleReaction(messageId: String, emoji: String) {
        val state = _uiState.value
        val currentReactions = state.messageReactions.toMutableMap()
        val myCurrentReaction = state.myReactions[messageId]

        // If user already reacted with this emoji, remove it
        if (myCurrentReaction == emoji) {
            currentReactions[messageId] = (currentReactions[messageId] ?: emptyMap()).toMutableMap().apply {
                val count = (this[emoji] ?: 1) - 1
                if (count <= 0) remove(emoji) else this[emoji] = count
            }
            val myNext = state.myReactions.toMutableMap()
            myNext.remove(messageId)
            _uiState.update {
                it.copy(
                    messageReactions = currentReactions.filter { it.value.isNotEmpty() },
                    myReactions = myNext,
                )
            }
            return
        }

        // If user reacted with a different emoji, move their reaction
        if (myCurrentReaction != null) {
            val prev = (currentReactions[messageId] ?: emptyMap()).toMutableMap()
            val prevCount = (prev[myCurrentReaction] ?: 1) - 1
            if (prevCount <= 0) prev.remove(myCurrentReaction) else prev[myCurrentReaction] = prevCount
            currentReactions[messageId] = prev.filter { it.value > 0 }
        }

        // Add new reaction
        val next = (currentReactions[messageId] ?: emptyMap()).toMutableMap()
        next[emoji] = (next[emoji] ?: 0) + 1
        currentReactions[messageId] = next

        val myNext = state.myReactions.toMutableMap()
        myNext[messageId] = emoji

        _uiState.update {
            it.copy(
                messageReactions = currentReactions.filter { it.value.isNotEmpty() },
                myReactions = myNext,
            )
        }
    }

    /** Handles an invite deep link (yetneh://join/CODE or https://yetneh.app/join/CODE). */
    fun joinInviteCode(rawCode: String) {
        val code = rawCode.trim().uppercase()
        if (!Regex("^[A-Z0-9-]{3,24}$").matches(code)) return
        switchGroup(
            groupName = _uiState.value.group.name.takeIf { code == _uiState.value.group.inviteCode } ?: "Invited Crew",
            inviteCode = code,
        )
    }

    fun switchGroup(groupName: String, inviteCode: String) {
        val cleanName = groupName.trim().ifEmpty { "My Crew" }
        val cleanCode = inviteCode.trim().uppercase().ifEmpty { "YET-${(100..999).random()}" }
        locationHistoryJob?.cancel()
        _uiState.update {
            it.copy(
                group = FriendGroup(id = "grp_${cleanCode.lowercase()}", name = cleanName, inviteCode = cleanCode),
                hasJoinedCrew = true,
                selectedFriendId = null,
                selectedFriendLocationHistory = emptyList(),
                toastMessage = "Switched to $cleanName ($cleanCode)",
            )
        }
        viewModelScope.launch {
            prefsStore.saveGroup(cleanName, cleanCode)
            if (repository.isSignedIn) {
                startFirestoreSync(cleanCode)
            }
        }
    }

    fun updateProfileName(name: String) {
        val clean = name.trim().ifEmpty { "You" }
        _uiState.update { it.copy(myName = clean, toastMessage = "Updated name to $clean") }
        viewModelScope.launch {
            prefsStore.saveProfileName(clean)
            publishMyPresence(force = true)
        }
    }

    fun setMapThemeMode(mode: MapThemeMode) {
        _uiState.update { it.copy(mapThemeMode = mode) }
        viewModelScope.launch { prefsStore.saveAppearance(mode, _uiState.value.languageMode) }
    }

    fun setLanguageMode(mode: AppLanguageMode) {
        _uiState.update { it.copy(languageMode = mode) }
        viewModelScope.launch { prefsStore.saveAppearance(_uiState.value.mapThemeMode, mode) }
    }

    fun setNotifications(pings: Boolean, chat: Boolean, arrival: Boolean) {
        _uiState.update { it.copy(notifyPings = pings, notifyChat = chat, notifyArrival = arrival) }
        viewModelScope.launch { prefsStore.saveNotifications(pings, chat, arrival) }
        publishMyPresence(force = true)
    }

    fun consumeToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    private fun persistGhost() {
        val state = _uiState.value
        viewModelScope.launch {
            prefsStore.saveGhostSettings(
                isGhostMode = state.isGhostMode,
                ghostExpiresAtMillis = state.ghostExpiresAtMillis,
                fuzzyLocationEnabled = state.fuzzyLocationEnabled,
                mutualGhostRule = state.mutualGhostRule,
                hiddenFromFriendIds = state.hiddenFromFriendIds,
            )
        }
    }

    private fun pushWidgetUpdate() {
        val state = _uiState.value
        YetNehWidgetProvider.updateAll(
            context = getApplication(),
            isGhostMode = state.isGhostMode,
            liveCount = state.friends.count { it.isLive && !it.isGhosted },
            groupName = state.group.name,
        )
    }

    private fun isNetworkConnected(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
