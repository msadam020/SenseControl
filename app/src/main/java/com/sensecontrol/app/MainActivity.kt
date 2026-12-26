package com.sensecontrol.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.sensecontrol.app.core.ControlHub
import com.sensecontrol.app.service.SenseForegroundService
import com.sensecontrol.app.ui.screens.GesturesScreen
import com.sensecontrol.app.ui.screens.HomeScreen
import com.sensecontrol.app.ui.screens.SettingsScreen
import com.sensecontrol.app.ui.theme.BgDark
import com.sensecontrol.app.ui.theme.EyeAccent
import com.sensecontrol.app.ui.theme.SenseControlTheme
import com.sensecontrol.app.ui.theme.SurfaceCard
import com.sensecontrol.app.ui.theme.TextSecondary

class MainActivity : ComponentActivity() {

    private var hasCamera by mutableStateOf(false)
    private var hasMic by mutableStateOf(false)
    private var hasNotifications by mutableStateOf(true)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshPermissions()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        refreshPermissions()

        val settingsRepo = SenseControlApp.instance.settingsRepository

        setContent {
            SenseControlTheme {
                val settings by settingsRepo.settings.collectAsState()
                val status by ControlHub.status.collectAsState()
                var selectedTab by mutableIntStateOf(0)

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = BgDark,
                    bottomBar = {
                        NavigationBar(containerColor = SurfaceCard) {
                            NavigationBarItem(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                icon = { Icon(Icons.Rounded.Home, contentDescription = "Home") },
                                label = { Text("Control") },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = EyeAccent,
                                    selectedTextColor = EyeAccent,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary,
                                    indicatorColor = EyeAccent.copy(alpha = 0.14f)
                                )
                            )
                            NavigationBarItem(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                icon = { Icon(Icons.Rounded.TouchApp, contentDescription = "Gestures") },
                                label = { Text("Gestures") },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = EyeAccent,
                                    selectedTextColor = EyeAccent,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary,
                                    indicatorColor = EyeAccent.copy(alpha = 0.14f)
                                )
                            )
                            NavigationBarItem(
                                selected = selectedTab == 2,
                                onClick = { selectedTab = 2 },
                                icon = { Icon(Icons.Rounded.Settings, contentDescription = "Settings") },
                                label = { Text("Settings") },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = EyeAccent,
                                    selectedTextColor = EyeAccent,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary,
                                    indicatorColor = EyeAccent.copy(alpha = 0.14f)
                                )
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        when (selectedTab) {
                            0 -> HomeScreen(
                                settings = settings,
                                status = status,
                                hasCameraPermission = hasCamera,
                                hasMicPermission = hasMic,
                                hasNotificationPermission = hasNotifications,
                                onRequestPermissions = ::requestRequiredPermissions,
                                onOpenAccessibilitySettings = ::openAccessibilitySettings,
                                onToggleService = {
                                    if (status.isServiceRunning) {
                                        SenseForegroundService.stop(this@MainActivity)
                                    } else {
                                        if (!hasCamera && !hasMic) {
                                            requestRequiredPermissions()
                                        } else {
                                            SenseForegroundService.start(this@MainActivity)
                                        }
                                    }
                                },
                                onTogglePause = { SenseForegroundService.togglePause(this@MainActivity) },
                                onRecalibrate = { SenseForegroundService.recalibrate(this@MainActivity) },
                                onUpdateSettings = { transform -> settingsRepo.update(transform) },
                                onClearEvents = { ControlHub.clearEvents() }
                            )
                            1 -> GesturesScreen(
                                settings = settings,
                                onUpdateSettings = { transform -> settingsRepo.update(transform) },
                                onResetDefaults = { settingsRepo.resetDefaults() }
                            )
                            2 -> SettingsScreen(
                                settings = settings,
                                onUpdateSettings = { transform -> settingsRepo.update(transform) }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPermissions()
    }

    private fun refreshPermissions() {
        hasCamera = isGranted(Manifest.permission.CAMERA)
        hasMic = isGranted(Manifest.permission.RECORD_AUDIO)
        hasNotifications = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            isGranted(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            true
        }
    }

    private fun requestRequiredPermissions() {
        val list = buildList {
            add(Manifest.permission.CAMERA)
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        permissionLauncher.launch(list.toTypedArray())
    }

    private fun openAccessibilitySettings() {
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    private fun isGranted(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(this, permission) ==
            PackageManager.PERMISSION_GRANTED
    }
}
