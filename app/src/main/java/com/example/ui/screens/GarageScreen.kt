package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsScore
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameUiState
import com.example.model.CarPaintColor
import com.example.model.CarSpec
import com.example.model.CurrencyType
import com.example.model.GameCatalog
import com.example.model.RimStyle
import com.example.model.SpoilerStyle
import com.example.model.UpgradeType
import com.example.ui.theme.CharcoalBg
import com.example.ui.theme.CharcoalBorder
import com.example.ui.theme.CharcoalCard
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalGlass
import com.example.ui.theme.CharcoalGlassBorder
import com.example.ui.theme.FacetedGemIcon
import com.example.ui.theme.FullBleedPhotoBackdrop
import com.example.ui.theme.GoldCoinIcon
import com.example.ui.theme.NitroLineIcon
import com.example.ui.theme.PanelWhite
import com.example.ui.theme.PhotorealHeroCarStage
import com.example.ui.theme.PositiveGreen
import com.example.ui.theme.RacingAccent
import com.example.ui.theme.RacingPrimaryButton
import com.example.ui.theme.RacingTopBar
import com.example.ui.theme.StatBarWithPreview
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.Exo2ItalicFontFamily
import kotlinx.coroutines.launch

@Composable
fun GarageScreen(
    uiState: GameUiState,
    onSelectOrBuyCar: (String) -> Unit,
    onCustomizeCar: (String, CarPaintColor?, RimStyle?, SpoilerStyle?) -> Unit,
    onBuyUpgrade: (String, UpgradeType) -> Unit,
    onOpenShop: () -> Unit,
    onBack: () -> Unit
) {
    val cars = GameCatalog.cars
    val initialIndex = cars.indexOfFirst { it.id == uiState.selectedCarId }.coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = initialIndex, pageCount = { cars.size })
    val scope = rememberCoroutineScope()
    var previewUpgrade by remember { mutableStateOf(UpgradeType.ENGINE) }

    val car = cars[pagerState.currentPage]
    val progress = uiState.carProgress(car.id)
    val custom = uiState.carCustomization(car.id)
    val isEquipped = uiState.selectedCarId == car.id

    LaunchedEffect(uiState.selectedCarId) {
        val target = cars.indexOfFirst { it.id == uiState.selectedCarId }
        if (target >= 0 && target != pagerState.currentPage && !pagerState.isScrollInProgress) {
            pagerState.animateScrollToPage(target)
        }
    }

    val engineLevel = progress.engineLevel
    val nitroLevel = progress.nitroLevel
    val handlingLevel = progress.handlingLevel
    val tiresLevel = progress.tiresLevel

    val previewSpeedDelta = if (progress.isUnlocked && previewUpgrade == UpgradeType.ENGINE && engineLevel < CarSpec.MAX_UPGRADE_LEVEL) 0.032f else 0f
    val previewHandlingDelta = if (progress.isUnlocked && previewUpgrade == UpgradeType.HANDLING && handlingLevel < CarSpec.MAX_UPGRADE_LEVEL) 0.035f else 0f
    val previewNitroDelta = if (progress.isUnlocked && previewUpgrade == UpgradeType.NITRO && nitroLevel < CarSpec.MAX_UPGRADE_LEVEL) 0.035f else 0f
    val previewTiresDelta = if (progress.isUnlocked && previewUpgrade == UpgradeType.TIRES && tiresLevel < CarSpec.MAX_UPGRADE_LEVEL) 0.035f else 0f

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isLandscape = maxWidth > maxHeight

        // Golden-hour coastal backdrop matching the race world
        FullBleedPhotoBackdrop(
            topScrimAlpha = 0.72f,
            midScrimAlpha = 0.56f,
            bottomScrimAlpha = 0.90f
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            RacingTopBar(
                title = "SHOWROOM",
                coins = uiState.coins,
                gems = uiState.gems,
                onAddGemsClick = onOpenShop,
                onBack = onBack
            )

            // Quick Car Tabs + Page Indicator Dots (Synced bidirectionally with Swipe Pager)
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(cars, key = { _, item -> item.id }) { idx, item ->
                    val itemProg = uiState.carProgress(item.id)
                    val selected = idx == pagerState.currentPage
                    val equipped = item.id == uiState.selectedCarId
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                scope.launch { pagerState.animateScrollToPage(idx) }
                            }
                            .testTag("car_tab_${item.id}"),
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) PanelWhite else CharcoalGlass,
                        border = BorderStroke(1.dp, if (selected) PanelWhite else CharcoalGlassBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                color = if (selected) Color(0xFF111419) else TextSecondary
                            )
                            if (equipped) {
                                Spacer(modifier = Modifier.width(5.dp))
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Equipped",
                                    tint = if (selected) RacingAccent else PositiveGreen,
                                    modifier = Modifier.size(14.dp)
                                )
                            } else if (!itemProg.isUnlocked) {
                                Spacer(modifier = Modifier.width(5.dp))
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = "Locked",
                                    tint = if (selected) Color(0xFF525B6B) else TextMuted,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (isLandscape) {
                // LANDSCAPE 2-COLUMN SHOWROOM: Left = Swipeable Hero Car + Customization + Buy/Equip; Right = Stats + Upgrades
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.52f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ShowroomSwipeHeroStage(
                            cars = cars,
                            pagerState = pagerState,
                            uiState = uiState,
                            stageHeight = 166.dp
                        )
                        CustomizationGlassCard(
                            car = car,
                            custom = custom,
                            progressUnlocked = progress.isUnlocked,
                            isEquipped = isEquipped,
                            gemPrice = car.gemPrice,
                            userGems = uiState.gems,
                            onCustomize = { paint, rim, spoiler ->
                                onCustomizeCar(car.id, paint, rim, spoiler)
                            },
                            onActionClick = { onSelectOrBuyCar(car.id) }
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(0.48f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AnimatedStatsCard(
                            car = car,
                            engineLevel = engineLevel,
                            nitroLevel = nitroLevel,
                            handlingLevel = handlingLevel,
                            tiresLevel = tiresLevel,
                            previewSpeedDelta = previewSpeedDelta,
                            previewNitroDelta = previewNitroDelta,
                            previewHandlingDelta = previewHandlingDelta,
                            previewTiresDelta = previewTiresDelta
                        )
                        UpgradesColumn(
                            car = car,
                            progress = progress,
                            uiState = uiState,
                            previewUpgrade = previewUpgrade,
                            onPreview = { previewUpgrade = it },
                            onBuyUpgrade = { onBuyUpgrade(car.id, it) }
                        )
                    }
                }
            } else {
                // PORTRAIT FULL-SCREEN SWIPEABLE SHOWROOM
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 580.dp)
                        .align(Alignment.CenterHorizontally)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ShowroomSwipeHeroStage(
                        cars = cars,
                        pagerState = pagerState,
                        uiState = uiState,
                        stageHeight = 212.dp
                    )

                    AnimatedStatsCard(
                        car = car,
                        engineLevel = engineLevel,
                        nitroLevel = nitroLevel,
                        handlingLevel = handlingLevel,
                        tiresLevel = tiresLevel,
                        previewSpeedDelta = previewSpeedDelta,
                        previewNitroDelta = previewNitroDelta,
                        previewHandlingDelta = previewHandlingDelta,
                        previewTiresDelta = previewTiresDelta
                    )

                    CustomizationGlassCard(
                        car = car,
                        custom = custom,
                        progressUnlocked = progress.isUnlocked,
                        isEquipped = isEquipped,
                        gemPrice = car.gemPrice,
                        userGems = uiState.gems,
                        onCustomize = { paint, rim, spoiler ->
                            onCustomizeCar(car.id, paint, rim, spoiler)
                        },
                        onActionClick = { onSelectOrBuyCar(car.id) }
                    )

                    UpgradesColumn(
                        car = car,
                        progress = progress,
                        uiState = uiState,
                        previewUpgrade = previewUpgrade,
                        onPreview = { previewUpgrade = it },
                        onBuyUpgrade = { onBuyUpgrade(car.id, it) }
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
        }
    }
}

@Composable
private fun ShowroomSwipeHeroStage(
    cars: List<CarSpec>,
    pagerState: androidx.compose.foundation.pager.PagerState,
    uiState: GameUiState,
    stageHeight: androidx.compose.ui.unit.Dp
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        HorizontalPager(
            state = pagerState,
            pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            val pageCar = cars[page]
            val pageProg = uiState.carProgress(pageCar.id)
            val pageCustom = uiState.carCustomization(pageCar.id)
            val isEquipped = uiState.selectedCarId == pageCar.id
            val shape = RoundedCornerShape(18.dp)

            Surface(
                shape = shape,
                color = CharcoalGlass,
                border = BorderStroke(1.dp, CharcoalGlassBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(10.dp, shape, ambientColor = Color.Black.copy(alpha = 0.55f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "CLASS ${pageCar.tier} • ${pageCar.category.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = RacingAccent
                            )
                            Text(
                                text = pageCar.name.uppercase(),
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontFamily = Exo2ItalicFontFamily,
                                    fontStyle = FontStyle.Italic
                                ),
                                color = TextPrimary
                            )
                        }
                        if (isEquipped) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = PositiveGreen.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, PositiveGreen)
                            ) {
                                Text(
                                    text = "SELECTED",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PositiveGreen,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        } else if (!pageProg.isUnlocked) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = CharcoalBg.copy(alpha = 0.85f),
                                border = BorderStroke(1.dp, CharcoalGlassBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FacetedGemIcon(modifier = Modifier.size(16.dp), animateSparkle = false)
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("${pageCar.gemPrice}", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(stageHeight)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFF1F252F).copy(alpha = 0.72f),
                                        Color(0xFF13161D).copy(alpha = 0.86f),
                                        Color(0xFF0A0C10).copy(alpha = 0.94f)
                                    )
                                )
                            )
                            .border(1.dp, CharcoalGlassBorder, RoundedCornerShape(14.dp))
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height

                            // Warm golden-hour reflection strip & reflective showroom floor
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color(0x33F59E0B),
                                        Color(0xFF0E1015)
                                    ),
                                    startY = h * 0.56f,
                                    endY = h
                                ),
                                topLeft = Offset(0f, h * 0.56f),
                                size = Size(w, h * 0.44f)
                            )

                            drawOval(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        pageCustom.paint.baseColor.copy(alpha = 0.25f),
                                        Color.Transparent
                                    ),
                                    center = Offset(w * 0.50f, h * 0.82f),
                                    radius = w * 0.42f
                                ),
                                topLeft = Offset(w * 0.08f, h * 0.66f),
                                size = Size(w * 0.84f, h * 0.30f)
                            )
                        }

                        PhotorealHeroCarStage(
                            carId = pageCar.id,
                            carName = pageCar.name,
                            animateIdleHover = true,
                            showRoadReflection = true,
                            showGoldenRimLight = true,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Swipe indicator dots
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            cars.forEachIndexed { idx, _ ->
                val active = idx == pagerState.currentPage
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .width(if (active) 20.dp else 7.dp)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(if (active) RacingAccent else TextSecondary.copy(alpha = 0.45f))
                )
            }
        }
    }
}

@Composable
private fun AnimatedStatsCard(
    car: CarSpec,
    engineLevel: Int,
    nitroLevel: Int,
    handlingLevel: Int,
    tiresLevel: Int,
    previewSpeedDelta: Float,
    previewNitroDelta: Float,
    previewHandlingDelta: Float,
    previewTiresDelta: Float
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CharcoalGlass,
        border = BorderStroke(1.dp, CharcoalGlassBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text(
                text = "VEHICLE TELEMETRY",
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary
            )
            StatBarWithPreview(
                label = "TOP SPEED",
                currentValue = car.effectiveSpeedNorm(engineLevel),
                previewDelta = previewSpeedDelta,
                valueText = "${car.effectiveSpeedKmh(engineLevel)} KM/H"
            )
            StatBarWithPreview(
                label = "NITRO BOOST",
                currentValue = car.effectiveNitroNorm(nitroLevel),
                previewDelta = previewNitroDelta,
                valueText = "${(car.effectiveNitroNorm(nitroLevel) * 100).toInt()}"
            )
            StatBarWithPreview(
                label = "HANDLING",
                currentValue = car.effectiveHandlingNorm(handlingLevel),
                previewDelta = previewHandlingDelta,
                valueText = "${(car.effectiveHandlingNorm(handlingLevel) * 100).toInt()}"
            )
            StatBarWithPreview(
                label = "GRIP & TIRES",
                currentValue = car.effectiveTiresNorm(tiresLevel),
                previewDelta = previewTiresDelta,
                valueText = "${(car.effectiveTiresNorm(tiresLevel) * 100).toInt()}"
            )
        }
    }
}

@Composable
private fun CustomizationGlassCard(
    car: CarSpec,
    custom: com.example.data.CarCustomization,
    progressUnlocked: Boolean,
    isEquipped: Boolean,
    gemPrice: Int,
    userGems: Int,
    onCustomize: (CarPaintColor?, RimStyle?, SpoilerStyle?) -> Unit,
    onActionClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CharcoalGlass,
        border = BorderStroke(1.dp, CharcoalGlassBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "PAINT FINISH • ${custom.paint.label.uppercase()}",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CarPaintColor.entries.forEach { paint ->
                    val selectedPaint = custom.paint == paint
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(paint.baseColor)
                            .border(
                                width = if (selectedPaint) 2.5.dp else 1.dp,
                                color = if (selectedPaint) RacingAccent else CharcoalGlassBorder,
                                shape = CircleShape
                            )
                            .clickable { onCustomize(paint, null, null) }
                            .testTag("paint_${paint.id}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "ALLOY RIMS",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(RimStyle.entries) { rim ->
                    val selected = custom.rim == rim
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onCustomize(null, rim, null) }
                            .testTag("rim_${rim.id}"),
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) RacingAccent.copy(alpha = 0.20f) else CharcoalBg.copy(alpha = 0.75f),
                        border = BorderStroke(1.dp, if (selected) RacingAccent else CharcoalGlassBorder)
                    ) {
                        Text(
                            text = rim.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) TextPrimary else TextSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "REAR SPOILER",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SpoilerStyle.entries) { spoiler ->
                    val selected = custom.spoiler == spoiler
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onCustomize(null, null, spoiler) }
                            .testTag("spoiler_${spoiler.id}"),
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) RacingAccent.copy(alpha = 0.20f) else CharcoalBg.copy(alpha = 0.75f),
                        border = BorderStroke(1.dp, if (selected) RacingAccent else CharcoalGlassBorder)
                    ) {
                        Text(
                            text = spoiler.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) TextPrimary else TextSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                        )
                    }
                }
            }

            if (!isEquipped) {
                Spacer(modifier = Modifier.height(14.dp))
                val canBuy = progressUnlocked || userGems >= gemPrice
                RacingPrimaryButton(
                    onClick = onActionClick,
                    enabled = canBuy,
                    accentColor = if (progressUnlocked) PanelWhite else RacingAccent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("car_action_button")
                ) {
                    if (progressUnlocked) {
                        Text("EQUIP VEHICLE", style = MaterialTheme.typography.labelLarge, color = Color(0xFF111419))
                    } else {
                        FacetedGemIcon(modifier = Modifier.size(18.dp), animateSparkle = false)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "BUY FOR $gemPrice GEMS",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (canBuy) PanelWhite else TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UpgradesColumn(
    car: CarSpec,
    progress: com.example.model.CarProgress,
    uiState: GameUiState,
    previewUpgrade: UpgradeType,
    onPreview: (UpgradeType) -> Unit,
    onBuyUpgrade: (UpgradeType) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "PERFORMANCE TUNING",
            style = MaterialTheme.typography.labelLarge,
            color = TextSecondary
        )
        Text(
            text = "Tap card to preview gain",
            style = MaterialTheme.typography.labelSmall,
            color = PositiveGreen
        )
    }

    UpgradeType.entries.forEach { type ->
        val currentLv = progress.levelOf(type)
        val cost = car.upgradeCost(type, currentLv)
        val isPreviewing = previewUpgrade == type
        val canAfford = when {
            !progress.isUnlocked -> false
            cost == null -> false
            cost.currency == CurrencyType.COINS -> uiState.coins >= cost.amount
            else -> uiState.gems >= cost.amount
        }

        UpgradeCard(
            type = type,
            currentLevel = currentLv,
            maxLevel = CarSpec.MAX_UPGRADE_LEVEL,
            costAmount = cost?.amount,
            costCurrency = cost?.currency,
            isUnlocked = progress.isUnlocked,
            isPreviewing = isPreviewing,
            canAfford = canAfford,
            onPreview = { onPreview(type) },
            onUpgrade = {
                onPreview(type)
                onBuyUpgrade(type)
            }
        )
    }
}

@Composable
private fun UpgradeCard(
    type: UpgradeType,
    currentLevel: Int,
    maxLevel: Int,
    costAmount: Int?,
    costCurrency: CurrencyType?,
    isUnlocked: Boolean,
    isPreviewing: Boolean,
    canAfford: Boolean,
    onPreview: () -> Unit,
    onUpgrade: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CharcoalGlass,
        border = BorderStroke(
            width = if (isPreviewing) 1.5.dp else 1.dp,
            color = if (isPreviewing) RacingAccent else CharcoalGlassBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onPreview)
            .testTag("upgrade_card_${type.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(CharcoalElevated),
                contentAlignment = Alignment.Center
            ) {
                when (type) {
                    UpgradeType.NITRO -> NitroLineIcon(tint = RacingAccent, modifier = Modifier.size(22.dp))
                    UpgradeType.ENGINE -> Icon(Icons.Filled.Speed, contentDescription = type.displayName, tint = RacingAccent, modifier = Modifier.size(22.dp))
                    UpgradeType.HANDLING -> Icon(Icons.Filled.Tune, contentDescription = type.displayName, tint = RacingAccent, modifier = Modifier.size(22.dp))
                    UpgradeType.TIRES -> Icon(Icons.Filled.SportsScore, contentDescription = type.displayName, tint = RacingAccent, modifier = Modifier.size(22.dp))
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(type.displayName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(type.description, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    for (lv in 1..maxLevel) {
                        val filled = lv <= currentLevel
                        val nextPreview = lv == currentLevel + 1 && isPreviewing && isUnlocked
                        Box(
                            modifier = Modifier
                                .width(20.dp)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        filled -> RacingAccent
                                        nextPreview -> PositiveGreen
                                        else -> CharcoalBg
                                    }
                                )
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Lv $currentLevel/$maxLevel", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            if (!isUnlocked) {
                Text("LOCKED", style = MaterialTheme.typography.labelMedium, color = TextMuted)
            } else if (costAmount == null || costCurrency == null) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = PositiveGreen.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, PositiveGreen)
                ) {
                    Text(
                        text = "MAXED",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                        color = PositiveGreen,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            } else {
                val isGems = costCurrency == CurrencyType.GEMS
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = canAfford, onClick = onUpgrade)
                        .alpha(if (canAfford) 1f else 0.45f)
                        .testTag("upgrade_buy_${type.name.lowercase()}"),
                    shape = RoundedCornerShape(10.dp),
                    color = if (canAfford) PanelWhite else CharcoalBg,
                    border = BorderStroke(1.dp, if (canAfford) PanelWhite else CharcoalBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isGems) {
                            FacetedGemIcon(modifier = Modifier.size(16.dp), animateSparkle = false)
                        } else {
                            GoldCoinIcon(modifier = Modifier.size(16.dp), animateShine = false)
                        }
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "$costAmount",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (canAfford) Color(0xFF111419) else TextMuted
                        )
                    }
                }
            }
        }
    }
}
