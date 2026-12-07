# LivreCat

**A personal ebook reader for Android.** EPUB, PDF, CBZ and CBR, on your own shelves, with no
account and no analytics — the library lives on the device and nowhere else.

[![Release](https://img.shields.io/github/v/release/LastHope84/MyEbookApp?label=release&color=7E22CE)](https://github.com/LastHope84/MyEbookApp/releases/latest)
[![Build](https://github.com/LastHope84/MyEbookApp/actions/workflows/build.yml/badge.svg)](https://github.com/LastHope84/MyEbookApp/actions/workflows/build.yml)
[![Licence](https://img.shields.io/badge/licence-GPL--3.0--or--later-blue)](LICENSE)
[![Platform](https://img.shields.io/badge/platform-Android%208%2B-3DDC84)](https://developer.android.com)

Formerly **MyEbookApp**. Stable release: **1.34.7** — Android 8.0 or later, arm64-v8a. The package
is unchanged, so it installs over earlier builds as an ordinary update.

## Download

- **GitHub**: <https://github.com/LastHope84/MyEbookApp/releases/latest>
- **Mirror**: <https://rhealyn.clodhost.com/downloads/LivreCat-latest.apk>

The APK is signed with the project keystore, so it installs over any earlier build of the same
package. Android refuses an update whose signing certificate differs; if that ever happens, back up
before uninstalling, because an uninstall takes the library with it.

Every release is listed in [CHANGELOG.md](CHANGELOG.md); the reader's own guide is
[docs/USER_GUIDE.md](docs/USER_GUIDE.md) and is also available inside the app.

## What it does

### Reading

- **EPUB** through the Readium Kotlin Toolkit: saved position, table of contents, in-book search,
  and appearance controls for theme, font, size, spacing and margins — including a **double-page**
  view for wide screens. OpenDyslexic, Accessible DfA and iA Writer Duospace are bundled.
- **PDF** pages through Android's `PdfRenderer`, with a selectable text layer from PDFBox for copy,
  dictionary lookup, translation, read-aloud and whole-document search. **Double page**, **page
  rotation** for sideways scans (remembered per book), and a screen-orientation choice.
- **CBZ and CBR comics**: swiping, tap zones, pinch and double-tap zoom, a page slider and a
  remembered right-to-left mode for manga.
- **Highlights** with colours, notes and a place to reopen them; drag to stretch a PDF selection.
- **Read aloud** through any installed speech engine — Google's, **SherpaTTS**, Piper-based ones —
  with a media notification and page following. Engines that offer languages instead of voices are
  handled, and an engine that accepts text and stays silent is reported rather than waited on.
- **Go to page** accepts a page number or the book's own label (`A98`, `xii`).
- Dictionary lookup, offline translation into a separate copy, and Send to Kindle by email.

### The book itself

- **Fix text in a book**: correct a typo or a mangled OCR word in the EPUB itself, without touching
  its markup.
- **Stylesheets**: edit the book's own CSS, with a check before saving that refuses anything that
  would not parse, and a **generic stylesheet** — the repair Sigil and Calibre offer — that writes a
  plain readable baseline and links it into every chapter.
- **Chapters**: see the spine as the reader meets it, remove a document, reorder the book.
- **Metadata and covers** written into the EPUB, so the corrected file is the one you keep.

### Library

- Folder scanning with a background service, **Add File**, or opening a book from any file manager.
- Search titles, authors, publishers, series and tags; full-text search inside books on demand.
- Cover grid or detailed list, favourites, read/to-read/finished shelves, custom shelves, and an
  A–Z rail for large shelves.
- Duplicate cleanup, a removed-books list that stays removed, reading statistics and an activity log.
- Backup and restore to a `.zip`, optionally including the book files the app owns.
- **MOBI, AZW, AZW3 and PRC** converted to EPUB with libmobi; encrypted files are refused.

## Supported files

| Format | What the app does |
| --- | --- |
| EPUB | Opens in the reader. |
| CBZ | Opens as a comic. |
| CBR | Opens as a comic; ZIP-based CBR files use the ZIP reader. |
| PDF | Opens as pages, with text features when the PDF has a text layer. |
| MOBI, AZW, AZW3, PRC | Added to the library and offered conversion to EPUB. |

The folder scanner ignores other formats and hidden folders. Compatibility varies between files.

## Privacy

- Library records, progress, shelves and settings stay on the device. No account, no telemetry.
- Books added with Add File or opened from another app are copied into app storage and also saved in
  `Downloads/MyEbookApp`, so they can be found outside the app.
- Online metadata lookup sends the title and author you enter; dictionary lookup sends the selected
  word. Translation runs on the device after a language pack is downloaded on request.
- A backup file contains library details, settings and your Kindle email address. Keep it safe.

## Limitations

- Some EPUBs do not open correctly, and conversion quality depends on the source.
- PDF text features need a real text layer; a scanned PDF keeps the page controls and hides the rest.
- Offline translation ships only in the arm64 build and needs downloaded language packs.
- Restore replaces the library on the device; books added afterwards leave the library but their
  files are not deleted.
- Folder access is a per-package Android permission: on a new phone, re-add the folder and rescan.
- Aggressive battery settings (especially MIUI/HyperOS) can stop background scans.

**Coming from 1.20.x:** the package name changed at 1.21, so Android treats it as a different app.
Back up in the old app, install this build, restore that backup, then re-add your folders and
uninstall the old one. The `v1.20.1` release stays available as a fallback.

## Build from source

The CI workflow is the reference build: JDK 17, Gradle 8.13, Android SDK 35 (36 for the
offline-translation build), NDK 26.1.10909125, CMake 3.22.1+. The Gradle wrapper is included;
libmobi is not, so fetch it first:

```sh
git clone --depth 1 --branch v0.12 https://github.com/bfabiszewski/libmobi.git app/src/main/cpp/libmobi
cp app/src/main/cpp/config.h app/src/main/cpp/libmobi/config.h
./gradlew assembleDebug
```

The published arm64 build also compiles Foxlet Translate 0.5.0 from the pinned commit
`0eff2a15032362115848a496ce1df8ed9fc68650` and passes it with `-PfoxletAar=/path/to/foxlet-release.aar`.
Without it the app builds with a fail-closed translation stub (`app/src/nofoxlet`).

Source-level regression tests need only Python 3:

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

## For maintainers

**Signing.** The keystore is not in this repository and neither is its password. CI restores it from
`KEYSTORE_BASE64` and reads the password from `KEYSTORE_PASSWORD`, passed to Gradle as
`MYEBOOKAPP_KEYSTORE_PASSWORD`. A build with neither is unsigned rather than failing, so
contributors can still compile; CI refuses to publish an unsigned APK.

**Versions.** `version.properties` holds `versionCode` and `versionName` and is committed. Bump both
when preparing a release; `-PversionCode=` and `-PversionName=` override them for a one-off build.

**Publishing.** A release is published in three places, and all three must agree:

1. **The project server** — `/var/www/rhealyn.clodhost.com/public/downloads/`: `LivreCat-latest.apk`
   (a symlink to the numbered build), `LivreCat-<version>.apk`, and `update.json`, which the app
   reads once a day:
   ```json
   {"versionName":"1.33.6","versionCode":380,"url":"https://github.com/LastHope84/MyEbookApp/releases/download/v1.33.6/LivreCat-v1.33.6.apk","builtAt":"2026-12-06T03:36:26Z","mirror":"https://rhealyn.clodhost.com/downloads/LivreCat-latest.apk"}
   ```
   `url` points at the GitHub release asset, not the server: a download from an unfamiliar domain is
   what a careful reader refuses. `versionCode` must be higher than the installed one. Both files
   must be readable by `www-data`. The server keeps only the newest stable build on disk. The old
   `MyEbookApp-latest.apk` name stays as a symlink to the same file, so links saved before the rename
   still work.
2. **GitHub** — `main`, a `vX.Y.Z` tag on the commit that marks the release stable, and the release
   assets built by CI. A tag containing `experimental` publishes a pre-release and never touches the
   stable download.
3. **This repository** — a `CHANGELOG.md` entry and the "Stable release" line above.

To mark a build stable:

```sh
cd ~/projects/MyEbookApp
# confirm the APK and update.json on the server match this version first
git commit -am "Mark X.Y.Z as the stable release"
git tag vX.Y.Z
git push origin main && git push origin vX.Y.Z
```

The working tree, the served `update.json` and the pushed tag are the three things to check first
when asked about release state.

**Test builds.** The installed identity can be overridden without touching the Kotlin namespace, so a
test build installs beside the stable app. Run the **Build APK** workflow manually with `app_id` and
`app_label`; such a build never overwrites the `latest` release asset. It also proves that a backup
taken by the stable package restores into a different one: `BackupPaths.rebase()` re-roots stored
paths at the restoring app's `filesDir`. Folder access cannot travel — Android grants persisted
permissions per package — so the folder is picked again with **Choose folder**.

## Licence

Copyright (c) 2026 LastHope84.

LivreCat's own code is free software: you can redistribute it and/or modify it under the terms of the
**GNU General Public License, version 3 or later** ([LICENSE](LICENSE)). Derivative works must stay
under the same licence and make their source available.

CBR support uses junrar under the UnRAR licence, which is free to use but not GPL-compatible. An
additional permission under GPLv3 section 7 allows the combination; see
[LICENSE-EXCEPTION.md](LICENSE-EXCEPTION.md). A build without junrar and CBR support would be
strictly GPL-only.

Third-party components keep their own licences, including libmobi (LGPL-3.0-or-later), Readium
(BSD-3-Clause), Apache PDFBox (Apache-2.0), Foxlet Translate (MIT), Mozilla translation models
(MPL-2.0) and the bundled fonts (SIL OFL 1.1). See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)
and the [`licenses/`](licenses/) directory.

## Credits

LivreCat is a personal project by LastHope84, built with Claude (Anthropic).

Thanks to the libmobi, Readium, PDFBox, junrar, Foxlet, Bergamot, Marian and Mozilla translations
projects, and to the font authors.
