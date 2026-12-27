"""Tests of the test script itself, against a pretend phone. No emulator needed.

    python3 -m unittest discover -s tools/emulator-test -p 'test_*.py'
"""

import contextlib
import datetime
import io
import os
import struct
import tempfile
import unittest
from xml.sax.saxutils import quoteattr

import keyboard
import run
from device import Device, mean_brightness, parse_dump, parse_raw_screencap

W, H = 1080, 2400
STRIP = (0, 1500, W, 1600)
PAGE_123 = ["#$&_-123?", "@()=+456!", " ':%/789<"]


class FakePhone(Device):
    """Answers the adb calls the script makes with a pretend harf keyboard and settings app."""

    def __init__(self, rows=4, pad=0, works=True, crash=""):
        self.top, self.bottom = STRIP[3], 2300
        self.rows, self.pad, self.works, self.crash = rows, pad, works, crash
        self.text, self.page, self.sticky, self.night = "", "abc", [], False
        self.screen, self.down = "field", None

    def wait(self, seconds):
        pass

    def adb(self, *args, **kw):
        if args[0] == "shell":
            return self.shell(args[1])
        if args[:4] == ("logcat", "-b", "crash", "-d"):
            return self.crash
        return "Success"

    def shell(self, command, **kw):
        if command == "wm size":
            return f"Physical size: {W}x{H}\n"
        if "default_input_method" in command:
            return run.IME + "\n"
        if command.startswith("date"):
            return "2026-12-26\n"
        if "uimode night" in command:
            self.night = command.endswith("yes")
        if command.startswith("am start"):
            self.text, self.page, self.sticky = "", "abc", []
            self.screen = "field" if run.FIELD in command else "home"
        if "uiautomator dump" in command:
            return "UI hierchary dumped to: x\n" + self.xml()
        return ""

    def png(self):
        return b"png"

    def raw_screen(self):
        return W, H, bytes([20 if self.night else 220]) * (W * H * 4)

    def tap_all(self, points):
        for p in points:
            self.tap(*p)

    def row_col(self, x, y):
        height = (self.bottom - self.top - 2 * self.pad) / self.rows
        row = int((y - self.top - self.pad) // height) - (self.rows - 4)
        return max(-1, min(3, row)), x / W

    def tap(self, x, y):
        if self.screen != "field":
            hits = [l for l, b in self.home() if b[1] <= y < b[3]]
            self.screen = hits[0] if hits else self.screen
            return
        if STRIP[1] <= y < STRIP[3]:
            for label, b in self.suggestions():
                if b[0] <= x < b[2]:
                    self.pick(label)
            return
        if not self.works or y < self.top:
            return
        row, fx = self.row_col(x, y)
        if self.page == "123":
            if row < 3:
                self.text += PAGE_123[row][int(fx * 9)]
            return
        self.sticky = []
        if row == 3:
            if fx < 0.15:
                self.page = "123"
            else:
                self.text += " "
        elif row == -1:
            self.text += "1234567890"[int(fx * 10)]
        else:
            self.text += self.letter(row, fx)

    def letter(self, row, fx):
        col = int((fx - keyboard.ROW_LEFT[row]) / 0.1 + 1e-6)
        return keyboard.ROWS[row][col] if 0 <= col < len(keyboard.ROWS[row]) else ""

    def hold(self, x, y, ms=900):
        self.text += {"q": "1", "w": "2", "h": "+", "j": "="}.get(self.letter(*self.row_col(x, y)), "")

    def pointer(self, action, x, y):
        if action == "UP":
            self.text += "¹"

    def pick(self, label):
        if run.is_emoji(label):
            self.text = self.text + label if self.sticky else label
            self.sticky = ["😆", "🤣"]
        elif label == "= 4":
            self.text += "4"

    def suggestions(self):
        word = self.text.lower()
        labels = self.sticky or {
            "haha": ["haha", "😆", "🤣"], "thum": ["👍"], "face": ["🤦"], "2+2=": ["= 4"],
            "aaj": ["Saturday, 26 December"],
            "aaj ": ["Sat, 26 Dec"],
            "parso": ["Mon, 28 Dec", "Thu, 24 Dec"],
            "time ": ["5:04 PM"],
            "kal": ["Sunday, 27 December", "Friday, 25 December"],
        }.get(word, [])
        size = W // max(1, len(labels))
        return [(l, (i * size, STRIP[1], (i + 1) * size, STRIP[3])) for i, l in enumerate(labels)]

    def home(self):
        labels = ["Languages", "Suggestions & correction", "Payment", "What's new", "Layout style"]
        return [(l, (0, 300 + 200 * i, W, 500 + 200 * i)) for i, l in enumerate(labels)]

    def xml(self):
        def node(b, **attrs):
            attrs = {"package": run.PACKAGE, "class": "android.view.View", **attrs}
            text = " ".join(f"{k.replace('_', '-')}={quoteattr(v)}" for k, v in attrs.items())
            return f'<node {text} bounds="[{b[0]},{b[1]}][{b[2]},{b[3]}]"/>'

        if self.screen == "home":
            app, ime = "".join(node(b, text=l) for l, b in self.home()), ""
        elif self.screen != "field":
            app, ime = node((0, 0, W, 200), text="Screen of " + self.screen), ""
        else:
            shown = self.text or "Try typing here…"
            app = node((50, 100, 1000, 300), **{"class": "android.widget.EditText"}, text=shown)
            ime = node(STRIP, resource_id="ActionBar")
            ime += "".join(node(b, content_desc=l) for l, b in self.suggestions())
            ime += node((0, self.top, W, self.bottom))
        return ("<?xml version='1.0' encoding='UTF-8' standalone='yes' ?><displays><display id=\"0\">"
                f"<window><hierarchy>{app}</hierarchy></window>"
                f"<window><hierarchy>{ime}</hierarchy></window></display></displays>")


class WholeRun(unittest.TestCase):
    def go(self, phone):
        with tempfile.TemporaryDirectory() as out, contextlib.redirect_stdout(io.StringIO()) as log:
            r = run.Run(phone, out)
            r.everything("x.apk")
            r.write()
            self.assertTrue(os.path.getsize(os.path.join(out, "summary.md")) > 100)
        return r, {x["check"]: x["status"] for x in r.results}, log.getvalue()

    def test_good_phone_passes_everything(self):
        r, statuses, log = self.go(FakePhone())
        # The pretend phone has no keyboard style, number row, theme or language settings.
        extra = {n: statuses.pop(n) for n in list(statuses)
                 if n.startswith(("Number row", "Typing on ", "New: "))}
        self.assertEqual({"skipped"}, set(extra.values()), log)
        self.assertEqual({"pass"}, set(statuses.values()), log)
        self.assertFalse(r.failed())

    def test_number_row_and_padding_are_found(self):
        for phone in (FakePhone(rows=5), FakePhone(pad=70), FakePhone(rows=5, pad=60)):
            _, statuses, log = self.go(phone)
            self.assertEqual("pass", statuses["Type a word and a space"], log)

    def test_dead_keyboard_fails(self):
        r, statuses, _ = self.go(FakePhone(works=False))
        self.assertEqual("error", statuses["Find the letter keys"])
        self.assertEqual("skipped", statuses["Type a word and a space"])
        self.assertTrue(r.failed())

    def test_missing_feature_is_reported_but_does_not_fail_the_job(self):
        phone = FakePhone()
        phone.suggestions = lambda: []
        r, statuses, _ = self.go(phone)
        self.assertEqual("fail", statuses["2+2= gives 4"])
        self.assertEqual("skipped", statuses["Tapping it again adds a second one"])
        self.assertFalse(r.failed())

    def test_crash_fails(self):
        crash = ("12-26 01:00 E AndroidRuntime: FATAL EXCEPTION: main\n"
                 f"12-26 01:00 E AndroidRuntime: Process: {run.PACKAGE}, PID: 123\n")
        self.assertTrue(self.go(FakePhone(crash=crash))[0].failed())


class Pieces(unittest.TestCase):
    def test_crashes_of_other_apps_are_ignored(self):
        self.assertEqual([], run.find_crashes("FATAL EXCEPTION: main\nProcess: com.other, PID: 1"))
        self.assertEqual(1, len(run.find_crashes(f"pid: 1, name: x  >>> {run.PACKAGE} <<<")))
        self.assertEqual(1, len(run.find_crashes(f"E ActivityManager: ANR in {run.PACKAGE}")))

    def test_emoji_labels(self):
        self.assertTrue(all(map(run.is_emoji, ["😆", "❤️", "🤦‍♂️"])))
        self.assertFalse(any(map(run.is_emoji, ["", "haha", "haha 😆", "4"])))

    def test_dates(self):
        day = datetime.date(2026, 12, 6)
        self.assertTrue(run.names_date("Sunday, 6 December", day))
        self.assertTrue(run.names_date("Sun 06 Dec", day))
        self.assertFalse(run.names_date("Saturday, 26 December", day))

    def test_dump_without_windows(self):
        nodes = parse_dump('<hierarchy><node text="a" bounds="[0,-1][10,20]"/></hierarchy>')
        self.assertEqual(("a", (0, -1, 10, 20)), (nodes[0].text, nodes[0].bounds))

    def test_raw_screencap(self):
        for extra in (b"", struct.pack("<I", 1)):
            data = struct.pack("<III", 8, 8, 1) + extra + bytes([100, 100, 100, 255] * 64)
            self.assertEqual(100, mean_brightness(parse_raw_screencap(data), (0, 0, 8, 8)))


if __name__ == "__main__":
    unittest.main()
