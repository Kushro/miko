// Library actions shared by the grid, the detail pane, Explore and the reader. Each one is a single
// write through `app.write`, which announces it and offers Undo from api.md's inverse calls.
import { api, isApiError } from '../api/client'
import type { ChapterDto, SearchMangaDto } from '../api/types'
import { t } from '../i18n'
import { applyCategoryOrder, applyMove, categoryName, moveRequest, userCategories, type CatKey } from '../library'
import { inverseOf } from '../undo'
import { app } from './app.svelte'
import { ui } from './ui.svelte'

function titleOf(id: number): string {
  return app.mangaById.get(id)?.title ?? ''
}

function where(ids: number[]): string {
  const lib = app.library
  if (!ids.length || !lib) return t.whereNone
  return t.list(ids.map((id) => t.q(categoryName(lib, id, t.all, t.defaultCategory))))
}

export async function moveTo(ids: number[], from: CatKey, to: number): Promise<boolean> {
  const lib = app.library
  if (!lib || !ids.length || from === to) return false
  const req = moveRequest(ids, from, to, lib)
  const added = req.removeCategoryIds.length === 0
  const r = await app.write(() => api.move(req), {
    optimistic: () => app.patchLibrary((l) => applyMove(l, ids, req.addCategoryIds, req.removeCategoryIds)),
    message: () => t.moved(ids.length, titleOf(ids[0]), categoryName(app.library, to, t.all, t.defaultCategory), added),
    inverse: inverseOf.categories,
  })
  return r !== null
}

/** Moves a user category to position `at` among the visible user categories. */
export async function reorderCategory(id: number, at: number): Promise<boolean> {
  const lib = app.library
  if (!lib) return false
  const ids = userCategories(lib).map((c) => c.id)
  const from = ids.indexOf(id)
  const to = Math.max(0, Math.min(ids.length - 1, at))
  if (from < 0 || from === to) return false
  const next = ids.slice()
  next.splice(from, 1)
  next.splice(to, 0, id)
  const name = categoryName(lib, id, t.all, t.defaultCategory)
  const r = await app.write(() => api.reorderCategories(next), {
    optimistic: () => app.patchLibrary((l) => applyCategoryOrder(l, next)),
    message: () => t.catMoved(name, to + 1),
    inverse: inverseOf.reorder,
  })
  return r !== null
}

export function markRead(mangaIds: number[], read: boolean): Promise<unknown> {
  return app.write(() => api.setRead({ read, mangaIds }), {
    message: () => t.markedRead(mangaIds.length, titleOf(mangaIds[0]), read),
    inverse: inverseOf.read,
  })
}

export function markChapters(chapters: ChapterDto[], read: boolean, label: string): Promise<unknown> {
  return app.write(() => api.setRead({ read, chapterIds: chapters.map((c) => c.id) }), {
    message: () => t.chapterMarked(label, read),
    inverse: inverseOf.read,
  })
}

export function removeFromLibrary(mangaIds: number[]): Promise<unknown> {
  const title = titleOf(mangaIds[0])
  return app.write(() => api.removeFromLibrary(mangaIds), {
    message: () => t.removed(mangaIds.length, title),
    inverse: inverseOf.remove,
  })
}

/** "Categories…" on one title (edit) or a selection (bulk): the same list for all of them. */
export async function editCategories(mangaIds: number[], checked: number[]): Promise<void> {
  const lib = app.library
  if (!lib || !mangaIds.length || !app.canWrite()) return
  const one = mangaIds.length === 1
  const picked = await ui.askCategories({
    title: one ? t.catsEditTitle(titleOf(mangaIds[0])) : t.catsBulkTitle(mangaIds.length),
    body: one ? t.catsPickMany : t.catsBulkBody,
    confirm: t.save,
    categories: userCategories(lib),
    checked,
    defaultIds: [],
  })
  if (!picked) return
  await app.write(() => api.setCategories({ mangaIds, categoryIds: picked }), {
    message: () => (one ? t.catsNowIn(titleOf(mangaIds[0]), where(picked)) : t.catsSet(mangaIds.length, '', where(picked))),
    inverse: inverseOf.categories,
  })
}

export function downloadChapters(chapters: ChapterDto[], label: string): Promise<unknown> {
  const ids = chapters.map((c) => c.id)
  return app.write(() => api.enqueueDownloads(ids), {
    message: () => t.downloadStarted(label),
    inverse: () => inverseOf.enqueue(ids),
  })
}

/**
 * The add flow, in the app's order (BrowseSourceScreen): already in library → duplicates →
 * categories. Resolves with the library id when the title ended up in the library.
 */
export async function addFromSearch(hit: SearchMangaDto, sourceName: string): Promise<number | null> {
  if (!app.canWrite()) return null
  let check
  try {
    check = await api.checkDuplicates(hit.mangaId)
  } catch (e) {
    app.fail(e)
    return null
  }
  if (check.inLibrary) {
    ui.showSnack(t.alreadyInLibrary(hit.title))
    app.openInLibrary(hit.mangaId)
    return hit.mangaId
  }
  let force = false
  if (check.duplicates.length) {
    const choice = await ui.askDuplicates({ title: hit.title, sourceName, duplicates: check.duplicates })
    if (choice.action === 'cancel') return null
    if (choice.action === 'open') {
      app.openInLibrary(choice.mangaId)
      return choice.mangaId
    }
    if (choice.action === 'migrate') return migrate(choice.fromMangaId, hit, sourceName)
    force = true
  }
  return addWithCategories(hit.mangaId, hit.title, check.defaultCategoryIds, force, sourceName, hit)
}

async function addWithCategories(
  mangaId: number,
  title: string,
  defaults: number[],
  force: boolean,
  sourceName: string,
  hit: SearchMangaDto,
): Promise<number | null> {
  const lib = app.library
  const cats = lib ? userCategories(lib) : []
  let categoryIds: number[] | null = null
  if (cats.length) {
    const picked = await ui.askCategories({
      title: t.catsAddTitle(title),
      body: t.catsPickMany,
      confirm: t.addToLibrary,
      categories: cats,
      checked: defaults,
      defaultIds: defaults,
    })
    if (!picked) return null
    categoryIds = picked
  }
  if (!app.canWrite()) return null
  app.markOwnWrite()
  try {
    const r = await api.addManga({ mangaId, categoryIds, force })
    app.announce(t.added(title, where(r.categoryIds)), inverseOf.add(r))
    return r.mangaId
  } catch (e) {
    return addRetryOnConflict(hit, sourceName, e)
  }
}

/** Handles the two 409s of `POST /manga` that can only happen in a race (the phone changed meanwhile). */
export async function addRetryOnConflict(hit: SearchMangaDto, sourceName: string, e: unknown): Promise<number | null> {
  if (isApiError(e, 'already_in_library')) {
    ui.showSnack(t.alreadyInLibrary(hit.title))
    if (e.body?.mangaId) app.openInLibrary(e.body.mangaId)
    return e.body?.mangaId ?? null
  }
  if (isApiError(e, 'duplicate')) return addFromSearch(hit, sourceName)
  app.fail(e)
  return null
}

async function migrate(fromMangaId: number, hit: SearchMangaDto, sourceName: string): Promise<number | null> {
  const from = app.mangaById.get(fromMangaId)?.title ?? ''
  const ok = await ui.confirm({ title: t.migrateTitle, body: t.migrateBody(from, hit.title, sourceName), confirm: t.migrate })
  if (!ok || !app.canWrite()) return null
  app.markOwnWrite()
  ui.showSnack(t.working)
  try {
    const r = await api.migrate({ fromMangaId, toMangaId: hit.mangaId })
    app.markOwnWrite()
    await app.refreshLibrary(false)
    ui.showSnack(t.migrated(hit.title))
    app.openInLibrary(r.mangaId)
    return r.mangaId
  } catch (e) {
    app.fail(e)
    return null
  }
}
