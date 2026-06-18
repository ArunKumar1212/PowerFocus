package com.akrc.powerfocus

import android.app.Application
import android.content.res.Configuration
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache

import com.akrc.powerfocus.data.local.database.PowerFocusDatabase
import com.akrc.powerfocus.data.repository.ShieldRepository
import com.akrc.powerfocus.data.preferences.UserPreferencesRepository
import com.akrc.powerfocus.ui.widget.AppStreakWidget
import com.akrc.powerfocus.ui.widget.GlobalStreakWidget
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PowerFocusApplication : Application(), ImageLoaderFactory {

    private var lastUiMode: Int = 0

    val userPreferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(this)
    }

    val shieldRepository: ShieldRepository by lazy {
        val database = PowerFocusDatabase.getDatabase(this)
        ShieldRepository(
            database.shieldDao(),
            database.scheduleDao(),
            database.dailyUsageDao(),
            database.hourlyUsageDao()
        )
    }

    override fun onCreate() {
        super.onCreate()
        lastUiMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK

        CoroutineScope(Dispatchers.Main).launch {
            try {
                AppStreakWidget().updateAll(this@PowerFocusApplication)
                GlobalStreakWidget().updateAll(this@PowerFocusApplication)
            } catch (_: Exception) {}
        }
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.1)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizePercent(0.02)
                    .build()
            }
            .respectCacheHeaders(false)
            .build()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_MODERATE) {
            coil.Coil.imageLoader(this).memoryCache?.clear()
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val newUiMode = newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK
        if (newUiMode != lastUiMode) {
            lastUiMode = newUiMode
            CoroutineScope(Dispatchers.Main).launch {
                try {
                    kotlinx.coroutines.delay(300)
                    AppStreakWidget().updateAll(this@PowerFocusApplication)
                    GlobalStreakWidget().updateAll(this@PowerFocusApplication)
                } catch (_: Exception) {
                }
            }
        }
    }
}
