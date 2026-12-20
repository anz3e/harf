# Harf Keyboard

> **Unofficial modified fork of [FUTO Keyboard](https://github.com/futo-org/android-keyboard).**
> Distributed free of charge for non-commercial use under the [FUTO Source First License 1.1](LICENSE.md) — not affiliated with FUTO Holdings or Microsoft.

**100% offline — no `INTERNET` permission, no telemetry, no cloud sync; no data ever leaves your device.** Built on the FUTO Keyboard engine with SwiftKey-inspired layouts and gestures, while keeping all upstream FUTO languages available.

## Screenshots

| Harf QWERTY (hints & merged toolbar) | Harf 123 (symbols & numpad) |
| :---: | :---: |
| <img src="docs/screenshots/harf-qwerty.png" width="380" alt="Harf QWERTY layout with digit and symbol hints and merged action toolbar" /> | <img src="docs/screenshots/harf-123.png" width="380" alt="Harf 123 9-column symbol grid with right-hand numpad" /> |

| Harf Urdu (4-row phonetic & built-in dictionary) | Kaomoji & Symbols drawer |
| :---: | :---: |
| <img src="docs/screenshots/harf-urdu.png" width="380" alt="Harf Urdu 4-row phonetic layout with live Urdu dictionary suggestions" /> | <img src="docs/screenshots/harf-kaomoji.png" width="380" alt="Emoji, Kaomoji, and Symbols drawer tabs" /> |

<p align="center">
  <strong>On-device typing-style learner (100% offline chat-export import)</strong><br /><br />
  <img src="docs/screenshots/harf-learn-typing.png" width="320" alt="Learn typing style screen for WhatsApp, Telegram, Discord, SwiftKey, and plain text exports" />
</p>

### Tap-and-hold shortcuts

Hold any shortcut key and slide left one slot — the action is always alone on the left. Hold `.` for the punctuation tray (or flick left/right for `!` / `?`).

| Undo (hold `Z`) | Cut (hold `X`) | Copy (hold `C`) | Paste (hold `V`) |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/shortcut-z.png" height="130" alt="Hold Z popup with Undo on the left slot" /> | <img src="docs/screenshots/shortcut-x.png" height="130" alt="Hold X popup with Cut on the left slot" /> | <img src="docs/screenshots/shortcut-c.png" height="130" alt="Hold C popup with Copy on the left slot" /> | <img src="docs/screenshots/shortcut-v.png" height="130" alt="Hold V popup with Paste on the left slot" /> |

| Redo (hold `Y`) | Select All (hold `A`) | Punctuation tray (hold `.`) |
| :---: | :---: | :---: |
| <img src="docs/screenshots/shortcut-y.png" height="165" alt="Hold Y popup with Redo on the left slot" /> | <img src="docs/screenshots/shortcut-a.png" height="165" alt="Hold A popup with Select All on the left slot" /> | <img src="docs/screenshots/shortcut-period.png" height="165" alt="Hold period punctuation tray popup" /> |

## What Harf changes over stock FUTO Keyboard

### Features
- **On-device typing-style learner** (*Settings → Languages & Models → Learn from chat export*): guided, zero-permission offline importer for **WhatsApp** (`.txt`/`.zip`), **Telegram** (`result.json`), **Discord** (Data Package JSON/CSV & DiscordChatExporter), **SwiftKey** (`sync_words.json`), and plain text/Markdown. Parses in memory, strips URLs/emails/phones/numbers/contact names, filters to your own messages, and feeds words + bigrams directly into your local `UserHistoryDictionary`. Raw messages are never stored.
- **Chronological multi-item QuickClip:** shows up to 4 recent copies from the last 3 minutes oldest-to-newest left-to-right; tapping a pill removes only that item so sequential copies paste back-to-back, with an automatic trailing space on clipboard paste.
- **Compact layouts (`Harf QWERTY`, `Harf Urdu`, `Harf 123`, `Harf Symbols`):** SwiftKey-style QWERTY with digits/symbols on long press (hints enabled by default), 9-column symbol grid with right-hand numpad, and 4-row Pak Urdu phonetic layout.
- **Bundled Urdu dictionary & Roman Urdu voice transliteration:** ships a 67k-word Urdu dictionary (Leipzig Corpora, CC BY 4.0) and converts Urdu-script Whisper voice dictation into Roman Urdu (with ASCII punctuation/digits and auto-capitalization) when `ur_Latn` is active.
- **Manual Incognito toggle:** one-tap toolbar switch that pauses typing history, transformer training logs, clipboard/screenshot capture, QuickClip pills, and recent-emoji tracking, with an active indicator badge on the action bar.
- **Emoji `★ Favorites`, Kaomoji & curated Symbols tabs:** `★ | Emoji | Kaomoji | Symbols` switcher inside the emoji drawer with searchable offline categories (emoticons, arrows, math, fractions/powers, currencies, marks, shapes); long-press any emoji, kaomoji, or symbol (or tap the star in the skin-tone popup) to pin it to `★ Favorites`.

### UX & gestures
- **Period flick & smart punctuation spacing:** tap for `.` / `۔`, drag left for `!`, drag right for `?` / `؟` (routed through smart punctuation spacing), hold still for the punctuation tray; `:`, `;`, closing symbols (`…`, `”`, `»`, `›`), and Urdu punctuation (`۔`, `،`, `؟`, `؛`) swap and auto-space like `.` even after swiped/suggested words while preserving `10:30` times and `https://` URLs.
- **Single left-slot shortcut popups:** on `a` (Select All), `z` (Undo), `x` (Cut), `c` (Copy), `v` (Paste), and `y` (Redo), the action always sits alone in the single slot left of your resting finger while the default hint stays under your finger and everything else moves right — one consistent blind hold-and-slide-left gesture across all six keys.
- **Non-cancelling popups & glide disarm:** long-press popups never cancel while your finger is down (releasing commits the nearest key), and opening a popup disarms glide typing so sliding in a popup never turns into a stray swipe word.
- **Merged 40dp action/suggestion strip:** shows the tool row when the editor is empty, when text is selected, after Enter, or when no suggestions exist; `>` stays pinned (dimming when no suggestions/QuickClip can be toggled) and the More (`...`) button sits at the end of the scrollable tool row.
- **Tap-to-word-end & smart cursor stepping:** first tap strictly inside another word parks the cursor at that word's end and refreshes suggestions, while a second tap inside the same word places the cursor at the exact tap spot; spacebar and backspace drag follow the direction of the text around the cursor (scanning past spaces/punctuation/digits) rather than the keyboard locale.

### Bug fixes over stock FUTO
- **Foldable keypress sound fix:** unified `config_default_sound_enabled` across screen-width form factors (preventing sound from flipping off when folding below `sw600dp`), fixed `keySoundVolumeSetting` silently persisting muted `0.0f` when opening Typing Settings, and bound `AudioManager` to `applicationContext`.
- **No single-character autocorrection:** single base characters (including combining marks) are never autocorrected.
- **Resize page & inline password autofill fixes:** `ResizeScreen` uses a single input session with clean back-arrow IME teardown so the resize bars stay open, and inline password autofill chips no longer hide on `null`/non-text `InputConnection` replies or blank out when a chip fails to inflate.
- **Script-qualified dictionary & spacing lookup:** locales with explicit scripts (like `ur_Latn`) never fall back to a different script's dictionary (`main_ur`) or spacing rules (`ur.xml`).
- **Separator autocorrect fallback:** keeps an already-available autocorrection if a pending suggestion query times out on separator press.

### Install & maintenance
- Installs side-by-side with official FUTO Keyboard (`org.futo.inputmethod.latin.harf`).
- See [`FORK.md`](FORK.md) for file-by-file changes, invariants, upstream sync (`tools/sync-upstream.sh`), and verification checklist. Agent notes: [`AGENTS.md`](AGENTS.md). Dictionary licenses: [`dictionaries/ATTRIBUTION.md`](dictionaries/ATTRIBUTION.md).

### Building Harf
```
git clone --recursive https://github.com/anz3e/harf.git
cd harf
VERSION_CODE=1000 VERSION_NAME=harf-dev ./gradlew assembleUnstableDebug
```
JDK 21 is required, and `VERSION_CODE` / `VERSION_NAME` must be set. See [`FORK.md` section 4](FORK.md#4-building) for the full setup and release signing.

---

## Upstream FUTO Keyboard notes

The goal is to make a good modern keyboard that stays offline and doesn't spy on you. This keyboard is a fork of [LatinIME, The Android Open-Source Keyboard](https://android.googlesource.com/platform/packages/inputmethods/LatinIME), with significant changes made to it.

Check out the [FUTO Keyboard website](https://keyboard.futo.tech/) for downloads and more information.

The code is licensed under the [FUTO Source First License 1.1](LICENSE.md).

## Nightly builds

Usually, a build close to the current master is available at [https://dl.keyboard.futo.org/nightly.apk](https://dl.keyboard.futo.org/nightly.apk). Read more about it here: https://docs.keyboard.futo.tech/improvements/nightly

The "Check for updates manually" button in the nightly build will check against the latest nightly, allowing you to get updated this way. It's recommended to check it once immediately after first installation in case an older version got downloaded due to CDN cache.

## Issue tracking and contributing

Please check the GitHub repository to report issues: [https://github.com/futo-org/android-keyboard/](https://github.com/futo-org/android-keyboard/)

The source code is hosted on our [internal GitLab](https://gitlab.futo.org/keyboard/latinime) and mirrored to [GitHub](https://github.com/futo-org/android-keyboard/). As registration is closed on our internal GitLab, we use GitHub instead for issues and pull requests.

If you want to help translate the app, please do so via our Pontoon instance: https://i18n-keyboard.futo.org/

Due to custom license, pull requests to this repository require signing a [CLA](https://cla.futo.org/) which you can do after opening a PR. Contributions to the [layouts repo](https://github.com/futo-org/futo-keyboard-layouts) don't require CLA as they're Apache-2.0

Please do not submit AI-generated pull requests, as these tend to make the codebase more difficult to understand. Pull requests made with clear heavy use of AI may be closed without comment. Please also avoid using AI to write issues, and try to explain it in your own words instead.

## Layouts

If you want to contribute layouts, check out the [layouts repo](https://github.com/futo-org/futo-keyboard-layouts).

## Building (upstream FUTO Keyboard)

To build Harf, follow [Building Harf](#building-harf) above. The steps below are for FUTO Keyboard itself.

When cloning the repository, you must perform a recursive clone to fetch all dependencies:
```
git clone --recursive https://gitlab.futo.org/keyboard/latinime.git
```

If you forgot to specify recursive clone, use this to fetch submodules:
```
git submodule update --init --recursive
```

You can then open the project in Android Studio and build it that way, or use gradle commands:
```
./gradlew assembleUnstableDebug
./gradlew assembleStableRelease
```

## APK signing

For official FUTO Keyboard versions, you can verify the APK's signing key fingerprint for integrity.

```
Signing key fingerprint for all versions except Google Play:

MD5: 3A:BB:71:C6:BB:E4:92:27:B1:E3:5D:81:01:48:6A:B0
SHA1: 5D:15:B3:6E:C9:6A:96:28:41:09:DD:62:93:0D:9C:39:9F:5F:06:43
SHA-256: 74:3F:AD:58:64:AB:C4:26:50:0B:2D:C2:C4:7C:8A:D3:24:CB:CD:16:03:3F:80:16:99:48:41:35:63:74:F9:95

```
