# Decisiones de Ahorro Android

Decisiones tomadas sin consultar, con su motivo. Fecha: 4 de diciembre de 2026.

## Entorno y versiones
1. **compileSdk 37.2 y targetSdk 36.** Google Play exige hoy targetSdk 36 (Android 16) para apps nuevas desde el 31 de agosto de 2026. Las versiones estables actuales de AndroidX (core 1.19, Compose BOM 2026.12) exigen compilar contra Android 37.1 o más. compileSdk no lo restringe Play y no cambia el comportamiento de la app; targetSdk sí, y queda en 36.
2. **Kotlin 2.4.21 (no 2.5.0).** Hilt 2.61 todavía no lee los metadatos de Kotlin 2.5; con 2.4.21 todo el stack compila.
3. **AGP 9.5.3 con Kotlin integrado** (sin el plugin `kotlin-android`), Gradle 9.9.3, KSP 2.3.15. Todas las versiones fijas en `gradle/libs.versions.toml`.
4. Se compiló y probó en la nube con JDK 21; el proyecto apunta a Java 17, así que Android Studio en la Mac lo abre sin cambios.

## Dinero
5. Todo el dinero en centavos (`Long`), también en monedas sin decimales (1 peso chileno = 100 internos). Así el modelo es igual para las 8 monedas.
6. **COP, ARS y CLP se muestran sin decimales** (en la práctica no se usan centavos). USD, MXN, EUR, PEN y GTQ con 2.
7. Los depósitos rápidos son +5, +10, +20 en USD/EUR/PEN/GTQ; se escalan por moneda (MXN ×10, COP/ARS/CLP ×1000) para que tengan sentido. Las metas sugeridas de las plantillas se escalan igual.
8. Monto máximo por entrada: 100 000 millones de unidades. Evita desbordes y sigue cubriendo "montos enormes".

## Tablas
9. Plantillas: 52 semanas (1..52 = 1 378), 100 sobres (1..100 = 5 050), 365 días (0,01..3,65 = 667,95) y meta libre. Cualquiera puede cambiar a patrón variado, monto y número de casillas.
10. Tabla secuencial libre igual que en iPhone: $1, $2, $3… y el resto como casilla aparte. Si pasa de 365 casillas, se reparten 365 casillas proporcionales a 1..365.
11. Patrón variado: pesos fijos (2, 4, 1, 4, 2, 6, 3, 4…) con paso "redondo" y reparto por mayor residuo; orden mezclado con semilla fija (siempre igual). Suma exacta garantizada y sin ceros; si sobra algo que no es redondo, va a la casilla más grande.
12. Máximo 365 casillas por meta.
13. **Recalcular** redistribuye solo las casillas pendientes para que sumen exactamente "meta nueva − ahorrado". No se permite una meta menor que lo ahorrado. A diferencia de iPhone, los depósitos manuales/rápidos/programados **no** cambian las casillas: así el reto de 52 semanas conserva "semana n = n". Cuentan para el progreso; la meta se completa por dinero.

## Racha y planificación
14. La racha cuenta días locales consecutivos con ahorro y sigue viva si el último día fue hoy o ayer (el día de hoy aún no termina). Cada depósito guarda su día local al registrarse; cambiar de zona horaria no mueve días guardados.
15. Ritmo semanal: lo que falta entre las semanas que quedan (hoy incluido), redondeado hacia arriba.
16. Depósitos programados: la ocurrencia n siempre cae en inicio + n semanas/meses (sin deriva 31 → 28 → 28). Se identifican por índice, así nunca se duplican. Al crear un programa con fecha pasada no se cobran fechas atrasadas.
17. Recordatorio inteligente: aviso a partir de las 19:00 si lleva X días sin ahorrar (1, 2, 3, 5 o 7; por defecto 2), máximo uno al día.

## Diseño y accesibilidad
18. Paleta tomada de la app de iPhone. Para cumplir contraste AA (4,5:1) se oscurecieron un poco el gris de textos secundarios (#74777B → #63666A) y los tonos de los temas Océano, Amanecer, Baya, Ámbar y Grafito cuando se usan como texto en modo claro. Los textos blancos van siempre sobre el tono profundo de cada tema (≥ 7,5:1).
19. Íconos: Material Symbols Rounded (licencia Apache 2.0) convertidos a vectores; solo los que se usan.
20. Ícono de la app: diseño original (tabla de 3×3 casillas, seis marcadas) sobre degradado salvia; mismo dibujo como ícono monocromático.
21. Animaciones de 150–300 ms; con "quitar animaciones" del sistema se desactivan (hitos, transiciones, barras).
22. Tablets: el contenido se centra con un ancho máximo de 720 dp.
23. Los diálogos con campos de texto usan ancho fijo: con el ancho por defecto de la plataforma, un campo a todo el ancho entraba en un ciclo de medida (hallado por las pruebas).

## Gratis y Pro
24. Gratis: 2 metas activas (las archivadas no cuentan; desarchivar o duplicar cuenta como crear). Temas gratis: Salvia y Océano.
25. Si se pierde Pro (reembolso), nada se borra: las metas siguen, pero no se crean más de 2 activas, los programados se pausan, el bloqueo deja de exigirse y el widget muestra un aviso.
26. Pro se guarda en caché local (DataStore) y se revalida con queryPurchases al abrir la app y al abrir la pantalla Pro. Sin conexión se mantiene el valor en caché. Una compra pendiente nunca concede Pro.
27. La lógica de compra (reconocer, pendiente, conceder, revocar) es una función pura (`PurchaseLogic`) probada por separado; la conexión con Play queda en `PlayBillingRepository`.
28. AdMob: en debug siempre IDs de prueba de Google. En release se leen de `ads.properties` (fuera de git); si falta, se usan los de prueba y Gradle avisa. Nunca hay IDs reales en el repositorio.
29. El banner solo se carga después del consentimiento UMP y nunca para usuarios Pro. Si UMP lo exige (por ejemplo, en la UE), en Ajustes aparece "Opciones de privacidad de anuncios".
30. Se quitó el servicio en primer plano que agrega WorkManager (la app no lo usa) para no tener que declararlo en Play.

## Datos y respaldo
31. Respaldo JSON con `app`, `version` y montos en centavos. Al importar se valida todo antes de tocar la base y se **reemplazan** los datos (con confirmación). Las fotos de portada no viajan en el respaldo (para que el archivo sea liviano); el resto sí.
32. La copia automática de Android (cuenta de Google del usuario) incluye metas, ajustes y portadas. No es un servidor de Tovel: la app no envía datos a ningún lado.
33. Room versión 2 con una migración real 1 → 2 (hitos vistos y nota en programados) probada con MigrationTestHelper. Los esquemas se exportan en `app/schemas/`.
34. Respaldo e idioma: el idioma se elige por app (Ajustes → Idioma) con AppCompat; en Android 13+ también desde los ajustes del sistema.

## Pruebas
35. Las pruebas de interfaz Compose corren con Robolectric (en la JVM, sin emulador) para poder ejecutarlas aquí. Robolectric no implementa PdfDocument: el PDF se dibuja sobre una interfaz `ReportDocument` y en pruebas se usa un documento que registra páginas y textos.
36. No hay emulador en la nube (sin virtualización), así que el recorrido manual y el Baseline Profile se generan en la Mac (ver COMPILAR-EN-LA-MAC.md). Se incluye un perfil inicial en `app/src/main/baseline-prof.txt`.

## Pulido final y capturas (4 dic 2026)
37. Capturas sin emulador: Roborazzi dibuja cada pantalla en Robolectric (gráficos nativos) con datos de ejemplo. `./gradlew :app:testDebugUnitTest --tests '*ScreenshotTour*' -Pcapturas` deja 68 imágenes en `capturas/` (fuera de git); las 8 de cada idioma para Play se copian a `entrega/capturas-play/`. Sin `-Pcapturas` las pruebas corren igual pero no escriben imágenes.
38. Montos compactos: en botones rápidos, casillas y widget se omiten los centavos cuando el monto es entero ("$25" en vez de "$25,00") para que no se partan; en totales, historial y PDF se mantienen los dos decimales.
39. Tablet: en pantallas de 840 dp o más el detalle va en dos columnas y el inicio en cuadrícula adaptable (tarjetas de 340 dp mínimo), con ancho máximo para que no se estire.
40. Letra grande: con escala de fuente de 1,5 o más, los botones rápidos y las estadísticas del detalle pasan de fila a columna; la portada crece con el ancho para que el texto no se corte.
41. Historial y PDF muestran "Casilla N" en vez de un genérico "Casilla marcada".
42. El widget usa los colores del tema de la meta (claro y oscuro) en vez de los del sistema, para que se parezca a la app.
43. El logo de "Acerca de" se arma apilando las dos capas del ícono adaptativo (un layer-list hacía fallar `painterResource`).
44. Repositorio: por pedido de Andersson, el código de Android va en el repo de la app de iPhone (`AnderssonT-var/ahorro-ios`, que luego se renombrará), en la carpeta `android/`, con su historial (git subtree). La app de iPhone se queda en la raíz para no romper el proyecto de Xcode ni el clon de la Mac. Ojo: ese repo es **público**; no hay llaves ni IDs reales en el código (firma y `ads.properties` viven fuera de git).
45. Sin registro ni inicio de sesión (decisión de Andersson, 4 dic 2026): la app sigue sin cuentas. En su lugar, Ajustes abre con «Tus metas, a salvo»: copia automática de Android con la cuenta de Google del usuario (ya configurada en `data_extraction_rules.xml`; gratis, con una explicación y un botón a los ajustes del teléfono), «Guardar mis metas» (exportar, Pro) y «Recuperar mis metas» (importar, Pro). Se dejó de decir «respaldo» en la interfaz: ahora es «copia de tus metas».

## Metas compartidas (4 dic 2026)
46. Por pedido de Andersson se agregan metas compartidas. Requieren un servidor, así que la regla «100 % sin servidor» pasa a ser «sin servidor propio y sin cuentas»: las metas personales siguen solo en el teléfono; las compartidas viven en **Cloud Firestore** con **identidad anónima de Firebase Auth** (sin correo ni contraseña). Se eligió Firebase por su plan gratuito, su modo sin conexión y porque no hay que mantener servidores.
47. Entrar a una meta: con un **código de invitación** de 6 caracteres sin letras ambiguas (sin 0/O, 1/I/L), mostrado como `K7Q-29P` y compartido por WhatsApp u otra app. Cada persona escribe su nombre una vez (editable en Ajustes).
48. Roles: quien crea la meta es el **moderador** (edita nombre y monto, quita integrantes, elimina la meta para todos). Los demás aportan y pueden salir. El moderador no puede salir: elimina la meta. Los aportes de quien sale o es quitado se conservan en el historial («Ya no participa»).
49. Las metas compartidas son por **monto** (sin casillas): cada aporte suma. Historial **desplegable por participante** (nombre, total, cantidad de aportes y cada aporte con fecha y nota) y «Últimos aportes». Los aportes no se editan; se deshacen desde el aviso o los borra el moderador.
50. Modelo: **crear** metas compartidas es de **Pro**; **unirse es gratis** (cada invitado es un posible cliente).
51. Notificaciones sin costo: en vivo con la app abierta (escucha de Firestore) y con la app cerrada un trabajo de WorkManager cada ~15 min (mínimo de Android) que lee solo los aportes nuevos. El aviso instantáneo con la app cerrada (FCM + Cloud Functions) requiere el plan Blaze: queda documentado como opcional en `entrega/FIREBASE.md`.
52. Configuración fuera de git: `firebase.properties` (proyecto, app y clave). Sin él la función se oculta y el resto de la app no cambia. Se inicializa Firebase a mano (sin el plugin de google-services) para no exigir `google-services.json` en el repo.
53. Seguridad: `firebase/firestore.rules` limita la lectura a los integrantes, exige el código para unirse, deja editar solo al moderador y obliga a que cada aporte sea a nombre de quien lo hace, con montos y textos acotados.
54. Privacidad: borrar los datos compartidos desde Ajustes (sale de todas, borra sus aportes y elimina las metas que modera, y la identidad anónima). La política de privacidad y las respuestas de seguridad de datos se actualizaron.
55. Pruebas: el repositorio de Firebase se reemplaza por `FakeSharedGoalsRepository` (en memoria, simula a otras personas), igual que la facturación y los anuncios. En Robolectric, los diálogos con campos de texto necesitan `usePlatformDefaultWidth = false` (como el resto de la app); sin eso la prueba no termina.


## Play Console, Firebase y AdMob reales (4 dic 2026)
56. Por pedido explícito de Andersson («crea la app en play console y sube todo», con prueba interna como destino), Claude entró a Play Console, Firebase y AdMob con su sesión. Solo **prueba interna**: nada en producción ni en pruebas abiertas o cerradas.
57. Llave de subida creada por Claude a pedido de Andersson: `ahorro-release.jks` (PKCS12, alias `ahorro`, RSA 4096, vence en 2054) y `firma.properties` en `Documentos/Tovel/01 Gestión Tovel/Llaves y firmas/ahorro-android/` (permisos 600). Nunca en git. SHA-1 de subida `96:9A:6A:6B:F7:4F:68:BA:AD:27:5F:95:68:1D:06:63:5A:29:E9:25`. Play App Signing está activo: Google guarda la llave de la app.
58. Firebase: proyecto **Ahorro Tovel** (`ahorro-tovel`, plan Spark gratis), app Android `com.tovel.ahorro`, acceso **Anónimo** activo, Firestore Standard en **nam5 (EE. UU.)**, modo producción, reglas de `firebase/firestore.rules` publicadas. Las consultas son de un solo campo: no hacen falta índices compuestos. Sin copias programadas (requieren plan Blaze).
59. AdMob: cuenta creada con país de pago **Ecuador** (Andersson lo confirmó; no se puede cambiar), app «Ahorro» (Android, aún sin vincular a la tienda) y bloque «Banner inferior». Mensaje de consentimiento GDPR publicado (inglés y español, con botón «No consentir» en todos los países) para que UMP funcione en Europa. `ads.properties` y `firebase.properties` quedan en la carpeta de llaves de la Mac y en `android/` (ignorados por git).
60. Play Console: app «Ahorro: reto de ahorro y metas» (`com.tovel.ahorro`, gratis, es-419) en la cuenta TOVEL. Ficha es-419 y en-US con textos, categoría Finanzas, correo de contacto. Contenido de la app: privacidad, anuncios, clasificación (PEGI 3 / ESRB Todos / ClassInd 14+ por interacción entre usuarios), ID de publicidad, gubernamental, funciones financieras, salud y estado de comerciante. Seguridad de los datos queda **en borrador** (8 tipos de datos según `seguridad-y-clasificacion.md`): Play no deja enviarla hasta completar «Público objetivo», que a su vez exige «Detalles de acceso».
61. «Detalles de acceso» se dejó pendiente a propósito: Play pide confirmar que los revisores tendrán acceso completo, incluido Pro, y eso solo es cierto cuando exista `ahorro_pro` y un código promocional para ellos. Crear productos exige la cuenta de comerciante de Google Payments, que pide datos fiscales y bancarios de Andersson.
62. Versión 1 (1.0.0) publicada en **prueba interna** con la lista «Testers de Ahorro» (anderssontoapanta@gmail.com). El .aab se subió a mano (el navegador de Claude no carga archivos) desde `02 Proyectos/20 Ahorro Android/versiones/`. Notas de la versión con una línea nueva de metas compartidas.
63. Imágenes de la ficha subidas por Claude sin intervención: la página de Play Console lee cada PNG del repo público (raw.githubusercontent.com) y lo suelta en su zona como si se arrastrara. Capturas en orden 1-8 por idioma; en inglés se creó un juego propio (si no, Play hereda las de español). El ícono y el gráfico destacado se etiquetaron como «creados con IA» porque los hizo Claude; las capturas son de la app real.
64. Perfil de comerciante de Play «Tovel» (Software de computadoras, resumen de tarjeta «TOVEL»), sobre el perfil de pagos existente de Andersson. Los clics que aceptan contratos a su nombre (comerciante, condiciones de códigos promocionales, pagos de AdMob) los hizo Andersson; Claude dejó los formularios llenos.
65. `ahorro_pro` creado: no consumible, opción `compra-unica`, US$ 2,99 con precios locales de Google (EUR 3,29 en Alemania, etc.), categoría fiscal «Ventas de apps digitales».
66. Códigos promocionales: 5 de uso único (5 dic 2026 – 3 dic 2027), guardados solo en la carpeta de llaves de la Mac (el repo es público). Dos van en «Detalles de acceso» para los revisores; con eso la casilla de «acceso completo» es verdad.
67. Público objetivo: 16-17 y 18+ (no menores de 13; marcar solo 18+ puede limitar la disponibilidad). Seguridad de los datos enviada con los 8 tipos de `seguridad-y-clasificacion.md`.
68. No se creó la prueba cerrada: necesita 12 testers reales y, al publicarla, Google revisa la app; Andersson eligió solo prueba interna. Queda como siguiente paso en `entrega/ESTADO-PLAY-CONSOLE.md`.
69. Prueba cerrada preparada (4 dic 2026, a pedido de Andersson para usar Testers Community): segmento «Prueba cerrada - Alpha» con el Grupo de Google `testers-community@googlegroups.com`, comentarios a anderssontoapanta@gmail.com, todos los países y la versión 1 (1.0.0) con las mismas notas. Queda guardada sin enviar: Andersson confirma con «Enviar 17 cambios a revisión» en Descripción general de la publicación. Es la primera revisión de Google; el enlace de inscripción aparece cuando la aprueban.
70. Andersson envió los 17 cambios a revisión el 4 dic 2026 a las 21:54 (primera revisión de Google: ficha, declaraciones y prueba cerrada Alpha).
71. 6 dic 2026: la revisión del 4 dic quedó «Publicado». Prueba cerrada Alpha activa en 178 países; 1 de 12 testers inscritos. Ya no aparece el nombre temporal «(unreviewed)».
72. 6 dic 2026: Testers Community. La web (testerscommunity.com/submit-app) solo acepta planes de pago (Starter US$12, Pro US$20). Andersson eligió el modo gratis («Pack of 16», desde la app de Android: probar apps de otros para recibir testers). Del lado de Play no falta nada: el grupo testers-community@googlegroups.com ya está en la prueba cerrada Alpha. Datos para la app: nombre «Ahorro: reto de ahorro y metas», URL https://play.google.com/apps/testing/com.tovel.ahorro, ícono entrega/imagenes/icono-512.png, sin credenciales (no hay inicio de sesión).
73. 7 dic 2026 (07:30): el panel de Play marca cumplido «al menos 12 verificadores» (Testers Community, Pack gratuito). Corre el plazo de 14 días seguidos; fecha estimada para pedir producción: ~21 dic 2026.

## Versión 1.0.1: rediseño y funciones nuevas (9 dic 2026)
74. Andersson aprobó el prototipo v2 (estilo del video de TikTok: oscuro editorial con verde lima, cabecera crema y hoja oscura en el detalle, botón lima flotante, meta compartida estilo «seguimiento de pedido»). Se aplicó en Compose a partir del prototipo: `ui/theme/Theme.kt` (paleta nueva, acentos, letras), `ui/components/Design.kt` (anillo, píldora lima, contador, latido, pestañas), Inicio, Detalle, Compartida, Logros y Ajustes.
75. Tema oscuro por defecto para quien nunca eligió tema (el diseño es oscuro primero). Quien ya eligió Claro, Oscuro o Automático conserva su elección.
76. Letras con licencia SIL OFL dentro de la app (`res/font`): Plus Jakarta Sans (Moderna, gratis), Nunito (Redondeada) y Fraunces (Editorial), variables. Licencia en `assets/licencias/OFL.txt`.
77. Casillas siempre en números enteros: la meta se redondea a unidades (mitad hacia arriba) y las tablas se reparten con paso de 1 unidad. Solo un recálculo con un resto de centavos (por depósitos manuales con decimales) puede dejar centavos en una casilla, para que la suma siga siendo exacta. El reto de 365 días pasa a «de 1 a 5 por día» (73 días de cada monto, suma 1.095). El ritmo semanal se redondea hacia arriba a unidades.
78. Orden de casillas: de menor a mayor, de mayor a menor (nuevo `TableStyle.REVERSE`) o mezclado, en cualquier plantilla.
79. Retiros: depósito negativo (`DepositType.WITHDRAWAL`), nunca por encima de lo ahorrado, sin tocar casillas marcadas, y no cuentan para la racha ni el calendario. Ahorro inicial al crear la meta (`DepositType.INITIAL`).
80. Categorías por meta (Viaje, Casa, Emergencia, Tecnología, Estudios, Auto, Otra) con filtros en Inicio solo si hay más de una categoría. Base de datos v3 (`MIGRATION_2_3`: columna `category` y tabla `reminders`).
81. Recordatorios por meta con días y hora: un solo trabajo de WorkManager espera al próximo recordatorio activo, avisa y se reprograma; tocar la notificación abre la meta. Gratis: 1 por meta; Pro: ilimitados (`ProFeature.MORE_REMINDERS`).
82. Logros: 9 insignias calculadas con los datos existentes (no se guarda nada extra). La pestaña «Widget» del prototipo se cambió por «Logros» (el widget vive en la pantalla del teléfono).
83. Animación de entrada (~1,8 s, se salta tocando y no corre con «reducir animaciones») después del splash del sistema, siempre en lima (marca), con la firma «Desarrollado por A.T.».
84. Respaldo opcional en Google Drive sin servidor propio: carpeta privada `appDataFolder`, permisos no sensibles `drive.appdata` y `userinfo.email`, copia diaria (WorkManager) y al conectar; restaurar valida el archivo y pide confirmación como el respaldo manual. Gratis para todos; exportar/importar a archivo sigue siendo Pro. Formato de respaldo v2 (categoría, recordatorios, retiros).
85. Google Cloud (proyecto `ahorro-tovel`): API de Drive habilitada, Google Auth Platform con marca «Ahorro» (sin logo, para no requerir verificación), usuarios externos, permisos no sensibles, y dos clientes OAuth de Android para `com.tovel.ahorro`: firma de Google Play `0B:50:87:4C:02:B7:64:79:BB:3A:24:97:53:6D:7C:CE:BC:41:AB:87` y llave de subida `96:9A:…:E9:25`. Andersson aceptó la Política de datos de las API de Google y publica la app OAuth (pasar de «Prueba» a «Producción»).
86. Pro suma «Colores de acento y letras» (`ProFeature.APPEARANCE`): Lima es gratis; Cielo, Mandarina, Orquídea y Oro, y las letras Redondeada y Editorial son de Pro. La cabecera del detalle y la meta compartida usan crema siempre; la hoja del detalle, tinta siempre.
87. Firma de 1.0.1 hecha en la Mac (VM de Claude con `jarsigner` del JDK del sistema): la llave nunca salió de *Llaves y firmas*. AAB firmado en `02 Proyectos/20 Ahorro Android/versiones/ahorro-1.0.1-release.aab` (versionCode 2).
88. Política de privacidad actualizada (sección «Respaldo en tu Google Drive», 9 dic 2026) en el sitio de Tovel. Seguridad de los datos en Play no cambia de tipos: los datos van solo a la cuenta de Google de la persona, a pedido suyo, y ya se declaran «Otra información financiera» y «Otro contenido» como opcionales para funcionalidad.
89. El repositorio se renombró a `AnderssonT-var/App-Ahorro` (antes `ahorro-ios`); el remoto local ya apunta al nombre nuevo.
90. 9 dic 2026, 21:04: Andersson subió el AAB 1.0.1; Claude publicó la versión 2 (1.0.1) en **prueba interna** (disponible para testers internos) y la promovió a **prueba cerrada Alpha**, guardada en «Descripción general de la publicación» como «1 cambio» listo para enviar a revisión: ese envío lo hace Andersson. Aviso de Play: faltan símbolos de depuración del código nativo (solo afecta el detalle de los informes de fallas; igual que en 1.0.0). Producción no se tocó.
91. 9 dic 2026, 22:14: Andersson envió la 1.0.1 de la prueba cerrada Alpha a revisión de Google («Changes in review»). El AAB sin firmar quedó en `versiones/_to_delete/` en la Mac.
92. Ficha de Play rehecha con el diseño 1.0.1: `storeTour` ahora toma 8 capturas en oscuro (inicio, detalle, casillas, avance, plan, compartida, logros, Pro) con datos de ejemplo en el idioma de la captura (en inglés: «Beach trip», «New house»…). Las pestañas del detalle tienen `testTag` `tab_index_N` para el recorrido en inglés. Se sustituyeron las de `entrega/capturas-play/` y se agregó el gráfico destacado oscuro + lima por idioma (`entrega/imagenes/grafico-destacado-1024x500-{es,en}.png`, generado por `tools/gen_play_images.py`). El ícono no cambia. Copia en la Mac: `versiones/ficha-play-1.0.1/`.
93. 1.0.2 (versionCode 3): el verde lima baja de `#8BE05F` a `#8BC270` (menos saturado) porque se veía fosforescente. Cambia en `AccentColor.LIME`, `AhorroColors.lime`, la animación de entrada, el gráfico destacado y el prototipo; el resto de acentos y el verde oscuro del tema claro no cambian. Capturas de la ficha rehechas. AAB firmado en la Mac (`versiones/ahorro-1.0.2-release.aab`).
94. 10 dic 2026: 1.0.2 publicada en la prueba interna y promovida a la prueba cerrada Alpha (pendiente: enviar a revisión desde Descripción general de la publicación).
95. 10 dic 2026: 1.0.2 de la Alpha enviada a revisión (Andersson). Ficha de Play es/en con las 8 capturas nuevas en orden y el gráfico destacado por idioma (cargados desde `entrega/` del repo público); quedan 4 cambios de ficha por enviar a revisión. La declaración de recursos de IA no se tocó.
96. 14 dic 2026: «Continuar con Google» fallaba («No se pudo conectar con Google») porque el cliente OAuth de la firma de Play tenía una SHA-1 equivocada (los últimos 20 bytes de la SHA-256). Corregida a la SHA-1 real de la clave original (`F0:59:CB:…:35:01`) y agregados clientes para la clave de firma actual de Play (`BE:C8:68:…:08:93`) y la poscuántica (`4E:40:42:…:9A:6B`). Las huellas se sacan de Play Console › Protegido con Play › Firma de apps, con los botones de copiar (nunca leyéndolas de la SHA-256). No requiere nueva versión de la app.
97. 22 dic 2026: cumplidos los requisitos de producción (14 días con 12 testers); solicitud de acceso a producción enviada a pedido de Andersson. Google confirma el resultado por correo (normalmente ≤7 días). Al aprobarse: publicar la 1.0.2 en producción, app-ads.txt cuando Tovel tenga dominio propio, y agregar Ahorro al sitio de Tovel y a El desarrollador.
