# Ahorro · Android

App de metas y retos de ahorro de **Tovel** para Google Play. Convierte una meta en una tabla de casillas: cada vez que guardas dinero marcas una casilla y ves cómo avanzas. Versión Android de la app de iPhone, que está en la raíz de este mismo repositorio.

- 100 % sin servidor: todo queda en el teléfono, sin cuentas ni datos personales.
- Gratis con banner discreto + **Ahorro Pro** (pago único, producto `ahorro_pro`).
- Español (principal) e inglés. Paquete `com.tovel.ahorro`, minSdk 26, targetSdk 36.

## Funciones
Bienvenida · plantillas (52 semanas, 100 sobres, 365 días, meta libre) · tablas secuenciales o de patrón variado que suman exacto · casillas con háptica y Deshacer · depósitos rápidos, manuales y programados · hitos 50/75/100 % · gráfico · calendario con racha · ritmo semanal y simulador · recalcular · archivar, duplicar, eliminar · recordatorio inteligente · widget Glance · reporte PDF · respaldo JSON · bloqueo biométrico · 6 temas, claro/oscuro · 8 monedas.

## Stack
Kotlin 2.4 · Jetpack Compose (Material 3) · MVVM con StateFlow · Hilt · Room (esquemas en `app/schemas`, migración 1→2) · DataStore · Navigation Compose tipada · WorkManager · Glance · BiometricPrompt · Play Billing 9.1 · Google Mobile Ads 25.5 + UMP 4 · PdfDocument · R8. Versiones en `gradle/libs.versions.toml`.

## Estructura
```
app/src/main/java/com/tovel/ahorro/
├── domain/      Dinero en centavos, generador de tablas, recalcular, ritmo, racha, programados, límites
├── data/        Room, repositorio, DataStore, respaldo JSON, portadas
├── billing/     BillingRepository (Play y falso) + lógica de compra pura
├── ads/         AdsController (AdMob + UMP y falso)
├── work/        Depósitos programados y recordatorio (WorkManager)
├── widget/      Widget Glance
├── pdf/         Reporte PDF
├── security/    Bloqueo biométrico
└── ui/          Pantallas Compose, tema y navegación
baselineprofile/ Generador del Baseline Profile
entrega/         Ficha de Play, imágenes, seguridad de datos, COMPILAR-EN-LA-MAC, LISTA-PLAY-CONSOLE
memoria-tovel/   Notas para copiar a la memoria de Tovel (Obsidian)
tools/           Generadores de textos e imágenes
```

## Compilar y probar
```bash
./gradlew testDebugUnitTest ktlintCheck lintDebug   # 94 pruebas
./gradlew bundleRelease                              # AAB (firma desde la Mac)
```
Guía completa: [entrega/COMPILAR-EN-LA-MAC.md](entrega/COMPILAR-EN-LA-MAC.md) · Publicación: [entrega/LISTA-PLAY-CONSOLE.md](entrega/LISTA-PLAY-CONSOLE.md) · Decisiones: [DECISIONES.md](DECISIONES.md) · Estado: [RESUMEN-FINAL.md](RESUMEN-FINAL.md)

Textos: se editan en `tools/strings_data.py` y se generan con `python3 tools/gen_strings.py`.

## Secretos (nunca en git)
- Firma: `Documentos/Tovel/01 Gestión Tovel/Llaves y firmas/ahorro-android/firma.properties`
- AdMob real: `ads.properties` en la raíz (sin él se usan los IDs de prueba de Google)

[Política de privacidad](https://anderssont-var.github.io/AnderssonT-var.github/privacidad-ahorro.html)

---
Desarrollado por A.T. · Tovel
