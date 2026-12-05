# Miko Link: API contract (v1 + v2)

This file is the single source of truth for the Link wire format. The Kotlin types live in
`link-server/src/main/kotlin/tachiyomi/link/api/` and the TypeScript mirror in
`link-web/src/lib/api/types.ts`. **Change all three in the same commit, or none.**

The web app and the server ship in the same APK, so there is no protocol versioning beyond the
`/api/v1` prefix: the two always match.

## Conventions

| Topic | Rule |
|---|---|
| Base | REST under `/api/v1`, WebSocket at `/api/v1/ws`, images under `/img`, the web app at `/` (from APK assets `link/`). |
| Encoding | JSON (`application/json; charset=utf-8`), field names in camelCase, enums as the lower-case strings listed below. Unknown fields are ignored on both sides (`ignoreUnknownKeys = true`, `explicitNulls = false`, `encodeDefaults = true`). |
| Ids | Manga, chapter and category ids are JSON numbers (SQLite autoincrement, safe in JS). **Source ids are strings**: they are 64-bit hashes and overflow `Number.MAX_SAFE_INTEGER`. |
| Times | Epoch milliseconds (`number`). `null` = unknown. |
| Auth | Cookie `miko_link=<token>`; `HttpOnly; SameSite=Strict; Path=/`; no `Max-Age` (a session cookie that the phone revokes, not the clock). Token: 256 random bits, base64url. The phone stores only `sha256(token)` in hex. |
| Host / Origin | Every request: `Host` must be `<bound Wi-Fi address>:<port>`. Every write (`POST`/`PUT`/`DELETE`) and the WebSocket upgrade: `Origin` must be `http://<same host>`. Otherwise **403 `bad_origin`**. The remote address must be private (RFC 1918, link-local, or the ULA/link-local IPv6 ranges); otherwise the connection is dropped. |
| Scope | Each device is `full` or `read-only`. Endpoints marked **Full** answer **403 `read_only`** to a read-only device. Everything else, including `PUT /chapters/{id}/progress`, works for both. |
| Hidden categories | When the Link setting *Show hidden categories* is off, hidden categories are never sent, a title whose only categories are hidden is never sent (not in the library, not as a duplicate, not by id: **404**), and ids of hidden categories in a request are **404**. Writes always **preserve** memberships the web cannot see: setting the visible categories of a title keeps its hidden ones. |
| Concurrency | Last write wins, as between two screens of the app. |
| Conditional GETs | `GET /library`, `/categories`, `/sources`, `/manga/{id}` and `/manga/{id}/chapters` send a weak `ETag` (`W/"…"`, a hash of the JSON body) with `Cache-Control: private, no-cache`; a matching `If-None-Match` (weak comparison, lists and `*` accepted) gets an empty **304**. Auth runs first, so a 304 still needs the cookie. Other endpoints and images keep their own caching. |
| Incognito | When the phone is in incognito mode, progress is not saved (`ProgressResponse.saved = false`) and the reader shows it (`PagesResponse.incognito`). |

### Errors

Every non-2xx response with a body is an `ErrorResponse`:

```ts
{ error: LinkErrorCode, message: string,
  duplicates?: DuplicateDto[], mangaId?: number,
  retryAfterSeconds?: number, attemptsLeft?: number, sourceName?: string }
```

| HTTP | `error` | When | Extra fields |
|---|---|---|---|
| 400 | `bad_request` | Malformed JSON, missing field, out-of-range value. | |
| 401 | `not_paired` | No cookie, unknown token, or revoked device. The web shows the pairing screen. | |
| 401 | `invalid_code` | `POST /pair` with a wrong or expired code. | `attemptsLeft` |
| 403 | `read_only` | A **Full** endpoint called by a read-only device. | |
| 403 | `bad_origin` | Host/Origin check failed. | |
| 404 | `not_found` | Unknown id, or an id hidden by the hidden-categories rule. | |
| 409 | `duplicate` | `POST /manga` without `force` and the title has duplicates in the library. | `duplicates` |
| 409 | `already_in_library` | `POST /manga` for a title that is already a favourite. | `mangaId` |
| 423 | `pairing_locked` | `POST /pair` during a lockout. | `retryAfterSeconds` |
| 423 | `pairing_closed` | `POST /pair` while no code is on the phone's screen. | |
| 429 | `too_many_attempts` | The wrong code that used up the last attempt; the lockout starts now. | `retryAfterSeconds` |
| 502 | `source_error` | The source failed (network, parse, HTTP error). | `sourceName` |
| 503 | `challenge_required` | The source needs a Cloudflare/WebView check that only the phone can do. The phone shows a notification that opens the WebView. | `sourceName` |
| 409 | `preset_exists` | `POST /presets`, or a rename by `PUT /presets/{name}`, to a name another preset already has. | |
| 500 | `internal` | Anything else. | |

## Pairing and session

### `POST /api/v1/pair` — public

The only endpoint that works without the cookie (besides the static web app).

Request `PairRequest`:

```ts
{ code: string /* six digits */, deviceName: string /* e.g. "Chrome on Linux", from the UA, ≤ 64 chars */ }
```

Response **200** `SessionResponse` plus `Set-Cookie: miko_link=…`. Errors: `invalid_code` (401),
`too_many_attempts` (429), `pairing_locked` (423), `pairing_closed` (423).

Rules (server-enforced, values from `LinkServerConfig`):

- A code exists only while the Link screen is open on the phone with the app unlocked
  (`LinkServer.openPairing()`); it expires after `codeExpirySeconds` (60/120/300, default 120) and
  works **once**. A successful pairing closes pairing until the phone issues a new code.
- `maxAttempts` (default 5) wrong codes start a lockout of `lockoutSeconds` (default 60); each
  further lockout in the same server run doubles it. Attempts are counted globally, not per IP.
  The phone shows the lockout from `LinkServer.pairingLockedUntil` (epoch ms of its end, null when
  not locked); it is not visible in this API beyond `retryAfterSeconds`.
- The new device gets `defaultScope` (default `full`).

### `GET /api/v1/session`

Response **200** `SessionResponse`:

```ts
{ deviceId: string, deviceName: string, scope: "full" | "read-only", pairedAt: number,
  phone: { model: string, appVersion: string, batteryPercent?: number, charging?: boolean,
           wifiName?: string /* null without location permission */, incognito: boolean } }
```

**401 `not_paired`** when the cookie is missing or revoked. The web calls this on load.

### `DELETE /api/v1/session`

Unpairs this browser (same as *Revoke* on the phone) and clears the cookie. **200** `OkResponse`.

## Settings

### `GET /api/v1/settings`

Read-only view of the phone settings the web must honour. Response `WebSettingsDto`:

```ts
{ showHiddenCategories: boolean, saveProgress: boolean, updateTrackers: boolean, incognito: boolean,
  defaultCategoryId: number | null /* LibraryPreferences.defaultCategory(); null = ask */,
  readerMode: "webtoon" | "paged" /* from the phone's default reading mode */,
  preloadPages: number /* reader preload size */, showNsfwSources: boolean, autoStopMinutes: number /* 0 = never */ }
```

There is no write endpoint: every setting is changed on the phone.

## Library and categories

### `GET /api/v1/library`

Response `LibraryResponse`:

```ts
{ categories: CategoryDto[],          // visible categories, phone order; "Default" (id 0, system) only if it has titles
  manga: LibraryMangaDto[],           // every visible library title, once
  order: { categoryId: number, mangaIds: number[] }[],  // per category, in the phone's sort for that category
  allOrder: number[] }                // every title, in the phone's global library sort
```

`CategoryDto`: `{ id, name, order, hidden, system, mangaCount }`.

`LibraryMangaDto`:

```ts
{ id: number, title: string, author?: string, artist?: string, sourceId: string, sourceName: string,
  coverUrl: string /* "/img/cover/{id}?v={coverLastModified}" */, status: MangaStatus,
  categoryIds: number[] /* visible only */, unreadCount: number, readCount: number, chapterCount: number,
  downloadedCount: number, dateAdded: number, lastReadAt?: number, latestUploadAt?: number,
  nextChapterId?: number /* first unread chapter in reading order */ }
```

`MangaStatus`: `"unknown" | "ongoing" | "completed" | "licensed" | "publishing_finished" | "cancelled" | "on_hiatus"`.

Titles are never reordered from the web: only categories are (decision "no manual title order").
Per-category sort comes from the phone, including Miko "Special" categories.

### `GET /api/v1/categories`

Response `CategoriesResponse` `{ categories: CategoryDto[] }`, same filtering as above.

### `PUT /api/v1/categories/order` — **Full**

Request `ReorderCategoriesRequest` `{ categoryIds: number[] }`: **every visible** non-system
category, in the new order. Hidden categories the web cannot see keep their relative place.
**400** if the list is not exactly the visible set.

Response `ReorderCategoriesResponse` `{ previous: number[] }`.
**Undo**: `PUT /categories/order` with `previous`.

Backed by `ReorderCategory`.

## Sources and search

### `GET /api/v1/sources`

The same sources global search uses: `SourceManager.getVisibleOnlineSources()` (enabled
languages, disabled sources removed, `show_nsfw_source`), the active source preset
(`SourcePreferences.activeSourcePreset()`), and `AdultSourceFilter`. `LocalSource` and
not-installed stubs are excluded. No Link-specific source settings exist.

Response `SourcesResponse`:

```ts
{ groups: { kind: "built-in" | "extensions", sources: SourceDto[] }[],  // built-in first; empty groups omitted
  languages: string[],                                                    // enabled languages, for filter chips
  presets: SourcePresetDto[] }                                            // the phone's source groups; [] when none
```

`SourcePresetDto`: `{ name: string, sourceIds: string[] /* only sources visible to the web */, active: boolean }`.
A preset is a SY source category; `active` is the one in `SourcePreferences.activeSourcePreset()`.

`SourceDto`: `{ id: string, name, lang, kind: SourceKind, nsfw, pinned, supportsLatest, iconUrl?: "/img/source/{id}" }`.
`SourceKind`: `"built-in" | "built-in-dedicated" | "extension" | "extension-enhanced"`
(`built-in*` go in the `built-in` group, `extension*` in `extensions`). Inside a group: pinned first,
then the phone's source order.

### Source presets — **Full**

The phone's source groups (SY source categories), as listed in `SourcesResponse.presets`. Every
successful call makes the backend emit `sources.changed`.

| Call | Body | Answer | Errors |
|---|---|---|---|
| `POST /api/v1/presets` | `PresetRequest` | **201** `SourcePresetDto` | 400 `bad_request`, 409 `preset_exists` |
| `PUT /api/v1/presets/{name}` | `PresetRequest` (renames when `name` differs) | **200** `SourcePresetDto` | 400, 404 `not_found`, 409 `preset_exists` |
| `DELETE /api/v1/presets/{name}` | — | **204** (no body) | 404 `not_found` |

`PresetRequest`: `{ name: string, sourceIds: string[] }`. `{name}` in the path is URL-encoded. The
server trims the name and the ids, drops duplicate and blank ids, and answers **400** for a blank
name, a name over 64 characters or with control characters, or an empty id list. Deleting the
active preset leaves no preset active.

Backend: `LinkBackend.createPreset(request)`, `updatePreset(name, request)`, `deletePreset(name)`;
presets are listed through `sources()`.

### `GET /api/v1/search?q={query}&sources={id,id,…}&perSourceLimit={n}` — progressive

Searches page 1 of every listed source (the phone's default scope, i.e. every source of
`GET /sources`, when `sources` is absent), at most `searchConcurrency` (5) at once, like global
search. Response **200**, `Content-Type: application/x-ndjson`, streamed: **one
`SourceSearchResultDto` per line, per source, in completion order**. The headers go out at once and
each line is flushed as its source finishes. The stream ends when every source has answered. A
failing source does not fail the request: it yields a line with `status: "error"` or
`"challenge"`. A source still running after `LinkServerConfig.sourceTimeoutSeconds` (20 s) is
abandoned and yields `status: "error"` with `error: "timeout"`, so one slow source never holds the
stream. An empty `q` is **400**.

`perSourceLimit` (default 20, 1–50, otherwise **400**) caps the hits of each source. The server
passes it to `LinkBackend.search(query, sourceIds, perSourceLimit)` (the backend should cut the
hits *before* storing them with `NetworkToLocalManga`, which is the slow part) and also cuts every
line itself; a cut line reports `hasNextPage: true`. "Load more" continues at page 2, so hits past
the limit on page 1 are not shown.

`SourceSearchResultDto`:

```ts
{ sourceId: string, sourceName: string, page: number, status: "ok" | "error" | "challenge",
  manga: SearchMangaDto[], hasNextPage: boolean, error?: string /* "timeout" after the per-source timeout */,
  elapsedMs?: number /* time this source took; set by the server on every stream line */ }
```

`SearchMangaDto`: `{ mangaId: number, sourceId: string, title: string, coverUrl: string, author?: string, inLibrary: boolean }`.
Hits are stored locally with `NetworkToLocalManga` (as browsing in the app does), so they already
have a `mangaId` that works with `GET /manga/{id}`, `/img/cover/{id}` and `POST /manga`.

### `GET /api/v1/sources/{sourceId}/search?q={query}&page={n}`

One page of one source (retry after an error, or "load more"). Response `SourceSearchResultDto`.
Unlike the stream, a failure here is an HTTP error: **502 `source_error`** / **503 `challenge_required`**.

## Adding, duplicates and migration

The order is the app's (`BrowseSourceScreen`): already in library → duplicates → categories.

### `POST /api/v1/manga/check`

Request `DuplicateCheckRequest` `{ mangaId: number }`. Response `DuplicateCheckResponse`:

```ts
{ inLibrary: boolean, duplicates: { manga: LibraryMangaDto, kind: "exact" | "possible" }[],
  defaultCategoryIds: number[] /* categories to pre-tick: the phone's default category, or [] */ }
```

`exact` comes from `GetDuplicateLibraryManga`, `possible` from `PossibleDuplicates` (80 %
threshold, at most 5). Titles hidden by the hidden-categories rule are not listed.

### `POST /api/v1/manga` — **Full**

Request `AddMangaRequest`:

```ts
{ mangaId: number, categoryIds?: number[] | null /* null/absent = phone default behaviour */, force?: boolean /* default false */ }
```

Response **201** `AddMangaResponse` `{ mangaId: number, categoryIds: number[], detailsPending: boolean /* default false */ }`.
It answers as soon as the title is a favourite with its categories set; fetching details and
chapters and auto-binding trackers continue in the background (`detailsPending: true`), followed by
`manga.changed`. The duplicate check stays synchronous: 409 `duplicate` comes before anything is added.
Errors: **409 `duplicate`** with `duplicates` (unless `force: true`), **409 `already_in_library`**
with `mangaId`, 404.

Does what `BrowseSourceScreenModel.changeMangaFavorite` does: favourite + `dateAdded`, default
chapter settings, auto-bind enhanced trackers, then `SetMangaCategories`.
**Undo**: `POST /library/remove` with `[mangaId]`.

### `POST /api/v1/manga/migrate` — **Full** (v2)

The *Migrate* button of the duplicates dialog. Request `MigrateMangaRequest`:

```ts
{ fromMangaId: number /* the library title */, toMangaId: number /* the search hit */,
  replace?: boolean /* default true; false = copy */,
  flags?: ("chapters" | "categories" | "tracks" | "custom-cover" | "notes" | "remove-download")[] | null /* null = phone's saved flags */ }
```

Response `MigrateMangaResponse` `{ mangaId: number }` (the title now in the library).
Backed by `MigrateMangaUseCase` with `rethrowErrors = true`; a failure is 502/503.
**No undo**: the web asks for confirmation first.

## Bulk library edits

Each bulk edit returns the **previous state** of what it touched; the web's *Undo* sends that
state to the listed inverse call. Undo calls also return the previous state, so redo works the
same way. All are **Full**.

| Operation | Call | Returns | Undo (inverse call) |
|---|---|---|---|
| Set categories of N titles | `PUT /library/categories` | `CategoriesChangeResponse` | `PUT /library/categories/restore` with `{ entries: previous }` |
| Move / add / remove categories | `POST /library/move` | `CategoriesChangeResponse` | `PUT /library/categories/restore` with `{ entries: previous }` |
| Restore category lists | `PUT /library/categories/restore` | `CategoriesChangeResponse` | itself, with the new `previous` |
| Mark read / unread | `POST /chapters/read` | `ReadStateChangeResponse` | `POST /chapters/read/restore` with `{ entries: previous }` |
| Restore read state | `POST /chapters/read/restore` | `ReadStateChangeResponse` | itself |
| Remove from library | `POST /library/remove` | `RemoveFromLibraryResponse` | `POST /library/restore` with `{ entries: previous }` |
| Add to library | `POST /manga` | `AddMangaResponse` | `POST /library/remove` with `{ mangaIds: [mangaId] }` |
| Reorder categories | `PUT /categories/order` | `ReorderCategoriesResponse` | `PUT /categories/order` with `{ categoryIds: previous }` |
| Enqueue downloads | `POST /downloads` | `OkResponse` | `POST /downloads/cancel` with the same ids |

### `PUT /api/v1/library/categories` — **Full**

Same visible category list for every listed title ("Categories…" dialog on one title or a
selection). Request `SetCategoriesRequest` `{ mangaIds: number[], categoryIds: number[] }`.
`categoryIds: []` = no visible category (the title stays in its hidden ones, or in Default).
Response `CategoriesChangeResponse` `{ previous: { mangaId: number, categoryIds: number[] }[] }`.
Backed by `SetMangaCategories.await(mangaId, categoryIds ∪ hiddenOnes)`.

### `POST /api/v1/library/move` — **Full**

Drag to a category, or "Move to…". From a category it **moves** (`removeCategoryIds = [thatCategory]`),
from "All" it **adds**. Request `MoveMangaRequest`:

```ts
{ mangaIds: number[], addCategoryIds?: number[], removeCategoryIds?: number[] }
```

Response `CategoriesChangeResponse`. Same semantics as `LibraryScreenModel.setMangaCategories(list, add, remove)`.

### `PUT /api/v1/library/categories/restore` — **Full**

Request `RestoreCategoriesRequest` `{ entries: { mangaId, categoryIds }[] }`: each title gets
exactly its listed visible categories (hidden memberships preserved). Response `CategoriesChangeResponse`.

### `POST /api/v1/chapters/read` — **Full**

Request `SetReadRequest` `{ read: boolean, chapterIds?: number[], mangaIds?: number[] }`.
`mangaIds` means every chapter of those titles (library bulk action); both lists may be combined.
Response `ReadStateChangeResponse` `{ previous: { chapterId, read, lastPageRead }[] }` with only
the chapters whose state actually changed. Backed by `SetReadStatus` (which also applies "delete
after read" and marks duplicates read when the phone does). Marking read does **not** update
trackers; only finishing a chapter in the reader does.

### `POST /api/v1/chapters/read/restore` — **Full**

Request `RestoreReadStateRequest` `{ entries: { chapterId, read, lastPageRead }[] }`.
Response `ReadStateChangeResponse`. Writes with `UpdateChapter` (no side effects such as deleting
downloads).

### `POST /api/v1/library/remove` — **Full**

Request `RemoveFromLibraryRequest` `{ mangaIds: number[] }`. Unfavourites; **never deletes
downloads** (so undo is complete). Response `RemoveFromLibraryResponse`
`{ previous: { mangaId, categoryIds /* visible + hidden */, dateAdded }[] }`.

### `POST /api/v1/library/restore` — **Full**

Request `RestoreToLibraryRequest` `{ entries: RemovedMangaDto[] }`: favourite again with the same
`dateAdded` and categories. **200** `OkResponse`.

## Details, chapters and the reader

### `GET /api/v1/manga/{id}?refresh={bool}`

Works for library titles and for search hits. `refresh=true` fetches details from the source
first (as opening a title in the app does when it is not initialised). Response `MangaDetailDto`:

```ts
{ id, title, author?, artist?, description?, genres: string[], status: MangaStatus,
  sourceId: string, sourceName: string, sourceKind?: SourceKind, coverUrl: string, webUrl?: string,
  inLibrary: boolean, categoryIds: number[], dateAdded?: number, lastUpdatedAt?: number,
  chapterCount: number, unreadCount: number }
```

### `GET /api/v1/manga/{id}/chapters?refresh={bool}`

`refresh=true` syncs with the source first (`SyncChaptersWithSource`). Response `ChaptersResponse`
`{ mangaId, chapters: ChapterDto[] }`, in the phone's chapter sort for that title, with the phone's
chapter filters **not** applied (the web filters client-side).

`ChapterDto`:

```ts
{ id, mangaId, name: string, number: number, scanlator?: string, uploadDate?: number,
  read: boolean, bookmark: boolean, lastPageRead: number,
  download: "none" | "queued" | "downloading" | "downloaded" | "error", downloadProgress?: number /* 0–100 */ }
```

### `GET /api/v1/chapters/{id}/pages`

May hit the network (page list). Response `PagesResponse`:

```ts
{ chapterId, mangaId, chapterName: string, pages: { index: number, url: string /* "/img/page/{chapterId}/{index}" */ }[],
  startPage: number /* lastPageRead, 0 when read */, prevChapterId?: number, nextChapterId?: number,
  incognito: boolean }
```

Errors: 404, 502 `source_error`, 503 `challenge_required`.

### `PUT /api/v1/chapters/{id}/progress` — read-only devices allowed

Sent on every page change (debounced by the web to ≤ 1/s) and once at the end.
Request `ProgressRequest`:

```ts
{ page: number /* 0-based page on screen */, totalPages: number, finished?: boolean, readDurationMs?: number /* since the last report */ }
```

Response `ProgressResponse` `{ saved: boolean, read: boolean, trackersUpdated: boolean }`.

Behaviour (the `SaveReadingProgress` use case, mirroring `ReaderViewModel.updateChapterProgress`
and `updateChapterProgressOnComplete`):

1. Incognito (`GetIncognitoState`) or the Link setting *Save progress* off → nothing is written,
   `saved: false`.
2. Otherwise `UpdateChapter(lastPageRead = page)`; `UpsertHistory` with `readDurationMs` when > 0.
3. `finished: true` (or `page == totalPages - 1`) → chapter read, then, if *Update trackers* is on,
   `TrackChapter` (`trackersUpdated: true`), delete-after-read and mark-duplicates-read as the phone
   reader does.
4. Emits `chapter.progress` with this device's id.

## Images

`GET /img/cover/{mangaId}`, `GET /img/page/{chapterId}/{index}`, `GET /img/source/{sourceId}`.
Cookie auth as everywhere; no Origin check (images are `GET`). Streamed with the backend's
`Content-Type` and, when known, `Content-Length`.

- Pages: downloaded chapter (`DownloadProvider`) → `ChapterCache` → `HttpSource.getImage(page)`
  with the source's own client, headers and Cloudflare interceptor.
  `Cache-Control: private, max-age=86400, immutable`.
- Covers: `CoverCache` (custom cover first) → the source. The `?v=` query from `coverUrl` busts the
  cache, so `Cache-Control: private, max-age=31536000, immutable`.
- Source icons: the extension icon or the parser favicon. `private, max-age=86400`.
- Errors: **404** (no body needed), 502, 503 `challenge_required` with JSON body.

## Downloads (v2)

### `GET /api/v1/downloads`

Response `DownloadQueueResponse`:

```ts
{ running: boolean, waitingReason?: string /* e.g. "Waiting for charging", from the Miko download restrictions, localised on the phone */,
  items: { chapterId, mangaId, mangaTitle: string, chapterName: string, state: DownloadState,
           progress: number /* 0–100 */, pagesDownloaded?: number, totalPages?: number }[] }
```

### `POST /api/v1/downloads` — **Full**

Request `ChapterIdsRequest` `{ chapterIds: number[] }`. Enqueues with
`DownloadManager.downloadChapters(manga, chapters)` and starts the queue. **200** `OkResponse`.

### `POST /api/v1/downloads/pause`, `POST /api/v1/downloads/resume` — **Full**

No body. **200** `OkResponse`.

### `POST /api/v1/downloads/cancel` — **Full**

Request `ChapterIdsRequest`. Removes them from the queue (partial files deleted, as in the app).
**200** `OkResponse`.

## WebSocket `/api/v1/ws`

Same cookie and Origin rules as a write. Server → browser only; the browser sends nothing
(anything it sends is ignored but counts as activity). Ktor's protocol pings run every 15 s too,
but browsers do not expose them, hence the `heartbeat` event.

Every frame is one JSON text frame `{ "type": <name>, …fields }` (`LinkEvent`, discriminator `type`).
Events carry ids only; the web refetches what it shows.

| `type` | Fields | Emitted by | When |
|---|---|---|---|
| `library.changed` | `mangaIds: number[]` (empty = everything) | backend | Favourite added/removed, category membership, read counts. Filtered by the hidden-categories rule. |
| `categories.changed` | — | backend | Category created/renamed/reordered/hidden/deleted. |
| `manga.changed` | `mangaId` | backend | Details or chapter list of one title. |
| `chapter.progress` | `mangaId, chapterId, page, read, deviceId?` | backend | Progress saved by the phone's reader (`deviceId` null) or by a browser. The web ignores its own `deviceId`; if another reader moved the chapter it has open, it offers *Go there* without moving. |
| `download.progress` | `mangaId, chapterId, state, progress` | backend | Throttled to ≤ 2/s per chapter. |
| `download.queue` | `running: boolean` | backend | Queue added to, paused, resumed, emptied. |
| `sources.changed` | — | backend | Sources, pins, presets or the active preset changed, on the phone or through `/presets`. Refetch `GET /sources`. |
| `settings.changed` | — | backend | A setting in `WebSettingsDto` changed (e.g. hidden categories → refetch library). |
| `session.revoked` | — | server | This device was revoked. The socket closes right after with code 4401. |
| `scope.changed` | `scope: "full" \| "read-only"` | server | This device's scope changed on the phone. |
| `link.stopping` | `reason: "user" \| "idle" \| "wifi_lost" \| "time_limit" \| "error"` | server | Link is stopping; the socket closes right after with code 1001. |
| `heartbeat` | `serverTime: number` | server | Every 15 s. Two missed beats (> 35 s of silence) = connection lost: the web stops writing and shows the offline banner (it never queues writes). |

On reconnect the web refetches `GET /session`, `GET /settings` and `GET /library`; there is no
event replay.

## Biometric lock

A paired browser keeps working while the app is locked (`SecurityPreferences.useAuthenticator()`);
turning Link on and showing a pairing code require unlocking. Neither is visible in this API.
