import { beforeEach, describe, expect, it } from 'vitest'
import type { ProgressRequest } from './api/types'
import { ProgressReporter } from './progress'

let now = 0
let timers: { at: number; fn: () => void; id: number }[] = []
let nextId = 1
const clock = {
  now: () => now,
  setTimer: (fn: () => void, ms: number) => {
    const id = nextId++
    timers.push({ at: now + ms, fn, id })
    return id
  },
  clearTimer: (id: unknown) => (timers = timers.filter((t) => t.id !== id)),
}
function advance(ms: number) {
  now += ms
  const due = timers.filter((t) => t.at <= now)
  timers = timers.filter((t) => t.at > now)
  for (const t of due) t.fn()
}

describe('ProgressReporter', () => {
  let sent: ProgressRequest[]
  let r: ProgressReporter
  beforeEach(() => {
    now = 0
    timers = []
    sent = []
    r = new ProgressReporter((req) => sent.push(req), { intervalMs: 1000, ...clock })
  })

  it('sends the first page change right away with the time spent', () => {
    now = 4000
    r.report(1, 10)
    expect(sent).toEqual([{ page: 1, totalPages: 10, readDurationMs: 4000 }])
  })

  it('sends at most once per second, always the latest page', () => {
    r.report(1, 10)
    advance(200)
    r.report(2, 10)
    advance(100)
    r.report(3, 10)
    expect(sent.map((s) => s.page)).toEqual([1])
    advance(700)
    expect(sent.map((s) => s.page)).toEqual([1, 3])
    expect(sent[1].readDurationMs).toBe(1000)
  })

  it('does not resend an unchanged page', () => {
    r.report(2, 10)
    advance(2000)
    r.report(2, 10)
    advance(2000)
    expect(sent).toHaveLength(1)
  })

  it('finishes once, immediately, on the last page', () => {
    r.report(1, 10)
    advance(100)
    r.report(9, 10)
    expect(sent.at(-1)).toMatchObject({ page: 9, totalPages: 10, finished: true })
    r.report(9, 10)
    r.finish(9, 10)
    expect(sent.filter((s) => s.finished)).toHaveLength(1)
    expect(r.isFinished).toBe(true)
    advance(5000)
    expect(sent).toHaveLength(2)
  })

  it('flush sends what is pending when leaving the reader', () => {
    r.report(1, 10)
    advance(10)
    r.report(4, 10)
    r.flush()
    expect(sent.map((s) => s.page)).toEqual([1, 4])
    expect(timers).toHaveLength(0)
  })

  it('dispose drops what is pending', () => {
    r.report(1, 10)
    r.report(2, 10)
    r.dispose()
    advance(5000)
    expect(sent.map((s) => s.page)).toEqual([1])
  })
})
