# Migration

**English** · [Español](./es.md) · [Documentation](../../README.md)

Migration moves a title from one source to another and copies what you choose:
read chapters, categories, tracking and the rest of the options.

## Migrate a title

1. Open **Migrate** from a title, or select several titles in the library.
2. Pick the target sources. The picker starts with the sources you saved last time.
   The first time, it starts with the active source preset, or with your pinned
   sources, or with none. It never preselects every source. **Deselect all** clears
   the selection, and the bar shows how many sources are chosen.
3. In the options sheet, **What gets copied** lists the data chips. **After migrating**
   holds the switch that deletes the current title's downloads. It is off by default
   because those downloads may be the only copy left when the old source is gone.
4. In the migration list, use the back arrow or the system back gesture to leave. You
   are asked "Stop migrating?" only while a search is running or a match is waiting to
   be migrated.
5. **Search manually** opens a search headed "Choose the target title", naming the
   title you are replacing. **Retry failed (N)** queries the failed sources again.

**Use smart search** (single titles only) picks the best match on its own. When it is
off, you choose from every result.

## Technical reference

- `isInitiallySelectedForMigration` (`MigrationSourceDefaults.kt`) decides the first
  selection. A non-empty `migration_sources` always wins. The active preset comes from
  `active_source_preset` and `sources_tab_source_categories`.
- `hasPendingMigrationWork` (`MigrationExitRule.kt`) decides whether leaving the list
  asks for confirmation (`SearchResult.Searching` or `Success` present).
- The default of `migration_flags` excludes `REMOVE_DOWNLOAD`. It only affects people
  who never changed the options.
- Changes in `mihon/feature/migration/**` are `// MIKO` islands on Mihon code.
- Tests: `app/src/test/java/mihon/feature/migration/`.

## Limitations

Variants of the same site ("MangaDex" in five languages) share one row in the picker, with a "+4"
selector that swaps the row's language (F-25, batch E); a language already selected keeps its own
row, and "Select all" selects the languages shown.
