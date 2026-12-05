import { describe, expect, it } from 'vitest'
import { bandSelect, clipRect, countColumns, gridStep, moveItem, prune, rangeSelect, rectFromPoints, sameSet, shiftClick, toggle } from './selection'

const ids = [10, 11, 12, 13, 14, 15]

describe('selection', () => {
  it('toggles without mutating', () => {
    const a = new Set([1])
    const b = toggle(a, 2)
    expect([...b]).toEqual([1, 2])
    expect([...a]).toEqual([1])
    expect([...toggle(b, 1)]).toEqual([2])
  })

  it('selects a range in display order, either direction', () => {
    expect([...rangeSelect(ids, 11, 13)]).toEqual([11, 12, 13])
    expect([...rangeSelect(ids, 14, 12)]).toEqual([12, 13, 14])
    expect([...rangeSelect(ids, null, 12)]).toEqual([12])
    expect([...rangeSelect(ids, 99, 12)]).toEqual([12])
    expect(rangeSelect(ids, 11, 99).size).toBe(0)
  })

  it('shift+click extends from the anchor, else from the focused card', () => {
    expect([...shiftClick(ids, new Set([11]), 11, 11, 13).sel]).toEqual([11, 12, 13])
    // No selection yet: start from the focused card.
    const r = shiftClick(ids, new Set(), null, 14, 12)
    expect([...r.sel]).toEqual([12, 13, 14])
    expect(r.anchor).toBe(14)
    // Anchor from another category is ignored.
    expect([...shiftClick(ids, new Set([99]), 99, null, 12).sel]).toEqual([12])
  })

  it('prunes ids that are no longer shown', () => {
    expect([...prune(new Set([10, 99, 12]), ids)]).toEqual([10, 12])
  })

  it('compares sets', () => {
    expect(sameSet(new Set([1, 2]), new Set([2, 1]))).toBe(true)
    expect(sameSet(new Set([1, 2]), new Set([1, 3]))).toBe(false)
  })

  it('rubber band adds every card it touches to the base selection', () => {
    const items = [
      { id: 1, rect: { left: 0, top: 0, right: 100, bottom: 150 } },
      { id: 2, rect: { left: 110, top: 0, right: 210, bottom: 150 } },
      { id: 3, rect: { left: 0, top: 160, right: 100, bottom: 310 } },
    ]
    const band = rectFromPoints(150, 100, 50, 10)
    expect(band).toEqual({ left: 50, top: 10, right: 150, bottom: 100 })
    expect([...bandSelect(items, band, new Set())].sort()).toEqual([1, 2])
    expect([...bandSelect(items, band, new Set([3]))].sort()).toEqual([1, 2, 3])
    expect([...bandSelect(items, rectFromPoints(101, 0, 109, 400), new Set())]).toEqual([])
  })

  it('clips the band to the scroll area', () => {
    expect(clipRect({ left: -10, top: 5, right: 500, bottom: 900 }, { left: 0, top: 0, right: 400, bottom: 800 })).toEqual({ left: 0, top: 5, right: 400, bottom: 800 })
  })

  it('counts grid columns from card offsets', () => {
    expect(countColumns([0, 0, 0, 0, 200, 200])).toBe(4)
    expect(countColumns([0, 200])).toBe(1)
    expect(countColumns([])).toBe(1)
  })

  it('moves focus with arrows, clamped to the grid', () => {
    expect(gridStep('ArrowRight', 2, 4, 10)).toBe(3)
    expect(gridStep('ArrowLeft', 0, 4, 10)).toBe(0)
    expect(gridStep('ArrowDown', 2, 4, 10)).toBe(6)
    expect(gridStep('ArrowDown', 8, 4, 10)).toBe(9)
    expect(gridStep('ArrowUp', 2, 4, 10)).toBe(0)
    expect(gridStep('Home', 5, 4, 10)).toBe(0)
    expect(gridStep('End', 5, 4, 10)).toBe(9)
    expect(gridStep('Enter', 5, 4, 10)).toBeNull()
    expect(gridStep('ArrowRight', 0, 4, 0)).toBeNull()
  })

  it('moves an item to a new position', () => {
    expect(moveItem([1, 2, 3, 4], 1, 2)).toEqual([2, 3, 1, 4])
    expect(moveItem([1, 2, 3, 4], 4, 0)).toEqual([4, 1, 2, 3])
    expect(moveItem([1, 2, 3], 2, 9)).toEqual([1, 3, 2])
    expect(moveItem([1, 2, 3], 2, 1)).toBeNull()
    expect(moveItem([1, 2, 3], 9, 0)).toBeNull()
  })
})
