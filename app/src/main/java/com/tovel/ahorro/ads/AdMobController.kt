package com.tovel.ahorro.ads

import android.app.Activity
import android.content.Context
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.tovel.ahorro.BuildConfig
import com.tovel.ahorro.core.ApplicationScope
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AdMobController @Inject constructor(
    @ApplicationContext private val context: Context,
    @ApplicationScope private val scope: CoroutineScope,
) : AdsController {
    private val consentInformation: ConsentInformation = UserMessagingPlatform.getConsentInformation(context)
    private val initialized = AtomicBoolean(false)
    private val _canShowAds = MutableStateFlow(false)
    override val canShowAds: StateFlow<Boolean> = _canShowAds.asStateFlow()
    private val _privacyRequired = MutableStateFlow(false)
    override val privacyOptionsRequired: StateFlow<Boolean> = _privacyRequired.asStateFlow()
    override val bannerAdUnitId: String = BuildConfig.ADMOB_BANNER_ID

    override fun gatherConsent(activity: Activity) {
        val params = ConsentRequestParameters.Builder().build()
        consentInformation.requestConsentInfoUpdate(
            activity,
            params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                    updatePrivacyRequirement()
                    initializeIfAllowed()
                }
            },
            {
                // Sin conexión o error: se usa el último consentimiento conocido.
                updatePrivacyRequirement()
                initializeIfAllowed()
            },
        )
        // Consentimiento de una sesión anterior: se puede inicializar ya, en paralelo.
        initializeIfAllowed()
    }

    override fun showPrivacyOptions(activity: Activity, onDone: () -> Unit) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) {
            updatePrivacyRequirement()
            _canShowAds.value = consentInformation.canRequestAds() && initialized.get()
            onDone()
        }
    }

    private fun updatePrivacyRequirement() {
        _privacyRequired.value = consentInformation.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    }

    private fun initializeIfAllowed() {
        if (!consentInformation.canRequestAds()) return
        if (!initialized.compareAndSet(false, true)) {
            _canShowAds.value = true
            return
        }
        // La inicialización hace trabajo pesado: fuera del hilo principal.
        scope.launch(Dispatchers.IO) {
            MobileAds.initialize(context) { _canShowAds.value = true }
        }
    }
}
