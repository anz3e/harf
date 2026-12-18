#!/usr/bin/env python3
"""Build a Roman Urdu word list from a SwiftKey "sync_words.json" export.

The export is a flat list of every token the user ever typed, with no counts, so this
only produces a plain vocabulary (uniform frequency): enough for the ur_Latn locale to
have suggestions at all, since no Roman Urdu corpus exists upstream.

Usage:
    python3 build_roman_ur_dict.py sync_words.json out.combined
"""
import json
import re
import sys
import time

# Latin letters, plus the apostrophe and hyphen that Roman Urdu actually uses.
WORD = re.compile(r"^[A-Za-z][A-Za-z'\- ]*$")
MIN_LEN = 2
MAX_LEN = 28
FLAT_FREQ = 150


def acceptable(word: str) -> bool:
    if not (MIN_LEN <= len(word) <= MAX_LEN):
        return False
    if not WORD.match(word):
        return False
    low = word.lower()
    if re.search(r"(.)\1{2,}", low):        # keysmash: aaaaa
        return False
    cleaned = low.replace(" ", "").replace("'", "").replace("-", "")
    if len(cleaned) >= 5 and len(set(cleaned)) <= 2:  # keysmash: ababab
        return False
    return True


def main(argv: list[str]) -> int:
    if len(argv) != 3:
        print(__doc__)
        return 2
    src, out = argv[1], argv[2]

    with open(src, encoding="utf-8") as f:
        terms = json.load(f)["terms"]

    words = set()
    for term in terms:
        if not isinstance(term, str):
            continue
        w = term.strip().lower()
        if acceptable(w):
            words.add(w)

    if not words:
        raise SystemExit("no usable tokens; wrong export?")

    lines = [
        f"dictionary=main:ur_latn,locale=ur_Latn,description=Roman Urdu (personal SwiftKey export),"
        f"date={int(time.time())},version=54"
    ]
    lines += [f" word={w},f={FLAT_FREQ},flags=,originalFreq=1" for w in sorted(words)]

    with open(out, "w", encoding="utf-8") as f:
        f.write("\n".join(lines) + "\n")

    assert open(out, encoding="utf-8").readline().startswith("dictionary=main:ur_latn")
    print(f"wrote {out}: {len(words)} words", file=sys.stderr)
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv))
