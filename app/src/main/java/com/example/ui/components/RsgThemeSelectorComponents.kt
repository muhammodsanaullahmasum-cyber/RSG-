package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.LocalRsgTheme
import com.example.ui.theme.RsgAppTheme
import com.example.ui.theme.RsgBorderSubtle
import com.example.ui.theme.RsgEmeraldGlow
import com.example.ui.theme.RsgGoldPrimary
import com.example.ui.theme.RsgSurfaceCard
import com.example.ui.theme.RsgSurfaceElevated
import com.example.ui.theme.RsgTextMuted
import com.example.ui.theme.RsgTextPrimary
import com.example.ui.theme.RsgTextSecondary

@Composable
fun RsgThemeTile(
    theme: RsgAppTheme,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = theme.palette
    val activeBorderColor = palette.primary
    val shape = RoundedCornerShape(16.dp)

    Card(
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) RsgSurfaceElevated else RsgSurfaceCard
        ),
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) activeBorderColor else RsgBorderSubtle
        ),
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("theme_tile_${theme.id}")
            .shadow(
                elevation = if (isSelected) 10.dp else 2.dp,
                shape = shape,
                ambientColor = palette.primary,
                spotColor = palette.primary
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            // Theme Visual Swatch Preview Box
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(palette.previewGradient)
                    )
                    .border(
                        width = 1.5.dp,
                        color = if (theme.palette.isLightBackground) Color(0xFFCBD5E1) else palette.primary.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(14.dp)
                    )
            ) {
                if (theme == RsgAppTheme.RSG_LOGO) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_rsg_brand_logo),
                        contentDescription = "RSG Logo Theme",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                } else if (theme == RsgAppTheme.BLACK_VOID) {
                    RsgLogoEmblem(size = 36.dp)
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(palette.primary)
                        )
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(palette.secondary)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = theme.nameBn,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        ),
                        color = RsgTextPrimary
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = theme.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = RsgTextSecondary,
                    maxLines = 2
                )

                Spacer(modifier = Modifier.height(6.dp))

                // Mini Color Accent Palette Bubbles
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(palette.primary, palette.secondary, palette.bgDeep, palette.bgPrimary).forEach { c ->
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(0.5.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            if (isSelected) {
                Surface(
                    color = palette.primary.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, palette.primary),
                    modifier = Modifier.padding(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Active Theme",
                            tint = palette.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "সক্রিয়",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = palette.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RsgThemeSelectionCard(
    currentTheme: RsgAppTheme,
    onSelectTheme: (RsgAppTheme) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalRsgTheme.current

    Rsg3DCard(
        glowColor = theme.primary,
        cornerRadius = 22.dp,
        depthHeight = 4.dp,
        contentPadding = PaddingValues(16.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(theme.primary.copy(alpha = 0.2f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = "App Themes",
                            tint = theme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "থিম পারসোনালাইজেশন (App Themes)",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = RsgTextPrimary
                        )
                        Text(
                            text = "পছন্দের রঙে অ্যাপের আবহ পরিবর্তন করুন",
                            style = MaterialTheme.typography.labelSmall,
                            color = theme.primary
                        )
                    }
                }

                Surface(
                    color = theme.primary.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, theme.primary)
                ) {
                    Text(
                        text = currentTheme.nameEn,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = theme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = "যেকোনো ব্যবহারকারী নিজের পছন্দমতো থিম বেছে নিতে পারবেন। নির্বাচিত থিমটি আপনার ফোনে সংরক্ষিত থাকবে:",
                style = MaterialTheme.typography.bodySmall,
                color = RsgTextSecondary
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                RsgAppTheme.entries.forEach { appTheme ->
                    RsgThemeTile(
                        theme = appTheme,
                        isSelected = currentTheme == appTheme,
                        onClick = { onSelectTheme(appTheme) }
                    )
                }
            }
        }
    }
}

@Composable
fun RsgThemeSelectorDialog(
    currentTheme: RsgAppTheme,
    onSelectTheme: (RsgAppTheme) -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalRsgTheme.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = RsgSurfaceCard,
        titleContentColor = RsgTextPrimary,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Palette,
                        contentDescription = "Theme Selector",
                        tint = theme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "অ্যাপ থিম নির্বাচন",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = RsgTextPrimary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = RsgTextSecondary
                    )
                }
            }
        },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(440.dp)
            ) {
                item {
                    Text(
                        text = "আপনার পছন্দসই থিমে ট্যাপ করুন। অ্যাপের থিম তাৎক্ষণিকভাবে পরিবর্তিত হবে:",
                        style = MaterialTheme.typography.bodySmall,
                        color = RsgTextSecondary
                    )
                }

                items(RsgAppTheme.entries, key = { it.id }) { appTheme ->
                    RsgThemeTile(
                        theme = appTheme,
                        isSelected = currentTheme == appTheme,
                        onClick = {
                            onSelectTheme(appTheme)
                            onDismiss()
                        }
                    )
                }
            }
        },
        confirmButton = {
            Rsg3DButton(
                text = "বন্ধ করুন",
                accentColor = theme.primary,
                textColor = Color(0xFF080A10),
                onClick = onDismiss
            )
        }
    )
}
