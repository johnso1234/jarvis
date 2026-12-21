package com.jarvis.assistant.ui

import android.os.Bundle
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jarvis.assistant.JarvisApplication
import com.jarvis.assistant.BuildConfig
import com.jarvis.assistant.core.AiProvider
import com.jarvis.assistant.core.JarvisPermissions
import com.jarvis.assistant.core.JarvisSettings
import com.jarvis.assistant.core.JarvisState
import com.jarvis.assistant.service.JarvisAssistantService
import com.jarvis.assistant.ui.screens.HomeScreen
import com.jarvis.assistant.ui.screens.OnboardingScreen
import com.jarvis.assistant.ui.screens.PermissionsScreen
import com.jarvis.assistant.ui.screens.SettingsScreen
import com.jarvis.assistant.ui.theme.JarvisBlueDeep
import com.jarvis.assistant.ui.theme.JarvisCyanGlow
import com.jarvis.assistant.ui.theme.JarvisPurpleDeep
import com.jarvis.assistant.ui.theme.JarvisPurpleGlow
import com.jarvis.assistant.ui.theme.JarvisTextSecondary
import com.jarvis.assistant.ui.theme.JarvisTheme
import com.jarvis.assistant.ui.theme.JarvisVoid
import com.jarvis.assistant.ui.theme.jarvisGlassSurface
import com.jarvis.assistant.voice.JarvisVoiceSpeaker
import com.jarvis.assistant.voice.VoskModelManager
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.launch

private enum class JarvisTab(val label: String, val icon: ImageVector) {
    HOME("Jarvis", Icons.Rounded.Home),
    PERMISSIONS("Access", Icons.Rounded.Security),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

class MainActivity : ComponentActivity() {

    private lateinit var previewSpeaker: JarvisVoiceSpeaker

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        previewSpeaker = JarvisVoiceSpeaker(this)

        val app = application as JarvisApplication

        setContent {
            val settings by app.preferences.settingsFlow.collectAsStateWithLifecycle(
                initialValue = JarvisSettings()
            )
            JarvisTheme(style = settings.themeStyle, glassOpacity = settings.glassOpacity) {
                val scope = rememberCoroutineScope()
                val runtime by JarvisState.state.collectAsStateWithLifecycle()
                val voices by previewSpeaker.availableVoices.collectAsStateWithLifecycle()
                val modelState by VoskModelManager.state.collectAsStateWithLifecycle()

                var currentTab by remember { mutableStateOf(JarvisTab.HOME) }
                var permissions by remember { mutableStateOf(JarvisPermissions.snapshot(this)) }
                var autoStartAttempted by remember { mutableStateOf(false) }
                var googleSignInEmail by remember { mutableStateOf("") }
                var googleSignInError by remember { mutableStateOf("") }

                val downloadOfflineModel: () -> Unit = {
                    scope.launch {
                        val res = VoskModelManager.downloadModel(this@MainActivity)
                        if (res.isSuccess && JarvisPermissions.hasMicrophone(this@MainActivity)) {
                            JarvisAssistantService.reloadWakeEngine(this@MainActivity)
                        }
                    }
                }

                val deleteOfflineModel: () -> Unit = {
                    VoskModelManager.deleteModel(this@MainActivity)
                    if (runtime.isServiceRunning) {
                        JarvisAssistantService.reloadWakeEngine(this@MainActivity)
                    }
                }

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) {
                    permissions = JarvisPermissions.snapshot(this)
                    if (JarvisPermissions.hasMicrophone(this) && settings.wakeWordEnabled) {
                        JarvisAssistantService.start(this)
                    }
                }

                // Refresh permissions whenever user returns from system Settings
                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            permissions = JarvisPermissions.snapshot(this@MainActivity)
                            VoskModelManager.refreshState(this@MainActivity)
                            previewSpeaker.applySettings(
                                settings.selectedVoiceName,
                                settings.speechRate,
                                settings.speechPitch
                            )
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                // Auto-start background wake word service once core permissions are granted
                LaunchedEffect(
                    permissions.microphone,
                    settings.wakeWordEnabled,
                    settings.onboardingComplete
                ) {
                    VoskModelManager.refreshState(this@MainActivity)
                    if (settings.onboardingComplete &&
                        !autoStartAttempted &&
                        permissions.microphone &&
                        settings.wakeWordEnabled &&
                        !runtime.isServiceRunning
                    ) {
                        autoStartAttempted = true
                        JarvisAssistantService.start(this@MainActivity)
                    }
                }

                LaunchedEffect(settings.selectedVoiceName, settings.speechRate, settings.speechPitch) {
                    previewSpeaker.applySettings(
                        settings.selectedVoiceName,
                        settings.speechRate,
                        settings.speechPitch
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    JarvisPurpleDeep.copy(alpha = 0.42f),
                                    JarvisBlueDeep.copy(alpha = 0.2f),
                                    JarvisVoid
                                ),
                                radius = 1250f
                            )
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 120.dp, y = 110.dp)
                            .size(360.dp)
                            .background(
                                Brush.radialGradient(
                                    listOf(JarvisCyanGlow.copy(alpha = 0.16f), Color.Transparent)
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .offset(x = (-150).dp, y = (-70).dp)
                            .size(420.dp)
                            .background(
                                Brush.radialGradient(
                                    listOf(JarvisPurpleGlow.copy(alpha = 0.16f), Color.Transparent)
                                )
                            )
                    )
                    if (!settings.onboardingComplete) {
                        OnboardingScreen(
                            initialTheme = settings.themeStyle,
                            googleSignInConfigured = BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank(),
                            googleSignInEmail = googleSignInEmail,
                            googleSignInError = googleSignInError,
                            onGoogleSignIn = {
                                googleSignInError = ""
                                scope.launch {
                                    try {
                                        googleSignInEmail = signInWithGoogle()
                                    } catch (error: GetCredentialException) {
                                        googleSignInError = error.message
                                            ?.takeIf { it.isNotBlank() }
                                            ?: "Google sign-in failed. Check your connection and try again."
                                    } catch (error: IllegalStateException) {
                                        googleSignInError = error.message
                                            ?.takeIf { it.isNotBlank() }
                                            ?: "Google sign-in isn't configured correctly."
                                    } catch (error: IllegalArgumentException) {
                                        googleSignInError = error.message
                                            ?.takeIf { it.isNotBlank() }
                                            ?: "Google sign-in returned an invalid account."
                                    }
                                }
                            },
                            onContinueWithoutAccount = {
                                googleSignInEmail = ""
                                googleSignInError = ""
                            },
                            onFinish = { theme, email ->
                                scope.launch {
                                    app.preferences.update {
                                        it.copy(
                                            onboardingComplete = true,
                                            accountMode = if (email.isBlank()) {
                                                com.jarvis.assistant.core.AccountMode.GUEST
                                            } else {
                                                com.jarvis.assistant.core.AccountMode.GOOGLE
                                            },
                                            googleAccountEmail = email,
                                            themeStyle = theme
                                        )
                                    }
                                }
                            }
                        )
                    } else Scaffold(
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        bottomBar = {
                            JarvisBottomBar(
                                current = currentTab,
                                onSelect = { currentTab = it }
                            )
                        }
                    ) { innerPadding ->
                        Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                        when (currentTab) {
                            JarvisTab.HOME -> HomeScreen(
                                runtime = runtime,
                                settings = settings,
                                permissions = permissions,
                                modelState = modelState,
                                onDownloadOfflineModel = downloadOfflineModel,
                                onToggleService = { enabled ->
                                    if (enabled) {
                                        if (JarvisPermissions.hasMicrophone(this@MainActivity)) {
                                            JarvisAssistantService.start(this@MainActivity)
                                        } else {
                                            permissionLauncher.launch(
                                                JarvisPermissions.runtimePermissionsToRequest()
                                            )
                                        }
                                    } else {
                                        JarvisAssistantService.stop(this@MainActivity)
                                    }
                                },
                                onSummonNow = {
                                    if (JarvisPermissions.hasMicrophone(this@MainActivity)) {
                                        JarvisAssistantService.triggerListen(this@MainActivity)
                                    } else {
                                        currentTab = JarvisTab.PERMISSIONS
                                    }
                                },
                                onSubmitTextCommand = { text ->
                                    if (JarvisPermissions.hasMicrophone(this@MainActivity)) {
                                        JarvisAssistantService.executeText(this@MainActivity, text)
                                    } else {
                                        currentTab = JarvisTab.PERMISSIONS
                                    }
                                },
                                onOpenPermissions = { currentTab = JarvisTab.PERMISSIONS },
                                onPreviewBar = {
                                    if (!JarvisPermissions.hasOverlay(this@MainActivity)) {
                                        startActivity(JarvisPermissions.overlaySettingsIntent(this@MainActivity))
                                    } else if (JarvisPermissions.hasMicrophone(this@MainActivity)) {
                                        JarvisAssistantService.previewBar(this@MainActivity)
                                    } else {
                                        currentTab = JarvisTab.PERMISSIONS
                                    }
                                },
                                onClearHistory = { JarvisState.clearHistory() },
                                contentPadding = innerPadding
                            )

                            JarvisTab.PERMISSIONS -> PermissionsScreen(
                                permissions = permissions,
                                onRequestRuntimePermissions = {
                                    permissionLauncher.launch(
                                        JarvisPermissions.runtimePermissionsToRequest()
                                    )
                                },
                                onOpenOverlaySettings = {
                                    startActivity(JarvisPermissions.overlaySettingsIntent(this@MainActivity))
                                },
                                onOpenAccessibilitySettings = {
                                    startActivity(JarvisPermissions.accessibilitySettingsIntent())
                                },
                                onOpenBatterySettings = {
                                    startActivity(JarvisPermissions.batteryOptimizationIntent(this@MainActivity))
                                },
                                contentPadding = innerPadding
                            )

                            JarvisTab.SETTINGS -> SettingsScreen(
                                settings = settings,
                                availableVoices = voices,
                                modelState = modelState,
                                activeWakeEngine = runtime.wakeEngineLabel,
                                onDownloadOfflineModel = downloadOfflineModel,
                                onDeleteOfflineModel = deleteOfflineModel,
                                onUpdate = { transform ->
                                    scope.launch { app.preferences.update(transform) }
                                },
                                onSaveAiSettings = { provider, baseUrl, model, apiKey ->
                                    app.preferences.update {
                                        it.copy(
                                            aiProvider = provider,
                                            aiApiBaseUrl = baseUrl,
                                            aiModel = model,
                                            aiApiKey = apiKey
                                        )
                                    }
                                },
                                onPreviewBar = {
                                    if (!JarvisPermissions.hasOverlay(this@MainActivity)) {
                                        startActivity(JarvisPermissions.overlaySettingsIntent(this@MainActivity))
                                    } else if (JarvisPermissions.hasMicrophone(this@MainActivity)) {
                                        JarvisAssistantService.previewBar(this@MainActivity)
                                    } else {
                                        currentTab = JarvisTab.PERMISSIONS
                                    }
                                },
                                onTestVoice = {
                                    previewSpeaker.speak(
                                        "Good day, ${settings.userTitle.ifBlank { "sir" }}. Jarvis voice systems are fully calibrated."
                                    )
                                },
                                contentPadding = innerPadding
                            )
                        }
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        previewSpeaker.shutdown()
        super.onDestroy()
    }

    private suspend fun signInWithGoogle(): String {
        val webClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID.trim()
        check(webClientId.isNotBlank()) {
            "Google sign-in isn't configured yet. Add the OAuth Web client ID to this app's build settings."
        }

        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(false)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
        val result = CredentialManager.create(this).getCredential(this, request)
        val credential = result.credential as? CustomCredential
            ?: error("Google did not return a sign-in credential.")
        check(credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            "Google returned an unsupported sign-in credential."
        }
        val accountId = GoogleIdTokenCredential.createFrom(credential.data).id
        check(accountId.contains('@')) {
            "Google sign-in didn't return an email address."
        }
        return accountId
    }
}

@Composable
private fun JarvisBottomBar(
    current: JarvisTab,
    onSelect: (JarvisTab) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .jarvisGlassSurface(RoundedCornerShape(26.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            JarvisTab.entries.forEach { tab ->
                val selected = tab == current
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            if (selected) {
                                Brush.horizontalGradient(
                                    listOf(
                                        JarvisPurpleGlow.copy(alpha = 0.25f),
                                        JarvisCyanGlow.copy(alpha = 0.22f)
                                    )
                                )
                            } else {
                                Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                            }
                        )
                        .clickable { onSelect(tab) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = if (selected) JarvisCyanGlow else JarvisTextSecondary,
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        color = if (selected) Color.White else JarvisTextSecondary,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    )
                }
            }
        }
    }
}
