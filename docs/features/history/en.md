# Reading history

**English** · [Español](./es.md) · [Documentation](../../README.md)

Use the History filter sheet to follow the current library category, hide read
entries and choose sorting by last read, title, source, chapter or reading time.
The source-visibility dialog hides selected sources and supports named presets.

## Follow a library category

Enable **Follow the library category** in the filter sheet. A category chip shows
the active restriction; tap it to disable the scope. Category scope excludes entries
outside the library. Default means library entries with no assigned category.

Ungrouped mode, no selected category or a deleted category disables the scope rather
than producing an unexplained empty list. The scope combines with search and other
history filters. `scopeToLibraryCategory()` is backed up; `active_category_id` is
device-local app state and uses `-1` for no active category.

## Delete history

The overflow deletion dialog offers **Everything** or **Only the shown entries**.
Everything deletes all history rows. The scoped option soft-deletes history for
the distinct manga IDs currently shown, respecting filters and search. It affects
those manga, not just one displayed chapter. A category scope preselects the scoped
option. The existing clear-history toolbar action still enters selection mode.

## Rows, statistics and the updates badge (R4.4)

- A row reads "Ch. 334 · 22:36" (`MKMR.history_chapter_time`; Spanish showed "Caps. 334-22:36"),
  and the unread dot is read as "Not finished". The filter sheet says "Unfinished titles" and
  "Unfinished chapter" in Spanish too, and "Not in library" (`MKMR.history_filter_outside_library`)
  instead of the English-only "Non-library entries". An empty list uses the shared empty state (R4.2).
- **Statistics.** "Started" counts a title once any chapter was opened (`StatsCounts.isStarted`:
  a chapter read or a history entry), not only once one was marked read. The Titles card shows
  "With downloads" (titles with at least one downloaded chapter) where it showed the local-source
  count, which now appears on its own row only when there are local titles. Each card ends with a
  line that says what its numbers count; "Downloaded" counts every chapter on the device, also of
  titles outside the library.
- **Updates badge.** A title's first sync (it had no chapters before the run) no longer adds its
  whole back catalogue to the "new chapters" badge (`countsAsNewChapters` in `LibraryUpdateJob`).
  The Updates list itself is unchanged.
- **Badge = "Today" (F-31).** The badge no longer shows the running total the update job keeps
  (`library_unseen_updates_count`, still written). `UpdatesBadgeCounter` runs the list's own query
  and filters and counts the "Today" rows fetched after the last visit to Updates
  (`miko_updates_last_seen_at`, set when the tab opens and closes). Before the first visit of the
  day the badge and "Today" show the same number; earlier days never count.

## Tablets (L19)

On a landscape tablet the rows stop at 840 dp, centred (`ReadableFastScrollLazyColumn`, which
adds `readableSideGutter` to the list's content padding). The list itself keeps the whole width,
so scrolling, the fast-scroll thumb at the screen edge and the selection bar work as before.
The Browse tabs Sources (list view), Extensions and Migrate do the same, with their search box
and the Migrate header at the same width; see the sources notes.

## Technical reference and limits

`LibraryScreenModel.updateActiveCategoryIndex` publishes the category ID.
`HistoryScreenModel` validates it through the category subscription and passes a
nullable category to `GetHistory` and the repository query in `historyView.sq`.
This is query filtering, not an additional history table. Ordering logic is in
`HistorySorting.kt`; settings are in `HistoryPreferences`.

Source visibility uses `pref_history_hidden_sources`; Moments has its own selection.
Named visibility presets are shared through `miko_source_hide_presets`. The UI does
not provide a source/read-status tab pager. Check category changes, stale IDs,
filter combinations and deletion scope on a device before changing these flows.
