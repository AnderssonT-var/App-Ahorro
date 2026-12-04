# Publicar Ahorro en Google Play: pasos en Play Console

Haz esto **después** de COMPILAR-EN-LA-MAC.md (necesitas el `app-release.aab` firmado).
Los nombres de los menús son los de Play Console en español; Google los cambia a veces de lugar, pero se buscan igual.

Requisito de Google hoy para cuentas personales creadas después del 13 de noviembre de 2023: **prueba cerrada con al menos 12 probadores inscritos durante 14 días seguidos** antes de poder pedir acceso a producción.
Fuente: https://support.google.com/googleplay/android-developer/answer/14151465

---

## 1. Crear la app
1. https://play.google.com/console → **Crear app**.
2. Nombre: `Ahorro: reto de ahorro y metas`
3. Idioma predeterminado: **Español (Latinoamérica) – es-419**
4. App o juego: **App** · Gratis o de pago: **Gratis** (Pro es una compra dentro de la app).
5. Acepta las declaraciones y pulsa **Crear app**.

## 2. Ficha y contenido de la app
1. **Presencia en la tienda → Ficha principal**: copia todo de `entrega/ficha-play.md` (español). Luego **Administrar traducciones → Agregar idioma → Inglés (Estados Unidos)** y copia la parte en inglés.
2. Sube `entrega/imagenes/icono-512.png`, `entrega/imagenes/grafico-destacado-1024x500.png` y las 8 capturas de cada idioma (`entrega/capturas-play/es/` para español y `entrega/capturas-play/en/` para inglés).
3. **Configuración de la tienda**: categoría **Finanzas**, correo `anderssontoapanta@gmail.com`, sitio web `https://anderssont-var.github.io/AnderssonT-var.github/`.
4. **Contenido de la app** (menú Política y programas): responde cada sección con `entrega/seguridad-y-clasificacion.md`:
   - Política de privacidad: `https://anderssont-var.github.io/AnderssonT-var.github/privacidad-ahorro.html`
   - Anuncios: **Sí** · ID de publicidad: **Sí** (Publicidad, Análisis)
   - Acceso a la app: sin restricciones
   - Clasificación del contenido (cuestionario IARC)
   - Público objetivo: 18+ (no niños)
   - Seguridad de los datos (tabla del documento)
   - Funciones financieras: no ofrece

> **Metas compartidas:** antes de subir la versión que las incluye, termina [FIREBASE.md](FIREBASE.md) y responde *Seguridad de los datos* con las filas marcadas con ★ en `seguridad-y-clasificacion.md` (nombre, montos de aportes, notas, ID anónimo y borrado de datos desde Ajustes). En la clasificación IARC, los usuarios **sí** pueden intercambiar contenido (dentro de metas con código).

## 3. Primera subida (prueba interna, para habilitar la compra)
Play solo deja crear productos cuando ya hay un AAB con el permiso de facturación.
1. **Prueba y lanzamiento → Pruebas → Prueba interna → Crear versión**.
2. Acepta **Play App Signing** (Google guarda la llave de la app; tu `.jks` queda como llave de subida).
3. Sube `app-release.aab`, nombre de la versión `1.0.0 (1)`, notas de `ficha-play.md` → **Guardar → Revisar versión → Lanzar**.
4. En **Probadores** crea la lista "Yo" con tu Gmail e instala desde el enlace en tu teléfono.

## 4. Producto `ahorro_pro`
1. **Monetizar con Play → Productos → Productos únicos → Crear producto único**.
2. ID del producto: **`ahorro_pro`** (exactamente así; la app lo busca por ese ID).
3. Nombre: `Ahorro Pro` · Descripción: `Metas ilimitadas, 6 temas, foto de portada, widget, PDF, bloqueo, depósitos programados, respaldo y sin anuncios. Pago único.`
4. Opción de compra: **Comprar** (no alquiler), sin vencimiento.
5. Precio: **US$2.99** → **Establecer precios** y deja que Play convierta a las demás monedas (puedes redondear MXN, COP, etc.).
6. Guarda y **Activa** el producto.
7. **Configuración → Pruebas de licencias**: añade tu Gmail y los de quienes prueben, con respuesta **RESPOND_NORMALLY**. Así compran Pro con tarjetas de prueba sin cobro real.
8. En tu teléfono (instalado desde la prueba interna) abre Pro: debe mostrar el precio de Play. Compra con la tarjeta de prueba, desinstala, reinstala y usa **Restaurar compra**.

## 5. AdMob (IDs reales)
1. https://admob.google.com → **Apps → Agregar app → Android** → "¿Está publicada en una tienda?" **No** (la enlazas en el paso 9). Nombre: `Ahorro`.
2. Copia el **ID de la app** (`ca-app-pub-…~…`).
3. **Bloques de anuncios → Agregar → Banner** → nombre `Inicio banner` → copia el **ID del bloque** (`ca-app-pub-…/…`).
4. Pon ambos en `ads.properties` (COMPILAR-EN-LA-MAC.md, paso 4) y vuelve a generar el `.aab`. **No los escribas en el código ni en git.**
5. **Privacidad y mensajes**: crea el mensaje **Reglamentos europeos (GDPR)** y el de **Leyes de privacidad de los estados de EE. UU.**, con la URL de la política de privacidad, y publícalos. Sin estos mensajes, UMP no puede pedir consentimiento en esas regiones.
6. Mientras pruebas, **nunca toques tus propios anuncios reales**. Agrega tu teléfono como dispositivo de prueba en AdMob → Configuración → Dispositivos de prueba.
7. (Opcional, recomendado) `app-ads.txt`: AdMob lo busca en la raíz del dominio del sitio web de la ficha. Como el sitio está en una subcarpeta de GitHub Pages, AdMob puede mostrar un aviso; no impide publicar. Se resuelve cuando Tovel tenga dominio propio.

## 6. Prueba cerrada (12 probadores, 14 días seguidos)
1. **Prueba y lanzamiento → Pruebas → Prueba cerrada → Crear pista** → nombre `Probadores Ahorro`.
2. **Probadores → Crear lista de correos**: añade **al menos 15** Gmail (Google pide 12; los extra cubren a quien se retire).
3. **Crear versión**: sube el `.aab` con los IDs reales de AdMob (`versionCode` 2 si ya usaste el 1 en interna) → **Revisar → Iniciar lanzamiento**. La primera revisión puede tardar varios días.
4. Cuando esté aprobada, copia el **enlace para unirse en la web** y envíalo con el mensaje de abajo.
5. Revisa en el panel que haya **12 o más inscritos** y no publiques cambios grandes durante los 14 días; si corriges un error, sube la versión a la misma pista.

### Mensaje para WhatsApp (copiar y pegar)

> ¡Hola! 👋 Estoy por publicar **Ahorro**, mi app para cumplir metas de ahorro (reto de 52 semanas, 100 sobres y más). Google me pide que la prueben **12 personas durante 14 días** antes de publicarla. ¿Me ayudas? Te toma 2 minutos:
>
> 1️⃣ Abre este enlace con el **mismo Gmail** que usas en Google Play: ENLACE_DE_LA_PRUEBA
> 2️⃣ Toca **"Convertirte en verificador"**.
> 3️⃣ Toca **"Descargar en Google Play"** e instala Ahorro.
> 4️⃣ Ábrela una vez y crea una meta. 💰
>
> 🙏 Lo más importante: **no la desinstales ni salgas de la prueba durante 14 días**. Si algo falla o tienes una idea, escríbeme por aquí. ¡Mil gracias!

## 7. Pedir acceso a producción (día 15)
1. **Panel → Solicitar acceso a producción**.
2. Responde con tus palabras, por ejemplo:
   - *¿Cómo reclutaste probadores?* Familia, amigos y clientes de Tovel por WhatsApp.
   - *¿Qué comentarios recibiste y qué cambiaste?* Anota lo que te digan (por ejemplo: textos más claros, un error corregido).
   - *¿Para quién es la app?* Personas que quieren ahorrar con retos de casillas; uso personal, sin cuentas.
   - *¿Qué la hace lista para producción?* 94 pruebas automáticas, prueba cerrada de 14 días, sin errores reportados en Android vitals.
3. Google suele responder en unos días.

## 8. Producción
1. **Prueba y lanzamiento → Producción → Países/regiones**: agrega Latinoamérica, EE. UU. y España (o todos).
2. **Crear versión** → **Agregar desde biblioteca** (el mismo `.aab` de la prueba cerrada) → notas 1.0.0 → **Revisar**.
3. Elige **lanzamiento gradual** al 20 % y súbelo al 100 % tras unos días sin fallos en **Android vitals**.

## 9. Después de publicar
1. AdMob → Apps → Ahorro → **Configuración de la app → Agregar tienda** y enlázala con la ficha de Play.
2. Agrega Ahorro al sitio de Tovel y a El desarrollador (como pide la regla del proyecto).
3. Anota la fecha de publicación en la memoria de Tovel (`memoria-tovel/` en el repo).
