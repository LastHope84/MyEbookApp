# Changelog

Notable changes to MyEbookApp, newest first. Versions follow `versionName` in
`version.properties`; stable releases are also tagged `vX.Y.Z` on GitHub.

## [1.36.6]
### Note
- This is the stable release. It keeps the 1.36.5 fixes and aligns both user guides with the reorganised library drawer.
### Fixed
- **The guides now describe the current shelves.** The menu sections are Reading status, Formats, Custom shelves and Add & scan. EPUB has its own format shelf beside PDF, Comics and To Convert; in Custom shelves, + Create shelf comes first and Not in a custom shelf is last.

## [1.36.5]
### Note
- The stable release before 1.36.6. It carries the 1.36.4 update-check fix and returns Credits to Settings instead of dropping the reader into the guide's topic list.
### Fixed
- **Credits now goes back to Settings.** The Credits button opens the Licenses and Credits page inside the user guide, and its two-level Back first showed the whole guide. Because it was reached from Settings, Back now reopens Settings directly; topics opened by hand from the guide still return to the topic list as before.
- **Settings remembers its scroll position.** Opening a submenu such as Additional features removed the main settings sheet from composition and discarded its scroll state, so Back always landed at the top. The main sheet and each submenu now keep their own scroll position while Settings remains open.
- **Manage folders returns to the side menu.** It was opened from the drawer, but closing it merely returned to the library. Its Back action now reopens the drawer that launched it.
- **Temp-cache and unused-cover cleanup are one action now.** “Clean Cache & Covers” clears temporary working, share and reader copies and deletes cover images no book references, instead of asking the reader to run two nearby cleanup buttons.
- **Custom shelves start with creation and end with the unfiled.** “+ Create shelf” is now the first entry in that section, followed by the reader’s shelves and finally Not in a custom shelf.

## [1.36.4]
### Note
- Superseded by 1.36.5 before it was tagged stable, so both fixes ship together.
### Fixed
- **The update check timed out because it asked a sleeping server.** The version check read `update.json` from the project server, which naps when idle, so most checks failed with an error that looked like a broken update path. The check now reads the file committed to the repository itself, which is awake around the clock; the server still serves the APK as a mirror, and the download button is unchanged.

## [1.36.3]
### Note
- The stable release before 1.36.4. It carries what 1.36.0 to 1.36.2 fixed — taps that turn instantly instead of sliding, a page slider that behaves like a scrollbar (a tap is one page, a drag seeks, the page follows the thumb, the bar stays while it is used), neighbouring pages decoded ahead of time — and stops the controls from closing the moment a slider move settles.
### Fixed
- **The controls hid the moment you let go of the slider.** The page the slider brought you to counted as a page turn, and a page turn is what puts the bars away — so they vanished as soon as the finger lifted. Page changes made through the slider, or by jumping from search or a bookmark, now keep the controls up, and a move restarts the clock that closes them, so a tap on the track gets the same full four seconds a drag does.

## [1.36.2]
### Fixed
- **The slider disappeared while it was being dragged.** Dragging changes pages, and a page change is what normally puts the controls away — so the bar closed under the reader's finger and the drag stopped. The controls now stay for as long as the slider is in use.

## [1.36.1]
### Fixed
- **Dragging the page slider did nothing until you let go**: the page only changed on release, so the drag was silent between the page it started on and the page it ended on. The page now follows the thumb, which is also how you feel how sensitive the slider is. Each new position cancels the previous one instead of queueing behind it.

## [1.36.0]
### Changed
- **Tapping a PDF page turns to the next page instead of sliding to it.** The animation is what made turning feel unresponsive; swiping still moves smoothly.
- **The page slider works like a scrollbar.** A tap on the track turns one page in that direction; dragging is what moves through the book, with the page following your finger. In a long book, touching the middle of the track no longer throws you to page 450 by accident. The EPUB reader's position slider behaves the same way.
- The pages either side of the one on screen are decoded ahead of time, so a swipe shows a page rather than an empty frame.

## [1.35.3]
### Fixed
- **The guides still promised a bookmark icon in the top bar**, which the ribbon replaced, and described the PDF ribbon as visible only with the controls. Both the in-app guide and `docs/USER_GUIDE.md` are corrected, and a test now fails if either drifts from the reader again.

## [1.35.2]
### Note
- This is the stable release. It gathers the menu pass built as 1.34.0 to 1.35.1: the book editor under **Edit file**, **Orientation** as one nested door, the drawer's **Add & scan** section, sorting and browsing in one control with tap-to-reverse, Settings and User Guide level with the section titles and a size larger, and the corner ribbon as the single way to bookmark in both readers — plus the two fixes that came out of using it.
### Fixed
- **A PDF page could not be bookmarked without showing the controls first**, because the ribbon only appeared with them. The ribbon is always there now: faint on an unmarked page, solid once marked.
- **The EPUB ribbon lagged behind the tap.** It waited for the database to confirm the write; it now flips the moment you tap and settles when the write lands. Moving to another page clears the pending state, so it never follows you.

## [1.35.1]
### Changed
- **The corner ribbon is the bookmark control, in both readers.** In an EPUB it sits in the top-right corner of the page; in a PDF, on the page's own corner. Faint while the page is unmarked and the controls are up, solid once marked, and tapping it again removes the bookmark. The separate bookmark icons in the top bars are gone: one control per action.

## [1.35.0]
### Changed
- **The corner ribbon is the bookmark control, in both readers.** In an EPUB it sits in the top-right corner of the page; in a PDF, on the page's own corner. Faint while the page is unmarked and the controls are up, solid once marked, and tapping it again removes the bookmark. The separate bookmark icons in the top bars are gone: one control per action.

## [1.34.9]
### Fixed
- **The EPUB bookmark icon only ever added.** A second tap put a second bookmark on the same page, and there was no way to take one back from the reader. One tap marks the page, the next removes it, and the icon takes the accent colour while the page is marked — the same as the PDF reader.

## [1.34.8]
### Changed
- **The user guide matches the app again**, in both the in-app guide and `docs/USER_GUIDE.md`: the drawer's sections, the sort button that reverses when you tap the active mode, Browse by moving into that menu, the bookmark icon in the top bar, Orientation in the ⋮ menu, double page for PDF and EPUB, page rotation, the speech engine choice, and the book editor's three tools.
- In the EPUB reader the corner bookmark is now an **indicator** rather than a button: the icon in the top bar adds and removes the bookmark, and the ribbon shows whether the page is marked — the same arrangement as the PDF reader, instead of two controls for one action.

## [1.34.7]
### Note
- This is the stable release. It gathers the menu pass built as 1.34.0 to 1.34.6: the book editor's tools under **Edit file**, **Orientation** as one nested door, the library drawer's **Add & scan** section, sorting and browsing merged into one control with tap-to-reverse, Settings and User Guide aligned with the section titles, and bookmarks that show on the page.
### Changed
- The drawer's section titles and top-level entries — Settings, User Guide, Custom shelves, Add & scan — are one size step larger, so they read as the headings they are next to the smaller items inside each section.

## [1.34.6]
### Fixed
- **Settings and User Guide sat at the deeper indent used for items inside a section**, instead of lining up with the section titles they are the same rank as. They share that left edge now, so the drawer reads as a list of groups rather than a list with two strays.

## [1.34.5]
### Changed
- **Tapping the sort mode that is already active turns the order around.** The arrow on that line shows which way it is going, so the separate Ascending/Descending entry is gone — the same choice, one line instead of two.

## [1.34.4]
### Changed
- **Screen orientation is one nested door in the reader's menu**: Orientation ▸ Auto / Portrait / Landscape, with a tick on the current choice. The three flat "Screen: …" lines are gone, and so are the matching chips in the **Aa** panel — the same setting should not have two doors.

## [1.34.3]
### Changed
- **The library drawer has an "Add & scan" section** holding Add folder, Add file, Manage folders and Rescan folders, instead of four separate lines among the settings entries.
- **Sorting and browsing are one control.** The top bar's sort button now opens a menu with what to sort by, which way, and what to browse by — series, tags or publishers — each with a tick showing the current choice. The separate arrow button is gone, and "Browse by" has left the drawer.
- The EPUB reader's menu no longer offers screen orientation: it lives in the **Aa** panel with the theme, font and margins, and one setting behind two doors is how menus get messy.

## [1.34.2]
### Changed
- The PDF reader's menu no longer repeats **Add bookmark**: the icon in the top bar already does it, and the menu keeps the list.

## [1.34.1]
### Fixed
- **Table of contents and Bookmarks had the same glyph** in the reader menu — both drew the generic list icon, so two different things looked identical. Bookmarks now use the ribbon, in both readers.

## [1.34.0]
### Changed
- **The reader menus are sorted by what they are about.** Bookmarks, highlights and the table of contents are about the book; rotation, orientation and double page are about the screen. The screen choices now sit together, under a rule, and the book editor's tools keep their own group under **Edit file**. Both readers now look the same in the hand: a bookmark icon in the top bar for one-tap marking, and the menu for the lists.
- The EPUB reader offers **Screen: Auto / Portrait / Landscape** like the PDF reader, instead of a single Rotate toggle that flipped between two.

## [1.33.8]
### Note
- This is the stable release. It gathers everything built as 1.33.0 to 1.33.7: double page for PDF and EPUB, per-book page rotation, screen orientation in the PDF reader, a chosen speech engine, the stylesheet editor with its generic repair, visible bookmarks, reader controls that behave, and the book editor's tools grouped under **Edit file**.
### Changed
- The grouped book editor entry is called **Edit file**, which says what it does: those tools change the book itself, not just how it is displayed.

## [1.33.7]
### Changed
- The book editor's tools sit under one **Edit** entry in the reader's menu — Fix text, Chapters and Stylesheets — instead of three separate lines. It opens in place, with an arrow that shows whether it is open, and the entries inside are indented so it is clear where they belong.

## [1.33.6]
### Note
- This is the stable release. Everything built as 1.32.0 to 1.33.5, released as experimental builds, ships here together: a chosen speech engine (SherpaTTS and others), the theme's on-colours following the accent, double page for PDF and EPUB, per-book page rotation, screen orientation in the PDF reader, the stylesheet editor with its generic repair, visible bookmarks, and a string of fixes found by daily use.
### Fixed
- **The bookmark ribbon sat above the page instead of on it.** A page is fitted inside its slot, so on a screen whose shape differs from the page's there are margins — and the ribbon was pinned to the slot, leaving it floating in the empty space. It is pinned to the page's own top corner now, and moves with the page when zoomed.

## [1.33.5]
### Added
- **A bookmarked PDF page now shows it.** A ribbon appears on the page itself, at its top corner, and the bookmark icon in the top bar takes the accent colour. Tapping the icon again removes the bookmark, with a short confirmation either way — before this, the icon looked the same whether the page was marked or not, and there was no way to take a bookmark back from the page.

## [1.33.4]
### Added
- **A generic stylesheet, the way Sigil and Calibre offer one.** In the stylesheet editor, "Add a generic stylesheet" writes a plain readable baseline into the book — spacing and alignment only, leaving fonts and colours to the reader — declares it in the package, and links it into every chapter, because a stylesheet nobody links changes nothing. Existing links are left alone and an existing file is never overwritten.
- Inside the editor, **Fill with generic CSS** puts that same baseline into the field, so a stylesheet that will not parse can be repaired in place without losing its link.
### Fixed
- **Tapping the middle of an EPUB page stopped opening the controls.** Readium reports a tap in pixels, not as a fraction of the page, so every tap looked like an edge tap and was left to turn the page. The position is now measured against the view's width.

## [1.33.3]
### Added
- **A stylesheet editor**, in the book editor module (Settings → Additional features → Enable book editor). The reader's menu lists the book's own CSS files with their sizes; open one, edit it in a monospace field, and save it into the book. Before writing anything it counts the braces the way CSS counts them — ignoring comments and quoted values — and refuses a stylesheet that would not parse, because that kind of mistake leaves a book that will not read. Saving asks first, since there is no undo, and offers to reopen the book.
- A one-tap **bookmark icon** in the PDF reader's top bar, instead of only in the ⋮ menu.
### Fixed
- **The PDF reader's controls never went away.** They now leave on their own after four seconds, and immediately when a page turns.
- **The EPUB reader's controls came back on every tap-turned page.** An edge tap is a page turn, but it was also being handled as "show the controls", so the bars flashed up each time. Only a tap in the middle of the page toggles them now.

## [1.33.2]
### Fixed
- **The themed icon was an older cat.** Android 13 and later can tint an app's icon with the wallpaper, drawing the icon's monochrome layer instead of its colours — and that layer was still the line-art cat from before the artwork changed, so the icon both looked old and changed colour with the wallpaper. The silhouette is now generated from the real artwork, so the two cannot drift apart again.

## [1.33.1]
### Fixed
- **Double-page PDFs could not be left at the ends.** A spread holding one page — the cover, or an odd last page — had no outer edge to tap, so the first page would not turn forward and the last would not turn back.
- **A pinch of two percent counted as a zoom, and a zoomed page turns neither by tap nor by swipe.** The zoom was invisible and there was no obvious way out of it. Small pinches now snap back to no zoom.
- Turning EPUB **Double page** off left the two columns in place: Readium merges preferences, so "no opinion" kept what was already set. It now asks for automatic columns explicitly.

## [1.33.0]
### Added
- **Double page, for screens wide enough to hold two pages.** In the PDF reader, the ⋮ menu turns it on: the first page stands alone as a cover does, and every later pair faces each other. Both pages can be selected from, highlights and search marks stay where they belong, and the page counter names the pair ("12–13 / 300"). Switching between one and two pages keeps your place.
- The same menu turns a page a quarter at a time, for scans that arrived sideways. The picture and its words turn together, so selection, highlights and search still land on the right words. The rotation is remembered for that book only.
- **Screen orientation in the PDF reader**: Auto (follows the phone), Portrait or Landscape, matching what the EPUB reader already offers.
- EPUBs get **Double page** too, in the reader's own settings: two facing columns, laid out by Readium. It waits while scrolling is on, because scrolling reads as one column.
### Note
- Read aloud in a two-page PDF reads in reading order: the facing page first, then the next spread, even though the screen does not move.

## [1.32.0]
### Added
- **Read aloud can use a different speech engine.** Settings → Read aloud → **Speech engine** lists the engines installed on the phone, including SherpaTTS, Piper-based engines and Google's, and remembers the one you pick. Until now the app used whatever Android called the system default, so the only way to read with another engine was to make it the default for every app on the phone.
- Engines that offer **languages instead of voices** now work. SherpaTTS is one: it never reports a voice list to other apps, so the voice picker showed nothing to choose. The picker now asks the engine which languages it accepts and lists those, and says plainly that the voice itself — the model — is chosen inside the engine's own app.
### Fixed
- **An engine that accepts text and then stays silent no longer hangs read aloud forever.** If nothing has been spoken fifteen seconds after the first passage is sent, the reader says which engine did not start and stops, instead of waiting on progress that never comes. SherpaTTS does exactly this until a language model is chosen inside its app.
- A speech engine that refuses a language no longer stops the reading. The engine keeps its own language and carries on, which is nearly always what the reader wants.
- Failure messages name the engine in use, instead of claiming text-to-speech is unavailable on the phone.
- **The switch dot now changes colour with the theme.** Only the accent colours were set, so everything Material paints *on* an accent — a switch's thumb, a filled button's label, a selected chip's text — kept Material's baseline purple whatever accent was chosen. Those are now taken from the accent itself, and deepened or lightened only as far as readability needs.

## [1.31.13]
### Fixed
- **The gaps between Settings sections were wrong.** Every rule between sections was drawn twice, and the one above **Updates** had gone missing, so sections that should have been apart sat crowded together while others had a doubled line. Each section is separated by exactly one rule again.

## [1.31.12]
### Note
- This is the stable release. Everything from 1.30.1 to 1.31.11, developed as experimental builds, ships here together.
### Changed
- The app is called **LivreCat**. Only the name under the icon changed: the package stays `io.github.LastHope1984.myebookapp`, so this installs over the existing app like any update, with the library, progress and settings untouched. The drawer header, the backup file name, the read-aloud media session and the guide's credits follow the new name; the `Downloads/MyEbookApp` folder keeps its old name so files already saved there are still found.
- In Settings, **Backup & Restore** now sits above **Updates**.

## [1.31.11]
### Changed (experimental build)
- **Library maintenance** is its own page too, alongside Additional features. Both open full screen with their own title and a way back, instead of rising as a sheet with the library still showing above them. The everyday sheet keeps appearance, reading behaviour, storage, updates and backup.

## [1.31.10]
### Fixed (experimental build)
- The first pass at splitting Settings dropped the rules between sections and left the order arbitrary. The everyday sheet is grouped now: appearance, then reading behaviour, then what the library keeps, then the **Additional features** door, then updates and backup. The sub-screen lists read aloud, offline translation, book editor, PDF details and Send to Kindle, with its rules back.

## [1.31.9]
### Changed (experimental build)
- Settings is two levels now. The everyday sheet keeps what a reader touches — appearance, reading behaviour, storage, library maintenance, updates, backup — and everything else lives behind **Additional features**: read aloud, offline translation, the book editor, PDF details and the Send to Kindle address. Nothing was removed; it moved one tap further away, and the sub-screen has its own header with a way back.

## [1.31.8]
### Fixed (experimental build)
- **A zoomed page could not start a selection at all.** While zoomed, the pan gesture consumed every touch, so the long press that begins a selection never fired. One finger now pans only when there is nothing to select with it, and only once it has actually moved; a selection, once begun, keeps one-finger drags for itself, and two fingers still pan and zoom.
- **The handles were in the wrong place.** Both hit areas were computed from the right-hand edge of their word, so the left handle sat inside the selection instead of at its end — one worked, the other grabbed the wrong thing. Each handle is now at its own end, and its reach is measured in screen pixels and grows with the zoom, rather than in the page's own units.

## [1.31.7]
### Fixed (experimental build)
- **The selection handles now work as handles.** Dragging the round handle at either end moves that end and leaves the other alone; dragging anywhere else still grows the selection from the word originally pressed. Before this the handles were decoration, and dragging one re-anchored from the first long press, which made the range jump to the wrong side.
- **Stretching works while the page is zoomed.** It was explicitly disabled above 1x zoom, which left no way to select text on a page you had pinched in. The touch is mapped back through the zoom and pan, so the word under your finger is found either way.

## [1.31.6]
### Changed (experimental build)
- The switch is called **Enable book editor**, under a **Book editor** heading, instead of "Edit books themselves" under "Advanced book editing". Same behaviour, plainer words.

## [1.31.5]
### Added (experimental build)
- **Advanced book editing** is now a module rather than a permanent menu: Settings, Advanced book editing reveals **Fix text** and **Chapters** in the reader, and hides them again when switched off. It is off by default, because these tools rewrite the book file itself and most readers will never want them. The setting explains what it exposes and that there is no undo.

## [1.31.4]
### Added (experimental build)
- Edits made in a book's details are written **into the EPUB file** when you save, instead of only living on the shelf and needing an export to reach the file: title, author, date, publisher, language, series and the cover. The app says which happened — "Saved in the app and inside the book" — and a read-only file is reported rather than implied.
- A value the shelf only knows as "Unknown" is never written into a book: the book keeps its own title, author, date and language rather than being given a placeholder.

## [1.31.3]
### Fixed (experimental build)
- Editing a book's cover changed only the shelf: the cover parameters were accepted by the EPUB writer and quietly dropped, and the repack could only copy files the book already had. The cover is now written into the book itself — its image file, its manifest item and the EPUB 2 metadata pointer — and a book with no cover at all gets one added instead of skipped.
- Changing the cover writes **only** the cover. The book's own title, author and the rest are left as its publisher made them, rather than being replaced with whatever the shelf happens to say.
- If the book is read-only the app says so, instead of implying the cover went in.

## [1.31.2]
### Added (experimental build)
- **Move a chapter.** Up and down buttons in the Chapters panel change the reading order. No file is renamed or moved — only the spine order changes — so moving a chapter back puts the book exactly as it was. When the book's contents list is a simple flat list of the same documents it is reordered to match; when it is nested, or does not mention the chapter, it is left untouched and the panel says so, because guessing at a nested structure would flatten it.

## [1.31.1]
### Added (experimental build)
- **Remove a chapter.** In the Chapters panel each document has a Remove action, confirmed by a dialog that names it. Removal takes everything together: the spine entry (reading order), the manifest entry, the file inside the book, and its entry in the table of contents — because any one left behind breaks something. A book with a single document is refused rather than emptied. Stylesheets or images the chapter used are left in place, unused, rather than guessed at; there is no undo, so a backup is the way back.
### Changed (experimental build)
- The EPUB writing code now lives in one place (`EpubArchive`) shared by text correction and chapter removal, so the mimetype rule and the read-only behaviour cannot drift apart.

## [1.31.0]
### Added (first step, read-only)
- **Chapters** in the reader menu: the book's spine in reading order, each document with the title its own table of contents gives it, and marked when it is not in the contents at all. This is how a stray advertising page gives itself away before anything is allowed to change it. Reordering and removal come next; nothing in this build modifies the book.

## [1.30.3]
### Note
- In-book text correction, added across 1.30.0 to 1.30.3, is now the stable release.
### Added
- After a correction is written, the dialog offers **Reopen the book**: the reader holds the text it parsed when the book was opened, so an edited chapter stays as it was on screen until the publication is read again. Reopening restores the saved position.

## [1.30.2]
### Fixed
- Apply could be greyed out with nothing saying why, which made the feature look broken. It is always tappable now and explains what is missing — "Type the text to correct in the first field", or that both fields say the same thing. The first field is named **Text to correct** rather than "Incorrect text", since it is also the field to type into when the selection could not be read.

## [1.30.1]
### Fixed
- Choosing **Fix text…** from a selection opened the dialog with an empty field, so Apply stayed disabled and there was no way to save. Android dismisses the action mode — and the WebView selection with it — as soon as a menu item is tapped, so reading the selection afterwards could come back empty. The selected text is now copied while the action mode appears, and the freshly read one is used when it is available. If the selection still cannot be read, the dialog says so instead of leaving the field blank and silent.
### Added
- Leaving **Replace with** empty deletes the text, with an option to close up the double space a deletion leaves behind.

## [1.30.0]
### Added (experimental, not the stable release)
- **Fix text in a book.** In an EPUB, correct the words themselves: select a passage and choose **Fix text…**, or open the ⋮ menu and choose **Fix text in this book (experimental)…** for a find-and-replace across every chapter. Only text nodes are rewritten — styles, images, chapters and the spine are untouched, so the book looks and navigates exactly as before. A phrase split by italics is not found and is reported rather than half-replaced. The book's text-search index entry is dropped after an edit, since it no longer matches the file.
- Books are edited in place, so a backup before trying this is a good idea.

## [1.29.2]
### Fixed
- Highlights in a two-column PDF jumped into the other column. PDFBox sorts a page by height and then width, so the page arrives row by row — the end of the left column is followed by the start of the right one at the same height — and a selection is a range of words in that order. Words are now put back into reading order, one column at a time, before anything uses them. Column gutters are found from the words themselves; a title spanning both columns is ignored while looking and is placed by its left edge, so it still comes first. A page where no clean gutter exists is left exactly as it was.

## [1.29.1]
### Fixed
- The Highlights button in a book's details wrapped its label, leaving a lone "s" on a second line and making the button taller than Share and Marks. Each action is now a single line at any system font size, and the counts are shown only when the row has room for them.

## [1.29.0]
### Added
- Stretch a PDF selection: long press a word, then drag in either direction and the selection grows word by word from where it started, with a round handle at each end to show it can be moved. Before this, a long press took exactly one word and there was no way to take a phrase.
### Changed
- The save action is called **Highlight** throughout, instead of Quote in the PDF action bar and Save quote in the EPUB menu. The list is **Highlights**, and the maintenance action is **Remove Duplicate Highlights**. Nothing about how passages are stored or backed up changed.

## [1.28.3]
### Fixed
- PDF word selection, properly this time. The report from the device showed a 6.32-high line with every gap between 0.01 and 0.15: the file's spaces are real glyphs carrying their own width, so the gaps between words are almost zero and no threshold could ever find them. PDFBox never splits on a space character either, only on its own gap guess, which is why the whole line arrived as one word. The reader now splits on the space glyphs themselves, exactly, including the non-breaking spaces Java does not count as whitespace, and only falls back to measuring gaps when a run has no space glyphs at all.
### Changed
- The installed version is shown at the bottom of the side menu, where it is looked for, instead of at the end of Settings.

## [1.28.2]
### Fixed
- PDF word selection on a file whose text layer draws whole lines and spaces its letters widely: the gap ladder stopped at a threshold above those word gaps, so a line still arrived as one selection. Every threshold from a twelfth of the text height down to a fortieth is now tried, widest first, and the first one whose pieces look like words is kept.
### Added
- If a long press still selects more than a word, the gap measurements for that run are written to the Activity Log, so a problem like this can be reported from the device without sharing the book.

## [1.28.1]
### Fixed
- PDF word selection still caught whole phrases on some files. The split measured gaps against the font's declared space width, and a PDF may declare any width for it — or none, which PDFBox replaces with half a character — so the bar sat above a real word gap and nothing split. The threshold is now a fraction of the text height, with two narrower fallbacks for tightly justified text, and a run that would break into single letters is left whole instead.

## [1.28.0]
### Added
- **Use PDF titles** (Settings, off by default): read the title and author a PDF carries in its own document information, so `9788834901234.pdf` can appear as the book it actually is. Values that are only a file name, a `Documento1`-style placeholder or a program's name are ignored, and a field with nothing usable keeps the file name. Books whose details you edited by hand are never overwritten.
- **Re-read PDFs already in the library** applies it to PDFs already imported, without waiting for a new import.

## [1.27.0]
### Added
- Go to page in the PDF reader: tap the page counter in the bottom bar and type a page number, or the label the book prints (`A98`, `xii`), to jump straight there instead of dragging the slider through a long book.
### Fixed
- PDF word selection on files that store a whole line as a single run with no space characters. PDFBox already guesses where the missing spaces go, comparing the gap between letters with the font's space width, but on some tightly spaced files that guess fails and the whole line arrives as one enormous "word": a long press then selected the line instead of the word under your finger, and a single-word quote was impossible. A second, stricter pass now splits those runs by the gaps between letters, and is a no-op wherever PDFBox already got it right; it only applies when the glyphs spell what the file reports, so odd encodings keep the old behaviour.

## [1.26.2]
### Fixed
- Duplicate quotes were still possible: the same passage can produce a slightly different stored locator each time, so comparing the raw locator missed it. Passages are now matched by their chapter, their text and their approximate position.
### Added
- Settings, Library Maintenance, Remove Duplicate Quotes cleans up the copies earlier builds created, keeping the one with a note or a chosen colour.

## [1.26.1]
### Added
- Choosing a colour happens straight after selecting a passage, before the quote is saved.
### Fixed
- Saving the same passage twice no longer creates a duplicate quote; the existing one is reused, and picking a colour updates it.

## [1.26.0]
### Added
- Highlight colours: each saved passage carries its own colour, chosen from a row of swatches in the Quotes sheet. Yellow, green, blue, pink and orange, drawn in both EPUBs and PDFs, and carried in backups.

## [1.25.0]
### Added
- Saved EPUB passages are now drawn in the page text, using Readium decorations. The highlight comes from the position recorded when the quote was made, so a quote whose stored position is not precise enough simply draws nothing rather than the wrong place.

## [1.24.0]
### Added
- PDF page labels: when a PDF names its own pages ("A98", "xii"), the reader shows that label beside the page count, so it matches the printed page.
- Saved PDF passages are now drawn on the page as highlights, so a quote you kept is visible where you read it. Quotes saved before this version keep their text and page but have no range to draw.

## [1.23.4]
### Changed
- The user guide, in the app and in docs/USER_GUIDE.md, now covers bookmarks, notes on passages, series/tag/publisher browsing, search inside books and reading statistics, and no longer says updates come from this project's own server.

## [1.23.3]
### Changed
- The Cursive typeface is gone from the reader's font list. A handwriting face was never a real reading option, and anyone who had it selected falls back to the default.

## [1.23.2]
### Changed
- The update button now names where the download comes from ("Download from GitHub") instead of opening an unexplained link, and the update file points at the GitHub release rather than this project's own server.

## [1.23.1]
### Changed
- No functional change. This release exists to exercise the in-app update check end to end: a device on 1.23.0 should see it offered, and open its download page.

## [1.23.0]
### Added
- Reading statistics: the menu shows time read all time and over the last seven days, how many books have been opened, and the books you have spent longest in. Counting happens while a book is open, stays on the device, and ignores sessions under half a minute.
- Reading sessions travel in backups.
- Search inside books: an on-demand full text index of every EPUB and PDF, built from Settings and deleted the same way. The drawer gains "Search inside books", which shows the matching passages with the book they came from.
- Saved passages can carry a note of your own, written from the Quotes sheet and shown under the passage. Notes travel in backups with the quotes.

## [1.22.0]
### Added
- Bookmarks: mark your place from the reader menu, in EPUB, PDF and comics. They are separate from quotes, listed per book, and reopen exactly where they were made.
- Series browsing: the menu lists every series with its book count, and opens the books in series order.
- Tag and publisher browsing: the menu lists the tags and publishers in the library, with counts, and opens the matching books.
- Bookmarks travel in backups and are restored with the library.
- The OPAC SBN catalogue was returning nothing because the app read the wrong JSON field; Italian records, and the author and publisher that come with them, now appear.
- Auto-fetch can now fill the series field when Open Library has one; it is the only catalogue that publishes series data, so it is always consulted.
- EPUB3 collections are read properly: only collections typed "series" are treated as series, each index follows its own collection through refines, and an untyped collection counts only when it is the only one (a "collana" is a publisher's imprint, not a series).


## [1.21.0]
### Added
- Backups record which offline translation language packs were installed, and the restore dialog says how many the backup expects.
- After a restore, the app reports any packs the device does not have, instead of leaving translation quietly broken.
- Settings → Language packs names the packs installed on this device ("Installed: English → Italian"), both in the collapsed header and as a list when expanded.
### Fixed
- Backups no longer re-compress EPUB, CBZ, CBR, PDF, MOBI and cover images, which are already compressed: those entries are stored as-is, so a large library no longer spends minutes deflating them.
- Backups pack only the covers and book files the library still references. Orphaned covers (one per past URI, one per cover edit) are no longer copied, which turned a 113-book backup into a 20,000-file walk.
- Settings → Library Maintenance gains "Clean Unused Covers", which deletes cover files no book points at and reports how many and how much space.
- The backup dialog now reports progress ("Backing up covers… 120 files") instead of showing an unchanging message.

### Changed
- Language pack files are still never included in a backup: they are device state, not library data.

## [1.20.1]
### Changed
- The launcher icon is Rhea's own cat artwork, scaled to the adaptive safe zone instead of redrawn, so nothing of it is cropped by the launcher mask. The Android 13 monochrome layer stays as a drawing.

## [1.20.0]
### Added
- Settings → Updates: a "Check for updates" switch (on by default) that asks this project's server once a day for `update.json`, shows whether a newer build exists, and opens its download page. Nothing about the library is sent.
- A "Check now" button, and the app never checks while the library is still loading.

## [1.19.7]
### Added
- Backups now carry the list of removed books, and restore rewrites the app's own file paths to the current package, so a rescan after a package rename brings nothing back unexpectedly and imported books and covers survive.
### Changed
- Restoring clears the removed-books list from the backup instead of leaving the old one in place.

## [1.19.6]
### Changed
- New launcher icon: the cat face from Rhea's artwork, redrawn as a vector so it stays crisp, cream on charcoal, with a monochrome layer for Android 13 themed icons.

## [1.19.5]
### Fixed
- AMOLED mode is now truly black in the drawer and the bottom sheets too (material3 1.4.0 pinned directly, Compose core 1.8).
- The settings sheet no longer closes when you swipe down while reading it; use Done, Back or a tap outside instead.
### Changed
- Compose is pinned by version instead of the 2025.01.00 BOM so material3 1.4.0 can be used.

## [1.19.4]
### Added
- The read-aloud notification and the lock-screen media controls show the book's cover, its title and the author instead of the app name.

## [1.19.3]
### Changed
- Library covers reuse one remembered image request instead of rebuilding it on every recomposition.
### Added
- The activity log records when the library screen first appears, next to the database and first-page timings.

## [1.19.2]
### Changed
- Published builds are now the release variant signed with the project key: not debuggable, which was a large part of the 3.7 s cold start.
- The search index is optimised after scans instead of on every launch, where it competed with the library's first queries.
### Added
- The activity log records how long the database takes to answer one query, next to the total time to the first page.

## [1.19.1]
### Changed
- Book details calls the shelf selector Change status instead of Reading shelf.

## [1.19.0]
### Added
- The activity log records how long the library takes to become ready, to chase startup lag.
### Changed
- The EPUB reader top bar is tidier: Find stays, and Table of contents, Rotate and Quotes moved into a ⋮ menu. The PDF reader keeps Find and puts Quotes in its ⋮ menu.
- Book details uses fewer full-width rows: Edit, Share and Quotes share one row, and Mark as read sits beside Send to Kindle. The shelf explanation line is gone.
- The read-aloud notification shows the cat mark instead of a speaker icon.
- The reader's Rotate button has a rotation icon instead of the refresh arrow.
### Fixed
- Volume keys change the volume again while read-aloud is active, instead of turning pages.
- The daily background scan starts after the library has drawn.

## [1.18.5]
### Changed
- The reader controls stay on screen for 6 seconds instead of 4; using them restarts the timer.

## [1.18.4]
### Fixed
- Tapping the reader's progress slider no longer snaps the thumb back to the old position; the EPUB and PDF bars hold the chosen spot until the reader confirms it.

## [1.18.3]
### Added
- A book on the Finished shelf is shown as 100% read in the grid, list and details; its saved position is untouched.

## [1.18.2]
### Fixed
- The A–Z rail now hides and returns instantly when selection starts or ends (the index is cached and the grid no longer re-lays-out).

## [1.18.1]
### Added
- Remove from library in the selection Actions menu, with a confirmation and the same undo as the single-book removal.

## [1.18.0]
### Added
- Removed books stay removed: folder scans skip them, and Settings → Removed books restores one or all.
- A ❝ button in both readers opens the book's saved quotes without leaving it.
### Changed
- Clean Duplicates now remembers its removals too.
- Database version 10 (`removed_books`).

## [1.17.0]
### Added
- Saved quotes: select a passage in an EPUB or PDF and keep it with its chapter or page and date.
- Book details gains a Quotes sheet with copy, share, reopen and delete; quotes are included in backups.
- Database version 9 (`quotes`).

## [1.16.0]
### Added
- A–Z index rail for shelves with 100 or more books in Title or Author order: tap or drag a letter, a bubble follows your finger with the letter and count, `#` for numbers and symbols.
- TalkBack users get jump actions on a single index node.
- The JVM unit tests now run in CI before the APK build.

## [1.15.5]
### Added
- The select-all icon toggles back to the previous selection when tapped again.

## [1.15.4]
### Added
- Mark as read in book details (sets Finished without moving your position).
### Changed
- The bulk Convert action appears only when the selection includes MOBI/AZW3 books.
- The selection bar's All button became a checklist icon with a spinner.

## [1.15.3]
### Changed
- The bulk action "Move to reading shelf" is now "Change reading status".

## [1.15.2]
### Changed
- The bulk action "Manage custom shelves" is now "Move to custom shelf".

## [1.15.1]
### Fixed
- A file sent from another app is imported once per launch; rotation no longer re-imports it.
- Reopen Last Book works after a previous open-with session.

## [1.15.0]
### Added
- Sort direction: an arrow beside the sort label flips A–Z / Z–A and newest / oldest.
- Collapsible drawer sections for reading status, formats and custom shelves.

## [1.14.1]
### Changed
- The built-in "Documents (PDF)" shelf is now "PDF".

## [1.14.0]
### Added
- Files added with Add File or open-with are also saved as a visible copy in `Downloads/MyEbookApp`.

## [1.13.7]
### Added
- Author credit in the credits: "built with Claude (Anthropic)".

## [1.13.6]
### Added
- In-app Credits from Settings, naming every third-party component and font.

## [1.13.5]
### Fixed
- The Recent drawer badge counts the books the Recent shelf actually shows.

## [1.13.4]
### Added
- The app's own code is licensed under GPL-3.0-or-later, with a section-7 permission for junrar/UnRAR.
- CI publishes every main build to a rolling `latest` release and tags create versioned releases.

## [1.13.3]
### Changed
- README rewritten; third-party notices and full licence texts added; in-app guide and docs expanded.
- Python regression tests repaired.

## [1.13.2]
### Changed
- Activity log and Converted original visibility moved from the drawer into Settings.

## [1.13.1]
### Changed
- The format badge sits bottom-left on covers; every cover shows its reading percent.

## [1.13.0]
### Added
- Built-in shelves: Comics (CBZ/CBR), PDF and Not in a custom shelf.

## [1.12.3]
### Changed
- Search debounces typing, needs at least 2 letters, and the FTS index is optimised on open and after scans.

## [1.12.2]
### Fixed
- Settings no longer loads the language-pack catalogue on open.

## [1.12.1]
### Changed
- System Back leaves a custom shelf for All Books; Settings' Done only closes the sheet.

## [1.12.0]
### Added
- Backup and restore to a `.zip` from Settings, optionally including the app's book files.

## [1.11.1]
### Fixed
- The Reopen Last Book switch moves immediately when tapped.

## [1.11.0]
### Added
- Reopen Last Book on Launch, a converted-EPUB folder picker, and Clean Duplicates are now wired.

## [1.10.1]
### Fixed
- PDF selection highlights align with the text baseline.

## [1.10.0]
### Added
- CBR comics through junrar (ZIP-based CBR uses the CBZ path).
- Delete file from device for the app's own copies; a Licences guide topic.

## [1.9.0]
### Added
- PDF text layer: word selection with Copy, Define, Translate and Speak; whole-PDF search; page read-aloud.

## [1.8.0]
### Added
- PDF reading, open-with from other apps, and Add File.

## [1.7.0]
### Added
- CBZ comics with ComicInfo.xml metadata, first-page covers and an LTR/RTL reader.

## [1.6.5]
### Fixed
- The Aa preview uses the real bundled fonts.

## [1.6.4]
### Added
- Live appearance preview in the Aa sheet.

## [1.6.3]
### Fixed
- AMOLED mode is truly pitch black; shelf dialogs separate Done with a divider.

## [1.6.1]
### Added
- A remembered grid/list toggle.

## [1.5.3]
### Changed
- Done is right-aligned in both shelf dialogs.

## [1.5.2]
### Changed
- The Create shelf drawer entry aligns with the others.

## [1.5.1]
### Fixed
- A single cream-on-charcoal cat icon replaces the runtime icon switcher, which crashed on MIUI.

## [1.5.0]
### Added
- Four selectable icon colourways (withdrawn in 1.5.1).

## [1.4.3]
### Changed
- Newly converted EPUBs appear in Recent at their conversion time.

## [1.4.2]
### Changed
- Recent shows recently opened books, newest first, including finished ones.

## [1.4.1]
### Changed
- The third sort option is now Recently opened.

## [1.4.0]
### Added
- Shelf sorting, opt-in auto-scan once a day on open, and a finished card at the end of a book.

## [1.3.1]
### Changed
- Reader top bar uses icons for Find, TOC and Rotate.

## [1.3.0]
### Fixed
- Page sync for read-aloud: a small script reports the text at the page's bottom edge, so pages turn when the voice reaches that line.

## [1.2.9]
### Changed
- Page-follow aims about 250 characters behind the voice and updates every 1%.

## [1.2.8]
### Fixed
- Read-aloud no longer repeats a chapter title; the spoken sentence is highlighted.

## [1.2.7]
### Fixed
- Page-follow reports the end of a finished sentence, so pages no longer turn early.

## [1.2.6]
### Fixed
- Audio focus is requested once; denial no longer blocks speech.

## [1.2.5]
### Fixed
- Page-follow locators no longer carry a guessed book-wide percentage.

## [1.2.4]
### Added
- Activity log is always available from the library menu.

## [1.2.3]
### Fixed
- Read-aloud ignores duplicate speaks and never reloads a chapter that is already playing.

## [1.2.2]
### Fixed
- Read-aloud repeats, queueing and text-position navigation.

## [1.2.1]
### Added
- A media session and notification with Play/Pause/Stop for read-aloud.

## [1.2.0]
### Added
- Read aloud with the phone's TTS engine: play/pause in the reader, chapter advance and a voice picker in Settings.

## [1.1.9]
### Added
- The heart on a library cover toggles the favourite directly.

## [1.1.8]
### Changed
- Custom shelves buttons stay hidden until at least one shelf exists.

## [1.1.7]
### Changed
- The favourite action shows only the fitting option: Add, Remove, or both for a mixed selection.

## [1.1.6]
### Changed
- Separate Add to favorites and Remove from favorites actions.

## [1.1.5]
### Added
- A small heart marker on favourited covers.

## [1.1.4]
### Changed
- The favourite heart moved onto the cover's top-right corner.

## [1.1.3]
### Changed
- The favourite button on book details became a heart icon.

## [1.1.2]
### Changed
- Online cover fetch asks for larger images; library thumbnails are 420px.

## [1.1.1]
### Changed
- Exported files are named "Title - Author"; only a cover you replaced is rewritten.

## [1.1.0]
### Added
- Sharing or sending an edited EPUB exports a copy with the corrected metadata and cover; the original stays untouched.

## [1.0.2]
### Fixed
- Removed subfolders are remembered and skipped by later scans; Include again undoes it.

## [1.0.1]
### Fixed
- Rescans backfill folder provenance for books added before the field existed.

## [1.0] — 2026-11-23
### Added
- First release: folder library with search, favourites, reading shelves and custom shelves; EPUB reader with themes and read-aloud; MOBI/AZW3 to EPUB conversion; metadata editing and covers.
