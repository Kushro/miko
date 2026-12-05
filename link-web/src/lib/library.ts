// Pure views over LibraryResponse, plus the optimistic patches used while a write is in flight.
import type { CategoryDto, LibraryResponse } from './api/types'

/** A category id, or "All". */
export type CatKey = number | 'all'

/** Title ids shown for a category, in the phone's order (api.md: `order` / `allOrder`). */
export function idsIn(lib: LibraryResponse, cat: CatKey): number[] {
  if (cat === 'all') return lib.allOrder
  return lib.order.find((o) => o.categoryId === cat)?.mangaIds ?? []
}

/** Categories that can be reordered or dropped on: everything visible except system ones. */
export function userCategories(lib: LibraryResponse): CategoryDto[] {
  return lib.categories.filter((c) => !c.system)
}

/** A category's shown name. The system "Default" category comes with an empty name: the web names it. */
export function displayName(c: Pick<CategoryDto, 'name' | 'system'>, defaultLabel: string): string {
  return c.system && !c.name.trim() ? defaultLabel : c.name
}

export function categoryName(lib: LibraryResponse | null, cat: CatKey, allLabel: string, defaultLabel: string): string {
  if (cat === 'all') return allLabel
  const c = lib?.categories.find((x) => x.id === cat)
  return c ? displayName(c, defaultLabel) : ''
}

/** True when `ids` are in title order, so the bar can say the phone sorts alphabetically. */
export function isAlphabetical(titles: string[], locale: string): boolean {
  for (let i = 1; i < titles.length; i++) if (titles[i - 1].localeCompare(titles[i], locale, { sensitivity: 'base' }) > 0) return false
  return titles.length > 1
}

/**
 * `POST /library/move` semantics (LibraryScreenModel.setMangaCategories): from a category the
 * titles move (removed from it), from "All" or a system category they are only added.
 */
export function moveRequest(ids: number[], from: CatKey, to: number, lib: LibraryResponse) {
  const fromCat = from === 'all' ? null : lib.categories.find((c) => c.id === from)
  const remove = fromCat && !fromCat.system ? [fromCat.id] : []
  return { mangaIds: ids, addCategoryIds: [to], removeCategoryIds: remove }
}

/** Optimistic version of a move: updates memberships, per-category order and counts. */
export function applyMove(lib: LibraryResponse, ids: number[], add: number[], remove: number[]): LibraryResponse {
  const moving = new Set(ids)
  const manga = lib.manga.map((m) =>
    moving.has(m.id)
      ? { ...m, categoryIds: [...new Set([...m.categoryIds.filter((c) => !remove.includes(c)), ...add])] }
      : m,
  )
  const order = lib.order.map((o) => {
    if (remove.includes(o.categoryId)) return { ...o, mangaIds: o.mangaIds.filter((id) => !moving.has(id)) }
    if (add.includes(o.categoryId)) {
      const have = new Set(o.mangaIds)
      return { ...o, mangaIds: [...o.mangaIds, ...ids.filter((id) => !have.has(id))] }
    }
    return o
  })
  for (const c of add) {
    if (!order.some((o) => o.categoryId === c)) order.push({ categoryId: c, mangaIds: [...ids] })
  }
  const counts = new Map<number, number>()
  for (const o of order) counts.set(o.categoryId, o.mangaIds.length)
  const categories = lib.categories.map((c) => (counts.has(c.id) ? { ...c, mangaCount: counts.get(c.id)! } : c))
  return { ...lib, manga, order, categories }
}

/** Optimistic version of `PUT /categories/order` (system categories keep their place). */
export function applyCategoryOrder(lib: LibraryResponse, userOrder: number[]): LibraryResponse {
  const byId = new Map(lib.categories.map((c) => [c.id, c]))
  const sys = lib.categories.filter((c) => c.system)
  const rest = userOrder.map((id) => byId.get(id)).filter((c): c is CategoryDto => !!c)
  return { ...lib, categories: [...sys, ...rest].map((c, i) => ({ ...c, order: i })) }
}

/** Visible categories shared by every title in `ids` (to pre-tick the bulk "Categories…" dialog). */
export function commonCategories(lib: LibraryResponse, ids: number[]): number[] {
  const sets = ids.map((id) => new Set(lib.manga.find((m) => m.id === id)?.categoryIds ?? []))
  if (!sets.length) return []
  return [...sets[0]].filter((c) => sets.every((s) => s.has(c)))
}
