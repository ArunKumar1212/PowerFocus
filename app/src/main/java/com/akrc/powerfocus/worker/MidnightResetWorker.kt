package com.akrc.powerfocus.worker

import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.akrc.powerfocus.util.AlarmTasksSchedulingHelper
import com.akrc.powerfocus.util.SharedPrefsHelper
import androidx.glance.appwidget.updateAll
import com.akrc.powerfocus.ui.widget.GlobalStreakWidget
import com.akrc.powerfocus.ui.widget.AppStreakWidget

class MidnightResetWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        SharedPrefsHelper.setShortsScreenTimeMs(applicationContext, 0L)

        val serviceIntent = Intent(applicationContext, com.akrc.powerfocus.service.AppUsageMonitorService::class.java).apply {
            action = ACTION_MIDNIGHT_RESET_SERVICE
        }
        applicationContext.startService(serviceIntent)

        AlarmTasksSchedulingHelper.scheduleMidnightResetTask(applicationContext)
        
        GlobalStreakWidget().updateAll(applicationContext)
        AppStreakWidget().updateAll(applicationContext)
        
        return Result.success()
    }

    companion object {
        const val ACTION_MIDNIGHT_RESET_SERVICE = "com.akrc.powerfocus.action.MIDNIGHT_RESET_SERVICE"
    }
}

