# Miko UX and performance redesign (December 2026)

Summary of the audit run on 1 December 2026 against build `app.miko.dev` 1.2.0-23 (`2a36fdd`) and of the resulting proposal. The full evidence lives outside the repository, in `~/miko-ux-audit/2026-12-01/`.

## What was audited

About 130 surfaces, from the library to onboarding, with 450 screenshots and 22 recorded flows on Pixel emulators running Android 14, in Spanish, against real sources (Asura Scans, MangaDex) and a remote upscaling server.

## Method

- Three independent critiques using Nielsen heuristics and persona walkthroughs: library and browse 18/40, reader and upscaling 16/40, settings, accessibility and copy 12/20.
- Static performance analysis with `file:line` references, plus measurements from `gfxinfo`, Perfetto traces, video and SQL logs.
- A benchmark against Mihon, Kotatsu, Mangayomi and Material 3.

Limits: emulator and debug build; no TalkBack, tablet or physical-device tests.

## Key findings

124 findings: 2 P0, 44 P1, 67 P2 and 11 P3.

- **P0.** Migration deletes downloads by default without saying so. The reader freezes and is closed while remote upscaling runs (emulator; still to be repeated on hardware).
- **Silent changes with no way back.** Adding, moving or marking as read never say where things went and cannot be undone.
- **Long-press means seven things.** It adds in the catalog and selects in the library.
- **Upscaling tells four stories** from three data sources, and none shows a server failure.
- **Duplicated settings.** 49 reader keys live in two places; Settings › Reader holds 71 rows.
- **Accessibility and copy.** Switches without accessible state, 44 dp rows, English strings, mixed registers and raw Java exceptions.
- **Performance.** Writes are fast (143 ms median per add). Cold start takes 4.5 s because about 1,000 sources are rewritten on every launch; an animated GIF cover redraws the details screen at 12 frames per second; with 20 catalog pages loaded, each add fires 1,277 queries.

## Decisions

1. **Undo, not a queue.** Every library change is one transaction that stores the previous state. A snackbar offers "Deshacer" and an "Actividad" screen offers the same "Deshacer" for 14 days. A real queue is kept for long jobs.
2. **Long-press selects everywhere**, with a labelled action bar. A setting keeps quick add for anyone who already had a default category.
3. **One upscaling state** (`UpscaleProgressStore`), event-driven and per page.
4. **One indicator with text** replaces overlay variants A to D and explains errors.
5. **Quick changes in the reader, permanent ones in Settings**, linked and with the scope shown.
6. **Settings goes from 13 entries to 11**, wrapping inherited screens instead of moving their rows.
7. **One row, one feedback pattern, one red.** A 48 dp setting row, a snackbar for every write, the "Original" theme as default and an error colour that differs from the primary.

## Roadmap

- **Phase 0, short fixes and mitigations.** Safe migration, accessible state, readable errors, onboarding, copy, cold start, static covers, plus a mitigation for the reader freeze under upscaling and its hardware re-measurement. Closes 1 P0 and 20 P1 and addresses the second P0.
- **Phase 1, interaction.** Batch writes, undo, Actividad, unified selection.
- **Phase 2, image enhancement.** Single state, status strip, indicator, history, server setup with validation.
- **Phase 3, reader and settings.** Quick sheet, sub-pages, new tree, search.
- **Phase 4, polish.**

Everything respects the fork: `// MIKO` islands, strings in `i18n-miko`, migrations `55.sqm` and `56.sqm`.

## Where the evidence lives

`~/miko-ux-audit/2026-12-01/`: `design/proposal.md`, `design/DESIGN-target.md`, `design/artifact/index.html`, plus `findings/`, `flows/`, `perf/`, `screens/`, `context/`.
