package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundEngine
import com.example.data.GameUiState
import com.example.model.DailyRewardDay
import com.example.model.GameCatalog
import com.example.model.MilestoneSpec
import com.example.model.SpinSegment
import com.example.ui.theme.CharcoalBg
import com.example.ui.theme.CharcoalBorder
import com.example.ui.theme.CharcoalCard
import com.example.ui.theme.CharcoalGlass
import com.example.ui.theme.CharcoalGlassBorder
import com.example.ui.theme.CoinAmber
import com.example.ui.theme.FacetedGemIcon
import com.example.ui.theme.FullBleedPhotoBackdrop
import com.example.ui.theme.GemSky
import com.example.ui.theme.GoldCoinIcon
import com.example.ui.theme.PanelWhite
import com.example.ui.theme.PositiveGreen
import com.example.ui.theme.RacingAccent
import com.example.ui.theme.RacingPrimaryButton
import com.example.ui.theme.RacingTopBar
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextOnWhite
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

private enum class RewardTab(val label: String) {
    DAILY("DAILY"),
    WHEEL("SPIN WHEEL"),
    MILESTONES("MISSIONS")
}

@Composable
fun RewardsScreen(
    uiState: GameUiState,
    soundEngine: SoundEngine,
    openMissionsInitially: Boolean = false,
    onClaimDailyReward: ((DailyRewardDay) -> Unit) -> Unit,
    onSpinWheel: (Boolean, (Int, SpinSegment) -> Unit) -> Unit,
    onClaimMilestone: (MilestoneSpec) -> Unit,
    onOpenShop: () -> Unit,
    onBack: () -> Unit
) {
    var selectedTab by remember(openMissionsInitially) {
        mutableStateOf(if (openMissionsInitially) RewardTab.MILESTONES else RewardTab.DAILY)
    }
    var lastRewardBanner by remember { mutableStateOf<String?>(null) }

    Box(modifier = Modifier.fillMaxSize().background(CharcoalBg)) {
        FullBleedPhotoBackdrop(
            topScrimAlpha = 0.78f,
            midScrimAlpha = 0.70f,
            bottomScrimAlpha = 0.94f
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            RacingTopBar(
                title = if (selectedTab == RewardTab.MILESTONES) "MISSIONS" else "REWARDS",
                coins = uiState.coins,
                gems = uiState.gems,
                onAddGemsClick = onOpenShop,
                onBack = onBack
            )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .align(Alignment.CenterHorizontally)
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RewardTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                val hasDot = when (tab) {
                    RewardTab.DAILY -> uiState.canClaimDailyReward
                    RewardTab.WHEEL -> uiState.canSpinFreeToday
                    RewardTab.MILESTONES -> uiState.claimableMilestonesCount > 0
                }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { selectedTab = tab }
                        .testTag("rewards_tab_${tab.name.lowercase()}"),
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) PanelWhite else CharcoalGlass,
                    border = BorderStroke(1.dp, if (isSelected) PanelWhite else CharcoalGlassBorder)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                                color = if (isSelected) TextOnWhite else TextSecondary
                            )
                            if (hasDot) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(RacingAccent)
                                )
                            }
                        }
                    }
                }
            }
        }

        lastRewardBanner?.let { msg ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(10.dp),
                color = PositiveGreen.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, PositiveGreen)
            ) {
                Text(
                    text = msg,
                    style = MaterialTheme.typography.titleMedium,
                    color = PositiveGreen,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 560.dp)
                .align(Alignment.CenterHorizontally)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedTab) {
                RewardTab.DAILY -> DailyCalendarSection(
                    uiState = uiState,
                    onClaim = {
                        onClaimDailyReward { reward ->
                            lastRewardBanner = "Day ${reward.day} Claimed: +${reward.coins} Coins & +${reward.gems} Gems"
                        }
                    }
                )
                RewardTab.WHEEL -> SpinWheelSection(
                    uiState = uiState,
                    soundEngine = soundEngine,
                    onSpin = { useCoins, onResult -> onSpinWheel(useCoins, onResult) },
                    onPrizeLanded = { segment -> lastRewardBanner = "Prize Won: ${segment.label}" }
                )
                RewardTab.MILESTONES -> MilestonesSection(
                    uiState = uiState,
                    onClaim = onClaimMilestone
                )
            }
        }
    }
    }
}

@Composable
private fun DailyCalendarSection(
    uiState: GameUiState,
    onClaim: () -> Unit
) {
    val activeDay = (uiState.dailyStreakDay % GameCatalog.dailyRewards.size) + 1

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CharcoalGlass,
        border = BorderStroke(1.dp, CharcoalGlassBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("7-DAY DRIVER BONUS", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
            Text(
                text = if (uiState.canClaimDailyReward) "Day $activeDay reward ready to claim." else "Next reward unlocks tomorrow (Day $activeDay).",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(14.dp))

            val firstSix = GameCatalog.dailyRewards.take(6)
            for (rowIndex in 0 until 2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (colIndex in 0 until 3) {
                        val dayItem = firstSix[rowIndex * 3 + colIndex]
                        val isPast = dayItem.day < activeDay
                        val isToday = dayItem.day == activeDay
                        DailyDayTile(
                            item = dayItem,
                            isClaimed = isPast,
                            isCurrent = isToday,
                            canClaim = isToday && uiState.canClaimDailyReward,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            val day7 = GameCatalog.dailyRewards.last()
            val isDay7Current = day7.day == activeDay
            DailyDayTile(
                item = day7,
                isClaimed = false,
                isCurrent = isDay7Current,
                canClaim = isDay7Current && uiState.canClaimDailyReward,
                modifier = Modifier.fillMaxWidth(),
                isJackpot = true
            )

            Spacer(modifier = Modifier.height(16.dp))

            RacingPrimaryButton(
                onClick = onClaim,
                enabled = uiState.canClaimDailyReward,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("claim_daily_button")
            ) {
                Text(
                    text = if (uiState.canClaimDailyReward) "CLAIM DAY $activeDay" else "CLAIMED TODAY",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (uiState.canClaimDailyReward) PanelWhite else TextSecondary
                )
            }
        }
    }
}

@Composable
private fun DailyDayTile(
    item: DailyRewardDay,
    isClaimed: Boolean,
    isCurrent: Boolean,
    canClaim: Boolean,
    modifier: Modifier = Modifier,
    isJackpot: Boolean = false
) {
    val bg = if (canClaim) PanelWhite else CharcoalBg
    val labelCol = if (canClaim) TextOnWhite else if (isCurrent) RacingAccent else TextSecondary
    val valueCol = if (canClaim) TextOnWhite else TextPrimary

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = BorderStroke(
            width = if (canClaim) 2.dp else 1.dp,
            color = if (canClaim) RacingAccent else if (isClaimed) PositiveGreen else CharcoalBorder
        )
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (isJackpot) "DAY 7 JACKPOT" else "DAY ${item.day}",
                    style = MaterialTheme.typography.labelMedium,
                    color = labelCol
                )
                if (isClaimed) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(Icons.Filled.CheckCircle, contentDescription = "Claimed", tint = PositiveGreen, modifier = Modifier.size(13.dp))
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                GoldCoinIcon(modifier = Modifier.size(15.dp), animateShine = false)
                Spacer(modifier = Modifier.width(4.dp))
                Text("${item.coins}", style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp), color = valueCol)
            }
            Spacer(modifier = Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                FacetedGemIcon(modifier = Modifier.size(15.dp), animateSparkle = false)
                Spacer(modifier = Modifier.width(4.dp))
                Text("+${item.gems}", style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp), color = valueCol)
            }
        }
    }
}

@Composable
private fun SpinWheelSection(
    uiState: GameUiState,
    soundEngine: SoundEngine,
    onSpin: (Boolean, (Int, SpinSegment) -> Unit) -> Unit,
    onPrizeLanded: (SpinSegment) -> Unit
) {
    val segments = GameCatalog.spinSegments
    val sweepAngle = 360f / segments.size
    val rotationAnim = remember { Animatable(0f) }
    var isSpinning by remember { mutableStateOf(false) }
    var lastTickSegment by remember { mutableIntStateOf(-1) }
    val scope = rememberCoroutineScope()

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CharcoalGlass,
        border = BorderStroke(1.dp, CharcoalGlassBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("PRIZE WHEEL", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
            Text(
                text = if (uiState.canSpinFreeToday) "1 Free Daily Spin Available" else "Additional spins cost 150 Coins",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(14.dp))

            Canvas(modifier = Modifier.size(width = 24.dp, height = 18.dp)) {
                val p = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(size.width, 0f)
                    lineTo(size.width * 0.5f, size.height)
                    close()
                }
                drawPath(p, color = RacingAccent)
            }

            Box(
                modifier = Modifier.size(248.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val diameter = size.minDimension
                    val radius = diameter * 0.47f
                    val center = Offset(size.width * 0.5f, size.height * 0.5f)
                    val topLeft = Offset(center.x - radius, center.y - radius)
                    val arcSize = Size(radius * 2f, radius * 2f)

                    rotate(degrees = rotationAnim.value, pivot = center) {
                        segments.forEachIndexed { index, seg ->
                            val startDeg = -90f - sweepAngle * 0.5f + index * sweepAngle
                            drawArc(
                                color = seg.color.copy(alpha = 0.85f),
                                startAngle = startDeg,
                                sweepAngle = sweepAngle,
                                useCenter = true,
                                topLeft = topLeft,
                                size = arcSize
                            )
                            drawArc(
                                color = CharcoalBg,
                                startAngle = startDeg,
                                sweepAngle = sweepAngle,
                                useCenter = true,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = 2.dp.toPx())
                            )
                        }
                    }

                    drawCircle(
                        color = PanelWhite,
                        radius = radius,
                        center = center,
                        style = Stroke(width = 3.dp.toPx())
                    )
                    drawCircle(color = CharcoalBg, radius = 24.dp.toPx(), center = center)
                    drawCircle(
                        color = PanelWhite,
                        radius = 24.dp.toPx(),
                        center = center,
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
                Icon(Icons.Filled.Casino, contentDescription = "Wheel Hub", tint = PanelWhite, modifier = Modifier.size(22.dp))
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                segments.take(4).forEach { PrizePill(it, Modifier.weight(1f)) }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                segments.drop(4).forEach { PrizePill(it, Modifier.weight(1f)) }
            }

            Spacer(modifier = Modifier.height(18.dp))

            val canSpin = !isSpinning && (uiState.canSpinFreeToday || uiState.coins >= 150)
            RacingPrimaryButton(
                onClick = {
                    if (!canSpin) return@RacingPrimaryButton
                    isSpinning = true
                    onSpin(true) { targetIdx, segment ->
                        scope.launch {
                            val desiredMod = (360f - (targetIdx * sweepAngle)) % 360f
                            val currentMod = rotationAnim.value % 360f
                            val delta = ((desiredMod - currentMod) + 360f) % 360f
                            val targetRotation = rotationAnim.value + 1440f + delta

                            rotationAnim.animateTo(
                                targetValue = targetRotation,
                                animationSpec = tween(
                                    durationMillis = 3200,
                                    easing = CubicBezierEasing(0.12f, 0.85f, 0.2f, 1f)
                                )
                            ) {
                                val segNow = (((value + sweepAngle * 0.5f) / sweepAngle).toInt()) % segments.size
                                if (segNow != lastTickSegment) {
                                    lastTickSegment = segNow
                                    soundEngine.playWheelTick()
                                }
                            }
                            soundEngine.playReward()
                            isSpinning = false
                            onPrizeLanded(segment)
                        }
                    }
                },
                enabled = canSpin,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("spin_wheel_button")
            ) {
                Text(
                    text = when {
                        isSpinning -> "SPINNING..."
                        uiState.canSpinFreeToday -> "FREE DAILY SPIN"
                        else -> "SPIN FOR 150 COINS"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = if (canSpin) PanelWhite else TextSecondary
                )
            }
        }
    }
}

@Composable
private fun PrizePill(segment: SpinSegment, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = CharcoalBg,
        border = BorderStroke(1.dp, segment.color.copy(alpha = 0.65f))
    ) {
        Text(
            text = segment.label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = TextPrimary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.padding(vertical = 5.dp, horizontal = 3.dp)
        )
    }
}

@Composable
private fun MilestonesSection(
    uiState: GameUiState,
    onClaim: (MilestoneSpec) -> Unit
) {
    GameCatalog.milestones.forEach { spec ->
        val current = uiState.milestoneProgress(spec)
        val claimed = spec.id in uiState.claimedMilestones
        val claimable = uiState.isMilestoneClaimable(spec)
        val ratio = (current.toFloat() / spec.targetValue.toFloat()).coerceIn(0f, 1f)

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = CharcoalGlass,
            border = BorderStroke(1.dp, if (claimable) RacingAccent else CharcoalGlassBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.EmojiEvents,
                    contentDescription = null,
                    tint = if (claimable) RacingAccent else if (claimed) PositiveGreen else TextSecondary,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(spec.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text(
                        text = "${spec.description} (${minOf(current, spec.targetValue)}/${spec.targetValue})",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(CharcoalBg)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(ratio)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(if (claimed || claimable) PositiveGreen else RacingAccent)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))

                when {
                    claimed -> Text("CLAIMED", style = MaterialTheme.typography.labelMedium, color = PositiveGreen)
                    claimable -> {
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onClaim(spec) }
                                .testTag("claim_milestone_${spec.id}"),
                            shape = RoundedCornerShape(8.dp),
                            color = PanelWhite
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FacetedGemIcon(modifier = Modifier.size(15.dp), animateSparkle = false)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("+${spec.gemReward}", style = MaterialTheme.typography.labelLarge, color = TextOnWhite)
                            }
                        }
                    }
                    else -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FacetedGemIcon(modifier = Modifier.size(14.dp), animateSparkle = false)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("${spec.gemReward}", style = MaterialTheme.typography.labelMedium, color = TextMuted)
                        }
                    }
                }
            }
        }
    }
}
