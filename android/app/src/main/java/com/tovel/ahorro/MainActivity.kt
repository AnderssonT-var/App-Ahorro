package com.tovel.ahorro

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tovel.ahorro.ads.AdsController
import com.tovel.ahorro.shared.SharedNotifications
import com.tovel.ahorro.ui.AhorroRoot
import com.tovel.ahorro.ui.MainViewModel
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    private val viewModel: MainViewModel by viewModels()

    @Inject lateinit var ads: AdsController

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { viewModel.state.value == null }
        enableEdgeToEdge()
        viewModel.openSharedFromNotification(intent?.getStringExtra(SharedNotifications.EXTRA_SHARED_GOAL))
        viewModel.openGoalFromNotification(intent?.getLongExtra(EXTRA_OPEN_GOAL, -1L) ?: -1L)
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            val current = state
            if (current != null) {
                // El consentimiento UMP se pide antes de cargar cualquier anuncio y nunca a usuarios Pro.
                LaunchedEffect(current.onboardingDone, current.isPro) {
                    if (current.onboardingDone && !current.isPro) ads.gatherConsent(this@MainActivity)
                }
                AhorroRoot(state = current, viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        viewModel.openSharedFromNotification(intent.getStringExtra(SharedNotifications.EXTRA_SHARED_GOAL))
        viewModel.openGoalFromNotification(intent.getLongExtra(EXTRA_OPEN_GOAL, -1L))
    }

    override fun onStart() {
        super.onStart()
        viewModel.onForeground()
    }

    companion object {
        const val EXTRA_OPEN_GOAL = "abrir_meta"
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) viewModel.onBackground()
    }
}
