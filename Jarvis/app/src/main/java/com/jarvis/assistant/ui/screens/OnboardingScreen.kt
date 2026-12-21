package com.jarvis.assistant.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.core.JarvisThemeStyle
import com.jarvis.assistant.ui.theme.JarvisBorderSubtle
import com.jarvis.assistant.ui.theme.JarvisCyanGlow
import com.jarvis.assistant.ui.theme.JarvisPurple
import com.jarvis.assistant.ui.theme.JarvisPurpleGlow
import com.jarvis.assistant.ui.theme.JarvisSurfaceDark
import com.jarvis.assistant.ui.theme.JarvisSurfaceElevated
import com.jarvis.assistant.ui.theme.JarvisTextPrimary
import com.jarvis.assistant.ui.theme.JarvisTextSecondary

@Composable
fun OnboardingScreen(
    initialTheme: JarvisThemeStyle,
    googleSignInConfigured: Boolean,
    googleSignInEmail: String,
    googleSignInError: String,
    onGoogleSignIn: () -> Unit,
    onContinueWithoutAccount: () -> Unit,
    onFinish: (JarvisThemeStyle, String) -> Unit
) {
    var choosingTheme by remember { mutableStateOf(false) }
    var selectedTheme by remember(initialTheme) { mutableStateOf(initialTheme) }
    var selectedGoogleEmail by remember { mutableStateOf("") }

    LaunchedEffect(googleSignInEmail) {
        if (googleSignInEmail.isNotBlank()) {
            selectedGoogleEmail = googleSignInEmail
            choosingTheme = true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(JarvisPurpleGlow, JarvisCyanGlow))),
            contentAlignment = Alignment.Center
        ) {
            Text("J", color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = if (choosingTheme) "Make Jarvis yours" else "Welcome to Jarvis",
            style = MaterialTheme.typography.headlineMedium,
            color = JarvisTextPrimary,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (choosingTheme) {
                "Choose a starting look. You can change every option later in Settings."
            } else {
                "Choose how to continue. Your API keys and settings stay on this device."
            },
            color = JarvisTextSecondary,
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(24.dp))

        if (!choosingTheme) {
            Button(
                onClick = onGoogleSignIn,
                enabled = googleSignInConfigured,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color(0xFF202124),
                    disabledContainerColor = Color.White.copy(alpha = 0.55f),
                    disabledContentColor = Color(0xFF202124).copy(alpha = 0.65f)
                )
            ) {
                Icon(Icons.Rounded.Login, contentDescription = null)
                Text(
                    text = "Continue with Google",
                    modifier = Modifier.padding(start = 10.dp),
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (!googleSignInConfigured || googleSignInError.isNotBlank()) {
                Text(
                    text = googleSignInError.ifBlank {
                        "Google sign-in needs Google Cloud OAuth setup for this app. You can continue without an account."
                    },
                    color = JarvisTextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    choosingTheme = true
                    selectedGoogleEmail = ""
                    onContinueWithoutAccount()
                },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = JarvisSurfaceElevated,
                    contentColor = JarvisTextPrimary
                )
            ) {
                Text("Continue without an account", fontWeight = FontWeight.SemiBold)
            }
        } else {
            JarvisThemeStyle.entries.forEach { theme ->
                val selected = selectedTheme == theme
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (selected) JarvisPurple.copy(alpha = 0.22f) else JarvisSurfaceDark)
                        .border(
                            1.dp,
                            if (selected) JarvisCyanGlow else JarvisBorderSubtle,
                            RoundedCornerShape(16.dp)
                        )
                        .clickable { selectedTheme = theme }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(theme.displayName, color = JarvisTextPrimary, fontWeight = FontWeight.SemiBold)
                        Text(theme.subtitle, color = JarvisTextSecondary, fontSize = 12.sp)
                    }
                    if (selected) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = "Selected",
                            tint = JarvisCyanGlow
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            if (selectedGoogleEmail.isNotBlank()) {
                Text(
                    text = "Signed in as $selectedGoogleEmail",
                    color = JarvisCyanGlow,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
            }
            Button(
                onClick = { onFinish(selectedTheme, selectedGoogleEmail) },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = JarvisPurple,
                    contentColor = JarvisTextPrimary
                )
            ) {
                Text("Continue to Jarvis", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
