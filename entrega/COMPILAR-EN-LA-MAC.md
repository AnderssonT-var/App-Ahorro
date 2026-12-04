# Compilar Ahorro en la Mac

Pasos en orden. Cada bloque de código se copia y pega tal cual en la Terminal.
En macOS, la carpeta que Finder muestra como **Documentos** es `~/Documents`.

> Qué ya se hizo en la nube: el proyecto compila, pasan las 94 pruebas (unitarias, Room, migración, PDF y flujos de interfaz Compose con Robolectric), lint y ktlint están limpios y el release con R8 se armó (APK de 7 MB, AAB de 12,7 MB, sin firmar).
> Qué falta y solo puede hacerse en la Mac: firmar, recorrer la app en un emulador o teléfono real, generar el Baseline Profile y sacar las capturas.

---

## 0. Subir el código a GitHub (solo la primera vez)

La sesión en la nube no tenía permiso para **crear** repositorios en tu cuenta, así que el código llegó como el archivo `ahorro-android.bundle` (todo el historial de git).

1. Crea el repo vacío y privado en https://github.com/new
   - Owner: **AnderssonT-var** · Nombre: **ahorro-android** · **Private** · sin README, sin .gitignore, sin licencia.
2. Si el repo ya tiene el código (lo subió Claude en otra sesión), salta al paso 1.
3. Si no, sube el bundle (estando en la carpeta donde lo descargaste, normalmente Descargas):

```bash
cd ~/Downloads
git clone ahorro-android.bundle ahorro-android-tmp
cd ahorro-android-tmp
git remote set-url origin https://github.com/AnderssonT-var/ahorro-android.git
git push -u origin main
cd .. && rm -rf ahorro-android-tmp
```

## 1. Clonar en la carpeta de Tovel

```bash
mkdir -p ~/Documents/Tovel/"02 Proyectos"/"20 Ahorro Android"
cd ~/Documents/Tovel/"02 Proyectos"/"20 Ahorro Android"
git clone https://github.com/AnderssonT-var/ahorro-android.git código
```

## 2. Abrir en Android Studio

1. Instala o actualiza **Android Studio** (última versión estable) desde https://developer.android.com/studio
2. **File → Open…** y elige `Documentos/Tovel/02 Proyectos/20 Ahorro Android/código`.
3. Si pregunta, acepta **Trust project** y deja que sincronice Gradle (la primera vez descarga varias cosas; tarda unos minutos).
4. Si pide plataformas que faltan, acepta instalarlas: **Android SDK Platform 37.2** (para compilar) y **36** (la app apunta a Android 16).
5. JDK: usa el que trae Android Studio (*Settings → Build → Gradle → Gradle JDK → jbr-21*).

## 3. Crear la llave de firma (una sola vez, y guárdala para siempre)

Esta es la **llave de subida**. Google Play guarda su propia llave de la app (Play App Signing); si un día pierdes esta, Google permite cambiarla, pero evítalo.

```bash
mkdir -p ~/Documents/Tovel/"01 Gestión Tovel"/"Llaves y firmas"/ahorro-android
cd ~/Documents/Tovel/"01 Gestión Tovel"/"Llaves y firmas"/ahorro-android
keytool -genkeypair -v \
  -keystore ahorro-release.jks \
  -alias ahorro \
  -keyalg RSA -keysize 4096 -validity 10000 \
  -dname "CN=Andersson Toapanta Velez, O=Tovel, L=Quito, ST=Pichincha, C=EC"
```

Te pedirá una contraseña dos veces. Usa una larga y guárdala en tu gestor de contraseñas.

Crea `firma.properties` en esa misma carpeta (cambia las dos contraseñas):

```bash
cat > firma.properties <<'TXT'
storeFile=ahorro-release.jks
storePassword=CAMBIA_ESTA_CONTRASEÑA
keyAlias=ahorro
keyPassword=CAMBIA_ESTA_CONTRASEÑA
TXT
chmod 600 firma.properties ahorro-release.jks
```

Y un LEEME para el futuro:

```bash
cat > LEEME.md <<'TXT'
# Llave de firma de Ahorro (Android)

- ahorro-release.jks: llave de SUBIDA de Google Play (alias "ahorro", RSA 4096, válida hasta ~2054).
- firma.properties: la lee app/build.gradle.kts al compilar el release. Nunca va a GitHub.
- La llave de la app la guarda Google (Play App Signing).
- Si se pierde esta llave: Play Console → Ahorro → Prueba y lanzamiento → Configuración → Integridad de la app → Solicitar restablecimiento de la llave de subida.
- Copia de seguridad: guarda esta carpeta en un disco externo o bóveda cifrada.
TXT
```

El proyecto busca la firma en esa ruta automáticamente. Si algún día la mueves, compila con:
`./gradlew bundleRelease -Pahorro.firma="/ruta/nueva/firma.properties"`

## 4. IDs reales de AdMob (cuando los tengas, ver LISTA-PLAY-CONSOLE.md paso 5)

En la carpeta del código, crea `ads.properties` (está en `.gitignore`, nunca se sube):

```bash
cd ~/Documents/Tovel/"02 Proyectos"/"20 Ahorro Android"/código
cat > ads.properties <<'TXT'
ADMOB_APP_ID=ca-app-pub-XXXXXXXXXXXXXXXX~YYYYYYYYYY
ADMOB_BANNER_ID=ca-app-pub-XXXXXXXXXXXXXXXX/ZZZZZZZZZZ
TXT
```

Sin este archivo el release usa los IDs **de prueba** de Google (Gradle lo avisa con "ads.properties no existe"). Las versiones debug siempre usan los de prueba, así nunca tocas anuncios reales mientras pruebas.

## 5. Correr todas las pruebas

```bash
cd ~/Documents/Tovel/"02 Proyectos"/"20 Ahorro Android"/código
./gradlew testDebugUnitTest ktlintCheck lintDebug
```

Debe terminar en **BUILD SUCCESSFUL** con 94 pruebas. Informe: `app/build/reports/tests/testDebugUnitTest/index.html` (ábrelo con `open app/build/reports/tests/testDebugUnitTest/index.html`).

Si conectas un teléfono o abres un emulador, también puedes correr las pruebas instrumentadas:

```bash
./gradlew connectedDebugAndroidTest
```

## 6. Recorrer la app en el emulador

1. En Android Studio: **Device Manager → Create device → Pixel 9 → Android 16 (API 36)**. Crea también uno pequeño (Pixel 4a o "Small Phone") y una tablet (Pixel Tablet).
2. Elige la configuración **app** y pulsa ▶ (instala la versión debug, con anuncios de prueba).

Lista de qué revisar (marca cada uno):

- [ ] **Bienvenida**: 3 pantallas, elegir moneda, "Crear mi primera meta" abre el asistente.
- [ ] **Asistente**: las 4 plantillas; secuencial y patrón variado; casillas automáticas; fecha límite; tema, ícono y frase; vista previa; guardar.
- [ ] Temas bloqueados (Amanecer, Baya, Ámbar, Grafito) y foto de portada abren la pantalla **Pro**.
- [ ] **Detalle**: tocar casillas (vibra) y "Deshacer"; depósitos +5/+10/+20; depósito manual con nota y fecha; editar y eliminar depósitos.
- [ ] **Hitos** 50 %, 75 % y 100 % con animación solo la primera vez.
- [ ] **Recalcular** con una meta mayor y con una menor que lo ahorrado (debe avisar).
- [ ] Gráfico, calendario con racha, ritmo semanal (con fecha límite) y simulador.
- [ ] **Archivar, desarchivar, duplicar y eliminar** (con confirmación).
- [ ] **Límite gratis**: con 2 metas activas, "Nueva meta" abre Pro.
- [ ] **Pro**: el precio se lee de Play (en el emulador sin cuenta de prueba aparece "Cargando precio…"; es normal hasta configurar el producto, ver LISTA-PLAY-CONSOLE.md). "Restaurar compra".
- [ ] **Banner** abajo solo en Inicio; con Pro desaparece. En el emulador debe decir "Test Ad".
- [ ] **Ajustes**: moneda, tema claro/oscuro/automático, idioma (Español / English), recordatorios (pide permiso de notificaciones en Android 13+), respaldo exportar/importar, PDF de todas, calificar, privacidad y **Acerca de** con "Desarrollado por A.T." y la versión.
- [ ] **Widget**: mantén pulsado el escritorio → Widgets → Ahorro → "Marcar siguiente casilla" (sin Pro muestra el aviso).
- [ ] **Bloqueo biométrico** (Pro): en el emulador configura un PIN en Ajustes del sistema → Seguridad.
- [ ] **PDF**: menú ⋮ de una meta → Reporte PDF → se abre el menú Compartir; ábrelo y revisa que se vea bien.
- [ ] **Programados**: crea uno semanal con inicio hoy; aparece como depósito.
- [ ] **Robustez**: girar la pantalla en el asistente y en el detalle; botón atrás en cada pantalla; modo avión; letra al 200 % (*Ajustes del sistema → Pantalla → Tamaño de fuente* al máximo); TalkBack activado (todas las casillas se leen); "Quitar animaciones" en Accesibilidad.
- [ ] **Muerte del proceso**: Opciones de desarrollador → "No mantener actividades" activado, sal y vuelve durante el asistente.
- [ ] **Release minificado** (R8): instala el release firmado (paso 9) en el emulador y repite lo esencial (crear meta, marcar casilla, abrir Pro, PDF y respaldo):
  `adb install -r app/build/outputs/apk/release/app-release.apk` (tras `./gradlew assembleRelease`).

## 7. Generar el Baseline Profile (mejora el arranque)

Con un emulador encendido (API 28 o más):

```bash
./gradlew :app:generateReleaseBaselineProfile
```

Crea `app/src/release/generated/baselineProfiles/baseline-prof.txt`. Súbelo a git:

```bash
git add app/src/release/generated && git commit -m "Baseline Profile generado" && git push
```

## 8. Capturas: 8 por idioma

Usa el emulador **Pixel 9 (API 36)**, tema claro, con metas de ejemplo que se vean bien (por ejemplo "Viaje a la playa" con el reto de 52 semanas al 62 %, "Moto" con patrón variado y "Fondo de emergencia" con fecha límite). Con Pro activo para que no salga el banner de prueba (en debug puedes comprar con una cuenta de prueba de licencias, ver LISTA-PLAY-CONSOLE.md paso 4).

Las 8 capturas, en este orden:
1. Inicio con el total ahorrado y 3 metas.
2. Detalle con portada, progreso e hitos.
3. Casillas de la meta (algunas marcadas).
4. Gráfico de avance y calendario con racha.
5. Ritmo semanal y simulador.
6. Asistente: elegir plantilla.
7. Widget en la pantalla de inicio.
8. Pantalla Ahorro Pro (o Ajustes en modo oscuro).

Saca cada una con el botón de cámara del emulador o con:

```bash
mkdir -p ~/Desktop/capturas-ahorro/es
adb exec-out screencap -p > ~/Desktop/capturas-ahorro/es/01-inicio.png
```

Luego cambia el idioma de la app a English (Ajustes → Idioma) y repite en `~/Desktop/capturas-ahorro/en/`.
Requisitos de Play: PNG o JPG, entre 320 y 3840 px por lado, proporción hasta 2:1 (las del Pixel 9 sirven tal cual).

## 9. Generar el .aab firmado

```bash
cd ~/Documents/Tovel/"02 Proyectos"/"20 Ahorro Android"/código
./gradlew clean bundleRelease
jarsigner -verify -verbose:summary app/build/outputs/bundle/release/app-release.aab | tail -3
open app/build/outputs/bundle/release/
```

`jarsigner` debe decir **jar verified**. Ese `app-release.aab` es el que subes a Play Console (LISTA-PLAY-CONSOLE.md).

Para cada versión nueva: sube `versionCode` (+1) y `versionName` en `app/build.gradle.kts`.

## Si algo falla

- *"SDK location not found"*: Android Studio crea `local.properties` al abrir el proyecto; ábrelo una vez antes de usar la Terminal.
- *"Installed Build Tools/Platform missing"*: Android Studio → Settings → Android SDK → instala **Android 37.2** y **Android 16 (36)**.
- *Release sin firmar* (`app-release-unsigned.apk`): revisa que exista `firma.properties` en `Documentos/Tovel/01 Gestión Tovel/Llaves y firmas/ahorro-android/`.
- *Memoria insuficiente al compilar*: en `gradle.properties` sube `org.gradle.jvmargs` a `-Xmx4g` (la Mac tiene más memoria que la nube).
