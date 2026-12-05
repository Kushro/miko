// Pure selection rules of the library grid: click, Ctrl/⌘+click, Shift+click, rubber band and the
// keyboard. Sets are never mutated: every function returns a new one, so Svelte sees the change.

export type Id = number

export function toggle(sel: ReadonlySet<Id>, id: Id): Set<Id> {
  const next = new Set(sel)
  if (next.has(id)) next.delete(id)
  else next.add(id)
  return next
}

/** Everything between `anchor` and `to` (inclusive) in display order. Unknown anchor = just `to`. */
export function rangeSelect(ids: readonly Id[], anchor: Id | null, to: Id): Set<Id> {
  const b = ids.indexOf(to)
  if (b < 0) return new Set()
  const a = anchor === null ? -1 : ids.indexOf(anchor)
  if (a < 0) return new Set([to])
  const [lo, hi] = a < b ? [a, b] : [b, a]
  return new Set(ids.slice(lo, hi + 1))
}

/** Shift+click: extends from the anchor when there is one in this list, else from the focused card. */
export function shiftClick(
  ids: readonly Id[],
  sel: ReadonlySet<Id>,
  anchor: Id | null,
  focus: Id | null,
  clicked: Id,
): { sel: Set<Id>; anchor: Id } {
  let from = sel.size && anchor !== null && ids.includes(anchor) ? anchor : null
  if (from === null) from = focus !== null && ids.includes(focus) ? focus : clicked
  return { sel: rangeSelect(ids, from, clicked), anchor: from }
}

/** Drops ids that are no longer shown (moved away, removed, other category). */
export function prune(sel: ReadonlySet<Id>, visible: readonly Id[]): Set<Id> {
  const v = new Set(visible)
  return new Set([...sel].filter((id) => v.has(id)))
}

export function sameSet(a: ReadonlySet<Id>, b: ReadonlySet<Id>): boolean {
  if (a.size !== b.size) return false
  for (const x of a) if (!b.has(x)) return false
  return true
}

export interface Rect {
  left: number
  top: number
  right: number
  bottom: number
}

export function rectFromPoints(x1: number, y1: number, x2: number, y2: number): Rect {
  return { left: Math.min(x1, x2), top: Math.min(y1, y2), right: Math.max(x1, x2), bottom: Math.max(y1, y2) }
}

export function clipRect(r: Rect, to: Rect): Rect {
  return {
    left: Math.max(r.left, to.left),
    top: Math.max(r.top, to.top),
    right: Math.min(r.right, to.right),
    bottom: Math.min(r.bottom, to.bottom),
  }
}

export function intersects(a: Rect, b: Rect): boolean {
  return a.left < b.right && a.right > b.left && a.top < b.bottom && a.bottom > b.top
}

/** Rubber band: the base selection (kept with Ctrl/Shift) plus every card the band touches. */
export function bandSelect(items: readonly { id: Id; rect: Rect }[], band: Rect, base: ReadonlySet<Id>): Set<Id> {
  const hit = new Set(base)
  for (const it of items) if (intersects(it.rect, band)) hit.add(it.id)
  return hit
}

/** Number of cards in the first row, from each card's top offset in display order. */
export function countColumns(tops: readonly number[]): number {
  if (!tops.length) return 1
  let n = 0
  for (const t of tops) {
    if (Math.abs(t - tops[0]) > 1) break
    n++
  }
  return Math.max(1, n)
}

export type GridKey = 'ArrowLeft' | 'ArrowRight' | 'ArrowUp' | 'ArrowDown' | 'Home' | 'End'

/** Index the focus moves to for an arrow key in a grid of `len` cards and `cols` columns. */
export function gridStep(key: string, index: number, cols: number, len: number): number | null {
  if (len === 0) return null
  let to: number
  switch (key) {
    case 'ArrowLeft':
      to = index - 1
      break
    case 'ArrowRight':
      to = index + 1
      break
    case 'ArrowUp':
      to = index - cols
      break
    case 'ArrowDown':
      to = index + cols
      break
    case 'Home':
      to = 0
      break
    case 'End':
      to = len - 1
      break
    default:
      return null
  }
  return Math.max(0, Math.min(len - 1, to))
}

/** New order after moving `id` to position `at` (clamped). Returns null when nothing moves. */
export function moveItem<T>(list: readonly T[], item: T, at: number): T[] | null {
  const from = list.indexOf(item)
  if (from < 0) return null
  const to = Math.max(0, Math.min(list.length - 1, at))
  if (to === from) return null
  const next = list.slice()
  next.splice(from, 1)
  next.splice(to, 0, item)
  return next
}
