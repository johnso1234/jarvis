# Keep Jarvis models and service entry points
-keep class com.jarvis.assistant.service.** { *; }
-keep class com.jarvis.assistant.commands.** { *; }

# Vosk & JNA native bindings for offline wake word detection
-keep class org.vosk.** { *; }
-keep class com.sun.jna.** { *; }
-keepclassmembers class * extends com.sun.jna.** { *; }
-dontwarn java.awt.**
