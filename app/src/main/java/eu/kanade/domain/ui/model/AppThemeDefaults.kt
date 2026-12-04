package eu.kanade.domain.ui.model

// MIKO --> R4.1: "Original" (Miko red) is the theme of new installs.

/**
 * Theme of new installs: the Miko palette, so the app carries its own colour instead of the
 * wallpaper's. "Dynamic" stays one tap away in the first onboarding step and in
 * Settings › Appearance.
 */
val DEFAULT_APP_THEME = AppTheme.DEFAULT

/** The default before [DEFAULT_APP_THEME]: Material You colours from the wallpaper. */
val LEGACY_DEFAULT_APP_THEME = AppTheme.MONET

/**
 * What app start writes to `pref_app_theme` while it is unset; a saved choice is never rewritten
 * (`null`).
 *
 * [lastVersionCode] is `eh_last_version_code` as read before this start's migrations: `0` only on
 * the first start of an install (the Migrator's own fresh-install test). That start pins
 * [DEFAULT_APP_THEME]; any later start of an install that never chose a theme pins
 * [LEGACY_DEFAULT_APP_THEME], the theme it has been seeing. Unlike a version-gated migration this
 * does not depend on `versionCode` being bumped, so an install updated with the same version code
 * (a debug or preview build over 1.2.0) keeps Dynamic too.
 */
fun appThemeToPinAtStart(lastVersionCode: Int, themeIsSet: Boolean): AppTheme? = when {
    themeIsSet -> null
    lastVersionCode == 0 -> DEFAULT_APP_THEME
    else -> LEGACY_DEFAULT_APP_THEME
}
// MIKO <--
