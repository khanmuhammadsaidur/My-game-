package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.StayCurrentLandscape
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.GameUiState
import com.example.model.CameraMode
import com.example.model.GraphicsQuality
import com.example.model.SteeringMode
import com.example.ui.race.rememberRawTiltState
import com.example.ui.theme.CharcoalBg
import com.example.ui.theme.CharcoalBorder
import com.example.ui.theme.CharcoalCard
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalGlass
import com.example.ui.theme.CharcoalGlassBorder
import com.example.ui.theme.DangerRed
import com.example.ui.theme.FacetedGemIcon
import com.example.ui.theme.FullBleedPhotoBackdrop
import com.example.ui.theme.OfficialGoogleSignInButton
import com.example.ui.theme.PanelWhite
import com.example.ui.theme.PlayerAvatarCircle
import com.example.ui.theme.PositiveGreen
import com.example.ui.theme.RacingAccent
import com.example.ui.theme.RacingPrimaryButton
import com.example.ui.theme.RacingTopBar
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.AuthSessionMode
import com.example.viewmodel.AuthUiState
import com.example.viewmodel.CloudSyncStatus
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(
    uiState: GameUiState,
    authState: AuthUiState,
    onGoogleSignIn: () -> Unit,
    onRetryCloudSync: () -> Unit,
    onSignOut: () -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onToggleEngineAudio: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onToggleRain: (Boolean) -> Unit,
    onSelectSteeringMode: (SteeringMode) -> Unit,
    onSteeringSensitivityChange: (Float) -> Unit,
    onToggleAutoGas: (Boolean) -> Unit,
    onToggleLandscapeDefault: (Boolean) -> Unit,
    onGrantTiltPermissionAndCalibrate: (Float) -> Unit,
    onCalibrateTilt: (Float) -> Unit,
    onSelectCameraMode: (CameraMode) -> Unit,
    onSelectGraphicsQuality: (GraphicsQuality) -> Unit,
    onResetProgress: () -> Unit,
    onOpenShop: () -> Unit,
    onBack: () -> Unit
) {
    var showResetDialog by remember { mutableStateOf(false) }
    var showTiltPermissionDialog by remember { mutableStateOf(false) }

    val (rawTiltState, hasTiltSensor) = rememberRawTiltState(
        active = showTiltPermissionDialog || uiState.steeringMode == SteeringMode.TILT
    )

    Box(modifier = Modifier.fillMaxSize().background(CharcoalBg)) {
        FullBleedPhotoBackdrop(
            topScrimAlpha = 0.80f,
            midScrimAlpha = 0.72f,
            bottomScrimAlpha = 0.94f
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            RacingTopBar(
                title = "SETTINGS",
                coins = uiState.coins,
                gems = uiState.gems,
                onAddGemsClick = onOpenShop,
                onBack = onBack
            )

        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 560.dp)
                .align(Alignment.CenterHorizontally)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("PLAYER ACCOUNT & CLOUD SAVE", style = MaterialTheme.typography.labelLarge, color = TextSecondary)

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CharcoalGlass,
                border = BorderStroke(1.dp, CharcoalGlassBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_account_card")
            ) {
                val account = authState.currentUser
                if (authState.sessionMode == AuthSessionMode.SIGNED_IN && account != null) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PlayerAvatarCircle(account = account, size = 48.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = account.displayName,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("settings_player_name")
                                )
                                account.email?.let { email ->
                                    Text(
                                        text = email,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                val (syncIcon, syncLabel, syncTint) = when (authState.cloudSyncStatus) {
                                    CloudSyncStatus.SYNCED -> Triple(Icons.Filled.CloudDone, "Synced to Cloud", PositiveGreen)
                                    CloudSyncStatus.SYNCING -> Triple(Icons.Filled.CloudSync, "Syncing progress...", TextSecondary)
                                    CloudSyncStatus.OFFLINE -> Triple(Icons.Filled.CloudOff, "Offline • Saved locally", RacingAccent)
                                    CloudSyncStatus.ERROR -> Triple(Icons.Filled.ErrorOutline, "Sync issue • Tap retry", DangerRed)
                                    CloudSyncStatus.IDLE -> Triple(Icons.Filled.CloudDone, "Cloud ready", TextSecondary)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(syncIcon, contentDescription = null, tint = syncTint, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(syncLabel, style = MaterialTheme.typography.labelSmall, color = syncTint)
                                }
                            }
                        }

                        authState.cloudSyncError?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.labelSmall,
                                color = DangerRed
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (authState.cloudSyncStatus == CloudSyncStatus.OFFLINE ||
                                authState.cloudSyncStatus == CloudSyncStatus.ERROR
                            ) {
                                RacingPrimaryButton(
                                    onClick = onRetryCloudSync,
                                    height = 46.dp,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_retry_sync_button")
                                ) {
                                    Text("RETRY SYNC", style = MaterialTheme.typography.labelLarge, color = PanelWhite)
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(onClick = onSignOut)
                                    .testTag("settings_sign_out_button"),
                                shape = RoundedCornerShape(12.dp),
                                color = DangerRed.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.6f))
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Logout,
                                        contentDescription = "Sign Out",
                                        tint = DangerRed,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("SIGN OUT", style = MaterialTheme.typography.labelLarge, color = DangerRed)
                                }
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PlayerAvatarCircle(account = null, size = 44.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Guest Driver",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary,
                                    modifier = Modifier.testTag("settings_player_name")
                                )
                                Text(
                                    text = "Progress is stored locally on this device. Sign in to sync & back up to Google Cloud.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }

                        authState.authError?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.labelSmall,
                                color = DangerRed
                            )
                        }

                        OfficialGoogleSignInButton(
                            onClick = onGoogleSignIn,
                            isLoading = authState.isAuthBusy,
                            label = "Continue with Google",
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_google_signin_button")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            Text("DRIVING CONTROLS", style = MaterialTheme.typography.labelLarge, color = TextSecondary)

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CharcoalGlass,
                border = BorderStroke(1.dp, CharcoalGlassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.TouchApp, contentDescription = null, tint = RacingAccent, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Control Style", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    SteeringMode.entries.forEach { mode ->
                        val selected = uiState.steeringMode == mode
                        val handleSelect = {
                            if (mode == SteeringMode.TILT && !uiState.tiltPermissionGranted) {
                                showTiltPermissionDialog = true
                            } else {
                                onSelectSteeringMode(mode)
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { handleSelect() }
                                .padding(vertical = 8.dp, horizontal = 6.dp)
                                .testTag("steering_${mode.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = handleSelect,
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = RacingAccent,
                                    unselectedColor = TextSecondary
                                )
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(mode.label, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                                Text(mode.subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                        }
                    }

                    if (uiState.steeringMode == SteeringMode.TILT) {
                        Spacer(modifier = Modifier.height(8.dp))
                        RacingPrimaryButton(
                            onClick = { onCalibrateTilt(rawTiltState.value) },
                            accentColor = CharcoalElevated,
                            height = 46.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("calibrate_tilt_button")
                        ) {
                            Icon(Icons.Filled.ScreenRotation, contentDescription = null, tint = RacingAccent, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (hasTiltSensor) "CALIBRATE TILT CENTER" else "MOTION SENSOR UNAVAILABLE",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }

            // Steering Sensitivity Slider
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CharcoalGlass,
                border = BorderStroke(1.dp, CharcoalGlassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Tune, contentDescription = null, tint = RacingAccent, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("Steering Sensitivity", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text("Adjust how sharply the car responds", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                        }
                        Text(
                            text = String.format(Locale.US, "%.1fx", uiState.steeringSensitivity),
                            style = MaterialTheme.typography.titleMedium,
                            color = RacingAccent
                        )
                    }
                    Slider(
                        value = uiState.steeringSensitivity.coerceIn(0.5f, 2.0f),
                        onValueChange = onSteeringSensitivityChange,
                        valueRange = 0.5f..2.0f,
                        steps = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("slider_steering_sensitivity"),
                        colors = SliderDefaults.colors(
                            thumbColor = PanelWhite,
                            activeTrackColor = RacingAccent,
                            inactiveTrackColor = CharcoalBg
                        )
                    )
                }
            }

            SettingSwitchRow(
                title = "Automatic Gas (Beginner)",
                subtitle = "Accelerate automatically; Brake & Nitro remain active",
                icon = Icons.Filled.Speed,
                checked = uiState.autoGasEnabled,
                onCheckedChange = onToggleAutoGas,
                testTag = "switch_auto_gas"
            )

            SettingSwitchRow(
                title = "Landscape Racing Default",
                subtitle = "Race in widescreen with wheel & pedals on the sides",
                icon = Icons.Filled.StayCurrentLandscape,
                checked = uiState.landscapeRaceDefault,
                onCheckedChange = onToggleLandscapeDefault,
                testTag = "switch_landscape_default"
            )

            Spacer(modifier = Modifier.height(6.dp))
            Text("CAMERA & 3D GRAPHICS", style = MaterialTheme.typography.labelLarge, color = TextSecondary)

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CharcoalGlass,
                border = BorderStroke(1.dp, CharcoalGlassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = null, tint = RacingAccent, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Camera View", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    CameraMode.entries.forEach { mode ->
                        val selected = uiState.cameraMode == mode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectCameraMode(mode) }
                                .padding(vertical = 6.dp, horizontal = 6.dp)
                                .testTag("camera_${mode.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = { onSelectCameraMode(mode) },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = RacingAccent,
                                    unselectedColor = TextSecondary
                                )
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(mode.label, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                                Text(mode.subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CharcoalGlass,
                border = BorderStroke(1.dp, CharcoalGlassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.HighQuality, contentDescription = null, tint = RacingAccent, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Graphics Quality", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GraphicsQuality.entries.forEach { quality ->
                            val selected = uiState.graphicsQuality == quality
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSelectGraphicsQuality(quality) }
                                    .testTag("graphics_${quality.name.lowercase()}"),
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) RacingAccent else CharcoalBg,
                                border = BorderStroke(1.dp, if (selected) RacingAccent else CharcoalBorder)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = quality.label.uppercase(),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) PanelWhite else TextSecondary
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = uiState.graphicsQuality.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text("AUDIO, WEATHER & FEEDBACK", style = MaterialTheme.typography.labelLarge, color = TextSecondary)

            SettingSwitchRow(
                title = "Sound Effects",
                subtitle = "Pickups, boost & collision audio",
                icon = Icons.Filled.VolumeUp,
                checked = uiState.soundEnabled,
                onCheckedChange = onToggleSound,
                testTag = "switch_sound"
            )

            SettingSwitchRow(
                title = "Engine Synth Audio",
                subtitle = "Speed-reactive engine & gear tone",
                icon = Icons.Filled.GraphicEq,
                checked = uiState.engineAudioEnabled,
                onCheckedChange = onToggleEngineAudio,
                testTag = "switch_engine"
            )

            SettingSwitchRow(
                title = "City Expressway Light Rain",
                subtitle = "Overcast rainfall & wet asphalt sheen",
                icon = Icons.Filled.WaterDrop,
                checked = uiState.rainEnabled,
                onCheckedChange = onToggleRain,
                testTag = "switch_rain"
            )

            SettingSwitchRow(
                title = "Haptic Feedback",
                subtitle = "Vibrate on curb hits, nitro boost & crashes",
                icon = Icons.Filled.Vibration,
                checked = uiState.hapticsEnabled,
                onCheckedChange = onToggleHaptics,
                testTag = "switch_haptics"
            )

            Spacer(modifier = Modifier.height(6.dp))
            Text("PURCHASE HISTORY", style = MaterialTheme.typography.labelLarge, color = TextSecondary)

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CharcoalGlass,
                border = BorderStroke(1.dp, CharcoalGlassBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("purchase_history_card")
            ) {
                if (uiState.purchaseHistory.isEmpty()) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.ReceiptLong, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "No gem pack purchases recorded yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                } else {
                    val numFmt = remember { NumberFormat.getNumberInstance(Locale.US) }
                    val dateFmt = remember { SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.getDefault()) }
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                        uiState.purchaseHistory.forEachIndexed { idx, record ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    FacetedGemIcon(
                                        modifier = Modifier.size(18.dp),
                                        animateSparkle = false
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = "+${numFmt.format(record.gemsAdded)} Gems",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = "${record.productId} • ${dateFmt.format(Date(record.purchasedAtMillis))}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                                Text(
                                    text = record.priceDisplay,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = RacingAccent
                                )
                            }
                            if (idx < uiState.purchaseHistory.lastIndex) {
                                HorizontalDivider(color = CharcoalBorder)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text("LOCAL SAVE DATA", style = MaterialTheme.typography.labelLarge, color = TextSecondary)

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CharcoalGlass,
                border = BorderStroke(1.dp, CharcoalGlassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.DirectionsCar, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "All vehicles, paint finishes, upgrades, coins & gems are saved locally on-device.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showResetDialog = true }
                    .testTag("reset_progress_button"),
                shape = RoundedCornerShape(12.dp),
                color = DangerRed.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.6f))
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = DangerRed)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("RESET LOCAL PROGRESS", style = MaterialTheme.typography.labelLarge, color = DangerRed)
                }
            }
        }
        }
    }

    if (showTiltPermissionDialog) {
        AlertDialog(
            onDismissRequest = { showTiltPermissionDialog = false },
            containerColor = CharcoalCard,
            icon = {
                Icon(Icons.Filled.ScreenRotation, contentDescription = null, tint = RacingAccent)
            },
            title = { Text("Allow Motion Steering?", color = TextPrimary) },
            text = {
                Text(
                    if (hasTiltSensor) {
                        "Tilt steering reads your device orientation to steer smoothly left and right. Hold your phone naturally and tap Allow & Calibrate."
                    } else {
                        "No accelerometer sensor was detected on this device, though you can still enable Tilt Steering and calibrate."
                    },
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showTiltPermissionDialog = false
                        onGrantTiltPermissionAndCalibrate(rawTiltState.value)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = RacingAccent)
                ) {
                    Text("ALLOW & CALIBRATE")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showTiltPermissionDialog = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = PanelWhite)
                ) {
                    Text("CANCEL")
                }
            }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = CharcoalCard,
            title = { Text("Reset Local Save?", color = TextPrimary) },
            text = {
                Text(
                    "This clears your coins, gems, unlocked vehicles, upgrades, tracks, and high scores back to defaults.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        onResetProgress()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = DangerRed)
                ) {
                    Text("RESET")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showResetDialog = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = PanelWhite)
                ) {
                    Text("CANCEL")
                }
            }
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CharcoalGlass,
        border = BorderStroke(1.dp, CharcoalGlassBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(icon, contentDescription = null, tint = RacingAccent, modifier = Modifier.size(22.dp))
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(testTag),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = PanelWhite,
                    checkedTrackColor = RacingAccent,
                    uncheckedThumbColor = TextSecondary,
                    uncheckedTrackColor = CharcoalBg
                )
            )
        }
    }
}
