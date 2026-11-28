package com.xyzxyz.desktoplyrics

import android.app.Application

class DesktopLyricsApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppThemeManager.apply(this)
    }
}
