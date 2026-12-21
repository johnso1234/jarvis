package com.jarvis.assistant.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.core.AssistantPhase
import com.jarvis.assistant.core.AiProvider
import com.jarvis.assistant.core.FloatingBarStyle
import com.jarvis.assistant.core.JarvisSettings
import com.jarvis.assistant.core.JarvisThemeStyle
import com.jarvis.assistant.core.WakeWordMode
import com.jarvis.assistant.overlay.FloatingAssistantBar
import com.jarvis.assistant.commands.JarvisPersonality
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
import com.jarvis.assistant.ui.theme.jarvisGlassSurface
import com.jarvis.assistant.voice.ModelDownloadState
import com.jarvis.assistant.voice.VoiceOption
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    settings: JarvisSettings,
    availableVoices: List<VoiceOption>,
    modelState: ModelDownloadState,
    activeWakeEngine: String,
    onDownloadOfflineModel: () -> Unit,
    onDeleteOfflineModel: () -> Unit,
    onUpdate: ((JarvisSettings) -> JarvisSettings) -> Unit,
    onSaveAiSettings: suspend (AiProvider, String, String, String) -> Unit,
    onPreviewBar: () -> Unit,
    onTestVoice: () -> Unit,
    contentPadding: PaddingValues
) {
    var voiceMenuExpanded by remember { mutableStateOf(false) }
    var aiProviderMenuExpanded by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    var aiApiBaseUrl by remember(settings.aiProvider) { mutableStateOf(settings.aiApiBaseUrl) }
    var aiModel by remember(settings.aiProvider) { mutableStateOf(settings.aiModel) }
    var aiApiKey by remember(settings.aiProvider) { mutableStateOf(settings.aiApiKey) }
    var aiFieldsResetVersion by remember { mutableStateOf(0) }
    var aiSettingsSaved by remember(settings.aiProvider) {
        mutableStateOf(settings.aiApiKey.isNotBlank())
    }
    var aiSettingsTesting by remember(settings.aiProvider) { mutableStateOf(false) }
    var aiSettingsStatus by remember(settings.aiProvider) { mutableStateOf("") }
    val coroutineScope = rememberCoroutineScope()

    LazyColumn(
        modifier = Modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = contentPadding.calculateTopPadding() + 14.dp,
            bottom = contentPadding.calculateBottomPadding() + 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    color = JarvisTextPrimary
                )
                Text(
                    text = "Fine-tune wake sensitivity, voice personality, floating bar glow, and system modules.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = JarvisTextSecondary
                )
            }
        }

        item {
            SettingsCard(title = "Appearance", icon = Icons.Rounded.Layers) {
                Text(
                    text = "Choose a color theme",
                    color = JarvisTextSecondary,
                    fontSize = 12.sp
                )
                JarvisThemeStyle.entries.forEach { theme ->
                    val selected = settings.themeStyle == theme
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) JarvisPurple.copy(alpha = 0.22f) else JarvisSurfaceElevated)
                            .border(
                                1.dp,
                                if (selected) JarvisCyanGlow else JarvisBorderSubtle,
                                RoundedCornerShape(14.dp)
                            )
                            .clickable { onUpdate { it.copy(themeStyle = theme) } }
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = theme.displayName,
                                color = JarvisTextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp
                            )
                            Text(
                                text = theme.subtitle,
                                color = JarvisTextSecondary,
                                fontSize = 11.5.sp
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Selected",
                                tint = JarvisCyanGlow,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                LabeledSlider(
                    title = "Glass surface opacity",
                    valueText = "${(settings.glassOpacity * 100).roundToInt()}%",
                    value = settings.glassOpacity,
                    valueRange = 0.55f..0.98f,
                    onValueChange = { value -> onUpdate { it.copy(glassOpacity = value) } }
                )
            }
        }

        // Wake Word Section
        item {
            SettingsCard(title = "Wake Word & Battery", icon = Icons.Rounded.Tune) {
                ToggleRow(
                    title = "Always-on “Hey Jarvis”",
                    subtitle = "Listen using low-power voice activity gating",
                    checked = settings.wakeWordEnabled,
                    onCheckedChange = { v -> onUpdate { it.copy(wakeWordEnabled = v) } }
                )
                ToggleRow(
                    title = "Instant voice acknowledgement",
                    subtitle = "Keeps speech ready in memory so Jarvis can answer “Yes, sir?” faster after the wake phrase",
                    checked = settings.instantWakeGreeting,
                    onCheckedChange = { v -> onUpdate { it.copy(instantWakeGreeting = v) } }
                )
                ToggleRow(
                    title = "Start automatically on boot",
                    subtitle = "Resume wake word monitoring after phone restart",
                    checked = settings.startOnBoot,
                    onCheckedChange = { v -> onUpdate { it.copy(startOnBoot = v) } }
                )

                LabeledSlider(
                    title = "Wake word sensitivity",
                    valueText = "${(settings.wakeWordSensitivity * 100).roundToInt()}%",
                    value = settings.wakeWordSensitivity,
                    valueRange = 0.1f..1.0f,
                    onValueChange = { v -> onUpdate { it.copy(wakeWordSensitivity = v) } }
                )

                Text(
                    text = "Detection mode",
                    color = JarvisTextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WakeWordMode.entries.forEach { mode ->
                        val selected = settings.wakeWordMode == mode
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) JarvisPurple.copy(alpha = 0.28f) else JarvisSurfaceElevated
                                )
                                .border(
                                    1.dp,
                                    if (selected) JarvisCyanGlow else JarvisBorderSubtle,
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable { onUpdate { it.copy(wakeWordMode = mode) } }
                                .padding(10.dp)
                        ) {
                            Text(
                                text = mode.displayName,
                                color = if (selected) JarvisCyanGlow else JarvisTextPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = mode.subtitle,
                                color = JarvisTextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                SettingsTextField(
                    label = "Wake phrases (comma-separated; use full phrases)",
                    value = settings.customWakeAliases,
                    onValueChange = { v -> onUpdate { it.copy(customWakeAliases = v) } }
                )

                // Offline Vosk wake model status & management
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(JarvisSurfaceElevated)
                        .border(1.dp, JarvisBorderSubtle, RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Offline Wake Model (Vosk)",
                            color = JarvisTextPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = when (modelState) {
                                is ModelDownloadState.Ready -> "Installed"
                                is ModelDownloadState.Downloading -> "Downloading…"
                                is ModelDownloadState.Failed -> "Failed"
                                is ModelDownloadState.NotInstalled -> "Not installed"
                            },
                            color = when (modelState) {
                                is ModelDownloadState.Ready -> JarvisSuccess
                                is ModelDownloadState.Failed -> JarvisError
                                else -> JarvisCyanGlow
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = when (modelState) {
                            is ModelDownloadState.Downloading -> modelState.status
                            is ModelDownloadState.Failed -> modelState.message
                            is ModelDownloadState.Ready -> "Active engine: $activeWakeEngine. Detects “Hey Jarvis” completely offline with zero beeps."
                            is ModelDownloadState.NotInstalled -> "Download the free ~40 MB model to detect “Hey Jarvis” over any app without opening Jarvis or using Google SpeechRecognizer."
                        },
                        color = JarvisTextSecondary,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp
                    )
                    when (modelState) {
                        is ModelDownloadState.Downloading -> {
                            LinearProgressIndicator(
                                progress = { modelState.progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape),
                                color = JarvisCyanGlow,
                                trackColor = JarvisSurfaceDark
                            )
                        }
                        is ModelDownloadState.Ready -> {
                            Button(
                                onClick = onDeleteOfflineModel,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = JarvisSurfaceDark,
                                    contentColor = JarvisTextSecondary
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Remove Offline Model (~40 MB)")
                            }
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
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Download Offline Wake Model")
                            }
                        }
                    }
                }
            }
        }

        // Floating Bar Style Section
        item {
            SettingsCard(title = "Floating Bar Style", icon = Icons.Rounded.Layers) {
                // Live embedded preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(142.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF06040E))
                        .border(1.dp, JarvisBorderSubtle, RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    FloatingAssistantBar(
                        visible = true,
                        style = settings.floatingBarStyle,
                        phase = AssistantPhase.SPEAKING,
                        transcript = "Open YouTube",
                        responseMessage = "Opening YouTube…",
                        audioLevel = 0.65f,
                        glowIntensity = settings.glowIntensity,
                        onTapListen = onPreviewBar,
                        onDismiss = {}
                    )
                }

                FloatingBarStyle.entries.forEach { style ->
                    val selected = settings.floatingBarStyle == style
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (selected) JarvisPurple.copy(alpha = 0.25f) else JarvisSurfaceElevated
                            )
                            .border(
                                1.dp,
                                if (selected) JarvisCyanGlow else JarvisBorderSubtle,
                                RoundedCornerShape(14.dp)
                            )
                            .clickable { onUpdate { it.copy(floatingBarStyle = style) } }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = style.displayName,
                                color = JarvisTextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp
                            )
                            Text(
                                text = style.subtitle,
                                color = JarvisTextSecondary,
                                fontSize = 11.5.sp
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Selected",
                                tint = JarvisCyanGlow,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                LabeledSlider(
                    title = "Glow intensity",
                    valueText = "${(settings.glowIntensity * 100).roundToInt()}%",
                    value = settings.glowIntensity,
                    valueRange = 0.25f..1.0f,
                    onValueChange = { v -> onUpdate { it.copy(glowIntensity = v) } }
                )

                LabeledSlider(
                    title = "Auto-dismiss timeout",
                    valueText = "${settings.barDismissTimeoutSec}s",
                    value = settings.barDismissTimeoutSec.toFloat(),
                    valueRange = 3f..15f,
                    adjustmentStep = 1f,
                    onValueChange = { v -> onUpdate { it.copy(barDismissTimeoutSec = v.roundToInt()) } }
                )

                LabeledSlider(
                    title = "Expanded chat panel height",
                    valueText = "${(settings.expandedChatHeightFraction * 100).roundToInt()}%",
                    value = settings.expandedChatHeightFraction,
                    valueRange = 0.35f..0.75f,
                    onValueChange = { value ->
                        onUpdate { it.copy(expandedChatHeightFraction = value) }
                    }
                )

                Button(
                    onClick = onPreviewBar,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = JarvisPurple,
                        contentColor = Color.White
                    )
                ) {
                    Text("Test Floating Overlay Now")
                }
            }
        }

        // Voice & Personality Section
        item {
            SettingsCard(title = "Voice & Personality", icon = Icons.Rounded.RecordVoiceOver) {
                ToggleRow(
                    title = "Spoken responses (TTS)",
                    subtitle = "Speak confirmations like “Calling Dad…” and replies",
                    checked = settings.speechFeedbackEnabled,
                    onCheckedChange = { v -> onUpdate { it.copy(speechFeedbackEnabled = v) } }
                )
                ToggleRow(
                    title = "Haptic pulse on wake",
                    subtitle = "Subtle vibration when “Hey Jarvis” triggers",
                    checked = settings.hapticFeedbackEnabled,
                    onCheckedChange = { v -> onUpdate { it.copy(hapticFeedbackEnabled = v) } }
                )
                ToggleRow(
                    title = "Confirm before calling",
                    subtitle = "Open dialer instead of placing call directly",
                    checked = settings.confirmBeforeCalling,
                    onCheckedChange = { v -> onUpdate { it.copy(confirmBeforeCalling = v) } }
                )

                SettingsTextField(
                    label = "How Jarvis addresses you (e.g. sir, boss, Alex)",
                    value = settings.userTitle,
                    onValueChange = { v -> onUpdate { it.copy(userTitle = v) } }
                )

                // Voice Picker Dropdown
                val currentVoiceLabel = availableVoices
                    .firstOrNull { it.name == settings.selectedVoiceName }
                    ?.displayLabel
                    ?: "Default (British English preferred)"

                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(JarvisSurfaceElevated)
                            .border(1.dp, JarvisBorderSubtle, RoundedCornerShape(14.dp))
                            .clickable { voiceMenuExpanded = true }
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Assistant Voice", color = JarvisTextSecondary, fontSize = 11.sp)
                            Text(
                                text = currentVoiceLabel,
                                color = JarvisTextPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Text("Change", color = JarvisCyanGlow, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    DropdownMenu(
                        expanded = voiceMenuExpanded,
                        onDismissRequest = { voiceMenuExpanded = false },
                        modifier = Modifier.background(JarvisSurfaceElevated)
                    ) {
                        DropdownMenuItem(
                            text = { Text("Default (British English preferred)", color = JarvisTextPrimary) },
                            onClick = {
                                onUpdate { it.copy(selectedVoiceName = "") }
                                voiceMenuExpanded = false
                            }
                        )
                        availableVoices.forEach { voice ->
                            DropdownMenuItem(
                                text = { Text(voice.displayLabel, color = JarvisTextPrimary) },
                                onClick = {
                                    onUpdate { it.copy(selectedVoiceName = voice.name) }
                                    voiceMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                LabeledSlider(
                    title = "Speech rate",
                    valueText = String.format("%.2fx", settings.speechRate),
                    value = settings.speechRate,
                    valueRange = 0.7f..1.4f,
                    onValueChange = { v -> onUpdate { it.copy(speechRate = v) } }
                )

                LabeledSlider(
                    title = "Voice pitch",
                    valueText = String.format("%.2f", settings.speechPitch),
                    value = settings.speechPitch,
                    valueRange = 0.7f..1.3f,
                    onValueChange = { v -> onUpdate { it.copy(speechPitch = v) } }
                )

                Button(
                    onClick = onTestVoice,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = JarvisSurfaceElevated,
                        contentColor = JarvisCyanGlow
                    )
                ) {
                    Text("Test Jarvis Voice")
                }
            }
        }

        // Feature Toggles Section
        item {
            SettingsCard(title = "Enabled Capabilities", icon = Icons.Rounded.AutoAwesome) {
                ToggleRow(
                    title = "App launching & in-app search",
                    subtitle = "Open apps, YouTube search, Google, Spotify, Maps",
                    checked = settings.enableAppControl,
                    onCheckedChange = { v -> onUpdate { it.copy(enableAppControl = v) } }
                )
                ToggleRow(
                    title = "Phone calls",
                    subtitle = "Call contacts like “Call Dad” by voice",
                    checked = settings.enableCalls,
                    onCheckedChange = { v -> onUpdate { it.copy(enableCalls = v) } }
                )
                ToggleRow(
                    title = "System controls",
                    subtitle = "Flashlight, screenshots, volume & navigation",
                    checked = settings.enableSystemControls,
                    onCheckedChange = { v -> onUpdate { it.copy(enableSystemControls = v) } }
                )
                ToggleRow(
                    title = "Live weather",
                    subtitle = "Keyless Open-Meteo forecasts using location or city",
                    checked = settings.enableWeather,
                    onCheckedChange = { v -> onUpdate { it.copy(enableWeather = v) } }
                )
                SettingsTextField(
                    label = "Fallback weather city",
                    value = settings.weatherCityFallback,
                    onValueChange = { v -> onUpdate { it.copy(weatherCityFallback = v) } }
                )
            }
        }

        // Optional Cloud AI Endpoint Section
        item {
            SettingsCard(title = "AI Conversation Brain (Optional)", icon = Icons.Rounded.Cloud) {
                Text(
                    text = "Local replies work offline. Choose a provider, open its API-key page, then paste your key below. API usage may be billed separately from chat subscriptions.",
                    color = JarvisTextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
                ToggleRow(
                    title = "Use Cloud AI for Q&A",
                    subtitle = "When an API key is provided below",
                    checked = settings.enableAiConversation,
                    onCheckedChange = { v -> onUpdate { it.copy(enableAiConversation = v) } }
                )
                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .jarvisGlassSurface(RoundedCornerShape(14.dp))
                            .clickable(enabled = !aiSettingsTesting) { aiProviderMenuExpanded = true }
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("AI Provider", color = JarvisTextSecondary, fontSize = 11.sp)
                            Text(
                                settings.aiProvider.displayName,
                                color = JarvisTextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text("Change", color = JarvisCyanGlow, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    DropdownMenu(
                        expanded = aiProviderMenuExpanded,
                        onDismissRequest = { aiProviderMenuExpanded = false },
                        modifier = Modifier.background(JarvisSurfaceElevated)
                    ) {
                        AiProvider.entries.forEach { provider ->
                            DropdownMenuItem(
                                text = { Text(provider.displayName, color = JarvisTextPrimary) },
                                enabled = !aiSettingsTesting,
                                onClick = {
                                    onUpdate { current ->
                                        if (current.aiProvider == provider) {
                                            current
                                        } else {
                                            current.copy(
                                                aiProvider = provider,
                                                aiApiBaseUrl = provider.baseUrl,
                                                aiModel = provider.defaultModel,
                                                aiApiKey = ""
                                            )
                                        }
                                    }
                                    aiFieldsResetVersion += 1
                                    aiProviderMenuExpanded = false
                                }
                            )
                        }
                    }
                }
                Button(
                    onClick = { uriHandler.openUri(settings.aiProvider.apiKeyUrl) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = JarvisSurfaceElevated,
                        contentColor = JarvisCyanGlow
                    )
                ) {
                    Text("Get ${settings.aiProvider.displayName} API key")
                }
                Text(
                    text = "Switching providers clears the saved key. Enter the key for the selected provider.",
                    color = JarvisTextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
                Button(
                    onClick = {
                        aiApiBaseUrl = settings.aiProvider.baseUrl
                        aiModel = settings.aiProvider.defaultModel
                        aiFieldsResetVersion += 1
                        aiSettingsSaved = false
                        aiSettingsStatus = "Provider defaults restored. Test the connection to save."
                    },
                    enabled = !aiSettingsTesting,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = JarvisSurfaceElevated,
                        contentColor = JarvisCyanGlow
                    )
                ) {
                    Text("Restore ${settings.aiProvider.displayName} defaults")
                }
                SettingsTextField(
                    label = "API Base URL",
                    value = aiApiBaseUrl,
                    resetKey = aiFieldsResetVersion,
                    enabled = !aiSettingsTesting,
                    onValueChange = {
                        aiApiBaseUrl = it
                        aiSettingsSaved = false
                        aiSettingsStatus = ""
                    },
                    debounceChanges = false
                )
                SettingsTextField(
                    label = "Model",
                    value = aiModel,
                    resetKey = aiFieldsResetVersion,
                    enabled = !aiSettingsTesting,
                    onValueChange = {
                        aiModel = it
                        aiSettingsSaved = false
                        aiSettingsStatus = ""
                    },
                    debounceChanges = false
                )
                SettingsTextField(
                    label = "API Key (stored locally on device)",
                    value = aiApiKey,
                    resetKey = aiFieldsResetVersion,
                    enabled = !aiSettingsTesting,
                    onValueChange = {
                        aiApiKey = it
                        aiSettingsSaved = false
                        aiSettingsStatus = ""
                    },
                    isPassword = true,
                    debounceChanges = false
                )
                Button(
                    onClick = {
                        coroutineScope.launch {
                            aiSettingsTesting = true
                            aiSettingsSaved = false
                            aiSettingsStatus = "Testing API connection…"
                            val key = aiApiKey.trim()
                            val result = JarvisPersonality.testConnection(
                                settings.aiProvider,
                                aiApiBaseUrl.trim(),
                                aiModel.trim(),
                                key
                            )
                            if (result.isSuccess) {
                                try {
                                    onSaveAiSettings(
                                        settings.aiProvider,
                                        aiApiBaseUrl.trim(),
                                        aiModel.trim(),
                                        key
                                    )
                                    aiSettingsSaved = true
                                    aiSettingsStatus = "Connection verified and settings saved."
                                } catch (error: Exception) {
                                    if (error is kotlinx.coroutines.CancellationException) throw error
                                    aiSettingsStatus =
                                        "Connection worked, but saving failed: ${error.message ?: "storage error"}"
                                }
                            } else {
                                val message = result.exceptionOrNull()?.message ?: "Unknown connection error."
                                val hiddenKeyMessage = if (key.isBlank()) message else message.replace(key, "[hidden]")
                                val apiBase = aiApiBaseUrl.trim()
                                aiSettingsStatus = "Connection failed: ${
                                    if (apiBase.isBlank()) hiddenKeyMessage
                                    else hiddenKeyMessage.replace(apiBase, "[endpoint]")
                                }"
                            }
                            aiSettingsTesting = false
                        }
                    },
                    enabled = !aiSettingsTesting,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = JarvisPurple,
                        contentColor = Color.White
                    )
                ) {
                    Text(if (aiSettingsTesting) "Testing connection…" else "Test & Save API settings")
                }
                Text(
                    text = aiSettingsStatus.ifBlank {
                        if (aiSettingsSaved) "API settings saved on this device." else "Test the key before saving."
                    },
                    color = when {
                        aiSettingsTesting -> JarvisTextSecondary
                        aiSettingsSaved -> JarvisSuccess
                        aiSettingsStatus.startsWith("Connection failed") ||
                            aiSettingsStatus.startsWith("Connection worked, but saving failed") -> JarvisError
                        else -> JarvisTextSecondary
                    },
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .jarvisGlassSurface(RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = JarvisCyanGlow,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                color = JarvisTextPrimary,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
        content()
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = JarvisTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(text = subtitle, color = JarvisTextSecondary, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = JarvisPurpleGlow,
                uncheckedThumbColor = JarvisTextSecondary,
                uncheckedTrackColor = JarvisSurfaceElevated
            )
        )
    }
}

@Composable
private fun LabeledSlider(
    title: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    adjustmentStep: Float = (valueRange.endInclusive - valueRange.start) / 20f,
    onValueChange: (Float) -> Unit
) {
    var sliderValue by remember(value) { mutableFloatStateOf(value) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = title, color = JarvisTextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
            Text(text = valueText, color = JarvisCyanGlow, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = {
                    sliderValue = (sliderValue - adjustmentStep).coerceAtLeast(valueRange.start)
                    onValueChange(sliderValue)
                },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "Decrease $title", tint = JarvisCyanGlow)
            }
            Slider(
                value = sliderValue,
                onValueChange = { sliderValue = it },
                onValueChangeFinished = { onValueChange(sliderValue) },
                valueRange = valueRange,
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(
                    thumbColor = JarvisCyanGlow,
                    activeTrackColor = JarvisPurpleGlow,
                    inactiveTrackColor = JarvisSurfaceElevated
                )
            )
            IconButton(
                onClick = {
                    sliderValue = (sliderValue + adjustmentStep).coerceAtMost(valueRange.endInclusive)
                    onValueChange(sliderValue)
                },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Increase $title", tint = JarvisCyanGlow)
            }
        }
    }
}

@Composable
private fun SettingsTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    isPassword: Boolean = false,
    debounceChanges: Boolean = true,
    enabled: Boolean = true,
    resetKey: Int = 0
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    var text by remember(label, resetKey) { mutableStateOf(value) }
    var isFocused by remember(label) { mutableStateOf(false) }

    LaunchedEffect(value, isFocused) {
        if (!isFocused && text != value) text = value
    }
    LaunchedEffect(text, isFocused) {
        if (debounceChanges && isFocused && text != value) {
            delay(300)
            onValueChange(text)
        }
    }

    OutlinedTextField(
        value = text,
        enabled = enabled,
        onValueChange = {
            text = it
            if (!debounceChanges) onValueChange(it)
        },
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focusState ->
                val lostFocus = isFocused && !focusState.isFocused
                isFocused = focusState.isFocused
                if (lostFocus && text != value) onValueChange(text)
            },
        label = { Text(label, fontSize = 12.sp) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (isPassword) KeyboardType.Password else KeyboardType.Text,
            imeAction = ImeAction.Done
        ),
        keyboardActions = KeyboardActions(onDone = {
            onValueChange(text)
            keyboardController?.hide()
        }),
        shape = RoundedCornerShape(14.dp),
        visualTransformation = if (isPassword) {
            PasswordVisualTransformation()
        } else {
            androidx.compose.ui.text.input.VisualTransformation.None
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = JarvisCyanGlow,
            unfocusedBorderColor = JarvisBorderSubtle,
            focusedLabelColor = JarvisCyanGlow,
            unfocusedLabelColor = JarvisTextSecondary,
            focusedContainerColor = JarvisSurfaceElevated,
            unfocusedContainerColor = JarvisSurfaceElevated,
            focusedTextColor = JarvisTextPrimary,
            unfocusedTextColor = JarvisTextPrimary,
            cursorColor = JarvisCyanGlow
        )
    )
}
