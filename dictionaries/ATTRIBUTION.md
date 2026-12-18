# Dictionary attribution

## `main_ur.dict` and `dictionaries/ur_wordlist.combined.gz`

Built by `tools/build-urdu-dict/build_ur_dict.py`.

Source corpora, both from the Leipzig Corpora Collection, Universität Leipzig,
licensed under **CC BY 4.0** (https://wortschatz.uni-leipzig.de/en/download):

- `urd_newscrawl_2011_300K` (Urdu newscrawl, 2011)
- `urd_wikipedia_2021_100K` (Urdu Wikipedia, 2021)

Required attribution: "Corpus data: Leipzig Corpora Collection, Universität Leipzig
(CC BY 4.0)". This string is also embedded in the dictionary header `description` field
of every build produced by the script.

Processing applied: Unicode NFKC then NFC (folds Arabic presentation forms to logical
letters), harakat/Quranic marks and tatweel removed, Arabic look-alikes normalised to the
Urdu letters the keyboard emits (`ي→ی`, `ك→ک`, `ة→ہ`, `ۓ→ے`), tokens limited to Urdu
script, length 2-16, minimum raw count 2, multi-word concatenations rejected by dynamic
programming segmentation, frequencies log-scaled into the 1-250 byte range the engine
uses as a weight.

## Not included

- `gitlab.com/indicproject/dictionaries` `ur_wordlist.combined` (GPLv2) was evaluated and
  deliberately not used, to keep the redistribution story simple.
- Personal Roman Urdu dictionaries built with `tools/build-urdu-dict/` are intentionally not
  bundled in this repository or its APK; users import their own locally on-device.
