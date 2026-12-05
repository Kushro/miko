import { describe, expect, it, vi } from 'vitest'
import type { LinkApi } from './api/client'
import { applyInverse, inverseOf, isNoop, type Inverse } from './undo'

function fakeApi() {
  const calls: [string, unknown][] = []
  const api = {
    restoreCategories: vi.fn(async (entries) => (calls.push(['restoreCategories', entries]), { previous: [{ mangaId: 1, categoryIds: [9] }] })),
    restoreRead: vi.fn(async (entries) => (calls.push(['restoreRead', entries]), { previous: [{ chapterId: 5, read: true, lastPageRead: 0 }] })),
    restoreToLibrary: vi.fn(async (entries) => (calls.push(['restoreToLibrary', entries]), { ok: true })),
    removeFromLibrary: vi.fn(async (ids) => (calls.push(['removeFromLibrary', ids]), { previous: [{ mangaId: 1, categoryIds: [2], dateAdded: 10 }] })),
    reorderCategories: vi.fn(async (ids) => (calls.push(['reorderCategories', ids]), { previous: [3, 2, 1] })),
    cancelDownloads: vi.fn(async (ids) => (calls.push(['cancelDownloads', ids]), { ok: true })),
    enqueueDownloads: vi.fn(async (ids) => (calls.push(['enqueueDownloads', ids]), { ok: true })),
  }
  return { api: api as unknown as LinkApi, calls }
}

describe('inverseOf', () => {
  it('builds the inverse call of api.md for each forward call', () => {
    expect(inverseOf.categories({ previous: [{ mangaId: 1, categoryIds: [2] }] })).toEqual({ kind: 'restore-categories', entries: [{ mangaId: 1, categoryIds: [2] }] })
    expect(inverseOf.read({ previous: [{ chapterId: 4, read: false, lastPageRead: 3 }] })).toEqual({ kind: 'restore-read', entries: [{ chapterId: 4, read: false, lastPageRead: 3 }] })
    expect(inverseOf.remove({ previous: [{ mangaId: 7, categoryIds: [1], dateAdded: 5 }] })).toEqual({ kind: 'restore-library', entries: [{ mangaId: 7, categoryIds: [1], dateAdded: 5 }] })
    expect(inverseOf.add({ mangaId: 8, categoryIds: [1] })).toEqual({ kind: 'remove-library', mangaIds: [8] })
    expect(inverseOf.reorder({ previous: [1, 2, 3] })).toEqual({ kind: 'reorder-categories', categoryIds: [1, 2, 3] })
    expect(inverseOf.enqueue([1, 2])).toEqual({ kind: 'cancel-downloads', chapterIds: [1, 2] })
    expect(inverseOf.cancel([1, 2])).toEqual({ kind: 'enqueue-downloads', chapterIds: [1, 2] })
  })

  it('knows when there is nothing to undo', () => {
    expect(isNoop(inverseOf.read({ previous: [] }))).toBe(true)
    expect(isNoop(inverseOf.categories({ previous: [] }))).toBe(true)
    expect(isNoop(inverseOf.add({ mangaId: 1, categoryIds: [] }))).toBe(false)
    expect(isNoop(inverseOf.reorder({ previous: [1] }))).toBe(false)
  })
})

describe('applyInverse', () => {
  it('restores categories and returns the redo from the restore response', async () => {
    const { api, calls } = fakeApi()
    const redo = await applyInverse(api, { kind: 'restore-categories', entries: [{ mangaId: 1, categoryIds: [2] }] })
    expect(calls).toEqual([['restoreCategories', [{ mangaId: 1, categoryIds: [2] }]]])
    expect(redo).toEqual({ kind: 'restore-categories', entries: [{ mangaId: 1, categoryIds: [9] }] })
  })

  it('restores read state and redoes with what the restore replaced', async () => {
    const { api, calls } = fakeApi()
    const redo = await applyInverse(api, { kind: 'restore-read', entries: [{ chapterId: 5, read: false, lastPageRead: 4 }] })
    expect(calls[0][0]).toBe('restoreRead')
    expect(redo).toEqual({ kind: 'restore-read', entries: [{ chapterId: 5, read: true, lastPageRead: 0 }] })
  })

  it('puts removed titles back, and redo removes the same ids', async () => {
    const { api, calls } = fakeApi()
    const entries = [
      { mangaId: 1, categoryIds: [2], dateAdded: 10 },
      { mangaId: 3, categoryIds: [], dateAdded: 20 },
    ]
    const redo = await applyInverse(api, { kind: 'restore-library', entries })
    expect(calls).toEqual([['restoreToLibrary', entries]])
    expect(redo).toEqual({ kind: 'remove-library', mangaIds: [1, 3] })
  })

  it('undoes an add by removing it, and redo restores what was removed', async () => {
    const { api } = fakeApi()
    const redo = await applyInverse(api, inverseOf.add({ mangaId: 1, categoryIds: [2] }))
    expect(api.removeFromLibrary).toHaveBeenCalledWith([1])
    expect(redo).toEqual({ kind: 'restore-library', entries: [{ mangaId: 1, categoryIds: [2], dateAdded: 10 }] })
  })

  it('reorders categories back and offers the order it replaced', async () => {
    const { api } = fakeApi()
    expect(await applyInverse(api, { kind: 'reorder-categories', categoryIds: [1, 2, 3] })).toEqual({ kind: 'reorder-categories', categoryIds: [3, 2, 1] })
  })

  it('swaps enqueue and cancel for downloads', async () => {
    const { api } = fakeApi()
    expect(await applyInverse(api, { kind: 'cancel-downloads', chapterIds: [4] })).toEqual({ kind: 'enqueue-downloads', chapterIds: [4] })
    expect(await applyInverse(api, { kind: 'enqueue-downloads', chapterIds: [4] })).toEqual({ kind: 'cancel-downloads', chapterIds: [4] })
  })

  it('undo then redo round-trips to the same call', async () => {
    const { api, calls } = fakeApi()
    const undo: Inverse = { kind: 'reorder-categories', categoryIds: [1, 2] }
    const redo = await applyInverse(api, undo)
    await applyInverse(api, redo)
    expect(calls.map((c) => c[0])).toEqual(['reorderCategories', 'reorderCategories'])
  })

  it('propagates failures so nothing is reported as undone', async () => {
    const { api } = fakeApi()
    ;(api.restoreRead as ReturnType<typeof vi.fn>).mockRejectedValueOnce(new Error('offline'))
    await expect(applyInverse(api, { kind: 'restore-read', entries: [] })).rejects.toThrow('offline')
  })
})
