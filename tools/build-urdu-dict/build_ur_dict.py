#!/usr/bin/env python3
"""Build dictionaries/ur_wordlist.combined.gz for FUTO Keyboard from Leipzig corpora.

Input: Leipzig *-words.txt files (lines are "<count>\\t<word>", UTF-8).
Output: gzipped AOSP "combined" wordlist, same shape as dictionaries/en_wordlist.combined.gz:

    dictionary=main:ur,locale=ur,description=Urdu,date=<epoch>,version=54
     word=<word>,f=<freq 0-255>,flags=,originalFreq=<raw count>

Usage:
    python3 build_ur_dict.py out.combined.gz corpus1-words.txt [corpus2-words.txt ...]

Corpora: https://wortschatz.uni-leipzig.de (CC BY 4.0). Attribution is required if
the resulting dictionary is redistributed.
"""
import gzip
import math
import re
import sys
import time
import unicodedata

MIN_FREQ = 2          # drop once-seen typos/hapax noise
MIN_LEN = 2
MAX_LEN = 16
MAX_WORDS = 150_000

# Urdu/Arabic-script letters and their presentation forms. Nothing else survives.
URDU_LETTER = re.compile(
    "[\u0620-\u063f\u0641-\u064a\u066e-\u06d3\u06d5\u06e5\u06e6\u06ee\u06ef"
    "\u06fa-\u06ff]"
)
# Everything allowed to stay in a token: the letters above.
ALLOWED = re.compile(
    "^[\u0620-\u063f\u0641-\u064a\u066e-\u06d3\u06d5\u06e5\u06e6\u06ee\u06ef"
    "\u06fa-\u06ff]+$"
)
# Harakat, Quranic marks and tatweel: not part of the spelling.
STRIP = re.compile("[\u0640\u064b-\u065f\u0670\u06d6-\u06ed]")

# Orthographic normalisation: Arabic look-alikes collapse onto the Urdu letters
# that the keyboard actually types, otherwise autocorrect can never match.
NORMALISE = str.maketrans({
    "\u064a": "\u06cc",  # ARABIC YEH -> FARSI YEH
    "\u0649": "\u06cc",  # ALEF MAKSURA -> FARSI YEH
    "\u0643": "\u06a9",  # ARABIC KAF -> KEHEH
    "\u0629": "\u06c1",  # TEH MARBUTA -> HEH GOAL
    "\u06c0": "\u06c1",  # HEH WITH YEH ABOVE -> HEH GOAL
    "\u06d3": "\u06d2",  # YEH BARREE WITH HAMZA -> YEH BARREE
})


def normalise(word: str) -> str | None:
    # NFKC first: newscrawl pages contain Arabic presentation forms (visual order,
    # U+FB50-U+FEFF). NFKC folds those back into the logical letters a keyboard emits.
    word = unicodedata.normalize("NFKC", word)
    word = STRIP.sub("", word)
    word = word.translate(NORMALISE)
    word = unicodedata.normalize("NFC", word)
    if not (MIN_LEN <= len(word) <= MAX_LEN):
        return None
    if not ALLOWED.match(word):
        return None
    if not URDU_LETTER.search(word):
        return None
    return word


def read_counts(path: str) -> dict[str, int]:
    counts: dict[str, int] = {}
    with open(path, encoding="utf-8", errors="replace") as f:
        for line in f:
            line = line.rstrip("\n")
            if not line:
                continue
            parts = line.split("\t")
            # Leipzig word lists come as "<rank>\t<word>\t<count>" but tolerate
            # the two column "<count>\t<word>" shape as well.
            if len(parts) >= 3:
                word, head = parts[1], parts[2]
            elif len(parts) == 2:
                head, word = parts[0], parts[1]
            else:
                continue
            try:
                n = int(head.strip())
            except ValueError:
                continue
            w = normalise(word.strip())
            if w is None:
                continue
            counts[w] = counts.get(w, 0) + n
    return counts


def main(argv: list[str]) -> int:
    if len(argv) < 3:
        print(__doc__)
        return 2
    out_path, sources = argv[1], argv[2:]

    total: dict[str, int] = {}
    for src in sources:
        part = read_counts(src)
        print(f"{src}: {len(part)} usable tokens", file=sys.stderr)
        for w, n in part.items():
            total[w] = total.get(w, 0) + n

    kept = [(w, n) for w, n in total.items() if n >= MIN_FREQ]

    # Newscrawl mangles some inter-word spaces ("روپےرکھےگئےہیں"). A long token that
    # segments cleanly into two or more frequent words is one of those, not a real word.
    def segments_into_words(w: str) -> bool:
        n = len(w)
        reachable = [False] * (n + 1)
        reachable[0] = True
        for i in range(n):
            if not reachable[i]:
                continue
            for j in range(i + 2, n + 1):
                if total.get(w[i:j], 0) >= 20:
                    reachable[j] = True
        # also require that the whole token is not itself a frequent word
        return reachable[n] and total.get(w, 0) < 200

    kept = [(w, n) for w, n in kept if len(w) < 10 or not segments_into_words(w)]
    kept.sort(key=lambda x: (-x[1], x[0]))
    kept = kept[:MAX_WORDS]
    if not kept:
        raise SystemExit("no words survived filtering; check inputs")

    # f is the weight the engine actually ranks with (a byte). Log scaling keeps the
    # long tail usable; linear scaling would squash everything past the top few words to 1.
    peak = kept[0][1]
    log_peak = math.log(peak) if peak > 1 else 1.0
    lines = [
        "dictionary=main:ur,locale=ur,"
        "description=Urdu (Leipzig Corpora Collection CC BY 4.0),"
        f"date={int(time.time())},version=54"
    ]
    for w, n in kept:
        f = 1 + round(249 * math.log(max(1, n)) / log_peak)
        lines.append(f" word={w},f={min(250, max(1, f))},flags=,originalFreq={min(255, n)}")

    payload = ("\n".join(lines) + "\n").encode("utf-8")
    with gzip.open(out_path, "wb", compresslevel=9) as f:
        f.write(payload)

    # Self-check: the file must round-trip and start with the header we claim.
    with gzip.open(out_path, "rt", encoding="utf-8") as f:
        first = f.readline().strip()
        count = sum(1 for _ in f)
    assert first.startswith("dictionary=main:ur,locale=ur"), first
    assert count == len(kept), (count, len(kept))
    print(f"wrote {out_path}: {count} words, {len(payload)} bytes uncompressed", file=sys.stderr)
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv))
