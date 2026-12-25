# Emulator test

Installs the debug APK on an Android emulator, types on harf by tapping its keys, and saves
screenshots. `.github/workflows/emulator.yml` runs it when something is pushed to the
`claude/harf-emulator` branch. Results are in the run's summary page and, for 7 days, in its
`emulator-results` artifact (screenshots, `results.json`, `summary.md`, logcat).

To run it on your own emulator (Android 11 or newer, English (US)):

```bash
python3 tools/emulator-test/run.py --apk path/to/harf-debug.apk --out results
```

It selects harf as the keyboard and replaces an installed harf, so don't point it at your phone.

- Red job: harf doesn't install, can't be selected, can't type a word and a space, or crashes.
- Everything else (maths, dates, emoji, long press, settings screens) is reported as pass, fail,
  error or skipped, and does not turn the job red.
- `adb shell input text` skips the keyboard, so it is never used. Key positions are guessed from
  the `harf_qwerty` grid and checked by reading the text field back. If the letter keys move
  sideways, change `ROW_LEFT` and `KEY_WIDTH` in `keyboard.py`.
- If a settings label changes, change `SCREENS` in `run.py`.
- It does not test voice, swipe typing, Urdu layouts or real phones.

`python3 -m unittest discover -s tools/emulator-test -p 'test_*.py'` checks the script itself
against a pretend phone, without an emulator.
