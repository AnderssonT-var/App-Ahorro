"""Verifica los límites de caracteres de la ficha de Google Play (entrega/ficha-play.md)."""
import os
import re
import sys

LIMITS = {"titulo": 30, "corta": 80, "larga": 4000, "notas": 500}
path = os.path.join(os.path.dirname(__file__), "..", "entrega", "ficha-play.md")
text = open(path, encoding="utf-8").read()
ok = True
for key, limit in LIMITS.items():
    for lang in ("es", "en"):
        m = re.search(rf"<!-- {key}-{lang} -->\n(.*?)\n<!-- /{key}-{lang} -->", text, re.S)
        value = m.group(1).strip()
        n = len(value)
        flag = "OK" if n <= limit else "EXCEDE"
        ok &= n <= limit
        print(f"{flag:6} {key}-{lang}: {n}/{limit}")
sys.exit(0 if ok else 1)
