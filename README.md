# OneDeck

A tap-to-talk board for Android, for children and adults who cannot rely on
speech. Tap pictures to build a sentence and the phone says it. It works
offline, has no account and no ads, and asks for no permissions.

## How it works

**Boards.** The home board holds 30 core words (I, want, more, stop, help,
what…) and 12 folders of everyday words (food, feelings, people, places…),
in English, Spanish, French and Portuguese. Core words never move, so a hand
learns where "want" is. Each cell is coloured by its kind of word, after the
Fitzgerald key speech therapists teach: people yellow, actions green,
describing words blue, things orange, social words pink, questions purple,
"no" words red, little words grey. Folders are teal and drawn with a tab.

**Talking.** Tapping a word says it and adds it to the message bar; tapping the
bar says the whole sentence. The voice is the phone's own text-to-speech, so it
works offline and people can install better voices in system settings. The
keyboard screen types to speak and keeps saved phrases.

**Editing.** Holding the lock for two seconds unlocks editing, so a child
cannot change their own board by accident. A grown-up can then change any
cell's words, symbol, photo and colour, hide a cell without moving the others,
reorder cells, add words and folders, and open settings. Switching the board
language keeps every cell in place.

**Keeping it safe.** The vocabulary is one JSON file in the app's storage
(`deck/DeckStore.kt`). Every save writes a temporary file, syncs it and renames
it over the old one, and the previous version is kept beside it; if the newest
file ever fails to read, the previous one is used. Settings can save the whole
vocabulary and its photos as a zip anywhere the person likes and restore it
later. Android's own backup also carries the vocabulary to a new phone.

## Code

```
app/src/main/kotlin/com/devbangs/onedeck/
  deck/      model, edits, storage, backups, symbol search, photo import
  speech/    the text-to-speech voice and talk settings
  settings/  menu language and theme
  ui/        talk board, cell editor, symbol picker, keyboard, settings
```

Unit tests cover the edits, the store's recovery, backups (including a
crafted zip that tries to write outside its folder), symbol search, and that
the starter vocabulary and the shipped symbols agree.

## Generated files

Everything under `res/drawable*`, `res/mipmap*`, `ui/theme/Color.kt`,
`res/values*/colors.xml` and `assets/` is written by the scripts in `art/`.
CI runs the first three and fails if their output differs from what is
committed.

| Script | Writes |
| --- | --- |
| `art/gen_theme.py` | the colour scheme and the word-class colours, with contrast checks |
| `art/gen_ui_assets.py` | Phosphor icons and the bundled licence notices |
| `art/gen_icons.py` | launcher and splash icons from `art/source/icon_master.png` |
| `art/gen_symbols.py` | the symbol library and `assets/vocabulary/starter.json` from `art/vocabulary.py` |

`gen_symbols.py` needs the network and cairosvg, so CI does not run it; the
unit tests check its output instead. It fetches pinned releases, so running it
again reproduces the same files.

```bash
pip install -r art/requirements.txt
```

```bash
python3 art/gen_symbols.py
```

## Symbols and credits

Symbols are [Mulberry Symbols](https://mulberrysymbols.org) (Steve Lee,
CC BY-SA 4.0) and [OpenMoji](https://openmoji.org) (CC BY-SA 4.0). Icons are
[Phosphor](https://phosphoricons.com) (MIT) and the typeface is Geist (OFL).
The full notices ship in the app under Settings, About.

## Store listing and privacy

`fastlane/metadata/android/<locale>/` holds the Google Play title, short and
full description for English, Spanish, French and Portuguese, in the layout
fastlane `supply` reads; each fits Play's length limits. Its `images/` folders
hold the phone screenshots (1080×1920), a 10-inch tablet screenshot and the
1024×500 feature graphic. They are rendered from the app itself, in each
language, by `app/src/test/kotlin/com/devbangs/onedeck/StoreShots.kt` under
Robolectric. That run is left out of the normal tests because it downloads an
Android runtime and takes a few minutes:

```bash
./gradlew :app:testDebugUnitTest -Pshots
```

`docs/privacy.html` is the privacy policy the listing links to. It says what
the code does: no account, no ads, no analytics, no internet permission, and
data only in the app's storage, Android's own backup and backup files the
person saves.

## Building

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintDebug
```

OneDeck is published as the next version of the OneDevs listing, so its
application id stays `com.devbangs.onedevs` while the code lives in
`com.devbangs.onedeck`. Debug builds add `.debug` to the id and are labelled
"OneDeck debug", so they install beside the Play build on the same phone.

Release builds are signed with the upload key named in `keystore.properties`
(gitignored, like every `.jks`). The `release` workflow does the same on
GitHub: it writes the key from the repository secrets `UPLOAD_KEYSTORE_BASE64`,
`UPLOAD_STORE_PASSWORD`, `UPLOAD_KEY_ALIAS` and `UPLOAD_KEY_PASSWORD`, builds
the Play bundle and an APK, checks both are signed, and attaches them to the
run as `OneDeck-<version>`. It runs from the Actions tab or on a `v*` tag.
