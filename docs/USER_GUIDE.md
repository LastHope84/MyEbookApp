# MyEbookApp user guide

For the current app version.

## Getting started

### Add a folder
Open the library menu (the three lines), tap Add Folder, choose a folder in Android's file picker and grant access. The app scans its subfolders, excluding hidden folders. Scanning can take time; a progress banner appears in the library, and a notification keeps the scan running while the app is in the background. You can pause, resume or stop from the banner. An unreadable book is kept with basic details instead of blocking the rest of the scan.

### Add a file
Open the library menu and tap Add File, then choose one or more EPUB, CBZ, CBR, PDF, MOBI or AZW3 files. The app copies them into its own storage, also saves a copy in Downloads/MyEbookApp, and adds them to the library. You can select several files at once. Files added this way are not tied to a folder; remove their library entry as usual.

### Supported files
The folder scanner finds EPUB, CBZ, CBR, PDF, MOBI, AZW, AZW3 and PRC files. EPUBs, CBZ/CBR comics and PDFs can be read in the app; MOBI, AZW, AZW3 and PRC appear in To Convert. Other formats are not added by this scanner.

### Open from another app
Tap a downloaded EPUB, CBZ, CBR or PDF and choose MyEbookApp. The app copies the file into its own storage, also saves a copy in Downloads/MyEbookApp, and opens it, so it keeps working even if the other app is closed. MOBI and AZW3 files are added to the library and appear in To Convert. Files opened this way are not tied to a folder; remove their library entry as usual.

### Add more or rescan
Use Add Folder again for another folder. After adding files to a saved folder, open the menu and tap Rescan Folders. The app stores access to selected folders; if a folder is moved or access expires, choose it again.

### Manage folders
Open the menu and tap Manage folders to see saved folders, add more, remove a folder, or open its subfolders. Adding a parent folder includes all its subfolders. Removing a folder removes its library entries, not the ebook files; reading progress and edits for those entries are lost. Removing a subfolder also skips it in future scans so its books do not come back; tap Include again on the same screen, then Rescan Folders, to restore them.

### Search the library
Type at least 2 letters in Search in the menu, then choose a shelf. Search applies to that shelf and matches indexed title, author, publisher, series and tags. Clear the search to see the full shelf. The view button in the top bar switches between the cover grid and a detailed list; the choice is remembered. The sort button orders a shelf by Title, Author or Recently opened, and its arrow shows which way the order runs. Tap the mode that is already active to turn it around (A to Z or Z to A, newest or oldest). The same menu carries Browse by series, tags or publishers, with a tick on the one in use. Tap a cover for its details and actions.

### Alphabet index
With 100 or more books on a shelf in Title or Author order, an A–Z rail appears at the right edge. Tap or drag a letter to jump there; a bubble beside your finger shows the letter and how many books start with it. # jumps to numbers and symbols, and a letter with no books jumps to where it would begin. Accented titles are grouped under their base letter, such as É under E, but they appear after Z in the list. The rail is hidden during search, on Recent, and while selecting books. With TalkBack, swipe to the Alphabet index and use its jump actions.

### Menu sections
The library menu groups shelves into collapsible sections: Reading status, Formats, Custom shelves and Add & scan. Tap a heading to expand or collapse it. All Books, Recent and Favorites stay visible above the sections, and Settings and User Guide sit at the bottom, level with the section headings.

### Browse by series, tag or publisher
Open the sort button in the top bar and choose Browse by series, tags or publishers. Series lists every series in the library with its book count, and opening one shows its books in series order, with the index beside the author. Tags and Publishers do the same for those fields. Series, tags and publishers come from the book's own metadata; when a book lacks them, edit the book's information to fill them in. Converted originals are hidden here like everywhere else.

### Search inside books
Searching the library matches titles, authors, publishers, series and tags. To search the words inside the books themselves, build the text index first: Settings, Library Maintenance, Build Text Index. It reads every EPUB and PDF once, which takes a few minutes and uses storage, and reports the resulting database size. After that, type in the library search field and tap Search inside books for "…" under it. Results show the matching passage with the book it came from; tap one to open that book. Delete Index removes the index and frees the space without touching your books.

## Shelves and book details

### Choose shelves
Tap a book, then tap the heart on its details page to add it to Favorites or remove it. Tap the heart on a cover in the library to add or remove a favorite without opening the book; it fills red when the book is a favorite and is hidden while you are selecting books. Under Change status, choose Unclassified, To Read, Reading or Finished. Select the matching shelf from the library menu. Favorites is independent of the one reading status.

### Reading status
You can change the reading shelf yourself without changing saved progress. When an EPUB opens successfully, an Unclassified or To Read book moves to Reading; a Finished book stays Finished when reopened. The reader attempts to mark a Reading book Finished at the end of its final reading-order section, including back matter. End detection is conservative and may miss some layouts, so change the status manually if needed. When the end is detected, a card offers Back to library or Keep reading. Book details also offer Mark as read, which sets the status to Finished without changing your saved position. A book on the Finished shelf is shown as 100% read; move it back to Reading to see its real progress again.

### Custom shelves
In the library menu, under Custom shelves, tap + Create shelf at the top and give it a name. Open a book and tap Custom shelves to add or remove it; the button appears once at least one shelf exists. A book can belong to multiple custom shelves as well as a reading shelf. Delete beside a custom shelf removes the shelf, not its books or reading progress.

### All Books, Recent and To Convert
All Books shows visible library entries. Recent shows the books you opened most recently, newest first, including finished books, comics and PDFs, plus newly converted EPUBs at their conversion time. To Convert lists visible MOBI, AZW, AZW3 and PRC entries. Counts in the menu exclude hidden originals and are independent of search.

### Built-in shelves
EPUB collects EPUB files, PDF shows PDF files, Comics (CBR/CBZ) collects comic archives, and To Convert lists MOBI, AZW, AZW3 and PRC entries awaiting conversion. These format shelves update automatically and can be searched and sorted like other shelves. Under Custom shelves, + Create shelf comes first, followed by shelves you created; Not in a custom shelf is last and shows books that are not on any of your custom shelves. Press Android Back from a built-in shelf to return to All Books.

### Details and path
Book details show available metadata and a Path. Tap the path to try opening its folder in a file manager. If that is not possible, the app copies a readable path instead.

### Remove from Library
In book details, tap Remove from Library. This removes the library entry, not the source file, and does not ask for confirmation. Its app-only edits, favorite, status and library progress entry are removed too. The app remembers the removal, so folder scans skip the file; restore it in Settings, under Removed books, or add the file again with Add File. If the book was added with Add File or opened from another app, book details also offer Delete file from device: that deletes the app's working copy and the library entry. A copy saved in Downloads/MyEbookApp is not removed. Your original download or source folder file is not touched, and folder books never show this option.

### Selection
Long-press a cover to enter selection mode; tap covers to select or deselect them. The select-all icon selects every book on the current shelf matching the active search, including books not yet loaded on screen; tap it again to return to the selection you had before. Actions lets you change reading status, move books to a custom shelf, change Favorites, remove the books from the library, share files, or convert MOBI and AZW3 books; the conversion action appears only when the selection includes one of those formats. If none of the selected books are favorites it offers Add to favorites, if all are it offers Remove from favorites, and with a mix it offers both. Favorite changes apply to every selected book after confirmation. In Move to custom shelf, Remove is available for the currently open custom shelf. Press Android Back or tap × to leave selection mode.

## Reading an EPUB

### Open and continue
Tap a book, then Read Book or Continue. The reader stores your position and progress for a library book; Continue returns to the saved position when available. EPUB layout and navigation depend on the book.

### Reader controls
Tap the middle of the page to show or hide the controls; a tap near the edge turns the page instead. They also hide automatically after a few seconds, and immediately when the page turns. The top bar has Back, Find, read-aloud and Aa; the bookmark is the ribbon on the page itself. The ⋮ menu holds Table of contents, Bookmarks and Highlights, then **Orientation ▸** (Auto, Portrait, Landscape, with a tick on the current one) and **Edit file ▸**, which is where the book's own editing tools live. The bottom bar has previous/next arrows, a position slider, page/position and percentage. Drag the slider to jump when the book supplies positions.

### Chapters and search
Tap TOC and choose an entry to jump there. If the book has no table of contents, the app offers reading-order sections instead. Tap Find, enter a word or name, tap Find and select a result. Results depend on the book's searchable text.

### Highlights
Select a passage and choose Highlight in the selection menu, then pick a highlight colour in the dialog. The app keeps the text, its chapter, the date and the colour. Saving the same passage again does not create a second highlight: the existing one is reused, and choosing a colour then changes it. Passages are matched by chapter, text and position, so selecting the same sentence slightly differently still counts as the same quote. Settings, under Library Maintenance, offers Remove Duplicate Highlights to tidy copies made before 1.26.2. Tap ❝ in the reader top bar to open the book's saved highlights without leaving it. Open the book's details and tap Highlights to read, copy, share, reopen or delete saved passages. The colour swatches in the Highlights sheet set how that passage is drawn: yellow, green, blue, pink or orange. Each highlight keeps its own colour, and it travels in backups. Reopening a highlight returns to the place it came from. In an EPUB the saved passage is also drawn in the page text as a soft yellow highlight, so your highlights are visible where you read them; in a PDF the same happens when the highlight came from a text selection. Highlights are included in backups and are removed with the book's library entry.

### Fixing words in a book
Sometimes a book arrives with a typo, a word the scanner mangled, or a line that should not be there. Select the passage and choose **Fix text…**, or open the ⋮ menu in the reader and choose **Fix text in this book…** to replace a word everywhere it appears. Leave **Replace with** empty to delete the text, and the checkbox closes up the double space a deletion leaves behind.

Only the words change: styles, images, chapters and the table of contents stay exactly as they were, and a passage broken by italics is reported rather than half-corrected. The book is edited in place, so make a backup first. After saving, tap **Reopen the book** to see the change, since the open reader still holds the old text. That book's entry in Search inside books is dropped, because it no longer matches the file.

### The book editor: Edit file
The reader's ⋮ menu holds an **Edit file** entry whenever Settings, Additional features has **Enable book editor** switched on. It opens in place to three tools, all of which change the book file itself rather than how it is displayed:

- **Fix text in this book** corrects a word everywhere it appears, as described above.
- **Chapters** lists the book's documents in reading order, with the title its own table of contents gives it, and lets you remove a chapter or move it up and down. Removing deletes the file from the book, its entry in the reading order, its entry in the package and its contents entry; a book with one document left is refused.
- **Stylesheets** lists the book's own CSS files with their sizes, including any the package forgot to declare. Open one to edit it.

Saving a stylesheet asks first and refuses anything that would not parse: it counts braces the way CSS counts them, ignoring comments and quoted values, and names the problem instead of writing a broken file. **Fill with generic CSS** puts a plain readable baseline into the editor, and **Add a generic stylesheet** writes that baseline into the book, declares it in the package and links it into every chapter — the repair Sigil and Calibre offer. The baseline sets spacing and alignment only; fonts, colours and page breaks stay with the book and the reader.

Nothing here can be undone, so back the book up first, and tap **Reopen the book** afterwards to see the change.

### Notes on passages
In the Highlights sheet, tap Add note beside a passage to write your own note; tap Edit note to change it and save an empty note to remove it. The note is shown under the passage. Notes travel in backups with the highlights. Notes are kept in the app only: the book file is never modified.

### Bookmarks
A bookmark marks a place rather than a passage. In an EPUB, tap the ribbon in the top-right corner of the page: it is faint while the page is unmarked and solid once bookmarked, and tapping it again removes the bookmark. In a PDF, tap the ribbon in the same corner of the page: it is always there, faint while the page is unmarked and solid once bookmarked, and tapping it again removes the bookmark. Bookmarks in the ⋮ menu list them, and Marks in the book's details does the same. In PDFs and comics a bookmark stores the page. Bookmarks are listed per book, open at their exact place, and travel in backups.

### Dictionary
Select a word in the book and choose Define in the selection menu. The app looks it up online, preferring Italian or English according to the book language. Search / Translate in Browser opens Wiktionary. Availability and definitions depend on the online sources.

### Listen (TTS)
Tap the play icon in the reader top bar to hear the book read aloud from your position. Tap it again to pause; tap once more to resume. Settings, Additional features, Read aloud lets you choose the **speech engine** — Google's, SherpaTTS or any other installed engine — and then the voice or language it offers. Engines that give the phone languages instead of voices, SherpaTTS among them, list their languages and expect you to pick the voice inside their own app. Voices marked "needs internet" require a connection. If an engine accepts the text and then says nothing, the reader names it and stops after a few seconds instead of waiting. While it reads, a notification and the phone's media controls offer Play, Pause and Stop. Reading continues if you switch apps; closing the book stops it.

## Reading comics (CBZ and CBR)

### Open a comic
CBZ files are added by the folder scanner like books. Tap a comic, then Read Comic or Continue. Pages open full screen, one at a time. Swipe left or right, or tap the left and right edges of the page, to turn pages. Tap the middle of the page to show or hide the controls.

### Controls
The top bar shows Back, the title and the current page out of the total. The bottom bar has a slider to jump to any page. Tap Left to right or Right to left to change page direction; Right to left suits manga. The choice is remembered for every comic.

### Zoom
Pinch to zoom in, drag to move around a zoomed page, and double-tap to zoom in or back out. While a page is zoomed, swiping no longer turns pages, so you can pan freely. Double-tap to return to the whole page, then swipe as usual.

### Comic details and progress
When the comic includes a ComicInfo.xml file, its title, writer, series, number, publisher, year, language and genre are used; the first page becomes the cover. Otherwise the file name is the title. The app remembers the last page and marks the comic Reading, then Finished when you reach the last page. Favorites, shelves, search and Recent work like they do for books.

### Sharing and formats
Share sends the original comic file. Comics are not sent to Kindle from this app. CBZ is a ZIP archive of images; CBR is a RAR archive, read with the UnRAR decompressor. See Licenses for the UnRAR terms.

## Reading PDFs

### Open a PDF
PDF files are added by the folder scanner or opened from another app. Tap a PDF, then Read PDF or Continue. Pages open full screen, one at a time. Swipe left or right, or tap the left and right edges, to turn pages; tap the middle to show or hide the controls.

### Controls and zoom
The top bar shows Back, the title and the current page out of the total, with Find and read-aloud icons when the PDF has text; the bookmark is the ribbon on the page itself. The ⋮ menu holds Bookmarks and Highlights, then **Double page**, **Rotate page 90°** and the screen orientation choices. The bottom bar has a page slider and the Left to right / Right to left switch. Tap the page counter to type a page and jump straight to it, which is quicker than dragging the slider through a long book. Pinch to zoom, drag to move around a zoomed page, and double-tap to zoom in or back out. A pinch smaller than a few percent is ignored rather than counted as a zoom, so the page cannot get stuck in a zoom you cannot see.

### Double page, rotation and orientation
**Double page** shows two pages side by side, for a tablet or any screen wide enough. The first page stands alone, the way a cover does, and every later pair faces each other; the page counter names the pair ("12–13 / 400"). Both pages can be selected from, highlights and search marks stay where they belong, and read aloud reads the facing page next even though the screen does not move. Turning off double page keeps your place.

**Rotate page 90°** turns the page a quarter at a time, for scans that arrived sideways. The picture and its words turn together, so selection, highlights and search still land on the right words, and the rotation is remembered for that book only.

**Screen** sets whether the reader follows the phone's own rotation (Auto), or holds Portrait or Landscape.

### Page labels
Many printed PDFs name their own pages, so the page printed on the paper ("A98", "xii", "12") can differ from the reader's page count. When the file carries those labels, the bottom bar shows both, for example "A98 · 94 / 400". PDFs without labels show the plain page number, as before.

**Go to page** accepts either: type `94` for the reader's page number, or type the label the book prints, such as `A98` or `xii`. Labels are matched ignoring case, and a page that carries no label can still be reached by its number.

### Select text
Press and hold a word to select it, even a single word: a one-word selection can be saved as a highlight like any other. Some PDFs draw a whole line as one run of characters. The app finds the words in it: at the spaces the file draws, when it draws them, and by measuring the gaps between letters when it does not. The action bar offers Copy, Define, Sentence, Highlight, Translate (when offline translation is enabled) and Speak; tap Sentence to expand the selection to the whole sentence. Tap elsewhere to clear the selection. Selection works while the page is not zoomed.

### Saved passages on the page
A passage saved with Highlight is drawn on the page in its colour, so you can see where your highlights are. The colour is stored with the passage, travels in backups, and disappears if you delete it. Passages saved before version 1.24 have no highlight, since the app did not record where they started and ended.

### Find and listen
Tap the search icon in the top bar to search the whole PDF. Results show the page and a short snippet; tap one to jump there, and matches are highlighted on the page. Tap the play icon to read the current page aloud; the current sentence is highlighted and the reader advances to the next page automatically. Tap again to pause. A selected passage can also be spoken from the action bar.

### Limits
Text features need a PDF with a real text layer. Scanned-image PDFs have no selectable text, so selection, search and read-aloud are unavailable there. Password-protected or damaged PDFs may not open. The PDF is named after its file name and the first page becomes the cover, unless you turn on **Use PDF titles** in Settings.

### Progress
The app remembers the last page and marks the PDF Reading, then Finished when you reach the last page. Favorites, shelves, search and Recent work like they do for books. Share sends the original PDF file.

## Reading appearance

### Open Aa
While reading, tap the page to show controls, then tap Aa. Swipe the sheet to see all options. Changes are saved as reader preferences and apply to the reader, not the library theme.

### Page and type
Choose Light, Sepia, Dark, AMOLED or E-Ink. Choose a typeface, including Dyslexic and Accessible, then adjust font size, line spacing and margins. Horizontal rows can be scrolled to reveal more choices; results may vary with the EPUB.

### Screen
Set orientation to Auto, Portrait or Landscape from the reader's ⋮ menu, under Orientation; in the PDF reader it is in the same menu, beside Double page and Rotate page. Adjust brightness or use Reset to Auto to return to system brightness. Adjust the warm filter. Fullscreen hides system bars while reading; swipe from the screen edge to temporarily reveal them.

### Double page
Turn on **Double page** in the Aa panel to read an EPUB as two facing columns on a screen wide enough to hold them. Readium lays the text out; nothing is cut. While vertical scroll is on it waits, because scrolling reads as one column.

### Behaviour
Switch volume-key page turning, vertical scroll, keeping the screen awake and the mini footer on or off. With volume-key turning enabled, volume down goes forward and volume up goes back. The footer shows chapter and progress when controls are hidden.

## Edit book information

### Edit locally
Tap a book, then Edit. If an EPUB is still being scanned, wait for its metadata scan to finish. Edit title, author, series and book number, tags (separate with semicolons), date, publisher and language. Use Change Cover to choose an image, or Remove to remove the app's cover. Tap Save or Cancel.

### Search online
In Edit, enter a title or author and tap Auto-Fetch Metadata & Cover. The title and author are sent to online catalogues. Choose a match, review its edition and select which available fields to apply. Apply to draft, then tap Save. A selected cover must finish downloading first. Unchecked fields stay unchanged.

### Original file
Edits and cover changes are saved in this app's library. The original ebook is not rewritten. When you share an edited EPUB or send it to Kindle, the app prepares a copy that includes the corrected title, author, series, tags, publisher, date, language and cover.

## Convert to EPUB

### Conversion
Choose To Convert in the menu, tap a MOBI or AZW3 book and tap Convert to EPUB. The app attempts to create a separate EPUB, adds it to the library and opens its details. Once a MOBI or AZW3 is successfully converted and linked, its original library entry is hidden by default, not deleted. Conversion can fail or produce imperfect results depending on the source; check the output. Failed conversions remain visible and the source file is kept.

### Show or hide originals
Open Settings and tap Converted original visibility. Switch on Show converted originals to reveal linked originals on shelves and include them in counts; switch it off to hide them again. Previously converted books cannot be linked automatically, so their originals remain visible. Hiding an entry never deletes its file.

### Where it goes
By default, converted EPUBs are in the app's private storage. In Settings, Choose folder saves converted EPUBs in a folder you choose, and Use app storage returns to app storage. If the chosen folder becomes unavailable, the EPUB is saved in app storage instead. App storage can be lost if the app is uninstalled or its data is cleared, so share important books to save a copy elsewhere.

## Share and Send to Kindle

### Share
Tap a book, then Share, and choose an app from Android's share sheet. The app prepares the book file as an attachment; you finish the action in the chosen app. If you edited the book's details or cover in the app, the attachment is a copy that includes those corrections; the original file is untouched.

### Kindle
In the library menu, open Settings, enter your Send to Kindle email and tap Save. Open an EPUB's details and tap Send to Kindle; choose an email app in the chooser, check the prepared message and send it yourself. A non-EPUB must first be converted for this button. Delivery depends on your mail app and Amazon's current requirements, including approved sender settings.

## Library settings

### Appearance
Open the library menu and tap Settings. Choose the app theme mode and accent; the accent row scrolls sideways. AMOLED Pitch-Black applies to dark app UI. Tap Done to close Settings.

### Reading statistics
Settings, Library Maintenance, Reading Statistics shows how long you have read in total and over the last seven days, how many books you have opened, and the books you have spent longest in. Time is counted only while a book is open, and sessions shorter than half a minute are ignored. These numbers stay on the device, and they travel in backups.

### Other settings
Use PDF titles reads the title and author a PDF carries inside the file and uses them instead of the file name, for new imports and for the PDFs already in the library when you press **Re-read PDFs already in the library**. It is off by default, because what a PDF says about itself is only a label someone typed when the file was made: publishers and converters usually fill it in properly, while Word, scanners and online archives often leave a file name, `Documento1` or a program's name. Values that look like any of those are ignored, and a field with nothing usable keeps the file name. Books whose details you edited by hand are never overwritten. Save your Kindle email here. Check for new books on open scans your folders when you open the app, at most once a day. Reopen Last Book on Launch opens the last book you were reading when the app starts. Check for updates asks GitHub once a day whether a newer build exists, by reading a small file committed to the project itself; when one does, the button names where the download comes from, which is the project's GitHub releases page. Switch it off to stop the request. Clean Duplicates removes duplicate library entries that have the same file name and size, keeping the one with the most recent activity; no ebook files are deleted. Clean Cache & Covers clears temporary working, share and reader copies and deletes cover images no book points at. Remove Duplicate Highlights removes repeated saved passages, keeping the copy with a note or a chosen colour. Removed books lists the entries you removed from the library so you can restore them.

### Storage
The storage summary shows app covers, converted EPUBs and temporary cache. Clean Cache & Covers also removes those temporary working, share and reader copies; it does not remove the original source ebooks or the app's converted EPUB folder. Avoid clearing it while an attachment is still being used by another app.

## Storage, safety and troubleshooting

### What is stored
The app keeps library records, metadata edits, favorites, reading statuses, progress and preferences on this device. Folder books remain in their original locations; access depends on Android's folder permission. Files added with Add File or opened from another app are copied into app storage and also saved in Downloads/MyEbookApp; the app's working copy is lost if the app is uninstalled or its data is cleared, while the Downloads copy stays. Back up your original files separately, and use Back up in Settings to save library edits, shelves, progress, quotes, notes, bookmarks, reading time and settings.

### Backup and restore
In Settings, Back up saves library entries, reading progress, favorites, shelves, covers and settings to a .zip file you choose. Include book files stored in the app to also save imported and converted books; books in your own folders are not copied. Restore replaces the library on this device after confirmation and never touches source files in your folders. A backup made by an earlier copy of the app, even with a different package name, restores its imported books and covers because the app rewrites its own file paths. On a new phone, re-add your folders so folder books can open again. The backup contains your Kindle email and library details, so keep it somewhere safe.

### Uninstall or clear app data
Clearing app data or uninstalling can remove library records, preferences, app-only metadata and EPUBs in private app storage. Copy important converted EPUBs out using Share before doing so. Original files in separately chosen folders are not removed by the library's Remove action.

### Missing or inaccessible books
Check that the file is in a selected folder and still accessible, then use Rescan Folders or add the folder again. If Android reports that folder access was lost, add the folder again and allow access. Clear any active library search and check All Books. Scans may take time.

### Scan details
If a scan stops, open the scan banner and tap Scan details, or open Settings and tap Activity log. The log shows which folder failed and why, and also records read-aloud events; include it when asking for help. Background scans may also be stopped by aggressive phone battery settings, so allow notifications and remove battery restrictions for the app.

### Book or conversion fails
Check that the source file is accessible and intact. The reader opens EPUBs; use Convert for supported non-EPUB entries. Not every source can be converted or read successfully. Keep the source and try another copy or app if needed.

### Online search or dictionary fails
Check your connection and try again. For metadata, try a shorter title or author and check the edition before saving. No results can also mean the catalogues are unavailable. For dictionary lookup, try a single word or the browser option.

### Kindle or sharing fails
Check that the file is still accessible and a suitable sharing or email app is installed. For Kindle, save the correct Kindle address, check the attachment and recipient in your mail app, send the message, and review Amazon's sender and delivery requirements.

## Licenses and credits

### Credits
MyEbookApp is a personal project by LastHope84, built with Claude (Anthropic). It is built with open-source software. Thanks to libmobi by Bartek Fabiszewski; the Readium Kotlin Toolkit and Readium CSS; Apache PDFBox; junrar and the UnRAR authors; Foxlet Translate by yinvoker, the Bergamot project, Marian, SentencePiece and ruy; Mozilla Firefox Translations and the model authors; AndroidX, Jetpack Compose, Material Components, Room, Paging, Coil, Kotlin and kotlinx.coroutines; and the font authors: Abbie Gonzalez (OpenDyslexic), Orange (Accessible DfA) and IBM (iA Writer Duospace / IBM Plex). Full licence details are in the repository's THIRD_PARTY_NOTICES.md and licenses folder.

### CBR (RAR)
CBR support uses the UnRAR decompression code by Alexander Roshal. The code is free to use in software that handles RAR archives, but may not be used to develop a RAR-compatible archiver. MyEbookApp only reads comics and never creates RAR archives.

### PDF text
PDF text extraction uses Apache PDFBox, licensed under the Apache License 2.0.

### MOBI conversion
MOBI and AZW3 conversion uses libmobi, licensed under the GNU Lesser General Public License v3.0 or later. libmobi is loaded as a separate shared library; its source is available at https://github.com/bfabiszewski/libmobi.

### Offline translation
Offline translation uses Foxlet Translate (MIT). Foxlet includes the Bergamot translator (MPL 2.0), Marian (MIT), SentencePiece and ruy (Apache 2.0), and other components; the full notices travel inside the app. Mozilla Firefox Translations models are downloaded only when you install a language pack and are licensed under MPL 2.0.

### Fonts
The reader's OpenDyslexic, Accessible DfA and iA Writer Duospace fonts are included with Readium under the SIL Open Font License 1.1.

### Other components
The reader uses Readium (BSD-3-Clause) for EPUB, AndroidX, Jetpack Compose and Material Components (Apache 2.0), Coil (Apache 2.0), Kotlin and kotlinx.coroutines (Apache 2.0), and junrar (UnRAR license). Full notices and licence texts are in the project repository's THIRD_PARTY_NOTICES.md and licenses folder.

### Project code
The app's own code is licensed under the GNU General Public License, version 3 or later. You may use, study, modify and redistribute it; derivative works must stay under the same licence and provide source. CBR support uses junrar under the UnRAR licence, with an additional permission allowing the combination; see the repository's LICENSE and LICENSE-EXCEPTION files.
