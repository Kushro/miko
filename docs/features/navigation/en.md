# Navigation

**English** · [Español](./es.md) · [Documentation](../../README.md)

Choose a tab layout in **Settings → Appearance → Navigation bar**. The same preset
controls the bottom bar on phones and the navigation rail on tablets.

**Bar or rail (F-33).** Besides the tablet layout, any window at least 600 dp wide (a phone or
a split tablet in landscape) shows the rail when "Tablet UI" is Automatic, provided every
destination fits its height at the current font size (`useNavigationRail`, `NavRailRule.kt`).
"Never" keeps the bar. Only the navigation follows this rule; two-pane layouts and sheets still
use `isTabletUi()`.

| Preset | Shown as | Order |
|---|---|---|
| `STANDARD` (default on fresh installs) | Standard | Library, Updates, History, Browse, More |
| `MIHON` | Legacy | Library, Updates, History, Browse, Moments, More |
| `KOTATSU` | History first | History, Library, Browse, Updates, Moments, More |
| `COMPACT` | Compact | Library, Browse, Moments, More |
| `CUSTOM` (previous default) | Custom | MIHON order, with optional Updates and History |

The enum names are internal; the dialog names presets by behaviour, not by other apps.
Each layout is one radio row with its name on the first line and its tabs on the second,
8 dp apart (`NavPresetPreferenceWidget`); the settings row shows the name only.
`STANDARD` keeps the bar at five destinations, the Material 3 maximum, so labels still
fit at large font sizes. Moments moves to the first row of More, one tap away.

Only CUSTOM uses the inherited Updates/History visibility switches. The first tab
is the home destination and the target of Back. Library search still opens Library.
If a preset change hides the selected tab, Miko selects the home tab.

Hidden Updates/History remain accessible from More, notifications and shortcuts.
They open as pushed screens when absent from the bar. Moments appears before More
in every preset except `STANDARD`, where it is the first row of More. Its internal
identifier remains `NavTabId.FAVORITES`.

## Navigation styles

The preset decides which tabs you get; **Settings → Appearance → Buttons and navigation →
Navigation** decides how they are drawn. Every style uses the preset's destinations, order and
badges (Updates count, extension updates), works on phones and wide windows, and is hidden in the
reader (its own activity), in selection mode and while the keyboard is open. The dialog shows a
live sketch of each style with your options; the options of the chosen style appear under the row.

| Style | What it does | Options |
|---|---|---|
| `CLASSIC` · Classic | Exactly the previous navigation: bottom bar on phones, rail on wide windows (rule above) | none |
| `EDGE_TAB` · Edge tab (2A) | A tab on the edge (48 × 96 dp touch area) opens the expanded rail as a modal layer; Back or a tap outside closes it | Side; hold and drag the tab along the edge (remembered per orientation); "Tab animation": a nudge three times per visit, until it was opened 5 times |
| `COLLAPSIBLE_RAIL` · Collapsible rail (2B) | 56 dp icons-only rail with a menu button that opens the same modal rail with labels; tooltip on hold | "Show labels in the rail" (80 dp) |
| `FLOATING_TOOLBAR` · Floating bar (2C) | Floating toolbar with every destination, the current one named; shrinks to a pill when scrolling down, comes back on scroll up or a tap | Left / Center / Right; "Shrink while scrolling" |
| `SHORT_BAR` · Short bar (2D) | 64 dp bar; icon beside the name on windows ≥ 600 dp, above it on phones; hides when scrolling down | "Hide while scrolling" |
| `FAB_MENU` · Section button (2E) | A round 56 dp button with an icon only; pulses once the first time it shows; opens a staggered menu of destinations | Center / Bottom left / Bottom right / Free; "Button icon": Miko / Umbrella / Current section |

**Button icon (2E).** `pref_nav_fab_icon` (`NavFabIcon`, default `MIKO`) picks what the collapsed
button shows: the Miko torii mark (`R.drawable.ic_komikku`, a single filled path tinted with the
button's content colour and drawn about twice the glyph size, because the launcher vector pads the
torii for the adaptive-icon safe zone), Material's umbrella (`Icons.Filled.Umbrella` from
material-icons-extended) or the current section's own icon. The button never shows the section
name; TalkBack still reads it ("Navigation, Library. Collapsed"). With the Miko mark or the umbrella
the current section's badge number has nowhere to go, so it lights the badge dot as well
(`showsFabBadgeDot`). The style preview in the Navigation dialog draws the chosen icon. The
first time the button shows on the home screen its icon swells once and springs back, the hint that
it opens something; it replaces the old waving dots and is skipped with "Remove animations".

**Edge tab at rest (2A). Only a 12 dp sliver shows, narrower than the 16 dp start padding of list
rows, so it never sits over their icons; it grows to the annex's 24 dp tab with its arrow while
touched, dragged or nudging, and stays 24 dp while TalkBack is on (`edgeTabWidthDp`).

**Free position (2E).** Hold the button, then drag it. It moves only inside the lower band
(`freeFabArea`): the lower half of the window, never higher than the top app bar plus a tab row
(64 + 48 dp), inside the safe-drawing and system-gesture insets, so it cannot cover screen controls
such as Explore's tabs or search field. On release it snaps to the nearest of five zones: the
bottom corners, the bottom centre and the middle of each side edge within the band (`NavFabZone`).
The zone is stored per orientation as fractions of the band (`pref_nav_fab_free_portrait` /
`_landscape`, "x,y"), so it survives rotation and other screen sizes. Values saved by 1.4.0 at the
top are clamped when read (`NavFabZone.clamp`): a top corner becomes the middle of its side, the
top centre the bottom centre. The menu opens upwards (Material 3 `FloatingActionButtonMenu`) and
may rise up to the top app bar over its scrim; it is always clamped to the screen. TalkBack offers
"Move to the other side".
When a tab shows its own floating action button on the same side, the button moves to the other
bottom corner (`avoidOwnFab`, fed by the tabs' `Scaffold`).

**Lists are never covered.** The floating styles (2C, and 2E on the bottom edge) give the tabs'
`Scaffold`s an extra bottom inset (`LocalFloatingNavBottomInset`: 96 dp and 88 dp) in every
orientation, so lists, FABs and snackbars end above them; a short list that does not scroll still
ends above the toolbar, and a long one scrolls its last row clear. Every top-level destination
passes that padding to its list (Library pager, Updates, History, Explore through `TabbedScreen`,
More). 2B and 2D take their room in the layout.

**Badges.** Every item shows its badge as the classic bar does (`rememberNavBadge`). Where only the
current destination is visible (the collapsed 2E button, the shrunk 2C pill) a small dot says
that another destination has one, and TalkBack reads it after the name ("Navigation, Library.
Updates, 3 new chapters", `navSummaryDescription`).

**Hidden.** All styles hide in the reader (another activity), in selection mode (the tabs call
`HomeScreen.showBottomNav(false)`, which also covers the catalog's add button in the Feed tab; the
catalog itself is a pushed screen without navigation) and with the keyboard open; an open 2A/2B
modal rail closes at the same time.

**Accessibility and motion.** Every target is at least 48 dp. 2C and 2D never collapse while
TalkBack is on. With "Remove animations" there is no nudge and no 2E pulse, and the rest cuts. The
edge tab reads "Open navigation. You're in Library" and has "Move up/down" actions; only its own
touch area is a system-gesture exclusion rect, and a tap opens it, so the back gesture is kept.

**Defaults.** Fresh installs start with `FAB_MENU` at the center. `NavStyleLegacyDefaultMigration`
(version 5, the first versionCode after 1.3.0) writes `CLASSIC` on upgrades that never chose a
style; the release must raise `versionCode` to 5 or more for it to run.

## Default on fresh installs and upgrades

`pref_bottom_nav_preset` defaults to `DEFAULT_NAV_PRESET` (`STANDARD`), which only
fresh installs see. `NavPresetLegacyDefaultMigration` (version 4, the first versionCode
after 1.2.0) runs only on upgrades: when the preference was never set, it writes the old
default `CUSTOM`, so the bar does not change under existing users. A preset the user
picked is never rewritten. Version-gated migrations do not run on fresh installs, and
they do not run when the versionCode stays the same, so a reinstall of a build with
the same versionCode over 1.2.0 shows `STANDARD`.

## Updates label

The Updates tab, its screen title and its More row use `MKMR.strings.label_updates_tab`:
"Updates" in English, "Novedades" in Spanish. The inherited `label_recent_updates`
("Actualizaciones") still names the notification channel and the Discord status.
The Browse feed sub-tab, its settings group and its dialogs use
`MKMR.strings.browse_feed_label` ("Feed" / "Portada") instead of SY's `feed`, whose
Spanish text is also "Novedades". The other feed texts (empty state, add/delete dialogs,
settings rows, sort, limit toast, saved-search hint) use `MKMR` `browse_feed_*` keys.

## Shortcuts and appearance

The launcher has a Moments shortcut after Browse. It selects `FavoritesTab`, or pushes
`FavoritesScreen` when the preset leaves Moments off the bar.
Launchers limited to four shortcuts may hide this fifth entry. All tab labels share one
font size: the largest, up to labelLarge at the user's font scale, at which every label
fits its slot (down to 10 sp), so a word is not cut at large font sizes. Labels keep 2 dp of padding on each side so neighbours never touch. If a
label is still cut above font scale 1.15, only the selected item shows its label. Moments currently has a static icon rather than
an animated one. The mascot can be disabled in Appearance without removing notes.

## Technical reference

`NavPreset.kt` defines IDs, ordered presets and pure `resolveNavTabs()`.
`UiPreferences.bottomNavPreset()` persists `pref_bottom_nav_preset` in preference
backups. `HomeScreen`, More fallback rows and `UpdatesTab`/`HistoryTab.isEnabled()`
must all use the resolver rather than independently reading visibility switches.
`NavPresetTest` checks required tabs, uniqueness, ordering, the five-tab `STANDARD`
layout and the fresh-install/upgrade default. Launcher definitions
live in `app/shortcuts.xml`; `MainActivity` handles `SHORTCUT_FAVORITES`.
Navigation styles: `NavStyle.kt` (enums, `navStyleToPinOnUpgrade`), `NavStylePreferences`,
`ui/home/nav/` (`MikoNavHost.kt` wires the three `HomeScreen` call sites; one file per style;
`NavGeometry.kt` is the pure part: zones, placement, menu direction, hide-on-scroll), the
`Scaffold` island and `FloatingNavInsets.kt` in `presentation-core`, and
`settings/screen/appearance/ButtonsNavigationGroup.kt`. Tests: `NavGeometryTest`,
`NavStyleLegacyDefaultMigrationTest`.
