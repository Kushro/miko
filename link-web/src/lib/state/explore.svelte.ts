// Explore's state lives here, not in the component, so leaving and re-entering Explore keeps the
// results in memory and never re-runs the last search. `/sources` is fetched once and again only on
// `sources.changed` or after a reconnection.
import { api, isApiError } from '../api/client'
import type { PresetRequest, SearchMangaDto, SourcePresetDto, SourceSearchResultDto, SourcesResponse } from '../api/types'
import { t } from '../i18n'
import { DEFAULT_SCOPE, parseScope, resolveScope, sameScope, serializeScope, sourcesParam, type Scope } from '../search'
import { app } from './app.svelte'
import { ui } from './ui.svelte'

export type Row =
  | { state: 'load' }
  | { state: 'ok'; manga: SearchMangaDto[]; page: number; hasNextPage: boolean; more: boolean; elapsedMs: number | null }
  | { state: 'error'; error: string | null; retrying: boolean; elapsedMs: number | null }
  | { state: 'challenge'; retrying: boolean; elapsedMs: number | null }
  | { state: 'cancelled' }

const SCOPE_KEY = 'miko-link-search-scope'
const RECENT_KEY = 'miko-link-recent'

function read(key: string): string | null {
  try {
    return localStorage.getItem(key)
  } catch {
    return null
  }
}

function write(key: string, value: string): void {
  try {
    localStorage.setItem(key, value)
  } catch {
    // storage disabled: lasts until reload
  }
}

export function toRow(r: SourceSearchResultDto): Row {
  const elapsedMs = r.elapsedMs ?? null
  if (r.status === 'challenge') return { state: 'challenge', retrying: false, elapsedMs }
  if (r.status === 'error') return { state: 'error', error: r.error ?? null, retrying: false, elapsedMs }
  return { state: 'ok', manga: r.manga ?? [], page: r.page, hasNextPage: !!r.hasNextPage, more: false, elapsedMs }
}

class ExploreState {
  sources = $state<SourcesResponse | null>(null)
  sourcesFailed = $state(false)
  /** The scope the user chose (as stored); `scope` is what applies to the current source list. */
  chosen = $state<Scope>(parseScope(read(SCOPE_KEY)))
  scope = $derived(resolveScope(this.sources, this.chosen))
  input = $state('')
  /** The last search, with the scope it ran in. */
  query = $state('')
  searchedScope = $state<Scope>(DEFAULT_SCOPE)
  rows = $state<Record<string, Row>>({})
  /** Arrival order of each source's line, so the slowest sources sort last. */
  arrival = $state<Record<string, number>>({})
  streaming = $state(false)
  cancelled = $state(false)
  startedAt = $state(0)
  finishedAt = $state(0)
  recent = $state<string[]>(this.readRecent())

  private stale = true
  private loading: Promise<void> | null = null
  private controller: AbortController | null = null
  private seq = 0

  constructor() {
    app.onEvent((ev) => {
      if (ev.type === 'sources.changed') this.invalidate()
    })
    app.onReconnect(() => this.invalidate())
  }

  private readRecent(): string[] {
    try {
      const v = JSON.parse(read(RECENT_KEY) ?? '[]')
      return Array.isArray(v) ? v.filter((x) => typeof x === 'string').slice(0, 6) : []
    } catch {
      return []
    }
  }

  /** The source list changed on the phone: refetch now if it was loaded, else on the next visit. */
  invalidate(): void {
    this.stale = true
    if (this.sources) void this.loadSources()
  }

  /** On entering Explore: fetch `/sources` only the first time or after an invalidation. */
  ensureSources(): Promise<void> {
    return this.stale || !this.sources ? this.loadSources() : Promise.resolve()
  }

  loadSources(): Promise<void> {
    if (this.loading) return this.loading
    this.sourcesFailed = false
    this.stale = false
    this.loading = api
      .sources()
      .then((s) => {
        this.sources = s
      })
      .catch((e) => {
        this.stale = true
        if (!this.sources) this.sourcesFailed = true
        app.fail(e)
      })
      .finally(() => (this.loading = null))
    return this.loading
  }

  setScope(scope: Scope): void {
    this.chosen = scope
    write(SCOPE_KEY, serializeScope(scope))
    if (this.query && !sameScope(resolveScope(this.sources, scope), this.searchedScope)) this.run(this.query, true)
  }

  private remember(q: string): void {
    this.recent = [q, ...this.recent.filter((x) => x.toLowerCase() !== q.toLowerCase())].slice(0, 6)
    write(RECENT_KEY, JSON.stringify(this.recent))
  }

  /** Runs a search (on Enter, a recent chip or a scope change), cancelling the one in flight. */
  run(text: string, force = false): void {
    const q = text.trim()
    if (!q || !this.sources) return
    if (!force && q === this.query && this.streaming) return
    this.controller?.abort()
    this.query = q
    this.searchedScope = this.scope
    this.remember(q)
    const ids = sourcesParam(this.sources, this.scope)
    const rows: Record<string, Row> = {}
    for (const id of ids ?? []) rows[id] = { state: 'load' }
    this.rows = rows
    this.arrival = {}
    this.seq = 0
    this.cancelled = false
    this.streaming = true
    this.startedAt = Date.now()
    this.finishedAt = 0
    const ctrl = new AbortController()
    this.controller = ctrl
    api
      .search(
        q,
        (r) => {
          if (ctrl.signal.aborted) return
          this.rows[r.sourceId] = toRow(r)
          this.arrival[r.sourceId] = this.seq++
        },
        { signal: ctrl.signal, sources: ids },
      )
      .then(() => {
        if (ctrl.signal.aborted) return
        // A source the stream never answered for: failed rather than loading forever.
        for (const id of Object.keys(this.rows)) if (this.rows[id].state === 'load') this.rows[id] = { state: 'error', error: null, retrying: false, elapsedMs: null }
      })
      .catch((e) => {
        if (ctrl.signal.aborted) return
        for (const id of Object.keys(this.rows)) if (this.rows[id].state === 'load') this.rows[id] = { state: 'error', error: null, retrying: false, elapsedMs: null }
        app.fail(e)
      })
      .finally(() => {
        if (this.controller !== ctrl) return
        this.streaming = false
        this.finishedAt = Date.now()
      })
  }

  /** Stops the running search: closing the stream makes the phone stop the pending sources. */
  cancel(): void {
    if (!this.streaming) return
    this.controller?.abort()
    this.controller = null
    for (const id of Object.keys(this.rows)) if (this.rows[id].state === 'load') this.rows[id] = { state: 'cancelled' }
    this.streaming = false
    this.cancelled = true
    this.finishedAt = Date.now()
  }

  async retry(sourceId: string): Promise<void> {
    const row = this.rows[sourceId]
    const before = row?.state === 'error' ? row.error : null
    if (row && (row.state === 'error' || row.state === 'challenge')) row.retrying = true
    if (row?.state === 'cancelled') this.rows[sourceId] = { state: 'load' }
    const started = Date.now()
    try {
      const r = await api.sourceSearch(sourceId, this.query, 1)
      this.rows[sourceId] = toRow({ ...r, elapsedMs: r.elapsedMs ?? Date.now() - started })
    } catch (e) {
      const code = isApiError(e) ? e.code : null
      // Keep a reason after a failed retry: the new one if the phone sent it, else the previous one.
      const detail = (isApiError(e) && e.body?.message) || before
      this.rows[sourceId] =
        code === 'challenge_required' ? { state: 'challenge', retrying: false, elapsedMs: null } : { state: 'error', error: detail ?? null, retrying: false, elapsedMs: null }
      if (code !== 'challenge_required' && code !== 'source_error') app.fail(e)
    }
  }

  async more(sourceId: string): Promise<void> {
    const row = this.rows[sourceId]
    if (row?.state !== 'ok') return
    row.more = true
    try {
      const r = await api.sourceSearch(sourceId, this.query, row.page + 1)
      const have = new Set(row.manga.map((m) => m.mangaId))
      this.rows[sourceId] = { ...row, manga: [...row.manga, ...(r.manga ?? []).filter((m) => !have.has(m.mangaId))], page: r.page, hasNextPage: !!r.hasNextPage, more: false }
    } catch (e) {
      row.more = false
      app.fail(e)
    }
  }

  /** Marks a hit as in the library in every row (after an add). */
  markInLibrary(mangaId: number): void {
    for (const r of Object.values(this.rows)) if (r.state === 'ok') for (const m of r.manga) if (m.mangaId === mangaId) m.inLibrary = true
  }

  // ---- presets (the phone's source groups) ----

  /** Saves a preset on the phone; resolves with it, or null after explaining why not. */
  async savePreset(req: PresetRequest, renameFrom?: string): Promise<SourcePresetDto | null> {
    const name = req.name.trim()
    if (!name || name.includes('|') || !req.sourceIds.length) {
      ui.showSnack(t.presetNameInvalid)
      return null
    }
    if (!app.canWrite()) return null
    app.markOwnWrite()
    try {
      const p = renameFrom === undefined ? await api.createPreset({ name, sourceIds: req.sourceIds }) : await api.updatePreset(renameFrom, { name, sourceIds: req.sourceIds })
      this.patchPresets((list) => [...list.filter((x) => x.name !== (renameFrom ?? p.name) && x.name !== p.name), p])
      ui.showSnack(renameFrom === undefined ? t.groupSaved(p.name) : renameFrom === p.name ? t.groupUpdated(p.name) : t.groupRenamed(p.name))
      if (renameFrom !== undefined && this.chosen.kind === 'preset' && this.chosen.name === renameFrom) this.setScope({ kind: 'preset', name: p.name })
      return p
    } catch (e) {
      app.fail(e)
      return null
    }
  }

  async deletePreset(name: string): Promise<boolean> {
    if (!app.canWrite()) return false
    const ok = await ui.confirm({ title: t.deleteGroupTitle(name), body: t.deleteGroupBody, confirm: t.deleteGroup })
    if (!ok || !app.canWrite()) return false
    app.markOwnWrite()
    try {
      await api.deletePreset(name)
    } catch (e) {
      if (!isApiError(e, 'not_found')) {
        app.fail(e)
        return false
      }
    }
    this.patchPresets((list) => list.filter((p) => p.name !== name))
    ui.showSnack(t.groupDeleted(name))
    return true
  }

  /** Applies a preset change locally at once; the `sources.changed` that follows refetches the truth. */
  private patchPresets(fn: (list: SourcePresetDto[]) => SourcePresetDto[]): void {
    if (this.sources) this.sources = { ...this.sources, presets: fn(this.sources.presets ?? []) }
  }
}

export const explore = new ExploreState()
