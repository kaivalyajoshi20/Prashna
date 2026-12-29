package com.prashna.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.prashna.app.core.config.AppConfig
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class PrashnaApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return

        val general = NotificationChannel(
            AppConfig.CHANNEL_GENERAL,
            getString(R.string.default_notification_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        )
        val security = NotificationChannel(
            AppConfig.CHANNEL_SECURITY,
            getString(R.string.security_notification_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        )
        manager.createNotificationChannels(listOf(general, security))
    }
}
