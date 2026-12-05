// Undo and redo for the bulk edits, built only from the inverse calls of api.md ("Bulk library edits").
// Every edit returns the previous state of what it touched; undo sends that state back, and the undo
// call itself returns the state it replaced, which is the redo.
import type { LinkApi } from './api/client'
import type {
  AddMangaResponse,
  CategoriesChangeResponse,
  ChapterReadStateDto,
  MangaCategoriesDto,
  ReadStateChangeResponse,
  RemovedMangaDto,
  RemoveFromLibraryResponse,
  ReorderCategoriesResponse,
} from './api/types'

export type Inverse =
  | { kind: 'restore-categories'; entries: MangaCategoriesDto[] }
  | { kind: 'restore-read'; entries: ChapterReadStateDto[] }
  | { kind: 'restore-library'; entries: RemovedMangaDto[] }
  | { kind: 'remove-library'; mangaIds: number[] }
  | { kind: 'reorder-categories'; categoryIds: number[] }
  | { kind: 'cancel-downloads'; chapterIds: number[] }
  | { kind: 'enqueue-downloads'; chapterIds: number[] }

/** The inverse of each forward call, from its response. */
export const inverseOf = {
  /** `PUT /library/categories`, `POST /library/move`, `PUT /library/categories/restore`. */
  categories: (r: CategoriesChangeResponse): Inverse => ({ kind: 'restore-categories', entries: r.previous }),
  /** `POST /chapters/read`, `POST /chapters/read/restore`. */
  read: (r: ReadStateChangeResponse): Inverse => ({ kind: 'restore-read', entries: r.previous }),
  /** `POST /library/remove`. */
  remove: (r: RemoveFromLibraryResponse): Inverse => ({ kind: 'restore-library', entries: r.previous }),
  /** `POST /manga`. */
  add: (r: AddMangaResponse): Inverse => ({ kind: 'remove-library', mangaIds: [r.mangaId] }),
  /** `PUT /categories/order`. */
  reorder: (r: ReorderCategoriesResponse): Inverse => ({ kind: 'reorder-categories', categoryIds: r.previous }),
  /** `POST /downloads` (the response is only `ok`, so the ids come from the request). */
  enqueue: (chapterIds: number[]): Inverse => ({ kind: 'cancel-downloads', chapterIds }),
  /** `POST /downloads/cancel`. */
  cancel: (chapterIds: number[]): Inverse => ({ kind: 'enqueue-downloads', chapterIds }),
}

/** True when undoing would change nothing (e.g. "mark read" on chapters that were all read). */
export function isNoop(inv: Inverse): boolean {
  switch (inv.kind) {
    case 'restore-categories':
    case 'restore-read':
    case 'restore-library':
      return inv.entries.length === 0
    case 'remove-library':
      return inv.mangaIds.length === 0
    case 'reorder-categories':
      return inv.categoryIds.length === 0
    case 'cancel-downloads':
    case 'enqueue-downloads':
      return inv.chapterIds.length === 0
  }
}

/** Sends the inverse call and returns the inverse of that call (the redo). */
export async function applyInverse(api: LinkApi, inv: Inverse): Promise<Inverse> {
  switch (inv.kind) {
    case 'restore-categories':
      return inverseOf.categories(await api.restoreCategories(inv.entries))
    case 'restore-read':
      return inverseOf.read(await api.restoreRead(inv.entries))
    case 'restore-library':
      await api.restoreToLibrary(inv.entries)
      return { kind: 'remove-library', mangaIds: inv.entries.map((e) => e.mangaId) }
    case 'remove-library':
      return inverseOf.remove(await api.removeFromLibrary(inv.mangaIds))
    case 'reorder-categories':
      return inverseOf.reorder(await api.reorderCategories(inv.categoryIds))
    case 'cancel-downloads':
      await api.cancelDownloads(inv.chapterIds)
      return inverseOf.cancel(inv.chapterIds)
    case 'enqueue-downloads':
      await api.enqueueDownloads(inv.chapterIds)
      return inverseOf.enqueue(inv.chapterIds)
  }
}
