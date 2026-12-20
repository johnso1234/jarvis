package com.jarvis.assistant.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.jarvis.assistant.JarvisApplication
import com.jarvis.assistant.core.JarvisPermissions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != "android.intent.action.QUICKBOOT_POWERON" &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? JarvisApplication ?: return@launch
                val settings = app.preferences.settingsFlow.first()
                if (settings.startOnBoot && settings.wakeWordEnabled && JarvisPermissions.hasMicrophone(context)) {
                    JarvisAssistantService.start(context)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
