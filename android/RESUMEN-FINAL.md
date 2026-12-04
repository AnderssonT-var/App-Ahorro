# Resumen final · Ahorro Android 1.0.0

Fecha: 4 de diciembre de 2026. Trabajo hecho en la nube, sin preguntas; cada elección está en [DECISIONES.md](DECISIONES.md).

## Qué se construyó
La app Android completa de **Ahorro** (paquete `com.tovel.ahorro`): Kotlin + Jetpack Compose (Material 3), MVVM con StateFlow, Hilt, Room con migración, DataStore, Navigation tipada, WorkManager, widget Glance, BiometricPrompt, Google Play Billing 9.1, AdMob 25.5 con consentimiento UMP y PDF con PdfDocument. Sin servidor: todo queda en el teléfono.

## Estado de cada punto del encargo

### 1–3. Contexto, entorno y reglas técnicas
| Punto | Estado |
|---|---|
| Referencia de la app de iPhone (pantallas, textos, colores, lógica) | ✔ |
| Entorno Android en la nube (JDK 21, SDK, Gradle) y compilación real | ✔ Los servidores de Google estaban accesibles: todo se compiló y probó de verdad |
| Código en GitHub con commits por fase | ✔ Por decisión de Andersson, va en el repo de la app de iPhone `AnderssonT-var/ahorro-ios`, carpeta `android/`, con todo su historial (en vez de un repo `ahorro-android` aparte) |
| Copia en la Mac | ✘ La Mac no estaba conectada; todo va por GitHub |
| Stack completo con versiones fijas en `gradle/libs.versions.toml` | ✔ |
| minSdk 26 · targetSdk 36 (lo que exige Play hoy) | ✔ compileSdk 37.2 porque AndroidX lo exige (Play no limita compileSdk) |
| Dinero en centavos (Long), formato por moneda e idioma | ✔ |
| Fechas con java.time y día local para la racha | ✔ |
| Permisos mínimos; selector de fotos; respaldo con SAF | ✔ (los de anuncios y facturación los agregan esos SDK) |
| Release con R8, shrinkResources y reglas ProGuard | ✔ Clases críticas verificadas en el mapa de R8 |
| BillingRepository (falso y real) y AdsController (IDs de prueba en debug, `ads.properties` en release) | ✔ |
| Firma leída de `firma.properties` fuera del repo | ✔ (la llave la creas tú, paso 3) |

### 4. Funciones
| Función | Estado |
|---|---|
| 1. Bienvenida (3 pantallas y "Crear mi primera meta") | ✔ |
| 2. Inicio (total, tarjetas, estados vacíos, banner solo aquí y sin Pro) | ✔ |
| 3. Asistente: 4 plantillas, secuencial / patrón variado exacto, monto, casillas, fecha, 6 temas, ícono, portada, frase, vista previa | ✔ |
| 4. Detalle: portada, progreso, hitos con animación (respeta "quitar animaciones"), casillas con háptica y Deshacer, depósitos rápidos y manuales, lista editable, gráfico, calendario con racha, ritmo, simulador, recalcular, programados, archivar/duplicar/eliminar | ✔ |
| 5. Recordatorio inteligente (máximo uno al día) | ✔ |
| 6. Widget Glance con "Marcar siguiente casilla" | ✔ |
| 7. Reporte PDF de una meta o de todas | ✔ |
| 8. Ajustes completos con Acerca de ("Desarrollado por A.T." y versión) | ✔ |
| 9. Español e inglés, textos en strings.xml con plurales | ✔ 384 textos y 15 plurales; ningún texto fijo en el código |
| 10. Metas compartidas (agregado el 4 dic 2026): crear con código de invitación, unirse, moderador, integrantes, aportes con nota y Deshacer, historial desplegable por participante, notificaciones, salir/quitar/eliminar, borrar mis datos | ✔ en código y pruebas (con repositorio falso). ✘ Falta crear el proyecto de Firebase y probar entre dos teléfonos: [entrega/FIREBASE.md](entrega/FIREBASE.md) |

### 5. Gratis y Pro
✔ Crear metas compartidas es de Pro; unirse es gratis. Límites gratis (2 metas, 2 temas), pantalla Pro (precio de Play, "Pago único, para siempre", "Restaurar compra"), acknowledge, pendiente, cancelada, error, sin conexión, caché local revalidada con queryPurchases, banner adaptativo solo tras UMP.

### 6. Calidad
| Punto | Estado |
|---|---|
| Pruebas unitarias de todos los cálculos | ✔ 54 |
| Pruebas de Room (DAOs, repositorio y migración 1→2) | ✔ 16 |
| Respaldo, facturación (lógica real y falsa) y PDF | ✔ 19 |
| Pruebas de interfaz Compose de los flujos completos (bienvenida → plantillas → casillas → depósito → hitos → recalcular → PDF → respaldo → límite gratis → Pro → compra falsa → restaurar, más rotación y botón atrás) | ✔ 5 flujos con Robolectric |
| **Total** | **✔ 94 pruebas, 0 fallas** |
| Lint | ✔ 0 errores (3 avisos informativos del widget) |
| ktlint | ✔ |
| Release armado | ✔ AAB 12,5 MB y APK 6,2 MB (sin firmar) |
| Accesibilidad: descripciones, toques ≥ 48 dp, contraste AA calculado, TalkBack, texto al 200 % | ✔ en código; ✘ falta recorrerlo con TalkBack en un teléfono |
| Robustez: rotación, muerte del proceso, atrás, montos enormes, 0 y 50 metas, 365 casillas, sin internet | ✔ cubierto por pruebas y código |
| Baseline Profile | ✔ Módulo generador y perfil inicial; ✘ el perfil definitivo se genera en la Mac (sin emulador en la nube) |

Las pruebas encontraron 4 errores reales que se corrigieron: la navegación perdía el asistente al terminar la bienvenida, los avisos con "Deshacer" se cancelaban solos, la hoja de depósito se cerraba sin animación y los diálogos con campos de texto entraban en un ciclo de medida.

### 7. Diseño
✔ Paleta y 6 temas de la app de iPhone, animaciones de 150–300 ms, Material Symbols, ícono adaptativo con monocromático, SplashScreen API, tablets con contenido centrado. ✔ Revisión visual de las 68 capturas (teléfono, tablet, oscuro, inglés, letra al 200 %): se corrigieron montos con ",00" que se partían, flechas del calendario, "Casilla N" en el historial y el PDF, el hito que no oscurecía la barra, la letra grande, los colores del widget y el diseño en tablet (dos columnas). ✘ Falta probar en un teléfono real (Mac).

### 8. Entrega
| Archivo | Estado |
|---|---|
| `entrega/ficha-play.md` (es/en, límites verificados con `tools/check_listing.py`) | ✔ |
| `entrega/imagenes/icono-512.png` y `grafico-destacado-1024x500.png` | ✔ |
| `entrega/seguridad-y-clasificacion.md` (seguridad de los datos, clasificación, público) | ✔ |
| `entrega/COMPILAR-EN-LA-MAC.md` | ✔ |
| `entrega/LISTA-PLAY-CONSOLE.md` (con mensaje de WhatsApp) | ✔ |
| Política de privacidad publicada | ✔ https://anderssont-var.github.io/AnderssonT-var.github/privacidad-ahorro.html (subida al repo del sitio; la URL está en la app y en la ficha) |
| Capturas (8 por idioma) | ✔ `entrega/capturas-play/es` y `/en`, generadas con Roborazzi; más 52 de revisión (oscuro, inglés, tablet, letra 200 %, widget, PDF) con `-Pcapturas` |

### 9. Memoria de Tovel
✘ La Mac no estaba conectada. ✔ Las notas están listas en `memoria-tovel/` (LEEME del proyecto, ficha, historial, bitácora del día y fragmentos para "Historial general", "00 Empieza aquí", INDEX y la ficha de Ahorro iPhone). Copiarlas: `memoria-tovel/COMO-COPIAR.md`.

### 10. Límites respetados
✔ No se entró a Play Console, no se publicó nada y no hay IDs reales de AdMob.

## Pruebas: qué se corrió y qué falta
- **Corrido en la nube**: `./gradlew testDebugUnitTest ktlintCheck lintDebug assembleRelease bundleRelease` → todo exitoso (incluye el recorrido de capturas, 15 pruebas).
- **Falta en la Mac**: recorrer la app en emulador y teléfono (lista en COMPILAR paso 6, incluye el release minificado), `./gradlew :app:generateReleaseBaselineProfile` y el `.aab` **firmado**.

## Dónde está cada archivo
- Código y pruebas: `app/` · esquemas Room: `app/schemas/` · generador del perfil: `baselineprofile/`
- Entrega: `entrega/` · Memoria: `memoria-tovel/` · Decisiones: `DECISIONES.md`
- Textos: `tools/strings_data.py` (se regeneran con `tools/gen_strings.py`) · imágenes de Play: `tools/gen_play_images.py`

## Lo siguiente que debes hacer tú
1. **[entrega/FIREBASE.md](entrega/FIREBASE.md)**: crear el proyecto de Firebase (10 minutos) para activar las metas compartidas.
1. **[entrega/COMPILAR-EN-LA-MAC.md](entrega/COMPILAR-EN-LA-MAC.md)**: hacer `git pull` en el clon del repo (pasos 0 y 1), crear la llave, correr pruebas, recorrer la app, Baseline Profile y `.aab` firmado (las capturas ya están).
2. **[entrega/LISTA-PLAY-CONSOLE.md](entrega/LISTA-PLAY-CONSOLE.md)**: crear la app, el producto `ahorro_pro`, los IDs de AdMob, la prueba cerrada (12 probadores, 14 días) y producción.
3. Copiar `memoria-tovel/` a la bóveda y, al publicar, agregar Ahorro al sitio de Tovel y a El desarrollador.

---
Desarrollado por A.T. · Tovel
