// Language comes from the browser (navigator.language): Spanish for any `es*`, English otherwise.
import { en, type Messages } from './en'
import { es } from './es'

export type Lang = 'es' | 'en'

export function pickLang(languages: readonly string[]): Lang {
  for (const l of languages) {
    const base = l.toLowerCase().split('-')[0]
    if (base === 'es') return 'es'
    if (base === 'en') return 'en'
  }
  return 'en'
}

const nav = typeof navigator === 'undefined' ? null : navigator
export const lang: Lang = pickLang(nav ? (nav.languages?.length ? nav.languages : [nav.language]) : [])
export const t: Messages = lang === 'es' ? es : en
export const messages = { en, es }

/** "Chrome on Linux" / "Chrome en Linux", from the user agent; at most 64 chars as api.md asks. */
export function deviceNameFromUA(ua: string, m: Messages = t): string {
  const browser = /Edg\//.test(ua)
    ? 'Edge'
    : /OPR\//.test(ua)
      ? 'Opera'
      : /Firefox\//.test(ua)
        ? 'Firefox'
        : /Chrome\//.test(ua)
          ? 'Chrome'
          : /Safari\//.test(ua)
            ? 'Safari'
            : 'Browser'
  const os = /Windows/.test(ua)
    ? 'Windows'
    : /Android/.test(ua)
      ? 'Android'
      : /iPhone|iPad/.test(ua)
        ? 'iOS'
        : /Mac OS X/.test(ua)
          ? 'macOS'
          : /CrOS/.test(ua)
            ? 'ChromeOS'
            : /Linux/.test(ua)
              ? 'Linux'
              : '?'
  return m.deviceName(browser, os).slice(0, 64)
}
