package com.xyzxyz.desktoplyrics

import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import org.json.JSONObject
import java.util.Locale

class LyricOffsetMemoryActivity : AppCompatActivity() {
    private val prefs by lazy {
        getSharedPreferences(LyricsOverlayService.PREFS_NAME, Context.MODE_PRIVATE)
    }
    private val palette by lazy { ThemePalette(this) }
    private lateinit var content: LinearLayout

    private data class Entry(
        val id: String,
        val title: String,
        val artist: String,
        val source: String,
        val offsetMs: Int,
        val updatedAt: Long
    )

    override fun onCreate(state: Bundle?) {
        AppThemeManager.apply(this)
        super.onCreate(state)
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(32))
            setBackgroundColor(palette.surface)
        }
        setContentView(ScrollView(this).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
            setBackgroundColor(palette.surface)
            addView(content)
        })
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun render() {
        content.removeAllViews()
        content.addView(TextView(this).apply {
            text = "‹  偏移记忆"
            textSize = 24f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(palette.onSurface)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(8), 0, dp(10))
            setOnClickListener { finish() }
        })
        content.addView(text("每首歌、每个歌词源独立保存。删除后再次播放会恢复为 +0.0s。", 12f).apply {
            setTextColor(palette.onSurfaceVariant)
            setPadding(dp(2), 0, 0, dp(4))
        })

        val entries = readEntries()
        if (entries.isEmpty()) {
            content.addView(card().apply {
                gravity = Gravity.CENTER
                addView(text("还没有自定义偏移记忆", 15f).apply {
                    gravity = Gravity.CENTER
                    setTextColor(palette.onSurfaceVariant)
                })
            })
            return
        }

        content.addView(button("重置全部偏移记忆") { showClearDialog() }.apply {
            setTextColor(palette.error)
        })
        entries.forEach { entry ->
            val panel = card()
            panel.addView(text(entry.title.ifBlank { "未知歌曲" }, 17f).apply {
                setTextColor(palette.onSurface)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            })
            if (entry.artist.isNotBlank()) {
                panel.addView(text(entry.artist, 12f).apply {
                    setTextColor(palette.onSurfaceVariant)
                    setPadding(0, dp(2), 0, 0)
                })
            }
            val detail = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(8), 0, 0)
            }
            detail.addView(text(entry.source.ifBlank { "歌词源" }, 12f).apply {
                setTextColor(palette.onSurface)
            }, LinearLayout.LayoutParams(0, -2, 1f))
            detail.addView(text(formatOffset(entry.offsetMs), 14f).apply {
                setTextColor(palette.primary)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            })
            panel.addView(detail)
            panel.addView(button("删除这条记忆") { delete(entry) }.apply {
                setTextColor(palette.error)
            })
            content.addView(panel)
        }
    }

    private fun readEntries(): List<Entry> {
        val index = runCatching {
            JSONObject(prefs.getString(LyricsOverlayService.PREF_LYRIC_OFFSET_INDEX, "{}").orEmpty().ifBlank { "{}" })
        }.getOrDefault(JSONObject())
        return index.keys().asSequence().mapNotNull { id ->
            val value = index.optJSONObject(id) ?: return@mapNotNull null
            val identity = value.optString("identity")
            val fallback = identity.split('\u0000', limit = 2)
            Entry(
                id = id,
                title = value.optString("title").ifBlank { fallback.getOrNull(0).orEmpty() },
                artist = value.optString("artist").ifBlank { fallback.getOrNull(1).orEmpty() },
                source = value.optString("source"),
                offsetMs = value.optInt("offsetMs", 0),
                updatedAt = value.optLong("updatedAt", 0)
            ).takeIf { it.offsetMs != 0 }
        }.sortedByDescending { it.updatedAt }.toList()
    }

    private fun delete(entry: Entry) {
        val key = LyricsOverlayService.PREF_LYRIC_OFFSET_ENTRY_PREFIX + entry.id
        removeIndexEntry(entry.id, key)
        if (LyricsOverlayService.isRunning) {
            startService(Intent(this, LyricsOverlayService::class.java).apply {
                action = LyricsOverlayService.ACTION_DELETE_LYRIC_OFFSET_MEMORY
                putExtra(LyricsOverlayService.EXTRA_LYRIC_OFFSET_MEMORY_KEY, key)
            })
        }
        render()
    }

    private fun removeIndexEntry(id: String, preferenceKey: String) {
        val index = runCatching {
            JSONObject(prefs.getString(LyricsOverlayService.PREF_LYRIC_OFFSET_INDEX, "{}").orEmpty().ifBlank { "{}" })
        }.getOrDefault(JSONObject())
        index.remove(id)
        prefs.edit().remove(preferenceKey)
            .putString(LyricsOverlayService.PREF_LYRIC_OFFSET_INDEX, index.toString()).apply()
    }

    private fun clearAll() {
        val editor = prefs.edit()
        prefs.all.keys.filter { it.startsWith(LyricsOverlayService.PREF_LYRIC_OFFSET_ENTRY_PREFIX) }
            .forEach { editor.remove(it) }
        editor.remove(LyricsOverlayService.PREF_LYRIC_OFFSET_INDEX)
            .putInt(LyricsOverlayService.PREF_LYRIC_OFFSET_MS, 0).apply()
        if (LyricsOverlayService.isRunning) {
            startService(Intent(this, LyricsOverlayService::class.java).apply {
                action = LyricsOverlayService.ACTION_CLEAR_LYRIC_OFFSET_MEMORIES
            })
        }
        render()
    }

    private fun showClearDialog() {
        val dialog = Dialog(this)
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(18))
            background = palette.roundedBox(palette.surfaceContainerHigh, 24f, palette.outlineVariant)
            addView(text("重置全部偏移？", 20f).apply {
                setTextColor(palette.onSurface)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            })
            addView(text("所有歌曲和歌词源都会恢复为 +0.0s。", 12f).apply {
                setTextColor(palette.onSurfaceVariant); setPadding(0, dp(4), 0, dp(8))
            })
            addView(button("确认重置", primary = true) { dialog.dismiss(); clearAll() })
            addView(button("取消") { dialog.dismiss() })
        }
        dialog.setContentView(panel)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setDimAmount(0.55f)
            addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        }
        dialog.show()
        dialog.window?.attributes = dialog.window?.attributes?.apply {
            width = minOf(dp(500), resources.displayMetrics.widthPixels - dp(36))
        }
    }

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(18), dp(14), dp(18), dp(16))
        background = palette.roundedBox(palette.surfaceContainerLow, 20f, palette.outlineVariant)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) }
    }

    private fun text(value: String, size: Float) = TextView(this).apply {
        text = value
        textSize = size
        includeFontPadding = false
    }

    private fun button(value: String, primary: Boolean = false, action: () -> Unit): Button = MaterialButton(this).apply {
        text = value
        isAllCaps = false
        cornerRadius = dp(14)
        setBackgroundColor(if (primary) palette.primary else palette.surfaceContainerHigh)
        setTextColor(if (primary) palette.onPrimary else palette.onSurface)
        layoutParams = LinearLayout.LayoutParams(-1, dp(46)).apply { topMargin = dp(8) }
        setOnClickListener { action() }
    }

    private fun formatOffset(value: Int): String =
        String.format(Locale.ROOT, "%+.1fs", value / 1000f)

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
