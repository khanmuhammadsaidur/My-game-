package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.auth.launchGoogleSignIn
import com.example.ui.race.RaceScreen
import com.example.ui.screens.GarageScreen
import com.example.ui.screens.MainMenuScreen
import com.example.ui.screens.RewardsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShopScreen
import com.example.ui.theme.CharcoalBg
import com.example.ui.theme.CharcoalCard
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalGlass
import com.example.ui.theme.CharcoalGlassBorder
import com.example.ui.theme.CurrencyFlyOverlay
import com.example.ui.theme.DangerRed
import com.example.ui.theme.FullBleedPhotoBackdrop
import com.example.ui.theme.KingDriftLogo
import com.example.ui.theme.MergeProgressDialog
import com.example.ui.theme.NeonDriftTheme
import com.example.ui.theme.OfficialGoogleSignInButton
import com.example.ui.theme.RacingAccent
import com.example.ui.theme.RacingAccentLight
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.AuthSessionMode
import com.example.viewmodel.AuthUiState
import com.example.viewmodel.GameViewModel
import kotlinx.coroutines.delay

object Routes {
    const val MENU = "menu"
    const val RACE = "race"
    const val GARAGE = "garage"
    const val SHOP = "shop"
    const val REWARDS = "rewards"
    const val MISSIONS = "missions"
    const val SETTINGS = "settings"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setTitle(R.string.app_name)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            NeonDriftTheme {
                ApexRacingApp()
            }
        }
    }
}

@Composable
fun ApexRacingApp(viewModel: GameViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    var showSplash by remember { mutableStateOf(true) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val startGoogleSignIn: () -> Unit = {
        viewModel.setAuthBusy(true)
        launchGoogleSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = { firebaseUser ->
                viewModel.onGoogleSignInSuccess(firebaseUser)
            },
            onAuthError = { msg ->
                viewModel.setAuthError(msg)
            },
            onAuthCancelled = {
                viewModel.setAuthError("Google Sign-In was canceled. Try again or Play as Guest.")
            }
        )
    }

    LaunchedEffect(Unit) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = CharcoalBg,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = CharcoalElevated,
                    contentColor = TextPrimary,
                    actionColor = RacingAccent
                )
            }
        }
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = Routes.MENU,
                enterTransition = { fadeIn(animationSpec = tween(220)) },
                exitTransition = { fadeOut(animationSpec = tween(180)) }
            ) {
                composable(Routes.MENU) {
                    MainMenuScreen(
                        uiState = uiState,
                        authState = authState,
                        onPlayClick = {
                            viewModel.soundEngine.playClick()
                            navController.navigate(Routes.RACE)
                        },
                        onGarageClick = {
                            viewModel.soundEngine.playClick()
                            navController.navigate(Routes.GARAGE)
                        },
                        onShopClick = {
                            viewModel.soundEngine.playClick()
                            navController.navigate(Routes.SHOP)
                        },
                        onRewardsClick = {
                            viewModel.soundEngine.playClick()
                            navController.navigate(Routes.REWARDS)
                        },
                        onMissionsClick = {
                            viewModel.soundEngine.playClick()
                            navController.navigate(Routes.MISSIONS)
                        },
                        onSettingsClick = {
                            viewModel.soundEngine.playClick()
                            navController.navigate(Routes.SETTINGS)
                        },
                        onSelectOrBuyCar = { carId ->
                            viewModel.selectOrBuyCar(carId)
                        },
                        onSelectOrUnlockTrack = { trackId ->
                            viewModel.selectOrUnlockTrack(trackId)
                        }
                    )
                }

                composable(Routes.RACE) {
                    RaceScreen(
                        uiState = uiState,
                        soundEngine = viewModel.soundEngine,
                        hapticManager = viewModel.hapticManager,
                        onGrantTiltPermissionAndCalibrate = { offset ->
                            viewModel.grantTiltPermissionAndCalibrate(offset)
                        },
                        onCalibrateTilt = { offset ->
                            viewModel.calibrateTilt(offset)
                        },
                        onReviveWithGems = { cost, onResult ->
                            viewModel.spendGemsForRevive(cost, onResult)
                        },
                        onRaceFinished = { summary, incrementRaceCount ->
                            viewModel.recordRaceResult(
                                score = summary.score,
                                distanceMeters = summary.distanceMeters,
                                coinsEarned = summary.coinsEarned,
                                gemsEarned = summary.gemsEarned,
                                nearMisses = summary.nearMisses,
                                incrementRaceCount = incrementRaceCount
                            )
                        },
                        onExitToMenu = {
                            navController.popBackStack(Routes.MENU, inclusive = false)
                        }
                    )
                }

                composable(Routes.GARAGE) {
                    GarageScreen(
                        uiState = uiState,
                        onSelectOrBuyCar = { carId -> viewModel.selectOrBuyCar(carId) },
                        onCustomizeCar = { carId, paint, rim, spoiler ->
                            viewModel.customizeCar(carId, paint, rim, spoiler)
                        },
                        onBuyUpgrade = { carId, type -> viewModel.buyUpgrade(carId, type) },
                        onOpenShop = { navController.navigate(Routes.SHOP) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.SHOP) {
                    ShopScreen(
                        uiState = uiState,
                        gemPacks = viewModel.shopService.getGemPacksSortedByPrice(),
                        onBuyGemPack = { productId, onOutcome ->
                            viewModel.buyGemPack(productId, onOutcome)
                        },
                        onExchangeGemsForCoins = { gems, coins ->
                            viewModel.exchangeGemsForCoins(gems, coins)
                        },
                        onOpenRewards = { navController.navigate(Routes.REWARDS) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.REWARDS) {
                    RewardsScreen(
                        uiState = uiState,
                        soundEngine = viewModel.soundEngine,
                        openMissionsInitially = false,
                        onClaimDailyReward = { onClaimed ->
                            viewModel.claimDailyReward(onClaimed)
                        },
                        onSpinWheel = { useCoins, onResult ->
                            viewModel.spinWheel(useCoins, onResult)
                        },
                        onClaimMilestone = { spec -> viewModel.claimMilestone(spec) },
                        onOpenShop = { navController.navigate(Routes.SHOP) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.MISSIONS) {
                    RewardsScreen(
                        uiState = uiState,
                        soundEngine = viewModel.soundEngine,
                        openMissionsInitially = true,
                        onClaimDailyReward = { onClaimed ->
                            viewModel.claimDailyReward(onClaimed)
                        },
                        onSpinWheel = { useCoins, onResult ->
                            viewModel.spinWheel(useCoins, onResult)
                        },
                        onClaimMilestone = { spec -> viewModel.claimMilestone(spec) },
                        onOpenShop = { navController.navigate(Routes.SHOP) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        uiState = uiState,
                        authState = authState,
                        onGoogleSignIn = startGoogleSignIn,
                        onRetryCloudSync = { viewModel.retryCloudSync() },
                        onSignOut = { viewModel.signOut(credentialManager) },
                        onToggleSound = { viewModel.setSoundEnabled(it) },
                        onToggleEngineAudio = { viewModel.setEngineAudioEnabled(it) },
                        onToggleHaptics = { viewModel.setHapticsEnabled(it) },
                        onToggleRain = { viewModel.setRainEnabled(it) },
                        onSelectSteeringMode = { viewModel.setSteeringMode(it) },
                        onSteeringSensitivityChange = { viewModel.setSteeringSensitivity(it) },
                        onToggleAutoGas = { viewModel.setAutoGasEnabled(it) },
                        onToggleLandscapeDefault = { viewModel.setLandscapeRaceDefault(it) },
                        onGrantTiltPermissionAndCalibrate = { offset ->
                            viewModel.grantTiltPermissionAndCalibrate(offset)
                        },
                        onCalibrateTilt = { offset ->
                            viewModel.calibrateTilt(offset)
                        },
                        onSelectCameraMode = { viewModel.setCameraMode(it) },
                        onSelectGraphicsQuality = { viewModel.setGraphicsQuality(it) },
                        onResetProgress = { viewModel.resetProgress() },
                        onOpenShop = { navController.navigate(Routes.SHOP) },
                        onBack = { navController.popBackStack() }
                    )
                }
            }

            CurrencyFlyOverlay(
                coins = uiState.coins,
                gems = uiState.gems,
                modifier = Modifier.fillMaxSize()
            )

            AnimatedVisibility(
                visible = showSplash,
                enter = fadeIn(tween(120)),
                exit = fadeOut(tween(380))
            ) {
                KingDriftSplashScreen(
                    isDataReady = uiState.isLoaded,
                    authState = authState,
                    onGoogleSignInClick = startGoogleSignIn,
                    onPlayAsGuestClick = { viewModel.playAsGuest() },
                    onFinished = { showSplash = false }
                )
            }

            authState.pendingMerge?.let { pendingMerge ->
                MergeProgressDialog(
                    mergeState = pendingMerge,
                    onMergeConfirm = { viewModel.resolveMergeChoice(mergeLocalAndCloud = true) },
                    onUseCloudOnly = { viewModel.resolveMergeChoice(mergeLocalAndCloud = false) }
                )
            }
        }
    }
}

@Composable
private fun KingDriftSplashScreen(
    isDataReady: Boolean,
    authState: AuthUiState,
    onGoogleSignInClick: () -> Unit,
    onPlayAsGuestClick: () -> Unit,
    onFinished: () -> Unit
) {
    val progress = remember { Animatable(0f) }
    var loadingComplete by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 0.88f,
            animationSpec = tween(durationMillis = 740, easing = FastOutSlowInEasing)
        )
    }

    LaunchedEffect(isDataReady, progress.value) {
        if (isDataReady && progress.value >= 0.86f && !loadingComplete) {
            progress.animateTo(1f, animationSpec = tween(durationMillis = 220))
            loadingComplete = true
        }
    }

    // Automatically dismiss splash once loading is finished AND the user has chosen Google or Guest
    LaunchedEffect(loadingComplete, authState.sessionMode, authState.isAuthBusy) {
        if (loadingComplete &&
            authState.sessionMode != AuthSessionMode.UNDECIDED &&
            !authState.isAuthBusy
        ) {
            delay(140)
            onFinished()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CharcoalBg)
            .testTag("splash_screen")
    ) {
        FullBleedPhotoBackdrop(
            topScrimAlpha = 0.62f,
            midScrimAlpha = 0.45f,
            bottomScrimAlpha = 0.92f
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            KingDriftLogo(compact = false)
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(id = R.string.tagline_subtitle),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.4.sp
                ),
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(30.dp))

            if (!loadingComplete || authState.sessionMode != AuthSessionMode.UNDECIDED) {
                Box(
                    modifier = Modifier
                        .width(210.dp)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(CharcoalCard)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.value.coerceIn(0.04f, 1f))
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(RacingAccent, RacingAccentLight)
                                )
                            )
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (authState.isAuthBusy) {
                        "SYNCING CLOUD GARAGE..."
                    } else {
                        "LOADING GARAGE & CIRCUITS..."
                    },
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
                    color = TextSecondary
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 360.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OfficialGoogleSignInButton(
                        onClick = onGoogleSignInClick,
                        isLoading = authState.isAuthBusy,
                        label = "Continue with Google",
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("splash_google_signin_button")
                    )

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = !authState.isAuthBusy) { onPlayAsGuestClick() }
                            .testTag("splash_guest_button"),
                        shape = RoundedCornerShape(14.dp),
                        color = CharcoalGlass,
                        border = BorderStroke(1.dp, CharcoalGlassBorder)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Play as Guest",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = TextPrimary
                            )
                        }
                    }

                    Text(
                        text = "Sign in to sync coins, gems, cars & scores across devices",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )

                    authState.authError?.let { errorMsg ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = DangerRed.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("splash_auth_error")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ErrorOutline,
                                    contentDescription = "Sign-in error",
                                    tint = DangerRed,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = errorMsg,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
