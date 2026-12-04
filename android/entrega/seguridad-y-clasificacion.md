# Respuestas para Play Console: seguridad de los datos, clasificación y público

Respuestas pensadas para Ahorro 1.0.0 **con metas compartidas**. Revisa cada pantalla antes de enviar: tú eres responsable de lo que declares.

> Si publicas sin `firebase.properties` (metas compartidas ocultas), las metas compartidas no existen en esa versión: puedes dejar fuera las filas marcadas con ★.

## 1. Seguridad de los datos (Contenido de la app → Seguridad de los datos)

Base: las metas personales **no** salen del teléfono. Salen datos en dos casos: **(1) metas compartidas ★**: si la persona crea o se une a una, la app guarda en **Firebase (Google Cloud)** su nombre visible, la meta, sus aportes (monto, nota, fecha) y un identificador anónimo; los ven solo los integrantes de esa meta; **(2) el SDK de Google AdMob** (solo en la versión gratis). Según la guía oficial de Google para el SDK, este recopila y comparte automáticamente la dirección IP (ubicación aproximada), interacciones con la app, información de diagnóstico e identificadores del dispositivo, para publicidad, análisis y prevención de fraude, cifrados con TLS.
Fuente: https://developers.google.com/admob/android/play-data-disclosure

### Recopilación y seguridad
| Pregunta | Respuesta |
|---|---|
| ¿Tu app recopila o comparte alguno de los tipos de datos del usuario requeridos? | **Sí** (por el SDK de anuncios) |
| ¿Todos los datos recopilados están encriptados en tránsito? | **Sí** |
| ¿Proporcionas una forma de que los usuarios soliciten la eliminación de sus datos? | **Sí** ★: en la app, Ajustes › Metas compartidas › «Borrar mis datos compartidos» (sale de todas, borra sus aportes y las metas que modera). También por correo a anderssontoapanta@gmail.com. Las metas personales están solo en el teléfono y se borran al desinstalar. |

> Si Play pide un enlace web para borrar datos, usa la política de privacidad (sección «Metas compartidas y cómo borrar tus datos»).

### Tipos de datos (marca solo estos)
| Categoría Play | Tipo | Recopilado | Compartido | ¿Obligatorio? | Finalidades |
|---|---|---|---|---|---|
| Ubicación | Ubicación aproximada (derivada de la IP) | Sí | Sí | Obligatorio | Publicidad o marketing; Análisis; Prevención de fraudes, seguridad y cumplimiento |
| Actividad en la app | Interacciones con la app | Sí | Sí | Obligatorio | Publicidad o marketing; Análisis; Prevención de fraudes, seguridad y cumplimiento |
| Información y rendimiento de la app | Registros de fallas; Diagnóstico | Sí | Sí | Obligatorio | Análisis; Prevención de fraudes, seguridad y cumplimiento |
| Dispositivo u otros identificadores | Dispositivo u otros identificadores (ID de publicidad, ID del conjunto de apps; ★ ID anónimo de Firebase) | Sí | Sí (solo los de anuncios) | Obligatorio | Publicidad o marketing; Análisis; Prevención de fraudes, seguridad y cumplimiento; ★ Funcionalidad de la app |
| ★ Información personal | Nombre (el que la persona escribe para las metas compartidas) | Sí | No | **Opcional** | Funcionalidad de la app |
| ★ Información financiera | Otra información financiera (montos de los aportes a metas compartidas) | Sí | No | **Opcional** | Funcionalidad de la app |
| ★ Mensajes / contenido | Otro contenido generado por el usuario (nombre de la meta compartida y notas de los aportes) | Sí | No | **Opcional** | Funcionalidad de la app |

> «Compartido» en Play significa enviado a terceros. Que los integrantes de una meta vean nombres y aportes es una acción que la persona inicia (crear o unirse con un código), así que no cuenta como «compartido». Firebase actúa como proveedor de servicio de Tovel.

**No marques**: fotos, archivos, contactos, salud, etc. Las metas **personales**, sus montos, depósitos y fotos de portada se procesan **solo en el teléfono** y no salen de él, así que no cuentan como "recopilados" según la definición de Google. La compra de Ahorro Pro la procesa Google Play.

### Otras declaraciones en Contenido de la app
| Sección | Respuesta |
|---|---|
| Política de privacidad | https://anderssont-var.github.io/AnderssonT-var.github/privacidad-ahorro.html |
| Anuncios | **Sí, mi app contiene anuncios** |
| Acceso a la app | **Todas las funciones están disponibles sin restricciones de acceso** (no hay inicio de sesión) |
| ID de publicidad | **Sí**, la app usa el ID de publicidad → finalidad **Publicidad o marketing** (y Análisis) |
| Apps gubernamentales | No |
| Funciones financieras | **Mi app no ofrece funciones financieras** (solo registra metas personales; no mueve dinero, no da préstamos ni inversiones). Si el formulario insiste, elige "Otro" y describe: "Registro personal de metas de ahorro; no maneja dinero real". |
| Salud | No |
| Permisos de pantalla completa / servicios en primer plano | No aplica (se quitó el servicio en primer plano de WorkManager) |

## 2. Clasificación del contenido (cuestionario IARC)
- Correo: anderssontoapanta@gmail.com
- Categoría: **Todas las demás categorías de apps** (utilidad / productividad; no es juego, no es red social).
- Violencia: No · Contenido sexual: No · Lenguaje soez: No · Sustancias controladas: No · Apuestas o simulación de apuestas: No.
- ¿Los usuarios pueden interactuar o intercambiar contenido? **Sí** ★ (solo dentro de metas compartidas a las que se entra con un código de invitación: nombres, montos y notas cortas). Si publicas sin metas compartidas: **No**.
- ¿Comparte la ubicación del usuario con otros usuarios? **No**.
- ¿Permite compras de artículos digitales? **Sí** (compra única dentro de la app).
- ¿Contiene anuncios? **Sí**.
- Resultado esperado: **Apto para todo público / PEGI 3 / ESRB Everyone** (con "Compras integradas").

## 3. Público objetivo y contenido
- Grupos de edad: **18 años o más** (también puedes añadir 16–17). **No** marques grupos menores de 13.
- ¿La app podría atraer a niños sin querer? **No** (diseño sobrio, sin personajes ni juegos).
- La app **no está dirigida a niños** → no participa en "Diseñado para familias". El SDK de anuncios se configura de forma estándar (no para menores).
