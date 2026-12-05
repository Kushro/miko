// Dev-only mock of the phone (docs/features/link/api.md) as a Vite middleware, so `npm run dev`
// works without a phone. Pairing code: 123456. Controls to simulate the phone are under /__mock/
// (see README.md). Not part of the build: vite.config.ts loads it only for `vite serve`.
import { createHash } from 'node:crypto'
import type { IncomingMessage, ServerResponse } from 'node:http'
import type { Duplex } from 'node:stream'
import type { Plugin } from 'vite'
import { CATALOG, CATEGORIES, makeChapters, seedLibrary, SOURCES, type MockChapter, type MockManga } from './data.ts'

const CODE = '123456'
const COOKIE = 'miko_link'
const TOKEN = 'mock-token'

interface State {
  manga: Map<number, MockManga>
  categories: { id: number; name: string; hidden: boolean }[]
  paired: boolean
  scope: 'full' | 'read-only'
  showHidden: boolean
  incognito: boolean
  attempts: number
  lockedUntil: number
  lockout: number
  down: boolean
  silent: boolean
  queue: { chapterId: number; mangaId: number }[]
  running: boolean
  nextMangaId: number
  hits: Map<string, number>
  presets: { name: string; sourceIds: string[] }[]
  activePreset: string
  requests: number
}

function fresh(): State {
  const manga = new Map(seedLibrary().map((m) => [m.id, m]))
  return {
    manga,
    categories: CATEGORIES.map((c) => ({ ...c })),
    paired: false,
    scope: 'full',
    showHidden: false,
    incognito: false,
    attempts: 5,
    lockedUntil: 0,
    lockout: 60,
    down: false,
    silent: false,
    queue: [],
    running: true,
    nextMangaId: 100,
    hits: new Map(),
    presets: [{ name: 'Favoritas', sourceIds: [SOURCES[0].id, SOURCES[1].id, SOURCES[4].id] }],
    activePreset: '',
    requests: 0,
  }
}

let S = fresh()
const pendingFetch = new Map<number, () => void>()
const pendingChapters = new Map<number, () => void>()
const sockets = new Set<Duplex>()

// ---------- helpers ----------

const visibleCats = () => S.categories.filter((c) => S.showHidden || !c.hidden)
const visibleCatIds = () => new Set(visibleCats().map((c) => c.id))
const hiddenIds = () => new Set(S.categories.filter((c) => c.hidden && !S.showHidden).map((c) => c.id))
/** The hidden-categories rule: a title whose only categories are hidden is never sent. */
const isVisible = (m: MockManga) => !m.favorite || !m.categoryIds.length || m.categoryIds.some((c) => !hiddenIds().has(c))
const library = () => [...S.manga.values()].filter((m) => m.favorite && isVisible(m))
const source = (id: string) => SOURCES.find((s) => s.id === id)!
const coverUrl = (m: MockManga) => `/img/cover/${m.id}?v=1`
const chName = (c: MockChapter) => `Capítulo ${c.number}`

function libDto(m: MockManga) {
  const vis = visibleCatIds()
  const next = m.chapters.find((c) => !c.read)
  return {
    id: m.id,
    title: m.title,
    author: m.author,
    sourceId: m.sourceId,
    sourceName: source(m.sourceId).name,
    coverUrl: coverUrl(m),
    status: m.status,
    categoryIds: m.categoryIds.filter((c) => vis.has(c)),
    unreadCount: m.chapters.filter((c) => !c.read).length,
    readCount: m.chapters.filter((c) => c.read).length,
    chapterCount: m.chapters.length,
    downloadedCount: m.chapters.filter((c) => c.download === 'downloaded').length,
    dateAdded: m.dateAdded,
    lastReadAt: m.lastReadAt,
    nextChapterId: next?.id ?? null,
  }
}

function categoriesDto() {
  const lib = library()
  const cats = visibleCats().map((c, i) => ({ id: c.id, name: c.name, order: i + 1, hidden: c.hidden, system: false, mangaCount: lib.filter((m) => m.categoryIds.includes(c.id)).length }))
  const uncategorised = lib.filter((m) => !m.categoryIds.some((c) => visibleCatIds().has(c)) && !m.categoryIds.length).length
  return uncategorised ? [{ id: 0, name: '', order: 0, hidden: false, system: true, mangaCount: uncategorised }, ...cats] : cats
}

function libraryDto() {
  const lib = library()
  const byTitle = (a: MockManga, b: MockManga) => a.title.localeCompare(b.title, 'es')
  const categories = categoriesDto()
  return {
    categories,
    manga: lib.map(libDto),
    order: categories.map((c) => ({
      categoryId: c.id,
      mangaIds: lib.filter((m) => (c.id === 0 ? !m.categoryIds.length : m.categoryIds.includes(c.id))).sort(byTitle).map((m) => m.id),
    })),
    allOrder: lib.slice().sort(byTitle).map((m) => m.id),
  }
}

function chapterDto(c: MockChapter) {
  return {
    id: c.id,
    mangaId: c.mangaId,
    name: chName(c),
    number: c.number,
    scanlator: null,
    uploadDate: c.uploadDate,
    read: c.read,
    bookmark: c.bookmark,
    lastPageRead: c.lastPageRead,
    download: c.download,
    downloadProgress: c.download === 'downloading' ? c.progress : null,
  }
}

function findChapter(id: number): [MockManga, MockChapter] | null {
  for (const m of S.manga.values()) {
    const c = m.chapters.find((x) => x.id === id)
    if (c) return [m, c]
  }
  return null
}

function hitFor(title: string, srcIndex: number, author: string, hue: number, total: number): MockManga {
  const key = `${srcIndex}:${title}`
  const known = S.hits.get(key)
  if (known && S.manga.has(known)) return S.manga.get(known)!
  const lib = [...S.manga.values()].find((m) => m.title === title && m.sourceId === SOURCES[srcIndex].id)
  if (lib) {
    S.hits.set(key, lib.id)
    return lib
  }
  const id = S.nextMangaId++
  const m: MockManga = {
    id,
    title,
    author,
    sourceId: SOURCES[srcIndex].id,
    status: 'ongoing',
    genres: [],
    description: '',
    favorite: false,
    dateAdded: 0,
    categoryIds: [],
    hue,
    // Like a fresh search hit: no details and no chapters until something asks the source.
    chapters: [],
    lastReadAt: null,
  }
  pendingFetch.set(id, () => {
    m.description = `${title}: sinopsis traída de la fuente al abrir el título (simulada).`
    m.genres = ['Acción', 'Aventura']
  })
  pendingChapters.set(id, () => (m.chapters = makeChapters(id, total, 0, 0, hue, false)))
  S.manga.set(id, m)
  S.hits.set(key, id)
  return m
}

const norm = (t: string) => t.toLowerCase().normalize('NFD').replace(/[^a-z0-9]+/g, ' ').trim()
function dice(a: string, b: string): number {
  const g = (s: string) => {
    const m = new Map<string, number>()
    for (let i = 0; i < s.length - 1; i++) m.set(s.slice(i, i + 2), (m.get(s.slice(i, i + 2)) ?? 0) + 1)
    return m
  }
  const A = g(a)
  const B = g(b)
  let hit = 0
  let n = 0
  A.forEach((v, k) => {
    n += v
    hit += Math.min(v, B.get(k) ?? 0)
  })
  B.forEach((v) => (n += v))
  return n ? (2 * hit) / n : 0
}

// ---------- WebSocket (just enough of RFC 6455 to push text frames) ----------

function frame(payload: Buffer, opcode: number): Buffer {
  const len = payload.length
  const head = len < 126 ? Buffer.from([0x80 | opcode, len]) : len < 65536 ? Buffer.from([0x80 | opcode, 126, len >> 8, len & 255]) : Buffer.alloc(10)
  if (len >= 65536) {
    head[0] = 0x80 | opcode
    head[1] = 127
    head.writeBigUInt64BE(BigInt(len), 2)
  }
  return Buffer.concat([head, payload])
}

function emit(ev: Record<string, unknown>) {
  if (S.down) return
  const data = frame(Buffer.from(JSON.stringify(ev)), 1)
  for (const s of sockets) s.write(data)
}

function closeAll(code: number) {
  const p = Buffer.alloc(2)
  p.writeUInt16BE(code)
  for (const s of sockets) {
    s.write(frame(p, 8))
    s.end()
  }
  sockets.clear()
}

function upgrade(req: IncomingMessage, socket: Duplex) {
  if (!req.url?.startsWith('/api/v1/ws')) return
  if (S.down) {
    socket.destroy()
    return
  }
  if (!authed(req)) {
    socket.end('HTTP/1.1 401 Unauthorized\r\n\r\n')
    return
  }
  const accept = createHash('sha1')
    .update(`${req.headers['sec-websocket-key']}258EAFA5-E914-47DA-95CA-C5AB0DC85B11`)
    .digest('base64')
  socket.write(`HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: ${accept}\r\n\r\n`)
  sockets.add(socket)
  socket.on('data', (buf: Buffer) => {
    if ((buf[0] & 0x0f) === 8) {
      sockets.delete(socket)
      socket.end()
    }
  })
  socket.on('close', () => sockets.delete(socket))
  socket.on('error', () => sockets.delete(socket))
}

setInterval(() => !S.silent && emit({ type: 'heartbeat', serverTime: Date.now() }), 15_000).unref?.()

// Download queue: one chapter at a time, progress events at most twice a second.
setInterval(() => {
  if (!S.running || S.down || !S.queue.length) return
  const head = S.queue[0]
  const found = findChapter(head.chapterId)
  if (!found) {
    S.queue.shift()
    return
  }
  const [, c] = found
  c.download = 'downloading'
  c.progress = Math.min(100, c.progress + 9 + Math.round(Math.random() * 14))
  if (c.progress >= 100) {
    c.download = 'downloaded'
    S.queue.shift()
    emit({ type: 'download.progress', mangaId: c.mangaId, chapterId: c.id, state: 'downloaded', progress: 100 })
    emit({ type: 'library.changed', mangaIds: [c.mangaId] })
    if (!S.queue.length) emit({ type: 'download.queue', running: S.running })
  } else emit({ type: 'download.progress', mangaId: c.mangaId, chapterId: c.id, state: 'downloading', progress: c.progress })
}, 500).unref?.()

// ---------- HTTP ----------

function authed(req: IncomingMessage): boolean {
  return S.paired && (req.headers.cookie ?? '').split(/;\s*/).includes(`${COOKIE}=${TOKEN}`)
}

/** GETs that answer If-None-Match with 304, like the server (api.md, conditional GETs). */
const ETAG_PATHS = [/^\/api\/v1\/(library|categories|sources)$/, /^\/api\/v1\/manga\/\d+(\/chapters)?$/]

function send(res: ServerResponse, status: number, body?: unknown, headers: Record<string, string> = {}) {
  const text = body === undefined ? '' : JSON.stringify(body)
  const req = res.req
  const path = new URL(req?.url ?? '/', 'http://mock').pathname
  if (status === 200 && req?.method === 'GET' && ETAG_PATHS.some((r) => r.test(path))) {
    const tag = `W/"${createHash('sha256').update(text).digest('base64url').slice(0, 22)}"`
    headers = { ...headers, ETag: tag }
    if (req.headers['if-none-match'] === tag) {
      res.writeHead(304, { ETag: tag })
      res.end()
      return
    }
  }
  res.writeHead(status, { 'Content-Type': 'application/json; charset=utf-8', ...headers })
  res.end(text)
}

const err = (res: ServerResponse, status: number, error: string, extra: Record<string, unknown> = {}) => send(res, status, { error, message: error, ...extra })
const ok = (res: ServerResponse) => send(res, 200, { ok: true })

async function readBody(req: IncomingMessage): Promise<Record<string, unknown>> {
  const chunks: Buffer[] = []
  for await (const c of req) chunks.push(c as Buffer)
  const text = Buffer.concat(chunks).toString('utf8')
  return text ? JSON.parse(text) : {}
}

function svg(res: ServerResponse, body: string) {
  res.writeHead(200, { 'Content-Type': 'image/svg+xml', 'Cache-Control': 'private, max-age=60' })
  res.end(body)
}

const esc = (s: string) => s.replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' })[c]!)

function coverSvg(m: MockManga) {
  const h = m.hue
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 200 300"><defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="hsl(${h} 46% 40%)"/><stop offset="1" stop-color="hsl(${h + 38} 52% 20%)"/></linearGradient></defs><rect width="200" height="300" fill="url(#g)"/><text x="196" y="96" text-anchor="end" font-family="sans-serif" font-weight="700" font-size="110" fill="rgba(255,255,255,.2)">${esc(m.title[0])}</text></svg>`
}

function pageSvg(m: MockManga, c: MockChapter, p: number) {
  const layouts = [
    [[0, 0, 2, 2], [0, 2, 1, 1.4], [1, 2, 1, 1.4], [0, 3.4, 2, 2]],
    [[0, 0, 1.3, 1.3], [1.3, 0, 1, 3.3], [0, 1.3, 1.3, 2], [0, 3.3, 2.3, 1.3]],
    [[0, 0, 2, 2], [2, 0, 1, 1], [2, 1, 1, 1], [0, 2, 3, 1]],
    [[0, 0, 1, 1], [0, 1, 1, 2.4], [0, 3.4, 1, 1]],
  ]
  const l = layouts[(p * 7 + c.number + m.hue) % 4]
  const W = Math.max(...l.map((r) => r[0] + r[2]))
  const H = Math.max(...l.map((r) => r[1] + r[3]))
  const sx = 640 / W
  const sy = 900 / H
  const panels = l
    .map(([x, y, w, h], i) => {
      const a = (p * 53 + i * 71 + m.hue) % 360
      return `<rect x="${30 + x * sx + 6}" y="${30 + y * sy + 6}" width="${w * sx - 12}" height="${h * sy - 12}" fill="hsl(${a} 12% ${80 + (i % 3) * 4}%)" stroke="#1c1a1a" stroke-width="4"/>${i % 2 ? '' : `<circle cx="${30 + x * sx + w * sx * 0.3}" cy="${30 + y * sy + h * sy * 0.35}" r="${Math.min(w * sx, h * sy) * 0.18}" fill="#f4f1ee" stroke="#1c1a1a" stroke-width="4"/>`}`
    })
    .join('')
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 700 960"><rect width="700" height="960" fill="#f4f1ee"/>${panels}<text x="670" y="950" text-anchor="end" font-family="sans-serif" font-size="20" fill="#1c1a1a">${esc(m.title)} · ${c.number} · ${p + 1}</text></svg>`
}

function sourceIconSvg(id: string) {
  const s = source(id)
  const h = (Number(BigInt(id) % 360n) + 360) % 360
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 40 40"><rect width="40" height="40" rx="8" fill="hsl(${h} 50% 40%)"/><text x="20" y="27" text-anchor="middle" font-family="sans-serif" font-weight="700" font-size="20" fill="#fff">${esc(s?.name[0] ?? '?')}</text></svg>`
}

function sourcesDto() {
  const dto = (s: (typeof SOURCES)[number]) => ({ id: s.id, name: s.name, lang: s.lang, kind: s.kind, nsfw: false, pinned: !!s.pinned, supportsLatest: true, iconUrl: `/img/source/${s.id}` })
  return {
    groups: [
      { kind: 'built-in', sources: SOURCES.filter((s) => s.kind.startsWith('built-in')).map(dto) },
      { kind: 'extensions', sources: SOURCES.filter((s) => s.kind.startsWith('extension')).map(dto) },
    ],
    languages: ['es', 'en'],
    presets: S.presets.map((p) => ({ name: p.name, sourceIds: p.sourceIds, active: p.name === S.activePreset })),
  }
}

/** The phone's default global-search scope: active preset, else pinned, else all. */
function defaultScope(): number[] {
  const preset = S.presets.find((p) => p.name === S.activePreset)
  const all = SOURCES.map((_, i) => i)
  if (preset) return all.filter((i) => preset.sourceIds.includes(SOURCES[i].id))
  const pinned = all.filter((i) => SOURCES[i].pinned)
  return pinned.length ? pinned : all
}

function searchSource(srcIndex: number, q: string, page: number, limit = 20) {
  const s = SOURCES[srcIndex]
  if (s.slow) return { sourceId: s.id, sourceName: s.name, page, status: 'error', manga: [], hasNextPage: false, error: 'timeout' }
  if (s.challenge) return { sourceId: s.id, sourceName: s.name, page, status: 'challenge', manga: [], hasNextPage: false }
  if (s.fail) return { sourceId: s.id, sourceName: s.name, page, status: 'error', manga: [], hasNextPage: false, error: 'parse: The source sent something that is not JSON (Value <!doctype of type java.lang.String cannot be converted to JSONObject)' }
  const nq = norm(q)
  const found = CATALOG.filter(([title, src]) => src === srcIndex && norm(title).includes(nq))
  const all = page === 1 ? found : found.length > 1 ? found.slice(0, 1).map(([t, ...rest]) => [`${t} (${page})`, ...rest] as typeof found[number]) : []
  return {
    sourceId: s.id,
    sourceName: s.name,
    page,
    status: 'ok',
    manga: all.slice(0, limit).map(([title, src, author, hue, total]) => {
      const m = hitFor(title, src, author, hue, total)
      return { mangaId: m.id, sourceId: s.id, title: m.title, coverUrl: coverUrl(m), author: m.author, inLibrary: m.favorite }
    }),
    hasNextPage: page === 1 && found.length > 1,
  }
}

function libraryChanged(ids: number[] = []) {
  emit({ type: 'library.changed', mangaIds: ids })
}

async function api(req: IncomingMessage, res: ServerResponse, path: string, url: URL): Promise<void> {
  const method = req.method ?? 'GET'
  let m: RegExpExecArray | null

  if (path === '/pair' && method === 'POST') {
    const body = await readBody(req)
    const now = Date.now()
    if (now < S.lockedUntil) return err(res, 423, 'pairing_locked', { retryAfterSeconds: Math.ceil((S.lockedUntil - now) / 1000) })
    if (String(body.code) !== CODE) {
      S.attempts--
      if (S.attempts <= 0) {
        S.lockedUntil = now + S.lockout * 1000
        const retry = S.lockout
        S.lockout *= 2
        S.attempts = 5
        return err(res, 429, 'too_many_attempts', { retryAfterSeconds: retry })
      }
      return err(res, 401, 'invalid_code', { attemptsLeft: S.attempts })
    }
    S.paired = true
    S.attempts = 5
    return send(res, 200, sessionDto(String(body.deviceName ?? 'Browser')), { 'Set-Cookie': `${COOKIE}=${TOKEN}; HttpOnly; SameSite=Strict; Path=/` })
  }

  if (!authed(req)) return err(res, 401, 'not_paired')
  const full = () => {
    if (S.scope === 'read-only') {
      err(res, 403, 'read_only')
      return false
    }
    return true
  }

  if (path === '/session' && method === 'GET') return send(res, 200, sessionDto(deviceName))
  if (path === '/session' && method === 'DELETE') {
    S.paired = false
    closeAll(4401)
    return send(res, 200, { ok: true }, { 'Set-Cookie': `${COOKIE}=; Max-Age=0; Path=/` })
  }
  if (path === '/settings') return send(res, 200, settingsDto())
  if (path === '/library') return send(res, 200, libraryDto())
  if (path === '/categories') return send(res, 200, { categories: categoriesDto() })
  if (path === '/categories/order' && method === 'PUT') {
    if (!full()) return
    const body = await readBody(req)
    const ids = body.categoryIds as number[]
    const vis = visibleCats().map((c) => c.id)
    if (ids.length !== vis.length || !ids.every((id) => vis.includes(id))) return err(res, 400, 'bad_request')
    const previous = vis
    const hidden = S.categories.filter((c) => !vis.includes(c.id))
    S.categories = [...ids.map((id) => S.categories.find((c) => c.id === id)!), ...hidden]
    emit({ type: 'categories.changed' })
    return send(res, 200, { previous })
  }
  if (path === '/sources') return send(res, 200, sourcesDto())
  if (path === '/presets' && method === 'POST') {
    if (!full()) return
    const body = await readBody(req)
    const name = String(body.name ?? '').trim()
    const ids = ((body.sourceIds as string[]) ?? []).filter((id) => SOURCES.some((x) => x.id === id))
    if (!name || !ids.length) return err(res, 400, 'bad_request')
    if (S.presets.some((p) => p.name === name)) return err(res, 409, 'preset_exists')
    S.presets.push({ name, sourceIds: ids })
    emit({ type: 'sources.changed' })
    return send(res, 201, { name, sourceIds: ids, active: false })
  }
  if ((m = /^\/presets\/(.+)$/.exec(path))) {
    if (!full()) return
    const name = decodeURIComponent(m[1])
    const preset = S.presets.find((p) => p.name === name)
    if (!preset) return err(res, 404, 'not_found')
    if (method === 'DELETE') {
      S.presets = S.presets.filter((p) => p !== preset)
      if (S.activePreset === name) S.activePreset = ''
      emit({ type: 'sources.changed' })
      res.writeHead(204)
      return res.end()
    }
    if (method === 'PUT') {
      const body = await readBody(req)
      const next = String(body.name ?? '').trim()
      const ids = ((body.sourceIds as string[]) ?? []).filter((id) => SOURCES.some((x) => x.id === id))
      if (!next || !ids.length) return err(res, 400, 'bad_request')
      if (next !== name && S.presets.some((p) => p.name === next)) return err(res, 409, 'preset_exists')
      if (S.activePreset === name) S.activePreset = next
      preset.name = next
      preset.sourceIds = ids
      emit({ type: 'sources.changed' })
      return send(res, 200, { name: next, sourceIds: ids, active: S.activePreset === next })
    }
  }
  if (path === '/search') {
    const q = url.searchParams.get('q') ?? ''
    if (!q.trim()) return err(res, 400, 'bad_request')
    res.writeHead(200, { 'Content-Type': 'application/x-ndjson' })
    // Without `sources`, the phone's default scope (active preset, else pinned, else all).
    const wanted = url.searchParams.get('sources')?.split(',')
    const limit = Math.min(50, Math.max(1, Number(url.searchParams.get('perSourceLimit') ?? 20)))
    const order = wanted ? SOURCES.map((_, i) => i).filter((i) => wanted.includes(SOURCES[i].id)) : defaultScope()
    if (!order.length) return res.end()
    let left = order.length
    const started = Date.now()
    const timers = order.map((i) =>
      setTimeout(
        () => {
          res.write(`${JSON.stringify({ ...searchSource(i, q, 1, limit), elapsedMs: Date.now() - started })}\n`)
          if (--left === 0) res.end()
        },
        SOURCES[i].slow ? 6000 : 350 + i * 260 + Math.round(Math.random() * 200),
      ),
    )
    res.on('close', () => timers.forEach(clearTimeout))
    return
  }
  if ((m = /^\/sources\/(\d+)\/search$/.exec(path))) {
    const i = SOURCES.findIndex((s) => s.id === m![1])
    if (i < 0) return err(res, 404, 'not_found')
    const r = searchSource(i, url.searchParams.get('q') ?? '', Number(url.searchParams.get('page') ?? 1))
    if (r.status === 'challenge') return err(res, 503, 'challenge_required', { sourceName: r.sourceName })
    if (r.status === 'error') return err(res, 502, 'source_error', { sourceName: r.sourceName, message: r.error ?? 'source_error' })
    return send(res, 200, r)
  }
  if (path === '/manga/check' && method === 'POST') {
    const body = await readBody(req)
    const hit = S.manga.get(Number(body.mangaId))
    if (!hit) return err(res, 404, 'not_found')
    const lib = library().filter((x) => x.id !== hit.id)
    const exact = lib.filter((x) => x.title.toLowerCase() === hit.title.toLowerCase())
    const possible = lib
      .filter((x) => !exact.includes(x))
      .map((x) => ({ x, s: dice(norm(hit.title), norm(x.title)) }))
      .filter((p) => p.s >= 0.8 || norm(p.x.title).includes(norm(hit.title)) || norm(hit.title).includes(norm(p.x.title)))
      .slice(0, 5)
      .map((p) => p.x)
    return send(res, 200, {
      inLibrary: hit.favorite,
      duplicates: [...exact.map((d) => ({ manga: libDto(d), kind: 'exact' })), ...possible.map((d) => ({ manga: libDto(d), kind: 'possible' }))],
      defaultCategoryIds: [2],
    })
  }
  if (path === '/manga' && method === 'POST') {
    if (!full()) return
    const body = await readBody(req)
    const hit = S.manga.get(Number(body.mangaId))
    if (!hit) return err(res, 404, 'not_found')
    if (hit.favorite) return err(res, 409, 'already_in_library', { mangaId: hit.id })
    const dups = library().filter((x) => dice(norm(hit.title), norm(x.title)) >= 0.8)
    if (!body.force && dups.length) return err(res, 409, 'duplicate', { duplicates: dups.map((d) => ({ manga: libDto(d), kind: 'possible' })) })
    hit.favorite = true
    hit.dateAdded = Date.now()
    hit.categoryIds = (body.categoryIds as number[] | null) ?? [2]
    libraryChanged([hit.id])
    // Like the phone: answer as soon as it is a favourite; details and chapters follow in the background.
    const detailsPending = pendingFetch.has(hit.id) || pendingChapters.has(hit.id)
    if (detailsPending) {
      setTimeout(() => {
        pendingFetch.get(hit.id)?.()
        pendingChapters.get(hit.id)?.()
        pendingFetch.delete(hit.id)
        pendingChapters.delete(hit.id)
        emit({ type: 'manga.changed', mangaId: hit.id })
        libraryChanged([hit.id])
      }, 1500)
    }
    return send(res, 201, { mangaId: hit.id, categoryIds: hit.categoryIds.filter((c) => visibleCatIds().has(c)), detailsPending })
  }
  if (path === '/manga/migrate' && method === 'POST') {
    if (!full()) return
    const body = await readBody(req)
    const from = S.manga.get(Number(body.fromMangaId))
    const to = S.manga.get(Number(body.toMangaId))
    if (!from || !to) return err(res, 404, 'not_found')
    to.favorite = true
    to.dateAdded = from.dateAdded
    to.categoryIds = [...from.categoryIds]
    for (const c of to.chapters) c.read = from.chapters.some((f) => f.number === c.number && f.read)
    if (body.replace !== false) from.favorite = false
    libraryChanged()
    return send(res, 200, { mangaId: to.id })
  }
  if (path === '/library/categories' && method === 'PUT') {
    if (!full()) return
    const body = await readBody(req)
    const previous = setCats(body.mangaIds as number[], () => body.categoryIds as number[])
    return send(res, 200, { previous })
  }
  if (path === '/library/move' && method === 'POST') {
    if (!full()) return
    const body = await readBody(req)
    const add = (body.addCategoryIds as number[]) ?? []
    const remove = (body.removeCategoryIds as number[]) ?? []
    const previous = setCats(body.mangaIds as number[], (cur) => [...new Set([...cur.filter((c) => !remove.includes(c)), ...add])])
    return send(res, 200, { previous })
  }
  if (path === '/library/categories/restore' && method === 'PUT') {
    if (!full()) return
    const body = await readBody(req)
    const entries = body.entries as { mangaId: number; categoryIds: number[] }[]
    const previous = entries.flatMap((e) => setCats([e.mangaId], () => e.categoryIds))
    return send(res, 200, { previous })
  }
  if (path === '/chapters/read' && method === 'POST') {
    if (!full()) return
    const body = await readBody(req)
    const chapters = [...((body.chapterIds as number[]) ?? []).map((id) => findChapter(id)?.[1]), ...((body.mangaIds as number[]) ?? []).flatMap((id) => S.manga.get(id)?.chapters ?? [])].filter(
      (c): c is MockChapter => !!c,
    )
    const read = !!body.read
    const previous = chapters.filter((c) => c.read !== read).map((c) => ({ chapterId: c.id, read: c.read, lastPageRead: c.lastPageRead }))
    for (const c of chapters) {
      c.read = read
      if (read) c.lastPageRead = 0
    }
    libraryChanged([...new Set(chapters.map((c) => c.mangaId))])
    return send(res, 200, { previous })
  }
  if (path === '/chapters/read/restore' && method === 'POST') {
    if (!full()) return
    const body = await readBody(req)
    const previous: unknown[] = []
    const ids = new Set<number>()
    for (const e of body.entries as { chapterId: number; read: boolean; lastPageRead: number }[]) {
      const c = findChapter(e.chapterId)?.[1]
      if (!c) continue
      previous.push({ chapterId: c.id, read: c.read, lastPageRead: c.lastPageRead })
      c.read = e.read
      c.lastPageRead = e.lastPageRead
      ids.add(c.mangaId)
    }
    libraryChanged([...ids])
    return send(res, 200, { previous })
  }
  if (path === '/library/remove' && method === 'POST') {
    if (!full()) return
    const body = await readBody(req)
    const previous = (body.mangaIds as number[])
      .map((id) => S.manga.get(id))
      .filter((x): x is MockManga => !!x && x.favorite)
      .map((x) => {
        x.favorite = false
        return { mangaId: x.id, categoryIds: x.categoryIds, dateAdded: x.dateAdded }
      })
    libraryChanged(previous.map((p) => p.mangaId))
    return send(res, 200, { previous })
  }
  if (path === '/library/restore' && method === 'POST') {
    if (!full()) return
    const body = await readBody(req)
    for (const e of body.entries as { mangaId: number; categoryIds: number[]; dateAdded: number }[]) {
      const x = S.manga.get(e.mangaId)
      if (!x) continue
      x.favorite = true
      x.categoryIds = e.categoryIds
      x.dateAdded = e.dateAdded
    }
    libraryChanged()
    return ok(res)
  }
  if ((m = /^\/manga\/(\d+)$/.exec(path))) {
    const x = S.manga.get(Number(m[1]))
    if (!x || (x.favorite && !isVisible(x))) return err(res, 404, 'not_found')
    const s = source(x.sourceId)
    // An uninitialised title (or refresh=true) is fetched from the source first: that takes a while.
    const fetchIt = pendingFetch.get(x.id)
    if (fetchIt || url.searchParams.get('refresh') === 'true') {
      pendingFetch.delete(x.id)
      fetchIt?.()
      await new Promise((r) => setTimeout(r, 1800))
      // The phone emits a burst: details saved, then library counts.
      emit({ type: 'manga.changed', mangaId: x.id })
      libraryChanged([x.id])
    }
    return send(res, 200, {
      id: x.id,
      title: x.title,
      author: x.author,
      artist: null,
      description: x.description,
      genres: x.genres,
      status: x.status,
      sourceId: x.sourceId,
      sourceName: s.name,
      sourceKind: s.kind,
      coverUrl: coverUrl(x),
      webUrl: null,
      inLibrary: x.favorite,
      categoryIds: x.categoryIds.filter((c) => visibleCatIds().has(c)),
      dateAdded: x.dateAdded,
      lastUpdatedAt: null,
      chapterCount: x.chapters.length,
      unreadCount: x.chapters.filter((c) => !c.read).length,
    })
  }
  if ((m = /^\/manga\/(\d+)\/chapters$/.exec(path))) {
    const x = S.manga.get(Number(m[1]))
    if (!x) return err(res, 404, 'not_found')
    // Like the phone: a title with no chapters yet syncs them from the source first.
    if (url.searchParams.get('refresh') === 'true' || pendingChapters.has(x.id)) {
      pendingChapters.get(x.id)?.()
      pendingChapters.delete(x.id)
      await new Promise((r) => setTimeout(r, 1200))
      emit({ type: 'manga.changed', mangaId: x.id })
      libraryChanged([x.id])
    }
    return send(res, 200, { mangaId: x.id, chapters: x.chapters.slice().reverse().map(chapterDto) })
  }
  if ((m = /^\/chapters\/(\d+)\/pages$/.exec(path))) {
    const f = findChapter(Number(m[1]))
    if (!f) return err(res, 404, 'not_found')
    const [x, c] = f
    const i = x.chapters.indexOf(c)
    return send(res, 200, {
      chapterId: c.id,
      mangaId: x.id,
      chapterName: chName(c),
      pages: Array.from({ length: c.pages }, (_, p) => ({ index: p, url: `/img/page/${c.id}/${p}` })),
      startPage: c.read ? 0 : c.lastPageRead,
      prevChapterId: x.chapters[i - 1]?.id ?? null,
      nextChapterId: x.chapters[i + 1]?.id ?? null,
      incognito: S.incognito,
    })
  }
  if ((m = /^\/chapters\/(\d+)\/progress$/.exec(path)) && method === 'PUT') {
    const f = findChapter(Number(m[1]))
    if (!f) return err(res, 404, 'not_found')
    const body = await readBody(req)
    const [x, c] = f
    if (S.incognito) return send(res, 200, { saved: false, read: c.read, trackersUpdated: false })
    const page = Number(body.page)
    const finished = !!body.finished || page === Number(body.totalPages) - 1
    c.lastPageRead = page
    x.lastReadAt = Date.now()
    if (finished) c.read = true
    emit({ type: 'chapter.progress', mangaId: x.id, chapterId: c.id, page, read: c.read, deviceId: 'mock-device' })
    if (finished) libraryChanged([x.id])
    return send(res, 200, { saved: true, read: c.read, trackersUpdated: finished })
  }
  if (path === '/downloads' && method === 'GET') return send(res, 200, queueDto())
  if (path === '/downloads' && method === 'POST') {
    if (!full()) return
    const body = await readBody(req)
    for (const id of body.chapterIds as number[]) {
      const f = findChapter(id)
      if (!f || f[1].download === 'downloaded' || S.queue.some((q) => q.chapterId === id)) continue
      f[1].download = 'queued'
      f[1].progress = 0
      S.queue.push({ chapterId: id, mangaId: f[0].id })
      emit({ type: 'download.progress', mangaId: f[0].id, chapterId: id, state: 'queued', progress: 0 })
    }
    emit({ type: 'download.queue', running: S.running })
    return ok(res)
  }
  if (path === '/downloads/pause' && method === 'POST') {
    if (!full()) return
    S.running = false
    emit({ type: 'download.queue', running: false })
    return ok(res)
  }
  if (path === '/downloads/resume' && method === 'POST') {
    if (!full()) return
    S.running = true
    emit({ type: 'download.queue', running: true })
    return ok(res)
  }
  if (path === '/downloads/cancel' && method === 'POST') {
    if (!full()) return
    const body = await readBody(req)
    const ids = body.chapterIds as number[]
    S.queue = S.queue.filter((q) => !ids.includes(q.chapterId))
    for (const id of ids) {
      const f = findChapter(id)
      if (f && f[1].download !== 'downloaded') {
        f[1].download = 'none'
        f[1].progress = 0
        emit({ type: 'download.progress', mangaId: f[0].id, chapterId: id, state: 'none', progress: 0 })
      }
    }
    emit({ type: 'download.queue', running: S.running })
    return ok(res)
  }
  return err(res, 404, 'not_found')
}

let deviceName = 'Browser'

function sessionDto(name: string) {
  deviceName = name
  return {
    deviceId: 'mock-device',
    deviceName: name,
    scope: S.scope,
    pairedAt: Date.now(),
    phone: { model: 'Pixel 8', appVersion: '1.4.0-dev', batteryPercent: 78, charging: false, wifiName: 'Casa', incognito: S.incognito },
  }
}

function settingsDto() {
  return {
    showHiddenCategories: S.showHidden,
    saveProgress: true,
    updateTrackers: true,
    incognito: S.incognito,
    defaultCategoryId: 2,
    readerMode: 'webtoon',
    preloadPages: 4,
    showNsfwSources: false,
    autoStopMinutes: 15,
  }
}

function queueDto() {
  return {
    running: S.running,
    waitingReason: null,
    items: S.queue.map((q) => {
      const [x, c] = findChapter(q.chapterId)!
      return {
        chapterId: c.id,
        mangaId: x.id,
        mangaTitle: x.title,
        chapterName: chName(c),
        state: c.download,
        progress: c.progress,
        pagesDownloaded: Math.round((c.progress / 100) * c.pages),
        totalPages: c.pages,
      }
    }),
  }
}

function setCats(ids: number[], next: (cur: number[]) => number[]) {
  const hidden = hiddenIds()
  const previous: { mangaId: number; categoryIds: number[] }[] = []
  for (const id of ids) {
    const mm = S.manga.get(id)
    if (!mm) continue
    previous.push({ mangaId: id, categoryIds: mm.categoryIds.filter((c) => !hidden.has(c)) })
    const kept = mm.categoryIds.filter((c) => hidden.has(c))
    mm.categoryIds = [...new Set([...next(mm.categoryIds.filter((c) => !hidden.has(c))), ...kept])]
  }
  libraryChanged(ids)
  return previous
}

// ---------- phone simulation (/__mock/…) ----------

function control(path: string, url: URL, res: ServerResponse) {
  const done = (what: string) => {
    res.writeHead(200, { 'Content-Type': 'text/plain; charset=utf-8' })
    res.end(`${what}\n`)
  }
  switch (path) {
    case '/reset':
      closeAll(1001)
      S = fresh()
      return done('reset (unpaired)')
    case '/scope':
      S.scope = S.scope === 'full' ? 'read-only' : 'full'
      emit({ type: 'scope.changed', scope: S.scope })
      return done(`scope: ${S.scope}`)
    case '/preset': {
      const name = url.searchParams.get('name') ?? ''
      S.activePreset = S.presets.some((p) => p.name === name) ? name : ''
      emit({ type: 'sources.changed' })
      return done(`active preset: ${S.activePreset || '(none)'}`)
    }
    case '/pin': {
      const s = SOURCES.find((x) => x.name === url.searchParams.get('name'))
      if (!s) return done('usage: /__mock/pin?name=<source name>')
      s.pinned = !s.pinned
      emit({ type: 'sources.changed' })
      return done(`${s.name} pinned: ${s.pinned}`)
    }
    case '/hidden':
      S.showHidden = !S.showHidden
      emit({ type: 'settings.changed' })
      return done(`show hidden categories: ${S.showHidden}`)
    case '/incognito':
      S.incognito = !S.incognito
      emit({ type: 'settings.changed' })
      return done(`incognito: ${S.incognito}`)
    case '/add': {
      const pick = CATALOG.find(([title, src]) => !library().some((m) => m.title === title && m.sourceId === SOURCES[src].id))
      if (!pick) return done('nothing left to add')
      const m = hitFor(...pick)
      m.favorite = true
      m.dateAdded = Date.now()
      m.categoryIds = [2]
      libraryChanged([m.id])
      return done(`added ${m.title}`)
    }
    case '/read': {
      const f = findChapter(Number(url.searchParams.get('chapter')))
      if (!f) return done('usage: /__mock/read?chapter=<id>&page=<n>')
      const page = Number(url.searchParams.get('page') ?? f[1].lastPageRead + 1)
      f[1].lastPageRead = page
      if (page >= f[1].pages - 1) f[1].read = true
      emit({ type: 'chapter.progress', mangaId: f[0].id, chapterId: f[1].id, page, read: f[1].read, deviceId: null })
      libraryChanged([f[0].id])
      return done(`phone read ${f[0].title} ${chName(f[1])} page ${page + 1}`)
    }
    case '/revoke':
      S.paired = false
      emit({ type: 'session.revoked' })
      closeAll(4401)
      return done('revoked')
    case '/silence':
      S.silent = !S.silent
      return done(`heartbeat ${S.silent ? 'paused (the web drops after 35 s)' : 'resumed'}`)
    case '/down':
      S.down = true
      for (const s of sockets) s.destroy()
      sockets.clear()
      return done('phone unreachable')
    case '/stop':
      emit({ type: 'link.stopping', reason: url.searchParams.get('reason') ?? 'user' })
      closeAll(1001)
      S.down = true
      return done('link stopped')
    case '/up':
      S.down = false
      return done('phone reachable')
    default:
      return done('controls: reset scope preset?name= pin?name= hidden incognito add read?chapter=&page= revoke silence down stop?reason= up')
  }
}

export function linkMock(): Plugin {
  return {
    name: 'miko-link-mock',
    apply: 'serve',
    configureServer(server) {
      server.httpServer?.on('upgrade', (req: IncomingMessage, socket: Duplex) => upgrade(req, socket))
      server.middlewares.use((req, res, next) => {
        const url = new URL(req.url ?? '/', 'http://mock')
        const path = url.pathname
        if (path.startsWith('/__mock')) return control(path.slice('/__mock'.length) || '/', url, res)
        const isApi = path.startsWith('/api/v1/')
        const isImg = path.startsWith('/img/')
        if (!isApi && !isImg) return next()
        if (S.down) {
          req.socket.destroy()
          return
        }
        if (isImg) {
          if (!authed(req)) return err(res, 401, 'not_paired')
          let m: RegExpExecArray | null
          if ((m = /^\/img\/cover\/(\d+)/.exec(path))) {
            const mm = S.manga.get(Number(m[1]))
            return mm ? svg(res, coverSvg(mm)) : err(res, 404, 'not_found')
          }
          if ((m = /^\/img\/page\/(\d+)\/(\d+)/.exec(path))) {
            const f = findChapter(Number(m[1]))
            return f ? setTimeout(() => svg(res, pageSvg(f[0], f[1], Number(m![2]))), 120) : err(res, 404, 'not_found')
          }
          if ((m = /^\/img\/source\/(\d+)/.exec(path))) return svg(res, sourceIconSvg(m[1]))
          return err(res, 404, 'not_found')
        }
        api(req, res, path.slice('/api/v1'.length), url).catch((e) => {
          console.error(e)
          if (!res.headersSent) err(res, 500, 'internal')
        })
      })
      server.httpServer?.once('listening', () => {
        setTimeout(() => server.config.logger.info(`\n  Miko Link mock: pairing code ${CODE}. Phone controls: /__mock/help\n`), 50)
      })
    },
  }
}
