# Settings

**English** · [Español](./es.md) · [Documentation](../../README.md)

Settings has eleven entries. Each one gathers everything about one subject, so you do not have to
guess whether something lives under "Advanced", "Browse" or "Connections".

| Entry | What you find there |
|---|---|
| **Appearance** | Theme, colours, language, date format, navigation bar, "Add" button and navigation styles (Buttons and navigation) |
| **Library** | Categories, grouping, updates |
| **Reader** | A cover with "Default reading mode" and six pages (see [Reading](../reader/en.md#settings--reader)) |
| **Image enhancement** | Mode, server, on-device options, cache and diagnostics, with the current state on the row |
| **Downloads** | Storage location, Wi-Fi and charging rules, schedule, speed limit, quota, deleting and automatic downloads |
| **Explore and sources** | Five pages: **Sources and extensions**, **Source enhancements**, **Suggestions**, **Adult content** and, when E-Hentai or MangaDex is on, **Sources with an account** |
| **Tracking and services** | Tracking options, tracker accounts (each row says "Connected as …" or "Not connected") and Discord |
| **Data and backups** | Create and restore backups, automatic backups, storage usage, export, sync |
| **Security** | App lock and privacy options |
| **Advanced** | Logs, network, cache and index maintenance, data saver, and the "Risk zone" last |
| **About** | Version, updates, licences |

Where things moved from:

| Before | Now |
|---|---|
| Data and storage › Storage location | Downloads (first row) |
| Connections (Discord) | Tracking and services |
| Keiyoushi, Embedded providers | Explore and sources › Source enhancements |
| Advanced › Suggestion system; Browse › related titles; Appearance › "Recommendations in the menu" | Explore and sources › Suggestions |
| Browse › Adult content; Advanced › Developer tools › "Enable E-Hentai features" | Explore and sources › Adult content |
| E-Hentai and MangaDex at the root | Explore and sources › Sources with an account |

No setting was renamed or reset: every switch keeps its value and its stored key.

Each row's summary says its state where there is one: **Appearance** the theme and light/dark
("Theme Original · light"), **Reader** the default reading mode ("Vertical strip by default"),
**Image enhancement** the mode and, for a server, its address or "no connection" when the reader
last found it down, **Tracking and services** the connected accounts ("No accounts connected",
"2 accounts connected"), **Data and backups** the newest manual or automatic backup ("Last
backup: today, 22:28") and **Security** whether the app lock is on. The other rows say what is
inside. **Settings › Reader** shows an icon on every row, a line saying what each page holds,
and dividers around the six pages.

In **Security › Lock days**, the week starts on the first day of your region's week (Monday in
Spain, Sunday in the US), in the list and in the row's summary.

In the More tab, **Settings** is the first link under the two switches and the header is smaller,
so it is on screen without scrolling. "Data and storage" and "About" are reached from Settings.

## Choice lists: selectable cards

Every list where you pick one option (theme, language, date format, every list setting, the
"Navigation" and "Add button" pickers, the reader's reading mode and rotation, the indicator
corner of Image enhancement, and the other single-choice dialogs) shows each option as a card.
The card you pick fills in, gets a coloured border, rounder corners and a check, so colour is
never the only cue. Pickers with a live preview draw it inside the card.

**Settings › Appearance › Choice lists › Option style** chooses between:

- **Cards** (the default, also after an update): the selectable cards above.
- **Classic**: the round radio button rows Miko had before, for whoever prefers them.

Each card is one TalkBack stop that reads its name, its description and "selected"; it is at
least 48 dp tall and its text wraps at large font sizes. With "Remove animations" the card
changes at once. Lists where you can pick several things keep their checkboxes.

## Menus and panels: bottom, left or right

**Settings › Appearance › Menus and panels › Position of menus and panels** chooses the edge that
menus, sheets and panels open from:

- **Automatic** (the default, also after an update): bottom on narrow windows, on the right from
  600 dp wide (tablets and phones in landscape), the same rule as the navigation rail.
- **Bottom**: from the bottom edge, as before.
- **Left** / **Right**: along that edge, next to the hand that holds the device. An explicit side
  is honoured on a phone in portrait too. Left and right are physical edges and do not flip in a
  right-to-left language.

The row's summary says where panels open on this window. Under 336 dp wide no side panel fits,
so everything opens from the bottom and the summary says so.

**Alignment of side panels** (Centre, the default; Top; Bottom) places short side panels. Long
ones (comments, filters, library settings, the reader's quick sheet, the chapter list, the
enhancement progress) always take the full height. The row is disabled, with the reason, when
panels open from the bottom on this window.

Both settings are stored in `UiPreferences` (`pref_sheet_placement`, `pref_sheet_side_alignment`)
and resolved by the pure `resolveSheetSide` / `resolveSheetVerticalPosition` in
`presentation-core` `SheetPlacement.kt`; the group is `screen/appearance/SheetPlacementGroup.kt`.
Search finds the group with words like "left-handed", "side" or "panel".

## Search settings

Tap the magnifier in Settings and type part of a word.

- Accents and capitals do not matter: "categorias" finds "Categorías".
- A word has to start with what you type: "tema" finds "Tema" and not "Sistema".
- Screens and sections are results too, so "descargas" puts the Downloads screen first and "tema"
  finds the theme picker's section.
- A reader option opens its reader page (for example "Paged") and blinks the row; an image
  enhancement control opens "Image enhancement" scrolled to its section.
- Back returns to the results with your query still there.

## Technical reference and limitations

- **Selectable cards.** `SelectableCard` / `SelectableCardContainer` / `SelectableCardGroup`
  (`presentation-core/.../components/SelectableCard.kt`): unselected `surfaceContainerLow` with a
  1 dp `outlineVariant` border and 12 dp corners; selected `secondaryContainer`, 2 dp `primary`,
  20 dp corners and a `primary` check badge. Fill, border and corners animate 200 ms on the
  standard curve, the badge 100 ms (emphasized decelerate in, exit curve out); with animator
  scale 0 every change is a `snap()`. Semantics: `selectable(role = Role.RadioButton)` on the
  card (one merged stop), `selectableGroup()` on the list, the preview slot under
  `clearAndSetSemantics {}`; previews must not be clickable. The style is `ChoiceStyle`
  (`pref_choice_style`, `UiPreferences.choiceStyle()`), provided as `LocalChoiceStyle` by
  `ProvideMikoChoiceStyle` inside `ProvideMikoColors`, so dialogs and the reader's dark chrome
  read it live; every call site branches on `useSelectableCards()` and keeps its old row for
  Classic. `RadioItem` and `ListPreferenceWidget`'s dialog row branch inside a MIKO island, so
  every inherited caller follows. There is no legacy migration: everyone who never chose gets
  `CARDS`, upgrades included. Left as they are: dropdown radio menu
  items (menus, not lists), `ConnectedChoiceRow` (two or three options are a connected group) and
  multi-select checkbox lists.
- **Wrap, do not move.** No inherited settings screen was edited for the tree. The table lives in
  `screen/tree/SettingsTree.kt` (pure, unit-tested): `homeOf` gives each former root entry
  (`LegacySettingsEntry`) one home (`SettingsPage` + `Placement`: own screen, merged or linked),
  `movedRows` sends the few rows that change home to their page by stored preference key, and
  `sourcesOf` fixes the drawing order of each merged page. Rows with no key are routed by a title
  id (`title:pref_storage_location`, `title:pref_recommendation_system`) resolved in
  `SettingsTreeScreens.kt`; any other keyless row follows the rows of its group when they all agree
  on a page, otherwise it stays home.
- **Upstream rows appear by themselves.** A page concatenates what the inherited screens return,
  split by `SettingsTree.partition`. A row upstream adds stays in its screen's home page; a group
  keeps its title where all of it lands, and on its home when it is split.
- **Screens.** `SettingsTreePageScreen` is the base of the root pages (one object per root so the
  two-pane layout tells them apart by class) and of `SettingsBrowseSubpageScreen`;
  `SettingsBrowseTreeScreen` is the cover of "Explore and sources". The second Browse group called
  "Sources" is shown as "Extensions and catalog" (by the `source_mode` row, C3-39). The help buttons
  of Tracking and Data are kept on their pages.
- **Upstream files touched, each in a `// MIKO` island:** `SettingsMainScreen.kt` (the SY filter
  runs over `mikoItems`, built from `settingsRootEntries`; the inherited list is kept as is),
  `SettingsSearchScreen.kt` (index and matching, push instead of replace, which is why opening a
  result now hides the keyboard itself, focus only on an empty
  query, nullable `highlightKey`), `SettingsScreen.kt` (deep links to Data and Tracking, first
  two-pane page), `MoreScreen.kt` (`MoreCompactHeader`, Settings first, no Data/About rows) and
  `ExtensionsTab.kt` (the enhancements shortcut opens the new page) and
  `TrackingPreferenceWidget.kt` (the account line; `TrackerAccountName` hides numeric ids and the
  "user" placeholder that some trackers store instead of a name, C3-45).
- **Search.** `settingsSearchIndex()` (`SettingsSearchIndex.kt`) walks the tree in root order: each
  merged inherited screen is built once and split with the same partition, the reader cover and
  subpages come from `readerSettingsSearchScreens`, and "Image enhancement" adds one result per
  section and per control label (`UpscalingHubSections.searchLabels`), opening
  `UpscalingHubScreen(section)` at that section (a section the current mode hides opens at the mode
  control). `SettingsSearchMatcher` (pure, unit-tested) folds accents (NFD), matches at word
  starts, ranks exact title, title prefix, word in title, word in summary, then screen before group
  before row, and drops a result with the same title and path as a better one (a cover row and the
  subpage it opens). Keywords let "upscaling" find "Image enhancement" and "tema" find the theme group
  ("Esquema de colores" in Spanish); a keyword ranks like the start of the title.
- **Tests:** `SettingsTreeTest` (every former root entry and moved key has one home and the keys
  are real; reads `SettingsMainScreen.kt` so a root row added upstream fails until it has a home),
  `SettingsSearchMatcherTest`, `TrackerAccountNameTest`, `SettingsSearchTreeTest` (every reader
  key reachable, no page twice) and `UpscalingHubSectionsTest` (section keys match the screen's `LazyColumn`).
- **Rows the tree draws differently (phase 4c).** `SettingsTreeRows.kt` maps a row id (stored
  key, or a title id for keyless rows) to a replacement, applied in `settingsTreeSections`, so the
  pages and the search see the same rows and the inherited screens stay untouched:
  - Data › Backup: "Create backup" (filled) and "Restore" (tonal) buttons instead of a segmented
    button (C3-26, `title:label_backup`; the restore checks are the inherited ones).
  - Data › Sync: with WebDAV chosen, "Sync now" stays visible but disabled, with "Set up the
    server first…" under it, until the address is an `http`/`https` URL with a host (C3-36,
    `title:pref_sync_now`, `isSyncNowBlocked` / `isUsableWebDavUrl`). The disabled row is a
    `SettingRow` with `disabledReason`, not `TextPreference(enabled = false)`: the inherited
    `StatusWrapper` hides disabled items, which made the row vanish on the phone test.
  - Data › Sync › WebDAV: address, username, password and folder take their title and summary
    from `MKMR.sync_webdav_*` (by key `connection_webdav_url` / `_username` / `_folder`, and
    `title:pref_webdav_password`). The inherited `KMR` strings had no Spanish summaries.
  - Appearance: "Cover colors" and "Color style" for the cover-theme switch and its style, and
    "Custom theme style" for the custom theme's style row, which used to repeat "Custom theme"
    (C3-40, by key). The theme carousel labels the custom theme "Custom", in two lines at most
    with an ellipsis (`AppThemePreferenceWidget.kt`, island).
  - Appearance › Navigation bar layout: a dialog of radio rows with the name as title and the
    tabs as supporting text, 8 dp apart (C3-41, `NavPresetPreferenceWidget`; the label is split
    at " — " by `splitChoiceLabel`). The row's summary is the name only.
- **Elsewhere.** Backup options say "Saved searches and feeds" (C3-35, a `MKMR` key in
  `BackupOptions.kt`, `RestoreOptions.kt` and `BackupRestorer.kt`; the options list scrolls above
  the Create bar, it is not covered by it). The app language list has no flags (Català, Euskara and
  Español shared one, and TalkBack read the tag) and a search field that ignores accents
  (`AppLanguageSearch.kt`, `languageMatches`), and each row is one radio stop (C3-42). Download
  limits: see [Downloads](../downloads/en.md#speed-and-storage) (C3-43). Source categories are
  "Source groups" (see [Sources](../sources/en.md)).
- **Limits.** The Downloads page builds the whole inherited Data screen to take its first row,
  which costs one favourites query when it opens.
- **Root summaries (F-26).** `SettingsRootSummaries.kt` (`tree/`) holds the composables the root
  table calls (`appearanceSummary`, `readerSummary`, `trackingSummary`, `dataSummary`,
  `securitySummary`); `BackupAge` (pure, `BackupAgeTest`) decides today / yesterday / date. They
  read existing preferences only (`appTheme`, `themeMode`, `defaultReadingMode`,
  `lastAutoBackupTimestamp` + `MikoAppStatePreferences.lastManualBackupTimestamp`,
  `use_biometric_lock`) and `TrackerManager.loggedInTrackersFlow()`. The enhancement row never
  claims "connected": nothing tests the server from the root, so it shows the address unless the
  progress store holds `ServerState.Offline`. The Reader cover's rows are `CustomPreference`s
  drawing `TextPreferenceWidget` with an icon and a chevron (`TextPreference` has no icon); their
  title stays on the item, so the search still indexes them. Dividers are titleless
  `CustomPreference`s, which the search skips. Lines and icons per page: `ReaderSettingsPage.summaryRes`
  and `.icon`; "Other settings" still lists its first rows.
- **Lock days (F-28).** `LockDayOrder.kt`: `lockDaysInWeekOrder(firstDayOfWeek)` rotates the
  inherited `DayOption` enum (Sunday first) to `WeekFields.of(locale).firstDayOfWeek`; the dialog
  and the summary in `SettingsSecurityScreen` call it inside `// MIKO` islands. The stored bit mask
  is unchanged.

### Batch K (visual audit 2)

The Settings root and the Settings › Reader cover draw their rows with `SettingsHubRow`: neutral
icon (`onSurfaceVariant`), 16 sp title, 14 sp summary and about 66 dp per row (mockups 18, 19).
Inherited screens keep `TextPreferenceWidget`.
