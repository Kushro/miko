import { describe, expect, it } from 'vitest'
import type { SourceDto, SourcesResponse } from './api/types'
import { effectiveFilter, hasPinned, parseSourceError, scopedGroups, sourcesParam } from './search'

const src = (id: string, pinned: boolean): SourceDto => ({ id, name: id, lang: 'en', kind: 'extension', nsfw: false, pinned, supportsLatest: true })
const withPins: SourcesResponse = {
  groups: [
    { kind: 'built-in', sources: [src('1', true), src('2', false)] },
    { kind: 'extensions', sources: [src('3', false)] },
  ],
  languages: ['en'],
}
const noPins: SourcesResponse = { groups: [{ kind: 'extensions', sources: [src('3', false)] }], languages: ['en'] }

describe('search scope', () => {
  it('detects pinned sources', () => {
    expect(hasPinned(withPins)).toBe(true)
    expect(hasPinned(noPins)).toBe(false)
    expect(hasPinned(null)).toBe(false)
  })

  it('uses the phone default until the user picks a chip', () => {
    expect(effectiveFilter(withPins, null)).toBeNull()
    expect(sourcesParam(withPins, null)).toBeUndefined()
    expect(effectiveFilter(withPins, 'all')).toBe('all')
    // "Pinned" with nothing pinned falls back to the phone default.
    expect(effectiveFilter(noPins, 'pinned')).toBeNull()
  })

  it('sends explicit ids for a pick', () => {
    expect(sourcesParam(withPins, 'pinned')).toEqual(['1'])
    expect(sourcesParam(withPins, 'all')).toEqual(['1', '2', '3'])
  })

  it('drops empty groups for Pinned', () => {
    expect(scopedGroups(withPins, 'pinned').map((g) => g.kind)).toEqual(['built-in'])
    expect(scopedGroups(withPins, null)).toHaveLength(2)
  })
})

describe('parseSourceError', () => {
  it('splits the code prefix from the detail', () => {
    expect(parseSourceError('http_403: The source answered HTTP 403 (Forbidden)')).toEqual({ kind: 'http', status: 403, detail: 'The source answered HTTP 403 (Forbidden)' })
    expect(parseSourceError('parse: Not JSON (Value <!doctype …)')).toEqual({ kind: 'parse', status: null, detail: 'Not JSON (Value <!doctype …)' })
    expect(parseSourceError('timeout: Timed out')).toMatchObject({ kind: 'timeout' })
    expect(parseSourceError('network: Unable to resolve host')).toMatchObject({ kind: 'network' })
    expect(parseSourceError('cloudflare: Challenge')).toMatchObject({ kind: 'cloudflare' })
  })

  it('treats anything else as unknown and keeps it as the detail', () => {
    expect(parseSourceError('Value <!doctype of type java.lang.String')).toEqual({ kind: 'unknown', status: null, detail: 'Value <!doctype of type java.lang.String' })
    expect(parseSourceError('weird_code: text')).toEqual({ kind: 'unknown', status: null, detail: 'weird_code: text' })
    expect(parseSourceError(null)).toEqual({ kind: 'unknown', status: null, detail: null })
    expect(parseSourceError('unknown:')).toEqual({ kind: 'unknown', status: null, detail: null })
  })
})
