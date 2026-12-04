#!/usr/bin/env python3
"""Generate in-app icons and the bundled licence notices.

Phosphor icons (MIT, phosphor-icons/core) are fetched as SVG and transcoded to
VectorDrawable: single path, 256 viewBox, no transforms, so the conversion is
lossless. The symbols on the board itself come from art/gen_symbols.py.
"""
import pathlib, re, time, urllib.error, urllib.request

ROOT = pathlib.Path(__file__).resolve().parent.parent
RES = ROOT / "app/src/main/res"
BASE = "https://raw.githubusercontent.com/phosphor-icons/core/main/assets"
ICONS = {
    # The talk screen. Bold throughout: every one of these is a control, and
    # none has a selected state for a fill weight to carry.
    "speaker-high": ("bold",), "backspace": ("bold",), "x": ("bold",),
    "house": ("bold",), "caret-left": ("bold",), "keyboard": ("bold",),
    "lock-simple": ("bold",), "gear-six": ("bold",), "check": ("bold",),
    # Editing a board.
    "plus": ("bold",), "folder-simple-plus": ("bold",), "trash": ("bold",),
    "image": ("bold",), "magnifying-glass": ("bold",), "eye-slash": ("bold",),
    "pencil-simple": ("bold",),
    # The keyboard's saved phrases.
    "bookmark-simple": ("bold",),
    # Settings rows: a caret that opens a row and one that closes it, and one
    # mark per row.
    "caret-right": ("bold",), "caret-up": ("bold",),
    "waveform": ("bold",), "translate": ("bold",), "moon": ("bold",),
    "chat-circle-text": ("bold",), "floppy-disk": ("bold",), "clock-counter-clockwise": ("bold",),
    "arrow-counter-clockwise": ("bold",), "shield-check": ("bold",),
    "info": ("bold",), "scroll": ("bold",),
    # Trying a voice. Filled: a play triangle in outline reads as a hollow
    # button at 18dp.
    "play": ("fill",),
}

# Glyphs that point somewhere. In a right-to-left layout everything else on
# the screen mirrors and these would keep pointing the wrong way. autoMirrored
# is the framework flipping them, which is cheaper and more correct than
# shipping a second drawable. caret-up points up in every language and does
# not turn.
AUTO_MIRRORED = {"caret-left", "caret-right", "backspace"}


def fetch(url):
    for attempt in range(6):
        try:
            with urllib.request.urlopen(url, timeout=30) as r:
                assert r.status == 200, f"{url} -> {r.status}"
                return r.read().decode()
        except urllib.error.HTTPError as e:
            if e.code not in (429, 500, 502, 503, 504):
                raise
        except (urllib.error.URLError, TimeoutError):
            pass
        time.sleep(2 ** attempt)
    raise RuntimeError(f"could not fetch {url}")


def to_vector(svg, name, mirror=False):
    vb = re.search(r'viewBox="0 0 ([\d.]+) ([\d.]+)"', svg)
    assert vb, f"{name}: no viewBox"
    paths = re.findall(r'<path[^>]*\sd="([^"]+)"', svg)
    assert paths, f"{name}: no path data"
    assert "<linearGradient" not in svg and "transform=" not in svg, f"{name}: unsupported SVG feature"
    body = "".join(
        f'    <path\n        android:fillColor="#FFFFFFFF"\n        android:pathData="{p}" />\n'
        for p in paths)
    mirrored = '\n    android:autoMirrored="true"' if mirror else ""
    return (f'<!-- Phosphor Icons (MIT) - phosphor-icons/core - {name} -->\n'
            f'<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            f'    android:width="24dp"\n'
            f'    android:height="24dp"\n'
            f'    android:viewportWidth="{vb.group(1)}"\n'
            f'    android:viewportHeight="{vb.group(2)}"{mirrored}>\n{body}</vector>\n')


out = RES / "drawable"
out.mkdir(parents=True, exist_ok=True)
wanted = set()
for icon, weights in ICONS.items():
    for weight in weights:
        suffix = "" if weight == "bold" else "_fill"
        src = f"{icon}-{weight}"
        xml = to_vector(fetch(f"{BASE}/{weight}/{src}.svg"), f"{weight}/{src}",
                        mirror=icon in AUTO_MIRRORED)
        name = f"ic_{icon.replace('-', '_')}{suffix}.xml"
        (out / name).write_text(xml)
        wanted.add(name)
# An icon taken off the list goes from the app too, rather than lingering as
# an unused resource that lint then fails the build over.
for stale in out.glob("ic_*.xml"):
    if stale.name not in wanted:
        stale.unlink()
print(f"wrote {len(wanted)} Phosphor vector drawables")

# Third-party notices, gathered into one asset the app can show.
#
# Every licence here requires it. The OFL says the font's notice travels with
# it, MIT says its notice ships in all copies, and CC BY-SA asks for the
# symbols' authors and licence to be credited wherever they are shown.
notices = sorted((ROOT / "art/licenses").glob("*.txt"))
assert notices, "no licence files to bundle"
assets = ROOT / "app/src/main/assets"
assets.mkdir(parents=True, exist_ok=True)
(assets / "licenses.txt").write_text(
    "\n\n".join(f"{f.stem}\n\n{f.read_text().strip()}" for f in notices) + "\n")
print(f"bundled {len(notices)} licence notices: {', '.join(f.stem for f in notices)}")
