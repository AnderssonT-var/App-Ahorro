"""Genera los strings.xml de español (principal) e inglés desde strings_data.py."""
import os, sys
sys.path.insert(0, os.path.dirname(__file__))
from strings_data import S, P

ROOT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res")

def esc(t):
    t = t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    t = t.replace("'", "\\'").replace('"', '\\"')
    t = t.replace("\n", "\\n")
    return t

def write(folder, idx):
    keys = [k for k, *_ in S]
    assert len(keys) == len(set(keys)), "claves duplicadas"
    lines = ['<?xml version="1.0" encoding="utf-8"?>', "<!-- Generado por tools/gen_strings.py: edita tools/strings_data.py -->", "<resources>"]
    for row in S:
        k, text = row[0], row[idx]
        # Los nombres propios no se traducen: van solo en values/ con translatable="false".
        untranslatable = k in ("app_name", "about_signature", "about_company", "pro_name", "language_es", "language_en")
        if untranslatable and idx == 2:
            continue
        attrs = ' translatable="false"' if untranslatable else ""
        lines.append(f'    <string name="{k}"{attrs}>{esc(text)}</string>')
    for k, es, en in P:
        forms = es if idx == 1 else en
        lines.append(f'    <plurals name="{k}">')
        for q, t in forms.items():
            lines.append(f'        <item quantity="{q}">{esc(t)}</item>')
        lines.append("    </plurals>")
    lines.append("</resources>")
    os.makedirs(os.path.join(ROOT, folder), exist_ok=True)
    with open(os.path.join(ROOT, folder, "strings.xml"), "w", encoding="utf-8") as f:
        f.write("\n".join(lines) + "\n")

write("values", 1)
write("values-en", 2)
print(len(S), "textos,", len(P), "plurales")
