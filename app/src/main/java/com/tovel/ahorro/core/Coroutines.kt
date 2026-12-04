package com.tovel.ahorro.core

import javax.inject.Qualifier

/** Alcance de corrutinas que vive lo mismo que la app. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope
