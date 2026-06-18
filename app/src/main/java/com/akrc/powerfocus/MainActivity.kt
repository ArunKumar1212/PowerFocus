package com.akrc.powerfocus

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.ViewModelProvider
import com.akrc.powerfocus.data.local.database.PowerFocusDatabase
import com.akrc.powerfocus.data.repository.ShieldRepository
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.akrc.powerfocus.data.preferences.UserPreferencesRepository
import com.akrc.powerfocus.service.AppUsageMonitorService
import com.akrc.powerfocus.ui.screens.MainScreen
import com.akrc.powerfocus.ui.theme.PowerFocusTheme
import com.akrc.powerfocus.ui.viewmodel.FocusViewModel
import com.akrc.powerfocus.ui.viewmodel.FocusViewModelFactory
import com.akrc.powerfocus.ui.viewmodel.HomeViewModel
import com.akrc.powerfocus.ui.viewmodel.HomeViewModelFactory

import com.akrc.powerfocus.service.DailyUsageWorker
import android.os.Build
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class MainActivity : ComponentActivity() {
    private var initialPackageName by mutableStateOf<String?>(null)

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        initialPackageName = intent.getStringExtra("package_name")

        val app = application as PowerFocusApplication
        val shieldRepository = app.shieldRepository
        val userPreferencesRepository = app.userPreferencesRepository

        DailyUsageWorker.schedule(applicationContext)

        lifecycleScope.launch {
            val prefs = userPreferencesRepository.userPreferencesFlow.first()
            val shouldBeDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            
            if (prefs.dynamicColor != shouldBeDynamic) {
                userPreferencesRepository.setDynamicColor(shouldBeDynamic)
            }
        }
        
        val homeViewModelFactory = HomeViewModelFactory(applicationContext, shieldRepository, userPreferencesRepository)
        val homeViewModel = ViewModelProvider(this, homeViewModelFactory)[HomeViewModel::class.java]

        val focusViewModelFactory = FocusViewModelFactory(applicationContext, shieldRepository, userPreferencesRepository)
        val focusViewModel = ViewModelProvider(this, focusViewModelFactory)[FocusViewModel::class.java]

        try {
            val serviceIntent = Intent(this, AppUsageMonitorService::class.java)
            startForegroundService(serviceIntent)
        } catch (e: Exception) {
        }

        setContent {
            val userPreferences by userPreferencesRepository.userPreferencesFlow.collectAsState(
                initial = com.akrc.powerfocus.data.preferences.UserPreferences()
            )

            val darkTheme = when (userPreferences.themeConfig) {
                com.akrc.powerfocus.data.preferences.ThemeConfig.FOLLOW_SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
                com.akrc.powerfocus.data.preferences.ThemeConfig.LIGHT -> false
                com.akrc.powerfocus.data.preferences.ThemeConfig.DARK -> true
                else -> androidx.compose.foundation.isSystemInDarkTheme()
            }

            PowerFocusTheme(
                darkTheme = darkTheme,
                dynamicColor = userPreferences.dynamicColor,
                fontOption = userPreferences.fontOption,
                expressiveColors = userPreferences.expressiveColors,
                gsFlexSettings = userPreferences.gsFlexSettings
            ) {
                val windowSizeClass = calculateWindowSizeClass(this)
                MainScreen(
                    homeViewModel = homeViewModel,
                    focusViewModel = focusViewModel,
                    shieldRepository = shieldRepository,
                    userPreferencesRepository = userPreferencesRepository,
                    windowSizeClass = windowSizeClass,
                    initialPackageName = initialPackageName,
                    onInitialPackageHandled = { initialPackageName = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val pkg = intent.getStringExtra("package_name")
        if (pkg != null) {
            initialPackageName = pkg
        }
    }
}

