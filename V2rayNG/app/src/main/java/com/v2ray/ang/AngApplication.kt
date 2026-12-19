package com.v2ray.ang

import android.app.Application
import android.content.Context
import androidx.work.Configuration
import androidx.work.WorkManager
import com.v2ray.ang.AppConfig.ANG_PACKAGE
import com.v2ray.ang.handler.AppLocaleManager
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.SettingsManager
import com.v2ray.ang.ui.mobile.compose.ThemeManager

class AngApplication : Application() {
    companion object {
        lateinit var application: AngApplication
    }

    /**
     * Attaches the base context to the application.
     * @param base The base context.
     */
    override fun attachBaseContext(base: Context?) {
        // AppCompat reads the system locale from this context on Android 12 and earlier.
        super.attachBaseContext(base)
        application = this
    }

    private val workManagerConfiguration: Configuration = Configuration.Builder()
        .setDefaultProcessName("${ANG_PACKAGE}:bg")
        .build()

    /**
     * Initializes the application.
     */
    override fun onCreate() {
        super.onCreate()

        MmkvManager.initialize(this)

        // Keep this marker outside Android Auto Backup. If the app is reinstalled,
        // noBackupFilesDir is recreated and traffic counters are reset exactly once.
        val trafficInstallMarker = java.io.File(noBackupFilesDir, "nightglow_traffic_initialized")
        if (runCatching { trafficInstallMarker.createNewFile() }.getOrDefault(false)) {
            val today = java.time.LocalDate.now().toString()
            MmkvManager.encodeSettings("nightglow_traffic_today", 0L)
            MmkvManager.encodeSettings("nightglow_traffic_total", 0L)
            MmkvManager.encodeSettings("nightglow_traffic_day", today)
        }

        AppLocaleManager.initialize(this)

        // Initialize WorkManager with the custom configuration
        WorkManager.initialize(this, workManagerConfiguration)

        // Ensure critical preference defaults are present in MMKV early
        SettingsManager.initApp(this)

        // Initialize theme state from MMKV
        ThemeManager.refresh()
    }
}
