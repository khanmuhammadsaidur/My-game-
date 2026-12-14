package com.example.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.auth.PlayerAccount
import com.example.data.CloudUserSave
import com.example.viewmodel.MergePromptState
import java.text.NumberFormat
import java.util.Locale

/**
 * Official Google-styled "Continue with Google" button featuring the 4-color Google G mark,
 * clean white surface, subtle border, and loading state.
 */
@Composable
fun OfficialGoogleSignInButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    label: String = "Continue with Google"
) {
    val shape = RoundedCornerShape(14.dp)
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(50.dp)
            .shadow(6.dp, shape, ambientColor = Color.Black.copy(alpha = 0.45f))
            .clip(shape)
            .clickable(
                enabled = !isLoading,
                interactionSource = interactionSource,
                indication = ripple(color = Color(0xFF1F1F1F)),
                onClick = onClick
            ),
        shape = shape,
        color = Color(0xFFFFFFFF),
        border = BorderStroke(1.dp, Color(0xFF747775).copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = Color(0xFF4285F4),
                    strokeWidth = 2.4.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Signing in...",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 15.sp
                    ),
                    color = Color(0xFF1F1F1F),
                    maxLines = 1
                )
            } else {
                GoogleGMark(modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    ),
                    color = Color(0xFF1F1F1F),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun GoogleGMark(modifier: Modifier = Modifier.size(20.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.21f
        val inset = stroke * 0.55f
        val arcTopLeft = Offset(inset, inset)
        val arcSize = Size(w - inset * 2f, h - inset * 2f)

        // Red top-left arc
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = 205f,
            sweepAngle = 115f,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        // Yellow bottom-left arc
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 135f,
            sweepAngle = 72f,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        // Green bottom arc
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 35f,
            sweepAngle = 102f,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        // Blue right-side arc
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -5f,
            sweepAngle = 44f,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        // Blue horizontal crossbar of the G
        val barPath = Path().apply {
            moveTo(w * 0.50f, h * 0.42f)
            lineTo(w * 0.94f, h * 0.42f)
            lineTo(w * 0.94f, h * 0.58f)
            lineTo(w * 0.50f, h * 0.58f)
            close()
        }
        drawPath(barPath, color = Color(0xFF4285F4))
    }
}

@Composable
fun PlayerAvatarCircle(
    account: PlayerAccount?,
    size: Dp = 28.dp,
    modifier: Modifier = Modifier
) {
    val borderColor = if (account != null) RacingAccent.copy(alpha = 0.85f) else CharcoalGlassBorder
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(CharcoalElevated)
            .border(1.2.dp, borderColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (account?.photoUrl != null) {
            val context = LocalContext.current
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(context)
                    .data(account.photoUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = "${account.displayName} profile photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape),
                loading = {
                    InitialAvatarFallback(name = account.displayName, size = size)
                },
                error = {
                    InitialAvatarFallback(name = account.displayName, size = size)
                }
            )
        } else if (account != null) {
            InitialAvatarFallback(name = account.displayName, size = size)
        } else {
            Icon(
                imageVector = Icons.Filled.Person,
                contentDescription = "Guest profile",
                tint = TextSecondary,
                modifier = Modifier.size(size * 0.62f)
            )
        }
    }
}

@Composable
private fun InitialAvatarFallback(name: String, size: Dp) {
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "D"
    Box(
        modifier = Modifier
            .size(size)
            .background(RacingAccent.copy(alpha = 0.24f)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = (size.value * 0.44f).sp
            ),
            color = RacingAccentLight
        )
    }
}

@Composable
fun MergeProgressDialog(
    mergeState: MergePromptState,
    onMergeConfirm: () -> Unit,
    onUseCloudOnly: () -> Unit
) {
    val numFmt = remember { NumberFormat.getNumberInstance(Locale.US) }

    AlertDialog(
        onDismissRequest = { /* User must pick Merge or Cloud Save */ },
        containerColor = CharcoalCard,
        icon = {
            Icon(
                imageVector = Icons.Filled.CloudDone,
                contentDescription = null,
                tint = RacingAccent,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = "Merge Guest Progress?",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "You have local progress on this device and an existing Google cloud save. How would you like to continue?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )

                SaveComparisonCard(
                    title = "THIS DEVICE (GUEST)",
                    save = mergeState.localSummary,
                    accent = TextSecondary,
                    numFmt = numFmt
                )

                SaveComparisonCard(
                    title = "GOOGLE CLOUD SAVE",
                    save = mergeState.cloudSummary,
                    accent = GemSky,
                    numFmt = numFmt
                )

                HorizontalDivider(color = CharcoalBorder)

                SaveComparisonCard(
                    title = "MERGED RESULT (RECOMMENDED)",
                    save = mergeState.mergedPreview,
                    accent = PositiveGreen,
                    numFmt = numFmt
                )
            }
        },
        confirmButton = {
            RacingPrimaryButton(
                onClick = onMergeConfirm,
                height = 46.dp,
                modifier = Modifier.testTag("merge_confirm_button")
            ) {
                Text(
                    text = "MERGE PROGRESS",
                    style = MaterialTheme.typography.labelLarge,
                    color = PanelWhite
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onUseCloudOnly,
                colors = ButtonDefaults.textButtonColors(contentColor = TextSecondary),
                modifier = Modifier.testTag("merge_cloud_only_button")
            ) {
                Text("USE CLOUD ONLY")
            }
        }
    )
}

@Composable
private fun SaveComparisonCard(
    title: String,
    save: CloudUserSave,
    accent: Color,
    numFmt: NumberFormat
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = CharcoalBg.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${numFmt.format(save.coins)} Coins • ${numFmt.format(save.gems)} Gems",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary
                )
                Text(
                    text = "${save.unlockedCarsCount} Cars • Best ${numFmt.format(save.bestScore)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
            }
        }
    }
}
