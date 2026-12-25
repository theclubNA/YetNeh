package com.yetneh.app.data

import com.yetneh.app.model.*
import kotlinx.coroutines.flow.Flow

data class AuthResultUser(
    val uid: String,
    val displayName: String,
    val email: String,
)

interface FriendRepository {
    val currentUid: String?
    val currentEmail: String
    val currentDisplayName: String
    val isSignedIn: Boolean

    fun authStateFlow(): Flow<Boolean>

    suspend fun signInWithEmail(
        name: String,
        email: String,
        password: String,
        createNew: Boolean,
    ): Result<AuthResultUser>

    suspend fun signInWithGoogleIdToken(idToken: String): Result<AuthResultUser>
    suspend fun signInAsGuest(): Result<AuthResultUser>
    fun signOut()

    suspend fun ensureGroup(inviteCode: String, name: String): Result<Unit>

    fun observeMembers(
        inviteCode: String,
        onError: (Exception) -> Unit,
    ): Flow<List<FriendLocation>>

    fun observeMessages(
        inviteCode: String,
        onError: (Exception) -> Unit,
    ): Flow<List<ChatMessage>>

    fun observeMeetPin(
        inviteCode: String,
        onError: (Exception) -> Unit,
    ): Flow<MeetPin?>

    /** Observe a friend's recent location breadcrumb trail (last N points). */
    fun observeLocationHistory(
        inviteCode: String,
        friendUid: String,
        onError: (Exception) -> Unit,
    ): Flow<List<LocationHistoryPoint>>

    /** Append a single location history point for the signed-in user. */
    suspend fun appendLocationHistoryPoint(
        inviteCode: String,
        point: LocationHistoryPoint,
    ): Result<Unit>

    /** Publishes privacy-resolved group presence plus exact per-friend pins for permitted viewers. */
    suspend fun publishMyPresence(
        inviteCode: String,
        presence: MyPresence,
        exactLat: Double,
        exactLng: Double,
        recipientUids: List<String>,
    ): Result<Unit>

    suspend fun sendMessage(inviteCode: String, message: ChatMessage): Result<Unit>
    suspend fun setMeetPin(inviteCode: String, pin: MeetPin): Result<Unit>
    suspend fun updateMeetRsvp(inviteCode: String, rsvp: MeetRsvp): Result<Unit>
    suspend fun clearMeetPin(inviteCode: String): Result<Unit>
    suspend fun uploadFcmToken(token: String): Result<Unit>
    suspend fun fetchFcmToken(): Result<String>
}
