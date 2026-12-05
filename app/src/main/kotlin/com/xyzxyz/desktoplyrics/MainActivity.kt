package com.xyzxyz.desktoplyrics

import android.Manifest
import android.app.Dialog
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.View
import android.widget.Button
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.slider.Slider
import com.google.android.material.tabs.TabLayout
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity() {

    private val overlayPrefs by lazy {
        getSharedPreferences(LyricsOverlayService.PREFS_NAME, Context.MODE_PRIVATE)
    }
    private val updatePrefs by lazy {
        getSharedPreferences("update_check_v1", Context.MODE_PRIVATE)
    }

    private lateinit var mainTabs: TabLayout
    private lateinit var tabLyricsScroll: View
    private lateinit var tabSystemScroll: View

    private lateinit var btnOverlay: MaterialButton
    private lateinit var btnStopService: MaterialButton
    private lateinit var tvOverlayStatus: TextView
    private lateinit var tvRuntimeBadge: TextView

    private lateinit var tabModeTarget: TabLayout
    private lateinit var tvModeTargetHint: TextView
    private lateinit var sliderWidth: Slider
    private lateinit var tvWidthValue: TextView
    private lateinit var sliderHeight: Slider
    private lateinit var tvHeightValue: TextView
    private lateinit var switchSizeLocked: MaterialSwitch
    private lateinit var btnResetSize: MaterialButton

    private lateinit var groupBackgroundMode: MaterialButtonToggleGroup
    private lateinit var layoutBackgroundOpacity: View
    private lateinit var sliderBgOpacity: Slider
    private lateinit var tvBgOpacityValue: TextView
    private lateinit var layoutSolidBgColor: View
    private lateinit var groupSolidColor: MaterialButtonToggleGroup
    private lateinit var btnSolidColorCustom: MaterialButton

    private lateinit var sliderFontSize: Slider
    private lateinit var fontSizeValue: TextView
    private lateinit var groupLyricColor: MaterialButtonToggleGroup
    private lateinit var switchLyricStroke: MaterialSwitch
    private lateinit var lyricColorCustom: MaterialButton

    private lateinit var groupDefaultSource: MaterialButtonToggleGroup
    private lateinit var groupTranslationMode: MaterialButtonToggleGroup
    private lateinit var switchPronunciation: MaterialSwitch
    private lateinit var sliderLyricOffset: Slider
    private lateinit var lyricOffsetValue: TextView

    private lateinit var switchAutoOpen: MaterialSwitch
    private lateinit var switchAutoHidePause: MaterialSwitch

    private lateinit var btnListenerPermission: MaterialButton
    private lateinit var btnOverlayPermission: MaterialButton
    private lateinit var btnNotificationPermission: MaterialButton
    private lateinit var groupThemeMode: MaterialButtonToggleGroup

    private lateinit var updateNoticePanel: View
    private lateinit var updateNoticeTitle: TextView
    private lateinit var updateNoticeSummary: TextView
    private lateinit var updateViewButton: MaterialButton
    private lateinit var updateLaterButton: MaterialButton
    private lateinit var updateIgnoreButton: MaterialButton
    private lateinit var versionCheckButton: MaterialButton

    private var availableRelease: UpdateChecker.Release? = null
    private var settingsTargetIsCompact = false
    private var overlayStateReceiverRegistered = false
    private var suppressControlCallbacks = false
    private var isTrackingSizeSlider = false
    private var autoStartedOnLaunch = false
    private var userStoppedServiceInSession = false

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        updateOverlayUi()
    }

    private val overlayStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == LyricsOverlayService.ACTION_STATE_CHANGED &&
                ::tvOverlayStatus.isInitialized
            ) {
                updateOverlayUi()
                if (!isTrackingSizeSlider) {
                    suppressControlCallbacks = true
                    try {
                        updateWidthUi()
                        updateHeightUi()
                        updateSizeLockUi()
                    } finally {
                        suppressControlCallbacks = false
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        AppThemeManager.apply(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        bindViews()
        setupTopTabs()
        setupOverlayControls()
        setupModeTargetControls()
        setupCommonLyricControls()
        setupSystemTabControls()

        syncAllUiFromPrefs()
        checkForUpdates(manual = false)

        if (savedInstanceState == null) {
            maybeAutoStartMonitoring()
        }
    }

    private fun bindViews() {
        mainTabs = findViewById(R.id.main_tabs)
        tabLyricsScroll = findViewById(R.id.tab_lyrics_scroll)
        tabSystemScroll = findViewById(R.id.tab_system_scroll)

        btnOverlay = findViewById(R.id.btn_overlay)
        btnStopService = findViewById(R.id.btn_stop_service)
        tvOverlayStatus = findViewById(R.id.tv_overlay_status)
        tvRuntimeBadge = findViewById(R.id.tv_runtime_badge)

        tabModeTarget = findViewById(R.id.tab_mode_target)
        tvModeTargetHint = findViewById(R.id.tv_mode_target_hint)
        sliderWidth = findViewById(R.id.slider_width)
        tvWidthValue = findViewById(R.id.tv_width_value)
        sliderHeight = findViewById(R.id.slider_height)
        tvHeightValue = findViewById(R.id.tv_height_value)
        switchSizeLocked = findViewById(R.id.switch_size_locked)
        btnResetSize = findViewById(R.id.btn_reset_size)

        groupBackgroundMode = findViewById(R.id.group_background_mode)
        layoutBackgroundOpacity = findViewById(R.id.layout_background_opacity)
        sliderBgOpacity = findViewById(R.id.slider_bg_opacity)
        tvBgOpacityValue = findViewById(R.id.tv_bg_opacity_value)
        layoutSolidBgColor = findViewById(R.id.layout_solid_bg_color)
        groupSolidColor = findViewById(R.id.group_solid_color)
        btnSolidColorCustom = findViewById(R.id.btn_solid_color_custom)

        sliderFontSize = findViewById(R.id.slider_font_size)
        fontSizeValue = findViewById(R.id.font_size_value)
        groupLyricColor = findViewById(R.id.group_lyric_color)
        switchLyricStroke = findViewById(R.id.switch_lyric_stroke)
        lyricColorCustom = findViewById(R.id.lyric_color_custom)

        groupDefaultSource = findViewById(R.id.group_default_source)
        groupTranslationMode = findViewById(R.id.group_translation_mode)
        switchPronunciation = findViewById(R.id.switch_pronunciation)
        sliderLyricOffset = findViewById(R.id.slider_lyric_offset)
        lyricOffsetValue = findViewById(R.id.lyric_offset_value)

        switchAutoOpen = findViewById(R.id.switch_auto_open)
        switchAutoHidePause = findViewById(R.id.switch_auto_hide_pause)

        btnListenerPermission = findViewById(R.id.btn_listener_permission)
        btnOverlayPermission = findViewById(R.id.btn_overlay_permission)
        btnNotificationPermission = findViewById(R.id.btn_notification_permission)
        groupThemeMode = findViewById(R.id.group_theme_mode)

        updateNoticePanel = findViewById(R.id.update_notice_panel)
        updateNoticeTitle = findViewById(R.id.update_notice_title)
        updateNoticeSummary = findViewById(R.id.update_notice_summary)
        updateViewButton = findViewById(R.id.update_view_button)
        updateLaterButton = findViewById(R.id.update_later_button)
        updateIgnoreButton = findViewById(R.id.update_ignore_button)
        versionCheckButton = findViewById(R.id.version_check_button)
    }

    private fun setupTopTabs() {
        mainTabs.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                val showSystem = tab.position == 1
                tabLyricsScroll.visibility = if (showSystem) View.GONE else View.VISIBLE
                tabSystemScroll.visibility = if (showSystem) View.VISIBLE else View.GONE
            }

            override fun onTabUnselected(tab: TabLayout.Tab) = Unit
            override fun onTabReselected(tab: TabLayout.Tab) = Unit
        })
    }

    private fun setupOverlayControls() {
        btnOverlay.setOnClickListener {
            val running = LyricsOverlayService.isRunning
            val visible = LyricsOverlayService.isOverlayVisible
            if (running && visible) {
                userStoppedServiceInSession = true
                stopService(Intent(this, LyricsOverlayService::class.java).apply {
                    action = LyricsOverlayService.ACTION_STOP
                })
                btnOverlay.postDelayed({ updateOverlayUi() }, 220)
                return@setOnClickListener
            }
            if (running && !visible) {
                userStoppedServiceInSession = false
                ContextCompat.startForegroundService(
                    this,
                    Intent(this, LyricsOverlayService::class.java).apply {
                        action = LyricsOverlayService.ACTION_FORCE_SHOW
                    }
                )
                btnOverlay.postDelayed({ updateOverlayUi() }, 180)
                return@setOnClickListener
            }

            if (!hasNotificationListenerAccess()) {
                Toast.makeText(this, "请先授予通知使用权，用于读取 MediaSession", Toast.LENGTH_LONG).show()
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                return@setOnClickListener
            }
            if (!hasOverlayPermission()) {
                Toast.makeText(this, "请先允许显示悬浮窗", Toast.LENGTH_LONG).show()
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
                return@setOnClickListener
            }
            userStoppedServiceInSession = false
            startLyricsOverlay(forceShow = true)
        }

        btnStopService.setOnClickListener {
            userStoppedServiceInSession = true
            stopService(Intent(this, LyricsOverlayService::class.java).apply {
                action = LyricsOverlayService.ACTION_STOP
            })
            btnOverlay.postDelayed({ updateOverlayUi() }, 220)
        }
    }

    private fun setupModeTargetControls() {
        tabModeTarget.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                setSettingsTarget(tab.position == 1)
            }

            override fun onTabUnselected(tab: TabLayout.Tab) = Unit
            override fun onTabReselected(tab: TabLayout.Tab) = Unit
        })

        val sizeSliderTouchListener = object : Slider.OnSliderTouchListener {
            override fun onStartTrackingTouch(slider: Slider) {
                isTrackingSizeSlider = true
            }

            override fun onStopTrackingTouch(slider: Slider) {
                isTrackingSizeSlider = false
            }
        }

        sliderWidth.addOnSliderTouchListener(sizeSliderTouchListener)
        sliderWidth.addOnChangeListener { _, value, fromUser ->
            if (!fromUser || suppressControlCallbacks) return@addOnChangeListener
            setTargetWidthPercent(value.roundToInt())
        }

        sliderHeight.addOnSliderTouchListener(sizeSliderTouchListener)
        sliderHeight.addOnChangeListener { _, value, fromUser ->
            if (!fromUser || suppressControlCallbacks) return@addOnChangeListener
            setTargetHeightValue(value.roundToInt())
        }

        switchSizeLocked.setOnCheckedChangeListener { _, isChecked ->
            if (suppressControlCallbacks) return@setOnCheckedChangeListener
            setTargetSizeLocked(isChecked)
        }

        btnResetSize.setOnClickListener {
            resetTargetModeSize()
        }

        groupBackgroundMode.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked || suppressControlCallbacks) return@addOnButtonCheckedListener
            val mode = when (checkedId) {
                R.id.bg_mode_transparent -> LyricsOverlayService.BACKGROUND_TRANSPARENT
                R.id.bg_mode_low -> LyricsOverlayService.BACKGROUND_LOW
                R.id.bg_mode_medium -> LyricsOverlayService.BACKGROUND_MEDIUM
                R.id.bg_mode_solid -> LyricsOverlayService.BACKGROUND_SOLID
                else -> LyricsOverlayService.BACKGROUND_HIGH
            }
            setBackgroundMode(mode)
        }

        sliderBgOpacity.addOnChangeListener { _, value, fromUser ->
            if (!fromUser || suppressControlCallbacks) return@addOnChangeListener
            setBackgroundOpacity(value.roundToInt())
        }

        groupSolidColor.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked || suppressControlCallbacks) return@addOnButtonCheckedListener
            val color = when (checkedId) {
                R.id.solid_color_black -> "#121212"
                R.id.solid_color_gray -> "#262626"
                R.id.solid_color_white -> "#FFFFFF"
                R.id.solid_color_orange -> "#E65100"
                else -> return@addOnButtonCheckedListener
            }
            setSolidBackgroundColor(color)
        }
        btnSolidColorCustom.setOnClickListener { showSolidColorPickerDialog() }

        sliderFontSize.valueFrom = LyricsOverlayService.FONT_SCALE_MIN_PERCENT.toFloat()
        sliderFontSize.valueTo = LyricsOverlayService.FONT_SCALE_MAX_PERCENT.toFloat()
        sliderFontSize.addOnChangeListener { _, value, fromUser ->
            val percent = value.roundToInt()
            fontSizeValue.text = "$percent%"
            if (fromUser && !suppressControlCallbacks) setFontScale(percent)
        }

        groupLyricColor.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked || suppressControlCallbacks) return@addOnButtonCheckedListener
            val color = when (checkedId) {
                R.id.lyric_color_white -> "#FFFFFF"
                R.id.lyric_color_blue -> "#9FD8FF"
                R.id.lyric_color_black -> "#111111"
                R.id.lyric_color_pink -> "#FFB6D5"
                else -> return@addOnButtonCheckedListener
            }
            setLyricColor(color)
        }
        lyricColorCustom.setOnClickListener { showLyricColorPickerDialog() }

        switchLyricStroke.setOnCheckedChangeListener { _, isChecked ->
            if (suppressControlCallbacks) return@setOnCheckedChangeListener
            overlayPrefs.edit().putBoolean(strokePreferenceKey(), isChecked).apply()
            refreshReadingOptions()
        }
    }

    private fun setupCommonLyricControls() {
        groupDefaultSource.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked || suppressControlCallbacks) return@addOnButtonCheckedListener
            val source = when (checkedId) {
                R.id.source_qq -> LyricsOverlayService.SOURCE_QQ
                R.id.source_netease -> LyricsOverlayService.SOURCE_NETEASE
                R.id.source_lrclib -> LyricsOverlayService.SOURCE_LRCLIB
                else -> LyricsOverlayService.DEFAULT_SOURCE_AUTO
            }
            overlayPrefs.edit().putString(LyricsOverlayService.PREF_DEFAULT_LYRIC_SOURCE, source).apply()
            if (LyricsOverlayService.isRunning) {
                startService(Intent(this, LyricsOverlayService::class.java).apply {
                    action = LyricsOverlayService.ACTION_SET_DEFAULT_LYRIC_SOURCE
                    putExtra(LyricsOverlayService.EXTRA_DEFAULT_LYRIC_SOURCE, source)
                })
            }
        }

        groupTranslationMode.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked || suppressControlCallbacks) return@addOnButtonCheckedListener
            val mode = when (checkedId) {
                R.id.translation_original -> LyricsOverlayService.TRANSLATION_ORIGINAL
                R.id.translation_translated -> LyricsOverlayService.TRANSLATION_TRANSLATED
                else -> LyricsOverlayService.TRANSLATION_BILINGUAL
            }
            setTranslationMode(mode)
        }

        switchPronunciation.setOnCheckedChangeListener { _, isChecked ->
            if (suppressControlCallbacks) return@setOnCheckedChangeListener
            overlayPrefs.edit().putBoolean(LyricsOverlayService.PREF_PRONUNCIATION_ENABLED, isChecked).apply()
            refreshReadingOptions()
        }

        findViewById<MaterialButton>(R.id.btn_supplement_translation).setOnClickListener {
            startActivity(Intent(this, TranslationSettingsActivity::class.java))
        }
        findViewById<MaterialButton>(R.id.btn_manage_lyric_sources).setOnClickListener {
            startActivity(Intent(this, LyricSourceManagerActivity::class.java))
        }
        findViewById<MaterialButton>(R.id.btn_manage_lyric_offsets).setOnClickListener {
            startActivity(Intent(this, LyricOffsetMemoryActivity::class.java))
        }

        sliderLyricOffset.addOnChangeListener { _, value, fromUser ->
            val offsetMs = (value.roundToInt() * 100).coerceIn(
                LyricsOverlayService.LYRIC_OFFSET_MIN_MS,
                LyricsOverlayService.LYRIC_OFFSET_MAX_MS
            )
            lyricOffsetValue.text = formatOffset(offsetMs)
            if (fromUser && !suppressControlCallbacks) setLyricOffset(offsetMs)
        }

        switchAutoOpen.setOnCheckedChangeListener { _, isChecked ->
            if (suppressControlCallbacks) return@setOnCheckedChangeListener
            overlayPrefs.edit().putBoolean(LyricsOverlayService.PREF_AUTO_OPEN_ON_LAUNCH, isChecked).apply()
        }

        switchAutoHidePause.setOnCheckedChangeListener { _, isChecked ->
            if (suppressControlCallbacks) return@setOnCheckedChangeListener
            overlayPrefs.edit().putBoolean(LyricsOverlayService.PREF_AUTO_HIDE_ON_PAUSE, isChecked).apply()
            if (LyricsOverlayService.isRunning) {
                startService(Intent(this, LyricsOverlayService::class.java).apply {
                    action = LyricsOverlayService.ACTION_SET_AUTO_HIDE_ON_PAUSE
                    putExtra(LyricsOverlayService.EXTRA_AUTO_HIDE_ON_PAUSE, isChecked)
                })
            }
        }
    }

    private fun setupSystemTabControls() {
        btnListenerPermission.setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }

        btnOverlayPermission.setOnClickListener {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
        }

        btnNotificationPermission.setOnClickListener {
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                })
            }
        }

        findViewById<MaterialButton>(R.id.btn_add_quick_tile).setOnClickListener {
            if (Build.VERSION.SDK_INT >= 33) {
                getSystemService(android.app.StatusBarManager::class.java).requestAddTileService(
                    ComponentName(this, LyricsTileService::class.java),
                    "桌面歌词",
                    android.graphics.drawable.Icon.createWithResource(this, R.drawable.ic_lyrics_tile),
                    mainExecutor
                ) { result ->
                    runOnUiThread {
                        val message = when (result) {
                            android.app.StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "已添加桌面歌词快捷磁贴"
                            android.app.StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "快捷磁贴已添加"
                            else -> "可在下拉快捷面板的编辑页面添加“桌面歌词”"
                        }
                        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                    }
                }
            } else {
                Toast.makeText(this, "下拉快捷面板，点击编辑，将“桌面歌词”拖入面板", Toast.LENGTH_LONG).show()
            }
        }

        findViewById<MaterialButton>(R.id.btn_add_launcher_shortcut).setOnClickListener {
            if (ShortcutManagerCompat.isRequestPinShortcutSupported(this)) {
                val launchIntent = Intent(this, StartLyricsShortcutActivity::class.java).apply {
                    action = StartLyricsShortcutActivity.ACTION_SHORTCUT_OPEN_LYRICS
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                val info = ShortcutInfoCompat.Builder(this, "start_desktop_lyrics")
                    .setShortLabel(getString(R.string.shortcut_start_lyrics_label))
                    .setLongLabel(getString(R.string.shortcut_start_lyrics_label))
                    .setIcon(IconCompat.createWithResource(this, R.mipmap.ic_launcher))
                    .setIntent(launchIntent)
                    .build()
                ShortcutManagerCompat.requestPinShortcut(this, info, null)
                Toast.makeText(this, "已请求创建桌面快捷方式（如支持）", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(
                    this,
                    "当前桌面不支持自动固定，请在嘟嘟桌面/启动器添加快捷方式选择“开启桌面歌词”",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

        groupThemeMode.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked || suppressControlCallbacks) return@addOnButtonCheckedListener
            val mode = when (checkedId) {
                R.id.theme_light -> AppThemeManager.THEME_LIGHT
                R.id.theme_dark -> AppThemeManager.THEME_DARK
                else -> AppThemeManager.THEME_SYSTEM
            }
            if (mode != AppThemeManager.currentMode(this)) {
                AppThemeManager.setMode(this, mode)
            }
        }

        versionCheckButton.text = "当前版本 $currentVersionName · 检查更新"
        versionCheckButton.setOnClickListener { checkForUpdates(manual = true) }
        updateViewButton.setOnClickListener {
            val url = availableRelease?.pageUrl ?: UpdateChecker.RELEASES_LATEST_URL
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
        updateLaterButton.setOnClickListener { updateNoticePanel.visibility = View.GONE }
        updateIgnoreButton.setOnClickListener {
            availableRelease?.tag?.let {
                updatePrefs.edit().putString(PREF_IGNORED_RELEASE, it).apply()
            }
            updateNoticePanel.visibility = View.GONE
            Toast.makeText(this, "已忽略此版本，后续新版本仍会提醒", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onStart() {
        super.onStart()
        if (!overlayStateReceiverRegistered) {
            ContextCompat.registerReceiver(
                this,
                overlayStateReceiver,
                IntentFilter(LyricsOverlayService.ACTION_STATE_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            overlayStateReceiverRegistered = true
        }
        updateOverlayUi()
    }

    override fun onStop() {
        if (overlayStateReceiverRegistered) {
            unregisterReceiver(overlayStateReceiver)
            overlayStateReceiverRegistered = false
        }
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        syncAllUiFromPrefs()
        maybeAutoStartMonitoring()
    }

    private fun maybeAutoStartMonitoring() {
        if (autoStartedOnLaunch || userStoppedServiceInSession) return
        if (!overlayPrefs.getBoolean(
                LyricsOverlayService.PREF_AUTO_OPEN_ON_LAUNCH,
                LyricsOverlayService.DEFAULT_AUTO_OPEN_ON_LAUNCH
            )
        ) {
            return
        }
        if (LyricsOverlayService.isRunning) {
            autoStartedOnLaunch = true
            return
        }
        if (!hasNotificationListenerAccess() || !hasOverlayPermission()) return
        autoStartedOnLaunch = true
        val autoHide = overlayPrefs.getBoolean(
            LyricsOverlayService.PREF_AUTO_HIDE_ON_PAUSE,
            LyricsOverlayService.DEFAULT_AUTO_HIDE_ON_PAUSE
        )
        startLyricsOverlay(forceShow = !autoHide)
    }

    private fun syncAllUiFromPrefs() {
        suppressControlCallbacks = true
        try {
            updateOverlayUi()
            updateSettingsTargetUi()
            updateWidthUi()
            updateHeightUi()
            updateSizeLockUi()
            updateBackgroundModeUi()
            updateBackgroundOpacityUi()
            updateSolidColorUi()
            updateFontSizeUi()
            updateLyricColorUi()
            updateStrokeAndPronunciationUi()
            updateDefaultSourceUi()
            updateTranslationModeUi()
            updateLyricOffsetUi()
            updateBehaviorSwitchesUi()
            updateThemeModeUi()
        } finally {
            suppressControlCallbacks = false
        }
    }

    private fun startLyricsOverlay(forceShow: Boolean) {
        runCatching {
            ContextCompat.startForegroundService(
                this,
                Intent(this, LyricsOverlayService::class.java).apply {
                    action = LyricsOverlayService.ACTION_START
                    putExtra(LyricsOverlayService.EXTRA_FORCE_SHOW, forceShow)
                }
            )
        }
        btnOverlay.postDelayed({ updateOverlayUi() }, 220)
    }

    private fun hasNotificationListenerAccess(): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)

    private fun hasOverlayPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)

    private fun hasPostNotificationAccess(): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun setSettingsTarget(compact: Boolean) {
        if (settingsTargetIsCompact == compact) return
        settingsTargetIsCompact = compact
        suppressControlCallbacks = true
        try {
            updateSettingsTargetUi()
            updateWidthUi()
            updateHeightUi()
            updateSizeLockUi()
            updateBackgroundModeUi()
            updateBackgroundOpacityUi()
            updateSolidColorUi()
            updateFontSizeUi()
            updateLyricColorUi()
            updateStrokeAndPronunciationUi()
        } finally {
            suppressControlCallbacks = false
        }
    }

    private fun updateSettingsTargetUi() {
        val targetIndex = if (settingsTargetIsCompact) 1 else 0
        if (tabModeTarget.selectedTabPosition != targetIndex) {
            tabModeTarget.getTabAt(targetIndex)?.select()
        }
        tvModeTargetHint.text = if (settingsTargetIsCompact) {
            "当前正在配置【折叠模式】参数（与展开模式互不影响）"
        } else {
            "当前正在配置【展开模式】参数（与折叠模式互不影响）"
        }
    }

    private fun screenWidthPx(): Int = max(1, resources.displayMetrics.widthPixels)

    private fun screenHeightPx(): Int = max(1, resources.displayMetrics.heightPixels)

    private fun minWidthPercent(): Int {
        val minPx = (220 * resources.displayMetrics.density).roundToInt()
        return max(25, ((minPx * 100f) / screenWidthPx()).roundToInt()).coerceIn(25, 90)
    }

    private fun minExpandedHeightPercent(): Int {
        val minPx = (LyricsOverlayService.EXPANDED_MIN_HEIGHT_DP * resources.displayMetrics.density).roundToInt()
        return max(18, ((minPx * 100f) / screenHeightPx()).roundToInt()).coerceIn(18, 90)
    }

    private fun widthPreferenceKey(): String = if (settingsTargetIsCompact) {
        LyricsOverlayService.PREF_COMPACT_WIDTH
    } else LyricsOverlayService.PREF_EXPANDED_WIDTH

    private fun heightPreferenceKey(): String = if (settingsTargetIsCompact) {
        LyricsOverlayService.PREF_COMPACT_HEIGHT
    } else LyricsOverlayService.PREF_EXPANDED_HEIGHT

    private fun sizeLockedPreferenceKey(): String = if (settingsTargetIsCompact) {
        LyricsOverlayService.PREF_SIZE_LOCKED_COMPACT
    } else LyricsOverlayService.PREF_SIZE_LOCKED_EXPANDED

    private fun defaultWidthPx(compact: Boolean): Int {
        val sw = screenWidthPx()
        val density = resources.displayMetrics.density
        return if (compact) {
            LyricsOverlayService.defaultCompactWidthPx(sw, density)
        } else {
            LyricsOverlayService.defaultExpandedWidthPx(sw, density)
        }
    }

    private fun defaultHeightPx(compact: Boolean): Int {
        val density = resources.displayMetrics.density
        return if (compact) {
            val scale = overlayPrefs.getInt(
                LyricsOverlayService.PREF_FONT_SCALE_COMPACT_PERCENT,
                expandedFontScale()
            ).coerceIn(
                LyricsOverlayService.FONT_SCALE_MIN_PERCENT,
                LyricsOverlayService.FONT_SCALE_MAX_PERCENT
            )
            LyricsOverlayService.defaultCompactHeightPx(scale, density)
        } else {
            LyricsOverlayService.defaultExpandedHeightPx(screenHeightPx(), density)
        }
    }

    private fun setTargetWidthPercent(percent: Int) {
        if (overlayPrefs.getBoolean(sizeLockedPreferenceKey(), false)) return
        val minPct = minWidthPercent()
        val normalizedPct = percent.coerceIn(minPct, 100)
        val widthPx = (screenWidthPx() * (normalizedPct / 100f)).roundToInt()
        overlayPrefs.edit().putInt(widthPreferenceKey(), widthPx).apply()
        tvWidthValue.text = "$normalizedPct% · ${widthPx}px"
        if (LyricsOverlayService.isRunning) {
            startService(Intent(this, LyricsOverlayService::class.java).apply {
                action = LyricsOverlayService.ACTION_SET_WIDTH
                putExtra(LyricsOverlayService.EXTRA_WIDTH_PX, widthPx)
                putExtra(LyricsOverlayService.EXTRA_TARGET_COMPACT, settingsTargetIsCompact)
            })
        }
    }

    private fun updateWidthUi() {
        val minPct = minWidthPercent()
        val targetFrom = minPct.toFloat()
        val targetTo = 100f
        if (targetTo > sliderWidth.valueTo) {
            sliderWidth.valueTo = targetTo
            sliderWidth.valueFrom = targetFrom
        } else {
            sliderWidth.valueFrom = targetFrom
            sliderWidth.valueTo = targetTo
        }
        val storedPx = overlayPrefs.getInt(widthPreferenceKey(), defaultWidthPx(settingsTargetIsCompact))
        val pct = ((storedPx * 100f) / screenWidthPx()).roundToInt().coerceIn(minPct, 100)
        sliderWidth.value = pct.toFloat()
        tvWidthValue.text = "$pct% · ${storedPx}px"
    }

    private fun setTargetHeightValue(value: Int) {
        if (overlayPrefs.getBoolean(sizeLockedPreferenceKey(), false)) return
        val density = resources.displayMetrics.density
        val heightPx = if (settingsTargetIsCompact) {
            val scale = overlayPrefs.getInt(
                LyricsOverlayService.PREF_FONT_SCALE_COMPACT_PERCENT,
                expandedFontScale()
            ).coerceIn(
                LyricsOverlayService.FONT_SCALE_MIN_PERCENT,
                LyricsOverlayService.FONT_SCALE_MAX_PERCENT
            )
            val minDp = LyricsOverlayService.compactMinimumHeightDp(scale)
            val dp = value.coerceIn(minDp, LyricsOverlayService.COMPACT_MAX_HEIGHT_DP)
            tvHeightValue.text = "${dp}dp · ${(dp * density).roundToInt()}px"
            (dp * density).roundToInt()
        } else {
            val minPct = minExpandedHeightPercent()
            val pct = value.coerceIn(minPct, 100)
            val px = (screenHeightPx() * (pct / 100f)).roundToInt()
            tvHeightValue.text = "$pct% · ${px}px"
            px
        }
        overlayPrefs.edit().putInt(heightPreferenceKey(), heightPx).apply()
        if (LyricsOverlayService.isRunning) {
            startService(Intent(this, LyricsOverlayService::class.java).apply {
                action = LyricsOverlayService.ACTION_SET_HEIGHT
                putExtra(LyricsOverlayService.EXTRA_HEIGHT_PX, heightPx)
                putExtra(LyricsOverlayService.EXTRA_TARGET_COMPACT, settingsTargetIsCompact)
            })
        }
    }

    private fun updateHeightUi() {
        val density = resources.displayMetrics.density
        if (settingsTargetIsCompact) {
            val scale = overlayPrefs.getInt(
                LyricsOverlayService.PREF_FONT_SCALE_COMPACT_PERCENT,
                expandedFontScale()
            ).coerceIn(
                LyricsOverlayService.FONT_SCALE_MIN_PERCENT,
                LyricsOverlayService.FONT_SCALE_MAX_PERCENT
            )
            val minDp = LyricsOverlayService.compactMinimumHeightDp(scale)
            val maxDp = LyricsOverlayService.COMPACT_MAX_HEIGHT_DP
            val targetFrom = minDp.toFloat()
            val targetTo = maxDp.toFloat()
            if (targetTo > sliderHeight.valueTo) {
                sliderHeight.valueTo = targetTo
                sliderHeight.valueFrom = targetFrom
            } else {
                sliderHeight.valueFrom = targetFrom
                sliderHeight.valueTo = targetTo
            }
            val storedPx = overlayPrefs.getInt(heightPreferenceKey(), defaultHeightPx(true))
            val dp = (storedPx / max(0.5f, density)).roundToInt().coerceIn(minDp, maxDp)
            sliderHeight.value = dp.toFloat()
            tvHeightValue.text = "${dp}dp · ${storedPx}px"
        } else {
            val minPct = minExpandedHeightPercent()
            val targetFrom = minPct.toFloat()
            val targetTo = 100f
            if (targetTo > sliderHeight.valueTo) {
                sliderHeight.valueTo = targetTo
                sliderHeight.valueFrom = targetFrom
            } else {
                sliderHeight.valueFrom = targetFrom
                sliderHeight.valueTo = targetTo
            }
            val storedPx = overlayPrefs.getInt(heightPreferenceKey(), defaultHeightPx(false))
            val pct = ((storedPx * 100f) / screenHeightPx()).roundToInt().coerceIn(minPct, 100)
            sliderHeight.value = pct.toFloat()
            tvHeightValue.text = "$pct% · ${storedPx}px"
        }
    }

    private fun setTargetSizeLocked(locked: Boolean) {
        overlayPrefs.edit().putBoolean(sizeLockedPreferenceKey(), locked).apply()
        updateSizeLockUi()
        if (LyricsOverlayService.isRunning) {
            startService(Intent(this, LyricsOverlayService::class.java).apply {
                action = LyricsOverlayService.ACTION_SET_SIZE_LOCKED
                putExtra(LyricsOverlayService.EXTRA_SIZE_LOCKED, locked)
                putExtra(LyricsOverlayService.EXTRA_TARGET_COMPACT, settingsTargetIsCompact)
            })
        }
    }

    private fun updateSizeLockUi() {
        val locked = overlayPrefs.getBoolean(sizeLockedPreferenceKey(), false)
        if (switchSizeLocked.isChecked != locked) {
            switchSizeLocked.isChecked = locked
        }
        sliderWidth.isEnabled = !locked
        sliderHeight.isEnabled = !locked
    }

    private fun resetTargetModeSize() {
        val widthPx = defaultWidthPx(settingsTargetIsCompact)
        val heightPx = defaultHeightPx(settingsTargetIsCompact)
        overlayPrefs.edit()
            .putInt(widthPreferenceKey(), widthPx)
            .putInt(heightPreferenceKey(), heightPx)
            .apply()
        suppressControlCallbacks = true
        try {
            updateWidthUi()
            updateHeightUi()
        } finally {
            suppressControlCallbacks = false
        }
        if (LyricsOverlayService.isRunning) {
            startService(Intent(this, LyricsOverlayService::class.java).apply {
                action = LyricsOverlayService.ACTION_RESET_SIZE
                putExtra(LyricsOverlayService.EXTRA_TARGET_COMPACT, settingsTargetIsCompact)
            })
        }
        val modeLabel = if (settingsTargetIsCompact) "折叠模式" else "展开模式"
        Toast.makeText(this, "已复位${modeLabel}默认长宽", Toast.LENGTH_SHORT).show()
    }

    private fun backgroundPreferenceKey(): String = if (settingsTargetIsCompact) {
        LyricsOverlayService.PREF_BACKGROUND_MODE_COMPACT
    } else LyricsOverlayService.PREF_BACKGROUND_MODE

    private fun backgroundOpacityPreferenceKey(): String = if (settingsTargetIsCompact) {
        LyricsOverlayService.PREF_BACKGROUND_TRANSPARENCY_COMPACT
    } else LyricsOverlayService.PREF_BACKGROUND_TRANSPARENCY

    private fun solidColorPreferenceKey(): String = if (settingsTargetIsCompact) {
        LyricsOverlayService.PREF_BACKGROUND_SOLID_COLOR_COMPACT
    } else LyricsOverlayService.PREF_BACKGROUND_SOLID_COLOR

    private fun fontScalePreferenceKey(): String = if (settingsTargetIsCompact) {
        LyricsOverlayService.PREF_FONT_SCALE_COMPACT_PERCENT
    } else LyricsOverlayService.PREF_FONT_SCALE_PERCENT

    private fun lyricColorPreferenceKey(): String = if (settingsTargetIsCompact) {
        LyricsOverlayService.PREF_LYRIC_COLOR_COMPACT
    } else LyricsOverlayService.PREF_LYRIC_COLOR

    private fun strokePreferenceKey(): String = if (settingsTargetIsCompact) {
        LyricsOverlayService.PREF_LYRIC_STROKE_COMPACT
    } else LyricsOverlayService.PREF_LYRIC_STROKE

    private fun expandedBackgroundMode(): String = overlayPrefs.getString(
        LyricsOverlayService.PREF_BACKGROUND_MODE,
        LyricsOverlayService.BACKGROUND_DEFAULT
    ).orEmpty().ifBlank { LyricsOverlayService.BACKGROUND_DEFAULT }

    private fun expandedBackgroundOpacity(): Int = overlayPrefs.getInt(
        LyricsOverlayService.PREF_BACKGROUND_TRANSPARENCY,
        LyricsOverlayService.BACKGROUND_TRANSPARENCY_DEFAULT
    )

    private fun expandedSolidColor(): String = overlayPrefs.getString(
        LyricsOverlayService.PREF_BACKGROUND_SOLID_COLOR,
        LyricsOverlayService.BACKGROUND_SOLID_COLOR_DEFAULT
    ).orEmpty().ifBlank { LyricsOverlayService.BACKGROUND_SOLID_COLOR_DEFAULT }

    private fun expandedFontScale(): Int = overlayPrefs.getInt(
        LyricsOverlayService.PREF_FONT_SCALE_PERCENT,
        LyricsOverlayService.FONT_SCALE_DEFAULT_PERCENT
    )

    private fun expandedLyricColor(): String = overlayPrefs.getString(
        LyricsOverlayService.PREF_LYRIC_COLOR,
        LyricsOverlayService.LYRIC_COLOR_DEFAULT
    ).orEmpty().ifBlank { LyricsOverlayService.LYRIC_COLOR_DEFAULT }

    private fun setBackgroundMode(mode: String) {
        val normalized = when (mode) {
            LyricsOverlayService.BACKGROUND_TRANSPARENT -> LyricsOverlayService.BACKGROUND_TRANSPARENT
            LyricsOverlayService.BACKGROUND_LOW -> LyricsOverlayService.BACKGROUND_LOW
            LyricsOverlayService.BACKGROUND_MEDIUM -> LyricsOverlayService.BACKGROUND_MEDIUM
            LyricsOverlayService.BACKGROUND_SOLID -> LyricsOverlayService.BACKGROUND_SOLID
            else -> LyricsOverlayService.BACKGROUND_HIGH
        }
        overlayPrefs.edit().putString(backgroundPreferenceKey(), normalized).apply()
        updateBackgroundVisibilitySections(normalized)
        if (LyricsOverlayService.isRunning) {
            startService(Intent(this, LyricsOverlayService::class.java).apply {
                action = LyricsOverlayService.ACTION_SET_BACKGROUND
                putExtra(LyricsOverlayService.EXTRA_BACKGROUND_MODE, normalized)
                putExtra(LyricsOverlayService.EXTRA_TARGET_COMPACT, settingsTargetIsCompact)
            })
        }
    }

    private fun updateBackgroundModeUi() {
        val selected = overlayPrefs.getString(backgroundPreferenceKey(), expandedBackgroundMode())
        val checkId = when (selected) {
            LyricsOverlayService.BACKGROUND_TRANSPARENT -> R.id.bg_mode_transparent
            LyricsOverlayService.BACKGROUND_LOW -> R.id.bg_mode_low
            LyricsOverlayService.BACKGROUND_MEDIUM -> R.id.bg_mode_medium
            LyricsOverlayService.BACKGROUND_SOLID -> R.id.bg_mode_solid
            else -> R.id.bg_mode_high
        }
        groupBackgroundMode.check(checkId)
        updateBackgroundVisibilitySections(selected.orEmpty())
    }

    private fun updateBackgroundVisibilitySections(mode: String) {
        layoutBackgroundOpacity.visibility =
            if (mode == LyricsOverlayService.BACKGROUND_TRANSPARENT) View.GONE else View.VISIBLE
        layoutSolidBgColor.visibility =
            if (mode == LyricsOverlayService.BACKGROUND_SOLID) View.VISIBLE else View.GONE
    }

    private fun setBackgroundOpacity(percent: Int) {
        val normalized = percent.coerceIn(
            LyricsOverlayService.BACKGROUND_TRANSPARENCY_MIN,
            LyricsOverlayService.BACKGROUND_TRANSPARENCY_MAX
        )
        overlayPrefs.edit().putInt(backgroundOpacityPreferenceKey(), normalized).apply()
        tvBgOpacityValue.text = "$normalized%"
        if (LyricsOverlayService.isRunning) {
            startService(Intent(this, LyricsOverlayService::class.java).apply {
                action = LyricsOverlayService.ACTION_SET_BACKGROUND_TRANSPARENCY
                putExtra(LyricsOverlayService.EXTRA_BACKGROUND_TRANSPARENCY, normalized)
                putExtra(LyricsOverlayService.EXTRA_TARGET_COMPACT, settingsTargetIsCompact)
            })
        }
    }

    private fun updateBackgroundOpacityUi() {
        val value = overlayPrefs.getInt(backgroundOpacityPreferenceKey(), expandedBackgroundOpacity())
            .coerceIn(
                LyricsOverlayService.BACKGROUND_TRANSPARENCY_MIN,
                LyricsOverlayService.BACKGROUND_TRANSPARENCY_MAX
            )
        sliderBgOpacity.value = value.toFloat()
        tvBgOpacityValue.text = "$value%"
    }

    private fun setSolidBackgroundColor(hex: String) {
        val normalized = hex.uppercase(Locale.ROOT)
        overlayPrefs.edit().putString(solidColorPreferenceKey(), normalized).apply()
        updateSolidColorUi()
        if (LyricsOverlayService.isRunning) {
            startService(Intent(this, LyricsOverlayService::class.java).apply {
                action = LyricsOverlayService.ACTION_SET_BACKGROUND_SOLID_COLOR
                putExtra(LyricsOverlayService.EXTRA_BACKGROUND_SOLID_COLOR, normalized)
                putExtra(LyricsOverlayService.EXTRA_TARGET_COMPACT, settingsTargetIsCompact)
            })
        }
    }

    private fun updateSolidColorUi() {
        val selected = overlayPrefs.getString(solidColorPreferenceKey(), expandedSolidColor())
            .orEmpty().uppercase(Locale.ROOT)
        when (selected) {
            "#121212" -> groupSolidColor.check(R.id.solid_color_black)
            "#262626" -> groupSolidColor.check(R.id.solid_color_gray)
            "#FFFFFF" -> groupSolidColor.check(R.id.solid_color_white)
            "#E65100" -> groupSolidColor.check(R.id.solid_color_orange)
            else -> groupSolidColor.clearChecked()
        }
        val label = "自定义背景色 · $selected"
        btnSolidColorCustom.text = colorSwatchText(label, selected)
    }

    private fun setFontScale(percent: Int) {
        val normalized = percent.coerceIn(
            LyricsOverlayService.FONT_SCALE_MIN_PERCENT,
            LyricsOverlayService.FONT_SCALE_MAX_PERCENT
        )
        val previous = overlayPrefs.getInt(fontScalePreferenceKey(), expandedFontScale()).coerceIn(
            LyricsOverlayService.FONT_SCALE_MIN_PERCENT,
            LyricsOverlayService.FONT_SCALE_MAX_PERCENT
        )
        val editor = overlayPrefs.edit().putInt(fontScalePreferenceKey(), normalized)
        if (settingsTargetIsCompact) {
            val density = resources.displayMetrics.density
            fun minHeightPx(value: Int): Int =
                (LyricsOverlayService.compactMinimumHeightDp(value) * density + 0.5f).toInt()
            val storedHeight = overlayPrefs.getInt("compact_height_v3", (56 * density + 0.5f).toInt())
            val previousMin = minHeightPx(previous)
            val nextMin = minHeightPx(normalized)
            val adjustedHeight = if (storedHeight <= previousMin + (2 * density + 0.5f).toInt()) {
                nextMin
            } else {
                maxOf(storedHeight, nextMin)
            }
            editor.putInt("compact_height_v3", adjustedHeight)
        }
        editor.apply()
        fontSizeValue.text = "$normalized%"
        if (settingsTargetIsCompact) {
            suppressControlCallbacks = true
            try {
                updateHeightUi()
            } finally {
                suppressControlCallbacks = false
            }
        }
        if (LyricsOverlayService.isRunning) {
            startService(Intent(this, LyricsOverlayService::class.java).apply {
                action = LyricsOverlayService.ACTION_SET_FONT_SCALE
                putExtra(LyricsOverlayService.EXTRA_FONT_SCALE_PERCENT, normalized)
                putExtra(LyricsOverlayService.EXTRA_TARGET_COMPACT, settingsTargetIsCompact)
            })
        }
    }

    private fun updateFontSizeUi() {
        val percent = overlayPrefs.getInt(fontScalePreferenceKey(), expandedFontScale()).coerceIn(
            LyricsOverlayService.FONT_SCALE_MIN_PERCENT,
            LyricsOverlayService.FONT_SCALE_MAX_PERCENT
        )
        fontSizeValue.text = "$percent%"
        sliderFontSize.value = percent.toFloat()
    }

    private fun setLyricColor(color: String) {
        val normalized = color.uppercase(Locale.ROOT)
        overlayPrefs.edit().putString(lyricColorPreferenceKey(), normalized).apply()
        updateLyricColorUi()
        if (LyricsOverlayService.isRunning) {
            startService(Intent(this, LyricsOverlayService::class.java).apply {
                action = LyricsOverlayService.ACTION_SET_LYRIC_COLOR
                putExtra(LyricsOverlayService.EXTRA_LYRIC_COLOR, normalized)
                putExtra(LyricsOverlayService.EXTRA_TARGET_COMPACT, settingsTargetIsCompact)
            })
        }
    }

    private fun updateLyricColorUi() {
        val selected = overlayPrefs.getString(lyricColorPreferenceKey(), expandedLyricColor())
            .orEmpty().uppercase(Locale.ROOT)
        when (selected) {
            "#FFFFFF" -> groupLyricColor.check(R.id.lyric_color_white)
            "#9FD8FF" -> groupLyricColor.check(R.id.lyric_color_blue)
            "#111111" -> groupLyricColor.check(R.id.lyric_color_black)
            "#FFB6D5" -> groupLyricColor.check(R.id.lyric_color_pink)
            else -> groupLyricColor.clearChecked()
        }
        val label = "无级调色 · $selected"
        lyricColorCustom.text = colorSwatchText(label, selected)
    }

    private fun colorSwatchText(label: String, hex: String): CharSequence {
        val start = label.lastIndexOf(hex)
        if (start < 0) return label
        return SpannableString(label).apply {
            val parsed = runCatching { Color.parseColor(hex) }.getOrDefault(Color.GRAY)
            setSpan(ForegroundColorSpan(parsed), start, label.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    private fun showLyricColorPickerDialog() {
        val initialHex = overlayPrefs.getString(lyricColorPreferenceKey(), expandedLyricColor())
            .orEmpty().takeIf { Regex("^#[0-9A-Fa-f]{6}$").matches(it) }
            ?: LyricsOverlayService.LYRIC_COLOR_DEFAULT
        showRgbPickerDialog("歌词无级调色", "拖动 RGB 数值组合歌词颜色", initialHex) { hex ->
            setLyricColor(hex)
        }
    }

    private fun showSolidColorPickerDialog() {
        val initialHex = overlayPrefs.getString(solidColorPreferenceKey(), expandedSolidColor())
            .orEmpty().takeIf { Regex("^#[0-9A-Fa-f]{6}$").matches(it) }
            ?: LyricsOverlayService.BACKGROUND_SOLID_COLOR_DEFAULT
        showRgbPickerDialog("单色背景调色", "拖动 RGB 数值组合背景颜色", initialHex) { hex ->
            setSolidBackgroundColor(hex)
        }
    }

    private fun showRgbPickerDialog(
        titleText: String,
        subtitleText: String,
        initialHex: String,
        onApply: (String) -> Unit
    ) {
        val picker = layoutInflater.inflate(R.layout.dialog_color_picker, null)
        picker.findViewById<TextView>(R.id.color_picker_title).text = titleText
        picker.findViewById<TextView>(R.id.color_picker_subtitle).text = subtitleText
        val preview = picker.findViewById<TextView>(R.id.color_picker_preview)
        val red = picker.findViewById<SeekBar>(R.id.seek_color_red)
        val green = picker.findViewById<SeekBar>(R.id.seek_color_green)
        val blue = picker.findViewById<SeekBar>(R.id.seek_color_blue)
        val redValue = picker.findViewById<TextView>(R.id.color_red_value)
        val greenValue = picker.findViewById<TextView>(R.id.color_green_value)
        val blueValue = picker.findViewById<TextView>(R.id.color_blue_value)
        val initial = Color.parseColor(initialHex)
        red.progress = Color.red(initial)
        green.progress = Color.green(initial)
        blue.progress = Color.blue(initial)
        var selectedHex = initialHex.uppercase(Locale.ROOT)

        fun updatePreview() {
            val r = red.progress
            val g = green.progress
            val b = blue.progress
            selectedHex = String.format(Locale.ROOT, "#%02X%02X%02X", r, g, b)
            redValue.text = r.toString()
            greenValue.text = g.toString()
            blueValue.text = b.toString()
            preview.text = selectedHex
            preview.setTextColor(if (r * 299 + g * 587 + b * 114 > 150_000) Color.BLACK else Color.WHITE)
            preview.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 16f * resources.displayMetrics.density
                setColor(Color.rgb(r, g, b))
                setStroke((resources.displayMetrics.density + 0.5f).toInt(), Color.parseColor("#44888888"))
            }
        }

        val listener = object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) = updatePreview()
            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        }
        red.setOnSeekBarChangeListener(listener)
        green.setOnSeekBarChangeListener(listener)
        blue.setOnSeekBarChangeListener(listener)
        updatePreview()

        val dialog = Dialog(this).apply {
            setContentView(picker)
            window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                setDimAmount(0.55f)
                addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            }
        }
        picker.findViewById<Button>(R.id.color_picker_cancel).setOnClickListener { dialog.dismiss() }
        picker.findViewById<Button>(R.id.color_picker_apply).setOnClickListener {
            onApply(selectedHex)
            dialog.dismiss()
        }
        dialog.show()
        dialog.window?.setLayout(
            min((520 * resources.displayMetrics.density).toInt(), resources.displayMetrics.widthPixels - (36 * resources.displayMetrics.density).toInt()),
            android.view.WindowManager.LayoutParams.WRAP_CONTENT
        )
    }

    private fun updateStrokeAndPronunciationUi() {
        switchLyricStroke.isChecked = overlayPrefs.getBoolean(strokePreferenceKey(), false)
        switchPronunciation.isChecked = overlayPrefs.getBoolean(LyricsOverlayService.PREF_PRONUNCIATION_ENABLED, false)
    }

    private fun refreshReadingOptions() {
        if (LyricsOverlayService.isRunning) {
            startService(Intent(this, LyricsOverlayService::class.java).apply {
                action = LyricsOverlayService.ACTION_SET_READING_OPTIONS
            })
        }
    }

    private fun updateDefaultSourceUi() {
        val source = overlayPrefs.getString(
            LyricsOverlayService.PREF_DEFAULT_LYRIC_SOURCE,
            LyricsOverlayService.DEFAULT_SOURCE_AUTO
        )
        val checkId = when (source) {
            LyricsOverlayService.SOURCE_QQ -> R.id.source_qq
            LyricsOverlayService.SOURCE_NETEASE -> R.id.source_netease
            LyricsOverlayService.SOURCE_LRCLIB -> R.id.source_lrclib
            else -> R.id.source_auto
        }
        groupDefaultSource.check(checkId)
    }

    private fun setTranslationMode(mode: String) {
        val normalized = when (mode) {
            LyricsOverlayService.TRANSLATION_ORIGINAL -> LyricsOverlayService.TRANSLATION_ORIGINAL
            LyricsOverlayService.TRANSLATION_TRANSLATED -> LyricsOverlayService.TRANSLATION_TRANSLATED
            else -> LyricsOverlayService.TRANSLATION_BILINGUAL
        }
        overlayPrefs.edit().putString(LyricsOverlayService.PREF_TRANSLATION_MODE, normalized).apply()
        if (LyricsOverlayService.isRunning) {
            startService(Intent(this, LyricsOverlayService::class.java).apply {
                action = LyricsOverlayService.ACTION_SET_TRANSLATION_MODE
                putExtra(LyricsOverlayService.EXTRA_TRANSLATION_MODE, normalized)
            })
        }
    }

    private fun updateTranslationModeUi() {
        val selected = overlayPrefs.getString(
            LyricsOverlayService.PREF_TRANSLATION_MODE,
            LyricsOverlayService.TRANSLATION_BILINGUAL
        )
        val checkId = when (selected) {
            LyricsOverlayService.TRANSLATION_ORIGINAL -> R.id.translation_original
            LyricsOverlayService.TRANSLATION_TRANSLATED -> R.id.translation_translated
            else -> R.id.translation_bilingual
        }
        groupTranslationMode.check(checkId)
    }

    private fun setLyricOffset(value: Int) {
        val normalized = value.coerceIn(
            LyricsOverlayService.LYRIC_OFFSET_MIN_MS,
            LyricsOverlayService.LYRIC_OFFSET_MAX_MS
        )
        overlayPrefs.edit().putInt(LyricsOverlayService.PREF_LYRIC_OFFSET_MS, normalized).apply()
        lyricOffsetValue.text = formatOffset(normalized)
        if (LyricsOverlayService.isRunning) {
            startService(Intent(this, LyricsOverlayService::class.java).apply {
                action = LyricsOverlayService.ACTION_SET_LYRIC_OFFSET
                putExtra(LyricsOverlayService.EXTRA_LYRIC_OFFSET_MS, normalized)
            })
        }
    }

    private fun updateLyricOffsetUi() {
        val value = (LyricsOverlayService.instance?.currentLyricOffsetMs()
            ?: overlayPrefs.getInt(LyricsOverlayService.PREF_LYRIC_OFFSET_MS, 0))
            .coerceIn(LyricsOverlayService.LYRIC_OFFSET_MIN_MS, LyricsOverlayService.LYRIC_OFFSET_MAX_MS)
        lyricOffsetValue.text = formatOffset(value)
        sliderLyricOffset.value = (value / 100f).coerceIn(-50f, 50f)
    }

    private fun formatOffset(value: Int): String = String.format(Locale.ROOT, "%+.1fs", value / 1000f)

    private fun updateBehaviorSwitchesUi() {
        switchAutoOpen.isChecked = overlayPrefs.getBoolean(
            LyricsOverlayService.PREF_AUTO_OPEN_ON_LAUNCH,
            LyricsOverlayService.DEFAULT_AUTO_OPEN_ON_LAUNCH
        )
        switchAutoHidePause.isChecked = overlayPrefs.getBoolean(
            LyricsOverlayService.PREF_AUTO_HIDE_ON_PAUSE,
            LyricsOverlayService.DEFAULT_AUTO_HIDE_ON_PAUSE
        )
    }

    private fun updateThemeModeUi() {
        val mode = AppThemeManager.currentMode(this)
        val checkId = when (mode) {
            AppThemeManager.THEME_LIGHT -> R.id.theme_light
            AppThemeManager.THEME_DARK -> R.id.theme_dark
            else -> R.id.theme_system
        }
        groupThemeMode.check(checkId)
    }

    private fun updateOverlayUi() {
        val listenerGranted = hasNotificationListenerAccess()
        val overlayGranted = hasOverlayPermission()
        val notificationGranted = hasPostNotificationAccess()
        val running = LyricsOverlayService.isRunning
        val visible = running && LyricsOverlayService.isOverlayVisible
        val autoHidden = running && LyricsOverlayService.isAutoHiddenByPause
        val palette = ThemePalette(this)

        btnListenerPermission.text = if (listenerGranted) "✓ 通知使用权" else "通知使用权"
        btnOverlayPermission.text = if (overlayGranted) "✓ 悬浮窗权限" else "悬浮窗权限"
        btnNotificationPermission.text = if (notificationGranted) "✓ 通知栏控制权限" else "授予通知栏控制权限"

        btnOverlay.text = when {
            visible -> "关闭歌词悬浮窗"
            running -> "强制开启歌词悬浮窗"
            else -> "开启歌词悬浮窗"
        }
        btnStopService.visibility = if (running && !visible) View.VISIBLE else View.GONE

        val permissionsReady = listenerGranted && overlayGranted
        tvRuntimeBadge.text = when {
            visible -> "显示中"
            autoHidden -> "监听中·已隐藏"
            running -> "已手动隐藏"
            permissionsReady -> "准备就绪"
            else -> "待授权"
        }
        tvRuntimeBadge.setTextColor(
            if (visible) palette.primary else if (permissionsReady) palette.onSurfaceVariant else palette.error
        )
        tvRuntimeBadge.backgroundTintList = ColorStateList.valueOf(
            ContextCompat.getColor(
                this,
                if (visible) R.color.status_badge_active_bg else R.color.status_badge_ready_bg
            )
        )

        tvOverlayStatus.text = when {
            visible -> "悬浮窗显示中：系统回调实时同步，歌词进度在本机按帧推进"
            autoHidden -> "监听中（当前无播放或已暂停，悬浮窗已隐藏，有播放时自动显示）；点击下方按钮可强制显示"
            running -> "服务运行中（歌词已手动隐藏）；点击下方按钮或通知栏可重新显示"
            !listenerGranted && !overlayGranted -> "请前往“系统与说明”标签页授予“通知使用权”和“悬浮窗权限”"
            !listenerGranted -> "还需要通知使用权（可在“系统与说明”标签页授予）"
            !overlayGranted -> "还需要悬浮窗权限（可在“系统与说明”标签页授予）"
            else -> "权限齐全，可以开启；无需给音乐 App 单独打开通知显示"
        }
    }

    private fun checkForUpdates(manual: Boolean) {
        val now = System.currentTimeMillis()
        if (!manual && now - updatePrefs.getLong(PREF_LAST_UPDATE_CHECK, 0L) < UPDATE_CHECK_INTERVAL_MS) {
            return
        }
        updatePrefs.edit().putLong(PREF_LAST_UPDATE_CHECK, now).apply()
        if (manual) {
            versionCheckButton.text = "正在检查更新…"
            versionCheckButton.isEnabled = false
        }
        lifecycleScope.launch {
            val result = UpdateChecker.fetchLatest(currentVersionName)
            if (manual) {
                versionCheckButton.text = "当前版本 $currentVersionName · 检查更新"
                versionCheckButton.isEnabled = true
            }
            result.onSuccess { release ->
                val newer = UpdateChecker.isNewer(release.version, currentVersionName)
                val ignored = updatePrefs.getString(PREF_IGNORED_RELEASE, "") == release.tag
                if (newer && (manual || !ignored)) {
                    availableRelease = release
                    updateNoticeTitle.text = "发现新版本 ${release.tag}"
                    updateNoticeSummary.text = release.summary
                    updateNoticePanel.visibility = View.VISIBLE
                } else if (manual) {
                    updateNoticePanel.visibility = View.GONE
                    Toast.makeText(
                        this@MainActivity,
                        if (newer) "该版本已被忽略，可从 GitHub 下载" else "当前已是最新版",
                        Toast.LENGTH_SHORT
                    ).show()
                    if (newer) {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release.pageUrl)))
                    }
                }
            }.onFailure {
                if (manual) {
                    Toast.makeText(
                        this@MainActivity,
                        "暂时无法检查更新，请稍后重试",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    companion object {
        private const val PREF_LAST_UPDATE_CHECK = "last_check_at"
        private const val PREF_IGNORED_RELEASE = "ignored_release"
        private const val UPDATE_CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L
    }

    private val currentVersionName: String
        get() = packageManager.getPackageInfo(packageName, 0).versionName
            .orEmpty().substringBefore('-').ifBlank { "1.02" }
}
