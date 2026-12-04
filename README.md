# LivreCat

LivreCat (formerly MyEbookApp) is a personal Android ebook reader and library. It is built for one
reader's shelves rather than as a store product: the library lives on the
device, there is no account, and there is no analytics.

Stable release: **1.30.3** (Android 8.0 or later, arm64-v8a).
1.30.3 adds **in-book text correction**: select a passage in an EPUB and choose
**Fix text…** to correct it inside the file, or **Fix text in this book…** to
replace a word everywhere it appears, including deleting it. Only the words
change — styles, images, chapters and the table of contents are untouched — and
the book reopens in one tap afterwards.
1.29.2 puts the words of a two-column PDF back into reading order, so a
selection no longer jumps into the other column.
1.29.1 fixes the action row in a book's details, where the Highlights label
wrapped and stretched its button.
1.29.0 lets a PDF selection be stretched: long press a word, then drag, and the
range grows from there with a handle at each end. Saving a passage is now
called **Highlight** rather than Quote, with the list following suit.
1.28.3 makes PDF word selection exact: when a line's spaces are real glyphs,
the reader splits on them instead of measuring the gaps between words, which in
such files are almost zero. The installed version now sits at the bottom of the
side menu. 1.28.2 widened the threshold ladder for PDF word splitting, for files whose lines
are drawn whole and whose letters are spaced widely enough that the earlier
thresholds sat above the word gaps; it also logs the gap measurements when a
long press still catches more than a word. 1.28.1 fixed files whose font
declares a wide, or no, space width.
1.28.0 adds **Use PDF titles**, an opt-in setting that reads a PDF's own title
and author instead of naming it after the file, with a re-read action for PDFs
already imported and a filter that ignores values which are only a file name or
a program's placeholder. 1.27.0 adds **Go to page** to the PDF reader, reached by tapping the page
counter, which accepts a page number or the book's own label (`A98`, `xii`);
and fixes PDF word selection in files that store a whole line as one run with
no spaces, where a long press selected the line instead of a word and a
single-word quote was impossible. 1.26.2 stops duplicate quotes properly,
matching passages by chapter, text and position rather than by the raw locator,
and can clean up copies made earlier.
1.26.1 chose the highlight colour while saving.
1.26.0 gave each saved passage its own highlight colour, in EPUBs and PDFs.
1.25.0 drew saved EPUB passages in the page text, so quotes are visible where
they were made. 1.24.0 showed a PDF's own page labels and drew saved PDF
passages as highlights.
1.23.4 brought the user guide up to date; 1.23.3 removed the cursive typeface;
1.23.2 named the update download destination and pointed it at GitHub. 1.23.0 added reading statistics, notes on saved
passages, and an on-demand full text index so the library can be searched inside
the books themselves; the drawer groups series, tag and publisher browsing under
"Browse by", and searching inside books is offered from the library search field.

Installed as **`io.github.LastHope1984.myebookapp`**.

**Migrating from 1.20.x:** the package name changed, so Android treats this as a
different app and will not install it over the old one. Back up in the old app,
install this build, restore that backup, then re-add your folders with **Choose
folder** (Android grants folder permission per package) and uninstall the old
app. The old `v1.20.1` release and its APK stay available as a fallback.

Every release is listed in [CHANGELOG.md](CHANGELOG.md).

## Features

### Library

- Scan folders and their subfolders through Android's folder picker, with a
  foreground service so scans can continue in the background. Pause, resume or
  stop from the scan banner.
- Add one or more files with **Add File**, or open EPUB, CBZ, CBR, PDF, MOBI or
  AZW3 files from a file manager, Downloads or another app. A visible copy is
  also saved in `Downloads/MyEbookApp`.
- Search an on-device index of title, author, publisher, series and tags.
  Search needs at least two letters.
- An A–Z index rail on the right edge of shelves with 100 or more books in
  Title or Author order: tap or drag a letter to jump, with `#` for numbers
  and symbols.
- Cover grid or detailed list, sorted by title, author or recently opened, with
  an arrow to reverse the order. The menu groups shelves into collapsible
  sections.
- Favorites, To Read / Reading / Finished shelves and custom shelves.
- Built-in shelves: **Comics (CBR/CBZ)**, **PDF** and **Not in a custom
  shelf**.
- Edit metadata and covers locally, or look for matching editions online.
- Remove a book and it stays removed: folder scans skip it until you restore
  it in Settings, under Removed books.
- Clean duplicate library entries (same file name and size), keeping the most
  recently used copy; files are not deleted.
- Back up the library, covers and settings to a `.zip`, optionally including
  the book files the app owns; restore replaces the library after confirmation.
- Activity log, storage summary, temporary-cache cleanup and converted-original
  visibility.

### Reading

- **EPUB** through the Readium Kotlin Toolkit: saved position and progress,
  table of contents, in-book search, rotation, and appearance controls for
  theme, font, size, spacing and margins. The OpenDyslexic, Accessible DfA and
  iA Writer Duospace fonts are included.
- **Fix text in a book** (EPUB): correct a typo or a mangled OCR word in the
  book itself, or replace it everywhere, without touching the markup. Leave the
  replacement empty to delete the text. Make a backup first: the book is edited
  in place.
- **Highlights**: select a passage in an EPUB or PDF and keep it with its
  chapter, date and colour. In a PDF, drag after the long press to stretch the
  selection over several words. Open the book's details to read, copy, share,
  reopen or delete saved passages; highlights travel in backups.
- **Read aloud** with the phone's text-to-speech engine, including a media
  notification with Play/Pause/Stop and page following while the voice reads.
- **CBZ and CBR comics**: page swiping, tap zones, pinch and double-tap zoom
  with panning, a page slider, and a remembered right-to-left mode for manga.
  ComicInfo.xml metadata and the first page as cover are used when present.
- **PDF**: page rendering through Android's `PdfRenderer`, plus a selectable
  text layer through PDFBox for copy, dictionary lookup, offline translation,
  read-aloud and whole-document search. Scanned PDFs without a text layer keep
  the page controls and hide the text actions.
- **PDF titles** (off by default): read the title and author a PDF carries in
  its own metadata, filtered against file names and placeholder values.
- **Offline translation** (arm64 build): install language packs from Settings
  and translate selected text or a whole EPUB. The original book is kept and a
  translated copy is added.
- Dictionary lookup for selected words, using online sources.
- Share a book, or prepare a Send to Kindle email for you to review and send.
- Delete the app's own copy of an imported or converted book; source files in
  your folders are never deleted.

### Conversion

- Convert MOBI, AZW, AZW3 and PRC files to EPUB with libmobi. Conversion
  quality depends on the source; encrypted or DRM-protected files are refused.
- Converted EPUBs go to app storage by default. **Choose folder** in Settings
  picks another folder; **Use app storage** returns to app storage. If the
  chosen folder is unavailable, the EPUB is saved in app storage instead.
- Successfully converted originals are hidden by default, not deleted.

## Supported files

| Format | What the app does |
| --- | --- |
| EPUB | Opens in the reader. |
| CBZ | Opens as a comic. |
| CBR | Opens as a comic; ZIP-based CBR files use the ZIP reader. |
| PDF | Opens as pages, with text features when the PDF has a text layer. |
| MOBI, AZW, AZW3, PRC | Added to the library and offered conversion to EPUB. |

The folder scanner ignores other formats and hidden folders. EPUB, comic and
PDF compatibility varies between files.

## Install

Prebuilt APKs are debug-signed and published in two places:

- Latest on GitHub:
  <https://github.com/LastHope84/MyEbookApp/releases/download/latest/MyEbookApp-latest.apk>
- Latest on the project server:
  <https://rhealyn.clodhost.com/downloads/MyEbookApp-latest.apk>
- GitHub Actions also keeps each build as the `MyEbookApp-debug-apk` artifact
  for 14 days: <https://github.com/LastHope84/MyEbookApp/actions/workflows/build.yml>

The signing keystore is not in this repository, and neither is its password: CI
restores the keystore from a `KEYSTORE_BASE64` secret and reads the password from
`KEYSTORE_PASSWORD`, passed to Gradle as `MYEBOOKAPP_KEYSTORE_PASSWORD`. A build
without either is unsigned rather than failing, so contributors can still compile.

Android only accepts an update when the signing certificate matches the
installed app. Uninstalling to switch signatures can delete the library,
progress and app-private files, so make a backup first.

## Publishing a release

The version lives in `version.properties` (`versionCode`, `versionName`), which is
committed. Bump both there when preparing a release; it used to come from the CI
run counter, which made version numbers depend on CI history. `-PversionCode=` and
`-PversionName=` override it for a one-off build.
A release is published in three places, and all three must agree:

1. **APK on the project server** — `/var/www/rhealyn.clodhost.com/public/downloads/`
   - `MyEbookApp-latest.apk` — the build itself
   - `update.json` — what the app's "Check for updates" reads once a day:
     ```json
     {"versionName":"1.23.2","versionCode":339,"url":"https://github.com/LastHope84/MyEbookApp/releases/download/v1.23.2/MyEbookApp-v1.23.2.apk","builtAt":"2026-12-01T21:00:00Z"}
     ```
     `url` should point at the GitHub release asset, not this server: a download
     from an unfamiliar domain is what a careful reader refuses. The server copy
     is kept as a mirror for anyone who prefers it.
     `versionCode` must be higher than the installed one or the app will not
     offer the update. Both files must be readable by `www-data`.
2. **GitHub** — `main` plus a `vX.Y.Z` tag on the commit that marks the release
   stable, and the `latest` release asset built by the CI workflow.
3. **This repository** — a `CHANGELOG.md` entry and the "Stable release" line at
   the top of this README.

To mark a build as stable, on the server:

```sh
cd ~/projects/MyEbookApp
# confirm the APK and update.json on the server match this version first
git commit -am "Mark X.Y.Z as the stable release"
git tag vX.Y.Z
git push origin main && git push origin vX.Y.Z
```

The working tree, the served `update.json` and the pushed tag are the three
things a future session should check first when asked about release state.

## Experimental rename build

The installed identity can be overridden without touching the Kotlin namespace,
so a test build installs beside the stable app:

```sh
./gradlew assembleRelease -PfoxletAar=… -PappId=io.github.LastHope1984.myebookapp -PappLabel="MyEbookApp (test)"
```

In CI, run the **Build APK** workflow manually and set `app_id` and `app_label`.
Such a build never overwrites the `latest` release asset. The current test APK
is served at <https://rhealyn.clodhost.com/downloads/MyEbookApp-test.apk>.

It exists to prove that a backup taken by `com.example.myebookapp` restores
correctly into a different package: `BackupPaths.rebase()` re-roots any stored
path containing `/files/` at the restoring app's `filesDir`, so covers,
imported books and the removed-books list must survive the rename.

Confirmed on-device: the library, covers, favorites, progress and removed books
all come back after restoring into the renamed package. **Folder access does
not**, and cannot: Android grants persisted SAF permissions per package, so the
renamed app starts without the folder permission and the first scan stops with
`Permission Denial: opening provider … ExternalStorageProvider`. Pick the folder
again with **Choose folder** in Settings and rescan. This is the same limitation
as moving to a new phone, not a backup defect.

## Build from source

The CI workflow is the reference build. It uses:

- JDK 17
- Gradle 8.13
- Android SDK 35 (36 for the offline-translation build)
- Android NDK 26.1.10909125
- CMake 3.22.1 or newer

The repository includes the Gradle wrapper (8.13), so no separate Gradle
install is needed. It does not include libmobi: fetch v0.12 and build the normal
(no offline translation) debug APK with:

```sh
git clone --depth 1 --branch v0.12 https://github.com/bfabiszewski/libmobi.git app/src/main/cpp/libmobi
cp app/src/main/cpp/config.h app/src/main/cpp/libmobi/config.h
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/`.

The published arm64 build also compiles Foxlet Translate 0.5.0 from the pinned
commit `0eff2a15032362115848a496ce1df8ed9fc68650` and passes the resulting AAR
with `-PfoxletAar=/path/to/foxlet-release.aar`. Without that property the app
builds with a fail-closed translation stub (`app/src/nofoxlet`).

Source-level regression tests live in `tests/` and need only Python 3:

```sh
python3 -m unittest discover -s tests
```

## Project layout

```text
app/src/main/java/          Library, readers, conversion, backup and settings
app/src/main/cpp/           JNI wrapper and CMake build for libmobi
app/src/foxlet/             Real offline-translation runtime (arm64 build)
app/src/nofoxlet/           Fail-closed translation stub (normal build)
app/src/main/res/           Icons and Android resources
docs/USER_GUIDE.md          User guide (also available inside the app)
licenses/                   Full third-party licence texts
tests/                      Python source-level regression tests
```

## Privacy

- Library records, reading progress, favorites, shelves and settings are stored
  on the device. The app has no account and sends no telemetry.
- Files added with Add File or opened from another app are copied into app
  storage and also saved in `Downloads/MyEbookApp`, so you can find them outside
  the app.
- Online metadata lookup sends the title and author you enter to catalogue
  services. Dictionary lookups send the selected word to online sources.
- Language packs are downloaded from the model provider only when you choose
  them; translation itself runs on the device.
- Sharing hands the file to the app you choose. Send to Kindle prepares an
  email for you to review and send; the app does not send it.
- A backup file contains library details, settings and your Kindle email
  address. Keep it somewhere safe.

## Limitations

- Some EPUBs may not open correctly, and conversion quality depends on the
  source file.
- PDF text features need a PDF with a real text layer.
- A PDF's own title and author are only as good as whoever made the file, which
  is why reading them is a setting rather than the default.
- Offline translation is only in the arm64 build and needs downloaded language
  packs.
- Restore replaces the library on the device. Books added after the backup are
  removed from the library, though their files are not deleted.
- Folder access depends on Android's persisted permission. On a new phone,
  re-add the folder and rescan.
- Aggressive battery settings, especially on MIUI/HyperOS, can stop background
  scans. Allow notifications and remove battery restrictions for the app.

## Licence

Copyright (c) 2026 LastHope84.

MyEbookApp's own code is free software: you can redistribute it and/or modify
it under the terms of the **GNU General Public License, version 3 or later**
([LICENSE](LICENSE)). Derivative works must stay under the same licence and
make their source available.

CBR support uses junrar under the UnRAR licence, which is free to use but not
GPL-compatible. An additional permission under GPLv3 section 7 allows the
combination; see [LICENSE-EXCEPTION.md](LICENSE-EXCEPTION.md). A build without
junrar and CBR support would be strictly GPL-only.

Third-party components keep their own licences, including libmobi
(LGPL-3.0-or-later), Readium (BSD-3-Clause), Apache PDFBox (Apache-2.0),
Foxlet Translate (MIT), Mozilla translation models (MPL-2.0), and the bundled
fonts (SIL OFL 1.1). See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) and
the [`licenses/`](licenses/) directory for details.

## Credits

MyEbookApp is a personal project by LastHope84, built with Claude (Anthropic).

Thanks to the libmobi, Readium, PDFBox, junrar, Foxlet, Bergamot, Marian and
Mozilla translations projects, and to the font authors.
