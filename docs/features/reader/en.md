# Reading and image enhancement

**English** · [Español](./es.md) · [Documentation](../../README.md)

Miko provides configurable viewers, reading directions, double pages and autoscroll.
Use reader settings to select image enhancement locally or through a companion server.
The Upscaling Hub manages models, progress and enhanced chapters. Slider markers show
download and enhancement progress. Scanlator priorities choose one version of each
chapter while retaining reading progress for hidden duplicates.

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
attention and the cause of each failure. In **Reader settings › Enhancement › Progress indicator**, choose **Compact**
(a pill), **Detailed** (two lines and a bar, kept above the page number) or **Off**, plus its
corner and opacity. The indicator hides while the reader menu is open. Screen readers hear the
full state when the indicator is focused, and a short announcement only when the state changes.

After an update, the old overlay choice is mapped once: the detailed panel becomes
**Detailed**; the bar, counter, ring and "Off" become **Compact**. To turn it off again, pick
**Off** on that Enhancement tab.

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

- **In progress**: the chapter's title, its status line and a bar; **Retry N failed** when pages
  failed; **Enhance chapter again**, which asks first and says how many pages it will redo; the
  strip at full width with a tick every 10 pages; and the chips **Enhanced**, **Queued**,
  **Error** and **Skipped**, which are the strip's legend and filter the list below (they wrap onto a second line at large font sizes). By default
  the list shows only pages that need attention (failed or skipped), each with its cause and
  **Retry**. A page the device's texture limit shrank says "Effective scale 1.02×, limited by
  the device".
- **History**: recent chapters, newest first: "18 of 18 · 1 min 12 s · On a server · date",
  with **At download** or the failed count when they apply. Tap a row for the model or server
  used, skipped pages and the last error.

The same two tabs open full screen from **Settings › Reader › Image enhancement panel › View history**, where
"In progress" lists every active job. The statistics on that screen are totals of the history
(last 30 days, up to 100 chapters), so they always agree with it. The reader settings no longer
have a fifth "Chapter progress" tab.

## Enhance a cover

1. Add the manga to your library and open its full-screen cover.
2. Choose **Enhance** and select the on-device or remote engine.
3. Wait for completion or cancel explicitly. The result becomes the custom cover.

The remote option stays disabled until a configured server reports it is ready.
On-device models ship in the APK and use the reader's model, scale, noise and
performance settings. Native progress is shown when available; otherwise a spinner
indicates work. There is no separate per-cover model selector, preview or undo.
Use the cover's edit/delete action to restore the original.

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
- **Sheet.** `UpscaleProgressSheet.kt` replaces `UpscalingProgressPage`. `ReaderSettingsDialog`
  shows it (an `AdaptiveSheet`, 75 % of the screen height, full height under 480 dp) when opened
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
- **Known limits.** `bytes_sent`/`bytes_received` stay 0 until the remote path reports real
  traffic per chapter. There is no user Pause action yet: the queue honors
  `ChapterUpscaleProgress.paused` only for the protection pause (R2.8). The vertical slider shows
  the strip but not the status row.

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

