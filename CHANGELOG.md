# Changelog

All notable changes to this project will be documented in this file.

The format is a modified version of [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).
- `Added` - for new features.
- `Changed ` - for changes in existing functionality.
- `Improved` - for enhancement or optimization in existing functionality.
- `Removed` - for now removed features.
- `Fixed` - for any bug fixes.
- `Other` - for technical stuff.

## Miko 1.6.0 (2026-12-05)

Link gets better source filters and is quicker to search and add, and the section button
(navigation style "Botón de sección") shows the Miko mark instead of the section name.

**Upgrade notes**
- If you use the section button, it now shows the Miko mark. To get the current section's icon
  back (without its name), go to Settings › Appearance › Navegación › "Icono del botón" ›
  Sección actual.
- Link: groups of sources you create or edit from the web are the phone's own source groups.
  They show up in Explore › Source groups on the phone too.

### Added
- **Link: choose which sources to search.** Explore on the web offers:
  - the phone's default (named after what it uses);
  - Todas;
  - Ancladas;
  - any of the phone's source groups;
  - **one specific source** (pick it by name, language or type);
  - **your own selection**, which you can save as a new group on the phone, then rename, edit or
    delete.
  The web remembers your choice and updates by itself when the phone's sources or groups change.
- **"Icono del botón"** for the section button: Miko (default), Paraguas or Sección actual, shown
  as selectable cards. The style preview shows the chosen icon.

### Changed
- **The collapsed section button is a round 56 dp button with an icon only.** The section name and
  the waving dots are gone. The icon pulses once when the button first appears, unless animations
  are off. TalkBack still names the current section and whether the menu is open.
- **Link search shows each source as soon as it answers**, with its count, time and state. The
  slowest sources come last, a source that takes more than 20 s is cut off with a notice, and you
  can cancel a search.

### Improved
- **Link add to library is instant.** The title appears straight away, and details, chapters and
  tracker binding finish in the background. The duplicate warning still comes before adding.
- **Link search is faster.** Only the results shown are stored on the phone, and repeating a recent
  search is instant.
- **Link makes fewer requests:**
  - refreshing a title goes from 12 requests to 4;
  - adding a title goes from 5 to 3;
  - coming back to Explore goes from 2 to none;
  - unchanged lists and titles are not downloaded again.

### Fixed
- On the More tab the section button no longer reads "··· Más ···".
- Link:
  - the category chip in a title's details no longer switches from "Predeterminada" to
    "Sin categoría";
  - deleting a group asks for confirmation in place;
  - Esc closes dialogs again.

### Other
- Link API: `/api/v1/presets` (create, update, delete), the `sources.changed` event,
  `perSourceLimit`, `elapsedMs`, `detailsPending`, and weak ETags with 304 on the main GETs.
- versionCode 7.

## Miko 1.5.0 (2026-12-05)

The Link release: manage and read your library from a PC browser on the same Wi‑Fi. Also new:
menus and panels that open from the side, and selectable cards instead of radio buttons.

**Upgrade notes**
- **Sheets open from the right on tablets.** In 1.4.0 they slid up from the bottom. The new
  default, Settings › Appearance › "Posición de menús y paneles" › Automática, opens them at the
  bottom on narrow windows (phones in portrait) and on the right from 600 dp up. Choose Abajo to
  keep the 1.4.0 behaviour, or Izquierda if you are left-handed.
- **Single-choice lists now show selectable cards** for everyone. To get the old radio buttons
  back, go to Settings › Appearance › "Listas de opciones" › Clásica.
- **Link is off until you turn it on** in More › Link. It only works on your local network.

### Added
- **Miko Link**:
  - **What it is:** More › Link starts a local-network server on the phone (port 4567).
    Open `http://<phone-ip>:4567` on a PC and pair with the 6-digit code or the QR.
  - **Library:** categories, drag and drop between categories, box, Shift and keyboard selection,
    and bulk read, move and remove with undo.
  - **Explore:** searches the phone's sources, both built-in and installed extensions, with the
    same scope as global search, and warns about duplicates. A title can be added to several
    categories at once.
  - **Reader:** vertical and paged modes. Progress, history and trackers are saved on the phone,
    so you can continue on the phone where you stopped on the PC, and the PC offers "Ir ahí" when
    the phone moves ahead.
  - **Download queue:** see it and pause, resume or cancel downloads.
  - **Per-device scope:** full control or read-only. Revoke a device from the phone at any time.
  - **The web is about 70 kB**, ships inside the app and works in light or dark theme, Spanish
    or English.
  - **On the phone:** Link runs as a foreground service with a Stop notification. It stops by
    itself after a configurable idle time or when the phone leaves Wi‑Fi.
  - **Link settings:** port, auto-stop, code expiry and attempts, default scope for new devices,
    hidden categories, progress and trackers.
- **Side panels**:
  - Every sheet can open from the bottom, left or right ("Posición de menús y paneles").
  - Short panels can sit at the top, centre or bottom of their side ("Alineación de los paneles
    laterales").
  - Side panels close by tapping outside, with back, or by dragging them towards their edge.
- **Comments beside the page**: on a side, chapter comments open wide and full height with larger
  text, and keep your place per chapter. Optionally they stay pinned beside the page while you
  keep reading (Settings › Reader › Display, or the pin button in the comments).
- **Selectable cards** replace radio buttons in single-choice lists across Settings and the
  reader, including the app language list.

### Changed
- The reader's quick sheet, enhancement progress, chapter list, library settings and source
  filters use the full height when they open on a side.
- Navigation styles:
  - the free position of the menu button stays in the lower part of the screen;
  - a slimmer edge tab;
  - two-letter initials in the stacked add button;
  - badge dots on the menu button and the floating toolbar.

### Fixed
- Switching the navigation style between the edge tab and the menu button no longer crashes the
  app.
- The destination sheet always shows what the add button will really add to, and no longer offers
  "Usar 0 categorías".
- Modal navigation rails close when the navigation hides (reader, selection mode).

### Other
- New modules: `link-server` (Ktor 3.6.2, pure Kotlin/JVM, 51 tests) and `link-web` (Svelte 5
  and TypeScript, built by Gradle through node-gradle, 53 tests). Use `-Pskip-link-web` for fast
  local builds.
- versionCode 6.

## Miko 1.4.0 (2026-12-04)

The design-fidelity release: screens now match the redesign mockups (reader, image enhancement,
Settings, Activity, Explore, sheets on tablets), a much faster cold start, and selectable styles
for the catalog's add button and for navigation.

**Upgrade notes**
- The catalog's add button and the navigation keep their current look (**Clásica**) on upgrade.
  New installs get the split add button and the menu button navigation; change either in
  Settings › Appearance › Buttons and navigation.
- The navigation-bar preset formerly named "Classic" is now **Legacy**; nothing else changes.
- The reader's bottom bar keeps your custom buttons; if you never customised it, it now shows the
  four labelled buttons of the redesign.
- Library tabs show their counts unless you turned them off.

### Added
- **Selectable add-button styles**: the catalog's highlighted add button remembers the last
  categories you added to; long-press (or the TalkBack action) changes the destination. Styles:
  Clásica, name + count, teleprompter, count only, name + colour dots, split button, stacked
  initials, each with a live preview.
- **Selectable navigation styles**: Clásica, edge tab with an expanded rail, collapsible rail,
  floating toolbar, short bar, and a menu button that can sit centre, left, right or anywhere
  (drag it; the position is remembered per orientation).
- **Activity**: "In progress" section for long jobs with a dot on More, retention line, migrations
  recorded with undo, and a notification with Pause / Resume / Cancel for recommendation searches.
- **Image enhancement**: Pause / Resume, a history with days, retry, summary and real byte counts,
  and a status card with model and latency on the settings screen.
- **Explore**: same-site source variants merged in the list, grid, global search and migration,
  with a language choice on first use; capability legend; "Possible duplicate" by title similarity.
- Download queue: a folded "Completed today" section and rows that follow the enhancement phase.

### Changed
- **Sheets are bottom sheets on tablets too**, flush with the bottom edge (no more centred popups).
- Reader: dark chrome in every theme, four labelled bottom buttons by default, page number in a
  contrast pill, first-open tap-zone hint, notices as snackbars, the chapter bookmark moved into
  the top bar menu, the tools strip only for E-Hentai titles.
- Reader quick sheet (Lectura · Pantalla · Mejora), first-activation sheet, "Enhancement
  progress", the image enhancement screen and the connection-failure state redrawn to the mockups.
- Settings root with live summaries and neutral icons; Settings › Reader cover with icons.
- Explore toolbar with two visible actions and the rest in a menu; scrollable tabs.
- Tablets: navigation rail on wide windows, width-capped Feed and source grid.

### Improved
- **Cold start**: installed extensions load in parallel off the main thread (a tablet with 87
  extensions went from about 27 s to about 6 s to the first frame).
- A single cached colour scheme instead of one per reader view (fixes slow rotation on tablets).

### Fixed
- After "Not now" on the first-activation sheet, the next Enhance tap no longer starts on-device
  enhancement silently.
- "Set up" in the first-activation sheet no longer crashes.
- Weeb Central titles no longer store the authors of a whole page; the title header no longer
  shrinks when chapters load.
- Settings search no longer crashes when the font size changes; the enhancement indicator
  recovers after the server comes back; locale decimal separators; many mockup mismatches.

### Other
- Binary-safe `TachiyomiTheme` overloads; legacy-default migrations for the new styles
  (versionCode 5).

## Miko 1.3.0 (2026-12-04)

The UX and performance overhaul from the 2026-12 review: selection and undo everywhere, one
progress model for image enhancement, a new reader sheet, a reorganised Settings, and on-device
enhancement that actually works.

**Upgrade notes**
- **Long-press now selects** on new installs: in catalogs it enters selection mode instead of
  adding the title. If you upgrade and never changed it, long-press keeps adding as before; pick
  either behaviour in Settings › Browse › "Long-press in catalogs".
- If you never picked a navigation-bar preset, you keep the 6-tab bar you had; new installs get
  the 5-destination bar.
- The four enhancement overlays became one progress indicator (compact or detailed). On upgrade
  it is set once from your old overlay, so it shows even if the overlay was off; turn it off in
  the reader sheet › Enhance › Progress indicator.
- Your theme is kept (Dynamic stays Dynamic); new installs start on Original.

### Added
- **Activity**: a journal of library actions (add, remove, categories, read and bookmark marks,
  migrations, deleted downloads) with **Undo** from the snackbar or later from Activity, plus
  long-running jobs in one place.
- **Selection everywhere**: long-press selection in catalogs and the library with one action bar,
  a categories sheet and "Move to…" that handle mixed selections.
- **Image enhancement progress**: one progress store feeding a single reader indicator, an
  enhancement strip, an "Enhancement progress" sheet with per-chapter history and active time,
  visible enhancement for downloads, and "Enhance again".
- **Image enhancement screen** with server validation, first-activation defaults and device
  limits; on-device enhancement can be set up without leaving the reader.
- **Reader quick sheet** with three fixed tabs (Reading · Display · Enhance), per-series or
  all-series scope and "Use the default"; Settings › Reader split into subpages.
- **Settings**: 11 groups instead of 13 and a settings search.
- Unified empty and error states, a locked screen when the unlock prompt is cancelled, a
  Compose time picker for lock times, adding several categories at once, and delete dialogs that
  say what happens to the titles.
- Title details: grouped overflow menu, labelled "Enhance" on the cover with before/after and
  "Back to the original", and a sign-in prompt for trackers.

### Changed
- Safer migration: deleting downloads is off by default and the confirmation names source,
  destination and consequences.
- Adult (+18) sources are hidden by default; sources are ordered and grouped.
- Theme and colour roles meet AA contrast; settings copy and Spanish texts reviewed ("tú").
- Reader bottom bar shows labels when it has room; reading mode and rotation apply on tap.
- Vocabulary: "Bookmarked" chapters, the default category is called "Default", source presets
  are "presets".

### Improved
- Library writes run in one transaction, with trackers and network afterwards.
- Catalogs no longer keep one database subscription per title; faster cold start and no idle
  redraw of static covers.
- Reader: no texture swaps while scrolling during enhancement; chapter lists no longer block the
  main thread; jumping from the chapter list lands on the chosen chapter.
- Bounded global search; source picker and navigation in migration.
- Tablets and landscape: sheets keep one height, stay open on rotation, readable list widths,
  two-pane title details.
- 48 dp touch targets and accessible names, states and sliders.

### Fixed
- **On-device enhancement** returned white or empty images: the NCNN model weights had been
  corrupted by line-ending conversion since the first commit. They are restored from the official
  releases and pinned by checksum; the tile alignment and alpha handling are fixed too.
- False "No progress" stall notice; "Enhance now" redoing pages already enhanced; switching
  strategy losing the page in flight.
- "Final size" 0 now means no limit (it stored 1 and skipped every page); pages too tall for the
  output limit are skipped up front, on-device and with a server, instead of wasting the work.
- Title details show the source error with Retry and WebView instead of "0 chapters".
- HTML in built-in (Kotatsu) source descriptions.
- "What's new" no longer shows a false "Just now"; backup feedback; onboarding permissions and
  folder steps.

### Other
- Database migrations 55 (action journal) and 56 (enhancement history).
- Preference migrations for version 4: navigation preset, catalog long-press, enhancement
  indicator.

## Miko 0.1.0 (Unreleased)

Initial Miko release. This section covers Miko features; earlier version sections
preserve the upstream changelog.

### Changed
- **Miko** uses `applicationId` `app.miko` (build-type suffixes
  `.dev` / `.rt` / `.foss` / `.beta` / `.benchmark` unchanged). Miko installs alongside
  Komikku instead of replacing it.
- Version reset to `versionCode 1` / `versionName 0.1.0`.
- Default **miko red** palette (seed `#C62828`, the shrine-maiden hakama red), which
  also drives the launcher icon and splash background, with optional blue and orange themes.
- App mark replaced. The launcher icon and the notification large icon are now the Miko
  shrine-maiden portrait on the brand-red background (slate for debug, purple for beta);
  the small monochrome marks — status-bar notification icon, themed-icon layer, splash and
  About screen — are a torii gate.
- In-app updater and repository links now point at `Kushro/miko` instead of the Komikku
  repositories.
- Tracker/API User-Agent strings now identify as `Miko v…`.
- Project relicensed to **GPL-3.0-only** (`LICENSE`), in preparation for integrating the
  GPL-3.0 `kotatsu-parsers-redo`. Inherited Apache-2.0 code keeps its licence and attribution
  in `LICENSE-APACHE` and the new `NOTICE`.

### Added
- **Onyx Gold** theme (dark, warm) alongside the new default and Classic Blue.
- **Amber** theme (Taison palette, gold accent) alongside Onyx Gold.
- Optional orange theme (seed `#F26B1D`).
- New `i18n-miko` string module (`MKMR`) for Miko-specific strings, keeping the upstream
  `i18n`, `i18n-kmk` and `i18n-sy` layers merge-clean.
- `miko://` deep-link scheme for tracker login, added **next to** the existing
  `komikku://` and `mihon://` schemes (which keep working — they are the redirect URIs
  registered with AniList/MAL/Bangumi/Shikimori).
- `docs/project/release/en.md` documenting build, signing and external integrations.
- **Built-in Kotatsu parsers.** The new `:source-kotatsu` module wraps every non-broken
  `MangaParserSource` of [`kotatsu-parsers-redo`](https://github.com/clquwu/kotatsu-parsers-redo)
  (GPL-3.0) as an `HttpSource`, so ~1200 sources show up in Browse, global search, migration
  and the reader **without installing any extension APK**. A new **Source mode** setting
  (Settings → Browse) picks between extensions, built-in parsers, or both.
  See `docs/features/sources/en.md`.
- **Source presets** (idea ported from Kotatsu-Redo). A preset is a source category you can
  *activate*: Browse and global search then show only the sources of that category. Pick it from
  the new bookmarks menu in the Sources toolbar, clear it from the `Preset: …` chip, and add a
  source to a brand-new preset straight from its long-press menu. The active preset lives in
  `active_source_preset` and travels in backups — no new table.
  See `docs/features/sources/en.md`.
- **Download scheduling, speed limit and storage quota** (behaviour ported from Futon). Automatic
  downloads can now be restricted to **while charging** and to an **off-peak window**
  (start inclusive, end exclusive, crossing midnight allowed) — starting the queue by hand ignores
  both this once, and the downloader re-schedules itself to resume when the condition is met.
  A single process-wide **speed limit** in KiB/s throttles every concurrent download. A **storage
  quota** in MiB purges the oldest downloaded chapters until the downloads fit, never touching
  bookmarked chapters or excluded categories, with a usage bar in Settings → Downloads. The queue
  screen gained a **"Download all unread chapters in library"** action. No `priority` field was
  added: the queue's manual order already *is* the priority.
  See `docs/features/downloads/en.md`.
- **Navigation bar presets** (idea ported from Kotatsu-Redo). Settings → Appearance → Navigation bar
  now starts with a **preset** that decides the order and the visibility of the five first-level
  tabs: **Mihon** (Library · Updates · History · Browse · More, the previous behaviour),
  **Kotatsu** (History · Library · Browse · Updates · More), **Compact** (Library · Browse · More)
  and **Custom** (Mihon order, Updates/History driven by the two inherited switches, which only show
  up under that preset). The first tab of the preset becomes the start destination and
  the back target, whatever the preset hides keeps its row in **More**, and deep links still reach
  hidden tabs (they open as a pushed screen). See `docs/features/navigation/en.md`.
- **Category selector in the library title** (ported from Taison). A new display option (library
  filter sheet → Display → Tabs → *Category selector in the title*) replaces the category tab row
  with a dropdown anchored to the toolbar title: the title shows the active category with its item
  count, and tapping it lists every displayed category. The tabs still come back while searching,
  and the pick is persisted in `last_used_category` exactly like a tab click.
  See `docs/features/library/en.md`.
- **Trust all extensions** (ported from Taison). When one or more installed extensions are
  pending trust, the "Installed" header in the Extensions tab shows a **Trust all** button;
  confirming it trusts every extension still pending at that moment in one shot (each one
  going through the same signature-trust/registration path as trusting it individually) and
  reports how many were trusted. See `docs/features/sources/en.md`.
- **History scoped to the library category** (subset ported from Taison). A new switch in the
  History filter sheet (*Follow the library category*) makes History list only the entries of the
  category Library is currently showing, with a `Category: …` chip that clears the scope in one tap
  and the funnel icon lit like any other filter. The toolbar overflow gained **Delete history**,
  which asks whether to wipe *everything* (hard delete, as before) or *only the shown entries*
  (soft delete, respecting the scope, the filters and the search). The library now publishes the id
  of its active category in `active_category_id`; ungrouped mode publishes nothing. No schema
  change: the `history:` query gained a nullable `:categoryId` parameter, so no new migration and no
  change to `historyView`. Sections/tabs, scoping by source or status and the `historyView`
  migration were **not** ported. See `docs/features/history/en.md`.
- **History: sort modes and "hide already read".** The History filter sheet is now a two-tab dialog.
  *Filter* gained **Hide already read**, which drops the entries whose chapter is already finished
  (it reuses the existing `:unfinishedChapter` query parameter, so no schema change and no new
  migration), and lights the funnel icon like any other filter. The new *Sort* tab orders the list by
  **last read**, **title**, **source**, **chapter number** or **reading time**; tapping the active
  mode flips the direction, and picking another one starts it in its natural direction (newest/
  longest first for the numeric ones, A→Z for title and source). Ordering happens in Kotlin over the
  already-filtered list, so *source* can sort by the source's display name; the "Today / Yesterday"
  date headers are kept only for **last read**, every other order being a flat list.
  See `docs/features/history/en.md`.
- **Entry links** (ported from Taison). Sharing a manga now also emits a
  `miko://entry?s=…&t=…&u=…` link that names the source by id and carries the raw
  `SManga.url`, so the recipient opens the *same* entry even when the source does not implement
  `ResolvableSource` — which no built-in Kotatsu parser does. The plain web URL stays in the share
  text for everyone else. Plain site URLs opened from other apps now reach Miko too: they are
  resolved by `ResolvableSource` first and, failing that, by matching the URL's host against the
  installed sources' `baseUrl`. When the link's source is not installed, the screen offers
  *Find extension* and *Search by title* instead of failing silently. No domain and no App Links
  are involved. See `docs/features/entry-links/en.md`.
- **Source type badges on covers and details.** Every entry can now say where its source comes
  from — built-in Kotatsu parser, built-in with dedicated code, extension, enhanced extension,
  local, or not installed — with one shared icon and colour. The badge shows up on library covers
  (opt-out from *Library → display settings → Overlay → “Source type badge”*), on each source
  header in global search and migration search, and next to the source name in the manga details,
  where tapping it opens a **Source info** dialog listing the kind, language, extension or Kotatsu
  parser behind it, and the capabilities detected for that source (tags, year, author search,
  login, alternative domains…). Built-in Kotatsu parsers also get their shared glyph as the cover
  source badge instead of the generic fallback. See `docs/features/sources/en.md`.
- **Sources tab rebuilt around the source type.** Sources are now grouped by type (built-in,
  built-in with dedicated code, extension, enhanced extension, local) instead of only by language,
  with *type · then language*, *language* and *no grouping* as alternatives; a chip row acts as
  lightweight sub-tabs that restrict the list to one type. Groups are drawn as collapsible rounded
  boxes carrying their source count, can be sorted by name, language, type or number of detected
  capabilities, and the whole tab switches between list and grid. Each row shows the type badge and
  small icons for the capabilities detected for that source, computed lazily off the main thread
  and only for the rows you actually see. Everything is configured from a new **Sources display**
  dialog in the toolbar (Sort / Group / Display). The active preset chip, the search box, the
  NSFW-only toggle and the pinned / last used / preset groups behave exactly as before.
  See `docs/features/sources/en.md`.
- **Source type in the migration screens, and "Source info" in the long-press menu.** The migration
  source picker, the source selection screen and both sides of the migration results now carry the
  same source-type badge as the rest of the app, so a migration never silently moves an entry onto
  a not-installed stub. Long-pressing a source in Browse gained a **Source info** entry that opens
  the dialog with the source's type, language, backing extension or Kotatsu parser, and the
  capabilities detected for it. Under the hood `KotatsuParserSource` became `open` and
  `KotatsuSourceRegistry` now builds every adapter through a factory map (`KotatsuDedicatedParsers`)
  — the seam for future per-site **dedicated parsers**; there are none yet.
  See `docs/features/sources/en.md`.
- **Local tags, your own rating and per-page bookmarks.** Three new tables (`manga_tags`,
  `manga_ratings`, `page_bookmarks`, migration `49.sqm`) store data that is yours rather than the
  source's: tags you add to an entry next to the ones the source reports, a 1–5 star rating, and
  bookmarks on a single page of a chapter (Kotatsu-style) instead of only on whole chapters. Tag
  names are matched case-insensitively, "not rated" is the absence of a row, and a bookmarked page
  is identified by (chapter, page). All three travel in backups — `BackupManga.localTags`,
  `localRating` and `pageBookmarks` — and restore non-destructively (tags merge, an unrated backup
  never clears a local rating, bookmarks whose chapter is gone are dropped).
  See `docs/features/library/en.md`.
- **Rate your entries.** A five-star row sits under the action buttons on the entry screen: tap a
  star to rate, tap it again (or long-press any star) to clear. When the entry comes from a built-in
  Kotatsu parser that reports one, the site's own rating is shown next to it as `x.x/5`. In the
  library your rating is a new **sort** ("My rating", highest first by default, unrated always last),
  a new **filter** ("Rated" — tri-state, so you can also list only the unrated ones) and a new
  **grouping** layer with one ★★★★★ … ★ section per score. See `docs/features/library/en.md`.
- **Your own tags on any entry.** The tag row of the entry screen now mixes the tags the source
  reports with tags you add yourself — same row, your own tinted with a small label icon — plus a
  trailing **+** chip that opens a dialog with autocompletion over the tags you already use
  elsewhere (an optional namespace is supported). Tapping a tag keeps the old Search / Global search
  / Copy menu and adds **Add as my tag** on a source tag and **Remove tag** on one of yours; when an
  entry has both kinds they are captioned *Source tags* / *My tags*. Your tags are searchable from
  the library search bar like any other text, and with SY's namespace syntax: `tag:shounen` (or
  `local:shounen`) matches your tags only, `-tag:dropped` excludes them, and a namespaced tag can be
  found by its own namespace. See `docs/features/library/en.md`.
- **Page bookmarks in the reader and their own screen** (behaviour ported from Kotatsu). Long-press
  a page → **Bookmark this page**, or use the new bookmark button in the reader toolbar, which
  always reflects the page currently on screen (the chapter bookmark stays where it was, right next
  to it). A toast confirms each toggle. **More → Page bookmarks** lists every bookmarked page
  grouped by manga: the header opens the entry, each row shows the chapter, the page number and
  when it was bookmarked, with a thumbnail of the page itself while the chapter cache still holds
  the image (the cover otherwise). Tapping a row opens the reader straight at that page;
  long-pressing it (or the trash icon) deletes that bookmark, and the toolbar overflow wipes them
  all after a confirmation. See `docs/features/moments/en.md`.
- **Library filter and grouping by your tags.** The library filter sheet gains a **My tags** row
  (checkbox + *Edit* → pick tags to include and to exclude, same semantics as the category filter:
  an entry must carry every included tag and none of the excluded ones), and the grouping picker
  gains **My tags** (one section per tag, an entry with several tags appears in each; entries with
  no tags land in *No tags*). See `docs/features/library/en.md`.
- **Chapter bookmark kinds.** A bookmarked chapter is a plain *Favorite* by default and can be
  refined into **Plot twist**, **Character growth** or **Beautiful art**. The bookmark glyph stays
  the primary indicator; the kind is a small exponent-style sub-icon on its corner, and long-pressing
  the glyph shows the kind's name. Change it by tapping the glyph in the chapter list, from the
  multi-select action bar (which also bookmarks the selection), or from the reader's overflow
  (**Change bookmark type**); picking a kind on an unbookmarked chapter bookmarks it, and removing
  the bookmark resets the kind. Kinds live in their own table (`chapter_bookmark_types`, migration
  50), travel in backups (`BackupManga` field 1003) and also show in Updates and the reader's
  chapter sheet. See `docs/features/moments/en.md`.
- **More → Favorites** replaces *Page bookmarks*: a two-tab screen. **Pages** is the page-bookmark
  list, now with **notes** (a pencil on each row opens a note editor; the note shows under the row).
  **Chapters** lists every bookmarked chapter of the library grouped by manga, with chips to filter
  by kind; tap opens the reader at that chapter, long-press changes the kind or removes the bookmark.
  See `docs/features/moments/en.md`.
- **Source presets in global search.** The chip row of *Search all sources* now offers, next to
  *Pinned* / *All* / *Has results*, one chip per **source preset** you created: picking one searches
  only that preset's sources (it replaces the Sources-tab active preset for that search). The choice
  is remembered like the Pinned/All toggle; a preset that gets renamed follows, a deleted one falls
  back to *All* with a notice. See `docs/features/sources/en.md`.
- **Library → "Special" tab: independent settings per category.** The library settings sheet gains a
  fifth tab, **Special**, with one switch for the category currently shown: *Independent settings
  for this category*. Once on, that category keeps its **own** filters (downloaded/unread/…/trackers/
  my tags), sort, display mode + column counts and grouping layers; the Filter/Sort/Display/Group
  tabs edit that category's copy while it is selected and leave the global settings and the other
  categories untouched. Turning it on copies the current effective settings (nothing changes
  visually); a button copies the global settings again; turning it off discards the copy. Stored in
  the new `category_library_settings` table (migration 51) and carried in backups
  (`BackupCategory` field 1000). See `docs/features/library/en.md`.
- **Library grouping: "Similar titles (%)".** A fuzzy sibling of *Duplicate titles*: the new grouping
  layer clusters entries whose titles are alike (Sørensen–Dice over character bigrams, chained
  single-linkage), so "Title", "Title: Part 2" and "title (Official)" share one section named after
  the shortest member — *"Title (+2 similar)"* — with the biggest clusters first. Everything without
  a lookalike folds into one trailing *"No similar titles"* bucket. The match percentage is a slider
  (50–100 %, default 60 %) that appears in the Group tab while the layer is active, and a "Special"
  category keeps its own threshold like it keeps its other grouping settings. At 100 % it behaves
  like *Duplicate titles*; the layer is mutually exclusive with *Genre* and *Duplicate titles*.
  See `docs/features/library/en.md`.
- **E-Hentai/ExHentai favorites sync: explicit slot mapping.** ExHentai always has 10 favorite slots;
  the sync no longer forces your first 10 local categories to mirror them (and never renames or
  reorders local categories again). **Settings → E-Hentai → Favorite category mapping** lets you
  choose, per upstream slot, the local category it syncs with and whether it is enabled — with
  *Refresh from ExHentai* (names + gallery counts per slot) and *Map by order* (the old behaviour
  as an explicit mapping). The sync **refuses to run** until at least one slot is mapped and
  enabled (or if a mapped category no longer exists), and slots that are **empty on ExHentai are
  skipped** in both directions until they hold a gallery. The mapping is keyed by category name,
  follows renames/deletions and travels in backups. See `docs/features/favorites-sync/en.md`.

### Added (continued)
- **Enhance a cover from the cover viewer.** Opening an entry's cover full-screen now offers
  **Enhance** next to Share / Save / Edit: pick whether to upscale it on this device or on your
  remote upscaler, watch it run, and the result is saved as that entry's cover. The remote option
  is disabled, with the reason shown, when no server is configured or it reports it isn't ready.
  Only for entries in your library, since that is where a custom cover can be stored.
- **The cover viewer shows the cover's size and lets you redownload or recompress it.** The
  size on disk sits in the middle of the bottom bar (KB/MB as appropriate). **Redownload**
  discards the current cover — including a custom or enhanced one, so it asks first — and fetches
  it again from the source. **Recompress** re-encodes it as lossy WebP and keeps the result only
  if it is actually smaller, telling you before → after; handy when thousands of covers add up.
  Both only for library entries with a network source; on narrow screens the maintenance actions
  fold into a "more" menu so the size stays readable.
- **Page bookmarks remember where you were inside the page.** In long-strip modes (webtoon /
  continuous vertical) a "page" is one very tall image, so bookmarking one used to send you back to
  its top. Bookmarks now record how far into the page you were and reopen exactly there; the
  Favorites → Pages list shows that spot in the thumbnail instead of the middle of the image, and
  the percentage next to the page number. Stored as a fraction of the page height, so it survives
  rotation, zoom and a different screen. Paged reading modes are unaffected (a page is never
  partially scrolled there) and bookmarks made before this keep opening at the top.
- **Choose how "Suggestions" are found — and combine systems.** The related titles on an entry
  page can now come from one of five systems, picked in Settings → Advanced → Suggestion system:
  **Osusume** (the Komikku behaviour, still the default), **Uwasa** (the Kotatsu/Futon criterion:
  the site's own related block, else only the tightest title-word match), **Zokuhen** (the
  same-series finder: searches the title without its trailing volume number — “Blue Eyes 1” →
  “Blue Eyes” — shortening the phrase until something matches, and keeps only very similar
  titles ranked by similarity, so sequels stop drowning in word-by-word noise; how similar is
  yours to tune, 50–100 %, with a slider that appears in the dialog while Zokuhen is
  enabled), **Tagu Osekkai**
  (same-source titles sharing this entry's tags, ranked by overlap) and **AniList/MAL** (community
  recommendations; tap one to find it in your sources, long-press to open the tracker page). A
  **multi-system** mode runs every system you tick, in the order you drag them into, keeping a
  title found twice only under the higher one. Each mode explains what it does right in the
  dialog; finished runs are remembered for the session so going back to an entry is instant.
  See `docs/features/recommendations/en.md`.
- **Favorites from the launcher.** Long-press the app icon: a fifth shortcut, **Favorites**, under
  *Browse*, opens the Favorites screen straight away — no trip through *More*. (Launchers that show
  only four shortcuts will hide it; most show five.)
- **Preview a bookmarked page.** In Favorites → Pages, long-pressing a bookmark no longer deletes it
  — it opens the page full-screen, zoomable, with *Open in reader* (same page and scroll), *Add/Edit
  note*, *Share*, *Save* and *Delete* (which asks first). Miko keeps you company in the corner,
  now with **ten expressions**: she puzzles while the page loads (and gets determined if you hit
  Retry), bawls when it can't be loaded, thinks your note in a comic thought bubble (edit the note
  and the bubble updates on the spot), and with no note strikes a pose that's hers for that
  bookmark — ara-ara, starry-eyed, amazed or a wink. Save or share the picture (or save a note)
  and she winks at you for a moment. She also lounges on the empty Favorites tabs: sighing when
  there are no page bookmarks yet, pouting when no chapter is bookmarked. If the reader's cache
  no longer has the page, the preview fetches it again from the source (or reads it from the
  downloaded chapter) and puts it back, so the list thumbnail comes back too. Deleting is still the
  trash button on the row.
- **Thumbnails point where you pressed.** A page bookmark now also remembers *where on the page*
  you were looking — the long-pressed point, or the middle of the screen for the toolbar button —
  and the Favorites thumbnail and the preview centre on that, instead of on the top edge of the
  screen (which used to show the torso when you bookmarked a face). Reopening the bookmark in the
  reader still restores the exact scroll. Old bookmarks keep behaving as before.
- **Favorites on the navigation bar.** The Favorites screen (bookmarked pages + chapters) no longer
  hides behind *More*: every navigation preset now shows a **Favorites** tab right before *More*
  (its row in *More* only reappears if a preset ever leaves the tab off the bar). The launcher
  shortcut opens the tab directly. As a tab it has no back arrow; opened from anywhere else it
  keeps one.
- **The Miko mascot is optional.** A new switch — Settings → Appearance → Fork → *Show Miko
  mascot*, on by default — hides the chibi stickers on the Favorites screens (the page-preview
  corner and the empty states). Bookmark notes keep their thought bubble either way; only the
  drawing goes.
- **Favorites is now Moments.** The bookmarks screen (pages + chapters) is renamed **Moments** —
  tab, launcher shortcut and all. Only the visible name changes; nothing moves.
- **Moments are captured, permanently.** Bookmarking a page now saves a real capture of what was
  on your screen at that instant — zoom, pan, the upscaled version if it was showing, your reading
  filters — with the reader menus cropped out. The capture lives in the database (so it survives
  the reader cache being recycled), feeds the list thumbnail and the full-screen preview, and can
  travel in backups behind its own new checkbox, **Moment captures**, in the backup menu. Old
  bookmarks keep the best-effort thumbnail they had, and a new action can generate captures for
  them from the full page.
- **Moments storage card.** The Pages tab now opens with a card showing how much space the
  captures take (live count + size). From it: **Compress all captures** (re-encodes everything at
  a space-saving fixed profile, skips anything that would not shrink, and reports the before →
  after total) and **Generate missing captures** for pre-existing bookmarks. Each capture can also
  be compressed individually from its full-screen preview.
- **Hide sources per screen — the eye.** History and Moments each get an eye button in the
  toolbar: a searchable list of every source (installed ones included, even with no records yet —
  hiding one hides its future records too) with per-source record counts, hide-all/show-all, and
  **named presets** shared between both screens (tapping a preset adds or removes its sources from
  the current screen's set; save the current set under a name, delete from the chip's ×). Each
  screen keeps its own independent set, and none of it touches the Browse source list.

### Fixed
- **`OutOfMemoryError` with the remote upscaler on** (batch strategies especially, and while
  browsing sources after leaving the reader). The batch endpoints materialised the whole JSON
  payload and response as strings — a 4-page batch of upscaled PNGs was ~40 MB of base64, held
  3–4× over at peak. Batch requests are now streamed (base64 written straight to the socket with
  an exact `Content-Length`) and responses pull-parsed one image at a time, so peak memory is one
  image instead of a whole batch. Leaving the reader now also drops whatever that reader had left
  queued for upscaling, instead of letting a process-wide queue keep uploading pages of a chapter
  nobody is reading.
- Grouping the library by genre/tags allocated a key + pair per manga × tag (hundreds of
  thousands in a doujin library) on every recomputation, and the flattened grid list was rebuilt
  on every recomposition; both are now cached. Two spellings of one genre (`Romance` / `romance`)
  and a manga in several rare genres no longer produce duplicate grid keys.

### Removed
- **No telemetry.** Firebase Analytics/Crashlytics stay disabled at build level and the
  certificate gate is empty, so nothing is collected.
- Codeberg mirror, website-dispatch and preview-dispatch workflows, `FUNDING.yml` and the
  Weblate configuration — all pointed at Komikku-owned infrastructure.
- The **Sponsor me** button at the bottom of *More* is hidden for now (the code stays, commented,
  in case it comes back).

*Historial anterior: Komikku (upstream).*

---

## [Unreleased]
### Added
- [Hikka](https://hikka.io/) tracker support ([@Lorg0n](https://github.com/Lorg0n)) ([#1386](https://github.com/mihonapp/mihon/pull/1386))
  - Fix Hikka not defaulting to "Plan to Read" for unread titles ([@MajorTanya](https://github.com/MajorTanya)) ([#3534](https://github.com/mihonapp/mihon/pull/3534))
  - Fix Hikka search throwing error due to unclosed response ([@MajorTanya](https://github.com/MajorTanya)) ([#3548](https://github.com/mihonapp/mihon/pull/3548))
- Add support for [MangaBaka](https://mangabaka.org) tracker ([@MajorTanya](https://github.com/MajorTanya)) ([#3047](https://github.com/mihonapp/mihon/pull/3047))
- Support resumable image downloads if supported by source ([@xMohnad](https://github.com/xMohnad)) ([#3167](https://github.com/mihonapp/mihon/pull/3167))
- Display authors and description in Shikimori search results ([@MajorTanya](https://github.com/MajorTanya)) ([#3499](https://github.com/mihonapp/mihon/pull/3499))
- Invalidate download cache after backup restore ([@leodyversemilla07](https://github.com/leodyversemilla07)) ([#3096](https://github.com/mihonapp/mihon/pull/3096))
- Add setting to control vertical chapter navigator height ([@AntsyLich](https://github.com/AntsyLich)) ([#3528](https://github.com/mihonapp/mihon/pull/3528))
- Add option to set which readers use vertical chapter navigator ([@AntsyLich](https://github.com/AntsyLich)) ([#3528](https://github.com/mihonapp/mihon/pull/3528))

### Changed
- Don't use GMS to detect if GMS is available ([@leodyversemilla07](https://github.com/leodyversemilla07)) ([#3525](https://github.com/mihonapp/mihon/pull/3525))

### Improved
- Show usernames in Tracking settings ([@MajorTanya](https://github.com/MajorTanya)) ([#3533](https://github.com/mihonapp/mihon/pull/3533))

### Fixed
- Fix Shikimori tracking not working ([@MajorTanya](https://github.com/MajorTanya)) ([#3497](https://github.com/mihonapp/mihon/pull/3497))
- Fix crash trying to select text in notes screen ([@AntsyLich](https://github.com/AntsyLich)) ([#3516](https://github.com/mihonapp/mihon/pull/3516))
- Fix crash when putting app in background ([@AntsyLich](https://github.com/AntsyLich)) ([#3523](https://github.com/mihonapp/mihon/pull/3523))
- Fix support for non-system SAF providers ([@AntsyLich](https://github.com/AntsyLich)) ([#3530](https://github.com/mihonapp/mihon/pull/3530))
- Fix chapter's `memo` field not being updated for existing chapters ([@cuong-tran](https://github.com/cuong-tran)) ([#3538](https://github.com/mihonapp/mihon/pull/3538))
- Fix app not reading `tachiyomix.extensionLib` extension metadata ([@AntsyLich](https://github.com/AntsyLich)) ([#3545](https://github.com/mihonapp/mihon/pull/3545), [#3559](https://github.com/mihonapp/mihon/pull/3559))
- Fix reader navigator slider steps not updating after changing chapter ([@AntsyLich](https://github.com/AntsyLich)) ([#3549](https://github.com/mihonapp/mihon/pull/3549))

## [v0.20.0] - 2026-06-27
### Added
- Add support for `tachiyomix` 1.6 extensions ([@AntsyLich](https://github.com/AntsyLich))
- Add support for `tachiyomix` extension index format ([@AntsyLich](https://github.com/AntsyLich)) ([#3349](https://github.com/mihonapp/mihon/pull/3349))
- Add vertical chapter navigator for long strip mode ([@AntsyLich](https://github.com/AntsyLich)) ([#3377](https://github.com/mihonapp/mihon/pull/3377))
- Add option to open app settings from system settings ([@JFronny](https://github.com/JFronny)) ([#3180](https://github.com/mihonapp/mihon/pull/3180))

### Changed
- Change the term "extension repo" to "extension store" ([@AntsyLich](https://github.com/AntsyLich)) ([#3349](https://github.com/mihonapp/mihon/pull/3349))
- Change the term "Obsolete" to "Orphaned" for extensions ([@AntsyLich](https://github.com/AntsyLich)) ([#3383](https://github.com/mihonapp/mihon/pull/3383))
- Remove text limit of manga notes ([@AntsyLich](https://github.com/AntsyLich)) ([#3410](https://github.com/mihonapp/mihon/pull/3410))
- Tweak Catppuccin color scheme for clarity ([@xenitane](https://github.com/xenitane)) ([#3436](https://github.com/mihonapp/mihon/pull/3436))
- Update app shortcuts to use app icon color scheme ([@NGB-Was-Taken](https://github.com/NGB-Was-Taken)) ([#2835](https://github.com/mihonapp/mihon/pull/2835))

### Improved
- Batch database operations during backup restore for improved performance ([@Lolle2000la](https://github.com/Lolle2000la)) ([#3267](https://github.com/mihonapp/mihon/pull/3267))

### Fixed
- Add missing `outlineVariant` color to Nord theme ([@CompileConnected](https://github.com/CompileConnected)) ([#3184](https://github.com/mihonapp/mihon/pull/3184))
- Continue reading button missing when unread filter is off ([@AntsyLich](https://github.com/AntsyLich)) ([#3382](https://github.com/mihonapp/mihon/pull/3382))
- Fix random `FileNotFoundException` when reading chapters ([@leodyversemilla07](https://github.com/leodyversemilla07)) ([#3154](https://github.com/mihonapp/mihon/pull/3154))

## [v0.19.9] - 2026-04-11
### Fixed
- Regression with installing/updating extension ([@AntsyLich](https://github.com/AntsyLich))

## [v0.19.8] - 2026-04-11
### Added
- Add dedicated "Support Us" screen ([@AntsyLich](https://github.com/AntsyLich)) ([#3200](https://github.com/mihonapp/mihon/pull/3200))
- Add a one time popup asking for donation from long time users ([@AntsyLich](https://github.com/AntsyLich)) ([#3203](https://github.com/mihonapp/mihon/pull/3203))

### Changed
- Don't prompt users to enable Google Play services if disabled or unavailable ([@leodyversemilla07](https://github.com/leodyversemilla07)) ([#3152](https://github.com/mihonapp/mihon/pull/3152))
- Make "Support Us" more prominent in More screen ([@AntsyLich](https://github.com/AntsyLich)) ([#3196](https://github.com/mihonapp/mihon/pull/3196))

### Improved
- Show informative error when trying to add unapproved titles to list on MAL ([@MajorTanya](https://github.com/MajorTanya)) ([#3155](https://github.com/mihonapp/mihon/pull/3155))
- Show AniList publishing type based on country of origin ([@zweimach](https://github.com/zweimach)) ([#3100](https://github.com/mihonapp/mihon/pull/3100))

### Fixed
- Fix app trying to split long strip when not needed ([@leodyversemilla07](https://github.com/leodyversemilla07)) ([#3121](https://github.com/mihonapp/mihon/pull/3121))

### Removed
- Remove the empty "Updated to X.Y.Z" popup after app update ([@AntsyLich](https://github.com/AntsyLich)) ([#3203](https://github.com/mihonapp/mihon/pull/3203))

## [v0.19.7] - 2026-03-23
Same as v0.19.6

## [v0.19.6] - 2026-03-23
### Fixed
- Fix app crashing when trying to add extension repo with existing signature ([@AntsyLich](https://github.com/AntsyLich)) ([`cb0e329`](https://github.com/mihonapp/mihon/commit/cb0e329))
- Potentially fix 'database is locked' crash ([@AntsyLich](https://github.com/AntsyLich)) ([`f8e82b9`](https://github.com/mihonapp/mihon/commit/f8e82b9))
- Fix occasional crash when mass installing/uninstalling extension using `PackageManager` ([@AntsyLich](https://github.com/AntsyLich)) ([`42daa3f`](https://github.com/mihonapp/mihon/commit/42daa3f))
- Fix app crash on startup on some Android TV ([@AntsyLich](https://github.com/AntsyLich)) ([`b40f1d3`](https://github.com/mihonapp/mihon/commit/b40f1d3))

## [v0.19.5] - 2026-03-20
### Changed
- Retry in reader now redownloads image ([@AntsyLich](https://github.com/AntsyLich)) ([#3089](https://github.com/mihonapp/mihon/pull/3089))

### Fixed
- Fix performance regression introduced in v0.19.4 ([@AntsyLich](https://github.com/AntsyLich)) ([#3082](https://github.com/mihonapp/mihon/pull/3082))
- Fix duplicate key crash in duplicate detection ([@leodyversemilla07](https://github.com/leodyversemilla07)) ([#3040](https://github.com/mihonapp/mihon/pull/3040))
- Fix MangaUpdates HTTP 4XX errors ([@leodyversemilla07](https://github.com/leodyversemilla07)) ([#3021](https://github.com/mihonapp/mihon/pull/3021))
- Fix WebView JavaScript dialogs popup after screen is closed ([@leodyversemilla07](https://github.com/leodyversemilla07)) ([#3041](https://github.com/mihonapp/mihon/pull/3041))
- Fix extension actions disappearing after installing and uninstalling in same session ([@leodyversemilla07](https://github.com/leodyversemilla07)) ([#3049](https://github.com/mihonapp/mihon/pull/3049))

## [v0.19.4] - 2026-02-25
### Added
- Automatically remove downloads on Suwayomi after reading, configurable via extension settings ([@cpiber](https://github.com/cpiber)) ([#2673](https://github.com/mihonapp/mihon/pull/2673))
- Display author & artist name in MAL search results ([@MajorTanya](https://github.com/MajorTanya)) ([#2833](https://github.com/mihonapp/mihon/pull/2833))
- Add filter options to Updates tab ([@MajorTanya](https://github.com/MajorTanya)) ([#2851](https://github.com/mihonapp/mihon/pull/2851))
- Add bookmarked chapters to chapter download options ([@NarwhalHorns](https://github.com/NarwhalHorns)) ([#2891](https://github.com/mihonapp/mihon/pull/2891))
- Add `src:` prefix to search the library by source ID ([@MajorTanya](https://github.com/MajorTanya)) ([#2927](https://github.com/mihonapp/mihon/pull/2927))
  - Add `src:local` as a way to search for Local Source entries ([@MajorTanya](https://github.com/MajorTanya)) ([#2928](https://github.com/mihonapp/mihon/pull/2928))

### Improved
- Minimize memory usage by reducing in-memory cover cache size ([@Lolle2000la](https://github.com/Lolle2000la)) ([#2266](https://github.com/mihonapp/mihon/pull/2266))
- Optimize MAL search queries ([@MajorTanya](https://github.com/MajorTanya)) ([#2832](https://github.com/mihonapp/mihon/pull/2832))
- Reword download reindexing message to avoid confusion ([@MajorTanya](https://github.com/MajorTanya)) ([#2874](https://github.com/mihonapp/mihon/pull/2874))
- Optimize tracked library filter ([@NarwhalHorns](https://github.com/NarwhalHorns)) ([#2977](https://github.com/mihonapp/mihon/pull/2977))
- Utilize tracker for library duplicate detection ([@NarwhalHorns](https://github.com/NarwhalHorns)) ([#2978](https://github.com/mihonapp/mihon/pull/2978))

### Changed
- Update tracker icons ([@AntsyLich](https://github.com/AntsyLich)) ([#2773](https://github.com/mihonapp/mihon/pull/2773))
- Add a small increment to chapter number before comparison to fix progress sync issues for Suwayomi ([@cpiber](https://github.com/cpiber)) ([#2657](https://github.com/mihonapp/mihon/pull/2675))
- Add all pages of adjacent chapters in the UI instead of only the first or last three ([@AntsyLich](https://github.com/AntsyLich)) ([#2995](https://github.com/mihonapp/mihon/pull/2995))
- Going back now first clears search query on browse extension tab ([@cuong-tran](https://github.com/cuong-tran)) ([#2906](https://github.com/mihonapp/mihon/pull/2906))
- Automatic library updates now run even when connected to a VPN ([@AntsyLich](https://github.com/AntsyLich)) ([#2773](https://github.com/mihonapp/mihon/pull/2773))

### Fixed
- Fix reader tap zones triggering after scrolling is stopped by tapping ([@NGB-Was-Taken](https://github.com/NGB-Was-Taken)) ([#2680](https://github.com/mihonapp/mihon/pull/2680))
- Fix shizuku installer not updating installed extensions ([@NGB-Was-Taken](https://github.com/NGB-Was-Taken)) ([#2697](https://github.com/mihonapp/mihon/pull/2697))
- Fix mass migration not using the same search queries as individual migration ([@AntsyLich](https://github.com/AntsyLich)) ([#2736](https://github.com/mihonapp/mihon/pull/2736))
- Fix reader not saving read duration when changing chapter ([@AntsyLich](https://github.com/AntsyLich), [@KotlinHero](https://github.com/KotlinHero)) ([#2784](https://github.com/mihonapp/mihon/pull/2784))
- Fix pre-1970 upload date display in chapter list ([@MajorTanya](https://github.com/MajorTanya)) ([#2779](https://github.com/mihonapp/mihon/pull/2779))
- Fix crash when trying to install/update extensions while shizuku is not running ([@NGB-Was-Taken](https://github.com/NGB-Was-Taken)) ([#2837](https://github.com/mihonapp/mihon/pull/2837))
- Fix Add Repo input not taking up the full dialog width ([@cuong-tran](https://github.com/cuong-tran)) ([#2816](https://github.com/mihonapp/mihon/pull/2816))
- Fix migration's selected sources order not preserved ([@AntsyLich](https://github.com/AntsyLich)) ([#2993](https://github.com/mihonapp/mihon/pull/2993))
- Fix migration dialog not showing for consecutive prompts from the same screen ([@AntsyLich](https://github.com/AntsyLich)) ([#2994](https://github.com/mihonapp/mihon/pull/2994))
- Fix extension install/update stuck at pending ([@AntsyLich](https://github.com/AntsyLich)) ([#3000](https://github.com/mihonapp/mihon/pull/3000))
- Fix crash when downloading multiple chapters with Arabic locale ([@MajorTanya](https://github.com/MajorTanya)) ([#2676](https://github.com/mihonapp/mihon/pull/2676))

### Other
- Enable logcat logging on stable and debug builds without enabling verbose logging ([@NGB-Was-Taken](https://github.com/NGB-Was-Taken)) ([#2836](https://github.com/mihonapp/mihon/pull/2836))

## [v0.19.3] - 2025-11-07
### Improved
- Improved various aspects of the WebView multi window support ([@TheUnlocked](https://github.com/TheUnlocked)) ([#2662](https://github.com/mihonapp/mihon/pull/2662))

### Removed
- Revert "Fix reader tap zones triggering after scrolling was stopped by the user" due to introduction of regression ([@AntsyLich](https://github.com/AntsyLich)) ([#2670](https://github.com/mihonapp/mihon/pull/2670))

### Fixed
- Fix WebView crash introduced in 0.19.2 ([@bapeey](https://github.com/bapeey)) ([#2649](https://github.com/mihonapp/mihon/pull/2649))
- Fix extra padding appearing in reader after user interactions ([@AntsyLich](https://github.com/AntsyLich)) ([#2669](https://github.com/mihonapp/mihon/pull/2669))
- Fix long strip reader not scrolling on consecutive taps ([@AntsyLich](https://github.com/AntsyLich)) ([#2670](https://github.com/mihonapp/mihon/pull/2670))

## [v0.19.2] - 2025-11-02
### Added
- Advanced setting to limit download filenames to ASCII characters. This is provided only as a workaround for OSes that do not properly handle standard Unicode filenames. This setting is generally not recommended and should only be used as a last resort ([@raxod502](https://github.com/radian-software)) ([#2305](https://github.com/mihonapp/mihon/pull/2305))
- Option to customize the number of concurrent source and page downloads ([@AntsyLich](https://github.com/AntsyLich)) ([#2637](https://github.com/mihonapp/mihon/pull/2637))

### Changed
- Increased default concurrent page downloads to 5 ([@AntsyLich](https://github.com/AntsyLich)) ([#2637](https://github.com/mihonapp/mihon/pull/2637))

### Improved
- Spoofing of `X-Requested-With` header to support newer WebView versions ([@Guzmazow](https://github.com/Guzmazow)) ([#2491](https://github.com/mihonapp/mihon/pull/2491))
- Download support for chapters with the same metadata. Now a hash based on chapter's url is appended to download filename to tell them apart, letting you download both. Existing downloaded chapters will continue to work normally ([@raxod502](https://github.com/radian-software)) ([#2305](https://github.com/mihonapp/mihon/pull/2305))
- Auto refresh extension list whenever a repository is added or removed ([@c2y5](https://github.com/c2y5)) ([#2483](https://github.com/mihonapp/mihon/pull/2483))
- Added proper multi window support in WebView instead of treating everything as a redirect ([@TheUnlocked](https://github.com/TheUnlocked)) ([#2584](https://github.com/mihonapp/mihon/pull/2584))

### Fixed
- Fix height of description not being calculated correctly if images are present ([@Secozzi](https://github.com/Secozzi)) ([#2382](https://github.com/mihonapp/mihon/pull/2382))
- Fix migration progress not updating after manual search ([@Secozzi](https://github.com/Secozzi)) ([#2484](https://github.com/mihonapp/mihon/pull/2484))
- Fix category migration flag being ignored due to incorrect check against chapter flag ([@Secozzi](https://github.com/Secozzi)) ([#2484](https://github.com/mihonapp/mihon/pull/2484))
- Fix disabling incognito mode from notification ([@NGB-Was-Taken](https://github.com/NGB-Was-Taken)) ([#2512](https://github.com/mihonapp/mihon/pull/2512))
- Fix mass migration advanced search query building ([@AntsyLich](https://github.com/AntsyLich)) ([#2629](https://github.com/mihonapp/mihon/pull/2629))
- Fix migration dialog migrating to wrong entry ([@AntsyLich](https://github.com/AntsyLich)) ([#2631](https://github.com/mihonapp/mihon/pull/2631))
- Fix migration "Attempt to invoke virtual method" crash ([@AntsyLich](https://github.com/AntsyLich)) ([#2632](https://github.com/mihonapp/mihon/pull/2632))
- Fix reader "Unable to edit key" error ([@AntsyLich](https://github.com/AntsyLich)) ([#2634](https://github.com/mihonapp/mihon/pull/2634))
- Fix extension download stuck in pending state in some cases ([@c2y5](https://github.com/c2y5)) ([#2483](https://github.com/mihonapp/mihon/pull/2483))
- Fix scrollbar not showing when animator duration scale animation is turned off ([@anirudhsnayak](https://github.com/anirudhsnayak)) ([#2398](https://github.com/mihonapp/mihon/pull/2398))
- Fix date picker not allowing the same start and finish date in negative time zones ([@AntsyLich](https://github.com/AntsyLich), [@kashish-aggarwal21](https://github.com/kashish-aggarwal21)) ([#2617](https://github.com/mihonapp/mihon/pull/2617))
- Fix reader tap zones triggering after scrolling was stopped by the user ([@Naputt1](https://github.com/Naputt1), [@AntsyLich](https://github.com/AntsyLich)) ([#2518](https://github.com/mihonapp/mihon/pull/2518))
- Fix reader page indicator being partially visible on some devices ([@AntsyLich](https://github.com/AntsyLich)) ([#1908](https://github.com/mihonapp/mihon/pull/1908))
- Fix inconsistent system bar and reader app bar background ([@AntsyLich](https://github.com/AntsyLich)) ([#1908](https://github.com/mihonapp/mihon/pull/1908))
- Fix transparent system bar background in reader on Android 15+ ([@AntsyLich](https://github.com/AntsyLich)) ([#1908](https://github.com/mihonapp/mihon/pull/1908))

### Other
- Delegate Suwayomi tracker authentication to extension ([@cpiber](https://github.com/cpiber)) ([#2476](https://github.com/mihonapp/mihon/pull/2476))
- Fix Kitsu tracker to conform to tracker data structure properly ([@cpiber](https://github.com/cpiber)) ([#2609](https://github.com/mihonapp/mihon/pull/2609))
- Update Suwayomi tracker to use GraphQL API instead of REST API ([@cpiber](https://github.com/cpiber)) ([#2585](https://github.com/mihonapp/mihon/pull/2585))

## [v0.19.1] - 2025-08-07
### Changed
- LocalSource now reads ComicInfo.xml file for chapter (if available) to display chapter title, number and scanlator ([@raxod502](https://github.com/radian-software)) ([#2332](https://github.com/mihonapp/mihon/pull/2332))

### Removed
- Predictive back support ([@AntsyLich](https://github.com/AntsyLich)) ([#2362](https://github.com/mihonapp/mihon/pull/2362))

### Fixed
- Fix scrollbar sometimes not showing during scroll or not reaching the bottom with few items ([@anirudhsnayak](https://github.com/anirudhsnayak)) ([#2304](https://github.com/mihonapp/mihon/pull/2304))
- Fix local source EPUB files not loading ([@AntsyLich](https://github.com/AntsyLich)) ([#2369](https://github.com/mihonapp/mihon/pull/2369))
- Fix title text color in light mode on mass migration list ([@AntsyLich](https://github.com/AntsyLich)) ([#2370](https://github.com/mihonapp/mihon/pull/2370))
- Fix 'Default' category showing in library with no user-added categories ([@AntsyLich](https://github.com/AntsyLich)) ([#2371](https://github.com/mihonapp/mihon/pull/2371))
- Fix crash when opening filter sheet with an empty library ([@krysanify](https://github.com/krysanify/)) ([#2355](https://github.com/mihonapp/mihon/pull/2355))
- Fix mark as read/unread not working for selected library items ([@krysanify](https://github.com/krysanify/)) ([#2355](https://github.com/mihonapp/mihon/pull/2355))

## [v0.19.0] - 2025-08-04
### Added
- Add more Kaomoji for empty/error screens ([@ianfhunter](https://github.com/ianfhunter/)) ([#1909](https://github.com/mihonapp/mihon/pull/1909))
- Add user manga notes ([@imkunet](https://github.com/imkunet), [@AntsyLich](https://github.com/AntsyLich)) ([#428](https://github.com/mihonapp/mihon/pull/428))
  - Fix user notes not restoring when manga doesn't exist in DB ([@AntsyLich](https://github.com/AntsyLich)) ([#1945](https://github.com/mihonapp/mihon/pull/1945))
- Add markdown support for manga descriptions ([@Secozzi](https://github.com/Secozzi)) ([#1948](https://github.com/mihonapp/mihon/pull/1948))
  - Use simpler markdown flavour ([@Secozzi](https://github.com/Secozzi)) ([#2000](https://github.com/mihonapp/mihon/pull/2000))
  - Use Github markdown flavour for Github releases & fix bullet list alignment ([@Secozzi](https://github.com/Secozzi)) ([#2024](https://github.com/mihonapp/mihon/pull/2024))
  - Add option to toggle image loading ([@Secozzi](https://github.com/Secozzi)) ([#2076](https://github.com/mihonapp/mihon/pull/2076))
- Add Nord Theme ([@Riztard](https://github.com/Riztard)) ([#1951](https://github.com/mihonapp/mihon/pull/1951))
- Option to keep read manga when clearing database ([@AwkwardPeak7](https://github.com/AwkwardPeak7)) ([#1979](https://github.com/mihonapp/mihon/pull/1979))
- Add advanced option to always update manga title from source ([@FlaminSarge](https://github.com/FlaminSarge)) ([#1182](https://github.com/mihonapp/mihon/pull/1182))
- Full predictive back support ([@AntsyLich](https://github.com/AntsyLich)) ([#2085](https://github.com/mihonapp/mihon/pull/2085))
- Add Catppuccin theme (mocha for dark and latte for light, mauve accent) ([@claymorwan](https://github.com/claymorwan/)) ([#2117](https://github.com/mihonapp/mihon/pull/2117))
- Manga mass migration ([@AntsyLich](https://github.com/AntsyLich), [@jobobby04](https://github.com/jobobby04)) ([#2110](https://github.com/mihonapp/mihon/pull/2110), [#2336](https://github.com/mihonapp/mihon/pull/2336), [#2338](https://github.com/mihonapp/mihon/pull/2338), [`f119386`](https://github.com/mihonapp/mihon/commit/f119386))

### Improved
- Significantly improve browsing speed (near instantaneous) ([@AntsyLich](https://github.com/AntsyLich)) ([#1946](https://github.com/mihonapp/mihon/pull/1946))
- Deduplicate entries when browsing ([@AntsyLich](https://github.com/AntsyLich)) ([#1957](https://github.com/mihonapp/mihon/pull/1957))
- Update non-library manga data when browsing ([@AntsyLich](https://github.com/AntsyLich)) ([#1967](https://github.com/mihonapp/mihon/pull/1967))
- Surface image loading error in Reader ([@AwkwardPeak7](https://github.com/AwkwardPeak7)) ([#1981](https://github.com/mihonapp/mihon/pull/1981))
- Include source headers when opening failed images from reader ([@AwkwardPeak7](https://github.com/AwkwardPeak7)) ([#2004](https://github.com/mihonapp/mihon/pull/2004))
- Added autofill support to tracker login dialog ([@AntsyLich](https://github.com/AntsyLich)) ([#2069](https://github.com/mihonapp/mihon/pull/2069))
- Added option to hide missing chapter count ([@User826](https://github.com/User826), [@AntsyLich](https://github.com/AntsyLich)) ([#2108](https://github.com/mihonapp/mihon/pull/2108))
- Use median to determine smart update interval, making it more resilient to long hiatuses ([@Kladki](https://github.com/Kladki)) ([#2251](https://github.com/mihonapp/mihon/pull/2251))
- Optimize library code to potentially better handle big user libraries ([@AntsyLich](https://github.com/AntsyLich)) ([#2329](https://github.com/mihonapp/mihon/pull/2329), [#2341](https://github.com/mihonapp/mihon/pull/2341))

### Changed
- Display all similarly named duplicates in duplicate manga dialogue ([@NarwhalHorns](https://github.com/NarwhalHorns), [@AntsyLich](https://github.com/AntsyLich)) ([#1861](https://github.com/mihonapp/mihon/pull/1861))
  - Display chapter count on items in duplicate manga dialogue ([@NarwhalHorns](https://github.com/NarwhalHorns)) ([#1963](https://github.com/mihonapp/mihon/pull/1963))
- Update Facebook and Reddit icons ([@Joehuu](https://github.com/Joehuu)) ([#1994](https://github.com/mihonapp/mihon/pull/1994))
- Switch default user agent to Android Chrome ([@AntsyLich](https://github.com/AntsyLich)) ([#2048](https://github.com/mihonapp/mihon/pull/2048))
- Changed log in button text when processing tracker login ([@AntsyLich](https://github.com/AntsyLich)) ([#2069](https://github.com/mihonapp/mihon/pull/2069))
- Disable reader's 'Keep screen on' setting by default ([@AntsyLich](https://github.com/AntsyLich)) ([#2095](https://github.com/mihonapp/mihon/pull/2095))
- Update manga without chapters even if restricted by source ([@AntsyLich](https://github.com/AntsyLich)) ([#2224](https://github.com/mihonapp/mihon/pull/224))
- Make local source default chapter sorting match file explorer behavior ([@AntsyLich](https://github.com/AntsyLich)) ([#2224](https://github.com/mihonapp/mihon/pull/224))
- Include Manga `initialized` status in backup ([@AwkwardPeak7](https://github.com/AwkwardPeak7)) ([#2285](https://github.com/mihonapp/mihon/pull/2285))

### Fixed
- Fix Bangumi search results including novels ([@MajorTanya](https://github.com/MajorTanya)) ([#1885](https://github.com/mihonapp/mihon/pull/1885))
- Fix next chapter button occasionally jumping to the last page of the current chapter ([@perokhe](https://github.com/perokhe)) ([#1920](https://github.com/mihonapp/mihon/pull/1920))
  - Fix page number not appearing when opening chapter ([@perokhe](https://github.com/perokhe)) ([#1936](https://github.com/mihonapp/mihon/pull/1936))
- Fix backup sharing from notifications not working when app is in background ([@JaymanR](https://github.com/JaymanR))([#1929](https://github.com/mihonapp/mihon/pull/1929))
- Fix mark existing duplicate read chapters as read option not working in some cases ([@AntsyLich](https://github.com/AntsyLich)) ([#1944](https://github.com/mihonapp/mihon/pull/1944))
- Fix app bar action tooltips blocking clicks ([@Bartuzen](https://github.com/Bartuzen)) ([#1928](https://github.com/mihonapp/mihon/pull/1928))
- Fix unintended app permissions due to Firebase misconfiguration ([@AntsyLich](https://github.com/AntsyLich)) ([#1960](https://github.com/mihonapp/mihon/pull/1960))
- Fix navigation issue after migrating a duplicated entry from History tab ([@cuong-tran](https://github.com/cuong-tran)) ([#1980](https://github.com/mihonapp/mihon/pull/1980))
- Fix duplicate requests in WebView due to empty reasonPhrase ([@AwkwardPeak7](https://github.com/AwkwardPeak7)) ([#2003](https://github.com/mihonapp/mihon/pull/2003))
- Fix content under source browse screen top appbar is interactable ([@AntsyLich](https://github.com/AntsyLich)) ([#2026](https://github.com/mihonapp/mihon/pull/2026))
- Fix crash when trying use source sort filter without a pre-selection ([@AntsyLich](https://github.com/AntsyLich)) ([#2036](https://github.com/mihonapp/mihon/pull/2036))
- Fix empty layout not appearing in browse source screen in some cases ([@NarwhalHorns](https://github.com/NarwhalHorns)) ([#2043](https://github.com/mihonapp/mihon/pull/2043))
- Fix Pill not following the local text style ([@AntsyLich](https://github.com/AntsyLich)) ([`f8cb506`](https://github.com/mihonapp/mihon/commit/f8cb506))
- Fix downloader stopping after failing to create download directory of a manga ([@AntsyLich](https://github.com/AntsyLich)) ([#2068](https://github.com/mihonapp/mihon/pull/2068))
- Fix pressing `Enter` while searching also triggering navigation back on physical keyboards ([@AwkwardPeak7](https://github.com/AwkwardPeak7)) ([#2077](https://github.com/mihonapp/mihon/pull/2077))
- Ensure app waits for Cloudflare challenge to complete before continuing ([@AwkwardPeak7](https://github.com/AwkwardPeak7)) ([#2200](https://github.com/mihonapp/mihon/pull/2200))

### Removed
- Remove Okhttp networking from WebView Screen ([@AwkwardPeak7](https://github.com/AwkwardPeak7)) ([#2020](https://github.com/mihonapp/mihon/pull/2020))

## [v0.18.0] - 2025-03-20
### Added
- Add option to always decode long strip images with SSIV ([@AntsyLich](https://github.com/AntsyLich)) ([`c5655e8`](https://github.com/mihonapp/mihon/commit/c5655e8803bc32d0931657f0b7bc6afeab70feaf))
  - Change option label ([@AntsyLich](https://github.com/AntsyLich)) ([#1835](https://github.com/mihonapp/mihon/pull/1835))
- Added option to enable incognito per extension ([@sdaqo](https://github.com/sdaqo), [@AntsyLich](https://github.com/AntsyLich)) ([#157](https://github.com/mihonapp/mihon/pull/157))
- Add button to favorite manga from history screen ([@Animeboynz](https://github.com/Animeboynz)) ([#1733](https://github.com/mihonapp/mihon/pull/1733))
- Add Monochrome theme (made with e-ink displays in mind) ([@MajorTanya](https://github.com/MajorTanya)) ([#1752](https://github.com/mihonapp/mihon/pull/1752))
- Support for private tracking with AniList and Bangumi ([@NarwhalHorns](https://github.com/NarwhalHorns)) ([#1736](https://github.com/mihonapp/mihon/pull/1736))
  - Add private tracking support for Kitsu ([@MajorTanya](https://github.com/MajorTanya)) ([#1774](https://github.com/mihonapp/mihon/pull/1774))
- Add option to export minimal library information to a CSV file ([@Animeboynz](https://github.com/Animeboynz), [@AntsyLich](https://github.com/AntsyLich)) ([#1161](https://github.com/mihonapp/mihon/pull/1161))
- Add back support for drag-and-drop category reordering ([@cuong-tran](https://github.com/cuong-tran)) ([#1427](https://github.com/mihonapp/mihon/pull/1427))
- Add option to mark duplicate read chapters as read after library update or while reading ([@AntsyLich](https://github.com/AntsyLich)) ([#1785](https://github.com/mihonapp/mihon/pull/1785), [#1791](https://github.com/mihonapp/mihon/pull/1791), [#1870](https://github.com/mihonapp/mihon/pull/1870))
- Display staff information on Anilist tracker search results ([@NarwhalHorns](https://github.com/NarwhalHorns)) ([#1810](https://github.com/mihonapp/mihon/pull/1810))
- Add `id:` prefix search to library to search by internal DB ID ([@MajorTanya](https://github.com/MajorTanya)) ([#1856](https://github.com/mihonapp/mihon/pull/1856))
- Add back option to disable unread chapter badge in library ([@AntsyLich](https://github.com/AntsyLich)) ([#1871](https://github.com/mihonapp/mihon/pull/1871))

### Changed
- Sliders UI ([@AntsyLich](https://github.com/AntsyLich)) ([#1840](https://github.com/mihonapp/mihon/pull/1840))
- Apply "Downloaded only" filter to all entries regardless of favourite status ([@NGB-Was-Taken](https://github.com/NGB-Was-Taken)) ([#1603](https://github.com/mihonapp/mihon/pull/1603))
- Ignore hidden files/folders for Local Source chapter list ([@BrutuZ](https://github.com/BrutuZ)) ([#1763](https://github.com/mihonapp/mihon/pull/1763))
- Migrate to newer Bangumi API ([@MajorTanya](https://github.com/MajorTanya)) ([#1748](https://github.com/mihonapp/mihon/pull/1748))
  - Now showing manga starting dates in search
  - Reduced request load by 2-4x in certain situations
- Bump default user agent ([@AntsyLich](https://github.com/AntsyLich)) ([#1833](https://github.com/mihonapp/mihon/pull/1833))
- Changed the label of chapter swipe settings and renamed the group to "Behavior" ([@AntsyLich](https://github.com/AntsyLich)) ([#1870](https://github.com/mihonapp/mihon/pull/1870))

### Fixed
- Fix MAL `main_picture` nullability breaking search if a result doesn't have a cover set ([@MajorTanya](https://github.com/MajorTanya)) ([#1618](https://github.com/mihonapp/mihon/pull/1618))
- Fix Bangumi and MAL tracking 401 errors due to Mihon sending expired credentials ([@MajorTanya](https://github.com/MajorTanya)) ([#1681](https://github.com/mihonapp/mihon/pull/1681), [#1682](https://github.com/mihonapp/mihon/pull/1682))
- Fix certain Infinix, Xiaomi devices being unable to use any "Open link in browser" actions, including tracker setup ([@MajorTanya](https://github.com/MajorTanya)) ([#1684](https://github.com/mihonapp/mihon/pull/1684)) ([#1776](https://github.com/mihonapp/mihon/pull/1776))
- Fix App's preferences referencing deleted categories ([@cuong-tran](https://github.com/cuong-tran)) ([#1734](https://github.com/mihonapp/mihon/pull/1734))
- Fix backup/restore of category related preferences ([@cuong-tran](https://github.com/cuong-tran)) ([#1726](https://github.com/mihonapp/mihon/pull/1726))
- Fix WebView sending app's package name in `X-Requested-With` header, which led to sources blocking access ([@AwkwardPeak7](https://github.com/AwkwardPeak7)) ([#1812](https://github.com/mihonapp/mihon/pull/1812))
- Fix an issue where tracker reading progress is changed to a lower value ([@Animeboynz](https://github.com/Animeboynz)) ([#1795](https://github.com/mihonapp/mihon/pull/1795))
- Attempt to fix crash when migrating or removing entries from library ([@FlaminSarge](https://github.com/FlaminSarge)) ([#1828](https://github.com/mihonapp/mihon/pull/1828))

### Removed
- Remove alphabetical category sort option ([@AntsyLich](https://github.com/AntsyLich)) ([#1781](https://github.com/mihonapp/mihon/pull/1781))

### Other
- Add zoned "Current time" to debug info and include year & timezone in logcat output ([@MajorTanya](https://github.com/MajorTanya)) ([#1672](https://github.com/mihonapp/mihon/pull/1672))
- Add application package ID to debug info ([@MajorTanya](https://github.com/MajorTanya)) ([#1847](https://github.com/mihonapp/mihon/pull/1847))

## [v0.17.1] - 2024-12-06
### Changed
- Bump default user agent ([@AntsyLich](https://github.com/AntsyLich)) ([`76dcf90`](https://github.com/mihonapp/mihon/commit/76dcf903403d565056f44c66d965c1ea8affffc3))

### Improved
- Bangumi search now shows the score and summary of a search result ([@MajorTanya](https://github.com/MajorTanya)) ([#1396](https://github.com/mihonapp/mihon/pull/1396))
- Extension repo URLs are now auto-formatted ([@AntsyLich](https://github.com/AntsyLich), [@MajorTanya](https://github.com/MajorTanya)) ([`22d8aad`](https://github.com/mihonapp/mihon/commit/22d8aad598bea8f00f2831779e45a6645392ca0f))

### Fixed
- Fix "currentTab was used multiple times" ([@AntsyLich](https://github.com/AntsyLich)) ([`371c143`](https://github.com/mihonapp/mihon/commit/371c1432e218f6dcf129f05405dceb2cd351c647))
- Fix a rare crash when invoking "Mark previous as read" action ([@AntsyLich](https://github.com/AntsyLich)) ([`f508d10`](https://github.com/mihonapp/mihon/commit/f508d10ad13560d7316df8642bc93fe66c05b9a8))
- Fix long strip images not loading in some old devices ([@AntsyLich](https://github.com/AntsyLich)) ([`06efc3b`](https://github.com/mihonapp/mihon/commit/06efc3b25c5af51f42448af27a269ee459d9093d))
  - Switch to hardware bitmap in reader only if device can handle it ([@AntsyLich](https://github.com/AntsyLich)) ([`e6d96bd`](https://github.com/mihonapp/mihon/commit/e6d96bd348ea5d18a005d6465222ad5f5123103e))
  - Add option to lower the threshold for hardware bitmaps ([@AntsyLich](https://github.com/AntsyLich)) ([`dcddac5`](https://github.com/mihonapp/mihon/commit/dcddac5daaff3ec89c8507c35dc13d345ffdb6d7))
    - Improve hardware bitmap threshold option ([@AntsyLich](https://github.com/AntsyLich)) ([`d6dfd24`](https://github.com/mihonapp/mihon/commit/d6dfd24548eaa05a8c3e478068fe2e08f2ee4473))
  - Always use software bitmap on certain devices ([@MajorTanya](https://github.com/MajorTanya)) ([#1543](https://github.com/mihonapp/mihon/pull/1543))
- Fix crash after removing last category while it's active in library ([@cuong-tran](https://github.com/cuong-tran)) ([#1450](https://github.com/mihonapp/mihon/pull/1450))
- Fix reader transition color scheme in auto background mode ([@cuong-tran](https://github.com/cuong-tran)) ([#1487](https://github.com/mihonapp/mihon/pull/1487))
- Fix app update error notification disappearing ([@cuong-tran](https://github.com/cuong-tran)) ([#1476](https://github.com/mihonapp/mihon/pull/1476))
- Fix browser not opening in some cases in Honor devices ([@AntsyLich](https://github.com/AntsyLich), [@MajorTanya](https://github.com/MajorTanya)) ([#1520](https://github.com/mihonapp/mihon/pull/1520))

## [v0.17.0] - 2024-10-26
### Added
- Option to disable reader zoom out ([@Splintorien](https://github.com/Splintorien)) ([#302](https://github.com/mihonapp/mihon/pull/302))
- Source name and tracker urls to app generated `ComicInfo.xml` file ([@Shamicen](https://github.com/Shamicen)) ([#459](https://github.com/mihonapp/mihon/pull/459))
- Option to migrate in Duplicate entry dialog ([@sirlag](https://github.com/sirlag)) ([#492](https://github.com/mihonapp/mihon/pull/492))
- Upcoming screen to visualize expected update dates ([@sirlag](https://github.com/sirlag)) ([#420](https://github.com/mihonapp/mihon/pull/420))
  - Only show upcoming updates in the future ([@sirlag](https://github.com/sirlag)) ([#606](https://github.com/mihonapp/mihon/pull/606))
  - Add Quantity Badge to Upcoming Screen ([@Animeboynz](https://github.com/Animeboynz), [@AntsyLich](https://github.com/AntsyLich)) ([#1250](https://github.com/mihonapp/mihon/pull/1250))
- Crash screen error message to the top of the crash log generated from that screen ([@FooIbar](https://github.com/FooIbar)) ([#742](https://github.com/mihonapp/mihon/pull/742))
- Support for 7Zip and RAR5 archives ([@FooIbar](https://github.com/FooIbar)) ([#949](https://github.com/mihonapp/mihon/pull/949))
- Extra configuration options to e-ink page flashes ([@sirlag](https://github.com/sirlag)) ([#625](https://github.com/mihonapp/mihon/pull/625))
- 8-bit+ AVIF image support ([@WerctFourth](https://github.com/WerctFourth)) ([#971](https://github.com/mihonapp/mihon/pull/971))
- Smart update dialog message when no predicted released date exists ([@Animeboynz](https://github.com/Animeboynz)) ([#977](https://github.com/mihonapp/mihon/pull/977))
- Option to copy reader panel to clipboard ([@Animeboynz](https://github.com/Animeboynz)) ([#1003](https://github.com/mihonapp/mihon/pull/1003))
- Copy Tracker URL option to tracker sheet ([@mm12](https://github.com/mm12)) ([#1101](https://github.com/mihonapp/mihon/pull/1101))
- A button to exclude all scanlators in exclude scanlators dialog ([@AntsyLich](https://github.com/AntsyLich)) ([`84b2164`](https://github.com/mihonapp/mihon/commit/84b2164787a795f3fd757c325cbfb6ef660ac3a3))
- Open in browser option to reader menu ([@mm12](https://github.com/mm12)) ([#1110](https://github.com/mihonapp/mihon/pull/1110))
  - Reorder reader menu overflow items ([@AntsyLich](https://github.com/AntsyLich)) ([`788235f`](https://github.com/mihonapp/mihon/commit/788235feeca241228eac0561339dd07b5ea0b77d))
- Option to skip downloading duplicate read chapters ([@shabnix](https://github.com/shabnix)) ([#1125](https://github.com/mihonapp/mihon/pull/1125))
- Add confirmation dialog when adding repo via URI ([@Animeboynz](https://github.com/Animeboynz)) ([#1158](https://github.com/mihonapp/mihon/pull/1158))
- Add "show entry" action to download notifications ([@mm12](https://github.com/mm12), [@AntsyLich](https://github.com/AntsyLich)) ([#1159](https://github.com/mihonapp/mihon/pull/1159))
- Option to update trackers when chapter marked as read ([@Animeboynz](https://github.com/Animeboynz), [@AntsyLich](https://github.com/AntsyLich)) ([#1177](https://github.com/mihonapp/mihon/pull/1177), [#1365](https://github.com/mihonapp/mihon/pull/1365), [#1374](https://github.com/mihonapp/mihon/pull/1374))
- Toast to restart app when User-Agent is changed ([@NGB-Was-Taken](https://github.com/NGB-Was-Taken)) ([#1204](https://github.com/mihonapp/mihon/pull/1204))
- Added more profile compilation status (p) ([`c8bb78d`](https://github.com/mihonapp/mihon/commit/c8bb78d91afc2824baaca999f0095559c49d1306))
- Add option to opt out of Analytics and Crashlytics ([@Animeboynz](https://github.com/Animeboynz)) ([#1237](https://github.com/mihonapp/mihon/pull/1237))
  - Rework Firebase setup ([@AntsyLich](https://github.com/AntsyLich)) ([`15e3f28`](https://github.com/mihonapp/mihon/commit/15e3f28aa36bec3c31f212c572ab57ce960cc862))
- Added random library sort ([@jackhamilton](https://github.com/jackhamilton)) ([#1317](https://github.com/mihonapp/mihon/pull/1317))
  - Make sure random library sort is at the bottom ([@AntsyLich](https://github.com/AntsyLich)) ([`2e2c8d3`](https://github.com/mihonapp/mihon/commit/2e2c8d36c1e23bf274c7c19f1242e14b0c7afbc1))
- Confirmation dialog when removing privately installed extensions ([@Animeboynz](https://github.com/Animeboynz), [@AntsyLich](https://github.com/AntsyLich)) ([#1320](https://github.com/mihonapp/mihon/pull/1320))
- Option to backup non-library read entries ([@Animeboynz](https://github.com/Animeboynz), [@jobobby04](https://github.com/jobobby04), [@AntsyLich](https://github.com/AntsyLich)) ([#1324](https://github.com/mihonapp/mihon/pull/1324))

### Changed
- Read archive files from memory instead of temporarily extracting to internal storage ([@FooIbar](https://github.com/FooIbar)) ([#326](https://github.com/mihonapp/mihon/pull/326))
  - Fix dual page split ([@FooIbar](https://github.com/FooIbar)) ([#485](https://github.com/mihonapp/mihon/pull/485))
- Bump default user agent ([@AntsyLich](https://github.com/AntsyLich)) ([`8160b47`](https://github.com/mihonapp/mihon/commit/8160b47ff5fbbd9b32caeb462b5be881fabd3449))
- Wait for sources to be initialized before performing source related tasks ([@jobobby04](https://github.com/jobobby04)) ([`a08e03f`](https://github.com/mihonapp/mihon/commit/a08e03f5cbf3f4e6be1de35f97ef8ebb26a1210e))
- Duplicate entry dialog UI ([@sirlag](https://github.com/sirlag)) ([#492](https://github.com/mihonapp/mihon/pull/492))
- Extension trust system
  - Store extension repo details from `repo.json` in database ([@sirlag](https://github.com/sirlag)) ([#506](https://github.com/mihonapp/mihon/pull/506))
    - Fix extension repo migration not triggering ([@AntsyLich](https://github.com/AntsyLich)) ([`9672ea8`](https://github.com/mihonapp/mihon/commit/9672ea8b1b06f464800e310c96e060ead182f7ca))
    - Refactor the ExtensionRepoService to use DTOs ([@MajorTanya](https://github.com/MajorTanya)) ([#573](https://github.com/mihonapp/mihon/pull/573))
    - Fix extension repo name is used to construct URL instead of baseUrl ([@MajorTanya](https://github.com/MajorTanya)) ([#572](https://github.com/mihonapp/mihon/pull/572))
    - Fix crash with `TypeReference` issue when creating extension repo ([@AntsyLich](https://github.com/AntsyLich)) ([#574](https://github.com/mihonapp/mihon/pull/574), [`e020ae5`](https://github.com/mihonapp/mihon/commit/e020ae5ed558e80742ef0ad8bfa0f69af0959d5a))
      - Fix mishap in [`e020ae5`](https://github.com/mihonapp/mihon/commit/e020ae5ed558e80742ef0ad8bfa0f69af0959d5a) ([@AntsyLich](https://github.com/AntsyLich)) ([`6965e59`](https://github.com/mihonapp/mihon/commit/6965e59a643c67a2bf81b3c69ec70268e5da5797))
    - Backup and Restore ([@Animeboynz](https://github.com/Animeboynz)) ([#1057](https://github.com/mihonapp/mihon/pull/1057))
  - Trust extension by repo ([@AntsyLich](https://github.com/AntsyLich)) ([#570](https://github.com/mihonapp/mihon/pull/570))
- From M2 ripple to M3 ([@FooIbar](https://github.com/FooIbar)) ([#675](https://github.com/mihonapp/mihon/pull/675))
- Increased continue reading button size ([@AntsyLich](https://github.com/AntsyLich), [@Animeboynz](https://github.com/Animeboynz)) ([`e17f70f`](https://github.com/mihonapp/mihon/commit/e17f70f7226ea031fc1f962c9dfea3e404ba53ad))
- Global search "Has result" choice is now sticky ([@AntsyLich](https://github.com/AntsyLich)) ([`5a61ca5`](https://github.com/mihonapp/mihon/commit/5a61ca5535fe0d9e8e7bcb9e665ba2f9cb0cf649))
- Make category backup/restore not dependant on library backup ([@AntsyLich](https://github.com/AntsyLich)) ([`56fb4f6`](https://github.com/mihonapp/mihon/commit/56fb4f62a152e87a71892aa68c78cac51a2c8596))
- Rename backup restore error log file ([@AntsyLich](https://github.com/AntsyLich)) ([`2858ef8`](https://github.com/mihonapp/mihon/commit/2858ef835fec8d7278b1d0cad1b5664104d1e4b0))
- Keyboard type in add extension repo dialog ([@xbjfk](https://github.com/xbjfk)) ([#764](https://github.com/mihonapp/mihon/pull/764))
- Adjust collapse/open animation on manga description ([@AntsyLich](https://github.com/AntsyLich), [@ivaniskandar](https://github.com/ivaniskandar)) ([`1c16fc7`](https://github.com/mihonapp/mihon/commit/1c16fc79c2ac4c4be30308fed84ffb371dab5902))
- Kitsu domain to `kitsu.app` ([@MajorTanya](https://github.com/MajorTanya)) ([#1106](https://github.com/mihonapp/mihon/pull/1106))
- Respect privacy settings in extension update notification ([@Animeboynz](https://github.com/Animeboynz)) ([#1156](https://github.com/mihonapp/mihon/pull/1156))
- Hide keyboard when a Tracker SearchResultItem is clicked ([@Animeboynz](https://github.com/Animeboynz)) ([#1168](https://github.com/mihonapp/mihon/pull/1168))
- Enable 'Split Tall Images' by default ([@Smol-Ame](https://github.com/Smol-Ame)) ([#1185](https://github.com/mihonapp/mihon/pull/1185))
- Ignore "intent://" urls on webview ([@bapeey](https://github.com/bapeey)) ([#1193](https://github.com/mihonapp/mihon/pull/1193))
- Make reader chapter navigator slightly wider on small screens (p) ([#1202](https://github.com/mihonapp/mihon/pull/1202))
- Re-enable fetching chapters list for entries with licenced status ([@Animeboynz](https://github.com/Animeboynz)) ([#1230](https://github.com/mihonapp/mihon/pull/1230))
- Change casing for Extention Repos String ([@Animeboynz](https://github.com/Animeboynz)) ([#1248](https://github.com/mihonapp/mihon/pull/1248))
- Retain remote last chapter read if it's higher than the local one for EnhancedTracker ([@brewkunz](https://github.com/brewkunz)) ([#1301](https://github.com/mihonapp/mihon/pull/1301))
- Adjust expandable fab animation (p) ([`eb6092b`](https://github.com/mihonapp/mihon/commit/eb6092bd0cfa09694985a8bafdd8bbf2815190a1))
- "Invalidate downloads index" to "Reindex downloads" ([@AntsyLich](https://github.com/AntsyLich)) ([`d2afbfe`](https://github.com/mihonapp/mihon/commit/d2afbfe4ede283076aae40633c79c3f90b4390e7))

### Improved
- Reader performance
  - Avoid unnecessary copying when processing reader image ([@FooIbar](https://github.com/FooIbar)) ([#691](https://github.com/mihonapp/mihon/pull/691))
  - Significantly improve performance when loading extremely long images in long strip mode ([@FooIbar](https://github.com/FooIbar)) ([#692](https://github.com/mihonapp/mihon/pull/692))
  - Use `Bitmap.Config.HARDWARE` if possible to improve image loading speed ([@wwww-wwww](https://github.com/wwww-wwww)) ([#687](https://github.com/mihonapp/mihon/pull/687))
  - Improve preloading in long strip mode ([@FooIbar](https://github.com/FooIbar)) ([#1076](https://github.com/mihonapp/mihon/pull/1076))
- Performance when looking up specific files ([@raxod502](https://github.com/raxod502)) ([#728](https://github.com/mihonapp/mihon/pull/728))
- Chapter number parsing ([@Naputt1](https://github.com/Naputt1)) ([`6a80305`](https://github.com/mihonapp/mihon/commit/6a80305d6c572da6c08c0c69f5c25ff26ecf7383))
- Error message on restoring if backup decoding fails ([@vetleledaal](https://github.com/vetleledaal)) ([#1056](https://github.com/mihonapp/mihon/pull/1056))

### Removed
- Legacy download folder names no longer supported ([@AntsyLich](https://github.com/AntsyLich)) ([`e55e5f6`](https://github.com/mihonapp/mihon/commit/e55e5f6f64f872475d370d6ce0c186e2601776e4))
- Remove legacy broken source and history backup ([@AntsyLich](https://github.com/AntsyLich)) ([`518abf0`](https://github.com/mihonapp/mihon/commit/518abf032ccb9bb45d197927be2a5faca4167d29))
- Remove more unnecessary permissions from Firebase dependency ([@AntsyLich](https://github.com/AntsyLich)) ([`02af9b1`](https://github.com/mihonapp/mihon/commit/02af9b1acf9f590d29560bc3fc90d206e8e6e1af))
  - Fix mishap in `02af9b1` ([@AntsyLich](https://github.com/AntsyLich)) ([`f22767d`](https://github.com/mihonapp/mihon/commit/f22767d863a0fa001f93f24092cd5ade87350502))

### Fixed
- Extracting `ComicInfo.xml` from local source archives ([@FooIbar](https://github.com/FooIbar)) ([#325](https://github.com/mihonapp/mihon/pull/325))
- Chapter download indicator ([@ivaniskandar](https://github.com/ivaniskandar)) ([`d8b9a9f`](https://github.com/mihonapp/mihon/commit/d8b9a9f593911569ff2bceb49b4f020978d0d2e1))
- Issues with shizuku in a multi user setup ([@Redjard](https://github.com/Redjard)) ([#494](https://github.com/mihonapp/mihon/pull/494))
- Fix reader page image not being decoded until it's visible ([@FooIbar](https://github.com/FooIbar)) ([#563](https://github.com/mihonapp/mihon/pull/563))
- Reader chapter progress slider visuals ([@FooIbar](https://github.com/FooIbar)) ([#674](https://github.com/mihonapp/mihon/pull/674))
- Extension being marked as not installed instead of untrusted after updating with private installer ([@AntsyLich](https://github.com/AntsyLich)) ([`2114514`](https://github.com/mihonapp/mihon/commit/21145144cdf550aa775047603e06e261951ebc42))
- Extension update counter not updating due to extension being marked as untrusted ([@AntsyLich](https://github.com/AntsyLich)) ([`2114514`](https://github.com/mihonapp/mihon/commit/21145144cdf550aa775047603e06e261951ebc42))
- `Key "extension-XXX-YYY" was already used` crash ([@AntsyLich](https://github.com/AntsyLich)) ([`2114514`](https://github.com/mihonapp/mihon/commit/21145144cdf550aa775047603e06e261951ebc42))
- Navigation layout tap zones shifting after zooming out in webtoon readers ([@FooIbar](https://github.com/FooIbar)) ([#767](https://github.com/mihonapp/mihon/pull/767))
- Some extension not loading due to missing classes ([@AwkwardPeak7](https://github.com/AwkwardPeak7)) ([#783](https://github.com/mihonapp/mihon/pull/783))
- Theme colors in accordance to upstream changes ([@CrepeTF](https://github.com/CrepeTF), [@AntsyLich](https://github.com/AntsyLich)) ([#766](https://github.com/mihonapp/mihon/pull/766), [#963](https://github.com/mihonapp/mihon/pull/963), [#976](https://github.com/mihonapp/mihon/pull/976), [9a34ace](https://github.com/mihonapp/mihon/commit/9a34ace09c66274e6c2b3f9446058a0fa99d4bd0))
- Crash when requesting folder access on non-conforming devices ([@mainrs](https://github.com/mainrs)) ([#726](https://github.com/mihonapp/mihon/pull/726))
- Fix unexpected skips in strong skipping mode ([@FooIbar](https://github.com/FooIbar)) ([#940](https://github.com/mihonapp/mihon/pull/940))
- Bugged color for Date/Scanlator in chapter list for read chapters ([@ivaniskandar](https://github.com/ivaniskandar)) ([`15d9992`](https://github.com/mihonapp/mihon/commit/15d999229fcce865001d5fa77d0163e6e80e38db))
- Categories having same `order` after restoring backup ([@Cologler](https://github.com/Cologler)) ([`119bcbf`](https://github.com/mihonapp/mihon/commit/119bcbf8ed2415664922ea77fadf0da1165d1732))
- Filter by "Tracking" temporarily stuck after signing out of tracker ([@AntsyLich](https://github.com/AntsyLich)) ([#987](https://github.com/mihonapp/mihon/pull/987))
  - Fix login prompts despite being logged in to trackers in Manga screen ([@AntsyLich](https://github.com/AntsyLich)) ([`cbcd8bd`](https://github.com/mihonapp/mihon/commit/cbcd8bd6682023f728568f2b44da26124618aed7))
- JXL image downloading and loading ([@FooIbar](https://github.com/FooIbar)) ([#993](https://github.com/mihonapp/mihon/pull/993))
- Crash when using `%` in category name ([@Animeboynz](https://github.com/Animeboynz), [@FooIbar](https://github.com/FooIbar)) ([#1030](https://github.com/mihonapp/mihon/pull/1030))
- Fix item disappearing when fast scrolling ([@cuong-tran](https://github.com/cuong-tran)) ([#1035](https://github.com/mihonapp/mihon/pull/1035))
- Library is backed up while being disabled ([@AntsyLich](https://github.com/AntsyLich)) ([`56fb4f6`](https://github.com/mihonapp/mihon/commit/56fb4f62a152e87a71892aa68c78cac51a2c8596))
- Crash on list with only sticky header ([@cuong-tran](https://github.com/cuong-tran)) ([#1083](https://github.com/mihonapp/mihon/pull/1083))
- Crash when trying to clear cookies of some source ([@FooIbar](https://github.com/FooIbar)) ([#1084](https://github.com/mihonapp/mihon/pull/1084))
- MAL search results not showing start dates ([@MajorTanya](https://github.com/MajorTanya)) ([#1098](https://github.com/mihonapp/mihon/pull/1098))
- Android SDK 35 API collision ([@AntsyLich](https://github.com/AntsyLich)) ([`fdb9617`](https://github.com/mihonapp/mihon/commit/fdb96179c6373eb0a8e7d6daea671a315d5ce5f0))
- Manga next update calculation when considering custom fetch interval ([@cuong-tran](https://github.com/cuong-tran)) ([#1206](https://github.com/mihonapp/mihon/pull/1206))
- WheelPicker Manual Input ([@Animeboynz](https://github.com/Animeboynz)) ([#1209](https://github.com/mihonapp/mihon/pull/1209))
- EnhancedTracker not auto binding when adding manga to library ([@brewkunz](https://github.com/brewkunz)) ([#1298](https://github.com/mihonapp/mihon/pull/1298))
- Step count in settings slider ([@abdurisaq](https://github.com/abdurisaq)) ([#1356](https://github.com/mihonapp/mihon/pull/1356))
- Freezing in some screens due to blocking call ([@cuong-tran](https://github.com/cuong-tran)) ([#1364](https://github.com/mihonapp/mihon/pull/1364))
- Crash when removing non-existent tracked entry from tracker ([@cuong-tran](https://github.com/cuong-tran)) ([#1380](https://github.com/mihonapp/mihon/pull/1380))

### Other
- Code cleanup
  - Minor refactor of theming when expressions ([@MajorTanya](https://github.com/MajorTanya)) ([#396](https://github.com/mihonapp/mihon/pull/396))
  - Inside `WorkerInfoScreen` ([@AntsyLich](https://github.com/AntsyLich)) ([`5aec8f8`](https://github.com/mihonapp/mihon/commit/5aec8f8018236a38106483da08f9cbc28261ac9b))
  - Inside `ChapterDownloadIndicator`, `MangaChapterListItem` ([@AntsyLich](https://github.com/AntsyLich)) ([`b7e091d`](https://github.com/mihonapp/mihon/commit/b7e091d5d039e00cababc7daf555280df6cf9c03))
  - MangaCoverFetcher ([@ivaniskandar](https://github.com/ivaniskandar)) ([`1365695`](https://github.com/mihonapp/mihon/commit/13656959ae0606736f6ca9eb62699dc23e467c2f))
- Cleanup `LibraryScreenModel` `LibraryMap.applySort` and some more ([@AntsyLich](https://github.com/AntsyLich)) ([`2beb89d`](https://github.com/mihonapp/mihon/commit/2beb89d53163a6d288f8acdebe0f5d26fea8ab3e))
- Address `overridePendingTransition` deprecation ([@MajorTanya](https://github.com/MajorTanya)) ([#410](https://github.com/mihonapp/mihon/pull/410))
- Prioritize extension classes and files over app ([@beer-psi](https://github.com/beer-psi)) ([#433](https://github.com/mihonapp/mihon/pull/433))
- Use compose pager implementation ([@ivaniskandar](https://github.com/ivaniskandar)) ([`84984ef`](https://github.com/mihonapp/mihon/commit/84984ef7e1d7242924120cd2f171cb9dd75bc916))
- Switch to coil3 from coil2 ([@ivaniskandar](https://github.com/ivaniskandar)) ([`f72b6e4`](https://github.com/mihonapp/mihon/commit/f72b6e4d7c1f2f93d705402e4d80c94160bef54d))
  - Fix GIF not playing ([@jobobby04](https://github.com/jobobby04)) ([`59bedb3`](https://github.com/mihonapp/mihon/commit/59bedb33ff59ad5db1df2e93567a2266fb63eacc))
- Accommodate db for sync support ([@kaiserbh](https://github.com/kaiserbh)) ([#450](https://github.com/mihonapp/mihon/pull/450))
- Fix webtoon last visible item position calculation ([@FooIbar](https://github.com/FooIbar)) ([#562](https://github.com/mihonapp/mihon/pull/562))
- Migrate from `com.google.accompanist:accompanist-webview` to `io.github.kevinnzou:compose-webview` ([@sirlag](https://github.com/sirlag)) ([#569](https://github.com/mihonapp/mihon/pull/569))
- Rewrite migrations ([@ghostbear](https://github.com/ghostbear)) ([#577](https://github.com/mihonapp/mihon/pull/577))
  - Further improve migration ([@ghostbear](https://github.com/ghostbear)) ([#588](https://github.com/mihonapp/mihon/pull/588))
  - Fix migrations not running ([@ghostbear](https://github.com/ghostbear)) ([#604](https://github.com/mihonapp/mihon/pull/604))
  - Fix MigratorTest after updating to Kotlin 2 ([@cuong-tran](https://github.com/cuong-tran)) ([#896](https://github.com/mihonapp/mihon/pull/896))
  - Add MigratorTest to build script ([@cuong-tran](https://github.com/cuong-tran)) ([#896](https://github.com/mihonapp/mihon/pull/896))
  - Fix UI freeze after migration ([@AntsyLich](https://github.com/AntsyLich)) ([`3f1d28c`](https://github.com/mihonapp/mihon/commit/3f1d28c3833e6b868152149ed02b3fb8c54eccef))
  - Fix some migrations never running ([@MajorTanya](https://github.com/MajorTanya), [@AntsyLich](https://github.com/AntsyLich)) ([#1030](https://github.com/mihonapp/mihon/pull/1030))
- Add ProGuard rule to keep `mihon` namespace classes ([@MajorTanya](https://github.com/MajorTanya)) ([#605](https://github.com/mihonapp/mihon/pull/605))
- Use gradle plugins to share build configuration instead of subprojects ([@AntsyLich](https://github.com/AntsyLich)) ([`e448e40`](https://github.com/mihonapp/mihon/commit/e448e40406e8d9916120a278e42829a6f1b25a7a))
- Remove dependency on compose material 2 components ([@AntsyLich](https://github.com/AntsyLich)) ([`fb94230`](https://github.com/mihonapp/mihon/commit/fb9423028eb017c110cb805f2d0601e5b02e50f9))
- Upload PR build artifacts to GitHub ([@FooIbar](https://github.com/FooIbar)) ([#941](https://github.com/mihonapp/mihon/pull/941))
- Refactor archive support with libarchive ([@FooIbar](https://github.com/FooIbar)) ([#949](https://github.com/mihonapp/mihon/pull/949))
  - Add safeguard to prevent ArchiveInputStream from being closed twice ([@null2264](https://github.com/null2264)) ([#967](https://github.com/mihonapp/mihon/pull/967))
  - Move archive related code to :core:archive ([@AntsyLich](https://github.com/AntsyLich)) ([`bd7b354`](https://github.com/mihonapp/mihon/commit/bd7b35419861df6d426d6ec0a188391910d0f615))
- Replace detekt with ktlint via spotless ([@AntsyLich](https://github.com/AntsyLich)) ([#1130](https://github.com/mihonapp/mihon/pull/1130), [#1136](https://github.com/mihonapp/mihon/pull/1136), [#1138](https://github.com/mihonapp/mihon/pull/1138))
  - Refrain from running spotless on weblate files ([@AntsyLich](https://github.com/AntsyLich)) ([`32d2c2a`](https://github.com/mihonapp/mihon/commit/32d2c2ac1bc224cbda2f09a4023d7d120ea0e954))
- Use feature flags in compose compiler plugin ([@AntsyLich](https://github.com/AntsyLich)) ([`8f9a325`](https://github.com/mihonapp/mihon/commit/8f9a325895bb7b94c2ec92dd969094fc30b3b5e2))
- PagerPageHolder: lazy init loading indicator ([@AntsyLich](https://github.com/AntsyLich), [@ivaniskandar](https://github.com/ivaniskandar)) ([`a45eb5e`](https://github.com/mihonapp/mihon/commit/a45eb5e5288159dbbbbb5f92140ce0dd32a8f3ab))
- Collect MangaScreen state with lifecycle ([@AntsyLich](https://github.com/AntsyLich), [@ivaniskandar](https://github.com/ivaniskandar)) ([`03eb756`](https://github.com/mihonapp/mihon/commit/03eb756ecba0692d88d3a76254afc4c157fa225b))
- Add stable marker to Manga data class ([@AntsyLich](https://github.com/AntsyLich), [@ivaniskandar](https://github.com/ivaniskandar)) ([`03eb756`](https://github.com/mihonapp/mihon/commit/03eb756ecba0692d88d3a76254afc4c157fa225b))
- Use DTOs to parse tracking API responses ([@MajorTanya](https://github.com/MajorTanya)) ([#1103](https://github.com/mihonapp/mihon/pull/1103))
  - Fix Kitsu ratingTwenty being typed as String ([@MajorTanya](https://github.com/MajorTanya)) ([#1191](https://github.com/mihonapp/mihon/pull/1191))
  - Fix Kitsu `synopsis` nullability ([@MajorTanya](https://github.com/MajorTanya)) ([#1233](https://github.com/mihonapp/mihon/pull/1233))
  - Fix AniList `ALSearchItem.status` nullibility ([@Secozzi](https://github.com/Secozzi)) ([#1297](https://github.com/mihonapp/mihon/pull/1297))
- Migrate some classpaths to gradle plugins ([@AntsyLich](https://github.com/AntsyLich)) ([`fc1c804`](https://github.com/mihonapp/mihon/commit/fc1c804bfda1d76c0399bbb6214e75b3def951cc))
- Add crashlytics to standard builds ([@AntsyLich](https://github.com/AntsyLich)) ([`3c611b9`](https://github.com/mihonapp/mihon/commit/3c611b95fb79e5ac972019b76c7b24f46a3087fd))
- Switch to stable compose ([@AntsyLich](https://github.com/AntsyLich)) ([`2baffa6`](https://github.com/mihonapp/mihon/commit/2baffa62cade1abd978d5fd03151b47fc87fd31e))
- Switch from inorichi injekt to kohesive Injekt ([@AntsyLich](https://github.com/AntsyLich)) ([#1205](https://github.com/mihonapp/mihon/pull/1205))
  - Use custom injekt register with inorichi patch ([@AntsyLich](https://github.com/AntsyLich)) ([`83fd474`](https://github.com/mihonapp/mihon/commit/83fd4746eda1b99f35292b0c2211e606a421b3eb))
- Use TextFieldState in BasicTextField where applicable (p) ([#1201](https://github.com/mihonapp/mihon/pull/1201))
- Bump NDK version ([@AntsyLich](https://github.com/AntsyLich)) ([#1203](https://github.com/mihonapp/mihon/pull/1203))
- Move firebase permission removal to standard flavor ([@AntsyLich](https://github.com/AntsyLich)) ([`be671b4`](https://github.com/mihonapp/mihon/commit/be671b42cefd70180644e01bb065a18cb7701bf9))
- Adjust distinct checker in WidgetManager and run on default dispatcher (p) ([`9b8ab6a`](https://github.com/mihonapp/mihon/commit/9b8ab6acc25a5f99c9c5eebf9cc250975931c57c))
- Update resources exclusion rules (p) ([`481cfed`](https://github.com/mihonapp/mihon/commit/481cfedf08576cecfbb35616837bd8f627d8f959))
- Bump compile sdk to 35 (p) ([`37419cd`](https://github.com/mihonapp/mihon/commit/37419cdc26c2b5c4f8583fc2ba439b08fab42856))
- ChapterNavigator: dispatch page change only when needed (p) ([`f84d9a0`](https://github.com/mihonapp/mihon/commit/f84d9a08b4af768b1e9920c43cc445c86f5427fc))
- Remove usage of deprecated accompanist SystemUiController ([@AntsyLich](https://github.com/AntsyLich)) ([`2ba3f06`](https://github.com/mihonapp/mihon/commit/2ba3f0612c08c7021fed2f6d96cd538da2f34a13))
- Run PR check when base strings are changed ([@AntsyLich](https://github.com/AntsyLich)) ([`4051f18`](https://github.com/mihonapp/mihon/commit/4051f180a2e36e8a2cde6c55f0bea7952fdc4704))
  - Fix PR build check ([@AntsyLich](https://github.com/AntsyLich)) ([`9503082`](https://github.com/mihonapp/mihon/commit/9503082d44b5bd868ee1bfc42741dc978d1d9047))
- Cleanup .gitignore files ([@AntsyLich](https://github.com/AntsyLich)) ([`afa5002`](https://github.com/mihonapp/mihon/commit/afa50029882655af8d5eea40aed7644fce4564d8))
- Pass uncaught exception to default handler in GlobalExceptionHandler (so it's reported to crashlytics) ([@AntsyLich](https://github.com/AntsyLich)) ([`f3a2f56`](https://github.com/mihonapp/mihon/commit/f3a2f566c8a09ab862758ae69b43da2a2cd8f1db))

## [v0.16.5] - 2024-04-09
### Added
- Relative date for up to a week in the future ([@sirlag](https://github.com/sirlag)) ([#415](https://github.com/mihonapp/mihon/pull/415))
- Advance setting to install custom color profiles ([@wwww-wwww](https://github.com/wwww-wwww)) ([#523](https://github.com/mihonapp/mihon/pull/523))

### Changed
- Permanently enable 32-bit color mode ([@wwww-wwww](https://github.com/wwww-wwww)) ([#523](https://github.com/mihonapp/mihon/pull/523))

### Fixed
- Wrong dates in Updates and History tab due to time zone issues ([@sirlag](https://github.com/sirlag)) ([#402](https://github.com/mihonapp/mihon/pull/402))
  - Fix extra date header introduced by parent PR ([@sirlag](https://github.com/sirlag)) ([#415](https://github.com/mihonapp/mihon/pull/415))
  - Fix build time in about screen displayed in UTC ([@AntsyLich](https://github.com/AntsyLich)) ([`aed53d3`](https://github.com/mihonapp/mihon/commit/aed53d3bdc85ce0e899fbb90b9f9cad0f1b86480))
- App infinitely retries tracker update instead of failing after 3 tries ([@MajorTanya](https://github.com/MajorTanya)) ([#411](https://github.com/mihonapp/mihon/pull/411))
- Crash on Pixel devices (was introduced due to compose update) ([@AntsyLich](https://github.com/AntsyLich)) ([`ab06720`](https://github.com/mihonapp/mihon/commit/ab067209661eceefc04c65f6bdbfcaa8a1264651))
- Crash when opening some heif/heic images ([@az4521](https://github.com/az4521)) ([#466](https://github.com/mihonapp/mihon/pull/466))
- Crash when putting app in background while track date selection dialog is open ([@ivaniskandar](https://github.com/ivaniskandar)) ([`c348fac`](https://github.com/mihonapp/mihon/commit/c348fac78fac479fb123bd617c01c78b9ca851d5))
- Dates for saved images not following the specification (fixes date issue mainly on Samsung devices) ([@MajorTanya](https://github.com/MajorTanya)) ([#552](https://github.com/mihonapp/mihon/pull/552))
- Colors getting distorted when opening CMYK jpeg images ([@wwww-wwww](https://github.com/wwww-wwww)) ([#523](https://github.com/mihonapp/mihon/pull/523))

## [v0.16.4] - 2024-02-27
### Changed
- Don't include custom user agent for MAL (circumvents MAL block) ([@AntsyLich](https://github.com/AntsyLich)) ([`085ad8d`](https://github.com/mihonapp/mihon/commit/085ad8d44637c375a8ed24aba3a6f75f5b0cc9ee))

## [v0.16.3] - 2024-01-30
### Added
- Copy extension debug info when clicking logo or name in the extension details screen ([@MajorTanya](https://github.com/MajorTanya)) ([#271](https://github.com/mihonapp/mihon/pull/271))

### Changed
- Hide display cutoff setting in reader settings sheet if fullscreen is disabled ([@Riztard](https://github.com/Riztard)) ([#241](https://github.com/mihonapp/mihon/pull/241))
- Library update error filename to `mihon_update_errors.txt` from `tachiyomi_update_errors.txt` ([@mjishnu](https://github.com/mjishnu)) ([#253](https://github.com/mihonapp/mihon/pull/253))

### Fixed
- Bottom sheet UI issues on non-tablet devices ([@theolm](https://github.com/theolm)) ([#182](https://github.com/mihonapp/mihon/pull/182))
- Crash when switching screen while a list is scrolling ([@theolm](https://github.com/theolm)) ([#272](https://github.com/mihonapp/mihon/pull/272))
- Newly installed extensions not being recognized by Mihon ([@AwkwardPeak7](https://github.com/AwkwardPeak7)) ([#275](https://github.com/mihonapp/mihon/pull/275))
- Failing to refresh MAL token being inferred as token expiration ([@AntsyLich](https://github.com/AntsyLich)) ([`0f4de03`](https://github.com/mihonapp/mihon/commit/0f4de03d7a77b52490dc9a95e96a308b93b26e4f))

### Other
- Add `detekt` (kotlin code analyzer) to the project ([@theolm](https://github.com/theolm)) ([#216](https://github.com/mihonapp/mihon/pull/216))

## [v0.16.2] - 2024-01-28
### Changed
- Backup now contains scanlator filter of a series ([@jobobby04](https://github.com/jobobby04)) ([#166](https://github.com/mihonapp/mihon/pull/166))
- App icon scaling ([@AntsyLich](https://github.com/AntsyLich)) ([`26815c7`](https://github.com/mihonapp/mihon/commit/26815c7356111394665467c1e81255ac9ee33c1a))
- Tracker OAuth client to Mihon's (fixes login issue for Shikimori tracker) ([@AntsyLich](https://github.com/AntsyLich)) ([`e3f33e2`](https://github.com/mihonapp/mihon/commit/e3f33e24f5e928ac8a85d1f500fd42d4715fc6b5))
- Tracker user agents ([@AntsyLich](https://github.com/AntsyLich), [@kitsumed](https://github.com/kitsumed)) ([`e3f33e2`](https://github.com/mihonapp/mihon/commit/e3f33e24f5e928ac8a85d1f500fd42d4715fc6b5))
- Crash log filename to `mihon_crash_logs.txt` from `tachiyomi_crash_logs.txt` ([@MajorTanya](https://github.com/MajorTanya)) ([#234](https://github.com/mihonapp/mihon/pull/234))
- Don't try to refresh MAL token after refresh token expires ([@AntsyLich](https://github.com/AntsyLich)) ([`32188f9`](https://github.com/mihonapp/mihon/commit/32188f9f65009a18250674ef1bd6e57d351c1fba))

### Fixed
- "Flash screen on page change" making the screen full black ([@AntsyLich](https://github.com/AntsyLich)) ([`38d6ab8`](https://github.com/mihonapp/mihon/commit/38d6ab80ce868707829dbc81de4170afe3c2f2a5))
- Faulty MangaUpdates score in database ([@AntsyLich](https://github.com/AntsyLich)) ([`a024218`](https://github.com/mihonapp/mihon/commit/a024218410953a389b8af4880fa7ae6cc30124a2))
- Updating extension not reflecting correctly ([@AntsyLich](https://github.com/AntsyLich)) ([`cb06898`](https://github.com/mihonapp/mihon/commit/cb068984303f811692531bf6f14902ae118d8ac7))
- Inconsistent button height in "Data and storage" for some languages ([@theolm](https://github.com/theolm)) ([#202](https://github.com/mihonapp/mihon/pull/202))
- Chapter not being marked as read locally when refreshing Enhanced Trackers ([@Secozzi](https://github.com/Secozzi)) ([#219](https://github.com/mihonapp/mihon/pull/219))

### Other
- Make `last_modified_at` field in database be `0` on insert ([@kaiserbh](https://github.com/kaiserbh)) ([#113](https://github.com/mihonapp/mihon/pull/113))
- Remove usage of `.not()` where possible in code ([@AntsyLich](https://github.com/AntsyLich)) ([`3940740`](https://github.com/mihonapp/mihon/commit/39407407f282dbb7fa972b12053c26b3e3bd66d8))
- Use type-safe project accessors ([@theolm](https://github.com/theolm)) ([#194](https://github.com/mihonapp/mihon/pull/194))
- Legacy tracker model properties now has the same type as the domain ones ([@AntsyLich](https://github.com/AntsyLich)) ([#245](https://github.com/mihonapp/mihon/pull/245))

## [v0.16.1] - 2024-01-18
### Changed
- Branding to Mihon (for references we missed) ([@AntsyLich](https://github.com/AntsyLich)) ([`6539406`](https://github.com/mihonapp/mihon/commit/653940613d661eb371aab3b3c3a8181e4e308c43))
- Preview builds are now called Beta builds ([@AntsyLich](https://github.com/AntsyLich)) ([`3c3a1cd`](https://github.com/mihonapp/mihon/commit/3c3a1cd448ab1f653ddd12b2afe0cba38968d1b9))

### Fixed
- App icon not following the [specification](https://developer.android.com/develop/ui/views/launch/icon_design_adaptive) ([@AntsyLich](https://github.com/AntsyLich)) ([`1849715`](https://github.com/mihonapp/mihon/commit/18497154183356bb0d469b27827f9f7d6b7a3130))
- MangaUpdates default score being set to -1.0 ([@AntsyLich](https://github.com/AntsyLich)) ([`99fd273`](https://github.com/mihonapp/mihon/commit/99fd2731f5d9d374700e89fa67d4d5bf611bbafa))

## [v0.16.0] - 2024-01-16
### Changed
- Branding to Mihon ([@AntsyLich](https://github.com/AntsyLich))
- Minimum supported Android version to 8 ([@AntsyLich](https://github.com/AntsyLich)) ([`dfb3091`](https://github.com/mihonapp/mihon/commit/dfb3091e380dda3e9bfb64bf5c9a685cf3a03d0e))

[unreleased]: https://github.com/mihonapp/mihon/compare/v0.20.0...main
[v0.20.0]: https://github.com/mihonapp/mihon/compare/v0.19.9...v0.20.0
[v0.19.9]: https://github.com/mihonapp/mihon/compare/v0.19.8...v0.19.9
[v0.19.8]: https://github.com/mihonapp/mihon/compare/v0.19.7...v0.19.8
[v0.19.7]: https://github.com/mihonapp/mihon/compare/v0.19.6...v0.19.7
[v0.19.6]: https://github.com/mihonapp/mihon/compare/v0.19.5...v0.19.6
[v0.19.5]: https://github.com/mihonapp/mihon/compare/v0.19.4...v0.19.5
[v0.19.4]: https://github.com/mihonapp/mihon/compare/v0.19.3...v0.19.4
[v0.19.3]: https://github.com/mihonapp/mihon/compare/v0.19.2...v0.19.3
[v0.19.2]: https://github.com/mihonapp/mihon/compare/v0.19.1...v0.19.2
[v0.19.1]: https://github.com/mihonapp/mihon/compare/v0.19.0...v0.19.1
[v0.19.0]: https://github.com/mihonapp/mihon/compare/v0.18.0...v0.19.0
[v0.18.0]: https://github.com/mihonapp/mihon/compare/v0.17.1...v0.18.0
[v0.17.1]: https://github.com/mihonapp/mihon/compare/v0.17.0...v0.17.1
[v0.17.0]: https://github.com/mihonapp/mihon/compare/v0.16.5...v0.17.0
[v0.16.5]: https://github.com/mihonapp/mihon/compare/v0.16.4...v0.16.5
[v0.16.4]: https://github.com/mihonapp/mihon/compare/v0.16.3...v0.16.4
[v0.16.3]: https://github.com/mihonapp/mihon/compare/v0.16.2...v0.16.3
[v0.16.2]: https://github.com/mihonapp/mihon/compare/v0.16.1...v0.16.2
[v0.16.1]: https://github.com/mihonapp/mihon/compare/v0.16.0...v0.16.1
[v0.16.0]: https://github.com/mihonapp/mihon/compare/a9c7cbf...v0.16.0
