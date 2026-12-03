package com.example.ui.components

import android.content.Context
import android.net.Uri
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AppModule
import com.example.ui.theme.LocalRsgTheme
import com.example.ui.theme.RsgBgDeep
import com.example.ui.theme.RsgBgPrimary
import com.example.ui.theme.RsgCoralGlow
import com.example.ui.theme.RsgCyanGlow
import com.example.ui.theme.RsgEmeraldGlow
import com.example.ui.theme.RsgGoldDeep
import com.example.ui.theme.RsgGoldPrimary
import com.example.ui.theme.RsgGoldWarm
import com.example.ui.theme.RsgIndigoGlow
import com.example.ui.theme.RsgRoseGlow
import com.example.ui.theme.RsgSkyGlow
import com.example.ui.theme.RsgStaticColors
import com.example.ui.theme.RsgSurfaceCard
import com.example.ui.theme.RsgSurfaceElevated
import com.example.ui.theme.RsgTealGlow
import com.example.ui.theme.RsgTextMuted
import com.example.ui.theme.RsgTextPrimary
import com.example.data.RsgAvatarCodec
import com.example.ui.theme.RsgVioletGlow
import kotlin.math.cos
import kotlin.math.sin

fun moduleIcon(module: AppModule): ImageVector {
    return when (module) {
        AppModule.HOME -> Icons.Default.Dashboard
        AppModule.GROUP -> Icons.Default.Groups
        AppModule.FUND -> Icons.Default.Savings
        AppModule.INVESTMENT -> Icons.Default.TrendingUp
        AppModule.LIVESTOCK -> Icons.Default.Pets
        AppModule.RECEIPT -> Icons.Default.Receipt
        AppModule.DOCUMENT -> Icons.Default.Description
        AppModule.CASH -> Icons.Default.AccountBalanceWallet
        AppModule.EXPENSE -> Icons.Default.ReceiptLong
        AppModule.TRANSACTION -> Icons.Default.SwapHoriz
        AppModule.REPORTS -> Icons.Default.Assessment
        AppModule.NOTICE -> Icons.Default.Campaign
        AppModule.SECURITY -> Icons.Default.Security
        AppModule.SETTINGS -> Icons.Default.Settings
        AppModule.PROFILE -> Icons.Default.Person
        AppModule.PROFIT_DISTRIBUTION -> Icons.Default.Assessment
        AppModule.COMMUNICATION -> Icons.Default.Forum
    }
}

fun parseHexColor(hex: String, fallback: Color = RsgStaticColors.CyanGlow): Color {
    return try {
        val cleaned = hex.trim().removePrefix("#")
        val longVal = cleaned.toLong(16)
        if (cleaned.length == 6) {
            Color(longVal or 0xFF000000L)
        } else {
            Color(longVal)
        }
    } catch (_: Exception) {
        fallback
    }
}

fun copyUriToInternalStorage(context: Context, uri: Uri): String? {
    return RsgAvatarCodec.encodeUriToAvatarDataUri(context, uri)
}

@Composable
fun Rsg3DBubbleBackground(
    modifier: Modifier = Modifier,
    highIntensity: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val transition = rememberInfiniteTransition(label = "rsg_3d_bubbles")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bubble_phase"
    )

    val theme = LocalRsgTheme.current
    if (theme.isLogoWallpaper) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFFFFFFF),
                            Color(0xFFF6FBF8),
                            Color(0xFFEAF6EE)
                        )
                    )
                )
        ) {
            // Subtle curved deep-green & emerald waves matching RSG Logo Theme mockup
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                // Top-left deep green curved wave ribbon
                val topWaveOuter = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(w * 0.42f, 0f)
                    cubicTo(
                        w * 0.24f, h * 0.045f,
                        w * 0.09f, h * 0.12f,
                        0f, h * 0.23f
                    )
                    close()
                }
                drawPath(
                    path = topWaveOuter,
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF065E2B), Color(0xFF15803D))
                    )
                )

                val topWaveAccent = Path().apply {
                    moveTo(0f, h * 0.15f)
                    cubicTo(
                        w * 0.07f, h * 0.08f,
                        w * 0.20f, h * 0.03f,
                        w * 0.36f, 0f
                    )
                    lineTo(w * 0.26f, 0f)
                    cubicTo(
                        w * 0.13f, h * 0.03f,
                        w * 0.04f, h * 0.08f,
                        0f, h * 0.12f
                    )
                    close()
                }
                drawPath(
                    path = topWaveAccent,
                    color = Color(0xFF86EFAC).copy(alpha = 0.38f)
                )

                // Bottom deep forest-green sweeping wave + emerald/gold curve
                val bottomWaveMain = Path().apply {
                    moveTo(0f, h)
                    lineTo(0f, h * 0.945f)
                    cubicTo(
                        w * 0.28f, h * 0.99f,
                        w * 0.68f, h * 0.92f,
                        w, h * 0.875f
                    )
                    lineTo(w, h)
                    close()
                }
                drawPath(
                    path = bottomWaveMain,
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color(0xFF044D22), Color(0xFF066830), Color(0xFF16A34A))
                    )
                )

                val bottomWaveGlow = Path().apply {
                    moveTo(0f, h * 0.935f)
                    cubicTo(
                        w * 0.32f, h * 0.975f,
                        w * 0.68f, h * 0.905f,
                        w, h * 0.855f
                    )
                    lineTo(w, h * 0.885f)
                    cubicTo(
                        w * 0.68f, h * 0.93f,
                        w * 0.32f, h * 0.995f,
                        0f, h * 0.955f
                    )
                    close()
                }
                drawPath(
                    path = bottomWaveGlow,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xFF22C55E).copy(alpha = 0.45f),
                            Color(0xFFF5A623).copy(alpha = 0.55f),
                            Color(0xFF16A34A).copy(alpha = 0.5f)
                        )
                    )
                )
            }

            // Centered official RSG Logo (deep & solid) across background
            Image(
                painter = painterResource(id = R.drawable.ic_rsg_brand_logo_watermark),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                alpha = 1f,
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth(0.80f)
            )

            content()
        }
        return
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(RsgBgDeep, RsgBgPrimary, theme.bgGradientEnd)
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val alphaMultiplier = if (highIntensity) (if (theme.isLightBackground) 0.35f else 1f) else (if (theme.isLightBackground) 0.2f else 0.55f)

            data class BubbleSpec(
                val baseX: Float,
                val baseY: Float,
                val radius: Float,
                val color: Color,
                val speedX: Float,
                val speedY: Float
            )

            val bColors = theme.bubbleColors
            val bubbles = listOf(
                BubbleSpec(0.16f, 0.14f, w * 0.28f, bColors.getOrElse(0) { theme.primary }, 1f, 0.7f),
                BubbleSpec(0.86f, 0.20f, w * 0.25f, bColors.getOrElse(1) { theme.secondary }, -0.8f, 1.1f),
                BubbleSpec(0.22f, 0.52f, w * 0.22f, bColors.getOrElse(2) { theme.secondary }, 0.9f, -0.9f),
                BubbleSpec(0.82f, 0.66f, w * 0.26f, bColors.getOrElse(3) { theme.primary }, -1.1f, 0.6f),
                BubbleSpec(0.45f, 0.88f, w * 0.30f, bColors.getOrElse(4) { theme.primary }, 0.6f, -0.8f),
                BubbleSpec(0.55f, 0.32f, w * 0.16f, bColors.getOrElse(5) { theme.secondary }, -0.7f, -1.0f)
            )

            bubbles.forEach { b ->
                val cx = w * b.baseX + cos(phase * b.speedX) * (w * 0.045f)
                val cy = h * b.baseY + sin(phase * b.speedY) * (h * 0.03f)
                val center = Offset(cx, cy)

                // Soft outer ambient halo
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            b.color.copy(alpha = 0.24f * alphaMultiplier),
                            b.color.copy(alpha = 0.08f * alphaMultiplier),
                            Color.Transparent
                        ),
                        center = center,
                        radius = b.radius * 1.45f
                    ),
                    radius = b.radius * 1.45f,
                    center = center
                )

                // 3D sphere body with shaded rim
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            b.color.copy(alpha = 0.30f * alphaMultiplier),
                            b.color.copy(alpha = 0.12f * alphaMultiplier),
                            Color.Transparent
                        ),
                        center = Offset(cx - b.radius * 0.22f, cy - b.radius * 0.22f),
                        radius = b.radius
                    ),
                    radius = b.radius,
                    center = center
                )

                // 3D specular highlight on top-left of sphere
                if (highIntensity) {
                    val specCenter = Offset(cx - b.radius * 0.28f, cy - b.radius * 0.28f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.22f),
                                b.color.copy(alpha = 0.10f),
                                Color.Transparent
                            ),
                            center = specCenter,
                            radius = b.radius * 0.35f
                        ),
                        radius = b.radius * 0.35f,
                        center = specCenter
                    )
                }
            }
        }
        content()
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RsgLogoEmblem(
    size: Dp = 76.dp,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val clickModifier = if (onClick != null || onLongClick != null) {
        Modifier.combinedClickable(
            onClick = { onClick?.invoke() },
            onLongClick = { onLongClick?.invoke() }
        )
    } else {
        Modifier
    }

    val isLogoTheme = LocalRsgTheme.current.isLogoWallpaper
    val ringColors = if (isLogoTheme) {
        listOf(Color(0xFF066830), Color(0xFF16A34A), Color(0xFFF5A623), Color(0xFF066830))
    } else {
        listOf(RsgGoldPrimary, RsgGoldWarm, RsgGoldDeep, RsgGoldPrimary)
    }
    val logoResId = if (isLogoTheme) R.drawable.ic_rsg_brand_logo else R.drawable.ic_rsg_official_logo

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .shadow(
                elevation = if (isLogoTheme) 8.dp else 16.dp,
                shape = CircleShape,
                ambientColor = if (isLogoTheme) Color(0xFF066830) else RsgGoldPrimary,
                spotColor = if (isLogoTheme) Color(0xFF066830) else RsgGoldPrimary
            )
            .clip(CircleShape)
            .background(
                Brush.linearGradient(colors = ringColors)
            )
            .then(clickModifier)
            .padding(3.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(Color.White)
                .padding(3.dp)
        ) {
            Image(
                painter = painterResource(id = logoResId),
                contentDescription = "Rising Star Group RSG Logo",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        }
    }
}

@Composable
fun Rsg3DCard(
    modifier: Modifier = Modifier,
    glowColor: Color = RsgStaticColors.GoldPrimary,
    cornerRadius: Dp = 20.dp,
    depthHeight: Dp = 4.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val isLogoTheme = LocalRsgTheme.current.isLogoWallpaper
    val resolvedGlow = if (isLogoTheme) {
        when (glowColor) {
            RsgStaticColors.GoldPrimary -> RsgGoldPrimary
            RsgStaticColors.GoldWarm -> RsgGoldWarm
            RsgStaticColors.GoldDeep -> RsgGoldDeep
            RsgStaticColors.EmeraldGlow -> RsgEmeraldGlow
            RsgStaticColors.CyanGlow -> RsgCyanGlow
            RsgStaticColors.RoseGlow -> RsgRoseGlow
            RsgStaticColors.VioletGlow -> RsgVioletGlow
            RsgStaticColors.SkyGlow -> RsgSkyGlow
            RsgStaticColors.CoralGlow -> RsgCoralGlow
            RsgStaticColors.TealGlow -> RsgTealGlow
            RsgStaticColors.IndigoGlow -> RsgIndigoGlow
            else -> if (glowColor.luminance() > 0.35f) {
                Color(
                    red = glowColor.red * 0.48f,
                    green = glowColor.green * 0.48f,
                    blue = glowColor.blue * 0.48f,
                    alpha = 1f
                )
            } else {
                glowColor
            }
        }
    } else {
        glowColor
    }
    val outerBrush = if (isLogoTheme) {
        Brush.verticalGradient(
            colors = listOf(
                resolvedGlow.copy(alpha = 0.78f),
                resolvedGlow.copy(alpha = 0.58f),
                resolvedGlow.copy(alpha = 0.96f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                glowColor.copy(alpha = 0.55f),
                glowColor.copy(alpha = 0.25f),
                glowColor.copy(alpha = 0.65f)
            )
        )
    }
    val innerBrush = if (isLogoTheme) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xF7FFFFFF),
                lerp(Color(0xF6FFFFFF), resolvedGlow, 0.03f),
                lerp(Color(0xF5FFFFFF), resolvedGlow, 0.07f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                RsgSurfaceElevated,
                RsgSurfaceCard,
                Color(0xFF0D121F)
            )
        )
    }
    val borderBrush = if (isLogoTheme) {
        Brush.verticalGradient(
            colors = listOf(
                resolvedGlow.copy(alpha = 0.72f),
                resolvedGlow.copy(alpha = 0.85f),
                resolvedGlow.copy(alpha = 0.98f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.16f),
                glowColor.copy(alpha = 0.35f),
                Color.Transparent
            )
        )
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = if (isLogoTheme) 10.dp else 12.dp,
                shape = shape,
                ambientColor = if (isLogoTheme) resolvedGlow.copy(alpha = 0.48f) else glowColor.copy(alpha = 0.45f),
                spotColor = if (isLogoTheme) resolvedGlow.copy(alpha = 0.62f) else glowColor.copy(alpha = 0.55f)
            )
            .clip(shape)
            .background(outerBrush)
            .then(
                if (onClick != null) {
                    Modifier.clickable { onClick() }
                } else {
                    Modifier
                }
            )
            .padding(bottom = depthHeight, top = 1.dp, start = 1.dp, end = 1.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape((cornerRadius - 1.dp).coerceAtLeast(8.dp)))
                .background(innerBrush)
                .border(
                    width = if (isLogoTheme) 1.5.dp else 1.dp,
                    brush = borderBrush,
                    shape = RoundedCornerShape((cornerRadius - 1.dp).coerceAtLeast(8.dp))
                )
                .padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun Rsg3DButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accentColor: Color = RsgStaticColors.GoldPrimary,
    textColor: Color = Color(0xFF080A10),
    testTag: String? = null,
    enabled: Boolean = true
) {
    val isLogoTheme = LocalRsgTheme.current.isLogoWallpaper
    val resolvedAccent = if (isLogoTheme && accentColor == RsgStaticColors.GoldPrimary) RsgGoldPrimary else accentColor
    val shape = RoundedCornerShape(16.dp)
    val baseColor = if (enabled) resolvedAccent else RsgTextMuted.copy(alpha = 0.4f)
    val effectiveTextColor = if (isLogoTheme && baseColor.luminance() < 0.45f && textColor.luminance() < 0.45f) {
        Color.White
    } else {
        textColor
    }
    val darkerLip = Color(
        red = (baseColor.red * 0.55f).coerceIn(0f, 1f),
        green = (baseColor.green * 0.55f).coerceIn(0f, 1f),
        blue = (baseColor.blue * 0.55f).coerceIn(0f, 1f),
        alpha = 1f
    )

    Box(
        propagateMinConstraints = true,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .shadow(
                elevation = if (enabled) 8.dp else 2.dp,
                shape = shape,
                ambientColor = baseColor,
                spotColor = baseColor
            )
            .clip(shape)
            .background(darkerLip)
            .clickable(enabled = enabled) { onClick() }
            .padding(bottom = 3.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .clip(RoundedCornerShape(15.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.25f),
                            Color.Transparent
                        )
                    )
                )
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            baseColor,
                            baseColor.copy(alpha = 0.88f),
                            baseColor
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.55f),
                            Color.Transparent
                        )
                    ),
                    shape = RoundedCornerShape(15.dp)
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = text,
                    tint = effectiveTextColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.3.sp
                ),
                color = effectiveTextColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun RsgSidebar3DButton(
    title: String,
    subtitle: String,
    icon: ImageVector,
    glowColor: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    val bottomLipColor = if (isSelected) {
        glowColor.copy(alpha = 0.85f)
    } else {
        glowColor.copy(alpha = 0.35f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag(testTag)
            .shadow(
                elevation = if (isSelected) 12.dp else 5.dp,
                shape = shape,
                ambientColor = glowColor.copy(alpha = if (isSelected) 0.7f else 0.3f),
                spotColor = glowColor.copy(alpha = if (isSelected) 0.8f else 0.35f)
            )
            .clip(shape)
            .background(bottomLipColor)
            .clickable { onClick() }
            .padding(bottom = 3.5.dp, top = 1.dp, start = 1.dp, end = 1.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(15.dp))
                .background(
                    Brush.horizontalGradient(
                        colors = if (isSelected) {
                            listOf(
                                glowColor.copy(alpha = 0.28f),
                                RsgSurfaceElevated,
                                RsgSurfaceCard
                            )
                        } else {
                            listOf(
                                RsgSurfaceElevated,
                                RsgSurfaceCard
                            )
                        }
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            glowColor.copy(alpha = if (isSelected) 0.9f else 0.4f),
                            Color.White.copy(alpha = 0.12f)
                        )
                    ),
                    shape = RoundedCornerShape(15.dp)
                )
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            // 3D glowing icon cube
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                glowColor.copy(alpha = 0.32f),
                                glowColor.copy(alpha = 0.12f)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = glowColor.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(12.dp)
                    )
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (LocalRsgTheme.current.isLogoWallpaper && glowColor.luminance() > 0.35f) {
                        Color(
                            red = glowColor.red * 0.48f,
                            green = glowColor.green * 0.48f,
                            blue = glowColor.blue * 0.48f,
                            alpha = 1f
                        )
                    } else {
                        glowColor
                    },
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (isSelected) RsgGoldPrimary else RsgTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = RsgTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isSelected) {
                Box(
                    modifier = Modifier
                        .width(6.dp)
                        .height(24.dp)
                        .clip(CircleShape)
                        .background(glowColor)
                )
            }
        }
    }
}

@Composable
fun RsgAvatar(
    name: String,
    avatarColorHex: String,
    photoPath: String?,
    size: Dp = 48.dp,
    borderColor: Color = RsgStaticColors.GoldPrimary,
    modifier: Modifier = Modifier
) {
    val accent = remember(avatarColorHex) { parseHexColor(avatarColorHex) }
    val bitmap = remember(photoPath) {
        RsgAvatarCodec.decodeAvatarBitmap(photoPath)?.asImageBitmap()
    }
    val initials = remember(name) {
        name.trim()
            .split("\\s+".toRegex())
            .filter { it.isNotEmpty() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifEmpty { "RS" }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .shadow(8.dp, CircleShape, ambientColor = accent, spotColor = accent)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.85f),
                        accent.copy(alpha = 0.35f),
                        Color(0xFF0E1322)
                    )
                )
            )
            .border(BorderStroke(2.dp, borderColor), CircleShape)
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "$name profile photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        } else {
            Text(
                text = initials,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = (size.value * 0.36f).sp
                ),
                color = Color.White
            )
        }
    }
}

@Composable
fun RoleBadgePill(
    roleName: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val displayColor = if (LocalRsgTheme.current.isLogoWallpaper && color.luminance() > 0.35f) {
        Color(
            red = color.red * 0.46f,
            green = color.green * 0.46f,
            blue = color.blue * 0.46f,
            alpha = 1f
        )
    } else {
        color
    }
    Surface(
        color = displayColor.copy(alpha = 0.16f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, displayColor.copy(alpha = 0.65f)),
        modifier = modifier
    ) {
        Text(
            text = roleName,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp
            ),
            color = displayColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
