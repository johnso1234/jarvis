package com.jarvis.assistant.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.core.AssistantPhase
import com.jarvis.assistant.core.InteractionRecord
import com.jarvis.assistant.core.JarvisRuntimeState
import com.jarvis.assistant.core.JarvisSettings
import com.jarvis.assistant.core.PermissionStatus
import com.jarvis.assistant.ui.components.ArcReactorOrb
import com.jarvis.assistant.ui.theme.JarvisBlueElectric
import com.jarvis.assistant.ui.theme.JarvisBorderSubtle
import com.jarvis.assistant.ui.theme.JarvisCyanGlow
import com.jarvis.assistant.ui.theme.JarvisError
import com.jarvis.assistant.ui.theme.JarvisPurple
import com.jarvis.assistant.ui.theme.JarvisPurpleGlow
import com.jarvis.assistant.ui.theme.JarvisSuccess
import com.jarvis.assistant.ui.theme.JarvisSurfaceDark
import com.jarvis.assistant.ui.theme.JarvisSurfaceElevated
import com.jarvis.assistant.ui.theme.JarvisTextPrimary
import com.jarvis.assistant.ui.theme.JarvisTextSecondary
import com.jarvis.assistant.ui.theme.JarvisWarning
import com.jarvis.assistant.voice.ModelDownloadState

@Composable
fun HomeScreen(
    runtime: JarvisRuntimeState,
    settings: JarvisSettings,
    permissions: PermissionStatus,
    modelState: ModelDownloadState,
    onDownloadOfflineModel: () -> Unit,
    onToggleService: (Boolean) -> Unit,
    onSummonNow: () -> Unit,
    onSubmitTextCommand: (String) -> Unit,
    onOpenPermissions: () -> Unit,
    onPreviewBar: () -> Unit,
    onClearHistory: () -> Unit,
    contentPadding: PaddingValues
) {
    var commandText by remember { mutableStateOf("") }
    val keyboardController = LocalSoftwareKeyboardController.current

    LazyColumn(
        modifier = Modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = contentPadding.calculateTopPadding() + 14.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "JARVIS",
                        style = MaterialTheme.typography.displaySmall.copy(
                            letterSpacing = 3.sp,
                            brush = Brush.horizontalGradient(
                                listOf(JarvisPurpleGlow, JarvisCyanGlow)
                            )
                        )
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (runtime.isServiceRunning) JarvisSuccess else JarvisTextSecondary
                                )
                        )
                        Text(
                            text = when {
                                !runtime.isServiceRunning -> "Offline · Standby"
                                runtime.phase == AssistantPhase.COMMAND_LISTENING -> "Listening for command…"
                                runtime.phase == AssistantPhase.THINKING -> "Processing…"
                                runtime.phase == AssistantPhase.SPEAKING -> "Responding…"
                                settings.wakeWordEnabled -> "Listening for “Hey Jarvis”"
                                else -> "Service active · Manual summon"
                            },
                            color = JarvisTextSecondary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(JarvisSurfaceElevated)
                        .border(1.dp, JarvisBorderSubtle, RoundedCornerShape(14.dp))
                        .clickable(onClick = onPreviewBar)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Preview bar",
                            tint = JarvisCyanGlow,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Preview Bar",
                            color = JarvisTextPrimary,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }

        // Core permissions warning banner
        if (!permissions.coreReady) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(JarvisWarning.copy(alpha = 0.12f))
                        .border(1.dp, JarvisWarning.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                        .clickable(onClick = onOpenPermissions)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = JarvisWarning,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Setup needed (${permissions.grantedCount}/${permissions.totalCount})",
                            color = JarvisTextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "Tap to grant Microphone & Overlay so Jarvis works over any app.",
                            color = JarvisTextSecondary,
                            fontSize = 12.5.sp
                        )
                    }
                }
            }
        }

        // Offline "Hey Jarvis" Wake Model setup card
        if (modelState !is ModelDownloadState.Ready) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(JarvisPurple.copy(alpha = 0.14f))
                        .border(1.dp, JarvisCyanGlow.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = JarvisCyanGlow,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Install Offline “Hey Jarvis” Wake Word",
                                color = JarvisTextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = when (modelState) {
                                    is ModelDownloadState.Downloading -> modelState.status
                                    is ModelDownloadState.Failed -> modelState.message
                                    else -> "One-time ~40 MB free model. Opens the floating bar over any app with no API key or beeps."
                                },
                                color = if (modelState is ModelDownloadState.Failed) JarvisError else JarvisTextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                    when (modelState) {
                        is ModelDownloadState.Downloading -> {
                            LinearProgressIndicator(
                                progress = { modelState.progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape),
                                color = JarvisCyanGlow,
                                trackColor = JarvisSurfaceElevated
                            )
                        }
                        else -> {
                            Button(
                                onClick = onDownloadOfflineModel,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = JarvisPurple,
                                    contentColor = Color.White
                                )
                            ) {
                                Text(
                                    if (modelState is ModelDownloadState.Failed) "Retry Download"
                                    else "Enable True Offline Wake Word"
                                )
                            }
                        }
                    }
                }
            }
        }

        // Center interactive Arc Reactor Orb
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier.clickable(onClick = onSummonNow),
                    contentAlignment = Alignment.Center
                ) {
                    ArcReactorOrb(
                        phase = runtime.phase,
                        audioLevel = runtime.audioLevel,
                        size = 196.dp,
                        glowIntensity = settings.glowIntensity
                    )
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = "Summon Jarvis",
                        tint = Color.White.copy(alpha = 0.92f),
                        modifier = Modifier.size(34.dp)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (runtime.liveTranscript.isNotBlank()) {
                        "“${runtime.liveTranscript}”"
                    } else {
                        "Tap the core or say “Hey Jarvis”"
                    },
                    color = if (runtime.liveTranscript.isNotBlank()) JarvisCyanGlow else JarvisTextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (runtime.lastError != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = runtime.lastError,
                        color = JarvisError,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        // Service toggle card
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                JarvisPurple.copy(alpha = 0.22f),
                                JarvisBlueElectric.copy(alpha = 0.16f)
                            )
                        )
                    )
                    .border(
                        1.dp,
                        Brush.horizontalGradient(
                            listOf(
                                JarvisPurpleGlow.copy(alpha = 0.55f),
                                JarvisCyanGlow.copy(alpha = 0.45f)
                            )
                        ),
                        RoundedCornerShape(22.dp)
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            if (runtime.isServiceRunning) {
                                Brush.linearGradient(listOf(JarvisPurpleGlow, JarvisBlueElectric))
                            } else {
                                Brush.linearGradient(listOf(JarvisSurfaceElevated, JarvisSurfaceElevated))
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PowerSettingsNew,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Background Wake Word",
                        color = JarvisTextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (runtime.isServiceRunning) {
                            "${runtime.wakeEngineLabel} · ${runtime.wakeDetectionsToday} wakes"
                        } else {
                            "Enable to listen even when closed"
                        },
                        color = JarvisTextSecondary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Switch(
                    checked = runtime.isServiceRunning,
                    onCheckedChange = onToggleService,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = JarvisPurpleGlow,
                        uncheckedThumbColor = JarvisTextSecondary,
                        uncheckedTrackColor = JarvisSurfaceElevated
                    )
                )
            }
        }

        // Direct text command input
        item {
            OutlinedTextField(
                value = commandText,
                onValueChange = { commandText = it },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                placeholder = {
                    Text(
                        text = "Type a command (e.g. open YouTube and search AI)…",
                        color = JarvisTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        val trimmed = commandText.trim()
                        if (trimmed.isNotEmpty()) {
                            onSubmitTextCommand(trimmed)
                            commandText = ""
                        }
                        keyboardController?.hide()
                    }
                ),
                trailingIcon = {
                    IconButton(
                        onClick = {
                            val trimmed = commandText.trim()
                            if (trimmed.isNotEmpty()) {
                                onSubmitTextCommand(trimmed)
                                commandText = ""
                            }
                            keyboardController?.hide()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Send,
                            contentDescription = "Send command",
                            tint = if (commandText.isNotBlank()) JarvisCyanGlow else JarvisTextSecondary
                        )
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = JarvisCyanGlow,
                    unfocusedBorderColor = JarvisBorderSubtle,
                    focusedContainerColor = JarvisSurfaceDark,
                    unfocusedContainerColor = JarvisSurfaceDark,
                    focusedTextColor = JarvisTextPrimary,
                    unfocusedTextColor = JarvisTextPrimary,
                    cursorColor = JarvisCyanGlow
                )
            )
        }

        // Quick command chips
        item {
            val examples = listOf(
                "What's the weather",
                "Open YouTube and search for Jarvis AI",
                "Turn on flashlight",
                "Set a timer for 10 minutes",
                "What time is it",
                "Tell me a joke"
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "TRY SAYING",
                    color = JarvisTextSecondary,
                    style = MaterialTheme.typography.labelSmall
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    examples.forEach { example ->
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(JarvisSurfaceElevated)
                                .border(1.dp, JarvisBorderSubtle, CircleShape)
                                .clickable { onSubmitTextCommand(example) }
                                .padding(horizontal = 13.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = JarvisPurpleGlow,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = example,
                                color = JarvisTextPrimary,
                                fontSize = 12.5.sp
                            )
                        }
                    }
                }
            }
        }

        // Recent command history header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "RECENT ACTIVITY",
                    color = JarvisTextSecondary,
                    style = MaterialTheme.typography.labelSmall
                )
                if (runtime.history.isNotEmpty()) {
                    IconButton(
                        onClick = onClearHistory,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Clear history",
                            tint = JarvisTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        if (runtime.history.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(JarvisSurfaceDark)
                        .border(1.dp, JarvisBorderSubtle, RoundedCornerShape(18.dp))
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "No commands yet",
                            color = JarvisTextPrimary,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Try tapping a quick command above or saying “Hey Jarvis”.",
                            color = JarvisTextSecondary,
                            fontSize = 12.5.sp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onSummonNow,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = JarvisPurple,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Summon Jarvis")
                        }
                    }
                }
            }
        } else {
            items(runtime.history, key = { it.id }) { item ->
                HistoryCard(item)
            }
        }
    }
}

@Composable
private fun HistoryCard(record: InteractionRecord) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(JarvisSurfaceDark)
            .border(
                1.dp,
                if (record.succeeded) JarvisBorderSubtle else JarvisError.copy(alpha = 0.35f),
                RoundedCornerShape(16.dp)
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        (if (record.succeeded) JarvisCyanGlow else JarvisError).copy(alpha = 0.14f)
                    )
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = record.category.uppercase(),
                    color = if (record.succeeded) JarvisCyanGlow else JarvisError,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
            }
            Text(
                text = record.timestamp,
                color = JarvisTextSecondary,
                fontSize = 11.sp
            )
        }
        Text(
            text = "“${record.userQuery}”",
            color = JarvisTextSecondary,
            fontSize = 12.5.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = record.jarvisReply,
            color = JarvisTextPrimary,
            fontSize = 13.5.sp,
            lineHeight = 19.sp
        )
    }
}
