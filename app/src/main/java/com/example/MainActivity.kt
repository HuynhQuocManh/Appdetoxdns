package com.example

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.MainTab
import com.example.ui.ZenLockViewModel
import com.example.ui.screens.LockAppScreen
import com.example.ui.screens.SystemSetupScreen
import com.example.ui.screens.WebShieldScreen
import com.example.ui.screens.WellnessScreen
import com.example.ui.theme.ZenLockTheme
import com.example.vpn.ZenDnsVpnService

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ZenLockRoot()
        }
    }
}

@Composable
private fun ZenLockRoot(
    viewModel: ZenLockViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var currentTab by rememberSaveable { mutableStateOf(MainTab.LOCK) }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            ZenDnsVpnService.start(context)
            viewModel.notifyMessage("Đã bật Khiên Chặn Web 18+ (lọc DNS cục bộ).")
        } else {
            viewModel.notifyMessage("Bạn cần cấp quyền VPN để bật Khiên lọc DNS cục bộ.")
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        val prepareIntent = VpnService.prepare(context)
        if (prepareIntent != null) {
            vpnPermissionLauncher.launch(prepareIntent)
        } else {
            ZenDnsVpnService.start(context)
            viewModel.notifyMessage("Đã bật Khiên Chặn Web 18+ (lọc DNS cục bộ).")
        }
    }

    fun toggleVpnShield(enable: Boolean) {
        if (!enable) {
            ZenDnsVpnService.stop(context)
            viewModel.notifyMessage("Đã tạm tắt Khiên lọc DNS cục bộ.")
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        val prepareIntent = VpnService.prepare(context)
        if (prepareIntent != null) {
            vpnPermissionLauncher.launch(prepareIntent)
        } else {
            ZenDnsVpnService.start(context)
            viewModel.notifyMessage("Đã bật Khiên Chặn Web 18+ (lọc DNS cục bộ).")
        }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (currentTab != MainTab.LOCK) {
        BackHandler { currentTab = MainTab.LOCK }
    }

    ZenLockTheme(themeMode = uiState.settings.themeMode) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            MainTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = tabIcon(tab, selected),
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label, maxLines = 1) },
                                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxHeight()
                                .windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            MainTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = tabIcon(tab, selected),
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label, maxLines = 1) },
                                    modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Crossfade(
                            targetState = currentTab,
                            label = "tab_crossfade",
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 720.dp)
                                .fillMaxHeight()
                        ) { tab ->
                            when (tab) {
                                MainTab.LOCK -> LockAppScreen(
                                    uiState = uiState,
                                    onSearchChange = viewModel::updateSearch,
                                    onCategorySelect = viewModel::selectCategory,
                                    onTogglePackage = viewModel::togglePackageSelection,
                                    onQuickSelectDistracting = viewModel::quickSelectDistractingApps,
                                    onClearSelection = viewModel::clearSelection,
                                    onConfirmLock = viewModel::lockSelectedApps,
                                    onUnlockApp = viewModel::unlockApp,
                                    onExtendLock = viewModel::extendLock,
                                    onOpenSetupTab = { currentTab = MainTab.SYSTEM }
                                )

                                MainTab.WEB -> WebShieldScreen(
                                    uiState = uiState,
                                    onToggleVpnShield = ::toggleVpnShield,
                                    onSelectDnsProvider = viewModel::updateDnsProvider,
                                    onApplyPrivateDns = viewModel::applyPrivateDnsSystemWide,
                                    onApplyChromePolicies = viewModel::applyChromePolicies,
                                    onToggleCategory = viewModel::toggleBlockCategory,
                                    onAddCustomDomain = viewModel::addCustomDomain,
                                    onToggleCustomDomain = viewModel::toggleCustomDomain,
                                    onRemoveCustomDomain = viewModel::removeCustomDomain,
                                    onTestDomain = viewModel::testDomain
                                )

                                MainTab.WELLNESS -> WellnessScreen(
                                    uiState = uiState,
                                    onResetStreak = viewModel::resetStreak,
                                    onClearLogs = viewModel::clearLogs
                                )

                                MainTab.SYSTEM -> SystemSetupScreen(
                                    uiState = uiState,
                                    onRefreshStatus = viewModel::refreshPrivilegeAndApps,
                                    onToggleAntiBypass = viewModel::toggleAntiBypass,
                                    onPinAlwaysOnVpn = viewModel::pinAlwaysOnVpn,
                                    onSelectTheme = viewModel::setThemeMode,
                                    onSaveAndApplyUpdate = viewModel::saveAndApplyUpdateConfig,
                                    onClearDeviceOwner = viewModel::clearDeviceOwnerSafely,
                                    onCopiedMessage = viewModel::notifyMessage
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun tabIcon(tab: MainTab, selected: Boolean) = when (tab) {
    MainTab.LOCK -> if (selected) Icons.Rounded.Lock else Icons.Outlined.Lock
    MainTab.WEB -> if (selected) Icons.Rounded.Shield else Icons.Outlined.Shield
    MainTab.WELLNESS -> if (selected) Icons.Rounded.SelfImprovement else Icons.Outlined.SelfImprovement
    MainTab.SYSTEM -> if (selected) Icons.Rounded.Settings else Icons.Outlined.Settings
}
