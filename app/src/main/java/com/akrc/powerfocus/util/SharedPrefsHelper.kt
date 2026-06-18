package com.akrc.powerfocus.util

import android.content.Context
import kotlinx.coroutines.runBlocking
import com.akrc.powerfocus.data.preferences.UserPreferencesRepository

object SharedPrefsHelper {
    fun setShortsScreenTimeMs(context: Context, ms: Long) {
        val repository = UserPreferencesRepository(context)
        runBlocking {
            repository.setShortsScreenTimeMs(ms)
        }
    }
}

