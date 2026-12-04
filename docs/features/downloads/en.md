# Download controls

**English** · [Español](./es.md) · [Documentation](../../README.md)

Configure download restrictions in Settings → Downloads. Miko retains Wi-Fi-only
downloads, download ahead, deletion after reading and a persistent manually ordered queue.

## Charging and schedule

Enable charging-only downloads or an off-peak window. These restrict automatic
starts and resumptions. **Start now** bypasses these two restrictions for that start;
it never bypasses Wi-Fi-only downloads. A manual pause schedules no automatic resume.

Windows use local minutes since midnight: start inclusive, end exclusive. An end
before the start crosses midnight; equal times allow the whole day. A chapter
started inside the window can finish after it closes. `DownloadJob` schedules
resumption with a charging constraint or a delay. `DownloadRestrictions` holds the
pure scheduling rules.

## Speed and storage

- Speed is a global limit picked from a list: No limit, 256 or 512 KB/s, 1, 2, 4 or 8 MB/s
  (stored in KiB/s, 0 = no limit). The row shows the chosen value only. `DownloadThrottle` uses
  one process-wide token bucket with a one-second burst, shared by concurrent downloads.
  Preference changes apply live. Throttling wraps image-body copying in 8 KiB chunks,
  not the shared OkHttp client, so reader requests are unaffected.
- Storage quota: the dialog says what happens when it is reached, shows what downloads use
  now and offers No quota, 1, 2, 5, 10, 20, 50 and 100 GB. A size below the current use is
  shown but cannot be picked. A quota typed before the presets existed keeps its own row, so
  nobody loses it. It is stored in MiB (`download_storage_quota_mb`, 1 GB = 1024 MiB, 0 = no
  quota; `DownloadLimitChoices`, tested by `DownloadLimitChoicesTest`). Usage includes chapter directories and
  CBZ archives. `DownloadCache` memoizes sizes and invalidates them on mutations.
- `DownloadQuotaEnforcer` selects oldest downloads first, using file modification
  time or chapter fetch time, with chapter ID as tie-break. It deletes only enough
  to meet the quota through `DownloadManager.deleteChapters()`.
- Bookmarked chapters, excluded categories, local sources and queued/downloading
  chapters are protected. If the quota cannot be met, downloading stops.

Enforcement runs before a chapter starts and after completion with a five-second
debounce. Deletion is asynchronous; the enforcer waits a bounded period for the
index. Changing the quota alone does not purge files. The settings usage card is
not live download progress.

## Download unread library chapters

Open the download queue overflow menu, choose the unread-library download action
and confirm the number of series. Miko queues unread chapters not yet downloaded,
including existing merged-source handling.

## Enhancing images while downloading

With an enhancement mode on and **Only upscale when downloading** enabled, each page is
enhanced inside the download, so the chapter reads enhanced offline. That work is now visible:

- **Download queue.** The row of such a download names its phase: "Downloading 9 of 16 pages"
  while pages arrive, then "Enhancing 4 of 16 pages" (with "· 2 failed" once a page fails), on the
  same bar. Every count here, in the reader and in the hub is in the source's pages: a tall page
  that **Split tall images** cut into parts counts once, and is enhanced only when every part is.
  Downloads without enhancement say "Downloading 9 of 16 pages" too (R4.4).
- **Chapter list.** A chapter whose every page was enhanced (or left as it was because it was too
  large) shows a ✦ mark next to the downloaded check, named "Enhanced when downloaded".
- **Reader.** With this mode the reader does no live enhancement, so its indicator stays hidden.
  Instead, for a few seconds after a chapter opens, one line says why its pages are original:
  downloaded with enhancement off, *n* of *m* pages that failed (with the cause, e.g. the server
  could not be reached), or read from the source (only downloads are enhanced). For a download,
  the **Enhance now** button (only the button: a tap on the text does nothing) enhances the files
  that are not enhanced yet, in place, and shows "Enhancing 4 of 16 pages" until it ends; open the
  chapter again to see the result. On a chapter that was partly enhanced, the pages and parts
  already enhanced are left as they are: before, a second pass upscaled them again (4× instead of
  2×, a CBZ two and a half times as big). The line sits at the top
  centre, or at the bottom centre above the page number when the indicator is in a top corner, so
  it never covers the page number or the indicator. It is hidden when the indicator is set to off.
- **History.** The enhancement history lists these runs with the "When downloading" label.
- **Upscaling hub.** The progress card lists each chapter being enhanced on disk ("When
  downloading · Ch. 12: Enhancing 4 of 16"), so the hub no longer says "Idle" during that work.

A chapter with any failed page is no longer marked as enhanced on disk, so turning live
enhancement back on later still enhances its pages. The mark and the ✦ badge need every image file
of the chapter enhanced, or left as it was because it was larger than the size limit. Before, only
the first part of a split page was enhanced (with **Split tall images**, 24 of 41 files of a test
chapter stayed original) while the chapter got the badge. Chapters downloaded before this version keep
their marker and show no badge. Deleting a download also forgets how its enhancement went, so a
later download of the chapter starts clean.

## The queue screen (R4.4)

- **Every row says its state** (`downloadRowStatus`, `DownloadQueueRules.kt`): "Waiting" for a
  queued chapter, "Downloading 9 of 16 pages", "Paused · 3 of 16 pages" while the queue is stopped,
  "Failed". The enhancement phases of R2.5 still take precedence on an enhanced download.
- **Paused banner.** While the queue is stopped, "Downloads paused" with **Resume** sits under the
  top bar (the FAB says Resume too).
- **Undo.** Cancelling a chapter, a series or the whole queue shows "Download cancelled · Undo"
  (plural for several). Undo puts the downloads back in their old places (`restoreQueueOrder`):
  downloads that finished meanwhile stay out, chapters queued since then stay at the end, and the
  queue restarts if it was running. Partial pages stay on disk, so a restored chapter resumes.
- **One "move to top".** The series moves read "Move whole series to top / bottom" (the Spanish
  "Mover al primer puesto" looked like a second "Mover al principio").
- **FAB clearance.** The list ends 88 dp lower, so the FAB never covers the last row's icons.
- **Empty queue.** The shared empty state (R4.2) with **Download all unread chapters in library**.

- **Completed today (F-29).** Chapters the downloader finishes leave the queue as before, but a
  folded "Completed today (n)" section above it keeps them (`CompletedDownloads`, fed by one line
  in `Downloader`; pure rules in `recordCompletedDownload` / `completedToday`). Each row reads
  "Chapter · Completed · 22:41" under the title and opens the title. The record lives in memory
  for the app's process, starts again each day and keeps at most 300 chapters; it also shows on
  the empty queue.

## Technical reference

Preferences live in `DownloadPreferences` and travel in preference backups.
Implementation is in `app/.../data/download/`, with pure selection logic in
`PurgeCandidate.kt`. `DownloadRestrictionsTest` and `DownloadQuotaPolicyTest` cover
schedule boundaries and purge protections. Queue order remains the priority;
there is no additional priority field or separate scheduler.

Download-time enhancement (R2.5): `Downloader` calls `DownloadUpscaleProgress.onDownloadStarted`
once the page list is known; it opens a progress-store entry with `UpscaleOrigin.DOWNLOAD` and
watches `Download.statusFlow` to close it. `DownloadEnhancer.enhancePage(…, files, chapterId)` enhances every image file of a page
(`DownloadUpscaleRules.pageFiles`: the page's file, or all its `__NNN` parts after the split) and
reports one `UpscaleResult` for the page (`pageResult`: failed if any part failed, which also stops
the remaining parts; skipped if a part was too large; done only when every part is; the remote
cause comes from `captureUpscaleFailure`). The store never
rescans the reader cache for, never evicts from the reader, and never resets on settings, cache or
queue events a download entry. When the download ends, `DownloadEnhancementLedger` keeps a
`DownloadEnhancementRecord` (app-state preference, not backed up, last 2,000 chapters); the badge
and the reader notice read it. It is separate from `upscale_history` (R2.4), which is pruned to
100 rows / 30 days; that history still gets a row with origin DOWNLOAD ("When downloading")
because `UpscaleHistoryRecorder` follows every store entry. A download without enhancement drops the chapter's record,
and so does deleting the download (`DownloadManager.deleteChapters` and the read-chapter cleanup).

Each file enhanced on disk is added to `.miko_enhanced_files` (`DownloadEnhancer.ENHANCED_FILES`)
in the chapter folder, one name per line, as soon as it is rewritten; it travels inside the CBZ and
`isDownloadSuccessful` does not count it (nor the marker) as a page. `enhancePage(…,
alreadyEnhanced, chapterDir)` reports a file on that list as done (`cacheHit`) without touching
it, so neither a resumed download nor "Enhance now" upscales a file twice.
`DownloadUpscaleRules.alreadyEnhanced` decides what is enhanced already: the marker means every
file; else the list; else no record, or a record with nothing done, means none; a record enhanced
in full means every file; and a partial record from before the list existed falls back to width
(`enhancedByWidth`: a file at least 1.5× as wide as the narrowest one, or unreadable, counts as
enhanced, so a doubtful file is left as it is). A list built that way is written for the next
pass.
`DownloadReenhancer` is "Enhance now": a folder is enhanced in place; a CBZ is unpacked into the
app cache and repacked as `<name>_tmp` before replacing the original. It groups the files into
pages with `groupByPage`, so it counts the same pages as the download (it used to count files: 16
pages at download, "0 of 40" after). `readEnhancedConfigHash`
now reads the marker inside a CBZ. Pure rules (phase, record, marker, notice) are in
`DownloadUpscaleRules` and tested by `DownloadUpscaleRulesTest`.

### Batch K (visual audit 2)

A queue row has the title on its first line and the chapter with its state on the second,
"Cap. 329 · Enhancing 4 of 16" (`downloadRowSubtitle`); the right-aligned status view of
`download_item.xml` is gone and the counts no longer say "pages".
