package com.one94.aurapdf.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.one94.aurapdf.ui.icons.AuraIcons
import com.one94.aurapdf.ui.theme.AuraColors

@Composable
fun AuraAmbientBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AuraColors.Background),
    ) {
        CompositionLocalProvider(LocalContentColor provides AuraColors.TextPrimary) {
            content()
        }
    }
}

@Composable
fun AuraCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    elevated: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val bg = if (elevated) AuraColors.SurfaceElevated else AuraColors.Surface
    Box(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, AuraColors.BorderSubtle, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        CompositionLocalProvider(LocalContentColor provides AuraColors.TextPrimary) {
            content()
        }
    }
}

@Composable
fun auraTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = AuraColors.Primary,
    unfocusedBorderColor = AuraColors.BorderSubtle,
    focusedLabelColor = AuraColors.Primary,
    unfocusedLabelColor = AuraColors.TextSecondary,
    focusedTextColor = AuraColors.TextPrimary,
    unfocusedTextColor = AuraColors.TextPrimary,
    cursorColor = AuraColors.Primary,
    focusedContainerColor = AuraColors.Background,
    unfocusedContainerColor = AuraColors.Background,
)

@Composable
fun AuraFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = leadingIcon,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) AuraColors.Primary else AuraColors.BorderSubtle,
        ),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = AuraColors.SurfaceElevated,
            labelColor = AuraColors.TextPrimary,
            iconColor = AuraColors.TextSecondary,
            selectedContainerColor = AuraColors.Primary,
            selectedLabelColor = AuraColors.Background,
            selectedLeadingIconColor = AuraColors.Background,
        ),
    )
}

@Composable
fun auraOutlinedButtonColors() = ButtonDefaults.outlinedButtonColors(
    containerColor = AuraColors.SurfaceElevated,
    contentColor = AuraColors.TextPrimary,
)

@Composable
fun PasswordPromptDialog(
    title: String,
    subtitle: String,
    errorText: String? = null,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AuraColors.Surface,
        title = { Text(title, color = AuraColors.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = AuraColors.TextSecondary)
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("PDF Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = auraTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!errorText.isNullOrBlank()) {
                    Text(errorText, color = AuraColors.Error, style = MaterialTheme.typography.labelMedium)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(password) },
                enabled = password.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AuraColors.Primary,
                    contentColor = AuraColors.Background,
                ),
            ) {
                Text("Unlock")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = AuraColors.TextSecondary)
            }
        },
    )
}

@Composable
fun AesEncryptionToggleSection(
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
) {
    AuraCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp, elevated = true) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = AuraIcons.Lock,
                        contentDescription = null,
                        tint = AuraColors.Emerald,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            "AES-256 Password Protection",
                            style = MaterialTheme.typography.titleMedium,
                            color = AuraColors.TextPrimary,
                        )
                        Text(
                            "Encrypt output PDF before saving",
                            style = MaterialTheme.typography.labelMedium,
                            color = AuraColors.TextMuted,
                        )
                    }
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = onEnabledChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = AuraColors.Background,
                        checkedTrackColor = AuraColors.Primary,
                        uncheckedThumbColor = AuraColors.TextSecondary,
                        uncheckedTrackColor = AuraColors.Surface,
                        uncheckedBorderColor = AuraColors.BorderSubtle,
                    ),
                )
            }
            if (enabled) {
                OutlinedTextField(
                    value = password,
                    onValueChange = onPasswordChange,
                    label = { Text("Encryption Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = auraTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
