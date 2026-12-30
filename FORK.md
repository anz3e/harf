# Harf Keyboard: what this fork changes, and how to keep it alive

This is an unofficial, non-commercial fork of [FUTO Keyboard](https://github.com/futo-org/android-keyboard)
(the `latinime` codebase), not affiliated with FUTO Holdings or Microsoft. It adds SwiftKey-inspired
layouts, gestures, touch behaviours, and prediction/UI improvements while keeping all upstream
FUTO languages available.

**Read this file before touching anything.** It exists so that an agent (or a future you) can
update the fork when upstream FUTO moves without re-deriving every decision from scratch.

---

## 1. Invariants

Break one of these and the fork is broken, even if it compiles.

1. `java/assets/layouts` is **vendored**, not a git submodule. `java/assets/futo-swipe` is vendored
   too, with real model files instead of Git LFS pointers. Do not re-add them as submodules.
2. `ur_Latn` must never load `main_ur` (Urdu script). `Dictionaries.kt` guarantees this by
   qualifying the fallback with the script. Keep that property if you touch dictionary lookup.
3. A flick key must still be able to own a `moreKeys` popup. `FlickKey.computeData()` must not
   reset `moreKeys` or `longPressEnabled`.
4. The period key's flick must route through `onCodeInput`, never `commitText`, or smart
   punctuation spacing breaks.
5. Release builds must be signed via `keystore.properties` and a local release keystore under
   `keystore/`. The build throws if `keystore.properties` is missing rather than silently using the
   debug key.
6. The application id stays `org.futo.inputmethod.latin.harf`. FUTO's own nightly already
   owns `org.futo.inputmethod.latin.unstable`, so using `.unstable` would refuse to install.

## 2. File-by-file

Paths are relative to the repo root.

### Build and identity

| File | Change | Why |
|---|---|---|
| `build.gradle` | `applicationIdSuffix ".harf"` (was `.unstable`) | install beside official FUTO stable and nightly |
| `build.gradle` | release signing throws `GradleException` when `keystore.properties` is absent | never ship a debug-signed release |
| `java/unstable/res/values/strings-appname.xml` | app/spell-checker names renamed to Harf Keyboard | identify it in the app drawer |
| `.gitignore` | adds `keystore/`, `*.jks`, `.kotlin/` | never commit the signing key or build caches |
| `keystore.properties` | untracked local signing config pointing at `keystore/*.jks` | release signing |
| `.github/workflows/release.yml` | builds a signed `assembleUnstableRelease` APK on a `v*` tag and publishes it as a GitHub release; signing comes only from repository secrets | automatic releases without the PC |
| `java/src/.../credits/ThirdPartyList.kt`, `License.kt` | adds a "FUTO Swipe" entry ("Swipe typing powered by FUTO Swipe") at the top of Credits, showing the full FUTO Model Weights License 1.0 read from `java/assets/futo-swipe/LICENSE.md` | the swipe weights' license requires a visible notice to end users before the app is shared; keep it if you touch Credits |

### Changed in 0.37-urdu9

| File | Change | Why |
|---|---|---|
| `latin/xlm/UserRomanSpellings.kt`, `utils/RomanAccents.kt` | accented words in the user's dictionary are used for voice | they were skipped |
| `utils/VoiceLanguageRouter.kt`, `VoiceInputAction.kt`, `VoiceInput.kt` | an Urdu keyboard decides the script; the setting is for other keyboards | the setting overrode the keyboard |
| `utils/SpacebarModes.kt`, `Settings.java`, `SettingsValues.java`, `Typing.kt` | space swipe can't switch language; stored choice moves to hold | hold already does it |
| `MainKeyboardView.java`, theme files | space bar arrows removed | |
| `PredictiveText.kt`, `SettingsNavigator.kt` | new `harfYourWords` and `harfAdvanced` pages | the page had 18 rows |
| `utils/TapMap.kt`, `TapLearner.kt`, `TapMapDialog.kt` | spread per key, shadow score, drawn as blobs | a single average hid the scatter |
| `LanguageModel.kt`, `LanguageModelFacilitator.kt` | tap positions are moved by the map before autocorrect sees them, once it has proved better | no model retraining |
| `utils/SpokenCommands.kt`, `VoiceInputAction.kt`, `VoiceInput.kt` | "new line", "comma" and the like, off by default | written here; idea seen in ImpTrax Urdu Dictator's readme |
| `PointerTracker.java`, `InputLogic.java`, `UndoRedoActions.kt` | landing point for slid taps; learned words are held until they stay | the crossover point was recorded; deleted words were counted |

### Added in 0.37-urdu8

| File | Change | Why |
|---|---|---|
| `native/tinyasr/`, `native/tinyasr_jni/`, `native/jni/CMakeLists.txt` | tinyasr (Apache 2.0, pinned copy) built by cargo into `libharf_tinyasr.so` | voice typing that writes while you speak. Building needs Rust with the four Android targets |
| `tools/fetch-tinyasr.sh`, `build.gradle` (`noCompress 'pack'`) | the Urdu/Hindi and English packs and Silero VAD, fetched at a pinned revision with checksums | run before building; without them the app builds and uses Whisper |
| `voiceinput-shared/.../LiveRecognizer.kt`, `AudioRecognizer.kt`, `RecognizerView.kt` | audio goes to a live recogniser as it is recorded; Whisper is not loaded then | |
| `latin/tinyasr/`, `latin/utils/TinyAsrPacks.kt`, `TinyAsrTranscript.kt`, `uix/actions/VoiceInputAction.kt` | the pack follows the keyboard language; Roman Urdu goes through the same converter while speaking | |
| `uix/settings/pages/LiveVoice.kt`, `VoiceInput.kt`, `VoiceInputSettingKeys.kt` | engine setting; other languages are downloaded in the browser and added from the file | no `INTERNET` permission |

### Added in 0.37-urdu7

| File | Change | Why |
|---|---|---|
| `latin/utils/TimeWords.kt`, `DateWords.kt`, `LastWords.kt` | time and date phrases | words that are also English count only inside a phrase |
| `assets/layouts/Harf/*`, `LanguageModel.cpp`, `char_utils.h`, `RomanAccents.kt` | ŕ ṭ ḍ ń on long-press; folded to r t d n for typing; the model takes them as their own tokens | accented Roman Urdu |
| `latin/utils/UndoneCorrections.kt`, `latin/AutocorrectUndos.kt` | a correction undone three times is only offered | |
| `latin/utils/TapMap.kt`, `latin/TapLearner.kt`, `TapMapDialog.kt` | per-key tap offsets, scored but not applied | to be judged before typing changes; nothing from private fields |
| `tools/make-keyboard-text-py/locales/DEFAULT.json` | settings in Enter's long-press | |
| `ModelPaths.kt`, `GgufCheck.kt`, `ImportResourceActivity.kt` | a model is checked before it replaces one | a cut-off file crashed every key |
| `AndroidManifest.xml`, `res/xml/harf_data_extraction.xml` | no Android backup or device transfer | typed words stay on the phone |

### Added in 0.37-urdu6

| File | Change | Why |
|---|---|---|
| `latin/utils/DateWords.kt`, `TimeWords.kt`, `LastWords.kt`, `engine/general/GeneralIME.kt`, `InputLogic.java` | more date words, times, and suggestions that stay after the space | the last word is read from the text, so it survives the space |
| `latin/utils/Emails.kt`, `DictionaryFacilitatorImpl.java` | emails learned in any field and offered anywhere | never in password or incognito fields |
| `keyboard/LanguagePopup.kt`, `PointerTracker.java`, `latin/utils/LanguageList.kt` | hold space, slide, release to change language | only when the space bar swipe moves the cursor; otherwise the old dialog |
| `latin/utils/LanguageToggle.kt`, `latin/Subtypes.kt`, `uix/settings/pages/Languages.kt` | languages turned off are kept in `harf_off_subtypes` | everything that lists languages reads `subtypes`, so it needs no change |
| `DictionaryFacilitatorImpl.java` `updateDictionaryGroupWeights` | setting that marks other languages down by 0.9 | the keyboard in use wins close calls |
| `voiceinput-shared/.../MultiModelRunner.kt` | a punctuated Urdu hint in the prompt, after the glossary | the model leaves marks out without one; a long glossary is cut from its start |
| `uix/theme/presets/Snowfall.kt`, `HarfAdaptive.kt`, `keyboard/KeyboardView.java` | Snowfall Adaptive, whiter light theme, bottom row clip | |

### Added in 0.37-urdu5

| File | Change | Why |
|---|---|---|
| `native/jni/src/ggml/ggml-quants.c` | the NEON `ggml_vec_dot_q4_0_q8_0`, `q4_1_q8_1`, `q5_0_q8_0`, `q5_1_q8_1` and `q8_0_q8_0` handle an odd number of 32-value blocks | they read one block past the row; the Urdu model (feed-forward 1376 = 43 blocks) produced nonsense on every phone. x86 was unaffected, so only an ARM test shows it |

### Added in 0.37-urdu4

| File | Change | Why |
|---|---|---|
| `latin/utils/QuickMath.kt`, `DateWords.kt`, `InputLogic.java`, `ActionBar.kt` | maths answers and dates on the strip; emoji picks keep the strip until a new word | typing features |
| `latin/uix/StripAnimatedText.kt`, `latin/utils/LetterMorph.kt` | letters shared by the old and new suggestion glide to their places; joined scripts and emoji fade whole | Samsung-like strip, behind a switch |
| `latin/utils/EmojiLearning.kt`, `EmojiEdits.kt`, `uix/settings/pages/HarfEmojiWords.kt` | editable word-to-emoji list, learning from picks | never learns in password or incognito fields |
| `latin/ContactNames.kt`, `ContactsBinaryDictionary.java`, `java/AndroidManifest.xml` | contact names, off by default, `READ_CONTACTS` | one gate, `ContactNames.isAllowed`, guards every read |
| `assets/layouts/Harf/harf_gboard_*`, `harf_samsung_*`, `uix/settings/pages/HarfLayoutStyle.kt`, `theme/presets/HarfAdaptive.kt` | two more keyboard styles (own icons and colours) and the default theme. New layout options: `harfNumbers`, `baseFirstInMoreKeys`, `moreKeyMode: LettersAndActions`. With the number row on, the letters drop their digits (Q shows `%`) | |
| `latin/utils/VoiceLanguageRouter.kt`, `voiceinput-shared/.../MultiModelRunner.kt` (`LanguageRouting`), `tools/fetch-lang-detector.sh` | with English and Urdu on one keyboard, a Whisper tiny detector plus the built-in English model's confidence picks the voice model per recording | the two thresholds were measured with exactly these model files; run the fetch script before building |
| `native/jni/org_futo_voiceinput_WhisperGGML.cpp`, `src/ggml/whisper.{h,cpp}` | `detectLanguagesNative`, `getConfidenceNative`; frees the audio buffer after each dictation | |
| `updates/` | FUTO's update check removed; the button opens harf's releases page | harf has no `INTERNET` permission |
| `.github/workflows/emulator.yml`, `tools/emulator-test/` | on push to `claude/harf-emulator`: unit tests, debug APK and typing checks with screenshots on a virtual phone | testing without a device |
| `.github/workflows/upstream-release-check.yml` (on `master`) | monthly check for a newer stable FUTO release, opens an issue | see "When to pull" |

The harf bottom row is now `123` 10%, emoji 10%, `,` 10%, space 45%, `.` 10%, enter 15%.

### Layouts (`java/assets/layouts`, vendored)

| File | Purpose |
|---|---|
| `Harf/harf_qwerty.yaml` | en, en_US, en_GB, ur_Latn. No number row. Digits on row 1, symbols on rows 2-3 as `moreKeys` hints. Bottom row `123 , space . ->`. |
| `Harf/harf_urdu.yaml` | Urdu phonetic (Pak Urdu mapping). Four letter rows are intentional: three would drop 10 mappings. Bottom row `123 ، space ۔ ->`. |
| `Harf/harf_123.yaml` / `_ur.yaml` | 9-column symbol grid with the digit numpad on the right. Urdu variant uses `؟` `،` `۔`. |
| `Harf/harf_symbols.yaml` / `_ur.yaml` | 10-column secondary symbol page. |
| `mapping.yaml` | `harf_qwerty` first under `en_GB`, `en_IN`, `en_US`; `harf_urdu` first under `ur`; new `ur_Latn` key pointing at `harf_qwerty` |
| `.gitmodules` | the layouts and futo-swipe submodule entries are removed |

Flick mapping on the period key: **tap** commits `.` / `۔`, **drag left** commits `!`,
**drag right** commits `?` / `؟`, **hold still** opens the punctuation tray.

`layoutSetOverrides` in both main layouts point `number`, `symbols` and `symbolsShifted` at the
`harf_*` pages, so no other language is affected by the new symbol grids.

### Touch and cursor

| File | Change |
|---|---|
| `java/src/org/futo/inputmethod/v2keyboard/FlickKey.kt` | stops forcing `moreKeys = emptyList()` and `longPressEnabled = false`, so a flick key can also own a popup tray |
| `java/src/org/futo/inputmethod/keyboard/PointerTracker.java` | flick keys no longer arm glide detection; long-press timer is cancelled once a flick direction resolves; flick commit is skipped while a `moreKeys` panel is open; dismissing a panel clears `mIsFlickingKey`; the delete-drag branch no longer flips steps for `mIsRTL`; `stopGlideForPopup()` runs when a popup opens and when it is dismissed, killing glide typing for that touch without disabling the release commit |
| `java/src/org/futo/inputmethod/keyboard/MoreKeysDetector.java` | popup never cancels while held: `detectHitKey` uses `Float.MAX_VALUE` instead of slide allowance so the nearest popup key is always selected |
| `java/src/org/futo/inputmethod/keyboard/MoreKeysKeyboardView.java` | removed `sideAllowance` / `extraAllowance` and mid-drag popup cancellation so releasing always commits the nearest popup key |
| `java/src/org/futo/inputmethod/keyboard/MoreKeysKeyboard.java` | popups with a single QuickAction (`a`/`z`/`x`/`c`/`v`/`y`) place that action alone in the single slot left of the resting key (`col -1`, bottom row) and put the default hint (`col 0`) plus all other entries to the right (wrapping above `col 0..rightCols-1` if multi-row), making hold-and-slide-left consistent across all 6 keys |
| `java/src/org/futo/inputmethod/latin/inputlogic/InputLogic.java` | new `isCursorContextRtl()`: scans up to 32 chars past spaces/punctuation/digits for the nearest strong LTR/RTL char (before, then after, then locale). First tap strictly inside another word parks the cursor at word end and refreshes suggestions; tapping again when the cursor is already on/inside that word honors the exact tap offset (`shouldSnapTapToWordEnd`); IME-driven moves are excluded via `mCursorMoveInFlight`. `moveCursorForDeleteDrag()` (called from `GeneralIME.onMoveDeletePointer`) maps a physical left/right delete-key drag to logical previous/next text, so swipe-left selects the word before the cursor in RTL as it does in LTR. Separator commit keeps an already-available autocorrection when a pending query times out. |
| `java/assets/spacing-and-punctuations/default.xml`, `ur.xml`, `SpacingAndPunctuations.kt` | cleared `symbols_optionally_preceded_by_space` so `:` and `;` swap/auto-space identically to `.` even after swiped/suggested words; added closing punctuation (`…`, `”`, `»`, `›`) and dashes (`—`, `–`), added `ur.xml` for Urdu punctuation (`۔`, `،`, `؟`, `؛`) and Urdu sentence separator (`۔`), and script-qualified `ParsedData.buildCandidateList` so `ur_Latn` never inherits `ur.xml` |

### Prediction and UI

| File | Change |
|---|---|
| `java/src/org/futo/inputmethod/latin/utils/Dictionaries.kt` | a script-qualified locale searches `main_<language>_<script>`, never `main_<language>` |
| `java/src/org/futo/inputmethod/latin/Suggest.java` | single-character words (`hasMoreThanOneCharacter` counting base code points with combining marks attached) are never autocorrected |
| `java/src/org/futo/inputmethod/latin/AudioAndHapticFeedbackManager.java` | resolves `AudioManager`/`Vibrator` from `applicationContext` (stable across fold display switches), retries lazily if `AudioManager` was null, re-evaluates `mSoundOn` on init/recovery, and guards null `mSettingsValues` in haptic feedback |
| `java/src/org/futo/inputmethod/latin/settings/Settings.java` | `readKeypressSoundVolume()` treats `<= 0.0f` as system default (healing previously persisted `0.0f` silent prefs), and `loadSettings()` notifies `AudioAndHapticFeedbackManager.onSettingsChanged()` directly |
| `java/src/org/futo/inputmethod/latin/uix/settings/pages/Typing.kt`, `AndroidTextInput.kt` | `keySoundVolumeSetting` defaults to `-1.0f` instead of `0.0f` (preventing Typing Settings from silently persisting muted `0.0f` volume while displaying "Default"); `ResizeScreen` uses a single `AndroidTextInput(..., autoshow = true)` session instead of a duplicate hidden Compose `TextInputSession`, and `AndroidTextInput` posts/retries `showSoftInput` and hides the IME on dispose (fixes keyboard closing and losing resize bars on open and leaving IME open on back, #4) |
| `java/res/values-sw600dp/config-per-form-factor.xml`, `values-sw768dp/config-per-form-factor.xml` | `config_default_sound_enabled` set to `false` to match smaller form factors, so folding/unfolding across `sw600dp` never flips sound on or off |
| `java/src/org/futo/inputmethod/latin/uix/UixManager.kt` | `editorHasText` and `hasTextSelection` derived from editor contents (`LatinIME` selection callbacks, `GeneralIME`/`RichInputConnection`, and `onInputViewStarted()`/`onInputConnectionOverridden()`); `onEnterPressed()` opens tools after newline (auto-collapsing on the next typed key); removed persisted `ActionBarExpanded` and double-height sizing (also simplified in `KeyboardSizingCalculator.kt` and `DevSettings.kt`); inline autofill filters out uninflated/null views, resets hidden state on fresh responses, and treats `null`/non-text `InputLogic.updateUiInputState` replies as unknown instead of hiding chips (#3); `GeneralIME.onEventInternal` skips `RichInputConnection.hasText()` Binder IPC on pure insertions and non-content events while still checking delete/Enter/key-events |
| `java/src/org/futo/inputmethod/latin/LatinIMELegacy.java` | removed the old `onEditorTextTyped()` per-key hook; passes `editorInfo` to `onInputViewStarted()` |
| `java/src/org/futo/inputmethod/latin/uix/ActionBar.kt` | one merged 40dp strip with two animated modes (`Tools` and `Suggestions`, 180 ms slide/fade, snapping on new `editorSession`): shows tools when editor is empty, text is selected, Enter was just pressed (which never hides clips or autofill chips), suggestions are empty (200 ms anti-flicker settle), or toggled; left `>` toggle stays pinned and dims when no suggestions/QuickClip can be toggled; right pinned actions stay fixed; `MoreActionsAction` (`...`) moved to the tail of the scrollable `ActionItems` row as a flat icon with `canScrollBackward`/`canScrollForward` edge fades; suggestion items themselves use stock FUTO instant rendering (with `AutoFitText` fixed for `0×0` NaN guard, `Offset.Zero` pivot, `LocalLayoutDirection`, and cached `TextLayoutResult`). With autofill chips showing, the toggle flips between them and the tools. No popup/double-height row. |
| `java/src/org/futo/inputmethod/latin/uix/QuickClip.kt`, `ClipboardHistoryAction.kt`, `ScreenshotHelper.kt` | keeps up to 4 copies from the last 3 minutes; the strip shows the newest one (two lines) plus `+N` for the older ones, using `ClipboardHistoryManager` + `primaryClip`; surfaces recent screenshots with thumbnail preview via `ClipboardProvider` and polls on keyboard open; `ScreenshotHelper` filters `IS_PENDING = 0`/`SIZE > 0`, seeds baseline with a 3-minute lookback, serializes scans with a `Mutex`, and only advances `lastSeenId` on save; `addImageEntry` writes unique temp files under `clipboardDir` and mutates `clipboardHistory` on `Dispatchers.Main`; tapping a pill removes only that clip and appends a trailing space unless the text already ends with whitespace |
| `java/src/org/futo/inputmethod/latin/utils/UrduTransliteration.kt` | Urdu script to Roman Urdu for voice output when `ur_Latn` is active: strips diacritics and normalizes Arabic look-alikes (`ي→ی`, `ك→ک`, `ة→ہ`) before frequent-word overrides and aspirated digraphs, and maps Urdu punctuation/digits (`، ؛ ؟ ۔ ۰-۹`) to ASCII |
| `java/src/org/futo/inputmethod/latin/uix/actions/VoiceInputAction.kt` | for `ur_Latn`, partial voice results go through `UrduTransliteration.toRoman` and the final result through `UrduRomanConverter` (the Urdu model's converter, falling back to the table), before `ModelOutputSanitizer.sanitize()` (so auto-cap/spacing apply); announces the sanitized text |
| `native/jni/org_futo_voiceinput_WhisperGGML.cpp` | when Urdu is an allowed voice language, `audio_ctx` is `max(768, frames + 256)` (capped at 1500) instead of `max(160, frames + 32)`, so Urdu models without ACFT training don't loop on short clips |
| `java/src/org/futo/inputmethod/latin/xlm/UrduRomanConverter.kt`, `utils/UrduRomanText.kt` | loads the model chosen for `ur` only if it has `opt_ur_to_latn_convert_v1`, closes it after 60 s without dictation, converts one clause (at most 20 words) at a time, and rejects answers whose word count doesn't fit the input |
| `utils/RomanUrduSpelling.kt`, `xlm/UserRomanSpellings.kt` | respells final Roman Urdu voice output from the user's imported `ur_Latn` dictionary; the dictionary is only ever read on the device |
| `uix/VoiceInputSettingKeys.kt`, `settings/pages/VoiceInput.kt` | `URDU_VOICE_SCRIPT`: follow keyboard (default), Urdu, or Roman Urdu |
| `EmojiSuggester.kt`, `utils/EmojiWords.kt`, `res/raw/harf_emoji_words.txt`, `EmojiDictionary.kt` | up to three emojis in the right-hand box (`EmojiSuggestionBox` in `ActionBar.kt`), from the typed or predicted word; picks are counted and come first |
| `java/unstable/res` launcher icon | ح from Amiri (OFL), light and `values-night` colors, monochrome layer |
| `native/jni/org_futo_inputmethod_latin_xlm_LanguageModel.cpp` | `convertUrduToRomanNative`: greedy decode of `<s> <XUR> urdu▁ <XRO>` until `</s>`, with control and `<X..>`/`<CHAR_..>` tokens banned; the partial word is read per code point, and `CharToToken` maps a-z plus any `<CHAR_x>` token the model has for a non-ASCII key (`opt_ur_arab_char_tokens_v1`), with long-press forms folded to their base key (`آ→ا`, `ؤ→و`, `ۂ ۃ ة→ہ`, `ۓ→ے`) as in training |
| `java/src/org/futo/inputmethod/latin/DictionaryFacilitatorImpl.java` | `updateDictionaryGroupWeights()`: a `ur_Latn` group that is not the most probable language gets the typing weight (0.8) for swipe instead of 0.3, so Roman Urdu can win swipes when English shares the layout |
| `java/src/org/futo/inputmethod/latin/xlm/LanguageModelFacilitator.kt` | the non-QWERTY gate also accepts an all-Urdu-script layout when the primary locale is `ur` |
| `native/jni/src/ggml/LanguageModel.cpp` | the load-failure paths no longer free the model and context before `delete adapter` (the destructor already does; it was a double free) |
| `java/src/org/futo/inputmethod/latin/uix/BasicThemeProvider.kt` | `KeyHintsSetting` default `true` (was `false`): the SwiftKey layouts keep digits and symbols as `moreKeys`, and `LayoutEngine` only draws them as hints when this is on |
| `java/src/org/futo/inputmethod/latin/personalization/TypingStyleLearner.kt` | offline in-memory multi-format parser for WhatsApp, Telegram, Discord, SwiftKey, and plain text; strips PII/names, breaks bigrams across dropped tokens, feeds unigrams + bigrams directly into `UserHistoryDictionary` |
| `java/src/org/futo/inputmethod/latin/uix/settings/pages/LearnTypingStyle.kt`, `TypingStyleLearner.kt` | guided 4-step `Import chat` popup wizard (no default language, per-app export instructions inside Step 2, sender filter, explicit `Import into <Language>` confirmation gate) plus metadata-only pre-import snapshot history (last 5) with one-tap `Undo` / `Restore` |
| `java/src/org/futo/inputmethod/latin/ExpandableBinaryDictionary.java` | `batchUpdateEntriesForWords` executor-serialized single-lock batch writer (waits for reload, periodic GC + flush) plus write-locked `snapshotToDirectory` / `restoreFromDirectory` for exact import rollback |
| `java/src/org/futo/inputmethod/latin/uix/actions/IncognitoAction.kt` | manual `IncognitoMode` state + toolbar toggle; pauses `SettingsValues.isPersonalizationEnabled()`, `LanguageModelFacilitator.addToHistory()`, `ClipboardHistoryManager` clip/screenshot capture, `QuickClip`, and `EmojiTracker.useEmoji()`, with active indicator badge in `ActionBar.kt` |
| `java/src/org/futo/inputmethod/latin/uix/actions/emoji/KaomojiAndSymbols.kt`, `EmojiTracker.kt`, `EmojiAction.kt` | offline searchable Kaomoji and curated Symbols grids plus inline `★ Favorites` directly above `Recent` in the main scrolling Emoji grid (DataStore-persisted across Emoji, ASCII emoji, Kaomoji, and Symbols; long-press to pin/unpin, star button in skin-tone popup, `Reorder` / `Done` touch-drag mode via `ItemTouchHelper` with zero conflict with long-press remove) |

### Dictionaries

| File | What |
|---|---|
| `dictionaries/ur_wordlist.combined.gz` | 67k words, Leipzig Corpora (CC BY 4.0). Source for the asset below. |
| `java/res/raw/main_ur.dict` | compiled Urdu dictionary, loaded as "Built-in Dictionary" for `ur` |
| `dictionaries/ATTRIBUTION.md` | licences and provenance. **Do not drop this.** |
| `tools/build-urdu-dict/build_ur_dict.py` | rebuilds the combined wordlist from Leipzig corpora |
| `tools/build-urdu-dict/build_roman_ur_dict.py` | builds a Roman Urdu wordlist from a SwiftKey `sync_words.json` export |
| `tools/build-urdu-dict/prune_personal_roman.py` | filters that export down to Roman Urdu spellings only (drops words present in `dictionaries/en_wordlist.combined.gz`), producing the importable personal dictionary |
| `tools/build-urdu-dict/build_roman_ur_bigram_dict.py` | builds a frequency-weighted unigram+bigram Roman Urdu dictionary from private WhatsApp chat exports (strips names/PII, thresholds on raw occurrences, breaks bigrams across dropped tokens) |

Roman Urdu is deliberately **not** bundled: it comes from one person's typing history. It is
imported on the device once (see §5) so it survives app updates without shipping in the APK.

### Native assets

`java/assets/futo-swipe` contains the real `.pte` models. Upstream stores them via Git LFS; a plain
clone gives 132-byte pointer files and swipe typing silently dies. If you ever re-clone, either
install `git-lfs` or re-download them from `https://huggingface.co/futo-org/futo-swipe`.

## 3. Updating from upstream

### When to pull

- Pull each FUTO stable release as its own harf build, with no new harf features in it.
- Pull early only for a crash, a security or privacy problem, or a bug the owner is hitting.
- Leave unreleased upstream commits alone.

A monthly job on `master` (`upstream-release-check.yml`) opens an issue when there is a stable
release harf doesn't include. harf is on upstream `0e47cdaf` (2026-12-13, past 0.1.30).

### How

Use `tools/sync-upstream.sh`. It is deliberately semi-automatic: it fetches upstream, shows you
what upstream changed in the files this fork touches, and only then merges. It will not paper over
a conflict.

```bash
tools/sync-upstream.sh            # fetch + report + merge into a branch
tools/sync-upstream.sh --build    # ... then run the release build
```

Expected conflict points, in order of likelihood:

1. `java/assets/layouts/**` — upstream edits the vendored layout set. Take upstream's version of
   every path except `Harf/**` and `mapping.yaml`, then re-apply the `mapping.yaml`
   insertions (see §2) and keep every `Harf/*.yaml` file.
2. `PointerTracker.java` — the flick branch and the delete branch. Re-apply the five edits listed
   in §2 by hand if the surrounding code moved.
3. `ActionBar.kt` — the content branch of `ActionBar()`. Re-apply the `editorHasText` branch and the
   animation wrapper.
4. `build.gradle` — the `unstable` flavor's `applicationIdSuffix` and the release-signing guard.

After any merge, run the checklist in §6 before shipping.

## 4. Building

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk
export ANDROID_HOME=$HOME/Android/Sdk
VERSION_CODE=1005 VERSION_NAME=harf-0.5 ./gradlew assembleUnstableRelease
```

- JDK 21 is required. Gradle 8.14.3 does not run on JDK 25 (Android Studio's bundled JBR).
- NDK `28.2.13676358`, CMake `3.22.1`, platform 35. All present in a stock SDK install.
- The repo is a shallow clone, so `git describe` fails and `VERSION_CODE` / `VERSION_NAME` must be
  set explicitly, otherwise the build falls back to version code `-1`.
- Output: `build/outputs/apk/unstable/release/*-unstable-release.apk`.

### Releases on GitHub

There is **no `release` branch** on `origin`. Releases are GitHub Releases created from version
tags, each containing the signed `harf-X.Y.apk` and its `.sha256`. See existing ones with
`gh release list -R anz3e/harf` and tags with `git fetch --tags && git tag -l 'v*'`.

`.github/workflows/release.yml` publishes a release when a tag like `v0.36` is pushed (or by hand
from the Actions tab). It needs four repository secrets: `HARF_KEYSTORE_BASE64` (the keystore from
`keystore/`, encoded with `base64 -w0`), `HARF_KEYSTORE_PASSWORD`, `HARF_KEY_ALIAS` and
`HARF_KEY_PASSWORD`. Without them the job stops; it never falls back to the debug key.

To cut a release:

1. Update `CHANGELOG.md` with a `## [X.Y] - YYYY-MM-DD` section covering everything since the last
   tag, commit it, and push `master`.
2. Create and push the tag on that commit:
   ```bash
   git tag vX.Y && git push origin vX.Y
   ```
3. The pushed tag starts the **Release APK** workflow, which builds and signs the APK, creates the
   GitHub release, and uploads the APK. Check it with
   `gh run list -R anz3e/harf --limit 5` (or `gh run watch <id>`).

- Version name is `harf-X.Y`; version code is `1000 + X*1000 + Y` (so `v0.36` is `1036`). Android
  refuses to install over a higher version code, so pass `version_code` on a manual run if a local
  build used a higher one.
- Release notes come from the matching `## [X.Y]` section of `CHANGELOG.md`, so the changelog must
  be pushed in the tagged commit before publishing.
- The job fails if the APK requests `INTERNET` and prints the signing certificate for checking.

## 5. One-time device setup

1. Install the APK. It installs beside the official FUTO builds.
2. Languages & Models → Add language → search "Urdu" → **Harf Urdu**. Repeat for "Urdu (Latin)"
   → **Harf QWERTY**.
3. Import the personal Roman Urdu dictionary (not bundled): Languages & Models → scroll to
   *Other options* → **Import resource file** → pick the `.dict` file sent to the phone.
4. Long-press the spacebar to switch languages.

## 6. Verification checklist

Run this on the emulator or the phone after any rebuild or upstream merge.

- [ ] `VERSION_CODE=1000 VERSION_NAME=harf-test ./gradlew testUnstableDebugUnitTest` passes green (also runs automatically in `.github/workflows/unit-tests.yml`).
- [ ] `assembleUnstableRelease` builds green.
- [ ] Keyboard opens with the Harf QWERTY layout; no "VIEW LAYOUT ERROR DETAILS" panel.
- [ ] Q row shows digits as hints; A row shows `@ # & * - + = ( )`; Z row shows `_ $ " ' : ; /`.
- [ ] `123` opens the 9-column grid with the numpad on the right.
- [ ] `{&=` opens the symbol page; its `123` key returns.
- [ ] `.` tap → `.`, drag left → `!`, drag right → `?`, hold → punctuation tray.
- [ ] Typing "hello" then dragging right on `.` gives `hello?" with no stray space.
- [ ] Urdu: `۔` drag left → `!`, drag right → `؟`.
- [ ] Urdu suggestions appear for `سلا` and an emoji appears beside them.
- [ ] Spacebar drag moves the cursor the same way as the finger, in English text **and** in Urdu
      text, with either subtype active.
- [ ] Backspace drag left selects and deletes the word before the cursor, in both scripts (including RTL Urdu).
- [ ] Empty field shows the tool row; typing replaces it with suggestions.
- [ ] Tapping inside a word in the editor puts the cursor at the end of that word (typing then appends to the word).
- [ ] Enter long-press shows the emoji action.
- [ ] No `INTERNET` permission in the built APK.
- [ ] With the Urdu model (`harf_ur_v1.gguf`) set for Urdu: typing on Harf Urdu shows model corrections for a misspelt word (for example `کیسء`), and Roman Urdu typing still works.
- [ ] With English and Urdu (Latin) on one layout, swiping a Roman Urdu word from your dictionary (for example `kya`) offers it, and English swipes still work.
- [ ] Voice input with Urdu (Latin) active comes out as Roman Urdu, and with no Urdu model set it still uses the word table.
- [ ] A short Urdu voice clip (under 5 s) with an imported Urdu-tuned model comes out once, not repeated.

## 7. Parked work and notes for the next agent

### Suggestion strip animation (parked on `experiment/suggestion-strip-animation`)

**Rule for future attempts:** do all suggestion-strip animation work on a separate branch (starting
from `experiment/suggestion-strip-animation` or a fresh branch) and **never merge to `master` until
verified side-by-side on device against Samsung Keyboard.** `master` stays on stock FUTO instant
suggestion strip rendering.

**What we learned from 60fps frame-by-frame analysis of Samsung One UI Keyboard:**
- Samsung does **not** roll words vertically or fade whole words in/out from blank.
- Samsung combines two things:
  1. **Active-burst delay (~80–120ms)** while typing fast so the strip only updates 1–2 times per
     word instead of churning on every keystroke.
  2. **Per-character LCS glyph-level horizontal glide (~140ms):** shared characters anywhere in the
     word (e.g., `i, n, g` in `doing` → `feeling`, or `s, m, l` in `small` → `smoothly`) stay 100%
     solid and **physically slide horizontally (`oldX → newX`)** into their new positions; removed
     characters fade out fast (`0..55%`) in place while added characters fade in (`25..100%`) at
     their final positions.

**History of failed attempts (all removed from `master`; v0.28–v0.32 preserved on
`experiment/suggestion-strip-animation`):**
1. **v0.5 / v0.8 / v0.9:** per-keystroke bounce, whole-strip horizontal slide, and `clipRect`
   suffix slide — either too noisy, jarring row slide, or didn't visibly animate.
2. **v0.28 / v0.29 (`Prefix Ink-Fill + Per-Slot Micro-Roll`):** `alpha 0→1` blanked slots mid-word
   during fast typing and caused a `coerceIn` crash on Space; raising alpha floor to `0.55` still
   felt blinky because suggestions churn faster than the animation.
3. **v0.31 (`Per-codepoint SpanStyle letter-wave cross-dissolve`):** overlapping two independently
   centered `AutoFitText` strings caused gaps (`c all`, `cl  ub`, `"samsu "`), muddy double-vision
   (`k"c"`, `tclose`, `sSamsung`), broke Urdu cursive shaping/ZWJ emojis, and busted `TextMeasurer`
   caches.
4. **v0.32 (`Draw-phase cadence-gated whole-word crossfade + sticky slots + 80ms debounce`):**
   preserved on branch `experiment/suggestion-strip-animation`. Still visually far from Samsung's
   per-glyph horizontal glide feel; ripped out cleanly on `master` in v0.33.

**If revisited on a branch:** must actually implement true per-glyph horizontal position
interpolation (measured glyph x-offsets + LCS matching) for LTR/non-shaping scripts (with an
intact-word fallback for Urdu/Arabic cursive ligatures and ZWJ emojis), paired with stable slot
selection, and verify on-device at 60fps before merging.

### Keyboard launches one navbar height too high, then drops into place on first tap (unfixed)

Symptom (on a Galaxy Z Fold8): sometimes the keyboard appears one navigation-bar height above the
bottom, leaving a strip under it, and the first tap makes it "pop" down into the right place.
Upstream bug: none of the files in this path were touched by the fork.

Cause, as far as the code shows:

- FUTO draws edge-to-edge behind the navbar on purpose. `UixManager.kt` puts
  `Spacer(Modifier.height(navBarHeight()))` at the bottom of the keyboard (`:1368`, also `:1209`)
  with `navBarHeight()` reading `WindowInsets.systemBars.bottom` (`UixManager.kt:178-184`).
- Edge-to-edge is switched on inside `updateNavigationBarVisibility()`
  (`LatinIME.kt:261-268`, `WindowCompat.setDecorFitsSystemWindows(window, false)`), which is
  called from `onWindowShown`, the settings/theme collectors, `onSizeUpdated`, `invalidateKeyboard`
  and `onConfigurationChanged`. Nothing guarantees it ran before the first layout.
- The keyboard height comes from `context.resources.displayMetrics` in
  `KeyboardSizingCalculator.calculate()` (`:436-438`) and `ResourceUtils.getDefaultKeyboardHeight`,
  while the navbar padding comes from Compose window insets and the window position from
  `onComputeInsets` (`LatinIME.kt:721+`) using the Compose view's height. Two geometry sources.
- Upstream already works around flaky insets with a 250 ms retry in `onCreateInputView`
  (`LatinIME.kt:545-553`), but `onSizeMaybeUpdated()` asks `sizingCalculator.didMaybeChange()`
  (`KeyboardSizingCalculator.kt:417-422`), which only returns true when the **width** changed.
  A navbar-sized error changes height only, so the retry does nothing and the bad layout sticks.
- The next window-insets dispatch (for example a tap that opens a key preview or popup window)
  fires the decor view's insets listener at `LatinIME.kt:548`, which calls `onSizeUpdated()`;
  now the window is edge-to-edge, the size recomputes, `invalidateKeyboard()` runs and the
  keyboard jumps into place. That is the "pop".

Why other keyboards do not hit this: classic IMEs (stock AOSP, older SwiftKey) never draw under
the navbar; the window manager places the IME window above it and they only call
`setNavigationBarColor()`. Newer edge-to-edge IMEs (Gboard, Samsung Keyboard) set the
window flags once at window/view creation, before the first layout, and derive both the keyboard
height and the bottom padding from the same live window insets/window metrics.

Fix plan when revisited (not built):

1. Enable edge-to-edge once at window/input-view creation, not from `onWindowShown` or settings
   collectors.
2. Make the delayed recheck compare height and insets too, or just call `onSizeUpdated()`
   unconditionally.
3. Compute the keyboard height from `windowManager.currentWindowMetrics` (the way
   `ResourceUtils.getDefaultKeyboardWidth` already does at `ResourceUtils.java:189-196`) instead
   of `resources.displayMetrics`.

### Other parked items

- **3D spacebar slide** (SwiftKey style): would be a scale/elevation/shadow animation on the
  space key while `PointerTracker.mIsSlidingCursor` is true, drawn in `MainKeyboardView`; the
  touch hitbox must not move. Parked.
- **Shift-key drag for selection**: shift + spacebar drag already selects
  (`GeneralIME.onMovePointer` sets `select` from the shift state). Dragging the shift key itself
  is not wired. Parked.
- **Urdu transformer LM**: none exists publicly for FUTO's KeyboardLM format (as of 2026-12).
  General Urdu GGUF LLMs are not compatible (need `keyboardlm.*` metadata, 15008-token
  SentencePiece with 300 reserved ids, ~36M Llama). Community pipelines exist
  (`itzune/futo-basque`, `danmaxis/futo-portuguese`, `baltoche/futo-keyboard-lm-fr`,
  `dschoerk/futo-german-transformer`); training needs a CUDA GPU, this machine has none.
- **Long-press popup turning into swipe typing**: fixed in v0.13 with `PointerTracker.stopGlideForPopup()`
  on popup open (`onLongPressed`) and dismissal (`dismissMoreKeysPanel`). It clears
  `mIsDetectingGesture`, cancels an in-flight batch input, and resets the arbiter, while leaving
  `mIsTrackingForActionDisabled` alone so a long press still always enters a character.

### Parked after the 2026-12 feedback round (discuss before building)

These were deliberately deferred by the owner. Do not start them until they are discussed again.

- **Bottom-row spacebar geometry can send `n` instead of space** (re-parked 2026-12 after
  discussion; do not change geometry yet). In `Harf/harf_qwerty.yaml`, the bottom row is
  `123` 15%, `,` 10%, space 50%, `.` 10%, enter 15%, so space spans x 25%-75%. Row 3 has shift 15%
  then seven 10% letters, putting `n` at x 65%-75% directly above the rightmost part of space and
  `m` above `.`. Key detection is exact rectangle hit testing (`KeyDetector.detectHitKey`) with no
  tolerance, so a tap slightly above the space bar's top edge at that x lands in `n`. The owner
  thinks this may be new-phone dimensions / muscle memory on the Fold 8, not a layout bug, and
  wants time to adjust. Owner explicitly rejected a taller bottom row because the keyboard is
  already compact. Keep the current layout intact; revisit only if the misses persist after a
  couple weeks of use and are reproducible. If still needed then, test an invisible hitbox bias
  (small top allowance for space, or similar), not a taller row. Widening the spacebar alone does
  not move `n` above it, so it is not a fix for this miss (it only affects `,`/`.`/functional key
  mis-hits).

- **Autocorrect quality for `ur_Latn` / fast-tracking SwiftKey history** (partially addressed;
  remaining parts parked for discussion). Root causes found: the `ur_Latn` main dictionary built
  from SwiftKey `sync_words.json` has flat frequency 150 per word, unigrams only, no bigrams/trigrams,
  and no transformer/n-gram corpus or model. `UserHistoryDictionary` learns committed words and
  ngrams on device with a forgetting curve, while transformer finetuning (`TrainingWorker`,
  `USE_TRANSFORMER_FINETUNING`) has no `ur_Latn` model to train. On-device history seeding via
  chat exports is now built (`LearnTypingStyle.kt` / `TypingStyleLearner.kt`); remaining optional
  follow-ups: bundling a public open-licensed Roman Urdu base dictionary, suggest-only mode until
  seeded, a "never autocorrect this word" control, and later a compatible partially trained model.
  The single-character autocorrect ban (`u`, `i`) was approved separately and is not parked.

- **Per-user tap-position learning** (parked). FUTO passes actual touch coordinates into native
  proximity scoring (`WordComposer` input pointers), but does not learn the user's personal tap
  offsets. `TouchPositionCorrection`'s per-row sweet-spot hook exists in the old builder path
  but is never loaded for the v2 SwiftKey layouts. Proposed feature: collect key offsets for
  words later committed uncorrected, average per key/row, persist, and feed back into proximity
  sweet spots / hitboxes. Parked until the basic fixes ship and we decide whether the data is
  worth the accuracy/generalization trade-off.

- **Mic icon in system navigation bar / bottom dock** (parked 2026-12 after discussion). Samsung
  Keyboard can integrate because it is an OEM/system app; a third-party IME should not rely on
  owning interactive system navigation bar buttons across gesture nav, 3-button nav, fold cover
  display, and landscape. FUTO already draws behind the nav bar and reserves `navBarHeight()` as
  an empty bottom spacer. If revisited, prototype a bottom-dock mic inside that spacer/just above
  it with a fallback, and test touch interception and layout on Fold 8. Do not implement now.

- **Markdown formatting shortcuts (`B`/`I`/`U`/`S`)** (parked 2026-12). Plain-text IMEs can only
  wrap syntax, and apps disagree on syntax (WhatsApp `*bold*`/`_italic_`/`~strike~` vs Markdown
  `**bold**`/`*italic*`/`~~strike~~`; no native underline in Markdown). Avoid Unicode math-bold
  and avoid cluttering letter popups; if revisited, build a single toolstrip Format action for
  selected text keyed by target package.

- **`P` hold-popup screenshot trigger** (parked 2026-12 / platform limit). Android blocks
  third-party `InputMethodService` apps from taking OS screenshots (requires `AccessibilityService`
  or per-shot `MediaProjection`). Use OS/Samsung shortcuts to capture; FUTO's `ScreenshotHelper`
  already auto-surfaces new screenshots in clipboard history.
