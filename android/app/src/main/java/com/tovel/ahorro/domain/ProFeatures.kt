package com.tovel.ahorro.domain

/** Funciones que requieren Ahorro Pro. */
enum class ProFeature {
    UNLIMITED_GOALS,
    ALL_THEMES,
    COVER_PHOTO,
    WIDGET,
    PDF,
    BIOMETRIC,
    SCHEDULED,
    BACKUP,
    SHARED_GOALS,
    NO_ADS,

    /** Más de un recordatorio por meta. */
    MORE_REMINDERS,

    /** Colores de acento y letras extra. */
    APPEARANCE,
}

/** Recordatorios por meta en la versión gratis. */
const val FREE_REMINDERS_PER_GOAL = 1

object FreeLimits {
    const val MAX_ACTIVE_GOALS_FREE = 2

    fun canCreateGoal(activeGoals: Int, isPro: Boolean): Boolean = isPro || activeGoals < MAX_ACTIVE_GOALS_FREE

    fun canUseTheme(theme: GoalTheme, isPro: Boolean): Boolean = isPro || theme.isFree

    fun canUse(feature: ProFeature, isPro: Boolean): Boolean = isPro

    fun showAds(isPro: Boolean): Boolean = !isPro
}
