# Reading and image enhancement

**English** · [Español](./es.md) · [Documentation](../../README.md)

Miko provides configurable viewers, reading directions, double pages and autoscroll.
Image enhancement runs on the device or on a companion server; **Settings › Image enhancement**
holds its settings, server test, cache and history. Slider markers show
download and enhancement progress. Scanlator priorities choose one version of each
chapter while retaining reading progress for hidden duplicates.

## Set up image enhancement

Open **Settings › Image enhancement** (its row says the mode, and the server address when one is
used). The sections keep their order; whatever a mode adds appears below the mode control:

1. **Status**: always shown. An icon, one word and a line: "Connected" with the model and the
   response time, "No connection" or "Server error" with the reason, "No server", "Testing…",
   "On the device", or "Enhancement off". The **History** link on the right opens the history;
   while a chapter or a download is being enhanced the card adds its counts and **See progress**.
2. **Mode**: Off, On the device or On a server, with what it costs underneath. Without Vulkan,
   "On the device" is disabled and the screen says why (unless you already use it).
3. **Server** (server mode): **Address** and **Port**, then **Save and test**. Nothing is saved
   while you type. An empty address, spaces, an invalid address or a port outside 1–65535 is
   explained under the field and not saved. Pasting `http://192.168.1.20:8282/` fills both
   fields ("Address and port separated."); a `192.168.1.20:8282` typed by hand is split when
   the field loses focus or on **Save and test**, never while typing, and a typed port is only
   replaced by one with digits. A server that doesn't answer never marks a field as
   wrong: the result row under the button says what happened, with an icon and text:
   "Connected · model · 935 ms", "Nobody answers at 192.168.1.20:8283 … The usual port is
   8282.", "192.168.1.20:8283 didn't answer in time. Check the address and the port… The usual
   port is 8282." (a firewall that drops the port gives this one), "There's a service at that address, but it isn't
   an image enhancement server.", "The server answered with an error (500)…". **Details** shows
   the technical message.
4. **How pages are sent** (server mode): what is sent (the image or the link) and how (one at a
   time or in batches).
5. **On this device** (on-device mode): model, denoise, scale, GPU use (the one recommended for
   this device is marked) and maximum size.
6. **While you read**: the progress indicator (Off, Compact or Detailed as one connected
   control; its corner as a list of four, next to a small preview of a page with the indicator in
   that corner and at the chosen opacity; then the opacity), the **Enhancement strip on the page
   slider**, and **Pages ahead** with its number (edited in Settings › Reader).
7. **When downloading**: "Only enhance when downloading" and what it changes.
8. **Storage**: cache size, its limit (a list) and **Clear cache**, which says how many files and
   megabytes go.
9. **History** and **Diagnostics** (folded): the 30-day totals, the server's uptime, requests and
   model, and a test enhancement.

The first time you tap the reader's enhancement button, a sheet explains the two modes with
their cost; the on-device line adds what this device suggests ("Recommended on this device:
Balanced performance.", a low-memory or heat warning) or why it can't be used. An info line says
"While pages are enhanced you'll see an indicator with the progress. The original page shows
first." Nothing turns on until you pick a mode and tap **Set up**, which turns that mode on and
opens Settings › Image enhancement over the reader (back returns to the page), where the server
is entered and tested; **Not now** changes nothing. It appears once, and never to anyone who had already turned enhancement
on or off.

## See enhancement progress while reading

When an enhancement mode is on, a small indicator sits in a corner of the reader. It counts
against every page of the chapter ("12/40"), so the total never moves while you read.

| Indicator | Meaning |
|---|---|
| **Queued** | Pages are waiting; nothing has started yet. |
| **12/40** with a ring | Pages enhanced so far. A red badge with a number means that many pages failed while others are still in progress. When every page loaded so far is enhanced and the next ones haven't loaded yet, it says "12 of 40 enhanced · Waiting for the next pages to load", with no time left: pages are enhanced as the reader loads them (the page preload setting sets how far ahead). |
| **Done** | Every page is enhanced or skipped. Hides after about 4 seconds. Skipped pages (too large) are listed apart and never count as enhanced. A chapter opened at a saved page is done once every page from there on is: the pages before it say "not requested" (neither failed nor waiting) and have their own chip in **Enhancement progress**. Read back into them and they are enhanced as usual. |
| **3 failed** | Work has finished and some pages failed. Stays until you tap it. |
| **Offline** | The server refused the connection or timed out. Stays until it answers again. |
| **Set up server** | Server mode is on but no address is set. Tap to open the setting. |
| **No progress** | Pages are queued or being enhanced, but nothing has happened for a while (at least 30 s; longer with batch strategies): what runs gives no answer. Pages that haven't loaded yet are waited for, not counted as stuck, and pages behind where you opened the chapter are not waited for. |
| **Paused** | Enhancement on the device stopped for a moment so reading stays smooth: the reader was slow to respond to your finger, or the phone is very hot. It resumes by itself after a few seconds without stutter. Server mode never pauses for this: the work runs on the server. |

Tap the indicator to open **Enhancement progress** (below), with the pages that need
attention and the cause of each failure. In **Settings › Image enhancement › While you read**, choose **Compact**
(a pill), **Detailed** (two lines and a bar, kept above the page number) or **Off**, plus its
corner and opacity. The indicator hides while the reader menu is open. Screen readers hear the
full state when the indicator is focused, and a short announcement only when the state changes.

After an update, the old overlay choice is mapped once: the detailed panel becomes
**Detailed**; the bar, counter, ring and "Off" become **Compact**. To turn it off again, pick
**Off** under **While you read**.

## Enhancement strip and "Enhancement progress"

With the reader menu open, the floating indicator hides and its text moves to a one-line row
above the page slider ("Enhancing · 12 of 40 · about 1 min 30 s left"). Under the slider track
runs the **enhancement strip**: one lane with the state of every page of the chapter, told
apart by shape as well as color.

| On the strip | Meaning |
|---|---|
| Filled green | Enhanced |
| Filled in the accent color | Being enhanced now |
| Thin line | Queued |
| Red, with a dot underneath | Failed |
| Dashed | Skipped (too large) |
| Empty lane | Not started |
| Dashed lane | Server mode without a server set up |
| Dimmed lane with a crossed-out cloud | The server can't be reached |

The download marker stays on the slider track, so both read at once. **Reader settings ›
General › Download marker on the page slider** still turns the download marker on or off, and
**Enhancement › Enhancement marker on the page slider** now turns the strip on or off. With the
system display size set to large or more, the lane is 6 dp instead of 4 dp. TalkBack reads the
slider as "Page 2 of 40. 12 pages enhanced, 3 queued, 1 with errors".

Tap the status row or the floating indicator to open **Enhancement progress**. It has two tabs:

- **In progress** (mockup 09): the chapter's title and its status line; the strip at full width
  with a tick every 10 pages and the page numbers 1, 10, 20… under it; the chips **Enhanced**,
  **Queued**, **Error** and **Skipped**, which are the strip's legend and filter the list below
  (they wrap onto a second line at large font sizes). By default the list, headed **Needs
  attention**, shows only failed (error icon) and skipped (block icon) pages, each with its cause
  and **Retry**. Then **Pause** / **Resume**, **Retry N failed** when pages failed and, under
  **More** (⋮), **Enhance the chapter again**, which asks first and says how many pages it will
  redo. A footer says where the work runs, with what and how fast ("On a server · Real-ESRGAN
  Anime · 3.2 s per page") with **Configure**. A page the device's texture limit shrank says
  "Effective scale 1.02×, limited by the device".
- **History** (mockup 10): recent chapters grouped by day (**Today**, **Yesterday**, then the
  date), each with a state icon (done, failed, no server, in progress, unfinished), "16 of 16 ·
  51 s · When downloading" (or "In the reader", "2 failed · 1 skipped", "No connection with the
  server"), a thin bar and the time, or **Retry** on a failed or server-less row (in the reader
  for the chapter on screen; from Settings it opens the chapter). Tap a row for its details:
  model or server, skipped pages, the last error and, when recorded, the data sent and received.
  Below, **Summary** ("66 pages enhanced on a server · 4.2 s per page on average") and "The
  last 100 chapters are kept for 30 days."

The same two tabs open full screen from **Settings › Image enhancement › View history**, where
"In progress" lists every active job. The statistics on that screen are totals of the history
(last 30 days, up to 100 chapters), so they always agree with it. The reader settings no longer
have a fifth "Chapter progress" tab.

## Reader options while reading

Tap the centre of the page and then **Settings** (the gear) to open the reader's quick sheet.
It has one height that never changes (60 % of the screen; the whole height on a landscape
phone, with the page still visible at the sides) and three tabs that stay where they are:

| Tab | What it holds |
|---|---|
| **Reading** | Under the heading **Mode and rotation**, **This series** / **All series** at the top decides where the type, direction and rotation go: this title only, or the default for every title. **Pages** / **Strip**, then the **direction** (→ ← ↓) for pages or **With a gap between pages** for a strip. One line says what the default is ("Automatic: vertical strip." when auto webtoon picked it) and ends with **Use the default** (checked while the series uses it). **Rotation ›** opens the list of orientations. Below, under the mode's name with **All series** on the right, the five options of the mode in use (toggles are switches) (tap zones, scale, crop borders, double page and landscape zoom for pages; tap zones, side padding, crop borders, double-tap zoom and width for a strip), and, after a divider, **All reader settings ›**. Tab icons: book, brightness, image. |
| **Display** | Background colour, custom brightness, colour filter (its sliders open inside the sheet without it jumping, and the page stays undimmed so you see the result), grayscale, inverted colours, keep screen on and the page number. These apply to every series. |
| **Enhance** | Mockup 16: a status card in the indicator's words ("Enhancing · 12 of 40" / "2 failed · about 1 min 30 s left") with **See progress** on the right (off: says so; a server mode with no address: says so with **Configure**); **Mode** as three connected buttons **Off / Device / Server**; "Applies to all series."; **Enhance this chapter again** with "Repeats the 40 pages on the server" (or on this device; the confirmation names the page count); a divider; **Image enhancement** ("Server, indicator, cache and diagnostics") with a chevron. The server address and port live only on the Image enhancement screen. |

Only the handle at the top closes the sheet, with a tap or a drag down (TalkBack reads it as
"Close reader options"); scrolling inside it never does. The sheet
reopens on the tab you used last while you read the chapter. The enhancement indicator still
opens **Enhancement progress** directly, or the Enhance tab when the server is not set up.

**All reader settings** and **Set up image enhancement** open Settings over the reader; back
returns to the page.

The bottom bar shows a label under each button whenever each one gets at least 64 dp of the
window's width (`readerBarShowsLabels`; a tablet always does), and a tooltip with the name
otherwise. Batch K (mockup 07): installs that never customised "Bottom buttons" get Chapters ·
Web · Enhance · Settings (`MIKO_READER_BUTTONS_DEFAULTS`), the icons are `onSurface`, and an
active Enhance button is primary (icon and label). **Reading mode** and **Rotation** apply as soon as you tap
a choice; there is no "Apply" button any more. Both show the mode or rotation in use as
selected (when the series follows the default, the default's), and **Revert to default** is
always there; it is greyed out while the series already uses the default.

### Reader sheets on the side

The reader follows **Settings › Appearance › Menus and panels**, like the rest of the app; there
is no separate reader setting. On **Automatic** a tablet, or a phone in landscape (600 dp wide or
more), opens the reader's sheets on the right; **Left** and **Right** apply on a phone in portrait
too, as long as the window is at least 336 dp wide.

- **Full height:** the quick sheet, **Enhancement progress** and the chapter list run from the top
  of the screen to the bottom, on a 400 dp column (less on a phone, which always keeps 56 dp of the
  page visible). The 60 % and 75 % heights and the chapter list's 500 dp cap only apply at the
  bottom. The chapter list still opens on the chapter you are reading.
- **Short sheets:** **Reading mode**, **Rotation**, the page actions (long press on a page) and the
  image enhancement first-run sheet keep their own height and sit where **Alignment of side
  panels** says (centred by default).
- **Display tab:** the page is not dimmed and the reader's bars hide, as at the bottom. On the
  side the page sits next to the sheet instead of under it, so you see the whole colour filter
  result while you move the sliders.
- **Closing:** in the quick sheet, the handle becomes a close button at the top; the page beside
  the sheet and back close it too. Dragging the sheet itself never closes the quick sheet, so the
  sliders are safe.

## Settings › Reader

Settings › Reader is a cover with **Default reading mode**, one row per page with a preview
of what is inside, and a link to **Image enhancement** with its current mode (its own row is at the
root of Settings):

| Page | What it holds |
|---|---|
| **Mode and orientation** | Double-tap animation, reading-mode toast, tap-zone overlay, default rotation, skipping read, filtered or duplicate chapters, chapter transitions, auto webtoon, keep reading position |
| **Paged** | Everything for paged reading, plus double-page layout, invert double pages and centre margin |
| **Vertical strip** | Everything for the strip and the strip with gaps, plus smooth autoscroll |
| **Controls and gestures** | Smaller tap zones, the page slider (horizontal, vertical in landscape, left-handed), volume keys, long tap, folder per title and the bottom-bar buttons |
| **Display** | Background, fullscreen, cutout, keep screen on, page number, E-Ink flashes, and the **Page bar** group (download marker, enhancement strip) |
| **Loading and cache** | Preloaded pages, download threads, cache size, aggressive loading, instant retry and archive mode |

No page has more than 18 rows. If an update adds a reader option that has no page yet, an
**Other settings** row appears on the cover with it, so nothing disappears.

## Enhance a cover

1. Add the manga to your library and open its full-screen cover.
2. Choose **Enhance** and select the on-device or remote engine.
3. Wait for completion or cancel explicitly. The result becomes the custom cover, and the result
   dialog offers **Keep** or **Back to the original**.

An enhanced cover that comes out as one flat colour, or doesn't decode, is never saved: the
dialog closes with "The enhanced cover came out blank, so the original stays"
(`EnhancedImageCheck.isBlank`, run on the encoded JPEG decoded at 1/8 size).

The remote option stays disabled until a configured server reports it is ready.
On-device models ship in the APK and use the reader's model, scale, noise and
performance settings. Native progress is shown when available; otherwise a spinner
indicates work. There is no separate per-cover model selector or preview; **Back to the
original** in the result dialog undoes it.

## Maintain cover storage

The viewer shows file size when measurable. **Redownload** confirms removal of the
custom/enhanced cover and cached network file before requesting the original again.
**Recompress** writes lossy WebP at quality 85 and keeps it only if smaller.
These maintenance actions apply to library entries with network sources, not local
files. On narrow screens they are grouped in the overflow menu.

## Technical reference and limitations

`MangaCoverScreenModel` owns enhancement state separately from the manga dialog so
progress overlays do not replace the cover viewer. It requests software bitmaps with
hardware allocation and memory-cache insertion disabled. Coil-owned bitmaps are never
recycled by the feature. Results are clamped, encoded and saved through `Manga.editCover`;
`coverLastModified` invalidates image keys.

Remote cancellation stops coroutine work. A blocking native call finishes before
its cancelled result is recycled. The native engine has a single model/mutex, so
changing models while reader enhancement runs can interrupt that page's enhancement.
Recompression uses a temporary file plus rename and rechecks size before replacement.

**White covers (fixed after the phone test of 4a).** The native pass (`waifu2x.cpp`) wrote each
output pixel's alpha as `alpha * 255`, but the bicubic alpha plane is already 0–255: ~65025 was
narrowed to a byte and wrapped to 1, so every enhanced pixel was almost fully transparent. A JPEG
encode of that came out solid white. The alpha is now clamped like RGB. The bug was there since the
first commit; it is shared by every on-device path (reader pages, downloads, covers).

**Blank on-device output: damaged model files (fixed after the final retest).** The alpha fix
above was real but not enough: every bundled NCNN weight file (`app/src/main/assets/*/*.bin`) had
been damaged by git. `.gitattributes` says `* text eol=lf`, so the initial commit rewrote each
CRLF byte pair inside the weights as LF (each file lost 1–8 bytes; none of them contained a single
CRLF any more). The damaged networks load without error and return NaN for every pixel, and
`std::min(255.f, NaN)` is 255, so the native clamp turned that into solid white. Since the first
commit, on-device enhancement has never produced a real image on any model.

- The weights are restored from the official releases (nihui/realcugan-ncnn-vulkan 20220728,
  nihui/waifu2x-ncnn-vulkan 20250915, xinntao/Real-ESRGAN v0.2.5.0); each damaged file equals
  its official one with CRLF → LF applied. `*.bin` and `*.db` are now `binary` in
  `.gitattributes`, and `LocalModelAssetsTest` pins the SHA-256 of every bundled weight.
  `realesrgan-models/v3-general/x4.bin` has no known source and no caller; it is left as is.
- `Waifu2x.extractModelsToCache` used to keep any cached file that existed, so a phone would keep
  the damaged copies after an update. It now extracts again whenever the installed APK changes
  (`.extracted-from-apk` stamp: version code + `lastUpdateTime`) and writes through a temp file.
- The native pass rejects an image whose tile output holds NaN/Inf, a tile that failed, or an
  output smaller than the tile content, instead of writing white or leaving a transparent hole.
  `Waifu2x.processBitmapHelper` treats "native returned its input" as a failure (it used to be
  cached as the enhanced page).
- Tile geometry lives in `cpp/tile_geometry.h` and is tested on the host by
  `app/src/test/cpp/tile_geometry_test.cpp` (not run by Gradle; the command is in the file).
  Measured with the official models: Real-CUGAN SE/Pro/Nose and waifu2x upconv7 return
  content × scale (padding already cropped, offset 0); Real-ESRGAN returns the padded tile ×
  scale (offset prepadding × scale); waifu2x cunet needs an even tile content for 2x (odd edge
  tiles lost 2 px) and a multiple of 4 with a 28 px border for its noise-only model. Real-CUGAN
  and Nose return the right size for any tile but garbage pixels unless the content is a multiple
  of 2 (2x, 4x) or 4 (3x), which hit the edge column of most images (an 883 px cover leaves
  115 px). These tiles are now rounded up (`tile_align`). Real-CUGAN 4x returns a residual and
  was dark and noisy; the input, upsampled nearest-neighbour, is now added
  (`add_nearest_input`), as upstream realcugan-ncnn-vulkan does.
- `UpscaleModels.effectiveScale` is the one rule for the scale a model runs at. The scale
  preference is shared, so a 4 stored for Real-CUGAN made Waifu2x load its 2x network into a 4x
  buffer and Pro look for an `up4x` file that doesn't exist.
- Reader, on-device: a page already larger than **Final size** (default 1600 × 1600) is left
  unenhanced (`LocalUpscaleSizing`, unit-tested). That skips every long-strip page, which is the
  final retest's "0 of 16"; the decoder now logs the skip with the sizes, and logs a model that
  fails to load or a native failure, instead of saying nothing. The download path does not apply
  this rule (it upscales and caps the output); whether the box should apply to strips is open.
Large images may be sampled to limit memory. These paths still need device checks.

### Enhancement progress store (R2.1)

`UpscaleProgressStore` (`util/waifu2x/progress/`, an Injekt singleton) keeps one
`ChapterUpscaleProgress` per chapter: a `PageState` per page (`NONE`, `QUEUED`, `WORKING`,
`DONE`, `SKIPPED`, `FAILED`), failures with a `FailCause`, a moving average of time per page and
the config hash the entry was computed with. Nothing polls the disk: the cache is scanned once
when the reader opens a chapter (`ReaderUpscaleProgress`) and again after an invalidation.

- **Who pushes events.** `ImageEnhancer` (queued, started, batch results, queue dropped), the
  Coil decoder (done, cache hit, skipped, failed) and the page holders' direct path for the
  visible page (`UpscaleEvents.trackRemote`). The remote upscaler still returns `null` on
  failure, but records the cause in an `UpscaleFailureCapture` coroutine element, so the
  decoder reports `CONNECTION_REFUSED`, `TIMEOUT`, `SERVER_ERROR`, `WRONG_SERVICE` (HTTP
  404/405), `NOT_CONFIGURED` or `DECODE` before falling back to the original. A failed batch
  request marks every page it carried.
- **Server state.** A refused or timed-out request sets `ServerState.Offline(host)`; a page the
  server enhances sets it back to `Ok`; a blank host is `NotConfigured`.
- **Invalidation.** Changing mode, model, scale or server calls `onConfigChanged`, and
  `ImageEnhancementCache.onInvalidated` reports `clear`, `clearChapterCache`, `clearForChapter`
  and `trimIfNeeded`; the affected pages lose their finished state until the next scan.
- **Strategy and rebuilds.** The remote strategy is not part of the configuration: it sends the
  same pages to the same server and writes the same cache, so changing it only moves the pacing
  (`onPacingChanged`, `UpscaleProgressReducer.paced`). It used to rebuild the entry from scratch:
  the decoder reports a page done before writing it, the rebuild's scan ran before the file was
  there, and the page's retry was swallowed because its request was still pending, so the count
  stayed one short ("12 of 18") and then said "No progress". Two guards remain for any rebuild:
  `onChapterOpened` keeps an entry with the same origin, config hash and pages
  (`UpscaleProgressReducer.reopen`), and `onPageSettled` on a page that already had no state
  (its result went to an entry that was replaced) scans the disk again, so a page that finished
  meanwhile still counts.
- **Stalled.** The store's own timer marks an entry stalled when pages are queued or running
  (`ChapterUpscaleProgress.hasActiveWork`) and no event came for
  `max(30 s, 3 × ms per page × batch size)`, never below the holder's 120 s wait with batch
  strategies, and the holder's wait (45 s / 120 s) before an average exists. Pages from
  `focusPage` on with no state (`hasPendingAhead`) are still owed but never stall: the prefetch
  queues a page once it reaches `Page.State.Ready`, so they are pages past the preload window,
  waiting for the reader. They used to count, and a chapter opened at page 1 said "No progress"
  about 45 s later, once its loaded pages were done (phone retest 2). With nothing queued or
  running and pages still owed, the indicator is `IndicatorState.Processing(waiting = true)`:
  "12 of 16 enhanced · Waiting for the next pages to load", no time left, no "Working". The
  reader reports its position with `onFocusChanged`; moving it is not an event, and it clears a
  stall when nothing is queued or running. Pages behind `focusPage` are never
  queued (`isFarBehind`), so they don't count as owed and the time left (`owedPages`) leaves
  them out. Download entries are only stalled with work queued or running.
- **Not requested.** Pages before `focusPage` with no state are `ChapterUpscaleProgress.notRequested`
  (reader entries only). The indicator counts them as settled: with no failure and every other
  page done or skipped it is `IndicatorState.Done(…, notRequested)`, with failures and nothing
  owed it is an error. A chapter opened at a saved page and read to the end used to stay on
  "Enhancing · 13 of 18 · Working" with a spinner forever. The strip counts them
  (`StripCounts.notRequested`), the rows carry `UpscalePageRow.notRequested`, and the sheet's
  `PageFilter.NOT_REQUESTED` chip lists them; moving the focus back makes them owed again.
- **Following the chapter.** `ReaderViewModel.onPageSelected` calls `followEnhancementChapter`
  before it queues anything: the first page selected of another chapter resets the enhancer
  with that page as the initial target and moves the store's entry (and so the indicator, the
  sheet and the history row) to that chapter. This covers opening the reader at a saved page,
  the next/previous buttons, the chapter list and scrolling across a transition. After a chapter
  picked in the chapter list loads, the reader opens it the way it opens a chapter: at its saved
  page while unread (or with "preserve reading position"), else at page 1
  (`ChapterJump.startPage`, taken when the chapter is picked, before anything can write its
  progress). In webtoon mode, `WebtoonViewer.prepareChapterJump` hides the strip before the
  load; when `setChapters` brings the picked chapter it moves to that page, selects only that
  page and shows the strip (`finishChapterJump` covers a failed load and picking the chapter
  already open). The pager moves after the load (`moveToRequestedPage`), as the buttons do. The
  webtoon recycler used to keep its scroll index over the new adapter list: picking the next
  chapter kept showing the previous chapter's page, and a non-adjacent pick selected pages of a
  neighbouring chapter on the way, marking it read and saving page 1 over the picked chapter's
  saved page. Not moving the viewer at all was inherited (`loadNewChapterFromDialog`). `followEnhancementChapter` used to run
  from `init` and `loadNewChapter` only, after the viewer had already selected the page (so the
  reset dropped what was just queued and set the target to page 0), and never for the buttons
  and the dialog, which load through `loadAdjacent`. `ImageEnhancer.enhance` also opens its
  initial-target gate with any high-priority request, and the prefetch sends the first page it
  queues as high priority, so a focused page that needs nothing can't hold the rest back.
- **Queued again at once.** After an invalidation or a settings change the store rescans the
  chapter and then emits its id on `requeueRequests`; the reader runs its prefetch again from
  the current page. "Enhance chapter again", **Clear cache** in the hub and a model or server
  change used to wait for the next page change (minutes with a frozen time left). The prefetch
  skips pages the store already has done, skipped or running (`UpscaleSchedule.shouldQueue`),
  so a page change no longer sends finished pages back through the queue.
- **Reducers and projections.** All transitions are pure functions in `UpscaleProgressReducer`
  (unit-tested). Surfaces read `distinctUntilChanged` projections from `UpscaleProjections.kt`:
  `activeIndicator()` (the reader indicator), `activeSummary()` (hub and reader sheet),
  `activeRows()` (per-page rows), `pageStates(chapterId)` (slider notch).
- **The polling loop is gone.** `ReaderViewModel` no longer stats cache files; the page-slider
  notches follow the pages' status flows and the store while the menu is open. The overlay
  variants A–D, `processingStatus`, `PreloadStatus` and the enhancer's per-page records were
  removed.
- **Hooks for later items.** The strip (R2.2) reads `pageStates`/`activeRows`. The progress sheet
  and history (R2.4) use `setPaused` and write a history row before `onChapterClosed` evicts an
  entry. Download-time enhancement (R2.5) opens entries with `UpscaleOrigin.DOWNLOAD`; until
  then, events for a chapter without an entry are dropped. Server checks (R2.6) report through
  `onServerState`. Input-blocking protection (R2.8) uses `PauseReason.INPUT_PROTECTION`.
- **Indicator.** `UpscaleIndicator` (`presentation/reader/`) is drawn after the app bars, reads
  `ReaderPreferences.upscaleIndicator()` (`miko_upscale_indicator`: 0 off, 1 compact, 2
  detailed; position and opacity reuse the old overlay keys) and has a 48 dp touch target, a
  button role, a full content description and a polite live region. `UpscaleIndicatorLegacyMigration`
  (version 4) writes the new key once from `pref_enhancement_overlay_type` when it was never set.
- **Known limits.** Split halves of a page share one slot. Skipped pages still extend the old
  page-slider notch, which only shows when there is no strip.

### Strip, progress sheet and history (R2.2, R2.4)

- **Strip.** `UpscaleStrip.kt` (`presentation/reader/`) draws `UpscaleStripState`, built by the
  pure `toStripState`/`buildStripRuns` in `UpscaleStripModel.kt`: contiguous pages with the same
  state are one `StripRun`, so a long chapter draws a few shapes, not one per page.
  `ChapterNavigator` gets it from `rememberActiveUpscaleStrip()` (the store's `activeStrip()`
  projection, gated by `showUpscaleNotch()`) inside `// MIKO` islands: the rail sits in the
  slider's track slot, translated 4 dp below the track, so rotation (vertical slider) and RTL
  apply as for the notches; the upscale notch is only drawn when there is no strip. The status
  row (`UpscaleStatusRow`) is emitted only by the horizontal navigator, into the bottom bar's
  column; `ReaderActivity` provides `LocalUpscaleProgressOpener` around the app bars so it
  opens the sheet. Colors are the `upscale-state-*` tokens (`upscaleStateColors()`); "done"
  uses fixed greens (#2E6B3A light, #8FD7A0 dark) because Material 3 has no success role.
- **Sheet.** `UpscaleProgressSheet.kt` replaces `UpscalingProgressPage`. `MikoReaderSheet`
  (formerly `ReaderSettingsDialog`) shows it (an `AdaptiveSheet`, 75 % of the screen height, full height under 480 dp) when opened
  on `READER_SETTINGS_UPSCALE_PROGRESS_TAB`; the dialog itself is down to four tabs. Retry
  reloads the viewer (`onRequestReload`), so failed pages run again and finished ones come from
  the cache. "Enhance chapter again" calls `forceReupscale`, which now clears the chapter with
  the hash of the mode in use (`enhancementConfigHash`), not always the remote one.
  `UpscaleProgressScreen` hosts the same content from the hub. Page lists are `LazyColumn`s
  filtered by the pure `filterPageRows`/`PageFilter`.
- **Effective scale.** The decoder reports `UpscaleEvents.limited(chapterId, page, scale)` when
  the texture limit shrinks a result (C2-23); the store keeps it in
  `ChapterUpscaleProgress.limitedScales` until the settings or the cache change.
- **History table.** `upscale_history` (migration `56.sqm`, same DDL in `upscale_history.sq`)
  holds one row per chapter session: chapter and manga ids, titles, origin (0 reader, 1
  download), mode, model (local model name or `host:port`), page counts, bytes, `started_at`,
  `updated_at`, `finished_at` (null while open), `active_ms` and `last_error` (a `FailCause`
  name). No
  foreign keys, so rows outlive their chapters. Not part of backups.
  `UpscaleHistoryRepository` / `UpscaleHistoryRepositoryImpl` follow the action-journal pattern.
- **Writing.** `UpscaleHistoryRecorder` follows the store's snapshot (attached when the store is
  first created, in `AppModule`). A session starts with the first page queued, running or
  failed, so a chapter the cache already holds whole writes nothing. It continues the latest
  row of the chapter when that row has the same origin, mode and model and ended less than 30
  minutes ago; otherwise it inserts one. Counts are saved at most every 2 s; the row is closed
  when the entry is evicted (reader closed or moved on, download finished) or its config hash
  changes. Its `finished_at` is when its last page settled (done, failed or skipped,
  `historySettledAt`), not when the reader closed, so reading on after the chapter is enhanced
  doesn't inflate the hub's time per page. A continued row that gets no new page keeps its old
  end. At start, rows a dead process left open are closed at their `updated_at` (the last save,
  within 2 s of the last page event), then the table is pruned to 100 rows and 30 days. The
  store, and with it this cleanup, is created when the app starts (`App.onCreate`), not when the
  reader or the hub first needs it.
- **Duration.** `active_ms` adds up the spans in which the entry had a page queued or running
  (`HistoryActiveTime`); a continued row keeps its earlier total and the gap before it is not
  added, and a span still open when the session ends counts up to its last settled page. The
  row's duration and the hub's time per page come from it (`UpscaleHistoryEntry.durationMs`,
  `UpscaleHistoryStats.avgMsPerPage`, rows without active time left out). A row continued after
  20 minutes of reading used to last 20 minutes, so the hub said 26 s per page instead of
  10–20 s.
- **Statistics.** `UpscaleHistoryStats.from(rows)` gives the hub's totals; the old session and
  "all time" counters are no longer shown. `UpscaleStats` still feeds the lifetime preferences,
  now with atomic updates.
- **Traffic (F-34).** `bytes_sent`/`bytes_received` are the real bytes of the remote requests:
  `RemoteUpscaler` counts the request body and the answer as it reads it (`CountingSource`) and
  reports them with `reportUpscaleTraffic`, which adds them to the chapter named by the calling
  coroutine's `UpscaleTrafficTarget` (set by `UpscaleEvents.trackRemote`, `DownloadEnhancer` and
  the batch path of `ImageEnhancer`; a batch counts for its first page's chapter). The store keeps
  them in `ChapterUpscaleProgress.bytesSent/bytesReceived`; a continued history row adds them to
  what it had. On-device enhancement sends nothing. The row details show them once non-zero.
- **Known limits.** **Pause** in
  "Enhancement progress" sets `PauseReason.USER` on the reader's chapter (`ImageEnhancer.awaitNotPaused`
  waits on it); the protection pause never overrides or clears it. With the slider on a side,
  the status row sits above the bottom bar (`ReaderAppBars`, F-16).

### Reading stays smooth with enhancement on (R2.8)

What R0.17 did not cover of C2-31 (proposal 4.9). The pure rules live in
`util/waifu2x/schedule/` and are unit-tested (`UpscaleScheduleTest`, `ProtectionPolicyTest`).

- **Main-thread work removed.** `WebtoonPageHolder.setImage` and `PagerPageHolder.setImage` run
  on the main thread (`MainScope`). In server mode they used to look up the cache, read a whole
  enhanced page (several MB) and copy the original twice there; all of it now runs in
  `withIOContext`.
- **No upload inside the frame.** An enhanced page was handed to the view as a software bitmap,
  so RenderThread uploaded it (up to the device's texture limit, ~100 MB for a 2x long-strip
  page) inside the frame that first drew it, with the main thread waiting in `syncAndDrawFrame`:
  the stack of the C2-31 ANR. `TachiyomiImageDecoder` now makes enhanced pages (`enhanced` or
  `alreadyUpscaled`, which the swap in `ReaderPageImageView.replaceWithEnhanced` now sets)
  hardware bitmaps on the decoder thread, up to `GLUtil.DEVICE_TEXTURE_LIMIT`
  (`UpscaleSchedule.enhancedMayUseHardware`). A user who lowered **Custom hardware bitmap threshold** (Advanced)
  below its default keeps software bitmaps. The queue's own requests ask for `ARGB_8888`: nobody
  displays that bitmap, so it is never uploaded.
- **Ahead of the reader.** The queue orders work with `UpscaleSchedule.rank`: the current page,
  then every page ahead in reading order, then the two pages just behind. Before, it ordered by
  distance alone, so the page behind tied with the page ahead. `reprioritizeAround` cancels
  queued work for pages more than two behind (`isFarBehind`); their slot goes back to no state.
- **Holders follow their own slot.** `ImageEnhancer.awaitQueuedResult` reads the page's slot in
  the progress store (in memory) instead of checking the cache file every 500 ms, and no longer
  gives up after a 1.5 s grace. Only the focused page sends its own server request
  (`holderMayRequest`); `isFocusedTarget` now takes the chapter, so page 3 of the next chapter is
  not mistaken for page 3 of the current one. Before, every bound holder that the queue had not
  claimed after 1.5 s sent a duplicate request, including the next chapter's pages, bound as soon
  as the preload appended them.
- **Protection pause.** `UpscaleFrameMonitor` (installed by `ReaderActivity`) feeds
  `UpscaleProtection` with each frame's duration (`FrameMetrics`, on its own thread) and, on
  Android 10+, the thermal status. `ProtectionPolicy` pauses the queue on one frame of 500 ms or
  more, three frames of 100 ms or more within 2 s, or severe heat in on-device mode, and only
  while enhancement has work pending. Scrolling alone never pauses: in the long strip the work
  would never advance. Frames with an impossible duration (the "Davey! duration=9223…ms" lines
  of R0.18) are ignored. It resumes after 5 s without a bad frame; a pause soon after a resume
  doubles that, up to 60 s. The page on screen keeps its own path, so it still gets enhanced.
  Frames count only in on-device mode (`ProtectionPolicy.framesCount`): a server's work never
  slows the reader's frames, and pausing it for a slow swipe held back the pages ahead while
  scrolling (the phone test of phase 2 saw 1 enhanced page per 20-swipe run, against 4-5 before
  R2.8; this pause is one likely cause, the server work thrown away on cancelled requests the
  other).
  The pause is mirrored into the store as `PauseReason.INPUT_PROTECTION` (indicator: "Paused so
  reading stays smooth") and never overrides or clears a user pause. The queue also waits while
  the chapter being read has `PauseReason.USER`, the hook for a Pause action.
- **Cancelling is not failing.** A page the reader leaves while its request runs (the holder is
  recycled, the queue is reset or released) goes back to no state: it is not counted as failed,
  not marked on the strip and not written to the history. The single-image requests
  (`/upscale`, `/upscale/url`) are now cancellable like the batch ones, so cancelling closes the
  connection and the server stops work nobody will read; the holders, the decoder, the remote
  upscaler and the enhancer's worker rethrow the cancellation instead of logging it as an error.
- **Offline sooner.** The remote clients' connect timeout is 5 s (was 10 s). It covers only the
  TCP handshake; uploads and the server's work keep their own timeouts. A server that doesn't
  answer is reported offline in under 10 s with the reader's first page.
- **Verification.** Repeat R0.18's script (`r018-phone/run_build.sh`, modes 2 and 3) with a
  Perfetto trace on every repetition, not only the first: the worst swipe across the remote
  repetitions, the main-thread slices over 100 ms near `Requesting to preload chapter`, and
  whether `syncAndDrawFrame` still waits on a texture upload.

### Image enhancement screen and server test (R2.6)

- **One screen.** `UpscalingHubScreen` (Miko-only, edited in place) is reached from a row in the
  root of Settings (`SettingsMainScreen`, `// MIKO` island; subtitle from
  `upscaleSettingsSummary()`, preferences only). The old first row of Settings › Reader is gone
  (`SettingsReaderScreen`, `// MIKO` island). Settings search indexes its sections and controls
  (`UpscalingHubSections`, R3.4; see [Settings](../settings/en.md)).
- **Validation.** `ServerAddress` (`util/waifu2x/UpscaleServerCheck.kt`, pure, unit-tested)
  splits pasted URLs (`splitHostInput`; `applyHostEdit` decides when: a complete paste at once,
  anything else on focus loss or save, never while typing; `insertedLength` tells a paste from a
  key) and checks the host
  (IPv4, host name, bracketed IPv6) and the port (1–65535). `UpscaleServerForm`
  (`presentation/reader/settings/`) keeps the typed text and writes `pref_remote_upscaler_host` /
  `pref_remote_upscaler_port` only from **Save and test** and only when both are valid. The keys
  and their values are unchanged; a saved host that wouldn't pass today is kept until the user
  saves again.
- **Test.** `RemoteUpscaler.testServer` calls `/status` with the same 5 s connect timeout and a
  10 s read cap, and `ServerTestRules.classify` turns the answer into `ServerTestResult`:
  `Connected(model, latencyMs)`, `NotReady` (`upscaler_ready` or `binaries_ready` false),
  or `Failed(FailCause, httpCode)`, where a non-JSON answer or JSON without any upscaler field is
  `WRONG_SERVICE` and exceptions go through `classifyUpscaleFailure`. The result is pushed into
  the progress store (`ServerTestRules.toServerState`), so the reader's indicator agrees.
  `checkStatus` is unchanged for its other callers. The model shown is `model_display_name`,
  else `model`.
- **Sending.** `RemoteStrategyChoice` maps the two questions onto the same
  `pref_remote_upscale_strategy` integer.
- **Shared composables.** `ConnectedChoiceRow` (48 dp connected single choice with a check on the
  selected option; labels wrap to two lines, and when one can't without cutting a word,
  `ChoiceRowFit` stacks the options into full-width rows) and `UpscaleServerSection` are used by the screen, the first-run sheet and the
  reader sheet's Enhancement tab, whose server fields are validated the same way now (its bare
  red "!" is gone). `LocalUpscalerSettings` takes `showPreload` and `recommendedPerformance`.

### First activation and device limits (R2.7)

- `UpscaleDeviceCapabilities.read` checks Vulkan 1.0 (`FEATURE_VULKAN_HARDWARE_VERSION`),
  `isLowRamDevice`, `memoryClass` and whether the thermal status is already severe (the threshold
  `UpscaleProtection` pauses on). `UpscaleDeviceRules` (pure, unit-tested) decides: on-device
  needs Vulkan; the recommended GPU use is Balanced, or Battery saver on low-memory devices
  (`isLowRamDevice` or a memory class under 256 MB).
- **Existing users keep what they have.** `applyFirstActivationDefaults` writes the recommended
  `pref_realcugan_performance_mode` only when it was never set **and** enhancement was never
  activated (`pref_enhancement_mode` and `pref_last_enhancement_mode` never written). It runs from
  the sheet, from the screen's mode control and from the reader button.
- **Shown once.** `ReaderBottomBar` (`// MIKO` island in the KMK toggle block) asks
  `UpscaleDeviceRules.shouldShowFirstRun`: the new app-state preference
  `miko_upscale_first_run_shown` (`Preference.appStateKey`, default false, not backed up) is
  false, enhancement was never turned on or off, and it is off. The preference is set when the
  sheet opens. F-01: the preference no longer decides; while enhancement is off and
  `pref_last_enhancement_mode` was never written, every tap opens the sheet again, also after
  **Not now**, so a tap never starts on-device enhancement without a choice. Turning it off from
  the button or the quick sheet writes that preference (`UpscaleDeviceRules.rememberModeBeforeOff`),
  so the next tap restores the chosen mode. The button is an `IconToggleButton`, so it announces
  its on/off state.

### Chapter list without runBlocking (R2.9)

`ReaderViewModel.chapterList` was a `lazy` with `runBlocking` inside, computed by whichever
thread read it first; `getChapters()` was called from composition (the chapter-list dialog). It
is now loaded once by `init()` on the IO dispatcher (`loadChapterList()`, a suspend function with
the same body, `runBlocking` replaced by `run`) into `chapterListState`; `chapterList` reads its
value and `chapterListFlow` exposes it. The synchronous reads keep working unchanged:
`init()` (`first { chapterId }`), `getChapters()` (dialog, now keyed on `chapterListFlow` in
`ReaderActivity`), `loadChapter()` (neighbours), `loadNewChapterFromDialog()`,
`deleteChapterIfNeeded()` and `toggleBookmark()`. `unfilteredChapterList` (E-Hentai
"mark previous read" and duplicate marking, one caller on the main thread) became a suspend
function with the same once-loaded cache. Not converted: the two `runBlocking` for merged
references in `init()`, which already run inside `withIOContext`.

### Quick sheet, settings pages and the setting row (R3.1, R3.2, R3.5)

- **`SettingRow`** (`presentation-core/.../components/SettingRow.kt`) is the one row for every
  preference kind. `SettingRowControl` (`Switch`, `Checkbox`, `Radio`, `TriState`, `Slider`,
  `Navigation`, `Action`) decides the accessibility contract in `Modifier.settingRowSemantics`:
  the whole row is one focus stop with the role and the state (`toggleable` / `selectable` /
  `triStateToggleable`, an explicit `stateDescription` for tri-state filters and slider values),
  the control drawn inside is passive, and the row is at least 48 dp. Anatomy: leading slot,
  title, summary, a disabled-reason line shown only while disabled, trailing control, and a
  bottom slot (the slider). `SettingRowStyle` carries the metrics: `preferenceStyle` keeps the
  Settings screens' 16 dp insets and 16 sp title, `sheetStyle` keeps the sheets' 24 dp insets
  with the control first, and `style()` is the target anatomy for new surfaces. Routed through
  it: `BasePreferenceWidget` (so every Settings row), and `BaseSettingsItem`, `TriStateItem` and
  `BaseSliderItem` in `SettingsItems.kt` (so `CheckboxItem`, `RadioItem`, `SortItem`,
  `IconItem`, `SliderItem`). A slider row is the exception to "the row is the stop": the slider
  itself is the one stop, labelled with the title and read with the value, at least 48 dp tall,
  and the row's texts are hidden from TalkBack (a focusable slider keeps its own node, so a merged
  row would read twice and leave the slider unlabelled). The library's "My tags" filter row goes
  through `SettingRow` too. The list dialog rows (`ListPreferenceWidget.DialogRow`) use
  `settingRowSemantics` directly and now announce the radio role.
- **Slider rows** (`BaseSliderItem`, R4.8): one focus stop of at least 48 dp that is a SeekBar
  with the label and the value. The Material3 slider can't be merged into a labelled parent: its
  node is a merge boundary of its own (foundation's `progressSemantics` sets `mergeDescendants`),
  so a merging box only gave a labelled View next to an unlabelled SeekBar (phone test of 4a).
  A merging box doesn't work either: Compose moves the description of a merging node that has
  children into a fake child, so the final retest still saw an unlabelled SeekBar over a
  labelled, non-focusable View. The box around the slider therefore uses `clearAndSetSemantics`:
  it is a leaf (the slider inside, which still handles touch, leaves the tree) and carries the
  description, `stateDescription`, `progressBarRangeInfo` and `setProgress` itself (TalkBack's
  swipe up/down and the volume keys move it; `sliderValueForProgress` snaps the target to the
  range). It also mirrors the slider's keyboard focus (`focused`, `requestFocus`, through the
  slider's interaction source and a `FocusRequester`), so it is focusable and the arrow keys still
  move the slider. The description carries the value ("Titles per row, 4", `sliderDescription`)
  because uiautomator on API 31 doesn't print `stateDescription`.
- **Settings › Reader** is `ReaderSettingsCoverScreen` plus `ReaderSettingsSubpageScreen(page)`
  (`presentation/more/settings/screen/reader/`). `SettingsReaderScreen.kt` is not edited:
  `ReaderSettingsPartition` flattens its `getPreferences()` and assigns each item to a
  `ReaderSettingsPage` by preference key (`pageOfKey`). Keyless items (sliders) take the page of
  the nearest keyed item of their group; unknown keys go to `OTHERS`. A group keeps its header
  only on the page that holds most of it. The rows that lived only in the old sheet
  (`smoothAutoScroll`, `showDownloadNotch`) are added by their subpage. The Settings root points
  "Reader" at the cover in one island in `SettingsMainScreen.kt`. The settings search
  (R3.4) indexes the cover and every subpage through `readerSettingsSearchScreens`, so a reader
  result opens its subpage, never the flat inherited screen ([Settings](../settings/en.md)).
  Inherited rows whose KMR/SYMR strings have no Spanish get Miko labels on the subpages through
  `readerRowLabelOverrides` (by preference key, in `ReaderSettingsScreens.kt`); the flat screen
  keeps the upstream text.
  `ReaderSettingsPartitionTest` reads the inherited screen's source and fails when a row has no
  page, so a merge that adds one is noticed.
- **Quick sheet.** `MikoReaderSheet.kt` replaces `ReaderSettingsDialog` behind one island in
  `ReaderActivity.kt` (both `Dialog.Settings` and `Dialog.UpscaleSettings`); `ReadingModePage`,
  `GeneralSettingsPage`, `UpscalingPage` and `ReaderSettingsDialog` stay in the tree unused, and
  `ColorFilterPage` is reused as is. Pure parts are in `MikoReaderSheetModel.kt`:
  `readerSheetEntryFor` maps the phase-2 page numbers (`READER_SETTINGS_UPSCALING_TAB` → Enhance,
  `READER_SETTINGS_UPSCALE_PROGRESS_TAB` → `UpscaleProgressSheet`), `ReaderSheetWriter` writes
  "This series" through the reader and "All series" to `defaultReadingMode` /
  `defaultOrientationType`, `ReadingModeChoice` maps type/direction/gap to the five stored modes,
  and `readerSheetHeightDp` is the height rule (60 %, full height under 480 dp). The sheet is an
  `AdaptiveSheet` with swipe-dismiss off and its own handle (tap or drag closes it). Since batch J
  every `AdaptiveSheet` is a bottom sheet on tablets too (the app wrapper always takes the phone
  layout: anchored to the bottom, centred, 460 dp wide at most, scrim and 350 ms slide), as in
  the mockups; the centred dialog of the shared component is no longer used. The sheet's dialog
  window is edge to edge (`decorFitsSystemWindows = false`): the sheet reaches the bottom edge,
  rounded on top only, pads the navigation bar inside itself and is lifted by the keyboard
  (`imePadding`). The Enhance
  tab's mode uses `ConnectedChoiceRow`, the Image enhancement screen's control, so its labels wrap
  instead of being cut. `ReaderSettingsActivity` hosts
  Settings › Reader (or the Image enhancement screen on top of it) over the reader. Since R2.6 the
  Enhance tab has no indicator options of its own (they are in "While you read" on that screen);
  in server mode it shows `UpscaleServerSection` with its own `UpscaleServerForm`, and picking
  "On this device" applies `UpscaleDeviceRules.applyFirstActivationDefaults` like the screen does.
  The cover's link to the screen shows `upscaleSettingsSummary()`; the screen's preload row opens
  the "Loading and cache" subpage. The cover's rows carry an icon and a fixed line per page
  (`ReaderSettingsPage.icon` / `summaryRes`, mockup 18; see [Settings](../settings/en.md)).
- **Fidelity pass (F-11, F-12, F-13).** The screen's status card is `StatusCard` +
  `statusHeadline` in `UpscalingHubScreen.kt` (always shown, DECIDED D-02); it reuses
  `serverTestText` for failure details. The indicator options (`OverlaySettings` in
  `UpscalingPage.kt`) use `ConnectedChoiceRow` for the style and `RadioItem`s for the corner;
  `UpscaleIndicatorPreview.kt` draws the preview at thumbnail scale (text sized in dp so it is a
  picture at any font scale, decorative for TalkBack). It copies the shape of `UpscaleIndicator`'s
  pill and panel rather than calling them: those are private to the reader file; exposing a
  `UpscaleIndicatorContent(state, style, opacity)` there would let the preview share them. The
  first-run sheet (`UpscaleFirstRunSheet.kt`) no longer embeds the server form: **Set up** writes
  the mode (with `applyFirstActivationDefaults` for on-device, as before) and starts
  `ReaderSettingsActivity.newIntent(context, enhancement = true)`. The mode labels are the values
  of `reader_enhancement_*` ("Desactivada / En el dispositivo / En un servidor"), so the reader
  sheet, the cover dialog and the first-run sheet use them too.
- **Merge check.** When upstream adds a reader option to `ReadingModePage`,
  `GeneralSettingsPage` or `ColorFilterPage`, it reaches Settings › Reader by itself (through
  the partition) but not the quick sheet; compare those three pages on every merge.
- **Bottom bar.** `ReaderBarAction` wraps each button of `ReaderBottomBar`;
  `readerBottomBarButtonCount` repeats the bar's conditions to decide labels (≤ 5) or tooltips.
  `ModeSelectionDialog` takes a null `onApply` to hide "Apply"; the reading-mode and rotation
  sheets apply on tap, highlight `effectiveReadingMode` / `effectiveOrientation` (the series'
  value, else what "Default" stands for) and pass `useDefaultEnabled` so the reset stays visible.

### Rotation, sheets over the bars and output limits (L18)

- **Rotation keeps the open sheet.** The open dialog lives in `ReaderViewModel.State.dialog`,
  which survives a rotation; what closed it was `setProgressDialog(false)`: the
  `isLoadingAdjacentChapter` flow emits `false` again on every recreate. It now closes only
  `Dialog.Loading`. Inside `MikoReaderSheet` the tab and the progress view are
  `rememberSaveable`, so the same sheet comes back on the same tab (the progress sheet's own
  tab already was). The last tab of the session is keyed by
  `ReaderSettingsScreenModel.sessionKey` (the reader's state flow), not by the screen model,
  which the activity builds again on each rotation. `initialReaderSheetTab` is the pure rule.
- **Nothing peeks out under a sheet.** Sheets are dialog windows, so they and their scrim are
  already above the bars. But the bar's enhancement status row sat right under the sheet in
  landscape and showed at its sides. While `state.dialog != null`, `LocalReaderSheetOpen` makes
  `UpscaleStatusRow` draw nothing, and the floating indicator and the download notice line hide
  as they do under the menu.
- **Final size 0 = no limit.** The fields accept `LocalUpscaleSizing.FINAL_SIZE_RANGE`
  (0..99999) and say "0 = no limit" under them. With 1..99999, deleting "1600" stored 1 on the
  way and the final "0" was refused, so every page was skipped. Saved values are untouched.
- **Output limit.** Every result is shrunk to `min(GL texture limit, 16383)` (WebP's limit)
  before it is cached or shown. A 900 × 16000 page at 2x ran 6.5 minutes and was kept at
  921 × 16382. The reader decoder and the download enhancer now check
  `LocalUpscaleSizing.isWorthEnhancing` first and skip the page (`SkipReason.TOO_LARGE`, a WARN
  log line, the reader's `.skip` marker) when the limit would leave less than
  `MIN_USEFUL_SCALE` (1.5x). We chose skipping over saving JPEG or PNG in the cache because a
  bigger file would not help. The reader decodes each cached page into one bitmap and makes it a
  hardware bitmap, so the GL texture limit applies whatever the format, and the cache contract
  (one `.webp`-named file per page) stays as it is. Pages that still get
  1.5x or more are enhanced and shrunk as before (`UpscaleEvents.limited`).
- **Covers and the server.** Covers are saved as JPEG after `clampToDisplayLimits` and are far
  below the limit, so they are unchanged. The server path has the same client-side limit:
  `displayableBytes` decodes, shrinks and re-encodes a result larger than the limit, so nothing
  is lost on the phone. But the server has already done the full work. Its scale is decided on
  the server, so the client cannot check it up front.
- **Server pages beyond the output limit (L19).** The client sends no scale, but `/status`
  reports the server's `scale`; `RemoteUpscaler` caches it per `host:port` with the input
  formats. Before a request, `RemoteUpscaleSkip` reads the page size (the decoded bitmap in the
  decoder, the image header via `inJustDecodeBounds` in the page holders, the batch worker and the
  download enhancer) and applies `RemoteUpscaleSizing`, the same 1.5x rule as on the device. A
  page that would end below it is not sent: WARN line "Server enhancement skipped …" and
  `SkipReason.TOO_LARGE` in the progress sheet (downloads: `UpscaleResult.Skipped`). Without a
  known scale only a page larger than the limit itself is skipped. `/status` is asked (at most once
  a minute per server) only for a page whose answer depends on it: longest side between limit / 1.5
  and the limit. URL strategies, where the size is unknown up front, send every page as before.

### Side placement in the reader (side sheets, package C)

- **No reader code decides the side.** `LocalSheetPlacement` is provided inside
  `TachiyomiTheme`, so the reader's forced-dark theme resolves the same setting and the app
  `AdaptiveSheet` picks bottom or `MikoSideSheet`. Reader sheets only say how they use a side.
- **Fill:** `MikoReaderSheet`, `UpscaleProgressSheet` and `ChapterListDialog` pass
  `sideHeight = SheetSideHeight.Fill`. Their bottom-only heights become conditional:
  `MikoReaderSheet` drops `Modifier.height(readerSheetHeightDp)` when `rememberSheetSide().isSide`
  (the modifier is outside the sheet, so it must ask before `AdaptiveSheet` resolves);
  `UpscaleProgressSheet` and `ChapterListDialog` read `LocalSheetSide` inside the sheet and use
  `fillMaxHeight()` instead of the 75 % height or `heightIn(200.dp, 500.dp)`.
  `readerSheetHeightDp` and its tests still describe the bottom placement unchanged.
- **Shared handle.** The reader's private `SheetHandle` is gone; the quick sheet uses
  `MikoSheetHandle(closeLabel = reader_sheet_close)`, which draws the pill at the bottom and a
  close button on a side. TalkBack still reads "Close reader options".
- **Display tab.** The rule is unchanged: `LaunchedEffect(tab)` sets the dialog window's dim to 0
  and hides the menus on Display, and back to 0.5 with the menus shown elsewhere. The side sheet
  uses that same window dim as its scrim, so the rule needs no side-specific branch; a scrim tap
  still closes the sheet with the dim at 0. On close, `dismiss` shows the menus again, as before.
- **Immersive mode.** A Fill side sheet pads the system bars from its own dialog window's
  insets. With **Fullscreen** on, switching to Display and back toggles the system bars; if the
  sheet pads the visible-only status bar inset, its header moves by the status bar's height.
  `MikoSideSheet` should pad the top with `statusBarsIgnoringVisibility` for Fill so the header
  stays put; check on a device (validation checklist, "Reader, immersive").
- **Rotation.** The side is resolved from the live window, so rotating a phone on Automatic moves
  the open quick sheet between the bottom and the right. Its tab and the progress view are
  `rememberSaveable`, and the dim rule runs again for the current tab.
- **Short sheets, no edits.** `ReadingModeSelectDialog`, `OrientationSelectDialog`,
  `ReaderPageActionsDialog` and `UpscaleFirstRunSheet` set no height of their own (the first-run
  sheet scrolls inside whatever height it gets), so they move as Wrap sheets through the wrapper.
  The page actions' three buttons share the 400 dp (355 dp on a phone) width as they shared
  460 dp.
- **Bars.** Sheets are dialog windows above the reader's bars, and `LocalReaderSheetOpen` still
  hides the enhancement status row. A side sheet on the same side as the vertical chapter
  navigator covers it while open, which is fine for a modal sheet.

## Design fidelity, batch A (reader chrome and enhancement progress)

- **First activation (F-01).** See "Shown once" above: `UpscaleDeviceRules.shouldShowFirstRun(lastModeIsSet, currentMode)`.
- **Quick sheet** (F-02, F-17): `ReaderSheetEnhanceTab.kt` holds the Enhance tab; the Reading tab
  in `MikoReaderSheet.kt` uses `SheetSectionHeading`, `DefaultModeLine` and switch rows. The sheet
  keeps one height on every tab.
- **Enhancement progress** (F-03, F-09, F-10): `UpscaleProgressSheet.kt`; the pure row rules
  (state, day grouping, summary) are in `UpscaleHistoryRows.kt` (`UpscaleHistoryRowsTest`). A
  paused indicator ("Tap to resume") resumes on tap (`resumeUpscaleUserPause`).
- **Page number** (F-05): `ReaderPageIndicator` is a 24 dp pill, `inverseSurface` at 80 % with
  `inverseOnSurface` text.
- **Tap-zone overlay** (F-06): `ReaderNavigationOverlayView` consumes the whole gesture that
  starts while it shows (it only fades out; no menu, no page turn) and draws "Tap the centre to
  see the menu." near the bottom.
- **Notices** (F-08, F-14): `ReaderNotices` / `ReaderNoticeHost` show the reader's snackbars
  above the bottom bar (above the navigation bar when the menu is hidden), 560 dp wide at most:
  "Page saved in Moments" with **Add note** (opens `PageBookmarkNoteDialog`, saved through
  `TogglePageBookmark.updateNote(chapterId, pageIndex, note)`), "Image enhancement on/off", "Crop
  borders on/off", "Webtoon-style reading", reading mode and rotation changes, bookmark kind,
  picture saved and cover results. Load errors and E-Hentai tools still use toasts.
- **Enhance button** (F-15): `ReaderBottomButton.ImageEnhancement` ("ie") is listed in Settings ›
  Reader › Controls › Bottom buttons. Its visibility is the new preference
  `miko_reader_bar_enhance_button` (default shown), combined with the inherited
  `reader_bottom_buttons` set by `ReaderBottomButtonsPreference` (same key), so no saved set is
  rewritten and everyone keeps the button. On: filled image icon; off: outlined (not dimmed).
- **Indicator preview**: `UpscaleIndicatorContent(state, style, opacityPct)` draws the indicator's
  look alone, for the Image enhancement screen's preview.

### Tablet check fixes (batch F)

- **Server mode without an address waits.** `UpscaleDeviceRules.remoteWaitsForSetup` keeps the
  reader's queue and page holders from enhancing while the mode is "Server" and the address is
  empty, so the first-run "Set up" no longer queues pages that only fail. The first-run sheet comes
  with "On a server" selected (mockup 14), and "Set up" opens Image enhancement alone, so Back
  returns to the page.
- **Offline recovers.** While the store says "Offline" it asks `/status` every 15 s and goes
  back to Ok when the server answers (`UpscaleProgressStore.onServerRecovered`, which also queues
  the reader's chapter again).
- **History** shows one row per chapter a day, its newest session (`groupHistoryByDay`).
- **Page number** sits clear of the navigation bar even while the bar is hidden
  (`pageIndicatorInsets`), on the compact indicator's line; snackbars sit above it. The tap-zone
  hint is drawn just below the middle of the screen, where no bar covers it.
- **Vertical slider:** "Show vertical seekbar in landscape" now applies to the paged readers too.
- **Words:** the quick sheet says "Rotation", "Default" (rotation) and "Default" (tap zones) instead
  of the upstream "Original"; Settings says "Reader" (`settings_reader_title`), with "Default
  reading mode" as the cover's first row.

### Tablet review fixes (batch G)

- The quick sheet gets the standard `bodyLarge` back (the reader overlay maps it to `bodySmall`
  for KMK captions), so labels are larger than values again; tabs show icon and label side by side
  (`LeadingIconTab`); on a landscape tablet the sheet takes 85 % of the height.
- Pantalla uses switches and the mockup's labels ("Custom brightness", "Color filter") through its
  own rows (`DisplayFilterRows`); the upstream `ColorFilterPage` is untouched.
- The status row is a full-width band with the state glyph and two lines (mockup 07); the page pill
  is dark (`scrim` at 72 %) and shares the indicator's line.
- Image enhancement: address and port side by side with one helper line, the result row in a
  success or error container, "Test again" after a failure, and the status card says "Last
  attempt: just now" instead of repeating the cause. Numbers use the app's language
  (`formatDecimal`, `formatFileSize`); "about 1 min left" drops "0 s"; the History summary and the
  hub count the rows the list shows (`visibleHistoryRows`).

### Batch K (visual audit 2)

- The reader's chrome (bars, sheets, indicator, strip) is always the dark variant of the current
  theme, keeping the cover's hue: `TachiyomiTheme(forceDark = true)` from `ReaderActivity`.
- The quick sheet is 60 % of the whole window (`LocalWindowInfo`, not `screenHeightDp`), also in
  landscape on a tablet; a compact window still gets all of it.
- "Add to…", "Move…", "Turn on image enhancement" and "Enhancement progress" carry the same drag
  handle as the quick sheet (`MikoSheetHandle`). The progress tabs sit on the sheet's surface
  (primary when selected, `onSurfaceVariant` otherwise); the error chip is tonal error and the
  legend uses dots and a dash.
- Every single choice drawn as a segmented control (`ConnectedChoiceRow`) is the joined M3
  `SegmentedButton`; it stacks only when a label cannot fit.
- Indicator copy: "Waiting for the server" when queued on a server, "2 pages were not enhanced ·
  Server error · Retry", "… isn't responding · Check", an amber pause circle, a filled error
  mark, titles in `onSurface` and a "! 2" badge; the detailed panel is up to 300 dp wide.
- The server test's problem card has a bold first sentence over the rest
  (`splitResultSentence`); the address and port values are 16 sp.
- History rows: a chapter with every page handled is "done" even while its session is open, and
  failures caused by an unreachable server read "No connection to the server".
- Batch K, rest: the Reading tab's "Use the default" is an inline link (primary, dimmed once in
  use), the Display sliders are compact rows (label and value over the slider, about 58 dp,
  `SheetSliderRow`), and the detailed indicator starts its line with the chapter while enhancing
  without failures ("Cap. 333 · …", `shortChapterNumber`, `detailedLine`). Image enhancement: the
  model carries its scale ("Real-ESRGAN Anime ×2", `ServerTestRules.modelName`), the server mode
  has no mode helper line, the sending questions share one helper, "Pages ahead" heads "While you
  read", and a finished chapter reads "Chapter enhanced · 19 of 19 pages" instead of "Enhancing".

### Batch L (audit round 2)

- `TachiyomiTheme` keeps its upstream signatures; `forceDark` lives in separate MIKO overloads, so
  code compiled against the old ones still links. The reader sets light system-bar icons
  (`SystemBarStyle.dark`), its chrome being always dark.
- Error and offline indicators are outlined in `error`; the status row's title stays `onSurface`
  and the offline row adds "· Check". An active "Enhance" button sits on a tonal pill.
- Progress sheet: the error chip is filled only above 0; no "⋮" (re-enhance lives in the Enhance
  tab). Server form: filled result marks, bold success line, no "Details" toggle.
- `ConnectedChoiceRow` tries `labelLarge`, `labelMedium`, `labelSmall` (8 dp padding) before
  stacking, so "Mode" stays one joined row in a 400 dp pane.
- "Use the default" is a link inside the line's text; the Reading tab icon is an outlined book;
  Settings › Reader's default-mode row is a hub row.

### Batch N

Reader notices are dark cards in the reader's scheme (`surfaceContainerHighest`), not the light
inverse snackbar. `ConnectedChoiceRow` keeps up to three options as one joined row even at font
1.3 (the check's room is given back to unselected labels, then the smallest type).

### Selectable cards

With **Option style › Cards** (Settings › Appearance), the reading mode and rotation sheets show
each choice as a card with its icon above its name, and the indicator corner on Image enhancement
is a 2 × 2 grid of cards laid out like the screen (top corners above), next to the indicator
preview (`IndicatorCornerCards.kt`, `IndicatorCornerRows`). The reader's list dialogs (`RadioItem`)
become cards too. Cards use the reader's dark scheme, like the rest of its chrome. Classic keeps
the toggle buttons and radio rows.
