package com.quicklauncher.oxygen

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.quicklauncher.oxygen.apps.AppRepository
import com.quicklauncher.oxygen.apps.InstalledApp
import com.quicklauncher.oxygen.fingerprint.UnlockOverlayService
import com.quicklauncher.oxygen.storage.LauncherMode
import com.quicklauncher.oxygen.storage.LauncherSettings
import com.quicklauncher.oxygen.storage.PreferencesRepository
import com.quicklauncher.oxygen.ui.theme.QuickLauncherTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefsRepo = PreferencesRepository(applicationContext)
        val appRepo = AppRepository(applicationContext)

        setContent {
            QuickLauncherTheme {
                QuickLauncherApp(prefsRepo = prefsRepo, appRepo = appRepo)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickLauncherApp(
    prefsRepo: PreferencesRepository,
    appRepo: AppRepository
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by prefsRepo.settingsFlow.collectAsState(initial = LauncherSettings())
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    val allApps by remember { mutableStateOf(appRepo.getLaunchableApps()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Quick Launcher", fontWeight = FontWeight.SemiBold)
                        Text(
                            "OxygenOS Arc Edition",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Settings", "Custom Apps", "Recent").forEachIndexed { index, title ->
                    FilterChip(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        label = { Text(title) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            when (selectedTab) {
                0 -> MainSettingsTab(
                    settings = settings,
                    onToggleEnabled = { enabled ->
                        scope.launch { prefsRepo.setEnabled(enabled) }
                        val svcIntent = Intent(context, UnlockOverlayService::class.java)
                        if (enabled) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                context.startForegroundService(svcIntent)
                            } else {
                                context.startService(svcIntent)
                            }
                        } else {
                            context.stopService(svcIntent)
                        }
                    },
                    onToggleRecentOnTop = { onTop ->
                        scope.launch { prefsRepo.setRecentOnTop(onTop) }
                    },
                    onModeChange = { mode -> scope.launch { prefsRepo.setMode(mode) } },
                    onRadiusChange = { radius -> scope.launch { prefsRepo.setArcRadiusDp(radius) } },
                    onGrantOverlay = {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        )
                        context.startActivity(intent)
                    },
                    onGrantNotificationAccess = {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    },
                    onTestArc = {
                        val intent = Intent(context, UnlockOverlayService::class.java).apply {
                            action = UnlockOverlayService.ACTION_TEST_OVERLAY
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            context.startForegroundService(intent)
                        } else {
                            context.startService(intent)
                        }
                    }
                )

                1 -> CustomAppsTab(
                    apps = allApps,
                    selectedPackages = settings.customPackages,
                    searchQuery = searchQuery,
                    onSearchChange = { searchQuery = it },
                    onTogglePackage = { pkg -> scope.launch { prefsRepo.toggleCustomPackage(pkg) } }
                )

                2 -> RecentAppsTab(
                    settings = settings,
                    appRepo = appRepo,
                    onClear = { scope.launch { prefsRepo.clearRecentNotifications() } }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainSettingsTab(
    settings: LauncherSettings,
    onToggleEnabled: (Boolean) -> Unit,
    onToggleRecentOnTop: (Boolean) -> Unit,
    onModeChange: (LauncherMode) -> Unit,
    onRadiusChange: (Int) -> Unit,
    onGrantOverlay: () -> Unit,
    onGrantNotificationAccess: () -> Unit,
    onTestArc: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(shape = RoundedCornerShape(20.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Enable Quick Arc on Unlock", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Shows your 5-app arc right after unlocking",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(checked = settings.enabled, onCheckedChange = onToggleEnabled)
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Recent Notification Apps from Top", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Notified apps occupy slots one by one from the top outward alongside custom apps",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(checked = settings.recentOnTop, onCheckedChange = onToggleRecentOnTop)
                }
            }
        }

        Card(shape = RoundedCornerShape(20.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Operating Mode", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.mode == LauncherMode.CUSTOM,
                        onClick = { onModeChange(LauncherMode.CUSTOM) },
                        label = { Text("Custom Apps") }
                    )
                    FilterChip(
                        selected = settings.mode == LauncherMode.RECENT,
                        onClick = { onModeChange(LauncherMode.RECENT) },
                        label = { Text("Recent Only") }
                    )
                }
                Text("Arc Radius: ${settings.arcRadiusDp} dp", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = settings.arcRadiusDp.toFloat(),
                    onValueChange = { onRadiusChange(it.toInt()) },
                    valueRange = 96f..160f
                )
            }
        }

        Card(shape = RoundedCornerShape(20.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Required Permissions", fontWeight = FontWeight.SemiBold)
                Button(onClick = onGrantOverlay, modifier = Modifier.fillMaxWidth()) {
                    Text("1. Allow Display Over Other Apps")
                }
                OutlinedButton(onClick = onGrantNotificationAccess, modifier = Modifier.fillMaxWidth()) {
                    Text("2. Allow Notification Access (Recent Apps)")
                }
                FilledTonalButton(onClick = onTestArc, modifier = Modifier.fillMaxWidth()) {
                    Text("Preview Arc Overlay Now")
                }
            }
        }
    }
}

@Composable
private fun CustomAppsTab(
    apps: List<InstalledApp>,
    selectedPackages: List<String>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onTogglePackage: (String) -> Unit
) {
    val filtered = remember(apps, searchQuery) {
        if (searchQuery.isBlank()) apps
        else apps.filter { it.label.contains(searchQuery, ignoreCase = true) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Selected ${selectedPackages.size} / 5 apps",
            style = MaterialTheme.typography.labelLarge
        )
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Search installed apps...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(filtered, key = { it.packageName }) { app ->
                val isSelected = selectedPackages.contains(app.packageName)
                Card(
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onTogglePackage(app.packageName) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.label, fontWeight = FontWeight.Medium)
                            Text(app.packageName, style = MaterialTheme.typography.labelSmall)
                        }
                        Checkbox(checked = isSelected, onCheckedChange = { onTogglePackage(app.packageName) })
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentAppsTab(
    settings: LauncherSettings,
    appRepo: AppRepository,
    onClear: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            "Only package names and timestamps are stored—no message content.",
            style = MaterialTheme.typography.bodySmall
        )
        OutlinedButton(onClick = onClear) {
            Text("Clear Recent List")
        }
        if (settings.recentApps.isEmpty()) {
            Text("No recent app notifications recorded yet.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(settings.recentApps, key = { it.packageName }) { rec ->
                    val label = appRepo.getAppByPackage(rec.packageName)?.label ?: rec.packageName
                    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(label, fontWeight = FontWeight.Medium)
                            Text(rec.packageName, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}
