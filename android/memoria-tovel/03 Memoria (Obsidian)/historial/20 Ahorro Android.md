# Historial · 20 Ahorro Android

Ficha: [[ahorro-android]] · App hermana: [[ahorro]]

## 2026-12-04 — Construcción completa de la versión 1.0.0
- Se construyó la app Android desde cero en la nube, usando como referencia el repo ahorro-ios (pantallas, textos, colores y lógica).
- Stack: Kotlin 2.4.21, Compose Material 3, Hilt, Room v2 (con migración 1→2), DataStore, Navigation tipada, WorkManager, Glance, BiometricPrompt, Play Billing 9.1, AdMob 25.5 + UMP 4, PdfDocument, R8. AGP 9.5.3, Gradle 9.9.3.
- Funciones: bienvenida, 4 plantillas, tablas secuenciales y de patrón variado (suma exacta), casillas con háptica y Deshacer, depósitos rápidos/manuales/programados, hitos, gráfico, calendario con racha, ritmo y simulador, recalcular, archivar/duplicar/eliminar, recordatorio inteligente, widget, PDF, respaldo JSON, bloqueo biométrico, 6 temas, 8 monedas, español e inglés.
- Pruebas: 94 (dominio, Room, migración, repositorio, respaldo, facturación, PDF y 5 flujos completos de interfaz con Robolectric). Las pruebas encontraron y se corrigieron 4 errores (navegación tras la bienvenida, avisos de Deshacer cancelados, cierre de la hoja de depósito y un ciclo de medida en diálogos).
- Lint y ktlint limpios; release con R8 y shrinkResources armado (APK 6,2 MB, AAB 12,5 MB).
- Entrega: ficha de Play es/en, ícono 512, gráfico 1024×500, respuestas de seguridad de datos, clasificación y público, COMPILAR-EN-LA-MAC.md y LISTA-PLAY-CONSOLE.md con mensaje de WhatsApp para probadores.
- Política de privacidad publicada: sitio de Tovel → privacidad-ahorro.html.
- Pendiente: el repo de GitHub no se pudo crear desde la nube (sin permiso para crear repos); el código se entregó como bundle de git para subirlo. Llave, emulador, capturas y Play Console quedan para Andersson.
