# Link

**English** · [Español](./es.md) · [Documentation](../../README.md)

> Work in progress (branch `feat/link`). This page describes the agreed design; the code is landing
> in pieces.

Link turns the phone into a small web server on your Wi-Fi. From a PC browser on the same network
you open `http://<phone address>:4567`, pair once with a code, and then manage the library and read
chapters. The phone stays the single source of truth: the web has no database and no library logic
of its own, every action calls the same use cases the app uses, and the web never queues writes
while the phone is unreachable.

- **Wire contract:** [api.md](./api.md) (REST `/api/v1`, WebSocket `/api/v1/ws`, image proxy `/img`).
  Read it before touching `link-server/`, `link-web/` or the app backend.
- **Scope:** roadmap v1 (pairing, library by category, search and add with the duplicate warning,
  several categories at once, web reader saving progress and updating trackers, hidden categories,
  live events) and v2 (drag between categories, box selection, category reordering, bulk read /
  move / remove, download queue, migrate from the duplicate warning). Remote access, TLS and mDNS
  are out of scope.

## Pieces

| Piece | Where | What |
|---|---|---|
| Server | `link-server/` (pure Kotlin/JVM, package `tachiyomi.link`) | Ktor CIO server, pairing, scope and Origin checks, WebSocket. Knows nothing about Android. |
| Backend | `app/…/eu/kanade/tachiyomi/link/` | Implements `LinkBackend` and `LinkPairingStore` on top of the existing interactors. |
| Web app | `link-web/` (Svelte 5 + TypeScript + Vite) | Built by Gradle with a downloaded Node; shipped in the APK assets under `link/`. |
| Phone UI | More › Link, `LinkService` | On/off, pairing code and QR, paired devices, settings, foreground service. |
| Settings | `eu.kanade.domain.link.LinkPreferences` | Port 4567, auto-stop 15 min, code 2 min, 5 attempts, 60 s lockout, default scope full, hidden categories off, save progress on, trackers on. |

## Decisions

- Foreground service type `connectedDevice` (prerequisite permission `CHANGE_NETWORK_STATE`);
  `dataSync` is the fallback if Google Play refuses it; `specialUse` is ruled out.
- LAN only, plain HTTP, bound to the Wi-Fi address, private remote addresses only, Host/Origin
  checked. One 256-bit token per browser in an `HttpOnly; SameSite=Strict` cookie; the phone keeps
  only its hash. Paired devices are app state and never go into backups.
- Each device is **Full** or **Read-only**; read-only can browse, read and save its own progress.
- Hidden categories reach the web only with *Show hidden categories in Link* on.
- Finishing a chapter in the web marks it read and updates trackers (switchable), like the phone
  reader; incognito mode wins over both.
- Only categories can be reordered from the web, never titles.
- With the biometric app lock on, paired browsers keep working; turning Link on and pairing
  require unlocking.

## Building

`./gradlew assembleDebug` builds the web app too (first run downloads Node 26 LTS and the npm
packages). `-Pskip-link-web` ships a one-line placeholder page instead, for fast builds.
`./gradlew :link-web:check` runs `svelte-check` and `vitest`; `./gradlew :link-server:test` runs the
server tests on the JVM.
