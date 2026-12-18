#!/usr/bin/env python3
"""Build a Roman Urdu unigram+bigram combined dictionary from private chat exports.

Reads WhatsApp .txt or .zip exports locally. Strips chat metadata, URLs, emails, phone
numbers, mentions, contact-file names and sender names before counting tokens. Only the
final word/bigram counts are written; raw message text is never written to disk.

Usage:
    python3 build_roman_ur_bigram_dict.py --me "Sender Name" [--me "Alias"] --out out.combined chat1.zip chat2.txt ...

Compile with dicttool:
    java -cp dicttool_aosp.jar com.android.inputmethod.latin.dicttool.Dicttool \
        makedict -s out.combined -d main_ur_latn.dict -2 -t on
"""
import argparse
import gzip
import math
import re
import sys
import time
import zipfile
from collections import Counter

MIN_LEN = 2
MAX_LEN = 28
MIN_WORD_COUNT = 2
MIN_BIGRAM_COUNT = 2
OUR_WEIGHT = 2

MESSAGE_ANDROID = re.compile(
    r"^\d{1,4}[\/.\-]\d{1,2}[\/.\-]\d{2,4},\s*"
    r"\d{1,2}:\d{2}(?::\d{2})?\s*(?:[AP]M)?\s*-\s*"
    r"(?P<sender>[^:]+):\s?(?P<msg>.*)$",
    re.IGNORECASE,
)
MESSAGE_BRACKET = re.compile(
    r"^\[(?P<date>[^\]]+)\]\s*(?P<sender>[^:]+):\s?(?P<msg>.*)$"
)

URL = re.compile(r"https?://\S+|www\.\S+", re.IGNORECASE)
EMAIL = re.compile(r"[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}")
MENTION = re.compile(r"(?<![A-Za-z0-9_])@[A-Za-z0-9_.]+")
PHONE = re.compile(r"(?<!\d)\+?\d[\d\s().\-]{6,}\d(?!\d)")
LONG_NUMBER = re.compile(r"\b\d{4,}\b")

TOKEN = re.compile(r"[A-Za-z][A-Za-z'\-]*")
CHUNK_TOKEN = re.compile(r"[A-Za-z0-9][A-Za-z0-9'\-]*|[^\s.,!?;:\"'()]+")
SENTENCE_SPLIT = re.compile(r"[.!?؟۔\n|]+")

# Relationship words that are common Roman Urdu vocabulary even when they appear in a
# saved contact label such as "Ali Chachu" or "Sara Bhai". Keep these.
KEEP_NAME_TOKENS = {
    "bhai", "baji", "chachu", "chachi", "apa", "api", "ammi", "abu",
    "uncle", "aunty", "family", "group",
}

SYSTEM_MARKERS = (
    "messages and calls are end-to-end encrypted",
    "you changed the subject",
    "your security code with",
    "tap to learn more",
    "you deleted this message",
    "this message was deleted",
    "missed voice call",
    "missed video call",
    "joined using this group",
)


def acceptable(word: str) -> bool:
    if not (MIN_LEN <= len(word) <= MAX_LEN):
        return False
    if not TOKEN.fullmatch(word):
        return False
    low = word.lower()
    if re.search(r"(.)\1{2,}", low):
        return False
    cleaned = low.replace("'", "").replace("-", "")
    if len(cleaned) >= 5 and len(set(cleaned)) <= 2:
        return False
    return True


def read_entries(path: str) -> tuple[str, list[tuple[str, str]], list[str]]:
    """Return (chat text, [(filename, text)], vcf contact names) for a txt or zip."""
    if path.lower().endswith(".zip"):
        with zipfile.ZipFile(path) as z:
            chats = []
            vcf_names = []
            for name in z.namelist():
                if name.lower().endswith(".txt"):
                    chats.append((name, z.read(name).decode("utf-8-sig", errors="replace")))
                elif name.lower().endswith(".vcf"):
                    text = z.read(name).decode("utf-8-sig", errors="replace")
                    vcf_names.extend(parse_vcf(text))
            return "", chats, vcf_names
    with open(path, encoding="utf-8-sig", errors="replace") as f:
        return "", [(path, f.read())], []


def parse_vcf(text: str) -> list[str]:
    names = []
    for line in text.splitlines():
        line = line.strip()
        if line.upper().startswith(("FN:", "FN;", "N:", "N;")):
            value = line.split(":", 1)[-1].strip()
            if value:
                names.append(value)
    return names


def contact_label(path: str) -> str:
    base = path.replace("\\", "/").rsplit("/", 1)[-1]
    base = re.sub(r"\.zip$|\.txt$", "", base, flags=re.IGNORECASE)
    base = re.sub(r"^WhatsApp Chat with\s+", "", base, flags=re.IGNORECASE)
    base = re.sub(r"\s*\(\d+\)$", "", base)
    base = base.strip(" \u200e\u200f\u202a\u202b\u202c\u202d\u202e")
    if not base or "group" in base.lower():
        return ""
    if sum(c.isdigit() for c in base) >= 5:
        return ""
    return base


def parse_messages(text: str) -> list[tuple[str, str]]:
    messages: list[tuple[str, str]] = []
    current_sender = None
    current_parts: list[str] = []

    def flush():
        nonlocal current_sender, current_parts
        if current_sender is not None:
            messages.append((current_sender, " ".join(current_parts).strip()))
        current_sender = None
        current_parts = []

    for raw_line in text.splitlines():
        line = raw_line.strip("\u200e\u200f\u202a\u202b\u202c\u202d\u202e")
        if not line:
            continue
        m = MESSAGE_ANDROID.match(line) or MESSAGE_BRACKET.match(line)
        if m:
            flush()
            current_sender = m.group("sender").strip()
            current_parts = [m.group("msg")]
            continue
        low = line.lower()
        if any(marker in low for marker in SYSTEM_MARKERS):
            continue
        if current_sender is not None:
            # Continuation of a multi-line message.
            current_parts.append(line)
    flush()
    return messages


def build_name_filter(names: list[str], me_names: list[str]) -> tuple[set[str], list[re.Pattern]]:
    raw_names = set()
    for name in names:
        name = " ".join(name.split())
        if name:
            raw_names.add(name)
    for me in me_names:
        name = " ".join(me.split())
        if name:
            raw_names.add(name)

    name_tokens: set[str] = set()
    ascii_names: list[str] = []
    unicode_names: list[str] = []
    for name in raw_names:
        is_ascii = all(ord(c) < 128 for c in name)
        if is_ascii:
            parts = [p for p in re.split(r"[^A-Za-z'\-]+", name) if p]
            if not parts:
                continue
            ascii_names.append(" ".join(parts))
            for p in parts:
                if p.lower() not in KEEP_NAME_TOKENS:
                    name_tokens.add(p.lower())
        else:
            unicode_names.append(name)

    patterns: list[re.Pattern] = []
    # Longest first so "First Last" is removed before "First".
    for name in sorted(ascii_names, key=len, reverse=True):
        words = [re.escape(p) for p in name.split()]
        phrase = r"\s+".join(words)
        patterns.append(re.compile(r"(?<![A-Za-z])" + phrase + r"(?![A-Za-z])", re.IGNORECASE))
    for token in sorted(name_tokens, key=len, reverse=True):
        patterns.append(re.compile(r"(?<![A-Za-z])" + re.escape(token) + r"(?![A-Za-z])",
                                   re.IGNORECASE))

    # Individual tokens of multi-word ASCII names are already in name_tokens above, so
    # removing each one separately (with a boundary) catches first/last-name mentions.
    for name in sorted(set(unicode_names), key=len, reverse=True):
        patterns.append(re.compile(re.escape(name), re.IGNORECASE))

    return name_tokens, patterns


def has_phone(match: re.Match) -> bool:
    return sum(1 for c in match.group(0) if c.isdigit()) >= 7


def sanitize(text: str, patterns: list[re.Pattern]) -> str:
    text = URL.sub(" | ", text)
    text = EMAIL.sub(" | ", text)
    text = MENTION.sub(" | ", text)
    text = PHONE.sub(lambda m: " | " if has_phone(m) else m.group(0), text)
    text = LONG_NUMBER.sub(" | ", text)
    for pat in patterns:
        text = pat.sub(" | ", text)
    return text


def main(argv: list[str]) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--me", action="append", default=[],
                        help="your sender name in the chat, weighted higher; may be repeated")
    parser.add_argument("--out", required=True, help="output combined dictionary path")
    parser.add_argument("chats", nargs="+", help="WhatsApp .txt or .zip exports")
    args = parser.parse_args(argv[1:])

    all_messages: list[tuple[str, str]] = []
    raw_names: list[str] = []
    for path in args.chats:
        _, chats, vcf_names = read_entries(path)
        for name, text in chats:
            all_messages.extend(parse_messages(text))
        raw_names.extend(vcf_names)
        label = contact_label(path)
        if label:
            raw_names.append(label)

    # Sender names come from the parsed metadata itself.
    raw_names.extend(sender for sender, _ in all_messages)

    me_names = [m.strip() for m in args.me if m.strip()]
    name_tokens, patterns = build_name_filter(raw_names, me_names)
    me_set = {m.casefold() for m in me_names}
    me_messages = 0
    messages = 0

    raw_word_counts: Counter[str] = Counter()
    raw_bigram_counts: Counter[tuple[str, str]] = Counter()
    word_counts: Counter[str] = Counter()
    bigram_counts: Counter[tuple[str, str]] = Counter()
    for sender, msg in all_messages:
        low = msg.lower()
        if not msg or "<media omitted>" in low or "this message was deleted" in low:
            continue
        messages += 1
        is_me = sender.strip().casefold() in me_set
        if is_me:
            me_messages += 1
        weight = OUR_WEIGHT if is_me else 1
        clean = sanitize(msg, patterns)
        for chunk in SENTENCE_SPLIT.split(clean):
            # Keep None placeholders for dropped/name tokens so bigrams never bridge across them.
            tokens = [
                w.lower() if acceptable(w) and w.lower() not in name_tokens else None
                for w in CHUNK_TOKEN.findall(chunk)
            ]
            for w in tokens:
                if w is not None:
                    raw_word_counts[w] += 1
                    word_counts[w] += weight
            for w1, w2 in zip(tokens, tokens[1:]):
                if w1 is not None and w2 is not None:
                    raw_bigram_counts[(w1, w2)] += 1
                    bigram_counts[(w1, w2)] += weight

    words = [(w, word_counts[w]) for w, raw_n in raw_word_counts.items() if raw_n >= MIN_WORD_COUNT]
    if not words:
        raise SystemExit("no usable words after filtering")

    vocab = {w for w, _ in words}
    bigrams = [
        (pair, bigram_counts[pair])
        for pair, raw_n in raw_bigram_counts.items()
        if raw_n >= MIN_BIGRAM_COUNT and pair[0] in vocab and pair[1] in vocab
    ]

    peak_word = max(n for _, n in words)
    log_peak_word = math.log(peak_word) if peak_word > 1 else 1.0
    word_f = {
        w: min(250, max(1, 1 + round(249 * math.log(n) / log_peak_word)))
        for w, n in words
    }

    # Bigram weight from conditional probability P(next | prev), mapped to the engine's
    # 0-255 log scale where each byte step divides probability by 1.15.
    bigrams_by_word: dict[str, list[tuple[str, int, float]]] = {}
    for (w1, w2), n in bigrams:
        prev_count = word_counts[w1]
        prob = max(1e-9, min(1.0, n / prev_count))
        f = round(255 + math.log(prob) / math.log(1.15))
        f = min(255, max(1, f))
        bigrams_by_word.setdefault(w1, []).append((w2, n, f))

    # Self-check: no sender/contact name token should survive in the vocabulary.
    leaked = sorted(vocab & name_tokens)
    if leaked:
        raise SystemExit(f"refusing to write dictionary: name tokens survived: {leaked[:5]}")

    lines = [
        "dictionary=main:ur_latn,locale=ur_Latn,"
        "description=Roman Urdu personal chat bigrams,"
        f"date={int(time.time())},version=54"
    ]
    for w in sorted(vocab):
        lines.append(f" word={w},f={word_f[w]},flags=,originalFreq={min(255, word_counts[w])}")
        for w2, n, f in sorted(bigrams_by_word.get(w, []), key=lambda x: (-x[1], x[0])):
            lines.append(f"  bigram={w2},f={f}")

    with open(args.out, "w", encoding="utf-8") as f:
        f.write("\n".join(lines) + "\n")

    print(
        f"messages={messages} (me={me_messages}) words={len(words)} "
        f"bigrams={len(bigrams)} name_tokens_removed={len(name_tokens)} -> {args.out}",
        file=sys.stderr,
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv))
