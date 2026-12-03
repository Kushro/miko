# Library organization

**English** · [Español](./es.md) · [Documentation](../../README.md)

Use categories, local tags and ratings to organize manga independently of source metadata.

## Categories and independent settings

Tap the category title to select another visible category. The picker respects category
visibility and the current grouping; it does not expose hidden categories.
Use the **Special** tab in library settings to give a category its own filters, sorting,
display, columns and grouping. Categories without a stored override use global settings.

`CategoryLibrarySettingsResolver` resolves and snapshots these settings. Overrides live
in `category_library_settings` (migration `51.sqm`) as `CategoryLibrarySettings` JSON.
Unknown JSON keys are ignored and defaults support older backups. `BackupCategory`
field `1000` carries the override. Deleting a category removes its settings.
Some inherited controls, including badges and included/excluded category filters,
remain global. Library title counts can still reflect the global filter.

## Tags and ratings

- Add local tags from manga details or copy a source genre into your tags. Removing a
  local tag never edits source metadata. Suggestions exclude tags already assigned.
- Search by tag text or `namespace:tag`. Use **My tags** to include or exclude tags
  and group entries by local tags. Untagged entries have their own group.
- Set a local rating from 1 to 5 or clear it. Filter rated/unrated manga, sort by
  local rating or group by score. Site ratings and tracker ratings are separate values.

`manga_tags` and `manga_ratings` are introduced in `49.sqm`. Tag uniqueness is
case-insensitive per manga; `rename` uses `UPDATE OR REPLACE` to handle collisions.
The display value is `namespace:name` when a namespace exists. An unrated manga has
no rating row, not a stored zero. Backup fields on `BackupManga` are `1000` for local
tags and `1001` for local rating; the backup uses zero to represent no rating.
Repositories and interactors live under `domain/.../manga/` and `data/.../manga/`.

## Similar-title grouping

Select **Similar titles** as a grouping layer and adjust the threshold from 50–100%
(default 60%). This layer cannot accompany genre or exact duplicate-title grouping.
The global preference is `library_title_similarity_threshold`; category overrides use
`CategoryLibrarySettings.titleSimilarityThreshold`.

`RuijiTitleClusterer` lowercases with `Locale.ROOT`, retains Unicode letters/digits
and computes Sørensen–Dice similarity over character-bigram multisets. Empty titles
never match; identical nonempty titles score 1. Union-find single-linkage connects
matching pairs, so two titles can share a group through intermediate titles.

`LibraryGroupingEngine.ruijiTitleBuckets` clusters distinct normalized titles before
per-item grouping and caches assignments in a 64-entry LRU. The shortest title is
the representative, with a deterministic tie-break. Natural order puts larger groups
first and singletons in “No similar titles”. A changed representative can reset a
group's collapsed state. Floating-point precision can affect exact threshold boundaries.

## Action journal and undo

Adding titles to the library, removing them and changing their categories show a
snackbar that names the count and the destination ("15 added to Reading",
"12 added to Reading; 3 were already there", "10 moved to Action") with **Undo**.
It appears on the library, catalog, global search, source feed and manga details.
A new action replaces the visible snackbar. Bulk **Add** no longer recategorises titles
that are already in your library: it skips them and says so.

**Writes.** `LibraryMutations` (`domain/.../journal/interactor/`) runs one transaction per
action, whatever the number of titles: it reads the "before" state with `IN (…)` queries
inside the transaction (never from the in-memory library list), writes favorite,
`date_added`, chapter flags and categories, and inserts the journal entry with one item
per title. A failure anywhere rolls back the whole batch. Every add path (catalog, bulk,
details) applies the same default chapter flags. `LibraryActions` (app) then binds
enhanced trackers and runs the optional "fetch metadata/chapters on add" after the
commit, on an app-wide scope, at most two titles at a time per source, so the library
badge never waits for the network. The port is `LibraryMutationRepository`,
implemented with SQLDelight in `data/.../journal/LibraryMutationRepositoryImpl.kt`.

**Journal.** `action_journal` and `action_journal_item` (`action_journal.sq`, migration
`55.sqm`; the number is reassigned when the branch merges) store one header per action and
`before_json` / `after_json` snapshots (`MangaSnapshot`: favorite, date added, categories as
`(id, name)`, chapter flags) per title. A title is identified by `(source, url)`: `manga_id`
is only a hint, because SQLite reuses ids. The system category 0 is never stored or restored;
"no categories" is an empty list. The journal keeps 100 entries or 14 days, whichever is
smaller (`ActionJournalConfig`), pruned in its own transaction after each action. It is not
part of backups.

**Undo.** `ActionJournal.revert` restores each title's exact previous favorite, date added,
chapter flags and categories, only when the title still matches the entry's `after` snapshot
and every previous category still exists with the same id and name. Titles changed since are
left alone and reported ("8 of 10 undone; 2 changed since"). An undo is itself an entry
(`REVERT`) and can be undone. Removed custom covers and deleted downloads do not come back;
such entries end as partially reverted. `BackupRestorer.restore` calls
`invalidateBefore` once, in a `finally`, so after a backup restore or a sync every older
entry becomes "can't undo". `subscribeRecent`, `items` and `revert` are what the Activity
screen (R1.3) will list. Marking chapters read in Updates and History is not journaled yet.

## Verification

Algorithm tests cover Unicode, similarity, empty inputs, transitive matches and
determinism. Category tests cover serialization and global/override resolution.
Run the category-settings SQL check from the repository root:

```bash
python3 scripts/checks/category-settings.py data/src/main/sqldelight/tachiyomi/migrations/51.sqm data/src/main/sqldelight/tachiyomi/data/category_library_settings.sq
```

Journal tests (`domain/src/test/.../journal/`) cover a round trip per action kind, a failure
in the middle of a batch, the "before" read inside the transaction, category 0, reused ids,
conflicts and retention. Run the journal SQL check from the repository root:

```bash
python3 scripts/checks/action-journal.py data/src/main/sqldelight/tachiyomi/migrations/55.sqm data/src/main/sqldelight/tachiyomi/data/action_journal.sq
```
