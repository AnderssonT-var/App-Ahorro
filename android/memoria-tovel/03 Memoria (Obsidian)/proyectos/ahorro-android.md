---
proyecto: 20 Ahorro Android
estado: código terminado · pendiente firma y publicación
versión: 1.0.0 (versionCode 1)
actualizado: 2026-12-04
tags: [proyecto, android, google-play, ingreso-pasivo, tovel]
---

# Ahorro Android

Versión Android de [[ahorro]] para Google Play. Objetivo: ingreso pasivo con un banner discreto y la compra única **Ahorro Pro** (`ahorro_pro`, US$2.99 sugerido). 100 % sin servidor.

Historial: [[20 Ahorro Android]] · Carpeta: `Documentos/Tovel/02 Proyectos/20 Ahorro Android/`

## Estado
| Parte | Estado |
|---|---|
| Código y funciones | ✔ Terminado |
| Pruebas (94: dominio, Room, migración, PDF, flujos Compose) | ✔ Pasan en la nube |
| Lint y ktlint | ✔ Limpios |
| Release R8 (AAB 12,5 MB) | ✔ Armado sin firmar |
| Política de privacidad | ✔ Publicada en el sitio de Tovel |
| Ficha de Play, ícono, gráfico, seguridad de datos | ✔ En `entrega/` |
| Llave de firma | ✘ Crear en la Mac (COMPILAR paso 3) |
| Recorrido en emulador, Baseline Profile, capturas | ✘ En la Mac |
| Play Console (app, producto, AdMob, prueba cerrada) | ✘ Lo hace Andersson |

## Ubicaciones
- GitHub: AnderssonT-var/ahorro-android (privado)
- Llave: `01 Gestión Tovel/Llaves y firmas/ahorro-android/`
- AdMob real: `código/ads.properties` (fuera de git)
- Privacidad: https://anderssont-var.github.io/AnderssonT-var.github/privacidad-ahorro.html

## Decisiones clave
- targetSdk 36 (exigido por Play desde el 31/08/2026); compileSdk 37.2 porque AndroidX lo exige.
- Kotlin 2.4.21 (Hilt aún no soporta 2.5).
- Dinero en centavos (Long); COP, ARS y CLP sin decimales.
- Gratis: 2 metas activas y 2 temas. Pro: ilimitado, 6 temas, portada, widget, PDF, bloqueo, programados, respaldo, sin anuncios.
- Los depósitos manuales no cambian las casillas (el reto de 52 semanas conserva "semana n = n"); Recalcular redistribuye solo las pendientes.
- Todas las decisiones: `código/DECISIONES.md`.

## Siguiente paso
1. `entrega/COMPILAR-EN-LA-MAC.md` (subir a GitHub si hace falta, llave, pruebas, emulador, capturas, .aab firmado).
2. `entrega/LISTA-PLAY-CONSOLE.md` (crear app, `ahorro_pro`, AdMob, prueba cerrada 12×14 días, producción).
3. Al publicar: agregar al sitio de Tovel y a El desarrollador.
