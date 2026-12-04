package com.tovel.ahorro

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.tovel.ahorro.shared.SharedLiveWatcher
import com.tovel.ahorro.shared.SharedNotifications
import com.tovel.ahorro.work.Notifications
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class AhorroApp :
    Application(),
    Configuration.Provider {
    @Inject lateinit var workerFactory: HiltWorkerFactory

    @Inject lateinit var sharedWatcher: SharedLiveWatcher

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        Notifications.createChannel(this)
        SharedNotifications.createChannel(this)
        sharedWatcher.start()
    }
}
