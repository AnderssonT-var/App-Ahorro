package com.tovel.ahorro.testing

import android.content.Context
import androidx.room.Room
import com.tovel.ahorro.ads.AdsController
import com.tovel.ahorro.ads.FakeAdsController
import com.tovel.ahorro.billing.BillingRepository
import com.tovel.ahorro.billing.FakeBillingRepository
import com.tovel.ahorro.core.TimeProvider
import com.tovel.ahorro.core.WidgetUpdater
import com.tovel.ahorro.data.db.AhorroDatabase
import com.tovel.ahorro.data.settings.SettingsStore
import com.tovel.ahorro.di.AdsModule
import com.tovel.ahorro.di.BillingModule
import com.tovel.ahorro.di.CoreModule
import com.tovel.ahorro.di.DatabaseModule
import com.tovel.ahorro.di.SharedModule
import com.tovel.ahorro.di.SystemModule
import com.tovel.ahorro.shared.FakeSharedGoalsRepository
import com.tovel.ahorro.shared.SharedGoalsRepository
import com.tovel.ahorro.work.WorkScheduler
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import javax.inject.Singleton

@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [DatabaseModule::class])
object TestDatabaseModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): AhorroDatabase =
        Room.inMemoryDatabaseBuilder(context, AhorroDatabase::class.java).build()
}

@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [CoreModule::class])
object TestCoreModule {
    @Provides
    @Singleton
    fun fakeTime(): FakeTime = FakeTime()

    @Provides
    fun time(fake: FakeTime): TimeProvider = fake

    @Provides
    @Singleton
    fun fakeSettings(): FakeSettingsStore = FakeSettingsStore()

    @Provides
    fun settings(fake: FakeSettingsStore): SettingsStore = fake
}

@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [BillingModule::class])
object TestBillingModule {
    @Provides
    @Singleton
    fun fake(): FakeBillingRepository = FakeBillingRepository()

    @Provides
    fun billing(fake: FakeBillingRepository): BillingRepository = fake
}

@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [SharedModule::class])
object TestSharedModule {
    @Provides
    @Singleton
    fun fake(time: FakeTime): FakeSharedGoalsRepository = FakeSharedGoalsRepository(clock = { time.now() })

    @Provides
    fun shared(fake: FakeSharedGoalsRepository): SharedGoalsRepository = fake
}

@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [AdsModule::class])
object TestAdsModule {
    @Provides
    @Singleton
    fun ads(): AdsController = FakeAdsController()
}

@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [SystemModule::class])
abstract class TestSystemModule {
    @Binds
    abstract fun widget(impl: NoopWidgetUpdater): WidgetUpdater

    @Binds
    abstract fun work(impl: InjectableWorkScheduler): WorkScheduler
}

@Singleton
class NoopWidgetUpdater @javax.inject.Inject constructor() : WidgetUpdater {
    override fun requestUpdate() = Unit
}

@Singleton
class InjectableWorkScheduler @javax.inject.Inject constructor() : WorkScheduler {
    var reminderEnabled: Boolean? = null
    override fun scheduleScheduledDeposits() = Unit
    override fun runScheduledDepositsNow() = Unit
    override fun setReminderEnabled(enabled: Boolean) {
        reminderEnabled = enabled
    }
    override fun setSharedWatch(enabled: Boolean) = Unit
}
