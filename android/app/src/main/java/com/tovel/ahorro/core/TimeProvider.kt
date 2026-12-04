package com.tovel.ahorro.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/** Hora y día local. La zona se lee en cada llamada: si el usuario viaja, "hoy" cambia con él. */
interface TimeProvider {
    fun now(): Instant
    fun zone(): ZoneId
    fun today(): LocalDate = now().atZone(zone()).toLocalDate()
}

@Singleton
class SystemTimeProvider @Inject constructor() : TimeProvider {
    override fun now(): Instant = Instant.now()
    override fun zone(): ZoneId = ZoneId.systemDefault()
}

/** Pide al widget que se redibuje después de un cambio en los datos. */
interface WidgetUpdater {
    fun requestUpdate()
}
