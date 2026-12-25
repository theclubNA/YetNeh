package com.yetneh.app.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.yetneh.app.model.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Firestore-backed implementation of [FriendRepository].
 *
 * Privacy model:
 * - `groups/{code}/members/{uid}` is group-visible presence. It contains no exact
 *   coordinates whenever the user is ghosted, expired, approximate, or hiding from
 *   at least one friend. Firestore rules enforce this.
 * - `groups/{code}/viewers/{viewerUid}/pins/{publisherUid}` carries exact coordinates
 *   only to viewers the publisher has not hidden from. Rules allow only the publisher
 *   to write these docs and only the viewer to read them.
 */
class FirebaseYetNehService : FriendRepository {

    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    private val db: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    override val currentUid: String?
        get() = auth.currentUser?.uid

    override val currentEmail: String
        get() = auth.currentUser?.email.orEmpty()

    override val currentDisplayName: String
        get() {
            val u = auth.currentUser ?: return ""
            return u.displayName.orEmpty()
                .ifBlank { u.email?.substringBefore("@")?.replaceFirstChar { it.uppercase() }.orEmpty() }
        }

    override val isSignedIn: Boolean
        get() = auth.currentUser != null

    override fun authStateFlow(): Flow<Boolean> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser != null) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    override suspend fun signInWithEmail(
        name: String,
        email: String,
        password: String,
        createNew: Boolean,
    ): Result<AuthResultUser> = runCatching {
        val cleanEmail = email.trim()
        require(cleanEmail.contains("@")) { "Enter a valid email address." }
        require(password.length >= 6) { "Password must be at least 6 characters." }

        val user = if (createNew) {
            auth.createUserWithEmailAndPassword(cleanEmail, password).await().user
        } else {
            auth.signInWithEmailAndPassword(cleanEmail, password).await().user
        } ?: error("Authentication failed")

        val finalName = if (createNew) {
            name.trim().ifEmpty { cleanEmail.substringBefore("@").replaceFirstChar { it.uppercase() } }
        } else {
            name.trim().ifBlank { user.displayName.orEmpty() }
                .ifBlank { cleanEmail.substringBefore("@").replaceFirstChar { it.uppercase() } }
        }.ifEmpty { "Friend" }

        if (user.displayName != finalName) {
            runCatching {
                user.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(finalName).build()).await()
            }
        }
        AuthResultUser(uid = user.uid, displayName = finalName, email = cleanEmail)
    }.recoverCatching { err ->
        val message = when (err) {
            is FirebaseAuthWeakPasswordException -> "Password must be at least 6 characters."
            is FirebaseAuthUserCollisionException -> "An account with this email already exists. Try signing in."
            is FirebaseAuthInvalidUserException -> "No account found for this email. Create one instead."
            is FirebaseAuthInvalidCredentialsException -> "Wrong password or invalid email."
            else -> throw err
        }
        throw IllegalArgumentException(message, err)
    }

    override suspend fun signInWithGoogleIdToken(idToken: String): Result<AuthResultUser> = runCatching {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        val user = auth.signInWithCredential(credential).await().user ?: error("Google sign-in failed")
        val name = user.displayName.orEmpty()
            .ifBlank { user.email?.substringBefore("@")?.replaceFirstChar { it.uppercase() }.orEmpty() }
            .ifBlank { "Friend" }
        AuthResultUser(uid = user.uid, displayName = name, email = user.email.orEmpty())
    }

    override suspend fun signInAsGuest(): Result<AuthResultUser> = runCatching {
        val user = auth.signInAnonymously().await().user ?: error("Anonymous sign-in failed")
        AuthResultUser(uid = user.uid, displayName = "Guest", email = "")
    }

    override fun signOut() {
        auth.signOut()
    }

    override suspend fun ensureGroup(inviteCode: String, name: String): Result<Unit> = runCatching {
        val uid = currentUid ?: error("Not signed in")
        val code = inviteCode.trim().uppercase()
        require(Regex("^[A-Z0-9-]{3,24}$").matches(code)) { "Invite code must be 3-24 letters, digits or dashes." }
        val ref = db.collection("groups").document(code)
        if (!ref.get().await().exists()) {
            ref.set(
                mapOf(
                    "inviteCode" to code,
                    "name" to name.trim().ifEmpty { "My Crew" },
                    "createdByUid" to uid,
                    "createdAtMillis" to System.currentTimeMillis(),
                ),
            ).await()
        }
    }

    override fun observeMembers(
        inviteCode: String,
        onError: (Exception) -> Unit,
    ): Flow<List<FriendLocation>> = callbackFlow {
        val uid = currentUid
        if (uid == null) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val code = inviteCode.uppercase()
        val publicMembers = mutableMapOf<String, FriendLocation>()
        val exactPins = mutableMapOf<String, Pair<Double, Double>>()
        val publicGhostedById = mutableMapOf<String, Boolean>()
        val shareExpiredById = mutableMapOf<String, Boolean>()
        var myArrivalAlertIds: Set<String> = emptySet()

        fun emit() = synchronized(this) {
            val list = publicMembers.values.map { friend ->
                val pin = exactPins[friend.id]
                val publiclyHidden = publicGhostedById[friend.id] == true ||
                    shareExpiredById[friend.id] == true
                val hasExactPin = pin != null && !publiclyHidden
                val resolvedPrecision = if (hasExactPin) LocationPrecision.EXACT else friend.locationPrecision
                val (lat, lng) = if (hasExactPin) pin!! else friend.latitude to friend.longitude
                val isGhosted = !hasExactPin && friend.isGhosted
                val now = System.currentTimeMillis()
                friend.copy(
                    latitude = lat,
                    longitude = lng,
                    locationPrecision = resolvedPrecision,
                    isGhosted = isGhosted,
                    isLive = LocationPrivacy.isLive(
                        isGhostMode = isGhosted,
                        updatedAtMillis = friend.updatedAtMillis,
                        shareExpiresAtMillis = friend.shareExpiresAtMillis,
                        nowMillis = now,
                    ),
                    arrivalAlertEnabled = friend.id in myArrivalAlertIds,
                )
            }.sortedBy { it.name.lowercase() }
            trySend(list)
        }

        val memberReg = db.collection("groups").document(code).collection("members")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) {
                    error?.let(onError)
                    return@addSnapshotListener
                }
                synchronized(this) {
                    publicMembers.clear()
                    publicGhostedById.clear()
                    shareExpiredById.clear()
                    myArrivalAlertIds = emptySet()
                    snapshot.documents.forEach { doc ->
                        if (doc.id == uid) {
                            @Suppress("UNCHECKED_CAST")
                            myArrivalAlertIds = (doc.get("arrivalAlertFriendIds") as? List<String>)?.toSet().orEmpty()
                            return@forEach
                        }
                        val name = doc.getString("name") ?: return@forEach
                        val precision = runCatching {
                            LocationPrecision.valueOf(doc.getString("locationPrecision") ?: LocationPrecision.HIDDEN.name)
                        }.getOrDefault(LocationPrecision.HIDDEN)
                        val isGhosted = doc.getBoolean("isGhosted") ?: false
                        val updatedAt = doc.getLong("updatedAtMillis") ?: 0L
                        val shareExpiresAt = doc.getLong("shareExpiresAtMillis")
                        val shareExpired = shareExpiresAt != null && shareExpiresAt <= System.currentTimeMillis()
                        publicGhostedById[doc.id] = isGhosted
                        shareExpiredById[doc.id] = shareExpired
                        val hasCoords = precision != LocationPrecision.HIDDEN
                        publicMembers[doc.id] = FriendLocation(
                            id = doc.id,
                            name = name,
                            initials = doc.getString("initials") ?: name.take(2).uppercase(),
                            colorHex = FriendPalette.forUid(doc.id),
                            latitude = if (hasCoords) doc.getDouble("latitude") ?: 0.0 else 0.0,
                            longitude = if (hasCoords) doc.getDouble("longitude") ?: 0.0 else 0.0,
                            status = doc.getString("status") ?: "Online",
                            statusEmoji = doc.getString("statusEmoji") ?: "📍",
                            updatedAtMillis = updatedAt,
                            isLive = LocationPrivacy.isLive(isGhosted, updatedAt, shareExpiresAt),
                            shareExpiresAtMillis = shareExpiresAt,
                            batteryPercent = (doc.getLong("batteryPercent") ?: 85L).toInt().coerceIn(0, 100),
                            isGhosted = isGhosted || precision == LocationPrecision.HIDDEN || shareExpired,
                            locationPrecision = if (hasCoords) precision else LocationPrecision.HIDDEN,
                        )
                    }
                }
                emit()
            }

        val pinReg = db.collection("groups").document(code)
            .collection("viewers").document(uid).collection("pins")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) {
                    error?.let(onError)
                    return@addSnapshotListener
                }
                synchronized(this) {
                    exactPins.clear()
                    snapshot.documents.forEach { doc ->
                        val lat = doc.getDouble("latitude")
                        val lng = doc.getDouble("longitude")
                        if (lat != null && lng != null) exactPins[doc.id] = lat to lng
                    }
                }
                emit()
            }

        awaitClose {
            memberReg.remove()
            pinReg.remove()
        }
    }

    override fun observeMessages(
        inviteCode: String,
        onError: (Exception) -> Unit,
    ): Flow<List<ChatMessage>> = callbackFlow {
        val uid = currentUid
        if (uid == null) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val reg = db.collection("groups").document(inviteCode.uppercase())
            .collection("messages")
            .orderBy("timestampMillis", Query.Direction.ASCENDING)
            .limitToLast(100)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) {
                    error?.let(onError)
                    return@addSnapshotListener
                }
                val list = snapshot.documents.mapNotNull { doc ->
                    val senderId = doc.getString("senderId") ?: return@mapNotNull null
                    val senderName = doc.getString("senderName") ?: "Friend"
                    val type = runCatching {
                        ChatMessageType.valueOf(doc.getString("type") ?: ChatMessageType.TEXT.name)
                    }.getOrDefault(ChatMessageType.TEXT)
                    ChatMessage(
                        id = doc.id,
                        senderId = senderId,
                        senderName = senderName,
                        senderInitials = doc.getString("senderInitials") ?: senderName.take(2).uppercase(),
                        senderColorHex = FriendPalette.forUid(senderId),
                        text = doc.getString("text") ?: "",
                        timestampMillis = doc.getLong("timestampMillis") ?: System.currentTimeMillis(),
                        isMe = senderId == uid,
                        type = type,
                        attachedLatitude = doc.getDouble("attachedLatitude"),
                        attachedLongitude = doc.getDouble("attachedLongitude"),
                        attachedLabel = doc.getString("attachedLabel"),
                        deliveryStatus = ChatDeliveryStatus.SENT,
                    )
                }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    override fun observeMeetPin(
        inviteCode: String,
        onError: (Exception) -> Unit,
    ): Flow<MeetPin?> = callbackFlow {
        val uid = currentUid
        if (uid == null) {
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }
        val reg = db.collection("groups").document(inviteCode.uppercase())
            .collection("meetPin").document("current")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError(error)
                    return@addSnapshotListener
                }
                if (snapshot == null || !snapshot.exists()) {
                    trySend(null)
                    return@addSnapshotListener
                }
                @Suppress("UNCHECKED_CAST")
                val rsvps = (snapshot.get("rsvps") as? Map<String, String>) ?: emptyMap()
                val myRsvp = runCatching {
                    rsvps[uid]?.let { MeetRsvp.valueOf(it) }
                }.getOrNull() ?: MeetRsvp.IN
                trySend(
                    MeetPin(
                        id = snapshot.getString("id") ?: snapshot.id,
                        title = snapshot.getString("title") ?: "Hangout Spot",
                        timeLabel = snapshot.getString("timeLabel") ?: "Today",
                        latitude = snapshot.getDouble("latitude") ?: 0.0,
                        longitude = snapshot.getDouble("longitude") ?: 0.0,
                        createdBy = snapshot.getString("createdBy") ?: "Friend",
                        createdByUid = snapshot.getString("createdByUid") ?: "",
                        createdAtMillis = snapshot.getLong("createdAtMillis") ?: System.currentTimeMillis(),
                        rsvps = rsvps,
                        myRsvp = myRsvp,
                        inCount = rsvps.values.count { it == MeetRsvp.IN.name },
                        otwCount = rsvps.values.count { it == MeetRsvp.OTW.name },
                    ),
                )
            }
        awaitClose { reg.remove() }
    }

    override fun observeLocationHistory(
        inviteCode: String,
        friendUid: String,
        onError: (Exception) -> Unit,
    ): Flow<List<LocationHistoryPoint>> = callbackFlow {
        val uid = currentUid
        if (uid == null) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val reg = db.collection("groups").document(inviteCode.uppercase())
            .collection("members").document(friendUid)
            .collection("locationHistory")
            .orderBy("timestampMillis", Query.Direction.DESCENDING)
            .limit(30)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) {
                    error?.let(onError)
                    return@addSnapshotListener
                }
                val points = snapshot.documents.mapNotNull { doc ->
                    val lat = doc.getDouble("latitude")
                    val lng = doc.getDouble("longitude")
                    val ts = doc.getLong("timestampMillis")
                    if (lat != null && lng != null && ts != null) {
                        LocationHistoryPoint(lat, lng, ts)
                    } else null
                }.sortedBy { it.timestampMillis }
                trySend(points)
            }
        awaitClose { reg.remove() }
    }

    override suspend fun appendLocationHistoryPoint(
        inviteCode: String,
        point: LocationHistoryPoint,
    ): Result<Unit> = runCatching {
        val uid = currentUid ?: error("Not signed in")
        val code = inviteCode.uppercase()
        db.collection("groups").document(code)
            .collection("members").document(uid)
            .collection("locationHistory").document(point.timestampMillis.toString())
            .set(
                mapOf(
                    "latitude" to point.latitude,
                    "longitude" to point.longitude,
                    "timestampMillis" to point.timestampMillis,
                ),
            ).await()
    }

    override suspend fun publishMyPresence(
        inviteCode: String,
        presence: MyPresence,
        exactLat: Double,
        exactLng: Double,
        recipientUids: List<String>,
    ): Result<Unit> = runCatching {
        val uid = currentUid ?: error("Not signed in")
        val code = inviteCode.uppercase()
        val exactAllowed = presence.locationPrecision == LocationPrecision.EXACT &&
            presence.hiddenFromFriendIds.isEmpty()
        val publicPrecision = when {
            presence.locationPrecision == LocationPrecision.HIDDEN -> LocationPrecision.HIDDEN
            presence.locationPrecision == LocationPrecision.APPROXIMATE -> LocationPrecision.APPROXIMATE
            exactAllowed -> LocationPrecision.EXACT
            else -> LocationPrecision.HIDDEN
        }
        val publicData = mutableMapOf<String, Any?>(
            "name" to presence.name,
            "initials" to presence.initials,
            "colorHex" to presence.colorHex,
            "locationPrecision" to publicPrecision.name,
            "status" to presence.status,
            "statusEmoji" to presence.statusEmoji,
            "updatedAtMillis" to presence.updatedAtMillis,
            "isLive" to presence.isLive,
            "batteryPercent" to presence.batteryPercent,
            "isGhosted" to presence.isGhostMode,
            "ghostExpiresAtMillis" to presence.ghostExpiresAtMillis,
            "shareExpiresAtMillis" to presence.shareExpiresAtMillis,
            "hiddenFromFriendIds" to presence.hiddenFromFriendIds.toList(),
            "mutualGhostRule" to presence.mutualGhostRule,
            "fuzzyLocationEnabled" to presence.fuzzyLocationEnabled,
            "arrivalAlertFriendIds" to presence.arrivalAlertFriendIds.toList(),
            "notifyPings" to presence.notifyPings,
            "notifyChat" to presence.notifyChat,
            "notifyArrival" to presence.notifyArrival,
        )
        if (publicPrecision == LocationPrecision.HIDDEN) {
            publicData["latitude"] = FieldValue.delete()
            publicData["longitude"] = FieldValue.delete()
        } else {
            publicData["latitude"] = presence.latitude
            publicData["longitude"] = presence.longitude
        }
        db.collection("groups").document(code)
            .collection("members").document(uid)
            .set(publicData, SetOptions.merge()).await()

        // Per-viewer exact pin fan-out (max 400 writes per batch, Firestore limit is 500).
        val pinsCollection = db.collection("groups").document(code)
            .collection("viewers").document(uid).collection("pins")
        val targets = recipientUids.filter { it != uid }.distinct().chunked(400)
        for (chunk in targets) {
            val batch = db.batch()
            chunk.forEach { viewerUid ->
                val pinRef = pinsCollection.document(viewerUid)
                if (LocationPrivacy.shouldWriteExactTo(viewerUid, presence.hiddenFromFriendIds, presence.locationPrecision)) {
                    batch.set(
                        pinRef,
                        mapOf(
                            "latitude" to exactLat,
                            "longitude" to exactLng,
                            "updatedAtMillis" to presence.updatedAtMillis,
                        ),
                    )
                } else {
                    batch.delete(pinRef)
                }
            }
            batch.commit().await()
        }

        // Append breadcrumb history point (best-effort; do not fail presence publish).
        if (publicPrecision != LocationPrecision.HIDDEN && !presence.isGhostMode) {
            runCatching {
                appendLocationHistoryPoint(
                    code,
                    LocationHistoryPoint(
                        latitude = presence.latitude,
                        longitude = presence.longitude,
                        timestampMillis = presence.updatedAtMillis,
                    ),
                ).getOrThrow()
            }
        }
    }

    override suspend fun sendMessage(inviteCode: String, message: ChatMessage): Result<Unit> = runCatching {
        val uid = currentUid ?: error("Not signed in")
        val data = mapOf(
            "senderId" to uid,
            "senderName" to message.senderName,
            "senderInitials" to message.senderInitials,
            "senderColorHex" to message.senderColorHex,
            "text" to message.text,
            "timestampMillis" to message.timestampMillis,
            "type" to message.type.name,
            "attachedLatitude" to message.attachedLatitude,
            "attachedLongitude" to message.attachedLongitude,
            "attachedLabel" to message.attachedLabel,
            "deliveryStatus" to ChatDeliveryStatus.SENT.name,
        )
        db.collection("groups").document(inviteCode.uppercase())
            .collection("messages").document(message.id)
            .set(data).await()
    }

    override suspend fun setMeetPin(inviteCode: String, pin: MeetPin): Result<Unit> = runCatching {
        val uid = currentUid ?: error("Not signed in")
        db.collection("groups").document(inviteCode.uppercase())
            .collection("meetPin").document("current")
            .set(
                mapOf(
                    "id" to pin.id,
                    "title" to pin.title,
                    "timeLabel" to pin.timeLabel,
                    "latitude" to pin.latitude,
                    "longitude" to pin.longitude,
                    "createdBy" to pin.createdBy,
                    "createdByUid" to uid,
                    "createdAtMillis" to pin.createdAtMillis,
                    "rsvps" to mapOf(uid to pin.myRsvp.name),
                ),
            ).await()
    }

    override suspend fun updateMeetRsvp(inviteCode: String, rsvp: MeetRsvp): Result<Unit> = runCatching {
        val uid = currentUid ?: error("Not signed in")
        db.collection("groups").document(inviteCode.uppercase())
            .collection("meetPin").document("current")
            .update("rsvps.$uid", rsvp.name).await()
    }

    override suspend fun clearMeetPin(inviteCode: String): Result<Unit> = runCatching {
        db.collection("groups").document(inviteCode.uppercase())
            .collection("meetPin").document("current")
            .delete().await()
    }

    override suspend fun uploadFcmToken(token: String): Result<Unit> = runCatching {
        val uid = currentUid ?: error("Not signed in")
        db.collection("users").document(uid)
            .set(
                mapOf(
                    "fcmToken" to token,
                    "displayName" to currentDisplayName,
                ),
                SetOptions.merge(),
            ).await()
    }

    override suspend fun fetchFcmToken(): Result<String> = runCatching {
        FirebaseMessaging.getInstance().token.await()
    }
}
