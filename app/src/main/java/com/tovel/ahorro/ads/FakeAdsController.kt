package com.tovel.ahorro.ads

import android.app.Activity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Controlador de anuncios para pruebas: nunca carga nada de red. */
class FakeAdsController(showAds: Boolean = false) : AdsController {
    override val canShowAds: StateFlow<Boolean> = MutableStateFlow(showAds)
    override val privacyOptionsRequired: StateFlow<Boolean> = MutableStateFlow(false)
    override val bannerAdUnitId: String = "test"
    var consentRequests = 0
        private set

    override fun gatherConsent(activity: Activity) {
        consentRequests++
    }

    override fun showPrivacyOptions(activity: Activity, onDone: () -> Unit) = onDone()
}
