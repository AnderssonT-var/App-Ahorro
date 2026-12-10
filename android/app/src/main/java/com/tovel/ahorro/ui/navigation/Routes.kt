package com.tovel.ahorro.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data object OnboardingRoute

@Serializable
data object HomeRoute

/** goalId = -1 crea una meta nueva; otro valor edita la meta indicada. */
@Serializable
data class WizardRoute(val goalId: Long = -1L)

@Serializable
data class DetailRoute(val goalId: Long)

@Serializable
data object SettingsRoute

@Serializable
data class ProRoute(val feature: String? = null)

@Serializable
data object AboutRoute

@Serializable
data object SharedCreateRoute

/** invite = true al recién crear la meta: el código de invitación se muestra arriba. */
@Serializable
data class SharedDetailRoute(val goalId: String, val invite: Boolean = false)

@Serializable
data object BadgesRoute
