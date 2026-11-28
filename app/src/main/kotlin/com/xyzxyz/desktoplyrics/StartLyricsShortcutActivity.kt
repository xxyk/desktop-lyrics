package com.xyzxyz.desktoplyrics

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * Lightweight exported trampoline Activity allowing third-party launchers
 * (such as 嘟嘟桌面) to create a shortcut or directly launch/open lyrics in one tap.
 */
class StartLyricsShortcutActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent?.action == Intent.ACTION_CREATE_SHORTCUT) {
            val shortcutIntent = Intent(this, StartLyricsShortcutActivity::class.java).apply {
                action = ACTION_SHORTCUT_OPEN_LYRICS
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            @Suppress("DEPRECATION")
            val result = Intent().apply {
                putExtra(Intent.EXTRA_SHORTCUT_INTENT, shortcutIntent)
                putExtra(Intent.EXTRA_SHORTCUT_NAME, getString(R.string.shortcut_start_lyrics_label))
                putExtra(
                    Intent.EXTRA_SHORTCUT_ICON_RESOURCE,
                    Intent.ShortcutIconResource.fromContext(this@StartLyricsShortcutActivity, R.mipmap.ic_launcher)
                )
            }
            setResult(RESULT_OK, result)
            finish()
            return
        }

        val hasOverlay = Settings.canDrawOverlays(this)
        val hasListener = NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)
        if (!hasOverlay || !hasListener) {
            Toast.makeText(this, "请先授予通知使用权和悬浮窗权限", Toast.LENGTH_LONG).show()
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
            )
            finish()
            return
        }

        val mode = intent?.getStringExtra(EXTRA_MODE).orEmpty()
        val serviceIntent = Intent(this, LyricsOverlayService::class.java).apply {
            if (mode == MODE_TOGGLE && LyricsOverlayService.isRunning) {
                action = LyricsOverlayService.ACTION_TOGGLE_VISIBILITY
            } else {
                action = LyricsOverlayService.ACTION_START
                putExtra(LyricsOverlayService.EXTRA_FORCE_SHOW, true)
            }
        }
        runCatching {
            ContextCompat.startForegroundService(this, serviceIntent)
        }.onFailure {
            Toast.makeText(this, "无法直接开启悬浮窗，请在主界面授权或开启", Toast.LENGTH_LONG).show()
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
            )
        }
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    companion object {
        const val ACTION_SHORTCUT_OPEN_LYRICS = "com.xyzxyz.desktoplyrics.action.SHORTCUT_OPEN_LYRICS"
        const val EXTRA_MODE = "mode"
        const val MODE_TOGGLE = "toggle"
    }
}
