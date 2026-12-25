"""Finds and taps harf's keys.

`adb shell input text` skips the keyboard, so every character here is a tap on a key. Key
positions come from the harf_qwerty grid (10 / 9 / shift + 7 + delete / bottom row). The grid is
never trusted blindly: it is checked by typing and reading the text field back, and if that fails
the row heights are found by tapping down one column.
"""

ROWS = ("qwertyuiop", "asdfghjkl", "zxcvbnm")
ROW_LEFT = (0.0, 0.05, 0.15)
KEY_WIDTH = 0.1

# One column whose taps name their row: t, g, v and space are all at 47% of the width.
PROBE_X = 0.47
PROBE_ROW = {"5": -1, "t": 0, "g": 1, "v": 2, " ": 3}

PANGRAM_CHECK = "tgvqpalzm"


def key_position(char, rect, row_centers):
    left, _, right, _ = rect
    width = right - left
    if char == " ":
        return left + width * 0.5, row_centers[3]
    for row, letters in enumerate(ROWS):
        col = letters.find(char)
        if col >= 0:
            x = left + width * (ROW_LEFT[row] + KEY_WIDTH * (col + 0.5))
            return x, row_centers[row]
    raise KeyError(f"no key for {char!r} in the letter grid")


def even_rows(rect, count):
    """Centers of the last four of `count` equal rows (a fifth, on top, is a number row)."""
    _, top, _, bottom = rect
    height = (bottom - top) / count
    return [top + height * (i + 0.5) for i in range(count)][-4:]


def rows_from_probe(samples):
    """Row centers from [(y, typed character)], or None unless all four rows were seen."""
    seen = {}
    for y, char in samples:
        row = PROBE_ROW.get(char.lower())
        if row is not None and row >= 0:
            seen.setdefault(row, []).append(y)
    if set(seen) != {0, 1, 2, 3}:
        return None
    centers = [sum(seen[r]) / len(seen[r]) for r in range(4)]
    # The probe stops at the first space, so work out the bottom row from the others.
    centers[3] = max(centers[3], centers[2] + (centers[2] - centers[0]) / 2)
    return centers


def keyboard_nodes(nodes, package):
    """Nodes of the keyboard's own window: harf's window that has the suggestion strip."""
    strips = [n for n in nodes if n.res.endswith("ActionBar") and n.package == package]
    fields = {n.window for n in nodes if n.cls.endswith("EditText")}
    windows = {n.window for n in strips} - fields
    return [n for n in nodes if n.window in windows], strips[-1] if strips and windows else None


def key_area_candidates(ime_nodes, strip, screen):
    """Rectangles below the strip that could hold the keys, most likely first."""
    width, height = screen
    top = strip.bounds[3]
    found = []
    for n in ime_nodes:
        l, t, r, b = n.bounds
        if r - l >= width * 0.8 and t >= top - 10 and height * 0.12 < b - t < height * 0.6:
            if n.bounds not in found:
                found.append(n.bounds)
    found.sort(key=lambda r: (r[1], r[3]))
    return found


class Keyboard:
    """Types by tapping. `field` reads the text field, `reset` empties it."""

    def __init__(self, device, package, screen, field, reset):
        self.device = device
        self.package = package
        self.screen = screen
        self.field = field
        self.reset = reset
        self.rect = None
        self.rows = None
        self.strip = None

    def press(self, text):
        self.device.tap_all([key_position(c, self.rect, self.rows) for c in text])
        self.device.wait(0.8)

    def hold(self, char, ms=900):
        self.device.hold(*key_position(char, self.rect, self.rows), ms)
        self.device.wait(0.5)

    def _verify(self, rect, rows):
        self.rect, self.rows = rect, rows
        self.reset()
        # Letters outside the grid could hit anything, so stop at the first wrong one.
        self.press("t")
        if self.field().lower() != "t":
            return False
        self.press(PANGRAM_CHECK[1:])
        return self.field().lower() == PANGRAM_CHECK

    def _probe(self, top, bottom, left, right):
        """Taps down one column and notes what each height types."""
        x = left + (right - left) * PROBE_X
        self.reset()
        samples, before = [], self.field()
        step = (bottom - top) / 22
        for i in range(22):
            y = top + step * (i + 0.5)
            self.device.tap(x, y)
            self.device.wait(0.4)
            after = self.field()
            if after != before and after:
                samples.append((y, after[-1]))
                if after[-1] == " ":
                    break
            before = after
        return samples

    def calibrate(self):
        """Returns a short description of how the keys were found, or raises RuntimeError."""
        self.reset()
        nodes = self.device.dump()
        ime, self.strip = keyboard_nodes(nodes, self.package)
        width, height = self.screen
        if self.strip:
            candidates = key_area_candidates(ime, self.strip, self.screen)
            top = self.strip.bounds[3]
        else:
            candidates, top = [], int(height * 0.6)
        for rect in candidates[:3]:
            for count in (4, 5):
                if self._verify(rect, even_rows(rect, count)):
                    return f"{count} even rows in {rect}"

        rect = candidates[0] if candidates else (0, top, width, height)
        samples = self._probe(top, rect[3], rect[0], rect[2])
        rows = rows_from_probe(samples)
        if rows and self._verify(rect, rows):
            return f"rows found by tapping, at y = {[round(r) for r in rows]}"
        self.rect = self.rows = None
        raise RuntimeError(
            f"could not find the letter keys (strip {self.strip and self.strip.bounds}, "
            f"areas {candidates[:3]}, probe {samples})")

    def strip_items(self):
        """Nodes with a label inside the suggestion strip right now."""
        ime, strip = keyboard_nodes(self.device.dump(), self.package)
        if not strip:
            return []
        self.strip = strip
        _, top, _, bottom = strip.bounds
        return [n for n in ime if n.label and top <= n.center[1] <= bottom and n.width > 0]
