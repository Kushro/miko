package eu.kanade.presentation.util

import androidx.appcompat.app.AppCompatDelegate
import java.util.Locale

// MIKO -->
/**
 * Batch G: numbers in the app's language. Miko sets its language per app
 * (`AppCompatDelegate.setApplicationLocales`), so `Locale.getDefault()` can still be the device's
 * English and print "3.5 s" in a Spanish UI.
 */
fun appLocale(): Locale = AppCompatDelegate.getApplicationLocales().get(0) ?: Locale.getDefault()

/**
 * Batch H: the locale numbers are written in. Miko's texts exist per language ("es", not
 * "es-US"), so numbers follow the language of the texts: a device set to Spanish (United States)
 * read "3.5 s" inside Spanish sentences that the mockups write "3,5 s".
 */
fun numberLocale(locale: Locale = appLocale()): Locale = Locale.forLanguageTag(locale.language)

/** [value] with [digits] decimals in [locale]: "3,5" in Spanish. */
fun formatDecimal(value: Double, digits: Int = 1, locale: Locale = numberLocale()): String =
    String.format(locale, "%.${digits}f", value)

/** "32,2 MB": KB, MB or GB with one decimal in [locale], bytes below 1 KB. */
fun formatFileSize(bytes: Long, locale: Locale = numberLocale()): String = when {
    bytes >= GB -> "${formatDecimal(bytes / GB.toDouble(), locale = locale)} GB"
    bytes >= MB -> "${formatDecimal(bytes / MB.toDouble(), locale = locale)} MB"
    bytes >= KB -> "${formatDecimal(bytes / KB.toDouble(), locale = locale)} KB"
    else -> "$bytes B"
}

private const val KB = 1_024L
private const val MB = 1_048_576L
private const val GB = 1_073_741_824L
// MIKO <--
