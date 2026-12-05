package com.xyzxyz.desktoplyrics

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/** User-initiated toggle; priority is higher than auto-hide on pause. */
class LyricsTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        if (isLocked) unlockAndRun { toggleOverlay() } else toggleOverlay()
    }

    private fun toggleOverlay() {
        if (LyricsOverlayService.isRunning) {
            ContextCompat.startForegroundService(
                this,
                Intent(this, LyricsOverlayService::class.java).apply {
                    action = LyricsOverlayService.ACTION_TOGGLE_VISIBILITY
                }
            )
        } else if (!Settings.canDrawOverlays(this) ||
            !NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)
        ) {
            openSettings()
        } else {
            try {
                ContextCompat.startForegroundService(
                    this,
                    Intent(this, LyricsOverlayService::class.java).apply {
                        action = LyricsOverlayService.ACTION_START
                        putExtra(LyricsOverlayService.EXTRA_FORCE_SHOW, true)
                    }
                )
            } catch (_: IllegalStateException) {
                openSettings()
            } catch (_: SecurityException) {
                openSettings()
            }
        }
        updateTile()
    }

    private fun updateTile() {
        val running = LyricsOverlayService.isRunning
        val visible = running && LyricsOverlayService.isOverlayVisible
        val autoHidden = running && LyricsOverlayService.isAutoHiddenByPause
        qsTile?.apply {
            label = "桌面歌词"
            state = if (visible) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            if (Build.VERSION.SDK_INT >= 29) {
                subtitle = when {
                    visible -> "显示中"
                    autoHidden -> "监听中(已隐藏)"
                    running -> "已隐藏"
                    else -> "已关闭"
                }
            }
            updateTile()
        }
    }

    @android.annotation.SuppressLint("StartActivityAndCollapseDeprecated")
    @Suppress("DEPRECATION")
    private fun openSettings() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(
                PendingIntent.getActivity(
                    this,
                    108,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
        } else {
            startActivityAndCollapse(intent)
        }
    }
}
