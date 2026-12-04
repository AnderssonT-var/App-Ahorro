#!/bin/bash
# Agrega a la memoria de Tovel lo hecho el 4 dic 2026 con las metas compartidas de Ahorro Android.
# (La conexión con la Mac se cortó durante la sesión, así que no se pudo escribir directo.)
# Uso, desde la carpeta android/ del repo en la Mac:
#   bash memoria-tovel/agregar-metas-compartidas.sh
set -e
M="$HOME/Documents/Tovel/03 Memoria (Obsidian)"
P="$HOME/Documents/Tovel/02 Proyectos/20 Ahorro Android"

cat >> "$M/bitacora/2026-12-04.md" <<'EOF'
- [Ahorro (app Android)](../proyectos/ahorro-android.md) · **Metas compartidas** (pedido de Andersson): una meta en la que participan varias personas, cada una desde su teléfono. Código de invitación (ej. `K7Q-29P`), moderador (edita, quita integrantes, elimina para todos), lista de integrantes con lo que aportó cada uno, aportes con nota y Deshacer, historial desplegable por participante, notificación cuando alguien aporta (en vivo y cada ~15 min con la app cerrada), salir de la meta, y en Ajustes «tu nombre» y «borrar mis datos compartidos». Crear es de Pro; unirse es gratis.
  - Usa **Firebase** (Firestore + identidad anónima, plan gratis): la app deja de ser «100 % sin servidor» solo para esta función; las metas personales siguen solo en el teléfono. Reglas de seguridad en `android/firebase/firestore.rules`.
  - **Pendiente de Andersson**: crear el proyecto de Firebase y `firebase.properties` siguiendo `android/entrega/FIREBASE.md` (10 min). Sin eso la sección no aparece.
  - Política de privacidad actualizada en el [Sitio web de Tovel](../proyectos/sitio-tovel.md) (sección metas compartidas y borrado de datos). Seguridad de datos de Play actualizada (filas ★).
  - Pruebas, lint y release R8 en verde; 83 capturas. Commit `6e7a1a3` en `ahorro-ios/android`. Prototipo interactivo actualizado con metas compartidas.
EOF

cat >> "$M/historial/20 Ahorro Android.md" <<'EOF'
- **Metas compartidas** con Firebase (Firestore + Auth anónima): código de invitación, moderador, integrantes, aportes con aviso e historial por participante; crear es de Pro, unirse gratis. Guía `entrega/FIREBASE.md`, reglas `firebase/firestore.rules`, privacidad y seguridad de datos actualizadas. Commit `6e7a1a3`. Falta crear el proyecto de Firebase.
EOF

cat >> "$M/historial/12 Ahorro iOS.md" <<'EOF'
- (4 dic 2026) El repo recibió las metas compartidas de Android en `android/` (commit `6e7a1a3`). La app de iPhone no cambió; si se quiere lo mismo en iPhone, usaría el mismo proyecto de Firebase.
EOF

python3 - "$M" <<'PY'
import sys, os
M = sys.argv[1]
p = os.path.join(M, "Historial general.md")
s = open(p).read()
old = "- **Ahorro Android**: sin cuentas; nueva sección «Tus metas, a salvo» en Ajustes."
new = old + "\n- **Ahorro Android**: metas compartidas con Firebase (código de invitación, moderador, aportes con aviso). Falta crear el proyecto de Firebase.\n- **Sitio Tovel y El desarrollador**: privacidad de Ahorro actualizada con metas compartidas."
if old in s and "metas compartidas con Firebase" not in s:
    open(p, "w").write(s.replace(old, new, 1))
p = os.path.join(M, "proyectos", "ahorro-android.md")
s = open(p).read()
if "Metas compartidas" not in s:
    s = s.replace("- Todas: `código/DECISIONES.md`.",
        "- Metas compartidas en Firebase (Firestore + Auth anónima, plan gratis): crear es de Pro, unirse gratis. Configuración en `android/firebase.properties` (fuera de git), guía `android/entrega/FIREBASE.md`.\n- Todas: `código/DECISIONES.md`.", 1)
    s = s.replace("| Llave, prueba en teléfono real, Baseline Profile, AAB firmado | ✘ En la Mac |",
        "| Metas compartidas (código y pruebas) | ✔ |\n| Proyecto de Firebase y `firebase.properties` | ✘ Andersson (FIREBASE.md) |\n| Llave, prueba en teléfono real, Baseline Profile, AAB firmado | ✘ En la Mac |", 1)
    open(p, "w").write(s)
PY

LEEME="$P/LEEME.md"
if [ -f "$LEEME" ] && ! grep -q "Metas compartidas" "$LEEME"; then
  cat >> "$LEEME" <<'EOF'

**Metas compartidas (4 dic 2026):** usan Firebase. Para activarlas: `android/entrega/FIREBASE.md` (crear el proyecto y `android/firebase.properties`, que nunca va a GitHub; guarda una copia en `01 Gestión Tovel/Llaves y firmas/ahorro-android/`).
EOF
fi
echo "Listo: memoria de Tovel actualizada."
