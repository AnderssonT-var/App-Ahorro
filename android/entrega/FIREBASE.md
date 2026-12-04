# Activar las metas compartidas (Firebase)

Las metas compartidas necesitan un lugar en internet donde se guarden para que todos los integrantes las vean. Se usa **Firebase**, de Google, en su plan gratuito (Spark). Las metas personales siguen solo en el teléfono.

Mientras no hagas esto, la app compila y funciona igual, pero la sección **Metas compartidas** no aparece.

Tiempo: unos 10 minutos. Necesitas la cuenta de Google con la que manejas Tovel.

---

## 1. Crear el proyecto

1. Entra a https://console.firebase.google.com y toca **Crear un proyecto**.
2. Nombre: **Ahorro Tovel** (el identificador queda como `ahorro-tovel` o parecido).
3. Google Analytics: **desactívalo** (no se usa).

## 2. Registrar la app de Android

1. En la portada del proyecto, toca el ícono de **Android**.
2. Nombre del paquete: **`com.tovel.ahorro`** · Apodo: `Ahorro Android`. El SHA-1 no hace falta.
3. Firebase ofrece descargar `google-services.json`: **no lo necesitas** (la app lee tres datos de `firebase.properties`). Si lo descargas, no lo subas a GitHub.

## 3. Copiar los tres datos a `firebase.properties`

En Firebase: **⚙ Configuración del proyecto › General**.

- **ID del proyecto** → `FIREBASE_PROJECT_ID`
- En **Tus apps › Ahorro Android**: **ID de la app** (empieza con `1:` y tiene `:android:`) → `FIREBASE_APP_ID`
- **Clave de API web** → `FIREBASE_API_KEY`

Crea el archivo junto a `gradle.properties` (en la carpeta `android/` del repo). Está en `.gitignore`, así que nunca se sube:

```bash
cd ~/Documents/Tovel/"02 Proyectos"/"12 Ahorro iOS"/código/android
cat > firebase.properties <<'EOF'
FIREBASE_PROJECT_ID=ahorro-tovel
FIREBASE_APP_ID=1:000000000000:android:0000000000000000
FIREBASE_API_KEY=AIza...
EOF
```

(Reemplaza los valores de ejemplo por los tuyos.) Guarda una copia en `Documentos/Tovel/01 Gestión Tovel/Llaves y firmas/ahorro-android/`.

## 4. Activar el acceso anónimo

**Compilación › Authentication › Comenzar › Método de acceso › Anónimo › Habilitar › Guardar.**

Así cada teléfono tiene una identidad sin pedir correo ni contraseña.

## 5. Crear la base de datos

1. **Compilación › Firestore Database › Crear base de datos**.
2. Edición **Standard**. Ubicación: **`us-east1` (Carolina del Sur)** o la que te quede más cerca de Ecuador. No se puede cambiar después.
3. Empieza en **modo de producción**.

## 6. Publicar las reglas de seguridad

**Firestore Database › Reglas**: borra lo que haya, pega el contenido completo de `android/firebase/firestore.rules` y toca **Publicar**.

Estas reglas hacen que:
- Solo los integrantes vean una meta, sus integrantes y sus aportes.
- Para entrar haga falta el código de invitación correcto.
- Solo el moderador pueda editar la meta, quitar integrantes o eliminarla.
- Cada quien solo registre aportes a su nombre, y nadie pueda modificarlos (solo deshacerlos o que el moderador los borre).

No hacen falta índices compuestos: las consultas de la app usan los índices automáticos.

## 7. Proteger la clave (recomendado)

En https://console.cloud.google.com › mismo proyecto › **APIs y servicios › Credenciales**, abre la clave de Android que creó Firebase:
- **Restricciones de aplicación**: Apps para Android → agrega `com.tovel.ahorro` con el **SHA-1 de tu llave de subida** y el **SHA-1 de la firma de Google Play** (Play Console › Configuración › Integridad de la app).
- Opcional más adelante: **App Check** con Play Integrity, para que solo tu app oficial pueda usar la base de datos.

## 8. Compilar y probar

```bash
./gradlew :app:assembleDebug
```

Instala en dos teléfonos (o un teléfono y el emulador):
1. En el primero: **Crear meta compartida** (necesita Pro; en debug puedes usar una cuenta de prueba de licencias) y comparte el código.
2. En el segundo: **Unirme con un código**, escribe tu nombre y aporta.
3. En el primero aparece el aporte al instante; con la app cerrada llega la notificación en unos 15 minutos.

Luego `./gradlew bundleRelease` como siempre (COMPILAR-EN-LA-MAC.md, paso 9).

---

## Cuánto cuesta

El plan gratuito de Firestore incluye por día **50 000 lecturas, 20 000 escrituras y 20 000 borrados**, y **1 GiB** guardado (se reinicia a medianoche, hora del Pacífico). Para empezar sobra:
- Abrir una meta compartida lee la meta, sus integrantes y sus aportes (hasta 500).
- La revisión en segundo plano cada ~15 minutos solo lee los aportes nuevos.

Si un día la app crece mucho, Firebase avisa al acercarse al límite; ahí se decide si pasar al plan de pago (Blaze).

## Notificaciones al instante (opcional, más adelante)

Hoy la notificación llega al momento si la app está abierta y en unos 15 minutos si está cerrada (es el mínimo que Android permite para revisar en segundo plano). Para que llegue al instante con la app cerrada hace falta **Firebase Cloud Messaging + una Cloud Function**, y las Cloud Functions solo funcionan en el plan Blaze (de pago por uso, con tarjeta). Se puede agregar sin cambiar nada de lo anterior.

## Borrado de datos

Cada persona puede borrar sus datos compartidos desde **Ajustes › Metas compartidas › Borrar mis datos compartidos**. Si alguien lo pide por correo, puedes borrarlo a mano en **Firestore Database › Datos** (la meta está en `goals`, sus integrantes en `members` y los aportes en `contributions`).
