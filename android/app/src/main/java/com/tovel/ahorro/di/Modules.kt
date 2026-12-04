package com.tovel.ahorro.di

import android.content.Context
import androidx.room.Room
import com.tovel.ahorro.ads.AdMobController
import com.tovel.ahorro.ads.AdsController
import com.tovel.ahorro.billing.BillingRepository
import com.tovel.ahorro.billing.PlayBillingRepository
import com.tovel.ahorro.core.ApplicationScope
import com.tovel.ahorro.core.SystemTimeProvider
import com.tovel.ahorro.core.TimeProvider
import com.tovel.ahorro.core.WidgetUpdater
import com.tovel.ahorro.data.db.ALL_MIGRATIONS
import com.tovel.ahorro.data.db.AhorroDatabase
import com.tovel.ahorro.data.settings.SettingsRepository
import com.tovel.ahorro.data.settings.SettingsStore
import com.tovel.ahorro.shared.FirebaseSharedGoalsRepository
import com.tovel.ahorro.shared.SharedGoalsRepository
import com.tovel.ahorro.widget.GlanceWidgetUpdater
import com.tovel.ahorro.work.WorkManagerScheduler
import com.tovel.ahorro.work.WorkScheduler
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): AhorroDatabase =
        Room.databaseBuilder(context, AhorroDatabase::class.java, AhorroDatabase.NAME)
            .addMigrations(*ALL_MIGRATIONS)
            .build()
}

@Module
@InstallIn(SingletonComponent::class)
object CoroutinesModule {
    @Provides
    @Singleton
    @ApplicationScope
    fun applicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class CoreModule {
    @Binds
    abstract fun time(impl: SystemTimeProvider): TimeProvider

    @Binds
    abstract fun settings(impl: SettingsRepository): SettingsStore
}

@Module
@InstallIn(SingletonComponent::class)
abstract class BillingModule {
    @Binds
    abstract fun billing(impl: PlayBillingRepository): BillingRepository
}

@Module
@InstallIn(SingletonComponent::class)
abstract class AdsModule {
    @Binds
    abstract fun ads(impl: AdMobController): AdsController
}

@Module
@InstallIn(SingletonComponent::class)
abstract class SystemModule {
    @Binds
    abstract fun widgetUpdater(impl: GlanceWidgetUpdater): WidgetUpdater

    @Binds
    abstract fun workScheduler(impl: WorkManagerScheduler): WorkScheduler
}

@Module
@InstallIn(SingletonComponent::class)
abstract class SharedModule {
    @Binds
    abstract fun shared(impl: FirebaseSharedGoalsRepository): SharedGoalsRepository
}
