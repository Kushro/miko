// One run per burst: keys added within `ms` of the first one are handled together. The web uses it
// so a burst of change events (manga.changed, library.changed, chapter.progress…) costs one
// refetch per resource instead of one per event.

export interface Timers {
  set: (fn: () => void, ms: number) => unknown
  clear: (handle: unknown) => void
}

const realTimers: Timers = {
  set: (fn, ms) => setTimeout(fn, ms),
  clear: (h) => clearTimeout(h as ReturnType<typeof setTimeout>),
}

export class Coalescer<K> {
  private keys = new Set<K>()
  private handle: unknown = null

  constructor(
    private readonly run: (keys: Set<K>) => void,
    private readonly ms = 250,
    private readonly timers: Timers = realTimers,
  ) {}

  add(...keys: K[]): void {
    for (const k of keys) this.keys.add(k)
    if (this.handle === null) this.handle = this.timers.set(() => this.flush(), this.ms)
  }

  /** Runs now with what is pending (nothing to do when nothing is). */
  flush(): void {
    if (this.handle !== null) this.timers.clear(this.handle)
    this.handle = null
    if (!this.keys.size) return
    const keys = this.keys
    this.keys = new Set()
    this.run(keys)
  }

  dispose(): void {
    if (this.handle !== null) this.timers.clear(this.handle)
    this.handle = null
    this.keys = new Set()
  }

  get pending(): boolean {
    return this.handle !== null
  }
}
