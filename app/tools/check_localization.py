#!/usr/bin/env python3
"""Check that programmatic UI resource references are present in both languages."""
from pathlib import Path
from xml.etree import ElementTree as ET
import re

root = Path(__file__).resolve().parents[1]
def strings(path):
    entries = ET.parse(path).getroot().findall("string")
    keys = {node.attrib["name"]: node.text for node in entries}
    assert len(keys) == len(entries), f"Duplicate resource in {path}"
    assert all(keys.values()), f"Empty string in {path}"
    return keys
es = strings(root / "res/values/strings.xml")
en = strings(root / "res/values-en/strings.xml")
assert es.keys() == en.keys(), f"Missing translations: {es.keys() ^ en.keys()}"
sources = list((root / "src").rglob("*.java"))
refs = {m for f in sources for m in re.findall(r"(?<!android\.)R\.string\.(\w+)", f.read_text())}
assert refs <= es.keys(), f"Undefined strings: {refs - es.keys()}"
# Preserve the inline icon markers consumed by FaButton and the spaces in dynamic labels.
for key, value in es.items():
    a, b = value[1:-1], en[key][1:-1]
    assert a.startswith(" ") == b.startswith(" "), f"Leading whitespace: {key}"
    assert a.endswith(" ") == b.endswith(" "), f"Trailing whitespace: {key}"
    for prefix in ("＋ ", "‹ "):
        assert a.startswith(prefix) == b.startswith(prefix), f"Icon prefix: {key}"
    for suffix in (" ›", " ✓"):
        assert a.endswith(suffix) == b.endswith(suffix), f"Icon suffix: {key}"
    assert re.findall(r"%\d*\$?[dsf]", a) == re.findall(r"%\d*\$?[dsf]", b), f"Format mismatch: {key}"
assert es["ui_idioma"] == '"Idioma"' and en["ui_idioma"] == '"Language"'
assert en["ui_exportar"] == '"Export"' and en["ui_ajustes"] == '"Settings"'
print(f"Localization: {len(es)} matched strings in Spanish and English, {len(refs)} resource references validated")
