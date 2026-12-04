# 20 · Ahorro Android

App Android de metas y retos de ahorro de Tovel, para Google Play. Versión Android de Ahorro iPhone. Firma: "Desarrollado por A.T.".

## Estado (4 de diciembre de 2026)
- Código 100 % terminado: compila, 94 pruebas pasan, lint y ktlint limpios, release con R8 armado.
- Falta en la Mac: crear la llave, firmar, recorrer la app en el emulador, Baseline Profile y capturas.
- Falta en Play Console: crear la app, producto `ahorro_pro`, IDs de AdMob, prueba cerrada (12 probadores, 14 días) y producción.

## Dónde está cada cosa
- Código: `código/` (clon de https://github.com/AnderssonT-var/ahorro-android, privado)
- Llave de firma: `Documentos/Tovel/01 Gestión Tovel/Llaves y firmas/ahorro-android/` (`ahorro-release.jks`, `firma.properties`, `LEEME.md`). Nunca a GitHub.
- IDs reales de AdMob: `código/ads.properties` (fuera de git).
- Guías: `código/entrega/COMPILAR-EN-LA-MAC.md` y `código/entrega/LISTA-PLAY-CONSOLE.md`
- Ficha de Play, imágenes y respuestas de seguridad de datos: `código/entrega/`
- Decisiones tomadas: `código/DECISIONES.md` · Estado detallado: `código/RESUMEN-FINAL.md`

## Enlaces
- Política de privacidad: https://anderssont-var.github.io/AnderssonT-var.github/privacidad-ahorro.html
- Versión iPhone: https://github.com/AnderssonT-var/ahorro-ios
- Demo web: https://anderssont-var.github.io/AnderssonT-var.github/demos/ahorro/

## Datos técnicos
Kotlin 2.4, Compose Material 3, Hilt, Room, DataStore, WorkManager, Glance, Play Billing 9.1, AdMob 25.5 + UMP. Paquete `com.tovel.ahorro`, minSdk 26, targetSdk 36, compileSdk 37.2.
