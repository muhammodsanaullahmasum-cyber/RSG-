package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.RsgBiometricManager
import com.example.data.RsgBiometricStatus
import com.example.ui.components.RoleBadgePill
import com.example.ui.components.Rsg3DBubbleBackground
import com.example.ui.components.Rsg3DButton
import com.example.ui.components.Rsg3DCard
import com.example.ui.components.RsgAvatar
import com.example.ui.components.RsgLogoEmblem
import com.example.ui.theme.LocalRsgTheme
import com.example.ui.theme.RsgBorderSubtle
import com.example.ui.theme.RsgCyanGlow
import com.example.ui.theme.RsgGoldPrimary
import com.example.ui.theme.RsgRoseGlow
import com.example.ui.theme.RsgSurfaceElevated
import com.example.ui.theme.RsgTextMuted
import com.example.ui.theme.RsgTextPrimary
import com.example.ui.theme.RsgTextSecondary
import com.example.viewmodel.RsgUiState

@Composable
fun AppEntryLockScreen(
    uiState: RsgUiState,
    onUnlock: (String) -> Unit,
    onUnlockWithFingerprint: () -> Unit = {},
    onFingerprintError: (String) -> Unit = {},
    onSwitchAccount: () -> Unit
) {
    val user = uiState.currentUser ?: return
    val context = LocalContext.current
    var entryPassword by rememberSaveable { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }

    val biometricAvailable = remember(context) {
        RsgBiometricManager.checkBiometricAvailability(context) == RsgBiometricStatus.AVAILABLE
    }
    val canUseFingerprint = uiState.isFingerprintLockEnabled && biometricAvailable

    val triggerFingerprint: () -> Unit = {
        RsgBiometricManager.showFingerprintPrompt(
            context = context,
            title = "RSG ফিঙ্গারপ্রিন্ট আনলক",
            subtitle = "${user.name} (${user.memberId})-এর একাউন্টে প্রবেশ করতে সেন্সরে আঙুল দিন",
            negativeButtonText = "পাসওয়ার্ড ব্যবহার করুন",
            onSucceeded = onUnlockWithFingerprint,
            onErrorOrCancelled = { errorMsg ->
                if (!errorMsg.isNullOrBlank()) {
                    onFingerprintError("ফিঙ্গারপ্রিন্ট ব্যর্থ হয়েছে: $errorMsg। অনুগ্রহ করে পাসওয়ার্ড দিন।")
                }
            }
        )
    }

    LaunchedEffect(user.memberId, uiState.isAppEntryUnlocked, canUseFingerprint) {
        if (canUseFingerprint && !uiState.isAppEntryUnlocked) {
            triggerFingerprint()
        }
    }

    Rsg3DBubbleBackground(highIntensity = uiState.settings.highGlowMode) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.widthIn(max = 460.dp)
            ) {
                RsgLogoEmblem(size = 76.dp)

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "RSG APP ENTRY LOCK",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = RsgGoldPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (canUseFingerprint) {
                        "ফিঙ্গারপ্রিন্ট অথবা আপনার অ্যাপ এন্ট্রি পাসওয়ার্ড দিয়ে প্রবেশ করুন"
                    } else {
                        "অ্যাপসে প্রবেশের পূর্বে আপনার নিরাপত্তা পাসওয়ার্ড দিন"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = RsgTextSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(20.dp))

                Rsg3DCard(
                    glowColor = LocalRsgTheme.current.primary,
                    cornerRadius = 24.dp,
                    depthHeight = 5.dp,
                    contentPadding = PaddingValues(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        RsgAvatar(
                            name = user.name,
                            avatarColorHex = user.avatarColorHex,
                            photoPath = user.photoPath,
                            size = 68.dp,
                            borderColor = user.userRole.badgeColor
                        )

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = user.name,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = RsgTextPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RoleBadgePill(
                                    roleName = user.userRole.displayName,
                                    color = user.userRole.badgeColor
                                )
                                Text(
                                    text = user.memberId,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = RsgGoldPrimary
                                )
                            }
                        }

                        Surface(
                            color = RsgSurfaceElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, RsgGoldPrimary.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = if (canUseFingerprint) Icons.Default.Fingerprint else Icons.Default.Shield,
                                    contentDescription = "Protected Account",
                                    tint = RsgGoldPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (canUseFingerprint) {
                                        "ফিঙ্গারপ্রিন্ট ও পাসওয়ার্ড লক চালু রয়েছে। ফিঙ্গারপ্রিন্ট কাজ না করলে পাসওয়ার্ড দিন।"
                                    } else {
                                        "আপনার একাউন্টে অতিরিক্ত অ্যাপ-এন্ট্রি লক চালু রয়েছে।"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = RsgTextSecondary
                                )
                            }
                        }

                        OutlinedTextField(
                            value = entryPassword,
                            onValueChange = { entryPassword = it },
                            label = { Text("অ্যাপ এন্ট্রি পাসওয়ার্ড (App Entry Password)") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "App Entry Password",
                                    tint = RsgGoldPrimary
                                )
                            },
                            trailingIcon = {
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(
                                        imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = if (showPassword) "Hide Password" else "Show Password",
                                        tint = RsgTextSecondary
                                    )
                                }
                            },
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (entryPassword.isNotBlank()) {
                                        onUnlock(entryPassword)
                                    }
                                }
                            ),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = RsgGoldPrimary,
                                unfocusedBorderColor = RsgBorderSubtle,
                                focusedTextColor = RsgTextPrimary,
                                unfocusedTextColor = RsgTextPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("app_entry_password_input")
                        )

                        if (!uiState.appEntryError.isNullOrBlank()) {
                            Surface(
                                color = RsgRoseGlow.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, RsgRoseGlow.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = uiState.appEntryError,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                    color = RsgRoseGlow,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }

                        Rsg3DButton(
                            text = "পাসওয়ার্ড দিয়ে আনলক করুন",
                            icon = Icons.Default.LockOpen,
                            accentColor = RsgGoldPrimary,
                            textColor = Color(0xFF0A0B0E),
                            enabled = entryPassword.isNotBlank(),
                            testTag = "app_entry_unlock_button",
                            onClick = { onUnlock(entryPassword) },
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (canUseFingerprint) {
                            OutlinedButton(
                                onClick = { triggerFingerprint() },
                                border = BorderStroke(1.dp, RsgCyanGlow.copy(alpha = 0.7f)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("app_entry_fingerprint_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Fingerprint,
                                    contentDescription = "Unlock with Fingerprint",
                                    tint = RsgCyanGlow,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "ফিঙ্গারপ্রিন্ট দিয়ে আনলক করুন",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = RsgCyanGlow,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                            }
                        }

                        TextButton(
                            onClick = onSwitchAccount,
                            modifier = Modifier.testTag("app_entry_switch_account_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Switch Account",
                                tint = RsgTextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "অন্য একাউন্টে লগইন / Switch Account",
                                style = MaterialTheme.typography.labelMedium,
                                color = RsgTextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
