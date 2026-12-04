# Cómo copiar estas notas a la memoria de Tovel

La Mac no estaba conectada durante la sesión, así que las notas quedaron aquí con la misma estructura de `Documentos/Tovel/`.

1. **Archivos nuevos** (copiar tal cual):
   - `02 Proyectos/20 Ahorro Android/LEEME.md` → `Documentos/Tovel/02 Proyectos/20 Ahorro Android/LEEME.md`
   - `03 Memoria (Obsidian)/proyectos/ahorro-android.md`
   - `03 Memoria (Obsidian)/historial/20 Ahorro Android.md`
2. **Bitácora del día**: si ya existe `bitacora/2026-12-04.md`, pega al final el contenido de la de aquí; si no, cópiala.
3. **Archivos que ya existen** (agregar, no reemplazar): sigue `03 Memoria (Obsidian)/AGREGAR-A-ARCHIVOS-EXISTENTES.md`.

Comando para los archivos nuevos (desde la carpeta del código en la Mac):

```bash
T=~/Documents/Tovel
cp -n "memoria-tovel/02 Proyectos/20 Ahorro Android/LEEME.md" "$T/02 Proyectos/20 Ahorro Android/"
cp -n "memoria-tovel/03 Memoria (Obsidian)/proyectos/ahorro-android.md" "$T/03 Memoria (Obsidian)/proyectos/"
cp -n "memoria-tovel/03 Memoria (Obsidian)/historial/20 Ahorro Android.md" "$T/03 Memoria (Obsidian)/historial/"
[ -f "$T/03 Memoria (Obsidian)/bitacora/2026-12-04.md" ] \
  && cat "memoria-tovel/03 Memoria (Obsidian)/bitacora/2026-12-04.md" >> "$T/03 Memoria (Obsidian)/bitacora/2026-12-04.md" \
  || cp "memoria-tovel/03 Memoria (Obsidian)/bitacora/2026-12-04.md" "$T/03 Memoria (Obsidian)/bitacora/"
```
