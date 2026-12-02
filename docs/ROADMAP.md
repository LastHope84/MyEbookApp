# Next up

Agreed with Rhea on 2026-12-01, after 1.23.1 shipped. Nothing here is started.

## 1. Highlights drawn in the text

Notes on saved passages shipped in 1.23.0, but the passage is only highlighted
in the Quotes sheet, not on the page. Drawing it inside the EPUB means Readium's
decoration API (`DecorableNavigator`), which is experimental in the 3.1.2
toolkit. Two unknowns to settle on device:

- whether a stored quote locator carries enough to re-apply a precise range
- how decorations behave across theme, font and layout changes

Needs a session with the phone in hand, not just compiling.

## 2. Calibre companion — later, when a PC is at hand

**Deferred on 2026-12-01:** this one needs a real Calibre running to test
against, so it waits for a day when the desktop is available. Kept here so the
thinking is not lost.

Two independent pieces, either of which is useful alone:

- **Read a synced Calibre folder**: a Calibre library on disk is folders with
  `metadata.opf` and `cover.jpg` beside each book. If that folder is synced to
  the phone, read those sidecars instead of the online lookup.
- **OPDS browser**: Calibre's content server and Calibre-Web both publish OPDS.
  Browse, search and download straight into the library. Could also run
  `calibre-server` on this server for access from anywhere.

Never write to Calibre's `metadata.db`: reading sidecars and speaking OPDS are
safe, third-party writes to that SQLite file are how libraries get corrupted.

## 3. Continue reading from the home screen

Next after highlights, and the only one of the three that needs nothing but the
phone.

- **App icon long-press shortcut** ("Continue reading") — cheap, no dependency,
  gives most of the benefit.
- **Home-screen widget** — cover, title, progress, tap to open at the saved
  page. Needs the Glance dependency and a widget receiver, and wants a session
  with the device.

A widget cannot host actual reading: widgets are static layouts, with no
pagination or text rendering. "Mini reader in a widget" is not a smaller
version of the reader, it is not possible.

## When the app settles: weekly update checks

The daily check is deliberate while the app is changing every day. Once it is
quiet, move it to weekly: `24L * 60L * 60L * 1000L` in `MainActivity` becomes
`7L * 24L * 60L * 60L * 1000L`. Worth remembering the trade-off — a weekly
check also means a bad release can sit on a device for a week, so it should
only happen once releases are rare and well rested.

## Still open from before

- Bulk series assignment, for books whose series metadata is absent or was a
  publisher's collana rather than a narrative series.
- F-Droid: see [FDROID_PLAN.md](FDROID_PLAN.md).
