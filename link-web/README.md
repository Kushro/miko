# Miko Link web app

The browser side of Miko Link (Svelte 5 + TypeScript + Vite). The phone serves the build from the
APK assets; see `docs/features/link/en.md` and the wire contract `docs/features/link/api.md`.

```bash
npm ci
npm run dev       # against the built-in mock of the phone (no phone needed)
LINK_PHONE=http://192.168.1.42:4567 npm run dev   # against a real phone (proxy)
npm run check     # svelte-check (types + a11y)
npm test          # vitest: API client, undo inverses, selection, progress, library, i18n
npm run build     # dist/, copied into the APK by Gradle
```

## Dev mock

`mock/plugin.ts` is a Vite middleware that implements `api.md` in memory, including the NDJSON
search stream, the WebSocket events and generated SVG covers and pages. It is only loaded by
`vite serve`. The pairing code is **123456**. These URLs act as the phone:

| URL | Does |
|---|---|
| `/__mock/reset` | Back to the seed data, unpaired. |
| `/__mock/scope` | Toggles this browser between full and read-only (`scope.changed`). |
| `/__mock/hidden` | Toggles *Show hidden categories in Link* (`settings.changed`). |
| `/__mock/incognito` | Toggles incognito (progress is not saved). |
| `/__mock/add` | The phone adds a title (`library.changed`). |
| `/__mock/read?chapter=<id>&page=<n>` | The phone's reader moves a chapter (`chapter.progress`, offers *Go there*). |
| `/__mock/revoke` | Revokes this browser (`session.revoked`, close 4401). |
| `/__mock/silence` | Stops the heartbeat: after 35 s the web shows *Reconnecting*. |
| `/__mock/down`, `/__mock/up` | The phone becomes unreachable / reachable. |
| `/__mock/stop?reason=idle` | Link stops (`link.stopping`, close 1001). |

Asura Scans always answers with a Cloudflare challenge and Mangakakalot with an error, to show
those states in Explore.

## Layout

- `src/lib/api/` — `types.ts` (contract mirror, frozen) and `client.ts` (fetch + NDJSON).
- `src/lib/state/` — `app.svelte.ts` (session, connection, WebSocket heartbeat, writes and undo),
  `ui.svelte.ts` (snackbar, toasts, dialogs), `actions.ts` (library actions), `theme.svelte.ts`.
- `src/lib/undo.ts`, `selection.ts`, `progress.ts`, `library.ts` — pure logic, unit tested.
- `src/lib/i18n/` — `en.ts` / `es.ts`, picked from `navigator.language`. Web strings live here,
  not in moko resources.
- `src/lib/components/` — the screens.
- `src/lib/ui/icons.ts` — Material Symbols paths (Apache-2.0) inlined, so the page makes no
  request outside the LAN.
