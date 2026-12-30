# Changelog

All notable changes to Harf Keyboard are documented here.

## [Unreleased]

## [0.37-urdu9] - 2026-12-31

### Added
- **Spoken commands** in voice typing: say "new line", "new paragraph", "comma", "full stop", "question mark" or "exclamation mark", in English or Urdu. Off until switched on under Voice input.
- **Tap map:** each key now shows a fading blob for where your taps land and how far they scatter. Once it has done clearly better than the keys as drawn, autocorrect goes by it.

### Changed
- **Tap map learning:** a word is learned only if it stays; deleting or undoing drops it. Letters autocorrect changed are not learned from, and a finger that slid counts where it landed.
- **Suggestions & correction** is tidier: Correction and Suggestions up front, with Your words, Advanced and Extras on their own pages, and shorter wording.
- **Space bar:** holding it changes language. A sideways swipe no longer can, and the small arrows are gone. Anyone who had swipe set to Switch language now has it on hold.
- **Urdu voice typing:** an Urdu keyboard decides the script by itself. The voice setting, now "Urdu speech on other keyboards", is only for the others.

### Fixed
- Voice typing now uses your Roman Urdu spellings written with accents (ŕ ṭ ḍ ń).

## [0.37-urdu8] - 2026-12-30

### Added
- **Live voice typing** (tinyasr): text appears while you speak and corrects itself, in the language of the keyboard you are on. Urdu, Hindi, Marathi, English, Russian and Ukrainian are built in.
- **Live voice languages:** other languages are a file you download in your browser and add. Harf still has no internet permission.
- **Voice typing engine** setting: Live, or Whisper as before.

### Changed
- The app is about 70 MB bigger, for the built-in voice models.

## [0.37-urdu7] - 2026-12-28

### Added
- **More time and date phrases:** before and after ("2 ghanty pehly", "in half an hour", "derh ghanta baad"), days, weeks, months and years ("3 din baad"), clock times ("shaam 5 bajay", "sawa 5 bje"), "kal subah" and "day after tomorrow".
- **Accented Roman Urdu:** long-press r, t, d and n for ŕ, ṭ, ḍ and ń. Plain typing finds words that have them.
- **Suggestions settings** with a switch each for dates, time, emojis, maths and contacts.
- **Corrections you undo:** undone three times, a correction is only offered, until you pick it.
- **Where your taps land:** learned on the phone and shown in a popup. Typing is not changed yet.
- **Settings** on the long-press of Enter.

### Changed
- Kaomojis are filled like buttons.
- Android's own backup and phone transfer no longer carry harf's data. harf's Backup still does.

### Fixed
- A damaged or half-copied model file no longer replaces the working one or crashes the keyboard.
- Screenshots taken in incognito are not saved later.
- Turning off personalised suggestions also removes the learned copies kept for chat import.
- "hello :)" keeps its space.
- Dragging the space bar no longer sticks where Urdu meets English.
- Voice typing keeps "kam" and "kaam" apart, and long dictation no longer loses words in Roman Urdu.
- Picking a date after backspace no longer replaces your word.
- Long sums, lakh commas and "Rs" or "$" sums are answered right.
- Learned emails, the voice panel, Urdu phones and number pads, the suggestion strip, emoji skin tones and crash report contents.

## [0.37-urdu6] - 2026-12-27

### Added
- **More dates:** parso, the weekdays (in English and Urdu), agla and pichla, hafta after those, tmrw and yday.
- **Time:** "time", "in 3 hours" or "30 min baad" offers the clock time.
- **Email addresses** typed in any text box are learned on the phone and offered once you start typing one. Never in password or incognito fields.
- **ﷺ** on long-press of s.
- **Language popup on the space bar:** when swiping the space bar moves the cursor, hold it, slide up or down and let go. It takes its colors from the keyboard theme, light or dark.
- **Turn a language off** without removing it, on its page under Languages.
- **Current keyboard wins close calls**, a switch under Languages for mixed typing. Off unless you turn it on.
- **Snowfall Adaptive theme:** Snowfall by day, true black by night.

### Changed
- Date, time, emoji, contact and maths suggestions stay after the space, until the next word.
- Dates read like "Sun, 27 Dec", and tapping one adds it after your word.
- **Harf Adaptive light** has a white background and light grey keys.
- **Emoji words** is one table: the word on the left, its emojis on the right.
- Urdu voice typing should use more full stops, question marks and some commas.

### Fixed
- The bottom row of keys is no longer cut off when there is little space under the keyboard.

## [0.37-urdu5] - 2026-12-26

### Fixed
- **The Urdu keyboard model now works on phones.** A maths error in the phone (ARM) code made it produce nonsense, so Roman Urdu voice results fell back to a bare letter-by-letter spelling and the model's typing suggestions never showed.

## [0.37-urdu4] - 2026-12-26

### Added
- **Emoji taps add up:** the emoji box and the suggestions stay until you start a new word. The first tap replaces the word, later taps add more.
- **Your emoji words:** settings has a list of words and their emojis that you can edit, with jaan, janeman, paali and pyari added. It also learns from your picks, never in password or incognito fields, and offers an emoji after fewer letters the more you pick it.
- **Quick maths:** typing "=" after a sum shows the answer; tapping it appends it.
- **Day and date:** aaj and today offer today's date; kal offers yesterday and tomorrow.
- **Contact names** in suggestions, off until you turn it on. Names stay on the phone.
- **Letter animation** on the suggestion strip, with a switch.
- **Fraction and raised numbers** on long-press, and a switch for capital key labels.
- **Gboard-style and Samsung-style layouts**, picked from a preview at first setup or later in settings.
- **Harf Adaptive theme**, light and dark, and the new default.
- **Voice in two languages:** with English and Urdu mixed on one keyboard and an Urdu voice model imported, each recording goes to the English or the Urdu model. A recording that mixes both languages still comes out from one model.
- **What's new** screen, and a **Check for updates** button that opens this repository's releases page.
- A note on the Payment screen that payments go to FUTO.

### Changed
- **Settings** are regrouped, with a simpler Languages screen and one "Autocorrect strength" slider.
- **Harf bottom row:** 123, emoji, comma, space, period, enter.
- FUTO's update check is removed. harf still has no internet permission.

### Fixed
- The number row switch now works on harf layouts.
- A late result could put a finished word's old suggestions back on the strip.
- Copied clips could stay hidden after pressing Send.

## [0.37-urdu3] - 2026-12-25

### Added
- **Urdu transformer model support:** an Urdu model chosen in Languages & Models now reads taps on the Urdu-script layout (models with `opt_ur_arab_char_tokens_v1`), so Nastaliq typing gets the same model autocorrect and predictions as Roman Urdu. Older models ignore those taps as before.
- **Newest copy shown large:** the strip shows only the newest clip, on up to two lines, with any code, email or link found in it and a `+N` button that opens the clipboard list for older copies.
- **Urdu voice script setting:** Voice Input settings choose whether dictated Urdu comes out as the keyboard layout says, always in Urdu script, or always in Roman Urdu.
- **Voice output in your spellings:** Roman Urdu voice results are respelled from the Roman Urdu dictionary you imported, read on the phone only.
- **Emoji box on the right:** up to three tappable emojis, shown while the word is still being typed, with English and Roman Urdu words, ordered by what you pick.
- **Arrow over password chips:** the arrow flips between password manager suggestions and the tools, including in an empty field.
- **New app icon:** the letter ح, dark on cream in light mode and cream on dark in dark mode, with a themed-icon layer.
- **Roman Urdu voice through the model:** with `ur_Latn` active, the final voice result is rewritten by the Urdu model's converter (`opt_ur_to_latn_convert_v1`) instead of the small word table. Partial results, and any clause the model can't handle, still use the table.

### Fixed
- **Enter hid your other clips:** pressing Enter no longer hides copies that were still waiting to be pasted.
- **Repeated sentences with Urdu-tuned voice models:** Urdu voice input now gives Whisper a wider audio window, so a model that was not trained for FUTO's short window no longer repeats what you said.
- **Roman Urdu swipe with English on the same layout:** when English looked like the more likely language, Roman Urdu words got 0.3 weight for swipe (against 0.8 for tapping), so swipes almost always came out English. Roman Urdu now gets the tapping weight for swipe too.
- **Crash on a model that fails to load:** `LlamaAdapter` freed the model and context twice when its tokenizer could not be read; it now frees them once.

## [0.36] - 2026-12-22

### Fixed
- **Urdu backspace swipe direction:** swiping left on the delete key now selects and deletes the word before the cursor, matching English, instead of requiring a right swipe off the right-edge key where there is no room.
- **Recent screenshot capture and QuickClip:** filters out pending/empty screenshots, serializes scans, writes unique thumbnail files, and keeps QuickClip pills in chronological order.
- **Emoji Favorites layout and reorder:** moved `★ Favorites` inline above `Recent` in the main emoji grid and added touch-drag `Reorder` / `Done` while keeping long-press pin/unpin.
- **Learn Typing Style import and undo:** replaced setup steps with a guided 4-step `Import chat` wizard, per-app export instructions, sender filter, explicit language confirmation, and last-5 import snapshots with `Undo` / `Restore`.
- **Save recent screenshots permission:** the toggle now follows the live Photos permission, turns off when revoked, and sends the user to app settings after a permanent denial.

## [0.35] - 2026-12-21

### Added
- **Emoji panel `★` Favorites tab (#5):** unified Favorites tab first in the emoji drawer (`★ | Emoji | Kaomoji | Symbols`) that auto-opens when non-empty and stores up to 120 favorite emojis, ASCII emotes, kaomoji, and symbols in DataStore (cached in `PersistentEmojiState` for instant open). Long-press any cell to pin/unpin (or tap the star inside the skin-tone popup for toneable emojis); mixed 6-column grid gives kaomoji/ASCII wider cells and emoji/symbols single cells, supports searching pinned emojis by translated name, and uses the compat emoji font when needed.

### Fixed
- **Resize page closing the keyboard (#4):** removed the duplicate hidden Compose `TextInputSession` in `ResizeScreen`, enabled `autoshow = true` on `AndroidTextInput` with posted/retried `showSoftInput` for Android 14–16 transitions, and hid the IME on screen exit so the resize bars stay open while editing and close cleanly on back.
- **Inline password autofill reliability (#3):** stopped hiding inline chips when `getTextBeforeCursor` returns `null` (common on password/WebView fields) or on non-text events, filtered uninflated/failed `null` views so the strip never blanks out, and reset the hidden flag on fresh non-empty autofill responses.
- **Per-keystroke Binder IPC overhead (#2, #3):** `GeneralIME.onEventInternal` now skips synchronous `RichInputConnection.hasText()` IPC calls on pure text insertions and non-content events while still checking delete/Cut/Undo/Enter truthfully.
- **Emoji tab chip wrapping:** made the emoji drawer tab bar single-line and horizontally scrollable so `Symbols` never wraps on 420dpi screens.

### Changed
- **Auto-space after `:`, `;`, closing punctuation, and Urdu punctuation:** cleared `symbols_optionally_preceded_by_space` in `default.xml` so `:` and `;` swap and insert a trailing space just like `.` even after swiped/suggested words (while still preserving `10:30` digits and `https://` schemas), added `…`, `”`, `»`, `›`, `—`, `–`, added `spacing-and-punctuations/ur.xml` for Urdu `۔`, `،`, `؟`, and `؛`, and script-qualified `SpacingAndPunctuations` lookup so Roman Urdu (`ur_Latn`) never inherits `ur.xml`.

## [0.34] - 2026-12-19

### Added
- **FUTO Swipe credit:** Credits now lists "Swipe typing powered by FUTO Swipe" with the full FUTO Model Weights License, as that license requires before the app is shared.
- **Automatic GitHub releases:** pushing a `v*` tag builds a signed APK and publishes it as a release (needs the signing secrets, see `FORK.md` section 4).

## [0.33] - 2026-12-19

### Changed
- **Restored stock FUTO suggestion strip behavior on `master`:** Removed the suggestion strip animation rework, `Animate suggestions` toggle, `80ms` mid-word burst debounce, and sticky slot overrides, keeping `master` on crisp stock FUTO instant suggestions (while preserving the `AutoFitText` `NaN`/pivot/RTL/cache fixes, smart toolbar auto-show triggers, Incognito mode, Kaomoji/Symbols, and second-tap cursor placement).
- **Parked animation experiments on branch `experiment/suggestion-strip-animation`:** Preserved v0.28–v0.32 animation work and recorded full 60fps Samsung analysis + failure notes in `FORK.md` section 7. Future animation work stays on a separate branch until verified on device.

## [0.32] - 2026-12-19

### Added
- **`Animate suggestions` setting** (*Settings → Text Prediction*): toggles Harf's enhanced suggestion strip UX on/off (turning it off restores exact stock FUTO suggestion strip behavior, layout, timing, and `"quotes"`).

### Changed
- **Draw-phase cadence-gated suggestion crossfade (`ActionBar.kt`):** Replaced per-codepoint `SpanStyle` waves with cached intact `TextLayoutResult` rendering (0 recompositions/frame, intact Urdu cursive ligatures and ZWJ emojis). Rapid typing bursts (`< 140ms` or mid-fade interruption) snap crisply at `0ms` (zero strobing or double-vision); settled swaps (Space, word commit, swipe, pause `≥ 140ms`) run a `100ms` asymmetric crossfade (`0..40ms` outgoing, `25..100ms` incoming). Also fixed `AutoFitText` `0×0` `NaN` division, `Offset.Zero` scale pivot, and `LocalLayoutDirection` RTL support.
- **Sticky side slots, burst debounce & quoteless verbatim pill (`ActionBar.kt`, `GeneralIME.kt`):** Added an `80ms` mid-word typing debounce (Space-commit remains instant via `ensureSuggestionsCompleted()`), pinned surviving Left/Right side candidates to their existing slots, limited verbatim Left display to active autocorrect overrides (case-insensitively deduped) with a subtle tinted pill background instead of `"quotes"`, and held the last non-empty suggestions during the `200ms` settle before Tools.

### Tests
- Updated `ActionBarStateTest` for asymmetric dissolve alphas, burst/interruption snapping, sticky side slots, case-insensitive verbatim dedup, and stock FUTO fallback when disabled.

## [0.31] - 2026-12-18

### Changed
- **Samsung-style letter-wave cross-dissolve for suggestions:** Replaced the vertical micro-roll and prefix-tail dimming in `ActionBar.kt` with a stationary `180ms` per-slot cross-dissolve. Shared starting letters stay 100% solid while outgoing changed letters fade out right-to-left directly underneath incoming changed letters fading in left-to-right (zero vertical bounce, zero blink-out frames, surrogate-pair safe for emojis and RTL Urdu).
- **Stable suggestion slot roles:** `resolveSuggestionSlots` now keeps Center on the primary/autocorrect prediction, Left on the verbatim typed word when distinct from Center (else 2nd match), and Right on emoji (when present) or the next match — stopping words from hopping Left ↔ Center ↔ Right when autocorrect toggles on/off.

### Tests
- Updated `ActionBarStateTest` for `commonPrefixLength` (including emoji surrogate pairs), `staggeredCharAlpha` wave ordering, and stable slot role assignment.

## [0.30] - 2026-12-18

### Changed
- **Tap-to-word-end second tap:** `InputLogic` now only snaps a tap to word end when jumping into a word from outside it (`shouldSnapTapToWordEnd`); tapping again when the cursor is already at the end of (or inside) that word places the cursor at the exact tap offset, matching SwiftKey.

### Tests
- Added `InputLogicTapSnapTest` covering first-tap word-end snapping vs second-tap/same-word exact cursor placement.

## [0.29] - 2026-12-18

### Fixed
- **Crash during fast typing after prefix ink-fill:** `ActionBar.SuggestionItem` called `coerceIn(fillFrom, typedPrefixLength)` when `typedPrefixLength` dropped to `0` (e.g. Space or new word) while an ink-fill animation was still mid-flight, throwing `IllegalArgumentException`. Clamped span bounds cleanly via `computeInkFillSpan` and reset `effectiveInk` on word change.
- **Suggestion bar blinking at fast typing speed:** Raised per-slot micro-roll floor from `alpha = 0f` (blanking out mid-word) to `0.55f → 1f` with a snappier `90ms` / `3dp` lift so words stay legible and never flash blank between rapid keystrokes.

### Tests
- Added `inkFillSpanHandlesPrefixDropMidAnimationWithoutCrashing` regression test in `ActionBarStateTest`.

## [0.28] - 2026-12-18

### Added
- **Manual Incognito mode (`IncognitoAction`):** Toolbar toggle that pauses `UserHistoryDictionary` learning, transformer training logs, clipboard history & screenshot capture, QuickClip surfaces, and recent-emoji tracking, with a persistent clickable toolbar badge while active.
- **Kaomoji & curated Symbols tabs:** Added an `Emoji | Kaomoji | Symbols` switcher inside the emoji drawer with searchable offline categories (Happy, Love, Shrug, Sad, Angry, Surprise, Cool, Animals; Arrows, Math, Fractions, Currency, Marks, Shapes).
- **Suggestion strip animation (Prefix Ink-Fill + Per-Slot Micro-Roll):** Normalized `SuggestionItems` onto three stable positional slots so autocorrect transitions never reset slot state. Changed slots roll up `6dp` with fade (`150ms`, `CubicBezierEasing(0.2, 0, 0, 1)`) while unchanged words stay stationary; on the center slot, untyped predicted tails render muted and newly typed characters ink-fill to full contrast (`120ms`).
- **Smarter toolbar auto-show:** Action bar now automatically surfaces Tools when the suggestion strip has no visible suggestions (with a `200ms` settle delay to avoid mid-typing flicker), when text is selected, or right after pressing Enter (auto-collapsing back to Suggestions on the next typed key).

### Tests
- Added `ActionBarStateTest` and `IncognitoAndGlyphsTest` covering prefix ink-fill matching, stable 3-slot resolution, toolbar auto-show rules, Incognito toggling, and Kaomoji/Symbol catalog search.

## [0.27] - 2026-12-18

### Fixed
- **Cold-start chat-export import (#1):** `ExpandableBinaryDictionary.batchUpdateEntriesForWords` now runs on the dictionary background executor under a single write lock after any queued dictionary reload completes, and reloads if a queued `close()` cleared the dictionary. Removed the obsolete "Open the keyboard once..." error hint from `TypingStyleLearner`.
- **Unigram vs. bigram count reporting:** `batchUpdateEntriesForWords` now checks `!entry.ngramContext.isValid()` instead of `getPrevWordCount() == 0`, so unigrams (`EMPTY_PREV_WORDS_INFO`) are counted as words instead of bigrams.

### Changed
- **Toolbar More (`...`) button:** Moved `MoreActionsAction` from next to the left `>` toggle to the tail of the scrollable tool row as a flat icon, and switched left/right toolbar scroll fades to `canScrollBackward`/`canScrollForward`.

### Tests
- Added `ExpandableBinaryDictionaryBatchUpdateTest` covering cold-start reload ordering, queued `close()` recovery, and empty batches.

## [0.26] - 2026-12-18

### Fixed
- **Chat-export learner silent failure:** `batchUpdateEntriesForWords` returns actual unigram/bigram insert counts and flush status (`BatchUpdateResult`) so failed writes report an error instead of success.
- **Explicit sender opt-in:** Multi-sender chat exports no longer learn everyone when no sender is selected and "Also learn from other senders" is off.
- **Legacy layout migration:** Mapped legacy `swiftkey_*` layout IDs to `harf_*` in `LayoutManager`.

### Added
- Offline multi-format typing-style learner (WhatsApp, Telegram, Discord, SwiftKey, plain text) with guided Settings UI (`LearnTypingStyleScreen`).
- GitHub Actions JVM unit-test workflow (`.github/workflows/unit-tests.yml`).
