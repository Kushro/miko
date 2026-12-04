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
