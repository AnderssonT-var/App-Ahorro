# Respuestas para Play Console: seguridad de los datos, clasificación y público

Respuestas pensadas para Ahorro 1.0.0. Revisa cada pantalla antes de enviar: tú eres responsable de lo que declares.

## 1. Seguridad de los datos (Contenido de la app → Seguridad de los datos)

Base: la app **no** envía datos propios a ningún servidor (no hay backend ni cuentas). Lo único que sale del teléfono lo envía el SDK de **Google AdMob** (solo en la versión gratis). Según la guía oficial de Google para el SDK, este recopila y comparte automáticamente la dirección IP (ubicación aproximada), interacciones con la app, información de diagnóstico e identificadores del dispositivo, para publicidad, análisis y prevención de fraude, cifrados con TLS.
Fuente: https://developers.google.com/admob/android/play-data-disclosure

### Recopilación y seguridad
| Pregunta | Respuesta |
|---|---|
| ¿Tu app recopila o comparte alguno de los tipos de datos del usuario requeridos? | **Sí** (por el SDK de anuncios) |
| ¿Todos los datos recopilados están encriptados en tránsito? | **Sí** |
| ¿Proporcionas una forma de que los usuarios soliciten la eliminación de sus datos? | **No** (la app no tiene cuentas; los datos de la app están solo en el teléfono y se borran al desinstalar. Los datos de anuncios los gestiona Google.) |

> Si Play exige un mecanismo de eliminación, usa la opción de que no hay cuentas y explica: "La app no crea cuentas ni guarda datos en servidores. Los datos se borran al desinstalarla. Para datos de anuncios: Ajustes → Opciones de privacidad de anuncios y la configuración de anuncios de Google."

### Tipos de datos (marca solo estos)
| Categoría Play | Tipo | Recopilado | Compartido | ¿Obligatorio? | Finalidades |
|---|---|---|---|---|---|
| Ubicación | Ubicación aproximada (derivada de la IP) | Sí | Sí | Obligatorio | Publicidad o marketing; Análisis; Prevención de fraudes, seguridad y cumplimiento |
| Actividad en la app | Interacciones con la app | Sí | Sí | Obligatorio | Publicidad o marketing; Análisis; Prevención de fraudes, seguridad y cumplimiento |
| Información y rendimiento de la app | Registros de fallas; Diagnóstico | Sí | Sí | Obligatorio | Análisis; Prevención de fraudes, seguridad y cumplimiento |
| Dispositivo u otros identificadores | Dispositivo u otros identificadores (ID de publicidad, ID del conjunto de apps) | Sí | Sí | Obligatorio | Publicidad o marketing; Análisis; Prevención de fraudes, seguridad y cumplimiento |

**No marques**: información personal, finanzas, fotos, archivos, contactos, mensajes, salud, etc. Las metas, montos, depósitos y fotos de portada se procesan **solo en el teléfono** y no salen de él, así que no cuentan como "recopilados" según la definición de Google. La compra de Ahorro Pro la procesa Google Play.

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
- ¿Los usuarios pueden interactuar o intercambiar contenido? **No**.
- ¿Comparte la ubicación del usuario con otros usuarios? **No**.
- ¿Permite compras de artículos digitales? **Sí** (compra única dentro de la app).
- ¿Contiene anuncios? **Sí**.
- Resultado esperado: **Apto para todo público / PEGI 3 / ESRB Everyone** (con "Compras integradas").

## 3. Público objetivo y contenido
- Grupos de edad: **18 años o más** (también puedes añadir 16–17). **No** marques grupos menores de 13.
- ¿La app podría atraer a niños sin querer? **No** (diseño sobrio, sin personajes ni juegos).
- La app **no está dirigida a niños** → no participa en "Diseñado para familias". El SDK de anuncios se configura de forma estándar (no para menores).
