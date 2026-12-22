package com.liquidglass.launcher

import android.app.Application
import com.liquidglass.launcher.core.AppRepository
import com.liquidglass.launcher.model.LauncherPrefs

class LiquidGlassApp : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
        // Ensure first-run device-aware lag-fix preset is detected once
        LauncherPrefs.ensureAutoConfigured(this)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_MODERATE) {
            AppRepository.trimIconCache(aggressive = level >= TRIM_MEMORY_COMPLETE)
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        AppRepository.trimIconCache(aggressive = true)
    }

    companion object {
        @Volatile
        lateinit var instance: LiquidGlassApp
            private set
    }
}
