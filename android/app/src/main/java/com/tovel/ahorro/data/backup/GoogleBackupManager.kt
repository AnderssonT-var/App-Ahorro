package com.tovel.ahorro.data.backup

import android.content.Intent
import com.tovel.ahorro.core.TimeProvider
import com.tovel.ahorro.data.GoalRepository
import com.tovel.ahorro.data.settings.SettingsStore
import javax.inject.Inject
import javax.inject.Singleton

/** Qué pasó al conectar o respaldar con Google. */
sealed interface GoogleResult {
    data object Done : GoogleResult
    data class NeedsConsent(val auth: DriveAuth.NeedsConsent) : GoogleResult
    data object NothingToRestore : GoogleResult
    data object Failed : GoogleResult
}

/**
 * Une el permiso de Google, el respaldo JSON de siempre ([BackupCodec]) y Drive.
 * Es opcional: si la persona no se conecta, la app funciona igual y todo queda en el teléfono.
 */
@Singleton
class GoogleBackupManager @Inject constructor(
    private val drive: DriveBackup,
    private val repository: GoalRepository,
    private val settings: SettingsStore,
    private val time: TimeProvider,
) {
    /** Paso 1 al tocar «Continuar con Google»: si hace falta, devuelve la pantalla de Google. */
    suspend fun connect(): GoogleResult = when (val auth = drive.authorize()) {
        is DriveAuth.NeedsConsent -> GoogleResult.NeedsConsent(auth)
        is DriveAuth.Ready -> finishConnect(auth)
        is DriveAuth.Failed -> GoogleResult.Failed
    }

    /** Paso 2: la persona eligió cuenta y aceptó en la pantalla de Google. */
    suspend fun onConsent(data: Intent?): GoogleResult = when (val auth = drive.fromConsent(data)) {
        is DriveAuth.Ready -> finishConnect(auth)
        else -> GoogleResult.Failed
    }

    private suspend fun finishConnect(auth: DriveAuth.Ready): GoogleResult {
        settings.setGoogleAccount(auth.email ?: "Google")
        return upload(auth.token)
    }

    /** Respaldo en silencio (trabajo diario o botón «Respaldar ahora»). */
    suspend fun backupNow(): GoogleResult {
        if (settings.current().googleAccount == null) return GoogleResult.Failed
        return when (val auth = drive.authorize()) {
            is DriveAuth.Ready -> upload(auth.token)
            is DriveAuth.NeedsConsent -> GoogleResult.NeedsConsent(auth)
            is DriveAuth.Failed -> GoogleResult.Failed
        }
    }

    private suspend fun upload(token: String): GoogleResult = try {
        val json = BackupCodec.encode(repository.allGoals(), settings.current().currency.code, time.now())
        drive.upload(token, json)
        settings.setGoogleBackupAt(time.now().toEpochMilli())
        GoogleResult.Done
    } catch (_: Exception) {
        GoogleResult.Failed
    }

    /** Descarga y valida el respaldo de Drive (no toca la base: la pantalla confirma primero). */
    suspend fun fetchRestore(): Pair<GoogleResult, BackupResult?> {
        val auth = drive.authorize()
        if (auth is DriveAuth.NeedsConsent) return GoogleResult.NeedsConsent(auth) to null
        if (auth !is DriveAuth.Ready) return GoogleResult.Failed to null
        return try {
            val text = drive.download(auth.token) ?: return GoogleResult.NothingToRestore to null
            GoogleResult.Done to BackupCodec.decode(text)
        } catch (_: Exception) {
            GoogleResult.Failed to null
        }
    }

    /** Cierra sesión: quita el permiso; las metas siguen en el teléfono y la copia en Drive queda. */
    suspend fun disconnect() {
        (drive.authorize() as? DriveAuth.Ready)?.let { drive.revoke(it.token) }
        settings.setGoogleAccount(null)
        settings.setGoogleBackupAt(0L)
    }
}
