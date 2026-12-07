# Estado de Ahorro en Google Play (4 dic 2026)

Lo que ya está hecho y lo que falta para pasar de prueba interna a producción.

## Ya está hecho

| Dónde | Qué |
|---|---|
| Play Console (cuenta TOVEL) | App **Ahorro: reto de ahorro y metas**, `com.tovel.ahorro`, gratis, idioma es-419. El panel ya no muestra tareas de configuración pendientes |
| Prueba interna | Versión **1 (1.0.0)** activa, lista «Testers de Ahorro». Enlace para instalar: https://play.google.com/apps/internaltest/4700415293873271774 |
| Ficha de la tienda | Textos, ícono, gráfico destacado y 8 capturas en español (es-419) y en inglés (en-US) · ícono y gráfico etiquetados como hechos con IA · categoría Finanzas · correo de contacto |
| Contenido de la app | Todas las declaraciones completas: privacidad, anuncios, detalles de acceso (con códigos promocionales para revisores), clasificación (PEGI 3 / ESRB Todos), público objetivo (16-17 y 18+), seguridad de los datos, ID de publicidad, gubernamental, funciones financieras, salud, estado de comerciante |
| Pagos en Play | Perfil de comerciante «Tovel» (vende software, resumen de tarjeta «TOVEL») |
| Ahorro Pro | Producto `ahorro_pro`, opción de compra `compra-unica`, **US$ 2,99** con precios locales, activo |
| Códigos promocionales | 5 códigos de Pro (uso único, del 5 dic 2026 al 3 dic 2027). Lista en la carpeta de llaves: `codigos-promocionales-ahorro-pro.md`. Dos están en Detalles de acceso para los revisores |
| Firebase | Proyecto `ahorro-tovel`: acceso anónimo, Firestore (nam5) y reglas publicadas |
| AdMob | Cuenta (Ecuador) con perfil de pagos, app «Ahorro», bloque «Banner inferior», mensaje GDPR publicado |
| Llaves | `Documentos/Tovel/01 Gestión Tovel/Llaves y firmas/ahorro-android/`: `ahorro-release.jks`, `firma.properties`, `firebase.properties`, `ads.properties`, `codigos-promocionales-ahorro-pro.md` |
| Archivos subidos | `Documentos/Tovel/02 Proyectos/20 Ahorro Android/versiones/`: `.aab` e imágenes de la ficha |

## Lo que falta

1. **Prueba cerrada — lista para enviar**: segmento «Prueba cerrada - Alpha» con el grupo `testers-community@googlegroups.com` (Testers Community), todos los países y la versión 1 (1.0.0). Enviada el 4 dic 2026 (21:54) y **aprobada/publicada ese mismo día**. Enlaces para testers: Android https://play.google.com/store/apps/details?id=com.tovel.ahorro · Web https://play.google.com/apps/testing/com.tovel.ahorro. Al 7 dic 2026: 12 o más testers inscritos (meta cumplida); corren los 14 días, pedir producción desde ~21 dic 2026. Cuando Google la apruebe, copiar el enlace de inscripción (Prueba cerrada › Alpha › Verificadores) y pegarlo en la app Testers Community. Necesita 12 testers inscritos durante 14 días seguidos.
2. **Pedir acceso a producción** al terminar los 14 días (Panel › Solicitar acceso a producción).
3. **AdMob**: cuando la app esté en la tienda, vincúlala (AdMob › Apps › Ahorro › Vincular a la tienda) y publica `app-ads.txt` en el sitio de Tovel. AdMob pedirá la cuenta bancaria para pagarte cuando llegues al umbral de pago.
4. **Opcional**: inscribirte en el programa de cargos del servicio del 15 % (Play Console te lo ofrece en Notificaciones).
5. **Al publicar**: agregar Ahorro al sitio de Tovel y a El desarrollador.

> La app ya pasó la primera revisión: se ve con su nombre real, «Ahorro: reto de ahorro y metas».
