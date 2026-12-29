<div align="center">

<img src="app/src/main/ic_launcher-playstore.png" width="120" alt="白い熊 書籍閲覧 icon" />

# 白い熊 書籍閲覧

**A black-and-yellow e-book reader that reads Japanese the way Japan prints it.**

A fork of [Episteme](https://github.com/Aryan-Raj3112/episteme) with **major additions**: tategaki 縦書き vertical-text rendering, parallel reading of up to three books in nine screen layouts, a cross-book annotation library, page-turn animations with a real paper curl, whole-line page views, a fully themeable black×yellow UI, one-ZIP backup of the whole library and every setting (headless automation, and app-data backup that survives a wipe), tap/swipe reading gestures with page-turn sound, PDFs with a night mode, two pages side by side and highlights that run across pages, links that open a book at a quoted sentence, a remade library with a grab-anywhere fast scroller, metadata that writes back into the book files, and a library that survives being frozen, wiped and restored.

Installs **side-by-side** with Episteme (app id `shiroikuma.shosekietsuran`).

**📥 Latest release: [`1.0.62+026`](https://github.com/ShiroiKuma0/shiroikuma-shosekietsuran/releases/latest)** — [all releases & APK downloads »](https://github.com/ShiroiKuma0/shiroikuma-shosekietsuran/releases)

</div>

---

## 📜 Tategaki 縦書き — real Japanese vertical text
Vertical-writing EPUBs render as true tategaki: columns flow top-to-bottom, right-to-left, on an exact character grid with print typography — strict kinsoku line breaking, one-character paragraph indents, and a 振り仮名の余白 toggle that either gives furigana-bearing lines their annotation gap (print style) or keeps a strictly uniform column pitch. Left tap pages forward, the way a Japanese book turns. A unified reading-mode menu (with its own toolbar icon) offers Scroll, 縦書き, native scroll, and both page-flip directions — one choice sets layout and writing direction, remembered per book.

## 📖📖 Parallel reading — up to three books at once, nine layouts
Pick two or three books (the same novel in two languages, say), and flip between them with a one-finger swipe, each keeping its own position. Or share the screen: a layout chooser in the reader's tab bar offers one book at a time, two or three side by side or stacked, and four mixed one-plus-two arrangements — with **draggable dividers** to give any book more room, remembered across sessions. Companion panes have full gesture parity (scroll, tap page turns, font and brightness swipes) and follow the same format settings live.

## 🗂️ Annotation library — study every highlight in one place
One screen gathers every text highlight and note from every book, live — nothing to sync or rebuild. Fold and unfold collapsible groups by book, by tag, or by color; search across highlighted text, notes, tags and titles as you type; organize with free-form tags. Tap any annotation and the book opens at that exact spot.

## 📃 Page turns that behave like paper
Five page-turn styles — instant, slide, fade, flip over the spine, and a deluxe **page curl** that folds the paper over a sweeping crease, showing the washed-out backside with true fold shadows — with a speed slider (150–1500 ms) and a live animated preview in the settings. Pages end on whole lines: a line that would be cut at the bottom (or a tategaki column at the left edge) is hidden and leads the next page instead, and short flips at chapter ends smooth-scroll the remainder so your eyes never lose the text. Tiny ornament images keep their intended size (no more page-wide blurs), and all-black separator glyphs repaint themselves yellow on dark pages.

## 🐻 白い熊 UI — black and yellow, all the way down
Pure-black surfaces, pure-yellow text, accents and borders — and every one of those colors adjustable from a dedicated settings page with RGBA pickers, recent-color memory and live preview. Typography scale and weight, corner roundness, and border thickness are sliders; the yellow frame follows you into every dialog, sheet, menu and banner in the app, and every checkbox is an outlined yellow box, never filled. The page gathers **every fork setting in one place** — UI, gestures, library view, split reading, 縦書き — under text-wide underlined headings, and a **search field** on top finds any of them by name, in every language of the app at once.

## 💾 Backup — the whole app in one ZIP, by hand or unattended
The UI page opens with an Export/Import panel: pick a directory once, and one tap writes a timestamped `shiroikuma-shosekietsuran_<date>.zip` holding **everything** — the six settings categories (白い熊 UI, gestures & page turning, library view, writing 縦書き, app settings, reader settings) and the library itself: every book with its reading position, bookmarks and highlights, plus shelves & tags, annotation sidecars and custom fonts, each selectable by checkbox with sub-options indented under their parent. **Book covers are their own item and start unticked** — thousands of files and the bulk of an archive's bytes, and the one part derived from your book files rather than authored. Settings serialize generically and type-tagged, tables as JSON lines; import merges key by key and row by row (never clears), drops columns a newer schema no longer has, and offers an in-place restart. **Import is chosen from the archive, not from the catalogue**: picking a file reads what it really holds and offers exactly that, all ticked — a category that is not in there is not a row, so the list can never promise a restore the file cannot deliver.

That same export runs **headlessly on request**, and out of the box: the automation switch ships **on**, so a sister-app task — 白い熊's 自由作業盤 backs up every app in one batch — writes one ZIP wherever the batch says, reporting live counts (`書籍 1234/8942`) as it goes and replying with the path and byte size. That run is carried by a foreground service with a wakelock, so a multi-gigabyte library exports to the end with the screen off instead of being killed halfway. **An authorization token is optional** — 「Use authorization token?」 is off by default, and the token row only appears once you ask for one. A token sent by a caller that no longer needs to send one is quietly ignored rather than refused, so turning the switch off never turns into half a batch mysteriously failing.

**And the app can be restored onto a wiped phone, data and all.** A second door — a provider that identifies who is knocking — lets 白い熊 応用管理 back this app up *with its data* and put that data back after a factory reset, alongside the APK it already keeps. It is not the token that guards it: a broadcast cannot say who sent it, so the caller is checked by exact package name, by the user id the kernel reports, and against a **pinned signing certificate** — the one check that still holds on a clean phone, where the name of an app that is not installed yet is a name anyone could take. The backup itself travels through a file handle 応用管理 opens, never a path, so it lands inside the encrypted, checksummed archive instead of beside it. **Your books are not in it** — reading positions, bookmarks, shelves and annotations are what this app made and what cannot be made again; the book files are yours, they are gigabytes, and no category can reach them.

**And it cannot hang.** Every step of the export is bounded — a cover stream that never ends, a cursor that never stops, a write that stalls — and whatever will not finish is skipped, counted, and **named in the result**, because a backup that quietly lost half your covers is worse than one that failed. Watching from outside, a watchdog answers for a run that stops moving (naming the very entry it stopped on), lets go of it without waiting, and hands the slot to your next attempt — so "already running" can never be said by a run that died half an hour ago. The heartbeat is sent by that same watchdog, so it can never outlive the work it reports on.

**Nothing ever wears a backup's name until it is one.** Every export — by hand or unattended — is written to a `.part` file and moved onto its real name only once the archive is closed and whole, so a crash, a kill, a full disk or a cancelled run leaves your backup directory with **no file at all** rather than a truncated ZIP sorting to the top as "the latest backup" and waiting for the day you need it. Whatever a killed run does manage to leave is swept away by the next one. And a long export can be **stopped**: 中止 unwinds it between entries — never mid-write, never by killing anything — deletes the partial, and reports it as cancelled, leaving the directory exactly as it found it.

## 👆 Reading gestures — tap zones, swipe control, page-turn sound
Side-third taps turn real pages in every render mode (instant full-viewport jumps that snap the top line whole and cross chapter boundaries); a right-third vertical swipe steps font size and a left-third swipe slides screen brightness in single percents — fine enough for night reading, and in PDFs too — with a live on-page readout; page turns click with a choice of five bundled sounds. Every gesture has its own toggle. **Links always win**: a footnote or back-link under your finger in a side third opens instead of turning the page.

## 🌙 PDFs — night mode, two pages side by side, and highlights that cross the page
One tap on the moon in the bar turns every page black with yellow text, scans included; the sun brings the page back as it was. Selecting is made for real books: a **large magnifier** stands well clear of your finger, and above it a strip spells out the letters actually taken, so a scan whose text layer sits a little off never costs you the first letters of a word. Drag a handle over the end of the page and the highlight **runs on to the next one** — still one entry, one note, one colour — with page numbers and running heads left out by themselves and a switch for every line the app misjudged. Long-press a saved highlight to move its borders.

One more button puts **two pages side by side** — in vertical scrolling too, where the rows of two slide up one after the other — and the choice is remembered for each book, as is whether its first page stands alone. A scan made with 白い熊 走査 says which pages face each other, so a left page never ends up on the right; switching keeps your page, and switching back returns to exactly where you were. Zooming out goes on past the whole page, until two fit under each other.

## 📚 DjVu — the scanned shelf opens too
Old scans and whole runs of periodicals live in DjVu, and a reader that only knows PDF leaves them outside. Here a “`.djvu`” or “`.djv`” file is a book like any other: it appears in the library with its first page as the cover, opens in the PDF viewer — scrolling or page turning, two pages side by side, night mode, bookmarks — and is read where it lies, with nothing converted. Where the file carries hidden text, its words can be searched in the book and across the library and selected on the page; its own table of contents and its links work. The decoder is [DjVuLibre](https://djvu.sourceforge.net/), built into the app.

## 🔗 A link back to the sentence
A screenshot is a dead end — unless it knows where it came from. Ask this app what is on the screen and it answers with the book, the place, and every visible word with its exact position in pixels; 白い熊's 自由作業盤 uses that to turn a sentence you ring in a screenshot into a link, `shiroikuma-shosekietsuran://open?book=…`. Open the link and the book opens **at that sentence, in the ordinary reading view** — no search bar, no result list — with the sentence marked, whole, even where it runs over the end of a line or a page. The mark goes at the first touch and writes nothing into your annotations. It works in scrolling and paged EPUBs, in 縦書き and in PDFs. **The link is not trusted**: it comes out of a picture, so it can open a book that is in the library and do nothing else — no path, no import, no change.

## 🖍️ Highlight the screenshot, and the book is highlighted
The way back works for the marker too. A passage you highlight in a screenshot of this app — in 白い熊's 自由作業盤 — becomes **one of the book's own highlights**, with your colour and your note, exactly as if you had selected the text in the reader: in EPUBs in every reading mode, in PDFs and DjVu even where the passage runs over the end of a page. An open book shows it at once; a passage that is highlighted already is not marked twice, and nothing of yours is ever removed or changed.

**And a book can be renamed without forgetting what you did in it.** A book is known by its file name, so a file renamed from outside used to come back as a new book with nothing in it. 白い熊 製本 now asks this app to do the rename: the file and everything stored under it — reading place, bookmarks, highlights, notes, drawings, the book's own settings — move in one step, recorded before the file is touched, so a rename cut short by a crash is finished at the next scan and nothing is lost.

## 🗄️ Library, remade
A grid layout with live-adjustable thumbnail, title and author sizes; author and tag pull-down filters (with search-as-you-type and first/last-name sorting) — **or just tap the author printed under any book** to filter the shelf to that author, and tap it again to clear; books by several authors (“John Doe & Jane Doe”) counted under each of them, whether an EPUB, Kindle or FB2 file names them in one tag or many; a three-dot menu on every cover for parallel reading, file info, tags, sharing and deletion; and deletion that actually deletes — folder-synced files included — confirmed by a yellow-framed dialog and an instant library update. A thick black-and-yellow **fast scroller** floats over the grid's right edge: tap anywhere on its track to jump, or grab the fat yellow thumb and sweep a 9000-book library end to end in one swipe.

## 🔎 Rescan on demand — new books in seconds, not minutes
Add books to a synced folder and make the library notice **now**: a rescan button in the library's own top bar, pull-to-refresh on the grid, and **Scan this folder** on any folder card. Finding what is new reads no per-book sidecars at all — the part that turned a rescan into a minutes-long wait — so a 9000-book shelf answers in seconds, and the new books appear *while* the scan is still running instead of after it. Returning to the app rescans by itself, and the result says what it covered: 「9214 件を 1.3 秒でスキャン」, with time spent waiting reported separately from time spent scanning, so a stall can never hide inside a scan.

## 🔑 A library that does not hang on a permission
Android gives folder access to an *installation*, not to your data — so a restore, a reinstall, or freezing the app between readings (suspend + disable + **hide**, which the system treats as an uninstall where permissions are concerned) hands back every book, every reading position and every annotation, and no right to open any of them. Stock's answer is a perfect-looking library in which nothing opens; the first version of this fork's answer was to ask for the folder again, every time.

It no longer asks. With all-files access held, the **whole folder pipeline runs over the path**: the library scan, the sidecars that carry your positions and annotations back into the folder, covers and metadata, opening, deleting, metadata edits and sharing. The books keep the exact identities they were scanned under, so a library indexed without permission is byte-for-byte the library indexed with it — nothing re-imported, nothing duplicated, nothing to undo when the permission returns. The old prompt survives for the one case it was meant for: a folder that *nothing* can reach.

## 🏷️ Metadata that round-trips into your files
Embedded subjects (EPUB `dc:subject`, MOBI EXTH, FB2 genres, PDF Keywords) become library tags on import, and tag edits write back into the files — EPUB OPF rewriting and PDF editing included, the info dictionary and the XMP block alike. Publication date, publisher, language, rating and ISBN are read live from the file; author, title, summary and date are editable for EPUBs and PDFs alike. Everything the info screen shows — title, author, series, publisher, path, summary, tag names — is long-press-selectable and copyable, HTML summaries included.

## 🔠 Per-book format settings & external fonts
Font, size, line height, margins and alignment are book-unique by default — set a mincho for the Japanese novels without touching anything else. Import any ttf/otf; the font picker groups families, detects variable weights, and previews every entry in its own glyphs.

---

## Built on Episteme
A fork of [Episteme](https://github.com/Aryan-Raj3112/episteme) (app id `shiroikuma.shosekietsuran`, so it coexists with the official build), currently tracking upstream **v1.0.62**. Episteme is a beautiful multi-format document and e-book reader for Android; this fork stands on that foundation and keeps its code namespace intact for clean rebases. The code remains under AGPL-3.0; the bundled DjVuLibre sources (`app/src/main/cpp/djvulibre/`) are under the GNU GPL, version 2 or later.

## Building
```bash
git clone git@github.com:ShiroiKuma0/shiroikuma-shosekietsuran.git
cd shiroikuma-shosekietsuran
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ANDROID_HOME=~/android-sdk
./gradlew :app:assembleOssRelease        # or the buildApk convenience task
```
Signing expects a `keystore.properties` mapping onto Episteme's `MYAPP_RELEASE_*` mechanism; without one, build `:app:assembleOssDebug`.
