"""Agrega textos nuevos a strings_data.py (sin duplicar claves) y regenera los strings.xml."""
import os, re, sys, json, subprocess
HERE = os.path.dirname(__file__)
PATH = os.path.join(HERE, "strings_data.py")

def add(strings=(), plurals=(), replace=()):
    src = open(PATH, encoding="utf-8").read()
    ns = {}
    exec(src, ns)
    have = {k for k, *_ in ns["S"]}
    haveP = {k for k, *_ in ns["P"]}
    for key, es, en in replace:
        pat = re.compile(r'^\("' + re.escape(key) + r'", .*\),$', re.M)
        assert pat.search(src), key
        src = pat.sub(lambda m: "(" + json.dumps(key, ensure_ascii=False) + ", " + json.dumps(es, ensure_ascii=False) + ", " + json.dumps(en, ensure_ascii=False) + "),", src, count=1)
    new = [s for s in strings if s[0] not in have]
    newP = [p for p in plurals if p[0] not in haveP]
    lines = "".join("(" + ", ".join(json.dumps(x, ensure_ascii=False) for x in s) + "),\n" for s in new)
    i = src.index("\nP = [")
    j = src.rindex("]", 0, i)
    src = src[:j] + lines + src[j:]
    if newP:
        linesP = "".join("(" + ", ".join(json.dumps(x, ensure_ascii=False) for x in p) + "),\n" for p in newP)
        k = src.rindex("]")
        src = src[:k] + linesP + src[k:]
    open(PATH, "w", encoding="utf-8").write(src)
    subprocess.run([sys.executable, os.path.join(HERE, "gen_strings.py")], check=True)
