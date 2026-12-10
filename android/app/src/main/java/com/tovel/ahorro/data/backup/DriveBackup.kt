package com.tovel.ahorro.data.backup

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Resultado de pedir permiso a Google. */
sealed interface DriveAuth {
    /** Hay token y correo: se puede subir o bajar. */
    data class Ready(val token: String, val email: String?) : DriveAuth

    /** Google necesita que la persona elija cuenta y acepte: abrir [intent]. */
    data class NeedsConsent(val intent: PendingIntent) : DriveAuth

    data class Failed(val error: Throwable?) : DriveAuth
}

/**
 * Respaldo en Google Drive sin servidor propio: el archivo vive en la carpeta oculta
 * de la app ("appDataFolder") dentro del Drive de la persona. Solo esta app lo ve;
 * ni Tovel ni nadie más tiene acceso. Usa el permiso drive.appdata (no sensible).
 */
@Singleton
class DriveBackup @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val request = AuthorizationRequest.builder()
        .setRequestedScopes(listOf(Scope(SCOPE_APPDATA), Scope("email")))
        .build()

    /** Pide (o renueva en silencio) el permiso. */
    suspend fun authorize(): DriveAuth = try {
        toAuth(Identity.getAuthorizationClient(context).authorize(request).await())
    } catch (e: Exception) {
        DriveAuth.Failed(e)
    }

    /** Lee la respuesta de la pantalla de Google tras [DriveAuth.NeedsConsent]. */
    suspend fun fromConsent(data: Intent?): DriveAuth = try {
        toAuth(Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data))
    } catch (e: Exception) {
        DriveAuth.Failed(e)
    }

    private suspend fun toAuth(result: AuthorizationResult): DriveAuth {
        if (result.hasResolution()) return DriveAuth.NeedsConsent(result.pendingIntent!!)
        val token = result.accessToken ?: return DriveAuth.Failed(null)
        return DriveAuth.Ready(token, runCatching { email(token) }.getOrNull())
    }

    /** Correo de la cuenta (solo para mostrarlo en Ajustes; no se envía a ningún lado). */
    suspend fun email(token: String): String? = withContext(Dispatchers.IO) {
        val body = http("GET", "https://www.googleapis.com/oauth2/v3/userinfo", token)
        JSONObject(body).optString("email").ifBlank { null }
    }

    /** Sube (o reemplaza) el respaldo. */
    suspend fun upload(token: String, json: String) = withContext(Dispatchers.IO) {
        val existing = findFileId(token)
        if (existing != null) {
            http("PATCH", "$UPLOAD/$existing?uploadType=media", token, json, "application/json")
        } else {
            val boundary = "ahorro" + System.currentTimeMillis()
            val meta = JSONObject().put("name", FILE_NAME).put("parents", org.json.JSONArray().put("appDataFolder")).toString()
            val body = "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n" +
                "--$boundary\r\nContent-Type: application/json\r\n\r\n$json\r\n--$boundary--"
            http("POST", "$UPLOAD?uploadType=multipart", token, body, "multipart/related; boundary=$boundary")
        }
        Unit
    }

    /** Descarga el respaldo; null si todavía no hay ninguno en Drive. */
    suspend fun download(token: String): String? = withContext(Dispatchers.IO) {
        val id = findFileId(token) ?: return@withContext null
        http("GET", "$FILES/$id?alt=media", token)
    }

    /** Borra el respaldo de Drive (al cerrar sesión, si la persona lo pide). */
    suspend fun delete(token: String) = withContext(Dispatchers.IO) {
        findFileId(token)?.let { http("DELETE", "$FILES/$it", token) }
        Unit
    }

    /** Quita el permiso que la app tenía en la cuenta. */
    suspend fun revoke(token: String) = withContext(Dispatchers.IO) {
        runCatching {
            http(
                "POST",
                "https://oauth2.googleapis.com/revoke?token=" + URLEncoder.encode(token, "UTF-8"),
                null,
                "",
                "application/x-www-form-urlencoded",
            )
        }
        Unit
    }

    private fun findFileId(token: String): String? {
        val q = URLEncoder.encode("name = '$FILE_NAME' and trashed = false", "UTF-8")
        val body = http("GET", "$FILES?spaces=appDataFolder&fields=files(id)&q=$q", token)
        val files = JSONObject(body).optJSONArray("files") ?: return null
        return if (files.length() > 0) files.getJSONObject(0).getString("id") else null
    }

    private fun http(method: String, url: String, token: String?, body: String? = null, type: String? = null): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            // HttpURLConnection no admite PATCH: se usa el encabezado de reemplazo que acepta Google.
            if (method == "PATCH") {
                conn.requestMethod = "POST"
                conn.setRequestProperty("X-HTTP-Method-Override", "PATCH")
            } else {
                conn.requestMethod = method
            }
            conn.connectTimeout = 15_000
            conn.readTimeout = 30_000
            token?.let { conn.setRequestProperty("Authorization", "Bearer $it") }
            if (body != null) {
                conn.doOutput = true
                type?.let { conn.setRequestProperty("Content-Type", it) }
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IOException("Drive $code")
            return text
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        const val SCOPE_APPDATA = "https://www.googleapis.com/auth/drive.appdata"
        const val FILE_NAME = "ahorro-respaldo.json"
        private const val FILES = "https://www.googleapis.com/drive/v3/files"
        private const val UPLOAD = "https://www.googleapis.com/upload/drive/v3/files"
    }
}
