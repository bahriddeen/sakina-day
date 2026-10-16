#!/usr/bin/env python3
"""Rewrites Uzbek Latin text to the new alphabet (Senate, 10 Sep 2026): sh→ş, ch→ç, oʻ→ö, gʻ→ğ.

Usage: tools/uz_new_alphabet.py FILE...   (Android string XML; only the text between tags changes)
"ng" stays two letters, and a tutuq belgisi between letters (s'h, maʼno) is left alone.
"""
import re
import sys

APOS = "ʻ‘"  # ʻ and ‘, both used for oʻ / gʻ


def convert(text: str) -> str:
    text = re.sub(f"O[{APOS}]", "Ö", text)
    text = re.sub(f"o[{APOS}]", "ö", text)
    text = re.sub(f"G[{APOS}]", "Ğ", text)
    text = re.sub(f"g[{APOS}]", "ğ", text)
    text = re.sub("S[Hh]", "Ş", text)
    text = text.replace("sh", "ş")
    text = re.sub("C[Hh]", "Ç", text)
    text = text.replace("ch", "ç")
    return text


def convert_xml(src: str) -> str:
    return re.sub(r">([^<]*)<", lambda m: ">" + convert(m.group(1)) + "<", src)


if __name__ == "__main__":
    for path in sys.argv[1:]:
        with open(path, encoding="utf-8") as f:
            src = f.read()
        out = convert_xml(src)
        with open(path, "w", encoding="utf-8") as f:
            f.write(out)
        changed = sum(convert(t) != t for t in re.findall(r">([^<]*)<", src))
        print(f"{path}: {changed} texts changed")
