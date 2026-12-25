package com.yetneh.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yetneh.app.model.AppLanguageMode
import com.yetneh.app.model.MapThemeMode
import com.yetneh.app.model.YetNehUiState
import com.yetneh.app.ui.theme.LiveGreen

@Composable
fun SettingsScreen(
    state: YetNehUiState,
    onUpdateName: (String) -> Unit,
    onToggleGhostMode: () -> Unit,
    onToggleFuzzy: () -> Unit,
    onToggleMutual: () -> Unit,
    onSetMapTheme: (MapThemeMode) -> Unit,
    onSetLanguage: (AppLanguageMode) -> Unit,
    onSetNotifications: (Boolean, Boolean, Boolean) -> Unit,
    onSignOut: () -> Unit,
    onOpenPrivacyDashboard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showNameDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Settings", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "ቅንብር · Preferences & privacy",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Profile row
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showNameDialog = true },
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = state.myName.take(2).uppercase(),
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(state.myName, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text(
                            text = if (state.isGhostMode) "Ghost Mode ON · ተደብቄያለሁ" else "Visible · አለሁ",
                            fontSize = 12.sp,
                            color = if (state.isGhostMode) MaterialTheme.colorScheme.onSurfaceVariant else LiveGreen,
                        )
                    }
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit name", modifier = Modifier.size(18.dp))
                }
            }
        }

        // Privacy
        item {
            SettingsSectionLabel("PRIVACY & GHOST MODE")
            SettingsSwitchRow(
                title = "Ghost Mode",
                subtitle = "Hide your location immediately",
                checked = state.isGhostMode,
                onToggle = onToggleGhostMode,
            )
            SettingsSwitchRow(
                title = "Approximate area (~500m)",
                subtitle = "Show your neighborhood instead of exact pin",
                checked = state.fuzzyLocationEnabled,
                onToggle = onToggleFuzzy,
            )
            SettingsSwitchRow(
                title = "Mutual Ghost rule",
                subtitle = "Hide friends while you're in Ghost Mode",
                checked = state.mutualGhostRule,
                onToggle = onToggleMutual,
            )
            SettingsActionRow(
                title = "Privacy Dashboard",
                subtitle = "See who can see your exact location",
                icon = Icons.Rounded.Shield,
                onClick = onOpenPrivacyDashboard,
            )
        }

        // Appearance
        item {
            SettingsSectionLabel("MAP & LANGUAGE")
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 8.dp)) {
                Text("Map theme", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MapThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = state.mapThemeMode == mode,
                            onClick = { onSetMapTheme(mode) },
                            label = { Text(mode.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                        )
                    }
                }
                Text("Language", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppLanguageMode.entries.forEach { mode ->
                        FilterChip(
                            selected = state.languageMode == mode,
                            onClick = { onSetLanguage(mode) },
                            label = { Text(mode.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                        )
                    }
                }
            }
        }

        // Notifications
        item {
            SettingsSectionLabel("NOTIFICATIONS")
            SettingsSwitchRow(
                title = "“የት ነህ?” pings",
                subtitle = "Alert when a friend asks where you are",
                checked = state.notifyPings,
                onToggle = { onSetNotifications(!state.notifyPings, state.notifyChat, state.notifyArrival) },
            )
            SettingsSwitchRow(
                title = "Group chat messages",
                subtitle = "New texts and Meet-Here plans",
                checked = state.notifyChat,
                onToggle = { onSetNotifications(state.notifyPings, !state.notifyChat, state.notifyArrival) },
            )
            SettingsSwitchRow(
                title = "Arrival nudges",
                subtitle = "Notify when a selected friend arrives",
                checked = state.notifyArrival,
                onToggle = { onSetNotifications(state.notifyPings, state.notifyChat, !state.notifyArrival) },
            )
        }

        item {
            Spacer(Modifier.height(4.dp))
            OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Sign out", fontWeight = FontWeight.Bold)
            }
            Text(
                text = if (state.userEmail.isNotBlank()) {
                    "${state.userEmail} · YetNeh v0.3.0"
                } else {
                    "YetNeh · የት ነህ?  v0.3.0"
                },
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp, bottom = 24.dp),
            )
        }
    }

    if (showNameDialog) {
        var nameDraft by remember { mutableStateOf(state.myName) }
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            title = { Text("Display name", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateName(nameDraft)
                    showNameDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showNameDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 6.dp),
    )
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggle() }
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = { onToggle() })
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box(
            modifier = Modifier.size(32.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp))
        }
    }
}
