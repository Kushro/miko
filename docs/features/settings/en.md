# Settings

**English** · [Español](./es.md) · [Documentation](../../README.md)

Settings has eleven entries. Each one gathers everything about one subject, so you do not have to
guess whether something lives under "Advanced", "Browse" or "Connections".

| Entry | What you find there |
|---|---|
| **Appearance** | Theme, colours, language, date format, navigation bar |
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

In the More tab, **Settings** is the first link under the two switches and the header is smaller,
so it is on screen without scrolling. "Data and storage" and "About" are reached from Settings.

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
- **Limits.** The Downloads page builds the whole inherited Data screen to take its first row,
  which costs one favourites query when it opens. Not done in this step: Appearance renames
  (C3-40), backup buttons, backup options copy and WebDAV guard (C3-26, C3-35, C3-36), the
  navigation preset dialog spacing (C3-41), the language list (C3-42), download limit presets
  (C3-43) and the "Source groups" name for presets.
