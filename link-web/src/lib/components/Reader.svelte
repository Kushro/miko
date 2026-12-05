<script lang="ts">
  // Reader: vertical (webtoon) or paged. Progress goes to the phone at most once a second and once
  // more at the end (finishing marks the chapter read and, if enabled, updates trackers). When
  // another reader moves this chapter, the web offers "Go there" without moving by itself.
  import { onDestroy, onMount, tick } from 'svelte'
  import { prefersReducedMotion } from 'svelte/motion'
  import { api, NetworkError } from '../api/client'
  import type { PagesResponse, ProgressRequest, ReaderModeDto } from '../api/types'
  import { t } from '../i18n'
  import { ProgressReporter } from '../progress'
  import { app } from '../state/app.svelte'
  import { ui } from '../state/ui.svelte'
  import Icon from './Icon.svelte'

  let { chapterId }: { chapterId: number } = $props()

  const MODE_KEY = 'miko-link-reader-mode'
  type SaveState = 'idle' | 'saving' | 'saved' | 'offline' | 'incognito' | 'off'

  let data = $state<PagesResponse | null>(null)
  let failed = $state(false)
  let title = $state('')
  let mode = $state<ReaderModeDto>(storedMode() ?? app.settings?.readerMode ?? 'webtoon')
  let page = $state(0)
  let dir = $state(0)
  let save = $state<SaveState>('idle')
  let savedPage = $state(0)
  let note = $state<{ page: number; phone: boolean; read: boolean } | null>(null)
  let broken = $state<Record<number, boolean>>({})
  let retries = $state<Record<number, number>>({})
  let loaded = $state<Record<number, boolean>>({})
  let root: HTMLDivElement
  let scroller = $state<HTMLDivElement>()
  let scrollLock = 0
  let keepalive = false

  const total = $derived(data?.pages.length ?? 0)
  const preload = $derived(Math.max(1, Math.min(10, app.settings?.preloadPages ?? 4)))
  const animMs = $derived(prefersReducedMotion.current ? 0 : 220)

  function storedMode(): ReaderModeDto | null {
    try {
      const v = localStorage.getItem(MODE_KEY)
      return v === 'webtoon' || v === 'paged' ? v : null
    } catch {
      return null
    }
  }

  const reporter = new ProgressReporter((req) => send(req))

  function send(req: ProgressRequest) {
    if (app.conn !== 'ok') {
      save = 'offline'
      return
    }
    save = 'saving'
    const name = data?.chapterName ?? ''
    api
      .progress(chapterId, req, keepalive)
      .then((r) => {
        savedPage = req.page + 1
        save = r.saved ? 'saved' : data?.incognito || app.settings?.incognito ? 'incognito' : 'off'
        if (req.finished && r.read && r.saved) ui.showSnack(t.chapterFinished(name, r.trackersUpdated))
      })
      .catch((e) => {
        save = e instanceof NetworkError ? 'offline' : 'idle'
        app.fail(e)
      })
  }

  async function load() {
    failed = false
    try {
      const d = await api.pages(chapterId)
      data = d
      page = Math.max(0, Math.min(d.startPage, d.pages.length - 1))
      if (d.incognito) save = 'incognito'
      const lm = app.mangaById.get(d.mangaId)
      if (lm) title = lm.title
      else
        api
          .manga(d.mangaId)
          .then((m) => (title = m.title))
          .catch(() => {})
      await tick()
      if (mode === 'webtoon') scrollToPage(page, false)
      else preloadAround(page)
      root?.focus({ preventScroll: true })
    } catch (e) {
      failed = true
      app.fail(e)
    }
  }

  const off = app.onEvent((ev) => {
    if (ev.type !== 'chapter.progress' || ev.chapterId !== chapterId || ev.deviceId === app.session?.deviceId) return
    if (ev.page !== page || (ev.read && page < total - 1)) note = { page: ev.page, phone: ev.deviceId == null, read: ev.read }
  })

  function onPageHide() {
    keepalive = true
    reporter.flush()
    keepalive = false
  }

  onMount(() => {
    void load()
    addEventListener('pagehide', onPageHide)
  })
  onDestroy(() => {
    off()
    removeEventListener('pagehide', onPageHide)
    reporter.flush()
    reporter.dispose()
  })

  // ---- pages ----

  function setPage(p: number, opts: { fromScroll?: boolean; smooth?: boolean } = {}) {
    if (!data) return
    p = Math.max(0, Math.min(total - 1, p))
    if (p === page) return
    dir = Math.sign(p - page)
    page = p
    note = null
    if (mode === 'webtoon' && !opts.fromScroll) scrollToPage(p, opts.smooth ?? true)
    if (mode === 'paged') preloadAround(p)
    reporter.report(p, total)
  }

  function step(d: number) {
    if (mode === 'paged' && d > 0 && page >= total - 1 && data?.nextChapterId) {
      reporter.finish(page, total)
      goChapter(data.nextChapterId)
      return
    }
    setPage(page + d)
  }

  function scrollToPage(p: number, smooth: boolean) {
    const el = scroller?.querySelector<HTMLElement>(`[data-p="${p}"]`)
    if (!scroller || !el) return
    const animate = smooth && !prefersReducedMotion.current
    scrollLock = performance.now() + (animate ? 600 : 120)
    scroller.scrollTo({ top: p === 0 ? 0 : el.offsetTop, behavior: animate ? 'smooth' : 'auto' })
  }

  function onScroll() {
    if (!scroller || performance.now() < scrollLock) return
    const els = scroller.querySelectorAll<HTMLElement>('[data-p]')
    const mark = scroller.scrollTop + scroller.clientHeight * 0.45
    let p = 0
    els.forEach((el, i) => {
      if (el.offsetTop <= mark) p = i
    })
    if (scroller.scrollTop + scroller.clientHeight >= scroller.scrollHeight - 6) p = els.length - 1
    setPage(p, { fromScroll: true })
  }

  const preloaded = new Set<string>()
  function preloadAround(p: number) {
    if (!data) return
    for (let i = p + 1; i <= Math.min(total - 1, p + preload); i++) {
      const url = data.pages[i].url
      if (preloaded.has(url)) continue
      preloaded.add(url)
      const img = new Image()
      img.decoding = 'async'
      img.src = url
    }
  }

  function src(i: number): string {
    const url = data?.pages[i]?.url ?? ''
    const n = retries[i]
    return n ? `${url}${url.includes('?') ? '&' : '?'}retry=${n}` : url
  }

  function retryPage(i: number) {
    retries[i] = (retries[i] ?? 0) + 1
    broken[i] = false
    loaded[i] = false
  }

  function setMode(m: ReaderModeDto) {
    if (m === mode) return
    mode = m
    try {
      localStorage.setItem(MODE_KEY, m)
    } catch {
      // ignore
    }
    tick().then(() => {
      if (m === 'webtoon') scrollToPage(page, false)
      else preloadAround(page)
      root?.focus({ preventScroll: true })
    })
  }

  function goChapter(id: number | null | undefined) {
    if (!id) return
    reporter.flush()
    app.navigate({ name: 'reader', chapterId: id }, true)
  }

  function exit() {
    reporter.flush()
    if (data) app.openInLibrary(data.mangaId)
    else app.navigate({ name: 'library' })
  }

  function slideIn(_node: Element, { d }: { d: number }) {
    return {
      duration: animMs,
      css: (k: number) => `transform: translateX(${(1 - k) * d * 28}px); opacity: ${k}`,
    }
  }

  function onKey(e: KeyboardEvent) {
    if (ui.dialog || !data) return
    const target = e.target as HTMLElement
    if (target.matches('input[type=range]') && e.key.startsWith('Arrow')) return
    if (target.matches('input:not([type=range])')) return
    if (e.ctrlKey || e.metaKey || e.altKey) return
    const k = e.key
    if (k === 'ArrowRight' || k === 'd' || (k === 'ArrowDown' && mode === 'paged') || k === 'PageDown') step(1)
    else if (k === 'ArrowLeft' || k === 'a' || (k === 'ArrowUp' && mode === 'paged') || k === 'PageUp') step(-1)
    else if (k === ' ' && !target.closest('button')) {
      if (mode === 'webtoon' && scroller)
        scroller.scrollBy({ top: scroller.clientHeight * (e.shiftKey ? -0.85 : 0.85), behavior: prefersReducedMotion.current ? 'auto' : 'smooth' })
      else step(e.shiftKey ? -1 : 1)
    } else if ((k === 'ArrowDown' || k === 'ArrowUp') && scroller) scroller.scrollBy({ top: k === 'ArrowDown' ? 90 : -90 })
    else if (k === 'Home') setPage(0)
    else if (k === 'End') setPage(total - 1)
    else if (k.toLowerCase() === 'v') setMode(mode === 'webtoon' ? 'paged' : 'webtoon')
    else if (k === ']') goChapter(data.nextChapterId)
    else if (k === '[') goChapter(data.prevChapterId)
    else if (k === 'Escape') exit()
    else return
    e.preventDefault()
  }
</script>

<svelte:window onkeydown={onKey} />

<div class="rd" tabindex="-1" bind:this={root} aria-label={t.readerLabel(title, data?.chapterName ?? '')}>
  <div class="rd-bar">
    <button class="ibtn" onclick={exit} aria-label={t.exitReader}><Icon name="arrow_back" /></button>
    <div class="rd-t"><b>{title}</b><small>{data?.chapterName ?? ''}</small></div>
    <span class="saved" class:ok={save === 'saved'} role="status">
      {#if app.conn !== 'ok' || save === 'offline'}<Icon name="cloud_off" /><span>{t.notSavedOffline}</span>
      {:else if save === 'incognito'}<Icon name="visibility_off" /><span>{t.notSavedIncognito}</span>
      {:else if save === 'off'}<Icon name="info" /><span>{t.notSavedSetting}</span>
      {:else if save === 'saving'}<Icon name="sync" class="spin" /><span>{t.saving}</span>
      {:else if save === 'saved'}<Icon name="cloud_done" /><span>{t.savedPage(savedPage)}</span>
      {:else}<Icon name="cloud_done" /><span>{t.savedOnPhone}</span>{/if}
    </span>
    <div class="seg" role="group" aria-label={t.readingMode}>
      <button aria-pressed={mode === 'webtoon'} onclick={() => setMode('webtoon')}><Icon name="swipe_vertical" /><span class="lb">{t.modeVertical}</span></button>
      <button aria-pressed={mode === 'paged'} onclick={() => setMode('paged')}><Icon name="auto_stories" /><span class="lb">{t.modePaged}</span></button>
    </div>
  </div>

  <div class="rd-body">
    {#if failed}
      <div class="err"><div><Icon name="cloud_off" /><span>{t.loadFailed}</span><button class="tbtn" onclick={load}><Icon name="refresh" />{t.retry}</button></div></div>
    {:else if !data}
      <div class="err" role="status"><div><Icon name="sync" class="spin" />{t.loading}</div></div>
    {:else if mode === 'webtoon'}
      <div class="rscroll" bind:this={scroller} onscroll={onScroll}>
        {#each data.pages as pg, i (pg.index)}
          <div class="pg" class:loaded={loaded[i]} data-p={i}>
            {#if broken[i]}
              <div class="pgph"><Icon name="error" />{t.pageFailed}<button class="tbtn" onclick={() => retryPage(i)}><Icon name="refresh" />{t.retry}</button></div>
            {:else}
              <img
                src={src(i)}
                alt={t.pageAlt(i + 1, total)}
                loading={i >= page - 1 && i <= page + preload ? 'eager' : 'lazy'}
                decoding="async"
                draggable="false"
                onload={() => (loaded[i] = true)}
                onerror={() => (broken[i] = true)}
              />
            {/if}
          </div>
        {/each}
        <div class="rd-end">
          {t.endOfChapter(data.chapterName)}
          {#if data.nextChapterId}
            <button class="tbtn" onclick={() => goChapter(data?.nextChapterId)}><Icon name="skip_next" />{t.nextChapter}</button>
          {:else}
            <span>{t.lastChapter}</span>
          {/if}
        </div>
      </div>
    {:else}
      <div class="rpaged">
        {#key page}
          <div class="pg" in:slideIn={{ d: dir }}>
            {#if broken[page]}
              <div class="pgph"><Icon name="error" />{t.pageFailed}<button class="tbtn" onclick={() => retryPage(page)}><Icon name="refresh" />{t.retry}</button></div>
            {:else}
              <img src={src(page)} alt={t.pageAlt(page + 1, total)} decoding="async" draggable="false" onerror={() => (broken[page] = true)} />
            {/if}
          </div>
        {/key}
        <button class="zone l" tabindex="-1" aria-label={t.prevPage} onclick={() => step(-1)}></button>
        <button class="zone r" tabindex="-1" aria-label={t.nextPage} onclick={() => step(1)}></button>
      </div>
    {/if}
    {#if note}
      <div class="rd-note" role="status">
        <Icon name="smartphone" />{note.read && note.page >= total - 1 ? t.phoneFinished : note.phone ? t.phoneAt(note.page + 1) : t.otherAt(note.page + 1)}
        <button onclick={() => note && setPage(note.page)}>{t.goThere}</button>
        <button onclick={() => (note = null)} aria-label={t.close}><Icon name="close" /></button>
      </div>
    {/if}
  </div>

  <div class="rd-foot">
    <button class="ibtn" onclick={() => goChapter(data?.prevChapterId)} aria-label={t.prevChapter} disabled={!data?.prevChapterId}><Icon name="skip_previous" /></button>
    <span class="pp" aria-hidden="true">{total ? `${page + 1} / ${total}` : ''}</span>
    <input
      type="range"
      min="1"
      max={Math.max(1, total)}
      value={page + 1}
      aria-label={t.page}
      aria-valuetext={t.pageAlt(page + 1, total)}
      oninput={(e) => setPage(Number(e.currentTarget.value) - 1, { smooth: false })}
    />
    <button class="ibtn" onclick={() => goChapter(data?.nextChapterId)} aria-label={t.nextChapter} disabled={!data?.nextChapterId}><Icon name="skip_next" /></button>
    <span class="rd-keys" aria-hidden="true">
      <span><kbd>←</kbd> <kbd>→</kbd> {t.keysPage}</span>
      <span><kbd>V</kbd> {t.keysMode}</span>
      <span><kbd>[</kbd> <kbd>]</kbd> {t.keysChapter}</span>
      <span><kbd>Esc</kbd> {t.keysExit}</span>
    </span>
  </div>
</div>
