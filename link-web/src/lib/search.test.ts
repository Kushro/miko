import { describe, expect, it } from 'vitest'
import type { SourceDto, SourcesResponse } from './api/types'
import {
  arrivalOrder,
  defaultScopeName,
  filterSources,
  hasPinned,
  parseScope,
  parseSourceError,
  resolveScope,
  sameScope,
  scopeSources,
  serializeScope,
  sourcesParam,
  type Scope,
} from './search'

const src = (id: string, o: Partial<SourceDto> = {}): SourceDto => ({ id, name: id, lang: 'en', kind: 'extension', nsfw: false, pinned: false, supportsLatest: true, ...o })
const S: SourcesResponse = {
  groups: [
    { kind: 'built-in', sources: [src('1', { name: 'MangaDex', lang: 'es', kind: 'built-in', pinned: true }), src('2', { name: 'Comick', kind: 'built-in-dedicated' })] },
    { kind: 'extensions', sources: [src('3', { name: 'TuMangaOnline', lang: 'es' }), src('4', { name: 'Asura Scans' })] },
  ],
  languages: ['en', 'es'],
  presets: [
    { name: 'Favoritas', sourceIds: ['2', '3'], active: false },
    { name: 'Vacía', sourceIds: [], active: false },
  ],
}
const noPins: SourcesResponse = { groups: [{ kind: 'extensions', sources: [src('3')] }], languages: ['en'] }
const labels = { pinned: 'Ancladas', all: 'Todas' }

describe('scope', () => {
  it('names the phone default: active preset, else Pinned, else All', () => {
    expect(defaultScopeName(S, labels)).toBe('Ancladas')
    expect(defaultScopeName(noPins, labels)).toBe('Todas')
    expect(defaultScopeName({ ...S, presets: [{ name: 'Leer', sourceIds: ['1'], active: true }] }, labels)).toBe('Leer')
    expect(hasPinned(S)).toBe(true)
  })

  it('sends no sources for the phone default and exact ids for every other scope', () => {
    expect(sourcesParam(S, { kind: 'default' })).toBeUndefined()
    expect(sourcesParam(S, { kind: 'all' })).toEqual(['1', '2', '3', '4'])
    expect(sourcesParam(S, { kind: 'pinned' })).toEqual(['1'])
    expect(sourcesParam(S, { kind: 'preset', name: 'Favoritas' })).toEqual(['2', '3'])
    expect(sourcesParam(S, { kind: 'source', id: '4' })).toEqual(['4'])
    expect(sourcesParam(S, { kind: 'custom', ids: ['4', '1'] })).toEqual(['1', '4'])
    expect(scopeSources(S, { kind: 'default' })).toBeNull()
  })

  it('falls back to the phone default when a stored scope no longer applies', () => {
    expect(resolveScope(noPins, { kind: 'pinned' })).toEqual({ kind: 'default' })
    expect(resolveScope(S, { kind: 'preset', name: 'Gone' })).toEqual({ kind: 'default' })
    expect(resolveScope(S, { kind: 'preset', name: 'Vacía' })).toEqual({ kind: 'default' })
    expect(resolveScope(S, { kind: 'source', id: '99' })).toEqual({ kind: 'default' })
    expect(resolveScope(S, { kind: 'custom', ids: ['99', '2'] })).toEqual({ kind: 'custom', ids: ['2'] })
    expect(resolveScope(S, { kind: 'custom', ids: ['99'] })).toEqual({ kind: 'default' })
    expect(resolveScope(null, { kind: 'pinned' })).toEqual({ kind: 'pinned' })
  })

  it('round-trips through storage and rejects junk', () => {
    const scopes: Scope[] = [{ kind: 'all' }, { kind: 'preset', name: 'Favoritas' }, { kind: 'source', id: '3' }, { kind: 'custom', ids: ['2', '1'] }]
    for (const s of scopes) {
      expect(sameScope(parseScope(serializeScope(s)), s)).toBe(true)
    }
    expect(parseScope('{nope')).toEqual({ kind: 'default' })
    expect(parseScope(JSON.stringify({ kind: 'custom', ids: [] }))).toEqual({ kind: 'default' })
    expect(parseScope(JSON.stringify({ kind: 'preset' }))).toEqual({ kind: 'default' })
    expect(parseScope(null)).toEqual({ kind: 'default' })
    expect(sameScope({ kind: 'custom', ids: ['1', '2'] }, { kind: 'custom', ids: ['2', '1'] })).toBe(true)
  })
})

describe('filterSources', () => {
  const list = S.groups.flatMap((g) => g.sources)
  it('matches words in the name ignoring case and accents', () => {
    expect(filterSources(list, { text: 'manga' }).map((s) => s.id)).toEqual(['1', '3'])
    expect(filterSources(list, { text: 'TÚ mangá' }).map((s) => s.id)).toEqual(['3'])
  })
  it('filters by language and kind', () => {
    expect(filterSources(list, { lang: 'es' }).map((s) => s.id)).toEqual(['1', '3'])
    expect(filterSources(list, { group: 'built-in' }).map((s) => s.id)).toEqual(['1', '2'])
    expect(filterSources(list, { group: 'extensions', lang: 'en' }).map((s) => s.id)).toEqual(['4'])
  })
})

describe('arrivalOrder', () => {
  it('puts answered sources first by arrival and the slowest (pending) last', () => {
    const list = [{ id: 'a' }, { id: 'b' }, { id: 'c' }, { id: 'd' }]
    expect(arrivalOrder(list, { c: 0, a: 1 }).map((x) => x.id)).toEqual(['c', 'a', 'b', 'd'])
    expect(arrivalOrder(list, {}).map((x) => x.id)).toEqual(['a', 'b', 'c', 'd'])
  })
})

describe('parseSourceError', () => {
  it('splits the code prefix from the detail', () => {
    expect(parseSourceError('http_403: The source answered HTTP 403 (Forbidden)')).toEqual({ kind: 'http', status: 403, detail: 'The source answered HTTP 403 (Forbidden)' })
    expect(parseSourceError('parse: Not JSON (Value <!doctype …)')).toEqual({ kind: 'parse', status: null, detail: 'Not JSON (Value <!doctype …)' })
    expect(parseSourceError('network: Unable to resolve host')).toMatchObject({ kind: 'network' })
    expect(parseSourceError('cloudflare: Challenge')).toMatchObject({ kind: 'cloudflare' })
  })

  it('reads a bare code, as a timeout line sends it', () => {
    expect(parseSourceError('timeout')).toEqual({ kind: 'timeout', status: null, detail: null })
    expect(parseSourceError('http_502')).toEqual({ kind: 'http', status: 502, detail: null })
  })

  it('treats anything else as unknown and keeps it as the detail', () => {
    expect(parseSourceError('Value <!doctype of type java.lang.String')).toEqual({ kind: 'unknown', status: null, detail: 'Value <!doctype of type java.lang.String' })
    expect(parseSourceError('weird_code: text')).toEqual({ kind: 'unknown', status: null, detail: 'weird_code: text' })
    expect(parseSourceError('oops')).toEqual({ kind: 'unknown', status: null, detail: 'oops' })
    expect(parseSourceError(null)).toEqual({ kind: 'unknown', status: null, detail: null })
  })
})
