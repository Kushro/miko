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
- The stars show the stored rating as soon as the title opens (`ratingStars` maps it to filled
  stars). `MangaScreenModel` starts the rating, tag and bookmark-kind subscriptions only once the
  screen has left Loading (`awaitSuccessState`): a value that arrived earlier was dropped and,
  behind `distinctUntilChanged`, never sent again, so a stored rating showed as empty stars.
- Opening a title found with the library search closes the keyboard (`LibraryTab`, `onClickManga`).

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
A new action replaces the visible snackbar. "Remove from library" in the library acts at once
with **Undo** (no confirmation dialog); "Remove and delete downloads", under "More", is the one
removal that asks first, because deleted downloads cannot come back. Each catalog surface
journals its own origin (`ActionOrigin`: catalog, source feed and Feed tab, global search,
details), which the Activity screen shows as "From global search". Bulk **Add** no longer recategorises titles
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
left alone and reported ("8 of 10 undone; 2 changed since"). "Move to…" is journaled as
`MOVE_CATEGORIES` with the **target** in `label_arg` (null for "Default"), so the snackbar and
the Activity row always say "1 moved to Original" or "10 moved to Action", whatever set each
title ends in; the category sheet stays `SET_CATEGORIES` ("Categories updated in 10 titles"
unless every title ended in one category). Both undo the same way. An undo is itself an entry
(`REVERT`) and can be undone. Removed custom covers and deleted downloads do not come back;
such entries end as partially reverted. `BackupRestorer.restore` calls
`invalidateBefore` once, in a `finally`, so after a backup restore or a sync every older
entry becomes "can't undo". Marking chapters read in Updates and History is not journaled yet.

**Activity screen (R1.3).** More › Activity (the row right after "Download queue") and the
library overflow menu open `ActivityScreen` (`ui/activity/`), a list of the journal grouped
by day ("Today", "Yesterday", then the date; the day is the section heading, as in mockup 02).
Each 72 dp row shows the action icon, the same
copy as the snackbar ("10 moved to Action", shared through `receiptCopyText`), "From
Library · 22:24" and an "Undo" text button. The other states are said in text, not only with
color: "Undone" (dimmed, a small label where the button was), "Partly undone" with the reason ("2 changed afterwards",
counted from the `REVERT` entry, or "deleted downloads don't come back") and "Can't be undone"
with the reason (restore or sync). Tapping a row opens a sheet with every title and its
before → after ("Reading → Action"); in a partly undone entry the titles missing from the
undo entry, matched by (source, url), are marked as not undone. Undo calls the same
`ActionJournal.revert` as the snackbar and shows the result in the screen's snackbar. For
TalkBack each row is one node ("10 moved to Action, today 22:24, Can be undone") with "Undo"
as a custom action. The pure parts (`ActivityModels.kt`: day grouping, row title and state,
detail lines) are covered by `ActivityModelsTest`. The list ends with the retention line "The
last 100 actions are kept for 14 days." (from `ActionJournalConfig`, F-18).

**Row wording (batch G, mockup 02).** Rows say "10 titles moved to Action" / "1 title added to
Action" (`activity_titles_*`), and the supporting line names what the entry is about
(`ActivitySubject`, from its items, read once per entry): one title's name, "From Reading" when
every title left one category, "Asura Scans catalogue" for adds from one catalogue, else the
screen. The snackbar keeps its short copy.

**In progress (F-04, §2.2.5 b–c).** While a long job runs, Activity opens with an "In progress"
section: icon, title, "1 of 2 titles · K - Return of Kings", a linear bar and labelled buttons
("Pause"/"Resume", "Cancel"), then a divider and the journal. `RunningJobs`
(`data/activity/`, an Injekt singleton) reads the jobs that already exist and runs none itself:
the library's recommendation search (`RecommendationSearchHelper`, attached by `LibraryTab`;
"Pause" holds it between titles), the library update (`LibraryUpdateStatus` plus the count its
notifier reports; "Cancel" only), the download queue (count of the current run,
`DownloadRunCounter`; "Cancel" asks first) and the enhancement of downloaded chapters (no
buttons: it follows its download). A finished search stays as "Recommendations ready" with
"View". The recommendations modal is gone: starting a search shows a snackbar with "View" that
opens Activity; only an error is still a dialog. While a job runs, More's icon carries a 6 dp
status dot (`rememberStatusDotPainter` wraps the tab's own icon, so `HomeScreen` is untouched) and
the Activity row says "1 job in progress". Each row is one TalkBack node with the buttons as
custom actions. The recommendation search also gets a notification (batch E, §2.2.5 d,
`RunningJobsNotifier` on the library progress channel): title, "1 of 2 titles · K - Return of
Kings", a bar and "Pause"/"Resume" and "Cancel" (`RunningJobsReceiver`, not exported); tapping it
opens Activity (`ACTION_OPEN_ACTIVITY` in `MainActivity`), and when results are ready it says
"Recommendations ready". The library update and downloads keep their own notifications. Not done:
the batch metadata and migration jobs of §2.2.1, which don't exist as jobs.

**Migrations (F-19, §3.3 item 5).** `MigrateMangaUseCase` records each finished migration with
`ActionJournal.recordMigration`: a `MIGRATE` entry, origin `MIGRATION`, born "Can't be undone",
whose `label_arg` is a `MigrationLabel` JSON (target and source names). The row reads "1 title
migrated to MangaDex", "From Asura Scans · 21:58 · Can't be undone"; its detail reads "Asura
Scans → MangaDex". A journal failure never fails the migration.

### Chapters: read, unread and bookmark

Marking chapters read or unread and (un)bookmarking them in the details screen and Updates also
shows **Undo** ("8 chapters marked as read"). `ChapterActions` (app) calls the inherited writes
unchanged (`SetReadStatus`, and the chapter repository for bookmarks) through
`ChapterMutations`, in three steps: read the chapters' state, run the write **outside** any
transaction (so download deletion never holds the database), then in one transaction read again
and record one item per chapter that changed. An interactor error records nothing. When "delete after manually marked as
read" removes downloads, the snackbar says "downloads deleted" and the entry ends "Partly undone".

Chapter items share `action_journal_item` with title items: `before_json`/`after_json` hold a
`ChapterSnapshot` tagged `"level":"chapter"` (read, bookmark, last page read, chapter url, name and
number). A chapter is identified by (source, title url, chapter url); the stored chapter id is
only a hint. Undo compares chapter by chapter and leaves a chapter that changed since alone
(`RevertPlanner.planChapters`). The Activity detail reads "Ch. 12: unread → read". History has
no read or bookmark action today, so it records none.

## Selection, the action bar and category sheets

One gesture selects everywhere a list shows titles or chapters: long-press selects, a tap
toggles while selecting, and a second long-press takes the range from the last long-pressed
or tapped item (`anchorAfterToggle`, so a selection started from the "Select" menu entry ranges
from the last title tapped) (catalog, source feed, global search, library, chapters, Updates, History). A selected
cover shows a 24 dp check badge on its top **end** corner, a 2 dp `primary` frame and a 12 %
veil; rows show the badge at their end. Every selected item exposes `selected = true`.

While selecting, the top bar shows "✕", "15 selected" (plus "12 new · 3 already in your
library" for mixed catalog selections), the "Select all" icon and "Invert selection" in its menu;
the library, the details chapter list and Updates use the same `SelectionTopBar` (F-20; before,
details and Updates showed a bare number and "Invert" as an icon). The one-time range hint of a
first catalog selection is a wrapping line under the bar, not the subtitle, and names the way
back: "…select the whole range. You can switch back to “Quick add” in Settings." (F-21).
System back closes the selection first. The bottom bar is `SelectionActionBar`
(`presentation/components/SelectionActionBar.kt`): every action has an icon and a label, at
most four are visible (three when the font scale is above 1.15 on a bar narrower than
`WIDE_SELECTION_BAR_DP`, 600 dp, so a tablet keeps "Download" in sight) and the rest sit under
"More".

| Surface | Visible | Under "More" |
|---|---|---|
| Catalog surfaces | **Add to ‹Reading›** (extended FAB) · Category… | Remove from library (only with saved titles) |
| Library | Move · Categories · Read · Download | Unread, Update, Migrate, Merge, Remove from library, Remove and delete downloads (no local titles), and the conditional SY actions |
| Chapters | Read · Download · Bookmark | Unread, Mark previous as read, Bookmark kind, Delete download |
| Updates | Read · Download · Bookmark | Unread, Delete download |
| History | Remove from history | Add to library |

"Add to ‹Reading›" uses `defaultCategory`, else the categories last confirmed in the sheet
(`miko_last_used_categories`, app state), else it reads "Add…" and opens the sheet. Adding
never touches titles already in the library. On the extended FAB only the category name is cut
with an ellipsis ("Add to “Rea…”"), the icon goes above font scale 1.15, and its accessible name
is always the full label. The inline "Suggestions" row in details follows "Long-press in
catalogs" too: "Select" opens the related-titles screen with that title selected. "Category…" adds the new titles and recategorises
the saved ones (two journal entries).

The **category sheet** (`CategorySheet.kt`) replaces the "Set categories" dialog in the
catalog, bulk add, global search, details, library, History and MangaDex follows (batch J). Its title names the subject, "Default"
is the first row, rows are tri-state for mixed selections (one toggleable with
`Role.Checkbox`), a search field appears above 8 categories, "+ New category" creates one inline
(tapping it focuses the field and opens the keyboard) and leaves it checked, and "Don't ask again; always use «X»" writes `defaultCategory`.
Both sheets are as tall as their rows, up to `sheetMaxHeight()` (70 % of the screen, the whole
height when it is compact); the list scrolls past that and the buttons always follow it.

**Move to…** (`MoveToCategorySheet.kt`) is a single-choice list: tapping a row moves at once and
the Undo snackbar confirms it. The current category is checked, says "It's here" or "They're
here" (plural `move_sheet_here`) and cannot
be tapped. Semantics (`moveAssignment`, with `C` the active tab and `T` the target): by category,
`(old − {C}) ∪ {T}`; from Default, `{T}`; to Default, `old − {C}`; grouped by something else or
while searching, `{T}` (the sheet says "Replaces all their categories"). Each move is one
`LibraryMutations.moveToCategory` call.

The pure rules (range, tri-state, sheet result, quick-add target, move, action lists per surface
and font scale) live in `eu.kanade.domain.selection.SelectionLogic` and are covered by
`SelectionLogicTest`.

### The "Add" button styles (annex Request 1)

Settings › Appearance › **Buttons and navigation** › **Add button** (`pref_add_button_style`,
`AddButtonStyle`) picks how the catalog's primary action names its destination. The row and each
choice in its picker show the real button as a live preview (`AddButtonStyleSettings.kt`).
Fresh installs get **1e Split button**; `AddButtonStyleLegacyMigration` (version 5) writes
**Classic** on upgrades that never chose, so their button stays exactly as described above.

Every style but Classic shares one base:

- **Destination**: `miko_add_destination` (app state, ids most recent first, `"0"` = Default),
  written by `LibraryActions.add` after any add from a catalog, source feed, global search or a
  title's details (`nextAddDestination`: newly marked categories first; the value is exactly the
  last set, so deleted ones drop out). `resolveAddDestination` reads it against the categories
  that still exist, then `defaultCategory`, else "Add to…".
- **Tap** adds the new titles of the selection there; saved ones are untouched.
- **Hold 500 ms** (shrink 5 %, spring with 28 dp corners and a halo, haptic tick) opens the sheet
  "Where does the button add?" with the destination checked; "Use N categories" saves without
  adding. TalkBack gets the custom action "Change destination" instead.
- **First use** ("Add to…"): the tap opens "Which categories do you add them to?" with nothing
  checked; "Add 12 to Xianxia" adds and remembers.
- **Snackbar**: an add whose titles all end in the same 2+ categories journals them as a list
  label (`JournalCodec.encodeCategoryList`), read as "12 titles added to Xianxia and Chinese" or
  "… Xianxia, Chinese and 1 more", with the usual Undo.
- **Spoken label** is never abbreviated: "Add 12 titles to Xianxia, Chinese and Murim".

| Style | Reads (three categories) | Motion |
|---|---|---|
| Classic | Add to ‹Reading› (rules above) | none |
| 1a First name and count | Add to Xianxia **+2** | none |
| 1b Teleprompter | Add to Xianxia → Chinese → Murim, position marks | every 1.5 s; stops after two loops, on a press of the button or a change of selection; "Remove animations" shows 1a |
| 1c Category count | Add to 3 categories | none |
| 1d Name and colour dots | Add to Xianxia ● ● ● | none |
| 1e Split button | Add to Xianxia +2 │ ⌄ | chevron turns while pressed or while the sheet is open |
| 1f Stacked initials | Add to (X)(C)(M); initials two categories share take a second character, (QA)(QB) | fans out once when the selection starts |

1d: categories have no colour of their own; `categoryColorIndex` derives a fixed one from the
id (renaming keeps it) out of six tonal colours, a darker set on a light button. Each dot has a
2 dp ring in the button's text colour, so it keeps 3:1 against the button. 1e is
`SplitButtonLayout` (stable in material3 1.5.0-alpha22, no opt-in): two TalkBack stops, the
chevron at least 48 dp, and "Category…" moves to "More" (`catalogActionOrder`). The pure rules
are in `AddButtonLogic.kt` (`AddButtonLogicTest`).

### Merge checklist

`MangaBottomActionMenu.kt` (with `LibraryBottomActionMenu`), `BulkSelectionToolbar.kt` and the
"Set categories" dialog in `CategoryDialogs.kt` are left untouched upstream code. At each
Komikku merge, compare them with `SurfaceSelectionBars.kt`, `CatalogSelection.kt` and
`CategorySheet.kt`: an action upstream adds there (library, chapter or Updates selection, a
catalog bulk action, a category-dialog option) does not reach Miko by itself. Still unused
inherited helpers after this change: `LibraryScreenModel.setMangaCategoriesJournaled`,
`HistoryScreen.HistorySelectionToolbar`, `CommonMangaItem.selectedOutline`.

## Empty and error states, categories and title details (phase 4a)

### One empty and error state (R4.2)

`EmptyState` (`presentation-core/.../screens/EmptyState.kt`) is the pattern for an empty, error
or offline screen: a neutral face, a message, the cause when it is known, one main action, and the
technical detail behind **Details**. Faces come from a font-safe set (`EMPTY_STATE_FACES`,
`ERROR_STATE_FACES`) and are chosen from the message, so a screen always shows the same one; no
angry or crying face, and none that draws half-broken. The inherited `EmptyScreen` keeps its
signature and only takes its face from `emptyStateFace`, so every older empty screen changed too.

- **Empty library** (`LibraryEmptyState`): "Explore sources" opens the Explore tab; the
  getting-started guide stays as the second action.
- **Categories, sort tags, lock times, source presets**: the text names the real **Add** button.
- **WebView and Discord login** (`WebLoadingBar`): the bar under the top bar is indeterminate
  until the page passes 10 %, so it moves from the first moment.
- **Saved searches**: a newly saved search scrolls into view in the catalog chip row
  (`ScrollToNewSavedSearch`); the filter sheet heading is only "Saved searches"; each chip has a
  visible "×" with its own 48 dp target and name ("Delete “Name”", `SavedSearchChip`, F-22),
  holding the chip still works, and the old "Hold a search to delete it" line is gone; the delete dialog asks about one search, with **Delete**
  in the error colour on the confirm side.
- **App lock** (`LockedScreen`): cancelling the system prompt leaves a locked screen with
  **Unlock** and **Close** (Back closes too) instead of showing the prompt again at once.
- **Lock times** use `MikoTimePickerDialog`, the Compose dial, 12 or 24 hours as the device is set.

### Categories (R4.6)

- **Add category**: the keyboard's **Done** adds; **Add another** adds, clears the field and keeps
  the dialog open (the category, sort-tag and preset screen models keep the open dialog when their
  list updates). The field keeps its hint ("One name per line to add several" where a list is
  accepted); "Write a name" is an error shown only after submitting an empty field. The rename
  dialog (categories, source presets) follows the same rule: no "*required" hint, **Done** on an
  empty field shows "Write a name", and a blank name can't be saved (`renameFieldMessage`);
  in Library › Categories a pasted list (one name per line) adds every name, in order
  (`parseCategoryNames`, `CategoryScreenModel.createCategories`). Existing names are skipped and
  counted.
- **Delete**: the library dialog says what happens to the titles ("The 21 titles in «Reading» will
  move to Default."), counted by `categoryDeleteImpact`; every delete dialog of this family says
  **Delete** in the error colour instead of OK.
- **Hide / show**: the eye button is named "Show category" while the category is hidden.
- **Words**: the default category is `MKMR.category_default_name` ("Default" / "Predeterminada";
  the upstream Spanish said "Original"); chapter filters and the download menu say "Bookmarked"
  ("Con marcador") instead of "Favourites".

### Title details (R4.3) and touch targets (R4.8)

- The chapter list ends `MangaFabClearance` (80 dp) lower, so the "Start" button never covers the
  last chapter. In two panes the button also keeps `MangaFabDownloadClearance` (40 dp) from the
  end edge, left of the download buttons, and the pull-to-refresh spinner is centred over the
  chapter pane (`twoPanelStartWidth`), not on the divider.
- **Author and artist lines** are one text each with the icon as inline content in front of the
  first word (`MangaCreditLine.kt`, L19). At font 1.3 a long name wraps and the icon stays on the
  first line; the inherited `Row(Icon, Text)` left it alone at the edge of the centred block.
  Tap and long-press work as before; TalkBack reads only the name. The status/source line is a
  single ellipsized line and keeps its row.
- **When the source fails** and the title has no chapter stored, the list shows the error in
  words (`humanizeError`) under the header instead of a bare "0 chapters", with **Open in
  WebView** first for Cloudflare and HTTP refusals and **Retry** first otherwise
  (`ChapterFetchError.kt`, `chapterFetchPrimaryAction`). The snackbar stays as upstream; the error
  lives in `State.Success.fetchError` and clears on the next successful fetch.
- The "⋮" menu is regrouped by `groupMangaOverflow` (`MangaOverflowMenu.kt`): Manage, Share and
  source, **More options** (refresh, merge, related, recommendations, open folder and any entry it
  doesn't recognise), then **Clear title data** in the error colour; at most nine entries.
  `MangaToolbar` still builds its list as upstream does; entries are recognised by their titles,
  so an upstream rename lands in **More options** rather than disappearing.
- **Tracking** with no tracker signed in opens `TrackerSignInDialog` before going to Settings.
- **Comments**: the sort row sits below the top bar.
- **Cover enhancement**: **Enhance** is a labelled button over the cover; the dialog preselects the
  reader's mode (`enhanceCoverRemoteSelected`), Back cancels the progress, and the result shows
  size and pixels before and after with **Keep** or **Back to the original** (the previous custom
  cover, or none, is restored). The button names itself to TalkBack (Material3 clears the
  semantics of an extended FAB's text). A blank or unreadable result is never saved (see
  [Reader › Enhance a cover](../reader/en.md#enhance-a-cover)).
- **48 dp targets**: rating stars are 48 dp segments read by TalkBack as one adjustable control
  ("My rating, 3 of 5"): one focusable SeekBar node with that description and state; the visible
  "My rating" label is hidden from TalkBack so it is not read twice. (uiautomator's XML dump has
  no state-description field: check the value with TalkBack.); the notes formatting buttons, the download queue row menu and the image
  enhancement chips are 48 dp. Slider rows (`BaseSliderItem`) are one 48 dp SeekBar node whose
  description carries the value ("Titles per row, 4"), with its range and set-progress action (see
  [Reader › Slider rows](../reader/en.md)).

Tests: `EmptyStateTest` (also `sliderValueForProgress`), `CategoryNamesTest`, `TitleDetailsPolishTest`,
`WebLoadingBarTest`, `EnhancedImageCheckTest`, `ChapterFetchErrorTest`.

The Activity list stops at `ReadableContentMaxWidth` (840 dp, centred, `readableContentWidth()`
in `presentation-core`) on wide screens. History and Explore are upstream screens and still
stretch.

## The library settings sheet (R4.5)

The sheet (`LibrarySettingsDialog`) is drawn by `MikoTabbedSheet` through the opt-in
`TabbedDialog(mikoSheet = MikoTabbedSheetSpec(...))`; the other five tabbed sheets keep the
inherited look because the parameter defaults to null.

- **One height.** `fixedSheetHeightDp`: 70 % of the window (token `sheet-library`,
  `LIBRARY_SHEET_HEIGHT_FRACTION`) on every tab, the whole window below 480 dp of height.
- **Closing.** Only the handle drags the sheet closed (a tap on it closes too, TalkBack reads it as
  "Close"); scrolling a page no longer dismisses it. Tapping outside and Back still close it.
- **Tabs.** Short labels: Filters, Sort, View, Groups, Special (`MKMR.library_sheet_tab_*`).
  The labels are measured with the current font scale; when they fit (`sheetTabsFit`: label plus
  8 dp on each side) the tabs share the row in proportion to their labels, so none is cut at an
  edge (at font scale 1.3 the Material scrollable row, 90 dp minimum and 16 dp padding per tab,
  cut "Especial" and "Filtros"). Only labels that can't fit at all fall back to a scrolling row.
- **Scope.** In a "special" category every page starts with "Editing: Reading (own settings)" and
  the Special tab carries a glyph read as "Category with its own settings". The View page notes
  that badges and tabs apply to every category.
- **Filters.** A legend under the tabs ("Tap once to include, twice to exclude"); the rows are
  `TriStateItem` (`SettingRow`) and announce Included / Excluded / Off (`stateDescription`). Before
  API 36 Android only has a boolean `checked`, so Excluded and Off both dump `checked=false`; the
  row also exposes `tristate_included` / `tristate_excluded` / `tristate_off` as its resource id
  (`triStateRowTag`, `testTagsAsResourceId`), which uiautomator prints and TalkBack ignores. The categories filter row is a
  `SettingRow` too.
- **Item counts.** "Show the number of items" is on by default, whatever the number of
  categories (batch I, mockup 05), only while the preference was never set (`LibrarySheetRules.effectiveShowItemCount`, used by the
  sheet and by `LibraryScreenModel`). A stored value is never rewritten.
- **Badges.** On each library page the source and kind badges are dropped when every cover comes
  from one source, and the language badge when they share one language
  (`LibrarySheetRules.badgeVisibility`, applied in `LibraryPager`). Unread, download and local
  badges stay.
- **Groups.** The 17 chips are one single-choice list: None, five criteria (category, source,
  status, reading progress, similar titles) and **More criteria** folded
  (`LibrarySheetRules.splitGroupTypes`); a selected criterion from the folded part shows in the
  short list. "Duplicates" and "Similar titles" each say how they match. The similarity slider
  names its ends ("50 %: loose · 100 %: identical"). A similar-titles header shows one count: the
  "(+4 similar)" suffix is gone.
- **Removing titles.** "Remove and delete downloads" says **Remove and delete** in the error colour;
  plain removal acts at once with **Undo** (phase 2).

Miko code lives in `MikoTabbedSheet.kt`, `LibrarySheetParts.kt` and `LibrarySheetRules.kt`; the
inherited files carry call sites inside `// MIKO` islands. Tests: `LibrarySheetRulesTest`,
`MikoTabbedSheetTest`.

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

### Second tablet review (batch H)

- Category tabs show their counts ("Reading 21") by default (`display_number_of_items` now
  defaults to on; a saved choice is kept), as mockups 05/06.
- A moved entry's line names the category the titles left, also for one title and for the default
  category ("From Default").
- The add sheet says "The 3 already in your library don't change." and "Don't ask again" over
  "Always use “Reading” when adding"; "New category" is in the primary colour.
- Moments' delete dialog confirms with a red "Delete".

### Batch K (visual audit 2)

Activity no longer lists undo entries (`ActionKind.REVERT`) as rows of their own; the entry they
undid shows a neutral "Undone" pill. The empty state leads with the `history` icon. A partial undo's
snackbar offers "View", which opens Activity. The "Move…" sheet's hint is a plural ("move it" for
one title). The catalog's selection FAB is filled primary and reads "Add to Reading", without
quotes; the "Latest" chip uses the clock icon.

Batch K, rest: titles already in the library are dimmed to 0.8 in catalogs (0.34 washed them out),
the cells of the catalog selection bar pack at the start beside the FAB, and a selection of only
saved titles says so under the count ("All 3 already in your library: nothing to add").
