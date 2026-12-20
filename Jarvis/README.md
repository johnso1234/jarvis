# Jarvis — Always-On AI Assistant for Android

A production-structured Android personal AI assistant built with **Kotlin**, **Jetpack Compose**, **Material 3**, and a glowing deep-purple + electric-blue **Arc Reactor** theme.

## Key Features

- **Always-on Background Wake Word (“Hey Jarvis”)**
  - Runs in an Android 14/15-compliant `microphone` foreground service (`JarvisAssistantService`) that stays alive even when you close the app or swipe it away from Recents (`onTaskRemoved()` restart guard).
  - **Primary Engine — Offline DSP (Vosk):** Built-in grammar-restricted keyword spotting (`OfflineWakeWordEngine` + `vosk-android:0.3.75`). One-tap download of the free ~40 MB `vosk-model-small-en-us-0.15` model directly inside the app — zero API key, zero beeps, zero internet needed, and **pops the floating bar over any app without opening Jarvis**.
  - **Fallback Engine — Battery-Saver VAD:** Uses an adaptive `AudioRecord` Voice Activity Detector (`WakeWordDetector`) + `SpeechRecognizer` when the offline model isn't downloaded yet.
  - Supports **single-breath inline commands**: saying *“Hey Jarvis, open YouTube and search for Jarvis AI”* executes immediately without a second prompt.
  - Requires a complete configured wake phrase; bare “Jarvis,” fuzzy matches, and partial recognition results do not activate the assistant.
  - **Low Memory** mode is the default: it uses the lightweight speech gate and does not keep the Vosk model loaded. **Offline Wake Model** mode is optional and uses more memory for direct keyword spotting.
- **Floating Glassmorphism Bottom Bar**
  - Renders over any app using `WindowManager` (`TYPE_APPLICATION_OVERLAY`) with Jetpack Compose lifecycle ownership.
  - Layered translucent gradients, ambient color reflections, and thin specular edge highlights create a more tactile liquid-glass look without costly live blur.
  - Three selectable styles in Settings: **Arc Glow**, **Minimal Pill**, and **Reactor Pulse**.
  - Reactive live audio waveform, purple/electric-blue neon aura, swipe-down to dismiss, tap to re-listen, and configurable auto-dismiss timeout.
- **Natural Language Commands & System Control**
  - Open any installed app (`open YouTube`, `open WhatsApp`, `open Instagram`, etc.)
  - Deep-link in-app search (`open YouTube and search for Jarvis AI`, `search Chrome for Kotlin Compose`, `search Google for ...`, Spotify, Maps, Play Store)
  - Call contacts by name or alias (`call Dad`, `call Mom`, `call [contact]`) with optional dialer confirmation
  - Prepare an SMS for review (`text Dad saying I'll be home soon`); Jarvis opens your messaging app and never sends without your confirmation.
  - Open the camera in video mode (`record video` or `take a video`); tap Record yourself.
  - Live keyless weather via Open-Meteo (`what's the weather`, `weather in Tokyo`) using location or fallback city
  - Timers & alarms (`set a timer for 10 minutes`, `set an alarm for 7:30 am`)
  - Torch / flashlight toggle (`turn on flashlight`, `turn off torch`)
  - Screenshots & navigation via Accessibility Service (`take a screenshot`, `go home`, `go back`, `open notifications`, `lock screen`)
  - Music & volume controls (`play some music`, `next song`, `pause`, `volume to 50%`)
  - Quick device info (`what time is it`, `what's the date`, `battery level`)
  - Witty assistant personality (`JarvisPersonality`) with local offline Q&A + arithmetic and optional ChatGPT, Grok, or Gemini API integration.
- **Personalization & easier controls**
  - Choose Dark, Forest, Neon, Ocean, or Sunset colors and adjust glass opacity in Settings.
  - Adjust sliders with either the slider or accessible +/- buttons; text fields stay visible above the keyboard and save as you type.
  - Open the selected AI provider's API-key page from Settings, enter the key locally on your device, then select **Test & Save API settings**. Gemini uses Google's native `generateContent` API; OpenAI and Grok use Chat Completions. Jarvis confirms the API responds before saving, shows staged timeout details, and gives recovery hints for common HTTP errors. Use **Restore provider defaults** to recover from an invalid model or endpoint.
- **Quick Settings Tile & Boot Auto-Start**
  - Add the **Ask Jarvis** Quick Settings tile to summon Jarvis from anywhere.
  - Automatically resumes after reboot if enabled.

## Project Structure

```
Jarvis/
├── app/src/main/
│   ├── AndroidManifest.xml
│   ├── res/                         # Adaptive purple/blue icon, themes, accessibility XML
│   └── java/com/jarvis/assistant/
│       ├── JarvisApplication.kt
│       ├── core/                    # DataStore preferences, runtime state, permissions
│       ├── voice/                   # TTS speaker, VAD wake detector, SpeechRecognizer wrapper
│       ├── commands/                # Parser, executor, app launcher, contacts, weather, personality
│       ├── service/                 # Foreground service, accessibility, boot receiver, QS tile
│       ├── overlay/                 # WindowManager Compose overlay & 3 floating bar styles
│       └── ui/                      # Theme, ArcReactorOrb, Home, Permissions, Settings, MainActivity
├── gradle/libs.versions.toml
├── build.gradle.kts
└── settings.gradle.kts
```

## Build & Run

1. Open the `Jarvis/` folder in **Android Studio (Ladybug or newer)** with **JDK 17** and **Android SDK 35**.
2. Wait for Gradle sync to complete (AGP `8.7.2`, Kotlin `2.0.21`, Gradle `8.9`).
   - If building purely from CLI, run `gradle wrapper --gradle-version 8.9` once to generate `gradlew` and `gradle-wrapper.jar`, then run `./gradlew assembleDebug`.
3. Install on a physical Android 8.0+ (API 26–35) device for full microphone, overlay, calling, flashlight, and accessibility support.
4. Open Jarvis → **Access** tab:
   - Grant **Standard Permissions** (Microphone, Notifications, Contacts, Phone Calls, Location, Camera).
   - Enable **Display Over Other Apps** for the floating bottom bar.
   - Enable **Jarvis System Control** in Accessibility Settings for screenshots and system navigation.
   - Set Battery usage to **Unrestricted** so Android keeps wake word listening alive.

## Swapping in a Dedicated DSP Wake Word Model (Optional)

`WakeWordDetector` in `voice/WakeWordDetector.kt` exposes a simple `start()` / `stop()` / `onVoiceActivityDetected()` boundary. To replace the default zero-key VAD + SpeechRecognizer check with an always-offline keyword spotting model (such as **Picovoice Porcupine** or **Vosk**), swap the `AudioRecord` RMS loop inside `WakeWordDetector` for your model's frame callback and call `onWakeWordConfirmed(...)` directly in `JarvisAssistantService`.
