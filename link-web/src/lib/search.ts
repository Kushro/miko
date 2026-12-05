// Where Explore searches. The scope is one of: the phone's own default (no `sources` parameter, so
// the phone applies its global-search scope), All, Pinned, one of the phone's presets, ONE source,
// or a custom selection. It is remembered per browser; a scope that no longer applies (preset
// deleted, source gone, nothing pinned) falls back to the phone's default.
import type { SourceDto, SourceGroupKind, SourcePresetDto, SourcesResponse } from './api/types'

export type Scope =
  | { kind: 'default' }
  | { kind: 'all' }
  | { kind: 'pinned' }
  | { kind: 'preset'; name: string }
  | { kind: 'source'; id: string }
  | { kind: 'custom'; ids: string[] }

export const DEFAULT_SCOPE: Scope = { kind: 'default' }

export function allSources(sources: SourcesResponse | null): SourceDto[] {
  return sources?.groups.flatMap((g) => g.sources) ?? []
}

export function hasPinned(sources: SourcesResponse | null): boolean {
  return allSources(sources).some((s) => s.pinned)
}

export function presets(sources: SourcesResponse | null): SourcePresetDto[] {
  return sources?.presets ?? []
}

/** The name the phone's default scope goes by: the active preset, else Pinned when something is pinned, else All. */
export function defaultScopeName(sources: SourcesResponse | null, labels: { pinned: string; all: string }): string {
  const active = presets(sources).find((p) => p.active)
  if (active) return active.name
  return hasPinned(sources) ? labels.pinned : labels.all
}

/** The scope as it applies to the current source list; anything stale becomes the phone default. */
export function resolveScope(sources: SourcesResponse | null, scope: Scope): Scope {
  if (!sources) return scope
  const visible = new Set(allSources(sources).map((s) => s.id))
  switch (scope.kind) {
    case 'default':
    case 'all':
      return scope
    case 'pinned':
      return hasPinned(sources) ? scope : DEFAULT_SCOPE
    case 'preset': {
      const p = presets(sources).find((x) => x.name === scope.name)
      return p && p.sourceIds.some((id) => visible.has(id)) ? scope : DEFAULT_SCOPE
    }
    case 'source':
      return visible.has(scope.id) ? scope : DEFAULT_SCOPE
    case 'custom': {
      const ids = scope.ids.filter((id) => visible.has(id))
      if (!ids.length) return DEFAULT_SCOPE
      return ids.length === scope.ids.length ? scope : { kind: 'custom', ids }
    }
  }
}

/** The sources a scope searches, in the phone's order; null for the phone default (only the phone knows). */
export function scopeSources(sources: SourcesResponse | null, scope: Scope): SourceDto[] | null {
  const list = allSources(sources)
  switch (scope.kind) {
    case 'default':
      return null
    case 'all':
      return list
    case 'pinned':
      return list.filter((s) => s.pinned)
    case 'preset': {
      const ids = new Set(presets(sources).find((p) => p.name === scope.name)?.sourceIds ?? [])
      return list.filter((s) => ids.has(s.id))
    }
    case 'source':
      return list.filter((s) => s.id === scope.id)
    case 'custom': {
      const ids = new Set(scope.ids)
      return list.filter((s) => ids.has(s.id))
    }
  }
}

/** The `sources` query parameter of `GET /search`: absent for the phone default, explicit otherwise. */
export function sourcesParam(sources: SourcesResponse | null, scope: Scope): string[] | undefined {
  return scopeSources(sources, scope)?.map((s) => s.id)
}

export function sameScope(a: Scope, b: Scope): boolean {
  return serializeScope(a) === serializeScope(b)
}

export function serializeScope(scope: Scope): string {
  return JSON.stringify(scope.kind === 'custom' ? { kind: 'custom', ids: [...scope.ids].sort() } : scope)
}

/** Reads a stored scope; anything malformed is the phone default. */
export function parseScope(raw: string | null | undefined): Scope {
  if (!raw) return DEFAULT_SCOPE
  try {
    const v = JSON.parse(raw) as Partial<Record<string, unknown>>
    switch (v.kind) {
      case 'default':
      case 'all':
      case 'pinned':
        return { kind: v.kind }
      case 'preset':
        return typeof v.name === 'string' && v.name ? { kind: 'preset', name: v.name } : DEFAULT_SCOPE
      case 'source':
        return typeof v.id === 'string' && v.id ? { kind: 'source', id: v.id } : DEFAULT_SCOPE
      case 'custom':
        return Array.isArray(v.ids) && v.ids.length && v.ids.every((x) => typeof x === 'string') ? { kind: 'custom', ids: v.ids as string[] } : DEFAULT_SCOPE
    }
  } catch {
    // fall through
  }
  return DEFAULT_SCOPE
}

const fold = (s: string) =>
  s
    .toLowerCase()
    .normalize('NFD')
    .replace(/[̀-ͯ]/g, '')

export function groupOf(s: SourceDto): SourceGroupKind {
  return s.kind === 'built-in' || s.kind === 'built-in-dedicated' ? 'built-in' : 'extensions'
}

/** The source picker's filter: name (accents and case ignored), language and kind. */
export function filterSources(list: SourceDto[], f: { text?: string; lang?: string | null; group?: SourceGroupKind | null }): SourceDto[] {
  const words = fold(f.text ?? '')
    .split(/\s+/)
    .filter(Boolean)
  return list.filter((s) => {
    if (f.lang && s.lang !== f.lang) return false
    if (f.group && groupOf(s) !== f.group) return false
    const name = fold(s.name)
    return words.every((w) => name.includes(w))
  })
}

/**
 * Display order inside a group: sources that answered, fastest first (by arrival), then the ones
 * still pending in the phone's order. The slowest sources therefore end up last.
 */
export function arrivalOrder<T extends { id: string }>(list: T[], arrival: Readonly<Record<string, number>>): T[] {
  const done = list.filter((s) => arrival[s.id] !== undefined).sort((a, b) => arrival[a.id] - arrival[b.id])
  const pending = list.filter((s) => arrival[s.id] === undefined)
  return [...done, ...pending]
}

export type SourceErrorKind = 'http' | 'cloudflare' | 'timeout' | 'network' | 'parse' | 'unknown'

const KNOWN: SourceErrorKind[] = ['cloudflare', 'timeout', 'network', 'parse', 'unknown']

/**
 * Source failures come as `"<code>: English sentence (raw text)"`, or as the bare code (a timeout
 * line says just `timeout`). Code: `http_<status>`, `cloudflare`, `timeout`, `network`, `parse`,
 * `unknown`. The web localises by the code and keeps the rest as the detail behind a disclosure.
 * Anything else is treated as `unknown` and shown whole as the detail.
 */
export function parseSourceError(raw: string | null | undefined): { kind: SourceErrorKind; status: number | null; detail: string | null } {
  const text = raw?.trim() ?? ''
  if (!text) return { kind: 'unknown', status: null, detail: null }
  const m = /^([a-z_]+\d*)\s*(?::\s*([\s\S]*))?$/.exec(text)
  if (!m || (m[2] === undefined && !/^http_\d{3}$/.test(m[1]) && !KNOWN.includes(m[1] as SourceErrorKind))) return { kind: 'unknown', status: null, detail: text }
  const code = m[1]
  const detail = m[2]?.trim() || null
  const http = /^http_(\d{3})$/.exec(code)
  if (http) return { kind: 'http', status: Number(http[1]), detail }
  if (KNOWN.includes(code as SourceErrorKind)) return { kind: code as SourceErrorKind, status: null, detail }
  return { kind: 'unknown', status: null, detail: text }
}
