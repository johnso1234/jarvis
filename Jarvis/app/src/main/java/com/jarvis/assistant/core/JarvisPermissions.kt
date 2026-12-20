package com.jarvis.assistant.core

import android.Manifest
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.text.TextUtils
import androidx.core.content.ContextCompat
import com.jarvis.assistant.service.JarvisAccessibilityService

data class PermissionStatus(
    val microphone: Boolean,
    val notifications: Boolean,
    val contacts: Boolean,
    val phoneCall: Boolean,
    val overlay: Boolean,
    val accessibility: Boolean,
    val batteryUnrestricted: Boolean,
    val location: Boolean,
    val camera: Boolean
) {
    val coreReady: Boolean get() = microphone && overlay
    val grantedCount: Int
        get() = listOf(
            microphone,
            notifications,
            contacts,
            phoneCall,
            overlay,
            accessibility,
            batteryUnrestricted,
            location
        ).count { it }
    val totalCount: Int = 8
}

object JarvisPermissions {

    fun hasPermission(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun hasMicrophone(context: Context): Boolean =
        hasPermission(context, Manifest.permission.RECORD_AUDIO)

    fun hasNotifications(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            hasPermission(context, Manifest.permission.POST_NOTIFICATIONS)
        } else {
            true
        }

    fun hasContacts(context: Context): Boolean =
        hasPermission(context, Manifest.permission.READ_CONTACTS)

    fun hasPhoneCall(context: Context): Boolean =
        hasPermission(context, Manifest.permission.CALL_PHONE)

    fun hasLocation(context: Context): Boolean =
        hasPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)

    fun hasCamera(context: Context): Boolean =
        hasPermission(context, Manifest.permission.CAMERA)

    fun hasOverlay(context: Context): Boolean =
        Settings.canDrawOverlays(context)

    fun isBatteryOptimizationIgnored(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun isAccessibilityEnabled(context: Context): Boolean {
        val expectedComponent = ComponentName(context, JarvisAccessibilityService::class.java)
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return JarvisAccessibilityService.isConnected()

        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabledServices)
        while (splitter.hasNext()) {
            val componentString = splitter.next()
            val enabledComponent = ComponentName.unflattenFromString(componentString)
            if (enabledComponent == expectedComponent) {
                return true
            }
        }
        return JarvisAccessibilityService.isConnected()
    }

    fun snapshot(context: Context): PermissionStatus = PermissionStatus(
        microphone = hasMicrophone(context),
        notifications = hasNotifications(context),
        contacts = hasContacts(context),
        phoneCall = hasPhoneCall(context),
        overlay = hasOverlay(context),
        accessibility = isAccessibilityEnabled(context),
        batteryUnrestricted = isBatteryOptimizationIgnored(context),
        location = hasLocation(context),
        camera = hasCamera(context)
    )

    fun runtimePermissionsToRequest(): Array<String> = buildList {
        add(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
        add(Manifest.permission.READ_CONTACTS)
        add(Manifest.permission.CALL_PHONE)
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
        add(Manifest.permission.CAMERA)
    }.toTypedArray()

    fun overlaySettingsIntent(context: Context): Intent = Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
        Uri.parse("package:${context.packageName}")
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun accessibilitySettingsIntent(): Intent =
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    @SuppressLint("BatteryLife")
    fun batteryOptimizationIntent(context: Context): Intent = Intent(
        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
        Uri.parse("package:${context.packageName}")
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun appDetailsIntent(context: Context): Intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.parse("package:${context.packageName}")
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
