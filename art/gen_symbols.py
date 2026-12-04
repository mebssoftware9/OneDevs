#!/usr/bin/env python3
"""Render the symbol library and write the starter vocabulary.

Two open symbol sets, both CC BY-SA 4.0, which allows them in a paid app as
long as they are credited and any changed symbol is shared the same way:

  Mulberry Symbols (Steve Lee, mulberrysymbols.org): drawn for AAC, and the
  only open set with a full range of actions ("eat", "wash hands") and adult
  life. Every symbol ships, apart from flags, maps, letters, politics and
  military, and the six the set itself rates as adult anatomy.

  OpenMoji (HfG Schwäbisch Gmünd, openmoji.org): emoji drawn as symbols. Used
  only where Mulberry has no symbol for a core word ("want", "yes", "you") or
  where an emoji reads faster for a child (faces, food, animals).

ARASAAC is not used: its licence is non-commercial.

Both sets are fetched at a pinned release, so running this again reproduces the
same files. It needs the network and cairosvg, so CI does not run it; the unit
tests check instead that every symbol the starter vocabulary names exists.

    pip install -r art/requirements.txt
    python3 art/gen_symbols.py
"""
import csv, io, json, pathlib, re, sys, time, urllib.error, urllib.request
from concurrent.futures import ThreadPoolExecutor

import cairosvg
from PIL import Image

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import vocabulary as V  # noqa: E402

ROOT = pathlib.Path(__file__).resolve().parent.parent
ASSETS = ROOT / "app/src/main/assets"
OUT = ASSETS / "symbols"
CACHE = ROOT / "art/.cache"

MULBERRY = "https://raw.githubusercontent.com/mulberrysymbols/mulberry-symbols/v3.6.1"
OPENMOJI = "https://raw.githubusercontent.com/hfg-gmuend/openmoji/15.1.0/color/svg"
SKIP_CATEGORIES = {"Country Flags", "Country Maps", "Alphabet", "Politics", "Military"}
LANGS = ("en", "es", "fr", "pt")

# A symbol is drawn at about 40dp in a phone's cell and about 100dp in a
# tablet's: 120px at xxhdpi and 200px at xhdpi, where tablets sit. 256px covers
# both with room to spare. 320px looked no different on either and made the
# library a quarter larger, and every megabyte is paid at install by families
# on prepaid data.
SIZE = 256
QUALITY = 80


def fetch(url, dest):
    """Download once into the cache; back off when the host says too many."""
    if dest.exists():
        return dest.read_bytes()
    for attempt in range(6):
        try:
            with urllib.request.urlopen(url, timeout=60) as r:
                data = r.read()
            dest.parent.mkdir(parents=True, exist_ok=True)
            dest.write_bytes(data)
            return data
        except urllib.error.HTTPError as e:
            if e.code not in (429, 500, 502, 503, 504):
                raise
        except (urllib.error.URLError, TimeoutError):
            pass
        time.sleep(2 ** attempt)
    raise RuntimeError(f"could not fetch {url}")


def symbol_id(source, name):
    """A file name Android assets and Kotlin identifiers are both happy with.

    Mulberry marks verbs with ", to": "close_,_to" is the action and "close_to"
    the position. Folding the comma away would give both the same id, so the
    verb keeps a marker of its own.
    """
    slug = re.sub(r"[^a-z0-9]+", "_", name.lower().replace("_,_to", "_verb")).strip("_")
    return f"{source}_{slug}"


def render(svg_bytes):
    png = cairosvg.svg2png(bytestring=svg_bytes, output_width=SIZE)
    im = Image.open(io.BytesIO(png)).convert("RGBA")
    # Square, centred, transparent: the cell draws its own plate behind it.
    if im.size != (SIZE, SIZE):
        im.thumbnail((SIZE, SIZE), Image.LANCZOS)
        canvas = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
        canvas.paste(im, ((SIZE - im.width) // 2, (SIZE - im.height) // 2))
        im = canvas
    buf = io.BytesIO()
    im.save(buf, "WEBP", quality=QUALITY, method=6)
    return buf.getvalue()


def pretty(name):
    """'brush_teeth_,_to' -> 'brush teeth', 'bread_roll_2' -> 'bread roll'."""
    name = re.sub(r"_,_to(_\d+)?$", "", name)
    name = re.sub(r"_\d+$", "", name)
    return name.replace("_-_", " ").replace("_", " ").strip()


# ---------------------------------------------------------------- the starter
def cells_of(rows):
    return [{"id": r[0], "class": r[1], "symbol": r[2],
             "label": dict(zip(LANGS, r[3:7]))} for r in rows]


folders = [{"id": f"folder-{f[0]}", "class": "folder", "symbol": f[1], "opens": f[0],
            "label": dict(zip(LANGS, f[2:6]))} for f in V.FOLDERS]
boards = [{"id": "core", "name": {"en": "Core", "es": "Principal", "fr": "Principal", "pt": "Principal"},
           "cells": cells_of(V.CORE) + folders}]
for f in V.FOLDERS:
    boards.append({"id": f[0], "name": dict(zip(LANGS, f[2:6])), "cells": cells_of(V.BOARDS[f[0]])})

ids = [c["id"] for b in boards for c in b["cells"]]
dupes = {i for i in ids if ids.count(i) > 1}
assert not dupes, f"cell ids must be unique: {sorted(dupes)}"
assert set(V.BOARDS) == {f[0] for f in V.FOLDERS}, "every folder needs a board and every board a folder"
assert len(V.CORE) + len(V.FOLDERS) == V.COLUMNS * 7, "the core board fills seven whole rows"
for b in boards:
    for c in b["cells"]:
        assert all(c["label"][l].strip() for l in LANGS), f"{c['id']} is missing a language"

# ---------------------------------------------------------------- the symbols
CACHE.mkdir(parents=True, exist_ok=True)
info = fetch(f"{MULBERRY}/scripts/data/symbol-info-en.csv", CACHE / "mulberry/symbol-info-en.csv")
rows = list(csv.DictReader(io.StringIO(info.decode("utf-8"))))
library = {}
for r in rows:
    if r["category"] in SKIP_CATEGORIES or r["rated"] not in ("", "0"):
        continue
    sid = symbol_id("m", r["symbol"])
    assert sid not in library, f"two Mulberry symbols share the id {sid}"
    tags = sorted({t for t in (r["tags"] or "").lower().split() if t} | {w.lower() for w in (r["category"] or "").split()})
    library[sid] = {"id": sid, "name": pretty(r["symbol"]), "tags": " ".join(tags),
                    "url": f"{MULBERRY}/EN/{urllib.request.quote(r['symbol'])}.svg",
                    "cache": CACHE / "mulberry" / f"{r['symbol']}.svg", "set": "Mulberry"}

for b in boards:
    for c in b["cells"]:
        src, name = c["symbol"].split(":", 1)
        if src == "m":
            sid = symbol_id("m", name)
            assert sid in library, f"{c['id']}: Mulberry has no symbol {name} in the shipped categories"
        else:
            sid = symbol_id("o", name)
            library.setdefault(sid, {"id": sid, "name": c["label"]["en"], "tags": "",
                                     "url": f"{OPENMOJI}/{name}.svg",
                                     "cache": CACHE / "openmoji" / f"{name}.svg", "set": "OpenMoji"})
        c["symbol"] = sid

OUT.mkdir(parents=True, exist_ok=True)
for stale in OUT.glob("*.webp"):
    if stale.stem not in library:
        stale.unlink()


def build(entry):
    dest = OUT / f"{entry['id']}.webp"
    dest.write_bytes(render(fetch(entry["url"], entry["cache"])))


with ThreadPoolExecutor(max_workers=4) as pool:
    for n, _ in enumerate(pool.map(build, library.values()), 1):
        if n % 250 == 0:
            print(f"  {n}/{len(library)}")

index = [{"id": e["id"], "name": e["name"], "tags": e["tags"], "set": e["set"]}
         for e in sorted(library.values(), key=lambda e: (e["name"].lower(), e["id"]))]
(OUT / "index.json").write_text(json.dumps(index, ensure_ascii=False, separators=(",", ":")) + "\n")

(ASSETS / "vocabulary").mkdir(parents=True, exist_ok=True)
(ASSETS / "vocabulary/starter.json").write_text(
    json.dumps({"version": 1, "columns": V.COLUMNS, "home": "core", "boards": boards},
               ensure_ascii=False, indent=1) + "\n")

total = sum(p.stat().st_size for p in OUT.glob("*.webp"))
print(f"wrote {len(library)} symbols ({total / 1e6:.1f} MB), {len(boards)} boards, {len(ids)} cells")
