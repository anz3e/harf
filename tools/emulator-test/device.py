"""Small wrapper around adb: UI dumps, taps and screenshots. Standard library only."""

import re
import subprocess
import time
import xml.etree.ElementTree as ET

DUMP_PATH = "/data/local/tmp/harf-ui.xml"


class Node:
    """One node of a uiautomator dump."""

    def __init__(self, attrs, window):
        self.text = attrs.get("text", "")
        self.desc = attrs.get("content-desc", "")
        self.cls = attrs.get("class", "")
        self.package = attrs.get("package", "")
        self.res = attrs.get("resource-id", "")
        self.focused = attrs.get("focused") == "true"
        self.window = window
        nums = [int(n) for n in re.findall(r"-?\d+", attrs.get("bounds", ""))]
        self.bounds = tuple(nums) if len(nums) == 4 else (0, 0, 0, 0)

    @property
    def label(self):
        return self.text or self.desc

    @property
    def width(self):
        return self.bounds[2] - self.bounds[0]

    @property
    def height(self):
        return self.bounds[3] - self.bounds[1]

    @property
    def center(self):
        return ((self.bounds[0] + self.bounds[2]) // 2, (self.bounds[1] + self.bounds[3]) // 2)


def parse_dump(xml_text):
    """Returns all nodes of a dump, with or without --windows."""
    root = ET.fromstring(xml_text)
    windows = list(root.iter("window")) or [root]
    return [Node(n.attrib, i) for i, w in enumerate(windows) for n in w.iter("node")]


def parse_raw_screencap(data):
    """Splits `screencap` raw output into (width, height, pixel bytes), 4 bytes a pixel."""
    width = int.from_bytes(data[0:4], "little")
    height = int.from_bytes(data[4:8], "little")
    size = width * height * 4
    # The header is 12 bytes, or 16 where the colour space is included.
    header = len(data) - size
    if width <= 0 or height <= 0 or header not in (12, 16):
        raise ValueError("unexpected screencap format")
    return width, height, data[header:]


def mean_brightness(raw, rect):
    """Average brightness (0-255) of a rectangle, from a sample of its pixels."""
    width, height, px = raw
    left, top, right, bottom = rect
    total = count = 0
    for y in range(max(0, top), min(height, bottom), 7):
        for x in range(max(0, left), min(width, right), 7):
            i = (y * width + x) * 4
            total += px[i] + px[i + 1] + px[i + 2]
            count += 3
    return total / count if count else 0.0


class Device:
    def adb(self, *args, timeout=60, check=True, text=True):
        p = subprocess.run(["adb", *args], capture_output=True, timeout=timeout)
        out = p.stdout.decode("utf-8", "replace") if text else p.stdout
        if check and p.returncode != 0:
            err = p.stderr.decode("utf-8", "replace").strip()
            raise RuntimeError(f"adb {' '.join(args[:4])} failed ({p.returncode}): {err or out}")
        return out

    def shell(self, command, **kw):
        return self.adb("shell", command, **kw)

    def install(self, apk):
        # -t: builds limited to one processor type can be marked test-only.
        return self.adb("install", "-r", "-t", "-g", apk, timeout=300)

    def wait(self, seconds):
        time.sleep(seconds)

    def dump(self, tries=4):
        """UI tree of every window, the keyboard's included. uiautomator fails now and then."""
        problem = ""
        for _ in range(tries):
            out = self.shell(
                f"rm -f {DUMP_PATH}; uiautomator dump --windows {DUMP_PATH} 2>&1; cat {DUMP_PATH}",
                check=False)
            start = out.find("<?xml")
            if start < 0:
                start = out.find("<hierarchy")
            if start >= 0:
                try:
                    nodes = parse_dump(out[start:])
                    if nodes:
                        return nodes
                    problem = "empty UI dump"
                except ET.ParseError as e:
                    problem = f"bad XML: {e}"
            else:
                problem = out.strip()[:200]
            self.wait(1)
        raise RuntimeError(f"uiautomator dump failed: {problem}")

    def tap(self, x, y):
        self.shell(f"input tap {int(x)} {int(y)}")

    def tap_all(self, points):
        """Taps a list of points inside one adb call, so the gaps between them stay short."""
        if not points:
            return  # an empty `adb shell` would open an interactive shell and hang
        self.shell("; sleep 0.08; ".join(f"input tap {int(x)} {int(y)}" for x, y in points),
                   timeout=120)

    def hold(self, x, y, ms=900):
        self.shell(f"input swipe {int(x)} {int(y)} {int(x)} {int(y)} {ms}")

    def pointer(self, action, x, y):
        self.shell(f"input motionevent {action} {int(x)} {int(y)}")

    def scroll_down(self, width, height):
        x = width // 2
        self.shell(f"input swipe {x} {int(height * 0.7)} {x} {int(height * 0.3)} 400")

    def png(self):
        return self.adb("exec-out", "screencap", "-p", text=False)

    def raw_screen(self):
        return parse_raw_screencap(self.adb("exec-out", "screencap", text=False))

    def screen_size(self):
        found = re.findall(r"(\d+)x(\d+)", self.shell("wm size"))
        return tuple(int(n) for n in found[-1])
