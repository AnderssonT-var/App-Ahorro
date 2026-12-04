# Reglas de R8 para Ahorro.
# Room, Billing, Ads, UMP, WorkManager y Glance publican sus propias reglas
# (consumer-rules) dentro de sus AAR; aquí van las que necesita el código de la app.

# kotlinx.serialization: respaldo JSON y rutas de navegación tipadas.
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-dontnote kotlinx.serialization.**
-keepclassmembers @kotlinx.serialization.Serializable class com.tovel.ahorro.** {
    *** Companion;
    *** INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class com.tovel.ahorro.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.tovel.ahorro.**$$serializer { *; }

# Room: entidades y DAOs (Room ya trae reglas; se refuerzan los enums que se guardan por nombre).
-keep class com.tovel.ahorro.data.db.** { *; }
-keepclassmembers enum com.tovel.ahorro.domain.** { *; }

# Google Play Billing (refuerzo; la librería incluye reglas propias).
-keep class com.android.vending.billing.** { *; }
-keep class com.android.billingclient.api.** { *; }

# Google Mobile Ads y UMP (refuerzo; las librerías incluyen reglas propias).
-keep class com.google.android.gms.ads.** { *; }
-keep class com.google.android.ump.** { *; }
-dontwarn com.google.android.gms.**

# Trabajos de WorkManager creados por reflexión con HiltWorkerFactory.
-keep class * extends androidx.work.ListenableWorker {
    <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Acciones del widget (Glance las instancia por nombre de clase).
-keep class com.tovel.ahorro.widget.MarkNextCellAction { *; }
