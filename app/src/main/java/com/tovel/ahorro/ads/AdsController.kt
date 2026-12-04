package com.tovel.ahorro.ads

import android.app.Activity
import kotlinx.coroutines.flow.StateFlow

/**
 * Anuncios detrás de una interfaz. Primero se pide el consentimiento con UMP
 * y solo después se inicializa AdMob y se cargan banners.
 */
interface AdsController {
    /** true cuando UMP permite pedir anuncios y AdMob ya está inicializado. */
    val canShowAds: StateFlow<Boolean>

    /** true si el usuario debe tener un acceso a "Opciones de privacidad" (por ejemplo, en la UE). */
    val privacyOptionsRequired: StateFlow<Boolean>

    val bannerAdUnitId: String

    /** Pide/actualiza el consentimiento y, si procede, inicializa AdMob. No hace nada si el usuario es Pro. */
    fun gatherConsent(activity: Activity)

    fun showPrivacyOptions(activity: Activity, onDone: () -> Unit = {})
}
