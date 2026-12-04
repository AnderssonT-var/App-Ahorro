# Estado de Ahorro en Google Play (4 dic 2026)

Lo que ya está hecho y lo que falta para pasar de prueba interna a producción.

## Ya está hecho

| Dónde | Qué |
|---|---|
| Play Console (cuenta TOVEL) | App **Ahorro: reto de ahorro y metas**, `com.tovel.ahorro`, gratis, idioma es-419 |
| Prueba interna | Versión **1 (1.0.0)** activa, lista «Testers de Ahorro». Enlace para instalar: https://play.google.com/apps/internaltest/4700415293873271774 |
| Ficha de la tienda | Textos en español (es-419) e inglés (en-US) · categoría Finanzas · correo de contacto |
| Contenido de la app | Política de privacidad, anuncios, clasificación (PEGI 3 / ESRB Todos), ID de publicidad, gubernamental, funciones financieras, salud, estado de comerciante |
| Seguridad de los datos | Respondida y **guardada como borrador** (se envía cuando esté «Público objetivo») |
| Firebase | Proyecto `ahorro-tovel`: acceso anónimo, Firestore (nam5) y reglas publicadas |
| AdMob | Cuenta (país de pago Ecuador), app «Ahorro», bloque «Banner inferior», mensaje GDPR publicado |
| Llaves | `Documentos/Tovel/01 Gestión Tovel/Llaves y firmas/ahorro-android/`: `ahorro-release.jks`, `firma.properties`, `firebase.properties`, `ads.properties` |
| Archivos subidos | `Documentos/Tovel/02 Proyectos/20 Ahorro Android/versiones/`: `.aab` e imágenes de la ficha |

## Lo que falta (en este orden)

1. **Imágenes de la ficha**: Play Console › Crecimiento › Fichas de Play Store › Ficha predeterminada.
   - Ícono: `versiones/ficha-play/icono-512.png`
   - Gráfico destacado: `versiones/ficha-play/grafico-destacado-1024x500.png`
   - Capturas de teléfono: las 8 de `versiones/ficha-play/es/` en español y las 8 de `versiones/ficha-play/en/` en inglés (cambia el idioma arriba).
2. **Perfil de pagos de Google (comerciante)**: Play Console › Configuración › Perfil de pagos. Pide tus datos fiscales y bancarios. Sin esto no se puede crear Ahorro Pro.
3. **Producto `ahorro_pro`**: Monetizar › Productos únicos › Crear: ID `ahorro_pro`, nombre «Ahorro Pro», US$ 2,99, activar. (Claude puede hacerlo cuando exista el perfil de pagos.)
4. **Código promocional para revisores**: Monetizar › Códigos promocionales › uno para `ahorro_pro`.
5. **Detalles de acceso**: Contenido de la app › «Sí» › Agrega detalles. Nombre: `No login - Pro and shared goals`. En «Cualquier otra información» pega el texto de abajo con el código promocional y marca la casilla de acceso completo.

   > No account or login exists; all core features are free. Ahorro Pro (one-time in-app product ahorro_pro) unlocks unlimited goals, widget, PDF, lock, scheduled deposits and creating shared goals. To unlock Pro, redeem promo code XXXX in Google Play. Shared goals: a Pro user creates one and gets a 6-character invite code; another phone taps Join and types it (joining is free). App lock is off by default.
6. **Público objetivo**: 18 años o más, no atrae a niños. Luego **envía Seguridad de los datos** (ya está el borrador).
7. **AdMob › Pagos**: completa tu perfil de pagos (AdMob no revisa la app sin eso). Cuando la app esté en la tienda, vincúlala en AdMob › Apps › Ahorro › Configuración de la app.
8. **Prueba cerrada**: cuenta personal → 12 testers durante 14 días seguidos antes de pedir producción.

> Las fichas de la app nueva se ven con el nombre temporal «com.tovel.ahorro (unreviewed)» hasta que Google la revise.
