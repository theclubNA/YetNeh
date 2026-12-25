@file:Suppress("DEPRECATION")

package com.yetneh.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.yetneh.app.model.MapThemeMode
import com.yetneh.app.ui.YetNehViewModel
import com.yetneh.app.ui.screens.YetNehScreen
import com.yetneh.app.ui.theme.YetNehTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: YetNehViewModel by viewModels()
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private var updatesActive = false

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val location = result.lastLocation ?: return
            viewModel.updateMyLocation(
                latitude = location.latitude,
                longitude = location.longitude,
                hasPermission = true,
            )
        }
    }

    private val googleSignInLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            try {
                val account = task.getResult(ApiException::class.java)
                val idToken = account?.idToken
                if (!idToken.isNullOrBlank()) {
                    viewModel.completeGoogleSignIn(idToken)
                } else {
                    viewModel.onGoogleSignInFailed("Google Sign-In returned no ID token.")
                }
            } catch (e: ApiException) {
                val hint = when (e.statusCode) {
                    10 -> "Developer error (10): check SHA-1 fingerprint in Firebase."
                    7 -> "Network error. Check your internet connection."
                    12500 -> "Google Sign-In misconfigured in Firebase (12500)."
                    12501 -> "Sign-in cancelled."
                    else -> "Google Sign-In failed (${e.statusCode})."
                }
                viewModel.onGoogleSignInFailed(hint)
            }
        } else {
            viewModel.setAuthLoading(false)
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Notifications are optional; preferences still control what is sent. */ }

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fine = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarse = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        viewModel.setLocationPermission(fine || coarse)
        if (fine || coarse) {
            fetchFreshLocation()
            syncLocationTracking()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        handleDeepLink(intent)

        enableEdgeToEdge()
        checkLocationPermission()
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                viewModel.uiState
                    .map { it.locationTrackingEnabled }
                    .distinctUntilChanged()
                    .collect { syncLocationTracking() }
            }
        }

        setContent {
            val state by viewModel.uiState.collectAsState()
            val systemDark = isSystemInDarkTheme()
            val useDark = when (state.mapThemeMode) {
                MapThemeMode.AUTO -> systemDark
                MapThemeMode.LIGHT -> false
                MapThemeMode.DARK -> true
            }
            YetNehTheme(darkTheme = useDark) {
                YetNehScreen(
                    state = state,
                    onSplashFinished = viewModel::finishSplash,
                    onSignInWithGoogle = ::launchGoogleSignIn,
                    onSignInWithEmail = { name, email, password, createNew ->
                        viewModel.signInWithEmail(name, email, password, createNew)
                    },
                    onContinueAsGuest = viewModel::continueAsGuest,
                    onSignOut = viewModel::signOut,
                    onSelectTab = viewModel::selectTab,
                    onToggleGhostMode = viewModel::toggleGhostMode,
                    onSelectTimedGhost = viewModel::setTimedGhostMode,
                    onToggleFuzzy = viewModel::toggleFuzzyLocation,
                    onToggleMutual = viewModel::toggleMutualGhostRule,
                    onToggleHideFriend = viewModel::toggleHideFromFriend,
                    onCheckIn = viewModel::checkIn,
                    onStopLiveShare = viewModel::stopLiveShare,
                    onPingFriend = viewModel::pingFriend,
                    onToggleArrivalAlert = viewModel::toggleArrivalAlert,
                    onCreateMeetPin = viewModel::setMeetPin,
                    onUpdateMeetRsvp = viewModel::updateMeetRsvp,
                    onClearMeetPin = viewModel::clearMeetPin,
                    onSelectFriend = viewModel::selectFriend,
                    onRecenter = {
                        fetchFreshLocation()
                        viewModel.recenterMap()
                    },
                    onFitAll = viewModel::fitAllFriends,
                    onSwitchGroup = viewModel::switchGroup,
                    onSendChatMessage = viewModel::sendChatMessage,
                    onShareLocationInChat = viewModel::sendLocationInChat,
                    onRetryFailedMessages = viewModel::retryFailedMessages,
                    onJumpToMapFromChat = viewModel::jumpToMapFromChat,
                    onMessageFriend = viewModel::openChatWithFriendPing,
                    onUpdateProfileName = viewModel::updateProfileName,
                    onSetMapThemeMode = viewModel::setMapThemeMode,
                    onSetLanguageMode = viewModel::setLanguageMode,
                    onSetNotifications = viewModel::setNotifications,
                    onDismissSyncError = viewModel::dismissSyncError,
                    onRequestLocation = ::requestLocationPermissions,
                    onDismissOnboarding = viewModel::dismissOnboarding,
                    onConsumeToast = viewModel::consumeToast,
                    onOpenPrivacyDashboard = viewModel::openPrivacyDashboard,
                    onClosePrivacyDashboard = viewModel::closePrivacyDashboard,
                    onToggleReaction = viewModel::toggleReaction,
                    onMapLongClick = { lat, lng -> viewModel.setLongPressedLatLng(lat, lng) },
                    onCreateMeetPinAt = viewModel::setMeetPinAt,
                    onClearLongPressedLatLng = viewModel::clearLongPressedLatLng,
                    onShowInviteCodePrompt = viewModel::showInviteCodePrompt,
                    onDismissInviteCodePrompt = viewModel::dismissInviteCodePrompt,
                    onJoinInviteCode = viewModel::joinInviteCode,
                    onCreateCrew = { name, code -> viewModel.switchGroup(name, code) },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLink(intent)
    }

    override fun onResume() {
        super.onResume()
        syncLocationTracking()
    }

    override fun onPause() {
        super.onPause()
        updatesActive = false
        fusedLocationClient.removeLocationUpdates(locationCallback)
    }

    private fun handleDeepLink(intent: Intent?) {
        val uri = intent?.data ?: return
        val host = uri.host.orEmpty()
        val isInvite = uri.scheme.equals("yetneh", ignoreCase = true) ||
            host.equals("yetneh.app", ignoreCase = true) ||
            host.equals("www.yetneh.app", ignoreCase = true)
        if (!isInvite) return
        val code = uri.lastPathSegment.orEmpty()
        if (Regex("^[A-Za-z0-9-]{3,24}$").matches(code)) {
            viewModel.joinInviteCode(code)
        }
    }

    private fun launchGoogleSignIn() {
        viewModel.setAuthLoading(true)
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(getString(R.string.default_web_client_id))
            .requestEmail()
            .build()
        val client = GoogleSignIn.getClient(this, gso)
        client.signOut().addOnCompleteListener {
            googleSignInLauncher.launch(client.signInIntent)
        }
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    private fun checkLocationPermission() {
        val granted = hasLocationPermission()
        viewModel.setLocationPermission(granted)
        if (granted) {
            fetchFreshLocation()
        }
    }

    private fun requestLocationPermissions() {
        locationPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            )
        )
    }

    /** High-accuracy GPS runs only when actively sharing; otherwise no background polling. */
    private fun syncLocationTracking() {
        val shouldTrack = viewModel.uiState.value.locationTrackingEnabled &&
            lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        if (shouldTrack && !updatesActive) {
            updatesActive = true
            startLocationUpdates()
        } else if (!shouldTrack && updatesActive) {
            updatesActive = false
            fusedLocationClient.removeLocationUpdates(locationCallback)
        }
    }

    @SuppressLint("MissingPermission")
    private fun fetchFreshLocation() {
        if (!hasLocationPermission()) return
        fusedLocationClient.lastLocation.addOnSuccessListener { location ->
            if (location != null) {
                viewModel.updateMyLocation(
                    latitude = location.latitude,
                    longitude = location.longitude,
                    hasPermission = true,
                )
            }
        }
        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
            .addOnSuccessListener { location ->
                if (location != null) {
                    viewModel.updateMyLocation(
                        latitude = location.latitude,
                        longitude = location.longitude,
                        hasPermission = true,
                    )
                }
            }
    }

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        if (!hasLocationPermission()) return
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 8_000L)
            .setMinUpdateIntervalMillis(4_000L)
            .setMinUpdateDistanceMeters(5f)
            .build()
        runCatching {
            fusedLocationClient.requestLocationUpdates(
                request,
                locationCallback,
                Looper.getMainLooper(),
            )
        }
    }
}
