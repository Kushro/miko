# Theme and colours

**English** · [Español](./es.md) · [Documentation](../../README.md)

Pick a colour scheme in **Settings → Appearance**. New installs start in **Original**, the
Miko red; **Dynamic** (colours from your wallpaper) is one tap away there and in the first
onboarding step (titled **Theme**, under the Miko torii mark). If you installed Miko before this change and never picked a scheme, you keep
**Dynamic**: nothing changes under you.

## What the colours mean

The same meaning keeps the same colour on every screen:

| Colour role | Used for |
|---|---|
| Primary (Miko red in Original) | The main action, the current selection, progress |
| Error | Failures and destructive actions; always with an icon and a reason, never colour alone |
| Success (green) | An enhanced page, a working connection, a signed-in tracker or service |
| Warning (amber) | Paused or stalled work, a source that is not installed, an active filter |
| Tertiary | The "downloaded" badge on covers, and nothing else on a cover |

- On covers, the language and source badges are neutral, so the downloaded count is the
  only tinted badge next to the unread count.
- The "+18" label of an extension is grey: it describes the extension, it is not an error.
- Source kinds: LOCAL grey, BUILT-IN neutral with an outline, BUILT-IN+ tertiary container,
  EXT secondary container, EXT+ secondary, NOT INSTALLED neutral with an outline and an amber
  warning icon. None of them uses the red of the brand or of errors.

**Pure black dark mode** (Appearance › "Pure black dark mode") only darkens backgrounds; the
roles above keep their dark-mode colours.

## Contrast

Text roles reach WCAG AA (4.5:1). Ratios of the Original scheme:

| Pair | Light | Dark | Pure black |
|---|---|---|---|
| Success on the screen background | 6.10 | 10.95 | 12.40 |
| Warning on the screen background | 6.15 | 10.97 | 12.42 |
| Warning on bars (active filter icon) | 5.54 | – | – |
| Text on success / on warning | 6.40 / 6.45 | 7.75 / 7.75 | – |
| Text on the success / warning container | 10.34 / 12.68 | 7.64 / 7.28 | – |
| Error on the screen background | – | 5.85 | 6.62 |
| Text on error | – | 5.95 | – |
| Text on the primary container | – | 7.23 | – |
| Snackbar action ("Undo") | 7.72 | 5.05 | – |

Before this change the "Done" green measured 2.65:1 on the light background and 2.15:1 on the
enhancement sheet, and the active-filter yellow 1.55:1.

## Technical reference and limitations

- **Original dark values.** `primaryContainer` `#7A2E28`, `inversePrimary` `#B3261E`, `error`
  `#FF5449`, `onError` `#2D0001` (`MikoPalette`, used by `TachiyomiColorScheme` and kept in step
  with `presentation-core/.../values-night/colors_tachiyomi.xml`). Before, `primary` and `error`
  were both `#FFB4AB` and both containers `#93000A`. In light mode `primary #C62828` and
  `error #BA1A1A` stay close; the rule "an error is never told by colour alone" covers it.
- **Extended roles.** `MikoColors` (`presentation-core`, `tachiyomi.presentation.core.theme`)
  holds `success`, `warning`, their "on" colours and their container pairs. Read them with
  `MaterialTheme.mikoColors`. `ProvideMikoColors` (one `// MIKO` island in `TachiyomiTheme.kt`,
  both the app theme and the cover theme) provides them: exact values for Original; for every
  other scheme, Monet, Custom and the cover theme, each colour's hue is nudged toward that
  scheme's primary (`Blend.harmonize`, at most 15°, tone kept), and a tinted colour that drops
  below 4.5:1 on the scheme's surface, or a container pair that drops below 4.5:1, falls back
  to the Original value. Outside the theme the Original set for the current light or dark
  surface is used.
- `ColorScheme.active` (the active-filter tint in `presentation-core`) now returns `warning`.
- `upscale-state-*`: the enhancement strip, indicator, notch and server test read `success`
  for "done" and `warning` for "stalled".
- **Default.** `UiPreferences.appTheme()` defaults to `DEFAULT_APP_THEME` (`AppTheme.DEFAULT`).
  While `pref_app_theme` is unset, `App.initializeMigrator` pins it at start through the pure
  `appThemeToPinAtStart(lastVersionCode, themeIsSet)`: on the first start of an install
  (`eh_last_version_code` is 0, the Migrator's own fresh-install test) it writes `DEFAULT`; on
  any later start it writes `MONET`, the theme that install has been seeing. A saved choice is
  never rewritten. It replaces a version-4 migration, which never ran while `versionCode` stayed
  at 3 (a debug build installed over 1.2.0 switched to Original on the phone test).
- **Tests.** `MikoPaletteContrastTest` checks every pair in the table above against 4.5:1;
  `AppThemeDefaultsTest` checks the fresh-install, upgrade and same-version-code cases.
- **Not verified.** The ratios are calculated, not measured on a device. The other 22 palettes,
  Monet and the cover theme are only protected by the runtime fallback; they were not checked
  one by one.
- **Scheme cache (batch F).** The cover-based theme and the custom app theme compute their
  dynamic schemes once per set of inputs for the process (`MikoColorSchemes`,
  `ColorSchemeCache`: seed, dark, AMOLED and style; SPEC_2025, contrast 0). Every reader page
  holder and transition view composes its own `TachiyomiTheme`, and recomputing the scheme in
  each one cost minutes of main-thread CPU on a slow tablet (the rotation ANR). A changed input
  still gives its own scheme at once; the cover colour no longer animates between two seeds.
