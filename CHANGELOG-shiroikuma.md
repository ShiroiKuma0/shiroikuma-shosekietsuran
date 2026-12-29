# Changelog — 白い熊 書籍閲覧

Everything built on top of stock Episteme, per release, newest on top. From the next release on, a section has two parts: “白い熊 書籍閲覧” with our changes, and “Upstream Episteme” with what upstream brings that the release newly contains. The sections below keep the shape they were published in.

## 1.0.62+026 — 2026-12-29

### 白い熊 書籍閲覧

- **A highlight made in a screenshot becomes a highlight in the book** (`add_highlight` of the automation door, asked by 白い熊 自由作業盤). The caller sends, as strings, `link` — the link it stores in the picture for that highlight (`shiroikuma-shosekietsuran://open?book=…&chapter=…&cfi=…&block=…&offset=…&page=…&quote=…&line=…`) —, `colour` (`#RRGGBB`), `kind` (`quote` or `lookup`; not stored) and `note`. The passage is found as the link finds it: in the chapter the link names or the one before or after it, on the page it names or the one before or after it, the words compared without their gaps, hyphens and capitals; the whole `quote` first, then `line`.
- **It is one of the book’s own highlights**, stored as a highlight made by selecting text is. In an EPUB it has the given colour and the place in the reader’s own terms, so every reading mode shows it. In a PDF or DjVu it has the nearest of the reader’s four colours, as they are set, and may run over the end of a page. `note` is its note.
- **The book need not be on the screen.** A book that is open takes the highlight into its reader at once; it is written to the book’s store in the same step. A closed PDF or DjVu is opened for the search. A closed EPUB is searched in what the reader has stored of the chapter — every chapter that was on the screen when `screen_state` was asked, or was read page by page; for any other the answer is “`ERROR:book not open`”.
- **The answer** is `result` = “`OK`” and `highlight_id`, with `added` (false where the passage was highlighted already — the id is then that of the highlight that is there, and nothing is changed) and `matched` (“`quote`” or “`line`”). Otherwise “`ERROR:bad link`”, “`ERROR:no passage`”, “`ERROR:book not in the library`”, “`ERROR:passage not found`”, “`ERROR:book not open`”, “`ERROR:cannot open the book`”, “`ERROR:no text in this kind of book`”, “`ERROR:busy`” (a reader that has only just opened the book), “`ERROR:no answer within 3500 ms`” or “`ERROR:failed:…`”. Nothing is shown on the screen for a failure. The method never removes or changes a highlight.
- **`screen_state` says the book’s language**: `language`, a BCP 47 tag (`en`, `cs`, `ja`, `en-GB`) from the EPUB’s own `dc:language`; a code of three letters is given as its code of two (`cze` → `cs`). It is left out where the book states none, and for every kind of book but EPUB. An EPUB is unpacked anew once when it is next opened, so that its language is known.
- **DjVu files show their covers.** The first page of a DjVu was meant to be its picture in the library from 1.0.62+024 on, but the books of a linked directory whose cover and metadata are still to be read were picked by a list of kinds that did not name DjVu, so they were never read. They are now: after the next scan of its directory a DjVu has its first page as its cover, and its own title and author where the file states them.
- `shiroikuma-shosekietsuran_1.0.62+026_arm64-v8a.apk`, signed; version code 660056. (`1.0.62+025` was built but not released.)

### Upstream Episteme

Nothing new: the base is v1.0.62, as in 1.0.62+001.

## 1.0.62+024 — 2026-12-28

### 白い熊 書籍閲覧

- **DjVu files are books.** A file ending in “`.djvu`” or “`.djv`” is taken into the library like a PDF and opens in the same viewer: scrolling and page turning, two pages side by side, zoom, night mode, bookmarks, the page slider. The decoder is DjVuLibre, built into the app; nothing is converted and the file is read where it lies.
- **The hidden text of a DjVu is used.** Where a file carries one, its words can be searched in the book and in the search over the whole library, selected, and answered through the automation door. A file without hidden text behaves like a scanned PDF.
- **Outline and links.** The file’s own table of contents is the reader’s, and a link on a page leads to the page it names or opens the address.
- **Title, author and cover.** Title, author, subject and keywords come from the file’s own metadata where it has any, otherwise the file name is the title; the first page is the cover.
- **Linked directories take DjVu without being set up again.** Each directory stores the kinds of file it takes, so on the first start of this build DjVu is added once wherever PDF is taken. A directory narrowed to other kinds stays as it is.
- **DjVu files open from other apps**: “Open with” and sharing offer 白い熊 書籍閲覧 for them.
- **Not for DjVu:** the text view, saving a copy, printing and the metadata editor — these work on a PDF’s own structure. The text view is no longer offered there.
- **“`#`” and “`?`” are ordinary characters of a file’s name.** The reader used to cut a name at either of them, as in a web address, so “Makoto #99 (…).epub” had no ending left: it was a book or not depending on the way its directory was scanned, and `rename_book` refused such a name as “`bad_name`”. A name is now cut only where it really is an address, or where it has no known ending as it stands.
- **`rename_book` takes DjVu files and names with “`#`” or “`?`”** (asked by 白い熊 製本). The other rules for a name are unchanged.
- **`rename_book` says “`ERROR:not_a_book`” for a file the reader does not take as a book** — an ending it does not read, or a kind its linked directory is not set to take. It used to answer “`ERROR:bad_name`” there, which now means only a name that is no plain file name, a changed ending, or the same name twice.
- DjVuLibre is licensed under the GNU General Public License, version 2 or later; its sources are in “`app/src/main/cpp/djvulibre/`”, unchanged, with the commit they were taken from.
- `shiroikuma-shosekietsuran_1.0.62+024_arm64-v8a.apk`, signed; version code 660054. (`1.0.62+023` was built but not released.)

### Upstream Episteme

Nothing new: the base is v1.0.62, as in 1.0.62+001.

## 1.0.62+022 — 2026-12-28

### 白い熊 書籍閲覧

- **A link that opens a book at a sentence.** `shiroikuma-shosekietsuran://open?book=…` names a book of the library, a place in it (chapter, CFI, block and offset, or page) and a quoted sentence. The book opens at that place in its ordinary reading view, and the sentence is marked there. 白い熊 自由作業盤 writes such a link into a screenshot it takes of this app, so a ringed sentence in a picture leads back to the sentence in the book.
- **The sentence is marked by a mark of its own, not by the search.** No search bar, no result list, no keyboard, and nothing is written into the annotations. The mark goes at the first touch, or after twelve seconds. Back leaves the book as after an ordinary opening; the place the reader had stored stays in the jump history as the way back.
- **The sentence is found whole** over the end of a line, over a word divided there, and over the end of a page — the part on each page is marked. Capitals, spaces and hyphens do not have to match. This holds in the scrolling EPUB reader, the paged one, vertical Japanese text and in PDFs, where the page scrolls to bring the mark to the middle. A sentence that is not found leaves the book open at the place the link names.
- **The link is not trusted.** It comes out of a picture, so it can open a book that is in the library and nothing else: no path is taken from it, nothing is imported and nothing is changed. A link that names no book, or a book that is not in the library, gives a short message. It is not offered to web pages.
- **The automation door answers what is on the screen** (`screen_state`): the book in front, the place of the first word on the screen, and the visible words with their places in whole screen pixels — zoom, scrolling, a spread of two pages and the window’s own place counted in — with each paragraph’s own place in the book. 自由作業盤 uses the words in the place of text recognition.
- **A book’s file can be renamed without losing what was read and marked in it** (`rename_book` of the automation door, asked by 白い熊 製本). A book is known by its file name, so a file renamed by another app used to become a new book with nothing in it. Here the rename and the move of everything stored under the book — reading place, bookmarks, highlights, notes, drawings, the settings of that book — are one step, taken while no scan runs.
- **A rename that is cut short is finished at the next scan.** It is written to “`ShiroikumaSyncData/renames.jsonl`” before the file is touched; a scan that finds a rename begun completes it before it lists the directory. A failure while moving the data puts the old file name back. A book that is open, a name that is taken and a name that is not a plain file name are refused with a reason.
- **製本 is let in for the rename only**: the export and the import of the app’s data are not open to it. A caller asking for a method it may not use is told so.
- Japanese texts for the two messages of the link.
- `shiroikuma-shosekietsuran_1.0.62+022_arm64-v8a.apk`, signed; version code 660052. (`1.0.62+018` to `1.0.62+021` were built but not released.)

### Upstream Episteme

Nothing new: the base is v1.0.62, as in 1.0.62+001.

## 1.0.62+017 — 2026-12-27

### 白い熊 書籍閲覧

- **Two pages side by side in a PDF, in vertical scrolling too.** A new button in the bar, beside the moon, switches the book in front between one page and two. Two pages stand in one row at one height, fill the width together and meet at the spine; the rows scroll up one after the other. Before, a spread existed in page-turning mode only, as one setting for all books.
- **The choice is remembered for each book**, and it holds in both reading modes: in page-turning mode the same button switches the spread. A book never switched follows the general “PDF page spread” setting, which is whatever was chosen last.
- **The pairs come from the file where it says so.** 白い熊 走査 marks every page of its exports as a left page, a right page or a page that stands alone, and writes the reading direction. A left page directly followed by a right page is one row — a right page then a left one in a book read from the right. A left or right page without its mate keeps its half; a page that stands alone is centred at the height of a usual row, so a cover comes out at about half the width and a double page taken as one picture at about the whole of it. A mark that does not fit the page count is ignored whole.
- **A file without the mark pairs by position**, and **“First page alone” is remembered for each book** as well: it decides whether the pairs are 1–2, 3–4 or 2–3, 4–5.
- **The page spread is offered in Visual Options in vertical scrolling too.** It used to vanish there without a word.
- **The page stays over the switch.** Switching to two pages shows the row of the page that was in front, whole and in the middle where it fits; switching back returns to exactly the view that was left, as long as the book is still on that row. A page read enlarged keeps its zoom and the part that was in the middle of the screen.
- **Zooming out goes further**: to half of the zoom that shows a page whole, so two pages — or two rows of two — fit the screen under each other. The reader used to stop at the whole page. The zoom reset brings a zoomed-out page back.
- **The header names both pages of a row**, “48–49/193”, and so does the label shown while the slider is dragged. The spread label of page-turning mode has the same dash.
- **The small page-number label of a left page stands at its outer corner**, clear of the text at the spine.
- Drawing, the ink selection with its lasso and edit bar, text boxes and the eraser ring take the page’s place in its row into account.
- **Editing a PDF’s metadata now updates its XMP block as well.** A PDF says its title, author and tags in two places, and programs differ in which they believe; an edit made here was not seen by those that read the XMP block first, 白い熊 走査 among them. Title, author (several writers joined with “ & ” become one entry each), tags and description are brought in line; everything else in the block stays byte for byte. No block is created where there is none, and a block that cannot be read is left alone without failing the edit.
- The page marks and the reading direction of a 白い熊 走査 export survive a metadata edit; a unit test guards it.
- `shiroikuma-shosekietsuran_1.0.62+017_arm64-v8a.apk`, signed; version code 660047. (`1.0.62+014` to `1.0.62+016` were built but not released.)

### Upstream Episteme

Nothing new: the base is v1.0.62, as in 1.0.62+001.

## 1.0.62+013 — 2026-12-25

### 白い熊 書籍閲覧

- **Night mode for PDFs, one tap in the bar.** A moon beside the palette turns every PDF page black with yellow text; the sun that takes its place brings the pages back as they were. The theme chosen under the palette is not touched, and picking a theme there ends night mode. The state is remembered and holds for every PDF, in both reading modes and in the page thumbnails; the page number in the corner of a page takes the night text colour. Scanned pages turn too, also when images are set to keep their colours; pictures inside a page then still keep theirs. The button can be moved, put in the bottom bar or hidden under Customize Toolbar.
- **A highlight in a PDF can run on to the next page.** Drag a handle over the end of the page onto the other; the magnifier and the strip of text follow. It is one highlight: one entry in the list, one sheet with the whole text, one colour, note and deletion. A word divided at the end of the page is put together in the text. In the file it is kept as one ordinary highlight per page, so syncing and saving into the PDF work as before; other versions of the app show its parts singly. It needs pages that carry their own text.
- **Running heads, page numbers and running feet between the pages are left out** of such a highlight, where they are recognised: a page number alone, a line the pages around have too, or a number beside capitals. **Header and footer** in its sheet lists the lines at each page end it runs over, each with a switch, to leave out or take in what was not recognised rightly. The choice stays when the borders are moved.
- **The borders of a saved highlight can be moved**, over pages too. A long press on it, or “Move borders” in the sheet a tap opens, puts the handles at its ends. Each time a handle is let go the highlight takes the new range and keeps its colour, style, note and comments; a tap on the page ends it. A long press on a highlight therefore no longer starts a new selection there.
- **Selecting text in a PDF: the letters taken are shown as text**, in a strip over the magnifier. In a scan the letters of the text layer stand a little beside the printed ones, so the coloured ground on the page could leave out a word's first letters unseen. The end being dragged stands in the middle of the strip as an upright line; the taken text is bold on the colour of the selection, the text left out dim beside it.
- **A much larger magnifier, clear of the finger**, in PDFs and in the app's own text readers, paged and scrolling. It is up to 600 × 160 dp, as wide as the window allows, shows the lines above and below the selected one, and is 1.6 times as large as the text on the screen at any zoom of the page. It stands well above the finger; near the top of the screen it becomes lower, then moves beside the finger.
- **The brightness swipe works in PDFs too.** Swiping up or down on the left third of the page slides the brightness in single percents, as in the books, with the same readout and the same switch on the 白い熊 UI page. Pages are scrolled from the middle or the right. While text is selected, while drawing, with two fingers and in the one-hand zoom the swipe stays out of the way.
- **UI page: a search field** above the chip index finds any item of the page — headings, labels, descriptions and options — in every language of the app at once. A tap on a hit unfolds the section, scrolls to the item and flashes it.
- **UI page:** a new section “PDF pages” with the night-mode switch and the two night colours, page and text.
- The text of a highlight no longer shows a box where a word is divided at the end of a line.
- `shiroikuma-shosekietsuran_1.0.62+013_arm64-v8a.apk`, signed; version code 660043. (`1.0.62+007` to `1.0.62+012` were built but not released.)

### Upstream Episteme

Nothing new: the base is v1.0.62, as in 1.0.62+001.

## 1.0.62+006 — 2026-12-25

### 白い熊 書籍閲覧

- **New books keep their author and cover.** When a second rescan followed right behind the one that found a new book, it cancelled the reading of that book's author and cover, and nothing started it again until another book arrived or a full sync ran. A rescan now starts it whenever books are still waiting for it.
- **An interrupted reading keeps its results.** Books already read when a rescan interrupts are saved; the one being read at that moment is read again next time, not recorded as having no author and no cover. With several synced directories, one no longer cancels the reading of another.
- **EPUB metadata is read directly from its place in the file.** Title, author, tags, series and cover are looked up in the zip's own table of contents; before, everything stored ahead of them was unpacked first, more than once per book. This spares processor time when many books are added. A file whose table of contents is damaged is read the old way.
- `shiroikuma-shosekietsuran_1.0.62+006_arm64-v8a.apk`, signed; version code 660036. (`1.0.62+005` was built but not released.)

### Upstream Episteme

Nothing new: the base is v1.0.62, as in 1.0.62+001.

## 1.0.62+004 — 2026-12-23

### 白い熊 書籍閲覧

- **Books with several authors.** An author tag such as “John Doe & Jane Doe” is read as two authors. The author filter of the library lists each of them once, searching it for “Doe” finds both, and choosing one shows every book they wrote, alone or with others; the tag filter then offers the tags of those books too. A tap on a name in the author line under a book filters by that name. The author field of the metadata editor suggests single names and completes the one after the last “&”.
- **EPUBs with several author tags.** An EPUB that lists its authors in separate tags is shown with all of them, joined as “John Doe & Jane Doe”; before, only the first was read. A person marked in the file only as an illustrator, translator or the like is not counted as an author, unless nobody is marked as one. Cached books are parsed again once.
- **Kindle and FB2 files with several authors.** All authors of a MOBI file are read, not only the first, and those of an FB2 file are joined by “&” instead of commas, so the author filter lists each of them. In an FB2 file only the authors of the book count, no longer the maker of the file or the authors of the original of a translation; opening such a book no longer runs all names together.
- **Books already in the library** are read once more in the background on the first start and their authors corrected; an author edited by hand stays.
- **Metadata editor.** Saving other changes to an EPUB with several author tags no longer drops the further ones.
- `shiroikuma-shosekietsuran_1.0.62+004_arm64-v8a.apk`, signed; version code 660034. (`1.0.62+002` and `1.0.62+003` were built but not released.)

### Upstream Episteme

Nothing new: the base is v1.0.62, as in 1.0.62+001.

## 1.0.62+001 — 2026-12-20

### 白い熊 書籍閲覧

- Rebased onto Episteme v1.0.62; the build counter starts again at +000.
- **First release with the filter look** of 1.0.61+011, which was built but not released: one head for the library home, “Listen” and the annotation library — search field with the count, a share bar of the reading states, filter tokens, a fold-under with live filtering, chips that are dragged to reorder and pin, and a “Filters” section on the UI page. The full list is in the section “1.0.61+011” below.
- **The Winter theme is off until switched on.** Upstream turns the snow on by default; here “Winter theme” in App Theme starts off.
- **Table of contents.** Upstream's EPUB 3 navigation document is read first, its NCX fallback second; our contents-page table of contents still stands in when either names next to nothing. Cached books are parsed again once.
- **AI provider settings.** Upstream's new texts for providers, models and voices, which it wrote in English in code, are shown in Japanese. The screen follows the theme: “Add provider” and the model buttons are pills; “Add model ID”, “Add TTS model” and “Add voice ID” are rows with a plus icon and a ›; a provider row has a key icon and a red bin; “Remove provider?” has the red frame of a deleting dialog; the “Custom” and “Read aloud only” badges are outlined, not filled; the preset list has icons.
- The line-height limits of the reader format sheet (down to 0.3) are carried into upstream's new defaults file.
- Japanese for upstream's new strings (“Winter theme” and its description).
- `shiroikuma-shosekietsuran_1.0.62+001_arm64-v8a.apk`, signed; version code 660031. (`1.0.62+000`, version code 660030, was the first build on the new base and was not released.)

### Upstream Episteme v1.0.62

**Winter theme**

- Added a Winter theme (toggleable in App Theme) with falling snow, settling snow drifts, and frosted Continue Reading and book cards across the home library.
- Respects reduced motion and e-ink display mode by rendering static settled snow without continuous animation.

**BYOK AI & TTS**

- Replaced the fixed Gemini/Groq setup with user-added BYOK providers supporting OpenAI-compatible and native Gemini APIs, with one-tap presets for 20 providers (Gemini, OpenAI, Claude, Groq, OpenRouter, DeepSeek, xAI, Mistral, Together, Cerebras, Fireworks, Perplexity, Moonshot, Z.AI, NVIDIA, SambaNova, DeepInfra, Nebius, Novita, and Cohere).
- Legacy Gemini and Groq keys continue to appear as provider rows, and custom providers are stored encrypted with Android Keystore.
- Fetches available models live per saved key in parallel (with Gemini generation-method filtering) and lets you add custom model IDs and names to any provider.
- Saved Fish Audio keys now appear in the providers list with a read-aloud badge and key status; removing the row clears the Fish key and TTS selection.
- Cloud TTS pickers (Gemini and Fish) now accept provider-scoped and custom models from live listings, preserve user-added models, and normalize retired or mismatched speaker IDs automatically.
- Replaced the overflowing add-provider dropdown with a bounded picker dialog that stays clear of the system navigation bar, and improved error messages for 400, 401, 404 (missing model), and 429 responses.

**PDF reader & annotations**

- Replaced the wide PDF annotation side arc with a slim scrollable vertical rail and hid the annotation dock while actively drawing so it stays out of the way.
- Improved annotation dock footprint and layout: minimized docks collapse to a compact handle on every edge, snap previews are more reliable, and floating docks use a compact 5×2 tool palette.
- Fixed zoom flashing and snapping back to 100% in paginated PDFs with realistic page turns enabled (#582).
- Fixed inaccurate PDF reading progress by tracking the visible spread end, refreshing saves when layout or spread settings change, mirroring Text View progress back to the source PDF, and rounding progress consistently across Home and Library cards.
- Added a consistent pagination viewer backdrop outside PDF pages so realistic page turns no longer reveal the app theme behind the sheet.

**PDF reflow (Text View)**

- Added multi-column layout detection, table parsing, image downscaling, footnotes, and drop cap support.
- Improved text grouping and element ordering, and added staleness checks so outdated cached reflow output regenerates automatically.

**EPUB reader & annotations**

- Added support for EPUB 3 navigation document tables of contents when valid (with NCX fallback) and fixed flattening so entries grouped under target-less headers are no longer dropped. Existing affected books re-extract automatically once.
- Fixed selection popup dismissal taps leaking through to reader chrome, links, page turns, and other tap actions across EPUB and PDF readers.
- Fixed mobile annotation sheets so the note field clears the keyboard (IME) instead of rendering behind it (#626).

**Read-aloud (TTS)**

- Added a session wake lock and decoupled page/chapter chaining from the Compose lifecycle so background playback reliably continues across page and chapter boundaries with the screen off.
- Unified the Gemini TTS voice catalog in shared code and fixed a drifted voice description.

**Library & account**

- Fixed the library filter sheet clipping tags and crushing the Apply button on shorter screens by making filter sections scroll above a pinned action row (#655).
- Fixed Pro accounts hitting out-of-credits gates on paid AI features by resolving Pro across legacy and active entitlement sources, keeping last known entitlements on transient listener errors, and centralizing paid AI rules (summaries and Smart Dictionary are included with Pro; recaps still require balance).

**Performance & stability**

- Optimized PDF text selection and background tasks with re-entrant PDFium locking, foreground interaction priority so background indexing yields during selection drags, and windowed text fetching.
- Reduced unnecessary work with lifecycle-aware UI state collection, lightweight file-name-only database queries, and caching optimizations.
- Bug fixes and performance upgrades.

## 1.0.61+011 — 2026-12-20

### 白い熊 書籍閲覧

The filter look of the black-yellow theme — one head for every list that is narrowed:

- **Library home.** The four stacked rows (sort pill and icons, state chips, Author and Tag pull-downs, and the filter sheet with its “Apply” button) are replaced by one head, about half as tall:
  - **The search field** is framed and shows the count, “found / all”, a small ✕ beside it that clears every filter while one is on, and a ⋮ with the screen's other actions: list or grid layout and its three sliders, “Rescan for new books”, “Annotations” and the UI page.
  - **A share bar** of the three reading states — unread, reading, finished — each segment as wide as its share. A tap on a segment chooses that state, a tap on the chosen one goes back to all; held, it shows the state's name and count.
  - **The filter row** shows only what is on, as tokens with a ✕ — or, when nothing is on, the pinned filters “Author” and “Tag” as thin chips — and the fold button with the number of things that are on.
  - **The fold-under** opens in place, as the first item of the list: “State” with counts, “File type”, “Source”, “By” (Author and Tag, each opening a list with search-as-you-type inside the fold-under) and “Sort by”. “All” / “Less” switches between one line per group and every chip in view; “Clear” switches everything off. It stays open until it is folded, also after the app was closed.
  - Filtering is live: there is no “Apply”. The Author and Tag filters still compound.
  - A read status or tags chosen in the old filter sheet are carried over once: the status into the state, the first tag into the Tag filter.
- **“Listen”.** The same head in place of the source switcher, the search field, the item count, the sort menu and the status chips: search field with the count, a share bar of not started / in progress / completed, tokens, and a fold-under with “State”, “Source” (All, Audiobooks, TTS) and “Sort by”.
- **Annotation library.** The search field with the count, and “Group by” (Book, Tag, Color) as a line of the fold-under; a grouping other than by book is a token.
- **Dragging.** A chip held and carried moves within its group; a group line moves by its heading; carried up into the row a filter is pinned, carried back down it is unpinned. Held and let go, a chip says what it does. Order and pins are kept per screen and travel in the UI page's export.
- **UI page:** a section “Filters” with thirteen colour roles (the frames, the count, the badge, the three states, file type, source, author, tag, sort order) and eight measures as sliders (frames, glow, bar heights, dimming, badge, chip height); “Reset filter order” in Maintenance.
- A chosen chip has a thick frame in its colour, bold text and a soft glow — never a fill.
- English and Japanese for every new text.
- `shiroikuma-shosekietsuran_1.0.61+011_arm64-v8a.apk`, signed; version code 660029.

### Upstream Episteme v1.0.61

Nothing new: the base is the same as in 1.0.61+000.

## 1.0.61+010 — 2026-12-12

### 白い熊 書籍閲覧

- **A footnote number no longer pushes its line down.** In the scrolling reader, a line that carries a raised footnote number (“<sup>12</sup>”) gained a gap above it, as if it had a top padding — the more visible the tighter the line height. The raised number, and the link inside it, carried the full line height on its shifted baseline and so stuck out of the line. Raised and lowered runs (`<sup>`, `<sub>`) now have no line height of their own: the number is drawn in the space the line already has, and every line of a paragraph keeps the same distance. In horizontal and vertical writing.
- `shiroikuma-shosekietsuran_1.0.61+010_arm64-v8a.apk`, signed; version code 660028.

### Upstream Episteme v1.0.61

Nothing new: the base is the same as in 1.0.61+000.

## 1.0.61+009 — 2026-12-11

### 白い熊 書籍閲覧

Library home — the Author and Tag filters:

- **The Tag menu has a search box at the top** (“Search tags…”, 「タグを検索…」), filtering as you type, like the Author menu.
- **The two filters compound.** With a tag chosen, the Author menu lists only the authors of that tag's books; with an author chosen, the Tag menu lists only that author's tags.
- **A tag that no book carries is not offered** in the Tag menu.
- **A set filter is visible at a glance:** the Author or Tag pill takes the thick frame and bold text while its filter is set, and the clear-filters icon turns red.
- The Tag pill shows a seeded tag under its Japanese name once it is selected, as the menu already did.

Tags:

- **No more duplicate tags.** The library backfill and the metadata worker both create tags from a book's embedded subjects; they could each create the same name at the same moment. They now share one lock.
- **Existing duplicates are merged on start.** Tags with the same name (compared without case) are folded into one — a seeded tag if there is one, otherwise the one with the most books, otherwise the oldest — and the others hand it their books before they are deleted.

File information:

- **The page shows all its cards again.** The wrapper that makes the page's text selectable stacked the cards on top of each other, so that only the last one and the tails of the others were visible. They now sit one under another and the page scrolls as a whole.
- **Order: title, Tags, Summary, Metadata, File.**
- **The Tags card is one line:** the heading, the tags, and the “Add / Edit” pill; the “Library tags” line is gone.
- **Tags are labels, not pills:** small square-cornered boxes with a thin dim frame — no red fill, no dot — here, in the library list rows and in the reader's file information.
- **The summary shows its beginning,** up to about eight lines, and the “…more” pill appears only when the text really is taller than that. The pill's frame no longer cuts into its first letter.
- The cover menu loses its “Tags” row — tags are set in File info — and the “File info” icon is blue.

EPUB chapter titles:

- **A file without a title takes the title of the section it belongs to.** A file with no table-of-contents entry and no heading of its own used to be called “Chapter N”, N being its position among the book's files — “Chapter 16” on a page headed “CHAPTER 5”. It now carries the title of the nearest earlier table-of-contents entry.
- **A book with an empty table of contents gets it from its own contents page.** Where the machine-readable table of contents names fewer than a quarter of the book's files (a single “Start” entry, typically), the links of the book's own contents page are used instead — the page the book's metadata marks as its contents, or the early page that links to the most files. The reader's footer shows the real chapter title and the contents drawer lists every chapter.
- EPUBs opened with an earlier build are parsed again once, on their next opening.

Drawer, About, Help:

- **“白い熊 書籍閲覧 UI” is the first row of the drawer,** above Settings.
- **Nothing leads to upstream's pages any more:** the “Support the Project” row, the drawer's footer with privacy policy, terms and licences, the same three rows in About, and the e-mail card in Help & Feedback are gone. The GitHub rows, which open this fork, stay.

- `shiroikuma-shosekietsuran_1.0.61+009_arm64-v8a.apk`, signed; version code 660027. Builds +002 to +008 were steps towards it and are not released.

### Upstream Episteme v1.0.61

Nothing new: the base is the same as in 1.0.61+000.

## 1.0.61+001 — 2026-12-11

### 白い熊 書籍閲覧

- **The brightness swipe slides in single percents.** A vertical swipe on the left third used to jump 8 % for every 48 dp of finger travel — far too coarse at night, when one percent is already a visible difference. It now moves 1 % for every 8 dp, continuously, from 1 % to 100 %, with the live readout following each percent. The same in the companion panes of parallel reading. The right-third font-size swipe keeps its step.
- `shiroikuma-shosekietsuran_1.0.61+001_arm64-v8a.apk`, signed; version code 660019.

### Upstream Episteme v1.0.61

Nothing new: the base is the same as in 1.0.61+000.

## 1.0.61+000 — 2026-12-10

### 白い熊 書籍閲覧

Rebased onto Episteme Android v1.0.61 (oss); all 92 commits of ours are kept.

- **The database guard covers upstream's new schema.** Upstream moves the database from schema 40 to 43; our one constant `SCHEMA_VERSION` is 43, so the library is copied aside as `reader_database.v40.bak` before the first migration runs.
- **The library rescan keeps its single streaming walk** and hands audio files to upstream's new Listen library on the way, instead of collecting them as books.
- **Pin-point fragment jumps live in upstream's new TOC routine.** Upstream moved table-of-contents navigation into one helper; `window.readerJumpToAnchor` and the chunk lookup on the Kotlin side now sit inside it.
- **Saving the reading position** uses upstream's cheap lookup of the book id first and falls back to our lookup over the path.
- **Japanese for everything upstream added:** the 32 new strings, and 17 texts of the e-ink settings and the audiobook player that upstream wrote only in code. The texture upstream renamed to “Newsprint” is 「新聞紙」.
- The stop-playback entry in upstream's new audiobook player is a pill menu row like the others.
- **The reader's content lambda is back under the capture limit.** Upstream's additions took it to 256 argument words, one more than a method can take; six words of ours are folded into the reader's state holder and into helpers, which leaves it at 250.
- `shiroikuma-shosekietsuran_1.0.61+000_arm64-v8a.apk`, signed; version code 660018.

### Upstream Episteme v1.0.61

Upstream's release notes, verbatim:

#### E-ink display mode
- New device-local e-ink profile with monochrome or color panel and paper/ink polarity.
- Motion is reduced app-wide, with instant page turns and honest grey color controls.

#### Listen & audiobooks
- Audiobooks import as one Listen-only book; files and folders are grouped and later imports merge into it.
- Audiobooks stay out of Home, shelves, counts and recent files.
- Keep listening while reading, with a compact reader bar and passage stepping for generated narration.
- Refreshed player visuals and continuous media-overlay playback.

#### EPUB reader
- Fixed TOC navigation for split spine documents; open tabs now follow chapters.
- Removed the top page gap and fixed zoomed ink offset and stylus page turns.
- Auto-scroll gains a help legend, chapter advance defaults and reliable chapter-top jumps.
- Epub pagination mode rendering updates.

#### Documents & imports
- DOCX/DOC/ODT imports now get real chapters and a working table of contents from a shared outline.
- OPDS downloads now follow HTML interstitial pages.

#### PDF & sync
- Deleted annotations no longer reappear from another device; conflict copies are cleaned up during folder sync.
- Fixed reader crashes from invalid CSS and PDF heights.

#### Performance & stability
- Faster cold start with a baseline profile, and cheaper page turns via new database indexes and a separate EPUB progress table.
- Faster pagination, viewport-sized cover and image caching, and less main-thread work in the library.
- Low-memory cache releasing and safer cover cache pruning.

#### Other
- Doubao added to Android translate lookups.
- Bug fixes and performance upgrades.

## 1.0.60+017 — 2026-12-10

### 白い熊 書籍閲覧

On top of `1.0.60+015`; build `1.0.60+016` was delivered for testing only and is contained here.

- **The frame of every bottom sheet follows the sheet.** It was drawn where the sheet stands before it slides up — a stray yellow rectangle over the top of the screen, while the sheet itself had no frame below its first lines (most visible in the tag sheet). The frame is now part of the sheet and moves with it, also while it is dragged.
- **Every checkbox is in the theme.** Outlined, never filled: a check mark when chosen, an empty box in the dim yellow when not.
  - In the tag sheet the box has a third state: a dash when only some of the selected books carry the tag.
  - The same box marks the choices everywhere else: the directories chosen for Cloud sync, the export sheet, choosing shelves for a book and books for a shelf, and the font list's family and font selection.
- `shiroikuma-shosekietsuran_1.0.60+017_arm64-v8a.apk`, signed.

### Upstream Episteme v1.0.60

Nothing new: the base is still Episteme Android v1.0.60 (oss).

## 1.0.60+015 — 2026-12-08

### 白い熊 書籍閲覧

No change in the app itself: this build is `1.0.60+014` under the new numbering.

- **The version code is a plain number of its own** — 660015 for this build — raised by one with every build and never reset, instead of being computed from upstream's code.
- **The build counter starts again at `+000`** on each new upstream version.
- **A build never overwrites an older APK** of the same name.
- This changelog is now `CHANGELOG-shiroikuma.md`.
- `shiroikuma-shosekietsuran_1.0.60+015_arm64-v8a.apk`, signed.

### Upstream Episteme v1.0.60

Nothing new: the base is still Episteme Android v1.0.60 (oss), as in `1.0.60+014`.

## 1.0.60+014 — 2026-12-07

Base: Episteme Android v1.0.60 (oss). On top of `1.0.60+013`.

### Reader

- **The page info bar can take the page background.** The strip with the clock, the chapter and the percentage is filled with the page's own colour instead of a tint — pure black on a black page.
- **Compact height.** The bar is one line tall: no padding above or below the text, and no extra allowance for the rounded corners. The chapter title stays on one line; a long one shrinks, then ends in an ellipsis.
- **Separator line.** A faint hairline in the text colour on the edge of the bar that faces the page — the top edge of a bottom bar, the bottom edge of a top one.
- **Each is a switch** in the reader's Visual Options, under the bar's position: “Page background”, “Compact height”, “Separator line”. All three are on by default; with all three off the bar is upstream's.

### Japanese

- The six new texts are translated.

### Packaging

- `shiroikuma-shosekietsuran_1.0.60+014_arm64-v8a.apk`, signed, version code 660014.

## 1.0.60+013 — 2026-12-05

Base: Episteme Android v1.0.60 (oss). On top of `1.0.60+004`. Builds `+005`–`+012` were not released.

### UI & theming

- **Every dialog has the dialog frame** — a 2 dp frame in the dialog-frame role, upstream's dialogs included; dialogs that drew a frame of their own no longer show two.
- **Bottom sheets and floating panels are framed** too, with a role of their own, “Sheet frame” (37 roles now).
- **Destructive confirmations are red**: the confirming pill of a delete, remove or reset dialog takes the delete red, in nine of upstream's dialogs as well.
- **Dialog buttons follow the pill rule by their slot**: the confirming action is the thick, bold pill, the dismissing one the thin pill.
- **An icon on every list row** of upstream's sheets and pickers (23 lists), coloured by what the row does.
- **Row icons sit on the first line of their label**, as tall as that line, instead of in the middle of a tall row.
- The colour picker, the Export / Import panel and the page-turn preview read their colours from the roles.

### Japanese

- **Upstream's English that was written in code is translated.** Texts upstream wrote as literals — banners, toasts, reader and PDF messages, the font download errors, audiobook rows, “Chapter N”, “Page N”, “Part N/M”, the read-aloud voice settings, the theme panel, validation messages, accessibility descriptions — are resources now, in English and Japanese.
- **Labels that models carry in English are looked up when shown**: the reader and PDF toolbar tools, “Always Show / Sync with Menus / Always Hide”, the format steppers, screen orientation, textures, theme presets, lookup services and the voice descriptions.
- **Texts upstream looked up by a name that did not exist** (80 keys) are defined in both languages.
- **The five seeded tags** — To Read, Reading, Finished, Favorites, Reference — are shown as これから読む, 読書中, 読了, お気に入り, 参考資料. The stored rows are untouched, a renamed tag keeps its name, and a search finds the tag under either name.
- Code that has no screen around it reads its texts in the app's own language, so the “App language” choice holds there too.
- “Directory” instead of “folder” in the texts touched.
- The Japanese file holds every key of the default one (2,879 strings, 38 plurals).
- Left in English on purpose: the AI prompts, and names — fonts, search services, voices.

### Packaging

- Texts looked up by name are kept from the resource shrinker (`res/raw/keep.xml`).
- `shiroikuma-shosekietsuran_1.0.60+013_arm64-v8a.apk`, signed, version code 660013.

## 1.0.60+004 — 2026-12-05

Base: Episteme Android v1.0.60 (oss) — the fork moves from v1.0.57 to v1.0.60 and takes over upstream's unified library, EPUB media overlays and everything else of 1.0.58–1.0.60. On top of `1.0.57+011`. Builds `+001`–`+003` were not released; `+001` crashed on opening a book.

### Data safety

- **The library database is guarded against a downgrade.** Room wipes a database that is newer than the app. Before every schema upgrade the database is now copied aside (`<name>.v<old>.bak`, the last three kept), and an app that finds a newer database sets it aside and restores the matching copy instead of starting empty. Versions up to `1.0.57+011` have no such guard: going back to one of them from 1.0.60 still empties the library.
- **Export / Import shows that it is working.** While an export or import runs, the panel shows a progress bar with the current step and no buttons, and cannot be dismissed — no live “Import” button beside “Importing…”.

### Fixes

- **Opening a book no longer crashes.** With upstream's additions the reader screen's largest lambda captured more than the 255 values a constructor can take, and Android rejected the class (`VerifyError`). The fork's reader state now lives in one holder, and the build counts the captures of every lambda and fails above 250.

### Library

- **Our library on upstream's unified library**: the sort pill, the advanced filter with its badge, the status chips, the author and tag filter, the layout menu (list or covers, cover height, title and author size), rescan by button or pull, the fast scrollbar, the cover menu, and parallel reading for two or three selected books. The continue-reading card is not shown; the UI page opens from an icon in the library header.

### UI & theming

- **Every item has its own colour role**, set in the section of its item on the UI page — Foundation, Text, Buttons, Switches and chips, Dialogs, Menus, Lists, Bars, Section icons — 36 roles in all. Upstream's screens take their colours from these roles through the Material colour scheme. A role split off an older one starts from the value the older one had.
- **“Reset all colours”** in Maintenance; reset confirmations are red; the token's “Regenerate” is a pill row of its own.
- **Settled menu icon colours**: start and sync `#00A550`, edit and bookmark `#0066FF`, accounts and devices `#00B0FF`, stop and clear `#FF3D7F`, share orange, delete red.
- **Section icons in seven colours**, on every heading and on its chip in the index; **an icon on every row**, sized by the row's label.
- **“App language”** is the first section: 日本語 and English as pills on top, the other languages in a framed list, each with its flag, its name in its own language, its country and its tag. The choice is stored by the app and put in force again at every start, so it survives an update. The home menu's language entry opens the same dialog.
- **“About this app”** under the chip index: package, version, version code, upstream version, build, install dates, running time, author, origin and licence, with a link to the source.
- **The remaining Material buttons, menus and floating buttons** — upstream's new library among them — are the theme's outlined pills and pill menus.
- The fast scrollbar's thumb and the page-turn preview follow the colour roles.

### Japanese

- **Every text of the fork is translated**: the UI page, the colour picker, the Export / Import panel, the library, the annotation library, the parallel-read bar and its nine layouts, the split pane. The Japanese file holds every key of the default one (2,471).

### Packaging

- `shiroikuma-shosekietsuran_1.0.60+004_arm64-v8a.apk`, signed, version code 660004.

## 1.0.57+011 — 2026-11-20

Base: Episteme Android v1.0.57 (oss). The black-yellow look applied to every menu, drawer and settings row, a folding UI page, and a more forgiving link tap, on top of `1.0.57+008`. Builds `+009` and `+010` were test builds and are both contained here.

### Reader

- **A tap near a link follows the link.** Small back-links at the left edge, above all in the top-left corner, often turned the page back instead of opening: the link had to be hit within 2 px. A side tap now looks for the nearest link within 20 dp of the finger and follows it before any page turn, in every render mode:
  - **Web reader (scrolling and 縦書き)** — the page is asked for the link under the finger, and failing that for the nearest visible link within the tolerance.
  - **Paginated and native vertical modes** — the text layouts are searched the same way for the nearest link annotation.

### UI & theming

- **Every menu row is a full-width outlined pill with its icon.** This covers the ⋮ overflow menus, long-press menus and submenus of the home screen, library, shelves, OPDS, audiobooks, fonts, the EPUB and PDF readers and their toolbars:
  - a **›** at the right end of a row that opens a screen, dialog, picker or submenu;
  - **destructive rows in red** — frame, icon and label;
  - **toggle rows plain**, with the outlined switch at the right instead of a checkmark;
  - header lines as plain text, and a clear darker-yellow divider between groups.
- **Icons are coloured by what the row does**, while frame and label stay yellow: view and settings in the accent, connect and sync green, mark and annotate blue, people and accounts cyan, share and export orange, hide and block magenta, delete red.
- **Navigation drawer rows** are outlined pills with role-coloured icons; the selected row has the thick frame and bold label.
- **Floating action buttons and filled icon buttons are outlined**, never filled.
- **Settings hub**: category and action rows are pills that hug their label, with a role-coloured icon, a › and the explanation beneath in dim gold; toggle rows are plain with a bold label and the outlined switch. This applies to the search results as well.
- **Every error-coloured element follows the settable delete red.**
- **Real glyphs** for the sun, sparkle, broom, devices, globe, line spacing, shield, tag, gauge, tab, widgets, open book and up-down arrows, which the shared module's small icon set lacked.

### 白い熊 書籍閲覧 UI page

- **A folding accordion.** Each section — Export / Import, General, Colors, Typography, Shape, Library, Gestures, Split view, Writing, Maintenance — folds under its heading, which shows › folded or ⌄ open. All start folded, and the state is remembered.
- **A chip index under the App settings pill.** A tap on a chip unfolds its section and scrolls to it; a long-press lifts the chip to reorder the sections by dragging.
- **Maintenance → Reset section order** restores the original order.
- **Colors → Menu icons**: six new colour roles for the menu icon colours (connect, mark, contact, share, block, delete).
- **Rows carry role-coloured icons**, and “Reset everything to defaults” is a red pill.
- Section order and fold state are part of the UI preferences, so they travel with an export.

### Packaging

- The menu, drawer, button and settings-row components live in the shared module (`shared/ui/whitebear`) under Material's own names and are picked up by import, so menus added later get the look the same way.

## 1.0.57+008 — 2026-11-15

Base: Episteme Android v1.0.57 (oss). Reader link fixes and the black-yellow button and switch look, on top of `1.0.57+003`. Builds `+004` to `+007` were test builds and are all contained here.

### Reader

- **Backlinks and in-book links land on the exact spot.** Tapping a note's backlink used to open the chapter at its start, and later a page too early or too late. Two causes, both fixed:
  - **The target was not found.** A long chapter is loaded in chunks, and the page only searched the chunks it already held. The chunk holding the target is now resolved from the chapter itself, so a link into the far end of a chapter works.
  - **The jump was a single scroll on a fixed timer.** Chunks not yet loaded are placeholders with an estimated height, and fonts and styles settle after the page loads, so the text kept moving after the scroll. Every fragment jump — backlinks, in-book links and table-of-contents entries — now goes through one routine: it waits for the target element, puts its line at the top of the text area, and keeps it there until the layout has stopped moving (or the screen is touched). In 縦書き it works on the horizontal axis, where the old jump could not be right at all.
- **The marker flashes after a link jump**, with an outline ring for a second and a half, so the small superscript is easy to find on its line. Table-of-contents jumps do not flash.
- **A link tap no longer brings up the bars.** Android confirms a single tap about 300 ms after the touch; by then the link had already jumped, nothing link-like was under the finger any more, and the tap was taken for a centre tap. Taps arriving within 800 ms of an internal link jump are now ignored.
- **The top bar's buttons can be tapped in the Sync and Hidden system-bar modes.** The bar used to slide under the status bar there, which made its ⋮ button unreachable. It now keeps the status-bar height clear.

### UI & theming

- **Every button is an outlined pill, everywhere in the app.** Never filled: the main action of a dialog or panel has a thick 3 dp frame and bold text, every other action — including what used to be bare-text buttons such as Cancel — a thin 1.25 dp frame. This covers upstream's screens as well as the fork's own.
- **Every switch is an outlined pill with a solid dot** — right and accent-coloured when on, left and a darker yellow when off. Nothing is filled, and both states share one shape.
- **白い熊 書籍閲覧 UI page reworked.**
  - Rows that do something when tapped (Export / Import…, Reset, Add external font…, Grant All-files access…) are pills as wide as their label, with › when they open something and their explanation beneath.
  - An **App settings** pill leads the page. Opened from Settings it goes back there; opened from the reader, library or home screen it opens Settings over the page, so Back returns.
  - Rows with an explanation have a bold label, a dim-gold description and a thin dim-gold rule down their left edge; the automation token is shown as a monospace tag line.
  - Rows are only as tall as their content.
- **Two new colour roles** under Colors → Notes & switches: the dim gold of explanations (`#C8C800`) and the colour of a switch that is off (`#8C8C00`).

### Packaging

- The pill and switch components live in the shared module (`shared/ui/whitebear`) and are picked up by import, so screens added later get them the same way.

## 1.0.57+003 — 2026-10-16

Base: Episteme Android v1.0.57 (oss). One fix on top of `1.0.57+002`.

### Fixes

- **Links in the left and right thirds of the page can be tapped again.** Footnote links and their back-links near the side of a page used to turn the page instead of opening: the 白い熊 tap-to-turn layer sees every touch before the book text does, and on release it turned the page and swallowed the tap. A link under the finger now always takes precedence over the page-turn tap, in every render mode:
  - **Paginated and native vertical modes** — the link detectors flag a press that lands on a link, and the gesture layer yields to it on release.
  - **縦書き pages** — vertical-text pages now claim link presses the same early way, instead of only noticing links once the tap had already been taken.
  - **WebView scroll mode** — a side tap first asks the page whether a link sits under the finger; if so the tap is replayed as a click on it (so footnote pop-ups and link jumps behave as usual) and the page stays put.
  - **Parallel-reading companion panes** follow the same rule for their page-turn and chrome-toggle taps.

  Swipes, long-press text selection and taps on plain text in the side thirds behave exactly as before.

## 1.0.57+002 — 2026-10-04

Base: Episteme Android v1.0.57 (oss). One fix on top of `1.0.57+001`.

### Fixes

- **“Save a copy” no longer throws you out of the app.** On this phone's system file picker (Huawei DocumentsUI 42.0.0.6), a picker opened without a start location reopens the last folder it remembers for the app — and when that remembered location is empty, the picker crashes in `PickActivity.onCreate`. Because the picker runs in the reader's own task, its crash dropped the reader back to the launcher, so it looked like the app had crashed. Every file picker the app opens now starts at the internal-storage root (`EXTRA_INITIAL_URI`), which the picker resolves without reading the remembered folder at all. The fix sits in one place — `MainActivity`, which every activity-result launcher passes through — so it covers saving copies, exports, imports and folder choices alike; pickers that already ask for their own start folder keep it.

## 1.0.57+001 — 2026-10-02

Base: Episteme Android v1.0.57 (oss). The first build of the 1.0.57 line, rebased from `1.0.56+001`. No fork feature work: everything here is upstream's release plus what the fork had to reconcile with it. Five files needed hand resolution across six of the sixty-six fork commits; in two of them upstream had restructured the code the fork patches, so the fork's change was ported to the new shape rather than forced back into the old one.

### Startup moved, and the fork's startup work moved with it

Upstream reworked `MainActivity`: the splash screen now stays up until the library database has emitted (or three seconds pass), so Home no longer flashes empty, and the window-size class, nav controller and link handler are now built outside the themed `Surface`. Everything the fork hangs off that code was re-applied to the new layout:

- **`WhiteBearTheme`** wraps upstream's new `Surface`, so the black-yellow theme and its settings still reach every screen.
- **The all-files gate and the folder-grant gate** again wrap `AppNavigation`, ahead of the library, with upstream's debug-only FPS overlay alongside them.
- **WebView debugging** (`chrome://inspect` over adb) is still enabled first thing in `onCreate`, ahead of upstream's splash gate.

Upstream also deferred the startup folder sync until after the first frame (`launchPostLibraryReady`), on the grounds that walking a SAF tree storms the ContentResolver during launch. The fork's startup scan — discovery of new books first, the full sidecar reconciliation chained behind it — now runs inside that same deferred launcher, so it inherits the faster first paint instead of fighting it.

### The folder-sync worker, both sides kept

Upstream made `FolderSyncWorker`'s still-linked guards O(1) — one snapshot of the linked folders built at the start of a run instead of re-reading preferences per directory, per hundred files and per book — and added a retry backoff. The fork's discover-only mode, its progress and output reporting, batched inserts and the six-hour full-sync throttle all sit beside it unchanged. The snapshot is built before either pass starts, so the fork's discovery walk gets the faster guards too.

### Upstream's wallet strings, rebranded

1.0.57 recasts credits as a wallet and rewords the Pro strings to match ("Episteme Pro and Credits", "top up your wallet"). Upstream's new wording was taken and rebranded to 白い熊 書籍閲覧, the same way as every sweep before it; the fork's permission-gate strings and upstream's new legacy-PDF-text conversion strings sit side by side. No user-visible "Episteme" survives in any string value in any locale.

### What else upstream brings

- **PDF text boxes grew up**: paragraph alignment, bulleted and numbered lists, an action menu and position locking, better tap hit detection, and fixes for alignment, list toggling and IME state.
- **The legacy page rich-text editor is retired on Android.** Pages carrying old Word-like text are offered a one-tap conversion into text boxes; alignment and lists carry over, mixed styles collapse to the dominant one.
- **PDF toolbars can dock at the side**, with better tool-dock overlap handling and side-wheel scrolling; two-page spread zoom tiling is fixed and ink strokes draw faster.
- **Realistic page curls work right-to-left**, for RTL pagination.
- **Bundled reader fonts**, a back button on error states, and an improved drawer sheet layout.
- **TTS**: Fish Audio and REST-based Cloud TTS, language filtering, favourite voices, pre-generated sample previews, and independent voice settings for Listen.
- **AI**: bring-your-own-key model overrides on all online builds, with BYOK bypassing credit checks.
- **Performance**: faster startup and background workers, Compose UI and touch-target optimisations, lighter artwork loading.

### Fork state

Every fork customization verified intact after the replay: app id `shiroikuma.shosekietsuran` with the `com.aryan.reader` namespace untouched, the oss flavor's appId/versionName suffixes still removed, the 「白い熊 書籍閲覧」 label, the fork version transformation over upstream's own `62` / `1.0.57` literals, single-ABI arm64, the `keystore.properties` signing bridge, the APK naming and `buildApk` task, the `ShiroikumaSyncData` sync folder, both fork repo links, and the Bubble-Zoom toast.

## 1.0.56+001 — 2026-09-26

Base: Episteme Android v1.0.56 (oss). The first build of the 1.0.56 line, rebased from `1.0.55+003`. No fork feature work: everything here is upstream's release plus what the fork had to reconcile with it. Six of the sixty-three fork commits needed hand resolution, and three of upstream's changes land squarely in territory this fork had already built out — one of them being a second implementation of its headline feature.

### Upstream now renders tategaki itself

The fork's 縦書き has always been the WebView reader's: publication CSS, `writing-mode: vertical-rl`, and a browser doing the hard parts. Upstream has now written a native one for the **paginated** reader — `VerticalTextEngine` (657 lines of pure geometry, with glyph measurement injected so pagination and drawing can never disagree), plus `VerticalPaginator`, `VerticalTextRendering` and `VerticalPageContent`, wired into `BookPaginator` and `SharedPaginator`. By its own description it does per-character upright/rotated orientation, kinsoku line breaking, furigana to the right of the base text, and tate-chu-yoko runs — the same list the fork's WebView route covers.

So there are now two independent vertical-text implementations in the app, in two different readers, and nothing was removed to make room. Which one a vertical book lands in depends on its render mode. Worth knowing before concluding that a 縦書き book looks different than it did yesterday.

Upstream also added ruby (furigana) rendering to the paginated reader in general, horizontal text included, via `RubyRendering` and `rememberHorizontalRubyDraws`.

### Two-page spread, and what it did to the fork's first-line fix

Upstream added a book-like double-page layout on mobile — `EpubPageSpread`, customizable spread gaps, a spine-crease animation and reworked page curls — and in doing so moved the whole per-page rendering path into a new `SpreadBookPage` composable shared by the one- and two-page routes.

The fork's first-line-ascent fix from `1.0.55+002` lived in exactly that code. It was re-applied inside the new composable rather than forced back into the old shape, which means the fix now covers the two-page spread as well as the single page: the paginator still reserves the overhang a sub-natural line height gives the opening line, and the page still adds it back as top inset, so the page drawn is the page paginated. Both its layout keys (upstream's spread width, the fork's ascent overflow) are now `remember` keys, since the body reads both.

### The book-metadata patches, replayed onto upstream's fix

Upstream fixed EPUB 3 series collections and prefixed OPF metadata tags, and in the process moved its OPF `<meta>` parser out of `EmbeddedEbookMetadataExtractor` into shared code as `parseMobileOpfMetaElements`. The fork's embedded-metadata work read that parser's output for the calibre rating, so it was ported to the new name and the fork's now-redundant copy of the parser dropped; the fork's own `dc:date` and ISBN readers are untouched.

In the metadata **writer** both sides wanted the same line: upstream's new EPUB 3 series-collection upsert and the fork's guarded `dc:date` write now sit together, so writing series metadata no longer means choosing between them.

### Upstream's new account strings, rebranded

1.0.56 adds `account_title` and `account_linking_desc`, and Weblate had already translated both into all nineteen locales before the tag was cut — so the rebase brought forty user-visible "Episteme" strings back at once, in a part of the settings that is actually reachable. Swept the same way as every locale pass before it: element values only, so upstream's translator comments still say "Episteme" where they explain that the brand name must not be translated. The new Malayalam locale needed nothing; it arrived with none of the branded strings filled in.

### What else upstream brings

- **PDF ink is editable after the fact.** A lasso selection tool for ink strokes, with movement, rotation and scaling — `PdfAnnotationSelection*`, `SharedPdfInkSelection*` and a 1200-line gesture/overlay pair. Single-point ink annotations now export as dots instead of vanishing.
- **PDF text annotations gained formatting** — paragraph alignment (left, centre, right, justify) and bulleted/numbered lists.
- **PDF thumbnails** render and map faster in the pages drawer.
- **Shelves have breadcrumbs** — the nested path is visible and navigable.
- **TTS** can filter to favourite voices, and the voice-preview text is customizable.
- **OPDS** downloads resume after an interruption, with tightened URL handling, stream security and an updated network security config.
- **A WorkManager crash is closed off**: upstream removes `androidx.work.impl.diagnostics.DiagnosticsReceiver` in the manifest, because it calls `WorkManager.getInstance()` directly and bypasses the `SafeWorkManager` guard on firmware with a broken JobScheduler — the same crash class the fork routes its own background jobs around. Both manifest blocks coexist.
- **MOBI chapter splitting** no longer cuts inside an HTML tag.
- **Author-specified colours** get a stronger contrast fixup in WebView rendering.
- **Five fonts are bundled** (Lato, Lexend, Lora, Merriweather, Roboto Mono), auto-scroll controls were extracted into their own component, a language-selection screen was added, and the AI definition and result sheets were split out.
- **Localizations**: nineteen languages retranslated, and Malayalam added.

### Fork state

Every fork customization verified intact after the replay: app id `shiroikuma.shosekietsuran` with the `com.aryan.reader` namespace untouched, the oss flavor's appId/versionName suffixes still removed, the 「白い熊 書籍閲覧」 label in the oss override and all three `main` keys, the fork version transformation over upstream's own `61` / `1.0.56` literals, single-ABI arm64, the `keystore.properties` signing bridge, the APK naming and `buildApk` task, the `ShiroikumaSyncData` sync folder, both fork repo links, and the Bubble-Zoom toast. No user-visible "Episteme" survives in any string value in any locale.

## 1.0.55+003 — 2026-09-25

Base: Episteme Android v1.0.55 (oss). A fork-only release on top of `1.0.55+002`, covering build `+003`. One change, and it retires a promise made on 2026-09-09: that re-granting folder access is the repair and the path is only a limp.

### The folder grant is no longer something the library depends on

白い熊 deep-freezes this app between readings — suspend, disable **and** hide — and every unfreeze opened on the 「Folder access needs granting again」 gate, asking for the same folder as the day before. The gate was telling the truth. The phone confirms it: while the app sits frozen it holds **no URI permission at all**, where four unfrozen sister apps still hold theirs.

**Hiding a package is what takes them.** The system broadcasts a per-user package *removal* for a hidden app, and URI grants are dropped on that path exactly as they are on an uninstall. Nothing else about the app is disturbed — the runtime permissions and the all-files app-op are still granted while it is frozen — so this is not a restore, not a reinstall, and not something the app can defend against. An app that only works while it holds a grant is an app that asks the same question every morning.

So the grant stops being the thing the folder pipeline stands on. A document id on shared storage is `volume:relative/path` — a path with a volume in front of it — and with all-files access held that path can be **listed, read and written** directly. The whole pipeline now takes that route whenever the grant is gone:

- **The library scan.** Both passes — the quick discovery walk and the full sync — used to stop dead at the missing permission. They now walk the filesystem instead, reporting the *same* document ids the framework would have reported. That is the rule the change is built on: the document URI stays the book's identity, so a library scanned without a grant is indistinguishable from one scanned with it — no re-import, no duplicate rows, no rewritten paths, and nothing to undo when a grant comes back. A directory that cannot be listed is still reported as an incomplete scan, which never reconciles a book away.
- **Reading position, bookmarks and highlights.** This was broken and silent, and had been since the path fallback shipped. A book opened by path arrived back at every save wearing its `file://` address, matched no library row keyed by the document URI it was scanned under, and the save was dropped without a word — the book stayed open at the right page all evening and had forgotten it by morning. The translation now runs backwards as well, rebuilding the document URI from the path and the folder roots the library knows, so the save lands on the right row.
- **The `ShiroikumaSyncData` sidecars**, which carry positions and annotations back into the folder.
- **Covers and metadata.** A frozen-and-thawed copy used to index its books and then read no title, no author and no cover from any of them.
- **Opening** — the library tap, tabs, session restore and split panes alike.
- **Deleting a book**, which was a silent no-op without a grant, so the next scan imported the file straight back.
- **Editing metadata, sharing, and saving a copy of the original.**

The gate is still there, and still asks the same question — but now only about a folder that **nothing** can reach, neither grant nor path, which is the state it was always meant for. In ordinary use it should never be seen again.

## 1.0.55+002 — 2026-09-16

Base: Episteme Android v1.0.55 (oss). A fork-only release on top of `1.0.55+001`, covering build `+002`. Three reading-surface faults, all found together on 2026-09-16 and none of them from the 1.0.55 rebase — the reader profile restored onto the 2026-09-08 reinstall had carried these values since at least 2026-07-28, and two of the three had simply never been questioned.

### The global font default has a way back

Every book that has never been given a size of its own opens at the **global** default. Format settings went book-unique on 2026-07-07, so that a size chosen for one book would stop following 白い熊 into the next — and it worked. What nobody noticed for ten weeks is what it cost: from that day nothing the reader does wrote to the global default any more. It froze at whatever it held that afternoon — 208 % on this phone — and every newly opened book has started at 208 % ever since, with no way to correct it short of a settings screen that is not where anyone thinks about type size.

A book with no size of its own now **offers**, once, to make its first size change the default for new books as well. Ignoring the snackbar is a complete answer: the book keeps its own size and the global default stays exactly where it was. The offer watches the size itself rather than any one control, so the side-swipe stepper, the format panel and the size dialog all reach it; and it waits for 1.2 s of quiet first, so a swipe through eight steps is asked about once, at the size it stopped on. A book already reading on the 「Global」 profile is never asked — there a change *is* the default.

### The black band across the top of every page

The reader reserved the status bar's height whenever the system-UI mode was anything but 「Always Hide」. Under 「Sync with Menus」 — where the bar is hidden while reading and comes back with the chrome, which this reader deliberately draws *over* the text — that reservation bought nothing and cost a permanent black strip along the top of every page, taking the first line's ascenders with it. The strip is now kept for 「Always Show」 alone, where the status bar really does stand over the page for the whole session.

### The opening line of a page kept its capitals

A line height below the font's natural one makes the line box shorter than the glyphs it carries, and proportional alignment lets the shortfall hang out of both ends of the box. Between lines that overhang falls into the leading above and is invisible. On the **first line of a page** it falls out of the page, and the pager clips it: at 白い熊's line height of 0.95 every page opened with its top line cut through the capitals — 「Плохи」 arriving as 「Ⅰ Ⅰлохи」.

The overhang is now **measured** rather than estimated, for the font actually resolved — the same probe laid out twice, once at the natural line height and once at yours, with the gap between the two baselines being the answer. An imported serif and Roboto disagree about ascent, and the reader lets a book use either. The paginator takes that measurement off the page it fills and the page adds it back as top inset, so the page drawn is still exactly the page paginated. It is exactly zero at any line height that does not overhang, so nothing moves for anyone not setting lines tight.

Clamping the setting up to 1.0 was the other way to end it, and was refused: 1.0 maps to the WebView-normal 1.2, so it would have snapped 0.95 to 1.2 and loosened the text far past anything that was asked for.

## 1.0.55+001 — 2026-09-13

Base: Episteme Android v1.0.55 (oss), up from v1.0.54. An upstream-tracking release: every fork feature replayed on the new base, with no fork feature added or changed.

### What upstream brings

**Legacy text encodings are now identified by what the text says, not by what parses (the one that matters most here).** A byte string that decodes cleanly under several codepages is not evidence of anything — Cyrillic decodes "cleanly" as mojibake under windows-1252, and GB18030 swallows Big5 and EUC-KR payloads and hands back plausible-but-wrong Han. Upstream replaced first-that-decodes with per-codepage plausibility scoring: CJK candidates must pass a structural gate on the decoded script profile (Han, kana, Hangul ratios), single-byte candidates are ranked against character-frequency models per script family, and ISO-2022-JP/KR/CN is caught by its escape introducer before anything is attempted. For a Japanese library this is the release's headline: Shift-JIS, EUC-JP and ISO-2022-JP books that opened as mojibake should now open as text.

**Markdown is parsed by md4c, and LaTeX math renders.** Flexmark is gone, replaced by the md4c C parser vendored into the existing native build — CommonMark 0.31 with tables, strikethrough, tasklists, autolinks, and `$…$` / `$$…$$` math spans. Equations are rendered to inline SVG with the bundled MathJax at import time, so every reader surface consumes rendered maths rather than raw TeX, and inline equations now stay inside the paragraph instead of being kicked onto their own line.

**PDF reader.** An AI hub on the phone reader, mirroring the EPUB reader's, with a recap built from the trailing pages and a summary cache behind it. Reader themes now reach the navigation sidebar's page thumbnails instead of leaving them white. Text-selection handles are drawn as vector paths rather than a single rasterized bitmap, so they stay sharp under magnification. The text-annotation dock remembers where it was put.

**A startup crash on devices with broken firmware.** Some devices report API 34+ while lacking `JobScheduler.forNamespace`, and WorkManager's startup initializer threw `NoSuchMethodError` there — killing the app before a line of app code ran. Auto-init is now off, initialization happens on first use, and every scheduling call degrades to "no background work" instead of crashing.

**Read-aloud.** TTS session callbacks were being invoked from worker coroutines and crashing inside ExoPlayer's application-thread check on the first-chunk failure path; they now hop to the right thread.

**EPUB chapter opening.** The per-chapter `@font-face` parse used to stat font directories and parse stylesheets inside composition, on the main thread; it moved to IO. Custom fonts may appear a moment late; the chapter no longer blocks.

**OPDS** sends preemptive Basic authentication on the first request for stream pages, instead of waiting to be challenged.

**Import robustness** across the single-file importer, the imported-file cache, atomic JSON writes, sidecar naming and the book-processing worker's threading.

**Localization.** Persian joins the app, and Turkish, Chinese (Simplified), French, Spanish, German and Brazilian Portuguese were refreshed.

Upstream also landed a large shared cloud-folder-sync layer — manifest, codec, GC planning, background-sync policy — almost entirely to bring their iOS build up to what Android already had. It changes nothing here.

### What the fork had to do to keep up

Five conflicts, all reconciled rather than dropped, plus three repairs that only a built APK would have caught.

- **The page-turn sounds would have gone silent.** Upstream turned on resource shrinking for both release build types. The five effects are resolved by name at runtime and nothing references them statically, so the shrinker could not see them and stripped all five — with a successful build and no warning. They are pinned now, and verified present in the shipped APK under the resource names the runtime lookup actually resolves against.
- **Three fork call sites stopped compiling.** Upstream's WorkManager migration removed the import and the property our metadata-extraction enqueue, chained follow-up sync and follow-up cancel were using. They were ported onto the new fault-tolerant entry point rather than given their imports back, so the fork's background jobs now carry the same crash guard as upstream's.
- **The build stays single-ABI.** Upstream added a block re-widening the native build to two ABIs; it is narrowed back to `arm64-v8a`, and `armeabi-v7a` joins the excluded set.
- **Branding.** The French and Chinese translations were retranslated over the branded strings and were swept again. Three further leftovers — the cloud-folder "Keep in Episteme" strings — were found and fixed; they predate this release and had survived every earlier sweep by being hardcoded Kotlin literals rather than string resources.
- **Reader and startup structure.** Upstream's new Custom Tabs link handler is nested inside the fork's theme and outside its two permission gates, so the gates use it too; the tategaki whole-chapter load sits alongside upstream's off-thread font CSS rather than in place of it.

## 1.0.54+009 — 2026-09-09

Base: Episteme Android v1.0.54 (oss). A fork-only release, on top of `1.0.54+003`, covering builds `+004` through `+009`.

**Restoring this app through 白い熊 応用管理 did not work, and the restored library then ate itself.** Both halves are fixed here, and both were found on 白い熊's own 2.4 GB backup — 8,543 entries, of which 8,500 are book covers.

### App-data restore — the import half of the data door

The data door shipped in `1.0.54+002` and its **import path had never been run**. Three faults, each on its own enough to fail every restore:

- **The import was mute by construction.** It was never given a progress reporter, and the heartbeat re-sent a step that stays empty for the whole of an import — so 「heard 0 progress」 was guaranteed for every import this app had ever served, working or not, and 応用管理's ten-minute silence watchdog was the only clock left. It now reports every entry it applies, and from inside a long table every 50 rows.
- **Progress is counted in bytes read against the archive's real size**, taken from the descriptor the caller opened. A ZIP read as a stream cannot know how many entries are still to come, so counting entries produced a number over nothing (`2,527/0`); how far into the file we have read is exact, and its denominator is a number the caller already knew.
- **Progress lines now carry their label under `result`**, which is the key the app-data contract reads. Sent only as `text`, every progress line this fork has ever emitted arrived with no label at all and the caller drew bare numbers.
- **The import ran unbounded and could not be stopped.** It had no ceiling, and read the cancel flag once — after the whole archive had already been applied. Both are now checked between entries, where nothing is half-applied.
- **The service gained the batch export's watchdog.** The same tick that finds the work stopped answers for it, closes the descriptor and gives up the slot, so a wedged run ends in a named error rather than a silence the caller has to time out.
- **A job could be accepted and then quietly abandoned.** The descriptor crosses from the provider to the service through a static field, which only works if the service starts in the same process — and the import is the one call where that is not a given, because 応用管理 force-stops the app and calls `import` immediately, so that binder call is the sole reason the process exists. A process trimmed the instant the call returns takes the handover with it. The provider now stays inside the call until the service has taken the descriptor, which keeps the process alive across that window and makes an `OK:` answer mean what it says. A `startForegroundService` that returns null — a blocked or disabled component — is no longer discarded either.
- Every exit from the service now ends in exactly one terminal reply, including the paths that previously stopped without a word.

### The library after a restore

A Storage Access Framework grant belongs to an **installation**, not to your data. A restore brings back every row, reading position and annotation, and none of the permission needed to read any of it — so a restored copy drew a perfect library in which nothing could be opened.

- **A book we are not allowed to look at is no longer treated as deleted.** `DocumentFile.exists()` answers false both for 「there is no such file」 and for 「you may not ask」, and the second was taken for the first: the row was removed permanently, taking the book's cover, ink annotations, rich text, page layouts, text boxes and highlights with it. A freshly restored library was eating itself one tap at a time. A deletion is now only confirmed when the app can prove it has the access to look.
- **Folder access is checked at start and asked for once.** The app reads the folders the library still points at, asks which of them this installation holds, names the ones it does not by their readable path, and opens the picker at that folder. Re-picking is exact rather than approximate: document ids are path-based, so the same folder yields a byte-identical tree URI and every existing row works again with nothing rewritten and no books re-imported.
- **All-files access is asked for first and separately**, because a path-backed library is unreadable without it too. Both prompts are gates rather than settings rows — a restored copy must not reach a library it cannot open — but neither is absolute: the skip lasts for that launch and is never remembered, so the app can never become unopenable on a device that will not grant.
- **A tap that cannot open a book now says so.** The 「could not locate this file」 message is drawn by the reader screen and by nothing else, so setting it from the library displayed nothing and the tap simply looked dead.
- **A last-resort path fallback.** When the framework route is unavailable and all-files access is held, a document id on shared storage resolves to its real file and the book still opens. It is a fallback and stays one: the folder pipeline — scanning for new books, covers, metadata, writes — is built on the grant, and an app leaning on the path is limping.

## 1.0.54+003 — 2026-09-05

Base: Episteme Android v1.0.54 (oss). A fork-only release, on top of `1.0.54+002`.

### Fixes

- **The backup panel now highlights the category being written.** Every progress broadcast carries `item` — the id of the category in progress — which the automation contract asks for and this fork had never sent. Without it 白い熊 自由作業盤 falls back to reading the progress count as a row position, which is only right while that count is walking the categories; through the cover pass, where it climbs into the thousands against nine rows, the panel highlighted nothing at all. Sub-options name themselves rather than their parent, so the row that lights up is the part actually being written.
- The id is taken from the export's own entry names and checked against the catalogue, so a shape added later reports no `item` rather than a row id nothing on the other side has. It is derived in one place and shared by both the batch export and the app-data door — written twice, it had already gone wrong once: the newer copy silently missed the table entries because it did not strip their `.jsonl`.

## 1.0.54+002 — 2026-09-04

Base: Episteme Android v1.0.54 (oss). A fork-only release — no upstream change since `1.0.54+001`.

The sister-app backup contract moves to **v2**: the authorization token becomes optional, and a second door is added so this app can be backed up **with its data** and restored onto a wiped phone.

### Automation — the token is now opt-in

- **The automation switch ships ON.** A pasted secret cannot survive the wipe this feature exists to recover from: on a clean phone nothing has been configured and nobody has pasted anything. It stays a switch, because closing one app off has to remain possible.
- **New 「Use authorization token?」 row, off by default.** Off means any sister app may drive the automation; on means a caller must also present the token. The token row is hidden unless it is asked for — a 48-character secret sitting under an off switch only invites being pasted somewhere it does nothing.
- **A token sent to this app while it is not asking for one is ignored, never refused.** Tokens outlive the setting they were pasted for, and refusing one would turn "a switch was turned off" into "half the batch mysteriously fails".
- Both checks now live in a single function, so "automation disabled" and "bad token" cannot drift apart — they stay distinct answers, because they are debugged differently.

### App-data backup and restore — the new data door

- **A provider at `shiroikuma.shosekietsuran.automation`** answering `describe`, `export`, `import` and `cancel`, so 白い熊 応用管理 can back this app up with its data and put it back after a factory reset.
- **The caller is identified, not trusted.** A broadcast cannot say who sent it, so the caller is checked three ways: exact package name (never a prefix — any sideloaded app can call itself `shiroikuma.anything`), the uid the kernel reports, and a **pinned signing certificate**. The pin is the check that still holds on a clean phone, where the name of an app that is not installed yet is a name anyone can take.
- **The backup travels through a file handle the caller opens, not a path**, so it lands inside 応用管理's encrypted and checksummed archive rather than beside it, unencrypted and unverified. The automation path no longer depends on All-files-access.
- **`import` exists only on that door.** The broadcast receiver is exported without a permission; an import there would let any app on the phone overwrite this one.
- `describe` answers without exporting anything — format, minimum readable format, what the backup contains and how large it is expected to be — so a restore can be judged before megabytes are streamed into an app that would reject them.
- Long transfers run in a foreground service with a wakelock and report live counts, naming the category being written.

### Fixes

- **Settings restored by automation could be silently lost.** Preferences were written with an asynchronous `apply()`, while 応用管理 force-stops the app the moment an import reports success — deliberately, so cached preferences are not written back over the restore at shutdown. That force-stop is a `SIGKILL`, and an `apply()` still in flight simply disappears. Every settings category here restored through that one editor, so the whole settings half of a restore could have vanished while the reply said `OK`. Now a synchronous `commit()`, so the reply is only sent once the data is really on disk.
- **Book files can no longer be swept into a backup.** No category named the directories that hold imported books and offline sync roots — but only because the one rule that walks the app's file directory happens to be restricted by a name prefix. A later addition would have put the entire library inside every automated backup, and 応用管理 would have faithfully copied it to the next phone. The book directories are now excluded explicitly: reading positions, bookmarks, shelves and annotations are this app's data; the books are yours.
- **Replies to the batch were never heard.** The manifest already declared `<queries>` elements for text-to-speech and dictionary lookup, so a check for the element's presence passed — while neither named a sister app. On Android 11+ that makes the reply broadcast fail silently: the export runs, writes correctly, and is never heard of. Both callers are now named.

## 1.0.54+001

Base: Episteme Android v1.0.54 (oss) — up from v1.0.52, so this release carries **two** upstream releases at once, with every fork feature replayed on top of them.

### What upstream brings

**Listen — audiobooks and eBook listening in one place (1.0.53).** A whole new section: import MP3, M4A, M4B, AAC, OGG, Opus and FLAC audiobooks, or turn a supported eBook into one with text-to-speech. A dedicated player, a transcript view that follows the reading position live, and a sleep timer. Playback lifecycle and TTS engine reliability were reworked around it.

**PDF split view (1.0.54).** Two PDFs side by side in their own reader panes, driven from the PDF toolbar, with independent toolbar visibility per pane. This is upstream's own take on split reading and sits alongside the fork's EPUB parallel reading rather than replacing it.

**Realistic PDF page turns (1.0.54).** Upstream's own curl animation, with sizing that copes with mixed page aspect ratios. The fork's five page-turn styles are unchanged and still drive the EPUB reader.

**Cloud sync now covers local folders (1.0.54).** Books, reading progress, bookmarks, highlights and annotations sync across devices, with a new cloud-folder management screen, conflict resolution and progress reporting.

**Okular-style reverse colour modes for PDF (1.0.54)**, more inversion choices than the previous single mode.

**EPUB reader.** Font weight and letter-spacing are now adjustable (1.0.53); the current time appears on the progress bar; there is an option to hide images in a book (1.0.54). Pagination got a lot of correctness work: CSS style resolution in paginated mode, footnote handling across every reader mode, nested lists and list markers, stale pagination caches, typography overrides that now match WebView behaviour, and documents that used to collapse under a publication's root-height rules.

**Text colours no longer break OpenType shaping (1.0.54)** — overlays are painted rather than restyled, which matters directly for Japanese rendering.

**Legacy text encodings (1.0.54)** are decoded properly, so older non-UTF-8 text files open as intended.

**Annotations export to JSON and CSV (1.0.54).**

**TTS.** Media notifications stay pinned during playback, media-button routing and playback anchoring were fixed, and PDF text-to-speech now joins hyphenated line breaks (1.0.54).

**Metadata and library.** Better metadata extraction with a record of when each book was added, EPUB 3 collection and MOBI series metadata fixed, OPDS download filenames improved and downloads matched against existing library entries, RTL layout fixed in the Library Beta continue card.

**Memory and stability.** Streaming JSON decoding for PDF annotations, streaming text decoding, bounded large-file imports and reader threading fixes — all aimed at the out-of-memory crashes large files could cause. Plus the usual crash fixes, and an SDK, Gradle and dependency update.

### What the fork had to do to keep up

Upstream moved large parts of the app into shared, cross-platform code during these two releases, so several fork features were re-implemented against the new structure rather than simply replayed. **Nothing was dropped, and there is no behaviour change intended anywhere in this list** — it is recorded because it is where a regression would hide.

- **The library screen** became a slot-based shared scaffold. The grid/list switch with its live thumbnail and font-size sliders, the author and tag quick filters, the rescan button, pull-to-refresh, the fast scroller and the tappable author names were rebuilt into the scaffold's own slots.
- **The book information dialog** moved into shared code. The fork's additions — the delete action behind its yellow-framed confirmation, PDF metadata editing, the publication date field, the author autocomplete, the extra Published / Publisher / Language / Rating / ISBN rows, the header's edit, share, save-a-copy and select icons, and long-press selection of every value — are now supplied to the shared dialog through slots it gained for the purpose.
- **The EPUB render surfaces** were extracted to their own composable. Tategaki 縦書き (writing mode, 振り仮名 spacing, vertical detection) is threaded through it, and the same-screen split container now wraps it, with the gesture layer on each pane.
- **The folder sync worker** was rebuilt around cloud folders. The fork's fast discovery rescan still runs outside the sync lock and still chains the full reconciliation behind itself, while upstream's complete-scan watermark and cloud-root bookkeeping are preserved.
- **The reader format sheet** became steppers with an adjustment dialog. The fork's border, the line height reaching down to 0.30, its 0.05 steps and two-decimal display, and the original-image-sizes switch were ported onto them.
- **Long-press affordances** (the settings cog, the reader's ⋮) are back, via new optional hooks on the shared top bar and the shared tooltip button.
- **The debounced library search** was ported into the shared scaffold: upstream had fixed the IME mangling but still pushed a query per keystroke, which re-projects the whole library on every letter.

## 1.0.52+023

Base: Episteme Android v1.0.52 (oss).

### The book information screen is text you can take

Everything the info screen knows about a book was readable and none of it was copyable — bar two rows, ISBN and location, which carried a copy button. The title, the author, the series, the publisher, the file name, the summary, the tag names: inert text, and getting any of it out meant retyping it.

- **Every item is long-press-selectable now**, with the usual handles and the system Copy toolbar — the title card with its author and provenance line, all of **Metadata** (title, author, series, publication date, publisher, language, rating, ISBN, format, size, reading progress), all of **File** (file name, added, modified, location), the summary, and the tag names. Selection runs across rows, so an author and their series come out in one drag.
- **The HTML summary selects too.** Descriptions that arrive as HTML are rendered by a real `TextView` embedded in the Compose tree, which Compose's own selection cannot reach into; it gets Android's long-press selection instead, and the link handler is re-applied afterwards — switching selection on resets it — so links inside a description still open.
- **The controls sitting among the text stay out of the way.** 「…more」/「Less」 and the tags' **Add / Edit** are excluded from selection, so dragging across a long value no longer sweeps a button label into it. The one-tap copy icons on ISBN and location are unchanged.
- It is one screen everywhere — the library's long-press menu, the home screen and the reader's **Book information** all open the same dialog — so the selection is there wherever the info is.

## 1.0.52+022

Base: Episteme Android v1.0.52 (oss).

### Books added to a synced folder now appear when you ask, not when the app happens to look

Dropping new books into a synced folder and waiting for them to show up was a matter of luck. Three separate things had to be wrong at once, and all three were.

- **Nothing rescanned while the app stayed warm.** The only automatic scan ran once, when the ViewModel was created — so unless the process had been killed and cold-started, the folder was never looked at again. Returning to the app now runs a scan, throttled to once every ten minutes, and skipped for a one-off "open this file with…" launch, which is not a library visit.
- **Pull-to-refresh could not find a new book by construction.** It ran a metadata-only pass, and that mode skips the folder walk outright: it re-reads the sidecars of books already known and returns. Pulling down on a library that was missing a book you had just added did nothing, convincingly. It now runs a real scan.
- **The one honest rescan was buried in another tab**, behind **Scan All** in Folders. The Books tab now has a rescan button in its own top bar and pull-to-refresh on the grid itself, and every folder card offers **Scan this folder** — rescanning only the folder you dropped books into, which the sync worker already supported and nothing exposed.

### The scan itself: seconds instead of minutes

- **New books are found without reading a single sidecar.** A full sync opens one file per book for metadata and again for annotations, twice over — and on a 9000-book library those thousands of round-trips *are* the wait; the folder walk never was. Finding what is new needs none of them: the walk lists each directory once and compares against what the library already holds.
- **They appear while the walk is still running.** Rows are written every 200 books instead of once at the end, so the grid fills as the scan goes rather than staying empty until the last folder is done. The rows match what the full sync would have written, so the reconciliation that follows finds them unchanged and leaves them alone.
- **The cold-start scan takes this path too**, so a fresh launch shows new books straight away instead of after the whole reconciliation. Cover and title extraction is still kicked off for the new books only, in its existing batches.

### The rescan button no longer waits for something else to finish

- **A scan is not queued behind the reconciliation any more.** One process-wide lock serialises folder passes, and the slow full sync holds it for minutes — so pressing rescan during one bought a spinner until it finished, ~25 s in practice, before the walk could even start. A discovery pass now runs outside that lock: it only inserts books the folder does not have, and a reconciliation running alongside it computes its removals from a snapshot taken before those rows existed, so it cannot delete them.
- **The reconciliation is no longer chained behind every scan.** It runs at most once every six hours; **Scan All** still forces one whenever you want it.
- **Cancelling a sync now stops it.** WorkManager cancellation only raises a flag, and the two sidecar phases never looked at it — a cancelled sync kept opening thousands of files, and kept holding the lock while it did. They now check it between reads.

### A banner that says what actually happened

- **The result names the numbers** — 「9214 件を 1.3 秒でスキャン — 新しい本はありません。」 A scan that never ran says `0 件`, which is the only thing that distinguishes it from a fast one.
- **Waiting is reported apart from scanning** — 「24.0 秒待機、9214 件を 1.3 秒でスキャン」 — because folding the two together is exactly what hid the stall above inside an innocent-looking scan time.
- **Progress ticks as the walk runs**, every 100 entries, instead of a static "scanning…" indistinguishable from a hang.
- Every new string is translated into Japanese.

### Build numbers that sort in build order

- **The counter is zero-padded to three digits wherever it is text** — the `versionName`, and with it the APK filename and the release tag: `1.0.52+022`, never `+22`. File and release lists sort lexicographically, so an unpadded counter sorts wrongly — `+10` lands before `+3` — and buries the newest build in the middle of the list. The `versionCode` keeps the plain integer; the padding is presentation only.
- **Releases published before this keep their unpadded tags** (`1.0.52+16` and older). Nothing already published is renamed.

## 1.0.52+16

Base: Episteme Android v1.0.52 (oss).

### The author under a book is now the way to that author's other books

Both layouts of the library print an author under every book — under the cover and title in the grid, beside the cover in the list — and it was the one name on screen that did nothing. Finding that author's other books meant opening the Author pull-down and looking the same name up again, in a list of every author in the library.

- **Tapping an author name filters the library to that author**, in the grid and in the list alike. It drives the very same filter the pull-down does, so the Author button updates to show the name, the **Show all** button clears it, and a tag filter stays on alongside it.
- **Tapping that name again clears the filter** — while it is on, every book on screen carries it, so the way back out is wherever you happen to be looking. The author lines render in the accent colour for as long as a filter is active, so it is visible which line is the toggle.
- **"No author listed" is inert**: with nothing to filter on, the tap falls through and opens the book as before.
- **Long-pressing an author still selects the book**, so the line is not a hole in the grid's or list's selection gesture — and while books are selected the tap is disabled outright, so it toggles the selection like the rest of the cell rather than filtering out from under you.
- **Filtering now returns the view to the top.** Filtering from deep in a 9000-book library used to leave it at whatever offset it happened to be at, showing an arbitrary slice of the results. A scroll position restored on re-entering the library is untouched by this.
- The trim-and-drop-"Unknown" normalisation that the Author pull-down, the new tap and the visible-books test all key off now lives in one place, so a name can never be offered by one and missed by another.
- The shelf-detail and add-books screens share the same list row and are deliberately left alone: the library's author filter has no meaning inside a shelf.

## 1.0.52+14

Base: Episteme Android v1.0.52 (oss).

### A backup is never a backup until it is finished

Every export wrote straight into its final filename, so anything that ended a run part-way — a crash, an OOM kill, a full disk, force-stopping the app — left a truncated archive wearing a good backup's name. Sorted by date in a directory of backups, the newest of those corpses *is* "the latest backup" as far as anything can tell, and stays that way until the day it is needed.

- **Every export now writes to `<name>.zip.part` and renames it onto the real name only once the ZIP is closed and whole.** The temporary lives in the destination directory, never in a cache directory to be copied across afterwards: same filesystem is what makes the move atomic and instant. Every other way out — an exception, an error return, a failed rename, a cancelled run — deletes the partial. **A run that does not finish leaves the directory with no file at all, not a short one.**
- **This covers the app's own Export/Import page too**, not just the automation path. A backup written by hand is interrupted exactly as easily, and nothing in a directory listing says which is which. The awkward case is a location you pick by hand: the system's file picker creates the file under its final name before a byte is written, so it is moved aside and moved back once the archive is whole; a storage provider that refuses to rename gets a plain write, and a failed run still takes the file away rather than leaving a corpse under a backup's name.
- **The size reported to a caller is read from the placed file, after the move** — the `.part` name never reaches anyone.
- **A killed process cannot clean up after itself**, so each export first sweeps its destination for stale parts — matched by this app's own backup prefix and older than an hour, so a run in progress is never the one swept.
- Files are created as `application/octet-stream` while provisional: SAF forces a created name to carry an extension matching its type, so asking for `<name>.zip.part` as a zip yields `<name>.zip.part.zip`. The finished file reports its type from its extension again after the rename.

### 中止 now actually stops the export

The calling batch's **中止** button stopped only the caller listening: this app carried on to the end and delivered a backup that had been cancelled, while its reply arrived with nobody waiting. With **Book covers** ticked an export is a many-minute job, so it needed a real escape hatch.

- **A third broadcast action, `shiroikuma.shosekietsuran.action.CANCEL_EXPORT`**, gated on the same switch and token as everything else and answering nobody — the export being cancelled owns the one terminal reply and sends it itself.
- **The export unwinds itself between entries** — per category, per file through the covers, and once more before the archive is placed. Nothing interrupts the worker thread, closes the descriptor under it or kills the process: those are precisely what leave a half-written archive behind, which is what a cancel exists to avoid. A large file's copy simply stops at the next 64 KB boundary instead of running out its 60 s share.
- **Then it takes everything with it**: the partial file is deleted by the same path as any other failure, `ERROR:cancelled` goes out through the existing one-reply guard, and the wakelock, foreground service and slot are given up exactly as on the success path. **A cancelled export leaves the backup directory exactly as it found it.**
- **A cancel with nothing to cancel is a silent no-op** — no error, no reply, no service start, no notification, no crash — because it arrives whenever you press 中止, without knowing how far the run got. A cancel landing after the archive was already placed reports the finished backup rather than reporting it away.
- Cancelling responds in milliseconds during the cover pass; at worst, one 64 KB chunk anywhere else.

### Progress that survives a cover export

- **The internal time ceilings were sized against a 600 s caller timeout** and would have failed the very runs they exist to protect now that the caller waits 3600 s: the export's own ceiling goes from 8 to **50 minutes** and the wedged-run backstop from 9 to **55 minutes**, both still inside the wakelock. The 90-second silence watchdog is unchanged — being slow is not what it guards against, being silent is.
- **The cover counter ticks per file** rather than every twenty-fifth, so `表紙 4213/8444` advances instead of the progress panel sitting on `区分 7/7` while thousands of files go by. What actually goes on the wire is still throttled to one broadcast every 500 ms.
- **Progress broadcasts now carry `bytes` / `bytes_total`** alongside `current` / `total`, from a pre-stat of the category's files. For a cover export that is the pair that visibly moves; it is 0 where a step cannot know it.

## 1.0.52+12

Base: Episteme Android v1.0.52 (oss).

### 保存復元 automation — an export that cannot hang, and a backup that admits what it skipped

With the ANR of +8 gone, the export itself began stopping part-way and never coming back — three times in one evening on a Mate XT, at 24,471,993 B and at 16,565,045 B, so not one corrupt file at a fixed position. Nothing was wrong with the service plumbing, and that was the problem: the coroutine stayed alive, so the concurrency flag was held by a `finally` that could not run and every later request answered `ERROR:export already running` for the rest of the process's life; the heartbeat kept going out, so the calling batch waited out its whole 600 s timeout instead of failing the app at its 180 s silence watchdog; and each attempt left a half-written ZIP that looked exactly like a backup until someone opened it.

- **Nothing bounded now runs unbounded.** A file copy stops once it has yielded more than its own file's declared length plus slack — a stream that will never EOF; a table's cursor stops past the row count that same table just reported; an entry that outlives its 60 s share is skipped and the run carries on. Skipped entries are closed properly, so the archive stays readable.
- **A partial backup says it is partial.** Skips are counted and reported in the reply — `OK:…|11 categories (12 entries skipped)` — and listed by name in the Export/Import panel's result. Silently lossy backups were the worst of the failure: they are indistinguishable from good ones until a restore.
- **Five timeouts in a row calls the run off** with an error instead of writing a shell of a backup: at that point it is not one bad file, it is the target that has stalled.
- **The directory walk is depth-bounded** and collected files de-duplicated, putting a symlink loop and a duplicate-entry `ZipException` out of reach.
- **A watchdog judges the run from outside**, on what it last really did. It answers `ERROR:stalled — no progress for 91 s at library.covers/cover_cache/…` at 90 s, and `ERROR:export timed out after 540 s at …` as a backstop — both inside the caller's own timeouts, and both naming the entry the run stopped on. The export itself carries an 8-minute ceiling that ends a run with an error rather than a silence.
- **Then it lets go without waiting.** The watchdog closes the output stream (Android signals threads blocked on a closed descriptor — the one thing that can break a stuck write), interrupts the worker, gives up the slot and stops the service. The export runs on a thread of its own precisely so it can be abandoned; a wedged one dies with the process rather than owning the app.
- **A wedged run can be taken over.** The `AtomicBoolean` is gone; the slot is held by a run that knows when it started, when it last moved and what it is on. A request finding it held by a run older than any run may live supersedes it — the old caller is told `ERROR:superseded` and the new one proceeds. Retry can no longer be refused by a run that died half an hour ago.
- **The heartbeat is honest.** It is now sent by the watchdog itself, only while the export is really moving, so it cannot outlive the work it reports on. A heartbeat that keeps a caller waiting on a dead export is worse than no heartbeat at all.
- **Every entry names itself into logcat** on its way in, so a whole run can be followed with `adb logcat -s WhiteBearAutomation` — and because the error line carries the entry, the next failure diagnoses itself from the reply alone.

### Book covers are their own item, and start unticked

- **Cover images are no longer a sub-option of the book library** but a category in their own right, so the library's toggle no longer drags them in. They are thousands of files and the bulk of an archive's bytes, and unlike everything else in a backup they are derived from the book files rather than authored — the one part worth leaving out of a routine backup, and the one part whose absence costs nothing that cannot be made again.
- **They are written last**, so whatever goes wrong while writing them, everything irreplaceable is already in the archive.
- The category id stays `library.covers`: it is the ZIP entry prefix, and renaming it would make the covers in every existing backup unimportable.

### Import offers what the archive really holds

- **Picking a file now reads it first** and offers exactly what is in it, everything ticked. A category the archive does not carry is not shown at all, so the list can never promise a restore the file cannot deliver.
- The contents are read from the **entry names, not from `manifest.json`** — the manifest records what a run set out to write, and a partial export is now a case that really happens.
- An archive with nothing importable in it says so, instead of running an import that quietly restores nothing. A sub-option whose parent is absent stands unindented rather than under a row that is not there.

### Wire contract

- `LIST_CATEGORIES` now emits the **fourth contract field** — `id⇥label⇥parent-id⇥on|off` — with the third empty for a top-level category, so a calling picker opens with **Book covers** already unticked. The first three fields keep their meaning and order.
- **A request naming no `items` gets the default set**, not the whole catalogue, so an automated run that never picked its items does not drag gigabytes of covers in behind a default that says to leave them out.

## 1.0.52+8

Base: Episteme Android v1.0.52 (oss).

### 保存復元 automation — the export now survives a real library

- **The headless export no longer runs inside the broadcast receiver.** `goAsync()` does not extend Android's broadcast window — ~10 s with the app in the foreground, ~60 s otherwise — so a manifest receiver holding a real export is killed mid-write. Exporting 8444 covers, the app was ANR'd at roughly 1200: nothing replied, the ZIP was left half-written, and the 保存復元 batch sat waiting on a dead process. This supersedes +7's `goAsync()` handling, which was only ever safe for an export that cannot exceed a few seconds.
- **A `dataSync` foreground service now owns the whole export** — the ZIP, the progress broadcasts and the one terminal reply. It goes foreground within the system's 5 s grace, shows a low-importance **Backup export** notification carrying the live progress line, and takes a partial wakelock so EMUI cannot doze the CPU out from under a minutes-long library export with the screen off. Two overlapping requests never interleave: the second is answered `ERROR:export already running`.
- **The receiver is now a pure gate.** It checks the switch and the token, validates `items` so a bad request is refused before anything is written, starts the service and returns at once. `goAsync()` is gone entirely, so the ANR class is structurally impossible rather than merely unlikely.
- **Progress doubles as a heartbeat.** The last line is re-sent every 20 s while a single long step makes no visible progress, so an app zipping one huge library is never presumed dead by a caller that gives up on silence. Real counts and the structured `current` / `total` / `unit` extras are unchanged.
- If the service cannot be started at all, the receiver still answers — `ERROR:cannot start the export service: …` — so the batch is never left waiting for a reply that cannot come.
- Declares `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC` and `WAKE_LOCK` for the above.

## 1.0.52+7

Base: Episteme Android v1.0.52 (oss).

### 保存復元 automation — the app backs itself up on request

- Two exported broadcast actions, `shiroikuma.shosekietsuran.action.EXPORT_STATE` and `…​.action.LIST_CATEGORIES`, let 白い熊's 自由作業盤 back this app up inside its one-run batch across every sister app. No `android:permission` — a token in the intent is the gate.
- **Token gate.** A master switch (**default off**) plus a 24-byte `SecureRandom` token, hex-encoded and generated lazily on first read, compared in constant time. Both live in a preferences file that belongs to no export category, so the token can never travel inside a backup ZIP.
- **The export runs headlessly** — no Activity, no interaction: the very same export the Export/Import panel writes, with the panel and the receiver as two thin callers of one core.
- `EXPORT_STATE` honours `path` (an absolute directory, created if missing, overriding the app's own), `items` (a comma-separated category list; absent means everything), `progress_action`, and the `reply_action` / `reply_package` / `reply_id` triple. Directory precedence: the `path` extra, then the configured export directory, else `ERROR:no-directory`.
- **The reply is always a fresh broadcast** with `setPackage` and `FLAG_INCLUDE_STOPPED_PACKAGES` — EMUI will not reliably carry a live Binder into another app's manifest receiver and severs the ordered-broadcast result channel between third-party apps. The ordered result is set too, correct AOSP behaviour, but is never the only reply. Exactly one terminal reply per request, guarded by an `AtomicBoolean`, so an async success and a synchronous error can never both fire.
- Success answers `OK:<absolute path>|<bytes>|<human size>|<n> categories`, with both sizes computed here — the caller cannot stat the file. Failures are specific and distinguishable: `automation disabled`, `bad token`, `no-directory`, `no-storage-access`, `unknown category in items: …`.
- `LIST_CATEGORIES` answers instantly with `id⇥label` per line, sub-options carrying their parent's id in a third field, so the calling task can render a checkbox picker.
- **Progress broadcasts carry real numbers, never a percentage**: `書籍 1234/8942`, `表紙 120/340`, `区分 7/11 — Book library`, each with structured `current` / `total` / `unit` extras alongside the display line, throttled to at most one every 500 ms with a final one always sent at completion.
- The work is held open with `goAsync()` and done on a background dispatcher.
- Declares `MANAGE_EXTERNAL_STORAGE`, needed to write the batch's absolute directory. Without the grant the export falls back to the configured SAF directory, and a **Grant All-files access** row appears in the settings — only while the switch is on and the grant is missing.

### Backup now carries the library, not just the settings

- New **Book library** category — every book with its reading position, bookmarks and EPUB highlights — with independently selectable sub-options: **shelves & tags**, **annotations, notes, text boxes & page layouts**, **cover images**, and **custom fonts**. One `EXPORT_STATE` still produces exactly one ZIP; restoring the app means picking that one file.
- Room tables are dumped as JSON lines (a header object per table, then one array per row) and streamed straight into the ZIP, so a nine-thousand-book library never has to fit in memory; per-book sidecar files are carried verbatim under their category.
- Import streams the ZIP entry by entry, restores rows inside one transaction, drops columns the current schema no longer has (so older backups still import), and skips rows whose foreign keys are missing instead of failing the whole category. Entry names containing `..` are refused.
- Imported book copies in app storage stay out of the backup on purpose — a nightly cross-app batch would otherwise carry gigabytes of book files.
- The Export/Import checklist renders sub-options indented under their parent; toggling a parent carries its children, and each child stays selectable alone.

### Backup file naming — the family convention

- Every backup this app writes, from the automation path and from the Export/Import panel alike, is now named `shiroikuma-shosekietsuran_<yyyy-MM-dd_HH-mm-ss>.zip` — no version, no `-export` infix, no decoration — so all of 白い熊's apps' backups sort and read uniformly in one directory. The previous name is still recognised when reporting the latest export.

### Settings

- The automation switch and the token row sit **inside the existing Export/Import section** of the 白い熊 UI page, directly below the export rows, where backup lives. The token row shows the token abbreviated (`80922d8c…4c49a87c`), copies it in full on tap with a confirmation, and carries a **Regenerate** action that warns pasted copies must be updated.

## 1.0.52+6

Base: Episteme Android v1.0.52 (oss).

### Export / Import of every setting

- The 白い熊 UI page opens with a new first section, **Export / Import**. Its entry row shows the date of the latest export, queried from the persisted export directory whenever the page opens.
- The panel (a full-height sheet holding a 2 dp yellow-bordered box) carries: a **settable export directory** — a tappable bordered box opening the system folder picker, persisted with a durable permission so it survives reboots, red "Not set" until chosen; the last-export line; and a **category checklist** with Select all.
- Six categories cover everything settable in the app: 白い熊 UI (colors, fonts, shapes), 白い熊 gestures & page turning, 白い熊 library view, 白い熊 writing 縦書き, app settings (theme, font, behavior), reader settings (EPUB, PDF, TTS, annotation defaults).
- The export is a ZIP of plain per-category JSON files plus a manifest (format, version, categories). Whole preference stores serialize generically and type-tagged, so any keyset round-trips; device-local keys (installation id, sync timestamps, open tabs, per-device caches) never travel.
- One-tap export writes `shiroikuma-shosekietsuran-<version>-export_<timestamp>.zip` straight into the set directory; without a directory it falls back to a save-as dialog.
- Import picks a ZIP, merges key by key (never clears), skips categories absent from the file, reports a per-category count, and offers **Restart now / Later** so every imported setting takes effect.
- The result dialog is yellow-bordered; acknowledging a successful export or import closes the dialog, the panel, and the UI page in one go. Failures leave the panel open for a retry.

### UI page — kxkb look, all settings in one place

- Section headings restyled to the kxkb convention: 20 sp bold yellow, underlined **only as wide as the text** (2 dp); sub-headings 16 sp medium with a 1.5 dp text-wide underline; sections separated by thin 1 dp hairlines (none above the first).
- The page now gathers the previously scattered fork settables: a **Library view** section (grid/list toggle, thumbnail height, title and author sizes), **Split reading** (companion pane font scale), and **Writing 縦書き** (ruby line spacing toggle).

### Library grid fast scroller

- A black-and-yellow fast scroller floats over the grid's right edge — over the rightmost covers, no layout shift: a full-height 40 dp black track column with a thick yellow, black-outlined 88 dp thumb (grip bars included). It fades in while the grid scrolls and out 2 s after it stops.
- The whole track is interactive, not just the thumb: tap anywhere on the column to jump straight to that point of the library, or grab any spot and drag — the thumb snaps under the finger and the track maps linearly onto all items, so a 9000-book library is one screen-height swipe end to end.
- The bar ends 96 dp above the bottom edge so it never slides under the add-file button; its bottom still means end-of-library.

## 1.0.52+1

Base: Episteme Android v1.0.52 (oss) — **new upstream base**; the entire fork layer rebased onto it.

### Upstream 1.0.52 brings

- An optional, redesigned library view; sorting by newest/oldest; shelf-sync and sorting fixes.
- Markdown files split into chapters by headings; more reliable EPUB table-of-contents links; improved image sizing, wide-content handling, tables and complex layouts; a touchpad-scrolling fix.
- Fixes: PDF reading-position restore, Arabic text selection in paginated mode, files opened from outside the app, PDF-reader keyboard spacing, TTS playback/stop/navigation reliability, and general stability.
- Build system moved to AGP 9.0, with reproducible-build work for F-Droid.

### Fork-side changes in this release

- Ported the fork's APK-naming off the `applicationVariants` API that AGP 9.0 removed — the `buildApk` task now solely owns the `shiroikuma-shosekietsuran_<version>_arm64-v8a.apk` naming.
- Kept the fork's debounced library search on top of upstream's new local-field-state fix (upstream still pushes the query every keystroke; ours fires 220 ms after typing pauses).
- Kept the fork's reader image sizing (slider-driven width with the natural-size ornament exemption), which supersedes upstream's milder width-cap change.
- All customizations verified intact after the rebase: branding, theming, tategaki, parallel reading, gestures, annotation library, metadata round-trip, library remake, versioning and signing.

## 1.0.51+64

Base: Episteme Android v1.0.51 (oss).

### Fixes

- Library search on large libraries no longer mangles typed input. Every keystroke used to round-trip through the view model — whose cache key includes the query, forcing a full re-projection of the library per letter — and the stale state echo was written back into the text field, resetting text and cursor. That destroyed the IME composition, so autocorrect committed after every character; with thousands of books this fired on every letter. The search field is now the single source of truth while search is open (nothing is ever written back into it), and the query reaches the view model debounced — 220 ms after typing pauses, distinct values only — so the heavy filtering runs once per pause instead of once per letter. The clear button clears both the field and the query immediately.
- The per-book cover menu's three yellow dots carry a black outline (the glyph drawn underneath in black, offset 1.2 dp in eight directions), so they no longer blend into yellow, white, or busy cover art.

## 1.0.51+62

Base: Episteme Android v1.0.51 (oss).

### Fixes

- Whole-line pages: the bottom-line mask is now re-evaluated whenever the chapter's layout settles, instead of once shortly after page load. Previously the one-shot computation raced the style injection, custom fonts, chunked content and images that reflow a fresh chapter, so the **first view of a new chapter** could keep an unmasked partial bottom line. A ResizeObserver on the document re-runs the mask when the layout stops changing, every style reflow (font size, line height, margins) schedules a recompute — which also fixes stale masks after mid-page format changes, which fire no scroll event — and `document.fonts.ready` triggers one more pass for font swaps that change line metrics without resizing the document.

## 1.0.51+61

Base: Episteme Android v1.0.51 (oss).

### Annotation library

- New "Annotations" screen — bookmark-collection icon in the Home and Library top bars: every text highlight (with its note) from every book in one place, aggregated live from the existing stores (EPUB highlights from the database, PDF highlights from their sidecar files). New annotations appear automatically; there is no separate index to drift.
- Collapsible groups with three switchable modes: by book (with cover thumbnail), by tag, by color — each header folds and shows its count.
- Live search across highlighted text, notes, tags, book titles and locations; tapping a tag chip filters by it.
- Free-form tags per annotation: chip editor with removable chips, a new-tag field and suggestions from all existing tags; stored in a fork-owned JSON file (rebase-clean, and the natural payload for a future annotation import/export).
- Entries render study-style: color bar, the text in its highlight color and style (background, underline, strikethrough), the note in italics, book · location caption.
- Tap an annotation → the book opens at that spot (EPUB by CFI, PDF at the page).
- `CollectionsBookmark` glyph added to the local icon pack.

### Parallel reading layouts

- Layout chooser in the parallel tab bar for **any** 2–3-book set (previously only two-book sets had a split control): one book at a time; two side by side / stacked; three side by side / stacked; one left + two stacked right; two stacked left + one right; one top + two side-by-side bottom; two side-by-side top + one bottom.
- The split container hosts up to three panes (primary + two companion panes).
- **Draggable dividers** with centered grab handles between all panes; both split ratios persist across sessions.
- The chosen layout persists and degrades gracefully when the set shrinks (three-pane layouts fall back to the matching two-pane one, then to single); the legacy two-book split preference is migrated.
- Library cover menu: new "Start new parallel reading" (drops the old set and starts fresh with that book) alongside "Add to parallel reading".

### Page-turn animations

- Five styles, set in 白い熊 UI → Page turning: **None** (instant), **Slide** (smooth scroll), **Fade**, **Flip** (the page folds over the spine), **Curl** — a deluxe corner peel: a crease sweeps diagonally from the corner, the part past it folds over showing the paper's mirrored, washed-out backside, with a drop shadow on the revealed page and shading along the crease. Curl is the default.
- The backside color derives from the page itself — near-white paper on light themes, lifted dark grey on dark themes.
- Animation speed slider: 150–1500 ms in 50 ms steps.
- Animated in-settings preview: a black page with yellow border and yellow text lines turning on a loop with the selected style and speed.
- Works in yokogaki and tategaki; split-layout companion panes follow with smooth-scroll turns whenever an animation style is active.

### Whole-line pages

- A text line (yokogaki) or column (tategaki) that would be cut at the page's end edge is hidden — painted over in the page's own background color — and becomes the first line of the next page; the page turn advances exactly to it, so turns always flip whole lines.
- The mask drops during free scrolling and re-evaluates when the view settles; oversized blocks (images, tables) are never masked; the final view of a chapter stays intact.
- Partial page turns at chapter boundaries always smooth-scroll the remainder, giving the eye a cue where the text continues (no more hunting after a short flip).
- Tight line spacing fixed: with line height < 1.0, the previous line's descenders no longer peek above the first line (the top-line snap compensates the ink seepage), and the bottom mask anchors on the line box so the last visible line keeps its descenders.

### Images

- Small ornament images (both dimensions ≤ 96 px — separator stars and similar) are exempt from the reader's forced full-width sizing: the book's own CSS or the natural size applies. Fixes tiny separators being blown up into page-wide blurs that read as walls of whitespace.
- All-black ornaments are repainted accent yellow on dark backgrounds — pixel-exact with the alpha channel preserved, so anti-aliased edges stay smooth — and swap back to the original on light themes. Colored ornaments and photographs are never touched. Pixel access goes through a restricted bridge returning data: URLs (chapter documents load from file://, which taints a canvas), locked to the app's own directories and small files.
- New "Original image sizes (no resizing)" switch in the reader's format sheet, next to the Image size slider; persists through the existing per-book/global format machinery.

### UI & settings

- 白い熊 UI settings restructured: per-section previews (Colors, Typography, Shape & borders) replace the single preview card at the top, and the Page turning section gained the animation chooser, speed slider and live page preview.
- Long-press the reader's top-right ⋮ opens the 白い熊 UI settings directly, mirroring the home screen's cog long-press.

## 1.0.51+51

First published release. Base: Episteme Android v1.0.51 (oss).

### Major features

**Tategaki 縦書き — Japanese vertical text (WebView reader)**
- Vertical-writing EPUBs (`writing-mode: vertical-rl`, rtl spine) rendered blank pages in stock; they now render as true tategaki: columns top→down, flowing right→left, in one horizontally-scrolling stream that starts at the right edge.
- Left tap pages forward / right tap back (Japanese convention); chapter boundaries flip on logical end/start; the whole chapter loads up front; chunk virtualization works on both axes with scroll compensation.
- Print typography on an exact character grid: physical block margins zeroed (they staggered column tops), CSS text-indent zeroed (books indent with a literal full-width space — CSS on top doubled the drop), strict kinsoku line breaking, no CJK justification (it stretches between characters and wrecks the shared row grid).
- Column pitch equals the Line Height slider value verbatim — 1.0 means columns touch.
- 振り仮名の余白 toggle: ON keeps native ruby layout so only furigana-bearing lines get their single-sided annotation gap; OFF rebuilds rubies into base spans with absolutely-positioned reading satellites — strictly uniform pitch, readings overpaint when too tight. Toggling converts the live page both ways.
- Viewport scale locked while tategaki is active (the wide stream otherwise triggers the WebView's overview zoom-out and clips the columns); the pixel-exact viewport height self-heals on resize, rotation and font changes (Android WebView resolves root %/vh heights to 0).
- Unified reading-mode menu with its own toolbar icon: Scroll (horizontal text), Vertical text 縦書き (columns right → left), Scroll — native renderer (beta), Pages (left → right), Pages (right → left). One choice sets page layout and writing direction; persisted per book; vertical books default to tategaki automatically.

**Parallel reading — 2–3 books as a set**
- Ordered parallel set (e.g. the same book in two languages); assemble via library multi-select, the per-cover menu, or the reader tab bar's "Add book for parallel reading" (drops to the library; the next tapped book joins and opens).
- Flip between the set's books with a one-finger horizontal swipe (two-finger also works), wrap-around, each book at its own saved position, with an on-page overlay naming the target.
- Reader tab bar under the top chrome: a tab per book across the full row, tap to switch, long-press (short vibration) and drag to reorder, per-tab three-dot menu (file info, remove from set).
- Same-screen split reading: with a two-book set the tab bar's split tab offers Vertical (top/bottom), Horizontal (side by side) or None, persisted, with a theme-colored divider. The companion pane renders the other book (EPUB/MOBI/FB2) with its own saved position and full gesture parity — center drag scrolls, side taps turn pages with sound, center tap toggles the shared toolbars, right-third swipe adjusts the pane's own font scale, left-third adjusts brightness, one-finger horizontal swipe flips the two books. Format values (margins, line height, gaps, font, alignment) follow the primary reader live.
- Only the book content splits — top bar, tab bar and bottom toolbar span the full display; a book outside the set opens free of it, and starting parallel from a free book begins a new set.

**白い熊 UI — fully themeable black×yellow interface**
- Fork settings page: RGBA color pickers with recent-color memory and live preview for background, surface, text, accent and border; typography scale and weight sliders; corner-roundness slider; border thickness down to 0; master toggle; glyph-rendered font list reusing the app font preference and custom-font import.
- Pure-black surfaces (tonal-elevation tint disabled so nothing casts olive over black); the theme border frames dialogs, sheets, menus and banners app-wide.
- Entry points: a card at the top of Settings and a long-press on the Settings cog.

**Reading gestures**
- A render-mode-agnostic gesture layer: side-third quick taps turn pages (long-press still selects text); right-third vertical swipe steps font size; left-third steps screen brightness; live translucent overlay readout ("Font N%" / "Brightness N%"); per-gesture toggles and a master switch; gestures pause while the toolbars are shown so bar icons stay tappable.
- Real page turns in the WebView renderer: instant full-viewport jumps, "Page turn amount" slider (100% = no overlap), chapter-boundary crossing, and top-line snapping so no line starts mid-glyph.
- Page-turn sound: five bundled effects (Off/1–5) with tap-to-preview, played only on an actual turn, on the media channel.

### Library & metadata

- Grid layout with adaptive columns and live sliders for thumbnail height, title size and author size; list/grid toggle in a top-bar menu.
- Author and Tag pull-down filters above the library, with search-as-you-type in the author list and First/Last-name sort chips; crossed-filter icon shows all.
- Per-cover three-yellow-dot menu (list and grid): Add to parallel reading, File info, Tags, Share file, Save a copy, Delete.
- Long-press opens multi-select (stock behavior), with a parallel-reading action for 2–3 selected books.
- Deletion that deletes: yellow-framed confirm dialog (Cancel preselected), SAF deletion of folder-synced originals and sync sidecars (they used to resurrect on the next scan), instant library update (DB row removed first), and a banner flashing the deleted file's full path.
- Embedded metadata: EPUB `dc:subject`, MOBI EXTH subjects and FB2 genres become library tags on import and via a one-shot startup backfill; PDFs contribute their Keywords/Subject the same way.
- Metadata editing writes back into the files: EPUB OPF rewriting (title, author, summary, publication date, tags as `dc:subject`) and PDF info-dictionary editing (Title, Author, Subject, Keywords) via PDFBox — with a one-time original backup; encrypted PDFs refused.
- Extra metadata read live from the file when the details dialog opens: Published, Publisher, Language, Rating, ISBN (EPUB/MOBI/FB2).
- Author autocomplete and an in-dialog tag editor in edit mode; PDF pill on covers in theme colors.

### Reader & format settings

- Format settings are book-unique by default (font, size, line height, margins, alignment); a book starts from the global defaults and keeps its own values from the first change; the format sheet's Global/Local dropdown still opts out.
- External fonts: import any ttf/otf; families grouped with weight/italic variants, variable-weight detection, every picker entry previewed in its own glyphs; the chosen font applies in the WebView, paginated and native renderers.
- Format sheet outlined in the theme border; Line Height slider extended down to 0.3 with 0.05 steps and numeric labels; the WebView engine honors sub-1.0 line heights (stock silently reset them).
- Toolbars overlay the text — a center tap no longer reflows the page in any render mode.
- Quieter TTS overlay: the in-reader controller appears only while TTS is actually playing or loading.

### Fixes & packaging

- Startup crash fixed: R8's optimizer miscompiled a Long comparison in the reader's giant composable (ART `VerifyError` on launch); the fork disables the R8 optimizer (`whitebear-rules.pro`, shrinking and obfuscation stay on).
- The reader WebView is inspectable over adb (`chrome://inspect`) — the tategaki work was verified on-device through it.
- Branding: 白い熊 書籍閲覧 launcher label and traced yellow-on-black icon; no user-visible "Episteme" strings; sync folder `ShiroikumaSyncData`; About/feedback links point at this fork.
- Packaging: app id `shiroikuma.shosekietsuran` (side-by-side with upstream), single-ABI arm64-v8a APK named `shiroikuma-shosekietsuran_<version>_arm64-v8a.apk`, fork versioning `<upstream>+<build>` / `versionCode = upstream × 10000 + build`, `buildApk` convenience task.
