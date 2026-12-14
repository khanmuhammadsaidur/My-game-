package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.R
import com.example.data.GameUiState
import com.example.model.GameCatalog
import com.example.model.TrackId
import com.example.model.TrackSpec
import com.example.ui.theme.CharcoalBg
import com.example.ui.theme.CharcoalCard
import com.example.ui.theme.CharcoalGlass
import com.example.ui.theme.CharcoalGlassBorder
import com.example.ui.theme.CurrencyPill
import com.example.ui.theme.Exo2ItalicFontFamily
import com.example.ui.theme.FacetedGemIcon
import com.example.ui.theme.GarageLineIcon
import com.example.ui.theme.KingDriftLogo
import com.example.ui.theme.PanelWhite
import com.example.ui.theme.PhotorealHeroCarStage
import com.example.ui.theme.PlayerAvatarCircle
import com.example.ui.theme.PositiveGreen
import com.example.ui.theme.RacingAccent
import com.example.ui.theme.RacingPrimaryButton
import com.example.ui.theme.RewardsLineIcon
import com.example.ui.theme.SettingsLineIcon
import com.example.ui.theme.ShopLineIcon
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.coastalParallaxDrag
import com.example.ui.theme.rememberCoastalParallaxState
import com.example.viewmodel.AuthSessionMode
import com.example.viewmodel.AuthUiState
import com.example.viewmodel.CloudSyncStatus
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun MainMenuScreen(
    uiState: GameUiState,
    authState: AuthUiState,
    onPlayClick: () -> Unit,
    onGarageClick: () -> Unit,
    onShopClick: () -> Unit,
    onRewardsClick: () -> Unit,
    onMissionsClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onSelectOrBuyCar: (String) -> Unit,
    onSelectOrUnlockTrack: (TrackId) -> Unit
) {
    val cars = GameCatalog.cars
    val selectedCarIndex = cars.indexOfFirst { it.id == uiState.selectedCarId }.coerceAtLeast(0)
    val carPagerState = rememberPagerState(initialPage = selectedCarIndex, pageCount = { cars.size })
    val displayedCar = cars[carPagerState.currentPage]
    val displayedCarProg = uiState.carProgress(displayedCar.id)
    val displayedCustom = uiState.carCustomization(displayedCar.id)
    val rewardReady = uiState.canClaimDailyReward || uiState.canSpinFreeToday || uiState.claimableMilestonesCount > 0

    // Keep car pager synced when selectedCarId changes from Garage
    LaunchedEffect(selectedCarIndex) {
        if (carPagerState.currentPage != selectedCarIndex && !carPagerState.isScrollInProgress) {
            carPagerState.animateScrollToPage(selectedCarIndex)
        }
    }

    // Automatically equip unlocked cars as user swipes cleanly across the hero stage
    LaunchedEffect(carPagerState) {
        snapshotFlow { carPagerState.settledPage }
            .distinctUntilChanged()
            .collect { settled ->
                val settledCar = cars.getOrNull(settled) ?: return@collect
                if (settledCar.id != uiState.selectedCarId && uiState.carProgress(settledCar.id).isUnlocked) {
                    onSelectOrBuyCar(settledCar.id)
                }
            }
    }

    val tracks = GameCatalog.tracks
    val selectedTrackIndex = tracks.indexOfFirst { it.id == uiState.selectedTrackId }.coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = selectedTrackIndex, pageCount = { tracks.size })

    LaunchedEffect(selectedTrackIndex) {
        if (pagerState.currentPage != selectedTrackIndex) {
            pagerState.animateScrollToPage(selectedTrackIndex)
        }
    }

    val parallax = rememberCoastalParallaxState()

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(CharcoalBg)
            .coastalParallaxDrag(parallax)
    ) {
        val isLandscape = maxWidth > maxHeight
        val isWideTopBar = maxWidth >= 560.dp

        // 1. Full-Screen Bundled Photorealistic Empty Golden-Hour Coastal Background
        Image(
            painter = painterResource(id = R.drawable.img_coastal_bg),
            contentDescription = "Golden-hour coastal cliff road",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.06f
                    scaleY = 1.06f
                    translationX = parallax.offsetX * 14f
                    translationY = parallax.offsetY * 8f
                }
        )

        // Subtle atmospheric contrast gradient so top logo, track card, RACE NOW & bottom nav stay legible
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.00f to CharcoalBg.copy(alpha = 0.56f),
                        0.22f to Color.Transparent,
                        0.50f to CharcoalBg.copy(alpha = 0.10f),
                        0.72f to CharcoalBg.copy(alpha = 0.72f),
                        0.90f to CharcoalBg.copy(alpha = 0.94f),
                        1.00f to CharcoalBg.copy(alpha = 0.98f)
                    )
                )
        )

        // Single Large Centered Swipeable Photorealistic Hero Car on the Coastal Road
        val carStageWidth = if (isLandscape) {
            (maxWidth * 0.48f).coerceIn(240.dp, 410.dp)
        } else {
            (maxWidth * 0.88f).coerceIn(280.dp, 480.dp)
        }
        val carStageHeight = if (isLandscape) {
            (carStageWidth * 0.56f).coerceAtMost(maxHeight * 0.50f)
        } else {
            (carStageWidth * 0.62f).coerceIn(216.dp, maxHeight * 0.34f)
        }
        val stageCenterX = if (isLandscape) maxWidth * 0.27f else maxWidth * 0.50f
        val stageCenterY = if (isLandscape) maxHeight * 0.60f else maxHeight * 0.44f

        Box(
            modifier = Modifier
                .size(width = carStageWidth, height = carStageHeight)
                .offset(
                    x = stageCenterX - carStageWidth / 2f + (parallax.offsetX * 10f).dp,
                    y = stageCenterY - carStageHeight / 2f + (parallax.offsetY * 4f).dp
                )
                .testTag("hero_car_showroom"),
            contentAlignment = Alignment.Center
        ) {
            HorizontalPager(
                state = carPagerState,
                beyondViewportPageCount = 1,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val pageCar = cars[page]
                val pageProg = uiState.carProgress(pageCar.id)

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    PhotorealHeroCarStage(
                        carId = pageCar.id,
                        carName = pageCar.name,
                        animateIdleHover = true,
                        showRoadReflection = true,
                        showGoldenRimLight = true,
                        modifier = Modifier.fillMaxSize()
                    )

                    if (!pageProg.isUnlocked) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = CharcoalBg.copy(alpha = 0.86f),
                            border = BorderStroke(1.dp, RacingAccent.copy(alpha = 0.75f)),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 14.dp)
                                .clickable { onSelectOrBuyCar(pageCar.id) }
                                .testTag("hero_unlock_car_${pageCar.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = "Locked",
                                    tint = RacingAccent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                FacetedGemIcon(modifier = Modifier.size(14.dp), animateSparkle = false)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "UNLOCK ${pageCar.gemPrice}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }
            }

            // Car carousel indicator dots below tires
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                cars.forEachIndexed { idx, _ ->
                    val active = idx == carPagerState.currentPage
                    Box(
                        modifier = Modifier
                            .width(if (active) 16.dp else 6.dp)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(if (active) RacingAccent else TextPrimary.copy(alpha = 0.35f))
                    )
                }
            }
        }

        // 2. Foreground Commercial UI Layer
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Slim Top Bar: Bold Italic Racing Logo + Player Photo/Name + Coin/Gem Balances with "+" Shop Button
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                shape = RoundedCornerShape(14.dp),
                color = CharcoalGlass,
                border = BorderStroke(1.dp, CharcoalGlassBorder)
            ) {
                if (isWideTopBar) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        KingDriftLogo(compact = true)

                        TopBarPlayerChip(
                            authState = authState,
                            onClick = onSettingsClick
                        )

                        CurrencyPill(
                            coins = uiState.coins,
                            gems = uiState.gems,
                            onAddGemsClick = onShopClick
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            KingDriftLogo(compact = true)

                            CurrencyPill(
                                coins = uiState.coins,
                                gems = uiState.gems,
                                onAddGemsClick = onShopClick
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(CharcoalBg.copy(alpha = 0.42f))
                                .clickable(onClick = onSettingsClick)
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                .testTag("topbar_player_profile"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                PlayerAvatarCircle(
                                    account = authState.currentUser,
                                    size = 22.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = authState.currentUser?.displayName ?: "Guest Driver",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when {
                                    authState.sessionMode != AuthSessionMode.SIGNED_IN -> "GUEST • SIGN IN"
                                    authState.cloudSyncStatus == CloudSyncStatus.SYNCING -> "SYNCING..."
                                    authState.cloudSyncStatus == CloudSyncStatus.OFFLINE -> "OFFLINE"
                                    authState.cloudSyncStatus == CloudSyncStatus.ERROR -> "SYNC ISSUE"
                                    else -> "CLOUD SYNCED"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                ),
                                color = when {
                                    authState.sessionMode != AuthSessionMode.SIGNED_IN -> RacingAccent
                                    authState.cloudSyncStatus == CloudSyncStatus.SYNCED -> PositiveGreen
                                    else -> TextSecondary
                                },
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (isLandscape) {
                // LANDSCAPE MAIN MENU
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.52f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ActiveCarSpecPill(
                                carName = displayedCar.name,
                                paintLabel = displayedCustom.paint.label,
                                topSpeedKmh = displayedCar.effectiveSpeedKmh(displayedCarProg.engineLevel),
                                bestScore = uiState.bestScore,
                                claimableMissions = uiState.claimableMilestonesCount,
                                onMissionsClick = onMissionsClick
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column(
                        modifier = Modifier
                            .weight(0.48f)
                            .widthIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        TrackSwipeSelector(
                            tracks = tracks,
                            pagerState = pagerState,
                            unlockedTracks = uiState.unlockedTracks,
                            selectedTrackId = uiState.selectedTrackId,
                            cardHeight = 114.dp,
                            horizontalContentPadding = 16.dp,
                            onSelectOrUnlockTrack = onSelectOrUnlockTrack
                        )
                        ProminentPlayButton(
                            trackName = GameCatalog.trackById(uiState.selectedTrackId).name,
                            onClick = onPlayClick
                        )
                    }
                }
            } else {
                // PORTRAIT MAIN MENU
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ActiveCarSpecPill(
                            carName = displayedCar.name,
                            paintLabel = displayedCustom.paint.label,
                            topSpeedKmh = displayedCar.effectiveSpeedKmh(displayedCarProg.engineLevel),
                            bestScore = uiState.bestScore,
                            claimableMissions = uiState.claimableMilestonesCount,
                            onMissionsClick = onMissionsClick
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 560.dp)
                            .align(Alignment.CenterHorizontally)
                            .padding(bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TrackSwipeSelector(
                            tracks = tracks,
                            pagerState = pagerState,
                            unlockedTracks = uiState.unlockedTracks,
                            selectedTrackId = uiState.selectedTrackId,
                            cardHeight = 126.dp,
                            horizontalContentPadding = 28.dp,
                            onSelectOrUnlockTrack = onSelectOrUnlockTrack
                        )
                        ProminentPlayButton(
                            trackName = GameCatalog.trackById(uiState.selectedTrackId).name,
                            onClick = onPlayClick
                        )
                    }
                }
            }

            // Unified Dark Charcoal Glass Bottom Navigation Bar (All 4 items consistent)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .shadow(12.dp, RoundedCornerShape(18.dp), ambientColor = Color.Black.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(18.dp),
                color = CharcoalGlass,
                border = BorderStroke(1.dp, CharcoalGlassBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BottomNavItem(
                        label = "GARAGE",
                        iconContent = { tint -> GarageLineIcon(tint = tint, modifier = Modifier.size(22.dp)) },
                        onClick = onGarageClick,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("menu_garage_button")
                    )
                    BottomNavItem(
                        label = "SHOP",
                        iconContent = { tint -> ShopLineIcon(tint = tint, modifier = Modifier.size(22.dp)) },
                        onClick = onShopClick,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("menu_shop_button")
                    )
                    BottomNavItem(
                        label = "REWARDS",
                        iconContent = { tint -> RewardsLineIcon(tint = tint, modifier = Modifier.size(22.dp)) },
                        showDot = rewardReady,
                        onClick = onRewardsClick,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("menu_rewards_button")
                    )
                    BottomNavItem(
                        label = "SETTINGS",
                        iconContent = { tint -> SettingsLineIcon(tint = tint, modifier = Modifier.size(22.dp)) },
                        onClick = onSettingsClick,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("menu_settings_button")
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveCarSpecPill(
    carName: String,
    paintLabel: String,
    topSpeedKmh: Int,
    bestScore: Int,
    claimableMissions: Int,
    onMissionsClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = CharcoalGlass,
            border = BorderStroke(1.dp, CharcoalGlassBorder)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text(
                    text = carName.uppercase(),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = Exo2ItalicFontFamily,
                        fontStyle = FontStyle.Italic,
                        fontSize = 15.sp
                    ),
                    color = TextPrimary
                )
                Text(
                    text = "$paintLabel • $topSpeedKmh KM/H",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onMissionsClick)
                    .testTag("menu_missions_button"),
                shape = RoundedCornerShape(12.dp),
                color = CharcoalGlass,
                border = BorderStroke(1.dp, if (claimableMissions > 0) RacingAccent else CharcoalGlassBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box {
                        Icon(
                            imageVector = Icons.Filled.Flag,
                            contentDescription = "Missions",
                            tint = if (claimableMissions > 0) RacingAccent else TextPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        if (claimableMissions > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(RacingAccent)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "MISSIONS",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = CharcoalGlass,
                border = BorderStroke(1.dp, CharcoalGlassBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = "Best Score",
                        tint = RacingAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text("BEST", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = TextSecondary)
                        Text("$bestScore", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackSwipeSelector(
    tracks: List<TrackSpec>,
    pagerState: androidx.compose.foundation.pager.PagerState,
    unlockedTracks: Set<TrackId>,
    selectedTrackId: TrackId,
    cardHeight: androidx.compose.ui.unit.Dp,
    horizontalContentPadding: androidx.compose.ui.unit.Dp,
    onSelectOrUnlockTrack: (TrackId) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "SWIPE CIRCUIT",
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                tracks.forEachIndexed { idx, _ ->
                    val isCurrent = pagerState.currentPage == idx
                    Box(
                        modifier = Modifier
                            .width(if (isCurrent) 18.dp else 6.dp)
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(if (isCurrent) RacingAccent else TextSecondary.copy(alpha = 0.45f))
                    )
                }
            }
        }

        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = horizontalContentPadding),
            pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            val track = tracks[page]
            val unlocked = track.id in unlockedTracks
            val selected = track.id == selectedTrackId
            TrackPreviewCard(
                track = track,
                isUnlocked = unlocked,
                isSelected = selected,
                height = cardHeight,
                onClick = { onSelectOrUnlockTrack(track.id) }
            )
        }
    }
}

@Composable
private fun TrackPreviewCard(
    track: TrackSpec,
    isUnlocked: Boolean,
    isSelected: Boolean,
    height: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .shadow(8.dp, shape, ambientColor = Color.Black.copy(alpha = 0.55f))
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag("track_card_${track.id.name.lowercase()}"),
        shape = shape,
        color = CharcoalCard,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) RacingAccent else CharcoalGlassBorder
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (track.id == TrackId.COASTAL_HIGHWAY) {
                Image(
                    painter = painterResource(id = R.drawable.img_coastal_bg),
                    contentDescription = track.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val horizonY = h * 0.48f

                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(track.skyTopColor, track.skyBottomColor),
                            startY = 0f,
                            endY = horizonY
                        ),
                        size = Size(w, horizonY)
                    )

                    drawCircle(
                        color = track.sunColor.copy(alpha = 0.85f),
                        radius = 16.dp.toPx(),
                        center = Offset(w * 0.78f, horizonY * 0.45f)
                    )

                    when (track.id) {
                        TrackId.MOUNTAIN_ROAD -> {
                            val mtn = Path().apply {
                                moveTo(0f, horizonY)
                                lineTo(w * 0.22f, horizonY - 26.dp.toPx())
                                lineTo(w * 0.45f, horizonY - 12.dp.toPx())
                                lineTo(w * 0.72f, horizonY - 32.dp.toPx())
                                lineTo(w, horizonY - 10.dp.toPx())
                                lineTo(w, horizonY)
                                close()
                            }
                            drawPath(mtn, color = Color(0xFF334155))
                        }
                        TrackId.CITY_EXPRESSWAY -> {
                            val bWidths = listOf(0.10f, 0.14f, 0.09f, 0.16f, 0.12f, 0.15f)
                            val bHeights = listOf(22f, 36f, 18f, 42f, 28f, 32f)
                            var bx = 0f
                            bWidths.forEachIndexed { idx, wf ->
                                val bw = w * wf
                                val bh = bHeights[idx].dp.toPx()
                                drawRect(
                                    color = Color(0xFF1E293B),
                                    topLeft = Offset(bx, horizonY - bh),
                                    size = Size(bw - 2.dp.toPx(), bh)
                                )
                                bx += bw + w * 0.04f
                            }
                        }
                        else -> Unit
                    }

                    drawRect(
                        color = track.foliageColor.copy(alpha = 0.85f),
                        topLeft = Offset(0f, horizonY),
                        size = Size(w, h - horizonY)
                    )

                    val roadPath = Path().apply {
                        moveTo(w * 0.42f, horizonY)
                        lineTo(w * 0.58f, horizonY)
                        lineTo(w * 0.92f, h)
                        lineTo(w * 0.08f, h)
                        close()
                    }
                    drawPath(roadPath, color = track.roadColor)
                    drawLine(track.laneLineColor.copy(alpha = 0.8f), Offset(w * 0.5f, horizonY + 4.dp.toPx()), Offset(w * 0.5f, h), strokeWidth = 2.dp.toPx())
                }
            }

            // Bottom gradient readability overlay
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.45f to CharcoalBg.copy(alpha = 0.35f),
                            1.0f to CharcoalBg.copy(alpha = 0.92f)
                        )
                    )
            )

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
            ) {
                if (!isUnlocked) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = CharcoalBg.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, CharcoalGlassBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "Locked",
                                tint = TextPrimary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            FacetedGemIcon(modifier = Modifier.size(14.dp), animateSparkle = false)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${track.gemPrice}",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                color = TextPrimary
                            )
                        }
                    }
                } else if (isSelected) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = RacingAccent
                    ) {
                        Text(
                            text = "SELECTED",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = PanelWhite,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = PositiveGreen.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, PositiveGreen)
                    ) {
                        Text(
                            text = "UNLOCKED",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = PositiveGreen,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(
                    text = track.name.uppercase(),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = Exo2ItalicFontFamily,
                        fontStyle = FontStyle.Italic
                    ),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = track.subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ProminentPlayButton(
    trackName: String,
    onClick: () -> Unit
) {
    RacingPrimaryButton(
        onClick = onClick,
        height = 60.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("play_button")
    ) {
        Icon(
            imageVector = Icons.Filled.PlayArrow,
            contentDescription = null,
            tint = PanelWhite,
            modifier = Modifier.size(30.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.Start) {
            Text(
                text = "RACE NOW",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = Exo2ItalicFontFamily,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 20.sp
                ),
                color = PanelWhite
            )
            Text(
                text = trackName.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = PanelWhite.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun BottomNavItem(
    label: String,
    iconContent: @Composable (Color) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showDot: Boolean = false
) {
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box {
            iconContent(TextPrimary)
            if (showDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(RacingAccent)
                        .border(1.dp, CharcoalBg, CircleShape)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp
            ),
            color = TextSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun TopBarPlayerChip(
    authState: AuthUiState,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("topbar_player_profile"),
        shape = RoundedCornerShape(10.dp),
        color = CharcoalBg.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, CharcoalGlassBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlayerAvatarCircle(
                account = authState.currentUser,
                size = 24.dp
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = authState.currentUser?.displayName ?: "Guest",
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 120.dp)
            )
        }
    }
}
