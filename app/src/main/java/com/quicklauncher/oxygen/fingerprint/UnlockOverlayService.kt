package com.quicklauncher.oxygen.fingerprint

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.FrameLayout
import com.quicklauncher.oxygen.apps.AppRepository
import com.quicklauncher.oxygen.apps.ArcAppEntry
import com.quicklauncher.oxygen.storage.LauncherMode
import com.quicklauncher.oxygen.storage.LauncherSettings
import com.quicklauncher.oxygen.storage.PreferencesRepository
import com.quicklauncher.oxygen.ui.ArcOverlayView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class UnlockOverlayService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var windowManager: WindowManager
    private var overlayView: FrameLayout? = null

    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_USER_PRESENT) {
                showQuickArcOverlay()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        startForeground(NOTIFICATION_ID, buildNotification())
        val filter = IntentFilter(Intent.ACTION_USER_PRESENT)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(unlockReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(unlockReceiver, filter)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_TEST_OVERLAY) {
            showQuickArcOverlay()
        }
        return START_STICKY
    }

    private fun buildArcEntries(prefs: LauncherSettings, appRepo: AppRepository): List<ArcAppEntry> {
        if (prefs.mode == LauncherMode.RECENT) {
            return prefs.recentApps
                .mapNotNull { appRepo.getAppByPackage(it.packageName) }
                .take(5)
                .map { ArcAppEntry(it, isRecentNotification = true) }
        }

        val customApps = prefs.customPackages.mapNotNull { appRepo.getAppByPackage(it) }.take(5)
        if (!prefs.recentOnTop || prefs.recentApps.isEmpty()) {
            return customApps.map { ArcAppEntry(it, isRecentNotification = false) }
        }

        val recentApps = prefs.recentApps.mapNotNull { appRepo.getAppByPackage(it.packageName) }.take(5)
        val recentPkgSet = recentApps.map { it.packageName }.toSet()
        val remainingCustom = customApps.filterNot { it.packageName in recentPkgSet }

        val ordered = (
            recentApps.map { ArcAppEntry(it, isRecentNotification = true) } +
            remainingCustom.map { ArcAppEntry(it, isRecentNotification = false) }
        ).take(5)

        val totalSlots = ordered.size
        if (totalSlots == 0) return emptyList()

        // Fill slots one by one from the top-center outward (e.g. for 5 slots: 2, 1, 3, 0, 4)
        val slotPriority = mutableListOf<Int>()
        val centerIdx = totalSlots / 2
        slotPriority.add(centerIdx)
        var offset = 1
        while (slotPriority.size < totalSlots) {
            if (centerIdx - offset >= 0) slotPriority.add(centerIdx - offset)
            if (slotPriority.size < totalSlots && centerIdx + offset < totalSlots) {
                slotPriority.add(centerIdx + offset)
            }
            offset++
        }

        val placed = arrayOfNulls<ArcAppEntry>(totalSlots)
        ordered.forEachIndexed { i, entry ->
            placed[slotPriority[i]] = entry
        }
        return placed.filterNotNull()
    }

    private fun showQuickArcOverlay() {
        if (!Settings.canDrawOverlays(this)) return
        removeOverlay()

        serviceScope.launch {
            val prefs = PreferencesRepository(applicationContext).settingsFlow.first()
            if (!prefs.enabled) return@launch

            val appRepo = AppRepository(applicationContext)
            val entries = buildArcEntries(prefs, appRepo)
            if (entries.isEmpty()) return@launch

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                else
                    @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            }

            val view = ArcOverlayView(
                context = this@UnlockOverlayService,
                entries = entries,
                arcRadiusDp = prefs.arcRadiusDp,
                onLaunch = { pkg ->
                    removeOverlay()
                    appRepo.launchApp(pkg)
                },
                onDismiss = { removeOverlay() }
            )
            overlayView = view
            windowManager.addView(view, params)
        }
    }

    private fun removeOverlay() {
        overlayView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
            overlayView = null
        }
    }

    private fun buildNotification(): Notification {
        val channelId = "quick_launcher_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Quick Launcher Active",
                NotificationManager.IMPORTANCE_MIN
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        return Notification.Builder(this, channelId)
            .setContentTitle("Quick Launcher Ready")
            .setContentText("Unlock with fingerprint to swipe into your quick apps")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(unlockReceiver)
        removeOverlay()
        serviceScope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val NOTIFICATION_ID = 1042
        const val ACTION_TEST_OVERLAY = "com.quicklauncher.oxygen.ACTION_TEST_OVERLAY"
    }
}
