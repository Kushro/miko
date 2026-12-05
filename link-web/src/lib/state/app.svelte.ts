// The app's single source of state: session, phone settings, library, connection and route.
// The phone is the source of truth: writes go straight to it, nothing is queued while it is
// unreachable, and every event from the WebSocket makes the web refetch what it shows.
import { flushSync } from 'svelte'
import { api, ApiError, isApiError, NetworkError } from '../api/client'
import type { LibraryMangaDto, LibraryResponse, LinkEvent, SessionResponse, StopReason, WebSettingsDto } from '../api/types'
import { t } from '../i18n'
import { applyInverse, isNoop, type Inverse } from '../undo'
import { prefersReducedMotion } from 'svelte/motion'
import { SvelteSet } from 'svelte/reactivity'
import { Coalescer } from '../coalesce'
import { ui } from './ui.svelte'

export type Conn = 'ok' | 'retry' | 'down'

export type Route =
  | { name: 'library' }
  | { name: 'explore' }
  | { name: 'downloads' }
  | { name: 'reader'; chapterId: number }

/** Two missed 15 s heartbeats. */
export const HEARTBEAT_TIMEOUT_MS = 35_000
export const RETRY_ATTEMPTS = 3
const RETRY_DELAYS = [1000, 2000, 4000]
const DOWN_RETRY_MS = 10_000

export function parseRoute(path: string): Route {
  const m = /^\/read\/(\d+)\/?$/.exec(path)
  if (m) return { name: 'reader', chapterId: Number(m[1]) }
  if (path.startsWith('/explore')) return { name: 'explore' }
  if (path.startsWith('/downloads')) return { name: 'downloads' }
  return { name: 'library' }
}

export function routePath(r: Route): string {
  switch (r.name) {
    case 'library':
      return '/'
    case 'explore':
      return '/explore'
    case 'downloads':
      return '/downloads'
    case 'reader':
      return `/read/${r.chapterId}`
  }
}

/** Runs a DOM change inside a View Transition when the browser has them and motion is allowed. */
export function viewTransition(fn: () => void): void {
  const doc = document as Document & { startViewTransition?: (cb: () => void) => unknown }
  if (doc.startViewTransition && !prefersReducedMotion.current) {
    try {
      doc.startViewTransition(() => {
        fn()
        flushSync()
      })
      return
    } catch {
      // fall through
    }
  }
  fn()
}

class AppState {
  phase = $state<'boot' | 'pair' | 'app'>('boot')
  pairRevoked = $state(false)
  session = $state<SessionResponse | null>(null)
  settings = $state<WebSettingsDto | null>(null)
  library = $state<LibraryResponse | null>(null)
  conn = $state<Conn>('ok')
  retryN = $state(1)
  stopReason = $state<StopReason | null>(null)
  route = $state<Route>({ name: 'library' })
  queueCount = $state(0)
  /** Titles just added whose details and chapters the phone is still fetching (`detailsPending`). */
  pendingDetails = new SvelteSet<number>()
  /** Manga id to open in the library's detail pane (set by Explore's "Open", the reader's exit…). */
  pendingDetail = $state<number | null>(null)

  readOnly = $derived(this.session?.scope === 'read-only')
  mangaById = $derived(new Map<number, LibraryMangaDto>((this.library?.manga ?? []).map((m) => [m.id, m])))

  private ws: WebSocket | null = null
  private watchdog: ReturnType<typeof setTimeout> | undefined
  private retryTimer: ReturnType<typeof setTimeout> | undefined
  private listeners = new Set<(e: LinkEvent) => void>()
  private reconnectListeners = new Set<() => void>()
  private lastOwnWrite = 0
  private libraryFetch: Promise<void> | null = null
  private libraryDirty = false
  private libraryAnnounce = false
  /** Change events and own writes come in bursts: one library refetch per burst. */
  private libraryBurst = new Coalescer<'library'>(() => void this.fetchLibrary(), 250)
  private queueBurst = new Coalescer<'queue'>(() => void this.fetchQueueCount(), 250)

  // ---- boot, pairing, session ----

  async boot(): Promise<void> {
    this.route = parseRoute(location.pathname)
    addEventListener('popstate', () => (this.route = parseRoute(location.pathname)))
    addEventListener('online', () => this.conn !== 'ok' && this.attempt())
    try {
      this.session = await api.session()
    } catch (e) {
      if (isApiError(e) && e.status === 401) {
        this.phase = 'pair'
        return
      }
      this.phase = 'app'
      this.goDown()
      return
    }
    this.phase = 'app'
    await this.connectNow()
  }

  private async connectNow(): Promise<void> {
    try {
      await this.resync()
    } catch (e) {
      if (isApiError(e) && e.status === 401) this.revoked()
      else this.goDown()
      return
    }
    this.openSocket()
  }

  /** After `POST /pair` succeeded. */
  async paired(session: SessionResponse): Promise<void> {
    this.session = session
    this.pairRevoked = false
    this.phase = 'app'
    this.conn = 'ok'
    ui.showSnack(t.paired(session.scope === 'read-only'))
    await this.connectNow()
  }

  /** The phone revoked this browser (event, close code 4401, or any 401 `not_paired`). */
  revoked(): void {
    this.closeSocket()
    clearTimeout(this.retryTimer)
    ui.closeDialog()
    this.session = null
    this.library = null
    this.pairRevoked = true
    this.phase = 'pair'
  }

  async unpair(): Promise<void> {
    const ok = await ui.confirm({ title: t.unpairTitle, body: t.unpairBody, confirm: t.unpairConfirm })
    if (!ok) return
    try {
      await api.unpair()
    } catch (e) {
      if (!(isApiError(e) && e.status === 401)) {
        this.fail(e)
        return
      }
    }
    this.revoked()
    this.pairRevoked = false
  }

  /** Session, settings and library, as api.md asks on every (re)connection. */
  async resync(): Promise<void> {
    const [session, settings, library] = await Promise.all([api.session(), api.settings(), api.library()])
    this.session = session
    this.settings = settings
    this.library = library
    this.queueBurst.add('queue')
  }

  private fetchQueueCount(): void {
    api
      .downloads()
      .then((d) => (this.queueCount = d.items.length))
      .catch(() => {})
  }

  // ---- navigation ----

  navigate(route: Route, replace = false): void {
    const path = routePath(route)
    viewTransition(() => {
      this.route = route
      if (location.pathname !== path) {
        if (replace) history.replaceState(null, '', path)
        else history.pushState(null, '', path)
      }
    })
  }

  openInLibrary(mangaId: number): void {
    this.pendingDetail = mangaId
    this.navigate({ name: 'library' })
  }

  // ---- connection ----

  private openSocket(): void {
    this.closeSocket()
    const proto = location.protocol === 'https:' ? 'wss:' : 'ws:'
    let ws: WebSocket
    try {
      ws = new WebSocket(`${proto}//${location.host}/api/v1/ws`)
    } catch {
      this.lost()
      return
    }
    this.ws = ws
    this.armWatchdog()
    ws.onmessage = (m) => {
      this.armWatchdog()
      let ev: LinkEvent
      try {
        ev = JSON.parse(String(m.data)) as LinkEvent
      } catch {
        return
      }
      this.handleEvent(ev)
    }
    ws.onclose = (ev) => {
      if (this.ws !== ws) return
      this.ws = null
      clearTimeout(this.watchdog)
      if (ev.code === 4401) this.revoked()
      else if (this.stopReason) this.goDown()
      else this.lost()
    }
  }

  private closeSocket(): void {
    clearTimeout(this.watchdog)
    const ws = this.ws
    this.ws = null
    if (ws) {
      ws.onclose = null
      ws.onmessage = null
      try {
        ws.close()
      } catch {
        // already closed
      }
    }
  }

  private armWatchdog(): void {
    clearTimeout(this.watchdog)
    this.watchdog = setTimeout(() => this.lost(), HEARTBEAT_TIMEOUT_MS)
  }

  /** Heartbeat missed, socket closed or a request failed: start the reconnect attempts. */
  lost(): void {
    if (this.phase !== 'app' || this.conn !== 'ok') return
    this.closeSocket()
    this.conn = 'retry'
    this.retryN = 1
    this.scheduleAttempt(RETRY_DELAYS[0])
  }

  private goDown(): void {
    this.closeSocket()
    ui.closeDialog()
    this.conn = 'down'
    this.scheduleAttempt(DOWN_RETRY_MS)
  }

  private scheduleAttempt(ms: number): void {
    clearTimeout(this.retryTimer)
    this.retryTimer = setTimeout(() => this.attempt(), ms)
  }

  /** One reconnection attempt: probe the session over HTTP, then reopen the socket. */
  async attempt(): Promise<void> {
    clearTimeout(this.retryTimer)
    try {
      await this.resync()
    } catch (e) {
      if (isApiError(e) && e.status === 401) {
        this.revoked()
        return
      }
      if (this.conn === 'retry' && this.retryN < RETRY_ATTEMPTS) {
        this.retryN++
        this.scheduleAttempt(RETRY_DELAYS[this.retryN - 1] ?? DOWN_RETRY_MS)
      } else this.goDown()
      return
    }
    const wasOffline = this.conn !== 'ok'
    this.conn = 'ok'
    this.stopReason = null
    this.openSocket()
    for (const fn of this.reconnectListeners) fn()
    if (wasOffline) ui.toast(t.reconnected, t.fromPhone)
  }

  /** The "Retry" button of the unreachable state. */
  retryNow(): void {
    this.conn = 'retry'
    this.retryN = 1
    void this.attempt()
  }

  // ---- events ----

  onEvent(fn: (e: LinkEvent) => void): () => void {
    this.listeners.add(fn)
    return () => this.listeners.delete(fn)
  }

  /** After the connection comes back (no event replay: views refetch what they show). */
  onReconnect(fn: () => void): () => void {
    this.reconnectListeners.add(fn)
    return () => this.reconnectListeners.delete(fn)
  }

  /**
   * Tells open views about a change this browser just made, as the phone's own event would. Both
   * land in the same burst, so the view refetches once.
   */
  localEvent(ev: LinkEvent): void {
    for (const fn of this.listeners) fn(ev)
  }

  private handleEvent(ev: LinkEvent): void {
    switch (ev.type) {
      case 'heartbeat':
        return
      case 'library.changed':
      case 'categories.changed':
        void this.refreshLibrary(ev.type === 'library.changed')
        break
      case 'manga.changed':
        this.pendingDetails.delete(ev.mangaId)
        break
      case 'chapter.progress':
        break
      case 'download.queue':
        this.queueBurst.add('queue')
        break
      case 'settings.changed':
        api
          .settings()
          .then((s) => {
            this.settings = s
            ui.toast(t.settingsChanged, t.fromPhone)
          })
          .catch(() => {})
        void this.refreshLibrary(false)
        break
      case 'session.revoked':
        this.revoked()
        return
      case 'scope.changed':
        if (this.session && this.session.scope !== ev.scope) {
          this.session = { ...this.session, scope: ev.scope }
          if (ev.scope === 'read-only') ui.closeDialog()
          ui.toast(ev.scope === 'read-only' ? t.scopeNowRo : t.scopeNowFull, t.fromPhone)
        }
        break
      case 'link.stopping':
        this.stopReason = ev.reason
        break
      case 'download.progress':
        break
    }
    for (const fn of this.listeners) fn(ev)
  }

  /**
   * Asks for a library refetch. Requests within 250 ms make one call (a burst of events plus the
   * echo of an own write), and while one is in flight at most one more follows. `now` skips the wait.
   */
  refreshLibrary(announce = false, now = false): Promise<void> {
    this.libraryAnnounce ||= announce
    if (now) {
      this.libraryBurst.dispose()
      return this.fetchLibrary()
    }
    this.libraryBurst.add('library')
    return Promise.resolve()
  }

  private fetchLibrary(): Promise<void> {
    if (this.libraryFetch) {
      this.libraryDirty = true
      return this.libraryFetch
    }
    const announce = this.libraryAnnounce
    this.libraryAnnounce = false
    const before = new Set(this.library?.manga.map((m) => m.id) ?? [])
    const quiet = Date.now() - this.lastOwnWrite < 3000
    this.libraryFetch = api
      .library()
      .then((lib) => {
        this.library = lib
        if (announce && !quiet && before.size) {
          for (const m of lib.manga) if (!before.has(m.id)) ui.toast(t.libraryAdded(m.title), t.fromPhone)
        }
      })
      .catch((e) => {
        if (e instanceof NetworkError) this.lost()
        else if (isApiError(e) && e.status === 401) this.revoked()
      })
      .finally(() => {
        this.libraryFetch = null
        if (this.libraryDirty) {
          this.libraryDirty = false
          this.libraryBurst.add('library')
        }
      })
    return this.libraryFetch
  }

  // ---- writes ----

  /** Whether a write may be sent now; explains why not. Never queues. */
  canWrite(): boolean {
    if (this.conn !== 'ok') {
      ui.showSnack(t.offlineNoChange)
      return false
    }
    if (this.readOnly) {
      ui.showSnack(t.readOnlyMessage)
      return false
    }
    return true
  }

  /** Localised message for a failed call; also reacts to lost connection, revocation and scope. */
  fail(e: unknown): void {
    if (e instanceof DOMException && e.name === 'AbortError') return
    if (e instanceof NetworkError) {
      ui.showSnack(t.offlineNoChange)
      this.lost()
      return
    }
    if (e instanceof ApiError) {
      if (e.status === 401) {
        this.revoked()
        return
      }
      if (e.code === 'read_only') {
        api
          .session()
          .then((s) => (this.session = s))
          .catch(() => {})
      }
      ui.showSnack(errorMessage(e))
      return
    }
    console.error(e)
    ui.showSnack(t.error.internal)
  }

  markOwnWrite(): void {
    this.lastOwnWrite = Date.now()
  }

  /**
   * One write with its snackbar: checks the connection and scope, sends, refetches the library and
   * offers Undo built from the response (see undo.ts). `optimistic` patches the local state first so
   * drag and drop animates at once; any failure refetches the truth from the phone.
   */
  async write<T>(
    call: () => Promise<T>,
    opts: { message: (r: T) => string; inverse?: (r: T) => Inverse | null; optimistic?: () => void; touch?: number[] },
  ): Promise<T | null> {
    if (!this.canWrite()) return null
    this.markOwnWrite()
    opts.optimistic?.()
    let r: T
    try {
      r = await call()
    } catch (e) {
      this.fail(e)
      void this.refreshLibrary(false)
      return null
    }
    this.announce(opts.message(r), opts.inverse?.(r) ?? null, opts.touch)
    return r
  }

  /** After a successful write: refetch, and say what changed with Undo when there is an inverse. */
  announce(message: string, inv: Inverse | null, touch?: number[]): void {
    this.markOwnWrite()
    void this.refreshLibrary(false)
    if (touch) this.localEvent({ type: 'library.changed', mangaIds: touch })
    if (inv && isNoop(inv)) ui.showSnack(t.nothingChanged)
    else if (inv) ui.showSnack(message, { label: t.undo, run: () => void this.runInverse(inv, true) }, true)
    else ui.showSnack(message)
  }

  /** Undo (or redo): sends the inverse call and offers the opposite. */
  async runInverse(inv: Inverse, isUndo: boolean): Promise<void> {
    if (!this.canWrite()) return
    this.markOwnWrite()
    let back: Inverse
    try {
      back = await applyInverse(api, inv)
    } catch (e) {
      this.fail(e)
      return
    }
    this.markOwnWrite()
    void this.refreshLibrary(false)
    // Undo can touch any title (the inverse carries ids of several kinds): open views recheck.
    this.localEvent({ type: 'library.changed', mangaIds: [] })
    ui.showSnack(isUndo ? t.undone : t.redone, { label: isUndo ? t.redo : t.undo, run: () => void this.runInverse(back, !isUndo) }, true)
  }

  /** Patches the local library (optimistic UI for moves). The next refetch replaces it. */
  patchLibrary(fn: (lib: LibraryResponse) => LibraryResponse): void {
    if (this.library) this.library = fn(this.library)
  }
}

export function errorMessage(e: ApiError): string {
  const code = e.code
  if (!code) return t.error.internal
  if (code === 'source_error' && e.body?.sourceName) return t.sourceError(e.body.sourceName)
  if (code === 'challenge_required' && e.body?.sourceName) return t.sourceChallenge(e.body.sourceName)
  return t.error[code]
}

export const app = new AppState()
