// Mirror of link-server/src/main/kotlin/tachiyomi/link/api/*.kt — see docs/features/link/api.md.
// Change the Kotlin DTOs, this file and api.md together, or none of them.
// Optional (`?`) = the Kotlin field has a default and may be absent; `| null` = nullable without default.

// ---- Common ----

export type LinkScope = 'full' | 'read-only'

export type LinkErrorCode =
  | 'bad_request'
  | 'not_paired'
  | 'invalid_code'
  | 'read_only'
  | 'bad_origin'
  | 'not_found'
  | 'duplicate'
  | 'already_in_library'
  | 'pairing_locked'
  | 'pairing_closed'
  | 'too_many_attempts'
  | 'challenge_required'
  | 'source_error'
  | 'internal'
  | 'preset_exists'

export interface ErrorResponse {
  error: LinkErrorCode
  message: string
  duplicates?: DuplicateDto[] | null
  mangaId?: number | null
  retryAfterSeconds?: number | null
  attemptsLeft?: number | null
  sourceName?: string | null
}

export interface OkResponse {
  ok: boolean
}

export interface PairRequest {
  code: string
  deviceName: string
}

export interface SessionResponse {
  deviceId: string
  deviceName: string
  scope: LinkScope
  pairedAt: number
  phone: PhoneInfoDto
}

export interface PhoneInfoDto {
  model: string
  appVersion: string
  batteryPercent?: number | null
  charging?: boolean | null
  wifiName?: string | null
  incognito: boolean
}

export type ReaderModeDto = 'webtoon' | 'paged'

export interface WebSettingsDto {
  showHiddenCategories: boolean
  saveProgress: boolean
  updateTrackers: boolean
  incognito: boolean
  defaultCategoryId: number | null
  readerMode: ReaderModeDto
  preloadPages: number
  showNsfwSources: boolean
  autoStopMinutes: number
}

// ---- Library ----

export type MangaStatusDto =
  | 'unknown'
  | 'ongoing'
  | 'completed'
  | 'licensed'
  | 'publishing_finished'
  | 'cancelled'
  | 'on_hiatus'

export interface CategoryDto {
  id: number
  name: string
  order: number
  hidden: boolean
  system: boolean
  mangaCount: number
}

export interface CategoriesResponse {
  categories: CategoryDto[]
}

export interface LibraryMangaDto {
  id: number
  title: string
  author?: string | null
  artist?: string | null
  sourceId: string
  sourceName: string
  coverUrl: string
  status: MangaStatusDto
  categoryIds: number[]
  unreadCount: number
  readCount: number
  chapterCount: number
  downloadedCount: number
  dateAdded: number
  lastReadAt?: number | null
  latestUploadAt?: number | null
  nextChapterId?: number | null
}

export interface CategoryOrderDto {
  categoryId: number
  mangaIds: number[]
}

export interface LibraryResponse {
  categories: CategoryDto[]
  manga: LibraryMangaDto[]
  order: CategoryOrderDto[]
  allOrder: number[]
}

export interface ReorderCategoriesRequest {
  categoryIds: number[]
}

export interface ReorderCategoriesResponse {
  previous: number[]
}

export interface MangaCategoriesDto {
  mangaId: number
  categoryIds: number[]
}

export interface SetCategoriesRequest {
  mangaIds: number[]
  categoryIds: number[]
}

export interface MoveMangaRequest {
  mangaIds: number[]
  addCategoryIds?: number[]
  removeCategoryIds?: number[]
}

export interface RestoreCategoriesRequest {
  entries: MangaCategoriesDto[]
}

export interface CategoriesChangeResponse {
  previous: MangaCategoriesDto[]
}

export interface RemoveFromLibraryRequest {
  mangaIds: number[]
}

export interface RemovedMangaDto {
  mangaId: number
  categoryIds: number[]
  dateAdded: number
}

export interface RemoveFromLibraryResponse {
  previous: RemovedMangaDto[]
}

export interface RestoreToLibraryRequest {
  entries: RemovedMangaDto[]
}

// ---- Sources, search, add, migrate ----

export type SourceGroupKind = 'built-in' | 'extensions'

export type SourceKindDto = 'built-in' | 'built-in-dedicated' | 'extension' | 'extension-enhanced'

export interface SourceDto {
  /** String on purpose: 64-bit source ids overflow JS numbers. */
  id: string
  name: string
  lang: string
  kind: SourceKindDto
  nsfw: boolean
  pinned: boolean
  supportsLatest: boolean
  iconUrl?: string | null
}

export interface SourceGroupDto {
  kind: SourceGroupKind
  sources: SourceDto[]
}

export interface SourcesResponse {
  groups: SourceGroupDto[]
  languages: string[]
  /** The phone's source groups (SY source categories); `sourceIds` lists only sources visible to the web. */
  presets?: SourcePresetDto[]
}

export interface SourcePresetDto {
  name: string
  sourceIds: string[]
  /** The preset that filters the phone's Sources tab and global search. */
  active: boolean
}

/** `POST /presets` and `PUT /presets/{name}`: the preset's (new) name and members. */
export interface PresetRequest {
  name: string
  sourceIds: string[]
}

export interface SearchMangaDto {
  mangaId: number
  sourceId: string
  title: string
  coverUrl: string
  author?: string | null
  inLibrary: boolean
}

export type SearchStatus = 'ok' | 'error' | 'challenge'

/** One NDJSON line of `GET /api/v1/search`. */
export interface SourceSearchResultDto {
  sourceId: string
  sourceName: string
  page: number
  status: SearchStatus
  manga?: SearchMangaDto[]
  hasNextPage?: boolean
  error?: string | null
  /** How long this source took, set by the server on every line. */
  elapsedMs?: number | null
}

export type DuplicateKind = 'exact' | 'possible'

export interface DuplicateDto {
  manga: LibraryMangaDto
  kind: DuplicateKind
}

export interface DuplicateCheckRequest {
  mangaId: number
}

export interface DuplicateCheckResponse {
  inLibrary: boolean
  duplicates: DuplicateDto[]
  defaultCategoryIds: number[]
}

export interface AddMangaRequest {
  mangaId: number
  categoryIds?: number[] | null
  force?: boolean
}

export interface AddMangaResponse {
  mangaId: number
  categoryIds: number[]
  /** Details, chapters and trackers still loading on the phone; `manga.changed` follows. */
  detailsPending?: boolean
}

export type MigrationFlagDto =
  | 'chapters'
  | 'categories'
  | 'tracks'
  | 'custom-cover'
  | 'notes'
  | 'remove-download'

export interface MigrateMangaRequest {
  fromMangaId: number
  toMangaId: number
  replace?: boolean
  flags?: MigrationFlagDto[] | null
}

export interface MigrateMangaResponse {
  mangaId: number
}

// ---- Details, chapters, reader, downloads ----

export interface MangaDetailDto {
  id: number
  title: string
  author?: string | null
  artist?: string | null
  description?: string | null
  genres?: string[]
  status: MangaStatusDto
  sourceId: string
  sourceName: string
  sourceKind?: SourceKindDto | null
  coverUrl: string
  webUrl?: string | null
  inLibrary: boolean
  categoryIds: number[]
  dateAdded?: number | null
  lastUpdatedAt?: number | null
  chapterCount: number
  unreadCount: number
}

export type DownloadStateDto = 'none' | 'queued' | 'downloading' | 'downloaded' | 'error'

export interface ChapterDto {
  id: number
  mangaId: number
  name: string
  number: number
  scanlator?: string | null
  uploadDate?: number | null
  read: boolean
  bookmark: boolean
  lastPageRead: number
  download: DownloadStateDto
  downloadProgress?: number | null
}

export interface ChaptersResponse {
  mangaId: number
  chapters: ChapterDto[]
}

export interface SetReadRequest {
  read: boolean
  chapterIds?: number[]
  mangaIds?: number[]
}

export interface ChapterReadStateDto {
  chapterId: number
  read: boolean
  lastPageRead: number
}

export interface ReadStateChangeResponse {
  previous: ChapterReadStateDto[]
}

export interface RestoreReadStateRequest {
  entries: ChapterReadStateDto[]
}

export interface PageDto {
  index: number
  url: string
}

export interface PagesResponse {
  chapterId: number
  mangaId: number
  chapterName: string
  pages: PageDto[]
  startPage: number
  prevChapterId?: number | null
  nextChapterId?: number | null
  incognito: boolean
}

export interface ProgressRequest {
  page: number
  totalPages: number
  finished?: boolean
  readDurationMs?: number
}

export interface ProgressResponse {
  saved: boolean
  read: boolean
  trackersUpdated: boolean
}

export interface DownloadItemDto {
  chapterId: number
  mangaId: number
  mangaTitle: string
  chapterName: string
  state: DownloadStateDto
  progress: number
  pagesDownloaded?: number | null
  totalPages?: number | null
}

export interface DownloadQueueResponse {
  running: boolean
  waitingReason?: string | null
  items: DownloadItemDto[]
}

export interface ChapterIdsRequest {
  chapterIds: number[]
}

// ---- WebSocket events (`/api/v1/ws`) ----

export type StopReason = 'user' | 'idle' | 'wifi_lost' | 'time_limit' | 'error'

export type LinkEvent =
  | { type: 'library.changed'; mangaIds?: number[] }
  | { type: 'categories.changed' }
  | { type: 'manga.changed'; mangaId: number }
  | { type: 'chapter.progress'; mangaId: number; chapterId: number; page: number; read: boolean; deviceId?: string | null }
  | { type: 'download.progress'; mangaId: number; chapterId: number; state: DownloadStateDto; progress: number }
  | { type: 'download.queue'; running: boolean }
  | { type: 'settings.changed' }
  | { type: 'sources.changed' }
  | { type: 'session.revoked' }
  | { type: 'scope.changed'; scope: LinkScope }
  | { type: 'link.stopping'; reason: StopReason }
  | { type: 'heartbeat'; serverTime: number }

export type LinkEventType = LinkEvent['type']
