// Which sources Explore searches, mirroring the phone's global search chips (GlobalSearchToolbar):
// "Pinned" (only when something is pinned) and "All". Until the user picks one, Explore sends no
// `sources` parameter, so the phone searches its own current global-search scope (saved
// pinned/all toggle, else the active preset, else pinned, else all) and no chip is pressed.
import type { SourcesResponse } from './api/types'

export type SearchFilter = 'pinned' | 'all'

export function hasPinned(sources: SourcesResponse | null): boolean {
  return !!sources?.groups.some((g) => g.sources.some((s) => s.pinned))
}

/** The user's pick when it still applies; null = the phone's default scope. */
export function effectiveFilter(sources: SourcesResponse | null, chosen: SearchFilter | null): SearchFilter | null {
  if (chosen === 'pinned' && !hasPinned(sources)) return null
  return chosen
}

/** Groups restricted to an explicit pick (empty groups dropped); null keeps every listed source. */
export function scopedGroups(sources: SourcesResponse | null, filter: SearchFilter | null): SourcesResponse['groups'] {
  if (!sources) return []
  return sources.groups
    .map((g) => ({ ...g, sources: filter === 'pinned' ? g.sources.filter((s) => s.pinned) : g.sources }))
    .filter((g) => g.sources.length)
}

/** The `sources` query parameter of `GET /search`: absent for the phone default, explicit for a pick. */
export function sourcesParam(sources: SourcesResponse | null, filter: SearchFilter | null): string[] | undefined {
  if (filter === null) return undefined
  return scopedGroups(sources, filter).flatMap((g) => g.sources.map((s) => s.id))
}

export type SourceErrorKind = 'http' | 'cloudflare' | 'timeout' | 'network' | 'parse' | 'unknown'

/**
 * Source failures come as `"<code>: English sentence (raw text)"` with code `http_<status>`,
 * `cloudflare`, `timeout`, `network`, `parse` or `unknown`. The web localises by the code and
 * keeps the rest as the detail behind a disclosure. Anything else is treated as `unknown` and
 * shown whole as the detail.
 */
export function parseSourceError(raw: string | null | undefined): { kind: SourceErrorKind; status: number | null; detail: string | null } {
  const text = raw?.trim() ?? ''
  if (!text) return { kind: 'unknown', status: null, detail: null }
  const m = /^([a-z_]+\d*)\s*:\s*([\s\S]*)$/.exec(text)
  if (!m) return { kind: 'unknown', status: null, detail: text }
  const code = m[1]
  const detail = m[2].trim() || null
  const http = /^http_(\d{3})$/.exec(code)
  if (http) return { kind: 'http', status: Number(http[1]), detail }
  if (code === 'cloudflare' || code === 'timeout' || code === 'network' || code === 'parse' || code === 'unknown') return { kind: code, status: null, detail }
  return { kind: 'unknown', status: null, detail: text }
}
