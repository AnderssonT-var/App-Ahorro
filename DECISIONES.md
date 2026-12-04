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
