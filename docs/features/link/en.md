# Link

**English** · [Español](./es.md) · [Documentation](../../README.md)

Link turns the phone into a small web server on your Wi-Fi. From a PC browser on the same network
you open `http://<phone address>:4567`, pair once with a code, and then manage the library and read
chapters on the big screen. The phone stays the single source of truth: the web has no database
and no library logic of its own, every action calls the same use cases the app uses, and the web
never queues changes while the phone is unreachable.

## Turn it on

1. Connect the phone to Wi-Fi. Link does not work over mobile data, a hotspot you join from the PC
   through the internet, or a VPN.
2. Open **More › Link** (the row under *Download queue*). Before you turn it on, the screen lists
   what to know: the Wi-Fi it will use, that it uses battery, and that traffic is not encrypted
   inside your network.
3. Tap **Turn on Link**. With the app lock on (Settings › Security), Miko asks you to unlock
   first. On Android 13 and later it also asks once for notification permission, so you can see
   Link's notification and its **Stop** button.
4. The screen shows the address, for example `http://192.168.1.42:4567`. Tap the copy icon or
   type it in the PC's browser.

While Link runs, a notification says **Link active · 192.168.1.42:4567**, how many browsers are
connected and when it will stop by itself. **Stop** turns it off without opening the app.

Search "Link" in Settings to find the screen; its settings appear in the search too.

## Pair a browser

The first time a browser opens the address it asks for a pairing code.

1. On the phone, under **Pair a device**, tap **Show code and QR** (unlock first if the app lock
   is on).
2. Type the six digits in the browser, or scan the QR with a tablet: it opens the address.
3. The browser is now in **Paired devices** and stays signed in until you revoke it.

A code works **once**, only while the Link screen is open, and for 2 minutes (1, 2 or 5 in the
settings). After 5 wrong codes pairing locks for 60 seconds, and the wait doubles each time it
happens again while Link runs. Tap **Show a new code** to pair another device.

## Paired devices and permissions

Each paired browser shows its name (for example *Chrome on Linux*), its permission and when it was
last seen, or *connected now*.

- **Full control**: everything the web offers: add and remove titles, move them between
  categories, reorder categories, mark chapters read, download.
- **Read only**: browse the library, read, and save its own reading progress. Every other action is
  greyed out in the web.

Tap the permission chip to switch it; the browser picks up the change at once. **Revoke** signs the
browser out immediately; it needs a new code to come back. New devices get the permission chosen in
the settings (*Full control* by default).

## Settings

**More › Link ›** gear icon, or the **Link settings** row at the bottom of the screen.

| Setting | Default | What it does |
|---|---|---|
| Port | 4567 | Between 1024 and 65535. If another app uses it, Link offers the next free port. Changing it does not unpair anyone. |
| Stop when nobody connects | 15 min | 5, 15, 30 or 60 minutes without any browser connected, or Never. A notification says it stopped. |
| Stop when leaving this Wi-Fi | On | The address only exists on that network. |
| The code expires after | 2 min | 1, 2 or 5 minutes. |
| Lock after wrong codes | 5 attempts | 3, 5 or 10; then a 60 s wait that grows if it happens again. |
| Permission of new devices | Full control | Change it later on each device. |
| Show hidden categories in Link | Off | Off: the web never receives hidden categories or the titles that are only in them. |
| Save progress and history | On | From the web reader. Incognito mode still wins. |
| Update trackers | On | When a chapter is finished in the web, like the phone's reader. |

Port, code expiry, attempts and the permission of new devices apply the next time Link starts; the
others apply at once.

## Battery

Link keeps the Wi-Fi radio and the processor awake **only while a browser is connected**; with
nobody connected the phone can sleep, and after the auto-stop delay Link turns itself off. With
battery optimisation on, Android may still stop Link with the screen off: the Link screen and
Link settings offer **Remove the restriction**. For long sessions, keep the phone on the charger.

## Security

- The server listens on all of the phone's interfaces, but it only accepts requests whose `Host` is
  the phone's Wi-Fi address and port, and only from private-network (LAN) peers; everything else is
  refused. It is plain HTTP: anyone on the same network can see the traffic, so use it only on
  networks you trust.
- Each browser gets its own 256-bit token in an `HttpOnly; SameSite=Strict` cookie; the phone keeps
  only a hash of it. Requests from other sites are refused (Host and Origin checks).
- Paired devices are app state: they are never included in backups, so restoring a backup never
  lets a browser in.
- With the app lock on, paired browsers keep working while the phone is locked, but turning Link on
  and showing a pairing code require unlocking.

## Limits

- LAN only: no remote access, no TLS, no automatic discovery (mDNS). If the phone's address changes
  (another Wi-Fi, a new DHCP lease), open the new address shown on the Link screen.
- Only categories can be reordered from the web, never titles.
- The web needs the phone: if the phone goes away the web shows an offline banner and does not
  queue changes.

## For developers

- **Wire contract:** [api.md](./api.md) (REST `/api/v1`, WebSocket `/api/v1/ws`, image proxy
  `/img`). Read it before touching `link-server/`, `link-web/` or the app backend. Change the Kotlin
  DTOs, `link-web/src/lib/api/types.ts` and api.md together.
- **Scope:** roadmap v1 (pairing, library by category, search and add with the duplicate warning,
  several categories at once, web reader saving progress and updating trackers, hidden categories,
  live events) and v2 (drag between categories, box selection, category reordering, bulk read /
  move / remove, download queue, migrate from the duplicate warning).

| Piece | Where | What |
|---|---|---|
| Server | `link-server/` (pure Kotlin/JVM, package `tachiyomi.link`) | Ktor CIO server, pairing, scope and Origin checks, WebSocket. Knows nothing about Android. |
| Backend | `app/…/eu/kanade/tachiyomi/link/backend/` | Implements `LinkBackend` and `LinkPairingStore` on top of the existing interactors. |
| Web app | `link-web/` (Svelte 5 + TypeScript + Vite) | Built by Gradle with a downloaded Node; shipped in the APK assets under `link/`. |
| Controller | `app/…/eu/kanade/tachiyomi/link/service/LinkController.kt` | One `LinkServer` per run (its `LinkServerConfig` is built from `LinkPreferences` at start). Binds to the Wi-Fi network with `ConnectivityManager.requestNetwork`, probes the port and proposes the next free one, holds a Wi-Fi lock plus a partial wake lock while `connectedDevices` is not empty, auto-stops on `lastActivity`/`connectedDevices`, stops when the network is lost. |
| Service | `app/…/eu/kanade/tachiyomi/link/LinkService.kt` | Foreground service of type `connectedDevice`; notification channel `link_channel` (`Notifications.CHANNEL_LINK`). |
| Phone UI | `ui/link/LinkScreen.kt`, `presentation/more/link/` | More row (`LinkMoreRow`), Link screen, `LinkSettingsScreen` (a `SearchableSettings`, indexed by `settingsSearchIndex` under More). |
| Settings | `eu.kanade.domain.link.LinkPreferences` | Every default in the table above. `enabled()` and `pairedDevices()` are app-state keys. |

Decisions:

- Foreground service type `connectedDevice`. On Android 14+ it needs one prerequisite from its
  list; `CHANGE_NETWORK_STATE` (a normal permission, really used for `requestNetwork`) satisfies
  it. `dataSync` is the fallback if Google Play refuses it; `specialUse` is ruled out.
- Android 12+ forbids starting a foreground service from the background, so `LinkService` is only
  started from a tap on the Link screen (`LinkController.requestStart`). Nothing restarts Link after
  the process dies; `link_enabled` is reset at the next launch.
- Hidden categories, save progress and update trackers are read live by the backend; the server
  settings are fixed for one run.

Building: `./gradlew assembleDebug` builds the web app too (first run downloads Node 26 LTS and the
npm packages). `-Pskip-link-web` ships a one-line placeholder page instead, for fast builds.
`./gradlew :link-web:check` runs `svelte-check` and `vitest`; `./gradlew :link-server:test` runs
the server tests on the JVM.
