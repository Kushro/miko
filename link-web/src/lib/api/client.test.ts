import { describe, expect, it, vi } from 'vitest'
import { ApiError, createApi, isApiError, NetworkError, readNdjson } from './client'
import type { SourceSearchResultDto } from './types'

function json(status: number, body: unknown): Response {
  return new Response(body === undefined ? '' : JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } })
}

function streamOf(chunks: string[]): ReadableStream<Uint8Array> {
  const enc = new TextEncoder()
  return new ReadableStream({
    start(c) {
      for (const ch of chunks) c.enqueue(enc.encode(ch))
      c.close()
    },
  })
}

describe('createApi', () => {
  it('sends JSON to /api/v1 with the cookie and parses the answer', async () => {
    const fetch = vi.fn(async () => json(200, { previous: [{ mangaId: 1, categoryIds: [2] }] }))
    const api = createApi(fetch as unknown as typeof globalThis.fetch)
    const r = await api.move({ mangaIds: [1], addCategoryIds: [3], removeCategoryIds: [2] })
    expect(r.previous).toEqual([{ mangaId: 1, categoryIds: [2] }])
    const [url, init] = fetch.mock.calls[0] as unknown as [string, RequestInit]
    expect(url).toBe('/api/v1/library/move')
    expect(init.method).toBe('POST')
    expect(init.credentials).toBe('same-origin')
    expect((init.headers as Record<string, string>)['Content-Type']).toBe('application/json')
    expect(JSON.parse(init.body as string)).toEqual({ mangaIds: [1], addCategoryIds: [3], removeCategoryIds: [2] })
  })

  it('maps every inverse call to its path and method', async () => {
    const calls: string[] = []
    const fetch = vi.fn(async (url: string, init: RequestInit) => {
      calls.push(`${init.method} ${url}`)
      return json(200, { previous: [], ok: true })
    })
    const api = createApi(fetch as unknown as typeof globalThis.fetch)
    await api.restoreCategories([])
    await api.restoreRead([])
    await api.restoreToLibrary([])
    await api.removeFromLibrary([1])
    await api.reorderCategories([2, 1])
    await api.cancelDownloads([5])
    await api.enqueueDownloads([5])
    expect(calls).toEqual([
      'PUT /api/v1/library/categories/restore',
      'POST /api/v1/chapters/read/restore',
      'POST /api/v1/library/restore',
      'POST /api/v1/library/remove',
      'PUT /api/v1/categories/order',
      'POST /api/v1/downloads/cancel',
      'POST /api/v1/downloads',
    ])
  })

  it('turns an ErrorResponse into an ApiError with its code and extra fields', async () => {
    const api = createApi((async () => json(423, { error: 'pairing_locked', message: 'locked', retryAfterSeconds: 60 })) as unknown as typeof fetch)
    const e = await api.pair({ code: '000000', deviceName: 'x' }).catch((x) => x)
    expect(e).toBeInstanceOf(ApiError)
    expect(e.status).toBe(423)
    expect(e.code).toBe('pairing_locked')
    expect(e.body.retryAfterSeconds).toBe(60)
    expect(isApiError(e, 'pairing_locked')).toBe(true)
    expect(isApiError(e, 'pairing_closed')).toBe(false)
  })

  it('keeps a non-JSON error body as an ApiError without code', async () => {
    const api = createApi((async () => new Response('nope', { status: 404 })) as unknown as typeof fetch)
    const e = await api.manga(9).catch((x) => x)
    expect(e).toBeInstanceOf(ApiError)
    expect(e.code).toBeNull()
  })

  it('reports an unreachable phone as NetworkError', async () => {
    const api = createApi((async () => {
      throw new TypeError('Failed to fetch')
    }) as unknown as typeof fetch)
    await expect(api.session()).rejects.toBeInstanceOf(NetworkError)
  })

  it('builds query strings for refresh and per-source search', async () => {
    const urls: string[] = []
    const api = createApi((async (u: string) => {
      urls.push(u)
      return json(200, {})
    }) as unknown as typeof fetch)
    await api.manga(4, true)
    await api.chapters(4)
    await api.sourceSearch('9223372036854775807', 'blue box', 2)
    expect(urls).toEqual(['/api/v1/manga/4?refresh=true', '/api/v1/manga/4/chapters', '/api/v1/sources/9223372036854775807/search?q=blue+box&page=2'])
  })

  it('streams search results line by line as they arrive', async () => {
    const a: SourceSearchResultDto = { sourceId: '1', sourceName: 'A', page: 1, status: 'ok', manga: [], hasNextPage: false }
    const b: SourceSearchResultDto = { sourceId: '2', sourceName: 'B', page: 1, status: 'challenge', manga: [], hasNextPage: false }
    const body = JSON.stringify(a) + '\n' + JSON.stringify(b)
    const fetch = vi.fn(async () => new Response(streamOf([body.slice(0, 10), body.slice(10, 70), body.slice(70)]), { status: 200 }))
    const api = createApi(fetch as unknown as typeof globalThis.fetch)
    const got: SourceSearchResultDto[] = []
    await api.search('blue', (r) => got.push(r), { sources: ['1', '2'] })
    expect(got).toEqual([a, b])
    expect((fetch.mock.calls[0] as unknown as [string])[0]).toBe('/api/v1/search?q=blue&sources=1%2C2&perSourceLimit=20')
  })
})

describe('readNdjson', () => {
  it('handles lines split across chunks, blank lines and a missing final newline', async () => {
    const out: unknown[] = []
    for await (const v of readNdjson(streamOf(['{"a":', '1}\n\n{"b"', ':2}\n{"c":3}']))) out.push(v)
    expect(out).toEqual([{ a: 1 }, { b: 2 }, { c: 3 }])
  })

  it('decodes multi-byte characters split between chunks', async () => {
    const bytes = new TextEncoder().encode('{"t":"ñandú"}\n')
    const stream = new ReadableStream<Uint8Array>({
      start(c) {
        c.enqueue(bytes.slice(0, 9))
        c.enqueue(bytes.slice(9))
        c.close()
      },
    })
    const out: unknown[] = []
    for await (const v of readNdjson(stream)) out.push(v)
    expect(out).toEqual([{ t: 'ñandú' }])
  })
})

describe('GET dedupe and revalidation', () => {
  it('shares one request between overlapping GETs of the same URL, each with its own copy', async () => {
    let calls = 0
    const fetch = vi.fn(async () => {
      calls++
      await new Promise((r) => setTimeout(r, 5))
      return json(200, { mangaId: 1, chapters: [] })
    })
    const api = createApi(fetch as unknown as typeof globalThis.fetch)
    const [a, b] = await Promise.all([api.chapters(1), api.chapters(1)])
    expect(calls).toBe(1)
    expect(a).toEqual(b)
    expect(a).not.toBe(b)
    await api.chapters(1)
    expect(calls).toBe(2)
  })

  it('does not share different URLs or writes', async () => {
    const fetch = vi.fn(async () => json(200, { previous: [] }))
    const api = createApi(fetch as unknown as typeof globalThis.fetch)
    await Promise.all([api.chapters(1), api.chapters(1, true), api.restoreRead([]), api.restoreRead([])])
    expect(fetch).toHaveBeenCalledTimes(4)
  })

  it('asks the browser to revalidate GETs (ETag / 304) and leaves writes alone', async () => {
    const inits: RequestInit[] = []
    const api = createApi((async (_u: string, init: RequestInit) => (inits.push(init), json(200, {}))) as unknown as typeof fetch)
    await api.library()
    await api.setRead({ read: true, chapterIds: [1] })
    expect(inits[0].cache).toBe('no-cache')
    expect(inits[1].cache).toBeUndefined()
  })

  it('maps the preset endpoints', async () => {
    const calls: string[] = []
    const api = createApi((async (u: string, init: RequestInit) => (calls.push(`${init.method} ${u} ${init.body ?? ''}`), new Response(null, { status: 204 }))) as unknown as typeof fetch)
    await api.createPreset({ name: 'A', sourceIds: ['1'] })
    await api.updatePreset('A b', { name: 'C', sourceIds: ['1', '2'] })
    await api.deletePreset('C')
    expect(calls).toEqual([
      'POST /api/v1/presets {"name":"A","sourceIds":["1"]}',
      'PUT /api/v1/presets/A%20b {"name":"C","sourceIds":["1","2"]}',
      'DELETE /api/v1/presets/C ',
    ])
  })
})
