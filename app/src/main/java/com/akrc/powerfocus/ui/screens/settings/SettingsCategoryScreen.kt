package com.akrc.powerfocus.ui.screens.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.akrc.powerfocus.PowerFocusApplication
import com.akrc.powerfocus.data.preferences.UserPreferences
import com.akrc.powerfocus.data.preferences.UserPreferencesRepository
import com.akrc.powerfocus.service.UsageSyncManager
import com.akrc.powerfocus.ui.navigation.Screen
import com.akrc.powerfocus.ui.viewmodel.FocusViewModel
import com.akrc.powerfocus.ui.viewmodel.FocusViewModelFactory
import com.akrc.powerfocus.util.BackupUtils
import com.akrc.powerfocus.worker.BackupManager
import kotlinx.coroutines.launch

@Composable
fun SettingsCategoryScreen(
    category: String,
    preferencesRepository: UserPreferencesRepository,
    navController: NavController,
    innerPadding: PaddingValues,
    onOpenPermissions: () -> Unit,
    onTriggerOnboardingStats: () -> Unit
) {
    val preferences by preferencesRepository.userPreferencesFlow.collectAsState(initial = UserPreferences())
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val app = context.applicationContext as PowerFocusApplication

    val backupManager = remember { BackupManager(context) }

    var showGoalTestSheet by remember { mutableStateOf(false) }
    var showRestoreSheet by remember { mutableStateOf(false) }
    var backupMetadata by remember { mutableStateOf<BackupUtils.BackupMetadata?>(null) }
    var pendingRestoreUri by remember { mutableStateOf<android.net.Uri?>(null) }

    val focusViewModel: FocusViewModel = viewModel(
        factory = FocusViewModelFactory(
            context = context,
            shieldRepository = app.shieldRepository,
            preferencesRepository = preferencesRepository
        )
    )

    val focusUiState by focusViewModel.uiState.collectAsState()

    val backupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
        onResult = { uri ->
            uri?.let {
                coroutineScope.launch {
                    try {
                        UsageSyncManager(context, app.shieldRepository, app.userPreferencesRepository).syncUsageData()
                    } catch (_: Exception) {}

                    BackupUtils.backupDatabase(context, it).onSuccess {
                        preferencesRepository.setLastBackupTimestamp(System.currentTimeMillis())
                        Toast.makeText(context, "Backup successful!", Toast.LENGTH_SHORT).show()
                    }.onFailure { e ->
                        Toast.makeText(context, "Backup failed: ${e.message}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    )

    val directoryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
        onResult = { uri ->
            uri?.let {
                context.contentResolver.takePersistableUriPermission(
                    it,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                            android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
                coroutineScope.launch {
                    preferencesRepository.setBackupDirectoryUri(it.toString())
                    if (preferences.autoBackupEnabled) {
                        backupManager.scheduleBackup(preferences.backupIntervalHours, it.toString())
                    }
                }
            }
        }
    )

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            uri?.let {
                coroutineScope.launch {
                    val metadata = BackupUtils.getBackupMetadata(context, it)
                    if (metadata != null) {
                        backupMetadata = metadata
                        pendingRestoreUri = it
                        showRestoreSheet = true
                    } else {
                        Toast.makeText(context, "Invalid backup file", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    )

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 16.dp,
                bottom = innerPadding.calculateBottomPadding() + 100.dp
            )
        ) {
            item {
                when (category.lowercase()) {
                    "features" -> FeaturesSettings(
                        preferences = preferences,
                        onTotalUsagePillEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setTotalUsagePillEnabled(enabled) } },
                        onSessionUsageOverlayEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setSessionUsageOverlayEnabled(enabled) } },
                        onSessionUsageOverlaySizeChange = { size -> coroutineScope.launch { preferencesRepository.setSessionUsageOverlaySize(size) } },
                        onSessionUsageOverlayOpacityChange = { opacity -> coroutineScope.launch { preferencesRepository.setSessionUsageOverlayOpacity(opacity) } },
                        onMindfulGatewayEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setMindfulGatewayEnabled(enabled) } },
                        onEarlyKickEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setEarlyKickEnabled(enabled) } },
                        onInterceptAudioFocusEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setInterceptAudioFocusEnabled(enabled) } }
                    )
                    "appearance" -> AppearanceSettings(
                        preferences = preferences,
                        onThemeChange = { theme -> coroutineScope.launch { preferencesRepository.setThemeConfig(theme) } },
                        onFontChange = { font -> coroutineScope.launch { preferencesRepository.setFontOption(font) } },
                        onDynamicColorChange = { enabled -> coroutineScope.launch { preferencesRepository.setDynamicColor(enabled) } },
                        onExpressiveColorsChange = { enabled -> coroutineScope.launch { preferencesRepository.setExpressiveColors(enabled) } },
                        onFloatingTabBarEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setFloatingTabBarEnabled(enabled) } },
                        onNavigateToGSFlexCustomizer = { navController.navigate(Screen.GSFlexCustomizer.route) }
                    )
                    "data management" -> DataManagementSettings(
                        preferences = preferences,
                        onAutoBackupEnabledChange = { enabled ->
                            coroutineScope.launch {
                                preferencesRepository.setAutoBackupEnabled(enabled)
                                if (enabled && preferences.backupDirectoryUri.isNotEmpty()) {
                                    backupManager.scheduleBackup(preferences.backupIntervalHours, preferences.backupDirectoryUri)
                                } else {
                                    backupManager.cancelBackup()
                                }
                            }
                        },
                        onPickBackupDirectory = { directoryPickerLauncher.launch(null) },
                        onSetBackupInterval = { hours ->
                            coroutineScope.launch {
                                preferencesRepository.setBackupIntervalHours(hours)
                                if (preferences.autoBackupEnabled && preferences.backupDirectoryUri.isNotEmpty()) {
                                    backupManager.scheduleBackup(hours, preferences.backupDirectoryUri)
                                }
                            }
                        },
                        onBackupNow = {
                            if (preferences.backupDirectoryUri.isNotEmpty()) {
                                backupManager.runBackupNow(preferences.backupDirectoryUri)
                                Toast.makeText(context, "Backup started...", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onBackup = { backupLauncher.launch("powerfocus_backup_${System.currentTimeMillis()}.db") },
                        onRefreshOnOpenUsageStatsChange = { enabled -> coroutineScope.launch { preferencesRepository.setRefreshOnOpenUsageStats(enabled) } },
                        onRestore = { restoreLauncher.launch(arrayOf("application/octet-stream", "*/*")) }
                    )
                    "developer" -> DeveloperSettings(
                        preferences = preferences,
                        focusUiState = focusUiState,
                        onSearchQueryChange = { focusViewModel.onSearchQueryChange(it) },
                        onShowDatabaseIndicatorChange = { enabled -> coroutineScope.launch { preferencesRepository.setShowDatabaseIndicator(enabled) } },
                        onSmartRepairOnRefreshChange = { enabled -> coroutineScope.launch { preferencesRepository.setSmartRepairOnRefresh(enabled) } },
                        onNavigateToDatabaseDebug = { navController.navigate(Screen.DatabaseDebug.route) },
                        onNavigateToDataRepairment = { navController.navigate(Screen.DataRepairment.route) },
                        onTestGoalOverlay = { showGoalTestSheet = true },
                        onNavigateToFontTest = { navController.navigate(Screen.FontTest.route) },
                        onCustomDelayEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setCustomDelayEnabled(enabled) } },
                        onSetDelayPowerSave = { delay -> coroutineScope.launch { preferencesRepository.setDelayPowerSave(delay) } },
                        onSetDelayOverlayShowing = { delay -> coroutineScope.launch { preferencesRepository.setDelayOverlayShowing(delay) } },
                        onSetDelayGoalNear = { delay -> coroutineScope.launch { preferencesRepository.setDelayGoalNear(delay) } },
                        onSetDelayGoalMid = { delay -> coroutineScope.launch { preferencesRepository.setDelayGoalMid(delay) } },
                        onSetDelayGoalFar = { delay -> coroutineScope.launch { preferencesRepository.setDelayGoalFar(delay) } },
                        onSetDelayShieldVeryFar = { delay -> coroutineScope.launch { preferencesRepository.setDelayShieldVeryFar(delay) } },
                        onSetDelayShieldFar = { delay -> coroutineScope.launch { preferencesRepository.setDelayShieldFar(delay) } },
                        onSetDelayShieldMid = { delay -> coroutineScope.launch { preferencesRepository.setDelayShieldMid(delay) } },
                        onSetDelayShieldNear = { delay -> coroutineScope.launch { preferencesRepository.setDelayShieldNear(delay) } },
                        onSetDelayDefault = { delay -> coroutineScope.launch { preferencesRepository.setDelayDefault(delay) } },
                        onResetCustomDelays = { coroutineScope.launch { preferencesRepository.resetCustomDelays() } },
                        onNavigateToSystemUsageDebug = { navController.navigate(Screen.SystemUsageDebug.route) },
                        onTriggerOnboardingPermissions = { onOpenPermissions() },
                        onTriggerOnboardingStats = {
                            coroutineScope.launch {
                                preferencesRepository.setOnboardingStatsCompleted(false)
                                onTriggerOnboardingStats()
                                Toast.makeText(context, "Stats onboarding triggered", Toast.LENGTH_SHORT).show()
                                navController.popBackStack(Screen.Settings.route, false)
                            }
                        },
                        onResetBedtimeStreak = { coroutineScope.launch { preferencesRepository.resetBedtimeStreak() } },
                        onResetStreakRecovery = { coroutineScope.launch { preferencesRepository.setLastStreakCheckDate("") } },
                        onUpdateAppStreak = { pkg, streak ->
                            coroutineScope.launch {
                                val shield = app.shieldRepository.getShieldByPackageName(pkg)
                                if (shield != null) {
                                    val now = System.currentTimeMillis()
                                    app.shieldRepository.updateShield(shield.copy(
                                        currentStreak = streak, 
                                        bestStreak = maxOf(shield.bestStreak, streak),
                                        lastStreakUpdateTimestamp = now
                                    ))
                                    
                                    // Insert historical successes to maintain streak calculation
                                    val limit = shield.timeLimitMinutes * 60 * 1000L
                                    val successUsage = if (shield.type == com.akrc.powerfocus.data.local.entity.FocusType.GOAL) limit + 1000 else limit - 1000
                                    val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
                                    val cal = java.util.Calendar.getInstance()
                                    
                                    for (i in 0..streak) {
                                        val dateStr = sdf.format(cal.time)
                                        app.shieldRepository.insertDailyUsage(
                                            com.akrc.powerfocus.data.local.entity.DailyUsageEntity(
                                                date = dateStr,
                                                packageName = pkg,
                                                usageTimeMillis = successUsage,
                                                lastUpdated = if (i == 0) now + 86400000 else now // Today is overridden
                                            )
                                        )
                                        cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
                                    }
                                    
                                    Toast.makeText(context, "Streak updated to $streak days", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "App must be shielded to have a streak", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onUpdateGlobalScreenTime = { time ->
                            coroutineScope.launch {
                                val now = System.currentTimeMillis()
                                val todayStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date(now))
                                preferencesRepository.setLastKnownDailyUsage(time, todayStr)
                                app.shieldRepository.insertDailyUsage(
                                    com.akrc.powerfocus.data.local.entity.DailyUsageEntity(
                                        packageName = "TOTAL",
                                        date = todayStr,
                                        usageTimeMillis = time,
                                        lastUpdated = now + 86400000 // Mark as manual override
                                    )
                                )
                                Toast.makeText(context, "Global screen time updated", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onUpdateAppScreenTime = { pkg, time ->
                            coroutineScope.launch {
                                val now = System.currentTimeMillis()
                                val todayStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date(now))
                                app.shieldRepository.insertDailyUsage(
                                    com.akrc.powerfocus.data.local.entity.DailyUsageEntity(
                                        packageName = pkg,
                                        date = todayStr,
                                        usageTimeMillis = time,
                                        lastUpdated = now + 86400000 // Mark as manual override
                                    )
                                )
                                Toast.makeText(context, "App usage updated", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }
            }
        }

        if (showGoalTestSheet) {
            com.akrc.powerfocus.ui.components.AppGoalTestBottomSheet(
                focusViewModel = focusViewModel,
                onDismiss = { showGoalTestSheet = false }
            )
        }

        if (showRestoreSheet && backupMetadata != null && pendingRestoreUri != null) {
            com.akrc.powerfocus.ui.components.RestoreConfirmationBottomSheet(
                preferences = preferences,
                metadata = backupMetadata!!,
                onDismiss = {
                    showRestoreSheet = false
                    backupMetadata = null
                    pendingRestoreUri = null
                },
                onConfirm = {
                    coroutineScope.launch {
                        val currentBackupUri = preferences.backupDirectoryUri
                        val currentBackupInterval = preferences.backupIntervalHours
                        val currentAutoBackupEnabled = preferences.autoBackupEnabled

                        BackupUtils.restoreDatabase(context, pendingRestoreUri!!).onSuccess {
                            preferencesRepository.setBackupDirectoryUri(currentBackupUri)
                            preferencesRepository.setBackupIntervalHours(currentBackupInterval)
                            preferencesRepository.setAutoBackupEnabled(currentAutoBackupEnabled)

                            if (currentAutoBackupEnabled && currentBackupUri.isNotEmpty()) {
                                backupManager.scheduleBackup(currentBackupInterval, currentBackupUri)
                            }

                            Toast.makeText(context, "Restore successful! Restarting app...", Toast.LENGTH_LONG).show()
                            BackupUtils.restartApp(context)
                        }.onFailure { e ->
                            Toast.makeText(context, "Restore failed: ${e.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                    showRestoreSheet = false
                }
            )
        }
    }
}
