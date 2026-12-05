# Sources

**English** · [Español](./es.md) · [Documentation](../../README.md)

Miko reads from installed extensions and built-in Kotatsu parsers. Availability and
features depend on each website; a listed source does not guarantee that its site works.

## Choose and organize sources

1. In **Settings → Explore and sources → Sources and extensions**, choose extensions, built-in parsers or both.
2. Open the Sources tab. Use its display settings to group, sort or switch between list and grid.
3. Long-press a source to configure it, add it to a source group ("Add to group…") or open its information dialog.
4. Use the group menu to activate a source group. Clear it to restore all sources.

A preset filters Sources and global search, not the library or downloads. In global
search, **Pinned** and **All** still respect the active preset. Selecting a specific
preset chip overrides that restriction. Renaming or deleting a preset updates the
saved selection; a stale search preset falls back to All.

### Global search scope

Until you pick a chip, global search covers the active preset, or your pinned sources
when no preset is active. It searches every source only when you have neither, or when
you tap **All**. The chip you tap is remembered; a choice saved by an earlier version
is kept as it is. Changing chip during a search changes the list at once: sources that
leave it stop being queried, sources that stay keep their results and only new ones
are queried. **Retry failed (N)** queries again only the sources that failed; it is the
first chip of the row, so it shows without scrolling. Errors use the same plain wording as
the rest of the app, and the keyboard closes when you submit.

### Order, folding and adult sources

The Sources tab lists **Pinned** first, then **Last used**, then presets, then the
rest. In the default grouping by kind, the built-in section starts folded with its
count; tap its header to unfold it. The app remembers which groups you fold.

Built-in parsers marked 18+ are hidden from the Sources tab, global search, the
feed's add-source dialog, the migration source picker and the sources filter. A source
you pinned, added to a preset or saved as a migration target stays visible. To show
the rest, turn on **Settings → Explore and sources → Adult content → Show built-in adult sources**. The Sources
tab's "Only 18+ sources" check (NSFW only, in the toolbar menu) also shows them while it is on. Turning off **Show in
sources and extensions lists** hides them too. Adult extensions are not affected by
the new switch: you installed them yourself.

Installing an extension that ships several languages (MangaDex, for example) keeps
only your enabled languages switched on (by default "all", English and the device
language). Updates do not change these switches.

### Long-press in catalogs

In a source catalog, its feed and global search, long-press a title to start a selection; a
second long-press takes the range, and the bottom bar offers "Add to ‹Reading›", "Category…"
and, for saved titles, "Remove from library" (see the library feature page). **Settings →
Explore and sources → Sources and extensions → Long-press in catalogs** switches it back to **Quick add**, which adds or removes the
title at once with the Undo snackbar; a "Select" entry in the toolbar menu then starts a
selection (with "Select" the toolbar has no selection icon at all). Fresh installs start on **Select**. An upgrade keeps **Quick add** when the setting was
never chosen (`CatalogLongPressLegacyDefaultMigration`, version 4, key `pref_catalog_long_press`).
The same applies to the Feed tab, related titles, recommendations and MangaDex follows. The
first selection shows "Long-press another title to select the whole range. You can switch back
to “Quick add” in Settings." under the count once.

Presets are called **source groups** on screen since phase 4c (proposal §3.11): "Source groups",
"New group", "Add to group…", "Group: …" (`MKMR.source_presets`, `source_preset_*`,
`source_group_add_to`, `source_preset_rename` for the rename dialog title and the edit button, plural `num_source_groups`).
The create and rename dialogs say "A group with this name already exists" (`source_preset_exists`,
through `alreadyExistsError`, which `CategoryRenameDialog` takes too since F-32) and an invalid
name toasts `source_preset_invalid_name`, so "category" no longer appears on the groups screen.
The "New group…" dialog of the Sources long-press menu (`SourcesTab.kt`) passes it too.
The groups screen's button reads "New group" too (`CategoryFloatingActionButton(text = …)`, the
library categories keep "Add"), and the Sources headers count with the plural
`sources_header_count` ("1 source", "2 sources"). The code, the keys and the stored preference
(`active_source_preset`) keep the word "preset". This text calls them presets below. Saved searches: see
[Library › Empty and error states](../library/en.md#one-empty-and-error-state-r42).

## Source kinds and capabilities

| Kind | Meaning |
|---|---|
| `LOCAL` | Files from the local source. |
| `BUILT_IN` | A bundled parser. |
| `BUILT_IN_DEDICATED` | An app-native source or a bundled parser with a matching enhancement. |
| `EXTENSION` | An extension source. |
| `EXTENSION_ENHANCED` | An extension with a delegate or matching enhancement. |
| `NOT_INSTALLED` | A missing source or stub. |

Badges appear in browsing, library covers, search, details and migration. Their colours
follow [Theme and colours](../theme/en.md): no kind uses the brand red or the error colour,
and NOT_INSTALLED carries an amber warning icon. Capabilities
describe supported operations such as search, tags, login, alternative domains and
comments. They are detected from interfaces, metadata and filter definitions, not
by testing the website. Classification prioritizes local/app-native IDs, missing
sources and bundled parsers before installed extensions.

In lists a source shows at most three capability glyphs and "+n" for the rest (F-23,
`SourceFeatureIcons`, `splitInlineFeatures`). The glyphs are one target; in a
source row it is a trailing slot at least 48 × 48 dp, as tall as the row's content, with the
glyphs centred (batch J: an overhang past the row was clipped). It opens the legend
(`SourceFeatureLegendDialog`: every
glyph and its name, the ones the source lacks dimmed and marked "not available"). TalkBack reads
it as one button naming every feature. A tap, not a tooltip: tooltips open on a long-press, and a
long-press on a source row already opens its menu. The list header has it too (§3.2 item 7): an
"Icons" chip at the end of the kind chips opens the same legend with every glyph (batch E); the
row shows whenever feature icons are on, even with a single kind.

## Explore toolbar (F-07)

The Sources tab shows two named actions, **Global search** and **Filter**; "Only 18+ sources"
(a check), "Source groups" (the active group's name when one is on; it opens the group menu in
place) and "Sources display" sit as text in the "⋮" menu (`SourcesOverflowMenu`). Explore's tabs
scroll when a label would not fit whole in an equal share of the width (`MikoScreenTabRow`,
opt-in `scrollableTabs` of `TabbedScreen`, measured at the current font scale); otherwise, as on
a tablet, they stay the fixed row.

## Possible duplicates (F-24)

Adding a title checks the library as before (same name contained, or the same tracker entry) and
also by title similarity: `GetDuplicateLibraryManga` adds up to five library titles whose
normalized titles reach 80 % Dice similarity (`PossibleDuplicates`, the `RuijiTitleClusterer`
measure; the library's "Similar titles" grouping uses 60 %, too loose to interrupt an add). The
duplicate dialog marks those with a "Possible duplicate" label on the cover.

## Site enhancements and extension trust

**Settings → Explore and sources → Source enhancements** (Keiyoushi and embedded providers on
one page) exposes per-site switches, enabled
by default. Asura Scans provides site ratings and series/chapter comments. Comix
provides comments with cursor pagination, reply flattening and HTML conversion.
Use the Comments action in manga details or the reader's chat button when available.
Disabling a group removes its extra capabilities, rating and comment actions and
invalidates the capability cache.

The Extensions tab's **Trust all** action trusts pending untrusted extensions through
the existing per-extension trust operation. It is a one-time action, not a preference
that automatically trusts future installations.

## Technical reference

- `source-kotatsu/` adapts `kotatsu-parsers-redo` as `KotatsuParserSource : HttpSource`.
  `AndroidSourceManager` registers sources according to `SourcePreferences.sourceMode()`.
  `KotatsuLoaderContext` supplies networking, cookies, configuration and WebView helpers.
- Keep parser IDs stable: library entries and backups refer to them. Preserve the
  dependency's package names and the `libs.kotatsuParsers` catalog accessor.
- Model mapping preserves raw URLs. Alternate titles, per-manga content ratings and
  ratings are not preserved by the base `SManga` conversion; chapter branches become
  scanlators and volumes become chapter-name text. Completed/publishing-finished
  states share a target state. Site ratings can be fetched separately.
- Descriptions that contain HTML tags (Weeb Central sends `<div><p>…</p></div>`) become plain
  text in `descriptionToPlainText` (`mapping/KotatsuDescription.kt`): a blank line between
  paragraphs, a line break per `<br>`, "• " per list item, entities decoded. Text without tags is
  kept as is. A description already stored changes on the title's next refresh.
- `KotatsuDedicatedParsers` selects factories for dedicated adapters. Register a
  matching `SourceEnhancement` when an adapter should have a dedicated badge.
- `classifySourceKind` is pure. Resolve `SourceCapabilities` through
  `SourceCapabilitiesCache` outside composition; do not perform detection in a composable.
- `SourceEnhancementRegistry` exposes `RemoteRatingProvider` and `SourceCommentsProvider`.
  `EnhancementPreferences.groupEnabled()` controls every applicable registry lookup.
- Presets reuse `sources_tab_categories` and `sources_tab_source_categories`.
  `active_source_preset` stores the selection; `global_search_pinned_toggle_state`
  stores `SourceFilter`, including `Preset(name)`.
- Global search scope (R1.8) lives in `GlobalSearchScope.kt`: `resolveSourceFilter`
  picks the filter (saved value, else active preset, else `PinnedOnly`, else `All`) and
  only consults the default while `global_search_pinned_toggle_state.isSet()` is false.
  `shouldPinnedSourcesHidden` no longer writes `All` for an unset preference, and
  searching one extension uses a per-screen filter that is not saved.
  `planSearchScope` decides which per-source jobs `SearchScreenModel` cancels and
  launches; results merge inside `mutableState.update` and a late result for a source
  that left the scope is dropped.
- `AdultSourceFilter` (pure rule `isAdultSourceHidden`) is applied by
  `SourcesScreenModel`, `SearchScreenModel`, `FeedScreenModel`,
  `MigrationConfigScreen` and `SourcesFilterScreenModel`. The preference is
  `show_adult_built_in_sources` (default `false`). The folded-by-default group is
  `SOURCES_DEFAULT_COLLAPSED_GROUPS`, the default of `sources_tab_collapsed_groups`.
  It applies only while that preference was never written. With collapsing turned
  off, no group stays folded.
- `sourcesToDisableOnInstall` runs from `ExtensionManager`'s install listener (not on
  updates) and adds the other languages' sources to `hidden_catalogues`.
- Tests cover classification, capabilities, grouping, preset filters, registry switches
  and site response mapping under `app/src/test/` and `source-kotatsu/src/test/`.

### Catalog performance

R1.7, first half. A catalog (and MangaDex follows, recommendations and the migration
source search, which reuse `BrowseSourceScreenModel`) no longer opens one database
subscription per title. `PagingData` holds flat `Pair<Manga, RaisedSearchMetadata?>`
snapshots; stored metadata is read once per title when its page loads instead of being
watched. Whether a title is in the library comes from `favoriteIds`, one
`StateFlow<Set<Long>?>` per screen built from `GetFavorites.subscribe(sourceId)` (one
query per listed source on each library write, whatever the number of loaded pages).
Never fold that set into `PagingData`: re-mapping a cached `PagingData` collects it
twice, which Paging forbids.

- Every "in library" decision goes through `CatalogLibraryState.kt`
  (`isInLibrary`, `withLibraryState`): the cells, the quick-add toggle
  (`isInLibraryNow`), "Select all", "Invert", the range, and the held selection, which
  `BulkFavoriteScreenModel.syncLibraryState` keeps in step for the action bar, "Category…"
  and "Remove". Reading `manga.favorite` from a page would undo an add made after the
  page loaded. Until the set is first read, the snapshot is used.
- Each listing pages in its own scope, cancelled when search, filters or
  Popular/Latest start a new `Pager`.
- The grids and lists use `key = itemKey { it.first.id }` and a `contentType`. Paging
  sources drop repeated URLs, so ids are unique within a listing.
- Covers, titles and thumbnails stay as loaded until the listing reloads. The cover
  composable is unchanged until a trace separates its cost. Feed and global-search
  cards still watch each visible card, released when the card leaves the screen.

### Tablets (L19)

On a landscape tablet the Sources list view, Extensions and Migrate stop their rows at 840 dp,
centred: `ReadableFastScrollLazyColumn` (presentation-core) is `FastScrollLazyColumn` plus a side
gutter (`readableSideGutter`) in the content padding, so the list still spans the screen for
scrolling, pull-to-refresh and the fast-scroll thumb. The floating search boxes and the Migrate
header take the same width.

F-33 completes it: the Sources grid view stops at the same 840 dp (the gutter goes into the grid's
content padding, so it adds columns up to that width and the thumb stays at the screen edge), each
Feed row is centred at that width (`readableContentWidth`), and the source-type chip row no longer
stops mid-word at the column edge ("Por…"): it starts in line with the rows but spreads over the
gutter (`bleedHorizontally`) and scrolls out to the screen edge.

### Same-site variants (F-25)

In the list and the grid, variants of one site (same name and same `SourceKind`, e.g. five "MangaDex")
share one row inside each group (`mergeSourceVariants`, `SourceVariants.kt`). The row opens the
variant in the device language, then "all", then English (`pickSourceVariant`; an exact code beats
a regional one), and a "+4" translate button after it lists every language and opens the one picked.
Group headers still count every source. Same-name sources that share a language are left apart,
and the language groupings are unaffected (every variant is in its own group).

Batch E (proposal §3.2 (1)):
- **First use.** Opening a merged site for the first time asks for its language
  (`SourceVariantLanguageDialog`, "Open"); the answer is stored in `source_variant_choices`
  ("site key=source id", `parseVariantChoices`/`withVariantChoice`) and the row opens it from then
  on. Opening another language from "+4" becomes the choice. Nothing existing is rewritten: a site
  with no entry just asks once.
- **Every language.** Pin, disable, data saver, "Add to group…" and "Add to a new group…" act on
  every language of the site; the long-press menu says so ("…apply to its 4 languages") and has
  "Language: Español" to change the choice.
- **Grid.** Merged too; the tile says "EN · +4", and the long-press menu changes the language.
- **Global search** asks each site once, in the language its row opens (`collapseVariantsBy`); a
  search inside one extension still asks all its languages.
- **Migration picker.** One row per site with the same "+4" selector, which swaps the row's
  language and keeps its selection; a language already selected keeps its own row
  (`keepSelectedVariants`).

## Limitations

Some parsers require unsupported WebView interception. This integration does not
include Kotatsu's automatic Cloudflare solver. Source icons are shared, and listing
many parsers needs device performance checks. Preset membership is refreshed when
searching, not continuously within an already-open search. Site API changes can
break enhancements independently of the source extension. Installing a multilingual
extension is not narrowed further than the enabled languages. Only the
built-in section of the kind grouping starts folded, not its per-language groups.

### Batch N

- **Extensions load off the main thread.** `ExtensionManager` loads the installed extensions on IO
  at start, several at once (`limitedParallelism` of the cores), instead of one by one in
  `Application.onCreate` (11.8 s on a tablet with ~90 extensions). `AndroidSourceManager` only
  reports `isInitialized` once the extensions are in (or in parsers-only mode); the library, the
  reader, the download cache, deep links and `SourceCapabilitiesCache` wait on it, and the Sources
  and Extensions screens fill in when the flows update. `CrashLogUtil` resolves the manager lazily.
- **Page-wide list authors.** Some parsers read a list item's authors from the whole page (Weeb
  Central). `toListSMangas` drops the authors of a page where at least three items share the same
  set of several authors; the details refresh then stores the real author and fixes rows saved
  before.
