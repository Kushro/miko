import { describe, expect, it } from 'vitest'
import { Coalescer, type Timers } from './coalesce'

function fakeTimers() {
  let now = 0
  let id = 0
  const pending: { at: number; fn: () => void; id: number }[] = []
  const timers: Timers = {
    set: (fn, ms) => (pending.push({ at: now + ms, fn, id: ++id }), id),
    clear: (h) => {
      const i = pending.findIndex((p) => p.id === h)
      if (i >= 0) pending.splice(i, 1)
    },
  }
  const advance = (ms: number) => {
    now += ms
    for (const p of pending.filter((x) => x.at <= now)) {
      pending.splice(pending.indexOf(p), 1)
      p.fn()
    }
  }
  return { timers, advance, pending }
}

describe('Coalescer', () => {
  it('runs once per burst with every key added in the window', () => {
    const f = fakeTimers()
    const runs: string[][] = []
    const c = new Coalescer<string>((k) => runs.push([...k].sort()), 250, f.timers)
    c.add('chapters')
    f.advance(100)
    c.add('detail', 'chapters')
    f.advance(149)
    expect(runs).toEqual([])
    expect(c.pending).toBe(true)
    f.advance(1)
    expect(runs).toEqual([['chapters', 'detail']])
    expect(c.pending).toBe(false)
  })

  it('starts a new window after a run', () => {
    const f = fakeTimers()
    let n = 0
    const c = new Coalescer<string>(() => n++, 250, f.timers)
    c.add('a')
    f.advance(250)
    c.add('a')
    c.add('a')
    f.advance(250)
    expect(n).toBe(2)
  })

  it('flush runs now and dispose drops what is pending', () => {
    const f = fakeTimers()
    const runs: string[][] = []
    const c = new Coalescer<string>((k) => runs.push([...k]), 250, f.timers)
    c.add('a')
    c.flush()
    expect(runs).toEqual([['a']])
    expect(f.pending).toHaveLength(0)
    c.flush()
    expect(runs).toHaveLength(1)
    c.add('b')
    c.dispose()
    f.advance(1000)
    expect(runs).toHaveLength(1)
  })
})
