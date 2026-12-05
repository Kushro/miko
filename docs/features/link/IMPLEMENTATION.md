# Link: who owns what (temporary — delete before merging `feat/link`)

Phase 0 (this commit) set up the contract and every shared hook. Four workers now build Link in
parallel on `feat/link`. **A worker edits only the paths listed under its name.** Anything not
listed belongs to nobody: ask the coordinator before touching it.

Contract: [api.md](./api.md). Overview: [en.md](./en.md).

## Rules for everyone

- **The contract is frozen.** The contract files are `link-server/src/main/kotlin/tachiyomi/link/api/*.kt`,
  `LinkBackend.kt`, `LinkPairingStore.kt`, `LinkImage.kt`, `LinkAssetSource.kt`,
  `LinkApiException.kt`, `LinkServerConfig.kt`, the public signatures of `LinkServer.kt`,
  `link-web/src/lib/api/types.ts` and `api.md`. To change them, ask the coordinator. Once approved,
  **W1** edits the Kotlin files and `api.md` and **W3** edits `types.ts`, in the same round.
- **Only the orchestrator runs Gradle.** Workers do not run `./gradlew` (parallel runs on one tree
  corrupt the caches). `npm` inside `link-web/` is fine for W3.
- Strings: `i18n-miko` only (`MKMR`), base + `es` ("tú"). **W4 owns both strings files**; another
  worker that needs a string asks W4 through the coordinator. The server and the backend return
  English `message`s; the web localises by `error` code.
- Mark new code in existing files with `// MIKO -->` … `// MIKO <--`. Brand-new files under the
  paths below need a marker only around the whole file, as phase 0 did.

## W1 — `link-server` implementation and tests

Owns:

- `link-server/src/main/kotlin/tachiyomi/link/LinkServer.kt` (replace the `TODO()` bodies; keep the
  public signatures).
- `link-server/src/main/kotlin/tachiyomi/link/internal/**` (new): Ktor setup, routing for every
  endpoint of `api.md`, JSON config (`ignoreUnknownKeys`, `explicitNulls = false`,
  `encodeDefaults = true`, class discriminator `type`), cookie auth and token hashing, Host/Origin
  and private-address checks, scope checks, pairing codes with expiry/attempts/growing lockout,
  NDJSON search stream with `searchConcurrency`, the WebSocket (backend events + `session.revoked`,
  `scope.changed` from `LinkPairingStore.devices`, `link.stopping`, 15 s `heartbeat`), `/img`
  streaming with the `Cache-Control` of api.md, static files from `LinkAssetSource` with an
  `index.html` fallback for client routes, `lastActivity`, `connectedDevices`.
- `link-server/src/main/resources/META-INF/proguard/link-server.pro` (new): R8 rules for Ktor and
  the DTOs. R8 reads them from the jar, so `app/proguard-rules.pro` stays untouched.
- `link-server/src/test/kotlin/tachiyomi/link/**` (new): `testApplication` tests with a fake
  backend and an in-memory pairing store: pairing (ok, wrong code, 429 then 423, expiry, single
  use, `pairing_closed`), 401 without cookie, 403 `read_only` on every **Full** route, 403
  `bad_origin`, 409 `duplicate` body shape, NDJSON streaming, WebSocket heartbeat and revocation.
- `link-server/build.gradle.kts` (only if a dependency is missing).
- After coordinator approval: the Kotlin contract files and `docs/features/link/api.md`.

## W2 — app backend (`LinkBackend`, `LinkPairingStore`, `SaveReadingProgress`)

Owns:

- `app/src/main/java/eu/kanade/tachiyomi/link/backend/**` (new). Expected files:
  `AppLinkBackend.kt` (implements `LinkBackend` with the interactors named in api.md),
  `LinkMappers.kt` (domain → DTO), `LinkLibraryVisibility.kt` (hidden-categories rule, reading
  `LinkPreferences.showHiddenCategories()` live), `LinkImageProvider.kt` (download → `ChapterCache`
  → `HttpSource.getImage`, `CoverCache`, source icons), `LinkSearch.kt` (global-search filters,
  `activeSourcePreset`, concurrency), `LinkEvents.kt` (SQLDelight/`DownloadManager` flows →
  `LinkEvent`), `PreferenceLinkPairingStore.kt` (JSON in `LinkPreferences.pairedDevices()`),
  `AndroidLinkAssetSource.kt` (`AssetManager`, prefix `link/`).
- `app/src/main/java/eu/kanade/domain/link/interactor/SaveReadingProgress.kt` (new): mirrors
  `ReaderViewModel.updateChapterProgress` / `updateChapterProgressOnComplete` (incognito check,
  `UpdateChapter`, `UpsertHistory`, `TrackChapter`, delete-after-read, duplicates read).
  `ReaderViewModel` itself is **not** touched.
- `app/src/main/java/eu/kanade/tachiyomi/di/LinkBackendModule.kt`: register `LinkBackend`,
  `LinkPairingStore`, `LinkAssetSource`, `SaveReadingProgress`.
- `app/src/test/java/eu/kanade/tachiyomi/link/**` and
  `app/src/test/java/eu/kanade/domain/link/**` (new): mapper tests, hidden-categories rule, and a
  test that `SaveReadingProgress` calls the same interactors as the phone reader.

Reads but does not edit: `LinkPreferences.kt` (phase 0; if a key is missing, ask the coordinator —
**W4** then adds it, see below).

## W3 — `link-web`

Owns everything under `link-web/` **except** `link-web/build.gradle.kts` (W3 may ask the
coordinator for a change there; the orchestrator applies it). That includes `package.json` and
`package-lock.json` (new dependencies), `vite.config.ts`, `tsconfig.json`, `index.html`, `src/**`
and its tests (`src/**/*.test.ts`, run by `./gradlew :link-web:check`).

The app covers: pairing screen, library grid with categories (drag, box selection, Alt+↑/↓),
details panel with chapters, search grouped *Built-in* / *Extensions* with the progressive NDJSON
stream, add flow with duplicates/migrate/categories, undo snackbar using the inverse calls of
api.md, read-only state, offline banner (no queued writes), reader (vertical and paged) with
progress and the "Go there" offer, download queue. The approved prototype is the visual reference.
After coordinator approval: `link-web/src/lib/api/types.ts`.

## W4 — phone UI, service, notification

Owns:

- `app/src/main/java/eu/kanade/tachiyomi/link/LinkService.kt` (new; the manifest entry
  `.link.LinkService`, type `connectedDevice`, already exists).
- `app/src/main/java/eu/kanade/tachiyomi/link/service/**` (new): `LinkController` (owns the
  `LinkServer`, builds `LinkServerConfig` from `LinkPreferences`, binds to the Wi-Fi network via
  `ConnectivityManager.requestNetwork`, proposes the next free port), `LinkNotifier`, Wi-Fi lock +
  partial wake lock while a browser is connected, auto-stop on `lastActivity`/`connectedDevices`,
  stop on leaving Wi-Fi, the "Stop" broadcast receiver.
- `app/src/main/java/eu/kanade/tachiyomi/di/LinkServiceModule.kt`: register `LinkController`.
- `app/src/main/java/eu/kanade/tachiyomi/ui/link/**` and
  `app/src/main/java/eu/kanade/presentation/more/link/**` (new): Link screen (off / on, warnings,
  address, code + QR with the existing zxing dependency, paired devices with scope switch and
  revoke), Link settings screen, biometric unlock before turning on and before showing a code.
- Edits inside `// MIKO` blocks of these shared files (W4 is the only worker touching them):
  - `app/src/main/java/eu/kanade/presentation/more/MoreScreen.kt` (row under "Download queue"),
  - `app/src/main/java/eu/kanade/tachiyomi/ui/more/MoreTab.kt` (navigation),
  - `app/src/main/java/eu/kanade/presentation/more/settings/screen/tree/SettingsSearchIndex.kt`
    (search entry "Link" linking to the screen; **no** new Settings root entry),
  - `app/src/main/java/eu/kanade/tachiyomi/data/notification/Notifications.kt` (Link channel),
  - `app/src/main/AndroidManifest.xml` (only if a receiver is needed),
  - `app/src/main/java/eu/kanade/domain/link/LinkPreferences.kt` (only to add a missing key),
  - `i18n-miko/src/commonMain/moko-resources/base/strings.xml` and `…/es/strings.xml` (all Link
    strings, for every worker),
  - `docs/features/link/en.md`, `docs/features/link/es.md`, and the Link rows of
    `docs/README.md` / `docs/README.es.md` (final user docs).

## Phase 0 files (done; owner for later edits in brackets)

| File | Later edits |
|---|---|
| `gradle/libs.versions.toml` (Ktor 3.6.2, node-gradle 7.1.0) | coordinator |
| `settings.gradle.kts` (modules + Node.js ivy repo) | coordinator |
| `app/build.gradle.kts` (dependency + `LinkWebAssetsTask` wiring) | coordinator |
| `buildSrc/…/tasks/LinkWebAssetsTask.kt` | coordinator |
| `link-web/build.gradle.kts` | coordinator |
| `app/src/main/java/eu/kanade/tachiyomi/App.kt` (imports the two Link modules) | nobody |
| `app/src/main/java/eu/kanade/tachiyomi/di/PreferenceModule.kt` (`LinkPreferences`) | nobody |
| `app/src/main/AndroidManifest.xml` | W4 |
| `LinkPreferences.kt` | W4 |
| `AGENTS.md`, `.gitignore` | coordinator |
| Contract files (see the rules) | W1 (Kotlin, api.md) + W3 (types.ts), after approval |

## Integration order

W1 and W3 can start at once against the contract (W1 with fakes, W3 against a mock of api.md).
W2 needs only the contract. W4 needs `LinkServer`'s public API (frozen) and W2's DI registrations
at run time, not at compile time. The orchestrator builds after each merge.
