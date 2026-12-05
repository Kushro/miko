import { describe, expect, it } from 'vitest'
import type { LibraryMangaDto, LibraryResponse } from './api/types'
import { applyCategoryOrder, applyMove, categoryName, commonCategories, displayName, idsIn, insertManga, isAlphabetical, libraryEntryFromHit, moveRequest, userCategories } from './library'

function manga(id: number, categoryIds: number[]): LibraryMangaDto {
  return {
    id,
    title: `T${id}`,
    sourceId: '1',
    sourceName: 'S',
    coverUrl: `/img/cover/${id}`,
    status: 'ongoing',
    categoryIds,
    unreadCount: 0,
    readCount: 0,
    chapterCount: 0,
    downloadedCount: 0,
    dateAdded: 0,
  }
}

const lib: LibraryResponse = {
  categories: [
    { id: 0, name: '', order: 0, hidden: false, system: true, mangaCount: 1 },
    { id: 1, name: 'A', order: 1, hidden: false, system: false, mangaCount: 2 },
    { id: 2, name: 'B', order: 2, hidden: false, system: false, mangaCount: 1 },
  ],
  manga: [manga(10, [1]), manga(11, [1, 2]), manga(12, [])],
  order: [
    { categoryId: 0, mangaIds: [12] },
    { categoryId: 1, mangaIds: [10, 11] },
    { categoryId: 2, mangaIds: [11] },
  ],
  allOrder: [12, 10, 11],
}

describe('library views', () => {
  it('lists titles per category in the phone order', () => {
    expect(idsIn(lib, 'all')).toEqual([12, 10, 11])
    expect(idsIn(lib, 1)).toEqual([10, 11])
    expect(idsIn(lib, 7)).toEqual([])
    expect(userCategories(lib).map((c) => c.id)).toEqual([1, 2])
  })

  it('moves from a category, adds from All or a system category', () => {
    expect(moveRequest([10], 1, 2, lib)).toEqual({ mangaIds: [10], addCategoryIds: [2], removeCategoryIds: [1] })
    expect(moveRequest([10], 'all', 2, lib)).toEqual({ mangaIds: [10], addCategoryIds: [2], removeCategoryIds: [] })
    expect(moveRequest([12], 0, 2, lib)).toEqual({ mangaIds: [12], addCategoryIds: [2], removeCategoryIds: [] })
  })

  it('applies a move optimistically (memberships, order, counts)', () => {
    const next = applyMove(lib, [10], [2], [1])
    expect(next.manga.find((m) => m.id === 10)?.categoryIds).toEqual([2])
    expect(idsIn(next, 1)).toEqual([11])
    expect(idsIn(next, 2)).toEqual([11, 10])
    expect(next.categories.find((c) => c.id === 1)?.mangaCount).toBe(1)
    expect(next.categories.find((c) => c.id === 2)?.mangaCount).toBe(2)
    expect(lib.manga[0].categoryIds).toEqual([1])
  })

  it('reorders user categories and keeps system ones first', () => {
    expect(applyCategoryOrder(lib, [2, 1]).categories.map((c) => c.id)).toEqual([0, 2, 1])
  })

  it('finds the categories every selected title shares', () => {
    expect(commonCategories(lib, [10, 11])).toEqual([1])
    expect(commonCategories(lib, [11])).toEqual([1, 2])
    expect(commonCategories(lib, [])).toEqual([])
  })

  it('names the system Default category, which comes with an empty name', () => {
    expect(displayName(lib.categories[0], 'Predeterminada')).toBe('Predeterminada')
    expect(displayName(lib.categories[1], 'Predeterminada')).toBe('A')
    expect(displayName({ name: 'Mine', system: true }, 'Default')).toBe('Mine')
    expect(categoryName(lib, 0, 'Todas', 'Predeterminada')).toBe('Predeterminada')
    expect(categoryName(lib, 'all', 'Todas', 'Predeterminada')).toBe('Todas')
  })

  it('tells whether the phone order is alphabetical', () => {
    expect(isAlphabetical(['Akane', 'blue Box', 'Dandadan'], 'es')).toBe(true)
    expect(isAlphabetical(['Dandadan', 'Akane'], 'es')).toBe(false)
    expect(isAlphabetical(['Solo'], 'es')).toBe(false)
  })

  it('inserts a just-added title into All and its categories at once', () => {
    const hit = { mangaId: 20, sourceId: '9', title: 'Nuevo', coverUrl: '/img/cover/20', author: 'A', inLibrary: false }
    const entry = libraryEntryFromHit(hit, 'Src', { mangaId: 20, categoryIds: [2], detailsPending: true }, 123)
    expect(entry).toMatchObject({ id: 20, title: 'Nuevo', sourceName: 'Src', categoryIds: [2], chapterCount: 0, dateAdded: 123 })
    const next = insertManga(lib, entry)
    expect(idsIn(next, 'all')).toEqual([12, 10, 11, 20])
    expect(idsIn(next, 2)).toEqual([11, 20])
    expect(idsIn(next, 1)).toEqual([10, 11])
    expect(next.categories.find((c) => c.id === 2)?.mangaCount).toBe(2)
    expect(lib.manga).toHaveLength(3)
  })

  it('puts a title with no category into the system Default, and ignores a title already there', () => {
    const entry = libraryEntryFromHit({ mangaId: 21, sourceId: '9', title: 'X', coverUrl: '', inLibrary: false }, 'S', { mangaId: 21, categoryIds: [] })
    const next = insertManga(lib, entry)
    expect(idsIn(next, 0)).toEqual([12, 21])
    expect(next.categories.find((c) => c.id === 0)?.mangaCount).toBe(2)
    expect(insertManga(next, entry)).toBe(next)
  })
})
