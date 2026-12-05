// Reading progress reporter: at most one `PUT /chapters/{id}/progress` per interval (api.md asks for
// ≤ 1/s), always sending the latest page, and one final report with `finished: true` at the end.
import type { ProgressRequest } from './api/types'

export interface ProgressReporterOptions {
  intervalMs?: number
  now?: () => number
  setTimer?: (fn: () => void, ms: number) => unknown
  clearTimer?: (handle: unknown) => void
}

export class ProgressReporter {
  private readonly send: (req: ProgressRequest) => void
  private readonly interval: number
  private readonly now: () => number
  private readonly setTimer: (fn: () => void, ms: number) => unknown
  private readonly clearTimer: (handle: unknown) => void
  private lastSentAt = -Infinity
  private lastMark: number
  private lastPage = -1
  private pending: { page: number; total: number } | null = null
  private timer: unknown = null
  private finished = false

  constructor(send: (req: ProgressRequest) => void, opts: ProgressReporterOptions = {}) {
    this.send = send
    this.interval = opts.intervalMs ?? 1000
    this.now = opts.now ?? (() => Date.now())
    this.setTimer = opts.setTimer ?? ((fn, ms) => setTimeout(fn, ms))
    this.clearTimer = opts.clearTimer ?? ((h) => clearTimeout(h as ReturnType<typeof setTimeout>))
    this.lastMark = this.now()
  }

  /** The page on screen changed. The last page of the chapter finishes it. */
  report(page: number, total: number): void {
    if (total > 0 && page >= total - 1) {
      this.finish(page, total)
      return
    }
    if (page === this.lastPage && !this.pending) return
    this.pending = { page, total }
    const wait = this.lastSentAt + this.interval - this.now()
    if (wait <= 0) this.flush()
    else if (this.timer === null) this.timer = this.setTimer(() => this.flush(), wait)
  }

  /** Sends `finished: true` once, right away. */
  finish(page: number, total: number): void {
    if (this.finished) return
    this.finished = true
    this.pending = null
    this.cancelTimer()
    this.emit({ page, totalPages: total, finished: true })
  }

  /** Sends what is waiting now (page change, leaving the reader, closing the tab). */
  flush(): void {
    this.cancelTimer()
    const p = this.pending
    this.pending = null
    if (!p || p.page === this.lastPage) return
    this.emit({ page: p.page, totalPages: p.total })
  }

  dispose(): void {
    this.cancelTimer()
    this.pending = null
  }

  get isFinished(): boolean {
    return this.finished
  }

  private emit(req: ProgressRequest): void {
    const t = this.now()
    const dur = Math.max(0, Math.round(t - this.lastMark))
    this.lastMark = t
    this.lastSentAt = t
    this.lastPage = req.page
    this.send(dur > 0 ? { ...req, readDurationMs: dur } : req)
  }

  private cancelTimer(): void {
    if (this.timer !== null) {
      this.clearTimer(this.timer)
      this.timer = null
    }
  }
}
