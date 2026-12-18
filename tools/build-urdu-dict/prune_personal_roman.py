#!/usr/bin/env python3
"""Prune a SwiftKey export down to Roman Urdu spellings for a personal dictionary.

Keeps tokens that are not plain English (checked against the bundled English wordlist) plus a
whitelist of core Roman Urdu words that are also English words ("main", "to", "is", ...).

Usage:
    python3 prune_personal_roman.py sync_words.json dictionaries/en_wordlist.combined.gz out.combined

Then compile with dicttool:
    java -cp dicttool_aosp.jar com.android.inputmethod.latin.dicttool.Dicttool \
        makedict -s out.combined -d main_ur_latn.dict -2 -t on

The result is imported on the device once (Languages & Models -> Import resource file) and lives
in app data, so it survives APK updates without being shipped to anyone else.
"""
import gzip
import json
import re
import sys
import time

WORD = re.compile(r"^[A-Za-z][A-Za-z'\-]*$")
MIN_LEN = 2
MAX_LEN = 24
FLAT_FREQ = 150

# Roman Urdu words that collide with common English words. Keep these even though the
# English dictionary contains them.
KEEP_ALWAYS = set("""
main tum hai hain ka ki ko ke na par ab to is us ye yeh wo woh kya kyun mein se bhi kuch koi
sab aap hum kar karo ho hua hui tha thi the theen aur ek do teen log baat din raat ghar kaam
acha achha theek kal aaj abhi phir kahan kaise kaisa mera meri tera teri uska uski hamara humara
apna apni bhai dost yaar jaldi sakta sakti chahiye hoga hogi karna karni mila mili dekh dekho
sun suno jao aao khana pani paisa nahi nahin raha rahi rahe bata batao samajh pata
jiya kab kuchh yahan wahan idhar udhar andar bahar upar neeche aage peeche saath bina
""".split())


def acceptable(word: str) -> bool:
    if not (MIN_LEN <= len(word) <= MAX_LEN):
        return False
    if not WORD.match(word):
        return False
    low = word.lower()
    if re.search(r"(.)\1{2,}", low):
        return False
    cleaned = low.replace("'", "").replace("-", "")
    if len(cleaned) >= 5 and len(set(cleaned)) <= 2:
        return False
    return True


def read_english_words(path: str) -> set[str]:
    words = set()
    opener = gzip.open if path.endswith(".gz") else open
    with opener(path, "rt", encoding="utf-8", errors="replace") as f:
        for line in f:
            if line.startswith(" word="):
                words.add(line[6:].split(",", 1)[0].strip().lower())
    return words


def main(argv: list[str]) -> int:
    if len(argv) != 4:
        print(__doc__)
        return 2
    src, english_path, out = argv[1], argv[2], argv[3]

    terms = json.load(open(src, encoding="utf-8"))["terms"]
    english = read_english_words(english_path)

    kept = set()
    for term in terms:
        if not isinstance(term, str):
            continue
        w = term.strip().lower()
        if not acceptable(w):
            continue
        if w in english and w not in KEEP_ALWAYS:
            continue
        kept.add(w)

    if not kept:
        raise SystemExit("nothing survived; wrong export?")

    lines = [
        "dictionary=main:ur_latn,locale=ur_Latn,description=Roman Urdu (personal),"
        f"date={int(time.time())},version=54"
    ]
    lines += [f" word={w},f={FLAT_FREQ},flags=,originalFreq=1" for w in sorted(kept)]

    with open(out, "w", encoding="utf-8") as f:
        f.write("\n".join(lines) + "\n")

    assert open(out, encoding="utf-8").readline().startswith("dictionary=main:ur_latn")
    dropped = sum(1 for t in terms if isinstance(t, str) and t.strip().lower() in english
                  and t.strip().lower() not in KEEP_ALWAYS)
    print(f"kept {len(kept)} Roman Urdu words, dropped {dropped} plain English words", file=sys.stderr)
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv))
