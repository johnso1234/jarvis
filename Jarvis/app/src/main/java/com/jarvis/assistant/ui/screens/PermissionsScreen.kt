package com.jarvis.assistant.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.core.PermissionStatus
import com.jarvis.assistant.ui.theme.JarvisBlueElectric
import com.jarvis.assistant.ui.theme.JarvisBorderSubtle
import com.jarvis.assistant.ui.theme.JarvisCyanGlow
import com.jarvis.assistant.ui.theme.JarvisPurple
import com.jarvis.assistant.ui.theme.JarvisPurpleGlow
import com.jarvis.assistant.ui.theme.JarvisSuccess
import com.jarvis.assistant.ui.theme.JarvisSurfaceDark
import com.jarvis.assistant.ui.theme.JarvisSurfaceElevated
import com.jarvis.assistant.ui.theme.JarvisTextPrimary
import com.jarvis.assistant.ui.theme.JarvisTextSecondary

@Composable
fun PermissionsScreen(
    permissions: PermissionStatus,
    onRequestRuntimePermissions: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    contentPadding: PaddingValues
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = contentPadding.calculateTopPadding() + 14.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "System Permissions",
                    style = MaterialTheme.typography.headlineMedium,
                    color = JarvisTextPrimary
                )
                Text(
                    text = "Jarvis needs these permissions to listen in the background, draw the floating bar, call contacts, and control your device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = JarvisTextSecondary
                )
            }
        }

        item {
            val progress = permissions.grantedCount.toFloat() / permissions.totalCount.toFloat()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(JarvisSurfaceDark)
                    .border(1.dp, JarvisBorderSubtle, RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Readiness",
                        color = JarvisTextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${permissions.grantedCount} / ${permissions.totalCount} granted",
                        color = JarvisCyanGlow,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(CircleShape),
                    color = JarvisCyanGlow,
                    trackColor = JarvisSurfaceElevated
                )
                Button(
                    onClick = onRequestRuntimePermissions,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = JarvisPurple,
                        contentColor = Color.White
                    )
                ) {
                    Text("Grant Standard Permissions", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        item { SectionLabel("CORE (REQUIRED)") }
        item {
            PermissionRow(
                icon = Icons.Rounded.Mic,
                title = "Microphone",
                subtitle = "Required for “Hey Jarvis” wake word & voice commands",
                granted = permissions.microphone,
                onClick = onRequestRuntimePermissions
            )
        }
        item {
            PermissionRow(
                icon = Icons.Rounded.Layers,
                title = "Display Over Other Apps",
                subtitle = "Shows the glowing floating bar above any app",
                granted = permissions.overlay,
                onClick = onOpenOverlaySettings
            )
        }

        item { SectionLabel("BACKGROUND RELIABILITY") }
        item {
            PermissionRow(
                icon = Icons.Rounded.Notifications,
                title = "Notifications",
                subtitle = "Keeps the foreground service status & Summon action visible",
                granted = permissions.notifications,
                onClick = onRequestRuntimePermissions
            )
        }
        item {
            PermissionRow(
                icon = Icons.Rounded.BatteryChargingFull,
                title = "Unrestricted Battery",
                subtitle = "Prevents Android from killing wake word listening when closed",
                granted = permissions.batteryUnrestricted,
                onClick = onOpenBatterySettings
            )
        }

        item { SectionLabel("SMART ACTIONS & CALLING") }
        item {
            PermissionRow(
                icon = Icons.Rounded.Contacts,
                title = "Contacts",
                subtitle = "Lets Jarvis resolve “Call Dad” or any contact by name",
                granted = permissions.contacts,
                onClick = onRequestRuntimePermissions
            )
        }
        item {
            PermissionRow(
                icon = Icons.Rounded.Call,
                title = "Phone Calls",
                subtitle = "Places calls immediately instead of stopping at the dialer",
                granted = permissions.phoneCall,
                onClick = onRequestRuntimePermissions
            )
        }
        item {
            PermissionRow(
                icon = Icons.Rounded.AccessibilityNew,
                title = "Accessibility Service",
                subtitle = "Enables screenshots, Home, Back, Recents, Notifications & Lock Screen",
                granted = permissions.accessibility,
                onClick = onOpenAccessibilitySettings
            )
        }
        item {
            PermissionRow(
                icon = Icons.Rounded.LocationOn,
                title = "Approximate Location",
                subtitle = "Optional — automatically detects your city for weather",
                granted = permissions.location,
                onClick = onRequestRuntimePermissions
            )
        }
        item {
            PermissionRow(
                icon = Icons.Rounded.CameraAlt,
                title = "Camera / Torch",
                subtitle = "Optional — compatibility for flashlight control on some devices",
                granted = permissions.camera,
                onClick = onRequestRuntimePermissions
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        color = JarvisTextSecondary,
        style = MaterialTheme.typography.labelSmall,
        modifier = Modifier.padding(top = 6.dp, start = 4.dp)
    )
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(JarvisSurfaceDark)
            .border(
                1.dp,
                if (granted) JarvisSuccess.copy(alpha = 0.3f) else JarvisBorderSubtle,
                RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (granted) {
                        Brush.linearGradient(listOf(JarvisSuccess.copy(alpha = 0.25f), JarvisCyanGlow.copy(alpha = 0.2f)))
                    } else {
                        Brush.linearGradient(listOf(JarvisPurple.copy(alpha = 0.28f), JarvisBlueElectric.copy(alpha = 0.2f)))
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (granted) JarvisSuccess else JarvisPurpleGlow,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = JarvisTextPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.5.sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = JarvisTextSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (granted) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Granted",
                tint = JarvisSuccess,
                modifier = Modifier.size(22.dp)
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Open",
                tint = JarvisCyanGlow,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
