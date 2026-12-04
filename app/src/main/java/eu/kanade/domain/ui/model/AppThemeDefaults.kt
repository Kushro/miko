package eu.kanade.domain.ui.model

// MIKO --> R4.1: "Original" (Miko red) is the theme of new installs.

/**
 * Theme used while `pref_app_theme` is unset, i.e. on fresh installs: the Miko palette, so the
 * app carries its own colour instead of the wallpaper's. "Dynamic" stays one tap away in the
 * first onboarding step and in Settings › Appearance.
 */
val DEFAULT_APP_THEME = AppTheme.DEFAULT

/** The default before [DEFAULT_APP_THEME]: Material You colours from the wallpaper. */
val LEGACY_DEFAULT_APP_THEME = AppTheme.MONET

/**
 * What an upgrade writes to `pref_app_theme`. A saved choice is never rewritten (`null`); an
 * unset preference is pinned to the theme the user has been seeing, so only new installs get
 * [DEFAULT_APP_THEME].
 */
fun appThemeToPinOnUpgrade(themeIsSet: Boolean): AppTheme? =
    if (themeIsSet) null else LEGACY_DEFAULT_APP_THEME
// MIKO <--
