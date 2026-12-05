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
| `MIHON` | Classic | Library, Updates, History, Browse, Moments, More |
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
| `EDGE_TAB` · Edge tab (2A) | A 24 × 96 dp tab on the edge (48 dp touch area) opens the expanded rail as a modal layer; Back or a tap outside closes it | Side; hold and drag the tab along the edge (remembered per orientation); "Tab animation": a nudge three times per visit, until it was opened 5 times |
| `COLLAPSIBLE_RAIL` · Collapsible rail (2B) | 56 dp icons-only rail with a menu button that opens the same modal rail with labels; tooltip on hold | "Show labels in the rail" (80 dp) |
| `FLOATING_TOOLBAR` · Floating bar (2C) | Floating toolbar with every destination, the current one named; shrinks to a pill when scrolling down, comes back on scroll up or a tap | Left / Center / Right; "Shrink while scrolling" |
| `SHORT_BAR` · Short bar (2D) | 64 dp bar; icon beside the name on windows ≥ 600 dp, above it on phones; hides when scrolling down | "Hide while scrolling" |
| `FAB_MENU` · Section button (2E) | A button with the current section and three dots that wave three times after a change; opens a staggered menu of destinations | Center / Bottom left / Bottom right / Free |

**Free position (2E).** Hold the button, then drag it. On release it snaps to the nearest corner or
edge middle, inside the safe-drawing and system-gesture insets and below the top app bar, and the
zone is stored per orientation as fractions (`pref_nav_fab_free_portrait` / `_landscape`, "x,y"),
so it survives rotation and other screen sizes. Below the middle of the screen the menu opens
upwards (Material 3 `FloatingActionButtonMenu`); higher up a hand-made menu with the same pills
opens downwards; it is always clamped to the screen. TalkBack offers "Move to the other side".
When a tab shows its own floating action button on the same side, the button moves to the other
bottom corner (`avoidOwnFab`, fed by the tabs' `Scaffold`).

**Lists are never covered.** The floating styles (2C, and 2E on the bottom edge) give the tabs'
`Scaffold`s an extra bottom inset (`LocalFloatingNavBottomInset`: 96 dp and 88 dp), so lists,
FABs and snackbars end above them. 2B and 2D take their room in the layout.

**Accessibility and motion.** Every target is at least 48 dp. 2C and 2D never collapse while
TalkBack is on. With "Remove animations" there is no nudge and no waving, and the rest cuts. The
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
