package com.one94.aurapdf.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.one94.aurapdf.data.AuraSettings
import com.one94.aurapdf.security.BiometricLockGate
import com.one94.aurapdf.ui.components.AuraCard
import com.one94.aurapdf.ui.components.AuraFilterChip
import com.one94.aurapdf.ui.components.auraOutlinedButtonColors
import com.one94.aurapdf.ui.icons.AuraIcons
import com.one94.aurapdf.ui.theme.AuraColors
import uniffi.aurapdf_core.ReadingTheme

private const val SUPPORT_EMAIL = "One94community@gmail.com"

@Composable
fun SettingsScreen(
    settings: AuraSettings,
    onUpdateSettings: (AuraSettings) -> Unit,
    contentPadding: PaddingValues,
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    var biometricHint by remember { mutableStateOf<String?>(null) }
    var showLicenses by remember { mutableStateOf(false) }

    if (showLicenses) {
        AlertDialog(
            onDismissRequest = { showLicenses = false },
            containerColor = AuraColors.Surface,
            title = { Text("Open-Source Licenses", color = AuraColors.TextPrimary) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "AuraPDF (com.one94.aurapdf) uses open-source core libraries under permissive licenses:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AuraColors.TextSecondary,
                    )
                    Text(
                        "• PdfCraft Core Crates (cos, crypt, filters, geom, model, content, fonts, render, organize, create): MIT OR Apache-2.0",
                        style = MaterialTheme.typography.labelMedium,
                        color = AuraColors.TextSecondary,
                    )
                    Text(
                        "• hayro & hayro-interpret: Apache-2.0 OR MIT",
                        style = MaterialTheme.typography.labelMedium,
                        color = AuraColors.TextSecondary,
                    )
                    Text(
                        "• Foxit Standard-14 Substitute Fonts (Copyright 2014 PDFium Authors): BSD-3-Clause",
                        style = MaterialTheme.typography.labelMedium,
                        color = AuraColors.TextSecondary,
                    )
                    Text(
                        "• Adobe CMap Resources (Copyright 1990-2023 Adobe): BSD-3-Clause",
                        style = MaterialTheme.typography.labelMedium,
                        color = AuraColors.TextSecondary,
                    )
                    Text(
                        "• ICU4X Segmenter Data (Copyright 2020-2024 Unicode, Inc.): Unicode-3.0",
                        style = MaterialTheme.typography.labelMedium,
                        color = AuraColors.TextSecondary,
                    )
                    Text(
                        "• Noto Sans Bengali: SIL Open Font License 1.1",
                        style = MaterialTheme.typography.labelMedium,
                        color = AuraColors.TextSecondary,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showLicenses = false }) {
                    Text("Close", color = AuraColors.Primary)
                }
            },
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Adobe-style Top App Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(AuraColors.NavBarSurface)
                .statusBarsPadding(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                Text("Settings", style = MaterialTheme.typography.headlineMedium, color = AuraColors.TextPrimary)
                Text("Security, reader defaults & support", style = MaterialTheme.typography.bodyMedium, color = AuraColors.TextSecondary)
            }
            HorizontalDivider(color = AuraColors.Divider, thickness = 1.dp)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = contentPadding.calculateBottomPadding() + 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                SectionLabel("SECURITY & READING DEFAULTS")
            }

            item {
                AuraCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(AuraColors.PrimaryMuted),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(AuraIcons.Lock, null, tint = AuraColors.Primary, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.padding(end = 10.dp)) {
                                    Text("Biometric & PIN App Lock", style = MaterialTheme.typography.titleMedium, color = AuraColors.TextPrimary)
                                    Text("Protect app launch with fingerprint or PIN", style = MaterialTheme.typography.labelMedium, color = AuraColors.TextMuted)
                                }
                            }
                            Switch(
                                checked = settings.biometricLockEnabled,
                                onCheckedChange = { enable ->
                                    if (!enable) {
                                        biometricHint = null
                                        onUpdateSettings(settings.copy(biometricLockEnabled = false))
                                    } else if (!BiometricLockGate.canAuthenticate(context)) {
                                        biometricHint = "Set up a screen lock, PIN, or fingerprint in Android Settings first."
                                    } else if (activity != null) {
                                        BiometricLockGate.authenticate(
                                            activity = activity,
                                            title = "Enable App Lock",
                                            subtitle = "Confirm fingerprint or device PIN",
                                            onSuccess = {
                                                biometricHint = null
                                                onUpdateSettings(settings.copy(biometricLockEnabled = true))
                                            },
                                            onError = { err -> biometricHint = err },
                                        )
                                    }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = AuraColors.Background,
                                    checkedTrackColor = AuraColors.Primary,
                                    uncheckedThumbColor = AuraColors.TextSecondary,
                                    uncheckedTrackColor = AuraColors.SurfaceElevated,
                                    uncheckedBorderColor = AuraColors.BorderSubtle,
                                ),
                            )
                        }
                        if (!biometricHint.isNullOrBlank()) {
                            Text(biometricHint!!, color = AuraColors.Amber, style = MaterialTheme.typography.labelMedium)
                        }

                        HorizontalDivider(color = AuraColors.Divider, thickness = 1.dp)

                        Text("Default Reading Mode", style = MaterialTheme.typography.titleMedium, color = AuraColors.TextPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AuraFilterChip(
                                label = "Book Swipe",
                                selected = settings.isBookSwipeMode,
                                onClick = { onUpdateSettings(settings.copy(isBookSwipeMode = true)) },
                                leadingIcon = { Icon(AuraIcons.BookSwipe, null, modifier = Modifier.size(16.dp)) },
                            )
                            AuraFilterChip(
                                label = "Continuous Scroll",
                                selected = !settings.isBookSwipeMode,
                                onClick = { onUpdateSettings(settings.copy(isBookSwipeMode = false)) },
                                leadingIcon = { Icon(AuraIcons.VerticalScroll, null, modifier = Modifier.size(16.dp)) },
                            )
                        }

                        HorizontalDivider(color = AuraColors.Divider, thickness = 1.dp)

                        Text("Default Reading Theme", style = MaterialTheme.typography.titleMedium, color = AuraColors.TextPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AuraFilterChip(
                                label = "Dark",
                                selected = settings.readingTheme == ReadingTheme.PURE_DARK,
                                onClick = { onUpdateSettings(settings.copy(readingTheme = ReadingTheme.PURE_DARK)) },
                            )
                            AuraFilterChip(
                                label = "Sepia",
                                selected = settings.readingTheme == ReadingTheme.WARM_SEPIA,
                                onClick = { onUpdateSettings(settings.copy(readingTheme = ReadingTheme.WARM_SEPIA)) },
                            )
                            AuraFilterChip(
                                label = "Light",
                                selected = settings.readingTheme == ReadingTheme.LIGHT,
                                onClick = { onUpdateSettings(settings.copy(readingTheme = ReadingTheme.LIGHT)) },
                            )
                        }

                        HorizontalDivider(color = AuraColors.Divider, thickness = 1.dp)

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(AuraIcons.ShieldOffline, null, tint = AuraColors.Emerald, modifier = Modifier.size(17.dp))
                            Text("Zero Telemetry • SAF Storage • Atomic Save • AES-256", style = MaterialTheme.typography.labelMedium, color = AuraColors.Emerald)
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                SectionLabel("ABOUT AURAPDF")
            }

            item {
                AuraCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(AuraColors.PrimaryMuted),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(AuraIcons.Info, null, tint = AuraColors.Primary, modifier = Modifier.size(19.dp))
                            }
                            Column {
                                Text("AuraPDF v1.0.0", style = MaterialTheme.typography.titleMedium, color = AuraColors.TextPrimary)
                                Text("com.one94.aurapdf • Offline Rust PDF Engine", style = MaterialTheme.typography.labelMedium, color = AuraColors.TextMuted)
                            }
                        }
                        Text(
                            "AuraPDF is a lightweight, fast, and strictly offline mobile PDF reader and creator powered by an isolated Rust PDF core with zero internet permissions or telemetry.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AuraColors.TextSecondary,
                        )
                        OutlinedButton(
                            onClick = { showLicenses = true },
                            shape = RoundedCornerShape(10.dp),
                            colors = auraOutlinedButtonColors(),
                            border = BorderStroke(1.dp, AuraColors.BorderSubtle),
                        ) {
                            Icon(AuraIcons.OutlineList, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Open-Source Licenses")
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                SectionLabel("DEVELOPER & CREDITS")
            }

            item {
                AuraCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(AuraColors.IndigoBg),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(AuraIcons.CodeDev, null, tint = AuraColors.Indigo, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Designed & Developed by Abhijit Das", style = MaterialTheme.typography.titleMedium, color = AuraColors.TextPrimary)
                            Text("One94 • Mobile Rust & Android Architecture", style = MaterialTheme.typography.labelMedium, color = AuraColors.Indigo)
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                SectionLabel("CONTACT & SUPPORT")
            }

            item {
                AuraCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(AuraColors.PrimaryMuted),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(AuraIcons.Mail, null, tint = AuraColors.Primary, modifier = Modifier.size(19.dp))
                            }
                            Column {
                                Text("Contact Us", style = MaterialTheme.typography.titleMedium, color = AuraColors.TextPrimary)
                                Text(SUPPORT_EMAIL, style = MaterialTheme.typography.bodyMedium, color = AuraColors.Primary)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
                                        data = Uri.parse("mailto:$SUPPORT_EMAIL")
                                        putExtra(Intent.EXTRA_SUBJECT, "AuraPDF Support / Feedback")
                                    }
                                    runCatching { context.startActivity(emailIntent) }.onFailure {
                                        copyEmailToClipboard(context)
                                        Toast.makeText(context, "No email app found. Email copied.", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AuraColors.Primary,
                                    contentColor = AuraColors.Background,
                                ),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(AuraIcons.Mail, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Send Email")
                            }
                            OutlinedButton(
                                onClick = {
                                    copyEmailToClipboard(context)
                                    Toast.makeText(context, "Email copied: $SUPPORT_EMAIL", Toast.LENGTH_SHORT).show()
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = auraOutlinedButtonColors(),
                                border = BorderStroke(1.dp, AuraColors.BorderSubtle),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(AuraIcons.Copy, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Copy Email")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = AuraColors.TextMuted,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

private fun copyEmailToClipboard(context: Context) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText("AuraPDF Support Email", SUPPORT_EMAIL))
}
