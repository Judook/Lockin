package com.lockin.app

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * Android Quick Settings tile (swipe-down shade):
 * Shows live LockIn status and opens LockIn when tapped.
 */
class LockInTileService : TileService() {
    companion object {
        fun requestUpdate(c: Context) {
            try {
                requestListeningState(c, ComponentName(c, LockInTileService::class.java))
            } catch (_: Exception) { }
        }
    }

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        refreshTile()
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                val pi = PendingIntent.getActivity(
                    this, 8801, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                startActivityAndCollapse(pi)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
        } catch (_: Exception) {
            try { startActivity(intent) } catch (_: Exception) { }
        }
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        tile.label = "LockIn"

        val vacation = Prefs.isVacationActive(this)
        val hol = Prefs.isHoliday(this)
        val cur = if (vacation) null else Schedule.current(this, hol)
        val bypass = Prefs.isBypassActive(this)
        val extraBreak = Prefs.isExtraBreakActive(this)
        val quickBreak = Prefs.isQuickBreakActive(this)

        when {
            quickBreak -> {
                tile.state = Tile.STATE_INACTIVE
                setSub(tile, "Quick Break (${Prefs.quickBreakRemainingLabel(this)})")
            }
            Prefs.isInstantSessionActive(this) -> {
                tile.state = Tile.STATE_ACTIVE
                setSub(tile, "Instant (${Prefs.instantRemainingMinutes(this)}m)")
            }
            vacation -> {
                tile.state = Tile.STATE_INACTIVE
                setSub(tile, "Vacation")
            }
            bypass -> {
                tile.state = Tile.STATE_INACTIVE
                setSub(tile, "Bypass (${Prefs.bypassRemainingLabel(this)})")
            }
            extraBreak -> {
                tile.state = Tile.STATE_INACTIVE
                setSub(tile, "Extra Break (${Prefs.extraBreakRemainingMinutes(this)}m)")
            }
            cur != null -> {
                tile.state = Tile.STATE_ACTIVE
                if (Prefs.isGraceActive(this) && Prefs.graceApps(this).isNotEmpty()) {
                    setSub(tile, "Grace (${Prefs.graceRemainingLabel(this)})")
                } else {
                    setSub(tile, "Until ${Schedule.fmt(cur.second)}")
                }
            }
            else -> {
                tile.state = Tile.STATE_INACTIVE
                val nx = Schedule.next(this, hol)
                setSub(tile, if (nx != null) "Break • Next ${Schedule.fmt(nx.first)}" else "Break time")
            }
        }
        tile.updateTile()
    }

    private fun setSub(tile: Tile, text: String) {
        if (Build.VERSION.SDK_INT >= 29) {
            tile.subtitle = text
        }
    }
}
