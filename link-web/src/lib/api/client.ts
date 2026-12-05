// REST client for the Link API (docs/features/link/api.md). Every call goes to the phone that served
// this page; the session travels in the HttpOnly cookie, so the client never sees the token.
import type {
  AddMangaRequest,
  AddMangaResponse,
  CategoriesChangeResponse,
  CategoriesResponse,
  ChapterReadStateDto,
  ChaptersResponse,
  DownloadQueueResponse,
  DuplicateCheckResponse,
  ErrorResponse,
  LibraryResponse,
  LinkErrorCode,
  MangaCategoriesDto,
  MangaDetailDto,
  MigrateMangaRequest,
  MigrateMangaResponse,
  MoveMangaRequest,
  OkResponse,
  PagesResponse,
  PairRequest,
  PresetRequest,
  ProgressRequest,
  ProgressResponse,
  ReadStateChangeResponse,
  RemovedMangaDto,
  RemoveFromLibraryResponse,
  ReorderCategoriesResponse,
  SessionResponse,
  SetCategoriesRequest,
  SetReadRequest,
  SourcePresetDto,
  SourceSearchResultDto,
  SourcesResponse,
  WebSettingsDto,
} from './types'

export const API_BASE = '/api/v1'
/** `GET /search?perSourceLimit`: hits per source (server default 20, max 50). */
export const DEFAULT_PER_SOURCE_LIMIT = 20

/** The phone answered with a non-2xx status. `body` is the `ErrorResponse` when there was one. */
export class ApiError extends Error {
  readonly status: number
  readonly body: ErrorResponse | null

  constructor(status: number, body: ErrorResponse | null) {
    super(body?.message ?? `HTTP ${status}`)
    this.name = 'ApiError'
    this.status = status
    this.body = body
  }

  get code(): LinkErrorCode | null {
    return this.body?.error ?? null
  }
}

/** The request never got an answer: the phone is unreachable. */
export class NetworkError extends Error {
  constructor(cause?: unknown) {
    super('The phone did not answer')
    this.name = 'NetworkError'
    this.cause = cause
  }
}

export function isApiError(e: unknown, code?: LinkErrorCode): e is ApiError {
  return e instanceof ApiError && (code === undefined || e.code === code)
}

type FetchFn = typeof fetch

interface RequestOptions {
  signal?: AbortSignal
  keepalive?: boolean
}

/**
 * Splits a stream of bytes into parsed NDJSON values, one per non-blank line. A line that is
 * still incomplete when the stream ends is parsed too (the server may omit the last newline).
 */
export async function* readNdjson<T>(stream: ReadableStream<Uint8Array>): AsyncGenerator<T> {
  const reader = stream.getReader()
  const decoder = new TextDecoder()
  let buffer = ''
  try {
    for (;;) {
      const { done, value } = await reader.read()
      if (done) break
      buffer += decoder.decode(value, { stream: true })
      let nl = buffer.indexOf('\n')
      while (nl >= 0) {
        const line = buffer.slice(0, nl).trim()
        buffer = buffer.slice(nl + 1)
        if (line) yield JSON.parse(line) as T
        nl = buffer.indexOf('\n')
      }
    }
    buffer += decoder.decode()
    const rest = buffer.trim()
    if (rest) yield JSON.parse(rest) as T
  } finally {
    reader.releaseLock()
  }
}

async function errorBody(res: Response): Promise<ErrorResponse | null> {
  try {
    const text = await res.text()
    if (!text) return null
    const parsed = JSON.parse(text) as Partial<ErrorResponse>
    return typeof parsed.error === 'string' ? (parsed as ErrorResponse) : null
  } catch {
    return null
  }
}

export function createApi(fetchFn: FetchFn = (...args) => globalThis.fetch(...args)) {
  async function send(method: string, path: string, body?: unknown, opts: RequestOptions = {}): Promise<Response> {
    let res: Response
    try {
      res = await fetchFn(API_BASE + path, {
        method,
        headers: body === undefined ? { Accept: 'application/json' } : { Accept: 'application/json', 'Content-Type': 'application/json' },
        body: body === undefined ? undefined : JSON.stringify(body),
        credentials: 'same-origin',
        // Revalidate with the phone every time: it answers If-None-Match with 304 (weak ETag), so
        // an unchanged library or title costs no body, and nothing stale is ever shown.
        cache: method === 'GET' ? 'no-cache' : undefined,
        signal: opts.signal,
        keepalive: opts.keepalive,
      })
    } catch (e) {
      if (e instanceof DOMException && e.name === 'AbortError') throw e
      throw new NetworkError(e)
    }
    if (!res.ok) throw new ApiError(res.status, await errorBody(res))
    return res
  }

  async function json<T>(method: string, path: string, body?: unknown, opts?: RequestOptions): Promise<T> {
    const res = await send(method, path, body, opts)
    const text = await res.text()
    return (text ? JSON.parse(text) : {}) as T
  }

  /**
   * GETs of the same URL that overlap share one request (several panes and events asking for the
   * same thing at once). Each caller parses its own copy, so nobody can mutate another's data.
   * A call with an abort signal is not shared.
   */
  const inflight = new Map<string, Promise<string>>()
  async function get<T>(path: string, opts?: RequestOptions): Promise<T> {
    if (opts?.signal) return json<T>('GET', path, undefined, opts)
    let text = inflight.get(path)
    if (!text) {
      text = send('GET', path)
        .then((res) => res.text())
        .finally(() => inflight.delete(path))
      inflight.set(path, text)
    }
    const body = await text
    return (body ? JSON.parse(body) : {}) as T
  }

  const post = <T>(path: string, body?: unknown, opts?: RequestOptions) => json<T>('POST', path, body, opts)
  const put = <T>(path: string, body?: unknown, opts?: RequestOptions) => json<T>('PUT', path, body, opts)
  const del = <T>(path: string, opts?: RequestOptions) => json<T>('DELETE', path, undefined, opts)

  return {
    // Pairing and session
    pair: (req: PairRequest) => post<SessionResponse>('/pair', req),
    session: () => get<SessionResponse>('/session'),
    unpair: () => del<OkResponse>('/session'),
    settings: () => get<WebSettingsDto>('/settings'),

    // Library and categories
    library: () => get<LibraryResponse>('/library'),
    categories: () => get<CategoriesResponse>('/categories'),
    reorderCategories: (categoryIds: number[]) => put<ReorderCategoriesResponse>('/categories/order', { categoryIds }),

    // Sources and search
    sources: () => get<SourcesResponse>('/sources'),
    /** Streams `GET /search`: calls `onResult` once per source, in completion order. */
    async search(
      q: string,
      onResult: (r: SourceSearchResultDto) => void,
      opts: { sources?: string[]; signal?: AbortSignal; perSourceLimit?: number } = {},
    ): Promise<void> {
      const params = new URLSearchParams({ q })
      if (opts.sources?.length) params.set('sources', opts.sources.join(','))
      params.set('perSourceLimit', String(opts.perSourceLimit ?? DEFAULT_PER_SOURCE_LIMIT))
      const res = await send('GET', `/search?${params}`, undefined, { signal: opts.signal })
      if (!res.body) {
        // No streaming support: parse the whole body at once.
        const text = await res.text()
        for (const line of text.split('\n')) if (line.trim()) onResult(JSON.parse(line) as SourceSearchResultDto)
        return
      }
      for await (const line of readNdjson<SourceSearchResultDto>(res.body)) onResult(line)
    },
    createPreset: (req: PresetRequest) => post<SourcePresetDto>('/presets', req),
    updatePreset: (name: string, req: PresetRequest) => put<SourcePresetDto>(`/presets/${encodeURIComponent(name)}`, req),
    deletePreset: (name: string) => del<unknown>(`/presets/${encodeURIComponent(name)}`),
    sourceSearch: (sourceId: string, q: string, page: number, signal?: AbortSignal) =>
      get<SourceSearchResultDto>(`/sources/${encodeURIComponent(sourceId)}/search?${new URLSearchParams({ q, page: String(page) })}`, { signal }),

    // Adding, duplicates, migration
    checkDuplicates: (mangaId: number) => post<DuplicateCheckResponse>('/manga/check', { mangaId }),
    addManga: (req: AddMangaRequest) => post<AddMangaResponse>('/manga', req),
    migrate: (req: MigrateMangaRequest) => post<MigrateMangaResponse>('/manga/migrate', req),

    // Bulk edits (each returns the previous state for undo)
    setCategories: (req: SetCategoriesRequest) => put<CategoriesChangeResponse>('/library/categories', req),
    move: (req: MoveMangaRequest) => post<CategoriesChangeResponse>('/library/move', req),
    restoreCategories: (entries: MangaCategoriesDto[]) => put<CategoriesChangeResponse>('/library/categories/restore', { entries }),
    setRead: (req: SetReadRequest) => post<ReadStateChangeResponse>('/chapters/read', req),
    restoreRead: (entries: ChapterReadStateDto[]) => post<ReadStateChangeResponse>('/chapters/read/restore', { entries }),
    removeFromLibrary: (mangaIds: number[]) => post<RemoveFromLibraryResponse>('/library/remove', { mangaIds }),
    restoreToLibrary: (entries: RemovedMangaDto[]) => post<OkResponse>('/library/restore', { entries }),

    // Details, chapters, reader
    manga: (id: number, refresh = false) => get<MangaDetailDto>(`/manga/${id}${refresh ? '?refresh=true' : ''}`),
    chapters: (id: number, refresh = false) => get<ChaptersResponse>(`/manga/${id}/chapters${refresh ? '?refresh=true' : ''}`),
    pages: (chapterId: number) => get<PagesResponse>(`/chapters/${chapterId}/pages`),
    progress: (chapterId: number, req: ProgressRequest, keepalive = false) =>
      put<ProgressResponse>(`/chapters/${chapterId}/progress`, req, { keepalive }),

    // Downloads
    downloads: () => get<DownloadQueueResponse>('/downloads'),
    enqueueDownloads: (chapterIds: number[]) => post<OkResponse>('/downloads', { chapterIds }),
    pauseDownloads: () => post<OkResponse>('/downloads/pause'),
    resumeDownloads: () => post<OkResponse>('/downloads/resume'),
    cancelDownloads: (chapterIds: number[]) => post<OkResponse>('/downloads/cancel', { chapterIds }),
  }
}

export type LinkApi = ReturnType<typeof createApi>

export const api: LinkApi = createApi()
