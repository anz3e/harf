#!/usr/bin/env python3
"""Installs harf on a running emulator, types on it, and writes a report with screenshots.

    python3 tools/emulator-test/run.py --apk path/to/harf-debug.apk --out results

Exit code 1 means harf did not install, could not be selected, could not type, or crashed.
Every other check is only reported, because labels and layouts change often.
"""

import argparse
import datetime
import json
import os
import re
import sys
import traceback

from device import Device, mean_brightness
from keyboard import Keyboard, key_position

PACKAGE = "org.futo.inputmethod.latin.harf"
IME = PACKAGE + "/org.futo.inputmethod.latin.LatinIME"
FIELD = PACKAGE + "/org.futo.inputmethod.latin.uix.TextEditPopupActivity"
SETTINGS = PACKAGE + "/org.futo.inputmethod.latin.uix.settings.SettingsActivity"
HINT = "Try typing here"
# NEW_TASK | CLEAR_TASK: a fresh screen without force-stopping the app, which is also the keyboard.
FRESH = "-f 0x10008000"

SMILEYS = "\U0001F606\U0001F923\U0001F605"

# Screens to open: name, ways to reach it (labels to tap from settings home), fallback route.
SCREENS = [
    ("Languages", [[r"^Languages"]], "languages"),
    ("Suggestions & correction", [[r"^Suggestions? (&|and) correction"], [r"^Text Prediction"]],
     "predictiveText"),
    ("Payment", [[r"^Payment"]], "payment"),
    ("What's new", [[r"^What.s new"], [r"^About", r"^What.s new"], [r"^Help", r"^What.s new"]], None),
    ("Layout style", [[r"^(Keyboard|Layout) style"], [r"^Layout$", r"^(Keyboard|Layout) style"],
                      [r"^(Look|Theme)", r"^(Keyboard|Layout) style"],
                      [r"^Keyboard (&|and) Typing", r"^(Keyboard|Layout) style"]], None),
]

LEAVE_SETUP = r"^(Skip|Not now|Continue|Next|Done|Finish|Get started|Start|OK|Got it|Use this.*|Close)$"


class Skip(Exception):
    pass


class Fail(Exception):
    pass


def is_emoji(text):
    """True for a label made of emoji only (joiners and variation selectors allowed)."""
    chars = [c for c in text if c not in "\u200d\ufe0f\ufe0e"]
    return bool(chars) and all(ord(c) >= 0x1F000 or 0x2600 <= ord(c) <= 0x27BF or
                               0x2B00 <= ord(c) <= 0x2BFF for c in chars)


def names_date(text, day):
    """True if the text names this day, like "Saturday, 26 December"."""
    return (day.strftime("%B")[:3].lower() in text.lower()
            and day.strftime("%A")[:3].lower() in text.lower()
            and re.search(rf"(?<!\d)0?{day.day}(?!\d)", text) is not None)


def find_crashes(log):
    """Crash blocks of harf in a logcat dump: Java crashes, native crashes and ANRs."""
    lines = log.splitlines()
    found = []
    for i, line in enumerate(lines):
        block = "\n".join(lines[i:i + 25])
        java = "FATAL EXCEPTION" in line and re.search(
            rf"Process: {re.escape(PACKAGE)}\b", "\n".join(lines[i:i + 4]))
        native = re.search(r">>> " + re.escape(PACKAGE) + r"\b.*<<<", line)
        anr = f"ANR in {PACKAGE}" in line
        if java or native or anr:
            found.append(block)
    return found


class Run:
    def __init__(self, device, out):
        self.d = device
        self.out = out
        self.results = []
        self.shots = 0
        self.screen = (1080, 2400)
        self.kb = None

    # Reporting

    def record(self, name, status, detail="", critical=False):
        self.results.append(
            {"check": name, "status": status, "detail": detail, "critical": critical})
        print(f"[{status.upper():7}] {name}: {detail}", flush=True)

    def check(self, name, fn, critical=False):
        """Runs one check. fn returns a detail string, or raises Skip, Fail or anything else."""
        try:
            self.record(name, "pass", fn() or "", critical)
            return True
        except Skip as e:
            self.record(name, "skipped", str(e), critical)
        except Fail as e:
            self.record(name, "fail", str(e), critical)
            self.shot(f"fail-{name}")
        except Exception as e:  # one broken check must not hide the others
            traceback.print_exc()
            self.record(name, "error", f"{type(e).__name__}: {e}", critical)
            self.shot(f"error-{name}")
        return False

    def shot(self, name):
        self.shots += 1
        safe = re.sub(r"[^A-Za-z0-9]+", "-", name).strip("-").lower()
        path = os.path.join(self.out, f"{self.shots:02d}-{safe}.png")
        try:
            data = self.d.png()
            with open(path, "wb") as f:
                f.write(data)
        except Exception as e:
            print(f"screenshot {name} failed: {e}", flush=True)

    def write(self):
        order = {"fail": 0, "error": 1, "skipped": 2, "pass": 3}
        with open(os.path.join(self.out, "results.json"), "w", encoding="utf-8") as f:
            json.dump(self.results, f, indent=2, ensure_ascii=False)
        counts = {s: sum(r["status"] == s for r in self.results) for s in order}
        lines = ["## Emulator checks", "",
                 ", ".join(f"{n} {s}" for s, n in counts.items() if n), "",
                 "Bold checks turn the job red. The rest are only reported.", "",
                 "| Result | Check | Detail |", "|---|---|---|"]
        for r in self.results:
            name = f"**{r['check']}**" if r["critical"] else r["check"]
            detail = r["detail"].replace("|", "\\|").replace("\n", " ")[:600]
            lines.append(f"| {r['status']} | {name} | {detail} |")
        with open(os.path.join(self.out, "summary.md"), "w", encoding="utf-8") as f:
            f.write("\n".join(lines) + "\n")

    def failed(self):
        return any(r["critical"] and r["status"] != "pass" for r in self.results)

    # Text field

    def field(self):
        for _ in range(3):
            boxes = [n for n in self.d.dump() if n.cls.endswith("EditText") and n.package == PACKAGE]
            if boxes:
                text = max(boxes, key=lambda n: n.focused).text
                return "" if text.startswith(HINT) else text
            self.d.wait(1)
        raise RuntimeError("the text field is not on screen")

    def reset(self):
        """Opens the "Try typing here" box again, empty, with the keyboard up."""
        self.d.shell(f"am start -W {FRESH} -n {FIELD}")
        self.d.wait(1.5)

    def need_keys(self):
        if not self.kb or not self.kb.rows:
            raise Skip("the letter keys were not found")

    def type_fresh(self, text):
        self.need_keys()
        self.reset()
        self.kb.press(text)

    def strip(self):
        self.d.wait(1.0)
        return self.kb.strip_items()

    @staticmethod
    def labels(items):
        seen = []
        for n in items:
            if n.label not in seen:
                seen.append(n.label)
        return seen

    # Setup

    def select_keyboard(self):
        self.d.shell("settings put secure show_ime_with_hard_keyboard 1", check=False)
        self.d.shell("settings put global hide_error_dialogs 1", check=False)
        self.d.shell(f"ime enable {IME}")
        self.d.shell(f"ime set {IME}")
        self.d.wait(2)
        now = self.d.shell("settings get secure default_input_method").strip()
        if now != IME:
            raise Fail(f"the selected keyboard is {now}")
        return now

    def find_keys(self):
        self.reset()
        self.d.wait(5)  # the first start unpacks dictionaries
        how = self.kb.calibrate()
        return how

    # Typing

    def word_and_space(self):
        self.type_fresh("hello")
        word = self.field()
        if word.lower() != "hello":
            raise Fail(f"typed hello, the field has {word!r}")
        self.kb.press(" ")
        spaced = self.field()
        if spaced.lower() != "hello ":
            raise Fail(f"typed hello and space, the field has {spaced!r}")
        after_space = self.labels(self.strip())
        self.kb.press("world")
        full = self.field()
        if full.lower() != "hello world":
            raise Fail(f"typed hello world, the field has {full!r}")
        self.shot("typed hello world")
        return f"field: {full!r}; strip after the space: {after_space}"

    def type_sum(self):
        """Types 2+2= with long presses, or on the 123 page when those give something else."""
        self.type_fresh("")
        for key in "whwj":  # 2, +, 2, = as long presses on harf_qwerty
            self.kb.hold(key)
        by_hold = self.field()
        if by_hold == "2+2=":
            return "long presses"
        self.reset()
        left, _, right, _ = self.kb.rect
        rows, width = self.kb.rows, right - left
        ninth = lambda col, row: (left + width * (col + 0.5) / 9, rows[row])
        self.d.tap(left + width * 0.075, rows[3])
        self.d.wait(1)
        self.shot("123 page")
        self.d.tap_all([ninth(6, 0), ninth(4, 1), ninth(6, 0), ninth(3, 1)])
        self.d.wait(0.8)
        by_page = self.field()
        if by_page != "2+2=":
            raise Skip(f"could not type 2+2=: long presses gave {by_hold!r}, "
                       f"the 123 page gave {by_page!r}")
        return "the 123 page"

    def maths(self):
        self.need_keys()
        how = self.type_sum()
        items = self.strip()
        self.shot("2+2= suggestion")
        answers = [n for n in items if re.fullmatch(r"(2\+2)?\s*=?\s*4", n.label.strip())]
        if not answers:
            raise Fail(f"no answer in the strip after 2+2= (typed with {how}): {self.labels(items)}")
        self.d.tap(*answers[0].center)
        self.d.wait(1)
        text = self.field()
        self.shot("2+2= picked")
        if text.strip() != "2+2=4":
            raise Fail(f"after the tap the field has {text!r}")
        return f"typed with {how}, offered {answers[0].label!r}, field: {text!r}"

    def date_word(self, word, offsets):
        today = datetime.date.fromisoformat(self.d.shell("date +%F").strip())
        self.type_fresh(word)
        items = self.strip()
        self.shot(f"{word} suggestion")
        labels = self.labels(items)
        days = [today + datetime.timedelta(days=o) for o in offsets]
        missing = [d.isoformat() for d in days if not any(names_date(l, d) for l in labels)]
        if missing:
            raise Fail(f"no suggestion for {', '.join(missing)} (today is {today}): {labels}")
        return f"strip: {labels}"

    def clock(self):
        self.type_fresh("time ")
        items = self.strip()
        self.shot("time suggestion")
        if not any(re.search(r"\d{1,2}:\d{2}", l) for l in self.labels(items)):
            raise Fail(f"no clock time in the strip after 'time ': {self.labels(items)}")
        return f"strip: {self.labels(items)}"

    def email_learned(self):
        """Types an address in the plain test field, then only its start."""
        self.type_fresh("joe")
        self.kb.hold("a")  # @
        self.kb.press("example")
        left, _, right, _ = self.kb.rect
        self.d.tap(left + (right - left) * 0.8, self.kb.rows[3])  # the full stop key
        self.d.wait(0.5)
        self.kb.press("com ")
        typed = self.field().strip().lower()
        if typed != "joe@example.com":
            raise Skip(f"could not type the address, the field has {typed!r}")
        self.d.wait(2)
        self.type_fresh("joe")
        items = self.strip()
        self.shot("email suggestion")
        if not any(l.lower() == "joe@example.com" for l in self.labels(items)):
            raise Fail(f"the address is not offered after 'joe': {self.labels(items)}")
        return f"strip: {self.labels(items)}"

    def emoticon_space(self):
        self.type_fresh("hello ")
        self.kb.hold("b")  # :
        self.d.wait(0.5)
        self.kb.hold("l")  # )
        self.d.wait(1)
        text = self.field()
        self.shot("hello emoticon")
        if ":" not in text or ")" not in text:
            raise Skip(f"could not type the emoticon, the field has {text!r}")
        if not text.lower().startswith("hello :)"):
            raise Fail(f"after 'hello :)' the field has {text!r}")
        return f"field: {text!r}"

    def time_before(self):
        self.need_keys()
        self.reset()
        self.kb.hold("w")  # 2
        self.d.wait(0.5)
        self.kb.press(" hours ago")
        if not self.field().startswith("2 "):
            raise Skip(f"could not type the number, the field has {self.field()!r}")
        items = self.strip()
        self.shot("2 hours ago suggestion")
        if not items:
            raise Skip("the strip is empty")
        if not any(re.search(r"\d{1,2}:\d{2}", l) for l in self.labels(items)):
            raise Fail(f"no time in the strip after '2 hours ago': {self.labels(items)}")
        return f"field: {self.field()!r}, strip: {self.labels(items)}"

    def tap_map(self):
        self.tap_settings(r"^Suggestions? (&|and) correction", r"^Advanced", r"^Where your taps land")
        labels = self.labels(self.app_nodes())
        self.shot("where your taps land")
        if not any(l.strip() == "Cover" for l in labels):
            raise Fail(f"the popup did not open: {labels[:25]}")
        return f"popup: {labels[:12]}"

    def page_rows(self, route, title, wanted, gone=()):
        """Opens a settings page, checks it has each wanted row and none of the gone ones."""
        self.open_settings(route)
        seen = set(self.labels(self.app_nodes()))
        # Still on settings home, or somewhere else altogether
        if "Payment" in seen or not any(l.strip().startswith(title) for l in seen):
            raise Skip(f"the {title} page did not open: {sorted(seen)[:10]}")
        self.shot(f"{route} page")
        for row in wanted:
            if not self.scroll_to("^" + re.escape(row)):
                raise Fail(f"no {row!r} on {title}: {self.labels(self.app_nodes())}")
            seen.update(self.labels(self.app_nodes()))
        for row in gone:
            # A row reads "Title" or "Title. Subtitle"; another row's subtitle may name it
            if any(l.strip() == row or l.strip().startswith(row + ".") for l in seen):
                raise Fail(f"{row!r} is still on {title}")
        return f"rows found: {list(wanted)}"

    def space_swipe_choices(self):
        self.open_settings("keys")
        value = self.scroll_to(r"^Move cursor")
        if not value:
            raise Skip(f"no space bar swipe setting: {self.labels(self.app_nodes())[:10]}")
        self.d.tap(*value.center)
        self.d.wait(2)
        nodes = [n for n in self.d.dump() if n.package == PACKAGE and n.label]
        self.shot("space bar swipe choices")
        if not any(n.label.strip() == "Off" for n in nodes):
            raise Skip(f"the choices did not open: {self.labels(nodes)[:15]}")
        # The hold setting below may still show "Switch language"; a second one is the old choice.
        if sum(n.label.strip() == "Switch language" for n in nodes) > 1:
            raise Fail("swiping can still be set to switch language")
        return f"choices: {self.labels(nodes)[:15]}"

    # Themes, emoji words and languages

    def snowfall(self):
        self.open_settings("themes")
        node = self.scroll_to(r"^Snowfall Adaptive")
        if not node:
            raise Skip("Snowfall Adaptive is not on the theme screen")
        self.shot("themes")
        self.d.tap(*node.center)
        self.d.wait(3)
        try:
            for mode, night in (("light", "no"), ("dark", "yes")):
                self.d.shell(f"cmd uimode night {night}")
                self.d.wait(2)
                self.reset()
                self.d.wait(2)
                self.shot(f"snowfall {mode}")
        finally:
            self.d.shell("cmd uimode night no")
            self.open_settings("themes")
            back = self.scroll_to(r"^Harf Adaptive")
            if back:
                self.d.tap(*back.center)
                self.d.wait(2)
        return "screenshots taken in light and dark"

    def emoji_table(self):
        self.open_settings("harfEmojiWords")
        labels = self.labels(self.app_nodes())
        if not any(l.startswith("Emoji words") for l in labels):
            raise Skip(f"the emoji words screen did not open: {labels[:10]}")
        self.shot("emoji words")
        return f"on screen: {labels[:16]}"

    def space_languages(self):
        """Adds Urdu, then holds the space bar and slides up."""
        self.open_settings("addLanguage")
        self.d.shell("input text urdu")
        self.d.wait(3)
        self.d.shell("input keyevent BACK")  # put the keyboard away
        self.d.wait(2)
        for _ in range(2):  # the first tap may only take the focus off the search box
            # Not the search box, which holds the word that was typed
            found = [n for n in self.app_nodes()
                     if n.label == "Urdu" and not n.cls.endswith("EditText")]
            if not found:
                break
            self.d.tap(*found[-1].center)
            self.d.wait(3)
        if any(n.label == "Add a language" for n in self.app_nodes()):
            raise Skip(f"Urdu could not be picked: {self.labels(self.app_nodes())[:8]}")
        nodes = sorted(self.app_nodes(), key=lambda n: n.bounds[1])
        titles = [i for i, n in enumerate(nodes) if re.search("layout", n.label, re.I)]
        if not titles or titles[-1] + 1 >= len(nodes):
            raise Skip(f"no layout to pick: {self.labels(nodes)}")
        self.shot("urdu layouts")
        self.d.tap(*nodes[titles[-1] + 1].center)
        self.d.wait(3)
        self.shot("languages with urdu")

        self.reset()
        self.d.wait(2)
        x, y = key_position(" ", self.kb.rect, self.kb.rows)
        up = y - 2 * (self.kb.rows[3] - self.kb.rows[2])  # past the top of the list is fine
        self.d.pointer("DOWN", x, y)
        try:
            self.d.wait(1.2)
            self.shot("space held")
            listed = self.labels([n for n in self.d.dump() if n.package == PACKAGE and n.label])
            self.d.pointer("MOVE", x, up)
            self.d.wait(0.5)
            self.shot("space held and slid up")
        finally:
            self.d.pointer("UP", x, up)
        self.d.wait(1.5)
        self.shot("after letting go of space")
        text = self.field()
        if text:
            raise Fail(f"holding space typed {text!r}")
        # The Urdu layout types Urdu letters, so the first key shows which language is on
        self.d.tap(*key_position("q", self.kb.rect, self.kb.rows))
        self.d.wait(1)
        text = self.field()
        if not any("\u0600" <= c <= "\u06ff" for c in text):
            raise Fail(f"after sliding up and letting go the first key gave {text!r}; "
                       f"on screen while held: {listed}")
        return f"changed to Urdu, the first key gives {text!r}; on screen while held: {listed}"

    def language_off(self):
        self.open_settings("languages")
        card = [n for n in self.app_nodes() if re.search("Urdu|\u0627\u0631\u062f\u0648", n.label)]
        if not card:
            raise Skip("Urdu was not added")
        self.d.tap(*card[0].center)
        self.d.wait(2)
        switch = self.scroll_to(r"^Use this language")
        if not switch:
            raise Fail(f"no switch to turn Urdu off: {self.labels(self.app_nodes())}")
        self.d.tap(*switch.center)
        self.d.wait(2)
        self.shot("urdu turned off")
        self.open_settings("languages")
        self.shot("languages with urdu off")
        labels = self.labels(self.app_nodes())
        if "Off" not in labels and not any("Off" in l for l in labels):
            raise Fail(f"Urdu does not read as off: {labels}")
        self.reset()
        self.d.wait(2)
        self.shot("keyboard with urdu off")
        self.type_fresh("hello")
        text = self.field()
        if text.lower() != "hello":
            raise Fail(f"with Urdu off, typing hello gave {text!r}")
        return f"typing is back to English; languages screen: {labels[:16]}"

    def emoji_words(self):
        """haha is followed through two taps, one result for each step."""
        first = {}

        def offered():
            self.type_fresh("haha")
            items = self.strip()
            self.shot("haha suggestion")
            found = [n for n in items if is_emoji(n.label)]
            if not found:
                raise Fail(f"no emoji in the strip: {self.labels(items)}")
            first["node"] = found[0]
            known = any(n.label[0] in SMILEYS for n in found)
            return (f"offered {self.labels(found)}"
                    + ("" if known else ", none of them a SwiftKey laughing face"))

        def tapped():
            if "node" not in first:
                raise Skip("no emoji to tap")
            emoji = first["node"].label
            self.d.tap(*first["node"].center)
            self.d.wait(1)
            text = self.field()
            if text.strip() != emoji:
                raise Fail(f"tapped {emoji}, the field has {text!r} instead of only the emoji")
            first["replaced"] = True
            return f"field: {text!r}"

        def tapped_again():
            if "replaced" not in first:
                raise Skip("the first tap did not work")
            items = self.strip()
            again = [n for n in items if n.label == first["node"].label]
            self.shot("haha after one tap")
            if not again:
                raise Fail(f"the emoji left the strip after one tap: {self.labels(items)}")
            self.d.tap(*again[0].center)
            self.d.wait(1)
            text = self.field()
            self.shot("haha after two taps")
            if text.count(again[0].label) != 2:
                raise Fail(f"after two taps the field has {text!r}")
            return f"field: {text!r}"

        self.check("Emoji offered for haha", offered)
        self.check("Tapping the emoji replaces the word", tapped)
        self.check("Tapping it again adds a second one", tapped_again)

    def emoji_early(self, word, emoji):
        self.type_fresh(word)
        items = self.strip()
        self.shot(f"{word} suggestion")
        if not any(emoji in n.label for n in items):
            raise Fail(f"{emoji} is not in the strip for {word!r}: {self.labels(items)}")
        return f"strip: {self.labels(items)}"

    def number_hold(self):
        self.type_fresh("")
        self.kb.hold("q")
        text = self.field()
        if text != "1":
            raise Fail(f"holding q gave {text!r}")
        return "holding q gives 1"

    def number_choices(self):
        self.type_fresh("")
        x, y = key_position("q", self.kb.rect, self.kb.rows)
        step = (self.kb.rect[2] - self.kb.rect[0]) * 0.1
        self.d.pointer("DOWN", x, y)
        try:
            self.d.wait(1)
            self.shot("holding q")
            self.d.pointer("MOVE", x + step * 0.5, y)
            self.d.pointer("MOVE", x + step, y)
            self.d.wait(0.3)
        finally:
            self.d.pointer("UP", x + step, y)
        self.d.wait(0.5)
        text = self.field()
        if len(text) != 1 or text not in "¹½⅓¼⅛":
            raise Fail(f"holding q and sliding one key right gave {text!r}")
        return f"sliding one key right gives {text!r}"

    # Look

    def light_and_dark(self):
        brightness = {}
        for mode, night in (("light", "no"), ("dark", "yes")):
            self.d.shell(f"cmd uimode night {night}")
            self.d.wait(2)
            self.reset()
            self.d.wait(1)
            self.shot(f"keyboard {mode}")
            if self.kb.rect:
                brightness[mode] = mean_brightness(self.d.raw_screen(), self.kb.rect)
        self.d.shell("cmd uimode night no")
        self.d.wait(1)
        if len(brightness) < 2:
            raise Skip("screenshots taken, brightness not compared because the keys were not found")
        detail = f"brightness of 255: light {brightness['light']:.0f}, dark {brightness['dark']:.0f}"
        if brightness["light"] - brightness["dark"] < 40:
            raise Fail("the keyboard hardly changes between light and dark, " + detail)
        return detail

    # Settings

    def open_settings(self, route=None):
        extra = f" --es navDest {route}" if route else ""
        self.d.shell(f"am start -W {FRESH} -n {SETTINGS}{extra}")
        self.d.wait(3)

    def app_nodes(self):
        return [n for n in self.d.dump() if n.package == PACKAGE and n.label and n.height > 0]

    def scroll_to(self, pattern):
        previous = None
        for _ in range(8):
            nodes = self.app_nodes()
            hits = [n for n in nodes if re.search(pattern, n.label.strip(), re.I)
                    and n.center[1] < self.screen[1] * 0.93]
            if hits:
                return hits[-1]
            now = [(n.label, n.bounds) for n in nodes]
            if now == previous:
                return None
            previous = now
            self.d.scroll_down(*self.screen)
            self.d.wait(1)
        return None

    def settings_home(self):
        self.open_settings()
        self.shot("first opening of settings")
        steps = []
        for _ in range(5):
            nodes = self.app_nodes()
            if any(re.search(r"^(Languages|Payment)", n.label) for n in nodes):
                break
            buttons = [n for n in nodes if re.search(LEAVE_SETUP, n.label.strip(), re.I)]
            if not buttons:
                break
            steps.append(buttons[-1].label)
            self.d.tap(*buttons[-1].center)
            self.d.wait(2)
            self.shot("after setup step")
        self.shot("settings home")
        labels = self.labels(self.app_nodes())
        if not self.scroll_to(r"^(Languages|Payment)"):
            raise Fail(f"this does not look like settings home: {labels}")
        self.d.wait(0.5)
        self.shot("settings home scrolled")
        return (f"setup buttons pressed: {steps}; " if steps else "") + f"on screen: {labels[:25]}"

    def settings_screen(self, name, paths, route):
        for path in paths:
            self.open_settings()
            before = self.labels(self.app_nodes())
            for pattern in path:
                node = self.scroll_to(pattern)
                if not node:
                    break
                label = node.label
                self.d.tap(*node.center)
                self.d.wait(2)
            else:
                after = self.labels(self.app_nodes())
                self.shot(name)
                if after == before:
                    raise Fail(f"tapping {label!r} changed nothing")
                return f"opened with {label!r}, on screen: {after[:20]}"
        if route:
            self.open_settings()
            home = self.labels(self.app_nodes())
            self.open_settings(route)
            self.d.wait(2)
            after = self.labels(self.app_nodes())
            self.shot(name)
            if after != home:
                return f"label not found on settings home, opened by route {route!r}: {after[:20]}"
        raise Skip("no matching label found from settings home")

    # Other keyboard styles and the number row (reported only; a crash still turns the job red)

    def tap_settings(self, *patterns):
        self.open_settings()
        for pattern in patterns:
            node = self.scroll_to(pattern)
            if not node:
                raise Skip(f"no setting matching {pattern!r}")
            self.d.tap(*node.center)
            self.d.wait(2)

    def style_typing(self, style):
        self.tap_settings(r"^Layout$", r"^Keyboard style")
        node = self.scroll_to(f"^{style}")
        if not node:
            raise Skip(f"{style} is not on the keyboard style screen")
        self.d.tap(*node.center)
        self.d.wait(3)
        self.reset()
        self.d.wait(2)
        self.shot(f"keyboard {style}")
        self.kb.calibrate()
        self.type_fresh("hello world")
        text = self.field()
        if text.lower() != "hello world":
            raise Fail(f"typed 'hello world', the field has {text!r}")
        # The bottom left key opens the symbol page; its first top key must not be a letter.
        left, _, right, _ = self.kb.rect
        width = right - left
        self.reset()
        self.d.tap(left + width * 0.05, self.kb.rows[3])
        self.d.wait(1.5)
        self.shot(f"symbols {style}")
        self.d.tap(left + width * 0.05, self.kb.rows[0])
        self.d.wait(1)
        symbol = self.field()
        if not symbol or symbol[-1].isalpha():
            raise Fail(f"typing works, but the first key of the symbol page gave {symbol!r}")
        return f"typing works, symbol page gives {symbol!r}"

    def number_row(self):
        self.tap_settings(r"^Layout$", r"^Show number row", r"^Show number row")
        self.reset()
        self.d.wait(2)
        self.shot("keyboard with number row")
        how = self.kb.calibrate()
        if not how.startswith("5"):
            raise Fail(f"the keys do not look like five rows: {how}")
        left, _, right, bottom = self.kb.rect
        height = bottom - self.kb.rect[1]
        self.reset()
        self.d.tap(left + (right - left) * 0.45, self.kb.rect[1] + height * 0.1)
        self.d.wait(1)
        text = self.field()
        if text != "5":
            raise Fail(f"the fifth key of the number row gave {text!r}")
        return "the number row shows on harf's layout and types 5"

    # Live voice typing (the emulator's microphone is silent, so this proves the native model
    # loads and takes audio on a phone, not what it writes)

    def live_voice_page(self):
        self.open_settings("liveVoice")
        self.d.wait(2)
        labels = self.labels(self.app_nodes())
        self.shot("live voice languages")
        if not any("Built in" in label for label in labels):
            raise Skip(f"no built-in pack listed: {labels[:20]}")
        return f"on screen: {labels[:20]}"

    def live_voice(self):
        self.d.adb("shell", "pm", "grant", PACKAGE, "android.permission.RECORD_AUDIO", check=False)
        self.reset()
        self.d.wait(2)
        mics = [n for n in self.d.dump()
                if n.package == PACKAGE and re.search(r"voice input", n.label or "", re.I)]
        if not mics:
            raise Skip("no voice input button on the keyboard")
        self.d.tap(*mics[0].center)
        self.d.wait(12)
        self.shot("live voice listening")
        log = self.d.adb("logcat", "-d", "-s", "HarfTinyAsr:*", check=False)
        if "Loaded " not in log:
            raise Fail(f"the live voice model did not load: {log[-600:]!r}")
        # Tapping the voice window ends the recording
        left, top, right, bottom = self.kb.rect
        self.d.tap((left + right) / 2, (top + bottom) / 2)
        self.d.wait(8)
        self.shot("live voice finished")
        log = self.d.adb("logcat", "-d", "-s", "HarfTinyAsr:*", check=False)
        if "while speaking" not in log:
            raise Fail(f"the recording did not finish: {log[-600:]!r}")
        return "; ".join(line.split("HarfTinyAsr:")[-1].strip()
                         for line in log.splitlines() if "HarfTinyAsr" in line)[-400:]

    # Which script voice typing writes (a recording is played in place of the microphone)

    def add_roman_urdu(self):
        self.open_settings("addLanguage")
        self.d.shell("input text urdu")
        self.d.wait(3)
        self.d.shell("input keyevent BACK")
        self.d.wait(2)
        seen = self.labels(self.app_nodes())
        for _ in range(2):
            found = [n for n in self.app_nodes()
                     if n.label == "Urdu (Latin)" and not n.cls.endswith("EditText")]
            if not found:
                break
            self.d.tap(*found[-1].center)
            self.d.wait(3)
        nodes = sorted(self.app_nodes(), key=lambda n: n.bounds[1])
        titles = [i for i, n in enumerate(nodes) if re.search("layout", n.label, re.I)]
        if titles and titles[-1] + 1 < len(nodes):
            self.d.tap(*nodes[titles[-1] + 1].center)
            self.d.wait(3)
        self.shot("languages with roman urdu")
        after = self.labels(self.app_nodes())[:14]
        self.open_settings("languages")
        return f"search showed {seen[:12]}; then {after}; languages: {self.labels(self.app_nodes())[:14]}"

    def hold_space_to(self, want):
        """Holds space and slides up to the language whose label passes want()."""
        self.reset()
        self.d.wait(2)
        x, y = key_position(" ", self.kb.rect, self.kb.rows)
        self.d.pointer("DOWN", x, y)
        up = 0
        rows, hits = [], []
        try:
            self.d.wait(1.5)
            nodes = [n for n in self.d.dump() if n.package == PACKAGE and n.label]
            strip = ("Open Action Bar", "Debug Info", "Language switch key", "Incognito", "Undo",
                     "Redo", "Text Editor", "Voice Input", "Try typing here\u2026")
            rows = [n for n in nodes if n.label not in strip and len(n.label) > 2]
            hits = [n for n in rows if want(n.label.strip())]
            if hits:
                bottom = max(n.center[1] for n in rows)
                up = bottom - hits[0].center[1]
                if up > 0:
                    up += 25
                    self.d.pointer("MOVE", x, y - up // 2)
                    self.d.wait(0.3)
                    self.d.pointer("MOVE", x, y - up)
                    self.d.wait(0.7)
                    self.shot("space popup")
        finally:
            self.d.pointer("UP", x, y - up)
        self.d.wait(2)
        if not hits:
            raise Skip(f"no such language on the space popup: {[(n.label, n.center) for n in rows]}")

    def say(self, label):
        self.reset()
        self.d.wait(2)
        self.d.adb("logcat", "-b", "main", "-c", check=False)
        mics = [n for n in self.d.dump()
                if n.package == PACKAGE and re.search(r"voice input", n.label or "", re.I)]
        if not mics:
            raise Skip("no voice input button")
        self.d.tap(*mics[0].center)
        self.d.wait(30)
        self.shot(f"said {label}")
        text = self.field()
        log = self.d.adb("logcat", "-d", "-s", "HarfVoiceScript:*", "HarfTinyAsr:*", check=False)
        lines = [l.split(": ", 1)[-1] for l in log.splitlines() if "HarfVoiceScript" in l or "HarfTinyAsr" in l]
        urdu = sum(1 for c in text if "\u0600" <= c <= "\u06ff")
        latin = sum(1 for c in text if c.isascii() and c.isalpha())
        first = [l for l in lines if l.startswith("window:")][:1] + [l for l in lines if l.startswith("locales=")][-1:]
        return f"urdu letters {urdu}, latin letters {latin}, field: {text[:120]!r}; {first}"

    def voice_script(self):
        self.d.adb("shell", "pm", "grant", PACKAGE, "android.permission.RECORD_AUDIO", check=False)
        self.d.adb("push", os.path.join(os.path.dirname(__file__), "urdu-sample.f32"), "/data/local/tmp/a.f32", check=False)
        self.d.shell(f"run-as {PACKAGE} cp /data/local/tmp/a.f32 files/harf_test_audio.f32")
        arab = lambda l: l == "\u0627\u0631\u062f\u0648" or l == "Urdu"
        roman = lambda l: bool(re.search(r"latin|roman", l, re.I)) and "kurd" not in l.lower()

        def choose_roman():
            self.tap_settings(r"^Voice typing", r"^Urdu$")
            node = [n for n in self.d.dump() if n.package == PACKAGE and n.label.strip() == "Roman Urdu"]
            if not node:
                raise Skip(f"no Roman Urdu choice: {self.labels(self.app_nodes())}")
            self.d.tap(*node[-1].center)
            self.d.wait(2)
            self.shot("setting roman")
            return f"{self.labels(self.app_nodes())[:12]}"

        self.check("Set 'Urdu speech on other keyboards' to Roman Urdu", choose_roman)

        def script(want, keyboard, urdu_script):
            self.hold_space_to(want)
            out = self.say(keyboard)
            urdu, latin = (int(x) for x in re.findall(r"letters (\d+)", out)[:2])
            if urdu + latin == 0:
                raise Skip(f"nothing was written: {out}")
            if (urdu > latin) != urdu_script:
                raise Fail(f"wrong script on the {keyboard}: {out}")
            return out

        for engine in ("live", "whisper"):
            if engine == "whisper":
                self.d.shell(f"run-as {PACKAGE} sh -c 'cp /data/local/tmp/w.bin files/harf_test_whisper.bin'")
            self.check(f"{engine}, Urdu keyboard writes Urdu script",
                       lambda: script(arab, "Urdu keyboard", True))
            self.check(f"{engine}, Roman Urdu keyboard writes Roman",
                       lambda: script(roman, "Roman Urdu keyboard", False))
        self.d.shell(f"run-as {PACKAGE} rm files/harf_test_whisper.bin")

    # Crashes

    def no_crash(self):
        crash = self.d.adb("logcat", "-b", "crash", "-d", check=False)
        main = self.d.adb("logcat", "-b", "main,system", "-v", "threadtime", "-d",
                          check=False, timeout=120)
        for name, text in (("logcat-crash.txt", crash), ("logcat.txt", main)):
            with open(os.path.join(self.out, name), "w", encoding="utf-8") as f:
                f.write(text)
        found = find_crashes(crash) + [b for b in find_crashes(main) if "ANR in" in b]
        if found:
            raise Fail(f"{len(found)} crash(es), see logcat-crash.txt. First: {found[0][:400]}")
        return "no crash, native crash or freeze of harf in logcat"

    def everything(self, apk):
        self.screen = self.d.screen_size()
        self.kb = Keyboard(self.d, PACKAGE, self.screen, self.field, self.reset)
        self.d.adb("logcat", "-b", "all", "-G", "16M", check=False)
        self.d.adb("logcat", "-b", "all", "-c", check=False)
        try:
            if not self.check("Install", lambda: self.d.install(apk).strip()[-80:], critical=True):
                return
            if not self.check("Select harf as the keyboard", self.select_keyboard, critical=True):
                return
            self.check("Find the letter keys", self.find_keys, critical=True)
            self.shot("keyboard first look")
            self.check("Type a word and a space", self.word_and_space, critical=True)
            self.check("Hold q for 1", self.number_hold)
            self.check("Hold q and slide for ¹ ½ ⅓ ¼ ⅛", self.number_choices)
            self.check("2+2= gives 4", self.maths)
            self.check("aaj offers today's date", lambda: self.date_word("aaj", [0]))
            self.check("kal offers tomorrow and yesterday", lambda: self.date_word("kal", [1, -1]))
            self.check("aaj still offers the date after a space",
                       lambda: self.date_word("aaj ", [0]))
            self.check("parso offers two days ahead and back",
                       lambda: self.date_word("parso", [2, -2]))
            self.check("time offers the clock time", self.clock)
            self.check("New: 2 hours ago offers a time", self.time_before)
            self.check("New: hello :) keeps its space", self.emoticon_space)
            self.check("New: an email address typed once is offered", self.email_learned)
            self.emoji_words()
            self.check("Half typed thum offers 👍", lambda: self.emoji_early("thum", "👍"))
            self.check("face offers 🤦", lambda: self.emoji_early("face", "🤦"))
            self.check("Keyboard in light and dark", self.light_and_dark)
            self.check("Settings home", self.settings_home)
            for name, paths, route in SCREENS:
                self.check(f"Settings: {name}",
                           lambda n=name, p=paths, r=route: self.settings_screen(n, p, r))
            self.check("New: Snowfall Adaptive theme", self.snowfall)
            self.check("New: emoji words table", self.emoji_table)
            self.check("New: where your taps land popup", self.tap_map)
            for name, route in (("Suggestion switches", "harfSuggestions"),
                                ("Corrections you undo", "harfUndone")):
                self.check(f"New: {name}",
                           lambda n=name, r=route: self.settings_screen(n, [], r))
            self.check("New: tidier Suggestions & correction page", lambda: self.page_rows(
                "predictiveText", "Suggestions",
                ("Auto-correction", "Capitalise sentences", "Add spaces for me",
                 "Word suggestions", "Extras", "Your words", "Advanced"),
                gone=("Where your taps land", "Personal dictionary", "Suggestion bar")))
            self.check("New: Extras page", lambda: self.page_rows(
                "harfSuggestions", "Extras",
                ("Dates", "Time", "Maths", "Contact names", "Emoji words")))
            self.check("New: Your words page", lambda: self.page_rows(
                "harfYourWords", "Your words",
                ("Personal dictionary", "Blocked words", "Corrections you undo",
                 "Personalised suggestions", "Learn from chat export")))
            self.check("New: Advanced page", lambda: self.page_rows(
                "harfAdvanced", "Advanced",
                ("Suggestion bar", "Animate suggestions", "Autofill in the bar",
                 "Smart suggestions", "Smart key detection", "Where your taps land")))
            self.check("New: spoken commands switch", lambda: self.page_rows(
                "voiceInput", "Voice typing", ("Spoken commands",)))
            self.check("New: space bar swipe cannot switch language", self.space_swipe_choices)
            self.check("New: hold space to change language", self.space_languages)
            self.check("Add Urdu (Latin)", self.add_roman_urdu)
            self.voice_script()
            self.check("New: turn a language off", self.language_off)
            self.check("New: live voice languages page", self.live_voice_page)
            self.check("New: live voice loads and takes audio", self.live_voice)
            self.check("Number row on harf layout", self.number_row)
            for style in ("Samsung-style", "Gboard-style"):
                self.check(f"Typing on {style}", lambda st=style: self.style_typing(st))
        finally:
            self.check("No crash", self.no_crash, critical=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--apk", required=True)
    parser.add_argument("--out", default="emulator-results")
    args = parser.parse_args()
    os.makedirs(args.out, exist_ok=True)
    run = Run(Device(), args.out)
    try:
        run.everything(args.apk)
    except Exception as e:
        traceback.print_exc()
        run.record("Test script", "error", f"{type(e).__name__}: {e}", critical=True)
    finally:
        run.write()
    return 1 if run.failed() else 0


if __name__ == "__main__":
    sys.exit(main())
