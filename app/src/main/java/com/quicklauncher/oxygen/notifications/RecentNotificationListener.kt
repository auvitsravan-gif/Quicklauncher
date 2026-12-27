package com.quicklauncher.oxygen.notifications

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.quicklauncher.oxygen.apps.AppRepository
import com.quicklauncher.oxygen.storage.PreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Privacy-first notification listener: records ONLY package names and timestamps
 * for launchable apps. Notification text and payloads are never read or stored.
 */
class RecentNotificationListener : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val pkg = sbn?.packageName ?: return
        if (pkg == packageName || sbn.isOngoing) return

        val appRepo = AppRepository(applicationContext)
        if (appRepo.getAppByPackage(pkg) == null) return

        val prefsRepo = PreferencesRepository(applicationContext)
        scope.launch {
            prefsRepo.recordRecentNotification(pkg, sbn.postTime)
        }
    }
}
