package com.jarvis.assistant.service

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.jarvis.assistant.core.JarvisPermissions
import com.jarvis.assistant.core.JarvisState

class JarvisTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        if (!JarvisPermissions.hasMicrophone(this)) {
            refreshTile()
            return
        }
        JarvisAssistantService.triggerListen(this)
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val running = JarvisState.state.value.isServiceRunning
        tile.state = if (running) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.subtitle = if (running) "Listening" else "Tap to summon"
        tile.updateTile()
    }
}
