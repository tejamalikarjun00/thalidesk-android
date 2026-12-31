package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.BannerMessage
import com.example.ui.theme.AlertContainer
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.VerifiedContainer
import com.example.ui.theme.VerifiedEmerald
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer

fun drawableForImageKey(imageKey: String): Int = when (imageKey.lowercase()) {
    "dosa" -> R.drawable.img_masala_dosa
    "biryani" -> R.drawable.img_biryani
    "coffee" -> R.drawable.img_filter_coffee
    "thali" -> R.drawable.img_hero_thali
    else -> R.drawable.img_hero_thali
}

@Composable
fun BrandRasterImage(
    resId: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    shape: Shape = RoundedCornerShape(0.dp),
) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(resId) else null
    AsyncImage(
        model = resId,
        contentDescription = contentDescription,
        placeholder = previewPainter,
        error = previewPainter,
        contentScale = contentScale,
        modifier = modifier.clip(shape),
    )
}

@Composable
fun VegIndicator(isVeg: Boolean, modifier: Modifier = Modifier) {
    val color = if (isVeg) VerifiedEmerald else AlertCrimson
    Box(
        modifier = modifier
            .size(16.dp)
            .border(1.5.dp, color, RoundedCornerShape(3.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .background(color, CircleShape)
        )
    }
}

@Composable
fun RiskBadge(riskScore: Int, modifier: Modifier = Modifier) {
    val (bg, fg, label, icon) = when {
        riskScore >= 50 -> Quad(AlertContainer, AlertCrimson, "Risk $riskScore · High", Icons.Default.Warning)
        riskScore >= 25 -> Quad(WarningContainer, WarningAmber, "Risk $riskScore · Check", Icons.Default.Security)
        else -> Quad(VerifiedContainer, VerifiedEmerald, "Risk $riskScore · Safe", Icons.Default.CheckCircle)
    }
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(50),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(13.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFont,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = fg,
            )
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun AiPlaceholderNotice(
    text: String,
    modifier: Modifier = Modifier,
) {
    val isLive = text.contains("Live Gemini", ignoreCase = true)
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = if (isLive) VerifiedContainer.copy(alpha = 0.72f) else MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            1.dp,
            if (isLive) VerifiedEmerald.copy(alpha = 0.35f) else MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = "AI status notice",
                tint = if (isLive) VerifiedEmerald else MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = if (isLive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onTertiaryContainer,
            )
        }
    }
}

@Composable
fun TopAlertBanner(
    banner: BannerMessage?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = banner != null,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
        modifier = modifier,
    ) {
        banner?.let { msg ->
            val bg = if (msg.isAlert) AlertCrimson else MaterialTheme.colorScheme.primary
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("top_alert_banner"),
                color = bg,
                shape = RoundedCornerShape(16.dp),
                shadowElevation = 6.dp,
            ) {
                Row(
                    modifier = Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (msg.isAlert) Icons.Default.Warning else Icons.Default.NotificationsActive,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = msg.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                        )
                        Text(
                            text = msg.body,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f),
                            maxLines = 2,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss notification",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DeterministicQrCode(
    seedText: String,
    modifier: Modifier = Modifier,
    sizeDp: Dp = 120.dp,
    moduleColor: Color = Color(0xFF1A3C2C),
    backgroundColor: Color = Color.White,
) {
    val gridSize = 15
    Canvas(
        modifier = modifier
            .size(sizeDp)
            .clip(RoundedCornerShape(12.dp))
            .background(backgroundColor)
            .padding(8.dp)
    ) {
        val cell = size.width / gridSize.toFloat()
        val seedHash = seedText.hashCode()

        fun drawFinder(col: Int, row: Int) {
            drawRect(
                color = moduleColor,
                topLeft = Offset(col * cell, row * cell),
                size = Size(cell * 5, cell * 5),
            )
            drawRect(
                color = backgroundColor,
                topLeft = Offset((col + 1) * cell, (row + 1) * cell),
                size = Size(cell * 3, cell * 3),
            )
            drawRect(
                color = moduleColor,
                topLeft = Offset((col + 2) * cell, (row + 2) * cell),
                size = Size(cell, cell),
            )
        }

        drawFinder(0, 0)
        drawFinder(gridSize - 5, 0)
        drawFinder(0, gridSize - 5)

        for (r in 0 until gridSize) {
            for (c in 0 until gridSize) {
                val inTopLeft = r < 6 && c < 6
                val inTopRight = r < 6 && c >= gridSize - 6
                val inBottomLeft = r >= gridSize - 6 && c < 6
                if (inTopLeft || inTopRight || inBottomLeft) continue
                val bit = ((seedHash xor (r * 31 + c * 17)) * 2654435761L).toInt()
                if ((bit and 1) == 0 || (r + c) % 4 == 0 && (seedHash + r) % 2 == 0) {
                    drawRect(
                        color = moduleColor,
                        topLeft = Offset(c * cell + 0.5f, r * cell + 0.5f),
                        size = Size(cell - 1f, cell - 1f),
                    )
                }
            }
        }
    }
}
