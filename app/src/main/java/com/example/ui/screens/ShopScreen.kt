package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameUiState
import com.example.model.GemPack
import com.example.shop.PurchaseOutcome
import com.example.ui.theme.CharcoalBg
import com.example.ui.theme.CharcoalBorder
import com.example.ui.theme.CharcoalCard
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalGlass
import com.example.ui.theme.CharcoalGlassBorder
import com.example.ui.theme.CoinAmber
import com.example.ui.theme.CoinStackGraphic
import com.example.ui.theme.Exo2ItalicFontFamily
import com.example.ui.theme.FacetedGemIcon
import com.example.ui.theme.FullBleedPhotoBackdrop
import com.example.ui.theme.GemSky
import com.example.ui.theme.GemStackGraphic
import com.example.ui.theme.GoldCoinIcon
import com.example.ui.theme.PanelWhite
import com.example.ui.theme.PositiveGreen
import com.example.ui.theme.RacingAccent
import com.example.ui.theme.RacingPrimaryButton
import com.example.ui.theme.RacingTopBar
import com.example.ui.theme.RewardsLineIcon
import com.example.ui.theme.TextMutedOnWhite
import com.example.ui.theme.TextOnWhite
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WhitePanelCard
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.util.Locale

@Composable
fun ShopScreen(
    uiState: GameUiState,
    gemPacks: List<GemPack>,
    onBuyGemPack: (String, (PurchaseOutcome) -> Unit) -> Unit,
    onExchangeGemsForCoins: (Int, Int) -> Unit,
    onOpenRewards: () -> Unit,
    onBack: () -> Unit
) {
    var pendingPack by remember { mutableStateOf<GemPack?>(null) }
    var purchaseSuccess by remember { mutableStateOf<PurchaseOutcome.Success?>(null) }
    val numberFormat = remember { NumberFormat.getNumberInstance(Locale.US) }

    LaunchedEffect(purchaseSuccess) {
        if (purchaseSuccess != null) {
            delay(2200L)
            purchaseSuccess = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CharcoalBg)
    ) {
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
                title = "GEM SHOP",
                coins = uiState.coins,
                gems = uiState.gems,
                onBack = onBack
            )

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 156.dp),
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 820.dp)
                    .align(Alignment.CenterHorizontally)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    WhitePanelCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Verified,
                                contentDescription = null,
                                tint = RacingAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "TEST STORE: Mock purchases grant Gems locally with zero real payment.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextOnWhite
                            )
                        }
                    }
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("GEM PACKS", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                        Text("80 Gems = $1.00", style = MaterialTheme.typography.labelSmall, color = GemSky)
                    }
                }

                items(
                    items = gemPacks,
                    key = { it.id }
                ) { pack ->
                    GemPackGridCard(
                        pack = pack,
                        formattedGems = numberFormat.format(pack.gems),
                        onBuyClick = { pendingPack = pack }
                    )
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = "COIN EXCHANGE",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CoinExchangeCard(
                            coins = 1000,
                            gemCost = 25,
                            enabled = uiState.gems >= 25,
                            onClick = { onExchangeGemsForCoins(25, 1000) },
                            modifier = Modifier.weight(1f)
                        )
                        CoinExchangeCard(
                            coins = 3500,
                            gemCost = 75,
                            enabled = uiState.gems >= 75,
                            onClick = { onExchangeGemsForCoins(75, 3500) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    WhitePanelCard(
                        onClick = onOpenRewards,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 12.dp)
                            .testTag("shop_open_rewards")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(RacingAccent.copy(alpha = 0.12f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    RewardsLineIcon(tint = RacingAccent, modifier = Modifier.size(22.dp))
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text("EARN FREE GEMS", style = MaterialTheme.typography.titleLarge, color = TextOnWhite)
                                    Text("Daily Calendar, Spin Wheel & Milestones", style = MaterialTheme.typography.bodyMedium, color = TextMutedOnWhite)
                                }
                            }
                            Text("OPEN", style = MaterialTheme.typography.labelLarge, color = RacingAccent)
                        }
                    }
                }
            }
        }

        // Purchase Confirmation Dialog
        pendingPack?.let { pack ->
            val formattedGems = numberFormat.format(pack.gems)
            AlertDialog(
                onDismissRequest = { pendingPack = null },
                containerColor = CharcoalCard,
                icon = {
                    FacetedGemIcon(modifier = Modifier.size(34.dp))
                },
                title = {
                    Text(
                        text = "Buy $formattedGems gems for ${pack.displayPrice}?",
                        color = TextPrimary,
                        textAlign = TextAlign.Center
                    )
                },
                text = {
                    Text(
                        text = "Product ID: ${pack.id}\nThis is a local test purchase. No real charge will be made.",
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val selectedId = pack.id
                            pendingPack = null
                            onBuyGemPack(selectedId) { outcome ->
                                if (outcome is PurchaseOutcome.Success) {
                                    purchaseSuccess = outcome
                                }
                            }
                        },
                        modifier = Modifier.testTag("confirm_buy_gems_button"),
                        colors = ButtonDefaults.textButtonColors(contentColor = RacingAccent)
                    ) {
                        Text("CONFIRM BUY")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { pendingPack = null },
                        modifier = Modifier.testTag("cancel_buy_gems_button"),
                        colors = ButtonDefaults.textButtonColors(contentColor = PanelWhite)
                    ) {
                        Text("CANCEL")
                    }
                }
            )
        }

        // Purchase Success Animation Overlay
        AnimatedVisibility(
            visible = purchaseSuccess != null,
            enter = fadeIn() + scaleIn(
                initialScale = 0.85f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
            ),
            exit = fadeOut() + scaleOut(targetScale = 0.92f)
        ) {
            purchaseSuccess?.let { success ->
                PurchaseSuccessOverlay(
                    gemsAdded = numberFormat.format(success.pack.gems),
                    newBalance = numberFormat.format(success.newGemBalance),
                    priceDisplay = success.pack.displayPrice,
                    onDismiss = { purchaseSuccess = null }
                )
            }
        }
    }
}

@Composable
private fun GemPackGridCard(
    pack: GemPack,
    formattedGems: String,
    onBuyClick: () -> Unit
) {
    val isFeatured = pack.bonusTag != null
    val isBestValue = pack.bonusTag == "Best Value"
    val borderColor = when {
        isBestValue -> CoinAmber
        isFeatured -> RacingAccent
        else -> CharcoalGlassBorder
    }
    val shape = RoundedCornerShape(16.dp)

    Surface(
        shape = shape,
        color = CharcoalGlass,
        border = BorderStroke(if (isFeatured) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .shadow(8.dp, shape, ambientColor = Color.Black.copy(alpha = 0.5f))
            .testTag("gem_pack_${pack.id}")
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Subtle top spotlight tint behind crystal stack
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(106.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                (if (isBestValue) CoinAmber else GemSky).copy(alpha = if (isFeatured) 0.14f else 0.08f),
                                Color.Transparent
                            )
                        )
                    )
            )

            // Ribbon banner for Popular / Best Value
            pack.bonusTag?.let { ribbonText ->
                val ribbonColor = if (isBestValue) CoinAmber else RacingAccent
                val ribbonTextColor = if (isBestValue) TextOnWhite else PanelWhite
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(24.dp)
                    ) {
                        val ribbonPath = Path().apply {
                            moveTo(0f, 0f)
                            lineTo(size.width, 0f)
                            lineTo(size.width, size.height * 0.78f)
                            lineTo(size.width * 0.5f, size.height)
                            lineTo(0f, size.height * 0.78f)
                            close()
                        }
                        drawPath(ribbonPath, color = ribbonColor)
                    }
                    Text(
                        text = ribbonText.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 10.sp,
                            letterSpacing = 0.8.sp
                        ),
                        color = ribbonTextColor,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 3.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 28.dp, start = 12.dp, end = 12.dp, bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Larger Gem Stack Graphic growing with pack size
                GemStackGraphic(
                    packGems = pack.gems,
                    modifier = Modifier.size(84.dp)
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    FacetedGemIcon(modifier = Modifier.size(16.dp), animateSparkle = false)
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = formattedGems,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = Exo2ItalicFontFamily,
                            fontStyle = FontStyle.Italic,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 21.sp
                        ),
                        color = TextPrimary
                    )
                }
                Text(
                    text = "GEMS",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                    color = TextSecondary
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Strong Price Action Button
                RacingPrimaryButton(
                    onClick = onBuyClick,
                    height = 48.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("buy_${pack.id}_button")
                ) {
                    Text(
                        text = pack.displayPrice,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp
                        ),
                        color = PanelWhite
                    )
                }
            }
        }
    }
}

@Composable
private fun PurchaseSuccessOverlay(
    gemsAdded: String,
    newBalance: String,
    priceDisplay: String,
    onDismiss: () -> Unit
) {
    val iconScale = remember { Animatable(0.4f) }
    LaunchedEffect(gemsAdded) {
        iconScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CharcoalBg.copy(alpha = 0.74f))
            .clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = CharcoalCard,
            border = BorderStroke(1.5.dp, PositiveGreen),
            modifier = Modifier
                .widthIn(max = 320.dp)
                .padding(24.dp)
                .testTag("purchase_success_overlay")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .scale(iconScale.value)
                        .clip(CircleShape)
                        .background(PositiveGreen.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Purchase successful",
                        tint = PositiveGreen,
                        modifier = Modifier.size(40.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "PURCHASE COMPLETE",
                    style = MaterialTheme.typography.labelLarge,
                    color = PositiveGreen
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    FacetedGemIcon(modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "+$gemsAdded Gems",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Mock receipt ($priceDisplay) • Balance: $newBalance",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun CoinExchangeCard(
    coins: Int,
    gemCost: Int,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = CharcoalGlass,
        border = BorderStroke(1.dp, CharcoalGlassBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CoinStackGraphic(coinAmount = coins, modifier = Modifier.size(64.dp))
            Spacer(modifier = Modifier.height(4.dp))
            Text("$coins COINS", style = MaterialTheme.typography.titleLarge.copy(fontSize = 15.sp), color = TextPrimary)
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (enabled) PanelWhite else CharcoalBg,
                border = BorderStroke(1.dp, if (enabled) PanelWhite else CharcoalBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FacetedGemIcon(modifier = Modifier.size(15.dp), animateSparkle = false)
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "$gemCost",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (enabled) TextOnWhite else TextSecondary
                    )
                }
            }
        }
    }
}
